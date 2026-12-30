package souther.compiler.check;

/**
 * Abandons a reading of an application that came to one too deep in it to be read inside it.
 * {@link ApplicationsRead} holds which, and reads that one first and the abandoned one after it.
 * One reading may stand inside another, so each has one of these of its own.
 *
 * <p>It says nothing of the program, so no reader of a part of the body answers for it: it is
 * neither a refusal nor a name that denotes nothing.
 */
final class ReadBeforeWhatItStandsIn extends RuntimeException {
    private static final long serialVersionUID = 1L;

    ReadBeforeWhatItStandsIn() {
        super("an application to be read before what it stands in", null, false, false);
    }
}
