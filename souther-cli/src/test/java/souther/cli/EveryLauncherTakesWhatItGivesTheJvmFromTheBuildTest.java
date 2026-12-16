package souther.cli;

import org.junit.jupiter.api.Test;
import souther.lsp.ToolingMetadata;
import souther.test.RepositoryLayout;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The stack a launcher gives the JVM, the object layout, and the Java it refuses to run below, are
 * the root pom's, and no launcher or packaging states any of them of its own.
 *
 * <p>The stack is what holds the bound on what a definition may say
 * ([#source-structural-complexity-is-bounded]): every phase descends what it builds by recursion,
 * and a source at the bound needs about a megabyte, which is more than a platform's default on some
 * of the platforms this runs on. A launcher that gave the JVM less would refuse a source the
 * compiler supports, and would refuse it only where that launcher is the one in use.
 *
 * <p>Each distribution reaches the JVM through a launcher of its own, and each takes the values from
 * the build rather than agreeing with the others by hand. The launchers are filtered when they are
 * packaged, so what is asked of them is that every place they hand a value over names the
 * property, and that the root pom states it. The packaging runs outside the build, so it reads what
 * it needs out of the jar it packages, from the tooling metadata every client reads.
 *
 * <p>Which files are asked is found by walking the directories they are written in, not by a list
 * of them: a launcher added beside the others, or a script added to {@code bin/} or
 * {@code packaging/}, is held to this without being named here.
 *
 * <p>What a comment says about the flag is not the flag, so comments are dropped before anything is
 * read out.
 */
class EveryLauncherTakesWhatItGivesTheJvmFromTheBuildTest {

    private static final Pattern STACK = Pattern.compile("-Xss(\\S+)");
    /** The comparison each launcher refuses an older Java by: {@code LSS} in a batch file, and
     *  {@code -lt} in a shell script. */
    private static final Pattern MINIMUM = Pattern.compile("(?:LSS|-lt) (\\S+)");
    /**
     * A Java named by a number: where a launcher says what it needs, as in "a JDK 25", or the way a
     * distribution names it, as a package such as {@code openjdk-25-jdk-headless} or
     * {@code jdk25-openjdk}, or a directory such as {@code java-25-openjdk}.
     */
    private static final Pattern A_JAVA_BY_NAME =
            Pattern.compile("(?:Java |JDK |java-|jdk|openjdk-)(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern COMMENT = Pattern.compile("^\\s*(#|rem\\s|rem$).*", Pattern.CASE_INSENSITIVE);

    private static final RepositoryLayout LAYOUT = RepositoryLayout.ofWorkingDirectory();

    @Test
    void everyLauncherHandsTheJvmTheStackTheRootPomStates() throws Exception {
        assertFalse(LAYOUT.rootProperty("souther.jvm.stack").isBlank());
        for (Path launcher : launchers()) {
            List<String> given = read(launcher, STACK);

            assertFalse(given.isEmpty(), launcher + " gives the JVM no stack outside its comments,"
                    + " so a source at the supported bound is refused wherever it is the launcher"
                    + " in use");
            for (String stack : given) {
                assertEquals("@souther.jvm.stack@", stack, launcher + " states a stack of its own");
            }
        }
    }

    /** Every line that starts the JVM hands it the object layout beside the stack, so a compile
     *  holds what it holds in the same room whichever line started it. */
    @Test
    void everyLineThatStartsTheJvmHandsItTheLayoutTheRootPomStates() throws Exception {
        assertFalse(LAYOUT.rootProperty("souther.jvm.layout").isBlank());
        for (Path launcher : launchers()) {
            List<String> withoutIt = new ArrayList<>();
            for (String line : Files.readString(launcher).split("\\R")) {
                if (!COMMENT.matcher(line).matches() && STACK.matcher(line).find()
                        && !line.contains("@souther.jvm.layout@")) {
                    withoutIt.add(line);
                }
            }
            assertEquals(List.of(), withoutIt, launcher + " starts the JVM without the layout");
        }
    }

    /**
     * Below the minimum a JVM refuses the layout flag as an option it does not know, or the classes
     * for their class file version, and neither names the Java to run instead; so every launcher
     * compares the Java it found with the minimum before it starts it.
     */
    @Test
    void everyLauncherRefusesAJavaBelowTheOneTheRootPomStates() throws Exception {
        assertFalse(LAYOUT.rootProperty("souther.java.minimum").isBlank());
        for (Path launcher : launchers()) {
            List<String> compared = read(launcher, MINIMUM);

            assertFalse(compared.isEmpty(), launcher + " compares the Java it found with nothing");
            for (String minimum : compared) {
                assertEquals("@souther.java.minimum@", minimum,
                        launcher + " states a Java of its own");
            }
            assertEquals(List.of(), read(launcher, A_JAVA_BY_NAME),
                    launcher + " tells its reader of a Java by a number of its own");
        }
    }

    @Test
    void theWindowsImageTakesItsJvmArgumentsFromTheJar() throws Exception {
        String script = Files.readString(LAYOUT.root().resolve("bin/package-windows.ps1"));

        assertTrue(script.contains(ToolingMetadata.RESOURCE) && script.contains("requiredJvmArgs"),
                "the packaging reads the JVM arguments from " + ToolingMetadata.RESOURCE);
    }

    /**
     * The Linux packages depend on a JDK, and run under it, by its feature release. That release is
     * the one the jar states in its tooling metadata, read by the packaging script and filled into
     * every file it packages from.
     */
    @Test
    void theLinuxPackagingTakesTheJavaFromTheJar() throws Exception {
        String packaging = Files.readString(LAYOUT.root().resolve("bin/package-linux.sh"));
        assertTrue(packaging.contains(ToolingMetadata.RESOURCE) && packaging.contains("minimumFeature"),
                "the packaging reads the Java it needs from " + ToolingMetadata.RESOURCE);

        Path linux = LAYOUT.root().resolve("packaging/linux");
        for (String packager : List.of("debian", "archlinux")) {
            assertTrue(Files.readString(linux.resolve(packager).resolve("souther"))
                            .contains("@souther.java.minimum@"),
                    "the " + packager + " script on PATH runs under the Java the jar states");
        }
    }

    /**
     * Nothing that packages or installs a distribution states a stack or names a Java by its number:
     * every file under {@code bin/} and {@code packaging/}, and the Windows installer. The smoke test
     * of the Linux packages is the one file left out: it installs an older JDK beside the one the
     * package depends on, and names that one by its number.
     */
    @Test
    void nothingThatPackagesADistributionStatesWhatTheBuildDoes() throws Exception {
        List<Path> files = new ArrayList<>(walked(LAYOUT.root().resolve("bin")));
        files.addAll(walked(LAYOUT.root().resolve("packaging")));
        files.add(LAYOUT.root().resolve("install.ps1"));
        files.removeIf(file -> file.endsWith(Path.of("packaging/linux/smoke.sh")));

        assertTrue(files.stream().anyMatch(file -> file.endsWith("package-linux.sh")),
                "the walk reaches the packaging scripts: " + files);
        for (Path file : files) {
            assertEquals(List.of(), read(file, STACK), file + " states a stack of its own");
            assertEquals(List.of(), read(file, A_JAVA_BY_NAME), file + " names a Java of its own");
        }
    }

    private static List<Path> launchers() throws Exception {
        List<Path> launchers = walked(
                LAYOUT.moduleNamed("souther-cli").resolve("src/main/launcher"));
        assertTrue(launchers.size() >= 2,
                "the walk reaches the shell and the batch launcher: " + launchers);
        return launchers;
    }

    private static List<Path> walked(Path directory) throws Exception {
        try (Stream<Path> walk = Files.walk(directory)) {
            return walk.filter(Files::isRegularFile).sorted().toList();
        }
    }

    /** What {@code pattern} captures on every line of {@code file} that is not a comment. */
    private static List<String> read(Path file, Pattern pattern) throws Exception {
        List<String> found = new ArrayList<>();
        for (String line : Files.readString(file).split("\\R")) {
            if (COMMENT.matcher(line).matches()) {
                continue;
            }
            Matcher said = pattern.matcher(line);
            while (said.find()) {
                found.add(said.group(1));
            }
        }
        return found;
    }
}
