package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * An attached file's rows and definitions are read against the model, and the model against nothing
 * of theirs — so editing the file works out no expansion and no check of a body of the model again.
 *
 * <p>Observed as the questions the store works out after the edit. A name the model may not write is
 * one half of the two being apart; the other is that what the model's bodies are read against does
 * not move when the file beside it does.
 */
class EditingAFixtureChecksNoBodyOfTheModelAgainTest {

    private static final String MODEL = """
            module beside.rows exposing ( Amount, echo )

            data Amount = { n: Int, m: Int }
                invariant n >= least

            let least = 0

            let doubled (n: Int) = n * 2

            let climbing (n: Int, xs: List<Int>): Int =
                List.fold((acc, x) -> acc + x, n, xs)

            behavior echo : (x: Amount) -> Amount
                constructs Amount
            let echo (x) =
                if x.n > 10 then x else Amount { n = doubled(x.n) + climbing(least, [ 1 ]), m = x.m }

            behavior other : (x: Amount) -> Int
            let other (x) = doubled(x.m)
            """;

    private static final String ROWS = """
            examples for beside.rows

            let base = Amount { n = 11, m = 1 }

            let built (n: Int): Amount = Amount { n = n, m = doubled(1) }

            example echo
                | "unchanged" : (base) -> Amount { n = 11, m = 1 }
                | "built" : (built(12)) -> built(12)
            """;

    /** What the definitions of the model are: every other name a question here is asked of is a
     *  row's, or an entry's. */
    private static final Set<String> THE_MODELS =
            Set.of("echo", "other", "doubled", "climbing", "least");

    /** Every kind of edit an attached file takes, made at once: an expected value, the value a row
     *  names, the body of a builder, and a value and a builder added. */
    private static final String ROWS_EDITED = """
            examples for beside.rows

            let base = Amount { n = 11, m = 0 + 1 }

            let built (n: Int): Amount = Amount { n = n, m = doubled(2) }

            let moreOfOne = Amount { n = 12, m = 1 }

            let more (n: Int): Amount = built(n + 1)

            example echo
                | "unchanged" : (base) -> Amount { n = 11, m = 0 + 1 }
                | "built" : (built(12)) -> built(12)
            """;

    /** The edit of the model after it is what keeps the empty answer from being that of a store that
     *  works nothing out again whatever moved. */
    @Test
    void whateverIsEditedInTheAttachedFile() {
        Compilation c = Compilation.ofDocuments(sources(MODEL, ROWS), Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        ACompiledModel.compiles(c);
        assertEquals(Set.of(), workedOutAgain(c, sources(MODEL, ROWS_EDITED)));
        assertNotEquals(Set.of(), workedOutAgain(c,
                sources(MODEL.replace("n * 2", "n * 3"), ROWS_EDITED)));
    }

    /** The questions about one definition of the model that are worked out again once the sources
     *  read as {@code edited}. */
    private static Set<String> workedOutAgain(Compilation c, Map<String, String> edited) {
        Set<String> again = new TreeSet<>();
        c.update(edited, Set.of(), TestDay.DATE);
        c.db().tell(new Answering() {
            @Override
            public void started(Key<?> key) {
                String of = theModelsDefinition(key);
                if (of != null) {
                    again.add(key.getClass().getSimpleName() + " " + of);
                }
            }

            @Override
            public void finished(Key<?> key) {
            }

            @Override
            public void startedOn(String module, String behavior) {
            }

            @Override
            public void finishedOn(String module, String behavior) {
            }
        });
        ACompiledModel.compiles(c);
        return again;
    }

    /** The definition of the model {@code key} is about, or null where it is about a row's, or about
     *  the module. */
    private static String theModelsDefinition(Key<?> key) {
        return switch (key) {
            case Bodies.LoweredBody(String _, var fn) when THE_MODELS.contains(fn.text()) ->
                    fn.text();
            case Bodies.BodyForInvariantDischarge(String _, String fn)
                    when THE_MODELS.contains(fn) -> fn;
            case Bodies.CheckedBehavior(String _, String behavior) -> behavior;
            case Bodies.AnalysisTemplate(String _, String value)
                    when THE_MODELS.contains(value) -> value;
            case Bodies.RecursionAtACall(String _, String fn) when THE_MODELS.contains(fn) -> fn;
            default -> null;
        };
    }

    private static Map<String, String> sources(String model, String rows) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("model.sou", model);
        byId.put("rows.sou", rows);
        return byId;
    }
}
