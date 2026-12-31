package souther.compiler.partition;

import souther.compiler.collect.EachNodeOnce;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where a run gets to each condition inside one: what stood on the way to the whole, and what the
 * parts evaluated before it came out as.
 *
 * <p>A condition used in two places is one condition two ways lead to, and conditions made through
 * a name used twice are led to by as many ways as two to the depth of the chain. So the ways are
 * not written out. Each condition is worked out once, after everything that holds it, and where
 * ways meet at one it is reached by one of several ({@link OnTheWay.OneOf}), each made of what its
 * holder is reached by. Taking them one at a time is for whoever looks for a row
 * ({@link OneOfEach}).
 *
 * <p>Working each out once is not one step for each. What has been evaluated is kept for each
 * condition as a mark for every other, and a way to a condition may hold an entry for every
 * condition around it, so what is done and what is held may grow as the square of the conditions.
 * Neither follows how many ways there are.
 *
 * <p>A way is one to a condition only where the condition has not been evaluated on it already. A
 * condition comes out one way however often it is asked, so evaluated again it says what it said:
 * the second {@code a} of {@code a && a} is no second way to {@code a}. Only a condition that has
 * been evaluated on every run along the way is left out, and never one for having been met: under
 * {@code (p && a) || (q && a)} a run whose {@code p} fails gets to the second {@code a} first.
 */
final class HowConditionsAreReached {

    /**
     * One truth or comparison, and what stands on the way to it.
     *
     * @param onTheWay every condition on the way, each with what became of it
     */
    record Reached(Condition.OfOneConstruct condition, List<OnTheWay> onTheWay) {}

    /**
     * One way to a condition.
     *
     * @param evaluated the conditions every run along it has evaluated
     * @param past      what the ones it turned on came out as
     */
    private record Way(BitSet evaluated, List<OnTheWay> past) {}

    private final ConditionMeanings states;
    private final ConditionNumbering numbering;
    /** Each condition, with those inside it before it, and where each comes in that. */
    private final List<Condition> insideFirst = new ArrayList<>();
    private final EachNodeOnce<Condition, Integer> at = new EachNodeOnce<>();
    /** What has been evaluated wherever a condition came out true, and wherever it came out
     *  false, by where the condition comes. */
    private final List<BitSet> whereTrue = new ArrayList<>();
    private final List<BitSet> whereFalse = new ArrayList<>();
    private final Map<Condition, List<Way>> ways = new IdentityHashMap<>();
    private final Map<Condition, List<OnTheWay>> reachedPast = new IdentityHashMap<>();

    private HowConditionsAreReached(ConditionMeanings states, ConditionNumbering numbering) {
        this.states = states;
        this.numbering = numbering;
    }

    /** Every truth and comparison {@code whole} asks, in the order a run could first meet them,
     *  {@code assumed} standing on the way to {@code whole}. */
    static List<Reached> inside(Condition whole, List<OnTheWay> assumed, ConditionMeanings states,
                                ConditionNumbering numbering) {
        HowConditionsAreReached reached = new HowConditionsAreReached(states, numbering);
        reached.workOut(whole, assumed);
        List<Reached> out = new ArrayList<>();
        EachNodeOnce.visit(List.of(whole), Collections.newSetFromMap(new IdentityHashMap<>()),
                Condition::inside, each -> {
                    if (each instanceof Condition.OfOneConstruct one) {
                        out.add(new Reached(one, reached.reachedPast.get(each)));
                    }
                });
        return Collections.unmodifiableList(out);
    }

    private void workOut(Condition whole, List<OnTheWay> assumed) {
        at.ofPartsFirst(whole, Condition::inside, each -> {
            insideFirst.add(each);
            whereTrue.add(evaluatedWhere(each, true));
            whereFalse.add(evaluatedWhere(each, false));
            return insideFirst.size() - 1;
        });
        ways.put(whole, List.of(new Way(new BitSet(), assumed)));
        for (Condition each : insideFirst.reversed()) {
            List<Way> to = ways.get(each);
            List<OnTheWay> past = meeting(each, to.stream().map(Way::past).distinct().toList());
            reachedPast.put(each, past);
            if (each instanceof Condition.Joined joined) {
                BitSet evaluated = (BitSet) to.getFirst().evaluated().clone();
                to.forEach(way -> evaluated.and(way.evaluated()));
                leadsTo(joined.left(), evaluated, past);
                boolean goesOn = joined.rightRunsWhenLeftIs();
                evaluated.or(where(joined.left(), goesOn));
                leadsTo(joined.right(), evaluated,
                        ComparisonReadings.taking(joined.left(), goesOn, states, past, numbering));
            }
        }
    }

    private void leadsTo(Condition to, BitSet evaluated, List<OnTheWay> past) {
        if (!evaluated.get(at.known(to))) {
            ways.computeIfAbsent(to, _ -> new ArrayList<>())
                    .add(new Way((BitSet) evaluated.clone(), past));
        }
    }

    private BitSet where(Condition condition, boolean holds) {
        return (holds ? whereTrue : whereFalse).get(at.known(condition));
    }

    /**
     * What every run that brought {@code condition} out {@code holds} has evaluated, itself with
     * it. Joined, it came to its right part, or came out so by its left alone, which is the way
     * its left does not go on.
     */
    private BitSet evaluatedWhere(Condition condition, boolean holds) {
        BitSet out = new BitSet();
        if (condition instanceof Condition.Joined joined) {
            boolean goesOn = joined.rightRunsWhenLeftIs();
            out.or(where(joined.left(), goesOn));
            out.or(where(joined.right(), holds));
            if (holds != goesOn) {
                out.and(where(joined.left(), holds));
            }
        }
        out.set(insideFirst.size() - 1);
        return out;
    }

    /**
     * What stands on the way to {@code condition} where each of {@code pasts} is what a way to it
     * is past: what all of them begin with, and then one of what each goes on with. Nothing more
     * where some way goes on with nothing, since past that one a row met only what all of them
     * begin with.
     */
    private static List<OnTheWay> meeting(Condition condition, List<List<OnTheWay>> pasts) {
        List<OnTheWay> first = pasts.getFirst();
        if (pasts.size() == 1) {
            return first;
        }
        int shared = 0;
        while (sameAt(pasts, shared)) {
            shared++;
        }
        List<OnTheWay> out = new ArrayList<>(first.subList(0, shared));
        int from = shared;
        if (pasts.stream().allMatch(past -> past.size() > from)) {
            out.add(OnTheWay.OneOf.of(condition.occurrence(), condition.anchor(),
                    pasts.stream().map(past -> past.subList(from, past.size())).toList(),
                    Optional.empty()));
        }
        return Collections.unmodifiableList(out);
    }

    /** Whether every one of {@code pasts} has the same entry at {@code index}. */
    private static boolean sameAt(List<List<OnTheWay>> pasts, int index) {
        List<OnTheWay> first = pasts.getFirst();
        return pasts.stream().allMatch(past -> past.size() > index
                && past.get(index).equals(first.get(index)));
    }
}
