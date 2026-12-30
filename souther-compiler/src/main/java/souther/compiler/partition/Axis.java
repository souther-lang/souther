package souther.compiler.partition;

import souther.compiler.check.NumberAt;
import souther.compiler.check.NarrowedBounds;
import souther.compiler.inputs.Membership;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.observe.ObservedValue;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.semantics.TakenAs;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One measure a model makes of a number of its input: the classes it divides that number into, and
 * the lines it draws on it.
 *
 * <p>The model's own distinctions, not invented ones. A type with two cases has two classes; a
 * {@code guard}'s comparison divides what a position holds into the two sides it treats differently.
 * A position the model says nothing about — a plain {@code String}, an {@code Int} with no invariant
 * — is measured at nothing and has no measure at all, which the position says
 * ({@link PositionMeasurements}) and a report names as not derivable, rather than being filled in
 * with values nobody asked for. The choice matters: a made-up partition measures a rule the model
 * does not have, and reports coverage of it.
 *
 * <p>A bound is not one of them. An invariant's bound gives a boundary and no partition: everything
 * outside it is refused at construction, so there is no class on the far side to cover (ADR-0090),
 * and what such a position gets is {@link #cuts} and no classes — which is what
 * {@link #asksForARow} is for. What a bound does contribute to a partition is the range the classes are clipped to: the
 * two either side of a {@code guard} at 50 run from the bound and not from the type's own ends.
 *
 * <p>{@link #classes} is the one denominator. What a report counts, what a pair space is the
 * product of, and what the generator offers rows for all come from there — three derivations of the
 * same universe are three chances to disagree about it, which is how a class nothing can reach came
 * to be asked for by three measures at once. Nothing a body writes narrows it: a case an arm
 * declares cannot arrive is a claim about the same position, and what became of the claim is said
 * beside the report rather than taken out of the count — a claim the rules bear out has already
 * left, because the reading these classes come from is what took it out.
 *
 * <p>Where the number is measured, and nothing about what stands there. What a value at the
 * position looks like and what order its number is counted on are two questions the reading of the
 * input answers, and every reader of a measure can reach that reading. Held here as well, the two
 * would be answers a reader could take from either place, and the day they part is the day a row is
 * composed at a place one of them says nothing is written.
 *
 * @param term    the number this axis is of: a location's own content, or something taken of it.
 *                Answered by one input position and held as such, because that is what an axis is:
 *                a run of classes over the values of a number a row can be asked for somewhere. A
 *                number read from a run of a container has no such place, so it draws a line without
 *                dividing anything and never arrives here
 * @param classes exclusive over the term's values, and exhaustive over them but for what
 *                {@code leftOpenBy} leaves and what {@code keptFromBy} keeps from a rule, which no
 *                run gets to it with; or empty where the model does not divide them
 * @param cuts    the values the classes meet at, each carrying every rule that drew it there
 * @param divides which rules the classes were composed out of, each with which reading of it this
 *                is. The other half of what {@code cuts} is for a line: what a class is made of is
 *                not read off the class, because a set is what it holds and holds nothing about
 *                what put a value in it — so the rules that composed the classes are recorded
 *                beside them, and a stage claiming to have measured one can be held to it.
 *                Whatever kind of rule it was: a value singled out of a string composes into these
 *                classes as readily as a predicate over them does, and an axis that recorded only
 *                one kind would say it carried nothing of the other
 * @param parted  where the rules part this position's values, which is not the same list. A cut is
 *                a value a row can be written against and a bound has one without parting
 *                anything; a rule that wrote a multiple of the position parts its values where the
 *                position may hold none, and has no cut. What a comparison's border on this
 *                position owes away from its line is a run of what these leave together, and the
 *                cuts alone are short of the lines that have no value. A bound's border reads none
 *                of them: its run is what the rules leave
 * @param leftOpenBy the rules of {@code divides} each shown on neither of its sides of some values
 *                here, which no class holds; empty where the classes hold every value. A value
 *                no class holds is one of those, and which class it is in is not worked out —
 *                where this is empty, no such value is, and one would be a broken partition
 * @param keptFromBy the rules each kept some of the values here from itself: no run gets to the
 *                rule with them, a guard keeps them away. A value a row holds that no class holds is
 *                in no class and is owed nothing by such a rule — it is asked of the values a run
 *                gets to it with. Where both this and {@code leftOpenBy} are empty, a value in no
 *                class is a broken partition
 * @param openAt  what {@code leftOpenBy} leaves open, as the values a rule was shown on neither
 *                side of. A value in one of these is owed a question, and a value in no class and in
 *                none of these is not: see {@link #outsideTheClasses}
 */
public record Axis(AxisId id, NumericTerm.FromOnePosition term,
                   List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                   List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed,
                   List<RuleEvidenceOrigin> leftOpenBy, List<RuleEvidenceOrigin> keptFromBy,
                   List<Recognition> openAt) {

    /**
     * What is owed of a value that is in none of the classes. Decided by the axis, which holds what
     * every rule left out of them, and by nothing that reads a row.
     */
    public enum Outside {
        /** The value is one a rule was shown on neither side of: which class it is in was not
         *  worked out, and the measure is short of it. */
        OWED,
        /** The value is one no run gets to a rule with, or to any: it is read, it is in no class,
         *  and nothing is owed of it. */
        NOTHING_OWED,
        /** Nothing the rules left out of the classes holds it: the partition is broken. */
        NOT_AN_ANSWER
    }

    public Axis(AxisId id, NumericTerm.FromOnePosition term,
                List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed,
                List<RuleEvidenceOrigin> leftOpenBy, List<RuleEvidenceOrigin> keptFromBy) {
        this(id, term, classes, divides, cuts, parted, narrowed, leftOpenBy, keptFromBy,
                List.of());
    }

    public Axis(AxisId id, NumericTerm.FromOnePosition term,
                List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed,
                List<RuleEvidenceOrigin> leftOpenBy) {
        this(id, term, classes, divides, cuts, parted, narrowed, leftOpenBy, List.of());
    }

    /**
     * What is owed of {@code value}, which no class holds.
     *
     * <p>Asked of the values a rule was shown on neither side of first: a value there is owed
     * whatever else keeps values from the rules, because it is one a run gets to the rule with. A
     * value no rule leaves open is in no class for being kept from them, and is owed nothing —
     * where some rule keeps values from itself. Where the rules say neither, the classes were to
     * hold it.
     */
    public Outside outsideTheClasses(ObservedValue value) {
        for (Recognition each : openAt) {
            if (Recognitions.membershipOf(each, value) instanceof Membership.Match) {
                return Outside.OWED;
            }
        }
        if (!keptFromBy.isEmpty()) {
            return Outside.NOTHING_OWED;
        }
        return leftOpenBy.isEmpty() ? Outside.NOT_AN_ANSWER : Outside.OWED;
    }

    /** Whether the classes hold every value of the number: the model divides them, and no rule
     *  leaves one open or keeps one from itself. */
    boolean everyValueIsInAClass() {
        return !classes.isEmpty() && leftOpenBy.isEmpty() && keptFromBy.isEmpty();
    }

    public Axis {
        openAt = List.copyOf(openAt);
        keptFromBy = List.copyOf(keptFromBy);
        classes = List.copyOf(classes);
        // A class is told from another by its identity: a row is placed in the class of that name,
        // and coverage counts the classes by it. Two classes under one name are one to every
        // reader, and the values of one would be taken for the values of the other.
        Set<String> named = new HashSet<>();
        for (PartitionClass one : classes) {
            if (!named.add(one.id())) {
                throw new IllegalArgumentException(
                        "`" + id + "` has two classes called `" + one.id() + "`");
            }
        }
        divides = List.copyOf(divides);
        cuts = List.copyOf(cuts);
        parted = List.copyOf(parted);
        leftOpenBy = List.copyOf(leftOpenBy);
        // A rule leaves values out of the classes only where the classes were drawn out of it.
        // One that drew none leaves nothing out of them, and naming it here would have a value
        // the classes were meant to hold read as one nothing was shown about.
        if (!divides.containsAll(leftOpenBy)) {
            throw new IllegalArgumentException("`" + id + "` leaves values open by a rule its"
                    + " classes were not composed out of");
        }
        // A measure is what the rules divided a number into, cut on it, or parted it at, and one
        // with none of the three measured nothing. Such a one used to stand for a position still to
        // be answered for — which is a fact about the location and is held there
        // ({@link PositionMeasurements}), so a reader counting what a behavior is measured at was
        // counting locations among the measures.
        if (classes.isEmpty() && cuts.isEmpty() && parted.isEmpty()) {
            throw new IllegalArgumentException(
                    "`" + id + "` measures " + term + " at nothing: no class, no line and no"
                            + " parting, which is a position nothing measures and not a measure");
        }
        // The name says which number this is a measure of, so it is that number as a report writes
        // it and never a second answer to what is measured here. An identity handed in beside the
        // number is one a caller chooses, and what a reader keyed by it would then be holding is a
        // measure of one number filed under the name of another — which every map downstream is
        // keyed by ({@link EvidenceAccount}, the lines along a measure, what a row was placed at).
        if (!id.term().equals(term.toString())) {
            throw new IllegalArgumentException("`" + id + "` names " + id.term()
                    + " and this measures " + term + "; a measure is named after its own number");
        }
        for (PartitionClass one : classes) {
            subjectHeld(term, one);
            // A line is a place on the number's order and falls in whichever class holds that
            // place. A class that cannot be asked about a place holds none of them, and every line
            // would fall in no class — which reads as the rules dividing the position nowhere,
            // where what happened is that a class was built without the order it sits on.
            if (!cuts.isEmpty() && !one.recognises().answersAboutAPlace()) {
                throw new IllegalArgumentException("`" + one.id() + "` cannot be asked where on "
                        + term + " it lies, and this axis has lines on it");
            }
        }
    }

    /**
     * That {@code one} is a class of the number this axis measures, which is what an axis is a run
     * of classes over.
     *
     * <p>Held where an axis is built, so that a reader crossing the classes with anything else the
     * axis holds is crossing two answers about one number. A line is a place on the term's order and
     * a class of another number is answered by reading a value of that one, so a mixed axis leaves
     * the two with nothing to compare — and what comes of asking anyway is that the class is not
     * found, which reads as the rules dividing the position nowhere.
     *
     * <p>Which number a class is of is said where the class is built and is never worked out from
     * what it means. A {@code true} is a truth wherever it stands: whether it is one of the classes
     * this position's own value is divided into is what the reading that built it decided, and an
     * axis reading that off the class would be deciding it a second time — which is how a class of
     * one position's truth would pass as a class of another's.
     */
    private static void subjectHeld(NumericTerm.FromOnePosition term, PartitionClass one) {
        if (one.of() == null) {
            throw new IllegalArgumentException("`" + one.id() + "` is a class of no measure, and"
                    + " this axis measures " + term + "; a class is put on an axis by whatever"
                    + " built it for one");
        }
        if (!one.of().equals(term)) {
            throw new IllegalArgumentException("`" + one.id() + "` is a class of " + one.of()
                    + ", and this axis measures " + term);
        }
    }

    public Axis(AxisId id, NumericTerm.FromOnePosition term,
                List<PartitionClass> classes, List<Cut> cuts) {
        this(id, term, classes, List.of(), cuts, List.of(), NarrowedBounds.NOTHING);
    }

    /** A measure whose classes hold every value of the number. */
    public Axis(AxisId id, NumericTerm.FromOnePosition term,
                List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed) {
        this(id, term, classes, divides, cuts, parted, narrowed, List.of());
    }

    /**
     * One measure of {@code term}, named after it.
     *
     * <p>What a caller has is a number and the behavior whose input it is read from, and the name
     * follows from the two. Handed the name as well, a caller has a second thing to get right and
     * the constructor a second answer to refuse — so this is the way in, and passing a name is for
     * a reader rebuilding a measure it already has.
     */
    public static Axis of(String behavior, NumericTerm.FromOnePosition term,
                          List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                          List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed) {
        return of(behavior, term, classes, divides, cuts, parted, narrowed, List.of());
    }

    /** The same, with the rules that leave some of the number's values in no class. */
    public static Axis of(String behavior, NumericTerm.FromOnePosition term,
                          List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                          List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed,
                          List<RuleEvidenceOrigin> leftOpenBy) {
        return of(behavior, term, classes, divides, cuts, parted, narrowed, leftOpenBy, List.of());
    }

    /** The same, with the rules that keep some of the number's values from themselves. */
    public static Axis of(String behavior, NumericTerm.FromOnePosition term,
                          List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                          List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed,
                          List<RuleEvidenceOrigin> leftOpenBy,
                          List<RuleEvidenceOrigin> keptFromBy) {
        return of(behavior, term, classes, divides, cuts, parted, narrowed, leftOpenBy,
                keptFromBy, List.of());
    }

    /** The same, with what the rules left open as the values they were shown on neither side of. */
    public static Axis of(String behavior, NumericTerm.FromOnePosition term,
                          List<PartitionClass> classes, List<RuleEvidenceOrigin> divides,
                          List<Cut> cuts, List<Parting> parted, NarrowedBounds narrowed,
                          List<RuleEvidenceOrigin> leftOpenBy,
                          List<RuleEvidenceOrigin> keptFromBy, List<Recognition> openAt) {
        return new Axis(AxisId.of(behavior, term), term, classes, divides, cuts, parted, narrowed,
                leftOpenBy, keptFromBy, openAt);
    }


    /** Where the value this axis is about sits, which is where a row is walked to before the term is
     * read off it. Not what the axis is: two terms can be taken of one location, and {@link #id()}
     * is the one that tells them apart. */
    public TermPath path() {
        return term.position();
    }

    /**
     * Which number this axis is a measure of, said the way a question names one.
     *
     * <p>The projection runs this way and only this way. A subject is a place and which of the
     * numbers there it is; a term is what this compiler managed to make of one, and it carries how
     * the number is measured, where it runs and how it is read off a row besides. So an answer can
     * say which question it is an answer to, and no question is built out of an answer — asked the
     * other way round, a question about a number no term could be made of would have had no axis to
     * compare against and no way to be recognised as this axis's.
     *
     * <p>Here rather than beside {@link NumberAt}, so that the question vocabulary names nothing a
     * reading produces. A converter written over there would be that dependency with the arrow
     * drawn the other way.
     */
    public NumberAt<TermPath> subject() {
        return switch (term) {
            case NumericTerm.ValueOf it -> NumberAt.valueOf(it.position());
            case NumericTerm.TakenOf it ->
                    NumberAt.takenOf(it.position(), it.operation(), it.arguments(),
                            it.transformation());
            case NumericTerm.CodePointClassCount it ->
                    NumberAt.countOf(it.position(), it.counted(), it.through());
            case NumericTerm.CodePointValueSum it -> NumberAt.codePointSumOf(it.position());
            case NumericTerm.CodePointAt it -> NumberAt.codePointAt(it.position(), it.index());
            case NumericTerm.WholeUnitsOf it -> NumberAt.wholeUnitsOf(it.position(), it.operation());
        };
    }

    /**
     * What a row has to be for this position to exist in it at all.
     *
     * <p>Read off the path and kept nowhere else. A position under a narrowing requires it by being
     * there — {@code query@GlobalQuery.tag} says that {@code query} is a {@code GlobalQuery} and
     * says it completely — so an account of it beside the path would be two readings of one fact.
     */
    public Requirements requirements() {
        return path().requirements();
    }

    /**
     * The same, for a row sitting in {@code cls} here.
     *
     * <p>Both halves and neither standing for the other. A class of a sum states a narrowing by
     * being the class it is, and the position it is a class of may itself be under one — so what a
     * row at this class has to be is what the position requires and what the class selects,
     * together.
     */
    public Requirements requiring(PartitionClass cls) {
        return requirements().and(path(), cls == null ? null : cls.selects());
    }

    /**
     * Whether this is how many the container at {@link #path()} holds, as it stands.
     *
     * <p>Of the container itself and not of something made from it: a count of a value made from the
     * container is a count of another value, and says nothing about how many this one holds.
     */
    public boolean countsWhatItsPathHolds() {
        return term instanceof NumericTerm.TakenOf taken
                && taken.takenAs() instanceof TakenAs.HowManyItHolds
                && taken.transformation().equals(ValueTransformation.NONE);
    }

    /** Whether the model divides this position into classes to cover. */
    public boolean derivable() {
        return !classes.isEmpty();
    }

    /** Whether there is anything here a row can be written against — a class to sit in, or an edge
     * to stand at.
     *
     * <p>A numeric newtype bounded by an invariant has the second and not the first: everything
     * outside the bound is refused at construction, so there is no other class, only an edge worth
     * a row. False where the rules part the number and the position holds no value at the parting:
     * that is a measure of the number, and there is nothing at it to ask an author for. */
    public boolean asksForARow() {
        return !classes.isEmpty() || !cuts.isEmpty();
    }

    public PartitionClass classOf(String id) {
        return classes.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
    }
}
