package souther.cli;

import souther.compiler.command.Environment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The status a run ends with is read by a shell, and reads as success only where the command
 * succeeded and what it wrote arrived.
 */
class ARunEndsInSuccessOnlyWhereItSucceededTest {

    /** A shell reads the low eight bits, so 256 would be read as success; it ends as a failure. */
    @Test
    void aStatusAProcessCannotEndWithEndsAsAFailureAndIsSaid(@TempDir Path scratch) {
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        Environment environment = CliInProcess.environment(scratch,
                new ByteArrayInputStream(new byte[0]), new ByteArrayOutputStream(), err);

        assertEquals(Main.FAILED, Main.ended(256, environment, Locale.ENGLISH));
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("256"),
                err.toString(StandardCharsets.UTF_8));
    }

    /**
     * A success whose standard output could not be written is not one, and that is said in the
     * language the line asked the command to answer in.
     */
    @Test
    void aRunWhoseOutputCouldNotBeWrittenDoesNotEndInSuccess(@TempDir Path scratch)
            throws IOException {
        Path source = scratch.resolve("m.sou");
        Files.writeString(source, "module m\ndata X = { a: Int }\n");
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        OutputStream closed = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("Broken pipe");
            }
        };
        Environment environment = CliInProcess.environment(scratch,
                new ByteArrayInputStream(new byte[0]), closed, err);

        int code = Main.run(new String[] {"compile", "--lang", "ja", source.toString(),
                "-d", scratch.resolve("classes").toString()}, environment);

        String said = err.toString(StandardCharsets.UTF_8);
        assertEquals(Main.FAILED, code, said);
        assertTrue(said.contains("標準出力"), said);
    }
}
