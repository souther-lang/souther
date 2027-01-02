package souther.compiler.observe;

import org.junit.jupiter.api.Test;

import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two sequences holding the same in another order are one value as sets and two as lists, so which
 * value a sequence is, is told where its declaration is known, and wherever inside another value
 * it stands.
 */
class WhichValueASequenceIsTurnsOnWhatItIsDeclaredAsTest {

    private static final Type INT = Type.Prim.named("Int");

    private static final TypeSymbol BOX = TypeSymbols.declared(new TypeKey("probe", "Box"));

    private static final ObservedValue ONE_THEN_TWO = sequence(1, 2);

    private static final ObservedValue TWO_THEN_ONE = sequence(2, 1);

    private static ObservedValue sequence(long... elements) {
        return new ObservedValue.Sequence(Arrays.stream(elements)
                .<ObservedValue>mapToObj(ObservedValue.Integer::new).toList());
    }

    private static WhichValue at(Type declared, ObservedValue value) {
        return WhichValue.of(value, Position.at(declared), ValueTypes.over(_ -> Map.of()));
    }

    private static WhichValue inABox(Type declared, ObservedValue value) {
        return WhichValue.of(new ObservedValue.Constructed(BOX, Map.of("held", value)),
                Position.UNREAD, ValueTypes.over(_ -> Map.of("held", declared)));
    }

    @Test
    void asSetsTheTwoAreOneValue() {
        assertEquals(at(Type.set(INT), ONE_THEN_TWO), at(Type.set(INT), TWO_THEN_ONE));
        assertEquals(inABox(Type.set(INT), ONE_THEN_TWO), inABox(Type.set(INT), TWO_THEN_ONE));
        assertTrue(at(Type.set(INT), ONE_THEN_TWO).isTold());
    }

    @Test
    void asListsTheyAreTwo() {
        assertNotEquals(at(Type.list(INT), ONE_THEN_TWO).perhaps(),
                at(Type.list(INT), TWO_THEN_ONE).perhaps());
        assertNotEquals(inABox(Type.list(INT), ONE_THEN_TWO).perhaps(),
                inABox(Type.list(INT), TWO_THEN_ONE).perhaps());
        assertTrue(at(Type.list(INT), ONE_THEN_TWO).isTold());
    }

    @Test
    void undeclaredItIsToldByNeither() {
        WhichValue one = WhichValue.of(ONE_THEN_TWO);
        WhichValue other = WhichValue.of(TWO_THEN_ONE);
        assertNotEquals(one.surely(), other.surely());
        assertEquals(one.perhaps(), other.perhaps());
        assertFalse(one.isTold());
    }
}
