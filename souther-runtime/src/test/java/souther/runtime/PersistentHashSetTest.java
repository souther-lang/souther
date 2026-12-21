package souther.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** {@link PersistentHashSet} against a {@link HashSet} oracle. */
class PersistentHashSetTest {

    @Test
    void withWithoutContainsMatchOracleRandomized() {
        Random rnd = new Random(9);
        for (int trial = 0; trial < 40; trial++) {
            Set<Integer> oracle = new HashSet<>();
            PersistentHashSet<Integer> phs = PersistentHashSet.empty();
            for (int op = 0; op < 300; op++) {
                int v = rnd.nextInt(60);
                if (rnd.nextInt(3) == 0) {
                    oracle.remove(v);
                    phs = phs.without(v);
                } else {
                    oracle.add(v);
                    phs = phs.with(v);
                }
                assertEquals(oracle.size(), phs.size());
            }
            for (int v = 0; v < 60; v++) {
                assertEquals(oracle.contains(v), phs.contains(v));
            }
            assertEquals(oracle, phs);
            assertEquals(phs, oracle);
            assertEquals(oracle.hashCode(), phs.hashCode());
        }
    }

    @Test
    void fromDedupsAndSharesPersistent() {
        PersistentHashSet<Integer> s = PersistentHashSet.from(List.of(1, 2, 2, 3, 3, 3));
        assertEquals(Set.of(1, 2, 3), s);
        assertEquals(3, s.size());
        assertTrue(PersistentHashSet.from(s) == s);
        assertTrue(PersistentHashSet.from(List.of()) == PersistentHashSet.EMPTY);
    }

    @Test
    void isImmutable() {
        PersistentHashSet<Integer> s = PersistentHashSet.from(List.of(1, 2, 3));
        assertThrows(UnsupportedOperationException.class, () -> s.add(4));
        assertThrows(UnsupportedOperationException.class, () -> s.remove(1));
    }

    @Test
    void emptyQueries() {
        PersistentHashSet<Integer> e = PersistentHashSet.empty();
        assertEquals(0, e.size());
        assertTrue(e.isEmpty());
        assertFalse(e.contains(1));
        assertFalse(e.iterator().hasNext());
    }

    /** Every operation that produces a fresh set now goes through the backing map's bulk builder,
     *  which fills nodes in place. Each must still agree with the same set built element by element,
     *  down to the deterministic iteration order. */
    @Test
    void bulkBuiltSetsAgreeWithElementWiseOnes() {
        Random rnd = new Random(11);
        for (int n : new int[] {0, 1, 31, 32, 33, 1025, 5000}) {
            Set<Integer> oracle = new LinkedHashSet<>();
            for (int i = 0; i < n; i++) {
                oracle.add(rnd.nextInt(n * 2 + 1));
            }
            PersistentHashSet<Integer> elementWise = PersistentHashSet.empty();
            for (Integer e : oracle) {
                elementWise = elementWise.with(e);
            }
            PersistentHashSet<Integer> bulk = PersistentHashSet.from(oracle);
            assertEquals(oracle.size(), bulk.size(), "size at n=" + n);
            assertEquals(elementWise, bulk, "contents at n=" + n);
            assertEquals(List.copyOf(elementWise), List.copyOf(bulk), "order at n=" + n);
        }
    }

    /** The set algebra builds its result in one pass now; it has to answer what the JDK's own set
     *  operations do. */
    @Test
    void unionIntersectDifferenceMatchTheJdk() {
        Random rnd = new Random(13);
        for (int trial = 0; trial < 30; trial++) {
            Set<Integer> a = new LinkedHashSet<>();
            Set<Integer> b = new LinkedHashSet<>();
            for (int i = 0; i < 200; i++) {
                a.add(rnd.nextInt(300));
                b.add(rnd.nextInt(300));
            }
            Set<Integer> expectedUnion = new HashSet<>(a);
            expectedUnion.addAll(b);
            Set<Integer> expectedIntersect = new HashSet<>(a);
            expectedIntersect.retainAll(b);
            Set<Integer> expectedDifference = new HashSet<>(a);
            expectedDifference.removeAll(b);

            // The operations are asked of sets the runtime built, which is every set the domain
            // holds; the JDK's sets are only the answer they are held to.
            Set<Integer> ours = PersistentHashSet.from(a);
            Set<Integer> theirs = PersistentHashSet.from(b);
            assertEquals(expectedUnion, PersistentHashSet.union(ours, theirs));
            assertEquals(expectedIntersect, PersistentHashSet.intersect(ours, theirs));
            assertEquals(expectedDifference, PersistentHashSet.difference(ours, theirs));
        }
        assertEquals(PersistentHashSet.EMPTY, PersistentHashSet.intersect(
                PersistentHashSet.from(Set.of(1)), PersistentHashSet.from(Set.of(2))));
        assertEquals(PersistentHashSet.EMPTY, PersistentHashSet.difference(
                PersistentHashSet.from(Set.of(1)), PersistentHashSet.from(Set.of(1))));
        assertEquals(Set.of(1), PersistentHashSet.union(
                PersistentHashSet.from(Set.of(1)), PersistentHashSet.from(Set.<Integer>of())));
    }

    /** A bulk-built set must be an ordinary persistent one afterwards: adding to it may not disturb
     *  what it was built as. */
    @Test
    void aBulkBuiltSetIsPersistentAfterwards() {
        Set<Integer> seed = new LinkedHashSet<>();
        for (int i = 0; i < 500; i++) {
            seed.add(i);
        }
        PersistentHashSet<Integer> built = PersistentHashSet.from(seed);
        PersistentHashSet<Integer> more = built.with(1000);
        PersistentHashSet<Integer> fewer = built.without(3);

        assertEquals(500, built.size(), "the built set changed");
        assertTrue(built.contains(3));
        assertFalse(built.contains(1000));
        assertEquals(501, more.size());
        assertEquals(499, fewer.size());
        for (int i = 0; i < 500; i++) {
            assertTrue(built.contains(i), "built lost " + i);
        }
    }
}
