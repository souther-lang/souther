package souther.cli;

import souther.cli.CliProcess.Ran;
import souther.compiler.command.Environment;
import souther.compiler.source.SourceId;

import souther.compiler.diag.Located;
import souther.compiler.diag.Messages;
import souther.compiler.diag.msg.InvariantMessage.NothingKnownHereEstablishesTheInvariant;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A warning reaches the command line the way an error does: the same header, the offending line and
 * a caret under it, in the language and the format the flags asked for. A warning is the whole of
 * what the invariant checker has to say about a construction it cannot prove, so one printed without
 * its position cannot be attributed to the construction it is about.
 */
class WarningReportingTest {

    /** One unproven construction, on line 8. */
    private static final String UNPROVEN = """
            data Eaches = Int
                invariant value >= 0

            behavior wrap : (n: Int) -> Eaches
                constructs Eaches
            let wrap (n) = {
                let m = n
                Eaches(m)
            }
            """;

    @Test
    void aWarningIsPrintedWithItsPositionAndSourceLine() throws Exception {
        Path file = write("probe.sou", UNPROVEN);

        String reported = compile(file, "--lang", "en");

        assertTrue(reported.contains("probe.sou:8:5"), reported);      // which file, where in it
        assertTrue(reported.contains("Eaches(m)"), reported);          // the offending line
        assertTrue(reported.contains("^"), reported);                  // the caret under it
        assertTrue(reported.contains("E2011"), reported);
    }

    @Test
    void theHeaderSaysItIsAWarning() throws Exception {
        Path file = write("probe.sou", UNPROVEN);

        String reported = compile(file, "--lang", "en");

        assertTrue(reported.contains("INVARIANT (WARNING)"),
                "a warning that is titled by what it is about still says which severity it is: "
                        + reported);
        assertFalse(reported.contains("ERROR"), reported);
    }

    @Test
    void theWarningFollowsTheChosenLanguage() throws Exception {
        Path file = write("probe.sou", UNPROVEN);

        String ja = compile(file, "--lang", "ja");

        assertTrue(ja.contains("(警告)"), ja);
        String said = Messages.render(new NothingKnownHereEstablishesTheInvariant("Eaches"),
                Locale.JAPANESE);
        assertTrue(ja.contains(said), ja);
    }

    @Test
    void jsonRendersTheWarningAsOneObjectWithItsRegion() throws Exception {
        Path file = write("probe.sou", UNPROVEN);

        String reported = compile(file, "--format", "json", "--lang", "en").strip();

        assertFalse(reported.contains("\n"), "one diagnostic is one line, not an array: " + reported);
        assertTrue(reported.startsWith("{") && reported.endsWith("}"), reported);
        assertTrue(reported.contains("\"severity\":\"warning\""), reported);
        assertTrue(reported.contains("\"code\":\"E2011\""), reported);
        assertTrue(reported.contains("\"file\":\"probe.sou\""), reported);
        assertTrue(reported.contains("\"startLine\":8"), reported);
    }

    /**
     * A compile of one file names that file, as a compile of several does, and the line is quoted
     * from it.
     *
     * <p>It used to name none, on the grounds that the caller knows the file it handed over. What
     * the renderer then had to do was fall back to the one file it was given — and a secondary in
     * that same file, which named it, read as being somewhere else.
     */
    @Test
    void aSingleFileWarningNamesTheOneSourceAndIsQuotedFromIt() throws Exception {
        Path file = write("probe.sou", UNPROVEN);
        List<Located> warnings = new ArrayList<>();

        Main.compileToDir(List.of(file), Files.createTempDirectory("souther-warn-out"),
                List.of(), warnings);

        assertEquals(1, warnings.size(), warnings.toString());
        assertEquals(new SourceId("0"), warnings.get(0).context().filedUnder().orElse(null),
                "the one source is a source, and a warning in it says so");
        assertTrue(compile(file, "--lang", "en").contains("probe.sou:8:5"));
    }

    @Test
    void aWarningNamesTheFileOfTheModuleItIsIn() throws Exception {
        Path dir = Files.createTempDirectory("souther-warn");
        Path a = dir.resolve("a.sou");
        Path b = dir.resolve("b.sou");
        Files.writeString(a, """
                module a exposing ( Eaches, wrap )

                data Eaches = Int
                    invariant value >= 0

                behavior wrap : (n: Int) -> Eaches
                    constructs Eaches
                let wrap (n) = {
                    let m = n
                    Eaches(m)
                }
                """);
        Files.writeString(b, """
                module b

                import a ( Eaches )

                data Box = { it: Eaches }
                """);

        String reported = capture("compile", "--lang", "en", a.toString(), b.toString(),
                "-d", Files.createTempDirectory("souther-warn-out").toString()).err();

        assertTrue(reported.contains("a.sou:10:5"),
                "the warning belongs to the module that declares the construction: " + reported);
        assertFalse(reported.contains("b.sou"), reported);
    }

    @Test
    void runWarnsOnStderrAndKeepsItsResultOnStdout() throws Exception {
        Path file = write("probe.sou", UNPROVEN);

        Captured ran = capture("run", "--lang", "en", file.toString(), "--input", "5");

        assertEquals("5", ran.out().strip(),
                "a caller piping the result reads the behavior's output and nothing else");
        assertTrue(ran.err().contains("probe.sou:8:5"), ran.err());
    }

    /**
     * The run that aborts is the one the warning predicted, so it is the last one that should
     * swallow it. The compile finishes before the run begins, so the warnings are already the whole
     * set by the time the abort is raised, and {@code Main} renders them from its catch.
     *
     * <p>Driven through {@link Runner} rather than {@link Main#main}, because the failing path ends
     * in {@code System.exit} and would take the test JVM with it.
     */
    @Test
    void theWarningsSurviveARunThatAborts() throws Exception {
        Path file = write("probe.sou", UNPROVEN);
        List<Located> warnings = new ArrayList<>();

        Environment environment = CliInProcess.environment(file.getParent(),
                InputStream.nullInputStream(), OutputStream.nullOutputStream(),
                OutputStream.nullOutputStream());
        Runner.Invocation invocation = Runner.parse(new String[]{file.toString(), "--input", "-1"},
                environment);
        assertThrows(Runner.RunException.class,
                () -> Runner.run(invocation, invocation.sources(), warnings,
                        environment.compileTerms()));

        assertEquals(1, warnings.size(), warnings.toString());
        assertEquals("E2011", warnings.get(0).diagnostic().code());
    }

    @Test
    void runKeepsTheStreamsApartInJsonToo() throws Exception {
        Path file = write("probe.sou", UNPROVEN);

        Captured ran = capture(
                "run", "--format", "json", "--lang", "en", file.toString(), "--input", "5");

        assertEquals("5", ran.out().strip());
        assertTrue(ran.err().contains("\"severity\":\"warning\""), ran.err());
    }

    /** What {@code souther compile} writes to stderr for {@code file}. */
    private static String compile(Path file, String... flags) throws Exception {
        List<String> args = new ArrayList<>(List.of("compile"));
        args.addAll(List.of(flags));
        args.add(file.toString());
        args.add("-d");
        args.add(Files.createTempDirectory("souther-warn-out").toString());
        return capture(args.toArray(new String[0])).err();
    }

    /** What a run wrote to each stream. Both are captured because the point of several of these
     *  tests is that the two carry different things. */
    private record Captured(String out, String err) {}

    /** A run that warns, which a warning does not fail. */
    private static Captured capture(String... args) {
        Ran ran = CliInProcess.run(args);
        assertEquals(0, ran.code(), "a warning does not fail the command: " + ran.err());
        return new Captured(ran.out(), ran.err());
    }

    private static Path write(String name, String content) throws Exception {
        Path file = Files.createTempDirectory("souther-warn").resolve(name);
        Files.writeString(file, content);
        return file;
    }
}
