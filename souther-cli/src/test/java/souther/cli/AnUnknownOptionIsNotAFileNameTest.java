package souther.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import souther.cli.CliProcess.Ran;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A command that does not know an option says so, rather than opening it.
 *
 * <p>Each of these parsers ended with "anything I have no case for is a path", which is a decision
 * about a token taken without looking at it. An option written for another command, or misspelled,
 * became a file to read, and what the author heard back was about that file: {@code fmt} said
 * {@code io error: --lang: --lang}, and with nothing else on the line it counted the swallowed words
 * as files and asked for a flag the author had already written.
 */
class AnUnknownOptionIsNotAFileNameTest {

    @TempDir
    Path dir;

    private record Said(int code, String err, String out) {}

    /** Runs the command line and answers with its exit code and what it wrote. */
    private Said run(String... args) {
        Ran ran = CliInProcess.run(args);
        return new Said(ran.code(), ran.err(), ran.out());
    }

    private Path source(String name, String text) throws Exception {
        Path file = dir.resolve(name);
        Files.writeString(file, text);
        return file;
    }

    private static final String FORMATTED = """
            module billing

            data Note =
                { body: String
                }
            """;

    /** One command, the line being read against the options before any command is dispatched to. */
    @Test
    void compileNamesAnOptionItDoesNotKnow() throws Exception {
        Said said = run("compile", source("m.sou", FORMATTED).toString(), "--nope");

        assertEquals(2, said.code());
        assertTrue(said.err().contains("unknown option `--nope`"), said.err());
        assertFalse(said.err().contains("io error"), said.err());
    }

    /**
     * The option exists; it is another command's. Saying which one is the difference between the
     * author fixing the line and the author looking for a file they never wrote.
     *
     * <p>Of every option this compiler has. An owner that is not one, or an option with none, is a
     * refusal that names the wrong command or names nobody.
     */
    @Test
    void everyOptionThisCompilerHasIsAnsweredWithTheCommandsThatTakeIt() throws Exception {
        Path file = source("m.sou", FORMATTED);
        for (String option : Main.knownOptions()) {
            if (!option.startsWith("--")) {
                continue;   // a short option still reads as a path, so no command refuses one
            }
            String owners = Main.optionOwners(option);
            // asked of a command that does not take it, which for fmt's own options is another one
            Said said = owners.contains("fmt")
                    ? run("compile", file.toString(), "-d", dir.resolve("out").toString(), option)
                    : run("fmt", file.toString(), "--check", option);

            if (owners.split("/").length == CliCommand.values().length) {
                // An option every command takes has no command to be refused by, so there is no
                // refusal here to hold against the table. That it is taken everywhere is the thing
                // to check, and it is what the row asserts instead of passing on a skip.
                assertFalse(said.err().contains("unknown option"), option + ": " + said.err());
                continue;
            }
            assertEquals(2, said.code(), option);
            assertTrue(said.err().contains("unknown option `" + option + "`"), option + ": " + said.err());
            assertTrue(said.err().contains("it is an option of " + owners), option + ": " + said.err());
        }
    }

    /**
     * The other direction, which is the one that holds the table against the parsers: a command the
     * table names as an owner has a case for the option. Without it the table is only checked against
     * itself — an entry saying {@code --behavior} is compile's would be reported as compile's, and
     * every assertion about the report would still hold.
     *
     * <p>What each command then does with the option is its own business: most of these are written
     * without the value they need, and answering that is a case for the option, not the absence of
     * one. The one answer that would mean the table is wrong is that the command has never heard of it.
     */
    @Test
    void everyCommandTheTableNamesAsAnOwnerHasACaseForTheOption() {
        for (String option : Main.knownOptions()) {
            if (!option.startsWith("--")) {
                continue;
            }
            for (String owner : Main.optionOwners(option).split("/")) {
                Said said = run(owner, option);

                // Answered, or refused for what else the line lacks: an option written alone may be
                // missing its value or the operand its command reads. Neither is a failed run.
                assertTrue(said.code() == 0 || said.code() == 2,
                        owner + " " + option + " exited " + said.code() + ": " + said.err());
                assertFalse(said.err().contains("unknown option `" + option + "`"),
                        owner + " is named as an owner of " + option + ": " + said.err());
            }
        }
    }

    /** A token that is a path is opened, and one that cannot be read is a failure of the run. */
    @Test
    void checkFailsOnAFileItCannotRead() throws Exception {
        Said said = run("fmt", dir.resolve("absent.sou").toString(), "--check");

        assertEquals(1, said.code());
        assertTrue(said.err().contains("io error"), said.err());
    }
}
