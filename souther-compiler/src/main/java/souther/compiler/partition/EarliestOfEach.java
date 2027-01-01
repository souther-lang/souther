package souther.compiler.partition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Every pairing of one thing with one of what goes with it, or the earliest of each where there
 * are more pairings than are taken.
 *
 * <p>What is listed to be chosen among is listed with what stands for a part of it before what is
 * only more of the same part. A listing of pairings that is cut keeps that only if neither side is
 * walked to its end before the other is taken a step: one side walked whole beside the first of the
 * other spends the figure on more of one part, and a part the other side lists next is never
 * paired.
 */
final class EarliestOfEach {

    private EarliestOfEach() {
    }

    /**
     * Up to {@code most} of the pairings of each of {@code firsts} with each of what
     * {@code beside} gives for it. Where that is every one of them, in the order of the firsts;
     * otherwise a pairing comes before every pairing of anything listed later than both its sides.
     */
    static <A, B, C> List<C> paired(List<A> firsts, Function<A, List<B>> beside, int most,
                                    BiFunction<A, B, C> pair) {
        List<List<B>> seconds = firsts.stream().map(beside).toList();
        long every = 0;
        int longest = firsts.size();
        for (List<B> each : seconds) {
            every += each.size();
            longest = Math.max(longest, each.size());
        }
        List<C> out = new ArrayList<>();
        if (every <= most) {
            for (int first = 0; first < firsts.size(); first++) {
                for (B second : seconds.get(first)) {
                    out.add(pair.apply(firsts.get(first), second));
                }
            }
            return Collections.unmodifiableList(out);
        }
        // Each step takes one more of either side, and pairs what it took with all taken before.
        for (int taken = 1; taken - 1 < longest && out.size() < most; taken++) {
            for (int first = 0; first < Math.min(taken, firsts.size()); first++) {
                List<B> with = seconds.get(first);
                int from = first == taken - 1 ? 0 : taken - 1;
                int to = Math.min(taken, with.size());
                for (int second = from; second < to && out.size() < most; second++) {
                    out.add(pair.apply(firsts.get(first), with.get(second)));
                }
            }
        }
        return Collections.unmodifiableList(out);
    }
}
