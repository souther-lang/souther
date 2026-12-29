package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Recursion is total by default (spec §fn-declaration): a recursive helper must be structurally
 * recursive — every recursive call passes a part of an argument obtained by {@code match} (a field
 * or a case), which is strictly smaller, so it bottoms out. A helper that recurses on a computed
 * value instead (numeric {@code n - 1}, an index {@code i + 1}) is not structural and must be marked
 * {@code partial} to opt out of the check. The stdlib {@code List.foldFrom} is trusted total.
 */
class CompileTotalityTest {

    // Walking a manager chain to the root through `Option.map`, which hands the closure the `Some`
    // payload of `s.上司` — a sub-term of the option, hence a strictly smaller `社員`. `Option.map` is
    // a container combinator like `List.map`, so its closure recursion is recognized as structural.
    private static final String DEPTH_OPTION_MAP = """
            module demo
            data 社員 = { 上司: 社員?, 氏名: String }
            data Depth = Int
            behavior measure : (e: 社員) -> Depth constructs Depth
            let 深さ (s: 社員): Int =
                s.上司 |> Option.map(b -> 深さ(b) + 1) |> Option.withDefault(0)
            let measure (e) = Depth(深さ(e))
            """;

    @Test
    void recursionThroughAnOptionMapClosureIsTotal() {
        assertDoesNotThrow(() -> Compiler.compile(DEPTH_OPTION_MAP));
    }

    @Test
    void aNumericRecursiveHelperIsRejectedUnlessPartial() {
        String src = """
                module demo
                data N = Int
                data Out = Int
                behavior run : (n: N) -> Out constructs Out
                let count (n: Int): Int = if n == 0 then 0 else count(n - 1) + 1
                let run (n) = Out(count(n.value))
                """;
        CompileException ex = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(ex.getMessage().contains("count") && ex.getMessage().contains("structural"),
                ex.getMessage());
    }

    @Test
    void eachRecursionThatIsNotProvedIsReported() {
        ACompiledModel.refusedWith(List.of("E2001", "E2001"), Compilation.ofSource("""
                module demo
                let one (n: Int): Int = one(n)
                let other (n: Int): Int = other(n)
                """, "demo"));
    }

    @Test
    void recursingThroughTheClosureOfAnyCombinatorTheLibraryHasIsTotal() {
        // `distinctBy` hands its closure an element of `t.children` exactly as `map` does. Which
        // operations do that is read off the library, so one it gains walks structurally without the
        // check being told about it.
        String src = """
                module demo
                data Tree = { children: List<Tree>, label: Int }
                data Out = Int
                behavior run : (t: Tree) -> Out constructs Out
                let total (t: Tree): Int =
                    List.length(List.distinctBy(c -> total(c), t.children)) + t.label
                let run (t) = Out(total(t))
                """;
        assertDoesNotThrow(() -> Compiler.compile(src));
    }

    @Test
    void recursingOnAParameterInsideAFoldClosureIsStillRejected() {
        // The closure binds `c` as smaller, but the recursion passes `t` (the whole parameter),
        // which does not decrease — must stay rejected even though it is inside a combinator.
        String src = """
                module demo
                data Tree = { children: List<Tree>, label: Int }
                data Out = Int
                behavior run : (t: Tree) -> Out constructs Out
                let bad (t: Tree): Int = List.fold((acc, c) -> bad(t), t.label, t.children)
                let run (t) = Out(bad(t))
                """;
        CompileException ex = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(ex.getMessage().contains("bad") && ex.getMessage().contains("structural"),
                ex.getMessage());
    }

    @Test
    void treeForestMutualRecursionThroughAFoldClosureIsTotal() {
        // `sumTree` hands a strictly smaller `t.children` to `sumForest`; `sumForest` hands each
        // element (a strictly smaller part of that list) back to `sumTree` inside the fold closure.
        // Every cycle strictly decreases, so the group is size-change terminating.
        String src = """
                module demo
                data Tree = { children: List<Tree>, label: Int }
                data Out = Int
                behavior run : (t: Tree) -> Out constructs Out
                let sumTree (t: Tree): Int = t.label + sumForest(t.children)
                let sumForest (ts: List<Tree>): Int = List.fold((acc, x) -> acc + sumTree(x), 0, ts)
                let run (t) = Out(sumTree(t))
                """;
        assertDoesNotThrow(() -> Compiler.compile(src));
    }

    @Test
    void mutualRecursionWithNoDescentIsRejected() {
        // `ping`/`pong` pass the whole parameter back and forth — no argument decreases, so the group
        // is not size-change terminating and is rejected.
        String src = """
                module demo
                data T = { n: Int }
                data Out = Int
                behavior run : (t: T) -> Out constructs Out
                let ping (t: T): Int = pong(t)
                let pong (t: T): Int = ping(t)
                let run (t) = Out(ping(t))
                """;
        CompileException ex = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue("E2001".equals(ex.code()), "expected E2001, got " + ex.code() + ": " + ex.getMessage());
        assertTrue(ex.getMessage().contains("size-change")
                && ex.getMessage().contains("ping") && ex.getMessage().contains("pong"), ex.getMessage());
    }

    @Test
    void mutualRecursionCarryingAParamThroughALetAliasIsTotal() {
        // `f` carries `a` unchanged into `g` while shrinking `b`; `g` shrinks `a` and keeps `b`. No
        // single position decreases in every call, but the composed cycle `f;g` strictly decreases on
        // both. `f` carries `a` under the alias `a2`, so the `=` relation must survive the `let` too.
        String src = """
                module demo
                data T = { c: T?, n: Int }
                data Out = Int
                behavior run : (t: T) -> Out constructs Out
                let f (a: T, b: T): Int = {
                    let a2 = a
                    match b.c with | Some bc -> g(a2, bc) | None -> a2.n
                }
                let g (a: T, b: T): Int = match a.c with | Some ac -> f(ac, b) | None -> b.n
                let run (t) = Out(f(t, t))
                """;
        assertDoesNotThrow(() -> Compiler.compile(src));
    }

    @Test
    void structuralLexicographicSelfRecursionIsTotal() {
        // `ack` decreases the first argument in one call and the second in the other — no single
        // position decreases in every call, so the old single-position check rejected it. Full
        // size-change termination accepts it: every idempotent cycle carries a strict decrease.
        String src = """
                module demo
                data T = { c: T?, n: Int }
                data Out = Int
                behavior run : (t: T) -> Out constructs Out
                let ack (m: T, n: T): Int =
                    match m.c with
                        | None -> n.n
                        | Some mc ->
                            match n.c with
                                | None -> ack(mc, m)
                                | Some nc -> ack(m, nc)
                let run (t) = Out(ack(t, t))
                """;
        assertDoesNotThrow(() -> Compiler.compile(src));
    }
}
