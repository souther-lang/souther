package souther.compiler;

import souther.compiler.WhereItSits;
import souther.compiler.diag.Primary;
import souther.compiler.diag.CompileException;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Blocks and the list combinators that take them (spec §blocks, §stdlib-list).
 *
 * <p>A block's requirements float out to the behavior that passes it, so nothing about them is written down
 * (spec §requirement-propagation), and the backend inlines the block instead of building a closure. A block
 * may also be bound to a {@code let} and applied — see {@link CompileFunctionBindingTest}; only a block that
 * escapes (is used as a value, not just applied) is rejected, for want of a runtime closure.
 */
class CompileBlockTest {

    private static final String MODULE = """
            module demo
            import List ( map, filter, fold, all, any )

            behavior 倍にする : (xs: List<Int>) -> List<Int>
            behavior 正だけ : (xs: List<Int>) -> List<Int>
            behavior 合計 : (xs: List<Int>) -> Int
            behavior 全部正か : (xs: List<Int>) -> Bool
            behavior どれか正か : (xs: List<Int>) -> Bool

            let 倍にする   (xs) = map(x -> x * 2, xs)
            let 正だけ     (xs) = filter(x -> x > 0, xs)
            let 合計       (xs) = fold((acc, x) -> acc + x, 0, xs)
            let 全部正か   (xs) = all(x -> x > 0, xs)
            let どれか正か (xs) = any(x -> x > 0, xs)
            """;

    private Object run(String name, Object arg) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());
        Object b = Emitted.behavior(loader, "demo", name).getConstructor().newInstance();
        return Codecs.apply(b, arg);
    }

    @Test
    void theListCombinatorsRunTheBlock() throws Exception {
        List<Long> xs = List.of(3L, -1L, 4L);
        assertEquals(List.of(6L, -2L, 8L), run("倍にする", xs));
        assertEquals(List.of(3L, 4L), run("正だけ", xs));
        assertEquals(6L, run("合計", xs));
        assertEquals(false, run("全部正か", xs));
        assertEquals(true, run("どれか正か", xs));
    }

    @Test
    void anEmptyListIsHandled() throws Exception {
        assertEquals(List.of(), run("倍にする", List.of()));
        assertEquals(0L, run("合計", List.of()));
        assertEquals(true, run("全部正か", List.of()), "vacuously true");
        assertEquals(false, run("どれか正か", List.of()));
    }

    @Test
    void constructingInABlockStillNeedsTheDeclaration() {
        // the block builds `検証済み明細` inside `map`: `補助` is declared but `検証済み明細` is also
        // built, so the undeclared `検証済み明細` is E1002 (a declared clause must be complete).
        String src = """
                module demo
                import List ( map, length )
                data 未検証明細 = { コード: String }
                data 検証済み明細 = { コード: String }
                data 補助 = { 件数: Int }
                data 明細 = 検証済み明細 | 補助
                behavior 明細を検証する : (xs: List<未検証明細>) -> List<明細>
                    constructs 補助
                let 明細を検証する (xs) = map(x -> 検証済み明細 { コード = x.コード }, xs) ++ [補助 { 件数 = length(xs) } | length(xs) > 0]
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertEquals("E1002", e.code());
    }

    /** The point of second-class blocks: this still infers, and nothing is written. */
    @Test
    void aBlocksRequirementsFloatOutToTheEnclosingBehavior() throws Exception {
        String src = """
                module demo
                import List ( map )
                data Id = { v: String }
                data Nm = { v: String }
                behavior 名前を引く : (id: Id) -> Nm
                behavior 全部引く : (xs: List<Id>) -> List<Nm> depends on 名前を引く
                let 全部引く (xs, 名前を引く) = map(x -> 名前を引く(x), xs)
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Class<?> c = Emitted.behaviorInterface(loader, "demo", "全部引く");
        Class<?> required = Emitted.behaviorInterface(loader, "demo", "名前を引く");
        // the requirement became the behavior's own, so it is injected like any other
        assertEquals(required, c.getMethod("bind", required).getParameterTypes()[0]);
    }

    @Test
    void aBlockTypeCannotBeAFieldType() {
        String src = """
                module demo
                data D = { f: (Int) -> Int }
                """;
        assertThrows(CompileException.class, () -> Compiler.compile(src));
    }

    // filter's predicate must return Bool. The predicate is checked against filter's declared
    // `keep: ('a) -> Bool` at the call site, so the message names the combinator and its parameter —
    // not the `if` the fold expands to — and points at the user's `filter` call (line 3), not at a
    // line of souther.list.
    @Test
    void theBlockMustReturnBoolForFilter() {
        String src = """
                module demo
                behavior f : (xs: List<Int>) -> List<Int>
                let f (xs) = List.filter(x -> x * 2, xs)
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertTrue(e.getMessage().contains("filter"), e.getMessage());
        assertTrue(e.getMessage().contains("must return Bool, but returns Int"), e.getMessage());
        assertEquals(3, WhereItSits.in(src,
                        ((Primary.InSource) e.diagnostic().primary()).place().region()).start().line(),
                "points at the user's call, not the prelude: " + e.getMessage());
    }
}
