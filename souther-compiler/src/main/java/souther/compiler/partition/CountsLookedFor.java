package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.numeric.WholeNumberSet;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The counts a container is looked for at: how many elements it holds, or how often it holds one.
 *
 * <p>The counts there can be — asked, and with room for them — and not those a walk reaches. What
 * the most elements a container is composed with allows is a part of them ({@link #walked}), and
 * the figure stopped the walk exactly where there is another part ({@link #someAreLarger}). So
 * what makes a count one there cannot be is said here before either is read, and where several
 * counts take their elements from one container, each is held to what the others leave of the
 * figure.
 */
record CountsLookedFor(WholeNumberSet counts) {

    private static final int MOST_ELEMENTS =
            CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    /** No count at all. */
    static final CountsLookedFor NONE = new CountsLookedFor(WholeNumberSet.NONE);

    /** Every count that is one of {@code asked}, or every count where it is null. */
    static CountsLookedFor of(NumericSet asked) {
        return of(asked == null ? List.of() : List.of(asked));
    }

    /** Every count that is one of each of {@code asked}. */
    static CountsLookedFor of(List<NumericSet> asked) {
        WholeNumberSet counts = from(BigInteger.ZERO, null);
        for (NumericSet each : asked) {
            WholeNumberSet numbers = each.wholeNumbers(Carrier.WHOLE);
            counts = counts.and(numbers == null ? asFarAsToldOf(each) : numbers);
        }
        return new CountsLookedFor(counts);
    }

    /** The counts of {@code asked} where an end of it is not worked out: each a container is
     *  composed with is asked about by itself, and any past those may be one. */
    private static WholeNumberSet asFarAsToldOf(NumericSet asked) {
        return WholeNumberSet.ofRuns(WholeNumberRuns.of(IntStream.rangeClosed(0, MOST_ELEMENTS)
                        .filter(many -> asked.holds(Count.of(many), Carrier.WHOLE))
                        .mapToObj(BigInteger::valueOf).toList()))
                .or(from(BigInteger.valueOf(MOST_ELEMENTS + 1L), null));
    }

    private static WholeNumberSet from(BigInteger least, BigInteger most) {
        return WholeNumberSet.ofRuns(WholeNumberRuns.one(least, most));
    }

    /** Those of these from {@code least} to {@code most}. */
    CountsLookedFor between(long least, long most) {
        return new CountsLookedFor(
                counts.and(from(BigInteger.valueOf(least), BigInteger.valueOf(most))));
    }

    /** Those of these from {@code least} on. */
    CountsLookedFor from(long least) {
        return new CountsLookedFor(counts.and(from(BigInteger.valueOf(least), null)));
    }

    /** These, {@code least} in place of those below it. */
    CountsLookedFor orAtLeast(long least) {
        WholeNumberSet raised = from(least).counts;
        return new CountsLookedFor(between(0, least).isNone() ? raised
                : raised.or(from(BigInteger.valueOf(least), BigInteger.valueOf(least))));
    }

    /** Those of these no greater than every one of {@code others}. */
    CountsLookedFor within(CountsLookedFor others) {
        BigInteger most = others.counts.greatest();
        return others.isNone() ? others
                : new CountsLookedFor(counts.and(from(BigInteger.ZERO, most)));
    }

    boolean isNone() {
        return counts.isNone();
    }

    boolean holds(int many) {
        return counts.holds(BigInteger.valueOf(many));
    }

    /** The fewest of these, there being one, or as many as a container can hold where it is more:
     *  several of them are added up. */
    long least() {
        return counts.least().min(BigInteger.valueOf(Integer.MAX_VALUE)).longValueExact();
    }

    /** Those a container is composed with, the fewest first. */
    List<Integer> walked() {
        return walkedBeside(0);
    }

    /** Those a container is composed with where it holds {@code others} elements beside them. */
    List<Integer> walkedBeside(long others) {
        List<Integer> out = new ArrayList<>();
        for (BigInteger at = counts.leastAtOrAbove(BigInteger.ZERO);
                at != null && at.compareTo(BigInteger.valueOf(MOST_ELEMENTS - others)) <= 0;
                at = counts.leastAtOrAbove(at.add(BigInteger.ONE))) {
            out.add(at.intValueExact());
        }
        return Collections.unmodifiableList(out);
    }

    /** Whether one of these is more than a container is composed with. */
    boolean someAreLarger() {
        return someAreLargerBeside(0);
    }

    /** Whether one of these, with {@code others} elements beside them, is more than a container is
     *  composed with. */
    boolean someAreLargerBeside(long others) {
        return counts.leastAtOrAbove(
                BigInteger.valueOf(Math.max(0, MOST_ELEMENTS + 1 - others))) != null;
    }
}
