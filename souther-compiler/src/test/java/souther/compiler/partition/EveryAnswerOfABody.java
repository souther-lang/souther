package souther.compiler.partition;

import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.ScopeStep;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.List;

/**
 * A reading of the input of one behavior that has been asked after its body, with the answers it
 * keeps.
 */
record EveryAnswerOfABody(AnalysisBody analysis, InputReading read, InputReads reads,
                          RuleReadingSource rules) {

    private static EveryAnswerOfABody unasked(Compilation compilation, String behavior) {
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked(module)).value()
                .analysisBodies().get(behavior);
        InputDomain inputs =
                compilation.db().ask(new Adequacy.Inputs(module)).value().get(behavior);
        return new EveryAnswerOfABody(analysis, inputs.reading(rules),
                InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                        inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                        inputs.dependencies()), rules);
    }

    /** Asked what each value the body binds a name to states, a truth each of them, and what it
     *  turns on, holding and failing, where every one of the names is bound. */
    static EveryAnswerOfABody ofTheTruthsItNames(Compilation compilation, String behavior) {
        EveryAnswerOfABody asked = unasked(compilation, behavior);
        List<Core> truths = new ArrayList<>();
        Core at = asked.analysis.core();
        InputReads[] under = {asked.reads};
        while (at instanceof Core.LetIn let) {
            truths.add(let.value());
            ScopeStep.forEachChild(let, (child, step) -> {
                if (child == let.body()) {
                    under[0] = under[0].entering(step, asked.rules.symbols(),
                            asked.rules.newtypes());
                }
            });
            at = let.body();
        }
        truths.forEach(truth -> {
            Pullback.Pulled stated = Pullback.ofATruth(truth, under[0], asked.read);
            stated.turnsOn();
            stated.proposition().denied();
        });
        return asked;
    }

    /** Asked what each condition states, and what lines each comparison draws. */
    static EveryAnswerOfABody ofItsLines(Compilation compilation, String behavior) {
        EveryAnswerOfABody asked = unasked(compilation, behavior);
        MeaningsOfABodyReading.of(asked.analysis, () -> asked.read, asked.reads,
                asked.rules.symbols(), asked.rules.newtypes());
        ComparisonReadings.of(behavior, asked.analysis, asked.read, asked.reads,
                ComparisonWitnesses.AtComparisons.NONE);
        return asked;
    }
}
