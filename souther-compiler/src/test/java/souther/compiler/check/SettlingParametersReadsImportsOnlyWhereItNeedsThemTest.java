package souther.compiler.check;

import souther.compiler.ACompiledModel;
import souther.compiler.DefaultStdlib;
import souther.compiler.ast.Hir;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;
import souther.compiler.query.Names;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Settling the parameters a module leaves unwritten reads what its imports publish only where a
 * parameter is unwritten and a body names one of them. Read anywhere else, an edit to a published
 * body would settle again a module whose answer cannot turn on it.
 */
class SettlingParametersReadsImportsOnlyWhereItNeedsThemTest {

    private static final Compilation MODEL = ACompiledModel.checks(Compilation.ofSources(List.of("""
            module signs exposing ( positive )

            let positive (n: Int): Bool = n > 0
            """, """
            module written

            import signs ( positive )

            let use (n: Int) = positive(n)
            """, """
            module apart

            let use (n) = n > 0
            """), ModulePath.EMPTY));

    @Test
    void notWhereEveryParameterIsWritten() {
        Hir.Module module = resolved("written");

        assertSame(module, settledWithoutImports(module));
    }

    @Test
    void notWhereNoBodyNamesAnImport() {
        Hir.Module module = resolved("apart");

        assertNotSame(module, settledWithoutImports(module), "the parameter is settled");
    }

    private static Hir.Module resolved(String module) {
        return MODEL.db().ask(new Names.Resolved(module)).value();
    }

    private static Hir.Module settledWithoutImports(Hir.Module module) {
        ResolvedSymbols symbols = TypeChecker.symbols(module, DefaultStdlib.get());
        return HelperParams.settle(module, symbols,
                DeclarationAccess.asWritten(symbols,
                        PublishedDeclarations.THE_ONE_THAT_MAKES_THEM,
                        ScopedDeclarations.kindsOf(symbols)),
                Map.of(), policy -> {
                    throw new AssertionError("read what the imports publish under " + policy);
                });
    }
}
