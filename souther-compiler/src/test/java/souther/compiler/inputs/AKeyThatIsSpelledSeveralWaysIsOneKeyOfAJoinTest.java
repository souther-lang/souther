package souther.compiler.inputs;

import org.junit.jupiter.api.Test;

import souther.compiler.check.Carrier;
import souther.compiler.numeric.Count;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.WhichValue;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two maps hold a value under one key where the language says the keys are one, however each was
 * observed: a decimal key is the amount it stands for, so {@code 1.0} and {@code 1.00} are one key.
 *
 * <p>Whether the keys can be told apart is asked before the join is read, and a join over keys that
 * cannot is not read at all: it is not the sum of no products, which is what two keys taken for
 * different ones would come to.
 */
class AKeyThatIsSpelledSeveralWaysIsOneKeyOfAJoinTest {

    private static final TermOrders ON = new TermOrders(
            new NumericTerm.ValueOf(TermPath.of("x")), new Carrier.Whole(), new Carrier.Whole());

    private static TermOrders.KeyedEntry entry(ObservedValue key, long value) {
        return new TermOrders.KeyedEntry(WhichValue.of(key), new ObservedValue.Integer(value));
    }

    @Test
    void keysTheLanguageWritesOneWayAreJoinedWhereTheyAreEqual() {
        List<TermOrders.KeyedEntry> first = List.of(
                entry(new ObservedValue.Text("a"), 2), entry(new ObservedValue.Text("b"), 5));
        List<TermOrders.KeyedEntry> second = List.of(entry(new ObservedValue.Text("a"), 3));
        assertTrue(ON.canTellTheKeysApart(first, second));
        assertEquals(new NumericTerm.Reading.Number(Count.of(6)), TermReading.joined(ON, first,
                second));
    }

    @Test
    void aKeyObservedInTwoSpellingsOfOneValueIsOneKey() {
        for (List<ObservedValue> spelled : List.<List<ObservedValue>>of(
                List.of(new ObservedValue.Decimal(new BigDecimal("1.0")),
                        new ObservedValue.Decimal(new BigDecimal("1.00"))),
                List.of(new ObservedValue.Temporal("16:00"),
                        new ObservedValue.Temporal("16:00:00")))) {
            assertEquals(new NumericTerm.Reading.Number(Count.of(6)), TermReading.joined(ON,
                    List.of(entry(spelled.get(0), 2)), List.of(entry(spelled.get(1), 3))),
                    spelled::toString);
        }
    }

    /** Whether two sequences holding the same in another order are one key is their type's to say.
     */
    @Test
    void aJoinOverKeysThatAreOneByTheirTypeOnlyIsNotRead() {
        ObservedValue one = new ObservedValue.Integer(1);
        ObservedValue two = new ObservedValue.Integer(2);
        List<TermOrders.KeyedEntry> first =
                List.of(entry(new ObservedValue.Sequence(List.of(one, two)), 2));
        List<TermOrders.KeyedEntry> second =
                List.of(entry(new ObservedValue.Sequence(List.of(two, one)), 3));

        assertFalse(ON.canTellTheKeysApart(first, second));
        assertThrows(IllegalArgumentException.class, () -> TermReading.joined(ON, first, second));
    }
}
