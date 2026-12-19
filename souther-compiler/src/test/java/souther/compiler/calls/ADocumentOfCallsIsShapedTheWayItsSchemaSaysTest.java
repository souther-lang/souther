package souther.compiler.calls;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.DocumentShape;
import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Compilation;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The document {@code souther query calls} writes has the keys the schema shipped beside it
 * declares, and the schema's words are the ones a document is written in.
 *
 * <p>The schema and the writer are two accounts of one document. The model here reaches every kind
 * of node and every way an arm is taken, so each of them is walked against the schema, and the
 * words met are held to the words the schema lists — a kind the writer gained and the schema did
 * not is one of them.
 */
class ADocumentOfCallsIsShapedTheWayItsSchemaSaysTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String MODEL = """
            module probe.document

            data Item = { id: Int }
            data Stock = { value: Int }
            data Positive = { value: Int }
                invariant value > 0
            data Missing
            data Gone
            data Done
            data Skipped

            behavior lookUp : (item: Item) -> Stock | Missing | Gone
            behavior check : (item: Item) -> Bool

            behavior every : (item: Item, items: List<Item>) -> Done | Skipped
                depends on lookUp, check
            let every (item, items, lookUp, check) =
                if Positive { value = item.id } as positive then
                    match lookUp(item) with
                        | Missing -> Skipped
                        | Stock | Gone ->
                            if List.length(List.filter(i -> check(i), items)) > 0 && check(item)
                                then Done else Skipped
                else Skipped

            behavior handsBack : (item: Item) -> Item
            let handsBack (item) = item
            """;

    private static JsonNode document;

    @BeforeAll
    static void written() {
        Compilation model = ACompiledModel.checks(Compilation.ofSource(MODEL, "Main"));
        document = JSON.readTree(CallsDocument.of(model, null, null)
                .json(SourceRendering.namedByIdentity(model.texts())));
    }

    @Test
    void theDocumentHasTheKeysTheSchemaDeclares() {
        DocumentShape.Read read = DocumentShape.of(document, schema());
        assertTrue(read.objects() > 20, () -> "the model reaches the document: " + read.objects());
        assertEquals(List.of(), read.wrong(), "what the schema shipped beside this refuses");
    }

    @Test
    void theModelReachesEveryKindTheSchemaNamesAndTheDocumentWritesNoOther() {
        Set<String> written = new LinkedHashSet<>();
        kinds(document.get("behaviors"), written);
        Set<String> declared = new LinkedHashSet<>();
        constantsUnder(schema(), "kind", declared);
        assertEquals(declared, written, "the kinds a document is written in and the schema's");
    }

    @Test
    void aBehaviorWithNoLetIsAnEntryWithNoCalls() {
        JsonNode entry = entry("lookUp");
        assertEquals("injected", entry.get("implementation").asString());
        assertTrue(entry.get("calls") == null, () -> "what was written: " + entry);
        assertEquals("implemented", entry("every").get("implementation").asString());
    }

    @Test
    void aPlaceIsALineAndAColumnOfASourceTheDocumentNames() {
        JsonNode at = entry("every").get("calls").get("at");
        assertNotNull(at, () -> "the first choice says where it is: " + entry("every"));
        // The `if` the body of `every` opens with.
        assertEquals(18, at.get("line").asInt());
        assertTrue(document.get("sources").has(at.get("sourceId").asString()),
                () -> "the source a place names is in the table: " + document.get("sources"));
    }

    private static JsonNode entry(String behavior) {
        for (JsonNode each : document.get("behaviors")) {
            if (each.get("behavior").asString().equals(behavior)) {
                return each;
            }
        }
        throw new AssertionError("no entry for " + behavior + " in " + document);
    }

    private static void kinds(JsonNode node, Set<String> into) {
        if (node.isObject() && node.has("kind")) {
            into.add(node.get("kind").asString());
        }
        node.forEach(child -> kinds(child, into));
    }

    /** Every word the schema says a key named {@code key} is, wherever it declares one. */
    private static void constantsUnder(JsonNode node, String key, Set<String> into) {
        JsonNode properties = node.get("properties");
        if (properties != null && properties.has(key) && properties.get(key).has("const")) {
            into.add(properties.get(key).get("const").asString());
        }
        node.forEach(child -> constantsUnder(child, key, into));
    }

    private static JsonNode schema() {
        try (InputStream in =
                     CallsDocument.class.getResourceAsStream(CallsDocument.SCHEMA_RESOURCE)) {
            assertNotNull(in, CallsDocument.SCHEMA_RESOURCE + " ships beside the compiler");
            return JSON.readTree(in);
        } catch (IOException cannotRead) {
            throw new UncheckedIOException(cannotRead);
        }
    }
}
