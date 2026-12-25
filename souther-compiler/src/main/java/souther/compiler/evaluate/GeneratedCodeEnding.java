package souther.compiler.evaluate;

import souther.compiler.codegen.JvmAbortMapping;
import souther.compiler.generated.GeneratedLinkage;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.runtime.OutOfRoom;

/**
 * Whether what code this compile generated ended with is something a program can end with.
 *
 * <p>Asked by whoever ran the code, before what it ended with is read as anything about the model or
 * a value of it. There are two ways a run of a Souther program ends with no value: an abort the
 * language gives a reason for ({@link JvmAbortMapping}), and the run being short of what it needed,
 * its budget or the platform's room. Anything else — a fork that fell past every arm, a cast that
 * failed, an index no element stands at — is code that was emitted wrongly, and a reader told that a
 * value was refused would go looking for the fault in the model.
 *
 * <p>The ways a program ends are what is listed, and what is not listed is the defect. Listed the
 * other way round, a defect nobody had met yet would be read as the model's.
 */
public final class GeneratedCodeEnding {

    private GeneratedCodeEnding() {}

    /**
     * Returns where {@code ended} is something a program can end with, and otherwise throws the
     * {@link GeneratedClassDefect} it is.
     *
     * <p>Returns for an {@link Error} that is no defect of linking as well. That is the machine
     * failing — its stack, its memory, the runtime not being there — which says nothing about the
     * value either, and which each reader has a word of its own for. And for what is {@link
     * GeneratedLinkage.Attributed}: whose it is was settled by what raised it.
     */
    public static void rejectDefect(Throwable ended) {
        GeneratedLinkage.rejectDefect(ended);
        if (ended == null || ended instanceof Error || ended instanceof GeneratedLinkage.Attributed
                || JvmAbortMapping.isAnAbort(ended) || shortOfRoom(ended)
                || EvaluationContext.overspending(ended)) {
            return;
        }
        throw new GeneratedClassDefect("generated code ended with " + ended, ended);
    }

    /**
     * Whether {@code ended} is a run short of the platform's room.
     *
     * <p>By name, as an abort is told: the code may have run under a loader with a runtime of its
     * own.
     */
    public static boolean shortOfRoom(Throwable ended) {
        return ended != null && OutOfRoom.class.getName().equals(ended.getClass().getName());
    }
}
