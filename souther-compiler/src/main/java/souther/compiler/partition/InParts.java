package souther.compiler.partition;

import souther.compiler.inputs.TermPath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Things to choose among, held by the part each is of: the values of a part answer alike whatever
 * is still to be asked of them, and differ only from one another.
 *
 * <p>What is asked decides the parts, and never what the values are. Each part says the places it
 * is told from the others at, and once nothing still to be asked tells values apart at a place,
 * the parts that differed there alone are one ({@link #toldApartAt}): two truths nothing asks about
 * are two values of one part, as two numbers no statement turns between are.
 *
 * <p>One value of a part is every way an element there answers, and more of them are for a reader
 * that needs several different ones. A list of them all has lost which is which, and whoever makes
 * longer things of it or stops it at a figure has only the order to go by. Held by part, what is
 * made of two of these is in parts again, one for each pair of theirs, so a thing made in two steps
 * is in the parts it has made in one; and a figure leaves out more of a part before it leaves out a
 * part ({@link #upTo}).
 *
 * @param parts the parts, no one of them empty
 */
record InParts<T>(List<Part<T>> parts) {

    /**
     * One part.
     *
     * @param told   where its values are told from those of the other parts, each place with which
     *               of the differences there is theirs
     * @param values its values, the ones to take first in front
     */
    record Part<T>(Map<TermPath, Integer> told, List<T> values) {

        Part {
            told = Collections.unmodifiableMap(new LinkedHashMap<>(told));
            values = List.copyOf(values);
        }

        private <R> Part<R> holding(List<R> others) {
            return new Part<>(told, others);
        }

        /** These values, told apart at {@code place} besides, as its {@code which}-th there. */
        private Part<T> at(TermPath place, int which) {
            Map<TermPath, Integer> with = new LinkedHashMap<>(told);
            with.put(place, which);
            return new Part<>(with, values);
        }
    }

    InParts {
        parts = parts.stream().filter(each -> !each.values().isEmpty()).toList();
    }

    /** The values of each of {@code parts}, nothing said of where they are told apart. */
    static <T> InParts<T> of(List<List<T>> parts) {
        return new InParts<>(parts.stream().map(each -> new Part<>(Map.of(), each)).toList());
    }

    /** Each of {@code values} a part of its own. */
    static <T> InParts<T> eachOfItsOwn(List<T> values) {
        return of(values.stream().map(List::of).toList());
    }

    /** The parts of each of {@code some}, in order. */
    static <T> InParts<T> together(List<InParts<T>> some) {
        return new InParts<>(some.stream().flatMap(each -> each.parts.stream()).toList());
    }

    /** The parts of each of {@code some}, in order, told apart at {@code place} by which of them
     *  each is of. */
    static <T> InParts<T> eitherAt(TermPath place, List<InParts<T>> some) {
        return together(IntStream.range(0, some.size())
                .mapToObj(which -> new InParts<>(some.get(which).parts.stream()
                        .map(part -> part.at(place, which)).toList())).toList());
    }

    /** These, told apart at {@code place} by which part each is of. */
    InParts<T> at(TermPath place) {
        return eitherAt(place, parts.stream().map(part -> new InParts<>(List.of(part))).toList());
    }

    /** These, told apart at the places {@code asked} says and nowhere else: parts that differed
     *  only at the others are one, its values the first of each of them before a second of any. */
    InParts<T> toldApartAt(Predicate<TermPath> asked) {
        Map<Map<TermPath, Integer>, List<Part<T>>> alike = new LinkedHashMap<>();
        for (Part<T> part : parts) {
            Map<TermPath, Integer> still = new LinkedHashMap<>(part.told());
            still.keySet().removeIf(asked.negate());
            alike.computeIfAbsent(still, _ -> new ArrayList<>()).add(part);
        }
        List<Part<T>> out = new ArrayList<>();
        alike.forEach((told, some) -> out.add(new Part<>(told, new InParts<>(some).values())));
        return new InParts<>(out);
    }

    /** How many values there are, over every part. */
    int size() {
        return parts.stream().mapToInt(part -> part.values().size()).sum();
    }

    /** Every value once: one of each part, then a second of each that has one, and so on. */
    List<T> values() {
        Set<T> out = new LinkedHashSet<>();
        int longest = parts.stream().mapToInt(part -> part.values().size()).max().orElse(0);
        for (int at = 0; at < longest; at++) {
            for (Part<T> part : parts) {
                if (at < part.values().size()) {
                    out.add(part.values().get(at));
                }
            }
        }
        return List.copyOf(out);
    }

    /** {@code most} of these at the most: those {@link #values} lists first. */
    InParts<T> upTo(int most) {
        int[] room = shared(parts.stream().mapToLong(part -> part.values().size()).toArray(), most);
        return new InParts<>(IntStream.range(0, parts.size())
                .mapToObj(at -> parts.get(at).holding(parts.get(at).values().subList(0, room[at])))
                .toList());
    }

    /** How many of {@code most} each part is given, where {@code has} is how many it has: one for
     *  each part, then a second for each that has one, and so on. */
    private static int[] shared(long[] has, int most) {
        int[] room = new int[has.length];
        int left = most;
        for (boolean some = true; some && left > 0; ) {
            some = false;
            for (int part = 0; part < has.length && left > 0; part++) {
                if (room[part] < has[part]) {
                    room[part]++;
                    left--;
                    some = true;
                }
            }
        }
        return room;
    }

    /** These without the values {@code kept} turns away, each part keeping the order it has. */
    InParts<T> only(Predicate<T> kept) {
        return new InParts<>(parts.stream()
                .map(part -> part.holding(part.values().stream().filter(kept).toList())).toList());
    }

    /**
     * {@link #only} where {@code kept} may answer differently of two values of one part: a part
     * all of whose values are turned away is then not one with no value, since those it was given
     * say nothing of the rest. It stays, behind the parts some value of which is kept.
     */
    InParts<T> onlyWhereSomeAre(Predicate<T> kept) {
        List<Part<T>> some = new ArrayList<>();
        List<Part<T>> none = new ArrayList<>();
        for (Part<T> part : parts) {
            Part<T> left = part.holding(part.values().stream().filter(kept).toList());
            if (left.values().isEmpty()) {
                none.add(part);
            } else {
                some.add(left);
            }
        }
        some.addAll(none);
        return new InParts<>(some);
    }

    <R> InParts<R> map(Function<T, R> each) {
        return new InParts<>(parts.stream()
                .map(part -> part.holding(part.values().stream().map(each).toList())).toList());
    }

    /**
     * {@code most} at the most of what {@code pair} makes of one of these and one of
     * {@code others}, in a part for each pair of their parts, told apart where either is.
     *
     * <p>Each part is given its share of {@code most} before anything is made, so nothing is made
     * that is not kept.
     */
    <B, C> InParts<C> with(InParts<B> others, int most, BiFunction<T, B, C> pair) {
        List<Pair<Part<T>, Part<B>>> both = pairs(parts, _ -> others.parts, most);
        int[] room = shared(both.stream().mapToLong(each ->
                (long) each.first().values().size() * each.second().values().size()).toArray(), most);
        List<Part<C>> out = new ArrayList<>();
        for (int at = 0; at < both.size(); at++) {
            Part<T> one = both.get(at).first();
            Part<B> other = both.get(at).second();
            Map<TermPath, Integer> told = new LinkedHashMap<>(one.told());
            told.putAll(other.told());
            out.add(new Part<>(told, varied(one.values(), other.values(), room[at], pair)));
        }
        return new InParts<>(out);
    }

    /**
     * {@code most} at the most of what {@code pair} makes of one of {@code ones} and one of
     * {@code others}, each differing from the one before on both sides where both have another.
     *
     * <p>Nothing asked tells these apart, and a reader taking several is one that needs them
     * different: whatever it is that has to differ, the first few here hold as many values of
     * either side as there are of them to hold.
     */
    private static <A, B, C> List<C> varied(List<A> ones, List<B> others, int most,
                                            BiFunction<A, B, C> pair) {
        int longer = Math.max(ones.size(), others.size());
        List<C> out = new ArrayList<>();
        for (int made = 0; made < most; made++) {
            // Once around the longer side for each step the shorter is moved on by, which is
            // every pair once.
            int at = made % longer;
            int moved = at + made / longer;
            out.add(pair.apply(ones.get((ones.size() == longer ? at : moved) % ones.size()),
                    others.get((ones.size() == longer ? moved : at) % others.size())));
        }
        return Collections.unmodifiableList(out);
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
