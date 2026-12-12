package souther.cli;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The launcher runs the Java that JAVA_HOME names, and the one on PATH only when JAVA_HOME is unset
 * or empty. A machine with several JDKs keeps an older one as its default often enough, and a
 * package that depends on a JDK of the right version reaches it through JAVA_HOME.
 *
 * <p>The launcher starts the JVM on one of three lines: one that writes a class-data archive, one
 * that reads the archive already there, and one that uses none. Each is asked here. Each case puts
 * first on PATH a {@code java} that answers with a status no JVM gives, so which Java ran is read
 * off the status alone.
 */
class TheLauncherRunsTheJavaJavaHomeNamesIT {

    private static final int THE_JAVA_ON_PATH = 97;

    private static Path binary;
    private static String version;

    @BeforeAll
    static void theBuiltBinary() {
        binary = Path.of(System.getProperty("souther.binary", "target/souther"));
        assertTrue(Files.isExecutable(binary),
                "the prepended launcher is built before this runs: " + binary.toAbsolutePath());
        version = System.getProperty("souther.version");
        assertTrue(version != null && !version.isBlank(), "the build hands over its version");
    }

    /** The line the JVM is started on, and how a run is made to reach it. */
    private enum Line {
        /** A compile, with a cache directory that can be made. */
        WRITES_THE_ARCHIVE,
        /** A command that does not write, with a file where this version's archive goes. */
        READS_THE_ARCHIVE,
        /** A command that does not write, with nothing where the archive goes. */
        USES_NO_ARCHIVE
    }

    @Test
    void aJavaHomeIsRunRatherThanTheJavaOnPath(@TempDir Path work) throws Exception {
        List<String> wrong = new ArrayList<>();
        for (Line line : Line.values()) {
            Run run = run(work.resolve(line.name()), line, System.getProperty("java.home"));
            if (run.status() != 0) {
                wrong.add(line + " ended with " + run.status() + ": " + run.said());
            }
        }
        assertEquals(List.of(), wrong, "the JDK JAVA_HOME names answers on every line");
    }

    @Test
    void anUnsetOrEmptyJavaHomeRunsTheJavaOnPath(@TempDir Path work) throws Exception {
        List<String> wrong = new ArrayList<>();
        for (String javaHome : new String[]{null, ""}) {
            for (Line line : Line.values()) {
                String name = (javaHome == null ? "unset-" : "empty-") + line.name();
                Run run = run(work.resolve(name), line, javaHome);
                if (run.status() != THE_JAVA_ON_PATH) {
                    wrong.add(name + " ended with " + run.status() + ": " + run.said());
                }
            }
        }
        assertEquals(List.of(), wrong, "the java on PATH answers on every line");
    }

    private record Run(int status, String said) {
    }

    private static Run run(Path work, Line line, String javaHome) throws Exception {
        Path bin = Files.createDirectories(work.resolve("bin"));
        Path java = bin.resolve("java");
        Files.writeString(java, "#!/bin/sh\nexit " + THE_JAVA_ON_PATH + "\n");
        Files.setPosixFilePermissions(java, PosixFilePermissions.fromString("rwxr-xr-x"));

        Path cache = work.resolve("cache");
        List<String> command = new ArrayList<>(List.of(binary.toString()));
        switch (line) {
            case WRITES_THE_ARCHIVE -> {
                Path source = work.resolve("trip.sou");
                Files.writeString(source, """
                        module trip exposing ( Draft )

                        data Draft = { who: String }
                        """);
                command.addAll(List.of("compile", "-d", work.resolve("out").toString(),
                        source.toString()));
            }
            case READS_THE_ARCHIVE -> {
                Files.createDirectories(cache.resolve("souther"));
                Files.writeString(cache.resolve("souther").resolve(version + ".jsa"), "");
                command.add("--version");
            }
            case USES_NO_ARCHIVE -> command.add("--version");
        }

        ProcessBuilder builder = new ProcessBuilder(command);
        Map<String, String> environment = builder.environment();
        environment.put("PATH", bin + File.pathSeparator + environment.get("PATH"));
        environment.put("XDG_CACHE_HOME", cache.toString());
        if (javaHome == null) {
            environment.remove("JAVA_HOME");
        } else {
            environment.put("JAVA_HOME", javaHome);
        }
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Run(process.waitFor(), said);
    }
}
