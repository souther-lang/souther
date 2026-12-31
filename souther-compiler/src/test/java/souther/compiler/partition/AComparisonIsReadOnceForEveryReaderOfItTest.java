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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A comparison is one thing to read, however it is asked after: as a part of the condition it is
 * joined into, as a truth of its own, and as a comparison, by whoever draws its lines. The rules
 * for one are gone through once and each asker takes what it needs of what they came to.
 */
class AComparisonIsReadOnceForEveryReaderOfItTest {

    @Test
    void theRulesAreGoneThroughOnceForTheConditionTheTruthAndTheComparison() {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module w1
                behavior m : (n: Int, xs: List<Int>) -> Bool
                let m (n, xs) = n > 3 && List.isEmpty(xs)
                """, "Main"));
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked(module)).value()
                .analysisBodies().get("m");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs(module)).value().get("m");
        InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        InputReading read = inputs.reading(rules);
        Core.Binary whole = assertInstanceOf(Core.Binary.class,
                Core.withoutStanding(analysis.core()));

        long[] gone = {0};
        Pullback.COMPARISONS_READ = gone;
        try {
            Pullback.ofATruth(whole, reads, read);
            for (Core side : List.of(whole.left(), whole.right())) {
                Pullback.ofATruth(side, reads, read);
                Pullback.ofAComparisonOnTheInput(
                        Pullback.asAComparison(side, read).orElseThrow(), reads, read);
            }
        } finally {
            Pullback.COMPARISONS_READ = null;
        }
        assertEquals(2, gone[0], "a comparison, and an emptiness check read as one");
    }
}
