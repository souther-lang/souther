package souther.compiler;

import souther.runtime.Behavior;

import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Spec §jvm-anonymous-union: a behavior whose output is an anonymous union (`-> A | B`) gets a generated
 * sealed interface, the member type {@code Result} of the behavior's class, whose {@code permits}
 * are the union cases, and every case data implements it.
 */
class CompileBehaviorResultTest {

    private static final String MODULE = """
            module demo

            data Draft = Int
            data Cheap = { cost: Int }
            data Pricey = { cost: Int }

            behavior classify : (d: Draft) -> Cheap | Pricey constructs Cheap, Pricey

            let classify (d) =
                if d.value <= 100 then Cheap { cost = d.value } else Pricey { cost = d.value }
            """;

    @Test
    void anonymousUnionOutputGeneratesASealedResultInterface() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());
        Class<?> result = loader.loadClass(Emitted.result("demo", "classify"));
        assertTrue(result.isInterface(), "Result must be an interface");
        assertTrue(result.isSealed(), "Result must be sealed");
        Set<String> permitted = Arrays.stream(result.getPermittedSubclasses())
                .map(Class::getName).collect(Collectors.toSet());
        assertEquals(Set.of("demo.Cheap", "demo.Pricey"), permitted);
    }

    @Test
    void eachCaseImplementsTheResultInterface() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());
        Class<?> result = loader.loadClass(Emitted.result("demo", "classify"));
        assertTrue(result.isAssignableFrom(loader.loadClass("demo.Cheap")));
        assertTrue(result.isAssignableFrom(loader.loadClass("demo.Pricey")));
    }

    @Test
    void implementedBehaviorDeclaresItsGenericInputAndOutcomeTypes() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());
        assertBehaviorSignature(Emitted.behaviorInterface(loader, "demo", "classify"), "demo.Draft", Emitted.result("demo", "classify"));
    }

    private static final String INJECTED = """
            module demo
            exposing ( Id, Member )

            data Id = String
            data Member = { id: Id }
            data 会員なし

            behavior findMember : (id: Id) -> Member | 会員なし
            """;

    /** Spec §jvm-anonymous-union, §java-base-class: the abstract base a Java implementation
     *  extends declares the result interface as its {@code Behavior} return type, so the author
     *  writes {@code FindMember.Result apply(Id)}. */
    @Test
    void injectedBaseDeclaresTheResultInterfaceAsItsGenericReturnType() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(INJECTED), getClass().getClassLoader());
        assertBehaviorSignature(Emitted.behaviorInterface(loader, "demo", "findMember"), "demo.Id", Emitted.result("demo", "findMember"));
    }

    private static void assertBehaviorSignature(Class<?> behavior, String inputName, String outputName) {
        java.lang.reflect.Type[] ifaces = behavior.getGenericInterfaces();
        assertEquals(1, ifaces.length);
        ParameterizedType pt = (ParameterizedType) ifaces[0];
        assertEquals(Behavior.class, pt.getRawType());
        java.lang.reflect.Type[] args = pt.getActualTypeArguments();
        assertEquals(inputName, ((Class<?>) args[0]).getName());
        assertEquals(outputName, ((Class<?>) args[1]).getName());
    }
}
