package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.DeclaredBounds;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeView;
import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.CountDomain;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.Type;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Containers inside the elements of a container, filled so that every occurrence of a path inside
 * the innermost of them comes to a number.
 *
 * <p>{@link ContainersAddingUp} writes one number for each element of one container. Here an
 * element holds a container of its own, so it holds as many occurrences as that container does, and
 * the total is a total of the leaves. It is spread over as many leaves as the rules of every level
 * leave room for — the same spreading of a total over values a single container uses — and the
 * leaves are then grouped, one container at a time from the innermost out: each container holds the
 * leaves its level's count allows, and each element the container of the level below it.
 *
 * <p><b>The room is for every element the row carries.</b> The figure that says how many elements a
 * container is worth building with ({@link CompositionBudget#ELEMENTS_A_TOTAL_IS_SPREAD_OVER}) is
 * spent on the elements of every level together, and a grouping past it is never made — not
 * allocated and then refused. Spent on the leaves alone it would leave a container that must hold
 * a great many lists of nothing as large as its rules say, though no leaf is written.
 *
 * <p><b>The counts of every level are asked, and each is the container's own.</b> How many a level
 * holds is what its type declares tightened by what the rules leave on the way, as it is for one
 * container, and the grouping is made only where every level's count is met. A total no grouping
 * meets is said to be one the walk did not reach, since the groupings written here are two of the
 * many ({@link CompositionRepertoire#WAYS_A_TOTAL_IS_SPREAD}).
 *
 * <p>Each element is a whole value composed under its own type's rules with the container of the
 * level below written where the plan reaches it, so what the rest of an element holds is the plan's
 * question and not this one's.
 */
final class NestedContainersAddingUp {

    /** Every container the path is inside, outermost first, what each of them holds, what its
     *  elements are kept apart at, and what the rules of the value holding it keep them apart at. */
    private record Level(TypeView view, Shape.Sequence holding, DeclaredBounds.CountRange howMany,
                         ContainersAddingUp.Ways ways, ContainersAddingUp.KeptApart apart,
                         List<List<String>> held) {}

    /**
     * How the leaves are grouped: for a container above the innermost, one entry for each element
     * it holds, each the container of the level below; for the innermost, how many leaves it
     * holds.
     */
    record Layout(List<Layout> within, int leaves) {

        /** Every element this writes, at every level: the leaves, and the elements each of them is
         *  held in, and the elements each of those is. */
        long elements() {
            long all = within.isEmpty() ? leaves : within.size();
            for (Layout each : within) {
                all += each.elements();
            }
            return all;
        }
    }

    /**
     * Whether a grouping was turned away for being past the room the figure leaves a row.
     *
     * <p>Told apart from a grouping that does not exist. What a walk owes a reader is which of the
     * two stopped it: a figure that was reached is somebody's to raise, and counts that no grouping
     * meets are not.
     */
    private static final class Cut {

        private boolean by;

        void reached() {
            by = true;
        }

        boolean by() {
            return by;
        }
    }

    private final TermPath run;

    NestedContainersAddingUp(TermPath run) {
        this.run = Objects.requireNonNull(run, "a run is read from somewhere");
    }

    TermRealizations.Realization to(Place answer, Type container, List<List<String>> keptApart,
                                    TermOrders orders, SearchRegion within,
                                    RuleReadingContext reading,
                                    ContainersAddingUp.HowManyIsAskedFor alsoHolding,
                                    DemandsInside inside) {
        return written(answer, container, keptApart, orders, within, reading, alsoHolding, inside,
                false);
    }

    /**
     * The same, where what is asked is how many occurrences of the path there are in all: as many
     * leaves as {@code answer}, grouped as a total's leaves are, each innermost container holding
     * its share of them whatever they are.
     */
    TermRealizations.Realization holding(Place answer, Type container,
                                         List<List<String>> keptApart, TermOrders orders,
                                         SearchRegion within, RuleReadingContext reading,
                                         DemandsInside inside) {
        return written(answer, container, keptApart, orders, within, reading, null, inside, true);
    }

    /**
     * Containers inside the elements of a container, holding {@code leaves} values at the run in
     * all: the innermost containers hold {@code values} between them, one grouping of the leaves
     * for each way the counts of the levels allow.
     *
     * <p>The leaves are shared out over the innermost containers so that each value counted is
     * spread across as many of them as hold room, one to a container before any holds a second. A
     * count among every occurrence is a count across the containers, and a row that put them all
     * in one would not tell the two readings apart.
     *
     * @param counted  the values that occur as often as asked, no two of them alike
     * @param others   the other leaves, no two of them alike and none of them one of
     *                 {@code counted}
     * @param carrier  the order the leaves are written on
     * @param room     how many rows may be offered at most: a row past it is not kept, and the
     *                 figure that turned it away is said in the shortfall
     */
    TermRealizations.Realization alike(Type container, List<List<String>> keptApart,
                                       List<Counted> counted, List<Place> others,
                                       Carrier carrier, SearchRegion within,
                                       RuleReadingContext reading, int room) {
        int leaves = others.size() + counted.stream().mapToInt(Counted::often).sum();
        ContainersAddingUp.WhatWasLeft left = new ContainersAddingUp.WhatWasLeft();
        Levels made = levelsOf(container, keptApart, within, reading, null, DemandsInside.NOTHING,
                left);
        if (made.refused() != null) {
            return made.refused();
        }
        List<Level> levels = made.levels();
        List<DeclaredBounds.CountRange> counts = levels.stream().map(Level::howMany).toList();
        CompositionBudget figure = CompositionBudget.ELEMENTS_A_TOTAL_IS_SPREAD_OVER;
        Groupings groupings = groupingsOf(counts, leaves, null, figure.maximum());
        if (groupings.refused()) {
            left.refused(figure);
        }
        // And the grouping that spreads the leaves over as many containers as the counts leave
        // room for, since the count is across them and a row holding every leaf in one would not
        // tell that from a count inside it.
        List<Layout> layouts = new ArrayList<>();
        Layout widest = widest(counts, 0, leaves, figure.maximum());
        if (widest != null) {
            layouts.add(widest);
        }
        groupings.made().stream().filter(each -> !layouts.contains(each)).forEach(layouts::add);
        List<FixtureTemplate> rows = new ArrayList<>();
        boolean oneEach = levels.getLast().holding().kind() != Shape.Sequence.Kind.LIST;
        offering:
        for (Layout layout : layouts) {
            List<List<Place>> shares = sharedOut(layout, counted, others, oneEach);
            if (shares == null) {
                continue;
            }
            int ways = levels.stream().mapToInt(each -> each.ways().filled().size()).max()
                    .orElse(0);
            for (int way = 0; way < ways; way++) {
                Deque<List<Place>> next = new ArrayDeque<>(shares);
                Proposals one = built(levels, 0, layout,
                        (level, filling, innermost) -> ContainersAddingUp.filledWith(
                                next.removeFirst(), level.holding(), level.view(), filling,
                                level.apart(), carrier, List.of(), reading),
                        way, reading);
                left.met(one.met());
                for (FixtureTemplate each : one.values()) {
                    // One more to offer than the room leaves: it is not kept, and what stopped it
                    // is said.
                    if (rows.size() >= room) {
                        left.refused(CompositionBudget.CONTAINERS_A_COUNT_IS_OFFERED);
                        break offering;
                    }
                    rows.add(each);
                }
            }
        }
        left.notAllOf(CompositionRepertoire.WAYS_A_TOTAL_IS_SPREAD);
        if (!rows.isEmpty()) {
            return new TermRealizations.Realization.Built(rows, left.shortfall());
        }
        CompositionShortfall met = left.shortfall();
        if (!met.figures().isEmpty()) {
            return new TermRealizations.Realization.Stopped(met);
        }
        return new TermRealizations.Realization.Unexhausted(met,
                new SearchMessage.NoGroupingOfTheLeavesMetTheCounts(String.valueOf(run)));
    }

    /**
     * The containers of {@code container} the run is inside of, as elements chosen for all the
     * innermost of them are written in. What each level is, is worked out here once, however many
     * choices of elements are then written in them.
     */
    Written writtenIn(Type container, List<List<String>> keptApart, SearchRegion within,
                      RuleReadingContext reading) {
        ContainersAddingUp.WhatWasLeft left = new ContainersAddingUp.WhatWasLeft();
        Levels made = levelsOf(container, keptApart, within, reading, null, DemandsInside.NOTHING,
                left);
        if (made.refused() != null) {
            return new Written(run, made, List.of(), null, left.shortfall(), reading);
        }
        Level holds = made.levels().getLast();
        return new Written(run, made, made.levels().stream().map(Level::howMany).toList(),
                new ElementsSideBySide(holds.holding().element(),
                        ElementsKeptApart.at(holds.view(), holds.held(), reading), reading),
                left.shortfall(), reading);
    }

    /**
     * Containers that whole elements are shared out over.
     *
     * @param run   where the elements are
     * @param stand which elements the innermost of them may hold beside which, null where the
     *              levels were refused
     * @param met   what working the levels out met
     */
    record Written(TermPath run, Levels made, List<DeclaredBounds.CountRange> counts,
                   ElementsSideBySide stand, CompositionShortfall met, RuleReadingContext reading) {

        /** The most elements the innermost containers hold between them; no end is said where
         *  the levels were refused, which is said where elements are written. */
        long most() {
            return made.refused() != null ? Long.MAX_VALUE : leaves(counts, 0, true);
        }

        /**
         * Containers inside the elements of a container, the innermost of them holding
         * {@code elements} between them in the order they are listed: one row for each grouping of
         * them the counts of the levels allow, the widest first.
         *
         * <p>The elements are whole values, each written as it is, so what is chosen of them is the
         * caller's; here only which container each falls in. Widest, so that elements next to one
         * another in the listing — the ones holding one value, say — fall in different containers,
         * and a number across the containers is told apart from a number inside one.
         *
         * <p>Two elements the rules of one innermost container keep apart fall in two of them, and a
         * grouping that leaves no room for that is none ({@link ElementsSideBySide#sharedOver}).
         *
         * @param room how many rows may be offered at most: a row past it is not built, and the figure
         *             that turned it away is said in the shortfall
         */
        TermRealizations.Realization holding(List<ObservedValue> elements, int room) {
            if (made.refused() != null) {
                return made.refused();
            }
            ContainersAddingUp.WhatWasLeft left = new ContainersAddingUp.WhatWasLeft();
            left.met(met);
            List<Level> levels = made.levels();
            CompositionBudget figure = CompositionBudget.ELEMENTS_A_TOTAL_IS_SPREAD_OVER;
            Groupings groupings = groupingsOf(counts, elements.size(), null, figure.maximum());
            if (groupings.refused()) {
                left.refused(figure);
            }
            List<Layout> layouts = new ArrayList<>();
            Layout widest = widest(counts, 0, elements.size(), figure.maximum());
            if (widest != null) {
                layouts.add(widest);
            }
            groupings.made().stream().filter(each -> !layouts.contains(each)).forEach(layouts::add);
            int ways = levels.stream().mapToInt(each -> each.ways().filled().size()).max().orElse(0);
            List<FixtureTemplate> rows = new ArrayList<>();
            offering:
            for (Layout layout : layouts) {
                List<Integer> sizes = new ArrayList<>();
                innermost(layout, sizes);
                List<List<ObservedValue>> shares = stand.sharedOver(sizes, elements);
                if (shares == null) {
                    continue;
                }
                for (int way = 0; way < ways; way++) {
                    Deque<List<ObservedValue>> next = new ArrayDeque<>(shares);
                    Proposals one = built(levels, 0, layout, (level, filling, innermost) ->
                            Proposals.ofNullable(ElementsSideBySide.written(
                                    next.removeFirst(), level.view(), reading)), way, reading);
                    left.met(one.met());
                    for (FixtureTemplate each : one.values()) {
                        // One more to offer than the room leaves: it is not kept, and what stopped it
                        // is said.
                        if (rows.size() >= room) {
                            left.refused(CompositionBudget.CONTAINERS_A_COUNT_IS_OFFERED);
                            break offering;
                        }
                        rows.add(each);
                    }
                }
            }
            left.notAllOf(CompositionRepertoire.WAYS_A_TOTAL_IS_SPREAD);
            if (!rows.isEmpty()) {
                return new TermRealizations.Realization.Built(rows, left.shortfall());
            }
            CompositionShortfall met = left.shortfall();
            if (!met.figures().isEmpty()) {
                return new TermRealizations.Realization.Stopped(met);
            }
            return new TermRealizations.Realization.Unexhausted(met,
                    new SearchMessage.NoGroupingOfTheElementsMetTheCounts(String.valueOf(run)));
        }
    }

    /**
     * The container at {@code inner}, inside the elements of the container {@code container} is
     * the type of — or null where the way there is not fields all the way.
     */
    static Inside ofTheContainerAt(Type container, TermPath inner, RuleReadingContext reading) {
        List<TermPath> chain = inner.containersHoldingIt();
        if (chain.size() != 1 || !(TypeView.shapeOf(container, reading.source().inners(),
                reading.source().symbols(), reading.source().kinds(), reading.source().sums())
                instanceof Shape.Sequence holding)) {
            return null;
        }
        Type type = typeAlong(holding.element(), chain.getFirst(), inner, reading);
        return type == null ? null : new Inside(type, ElementsKeptApart.heldUnder(
                holding.element(), inner.ruleKeyUnder(chain.getFirst().element()), reading));
    }

    /**
     * A container inside the elements of another: its type, and what the rules of the element
     * holding it keep its elements apart at, as a level here reads them.
     */
    record Inside(Type type, List<List<String>> keptApart) {}

    private TermRealizations.Realization written(Place answer, Type container,
                                                 List<List<String>> keptApart, TermOrders orders,
                                                 SearchRegion within, RuleReadingContext reading,
                                                 ContainersAddingUp.HowManyIsAskedFor alsoHolding,
                                                 DemandsInside inside, boolean counting) {
        Carrier elements = orders.answered();
        if (!(answer instanceof Count total) || elements == null) {
            return none(Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE);
        }
        // A count asks nothing of what the leaves are, so where their values run is no part of it.
        // Where no leaf, or no element of some level, can be written, the outermost container of
        // none, which holds none of them, is the one left.
        WhereElementsStand standing = null;
        if (!counting) {
            if (!(within.projectionOf(new NumericTerm.ValueOf(run))
                    instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds runs))) {
                return ContainersAddingUp.orTheContainerOfNone(answer, container, keptApart,
                        orders, within, reading, alsoHolding, List.of(), inside,
                        none(Generator.UnresolvedCombination.Reason.NO_VALUE_CAN_STAND_THERE));
            }
            standing = WhereElementsStand.of(new NumericTerm.ValueOf(run), runs, within, elements);
            if (standing == null) {
                return ContainersAddingUp.orTheContainerOfNone(answer, container, keptApart,
                        orders, within, reading, alsoHolding, List.of(), inside,
                        none(Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE));
            }
        }
        ContainersAddingUp.WhatWasLeft left = new ContainersAddingUp.WhatWasLeft();
        Levels made = levelsOf(container, keptApart, within, reading, alsoHolding, inside, left);
        if (made.refused() != null) {
            return ContainersAddingUp.orTheContainerOfNone(answer, container, keptApart, orders,
                    within, reading, alsoHolding, List.of(), inside, made.refused());
        }
        List<Level> levels = made.levels();
        ContainersAddingUp.WhatIsOffered offered = new ContainersAddingUp.WhatIsOffered();
        Walk walk = new Walk(total.at(), standing, levels, elements, alsoHolding, reading, offered,
                left);
        List<DeclaredBounds.CountRange> counts = levels.stream().map(Level::howMany).toList();
        long fewest = leaves(counts, 0, false);
        long most = leaves(counts, 0, true);
        // A count is how many leaves there are, so it is the one number of leaves walked.
        if (counting) {
            int asked = CountDomain.asCount(total);
            if (asked < 0) {
                return none(Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE);
            }
            fewest = Math.max(fewest, asked);
            most = Math.min(most, asked);
        }
        if (fewest > most) {
            return none(Generator.UnresolvedCombination.Reason.NO_VALUE_CAN_STAND_THERE);
        }
        ContainersAddingUp.asFarAs(ContainersAddingUp.countsAdmitted(
                new DeclaredBounds.CountRange(saturated(fewest), saturated(most)), null),
                walk, left);
        List<FixtureTemplate> built = offered.built();
        if (!built.isEmpty()) {
            return new TermRealizations.Realization.Built(built, left.shortfall());
        }
        CompositionShortfall met = left.shortfall();
        if (!met.figures().isEmpty()) {
            return new TermRealizations.Realization.Stopped(met);
        }
        // The groupings written here are some of the many, so nothing built is never a proof that
        // nothing does: it is said to be a population this walked some of.
        return new TermRealizations.Realization.Unexhausted(
                met.nothing() ? CompositionShortfall.writing(
                        Set.of(CompositionRepertoire.WAYS_A_TOTAL_IS_SPREAD)) : met,
                new SearchMessage.NoGroupingOfTheLeavesMetTheCounts(String.valueOf(run)));
    }

    /**
     * Every container the run is inside as a level, or why a row cannot be written for one of them.
     *
     * @param levels  the levels, outermost first, where none was refused
     * @param refused what to say instead, or null
     */
    private record Levels(List<Level> levels, TermRealizations.Realization refused) {}

    /**
     * What each container the run is inside holds, what its elements may be, and the ways down to
     * the leaves, outermost first — or the realization that says none can be written.
     */
    private Levels levelsOf(Type container, List<List<String>> keptApart, SearchRegion within,
                            RuleReadingContext reading,
                            ContainersAddingUp.HowManyIsAskedFor alsoHolding,
                            DemandsInside inside, ContainersAddingUp.WhatWasLeft left) {
        List<TermPath> chain = run.containersHoldingIt();
        List<Level> levels = new ArrayList<>();
        Type type = container;
        // What the rules of the value holding each level's container keep its elements apart at:
        // the caller's for the outermost, and the element's above it for each one inside it.
        List<List<String>> held = keptApart;
        for (int at = 0; at < chain.size(); at++) {
            TermPath here = chain.get(at);
            TypeView view = TypeView.of(type, reading.source().inners(),
                    reading.source().symbols(), reading.source().kinds(), reading.source().sums());
            if (!(view.shape() instanceof Shape.Sequence holding)) {
                return refusing(none(Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE));
            }
            DeclaredBounds.CountRange howMany = ContainersAddingUp.howMany(view, here, within,
                    reading, at == 0 ? alsoHolding : null);
            if (howMany == null) {
                return refusing(
                        none(Generator.UnresolvedCombination.Reason.NO_VALUE_CAN_STAND_THERE));
            }
            boolean innermost = at == chain.size() - 1;
            // What each element is asked to hold is the number at the leaves in the innermost
            // container and the container of the level below in every other: one value of the
            // position, which is what the plan is made against.
            TermPath demand = innermost ? run : chain.get(at + 1);
            TermPath share = ContainersAddingUp.underTheCasesNamed(demand, inside.required());
            for (TermPath asked : inside.among().keySet()) {
                TermPath spelled = ContainersAddingUp.underTheCasesNamed(asked, inside.required());
                if (spelled.isAtOrUnder(share) || share.isAtOrUnder(spelled)) {
                    return refusing(new TermRealizations.Realization.Unexhausted(
                            CompositionShortfall.writing(Set.of(CompositionRepertoire
                                    .VALUES_THAT_ANSWER_SEVERAL_OF_THEIR_NUMBERS)),
                            new SearchMessage.AskedForAValueWhereAnElementHoldsTheContainers(
                                    String.valueOf(asked))));
                }
            }
            DemandsInside asked = at == 0 ? inside : DemandsInside.NOTHING;
            ContainersAddingUp.KeptApart apart = ContainersAddingUp.KeptApart.of(view, held,
                    holding.element(), here.element(), demand, asked.required(), reading);
            ContainersAddingUp.Ways ways = ContainersAddingUp.waysDown(holding.element(),
                    here.element(), demand, asked, List.of(), apart, reading);
            if (ways.filled().isEmpty()) {
                return refusing(ways.cutBy().isEmpty()
                        ? new TermRealizations.Realization.None(
                                Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE,
                                ways.said(demand))
                        : new TermRealizations.Realization.Stopped(
                                CompositionShortfall.of(ways.cutBy())));
            }
            ways.cutBy().forEach(left::refused);
            levels.add(new Level(view, holding, howMany, ways, apart, held));
            if (!innermost) {
                held = ElementsKeptApart.heldUnder(holding.element(),
                        chain.get(at + 1).ruleKeyUnder(here.element()), reading);
                type = typeAlong(holding.element(), here, chain.get(at + 1), reading);
                if (type == null) {
                    return refusing(new TermRealizations.Realization.Unexhausted(
                            CompositionShortfall.writing(Set.of(
                                    CompositionRepertoire.WAYS_A_TOTAL_IS_SPREAD)),
                            new SearchMessage.NothingReadsTheWayFrom(String.valueOf(here),
                                    String.valueOf(chain.get(at + 1)))));
                }
            }
        }
        return new Levels(levels, null);
    }

    private static Levels refusing(TermRealizations.Realization refused) {
        return new Levels(null, refused);
    }

    /**
     * The type of what the innermost container {@code leaf} is an element of holds, {@code container}
     * being the type of the outermost — or null where a container on the way is no list or set, or
     * the way from one to the next is not fields all the way.
     */
    static TypeView ofTheLeaves(Type container, TermPath leaf, RuleReadingContext reading) {
        List<TermPath> chain = leaf.containersHoldingIt();
        RuleReadingSource source = reading.source();
        Type type = container;
        for (int at = 0; at < chain.size() && type != null; at++) {
            if (!(TypeView.shapeOf(type, source.inners(), source.symbols(), source.kinds(),
                    source.sums()) instanceof Shape.Sequence holding)) {
                return null;
            }
            type = at == chain.size() - 1 ? holding.element()
                    : typeAlong(holding.element(), chain.get(at), chain.get(at + 1), reading);
        }
        return type == null ? null : TypeView.of(type, source.inners(), source.symbols(),
                source.kinds(), source.sums());
    }

    /**
     * The type of the container at {@code to}, a position inside the element {@code element} of the
     * container at {@code from}, or null where the way there is not fields all the way.
     */
    private static Type typeAlong(Type element, TermPath from, TermPath to,
                                  RuleReadingContext reading) {
        List<TermPath.Step> steps = to.steps().subList(from.steps().size() + 1, to.steps().size());
        Type at = element;
        for (TermPath.Step step : steps) {
            if (!(step instanceof TermPath.Step.Field field)) {
                return null;
            }
            TypeView view = TypeView.of(at, reading.source().inners(), reading.source().symbols(),
                    reading.source().kinds(), reading.source().sums());
            if (!(view.shape() instanceof Shape.Product product)) {
                return null;
            }
            at = product.fields().get(field.name());
            if (at == null) {
                return null;
            }
        }
        return at;
    }

    /** How many leaves a container of level {@code at} holds, at the fewest or at the most. */
    private static long leaves(List<DeclaredBounds.CountRange> counts, int at, boolean most) {
        DeclaredBounds.CountRange count = counts.get(at);
        long here = most ? count.most() : Math.max(count.least(), 0);
        if (at == counts.size() - 1) {
            return here;
        }
        return times(here, leaves(counts, at + 1, most));
    }

    /**
     * {@code one} times {@code other}, or the largest count there is where that is more.
     *
     * <p>The capacity of a level is a product of every level below it, and levels that say nothing
     * of the most they hold hold as many as a count can be. A product taken past that wraps round to
     * a number below the one asked for, and a level that holds everything is then read as holding
     * nothing — so every product of capacities is taken here, and the answer saturates upward,
     * which is the way a capacity is only ever compared.
     */
    static long times(long one, long other) {
        return one == 0 || other == 0 ? 0 : one > Long.MAX_VALUE / other ? Long.MAX_VALUE
                : one * other;
    }

    /** {@code count} over {@code each}, rounded up, with no sum that could pass the end of a
     *  count. */
    private static long dividedUp(long count, long each) {
        return count / each + (count % each == 0 ? 0 : 1);
    }

    private static int saturated(long count) {
        return count > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(count, 0);
    }

    /**
     * The groupings made of {@code leaves} leaves, and whether the room turned any other away.
     *
     * @param made    the groupings, none of them alike
     * @param refused whether a grouping the counts of the levels allow was not made for being past
     *                the room
     */
    record Groupings(List<Layout> made, boolean refused) {}

    /**
     * Every grouping this writes of {@code leaves} leaves into containers whose counts are
     * {@code counts}, outermost first, within {@code room} elements in all.
     *
     * <p>Every element of every level is one the row carries, so the room is for all of them
     * together and not for the leaves alone: a container that has to hold a great many lists of
     * nothing is as much to carry as one holding the same number of leaves.
     */
    static Groupings groupingsOf(List<DeclaredBounds.CountRange> counts, long leaves,
                                 ContainersAddingUp.HowManyIsAskedFor asked, long room) {
        List<Layout> made = new ArrayList<>();
        Cut cut = new Cut();
        for (boolean loadedFirst : new boolean[] {false, true}) {
            Layout one = layoutOf(counts, 0, leaves, loadedFirst, asked, room, cut);
            if (one != null && !made.contains(one)) {
                made.add(one);
            }
        }
        return new Groupings(List.copyOf(made), cut.by());
    }

    /**
     * The leaves {@code count} of them, grouped into the containers of the levels from {@code at}
     * down, or null where no grouping this writes meets every level's count.
     *
     * <p>Two groupings and both of the fewest elements the count of this level allows: the leaves
     * shared as evenly as the counts below allow, and every container below holding as few as it
     * may with what is left on the first. Which of the many groupings they are is not claimed.
     */
    private static Layout layoutOf(List<DeclaredBounds.CountRange> counts, int at, long count,
                                   boolean loadedFirst,
                                   ContainersAddingUp.HowManyIsAskedFor asked, long room,
                                   Cut cut) {
        DeclaredBounds.CountRange here = counts.get(at);
        long least = Math.max(here.least(), 0);
        if (at == counts.size() - 1) {
            if (count < least || count > here.most()
                    || (asked != null && !asked.holds((int) count))) {
                return null;
            }
            if (count > room) {
                cut.reached();
                return null;
            }
            return new Layout(List.of(), (int) count);
        }
        long eachFewest = leaves(counts, at + 1, false);
        long eachMost = leaves(counts, at + 1, true);
        long from = eachMost == 0 ? least : Math.max(least, dividedUp(count, eachMost));
        // Without a floor on what an element holds there is no number of elements the count
        // bounds, so a few of them are tried.
        long to = eachFewest == 0 ? Math.min(here.most(), from + 8)
                : Math.min(here.most(), count / eachFewest);
        for (long many = from; many <= to; many++) {
            if (times(many, eachMost) < count || times(many, eachFewest) > count
                    || (asked != null && !asked.holds((int) many))) {
                continue;
            }
            // Asked of a count of elements that the counts of this level and of the levels below
            // allow, and before anything is made: one past what is left of the room is a grouping
            // that was in front of the walk and is not built, and so is each count after it.
            if (many > room) {
                cut.reached();
                break;
            }
            List<Long> shares = shared(count, many, eachFewest, eachMost, loadedFirst);
            if (shares == null) {
                continue;
            }
            List<Layout> within = new ArrayList<>();
            long left = room - many;
            for (long share : shares) {
                Layout one = layoutOf(counts, at + 1, share, loadedFirst, null, left, cut);
                if (one == null) {
                    within = null;
                    break;
                }
                left -= one.elements();
                within.add(one);
            }
            if (within != null) {
                return new Layout(within, 0);
            }
        }
        return null;
    }

    /**
     * The {@code count} leaves grouped into as many containers at every level as the counts leave
     * room for, each holding as few leaves as it may, or null where the counts allow none.
     *
     * <p>The widest of the groupings and the opposite of the fewest elements the other two write:
     * one leaf to a container wherever the level below allows it, so the leaves of one value fall
     * into as many containers as there are of them.
     */
    private static Layout widest(List<DeclaredBounds.CountRange> counts, int at, long count,
                                 long room) {
        DeclaredBounds.CountRange here = counts.get(at);
        long least = Math.max(here.least(), 0);
        if (at == counts.size() - 1) {
            return count < least || count > here.most() || count > room ? null
                    : new Layout(List.of(), (int) count);
        }
        long eachFewest = leaves(counts, at + 1, false);
        long eachMost = leaves(counts, at + 1, true);
        long smallest = Math.max(eachFewest, 1);
        long many = Math.min(here.most(), count / smallest);
        if (many < least || many > room || (eachMost > 0 && times(many, eachMost) < count)
                || times(many, eachFewest) > count) {
            return null;
        }
        List<Long> shares = shared(count, many, eachFewest, eachMost, false);
        if (shares == null) {
            return null;
        }
        List<Layout> within = new ArrayList<>();
        long left = room - many;
        for (long share : shares) {
            Layout one = widest(counts, at + 1, share, left);
            if (one == null) {
                return null;
            }
            left -= one.elements();
            within.add(one);
        }
        return new Layout(within, 0);
    }

    /** {@code count} leaves over {@code many} elements, each holding between the two ends. */
    private static List<Long> shared(long count, long many, long fewest, long most,
                                     boolean loadedFirst) {
        if (many == 0) {
            return count == 0 ? List.of() : null;
        }
        List<Long> shares = new ArrayList<>();
        if (loadedFirst) {
            long spare = count - many * fewest;
            for (long i = 0; i < many; i++) {
                long more = Math.min(spare, most - fewest);
                shares.add(fewest + more);
                spare -= more;
            }
            return spare == 0 ? shares : null;
        }
        long base = count / many;
        long extra = count % many;
        for (long i = 0; i < many; i++) {
            shares.add(i < extra ? base + 1 : base);
        }
        return shares;
    }

    /** The counts of leaves walked from the fewest the rules leave, each spread and grouped — or,
     *  with no ends to spread a total between, each grouped only, the count being what is asked. */
    private static final class Walk implements ContainersAddingUp.Spending<Integer> {

        private final BigDecimal total;
        private final WhereElementsStand standing;
        private final List<Level> levels;
        private final List<DeclaredBounds.CountRange> counts;
        private final Carrier elements;
        private final ContainersAddingUp.HowManyIsAskedFor alsoHolding;
        private final RuleReadingContext reading;
        private final ContainersAddingUp.WhatIsOffered offered;
        private final ContainersAddingUp.WhatWasLeft left;

        Walk(BigDecimal total, WhereElementsStand standing, List<Level> levels, Carrier elements,
             ContainersAddingUp.HowManyIsAskedFor alsoHolding, RuleReadingContext reading,
             ContainersAddingUp.WhatIsOffered offered, ContainersAddingUp.WhatWasLeft left) {
            this.total = total;
            this.standing = standing;
            this.levels = levels;
            this.counts = levels.stream().map(Level::howMany).toList();
            this.elements = elements;
            this.alsoHolding = alsoHolding;
            this.reading = reading;
            this.offered = offered;
            this.left = left;
        }

        @Override
        public Taken take(Integer count) {
            if (count > figure().maximum()) {
                return Taken.NOT_TAKEN;
            }
            Groupings groupings = groupingsOf(counts, count, alsoHolding, figure().maximum());
            // What the room turned away is said whether or not another grouping was made: that a
            // row was built is one fact, and that a piece in front of the walk was refused is
            // another, and a reader told only the first takes the offer for everything there was.
            if (groupings.refused()) {
                left.refused(figure());
            }
            List<Layout> layouts = groupings.made();
            // Nothing made says nothing of the counts after this one: the counts of a level can
            // leave this number of leaves no grouping at all and the next a small one, so only a
            // count of leaves past the room, which every grouping carries at least once over, ends
            // the counts.
            if (layouts.isEmpty()) {
                return Taken.AND_MORE;
            }
            // The groupings are some of the many, always.
            left.notAllOf(CompositionRepertoire.WAYS_A_TOTAL_IS_SPREAD);
            // A count asks only how many leaves there are, so no values are spread over them.
            if (standing == null) {
                for (Layout layout : layouts) {
                    if (ContainersAddingUp.asFarAs(containers(List.of(), layout), offered, left)
                            == Traversal.STOPPED) {
                        return Taken.AND_DONE;
                    }
                }
                return Taken.AND_MORE;
            }
            // No two leaves alike where any level keeps its elements apart by what they are built
            // around: leaves apart across the whole row are apart inside every container, and
            // containers holding leaves of their own are apart as wholes.
            boolean numbersApart = levels.stream().anyMatch(each -> each.apart().numbersApart());
            for (ContainersAddingUp.Spread how : ContainersAddingUp.Spread.values()) {
                switch (standing.splitting(total, count, how, numbersApart)) {
                    case ContainersAddingUp.Split.None _ -> { }
                    case ContainersAddingUp.Split.NotWorkedOut(var why) ->
                            left.unheld(new CompositionCapacity(
                                    CompositionCapacity.Where.VALUES_A_TOTAL_IS_SPREAD_OVER, why));
                    case ContainersAddingUp.Split.Some(List<BigDecimal> values) -> {
                        for (Layout layout : layouts) {
                            if (ContainersAddingUp.asFarAs(containers(values, layout), offered,
                                    left) == Traversal.STOPPED) {
                                return Taken.AND_DONE;
                            }
                        }
                    }
                }
            }
            return Taken.AND_MORE;
        }

        /** The containers this grouping of these values fills, one per way down. */
        private Iterable<FixtureTemplate> containers(List<BigDecimal> values, Layout layout) {
            int ways = levels.stream().mapToInt(each -> each.ways().filled().size()).max()
                    .orElse(0);
            return () -> IntStream.range(0, ways)
                    .mapToObj(way -> built(0, layout, new ArrayDeque<>(values), way))
                    .<FixtureTemplate>mapMulti((built, out) -> {
                        left.met(built.met());
                        built.values().forEach(out);
                    })
                    .iterator();
        }

        /**
         * The container of level {@code at} holding what {@code layout} says, taking the leaves it
         * holds off the front of {@code values}, or nothing where one of its elements cannot be
         * built — with what of this compiler's building them met.
         *
         * <p>Nothing as well where the elements of a container above the innermost are not apart as
         * its rules keep them. Leaves apart across the row put apart every container holding some,
         * and two holding none are alike all the same: a grouping this writes that does so is one
         * of the many it is not, which the walk says of every count.
         */
        private Proposals built(int at, Layout layout, Deque<BigDecimal> values, int way) {
            return NestedContainersAddingUp.built(levels, at, layout,
                    (level, filling, innermost) -> {
                        // Counted, the innermost container holds its share of leaves whatever
                        // they are.
                        if (standing == null) {
                            return Witnesses.ofSize(level.view(), innermost.leaves(),
                                    level.held(), reading, Set.of()).map(bare ->
                                            WornNames.under(level.view().wrappers(), bare,
                                                    reading.source()));
                        }
                        List<BigDecimal> mine = new ArrayList<>();
                        for (int i = 0; i < innermost.leaves(); i++) {
                            mine.add(values.removeFirst());
                        }
                        return ContainersAddingUp.filled(mine, level.holding(), level.view(),
                                filling, level.apart(), elements, List.of(), reading);
                    }, way, reading);
        }

        @Override
        public CompositionBudget figure() {
            return CompositionBudget.ELEMENTS_A_TOTAL_IS_SPREAD_OVER;
        }
    }

    /** How the innermost container is written, given the plan for its elements and the leaves its
     *  layout says it holds: whole, under the names its type wears. */
    private interface Leaves {

        Proposals into(Level level, ContainersAddingUp.Filling filling, Layout innermost);
    }

    /**
     * The container of level {@code at} holding what {@code layout} says, its leaves written by
     * {@code leaves}, or nothing where one of its elements cannot be built — with what of this
     * compiler's building them met.
     *
     * <p>Nothing as well where the elements of a container above the innermost are not apart as
     * its rules keep them. Leaves apart across the row put apart every container holding some,
     * and two holding none are alike all the same: a grouping this writes that does so is one
     * of the many it is not, which the walk says of every count.
     */
    private static Proposals built(List<Level> levels, int at, Layout layout, Leaves leaves,
                                   int way, RuleReadingContext reading) {
        Level level = levels.get(at);
        List<ContainersAddingUp.Filling> fillings = level.ways().filled();
        ContainersAddingUp.Filling filling = fillings.get(Math.min(way, fillings.size() - 1));
        if (at == levels.size() - 1) {
            return leaves.into(level, filling, layout);
        }
        List<FixtureTemplate> each = new ArrayList<>();
        List<Layout> within = layout.within();
        CompositionShortfall met = CompositionShortfall.NONE;
        for (int i = 0; i < within.size(); i++) {
            Proposals inner = built(levels, at + 1, within.get(i), leaves, way, reading);
            met = met.and(inner.met());
            Map<TermPath, FixtureTemplate> own = level.apart().besideFor(i, within.size());
            if (own == null) {
                return Proposals.NONE.meeting(met.and(level.apart().met()));
            }
            if (inner.isEmpty()) {
                return Proposals.NONE.meeting(met);
            }
            Map<TermPath, FixtureTemplate> beside = new LinkedHashMap<>(own);
            beside.putAll(filling.beside());
            // The container inside is written whole, under the names its type wears already.
            beside.put(filling.fixed(), inner.values().getFirst());
            Proposals one = PlanComposer.compose(filling.plan().root(),
                    new ValuesCarryingANumber(filling.fixed(), inner.values().getFirst(),
                            Map.of(), beside, filling.narrowed(), reading),
                    reading);
            met = met.and(one.met());
            if (one.isEmpty()) {
                return Proposals.NONE.meeting(met);
            }
            each.add(one.values().getFirst());
        }
        if (!Witnesses.holdApart(each, level.apart().runs())) {
            return Proposals.NONE.meeting(met);
        }
        return Proposals.ofNullable(WornNames.collectionHolding(level.view(), each,
                reading.source())).meeting(met);
    }

    /**
     * What each innermost container of {@code layout} holds, in the order the layout lists them:
     * each value of {@code counted} as many times as it is counted, spread over as many of them as
     * hold room, one to a container before any holds a second, and {@code others} in the room that
     * is left — or null where the copies cannot be placed.
     *
     * <p>Spread, so that a count among every occurrence is a count across the containers and not
     * one inside a single container. Where the containers hold each value once, a container never
     * receives a second copy, so a layout with fewer containers than copies has no sharing out.
     */
    private static List<List<Place>> sharedOut(Layout layout, List<Counted> counted,
                                               List<Place> others, boolean oneEach) {
        List<Integer> room = new ArrayList<>();
        innermost(layout, room);
        List<List<Place>> shares = new ArrayList<>();
        for (int at = 0; at < room.size(); at++) {
            shares.add(new ArrayList<>());
        }
        for (Counted each : counted) {
            int copies = each.often();
            for (int round = 0; copies > 0; round++) {
                boolean placed = false;
                for (int at = 0; at < room.size() && copies > 0; at++) {
                    if (shares.get(at).size() < room.get(at)) {
                        shares.get(at).add(each.value());
                        copies--;
                        placed = true;
                    }
                }
                if (!placed || (oneEach && round == 0 && copies > 0)) {
                    return null;
                }
            }
        }
        Iterator<Place> rest = others.iterator();
        for (int at = 0; at < room.size(); at++) {
            while (shares.get(at).size() < room.get(at)) {
                if (!rest.hasNext()) {
                    return null;
                }
                shares.get(at).add(rest.next());
            }
        }
        return shares;
    }

    /**
     * A value and how often it occurs among the leaves.
     *
     * @param value the value
     * @param often how many leaves hold it
     */
    record Counted(Place value, int often) { }

    /** How many leaves each innermost container of {@code layout} holds, in order. */
    private static void innermost(Layout layout, List<Integer> room) {
        if (layout.within().isEmpty()) {
            room.add(layout.leaves());
            return;
        }
        for (Layout each : layout.within()) {
            innermost(each, room);
        }
    }

    private static TermRealizations.Realization none(Generator.UnresolvedCombination.Reason why) {
        return new TermRealizations.Realization.None(why);
    }
}
