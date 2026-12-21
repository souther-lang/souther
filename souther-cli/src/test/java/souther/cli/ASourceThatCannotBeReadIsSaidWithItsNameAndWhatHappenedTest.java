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

/**
 * What the platform throws for a file it cannot read often does not name the file, and for text
 * that is not UTF-8 says {@code Input length = 1}. Said by its message alone, a compile of several
 * sources leaves the reader to find which one, and what was wrong with it.
 */
class ASourceThatCannotBeReadIsSaidWithItsNameAndWhatHappenedTest {

    @Test
    void textThatIsNotUtf8IsSaidWithTheFileAndWhatThePlatformThrew(@TempDir Path scratch)
            throws IOException {
        Path source = Files.write(scratch.resolve("latin1.sou"),
                new byte[] {'m', 'o', (byte) 0xFF, '\n'});

        Ran ran = CliInProcess.run(scratch, Map.of(), "compile", source.toString(),
                "-d", scratch.resolve("classes").toString());

        assertEquals(1, ran.code(), ran.err());
        assertTrue(ran.err().contains(source.toString()), ran.err());
        assertTrue(ran.err().contains("MalformedInputException"), ran.err());
    }
}
