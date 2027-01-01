package souther.compiler.partition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Things to choose among, held by the part each is of: the values of a part answer alike whatever
 * they were parted by, and differ only from one another.
 *
 * <p>One value of a part is every way an element there answers, and more of them are for a reader
 * that needs several different ones. A list of them all has lost which is which, and whoever makes
 * longer things of it or stops it at a figure has only the order to go by. Held by part, what is
 * made of two of these is in parts again, one for each pair of theirs, so a thing made in two steps
 * is in the parts it has made in one; and a figure leaves out more of a part before it leaves out a
 * part ({@link #upTo}).
 *
 * @param parts the values of each part, the ones to take first in front; no part is empty
 */
record InParts<T>(List<List<T>> parts) {

    InParts {
        parts = parts.stream().filter(each -> !each.isEmpty()).map(List::copyOf).toList();
    }

    /** Each of {@code values} a part of its own. */
    static <T> InParts<T> eachOfItsOwn(List<T> values) {
        return new InParts<>(values.stream().map(List::of).toList());
    }

    /** The parts of each of {@code some}, in order. */
    static <T> InParts<T> together(List<InParts<T>> some) {
        return new InParts<>(some.stream().flatMap(each -> each.parts.stream()).toList());
    }

    /** How many values there are, over every part. */
    int size() {
        return parts.stream().mapToInt(List::size).sum();
    }

    /** Every value once: one of each part, then a second of each that has one, and so on. */
    List<T> values() {
        Set<T> out = new LinkedHashSet<>();
        int longest = parts.stream().mapToInt(List::size).max().orElse(0);
        for (int at = 0; at < longest; at++) {
            for (List<T> part : parts) {
                if (at < part.size()) {
                    out.add(part.get(at));
                }
            }
        }
        return List.copyOf(out);
    }

    /** {@code most} of these at the most: those {@link #values} lists first. */
    InParts<T> upTo(int most) {
        if (size() <= most) {
            return this;
        }
        List<List<T>> out = new ArrayList<>();
        parts.forEach(_ -> out.add(new ArrayList<>()));
        int left = most;
        for (int at = 0; left > 0; at++) {
            for (int part = 0; part < parts.size() && left > 0; part++) {
                if (at < parts.get(part).size()) {
                    out.get(part).add(parts.get(part).get(at));
                    left--;
                }
            }
        }
        return new InParts<>(out);
    }

    /** These without the values {@code kept} turns away, each part keeping the order it has. */
    InParts<T> only(Predicate<T> kept) {
        return new InParts<>(parts.stream().map(part -> part.stream().filter(kept).toList())
                .toList());
    }

    <R> InParts<R> map(Function<T, R> each) {
        return new InParts<>(parts.stream().map(part -> part.stream().map(each).toList()).toList());
    }

    /** {@code most} at the most of what {@code pair} makes of one of these and one of
     *  {@code others}, in a part for each pair of their parts. */
    <B, C> InParts<C> with(InParts<B> others, int most, BiFunction<T, B, C> pair) {
        List<List<C>> out = new ArrayList<>();
        for (Pair<List<T>, List<B>> both : pairs(parts, _ -> others.parts, most)) {
            out.add(pairs(both.first(), _ -> both.second(), most).stream()
                    .map(each -> pair.apply(each.first(), each.second())).toList());
        }
        return new InParts<>(out).upTo(most);
    }

    /** One thing with one of what goes with it. */
    record Pair<A, B>(A first, B second) {}

    /**
     * {@code most} at the most of the pairs of each of {@code firsts} with each of what
     * {@code beside} gives for it, every one before all of those of anything listed later than
     * both its sides: one side walked to its end beside the first of the other would leave out
     * what the other lists next.
     */
    static <A, B> List<Pair<A, B>> pairs(List<A> firsts, Function<A, List<B>> beside, int most) {
        List<List<B>> seconds = firsts.stream().map(beside).toList();
        int longest = Math.max(firsts.size(),
                seconds.stream().mapToInt(List::size).max().orElse(0));
        List<Pair<A, B>> out = new ArrayList<>();
        // Each step takes one more of either side, and pairs what it took with all taken before.
        for (int taken = 1; taken - 1 < longest && out.size() < most; taken++) {
            for (int first = 0; first < Math.min(taken, firsts.size()); first++) {
                List<B> with = seconds.get(first);
                int from = first == taken - 1 ? 0 : taken - 1;
                int to = Math.min(taken, with.size());
                for (int second = from; second < to && out.size() < most; second++) {
                    out.add(new Pair<>(firsts.get(first), with.get(second)));
                }
            }
        }
        return Collections.unmodifiableList(out);
    }
}
