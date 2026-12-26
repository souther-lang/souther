package souther.compiler.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

/**
 * What a use widens is what every use after it is read at. So a chain of functions, each given what
 * the one before it answers, is settled by the reading that meets it, however long it is, and a
 * body is read again only where a use came before the one that widened its function.
 */
class ABodyIsReadAgainOnlyWhereAFunctionWasReadAtLessTest {

    private static final BindingOwner OWNER = new BindingOwner.OfValue("demo", "go");
    private static final ValueName.Local FUNCTION =
            new ValueName.Local("f", new BindingId(OWNER, 0));
    private static final Type LESS = Type.list(Type.NOTHING);
    private static final Type MORE = Type.list(Type.INT);

    private final OneTypeForABinding functions =
            new OneTypeForABinding(DeclarationKinds.NONE, SumCases.NONE);

    @Test
    void aUseAfterTheWidestIsReadAtIt() {
        assertEquals(MORE, use(1, MORE));
        assertEquals(MORE, use(2, LESS));

        assertFalse(functions.anyReadAtLess());
    }

    @Test
    void aUseBeforeTheWidestIsReadAgain() {
        assertEquals(LESS, use(1, LESS));
        assertEquals(MORE, use(2, MORE));
        assertTrue(functions.anyReadAtLess());

        functions.read(false);
        assertEquals(MORE, use(1, LESS));
        assertEquals(MORE, use(2, MORE));
        assertFalse(functions.anyReadAtLess());
    }

    /** What the function is read at where application {@code at} gives it {@code given}. */
    private Type use(int at, Type given) {
        Type read = functions.given(FUNCTION.id(), 0, given);
        functions.applied(FUNCTION, new BindingOwner.OfValue("demo", "use" + at), List.of(read),
                List.of());
        return read;
    }
}
