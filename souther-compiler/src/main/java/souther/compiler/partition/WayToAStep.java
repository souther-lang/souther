package souther.compiler.partition;

import souther.compiler.core.Core;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.ReadingQuestion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * One way from a tree's root down to one node of it, both included; none where the node is not in
 * the tree.
 *
 * <p>What a run works out before a step, whether the way goes into a function value and which call
 * applies it are questions of one way, and are asked of this. A reader asking several holds one of
 * these, and none of them looks for the node again.
 *
 * <p>A node held in two places has a way to it for each, and this is the first. What is so of a
 * node by whichever way it is come to, as whether a run evaluates it is, is no question of one way:
 * it is asked of everything the node is in ({@link #over}).
 *
 * <p>Where each node of a tree stands is found for the whole tree at once ({@link Above}): the steps
 * of one tree are asked after one by one, and a tree searched for each of them is gone through as
 * many times as it has steps. Each way is the one to the node above it and one step more, so the
 * ways to all of them are as many steps as the tree has, and one is written out where its nodes are
 * asked for.
 */
public final class WayToAStep {

    /** The way to a node that is not in the tree. */
    static final WayToAStep NONE = new WayToAStep(null, null);

    /** The way to the node this step is a part of; null at the root. */
    private final WayToAStep above;
    private final Core step;

    private WayToAStep(WayToAStep above, Core step) {
        this.above = above;
        this.step = step;
    }

    /** The way from {@code root} down to {@code node}, which is told apart by which node it is. */
    public static WayToAStep to(Core root, Core node, InputReading read) {
        return root == null ? NONE : standing(root, read).ways.getOrDefault(node, NONE);
    }

    /**
     * Every node of the tree under {@code root} that {@code node} is in by some way, with
     * {@code node} itself, told apart by identity; none where it is not in the tree.
     */
    public static Set<Core> over(Core root, Core node, InputReading read) {
        return standing(root, read).over(node);
    }

    private static Standing standing(Core root, InputReading read) {
        return read.settled(Above.ASKED, new Above(root));
    }

    /** Whether the node is in the tree. */
    public boolean isThere() {
        return step != null;
    }

    /** The node this is the way to. */
    public Core step() {
        return step;
    }

    /** The nodes on the way, from the root down, each a part of the one before it. */
    public List<Core> nodes() {
        List<Core> up = new ArrayList<>();
        for (WayToAStep at = this; at != null && at.isThere(); at = at.above) {
            up.add(at.step);
        }
        return Collections.unmodifiableList(up.reversed());
    }

    /** The first node on the way, the root; asked of a way to a node that is there. */
    public Core root() {
        WayToAStep at = this;
        while (at.above != null) {
            at = at.above;
        }
        return at.step;
    }

    /** Whether the node this is the way to is under one that {@code each} holds of, the node
     *  itself being no such one. */
    public boolean isUnderAny(Predicate<Core> each) {
        for (WayToAStep at = above; at != null; at = at.above) {
            if (each.test(at.step)) {
                return true;
            }
        }
        return false;
    }

    /** Where every node under {@code root} stands, by which node {@code root} is. */
    private record Above(Core root) {

        static final ReadingQuestion<Above, Standing> ASKED =
                new ReadingQuestion<>((asked, _) -> new Standing(asked.root()));

        @Override
        public boolean equals(Object other) {
            return other instanceof Above that && root == that.root;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(root);
        }
    }

    /** Each node of a tree with the first way to it, and with every node it is a part of. */
    private static final class Standing {

        private final Map<Core, WayToAStep> ways = new IdentityHashMap<>();
        private final Map<Core, List<Core>> holding = new IdentityHashMap<>();

        Standing(Core root) {
            WayToAStep start = new WayToAStep(null, root);
            ways.put(root, start);
            place(start);
        }

        private void place(WayToAStep way) {
            Core.forEachChild(way.step, child -> {
                holding.computeIfAbsent(child, _ -> new ArrayList<>(1)).add(way.step);
                if (!ways.containsKey(child)) {
                    WayToAStep further = new WayToAStep(way, child);
                    ways.put(child, further);
                    place(further);
                }
            });
        }

        Set<Core> over(Core node) {
            Set<Core> out = Collections.newSetFromMap(new IdentityHashMap<>());
            Deque<Core> left = new ArrayDeque<>();
            if (ways.containsKey(node)) {
                left.push(node);
            }
            while (!left.isEmpty()) {
                Core next = left.pop();
                if (out.add(next)) {
                    holding.getOrDefault(next, List.of()).forEach(left::push);
                }
            }
            return Collections.unmodifiableSet(out);
        }
    }
}
