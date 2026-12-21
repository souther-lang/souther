package souther.compiler.program;

import org.junit.jupiter.api.Test;
import souther.compiler.Compiler;
import souther.compiler.DefaultStdlib;
import souther.compiler.copied.CopyContract;
import souther.compiler.copied.CopyTarget;
import souther.compiler.meta.ModulePath;
import souther.compiler.meta.ModuleReadback;
import souther.compiler.meta.ReadableModule;
import souther.compiler.meta.Readback;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a checked module copied of other modules' declarations, and what it offers them to copy, is
 * the contract its JVM classes are stamped with (souther#3389).
 *
 * <p>The checker makes the copies before an output sees anything: a constant is folded into what
 * reads it, a helper is inlined where it is called, and a type spreading another module's type in
 * checks that type's clauses where it is constructed. A backend reading the checked program cannot tell any of them apart from what the
 * module wrote itself, so it is handed them. Handed the same contract the classes carry, and not one
 * worked out a second way.
 */
class ACheckedModuleCarriesWhatItsClassesCopiedTest {

    private static final String COPIED = """
            module lib.rules exposing ( threshold, doubled, Amount, Priced )

            let threshold = 100

            let doubled (n: Int) : Int = n * 2

            data Amount = Int
                invariant notNegative = value >= 0

            data Priced = { price: Int }
                invariant priced = price >= 0
            """;

    private static final String COPYING = """
            module app.uses exposing ( Order, judged )
            import lib.rules ( threshold, doubled, Amount, Priced )

            data Order = { ...Priced, count: Int }

            behavior judged : (n: Int) -> Amount
            let judged (n) = Amount(if doubled(n) >= threshold then n else 0)
            """;

    @Test
    void theContractACheckedModuleCarriesIsTheOneItsClassesAreStampedWith() {
        CheckedProgram program = CheckedProgram.of(List.of(COPIED, COPYING));
        ModulePath classes = ModulePath.of(Compiler.compileModules(List.of(COPIED, COPYING)));

        for (String module : List.of("lib.rules", "app.uses")) {
            CopyContract checked = program.module(module).copies();
            ReadableModule stamped = readBack(module, classes);

            assertEquals(stamped.providedCopies(), checked.provides(), module);
            assertEquals(stamped.requiredCopies(), checked.requires(), module);
        }
    }

    @Test
    void aConstantAHelperAndAnotherModulesClausesAreEachACopy() {
        CopyContract copies = CheckedProgram.of(List.of(COPIED, COPYING)).module("app.uses")
                .copies();

        for (Class<?> kind : List.of(CopyTarget.Value.class, CopyTarget.Helper.class,
                CopyTarget.Invariant.class)) {
            assertTrue(copies.requires().keySet().stream().anyMatch(kind::isInstance),
                    kind.getSimpleName() + " among " + copies.requires().keySet());
        }
    }

    private static ReadableModule readBack(String module, ModulePath classes) {
        return assertInstanceOf(ReadableModule.class, assertInstanceOf(Readback.Ready.class,
                ModuleReadback.read(module, classes.declarations(), DefaultStdlib.get().names()))
                .value());
    }
}
