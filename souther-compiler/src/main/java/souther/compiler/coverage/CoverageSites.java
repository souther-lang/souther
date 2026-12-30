package souther.compiler.coverage;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Location;
import souther.compiler.core.ACopyOfAnApplication;
import souther.compiler.core.Core;
import souther.compiler.core.Kernel;
import souther.compiler.core.TheWalk;
import souther.compiler.diag.Citation;
import souther.compiler.diag.SourcePos;
import souther.compiler.observe.WorkFigure;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ExpansionSite;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.OccurrenceLineage;
import souther.compiler.types.SourceConstruct;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Map;
import java.util.SequencedMap;
import java.util.Set;

/**
 * The arms of a behavior's body that an {@code example} row can be in or not in.
 *
 * <p>What this counts is <em>branch-arm coverage</em>, and calling it anything larger would overstate
 * it. Passing through all four arms of
 *
 * <pre>if A { if B { X } else { Y } } else { Z }</pre>
 *
 * does not mean the interactions between A and B were tried, nor that every reachable path was. Branch
 * coverage is a lower bound on covering the paths a body has, not the same thing, and a report that
 * says "code paths" invites the author to stop looking.
 *
 * <p>An arm that answers nothing gets no site. Reaching one is already an error ({@code E1911}), so a
 * probe there would leave every correct model permanently one arm short and make the denominator lie.
 * Which arms those are is {@link NormalReturn}'s answer, so an arm whose every path ends in an
 * {@code unreachable} is as much not an arm as one written as a bare {@code unreachable}. An
 * invariant clause gets none either: it is a property of a type, not a fork in this body, and whether
 * the rows reach its edges is a different measure asked another way.
 *
 * <p>A {@code guard … else} and a comprehension's condition are both an {@code if} by the time they
 * get here, so the walk has one case for the three of them — and what they are is not read off that
 * case. Which construct the author wrote is carried from where the source was read
 * ({@link souther.compiler.types.SourceConstruct}), and what one way through it means is a
 * {@link SourceOutcome} beside it. Deciding either from the shape of the lowered node is answering a
 * question about the source out of the tree that runs, which is how a comprehension came to be
 * reported as a {@code guard} with a {@code then} arm.
 *
 * <p>A non-recursive helper is already inlined into the body that uses it. A recursive one is a shared
 * method rather than a fork in any one behavior, so its arms are no behavior's to cover; its
 * comparisons are numbered all the same, owed by nobody, because which caller's rule one of them is
 * is something only that caller's reading can say — and it can say it only of a run that was
 * recorded there.
 */
public final class CoverageSites {

    /**
     * Which rule one occurrence of a fork decides by.
     *
     * <p>Beside the fork's own construct in what an arm is counted under. A non-recursive helper is
     * spliced into each body that calls it, and the copies are one arm the author wrote — which
     * holds while the helper decides for itself. Where the caller hands the rule in, each call
     * decides by a different rule, and those are different things to cover: a row through one of
     * them establishes nothing about the next.
     *
     * <p>Which of the two a fork is, is {@link DecisionSources}'s answer, read off the declaration
     * that wrote the fork. Not read off the condition standing here: after expansion the argument
     * the call site supplied is standing where the parameter was, whether it was the rule or what
     * the rule reads, and no description of what is left can tell those apart. Two descriptions
     * that came out alike were counted as one obligation, and a rule nothing exercised was reported
     * as covered.
     */
    private static DecidedBy decidedAt(SourceConstructOrigin fork, List<BindingOwner> within,
                                       DecisionSources decisions, SuppliedRules supplied) {
        DecisionSource source = decisions.at(fork);
        if (!(source instanceof DecisionSource.Supplied by)) {
            return DecidedBy.THE_DECLARATION;
        }
        // The rules this copy was handed, asked of the copy it is and of the parameters the
        // declaration named. Both are answers somebody else already had: which copy this is, the
        // elaboration stamped on the fork; what was handed to each parameter, the call site
        // recorded. Worked out here instead — from whatever names the fork's own subtree happens to
        // hold — a fork deciding by a rule that reduced to a constant is a fork with nothing to ask
        // about, and a combinator nested inside one answered for the fork above it.
        // The copy of the declaration that wrote this fork, which is not always the innermost copy
        // the fork stands in: a helper's own fork can be written inside a block it hands to
        // something else, and what is nearest round it is then that something else's. Which copy is
        // meant is a copy of that declaration — asked by the names of its parameters instead, a copy
        // of anything else that spells one the same way answers first, and it answers with its own
        // rule.
        for (BindingOwner owner : within) {
            // Both sides say which declaration by the name this module reaches it under, which is
            // one name because both took it from one place: the reading walked the table of what
            // this body can reach, and the expansion looked its callee up in that same table under
            // the name the call resolved to. A second way of saying which declaration -- one side
            // naming it, the other spelling it -- would agree until a declaration came to be reached
            // under two names, and nothing would say which of them a copy was of.
            if (!by.declaration().equals(supplied.declarationOf(owner))) {
                continue;
            }
            List<SuppliedRules.RuleIdentity> rules = new ArrayList<>();
            for (String parameter : by.parameters()) {
                SuppliedRules.RuleIdentity rule = supplied.at(owner, parameter);
                if (rule != null) {
                    rules.add(rule);
                }
            }
            if (rules.size() == by.parameters().size()) {
                return new DecidedBy.BySupplied(rules);
            }
        }
        return DecidedBy.NOT_SAID;
    }

    /**
     * What stands in an arm's place where the arm answers nothing.
     *
     * <p>The arms of a node are handed to the emitter as an array it indexes by the arm's position, so
     * an arm without a probe has to keep its place. Compacting the array would move every arm after
     * it down one and the emitter would light its neighbour's probe — a hit recorded against an arm
     * nothing ran, which no count can be told apart from a real one.
     */
    public static final int NO_SITE = -1;

    /**
     * How many nodes a fork's siblings may add to it, counted as every sibling carried in every
     * other arm.
     *
     * <p>A bound on what measuring costs, not a rule of the language and not what keeps the classes
     * within the JVM's limits — a class past those is written again without the siblings it carried
     * ({@code Backend}). Carrying grows with the square of a fork's arms, and every measured build
     * of the module writes and loads what is carried, so a fork over this carries none and says so
     * of each sibling; one under it carries them all.
     */
    static final int MOST_NODES_A_FORK_CARRIES = 4000;

    /**
     * How many answers of one arm or body a proof that two programs are one reads before it gives
     * up.
     *
     * <p>Giving up leaves the proof unmade, which is what every proof this does not attempt already
     * is: the rewrite is asked about and looked for like any other. So this decides how much of the
     * source is read to save a search, and never what the measure comes to.
     */
    static final int MOST_ANSWERS_A_PROOF_READS = 64;

    /**
     * What a row is owed for, which is not the same as where one runs.
     *
     * <p>A non-recursive helper is spliced into each body that calls it, so one arm the author wrote
     * is several arms in the tree that runs. Each of those is emitted and probed on its own, and each
     * is asked separately whether anything can reach it — so the occurrences stay apart everywhere
     * below. What they are not is several things to write rows for: covering the same arm through a
     * second call site establishes nothing the first did not. This is the key those occurrences are
     * one under.
     *
     * <p>Per behavior, because the measurement is per behavior. Two behaviors calling one helper each
     * owe its arms, and a row written for one of them is not a row written for the other.
     *
     * @param part which arm of the fork — its place among the fork's arms. Always zero for a
     *             comparison, whose origin is its own rather than the fork's: a comparison is one
     *             construct, and what a fork holds several of is arms
     */
    public record Obligation(String behavior, SourceConstructOrigin origin, int part,
                             DecidedBy decided) {

        /**
         * A row is owed for what a definition's body wrote, which is asked where the value is made
         * rather than where one is published.
         *
         * <p>Here rather than at the numbering, which is where it stood: the numbering refused an
         * origin no source wrote as it handed out a number, and a fork read back through
         * {@link GuardRef} is made without going that way, so the refusal covered one of the two
         * places an obligation comes from. Stated of the value, there is no such place.
         */
        public Obligation {
            WrittenOwner.theBodyThatWrote(origin.owner());
        }

        /** The same construct, owed by {@code behavior}: the behavior whose row answers for it. */
        public Obligation ownedBy(String behavior) {
            return new Obligation(behavior, origin, part, decided);
        }

        /** The definition whose body wrote the construct. */
        public WrittenOwner.Body writtenIn() {
            return WrittenOwner.theBodyThatWrote(origin.owner());
        }

        /** The arm as the author wrote it, which is less than this and is what some readers have. */
        public AsWritten asWritten() {
            return new AsWritten(origin, part);
        }
    }

    /**
     * One arm of one fork of the source, which is less than an {@link Obligation}.
     *
     * <p>What a reader has where it is reading the model's own text rather than the account: a
     * condition of a decision rule names the fork the author wrote and which of its arms the way
     * went down, and nothing about a rule says which rule a caller supplied to that fork. So one of
     * these can name more than one obligation — a fork the caller decides is one obligation per rule
     * handed in — and anything read off it holds of the arm only where it holds of all of them.
     */
    public record AsWritten(SourceConstructOrigin origin, int part) { }

    /**
     * One outcome of one construct, as it stands in the tree that runs.
     *
     * <p>Two halves and one meaning. {@link #obligation} carries the construct the source wrote, and
     * {@link #outcome} what this way through it means; neither says the other, so nothing here can
     * hold two answers about one construct. Which of them the pair comes to is {@link #name}, and
     * that is as far as this goes — a condition holding is a {@code then} under an {@code if} and the
     * rest of the block under a {@code guard}, and both of those are said in a language, by whoever
     * has a reader in front of them.
     *
     */
    public sealed interface Site permits ArmSite, ComparisonSite {

        /**
         * The body the probe is physically in: a behavior's, or a value emitted as a method of its
         * own.
         *
         * <p>Not who owes it. A method is one body however many behaviors call it, so this says where
         * the code is and {@link #obligation()} says whose row is owed for it; the two are the same
         * name only for a place in a behavior's own body.
         */
        String body();

        /** What this way through the construct means, in the source's terms. */
        SourceOutcome outcome();

        /** Where a run through this is recorded, of whichever family it was issued to. What
         *  identifies it in this run — the probe number, and what a hit set holds. One per
         *  occurrence: the emitter lights this one, and the reachability analysis proves things
         *  about this one. */
        RunSite index();

        /** Where it comes in its behavior, for display. */
        int ordinal();

        /** What a row would be owed for, which several occurrences share. */
        Obligation obligation();

        /** What the author wrote this an outcome of. */
        default SourceConstruct construct() {
            return obligation().origin().kind();
        }

        /** What a reader is told this is, which the two halves settle together. */
        default OutcomeName name() {
            return OutcomeName.of(construct(), outcome());
        }
    }

    /**
     * One arm of one fork, as it stands in the tree that runs.
     *
     * <p>The way through a fork a branch measure counts, and what it is is said by its type rather
     * than asked of it. A reader that only ever has arms — a denominator, a row owed at one, the
     * words a report writes for one — takes one of these, and a comparison cannot be handed where
     * one is wanted.
     */
    public record ArmSite(String body, SourceOutcome.Arm outcome,
                          ControlPlace.Arm place, int ordinal,
                          Obligation obligation, boolean owesARow) implements Site {

        /**
         * An arm that owes a row, which is what a site made by hand is. The walk that numbers the
         * places is the one that says otherwise, by the canonical constructor.
         */
        public ArmSite(String body, SourceOutcome.Arm outcome, ControlPlace.Arm place,
                       int ordinal, Obligation obligation) {
            this(body, outcome, place, ordinal, obligation, true);
        }

        public ArmSite {
            // The pair is what carries the meaning, so the pair is what is checked. Not every
            // combination is a construct of the language — a comprehension attempts no construction,
            // a `match` settles no condition — and a walk that put an outcome on the wrong construct
            // is the defect this whole value exists to make impossible.
            OutcomeName.of(obligation.origin().kind(), outcome);
            if (place == null) {
                throw new IllegalArgumentException("a site of an arm is the arm's own place, and"
                        + " this one is being made without it");
            }
            if (place.probe().isEmpty()) {
                throw new IllegalArgumentException("a site is a place a run is recorded at, and "
                        + place + " is a place nothing records one at");
            }
        }

        /**
         * Where a run through this arm is recorded.
         *
         * <p>The place's, because an address is what the numbering gave the place. Held here as
         * well it would be the same fact written twice, and a site whose two halves addressed
         * different arms would be a value nothing could refuse.
         */
        @Override
        public ArmProbe index() {
            return place.probe().orElseThrow();
        }

        /** What a report about this arm points at, as the place has it — which of the two places,
         *  and not which place. */
        public ArmReportAnchor anchor() {
            return place.anchor();
        }

        /** The same place, owed by {@code behavior}. */
        public ArmSite ownedBy(String behavior) {
            return new ArmSite(body, outcome, place, ordinal, obligation.ownedBy(behavior),
                    owesARow);
        }
    }

    /**
     * One comparison, as a place a run through it is recorded.
     *
     * <p>Not an arm and counted as one nowhere. A condition stops as soon as it is settled, so which
     * arm a row landed in does not say which comparison ran — and a measure over arms that took one
     * of these would be counting a place its denominator was never about.
     */
    public record ComparisonSite(String body, SourceOutcome.Compared outcome, Citation at,
                                 ConditionOutcomeSite index, int ordinal, Obligation obligation)
            implements Site {

        public ComparisonSite {
            OutcomeName.of(obligation.origin().kind(), outcome);
        }

        /** The same place, owed by {@code behavior}. */
        public ComparisonSite ownedBy(String behavior) {
            return new ComparisonSite(body, outcome, at, index, ordinal,
                    obligation.ownedBy(behavior));
        }
    }

    /**
     * Where a run records which way one application of one of the language's operations answered,
     * where the application answers a truth and the model states it.
     *
     * <p>Not a {@link Site}. A site is a place a row is owed for, and nothing is owed for an
     * application answering one way: a rule that turns on it is owed, and the rule says so. This is
     * the place a run through that rule is seen at, which a comparison has too and an arm is.
     *
     * @param body        the body the code that answers is physically in, as for a {@link Site}
     * @param application which application, in the copy of the body it stands in. What a reading
     *                    of the rules names it by is the construct of the model it is
     *                    ({@link ModelOccurrence#statedAt}), which this is one materialisation of
     * @param writtenAt   where the application is written, for a reader sent to it. Not where its
     *                    answer is worked out: an operation the library implements in the language
     *                    answers inside its own code, and a place there is a place in the library
     * @param index       where the run records it. Shared with the comparison the answering node is,
     *                    where it is one
     */
    public record AnswerSite(String body, ConstructOccurrence application, Citation writtenAt,
                             ConditionOutcomeSite index) {

        public AnswerSite {
            if (body == null || application == null || writtenAt == null || index == null) {
                throw new IllegalArgumentException("where an application's answer is recorded is"
                        + " one application, in one body, at one place");
            }
        }
    }

    /** The value {@code side} writes out, or null where it writes none. */
    private static NamedValue namedBy(Core side) {
        return switch (Core.withoutStanding(side)) {
            case Core.Int whole -> new NamedValue.Whole(whole.value());
            case Core.Decimal fraction -> new NamedValue.Fractional(fraction.value());
            case Core.Str characters -> new NamedValue.Characters(characters.value());
            // A negative number is written as the negation of a literal. What a value cannot be
            // named for is not named: the one whole number that has no negation.
            case Core.Neg negated -> switch (namedBy(negated.operand())) {
                case NamedValue.Whole whole when whole.value() != Long.MIN_VALUE ->
                        new NamedValue.Whole(-whole.value());
                case NamedValue.Fractional fraction ->
                        new NamedValue.Fractional(fraction.value().negate());
                case null, default -> null;
            };
            default -> null;
        };
    }

    /** What {@code body} names: what it compares with, then what else it writes out. */
    private static Set<NamedValue> ofTheBody(Walk walk, String body) {
        Set<NamedValue> out = new LinkedHashSet<>(walk.named.getOrDefault(body, Set.of()));
        out.addAll(walk.mentioned.getOrDefault(body, Set.of()));
        return out;
    }

    /**
     * What a walk's call compares something with, in the call and below it.
     *
     * <p>The walk's own first: it is the step and the list that the rewrite changes what is
     * observed of, so what they compare with is where a row tells the rewrite apart, and what the
     * rest of the body compares with comes after it.
     */
    private static List<NamedValue> namedAtAWalk(Core call, Set<NamedValue> ofTheBody,
                                                 ComparisonCatalog comparisons) {
        Set<NamedValue> out = new LinkedHashSet<>();
        collectNamed(call, out, comparisons);
        out.addAll(ofTheBody);
        return List.copyOf(out);
    }

    /** The names of the fields {@code call} reads, in the call and below it: what the step of a
     *  walk reads of an element is where two elements differ to it. */
    private static List<String> fieldsReadAt(Core call) {
        Set<String> out = new LinkedHashSet<>();
        collectFieldsRead(call, out);
        return List.copyOf(out);
    }

    private static void collectFieldsRead(Core node, Set<String> into) {
        if (Core.withoutStanding(node) instanceof Core.FieldAccess access) {
            into.add(access.field());
        }
        Core.forEachChild(node, child -> collectFieldsRead(child, into));
    }

    /**
     * The cases a {@code match} tells from the others: the ones whose arm answers what the fewest
     * arms answer, where the arms answer literals. A {@code match} whose arms all answer one
     * literal tells nothing apart, and one whose arms answer what is not a literal tells each
     * case by its own arm.
     */
    private static void nameCasesOf(Core.Match match, Set<NamedValue> into) {
        Map<Object, Integer> answers = new LinkedHashMap<>();
        Map<Core.Case, Object> keyOf = new IdentityHashMap<>();
        for (Core.Case arm : match.cases()) {
            Object key = switch (Core.withoutStanding(arm.body())) {
                case Core.Bool bool -> bool.value();
                case Core.Int whole -> whole.value();
                case Core.Decimal fraction -> fraction.value();
                case Core.Str characters -> characters.value();
                default -> new Object();
            };
            keyOf.put(arm, key);
            answers.merge(key, 1, Integer::sum);
        }
        if (answers.size() < 2 && match.cases().size() > 1) {
            return;
        }
        int fewest = answers.values().stream().min(Integer::compare).orElse(0);
        for (Core.Case arm : match.cases()) {
            if (arm.pattern() != null && answers.get(keyOf.get(arm)) == fewest) {
                arm.caseTypes().forEach(type -> into.add(new NamedValue.Case(type)));
            }
        }
    }

    private static void collectNamed(Core node, Set<NamedValue> into,
                                     ComparisonCatalog comparisons) {
        if (Core.withoutStanding(node) instanceof Core.Match match) {
            nameCasesOf(match, into);
        }
        if (Core.withoutStanding(node) instanceof Core.Binary b
                && comparisons.occurrenceAt(b).isPresent()) {
            for (Core side : List.of(b.left(), b.right())) {
                NamedValue value = namedBy(side);
                if (value != null) {
                    into.add(value);
                }
            }
        }
        Core.forEachChild(node, child -> collectNamed(child, into, comparisons));
    }

    /**
     * Where a run entering one walk is recorded: a fold walked from the head of its list, or a build
     * growing a collection, as the tree that runs carries it.
     *
     * <p>Not a {@link Site}. Nothing is owed for entering a walk: the branch measure counts the arms
     * a run goes through, and a walk has none of its own once it is the loop it is emitted as. What
     * reads one of these is the replacement measure, asking which rows entered the walk and so can
     * be asked whether they notice it rewritten ({@link WalkRewrites}).
     *
     * @param body        the body the loop is physically in, as for a {@link Site}
     * @param walk        the walk the source wrote: the fold, in the copy of whatever wrote it
     * @param index       where the run records entering it
     * @param writtenHere whether the fold is written in a source this compilation holds, which is
     *                    where a report about the walk can point; one the language writes is
     *                    reported at the behavior, as an arm of a fork out of sight is
     * @param separators  what the body the walk stands in parts strings at, written as the body
     *                    writes them: a walk over the pieces of a string is handed more elements
     *                    only through the string, and these are where a piece more is put
     * @param named       what the body writes out on one side of a comparison: where a row has to
     *                    be taken to for a comparison to answer differently, whether or not any
     *                    row written holds a value near it
     * @param reads       the names of the fields the walk's call reads: what the step reads of an
     *                    element is where two elements differ to it
     * @param inputs      the names of the parameters of the body that the walk's call reads: what
     *                    a row changes to change what the walk observes
     * @param dependencies the behaviors the walk's call reaches: what a row stands in for them to
     *                    change what the walk is handed
     * @param over        the list the walk goes over, as the name of the parameter of the body it
     *                    is read from and the fields taken from it, where it is a list the input
     *                    holds as it is: a parameter, a name bound to one, or a field of one.
     *                    Empty for a list the body made, or one a helper was handed
     */
    public record WalkSite(String body, SourceConstructOrigin walk, WalkProbe index,
                           boolean writtenHere, List<String> separators, List<NamedValue> named,
                           List<String> reads, List<String> inputs,
                           List<ValueName.Behavior> dependencies,
                           Optional<List<String>> over) {

        public WalkSite {
            if (body == null || walk == null || index == null || over == null) {
                throw new IllegalArgumentException("where a walk is entered is one walk, in one"
                        + " body, at one place, over a list the input holds or not");
            }
            separators = List.copyOf(separators);
            named = List.copyOf(named);
            reads = List.copyOf(reads);
            inputs = List.copyOf(inputs);
            dependencies = List.copyOf(dependencies);
            over = over.map(List::copyOf);
        }
    }

    /**
     * The two arms of one {@code if}, so that a threshold read off its condition can ask whether the
     * comparison was ever evaluated.
     *
     * <p>Reaching a value is not reaching a comparison. A row can hand a behavior the exact boundary
     * value and never get to the guard that cares about it, because an earlier branch went the other
     * way — so a boundary drawn by a guard is met only by a row that also lit one of these.
     *
     * <p>Either side may be {@link #NO_SITE}, where that arm answers nothing: the comparison was
     * still evaluated to reach the arm beside it. An {@code if} whose arms both answer nothing has no
     * {@code GuardRef} at all — there is nothing left for a row to reach, and a reference with two
     * absent sides would report the line as never met however the model is exercised.
     *
     * @param at the fork's own place. A coordinate and not a reference over one: a reference
     *           carries a source beside the one the coordinate has, and a walk over one module
     *           pairs its own with a position from a helper another module wrote. Nothing reads
     *           the pair, and a value that can hold two answers about one place is one a reader
     *           can pick the wrong half of.
     */
    public record GuardRef(String behavior, SourceConstructOrigin origin, DecidedBy decided,
                           Optional<ArmProbe> whereThen,
                           Optional<ArmProbe> whereElse, SourcePos at) {}

    /**
     * Every site of a module, and how to find the ones belonging to a node.
     *
     * <p>{@code byNode} is keyed by identity. Core nodes are records, so two arms that look the same
     * are equal, and a value-keyed map would hand the emitter the wrong arm's probe. The instances
     * here must be the ones the emitter is walking — the same answer, not an equal one.
     *
     * <p>Which is why this is not a value and says nothing of itself. A plan of one graph and a
     * plan of another built from the same source hold everything alike and answer for different
     * objects, so there is no equality to write that would be true of both: two of these are one
     * where they are one object. What is a value is {@link NumberingIdentity} — the same places
     * under the same numbers over the same executable — and that is what two builds of a module are
     * held against each other by, and what an answer holding a plan is compared by.
     */
    public static final class Plan {

        private final List<Site> sites;
        private final List<GuardRef> guards;
        private final IdentityHashMap<Core, int[]> byNode;
        private final Map<ConstructOccurrence, ConditionOutcomeSite> byComparison;
        private final IdentityHashMap<Core, ControlPlace.Arm[]> armsByNode;
        /** Where each application the model states answers, and the node it answers at, in the
         *  order the walk met them. */
        private final List<AnsweredAt> answered;
        /** The same, by the node it answers at. By identity for the reason {@code byNode} is. */
        private final IdentityHashMap<Core, AnswerSite> answersByNode;
        /** The same, by the application. */
        private final Map<ConstructOccurrence, AnswerSite> answersByApplication;
        private final java.util.Set<Core> mayRepeat;
        /** The values emitted as a method of their own, and which behavior calls which. */
        private final Methods methods;
        private final Map<Integer, Citation> reachedAt;
        private final ComparisonCatalog comparisons;
        private final SiteNumbering numbering;
        /** For each fork, per arm, the parts of the siblings the classes carry in that arm. */
        private final IdentityHashMap<Core, int[][]> carried;
        private final ArmReplacements replacements;
        /** For each body, where it could answer other than one value. */
        private final Map<String, ArmReplacements.Differs> oneValue;
        /** What every arm the walk met means, whether or not a run through it is recorded. */
        private final Map<AsWritten, SourceOutcome.Arm> armsAsWritten;
        /** Where each walk is entered, in the order they were numbered. */
        private final List<WalkSite> walks;
        /** The same, by the call the loop is emitted for. By identity for the reason
         *  {@code byNode} is. */
        private final IdentityHashMap<Core, WalkedAt> walksByNode;
        /** Which rewrites each walk can be run as. */
        private final WalkRewrites walkRewrites;

        /**
         * Made where the bodies are walked, and nowhere a caller can reach.
         *
         * <p>Not public, and that is the whole of what keeps a module to one plan. A plan is filed
         * by which {@code Core} objects were put in it, so one built by a caller out of parts is an
         * index into a graph that caller does not own — and nothing downstream can see the
         * difference, because a lookup that misses and a place that is not numbered come back
         * alike.
         *
         * <p>Which also settles what the checks below are for. They answer {@link #asPlan}, which
         * puts one together field by field out of what one walk found and can put a numbering
         * beside a catalog it does not go with — and they answer a test assembling a plan of these
         * bodies that no source produces, which is the only other caller the package allows.
         */
        Plan(List<Site> sites, List<GuardRef> guards, IdentityHashMap<Core, int[]> byNode,
             Map<ConstructOccurrence, ConditionOutcomeSite> byComparison,
             IdentityHashMap<Core, ControlPlace.Arm[]> armsByNode,
             List<AnsweredAt> answered,
             java.util.Set<Core> mayRepeat,
             Map<Integer, Citation> reachedAt,
             ComparisonCatalog comparisons,
             SiteNumbering numbering,
             Methods methods,
             IdentityHashMap<Core, int[][]> carried,
             ArmReplacements replacements,
             Map<String, ArmReplacements.Differs> oneValue,
             Map<AsWritten, SourceOutcome.Arm> armsAsWritten,
             List<WalkSite> walks,
             IdentityHashMap<Core, WalkedAt> walksByNode,
             WalkRewrites walkRewrites) {
            // Half of what a numbering could get wrong is the key's own answer now: an occurrence
            // names a comparison and nothing else, so there is no number to put on an `&&` or on
            // arithmetic, which is what would have had the emitter copy half a `long` off the
            // stack.
            //
            // The other half is not. An occurrence is a module, a behavior and a number — ordinary
            // values — so one issued by another module's catalog is a key like any other, and a
            // plan assembled out of parts can be numbering comparisons its own catalog never held.
            // Every reader below joins on the catalog to tell a comparison this plan does not
            // instrument from one that was never this plan's, and that only answers while the
            // numbering is of the catalog beside it.
            for (ConstructOccurrence numbered : byComparison.keySet()) {
                requireHeld(numbered, comparisons, "numbered");
            }
            // And the numbering says what each number it handed out addresses, so there is one
            // address per place and it is at the place's own number. A plan is put together field
            // by field, so the two can be handed over out of step — and a reader asking what a hit
            // means would be told about a place the number was never issued to, or about none.
            //
            // The places are the sites and the answers no comparison was already recorded at: an
            // answer at a comparison's node is recorded at the comparison's number.
            Set<RunSite> addressed = new HashSet<>();
            for (Site site : sites) {
                addressed.add(site.index());
            }
            for (AnsweredAt answer : answered) {
                addressed.add(answer.site().index());
            }
            for (WalkSite walk : walks) {
                addressed.add(walk.index());
            }
            if (numbering.identity().byNumber().size() != addressed.size()) {
                throw new IllegalArgumentException("this plan numbered " + addressed.size()
                        + " places and says what " + numbering.identity().byNumber().size()
                        + " of them are; the places and the addresses are one answer or they are"
                        + " two");
            }
            this.sites = sites;
            this.guards = guards;
            this.byNode = byNode;
            this.byComparison = byComparison;
            this.armsByNode = armsByNode;
            this.answered = List.copyOf(answered);
            this.answersByNode = new IdentityHashMap<>();
            this.answersByApplication = new LinkedHashMap<>();
            for (AnsweredAt answer : this.answered) {
                // One application per node. Two the model states working their answers out at one
                // node would be one place a run is seen at answering for two constructs, and filed
                // by node the second would take the first's place without anything saying so.
                AnswerSite before = this.answersByNode.put(answer.node(), answer.site());
                if (before != null) {
                    throw new IllegalArgumentException("the applications " + before.application()
                            + " and " + answer.site().application() + " answer at one node");
                }
                this.answersByApplication.put(answer.site().application(), answer.site());
            }
            this.mayRepeat = mayRepeat;
            this.reachedAt = reachedAt;
            this.comparisons = comparisons;
            this.numbering = numbering;
            this.methods = methods;
            this.carried = carried;
            this.replacements = replacements;
            this.oneValue = Map.copyOf(oneValue);
            this.armsAsWritten = Map.copyOf(armsAsWritten);
            this.walks = List.copyOf(walks);
            this.walksByNode = walksByNode;
            this.walkRewrites = walkRewrites;
        }

        /** Where every walk of the module is entered, in the order they were numbered. */
        public List<WalkSite> walks() {
            return walks;
        }

        /**
         * The walks of one behavior: those in its own body and those in the methods it calls, as
         * {@link #arms} has the arms.
         */
        public List<WalkSite> walks(String behavior) {
            return walks.stream().filter(walk -> methods.owes(behavior, walk.body())).toList();
        }

        /**
         * Where entering the walk {@code node} is emitted for is recorded, or empty where this plan
         * numbered none there: a walk no row that stands can reach.
         */
        public Optional<WalkProbe> walkSiteOf(Core node) {
            WalkedAt walked = walksByNode.get(node);
            return walked == null ? Optional.empty() : Optional.of(walked.at());
        }

        /**
         * {@code table}, with only the arm sites of {@code behavior} in it.
         *
         * <p>A table of sibling rewrites is keyed by the number a site was issued, in the one
         * numbering this plan holds, and so is scoped here and not by a caller holding numbers. An
         * arm written once stands at a site in each behavior that reaches it, and a behavior is
         * asked about its own.
         */
        public ArmReplacements keepingTheArmsOf(String behavior, ArmReplacements table) {
            Set<ArmProbe> mine = new HashSet<>();
            arms(behavior).forEach(arm -> arm.place().probe().ifPresent(mine::add));
            return table.keeping(site -> mine.contains(numbering.arm(site)));
        }

        /**
         * The walk the author wrote that {@code node} is a copy of, or empty where this plan
         * numbered no walk there ({@link #walkSiteOf}).
         */
        public Optional<SourceConstructOrigin> walkOriginOf(Core node) {
            WalkedAt walked = walksByNode.get(node);
            return walked == null ? Optional.empty() : Optional.of(walked.walk());
        }

        /**
         * Which argument of the call {@code node} is the list the walk goes over, or empty where
         * this plan numbered no walk there ({@link #walkSiteOf}).
         */
        public OptionalInt walkedArgumentOf(Core node) {
            WalkedAt walked = walksByNode.get(node);
            return walked == null ? OptionalInt.empty() : OptionalInt.of(walked.argument());
        }

        /** Which rewrites each numbered walk can be run as. */
        public WalkRewrites walkRewrites() {
            return walkRewrites;
        }

        IdentityHashMap<Core, WalkedAt> walksByNode() {
            return walksByNode;
        }

        /** Where a walk is entered, the walk the author wrote it is a copy of, and which argument of
         *  its call is the list it goes over. */
        record WalkedAt(WalkProbe at, SourceConstructOrigin walk, int argument) {}

        /**
         * The parts of the siblings the classes carry in arm {@code part} of {@code node}, in the
         * order the emitter puts them; empty where they carry none.
         *
         * <p>What the emitter asks at each arm it puts a switch in front of. Asked of the plan and
         * not worked out where the code is written, because a reader of a run is told the same thing
         * by {@link #replacements}, and two answers to which siblings are there would be a run asking
         * for one the classes do not have.
         */
        public int[] carriedAt(Core node, int part) {
            int[][] arms = carried.get(node);
            return arms == null || arms[part] == null ? new int[0] : arms[part].clone();
        }

        /** Which other arm's expression each numbered arm can be run with in its place. */
        public ArmReplacements replacements() {
            return replacements;
        }

        /**
         * Where {@code body} could answer other than one value, as the source says: the ways to an
         * answer that reads what the body is given, or that is not the one the others are. A body
         * whose every such way the model's rules prove nothing goes down answers one value
         * whatever it is given, which no row could tell from a rewrite answering that value.
         *
         * <p>Read as always where nothing was read of the body, which is what a proof of nothing
         * is.
         */
        public ArmReplacements.Differs fromOneValue(String body) {
            return oneValue.getOrDefault(body, ArmReplacements.Differs.ALWAYS);
        }

        Map<String, ArmReplacements.Differs> oneValue() {
            return oneValue;
        }

        /**
         * What arm {@code arm} of its fork means, whether or not a run through it is recorded.
         *
         * <p>Apart from the sites. A sibling an arm is rewritten as is a way through the fork the
         * author wrote, and it may be one nothing records — an arm no row could reach has no site
         * — while a report about the rewrite still has to say which arm it is.
         *
         * @throws IllegalArgumentException where the walk met no such arm: whatever names it was
         *                                  made from some other plan's bodies
         */
        public SourceOutcome.Arm outcomeOf(AsWritten arm) {
            SourceOutcome.Arm outcome = armsAsWritten.get(arm);
            if (outcome == null) {
                throw new IllegalArgumentException("this plan met no arm " + arm.part() + " of "
                        + arm.origin());
            }
            return outcome;
        }

        Map<AsWritten, SourceOutcome.Arm> armsAsWritten() {
            return armsAsWritten;
        }

        IdentityHashMap<Core, int[][]> carried() {
            return carried;
        }

        /** Every place of this module, in the order they were numbered. */
        public List<Site> sites() {
            return sites;
        }

        /** Which comparisons these bodies hold, under the names this plan numbers them by. */
        public ComparisonCatalog comparisons() {
            return comparisons;
        }

        /** The numbering these addresses are of. */
        public SiteNumbering numbering() {
            return numbering;
        }

        /** What a run was recorded on the way out of, by the condition it stood on. */
        List<GuardRef> guards() {
            return guards;
        }

        /** The nodes this plan numbered arms for, and their probes. */
        IdentityHashMap<Core, int[]> byNode() {
            return byNode;
        }

        /**
         * Where each place this plan reached is, by the number the plan handed it.
         *
         * <p>The one thing a number this walk handed out is for. An arm of a fork no source here
         * wrote is reported at the way in this compilation came through, and that way in is a place
         * of this plan and of nothing else — so a report asks for it by the number, and the number
         * addresses nothing outside the module it was counted in.
         *
         * <p>The fork's own place and not the arm's: an arm's body is what lowering rewrites, and
         * carries whatever position it was built from rather than the one the author would be
         * shown.
         *
         * <p>Answered here because the question is about places and the answer to it is a value. A
         * reader given the nodes instead would be holding this plan's index into trees it does not
         * own, to take a position off each of them — which is the same projection made somewhere it
         * cannot be told from the graph it walks over.
         */
        public Map<Integer, Citation> whereEachArmsForkIsWritten() {
            return reachedAt;
        }

        Map<ConstructOccurrence, ConditionOutcomeSite> byComparison() {
            return byComparison;
        }

        IdentityHashMap<Core, ControlPlace.Arm[]> armsByNode() {
            return armsByNode;
        }

        IdentityHashMap<Core, AnswerSite> answersByNode() {
            return answersByNode;
        }

        List<AnsweredAt> answered() {
            return answered;
        }

        /**
         * Where the answer {@code node} works out is recorded, or empty where it is not where an
         * application the model states answers.
         *
         * <p>Asked of the node by the emitter, which is walking the nodes. Absent is ordinary: most
         * nodes are nothing of the kind.
         */
        public Optional<ConditionOutcomeSite> answerSiteOf(Core node) {
            AnswerSite answer = answersByNode.get(node);
            return answer == null ? Optional.empty() : Optional.of(answer.index());
        }

        /**
         * Which application answers at {@code node}, in the copy of the body it stands in, or empty
         * where none the model states does.
         *
         * <p>The same question as {@link #answerSiteOf} answered with the construct rather than the
         * place, for a reader that files what it found about the node under what a rule names.
         */
        public Optional<ConstructOccurrence> applicationAnsweringAt(Core node) {
            AnswerSite answer = answersByNode.get(node);
            return answer == null ? Optional.empty() : Optional.of(answer.application());
        }

        /** Every place an answer is recorded at, which is what an emitter is held to having
         *  written, in the order the walk met them. */
        public List<AnswerSite> answers() {
            return answered.stream().map(AnsweredAt::site).toList();
        }

        /** The places an answer of {@code behavior}'s is recorded at, in its own body and in the
         *  values it calls, in the order the walk met them. */
        public List<AnswerSite> answers(String behavior) {
            return answered.stream().map(AnsweredAt::site)
                    .filter(answer -> methods.owes(behavior, answer.body()))
                    .toList();
        }

        java.util.Set<Core> mayRepeat() {
            return mayRepeat;
        }

        /** The methods of the module, for the two indexes over what a behavior emits — which are
         *  made here in this package, so what holds a way into these trees is not handed out. */
        Methods methods() {
            return methods;
        }

        /**
         * Whether a run of the behavior whose body is {@code emitted} makes one call of
         * {@code helper} from outside the helper's own method, once: one call written, in the
         * behavior's own body, at a place one run passes once.
         *
         * <p>What says whose a run recorded in the helper's method is. Where this holds, a run
         * recorded there is that call's. Anything less — two calls written, a call in a value's
         * method run once per call of the value, a call inside a closure applied once per element
         * — and it is any of the calls the run made.
         */
        public boolean runsOnce(ValueName.Helper helper, Core emitted) {
            Core.Call only = methods.onlyCallOf(helper, emitted);
            return only != null && !mayRepeat(only);
        }

        /** What this plan is a numbering of, as two builds can be held against each other by. */
        public NumberingIdentity identity() {
            return numbering.identity();
        }

        private static void requireHeld(ConstructOccurrence which, ComparisonCatalog comparisons,
                                        String what) {
            if (!comparisons.holds(which)) {
                throw new IllegalArgumentException("a comparison this plan's catalog does not hold "
                        + "was " + what + ": " + which
                        + "; the numbering and the catalog are one answer or they are two");
            }
        }

        public static final Plan NONE = new Plan(List.of(), List.of(), new IdentityHashMap<>(),
                new LinkedHashMap<>(), new IdentityHashMap<>(), List.of(),
                Set.of(), new LinkedHashMap<>(),
                ComparisonCatalog.of(ModuleBodies.none()),
                SiteNumbering.of(NumberingIdentity.forThePlanOfNothing()), Methods.NONE,
                new IdentityHashMap<>(), ArmReplacements.NONE, Map.of(), Map.of(), List.of(),
                new IdentityHashMap<>(), WalkRewrites.NONE);

        /**
         * Whether one run of the behavior can pass {@code node} more than once.
         *
         * <p>What decides whether a set is enough to say what a run did. A recording holds that a
         * place was passed and not how many times it was, so two facts recorded about a place a run
         * passes twice cannot be told from two facts about one passing — and a statement about
         * several places meeting is about their meeting once, which such a recording cannot answer.
         *
         * <p>Inherited downwards, so a node this is false of stands under nothing this is true of.
         * That is what lets one question asked at a meeting answer for everything the meeting names.
         */
        public boolean mayRepeat(Core node) {
            return mayRepeat.contains(node);
        }

        /**
         * The arms of {@code node}, in the order the emitter emits them, or null where this node has
         * none.
         *
         * <p>Positional and parallel to {@link #probesOf}, and longer in what it can say: every arm
         * is here whether or not a run through it could be recorded. A reader counting what rows are
         * owed wants the probed ones and can ask each; a reader judging what an arm declares wants
         * the arm, which is the one this has and the other does not.
         */
        public ControlPlace.Arm[] armsOf(Core node) {
            return armsByNode.get(node);
        }

        /**
         * Which way {@code which} coming out {@code result} is, or empty where this plan numbered
         * nothing there. {@code which} is a comparison of these bodies, or an application whose
         * answer this plan records.
         *
         * <p>The only maker of one of these, and what pairs the construct with the address a run
         * through it is recorded at. The two are separate questions and one plan answers both, so a
         * caller never holds an outcome whose site was issued for some other construct.
         */
        public Optional<ControlPlace.Outcome> outcomeOf(ConstructOccurrence which,
                                                        boolean result) {
            AnswerSite answered = answersByApplication.get(which);
            Optional<ConditionOutcomeSite> at = answered != null
                    ? Optional.of(answered.index()) : emissionSiteOf(which);
            return at.map(site -> new ControlPlace.Outcome(which, site, result));
        }

        /**
         * Where a run is seen bringing the node {@code node} out {@code held}: at the application
         * that answers there, where one does, and otherwise at the comparison it is — or empty
         * where the plan records neither.
         *
         * <p>The application first. A comparison an application answers at is the code of the
         * operation applied, which the model states nothing of, and what a run through it comes
         * to is the application's answer: this plan placed the answer there because that node is
         * what the operation answers ({@link #applicationAnsweringAt}). Answered here once, so
         * that two readers of one node never name two constructs for it.
         *
         * <p>Of the value with what it stands as set aside, which is the node either was placed
         * at.
         */
        public Optional<ControlPlace.Outcome> outcomeAt(Core node, boolean held) {
            Core e = Core.withoutStanding(node);
            Optional<ControlPlace.Outcome> answered = applicationAnsweringAt(e)
                    .flatMap(application -> outcomeOf(application, held));
            if (answered.isPresent() || !(e instanceof Core.Binary)) {
                return answered;
            }
            return comparisons.occurrenceAt(e).filter(this::instruments)
                    .flatMap(site -> outcomeOf(site, held));
        }

        /**
         * Whether this plan numbered any site a run can be recorded at.
         *
         * <p>Not whether it numbered anything. A body whose every arm answers {@code unreachable}
         * has arms, and control points for them, and no site at all — so a reader asking this to
         * find out whether there is anything to be about would skip exactly the bodies a claim is
         * made in.
         *
         * <p>A place an application's answer is recorded at is one such site, beside the arms and
         * comparisons: a body whose only condition is what {@code List.any(x -> x, xs)} answers has
         * no arm and no comparison of its own, and its answer is still recorded. So is a walk: a
         * body whose only loop is a fold has nothing else to record, and entering it still is.
         */
        public boolean hasNoProbes() {
            return sites.isEmpty() && answersByNode.isEmpty() && walks.isEmpty();
        }

        /** The probe numbers of {@code node}'s arms, in the order the emitter emits them, or null
         * where this node has none. An entry is {@link #NO_SITE} where that arm answers nothing.
         *
         * <p>Arms only, and positional. A comparison's site is not in here and must not be put in
         * here: the emitter and the readers index this array by an arm's place among its siblings,
         * and anything else in it lights a neighbour's probe. */
        public int[] probesOf(Core node) {
            return byNode.get(node);
        }

        /**
         * Where a comparison's value is recorded, for a comparison that has such a site.
         *
         * <p>Empty is an ordinary answer. What gets a site is decided from the shape of the code —
         * every comparison of a guard's condition — while whether a line is drawn on one is decided
         * later and from more: a comparison the partition reads nothing off keeps its site and nobody
         * asks about it. The emitter walks comparisons in both cases and asks this of each.
         */
        public Optional<ConditionOutcomeSite> emissionSiteOf(ConstructOccurrence which) {
            return Optional.ofNullable(byComparison.get(ofThisPlan(which)));
        }

        /**
         * {@code which}, where it is a comparison this plan is about.
         *
         * <p>The one place a name from outside is turned away, because it is the one thing every
         * question below cannot tell for itself. A comparison this plan numbers no site for and one
         * belonging to another module both come back with no site, and they are not the same thing:
         * the first is an answer about this module and the second is a question that was never
         * about it. Answered alike, a reading of one module joins to another module's comparison
         * and says nothing about either — which is what naming an occurrence was for.
         */
        private ConstructOccurrence ofThisPlan(ConstructOccurrence which) {
            if (!comparisons.holds(which)) {
                throw new IllegalArgumentException(
                        "this plan is not about " + which + "; it holds "
                                + comparisons.all().size() + " comparisons of its own");
            }
            return which;
        }

        /**
         * Whether this plan instruments {@code which}, which is what a reader asking about runs
         * wants to know before it asks anything else.
         *
         * <p>Named here rather than spelled as "it has a site" wherever it is wanted. Every reader
         * that files something under a comparison a run could be observed at asks this, and four of
         * them working it out from the site each time are four places that can come to ask it
         * differently — which is the shape this whole reading was written against.
         */
        public boolean instruments(ConstructOccurrence which) {
            return byComparison.containsKey(ofThisPlan(which));
        }

        /**
         * The arms of one behavior, which is what a branch measure counts: those in its own body and
         * those in the methods it calls, each as owed by this behavior.
         *
         * <p>A method is one body with one set of probes however many behaviors call it, so a place
         * in it is physically once and is owed by each of them. What is handed back is the place with
         * its obligation made this behavior's, so two behaviors that call one method owe two items
         * over one probe, and a row that passes the arm answers for the behavior it was written for
         * and not for every behavior that shares it.
         */
        public List<ArmSite> arms(String behavior) {
            return sites.stream()
                    .filter(site -> methods.owes(behavior, site.body()))
                    .filter(ArmSite.class::isInstance).map(ArmSite.class::cast)
                    .map(site -> site.ownedBy(behavior))
                    .toList();
        }

        /**
         * The comparisons of one behavior, which is what a reader sending somebody to one asks for.
         *
         * <p>Beside {@link #arms} and not among it. A comparison stops as soon as its answer is
         * settled, so which arm a row landed in does not say which comparison ran — a measure over
         * arms that took one of these would be counting a place its denominator was never about.
         */
        public List<ComparisonSite> comparisons(String behavior) {
            return sites.stream()
                    .filter(site -> methods.owes(behavior, site.body()))
                    .filter(ComparisonSite.class::isInstance).map(ComparisonSite.class::cast)
                    .map(site -> site.ownedBy(behavior))
                    .toList();
        }
    }

    /**
     * The sites of every behavior body in one module, numbered in the order the bodies are declared
     * and, within one, in the order the arms are written — the numbering being decided here.
     *
     * <p>The only way to a plan of a module, and asked in one place: the check that holds the
     * bodies asks it, keeps what comes back, and hands that to every reader. There is no second way
     * in that takes a numbering already issued and walks the bodies again to meet it — a plan is
     * filed by which {@code Core} objects were put in it, so one made anywhere but where those
     * objects are held is an index into a graph its holder is not the owner of.
     */
    public static Plan of(ModuleBodies of, DecisionSources decisions, SuppliedRules supplied,
                          DeclarationNewtypes newtypes, TheWalk theWalk) {
        Walked walked = walked(of, decisions, supplied, newtypes, theWalk);
        return asPlan(walked,
                walked.walk().numbering.finish(of.module(), walked.executable()));
    }

    /**
     * What one walk of a module's bodies found, before its numbers mean places.
     *
     * <p>Held apart from the plan because the two ways in differ in one step and share the rest.
     * Which step is the whole of what this change is about: whether the numbers this walk handed
     * out are what decides the numbering, or are held against a numbering already decided. Written
     * as a walk that takes what to do next, the step would be a call nothing reading the compiled
     * classes could see, and who may decide a numbering is held by reading them.
     */
    private record Walked(ComparisonCatalog comparisons, Walk walk,
                          Map<String, ExecutableIdentity> executable,
                          Methods methods) { }

    private static Walked walked(ModuleBodies of, DecisionSources decisions,
                                 SuppliedRules supplied, DeclarationNewtypes newtypes,
                                 TheWalk theWalk) {
        // Which comparisons there are is not this walk's to decide. Asked here and answered once,
        // so that what gets a number and what a line is drawn on are the same collection read twice
        // rather than two descents that happen to agree.
        ComparisonCatalog comparisons = ComparisonCatalog.of(of);
        Walk walk = new Walk(of.module(), comparisons, decisions, supplied, newtypes, theWalk);
        Map<String, ExecutableIdentity> executable = new LinkedHashMap<>();
        for (Map.Entry<String, Core> body : of.bodies().entrySet()) {
            walk.behavior(body.getKey(), body.getValue());
            // What the body does, beside where its places are. A numbering is two numberings when
            // the numbers address different places, and it is two when the code at those places
            // does different things; neither half says the other.
            //
            // Off the addresses the walk just took, rather than taking them again: where a body's
            // places are is one answer, and a second descent for it would be a second.
            executable.put(body.getKey(), ExecutableIdentity.of(body.getValue(),
                    Binders.of(of.module(), walk.places)));
        }
        // The methods after the behaviors, so what a behavior's numbers are does not move with which
        // values it happens to call. A method is walked as a body of its own, and which behaviors
        // owe its places is settled below, off who calls it. A value is handed nothing, so every
        // walk in one is part of working out one value, and none is rewritten.
        walk.walksAreRewritten = false;
        for (Map.Entry<String, Core> method : of.methods().entrySet()) {
            walk.behavior(method.getKey(), method.getValue());
            executable.put(method.getKey(), ExecutableIdentity.of(method.getValue(),
                    Binders.of(of.module(), walk.places)));
        }
        // And the helpers a run passes through, last, for the same reason: their comparisons alone,
        // which no behavior owes and a caller's reading holds its rows to.
        for (Map.Entry<String, Core> passage : of.passages().entrySet()) {
            walk.passage(passage.getKey(), passage.getValue());
            executable.put(passage.getKey(), ExecutableIdentity.of(passage.getValue(),
                    Binders.of(of.module(), walk.places)));
        }
        // The walks after every other place, so the numbers the arms and the conditions were
        // given do not move with which loops a body holds.
        walk.numberTheWalks();
        return new Walked(comparisons, walk, executable, Methods.of(of));
    }

    /**
     * What the walk found, with its numbers read back as places of {@code numbering}.
     *
     * <p>One direction and one moment: nothing before this could have made an address, and nothing
     * after it sees a number.
     */
    private static Plan asPlan(Walked found, SiteNumbering numbering) {
        ComparisonCatalog comparisons = found.comparisons();
        Walk walk = found.walk();
        // One occurrence per arm the walk made, whoever asks for it. A site of an arm and the arms
        // of its fork are the same place, and they are the same value: made twice, the two would be
        // two answers about one arm, and every reader below would be free to have either.
        IdentityHashMap<DraftArm, ControlPlace.Arm> issued = new IdentityHashMap<>();
        List<Site> sites = new ArrayList<>();
        for (DraftSite draft : walk.sites) {
            sites.add(switch (draft) {
                case DraftArmSite arm -> new ArmSite(arm.behavior(), arm.outcome(),
                        placeOf(arm.arm(), numbering, issued), arm.ordinal(),
                        arm.obligation(), arm.owesARow());
                case DraftComparisonSite compared -> new ComparisonSite(compared.behavior(),
                        compared.outcome(), compared.at(),
                        numbering.outcome(compared.raw()), compared.ordinal(),
                        compared.obligation());
            });
        }
        List<GuardRef> guards = new ArrayList<>();
        for (DraftGuard draft : walk.guards) {
            guards.add(new GuardRef(draft.behavior(), draft.origin(), draft.decided(),
                    armAt(numbering, draft.whereThen()), armAt(numbering, draft.whereElse()),
                    draft.at()));
        }
        Map<ConstructOccurrence, ConditionOutcomeSite> byComparison = new LinkedHashMap<>();
        walk.byComparison.forEach((which, raw) ->
                byComparison.put(which, numbering.outcome(raw)));
        IdentityHashMap<Core, ControlPlace.Arm[]> armsByNode = new IdentityHashMap<>();
        walk.armsByNode.forEach((node, arms) -> {
            ControlPlace.Arm[] here = new ControlPlace.Arm[arms.length];
            for (int i = 0; i < arms.length; i++) {
                here[i] = placeOf(arms[i], numbering, issued);
            }
            armsByNode.put(node, here);
        });
        List<AnsweredAt> answered = walk.answers.values().stream()
                .map(draft -> new AnsweredAt(draft.node(), new AnswerSite(draft.body(),
                        draft.application(), draft.writtenAt(),
                        numbering.outcome(draft.raw()))))
                .toList();
        // The siblings with their ways read back as places, through the same issue as the arms
        // above, so a way and an arm of the plan are one place and not two that agree.
        SequencedMap<Integer, ArmReplacements.AtSite> bySite = new LinkedHashMap<>();
        walk.replacements.forEach((site, draft) -> {
            Map<Integer, ArmReplacements.Sibling> siblings = new LinkedHashMap<>();
            draft.siblings().forEach((with, sibling) -> {
                ArmReplacements.Differs differs = sibling.differs().placed(numbering, issued);
                siblings.put(with, sibling.notCarried().isPresent()
                        ? new ArmReplacements.Sibling.NotCarried(sibling.notCarried().get(),
                                differs)
                        : new ArmReplacements.Sibling.Carried(differs));
            });
            bySite.put(site, new ArmReplacements.AtSite(draft.fork(), draft.part(), siblings));
        });
        Map<String, ArmReplacements.Differs> oneValue = new LinkedHashMap<>();
        walk.oneValue.forEach((body, differs) ->
                oneValue.put(body, differs.placed(numbering, issued)));
        List<WalkSite> walks = new ArrayList<>();
        IdentityHashMap<Core, Plan.WalkedAt> walksByNode = new IdentityHashMap<>();
        SequencedMap<Integer, WalkRewrites.AtWalk> walkSites = new LinkedHashMap<>();
        for (DraftWalk draft : walk.walks) {
            WalkProbe at = numbering.walk(draft.raw());
            walks.add(new WalkSite(draft.body(), draft.walk(), at, draft.writtenHere(),
                    List.copyOf(walk.separators.getOrDefault(draft.body(), Set.of())),
                    namedAtAWalk(draft.call(), ofTheBody(walk, draft.body()), comparisons),
                    fieldsReadAt(draft.call()), draft.inputsRead(), draft.dependenciesRead(),
                    draft.over()));
            walksByNode.put(draft.call(), new Plan.WalkedAt(at, draft.walk(),
                    draft.listArgument()));
            walkSites.put(draft.raw(), new WalkRewrites.AtWalk(draft.walk(), at, draft.theSame(),
                    draft.overAFixedList(), draft.notCarried()));
        }
        return new Plan(List.copyOf(sites), List.copyOf(guards), walk.byNode,
                byComparison, armsByNode, answered, walk.mayRepeat, Map.copyOf(walk.reachedAt),
                comparisons, numbering, found.methods(), walk.carried,
                new ArmReplacements(bySite), oneValue, walk.armsAsWritten, walks, walksByNode,
                new WalkRewrites(walkSites));
    }

    /** The arm {@code raw} addresses, where an arm was numbered at all. */
    private static Optional<ArmProbe> armAt(SiteNumbering numbering, java.util.OptionalInt raw) {
        return raw.isPresent() ? Optional.of(numbering.arm(raw.getAsInt())) : Optional.empty();
    }

    /**
     * The place {@code draft} is, made once however many readers of it there are.
     *
     * <p>Kept by the draft's identity and not by what it holds. Two arms of one shape are two
     * places, and what is wanted here is the occurrence this draft became rather than the one some
     * draft equal to it did.
     */
    private static ControlPlace.Arm placeOf(
            DraftArm draft, SiteNumbering numbering,
            IdentityHashMap<DraftArm, ControlPlace.Arm> issued) {
        return issued.computeIfAbsent(draft, each -> new ControlPlace.Arm(
                each.arm(), armAt(numbering, each.raw()), each.anchor()));
    }

    /**
     * One site as the walk has it, before there is a numbering for its number to be a place of.
     *
     * <p>The walk carries numbers because it is what makes the numbering: what a number means is
     * fixed by every place still to be reached and by what the bodies do, so no address of it can
     * exist until the walk is over. The numbers become places once, at {@link #of}, and the
     * places are what everything downstream is handed.
     *
     * <p>Two kinds and not one with the arm's half left optional. What a site of an arm has that a
     * site of a comparison has not is the arm, and a draft carrying one only sometimes would be a
     * draft whose readers ask whether it is there.
     *
     * <p>Nothing is declared here for the two to share. What is made of a draft is made in a switch
     * over which kind it is, so a name held in common would be a way of reading one without knowing
     * that — and the parts that go into a site are not the same parts.
     */
    private sealed interface DraftSite {
    }

    /**
     * A site of one arm, and the arm it is a site of.
     *
     * <p>The two are made in one act, where the arm is, and the arm is carried from it rather
     * than paired up afterwards by the number they share. A number is what the emitter records at,
     * and reading it back to find the place a site is about would be that correspondence worked out
     * again by whoever needed it.
     */
    private record DraftArmSite(DraftArm arm, String behavior, SourceOutcome.Arm outcome,
                                int ordinal, Obligation obligation, boolean owesARow)
            implements DraftSite {}

    /** A site of one comparison, which no arm stands at. */
    private record DraftComparisonSite(String behavior, SourceOutcome.Compared outcome, Citation at,
                                       int raw, int ordinal, Obligation obligation)
            implements DraftSite {}

    /** Where one application's answer is recorded, as the walk has it, and the node it is
     *  recorded at. */
    private record DraftAnswer(Core node, String body, ConstructOccurrence application,
                               Citation writtenAt, int raw) {}

    /**
     * One place an answer is recorded, and the node the emitter records it at.
     *
     * <p>A pair and not two maps, because the plan is handed these in the order the walk met them
     * and asked for them two ways: by node, which is what the emitter walks, and in that order,
     * which is what a reader listing them reads. Handed as a map by node, the order would be the
     * order nodes hash in, which changes from run to run.
     */
    record AnsweredAt(Core node, AnswerSite site) {}

    /** One arm as the walk has it: which arm it is, and the number its place was given where the
     *  emitter records one. */
    private record DraftArm(ArmOccurrence arm, java.util.OptionalInt raw,
                            ArmReportAnchor anchor) {

        boolean isMeasured() {
            return raw.isPresent();
        }
    }

    /**
     * Where two programs could answer differently, as the walk has it: each way a list of the arms
     * it goes through, before those arms are places.
     */
    private record DraftDiffers(boolean always, List<List<DraftArm>> ways) {

        static final DraftDiffers ALWAYS = new DraftDiffers(true, List.of());

        ArmReplacements.Differs placed(SiteNumbering numbering,
                                       IdentityHashMap<DraftArm, ControlPlace.Arm> issued) {
            if (always) {
                return ArmReplacements.Differs.ALWAYS;
            }
            List<List<ControlPlace.Arm>> out = new ArrayList<>();
            for (List<DraftArm> way : ways) {
                out.add(way.stream().map(arm -> placeOf(arm, numbering, issued)).toList());
            }
            return new ArmReplacements.Differs(false, out);
        }
    }

    /** One sibling as the walk has it: why it is not carried, where it is not, and where it parts
     *  from the arm. */
    private record DraftSibling(Optional<ArmReplacements.Sibling.Why> notCarried,
                                DraftDiffers differs) {}

    /** One numbered arm and its siblings as the walk has them. */
    private record DraftAtSite(SourceConstructOrigin fork, int part,
                               SequencedMap<Integer, DraftSibling> siblings) {}

    /** One answer a body can come to, and the arms on the way to it. */
    private record Leaf(Core answer, List<DraftArm> way) {}

    /**
     * One walk as the walk over the bodies has it: the call the loop is emitted for, where it is,
     * and which rewrites the source shows are the walk under another spelling. Numbered once every
     * other place has been ({@link Walk#numberTheWalks}), and then {@code raw} is its number.
     */
    private record DraftWalk(Core.Call call, int listArgument, String body,
                             SourceConstructOrigin walk, NodeAddress at, boolean writtenHere, Set<WalkRewrite> theSame,
                             boolean overAFixedList, Optional<NotCarriedReason> notCarried,
                             Optional<List<String>> over, List<String> inputsRead,
                             List<ValueName.Behavior> dependenciesRead, int raw) {

        DraftWalk numbered(int number) {
            return new DraftWalk(call, listArgument, body, walk, at, writtenHere, theSame,
                    overAFixedList, notCarried, over, inputsRead, dependenciesRead, number);
        }
    }

    /** The two arms of one {@code if} as the walk has them. */
    private record DraftGuard(String behavior, SourceConstructOrigin origin, DecidedBy decided,
                              java.util.OptionalInt whereThen, java.util.OptionalInt whereElse,
                              SourcePos at) {}

    private static final class Walk {

        private final List<DraftSite> sites = new ArrayList<>();
        /** What hands the numbers out, and says what each addresses in the same act. */
        private final SiteNumbering.Building numbering = SiteNumbering.begin();
        /** Where the places of the body being walked are. Made per body, since a path is a way down
         *  from one body's root and means a different place in every other. */
        private NodeAddresses places;
        private final List<DraftGuard> guards = new ArrayList<>();
        private final IdentityHashMap<Core, int[]> byNode = new IdentityHashMap<>();
        private final Map<ConstructOccurrence, Integer> byComparison = new LinkedHashMap<>();
        /** Where the answer of each application of an operation the model states is recorded, by
         *  the application, in the order the walk met them. */
        private final Map<ConstructOccurrence, DraftAnswer> answers = new LinkedHashMap<>();
        /** The copy the node the walk is at stands in, as the nearest node above it that says. */
        private OccurrenceLineage standingIn = OccurrenceLineage.ORIGINAL;
        private final IdentityHashMap<Core, DraftArm[]> armsByNode = new IdentityHashMap<>();
        private final IdentityHashMap<Core, int[][]> carried = new IdentityHashMap<>();
        private final SequencedMap<Integer, DraftAtSite> replacements = new LinkedHashMap<>();
        /** The arms of each fork the walk has passed, which is what a way through a body down to
         *  one of its answers goes through. */
        private final IdentityHashMap<Core, List<Core>> forkBodies = new IdentityHashMap<>();
        /** What each subtree does, built once and only for the subtrees two of which may be one,
         *  under the binders of the body it is in. */
        private final IdentityHashMap<Core, ExecutableIdentity> identities =
                new IdentityHashMap<>();
        /** For each body, where it could answer other than one value. */
        private final Map<String, DraftDiffers> oneValue = new LinkedHashMap<>();
        /** What every arm met means, measured or not. */
        private final Map<AsWritten, SourceOutcome.Arm> armsAsWritten = new LinkedHashMap<>();
        /** How many nodes each subtree an arm's size was asked of is, counted once: an arm holding
         *  a chain of conditions holds every arm further down it. */
        private final IdentityHashMap<Core, Integer> sizes = new IdentityHashMap<>();
        /** Which node each fork of these bodies is, so that the one place forks are recognised is
         *  the one place two of them being one can be refused. */
        private final Map<ConstructOccurrence, Core> forks = new LinkedHashMap<>();
        /** Where the fork of each place this walk numbered is, by that number. What a report about
         *  an arm of a fork nobody here wrote asks for, and the only thing the numbers are for. */
        private final Map<Integer, Citation> reachedAt = new LinkedHashMap<>();
        /** The reading of the body being walked, which every question about a node in it is asked
         *  of. Rooted at the body because what a name reads is settled by what bound it. */
        private NormalReturn answering = NormalReturn.ofBody(null);
        /** The nodes one run can pass more than once. Kept by identity, like everything else here:
         *  two arms that look the same are equal records and this is about this one. */
        private final java.util.Set<Core> mayRepeat =
                java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        /** Whether the walk is somewhere a run may come back to. Held rather than passed down
         *  because every node below such a place is one, which is what makes it a state of the walk
         *  and not a property of the call. */
        private boolean repeating;
        /** The bindings a copy of one of the language's operations opens with that hold a value it
         *  was handed, as the walk passes them. */
        private final Set<BindingId> handed = new HashSet<>();
        /** The outcomes that carry nothing of their own. What each of them means is settled with
         *  the construct beside it, so one instance stands for every occurrence. */
        private static final SourceOutcome.Arm HELD =
                new SourceOutcome.Held(new SourceOutcome.HeldBy.Condition());
        private static final SourceOutcome.Arm FAILED =
                new SourceOutcome.Failed(new SourceOutcome.FailedBy.Condition());
        private static final SourceOutcome.Arm BUILT =
                new SourceOutcome.Held(new SourceOutcome.HeldBy.Construction());
        /** Which nodes are comparisons, which this walk asks rather than reads off their shape. */
        private final ComparisonCatalog comparisons;
        private String behavior;
        private int ordinal;
        /**
         * What the places this walk reaches are addressed by in a report, counted across the whole
         * plan and never reused.
         *
         * <p>An address and not an identity. Which arm an arm is is {@link ArmOccurrence}, which
         * the tree answers; this is what a report about an arm of a fork no source here wrote has
         * instead of a file to point at, and it means a place only together with whose plan
         * counted it.
         *
         * <p>Counted over the places that get one, which are the arms whose fork no reader can
         * open. An arm reported at the file its fork is written in is reported at a construct, so
         * a number for it would be one nothing can ask about and a table entry nothing can reach.
         */
        private int controls;

        private final DecisionSources decisions;
        private final SuppliedRules supplied;
        /** The library's one loop, which says which calls are walks and where their arguments are. */
        private final TheWalk theWalk;
        /** The walks met, in the order the walk over the bodies met them. */
        private List<DraftWalk> walks = new ArrayList<>();
        /** Whether a walk met in the body being walked is one a rewrite is asked of: in a
         *  behavior's body, and not in a value's. */
        private boolean walksAreRewritten = true;
        /** What each body parts strings at, where it writes the separator out, in the order met. */
        private final Map<String, Set<String>> separators = new LinkedHashMap<>();
        /** What each body writes out on one side of a comparison, in the order met. */
        private final Map<String, Set<NamedValue>> named = new LinkedHashMap<>();
        /** What each body writes out anywhere, in the order met. */
        private final Map<String, Set<NamedValue>> mentioned = new LinkedHashMap<>();
        /** What each name of the body being walked is bound to by a {@code let}, by the time the walk
         *  passes it, which is what says whether reading the name reads something a run is handed
         *  ({@link #closed}). */
        private final Map<BindingId, Core> boundTo = new HashMap<>();

        /** What each part of the body being walked {@linkplain #isHanded is handed}, as far as a walk
         *  asked. */
        private final Map<Core, Handed> isHandedBy = new IdentityHashMap<>();

        /** The type of what arrived at each parameter of a lambda in force where the walk stands,
         *  by the binding the source wrote: of the copy or the function value the walk is in. */
        private final Map<BindingId, Type> arrivedAt = new HashMap<>();

        /** Every name the body being walked binds somewhere inside it, which a parameter of the body
         *  is not. */
        private final Set<BindingId> boundInTheBody = new HashSet<>();
        /** Whether each of those values reads nothing a run is handed, worked out once a walk asks
         *  and kept: a name read by several walks is one value. */
        private final Map<BindingId, Boolean> closedNames = new HashMap<>();

        /** Whose plan this is. Carried because an arm of a fork nobody here wrote is reported at
         *  the place this compilation reached it, and a number counted within one plan addresses
         *  nothing without the module it was counted in. */
        private final String module;

        /** Which declarations are one value wearing a name, which is what says whether reading a
         *  field is a step into the input or the value itself. */
        private final DeclarationNewtypes newtypes;

        Walk(String module, ComparisonCatalog comparisons, DecisionSources decisions,
             SuppliedRules supplied, DeclarationNewtypes newtypes, TheWalk theWalk) {
            this.module = module;
            this.newtypes = newtypes;
            this.comparisons = comparisons;
            this.decisions = decisions;
            this.supplied = supplied;
            this.theWalk = theWalk;
        }

        /**
         * Which rule the fork {@code fork}, standing in the copies {@code within}, decides by. Not
         * said where a parameter of a lambda it rests on is not known to have been handed no
         * function: another application of that lambda may have handed it another.
         */
        private DecidedBy decidedAt(SourceConstructOrigin fork, List<BindingOwner> within) {
            return decisions.at(fork).lambdaParameters().stream().allMatch(this::isData)
                    ? CoverageSites.decidedAt(fork, within, decisions, supplied)
                    : DecidedBy.NOT_SAID;
        }

        /** Walks where {@code binders} hold what is of {@code types}. What was in force is again
         *  after it: a copy of a lambda may stand inside another of the same one. */
        private void where(List<Core.Binder> binders, List<Type> types, Runnable walk) {
            List<Type> outer = new ArrayList<>();
            for (int i = 0; i < binders.size(); i++) {
                outer.add(arrivedAt.put(supplied.asWritten(binders.get(i).binding()),
                        types.get(i)));
            }
            walk.run();
            for (int i = 0; i < binders.size(); i++) {
                BindingId written = supplied.asWritten(binders.get(i).binding());
                if (outer.get(i) == null) {
                    arrivedAt.remove(written);
                } else {
                    arrivedAt.put(written, outer.get(i));
                }
            }
        }

        /** Whether what arrived at {@code parameter} is known to hold no function. A function an
         *  expansion was handed is bound to nothing, so there nothing says so. */
        private boolean isData(BindingId parameter) {
            Type type = arrivedAt.get(parameter);
            return type != null && !Type.holdsAFunction(type);
        }

        /** A number for every walk met, in the order they were met, after every other place. */
        void numberTheWalks() {
            List<DraftWalk> numbered = new ArrayList<>();
            for (DraftWalk draft : walks) {
                numbered.add(draft.numbered(numbering.number(new SiteAddress.Walk(draft.at()))));
            }
            walks = numbered;
        }

        /**
         * {@code call}, kept as a walk where it is one the tree that runs carries as a loop: a fold
         * from the head of its list, or a build. Whether its step runs where it stands decides only
         * whether the walk can be run rewritten. A step handed over as a value is applied inside
         * the loop around the call, so the walk's switch is its own whichever way the step is
         * run.
         */
        private void walkIfOne(Core.Call call) {
            if (!call.isWalk(theWalk) || !walksAreRewritten) {
                return;
            }
            // A step that is never applied is run by nothing, and there is nothing to rewrite.
            if (!call.runsAsALoop(theWalk)) {
                return;
            }
            Core.Block step = call.stepRunWhereItStands(theWalk);
            // A walk that reads nothing a run is handed answers one value on every run, and either
            // rewrite of it answers one value too: changing it is changing a constant, which no
            // input can tell apart from the walk unless every row already does.
            if (closed(call)) {
                return;
            }
            if (!call.origin().isWritten()) {
                throw new IllegalStateException("a walk at " + call.pos() + " carries no call the"
                        + " source wrote, and a rewrite of it would be of nothing an author wrote");
            }
            int listArgument = call.fn() instanceof Core.Emitted ? 1 : theWalk.container();
            Core walked = call.args().get(listArgument);
            // A walk over what a set or a map lists goes in an order the language leaves
            // unspecified, so its first element and the step before another are no element and no
            // step the model names: a row telling either rewrite apart would turn on that order.
            if (listsWhatHasNoOrder(walked)) {
                return;
            }
            Set<WalkRewrite> theSame = EnumSet.noneOf(WalkRewrite.class);
            // A list that holds one element or none on every run is walked no further than its
            // first: both rewrites leave such a walk as it is.
            if (AtMostOneElement.holds(walked, boundTo::get)) {
                theSame.addAll(EnumSet.allOf(WalkRewrite.class));
            }
            // A step that never reads what it carries is handed the seed to no effect.
            if (step != null
                    && !reads(step.body(), step.params().get(theWalk.accumulator()).binding())) {
                theSame.add(WalkRewrite.STEPS_FROM_THE_SEED);
            }
            walks.add(new DraftWalk(call, listArgument, behavior, call.origin(), places.of(call),
                    Citation.of(call.pos()) instanceof Citation.Written, theSame, closed(walked),
                    Optional.empty(), listHeldAs(walked), inputsRead(call), dependenciesRead(call), -1));
        }

        /**
         * The names of the parameters of the body that {@code e} reads, through the names the body
         * binds: what a walk's list and step are made of, and so what a row changes to change
         * what the walk observes.
         */
        private List<String> inputsRead(Core e) {
            return List.copyOf(isHanded(e).inputs());
        }

        /**
         * The behaviors that {@code e} reaches, through the names the body binds: what a walk
         * goes over where it is what a dependency answers. Kept apart from the parameters, which
         * are names of this body, as a behavior is named by its module and its name.
         */
        private List<ValueName.Behavior> dependenciesRead(Core e) {
            return List.copyOf(isHanded(e).behaviors());
        }

        /** What a run is handed that an expression reads, each in the order it is met. */
        private record Handed(Set<String> inputs, Set<ValueName.Behavior> behaviors) {
            private static final Handed NOTHING = new Handed(Set.of(), Set.of());

            /** This and {@code next} after it, which is one of them where that says it all. */
            private Handed then(Handed next) {
                if (inputs.containsAll(next.inputs) && behaviors.containsAll(next.behaviors)) {
                    return this;
                }
                if (this == NOTHING) {
                    return next;
                }
                Set<String> allInputs = new LinkedHashSet<>(inputs);
                allInputs.addAll(next.inputs);
                Set<ValueName.Behavior> allBehaviors = new LinkedHashSet<>(behaviors);
                allBehaviors.addAll(next.behaviors);
                return new Handed(allInputs, allBehaviors);
            }
        }

        /** What {@code e} is handed, worked out once for each part of the body: the walks in it
         *  stand one inside another, and each asks this of all it holds. */
        private Handed isHanded(Core e) {
            Handed before = isHandedBy.get(e);
            if (before != null) {
                return before;
            }
            Handed[] all = {Handed.NOTHING};
            Core plain = Core.withoutStanding(e);
            if (plain instanceof Core.Call call
                    && call.fn() instanceof Core.Reached.OfDeclaration reached
                    && reached.name().denotes() instanceof ValueName.Behavior behavior) {
                all[0] = new Handed(Set.of(), Set.of(behavior));
            }
            if (plain instanceof Core.Read read) {
                Core bound = boundTo.get(read.binding());
                if (bound != null) {
                    all[0] = isHanded(bound);
                } else if (!boundInTheBody.contains(read.binding())) {
                    all[0] = new Handed(Set.of(read.name()), Set.of());
                }
            }
            // A walk is asked of before what it holds is passed, and what is kept of a name bound
            // in it is asked again by the walks where that name is bound outside.
            if (plain instanceof Core.LetIn let) {
                boundTo.putIfAbsent(let.binder().binding(), let.value());
            }
            Core.forEachChild(e, child -> all[0] = all[0].then(isHanded(child)));
            isHandedBy.put(e, all[0]);
            return all[0];
        }

        /**
         * The location of the input that {@code e} is, where it is one: a parameter of the body, a
         * name bound to one, or a field of one. A list the body made or filtered is not, and a
         * helper's parameter is not one of this body's.
         */
        private Optional<List<String>> listHeldAs(Core e) {
            Core plain = Core.withoutStanding(e);
            if (plain instanceof Core.Read read) {
                Core bound = boundTo.get(read.binding());
                if (bound != null) {
                    return listHeldAs(bound);
                }
                // Bound by nothing in the body: a parameter of it.
                return boundInTheBody.contains(read.binding()) ? Optional.empty()
                        : Optional.of(List.of(read.name()));
            }
            if (plain instanceof Core.FieldAccess access) {
                // A newtype's own value is the value under it and no step, as every other reader of
                // a location takes it ({@link Location#isStep}).
                if (!Location.isStep(access.target().type(), access.field(), newtypes)) {
                    return listHeldAs(access.target());
                }
                return listHeldAs(access.target()).map(path -> {
                    List<String> longer = new ArrayList<>(path);
                    longer.add(access.field());
                    return List.copyOf(longer);
                });
            }
            return Optional.empty();
        }

        /**
         * Whether {@code e} reads nothing a run is handed: every name it reads is bound inside it,
         * or bound outside it to a value that reads nothing a run is handed either, and no call in
         * it reaches a behavior, whose answer arrives from outside.
         *
         * <p>Answered no where it cannot tell: a name bound inside {@code e} by a construct this
         * does not collect reads as one bound outside, and a walk that is asked about though it
         * could have been left out costs a search and decides nothing wrongly.
         */
        private boolean closed(Core e) {
            Set<BindingId> inside = new HashSet<>();
            Core.bindersIn(e, inside);
            return closedUnder(e, inside);
        }

        private boolean closedUnder(Core e, Set<BindingId> inside) {
            if (e instanceof Core.Read read && !inside.contains(read.binding())
                    && !closedName(read.binding())) {
                return false;
            }
            if (e instanceof Core.Call call && reachesABehavior(call)) {
                return false;
            }
            if (e instanceof Core.Apply apply && !closedUnder(apply.fn(), inside)) {
                return false;
            }
            boolean[] all = {true};
            Core.forEachChild(e, child -> all[0] = all[0] && closedUnder(child, inside));
            return all[0];
        }

        /**
         * Whether the order of the list {@code e} answers is one the language leaves unspecified: it
         * is what listing a set or a map answers, or a list made of one that is, however it was
         * bound or worked on. Only ordering it ({@link Kernel#LIST_SORT}) gives it an order again.
         *
         * <p>A list-typed node has the order of the lists it is made of, and a node of any other
         * type has none to speak of: a function handed to {@code List.map} is not a list its answer
         * is ordered by, and what a {@code let} binds is the order of its body only where the body
         * reads it, which the name it was bound to says.
         */
        private boolean listsWhatHasNoOrder(Core e) {
            Core plain = Core.withoutStanding(e);
            if (plain instanceof Core.Read read) {
                Core bound = boundTo.get(read.binding());
                return bound != null && listsWhatHasNoOrder(bound);
            }
            if (!(plain.type() instanceof Type.ListOf)) {
                return false;
            }
            if (plain instanceof Core.Call call
                    && call.fn() instanceof Core.Reached.OfKernel(var _, Kernel kernel)) {
                if (kernel.listsInNoOrder()) {
                    return true;
                }
                if (kernel == Kernel.LIST_SORT) {
                    return false;
                }
            }
            if (plain instanceof Core.LetIn let) {
                return listsWhatHasNoOrder(let.body());
            }
            boolean[] any = {false};
            Core.forEachChild(plain, child -> any[0] = any[0] || listsWhatHasNoOrder(child));
            return any[0];
        }

        /** Whether {@code name} is bound by a {@code let} to a value that reads nothing a run is
         *  handed. A parameter, and anything else no {@code let} the walk passed binds, is not. */
        private boolean closedName(BindingId name) {
            Boolean known = closedNames.get(name);
            if (known != null) {
                return known;
            }
            Core value = boundTo.get(name);
            // Not closed while its own value is being read, so a name reaching itself is not.
            closedNames.put(name, false);
            boolean closed = value != null && closed(value);
            closedNames.put(name, closed);
            return closed;
        }

        /** Whether {@code call} reaches a behavior, whose answer a run stands in or injects. */
        private static boolean reachesABehavior(Core.Call call) {
            return call.fn() instanceof Core.Reached.OfDeclaration declared
                    && declared.reaches() instanceof Core.Reaches.ABehavior;
        }

        void behavior(String name, Core body) {
            this.behavior = name;
            this.ordinal = 0;
            this.answering = NormalReturn.ofBody(body);
            // Where each place of this body is, worked out before anything is numbered: a number is
            // handed out for a place, and this is what says which place that is in something a
            // second walk of the same body also arrives at.
            this.places = NodeAddresses.of(name, body);
            this.standingIn = OccurrenceLineage.ORIGINAL;
            this.identities.clear();
            this.boundTo.clear();
            this.isHandedBy.clear();
            this.closedNames.clear();
            this.boundInTheBody.clear();
            Core.bindersIn(body, boundInTheBody);
            walk(body, true);
            oneValue.put(name, fromOneValue(body));
        }

        /**
         * A helper's method a run passes through, with its comparisons numbered and nothing else.
         *
         * <p>Its arms are no behavior's: the method is one however many calls run it, and which
         * call a fork in it was decided for is not a question this walk can answer. A comparison
         * is numbered for the run that got an answer out of it, and the caller's reading is what
         * says which of its calls that was.
         *
         * <p>Every node of it is one a run may pass again: the method calls itself.
         */
        void passage(String name, Core body) {
            this.behavior = name;
            this.ordinal = 0;
            this.answering = NormalReturn.ofBody(body);
            this.places = NodeAddresses.of(name, body);
            this.standingIn = OccurrenceLineage.ORIGINAL;
            this.identities.clear();
            comparisonsIn(body, true);
        }

        private void comparisonsIn(Core e, boolean reachable) {
            boolean inside = reachable && answers(e);
            mayRepeat.add(e);
            switch (e) {
                case Core.PreservedCall p -> throw p.unexpectedIn("coverage numbering");
                case Core.MaterialisedValue m -> throw new IllegalStateException(
                        "the tree that runs builds a value by calling it, and this is a build of one"
                                + " in the tree an analysis reads: " + m.value());
                case Core.FieldProjection p -> throw p.unexpectedIn("coverage numbering");
                case Core.Binary b -> {
                    number(b, inside);
                    Core.forEachChild(b, child -> comparisonsIn(child, inside));
                }
                // A function the call never applies is not emitted, as in a behavior's body.
                case Core.Call c -> {
                    for (int i = 0; i < c.args().size(); i++) {
                        comparisonsIn(c.args().get(i), inside && !c.omitsFunctionBody(i));
                    }
                }
                default -> Core.forEachChild(e, child -> comparisonsIn(child, inside));
            }
        }

        /**
         * Where {@code body} could answer other than one value: the ways to an answer that is not
         * the same on every run, and to an answer that is not the first one that is.
         *
         * <p>A body whose every other way the rules close answers that one value. Which value is
         * not worked out here: a run of the body came to it, and that run is what says.
         */
        private DraftDiffers fromOneValue(Core body) {
            List<Leaf> leaves = new ArrayList<>();
            if (!leaves(body, List.of(), leaves)) {
                return DraftDiffers.ALWAYS;
            }
            Leaf one = null;
            for (Leaf leaf : leaves) {
                if (sameOnEveryRun(leaf.answer())) {
                    one = leaf;
                    break;
                }
            }
            if (one == null) {
                return DraftDiffers.ALWAYS;
            }
            List<List<DraftArm>> ways = new ArrayList<>();
            for (Leaf leaf : leaves) {
                if (!sameOnEveryRun(leaf.answer()) || !sameAs(leaf.answer(), one.answer())) {
                    if (leaf.way().isEmpty()) {
                        return DraftDiffers.ALWAYS;
                    }
                    ways.add(leaf.way());
                }
            }
            return new DraftDiffers(false, ways);
        }

        /**
         * Where {@code arm} could answer otherwise than {@code sibling} does: the ways through the
         * arm to an answer that is not the sibling's.
         */
        private DraftDiffers differs(Core arm, Core sibling) {
            List<Leaf> leaves = new ArrayList<>();
            if (!leaves(arm, List.of(), leaves)) {
                return DraftDiffers.ALWAYS;
            }
            List<List<DraftArm>> ways = new ArrayList<>();
            for (Leaf leaf : leaves) {
                if (!sameAs(leaf.answer(), sibling)) {
                    if (leaf.way().isEmpty()) {
                        return DraftDiffers.ALWAYS;
                    }
                    ways.add(leaf.way());
                }
            }
            return new DraftDiffers(false, ways);
        }

        /**
         * Every answer {@code e} can come to, each with the arms on the way to it: down every arm
         * of a fork this walk has passed, and down what a {@code let} answers with. Anything else
         * is an answer of its own. False where there are more of them than
         * {@link #MOST_ANSWERS_A_PROOF_READS}, which leaves the proof unmade rather than made over
         * part of the answers.
         */
        private boolean leaves(Core e, List<DraftArm> way, List<Leaf> out) {
            Core plain = Core.withoutStanding(e);
            List<Core> bodies = forkBodies.get(plain);
            DraftArm[] arms = armsByNode.get(plain);
            if (bodies != null && arms != null && arms.length == bodies.size()) {
                for (int i = 0; i < bodies.size(); i++) {
                    List<DraftArm> further = new ArrayList<>(way);
                    further.add(arms[i]);
                    if (!leaves(bodies.get(i), further, out)) {
                        return false;
                    }
                }
                return true;
            }
            if (plain instanceof Core.LetIn let) {
                return leaves(let.body(), way, out);
            }
            out.add(new Leaf(e, List.copyOf(way)));
            return out.size() <= MOST_ANSWERS_A_PROOF_READS;
        }

        /** Whether two subtrees do the same thing: one size, and then what each does. */
        private boolean sameAs(Core a, Core b) {
            return a == b || (nodesIn(a) == nodesIn(b) && identity(a).equals(identity(b)));
        }

        private ExecutableIdentity identity(Core e) {
            return identities.computeIfAbsent(e,
                    each -> ExecutableIdentity.of(each, Binders.of(module, places)));
        }

        /**
         * Whether {@code e} comes to the same value on every run, however the body was entered and
         * whatever its dependencies answer.
         *
         * <p>Asked of what each kind of node is, with no default: a value reaches a body from
         * outside by more than a name — a dependency's answer arrives as a call, and a function
         * value as an application — so what a node does with the run is a question for each kind,
         * and a kind added later is a decision this has to make rather than one it makes by
         * falling through. Narrow on purpose. A literal, and what is built or computed from
         * literals alone, is the same on every run; everything that calls, applies, reads, binds
         * or branches is not said to be, which leaves some answers that are always one value
         * unproven and proves none that are not.
         */
        private static boolean sameOnEveryRun(Core e) {
            return switch (e) {
                case Core.Int _, Core.Decimal _, Core.Str _, Core.Bool _, Core.Temporal _,
                     Core.UnitValue _, Core.OptionNone _ -> true;
                case Core.Neg _, Core.FieldAccess _, Core.Binary _, Core.ListLit _,
                     Core.OptionSome _, Core.Tuple _, Core.TupleGet _, Core.Construct _,
                     Core.Widen _ -> {
                    boolean[] all = {true};
                    Core.forEachChild(e, child -> all[0] = all[0] && sameOnEveryRun(child));
                    yield all[0];
                }
                case Core.Read _, Core.Call _, Core.PreservedCall _, Core.Apply _,
                     Core.MaterialisedValue _, Core.FieldProjection _, Core.Block _, Core.If _,
                     Core.IfConstructed _, Core.LetIn _, Core.Match _, Core.Unreachable _ -> false;
            };
        }

        /**
         * One node, after asking whether it is where an operation the model applies answers.
         *
         * <p>Asked of every node on the way down and before what is under it, because what tells an
         * application's answer from the code it is made of is the copy the node stands in against
         * the copy its parent stands in — and that is only in hand on the way down.
         */
        private void walk(Core e, boolean reachable) {
            OccurrenceLineage outer = standingIn;
            Stands stands = standsIn(e);
            if (stands != null) {
                if (reachable && answers(e)) {
                    answerOf(e, stands.answering(), stands.lineage(), outer);
                }
                standingIn = stands.lineage();
            }
            descend(e, reachable);
            standingIn = outer;
        }

        /**
         * The copy a node stands in, and the node under it whose value is the node's.
         *
         * <p>Two facts and not one, because a copy is found at one node and answers at another. The
         * bindings an operation's copy opens with are where the walk meets the copy, and what the
         * application answers is the value of what they bind it around — which is where a run is on
         * the stack with the answer, and which may be a comparison the plan already watches.
         */
        private record Stands(Core answering, OccurrenceLineage lineage) {}

        /**
         * Where {@code e}'s answer is worked out, if {@code e} is the node an application of one of
         * the language's operations answers at and the model states that application.
         *
         * <p>Two shapes, both answering a truth. An operation the library implements in the
         * language is copied into the body where it is applied, and nothing in the tree that runs
         * is the application itself: the copy is found where it is entered, and its answer is
         * recorded at the node inside the copy's bindings whose value it is ({@link #standsIn}).
         * One the runtime implements stays a call, and the call is the application.
         *
         * <p>Where a reader is sent is where the copy was found ({@code found}), which is where the
         * application is written. The node the answer is worked out at is the operation's own
         * code, and a place there is a place in the library.
         *
         * <p>Only where the model states the application. One written inside another operation's
         * own body is copied once per application of that operation, and the model states none of
         * them ({@link ModelOccurrence#statedAt}) — a rule is never read off one, so a run through
         * one is nothing a rule can be held to.
         *
         * <p>A node that is itself a comparison this plan numbers is recorded at the comparison's
         * place. The two are one value at one place, and a second number for it would be a place
         * the emitter writes twice. Which is what the answer of an operation whose code compares is:
         * the copy's comparison is where the run has the answer, and the application is recorded
         * there with it.
         *
         * <p>Only the copies opened inside the last closure the node applies. A closure handed to
         * an operation is applied inside that operation's copy, so a node can open both — and what
         * it answers is the closure's answer, not the operation's: {@code List.map} answers a list,
         * and the truth an element's closure answers is the application written in the closure.
         */
        private void answerOf(Core found, Core e, OccurrenceLineage mine,
                              OccurrenceLineage outer) {
            if (!Type.BOOL.equals(e.type())) {
                return;
            }
            List<OccurrenceLineage.Expansion> copies = opened(mine, outer);
            for (int at = copies.size() - 1; at >= 0; at--) {
                if (copies.get(at).at() instanceof ExpansionSite.Supplied) {
                    copies = copies.subList(at + 1, copies.size());
                    break;
                }
            }
            List<ConstructOccurrence> applications = new ArrayList<>();
            for (OccurrenceLineage.Expansion opened : copies) {
                if (opened.expanded() instanceof ValueName.Stdlib.Operation
                        && opened.at() instanceof ExpansionSite.Written written) {
                    applications.add(new ConstructOccurrence(written.origin(), opened.within()));
                }
            }
            if (e instanceof Core.Call call && (call.isAWrittenCallOfABehaviorAnsweringATruth()
                    || (call.fn() instanceof Core.Reached reached
                    && reached.denotes() instanceof ValueName.Stdlib.Operation
                    && call.occurrence().isWritten()))) {
                applications.add(call.occurrence());
            }
            applications.removeIf(each -> ModelOccurrence.statedAt(each).isEmpty());
            if (applications.isEmpty()) {
                return;
            }
            // One at most. An application the model states stands in the model's code, and what
            // stands inside another operation's copy is code the model states nothing of — so two
            // that the model both states cannot open at one node.
            if (applications.size() > 1) {
                throw new IllegalStateException("the applications " + applications
                        + " answer at one node of `" + behavior + "`; an application the model"
                        + " states is never inside the copy of another");
            }
            ConstructOccurrence application = applications.get(0);
            if (answers.containsKey(application)) {
                throw new IllegalStateException("the application " + application
                        + " answers at two nodes of `" + behavior + "`; an application is copied"
                        + " into a body once");
            }
            Integer raw = null;
            if (e instanceof Core.Binary binary) {
                ConstructOccurrence compared = comparisons.occurrenceAt(binary).orElse(null);
                if (compared != null) {
                    number(binary, true);
                    raw = byComparison.get(compared);
                }
            }
            if (raw == null) {
                raw = numbering.number(new SiteAddress.ConditionOutcome(places.of(e)));
            }
            answers.put(application,
                    new DraftAnswer(e, behavior, application, Citation.of(found.pos()), raw));
        }

        /**
         * The node one walk step stands at, as the copy it stands in: read where the node carries
         * one, and through the binding that opens a copy of one of the language's operations to
         * what answers for it.
         *
         * <p>Null where nothing on the way says. A name, a literal or a value built from parts stand
         * in whatever copy their parent stands in, and say nothing of it themselves. So does a
         * widening: it is a node of its own, standing as another type, and the node it holds is
         * where the value an application answers is on the stack — asked next, against the copy
         * the widening's parent stands in.
         *
         * <p>And so does every other binding. Which copy a binding is part of is what owns its
         * binder, so the binding an operation's copy opens with — its parameters bound to what the
         * application handed it — is the copy and is looked through. A binding an author wrote is
         * not: its value is its body's, and looked through, the copy its body opens would be read
         * as opened at the author's {@code let}, and what the application answered would be put
         * where the {@code let} is written.
         *
         * <p>The node the bindings are looked through to is the one the copy answers at: the value
         * of a binding is its body's, and the copy's own bindings stand around the code that works
         * the answer out.
         */
        private static Stands standsIn(Core e) {
            Core at = e;
            while (true) {
                switch (at) {
                    case Core.LetIn let when opensACopyOfAnOperation(let) -> at = let.body();
                    case Core.Widen _ -> {
                        return null;
                    }
                    default -> {
                        ConstructOccurrence occurrence = ACopyOfAnApplication.occurrenceOf(at);
                        return occurrence == null || !occurrence.isWritten() ? null
                                : new Stands(at, occurrence.lineage());
                    }
                }
            }
        }

        /** Whether {@code let} binds what an application of one of the language's operations
         *  handed the copy of it, which is the binding that copy opens with. */
        private static boolean opensACopyOfAnOperation(Core.LetIn let) {
            return ACopyOfAnApplication.ofACopyOfAnOperation(let);
        }

        /**
         * The copies {@code mine} stands in that {@code outer} does not, outermost first: the
         * copies a node entered that its parent was not in.
         */
        private static List<OccurrenceLineage.Expansion> opened(OccurrenceLineage mine,
                                                                OccurrenceLineage outer) {
            Set<OccurrenceLineage> already = new HashSet<>();
            for (OccurrenceLineage each = outer; ; each = within(each)) {
                already.add(each);
                if (each instanceof OccurrenceLineage.Original) {
                    break;
                }
            }
            List<OccurrenceLineage.Expansion> out = new ArrayList<>();
            for (OccurrenceLineage each = mine; !already.contains(each); each = within(each)) {
                if (each instanceof OccurrenceLineage.Expansion copy) {
                    out.add(0, copy);
                }
                if (each instanceof OccurrenceLineage.Original) {
                    break;
                }
            }
            return out;
        }

        private static OccurrenceLineage within(OccurrenceLineage lineage) {
            return switch (lineage) {
                case OccurrenceLineage.Original original -> original;
                case OccurrenceLineage.Expansion copy -> copy.within();
                case OccurrenceLineage.Materialisation built -> built.within();
            };
        }

        /**
         * One arm, or {@link #NO_SITE} where no row that stands can be in it.
         *
         * <p>Three things have to hold. The arm has to be able to answer a value; it has to stand
         * somewhere a row can get to — an arm of a {@code match} written after a binding that aborts
         * is a fork nothing reaches, however ordinary the arm itself looks; and the condition above
         * it has to be able to come out its way, since a fork on something the reading settles to one
         * truth sends every run down one arm and leaves the other an arm nothing enters. A row that
         * gets as far as an {@code unreachable} is E1911 and states nothing, so an arm only such a
         * row could go through is an arm no row will ever be recorded in.
         */
        // The `unreachable` above is the language's own word, not this method's `reachable`.
        @SuppressWarnings("InvalidParam")
        private DraftArm armOf(SourceOutcome.Arm outcome, Core owner,
                               ConstructOccurrence fork, int part, Core arm,
                               boolean reachable,
                               DecidedBy decided) {
            SourceConstructOrigin origin = fork.origin();
            ArmOccurrence which = new ArmOccurrence(fork, part);
            // What a report about this arm points at, settled here for the reason ArmReportAnchor
            // gives. The fork's own coordinate is what says which of the two it is — an arm's body
            // is what lowering rewrites and carries whatever position it was built from, so it is
            // the fork that is asked and not the arm.
            ArmReportAnchor anchor = anchorOf(owner, origin);
            // What the arm means, before whether it is measured is asked: a rewrite can name it as
            // the sibling it answers as either way. A helper spliced in twice meets one arm twice,
            // and an arm that meant two things at two calls would be two arms under one name.
            SourceOutcome.Arm before =
                    armsAsWritten.putIfAbsent(new AsWritten(origin, part), outcome);
            if (before != null && !before.equals(outcome)) {
                throw new IllegalStateException("arm " + part + " of " + origin + " is " + before
                        + " where one call reaches it and " + outcome + " where another does");
            }
            // The arm is made either way. Whether a run through it can be recorded is the second
            // question and only the probe turns on it — an arm nothing could record is still an arm,
            // and the readings that judge one need to be able to name it.
            if (!(reachable && answers(arm) && answering.mayEnter(owner, part))
                    || restatesWhatItWasHanded(owner)) {
                return new DraftArm(which, java.util.OptionalInt.empty(), anchor);
            }
            // Asked before the place is numbered, so that a tree nothing wrote is refused for being
            // that rather than for whatever the numbering noticed about it first.
            written(origin, owner);
            DraftArm draft = new DraftArm(which,
                    java.util.OptionalInt.of(
                            numbering.number(new SiteAddress.Arm(places.of(owner), part))),
                    anchor);
            // The site of the arm, holding the arm rather than the number they share. One act, so
            // there is no moment at which a site exists and which place it is about is still to be
            // worked out.
            sites.add(new DraftArmSite(draft, behavior, outcome, ordinal++,
                    new Obligation(behavior, origin, part, decided), owesARow(fork)));
            return draft;
        }

        /**
         * Whether a row is owed through the arms of {@code fork}.
         *
         * <p>A fork inside a copy of the language's own operation is a place a run is recorded at
         * and is read as one, and it is no decision of the model's unless the model made it: the
         * fork is settled by nothing but a rule ({@link DecisionSource.Supplied#byTheirVerdict}),
         * and the model is the one who handed the operation that rule
         * ({@link ModelOccurrence#calledByTheModel}), as it does {@code List.filter} a predicate.
         * A fork the operation settles itself, as {@code List.take} does at its own count or
         * {@code List.distinctBy} does from what it has gathered, owes no row, and neither does one
         * a library operation handed its own rule, as {@code Map.intersection} hands
         * {@code Map.filterEntries} — a row there would be a row for how the library happens to be
         * written.
         *
         * <p>Two questions, one of the declaration and one of the occurrence, because neither
         * answers for the other: the declaration says what settles its fork and says nothing of who
         * handed it the rule.
         *
         * <p>Asked once, where the arm is numbered, and carried on the site: it is a fact about the
         * fork and not about the behavior that reaches it.
         */
        private boolean owesARow(ConstructOccurrence fork) {
            return ModelOccurrence.statedAt(fork).isPresent()
                    || (decisions.at(fork.origin()) instanceof DecisionSource.Supplied by
                            && by.byTheirVerdict() && ModelOccurrence.calledByTheModel(fork));
        }

        /**
         * Whether {@code fork} is an operation of the language forking on the truth it was handed,
         * which is no way of its own.
         *
         * <p>{@code Bool.not} is written as a fork on its argument. Each way through it is a way
         * the truth handed to it came out, which is the caller's truth and is where the caller
         * decides by it — so {@code Bool.not(p)} and {@code p == false} are one condition, and
         * rewriting an arm of the operation would be rewriting the caller's own fork a second time.
         * It is left unnumbered, so neither a row nor a rewrite is asked of it.
         *
         * <p>A fork an operation draws a line of its own at, as {@code Int.max} compares its two
         * arguments, stays numbered: no row is owed through it ({@link ArmSite#owesARow}), and a
         * rewrite of it is another program the model could have been.
         */
        private boolean restatesWhatItWasHanded(Core fork) {
            if (!(Core.withoutStanding(fork) instanceof Core.If iff)
                    || ModelOccurrence.statedAt(iff.occurrence()).isPresent()
                    || !(iff.occurrence().lineage() instanceof OccurrenceLineage.Expansion copy
                            && copy.expanded() instanceof ValueName.Stdlib.Operation)) {
                return false;
            }
            // What the operation was handed: a binding its copy opens with, of a value from
            // outside it. A value the copy works out itself, or one its own closures are handed,
            // is a line it draws.
            return Core.withoutStanding(iff.cond()) instanceof Core.Read read
                    && handed.contains(read.binding());
        }

        /** Whether {@code let} binds a value an operation's copy was handed: one that reads nothing
         *  the copy itself binds. */
        private static boolean handsInWhatTheCopyWasGiven(Core.LetIn let) {
            return opensACopyOfAnOperation(let)
                    && !readsABindingOf(let.value(), let.binder().binding().owner());
        }

        private static boolean readsABindingOf(Core e, BindingOwner owner) {
            if (Core.withoutStanding(e) instanceof Core.Read read
                    && read.binding().owner().equals(owner)) {
                return true;
            }
            boolean[] found = {false};
            Core.forEachChild(e, child -> found[0] = found[0] || readsABindingOf(child, owner));
            return found[0];
        }

        /**
         * What a report about an arm of {@code fork} points at.
         *
         * <p>Asked of the position and answered without keeping it. Whether the code is written
         * somewhere a reader holds is what a position already says, and it is the one question
         * about it that survives the code moving: a fork written in a file this compilation holds
         * goes on being one wherever in the file it ends up. So this is the last thing read off the
         * position, and what comes out says which of the two questions a report asks later.
         *
         * <p>Where the answer is an address of this plan, the address is issued here and the place
         * it addresses is written down in the same act. So there is one number per place a report
         * can ask about and none for the arms whose fork a reader can go and open, and the position
         * is read off the fork once — a second reading of it to fill the table would be the same
         * question asked again for an answer that was already in hand.
         */
        private ArmReportAnchor anchorOf(Core fork, SourceConstructOrigin origin) {
            Citation where = Citation.of(fork.pos());
            if (where instanceof Citation.Written && origin.isWritten()) {
                return new ArmReportAnchor.WhereItIsWritten(origin);
            }
            int address = controls++;
            reachedAt.put(address, where);
            return new ArmReportAnchor.WhereItWasReached(module, address);
        }

        /**
         * The arms of one fork, and the one place a fork of these bodies is recognised.
         *
         * <p>Which is why the refusal is here. Everything below tells one decision from another by
         * which fork it is of, and takes that off the node it is standing at — so two nodes
         * answering with one fork is two decisions read as one, and a path that goes one way in the
         * first and the other way in the second is dropped for settling a condition twice. Nothing
         * further down can notice: the path is gone rather than refused, and every reader is joining
         * on a name that came back the same.
         *
         * <p>Asked of every fork and not of the ones with arms a run could be recorded in. What the
         * copies of a fork have to be is told apart, and whether anything instruments them is a
         * later question about each.
         */
        private void arms(Core fork, ConstructOccurrence which, DraftArm[] arms) {
            Core already = forks.putIfAbsent(which, fork);
            // A node the walk arrives at twice is one fork, and says the same thing the second
            // time. Two nodes are two.
            if (already != null && already != fork) {
                throw new IllegalStateException("two forks of one body stand at " + which
                        + ": " + already.pos() + " and " + fork.pos()
                        + "; a copy of a fork is told from the fork it copies or the two are"
                        + " one decision");
            }
            // And that each arm says it is the arm it stands at. Which arm an arm is is where it
            // stands in its fork, and what is filed here is read back by position — the emitter
            // takes an arm's probe by its place among its siblings, and every reader that names an
            // arm takes the name off the same array. Said in two places and held in neither, the
            // two would be free to come apart under an edit to this walk, and an arm would go on
            // being reported and reasoned about under the name of its neighbour.
            for (int part = 0; part < arms.length; part++) {
                ArmOccurrence says = arms[part].arm();
                if (!says.equals(new ArmOccurrence(which, part))) {
                    throw new IllegalStateException("the arm standing at part " + part + " of "
                            + which + " says it is " + says
                            + "; an arm is named by where it stands in its fork");
                }
            }
            armsByNode.put(fork, arms);
        }

        /**
         * Which siblings each numbered arm of {@code fork} can be run with in its place, and which
         * of them the classes carry.
         *
         * <p>A sibling whose expression is {@code unreachable} is not one: answering with it is
         * every row through the arm stopping, which no rewrite worth asking about is. Nor is one
         * that does what the arm does, read apart from where each is written: answering as it is
         * answering as the arm, and nothing could tell the two apart. A sibling that
         * reads the name its own arm gives the value cannot stand anywhere else. And a fork whose
         * siblings, carried in every arm, would grow it by more than {@link #MOST_NODES_A_FORK_CARRIES}
         * carries none of them.
         *
         * @param names what each arm calls the value it was entered with, null where it calls it
         *              nothing
         */
        private void replacements(Core fork, SourceConstructOrigin origin, DraftArm[] arms,
                                  List<Core> bodies, List<BindingId> names) {
            // Kept for the forks around this one: an answer of theirs reached through this fork is
            // one of these arms' answers.
            forkBodies.put(fork, List.copyOf(bodies));
            List<Integer> candidates = new ArrayList<>();
            int size = 0;
            for (int part = 0; part < bodies.size(); part++) {
                if (!(Core.withoutStanding(bodies.get(part)) instanceof Core.Unreachable)) {
                    candidates.add(part);
                    size += nodesIn(bodies.get(part));
                }
            }
            // A sibling that reads the name its own arm gives the value cannot stand anywhere
            // else: that name stands for nothing there, so it is no program the body could be
            // written as. Asked once of each sibling, since it is the sibling's and not the arm's.
            boolean[] readsItsOwnName = new boolean[bodies.size()];
            for (int sibling : candidates) {
                BindingId own = names.get(sibling);
                readsItsOwnName[sibling] = own != null && reads(bodies.get(sibling), own);
            }
            boolean tooLarge = (long) size * (arms.length - 1) > MOST_NODES_A_FORK_CARRIES;
            int[][] carriedHere = new int[arms.length][];
            for (int part = 0; part < arms.length; part++) {
                // Only an arm a run is recorded in has a switch in front of it: nothing else is
                // an arm a row is in, so nothing else is an arm a row could notice being replaced.
                if (!arms[part].isMeasured()) {
                    carriedHere[part] = new int[0];
                    continue;
                }
                List<Integer> carriedParts = new ArrayList<>();
                SequencedMap<Integer, DraftSibling> siblings = new LinkedHashMap<>();
                List<Integer> asked = new ArrayList<>(List.of(part));
                for (int sibling : candidates) {
                    // Two siblings that do the same thing are one rewrite of the arm, asked once.
                    if (readsItsOwnName[sibling] || asked.stream().anyMatch(other ->
                            sameAs(bodies.get(other), bodies.get(sibling)))) {
                        continue;
                    }
                    asked.add(sibling);
                    // An arm whose every answer is what the sibling answers is the sibling under
                    // another place, and answering as it is answering as itself: no row could tell
                    // the two apart, so it is no rewrite to ask a row about.
                    DraftDiffers differs = differs(bodies.get(part), bodies.get(sibling));
                    if (!differs.always() && differs.ways().isEmpty()) {
                        continue;
                    }
                    if (tooLarge) {
                        siblings.put(sibling, new DraftSibling(
                                Optional.of(new ArmReplacements.Sibling.Why.PastWhatAForkCarries(
                                        WorkFigure.NODES_A_FORK_CARRIES.at(
                                                MOST_NODES_A_FORK_CARRIES))), differs));
                    } else {
                        siblings.put(sibling, new DraftSibling(Optional.empty(), differs));
                        carriedParts.add(sibling);
                    }
                }
                carriedHere[part] = carriedParts.stream().mapToInt(Integer::intValue).toArray();
                if (!siblings.isEmpty()) {
                    replacements.put(arms[part].raw().getAsInt(),
                            new DraftAtSite(origin, part, siblings));
                }
            }
            carried.put(fork, carriedHere);
        }

        /** Whether {@code e} reads {@code binding} anywhere under it. */
        private static boolean reads(Core e, BindingId binding) {
            if (e instanceof Core.Read r && r.binding().equals(binding)) {
                return true;
            }
            boolean[] found = {false};
            Core.forEachChild(e, child -> found[0] = found[0] || reads(child, binding));
            return found[0];
        }

        /** How many nodes {@code e} is, which is what carrying it once more costs. */
        private int nodesIn(Core e) {
            Integer known = sizes.get(e);
            if (known != null) {
                return known;
            }
            int[] count = {1};
            Core.forEachChild(e, child -> count[0] += nodesIn(child));
            sizes.put(e, count[0]);
            return count[0];
        }

        /** The probe numbers of {@code arms}, in their order, {@link #NO_SITE} where an arm has
         *  none. What the emitter indexes and what the branch measure counts. */
        private static int[] probesOf(DraftArm... arms) {
            int[] out = new int[arms.length];
            for (int i = 0; i < arms.length; i++) {
                out[i] = arms[i].raw().orElse(NO_SITE);
            }
            return out;
        }

        /**
         * Whether {@code e} answers a value, asked of the reading of the body it stands in.
         *
         * <p>The walk asks this of every node it passes and of every arm it makes, and the answer is
         * read off the whole subtree — so the reading settles every occurrence in the body once and
         * the walk asks it rather than reading a subtree again per node.
         */
        private boolean answers(Core e) {
            return answering.at(e);
        }

        private int comparisonSite(SourceOutcome.Compared outcome, Core owner,
                                   SourceConstructOrigin origin, DecidedBy decided) {
            written(origin, owner);
            int raw = numbering.number(new SiteAddress.ConditionOutcome(places.of(owner)));
            sites.add(new DraftComparisonSite(behavior, outcome, Citation.of(owner.pos()), raw,
                    ordinal++, new Obligation(behavior, origin, 0, decided)));
            return raw;
        }

        private void written(SourceConstructOrigin origin, Core owner) {
            // Said here because this is where anything is numbered, and the rule is about numbering
            // rather than about comparisons: an arm of a fork nothing wrote is as much a row nobody
            // can be owed as a comparison of one. Stated for the comparisons alone, it left the arms
            // to be refused further down by whatever noticed first — which was the pair check on
            // `Site`, saying something true about the pair and nothing about the tree.
            if (!origin.isWritten()) {
                throw new IllegalStateException("a construct with no source wrote it is being "
                        + "numbered at " + owner.pos()
                        + "; a tree rebuilt for an analysis is not the tree that runs");
            }
        }

        /**
         * Written out rather than reusing {@link Core#forEachChild}: what is being numbered is a
         * {@code Case} and an {@code ElseArm}, which are not {@code Core} and so are not children the
         * generic walk hands over. The switch is exhaustive on purpose — a node added to the IR should
         * stop here and be decided about, not fall silently into a default and go uncounted.
         *
         * <p>Every fork is registered in {@link Plan#byNode} whether or not it is numbered. The
         * emitter generates the bytecode of a body that aborts as it generates any other, and asks
         * this plan for the arms of each fork it meets while doing so; a fork the plan has no entry
         * for stops that generation, which is what makes an omission loud. What a fork nothing
         * reaches has is an entry of {@link #NO_SITE}s — the structure, without the obligation.
         *
         * @param reachable whether a row that stands can get this far. It cannot get past something
         *                  that aborts, so nothing below such a point is a fork a row takes: the row
         *                  that would take it is E1911 and states nothing
         */
        private void descend(Core e, boolean reachable) {
            // Everything below this node is reached by way of the node, so what the node cannot do
            // nothing inside it can do either.
            boolean inside = reachable && answers(e);
            if (repeating) {
                mayRepeat.add(e);
            }
            // The slots this node has, taken one at a time below. The walk decides something at
            // each of them and so descends them itself; what it may not also do is be a second
            // answer to which slots there are.
            CoreStructure.Children structural = CoreStructure.Children.of(e);
            switch (e) {
                // What the body writes out where it makes a value is named as what it compares
                // with is, after it: a limit written where a record is made reaches the comparison
                // through the data, and no comparison of the body writes it.
                case Core.Int _, Core.Decimal _, Core.Str _ ->
                        mentioned.computeIfAbsent(behavior, _ -> new LinkedHashSet<>())
                                .add(namedBy(e));
                case Core.Bool _, Core.Temporal _, Core.Read _, Core.UnitValue _,
                     Core.OptionNone _ -> { }
                // A leaf, and one holding no fork. Whether the arm it stands in is an arm to cover is
                // decided where that arm is made, not here.
                case Core.Unreachable _ -> { }
                // What a tree an analysis reads holds where a value is built. The tree that runs
                // holds the value's method and a call of it, so one arriving here is the wrong tree.
                case Core.MaterialisedValue m -> throw new IllegalStateException(
                        "the tree that runs builds a value by calling it, and this is a build of one"
                                + " in the tree an analysis reads: " + m.value());
                case Core.Neg n ->
                        walk(structural.take(new CoreStructure.Edge.NegOperand(), n.operand()),
                                inside);
                case Core.FieldAccess fa ->
                        walk(structural.take(new CoreStructure.Edge.FieldTarget(), fa.target()),
                                inside);
                // What reading a type's guarantees reaches a value by. The tree that runs reads a
                // field an access at a time, so one arriving here is the wrong tree.
                case Core.FieldProjection p -> throw p.unexpectedIn("coverage numbering");
                case Core.Binary b -> {
                    if (comparisons.occurrenceAt(b).isPresent()) {
                        nameWhatIsComparedWith(b.left());
                        nameWhatIsComparedWith(b.right());
                    }
                    number(b, inside);
                    walk(structural.take(new CoreStructure.Edge.BinaryLeft(), b.left()), inside);
                    walk(structural.take(new CoreStructure.Edge.BinaryRight(), b.right()), inside);
                }
                case Core.Call c -> {
                    // A function the call never applies is not emitted, so what is inside it is a
                    // fork with the structure and no site, like the forks below an abort.
                    for (int i = 0; i < c.args().size(); i++) {
                        walk(structural.take(new CoreStructure.Edge.CallArgument(i),
                                c.args().get(i)), inside && !c.omitsFunctionBody(i));
                    }
                    if (inside) {
                        walkIfOne(c);
                    }
                    if (c.fn() instanceof Core.Reached.OfKernel(var _, Kernel kernel)
                            && kernel == Kernel.STRING_SPLIT
                            && Core.withoutStanding(c.args().getFirst()) instanceof Core.Str sep) {
                        separators.computeIfAbsent(behavior, _ -> new LinkedHashSet<>())
                                .add(sep.value());
                    }
                }
                // What a representation kept standing for an analysis to read. Coverage is measured
                // over the tree that runs, which keeps none of these, so reaching one would mean this
                // count was taken over a tree nothing executes.
                case Core.PreservedCall p -> throw p.unexpectedIn("coverage numbering");
                case Core.Apply a -> {
                    // The binding what is applied is loaded from. Taken and not gone into: it is a
                    // name, so it numbers nothing and has nothing under it to number.
                    structural.take(new CoreStructure.Edge.AppliedFunction(), a.fn());
                    for (int i = 0; i < a.args().size(); i++) {
                        walk(structural.take(new CoreStructure.Edge.ApplyArgument(i),
                                a.args().get(i)), inside);
                    }
                }
                case Core.LetIn li -> {
                    walk(structural.take(new CoreStructure.Edge.LetValue(), li.value()), inside);
                    if (handsInWhatTheCopyWasGiven(li)) {
                        handed.add(li.binder().binding());
                    }
                    boundTo.put(li.binder().binding(), li.value());
                    Core body = structural.take(new CoreStructure.Edge.LetBody(), li.body());
                    where(List.of(li.binder()), List.of(li.bindType()), () -> walk(body, inside));
                }
                // A function value, and its arms are arms: what is written here runs when whatever
                // this is handed to applies it, and the rows that make that happen go through them.
                //
                // How many times it applies it is that caller's business and nothing here can say —
                // a comprehension applies one of these per element — so everything inside is a place
                // one run may come back to. Recorded rather than assumed anywhere else: what a set
                // of places can be asked turns on it.
                case Core.Block b -> {
                    boolean outside = repeating;
                    repeating = true;
                    Core body = structural.take(new CoreStructure.Edge.BlockBody(), b.body());
                    where(b.params(), b.paramTypes(), () -> walk(body, inside));
                    repeating = outside;
                }
                case Core.ListLit lit -> {
                    for (int i = 0; i < lit.elements().size(); i++) {
                        walk(structural.take(new CoreStructure.Edge.ListElement(i),
                                lit.elements().get(i)), inside);
                    }
                }
                case Core.OptionSome s ->
                        walk(structural.take(new CoreStructure.Edge.SomeValue(), s.value()),
                                inside);
                // Standing as a wider type decides nothing; what it holds is what runs.
                case Core.Widen w ->
                        walk(structural.take(new CoreStructure.Edge.WidenedValue(), w.value()),
                                inside);
                case Core.Tuple t -> {
                    for (int i = 0; i < t.elements().size(); i++) {
                        walk(structural.take(new CoreStructure.Edge.TupleElement(i),
                                t.elements().get(i)), inside);
                    }
                }
                case Core.TupleGet tg ->
                        walk(structural.take(new CoreStructure.Edge.TupleSource(), tg.tuple()),
                                inside);
                case Core.Construct nd -> {
                    for (int i = 0; i < nd.values().size(); i++) {
                        walk(structural.take(new CoreStructure.Edge.FieldValue(i),
                                nd.values().get(i).value()), inside);
                    }
                }
                case Core.If iff -> {
                    walk(structural.take(new CoreStructure.Edge.IfCondition(), iff.cond()),
                            inside);
                    // Which rule this fork decides by, taken before its arms are numbered: two
                    // calls of one library combinator are one fork inlined twice and are not one
                    // thing to cover, and what tells them apart is the rule each was handed.
                    DecidedBy decided =
                            decidedAt(iff.origin(), iff.expansion());
                    DraftArm then =
                            armOf(HELD, iff, iff.occurrence(), 0, iff.then(), inside, decided);
                    walk(structural.take(new CoreStructure.Edge.IfThen(), iff.then()), inside);
                    DraftArm els =
                            armOf(FAILED, iff, iff.occurrence(), 1, iff.els(), inside, decided);
                    walk(structural.take(new CoreStructure.Edge.IfElse(), iff.els()), inside);
                    byNode.put(iff, probesOf(then, els));
                    arms(iff, iff.occurrence(), new DraftArm[] {then, els});
                    replacements(iff, iff.origin(), new DraftArm[] {then, els},
                            List.of(iff.then(), iff.els()), Arrays.asList(null, null));
                    if (then.isMeasured() || els.isMeasured()) {
                        guards.add(new DraftGuard(behavior, iff.origin(), decided,
                                then.raw(), els.raw(), iff.pos()));
                    }
                }
                case Core.Match m -> {
                    nameCasesOf(m, named.computeIfAbsent(behavior, _ -> new LinkedHashSet<>()));
                    walk(structural.take(new CoreStructure.Edge.MatchScrutinee(), m.scrutinee()),
                            inside);
                    // What a `match` decides by is its subject, as an `if` decides by its condition.
                    // A subject the caller's rule answered is a decision the caller made, and its
                    // arms are one obligation per rule handed in.
                    DecidedBy decided =
                            decidedAt(m.origin(), m.expansion());
                    DraftArm[] arms = new DraftArm[m.cases().size()];
                    for (int i = 0; i < m.cases().size(); i++) {
                        Core.Case arm = m.cases().get(i);
                        arms[i] = armOf(matched(arm), m, m.occurrence(), i, arm.body(), inside,
                                decided);
                        walk(structural.take(new CoreStructure.Edge.MatchCase(i), arm.body()),
                                inside);
                    }
                    byNode.put(m, probesOf(arms));
                    arms(m, m.occurrence(), arms);
                    List<Core> bodies = new ArrayList<>();
                    List<BindingId> names = new ArrayList<>();
                    for (Core.Case arm : m.cases()) {
                        bodies.add(arm.body());
                        names.add(arm.binding().binder() == null ? null
                                : arm.binding().binder().binding());
                    }
                    replacements(m, m.origin(), arms, bodies, names);
                }
                case Core.IfConstructed ic -> {
                    // The construction the attempt tests. Taken as the one slot it is, and gone
                    // into a field at a time: what is numbered is inside the fields, and the
                    // construction itself is where the attempt's own arms are made below.
                    structural.take(new CoreStructure.Edge.ConstructedAttempt(), ic.construct());
                    // And the construction's own slots, taken from the same place: this is where
                    // the walk goes two levels at once, so it is where the slots of the level it
                    // passes through would go unvisited with nothing to say so.
                    CoreStructure.Children built =
                            CoreStructure.Children.of(ic.construct());
                    for (int i = 0; i < ic.construct().values().size(); i++) {
                        walk(built.take(new CoreStructure.Edge.FieldValue(i),
                                ic.construct().values().get(i).value()), inside);
                    }
                    built.requireExhausted();
                    // And what an attempted construction decides by is the value it is given.
                    DecidedBy decided =
                            decidedAt(ic.origin(), ic.expansion());
                    DraftArm[] arms = new DraftArm[1 + ic.els().size()];
                    arms[0] = armOf(BUILT, ic, ic.occurrence(), 0, ic.then(), inside, decided);
                    walk(structural.take(new CoreStructure.Edge.ConstructedThen(), ic.then()),
                            inside);
                    for (int i = 0; i < ic.els().size(); i++) {
                        Core.ElseArm arm = ic.els().get(i);
                        arms[i + 1] = armOf(refused(arm), ic, ic.occurrence(), i + 1,
                                arm.body(), inside, decided);
                        walk(structural.take(new CoreStructure.Edge.ConstructedElse(i),
                                arm.body()), inside);
                    }
                    byNode.put(ic, probesOf(arms));
                    arms(ic, ic.occurrence(), arms);
                    List<Core> bodies = new ArrayList<>();
                    List<BindingId> names = new ArrayList<>();
                    bodies.add(ic.then());
                    names.add(ic.binder() == null ? null : ic.binder().binding());
                    for (Core.ElseArm arm : ic.els()) {
                        bodies.add(arm.body());
                        names.add(null);
                    }
                    replacements(ic, ic.origin(), arms, bodies, names);
                }
            }
            // That the walk went to every slot the node has. A node kind that grows a child stops
            // the switch above from compiling; a case here that forgot to descend one stops nothing,
            // and what it leaves is a place the numbering never reaches and nothing to say so.
            structural.requireExhausted();
        }

        /** What a comparison writes out on {@code side}, kept for the body being walked. */
        private void nameWhatIsComparedWith(Core side) {
            NamedValue value = namedBy(side);
            if (value != null) {
                named.computeIfAbsent(behavior, _ -> new LinkedHashSet<>()).add(value);
            }
        }

        /**
         * One comparison, numbered where a run through it could be recorded.
         *
         * <p>Which nodes are comparisons is {@link ComparisonCatalog}'s answer and not this walk's.
         * Read off the shape of the node here, the numbering came out as the comparisons a fork
         * happened to be written around: a comparison given a name a line above the fork that tests
         * it, or written inside a function value handed to a combinator, is the same construct and
         * got no number, so nothing that joins on one could name it.
         *
         * <p>Deliberately wider than what gets read. Which comparisons a line is drawn on takes the
         * behavior's parameters and the module's symbols to answer, and neither is here — nor should
         * be. A plan's numbering has to be a function of the bodies alone, because the emitter builds
         * one plan and a measurement builds another and the two are the same numbering or the probes
         * mean nothing. A comparison no boundary is drawn on keeps a site nobody asks about, which
         * costs two instructions in a measuring build.
         *
         * @param inside whether a row that stands can get this far and what the comparison stands in
         *               answers a value. A comparison behind an abort is one no run reaches, and a
         *               site for it would be one the emitter lights on no run
         */
        private void number(Core.Binary comparison, boolean inside) {
            // Which comparison this node is, asked of the catalog, which is where that is decided.
            // Numbered once. A node reached twice is one comparison written once, and a second number
            // for it would be a site the emitter never lights — which is the shape of a real omission
            // and would be reported as one.
            ConstructOccurrence which = comparisons.occurrenceAt(comparison).orElse(null);
            if (!inside || which == null || byComparison.containsKey(which)) {
                return;
            }
            // Keyed on which comparison it is and not on what tests it. A condition can be an
            // application of a function parameter, and then the comparison is the caller's: two
            // predicates written separately are two lines, and one predicate handed to two calls is
            // one, neither of which a fork can say.
            byComparison.put(which,
                    comparisonSite(new SourceOutcome.Compared(comparison.op()), comparison,
                            comparison.origin(), DecidedBy.THE_DECLARATION));
        }

        private static SourceOutcome.Arm matched(Core.Case arm) {
            return new SourceOutcome.Matched(arm.caseTypes());
        }

        private static SourceOutcome.Arm refused(Core.ElseArm arm) {
            return new SourceOutcome.Failed(
                    new SourceOutcome.FailedBy.Construction(arm.clause()));
        }
    }

    private CoverageSites() {}
}
