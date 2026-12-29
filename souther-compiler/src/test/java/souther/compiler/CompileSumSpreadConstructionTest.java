package souther.compiler;

import souther.compiler.cst.SourceLayout;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.HumanRenderer;
import souther.compiler.diag.SourceContext;

import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A sum whose every case spreads the same data is a spread source, and the fields it contributes are
 * that shared data's — the mirror of reading one off the sum ({@link CompileSumCommonFieldTest}). The
 * sharing is nominal, so cases that happen to declare a field of the same name contribute nothing.
 * Which fields those are is one answer for the read and the spread, and the shapes it is worked out
 * over are that class's.
 */
class CompileSumSpreadConstructionTest {

    private static final String MODULE = """
            module demo

            data Common = { id: String }
            data Draft = { ...Common }
            data Sent = { ...Common, at: String }
            data Doc = Draft | Sent
            data Out = { ...Common, tag: String }

            behavior run : (d: Doc, tag: String) -> Out constructs Out

            let run (d, tag) = Out { ...d, tag = tag }
            """;

    private static String rendered(String src, Locale locale) {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        Diagnostic d = e.diagnostic();
        return new HumanRenderer(false).render(d, new SourceContext("demo.sou", src, SourceLayout.of(src)), locale);
    }

    private static Map<?, ?> runWith(BytesClassLoader loader, Object raw) throws Exception {
        Object in = Codecs.decoded(loader, "demo.Doc", raw);
        Object behavior = Emitted.behavior(loader, "demo", "run").getConstructor().newInstance();
        Object out = behavior.getClass().getMethod("apply", Object.class, Object.class)
                .invoke(behavior, in, "t");
        return (Map<?, ?>) Codecs.encode(loader, "demo.Out", out);
    }

    @Test
    void aSumWhoseCasesShareASpreadIsSpreadIntoAConstruction() throws Exception {
        BytesClassLoader loader =
                new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());

        assertEquals("d-1", runWith(loader, Map.of("type", "Draft", "id", "d-1")).get("id"));
        assertEquals("s-1",
                runWith(loader, Map.of("type", "Sent", "id", "s-1", "at", "10:00")).get("id"));
    }

    @Test
    void severalSumsInOneConstructionAreAllNamedRatherThanOnePickedByPosition() {
        String src = """
                module demo

                data CommonA = { id: String }
                data CommonB = { at: String }
                data A1 = { ...CommonA }
                data A2 = { ...CommonA, x: String }
                data S1 = A1 | A2
                data B1 = { ...CommonB }
                data B2 = { ...CommonB, y: String }
                data S2 = B1 | B2
                data Out = { id: String, at: String, x: String }

                behavior run : (s1: S1, s2: S2) -> Out constructs Out

                let run (s1, s2) = Out { ...s1, ...s2 }
                """;
        String out = rendered(src, Locale.ENGLISH);

        // `x` is a field of A2, a case of S1. Naming the last sum spread would send the author to open
        // S2, whose cases never had it.
        assertTrue(out.contains("S1, S2"), out);
        assertFalse(out.contains("open `S2` with `match`"), out);
    }

    @Test
    void aSumWhoseCasesShareNoSpreadIsNotASpreadSource() {
        String src = """
                module demo

                data A = { id: String, x: Int }
                data B = { id: String, y: Int }
                data S = A | B
                data Out = { id: String }

                behavior run : (s: S) -> Out constructs Out

                let run (s) = Out { ...s }
                """;
        String out = rendered(src, Locale.ENGLISH);

        assertTrue(out.contains("`S`"), out);
        assertTrue(out.contains("spread"), out);
        assertTrue(out.contains("`match`"), out);
    }

    @Test
    void anAnonymousUnionIsNotASpreadSource() {
        String src = """
                module demo

                data Common = { id: String }
                data Draft = { ...Common }
                data Sent = { ...Common, at: String }
                data Out = { ...Common, tag: String }

                behavior run : (flag: Bool) -> Out constructs Out

                let run (flag) = {
                    let d = if flag then Draft { id = "d" } else Sent { id = "s", at = "10:00" }
                    Out { ...d, tag = "t" }
                }
                """;
        String out = rendered(src, Locale.ENGLISH);

        assertTrue(out.contains("`d`"), out);
        // naming the union is what makes its shared part reachable, and the report says so
        assertTrue(out.contains("Name the union with a `data` declaration"), out);
    }
}
