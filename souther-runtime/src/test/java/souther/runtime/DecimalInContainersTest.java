package souther.runtime;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A container decides sameness the way the language does, and keeps the Java contract it owes the
 * interface it implements. A Decimal is the one carrier whose own equality disagrees with the
 * language, and it must not survive being put in one.
 */
class DecimalInContainersTest {

    private static final BigDecimal ONE_SCALED = new BigDecimal("1.0");
    private static final BigDecimal ONE = new BigDecimal("1");

    @Test
    void aSetHoldsOneOfThem() {
        Set<BigDecimal> s = Sets.fromList(List.of(ONE_SCALED, ONE));
        assertEquals(1, s.size());
        assertTrue(Sets.contains(ONE, s));
        assertTrue(Sets.contains(ONE_SCALED, s));
    }

    /** An amount at the floor of the scale range is an amount like any other: its trailing zero
     *  cannot be taken off, and the one form of it is where the floor stops the taking. */
    @Test
    void aSetHoldsAnAmountAtTheFloorOfTheScaleRangeOnce() {
        BigDecimal atTheFloor = new BigDecimal(BigInteger.TEN, Integer.MIN_VALUE);
        BigDecimal oneAbove = new BigDecimal(BigInteger.valueOf(100), Integer.MIN_VALUE + 1);
        Set<BigDecimal> s = Sets.fromList(List.of(atTheFloor, oneAbove));
        assertEquals(1, s.size());
        assertTrue(Sets.contains(oneAbove, s));
        assertEquals(Values.hash(atTheFloor), Values.hash(oneAbove));
    }

    @Test
    void aMapFindsItsValueByEitherScale() {
        PersistentHashMap<BigDecimal, String> m =
                PersistentHashMap.<BigDecimal, String>empty().assoc(ONE_SCALED, "yes");
        assertEquals("yes", m.get(ONE));
        assertTrue(m.containsKey(ONE));
    }

    @Test
    void twoListsOfTheSameAmountsAreOneValue() {
        PersistentVector<BigDecimal> a = PersistentVector.from(List.of(ONE_SCALED));
        PersistentVector<BigDecimal> b = PersistentVector.from(List.of(ONE));
        assertTrue(Values.equal(a, b));
        assertEquals(Values.hash(a), Values.hash(b));
    }

    @Test
    void aListKeepsTheJavaContractItOwesTheListInterface() {
        PersistentVector<BigDecimal> a = PersistentVector.from(List.of(ONE_SCALED));
        List<BigDecimal> jdk = List.of(ONE);
        assertEquals(jdk.equals(a), a.equals(jdk));   // symmetry, whichever way it answers
        assertNotEquals(a, jdk);                      // BigDecimal.equals says no, and both agree
    }

    @Test
    void aSetsEqualityFollowsTheMembershipItIsIndexedBy() {
        // one index, so `contains` is the language's and `equals` and `hashCode` follow it: a set
        // that found an element and hashed as though it had not would be equal to one it hashes apart
        Set<BigDecimal> a = Sets.fromList(List.of(ONE_SCALED));
        Set<BigDecimal> b = Sets.fromList(List.of(ONE));
        assertTrue(a.contains(ONE));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void aMapsEqualityFollowsTheLookupItIsIndexedBy() {
        PersistentHashMap<BigDecimal, String> a =
                PersistentHashMap.<BigDecimal, String>empty().assoc(ONE_SCALED, "v");
        PersistentHashMap<BigDecimal, String> b =
                PersistentHashMap.<BigDecimal, String>empty().assoc(ONE, "v");
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void twoOptionalsOfTheSameAmountAreEqual() {
        Option<BigDecimal> a = new Option.Some<>(ONE_SCALED);
        Option<BigDecimal> b = new Option.Some<>(ONE);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void aListOfAmountsIsFoundInsideASet() {
        Set<List<BigDecimal>> s = Sets.fromList(List.of(
                PersistentVector.from(List.of(ONE_SCALED)),
                PersistentVector.from(List.of(ONE))));
        assertEquals(1, s.size());
    }

    @Test
    void aSetAndAMapAreThemselvesValues() {
        Set<BigDecimal> sa = Sets.fromList(List.of(ONE_SCALED));
        Set<BigDecimal> sb = Sets.fromList(List.of(ONE));
        assertTrue(Values.equal(sa, sb));
        assertEquals(Values.hash(sa), Values.hash(sb));

        PersistentHashMap<String, BigDecimal> ma =
                PersistentHashMap.<String, BigDecimal>empty().assoc("k", ONE_SCALED);
        PersistentHashMap<String, BigDecimal> mb =
                PersistentHashMap.<String, BigDecimal>empty().assoc("k", ONE);
        assertTrue(Values.equal(ma, mb));
        assertEquals(Values.hash(ma), Values.hash(mb));
    }

    @Test
    void aMapKeyedByAnAmountIsItselfAValue() {
        PersistentHashMap<BigDecimal, String> ma =
                PersistentHashMap.<BigDecimal, String>empty().assoc(ONE_SCALED, "v");
        PersistentHashMap<BigDecimal, String> mb =
                PersistentHashMap.<BigDecimal, String>empty().assoc(ONE, "v");
        assertTrue(Values.equal(ma, mb));
        assertEquals(Values.hash(ma), Values.hash(mb));
    }

    /**
     * A probe compares by the language's equality, so the amount is found at either scale. Every
     * set the domain holds is one the runtime built — a set Java hands over is let in as one — so a
     * {@code java.util.Set} reaching a probe came in by a way that skipped that, and is refused
     * rather than answered by Java's index.
     */
    @Test
    void aProbeComparesByTheLanguageAndReadsOnlyASetTheRuntimeBuilt() {
        Set<BigDecimal> owned = Sets.fromList(List.of(ONE_SCALED));
        assertTrue(Sets.contains(ONE, owned));
        assertEquals(0, Sets.remove(ONE, owned).size());

        Set<BigDecimal> foreign = new HashSet<>(List.of(ONE_SCALED));
        assertThrows(IllegalStateException.class, () -> Sets.contains(ONE, foreign));
        Map<BigDecimal, String> foreignMap = new HashMap<>(Map.of(ONE_SCALED, "one"));
        assertThrows(IllegalStateException.class, () -> Maps.get(foreignMap, ONE));
        assertThrows(IllegalStateException.class, () -> Maps.containsKey(foreignMap, ONE));
    }

    /** Comparing two containers is a different question from probing one, and there both sides are
     *  normalized: a foreign set is a value here, not an index being read. */
    @Test
    void comparingAForeignSetStillAnswersTheLanguagesWay() {
        Set<BigDecimal> foreign = new HashSet<>(List.of(ONE_SCALED));
        Set<BigDecimal> owned = Sets.fromList(List.of(ONE));
        assertTrue(Values.equal(foreign, owned));
        assertEquals(Values.hash(foreign), Values.hash(owned));
    }
}
