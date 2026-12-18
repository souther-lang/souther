package souther.cli.init;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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

    /** A build of each kind this command edits, with the settings that name its project. */
    enum Build {
        MAVEN("pom.xml", POM, null, null),
        GRADLE("build.gradle", """
                plugins {
                    id 'java'
                }

                group = 'com.acme'
                """, "settings.gradle", "rootProject.name = 'billing'\n"),
        GRADLE_KOTLIN("build.gradle.kts", """
                plugins {
                    java
                }

                group = "com.acme"
                """, "settings.gradle.kts", "rootProject.name = \"billing\"\n");

        final String file;
        final String text;
        final String settings;
        final String settingsText;

        Build(String file, String text, String settings, String settingsText) {
            this.file = file;
            this.text = text;
            this.settings = settings;
            this.settingsText = settingsText;
        }

        void writeInto(Path directory) throws IOException {
            Files.writeString(directory.resolve(file), text);
            if (settings != null) {
                Files.writeString(directory.resolve(settings), settingsText);
            }
        }
    }

    /**
     * The copy is the file as it was, byte for byte, for every kind of build. A second run has
     * nothing left to add, so it edits nothing and leaves no second copy.
     */
    @ParameterizedTest
    @EnumSource(Build.class)
    void everyBuildThisEditsGetsOneCopyOfWhatItWas(Build build, @TempDir Path directory)
            throws IOException {
        build.writeInto(directory);

        String said = run(directory);

        assertEquals(build.text, Files.readString(directory.resolve(build.file + ".orig")),
                "the author's own text was replaced and not kept anywhere");
        assertTrue(said.contains(build.file + ".orig"), "the copy is not reported:\n" + said);
        assertFalse(build.text.equals(Files.readString(directory.resolve(build.file))),
                "nothing was edited, so this says nothing about the copy");

        String again = run(directory);

        assertFalse(Files.exists(directory.resolve(build.file + ".2.orig")),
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
    void theCopyIsTheFileItselfAndReadableByNobodyItKeepsOut(@TempDir Path directory)
            throws IOException {
        assumeTrue(Files.getFileStore(directory).supportsFileAttributeView("posix"));
        Path pom = Files.writeString(directory.resolve("pom.xml"), POM);
        Files.setPosixFilePermissions(pom, PosixFilePermissions.fromString("rw-------"));
        Object file = Files.readAttributes(pom, BasicFileAttributes.class).fileKey();
        assumeTrue(file != null, "this system names no file apart from its path");

        run(directory);

        Path copy = directory.resolve("pom.xml.orig");
        assertEquals(file, Files.readAttributes(copy, BasicFileAttributes.class).fileKey(),
                "the copy is a new file, which carries only the access Java can copy");
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(copy)));
        assertFalse(file.equals(Files.readAttributes(pom, BasicFileAttributes.class).fileKey()),
                "the edit was written into the file the copy is");
    }

    /**
     * A copy that cannot be kept leaves the build file as it was. The build file here is a link to
     * a file elsewhere, which is the one edited, and the copy goes beside the link, in a directory
     * nothing can be made in: were the file edited first, the edit would succeed and the author's
     * text would be nowhere.
     */
    @Test
    void aCopyThatCannotBeKeptLeavesTheBuildFileAsItWas(@TempDir Path root) throws IOException {
        assumeTrue(Files.getFileStore(root).supportsFileAttributeView("posix"));
        Path elsewhere = Files.createDirectories(root.resolve("elsewhere"));
        Path pom = Files.writeString(elsewhere.resolve("pom.xml"), POM);
        Path project = Files.createDirectories(root.resolve("project"));
        Files.createDirectories(project.resolve("src"));
        try {
            Files.createSymbolicLink(project.resolve("pom.xml"), pom);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        Set<PosixFilePermission> was = Files.getPosixFilePermissions(project);
        Files.setPosixFilePermissions(project, PosixFilePermissions.fromString("r-x------"));
        try {
            assumeTrue(!Files.isWritable(project),
                    "this user writes a directory whatever its permissions");

            int code = InitCommand.run(new String[0], Locale.ENGLISH,
                    new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                    new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                    project, "9.9.9", Map.of("PATH", System.getenv("PATH")));

            assertFalse(code == 0, "a run that kept no copy said it succeeded");
            assertEquals(POM, Files.readString(pom), "the build file was edited with no copy kept");
        } finally {
            Files.setPosixFilePermissions(project, was);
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
