package souther.compiler.numeric;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What bounds on several numbers leave each of them once the numbers after it, in one order, are
 * eliminated: for each number, the bounds of it and of the numbers before it that hold wherever
 * some values of the numbers after it meet every bound given.
 *
 * <p>Exactly those, over the rationals. A bound on a sum two numbers share reaches the first of
 * them only through the second, so a closure reading one bound at a time may leave the first wider
 * than the bounds together do: {@code z + w >= 2}, {@code z + w <= 2}, {@code z - w >= 0} and
 * {@code z - w <= 0} each leave {@code z} anything, and the four leave it one. A number below one
 * bound and above another is between them only where the one is no greater than the other, which
 * is a bound without the number in it (Fourier–Motzkin elimination). So values given in the order,
 * each where the bounds at its own level leave it once the earlier ones stand at theirs, leave
 * every later number some rational value.
 *
 * <p>Not some whole value. {@code a} between one and two with {@code 2b == a} leaves {@code a}
 * both, and only two leaves {@code b} a whole number.
 *
 * <p>Of bounds that weigh the numbers alike and differ in how far they reach, only the tightest
 * is put together with others: what it leaves, the others do. So how many bounds there are to put
 * together turns on how many ways they weigh the numbers, and not on how many ends the numbers
 * before were eliminated between.
 *
 * <p>A bound below a number and one above it that are both of that number alone put together no
 * bound of another, only one of no number that holds or fails, and no pair is counted for it.
 * Numbers no bound holds together are eliminated with no pairs at all.
 *
 * <p>Every other pair of a bound below a number and one above it is a bound, so the bounds may
 * multiply with each number eliminated. A number the bounds hold equal to something multiplies
 * none: it is read as what it equals in every other. The pairs are counted as they are put
 * together, and the elimination stops before a number that would take more than are allowed
 * ({@link StoppedShort}).
 *
 * @param <A> what a number is called
 */
public sealed interface LaterNumbersEliminated<A> {

    /** How many pairs of bounds were put together. */
    long pairsCombined();

    /**
     * Every number eliminated after the first.
     *
     * @param levels for each number, at its place in the order, the bounds weighing it that are of
     *               it and of the numbers before it, the tightest in each direction
     */
    record Eliminated<A>(List<List<Bound<A>>> levels, long pairsCombined)
            implements LaterNumbersEliminated<A> {

        public Eliminated {
            levels = List.copyOf(levels);
        }
    }

    /** No rational values meet the bounds: two of them put together leave a bound of no number
     *  that fails. */
    record NoneLeft<A>(long pairsCombined) implements LaterNumbersEliminated<A> {
    }

    /**
     * Stopped before eliminating the number at {@code place}, which says nothing of the numbers
     * before it.
     *
     * @param place   the place of the number not eliminated
     * @param reached for each number from {@code place} on, the bounds its level holds, exactly as
     *                {@link Eliminated#levels} has them
     * @param why     what stopped it
     */
    record StoppedShort<A>(int place, List<List<Bound<A>>> reached, Why why, long pairsCombined)
            implements LaterNumbersEliminated<A> {

        public StoppedShort {
            reached = List.copyOf(reached);
        }
    }

    /** What stopped an elimination short. */
    sealed interface Why {

        /** The number would have taken more pairs than were allowed. */
        record Pairs() implements Why {}

        /** The exact arithmetic could not hold a bound put together. */
        record Arithmetic(UnheldNumber unheld) implements Why {}
    }

    /**
     * {@code form} below nought where {@code strict}, and at or below it otherwise.
     *
     * @param <A> what a number is called
     */
    record Bound<A>(LinearForm<A> form, boolean strict) {

        /** The bounds {@code form rel 0} states: two for an equation, and none for a value held
         *  out, which leaves the form on either side of it. */
        public static <A> List<Bound<A>> stated(LinearForm<A> form, Rel rel) {
            return switch (rel) {
                case LT -> List.of(new Bound<>(form, true));
                case LE -> List.of(new Bound<>(form, false));
                case GT -> List.of(new Bound<>(form.negate(), true));
                case GE -> List.of(new Bound<>(form.negate(), false));
                case EQ -> List.of(new Bound<>(form, false), new Bound<>(form.negate(), false));
                case NE -> List.of();
            };
        }
    }

    /**
     * What {@code bounds} leave each of {@code order} once the numbers after it are eliminated,
     * putting together no more than {@code pairs} pairs of bounds.
     *
     * @throws IllegalArgumentException where a bound weighs a number not in {@code order}
     */
    static <A> LaterNumbersEliminated<A> of(List<Bound<A>> bounds, List<A> order, long pairs) {
        Map<A, Integer> placeOf = new HashMap<>();
        for (int each = 0; each < order.size(); each++) {
            placeOf.put(order.get(each), each);
        }
        List<List<Bound<A>>> levels = new ArrayList<>();
        order.forEach(_ -> levels.add(List.of()));
        Set<Bound<A>> left = new LinkedHashSet<>();
        for (Bound<A> each : bounds) {
            if (!placeOf.keySet().containsAll(each.form().coefs().keySet())) {
                throw new IllegalArgumentException("a bound weighs a number not in the order: "
                        + each);
            }
            if (!taken(each, placeOf, left)) {
                return new NoneLeft<>(0);
            }
        }
        long combined = 0;
        for (int place = order.size() - 1; place >= 0; place--) {
            A number = order.get(place);
            List<Bound<A>> ofIt = new ArrayList<>();
            Set<Bound<A>> rest = new LinkedHashSet<>();
            left.forEach(each -> (each.form().coefs().containsKey(number) ? ofIt : rest)
                    .add(each));
            List<Bound<A>> level;
            switch (tightestEachWay(ofIt, number)) {
                case ExactAnswer.Held<List<Bound<A>>>(List<Bound<A>> tightest) -> level = tightest;
                case ExactAnswer.Unheld<List<Bound<A>>>(UnheldNumber why) -> {
                    levels.set(place, ofIt);
                    return stopped(place, levels, new Why.Arithmetic(why), combined);
                }
            }
            levels.set(place, level);
            List<Map.Entry<List<Bound<A>>, List<Bound<A>>>> together = putTogether(level, number);
            long these = 0;
            for (Map.Entry<List<Bound<A>>, List<Bound<A>>> each : together) {
                these += (long) each.getKey().size() * each.getValue().size()
                        - each.getKey().stream().filter(LaterNumbersEliminated::ofOneNumber).count()
                        * each.getValue().stream().filter(LaterNumbersEliminated::ofOneNumber)
                                .count();
            }
            if (these > pairs - combined) {
                return stopped(place, levels, new Why.Pairs(), combined);
            }
            for (Map.Entry<List<Bound<A>>, List<Bound<A>>> each : together) {
                for (Bound<A> up : each.getKey()) {
                    for (Bound<A> down : each.getValue()) {
                        combined += (ofOneNumber(up) && ofOneNumber(down)) ? 0 : 1;
                        switch (between(up.form(), down.form(), number)) {
                            case ExactAnswer.Held<LinearForm<A>>(LinearForm<A> between) -> {
                                if (!taken(new Bound<>(between, up.strict() || down.strict()),
                                        placeOf, rest)) {
                                    return new NoneLeft<>(combined);
                                }
                            }
                            case ExactAnswer.Unheld<LinearForm<A>>(UnheldNumber why) -> {
                                return stopped(place, levels, new Why.Arithmetic(why), combined);
                            }
                        }
                    }
                }
            }
            left = rest;
        }
        return new Eliminated<>(levels, combined);
    }

    private static <A> StoppedShort<A> stopped(int place, List<List<Bound<A>>> levels, Why why,
                                               long combined) {
        return new StoppedShort<>(place, levels.subList(place, levels.size()), why, combined);
    }

    private static <A> boolean ofOneNumber(Bound<A> bound) {
        return bound.form().coefs().size() == 1;
    }

    /**
     * Which bounds of {@code level} are put together to eliminate {@code number}, each of the
     * first ones of an entry, which are above it, with each of the second, which are below:
     * everyone with everyone — or, where two hold the number equal to something, every other with
     * those alone. Each of the others then says of what the number equals what it said of the
     * number, and what two of them would say together follows from that.
     */
    private static <A> List<Map.Entry<List<Bound<A>>, List<Bound<A>>>> putTogether(
            List<Bound<A>> level, A number) {
        List<Bound<A>> above = new ArrayList<>();
        List<Bound<A>> below = new ArrayList<>();
        for (Bound<A> each : level) {
            (each.form().coefs().get(number).signum() > 0 ? above : below).add(each);
        }
        Set<Bound<A>> under = Set.copyOf(below);
        Bound<A> equal = above.stream()
                .filter(each -> !each.strict() && under.contains(turned(each)))
                .min(Comparator.comparingInt(each -> each.form().coefs().size())).orElse(null);
        if (equal == null) {
            return List.of(Map.entry(above, below));
        }
        above.remove(equal);
        below.remove(turned(equal));
        return List.of(Map.entry(List.of(equal), below),
                Map.entry(above, List.of(turned(equal))));
    }

    /** The bound holding the form at or above nought that {@code bound} holds at or below it. */
    private static <A> Bound<A> turned(Bound<A> bound) {
        return new Bound<>(bound.form().negate(), bound.strict());
    }

    /**
     * Of {@code bounds}, each weighing {@code number}, the one in each direction that leaves the
     * least room — or why the exact arithmetic cannot say which. Bounds whose weights are one the
     * other's scaled are one direction, and of {@code c + k·n + …} and {@code c' + k'·n + …} in
     * one the tighter has the greater {@code c/|k|}, and of two at the same, the strict one holds.
     * Two are set beside each other as they are written, {@code c·|k'|} against {@code c'·|k|},
     * and not as they would be divided through, so what the arithmetic cannot say is one answer
     * and not a bound taken as it stands.
     */
    private static <A> ExactAnswer<List<Bound<A>>> tightestEachWay(List<Bound<A>> bounds,
                                                                  A number) {
        Map<Map<A, ExactRatio>, Bound<A>> out = new LinkedHashMap<>();
        for (Bound<A> each : bounds) {
            ExactRatio weight = each.form().coefs().get(number).abs();
            Map<A, ExactRatio> way = each.form().coefs();
            if (!weight.equals(ExactRatio.ONE)) {
                LinearForm<A> scaled = new LinearForm<>(ExactRatio.ZERO, way).dividedBy(weight)
                        .orNull();
                way = scaled == null ? way : scaled.coefs();
            }
            Bound<A> had = out.putIfAbsent(way, each);
            if (had == null) {
                continue;
            }
            switch (each.form().constant().times(had.form().coefs().get(number).abs())
                    .flatMap(other -> had.form().constant().times(weight).map(other::compareTo))) {
                case ExactAnswer.Held<Integer>(Integer by) -> {
                    if (by > 0 || (by == 0 && each.strict())) {
                        out.put(way, each);
                    }
                }
                case ExactAnswer.Unheld<Integer>(UnheldNumber why) -> {
                    return ExactAnswer.unheld(why);
                }
            }
        }
        return ExactAnswer.held(List.copyOf(out.values()));
    }

    /**
     * What {@code up}, weighing {@code number} above nought, and {@code down}, weighing it below,
     * leave without it: each scaled by the other's weight so the two weights cancel, and added — or
     * why the exact arithmetic cannot hold that.
     */
    private static <A> ExactAnswer<LinearForm<A>> between(LinearForm<A> up, LinearForm<A> down,
                                                          A number) {
        ExactRatio above = up.coefs().get(number);
        ExactRatio below = down.coefs().get(number).negated();
        return up.times(below).flatMap(upScaled -> down.times(above).flatMap(upScaled::plus));
    }

    /**
     * Adds {@code bound} to {@code into}, divided through by the weight of the latest number it is
     * of so that one bound written at two scales is added once — or, where it is of no number,
     * answers whether it holds and adds nothing.
     */
    private static <A> boolean taken(Bound<A> bound, Map<A, Integer> placeOf, Set<Bound<A>> into) {
        LinearForm<A> form = bound.form();
        if (form.coefs().isEmpty()) {
            int sign = form.constant().signum();
            return bound.strict() ? sign < 0 : sign <= 0;
        }
        A latest = null;
        for (A each : form.coefs().keySet()) {
            if (latest == null || placeOf.get(each) > placeOf.get(latest)) {
                latest = each;
            }
        }
        LinearForm<A> scaled = form.dividedBy(form.coefs().get(latest).abs()).orNull();
        into.add(scaled == null ? bound : new Bound<>(scaled, bound.strict()));
        return true;
    }
}
