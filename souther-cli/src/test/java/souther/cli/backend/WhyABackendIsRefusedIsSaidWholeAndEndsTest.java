package souther.cli.backend;

import org.junit.jupiter.api.Test;

import java.util.ServiceConfigurationError;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Why a backend's jar is refused is said with everything that caused it, and saying it ends
 * whatever the jar's code made of the causes. The JVM's own end is not a jar's fault however it
 * arrives, as it was thrown or wrapped by the lookup that made the command.
 */
class WhyABackendIsRefusedIsSaidWholeAndEndsTest {

    @Test
    void everyCauseIsSaidInTheOrderItCaused() {
        Throwable thrown = new ServiceConfigurationError("not found",
                new NoClassDefFoundError("some/Missing"));

        assertEquals("java.util.ServiceConfigurationError: not found:"
                + " java.lang.NoClassDefFoundError: some/Missing", BackendCommand.why(thrown));
    }

    /** A cause is whatever someone's code set it to, and two that name each other never end. */
    @Test
    void causesThatNameEachOtherAreSaidOnceEach() {
        IllegalStateException first = new IllegalStateException("first");
        IllegalStateException second = new IllegalStateException("second");
        first.initCause(second);
        second.initCause(first);

        assertEquals("java.lang.IllegalStateException: first: java.lang.IllegalStateException:"
                + " second: caused by what is already said", BackendCommand.why(first));
    }

    @Test
    void theJvmsOwnEndIsThrownOnAsItWasThrownOrWrapped() {
        StackOverflowError end = new StackOverflowError("no stack left");

        assertSame(end, assertThrows(StackOverflowError.class,
                () -> BackendCommand.unlessItEndsTheProcess(
                        new ServiceConfigurationError("could not be instantiated", end))));
        assertDoesNotThrow(() -> BackendCommand.unlessItEndsTheProcess(
                new ServiceConfigurationError("could not be instantiated",
                        new IllegalStateException("its own"))));
    }
}
