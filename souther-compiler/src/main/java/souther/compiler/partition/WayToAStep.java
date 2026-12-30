package souther.compiler.partition;

import souther.compiler.core.Core;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.ReadingQuestion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The nodes from a tree's root down to one node of it, both included; none where the node is not
 * in the tree.
 *
 * <p>What a run works out before a step, whether the way goes into a function value and which call
 * applies it are questions of one way, and are asked of this. A reader asking several holds one of
 * these, and none of them looks for the node again.
 *
 * <p>Where each node of a tree stands is found for the whole tree at once ({@link Above}): the steps
 * of one tree are asked after one by one, and a tree searched for each of them is gone through as
 * many times as it has steps.
 */
public record WayToAStep(List<Core> nodes) {

    /** The way to a node that is not in the tree. */
    static final WayToAStep NONE = new WayToAStep(List.of());

    public WayToAStep {
        nodes = List.copyOf(nodes);
    }

    /** The way from {@code root} down to {@code node}, which is told apart by which node it is. */
    public static WayToAStep to(Core root, Core node, InputReading read) {
        return root == null ? NONE : read.settled(Above.ASKED, new Above(root)).wayTo(node);
    }

    /** Whether the node is in the tree. */
    public boolean isThere() {
        return !nodes.isEmpty();
    }

    /** The node this is the way to. */
    public Core step() {
        return nodes.getLast();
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

    /** Each node of a tree with the one it is a part of: where the tree holds a node at two places,
     *  the first of them. */
    private static final class Standing {

        private final Core root;
        private final Map<Core, Core> above = new IdentityHashMap<>();

        Standing(Core root) {
            this.root = root;
            place(root);
        }

        private void place(Core node) {
            Core.forEachChild(node, child -> {
                if (child != root && above.putIfAbsent(child, node) == null) {
                    place(child);
                }
            });
        }

        WayToAStep wayTo(Core node) {
            if (node != root && !above.containsKey(node)) {
                return NONE;
            }
            List<Core> up = new ArrayList<>();
            for (Core at = node; at != root; at = above.get(at)) {
                up.add(at);
            }
            up.add(root);
            Collections.reverse(up);
            return new WayToAStep(up);
        }
    }
}
