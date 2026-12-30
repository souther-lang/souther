package souther.compiler;

import souther.compiler.diag.Diagnostic;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a composition answers with is what its last stage does and the cases that departed before it,
 * whatever kind of type the last stage answers with: a union of the two where a union may hold both,
 * the one type where they are the same, and refused where no union could be written.
 */
class ACompositionAnswersWithItsLastStageAndWhatDepartedTest {

    private static final String STAGES = """
            module m

            data A

            behavior first : (n: Int) -> Int | A
            let first (n) = if n > 0 then n else A

            behavior same : (a: A) -> Int
            let same (a) = 2

            behavior several : (a: A) -> List<Int>
            let several (a) = [2]

            """;

    /** The departed `Int` and the one the last stage answers with are one type, on either way. */
    @Test
    void aDepartedPrimitiveIsTheOneTheLastStageAnswersWith() {
        assertEquals(List.of(), codes("""
                behavior run = first >-> same -> Int

                example run
                    | "departed" : (1) -> 1
                    | "taken" : (0) -> 2
                """));
    }

    @Test
    void aCollectionIsNotAnsweredBesideADepartedCase() {
        assertEquals(List.of("E1613"), codes("behavior run = first >-> several\n"));
    }

    /** An output with no cases is the type it is, and not any other with none. */
    @Test
    void aDeclaredCollectionIsTheOneAnsweredWith() {
        assertEquals(List.of(), codes("behavior run = several -> List<Int>\n"));
        assertEquals(List.of("E1604"), codes("behavior run = several -> List<String>\n"));
    }

    private static List<String> codes(String composition) {
        return ACompiledModel.diagnosticsOf(
                        Compilation.ofSources(List.of(STAGES + composition), ModulePath.EMPTY))
                .stream().map(Diagnostic::code).toList();
    }
}
