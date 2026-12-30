package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The meaning filed at a site is worked out from the reading of the condition that every other
 * reader of the body is handed. The site is no part of what the condition states, so a reader
 * asking about a condition whose meaning is filed has it read no second time.
 */
class WhatAMeaningIsFiledFromIsTheReadingEveryReaderIsHandedTest {

    @Test
    void aConditionWhoseMeaningIsFiledIsReadNoSecondTime() {
        Compilation compilation = ACompiledModel.answered("""
                module w1
                behavior m : (n: Int) -> Int
                let m (n) = if n > 3 then 1 else 2
                """);
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        Bodies.Elaborated checked = compilation.db().ask(new Bodies.Checked(module)).value();
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs(module)).value().get("m");
        AnalysisBody analysis = checked.analysisBodies().get("m");
        InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        InputReading read = inputs.reading(rules);

        MeaningsOfABodyReading.of(analysis, () -> read, reads, rules.symbols(), rules.newtypes());
        long filed = Pullback.conditionsRead(read);
        assertTrue(filed > 0, "filing the meanings of a fork reads its condition");

        Core.If fork = assertInstanceOf(Core.If.class, Core.withoutStanding(analysis.core()));
        Pullback.ofATruth(fork.cond(), reads, read);
        assertEquals(filed, Pullback.conditionsRead(read));
    }
}
