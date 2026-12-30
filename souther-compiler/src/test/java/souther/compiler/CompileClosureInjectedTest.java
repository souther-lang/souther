package souther.compiler;

import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An escaping closure may call an injected behavior. The lambda is chosen at runtime, so it becomes
 * a runtime {@code Fn}; the injected behavior it calls is not a local, so the closure captures the
 * enclosing behavior's injected field into one of its own and dispatches through it.
 */
class CompileClosureInjectedTest {

    private static final String MODULE = """
            module demo

            data In = { name: String, flag: Bool }
            data Out = { v: String }

            behavior dep : (i: In) -> Out

            behavior check : (o: In) -> Out
                depends on dep

            let check (o, dep) = {
                let f = if o.flag then (x) -> dep(x) else (x) -> dep(x)
                f(o)
            }
            """;

    private static final String IMPL_SRC = """
            package demo;
            import net.unit8.raoh.Ok;
            import net.unit8.raoh.Path;
            import net.unit8.raoh.Result;
            import net.unit8.raoh.decode.Decoder;
            import java.util.Map;
            public final class DepImpl extends $Behavior.Dep {
                public Out apply(In in) {
                    Decoder d = Out.$Codec.decoder();
                    Result r = d.decode(Map.of("v", "got:" + in.name()), Path.ROOT);
                    return (Out) ((Ok) r).value();
                }
            }
            """;

    @Test
    void aClosureCapturesAndCallsAnInjectedBehavior() throws Exception {
        assertCallsWhatIsInjected(MODULE);
    }

    /** What a closure holds is what its body reads, so more than a JVM signature takes is nothing
     *  its author did: 128 whole numbers are 256 slots, with the behavior after them. */
    @Test
    void aClosureHoldsMoreThanAMethodTakes() throws Exception {
        String held = IntStream.range(0, 128).mapToObj(i -> "c" + i)
                .collect(Collectors.joining(", "));
        assertCallsWhatIsInjected(MODULE.replace("    let f = if o.flag then (x) -> dep(x)",
                IntStream.range(0, 128).mapToObj(i -> "    let c" + i + " = " + i + "\n")
                        .collect(Collectors.joining())
                        + "    let f = if o.flag then (x) -> if o.flag && List.sum([" + held
                        + "]) == 8128 then dep(x) else Out { v = \"lost\" }"));
    }

    private void assertCallsWhatIsInjected(String module) throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(Compiler.compile(module));
        classes.put("demo.DepImpl", Subclasses.compile(classes, "demo.DepImpl", IMPL_SRC));

        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());
        Class<?> dep = Emitted.behaviorInterface(loader, "demo", "dep");
        Object impl = loader.loadClass("demo.DepImpl").getConstructor().newInstance();
        Object check = Emitted.behaviorInterface(loader, "demo", "check").getMethod("bind", dep).invoke(null, impl);

        Object in = Codecs.decoded(loader, "demo.In", Map.of("name", "kawa", "flag", true));
        Object r = Codecs.apply(check, in);

        assertEquals("got:kawa", ((Map<?, ?>) Codecs.encode(loader, "demo.Out", r)).get("v"));
    }
}
