package souther.compiler;

import souther.compiler.diag.msg.ExampleMessage;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A fixture that cannot be built is reported as one, and not as what a row without it would be: a
 * mismatch against an expected value nothing built, or a dependency with no fake where one is
 * written.
 */
class ExampleUnbuildableFixtureTest {

    private static final String BASE = """
            module demo

            data Amount = Int

            data Receipt = { total: Amount }

            behavior bill : (a: Amount) -> Receipt
                constructs Receipt

            let bill (a) = Receipt { total = a }
            """;

    private static final String INJECTED = """
            module demo

            data Amount = Int

            data Receipt = { total: Amount }

            behavior quote : (a: Amount) -> Amount

            behavior bill : (a: Amount) -> Receipt
                depends on quote
                constructs Receipt

            let bill (a, quote) = Receipt { total = quote(a) }
            """;

    private static Diagnostic only(String model) {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(model));
        assertEquals(1, e.diagnostics().size(), "one row, one diagnostic: " + e.getMessage());
        return e.diagnostics().get(0);
    }

    @Test
    void anExpectedValueThatCannotBeBuiltIsNotReportedAsAMismatch() {
        // `Amount` is a newtype over Int, so `Amount("x")` cannot be built. The row asserts nothing
        // about a mismatch — there is no expected value to compare against.
        Diagnostic d = only(BASE + """
                example bill
                  | (Amount(1)) -> Receipt { total = Amount("x") }
                """);

        assertEquals("E1317", d.code(), "an expected value that cannot be stated is refused as code");
        assertInstanceOf(souther.compiler.diag.msg.DataMessage.AFieldExpectsAnotherType.class, d.said());
        // The two types the field is between are the refusal's own diff — the language's, not a
        // comparison against anything the behavior answered.
        assertEquals("Int", d.diff().expectedType(), "what the field takes");
        assertEquals("String", d.diff().actualType(), "what the row wrote");
    }

    @Test
    void aDependencyWithNoFakeStillReportsThatNoFakeWasSupplied() {
        Diagnostic d = only(INJECTED + """
                example bill
                  | (Amount(1)) -> Receipt { total = Amount(1) }
                """);

        assertEquals("E1908", d.code());
        assertInstanceOf(ExampleMessage.ADependencyHasNoFake.class, d.said());
    }

    @Test
    void aFakeRowOfTheWrongArityIsReportedAgainstTheDependencyItFakes() {
        Diagnostic d = only(INJECTED + """
                fake quote
                  | (Amount(1), Amount(2)) -> Amount(3)

                example bill
                  | (Amount(1)) -> Receipt { total = Amount(3) }
                """);

        assertEquals("E1908", d.code());
        assertInstanceOf(ExampleMessage.TheFakeCouldNotBeBuilt.class, d.said());
        assertEquals("quote", d.values().get("dependency"), "the dependency the row fakes, named once");
    }
}
