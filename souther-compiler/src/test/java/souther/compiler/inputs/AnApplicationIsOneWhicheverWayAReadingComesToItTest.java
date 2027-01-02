package souther.compiler.inputs;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.ScopeStep;
import souther.compiler.core.Core;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A closure's body is come to where the closure is written, and from the operation that applies it.
 * What a dependency is asked there is one asking where the two come to one application.
 */
class AnApplicationIsOneWhicheverWayAReadingComesToItTest {

    @Test
    void theOneApplicationToWhatAnOptionHolds() {
        Asked asked = asked("Option.withDefault(0, Option.map(x -> ask(x), Some(n)))");
        assertEquals(1, asked.whereItIsWritten().size());
        assertEquals(asked.whereItIsWritten(), asked.byWhatTheOptionHolds());
        assertEquals(asked.whereItIsWritten(), asked.byTheOperation());
    }

    /** The closures the operation stands in are as much of the application as the operation is,
     *  each of them written in place or named. */
    @Test
    void oneMadeInsideOtherClosuresThanTheOneItIsWrittenIn() {
        Asked asked = asked("""
                {
                    let f = x -> ask(x)
                    let g = y -> List.sum(List.map(f, [y]))
                    List.sum(List.map(z -> List.sum(List.map(g, [z])), xs))
                }""");
        assertEquals(1, asked.whereItIsWritten().size());
        assertEquals(asked.whereItIsWritten(), asked.byTheOperation());
    }

    /** Where operations in two closures apply it, neither's application is the one it is read on
     *  where it is written, which is an asking all the same. */
    @Test
    void oneOfAClosureTwoOperationsApplyIsNeithersWhereItIsWritten() {
        Asked asked = asked("""
                {
                    let f = x -> ask(x)
                    List.sum(List.map(y -> List.sum(List.map(f, [y])), xs))
                        + List.sum(List.map(z -> List.sum(List.map(f, [z])), xs))
                }""");
        assertEquals(1, asked.whereItIsWritten().size());
        assertEquals(2, new HashSet<>(asked.byTheOperation()).size());
        assertFalse(asked.byTheOperation().contains(asked.whereItIsWritten().getFirst()));
        assertEquals(List.of(1L), asked.applications());
    }

    /** What is asked in the closures of a body, by each way of coming to one; and how many
     *  applications of whichever operation the body of one is read on where it is written. */
    private record Asked(List<AnEvaluation> whereItIsWritten, List<AnEvaluation> byTheOperation,
                         List<AnEvaluation> byWhatTheOptionHolds, List<Long> applications) {}

    private static Asked asked(String body) {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module demo

                behavior ask : (n: Int) -> Int

                behavior g : (n: Int, xs: List<Int>) -> Int
                    depends on ask
                let g (n, xs, ask) = %s
                """.formatted(body), "Main"));
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked("demo")).value()
                .analysisBodies().get("g");
        RuleReadingSource rules = RuleReadings.of(compilation, "demo");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs("demo")).value().get("g");
        Asked out = new Asked(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        walk(analysis.core(), InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies()), rules, out);
        return out;
    }

    private static void walk(Core e, InputReads reads, RuleReadingSource rules, Asked out) {
        if (e instanceof Core.PreservedCall call) {
            for (Core arg : call.args()) {
                Denotation closure = reads.standing(arg, rules.symbols(), rules.newtypes());
                if (Core.withoutStanding(closure.value()) instanceof Core.Block block) {
                    keep(block.body(), closure.at().insideTheClosure(block,
                            ApplicationsOn.of(new Denotation(call, reads))), rules,
                            out.byTheOperation());
                }
            }
            reads.closuresMakingWhatItHolds(call, rules.symbols(), rules.newtypes())
                    .forEach(each -> keep(each.value(), each.at(), rules,
                            out.byWhatTheOptionHolds()));
        }
        ScopeStep.forEachChild(e, (child, step) -> {
            InputReads inside = reads.entering(step, rules.symbols(), rules.newtypes());
            if (step instanceof ScopeStep.Block) {
                keep(child, inside, rules, out.whereItIsWritten());
                long whichever = inside.names().applications().each().stream()
                        .filter(ApplicationsOn.One.Whichever.class::isInstance).count();
                if (whichever > 0) {
                    out.applications().add(whichever);
                }
            }
            walk(child, inside, rules, out);
        });
    }

    /** Keeps which asking {@code e} is, where it is one. */
    private static void keep(Core e, InputReads at, RuleReadingSource rules,
                             List<AnEvaluation> into) {
        if (at.answerAt(e, rules.symbols(), rules.newtypes())
                instanceof InputReads.AnAnswerAt answer) {
            into.add(answer.evaluation());
        }
    }
}
