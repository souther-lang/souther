package souther.compiler.partition;

import souther.compiler.numeric.WholeNumberRuns;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What a row owes whichever of several ways it takes: what all of them state, what follows of the
 * input along each, and a decline from any — a condition one way could not take in is one the
 * account cannot say it took in, so it stays.
 *
 * <p>A row takes one of the ways, so it is past what follows along that one. What follows is
 * therefore read along each way by itself, among the values of that way ({@link
 * RemaindersOfAnElement#along}), and of a remainder a statement leaves something of, a row leaves
 * what some way does. No value of one way is held to be a value of another, and all the ways are
 * asked together, so which comes first decides nothing but the order things are said in.
 *
 * <p>A statement every way makes, each of an element of its own, is kept of no one element: it is
 * still the run's to check, and what it leaves of the input stands beside it. A way whose own
 * statements no run passes all of takes no row, and leaves nothing; where every way is one, what
 * proves it of the first is kept.
 */
final class WhatEveryWayStates {

    private WhatEveryWayStates() {}

    /** What {@code ways}, one or more, share. */
    static List<OnTheWay> of(List<List<OnTheWay>> ways) {
        List<OnTheWay> first = ways.getFirst();
        if (ways.size() == 1) {
            return first;
        }
        List<Leaves> each = ways.stream().map(Leaves::along).toList();
        List<Leaves> taken = each.stream().filter(way -> way.closedBy().isEmpty()).toList();
        Set<OnTheWay> kept = inAll(ways, Function.identity());
        if (taken.isEmpty()) {
            kept.addAll(each.getFirst().closedBy());
        }
        Set<OnTheWay> stated = inAll(ways, WhatEveryWayStates::ofNoOneElement);
        kept.forEach(one -> stated.remove(ofNoOneElement(one)));
        Set<OnTheWay> out = new LinkedHashSet<>();
        for (OnTheWay one : first) {
            if (kept.contains(one)) {
                out.add(one);
            } else if (stated.contains(ofNoOneElement(one))) {
                out.add(ofNoOneElement(one));
            }
        }
        for (List<OnTheWay> way : ways) {
            way.stream().filter(OnTheWay.Declined.class::isInstance).forEach(out::add);
        }
        List<OnTheWay> shared = List.copyOf(out);
        if (taken.isEmpty() || taken.stream().anyMatch(way -> way.of().isEmpty())) {
            return shared;
        }
        Leaves already = Leaves.along(shared);
        Map<OnTheWay, RowDemand.OnARemainder> beside = new HashMap<>();
        for (OnTheWay one : shared) {
            OnTheWay statement = ofNoOneElement(one);
            List<RowDemand.OnARemainder> left = taken.stream()
                    .map(way -> way.of().get(statement)).filter(Objects::nonNull).toList();
            // A way that leaves whatever it is by this statement leaves the row so too.
            RowDemand.OnARemainder some = left.size() < taken.size() ? null : leftBySomeOf(left);
            if (some != null && !isSaidBy(already.of().get(statement), some)) {
                beside.put(one, some);
            }
        }
        return RemaindersOfAnElement.beside(shared, beside);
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

    /**
     * What the statements of one way leave of the input's remainders.
     *
     * @param of       what each leaves, by the statement of no one element: where the way makes
     *                 it of several, what it leaves by all of them
     * @param closedBy the statements no run passes all of, or none
     */
    private record Leaves(Map<OnTheWay, RowDemand.OnARemainder> of,
                          List<OnTheWay.TakenIn> closedBy) {

        static Leaves along(List<OnTheWay> way) {
            RemaindersOfAnElement.Along along = RemaindersOfAnElement.along(way);
            if (!along.closedBy().isEmpty()) {
                return new Leaves(Map.of(), along.closedBy());
            }
            Map<OnTheWay, RowDemand.OnARemainder> of = new HashMap<>();
            for (Map.Entry<OnTheWay, RowDemand.OnARemainder> each : along.follows().entrySet()) {
                OnTheWay statement = ofNoOneElement(each.getKey());
                RowDemand.OnARemainder left = each.getValue();
                RowDemand.OnARemainder before = of.putIfAbsent(statement, left);
                if (before == null || !(ARemainderMoved.leftOf(before, left).orElse(null)
                        instanceof WholeNumberRuns there)) {
                    continue;
                }
                WholeNumberRuns both = before.leaves().and(there);
                // One that leaves no fewer adds nothing, and proves nothing said here.
                if (both.equals(before.leaves())) {
                    continue;
                }
                Set<OnTheWay.TakenIn> from = new LinkedHashSet<>(before.from());
                from.addAll(left.from());
                if (both.isNone()) {
                    return new Leaves(Map.of(), List.copyOf(from));
                }
                of.put(statement, new RowDemand.OnARemainder(before.remainder(), both,
                        List.copyOf(from)));
            }
            return new Leaves(of, List.of());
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
