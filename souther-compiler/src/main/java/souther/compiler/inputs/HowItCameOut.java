package souther.compiler.inputs;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * What is settled of a value on some runs: that what it comes out as is one of some outcomes, or
 * none of them.
 *
 * <p>The outcomes are the value's own — a truth is one of two, a value of a sum is of a case, an
 * attempt builds a value or departs by a clause — and nothing about which arm of which choice
 * asked. So a choice that names its arms in another order, or fewer of them, is asked the same
 * thing: whether what its arm is taken on can be, given what is settled.
 *
 * @param outcomes the outcomes named
 * @param among    whether it is one of them, and not none of them
 */
record HowItCameOut(Set<Object> outcomes, boolean among) {

    HowItCameOut {
        Objects.requireNonNull(outcomes, "something is settled of some outcomes");
        outcomes = Set.copyOf(outcomes);
    }

    static HowItCameOut as(Object outcome) {
        return new HowItCameOut(Set.of(outcome), true);
    }

    static HowItCameOut oneOf(Collection<?> outcomes) {
        return new HowItCameOut(new HashSet<>(outcomes), true);
    }

    static HowItCameOut noneOf(Collection<?> outcomes) {
        return new HowItCameOut(new HashSet<>(outcomes), false);
    }

    /** What is settled where both are. */
    HowItCameOut and(HowItCameOut other) {
        if (!among && other.among) {
            return other.and(this);
        }
        Set<Object> both = new HashSet<>(outcomes);
        if (!among) {
            both.addAll(other.outcomes);
        } else if (other.among) {
            both.retainAll(other.outcomes);
        } else {
            both.removeAll(other.outcomes);
        }
        return new HowItCameOut(both, among);
    }

    /** Whether nothing comes out so. */
    boolean isNone() {
        return among && outcomes.isEmpty();
    }
}
