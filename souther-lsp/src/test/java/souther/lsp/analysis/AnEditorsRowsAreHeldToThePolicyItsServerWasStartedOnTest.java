package souther.lsp.analysis;

import org.junit.jupiter.api.Test;
import souther.compiler.execute.EvaluationPolicy;
import souther.lsp.protocol.LspDiagnostic;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The rows an editor's diagnostics evaluate are held to the policy the server was started on, and
 * not to the settings of the JVM it runs in.
 *
 * <p>The row below spends at least one step on each of two hundred calls. The JVM running this
 * names a limit far above that, so an analyzer that compiled on the JVM's settings in place of the
 * policy it was handed would let the row come back under a limit of a hundred.
 */
class AnEditorsRowsAreHeldToThePolicyItsServerWasStartedOnTest {

    private static final String COUNTS_DOWN = """
            module example.policy
            data N = Int
            data Out = Int
            partial let spin (n: Int): Int = if n == 0 then 0 else spin(n - 1)
            behavior run : (n: N) -> Out constructs Out
            let run (n) = Out(spin(n.value))
            example run
              | "counts down": (N(200)) -> Out(0)
            """;

    private static final Clock A_DAY = Clock.fixed(Instant.parse("2001-02-03T00:00:00Z"),
            ZoneOffset.UTC);

    @Test
    void aRowIsHeldToThePolicyTheAnalyzerWasHanded() {
        assertEquals(List.of(), codes(new Analyzer(A_DAY, EvaluationPolicy.DEFAULT)),
                "the control: with steps to spare the row comes back");
        assertEquals(List.of("E1910"), codes(new Analyzer(A_DAY, EvaluationPolicy.of(100))),
                "a hundred steps stop it");
    }

    private static List<String> codes(Analyzer analyzer) {
        return analyzer.diagnostics(COUNTS_DOWN).stream().map(LspDiagnostic::code).toList();
    }
}
