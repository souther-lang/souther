package souther.compiler.inputs;

import souther.compiler.hash.ValueHash;

import java.util.ArrayList;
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
 *
 * <p>The ways stand in no order: this is how the answers are told apart, and not the arms of the
 * choice that tells them so, which are that choice's to number ({@link RunsWhere.OfEachArm}).
 */
final class WhichWay {

    private final WhatDecides<?> what;
    /** The ways some answer is on. */
    private final Set<HowItCameOut<?>> ways;
    /** The way each answer that is named is on. */
    private final Map<Object, HowItCameOut<?>> named;
    /** The way every other is on; null where no run gives another. */
    private final HowItCameOut<?> rest;
    private final int hash;

    private WhichWay(WhatDecides<?> what, Set<HowItCameOut<?>> ways,
                     Map<Object, HowItCameOut<?>> named, HowItCameOut<?> rest) {
        this.what = what;
        this.ways = ways;
        this.named = named;
        this.rest = rest;
        this.hash = ValueHash.ofItsParts(WhichWay.class, what.hashCode(), ways.hashCode());
    }

    /** The ways {@code each} are, those no answer is on left out, or null where an answer is on two
     *  of them. */
    static WhichWay of(WhatDecides<?> what, List<HowItCameOut<?>> each) {
        Map<Object, HowItCameOut<?>> named = new HashMap<>();
        HowItCameOut<?> rest = null;
        for (HowItCameOut<?> way : each) {
            if (!way.among()) {
                if (rest != null) {
                    return null;
                }
                rest = way;
                continue;
            }
            for (Object answer : way.outcomes()) {
                if (named.put(answer, way) != null) {
                    return null;
                }
            }
        }
        // The rest are the answers no other way names.
        return (rest != null && !rest.outcomes().equals(named.keySet())) ? null
                : new WhichWay(what, each.stream().filter(way -> !way.isNone())
                        .collect(Collectors.toUnmodifiableSet()), named, rest);
    }

    /** The two ways a truth comes out. */
    static WhichWay ofATruth(WhatDecides.WhetherItHolds what) {
        return of(what, List.of(HowItCameOut.as(true), HowItCameOut.as(false)));
    }

    /** The ways some answer is on, which are all there are. */
    Set<HowItCameOut<?>> ways() {
        return ways;
    }

    /** The question. */
    WhatDecides<?> what() {
        return what;
    }

    /** How many ways some answer is on. */
    long many() {
        return ways.size();
    }

    /** The way {@code answer} is on, or null where no run gives it. */
    private HowItCameOut<?> of(Object answer) {
        return named.getOrDefault(answer, rest);
    }

    /** The ways of an answer that came out as {@code how} says. */
    Set<HowItCameOut<?>> met(HowItCameOut<?> how) {
        Stream<?> answers = how.among() ? how.outcomes().stream() : named.keySet().stream()
                .filter(answer -> !how.outcomes().contains(answer));
        return Stream.concat(answers.map(this::of), Stream.ofNullable(how.among() ? null : rest))
                .filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * The ways of this and of {@code other}, which asks the same, as they come out together.
     *
     * <p>That is of the two alone, whichever way of either a reader is on, so it is asked of the
     * reading of the input and worked out once there.
     */
    WhichWay and(WhichWay other, InputReading read) {
        return equals(other) ? this : read.settled(Both.ASKED, new Both(Set.of(this, other)));
    }

    /** Two of these by one question, which are asked how they come out together: the same
     *  whichever of them a reader met first. */
    private record Both(Set<WhichWay> two) {

        private static final ReadingQuestion<Both, WhichWay> ASKED = new ReadingQuestion<>(
                (both, _) -> both.two.stream().reduce(WhichWay::together).orElseThrow());
    }

    /** {@link #and}, worked out. */
    WhichWay together(WhichWay other) {
        Set<Object> answers = new HashSet<>(named.keySet());
        answers.addAll(other.named.keySet());
        Map<List<HowItCameOut<?>>, Set<Object>> together = new HashMap<>();
        for (Object answer : answers) {
            HowItCameOut<?> here = of(answer);
            HowItCameOut<?> there = other.of(answer);
            if (here != null && there != null) {
                together.computeIfAbsent(List.of(here, there), _ -> new HashSet<>()).add(answer);
            }
        }
        List<HowItCameOut<?>> both = new ArrayList<>();
        together.values().forEach(each -> both.add(HowItCameOut.oneOf(each)));
        if (rest != null && other.rest != null) {
            both.add(HowItCameOut.noneOf(answers));
        }
        return of(what, both);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof WhichWay that && hash == that.hash
                && what.equals(that.what) && ways.equals(that.ways));
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
