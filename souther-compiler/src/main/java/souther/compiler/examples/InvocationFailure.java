package souther.compiler.examples;

import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.evaluate.GeneratedCodeEnding;
import souther.compiler.generated.GeneratedLinkage;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;

import java.lang.reflect.InvocationTargetException;

/**
 * What applied code ended with, carried out of the invocation that made it.
 *
 * <p>Transport, and one promise about what is carried: it is something the code itself ended with.
 * That a run was stopped or came up short, and that this compiler's output is wrong, are raised here
 * instead ({@link EvaluationContext#passOn}), so no reader of one has to ask whether it is holding
 * either. What the end means — which of the things a row does was being done, whether the row can go
 * on — is answered where the row is evaluated, which is what holds the phase it was in and the
 * position it was at.
 *
 * <p>Named for the transport rather than for any of its readings on purpose. A wrapper called a
 * fixture failure or a helper failure would be the reflection that made it deciding what the row is
 * told: the same failure raised through the method a row operand is emitted as and through the method
 * a helper is emitted as arrives here the one way, and the caller assigns the meaning.
 *
 * <p>Not everything a reflective call can end with is one of these. A class that will not load, a
 * method that is not there and an access that is refused are the code not having been reached: this
 * compiler failing at its own output, and for an implementation supplied from outside an
 * {@link ImplementationNotReached}.
 *
 * <p>Public because what applies a behavior is given to a run ({@link Answerer}), and an answerer
 * outside this package carries what it applied out the same way.
 */
public final class InvocationFailure extends RuntimeException implements GeneratedLinkage.Attributed {

    private static final long serialVersionUID = 1L;

    /**
     * Carries {@code cause} out as it stands. Whose code ended with it is not decided here, because
     * what is applied may be supplied from outside, and a link failure of a supplied implementation
     * is that implementation failing. Code of this compile is called through {@link #calling}.
     */
    public InvocationFailure(Throwable cause) {
        EvaluationContext.passOn(cause);
        super(cause == null ? "the invocation ended with no cause" : cause.toString(), cause);
    }

    /**
     * What a generated class of this compile ended with, carried out.
     *
     * <p>The one place that says the code was this compile's own, which is what makes anything a
     * program cannot end with this compiler's output failing: raised here, as {@link
     * GeneratedCodeEnding#rejectDefect} does, and not carried as something the applied code ended
     * with. The runtime being absent is raised as the link failure it is, for whoever can go on
     * without it. So what is carried from here is an abort of the language, or what a stand-in the
     * code called was already said to have ended with.
     */
    public static InvocationFailure ofGeneratedCode(Throwable cause) {
        GeneratedCodeEnding.rejectDefect(cause);
        if (cause instanceof LinkageError absent) {
            EvaluationContext.passOn(absent);
            throw absent;
        }
        return new InvocationFailure(cause);
    }

    /** A call of what this compile generated, reflective or not. */
    @FunctionalInterface
    public interface Call {

        Object make() throws ReflectiveOperationException;
    }

    /**
     * What {@code call} answers, where what it calls is {@code generated}, this compile's own.
     *
     * <p>What it ends with goes out as {@link #ofGeneratedCode} carries it, thrown through a
     * reflective call or as it was. A call that could not be made is not the code ending: it was
     * generated to be called this way, so that is this compiler's output not being what it was made
     * as.
     */
    public static Object calling(String generated, Call call) {
        try {
            return call.make();
        } catch (InvocationTargetException ended) {
            throw ofGeneratedCode(ended.getCause());
        } catch (RuntimeException | Error ended) {
            throw ofGeneratedCode(ended);
        } catch (ReflectiveOperationException e) {
            throw new GeneratedClassDefect("`" + generated + "` could not be called", e);
        }
    }
}
