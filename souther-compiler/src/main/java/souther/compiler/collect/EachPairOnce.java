package souther.compiler.collect;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The pairs a walk down two graphs side by side has gone into, so that it goes into each once.
 *
 * <p>What {@link EachNodeOnce} is for a walk down one graph. Two graphs made alike and apart hold
 * their shared nodes at the same places, so a walk that goes down both by every way comes to one
 * pair of nodes as often as there are ways to it, however few the nodes are. Nodes are told apart by
 * identity, and a pair is the one node beside the other.
 *
 * <p>What a pair says is the same each time it is come to: a comparison stops at the first
 * difference, so a pair come to again was alike, and a walk that files what a pair says has filed
 * it.
 *
 * <p>Not thread-safe: a walk is one thread's.
 *
 * @param <N> the node
 */
public final class EachPairOnce<N> {

    private final Map<N, Set<N>> met = new IdentityHashMap<>();

    /** Whether {@code one} beside {@code other} is come to for the first time. */
    public boolean first(N one, N other) {
        return met.computeIfAbsent(one, _ -> Collections.newSetFromMap(new IdentityHashMap<>()))
                .add(other);
    }

    /**
     * Whether the graphs under {@code one} and {@code other} are alike: every pair of nodes at the
     * same place says the same, and holds as many nodes in as many lists.
     *
     * <p>The pairs yet to be compared are kept here and not on the stack, so graphs as deep as there
     * are can be compared, wherever a value holding one is a key.
     *
     * @param inside what a node holds, in the lists it holds it in
     * @param beside whether two nodes say the same beside what they hold; asked of what holds
     *               nothing, whether the two are equal
     */
    public static <N> boolean alike(N one, N other, Function<N, List<List<N>>> inside,
                                    BiPredicate<N, N> beside) {
        return walked(one, other, inside, beside, false);
    }

    /**
     * Each pair of nodes at the same place under {@code one} and {@code other}, given to
     * {@code visit} once: a node beside itself too, since what is told of the one side and of the
     * other may differ where the nodes do not.
     *
     * @throws IllegalArgumentException where a node of the one holds as many nodes in as many lists
     *                                  as the other does not
     */
    public static <N> void visit(N one, N other, Function<N, List<List<N>>> inside,
                                 BiConsumer<N, N> visit) {
        if (!walked(one, other, inside, (mine, theirs) -> {
            visit.accept(mine, theirs);
            return true;
        }, true)) {
            throw new IllegalArgumentException("two graphs gone down side by side are of one shape,"
                    + " and these are not: " + one.getClass().getSimpleName() + " beside "
                    + other.getClass().getSimpleName());
        }
    }

    /** Whether every pair is one {@code goOn} says yes of, and holds alike. */
    private static <N> boolean walked(N one, N other, Function<N, List<List<N>>> inside,
                                      BiPredicate<N, N> goOn, boolean intoOneBesideItself) {
        EachPairOnce<N> pairs = new EachPairOnce<>();
        Deque<N> these = new ArrayDeque<>(List.of(one));
        Deque<N> those = new ArrayDeque<>(List.of(other));
        while (!these.isEmpty()) {
            N mine = these.pop();
            N theirs = those.pop();
            if ((mine == theirs && !intoOneBesideItself) || !pairs.first(mine, theirs)) {
                continue;
            }
            if (!goOn.test(mine, theirs)) {
                return false;
            }
            List<List<N>> held = inside.apply(mine);
            List<List<N>> heldThere = inside.apply(theirs);
            if (held.size() != heldThere.size()) {
                return false;
            }
            // The last first, so that the first is the one come to next.
            for (int at = held.size() - 1; at >= 0; at--) {
                if (held.get(at).size() != heldThere.get(at).size()) {
                    return false;
                }
                held.get(at).reversed().forEach(these::push);
                heldThere.get(at).reversed().forEach(those::push);
            }
        }
        return true;
    }
}
