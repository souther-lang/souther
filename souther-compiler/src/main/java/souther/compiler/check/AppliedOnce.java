package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.types.BindingId;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * One application of a function value to a value that is known, and the evaluations made on it.
 *
 * <p>A body written once is evaluated once on each application, so an expression in it is one node
 * and as many values as there are applications. What tells an evaluation from another is therefore
 * the node and the application it is made on. What is outside every application is evaluated as
 * though the whole body were one, which {@link #outside} is.
 *
 * <p>Which application this is, is which value the parameter is handed: the expression it is written
 * as, and the application that expression is itself evaluated on. The same one asked for twice is one
 * object, so what a reading found on an application is there for the next that comes to it, and
 * equality is identity.
 */
final class AppliedOnce {

    /** What each expression this could not name is on this application, by the node it was written
     *  as. */
    private final Map<Core, EvaluationId> evaluations = new IdentityHashMap<>();

    /** The applications made on this one: by the parameter, then by what it is handed, then by the
     *  application that is evaluated on. */
    private final Map<BindingId, Map<Core, Map<AppliedOnce, AppliedOnce>>> within = new HashMap<>();

    private AppliedOnce() {
    }

    /** What is evaluated outside every application one reading knows of. */
    static AppliedOnce outside() {
        return new AppliedOnce();
    }

    /** The application, made on this one, that hands {@code parameter} the value written as
     *  {@code handed} and evaluated on {@code handedOn}. */
    AppliedOnce handing(BindingId parameter, Core handed, AppliedOnce handedOn) {
        return within.computeIfAbsent(parameter, _ -> new IdentityHashMap<>())
                .computeIfAbsent(handed, _ -> new IdentityHashMap<>())
                .computeIfAbsent(handedOn, _ -> new AppliedOnce());
    }

    /** The evaluation of {@code written} on this application, {@code made} the first time. */
    EvaluationId evaluationOf(Core written, Function<Core, EvaluationId> made) {
        return evaluations.computeIfAbsent(written, made);
    }
}
