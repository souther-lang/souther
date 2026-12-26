package souther.compiler.examples;

import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.evaluate.GeneratedCodeEnding;

import java.lang.reflect.InvocationTargetException;

/**
 * Whose classes a live value is of, which decides what it means when reading one of its members
 * fails.
 *
 * <p>A value a row reads may be one this compile built or one a supplied implementation answered.
 * The first is of classes this compile generated, so a link failure in one of its accessors is this
 * compiler's output failing. The second is of another build's classes, and the same failure is what
 * that build's own dependencies came to. Nothing in the failure says which; the value's class does,
 * through the loader that defined it. That a value exists says nothing about it, since the JVM
 * resolves what an accessor's body names when the body runs, not when the class is linked.
 */
final class ValueOwnership {

    private final ClassLoader own;

    /** @param own the loader this compile's generated classes are defined by */
    ValueOwnership(ClassLoader own) {
        this.own = own;
    }

    /** A reader of values none of whose classes this compile generated. */
    static ValueOwnership none() {
        return new ValueOwnership(null);
    }

    /**
     * What {@code member} reads of {@code live}.
     *
     * <p>The one way generated code is called where whose it is turns on the value. Code known to be
     * this compile's own is called through {@link InvocationFailure#calling}.
     *
     * <p>What it ends with that is about neither the value nor its classes is raised ({@link
     * EvaluationContext#passOn}). And in a value of this compile's own classes so is a member that is
     * not there or cannot be called, and one that ended with anything a program cannot end with.
     *
     * @throws NotRead where all the failure says is that this member of this value cannot be read
     */
    Object read(Object live, InvocationFailure.Call member) throws NotRead {
        try {
            return member.make();
        } catch (ReflectiveOperationException | RuntimeException | Error failure) {
            EvaluationContext.passOn(failure);
            if (own != null && live.getClass().getClassLoader() == own) {
                GeneratedCodeEnding.rejectDefect(failure);
            }
            throw new NotRead((failure instanceof InvocationTargetException call
                    && call.getCause() != null) ? call.getCause() : failure);
        }
    }

    /** A member of a value could not be read. Its cause is why: that the member is not there, or
     *  what it ended with. */
    static final class NotRead extends Exception {

        private static final long serialVersionUID = 1L;

        private NotRead(Throwable why) {
            super(why);
        }
    }
}
