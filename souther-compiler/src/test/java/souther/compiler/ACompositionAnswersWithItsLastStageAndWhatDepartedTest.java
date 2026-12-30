package souther.compiler;

import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.DeclarationMessage;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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

    /** An output with no cases is the type it is, and not any other with none, on the composition's
     *  line and in `exposing`. */
    @Test
    void aDeclaredCollectionIsTheOneAnsweredWith() {
        assertEquals(List.of(), codes("behavior run = several -> List<Int>\n"));
        assertEquals(List.of("E1604"), codes("behavior run = several -> List<String>\n"));
        assertEquals(List.of(), codesOf(exposing("run : List<Int>, A", "several")));
        assertEquals(List.of("E1604"), codesOf(exposing("run : List<String>, A", "several")));
    }

    /** What an undeclared output is said to be is what the module can write there: the cases by the
     *  names it has for them, the sum where one of them is kept, and a collection as it is. */
    @Test
    void theOutputToDeclareIsOneTheModuleCanWrite() {
        Map.of("way", "up.A | up.B", "hid", "up.Hid", "ways", "List<up.Way>")
                .forEach((stage, output) -> {
                    assertEquals(List.of(new DeclarationMessage.WriteTheOutputSignature("run", output)),
                            only(diagnostics(UP, exposing("run", stage))).notes().stream()
                                    .map(note -> note.said()).toList());
                    assertEquals(List.of(), codesOf(UP, exposing("run : " + output, stage)));
                });
    }

    /** Two cases of one spelling are told apart by their modules. */
    @Test
    void aCaseOfAnotherModuleIsNotNamedAsTheOneDeclared() {
        assertEquals(new DeclarationMessage.TheDeclaredOutputIsNotWhatThePipelineProduces(
                        "run", "m.A | m.B", "up.A | up.B"),
                only(diagnostics(UP, exposing("run : A | B", "way") + "data A\ndata B\n")).said());
    }

    private static final String UP = """
            module up exposing ( A, B, Way, Hid, way, hid, ways )

            data A
            data B
            data Way = A | B
            data Kept
            data Hid = A | Kept

            behavior way : (n: Int) -> Way
            let way (n) = A

            behavior hid : (n: Int) -> Hid
            let hid (n) = A

            behavior ways : (n: Int) -> List<Way>
            let ways (n) = [A]
            """;

    /** A module whose `run` is {@code stage} alone, one of its own or of `up`. */
    private static String exposing(String clause, String stage) {
        String composed = "behavior run = " + stage + "\n";
        String head = "module m exposing ( " + clause + " )\n";
        return stage.equals("several")
                ? STAGES.replace("module m\n", head) + composed
                : head + "import up ( " + stage + " )\n" + composed;
    }

    private static Diagnostic only(List<Diagnostic> diagnostics) {
        assertEquals(1, diagnostics.size(), diagnostics::toString);
        return diagnostics.getFirst();
    }

    private static List<String> codes(String composition) {
        return codesOf(STAGES + composition);
    }

    private static List<String> codesOf(String... sources) {
        return diagnostics(sources).stream().map(Diagnostic::code).toList();
    }

    private static List<Diagnostic> diagnostics(String... sources) {
        return ACompiledModel.diagnosticsOf(
                Compilation.ofSources(List.of(sources), ModulePath.EMPTY));
    }
}
