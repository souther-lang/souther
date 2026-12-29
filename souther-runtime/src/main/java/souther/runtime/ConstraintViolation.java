package souther.runtime;

import org.jspecify.annotations.Nullable;

/**
 * What a run that cannot answer ends with, for each {@link ViolationReason} (spec §jvm-abort). None
 * of them is a business result, so none has a place in an output sum (spec §unmarked-sum) and the
 * computation aborts rather than answering. {@link #reason} says which one it was.
 *
 * <p>Two of them are a constraint the model declared, broken while the domain ran (spec
 * §algebraic-types, §violation-destination): a {@code data}'s {@code invariant}, which every
 * construction of that type owes, and a {@code behavior}'s {@code ensures}, which relates what the
 * behavior is given to what it answers. What broke is then a {@link ConstraintFailure}
 * ({@link #failure}), which says which of the two it was. A third origin is
 * a case written there rather than one of those two stretched to carry it, and it reaches this by the
 * same {@link #notHeld} — so an origin being added is not a second way to abort.
 *
 * <p>Souther code cannot catch it (there is no catch syntax), so it never drives business flow
 * (spec §out-of-scope). A boundary (e.g. HTTP) may catch it and map it to a 500 — distinct from a business
 * failure, which arrives as an output case and maps to a 400 (spec §jvm-abort). Decode-side violations
 * are different: they are carried by Raoh's {@code Result} failure, not by this (spec §decoder-error).
 */
public final class ConstraintViolation extends RuntimeException {
    /** Not the number a form without a {@link #reason} was written under: read as this one, it
     *  would be a violation that says no reason. */
    private static final long serialVersionUID = 2L;

    /** Why the run ended. */
    private final ViolationReason reason;

    /** What broke, where it is a declared constraint; none for the other ends this class stands
     *  for, which have a reason and no constraint (a division by zero, a number past its range). */
    private final transient @Nullable ConstraintFailure failure;

    /** Where the step that ended the run is written, where the generated code said; none
     *  otherwise. */
    private final transient @Nullable Site site;

    /** Whether a step said it ended the run ({@link #placedAt}), whether or not it had a place to
     *  say. A step that had none still ended it, and no step around it did. */
    private final boolean placed;

    /** An end that is no broken constraint: a broken one leaves by {@link #notHeld}, which reads
     *  its reason off what broke. */
    ConstraintViolation(ViolationReason reason, String message) {
        this(reason, message, null, null, false);
    }

    private ConstraintViolation(ConstraintFailure broken, @Nullable Site site) {
        this(ViolationReason.of(broken), broken.toString(), broken, site, false);
    }

    private ConstraintViolation(ViolationReason reason, String message,
                                @Nullable ConstraintFailure failure, @Nullable Site site,
                                boolean placed) {
        super(message);
        this.reason = reason;
        this.failure = failure;
        this.site = site;
        this.placed = placed;
    }

    /** Why the run ended, as the code that ended it said. */
    public ViolationReason reason() {
        return reason;
    }

    /**
     * Where a step stands in the source: the module whose text it is written in, and the line and
     * column it starts at, both counted from one.
     */
    public record Site(String module, int line, int column) {}

    /**
     * Where the step that ended the run is written: a refused construction, said by the code that
     * refused it, or an operation the language refuses to finish, said where the code was
     * generated to say it ({@link #placedAt}). None where the code that ended the run was not told
     * where it stands.
     */
    public @Nullable Site site() {
        return site;
    }

    /**
     * This, said to have ended the run at the step written at {@code line} and {@code column} of
     * {@code module}'s source — where it ended for an operation the language refuses to finish and
     * no step has said so yet. A {@code module} of none, or a line of nought, is a step the code
     * generator had no place for: the run ended there all the same, and the end names no place.
     *
     * <p>Where a step has said, or this is a broken constraint, this as it is. A step inside the
     * one handed here said it first, as the run was leaving it, and that is the step the run ended
     * at, whether or not it had a place to say; a constraint says its own place where it is
     * refused. What generated code calls where it was generated to say where each step that may
     * end a run is written.
     */
    public ConstraintViolation placedAt(@Nullable String module, int line, int column) {
        if (placed || failure != null) {
            return this;
        }
        ConstraintViolation said = new ConstraintViolation(reason, String.valueOf(getMessage()),
                null, (module != null && line > 0) ? new Site(module, line, column) : null, true);
        said.setStackTrace(getStackTrace());
        return said;
    }

    /**
     * The constraint that was broken, or none where this ends a run for some other reason.
     *
     * <p>Which declaration was not kept, and so more than {@link #reason} says; a caller that asks
     * only why the run ended asks that.
     */
    public @Nullable ConstraintFailure failure() {
        return failure;
    }

    /**
     * The abort a broken constraint leaves by.
     *
     * <p>One entry and not one per origin. What a caller has is a failure that says what it is, so an
     * overload per kind would be this deciding again what the value already answers — and the day a
     * third origin is written, an overload it forgot would be an origin that aborts some other way.
     */
    public static ConstraintViolation notHeld(ConstraintFailure failure) {
        return new ConstraintViolation(failure, null);
    }

    /**
     * Turns a construction result into a plain value or an abort: the constructed value when the
     * invariants held, or a thrown {@link ConstraintViolation} carrying the message when they did
     * not. Generated behavior bodies call this so a construction never surfaces a {@code Result}
     * on a public API and a violation never rides an output case.
     *
     * <p>Not a second way to abort. A construction's failure side is an {@link InvariantFailure} —
     * that is what {@code __construct} is typed to answer with — so what this has when it aborts is
     * a {@link ConstraintFailure}, and it leaves by {@link #notHeld} like any other. What is here
     * rather than there is the unwrapping: this is the boundary a {@code Result} stops at, and the
     * abort is what happens on one side of it.
     *
     * @throws IllegalArgumentException where {@code r} failed with no {@link ConstraintFailure},
     *         and so is no construction's result
     */
    public static Object orThrow(Result<?, ?> r) {
        return refused(r, null);
    }

    /**
     * The same, for a construction written at {@code line} and {@code column} of {@code module}'s
     * source: what a generated body calls, so the abort says which construction it was. A
     * {@code module} of none, or a line of nought, is a construction the code generator had no
     * place for, and the abort names none.
     */
    public static Object orThrow(Result<?, ?> r, @Nullable String module, int line, int column) {
        return refused(r, module != null && line > 0
                ? new Site(module, line, column) : null);
    }

    private static Object refused(Result<?, ?> r, @Nullable Site site) {
        if (r instanceof Result.Ok<?, ?> ok) {
            return ok.value();
        }
        Object failed = ((Result.Err<?, ?>) r).error();
        if (failed instanceof ConstraintFailure broken) {
            throw new ConstraintViolation(broken, site);
        }
        // Nothing generated reaches here: the only results handed over are `__construct`'s. It is
        // the caller that is wrong and no run that ended, so it is not a violation.
        throw new IllegalArgumentException("not what a construction fails with: " + failed);
    }
}
