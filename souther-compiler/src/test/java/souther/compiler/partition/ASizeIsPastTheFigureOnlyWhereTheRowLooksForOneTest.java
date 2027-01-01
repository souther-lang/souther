package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.numeric.Count;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The figure a container is composed up to stopped a walk of its sizes where some size past it is
 * one the row looks for, and not where the walk went over every one of them.
 */
class ASizeIsPastTheFigureOnlyWhereTheRowLooksForOneTest {

    private static final int MOST = CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    private static final NumericSet AT_THE_FIGURE = new NumericSet.At(Count.of(MOST));

    @Test
    void noSizeAskedForIsLargerWhereItIsOneTheWalkComesTo() {
        assertFalse(ContainerAsAWhole.someAreLarger(Long.MAX_VALUE, AT_THE_FIGURE));
    }

    @Test
    void someAreWhereTheSizeAskedForIsPastItOrNoneIsAsked() {
        assertTrue(ContainerAsAWhole.someAreLarger(Long.MAX_VALUE,
                new NumericSet.AwayFrom(List.of(Count.of(MOST)))));
        assertTrue(ContainerAsAWhole.someAreLarger(Long.MAX_VALUE, null));
    }

    @Test
    void noneIsWhereTheContainerHasNoRoomForMore() {
        assertFalse(ContainerAsAWhole.someAreLarger(MOST, null));
    }
}
