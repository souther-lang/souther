package souther.compiler.check;

import souther.compiler.DefaultStdlib;
import souther.compiler.stdlib.Stdlib;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Where a library signature's type variables come from. Read before deciding where a helper's own
 * variables have to be minted.
 *
 * <p>A signature is resolved once, when the library is loaded, and every reader is handed that one
 * value: two unrelated declarations spell their variables the same. What makes the variables of one
 * application its own is {@link SignatureApplication}, which each reader applies a signature by.
 */
class ASignatureIsNotInstantiatedPerUseTest {


    /** Two library functions that both wrote {@code 'a} hand back one name for two unrelated
     * elements — which is what a helper's own minting has to separate. */
    @Test
    void twoLibrarySignaturesSpellTheirVariableTheSame() {
        Type fromList = DefaultStdlib.get()
                .entry(ValueName.Stdlib.operation("List", "length")).signature().params().get(0);
        Type fromSet = DefaultStdlib.get()
                .entry(ValueName.Stdlib.operation("Set", "size")).signature().params().get(0);
        assertEquals(Type.list(Type.var("'a")), fromList);
        assertEquals(Type.set(Type.var("'a")), fromSet);
    }

    /**
     * A variable the position already settled is solved to what the position said, so a name that
     * came in from the expected type is carried out rather than replaced. This is the path a second
     * parameter takes when the first one is already in force: {@code List.get}'s result is asked for
     * {@code Option<$0>}, and its parameter comes back as {@code List<$0>}.
     */
    @Test
    void aVariableTheExpectedTypeSettledComesBackAsThatType() {
        Stdlib.Signature get = DefaultStdlib.get()
                .entry(ValueName.Stdlib.operation("List", "get")).signature();
        SignatureApplication applied = SignatureApplication.ofDeclaration(
                ValueName.Stdlib.operation("List", "get"),
                new Type.FnOf(get.params(), get.result()), null,
                EnclosingSums.none(DeclarationKinds.NONE, SumCases.NONE));
        applied.expect(Type.option(Type.var("$0")));
        assertEquals(Type.list(Type.var("$0")), applied.takes().get(1));
    }
}
