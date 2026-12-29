package souther.compiler;

import souther.runtime.Behavior;

import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Spec §jvm-anonymous-union: an injected behavior whose output is an anonymous union (`-> A | B`)
 * is a {@code Behavior} answering the member type {@code Result} of the behavior's class.
 */
class CompileBehaviorResultTest {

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
