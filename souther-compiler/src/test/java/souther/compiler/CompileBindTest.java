package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.runtime.Behavior;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test for the named required-behavior base class and the {@code bind(...)} factory
 * (spec §java-base-class, §jvm-behavior). A required behavior is generated as an abstract {@code Behavior}
 * subclass; a Java implementation {@code extends} it. Here the implementation is compiled
 * at runtime and injected through {@code bind}.
 */
class CompileBindTest {

    private static final String MODULE = """
            module demo

            data Id = String
            data Member = { id: Id }
            data Resp = { id: Id }

            behavior findMember : (id: Id) -> Member

            behavior handle : (id: Id) -> Resp constructs Resp depends on findMember

            let handle (id, findMember) = {
                let m = findMember(id)
                Resp { id = m.id }
            }
            """;

    // A Java-side implementation of the generated abstract base `demo.findMember`.
    // Member is decode-sourced, so no case factory is needed.
    private static final String IMPL_SRC = """
            package demo;
            import net.unit8.raoh.Ok;
            import net.unit8.raoh.Path;
            import net.unit8.raoh.decode.Decoder;
            import java.util.Map;
            public final class FindMemberImpl extends $Behavior.FindMember {
                public Member apply(Id in) {
                    Decoder d = Member.$Codec.decoder();
                    return (Member) ((Ok) d.decode(Map.of("id", "m-1"), Path.ROOT)).value();
                }
            }
            """;

    @Test
    void generatesAnAbstractBaseAndBindFactory() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(MODULE));
        classes.put("demo.FindMemberImpl", Subclasses.compile(classes, "demo.FindMemberImpl", IMPL_SRC));

        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());

        Class<?> findMember = Emitted.behaviorInterface(loader, "demo", "findMember");
        assertTrue(Modifier.isAbstract(findMember.getModifiers()),
                "the named required behavior is an abstract base class");
        assertTrue(Behavior.class.isAssignableFrom(findMember),
                "the named required base is a Behavior");

        Class<?> handleClass = Emitted.behaviorInterface(loader, "demo", "handle");
        var bind = handleClass.getMethod("bind", findMember); // bind(findMember) -> handle

        Object findMemberImpl = loader.loadClass("demo.FindMemberImpl").getConstructor().newInstance();
        Object handle = bind.invoke(null, findMemberImpl);

        Object id = Codecs.decoded(loader, "demo.Id", "q");
        Object r = Codecs.apply(handle, id);

        Map<?, ?> out = (Map<?, ?>) Codecs.encode(loader, "demo.Resp", r);
        assertEquals("m-1", out.get("id"));
    }
}
