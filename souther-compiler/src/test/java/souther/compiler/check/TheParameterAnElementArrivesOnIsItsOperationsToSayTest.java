package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.KeptCalls;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * One closure handed to two operations over one container is handed the elements on the parameter
 * each of the two hands them on: neither the closure nor the container says which.
 */
class TheParameterAnElementArrivesOnIsItsOperationsToSayTest {

    private static final SourcePos POS = new SourcePos(0, 0);
    private static final BindingOwner OWNER = new BindingOwner.OfValue("example", "f");
    private static final BindingId FIRST = new BindingId(OWNER, 0);
    private static final BindingId SECOND = new BindingId(OWNER, 1);
    private static final Core NUMBER = new Core.Int(0, Type.INT, POS);
    private static final Core LIST = new Core.ListLit(List.of(NUMBER), Type.list(Type.INT), POS);
    private static final Core.Block STEP = new Core.Block(
            List.of(new Core.Binder("a", FIRST), new Core.Binder("b", SECOND)),
            List.of(Type.INT, Type.INT), NUMBER, POS);

    private static final ValueName.Stdlib.Operation FOLD_RIGHT =
            ValueName.Stdlib.operation("List", "foldRight");
    private static final ValueName.Stdlib.Operation MAP_INDEXED =
            ValueName.Stdlib.operation("List", "mapIndexed");

    @Test
    void oneClosureIsHandedTheElementsWhereEachOperationHandsThem() {
        assertEquals(FIRST, handed(FOLD_RIGHT, List.of(STEP, NUMBER, LIST), 2));
        assertEquals(SECOND, handed(MAP_INDEXED, List.of(STEP, LIST), 1));
    }

    @Test
    void anArgumentTheOperationDoesNotWalkHandsItNone() {
        assertNull(handed(FOLD_RIGHT, List.of(STEP, LIST, LIST), 1));
    }

    private static BindingId handed(ValueName.Stdlib.Operation operation, List<Core> args,
                                    int container) {
        return new AnOperationApplied(operation, args).parameterHandedAnElement(
                argument(operation, container), argument(operation, 0), STEP);
    }

    private static DeclaredArgument argument(ValueName.Stdlib.Operation operation, int position) {
        return new DeclaredArgument(KeptCalls.declared(operation), position, Type.INT);
    }
}
