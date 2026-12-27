package souther.compiler;

import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A binding may not take the name of a built-in value ({@code Some}, {@code None}). That name resolves to the
 * built-in, so shadowing it silently makes it unreachable in that scope — always a mistake, so it
 * is rejected rather than allowed to shadow. A unit data name is ordinary vocabulary and may be
 * bound, the local taking precedence ([#unit-data]) — a rounding-mode case included.
 */
class CompileShadowingTest {

    /** Every form that binds a name, one definition each. A form left out is one where a
     *  {@code Some(e)} written under it applies the binding. */
    @Test
    void nothingThatBindsANameTakesABuiltIn() {
        ACompiledModel.refusedWith(Collections.nCopies(10, "E1019"), Compilation.ofSource("""
                module demo
                data Id = Int
                    invariant value > 0
                data Read = { None: Int, Some: Int }
                    invariant None > 0
                data Held = { xs: List<Int> }
                    invariant List.all(Some -> Some > 0, xs)
                behavior signed : (Some: Int) -> Int
                behavior run : (n: Int) -> Int
                let run (Some) = 1
                let bound (n: Int) : Int = { let None = 99 n }
                let inALambda (n: Int) : Int = List.length(List.map(Some -> 1, [ n ]))
                let inAnArm (n: Int) : Int = match Some(n) with | Some Some -> 1 | None -> 0
                let attempted (n: Int) : Int = if Id(n) as Some then 1 else 0
                let guarded (n: Int) : Int = { guard Id(n) as None else 0 1 }
                """, "demo"));
    }

    /** A field is a name in force over the clauses of its declaration, and is what a value holds
     *  everywhere else. */
    @Test
    void aFieldOfADataWithNoClauseBindsNothing() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo
                data Tally = { None: Int, Some: Int }
                """));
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
