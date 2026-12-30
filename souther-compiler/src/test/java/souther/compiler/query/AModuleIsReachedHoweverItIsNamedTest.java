package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A module named with no import line is reached by everything that asks which modules are: the
 * loader the rows run on, the reading of the path, and the search for a cycle. Where such a name
 * may be written is {@code AModuleIsNamedWhereverAQualifiedNameIsWrittenTest}'s.
 */
class AModuleIsReachedHoweverItIsNamedTest {

    private static final String BY_THE_MODEL = """
            module of.model exposing ( Id )

            data Id = Int
            """;

    private static final String BY_THE_ROWS = """
            module of.rows exposing ( Id )

            data Id = Int
            """;

    private static final String APP = """
            module app exposing ( Own )

            data Own = Int

            behavior asks : (n: Int) -> Int
            let asks (n) = of.model.Id(n).value

            example asks
                | "row" : (of.rows.Id(1).value) -> 1
            """;

    @Test
    void theRowsRunWithTheClassesOfBoth() {
        ACompiledModel.compiles(Compilation.ofSources(
                List.of(BY_THE_MODEL, BY_THE_ROWS, APP), ModulePath.EMPTY));
    }

    @Test
    void bothAreReadOffThePath() {
        ModulePath path = ModulePath.of(
                Compiler.compileModules(List.of(BY_THE_MODEL, BY_THE_ROWS)));
        Compilation c = ACompiledModel.resolves(Compilation.ofSources(List.of(APP), path));

        assertEquals(Set.of("of.model", "of.rows"),
                c.db().ask(new Front.FromPath()).value().modules().keySet());
    }

    /** A module is the same module with its rows and without, so what its rows name closes none. */
    @Test
    void onlyWhatTheModelNamesClosesACycle() {
        ACompiledModel.refusedWith(List.of("E1501"), Compilation.ofSources(
                List.of(namingTheApp(BY_THE_MODEL), BY_THE_ROWS, APP), ModulePath.EMPTY));
        ACompiledModel.resolves(Compilation.ofSources(
                List.of(BY_THE_MODEL, namingTheApp(BY_THE_ROWS), APP), ModulePath.EMPTY));
    }

    private static String namingTheApp(String module) {
        return module + "data Back = { own: app.Own }\n";
    }
}
