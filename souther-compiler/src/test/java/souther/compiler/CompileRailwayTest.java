package souther.compiler;

import souther.compiler.diag.CompileException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * End-to-end test for {@code guard ... else} and type-routed {@code >->} composition: a case
 * the next stage does not accept propagates through unchanged (spec §unmarked-output, §type-routing).
 */
class CompileRailwayTest {

    /**
     * Regression: a case that leaves the main line must stay off it. The router kept the passed
     * case in the running union and offered it to every later stage, so a stage that happened to
     * accept it pulled it back in — `A >-> B >-> C` returned C's output for a value B had already
     * dropped. That is not Railway (spec §type-routing), and it made the meaning of a pipeline depend on
     * where it was split.
     */
    @Test
    void anCaseThatLeftTheMainLineIsNotOfferedToLaterStages() throws Exception {
        String src = """
                module demo
                data In = Int
                data Mid = { v: Int }
                data Off = { v: Int }
                data Out = { v: Int }
                data OffOut = Off | Out

                // over 100 leaves as Off
                behavior 判定 : (i: In) -> Mid | Off constructs Mid, Off
                let 判定 (i) = {
                    guard i.value <= 100 else Off { v = i.value }
                    Mid { v = i.value }
                }
                // takes Mid only — Off passes it by
                behavior 加工 : (m: Mid) -> Out constructs Out
                let 加工 (m) = Out { v = m.v }
                // would accept Off, but Off already left the main line at 加工
                behavior 仕上げ : (x: OffOut) -> Out constructs Out
                let 仕上げ (x) = Out { v = 0 }

                behavior flow = 判定 >-> 加工 >-> 仕上げ
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Object flow = Emitted.behavior(loader, "demo", "flow").getConstructor().newInstance();

        Object off = Codecs.apply(flow, Codecs.decoded(loader, "demo.In", 500L));
        assertEquals("demo.Off", off.getClass().getName(),
                "Off left the main line at 加工, so 仕上げ must not pick it up");

        Object ok = Codecs.apply(flow, Codecs.decoded(loader, "demo.In", 5L));
        assertEquals("demo.Out", ok.getClass().getName(), "the main line still reaches 仕上げ");
    }

    @Test
    void requireElseValueMustBeAnOutputCase() {
        // `other` is a B, which is not one of `bad`'s output cases (just A), so this is rejected.
        String src = """
                module demo
                data A = Int
                data B = Int
                behavior bad : (a: A, other: B) -> A

                let bad (a, other) = {
                    guard a.value <= 1 else other
                    a
                }
                """;
        assertThrows(CompileException.class, () -> Compiler.compile(src));
    }
}
