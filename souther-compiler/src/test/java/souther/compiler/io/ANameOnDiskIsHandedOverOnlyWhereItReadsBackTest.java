package souther.compiler.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.compiler.CompilationSources;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A name read from disk is handed over as text only where the text reads back as the entry it was
 * found as. A name whose bytes are not the character set the JVM reads file names in comes out of
 * it with characters replaced, and as text it names another file or none; a name that holds U+FFFD
 * itself comes out as the same text and reads back, so it is what the read-back is asked of and
 * not whether a replaced character is there.
 *
 * <p>A name that is not UTF-8 is made with the shell, since Java can only make a name from text; a
 * file system that refuses one, as macOS's do, leaves those cases unasked.
 */
class ANameOnDiskIsHandedOverOnlyWhereItReadsBackTest {

    private static final String REPLACEMENT = "�";

    @Test
    void aNameHoldingTheReplacementCharacterItselfIsReachedAndRead(@TempDir Path root)
            throws Exception {
        Files.writeString(root.resolve("a" + REPLACEMENT + ".sou"), "module a exposing ( )\n");

        List<CompilationSources.SourceFile> read = CompilationSources.readTree(root);

        assertEquals(1, read.size());
        assertEquals(root.resolve("a" + REPLACEMENT + ".sou").toString(), read.getFirst().path());
    }

    /** Beside a name that is not UTF-8 is the one its text would read back as: the walk refuses
     *  the first rather than hand over a name that reads the second. */
    @Test
    void aNameThatIsNotTheCharacterSetIsRefusedRatherThanReadAsAnother(@TempDir Path root)
            throws Exception {
        assumeTrue(madeWithByteFF(root, "a", ".sou"), "this file system takes no such name");
        Files.writeString(root.resolve("a" + REPLACEMENT + ".sou"), "module a exposing ( )\n");

        IOException refused = assertThrows(IOException.class,
                () -> CompilationSources.readTree(root));

        assertInstanceOf(UnspellableNameException.class, refused, refused.toString());
    }

    /** A caller that goes on past what it cannot read is handed the rest, and is not taken into a
     *  directory whose name does not read back. */
    @Test
    void aWalkThatGoesOnPastItReachesTheRestAndNothingUnderIt(@TempDir Path root)
            throws Exception {
        assumeTrue(madeWithByteFF(root, "d", ""), "this file system takes no such name");
        Path directory = onlyEntryStartingWith(root, "d");
        Files.writeString(directory.resolve("inside.sou"), "");
        Files.writeString(root.resolve("beside.sou"), "");

        List<String> reached = new ArrayList<>();
        List<String> unreadable = new ArrayList<>();
        ConfinedTree.at(root).walk(BoundedRead.MOST_ENTRIES, new ConfinedTree.Entries() {
            @Override
            public void reached(ConfinedTree.Reached entry) {
                reached.add(entry.relative());
            }

            @Override
            public void unreadable(String relative, IOException cause) {
                assertInstanceOf(UnspellableNameException.class, cause);
                unreadable.add(relative);
            }
        });

        assertEquals(List.of("", "beside.sou"), reached.stream().sorted().toList());
        assertEquals(1, unreadable.size(), unreadable.toString());
    }

    @Test
    void aListingRefusesANameThatDoesNotReadBack(@TempDir Path root) throws Exception {
        assumeTrue(madeWithByteFF(root, "a", ".class"), "this file system takes no such name");

        assertThrows(UnspellableNameException.class, () -> Listing.each(root, _ -> { }));
    }

    /** Makes {@code prefix}, the byte 0xFF, and {@code suffix} under {@code root}: a directory where
     *  the suffix is empty, a file otherwise. False where the file system refuses the name. */
    private static boolean madeWithByteFF(Path root, String prefix, String suffix)
            throws Exception {
        String make = suffix.isEmpty() ? "mkdir" : "touch";
        Process process = new ProcessBuilder("sh", "-c",
                make + " \"$1/" + prefix + "$(printf '\\377')" + suffix + "\"", "sh",
                root.toString()).redirectErrorStream(true).start();
        process.getInputStream().readAllBytes();
        if (process.waitFor() != 0) {
            return false;
        }
        // Made, and made as a name that does not read back: under a locale whose character set
        // takes every byte, it would be a name like any other and ask nothing.
        try (var listed = Files.list(root)) {
            return listed.anyMatch(entry -> !readsBack(entry.getFileName()));
        }
    }

    private static boolean readsBack(Path name) {
        try {
            UnspellableNameException.requireReadBack(name);
            return true;
        } catch (UnspellableNameException _) {
            return false;
        }
    }

    private static Path onlyEntryStartingWith(Path root, String prefix) throws IOException {
        try (var listed = Files.list(root)) {
            return listed.filter(entry -> entry.getFileName().toString().startsWith(prefix))
                    .findFirst().orElseThrow();
        }
    }
}
