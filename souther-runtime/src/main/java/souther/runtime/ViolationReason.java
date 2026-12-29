package souther.runtime;

/**
 * Why a {@link ConstraintViolation} ended a run. The class says only that one ended, so every
 * violation is made with one of these, and a reader that has to tell two ends apart asks for it
 * ({@link ConstraintViolation#reason}) and never reads the message, which is written for a person.
 *
 * <p>It is what the run met, not what it might have: which reasons a program can end for is the
 * compiler's to say, and says nothing about which of them one run ended for.
 *
 * <p>Each names the rule of the language the run could not keep, and letting a host's value in is a
 * rule beside those of the operations. Whose it is to correct follows from which rule it was and is
 * not said apart. So the reason is given by the operation or the crossing that has the rule, and
 * never by a part the two share: a collection found full or a text found too long is a fact, and
 * means one thing as an answer and another as what a host handed over ({@link Filling},
 * {@link TextAdmission}).
 */
public enum ViolationReason {

    /** A construction did not keep a clause of its type's {@code invariant} (spec
     *  §invariant-abort). */
    INVARIANT_NOT_HELD,

    /** An answer did not keep its behavior's {@code ensures} (spec §violation-destination). */
    ENSURES_NOT_HELD,

    /** An operation defined to abort on a zero divisor met one (spec §stdlib-int,
     *  §stdlib-rational). */
    DIVISION_BY_ZERO,

    /** An answer, or a form its operation is defined as, has no place in its type (spec
     *  §an-operation-refuses-only-what-its-own-answer-has-no-place-for). */
    REQUIRED_FORM_HAS_NO_PLACE,

    /** The bounds an operation was given name nothing (spec §stdlib-string). */
    INVALID_BOUNDS,

    /**
     * A value a host handed over is no value of the type it was handed over as (spec
     * §a-value-java-hands-over-is-let-in-as-its-type): an argument it called with, or what a
     * behavior it supplies answered in the middle of a run. The one reason here that is the host's
     * to correct and not the model's.
     */
    NOT_ADMITTED;

    /** The reason a broken constraint ends a run for: which of the two the model stated. */
    static ViolationReason of(ConstraintFailure broken) {
        return switch (broken) {
            case InvariantFailure _ -> INVARIANT_NOT_HELD;
            case EnsuresFailure _ -> ENSURES_NOT_HELD;
        };
    }
}
