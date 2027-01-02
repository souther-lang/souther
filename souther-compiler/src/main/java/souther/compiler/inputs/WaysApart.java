package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * How many ways one condition has been split into on the way down to where it is being read.
 *
 * <p>What a reading comes to turns on the values it reads and on what is settled of them, and is
 * the same however many ways led to it. So this is no part of an {@link InputReads}: whoever
 * splits the condition holds it for as long as it reads one of the ways, and a value read again
 * in less than all that is settled there is read on no fewer ways for it.
 *
 * @param others how many ways everything that is no choice splits it into
 * @param splits what the choices it is split by tell apart, each asking nothing another asks
 */
public record WaysApart(long others, Set<Split> splits) {

    /** Not split by anything. */
    public static final WaysApart ONE = new WaysApart(1, Set.of());

    public WaysApart {
        splits = Set.copyOf(splits);
    }

    /** How many ways there are: of the things that ask nothing another asks, each way of one goes
     *  with every way of another. */
    public long many() {
        return splits.stream().mapToLong(each -> each.ways().size())
                .reduce(others, (a, b) -> a * b);
    }

    /** These, each split into {@code more}. */
    public WaysApart into(long more) {
        return new WaysApart(others * more, splits);
    }

    /**
     * These, each split by which arm of {@code choice} a run takes.
     *
     * <p>A choice tells runs apart by what it asks. Beside one that asks something else it makes as
     * many ways of each as it has arms, and beside one asking the same it makes of the two
     * together as many as there are ways for both to come out: a run on an arm of the one is on
     * some arms of the other and not on the rest.
     */
    public WaysApart byTheArmsOf(Denotation choice, Symbols symbols,
                                 DeclarationNewtypes newtypes) {
        List<RunsWhere> arms = RunsWhere.takingEach(choice.value(), choice.at(), symbols, newtypes)
                .each();
        Split all = new Split(Set.copyOf(arms));
        if (all.ways().size() < arms.size()) {
            // Nothing is said that tells two of the arms apart, so nor is which goes with what.
            return into(arms.size());
        }
        Set<Split> apart = new HashSet<>();
        for (Split each : splits) {
            if (Collections.disjoint(each.asked(), RunsWhere.askedOf(arms))) {
                apart.add(each);
            } else {
                all = all.and(each);
            }
        }
        apart.add(all);
        return new WaysApart(others, apart);
    }

    /**
     * What some choices tell apart, as the runs of each way they can come out together.
     *
     * @param ways the runs of each way, no run among two of them
     */
    record Split(Set<RunsWhere> ways) {

        Split {
            ways = Set.copyOf(ways);
        }

        private Set<WhatDecides<?>> asked() {
            return RunsWhere.askedOf(List.copyOf(ways));
        }

        /** The ways the choices of this and of {@code other} come out together on some run. */
        private Split and(Split other) {
            return new Split(ways.stream().flatMap(one -> other.ways.stream().map(one::and))
                    .filter(both -> !both.isNone()).collect(Collectors.toSet()));
        }
    }
}
