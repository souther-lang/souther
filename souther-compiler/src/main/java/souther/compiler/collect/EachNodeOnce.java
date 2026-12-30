package souther.compiler.collect;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * What one walk over a graph works out of each node, worked out once however many ways lead to
 * the node.
 *
 * <p>A name used twice holds one object in two places, so the derivations, conditions, reads and
 * statements made from it are graphs, and the ways down a chain of names each using the one before
 * it twice are two to the depth. A walk that recurses into such a structure for itself pays for
 * every way; asked here, it pays for every node. The walk owns what it keeps: one of these is made
 * for a question, answers it, and is let go, so what a node came to is never read under another
 * question's premises.
 *
 * <p>Nodes are told apart by identity. Two equal nodes made apart are two nodes here, and what is
 * worked out of each is the same for both only where the walk's answer is a function of the
 * node's value; a walk whose answer is not that keeps a node for each way it is made.
 *
 * <p>The recursion {@code work} makes into the nodes below is {@link #of} again. It is held in
 * the map only when {@code work} returns, so a node reached from inside its own work is worked
 * out afresh: that is a cycle, and a graph of reads has none.
 *
 * <p>Not thread-safe: a walk is one thread's.
 *
 * @param <N> the node
 * @param <R> what is worked out of it
 */
public final class EachNodeOnce<N, R> {

    private final Map<N, R> worked = new IdentityHashMap<>();

    /** What {@code work} says of {@code node}: worked out the first time it is asked, and the same
     *  answer after. */
    public R of(N node, Function<N, R> work) {
        R known = known(node);
        return known != null ? known : keep(node, work.apply(node));
    }

    /**
     * What {@code work} says of {@code node}, worked out of every node inside it first: each is
     * {@link #known} when the one holding it is asked.
     *
     * <p>In the order a recursion into the nodes would come back from them. Nothing of the walk is
     * on the stack, so a node as deep as there are is worked out where {@code work} asks for what
     * is known and does not go down for itself.
     *
     * @param inside what a node holds, in the lists it holds it in; none for one worked out by
     *               itself
     */
    public R ofPartsFirst(N node, Function<N, List<List<N>>> inside, Function<N, R> work) {
        R before = known(node);
        if (before != null) {
            return before;
        }
        Deque<N> left = new ArrayDeque<>();
        left.push(node);
        while (!left.isEmpty()) {
            N next = left.peek();
            if (known(next) != null) {
                left.pop();
                continue;
            }
            int waiting = left.size();
            // The last first, so that the first is the one worked out next.
            for (List<N> held : inside.apply(next).reversed()) {
                for (N each : held.reversed()) {
                    if (known(each) == null) {
                        left.push(each);
                    }
                }
            }
            if (left.size() == waiting) {
                left.pop();
                keep(next, work.apply(next));
            }
        }
        return known(node);
    }

    /**
     * Each of {@code from} and each node inside one, given to {@code visit} once, in the order they
     * are first met: a node, then what is inside it.
     *
     * @param met    the nodes already met, which are not visited again; kept by identity
     * @param inside what a node holds, in the lists it holds it in; none for one that is not to be
     *               gone down into
     */
    public static <N> void visit(List<N> from, Set<N> met, Function<N, List<List<N>>> inside,
                                 Consumer<N> visit) {
        for (N each : from) {
            if (met.add(each)) {
                visit.accept(each);
                for (List<N> held : inside.apply(each)) {
                    visit(held, met, inside, visit);
                }
            }
        }
    }

    /** What was worked out of {@code node}, or null where it was not asked before: for a walk that
     *  works it out itself and {@linkplain #keep keeps} it, so that nothing of this stands on the
     *  stack for each node inside another. */
    public R known(N node) {
        return worked.get(node);
    }

    /** {@code made}, kept as what is worked out of {@code node}. */
    public R keep(N node, R made) {
        // A node with no answer would be worked out again each time it is asked, which is the
        // cost of every way down to it that this is for.
        worked.put(node, Objects.requireNonNull(made,
                "what is worked out of a node is some answer; one that is none is a value of its"
                        + " own (an Optional)"));
        return made;
    }
}
