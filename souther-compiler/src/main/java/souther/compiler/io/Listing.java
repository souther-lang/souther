package souther.compiler.io;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * What a directory holds, one entry at a time, with a failure part way through said as the checked
 * {@link IOException} it is.
 *
 * <p>{@link Files#list} and {@link Files#walk} report a directory they could not read to the end by
 * throwing an unchecked exception out of the middle of a stream, past the {@code catch (IOException)}
 * written around them to say what such a directory means. Read here, the error reaches that catch.
 * A walk of a tree is {@link ConfinedTree#walk}, which says what it could not see.
 */
public final class Listing {

    private Listing() {
    }

    /** What is done with one entry of a directory. */
    @FunctionalInterface
    public interface Each {
        void accept(Path entry) throws IOException;
    }

    /**
     * Whether a name in a directory is one the caller looks for. Asked of every entry, so a caller
     * that bounds what a listing may spend spends it here.
     */
    @FunctionalInterface
    public interface LooksFor {
        boolean test(String name) throws IOException;
    }

    /**
     * Hands each entry of {@code directory} whose name the caller {@code looksFor} to {@code each},
     * in the order the directory gives, and passes over the rest. The name is asked as the text it
     * comes out as, so of a name that does not read back, the characters it cannot read are replaced
     * and the rest, a suffix such as {@code .jar} among them, are as they are on disk.
     *
     * @throws UnspellableNameException at an entry looked for whose name as text does not read back
     *         as that entry, before it is handed over: a caller takes a name as text and joins it
     *         onto a directory again, and that text names another file or none
     */
    public static void each(Path directory, LooksFor looksFor, Each each) throws IOException {
        try (DirectoryStream<Path> held = Files.newDirectoryStream(directory)) {
            for (Path entry : held) {
                if (!looksFor.test(entry.getFileName().toString())) {
                    continue;
                }
                Optional<UnspellableNameException> unspellable =
                        UnspellableNameException.readBack(entry.getFileName());
                if (unspellable.isPresent()) {
                    throw unspellable.get();
                }
                each.accept(entry);
            }
        } catch (DirectoryIteratorException e) {
            throw e.getCause();
        }
    }

    /** Whether {@code directory} holds anything. */
    public static boolean anyIn(Path directory) throws IOException {
        try (DirectoryStream<Path> held = Files.newDirectoryStream(directory)) {
            return held.iterator().hasNext();
        } catch (DirectoryIteratorException e) {
            throw e.getCause();
        }
    }
}
