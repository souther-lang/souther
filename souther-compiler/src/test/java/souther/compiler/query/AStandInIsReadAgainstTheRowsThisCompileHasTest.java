package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What a stand-in is read against is the rows this compile has of the behavior it is for. A module
 * read off the path has none here, and standing in for a behavior of one leaves every other
 * stand-in read as it would be without it.
 */
class AStandInIsReadAgainstTheRowsThisCompileHasTest {

    /** Declares a behavior, and records a row of it that no stand-in below agrees with. */
    private static final String LIB = """
            module lib exposing ( remote )

            behavior remote : (n: Int) -> Int

            example remote
                | "recorded" : (1) -> 9
            """;

    private static final String BESIDE = """
            module beside exposing ( near, Held )

            data Held = { n: Int }

            behavior near : (held: Held) -> Int

            example near
                | "recorded" : (Held { n = 1 }) -> 9
            """;

    /** Stands in for the behavior of {@code lib}, and for its own against a row of its own. */
    private static final String APP = """
            module app

            import lib ( remote )

            behavior local : (n: Int) -> Int

            behavior compute : (n: Int) -> Int
                depends on remote, local
            let compute (n, remote, local) = remote(n) + local(n)

            fake remote
                | _ -> 1

            fake local
                | _ -> 2

            example local
                | "recorded" : (1) -> 3

            example compute
                | "sum" : (1) -> 3
            """;

    private static final ModulePath LIB_BUILT = ModulePath.of(Compiler.compile(LIB));

    private static Compilation compiled(ModulePath path, String... sources) {
        return ACompiledModel.compiles(Compilation.ofSources(List.of(sources), path));
    }

    private static long disagreements(Compilation c) {
        return c.warnings().stream()
                .filter(each -> each.diagnostic().code().equals("E1919")).count();
    }

    @Test
    void aModuleReadOffThePathIsReadAgainstNothingAndTakesNothingWithIt() {
        assertEquals(2, disagreements(compiled(ModulePath.EMPTY, LIB, APP)),
                "the row of each module is here");
        assertEquals(1, disagreements(compiled(LIB_BUILT, APP)),
                "the row of `lib` is not here, and the module's own is");
    }

    @Test
    void norDoesItTakeTheRowsOfAnotherModuleCompiledBesideIt() {
        String app = APP.replace("import lib ( remote )", """
                import lib ( remote )
                import beside ( near, Held )""")
                + """

                behavior asks : (held: Held) -> Int
                    depends on near
                let asks (held, near) = near(held)

                example asks
                    | "supplied" : (Held { n = 1 }) -> 4

                fake near
                    | _ -> 4
                """;

        assertEquals(2, disagreements(compiled(LIB_BUILT, BESIDE, app)));
    }

    @Test
    void aStandInThatNamesItsModuleWithNoImportLine() {
        assertEquals(1, disagreements(compiled(ModulePath.EMPTY, BESIDE, """
                module app

                behavior asks : (n: Int) -> Int
                let asks (n) = n

                fake beside.near
                    | _ -> 4
                """)));
    }

    @Test
    void theRowsOfAModuleAreEvaluatedOnlyByTheCompileThatMakesIt() {
        Compilation c = compiled(LIB_BUILT, APP);

        assertNotNull(ExampleExecutions.of(c.db(), "app"));
        assertNull(ExampleExecutions.of(c.db(), "lib"));
    }
}
