package souther.compiler;

import java.util.List;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a temporal holds is the type's rule and not the decoder path's.
 *
 * <p>The refinements were emitted where a field's leaf was built, and a map key spelled its own
 * parse beside it — so a `Time` under a key admitted `09:00:00.5`, which the same `Time` at a field
 * refused. A rule that changes with the way in is not the type's rule, and the value that got
 * through is one nothing downstream can tell from the value that was sent.
 *
 * <p>Walked over both paths for both refusals rather than sampled. The all-primitives round-trip in
 * {@link ATemporalIsBuiltFromThePartsAModelHoldsTest} goes through fields only, which is exactly why
 * it did not catch this.
 *
 * <p>The paths walked are the ones this compiler builds the parse for: a JSON field, a map key from
 * every source, and the runner's own decoders, which read a top-level argument and were a third
 * copy of the policy until they were made to read the one table ({@code TemporalRule}).
 *
 * <p>The bare-value decoders are walked too. Raoh's own factory parses a {@code String} inside
 * itself, so the decoder class asks the language first ({@code __date} and its siblings) and hands
 * a real temporal to Raoh as it was; which text those admit, spelling by spelling, is held in
 * {@link ATemporalTextIsTheLanguagesAndNotTheParsersTest}.
 */
class ATemporalHoldsTheSameRuleAtEveryPathTest {

    private static final String AT_A_FIELD = """
            module demo

            data In = { t: Time, dt: DateTime, at: Instant }
            data Out = { n: Int }

            behavior pass : (i: In) -> Out constructs Out
            let pass (i) = Out { n = Time.hour(i.t) }
            """;

    private static final String UNDER_A_KEY = """
            module demo

            data In = { t: Map<Time, Int>, dt: Map<DateTime, Int>, at: Map<Instant, Int> }
            data Out = { n: Int }

            behavior pass : (i: In) -> Out constructs Out
            let pass (i) = Out { n = Map.size(i.t) }
            """;

    /** A fraction of a second is refused at a field and under a key alike. */
    @Test
    void aTimeOfDayIsHeldToTheSecondWhereverItArrives() throws Exception {
        for (String[] field : new String[][] {{"t", "09:00:00.5"}, {"dt", "2026-07-01T09:00:00.123"}}) {
            assertRefused(AT_A_FIELD, field[0], field[1], "holds no fraction of a second");
            assertRefusedKey(field[0], field[1], "holds no fraction of a second");
        }
    }

    /** So is a leap second, which `Instant.parse` would otherwise answer as the second before. */
    @Test
    void aLeapSecondIsRefusedWhereverItArrives() throws Exception {
        assertRefused(AT_A_FIELD, "at", "2026-06-30T23:59:60Z", "names a leap second");
        assertRefusedKey("at", "2026-06-30T23:59:60Z", "names a leap second");
    }

    private static void assertRefused(String model, String field, String text, String says)
            throws Exception {
        net.unit8.raoh.Result<?> r = decoded(model, fieldsWith(field, text));
        assertTrue(!r.isOk(), field + "=" + text + " must not be admitted at a field");
        assertTrue(String.valueOf(r).contains(says), "at a field: " + r);
        assertRefusedJson(model, field, text, says);
    }

    /** The JSON path, where this compiler builds the parse out of Raoh's string leaf. */
    private static void assertRefusedJson(String model, String field, String text, String says)
            throws Exception {
        BytesClassLoader loader = load(model);
        JsonNode node = MAPPER.valueToTree(fieldsWith(field, text));
        net.unit8.raoh.Result<?> r = Codecs.decode(loader, "demo.In", "jsonDecoder", node);
        assertTrue(!r.isOk(), field + "=" + text + " must not be admitted at a JSON field");
        assertTrue(String.valueOf(r).contains(says), "at a JSON field: " + r);
    }

    private static void assertRefusedKey(String field, String text, String says) throws Exception {
        net.unit8.raoh.Result<?> r = decoded(UNDER_A_KEY, keysWith(field, text));
        assertTrue(!r.isOk(), field + "=" + text + " must not be admitted under a key");
        assertTrue(String.valueOf(r).contains(says), "under a key: " + r);
    }

    /** Every field filled with something the type takes, then the one under test replaced. */
    private static Map<String, Object> fieldsWith(String field, String text) {
        return replaced(Map.of("t", "09:00:00", "dt", "2026-07-01T09:00:00",
                "at", "2026-07-01T09:00:00Z"), field, text);
    }

    private static Map<String, Object> keysWith(String field, String text) {
        Map<String, Object> raw = fieldsWith(field, text);
        return Map.of("t", Map.of(raw.get("t"), 1L), "dt", Map.of(raw.get("dt"), 1L),
                "at", Map.of(raw.get("at"), 1L));
    }

    private static Map<String, Object> replaced(Map<String, Object> base, String key, Object value) {
        return base.keySet().stream().collect(java.util.stream.Collectors.toMap(
                k -> k, k -> k.equals(key) ? value : base.get(k)));
    }

    /**
     * {@code souther run}, whose decoders are built in Java rather than emitted.
     *
     * <p>A top-level argument does not go through a data's generated decoder, so this is where the
     * rules went missing next: a bare {@code Time} took {@code 09:00:00.5} and a bare {@code Instant}
     * took a leap second, both refused a field away. Walked over a bare position and a top-level map
     * for each, because those are the two shapes the runner builds a decoder for.
     */
    @Test
    void theRunnerReadsATopLevelArgumentUnderTheSameRules() throws Exception {
        String module = "demo";
        String source = """
                module demo

                data Out = { n: Int }

                behavior atATime : (t: Time) -> Out constructs Out
                let atATime (t) = Out { n = Time.hour(t) }

                behavior atAMoment : (dt: DateTime) -> Out constructs Out
                let atAMoment (dt) = Out { n = 1 }

                behavior atAnInstant : (at: Instant) -> Out constructs Out
                let atAnInstant (at) = Out { n = 1 }

                behavior keyedByTime : (m: Map<Time, Int>) -> Out constructs Out
                let keyedByTime (m) = Out { n = Map.size(m) }
                """;

        for (String[] refused : new String[][] {
                {"atATime", "\"09:00:00.5\"", "holds no fraction of a second"},
                {"atAMoment", "\"2026-07-01T09:00:00.123\"", "holds no fraction of a second"},
                {"atAnInstant", "\"2026-06-30T23:59:60Z\"", "names a leap second"},
                {"keyedByTime", "{\"09:00:00.5\": 1}", "holds no fraction of a second"}}) {
            List<String> said = Crossing.messagesOf(
                    Crossing.refusalOf(source, module, refused[0], refused[1]));
            assertTrue(said.stream().anyMatch(m -> m.contains(refused[2])),
                    refused[0] + " must not take " + refused[1] + ": " + said);
        }

        for (String[] taken : new String[][] {
                {"atATime", "\"09:00:00\""},
                {"atAMoment", "\"2026-07-01T09:00:00\""},
                {"atAnInstant", "\"2026-07-01T09:00:00Z\""},
                {"keyedByTime", "{\"09:00:00\": 1}"}}) {
            assertTrue(Crossing.of(source, module, taken[0], taken[1]).contains("\"n\""),
                    taken[0] + " must still take " + taken[1]);
        }
    }


    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static BytesClassLoader load(String model) {
        return new BytesClassLoader(Compiler.compile(model),
                ATemporalHoldsTheSameRuleAtEveryPathTest.class.getClassLoader());
    }

    private static net.unit8.raoh.Result<?> decoded(String model, Map<String, Object> input)
            throws Exception {
        return Codecs.decode(load(model), "demo.In", input);
    }

}
