package souther.compiler;

import net.unit8.raoh.Err;
import net.unit8.raoh.Ok;
import net.unit8.raoh.Path;
import net.unit8.raoh.Result;
import net.unit8.raoh.decode.Decoder;
import souther.compiler.diag.CompileException;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A fold-derived list quantifier (`List.all` / `any` / `member` / `distinct`) may appear in an
 * invariant. After fold de-privileging (ADR-0051) each derives from the recursive helper
 * `List.foldFrom`, which is total (ADR-0052): it terminates on the finite list. The invariant
 * termination rule bars only `partial` recursion, not a total helper (spec §invariant-expressions).
 * Construction inside an invariant stays forbidden — including inside a quantifier's closure.
 */
class CompileInvariantQuantifierTest {

    // The spec §invariant-expressions example, with the stdlib `all(p, xs)` argument order.
    private static final String CART = """
            module demo
            let 正の数 (v: Int): Bool = v >= 1
            data 明細 = { 数量: Int }
            data カゴ = { items: List<明細> } invariant List.all(x -> 正の数(x.数量), items)
            """;

    private Decoder<Object, ?> cartDecoder() throws Exception {
        ClassLoader loader = new BytesClassLoader(Compiler.compile(CART), getClass().getClassLoader());
        return Codecs.decoder(loader, "demo.カゴ");
    }

    @Test
    void allInInvariantCompilesAndCanSucceed() throws Exception {
        Result<?> r = cartDecoder().decode(
                Map.of("items", List.of(Map.of("数量", 2L), Map.of("数量", 1L))), Path.ROOT);
        assertTrue(r instanceof Ok, "every 数量 >= 1, so the invariant holds and decoding succeeds");
    }

    @Test
    void allInInvariantRejectsAViolatingElement() throws Exception {
        Result<?> r = cartDecoder().decode(
                Map.of("items", List.of(Map.of("数量", 2L), Map.of("数量", 0L))), Path.ROOT);
        assertTrue(r instanceof Err, "one 数量 is 0, so the all() invariant must fail");
    }

    @Test
    void aFieldShadowsASameNamedHelperInItsOwnInvariant() throws Exception {
        // A bare name in an invariant is a field reference. When a field shares a name with a total
        // recursive helper, the field wins — `深さ` here is the Int field, not the helper.
        String src = """
                module demo
                data 木 = { 子: Option<木> }
                let 深さ (t: 木): Int = match t.子 with
                    | Some c -> 深さ(c) + 1
                    | None -> 0
                data 記録 = { 深さ: Int } invariant 深さ >= 0
                """;
        Compiler.compile(src);
    }

    /**
     * A recursive helper is a static method, so it is reached by the name it is declared under. Bound
     * to a local and applied, that is still what happens: the binding names the same function and the
     * application expands to the call it has to be.
     */
    @Test
    void aTotalHelperBoundToALocalInAnInvariantIsApplied() {
        String src = """
                module demo
                data 木 = { 子: Option<木> }
                let 深さ (t: 木): Int = match t.子 with
                    | Some c -> 深さ(c) + 1
                    | None -> 0
                data X = { root: 木 } invariant {
                    let g = 深さ
                    g(root) >= 0
                }
                """;
        Compiler.compile(src);
    }

    /** It is the same function held in a list: the binding names what the declaration declares. */
    @Test
    void aTotalHelperHeldInAListInAnInvariantIsTheSameFunction() throws Exception {
        String src = """
                module demo
                data 木 = { 子: Option<木> }
                let 深さ (t: 木): Int = match t.子 with
                    | Some c -> 深さ(c) + 1
                    | None -> 0
                data X = { root: 木 } invariant {
                    let g = 深さ
                    List.length([g]) >= 0
                }
                """;
        ClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Result<?> r = Codecs.decoder(loader, "demo.X").decode(
                Map.of("root", Map.of("子", Map.of())), Path.ROOT);
        assertTrue(r instanceof Ok, "the invariant holds, so decoding succeeds");
    }

    @Test
    void constructingDataInsideAQuantifierClosureIsRejected() {
        String src = """
                module demo
                data Made = { ok: Bool }
                data 明細 = { 数量: Int }
                data カゴ = { items: List<明細> }
                    invariant List.all(x -> {
                        let m = Made { ok = x.数量 >= 1 }
                        m.ok
                    }, items)
                """;
        CompileException ex = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(ex.getMessage().contains("Made") || ex.getMessage().contains("construct"),
                ex.getMessage());
    }
}
