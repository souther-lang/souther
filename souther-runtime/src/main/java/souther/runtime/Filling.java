package souther.runtime;

/**
 * What a {@code List}, a {@code Map} or a {@code Set} is being filled as, and so what a run ends for
 * where it holds the most it can and is given one more.
 *
 * <p>A collection finds that it is full and cannot know what that means. Filled as the answer of an
 * operation, it is an answer with no place; filled with what a host handed over, it is a value that
 * is none of its type (spec §a-value-java-hands-over-is-let-in-as-its-type). So whoever makes a
 * builder says which, and a builder has no default to take where nobody did.
 */
final class Filling {

    /** With what an operation of the language answers, or a form it is defined as. */
    static final Filling AN_ANSWER =
            new Filling(Capacity.MOST_ELEMENTS, ViolationReason.REQUIRED_FORM_HAS_NO_PLACE);

    private final long most;
    private final ViolationReason past;

    private Filling(long most, ViolationReason past) {
        this.most = most;
        this.past = past;
    }

    /** With what a host handed over, as a collection of {@code most} elements at most:
     *  {@link Capacity#MOST_ELEMENTS}, but for a test that cannot build one that full. */
    static Filling whatAHostHandedOver(long most) {
        return new Filling(most, ViolationReason.NOT_ADMITTED);
    }

    /** Whether a collection already {@code size} long has no place for one more. */
    boolean isFull(int size) {
        return size >= most;
    }

    /** Aborts where a {@code container} already {@code size} long is given one more. */
    void oneMore(int size, String container) {
        if (isFull(size)) {
            throw new ConstraintViolation(past,
                    "a " + container + " holds at most " + most + " elements");
        }
    }
}
