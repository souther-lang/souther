package souther.compiler.examples;

/**
 * A fixture an {@code example} writes cannot be built: an unsupported form, a value that breaks the
 * type's invariant, or a value a helper returned that cannot be read back. Reported as the row's own
 * fixture error (E1903, E1908) rather than as a failed example — the row states nothing until its
 * fixtures are built.
 *
 * <p>Always about the fixture. What this compiler made not being as it made it is a {@code
 * GeneratedClassDefect}, which no reader of this one catches.
 */
final class FixtureException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    FixtureException(String message) {
        super(message);
    }
}
