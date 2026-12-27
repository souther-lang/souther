package souther.compiler;

import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.CompileException;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.query.Compilation;


import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Type variables {@code 'a} (ADR-0028) are written only in the shipped core. A non-recursive core
 * helper that carries one is monomorphised by inline expansion — the variable resolves to the
 * concrete argument type at each call site — so no polymorphic method is emitted. A user module may
 * not write a type variable at all; that is what keeps user models bounded.
 */
class CompileTypeVariableTest {

    /** Compiles a core (reserved-namespace) module, which the user-facing guard would reject. */
    private static Map<String, ClassFileImage> compileCore(String src) {
        Compilation compilation = Compilation.ofCoreSource(src);
        compilation.answerEverything();
        CompileException failed = compilation.failure();
        if (failed != null) {
            throw failed;
        }
        return compilation.classes();
    }

    @Test
    void aCoreGenericHelperMonomorphisesByInlining() throws Exception {
        // `identity` is written once with `'a`; the `Int` call site resolves it to Int on inlining.
        String core = """
                module souther.gen

                data In = { v: Int }
                data Out = { v: Int }

                behavior echo : (i: In) -> Out constructs Out

                let identity (x: 'a) = x
                let echo (i) = Out { v = identity(i.v) }
                """;
        BytesClassLoader loader = new BytesClassLoader(compileCore(core), getClass().getClassLoader());
        Object in = Codecs.decoded(loader, "souther.gen.In", Map.of("v", 7L));
        Object out = Codecs.apply(Emitted.behavior(loader, "souther.gen", "echo")
                .getConstructor().newInstance(), in);
        assertEquals(7L, ((Map<?, ?>) Codecs.encode(loader, "souther.gen.Out", out)).get("v"),
                "identity returns its argument unchanged");
    }

    @Test
    void aTypeVariableInAListPositionIsAllowedInTheCore() {
        String core = """
                module souther.gen
                let firstOr (xs: List<'a>, fallback: 'a) = fallback
                """;
        assertDoesNotThrow(() -> compileCore(core));
    }

    @Test
    void aUserModuleCannotWriteATypeVariable() {
        String user = """
                module demo
                data Out = { v: Int }
                behavior echo : (i: Out) -> Out constructs Out
                let identity (x: 'a) = x
                let echo (i) = i
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(user));
        assertEquals(true, e.getMessage().contains("type variable"), e.getMessage());
    }

    /**
     * A declared return that names a type variable reaches the body it is a declaration into.
     *
     * <p>{@code (xs: List<'a>) : List<'a>} says the result holds what the argument held, and one
     * application decides that variable once, over the parameters and the result together. So a body
     * that says nothing about what it answers — here an empty collection, which says nothing about
     * what it holds — answers what the argument decided (issue #318).
     *
     * <p>Held both ways. The empty-collection bottom fits every element type, so a call that answered
     * it would pass wherever this one does and the agreeing half alone would prove nothing: the half
     * that shows the relation is the one where the caller wants a different element and is refused.
     */
    @Test
    void aDeclaredReturnNamingAVariableReachesABodyThatSaysNothing() throws Exception {
        String core = """
                module souther.gen

                data In = { names: List<String> }
                data Out = { kept: List<String> }

                behavior run : (i: In) -> Out constructs Out

                let emptyLike (xs: List<'a>): List<'a> = []

                let run (i) = Out { kept = emptyLike(i.names) ++ i.names }
                """;
        BytesClassLoader loader = new BytesClassLoader(compileCore(core), getClass().getClassLoader());
        Object in = Codecs.decoded(loader, "souther.gen.In", Map.of("names", List.of("a", "b")));
        Object out = Codecs.apply(Emitted.behavior(loader, "souther.gen", "run")
                .getConstructor().newInstance(), in);
        assertEquals(List.of("a", "b"),
                ((Map<?, ?>) Codecs.encode(loader, "souther.gen.Out", out)).get("kept"),
                "the empty result holds Strings because the argument did");
    }

    @Test
    void andWhatItAnswersIsTheArgumentsElementAndNotWhateverThePositionWants() {
        String core = """
                module souther.gen

                data In = { names: List<String> }
                data Out = { counts: List<Int> }

                behavior run : (i: In) -> Out constructs Out

                let emptyLike (xs: List<'a>): List<'a> = []

                let run (i) = Out { counts = emptyLike(i.names) }
                """;
        CompileException e = assertThrows(CompileException.class, () -> compileCore(core));
        assertInstanceOf(DataMessage.AFieldExpectsAnotherType.class, e.diagnostic().said(),
                "the call answers a list of Strings, which the field does not take: " + e.getMessage());
    }

    /**
     * And the argument is what decides it. Two calls of one such helper at two element types are two
     * applications, and neither is held to what the other decided.
     */
    @Test
    void twoCallsOfOneVariableReturningHelperDecideSeparately() throws Exception {
        String core = """
                module souther.gen

                data In = { names: List<String>, counts: List<Int> }
                data Out = { names: List<String>, counts: List<Int> }

                behavior run : (i: In) -> Out constructs Out

                let emptyLike (xs: List<'a>): List<'a> = []

                let run (i) = Out {
                    names = emptyLike(i.names) ++ i.names,
                    counts = emptyLike(i.counts) ++ i.counts
                }
                """;
        BytesClassLoader loader = new BytesClassLoader(compileCore(core), getClass().getClassLoader());
        Object in = Codecs.decoded(loader, "souther.gen.In",
                Map.of("names", List.of("a"), "counts", List.of(1L)));
        Map<?, ?> out = (Map<?, ?>) Codecs.encode(loader, "souther.gen.Out",
                Codecs.apply(Emitted.behavior(loader, "souther.gen", "run")
                        .getConstructor().newInstance(), in));
        assertEquals(List.of("a"), out.get("names"), "one call answers a list of Strings");
        assertEquals(List.of(1L), out.get("counts"), "the other answers a list of Ints");
    }

    /**
     * A signature relates a function parameter to a value parameter, and that reaches the caller
     * whether or not the callee applies the function.
     *
     * <p>{@code witness (f: ('a) -> Bool, x: 'a)} says {@code x} is what {@code f} takes. The lambda
     * says {@code Int}, so {@code y} is an {@code Int} — and it says so although {@code witness}
     * never applies {@code f}, which means no application inside the body reproduces the relation and
     * the lambda leaves no binding behind. Whether the callee happens to use its function parameter
     * is not something a caller's typing should turn on (issue #320).
     */
    @Test
    void aFunctionParameterTheCalleeNeverAppliesStillSaysWhatItSaid() {
        String core = """
                module souther.gen
                let witness (f: ('a) -> Bool, x: 'a) = true
                let use (y) = witness((z) -> z == 1, y)
                """;
        assertDoesNotThrow(() -> compileCore(core), "the lambda decides what `y` is");
    }

    /** Signatures writing one variable at several parameters, and what is given to them. */
    private static final String SEVERAL = """
            module souther.gen
            data A
            data B
            data S = A | B
            let takesA (x: A): Bool = true
            let takesS (x: S): Bool = true
            let makesA (n: Int): A = A
            let makesS (n: Int): S = B
            let last (x: 'a, y: 'a, z: 'a): 'a = z
            let both (x: 'a, f: ('a) -> Bool, y: 'a): Bool = f(x) && f(y)
            let either (f: (Int) -> 'a, g: (Int) -> 'a, c: Bool): 'a = if c then f(1) else g(1)
            let keep (x: 'a, f: (Int) -> 'a): 'a = x
            data T = B | A
            let makesT (n: Int): T = B
            let first (f: (Int) -> 'a, g: ('a) -> Bool): 'a = f(1)
            let firstOf (g: ('a) -> Bool, f: (Int) -> 'a): 'a = f(1)
            partial let pick (f: (Int) -> 'a, g: (Int) -> 'a, n: Int): 'a =
                if n == 0 then f(1) else pick(f, g, n - 1)
            partial let picks (f: (Int) -> List<'a>, g: (Int) -> List<'a>, n: Int): List<'a> =
                if n == 0 then f(1) else picks(f, g, n - 1)
            partial let after (x: 'a, y: 'a, z: 'a, n: Int): 'a = if n == 0 then z else after(x, y, z, n - 1)
            """;

    /** Two cases that go together at nothing go together at the sum a third argument is of. */
    @Test
    void whicheverOfTheArgumentsIsWrittenFirstDecidesNothing() {
        for (String arguments : new String[] {"A, B, s", "A, s, B", "s, A, B"}) {
            assertDoesNotThrow(() -> compileCore(
                    SEVERAL + "let use (s: S): S = last(" + arguments + ")\n"), arguments);
        }
        assertThrows(CompileException.class,
                () -> compileCore(SEVERAL + "let use (n: Int) = last(A, B, A)\n"));
    }

    /** What a function takes has to take whatever the values given are. */
    @Test
    void aFunctionTakingLessThanTheValuesGivenIsRefused() {
        assertDoesNotThrow(() -> compileCore(SEVERAL + "let use (s: S) = both(A, takesS, s)\n"));
        for (String arguments : new String[] {"A, takesA, s", "s, takesA, A"}) {
            assertThrows(CompileException.class, () -> compileCore(
                    SEVERAL + "let use (s: S) = both(" + arguments + ")\n"), arguments);
        }
    }

    /** Where only what functions answer says what the variable is, they say it together too. */
    @Test
    void whatTwoFunctionsAnswerIsTakenTogether() {
        for (String functions : new String[] {"makesA, makesS", "makesS, makesA",
                "makesA, n -> s", "n -> s, makesA", "n -> A, n -> s", "n -> s, n -> A"}) {
            assertDoesNotThrow(() -> compileCore(SEVERAL
                    + "let use (s: S, c: Bool): S = either(" + functions + ", c)\n"), functions);
        }
    }

    /** What a function takes is held to what the functions beside it answer, read before the callee's
     *  body or in it, and whether or not the body applies it. */
    @Test
    void aFunctionTakingLessThanAnotherAnswersIsRefused() {
        for (String answers : new String[] {"makesS", "n -> s",
                "(if c then makesS else makesS)"}) {
            assertDoesNotThrow(() -> compileCore(SEVERAL
                    + "let use (s: S, c: Bool) = first(" + answers + ", takesS)\n"), answers);
            assertThrows(CompileException.class, () -> compileCore(SEVERAL
                    + "let use (s: S, c: Bool) = first(" + answers + ", takesA)\n"), answers);
            assertDoesNotThrow(() -> compileCore(SEVERAL
                    + "let use (s: S, c: Bool) = firstOf((if c then takesS else takesS), "
                    + answers + ")\n"), answers);
            for (String takes : new String[] {"takesA else takesA", "takesS else takesA",
                    "(x -> takesA(x)) else (x -> true)"}) {
                assertThrows(CompileException.class, () -> compileCore(SEVERAL
                        + "let use (s: S, c: Bool) = firstOf((if c then " + takes + "), "
                        + answers + ")\n"), takes + ", " + answers);
            }
        }
    }

    /** A choice of functions inside another is held as one standing alone is, though the outer one
     *  is read before what it takes is known. */
    @Test
    void aFunctionChosenInsideAnotherIsHeldToo() {
        String nested = """
                let use (c: Bool) = firstOf((if c then
                    (x -> takesS(firstOf((if c then %s else takesS), makesS)))
                    else takesS), makesS)
                """;
        assertDoesNotThrow(() -> compileCore(SEVERAL + nested.formatted("takesS")));
        assertThrows(CompileException.class,
                () -> compileCore(SEVERAL + nested.formatted("takesA")));
    }

    /** A call left standing takes what its functions answer together as an expanded one does, and
     *  names no sum none of them does. */
    @Test
    void whatTwoFunctionsAnswerACallLeftStandingIsTakenTogether() {
        for (String functions : new String[] {"makesA, makesT", "makesT, makesA",
                "n -> A, makesT"}) {
            assertDoesNotThrow(() -> compileCore(SEVERAL
                    + "partial let use (n: Int): List<T> = List.sort([pick(" + functions
                    + ", 1)])\n"), functions);
        }
        for (String functions : new String[] {"n -> [A], n -> [s]", "n -> [s], n -> [A]"}) {
            assertDoesNotThrow(() -> compileCore(SEVERAL
                    + "partial let use (s: S): List<S> = picks(" + functions + ", 1)\n"),
                    functions);
        }
        assertThrows(CompileException.class, () -> compileCore(SEVERAL
                + "partial let use (n: Int) = pick(m -> A, m -> B, 1)\n"));
    }

    /** A value is bound at what the values say, and a function answering more is not given there. */
    @Test
    void aFunctionAnsweringMoreThanTheValuesIsRefused() {
        assertDoesNotThrow(() -> compileCore(SEVERAL + "let use (s: S) = keep(s, makesA)\n"));
        assertThrows(CompileException.class,
                () -> compileCore(SEVERAL + "let use (n: Int) = keep(A, makesS)\n"));
    }

    /** What a parameter handed to a call left standing is read as is what the arguments beside it
     *  say together, so it takes what the application does. */
    @Test
    void aParameterIsReadAtWhatTheArgumentsBesideItSayTogether() {
        for (String beside : new String[] {"A, s, y", "s, A, y"}) {
            assertDoesNotThrow(() -> compileCore(SEVERAL + "partial let use (s: S, y) = after("
                    + beside + ", 1)\npartial let call (s: S): S = use(s, B)\n"), beside);
        }
    }

    /** And it is the lambda that decides it. One whose own body says nothing about its parameter
     * settles nothing, and the parameter is as open as it was. */
    @Test
    void aLambdaThatSaysNothingAboutItsParameterSettlesNothing() {
        String core = """
                module souther.gen
                let witness (f: ('a) -> Bool, x: 'a) = true
                let use (y) = witness((z) -> true, y)
                """;
        CompileException e = assertThrows(CompileException.class, () -> compileCore(core));
        assertEquals(true, e.getMessage().contains("`y`"),
                "`y` is still undetermined, and the report says so: " + e.getMessage());
    }
}
