package souther.compiler.examples;

import org.junit.jupiter.api.Test;
import souther.compiler.DefaultStdlib;
import souther.compiler.check.CheckedDeclarations;
import souther.compiler.check.ScopedDeclarations;
import souther.compiler.check.Symbols;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.evaluate.RanShort;
import souther.compiler.observe.FieldTypes;
import souther.compiler.observe.Shortage;
import souther.runtime.OutOfRoom;

import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What the compiler goes over of a value an evaluation built is counted, all of it, and what stopped
 * the evaluation is told apart from a failure however it arrives.
 */
class AWalkOverWhatAnEvaluationHoldsIsCountedTest {

    /** The list and each of the two it holds: three nodes. */
    private static final List<Long> VALUE = List.of(1L, 2L);

    /** A value read to be compared is counted a node at a time, all of it. */
    @Test
    void readingAValueCostsAStepForEachOfItsNodes() {
        EvaluationContext.begin(3, 1);
        try {
            read();
            assertEquals(3, EvaluationContext.spent(3));
        } finally {
            EvaluationContext.end();
        }
    }

    /** And it stops the evaluation part of the way through where the budget runs out. */
    @Test
    void readingAValueStopsWhereTheBudgetRunsOut() {
        EvaluationContext.begin(2, 1);
        try {
            assertEquals(Shortage.STEPS, assertThrows(RanShort.class,
                    AWalkOverWhatAnEvaluationHoldsIsCountedTest::read).of());
        } finally {
            EvaluationContext.end();
        }
    }

    private static void read() {
        Symbols symbols = Symbols.none(DefaultStdlib.get());
        ObservedValues.of(VALUE, symbols, new NeutralForm(symbols,
                ScopedDeclarations.sumsOf(symbols), ScopedDeclarations.kindsOf(symbols),
                FieldTypes.over(new CheckedDeclarations(_ -> null, _ -> null)),
                ValueOwnership.none()), FixtureReader.WHOLE);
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
