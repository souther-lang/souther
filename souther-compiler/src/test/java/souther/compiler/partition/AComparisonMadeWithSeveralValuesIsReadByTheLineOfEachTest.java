package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.check.RuleReadings;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Adequacy;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * One comparison evaluated with several values draws a line at each of them, and how it came out
 * with one value is which side of that value's line the row is on. Read by the line of another, a
 * combination some row makes is one no row could.
 */
class AComparisonMadeWithSeveralValuesIsReadByTheLineOfEachTest {

    @Test
    void aPositionBetweenTheTwoValuesIsACombinationOfItsOwn() {
        var compilation = ACompiledModel.compiles(Compiler.analyzedModules(List.of("""
                module m exposing (t)

                behavior t : (p: Int) -> Int

                let t (p) = List.sum(List.map(x -> if p > x + 1 then 1 else 2, [ 1, 5 ]))
                """), ModulePath.EMPTY, new ArrayList<>(), Adequacy.Asked.fullReport()));
        MeasuredInput.MeasuredAxes axes = MeasuredInput.of("t",
                compilation.db().ask(new Adequacy.Inputs("m")).value().get("t")
                        .reading(RuleReadings.of(compilation, "m")),
                compilation.db().ask(new Adequacy.Divided("m", "t")).value()).axes();

        long combinations = InteractionCells.of(
                        compilation.db().ask(new Adequacy.Meets("m")).value().get("t")
                                .interactions(),
                        axes, Budgets.generation().cellsPerGroup())
                .groups().stream().mapToLong(GenerationFixtures::combinationsOf).sum();

        assertEquals(3, combinations, "past both, between them, and past neither");
    }
}
