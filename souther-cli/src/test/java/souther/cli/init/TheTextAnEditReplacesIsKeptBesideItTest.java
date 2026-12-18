package souther.cli.init;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A build file this command edits leaves its previous text beside it, whatever else may hold it.
 *
 * <p>A repository that tracks the file is not asked whether it does. Asking it means running its
 * version control in the project, and the project's own configuration decides what that runs.
 */
class TheTextAnEditReplacesIsKeptBesideItTest {

    private static final String POM = """
            <project>
              <groupId>com.acme</groupId>
              <artifactId>billing</artifactId>
            </project>
            """;

    /**
     * The copy is the file as it was, byte for byte. A second run has nothing left to add, so it
     * edits nothing and leaves no second copy. One build stands for every kind: what is kept, and
     * when, is decided after the kind has made its text, by one path all of them take.
     */
    @Test
    void anEditedBuildGetsOneCopyOfWhatItWas(@TempDir Path directory) throws IOException {
        Path pom = Files.writeString(directory.resolve("pom.xml"), POM);

        String said = run(directory);

        assertEquals(POM, Files.readString(directory.resolve("pom.xml.orig")),
                "the author's own text was replaced and not kept anywhere");
        assertTrue(said.contains("pom.xml.orig"), "the copy is not reported:\n" + said);
        assertFalse(POM.equals(Files.readString(pom)),
                "nothing was edited, so this says nothing about the copy");

        String again = run(directory);

        assertFalse(Files.exists(directory.resolve("pom.xml.2.orig")),
                "a run that edits nothing left a copy");
        assertFalse(again.contains(".orig"), again);
    }

    /**
     * The copy is open to nobody the build file keeps out. A build file can hold a credential, and
     * a copy made with the permissions any new file gets would hand it to everyone the directory
     * lets read. The copy is the file itself under a second name, so whatever access the system
     * keeps on it — an access list as much as the permissions — is the copy's without being copied.
     */
    @Test
    void theCopyIsTheFileItselfAndReadableByNobodyItKeepsOut(@TempDir Path root)
            throws IOException {
        Path directory = Files.createDirectories(root.resolve("project"));
        Path pom = Files.writeString(directory.resolve("pom.xml"), POM);
        boolean posix = Files.getFileStore(directory).supportsFileAttributeView("posix");
        if (posix) {
            Files.setPosixFilePermissions(pom, PosixFilePermissions.fromString("rw-------"));
        }
        // A name of the test's own for the file as it was, to ask afterwards which file is which.
        Path witness = Files.createLink(root.resolve("witness"), pom);

        run(directory);

        Path copy = directory.resolve("pom.xml.orig");
        assertTrue(Files.isSameFile(copy, witness),
                "the copy is a new file, which carries only the access Java can copy");
        assertFalse(Files.isSameFile(pom, witness), "the edit was written into the file the copy is");
        assertEquals(POM, Files.readString(copy));
        if (posix) {
            assertEquals("rw-------",
                    PosixFilePermissions.toString(Files.getPosixFilePermissions(copy)));
        }
    }

    /**
     * A copy that cannot be kept leaves the build file as it was, and nothing else is kept in its
     * place. The build file here is a link to a file elsewhere, which is the one edited, and the
     * second name goes beside the link, in a directory no name can be made in — as no second name
     * can be made on a file system without links: were the file edited first, the edit would
     * succeed and the author's text would be nowhere.
     */
    @Test
    void aCopyThatCannotBeKeptLeavesTheBuildFileAsItWas(@TempDir Path root) throws IOException {
        Path elsewhere = Files.createDirectories(root.resolve("elsewhere"));
        Path pom = Files.writeString(elsewhere.resolve("pom.xml"), POM);
        Path project = Files.createDirectories(root.resolve("project"));
        Files.createDirectories(project.resolve("src"));
        try {
            Files.createSymbolicLink(project.resolve("pom.xml"), pom);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        try (ClosedToNewNames _ = ClosedToNewNames.of(project, pom)) {
            Ran ran = ran(project, Backups::preserve);

            assertEquals(POM, Files.readString(pom),
                    "the build file was edited with no copy kept: " + ran);
            assertFalse(Files.exists(project.resolve("pom.xml.orig"), LinkOption.NOFOLLOW_LINKS),
                    ran.toString());
            assertFalse(ran.code() == 0, "a run that kept no copy said it succeeded: " + ran);
        }
    }

    /**
     * The same on every system, the second name refused as a file system without links refuses it:
     * nothing in the project is written, the layout's files included, and the reason is said.
     */
    @Test
    void aBuildWhoseTextCannotBeKeptIsNotEditedAndNothingIsWritten(@TempDir Path directory)
            throws IOException {
        Files.writeString(directory.resolve("pom.xml"), POM);
        Map<String, String> before = tree(directory);

        Ran ran = ran(directory, file -> {
            throw new FileSystemException(file.toString(), null, "no second name is made here");
        });

        assertEquals(before, tree(directory), "the run wrote something: " + ran);
        assertTrue(ran.err().contains("no second name is made here"), ran.toString());
        assertFalse(ran.code() == 0, "a run that kept no copy said it succeeded: " + ran);
    }

    /**
     * A build file the run may not write over is not edited and is given no second name, so the
     * project is as it was: the name would say the file was edited. Refused before the name is
     * made, because a second name of a file Windows marks read-only is read-only too and could not
     * be taken back.
     */
    @Test
    void aBuildFileThatCannotBeWrittenOverLeavesNoSecondNameBehind(@TempDir Path directory)
            throws IOException {
        Path pom = Files.writeString(directory.resolve("pom.xml"), POM);
        if (Files.getFileStore(pom).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(pom, PosixFilePermissions.fromString("r--r--r--"));
        } else {
            Files.setAttribute(pom, "dos:readonly", true);
        }
        assumeTrue(!Files.isWritable(pom), "this user writes a file whatever its access");
        Map<String, String> before = tree(directory);

        Ran ran = ran(directory, Backups::preserve);

        assertEquals(before, tree(directory), "the run left something: " + ran);
        assertFalse(ran.code() == 0, "a run that edited nothing said it succeeded: " + ran);
    }

    /**
     * A move into place that fails once the second name is made takes the name back, so the
     * project is as it was. The move is failed by taking away what it moves, which every system
     * refuses the same way.
     */
    @Test
    void aMoveThatFailsAfterTheCopyTakesTheCopyBack(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("pom.xml"), POM);
        Map<String, String> before = tree(directory);

        Ran ran = ran(directory, file -> {
            Path kept = Backups.preserve(file);
            withoutWhatIsMoved(directory);
            return kept;
        });

        assertEquals(before, tree(directory), "the run left something: " + ran);
        assertFalse(ran.code() == 0, "a run that edited nothing said it succeeded: " + ran);
    }

    /**
     * Where the build file's name no longer names the file the copy does when the move fails, the
     * copy is the only name the author's text has, and it is kept.
     */
    @Test
    void aCopyThatIsTheOnlyNameOfTheTextIsKept(@TempDir Path directory) throws IOException {
        Path pom = Files.writeString(directory.resolve("pom.xml"), POM);

        Ran ran = ran(directory, file -> {
            Path kept = Backups.preserve(file);
            Files.move(Files.writeString(directory.resolve("other"), "other"), pom,
                    StandardCopyOption.REPLACE_EXISTING);
            withoutWhatIsMoved(directory);
            return kept;
        });

        assertEquals(POM, Files.readString(directory.resolve("pom.xml.orig")), ran.toString());
        assertFalse(ran.code() == 0, "a run that edited nothing said it succeeded: " + ran);
    }

    /** Deletes the text written beside a file in {@code directory} and not yet moved. */
    private static void withoutWhatIsMoved(Path directory) throws IOException {
        try (Stream<Path> all = Files.list(directory)) {
            List<Path> parts = all.filter(path -> path.getFileName().toString().endsWith(".part"))
                    .toList();
            assertEquals(1, parts.size(), "what is moved: " + parts);
            Files.delete(parts.getFirst());
        }
    }

    /** What a run printed and answered, to be said wherever an assertion about it fails. */
    private record Ran(int code, String out, String err) {
        @Override
        public String toString() {
            return "exit " + code + "\n--- out\n" + out + "--- err\n" + err;
        }
    }

    private static Ran ran(Path here, Backups.Keeping keeping) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = InitCommand.run(new String[0], Locale.ENGLISH,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), here, "9.9.9",
                Map.of("PATH", System.getenv("PATH")), keeping);
        return new Ran(code, out.toString(StandardCharsets.UTF_8),
                err.toString(StandardCharsets.UTF_8));
    }

    /** Every name under {@code directory}, with what a file holds, so a write of any kind shows. */
    private static Map<String, String> tree(Path directory) throws IOException {
        Map<String, String> found = new TreeMap<>();
        try (Stream<Path> all = Files.walk(directory)) {
            for (Path each : (Iterable<Path>) all::iterator) {
                found.put(directory.relativize(each).toString(),
                        Files.isRegularFile(each, LinkOption.NOFOLLOW_LINKS)
                                ? Files.readString(each) : "");
            }
        }
        return found;
    }

    /**
     * A directory no second name for {@code linked} can be made in for as long as this is open, by
     * whichever access the system keeps: its permissions, or an entry ahead of the rest of its
     * access list refusing its owner a new file. Skipped where the name is made all the same — for
     * a user every permission lets in, or where the system checks a link against something else —
     * and then {@link #aBuildWhoseTextCannotBeKeptIsNotEditedAndNothingIsWritten} is what holds the
     * run to a refused name there.
     */
    private record ClosedToNewNames(Reopening reopening) implements AutoCloseable {

        interface Reopening {
            void reopen() throws IOException;
        }

        static ClosedToNewNames of(Path directory, Path linked) throws IOException {
            ClosedToNewNames closed;
            PosixFileAttributeView posix =
                    Files.getFileAttributeView(directory, PosixFileAttributeView.class);
            AclFileAttributeView acl =
                    Files.getFileAttributeView(directory, AclFileAttributeView.class);
            if (posix != null) {
                Set<PosixFilePermission> was = posix.readAttributes().permissions();
                closed = new ClosedToNewNames(() -> posix.setPermissions(was));
                posix.setPermissions(PosixFilePermissions.fromString("r-x------"));
            } else if (acl != null) {
                List<AclEntry> list = acl.getAcl();
                closed = new ClosedToNewNames(() -> acl.setAcl(list));
                List<AclEntry> refusing = new ArrayList<>();
                refusing.add(AclEntry.newBuilder()
                        .setType(AclEntryType.DENY)
                        .setPrincipal(acl.getOwner())
                        .setPermissions(AclEntryPermission.ADD_FILE,
                                AclEntryPermission.ADD_SUBDIRECTORY)
                        .build());
                refusing.addAll(list);
                acl.setAcl(refusing);
            } else {
                assumeTrue(false, "this system keeps no access a test can close a directory with");
                throw new IllegalStateException();
            }
            // Asked with the very thing the run does there, a second name for {@code linked}: a
            // system can refuse a new file and make a link all the same, as Windows does here.
            try {
                Files.delete(Files.createLink(directory.resolve("probe"), linked));
                closed.close();
                assumeTrue(false, "a second name is made in this directory whatever its access");
            } catch (IOException refused) {
                // closed to it, as meant
            }
            return closed;
        }

        @Override
        public void close() throws IOException {
            reopening.reopen();
        }
    }

    /**
     * A tracked, unmodified file in a repository whose configuration names a command git runs
     * while answering whether the file has changed: a clean filter, which {@code git diff} runs
     * on a file whose time no longer matches the index, as it never does in a project unpacked
     * from an archive. The copy is left, and the command is not run.
     *
     * <p>Git is run here to lay the repository out, and its configuration is written after the
     * commit, so nothing this test does runs the filter.
     */
    @Test
    void aFileARepositoryHoldsGetsACopyAndTheRepositoryRunsNothing(@TempDir Path directory)
            throws Exception {
        git(directory, "init", "--quiet");
        Files.writeString(directory.resolve("pom.xml"), POM);
        git(directory, "add", "pom.xml");
        git(directory, "-c", "user.email=t@example.com", "-c", "user.name=T",
                "commit", "--quiet", "-m", "the pom");
        Files.writeString(directory.resolve(".gitattributes"), "pom.xml filter=planted\n");
        git(directory, "config", "filter.planted.clean", "touch ran && cat");
        Files.setLastModifiedTime(directory.resolve("pom.xml"),
                FileTime.from(Instant.parse("2020-01-01T00:00:00Z")));

        String said = run(directory);

        assertFalse(Files.exists(directory.resolve("ran")),
                "a command the project's repository names was run");
        assertEquals(POM, Files.readString(directory.resolve("pom.xml.orig")),
                "the text a tracked file had is not kept beside it");
        assertTrue(said.contains("pom.xml.orig"), "the copy is not reported:\n" + said);
        assertFalse(POM.equals(Files.readString(directory.resolve("pom.xml"))),
                "nothing was edited, so this says nothing about the copy");
    }

    /** A copy an earlier run left is the text before that run, and this run's goes beside it. */
    @Test
    void aCopyAnEarlierRunLeftIsNotWrittenOver(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("pom.xml"), POM);
        String earlier = "<project><!-- before the earlier run --></project>\n";
        Files.writeString(directory.resolve("pom.xml.orig"), earlier);

        String said = run(directory);

        assertEquals(earlier, Files.readString(directory.resolve("pom.xml.orig")),
                "the copy an earlier run left was written over");
        assertEquals(POM, Files.readString(directory.resolve("pom.xml.2.orig")),
                "this run's copy is not beside it");
        assertTrue(said.contains("pom.xml.2.orig"), "the copy is not reported:\n" + said);
    }

    /** Runs the command in {@code here} with this process's {@code PATH}, so a git is on it. */
    private static String run(Path here) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = InitCommand.run(new String[0], Locale.ENGLISH,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), here, "9.9.9",
                Map.of("PATH", System.getenv("PATH")));
        assertEquals(0, code, err.toString(StandardCharsets.UTF_8));
        return out.toString(StandardCharsets.UTF_8);
    }

    /**
     * Runs git in {@code directory}, and fails the test where it could not be run.
     *
     * <p>Not skipped where git is missing. A repository this could not lay out would leave the
     * test asking about a directory with nothing in it to run.
     */
    private static void git(Path directory, String... arguments) throws Exception {
        String[] line = new String[arguments.length + 1];
        line[0] = "git";
        System.arraycopy(arguments, 0, line, 1, arguments.length);
        Process process = new ProcessBuilder(line)
                .directory(directory.toFile())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectErrorStream(false)
                .start();
        process.waitFor();
        assertEquals(0, process.exitValue(), "git failed: " + String.join(" ", line));
    }
}
