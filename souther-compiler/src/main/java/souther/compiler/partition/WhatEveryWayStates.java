package souther.compiler.partition;

import souther.compiler.numeric.WholeNumberRuns;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What a row owes whichever of several ways it takes: what all the ways a row may take state, what
 * follows of the input along each of those, and a decline from any way at all — a condition one way
 * could not take in is one the account cannot say it took in, so it stays.
 *
 * <p><b>A way no row takes says nothing of a row.</b> The others state together what they would
 * without it, whatever stands on it. Whether a way is one is the way's own to say, of every
 * condition on it ({@link WayToTheBorder#along}), and is asked before anything is put together.
 * Where every way is one, so are they together, and the first stands for them with what closes it.
 *
 * <p>A row takes one of the ways, so it is past what follows along that one. What follows is
 * therefore read along each way by itself, among the values of that way ({@link
 * RemaindersOfAnElement#along}), and of a remainder a statement leaves something of, a row leaves
 * what some way does. No value of one way is held to be a value of another, and all the ways are
 * asked together, so which comes first decides nothing but the order things are said in.
 *
 * <p>A statement every way makes, each of an element of its own, is kept of no one element: it is
 * still the run's to check, and what it leaves of the input stands beside it.
 */
final class WhatEveryWayStates {

    private WhatEveryWayStates() {}

    /** What {@code ways}, one or more, share. */
    static List<OnTheWay> of(List<List<OnTheWay>> ways) {
        if (ways.size() == 1) {
            return ways.getFirst();
        }
        List<List<OnTheWay>> taken = ways.stream().filter(way -> !takesNoRow(way)).toList();
        Set<OnTheWay> out = new LinkedHashSet<>(
                statedByAll(taken.isEmpty() ? List.of(ways.getFirst()) : taken));
        for (List<OnTheWay> way : ways) {
            way.stream().filter(OnTheWay.Declined.class::isInstance).forEach(out::add);
        }
        List<OnTheWay> shared = List.copyOf(out);
        // One way alone states what follows along it by its own statements.
        if (taken.size() < 2) {
            return shared;
        }
        List<Map<OnTheWay, RowDemand.OnARemainder>> each =
                taken.stream().map(WhatEveryWayStates::leftAlong).toList();
        if (each.stream().anyMatch(Map::isEmpty)) {
            return shared;
        }
        Map<OnTheWay, RowDemand.OnARemainder> already = leftAlong(shared);
        Map<OnTheWay, RowDemand.OnARemainder> beside = new HashMap<>();
        for (OnTheWay one : shared) {
            OnTheWay statement = ofNoOneElement(one);
            List<RowDemand.OnARemainder> left = each.stream()
                    .map(way -> way.get(statement)).filter(Objects::nonNull).toList();
            // A way that leaves whatever it is by this statement leaves the row so too.
            RowDemand.OnARemainder some = left.size() < each.size() ? null : leftBySomeOf(left);
            if (some != null && !isSaidBy(already.get(statement), some)) {
                beside.put(one, some);
            }
        }
        return RemaindersOfAnElement.beside(shared, beside);
    }

    /** Whether {@code way} is shown to be one no row takes. */
    private static boolean takesNoRow(List<OnTheWay> way) {
        return new WayToTheBorder(way).along()
                instanceof OneOfEach.Walked.Closed<OnTheWay, Reachability>;
    }

    /** The conditions every one of {@code ways} states, in the order of the first. */
    private static List<OnTheWay> statedByAll(List<List<OnTheWay>> ways) {
        Set<OnTheWay> kept = inAll(ways, Function.identity());
        Set<OnTheWay> stated = inAll(ways, WhatEveryWayStates::ofNoOneElement);
        kept.forEach(one -> stated.remove(ofNoOneElement(one)));
        List<OnTheWay> out = new ArrayList<>();
        for (OnTheWay one : ways.getFirst()) {
            if (kept.contains(one)) {
                out.add(one);
            } else if (stated.contains(ofNoOneElement(one))) {
                out.add(ofNoOneElement(one));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** What one or another of {@code each}, one or more, leaves, or null where they are of
     *  remainders not read as one. */
    private static RowDemand.OnARemainder leftBySomeOf(List<RowDemand.OnARemainder> each) {
        RowDemand.OnARemainder first = each.getFirst();
        WholeNumberRuns leaves = WholeNumberRuns.NONE;
        Set<OnTheWay.TakenIn> from = new LinkedHashSet<>();
        for (RowDemand.OnARemainder left : each) {
            WholeNumberRuns there = ARemainderMoved.leftOf(first, left).orElse(null);
            if (there == null) {
                return null;
            }
            leaves = leaves.or(there);
            from.addAll(left.from());
        }
        return new RowDemand.OnARemainder(first.remainder(), leaves, List.copyOf(from));
    }

    /** Whether {@code already} leaves nothing that {@code some} does not. */
    private static boolean isSaidBy(RowDemand.OnARemainder already, RowDemand.OnARemainder some) {
        return already != null && ARemainderMoved.leftOf(some, already)
                .filter(there -> there.and(some.leaves()).equals(there)).isPresent();
    }

    /** What each statement of {@code way} leaves of the input's remainders, by the statement of no
     *  one element: where the way makes it of several, what it leaves by all of them. */
    private static Map<OnTheWay, RowDemand.OnARemainder> leftAlong(List<OnTheWay> way) {
        Map<OnTheWay, LeftByAll> gathered = new LinkedHashMap<>();
        RemaindersOfAnElement.along(way).forEach((statement, left) -> gathered
                .computeIfAbsent(ofNoOneElement(statement), _ -> new LeftByAll(left)).and(left));
        Map<OnTheWay, RowDemand.OnARemainder> out = new HashMap<>();
        gathered.forEach((statement, all) -> {
            // None is no condition on the input, and the way that says so is one no row takes.
            if (!all.leaves.isNone()) {
                out.put(statement, all.made());
            }
        });
        return Collections.unmodifiableMap(out);
    }

    /** What several that follow from one statement leave together, as they are gathered: what
     *  proves it is written out once, when all of them are. */
    private static final class LeftByAll {

        private final RowDemand.OnARemainder first;
        private final Set<OnTheWay.TakenIn> from;
        private WholeNumberRuns leaves;

        LeftByAll(RowDemand.OnARemainder first) {
            this.first = first;
            this.from = new LinkedHashSet<>(first.from());
            this.leaves = first.leaves();
        }

        /** With {@code more}, where it is of the same remainder and leaves fewer: one that does
         *  not adds nothing, and proves nothing said here. */
        void and(RowDemand.OnARemainder more) {
            WholeNumberRuns both = ARemainderMoved.leftOf(first, more).map(leaves::and)
                    .orElse(leaves);
            if (!both.equals(leaves)) {
                leaves = both;
                from.addAll(more.from());
            }
        }

        RowDemand.OnARemainder made() {
            return new RowDemand.OnARemainder(first.remainder(), leaves, List.copyOf(from));
        }
    }

    /** What is among the conditions of every one of {@code ways}, each as {@code as} has it. */
    private static Set<OnTheWay> inAll(List<List<OnTheWay>> ways,
                                       Function<OnTheWay, OnTheWay> as) {
        List<Set<OnTheWay>> each = new ArrayList<>();
        ways.forEach(way -> each.add(way.stream().map(as)
                .collect(Collectors.toCollection(HashSet::new))));
        Set<OnTheWay> out = each.getFirst();
        each.forEach(out::retainAll);
        return out;
    }

    private static OnTheWay ofNoOneElement(OnTheWay entry) {
        return entry instanceof OnTheWay.TakenIn stated ? stated.ofNoOneElement() : entry;
    }
}
