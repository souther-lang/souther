package souther.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import souther.cli.CliProcess.Ran;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code souther query} writes one JSON document on its output and nothing else there, and writes
 * none where it has nothing true to say: a question it does not have, a name that names nothing,
 * a model that does not compile.
 *
 * <p>A tool reads the output as the document. A line of anything else on it is a document that does
 * not parse, and a document written for a model with an error is one a tool takes for the whole
 * model.
 */
class AQueryAnswersWithOneDocumentAndNothingBesideItTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String MODEL = """
            module probe.query

            data Item = { id: Int }
            data Done
            data Skipped

            behavior check : (item: Item) -> Bool

            behavior decide : (item: Item) -> Done | Skipped
                depends on check
            let decide (item, check) = if check(item) then Done else Skipped

            behavior other : (item: Item) -> Done
            let other (item) = Done
            """;

    @Test
    void theOutputIsTheDocumentOfEveryBehavior() throws Exception {
        Ran ran = query(MODEL, "calls");
        assertEquals(0, ran.code(), ran.err());
        JsonNode document = JSON.readTree(ran.out());
        assertEquals(1, document.get("schemaVersion").asInt());
        assertEquals(List.of("check", "decide", "other"), behaviorsOf(document));
    }

    @Test
    void aBehaviorNamedIsTheOnlyOneAnsweredFor() throws Exception {
        Ran ran = query(MODEL, "calls", "--behavior", "decide");
        assertEquals(0, ran.code(), ran.err());
        JsonNode document = JSON.readTree(ran.out());
        assertEquals(List.of("decide"), behaviorsOf(document));
        JsonNode calls = document.get("behaviors").get(0).get("calls");
        assertEquals("sequence", calls.get("kind").asString());
        assertEquals("check", calls.get("of").get(0).get("behavior").asString());
        assertEquals("choice", calls.get("of").get(1).get("kind").asString());
    }

    @Test
    void aNameThatNamesNothingIsRefusedWithNoDocument() throws Exception {
        Ran ran = query(MODEL, "calls", "--behavior", "nobody");
        assertEquals(2, ran.code(), ran.err());
        assertEquals("", ran.out());
        assertTrue(ran.err().contains("nobody"), ran.err());
    }

    @Test
    void aQuestionThisDoesNotHaveIsRefusedAndNamesTheOnesItHas() throws Exception {
        Ran ran = query(MODEL, "paths");
        assertEquals(2, ran.code(), ran.err());
        assertEquals("", ran.out());
        assertTrue(ran.err().contains("`paths`") && ran.err().contains("calls"), ran.err());
    }

    @Test
    void aModelWithAnErrorIsAnsweredNothing() throws Exception {
        Ran ran = query(MODEL.replace("then Done else Skipped", "then Done else Missing"), "calls");
        assertEquals(1, ran.code(), ran.err());
        assertEquals("", ran.out());
        assertFalse(ran.err().isBlank(), "what is wrong with the source is said");
    }

    @Test
    void aCallOfAnotherModulesBehaviorNamesThatModuleAndWhereItsBodyComesFrom() throws Exception {
        Path directory = Files.createTempDirectory("souther-query");
        Path stock = directory.resolve("stock.sou");
        Files.writeString(stock, """
                module probe.stock

                data Item = { id: Int }

                behavior lookUp : (item: Item) -> Bool

                behavior isKept : (item: Item) -> Bool
                    depends on lookUp
                let isKept (item, lookUp) = lookUp(item)
                """);
        Path orders = directory.resolve("orders.sou");
        Files.writeString(orders, """
                module probe.orders

                import probe.stock ( Item, lookUp, isKept )

                data Done
                data Skipped

                behavior decide : (item: Item) -> Done | Skipped
                    depends on lookUp, isKept
                let decide (item, lookUp, isKept) =
                    if lookUp(item) then (if isKept(item) then Done else Skipped) else Skipped
                """);

        Ran ran = CliInProcess.run("query", "calls", "--module", "probe.orders",
                stock.toString(), orders.toString());

        assertEquals(0, ran.code(), ran.err());
        JsonNode document = JSON.readTree(ran.out());
        assertEquals(List.of("decide"), behaviorsOf(document));
        JsonNode calls = document.get("behaviors").get(0).get("calls");
        JsonNode supplied = calls.get("of").get(0);
        assertEquals(List.of("probe.stock", "lookUp", "injected"), List.of(
                supplied.get("module").asString(), supplied.get("behavior").asString(),
                supplied.get("implementation").asString()));
        JsonNode written = calls.get("of").get(1).get("arms").get(0).get("then").get("of").get(0);
        assertEquals(List.of("probe.stock", "isKept", "implemented"), List.of(
                written.get("module").asString(), written.get("behavior").asString(),
                written.get("implementation").asString()));
        assertEquals("probe.orders", document.get("behaviors").get(0).get("module").asString());
        assertTrue(document.get("sources").has(supplied.get("at").get("sourceId").asString()),
                () -> "the place of a call is in a source the document names: " + document);
    }

    private static List<String> behaviorsOf(JsonNode document) {
        List<String> out = new ArrayList<>();
        document.get("behaviors").forEach(each -> out.add(each.get("behavior").asString()));
        return out;
    }

    private static Ran query(String model, String... args) throws Exception {
        Path file = Files.createTempDirectory("souther-query").resolve("model.sou");
        Files.writeString(file, model);
        List<String> line = new ArrayList<>(List.of("query"));
        line.addAll(List.of(args));
        line.add(file.toString());
        return CliInProcess.run(line.toArray(String[]::new));
    }
}
