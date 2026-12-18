package souther.cli.init;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void aFileNoRepositoryHoldsGetsACopyBesideIt(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("pom.xml"), POM);

        String said = run(directory);

        assertEquals(POM, Files.readString(directory.resolve("pom.xml.orig")),
                "the author's own text was replaced and not kept anywhere");
        assertTrue(said.contains("pom.xml.orig"), "the copy is not reported:\n" + said);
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
