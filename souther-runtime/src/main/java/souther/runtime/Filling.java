package souther.runtime;

/**
 * What a {@code List}, a {@code Map} or a {@code Set} is being filled as, and so what a run ends for
 * where it holds the most it can and is given one more.
 *
 * <p>A collection finds that it is full and cannot know what that means. Filled as the answer of an
 * operation, it is an answer with no place; filled with what a host handed over, it is a value that
 * is none of its type (spec §a-value-java-hands-over-is-let-in-as-its-type). So whoever makes a
 * builder says which, and a builder has no default to take where nobody did.
 *
 * <p>The collection asks for the whole of itself, before anything of it is changed. A part it is
 * made of takes one more without asking: a part that asked would end the run for a rule that is
 * about the whole, and for a reason that is the part's.
 */
enum Filling {

    /** With what an operation of the language answers, or a form it is defined as. */
    AN_ANSWER(ViolationReason.REQUIRED_FORM_HAS_NO_PLACE),

    /** With what a host handed over, as it is let in. */
    WHAT_A_HOST_HANDED_OVER(ViolationReason.NOT_ADMITTED);

    private final ViolationReason past;

    Filling(ViolationReason past) {
        this.past = past;
    }

    /** Whether a collection already {@code size} long has no place for one more. */
    static boolean isFull(int size) {
        return size >= Capacity.MOST_ELEMENTS;
    }

    /** What ends the run where a {@code container} that is full is given one more. */
    ConstraintViolation noPlace(String container) {
        return new ConstraintViolation(past,
                "a " + container + " holds at most " + Capacity.MOST_ELEMENTS + " elements");
    }

    /** Aborts where a {@code container} already {@code size} long is given one more. */
    void oneMore(int size, String container) {
        if (isFull(size)) {
            throw noPlace(container);
        }
    }
}
