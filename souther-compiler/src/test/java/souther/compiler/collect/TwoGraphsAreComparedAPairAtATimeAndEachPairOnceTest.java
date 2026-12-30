package souther.compiler.collect;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two graphs made apart are compared by the pairs of nodes at the same place, each once whatever
 * the ways to it, and are alike where every pair says the same and holds the same shape.
 */
class TwoGraphsAreComparedAPairAtATimeAndEachPairOnceTest {

    /** A node told apart by identity, which says {@code says} and holds others in lists. */
    private static final class Node {
        private final String says;
        private final List<List<Node>> inside;

        private Node(String says, List<List<Node>> inside) {
            this.says = says;
            this.inside = inside;
        }
    }

    private static Node leaf(String says) {
        return new Node(says, List.of());
    }

    /** Three nodes, each above the last holding the one below it twice. */
    private static Node shared(String innermost) {
        Node leaf = leaf(innermost);
        Node middle = new Node("middle", List.of(List.of(leaf), List.of(leaf)));
        return new Node("top", List.of(List.of(middle), List.of(middle)));
    }

    private static boolean alike(Node one, Node other) {
        return EachPairOnce.alike(one, other, node -> node.inside,
                (mine, theirs) -> mine.says.equals(theirs.says));
    }

    @Test
    void aPairComeToByFourWaysIsComparedOnce() {
        int[] compared = {0};

        assertTrue(EachPairOnce.alike(shared("a"), shared("a"), node -> node.inside,
                (mine, theirs) -> {
                    compared[0]++;
                    return mine.says.equals(theirs.says);
                }));

        assertEquals(3, compared[0], "one for each node of the one beside its like in the other");
    }

    @Test
    void aDifferenceInsideIsADifference() {
        assertFalse(alike(shared("a"), shared("b")));
    }

    /** Sharing is how a graph is kept and not what it says. */
    @Test
    void aNodeHeldTwiceIsLikeTwoNodesSayingTheSame() {
        Node leaf = leaf("a");
        assertTrue(alike(new Node("n", List.of(List.of(leaf, leaf))),
                new Node("n", List.of(List.of(leaf("a"), leaf("a"))))));
    }

    /** The one node beside two that differ is two pairs. */
    @Test
    void aNodeMetBesideAnotherIsComparedAgain() {
        Node leaf = leaf("a");
        assertFalse(alike(new Node("n", List.of(List.of(leaf, leaf))),
                new Node("n", List.of(List.of(leaf("b"), leaf("a"))))));
        assertFalse(alike(new Node("n", List.of(List.of(leaf, leaf))),
                new Node("n", List.of(List.of(leaf("a"), leaf("b"))))));
    }

    /** Two in one list are not one in each of two. */
    @Test
    void whichListANodeIsHeldInIsPartOfTheShape() {
        Node leaf = leaf("a");
        assertFalse(alike(new Node("n", List.of(List.of(leaf, leaf), List.of())),
                new Node("n", List.of(List.of(leaf), List.of(leaf)))));
        assertFalse(alike(new Node("n", List.of(List.of(leaf))),
                new Node("n", List.of(List.of(leaf), List.of()))));
    }
}
