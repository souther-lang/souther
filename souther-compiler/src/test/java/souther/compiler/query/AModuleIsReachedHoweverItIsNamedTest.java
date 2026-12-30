package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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

    /**
     * What a chain of names is resolved to and which module it is taken to name are one answer.
     * Each module here that imports {@code reads} would close a cycle if a chain were taken to name
     * it, and each chain is one that spells it: the {@code outer} that publishes an
     * {@code inner}, beside a module {@code outer.inner}; the {@code thing} that has no
     * {@code size}; and the {@code held} a record of another module has as its field.
     */
    @Test
    void aModuleAChainOnlySpellsIsNoneItReaches() {
        ACompiledModel.compiles(Compilation.ofSources(List.of("""
                module reads

                import shared ( Base )

                data Thing = { size: Int }

                data Box = { ...Base }
                    invariant held.size > 0

                let thing = Thing { size = 1 }

                behavior asks : (n: Int) -> Int
                let asks (n) = outer.inner.Id(n).value + thing.size

                example asks
                    | "row" : (1) -> 2
                """, """
                module shared exposing ( Base, Held )

                data Held = { size: Int }
                data Base = { ...Holds }
                data Holds = { held: Held }
                """, """
                module outer.inner exposing ( Id )

                data Id = Int
                """, """
                module outer exposing ( inner )

                import reads

                let inner = 1
                """, """
                module thing exposing ( Other )

                import reads

                data Other = Int
                """, """
                module held exposing ( size )

                import reads

                let size = 1
                """), ModulePath.EMPTY));
    }

    /** Nor is it read, so what it needs and has not got is nothing to tell this module of. */
    @Test
    void aModuleAChainOnlySpellsIsNotReadOffThePath() {
        ModulePath path = ModulePath.of(Compiler.compileModules(List.of("""
                module thing exposing ( Other )

                data Other = { gone: gone.Gone }
                """, """
                module gone exposing ( Gone )

                data Gone = Int
                """)).entrySet().stream()
                .filter(each -> each.getKey().startsWith("thing"))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        Compilation c = ACompiledModel.resolves(Compilation.ofSources(List.of("""
                module app

                data Thing = { size: Int }

                let thing = Thing { size = 1 }

                let read = thing.size
                """), path));

        assertEquals(Set.of(), c.db().ask(new Front.FromPath()).value().modules().keySet());
    }

    private static String namingTheApp(String module) {
        return module + "data Back = { own: app.Own }\n";
    }
}
