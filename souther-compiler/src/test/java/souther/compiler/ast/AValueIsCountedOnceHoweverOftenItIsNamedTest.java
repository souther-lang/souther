package souther.compiler.ast;

import souther.compiler.diag.SourcePos;
import souther.compiler.types.ReachName;
import souther.compiler.types.SourceReferenceOrigin;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a definition costs with what it names substituted is counted by going once into each value it
 * names, and no further than takes it past the bound.
 *
 * <p>Asked of how often the count asks what a name reaches. Gone into once for each way down to it,
 * a value at the end of a chain is asked for as often as there are ways, which doubles with every
 * link that names the one before it twice.
 */
class AValueIsCountedOnceHoweverOftenItIsNamedTest {

    private static final SourcePos POS = new SourcePos(1, 1);

    private final Map<String, Hir.Expr> bodies = new HashMap<>();
    private int asked;

    private static Hir.Expr one() {
        return new Hir.IntLit(1, POS, null);
    }

    private static Hir.Expr named(int value) {
        return Hir.Var.respelled("v" + value,
                new ReachName.Own(new ValueName.Helper("m", "v" + value)),
                new SourceReferenceOrigin(new WrittenOwner.Body("m", "f"), 0), POS, null);
    }

    private static Hir.Expr pair(Hir.Expr first, Hir.Expr second) {
        return new Hir.Tuple(List.of(first, second), POS, null);
    }

    private StructuralCost.Composed counted(Hir.Expr root, int most) {
        return StructuralCost.composed(root, name -> {
            assertTrue(++asked <= most, "it is to ask no more often than " + most + " times");
            return bodies.get(name.name());
        });
    }

    /** Each asked for where it is named, twice for every link. */
    @Test
    void valuesNamedTwiceByTheOneAfterThemAreCountedOnceEach() {
        int links = StructuralCost.MAX - 1;
        bodies.put("v0", one());
        for (int i = 1; i <= links; i++) {
            bodies.put("v" + i, pair(named(i - 1), named(i - 1)));
        }
        StructuralCost.Composed whole = counted(named(links), 2 * links + 1);
        assertFalse(whole.isPastTheBound());
        assertEquals(StructuralCost.MAX, whole.costs());
    }

    @Test
    void aChainPastTheBoundIsGoneIntoAsFarAsTheBound() {
        int links = 4 * StructuralCost.MAX;
        bodies.put("v0", one());
        for (int i = 1; i <= links; i++) {
            bodies.put("v" + i, pair(named(i - 1), named(i - 1)));
        }
        StructuralCost.Composed whole = counted(named(links), 2 * StructuralCost.MAX);
        assertTrue(whole.isPastTheBound());
        assertEquals("v" + (links - StructuralCost.MAX), whole.past().name());
    }

    /** The name is the one whose substitution goes past from where it stands, though what it
     *  reaches was counted before where there was room for it. */
    @Test
    void whatWasCountedElsewhereIsPastTheBoundWhereThereIsLessRoomForIt() {
        bodies.put("v0", one());
        bodies.put("v1", pair(one(), named(0)));
        Hir.Expr deep = named(1);
        for (int i = 0; i < StructuralCost.MAX - 1; i++) {
            deep = new Hir.Tuple(List.of(deep), POS, null);
        }
        StructuralCost.Composed whole = counted(pair(deep, named(1)), 10);
        assertTrue(whole.isPastTheBound());
        assertEquals("v1", whole.past().name());
    }

    /** One that is nothing but the name of another adds no level, so there is no bound to how many
     *  of them may stand between. */
    @Test
    void namesOfNamesAreFollowedHoweverManyThereAre() {
        int links = 20_000;
        bodies.put("v0", one());
        for (int i = 1; i <= links; i++) {
            bodies.put("v" + i, named(i - 1));
        }
        StructuralCost.Composed whole = counted(named(links), links + 1);
        assertFalse(whole.isPastTheBound());
        assertEquals(1, whole.costs());
    }

    @Test
    void valuesThatReachEachOtherAreCountedToAnEnd() {
        bodies.put("v0", pair(named(1), named(1)));
        bodies.put("v1", pair(named(0), named(0)));
        assertFalse(counted(named(0), 20).isPastTheBound());
    }
}
