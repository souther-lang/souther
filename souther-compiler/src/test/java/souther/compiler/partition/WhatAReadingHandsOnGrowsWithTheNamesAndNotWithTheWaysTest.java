package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReads;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A name used twice hands on what it was read as at each use, and it is the same reading both times:
 * of names each using the one before it twice, each more hands on as much as the one before did, and
 * not twice as much.
 */
class WhatAReadingHandsOnGrowsWithTheNamesAndNotWithTheWaysTest {

    @Test
    void thePartsMetAreHandedOnOnceForEachUse() {
        growsByTheSameForEachName("n > 3");
    }

    @Test
    void whatIsWorkedOutOnAnArmIsHandedOnOnceForEachUse() {
        growsByTheSameForEachName("(if b then n else n + 1) > 3");
    }

    private static void growsByTheSameForEachName(String first) {
        long three = handedOn(first, 3);
        long five = handedOn(first, 5);
        long seven = handedOn(first, 7);
        assertTrue(five > three, "a longer chain hands on more: " + three + ", " + five);
        assertEquals(five - three, seven - five, "as much more for the same number of names");
    }

    /** How much was handed on reading a chain of {@code names} names, the first of them
     *  {@code first}. */
    private static long handedOn(String first, int names) {
        StringBuilder body = new StringBuilder("let a0 = " + first + "\n");
        for (int i = 1; i < names; i++) {
            body.append("    let a%d = a%d && a%d%n".formatted(i, i - 1, i - 1));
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
        long[] handed = {0};
        Pullback.HANDED_ON = handed;
        try {
            Pullback.ofATruth(analysis.core(), reads, inputs.reading(rules));
        } finally {
            Pullback.HANDED_ON = null;
        }
        return handed[0];
    }
}
