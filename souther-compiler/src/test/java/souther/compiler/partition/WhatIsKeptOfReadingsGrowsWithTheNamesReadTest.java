package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What is found of a part is kept by the reading of that part, and what a step of a derivation
 * states is concluded once. So of names each written over the one before it, each more adds as
 * much as the one before did: neither twice as much where it uses that name twice, nor as much as
 * all the names before it where each finds something of its own.
 */
class WhatIsKeptOfReadingsGrowsWithTheNamesReadTest {

    /** What reading a chain of names left.
     *
     * @param kept  how many things the readings made keep
     * @param tried how many steps were concluded trying candidates
     */
    private record Left(long kept, long tried) {}

    @Test
    void aNameUsedTwiceIsKeptOnce() {
        growsByTheSameForEachName("n > 3", i -> "a" + (i - 1));
    }

    @Test
    void aPartOfItsOwnIsKeptByTheNameItIsReadIn() {
        growsByTheSameForEachName("n > 3", i -> "n > " + (3 + i));
    }

    @Test
    void whatIsWorkedOutOnAnArmIsKeptByTheNameItIsReadIn() {
        growsByTheSameForEachName("n > 3", i -> "(if b then n else n + 1) > " + (3 + i));
    }

    /** That a chain grows by the same for each name, the first being {@code first} and each after
     *  it the one before and {@code beside}. */
    private static void growsByTheSameForEachName(String first, IntFunction<String> beside) {
        Left three = left(first, beside, 3);
        Left five = left(first, beside, 5);
        Left seven = left(first, beside, 7);
        assertTrue(five.kept() > three.kept() && five.tried() > three.tried(),
                "a longer chain leaves more: " + three + ", " + five);
        assertEquals(new Left(five.kept() - three.kept(), five.tried() - three.tried()),
                new Left(seven.kept() - five.kept(), seven.tried() - five.tried()),
                "as much more for the same number of names");
    }

    private static Left left(String first, IntFunction<String> beside, int names) {
        StringBuilder body = new StringBuilder("let a0 = " + first + "\n");
        for (int i = 1; i < names; i++) {
            body.append("    let a%d = a%d && %s%n".formatted(i, i - 1, beside.apply(i)));
        }
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module w1
                behavior m : (n: Int, b: Bool) -> Bool
                let m (n, b) = {
                    %s    a%d
                }
                """.formatted(body, names - 1), "Main"));
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked(module)).value()
                .analysisBodies().get("m");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs(module)).value().get("m");
        InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        InputReading read = inputs.reading(rules);
        long[] kept = {0};
        Pullback.KEPT_OF_READINGS = kept;
        try {
            Pullback.ofATruth(analysis.core(), reads, read);
        } finally {
            Pullback.KEPT_OF_READINGS = null;
        }
        return new Left(kept[0], Pullback.stepsTried(read));
    }
}
