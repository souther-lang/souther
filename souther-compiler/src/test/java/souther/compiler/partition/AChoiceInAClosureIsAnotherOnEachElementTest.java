package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReads;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A choice written in a closure is another choice on each element the closure is applied to, so two
 * of its answers met in one condition are each on an arm, or in a case, of their own. What is
 * stated of the condition is held to what a run answers, worked out here.
 */
class AChoiceInAClosureIsAnotherOnEachElementTest {

    @Test
    void twoAnswersOfOneClosureAreEachOnAnArmOfTheirOwn() {
        Proposition stated = statedOfTwoAnswers("if y > n then y else k", "z < w");

        for (long n = 2; n <= 8; n++) {
            for (long k = 2; k <= 8; k++) {
                long three = 3 > n ? 3 : k;
                long seven = 7 > n ? 7 : k;
                assertEquals(three != seven, holds(stated, Map.of("n", n, "k", k)),
                        "n = " + n + ", k = " + k);
            }
        }
    }

    /** How many a list is taken down to turns on how many there are, a choice nobody wrote. */
    @Test
    void twoAnswersOfOneClosureAreEachInACaseOfTheirOwnSize() {
        Proposition stated = statedOfTwoAnswers("List.take(y, ds)",
                "List.length(z) + 1 < List.length(w)");

        for (long held = 0; held <= 8; held++) {
            assertEquals(Math.min(3, held) + 1 < Math.min(7, held),
                    holds(stated, Map.of("List.length(ds)", held)), "of " + held);
        }
    }

    /** An element is what the closure that made it answers for the value it was handed, wherever a
     *  choice over the element reads it again. */
    @Test
    void aChoiceOverWhatAClosureAnswersIsOfTheValueTheClosureWasHanded() {
        Proposition stated = statedOf(
                "List.any(d -> Int.max(d, 3) < k, List.map(j -> n - j, [0, 1, 2]))");

        for (long n = 2; n <= 8; n++) {
            for (long k = 2; k <= 8; k++) {
                assertEquals(Math.max(n - 2, 3) < k, holds(stated, Map.of("n", n, "k", k)),
                        "n = " + n + ", k = " + k);
            }
        }
    }

    /** What is stated of some two of what a closure answering {@code made} answers for three and
     *  for seven, being {@code compared}. */
    private static Proposition statedOfTwoAnswers(String made, String compared) {
        return statedOf("""
                {
                    let xs = List.map(y -> MADE, [3, 7])
                    List.any(z -> List.any(w -> COMPARED, xs), xs)
                }
                """.replace("MADE", made).replace("COMPARED", compared));
    }

    /** What is stated of a behavior answering {@code body}. */
    private static Proposition statedOf(String body) {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module demo

                behavior g : (n: Int, k: Int, ds: List<Int>) -> Bool
                let g (n, k, ds) =\s""" + body + "\n", "Main"));
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked("demo")).value()
                .analysisBodies().get("g");
        RuleReadingSource rules = RuleReadings.of(compilation, "demo");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs("demo")).value().get("g");
        InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        return Pullback.ofATruth(Core.withoutStanding(analysis.core()), reads,
                inputs.reading(rules)).proposition();
    }

    private static boolean holds(Proposition stated, Map<String, Long> at) {
        return switch (stated) {
            case Proposition.Always always -> always.holds();
            case Proposition.Compared(Relation.Affine(var form, var relation), var held, var _,
                    var _) -> relation.holds(signOf(form, at)) == held;
            case Proposition.All all -> all.parts().stream().allMatch(part -> holds(part, at));
            case Proposition.Any any -> any.parts().stream().anyMatch(part -> holds(part, at));
            default -> throw new AssertionError("not read here: " + stated.spelledOut());
        };
    }

    private static <A extends Quantity> int signOf(LinearForm<A> form, Map<String, Long> at) {
        ExactRatio sum = form.constant();
        for (Map.Entry<A, ExactRatio> term : form.coefs().entrySet()) {
            ExactRatio value = ExactRatio.of(at.get(term.getKey().spelled()));
            sum = exact(sum.plus(exact(term.getValue().times(value))));
        }
        return sum.signum();
    }

    private static ExactRatio exact(ExactAnswer<ExactRatio> answer) {
        if (answer instanceof ExactAnswer.Held<ExactRatio>(var value)) {
            return value;
        }
        throw new AssertionError("small whole numbers are held: " + answer);
    }
}
