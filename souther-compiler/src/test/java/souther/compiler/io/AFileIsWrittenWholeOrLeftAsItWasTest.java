package souther.compiler.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.EnumSet;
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

    /**
     * A file made in the likeness of another has that file's permissions while it is still empty,
     * and is written all the same where those permissions do not let its maker write — a file
     * read-only to everyone is copied as read-only to everyone.
     */
    @Test
    void aFileMadeInTheLikenessOfAnotherHasItsAccessBeforeAByteIsInIt(@TempDir Path directory)
            throws IOException {
        assumeTrue(Files.getFileStore(directory).supportsFileAttributeView("posix"));
        for (String access : List.of("rw-------", "r--r-----", "rw-rw-r--")) {
            Path like = Files.write(directory.resolve("like-" + access), text("secret"));
            Files.setPosixFilePermissions(like, PosixFilePermissions.fromString(access));
            Path made = directory.resolve("made-" + access);

            try (OutputStream out = WholeFile.opened(made, like)) {
                assertEquals(access, PosixFilePermissions.toString(
                        Files.getPosixFilePermissions(made)), "before anything is written");
                assertEquals(0, Files.size(made));
                out.write(text("secret"));
            }

            assertArrayEquals(text("secret"), Files.readAllBytes(made));
            PosixFileAttributes was = Files.readAttributes(like, PosixFileAttributes.class);
            PosixFileAttributes is = Files.readAttributes(made, PosixFileAttributes.class);
            assertEquals(was.owner(), is.owner());
            assertEquals(was.group(), is.group());
        }
    }

    /**
     * Where the system keeps access lists, a file made in the likeness of another has its owner
     * and exactly its list, one that lets only its owner in included, while it is still empty.
     */
    @Test
    void aFileMadeInTheLikenessOfAnotherHasItsAccessListBeforeAByteIsInIt(@TempDir Path directory)
            throws IOException {
        assumeTrue(Files.getFileStore(directory).supportsFileAttributeView("acl")
                && !Files.getFileStore(directory).supportsFileAttributeView("posix"),
                "this system keeps no access lists in place of permissions");
        Path like = Files.write(directory.resolve("like"), text("secret"));
        AclFileAttributeView likeView = Files.getFileAttributeView(like, AclFileAttributeView.class);
        UserPrincipal owner = likeView.getOwner();
        List<AclEntry> ownerOnly = List.of(AclEntry.newBuilder()
                .setType(AclEntryType.ALLOW)
                .setPrincipal(owner)
                .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                .build());
        likeView.setAcl(ownerOnly);
        Path made = directory.resolve("made");

        try (OutputStream out = WholeFile.opened(made, like)) {
            AclFileAttributeView madeView =
                    Files.getFileAttributeView(made, AclFileAttributeView.class);
            assertEquals(ownerOnly, madeView.getAcl(), "before anything is written");
            assertEquals(owner, madeView.getOwner());
            out.write(text("secret"));
        }

        assertArrayEquals(text("secret"), Files.readAllBytes(made));

        WholeFile.replace(like, text("replaced"));

        assertArrayEquals(text("replaced"), Files.readAllBytes(like));
        assertEquals(ownerOnly, likeView.getAcl(), "the file put in its place has its list");
        assertEquals(owner, likeView.getOwner());
    }

    /**
     * A file whose access Java reads none of is not written over: its access is unknown, not
     * none, and a file put in its place could not be given it. A zip file system, which offers
     * neither POSIX permissions nor an access list, is such a place on every system.
     */
    @Test
    void aFileWhoseAccessJavaCannotReadIsRefusedAndKept(@TempDir Path directory)
            throws IOException {
        try (FileSystem zip = FileSystems.newFileSystem(directory.resolve("a.zip"),
                Map.of("create", "true"))) {
            Path file = Files.writeString(zip.getPath("/kept.txt"), "before");

            FileSystemException refused = assertThrows(FileSystemException.class,
                    () -> WholeFile.replace(file, "after".getBytes(StandardCharsets.UTF_8)));

            assertTrue(refused.getMessage().contains("Java reads no access"), refused.getMessage());
            assertEquals("before", Files.readString(file));
            try (Stream<Path> names = Files.list(zip.getPath("/"))) {
                assertEquals(List.of("/kept.txt"), names.map(Path::toString).toList());
            }
        }
    }

    /**
     * What is already at a name a file is created at is refused as the file is made, a link
     * leading nowhere as much as a file, and nothing is written over it or through it.
     */
    @Test
    void aNameThatIsTakenIsRefusedAndNothingIsWrittenThroughIt(@TempDir Path directory)
            throws IOException {
        Path like = Files.write(directory.resolve("like"), text("like"));
        Path taken = Files.write(directory.resolve("taken"), text("earlier"));
        assertThrows(FileAlreadyExistsException.class,
                () -> WholeFile.create(taken, text("later"), like));
        assertArrayEquals(text("earlier"), Files.readAllBytes(taken));

        Path link = directory.resolve("link");
        Path nowhere = directory.resolve("nowhere");
        try {
            Files.createSymbolicLink(link, nowhere.getFileName());
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        assertThrows(FileAlreadyExistsException.class,
                () -> WholeFile.create(link, text("later"), like));
        assertTrue(Files.notExists(nowhere, LinkOption.NOFOLLOW_LINKS),
                "the link was written through");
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
