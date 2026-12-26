package souther.compiler.examples;

import org.junit.jupiter.api.Test;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.evaluate.RanShort;
import souther.compiler.observe.Shortage;
import souther.runtime.OutOfRoom;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the compiler goes over of a value an evaluation built is counted, all of it, and what stopped
 * the evaluation is told apart from a failure however it arrives.
 */
class AWalkOverWhatAnEvaluationHoldsIsCountedTest {

    private static final int DEEP = 300;
    private static final int WIDE = 5_000;

    /** A list of {@code WIDE} numbers under {@code DEEP} lists, each holding the next: deeper than a
     *  report's observation goes. */
    private static List<Object> deepAndWide() {
        List<Object> bottom = new ArrayList<>();
        for (long i = 0; i < WIDE; i++) {
            bottom.add(i);
        }
        Object value = bottom;
        for (int i = 0; i < DEEP; i++) {
            value = List.of(value);
        }
        return List.of(value);
    }

    /** A value about to be written out is paid for to its last node, below the depth a report stops
     *  showing it at. */
    @Test
    void whatIsPaidForBeforeAValueIsWrittenIsAllOfIt() {
        EvaluationContext.begin(Long.MAX_VALUE / 2, 100);
        try {
            PaidForBeforeItIsWalked.payFor(deepAndWide(), ValueOwnership.none());
            long spent = EvaluationContext.spent(Long.MAX_VALUE / 2);
            long nodes = (long) DEEP + WIDE;
            assertTrue(spent >= nodes, "a value of " + nodes + " nodes cost " + spent);
        } finally {
            EvaluationContext.end();
        }
    }

    /** And it stops the evaluation part of the way through where the budget runs out. */
    @Test
    void whatIsPaidForStopsWhereTheBudgetRunsOut() {
        EvaluationContext.begin(1_000, 100);
        try {
            assertEquals(Shortage.STEPS, assertThrows(RanShort.class,
                    () -> PaidForBeforeItIsWalked.payFor(deepAndWide(), ValueOwnership.none())).of());
        } finally {
            EvaluationContext.end();
        }
    }

    /** The stack and the platform's room end the code in words of their own and say the same thing
     *  the counted points do, whatever stands between them and the catch. */
    @Test
    void aStopIsFoundInsideWhatWrapsIt() {
        Map.of(new StackOverflowError(), Shortage.STACK, new OutOfRoom("a number"), Shortage.ROOM)
                .forEach((ended, of) -> {
                    Throwable wrapped = new IllegalStateException("reported",
                            new InvocationTargetException(ended));
                    assertEquals(of, assertInstanceOf(RanShort.class,
                            EvaluationContext.stopped(wrapped)).of());
                });
        assertNull(EvaluationContext.stopped(new IllegalStateException("not a stop")));
    }
}
