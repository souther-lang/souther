package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.inputs.TermPath;
import souther.compiler.semantics.ConditionJoin;

import java.util.HashMap;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * While the candidates for each expression of a condition are tried, a step is concluded once.
 *
 * <p>A candidate for an expression holds the derivations of the parts under it, and those were
 * concluded when the parts were chosen. Concluded again for every expression they stand under, a
 * condition as deep as the source allows is concluded as many times over as it is deep; so what the
 * candidates are asked comes from a concluding that keeps what each step came to
 * ({@link Conclusion}). The concluding of a condition concludes each step once too, so a
 * name used twice, which is one step held twice, is concluded once.
 */
class AStepIsConcludedOnceWhileItsCandidatesAreTriedTest {

    private static final Derivation PART =
            new Derivation.ATruthOfASubject(new DecisionSubject.AnInput(TermPath.of("a")), true);

    private static final Derivation WHOLE = new Derivation.Joined(ConditionJoin.BOTH, PART,
            new Derivation.ATruthOfASubject(new DecisionSubject.AnInput(TermPath.of("b")), true));

    @Test
    void aStepAlreadyConcludedIsNotConcludedAgain() {
        Conclusion trying = new Conclusion(Optional.empty());
        Proposition part = trying.of(PART);
        trying.of(WHOLE);
        assertSame(part, trying.of(PART),
                "the part, concluded when it was chosen, is what the whole was concluded over");
        assertSame(part, trying.concludedAt(PART));
    }

    /** And it states what a fresh concluding states. */
    @Test
    void whatItStatesIsWhatAFreshConcludingStates() {
        Conclusion trying = new Conclusion(Optional.empty());
        trying.of(PART);
        assertEquals(new Conclusion(Optional.empty()).of(WHOLE), trying.of(WHOLE));
    }

    /** And so does a concluding of a condition: a name used twice is one step held twice. */
    @Test
    void theConcludingOfAConditionConcludesEachStepOnceToo() {
        Conclusion numbering = new Conclusion(Optional.empty());
        Proposition part = numbering.of(PART);
        assertSame(part, numbering.of(PART));
    }

    /** What a step states is settled by the step, so a condition holding one concluded already
     *  takes it, whichever condition it was concluded for. */
    @Test
    void aConditionTakesWhatWasConcludedWhereNothingInItIsNumbered() {
        Conclusion trying = new Conclusion(Optional.empty());
        Proposition whole = trying.of(WHOLE);
        Conclusion condition = new Conclusion(Optional.empty(), trying);
        assertSame(whole, condition.of(WHOLE));
        assertEquals(0, condition.stepsConcluded());
        assertEquals(new HashMap<>(new Conclusion(Optional.empty()).everyStepOf(WHOLE)),
                new HashMap<>(condition.everyStepOf(WHOLE)));
    }

    /** A part nothing read is numbered in the condition it is a part of, so that part and what
     *  holds it are concluded for each, and the rest is taken. */
    @Test
    void whatIsNumberedIsConcludedForTheConditionItIsIn() {
        Derivation stopped = new Derivation.Stopped(new WhyUnread.NoMeasureOfItsSize(), false);
        Derivation both = new Derivation.Joined(ConditionJoin.BOTH, WHOLE, stopped);
        Conclusion trying = new Conclusion(Optional.empty());
        trying.of(new Derivation.Stopped(new WhyUnread.NoMeasureOfItsSize(), false));
        trying.of(both);
        Conclusion condition = new Conclusion(Optional.empty(), trying);
        assertEquals(new Conclusion(Optional.empty()).of(both), condition.of(both));
        assertEquals(2, condition.stepsConcluded(), "the part numbered and what holds it");
    }

    private static final Derivation STOPPED =
            new Derivation.Stopped(new WhyUnread.NoMeasureOfItsSize(), false);

    private static final Derivation LINES_AND_ROWS_APART =
            new Derivation.LinesWithoutRows(PART, STOPPED);

    /** A name used twice at every step down is one step held twice, for a reader of the lines as
     *  for a reader of the rows: what the two are told differs, and not how often it is worked
     *  out. */
    @Test
    void aStepHeldTwiceAllTheWayDownIsConcludedOnceForLinesAndForRows() {
        int down = 20;
        Derivation held = LINES_AND_ROWS_APART;
        for (int each = 0; each < down; each++) {
            held = new Derivation.Joined(ConditionJoin.BOTH, held, held);
        }
        Conclusion rows = new Conclusion(Optional.empty());
        Conclusion lines = new Conclusion(Optional.empty()).drawingLines(held);
        assertInstanceOf(Proposition.Unread.class, rows.of(held));
        assertEquals(new Conclusion(Optional.empty()).of(PART), lines.of(held));
        // The joins, the one that says the two apart, and what it says to each.
        long steps = down + 3L;
        assertTrue(rows.stepsConcluded() <= steps, "for the rows");
        assertTrue(lines.stepsConcluded() <= 2 * steps, "for the rows and for the lines");
    }

    /** A part nothing read is one part for the lines and for the rows, though the rows are asked
     *  of another before it that no line is drawn on. */
    @Test
    void aPartNothingReadIsTheOnePartForLinesAndForRows() {
        Derivation alike = new Derivation.Stopped(new WhyUnread.NotArithmetic(), false);
        Derivation held = new Derivation.Joined(ConditionJoin.BOTH, LINES_AND_ROWS_APART, alike);
        Conclusion rows = new Conclusion(Optional.empty());
        rows.of(held);
        Conclusion lines = new Conclusion(Optional.empty()).drawingLines(held);
        lines.of(held);
        assertEquals(rows.of(alike), lines.of(alike));
    }

    /** One concluding asked for the lines and for the rows tells each what is its own, whichever
     *  is asked first. */
    @Test
    void linesAndRowsAreToldApartWithinOneConcluding() {
        Derivation held = new Derivation.Joined(ConditionJoin.BOTH, WHOLE, LINES_AND_ROWS_APART);
        for (boolean linesFirst : new boolean[] {true, false}) {
            Conclusion lines = new Conclusion(Optional.empty()).drawingLines(held);
            if (linesFirst) {
                lines.of(held);
            }
            Proposition asked = lines.askingRows().of(held);
            assertEquals(new Conclusion(Optional.empty()).of(held), asked);
            assertEquals(new Conclusion(Optional.empty()).of(WHOLE), lines.of(held));
            assertTrue(lines.tellsLinesFromRows(held));
            assertFalse(lines.tellsLinesFromRows(WHOLE));
        }
    }
}
