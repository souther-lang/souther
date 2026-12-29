package souther.compiler;

import net.unit8.raoh.Err;
import net.unit8.raoh.Issue;
import net.unit8.raoh.Ok;
import net.unit8.raoh.Path;
import net.unit8.raoh.Result;
import net.unit8.raoh.decode.Decoder;
import souther.compiler.generated.JsonBoundary;
import souther.compiler.types.TextRule;
import souther.runtime.Admissions;
import souther.runtime.Strings;
import souther.runtime.TextAdmission;
import souther.runtime.ViolationReason;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A decoder says an admission as a failure at the path (spec §what-a-string-holds), and the two
 * places that build one, a generated class and {@link JsonBoundary}, say it the same way.
 *
 * <p>What a decoder does with each admission is asked of the step that reads one. Each refusal is
 * Raoh's one code with a message of its own, at the path it was read at. That text past the bound
 * comes to the step is asked on a {@link ShortRuntime}, and so is what the same text is where a Java
 * caller hands it over.
 */
class TextWithNoPlaceIsRefusedByEveryDecoderTheSameWayTest {

    private static final Path AT = Path.ROOT.append("s");

    private static final TextAdmission[] ADMISSIONS = {
            new TextAdmission.Admitted("a"), new TextAdmission.NotText(0), new TextAdmission.NoPlace()};

    private static Result<String> generated(TextAdmission admission) throws Exception {
        ClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data V = { s: String }
                """), TextWithNoPlaceIsRefusedByEveryDecoderTheSameWayTest.class.getClassLoader());
        Method text = Codecs.decoder(loader, "demo.V").getClass()
                .getDeclaredMethod("__text", TextAdmission.class, Path.class);
        text.setAccessible(true);
        @SuppressWarnings("unchecked")
        Result<String> result = (Result<String>) text.invoke(null, admission, AT);
        return result;
    }

    private static Issue issueOf(Result<?> result) {
        return assertInstanceOf(Err.class, result).issues().asList().get(0);
    }

    @Test
    void aGeneratedDecoderSaysWhatAnAdmissionWas() throws Exception {
        assertEquals(new Ok<>("a"), generated(ADMISSIONS[0]));
        Issue halfAPair = issueOf(generated(ADMISSIONS[1]));
        Issue noPlace = issueOf(generated(ADMISSIONS[2]));
        assertEquals(TextRule.REFUSED, halfAPair.code());
        assertEquals(TextRule.REFUSED, noPlace.code());
        assertEquals(TextRule.HALF_A_PAIR, halfAPair.message());
        assertEquals(TextRule.NO_PLACE, noPlace.message());
        assertEquals("/s", noPlace.path().toJsonPointer());
    }

    /** The second is two code points as it is written and three once canonical. */
    private static final List<String> PAST_TWO = List.of("abc", "\u01d6\u0323");

    @Test
    void aGeneratedDecoderReadsTextPastTheBoundAsTextWithNoPlace() throws Exception {
        Decoder<Object, ?> decoder = Codecs.decoder(new ShortRuntime(Strings.LONGEST_TEXT,
                Compiler.compile("""
                        module demo

                        data V = { s: String }
                        """)), "demo.V");
        assertInstanceOf(Ok.class, decoder.decode(Map.of("s", "ab"), Path.ROOT));
        for (String text : PAST_TWO) {
            Issue issue = issueOf(decoder.decode(Map.of("s", text), Path.ROOT));
            assertEquals(TextRule.REFUSED, issue.code());
            assertEquals(TextRule.NO_PLACE, issue.message());
            assertEquals("/s", issue.path().toJsonPointer());
        }
    }

    @Test
    void aHostsTextPastTheBoundIsNoValueOfItsType() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Strings.LONGEST_TEXT, Map.of());
        assertEquals("ab", runtime.call(Admissions.class, "text", "ab"));
        for (String text : PAST_TWO) {
            assertEquals(ViolationReason.NOT_ADMITTED.name(),
                    runtime.reason(Admissions.class, "text", text));
        }
    }

    @Test
    void theRunnersReadingSaysItTheSameWay() throws Exception {
        for (TextAdmission admission : ADMISSIONS) {
            Result<String> generated = generated(admission);
            Result<String> read = JsonBoundary.textOf(admission, AT);
            if (generated instanceof Ok<String> ok) {
                assertEquals(ok, read);
            } else {
                Issue expected = issueOf(generated);
                Issue actual = issueOf(read);
                assertEquals(expected.code(), actual.code());
                assertEquals(expected.message(), actual.message());
                assertEquals(expected.path().toJsonPointer(), actual.path().toJsonPointer());
            }
        }
    }
}
