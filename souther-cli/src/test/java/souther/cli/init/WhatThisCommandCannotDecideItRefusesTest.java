package souther.cli.init;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Where this command has no answer, it says so and writes nothing.
 *
 * <p>Every refusal here is a decision somebody else's to make. A group and an artifact are chosen by
 * a person; the coordinate of a project that has a build is written in that build; a module name
 * that does not follow from a coordinate is one the author has to write. Answering any of them with
 * a plausible default is how a project ends up with a name nobody meant and a directory nobody can
 * rename.
 */
class WhatThisCommandCannotDecideItRefusesTest {

    @Test
    void aProjectIsNotStartedWithoutACoordinate(@TempDir Path directory) throws IOException {
        Run run = run(directory);

        assertEquals(2, run.code());
        assertTrue(run.err().contains("<groupId>:<artifactId>"), run.err());
        try (Stream<Path> wrote = Files.list(directory)) {
            assertEquals(List.of(), wrote.toList(), "a refusal wrote something");
        }
    }

    @Test
    void halfACoordinateIsNotACoordinate(@TempDir Path directory) {
        for (String written : List.of("hello", ":hello", "com.example:", "a:b:c")) {
            Run run = run(directory, written);

            assertEquals(2, run.code(), written + " was read as a coordinate");
            assertTrue(run.err().contains(written), run.err());
        }
    }

    /**
     * A half that is no part of a coordinate is refused: nothing is written outside the directory
     * this runs in.
     */
    @Test
    void aHalfThatIsNoPartOfACoordinateIsRefusedAndNothingIsWritten(@TempDir Path directory)
            throws IOException {
        for (String written : List.of("com.acme:../x", "com.acme:a/b", "com.acme:.x", "../x:y")) {
            Run run = run(directory, written, "--module", "m");

            assertEquals(2, run.code(), written + " was taken");
            try (Stream<Path> wrote = Files.list(directory)) {
                assertEquals(List.of(), wrote.toList(), written);
            }
            assertFalse(Files.exists(directory.resolveSibling("x")), written);
        }
    }

    /**
     * Every name this command derives that reaches a disk is one every disk keeps: the directory
     * it makes for the artifactId, the model's file named after the module, and the package the
     * module's classes are compiled into. Where one is not, nothing is written, and what was
     * refused is named. A directory given with {@code --dir} is the author's, and the artifactId
     * is then only a coordinate's.
     */
    @Test
    void aNameThisCommandDerivesIsOneEveryDiskKeepsOrNothingIsWritten(@TempDir Path directory)
            throws IOException {
        Map<List<String>, String> refused = Map.of(
                List.of("com.acme:aux", "--module", "m"), "aux/",
                List.of("com.acme:Con.app", "--module", "m"), "Con.app/",
                List.of("com.acme:demo", "--module", "aux"), "src/main/souther/aux.sou",
                List.of("com.acme:demo", "--module", "acme.con"), "acme/con/",
                List.of("aux:demo"), "aux/demo/",
                List.of("com.acme:aux", "--dir", "demo"), "com/acme/aux/",
                List.of("--build", "none", "--module", "nul"), "src/main/souther/nul.sou");
        for (Map.Entry<List<String>, String> each : refused.entrySet()) {
            Run run = run(directory, each.getKey().toArray(String[]::new));

            assertEquals(2, run.code(), each.getKey() + " was taken");
            assertTrue(run.err().contains(each.getValue()), each.getKey() + ": " + run.err());
            try (Stream<Path> wrote = Files.list(directory)) {
                assertEquals(List.of(), wrote.toList(), each.getKey().toString());
            }
        }
        Run there = run(directory, "com.acme:aux", "--module", "m", "--dir", "elsewhere");

        assertEquals(0, there.code(), there.err());
    }

    /**
     * A build that is there has already answered two of the questions.
     *
     * <p>Refused rather than taken as agreement, even where the line writes what the build says: a
     * line that names a coordinate is a line whose author believes they are choosing one, and a
     * command that quietly used the build's would leave them thinking the project is called
     * something it is not.
     */
    @Test
    void aBuildThatIsThereIsWhatDecidesTheCoordinateAndTheBuild(@TempDir Path directory)
            throws IOException {
        Files.writeString(directory.resolve("pom.xml"), POM);

        assertEquals(2, run(directory, "com.acme:billing").code());
        assertEquals(2, run(directory, "--build", "gradle").code());
        assertTrue(run(directory, "--build", "gradle").err().contains("maven"),
                "the refusal does not say which build is already there");
    }

    /** A pom that names no project is not one a coordinate can be read out of. */
    @Test
    void aBuildThatDoesNotSayWhatItIsCalledIsNotGuessedAt(@TempDir Path directory)
            throws IOException {
        Files.writeString(directory.resolve("pom.xml"), """
                <project>
                  <parent><artifactId>somebody-else</artifactId></parent>
                </project>
                """);

        Run run = run(directory);

        assertEquals(2, run.code());
        assertTrue(run.err().contains("pom.xml"), run.err());
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");
    }

    /**
     * A coordinate no module name follows from is answered with the option that writes one.
     *
     * <p>{@code com.data} is an ordinary group and {@code data} is a word the language has taken, so
     * the header derived from it would not parse. What the author is given is the way to say what
     * they want instead.
     */
    @Test
    void aCoordinateThatDerivesNoModuleNameAsksForOne(@TempDir Path directory) {
        Run refused = run(directory, "com.data:hello");

        assertEquals(2, refused.code());
        assertTrue(refused.err().contains("--module"), refused.err());

        Run written = run(directory, "com.data:hello", "--module", "com.example.hello");

        assertEquals(0, written.code(), written.err());
    }

    /**
     * A pom whose tags do not match is refused before anything is written.
     *
     * <p>Read out of the same file the coordinate is read from, and asked before the first file is
     * created: what the author would otherwise have is a source directory they did not ask for and
     * a pom they have to restore from the copy beside it.
     */
    @Test
    void aPomThisCannotFollowIsRefusedBeforeAnythingIsWritten(@TempDir Path directory)
            throws IOException {
        Files.writeString(directory.resolve("pom.xml"), """
                <project>
                  <groupId>com.acme</groupId>
                  <artifactId>billing</artifactId>
                  </oops>
                  <dependencies>
                  </dependencies>
                </project>
                """);

        Run run = run(directory);

        assertEquals(2, run.code());
        assertTrue(run.err().contains("pom.xml"), run.err());
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");
        assertTrue(Files.notExists(directory.resolve("pom.xml.orig")), "a refusal wrote a copy");
    }

    /**
     * A Gradle build that applies the plugin and says no Souther is refused before anything is
     * written, and told the block to write.
     *
     * <p>Valid as it stands, since a project with no model names nothing. Left as it is, the model
     * this command writes would stop the build at {@code compileSouther}; given the block, a version
     * set where this does not read would be overridden by this command's own.
     */
    @Test
    void aGradleBuildApplyingThePluginWithNoSoutherIsRefused(@TempDir Path directory)
            throws IOException {
        String script = """
                plugins {
                    java
                    id("org.souther-lang.souther") version "0.2.0"
                }

                group = "com.acme"
                """;
        Files.writeString(directory.resolve("build.gradle.kts"), script);
        Files.writeString(directory.resolve("settings.gradle.kts"), "rootProject.name = \"billing\"\n");

        Run run = run(directory, "--model", "minimal");

        assertEquals(2, run.code());
        assertTrue(run.err().contains("southerVersion = \"9.9.9\""), run.err());
        assertEquals(script, Files.readString(directory.resolve("build.gradle.kts")));
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");

        Files.writeString(directory.resolve("build.gradle.kts"),
                script + "\nsouther {\n    southerVersion = \"9.9.9\"\n}\n");

        Run written = run(directory, "--model", "minimal");

        assertEquals(0, written.code(), written.err());
    }

    /**
     * A Groovy build this cannot read through is refused with nothing written, and told why.
     *
     * <p>The {@code plugins} block here is text inside a slashy string. Read as the script's own,
     * the plugin's line went inside the string and the run said the build was set up.
     */
    @Test
    void aGradleBuildThisCannotReadIsRefusedWithNothingWritten(@TempDir Path directory)
            throws IOException {
        String script = """
                def documentation = /
                plugins {
                    java
                }
                /

                group = 'com.acme'
                """;
        Files.writeString(directory.resolve("build.gradle"), script);
        Files.writeString(directory.resolve("settings.gradle"), "rootProject.name = 'billing'\n");

        Run run = run(directory, "--model", "minimal");

        assertEquals(2, run.code());
        assertTrue(run.err().contains("cannot place"), run.err());
        assertEquals(script, Files.readString(directory.resolve("build.gradle")));
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");
        assertTrue(Files.notExists(directory.resolve("build.gradle.orig")), "a refusal wrote a copy");
    }

    /**
     * A settings file this cannot read is not one that names nothing: the directory's name is no
     * answer to it, and the coordinate is refused rather than guessed.
     */
    @Test
    void aSettingsFileThisCannotReadIsNotTakenAsNamingNothing(@TempDir Path directory)
            throws IOException {
        Files.writeString(directory.resolve("build.gradle.kts"), """
                plugins {
                    java
                }

                group = "com.acme"
                """);
        Files.writeString(directory.resolve("settings.gradle.kts"),
                "rootProject.name = \"billing\n");

        Run run = run(directory, "--model", "minimal");

        assertEquals(2, run.code());
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");
    }

    /**
     * A settings file that names nothing does not unname what another one named.
     *
     * <p>A project may hold both spellings. Read as the last one that was looked at rather than the
     * first that answered, the Groovy file saying nothing put the project back to being called
     * after its directory.
     */
    @Test
    void aSecondSettingsFileDoesNotUnnameTheProject(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("build.gradle.kts"), """
                plugins {
                    java
                }

                group = "com.acme"
                """);
        Files.writeString(directory.resolve("settings.gradle.kts"), "rootProject.name = \"chosen\"\n");
        Files.writeString(directory.resolve("settings.gradle"), "// names nothing\n");

        Run run = run(directory);

        assertEquals(0, run.code(), run.err());
        assertTrue(run.out().contains("com.acme:chosen"),
                "the project was renamed after its directory:\n" + run.out());
    }

    /**
     * Which build a model belongs to, where a directory holds two of them.
     *
     * <p>Decided by the order this compiler happens to look in, the pom won and the Gradle build
     * was never told. It is a question, and this command does not answer questions of that kind on
     * the author's behalf.
     */
    @Test
    void aDirectoryHoldingTwoBuildsIsRefused(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("pom.xml"), POM);
        Files.writeString(directory.resolve("build.gradle.kts"), "group = \"com.acme\"\n");

        Run run = run(directory);

        assertEquals(2, run.code());
        assertTrue(run.err().contains("pom.xml") && run.err().contains("build.gradle.kts"),
                run.err());
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");
    }

    /**
     * A script that names the plugin where this does not read it as applied.
     *
     * <p>Neither answer is available: reported as applied it leaves a project that compiles no
     * Souther, and added to it writes a second request into a block that already has one, which
     * Gradle refuses.
     */
    @Test
    void aGradleScriptThatOnlyNamesThePluginIsRefused(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("build.gradle.kts"), """
                plugins {
                    java
                    id("org.souther-lang.souther") version "0.1.0" apply false
                }

                group = "com.acme"
                """);

        Run run = run(directory);

        assertEquals(2, run.code());
        assertTrue(run.err().contains("apply false"), run.err());
        assertTrue(Files.notExists(directory.resolve("src")), "a refusal wrote a source directory");
    }

    @Test
    void aModuleInTheLanguagesOwnNamespaceIsRefused(@TempDir Path directory) {
        Run run = run(directory, "com.example:hello", "--module", "souther.hello");

        assertEquals(2, run.code());
        assertTrue(run.err().contains("souther.hello"), run.err());
    }

    @Test
    void aValueAnOptionDoesNotHaveIsRefusedWithTheValuesItHas(@TempDir Path directory) {
        Run build = run(directory, "com.example:hello", "--build", "bazel");
        Run model = run(directory, "com.example:hello", "--model", "everything");

        assertEquals(2, build.code());
        assertTrue(build.err().contains("maven, gradle"), build.err());
        assertEquals(2, model.code());
        assertTrue(model.err().contains("none, minimal, full"), model.err());
    }

    /**
     * A compiler with no version of its own writes no build file.
     *
     * <p>What a build file names has to resolve. Running from class files there is no manifest and
     * no release to name, and a pom naming the word this compiler falls back to would be a project
     * that cannot be built and a line nobody knows how to correct.
     */
    @Test
    void aCompilerWithNoVersionWritesNoBuildFile(@TempDir Path directory) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int code = InitCommand.run(new String[] {"com.example:hello"}, Locale.ENGLISH,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), directory, null, Map.of());

        assertEquals(2, code);
        try (Stream<Path> wrote = Files.list(directory)) {
            assertEquals(List.of(), wrote.toList());
        }
    }

    private static final String POM = """
            <project>
              <groupId>com.acme</groupId>
              <artifactId>billing</artifactId>
            </project>
            """;

    /** What a run wrote to each stream, and what it answered with. */
    private record Run(int code, String out, String err) {}

    private static Run run(Path here, String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = InitCommand.run(args, Locale.ENGLISH,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), here, "9.9.9", Map.of());
        return new Run(code, out.toString(StandardCharsets.UTF_8),
                err.toString(StandardCharsets.UTF_8));
    }
}
