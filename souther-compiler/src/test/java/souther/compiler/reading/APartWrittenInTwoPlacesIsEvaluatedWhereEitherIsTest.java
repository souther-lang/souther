package souther.compiler.reading;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.inputs.ComparedNumbers;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReads;
import souther.compiler.meaning.MeaningsOfABody;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.types.Type;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * An expression holds one node in as many places as its value is used, and a run that evaluates it
 * at any of them evaluates it: where the first of them is on no run says nothing of the others.
 */
class APartWrittenInTwoPlacesIsEvaluatedWhereEitherIsTest {

    private static CoverageNaming naming;
    private static InputReads reads;
    private static Core.If fork;

    @BeforeAll
    static void aForkOnTheInput() {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module w1
                behavior m : (n: Int) -> Int
                let m (n) = if n > 3 then 1 else 0
                """, "Main"));
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked(module)).value()
                .analysisBodies().get("m");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs(module)).value().get("m");
        reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        fork = assertInstanceOf(Core.If.class, Core.withoutStanding(analysis.core()));
        naming = new CoverageNaming(null, rules.symbols(), rules.newtypes(), reads,
                ComparedNumbers.of(inputs.reading(rules)), MeaningsOfABody.NONE);
    }

    /** {@code held}, on no run. */
    private static Core never(Core held) {
        return new Core.If(new Core.Bool(false, Type.BOOL, fork.pos()), held, fork.els(),
                fork.place(), fork.type(), fork.pos());
    }

    private static Core both(Core one, Core other) {
        return new Core.Tuple(List.of(one, other), Type.INT, fork.pos());
    }

    private static Optional<Boolean> evaluated(Core whole) {
        return naming.evaluates(new Denotation(whole, reads), fork.cond());
    }

    @Test
    void onEveryRunWhereOneOfThePlacesIs() {
        assertEquals(Optional.of(true), evaluated(both(never(fork.cond()), fork)));
        assertEquals(Optional.of(true), evaluated(both(fork, never(fork.cond()))));
    }

    @Test
    void onNoRunWhereNoneOfThePlacesIs() {
        assertEquals(Optional.of(false),
                evaluated(both(never(fork.cond()), never(fork))));
    }

    @Test
    void notSaidWhereOnePlaceIsOnNoRunAndTheOtherIsNotRead() {
        Core function = new Core.Block(List.of(), List.of(), fork.cond(), fork.pos());
        assertEquals(Optional.empty(), evaluated(both(never(fork.cond()), function)));
    }
}
