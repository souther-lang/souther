package souther.compiler.check;

import souther.compiler.types.Type;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Being compared and being ordered are two questions. Being compared descends into what a
 * collection holds, and an ordering does not, because a collection has none of its own whatever it
 * holds.
 */
class TypeCapabilityTest {

    /** Whether the type is compared, which a function anywhere in it is what stops. */
    private static boolean compared(Type type) {
        return !Type.holdsAFunction(type);
    }

    /** Whether the type has an order, which is {@link Ordering#of} having an answer. */
    private static boolean ordered(Type type) {
        return Ordering.of(type, DeclarationAccess.NONE) != null;
    }

    @Test
    void aTupleComparesButDoesNotOrder() {
        Type pair = Type.tuple(List.of(Type.STRING, Type.STRING));
        assertTrue(compared(pair));
        assertFalse(ordered(pair));
    }

    @Test
    void aFunctionAnswersNeither() {
        Type fn = Type.fn(List.of(Type.INT), Type.BOOL);
        assertFalse(compared(fn));
        assertFalse(ordered(fn));
    }

    @Test
    void aCollectionOfFunctionsCannotBeCompared() {
        Type fn = Type.fn(List.of(Type.INT), Type.BOOL);
        assertFalse(compared(Type.list(fn)));
        assertFalse(compared(Type.set(fn)));
        assertFalse(compared(Type.option(fn)));
        assertFalse(compared(Type.map(Type.STRING, fn)));
        assertFalse(compared(Type.tuple(List.of(Type.INT, fn))));
    }

    @Test
    void aListOfOrderedElementsIsNotItselfOrdered() {
        assertFalse(ordered(Type.list(Type.INT)));
        assertTrue(compared(Type.list(Type.INT)));
    }

    @Test
    void theOrderedPrimitivesAreTheFiveThatCarryAnOrder() {
        assertTrue(ordered(Type.INT));
        assertTrue(ordered(Type.STRING));
        assertTrue(ordered(Type.DECIMAL));
        assertTrue(ordered(Type.DATE));
        assertTrue(ordered(Type.DATETIME));
    }

    @Test
    void boolComparesButDoesNotOrder() {
        assertTrue(compared(Type.BOOL));
        assertFalse(ordered(Type.BOOL));
    }
}
