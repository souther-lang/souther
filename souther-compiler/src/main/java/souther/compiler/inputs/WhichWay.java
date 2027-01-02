package souther.compiler.inputs;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Which of some ways a run goes, by its answer to one question.
 *
 * <p>An answer is on one way at most, so this is a way for each answer that is named and one way
 * for all the rest. What two of these tell apart together is then told an answer at a time
 * ({@link #and}), and not by trying each way of the one with each of the other.
 */
final class WhichWay {

    /** Where no way is: no run gives the answer. */
    private static final int NONE = -1;

    private final WhatDecides<?> what;
    private final Map<Object, Integer> named;
    private final int rest;
    /** The ways some answer is on, which is what this is: how they are numbered is not. */
    private final Set<HowItCameOut<?>> ways;

    private WhichWay(WhatDecides<?> what, Map<Object, Integer> named, int rest,
                     Set<HowItCameOut<?>> ways) {
        this.what = what;
        this.named = named;
        this.rest = rest;
        this.ways = ways;
    }

    /** The ways {@code each} are, numbered as they stand there, or null where an answer is on two
     *  of them. */
    static WhichWay of(WhatDecides<?> what, List<HowItCameOut<?>> each) {
        Map<Object, Integer> named = new HashMap<>();
        int rest = NONE;
        for (int way = 0; way < each.size(); way++) {
            HowItCameOut<?> how = each.get(way);
            if (!how.among()) {
                if (rest != NONE) {
                    return null;
                }
                rest = way;
                continue;
            }
            for (Object answer : how.outcomes()) {
                if (named.put(answer, way) != null) {
                    return null;
                }
            }
        }
        // The rest are the answers no other way names.
        return (rest != NONE && !each.get(rest).outcomes().equals(named.keySet())) ? null
                : new WhichWay(what, named, rest, each.stream().filter(how -> !how.isNone())
                        .collect(Collectors.toUnmodifiableSet()));
    }

    /** The question. */
    WhatDecides<?> what() {
        return what;
    }

    /** How many ways some answer is on. */
    long many() {
        return ways.size();
    }

    private int of(Object answer) {
        return named.getOrDefault(answer, rest);
    }

    /** The ways of an answer that came out as {@code how} says. */
    BitSet met(HowItCameOut<?> how) {
        BitSet met = new BitSet();
        Stream<?> answers = how.among() ? how.outcomes().stream() : named.keySet().stream()
                .filter(answer -> !how.outcomes().contains(answer));
        answers.mapToInt(this::of).filter(way -> way != NONE).forEach(met::set);
        if (!how.among() && rest != NONE) {
            met.set(rest);
        }
        return met;
    }

    /** The ways of this and of {@code other}, which asks the same, as they come out together. */
    WhichWay and(WhichWay other) {
        Set<Object> answers = new HashSet<>(named.keySet());
        answers.addAll(other.named.keySet());
        Map<List<Integer>, Set<Object>> together = new HashMap<>();
        for (Object answer : answers) {
            List<Integer> on = List.of(of(answer), other.of(answer));
            if (!on.contains(NONE)) {
                together.computeIfAbsent(on, _ -> new HashSet<>()).add(answer);
            }
        }
        List<HowItCameOut<?>> ways = new ArrayList<>();
        together.values().forEach(each -> ways.add(HowItCameOut.oneOf(each)));
        if (rest != NONE && other.rest != NONE) {
            ways.add(HowItCameOut.noneOf(answers));
        }
        return of(what, ways);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WhichWay that && what.equals(that.what) && ways.equals(that.ways);
    }

    @Override
    public int hashCode() {
        return Objects.hash(what, ways);
    }
}
