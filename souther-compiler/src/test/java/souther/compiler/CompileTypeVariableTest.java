package souther.compiler;

import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.msg.HelperMessage;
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
            let keep (x: 'a, f: (Int) -> 'a): 'a = x
            let firstOf (g: ('a) -> Bool, f: (Int) -> 'a): 'a = f(1)
            """;

    /**
     * What several arguments say of a variable they say together, however each is written and
     * whichever way the call is read: expanded or left standing, with the functions it is given
     * applied by the callee or not. A list holding nothing says nothing of what it would hold.
     */
    @Test
    void whatTheArgumentsSayOfAVariableTheySayTogether() {
        assertDoesNotThrow(() -> compileCore(SEVERAL + """
                data T = B | A
                let makesT (n: Int): T = B
                let either (f: (Int) -> 'a, g: (Int) -> 'a, h: (Int) -> 'a, c: Bool): 'a =
                    if c then f(1) else if takesS(A) then g(1) else h(1)
                let unused (f: (Int) -> 'a, g: (Int) -> 'a, xs: List<'a>): List<'a> = xs
                let taking (f: ('a) -> Bool, g: ('a) -> Bool): List<'a> = []
                partial let standing (f: (Int) -> 'a, g: (Int) -> 'a, xs: List<'a>, n: Int): 'a =
                    if n == 0 then f(1) else standing(f, g, xs, n - 1)
                partial let after (x: 'a, y: 'a, z: 'a, n: Int): 'a =
                    if n == 0 then z else after(x, y, z, n - 1)

                let chain (f: (Int) -> 'a, g: ('a) -> 'a): List<'a> = []
                partial let walk (xs: List<'a>, f: ('a) -> Bool, g: ('a) -> Bool, n: Int): Bool =
                    if n == 0 then true else walk(xs, f, g, n - 1)

                partial let steps (f: ('a) -> Bool, g: ('a) -> 'a, n: Int): List<'a> =
                    if n == 0 then [] else steps(f, g, n - 1)

                partial let named (p: (S) -> Bool) = steps(p, x -> A, 1)
                let widened (s: S): List<S> = chain(n -> A, x -> s)
                let chosenByCase (s: S): List<A> = taking(
                    (match s with | A -> (x -> takesA(x)) | B -> (x -> takesA(x))), takesS)
                partial let narrowed (y) = walk(y, v -> takesA(v), v -> takesS(v), 1)
                partial let narrowedAtTheCase (n: Int): Bool = narrowed([A])
                let values (s: S): S = last(A, B, s)
                let applied (s: S, c: Bool): S = either(n -> A, n -> B, n -> s, c)
                let emptied (s: S): List<S> = unused(n -> A, n -> s, [])
                let taken (n: Int): List<A> = taking(takesS, takesA)
                partial let left (n: Int): List<T> = List.sort([standing(n -> A, makesT, [], 1)])
                partial let read (s: S, y) = after(A, s, y, 1)
                partial let readAtTheSum (s: S): S = read(s, B)
                let chosen (c: Bool): S = firstOf((if c then takesS else takesS), makesS)
                let kept (s: S): S = keep(s, makesA)
                """));
    }

    /** What a step answers grows what it accumulates in every call its function is handed through,
     *  each of which writes a variable of its own for it. */
    @Test
    void whatAStepAccumulatesGrowsThroughEveryCallItIsHandedTo() {
        assertDoesNotThrow(() -> compileCore(SEVERAL + """
                let inner (step: ('a, Int) -> 'a, seed: 'a, xs: Set<Int>): 'a =
                    Set.fold(step, seed, xs)
                let outer (seed: 'a, step: ('a, Int) -> 'a, xs: Set<Int>): 'a =
                    inner(step, seed, xs)
                let use (s: S, xs: Set<Int>): (S, List<Int>) = outer((A, []), (acc, n) -> (s, [n]), xs)
                """));
    }

    /** A value settles no variable a step may grow: what is said beside the step is said with it,
     *  where the callee applies each of them apart. */
    @Test
    void whatAStepGrowsIsWeighedWithTheFunctionBesideIt() {
        String callee = """
                let each (x: 'a, f: ('a) -> 'a, g: ('a) -> 'a): List<'a> = [f(x), g(x)]
                """;
        for (String given : List.of("x -> s, x -> B", "x -> B, x -> s")) {
            assertDoesNotThrow(() -> compileCore(SEVERAL + callee
                    + "let use (s: S): List<S> = each(A, " + given + ")\n"), given);
        }
    }

    /** What a function answers decides its own variable, though nothing says what it takes, whether
     *  the callee is expanded or left standing. */
    @Test
    void aFunctionNothingSaysTheParameterOfIsHeldToWhatItAnswers() {
        String unused = "let ignore (f: ('a) -> 'b, g: ('a) -> 'b): List<'b> = []\n";
        String standing = """
                partial let ignore (f: ('a) -> 'b, g: ('a) -> 'b): List<'b> = ignore(f, g)
                """;
        for (String callee : List.of(unused, standing)) {
            assertEquals("E1317", refused(callee
                    + "partial let use (n: Int) = ignore(x -> 1, x -> true)\n").diagnostic().code());
            refused(callee + "partial let use (n: Int): List<String> = ignore(x -> 1, x -> 1)\n");
            for (String given : List.of("x -> true, x -> List.length(x)",
                    "x -> List.length(x), x -> true")) {
                assertEquals("E1317", refused(callee + "partial let use (n: Int) = ignore(" + given
                        + ")\n").diagnostic().code(), "it reads at nothing, and is not passed over");
            }
        }
    }

    /** Functions that part leave the variable they answer open, and that is no answer they all go
     *  with, whether the callee is expanded or left standing. */
    @Test
    void functionsThatPartOverAVariableNothingElseSaysAreRefused() {
        for (String callee : List.of("let beside (f: ('a) -> 'a, g: ('a) -> 'a): List<'a> = []\n",
                "partial let beside (f: ('a) -> 'a, g: ('a) -> 'a): List<'a> = beside(f, g)\n")) {
            assertEquals("E1317", refused(callee
                    + "partial let use (n: Int) = beside(x -> A, x -> 1)\n").diagnostic().code());
        }
    }

    /** A function read before a variable it takes grew is read again at what that grew to, whatever
     *  else it takes stays open and wherever it is written among the others. */
    @Test
    void aFunctionIsReadAgainWhereWhatItTakesGrew() {
        assertDoesNotThrow(() -> compileCore(SEVERAL + """
                let ident (x: 'z): 'z = x
                let unseen (f: ('a) -> 'b): List<'b> = []
                let beside (x: 'a, f: ('a, 'b) -> 'a): List<'b> = []
                let firstTaking (p: ('a, 'b) -> 'b, q: ('b) -> 'a, r: ('a) -> 'a): List<'b> = []
                let lastTaking (r: ('a) -> 'a, q: ('b) -> 'a, p: ('a, 'b) -> 'b): List<'b> = []

                let open (n: Int) = unseen(ident)
                let grown (s: S) = beside(B, (x, y) -> s)
                let ahead (s: S) = firstTaking((x, y) -> x, x -> B, x -> s)
                let behind (s: S) = lastTaking(x -> s, x -> B, (x, y) -> x)
                """));
    }

    /** A variable of the signature that nothing settles is no type to weigh another by, so the call
     *  is taken whichever function is written first, and expanded or left standing alike. */
    @Test
    void aVariableNothingSettlesDecidesNothingOfAnother() {
        String call = """
                %slet call (p: ('b) -> 'a, q: ('b) -> 'a, n: Int): List<'a> = %s
                partial let use (s: S) = call(%s, 0)
                """;
        String standing = "if n == 0 then [] else call(p, q, n - 1)";
        for (String given : List.of("x -> x, x -> s", "x -> s, x -> x")) {
            assertDoesNotThrow(() -> compileCore(SEVERAL + call.formatted("", "[]", given)), given);
            assertDoesNotThrow(() -> compileCore(SEVERAL
                    + call.formatted("partial ", standing, given)), given);
        }
    }

    /** What a value begins grows by all that the functions of a round answer together, though a
     *  position of it is open. */
    @Test
    void whatAValueBeginsGrowsBesideAPositionLeftOpen() {
        for (String callee : List.of("""
                data T = B | A
                let call (x: 'a, f: ('a) -> 'a, g: ('b) -> 'a): List<'a> = []
                """, """
                data T = B | A
                partial let call (x: 'a, f: ('a) -> 'a, g: ('b) -> 'a): List<'a> = call(x, f, g)
                """)) {
            assertDoesNotThrow(() -> compileCore(SEVERAL + callee
                    + "partial let use (s: S) = call((A, []), p -> (s, []), x -> (B, []))\n"));
            assertEquals("E1816", refused(callee + """
                    partial let use (s: S, t: T) =
                        List.map(p -> { let (x, y) = p
                            List.sort([x]) }, call((s, []), p -> (t, []), x -> (s, [x])))
                    """).diagnostic().code(), "neither name is taken");
        }
    }

    /** What one function answers holds something open that another, read once more is known, fills. */
    @Test
    void functionsReadOneAfterAnotherFillWhatIsOpenInTurn() {
        for (String callee : List.of("", "partial ")) {
            assertDoesNotThrow(() -> compileCore("""
                    module souther.gen
                    %slet call (x: 'a, f: ('a) -> 'a, h: ('a) -> 'b, g: ('a, 'b) -> 'a): List<'a> = []
                    partial let use (n: Int) = call([], p -> [[]], p -> [1],
                        (p, q) -> if List.length(q) == 1 then [[[]]] else [[[]]])
                    """.formatted(callee)));
        }
    }

    /** Each position of what functions answer is decided by all of them, though another position is
     *  open, whichever is written first and expanded or left standing alike. */
    @Test
    void aPositionLeftOpenHoldsNoneOfThoseBesideIt() {
        String declared = """
                data T = B | A
                %slet call (p: ('b) -> 'a, q: ('b) -> 'a, n: Int): List<'a> = %s
                """;
        String standing = "if n == 0 then [] else call(p, q, n - 1)";
        for (String callee : List.of(declared.formatted("", "[]"),
                declared.formatted("partial ", standing))) {
            for (String given : List.of("x -> (x, A), x -> (s, x)", "x -> (s, x), x -> (x, A)")) {
                assertDoesNotThrow(() -> compileCore(SEVERAL + callee
                        + "partial let use (s: S) = call(" + given + ", 0)\n"), given);
            }
            for (String given : List.of("x -> (x, s), x -> (x, t)", "x -> (x, t), x -> (x, s)")) {
                assertEquals("E1816", refused(callee + """
                        partial let use (s: S, t: T) =
                            List.map(p -> { let (x, y) = p
                                List.sort([y]) }, call(%s, 0))
                        """.formatted(given)).diagnostic().code(), "neither name is taken: " + given);
            }
            for (String given : List.of("x -> x, x -> [[], x]", "x -> [[], x], x -> x")) {
                assertEquals("E1317", refused(callee + "partial let use (n: Int) = call(" + given
                        + ", 0)\n").diagnostic().code(), "it has no end, and is not passed over");
            }
        }
    }

    /** What three functions sharing two open variables answer comes to one type, whichever of them is
     *  written first and expanded or left standing alike. */
    @Test
    void functionsSharingOpenVariablesAreTakenInAnyOrder() {
        String parameters = "p: ('b, 'c) -> 'a, q: ('b, 'c) -> 'a, r: ('b, 'c) -> 'a";
        for (String callee : List.of("let call (" + parameters + "): List<'a> = []\n",
                "partial let call (" + parameters + "): List<'a> = call(p, q, r)\n")) {
            for (String given : List.of("(x, y) -> (x, s), (x, y) -> (A, y), (x, y) -> (B, x)",
                    "(x, y) -> (x, s), (x, y) -> (B, x), (x, y) -> (A, y)")) {
                assertDoesNotThrow(() -> compileCore(SEVERAL + callee
                        + "partial let use (s: S) = call(" + given + ")\n"), given);
            }
        }
    }

    /** What one variable is may be filled from positions of another, one after the other. That has an
     *  end where no position is filled from itself, and none where one is by way of the other. */
    @Test
    void whatIsFilledFromAnotherVariableHasAnEnd() {
        String shifts = "p -> { let (x, y, z) = p\n ([y], [z], []) }";
        assertDoesNotThrow(() -> compileCore("""
                module souther.gen
                partial let call (seed: 'a, f: ('a) -> 'a, g: ('a) -> 'b): List<'b> = call(seed, f, g)
                partial let use (n: Int) = call(([], [], []), %s, p -> { let (x, y, z) = p
                    x })
                let applied (seed: 'a, f: ('a) -> 'a): 'a = List.fold((acc, n) -> f(acc), seed, [1])
                let read (n: Int) = applied(([], [], []), %s)
                """.formatted(shifts, shifts)));
        assertEquals("E1317", refused("""
                partial let call (seed: 'a, f: ('a) -> 'b, g: ('b) -> 'a): List<'b> = call(seed, f, g)
                partial let use (n: Int) = call([], x -> [x], x -> x)
                """).diagnostic().code());
        assertEquals("E1806", refused("""
                let applied (seed: 'a, f: ('a) -> 'a): 'a = List.fold((acc, n) -> f(acc), seed, [1])
                let read (n: Int) = applied([], x -> [x])
                """).diagnostic().code());
        assertEquals("E1317", refused("""
                let round (f: ('a) -> 'b, g: ('b) -> 'a, seed: 'a): 'a = g(f(seed))
                let read (n: Int) = round(x -> [x], x -> x, [])
                """).diagnostic().code(), "each is applied once, at less than it answers for");
    }

    /** A function answering what it takes inside a list is of no type, whether nothing begins the
     *  variable or what begins it answers no value. */
    @Test
    void aFunctionOfNoTypeIsRefusedWhateverBeginsTheVariable() {
        for (String use : List.of("""
                partial let call (f: ('a) -> 'a): List<'a> = call(f)
                partial let use (n: Int): List<List<Int>> = call(x -> [x])
                """, """
                partial let call (p: ('c) -> 'b, q: ('b) -> 'c): List<'b> = call(p, q)
                partial let use (n: Int) = call(x -> [x], y -> [y])
                """)) {
            assertEquals("E1317", refused(use).diagnostic().code(), use);
        }
        for (String seed : List.of("unreachable \"x\"", "[unreachable \"x\"]")) {
            assertEquals("E1806", refused("let use (n: Int) = List.fold((a, x) -> [a], " + seed
                    + ", [1])\n").diagnostic().code(), seed);
        }
    }

    /** A call left standing in the body of its own declaration has the variables of that call, and
     *  what it is given there is of the declaration's: one that hands the two over in turn settles
     *  each as the other. */
    @Test
    void aStandingCallTakesTheVariablesOfTheBodyItIsInAsTypes() {
        String swap = """
                partial let swap (f: ('a) -> 'b, x: 'a, g: ('b) -> 'a, y: 'b, n: Int): 'b =
                    if n == 0 then y else f(swap(g, y, f, x, n - 1))
                partial let use (s: S) = swap(x -> 1, s, y -> s, %s, 0)
                """;
        assertDoesNotThrow(() -> compileCore(SEVERAL + swap.formatted("2")));
        refused(swap.formatted("\"no\""));
    }

    /** A function a body was given, applied to what the declaration did not say it takes. Where every
     *  use expands the body, the expansion says what the variable is and holds the function to it. A
     *  body emitted once is every caller's, and may not choose for them. */
    @Test
    void aBodyMayChooseWhatItWasGivenTakesOnlyWhereEveryUseExpandsIt() {
        String asks = "%slet asks (p: ('b) -> Bool, n: Int): Bool = %s\n";
        String expanded = asks.formatted("", "p(1)");
        String emitted = asks.formatted("partial ", "if n == 0 then p(1) else asks(p, n - 1)");
        String onAnInt = "partial let use (n: Int) = asks(x -> x > 1, n)\n";

        assertDoesNotThrow(() -> compileCore(SEVERAL + expanded + onAnInt));
        assertEquals("E1317", refused(expanded + "let use (n: Int) = asks(takesS, n)\n")
                .diagnostic().code());
        assertEquals("E1317", refused(emitted + onAnInt).diagnostic().code());
    }

    /** The names a position writes for one variable are weighed together: where they are two, the
     *  variable has neither, and neither's order, wherever each is written. */
    @Test
    void whatThePositionExpectsOfSeveralIsNotReadInTheOrderItIsWritten() {
        for (String expected : List.of("(S, T, S)", "(S, S, T)", "(T, S, S)")) {
            assertEquals("E1816", refused("""
                    data T = B | A
                    partial let triple (f: ('a) -> Bool, x: 'a, n: Int): ('a, 'a, 'a) =
                        if n == 0 then (x, x, x) else triple(f, x, n - 1)
                    partial let use (n: Int): %s =
                        triple(x -> List.length(List.sort([x])) > 0, A, 1)
                    """.formatted(expected)).diagnostic().code(), expected);
        }
    }

    @Test
    void valuesThatGoTogetherAtNothingAreRefused() {
        refused("let use (n: Int) = last(A, B, A)\n");
    }

    /** What a function takes has to take whatever the values given are. */
    @Test
    void aFunctionTakingLessThanTheValuesGivenIsRefused() {
        refused("let use (s: S) = both(A, takesA, s)\n");
    }

    /** And whatever the function beside it answers. */
    @Test
    void aFunctionTakingLessThanAnotherAnswersIsRefused() {
        refused("let use (s: S) = firstOf(takesA, n -> s)\n");
    }

    /** A choice of functions inside another is held as one standing alone is, though the outer one
     *  is read before what it takes is known. */
    @Test
    void aFunctionChosenInsideAnotherIsHeldToo() {
        refused("""
                let use (c: Bool) = firstOf((if c then
                    (x -> takesS(firstOf((if c then takesS else takesA), makesS)))
                    else takesS), makesS)
                """);
    }

    /** A value is bound at what the values say, and a function answering more is not given there. */
    @Test
    void aFunctionAnsweringMoreThanTheValuesIsRefused() {
        refused("let use (n: Int) = keep(A, makesS)\n");
    }

    /** The report names what the parameter was before the block, which is what the block is not. */
    @Test
    void aBlockAnsweringWhatDoesNotGoWithTheRestIsReportedAgainstTheRest() {
        assertEquals(new HelperMessage.TheBlockAnswersAnotherType("g", "either", "Int", "S"),
                refused("""
                        let either (f: (Int) -> 'a, g: (Int) -> 'a, c: Bool): 'a =
                            if c then f(1) else g(1)
                        let use (s: S, c: Bool) = either(n -> 1, n -> s, c)
                        """).diagnostic().said());
    }

    /** A step is read against the accumulator the rest settle, whatever functions stand beside it. */
    @Test
    void aStepIsReportedAgainstItsAccumulatorBesideOtherFunctions() {
        String besideOthers = """
                partial let drive (step: ('s, Int) -> 's, seed: 's, f: (Int) -> 'b, g: (Int) -> 'b,
                        n: Int): 's = if n == 0 then seed else drive(step, seed, f, g, n - 1)
                partial let use (n: Int) = drive((acc, k) -> B, A, k -> 1, k -> 2, 3)
                """;
        String afterAnother = """
                partial let drive (step: ('s, Int) -> 's, first: (Int) -> 's, n: Int): 's =
                    if n == 0 then first(1) else drive(step, first, n - 1)
                partial let use (n: Int) = drive((acc, k) -> B, k -> A, 3)
                """;
        for (String model : List.of(besideOthers, afterAnother)) {
            assertEquals(new HelperMessage.TheStepAnswersAnotherTypeThanTheAccumulator("drive",
                    "B", "A"), refused(model).diagnostic().said());
        }
    }

    private static CompileException refused(String use) {
        return assertThrows(CompileException.class, () -> compileCore(SEVERAL + use));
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
