package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.Type;
import souther.runtime.ConstraintViolation;
import souther.runtime.Result;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Every kind of member a host hands a typed value to lets that value in as the runtime holds its
 * type, or refuses it: a decimal enters as a {@code BigDecimal} and nothing else, and a
 * {@code null} or a decimal of a class a host made is refused. The kinds are the rows of
 * {@link EveryMemberAHostCanNameIsOneOfFiveKindsTest} it calls typed ingress, and each is a door
 * here; a row with no door, or a door with no row, is a failure of this test.
 *
 * <p>One type is enough to ask the doors: what a door does with a value is the walk of its type
 * ({@code Admission}), the same for every door, and {@link AValueOfEveryKindOfTypeIsLetInAsItsTypeTest}
 * asks that walk of every kind of type. What this asks is that each door takes that walk at all.
 */
class EveryDoorLetsInWhatItIsHandedAsTheRuntimeHoldsItTest {

    private static final String MODULE = """
            module doors exposing ( Amount, price, add, quote, source, run, rate, rated, ratedEach )

            data Amount = { v: Decimal }

            behavior price : (d: Decimal) -> Decimal
            let price (d) = d

            behavior add : (a: Decimal, b: Decimal) -> Decimal
            let add (a, b) = a + b

            behavior quote : (d: Decimal) -> Amount | Decimal
            let quote (d) = d

            behavior source : () -> Amount
                constructs Amount

            behavior run : (d: Decimal) -> Amount
                depends on source
            let run (d, source) = source()

            behavior rate : () -> Decimal

            behavior rated : (d: Decimal) -> Decimal
                depends on rate
            let rated (d, rate) = rate()

            behavior ratedEach : (ds: List<Decimal>) -> List<Decimal>
                depends on rate
            let ratedEach (ds, rate) = List.map((d) -> rate(), ds)
            """;

    /** Java implementations of the injected behaviors, each handing on what the test put in
     *  {@code handed}. */
    private static final String HOSTS = """
            package doors;
            public final class Hosts {
                public static Object handed;
                public static final class Source extends $Behavior.Source {
                    public Amount apply() {
                        return $construct$Declared$doors$Amount((java.math.BigDecimal) handed);
                    }
                }
                public static final class Rate extends $Behavior.Rate {
                    public java.math.BigDecimal apply() {
                        return (java.math.BigDecimal) handed;
                    }
                }
            }
            """;

    /** A decimal a host can make, whose arithmetic and equality are its own to say. */
    private static final class AHostsDecimal extends BigDecimal {
        private static final long serialVersionUID = 1L;

        AHostsDecimal(String value) {
            super(value);
        }
    }

    /** A door: hands it a decimal and answers the decimal the domain then holds. */
    private interface Door {
        Object through(@Nullable BigDecimal handed) throws Throwable;
    }

    private static Object unwrapped(Method method, @Nullable Object on, Object... args)
            throws Throwable {
        try {
            return method.invoke(on, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static Object field(Object value, String name) throws Exception {
        return value.getClass().getMethod(name).invoke(value);
    }

    private static Method applyTaking(Class<?> of, int arity) {
        return Arrays.stream(of.getMethods())
                .filter(m -> m.getName().equals("apply") && m.getParameterCount() == arity
                        && Arrays.stream(m.getParameterTypes()).noneMatch(p -> p == Object.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError(of + " has no typed apply of " + arity));
    }

    /** The doors, by the row of the table each is a member of. */
    private static Map<String, List<Door>> doors(ClassLoader loader) throws Exception {
        Class<?> amount = loader.loadClass("doors.Amount");
        Class<?> hosts = loader.loadClass("doors.Hosts");
        Object price = Emitted.behaviorInterface(loader, "doors", "price").getMethod("of")
                .invoke(null);
        Object add = Emitted.behaviorInterface(loader, "doors", "add").getMethod("of").invoke(null);
        Class<?> bridge = loader.loadClass(Emitted.bridgeCase("doors", Type.Prim.DECIMAL));
        Object run = Emitted.behaviorInterface(loader, "doors", "run").getMethod("bind",
                        Emitted.behaviorInterface(loader, "doors", "source"))
                .invoke(null, loader.loadClass("doors.Hosts$Source").getConstructor().newInstance());
        Object rated = Emitted.behaviorInterface(loader, "doors", "rated").getMethod("bind",
                        Emitted.behaviorInterface(loader, "doors", "rate"))
                .invoke(null, loader.loadClass("doors.Hosts$Rate").getConstructor().newInstance());
        Object ratedEach = Emitted.behaviorInterface(loader, "doors", "ratedEach").getMethod("bind",
                        Emitted.behaviorInterface(loader, "doors", "rate"))
                .invoke(null, loader.loadClass("doors.Hosts$Rate").getConstructor().newInstance());

        Map<String, List<Door>> out = new LinkedHashMap<>();
        out.put("lets in each field and runs the invariants", List.of(d -> field(
                assertInstanceOf(Result.Ok.class, unwrapped(amount.getMethod("__construct",
                        BigDecimal.class), null, d)).value(), "v")));
        out.put("lets in the member it holds", List.of(d -> field(unwrappedNew(bridge, d), "value")));
        out.put("lets in what it is handed", List.of(
                d -> Codecs.apply(price, d),
                d -> unwrapped(applyTaking(add.getClass(), 2), add, d, BigDecimal.ZERO)));
        out.put("an implementation lets in what it is handed; what Java answers an injected"
                + " behavior with is let in where it is called", List.of(d -> {
                    hosts.getField("handed").set(null, d);
                    return Codecs.apply(rated, BigDecimal.ONE);
                }, d -> {
                    // Called from inside a lambda, which holds the behavior it was handed.
                    hosts.getField("handed").set(null, d);
                    return ((List<?>) Codecs.apply(ratedEach, List.of(BigDecimal.ONE))).getFirst();
                }));
        out.put("builds a declared output through its __construct", List.of(d -> {
            hosts.getField("handed").set(null, d);
            return field(Codecs.apply(run, BigDecimal.ONE), "v");
        }));
        return out;
    }

    private static Object unwrappedNew(Class<?> of, @Nullable BigDecimal value) throws Throwable {
        try {
            return of.getConstructor(BigDecimal.class).newInstance(value);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Test
    void everyDoorLetsInADecimalAsOneAndRefusesNullAndADecimalAHostMade() throws Exception {
        Map<String, ClassFileImage> classes = Compiler.compile(MODULE);
        Path dir = Subclasses.beside(classes, "doors.Hosts", HOSTS);
        try (URLClassLoader loader = new URLClassLoader(new URL[] {dir.toUri().toURL()},
                getClass().getClassLoader())) {
            Map<String, List<Door>> doors = doors(loader);
            assertEquals(EveryMemberAHostCanNameIsOneOfFiveKindsTest.typedIngress(),
                    new TreeSet<>(doors.keySet()),
                    "a kind of typed ingress with no door here, or a door of no kind");

            List<String> wrong = new ArrayList<>();
            for (Map.Entry<String, List<Door>> row : doors.entrySet()) {
                for (int i = 0; i < row.getValue().size(); i++) {
                    Door door = row.getValue().get(i);
                    String named = row.getKey() + " #" + i;
                    try {
                        Object held = door.through(new BigDecimal("1.5"));
                        if (held == null || held.getClass() != BigDecimal.class
                                || ((BigDecimal) held).compareTo(new BigDecimal("1.5")) != 0) {
                            wrong.add(named + ": let a decimal in as " + held);
                        }
                    } catch (Throwable e) {
                        wrong.add(named + ": refused a decimal: " + e);
                    }
                    refuses(door, null, named + ": null", wrong);
                    refuses(door, new AHostsDecimal("1.5"), named + ": a host's decimal", wrong);
                }
            }
            assertEquals(List.of(), wrong);
        }
    }

    private static void refuses(Door door, @Nullable BigDecimal handed, String named,
                                List<String> wrong) {
        try {
            wrong.add(named + " let in as " + door.through(handed));
        } catch (ConstraintViolation e) {
            assertSame(ConstraintViolation.class, e.getClass());
        } catch (Throwable e) {
            wrong.add(named + " stopped with " + e + " rather than a refusal");
        }
    }
}
