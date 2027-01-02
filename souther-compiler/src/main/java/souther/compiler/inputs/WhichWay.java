package souther.compiler.inputs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Which of some ways a run goes, by its answer to one question.
 *
 * <p>An answer is on one way at most, so this is a way for each answer that is named and one way
 * for all the rest. What two of these tell apart together is then told an answer at a time
 * ({@link #and}), and not by trying each way of the one with each of the other.
 *
 * <p>The ways stand in no order: this is how the answers are told apart, and not the arms of the
 * choice that tells them so, which are that choice's to number ({@link RunsWhere.OfEachArm}).
 */
final class WhichWay {

    /** Where no way is: no run gives the answer. */
    private static final int NONE = -1;

    private final WhatDecides<?> what;
    /** The ways some answer is on, numbered for this alone. */
    private final List<HowItCameOut<?>> ways;
    private final Map<Object, Integer> named;
    private final int rest;
    private final int hash;

    private WhichWay(WhatDecides<?> what, List<HowItCameOut<?>> ways, Map<Object, Integer> named,
                     int rest) {
        this.what = what;
        this.ways = ways;
        this.named = named;
        this.rest = rest;
        this.hash = 31 * what.hashCode() + ways.stream().mapToInt(WhichWay::spread).sum();
    }

    /** A hash of {@code way} that, added up, tells two ways of parting the same answers apart: a
     *  set's own is the sum over what it holds, which is one however they are parted. */
    private static int spread(HowItCameOut<?> way) {
        int mixed = way.hashCode() * 0x9E3779B9;
        return mixed ^ (mixed >>> 15);
    }

    /** The ways {@code each} are, those no answer is on left out, or null where an answer is on two
     *  of them. */
    static WhichWay of(WhatDecides<?> what, List<HowItCameOut<?>> each) {
        List<HowItCameOut<?>> ways = each.stream().filter(how -> !how.isNone()).toList();
        Map<Object, Integer> named = new HashMap<>();
        int rest = NONE;
        for (int way = 0; way < ways.size(); way++) {
            HowItCameOut<?> how = ways.get(way);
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
        return (rest != NONE && !ways.get(rest).outcomes().equals(named.keySet())) ? null
                : new WhichWay(what, ways, named, rest);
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
    Set<HowItCameOut<?>> met(HowItCameOut<?> how) {
        Stream<?> answers = how.among() ? how.outcomes().stream() : named.keySet().stream()
                .filter(answer -> !how.outcomes().contains(answer));
        IntStream met = answers.mapToInt(this::of);
        return (how.among() ? met : IntStream.concat(met, IntStream.of(rest)))
                .filter(way -> way != NONE).distinct().mapToObj(ways::get)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * The ways of this and of {@code other}, which asks the same, as they come out together.
     *
     * <p>That is of the two alone, whichever way of either a reader is on, so it is asked of the
     * reading of the input and worked out once there.
     */
    WhichWay and(WhichWay other, InputReading read) {
        return equals(other) ? this : read.settled(Both.ASKED, new Both(this, other));
    }

    /** Two of these by one question, which are asked how they come out together. */
    private record Both(WhichWay one, WhichWay other) {

        private static final ReadingQuestion<Both, WhichWay> ASKED =
                new ReadingQuestion<>((both, _) -> both.one.together(both.other));
    }

    /** {@link #and}, worked out. */
    WhichWay together(WhichWay other) {
        Set<Object> answers = new HashSet<>(named.keySet());
        answers.addAll(other.named.keySet());
        Map<List<Integer>, Set<Object>> together = new HashMap<>();
        for (Object answer : answers) {
            List<Integer> on = List.of(of(answer), other.of(answer));
            if (!on.contains(NONE)) {
                together.computeIfAbsent(on, _ -> new HashSet<>()).add(answer);
            }
        }
        List<HowItCameOut<?>> both = new ArrayList<>();
        together.values().forEach(each -> both.add(HowItCameOut.oneOf(each)));
        if (rest != NONE && other.rest != NONE) {
            both.add(HowItCameOut.noneOf(answers));
        }
        return of(what, both);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof WhichWay that && hash == that.hash
                && what.equals(that.what) && Set.copyOf(ways).equals(Set.copyOf(that.ways)));
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
