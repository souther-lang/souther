package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.numeric.Count;
import souther.compiler.observe.ObservedValue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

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
        List<CountsLookedFor> wanted = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            values.add(new ObservedValue.Integer(i));
            wanted.add(CountsLookedFor.of(List.of()));
        }
        AtomicInteger composed = new AtomicInteger();
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                values, wanted, List.of(new ObservedValue.Integer(100)), 0, Long.MAX_VALUE,
                (among, many, room) -> {
                    composed.incrementAndGet();
                    return nothingComposes();
                });

        search.run();

        assertTrue(search.spent, "the walk is cut at the figure, and is said to be");
        assertTrue(composed.get() <= MOST, () -> composed + " containers composed past " + MOST);
        assertTrue(search.built.isEmpty());
    }

    /** A key looked for at no count leaves no combination of the others worth trying. */
    @Test
    void aKeyThatIsNowhereIsToldBeforeTheOthersAreTried() {
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                List.of(new ObservedValue.Integer(0), new ObservedValue.Integer(1)),
                List.of(CountsLookedFor.of(List.of()),
                        CountsLookedFor.of(new NumericSet.At(Count.of(-1)))),
                List.of(), 0, Long.MAX_VALUE, (among, many, room) -> nothingComposes());

        search.run();

        assertEquals(0, search.tried);
        assertFalse(search.cutShort, "no figure left anything out");
    }

    /**
     * Two keys take their elements from the same containers: tried are the pairs of counts that
     * are asked, have room between them and are together no more than a container is composed
     * with, and the figure is said to have left some out exactly where a pair there is room for is
     * more than that.
     */
    @Test
    void whatTheKeysTakeBetweenThemIsHeldToTheFigure() {
        int figure = CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();
        List<Integer> counts = List.of(0, 1, 8, 9, figure, figure + 1);
        for (int ofOne : counts) {
            for (int ofOther : counts) {
                for (int most : List.of(figure, figure + 1, Integer.MAX_VALUE)) {
                    AtomicInteger composed = new AtomicInteger();
                    CardinalityComposer.ValuesCountedFor search = keys(ofOne, ofOther, List.of(),
                            0, most, composed);
                    String of = ofOne + " and " + ofOther + " of " + most;
                    int together = ofOne + ofOther;
                    assertEquals(together <= Math.min(figure, most) ? 1 : 0, composed.get(), of);
                    assertEquals(together > figure && together <= most, search.cutShort, of);
                }
            }
        }
    }

    /** Containers holding more than the figure whatever they hold are stopped at it as well. */
    @Test
    void containersThatHoldMoreThanTheFigureAreStoppedAtIt() {
        int figure = CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();
        List<ObservedValue> beside = IntStream.rangeClosed(1, figure)
                .<ObservedValue>mapToObj(each -> new ObservedValue.Integer(100 + each)).toList();
        AtomicInteger composed = new AtomicInteger();

        assertTrue(keys(1, 0, beside, figure + 1, Long.MAX_VALUE, composed).cutShort);
        assertEquals(0, composed.get());
    }

    /** How often a value that is no key occurs is asked nothing, so one of them fills whatever
     *  the keys leave of the containers. */
    @Test
    void oneValueBesideTheKeysFillsWhatTheyLeave() {
        List<ObservedValue> beside = List.of(new ObservedValue.Integer(0));
        for (int ofOne : List.of(0, 1, 4)) {
            AtomicInteger composed = new AtomicInteger();
            keys(ofOne, 0, beside, 4, 4, composed);
            assertEquals(1, composed.get(), ofOne + " of four");
        }
    }

    private static CardinalityComposer.ValuesCountedFor keys(int ofOne, int ofOther,
                                                             List<ObservedValue> beside,
                                                             long fewest, long most,
                                                             AtomicInteger composed) {
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                List.of(new ObservedValue.Integer(1), new ObservedValue.Integer(2)),
                List.of(CountsLookedFor.of(new NumericSet.At(Count.of(ofOne))),
                        CountsLookedFor.of(new NumericSet.At(Count.of(ofOther)))),
                beside, fewest, most, (among, many, room) -> {
                    composed.incrementAndGet();
                    return nothingComposes();
                });
        search.run();
        return search;
    }

    /** A few keys are walked to the end, and the figure is not said to have been reached. */
    @Test
    void fewKeysAreWalkedToTheEndAndTheFigureIsNotSaidToHaveStoppedThem() {
        List<ObservedValue> values = List.of(new ObservedValue.Integer(1),
                new ObservedValue.Integer(2));
        List<CountsLookedFor> wanted =
                List.of(CountsLookedFor.of(new NumericSet.At(Count.of(3))),
                        CountsLookedFor.of(new NumericSet.At(Count.of(0))));
        AtomicInteger composed = new AtomicInteger();
        CardinalityComposer.ValuesCountedFor search = new CardinalityComposer.ValuesCountedFor(
                values, wanted, List.of(), 0, Long.MAX_VALUE,
                (among, many, room) -> {
                    composed.incrementAndGet();
                    return nothingComposes();
                });

        search.run();

        assertFalse(search.spent);
        assertEquals(1, composed.get(), "the one combination the counts asked");
    }
}
