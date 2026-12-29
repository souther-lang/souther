package souther.compiler;

import souther.compiler.diag.CompileException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A value is substituted at each reference, so a value that reaches itself has nothing to be
 * substituted with. A helper on a call cycle is lowered to a method and recurses at run time; a value
 * has no such form, and the two are reported apart — a value cycle that fell through to the recursion
 * check would be told to declare a return type it never had.
 */
class CompileValueCycleTest {

    private static CompileException refused(String source) {
        return assertThrows(CompileException.class, () -> Compiler.compile(source));
    }

    private static final String FRAME = """
            module demo

            data In = { n: Int }
            data Out = { n: Int }

            %s

            behavior go : (i: In) -> Out constructs Out
            let go (i) = Out { n = i.n + step }
            """;

    @Test
    void aLongerValueCycleIsReportedWithTheWholePath() {
        CompileException e = refused(FRAME.formatted("""
                let step = middle
                let middle = last
                let last = step"""));

        assertTrue(e.getMessage().contains("middle") && e.getMessage().contains("last"),
                e.getMessage());
    }

    /** A value nothing names still cannot be defined in terms of itself: the definition is what is
     * wrong, not the use. */
    @Test
    void aValueCycleIsReportedEvenWhereNothingNamesIt() {
        CompileException e = refused("""
                module demo

                data In = { n: Int }
                data Out = { n: Int }

                let step = other
                let other = step

                behavior go : (i: In) -> Out constructs Out
                let go (i) = Out { n = i.n }
                """);

        assertTrue(e.getMessage().contains("step"), e.getMessage());
    }

    /** A parameter that happens to share a value's spelling is not a reference to that value, so it
     * contributes no edge and closes no cycle. */
    @Test
    void aParameterSharingAValuesNameIsNotAReferenceToIt() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo

                data In = { n: Int }
                data Out = { n: Int }

                let step = twice(10)
                let twice (step: Int) = step * 2

                behavior go : (i: In) -> Out constructs Out
                let go (i) = Out { n = i.n + step }
                """));
    }

    /** Applying a function-typed parameter is not a call to the helper that bears its name, so it is
     * not a recursion either and asks for no declared return type. */
    @Test
    void aFunctionParameterCallSharingAHelpersNameIsNotHelperRecursion() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo

                data In = { n: Int }
                data Out = { n: Int }

                let g (n: Int) = f((x) -> x + n)
                let f (g: (Int) -> Int) = g(1)

                behavior go : (i: In) -> Out constructs Out
                let go (i) = Out { n = g(i.n) }
                """));
    }
}
