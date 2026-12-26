package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.HeldClass;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Rel;

/**
 * Whether the rules a row passes on the way to an item leave its quantity no value the item asks
 * for.
 *
 * <p><b>One direction only.</b> {@code true} is a proof that no row is at the item; {@code false} is
 * not the other proof and is not evidence of one. What it says is that this question did not settle
 * it — the two may meet at a place the order holds no value at, and whether one is there is the
 * search's answer. A caller that reads {@code false} as a row being writable has turned a sufficient
 * condition into an equivalence, which is the reading {@link Realization} keeps three answers for.
 *
 * <p>Which is why the crossing is the only thing here. Where the quantity runs is the region's
 * answer ({@link SearchRegion#projectionOf}) and which of its values stand at the item is the item's
 * ({@link Criterion#region()}); whether the two meet is a question neither of them answers, and
 * where nobody asks it a contradiction with a finite proof is handed to a search and comes back as
 * a figure of this compiler's. Nothing here reads a rule, walks an order or composes a value.
 *
 * <p>Two runs that cross are not the whole of that question: a run is an interval, and a value the
 * rules hold the quantity away from lies inside it. So where the runs do cross, the item's values
 * are taken into the region as the constraints they come to and the region says whether anything
 * is left.
 *
 * <p>And why it is here rather than on the region. What a row has to satisfy is the item's
 * vocabulary and the region is the algebra underneath it; asked to answer about a {@link Standing},
 * the region would carry a second reading of what a criterion means, free to disagree with the one
 * the search uses.
 *
 * <p>A shape of {@link Standing} says which quantity is its own and how that quantity's values are
 * written, and nothing else is taken from it. The three differ in where the quantity is written — a
 * coordinate, the distance between two positions, a form over several — and in nothing that follows,
 * so what is asked of it is written once.
 */
final class StandingImpossibility {

    private StandingImpossibility() {}

    /**
     * Whether the region leaves the quantity of {@code asked} no value the item asks for.
     *
     * <p>Handed the question and not the {@link Standing} it was read from, so that everything the
     * answer can turn on is in the parameter: what a standing carries beyond it is no part of the
     * proof, and a reader that keeps answers keeps them by this.
     *
     * <p>Named for what a {@code true} is. What this decides is that a proof exists, and a name
     * saying whether the item can be satisfied would have {@code false} answering a question this
     * never asks.
     *
     * <p>{@code false} where the two meet and {@code false} where this could not put them in one
     * vocabulary, which is the same answer because the same thing follows from it. An absence of
     * proof reported as one takes a coverage item away, so everything this cannot tell apart is on
     * the side that proves nothing.
     */
    static boolean provesImpossible(SearchRegion region, Asked asked) {
        NumericDomain.Bounds runs = switch (region.projectionOf(asked.quantity())) {
            case NumericDomain.FormProjection.NothingIsLeft _ -> null;
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                    held == null ? NumericDomain.Bounds.OPEN : held;
            // A form weighing no term is the one thing this answers nothing about, and an item
            // stands on a quantity — which is what the shapes of a Standing are built refusing.
            case null -> throw new IllegalStateException(
                    "an item stands on a quantity, and a form weighing no term is not one: "
                            + asked);
        };
        if (runs == null) {
            return true;
        }
        // Every run the item stands for, crossed with where the quantity runs. The crossing is the
        // interval algebra's own and not arithmetic written here: a run whose ends cross holds
        // nothing on any order, which is the one thing about a pair of runs that is true whatever
        // the order does between them — and it is the only half of the question that is sound in
        // one direction, since ends that do not cross say nothing about a value between them.
        LevelInterval possible = asked.runBetween(runs);
        for (LevelInterval part : asked.where().region().parts()) {
            if (part.intersect(possible) != null && !theRegionHoldsNothingIn(region, asked, part)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether the region, narrowed to the values of the quantity in {@code part}, holds nothing.
     *
     * <p>The run the region projects the quantity onto is an interval, and a value the rules keep
     * the quantity away from sits inside it: where two numbers are held apart their difference runs
     * everywhere and is never nought. Crossing runs says nothing there, and the region itself does
     * — asked to take the run in as the constraints it comes to, its own algebra finds the
     * contradiction with the hole.
     *
     * <p>False where the run is not one the region can take in, which proves nothing. A run on an
     * order with no numbers is written in places and not numbers, and a bound of a form the exact
     * arithmetic cannot hold is a bound nobody wrote down. A run on an order that counts is taken in
     * at the number its places count to, which is the number the region holds the coordinate in.
     */
    private static boolean theRegionHoldsNothingIn(
            SearchRegion region, Asked asked, LevelInterval part) {
        if (asked.on() != null && !asked.on().counts()) {
            return false;
        }
        SearchRegion narrowed = region;
        if (part.low() != null) {
            narrowed = narrowedTo(narrowed, asked.quantity(), part.low(),
                    part.low().inclusive() ? Rel.GE : Rel.GT);
        }
        if (narrowed != null && part.high() != null) {
            narrowed = narrowedTo(narrowed, asked.quantity(), part.high(),
                    part.high().inclusive() ? Rel.LE : Rel.LT);
        }
        return narrowed != null && (narrowed.emptiness().isPresent()
                || leavesAValueNothing(narrowed, asked.quantity()));
    }

    /**
     * Whether the region leaves one of the values {@code quantity} weighs nowhere to stand between
     * the runs its declarations left it, or in the class they hold it to.
     *
     * <p>Neither is a constraint the region's arithmetic holds, so what was taken in narrows a value
     * to a gap, or to a run with no member of its class, without that arithmetic finding anything
     * wrong: a value of ten and down or a hundred and up, equal to one from fifty to sixty. Where
     * the value runs is met with both ({@link SearchRegion#projectionOf}), so it is asked there —
     * and only of a value held to either, since of any other the arithmetic has answered.
     */
    private static boolean leavesAValueNothing(SearchRegion narrowed,
                                               LinearForm<NumericTerm> quantity) {
        return quantity.coefs().keySet().stream().anyMatch(term ->
                term instanceof NumericTerm.ValueOf value
                        && ((narrowed.orderedRegionAt(value) instanceof OrderedRuns runs
                                        && !runs.isOneRun())
                                || !(narrowed.classAt(value) instanceof HeldClass.None))
                        && narrowed.projectionOf(term)
                                instanceof NumericDomain.FormProjection.NothingIsLeft);
    }

    /** The region with {@code quantity rel end} taken in, or null where it could not be. */
    private static SearchRegion narrowedTo(
            SearchRegion region, LinearForm<NumericTerm> quantity, Bound end, Rel rel) {
        ExactRatio written = end.at().written().asANumber();
        if (written == null) {
            return null;
        }
        // The cut is where per * quantity reaches what was written, so what is asked is
        // per * quantity - written against nought.
        ExactAnswer<LinearForm<NumericTerm>> weighed = quantity.times(end.at().per());
        if (!(weighed instanceof ExactAnswer.Held<LinearForm<NumericTerm>> held)) {
            return null;
        }
        ExactAnswer<LinearForm<NumericTerm>> shifted =
                held.value().plus(LinearForm.constant(written.negated()));
        if (!(shifted instanceof ExactAnswer.Held<LinearForm<NumericTerm>> cut)) {
            return null;
        }
        return switch (region.assuming(cut.value(), rel)) {
            case SearchRegion.Assumption.Taken(SearchRegion narrowed) -> narrowed;
            case SearchRegion.Assumption.Refused _ -> null;
        };
    }

    /**
     * What an item asks, as this question needs it: the quantity, the values of it the item stands
     * for, and how those values are written.
     *
     * <p>Told apart by what it says. This is the question the proof is a function of, so two askings
     * that are equal here have the same answer in the same region, whatever else the standings they
     * were read from carry.
     *
     * @param on the carrier the levels are values of, or null where the quantity counts its own
     *           numbers. Which is what tells a level of a coordinate from a level of a distance,
     *           and a run built with the wrong one would compare a place against a number
     */
    record Asked(LinearForm<NumericTerm> quantity, Criterion where, Carrier on) {

        /** Where the quantity runs, in the words its own levels are written in. */
        LevelInterval runBetween(NumericDomain.Bounds runs) {
            return new LevelInterval(endAt(runs.min()), endAt(runs.max()));
        }

        /** One end of that run, as a level of the quantity. */
        private Bound endAt(Endpoint end) {
            if (end == null) {
                return null;
            }
            // A number where the quantity counts and a place of the carrier where it does not, and
            // which of the two it is was settled before anything was projected. A quantity that
            // counts is the sum or difference of positions that count, and a position whose values
            // do not count is only ever spoken of on its own order — so an end that is no number
            // arrives only at the shape holding the carrier to write it on.
            Level level = on == null
                    ? new Level.OfTheQuantity(Count.number(end.at()).exactly())
                    : new Level.OnACarrier(on, end.at());
            return Bound.at(level, end.inclusive());
        }
    }

    /**
     * The item taken apart that far, or nothing where its levels and the region's answer are not in
     * one vocabulary.
     *
     * <p>Which is a pair on an order that counts nothing, and only that. Two strings stand no
     * measurable distance apart, so the one level such a quantity takes is the one where they meet
     * and what a point of it asks is which way round they stand — while what the region has to say
     * about the pair is arithmetic over positions that add. Crossed as though they were one order,
     * a sign would have been compared against a bound and whichever answer came back would have
     * been read as a proof.
     */
    static Asked askedBy(Standing standing) {
        return switch (standing) {
            case Standing.OfOneCoordinate one ->
                    new Asked(LinearForm.atom(one.term()), one.where(), one.of());
            case Standing.OfTwoOnOneCarrier two -> two.of().counts()
                    ? new Asked(LinearForm.difference(two.on(), two.against()), two.where(), null)
                    : null;
            // A form is arithmetic over positions that add up, so its levels are numbers of its own
            // and the carriers its terms are written back on are no part of what it comes to.
            case Standing.OfAForm over -> new Asked(over.form(), over.where(), null);
            // A count is no form a region holds relations about, so a region proves nothing of it.
            case Standing.OfACount _, Standing.OfACountAndAForm _ -> null;
            // Nor of what a division leaves of a form: the region's relations are about the form
            // and the remainder is one the walk of its values settles ({@link LevelRealizer}).
            case Standing.OfARemainder _, Standing.OfARemainderAndAForm _ -> null;
            // Nor of a product: the region's relations are forms of the factors, and which pairs
            // multiply to a level is the walk of its divisors' ({@link LevelRealizer}).
            case Standing.OfAProduct _ -> null;
            // Nor of a remainder by an input's number: the divisors that leave a remainder are the
            // walk of them ({@link LevelRealizer}).
            case Standing.OfARemainderByAnInput _ -> null;
        };
    }
}
