package souther.compiler.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A file is written whole beside its name and moved there, so whoever reads the name finds what
 * was there or all of what was written.
 */
class AFileIsWrittenWholeOrLeftAsItWasTest {

    private static byte[] text(String said) {
        return said.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Every file is written before any is moved, so one that cannot be written leaves the files
     * before it as they were, and nothing written for them is left beside them.
     */
    @Test
    void aFileThatCannotBeWrittenLeavesEveryNameUnderTheTreeAsItWas(@TempDir Path root)
            throws IOException {
        Files.write(root.resolve("A.class"), text("the last compile's"));
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("A.class", text("this compile's"));
        files.put("../B.class", text("outside the tree"));

        assertThrows(ConfinementException.class, () -> ConfinedTree.at(root).writeAll(files));

        assertArrayEquals(text("the last compile's"), Files.readAllBytes(root.resolve("A.class")));
        try (Stream<Path> left = Files.list(root)) {
            assertEquals(List.of(root.resolve("A.class")), left.toList());
        }
    }

    /**
     * A move that fails part way leaves some names replaced and the rest as they were, and what
     * it throws says which are which.
     */
    @Test
    void aMoveThatFailsPartWaySaysWhatItReplacedAndWhatItLeft(@TempDir Path root)
            throws IOException {
        Files.createDirectories(root.resolve("B.class/taken"));
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("A.class", text("this compile's"));
        files.put("B.class", text("onto a directory"));

        IOException thrown = assertThrows(IOException.class,
                () -> ConfinedTree.at(root).writeAll(files));

        assertArrayEquals(text("this compile's"), Files.readAllBytes(root.resolve("A.class")));
        String carried = thrown.getSuppressed()[0].getMessage();
        assertTrue(carried.contains("replaced before it: " + root.resolve("A.class")), carried);
        assertTrue(carried.contains("left as they were: " + root.resolve("B.class")), carried);
    }

    /**
     * A file written beside its name and not removed after the failure is carried by that failure
     * and does not take its place.
     */
    @Test
    void whatCouldNotBeRemovedIsCarriedByTheFailure(@TempDir Path directory) throws IOException {
        Path file = Files.write(directory.resolve("model.sou"), text("before"));
        assumeTrue(Files.getFileStore(file).supportsFileAttributeView("posix"));
        WholeFile.Beside written = WholeFile.beside(file, text("after"));
        Set<PosixFilePermission> was = Files.getPosixFilePermissions(directory);
        Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("r-x------"));
        IOException thrown;
        try {
            assumeTrue(!Files.isWritable(directory), "this user writes a directory whatever its permissions");
            thrown = assertThrows(IOException.class, () -> {
                try (WholeFile.Beside closing = written) {
                    closing.moveIntoPlace();
                }
            });
        } finally {
            Files.setPosixFilePermissions(directory, was);
        }

        assertTrue(thrown.getSuppressed()[0].getMessage().startsWith("left "
                + directory.toRealPath() + "/.souther-"), thrown.getSuppressed()[0].getMessage());
        assertArrayEquals(text("before"), Files.readAllBytes(file));
    }

    /** What the author set on their file is what it has after it is written. */
    @Test
    void aFileThatIsThereKeepsItsPermissions(@TempDir Path directory) throws IOException {
        Path file = Files.write(directory.resolve("model.sou"), text("before"));
        assumeTrue(Files.getFileStore(file).supportsFileAttributeView("posix"));
        Set<PosixFilePermission> set = PosixFilePermissions.fromString("rwxr-x---");
        Files.setPosixFilePermissions(file, set);

        WholeFile.replace(file, text("after"));

        assertEquals(set, Files.getPosixFilePermissions(file));
        assertArrayEquals(text("after"), Files.readAllBytes(file));
    }

    /**
     * A name that is a link is written through, as a write to it would be: the file it leads to is
     * replaced, and the link is left leading to it.
     */
    @Test
    void aLinkAtTheNameIsWrittenThrough(@TempDir Path directory) throws IOException {
        Path file = Files.write(directory.resolve("model.sou"), text("before"));
        Path link = directory.resolve("link.sou");
        try {
            Files.createSymbolicLink(link, file.getFileName());
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }

        WholeFile.replace(link, text("after"));

        assertTrue(Files.isSymbolicLink(link));
        assertArrayEquals(text("after"), Files.readAllBytes(file));
    }

    /** A file the run may not write to is refused, as writing over it in place would be. */
    @Test
    void aFileTheRunMayNotWriteToIsRefusedAndKept(@TempDir Path directory) throws IOException {
        Path file = Files.write(directory.resolve("model.sou"), text("before"));
        assumeTrue(Files.getFileStore(file).supportsFileAttributeView("posix"));
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("r--r--r--"));
        assumeTrue(!Files.isWritable(file), "this user writes a file whatever its permissions");

        assertThrows(AccessDeniedException.class, () -> WholeFile.replace(file, text("after")));

        assertArrayEquals(text("before"), Files.readAllBytes(file));
    }
}
