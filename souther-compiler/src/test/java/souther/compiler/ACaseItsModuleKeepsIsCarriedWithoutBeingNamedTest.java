package souther.compiler;

import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * A module may expose a sum and not one of its cases. A composition of another module then hands a
 * value of that case from stage to stage under the sum, and what is emitted for it names the sum:
 * the case's class is one it cannot reach.
 */
class ACaseItsModuleKeepsIsCarriedWithoutBeingNamedTest {

    private static final String UP = """
            module up exposing ( Way, Shown, Rest, choose, settled )

            data Shown = { n: Int }
            data Kept = { n: Int }
            data Other = { n: Int }
            data Rest = Kept | Other
            data Way = Shown | Rest

            behavior choose : (n: Int) -> Way
                constructs Shown, Kept
            let choose (n) = if n > 0 then Shown { n = n } else Kept { n = n }

            behavior settled : (rest: Rest) -> Int
            let settled (rest) = 7
            """;

    /** The stage takes the cases it is given and the rest depart, told apart by what it takes. */
    @Test
    void aStageOfItsModuleIsGivenIt() {
        ACompiledModel.compiles(Compilation.ofSources(List.of(UP, """
                module app

                import up ( choose, settled )

                behavior run = choose >-> settled

                example run
                    | "taken" : (0) -> 7
                    | "departed" : (1) -> up.Shown { n = 1 }
                """), ModulePath.EMPTY));
    }
}
