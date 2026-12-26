package souther.compiler.observe;

/**
 * What a run was short of, where it ended for want of it.
 *
 * <p>None of these says anything about the model or about a value. The run would have gone on had it
 * been given more, so whatever it was working out is not found out rather than refused. Every reader
 * of such an end has all of them to answer for, which is what holding them as one set is for: a
 * reader that knew of the budget and not of the platform's room read the second as something else.
 */
public enum Shortage {

    /** The counted points the policy allows. */
    STEPS(FailurePhase.STEP_LIMIT),

    /** The depth the policy allows a recursive helper. */
    DEPTH(FailurePhase.DEPTH_LIMIT),

    /** The stack of the thread it ran on, before the depth the policy allows was reached. */
    STACK(FailurePhase.STACK_EXHAUSTED),

    /** The room the platform supplies for an answer it worked out. */
    ROOM(FailurePhase.OUT_OF_ROOM);

    private final FailurePhase phase;

    Shortage(FailurePhase phase) {
        this.phase = phase;
    }

    /** Where a row stopped for want of this says it stopped. */
    public FailurePhase phase() {
        return phase;
    }
}
