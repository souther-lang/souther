package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.numeric.WholeNumberSet;

import java.math.BigInteger;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The counts a container is looked for at: how many elements it holds, or how often it holds one.
 *
 * <p>One set says both which counts a walk goes over ({@link #walked}) and whether the most
 * elements a container is composed with left some of them out ({@link #someAreLarger}). A walk was
 * stopped by that figure exactly where a count looked for is past it, so what the rows ask and
 * what there is room for are met before either is read: each alone may run past the figure where no
 * count is in both.
 *
 * @param least the fewest looked for
 * @param most  the most there is room for
 * @param asked what each count is asked to be one of, all of them at once
 */
record CountsLookedFor(int least, long most, List<NumericSet> asked) {

    private static final int MOST_ELEMENTS =
            CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    CountsLookedFor {
        asked = List.copyOf(asked);
    }

    /** Every count that is one of {@code asked}, or every count where it is null. */
    static CountsLookedFor of(NumericSet asked) {
        return of(asked == null ? List.of() : List.of(asked));
    }

    /** Every count that is one of each of {@code asked}. */
    static CountsLookedFor of(List<NumericSet> asked) {
        return new CountsLookedFor(0, Long.MAX_VALUE, asked);
    }

    /** Those of these from {@code least} to {@code most}. */
    CountsLookedFor between(int least, long most) {
        return new CountsLookedFor(Math.max(this.least, least), Math.min(this.most, most), asked);
    }

    /** Those of these from {@code least} on. */
    CountsLookedFor from(int least) {
        return between(least, most);
    }

    boolean holds(int many) {
        return least <= many && many <= most
                && asked.stream().allMatch(each -> each.holds(Count.of(many), Carrier.WHOLE));
    }

    /** Those a container is composed with, the fewest first. */
    List<Integer> walked() {
        return IntStream.rangeClosed(least, MOST_ELEMENTS).filter(this::holds).boxed().toList();
    }

    /** Whether one of these is more than a container is composed with, as far as what is asked
     *  can be told. */
    boolean someAreLarger() {
        if (most <= MOST_ELEMENTS) {
            return false;
        }
        WholeNumberSet past = WholeNumberSet.ofRuns(WholeNumberRuns.one(
                BigInteger.valueOf(Math.max(least, MOST_ELEMENTS + 1L)), BigInteger.valueOf(most)));
        for (NumericSet each : asked) {
            WholeNumberSet numbers = each.wholeNumbers(Carrier.WHOLE);
            past = numbers == null ? past : past.and(numbers);
        }
        return !past.isNone();
    }
}
