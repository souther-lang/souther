package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.inputs.TermPath;
import souther.compiler.semantics.ConditionJoin;

import java.util.HashMap;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * While the candidates for each expression of a condition are tried, a step is concluded once.
 *
 * <p>A candidate for an expression holds the derivations of the parts under it, and those were
 * concluded when the parts were chosen. Concluded again for every expression they stand under, a
 * condition as deep as the source allows is concluded as many times over as it is deep; so what the
 * candidates are asked comes from a concluding that keeps what each step came to
 * ({@link Conclusion#reusing}). The concluding of a condition concludes each step once too, so a
 * name used twice, which is one step held twice, is concluded once.
 */
class AStepIsConcludedOnceWhileItsCandidatesAreTriedTest {

    private static final Derivation PART =
            new Derivation.ATruthOfASubject(new DecisionSubject.AnInput(TermPath.of("a")), true);

    private static final Derivation WHOLE = new Derivation.Joined(ConditionJoin.BOTH, PART,
            new Derivation.ATruthOfASubject(new DecisionSubject.AnInput(TermPath.of("b")), true));

    @Test
    void aStepAlreadyConcludedIsNotConcludedAgain() {
        Conclusion trying = Conclusion.reusing();
        Proposition part = trying.of(PART);
        trying.of(WHOLE);
        assertSame(part, trying.of(PART),
                "the part, concluded when it was chosen, is what the whole was concluded over");
        assertSame(part, trying.concludedAt(PART));
    }

    /** And it states what a fresh concluding states. */
    @Test
    void whatItStatesIsWhatAFreshConcludingStates() {
        Conclusion trying = Conclusion.reusing();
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
        Conclusion trying = Conclusion.reusing();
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
        Conclusion trying = Conclusion.reusing();
        trying.of(new Derivation.Stopped(new WhyUnread.NoMeasureOfItsSize(), false));
        trying.of(both);
        Conclusion condition = new Conclusion(Optional.empty(), trying);
        assertEquals(new Conclusion(Optional.empty()).of(both), condition.of(both));
        assertEquals(2, condition.stepsConcluded(), "the part numbered and what holds it");
    }
}
