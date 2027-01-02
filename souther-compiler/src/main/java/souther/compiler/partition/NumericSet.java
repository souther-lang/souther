package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.Towards;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.numeric.WholeNumberSet;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * The numbers a question is about, as the set of them.
 *
 * <p><b>One vocabulary read in both directions.</b> A class of a number is about these numbers and
 * answers whether a row's number is one of them; a search for a value to write is asked for a value
 * whose number is one of them. Those are the two directions of one fact, and they are said here
 * once — so a reader that has a row and a reader that has to compose one cannot come to disagree
 * about which numbers were meant.
 *
 * <p><b>A set and not a chosen member of it.</b> Which of these a value is written at is a choice
 * about the value ({@link TermRealizations}), and it is made where the value is made. Projected to
 * one member before the question is asked, the answer about that member is all there is, and a
 * reader that took it for an answer about the set would say nothing writes a value in a range
 * because nothing writes one at the place it happened to pick.
 *
 * <p><b>Membership, and nothing about how to walk to a member.</b> Which numbers to try, how they
 * step and how far they run are three answers this does not have. How the values of a number step
 * is the carrier's — whole for a count, dense for a decimal or a moment — and how far they run is
 * the account's, since a part of a time stops where the part does and a whole number stops where
 * the carrier does. Answered here, one walk would stand for every account: a run between a tenth
 * and nine tenths would hold nothing because no whole number is in it, and a quotient past what an
 * int holds would be a number nothing offers.
 *
 * <p>Closed, with an arm per shape the rules leave. A rule that singles a value out leaves that
 * value and everything else; a rule that draws a line leaves the runs between the lines; and the
 * two on one position leave a run with the values singled out of it taken out. A shape added is an
 * arm here, and everything that reads one of these stops compiling until it says what it does
 * about the new shape.
 *
 * <p><b>Two kinds, because two questions are not asked alike.</b> Whether a number is one of these
 * ({@link #holds}) and where they lie ({@link #extent}) every shape answers exactly. Which runs
 * they make up and where membership turns ({@link OfRuns#region}, {@link OfRuns#turnsAt}) only a
 * set of runs has an answer to: the even numbers turn at every number, and held as the runs they
 * lie in they would be every number between. So a reader of either is handed a {@link OfRuns} and
 * says what it does with the other kind, and no reader takes an outer run for the set.
 */
public sealed interface NumericSet permits NumericSet.OfRuns, NumericSet.InTheNumbers {

    /** The values of {@code run} on {@code on}'s order. */
    static OfRuns ofTheRun(NumericDomain.Bounds run, Carrier on) {
        Place one = run.onePlace();
        return one != null ? new At(one) : new InARun(new Band(
                Band.endAt(null, boundOf(run.min(), on), Towards.ABOVE),
                Band.endAt(null, boundOf(run.max(), on), Towards.BELOW)));
    }

    /** The values of {@code run} on {@code on}'s order that are none of {@code taken}, each of
     *  which is a value of it. {@code run} holds more than one value. */
    static OfRuns ofTheRunExcept(NumericDomain.Bounds run, List<Place> taken, Carrier on) {
        OfRuns whole = ofTheRun(run, on);
        return (whole instanceof InARun(Band band) && !taken.isEmpty())
                ? new InARunExcept(band, taken) : whole;
    }

    private static Bound boundOf(Endpoint end, Carrier on) {
        return end == null ? null
                : Bound.at(new Level.OnACarrier(on, end.at()), end.inclusive());
    }

    /**
     * A set that is the runs of an order, possibly with values taken out of them: what a line or a
     * value singled out leaves. {@link #region} says exactly which numbers they are.
     */
    sealed interface OfRuns extends NumericSet
            permits At, AwayFrom, InARun, InARunExcept {

        /**
         * These numbers as the runs of {@code on}'s order they make up, exactly.
         *
         * <p>What a search for a value walks, which is the same set {@link #holds} answers about
         * and is said beside it for the same reason: a reader turning the shapes into runs itself
         * would be a second account of what each shape means.
         */
        LevelRegion region(Carrier on);

        /**
         * Every place whether a value is one of these can change at — the ends of a run and each
         * value singled out or taken out — and how one of these stands to it.
         *
         * <p>Not {@link #extent()}. The extent says nothing lies outside it, and a value taken out
         * of a run is inside the extent and still a place a value stops being one of these. A
         * reader choosing a value either side of each place where membership turns, from the
         * extent alone, would offer the hole as a member and never the values around it.
         */
        List<TurningPlace<Place>> turnsAt();

        @Override
        default WholeNumberSet wholeNumbers(Carrier on) {
            WholeNumberSet out = WholeNumberSet.NONE;
            for (LevelInterval run : region(on).parts()) {
                LevelInterval.WholeNumbers within = run.wholeNumbers();
                if (within == null) {
                    return null;
                }
                out = out.or(WholeNumberSet.ofRuns(
                        WholeNumberRuns.one(within.least(), within.most())));
            }
            return out;
        }

        @Override
        default boolean someStands(Rel rel, Place at, Carrier on) {
            boolean whole = on.spacing() == Granularity.DISCRETE;
            return region(on).meet(LevelRegion.where(rel, new Level.OnACarrier(on, at))).parts()
                    .stream().anyMatch(run -> !whole || holdsAWholeNumber(run));
        }

        /** Whether {@code run} holds a whole number, which it does as far as can be told where an
         *  end of it is not worked out: two and three have a run between them and none in it. */
        private static boolean holdsAWholeNumber(LevelInterval run) {
            LevelInterval.WholeNumbers within = run.wholeNumbers();
            return within == null || within.least() == null || within.most() == null
                    || within.least().compareTo(within.most()) <= 0;
        }
    }

    /** Exactly the value a rule singled out. */
    record At(Place value) implements OfRuns {

        @Override
        public boolean someStands(Rel rel, Place at, Carrier on) {
            return rel.holds(value.compareTo(at));
        }

        @Override
        public boolean holds(Place at, Carrier carrier) {
            return at.sameAs(value);
        }

        @Override
        public NumericDomain.Bounds extent() {
            return new NumericDomain.Bounds(new Endpoint(value, true), new Endpoint(value, true));
        }

        @Override
        public NumericDomain.Bounds asOneRun() {
            return extent();
        }

        @Override
        public LevelRegion region(Carrier on) {
            return LevelRegion.point(new Level.OnACarrier(on, value));
        }

        @Override
        public List<TurningPlace<Place>> turnsAt() {
            return List.of(new TurningPlace<>(value, Rel.EQ));
        }
    }

    /**
     * None of the values any rule singled out, which is the set those leave behind.
     *
     * <p>Held as what it excludes rather than as the runs between them. The values a rule singles
     * out need not be on an order that has runs at all, and what this says — anything but these —
     * is what a search for a value is asked and is what a row is read against.
     */
    record AwayFrom(List<Place> values) implements OfRuns {

        public AwayFrom {
            values = List.copyOf(values);
            if (values.isEmpty()) {
                throw new IllegalArgumentException(
                        "away from no values is the whole order, which no rule singling one out"
                                + " leaves");
            }
        }

        @Override
        public boolean holds(Place at, Carrier carrier) {
            return values.stream().noneMatch(at::sameAs);
        }

        /** As far as the order runs, either way: what a rule holds a number away from leaves every
         *  number but those, and they are holes rather than ends. */
        @Override
        public NumericDomain.Bounds extent() {
            return new NumericDomain.Bounds(null, null);
        }

        @Override
        public NumericDomain.Bounds asOneRun() {
            return null;
        }

        @Override
        public LevelRegion region(Carrier on) {
            LevelRegion left = LevelRegion.EVERYTHING;
            for (Place value : values) {
                left = left.without(new Level.OnACarrier(on, value));
            }
            return left;
        }

        @Override
        public List<TurningPlace<Place>> turnsAt() {
            return awayFrom(values);
        }
    }

    /** Inside one of the runs the lines a rule drew cut the position into. */
    record InARun(Band run) implements OfRuns {

        @Override
        public boolean holds(Place at, Carrier carrier) {
            return run.holds(new Level.OnACarrier(carrier, at));
        }

        @Override
        public NumericDomain.Bounds extent() {
            return new NumericDomain.Bounds(run.lineBelow(null), run.lineAbove(null));
        }

        @Override
        public NumericDomain.Bounds asOneRun() {
            return extent();
        }

        @Override
        public LevelRegion region(Carrier on) {
            return run.region();
        }

        @Override
        public List<TurningPlace<Place>> turnsAt() {
            return endsOf(extent());
        }
    }

    /**
     * Inside one of the runs the lines cut the position into, and none of the values singled out
     * of that run.
     *
     * <p>What a value singled out beside a line leaves of the run it falls in. The run is not cut
     * at the value: the values below it and above it are ones the rules treat alike, and two
     * classes there would ask the rows for a distinction nothing in the model makes.
     *
     * @param excluded the values singled out that fall inside {@code run}, none of them twice
     */
    record InARunExcept(Band run, List<Place> excluded) implements OfRuns {

        public InARunExcept {
            excluded = List.copyOf(excluded);
            if (excluded.isEmpty()) {
                throw new IllegalArgumentException(
                        "a run with nothing taken out of it is the run, which is InARun");
            }
        }

        @Override
        public boolean holds(Place at, Carrier carrier) {
            return run.holds(new Level.OnACarrier(carrier, at))
                    && excluded.stream().noneMatch(at::sameAs);
        }

        /** The run's own ends: what is taken out is holes inside it and not where it stops. */
        @Override
        public NumericDomain.Bounds extent() {
            return new NumericDomain.Bounds(run.lineBelow(null), run.lineAbove(null));
        }

        /** The run's ends moved past the values taken out at them, where those are all there are;
         *  a value taken out inside the run is a hole no pair of ends leaves out. */
        @Override
        public NumericDomain.Bounds asOneRun() {
            Trimmed ends = trimmed(run.lineBelow(null), run.lineAbove(null), excluded);
            return ends.holes().isEmpty() ? new NumericDomain.Bounds(ends.low(), ends.high())
                    : null;
        }

        /**
         * The ends {@code low} and {@code high} leave with {@code taken} taken out: a value at an
         * end the run keeps moves that end past it, and the rest are holes between them.
         *
         * <p>One reading, for the set's own ends and for the words a report names the class by. Read
         * twice, a class could be named {@code 10 < x} while its ends said ten was in it.
         */
        static Trimmed trimmed(Endpoint low, Endpoint high, List<Place> taken) {
            List<Place> holes = new ArrayList<>();
            for (Place each : taken) {
                Endpoint below = low == null ? null : low.without(each);
                Endpoint above = high == null ? null : high.without(each);
                if (below != null) {
                    low = below;
                } else if (above != null) {
                    high = above;
                } else {
                    holes.add(each);
                }
            }
            return new Trimmed(low, high, holes);
        }

        /** The ends a run is left with, and the values taken out between them. */
        record Trimmed(Endpoint low, Endpoint high, List<Place> holes) {

            Trimmed {
                holes = List.copyOf(holes);
            }
        }

        @Override
        public LevelRegion region(Carrier on) {
            LevelRegion left = run.region();
            for (Place value : excluded) {
                left = left.without(new Level.OnACarrier(on, value));
            }
            return left;
        }

        /** The run's ends, and each value taken out of it. */
        @Override
        public List<TurningPlace<Place>> turnsAt() {
            List<TurningPlace<Place>> out = new ArrayList<>(endsOf(extent()));
            out.addAll(awayFrom(excluded));
            return List.copyOf(out);
        }
    }

    /**
     * Exactly the whole numbers {@code numbers} holds, which a comparison of a number against a
     * weighed one leaves it: {@code 2·x = c} is true at the even numbers of {@code c} and no
     * other.
     *
     * <p>Held as progressions and never as the runs between lines: the members of a remainder are
     * no run, and a line drawn through them is no place the model's rules name. That is why this
     * answers {@link #holds} exactly and is no run of the order ({@link #asOneRun} is none).
     *
     * <p><b>No runs and no turning places.</b> A search that walks this set takes its candidates
     * from the numbers ({@link WholeNumberSet#nearestMember}) and asks {@link #holds} of each; a
     * reader that wants which numbers are held asks {@link #holds}.
     */
    record InTheNumbers(WholeNumberSet numbers) implements NumericSet {

        public InTheNumbers {
            if (numbers == null || numbers.isNone()) {
                throw new IllegalArgumentException("a class holds some whole number");
            }
        }

        @Override
        public boolean holds(Place at, Carrier carrier) {
            return Count.number(at).exactly().floor()
                    instanceof ExactAnswer.Held<BigInteger>(BigInteger whole)
                    && Count.number(at).exactly().isWhole() && numbers.holds(whole);
        }

        @Override
        public NumericDomain.Bounds extent() {
            return new NumericDomain.Bounds(end(numbers.least()), end(numbers.greatest()));
        }

        /** None: whatever the ends, the numbers between them are left out. */
        @Override
        public NumericDomain.Bounds asOneRun() {
            return null;
        }

        @Override
        public boolean someStands(Rel rel, Place at, Carrier on) {
            NumericDomain.Bounds ends = extent();
            boolean below = ends.min() == null || ends.min().at().compareTo(at) < 0;
            boolean above = ends.max() == null || ends.max().at().compareTo(at) > 0;
            return switch (rel) {
                case LT -> below;
                case GT -> above;
                case NE -> below || above;
                case EQ -> holds(at, on);
                case LE -> below || holds(at, on);
                case GE -> above || holds(at, on);
            };
        }

        @Override
        public WholeNumberSet wholeNumbers(Carrier on) {
            return numbers;
        }

        private static Endpoint end(BigInteger at) {
            return at == null ? null : Endpoint.inclusive(Count.of(new BigDecimal(at)));
        }
    }

    /**
     * Whether {@code at} is one of these numbers, on the order they are counted on.
     *
     * <p>The set's own answer, because the set is what knows. Asked by a reader walking the shapes
     * itself, the walk would be a second place the shapes are enumerated, and a shape added is
     * exactly where a second walk is not.
     */
    boolean holds(Place at, Carrier carrier);

    /**
     * Whether some of these numbers stands in {@code rel} to {@code at}, on the order {@code on}.
     *
     * <p>False is a proof that none does, so none standing in the relation's denial is a proof that
     * every one stands in it. Asked of the numbers and never of where a class of them stands among
     * the classes beside it: a value singled out of a run is a class, and the rest of the run is
     * one on both sides of it, so classes stand in no one order of the values.
     */
    boolean someStands(Rel rel, Place at, Carrier on);

    /** The whole numbers among these, on the order {@code on} — or null where an end of them is
     *  not worked out. */
    WholeNumberSet wholeNumbers(Carrier on);

    /**
     * The ends outside which this holds nothing, open at either end where it runs as far as the
     * order does.
     *
     * <p>Where this set lies, which is a fact about the set and the other half of what membership
     * says. Not how to walk to a member of it: how the numbers step and how many of them are worth
     * trying stay with the account, and this only keeps that walk from starting where there is
     * nothing — a year at or after two thousand is eight numbers to try and a billion to step over
     * to reach them.
     *
     * <p>Asked rather than worked out by a reader looking at which shape it holds, for the reason
     * membership is: a shape added is answered here, not in however many walks had a condition on
     * the shapes they knew.
     */
    NumericDomain.Bounds extent();

    /**
     * Ends that hold exactly these numbers — every number between them is one of these and none
     * outside them is — or null where this set gives none.
     *
     * <p>Not {@link #extent()}, and the difference is what a walk's bound rests on. The extent says
     * nothing lies outside it; this says nothing between the ends is left out. A walk whose figure
     * counts the numbers it admits spends nothing on a number it steps over and turns down, so it
     * is bounded only where it is handed ends that hold nothing to turn down — and where the ends
     * are carried onto another number first, one hole in these becomes as many numbers as the
     * carrying spreads it over.
     *
     * <p><b>One way only.</b> Ends given are the set; null is no claim that the set has holes.
     * Worked out of the ends and the values taken out, and not of what the order holds between
     * them: on the whole numbers the run above two and a half without three is the run from four,
     * and it gives none. That is the side that claims less — a reader handed nothing composes
     * nothing out of these ends, and a reader handed ends that held a hole would walk it
     * unbounded.
     */
    NumericDomain.Bounds asOneRun();

    /** The places of the ends {@code bounds} has. */
    private static List<TurningPlace<Place>> endsOf(NumericDomain.Bounds bounds) {
        List<TurningPlace<Place>> out = new ArrayList<>();
        if (bounds.min() != null) {
            out.add(new TurningPlace<>(bounds.min().at(),
                    bounds.min().inclusive() ? Rel.GE : Rel.GT));
        }
        if (bounds.max() != null) {
            out.add(new TurningPlace<>(bounds.max().at(),
                    bounds.max().inclusive() ? Rel.LE : Rel.LT));
        }
        return List.copyOf(out);
    }

    private static List<TurningPlace<Place>> awayFrom(List<Place> values) {
        return values.stream().map(value -> new TurningPlace<>(value, Rel.NE)).toList();
    }
}
