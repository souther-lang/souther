package souther.compiler;

import souther.compiler.source.SourceId;

import souther.compiler.diag.msg.MessageKeys;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Located;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A {@code partial} declaration does not carry Souther's termination guarantee, and a helper
 * written without the word carries it for everything it reaches (spec §fn-rules). What the
 * size-change check proves on its own is narrower — that one recursion's descent is structural — so
 * on that alone a certified helper could call a {@code partial} one off its cycle and not
 * terminate.
 *
 * <p>The word says nothing about whether the helper diverges. A recursion that does terminate and that
 * the analysis cannot prove is written this way too, and is treated the same: the compiler is not
 * answering for it, so neither is anything that reaches it.
 *
 * <p>Read through {@code diagnoseModules} rather than {@code compile} wherever the count matters — a
 * throw shows one error, and the point of asking per declaration is that a module needing the word in
 * several places says so in one build.
 */
class AnUnmarkedHelperMayNotReachAPartialOneTest {

    private static final String REACHES = "behavior.it-reaches-a-partial-helper";
    private static final String INVARIANT = "invariant.the-invariant-reaches-a-partial-helper";

    private static List<Diagnostic> diagnosed(String source) {
        return Located.diagnosticsOf(Compiler.diagnoseModules(Map.of("demo", source)))
                .getOrDefault(new SourceId("demo"), List.of());
    }

    /** The paths reported under {@code key}, in the order the build found them. The rendered path is
     * the path each diagnostic names, asked for by name. */
    private static List<String> pathsOf(String source, String key) {
        return diagnosed(source).stream()
                .filter(d -> key.equals(MessageKeys.of(d.said())))
                .map(d -> String.valueOf(d.values().get("through")))
                .toList();
    }

    /** A `partial` helper may reach anything: it promises nothing, so there is nothing to break. */
    @Test
    void aPartialHelperMayReachAPartialOneAndATotalOne() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo
                data Out = Int
                behavior run : (n: Int) -> Out constructs Out
                partial let spin (n: Int): Int = spin(n)
                let double (n: Int): Int = n * 2
                partial let both (n: Int): Int = spin(n) + double(n)
                let run (n) = Out(both(n))
                """));
    }

    /** Reading a `partial` value is reaching it: a `let` with no parameter list is substituted where it
     * is named, so its body runs there. Naming it is not handing a function over — there is no function
     * — which is why this is an edge in the walk and not the value-position rule below. */
    @Test
    void readingAPartialValueIsReachingIt() {
        assertEquals(List.of("offset -> seed"), pathsOf("""
                module demo
                data Out = Int
                behavior run : (n: Int) -> Out constructs Out
                partial let spin (n: Int): Int = spin(n)
                partial let seed = spin(1)
                let offset (n: Int): Int = n + seed
                let run (n) = Out(offset(n))
                """, REACHES));
    }

    /** The walk visits a node once, so a cycle on the way to the `partial` helper is walked once and
     * does not appear twice in the path. */
    @Test
    void aCycleOnTheWayIsWalkedOnce() {
        assertTrue(pathsOf("""
                module demo
                data T = { c: T?, n: Int }
                data Out = Int
                behavior run : (t: T) -> Out constructs Out
                partial let spin (n: Int): Int = spin(n)
                let walk (t: T): Int =
                    match t.c with | Some c -> walk(c) + spin(t.n) | None -> 0
                let entry (t: T): Int = walk(t)
                let run (t) = Out(entry(t))
                """, REACHES).contains("entry -> walk -> spin"));
    }

    /** Two ways down to the same `partial` helper: the shorter one is what `top` is told about. */
    @Test
    void theShortestPathIsTheOneReported() {
        assertTrue(pathsOf("""
                module demo
                data Out = Int
                behavior run : (n: Int) -> Out constructs Out
                partial let spin (n: Int): Int = spin(n)
                let far (n: Int): Int = spin(n)
                let mid (n: Int): Int = far(n)
                let near (n: Int): Int = spin(n)
                let top (n: Int): Int = mid(n) + near(n)
                let run (n) = Out(top(n))
                """, REACHES).contains("top -> near -> spin"));
    }

    /** One report per helper. `top` reaching two `partial` helpers is one thing to fix, and which of
     * the two it names is settled by name order rather than by which the body writes first. */
    @Test
    void aHelperReachingTwoPartialHelpersIsReportedOnce() {
        assertEquals(List.of("top -> spinA"), pathsOf("""
                module demo
                data Out = Int
                behavior run : (n: Int) -> Out constructs Out
                partial let spinA (n: Int): Int = spinA(n)
                partial let spinB (n: Int): Int = spinB(n)
                let top (n: Int): Int = spinB(n) + spinA(n)
                let run (n) = Out(top(n))
                """, REACHES));
    }

    /** A mutually-recursive group holding a `partial` member: the unmarked members each reach it, so
     * each is told, rather than the group being reported once and fixed one member per build. */
    @Test
    void everyUnmarkedMemberOfAMixedGroupIsTold() {
        assertEquals(List.of("isEven -> isOdd", "third -> isEven -> isOdd"), pathsOf("""
                module demo
                data N = Int
                data Out = Int
                behavior run : (n: N) -> Out constructs Out
                let isEven (n: Int): Int = if n == 0 then 1 else isOdd(n - 1)
                partial let isOdd (n: Int): Int = if n == 0 then 0 else isEven(n - 1)
                let third (n: Int): Int = isEven(n)
                let run (n) = Out(third(n.value))
                """, REACHES));
    }

    /**
     * A `partial` helper may not be named where a value goes, a `partial` helper's own body
     * included. What the rule protects is the function type, which carries no more information
     * there than anywhere else.
     */
    @Test
    void notEvenFromInsideAPartialHelper() {
        assertEquals("E2001", assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data Item = { n: Int }
                data Out = Int
                behavior run : (i: Item) -> Out constructs Out
                partial let spin (n: Int): Int = spin(n)
                let apply1 (f: (Int) -> Int, n: Int): Int = f(n)
                partial let viaValue (n: Int): Int = apply1(spin, n)
                let run (i) = Out(viaValue(i.n))
                """)).code());
    }

    /** A call short of the arity is an arity error and not this one — Souther has no partial
     * application for the value rule to have to speak about. */
    @Test
    void tooFewArgumentsIsStillAnArityError() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data Out = Int
                behavior run : (n: Int) -> Out constructs Out
                partial let pair (a: Int, b: Int): Int = pair(a, b)
                partial let one (n: Int): Int = pair(n)
                let run (n) = Out(one(n))
                """));

        assertTrue(!"E2001".equals(e.code()),
                "expected an arity error, got " + e.code() + ": " + e.getMessage());
    }

    /**
     * The value-position check reads fn bodies, which is where a function value can be written. The
     * other two surfaces reject it too, each for its own reason, and the three together are what makes
     * reading fn bodies enough.
     *
     * <p>An invariant is inlined before it is checked, and a name written where a value goes is
     * expanded there into a block that applies it — so the clause holds a call and the reachability
     * rule answers, whether or not the helper it was handed to is expanded with it.
     */
    @Test
    void anInvariantHandingOverAPartialHelperIsRejectedByWhatTheClauseReaches() {
        assertEquals(List.of("invariant -> spin"), pathsOf("""
                module demo
                data Item = { n: Int }
                partial let spin (n: Int): Int = spin(n)
                let anyPositive (f: (Int) -> Int, items: List<Item>): Bool =
                    List.all(i -> f(i.n) >= 0, items)
                data X = { items: List<Item> } invariant anyPositive(spin, items)
                """, INVARIANT));
    }

    /** And through a higher-order helper that recurses, which the inlining does not expand — the
     * argument is expanded where it is written, so the call is in the clause either way. */
    @Test
    void andThroughARecursiveHigherOrderHelper() {
        assertEquals(List.of("invariant -> spin"), pathsOf("""
                module demo
                partial let spin (n: Int): Int = spin(n)
                data Tree = { child: Tree?, n: Int }
                let walk (f: (Int) -> Int, t: Tree): Int =
                    match t.child with | Some c -> walk(f, c) | None -> f(t.n)
                data X = { root: Tree } invariant walk(spin, root) >= 0
                """, INVARIANT));
    }

    /** A total helper handed over is untouched: the rule is about the word, not about names in value
     * position. */
    @Test
    void aTotalHelperMayStillBeHandedOver() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo
                data Item = { n: Int }
                data Out = Int
                behavior run : (i: Item) -> Out constructs Out
                let double (n: Int): Int = n * 2
                let apply1 (f: (Int) -> Int, n: Int): Int = f(n)
                let run (i) = Out(apply1(double, i.n))
                """));
    }

    // --- across a module boundary -------------------------------------------

    /** The word travels with the declaration, so an importing module reads it off the helper it names
     * and answers without walking what is behind it. */
    @Test
    void anImportedPartialHelperIsRejectedByTheWordOnItsDeclaration() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compileModules(List.of("""
                module maths exposing ( spin )

                partial let spin (n: Int) : Int = spin(n)
                """, """
                module order exposing ( Out, bill )

                import maths ( spin )

                data Out = { v: Int }

                let wrapped (n: Int): Int = spin(n)

                behavior bill : (n: Int) -> Out constructs Out
                let bill (n) = Out { v = wrapped(n) }
                """)));

        assertEquals("E2001", e.code(), e.getMessage());
        assertTrue(e.getMessage().contains("wrapped -> maths.spin"), e.getMessage());
    }

    /** An imported helper written without the word carries the guarantee for its whole closure — the
     * exporting module enforced the same rule — so the reader stops at the declaration. */
    @Test
    void anUnmarkedImportedHelperIsTakenAtItsWord() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of("""
                module maths exposing ( doubled )

                let doubled (n: Int) : Int = n * 2
                """, """
                module order exposing ( Out, bill )

                import maths ( doubled )

                data Out = { v: Int }

                let wrapped (n: Int): Int = doubled(n)

                behavior bill : (n: Int) -> Out constructs Out
                let bill (n) = Out { v = wrapped(n) }
                """)));
    }

    /**
     * An invariant calling an imported `partial` helper with nothing of this module's in between. The
     * marker is asked of the declaration, so it does not matter whether a helper here happens to name
     * it too — the clause names what it names.
     */
    @Test
    void anInvariantMayNotCallAnImportedPartialHelperDirectly() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compileModules(List.of("""
                module maths exposing ( spin )

                partial let spin (n: Int) : Int = spin(n)
                """, """
                module order

                import maths ( spin )

                data X = { n: Int }
                    invariant spin(n) >= 0
                """)));

        assertTrue(e.getMessage().contains("invariant -> maths.spin"), e.getMessage());
    }

    /**
     * An imported `partial` helper may not be handed over.
     */
    @Test
    void anImportedPartialHelperMayNotBeNamedWhereAValueGoes() {
        assertEquals("E2001",
                assertThrows(CompileException.class, () -> Compiler.compileModules(List.of("""
                        module maths exposing ( spin )

                        partial let spin (n: Int) : Int = spin(n)
                        """, """
                        module order exposing ( Out, bill )

                        import maths ( spin )

                        data Out = { v: Int }

                        let apply1 (f: (Int) -> Int, n: Int): Int = f(n)

                        behavior bill : (n: Int) -> Out constructs Out
                        let bill (n) = Out { v = apply1(spin, n) }
                        """))).code());
    }

    // --- an invariant -------------------------------------------------------

    /**
     * An invariant runs on every construction and must terminate. A total recursive helper is left
     * standing by the inlining, so what the clause names is not all it runs, and the clause is decided
     * by what it reaches. Two declarations are wrong here and both are said: `depth` claims a guarantee
     * it does not carry, and the clause reaches something that carries none.
     */
    @Test
    void anInvariantMayNotReachAPartialHelperBehindARecursiveOne() {
        String src = """
                module demo
                partial let spin (n: Int): Int = spin(n)
                data Tree = { child: Tree?, n: Int }
                let depth (t: Tree): Int =
                    match t.child with
                        | Some c -> depth(c) + 1
                        | None -> spin(t.n)
                data X = { root: Tree } invariant depth(root) >= 0
                """;

        assertEquals(List.of("invariant -> depth -> spin"), pathsOf(src, INVARIANT));
        assertEquals(List.of("depth -> spin"), pathsOf(src, REACHES));
    }
}
