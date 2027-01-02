package souther.compiler.inputs;

import souther.compiler.hash.ValueHash;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * What is settled of the answer to a question on some runs ({@link WhatDecides}): that it is one of
 * some outcomes, or none of them.
 *
 * <p>The outcomes are the question's own — a truth is one of two, a value of a sum is of a case, an
 * attempt builds a value or is refused by a clause — and nothing about which arm of which choice
 * asked. So a choice that names its arms in another order, or fewer of them, is asked the same
 * thing.
 *
 * @param <O> what an answer to the question is
 */
final class HowItCameOut<O> {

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
    Set<O> outcomes() {
        return outcomes;
    }

    /** Whether it is one of them, and not none of them. */
    boolean among() {
        return among;
    }

    static <O> HowItCameOut<O> as(O outcome) {
        return new HowItCameOut<>(Set.of(outcome), true);
    }

    static <O> HowItCameOut<O> oneOf(Collection<O> outcomes) {
        return new HowItCameOut<>(Set.copyOf(outcomes), true);
    }

    static <O> HowItCameOut<O> noneOf(Collection<O> outcomes) {
        return new HowItCameOut<>(Set.copyOf(outcomes), false);
    }

    /** What is settled where both are. */
    HowItCameOut<O> and(HowItCameOut<O> other) {
        if (!among && other.among) {
            return other.and(this);
        }
        Set<O> both = new HashSet<>(outcomes);
        if (!among) {
            both.addAll(other.outcomes);
        } else if (other.among) {
            both.retainAll(other.outcomes);
        } else {
            both.removeAll(other.outcomes);
        }
        return new HowItCameOut<>(Set.copyOf(both), among);
    }

    /** Whether nothing comes out so. */
    boolean isNone() {
        return among && outcomes.isEmpty();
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
