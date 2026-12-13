package souther.cli;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * Outside macOS the JVM encodes file names in the character set of the locale, and with no locale
 * variable set that is ASCII. The launcher sets a UTF-8 locale in that case, so a class named in
 * Japanese is written. A locale the user set is left as it is, and under one that cannot hold the
 * name the compile says which character set refused it and which locale to run under.
 */
class AClassNamedInJapaneseIsWrittenWithNoLocaleSetIT {

    private static Path binary;

    @BeforeAll
    static void theBuiltBinary() {
        binary = Path.of(System.getProperty("souther.binary", "target/souther"));
        assertTrue(Files.isExecutable(binary),
                "the prepended launcher is built before this runs: " + binary.toAbsolutePath());
    }

    @Test
    void withNoLocaleSetTheClassIsWritten(@TempDir Path work) throws Exception {
        Compile run = compile(work, null);

        assertEquals(0, run.status(), "the compile is what the run is judged by: " + run.said());
        assertTrue(Files.isRegularFile(run.out().resolve("trip").resolve("下書き.class")),
                "and it wrote the class under its own name: " + run.said());
    }

    /**
     * A variable set to nothing names no locale, as the C library reads it, and is taken as unset:
     * a service manager or a container can set LANG to nothing. What is asked is the locale the
     * launcher hands the Java it starts, so the Java is one that prints it, and no JVM is started.
     */
    @Test
    void withLangSetToNothingTheJavaIsHandedAUtf8Locale(@TempDir Path work) throws Exception {
        assumeFalse(System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac"),
                "the launcher leaves macOS's locale as it is");
        Path java = Files.createDirectories(work.resolve("image/bin")).resolve("java");
        Files.writeString(java, "#!/bin/sh\nprintf '%s' \"$LC_CTYPE\"\n");
        Files.setPosixFilePermissions(java, PosixFilePermissions.fromString("rwxr-xr-x"));

        ProcessBuilder builder = new ProcessBuilder(binary.toString(), "--version");
        Map<String, String> environment = builder.environment();
        environment.keySet().removeIf(name -> name.startsWith("LC_"));
        environment.put("LANG", "");
        environment.put("JAVA_HOME", work.resolve("image").toString());
        Process process = builder.redirectErrorStream(true).start();
        String handed = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertEquals(0, process.waitFor(), handed);
        assertTrue(handed.endsWith(".UTF-8"), "the Java was handed LC_CTYPE=" + handed);
    }

    @Test
    void underALocaleTheUserSetTheRefusalNamesTheLocale(@TempDir Path work) throws Exception {
        assumeFalse(System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac"),
                "the JVM on macOS writes file names in UTF-8 whatever the locale says");
        Compile run = compile(work, "C");

        assertNotEquals(0, run.status(), "the class cannot be written: " + run.said());
        assertTrue(run.said().contains("LC_ALL=C.UTF-8"),
                "and the compile says which locale to run under: " + run.said());
    }

    /** The name of a source is read from the command line in the same character set, and a name
     *  it cannot hold is refused for the same reason, not taken for a fault of the compiler. */
    @Test
    void underALocaleTheUserSetASourceNamedInJapaneseIsRefusedForTheLocale(@TempDir Path work)
            throws Exception {
        assumeFalse(System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac"),
                "the JVM on macOS reads file names in UTF-8 whatever the locale says");
        Compile run = compile(work, "C", "下書き.sou");

        assertNotEquals(0, run.status(), "the source cannot be named: " + run.said());
        assertTrue(run.said().contains("LC_ALL=C.UTF-8"),
                "and the compile says which locale to run under: " + run.said());
        assertFalse(run.said().contains("internal compiler error"), run.said());
    }

    private record Compile(int status, String said, Path out) {
    }

    private static Compile compile(Path work, String lang) throws Exception {
        return compile(work, lang, "trip.sou");
    }

    private static Compile compile(Path work, String lang, String sourceName) throws Exception {
        Path source = work.resolve(sourceName);
        Files.writeString(source, """
                module trip exposing ( 下書き )

                data 下書き = { who: String }
                """);
        Path out = work.resolve("out");

        ProcessBuilder builder = new ProcessBuilder(binary.toString(),
                "compile", "-d", out.toString(), source.toString());
        Map<String, String> environment = builder.environment();
        environment.keySet().removeIf(name -> name.equals("LANG") || name.startsWith("LC_"));
        if (lang != null) {
            environment.put("LANG", lang);
        }
        environment.put("XDG_CACHE_HOME", work.resolve("cache").toString());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Compile(process.waitFor(), said, out);
    }
}
