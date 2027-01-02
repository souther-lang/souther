package souther.compiler.inputs;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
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
 * @param <O>      what an answer to the question is
 * @param outcomes the outcomes named
 * @param among    whether it is one of them, and not none of them
 */
record HowItCameOut<O>(Set<O> outcomes, boolean among) {

    HowItCameOut {
        Objects.requireNonNull(outcomes, "something is settled of some outcomes");
        outcomes = Set.copyOf(outcomes);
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
        return new HowItCameOut<>(both, among);
    }

    /** Whether nothing comes out so. */
    boolean isNone() {
        return among && outcomes.isEmpty();
    }
}
