package souther.cli;

import souther.cli.CliProcess.Ran;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What a command writes is written whole beside where it goes and moved there, and what it says
 * about the source is said once whatever writing then comes to.
 */
class WhatACommandWritesIsWholeOrNotWrittenTest {

    /** A model whose rows leave two points of its line without one, which a compile warns of. */
    private static final String WARNED = """
            module example.limit

            data Ok
            data TooHigh

            behavior grade : (score: Int) -> Ok | TooHigh

            let grade (score) = {
                guard score <= 100 else TooHigh
                Ok
            }

            example grade
                | "on the line" : (100) -> Ok
                | "a step over" : (101) -> TooHigh
            """;

    /**
     * The warnings are about the source, and a compile whose classes could not be written has
     * still said all of them, once.
     */
    @Test
    void theWarningsAreSaidOnceWhereTheClassesCouldNotBeWritten(@TempDir Path scratch)
            throws IOException {
        Path source = Files.writeString(scratch.resolve("limit.sou"), WARNED);
        Path notADirectory = Files.writeString(scratch.resolve("taken"), "");

        Ran written = CliInProcess.run(scratch, Map.of(), "compile", source.toString(),
                "-d", scratch.resolve("classes").toString(), "--adequacy", "all");
        Ran unwritten = CliInProcess.run(scratch, Map.of(), "compile", source.toString(),
                "-d", notADirectory.toString(), "--adequacy", "all");

        assertEquals(0, written.code(), written.err());
        assertTrue(written.err().contains("E1917"), "the fixture is warned of: " + written.err());
        assertEquals(1, unwritten.code(), unwritten.err());
        assertTrue(unwritten.err().contains("io error"), unwritten.err());
        assertEquals(written.err().split("E1917", -1).length,
                unwritten.err().split("E1917", -1).length, unwritten.err());
    }

    /**
     * {@code fmt -w} over a link writes the file the link leads to, and the link is still the link
     * the author made.
     */
    @Test
    void fmtWritesTheFileALinkLeadsToAndLeavesTheLink(@TempDir Path scratch) throws IOException {
        String unformatted = WARNED.replace("module example.limit\n", "module example.limit   \n");
        Path file = Files.writeString(scratch.resolve("limit.sou"), unformatted);
        Path link = scratch.resolve("through.sou");
        try {
            Files.createSymbolicLink(link, file);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        String formatted = CliInProcess.run(scratch, Map.of(), "fmt", file.toString()).out();
        assertTrue(!formatted.isEmpty() && !formatted.equals(unformatted),
                "the fixture is not one fmt changes: " + formatted);

        Ran ran = CliInProcess.run(scratch, Map.of(), "fmt", "-w", link.toString());

        assertEquals(0, ran.code(), ran.err());
        assertTrue(Files.isSymbolicLink(link), "the link was replaced by a file");
        assertEquals(formatted, Files.readString(file),
                "the file the link leads to is not formatted");
    }
}
