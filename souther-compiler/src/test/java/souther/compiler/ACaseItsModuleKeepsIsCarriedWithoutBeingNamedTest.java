package souther.compiler;

import souther.compiler.diag.Diagnostic;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A module may expose a sum and not one of its cases. Another module takes a value of that case,
 * hands it from stage to stage and answers with it, under the sum: the case's class is one it
 * cannot reach, so what is emitted there names the sum. What needs the case itself is refused.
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
        ACompiledModel.compiles(beside("""
                module app

                import up ( choose, settled )

                behavior run = choose >-> settled

                example run
                    | "taken" : (0) -> 7
                    | "departed" : (1) -> up.Shown { n = 1 }
                """));
    }

    /** A clause about the answer says which case it was, which here is the sum's to know. */
    @Test
    void aBehaviorAnswersWithItsSumAndPromisesOfIt() {
        ACompiledModel.compiles(beside("""
                module app

                import up ( Way, Rest )

                behavior same : (way: Way, ok: Bool) -> Way
                    ensures kept = Rest -> ok
                let same (way, ok) = way
                """));
    }

    /**
     * An answer of several cases is made here, of each case there is. So one kept elsewhere is
     * refused in it however it comes to be there: written under its sum, with a body or without,
     * or left over by a composition.
     */
    @Test
    void anAnswerOfSeveralCasesHoldsNone() {
        String written = "behavior f : (r: Rest) -> Int | Rest\n";
        List.of("import up ( Rest )\n" + written + "let f (r) = r\n",
                "import up ( Rest )\n" + written,
                "import up ( Shown, choose )\n" + """
                        behavior opened : (s: Shown) -> Int
                        let opened (s) = s.n
                        behavior f = choose >-> opened
                        """).forEach(app ->
                assertEquals(List.of("E1630"), ACompiledModel.diagnosticsOf(
                        beside("module app\n" + app)).stream().map(Diagnostic::code).toList(), app));
    }

    private static Compilation beside(String app) {
        return Compilation.ofSources(List.of(UP, app), ModulePath.EMPTY);
    }
}
