package souther.compiler.report;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.DocumentShape;
import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A report says how the rows about a helper ended, and what it says of the behaviors beside it is
 * what it says without them.
 */
class RowsOfAHelperAreReportedAndMeasureNothingTest {

    /** The behavior's one row takes the helper's `then`, so its `else` and the value at the line
     *  are owed a row; a row about the helper goes through both. */
    private static final String MODEL = """
            module demo

            let large (n: Int): Bool = if n > 10 then true else false

            behavior sizeOf : (n: Int) -> Bool
            let sizeOf (n) = large(n)

            example sizeOf
                | "far above" : (50) -> true
            """;

    private static final String ROWS = """

            example large
                | "below" : (3) -> false
                | "at the line" : (10) -> true
                | (11) -> <?>
            """;

    @Test
    void theDocumentSaysHowEachRowOfAHelperEndedAndNothingElseOfTheModuleMoves() {
        JsonNode without = document(measured(List.of(), MODEL));
        JsonNode with = document(measured(List.of("E1905"), MODEL + ROWS));
        DocumentShape.assertShapedLikeTheSchema(with);

        JsonNode helpers = module(with).get("helpers");
        assertEquals(1, helpers.size());
        JsonNode large = helpers.get(0);
        assertEquals("large", large.get("name").asString());
        assertEquals(3, large.get("rows").asInt());
        assertEquals(1, large.get("rowsThatHold").asInt());
        assertEquals("at the line",
                large.get("rowsThatDoNotHold").get(0).get("name").asString());
        assertEquals(0, large.get("rowsNotDecided").size());
        assertEquals(3, large.get("rowsOwingAnAnswer").get(0).get("ordinal").asInt());

        assertFalse(module(without).has("helpers"));
        for (String each : List.of("status", "behaviors", "declarations", "incompleteness")) {
            assertEquals(module(without).get(each), module(with).get(each), each);
        }
        assertEquals("not_satisfied", without.get("adequacy").asString());
        assertEquals(without.get("adequacy"), with.get("adequacy"));
    }

    @Test
    void thePageCountsThemAndEndsOnTheOneThatDoesNotHold() {
        Compilation compilation = measured(List.of("E1905"), MODEL + ROWS);
        String page = page(compilation, AdequacyReport.of(compilation));

        assertTrue(page.contains("""
                  large                    helper        rows 3 holding 1, 1 with no answer written
                """), page);
        assertTrue(page.endsWith("""
                1 row does not hold:
                  large at the line (0:13:7)
                """), page);
    }

    /** A reader who named a behavior is shown that behavior, and a helper's row is a row of none. */
    @Test
    void aReportOfOneBehaviorShowsNoHelper() {
        Compilation compilation = measured(List.of("E1905"), MODEL + ROWS);
        AdequacyReport one = AdequacyReport.of(compilation).only(null, "sizeOf");

        assertEquals(List.of(), one.helperRowsThatDoNotHold());
        assertFalse(page(compilation, one).contains("helper  "));
    }

    @Test
    void aModuleOfHelpersAloneIsReportedWithNothingOwed() {
        Compilation compilation = measured(List.of(), """
                module demo

                let inc (x: Int) = x + 1

                example inc
                    | "tiny" : (0) -> 1
                """);
        AdequacyReport report = AdequacyReport.of(compilation);

        assertEquals(AdequacyReport.AdequacyStatus.SATISFIED, report.adequacy());
        assertEquals(List.of(), report.findings());
        assertTrue(page(compilation, report).contains("rows 1 holding 1"));
    }

    private static Compilation measured(List<String> refused, String model) {
        Compilation compilation = Compilation.ofSource(model, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        return ACompiledModel.refusedWith(refused, compilation);
    }

    private static String page(Compilation compilation, AdequacyReport report) {
        return report.humanInEnglish(SourceRendering.namedByIdentity(compilation.texts()));
    }

    private static JsonNode document(Compilation compilation) {
        return JsonMapper.builder().build().readTree(AdequacyReport.of(compilation)
                .json(SourceRendering.namedByIdentity(compilation.texts())));
    }

    private static JsonNode module(JsonNode root) {
        return root.get("modules").get(0);
    }
}
