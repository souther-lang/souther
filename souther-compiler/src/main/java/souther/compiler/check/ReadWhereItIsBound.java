package souther.compiler.check;

/**
 * Abandons a reading of a body that came to need what a function answers, too deep in what uses it
 * to read that function there. {@link OneTypeForABinding} holds which function and at what, and the
 * body is read anew, with that function read where it is bound.
 *
 * <p>It says nothing of the program, so no reader of a part of the body answers for it: it is
 * neither a refusal nor a name that denotes nothing.
 */
final class ReadWhereItIsBound extends RuntimeException {
    private static final long serialVersionUID = 1L;

    ReadWhereItIsBound() {
        super("a function to be read where it is bound", null, false, false);
    }
}
