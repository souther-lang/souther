package souther.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * {@link Admissions}: a value a host hands over enters as the runtime represents its type — in the
 * runtime's own collections, compared by the language's equality, with nothing the host still holds
 * reaching into it — or is refused.
 */
class AValueAHostHandsOverIsLetInAsTheRuntimeHoldsItsTypeTest {

    private static final Function<Object, Object> A_DECIMAL =
            AValueAHostHandsOverIsLetInAsTheRuntimeHoldsItsTypeTest::aDecimal;
    private static final Function<Object, Object> A_WHOLE_NUMBER =
            AValueAHostHandsOverIsLetInAsTheRuntimeHoldsItsTypeTest::aWholeNumber;
    private static final Function<Object, Object> A_TEXT = Admissions::text;

    private static Object aDecimal(Object value) {
        return Admissions.carrier(BigDecimal.class, value);
    }

    private static Object aWholeNumber(Object value) {
        return Admissions.carrier(Long.class, value);
    }

    @Test
    void aBuilderAddsAKeyOnlyWhereTheLanguageHoldsNoneEqualToIt() {
        PersistentHashMap.Builder<Object, Object> b = new PersistentHashMap.Builder<>();
        assertTrue(b.add(new BigDecimal("1.0"), "first"));
        assertFalse(b.add(new BigDecimal("1.00"), "second"));
        assertTrue(b.add(new BigDecimal("2"), "third"));
        PersistentHashMap<Object, Object> m = b.build();
        assertEquals(2, m.size());
        assertEquals("first", m.get(BigDecimal.ONE));
    }

    @Test
    void twoElementsOfAHostsSetTheLanguageCallsOneAreOneMember() {
        Set<Object> host = new HashSet<>(List.of(new BigDecimal("1.0"), new BigDecimal("1.00")));
        assertEquals(2, host.size());
        Object admitted = Admissions.set(A_DECIMAL, host);
        PersistentHashSet<?> set = assertInstanceOf(PersistentHashSet.class, admitted);
        assertEquals(1, set.size());
        assertTrue(Sets.contains(BigDecimal.ONE, set));
    }

    @Test
    void twoKeysOfAHostsMapTheLanguageCallsOneAreRefusedWhateverTheirValues() {
        Map<Object, Object> host = new LinkedHashMap<>();
        host.put(new BigDecimal("1.0"), "same");
        host.put(new BigDecimal("1.00"), "same");
        assertThrows(ConstraintViolation.class, () -> Admissions.map(A_DECIMAL, A_TEXT, host));

        Map<Object, Object> apart = new LinkedHashMap<>();
        apart.put(new BigDecimal("1.0"), "one");
        apart.put(new BigDecimal("2"), "two");
        Object admitted = Admissions.map(A_DECIMAL, A_TEXT, apart);
        PersistentHashMap<?, ?> map = assertInstanceOf(PersistentHashMap.class, admitted);
        assertEquals(Option.some("one"), Maps.get(map, BigDecimal.ONE));
    }

    @Test
    void whatTheHostDoesToItsListAfterwardsDoesNotReachTheAdmittedOne() {
        List<Object> host = new ArrayList<>(List.of(1L, 2L));
        Object admitted = Admissions.list(A_WHOLE_NUMBER, host);
        host.clear();
        assertInstanceOf(PersistentVector.class, admitted);
        assertEquals(List.of(1L, 2L), admitted);
    }

    @Test
    void aNullIsRefusedWhereverItStands() {
        assertThrows(ConstraintViolation.class, () -> Admissions.carrier(Long.class, null));
        assertThrows(ConstraintViolation.class, () -> Admissions.text(null));
        assertThrows(ConstraintViolation.class, () -> Admissions.list(A_WHOLE_NUMBER, null));
        assertThrows(ConstraintViolation.class,
                () -> Admissions.list(A_WHOLE_NUMBER, Arrays.asList(1L, null)));
        Map<Object, Object> aNullValue = new LinkedHashMap<>();
        aNullValue.put("k", null);
        assertThrows(ConstraintViolation.class, () -> Admissions.map(A_TEXT, A_TEXT, aNullValue));
        assertThrows(ConstraintViolation.class, () -> Admissions.option(A_TEXT, null));
        assertThrows(ConstraintViolation.class,
                () -> Admissions.either(Long.class, A_WHOLE_NUMBER, A_TEXT, null));
    }

    @Test
    void anElementOfAnotherTypeIsRefused() {
        assertThrows(ConstraintViolation.class, () -> Admissions.list(A_WHOLE_NUMBER, List.of("not a number")));
    }

    @Test
    void aTimeHoldingAFractionOfASecondIsRefused() {
        assertEquals(LocalTime.of(1, 2, 3), Admissions.toTheSecond(LocalTime.class, LocalTime.of(1, 2, 3)));
        assertThrows(ConstraintViolation.class,
                () -> Admissions.toTheSecond(LocalTime.class, LocalTime.of(1, 2, 3, 4)));
    }

    @Test
    void aMemberOfAUnionIsLetInByItsOwnPartAndNothingElseIs() {
        assertEquals(3L, Admissions.either(Long.class, A_WHOLE_NUMBER, A_TEXT, 3L));
        assertEquals("x", Admissions.either(Long.class, A_WHOLE_NUMBER, A_TEXT, "x"));
        assertThrows(ConstraintViolation.class, () -> Admissions.either(Long.class, A_WHOLE_NUMBER, A_TEXT, true));
    }

    @Test
    void anOptionsValueIsLetInByThePartItHolds() {
        assertEquals(Option.some(1L), Admissions.option(A_WHOLE_NUMBER, Option.some(1L)));
        assertSame(Option.none(), Admissions.option(A_WHOLE_NUMBER, Option.none()));
        assertThrows(ConstraintViolation.class, () -> Admissions.option(A_WHOLE_NUMBER, Option.some("x")));
    }
}
