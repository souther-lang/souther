package souther.compiler.meaning;

import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * The parts of a conjunction or a disjunction, in the order of their spellings with no two spelled
 * alike.
 *
 * <p><b>Parts that several of these have are held once.</b> A condition is put together from
 * conditions, each a statement of its own that a reader keeps: with its parts laid out in each, n
 * conditions each one part more than the one before hold n * n / 2 of them. So the parts are a tree
 * whose shape is settled by which parts there are, and by nothing about how they came together, and
 * each subtree is held once however it was made ({@link SharedPropositions#shared(Node)}). A
 * statement of one part more than another holds the few nodes above that part, and so do the
 * denials of the two and whatever else is said of each part of both.
 *
 * <p>Parts spelled alike are one statement ({@link Proposition#spelling}), so one of them is had and
 * nothing turns on which.
 *
 * <p>The tree is a treap: ordered by spelling, and a part above another by what its spelling hashes
 * to, so the way to a part is as long as the halvings of the parts wherever the hashes fall as if
 * drawn. The spelling of the parts is put together node by node with them, and shared as they are.
 */
public final class PartsInOrder extends AbstractList<Proposition> {

    static final PartsInOrder NONE = new PartsInOrder(null);

    /** The part above every other, or null where there is none. */
    private final Node root;

    private PartsInOrder(Node root) {
        this.root = root;
    }

    /** {@code parts}, in the order of their spellings, each once. */
    static PartsInOrder of(List<Proposition> parts) {
        if (parts instanceof PartsInOrder already) {
            return already;
        }
        Node all = null;
        for (Proposition each : parts) {
            all = union(all, new Node(each, null, null));
        }
        return new PartsInOrder(all);
    }

    /** These and {@code more}. */
    PartsInOrder and(PartsInOrder more) {
        Node all = union(root, more.root);
        return all == root ? this : new PartsInOrder(all);
    }

    /** These and {@code part}. */
    PartsInOrder and(Proposition part) {
        return and(new PartsInOrder(new Node(part, null, null)));
    }

    /** What the parts spell written one after another, a separator between each two. */
    Spelling spelling() {
        return root.spelling;
    }

    @Override
    public int size() {
        return sizeOf(root);
    }

    @Override
    public Proposition get(int index) {
        if (index < 0 || index >= size()) {
            throw new IndexOutOfBoundsException(index);
        }
        Node at = root;
        int left = index;
        while (left != sizeOf(at.before)) {
            if (left < sizeOf(at.before)) {
                at = at.before;
            } else {
                left -= sizeOf(at.before) + 1;
                at = at.after;
            }
        }
        return at.part;
    }

    @Override
    public Iterator<Proposition> iterator() {
        Deque<Node> open = new ArrayDeque<>();
        downTheFront(root, open);
        return new Iterator<>() {
            @Override
            public boolean hasNext() {
                return !open.isEmpty();
            }

            @Override
            public Proposition next() {
                if (open.isEmpty()) {
                    throw new NoSuchElementException();
                }
                Node at = open.pop();
                downTheFront(at.after, open);
                return at.part;
            }
        };
    }

    private static void downTheFront(Node from, Deque<Node> open) {
        for (Node at = from; at != null; at = at.before) {
            open.push(at);
        }
    }

    private static int sizeOf(Node node) {
        return node == null ? 0 : node.size;
    }

    /** One part, the ones that come before it below it on one side and the ones after it on the
     *  other. */
    static final class Node {

        private final Proposition part;
        private final Node before;
        private final Node after;
        private final int size;
        private final Spelling spelling;

        private Node(Proposition part, Node before, Node after) {
            this.part = part;
            this.before = before;
            this.after = after;
            this.size = sizeOf(before) + 1 + sizeOf(after);
            Spelling to = before == null ? part.spelling()
                    : Spelling.of(before.spelling, Spelling.SEPARATOR, part.spelling());
            this.spelling = after == null ? to
                    : Spelling.of(to, Spelling.SEPARATOR, after.spelling);
        }

        /** Whether {@code other} is a node of the same parts. Two of the same parts are of one
         *  shape, and what is below each is held once already where it is more than one part. */
        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof Node that && size == that.size
                    && spelling.hashCode() == that.spelling.hashCode()
                    && part.equals(that.part)
                    && below(before, that.before) && below(after, that.after));
        }

        private static boolean below(Node mine, Node theirs) {
            return mine == theirs || (mine != null && theirs != null
                    && mine.size == 1 && theirs.size == 1 && mine.part.equals(theirs.part));
        }

        @Override
        public int hashCode() {
            return spelling.hashCode();
        }

        /** Whether {@code part} stands above {@code other} wherever both are. */
        private static boolean isAbove(Proposition part, Proposition other) {
            Spelling mine = part.spelling();
            Spelling theirs = other.spelling();
            if (mine.hashCode() != theirs.hashCode()) {
                return scattered(mine.hashCode()) > scattered(theirs.hashCode());
            }
            // Texts of one hash are easily written, and put above one another in their order they
            // would be a list. Hashed another way they fall as any others do.
            int inOrder = mine.compareTo(theirs);
            int apart = inOrder == 0 ? 0 : Integer.compare(hashedAgain(theirs), hashedAgain(mine));
            return apart != 0 ? apart < 0 : inOrder < 0;
        }

        private static int hashedAgain(Spelling text) {
            return scattered(text.toString().chars().reduce(0, (hash, each) ->
                    hash * 1_000_003 + each));
        }

        /** {@code hash} with every bit of it turned on by every other, so that spellings that
         *  differ in their last letter alone do not stand above one another in their order. */
        private static int scattered(int hash) {
            int mixed = (hash ^ (hash >>> 16)) * 0x85ebca6b;
            mixed = (mixed ^ (mixed >>> 13)) * 0xc2b2ae35;
            return mixed ^ (mixed >>> 16);
        }
    }

    /** {@code of} with {@code before} and {@code after} below it. */
    private static Node over(Node of, Node before, Node after) {
        if (before == of.before && after == of.after) {
            return of;
        }
        Node made = new Node(of.part, before, after);
        return made.size == 1 ? made : SharedPropositions.shared(made);
    }

    private static Node union(Node one, Node other) {
        if (one == null || one == other) {
            return other;
        }
        if (other == null) {
            return one;
        }
        boolean above = Node.isAbove(one.part, other.part);
        Node top = above ? one : other;
        Apart rest = apart(above ? other : one, top.part.spelling());
        return over(top, union(top.before, rest.before()), union(top.after, rest.after()));
    }

    /** The parts spelled before a spelling and the ones spelled after it. */
    private record Apart(Node before, Node after) {}

    private static Apart apart(Node node, Spelling at) {
        if (node == null) {
            return new Apart(null, null);
        }
        int against = at.compareTo(node.part.spelling());
        if (against == 0) {
            return new Apart(node.before, node.after);
        }
        if (against < 0) {
            Apart below = apart(node.before, at);
            return new Apart(below.before(), over(node, below.after(), node.after));
        }
        Apart below = apart(node.after, at);
        return new Apart(over(node, node.before, below.before()), below.after());
    }
}
