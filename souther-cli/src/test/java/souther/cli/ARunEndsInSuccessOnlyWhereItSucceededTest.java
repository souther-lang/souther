package souther.cli;

import souther.compiler.command.Environment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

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

        assertEquals(Main.FAILED, Main.ended(256, environment));
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("256"),
                err.toString(StandardCharsets.UTF_8));
    }

    /** A success whose standard output could not be written is not one. */
    @Test
    void aRunWhoseOutputCouldNotBeWrittenDoesNotEndInSuccess(@TempDir Path scratch) {
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        OutputStream closed = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("Broken pipe");
            }
        };
        Environment environment = CliInProcess.environment(scratch,
                new ByteArrayInputStream(new byte[0]), closed, err);

        environment.out().println("souther unreleased");

        assertEquals(Main.FAILED, Main.ended(0, environment));
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("standard output"),
                err.toString(StandardCharsets.UTF_8));
    }
}
