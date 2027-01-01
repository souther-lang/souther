package souther.compiler.inputs;

import souther.compiler.check.HeldClass;
import souther.compiler.check.PartId;
import souther.compiler.check.RuleRef;
import souther.compiler.numeric.LaterNumbersEliminated;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Rel;
import souther.compiler.values.ValueSet;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Where a row for one coverage item has to be written.
 *
 * <p><b>Not a {@link Quantities}, on purpose.</b> What the declarations leave an input is what says
 * which borders the rows are owed at; where a row for one of those borders is looked for is
 * narrower, because a rule a row has to pass before it reaches the border narrows the search and
 * settles nothing about whether the border exists. Those are two questions, and a type that
 * answered both would let the second's answer reach the first's readers — where it would take
 * obligations away as this compiler learned more, which is the one direction a coverage measure may
 * not move in.
 *
 * <p>So the two are apart and neither is the other's subtype. What they share is the algebra
 * underneath, which is where sharing costs nothing: a renaming, a meeting and a projection are the
 * same acts whoever is asking. A subtype would put one of these back where the other is expected,
 * and the boundary would be a thing to remember rather than a thing that holds.
 *
 * <p><b>Never wider than the declarations, and never narrower than what arrives.</b> Refining is
 * narrowing and only that ({@code R.assuming(c)} is inside {@code R}), and a condition this cannot
 * read narrows nothing rather than being approximated — so
 *
 * <pre>what reaches the border ⊆ this ⊆ what the declarations leave</pre>
 *
 * holds however much of a body was read. The left inclusion is what lets a walk of the whole of this
 * that reaches nothing prove the item is out of reach; the right is why a search that gives up
 * proves nothing. Neither survives a reading that narrowed on a condition it had not established.
 *
 * <p>Which also says what this is not: it is not the set of rows that reach the border. A condition
 * of a shape the arithmetic has no word for narrows nothing, so this may hold rows that never
 * arrive and a row found here is a row to try and not a row shown to arrive — what shows that is
 * running it. Only the inclusion is promised, never that it is strict: a condition nothing took in
 * may be implied by the ones that were.
 */
public interface SearchRegion {

    /**
     * Where the regions this one was narrowed to are kept, for a caller narrowing it by lists of
     * steps that start alike. A region that keeps none folds every list from itself.
     */
    default NarrowingsKept narrowingsKept() {
        return NarrowingsKept.NONE;
    }

    /**
     * This region without the relation the rules {@code parts} name hold between the places they
     * read, under the parameter each is listed under, with what was taken in and fixed kept.
     *
     * <p>Not a reading of declarations that never had those rules. What the original reading
     * derived of each place by itself, the run it leaves the place with the rules in force, is
     * kept; so a place keeps the ends the rules gave it, and the places are no longer held to one
     * another by them. A reader asking the form the rules were about gets the sum of what each
     * place keeps, which is wider than the rules allow together and no wider otherwise.
     *
     * <p>The inclusion this region keeps against what the declarations leave holds of the rest of
     * the rules, so a reader that has shown the relation holds nothing it asks of may ask the
     * region without it. A region that reads no declarations has none to leave out, which is what
     * the default is.
     */
    default SearchRegion withoutTheRelationOf(Map<String, Set<PartId<RuleRef.Invariant>>> parts) {
        return this;
    }

    /**
     * This region asked to take {@code form rel 0} in, and whether it could.
     *
     * <p>A refinement of where a row may be written and not a new reading of anything. Taking in
     * accumulates, so the order the conditions on the way to a border arrived in does not reach the
     * answer, and taking one in twice is taking it in once.
     *
     * <p><b>Whether it was taken in is the answer and not what became of the region.</b> A
     * constraint already taken in is taken in again and leaves the region where it was, and a
     * constraint this algebra has no way to carry leaves it there too — one of those is a region
     * that represents the condition and the other is a region that does not, and a caller reading
     * the two off the region it got back reads them as one. Which is what left a search composing
     * against rules wider than the rows that reach it while every account of the way said the
     * search had been narrowed.
     *
     * <p>A refusal is not an error and the region it leaves is still sound: what comes back
     * unnarrowed still holds every row that arrives, which is the direction the inclusions above
     * need. What a caller owes is to say so — by declining the condition rather than recording it
     * as one the search was narrowed by, or by giving up on what it was composing.
     */
    Assumption assuming(LinearForm<NumericTerm> form, Rel rel);

    /**
     * The bounds every form taken in here states ({@link #assuming(LinearForm, Rel)}), as they were
     * said.
     *
     * <p>What was taken in and not what the region worked it out to. The region reads them with
     * the declarations one bound at a time, which can leave a position wider than the bounds
     * together do where a bound weighs three positions or more; a reader that eliminates them
     * together reads them exactly. Every one is implied by the region, so whatever a reader
     * concludes from them holds of every row the region holds. A region that took nothing in
     * states none, which is what the default is.
     */
    default List<LaterNumbersEliminated.Bound<NumericTerm>> boundsTakenIn() {
        return List.of();
    }

    /**
     * The bounds this region holds the numbers {@code terms} to together: each rule over several of
     * them and nothing else but numbers that stand at one value here.
     *
     * <p>What no box says: where each of them runs is {@link #projectionOf}. A rule over another
     * number still to be chosen is left out, so the values meeting these are no fewer than the
     * region's, and a reader that builds a value from them asks the region of it. None where that
     * is not worked out, which is what the default is.
     */
    default List<LaterNumbersEliminated.Bound<NumericTerm>> boundsOver(
            Collection<NumericTerm> terms) {
        return List.of();
    }

    /**
     * What asking a region to take a constraint in came to.
     *
     * <p>Two answers and not a region, for the reason
     * {@link SearchRegion#assuming(LinearForm, Rel)} gives: a region that took
     * the constraint in and one that has no way to carry it are told apart by nothing a reader can
     * see in the region itself.
     */
    sealed interface Assumption {

        /** The region with the constraint taken in, which is a region that represents it. Not
         *  necessarily a different region: a constraint already taken in leaves it where it was,
         *  and that is a region that represents it as surely as the first taking did. */
        record Taken(SearchRegion region) implements Assumption {}

        /** The constraint is one this region's algebra cannot carry, so the region is unchanged
         *  and does not represent it. */
        record Refused(Refusal why) implements Assumption {}

        /**
         * The region that took it in, where it did.
         *
         * <p>For a caller that has already established the constraint is representable — one
         * narrowing a region by what an account says was taken in, where a refusal is this
         * compiler's two readings of one constraint disagreeing. Everybody else answers the
         * refusal, since what comes back from one is a region that says less than the caller
         * needs.
         */
        default SearchRegion taken() {
            return switch (this) {
                case Taken(SearchRegion region) -> region;
                case Refused(Refusal why) -> throw new IllegalStateException(
                        "a constraint this region was to have taken in was refused by it: " + why);
            };
        }
    }

    /** Why a region cannot carry a constraint it was asked to take in. */
    sealed interface Refusal {

        /**
         * One of the form's terms stands on no order this region measures values on.
         *
         * <p>Which is not the same as an order that counts nothing: a string is ordered and two
         * strings stand a distance apart, and a form over them is carried here. This is a position
         * with no order at all — a record compared with another is a difference between two of them
         * that is a distance on nothing.
         */
        record NoOrderUnderATerm(NumericTerm term) implements Refusal {}
    }

    /**
     * The same region, with {@code term rel at} taken in on the order {@code term} stands on.
     *
     * <p>The other value vocabulary, for a position whose values do not count to numbers. A string
     * is ordered and stands no measurable distance from another, so a rule holding one against a
     * written value states where on the order it lies and states no arithmetic — and the form above
     * has nowhere to put a place that is not a number.
     *
     * <p>One position and a place, never a form: a sum needs its terms to add, and two strings do
     * not. A relation between two such positions is a distance and goes to the form above, which is
     * why this is asked only where a written value is one side of the comparison.
     *
     * <p>{@code rel} says where a run stops. A relation that leaves a hole rather than an end is
     * not one this narrows by, and it is refused where such a constraint would be built rather than
     * arriving here to be dropped — a caller whose condition went nowhere would otherwise have no
     * way of finding out.
     *
     * <p>Unchanged where nothing here orders that term, on the same principle as the form above: a
     * condition nothing took in leaves a region that still holds every row that arrives.
     */
    SearchRegion assuming(NumericTerm.FromOnePosition term, Place at, Rel rel);

    /**
     * The same region, with the date at {@code date} held to the days whose year leaves one of
     * {@code remainders} by {@code divisor}.
     *
     * <p>A class of the days and no run of them, so it narrows which days a search offers
     * ({@link #classAt}) and leaves {@link #projectionOf} as it was. A region that reads no date
     * has none to hold, which is what the default is.
     */
    default SearchRegion assumingTheYearLeaves(NumericTerm.ValueOf date, int divisor,
                                               Set<Integer> remainders) {
        return this;
    }

    /**
     * The same region, with {@code term} held away from {@code at}.
     *
     * <p>A hole, which is what a disequality states and is not an end: the values either side of it
     * are both still there. A range cannot say it, so it is its own verb rather than a relation the
     * one above would have to refuse.
     *
     * <p>What it changes is {@link #emptiness}, and what it is read back through is {@link #apartAt}.
     * Both are needed and they are not one answer: the first refuses a row already written at the
     * place, and the second is what a chooser narrows by so that it never writes one there. Left to
     * the first alone, a position whose order has no step is offered the one place a run gives up and
     * has nothing to offer once that place is the hole.
     */
    SearchRegion apartFrom(NumericTerm.FromOnePosition term, Place at);

    /**
     * Which places this holds {@code term} away from.
     *
     * <p>What a chooser asks before it offers a value. A run says where a position stops and has no
     * word for a value taken out of the middle of it, so a chooser reading the run alone offers a
     * place this refuses and finds out afterwards — which costs it nothing wherever the order steps
     * and costs it every candidate it had where the order does not.
     *
     * <p>Asked of the region rather than kept by whoever narrowed it. A caller that remembered the
     * holes it put in would be holding a second copy of what this answers, and the two would be one
     * region for the emptiness and another for the search.
     *
     * <p>Empty where nothing holds the position away, which is every position of every region until
     * a disequality is taken in. Never null.
     */
    PlacesApart apartAt(NumericTerm.FromOnePosition term);

    /**
     * The same region, with these positions standing at these values.
     *
     * <p>A place and not a number, because what a position stands at is a place on its carrier's
     * order. A count is one kind of place; a string is the other, and a row writes one there as
     * surely as it writes a number anywhere else. Taken as a number, every value a carrier that
     * counts nothing offers had to be dropped by whoever was choosing one — which is a position
     * nothing could compose a value for, said of a position whose values were in hand.
     *
     * <p>What the declarations are told of it is theirs to decide. The rules are read with the
     * arithmetic, so a fixing they have no number for narrows this region and is not among what
     * they are asked to solve.
     */
    SearchRegion given(Map<NumericTerm, Place> fixed);

    /** The same, of one position. */
    default SearchRegion given(NumericTerm term, Place fixed) {
        return given(Map.of(term, fixed));
    }

    /**
     * Where the values of {@code form} run inside this region, or that this region leaves it
     * nowhere to run.
     *
     * <p><b>Not a range, because one of the answers is not one.</b> A region shown to hold nothing
     * has no assignment to project, and a range with neither end says the form is at every value —
     * the widest answer there is, handed back by the narrowest region there is. A search reading it
     * spends what it is allowed on values the rules already refuse and reports what it came to as a
     * figure of this compiler's, which is the reading ADR-0091 is written against.
     *
     * <p>Within a region that holds something, a {@code null} end is one nothing bounds.
     */
    NumericDomain.FormProjection projectionOf(LinearForm<NumericTerm> form);

    /**
     * The class the value at {@code place} is held to besides where it runs: what its declarations
     * hold it to, met with the remainders this region fixed beside it.
     *
     * <p>{@link #projectionOf} says where the value runs and not which numbers of the run it may be:
     * a search that chooses it is held to this as well. A region that reads no declarations and
     * fixes no remainder says nothing of one, which is what the default is.
     */
    default HeldClass classAt(NumericTerm.ValueOf place) {
        return HeldClass.NONE;
    }

    /**
     * Whether {@code term} is a whole number a position or a fold over a container holds as an
     * {@code Int}, which lies between the ends of an {@code Int}: a fold that passes them is a
     * stop of its own, owed a witness, and is not asked again of a statement about its number.
     * Not a product, which the arithmetic of two {@code Int} works out past the ends: its range
     * is that of its factors. A region that reads no types says it of no term, which is what the
     * default is.
     */
    default boolean isAnInt(NumericTerm term) {
        return false;
    }

    /**
     * What the order leaves the value at {@code place} by its declarations — one run, runs apart,
     * or none — or null where no rule of the order stops it ({@link Position#orderedRegion}).
     *
     * <p>{@link #projectionOf} may be wider, and a search choosing the value is held to this as
     * well: a value in a gap between two runs is one every alternative refuses, and a value where
     * this holds nothing is one no rule admits. A region that reads no declarations says nothing of
     * it, which is what the default is.
     */
    default OrderedRuns orderedRegionAt(NumericTerm.ValueOf place) {
        return null;
    }

    /**
     * The values the declarations of the position {@code term} is read of admit it, as far as they
     * were read.
     *
     * <p>Beside {@link #classAt} and for the same reason: a range says where a value runs and
     * not which values of the run the position may hold, and a position held to {@code "a"} or
     * {@code "b"} holds none of the strings between them. Read and not proved: what the rules that
     * were read admit, so a value outside it is refused and a value inside it is not shown to be one
     * a row can hold. A region that reads no position says nothing of one, which is what the default
     * is.
     *
     * <p>Values of the position whatever {@code term} takes of it: the strings of a string, and not
     * its lengths. What those come to as the number {@code term} is, is {@link #heldAt}.
     */
    default ValueSet admittedAt(NumericTerm.FromOnePosition term) {
        return ValueSet.ANY;
    }

    /**
     * The values the declarations hold the number {@code term} to, on the order it is answered on.
     *
     * <p>The position's own values where {@code term} is its value, and the numbers they come to
     * where {@code term} is a number taken of it: a string held to {@code "a"} or {@code "bbb"} is
     * held to a length of one or three. The one answer every reader of such a number takes — a
     * border refusing a point, a class standing for a run, a search walking the numbers — so that
     * none of them puts the strings to the lengths, which admits no length at all, or reads the
     * strings through the term again on its own.
     *
     * <p>Only ever as wide as {@link #admittedAt}: every value where the numbers were not worked
     * out.
     */
    default ValueSet heldAt(NumericTerm.FromOnePosition term) {
        return ValueSet.ANY;
    }

    /**
     * Every value the declarations admit the position {@code terms} are taken of, each with what
     * every one of them reads of it — or null where that is not worked out.
     *
     * <p>What a reader asking several numbers of one position together asks, and never the sets
     * {@link #heldAt} answers for each of them met with one another. Which value comes to which
     * numbers is what those sets leave out, so a combination each set holds a number of may be one
     * no value comes to.
     *
     * <p>Null where the terms are not all of one position, where the position admits no finite set
     * of values, or where a value of it is read as no number of one of the terms: a reader then
     * knows nothing of the values together, as a region that reads no position does not, which is
     * what the default is.
     */
    default ReadingsOfEachValue readingsOfEach(List<NumericTerm.FromOnePosition> terms) {
        return null;
    }

    /** The same, of one term — the one-term case of the question above and not a second answer to
     *  it. */
    default NumericDomain.FormProjection projectionOf(NumericTerm term) {
        return projectionOf(LinearForm.atom(term));
    }

    /**
     * Where {@code term} runs when the terms in {@code alongside} are still to be chosen.
     *
     * <p>What each of them is on its own is put on the rules before {@code term} is read off them,
     * so a relation between the two bounds {@code term} by the ends the other has from its type. The
     * answer holds every assignment of all of them this region admits, and is narrower than
     * {@link #projectionOf(NumericTerm)} only by what such a relation takes out. Terms that no row
     * has together, or with {@code term}, add nothing: the answer is then that of {@code term} on
     * its own, whatever order they are in. A region that reads no relations has nothing to add,
     * which is what the default is.
     */
    default NumericDomain.FormProjection projectionOf(NumericTerm term,
                                                      Collection<? extends NumericTerm> alongside) {
        return projectionOf(term);
    }

    /**
     * Where {@code term} runs in a row of this region: with every number a condition taken in
     * names still to be chosen ({@link #projectionOf(NumericTerm, Collection)}), so that a number
     * the region ties it to bounds it by where that number can be. Read off the rules a run
     * shown whole is read of ({@link #wholeRunOf}), and where the values lie, not that a row takes
     * them. A region that took nothing in has nothing to add, which is what the default is.
     */
    default NumericDomain.FormProjection projectionOfARow(NumericTerm term) {
        return projectionOf(term);
    }

    /**
     * Whether what this region was narrowed to relates some of {@code these} to some of
     * {@code those}: a chain of what it holds names one of each, so that holding one of them
     * narrower may hold the other narrower too. Numbers no chain relates are free of one another
     * here but for whether any value is left. True where that is not shown, which is what the
     * default is.
     */
    default boolean relates(Collection<NumericTerm> these, Collection<NumericTerm> those) {
        return true;
    }

    /**
     * A run of {@code term} every value of which some row in this region takes, at the term's own
     * spacing — or null where that is not shown.
     *
     * <p>Not {@link #projectionOf}, which is where the values lie: a run can be known without being
     * filled, its ends can be rounded past the rules', and a value can be taken out of it
     * ({@link #apartAt}) or the values held to a class ({@link #classAt}).
     * This is shown of all of that at once and answered as the run itself, so a reader is never
     * left to put a range from one answer together with a proof from another.
     *
     * <p>Null where nothing showed it, which is not that the run has gaps — and so for a region
     * that has no proof to give, which is what the default is.
     */
    default NumericDomain.Bounds wholeRunOf(NumericTerm.FromOnePosition term) {
        return null;
    }

    /**
     * A run of {@code term} and the values the rules of this region hold it away from, such that
     * every value of the run but those is one some row in this region takes — or null where that
     * is not shown, where the rules hold it away from none, and for a term held to a class
     * ({@link #classAt}).
     *
     * <p>Not {@link #wholeRunOf}, which is no answer for a term with a hole: a hole is no end, and
     * a run it is taken out of is not every value of it. The holes the rules state are the ones
     * answered; those a search added ({@link #apartAt}) are asked of the region beside this.
     */
    default NumericDomain.RunBesidesItsHoles wholeRunBesidesItsHolesOf(
            NumericTerm.FromOnePosition term) {
        return null;
    }

    /**
     * Why nothing is left here, or empty where nothing proved it.
     *
     * <p>Empty is not "there is a value", the same as everywhere else. A search reading it that way
     * would take the absence of a proof for one.
     */
    Optional<EmptyInput> emptiness();

    /**
     * Whether {@link #emptiness} was answered by readings that looked to the end, so that this
     * region is shown empty wherever a region it refines was.
     *
     * <p>Saying more of the rules, or fixing a position, only takes values away, but a reading that
     * stops short of the end does not have to keep a proof it made of the coarser region: it can
     * show a region empty and then, asked of that region with one more position fixed, show
     * nothing. Where this is true, none of that happens, and the absence of a proof here is the
     * absence of one anywhere above. A reader that goes straight to the end of a walk instead of
     * asking the regions on the way is leaning on that, and asks it first — and, for the value it
     * takes at each position, on {@link #runsOnlyNarrowWhenFixed}, which is not implied by this.
     *
     * <p>False unless a region says otherwise, and also false for a region whose emptiness shows
     * nothing — that is the answer to a question the reader may ask and not one it may act on.
     */
    default boolean emptinessIsSettled() {
        return false;
    }

    /**
     * Whether fixing any of {@code terms} can only narrow where the others run and which values of
     * their classes they may take, and never widen either.
     *
     * <p>A different thing from {@link #emptinessIsSettled}, which is about proofs: that a region
     * shown empty is shown empty with more fixed. This is about the first value of a position. A
     * reader that takes it from where the position runs before anything is fixed, and not from
     * where it runs once the positions before it are, gets the same value only if the narrower run
     * is inside the wider one — and the narrower run is then the wider one cut, so a value that
     * is first in the wider run and lies in the narrower is first in it.
     *
     * <p>Asked of the numbers a reader fixes and reads the runs of, and not of every number the
     * region could be asked about, because a region can know the property for some kinds of
     * number and not for others. A kind it has not been held for is one it answers false to, and
     * the reader leaves the search to the walk.
     *
     * <p>Of regions that are not shown empty. Where a region is, there is nowhere for a position to
     * run and what it answers about where is no run, so nothing is promised of it — a search asks
     * {@link #emptiness} first and does not read a run out of a region it shows empty.
     *
     * <p>The ranges and the classes are approximations, and nothing in a region's other answers
     * says they are held to this: a region may read a run one way before a position is fixed and
     * more coarsely after. False unless a region says otherwise.
     */
    default boolean runsOnlyNarrowWhenFixed(Collection<? extends NumericTerm> terms) {
        return false;
    }
}
