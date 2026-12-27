package souther.compiler.coverage;

import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.RuleOrigin;
import souther.compiler.types.WrittenOwner;
import souther.compiler.types.ValueName;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which rule each expansion was handed, by the parameter it was handed to.
 *
 * <p>Recorded where the call site is read, which is the one place that has it. After the rule is
 * spliced in, what is left is the rule's body standing where a parameter was, and telling that from
 * an argument the rule reads is the thing no reading of the tree can do.
 *
 * <p>A rule is what was written and not where it was handed over. Two call sites naming one
 * declaration hand in one rule, and a row through the arms of one is a row through that rule: asked
 * per hand-over, the second is owed a row that establishes what the first already did. Two call
 * sites writing the same expression are two rules — the author wrote two, and nothing here says they
 * agree.
 *
 * <p>{@code lambdaParameters} is the other half, for a lambda, which is no declaration and may be
 * handed a rule at each application: each binding an expansion made for a parameter of one, against
 * the binding the source wrote. What arrived there is the type of the one the expansion made, and
 * which parameter it is a reader could only guess at by its name.
 */
public record SuppliedRules(Map<BindingOwner, Handed> byExpansion,
                            Map<BindingId, BindingId> lambdaParameters) {

    /** Nothing recorded, which is what a body handing no rule to anything comes to. */
    public static final SuppliedRules NONE = new SuppliedRules(Map.of(), Map.of());

    public SuppliedRules {
        byExpansion = Map.copyOf(byExpansion);
        lambdaParameters = Map.copyOf(lambdaParameters);
    }

    /**
     * What one copy of a declaration was handed.
     *
     * <p>Which declaration it is a copy of, beside what it was handed. A parameter's name says which
     * of a declaration's own parameters it is and nothing more — two declarations name a parameter
     * alike as often as not — so a reader looking for the copy that owns a parameter by its name
     * finds whichever copy spells one that way, which is the innermost one as often as the right
     * one.
     */
    public record Handed(souther.compiler.types.ReachName.Declaration declaration,
                         Map<String, RuleIdentity> rules) {

        public Handed {
            rules = Map.copyOf(rules);
        }
    }

    /** What {@code expansion} was handed at {@code parameter}, or null where it was handed none. */
    public RuleIdentity at(BindingOwner expansion, String parameter) {
        Handed handed = byExpansion.get(expansion);
        return handed == null ? null : handed.rules().get(parameter);
    }

    /** Which declaration {@code expansion} is a copy of, or null where nothing here says.
     *  As the reference that reached it — what a call carries, and what
     *  {@link DecisionSource.Supplied#declaration} is, so the two are compared as identities and
     *  not as two spellings that happen to agree. */
    public souther.compiler.types.ReachName.Declaration declarationOf(BindingOwner expansion) {
        Handed handed = byExpansion.get(expansion);
        return handed == null ? null : handed.declaration();
    }

    /** The binding the source wrote for the one {@code binding} is a copy of, where that is a
     *  parameter of a lambda, and {@code binding} itself where nothing here says it is a copy. */
    public BindingId asWritten(BindingId binding) {
        return lambdaParameters.getOrDefault(binding, binding);
    }

    /** What is being built while a body is read. */
    public static final class Builder {

        private final Map<BindingOwner, Handed> byExpansion = new LinkedHashMap<>();
        private final Map<BindingId, BindingId> lambdaParameters = new LinkedHashMap<>();

        /** Says that {@code expansion} is a copy of {@code declaration} and was handed {@code rule}
         *  at {@code parameter}. */
        public void handed(BindingOwner expansion, souther.compiler.types.ReachName.Declaration declaration,
                           String parameter, RuleIdentity rule) {
            Map<String, RuleIdentity> rules = new LinkedHashMap<>();
            rules.put(parameter, rule);
            Handed already = byExpansion.get(expansion);
            if (already != null) {
                rules.putAll(already.rules());
            }
            byExpansion.put(expansion, new Handed(declaration, rules));
        }

        /** Says that {@code made} is the binding of a copy for {@code parameter}, one of a
         *  lambda's: as the source wrote it, or as an earlier copy bound it. */
        public void binds(BindingId made, BindingId parameter) {
            lambdaParameters.put(made, lambdaParameters.getOrDefault(parameter, parameter));
        }

        /** The same, where {@code from} is a copy's binding for one, and nothing where it is any
         *  other binding. */
        public void moved(BindingId from, BindingId to) {
            BindingId parameter = lambdaParameters.get(from);
            if (parameter != null) {
                lambdaParameters.put(to, parameter);
            }
        }

        /**
         * Says that {@code to} is {@code from} moved under another owner, so it was handed what
         * {@code from} was.
         *
         * <p>A body already holding expansions is copied whole, and each owner in it becomes the
         * same owner under what its own owner became. The copy is the same call handed the same
         * rules; keyed only by the owner it had, the fork a copy carries would find nothing recorded
         * for the owner it now stands in.
         */
        public void moved(BindingOwner from, BindingOwner to) {
            Handed handed = byExpansion.get(from);
            if (handed != null) {
                byExpansion.putIfAbsent(to, handed);
            }
        }

        /** Says all {@code of} does. */
        public void and(SuppliedRules of) {
            byExpansion.putAll(of.byExpansion());
            lambdaParameters.putAll(of.lambdaParameters());
        }

        public SuppliedRules built() {
            return new SuppliedRules(byExpansion, lambdaParameters);
        }
    }

    /**
     * Which rule was handed in.
     *
     * <p>What the author wrote, and not how it reached the parameter. A rule handed on through a
     * helper is the rule the outermost call site wrote: the helper's own parameter is substituted
     * before its body is expanded, so what arrives here is already what was written.
     */
    public sealed interface RuleIdentity {

        /**
         * A declaration named at the call site. Naming it twice hands in one rule.
         *
         * <p>A declaration and never a binding. A binding is where a rule was put, and there are as
         * many of those as there are copies of the body that put it there — so one rule read out of
         * a name would be as many rules as the body has copies, and two names for one declaration
         * would be two.
         */
        record Named(ValueName declaration) implements RuleIdentity {

            public Named {
                if (declaration instanceof ValueName.Local) {
                    throw new IllegalArgumentException(
                            "a rule is a declaration, and a binding is where one was put: "
                                    + declaration);
                }
            }
        }

        /**
         * A rule the source wrote out, told from every other by which block of that source it is.
         *
         * <p>Its origin and not its position. A copy of a body a reader cannot open is stamped with
         * the call site that spliced it, so two rules written in one library helper come to one
         * position and one rule copied to two call sites comes to two — the first counts two rules
         * as one, and the second asks for a row establishing what another already does.
         */
        record Written(RuleOrigin rule) implements RuleIdentity {

            public Written {
                if (!rule.isWritten()) {
                    throw new IllegalArgumentException(
                            "a rule told apart by which block it is was written by some source");
                }
            }

            /**
             * What wrote the block, which is half of what tells this rule from every other — the
             * other half being the number counted within it.
             *
             * <p>Any of them, and nothing here narrows it. A rule handed in at a call site is
             * whatever expression the caller wrote there, and a caller is whatever wrote the call: a
             * clause of a {@code data} hands one in as readily as a body does, and so does a value
             * written in an {@code example} row. What a reader of this can be told about each is a
             * question for whoever is telling them.
             */
            public WrittenOwner writtenBy() {
                return rule.owner();
            }
        }
    }
}
