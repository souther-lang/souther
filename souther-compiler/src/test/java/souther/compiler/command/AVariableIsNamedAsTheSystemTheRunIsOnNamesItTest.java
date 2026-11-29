package souther.compiler.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.test.WrittenOn;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A variable is looked up as the system the run is on looks it up. Windows spells the search path
 * {@code Path} and answers {@code PATH} with it; elsewhere the two are two names.
 */
class AVariableIsNamedAsTheSystemTheRunIsOnNamesItTest {

    private static Environment on(String system, Path home) {
        PrintStream nowhere = new PrintStream(OutputStream.nullOutputStream());
        return new Environment(Map.of("Path", "C:\\tools"),
                Map.of("user.home", home.toString(), "os.name", system), home,
                new ByteArrayInputStream(new byte[0]), nowhere, nowhere, false, WrittenOn.DAY);
    }

    @Test
    void onWindowsANameIsReadWithoutRegardToCaseAndElsewhereWithIt(@TempDir Path home) {
        Environment windows = on("Windows 11", home);
        Environment linux = on("Linux", home);

        assertEquals("C:\\tools", windows.variable("PATH"));
        assertEquals("C:\\tools", windows.variables().get("PATH"));
        assertNull(linux.variable("PATH"));
    }
}
