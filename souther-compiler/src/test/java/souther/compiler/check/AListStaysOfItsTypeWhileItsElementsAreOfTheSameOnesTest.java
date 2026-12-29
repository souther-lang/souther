package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.Type;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the elements of a list join at is decided by which types they are of, and not by how many are
 * of each. So where one of them comes to another type the list is of the type it was as long as some
 * element is of the type that one left, and some element was of the one it came to already.
 */
class AListStaysOfItsTypeWhileItsElementsAreOfTheSameOnesTest {

    private static final Type FUNCTION = Type.fn(List.of(Type.INT), Type.INT);

    /** A list of elements of {@code types}, each a part inside it. What they joined at is none of
     *  them, so that nothing is said of an element that came to that. */
    private static PartOfABody listOf(Type... types) {
        List<Hir.Expr> elements = IntStream.range(0, types.length)
                .<Hir.Expr>mapToObj(i -> new Hir.IntLit(i, null, null)).toList();
        PartOfABody list = new PartOfABody(new Hir.ListLit(elements, null, null, null), false, null);
        list.begins(null, null, null);
        for (int i = 0; i < types.length; i++) {
            PartOfABody element = new PartOfABody(elements.get(i), false, list);
            element.comesTo(null, types[i]);
            list.holds(element);
        }
        list.comesTo(null, Type.list(Type.BOOL));
        list.countsWhatItHandsOn();
        return list;
    }

    private static boolean stays(PartOfABody list, Type was, Type now) {
        return list.staysAsItIs(was, now, 1, null, null);
    }

    @Test
    void itStaysUntilTheLastElementOfATypeLeavesIt() {
        PartOfABody list = listOf(Type.INT, Type.INT, Type.INT, Type.STRING);
        assertTrue(stays(list, Type.INT, Type.STRING));
        assertTrue(stays(list, Type.INT, Type.STRING));
        assertFalse(stays(list, Type.INT, Type.STRING));
    }

    @Test
    void aTypeThatNoElementWasOfIsAnother() {
        PartOfABody list = listOf(Type.INT, Type.INT, Type.STRING);
        assertFalse(stays(list, Type.INT, Type.DECIMAL));
    }

    @Test
    void nothingIsSaidOfFunctionsWhichJoinByWhatIsWrittenAroundThem() {
        PartOfABody list = listOf(Type.INT, Type.INT, FUNCTION);
        assertFalse(stays(list, Type.INT, FUNCTION));
    }
}
