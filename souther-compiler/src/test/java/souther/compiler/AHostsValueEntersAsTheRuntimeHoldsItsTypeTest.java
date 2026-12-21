package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.runtime.ConstraintViolation;
import souther.runtime.PersistentHashSet;
import souther.runtime.PersistentVector;
import souther.runtime.Result;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A value Java hands a generated class as a value of a declared type enters as the runtime holds
 * that type, whatever the type is and not only where it reaches a {@code String}: a collection is
 * the runtime's own and compares by the language's equality, nothing Java still holds reaches into
 * it, and a {@code null} or a value of another type is refused.
 */
class AHostsValueEntersAsTheRuntimeHoldsItsTypeTest {

    private static final String MODULE = """
            module demo

            data Bag = { s: Set<Decimal> }

            data Order = { lines: List<Int> } invariant List.length(lines) >= 1

            data Alarm = { at: Time }

            behavior count : (b: Bag) -> Int
            let count (b) = Set.size(b.s)

            behavior total : (xs: List<Int>) -> Int
            let total (xs) = List.length(xs)
            """;

    @Test
    void twoDecimalsJavaHoldsApartAndTheLanguageCallsOneAreOneMember() throws Exception {
        ClassLoader loader = loaded(MODULE);
        Set<Object> host = new HashSet<>(List.of(new BigDecimal("1.0"), new BigDecimal("1.00")));
        Object bag = built(construct(loader, "demo.Bag", Set.class, host));

        assertInstanceOf(PersistentHashSet.class, read(bag, "s"));
        assertEquals(1L, Codecs.apply(Emitted.behavior(loader, "demo", "count").getConstructor().newInstance(), bag));
    }

    @Test
    void whatJavaDoesToItsListAfterwardsDoesNotReachTheConstructedValue() throws Exception {
        ClassLoader loader = loaded(MODULE);
        List<Object> lines = new ArrayList<>(List.of(7L));
        Object order = built(construct(loader, "demo.Order", List.class, lines));
        lines.clear();

        assertInstanceOf(PersistentVector.class, read(order, "lines"));
        assertEquals(List.of(7L), read(order, "lines"));
    }

    @Test
    void aNullFieldIsRefused() throws Exception {
        ClassLoader loader = loaded(MODULE);
        assertRefused(() -> construct(loader, "demo.Order", List.class, null));
    }

    @Test
    void aTimeHoldingAFractionOfASecondIsRefused() throws Exception {
        ClassLoader loader = loaded(MODULE);
        assertRefused(() -> construct(loader, "demo.Alarm", LocalTime.class, LocalTime.of(9, 30, 0, 1)));
    }

    @Test
    void anElementOfAnotherTypeHandedToApplyIsRefused() throws Exception {
        ClassLoader loader = loaded(MODULE);
        Object total = Emitted.behavior(loader, "demo", "total").getConstructor().newInstance();
        ConstraintViolation refused = assertThrows(ConstraintViolation.class,
                () -> Codecs.apply(total, List.of("not a number")));
        assertTrue(refused.getMessage().contains("java.lang.Long"), refused.getMessage());
    }

    private static final String INJECTED = """
            module demo

            data Out = { v: String }

            behavior source : () -> String

            behavior run : (unused: Bool) -> Out constructs Out
                depends on source

            let run (unused, source) = Out { v = source() }
            """;

    private static final String ANSWERING_NULL = """
            package demo;
            public final class SourceImpl extends $Behavior.Source {
                public String apply() {
                    return null;
                }
            }
            """;

    @Test
    void anInjectedBehaviorsNullAnswerIsRefused() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(INJECTED));
        classes.put("demo.SourceImpl", Subclasses.compile(classes, "demo.SourceImpl", ANSWERING_NULL));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Class<?> source = Emitted.behaviorInterface(loader, "demo", "source");
        Object impl = loader.loadClass("demo.SourceImpl").getConstructor().newInstance();
        Object run = Emitted.behaviorInterface(loader, "demo", "run").getMethod("bind", source).invoke(null, impl);

        assertThrows(ConstraintViolation.class, () -> Codecs.apply(run, true));
    }

    private ClassLoader loaded(String module) {
        return new BytesClassLoader(Compiler.compile(module), getClass().getClassLoader());
    }

    private static Object construct(ClassLoader loader, String type, Class<?> field, Object value)
            throws Exception {
        Method construct = loader.loadClass(type).getMethod("__construct", field);
        try {
            return construct.invoke(null, value);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException thrown) {
                throw thrown;
            }
            throw e;
        }
    }

    private static Object built(Object constructed) {
        return assertInstanceOf(Result.Ok.class, constructed).value();
    }

    private static Object read(Object value, String field) throws Exception {
        return value.getClass().getMethod(field).invoke(value);
    }

    private interface Throwing {
        void run() throws Exception;
    }

    private static void assertRefused(Throwing construction) {
        assertThrows(ConstraintViolation.class, construction::run);
    }
}
