package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.check.Carrier;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.WholeNumberSet;

import java.math.BigInteger;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The counts a walk goes over and whether some are past it are of one set: those that are at once
 * what is asked and what there is room for.
 */
class AWalkOfCountsIsStoppedOnlyWhereOneLookedForIsPastItTest {

    private static final int MOST = CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    private static final NumericSet EVEN = new NumericSet.InTheNumbers(
            WholeNumberSet.ofClass(new Congruences(BigInteger.ZERO, BigInteger.TWO)));

    @Test
    void whatIsAskedAndWhatThereIsRoomForAreMetBeforeEitherIsRead() {
        for (List<NumericSet> asked : List.<List<NumericSet>>of(List.of(), List.of(at(MOST)),
                List.of(at(MOST + 1)), List.of(at(MOST + 2)), List.of(awayFrom(MOST + 1)),
                List.of(EVEN), List.of(EVEN, awayFrom(MOST + 2)))) {
            for (int most = MOST; most <= MOST + 2; most++) {
                List<Integer> every = IntStream.rangeClosed(1, most).filter(many -> asked.stream()
                        .allMatch(each -> each.holds(Count.of(many), Carrier.WHOLE))).boxed()
                        .toList();
                CountsLookedFor counts = CountsLookedFor.of(asked).between(1, most);
                String of = asked + " up to " + most;
                assertEquals(every.stream().filter(many -> many <= MOST).toList(),
                        counts.walked(), of);
                assertEquals(every.stream().anyMatch(many -> many > MOST),
                        counts.someAreLarger(), of);
            }
        }
    }

    @Test
    void someAreWhereThereIsRoomForAnyAndNothingIsAsked() {
        assertTrue(CountsLookedFor.of((NumericSet) null).someAreLarger());
    }

    private static NumericSet at(int count) {
        return new NumericSet.At(Count.of(count));
    }

    private static NumericSet awayFrom(int count) {
        return new NumericSet.AwayFrom(List.of(Count.of(count)));
    }
}
