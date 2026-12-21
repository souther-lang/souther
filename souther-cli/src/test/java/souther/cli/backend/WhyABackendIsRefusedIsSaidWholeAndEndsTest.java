package souther.cli.backend;

import souther.cli.EndOfTheProcess;
import souther.compiler.command.Why;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ServiceConfigurationError;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Why something about a backend failed is said in one place, whole, and saying it ends.
 *
 * <p>What this compiler threw carries a sentence and is said as it. What anything else threw is
 * said as what it is and everything that caused it: its message alone is a path, or nothing. The
 * JVM's own end is not a jar's fault however it arrives, as it was thrown or wrapped by the lookup
 * that made the command.
 */
class WhyABackendIsRefusedIsSaidWholeAndEndsTest {

    @Test
    void everyCauseIsSaidInTheOrderItCaused() {
        Throwable thrown = new ServiceConfigurationError("not found",
                new NoClassDefFoundError("some/Missing"));

        assertEquals("java.util.ServiceConfigurationError: not found:"
                + " java.lang.NoClassDefFoundError: some/Missing", Why.whole(thrown));
    }

    /** A cause is whatever someone's code set it to, and two that name each other never end. */
    @Test
    void causesThatNameEachOtherAreSaidOnceEach() {
        IllegalStateException first = new IllegalStateException("first");
        IllegalStateException second = new IllegalStateException("second");
        first.initCause(second);
        second.initCause(first);

        assertEquals("java.lang.IllegalStateException: first: java.lang.IllegalStateException:"
                + " second: caused by what is already said", Why.whole(first));
    }

    /** What a failure carries beside it, a file a write left among them, is said after it. */
    @Test
    void whatAFailureCarriesBesideItIsSaidAfterIt() {
        IOException thrown = new IOException("No space left on device");
        thrown.addSuppressed(new IOException("left /p/.souther-1.part, which could not be removed"));

        assertEquals("No space left on device; left /p/.souther-1.part, which could not be removed",
                Why.of(thrown));
    }

    @Test
    void whatThisCompilerThrewIsSaidAsTheSentenceItCarries() {
        assertEquals("the directory cannot replace a file atomically",
                Why.of(new IOException("the directory cannot replace a file atomically")));
    }

    /** The message of a file that is not there is its path, which says nothing of what happened. */
    @Test
    void whatTheFileSystemThrewIsSaidAsWhatItIs(@TempDir Path dir) {
        Path absent = dir.resolve("absent");
        IOException thrown = assertThrows(NoSuchFileException.class,
                () -> Files.readAllBytes(absent));

        assertEquals(absent.toString(), thrown.getMessage());
        assertEquals(NoSuchFileException.class.getName() + ": " + absent, Why.of(thrown));
    }

    /** A jar that cannot be read at all is not said to be a jar without a descriptor. */
    @Test
    void aJarThatCannotBeOpenedIsSaidAsThatAndNotAsAJarWithNoDescriptor(@TempDir Path dir) {
        Path absent = dir.resolve("gone.jar");

        Backends.Refused said = assertThrows(Backends.Refused.class,
                () -> Backends.describe(absent));

        assertEquals("cli.backend.unreadable", said.key());
        assertSame(absent, said.arguments()[0]);
        assertTrue(said.arguments()[1].toString().contains(NoSuchFileException.class.getName()),
                said.arguments()[1].toString());
    }

    @Test
    void theJvmsOwnEndIsThrownOnAsItWasThrownOrWrapped() {
        StackOverflowError end = new StackOverflowError("no stack left");

        assertSame(end, assertThrows(StackOverflowError.class,
                () -> EndOfTheProcess.unlessItEndsTheProcess(
                        new ServiceConfigurationError("could not be instantiated", end))));
        assertDoesNotThrow(() -> EndOfTheProcess.unlessItEndsTheProcess(
                new ServiceConfigurationError("could not be instantiated",
                        new IllegalStateException("its own"))));
    }
}
