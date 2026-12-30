package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * A comparison of values the source wrote out, one part of which is not read, is a comparison of
 * no input in that part as it is in the whole: the measuring takes it as that and goes on.
 *
 * <p>The element is compared with nought on one application and with what a fold answers on the
 * next, which no reading follows to a place of the input because it comes from none.
 */
class APartOfAComparisonThatStoppedNowhereIsAboutNoInputTest {

    @Test
    void theModelIsMeasured() {
        var compilation = ACompiledModel.answered("""
                module Main
                let ones = List.map(x -> 1, [2])
                let h (a: Int) : Int = if a >= 0 then a else 1
                let folded = List.fold((a, e) -> if e < e then 0 else a, 2, ones)
                behavior t : (b: Bool) -> Int
                let t (b) = if b then 1
                    else h(Option.withDefault(folded, List.find(x -> 2 == x, [0, folded])))
                """);

        assertNotNull(compilation.db().ask(new Adequacy.Coverage("Main")).value().get("t"));
    }
}
