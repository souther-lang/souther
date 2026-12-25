package souther.compiler.evaluate;

import org.junit.jupiter.api.Test;

import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.runtime.ConstraintViolation;
import souther.runtime.OutOfRoom;
import souther.runtime.UnreachableReached;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** What a program can end with is told from code that was emitted wrongly by being listed, so
 *  whatever is not listed is the second. */
class GeneratedCodeEndingTest {

    @Test
    void whatAProgramCanEndWithIsNotADefect() {
        for (Throwable each : List.of(new ConstraintViolation("a rule"),
                new UnreachableReached("a point", null, 0, 0), new OutOfRoom("a number"),
                new StackOverflowError())) {
            assertDoesNotThrow(() -> GeneratedCodeEnding.rejectDefect(each));
        }
    }

    @Test
    void anythingElseIs() {
        for (Throwable each : List.of(new IllegalStateException(), new ClassCastException(),
                new NullPointerException())) {
            assertSame(each, assertThrows(GeneratedClassDefect.class,
                    () -> GeneratedCodeEnding.rejectDefect(each)).getCause());
        }
    }
}
