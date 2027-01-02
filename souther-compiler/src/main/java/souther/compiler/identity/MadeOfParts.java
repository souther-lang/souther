package souther.compiler.identity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Values made of one another, as what it takes to ask whether two of them are one: what each says
 * apart from its parts, and its parts.
 *
 * <p>Such values are a graph, a part read twice being one part, and two of them may have been made
 * apart. So each two parts are held against each other once for the whole question, whichever way
 * that came out: two found unlike are met again along every other way there is to them, and a pair
 * held the other way round meets them again as well. How deep a value is, is a model's to say, so
 * the walk goes down no call for each part.
 *
 * @param <N> a value
 */
public interface MadeOfParts<N> {

    List<N> parts(N of);

    /** Whether which of the two parts of {@code of} is which says nothing of it. */
    boolean isAPair(N of);

    /** Whether the two are alike but for what their parts are: equal in everything else they say,
     *  and of as many parts. */
    boolean alikeButForTheirParts(N one, N other);

    /** Whether the two are known to be one without being gone into. */
    default boolean knownAlike(N one, N other) {
        return one == other;
    }

    /** Told of every two found to be one. */
    default void foundAlike(N one, N other) {}

    /** Told of every two whose parts are held against each other. */
    default void goneInto() {}

    /** Whether the two are one value. */
    default boolean alike(N one, N other) {
        Map<N, Map<N, Boolean>> found = new IdentityHashMap<>(0);
        Boolean atSight = known(one, other, found);
        if (atSight != null) {
            return atSight;
        }
        Deque<Two<N>> open = new ArrayDeque<>();
        open.push(new Two<>(one, other));
        goneInto();
        while (true) {
            Two<N> last = open.element();
            List<N> mine = parts(last.one);
            List<N> theirs = parts(last.other);
            boolean alike = last.alike == mine.size();
            if (!alike) {
                N a = mine.get(last.alike);
                N b = theirs.get(last.turned ? mine.size() - 1 - last.alike : last.alike);
                Boolean known = known(a, b, found);
                if (known == null) {
                    open.push(new Two<>(a, b));
                    goneInto();
                    continue;
                }
                if (known) {
                    last.alike++;
                    continue;
                }
                if (isAPair(last.one) && !last.turned) {
                    last.turned = true;
                    last.alike = 0;
                    continue;
                }
            }
            if (alike) {
                foundAlike(last.one, last.other);
            }
            open.pop();
            if (open.isEmpty()) {
                return alike;
            }
            found.computeIfAbsent(last.one, _ -> new IdentityHashMap<>(1))
                    .put(last.other, alike);
        }
    }

    /** Whether the two are one as far as that is told without going into either, or null. */
    private Boolean known(N one, N other, Map<N, Map<N, Boolean>> found) {
        if (knownAlike(one, other)) {
            return true;
        }
        return alikeButForTheirParts(one, other)
                ? found.getOrDefault(one, Map.of()).get(other) : Boolean.FALSE;
    }

    /** Two values being held against each other, and how many of their parts were found alike. */
    final class Two<N> {

        private final N one;
        private final N other;
        private int alike;
        /** Whether each part is held against the other's other one. */
        private boolean turned;

        private Two(N one, N other) {
            this.one = one;
            this.other = other;
        }
    }
}
