package souther.compiler.check;

import souther.compiler.core.Core;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * An element a container holds, or an application of a function value to one, as the one object it
 * is however it is come to ({@link ElementsWrittenOut.Place}) — and the evaluations made on it,
 * where it is an application.
 *
 * <p>A body written once is evaluated once on each application, so an expression in it is one node
 * and as many values as there are applications. What tells an evaluation from another is therefore
 * the node and the application it is made on. What is outside every application is evaluated as
 * though the whole body were one, which {@link #outside} is.
 *
 * <p>The same place asked for twice is one object, so what a reading found on an application is
 * there for the next that comes to it, and equality is identity.
 */
final class MadeOnce {

    /** What each expression this could not name is on this application, by the node it was written
     *  as. */
    private final Map<Core, EvaluationId> evaluations = new IdentityHashMap<>();

    /** What the expressions evaluated here write out, by the expression and then by which of what
     *  it writes. */
    private final Map<Core, Map<Object, MadeOnce>> here = new IdentityHashMap<>();

    private MadeOnce() {
    }

    /** What is evaluated outside every application one reading knows of. */
    static MadeOnce outside() {
        return new MadeOnce();
    }

    /** The {@code index}th of the values {@code written}, evaluated here, writes. */
    MadeOnce holding(Core written, int index) {
        return by(written, index);
    }

    /** The application to {@code element} of the function {@code written}, evaluated here, or the
     *  one that is {@code element} of what an application answered, where this is that one. */
    MadeOnce over(Core written, MadeOnce element) {
        return by(written, element);
    }

    private MadeOnce by(Core written, Object which) {
        return here.computeIfAbsent(written, _ -> new HashMap<>())
                .computeIfAbsent(which, _ -> new MadeOnce());
    }

    /** The evaluation of {@code written} on this application, {@code made} the first time. */
    EvaluationId evaluationOf(Core written, Function<Core, EvaluationId> made) {
        return evaluations.computeIfAbsent(written, made);
    }
}
