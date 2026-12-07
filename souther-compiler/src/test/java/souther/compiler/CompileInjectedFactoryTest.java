package souther.compiler;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The abstract base an injected behavior's Java implementation extends hands out a {@code protected}
 * factory for each type the behavior declares it {@code constructs} — for a field-bearing type as
 * well as a unit case, so the implementation can build its declared output directly rather than
 * round-tripping through the decoder.
 */
class CompileInjectedFactoryTest {

    /** The base class of the behavior {@code mk} that {@code moduleSrc} declares in {@code demo}. */
    private Class<?> base(String moduleSrc) throws Exception {
        Map<String, ClassFileImage> classes = Compiler.compile(moduleSrc);
        return Emitted.behaviorInterface(
                new BytesClassLoader(classes, getClass().getClassLoader()), "demo", "mk");
    }

    @Test
    void aFieldBearingConstructedTypeGetsATypedProtectedFactory() throws Exception {
        Class<?> mk = base("""
                module demo
                data Made = { n: Int, tag: String }
                data In = { x: Int }
                behavior mk : (i: In) -> Made constructs Made
                """);
        Class<?> made = mk.getClassLoader().loadClass("demo.Made");
        // Int -> long, String -> String, in field declaration order; returns the constructed type
        Method factory = mk.getDeclaredMethod(factoryOf("Made"),long.class, String.class);
        assertEquals(made, factory.getReturnType());
        assertTrue(Modifier.isProtected(factory.getModifiers()), "the factory is protected");
    }

    @Test
    void aNewtypeConstructedTypeGetsASingleArgFactory() throws Exception {
        Class<?> mk = base("""
                module demo
                data OrderId = String
                    invariant String.length(value) > 0
                data In = { x: Int }
                behavior mk : (i: In) -> OrderId constructs OrderId
                """);
        Class<?> orderId = mk.getClassLoader().loadClass("demo.OrderId");
        Method factory = mk.getDeclaredMethod(factoryOf("OrderId"),String.class);
        assertEquals(orderId, factory.getReturnType());
        assertTrue(Modifier.isProtected(factory.getModifiers()));
    }

    @Test
    void aUnitConstructedCaseKeepsItsNoArgFactory() throws Exception {
        Class<?> mk = base("""
                module demo
                data Done = { result: Int }
                data Failed
                data In = { x: Int }
                behavior mk : (i: In) -> Done | Failed constructs Done
                """);
        Class<?> failed = mk.getClassLoader().loadClass("demo.Failed");
        Method unit = mk.getDeclaredMethod(factoryOf("Failed"));
        assertEquals(failed, unit.getReturnType());
        // and the field-bearing success case now also gets a factory
        Method done = mk.getDeclaredMethod(factoryOf("Done"),long.class);
        assertEquals(mk.getClassLoader().loadClass("demo.Done"), done.getReturnType());
    }

    @Test
    void aContainerFactoryParameterCarriesItsElementType() throws Exception {
        // Like the value-class accessor (#17), the factory's List parameter carries List<Line>, so a
        // Java caller does not pass a raw List.
        Class<?> mk = base("""
                module demo
                data Line = { n: Int }
                data Bag = { lines: List<Line> }
                data In = { x: Int }
                behavior mk : (i: In) -> Bag constructs Bag
                """);
        Method factory = mk.getDeclaredMethod(factoryOf("Bag"), List.class);
        assertEquals("java.util.List<demo.Line>", factory.getGenericParameterTypes()[0].getTypeName());
    }

    @Test
    void theFieldBearingFactoryBuildsThroughConstructNotTheRawConstructor() throws Exception {
        // The factory must route through the entry that checks the invariant and orThrow (which
        // aborts on a violation), not the raw non-checking constructor. For a type of its own module
        // that entry is the one the module's classes build through, the fields having been let in
        // by the factory itself. Verify the emitted bytecode.
        Map<String, ClassFileImage> classes = Compiler.compile("""
                module demo
                data OrderId = String
                    invariant String.length(value) > 0
                data In = { x: Int }
                behavior mk : (i: In) -> OrderId constructs OrderId
                """);
        Set<String> invoked = invokedIn(classes.get(Emitted.behaviorInterface("demo", "mk")).bytes(), factoryOf("OrderId"));
        assertTrue(invoked.contains("__construct$inside"),
                "the factory runs the invariant through the module's own entry: " + invoked);
        assertFalse(invoked.contains("<init>"), "and not through the raw constructor: " + invoked);
        assertTrue(invoked.contains("orThrow"), "a violation aborts via orThrow");
    }

    /** The names of the methods a given method's body invokes, read from the emitted bytecode. */
    private Set<String> invokedIn(byte[] classBytes, String methodName) {
        Set<String> names = new HashSet<>();
        ClassFile.of().parse(classBytes).methods().stream()
                .filter(m -> m.methodName().stringValue().equals(methodName))
                .forEach(m -> m.code().ifPresent(code -> code.forEach(e -> {
                    if (e instanceof InvokeInstruction inv) {
                        names.add(inv.name().stringValue());
                    }
                })));
        return names;
    }

    /**
     * The two factories come from two places, and this behavior writes no clause at all.
     *
     * <p>`Missing` gets one because it is a unit case of the output type, which is where a base
     * class reads its unit factories from (spec §java-base-class) — not from `constructs`, where a
     * unit could not be named anyway (spec §constructs-excludes-unit-data). `Member` gets none
     * because a field-bearing type gets its factory from the clause, and a value read through a
     * decoder is not in one: by shape alone there is no telling it from a minted one, which is what
     * the clause is there to say.
     */
    @Test
    void aPassThroughOutputTypeGetsNoFactory() throws Exception {
        Class<?> mk = base("""
                module demo
                data Member = { id: Int }
                data Missing
                data In = { x: Int }
                behavior mk : (i: In) -> Member | Missing
                """);
        assertDoesNotThrow(() -> mk.getDeclaredMethod(factoryOf("Missing")),
                "a unit case of the output has its factory");
        assertThrows(NoSuchMethodException.class,
                () -> mk.getDeclaredMethod(factoryOf("Member"), long.class),
                "no factory for a pass-through the clause does not name");
    }

    /** What the base of a behavior of {@code module demo} calls the factory of its type {@code name}. */
    private static String factoryOf(String name) {
        return SoutherJvmAbi.factoryOf(TypeSymbols.declared(new TypeKey("demo", name)));
    }

    /**
     * A factory is named by what it does and the whole identity of what it builds, and so stands
     * beside {@code apply}, beside what every class has of {@code Object}, and beside the factory
     * of a type another module calls the same. Under the types' own names the first would be two
     * methods of one descriptor and the others two that Java cannot tell apart in a call.
     */
    @Test
    void aFactoryStandsBesideApplyAndObjectsMethodsAndATypeOfTheSameNameElsewhere()
            throws Exception {
        Map<String, ClassFileImage> classes = new LinkedHashMap<>(Compiler.compileModules(List.of("""
                module other exposing ( hashCode )
                data hashCode = { n: Int }
                """, """
                module demo exposing ( apply, hashCode, toString, Held, mk )
                import other
                data apply
                data toString
                data hashCode = { n: Int }
                data Held = { held: other.hashCode }
                behavior mk : () -> apply | toString | hashCode | Held
                    constructs hashCode, other.hashCode, Held
                """)));
        classes.put("consumer.Made", Subclasses.compile(classes, "consumer.Made", """
                package consumer;
                import demo.$Behavior.Mk;
                public final class Made extends Mk {
                    public int asked;
                    @Override public Mk.Result apply() {
                        return switch (asked) {
                            case 0 -> $construct$Declared$demo$apply();
                            case 1 -> $construct$Declared$demo$toString();
                            case 2 -> $construct$Declared$demo$hashCode(hashCode());
                            default -> $construct$Declared$demo$Held(
                                    $construct$Declared$other$hashCode(7));
                        };
                    }
                }
                """));
        Object made = new BytesClassLoader(classes, getClass().getClassLoader())
                .loadClass("consumer.Made").getConstructor().newInstance();

        List<String> answered = new ArrayList<>();
        for (int asked = 0; asked < 4; asked++) {
            made.getClass().getField("asked").setInt(made, asked);
            answered.add(made.getClass().getMethod("apply").invoke(made).getClass().getName());
        }
        assertEquals(List.of("demo.apply", "demo.toString", "demo.hashCode", "demo.Held"),
                answered);
    }
}
