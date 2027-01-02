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
import souther.compiler.numeric.LaterNumbersEliminated;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.UnheldNumber;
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
import java.util.NavigableMap;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.SequencedSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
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
 * they were listed at, and a total of them is whatever those come to. So their numbers are chosen
 * again, each inside a run it answers alike over and the region leaves it: one number for every
 * element that shares it, and one of its own for each that does not ({@link Sized#spread}). Which
 * values reach the number a total asks is worked out exactly over those, so a total the elements
 * can come to is one they are moved to.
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

    private static final long MOST_PAIRS =
            CompositionBudget.PAIRS_OF_BOUNDS_ON_A_COUNTS_ELEMENTS.maximum();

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
     * Whether a container of more elements than one is composed with is one of those looked for:
     * one of no more than {@code most}, and of a size the row asks for where it asks
     * ({@code size}). Where none is, a walk up to the figure is a walk of every size there is, and
     * the figure stopped nothing.
     */
    static boolean someAreLarger(long most, NumericSet size) {
        return most > MOST_ELEMENTS && (size == null
                || size.someStands(Rel.GT, Count.of(MOST_ELEMENTS), Carrier.WHOLE));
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
        return new TermRealizations.Tried(out, someAreLarger(left.most(), size)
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
        private Map<TermPath, BigInteger> owedAtEachPlace(int held) {
            Map<TermPath, BigInteger> out = new LinkedHashMap<>();
            for (OneNumber one : numbers) {
                if (one.added() == null) {
                    continue;
                }
                BigInteger target = owed(one, Count.number(fixed.get(one.term())), held);
                if (target == null) {
                    return null;
                }
                BigInteger had = out.putIfAbsent(one.added().place(), target);
                if (had != null && !had.equals(target)) {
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
         * {@code drawn} with the numbers of its elements moved so that they come to every total
         * fixed — or null where none of those looked at do.
         *
         * @param turns where each place a number of an element stands at turns over, with every
         *              number of the whole standing where it is fixed; null at a place where that
         *              could not be worked out, which leaves the numbers there where they were
         *              listed
         * @param parts where inside an element the numbers the region is asked at stand
         * @param stand which elements the container may hold beside which, which no element is
         *              moved to be against
         * @param met   told what kept this from looking at every choice, where it found none
         */
        List<ObservedValue> spread(Drawn drawn, Function<TermPath, List<ExactRatio>> turns,
                                   List<TermPath> parts, ElementsSideBySide stand,
                                   Consumer<CompositionShortfall> met) {
            Map<TermPath, BigInteger> owed = fixed.owedAtEachPlace(drawn.holds());
            if (owed == null || owed.keySet().stream().anyMatch(at -> fieldsInside(at) == null)) {
                return null;
            }
            Moving moving = new Moving(drawn, owed, turns, parts, stand);
            List<ObservedValue> out = moving.found();
            if (out == null) {
                met.accept(moving.met());
            }
            return out;
        }

        /**
         * The numbers of the elements drawn, as the numbers to be chosen that they are.
         *
         * <p><b>Which numbers are one is what the elements share, and nothing else.</b> The
         * elements of a group hold one value, so a number that value is read at is one number for
         * all of them; every other number is each element's own, whatever group it is in
         * ({@link Unknown}). A total is then a sum of these, one that several elements share
         * weighing as often as it stands in, and what the region holds the numbers of an element
         * to is said of the ones that element has. All of it is one system of bounds, and a
         * number tied to another by a rule is chosen with it whether or not a total adds it up.
         *
         * <p>An element answers every statement alike inside the run its number stands in between
         * the turns, and may start from any value listed as answering as it does, so it is moved
         * inside the runs of one of them ({@link Start}). With one start taken for each, the
         * numbers are chosen one at a time, each where the bounds leave it with those after it
         * eliminated ({@link LaterNumbersEliminated}): nearest where it started first.
         */
        private final class Moving {

            private final Drawn drawn;
            private final Map<TermPath, BigInteger> owed;
            private final Function<TermPath, List<ExactRatio>> turns;
            private final List<TermPath> parts;
            private final ElementsSideBySide stand;
            private final Tries tries;
            /** What the region holds the numbers of one element to together. */
            private final List<LaterNumbersEliminated.Bound<NumericTerm>> rules;
            /** Where the numbers that are moved stand, those a group shares first. */
            private final List<TermPath> places;
            /** Where the numbers that stand and that the rules read beside those moved are. */
            private final List<TermPath> ruled;
            /** For each group, for each way it is drawn, what each of its elements may start
             *  from. */
            private final List<List<List<List<Start>>>> starts;
            /** What all of each group's numbers at each place a total adds up may come to. */
            private final List<Map<TermPath, Span>> reach;
            /** Whether some numbers met every bound, so that what turned the elements away is
             *  something the bounds do not say. */
            private boolean someWereLeft;
            /** What stopped a part of the choosing short, but for the values tried running out. */
            private CompositionShortfall eliminating = CompositionShortfall.NONE;

            Moving(Drawn drawn, Map<TermPath, BigInteger> owed,
                   Function<TermPath, List<ExactRatio>> turns, List<TermPath> parts,
                   ElementsSideBySide stand) {
                this.drawn = drawn;
                this.owed = owed;
                this.turns = turns;
                this.parts = parts;
                this.stand = stand;
                this.rules = region.boundsOver(parts.stream()
                        .<NumericTerm>map(NumericTerm.ValueOf::new).toList());
                this.places = tiedTo(owed.keySet());
                this.ruled = parts.stream().filter(part -> !places.contains(part)
                        && rules.stream().anyMatch(rule -> rule.form().coefs()
                                .containsKey(new NumericTerm.ValueOf(part)))).toList();
                this.tries = new Tries(MOST_VALUES_MOVED_TO * (drawn.holds() + 1) * places.size());
                // What an element may start from is told by what it is listed as, whichever group
                // and whichever way of drawing that lists it.
                Map<List<ObservedValue>, List<Start>> each = new HashMap<>();
                this.starts = drawn.groups().stream().map(group -> oneOfEachAlike(
                        group.ways().stream().map(way -> way.stream().map(listed ->
                                each.computeIfAbsent(listed, this::startsOf)).toList())
                                .toList())).toList();
                this.reach = starts.stream().map(ways -> reachOf(ways.stream()
                        .map(this::reachOfEach).toList())).toList();
            }

            /** What kept this from looking at every choice: what stopped it, or, where nothing
             *  did and some numbers met every bound, that it looks at some of the elements there
             *  are. */
            private CompositionShortfall met() {
                CompositionShortfall out = !tries.cutShort() ? eliminating
                        : eliminating.and(CompositionShortfall.of(Set.of(
                                CompositionBudget.VALUES_AN_ELEMENT_IS_MOVED_TO_TRIED)));
                return (!out.nothing() || !someWereLeft) ? out : CompositionShortfall.writing(
                        Set.of(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT));
            }

            /** {@code these}, every place a chain of the rules ties to one of them, and every one
             *  a group shares. */
            private List<TermPath> tiedTo(Set<TermPath> these) {
                Set<NumericTerm> tied = new LinkedHashSet<>();
                these.forEach(each -> tied.add(new NumericTerm.ValueOf(each)));
                for (int had = 0; had != tied.size();) {
                    had = tied.size();
                    rules.stream().map(rule -> rule.form().coefs().keySet())
                            .filter(weighed -> !Collections.disjoint(weighed, tied))
                            .forEach(tied::addAll);
                }
                return Stream.concat(these.stream(), parts.stream()
                                .filter(part -> !these.contains(part)
                                        && wholeCarrierAt(part) != null
                                        && (drawn.holdsTheValueAt(part)
                                        || tied.contains(new NumericTerm.ValueOf(part)))))
                        .toList();
            }

            /** The first of every {@code ways} from which the same is made: one value and another
             *  the elements may be moved between are one way. */
            private static List<List<List<Start>>> oneOfEachAlike(List<List<List<Start>>> ways) {
                Set<Object> met = new HashSet<>();
                return ways.stream().filter(way -> met.add(way.stream().map(each ->
                        each.stream().map(Start::made).toList()).toList())).toList();
            }

            /** What an element listed as {@code listed} may start from: the runs the numbers of
             *  one of them may be moved in, with every one that may be moved in those. */
            private List<Start> startsOf(List<ObservedValue> listed) {
                Map<Object, Start> out = new LinkedHashMap<>();
                for (ObservedValue each : listed) {
                    List<Map<TermPath, Span>> runs = List.of(Map.of());
                    for (TermPath place : places) {
                        List<Span> here = spansOf(each, place);
                        // A place no total adds up need hold no number in every element.
                        if (here != null || owed.containsKey(place)) {
                            runs = runs.stream().flatMap(had -> here == null ? Stream.empty()
                                    : here.stream().map(run -> and(had, place, run))).toList();
                        }
                    }
                    Map<NumericTerm, Place> stands = numbersOf(each, ruled);
                    runs.forEach(moved -> {
                        Start start = out.computeIfAbsent(List.of(moved, stands), _ ->
                                new Start(new ArrayList<>(), moved, stands, new HashSet<>()));
                        start.elements().add(each);
                        ObservedValue beside = each;
                        for (TermPath place : moved.keySet()) {
                            beside = placedAt(beside, fieldsInside(place),
                                    wholeCarrierAt(place).valueOf(Count.of(0)));
                        }
                        start.besideThem().add(List.of(beside, drawn.answers().apply(each)));
                    });
                }
                return List.copyOf(out.values());
            }

            private static Map<TermPath, Span> and(Map<TermPath, Span> had, TermPath place,
                                                   Span run) {
                Map<TermPath, Span> out = new HashMap<>(had);
                out.put(place, run);
                return Collections.unmodifiableMap(out);
            }

            /** The runs {@code element} may be moved in at {@code place}: those the region leaves
             *  the place, inside the one it answers alike over, the nearest where it stands
             *  first — or null where it holds no whole number there. */
            private List<Span> spansOf(ObservedValue element, TermPath place) {
                BigInteger at = wholeAt(element, fieldsInside(place), wholeCarrierAt(place));
                Span alike = at == null ? null : runsOf(element, place, turns);
                List<WholeNumbersLeft> left = alike == null ? null : leftAt(region, place);
                if (left == null) {
                    return at == null ? null : List.of(new Span(at, at));
                }
                return left.stream().map(each -> alike.meeting(new Span(each.least(), each.most())))
                        .filter(run -> !run.isEmpty() && mayHoldOne(run, run.nearest(at), place))
                        .distinct()
                        .sorted(Comparator.comparing(run -> run.nearest(at).subtract(at).abs()))
                        .toList();
            }

            /** Whether the region may hold the number at {@code place} at one of {@code run}: one
             *  near {@code nearest} is, or there are more past those looked at. */
            private boolean mayHoldOne(Span run, BigInteger nearest, TermPath place) {
                return holdsPast(run, nearest) || near(run, nearest).anyMatch(at ->
                        heldAt(region, new NumericTerm.ValueOf(place), at));
            }

            /** What one of each of {@code open} comes to at each place a total adds up. */
            private Map<TermPath, Span> reachOfEach(List<List<Start>> open) {
                Map<TermPath, Span> out = new HashMap<>();
                open.forEach(each -> reachOf(each.stream().map(Start::runs).toList())
                        .forEach((place, run) -> out.merge(place, run, Span::plus)));
                return out;
            }

            /** The least run around what each of {@code several} comes to at each place a total
             *  adds up. */
            private Map<TermPath, Span> reachOf(List<Map<TermPath, Span>> several) {
                Map<TermPath, Span> out = new HashMap<>();
                several.forEach(each -> each.forEach((place, run) -> {
                    if (owed.containsKey(place)) {
                        out.merge(place, run, Span::around);
                    }
                }));
                return out;
            }

            /** The elements moved, from the first starts they can be. */
            List<ObservedValue> found() {
                List<List<ObservedValue>> out = new ArrayList<>();
                DepthFirst.walk(new Starting(0, List.of(), List.of()), tries, this::past, all -> {
                    List<ObservedValue> moved = new Numbers(all.taken()).chosen();
                    if (moved != null) {
                        out.add(moved);
                    }
                    return out.isEmpty();
                });
                return out.isEmpty() ? null : out.getFirst();
            }

            /** The ways to go on from {@code at} that leave every total one the elements can come
             *  to, or null where each element has its start. */
            private Iterable<Starting> past(Starting at) {
                if (at.open().isEmpty() && at.groups() == starts.size()) {
                    return null;
                }
                Stream<Starting> next = at.open().isEmpty()
                        ? starts.get(at.groups()).stream()
                                .map(way -> new Starting(at.groups() + 1, way, at.taken()))
                        : at.open().getFirst().stream().map(start -> new Starting(at.groups(),
                                at.open().subList(1, at.open().size()),
                                Stream.concat(at.taken().stream(), Stream.of(start)).toList()));
                return () -> next.filter(this::mayComeToEvery).iterator();
            }

            private boolean mayComeToEvery(Starting at) {
                Map<TermPath, Span> comes = reachOfEach(Stream.concat(
                        at.taken().stream().map(List::of), at.open().stream()).toList());
                reach.subList(at.groups(), reach.size()).forEach(each -> each.forEach(
                        (place, run) -> comes.merge(place, run, Span::plus)));
                return owed.entrySet().stream().allMatch(each ->
                        comes.containsKey(each.getKey())
                                && comes.get(each.getKey()).holds(each.getValue()));
            }

            /**
             * The numbers to be chosen with one start taken for each element, and the elements
             * they make.
             */
            private final class Numbers {

                private final List<Start> taken;
                /** Which element the group of each starts at. */
                private final int[] group;
                /** What may be made for the group starting at each of those. */
                private final Map<Integer, List<Object>> madeFor = new HashMap<>();
                /** The value each of those holds, where the numbers it is read at are chosen. */
                private final Map<Integer, Object> holds = new HashMap<>();
                /** The values each of those has been looked at with beside what the ones before it
                 *  hold now. */
                private final NavigableMap<Integer, Set<Object>> lookedAt = new TreeMap<>();
                /** The run each number is chosen in, those of one element beside each other. */
                private final SequencedMap<Unknown, Span> runs = new LinkedHashMap<>();
                /** The order they are chosen in. Two groups holding one value is the one thing
                 *  the bounds do not say, so the numbers a value is read at come first: with
                 *  those held apart, what is left is bounds alone. */
                private final List<Unknown> order;
                private final Map<Unknown, BigInteger> chosen = new HashMap<>();
                private final List<ObservedValue> made = new ArrayList<>();
                /** How many more pairs of bounds may be put together for these starts. */
                private long pairs = MOST_PAIRS;

                Numbers(List<Start> taken) {
                    this.taken = taken;
                    this.group = drawn.groupOfEach();
                    for (int each = 0; each < taken.size(); each++) {
                        madeFor.computeIfAbsent(group[each], _ -> new ArrayList<>())
                                .add(taken.get(each).made());
                        for (TermPath place : places) {
                            runAt(each, place);
                        }
                    }
                    this.order = runs.keySet().stream().sorted(Comparator.comparing(
                            each -> !drawn.holdsTheValueAt(each.place()))).toList();
                }

                private void runAt(int element, TermPath place) {
                    Span run = taken.get(element).runs().get(place);
                    if (run != null) {
                        runs.merge(numberAt(element, place), run, Span::meeting);
                    }
                }

                /** Which number the {@code element}-th holds at {@code place}. */
                private Unknown numberAt(int element, TermPath place) {
                    return new Unknown(place,
                            drawn.holdsTheValueAt(place) ? group[element] : element);
                }

                /** The elements these numbers are chosen for, or null where none of those looked
                 *  at are. */
                List<ObservedValue> chosen() {
                    List<Integer> moved = order.stream()
                            .filter(each -> drawn.holdsTheValueAt(each.place()))
                            .map(Unknown::of).toList();
                    // Beside one whose value is moved, the others hold theirs from the start.
                    if (!moved.isEmpty() && !madeFor.keySet().stream()
                            .filter(each -> !moved.contains(each)).allMatch(this::heldApart)) {
                        return null;
                    }
                    List<LaterNumbersEliminated.Bound<Unknown>> bounds = bounds();
                    return (bounds != null && from(0, List.of(bounds))) ? List.copyOf(made) : null;
                }

                /** What the numbers are held to: each to its run, those of an element to what the
                 *  region holds an element to, and all of a place to what they are to come to —
                 *  or null where no whole numbers do. */
                private List<LaterNumbersEliminated.Bound<Unknown>> bounds() {
                    Set<LaterNumbersEliminated.Bound<Unknown>> out = new LinkedHashSet<>();
                    for (Map.Entry<Unknown, Span> each : runs.entrySet()) {
                        if (each.getValue().isEmpty()) {
                            return null;
                        }
                        LinearForm<Unknown> number = LinearForm.atom(each.getKey());
                        end(number, each.getValue().low(), Rel.GE, out);
                        end(number, each.getValue().high(), Rel.LE, out);
                    }
                    for (int element = 0; element < taken.size(); element++) {
                        for (LaterNumbersEliminated.Bound<NumericTerm> rule : rules) {
                            LinearForm<Unknown> said = saidOf(element, rule.form());
                            if (said != null) {
                                out.add(new LaterNumbersEliminated.Bound<>(said, rule.strict()));
                            }
                        }
                    }
                    for (Map.Entry<TermPath, BigInteger> each : owed.entrySet()) {
                        Map<Unknown, Integer> often = new LinkedHashMap<>();
                        for (int element = 0; element < taken.size(); element++) {
                            often.merge(numberAt(element, each.getKey()), 1, Integer::sum);
                        }
                        BigInteger step = BigInteger.ZERO;
                        Map<Unknown, ExactRatio> weights = new LinkedHashMap<>();
                        for (Map.Entry<Unknown, Integer> one : often.entrySet()) {
                            step = step.gcd(BigInteger.valueOf(one.getValue()));
                            weights.put(one.getKey(), ExactRatio.of(one.getValue()));
                        }
                        if (each.getValue().mod(step).signum() != 0) {
                            return null;
                        }
                        end(new LinearForm<>(ExactRatio.ZERO, weights), each.getValue(), Rel.EQ,
                                out);
                    }
                    return List.copyOf(out);
                }

                private static void end(LinearForm<Unknown> form, BigInteger at, Rel rel,
                                        Set<LaterNumbersEliminated.Bound<Unknown>> into) {
                    if (at != null) {
                        into.addAll(LaterNumbersEliminated.Bound.stated(new LinearForm<>(
                                ExactRatio.of(at.negate()), form.coefs()), rel));
                    }
                }

                /** {@code form}, which is of the numbers of an element, as one of those the
                 *  {@code element}-th has — or null where it has no number at a place of it. */
                private LinearForm<Unknown> saidOf(int element, LinearForm<NumericTerm> form) {
                    Start start = taken.get(element);
                    Map<NumericTerm, LinearForm<Unknown>> numbers = new HashMap<>();
                    for (NumericTerm term : form.coefs().keySet()) {
                        TermPath place = term.subjectPath();
                        Place stands = start.stands().get(term);
                        if (start.runs().containsKey(place)) {
                            numbers.put(term, LinearForm.atom(numberAt(element, place)));
                        } else if (stands instanceof Count count) {
                            numbers.put(term, LinearForm.constant(count.exactly()));
                        } else {
                            return null;
                        }
                    }
                    return form.over(numbers::get);
                }

                /**
                 * Whether the numbers from the {@code next}-th on are chosen, and the elements
                 * made with them.
                 *
                 * @param left what those chosen before leave the rest: after a number that no value
                 *             is read at, what each of them is left once the ones after it are
                 *             eliminated; until then, all the bounds together
                 */
                private boolean from(int next,
                                     List<List<LaterNumbersEliminated.Bound<Unknown>>> left) {
                    int had = made.size();
                    if (!makesThoseDone()) {
                        made.subList(had, made.size()).clear();
                        return false;
                    }
                    if (next == order.size()) {
                        return true;
                    }
                    Unknown number = order.get(next);
                    NumericTerm.ValueOf term = new NumericTerm.ValueOf(number.place());
                    boolean together = next == 0
                            || drawn.holdsTheValueAt(order.get(next - 1).place());
                    List<List<LaterNumbersEliminated.Bound<Unknown>>> levels =
                            together ? levelsFrom(number, left.getFirst()) : left;
                    someWereLeft |= levels != null;
                    Span within = levels == null ? null : leftTo(number, levels.getFirst());
                    if (within != null && !within.isEmpty()) {
                        List<List<LaterNumbersEliminated.Bound<Unknown>>> rest =
                                drawn.holdsTheValueAt(number.place()) ? left
                                        : levels.subList(1, levels.size());
                        for (BigInteger at : heldNear(within, within.nearest(whereItStarts(number)),
                                one -> heldAt(region, term, one), tries)) {
                            chosen.put(number, at);
                            if (drawn.holdsTheValueAt(number.place())
                                    && !heldApart(number.of())) {
                                continue;
                            }
                            if (!tries.spend()) {
                                break;
                            }
                            List<List<LaterNumbersEliminated.Bound<Unknown>>> then =
                                    with(number, ExactRatio.of(at), rest);
                            if (then != null && from(next + 1, then)) {
                                return true;
                            }
                        }
                        chosen.remove(number);
                        if (drawn.holdsTheValueAt(number.place())) {
                            holds.remove(number.of());
                        }
                    }
                    made.subList(had, made.size()).clear();
                    return false;
                }

                /** {@code bounds} with {@code number} at {@code at}, or null where the arithmetic
                 *  cannot hold one of them, which is said to have stopped this. */
                private List<List<LaterNumbersEliminated.Bound<Unknown>>> with(
                        Unknown number, ExactRatio at,
                        List<List<LaterNumbersEliminated.Bound<Unknown>>> bounds) {
                    List<List<LaterNumbersEliminated.Bound<Unknown>>> out = new ArrayList<>();
                    for (List<LaterNumbersEliminated.Bound<Unknown>> level : bounds) {
                        List<LaterNumbersEliminated.Bound<Unknown>> said = new ArrayList<>();
                        for (LaterNumbersEliminated.Bound<Unknown> each : level) {
                            Map<Unknown, ExactRatio> weights =
                                    new LinkedHashMap<>(each.form().coefs());
                            ExactRatio weight = weights.remove(number);
                            switch (weight == null ? ExactAnswer.held(each.form().constant())
                                    : weight.times(at).flatMap(each.form().constant()::plus)) {
                                case ExactAnswer.Held<ExactRatio>(ExactRatio constant) -> said.add(
                                        new LaterNumbersEliminated.Bound<>(
                                                new LinearForm<>(constant, weights),
                                                each.strict()));
                                case ExactAnswer.Unheld<ExactRatio>(UnheldNumber why) -> {
                                    stoppedBy(new LaterNumbersEliminated.Why.Arithmetic(why));
                                    return null;
                                }
                            }
                        }
                        out.add(Collections.unmodifiableList(said));
                    }
                    return Collections.unmodifiableList(out);
                }

                private BigInteger whereItStarts(Unknown number) {
                    return wholeAt(taken.get(number.of()).elements().getFirst(),
                            fieldsInside(number.place()), wholeCarrierAt(number.place()));
                }

                /**
                 * What {@code bounds} leave {@code number}, and then each of the others not chosen
                 * yet, once the ones after it are eliminated — or null where they leave nothing.
                 *
                 * <p>The others come in an order of their own, and not the one they are chosen in:
                 * those of one element after each other, so that the rules of an element are done
                 * with in it and are not carried into every other through what the elements come to
                 * together. Once no number a value is read at is left the two orders are one, and
                 * what this leaves each is where it is chosen.
                 */
                private List<List<LaterNumbersEliminated.Bound<Unknown>>> levelsFrom(
                        Unknown number, List<LaterNumbersEliminated.Bound<Unknown>> bounds) {
                    List<Unknown> numbers = Stream.concat(Stream.of(number), runs.keySet().stream()
                            .filter(one -> !one.equals(number) && !chosen.containsKey(one)))
                            .toList();
                    LaterNumbersEliminated<Unknown> eliminated =
                            LaterNumbersEliminated.of(bounds, numbers, pairs);
                    pairs -= eliminated.pairsCombined();
                    if (eliminated instanceof LaterNumbersEliminated.StoppedShort<Unknown> stopped) {
                        stoppedBy(stopped.why());
                    }
                    return LevelRealizer.levelsOf(eliminated);
                }

                private void stoppedBy(LaterNumbersEliminated.Why why) {
                    eliminating = eliminating.and(switch (why) {
                        case LaterNumbersEliminated.Why.Pairs _ -> CompositionShortfall.of(
                                Set.of(CompositionBudget.PAIRS_OF_BOUNDS_ON_A_COUNTS_ELEMENTS));
                        case LaterNumbersEliminated.Why.Arithmetic(UnheldNumber unheld) ->
                                CompositionShortfall.of(Set.of(), Set.of(),
                                        Set.of(new CompositionCapacity(CompositionCapacity
                                                .Where.VALUES_A_TOTAL_IS_SPREAD_OVER, unheld)));
                    });
                }

                /** Where {@code bounds}, of {@code number} alone, leave it, or null where the
                 *  arithmetic cannot say. */
                private Span leftTo(Unknown number,
                                    List<LaterNumbersEliminated.Bound<Unknown>> bounds) {
                    Span run = runs.get(number);
                    WholeNumbersLeft left = new WholeNumbersLeft(run.low(), run.high(), Set.of());
                    for (LaterNumbersEliminated.Bound<Unknown> each : bounds) {
                        left = left == null ? null : left.meeting(each.form().coefs().get(number),
                                each.form().constant(), each.strict() ? Rel.LT : Rel.LE);
                    }
                    return left == null ? null : new Span(left.least(), left.most());
                }

                /** Whether every element whose numbers are all chosen, made with them, may stand in
                 *  the container. */
                private boolean makesThoseDone() {
                    while (made.size() < taken.size()) {
                        int element = made.size();
                        if (places.stream().anyMatch(place ->
                                isAhead(numberAt(element, place)))) {
                            return true;
                        }
                        ObservedValue one = taken.get(element).elements().stream()
                                .map(from -> madeOf(element, from)).filter(Objects::nonNull)
                                .findFirst().orElse(null);
                        if (one == null) {
                            return false;
                        }
                        made.add(one);
                    }
                    return true;
                }

                /** {@code from} as the {@code element}-th, with the numbers chosen, or null where
                 *  it is none the container may hold. */
                private ObservedValue madeOf(int element, ObservedValue from) {
                    ObservedValue one = withThoseChosen(element, from);
                    return (one != null && drawn.rulesTake().test(one)
                            && drawn.answers().apply(one).equals(drawn.answers().apply(from))
                            && leaves(one, parts)
                            && stand.standsBeside(one, made)) ? one : null;
                }

                /**
                 * Whether the group starting at {@code element}, once every number its value is
                 * read at is chosen, holds one no other does, and one that no group made from the
                 * same has been looked at with before it: a container that exchanges the values of
                 * two such groups answers everything alike, so it has been looked at.
                 */
                private boolean heldApart(int element) {
                    if (places.stream().anyMatch(place -> drawn.holdsTheValueAt(place)
                            && isAhead(numberAt(element, place)))) {
                        return true;
                    }
                    holds.remove(element);
                    ObservedValue one = withThoseChosen(element,
                            taken.get(element).elements().getFirst());
                    Object value = one == null ? null : drawn.under().apply(one);
                    if (value == null || holds.containsValue(value)
                            || lookedAt.headMap(element).entrySet().stream().anyMatch(before ->
                                    before.getValue().contains(value) && madeFor
                                            .get(before.getKey()).equals(madeFor.get(element)))) {
                        return false;
                    }
                    holds.put(element, value);
                    lookedAt.tailMap(element, false).clear();
                    lookedAt.computeIfAbsent(element, _ -> new HashSet<>()).add(value);
                    return true;
                }

                /** Whether {@code number} is one still to be chosen. */
                private boolean isAhead(Unknown number) {
                    return runs.containsKey(number) && !chosen.containsKey(number);
                }

                private ObservedValue withThoseChosen(int element, ObservedValue from) {
                    ObservedValue out = from;
                    for (TermPath place : places) {
                        BigInteger at = chosen.get(numberAt(element, place));
                        if (at != null && out != null
                                && taken.get(element).runs().containsKey(place)) {
                            out = placedAt(out, fieldsInside(place), wholeCarrierAt(place)
                                    .valueOf(Count.of(new BigDecimal(at))));
                        }
                    }
                    return out;
                }
            }
        }

        /** The whole numbers of {@code span} no further from {@code nearest} than the figure that
         *  {@code taken} takes, nearest first; {@code tries} is told where the span holds more past
         *  them. */
        private static List<BigInteger> heldNear(Span span, BigInteger nearest,
                                                 Predicate<BigInteger> taken, Tries tries) {
            if (holdsPast(span, nearest)) {
                tries.leftSomethingUndone();
            }
            return near(span, nearest).filter(taken).toList();
        }

        /** The whole numbers of {@code span} no further from {@code nearest} than the figure,
         *  nearest first. */
        private static Stream<BigInteger> near(Span span, BigInteger nearest) {
            return IntStream.rangeClosed(0, MOST_VALUES_MOVED_TO).mapToObj(BigInteger::valueOf)
                    .flatMap(step -> step.signum() == 0 ? Stream.of(nearest)
                            : Stream.of(nearest.subtract(step), nearest.add(step)))
                    .filter(span::holds);
        }

        /** Whether {@code span} holds more past those {@link #near} it. */
        private static boolean holdsPast(Span span, BigInteger nearest) {
            BigInteger past = BigInteger.valueOf(MOST_VALUES_MOVED_TO + 1L);
            return span.holds(nearest.subtract(past)) || span.holds(nearest.add(past));
        }

        /** Whether {@code around} neither holds {@code term} apart from {@code at} nor puts
         *  {@code at} outside its class. */
        private static boolean heldAt(SearchRegion around, NumericTerm.ValueOf term,
                                      BigInteger at) {
            return !around.apartAt(term).has(Count.of(new BigDecimal(at)))
                    && around.classAt(term).holds(at);
        }
    }

    /**
     * The elements drawn for a container, in the groups they were drawn in.
     *
     * @param groups the groups, in the order their elements stand
     * @param value  the value the elements of a group hold one of, or null where the elements are
     *               in no groups told apart by one
     * @param under  which value an element holds there, null where that is not told
     * @param rulesTake whether the rules of an element take it
     * @param answers what an element answers of what is asked of it, which one that is moved
     *                answers as it did
     */
    record Drawn(List<Group> groups, Quantity.TheValue value,
                 Function<ObservedValue, Object> under, Predicate<ObservedValue> rulesTake,
                 Function<ObservedValue, ?> answers) {

        /** What {@code placed} drew, each element starting from where it was drawn. */
        static Drawn of(ElementsSideBySide.Placed placed, List<ElementsSideBySide.InOneOf> among,
                        Quantity.TheValue value, Function<ObservedValue, Object> under,
                        Predicate<ObservedValue> rulesTake, Function<ObservedValue, ?> answers) {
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
            return new Drawn(Collections.unmodifiableList(groups), value, under, rulesTake, answers);
        }

        /** How many elements there are. */
        int holds() {
            return groups.stream().mapToInt(group -> group.ways().getFirst().size()).sum();
        }

        /** For each element, which the first of its group is. */
        int[] groupOfEach() {
            List<Integer> out = new ArrayList<>();
            groups.forEach(group -> out.addAll(
                    Collections.nCopies(group.ways().getFirst().size(), out.size())));
            return out.stream().mapToInt(Integer::intValue).toArray();
        }

        /** Whether the value the elements of a group hold one of is read at {@code place}. */
        boolean holdsTheValueAt(TermPath place) {
            return value != null && value.isReadAlong(place);
        }
    }

    /**
     * Elements drawn holding one value.
     *
     * @param ways the ways they were drawn in, the one they stand in first: for each element what
     *             it may start from, where it stands first
     */
    record Group(List<List<List<ObservedValue>>> ways) {}

    /** A number to be chosen: the one at {@code place} of the {@code of}-th element, and of every
     *  other that shares it with that one. */
    private record Unknown(TermPath place, int of) {}

    /** Where the numbers of an element may be moved, each inside its run of {@code runs} beside
     *  what {@code stands}, and the values of it that may be moved there: {@code besideThem} is
     *  what each of those answers and holds but for the numbers moved. */
    private record Start(List<ObservedValue> elements, Map<TermPath, Span> runs,
                         Map<NumericTerm, Place> stands, Set<Object> besideThem) {

        /** What may be made from this: two starts alike in it differ in where the numbers moved
         *  stand before they are. */
        Object made() {
            return List.of(runs, besideThem);
        }
    }

    /** The starts taken for the elements so far, out of the first so many groups, and what the
     *  elements of the last of those still to have one may start from. */
    private record Starting(int groups, List<List<Start>> open, List<Start> taken) {}

    /**
     * The whole numbers from {@code low} to {@code high}, either end open where it is null: empty
     * where both are numbers and the first is past the second.
     */
    private record Span(BigInteger low, BigInteger high) {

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

        /** The least run around both. */
        Span around(Span other) {
            return new Span((low == null || other.low == null) ? null : low.min(other.low),
                    (high == null || other.high == null) ? null : high.max(other.high));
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
        BigInteger at = carrier == null ? null : wholeAt(element, fieldsInside(part), carrier);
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

    /** The order the number each element has at {@code part} is written on, or null where it does
     *  not count in whole numbers or fields alone do not lead there from an element, so that what
     *  stands there is no one number of it. */
    private Carrier wholeCarrierAt(TermPath part) {
        TermOrders orders = fieldsInside(part) == null ? null
                : measuring.ordersOf(new NumericTerm.ValueOf(part));
        Carrier carrier = orders == null ? null : orders.observed();
        return carrier != null && carrier.countsInWholeNumbers() ? carrier : null;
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
