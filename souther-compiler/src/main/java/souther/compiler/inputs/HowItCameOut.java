package souther.compiler.inputs;

import souther.compiler.hash.ValueHash;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What is settled of the answer to a question: that it is one of some outcomes, or none of them.
 *
 * <p>Taking an arm settles it of the runs that do ({@link WhatDecides}), and a statement settles it
 * of the rows it holds of. Either way what is settled is which answers are left, so putting two
 * together is one thing wherever they came from.
 *
 * <p>The outcomes are the question's own — a truth is one of two, a value of a sum is of a case, an
 * attempt builds a value or is refused by a clause — and nothing about which arm of which choice
 * asked. So a choice that names its arms in another order, or fewer of them, is asked the same
 * thing.
 *
 * @param <O> what an answer to the question is
 */
public final class HowItCameOut<O> {

    private final Set<O> outcomes;
    private final boolean among;
    /** {@link #hashCode}, which reaches every outcome, worked out the first time it is asked: one
     *  of these is what an answer is filed under and is asked for it once for each answer. Nought
     *  where it is not worked out. */
    private int hash;

    private HowItCameOut(Set<O> outcomes, boolean among) {
        this.outcomes = outcomes;
        this.among = among;
    }

    /** The outcomes named. */
    public Set<O> outcomes() {
        return outcomes;
    }

    /** Whether it is one of them, and not none of them. */
    public boolean among() {
        return among;
    }

    public static <O> HowItCameOut<O> as(O outcome) {
        return new HowItCameOut<>(Set.of(outcome), true);
    }

    public static <O> HowItCameOut<O> oneOf(Collection<O> outcomes) {
        return new HowItCameOut<>(Set.copyOf(outcomes), true);
    }

    public static <O> HowItCameOut<O> noneOf(Collection<O> outcomes) {
        return new HowItCameOut<>(Set.copyOf(outcomes), false);
    }

    /**
     * What is settled where both are.
     *
     * <p>An answer both leave is one of the fewer either names, so those are gone through and no
     * others; and where they are all left, what is settled is what was.
     */
    public HowItCameOut<O> and(HowItCameOut<O> other) {
        if (!among && !other.among) {
            return noneOf(Stream.concat(outcomes.stream(), other.outcomes.stream())
                    .collect(Collectors.toSet()));
        }
        if (!among || (other.among && outcomes.size() > other.outcomes.size())) {
            return other.and(this);
        }
        List<O> left = outcomes.stream()
                .filter(answer -> other.outcomes.contains(answer) == other.among).toList();
        return left.size() == outcomes.size() ? this : oneOf(left);
    }

    /** What is settled where either is: what is ruled out is what both rule out. */
    public HowItCameOut<O> or(HowItCameOut<O> other) {
        return not().and(other.not()).not();
    }

    /** What is settled where this is not so. */
    HowItCameOut<O> not() {
        return new HowItCameOut<>(outcomes, !among);
    }

    /** Whether nothing comes out so. */
    public boolean isNone() {
        return among && outcomes.isEmpty();
    }

    /** Whether nothing is settled: it may come out any way. */
    public boolean isAny() {
        return !among && outcomes.isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof HowItCameOut<?> that && among == that.among
                && outcomes.equals(that.outcomes));
    }

    @Override
    public int hashCode() {
        int had = hash;
        if (had == 0) {
            had = ValueHash.ofItsParts(HowItCameOut.class, outcomes.hashCode(),
                    Boolean.hashCode(among));
            hash = had;
        }
        return had;
    }

    @Override
    public String toString() {
        return (among ? "one of " : "none of ") + outcomes;
    }
}
