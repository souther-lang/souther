package souther.compiler.io;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.util.Optional;

/**
 * A name the JVM cannot spell as a file name, because the character set it writes file names in
 * cannot hold it.
 *
 * <p>Outside macOS the JVM encodes file names in the character set of the locale it was started
 * under, which it states as {@code sun.jnu.encoding}; under a locale such as {@code C} that set is
 * ASCII. A name outside it is then no file at all: written, it cannot be made, and read back from
 * a directory, it comes out with its characters replaced and names a file that is not there. That
 * is a fact about the JVM the run is in and not about the file, so it is not a
 * {@link ConfinementException}: a caller that takes a refused name for an absent one would say a
 * module is missing when the run cannot see it, and this says which locale to run under instead.
 */
public final class UnspellableNameException extends IOException {
    private static final long serialVersionUID = 1L;

    private UnspellableNameException(String message) {
        super(message);
    }

    /**
     * The refusal of {@code name} in {@code fileNameEncoding}, or empty where that set can hold it
     * or is not one this JVM reads, and so is not why the name was refused.
     */
    public static Optional<UnspellableNameException> of(String name, String fileNameEncoding) {
        return Optional.ofNullable(fileNameEncoding)
                .flatMap(UnspellableNameException::supported)
                .filter(charset -> !charset.newEncoder().canEncode(name))
                .map(_ -> new UnspellableNameException("`" + name + "` cannot be a file name here:"
                        + " Java writes file names in " + fileNameEncoding + ", the character set of"
                        + " the locale it was started under. Run it under a UTF-8 locale, for"
                        + " example with LC_ALL=C.UTF-8 set."));
    }

    private static Optional<Charset> supported(String name) {
        try {
            return Charset.isSupported(name) ? Optional.of(Charset.forName(name)) : Optional.empty();
        } catch (IllegalCharsetNameException _) {
            return Optional.empty();
        }
    }
}
