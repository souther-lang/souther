package souther.lsp.analysis;

import org.junit.jupiter.api.Test;

import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The compiler failing costs what it was asked and not the session, whichever kind of throwable it
 *  fails with; the machine failing is not the compiler's and is let past. */
class AFaultOfTheCompilerCostsOneAnswerTest {

    @Test
    void theCompilerFailingIsAnswered() {
        for (Throwable each : List.of(new IllegalStateException(), new StackOverflowError(),
                new GeneratedClassDefect("a class", null))) {
            assertSame(each, Faults.answering(() -> raising(each), fault -> fault));
        }
    }

    @Test
    void anyOtherErrorIsLetPast() {
        Error error = new OutOfMemoryError();
        assertSame(error, assertThrows(OutOfMemoryError.class,
                () -> Faults.answering(() -> raising(error), fault -> fault)));
    }

    private static Throwable raising(Throwable thrown) {
        switch (thrown) {
            case RuntimeException unchecked -> throw unchecked;
            case Error error -> throw error;
            default -> throw new IllegalArgumentException(thrown);
        }
    }
}
