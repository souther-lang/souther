package souther.compiler.evaluate;

import souther.compiler.observe.Shortage;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * An evaluation ended for want of something, and says of what.
 *
 * <p>The one form that end has. The counted points throw it themselves, which is what makes a budget
 * a stop rather than a request: a worker asked from outside to stop reaches no interrupt point in a
 * pure computation. The stack and the platform's room end the code in the JVM's and the runtime's own
 * words, and {@link EvaluationContext#stopped} reads those as this.
 *
 * <p>Carries no stack trace. It is thrown from points the code passes millions of times and at depths
 * of thousands of frames, and where the evaluation was when it ran short says nothing an author can
 * act on.
 */
public final class RanShort extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /*
     * One of each where there is nothing more to say. Shared safely because they hold nothing about
     * the throw that reached them: the constructor asks for no trace and no suppression.
     */
    @SuppressWarnings("StaticAssignmentOfThrowable")
    static final RanShort OF_STEPS =
            new RanShort(Shortage.STEPS, "the evaluation spent its step budget");
    @SuppressWarnings("StaticAssignmentOfThrowable")
    static final RanShort OF_DEPTH =
            new RanShort(Shortage.DEPTH, "the evaluation reached its recursion depth limit");
    @SuppressWarnings("StaticAssignmentOfThrowable")
    static final RanShort OF_STACK =
            new RanShort(Shortage.STACK, "the evaluation overflowed the stack");

    private final Shortage of;

    private RanShort(Shortage of, String said) {
        super(said, null, false, false);
        this.of = of;
    }

    /** Short of room for what {@code said} says it was working out. */
    static RanShort ofRoom(String said) {
        return new RanShort(Shortage.ROOM, said);
    }

    /** What it was short of. */
    public Shortage of() {
        return of;
    }

    /**
     * What {@code work} answers, or what {@code shortOf} makes of it where it ran short.
     *
     * <p>For work that is held to no deadline, which would say the same of it. Anything else it ends
     * with is thrown as it came: it is not this, so it is not {@code shortOf}'s to answer for.
     */
    public static <T> T answering(Supplier<T> work, Function<RanShort, T> shortOf) {
        try {
            return work.get();
        } catch (RuntimeException | Error ended) {
            if (EvaluationContext.stopped(ended) instanceof RanShort ran) {
                return shortOf.apply(ran);
            }
            throw ended;
        }
    }
}
