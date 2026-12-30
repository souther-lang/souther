package souther.compiler;

import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.diag.CompileException;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.query.Compilation;


import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
        checks(core);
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
        checks(core);
    }

    /** One signature each written twice: a body every call expands, and one every call leaves
     *  standing. Neither body says anything of how its parameters are related. */
    private static final String EITHER_WAY = """
            let beside (a: 'a, b: Option<'a>): Int = 1
            partial let besideStanding (a: 'a, b: Option<'a>): Int = besideStanding(a, b)
            let through (f: ('acc, 'a) -> 'acc, seed: 'acc, x: 'a): Int = 1
            partial let throughStanding (f: ('acc, 'a) -> 'acc, seed: 'acc, x: 'a): Int =
                throughStanding(f, seed, x)
            let answered (f: (Int) -> 'a, x: 'a): Int = 1
            partial let answeredStanding (f: (Int) -> 'a, x: 'a): Int = answeredStanding(f, x)
            let sized (f: ('a) -> Int, xs: List<'a>): Int = 1
            partial let sizedStanding (f: ('a) -> Int, xs: List<'a>): Int = sizedStanding(f, xs)
            """;

    /**
     * What a call asks of a parameter follows from the signature and what stands at its other
     * positions: a value, what a function given is handed at what the values say, what it answers,
     * and what it is handed where it reads the parameter as well. Which way the call is read is no
     * part of that, and neither is what the callee's body does.
     */
    @Test
    void aCallAsksTheSameOfItsArgumentsWhetherItIsExpandedOrStands() {
        StringBuilder uses = new StringBuilder(EITHER_WAY);
        List<String> refused = new ArrayList<>();
        for (String way : List.of("", "Standing")) {
            uses.append("""
                    partial let value%1$s (o) = beside%1$s(0, o)
                    partial let step%1$s (x) = through%1$s((acc, v) -> List.append(acc, [v]), [0], x)
                    partial let answer%1$s (x) = answered%1$s(n -> n + 1, x)
                    partial let reads%1$s (xs) = sized%1$s(v -> v * 2 + List.length(xs), xs)
                    partial let inside%1$s (o) = sized%1$s(v -> v + o, [1])
                    partial let fits%1$s (o: Option<Int>): Int = value%1$s(o) + step%1$s(1)
                        + answer%1$s(1) + reads%1$s([1]) + inside%1$s(1)
                    """.formatted(way));
            refused.addAll(List.of(
                    "partial let wrong (o: Option<String>): Int = value" + way + "(o)",
                    "partial let wrong (s: String): Int = step" + way + "(s)",
                    "partial let wrong (s: String): Int = answer" + way + "(s)",
                    "partial let wrong (s: List<String>): Int = reads" + way + "(s)",
                    "partial let wrong (s: String): Int = inside" + way + "(s)"));
        }
        // What is refused is the calls listed and nothing else, so what fits is taken.
        eachRefused(uses.toString(), refused);
    }

    /**
     * What stands beside a parameter says how narrow it may not be wherever it stands beside it, so
     * whatever takes the parameter is what says its type: a value wider than the parameter beside
     * it, and one narrower than what a caller hands over. Which of the two is written first is no
     * part of it.
     */
    @Test
    void whatStandsBesideAParameterDoesNotSayItsTypeWhereSomethingTakesIt() {
        StringBuilder uses = new StringBuilder(SEVERAL);
        for (String beside : List.of("if n > 0 then %s else o", "[%s, o]", "%s == o",
                "last(%s, o, o)", "Map.updateOrInsert(1, o, v -> A, Map.singleton(1, %s))",
                "match m with | None -> %s | Some x -> o")) {
            uses.append("""
                    let wideFirst%1$d (n: Int, m: Option<Int>, s: S, o) = (%2$s, takesA(o))
                    let wideLast%1$d (n: Int, m: Option<Int>, s: S, o) = (takesA(o), %2$s)
                    let narrowFirst%1$d (n: Int, m: Option<Int>, s: S, o) = (%3$s, takesS(o))
                    let narrowLast%1$d (n: Int, m: Option<Int>, s: S, o) = (takesS(o), %3$s)
                    let call%1$d (s: S) = (wideFirst%1$d(1, None, s, A), wideLast%1$d(1, None, s, A),
                        narrowFirst%1$d(1, None, s, s), narrowLast%1$d(1, None, s, s))
                    """.formatted(uses.length(), beside.formatted("s"), beside.formatted("A")));
        }
        checks(uses.toString());
    }

    /** Of several places that take a parameter it is what all of them take, in whichever order they
     *  are written, and one that goes with none of the others is refused where it stands. A value
     *  the parameter is part of is asked for what the uses of its binding take. */
    @Test
    void aParameterIsWhatEveryPlaceThatTakesItTakes() {
        String uses = """
                let wideFirst (o) = (takesS(o), takesA(o))
                let narrowFirst (o) = (takesA(o), takesS(o))
                let inAClosure (xs) = (List.filter(v -> takesS(v), xs), List.all(v -> takesA(v), xs))
                let bound (n: Int, o) = {
                    let r = if n > 0 then A else o
                    (takesA(r), takesS(o))
                }
                """;
        checks(SEVERAL + uses + """
                let fits (n: Int) = (wideFirst(A), narrowFirst(A), inAClosure([A]), bound(n, A))
                """);
        eachRefused(uses, List.of(
                "let wrong (s: S) = wideFirst(s)",
                "let wrong (s: S) = narrowFirst(s)",
                "let wrong (s: S) = inAClosure([s])",
                "let wrong (s: S) = bound(1, s)",
                "let wrong (o) = (takesA(o), String.length(o))"));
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
        checks(SEVERAL + """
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
                """);
    }

    /**
     * A value given says what a variable is no narrower than, and a parameter beside it is not held
     * to that: it is what everything that is handed the variable takes, which is a function given or
     * the position the call stands in, and otherwise what another use of the parameter takes. Where
     * nothing takes it, it is what the value is.
     */
    @Test
    void aParameterIsAsWideAsWhatTakesItAndNotAsNarrowAsTheValueBesideIt() {
        String uses = """
                let toA (s: S): A = A
                let byAFunction (y) = both(A, v -> takesS(v), y)
                let byThePosition (y): S = last(y, y, A)
                let byWhatItRewrites (m) = Map.updateOrInsert(1, A, v -> toA(v), m)
                let byTheValue (o) = Option.withDefault(A, o)
                let takesAny (o: Option<S>): Bool = true
                let byALaterUse (o) = {
                    let d = Option.withDefault(A, o)
                    let t = takesAny(o)
                    (d, t)
                }
                let united (m: Map<Int, S>): Bool = true
                let byAUseAfterAClosure (o) = {
                    let u = Map.union(Map.singleton(1, A), o)
                    let t = united(o)
                    (u, t)
                }
                """;
        checks(SEVERAL + uses + """
                let function (n: Int): Bool = byAFunction(B)
                let position (n: Int): S = byThePosition(B)
                let rewrites (m: Map<Int, S>): Map<Int, S> = byWhatItRewrites(m)
                let value (o: Option<A>): A = byTheValue(o)
                let later (o: Option<S>): (S, Bool) = byALaterUse(o)
                let after (m: Map<Int, S>): (Map<Int, S>, Bool) = byAUseAfterAClosure(m)
                """);
        eachRefused(uses, List.of("let wrong (o: Option<B>): S = byTheValue(o)"));
    }

    /** What a step answers grows what it accumulates in every call its function is handed through,
     *  each of which writes a variable of its own for it. */
    @Test
    void whatAStepAccumulatesGrowsThroughEveryCallItIsHandedTo() {
        checks(SEVERAL + """
                let inner (step: ('a, Int) -> 'a, seed: 'a, xs: Set<Int>): 'a =
                    Set.fold(step, seed, xs)
                let outer (seed: 'a, step: ('a, Int) -> 'a, xs: Set<Int>): 'a =
                    inner(step, seed, xs)
                let use (s: S, xs: Set<Int>): (S, List<Int>) = outer((A, []), (acc, n) -> (s, [n]), xs)
                """);
    }

    /** A value settles no variable a step may grow: what is said beside the step is said with it,
     *  where the callee applies each of them apart. */
    @Test
    void whatAStepGrowsIsWeighedWithTheFunctionBesideIt() {
        checks(SEVERAL + """
                let each (x: 'a, f: ('a) -> 'a, g: ('a) -> 'a): List<'a> = [f(x), g(x)]
                let first (s: S): List<S> = each(A, x -> s, x -> B)
                let second (s: S): List<S> = each(A, x -> B, x -> s)
                """);
    }

    /** What a function answers decides its own variable, though nothing says what it takes, whether
     *  the callee is expanded or left standing. */
    @Test
    void aFunctionNothingSaysTheParameterOfIsHeldToWhatItAnswers() {
        Map<String, String> uses = new LinkedHashMap<>();
        for (String callee : List.of("ignore", "standing")) {
            String use = "partial let f (n: Int) = " + callee;
            uses.put(use + "(x -> 1, x -> true)", "E1317");
            uses.put("partial let f (n: Int): List<String> = " + callee + "(x -> 1, x -> 1)",
                    "E1812");
            // One that reads at nothing is not passed over.
            uses.put(use + "(x -> true, x -> List.length(x))", "E1317");
            uses.put(use + "(x -> List.length(x), x -> true)", "E1317");
        }
        eachRefused("""
                let ignore (f: ('a) -> 'b, g: ('a) -> 'b): List<'b> = []
                partial let standing (f: ('a) -> 'b, g: ('a) -> 'b): List<'b> = standing(f, g)
                """, uses);
    }

    /** Functions that part leave the variable they answer open, and that is no answer they all go
     *  with, whether the callee is expanded or left standing. */
    @Test
    void functionsThatPartOverAVariableNothingElseSaysAreRefused() {
        eachRefused("""
                let beside (f: ('a) -> 'a, g: ('a) -> 'a): List<'a> = []
                partial let standing (f: ('a) -> 'a, g: ('a) -> 'a): List<'a> = standing(f, g)
                """, List.of("partial let f (n: Int) = beside(x -> A, x -> 1)",
                "partial let f (n: Int) = standing(x -> A, x -> 1)"));
    }

    /** A function read before a variable it takes grew is read again at what that grew to, whatever
     *  else it takes stays open and wherever it is written among the others. */
    @Test
    void aFunctionIsReadAgainWhereWhatItTakesGrew() {
        checks(SEVERAL + """
                let ident (x: 'z): 'z = x
                let unseen (f: ('a) -> 'b): List<'b> = []
                let beside (x: 'a, f: ('a, 'b) -> 'a): List<'b> = []
                let firstTaking (p: ('a, 'b) -> 'b, q: ('b) -> 'a, r: ('a) -> 'a): List<'b> = []
                let lastTaking (r: ('a) -> 'a, q: ('b) -> 'a, p: ('a, 'b) -> 'b): List<'b> = []

                let open (n: Int) = unseen(ident)
                let grown (s: S) = beside(B, (x, y) -> s)
                let ahead (s: S) = firstTaking((x, y) -> x, x -> B, x -> s)
                let behind (s: S) = lastTaking(x -> s, x -> B, (x, y) -> x)
                """);
    }

    /** What a value begins grows by all that the functions of a round answer together, though a
     *  position of it is open. */
    @Test
    void whatAValueBeginsGrowsBesideAPositionLeftOpen() {
        String callees = """
                data T = B | A
                let call (x: 'a, f: ('a) -> 'a, g: ('b) -> 'a): List<'a> = []
                partial let standing (x: 'a, f: ('a) -> 'a, g: ('b) -> 'a): List<'a> = standing(x, f, g)
                """;
        checks(SEVERAL + callees + """
                let use (s: S) = call((A, []), p -> (s, []), x -> (B, []))
                partial let useStanding (s: S) = standing((A, []), p -> (s, []), x -> (B, []))
                """);
        // Neither name is taken.
        String sorting = """
                partial let f (s: S, t: T) =
                    List.map(p -> { let (x, y) = p
                        List.sort([x]) }, %s((s, []), p -> (t, []), x -> (s, [x])))
                """;
        eachRefused(callees, Map.of(sorting.formatted("call"), "E1816",
                sorting.formatted("standing"), "E1816"));
    }

    /** What one function answers holds something open that another, read once more is known, fills. */
    @Test
    void functionsReadOneAfterAnotherFillWhatIsOpenInTurn() {
        for (String callee : List.of("", "partial ")) {
            checks("""
                    module souther.gen
                    %slet call (x: 'a, f: ('a) -> 'a, h: ('a) -> 'b, g: ('a, 'b) -> 'a): List<'a> = []
                    partial let use (n: Int) = call([], p -> [[]], p -> [1],
                        (p, q) -> if List.length(q) == 1 then [[[]]] else [[[]]])
                    """.formatted(callee));
        }
    }

    /** Each position of what functions answer is decided by all of them, though another position is
     *  open, whichever is written first and expanded or left standing alike. */
    @Test
    void aPositionLeftOpenHoldsNoneOfThoseBesideIt() {
        String callees = """
                data T = B | A
                let call (p: ('b) -> 'a, q: ('b) -> 'a, n: Int): List<'a> = []
                partial let standing (p: ('b) -> 'a, q: ('b) -> 'a, n: Int): List<'a> =
                    if n == 0 then [] else standing(p, q, n - 1)
                """;
        StringBuilder taken = new StringBuilder(SEVERAL + callees);
        Map<String, String> refused = new LinkedHashMap<>();
        for (String callee : List.of("call", "standing")) {
            for (String given : List.of("x -> (x, A), x -> (s, x)", "x -> (s, x), x -> (x, A)")) {
                taken.append("partial let use%d (s: S) = %s(%s, 0)\n"
                        .formatted(taken.length(), callee, given));
            }
            // Neither name is taken.
            for (String given : List.of("x -> (x, s), x -> (x, t)", "x -> (x, t), x -> (x, s)")) {
                refused.put("""
                        partial let f (s: S, t: T) =
                            List.map(p -> { let (x, y) = p
                                List.sort([y]) }, %s(%s, 0))
                        """.formatted(callee, given), "E1816");
            }
            // It has no end, and is not passed over.
            for (String given : List.of("x -> x, x -> [[], x]", "x -> [[], x], x -> x")) {
                refused.put("partial let f (n: Int) = " + callee + "(" + given + ", 0)", "E1317");
            }
        }
        checks(taken.toString());
        eachRefused(callees, refused);
    }

    /** What one variable is may be filled from positions of another, one after the other. That has an
     *  end where no position is filled from itself, and none where one is by way of the other. */
    @Test
    void whatIsFilledFromAnotherVariableHasAnEnd() {
        String shifts = "p -> { let (x, y, z) = p\n ([y], [z], []) }";
        checks("""
                module souther.gen
                partial let call (seed: 'a, f: ('a) -> 'a, g: ('a) -> 'b): List<'b> = call(seed, f, g)
                partial let use (n: Int) = call(([], [], []), %s, p -> { let (x, y, z) = p
                    x })
                let applied (seed: 'a, f: ('a) -> 'a): 'a = List.fold((acc, n) -> f(acc), seed, [1])
                let read (n: Int) = applied(([], [], []), %s)
                """.formatted(shifts, shifts));
        // The last applies each function once, at less than it answers for.
        eachRefused("""
                partial let call (seed: 'a, f: ('a) -> 'b, g: ('b) -> 'a): List<'b> = call(seed, f, g)
                let applied (seed: 'a, f: ('a) -> 'a): 'a = List.fold((acc, n) -> f(acc), seed, [1])
                let round (f: ('a) -> 'b, g: ('b) -> 'a, seed: 'a): 'a = g(f(seed))
                """, Map.of(
                "partial let f (n: Int) = call([], x -> [x], x -> x)", "E1317",
                "let f (n: Int) = applied([], x -> [x])", "E1806",
                "let f (n: Int) = round(x -> [x], x -> x, [])", "E1317"));
    }

    /** A function answering what it takes inside a list is of no type, whether nothing begins the
     *  variable or what begins it answers no value. */
    @Test
    void aFunctionOfNoTypeIsRefusedWhateverBeginsTheVariable() {
        eachRefused("""
                partial let one (f: ('a) -> 'a): List<'a> = one(f)
                partial let two (p: ('c) -> 'b, q: ('b) -> 'c): List<'b> = two(p, q)
                """, Map.of(
                "partial let f (n: Int): List<List<Int>> = one(x -> [x])", "E1317",
                "partial let f (n: Int) = two(x -> [x], y -> [y])", "E1317",
                "let f (n: Int) = List.fold((a, x) -> [a], unreachable \"x\", [1])", "E1806",
                "let f (n: Int) = List.fold((a, x) -> [a], [unreachable \"x\"], [1])", "E1806"));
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
        checks(SEVERAL + swap.formatted("2"));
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

        checks(SEVERAL + expanded + onAnInt);
        assertEquals("E1317", refused(expanded + "let use (n: Int) = asks(takesS, n)\n")
                .diagnostic().code());
        assertEquals("E1317", refused(emitted + onAnInt).diagnostic().code());
    }

    /** What a function takes has to take whatever the values given are and whatever the function
     *  beside it answers, and what it answers is to be no more than the values, which say what the
     *  parameter is bound at. A choice of functions inside another is held as one standing alone is,
     *  though the outer one is read before what it takes is known. And the values have to go
     *  together at one of them. */
    @Test
    void aFunctionBoundInsideAnotherSaysWhatTheOtherTakes() {
        String use = """
                : List<%s> = taken(x -> {
                        let g: (Int) -> Int = y -> y + x
                        invoke(g)
                    })
                """;
        eachRefused("""
                let invoke (f: (Int) -> Int): Int = f(1)
                let taken (f: ('a) -> 'b): List<'a> = []
                let fits (n: Int)""" + use.formatted("Int"),
                Map.of("let wrong (n: Int)" + use.formatted("String"), "E1812"));
    }

    @Test
    void whatDoesNotGoWithTheRestIsRefused() {
        eachRefused("", List.of(
                "let f (n: Int) = last(A, B, A)",
                "let f (s: S) = both(A, takesA, s)",
                "let f (s: S) = firstOf(takesA, n -> s)",
                "let f (n: Int) = keep(A, makesS)", """
                let f (c: Bool) = firstOf((if c then
                    (x -> takesS(firstOf((if c then takesS else takesA), makesS)))
                    else takesS), makesS)
                """));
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

    /** {@code core}, held to every type in it checking. Nothing is emitted for a claim about types. */
    private static void checks(String core) {
        ACompiledModel.checks(Compilation.ofCoreSource(core));
    }

    private static CompileException refused(String use) {
        return assertThrows(CompileException.class, () -> compileCore(SEVERAL + use));
    }

    /** Each of {@code uses}, beside {@code callees}, is refused for a type that does not go with
     *  another. */
    private static void eachRefused(String callees, List<String> uses) {
        Map<String, String> codes = new LinkedHashMap<>();
        uses.forEach(each -> codes.put(each, "E1317"));
        eachRefused(callees, codes);
    }

    /** Each use, beside {@code callees}, is refused with the code it is given. All of them stand in
     *  one module, each under a name of its own: a definition is refused once, for the first thing
     *  wrong in it. */
    private static void eachRefused(String callees, Map<String, String> codes) {
        StringBuilder model = new StringBuilder(SEVERAL).append(callees);
        codes.keySet().forEach(each -> model.append(
                each.replaceFirst("let (f|wrong) ", "let refused" + model.length() + " ")).append("\n"));
        ACompiledModel.refusedWith(List.copyOf(codes.values()),
                Compilation.ofCoreSource(model.toString()));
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
