package souther.compiler;

import souther.compiler.diag.CompileException;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A binding may not take the name of a built-in value ({@code Some}, {@code None}). That name resolves to the
 * built-in, so shadowing it silently makes it unreachable in that scope — always a mistake, so it
 * is rejected rather than allowed to shadow. A unit data name is ordinary vocabulary and may be
 * bound, the local taking precedence ([#unit-data]) — a rounding-mode case included.
 */
class CompileShadowingTest {

    /** Every form that binds a name: one of them left out is a {@code Some(e)} that applies the
     *  binding. */
    @Test
    void nothingThatBindsANameTakesABuiltIn() {
        for (String binds : List.of(
                "let bound (n: Int) : Int = { let None = 99 n }",
                "let taken (Some: Int) : Int = 1",
                "let inALambda (n: Int) : Int = List.length(List.map(Some -> 1, [ n ]))",
                "let inAnArm (n: Int) : Int = match Some(n) with | Some Some -> 1 | None -> 0")) {
            assertEquals("E1019", assertThrows(CompileException.class,
                    () -> Compiler.compile("module demo\n" + binds + "\n"), binds).code(), binds);
        }
    }

    /** A rounding-mode case is a unit data, so a binding may take its name and is what the name
     * means in that scope. */
    @Test
    void aBindingMayShadowARoundingModeCase() throws Exception {
        String src = """
                module demo
                data In = { v: Int }
                data Out = { v: Int }
                behavior check : (i: In) -> Out constructs Out
                let check (i) = Out { v = twice(i.v) }
                let twice (HALF_UP: Int) = HALF_UP + HALF_UP
                """;
        BytesClassLoader loader =
                new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Object in = Codecs.decoded(loader, "demo.In", Map.of("v", 21L));
        Object check = Emitted.behavior(loader, "demo", "check").getConstructor().newInstance();
        Map<?, ?> out =
                (Map<?, ?>) Codecs.encode(loader, "demo.Out", Codecs.apply(check, in));
        assertEquals(42L, out.get("v"));
    }
}
