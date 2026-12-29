package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.InvariantMessage;
import souther.compiler.diag.msg.Message;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A clause written without a name is a clause. What a name decides is whether a diagnostic can write
 * that clause out, and nothing else — so the names on either side of a judgment are a projection for
 * the diagnostic, and neither of them being empty says anything about whether the type declared such
 * a clause.
 *
 * <p>Held at the spelling of E2011 a reader is answered in, one test for each of the four. An unnamed
 * clause that was not judged would leave no warning to spell, and a side read off the names of the
 * other would answer in another spelling.
 */
class TheAbsenceOfANameIsNotTheAbsenceOfAClauseTest {

    /** Both clauses named: one the guard establishes, one it leaves standing. */
    private static final String BOTH = """
            module demo

            data Bad

            data Bound =
                { low: Int
                , high: Int
                }
                invariant lowNonNegative = low >= 0
                invariant ordered = low <= high

            behavior widen : (low: Int, high: Int) -> Bound | Bad
                constructs Bound

            let widen (low, high) = {
                guard low >= 0
                    else Bad
                Bound { low = low, high = high }
            }
            """;

    /** One named clause, left standing, and nothing established to name beside it. */
    private static final String UNSETTLED_ONLY = """
            module demo

            data Bound =
                { low: Int
                , high: Int
                }
                invariant ordered = low <= high

            behavior widen : (low: Int, high: Int) -> Bound
                constructs Bound

            let widen (low, high) = Bound { low = low, high = high }
            """;

    /**
     * The clause left standing carries no name and the one the guard established does. The case the
     * two questions have to be asked separately for: one set is empty and the other is not, and
     * reading either as "there was no such clause" says something untrue.
     */
    private static final String SETTLED_ONLY = """
            module demo

            data Bad

            data Bound =
                { low: Int
                , high: Int
                }
                invariant lowNonNegative = low >= 0
                invariant low <= high

            behavior widen : (low: Int, high: Int) -> Bound | Bad
                constructs Bound

            let widen (low, high) = {
                guard low >= 0
                    else Bad
                Bound { low = low, high = high }
            }
            """;

    /** Neither side can be named: one unnamed clause, left standing. */
    private static final String NEITHER = """
            module demo

            data Bound =
                { low: Int
                , high: Int
                }
                invariant low <= high

            behavior widen : (low: Int, high: Int) -> Bound
                constructs Bound

            let widen (low, high) = Bound { low = low, high = high }
            """;

    @Test
    void aWarningNamingBothSaysBoth() {
        InvariantMessage.NothingKnownHereEstablishesButDoesEstablish said = assertInstanceOf(
                InvariantMessage.NothingKnownHereEstablishesButDoesEstablish.class, warningOn(BOTH));
        assertEquals("ordered", said.unsettled());
        assertEquals("lowNonNegative", said.settled());
    }

    /** Nothing was established that can be named, so the warning does not have that sentence. */
    @Test
    void aWarningWithNothingEstablishedToNameDoesNotSayEstablished() {
        InvariantMessage.NothingKnownHereEstablishes said = assertInstanceOf(
                InvariantMessage.NothingKnownHereEstablishes.class, warningOn(UNSETTLED_ONLY));
        assertEquals("ordered", said.unsettled());
    }

    /** The established clause is written out whether or not the clause left standing had a name. */
    @Test
    void aWarningThatCannotNameWhatIsUnsettledStillSaysWhatIsEstablished() {
        InvariantMessage.NothingKnownHereEstablishesTheInvariantButDoesEstablish said = assertInstanceOf(
                InvariantMessage.NothingKnownHereEstablishesTheInvariantButDoesEstablish.class,
                warningOn(SETTLED_ONLY));
        assertEquals("lowNonNegative", said.settled());
    }

    @Test
    void aWarningWithNeitherSideNameableSaysTheInvariant() {
        assertInstanceOf(InvariantMessage.NothingKnownHereEstablishesTheInvariant.class,
                warningOn(NEITHER));
    }

    private static Message warningOn(String source) {
        List<Diagnostic> found = Compiler.compileWithWarnings(source).warnings().stream()
                .filter(d -> "E2011".equals(d.code()))
                .toList();
        assertEquals(1, found.size(), "expected one E2011 to hold: " + found);
        return found.get(0).said();
    }
}
