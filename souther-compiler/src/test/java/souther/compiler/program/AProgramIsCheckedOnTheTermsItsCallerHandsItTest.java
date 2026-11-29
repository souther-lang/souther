package souther.compiler.program;

import org.junit.jupiter.api.Test;
import souther.compiler.CompilationSources;
import souther.compiler.CompileTerms;
import souther.compiler.diag.CompileException;
import souther.compiler.execute.EvaluationPolicy;
import souther.compiler.meta.ModulePath;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A program a backend asks for is checked on the terms the backend hands over, and not on what the
 * JVM it runs in says.
 *
 * <p>The row below comes back under the default policy and runs out of a limit of a hundred steps.
 * The JVM running this names no limit, so a check that read the JVM's settings in place of the
 * terms it was handed would accept the program the terms refuse.
 */
class AProgramIsCheckedOnTheTermsItsCallerHandsItTest {

    private static final String COUNTS_DOWN = """
            module example.terms
            data N = Int
            data Out = Int
            partial let spin (n: Int): Int = if n == 0 then 0 else spin(n - 1)
            behavior run : (n: N) -> Out constructs Out
            let run (n) = Out(spin(n.value))
            example run
              | "counts down": (N(2000)) -> Out(0)
            """;

    private static final LocalDate A_DAY = LocalDate.of(2001, 2, 3);

    @Test
    void aLimitInTheTermsIsTheOneTheRowsAreHeldTo() {
        CompilationSources sources = CompilationSources.modules(List.of(COUNTS_DOWN));

        assertNotNull(CheckedProgram.of(sources, ModulePath.EMPTY,
                        new CompileTerms(A_DAY, EvaluationPolicy.DEFAULT)).module("example.terms"),
                "the control: with steps to spare the program checks");

        CompileException refused = assertThrows(CompileException.class,
                () -> CheckedProgram.of(sources, ModulePath.EMPTY,
                        new CompileTerms(A_DAY, EvaluationPolicy.of(100))));
        assertEquals(List.of("E1910"), refused.locatedDiagnostics().stream()
                .map(each -> each.diagnostic().code()).toList());
    }
}
