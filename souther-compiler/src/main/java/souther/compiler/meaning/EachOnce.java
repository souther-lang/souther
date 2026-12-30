package souther.compiler.meaning;

/**
 * What a reading comes to for a statement, which asks each statement once ({@link
 * StatementReading}).
 *
 * <p>The only thing the ways down the parts of a statement ({@link Proposition#anyPart} and the
 * others) are handed, so that a reader that goes down them is one that does not pay for every way.
 * Sealed to the ones that keep what they come to: a function made on the spot would be one that
 * keeps nothing, and handed to the ways down the parts it would be a reader that pays for every
 * way, which is what this is for. {@link CountsWrittenOut} keeps it for itself, since a statement
 * it has written out is still charged for at each place it stands.
 *
 * @param <R> what the reading comes to for a statement
 */
public sealed interface EachOnce<R>
        permits StatementReading, StatementReading.InContext.In, CountsWrittenOut.Writing {

    /** What the reading comes to for {@code stated}. */
    R read(Proposition stated);
}
