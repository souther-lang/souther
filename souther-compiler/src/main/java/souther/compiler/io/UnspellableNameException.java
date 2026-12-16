package souther.compiler.io;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * A file name the JVM cannot hold as text, in either direction: a name it cannot write, because
 * the character set it spells file names in cannot hold it, and a name on disk it cannot read back,
 * because the bytes of it are not that character set.
 *
 * <p>Outside macOS the JVM encodes file names in the character set of the locale it was started
 * under, which it states as {@code sun.jnu.encoding}; under a locale such as {@code C} that set is
 * ASCII, and even under a UTF-8 locale a name on disk can be bytes that are not UTF-8. Read as text,
 * such a name comes out with characters replaced, and two names on disk can come out as one: the
 * text names a file other than the one that was found, or none. So a name read from disk is held
 * as text only where the text reads back as the same path ({@link #readBack(Path)}), at the two
 * places a name is read from disk, {@link ConfinedTree#walk} and {@link Listing#each}; everything
 * after them takes a name as text and can rely on it.
 *
 * <p>That is a fact about the JVM the run is in and not about the file, so it is not a
 * {@link ConfinementException}: a caller that takes a refused name for an absent one would say a
 * module is missing when the run cannot see it, and this says what to run under instead.
 */
public final class UnspellableNameException extends IOException {
    private static final long serialVersionUID = 1L;

    /**
     * The character set this JVM spells file names in. Not a term of a compile: it is fixed when
     * the JVM starts and is what {@link Path#of} itself encodes in, so it is read from the JVM that
     * holds the name rather than from what a run says.
     */
    private static final String FILE_NAME_ENCODING = System.getProperty("sun.jnu.encoding");

    private UnspellableNameException(String message) {
        super(message);
    }

    /** The refusal of {@code name} by this JVM, as {@link #of(String, String)} says it. */
    public static Optional<UnspellableNameException> of(String name) {
        return of(name, FILE_NAME_ENCODING);
    }

    /**
     * The refusal of {@code name} in {@code fileNameEncoding}, or empty where that set can hold it
     * or is not one this JVM reads, and so is not why the name was refused.
     */
    public static Optional<UnspellableNameException> of(String name, String fileNameEncoding) {
        return supported(fileNameEncoding)
                .filter(charset -> !charset.newEncoder().canEncode(name))
                .map(_ -> new UnspellableNameException("`" + name + "` cannot be a file name here:"
                        + " Java writes file names in " + fileNameEncoding + ", the character set of"
                        + " the locale it was started under." + aUtf8Locale()));
    }

    /**
     * The refusal of {@code found}, a relative path made of names found on disk, or empty where it
     * reads back from its text as the same path. Only what was found is asked: the directory it was
     * found under is the caller's own, and is used as the path it is rather than as text. Whether
     * the text can be read back is asked rather than whether it holds a replaced character: a name
     * can hold U+FFFD itself, and it reads back.
     */
    public static Optional<UnspellableNameException> readBack(Path found) {
        return readBack(found, FILE_NAME_ENCODING);
    }

    /**
     * As {@link #readBack(Path)}, said as a JVM that reads file names in {@code fileNameEncoding}
     * says it. Under a set other than UTF-8 the name may be well-formed and the locale is what
     * cannot hold it, so the refusal names a UTF-8 locale to run under; under UTF-8 it cannot, and
     * the bytes on disk are what is not text.
     */
    static Optional<UnspellableNameException> readBack(Path found, String fileNameEncoding) {
        String text = found.toString();
        boolean same;
        try {
            same = found.getFileSystem().getPath(text).equals(found);
        } catch (InvalidPathException _) {
            same = false;
        }
        if (same) {
            return Optional.empty();
        }
        return Optional.of(new UnspellableNameException("`" + text + "` is a file name Java"
                + " cannot read back here: its bytes are not " + fileNameEncoding + ", the"
                + " character set it reads file names in under the locale it was started under."
                + (isUtf8(fileNameEncoding) ? " Rename it with bytes that are UTF-8." : aUtf8Locale())));
    }

    private static String aUtf8Locale() {
        return " Run it under a UTF-8 locale, for example with LC_ALL=C.UTF-8 set.";
    }

    private static boolean isUtf8(String name) {
        return supported(name).filter(StandardCharsets.UTF_8::equals).isPresent();
    }

    private static Optional<Charset> supported(String name) {
        if (name == null) {
            return Optional.empty();
        }
        try {
            return Charset.isSupported(name) ? Optional.of(Charset.forName(name)) : Optional.empty();
        } catch (IllegalCharsetNameException _) {
            return Optional.empty();
        }
    }
}
