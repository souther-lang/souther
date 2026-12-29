package souther.cli;

import souther.cli.CliProcess.Ran;
import souther.compiler.diag.Messages;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Everything the toolchain ships to be read is written in English: the specification, the bundled
 * library topics, the CLI's own topics. A reader who chose no language is therefore answered in
 * English too, because that is the language the answer can be followed up in.
 *
 * <p>The machine's locale is not consulted. It says which language the operating system's own
 * interface is in, which is not evidence about which of the toolchain's languages this reader can
 * read — and taking it as evidence is what made the answer depend on the reader's machine rather
 * than on anything the toolchain decided.
 *
 * <p>What a blank value says is asked through the two-argument
 * {@link Messages#resolveLocale(String, String)}, so what the environment running these tests
 * happens to say does not answer half of the question. The bare invocation is run in an environment
 * that names no language and under a JVM whose locale is Japanese, so the whole path from it to a
 * printed banner is seen without the machine being part of the answer.
 */
class DiagnosticsDefaultToTheLanguageTheDocumentsAreWrittenInTest {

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
    void aBlankValueIsNotAChoice() {
        assertEquals(Locale.JAPANESE, Messages.resolveLocale("  ", "ja"),
                "an option given no value has not named a language");
        assertEquals(Locale.ENGLISH, Messages.resolveLocale(null, "  "));
    }

    @Test
    void aCompileThatChoseNoLanguageAnywhereIsAnsweredInEnglish() throws Exception {
        Path file = write(UNPROVEN);

        String reported = compileWithNoLanguageChosen(file);

        assertTrue(reported.contains("INVARIANT (WARNING)"), reported);
        assertTrue(reported.contains("may violate its invariant"), reported);
        assertFalse(reported.contains("警告"), reported);
    }

    /**
     * {@code souther compile} run with nothing that names a language: no {@code --lang}, no
     * {@code SOUTHER_LANG}, and a JVM whose own locale is Japanese. Both streams, since the point is
     * what a bare invocation prints.
     */
    private static String compileWithNoLanguageChosen(Path file) throws Exception {
        Locale was = Locale.getDefault();
        try {
            Locale.setDefault(Locale.JAPAN);
            Ran ran = compileRun(file);
            return ran.out() + ran.err();
        } finally {
            Locale.setDefault(was);
        }
    }

    /** {@code souther compile} over {@code file}, in an empty environment. */
    private static Ran compileRun(Path file) throws Exception {
        Path scratch = Files.createTempDirectory("souther-lang-out");
        Ran ran = CliInProcess.run(scratch, Map.of(), "compile", file.toString(),
                "-d", scratch.resolve("classes").toString());
        assertEquals(0, ran.code(), "a warning does not fail the compile: " + ran.err());
        return ran;
    }

    private static Path write(String content) throws Exception {
        Path file = Files.createTempDirectory("souther-lang").resolve("probe.sou");
        Files.writeString(file, content);
        return file;
    }
}
