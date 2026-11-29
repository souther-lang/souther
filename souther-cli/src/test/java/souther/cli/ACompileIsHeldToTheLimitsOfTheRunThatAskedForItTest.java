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
 * {@code souther compile} holds a row to the limits its run's properties name, and not to the
 * JVM's.
 *
 * <p>The run is made in this JVM with the properties a test names, and the JVM running the test
 * names no limit. A compile that read the JVM's settings would accept the model in both runs below.
 */
class ACompileIsHeldToTheLimitsOfTheRunThatAskedForItTest {

    private static final String COUNTS_DOWN = """
            module example.limits
            data N = Int
            data Out = Int
            partial let spin (n: Int): Int = if n == 0 then 0 else spin(n - 1)
            behavior run : (n: N) -> Out constructs Out
            let run (n) = Out(spin(n.value))
            example run
              | "counts down": (N(2000)) -> Out(0)
            """;

    @Test
    void aStepLimitAmongTheRunsPropertiesIsTheOneTheRowIsHeldTo(@TempDir Path scratch)
            throws IOException {
        Path source = Files.writeString(scratch.resolve("limits.sou"), COUNTS_DOWN);
        String out = scratch.resolve("classes").toString();

        Ran spare = CliInProcess.run(scratch, scratch, Map.of(), Map.of(), "",
                "compile", source.toString(), "-d", out);
        assertEquals(0, spare.code(), () -> "the control: with steps to spare it compiles\n"
                + spare.err());

        Ran held = CliInProcess.run(scratch, scratch, Map.of(),
                Map.of("souther.example.step.limit", "100"), "",
                "compile", source.toString(), "-d", out);
        assertEquals(1, held.code(), held.err());
        assertTrue(held.err().contains("E1910"), held.err());
    }
}
