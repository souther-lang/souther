package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.diag.Diagnostic;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A definition whose expansion is refused is in no answer below it, and whatever reads those answers
 * for another definition goes on without it: what is reported is the refusal and nothing else.
 */
class ADefinitionThatDoesNotExpandCostsNoReaderOfAnotherTest {

    private static final String REFUSED = """
            module m exposing ( t, u, h, v )
            let inc (x: Int): Int = x + 1
            let h (n: Int): Int = n
            let v = 5
            behavior u : (n: Int) -> Int
            let u (n) = n
            behavior t : (n: Int) -> Int
            """;

    @Test
    void theRowsOfAnotherBehaviorAreRunWithoutIt() {
        assertEquals(List.of("E1802"), said(REFUSED + """
                let t (n) = inc(n, n)
                example u
                    | "r" : (1) -> 1
                """));
    }

    @Test
    void itsOwnRowsSayNothingMore() {
        assertEquals(List.of("E1802"), said(REFUSED + """
                let t (n) = inc(n, n)
                example t
                    | "r" : (1) -> 1
                """));
    }

    /** Its module hands over none of its definitions, and a body naming one is not answered. */
    @Test
    void aModuleImportingFromItIsNotReadAsNamingNothing() {
        assertEquals(List.of("E1802"), said(REFUSED.stripTrailing() + """

                    ensures inc(n, n) > 0
                let t (n) = n
                """, """
                module k exposing ( y )
                import m ( h, v )
                behavior y : (n: Int) -> Int
                let y (n) = h(n) + v + List.length(List.map(h, [ n ]))
                """));
    }

    private static List<String> said(String... sources) {
        return ACompiledModel.diagnosticsOf(
                        Compilation.ofSources(List.of(sources), ModulePath.EMPTY)).stream()
                .map(Diagnostic::code).toList();
    }
}
