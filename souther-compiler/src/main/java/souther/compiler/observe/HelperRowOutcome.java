package souther.compiler.observe;

import souther.compiler.diag.SourcePos;

import java.util.Objects;

/**
 * How one row about a helper ended.
 *
 * <p>Not a {@link RowOutcome}, which is evidence about a behavior: what its inputs were, which case
 * it answered with, what stood in for what it depends on and what it was seen to go through are what
 * a behavior's adequacy is measured by. A helper has no adequacy, so none of that is here to be read
 * by a measure that would then be counting it. What a row of a helper says is whether the helper
 * answers what the row states, and what was wrong where it does not is the diagnostic's to say.
 *
 * @param at       where the row is written
 * @param helper   the helper the row is about
 * @param identity what the row names itself
 * @param ended    how it ended
 */
public record HelperRowOutcome(SourcePos at, String helper, RowIdentity identity, Ended ended) {

    public HelperRowOutcome {
        Objects.requireNonNull(at, "a row is written somewhere");
        Objects.requireNonNull(helper, "a row is about some helper");
        Objects.requireNonNull(identity, "a row says which it is");
        Objects.requireNonNull(ended, "a row ended some way");
    }

    /**
     * The ways a row about a helper ends.
     *
     * <p>Its own words and not {@link Disposition}. A helper is written with its body, so no row of
     * one waits for a body; and a row of a behavior that was not decided is a reason a measure came
     * short, which a row no measure reads is not.
     */
    public enum Ended {

        /** The helper answered what the row states. */
        HELD,

        /** The helper did not, or the row writes what the helper cannot be applied to. */
        FAILED,

        /** The helper answered, and the row states no answer to hold that to. */
        STATES_NO_ANSWER,

        /** The evaluation did not finish, so the row says nothing about the helper. */
        NOT_DECIDED
    }
}
