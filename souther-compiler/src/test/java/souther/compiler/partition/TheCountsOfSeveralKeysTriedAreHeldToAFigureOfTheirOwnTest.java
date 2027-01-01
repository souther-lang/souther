package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.numeric.Count;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import souther.compiler.observe.ObservedValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How often each of several keys occurs is tried for every combination, and the combinations
 * multiply with the keys. A walk that builds nothing is stopped by neither the leaves nor the
 * containers offered, which count what was built, so it is held to a figure that counts what was
 * tried.
 */
class TheCountsOfSeveralKeysTriedAreHeldToAFigureOfTheirOwnTest {

    private static final int MOST = CompositionBudget.COUNTS_OF_KEYS_TRIED.maximum();

    private static TermRealizations.Realization nothingComposes() {
        return new TermRealizations.Realization.None(
                Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE,
                new SearchMessage.Code("nothing composes"));
    }

    /** Keys the rules leave any count of, over containers that hold none of the combinations. */
    @Test
    void manyKeysThatNoContainerHoldsAreStoppedAtTheFigureAndSaySo() {
        List<ObservedValue> values = new ArrayList<>();
        List<List<NumericSet>> wanted = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            values.add(new ObservedValue.Integer(i));
            wanted.add(List.of(new NumericSet.AwayFrom(List.of(Count.of(-1)))));
        }
        AtomicInteger composed = new AtomicInteger();
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                values, wanted, List.of(new ObservedValue.Integer(100)),
                (elements, room) -> {
                    composed.incrementAndGet();
                    return nothingComposes();
                });

        search.counting(0, List.of());

        assertTrue(search.spent, "the walk is cut at the figure, and is said to be");
        assertTrue(composed.get() <= MOST, () -> composed + " containers composed past " + MOST);
        assertTrue(search.built.isEmpty());
    }

    /** Combinations that lead nowhere are counted as well as the ones composed. */
    @Test
    void combinationsThatEndBeforeAnyIsComposedAreCountedToo() {
        List<ObservedValue> values = new ArrayList<>();
        List<List<NumericSet>> wanted = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            values.add(new ObservedValue.Integer(i));
            wanted.add(List.of(new NumericSet.AwayFrom(List.of(Count.of(-1)))));
        }
        // A last key no count of is asked: every combination of the others dies at it.
        values.add(new ObservedValue.Integer(15));
        wanted.add(List.of(new NumericSet.At(Count.of(-1))));
        AtomicInteger composed = new AtomicInteger();
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                values, wanted, List.of(),
                (elements, room) -> {
                    composed.incrementAndGet();
                    return nothingComposes();
                });

        search.counting(0, List.of());

        assertEquals(0, composed.get());
        assertTrue(search.spent, "the walk is cut at the figure, and is said to be");
        assertTrue(search.tried <= MOST + 1, () -> search.tried + " tried past " + MOST);
    }

    /** A few keys are walked to the end, and the figure is not said to have been reached. */
    @Test
    void fewKeysAreWalkedToTheEndAndTheFigureIsNotSaidToHaveStoppedThem() {
        List<ObservedValue> values = List.of(new ObservedValue.Integer(1),
                new ObservedValue.Integer(2));
        List<List<NumericSet>> wanted = List.of(List.of(new NumericSet.At(Count.of(3))),
                List.of(new NumericSet.At(Count.of(0))));
        AtomicInteger composed = new AtomicInteger();
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                values, wanted, List.of(),
                (elements, room) -> {
                    composed.incrementAndGet();
                    return nothingComposes();
                });

        search.counting(0, List.of());

        assertFalse(search.spent);
        assertEquals(1, composed.get(), "the one combination the counts asked");
    }
}
