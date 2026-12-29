package souther.compiler.codegen;

import souther.compiler.abort.AbortKind;
import souther.runtime.ConstraintViolation;
import souther.runtime.UnreachableReached;

import java.util.Optional;

/**
 * How {@code souther-runtime} represents each {@link AbortKind}: the exception class a run that
 * ended for it throws, and which kind a thrown one is.
 *
 * <p>The JVM's own answer to the question {@link AbortKind} states backend-neutrally. Which class
 * represents a kind, and which kind a reason the runtime gives is, are switches with no default: a
 * new {@link AbortKind} or a new reason stops this build rather than reading as an abort this
 * backend has nothing to say about.
 * Several kinds are one class, {@link ConstraintViolation}, which carries the reason it was thrown
 * for; the class alone does not say which kind a run ended for, and {@link #kindOf} does.
 *
 * <p>Not a mapping a backend derives by re-reading {@code souther-runtime}'s source or the
 * specification: it is read here, once, and a conformance test holds actual runtime calls to it —
 * the same shape {@link souther.compiler.core.KernelContracts} keeps the abort vocabulary itself
 * from becoming a second hand-kept table.
 */
public final class JvmAbortMapping {

    private JvmAbortMapping() {}

    /**
     * Whether {@code thrown} is of a class this backend represents some {@link AbortKind} with.
     *
     * <p>By name: the code that threw it may have run under a loader with a runtime of its own,
     * whose class is another one of the same name.
     */
    public static boolean isAnAbort(Throwable thrown) {
        String name = thrown.getClass().getName();
        for (AbortKind kind : AbortKind.values()) {
            if (representationOf(kind).getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The kind the run that threw {@code thrown} ended for, as the runtime said when it threw it.
     * None where what ended it is no abort of the language's: another failure, or a value a host
     * handed over that was refused, which may have ended a run and is the host's to correct.
     *
     * @throws IllegalArgumentException where {@code thrown} is an abort of another loader's
     *         runtime, whose reason cannot be read here and is not to be taken for no abort
     */
    public static Optional<AbortKind> kindOf(Throwable thrown) {
        return switch (thrown) {
            case UnreachableReached _ -> Optional.of(AbortKind.UNREACHABLE_REACHED);
            case ConstraintViolation violation -> switch (violation.reason()) {
                case INVARIANT_NOT_HELD -> Optional.of(AbortKind.INVARIANT_NOT_HELD);
                case ENSURES_NOT_HELD -> Optional.of(AbortKind.ENSURES_NOT_HELD);
                case DIVISION_BY_ZERO -> Optional.of(AbortKind.DIVISION_BY_ZERO);
                case REQUIRED_FORM_HAS_NO_PLACE ->
                        Optional.of(AbortKind.REQUIRED_FORM_HAS_NO_PLACE);
                case INVALID_BOUNDS -> Optional.of(AbortKind.INVALID_BOUNDS);
                case NOT_ADMITTED -> Optional.empty();
            };
            default -> {
                if (isAnAbort(thrown)) {
                    throw new IllegalArgumentException(
                            "an abort of a runtime another loader defined", thrown);
                }
                yield Optional.empty();
            }
        };
    }

    /** The JVM exception class {@code kind} is represented by. */
    public static Class<? extends RuntimeException> representationOf(AbortKind kind) {
        return switch (kind) {
            case INVARIANT_NOT_HELD -> ConstraintViolation.class;
            case ENSURES_NOT_HELD -> ConstraintViolation.class;
            case UNREACHABLE_REACHED -> UnreachableReached.class;
            case DIVISION_BY_ZERO -> ConstraintViolation.class;
            case REQUIRED_FORM_HAS_NO_PLACE -> ConstraintViolation.class;
            case INVALID_BOUNDS -> ConstraintViolation.class;
        };
    }
}
