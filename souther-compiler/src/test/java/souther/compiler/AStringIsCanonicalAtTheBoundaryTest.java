package souther.compiler;

import net.unit8.raoh.Err;
import net.unit8.raoh.Ok;
import net.unit8.raoh.Path;
import net.unit8.raoh.Result;
import net.unit8.raoh.decode.Decoder;

import org.junit.jupiter.api.Test;

import net.unit8.raoh.Issue;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Text that came from outside is canonicalized to NFC before anything reads it.
 *
 * <p>Unicode calls two forms of the same characters canonically equivalent — {@code が} as one code
 * point and as か plus a combining mark are the same text. Souther compares strings by their code
 * points, so without canonicalizing, the same name typed on two machines is two values: two `Map`
 * keys, two `Set` members, `==` false, and a length bound that depends on the sender's keyboard.
 * macOS filenames, some clipboard paths and some IMEs deliver the decomposed form.
 *
 * <p>The fix is that values are canonical, not that comparison ignores the difference. Ignoring it in
 * the comparison would leave `String.length` seeing something a comparison does not, which is a worse
 * incoherence than the one it closes. So the two places text arrives — a decoder, and a literal in a
 * source file — canonicalize, and everything downstream is ordinary comparison.
 *
 * <p>NFC and not NFKC: compatibility folding turns ① into 1 and a half-width kana into a full-width
 * one, which is a different claim than "these are the same characters".
 */
class AStringIsCanonicalAtTheBoundaryTest {

    /** か + a combining voiced sound mark: two code points, reading as one kana. Written as
     *  escapes because the two forms are the same glyph and an editor would silently pick one. */
    private static final String GA_NFD = "\u304b\u3099";
    /** The same kana as one code point. */
    private static final String GA_NFC = "\u304c";

    private static final String MODULE = """
            module demo

            data In = { s: String }
            data Out = Int

            behavior calc : (i: In) -> Out constructs Out

            let calc (i) = Out(%s)
            """;

    private static long number(String expr, String input) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE.formatted(expr)),
                AStringIsCanonicalAtTheBoundaryTest.class.getClassLoader());
        Object in = Codecs.decoded(loader, "demo.In", Map.of("s", input));
        Object behavior = Emitted.behavior(loader, "demo", "calc").getDeclaredConstructor().newInstance();
        return (long) Codecs.encode(loader, "demo.Out", Codecs.apply(behavior, in));
    }

    @Test
    void theTwoFormsAreDifferentStringsToTheJvm() {
        // The premise. If these were equal there would be nothing to fix, and the rest of this class
        // would pass without the boundary doing anything.
        assertNotEquals(GA_NFD, GA_NFC);
        assertEquals(2, GA_NFD.codePointCount(0, GA_NFD.length()));
        assertEquals(1, GA_NFC.codePointCount(0, GA_NFC.length()));
        assertEquals(GA_NFC, Normalizer.normalize(GA_NFD, Normalizer.Form.NFC));
    }

    @Test
    void bothFormsBecomeTheSameValue() throws Exception {
        // Equality is the point, not length. A domain that keys a Map or a Set by this text gets one
        // entry rather than two.
        String expr = "if i.s == \"" + GA_NFC + "\" then 1 else 0";
        assertEquals(1L, number(expr, GA_NFD), "a decomposed input equals the composed literal");
        assertEquals(1L, number(expr, GA_NFC));
    }

    @Test
    void aLengthBoundNoLongerDependsOnTheSendersKeyboard() throws Exception {
        ClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data V = String
                    invariant String.length(value) <= 1
                """), getClass().getClassLoader());
        Decoder<Object, ?> dec = Codecs.decoder(loader, "demo.V");

        assertTrue(dec.decode(GA_NFC, Path.ROOT) instanceof Ok, "composed: one character");
        assertTrue(dec.decode(GA_NFD, Path.ROOT) instanceof Ok,
                "decomposed: the same one character, so the same answer");
    }

    @Test
    void twoKeysThatCanonicalizeTogetherAreADecodeFailure() throws Exception {
        // A Set may collapse them — canonically equivalent text is one element — but a map would lose
        // the first key's value to the second with nothing said. So it fails at the key.
        ClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data V = { m: Map<String, Int> }
                """), getClass().getClassLoader());

        Map<String, Object> both = new LinkedHashMap<>();
        both.put(GA_NFC, 1L);
        both.put(GA_NFD, 2L);
        Result<?> r = Codecs.decoder(loader, "demo.V").decode(Map.of("m", both), Path.ROOT);

        assertTrue(r instanceof Err, "two keys, one text: the second value would replace the first");
        Issue issue = ((Err<?>) r).issues().asList().get(0);
        assertEquals("duplicate_key", issue.code());

        // One of them alone is fine, so the failure is the collision and not the character.
        assertTrue(Codecs.decoder(loader, "demo.V").decode(Map.of("m", Map.of(GA_NFD, 2L)), Path.ROOT)
                instanceof Ok);
    }
}
