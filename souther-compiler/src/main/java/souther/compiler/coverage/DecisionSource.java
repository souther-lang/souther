package souther.compiler.coverage;

import souther.compiler.types.RuleOrigin;

import java.util.Set;

/**
 * Who owns the rule a fork decides by.
 *
 * <p>Read off the declaration ({@link DecisionSources}). What a caller does with it is decide what
 * one obligation is: a fork deciding for itself is one obligation however many bodies it is spliced
 * into, and a fork deciding by a rule the caller handed in is one per rule handed in.
 *
 * <p>A declaration's fork either rests on one or more of the rules it was handed or it does not, and
 * both are things this reading establishes. It may rest on a parameter of a lambda in the body too,
 * and what one of those is handed is no declaration's to say: which they are is said here
 * ({@link #lambdas}), and whether what arrived there is a rule is asked where its type is.
 *
 * <p>Rests on, and not applies: a fork can test what another helper answered out of a rule without
 * applying the rule itself, and a reading that asked the narrower question called that fork the
 * declaration's own. Whether an occurrence of a supplied fork could be told which rule it was
 * handed is the other half of the question and is answered where the occurrence is
 * ({@link DecidedBy}).
 */
public sealed interface DecisionSource {

    /**
     * The parameters of lambdas the fork stands in that it rests on. Whoever applies such a lambda
     * decides wherever one of them carries a function, and each application may hand it another.
     */
    Set<LambdaParameter> lambdas();

    /** The parameter {@code name} of the lambda {@code lambda} is. */
    record LambdaParameter(RuleOrigin lambda, String name) {}

    /** No parameter of the declaration decides: what it is given is what its rule reads and not the
     *  rule. */
    record Own(Set<LambdaParameter> lambdas) implements DecisionSource {

        public Own {
            lambdas = Set.copyOf(lambdas);
        }
    }

    /**
     * The caller decides, through the function parameters named {@code parameters}.
     *
     * <p>More than one, because one fork can be decided by more than one: {@code if p(x) && q(x)}
     * is a fork neither predicate settles on its own, and a reader taking the first of them would
     * call two call sites alike that agree about {@code p} and differ about {@code q}.
     *
     * <p>In the order the declaration names them, so what the rules of one occurrence are read into
     * is a list that means the same thing at every occurrence. Held as a set, the order would be
     * whatever the reading happened to meet them in, and the answer two occurrences are compared by
     * would turn on that.
     *
     * <p>{@code declaration} is whose parameters those are. A name says which of one declaration's
     * parameters it is and nothing more — two declarations name a parameter alike as often as not —
     * so a reader looking for the copy that owns them by their names finds whichever copy spells one
     * that way. Asked that way, a fork written in a helper and handed to another that happens to
     * name a parameter the same was answered with the inner one's rule, and the rules two call sites
     * wrote were counted as one.
     *
     * <p>As the reference that reaches it, which is what a call carries. Rendered, two modules that
     * write one declaration differently would own the same fork under two names, and the summaries
     * a fork is read against are looked up by this.
     *
     * <p>{@code byTheirVerdict} says whether the fork's truth is nothing but what those rules
     * answered, as {@code if keep(x)} is the answer of {@code keep}. Resting on a rule and being
     * settled by it are different: {@code Set.contains(key(x), seen)} rests on {@code key}, which
     * only projects, and the fork is settled by what the declaration has gathered in {@code seen}.
     * The first is a decision the caller wrote; the second is the declaration's own condition with
     * a rule feeding it, and a row owed for it is owed for how the declaration happens to be
     * written.
     */
    record Supplied(souther.compiler.types.ReachName.Declaration declaration,
                    java.util.List<String> parameters,
                    boolean byTheirVerdict,
                    Set<LambdaParameter> lambdas) implements DecisionSource {

        public Supplied {
            parameters = java.util.List.copyOf(parameters);
            lambdas = Set.copyOf(lambdas);
            if (parameters.size() != Set.copyOf(parameters).size()) {
                throw new IllegalArgumentException(
                        "a parameter is named once: " + parameters);
            }
            if (parameters.isEmpty()) {
                throw new IllegalArgumentException(
                        "a supplied decision is supplied through something");
            }
            if (declaration == null) {
                throw new IllegalArgumentException(
                        "a parameter is one of some declaration's, and says which");
            }
        }
    }

    /** An {@link Own} resting on no lambda's parameter. */
    DecisionSource OWN = new Own(Set.of());
}
