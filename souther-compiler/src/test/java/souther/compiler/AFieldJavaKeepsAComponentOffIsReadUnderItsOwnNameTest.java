package souther.compiler;

import net.unit8.raoh.Err;
import net.unit8.raoh.Result;
import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A field called what a no-argument method of {@code Object} is called is a field like any other
 * to the model, and on the class it is written with {@code $} after its name: Java keeps a record
 * component off those eight names (spec §jvm-product).
 *
 * <p>One name on the class for the component, the field behind it and the accessor, on the class
 * and on the interface of a sum every case of which holds the field, and the model's own name
 * everywhere that is not the class: what a model reads, the key a codec writes, the path a decoder
 * reports and what {@code toString} prints.
 */
class AFieldJavaKeepsAComponentOffIsReadUnderItsOwnNameTest {

    private static final String MODULE = """
            module demo exposing ( Odd, Hashed, Round, Square, Shape, total, hashOf )

            data Odd =
                { clone: Int, finalize: Int, getClass: Int, hashCode: Int
                , notify: Int, notifyAll: Int, toString: String, wait: Int }

            data Hashed = { hashCode: Int }
            data Round = { ...Hashed, radius: Int }
            data Square = { ...Hashed }
            data Shape = Round | Square

            behavior total : (odd: Odd) -> Int
            let total (odd) =
                odd.clone + odd.finalize + odd.getClass + odd.hashCode
                    + odd.notify + odd.notifyAll + odd.wait

            behavior hashOf : (shape: Shape) -> Int
            let hashOf (shape) = shape.hashCode

            behavior next : (hashed: Hashed) -> Hashed constructs Hashed
            let next (hashed) = Hashed { hashCode = hashed.hashCode + 1 }

            example next
              | "a row builds the field and reads it back" :
                  (Hashed { hashCode = 1 }) -> Hashed { hashCode = 2 }
            """;

    private static final String CALLER = """
            package caller;

            import demo.Odd;
            import demo.Round;
            import demo.Shape;
            import java.util.Map;
            import net.unit8.raoh.Ok;
            import net.unit8.raoh.Path;

            public final class Caller {
                public static Odd odd(Map<String, Object> written) {
                    return ((Ok<Odd>) Odd.$Codec.decoder().decode(written, Path.ROOT)).value();
                }

                public static String accessors(Odd odd) {
                    return odd.clone$() + " " + odd.finalize$() + " " + odd.getClass$() + " "
                            + odd.hashCode$() + " " + odd.notify$() + " " + odd.notifyAll$() + " "
                            + odd.toString$() + " " + odd.wait$();
                }

                public static String pattern(Odd odd) {
                    return switch (odd) {
                        case Odd(long clone, long finalize, long getClass, long hashCode,
                                 long notify, long notifyAll, String toString, long wait) ->
                                clone + " " + finalize + " " + getClass + " " + hashCode + " "
                                        + notify + " " + notifyAll + " " + toString + " " + wait;
                    };
                }

                public static long shared(Map<String, Object> written) {
                    Shape shape = ((Ok<Round>) Round.$Codec.decoder().decode(written, Path.ROOT))
                            .value();
                    return shape.hashCode$();
                }
            }
            """;

    private static final Map<String, Object> WRITTEN = Map.of(
            "clone", 1L, "finalize", 2L, "getClass", 3L, "hashCode", 4L,
            "notify", 5L, "notifyAll", 6L, "toString", "seven", "wait", 8L);

    private static BytesClassLoader loader;
    private static Class<?> caller;
    private static Object odd;

    @BeforeAll
    static void compiled() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(MODULE));
        classes.put("caller.Caller", Subclasses.compile(classes, "caller.Caller", CALLER));
        loader = new BytesClassLoader(classes,
                AFieldJavaKeepsAComponentOffIsReadUnderItsOwnNameTest.class.getClassLoader());
        caller = loader.loadClass("caller.Caller");
        odd = caller.getMethod("odd", Map.class).invoke(null, WRITTEN);
    }

    @Test
    void javaReadsEachThroughItsAccessorAndBindsEachInARecordPattern() throws Exception {
        Class<?> type = loader.loadClass("demo.Odd");

        assertEquals("1 2 3 4 5 6 seven 8", caller.getMethod("accessors", type).invoke(null, odd));
        assertEquals("1 2 3 4 5 6 seven 8", caller.getMethod("pattern", type).invoke(null, odd));
    }

    @Test
    void theComponentTheFieldAndTheAccessorAreOneName() throws Exception {
        Class<?> type = loader.loadClass("demo.Odd");
        List<String> components = new ArrayList<>();
        for (RecordComponent each : type.getRecordComponents()) {
            components.add(each.getName());
            assertEquals(each.getName(), each.getAccessor().getName());
            assertEquals(each.getType(), type.getDeclaredField(each.getName()).getType());
        }

        assertEquals(List.of("clone$", "finalize$", "getClass$", "hashCode$", "notify$",
                "notifyAll$", "toString$", "wait$"), components);
    }

    /** A field every case of a sum holds is read off the sum's interface under the same name. */
    @Test
    void theSumAndItsCasesReadASharedFieldUnderOneName() throws Exception {
        assertEquals(9L, caller.getMethod("shared", Map.class)
                .invoke(null, Map.of("hashCode", 9L, "radius", 1L)));
        assertEquals(9L, Codecs.apply(
                Emitted.behaviorInterface(loader, "demo", "hashOf").getMethod("of").invoke(null),
                Codecs.decoded(loader, "demo.Square", Map.of("hashCode", 9L))));
    }

    @Test
    void theModelAndTheCodecsKeepTheNameTheModelGave() throws Exception {
        assertEquals(29L, Codecs.apply(
                Emitted.behaviorInterface(loader, "demo", "total").getMethod("of").invoke(null),
                odd));
        assertEquals(WRITTEN, Codecs.encode(loader, "demo.Odd", odd));
        Map<String, Object> wrong = new HashMap<>(WRITTEN);
        wrong.put("hashCode", "four");
        Result<?> refused = Codecs.decode(loader, "demo.Odd", wrong);
        assertEquals("/hashCode", assertInstanceOf(Err.class, refused).issues().asList()
                .getFirst().path().toString());
    }

    /** What a value is, compared as and printed as is the value's own, with the fields under the
     *  names the model gave them. */
    @Test
    void theMethodsOfObjectStayTheValuesOwn() throws Exception {
        Object same = caller.getMethod("odd", Map.class).invoke(null, WRITTEN);

        assertEquals(odd, same);
        assertEquals(odd.hashCode(), same.hashCode());
        assertEquals("Odd[clone=1, finalize=2, getClass=3, hashCode=4, notify=5, notifyAll=6,"
                + " toString=seven, wait=8]", odd.toString());
    }
}
