package souther.cli;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.test.RepositoryLayout;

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
 *
 * <p>Before it starts a Java the launcher reads the version its image states, and refuses one below
 * the root pom's minimum by name; that is asked here too, of images that state what each case
 * needs, around a {@code java} that answers the same way.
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

    /**
     * A Java whose image states a version below the minimum is refused before it is started, with
     * the minimum named, whether JAVA_HOME names it or the java on PATH is a link into it.
     */
    @Test
    void aJavaThatStatesAVersionBelowTheMinimumIsRefusedByName(@TempDir Path work)
            throws Exception {
        int minimum = Integer.parseInt(LAYOUT.rootProperty("souther.java.minimum"));
        String below = "JAVA_VERSION=\"" + (minimum - 4) + ".0.1\"\n";
        String refusal = "souther needs Java " + minimum;

        Run named = runOn(work.resolve("named"), image(work.resolve("named-image"), below), true);
        Run linked = runOn(work.resolve("linked"), image(work.resolve("linked-image"), below), false);

        assertEquals(1, named.status(), named.said());
        assertTrue(named.said().contains(refusal), named.said());
        assertEquals(1, linked.status(), linked.said());
        assertTrue(linked.said().contains(refusal), linked.said());
    }

    /** The refusal names the version as the image states it: an eight states 1.8, and is not
     *  called a Java 1. */
    @Test
    void aRefusalNamesTheVersionTheImageStates(@TempDir Path work) throws Exception {
        Run eight = runOn(work.resolve("eight"),
                image(work.resolve("eight-image"), "JAVA_VERSION=\"1.8.0_402\"\n"), true);

        assertEquals(1, eight.status(), eight.said());
        assertTrue(eight.said().contains("states Java 1.8.0_402."), eight.said());
    }

    /**
     * Only a run of digits is compared. A version this cannot read, a release that states none, no
     * release at all, and the minimum itself start the Java that was found.
     */
    @Test
    void aJavaWhoseVersionCannotBeReadOrIsTheMinimumIsRun(@TempDir Path work) throws Exception {
        String minimum = LAYOUT.rootProperty("souther.java.minimum");
        List<String> wrong = new ArrayList<>();
        int i = 0;
        for (String release : new String[]{"JAVA_VERSION=\"ea\"\n", "IMPLEMENTOR=\"nobody\"\n",
                null, "JAVA_VERSION=\"" + minimum + "\"\n"}) {
            Path at = work.resolve("case-" + i++);
            Run run = runOn(at, image(at.resolve("image"), release), true);
            if (run.status() != THE_JAVA_ON_PATH) {
                wrong.add(release + " ended with " + run.status() + ": " + run.said());
            }
        }
        assertEquals(List.of(), wrong, "the Java found is run");
    }

    /** A JAVA_HOME with no java in it, and a PATH with none on it, are said to be so. */
    @Test
    void noJavaIsSaidToBeNoJava(@TempDir Path work) throws Exception {
        Path empty = Files.createDirectories(work.resolve("empty"));

        ProcessBuilder named = new ProcessBuilder(binary.toString(), "--version");
        named.environment().put("JAVA_HOME", empty.toString());
        Run nothingNamed = started(named);

        ProcessBuilder onPath = new ProcessBuilder(binary.toString(), "--version");
        onPath.environment().remove("JAVA_HOME");
        onPath.environment().put("PATH", empty.toString());
        Run nothingOnPath = started(onPath);

        assertEquals(1, nothingNamed.status(), nothingNamed.said());
        assertTrue(nothingNamed.said().contains("souther found no Java at "), nothingNamed.said());
        assertEquals(1, nothingOnPath.status(), nothingOnPath.said());
        assertTrue(nothingOnPath.said().contains("souther found no Java:"), nothingOnPath.said());
    }

    private static final RepositoryLayout LAYOUT = RepositoryLayout.ofWorkingDirectory();

    /** An image whose java answers as the one on PATH does, with {@code release} as its release
     *  file, or none where it is null. */
    private static Path image(Path at, String release) throws Exception {
        fakeJava(Files.createDirectories(at.resolve("bin")));
        if (release != null) {
            Files.writeString(at.resolve("release"), release);
        }
        return at;
    }

    /** {@code --version} on the Java in {@code image}: named by JAVA_HOME, or reached on PATH
     *  through a link to it. */
    private static Run runOn(Path work, Path image, boolean byJavaHome) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(binary.toString(), "--version");
        Map<String, String> environment = builder.environment();
        environment.put("XDG_CACHE_HOME", work.resolve("cache").toString());
        if (byJavaHome) {
            environment.put("JAVA_HOME", image.toString());
        } else {
            Path bin = Files.createDirectories(work.resolve("bin"));
            Files.createSymbolicLink(bin.resolve("java"), image.resolve("bin").resolve("java"));
            environment.remove("JAVA_HOME");
            environment.put("PATH", bin + File.pathSeparator + environment.get("PATH"));
        }
        return started(builder);
    }

    private static void fakeJava(Path bin) throws Exception {
        Path java = bin.resolve("java");
        Files.writeString(java, "#!/bin/sh\nexit " + THE_JAVA_ON_PATH + "\n");
        Files.setPosixFilePermissions(java, PosixFilePermissions.fromString("rwxr-xr-x"));
    }

    private static Run started(ProcessBuilder builder) throws Exception {
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String said = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Run(process.waitFor(), said);
    }

    private record Run(int status, String said) {
    }

    private static Run run(Path work, Line line, String javaHome) throws Exception {
        Path bin = Files.createDirectories(work.resolve("bin"));
        fakeJava(bin);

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
        return started(builder);
    }
}
