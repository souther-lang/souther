package souther.compiler;

import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.diag.msg.BehaviorMessage;
import souther.compiler.diag.msg.ArithmeticMessage;
import souther.compiler.diag.CompileException;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A helper's parameter takes its type from the helper's own body, never from its callers (spec §fn-declaration,
 * issue #176). The body determines it where it reaches a position that names a type — an operator
 * against a value of known type, an argument of a call whose parameter is declared, a field of a
 * construction, an {@code if} condition. Where it does not, the parameter is annotated; the report
 * names the use that left it open.
 */
class CompileHelperBodyTypingTest {

    /** Compiles a module whose only helper is {@code helper}, uncalled — so only its body can type it. */
    private static boolean bodyTypes(String helper) {
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X
                %s
                let f (x) = x
                """.formatted(helper);
        return Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f"));
    }

    /** Applies {@code demo.f} to {@code in} decoded as {@code dataType}, and encodes the result back. */
    private long applyToInt(String src, String dataType, long in) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Object behavior = Emitted.behavior(loader, "demo", "f").getConstructor().newInstance();
        Object out = Codecs.apply(behavior, Codecs.decoded(loader, dataType, in));
        return (long) Codecs.encode(loader, dataType, out);
    }

    @Test
    void anIfConditionTypesTheParameter() {
        assertTrue(bodyTypes("let pick (b) = if b then 1 else 0"), "the `if` condition types `b` as Bool");
    }

    @Test
    void aLogicalOperatorTypesTheParameter() {
        assertTrue(bodyTypes("let both (b) = b && true"), "`&&` types `b` as Bool");
    }

    @Test
    void anIntrinsicsDeclaredParameterTypesIt() {
        // `String.trim` is a shipped primitive rather than a self-hosted helper, so it is not inlined
        // away; its declared parameter is what types `s`.
        assertTrue(bodyTypes("let clean (s) = String.trim(s)"), "`String.trim` types `s` as String");
    }

    @Test
    void anAnnotatedCalleeTypesTheArgumentEvenWhereItsOwnBodyDoesNot() {
        // `s` is passed where `describe` declares `note: String`. That declared type is what types
        // `s` — the callee's body never puts `note` in a position that names a type.
        assertTrue(bodyTypes("""
                let describe (n: Int, note: String) = if n > 0 then note else "none"
                let go (s) = describe(1, s)"""),
                "the callee's declared parameter types the argument");
    }

    @Test
    void aBodyTypedParameterStillInlinesAtItsCallSite() throws Exception {
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let double (x) = x * 2
                let f (x) = X(double(x.value))
                """;
        assertEquals(6L, applyToInt(src, "demo.X", 3L));
    }

    /** A minus is a node between the body and the call, and the call under it is expanded. */
    @Test
    void aCallUnderAMinusInlinesLikeAnyOther() throws Exception {
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let double (x) = x * 2
                let f (x) = X(if x.value > 0 then -double(x.value) else 0)
                """;
        assertEquals(-6L, applyToInt(src, "demo.X", 3L));
    }

    @Test
    void anAnnotatedHelperItCallsTypesTheParameter() throws Exception {
        // `x` is passed to `twice`, whose parameter is declared Int, so `x` is Int.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let twice (n: Int) = n * 2
                let quad (x) = twice(twice(x))
                let f (x) = X(quad(x.value))
                """;
        assertEquals(12L, applyToInt(src, "demo.X", 3L));
    }

    @Test
    void aRecursiveHelpersDeclaredParameterTypesIt() throws Exception {
        // A recursive helper writes its parameter types, so a call to one types the argument passed.
        String src = """
                module demo
                data N = Int
                behavior f : (n: N) -> N constructs N
                partial let depth (n: Int): Int = if n == 0 then 0 else depth(n - 1) + 1
                partial let start (m) = depth(m)
                let f (n) = N(start(n.value))
                """;
        assertEquals(3L, applyToInt(src, "demo.N", 3L));
    }

    @Test
    void aConstructionFieldTypesTheParameter() throws Exception {
        // `n` is the value of `amount`, whose field type is Int.
        String src = """
                module demo
                data Money = { amount: Int }
                behavior f : (m: Money) -> Money constructs Money
                let wrap (n) = Money { amount = n }
                let f (m) = wrap(m.amount * 2)
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Object m = Codecs.decoded(loader, "demo.Money", java.util.Map.of("amount", 4L));

        Object behavior = Emitted.behavior(loader, "demo", "f").getConstructor().newInstance();

        java.util.Map<?, ?> out = (java.util.Map<?, ?>) Codecs.encode(
                loader, "demo.Money", Codecs.apply(behavior, m));
        assertEquals(8L, out.get("amount"));
    }

    @Test
    void anInjectedBehaviorsSignatureTypesTheParameter() {
        // The helper calls an injected behavior, whose declared input types the argument it is given.
        String src = """
                module demo
                data CustomerId = String
                data Customer = { name: String }
                data Out = { name: String }
                behavior findCustomer : (id: CustomerId) -> Customer
                behavior show : (id: CustomerId) -> Out depends on findCustomer constructs Out
                let nameOf (id) = findCustomer(id).name
                let show (id, findCustomer) = Out { name = nameOf(id) }
                """;
        assertTrue(Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "show")),
                "`findCustomer`'s declared input types `id` as CustomerId");
    }

    @Test
    void aClosureIsReadAgainstTheResultItsSignatureDeclares() {
        // `List.find`'s step answers a Bool, so the closure's `v` is a Bool, so `xs` is a
        // List<Bool>. Nothing else in the call says what the list holds.
        assertTrue(bodyTypes("let firstTrue (xs) = List.find((v) -> v, xs)"),
                "the step's declared result types the element the closure walks");
    }

    @Test
    void anArgumentBesideAClosureIsSolvedBeforeTheClosureIsRead() {
        // The seed says what the fold accumulates, and the step is read knowing it: `acc` is an Int
        // because `0` is, and `x` is one because `acc + x` puts it beside `acc`. Reading the step
        // first would leave both open and ask for an annotation on `xs`.
        assertTrue(bodyTypes("let total (xs) = List.fold((acc, x) -> acc + x, 0, xs)"),
                "the seed binds the accumulator before the step is read");
    }

    @Test
    void anArmThatAnswersNoValueDeterminesNothing() {
        // `unreachable` answers no value, so the arm beside it says nothing about what `v` is —
        // an arm determines its sibling only where it answers one (ADR-0066). Taking `Never` for
        // an answer would write it onto the parameter and let every call through.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let choose (b: Bool, v) = if b then v else unreachable "impossible"
                let f (x) = X(choose(true, x.value))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AParameterIsNotDeterminedByTheBody.class, e.diagnostic().said(), e.getMessage());
        assertTrue(e.getMessage().contains("choose") && e.getMessage().contains("v"), e.getMessage());
    }

    @Test
    void aClosureParameterSpelledLikeTheHelpersDoesNotTypeIt() {
        // The `v` the lambda binds is another binding that happens to be spelled the same. What
        // types it — `v * 2` — says nothing about the helper's own `v`, which nothing determines.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let ignored (v, xs: List<Int>) = List.map((v) -> v * 2, xs)
                let f (x) = X(List.length(ignored(x, [ 1, 2 ])))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AParameterIsNotDeterminedByTheBody.class, e.diagnostic().said(), e.getMessage());
        assertTrue(e.getMessage().contains("ignored") && e.getMessage().contains("v"), e.getMessage());
    }

    @Test
    void aCallSiteNoLongerTypesAParameter() {
        // `id`'s body says nothing about `v` — not even what shape it is. That the only call passes
        // an Int is not consulted: a helper is typed by its body, not by its callers.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let id (v) = v
                let f (x) = X(id(x.value))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AParameterIsNotDeterminedByTheBody.class, e.diagnostic().said(), e.getMessage());
        assertTrue(e.getMessage().contains("id") && e.getMessage().contains("v"), e.getMessage());
    }

    @Test
    void aFieldAccessDoesNotTypeTheParameterAndTheReportNamesTheUse() {
        // `line.qty` reads a field off `line` without naming a type — no type is determined by it
        // (F# reports the same shape). The report points at the use that left the parameter open,
        // and says it was a field: reaching a type from one is a question a nominal model does not
        // ask, so no amount of writing more body will settle it.
        String src = """
                module demo
                data Line = { qty: Int, price: Int }
                data X = Int
                behavior f : (l: Line) -> X constructs X
                let total (line) = line.qty * line.price
                let f (l) = X(total(l))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AParameterIsOnlyReadThroughAField.class, e.diagnostic().said(), e.getMessage());
        assertFalse(e.diagnostic().secondary().isEmpty(), "the open use is labelled");
        assertInstanceOf(HelperMessage.AFieldIsReadOffItAndThatNamesNoType.class,
                e.diagnostic().secondary().get(0).said());
        assertEquals(5, WhereItSits.in(src, ((souther.compiler.diag.DiagnosticPlace.InSource) e.diagnostic().secondary().get(0).place()).region()).start().line(),
                "the label sits on `line.qty`, the use that names no type");
    }

    @Test
    void aFunctionParameterIsStillAnnotated() {
        // `g` is applied in the body, so it is a function; a function type is not determined by the
        // application, and the inliner needs the annotation to expand the call.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let apply (g, v: Int) = g(v)
                let f (x) = X(apply((n) -> n * 2, x.value))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AFunctionTypedParameterNeedsItsType.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void aParameterHandedToACombinatorIsReportedAsTheFunctionItIs() {
        // `g` is not applied where it is written — `List.map` applies it, after expansion. It is a
        // function all the same, and the report says so rather than that nothing determined it.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X
                let applyAll (g) = List.map(g, [1, 2])
                let f (x) = x
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AFunctionTypedParameterNeedsItsType.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void theOtherArmOfAnIfTypesTheParameter() {
        // `v` is one arm of the `if`; the other answers an Int, and the two arms have one type.
        assertTrue(bodyTypes("let pick (b: Bool, v) = if b then v else 0"),
                "the other arm of the `if` types `v` as Int");
    }

    @Test
    void aSiblingArmOfAMatchTypesTheParameter() {
        // `v` is the `None` arm; the `Some` arm answers the Int the optional carries.
        assertTrue(bodyTypes("""
                let orElse (v, opt: Option<Int>) = match opt with
                    | Some got -> got
                    | None -> v"""),
                "the sibling arm types `v` as Int");
    }

    @Test
    void aSiblingElementOfACollectionLiteralTypesTheParameter() {
        // A list literal's elements have one type, and the sibling names it.
        assertTrue(bodyTypes("let pair (v) = List.length([v, 1])"),
                "the sibling element types `v` as Int");
    }

    @Test
    void theDeclaredReturnTypeTypesTheParameterItAnswers() {
        // The body answers the parameter itself, and the return type beside it says what that is.
        assertTrue(bodyTypes("let same (v): Int = v"),
                "the declared return type types `v` as Int");
    }

    @Test
    void aSiblingArgumentSettlesTheSignaturesTypeVariable() {
        // `contains` is declared `(value: 'a, s: Set<'a>) -> Bool`. The set says what `'a` is, and
        // `'a` is what the first argument's type is.
        assertTrue(bodyTypes("let has (v, s: Set<Int>) = Set.contains(v, s)"),
                "the set argument settles `'a`, which types `v` as Int");
    }

    /** Helpers whose parameter only the other arguments of a library call determine, the library's
     *  definition being one the call is expanded into. */
    private static final String BESIDE_THE_REST = """
            module demo
            let orZero (x) = Option.withDefault(0, x)
            let piped (sku: String, o) = Map.get(sku, o) |> Option.withDefault(0)
            let bound (d: Int, o) = {
                let v = Option.withDefault(d, o)
                v
            }
            let inALambda (d: Int, o, xs: List<Int>) = List.map(x -> x + Option.withDefault(d, o), xs)
            let declared (d: Int, o): Int = Option.withDefault(d, o)
            let gotten (d: Int, k: Int, o) = Option.withDefault(d, List.get(k, o))
            let largest (d: Int, o) = Option.withDefault(d, List.max(o))
            let united (d: Map<Int, Int>, o) = Map.union(d, o)
            let shared (d: Map<Int, Int>, o) = Map.intersection(d, o)
            let sharedFirst (d: Map<Int, Int>, o) = Map.intersection(o, d)
            let apart (d: Map<Int, Int>, o) = Map.difference(d, o)
            let apartFirst (d: Map<Int, Int>, o) = Map.difference(o, d)
            let fromTheRight (d: List<Int>, o) =
                List.foldRight((x, acc) -> List.append([x], acc), d, o)
            let gathered (d: List<Int>, o) = Map.fold((acc, k, x) -> List.append(acc, [x]), d, o)
            let gatheredKeys (d: List<Int>, o) = Map.fold((acc, k, x) -> List.append(acc, [k]), d, o)
            let glue (xs, ys) = List.append(List.reverse(xs), List.reverse(ys))
            """;

    @Test
    void theOtherArgumentsOfAnExpandedCallSettleTheParameter() {
        ACompiledModel.compiles(Compilation.ofSource(BESIDE_THE_REST + """
                let uses (o: Option<Int>, xs: List<Int>, m: Map<Int, Int>, s: Map<String, Int>) =
                    ([ orZero(o), piped("a", s), bound(1, o), declared(1, o), gotten(1, 0, xs),
                       largest(1, xs) ],
                     inALambda(1, o, xs),
                     [ united(m, m), shared(m, m), sharedFirst(m, m), apart(m, m), apartFirst(m, m) ],
                     fromTheRight(xs, xs))
                let open (xs: List<Int>, a: Map<String, Int>, b: Map<Int, Int>, c: Map<Int, String>) =
                    (gathered(xs, a), gathered(xs, b), gatheredKeys(xs, c), gatheredKeys(xs, b))
                let glued (xs: List<Int>, ys: List<String>) = (glue(xs, xs), glue(ys, ys))
                """, "demo"));
    }

    @Test
    void whatTheOtherArgumentsSettleIsHeldToAtEachCall() {
        ACompiledModel.refusedWith(List.of("E1317", "E1317", "E1317", "E1317", "E1317"),
                Compilation.ofSource(BESIDE_THE_REST + """
                let a (o: Option<String>) = orZero(o)
                let b (xs: List<Int>, m: Map<String, Bool>) = gathered(xs, m)
                let c (xs: List<Int>, m: Map<String, Int>) = gatheredKeys(xs, m)
                let d (m: Map<Int, Int>, o: Map<Int, String>) = united(m, o)
                let e (xs: List<Int>, ys: List<String>) = glue(xs, ys)
                """, "demo"));
    }

    /** One function in each way a call is handed it, over a collection the helper leaves unwritten. */
    private static final String ONE_FUNCTION = """
            module demo
            let more (x: Int): Int = x + 1
            let given (f: (Int) -> Int, xs) = List.map(f, xs)
            let wrapped (f: (Int) -> Int, xs) = List.map(v -> f(v), xs)
            let bound (xs) = {
                let f: (Int) -> Int = x -> x + 1
                List.map(f, xs)
            }
            let named (xs) = List.map(more, xs)
            let chosen (b: Bool, f: (Int) -> Int, xs) = List.map(if b then f else more, xs)
            let lambdas (b: Bool, xs) = List.map(if b then (x -> x + 1) else (x -> x + 2), xs)
            let kept (f: (Int) -> Bool, xs) = List.filter(f, xs)
            let folded (f: (Int, Int) -> Int, n, xs) = List.foldRight(f, n, xs)
            let entries (f: (Int, Int) -> Bool, m) = Map.filterEntries(f, m)
            """;

    /** A function whose type is known says all of that type to the call it is handed to, as the
     *  lambda applying it does. */
    @Test
    void aFunctionSaysWhatItTakesHoweverItIsHandedOver() {
        ACompiledModel.compiles(Compilation.ofSource(ONE_FUNCTION + """
                let uses (xs: List<Int>, m: Map<Int, Int>) =
                    ([ given(more, xs), wrapped(more, xs), bound(xs), named(xs),
                       chosen(true, more, xs), lambdas(true, xs), kept(x -> x > 0, xs) ],
                     folded((x, y) -> x + y, 0, xs), entries((k, v) -> k > v, m))
                """, "demo"));
        ACompiledModel.refusedWith(Collections.nCopies(9, "E1317"),
                Compilation.ofSource(ONE_FUNCTION + """
                let a (xs: List<String>) = given(more, xs)
                let b (xs: List<String>) = wrapped(more, xs)
                let c (xs: List<String>) = bound(xs)
                let d (xs: List<String>) = named(xs)
                let e (xs: List<String>) = chosen(true, more, xs)
                let g (xs: List<String>) = lambdas(true, xs)
                let h (xs: List<String>) = kept(x -> x > 0, xs)
                let i (xs: List<String>) = folded((x, y) -> x + y, 0, xs)
                let j (m: Map<Int, String>) = entries((k, v) -> k > v, m)
                """, "demo"));
    }

    /** Functions a call may be handed one of, each with a type of its own or read where it is
     *  written. */
    private static final String CHOSEN = """
            module demo
            let add (n: Int): (Int) -> Int = x -> x + n
            let adder (n: Int) = x -> x + n
            let declared (xs) = List.map(add(1), xs)
            let undeclared (xs) = List.map(adder(1), xs)
            let typedFirst (b: Bool, f: (Int) -> Int, xs) = List.map(if b then f else (x -> x), xs)
            let typedLast (b: Bool, xs) = List.map(if b then (x -> x) else add(1), xs)
            let matched (o: Option<Int>, f: (Int) -> Int, xs) = List.map(match o with
                | Some n -> f
                | None -> (x -> x), xs)
            let underLet (xs) = List.map({
                let n = 1
                x -> x + n
            }, xs)
            let underMatch (o: Option<Int>, xs) = List.map(match o with
                | Some n -> (x -> x + n)
                | None -> (x -> x), xs)
            let named (b: Bool, f: (Int) -> Int, xs) = {
                let g = if b then f else (x -> x)
                List.map(g, xs)
            }
            """;

    /** A function given is each of those it may be: one some declaration says the type of is of that
     *  type, whatever its body does, and a lambda is read in the scope it is written in. */
    @Test
    void aFunctionChosenIsEachOfThoseItMayBe() {
        ACompiledModel.compiles(Compilation.ofSource(CHOSEN + """
                let uses (b: Bool, o: Option<Int>, f: (Int) -> Int, xs: List<Int>) =
                    [ declared(xs), undeclared(xs), typedFirst(b, f, xs), typedLast(b, xs),
                      matched(o, f, xs), underLet(xs), underMatch(o, xs), named(b, f, xs) ]
                """, "demo"));
        ACompiledModel.refusedWith(Collections.nCopies(8, "E1317"),
                Compilation.ofSource(CHOSEN + """
                let a (xs: List<String>) = declared(xs)
                let b (xs: List<String>) = undeclared(xs)
                let c (f: (Int) -> Int, xs: List<String>) = typedFirst(true, f, xs)
                let d (xs: List<String>) = typedLast(true, xs)
                let e (f: (Int) -> Int, xs: List<String>) = matched(None, f, xs)
                let g (xs: List<String>) = underLet(xs)
                let h (xs: List<String>) = underMatch(None, xs)
                let i (f: (Int) -> Int, xs: List<String>) = named(true, f, xs)
                """, "demo"));
    }

    /** What a function takes is what every use of it gives, so a use giving nothing says nothing and
     *  the order they are written in decides nothing. */
    @Test
    void aFunctionUsedTwiceTakesWhatBothUsesGive() {
        ACompiledModel.compiles(Compilation.ofSource("""
                module demo
                data A
                data B
                data S = A | B
                let noneFirst (k) = {
                    let g = x -> x + k
                    (Option.map(g, None), Option.map(g, Some(1)))
                }
                let caseFirst (k, s: S) = {
                    let g = x -> x == k
                    (Option.map(g, Some(A)), Option.map(g, Some(s)))
                }
                let sumFirst (k, s: S) = {
                    let g = x -> x == k
                    (Option.map(g, Some(s)), Option.map(g, Some(A)))
                }
                let uses (s: S) = (noneFirst(1), caseFirst(s, s), sumFirst(s, s))
                """, "demo"));
    }

    /** What a function answers is read as a value there is: of the case one use has it beside and
     *  the sum another has, it is the sum, and two that do not go together still say what it
     *  takes. */
    @Test
    void whatAFunctionUsedTwiceAnswersIsReadApartFromWhatItTakes() {
        ACompiledModel.compiles(Compilation.ofSource("""
                module demo
                data A
                data B
                data S = A | B
                let answered (k, s: S) = {
                    let g = x -> k
                    ( Option.withDefault(A, Option.map(g, Some(1))),
                      Option.withDefault(s, Option.map(g, Some(2))) )
                }
                let parting (k, s: S) = {
                    let g = x -> if x == k then s else s
                    ( Option.withDefault(A, Option.map(g, Some(A))),
                      Option.withDefault(B, Option.map(g, Some(s))) )
                }
                let uses (s: S) = (answered(s, s), parting(s, s))
                """, "demo"));
    }

    /** Uses that say nothing of what a function takes leave it unsaid, and two that part are the
     *  function's to answer for. */
    @Test
    void aFunctionWhoseUsesDoNotSayOneTypeLeavesWhatItReadsUnsaid() {
        ACompiledModel.refusedWith(List.of("E1811"), Compilation.ofSource("""
                module demo
                let go (k) = {
                    let g = x -> x + k
                    (Option.map(g, None), Option.map(g, None))
                }
                """, "demo"));
        ACompiledModel.refusedWith(List.of("E1807"), Compilation.ofSource("""
                module demo
                let go (k) = {
                    let g = x -> x + k
                    (Option.map(g, Some(1)), Option.map(g, Some("a")))
                }
                """, "demo"));
    }

    /** What a lambda reads around it is asked for by what the call hands the lambda, wherever that
     *  is written. */
    @Test
    void whatALambdaReadsIsTypedWhereverTheLambdaIsWritten() {
        ACompiledModel.compiles(Compilation.ofSource("""
                module demo
                let given (xs: List<Int>, k) = List.map(x -> x + k, xs)
                let chosen (b: Bool, xs: List<Int>, k) =
                    List.map(if b then (x -> x + k) else (x -> x), xs)
                let named (xs: List<Int>, k) = {
                    let g = x -> x + k
                    List.map(g, xs)
                }
                let uses (xs: List<Int>) = [ given(xs, 1), chosen(true, xs, 1), named(xs, 1) ]
                """, "demo"));
    }

    /** Where nothing but a lambda says what a variable is, it is read in the scope it is written
     *  in. */
    @Test
    void aLambdaOfATypeOnlyItSaysIsReadInItsScope() {
        ACompiledModel.compiles(Compilation.ofCoreSource("""
                module souther.gen
                let both (f: ('a) -> Bool, g: ('a) -> Bool): Bool = true
                let underLet (n: Int) = both({
                    let m = n
                    x -> x == m
                }, y -> true)
                let underMatch (o: Option<Int>) = both(match o with
                    | Some m -> (x -> x == m)
                    | None -> (x -> true), y -> true)
                """));
    }

    /** What is found of one parameter may leave open what another use states, and the order the
     *  parameters are declared in is no part of either. */
    @Test
    void theOrderParametersAreDeclaredInSaysNothingOfThem() {
        ACompiledModel.compiles(Compilation.ofSource("""
                module demo
                let first (d, o) = (Option.withDefault(d, o), d + 1)
                let last (o, d) = (Option.withDefault(d, o), d + 1)
                let chain (p, q, r) = (List.append(p, q), List.append(q, r), List.sum(r) + 1)
                let chainBack (r, q, p) = (List.append(p, q), List.append(q, r), List.sum(r) + 1)
                let entry (k, v, m) = (Map.insert(k, v, m), k + 1, v > 0)
                let entryBack (m, v, k) = (Map.insert(k, v, m), k + 1, v > 0)
                let uses (o: Option<Int>, xs: List<Int>, m: Map<Int, Int>) =
                    ([ first(1, o), last(o, 1) ], [ chain(xs, xs, xs), chainBack(xs, xs, xs) ],
                     [ entry(1, 1, m), entryBack(m, 1, 1) ])
                """, "demo"));
        ACompiledModel.refusedWith(List.of("E1317", "E1317"), Compilation.ofSource("""
                module demo
                let first (d, o) = (Option.withDefault(d, o), d + 1)
                let last (o, d) = (Option.withDefault(d, o), d + 1)
                let a (o: Option<String>) = first(1, o)
                let b (o: Option<String>) = last(o, 1)
                """, "demo"));
    }

    /** What a call leaves open is one variable to every parameter it reaches, through a closure
     *  too. */
    @Test
    void parametersShareWhatACallLeavesOpenOfThem() {
        String shared = """
                module demo
                let compared (p, q) = (List.map(v -> v == p, q), List.length(q))
                let gathered (p, r, q) =
                    (List.append(p, r), List.fold((x, y) -> List.append(x, [y]), q, p))
                """;
        ACompiledModel.compiles(Compilation.ofSource(shared + """
                let uses (xs: List<Int>, ys: List<String>) =
                    (compared(1, xs), compared("a", ys), gathered(xs, xs, xs), gathered(ys, ys, ys))
                """, "demo"));
        ACompiledModel.refusedWith(List.of("E1317", "E1317", "E1317"),
                Compilation.ofSource(shared + """
                let a (ys: List<String>) = compared(1, ys)
                let b (xs: List<Int>, ys: List<String>) = gathered(xs, ys, xs)
                let c (xs: List<Int>, ys: List<String>) = gathered(xs, xs, ys)
                """, "demo"));
    }

    /** Two parameters two unrelated calls leave open share nothing, so what nothing else ties to a
     *  value is annotated and not taken for what the other holds. */
    @Test
    void parametersOfUnrelatedCallsShareNothing() {
        ACompiledModel.refusedWith(List.of("E1811", "E1811"), Compilation.ofSource("""
                module demo
                let folded (r, q) =
                    (List.length(r), q, List.fold((x, y) -> List.length(r), 1, List.map(v -> q, [1])))
                let reversed (p, q) = (List.reverse([q]), Option.map(v -> 1, p))
                """, "demo"));
    }

    private static final String A_SUM = """
            module demo
            data A = { n: Int }
            data B = { n: Int }
            data S = A | B
            let isA (x: A): Bool = x.n > 0
            let ofS (n: Int): S = if n > 0 then A { n = n } else B { n = n }
            """;

    /** A value the parameter is part of is asked for what the uses of what holds it take, whether a
     *  {@code let} holds it or the parameter of a helper does. */
    @Test
    void aHelperAppliedAsksWhatItsBodyWrittenThereDoes() {
        ACompiledModel.compiles(Compilation.ofSource(A_SUM + """
                let orElse (d, o) = Option.withDefault(d, o)
                let applied (p) = orElse(A { n = 1 }, List.get(1, p))
                let written (p) = {
                    let o = List.get(1, p)
                    Option.withDefault(A { n = 1 }, o)
                }
                let uses (xs: List<A>) = (applied(xs), written(xs))
                """, "demo"));
    }

    /** What a use of the helper decides parts from nothing the body states. */
    @Test
    void aVariableGoesWithWhatTheBodyStates() {
        ACompiledModel.compiles(Compilation.ofSource(A_SUM + """
                let found (p, q) = ({
                    let z = if 1 > 0 then Some(1) else Some(1)
                    Option.withDefault(1, z)
                }, {
                    let y = List.filter(isA, q)
                    List.find(v -> p, y)
                })
                let uses (xs: List<A>) = found(true, xs)
                """, "demo"));
    }

    /** What values the parameter stands beside say is all of them together, and all that the other
     *  parameters turn out to say of them. */
    @Test
    void aParameterIsWhatEveryValueBesideItMayStandAs() {
        ACompiledModel.compiles(Compilation.ofSource(A_SUM + """
                let two (q) = (List.fold((x, y) -> y, q, [ B { n = 1 } ]),
                               Option.withDefault(q, Some(ofS(1))))
                let later (p, q) = (if 1 > 0 then p else [ ofS(1) ],
                        List.fold((x, y) -> Option.withDefault(y, Some(B { n = 1 })), q, p))
                let uses (s: S) = (two(s), later([ s ], s))
                """, "demo"));
    }

    @Test
    void aParameterNoOtherArgumentDeterminesIsStillAnnotated() {
        // The step hands back what it is handed, so nothing says what it accumulates.
        ACompiledModel.refusedWith(List.of("E1811"), Compilation.ofSource("""
                module demo
                let kept (d, o) = Map.fold((acc, k, x) -> acc, d, o)
                """, "demo"));
    }

    @Test
    void aFieldOfALambdaParameterTypesWhatItIsComparedTo() {
        String src = """
                module demo
                data Line = { qty: Int }
                data X = Bool
                behavior f : (l: Line) -> X constructs X
                let anyOver (k, ls: List<Line>) = List.any((l) -> l.qty > k, ls)
                let f (l) = X(anyOver(3, [l]))
                """;
        assertTrue(Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f")),
                "the lambda parameter is a Line, so `l.qty > k` types `k` as Int");
    }

    @Test
    void aHelperCallingABehaviorIsToldThatBeforeItIsAskedForAnAnnotation() {
        // A helper does not reach a behavior at all, so asking for the parameter's type first sends
        // the author to write an annotation that changes nothing.
        String src = """
                module demo
                data X = Int
                data Y = Int
                behavior g : (x: X) -> Y constructs Y
                let g (x) = Y(x.value)
                behavior f : (x: X) -> Y constructs Y
                let call (x) = g(x)
                let f (x) = call(x)
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        // Which of the errors leads is where in the source it is, so what this test is about is that
        // the call is what the author is told about and the annotation is never asked for.
        assertTrue(e.diagnostics().stream()
                        .anyMatch(d -> d.said() instanceof BehaviorMessage.ABehaviorCannotBeCalledFromHere),
                e.getMessage());
        assertTrue(e.diagnostics().stream()
                        .noneMatch(d -> d.said() instanceof HelperMessage.AParameterNeedsItsType),
                e.getMessage());
    }

    @Test
    void aFunctionParametersDeclaredInputTypesItsArgument() {
        // `f` writes its type, so applying it says what the argument is — the same thing a declared
        // callee's parameter says anywhere else.
        assertTrue(bodyTypes("let apply (f: (Int) -> String, v) = f(v)"),
                "`f`'s declared input types `v` as Int");
    }

    @Test
    void aComprehensionGuardTypesTheParameter() {
        // A guard decides whether the one element is there, so it answers a Bool.
        assertTrue(bodyTypes("let guarded (b) = [1 | b]"),
                "the comprehension guard types `b` as Bool");
    }

    @Test
    void aDeclaredTupleTypeReachesTheElementItNames() {
        assertTrue(bodyTypes("let pair (v): (String, Int) = (\"key\", v)"),
                "the declared tuple type types `v` as Int");
    }

    @Test
    void anArmOfAnAttemptedConstructionTypesTheParameter() {
        // The arms of `if X(v) as n then … else …` answer one type, and the success arm reads the
        // value that was built.
        String src = """
                module demo
                data Amount = Int
                    invariant value >= 0
                data X = Int
                behavior f : (x: X) -> X
                let wrap (n, fallback) = if Amount(n) as a then a.value else fallback
                let f (x) = x
                """;
        assertTrue(Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f")),
                "the sibling arm types `fallback` as Int");
    }

    @Test
    void aLocalBindingIsNotTypedByADeclarationOfTheSameName() {
        // The applied `fetch` is the binding, not the injected behavior that shares its spelling.
        // Nothing in the body says what the binding holds, so the parameter is annotated.
        String src = """
                module demo
                data X = Int
                data Y = Int
                behavior fetch : (x: X) -> Y
                behavior work : (x: X) -> Y depends on fetch
                let work (x, fetch) = fetch(x)
                let choose (b: Bool, v) = {
                    let fetch = if b then (x) -> 1 else (x) -> 2
                    fetch(v)
                }
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AParameterIsNotDeterminedByTheBody.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void anElementThatAnswersNoTypeDoesNotHideALaterOne() {
        // The elements share one type. `[]` answers none of it, so what says what the list holds is
        // `[1]`, further along.
        assertTrue(bodyTypes("let nested (v) = List.length([v, [], [1]])"),
                "the later element types `v` as List<Int>");
    }

    @Test
    void anArmThatAnswersNoValueDoesNotHideALaterOne() {
        // `unreachable` answers no value, so the arm beside it that does is what types the parameter.
        String src = """
                module demo
                data A
                data B
                data C
                data S = A | B | C
                data X = Int
                behavior f : (x: X) -> X
                let choose (v, s: S) = match s with
                    | A -> v
                    | B -> unreachable "not here"
                    | C -> 0
                let f (x) = x
                """;
        assertTrue(Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f")),
                "the third arm types `v` as Int");
    }

    /** Compiles a module declaring a numeric newtype whose only helper is {@code helper}. */
    private static boolean scales(String helper) {
        String src = """
                module demo
                data N = Int
                data X = Int
                behavior f : (x: X) -> X
                %s
                let f (x) = x
                """.formatted(helper);
        return Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f"));
    }

    @Test
    void aNumericNewtypeAsksItsScalarForTheBaseType() {
        // `N * Int` stays in `N` and `N * N` is a dimension change the model does not have, so what
        // stands beside the newtype is the base it wraps — not the newtype.
        assertTrue(scales("let scale (factor, n: N) = n * factor"),
                "the scalar beside the newtype is an Int");
    }

    @Test
    void aScalarOnTheLeftOfAMultiplicationTakesTheBaseType() {
        assertTrue(scales("let scale (factor, n: N) = factor * n"),
                "a scalar multiplies from either side");
    }

    /**
     * A divisor beside a newtype takes that newtype, on either side of the operator.
     *
     * <p>What {@code /} admits beside one is the same newtype and nothing else: two quantities of one
     * kind divide into the number their units leave, and a value of the base is refused for not being
     * closed over that base (spec §newtype-arithmetic). So the pair the operator admits determines the
     * open operand, as the product's does — and the quotient it answers is a Rational rather than the
     * newtype, which is what tells this rule from the scaling one.
     */
    @Test
    void aDivisorOfANumericNewtypeTakesThatNewtype() {
        assertTrue(scales("let split (factor, n: N) = n / factor"),
                "the divisor beside the newtype is one of the same newtype");
        assertTrue(scales("let invert (factor, n: N) = factor / n"),
                "and so is the dividend on the other side");
    }

    @Test
    void aRecursiveHelperStillAnnotatesItsParameters() {
        // A recursive helper is lowered to a method and typed on its declaration, so it writes its
        // parameter types even where a body use would determine them.
        String src = """
                module demo
                data N = Int
                behavior f : (n: N) -> N constructs N
                let count (n): Int = if n == 0 then 0 else count(n - 1) + 1
                let f (n) = N(count(n.value))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.AParameterNeedsItsType.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void aLyingReturnTypeIsRejectedOnABodyTypedParameter() {
        // The declared return type is checked against the body on the completed environment, whether
        // the parameter was written or determined by the body.
        // `f` passes its input through, so its `constructs` is left off: declaring one it does not
        // build is an error of its own (E1006), and a fixture carrying two errors says nothing about
        // which of them this test is for.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X
                let g (n): String = n * 2
                let f (x) = x
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(HelperMessage.TheBodyIsNotWhatTheHelperDeclares.class, e.diagnostic().said(), e.getMessage());
    }

    @Test
    void aBodyDeterminedTypeReachesTheExpansion() throws Exception {
        // `v` is the value of `W`'s `u` field, so the body determines it as the sum `U` — and that is
        // the type the binding the call expands to carries, rather than the case the caller passed.
        String src = """
                module demo
                data A = { x: Int }
                data B = { y: Int }
                data U = A | B
                data W = { u: U }
                data X = Int
                behavior f : (a: A) -> X constructs X, W
                let describe (v) = {
                    let w = W { u = v }
                    match v with
                        | A as a -> a.x
                        | B as b -> b.y
                }
                let f (a) = X(describe(a))
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Object behavior = Emitted.behavior(loader, "demo", "f").getConstructor().newInstance();
        Object in = Codecs.decoded(loader, "demo.A", java.util.Map.of("x", 7L));
        assertEquals(7L, Codecs.encode(loader, "demo.X", Codecs.apply(behavior, in)));
    }

    @Test
    void aBodyDeterminedTypeTypesTheNextHelpersParameter() {
        // `hold`'s parameter is determined by its body, and `describe`'s only comes from passing it to
        // `hold` — so one helper's determined type has to be settled before the next one is read.
        String src = """
                module demo
                data A = { x: Int }
                data B = { y: Int }
                data U = A | B
                data W = { u: U }
                data X = Int
                behavior f : (a: A) -> X constructs X, W
                let hold (v) = W { u = v }
                let describe (w) = {
                    let kept = hold(w)
                    match w with
                        | A as a -> a.x
                        | B as b -> b.y
                }
                let f (a) = X(describe(a))
                """;
        assertTrue(Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f")),
                "`hold`'s determined parameter type types `describe`'s");
    }

    @Test
    void aBodyDeterminedTypeReachesAnInvariantsExpansionToo() {
        // An invariant is expanded from a helper as a body is, and earlier in the pipeline — an
        // importer reads an included data's invariant already expanded. `w` is determined as `U` by
        // the call to `size`, and that is what the binding in the invariant's expansion carries.
        String src = """
                module demo
                data A = { x: Int }
                data B = { y: Int }
                data U = A | B
                data X = Int
                let size (v: U): Int = match v with
                        | A as a -> a.x
                        | B as b -> b.y
                let describe (w) = {
                    let n = size(w)
                    match w with
                        | A as a -> a.x + n
                        | B as b -> b.y
                }
                data V = { a: A }
                    invariant describe(a) > 0
                behavior f : (v: V) -> X constructs X
                let f (v) = X(v.a.x)
                """;
        assertTrue(Compiler.compile(src).containsKey(Emitted.behaviorInterface("demo", "f")),
                "the determined type reaches the expansion inside the invariant");
    }

    @Test
    void aRecursiveHelperMissingItsTypesIsTheOnlyThingReported() {
        // `describe` is determined only by a call to the recursion that is declared, and the one
        // beside it that is not costs it nothing. What it is determined as is the sum: `both` hands
        // it either case.
        ACompiledModel.refusedWith(List.of("E1813"), Compilation.ofSource("""
                module demo
                data A = { x: Int }
                data B = { y: Int }
                data U = A | B
                partial let validRecursive (v: U): Int = match v with
                        | A as a -> a.x
                        | B as b -> validRecursive(A { x = b.y })
                partial let brokenRecursive (x) = brokenRecursive(x)
                partial let describe (v) = validRecursive(v)
                partial let both (a: A, b: B): Int = describe(a) + describe(b)
                """, "demo"));
    }

    @Test
    void whatIsReportedOfAnOpenParameterIsWhatLeftItOpen() {
        // `pair` calls a helper that is wrong and takes nothing from the call: its parameter is open
        // whatever `wrong` is mended to. In the rest a mistake stands where the body would have said
        // what `x` is — beside it, through a binding, in the arm it is read in, or in what it is
        // handed to — and annotating `x` would mend none of them. `made` holds no mistake: `v` is a
        // name of its own, and only its type is not known. Of the two mistakes `h` waits for, the
        // one it met first is said.
        ACompiledModel.refusedWith(
                List.of("E1812", "E1811", "E1811", "E1324", "E1324", "E1203", "E1802", "E1014",
                        "E1324"),
                Compilation.ofSource("""
                module demo
                data A = { a: Int }
                data B = { b: Int }
                data U = A | B
                data C = { c: Int }
                let wrong (n: Int): Bool = n + 1
                let pair (x) = {
                    let y = wrong(1)
                    (x, y)
                }
                let made (x) = v -> v + x
                let beside (n: Int, x) = (n + "a") + x
                let bound (n: Int, x) = {
                    let y = n + "a"
                    y + x
                }
                let arm (u: U, x) = match u with
                        | A as a -> 1
                        | C as c -> c.c + x
                let handed (x) = Set.contains(x)
                let field (x) = C { d = x }
                let h (x, y, z) = (x + (y + z), y + (1 + "a"), z + Set.contains(1))
                """, "demo"));
    }

    // --- what a function reads of the names around it ---

    @Test
    void aFunctionWithATypeWrittenOnItSaysWhatItReadsWhereverItIsHanded() {
        for (String use : List.of("invoke(g)", "invoke(1, g)", "g(1)", "List.map(g, [ 1 ])",
                "Set.map(g, Set.fromList([ 1 ]))", "let h = g\ninvoke(h)", "1")) {
            String helper = """
                    let %s
                    let go (k) = {
                        let g: (Int) -> Int = x -> x + k
                        %s
                    }
                    """.formatted(use.startsWith("invoke(1")
                            ? "invoke (n: Int, f: (Int) -> Int): Int = f(n)"
                            : "invoke (f: (Int) -> Int): Int = f(1)", use);
            assertTrue(compiles(helper + "let c (n: Int) = go(n)"), use);
            assertFalse(compiles(helper + "let c (n: String) = go(n)"), use);
        }
    }

    @Test
    void aFunctionWithATypeWrittenOnItIsReadOnceHoweverDeepItStands() {
        // Read again in each copy of the one around it, each level would be twice the last, and
        // what the module publishes of the helper would be past what a class holds.
        StringBuilder nested = new StringBuilder("x0 + k");
        for (int i = 0; i < 12; i++) {
            nested.insert(0, "{\nlet g" + i + ": (Int) -> Int = x" + i + " -> ")
                    .append("\ng").append(i).append("(").append(i < 11 ? "x" + (i + 1) : "1")
                    .append(")\n}");
        }
        assertTrue(bodyTypes("let go (k) = " + nested));
    }

    // --- what the body leaves open ---

    @Test
    void aContainerWhoseElementNothingSettlesCarriesTheVariable() {
        // The body says what each parameter is — a List, a Set, a Map — and nothing says what it
        // holds. The outer type constructor is determined, so the parameter takes it with the
        // element still open, monomorphized at each expansion as a core helper is.
        assertTrue(bodyTypes("let count (xs) = List.length(xs)"), "`xs` is a List of something");
        assertTrue(bodyTypes("let firstOf (xs) = List.get(0, xs)"), "so is `firstOf`'s");
        assertTrue(bodyTypes("let sizeOf (s) = Set.size(s)"), "`s` is a Set of something");
        assertTrue(bodyTypes("let keysOf (m) = Map.keys(m)"), "`m` is a Map of something");
    }

    @Test
    void aConcreteAnswerAnywhereInTheBodyStillWins() {
        // Each of these puts the parameter where a signature writes `List<'a>` and somewhere else
        // says what the element is. The concrete answer is the one taken, whichever comes first,
        // and the helper walks Ints rather than anything.
        assertTrue(walksInts("total", "let total (xs) = List.sum(xs) + 1"),
                "`+ 1` says the element is an Int");
        assertTrue(walksInts("doubled", "let doubled (xs) = List.map((v) -> v * 2, xs)"),
                "the closure's body says the element is an Int");
    }

    @Test
    void whatEachUseSaysDoesNotDependOnWhichWasWrittenFirst() {
        // Both uses hand `xs` to a signature that names the container and not the element, and the
        // two answers are the same whichever is written first. Neither says the element is an Int:
        // `List.sum`'s result is the element, and reading it as one asks what the element is.
        assertEquals(compiles("let a (xs) = List.length(xs) + List.sum(xs)"),
                compiles("let b (xs) = List.sum(xs) + List.length(xs)"),
                "written order decides nothing here");
    }

    /** Whether {@code helper} settled its element to Int: it takes a List of Ints and not of Strings. */
    private static boolean walksInts(String name, String helper) {
        return compiles(helper + "\nlet takesInts (n: Int) = if n > 0 then " + name + "([ 1, 2 ]) else "
                        + name + "([ 3 ])")
                && !compiles(helper + "\nlet takesStrings (n: Int) = if n > 0 then " + name
                        + "([ \"a\" ]) else " + name + "([ \"b\" ])");
    }

    @Test
    void anErrorBesideAnOpenElementIsReportedAsTheErrorItIs() {
        // `xs` is a List of something and that is what it is. What the body gets wrong is the `+`,
        // and that is what is reported, at the position of the disagreement — the parameter is not
        // blamed for an error that has nothing to do with what it holds.
        String src = """
                module demo
                data X = Int
                behavior f : (x: X) -> X constructs X
                let bad (xs) = List.length(xs) + "s"
                let f (x) = X(bad([ 1 ]))
                """;
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        assertInstanceOf(ArithmeticMessage.AnOperandIsNotANumber.class, e.diagnostic().said(), e.getMessage());
    }

    /** {@link #bodyTypes} asked as a question rather than as an assertion. */
    private static boolean compiles(String defs) {
        try {
            return bodyTypes(defs);
        } catch (CompileException _) {
            return false;
        }
    }
}
