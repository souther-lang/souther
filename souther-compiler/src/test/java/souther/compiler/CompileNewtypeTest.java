package souther.compiler;

import net.unit8.raoh.Err;
import net.unit8.raoh.Result;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The explicit newtype form {@code data X = Y} (spec §newtype): a single implicit field {@code value}
 * of type {@code Y}, encoded as bare {@code Y} rather than an object, with an invariant allowed on
 * {@code value}.
 */
class CompileNewtypeTest {

    @Test
    void primitiveNewtypeRoundTripsBare() throws Exception {
        String src = """
                module demo
                data 金額 = Int
                    invariant value >= 0
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());

        // decodes from a bare integer (not an object), keeps it, and encodes back bare
        Object v = Codecs.decoded(loader, "demo.金額", 1500L);
        assertEquals("demo.金額", v.getClass().getName());
        assertEquals(1500L, Codecs.encode(loader, "demo.金額", v));
    }

    @Test
    void primitiveNewtypeInvariantIsChecked() throws Exception {
        String src = """
                module demo
                data 金額 = Int
                    invariant value >= 0
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        // -1 breaks value >= 0, so the decode fails (Raoh Err at the boundary, spec §violation-destination)
        Result<?> r = Codecs.decode(loader, "demo.金額", -1L);
        assertEquals("Err", r.getClass().getSimpleName());
    }

    @Test
    void stringNewtypeRoundTripsBare() throws Exception {
        String src = """
                module demo
                import String ( length )
                data 会員ID = String
                    invariant length(value) > 0
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());

        Object v = Codecs.decoded(loader, "demo.会員ID", "m-01");
        assertEquals("m-01", Codecs.encode(loader, "demo.会員ID", v));
    }

    @Test
    void bracedSingleFieldIsAnObjectNotBare() throws Exception {
        // spec §newtype: newtype-ness is decided by the `= Y` syntax, not the single-field shape. A
        // braced single field `{ value: T }` is always an object `{"value": ...}`, even though it
        // has one primitive field. Only `data X = T` is bare.
        String src = """
                module demo
                data Wrapped = { value: String }
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());

        Object v = Codecs.decoded(loader, "demo.Wrapped", java.util.Map.of("value", "x"));
        Object out = Codecs.encode(loader, "demo.Wrapped", v);
        assertEquals(java.util.Map.of("value", "x"), out, "a braced single field is an object");
    }

    @Test
    void newtypeOverANamedDataDelegatesToItsCodec() throws Exception {
        // spec §newtype: `data X = Y` with a named-data Y wraps Y and reads/writes Y's representation.
        String src = """
                module demo
                data Inner = { a: Int, b: Int }
                data Wrap = Inner
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());

        Object v = Codecs.decoded(loader, "demo.Wrap", java.util.Map.of("a", 1L, "b", 2L));
        assertEquals("demo.Wrap", v.getClass().getName());
        assertEquals(java.util.Map.of("a", 1L, "b", 2L), Codecs.encode(loader, "demo.Wrap", v),
                "the newtype reads and writes the inner object's representation, not `{value: ...}`");
    }

    /**
     * Newtypes over each kind of type whose decoder is handed a {@code Map} — a chain of two over an
     * object, and one over a discriminated sum — and an object holding the outer ones as fields.
     */
    private static final String OVER_WHAT_IS_HANDED_A_MAP = """
            module demo
            data Inner = { a: Int, b: Int }
            data Wrap = Inner
            data Rewrap = Wrap
            data Circle = { r: Int }
            data Square = { side: Int }
            data Shape = Circle | Square
            data Shaped = Shape
            data Holder = { w: Rewrap, s: Shaped }
            """;

    private BytesClassLoader overWhatIsHandedAMap() {
        return new BytesClassLoader(Compiler.compile(OVER_WHAT_IS_HANDED_A_MAP),
                getClass().getClassLoader());
    }

    private static Type inputOfTheDecoder(ClassLoader loader, String className) throws Exception {
        Method factory = Codecs.of(loader.loadClass(className)).getMethod("decoder");
        Type in = ((ParameterizedType) factory.getGenericReturnType()).getActualTypeArguments()[0];
        return in instanceof ParameterizedType p ? p.getRawType() : in;
    }

    private static List<String> issuesOf(Result<?> r) {
        return ((Err<?>) r).issues().asList().stream()
                .map(i -> i.code() + " at " + i.path().toJsonPointer())
                .sorted()
                .toList();
    }

    @Test
    void anObjectsAndADiscriminatedSumsDecodersAreHandedAMap() throws Exception {
        BytesClassLoader loader = overWhatIsHandedAMap();

        assertEquals(List.of(Map.class, Map.class),
                List.of(inputOfTheDecoder(loader, "demo.Inner"), inputOfTheDecoder(loader, "demo.Shape")));
    }

    @Test
    void aNewtypesDecoderIsHandedWhateverArrivesWhateverItWraps() throws Exception {
        BytesClassLoader loader = overWhatIsHandedAMap();

        assertEquals(List.of(Object.class, Object.class, Object.class),
                List.of(inputOfTheDecoder(loader, "demo.Wrap"), inputOfTheDecoder(loader, "demo.Rewrap"),
                        inputOfTheDecoder(loader, "demo.Shaped")));
    }

    @Test
    void newtypesOverAnObjectAndADiscriminatedSumReadWhatTheyWrap() throws Exception {
        BytesClassLoader loader = overWhatIsHandedAMap();
        Map<String, Object> written = Map.of(
                "w", Map.of("a", 1L, "b", 2L),
                "s", Map.of("type", "Circle", "r", 3L));

        Object v = Codecs.decoded(loader, "demo.Holder", written);
        assertEquals(written, Codecs.encode(loader, "demo.Holder", v));
    }

    @Test
    void aValueThatIsNoObjectIsRefusedUnderTheKeyItStandsAt() throws Exception {
        Result<?> r = Codecs.decode(overWhatIsHandedAMap(), "demo.Holder", Map.of("w", 5L, "s", 6L));

        assertEquals(List.of("type_mismatch at /s", "type_mismatch at /w"), issuesOf(r));
    }

    @Test
    void aValueThatIsNoObjectIsRefusedByTheNewtypeOverAnObjectHandedIt() throws Exception {
        Result<?> r = Codecs.decode(overWhatIsHandedAMap(), "demo.Rewrap", 5L);

        assertEquals(List.of("type_mismatch at "), issuesOf(r));
    }

    @Test
    void aValueThatIsNoObjectIsRefusedByTheNewtypeOverASumHandedIt() throws Exception {
        Result<?> r = Codecs.decode(overWhatIsHandedAMap(), "demo.Shaped", 5L);

        assertEquals(List.of("type_mismatch at "), issuesOf(r));
    }

    @Test
    void newtypeOverASumDelegatesToItsDiscriminator() throws Exception {
        // spec §newtype: when Y is a sum, X's representation is Y's own — here an enumeration's name.
        String src = """
                module demo
                data 管理職
                data 一般社員
                data 役職 = 管理職 | 一般社員
                data 権限不足 = 役職
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());

        Object v = Codecs.decoded(loader, "demo.権限不足", "管理職");
        assertEquals("demo.権限不足", v.getClass().getName());
        assertEquals("管理職", Codecs.encode(loader, "demo.権限不足", v));
    }
}
