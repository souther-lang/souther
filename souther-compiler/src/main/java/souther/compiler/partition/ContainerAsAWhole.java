package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.DeclaredBounds;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeView;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.Quantity;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.Type;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SequencedSet;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The numbers of a container as a whole that what its elements answer turns on — what they come
 * to at a place, how many there are — each fixed at a number before an element is chosen.
 *
 * <p><b>Fixed first, because an element's answer reads them.</b> A statement about an element that
 * reads the total of its container answers one way in a container coming to one total and another
 * way in another, so no element can be grouped by what it answers until the total is a number.
 * With every one of them fixed, each is a number beside the element as any input's is, and where
 * the element's own numbers turn over is worked out against it ({@link AStatementAtARow#turnsAt}).
 *
 * <p><b>An element read with those numbers where they are fixed.</b> A row holding the elements of
 * a group alone comes to what they come to, which is not the number fixed. So the group is read
 * with its own places answered by the row holding it and every number of the whole answered as
 * fixed ({@link Fixed#beside}, read through {@link BorderQuantity.Observation#fixedAt}): what it
 * answers in any container coming to them.
 *
 * <p><b>Then the elements are moved to come to it.</b> The elements a sharing draws are the values
 * they were listed at, and a total of them is whatever those come to. Each is moved at every place
 * a total adds up, once for each place to the one number every total of it asks, inside the run of
 * that place it answers alike over and the region leaves it, its other numbers held to the runs
 * they answer alike over and moved with it where a rule ties them to it ({@link Sized#spread}).
 * Which values reach the number is worked out exactly over those runs, so a total the elements can
 * come to is one they are moved to.
 *
 * <p><b>And asked of the region before it is offered.</b> A container is the region's to admit,
 * the container of none as much as any: with how many it holds and every number of the whole
 * standing, the region is asked of each element ({@link Sized#admits}), and what it refuses —
 * a class, a hole, a rule tying one field of an element to another or to a total — is no
 * container offered. Read again whole before it is offered, as every container is.
 */
final class ContainerAsAWhole {

    /** The most values of each run between the turns a total nothing asks is tried at. */
    private static final int MOST_VALUES_OF_EACH_RUN =
            CompositionBudget.TOTALS_A_COUNT_IS_TRIED_AT.maximum();

    private static final int MOST_ELEMENTS =
            CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    private static final int MOST_RUNS =
            CompositionBudget.RUNS_A_COUNTS_ELEMENTS_CAN_COME_TO.maximum();

    private static final int MOST_MOVED_FURTHER =
            CompositionBudget.CONTAINERS_A_COUNT_IS_OFFERED.maximum();

    private static final int MOST_VALUES_MOVED_TO =
            CompositionBudget.VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED.maximum();

    /**
     * A total the row asks of the container, and the numbers it is tried at.
     *
     * @param term  the total
     * @param asked the numbers the demand on it leaves: what a container composed comes to is one
     *              of them, the container of none's nought among them. Which of them are tried is
     *              chosen where every number of the whole is ({@link ContainerAsAWhole#of})
     * @param named the number the demand names, where it names one
     * @param adds  the orders the total is measured on
     */
    record ATotal(NumericTerm term, NumericSet asked, Place named, TermOrders adds) {

        ATotal {
            Objects.requireNonNull(term, "a total is a number");
            Objects.requireNonNull(asked, "asked to be some numbers");
            Objects.requireNonNull(adds, "on some order");
            Objects.requireNonNull(adds.answered(), "that answers a number");
        }

        /** The order the total's numbers are answered on. */
        Carrier on() {
            return adds.answered();
        }
    }

    /**
     * One number of the container as a whole and the numbers it is tried at.
     *
     * @param term    the number
     * @param added   what each element adds to it, where it is a total; null for how many there are
     * @param carrier the order each element's number at the place a total adds up is written on;
     *                null for how many there are
     */
    private record OneNumber(NumericTerm term, NumbersOfTheWhole.AddedUp added, Carrier carrier,
                             TermRealizations.Tried tried) {}

    private final TermPath container;
    /** What an element is declared as, which says how a place inside it is read and written. */
    private final Type declared;
    private final BehaviorInputs walks;
    private final List<OneNumber> numbers;
    /** What the row asks the container to come to, which the container of none is held to as
     *  every container is. */
    private final List<ATotal> asked;
    /** The number the rules count the container by, or null where nothing counts it
     *  ({@link ContainersAddingUp#countTaken}). */
    private final NumericTerm.FromOnePosition counted;
    /** Whether a statement reads how many the container holds, which then stands beside an
     *  element as the totals do. */
    private final boolean sizeIsRead;
    /** The orders the numbers inside an element are written on, which an element is asked of the
     *  region at. */
    private final Quantities measuring;
    /** Whether holding the container to the most elements a count composes one with took a
     *  number away from one of the numbers of the whole: a number left only to a larger
     *  container is one the figure stopped, and not one the model refuses. */
    private final boolean cutByTheFigure;

    private ContainerAsAWhole(TermPath container, TypeView view, RuleReadingContext reading,
                              List<OneNumber> numbers, List<ATotal> asked,
                              NumericTerm.FromOnePosition counted, boolean sizeIsRead,
                              Quantities measuring, boolean cutByTheFigure) {
        this.container = container;
        this.declared = ((Shape.Container) view.shape()).element();
        this.walks = new BehaviorInputs(List.of(), List.of(), reading.source(), reading.policy());
        this.numbers = List.copyOf(numbers);
        this.asked = List.copyOf(asked);
        this.counted = counted;
        this.sizeIsRead = sizeIsRead;
        this.measuring = measuring;
        this.cutByTheFigure = cutByTheFigure;
    }

    /** Whether nothing of the container as a whole is fixed, which is every count that reads only
     *  its elements and what stands beside them. */
    boolean isEmpty() {
        return numbers.isEmpty();
    }

    /** Where inside an element the numbers are that the elements are moved at to come to a total:
     *  those a total adds up, whatever it is to be. */
    Set<TermPath> placesMoved() {
        Set<TermPath> out = new LinkedHashSet<>();
        for (OneNumber one : numbers) {
            if (one.added() != null) {
                out.add(one.added().place());
            }
        }
        return Collections.unmodifiableSet(out);
    }

    /**
     * What the row asks of {@code container} as a whole — {@code totals}, and {@code size} where how
     * many it holds is read — and what the statements {@code asked} read of it, or null where one
     * of them is a number this does not fix: a total of a place whose elements are not written on
     * whole numbers.
     *
     * <p>A total the statements read and the row does not ask is tried where they turn over on it,
     * inside what the region leaves it ({@link #turningOn}), the elements being moved to come to
     * it; {@code beside} is where the numbers beside the elements are fixed, which those turns
     * read. How
     * many the container holds is fixed where a statement reads it, or where a total is of a form
     * of its elements' numbers, which comes to so much more for each element it holds; it is tried
     * at what the rules and the region leave it ({@link ContainersAddingUp#howMany}) and the row
     * asks of it ({@code size}). Both are asked of the owner every other search asks, so a number
     * the rules refuse is never one a container is composed to come to.
     *
     * @param oneContainer whether the elements are those of one container standing at
     *                     {@code container}; those of several put end to end are not what the
     *                     number the rules count one by says, so nothing counts them
     */
    static ContainerAsAWhole of(TermPath container, TypeView view, boolean oneContainer,
                                List<CardinalityComposer.Asked> asked, List<ATotal> totals,
                                Map<NumericTerm, Place> beside, NumericSet size,
                                Quantities measuring, SearchRegion within,
                                RuleReadingContext reading) {
        Map<NumericTerm, OneNumber> out = new LinkedHashMap<>();
        boolean howManyIsRead = false;
        NumericTerm.FromOnePosition counted = !oneContainer ? null
                : ContainersAddingUp.countTaken(view, container, reading);
        SearchRegion composable = composableIn(counted, within);
        for (ATotal each : totals) {
            NumbersOfTheWhole.AddedUp added = NumbersOfTheWhole.addedUp(each.term());
            Carrier carrier = carrierAt(added, measuring);
            if (added == null || carrier == null) {
                return null;
            }
            out.put(each.term(), new OneNumber(each.term(), added, carrier,
                    TermRealizations.onTheOrder(each.asked(), each.adds(), each.named(),
                            composable, UsualPlaces.of(each.adds().term(), each.on(),
                                    reading.today()))));
        }
        NumericTerm many = null;
        for (CardinalityComposer.Asked each : asked) {
            if (!(each instanceof CardinalityComposer.Asked.SoManyMeeting meeting)) {
                continue;
            }
            for (NumericTerm term : meeting.perElement().numbers()) {
                if (!NumbersOfTheWhole.ofTheWhole(term, container)) {
                    continue;
                }
                if (NumbersOfTheWhole.howManyItHolds(term, container)) {
                    howManyIsRead = true;
                    many = term;
                    continue;
                }
                if (out.containsKey(term)) {
                    continue;
                }
                NumbersOfTheWhole.AddedUp added = NumbersOfTheWhole.addedUp(term);
                Carrier carrier = carrierAt(added, measuring);
                TermRealizations.Tried left = carrier == null ? null
                        : turningOn(term, asked, beside, measuring, composable, reading);
                if (left == null) {
                    return null;
                }
                out.put(term, new OneNumber(term, added, carrier, left));
            }
        }
        boolean formed = out.values().stream().anyMatch(each ->
                !each.added().weight().equals(ExactRatio.ONE) || !each.added().constant().isZero());
        if (howManyIsRead || formed) {
            NumericTerm holds = many != null ? many : new NumericTerm.ValueOf(container);
            out.put(holds, new OneNumber(holds, null, null, sizes(
                    ContainersAddingUp.howMany(view, container, within, reading, null), size)));
        }
        boolean cut = false;
        if (composable != within) {
            for (NumericTerm each : out.keySet()) {
                cut |= !Objects.equals(within.projectionOf(each), composable.projectionOf(each));
            }
        }
        return new ContainerAsAWhole(container, view, reading, new ArrayList<>(out.values()),
                totals, counted, howManyIsRead, measuring, cut);
    }

    /**
     * The region the numbers of {@code container} as a whole are chosen in: {@code within}, with
     * the container holding no more elements than a count composes one with.
     *
     * <p>Every number of the whole is chosen here — a total the row asks ({@link ATotal}) and one
     * the statements only read ({@link #turningOn}). Where a rule relates a total to how many
     * elements add up to it, the region asked of every size leaves a total no container composed
     * here comes to, and a total chosen there is one no elements are drawn for. The region as it
     * is where nothing counts the container, or it cannot carry the bound.
     */
    private static SearchRegion composableIn(NumericTerm.FromOnePosition counted,
                                             SearchRegion within) {
        return counted != null && within.assuming(new LinearForm<>(
                        ExactRatio.of(-MOST_ELEMENTS), Map.of(counted, ExactRatio.ONE)), Rel.LE)
                instanceof SearchRegion.Assumption.Taken(SearchRegion taken) ? taken : within;
    }

    /**
     * The numbers a total nothing asks of is tried at: where the statements turn over on it, with
     * the numbers beside the elements where {@code beside} fixes them, and values inside each run
     * between — all of them inside what the region leaves it. A statement whose turn reads an
     * element as well turns nowhere the total alone says, and adds no place. Nowhere where the
     * region leaves the total nowhere: the container of none is no choice of these, and is looked
     * at apart from them ({@link #ofNone}).
     */
    private static TermRealizations.Tried turningOn(NumericTerm term,
                                                    List<CardinalityComposer.Asked> asked,
                                                    Map<NumericTerm, Place> beside,
                                                    Quantities measuring, SearchRegion within,
                                                    RuleReadingContext reading) {
        TermOrders orders = measuring.ordersOf(term);
        Carrier carrier = orders == null ? null : orders.answered();
        if (carrier == null) {
            return null;
        }
        Set<CompositionRepertoire> unnamed = EnumSet.noneOf(CompositionRepertoire.class);
        NumericDomain.Bounds run =
                NumericDomain.FormProjection.runLeftBy(within.projectionOf(term));
        if (run == null) {
            return new TermRealizations.Tried(List.of(),
                    new TermRealizations.Remainder.Exhausted());
        }
        List<ExactRatio> turns = new ArrayList<>();
        // As many values of each run as an element of whole numbers needs for every remainder of
        // the total a statement puts it on the line at ({@link AStatementAtARow#remaindersOf}),
        // up to the figure.
        int remainders = 1;
        for (CardinalityComposer.Asked one : asked) {
            List<ExactRatio> where = one.turnsAt(term, beside);
            if (where != null) {
                turns.addAll(where);
            }
            remainders = Math.max(remainders, one.remaindersOf(term));
        }
        Set<CompositionCapacity> unheld = new LinkedHashSet<>();
        List<Place> places = CardinalityComposer.valuesAlong(carrier, run, turns,
                Math.min(remainders, MOST_VALUES_OF_EACH_RUN),
                UsualPlaces.of(term, carrier, reading.today()), unheld, unnamed).values();
        TermRealizations.Remainder rest = unnamed.isEmpty()
                ? new TermRealizations.Remainder.StoppedAt(
                        CompositionBudget.TOTALS_A_COUNT_IS_TRIED_AT)
                : new TermRealizations.Remainder.SomeOf(unnamed);
        // A place a statement turns at that this could not write is a total not tried for want of
        // a number, which is said as that and not as the figure.
        return new TermRealizations.Tried(places, unheld.isEmpty() ? rest
                : new TermRealizations.Remainder.NotHeld(unheld, rest));
    }

    /** The order the numbers at the place a total adds up are written on, where it counts in
     *  whole numbers — the elements are moved by whole steps to come to the total. */
    private static Carrier carrierAt(NumbersOfTheWhole.AddedUp added, Quantities measuring) {
        if (added == null) {
            return null;
        }
        TermOrders orders = measuring.ordersOf(new NumericTerm.ValueOf(added.place()));
        Carrier carrier = orders == null ? null : orders.observed();
        return carrier != null && carrier.countsInWholeNumbers() ? carrier : null;
    }

    /**
     * How many the container may hold: what {@code left} leaves, of the counts the row asks for
     * where it asks ({@code size}), from one up to the most a count composes it with. Nothing where
     * the rules leave no count at all; stopped at that most where they leave more. Not none: the
     * container of none is looked at apart from every choice of the whole ({@link #ofNone}).
     */
    private static TermRealizations.Tried sizes(DeclaredBounds.CountRange left, NumericSet size) {
        if (left == null || left.empty()) {
            return new TermRealizations.Tried(List.of(),
                    new TermRealizations.Remainder.Exhausted());
        }
        List<Place> out = new ArrayList<>();
        for (int many = Math.max(1, left.least()); many <= Math.min(left.most(), MOST_ELEMENTS);
                many++) {
            if (size == null || size.holds(Count.of(many), Carrier.WHOLE)) {
                out.add(Count.of(many));
            }
        }
        return new TermRealizations.Tried(out, left.most() > MOST_ELEMENTS
                ? new TermRealizations.Remainder.StoppedAt(
                        CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH)
                : new TermRealizations.Remainder.Exhausted());
    }

    /**
     * Every choice of a number for each number of the whole, up to the figure the choices of
     * several totals are held to, and why there are no more — with the most elements a count
     * composes a container with among them where holding the container to it took a number away
     * ({@link #composableIn}).
     */
    TermRealizations.Together choices() {
        List<TermRealizations.Tried> each = new ArrayList<>();
        for (OneNumber one : numbers) {
            each.add(one.tried());
        }
        TermRealizations.Together out = TermRealizations.Together.of(each);
        if (!cutByTheFigure) {
            return out;
        }
        return new TermRealizations.Together(out.each(), out.rest().and(CompositionShortfall.of(
                Set.of(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH))));
    }

    /**
     * The numbers of the whole at one choice, in the order {@link #choices} hands them. How many
     * the container holds stands beside an element only where a statement reads it.
     */
    Fixed at(List<Place> chosen) {
        Map<NumericTerm, Place> fixed = new LinkedHashMap<>();
        Integer many = null;
        for (int each = 0; each < numbers.size(); each++) {
            OneNumber one = numbers.get(each);
            if (one.added() != null) {
                fixed.put(one.term(), chosen.get(each));
                continue;
            }
            for (int held = 0; held <= MOST_ELEMENTS; held++) {
                if (Count.number(chosen.get(each)).at().compareTo(BigDecimal.valueOf(held)) == 0) {
                    many = held;
                }
            }
            if (sizeIsRead) {
                fixed.put(one.term(), chosen.get(each));
            }
        }
        return new Fixed(fixed, many);
    }

    /**
     * The numbers of the whole the container of none comes to — nought for every total, which is
     * what adding up nothing comes to, and none held — or null where the row asks a total that
     * nought is not.
     *
     * <p>Apart from {@link #choices}: no element is drawn for it, so no number of the whole is
     * chosen for one to answer by, and what it comes to is read off it. Whether the region leaves
     * it is asked as of every container ({@link Sized#admits}).
     */
    Fixed ofNone() {
        for (ATotal each : asked) {
            if (!each.asked().holds(Count.of(0), each.on())) {
                return null;
            }
        }
        Map<NumericTerm, Place> fixed = new LinkedHashMap<>();
        for (OneNumber one : numbers) {
            if (one.added() != null || sizeIsRead) {
                fixed.put(one.term(), Count.of(0));
            }
        }
        return new Fixed(fixed, 0);
    }

    /**
     * The numbers of the container as a whole at one choice of each, and how many elements it
     * holds where that is fixed.
     */
    final class Fixed {

        private final Map<NumericTerm, Place> fixed;
        private final Integer many;

        private Fixed(Map<NumericTerm, Place> fixed, Integer many) {
            this.fixed = Collections.unmodifiableMap(new LinkedHashMap<>(fixed));
            this.many = many;
        }

        /** How many the container holds, or null where that is not fixed. */
        Integer many() {
            return many;
        }

        /**
         * {@code beside} with every number of the whole standing where it is fixed: what a reading
         * of some of the elements answers for them ({@link BorderQuantity.Observation#fixedAt}),
         * so that what a group answers is what it answers in any container coming to them. Read
         * off the group instead, they would be what the group alone comes to.
         */
        Map<NumericTerm, Place> beside(Map<NumericTerm, Place> beside) {
            Map<NumericTerm, Place> out = new LinkedHashMap<>(beside);
            out.putAll(fixed);
            return out;
        }

        /**
         * Whether {@code held} elements can come to every total fixed together: the totals adding
         * up one place each say what the numbers there come to, and where two of them say
         * different things no elements meet both.
         */
        boolean comesTogetherIn(int held) {
            return owedAtEachPlace(held) != null;
        }

        /**
         * A container of {@code held} elements coming to these numbers, in {@code within}: the
         * region with how many it holds and every number fixed standing, which the elements are
         * moved in and each container is asked of.
         */
        Sized holding(SearchRegion within, int held) {
            Map<NumericTerm, Place> standing = new LinkedHashMap<>(fixed);
            if (counted != null) {
                standing.put(counted, Count.of(held));
            }
            return new Sized(this, standing.isEmpty() ? within : within.given(standing), held);
        }

        /**
         * What the numbers at each place a total adds up are to come to across {@code held}
         * elements for every total to stand where it is fixed — one number for each place,
         * whichever totals of it are fixed — or null where some total asks no whole number of
         * them, or two totals of one place ask two.
         */
        private Map<TermPath, Owed> owedAtEachPlace(int held) {
            Map<TermPath, Owed> out = new LinkedHashMap<>();
            for (OneNumber one : numbers) {
                if (one.added() == null) {
                    continue;
                }
                BigInteger target = owed(one, Count.number(fixed.get(one.term())), held);
                if (target == null) {
                    return null;
                }
                Owed had = out.putIfAbsent(one.added().place(),
                        new Owed(one.added().place(), one.carrier(), target));
                if (had != null && !had.target().equals(target)) {
                    return null;
                }
            }
            return out;
        }

        /** Whether {@code elements} come to every total fixed, each worked out of them. */
        private boolean comeToEvery(List<ObservedValue> elements) {
            for (OneNumber one : numbers) {
                if (one.added() == null) {
                    continue;
                }
                List<String> fields = fieldsInside(one.added().place());
                BigInteger target = owed(one, Count.number(fixed.get(one.term())),
                        elements.size());
                if (fields == null || target == null) {
                    return false;
                }
                BigInteger sum = BigInteger.ZERO;
                for (ObservedValue each : elements) {
                    BigInteger at = wholeAt(each, fields, one.carrier());
                    if (at == null) {
                        return false;
                    }
                    sum = sum.add(at);
                }
                if (!sum.equals(target)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * What the numbers at the place {@code one} adds up are to come to across {@code held}
         * elements for it to stand at {@code total}: the total less what the elements add beside
         * their numbers, over the weight — or null where that is no whole number.
         */
        private BigInteger owed(OneNumber one, Count total, int held) {
            ExactAnswer<ExactRatio> owed = one.added().constant().times(ExactRatio.of(held))
                    .flatMap(beside -> total.exactly().minus(beside))
                    .flatMap(left -> left.dividedBy(one.added().weight()));
            return owed instanceof ExactAnswer.Held<ExactRatio>(ExactRatio whole)
                    ? whole.wholeOrNull() : null;
        }
    }

    /**
     * A container of so many elements coming to the numbers of one {@link Fixed}, and the region
     * with those standing: what the elements are moved in, and what every container of them is
     * asked of before it is offered.
     */
    final class Sized {

        private final Fixed fixed;
        private final SearchRegion region;
        private final int held;
        /** What the region answers of each element, kept for the containers that hold it again. */
        private final Map<ObservedValue, Boolean> admitted = new HashMap<>();

        private Sized(Fixed fixed, SearchRegion region, int held) {
            this.fixed = fixed;
            this.region = region;
            this.held = held;
        }

        /** Whether the region leaves a container of so many coming to these numbers: where a rule
         *  relates a total to how many add up to it, a size it refuses is one no elements are
         *  drawn for. */
        boolean leavesSomething() {
            return region.emptiness().isEmpty();
        }

        /**
         * Whether {@code elements} are a container the row and the region leave: as many as this
         * holds, coming to every total fixed, each element one the region leaves with its numbers
         * standing beside these, and all of them ones that {@code stand} together.
         *
         * <p>The one question every container is offered on, the container of none's included —
         * what any reading on the way did not see, a class or a hole or a rule tying a number of
         * an element to another, the region answers here.
         *
         * @param parts where inside an element the numbers the region is asked at stand
         * @param stand which elements the container may hold beside which
         */
        boolean admits(List<ObservedValue> elements, List<TermPath> parts,
                       ElementsSideBySide stand) {
            if (elements.size() != held || !fixed.comeToEvery(elements) || !leavesSomething()) {
                return false;
            }
            return elements.stream().allMatch(each -> leaves(each, parts))
                    && stand.standTogether(elements);
        }

        /** Whether the region leaves {@code element}, with the numbers it holds at {@code parts}
         *  standing beside these. */
        private boolean leaves(ObservedValue element, List<TermPath> parts) {
            return admitted.computeIfAbsent(element, each ->
                    region.given(numbersOf(each, parts)).emptiness().isEmpty());
        }

        /**
         * {@code drawn} with its elements moved at every place a total adds up, so that they come
         * to every total fixed — or null where no values of the runs they are moved in come to it.
         *
         * <p>Once for each place, to the one number every total of it asks there
         * ({@link Fixed#owedAtEachPlace}): moved once for each total, the second of two totals of
         * one place would undo the first. The places the value of a group is read at come first:
         * which value each group holds is settled before what else its elements are.
         *
         * <p><b>Elements drawn holding one value hold one value where they are moved to, and those
         * of another group another.</b> So where a move moves that value, a group is moved as one:
         * it adds its number once for each element it holds, and no two groups are moved to one
         * value. Where the value stands, each element is moved on its own, and a group is what
         * it was. A place the value is not read at is moved with the value standing, and with the
         * group as one where that comes to nothing, since a rule may tie the one to the other. An
         * element of no group is moved on its own, which is a group of one that nothing tells
         * from another.
         *
         * <p>An element may start from any value it answers alike to, which the way it was drawn
         * in lists for it: they answer every statement the same, and the run one of them stands in
         * may reach where another's does not. Each start is moved inside the run of the place it
         * answers alike over and the region leaves it, with its other numbers held to theirs
         * ({@link Move#optionsOf}). What the elements can come to over all of those is worked out run
         * by run ({@link #reachOf}), and they are moved from the last back to come to the number
         * owed, each to the value of its run nearest where it started that leaves the ones before
         * it a number they can come to, and what a rule ties to it moved with it.
         *
         * @param turns   where each place a total adds up turns over, with every number of the
         *                whole standing where it is fixed; null at a place where that could not be
         *                worked out, which leaves the elements where they were listed
         * @param parts   where inside an element the numbers the region is asked at stand
         * @param stand   which elements the container may hold beside which, which no element is
         *                moved to be against
         */
        List<ObservedValue> spread(Drawn drawn, Function<TermPath, List<ExactRatio>> turns,
                                   List<TermPath> parts, ElementsSideBySide stand,
                                   Set<CompositionBudget> refused,
                                   Set<CompositionRepertoire> unnamed) {
            Map<TermPath, Owed> owed = fixed.owedAtEachPlace(drawn.elements().size());
            if (owed == null || owed.keySet().stream().anyMatch(at -> fieldsInside(at) == null)) {
                return null;
            }
            List<Owed> places = owed.values().stream().sorted(Comparator.comparing(
                    each -> !drawn.holdsTheValueAt(each.place()))).toList();
            Spread spread = new Spread(drawn, turns, parts, stand, places,
                    new Tries(MOST_VALUES_MOVED_TO * (drawn.elements().size() + 1)
                            * places.size()),
                    EnumSet.noneOf(CompositionBudget.class),
                    EnumSet.noneOf(CompositionRepertoire.class));
            List<ObservedValue> out = movedFrom(spread, 0, drawn.elements());
            if (out == null) {
                refused.addAll(spread.refused());
                if (spread.tries().cutShort()) {
                    refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED);
                } else {
                    unnamed.addAll(spread.unnamed());
                }
            }
            return out;
        }

        /**
         * {@code elements}, moved at the places before the {@code place}-th, moved at it and every
         * one after it, or null where they cannot be.
         *
         * <p>Where the elements are moved to at every place is one choice: a rule may tie the
         * numbers of two, so what they come to at one place may leave them none at the next, and
         * then they are moved elsewhere at the one before.
         */
        private List<ObservedValue> movedFrom(Spread all, int place,
                                              List<ObservedValue> elements) {
            return place == all.owed().size() ? elements
                    : all.drawn().movedAsOneAt(all.owed().get(place).place()).stream()
                            .map(asOne -> new Move(all, place, asOne).of(elements))
                            .filter(Objects::nonNull).findFirst().orElse(null);
        }

        /** What every move of the elements of one container is made by: {@code owed}, the places in
         *  the order they are moved at, {@code tries}, how many more values an element is moved
         *  to, and what leaves it unsaid that no container is so moved where none was. */
        private record Spread(Drawn drawn, Function<TermPath, List<ExactRatio>> turns,
                              List<TermPath> parts, ElementsSideBySide stand, List<Owed> owed,
                              Tries tries, Set<CompositionBudget> refused,
                              Set<CompositionRepertoire> unnamed) {

            /** The places moved before the {@code place}-th. */
            List<TermPath> before(int place) {
                return owed.subList(0, place).stream().map(Owed::place).toList();
            }

            /** Whether the value of a group is read at no place moved after the {@code place}-th,
             *  so that what it is then is what it is. */
            boolean settlesTheValue(int place) {
                return owed.subList(place + 1, owed.size()).stream()
                        .noneMatch(each -> drawn.holdsTheValueAt(each.place()));
            }
        }

        /**
         * One place of the elements moved to come to the number owed there.
         *
         * <p>The places moved already stand where they were moved to, and so does every place the
         * value of a group is read at where its elements are moved each on its own.
         */
        private final class Move {

            private final Spread all;
            private final int place;
            private final boolean asOne;
            private final Owed one;
            private final List<String> fields;
            private final NumericTerm.ValueOf term;
            private final List<TermPath> standing;
            /** How many more containers coming to the number owed here are moved at the places
             *  after this. */
            private int further = MOST_MOVED_FURTHER;
            /** What the region leaves an element started from each. */
            private final Map<From, Around> arounds = new HashMap<>();
            /** The value of an element no two groups moved are to share, or null where they are
             *  told apart by what stands, by what is moved later, or by nothing. */
            private final Function<ObservedValue, Object> under;

            private Move(Spread all, int place, boolean asOne) {
                this.all = all;
                this.place = place;
                this.asOne = asOne;
                this.one = all.owed().get(place);
                this.fields = fieldsInside(one.place());
                this.term = new NumericTerm.ValueOf(one.place());
                this.standing = new ArrayList<>(all.before(place));
                if (!asOne) {
                    all.parts().stream().filter(all.drawn()::holdsTheValueAt).forEach(standing::add);
                }
                this.under = (asOne && all.settlesTheValue(place)) ? all.drawn().under() : null;
            }

            /** {@code elements} moved here to come to the number owed, and at every place after
             *  this, or null where they cannot be. */
            List<ObservedValue> of(List<ObservedValue> elements) {
                List<TermPath> moved = all.before(place);
                List<Moved> each = new ArrayList<>();
                int from = 0;
                for (Group group : all.drawn().movedTogether(asOne)) {
                    List<Option> options = new ArrayList<>();
                    Set<List<Set<From>>> met = new HashSet<>();
                    for (List<List<ObservedValue>> way : group.ways()) {
                        List<Map<From, ObservedValue>> starts = new ArrayList<>();
                        for (int at = 0; at < way.size(); at++) {
                            Map<From, ObservedValue> ofThis = new LinkedHashMap<>();
                            for (ObservedValue listed : way.get(at)) {
                                ObservedValue start =
                                        keeping(listed, elements.get(from + at), moved);
                                From where = start == null ? null : fromWhere(start);
                                if (where != null) {
                                    ofThis.putIfAbsent(where, start);
                                }
                            }
                            starts.add(ofThis);
                        }
                        if (met.add(starts.stream().map(Map::keySet).toList())) {
                            options.addAll(optionsOf(starts.stream().map(ofThis ->
                                    ofThis.entrySet().stream().flatMap(start ->
                                            startsFrom(start.getKey(), start.getValue()))
                                            .toList()).toList()));
                        }
                    }
                    if (options.isEmpty()) {
                        return null;
                    }
                    each.add(new Moved(options, group.holds()));
                    from += group.holds();
                }
                List<Reach> reach = reachOf(each);
                if (reach == null) {
                    all.refused().add(CompositionBudget.RUNS_A_COUNTS_ELEMENTS_CAN_COME_TO);
                    return null;
                }
                List<ObservedValue> out = !reach.getLast().holds(one.target()) ? null
                        : placing(one.target(), each, reach, new ArrayList<>());
                // What the runs say is not reached is not, where nothing but the runs held the
                // elements to them. What they say is reached only what they do not know of turned
                // away — a hole, a class, a number the region ties to one left none, an element
                // kept apart from another, a value another group holds — and so some of the ways
                // were walked.
                if (out == null && (reach.getLast().holds(one.target())
                        || (all.drawn().value() != null
                                && !all.drawn().holdsTheValueAt(one.place())))) {
                    all.unnamed().add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
                }
                return out;
            }

            /** {@code listed} holding at each place of {@code moved} what {@code holding} does, or
             *  null where one of them holds nothing there. */
            private ObservedValue keeping(ObservedValue listed, ObservedValue holding,
                                          List<TermPath> moved) {
                ObservedValue out = listed;
                for (TermPath before : moved) {
                    List<String> there = fieldsInside(before);
                    ObservedValue held = valueAt(holding, there);
                    out = (out == null || held == null) ? null : placedAt(out, there, held);
                }
                return out;
            }

            /**
             * What {@code start} is as far as where it may be moved from it goes, or null where it
             * holds no whole number at the place.
             *
             * <p>Every number of an element answers every statement alike inside the run between
             * the nearest numbers its place turns over at, so each of them may be moved inside its
             * own run and the element answers as it did ({@link ContainerAsAWhole#runsOf}). Two
             * elements holding numbers of one run at the place and the same beside it are one
             * start.
             */
            private From fromWhere(ObservedValue start) {
                BigInteger at = wholeAt(start, fields, one.carrier());
                Span alike = at == null ? null : runsOf(start, one.place(), all.turns());
                return at == null ? null
                        : new From(placedAt(start, fields, one.carrier().valueOf(Count.of(0))),
                                alike == null ? new Span(at, at) : alike);
            }

            /**
             * {@code start}, which is {@code from}, as an element moved at the place: the whole
             * number it holds there, a run it may be moved in, and the region it is moved in — one
             * for each run the region leaves the place, since a number between two of them is one
             * it refuses.
             *
             * <p>The region is asked of the element with each of its numbers held to its run and
             * the rest standing — what it holds elsewhere, and the places standing — and the run
             * of the place moved is what the region leaves it there, inside its own. A number a
             * rule ties to the one moved is moved with it ({@link #realized}). None where the
             * region leaves the place nothing so, which is no start.
             */
            private Stream<Start> startsFrom(From from, ObservedValue start) {
                BigInteger at = wholeAt(start, fields, one.carrier());
                Around around = arounds.computeIfAbsent(from, _ -> {
                    SearchRegion held = heldToItsRuns(start);
                    List<WholeNumbersLeft> left = held == null ? List.of()
                            : leftAt(held, one.place());
                    // An end no whole number is read at leaves the element where it is.
                    return new Around(held, left == null ? null : left.stream()
                            .map(each -> from.alike().meeting(new Span(each.least(), each.most())))
                            .filter(run -> !run.isEmpty()).distinct().toList());
                });
                return (around.runs() == null ? List.of(new Span(at, at)) : around.runs()).stream()
                        .map(run -> new Start(start, at, run, around.region()));
            }

            /** The region with {@code start} in it: each whole number of it but the one at the
             *  place held to the run it answers alike over, and every other number, and the places
             *  standing, standing — or null where the region leaves that nothing. */
            private SearchRegion heldToItsRuns(ObservedValue start) {
                Map<NumericTerm, Place> fixedAt = new LinkedHashMap<>();
                Map<NumericTerm.ValueOf, Span> runs = new LinkedHashMap<>();
                for (TermPath part : all.parts()) {
                    if (part.equals(one.place())) {
                        continue;
                    }
                    Span run = standing.contains(part) ? null
                            : runsOf(start, part, all.turns());
                    if (run == null) {
                        fixedAt.putAll(numbersOf(start, List.of(part)));
                    } else {
                        runs.put(new NumericTerm.ValueOf(part), run);
                    }
                }
                SearchRegion out = fixedAt.isEmpty() ? region : region.given(fixedAt);
                for (Map.Entry<NumericTerm.ValueOf, Span> each : runs.entrySet()) {
                    out = within(out, each.getKey(), each.getValue());
                }
                return out.emptiness().isPresent() ? null : out;
            }

            /** The runs a group may be moved in to one number, each of its elements starting from
             *  one of {@code starts} for it: what a run of every one of them leaves. */
            private static List<Option> optionsOf(List<List<Start>> starts) {
                List<Option> out = new ArrayList<>();
                for (Start first : starts.getFirst()) {
                    List<Span> runs = List.of(first.run());
                    for (List<Start> beside : starts.subList(1, starts.size())) {
                        runs = runs.stream().flatMap(run -> beside.stream()
                                        .map(each -> run.meeting(each.run())))
                                .filter(run -> !run.isEmpty()).distinct().toList();
                    }
                    List<List<Start>> from = new ArrayList<>(starts);
                    from.set(0, List.of(first));
                    runs.forEach(run -> out.add(new Option(from, first.at(), run)));
                }
                return out;
            }

            /**
             * The elements with the groups not {@code placed} yet, which are placed from the last
             * back, moved to come to {@code left} and at every place after this, or null where
             * they cannot be: the next group to
             * a value of its run that leaves the rest a number they can come to ({@code reach}),
             * with what a rule ties to that value moved with it ({@link #realized}) — the value
             * nearest where it started first, of the first start, and the next
             * one where what is still to be moved then cannot be.
             */
            private List<ObservedValue> placing(BigInteger left, List<Moved> groups,
                                                List<Reach> reach,
                                                List<List<ObservedValue>> placed) {
                int next = groups.size() - placed.size() - 1;
                if (next < 0) {
                    List<ObservedValue> out =
                            placed.reversed().stream().flatMap(List::stream).toList();
                    further--;
                    return movedFrom(all, place + 1, out);
                }
                Moved group = groups.get(next);
                for (Option option : group.options()) {
                    for (BigInteger at : candidates(option, reach.get(next), group.holds(),
                            left)) {
                        if (further == 0) {
                            all.tries().leftSomethingUndone();
                        }
                        if (further == 0 || !all.tries().spend()) {
                            return null;
                        }
                        List<ObservedValue> elements = realized(option, at, placed);
                        if (elements == null) {
                            continue;
                        }
                        placed.add(elements);
                        List<ObservedValue> out = placing(
                                left.subtract(at.multiply(BigInteger.valueOf(group.holds()))),
                                groups, reach, placed);
                        placed.removeLast();
                        if (out != null) {
                            return out;
                        }
                    }
                }
                return null;
            }

            /** The elements of {@code option} with the number at the place moved to {@code to}, each
             *  from the first of its starts that may stand beside the rest and those {@code placed},
             *  or null where one has none or the group is no group of its own there. */
            private List<ObservedValue> realized(Option option, BigInteger to,
                                                 List<List<ObservedValue>> placed) {
                List<ObservedValue> beside =
                        new ArrayList<>(placed.stream().flatMap(List::stream).toList());
                List<ObservedValue> out = new ArrayList<>();
                for (List<Start> starts : option.starts()) {
                    ObservedValue element = starts.stream()
                            .filter(start -> start.run().holds(to)
                                    && heldAt(start.around(), term, to))
                            .map(start -> realized(start, to))
                            .filter(each -> each != null
                                    && all.stand().standsBeside(each, beside))
                            .findFirst().orElse(null);
                    if (element == null) {
                        return null;
                    }
                    out.add(element);
                    beside.add(element);
                }
                if (under != null) {
                    Object value = under.apply(out.getFirst());
                    if (value == null
                            || !out.stream().allMatch(each -> value.equals(under.apply(each)))
                            || placed.stream().anyMatch(group ->
                                    value.equals(under.apply(group.getFirst())))) {
                        return null;
                    }
                }
                return Collections.unmodifiableList(out);
            }

            /**
             * {@code start} with the number at the place moved to {@code to}, and each other whole
             * number of it held to its run moved, where a rule ties it to that one, to the value
             * nearest where it was that the region leaves it with the ones before it standing — or
             * null where the region leaves one of them none, or the element may not be that.
             */
            private ObservedValue realized(Start start, BigInteger to) {
                ObservedValue out = withWhatIsTied(start, to);
                return (out != null && all.drawn().mayBe().test(start.element(), out)
                        && leaves(out, all.parts())) ? out : null;
            }

            /** {@link #realized}, whatever the element then answers. */
            private ObservedValue withWhatIsTied(Start start, BigInteger to) {
                Place there = Count.of(new BigDecimal(to));
                ObservedValue out = placedAt(start.element(), fields, one.carrier().valueOf(there));
                SearchRegion here = start.around().given(term, there);
                for (TermPath part : all.parts()) {
                    if (out == null) {
                        return null;
                    }
                    Span run = (part.equals(one.place()) || standing.contains(part)) ? null
                            : runsOf(out, part, all.turns());
                    if (run == null) {
                        continue;
                    }
                    NumericTerm.ValueOf beside = new NumericTerm.ValueOf(part);
                    Carrier carrier = wholeCarrierAt(part);
                    BigInteger was = wholeAt(out, fieldsInside(part), carrier);
                    List<WholeNumbersLeft> left = leftAt(here, part);
                    BigInteger at = null;
                    for (WholeNumbersLeft each : left == null ? List.<WholeNumbersLeft>of() : left) {
                        Span span = run.meeting(new Span(each.least(), each.most()));
                        SearchRegion around = here;
                        BigInteger near = span.isEmpty() ? null : heldNear(span, span.nearest(was),
                                held -> heldAt(around, beside, held), all.tries()).stream()
                                .findFirst().orElse(null);
                        if (near != null && (at == null || near.subtract(was).abs()
                                .compareTo(at.subtract(was).abs()) < 0)) {
                            at = near;
                        }
                    }
                    if (at == null) {
                        return null;
                    }
                    Place placed = Count.of(new BigDecimal(at));
                    out = placedAt(out, fieldsInside(part), carrier.valueOf(placed));
                    here = here.given(beside, placed);
                }
                return out;
            }

            /**
             * The whole numbers of {@code option}'s run that, added {@code holds} times, leave
             * {@code left} less them a number the groups before it can come to, and that the region
             * neither holds apart nor puts outside the class of the place for any of its elements:
             * nearest where it started first, and no more of them than the figure ({@link
             * CompositionBudget#VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED}), which {@code tries} is told
             * of where it leaves some out.
             */
            private List<BigInteger> candidates(Option option, Reach before, int holds,
                                                BigInteger left) {
                BigInteger times = BigInteger.valueOf(holds);
                Predicate<BigInteger> taken = at -> before.inSteps(left.subtract(at.multiply(times)))
                        && option.starts().stream().allMatch(starts -> starts.stream().anyMatch(
                                start -> start.run().holds(at) && heldAt(start.around(), term, at)));
                List<BigInteger> out = new ArrayList<>();
                for (Span reached : before.runs()) {
                    Span here = option.run().meeting(reached.subtractedFrom(left).over(times));
                    if (!here.isEmpty()) {
                        out.addAll(heldNear(here, here.nearest(option.at()), taken,
                                all.tries()).stream()
                                .filter(at -> !out.contains(at)).toList());
                    }
                }
                out.sort(Comparator.comparing(at -> at.subtract(option.at()).abs()));
                if (out.size() > MOST_VALUES_MOVED_TO) {
                    all.tries().leftSomethingUndone();
                }
                return out.subList(0, Math.min(out.size(), MOST_VALUES_MOVED_TO));
            }
        }

        /** The whole numbers of {@code span} no further from {@code nearest} than the figure that
         *  {@code taken} takes, nearest first; {@code tries} is told where the span holds more past
         *  them. */
        private static List<BigInteger> heldNear(Span span, BigInteger nearest,
                                                 Predicate<BigInteger> taken, Tries tries) {
            List<BigInteger> out = new ArrayList<>();
            for (int step = 0; step <= MOST_VALUES_MOVED_TO; step++) {
                for (BigInteger at : step == 0 ? List.of(nearest) : List.of(
                        nearest.subtract(BigInteger.valueOf(step)),
                        nearest.add(BigInteger.valueOf(step)))) {
                    if (span.holds(at) && taken.test(at)) {
                        out.add(at);
                    }
                }
            }
            BigInteger past = BigInteger.valueOf(MOST_VALUES_MOVED_TO + 1L);
            if (span.holds(nearest.subtract(past)) || span.holds(nearest.add(past))) {
                tries.leftSomethingUndone();
            }
            return out;
        }

        /** Whether {@code around} neither holds {@code term} apart from {@code at} nor puts
         *  {@code at} outside its class. */
        private static boolean heldAt(SearchRegion around, NumericTerm.ValueOf term,
                                      BigInteger at) {
            return !around.apartAt(term).has(Count.of(new BigDecimal(at)))
                    && around.classAt(term).holds(at);
        }

        /** What the first so many of {@code groups} can come to, for each count of them from none
         *  on — or null where the runs kept would be more than the figure. */
        private static List<Reach> reachOf(List<Moved> groups) {
            List<Reach> out = new ArrayList<>();
            out.add(new Reach(List.of(new Span(BigInteger.ZERO, BigInteger.ZERO)),
                    BigInteger.ZERO));
            for (Moved each : groups) {
                BigInteger times = BigInteger.valueOf(each.holds());
                List<Span> next = new ArrayList<>();
                for (Span had : out.getLast().runs()) {
                    for (Option option : each.options()) {
                        next.add(had.plus(option.run().times(times)));
                    }
                }
                List<Span> joined = Span.joined(next);
                if (joined.size() > MOST_RUNS) {
                    return null;
                }
                out.add(new Reach(joined, out.getLast().step().gcd(times)));
            }
            return out;
        }
    }

    /**
     * The elements drawn for a container, in the groups they were drawn in.
     *
     * @param groups the groups, in the order their elements stand
     * @param value  the value the elements of a group hold one of, or null where the elements are
     *               in no groups told apart by one
     * @param under  which value an element holds there, null where that is not told
     * @param mayBe  whether an element may be moved from being the one to being the other: its rules
     *               take it, and it answers what is asked of it as it did
     */
    record Drawn(List<Group> groups, Quantity.TheValue value,
                 Function<ObservedValue, Object> under,
                 BiPredicate<ObservedValue, ObservedValue> mayBe) {

        /** What {@code placed} drew, each element starting from where it was drawn. */
        static Drawn of(ElementsSideBySide.Placed placed, List<ElementsSideBySide.InOneOf> among,
                        Quantity.TheValue value, Function<ObservedValue, Object> under,
                        BiPredicate<ObservedValue, ObservedValue> mayBe) {
            List<Group> groups = new ArrayList<>();
            int from = 0;
            for (int at = 0; at < among.size(); at++) {
                ElementsSideBySide.Way taken = placed.ways().get(at);
                List<List<ObservedValue>> first = new ArrayList<>();
                for (List<ObservedValue> each : taken.among()) {
                    SequencedSet<ObservedValue> starts = new LinkedHashSet<>();
                    starts.add(placed.elements().get(from++));
                    starts.addAll(each);
                    first.add(List.copyOf(starts));
                }
                Map<Object, List<List<ObservedValue>>> ways = new LinkedHashMap<>();
                ways.put(taken.under() == null ? taken : taken.under(), first);
                if (taken.under() != null) {
                    among.get(at).ways().forEach(way ->
                            ways.putIfAbsent(way.under(), way.among()));
                }
                groups.add(new Group(List.copyOf(ways.values())));
            }
            return new Drawn(Collections.unmodifiableList(groups), value, under, mayBe);
        }

        /** The elements where they were drawn. */
        List<ObservedValue> elements() {
            return groups.stream().flatMap(group -> group.ways().getFirst().stream())
                    .map(List::getFirst).toList();
        }

        /** Whether the value the elements of a group hold one of is read at {@code place}. */
        boolean holdsTheValueAt(TermPath place) {
            return value != null && value.isReadAlong(place);
        }

        /** How the elements are moved at {@code place}, the way to take first in front: a group
         *  as one or each element on its own. */
        List<Boolean> movedAsOneAt(TermPath place) {
            return value == null ? List.of(false)
                    : holdsTheValueAt(place) ? List.of(true) : List.of(false, true);
        }

        /** The groups where each is moved {@code asOne}, and each element as drawn a group of its
         *  own otherwise. */
        List<Group> movedTogether(boolean asOne) {
            return asOne ? groups : groups.stream()
                    .flatMap(group -> group.ways().getFirst().stream())
                    .map(each -> new Group(List.of(List.of(each)))).toList();
        }
    }

    /**
     * Elements moved together.
     *
     * @param ways the ways they were drawn in, the one they stand in first: for each element what
     *             it may start from, where it stands first
     */
    record Group(List<List<List<ObservedValue>>> ways) {

        int holds() {
            return ways.getFirst().size();
        }
    }

    /** What the numbers at {@code place}, written on {@code carrier}, are to come to across the
     *  elements. */
    private record Owed(TermPath place, Carrier carrier, BigInteger target) {}

    /** An element with the place it is moved at left out of it, and the run its number there answers
     *  every statement alike over. */
    private record From(ObservedValue beside, Span alike) {}

    /** The region with an element started from one place in it, and the runs it leaves the place
     *  the element is moved at, null where an end of them is no number. */
    private record Around(SearchRegion region, List<Span> runs) {}

    /**
     * A value an element may start from, the whole number it holds where it is moved, the run it
     * may be moved in, and the region with its other numbers standing, which says where inside
     * the run it is held apart or of another class.
     */
    private record Start(ObservedValue element, BigInteger at, Span run, SearchRegion around) {}

    /** What each element of a group may start from, the whole number the first does, and a run
     *  they may all be moved in to one number. */
    private record Option(List<List<Start>> starts, BigInteger at, Span run) {}

    /** A group of so many elements, and the ways it may be moved. */
    private record Moved(List<Option> options, int holds) {}

    /**
     * What some groups can come to: numbers of {@code runs}, runs of whole numbers apart from one
     * another, and only whole steps of {@code step} — what every one of them holds a multiple of,
     * since a group adds its number once for each element it holds; nought where there is none.
     * Not every one of those is come to, so a number outside is ruled out and one inside is not
     * shown.
     */
    private record Reach(List<Span> runs, BigInteger step) {

        boolean inSteps(BigInteger at) {
            return step.signum() == 0 ? at.signum() == 0 : at.mod(step).signum() == 0;
        }

        boolean holds(BigInteger at) {
            return inSteps(at) && runs.stream().anyMatch(each -> each.holds(at));
        }
    }

    /**
     * The whole numbers from {@code low} to {@code high}, either end open where it is null: empty
     * where both are numbers and the first is past the second.
     */
    private record Span(BigInteger low, BigInteger high) {

        /** Lowest first, an open low end before every other. */
        private static final Comparator<Span> BY_LOW = (one, other) -> one.low == null
                ? (other.low == null ? 0 : -1)
                : other.low == null ? 1 : one.low.compareTo(other.low);

        boolean isEmpty() {
            return low != null && high != null && low.compareTo(high) > 0;
        }

        boolean holds(BigInteger at) {
            return (low == null || low.compareTo(at) <= 0) && (high == null || high.compareTo(at) >= 0);
        }

        /** Every sum of a number of this and a number of {@code other}. */
        Span plus(Span other) {
            return new Span(low == null || other.low == null ? null : low.add(other.low),
                    high == null || other.high == null ? null : high.add(other.high));
        }

        /** The numbers {@code from} less a number of this comes to. */
        Span subtractedFrom(BigInteger from) {
            return new Span(high == null ? null : from.subtract(high),
                    low == null ? null : from.subtract(low));
        }

        /** What a number of this, added {@code often} times, comes to. */
        Span times(BigInteger often) {
            return new Span(low == null ? null : low.multiply(often),
                    high == null ? null : high.multiply(often));
        }

        /** The numbers that added {@code often} times come to one of this. */
        Span over(BigInteger often) {
            return new Span(low == null ? null
                            : low.add(low.negate().mod(often)).divide(often),
                    high == null ? null : high.subtract(high.mod(often)).divide(often));
        }

        /** The numbers of both. */
        Span meeting(Span other) {
            BigInteger least = low == null ? other.low
                    : other.low == null ? low : low.max(other.low);
            BigInteger most = high == null ? other.high
                    : other.high == null ? high : high.min(other.high);
            return new Span(least, most);
        }

        /** The number of this nearest {@code at}; not asked of an empty one. */
        BigInteger nearest(BigInteger at) {
            if (low != null && at.compareTo(low) < 0) {
                return low;
            }
            return high != null && at.compareTo(high) > 0 ? high : at;
        }

        /** {@code spans} less the empty ones, those that meet or touch put together, lowest
         *  first. */
        static List<Span> joined(List<Span> spans) {
            List<Span> sorted = new ArrayList<>(spans.stream().filter(each -> !each.isEmpty())
                    .toList());
            sorted.sort(BY_LOW);
            List<Span> out = new ArrayList<>();
            for (Span each : sorted) {
                Span last = out.isEmpty() ? null : out.getLast();
                if (last != null && (last.high == null || each.low == null
                        || each.low.compareTo(last.high.add(BigInteger.ONE)) <= 0)) {
                    out.set(out.size() - 1, new Span(last.low, last.high == null
                            || each.high == null ? null : last.high.max(each.high)));
                } else {
                    out.add(each);
                }
            }
            return out;
        }
    }

    /**
     * The numbers {@code element} holds at {@code parts}, each as the place the region names it
     * at. A part the element holds nothing at, or holds no place of its order at, is left
     * unsaid.
     */
    private Map<NumericTerm, Place> numbersOf(ObservedValue element, List<TermPath> parts) {
        Map<NumericTerm, Place> out = new LinkedHashMap<>();
        for (TermPath part : parts) {
            List<String> fields = fieldsInside(part);
            ObservedValue value = fields == null ? null : valueAt(element, fields);
            NumericTerm.ValueOf term = new NumericTerm.ValueOf(part);
            TermOrders orders = value == null ? null : measuring.ordersOf(term);
            Carrier carrier = orders == null ? null : orders.observed();
            Place place = carrier == null ? null : carrier.placeOf(value);
            if (place != null) {
                out.put(term, place);
            }
        }
        return out;
    }

    /**
     * The whole numbers the number {@code element} holds at {@code part} answers every statement
     * alike over — between the nearest numbers {@code turns} says the place turns over at — or
     * null where it is no whole number, or where it turns could not be worked out, which leaves it
     * where it stands. One standing at such a number answers so there and nowhere beside it.
     */
    private Span runsOf(ObservedValue element, TermPath part,
                        Function<TermPath, List<ExactRatio>> turns) {
        Carrier carrier = wholeCarrierAt(part);
        List<String> fields = carrier == null ? null : fieldsInside(part);
        BigInteger at = fields == null ? null : wholeAt(element, fields, carrier);
        List<ExactRatio> where = at == null ? null : turns.apply(part);
        if (where == null) {
            return null;
        }
        ExactRatio here = ExactRatio.of(new BigDecimal(at));
        WholeNumbersLeft written = WholeNumbersLeft.of(carrier.whereItStops());
        BigInteger low = written.least();
        BigInteger high = written.most();
        for (ExactRatio turn : where) {
            int side = turn.compareTo(here);
            if (side == 0) {
                return new Span(at, at);
            }
            if (side < 0 && turn.floor() instanceof ExactAnswer.Held<BigInteger>(BigInteger down)) {
                BigInteger above = down.add(BigInteger.ONE);
                low = (low == null || above.compareTo(low) > 0) ? above : low;
            }
            if (side > 0 && turn.ceiling() instanceof ExactAnswer.Held<BigInteger>(BigInteger up)) {
                BigInteger below = up.subtract(BigInteger.ONE);
                high = (high == null || below.compareTo(high) < 0) ? below : high;
            }
        }
        return new Span(low, high);
    }

    /** The order the numbers at {@code part} are written on, where it counts in whole numbers. */
    private Carrier wholeCarrierAt(TermPath part) {
        TermOrders orders = measuring.ordersOf(new NumericTerm.ValueOf(part));
        Carrier carrier = orders == null ? null : orders.observed();
        return carrier != null && carrier.countsInWholeNumbers() ? carrier : null;
    }

    /** {@code region} with {@code term} held inside {@code run}; an end the region cannot carry is
     *  left open, which leaves it wider and never narrower than what holds. */
    private static SearchRegion within(SearchRegion region, NumericTerm.ValueOf term, Span run) {
        if (run.low() != null && run.low().equals(run.high())) {
            return region.given(term, Count.of(new BigDecimal(run.low())));
        }
        SearchRegion out = region;
        if (run.low() != null && out.assuming(new LinearForm<>(ExactRatio.of(
                        run.low().negate()), Map.of(term, ExactRatio.ONE)), Rel.GE)
                instanceof SearchRegion.Assumption.Taken(SearchRegion taken)) {
            out = taken;
        }
        if (run.high() != null && out.assuming(new LinearForm<>(ExactRatio.of(
                        run.high().negate()), Map.of(term, ExactRatio.ONE)), Rel.LE)
                instanceof SearchRegion.Assumption.Taken(SearchRegion taken)) {
            out = taken;
        }
        return out;
    }

    /** The whole numbers {@code region} leaves the number at {@code place}, in each run it leaves
     *  it, lowest first: every one where it says nothing, none where it leaves nothing, and null
     *  where an end of what it leaves is no number. */
    private static List<WholeNumbersLeft> leftAt(SearchRegion region, TermPath place) {
        NumericTerm.ValueOf term = new NumericTerm.ValueOf(place);
        NumericDomain.Bounds around =
                NumericDomain.FormProjection.runLeftBy(region.projectionOf(term));
        if (around == null) {
            return List.of();
        }
        List<WholeNumbersLeft> out = new ArrayList<>();
        for (NumericDomain.Bounds run : LevelRealizer.runsOf(around, term, region)) {
            WholeNumbersLeft left = WholeNumbersLeft.of(run);
            if (left == null) {
                return null;
            }
            out.add(left);
        }
        return Collections.unmodifiableList(out);
    }

    /** What {@code held}, an element, holds at {@code fields}, the names it wears there taken
     *  off, or null where it holds nothing there. */
    private ObservedValue valueAt(ObservedValue held, List<String> fields) {
        return walks.readingAt(held, declared, fields);
    }

    /** The fields from an element of the container down to {@code place}, or null where fields alone
     *  do not lead there. */
    private List<String> fieldsInside(TermPath place) {
        return place.fieldsUnder(container.element());
    }

    /** The whole number {@code element} holds at {@code fields}, or null where it holds none
     *  there. */
    private BigInteger wholeAt(ObservedValue element, List<String> fields,
                               Carrier carrier) {
        ObservedValue at = valueAt(element, fields);
        Place place = at == null ? null : carrier.placeOf(at);
        if (!(place instanceof Count count)) {
            return null;
        }
        return count.exactly().wholeOrNull();
    }

    /** {@code held}, an element, holding {@code value} at {@code fields}, under the names the
     *  place wears and with the rest of it as it was, or null where it has no such place. */
    private ObservedValue placedAt(ObservedValue held, List<String> fields, ObservedValue value) {
        return walks.replacingAt(held, declared, fields, value);
    }
}
