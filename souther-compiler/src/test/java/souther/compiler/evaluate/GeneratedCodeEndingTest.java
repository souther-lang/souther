package souther.compiler.evaluate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import souther.compiler.examples.Deadline;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.observe.Shortage;
import souther.runtime.ConstraintViolation;
import souther.runtime.InvariantFailure;
import souther.runtime.OutOfRoom;
import souther.runtime.UnreachableReached;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** What a program can end with is told from code that was emitted wrongly by being listed, so
 *  whatever is not listed is the second. */
class GeneratedCodeEndingTest {

    @Test
    void whatAProgramCanEndWithIsNotADefect() {
        for (Throwable each : List.of(ConstraintViolation.notHeld(
                        InvariantFailure.unnamed("demo", "Positive", "demo", "Positive", 0)),
                new UnreachableReached("a point", null, 0, 0), new OutOfRoom("a number"),
                new StackOverflowError(), new OutOfMemoryError(),
                new NoClassDefFoundError("souther/runtime/Sets"))) {
            assertDoesNotThrow(() -> GeneratedCodeEnding.rejectDefect(each));
            assertDoesNotThrow(() -> GeneratedCodeEnding.rejectDefect(
                    new InvocationTargetException(each)));
        }
    }

    /** Whatever kind of throwable it is, and whichever way it was called. */
    @Test
    void anythingElseIs() {
        for (Throwable each : List.of(new IllegalStateException(), new ClassCastException(),
                new NullPointerException(), new AssertionError(),
                new ExceptionInInitializerError(new NullPointerException()),
                new NoClassDefFoundError("Could not initialize class repro.Values"))) {
            assertSame(each, assertThrows(GeneratedClassDefect.class,
                    () -> GeneratedCodeEnding.rejectDefect(each)).getCause());
            assertSame(each, assertThrows(GeneratedClassDefect.class,
                    () -> GeneratedCodeEnding.rejectDefect(new InvocationTargetException(each)))
                    .getCause());
        }
        assertThrows(GeneratedClassDefect.class, () -> GeneratedCodeEnding.rejectDefect(null));
    }

    /** Every reader of what a piece of work ended with, whatever the defect was found by. */
    @Test
    void aDefectAlreadyFoundIsNotReadAgainByWhatItCarries() {
        for (Throwable foundBy : List.of(new StackOverflowError(), new OutOfRoom("a number"),
                new OutOfMemoryError())) {
            GeneratedClassDefect found = new GeneratedClassDefect("found", foundBy);
            for (Error arrived : List.of(found, new AssertionError("reported", found))) {
                for (Executable reader : List.<Executable>of(
                        () -> EvaluationContext.stopped(arrived),
                        () -> EvaluationContext.passOn(arrived),
                        () -> GeneratedCodeEnding.rejectDefect(arrived),
                        () -> Deadline.Outcome.endedBy(arrived),
                        () -> RanShort.answering(() -> {
                            throw arrived;
                        }, RanShort::of))) {
                    assertSame(found, assertThrows(GeneratedClassDefect.class, reader));
                }
            }
        }
    }

    /** Asked of the JVM, whose words for the second use are what is read. */
    @Test
    void aClassTheStackRanOutInitializingIsShortOfTheStackEachTimeItIsUsed() {
        for (int use = 0; use < 2; use++) {
            Throwable ended = assertThrows(Throwable.class, () -> new RunsOutInitializing());
            assertEquals(Shortage.STACK,
                    assertInstanceOf(RanShort.class, EvaluationContext.stopped(ended)).of());
            assertDoesNotThrow(() -> GeneratedCodeEnding.rejectDefect(ended));
        }
    }

    private static final class RunsOutInitializing {

        static {
            runOut();
        }

        private static void runOut() {
            throw new StackOverflowError();
        }
    }
}
