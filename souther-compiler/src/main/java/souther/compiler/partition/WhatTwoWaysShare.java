package souther.compiler.partition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a row owes whichever of two ways it takes: what both state, and a decline from either — a
 * condition one way could not take in is one the account cannot say it took in, so it stays.
 *
 * <p>Both stating one thing is not both stating it of one value. Two statements kept are of one
 * element only where each way states the two of one, so the elements spoken of afterwards are the
 * pairs of an element of the one way and an element of the other
 * ({@link OneValue.OfARun#orOnAnotherWay}), each with every statement both make of it. Which way
 * is the first of the two then decides nothing about what is said of an element.
 *
 * <p>A pair both ways say no more of than of another says nothing of its own and is left out, and
 * as many are kept as the two ways speak of elements, the ones most is said of first. So what a
 * line is reached by is no larger than all its ways together, however many are put together.
 */
final class WhatTwoWaysShare {

    private WhatTwoWaysShare() {}

    static List<OnTheWay> of(List<OnTheWay> one, List<OnTheWay> other) {
        Map<OneValue.OfARun, Set<OnTheWay.TakenIn>> elements = elementsOfBoth(one, other);
        Set<OnTheWay.TakenIn> ofElements = new HashSet<>();
        List<OnTheWay> out = new ArrayList<>();
        for (OnTheWay each : one) {
            if (!(each instanceof OnTheWay.TakenIn stated)) {
                if (other.contains(each)) {
                    out.add(each);
                }
            } else if (other.stream().anyMatch(stated::statesAs)) {
                OnTheWay.TakenIn alone = stated.ofNoOneElement();
                if (stated.equals(alone)) {
                    out.add(stated);
                } else if (ofElements.add(alone)) {
                    List<OneValue.OfARun> of = elements.entrySet().stream()
                            .filter(element -> element.getValue().contains(alone))
                            .map(Map.Entry::getKey).toList();
                    of.forEach(element -> out.add(stated.of(element)));
                    if (of.isEmpty()) {
                        out.add(alone);
                    }
                }
            }
        }
        for (List<OnTheWay> way : List.of(one, other)) {
            for (OnTheWay each : way) {
                if (each instanceof OnTheWay.Declined && !out.contains(each)) {
                    out.add(each);
                }
            }
        }
        return List.copyOf(out);
    }

    /** The elements both ways speak of, each with what both state of it. */
    private static Map<OneValue.OfARun, Set<OnTheWay.TakenIn>> elementsOfBoth(
            List<OnTheWay> one, List<OnTheWay> other) {
        Map<OnTheWay.TakenIn, Set<OneValue.OfARun>> mine = elementsByStatement(one);
        Map<OnTheWay.TakenIn, Set<OneValue.OfARun>> theirs = elementsByStatement(other);
        Map<OneValue.OfARun, Set<OnTheWay.TakenIn>> both = new LinkedHashMap<>();
        mine.forEach((stated, of) -> of.forEach(here ->
                theirs.getOrDefault(stated, Set.of()).forEach(there ->
                        both.computeIfAbsent(here.orOnAnotherWay(there),
                                _ -> new LinkedHashSet<>()).add(stated))));
        // A choice both ways hold speaks of an element as it stands, so that one is kept.
        Set<OneValue.OfARun> insideAChoice = new HashSet<>();
        OnTheWay.eachOnce(one.stream().filter(each -> !(each instanceof OnTheWay.TakenIn)
                && other.contains(each)).toList(), each -> {
                    if (RemaindersOfAnElement.elementOf(each) instanceof OneValue.OfARun of) {
                        insideAChoice.add(of);
                    }
                });
        Map<OneValue.OfARun, Set<OnTheWay.TakenIn>> kept = new LinkedHashMap<>();
        both.forEach((element, stated) -> {
            if (insideAChoice.contains(element)) {
                kept.put(element, stated);
            }
        });
        long most = kept.size() + Math.addExact(elementsIn(mine), elementsIn(theirs));
        both.entrySet().stream()
                .sorted(Comparator.comparingInt(each -> -each.getValue().size()))
                .forEach(each -> {
                    if (kept.size() < most && kept.values().stream()
                            .noneMatch(said -> said.containsAll(each.getValue()))) {
                        kept.put(each.getKey(), each.getValue());
                    }
                });
        return Collections.unmodifiableMap(kept);
    }

    private static long elementsIn(Map<OnTheWay.TakenIn, Set<OneValue.OfARun>> byStatement) {
        return byStatement.values().stream().flatMap(Set::stream).distinct().count();
    }

    /** Each statement of an element on top of {@code way}, with the elements it is made of. */
    private static Map<OnTheWay.TakenIn, Set<OneValue.OfARun>> elementsByStatement(
            List<OnTheWay> way) {
        Map<OnTheWay.TakenIn, Set<OneValue.OfARun>> out = new LinkedHashMap<>();
        for (OnTheWay each : way) {
            if (each instanceof OnTheWay.TakenIn stated
                    && RemaindersOfAnElement.elementOf(each) instanceof OneValue.OfARun of) {
                out.computeIfAbsent(stated.ofNoOneElement(), _ -> new LinkedHashSet<>()).add(of);
            }
        }
        return Collections.unmodifiableMap(out);
    }
}
