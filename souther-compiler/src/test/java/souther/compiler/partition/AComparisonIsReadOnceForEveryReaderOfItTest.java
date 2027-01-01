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

    /** What {@code m} answers in a model, in the names in force at it. */
    private record Answer(Core value, InputReads reads, InputReading read) {

        static Answer of(String source) {
            Compilation compilation = ACompiledModel.checks(Compilation.ofSource(source, "Main"));
            String module = compilation.modules().getFirst();
            RuleReadingSource rules = RuleReadings.of(compilation, module);
            AnalysisBody analysis = compilation.db().ask(new Bodies.Checked(module)).value()
                    .analysisBodies().get("m");
            InputDomain inputs = compilation.db().ask(new Adequacy.Inputs(module)).value()
                    .get("m");
            InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                    inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                    inputs.dependencies());
            Core value = Core.withoutStanding(analysis.core());
            while (value instanceof Core.LetIn let) {
                reads = reads.and(let.binder(), let.value());
                value = Core.withoutStanding(let.body());
            }
            return new Answer(value, reads, inputs.reading(rules));
        }
    }

    /** How many times the rules for a comparison are gone through in {@code reading}. */
    private static long goneThrough(Runnable reading) {
        long[] gone = {0};
        Pullback.COMPARISONS_READ = gone;
        try {
            reading.run();
        } finally {
            Pullback.COMPARISONS_READ = null;
        }
        return gone[0];
    }

    @Test
    void theRulesAreGoneThroughOnceForTheConditionTheTruthAndTheComparison() {
        Answer answer = Answer.of("""
                module w1
                behavior m : (n: Int, xs: List<Int>) -> Bool
                let m (n, xs) = n > 3 && List.isEmpty(xs)
                """);
        InputReads reads = answer.reads();
        InputReading read = answer.read();
        Core.Binary whole = assertInstanceOf(Core.Binary.class, answer.value());

        assertEquals(2, goneThrough(() -> {
            Pullback.ofATruth(whole, reads, read);
            for (Core side : List.of(whole.left(), whole.right())) {
                Pullback.ofATruth(side, reads, read);
                Pullback.ofAComparisonOnTheInput(
                        Pullback.asAComparison(side, read).orElseThrow(), reads, read);
            }
        }), "a comparison, and an emptiness check read as one");
    }

    /** And once however many calls it is reached through: what a name holds is read in the names
     *  it was bound under, and those are the same names in the one call and the other. */
    @Test
    void theRulesAreGoneThroughOnceForTwoCallsHandedTheOneName() {
        Answer answer = Answer.of("""
                module w1
                let same (x: Bool): Bool = {
                    let y = x
                    y
                }
                behavior m : (n: Int) -> Bool
                let m (n) = {
                    let a = n > 0
                    same(a) || Bool.not(same(a))
                }
                """);

        assertEquals(1, goneThrough(() ->
                Pullback.ofATruth(answer.value(), answer.reads(), answer.read())));
    }
}
