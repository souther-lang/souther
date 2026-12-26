package souther.compiler.evaluate;

import souther.compiler.codegen.JvmAbortMapping;
import souther.compiler.generated.GeneratedLinkage;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;

import java.lang.reflect.InvocationTargetException;

/**
 * Whether what code this compile generated ended with is something a program can end with.
 *
 * <p>Asked by whoever ran the code, before what it ended with is read as anything about the model or
 * a value of it. There are two ways a run of a Souther program ends with no value: an abort the
 * language gives a reason for ({@link JvmAbortMapping}), and the run being short of what it needed,
 * its budget or the platform's room. Beside them is the host not being able to run it: a JVM that
 * failed, and a runtime that is not on the class path. Anything else — a fork that fell past every
 * arm, a cast that failed, a class whose initializer threw — is code that was emitted wrongly, and a
 * reader told that a value was refused would go looking for the fault in the model.
 *
 * <p>The ways a program ends are what is listed, and what is not listed is the defect. Listed the
 * other way round, a defect nobody had met yet would be read as the model's. So no kind of throwable
 * is let through for being of that kind: an {@link Error} may be any of these.
 */
public final class GeneratedCodeEnding {

    private GeneratedCodeEnding() {}

    /**
     * Returns where {@code ended} is something a program can end with or the host not being able to
     * run it, and otherwise throws the {@link GeneratedClassDefect} it is.
     *
     * <p>What a reflective call wrapped is read as what the code threw. An initializer's failure is
     * not read by its cause: what a generated class does as it is initialized is make the one
     * instance of itself, and nothing the model wrote runs there. Returns for what is {@link
     * GeneratedLinkage.Attributed} as well: whose it is was settled by what raised it.
     */
    public static void rejectDefect(Throwable ended) {
        if (ended instanceof InvocationTargetException call) {
            rejectDefect(call.getCause());
            return;
        }
        GeneratedLinkage.rejectDefect(ended);
        if (ended instanceof GeneratedLinkage.Attributed
                || ended instanceof VirtualMachineError
                || (ended instanceof LinkageError && GeneratedLinkage.runtimeAbsent(ended))
                || (ended != null && JvmAbortMapping.isAnAbort(ended))
                || EvaluationContext.stopped(ended) != null) {
            return;
        }
        throw new GeneratedClassDefect("generated code ended with " + ended, ended);
    }
}
