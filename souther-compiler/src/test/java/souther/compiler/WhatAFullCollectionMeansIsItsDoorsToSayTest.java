package souther.compiler;

import net.unit8.raoh.Err;
import net.unit8.raoh.Issue;
import net.unit8.raoh.Ok;
import net.unit8.raoh.Path;
import net.unit8.raoh.Result;
import net.unit8.raoh.decode.Decoder;
import souther.compiler.generated.JsonBoundary;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.MapRule;
import souther.runtime.Admissions;
import souther.runtime.Capacity;
import souther.runtime.ConstraintViolation;
import souther.runtime.Lists;
import souther.runtime.Maps;
import souther.runtime.Sets;
import souther.runtime.ViolationReason;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A collection given one element more than it holds is an answer with no place where an operation was
 * filling it, a value that is none of its type where a host handed it over, and a failure at a path
 * where a decoder was reading a map (spec §what-a-collection-holds) — whatever the elements are, and
 * so whichever way the runtime holds them.
 *
 * <p>No test fills a collection of two billion, so the runtime asked here is the one this repository
 * builds with its bound written as {@link #MOST}, loaded apart. Every part of it sees that bound, as
 * every part of the runtime sees its own: a bound given to one call would leave out the parts that
 * read it for themselves. The bound is found by its number, so what else the runtime holds to the
 * same number is shortened too: how many bits a host's whole number is built with. Nothing asked
 * here does arithmetic.
 */
class WhatAFullCollectionMeansIsItsDoorsToSayTest {

    private static final long MOST = 2;

    /** Three texts of one hash, which a map keeps in one bucket, and three of three. */
    private static final List<Object> COLLIDING = List.of("AaAa", "BBBB", "AaBB");
    private static final List<Object> APART = List.of("a", "b", "c");

    private static final Function<Object, Object> AS_IT_IS = Function.identity();

    /** This repository's classes, the runtime's bound rewritten, and {@code generated} beside them. */
    private static final class ShortRuntime extends ClassLoader {

        private final Map<String, ClassFileImage> generated;

        ShortRuntime(Map<String, ClassFileImage> generated) {
            super(WhatAFullCollectionMeansIsItsDoorsToSayTest.class.getClassLoader());
            this.generated = generated;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded != null) {
                    return loaded;
                }
                if (generated.containsKey(name)) {
                    byte[] bytes = generated.get(name).bytes();
                    return defineClass(name, bytes, 0, bytes.length);
                }
                return name.startsWith("souther.") ? again(name) : super.loadClass(name, resolve);
            }
        }

        /** The class of that name defined here too, from the artifact it is in, whose version is
         *  what generated code asks of the runtime it is on. */
        private Class<?> again(String name) throws ClassNotFoundException {
            Class<?> theirs = getParent().loadClass(name);
            try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                if (in == null) {
                    throw new ClassNotFoundException(name);
                }
                byte[] bytes = in.readAllBytes();
                if (name.startsWith("souther.runtime.")) {
                    bytes = shortened(bytes);
                }
                return defineClass(name, bytes, 0, bytes.length, theirs.getProtectionDomain());
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }

        private static byte[] shortened(byte[] bytes) {
            ClassFile files = ClassFile.of();
            CodeTransform bound = (code, element) -> {
                if (element instanceof ConstantInstruction constant
                        && constant.constantValue().equals(Capacity.MOST_ELEMENTS)) {
                    code.loadConstant(MOST);
                } else {
                    code.with(element);
                }
            };
            return files.transformClass(files.parse(bytes), ClassTransform.transformingMethodBodies(bound));
        }

        /** What the runtime's static {@code method} of {@code owner} taking so many arguments
         *  answers. */
        Object call(Class<?> owner, String method, Object... arguments) throws Exception {
            Method found = Arrays.stream(loadClass(owner.getName()).getMethods())
                    .filter(m -> m.getName().equals(method) && Modifier.isStatic(m.getModifiers())
                            && m.getParameterCount() == arguments.length)
                    .findFirst().orElseThrow();
            return found.invoke(null, arguments);
        }

        /** The name of the reason that call ends the run for. */
        String reason(Class<?> owner, String method, Object... arguments) throws Exception {
            Throwable thrown = assertThrows(InvocationTargetException.class,
                    () -> call(owner, method, arguments), owner.getSimpleName() + "." + method)
                    .getCause();
            assertEquals(ConstraintViolation.class.getName(), thrown.getClass().getName(),
                    thrown::toString);
            return thrown.getClass().getMethod("reason").invoke(thrown).toString();
        }
    }

    private static Map<Object, Object> each(List<Object> keys) {
        Map<Object, Object> out = new LinkedHashMap<>();
        keys.forEach(key -> out.put(key, 1L));
        return out;
    }

    @Test
    void aHostsCollectionPastTheBoundIsNoValueOfItsType() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Map.of());
        String refused = ViolationReason.NOT_ADMITTED.name();
        for (List<Object> three : List.of(APART, COLLIDING)) {
            assertEquals(refused, runtime.reason(Admissions.class, "list", AS_IT_IS, three));
            assertEquals(refused,
                    runtime.reason(Admissions.class, "set", AS_IT_IS, new HashSet<>(three)));
            assertEquals(refused,
                    runtime.reason(Admissions.class, "map", AS_IT_IS, AS_IT_IS, each(three)));
        }
    }

    /** What is counted is what is let in: two elements the language calls one are one. */
    @Test
    void aHostsSetIsCountedAsTheLanguageHoldsIt() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Map.of());
        Set<Object> host = new HashSet<>(List.of(
                new BigDecimal("1.0"), new BigDecimal("1.00"), new BigDecimal("2"),
                new BigDecimal("2.0")));
        assertEquals(4, host.size());
        assertEquals(2, ((Set<?>) runtime.call(Admissions.class, "set", AS_IT_IS, host)).size());
    }

    @Test
    void anOperationsAnswerPastTheBoundHasNoPlace() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Map.of());
        String noPlace = ViolationReason.REQUIRED_FORM_HAS_NO_PLACE.name();
        for (List<Object> three : List.of(APART, COLLIDING)) {
            List<Object> two = three.subList(0, 2);
            Object last = three.get(2);
            Object set = runtime.call(Sets.class, "fromList", two);
            Object map = runtime.call(Maps.class, "insert", two.get(1), 1L, runtime.call(Maps.class,
                    "insert", two.get(0), 1L, runtime.call(Maps.class, "empty")));

            assertEquals(noPlace, runtime.reason(Lists.class, "append", two, last));
            assertEquals(noPlace, runtime.reason(Lists.class, "concat", two, List.of(last)));
            assertEquals(noPlace, runtime.reason(Sets.class, "fromList", three));
            assertEquals(noPlace, runtime.reason(Sets.class, "insert", last, set));
            assertEquals(noPlace, runtime.reason(Sets.class, "union", set,
                    runtime.call(Sets.class, "fromList", List.of(last))));
            assertEquals(noPlace, runtime.reason(Maps.class, "insert", last, 1L, map));

            // a key a full collection holds is not one more
            assertEquals(set, runtime.call(Sets.class, "insert", two.get(1), set));
            assertEquals(Map.of(two.get(0), 1L, two.get(1), 2L),
                    runtime.call(Maps.class, "insert", two.get(1), 2L, map));
        }
        assertEquals(noPlace, runtime.reason(Lists.class, "rangeInclusive", 1L, 3L));
    }

    /** A map being filled is as it was where it refused a key: it asks before it changes. */
    @Test
    void aMapThatRefusedAKeyDoesNotHoldIt() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Map.of());
        for (List<Object> three : List.of(APART, COLLIDING)) {
            Object filling = runtime.call(Maps.class, "builder");
            runtime.call(Maps.class, "put", filling, three.get(0), 1L);
            runtime.call(Maps.class, "put", filling, three.get(1), 1L);
            assertEquals(ViolationReason.REQUIRED_FORM_HAS_NO_PLACE.name(),
                    runtime.reason(Maps.class, "put", filling, three.get(2), 1L));
            assertEquals("NO_PLACE",
                    runtime.call(Maps.class, "admission", filling, three.get(2), 1L).toString());
            assertEquals("SAME_KEY",
                    runtime.call(Maps.class, "admission", filling, three.get(1), 2L).toString());

            assertEquals(each(three.subList(0, 2)), runtime.call(Maps.class, "sealed", filling));
        }
    }

    private static final Path AT = Path.ROOT.append("m");

    /** One issue at the map however many keys follow the first it has no place for, and the issues
     *  of the keys before that one. */
    private static void refusesPastTheBound(Function<Map<Object, Object>, Result<?>> decode) {
        assertInstanceOf(Ok.class, decode.apply(each(APART.subList(0, 2))));
        for (List<Object> keys : List.of(APART, COLLIDING, List.<Object>of("a", "b", "c", "d"))) {
            assertEquals(List.of(List.of(MapRule.REFUSED, MapRule.NO_PLACE, "/m")),
                    said(decode.apply(each(keys))));
        }
        // the first two of these are one text once canonical
        assertEquals(List.of(
                        List.of(MapRule.DUPLICATE_KEY, MapRule.DUPLICATE_KEY_MESSAGE, "/m/か\u3099"),
                        List.of(MapRule.REFUSED, MapRule.NO_PLACE, "/m")),
                said(decode.apply(each(List.of("\u304c", "か\u3099", "b", "c")))));
    }

    private static List<List<String>> said(Result<?> result) {
        return assertInstanceOf(Err.class, result).issues().asList().stream()
                .map(WhatAFullCollectionMeansIsItsDoorsToSayTest::said).toList();
    }

    private static List<String> said(Issue issue) {
        return List.of(issue.code(), issue.message(), issue.path().toJsonPointer());
    }

    @Test
    void aGeneratedDecoderReportsAMapPastTheBoundAtTheMap() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Compiler.compile("""
                module demo

                data V = { m: Map<String, Int> }
                """));
        Decoder<Object, ?> decoder = Codecs.decoder(runtime, "demo.V");
        refusesPastTheBound(entries -> decoder.decode(Map.of("m", entries), Path.ROOT));
    }

    @Test
    void theRunnersReadingReportsItTheSameWay() throws Exception {
        ShortRuntime runtime = new ShortRuntime(Map.of());
        Class<?> boundary = runtime.loadClass(JsonBoundary.class.getName());
        Method text = boundary.getDeclaredMethod("text");
        Method rekey = boundary.getDeclaredMethod("rekey", Decoder.class, Map.class, Path.class);
        assertTrue(text.trySetAccessible() && rekey.trySetAccessible());
        Object keys = text.invoke(null);
        refusesPastTheBound(entries -> {
            try {
                return (Result<?>) rekey.invoke(null, keys, entries, AT);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }
}
