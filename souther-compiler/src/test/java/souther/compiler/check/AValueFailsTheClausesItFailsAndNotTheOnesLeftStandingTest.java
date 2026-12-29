package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Messages;
import souther.compiler.diag.msg.InvariantMessage;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * E2010 says a value fails a clause, so what it names is the clauses the value fails.
 *
 * <p>An invariant is a conjunction, and a value that fails one of its clauses may leave others
 * standing that nothing where it is built decides. Those are clauses the guards did not establish,
 * which is what E2011 reports; they are not clauses the value fails. The sentence says "the value
 * being built is one that clause rejects", which is untrue of a clause that was merely left standing.
 */
class AValueFailsTheClausesItFailsAndNotTheOnesLeftStandingTest {

    /**
     * One clause the values refute and one nothing here decides, both named.
     *
     * <p>{@code low} is written out, so {@code lowNonNegative} fails on the values alone.
     * {@code high} is an input, so {@code ordered} is a clause the check can neither establish nor
     * refute.
     */
    private static final String REFUTED_AND_UNKNOWN = """
            module demo

            data Bound =
                { low: Int
                , high: Int
                }
                invariant lowNonNegative = low >= 0
                invariant ordered = low <= high

            behavior f : (high: Int) -> Bound
                constructs Bound

            let f (high) = Bound { low = -1, high = high }
            """;

    /** The same, with the refuted clause the unnamed one. */
    private static final String REFUTED_UNNAMED_UNKNOWN_NAMED = """
            module demo

            data Bound =
                { low: Int
                , high: Int
                }
                invariant low >= 0
                invariant ordered = low <= high

            behavior f : (high: Int) -> Bound
                constructs Bound

            let f (high) = Bound { low = -1, high = high }
            """;

    @Test
    void aClauseTheValueDoesNotFailIsNotNamedAsOneItFails() {
        InvariantMessage.TheValueIsOneTheInvariantRejects said = assertInstanceOf(
                InvariantMessage.TheValueIsOneTheInvariantRejects.class,
                errorOn(REFUTED_AND_UNKNOWN).diagnostic().said());

        assertEquals("lowNonNegative", said.unsettled(),
                "`ordered` is a clause the check could not settle, not one the value fails");
    }

    /**
     * And where the clause the value fails has no name, the error says so — rather than reaching for
     * the name of a clause that merely stands.
     */
    @Test
    void anUnnamedRefutedClauseIsNotAnsweredWithTheNameOfAStandingOne() {
        assertInstanceOf(InvariantMessage.TheValueIsOneTheInvariantRejectsUnnamed.class,
                errorOn(REFUTED_UNNAMED_UNKNOWN_NAMED).diagnostic().said());
        assertFalse(rendered(REFUTED_UNNAMED_UNKNOWN_NAMED).contains("ordered"),
                "the clause left standing is not what this error is about: "
                        + rendered(REFUTED_UNNAMED_UNKNOWN_NAMED));
    }

    private static CompileException errorOn(String source) {
        CompileException thrown = assertThrows(CompileException.class,
                () -> Compiler.compileWithWarnings(source));
        assertEquals("E2010", thrown.diagnostic().code(), thrown.getMessage());
        return thrown;
    }

    private static String rendered(String source) {
        return Messages.render(errorOn(source).diagnostic().said(), Locale.ENGLISH);
    }
}
