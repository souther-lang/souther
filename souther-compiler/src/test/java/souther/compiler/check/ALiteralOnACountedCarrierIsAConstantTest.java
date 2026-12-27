package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.check.InvariantChecker.Said;
import souther.compiler.check.InvariantChecker.Verdict;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A value written out on a carrier that counts is a constant of this arithmetic.
 *
 * <p>Not a rule about dates. What a written value counts as is the carrier's one answer, and the
 * arithmetic reads whatever it answers with — so a carrier added is read here without a line being
 * written for it.
 *
 * <p><b>Substitution is what this measures.</b> A checker whose proof power falls when a variable is
 * replaced by a concrete value is one whose answers depend on how a model is spelled, which is the
 * property every other reading here is held to. So a carrier that counts and is no number is asked
 * what its written values prove and what they refute.
 *
 * <p>And a carrier that counts nothing stays out. A string is ordered and its values stand no
 * measurable distance apart, so nothing about it is a constant of an affine form — which is the
 * carrier's own answer and not a case this file writes.
 */
class ALiteralOnACountedCarrierIsAConstantTest {

    /** A relation between two positions on a counted carrier, stated by the declaration. */
    private static final String DATES = """
            module demo.dates
            data Period = { from: Date, to: Date }
                invariant Date.daysBetween(from, to) >= 0
            """;

    @Test
    void aDateWrittenOutIsAConstant() {
        reads(Verdict.PROVED, DATES + """
                behavior mk : (n: Int) -> Period constructs Period
                let mk (n) = Period { from = Date("2026-08-03"), to = Date("2026-08-05") }
                """);
    }

    /** Which is what says the reading is of the values and not of the shape. */
    @Test
    void aDateWrittenOutRefutesWhatItRefutes() {
        reads(Verdict.REFUTED_ALONE, DATES + """
                behavior mk : (n: Int) -> Period constructs Period
                let mk (n) = Period { from = Date("2026-08-05"), to = Date("2026-08-03") }
                """);
    }

    /**
     * A carrier that counts nothing is left where it was, and a rule ordering its values still
     * reaches the answers it always reached.
     *
     * <p>The negative control, and it is an invariance rather than an absence. A string is ordered
     * and its values stand no measurable distance apart, so a reading that made a constant of every
     * literal there is would put one into an arithmetic with no number for it — which the language
     * refuses outright rather than answering wrongly. A control asserting some verdict of its own
     * would pass whichever way that guard went; these answers are the ones the refusal comes out of,
     * so a reading that took the guard away stops here.
     */
    @Test
    void anOrderingOverStringsIsReadTheWayItAlwaysWas() {
        reads(Verdict.PROVED, TEXT + """
                behavior mk : (n: Int) -> Tag constructs Tag
                let mk (n) = Tag("abd")
                """);
        reads(Verdict.UNKNOWN, TEXT + """
                behavior mk : (s: String) -> Tag constructs Tag
                let mk (s) = Tag(s)
                """);
    }

    /** An order with no counts under it, for the control above. */
    private static final String TEXT = """
            module demo.text
            data Tag = String
                invariant value >= "abc"
            """;

    /** The verdicts this check reached, and that it reached one: a construction nothing judged
     *  would otherwise read as a construction nothing is owed on. */
    private static void reads(Verdict expected, String source) {
        List<Said> said = Collections.synchronizedList(new ArrayList<>());
        InvariantChecker.WATCHING = said;
        try {
            Compiler.compileWithWarnings(source);
        } catch (souther.compiler.diag.CompileException refused) {
            if (!expected.refuted()) {
                throw refused;
            }
        } finally {
            InvariantChecker.WATCHING = null;
        }
        List<Verdict> reached = said.stream().map(Said::verdict).toList();
        assertFalse(reached.isEmpty(), "no construction was judged at all");
        assertEquals(List.of(expected), reached);
    }
}
