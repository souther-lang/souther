package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.inputs.InputReading;
import souther.compiler.query.Compilation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An answer a reading of the input keeps holds what was found, and nothing of the reader that found
 * it: what is worked out only where it is asked is worked out of the input and of what was found.
 * A reader held by an answer is held, with all it met and tried, for as long as the input is read.
 */
class AnAnswerKeepsWhatWasFoundAndNotTheReaderThatFoundItTest {

    /** A body whose comparisons leave each kind of working out for whoever asks: a comparison of
     *  its own, one on each arm of a choice, one read as another, and one of a quotient by a
     *  value. */
    private static final String EACH_KIND = """
            module w1
            behavior m : (n: Int, d: Int, b: Bool) -> Bool
            let m (n, d, b) = {
                let own = n + 1 > 3
                let onAnArm = (if b then n else n + 1) > 4
                let asAnother = Rational.toInt(DOWN, n / 2) > 5
                let aQuotient = n / d > 6
                own && onAnArm && asAnother && aQuotient
            }
            """;

    @Test
    void noReaderIsHeldByAnAnswer() {
        InputReading read = EveryAnswerOfABody.ofItsLines(
                ACompiledModel.checks(Compilation.ofSource(EACH_KIND, "Main")), "m").read();
        WhatAnswersHold held = WhatAnswersHold.of(read);
        assertTrue(held.places(Pullback.OnTheInput.class) > 0, "a comparison is answered for");
        assertTrue(held.places(Pullback.OnThisArm.class) > 0, "and one read on an arm");
        assertEquals(0, held.places(Pullback.class), "the readers the answers hold");
        assertEquals(0, held.places(InputReading.Answering.class),
                "the leaves to make one the answers hold");
    }
}
