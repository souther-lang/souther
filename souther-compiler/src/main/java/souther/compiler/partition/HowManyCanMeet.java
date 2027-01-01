package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.NumericMeasures;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Position;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.ReadingQuestion;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.Quantity;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.CountDomain;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.Place;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.WhichValue;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The most a count of elements comes to, where something says there is a most.
 *
 * <p>Two things say it. There are only so many elements: as many as the container holds — what the
 * rules and the type leave the number that is its size, the number a rule taking {@code Set.size}
 * of it is read against — and, of the containers inside the elements of another, as many as one of
 * those holds for each of them. And elements told apart at a place hold a different value there
 * each, so there are no more of them than values the place has in an element the statement does not
 * fail of. A count of different values tells the elements it counts apart where the values stand,
 * and the rules tell those of one container apart wherever they keep them apart
 * ({@link ElementsKeptApart#placesAt}), a set at the element itself: a set of records of two
 * truths, counted for one of them, holds at most the two records where that one is true, and
 * the different truths there are at most the one.
 *
 * <p>The values of a place are read off the element's values one at a time, each read as the
 * element alone ({@link ElementValues#alone}): a statement reading anything but the element —
 * another position, the container, its other elements — is told it could not walk there, and a
 * value is counted unless the statement fails of it. What the statement fails of with nothing else
 * known, it fails of whatever else stands beside the value. What stands at a part neither the
 * place nor the statement reads, or at one with more values than are listed, is left unread in
 * every value, which a statement reading it cannot tell of either; where it is a part of the value
 * at the place, how many values there are is not known and nothing is bounded. A value too many —
 * one the rules refuse elsewhere — makes the end looser and never wrong.
 *
 * <p>Where the figure the listing is held to stops it, the count keeps the other end, and the
 * composer looking for a row between the two lists the same values, stops at the same figure, and
 * says so.
 */
final class HowManyCanMeet {

    /** What is the most where nothing says there is one. */
    private static final long NO_MOST = Long.MAX_VALUE;

    /** What stands at a part of an element this lists no values of. */
    private static final InParts<ObservedValue> LEFT_UNREAD = InParts.eachOfItsOwn(
            List.of(new ObservedValue.Unknown("more values than are listed")));

    private HowManyCanMeet() {
    }

    /**
     * What the rules leave the quantity that is the count of {@code counted} with {@code against}
     * added to it, as {@code read} has its container.
     *
     * <p>Alone, from none to the most it comes to ({@link #of}). With numbers of the input added
     * the sum runs wherever they do, and is left unbounded — except where what is added is the
     * size of the counted container, once taken away: the count is of elements the container
     * holds, so it is never more than that size and the difference is never above nought. The
     * difference has no end below, because the size has no end the rules say.
     *
     * <p>The one place the range is worked out, so a fact about it has no second place to be
     * stated in or to disagree with.
     */
    static NumericDomain.Bounds runsOf(CountedElements counted, LinearForm<NumericTerm> against,
                                       InputReading read) {
        if (against.coefs().isEmpty()) {
            return of(counted, read)
                    .map(end -> new NumericDomain.Bounds(Endpoint.inclusive(Count.of(0)),
                            Endpoint.inclusive(end)))
                    .orElse(BorderQuantity.NONE_OR_MORE);
        }
        return counted.counted().of() instanceof Quantity.Elements.OfOne
                && takesAwayTheSizeOfItsContainer(counted, against, read)
                ? new NumericDomain.Bounds(null, Endpoint.inclusive(Count.of(0)))
                : NumericDomain.Bounds.OPEN;
    }

    private static boolean takesAwayTheSizeOfItsContainer(CountedElements counted,
                                                          LinearForm<NumericTerm> against,
                                                          InputReading read) {
        if (against.coefs().size() != 1) {
            return false;
        }
        Map.Entry<NumericTerm, ExactRatio> only = against.coefs().entrySet().iterator().next();
        Position at = read.domain().at(counted.container());
        return only.getValue().equals(ExactRatio.ONE.negated()) && at != null
                && only.getKey().equals(sizeOf(counted.container(), at.type(), read));
    }

    /**
     * The most {@code counted} comes to as {@code read} has its container, or none where nothing
     * says.
     *
     * <p>Worked out once for each count a reading reads. The answer is a function of which count
     * it is and of the reading, and a count is cut at every comparison written about it, each of
     * which would otherwise list the element's values and read each of them again.
     */
    static Optional<Count> of(CountedElements counted, InputReading read) {
        return read.settled(TheMost.ASKED, new TheMost(counted));
    }

    /** The most {@code of} comes to, by which count it is. */
    private record TheMost(CountedElements of) {

        static final ReadingQuestion<TheMost, Optional<Count>> ASKED =
                new ReadingQuestion<>(TheMost::workedOut);

        private Optional<Count> workedOut(InputReading.Answering by) {
            return HowManyCanMeet.workedOut(of, by.read());
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof TheMost that && of.identity().equals(that.of.identity());
        }

        @Override
        public int hashCode() {
            return of.identity().hashCode();
        }
    }

    private static Optional<Count> workedOut(CountedElements counted, InputReading read) {
        long most = switch (counted.counted().of()) {
            case Quantity.Elements.OfOne _ -> mostOfOne(counted, read);
            case Quantity.Elements.OfAllInside(DecisionSubject outer, var _) ->
                    NestedContainersAddingUp.times(mostHeld(outer.inputPosition(), read),
                            mostOfOne(counted, read));
        };
        if (counted.differentAt().isPresent()) {
            most = toldApartAt(counted.differentAt().get(), counted, read, most);
        }
        return most == NO_MOST ? Optional.empty() : Optional.of(Count.of(most));
    }

    /** The most elements of one container at {@link CountedElements#container} the statement does
     *  not fail of. */
    private static long mostOfOne(CountedElements counted, InputReading read) {
        long most = mostHeld(counted.container(), read);
        List<TermPath> apart = ElementsKeptApart.placesAt(counted.container(), read);
        for (TermPath each : apart == null ? List.<TermPath>of() : apart) {
            most = toldApartAt(new Quantity.TheValue.AtAPlace(new DecisionSubject.AnInput(each)),
                    counted, read, most);
        }
        return most;
    }

    /**
     * The most the container at {@code container} holds, or {@link #NO_MOST} where nothing
     * says: what the rules leave the number that is how many it holds, which carries what its type
     * leaves it as well.
     *
     * <p>Not {@link Quantities#mostHeldAt}, which answers only where a rule counts the container —
     * the question there is whether the rules leave it room, and a container no rule measures is
     * not taken to be one they leave none.
     */
    private static long mostHeld(TermPath container, InputReading read) {
        Position at = read.domain().at(container);
        NumericTerm.TakenOf held = at == null ? null : sizeOf(container, at.type(), read);
        NumericDomain.Bounds runs = held == null ? null : read.quantities().runsBetween(held);
        int most = runs == null ? Integer.MAX_VALUE : CountDomain.mostFrom(runs.max());
        // Below none is a size no container has, which is the rules leaving the input nothing and
        // is said where that is asked; it is no end for a count.
        return (most == Integer.MAX_VALUE || most < 0) ? NO_MOST : most;
    }

    /** The number that is how many the container at {@code container} holds, or null where its
     *  type has no such number. */
    private static NumericTerm.TakenOf sizeOf(TermPath container, Type type, InputReading read) {
        RuleReadingSource source = read.rules();
        ValueName.Stdlib size = NumericMeasures.takenOf(type, source.inners());
        return size == null ? null : NumericTerm.TakenOf.howManyHeldAt(size, container, type,
                source.inners(), source.symbols());
    }

    /**
     * The most elements the statement does not fail of that all hold different values at
     * {@code place}, or {@code most} where that is no more: how many values stand there in such an
     * element, where every one of them is listed and read.
     *
     * <p>Two values are one only where they are so whatever their types are
     * ({@link WhichValue#surely}): taken for two where the types would make them one, the end is
     * looser and never wrong.
     */
    private static long toldApartAt(Quantity.TheValue place, CountedElements counted,
                                    InputReading read, long most) {
        TermPath container = counted.container();
        Type element = read.domain().typeAt(container.element(), read.rules());
        Optional<List<TermPath>> stated = PositionsAStatementReads.of(counted.meeting());
        List<TermPath> looked = new ArrayList<>(place.places());
        stated.ifPresent(looked::addAll);
        if (element == null) {
            return most;
        }
        Quantities quantities = read.quantities();
        ValuesOfAnElement.Taken taken = (at, _, every) -> {
            InParts<ObservedValue> there = (stated.isEmpty()
                    || looked.stream().anyMatch(at::standsAtUnderOrAround)) ? every.get() : null;
            return there == null ? LEFT_UNREAD : there;
        };
        ElementValues values = ElementValues.of(container, element, read.ruleReading(),
                ElementRules.NONE, _ -> true, (at, _) -> everyValueAt(at, quantities), taken);
        if (!values.listed().all()) {
            return most;
        }
        Set<Object> different = new HashSet<>();
        for (ObservedValue each : values.listed().values()) {
            if (different.size() >= most) {
                return most;
            }
            BorderQuantity.Observation alone = values.alone(each);
            if (counted.perElement().at(alone) instanceof AStatementAtARow.Answer.Fails) {
                continue;
            }
            TermPath at = AStatementAtARow.placeOf(alone, place);
            ObservedValue there = AStatementAtARow.valueAt(alone, at);
            WhichValue which = there == null ? null : alone.whichStandsAt(at, there);
            if (which == null) {
                return most;
            }
            different.add(which.surely());
        }
        return Math.min(most, different.size());
    }

    /**
     * Every value in the run the rules leave the number at {@code at}, each a part of its own, or
     * null where that is not a few values this can list: a number on no order, one whose run
     * has no end or fills, or one with more values in it than the element is listed at. A value
     * the rules take out of the run is listed too, which makes the end looser and never wrong.
     */
    private static InParts<ObservedValue> everyValueAt(TermPath at, Quantities quantities) {
        NumericTerm term = new NumericTerm.ValueOf(at);
        TermOrders orders = quantities.ordersOf(term);
        Carrier carrier = orders == null ? null : orders.observed();
        NumericDomain.Bounds run = carrier == null ? null : quantities.runsBetween(term);
        List<Place> every = run == null ? null : carrier.firstPlacesIn(
                new OrderedInterval(run.min(), run.max()), ElementValues.mostOfAPart());
        if (every == null) {
            return null;
        }
        return InParts.eachOfItsOwn(every.stream().map(carrier::valueOf).toList());
    }
}
