package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.Type;
import souther.runtime.ConstraintViolation;
import souther.runtime.Option;
import souther.runtime.PersistentHashMap;
import souther.runtime.PersistentHashSet;
import souther.runtime.PersistentVector;
import souther.runtime.Result;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A value of every kind of type a host hands over enters as the runtime holds that type, or is
 * refused: through a data's {@code __construct}, one field of each kind, each handed what it holds
 * and what it must not. Every kind of {@link Type} — each case of its sealed hierarchy, each
 * primitive one by one — is a row here: one a field holds, or one no crossing holds, with the
 * reason. A kind added to {@code Type} is a row this does not have, and it fails.
 *
 * <p>What each door does with what it is handed is this same walk of the type, and
 * {@link EveryDoorLetsInWhatItIsHandedAsTheRuntimeHoldsItTest} asks that each door takes it.
 */
class AValueOfEveryKindOfTypeIsLetInAsItsTypeTest {

    private static final String MODULE = """
            module kinds exposing ( All, Circle, Square, Shape, give, took )

            data Circle = { r: Int }
            data Square = { side: Int }
            data Shape = Circle | Square

            data All = { n: Int, flag: Bool, dec: Decimal, text: String, day: Date, clock: Time,
                         stamp: DateTime, instant: Instant, circle: Circle, shape: Shape,
                         xs: List<Decimal>, members: Set<Decimal>, maybe: Option<Decimal>,
                         table: Map<String, Int>, deep: List<Map<String, Option<Set<Decimal>>>> }

            behavior give : () -> Circle | Decimal

            behavior took : (b: Bool) -> Circle | Decimal
                depends on give
            let took (b, give) = give()
            """;

    /** An anonymous union is written only as what a behavior answers, so a host hands one over
     *  as the answer of an injected behavior: this one answers what the test put in
     *  {@code handed}. */
    private static final String HOST_SOURCE = """
            package kinds;
            public final class Hosts {
                public static Object handed;
                public static final class Give extends $Behavior.Give {
                    public $Behavior.Give.Result apply() {
                        return ($Behavior.Give.Result) handed;
                    }
                }
            }
            """;

    /** The door a row's values are handed through where it is not a field of {@code All}. */
    private static final String ANSWERED = "the answer of an injected behavior";

    /** A decimal a host can make, whose arithmetic and equality are its own to say. */
    private static final class AHostsDecimal extends BigDecimal {
        private static final long serialVersionUID = 1L;

        AHostsDecimal(String value) {
            super(value);
        }
    }

    private static final BigDecimal HOSTS = new AHostsDecimal("1.5");

    private static BigDecimal dec(String value) {
        return new BigDecimal(value);
    }

    /** What a value handed over is held as once it is let in. */
    private record Let(@Nullable Object handed, Predicate<Object> held) {}

    /**
     * One kind of type: the field that holds it, what that field lets in, and what it refuses — or,
     * where {@code field} is null, why no crossing holds a value of it.
     */
    private record Row(String kind, @Nullable String field, List<Let> lets,
                       List<@Nullable Object> refuses, String why) {

        static Row held(String kind, String field, List<Let> lets, List<@Nullable Object> refuses) {
            return new Row(kind, field, lets, refuses, "");
        }

        static Row none(String kind, String why) {
            return new Row(kind, null, List.of(), List.of(), why);
        }
    }

    private static List<@Nullable Object> of(@Nullable Object... values) {
        return Arrays.asList(values);
    }

    private static Predicate<Object> exactly(Object expected) {
        return held -> held.getClass() == expected.getClass() && held.equals(expected);
    }

    private static Predicate<Object> aDecimal(String value) {
        return held -> held.getClass() == BigDecimal.class
                && ((BigDecimal) held).compareTo(dec(value)) == 0;
    }

    private static List<Row> rows(Object circle, Object square, Object bridged) {
        // A key that crosses is text, and the language holds text canonically: an é written as
        // one character and as e and an accent is one key.
        Map<Object, Object> twoKeysOne = new LinkedHashMap<>();
        twoKeysOne.put("é", 1L);
        twoKeysOne.put("é", 2L);
        Map<Object, Object> aNullValue = new HashMap<>();
        aNullValue.put("k", null);
        Map<String, Object> deep = Map.of("k", Option.some(Set.of(dec("1.0"), dec("1.00"))));
        return List.of(
                Row.held("Prim.INT", "n", List.of(new Let(3L, exactly(3L))), of()),
                Row.held("Prim.BOOL", "flag", List.of(new Let(true, exactly(true))), of()),
                Row.held("Prim.DECIMAL", "dec", List.of(new Let(dec("1.5"), aDecimal("1.5"))),
                        of(null, HOSTS)),
                Row.held("Prim.STRING", "text", List.of(new Let("x", exactly("x"))),
                        of(null, "\uD800")),
                Row.held("Prim.DATE", "day", List.of(new Let(LocalDate.of(2026, 1, 2),
                        exactly(LocalDate.of(2026, 1, 2)))), of((Object) null)),
                Row.held("Prim.TIME", "clock", List.of(new Let(LocalTime.of(9, 30),
                        exactly(LocalTime.of(9, 30)))), of(null, LocalTime.of(9, 30, 0, 1))),
                Row.held("Prim.DATETIME", "stamp", List.of(new Let(LocalDateTime.of(2026, 1, 2, 9, 30),
                        exactly(LocalDateTime.of(2026, 1, 2, 9, 30)))),
                        of(null, LocalDateTime.of(2026, 1, 2, 9, 30, 0, 1))),
                Row.held("Prim.INSTANT", "instant", List.of(new Let(Instant.EPOCH,
                        exactly(Instant.EPOCH))), of((Object) null)),
                Row.none("Prim.RATIONAL", "a Rational is the language's own exact quotient, which"
                        + " has no representation a host holds"),
                Row.held("Ref", "circle", List.of(new Let(circle, held -> held == circle)),
                        of((Object) null)),
                Row.held("Ref", "shape", List.of(new Let(circle, held -> held == circle),
                        new Let(square, held -> held == square)), of((Object) null)),
                // A Java answer is of the union's sealed interface, so a value of no case is one
                // the JVM refuses to hand over, and a host's decimal is refused where it is
                // wrapped (EveryDoorLetsInWhatItIsHandedAsTheRuntimeHoldsItTest).
                Row.held("Union", ANSWERED, List.of(new Let(circle, held -> held == circle),
                        new Let(bridged, exactly(bridged))), of((Object) null)),
                Row.held("ListOf", "xs", List.of(new Let(new ArrayList<>(List.of(dec("1.5"))),
                        held -> held instanceof PersistentVector<?> v && v.size() == 1
                                && aDecimal("1.5").test(v.getFirst()))),
                        of(null, List.of(HOSTS), List.of("x"), Arrays.asList((Object) null))),
                Row.held("SetOf", "members", List.of(new Let(Set.of(dec("1.0"), dec("1.00")),
                        held -> held instanceof PersistentHashSet<?> s && s.size() == 1)),
                        of(null, Set.of(HOSTS), Set.of("x"))),
                Row.held("OptionOf", "maybe", List.of(
                        new Let(Option.some(dec("1.5")), held -> held instanceof Option.Some<?> s
                                && aDecimal("1.5").test(s.value())),
                        new Let(Option.none(), held -> held == Option.none())),
                        of(null, Option.some(HOSTS), Option.some("x"))),
                Row.held("MapOf", "table", List.of(new Let(Map.of("k", 1L),
                        held -> held instanceof PersistentHashMap<?, ?> m && m.size() == 1
                                && Long.valueOf(1L).equals(m.get("k")))),
                        of(null, twoKeysOne, Map.of("\uD800", 1L), Map.of("k", "x"), aNullValue)),
                Row.held("ListOf", "deep", List.of(new Let(List.of(deep),
                        held -> held instanceof PersistentVector<?> v
                                && v.getFirst() instanceof PersistentHashMap<?, ?> m
                                && m.get("k") instanceof Option.Some<?> s
                                && s.value() instanceof PersistentHashSet<?> members
                                && members.size() == 1)),
                        of(List.of(Map.of("k", Option.some(Set.of(HOSTS)))),
                                List.of(Map.of("k", Option.some(Set.of("x")))),
                                List.of(Map.of("k", "not an option")))),
                Row.none("TupleOf", "a tuple is the language's own grouping, which no declared"
                        + " field or input holds"),
                Row.none("FnOf", "a function is behavior, not data, and no crossing carries one"),
                Row.none("Var", "a type variable is settled before code is generated"),
                Row.none("MetaVar", "a type inference has not finished with is settled before code"
                        + " is generated"),
                Row.none("Nothing", "no value is of the type of no value"),
                Row.none("Never", "no value is of the type of what does not return"),
                Row.none("Erroneous", "a type that failed to check generates no code"));
    }

    /** Every kind of {@link Type}: each case of its sealed hierarchy, and each primitive. */
    private static Set<String> everyKind() {
        Set<String> out = new TreeSet<>();
        List<Class<?>> open = new ArrayList<>(List.of(Type.class));
        while (!open.isEmpty()) {
            Class<?> each = open.removeLast();
            if (each.isEnum()) {
                for (Object constant : each.getEnumConstants()) {
                    out.add(each.getSimpleName() + "." + constant);
                }
            } else if (each.isSealed()) {
                open.addAll(Arrays.asList(each.getPermittedSubclasses()));
            } else {
                out.add(each.getSimpleName());
            }
        }
        return out;
    }

    private static Object constructed(Method construct, Object... args) throws Throwable {
        try {
            return assertInstanceOf(Result.Ok.class, construct.invoke(null, args)).value();
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** Hands a value over through a row's door and answers what the domain then holds. */
    private interface Door {
        Object through(@Nullable Object handed) throws Throwable;
    }

    @Test
    void everyKindOfTypeIsLetInAsTheRuntimeHoldsItOrIsOneNoCrossingHolds() throws Throwable {
        Map<String, ClassFileImage> classes = Compiler.compile(MODULE);
        Path dir = Subclasses.beside(classes, "kinds.Hosts", HOST_SOURCE);
        try (URLClassLoader loader = new URLClassLoader(new URL[] {dir.toUri().toURL()},
                getClass().getClassLoader())) {
            Object circle = constructed(loader.loadClass("kinds.Circle").getMethod("__construct",
                    long.class), 1L);
            Object square = constructed(loader.loadClass("kinds.Square").getMethod("__construct",
                    long.class), 2L);
            Object bridged = loader.loadClass(Emitted.bridgeCase("kinds", Type.Prim.DECIMAL))
                    .getConstructor(BigDecimal.class).newInstance(dec("1.5"));
            List<Row> rows = rows(circle, square, bridged);

            Set<String> named = new TreeSet<>();
            rows.forEach(row -> named.add(row.kind()));
            assertEquals(everyKind(), named, "a kind of type with no row, or a row of no kind");

            Map<String, Door> doors = doors(loader, rows);
            List<String> wrong = new ArrayList<>();
            for (Row row : rows) {
                if (row.field() == null) {
                    continue;
                }
                Door door = doors.get(row.field());
                for (Let let : row.lets()) {
                    try {
                        Object held = door.through(let.handed());
                        if (!let.held().test(held)) {
                            wrong.add(row.field() + ": " + let.handed() + " let in as " + held);
                        }
                    } catch (Throwable e) {
                        wrong.add(row.field() + ": " + let.handed() + " refused: " + e);
                    }
                }
                for (Object refused : row.refuses()) {
                    try {
                        wrong.add(row.field() + ": " + refused + " let in as "
                                + door.through(refused));
                    } catch (ConstraintViolation e) {
                        // Refused, as it must be.
                    } catch (Throwable e) {
                        wrong.add(row.field() + ": " + refused + " stopped with " + e);
                    }
                }
            }
            assertEquals(List.of(), wrong);
        }
    }

    /**
     * The door of each row that has one: a field of {@code All}, handed through its
     * {@code __construct} with every other field what its row first lets in, or the answer of
     * {@code give}, read where {@code took} calls it.
     */
    private static Map<String, Door> doors(ClassLoader loader, List<Row> rows) throws Exception {
        Class<?> all = loader.loadClass("kinds.All");
        Method construct = Arrays.stream(all.getMethods())
                .filter(m -> m.getName().equals("__construct")).findFirst().orElseThrow();
        List<String> fields = Arrays.stream(all.getRecordComponents())
                .map(RecordComponent::getName).toList();
        Map<String, @Nullable Object> handed = new LinkedHashMap<>();
        for (Row row : rows) {
            if (row.field() != null && !row.field().equals(ANSWERED)) {
                handed.put(row.field(), row.lets().getFirst().handed());
            }
        }
        assertEquals(new TreeSet<>(fields), new TreeSet<>(handed.keySet()),
                "a field of All that is no row's, or a row's field All does not have");

        Map<String, Door> out = new HashMap<>();
        for (String field : fields) {
            int at = fields.indexOf(field);
            Method read = all.getMethod(field);
            out.put(field, value -> {
                Object[] args = fields.stream().map(handed::get).toArray();
                args[at] = value;
                return read.invoke(constructed(construct, args));
            });
        }
        Class<?> hosts = loader.loadClass("kinds.Hosts");
        Object took = Emitted.behaviorInterface(loader, "kinds", "took").getMethod("bind",
                        Emitted.behaviorInterface(loader, "kinds", "give"))
                .invoke(null, loader.loadClass("kinds.Hosts$Give").getConstructor().newInstance());
        out.put(ANSWERED, value -> {
            hosts.getField("handed").set(null, value);
            return Codecs.apply(took, true);
        });
        return out;
    }
}
