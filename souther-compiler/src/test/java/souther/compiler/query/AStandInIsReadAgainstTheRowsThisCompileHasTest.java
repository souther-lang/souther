package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What a stand-in is read against is the rows this compile has of the behavior it is for. A module
 * read off the path has none here, and standing in for a behavior of one leaves every other
 * stand-in read as it would be without it.
 */
class AStandInIsReadAgainstTheRowsThisCompileHasTest {

    private static final String ON_THE_PATH = """
            module lib exposing ( remote )

            behavior remote : (n: Int) -> Int
            """;

    private static final String BESIDE = """
            module beside exposing ( near, Held )

            data Held = Int

            behavior near : (held: Held) -> Int

            example near
                | "recorded" : (Held(1)) -> 9
            """;

    /** Stands in for a behavior of each, and for its own. A row disagrees with the last two. */
    private static final String APP = """
            module app

            behavior local : (n: Int) -> Int

            example local
                | "recorded" : (1) -> 9

            fake lib.remote
                | _ -> 1

            fake beside.near
                | _ -> 1

            fake local
                | _ -> 1
            """;

    @Test
    void oneForAModuleOffThePathTakesNoOtherWithIt() {
        Compilation c = ACompiledModel.compiles(Compilation.ofSources(List.of(BESIDE, APP),
                ModulePath.of(Compiler.compile(ON_THE_PATH))));

        assertNull(ExampleExecutions.of(c.db(), "lib"), "its rows are evaluated where it is made");
        assertEquals(2, c.warnings().stream()
                .filter(each -> each.diagnostic().code().equals("E1919")).count());
    }
}
