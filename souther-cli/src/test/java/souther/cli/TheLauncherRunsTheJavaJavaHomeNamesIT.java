package souther.cli;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The launcher runs the Java that JAVA_HOME names, and the one on PATH only when JAVA_HOME names
 * none. A machine with several JDKs keeps an older one as its default often enough, and a package
 * that depends on a JDK of the right version reaches it through JAVA_HOME. Each case puts first on
 * PATH a `java` that answers with a status no JVM gives, so which of the two ran is read off the
 * status alone.
 */
class TheLauncherRunsTheJavaJavaHomeNamesIT {

    private static final int THE_JAVA_ON_PATH = 97;

    private static Path binary;

    @BeforeAll
    static void theBuiltBinary() {
        binary = Path.of(System.getProperty("souther.binary", "target/souther"));
        assertTrue(Files.isExecutable(binary),
                "the prepended launcher is built before this runs: " + binary.toAbsolutePath());
    }

    @Test
    void aJavaHomeIsRunRatherThanTheJavaOnPath(@TempDir Path work) throws Exception {
        ProcessBuilder builder = aVersionAskedWithAnotherJavaOnPath(work);
        builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
        Process process = builder.start();
        String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertEquals(0, process.waitFor(), "the JDK JAVA_HOME names answered: " + said);
    }

    @Test
    void withoutAJavaHomeTheJavaOnPathIsRun(@TempDir Path work) throws Exception {
        ProcessBuilder builder = aVersionAskedWithAnotherJavaOnPath(work);
        builder.environment().remove("JAVA_HOME");
        Process process = builder.start();
        String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertEquals(THE_JAVA_ON_PATH, process.waitFor(), "the java on PATH answered: " + said);
    }

    private static ProcessBuilder aVersionAskedWithAnotherJavaOnPath(Path work) throws Exception {
        Path bin = Files.createDirectory(work.resolve("bin"));
        Path java = bin.resolve("java");
        Files.writeString(java, "#!/bin/sh\nexit " + THE_JAVA_ON_PATH + "\n");
        Files.setPosixFilePermissions(java, PosixFilePermissions.fromString("rwxr-xr-x"));

        ProcessBuilder builder = new ProcessBuilder(binary.toString(), "--version");
        Map<String, String> environment = builder.environment();
        environment.put("PATH", bin + File.pathSeparator + environment.get("PATH"));
        environment.put("XDG_CACHE_HOME", work.resolve("cache").toString());
        builder.redirectErrorStream(true);
        return builder;
    }
}
