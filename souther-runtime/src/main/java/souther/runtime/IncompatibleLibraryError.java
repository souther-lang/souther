package souther.runtime;

/**
 * A library generated classes depend on is not the one they were generated for, or its version
 * cannot be told: the classes refuse to begin a computation
 * ({@code [#generated-classes-run-on-their-compilers-runtime]}).
 *
 * <p>Not a {@link ConstraintViolation}: no value broke a rule of the model. The program was put
 * together with the wrong library, and no input makes it right, so this is an {@link Error} a
 * caller does not catch, thrown where a generated class is initialized and the reason the class
 * stays unusable after.
 */
public final class IncompatibleLibraryError extends Error {

    private static final long serialVersionUID = 1L;

    IncompatibleLibraryError(String message) {
        super(message);
    }

    /** {@code library} is loaded at {@code loaded}, which is not the version {@code required}. */
    static IncompatibleLibraryError mismatch(String library, String required, String loaded,
                                             String from) {
        return new IncompatibleLibraryError("Incompatible " + library + " version:\n"
                + "  required: " + required + "\n"
                + "  loaded:   " + loaded + "\n"
                + "  from:     " + from);
    }

    /** The version of the {@code library} that is loaded cannot be told, for {@code reason}. */
    static IncompatibleLibraryError undetermined(String library, String required, String reason) {
        return new IncompatibleLibraryError("Cannot determine the version of the loaded " + library
                + " library:\n"
                + "  required: " + required + "\n"
                + "  reason: " + reason);
    }
}
