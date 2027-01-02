package souther.compiler.partition;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * An operation may be handed a closure that was written elsewhere, under names the operation stands
 * outside of. What the closure reads by them is read however the operation's elements are come to.
 */
class AClosureIsReadUnderTheNamesItWasWrittenUnderTest {

    /** One closure written at the call, under a name a block gives, and under a helper's
     *  parameter. The first two read the elements one by one, and the last two read back from what
     *  came out of a walk to what went in. */
    @Test
    void whereverTheClosureIsWritten() {
        Compilation compilation = ACompiledModel.answered("""
                module demo

                let past (o: Int): ((Int) -> Bool) = x -> x > o
                let more (o: Int): ((Int) -> Int) = x -> x + o

                behavior anyHere : (n: Int, xs: List<Int>) -> Bool
                let anyHere (n, xs) = List.any(x -> x > n, xs)
                behavior anyNamed : (n: Int, xs: List<Int>) -> Bool
                let anyNamed (n, xs) = List.any({
                    let o = n
                    x -> x > o
                }, xs)
                behavior anyHelped : (n: Int, xs: List<Int>) -> Bool
                let anyHelped (n, xs) = List.any(past(n), xs)

                behavior mapHere : (n: Int, xs: List<Int>) -> Bool
                let mapHere (n, xs) = List.any(v -> v > 3, List.map(x -> x + n, xs))
                behavior mapNamed : (n: Int, xs: List<Int>) -> Bool
                let mapNamed (n, xs) = List.any(v -> v > 3, List.map({
                    let o = n
                    x -> x + o
                }, xs))
                behavior mapHelped : (n: Int, xs: List<Int>) -> Bool
                let mapHelped (n, xs) = List.any(v -> v > 3, List.map(more(n), xs))
                """);
        for (String use : List.of("any", "map")) {
            List<String> here = linesOf(compilation, use + "Here");
            assertFalse(here.isEmpty(), use);
            assertEquals(here, linesOf(compilation, use + "Named"), use);
            assertEquals(here, linesOf(compilation, use + "Helped"), use);
        }
    }

    private static List<String> linesOf(Compilation compilation, String behavior) {
        return compilation.db().ask(new Adequacy.Boundaries("demo", behavior)).value().stream()
                .map(line -> line.left() + " " + line.value()).toList();
    }
}
