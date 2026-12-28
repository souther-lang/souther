package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A call whose signature writes one variable at two parameters takes a case at one and its sum at
 * the other, whichever comes first, and answers what it answers with the case bound at the sum.
 */
class ACaseIsGivenBesideAValueOfItsSumTest {

    private static final String MODEL = """
            module demo

            data A
            data B
            data S = A | B
            data T = B | A
            data In = { o: S?, xs: List<S>, st: Set<S>, ts: Set<T>, sa: Set<A>, m: Map<String, S> }
            """;

    private static CompileException refused(String declarations) {
        return assertThrows(CompileException.class, () -> Compiler.compile(MODEL + declarations));
    }

    @Test
    void theCallAnswersWhatItDoesWithTheCaseBoundAtTheSum() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Answers = { withDefault: S, piped: S, listHas: Bool, setHas: Bool,
                    inserted: Set<S>, put: Map<String, S>, updated: Map<String, S>, joined: Set<S> }
                data Out = { asWritten: Answers, asBound: Answers }

                behavior run : (r: In) -> Out constructs Out, Answers

                let run (r) = {
                    let a: S = A
                    let sa: Set<S> = r.sa
                    Out {
                        asWritten = Answers {
                            withDefault = Option.withDefault(A, r.o),
                            piped = r.o |> Option.withDefault(A),
                            listHas = List.contains(A, r.xs),
                            setHas = Set.contains(A, r.st),
                            inserted = Set.insert(A, r.st),
                            put = Map.insert("k", A, r.m),
                            updated = Map.updateOrInsert("k", A, v -> v, r.m),
                            joined = Set.union(r.sa, r.st)
                        },
                        asBound = Answers {
                            withDefault = Option.withDefault(a, r.o),
                            piped = r.o |> Option.withDefault(a),
                            listHas = List.contains(a, r.xs),
                            setHas = Set.contains(a, r.st),
                            inserted = Set.insert(a, r.st),
                            put = Map.insert("k", a, r.m),
                            updated = Map.updateOrInsert("k", a, v -> v, r.m),
                            joined = Set.union(sa, r.st)
                        }
                    }
                }
                """), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of("B"), "st", List.of("B"),
                "ts", List.of(), "sa", List.of("A"), "m", Map.of("k", "B")));

        Map<?, ?> written = (Map<?, ?>) out.get("asWritten");
        assertEquals(out.get("asBound"), written);
        assertEquals("B", written.get("withDefault"), "the value held, and not the case beside it");
        assertEquals(false, written.get("listHas"));
        assertEquals(Map.of("k", "A"), written.get("put"));
        assertEquals(Map.of("k", "B"), written.get("updated"));
    }

    private static Map<?, ?> run(BytesClassLoader loader, Map<String, ?> in) throws Exception {
        Object behavior = Emitted.behavior(loader, "demo", "run").getConstructor().newInstance();
        return (Map<?, ?>) Codecs.encode(loader, "demo.Out",
                Codecs.apply(behavior, Codecs.decoded(loader, "demo.In", in)));
    }

    /** A fold begun with a case is one of the sum its step needs, whether the fold is a call left
     *  standing or one expanded into it. */
    @Test
    void aFoldBegunWithACaseGrowsToItsSumHoweverItIsCompiled() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Out = { list: S, set: S, held: Set<S>, handedOn: Int }

                behavior run : (r: In) -> Out constructs Out

                let run (r) = Out {
                    list = List.fold((acc, x) -> match acc with | A -> B | B -> A, A, r.xs),
                    set = Set.fold((acc, x) -> match acc with | A -> B | B -> A, A, r.st),
                    held = Set.fold((acc, x) -> Set.insert(x, acc), r.sa, r.st),
                    handedOn = {
                        let (first, second) = Set.fold((acc, x) -> {
                            let (one, other) = acc
                            (other, [[]])
                        }, ([], []), r.ts)
                        List.length(first)
                    }
                }
                """), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of("B"), "st", List.of("B"),
                "ts", List.of("A", "B"), "sa", List.of("A"), "m", Map.of()));

        assertEquals("B", out.get("list"));
        assertEquals("B", out.get("set"));
        assertEquals(1, ((Number) out.get("handedOn")).intValue());
        assertEquals(Set.of("A", "B"), new HashSet<>((Collection<?>) out.get("held")));
    }

    /** A step orders what it is given by the sum the position the fold stands in names, whichever sum
     *  the fold began with and however the fold is compiled. The two sums place the cases in the
     *  two orders, so the first of a sorted list says which was taken; and a value answered as one
     *  and standing as the other is no number of either. */
    @Test
    void theSumThePositionNamesIsTheOneAStepReadsAt() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Out = { list: S, set: S, isA: Bool }

                behavior run : (r: In) -> Out constructs Out

                let first (a: S): S = a
                let t (r: In): T = B
                let run (r) = {
                    let set: S = Set.fold((acc, x) ->
                        Option.withDefault(first(acc), List.get(0, List.sort([acc, A]))), t(r), r.st)
                    let list: S = List.fold((acc, x) ->
                        Option.withDefault(first(acc), List.get(0, List.sort([acc, A]))), t(r), r.xs)
                    Out { list = list, set = set, isA = (match set with | A -> true | B -> false) }
                }
                """), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of("B"), "st", List.of("B"),
                "ts", List.of(), "sa", List.of(), "m", Map.of()));

        assertEquals(Map.of("list", "A", "set", "A", "isA", true), out);
    }

    /** A lambda orders what it is given by one sum however it is handed over: written there, under a
     *  name, under a name of that name, or as a choice of either. */
    @Test
    void aLambdaReadsAtOneSumHoweverItIsHandedOver() throws Exception {
        String step = "(acc, x) -> Option.withDefault(first(acc), List.get(0, List.sort([acc, A])))";
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Out = { written: S, named: S, again: S, chosen: S, either: S }

                behavior run : (r: In) -> Out constructs Out

                let first (a: S): S = a
                let t (r: In): T = B
                let run (r) = {
                    let g = %1$s
                    let h = %1$s
                    let k = h
                    let one = %1$s
                    let c = Set.isEmpty(r.st)
                    let written: S = Set.fold(%1$s, t(r), r.st)
                    let named: S = Set.fold(g, t(r), r.st)
                    let again: S = Set.fold(k, t(r), r.st)
                    let chosen: S = Set.fold(if c then one else one, t(r), r.st)
                    let either: S = Set.fold(if c then (%1$s) else (%1$s), t(r), r.st)
                    Out { written = written, named = named, again = again, chosen = chosen,
                        either = either }
                }
                """.formatted(step)), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of(), "st", List.of("B"),
                "ts", List.of(), "sa", List.of(), "m", Map.of()));

        assertEquals(Map.of("written", "A", "named", "A", "again", "A", "chosen", "A",
                "either", "A"), out);
    }

    /** And where no position names a sum, it is refused however it is handed over: what a function
     *  bound to a choice of it answers, or one standing in a block, is said of the accumulator too. */
    @Test
    void aLambdaOrderingByNoOneSumIsRefusedHoweverItIsHandedOver() {
        String step = "(acc, x) -> List.fold((n, y) -> y, acc, List.sort([acc, s]))";
        for (String[] given : List.of(new String[] {"", "(" + step + ")"},
                new String[] {"let g = " + step, "g"},
                new String[] {"let g = " + step + "\n    let k = if c then g else g", "k"},
                new String[] {"let k = {\n        let g = " + step + "\n        g\n    }", "k"},
                new String[] {"", "{\n        let g = " + step + "\n        g\n    }"})) {
            assertEquals("E1816", refused("""
                    let f (c: Bool, s: S, t: T) = {
                        %s
                        Set.fold(%s, t, Set.singleton(1))
                    }
                    """.formatted(given[0], given[1])).diagnostic().code(), given[0] + given[1]);
        }
    }

    /** One used at two sums takes the cases under neither name, and so does a function it hands
     *  what it takes on to. */
    @Test
    void aFunctionHandedWhatAnotherTakesIsReadAtThat() {
        for (String k : List.of("g", "if c then g else g", "x -> g(x)")) {
            assertEquals("E1816", refused("""
                    let f (c: Bool, s: S, t: T) = {
                        let g = x -> List.sort([x])
                        let k = %s
                        (k(t), k(s))
                    }
                    """.formatted(k)).diagnostic().code(), k);
        }
    }

    /** Nor does the first of the two it is given leave its name behind: not where a fold is what
     *  gives it one of them, and not in what one fold hands on to another. */
    @Test
    void aFunctionGivenTwoSumsIsOfNeitherNameWhicheverIsFirst() {
        String ordering = """
                let f (s: S, t: T) = {
                    let g = (x, i) -> {
                        let above = x > A
                        x
                    }
                    (%s, %s)
                }
                """;
        String fold = "List.fold(g, t, [1])";
        assertEquals("E1319", refused(ordering.formatted(fold, "g(s, 1)")).diagnostic().code());
        assertEquals("E1319", refused(ordering.formatted("g(s, 1)", fold)).diagnostic().code());
        assertEquals("E1816", refused("""
                let f (c: Bool, s: S, t: T) = {
                    let g = (acc, x) -> if x == A then acc else x
                    let k = if c then g else g
                    List.sort([List.fold(k, List.fold(k, A, [t]), [s])])
                }
                """).diagnostic().code());
    }

    /** What a function a step applies is given elsewhere names the sum the step answers, whether the
     *  fold is written before that use or after it, and the step under a name or in the fold. */
    @Test
    void aFoldIsOfTheSumItsStepsHelperIsGivenElsewhere() {
        String helper = "let k = x -> if x > A then x else x\n";
        String named = "let g = (x, i) -> if i > 0 then x else k(x)\n";
        String fold = "let a = List.fold(g, A, [1])\n";
        String use = "let b = k(s)\n";
        for (String body : List.of(helper + named + fold + use, helper + named + use + fold,
                "let k = x -> if x == A then x else B\n" + use
                        + "let a = List.fold((x, i) -> if x > A then x else k(x), A, [1])\n")) {
            assertDoesNotThrow(() -> Compiler.compile(MODEL + "let f (s: S) = {\n" + body
                    + "(a > A, b)\n}\n"), body);
        }
    }

    /** Given two sums one of which takes the other, it is of the wider, whichever it is given
     *  first. */
    @Test
    void aFunctionGivenASumAndAWiderOneIsOfTheWider() {
        for (String uses : List.of("(List.fold(g, A, [s]), List.fold(g, A, [u]))",
                "(List.fold(g, A, [u]), List.fold(g, A, [s]))")) {
            assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                    data C
                    data U = A | B | C
                    let f (s: S, u: U) = {
                        let g = (m, j) -> if m > j then m else j
                        %s
                    }
                    """.formatted(uses)), uses);
        }
    }

    /** A choice of a named lambda and one written there is one function, though other uses of the
     *  name have it take more, or take it under no name. */
    @Test
    void aNameTakingMoreIsChosenBesideALambda() {
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let f (c: Bool, s: S, t: T) = {
                    let g = x -> x
                    (List.map(if c then g else (x -> x), [s]), List.map(if c then g else (x -> x), [A]))
                }
                let h (c: Bool, s: S, t: T) = {
                    let g = x -> x
                    (List.map(g, [s]), List.map(if c then g else (x -> x), [t]))
                }
                """));
    }

    /** A sum tried for the accumulator is no sum the program names: beside one a step answers, it
     *  leaves the accumulator that one. */
    @Test
    void aSumOnlyTriedNamesNothing() {
        String fold = """
                let use (s: S, u: %s) = List.sort([List.fold((x, n) ->
                    if List.length(List.sort([x])) > n then s else u, A, [1])])
                """;
        assertDoesNotThrow(() -> Compiler.compile(MODEL + fold.formatted("S")));
        assertEquals("E1816", refused(fold.formatted("T")).diagnostic().code());
    }

    /** What a fold comes to is the sum its step reads at, though the step's own name takes that and
     *  a wider one. A name of a declared function beside it is typed for every reader of this. */
    @Test
    void aFoldIsOfTheSumItsStepReadsAtWhateverNamesTheStep() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo exposing ( A, B, C, S, U, f )
                data A
                data B
                data C
                data S = A | B
                data U = A | B | C
                let next (n: Int) = n + 1
                let named = next
                let f (n: Int) = {
                    let step = (x, i) -> match x with
                        | A -> B
                        | B -> A
                    let made = m -> (x, i) -> match x with
                        | A -> B
                        | B -> A
                    let idle = named
                    (List.fold(step, A, [n]) > A, List.fold(made(1), A, [n]) > A)
                }
                """));
    }

    /** Where a function is given less before it is given more, what stands after it is read as it
     *  is where the uses are written the other way round. */
    @Test
    void whatAFoldComesToIsTheSameWhicheverUseIsWrittenFirst() {
        String model = MODEL + """
                let f (n: Int, s: S) = {
                    let g = x -> match x with
                        | A -> A
                        | B -> A
                    let step = (x, i) -> match x with
                        | A -> B
                        | B -> A
                    (%s, %s, List.fold(step, B, [n]))
                }
                """;
        assertDoesNotThrow(() -> Compiler.compile(model.formatted("g(B)", "g(s)")));
        assertDoesNotThrow(() -> Compiler.compile(model.formatted("g(s)", "g(B)")));
    }

    /** What a reader says of the function a definition answers is said of one given what that
     *  answers, which is no less left to the reader for being given nowhere else. */
    @Test
    void aFunctionGivenWhatAnOpenOneAnswersIsLeftOpenWithIt() {
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let made (n: Int) = {
                    let g = xs -> List.sort(xs)
                    let k = x -> x
                    let z = g(k([]))
                    y -> k(y)
                }
                """));
        assertEquals("E1816", refused("""
                let made (n: Int, u: In) = {
                    let g = x -> List.sort([x])
                    let k = x -> x
                    let z = g(u)
                    y -> k(y)
                }
                """).diagnostic().code());
    }

    /** What no reader has a say in is refused where it is written, whether or not anything reads
     *  the definition and whatever that leaves to be said. */
    @Test
    void whatNoReaderHasASayInIsRefusedWhereItIsWritten() {
        for (String answered : List.of("y -> y", "y -> {\n        let k = x -> x\n        k(y)\n    }")) {
            assertEquals("E1324", refused("""
                    let made (n: Int) = {
                        let z = n + "a"
                        %s
                    }
                    """.formatted(answered)).diagnostic().code(), answered);
        }
        assertEquals("E1810", refused("""
                let made (n: Int) = {
                    let z: Int = x -> x
                    y -> y
                }
                """).diagnostic().code());
        assertEquals("E1807", refused("""
                let made (n: Int) = y ->
                    match y with
                    | A -> {
                        let h = x -> x
                        (h(n), h(true))
                    }
                    | B -> (n, true)
                """).diagnostic().code());
        for (String named : List.of("let u = w\n    (y, n)",
                "let g = z -> w\n    let u = g(y)\n    y",
                "let g = (h, z) -> z\n    g(w, y)")) {
            assertEquals("E1808", refused("""
                    let made (n: Int) = y -> {
                        let w = x -> x
                        %s
                    }
                    """.formatted(named)).diagnostic().code(), named);
        }
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let f (xs) = {
                    let w = x -> x
                    let u = w
                    List.map(u, xs)
                }
                let use (s: S): List<S> = f([s])
                """), "what a list holds is a reader's to say where the parameter leaves it open");
    }

    /** What a function is given says its type wherever that is written and whatever else names it:
     *  an application copied out beside a name of it, one of two chosen between, one handed to a
     *  function, and one answered by a function that is given what a reader says. */
    @Test
    void whatAFunctionIsGivenSaysItsTypeWhateverElseNamesIt() {
        for (String body : List.of("let g = z -> w\n    let u = g(y)\n    w(y)",
                "let u = if n > 0 then w else w\n    w(y)",
                "let g = h -> n\n    let u = g(w)\n    w(y)",
                "let g = z -> w\n    let u = g(y)\n    let v = (w(A), w(s))\n    y")) {
            assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                    let made (n: Int, s: S) = y -> {
                        let w = x -> x
                        %s
                    }
                    let use (s: S, b: Bool): Bool = made(1, s)(b)
                    """.formatted(body)), body);
        }
    }

    /** Functions answering functions take together what each does, which of them is met first
     *  deciding nothing: a {@code B} for one of {@code A | B} and one of {@code B | C}. */
    @Test
    void functionsAnsweringFunctionsTakeWhatAllOfThemDo() {
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                data C
                data V = B | C
                let f (i: Int): (S) -> Int = x -> i
                let g (i: Int): (V) -> Int = x -> i
                let h (i: Int): (B) -> Int = x -> i
                let use (c: Bool, d: Bool) = (List.map(if c then f else if d then g else h, [1]),
                    List.map(if c then h else if d then f else g, [1]))
                """));
    }

    /** A name one branch ruled out is not brought back by one more branch giving the other. */
    @Test
    void functionsChosenBetweenAnswerWhatAllOfThemDo() {
        for (String chosen : List.of("match u with | A -> p | B -> q | C -> p",
                "if c then p else if d then q else p")) {
            assertEquals("E1816", refused("""
                    data C
                    data U = A | B | C
                    let p (i: Int): S = A
                    let q (i: Int): T = A
                    let f (u: U, c: Bool, d: Bool) = List.sort(List.map(%s, [1]))
                    """.formatted(chosen)).diagnostic().code(), chosen);
        }
    }

    /** What is given a function where the reader has yet to say what is chosen by is given it
     *  there, and is weighed with its other uses. */
    @Test
    void aUseBehindWhatAReaderSaysIsWeighedWithTheOthers() {
        String made = """
                let made (s: S) = {
                    let g = x -> x
                    let z = g(A)
                    y -> match y with | A -> g(%s) | B -> g(A)
                }
                """;
        assertDoesNotThrow(() -> Compiler.compile(MODEL + made.formatted("s")
                + "let use (s: S): S = made(s)(s)\n"));
        assertEquals("E1807", refused(made.formatted("1")).diagnostic().code());
    }

    /** What one enumeration's order says of a value is nothing another's rests on: neither that no
     *  value is left, nor that a rule holds. */
    @Test
    void whatIsShownInOneOrderIsNothingInAnother() {
        String model = """
                module demo exposing ( A, B, T, In, No, make )
                data A
                data B
                data No
                data S = A | B
                data T = B | A
                let above (s: S, u: S): Bool = s > u
                data In = { t: T, u: T }
                    invariant %s
                behavior make : (t: T, u: T) -> In | No
                let make (t, u) = {
                    guard t > u else No
                    In { t = t, u = u }
                }
                """;
        Map<String, List<String>> warned = Map.of("above(t, A)", List.of("E2011"),
                "above(t, u)", List.of("E2011"), "t > u", List.of());

        warned.forEach((rule, codes) -> assertEquals(codes,
                ACompiledModel.compiles(Compilation.ofSource(model.formatted(rule), "demo"))
                        .warnings().stream().map(each -> each.diagnostic().code()).toList(), rule));
        assertEquals("E1013", assertThrows(CompileException.class,
                () -> Compiler.compile(model.formatted("t > A"))).diagnostic().code());
    }

    /** A function written to take one sum is given values of another of the same cases, which it
     *  counts in its own order. What holds of them in theirs says nothing of what it is handed. */
    @Test
    void aFunctionTakingOneSumIsGivenValuesOfAnother() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data AfterA = { s: S } invariant s > A
                data Out = { isA: Bool, mapped: List<AfterA>, held: List<AfterA>,
                    inATuple: List<AfterA>, taken: List<AfterA>, last: List<AfterA> }

                behavior run : (r: In) -> Out constructs Out, AfterA

                let t (r: In): T = A
                let run (r) = {
                    let same: (S, S) -> S = (acc, x) -> acc
                    let after: (S) -> AfterA =
                        x -> if x > A then AfterA { s = x } else AfterA { s = B }
                    let folded: T = Set.fold(same, t(r), r.st)
                    let late: List<T> = List.filter(y -> y > B, [t(r)])
                    let all: List<T> = [t(r)]
                    let pair: (T, Int) = (t(r), 1)
                    let samePair: (S, Int) = pair
                    let (one, n) = pair
                    let (other, m) = samePair
                    let sameAll: List<S> = all
                    let ofT: (T, T) -> T = (acc, x) -> x
                    let ofS: (S, S) -> S = (acc, x) -> x
                    let lastT: T = List.fold(ofT, B, all)
                    let lastS: S = List.fold(ofS, B, all)
                    let whenAfter: ((S, Int)) -> List<AfterA> = p -> {
                        let (s, k) = p
                        if s > A then [AfterA { s = s }] else []
                    }
                    Out {
                        inATuple = if one > B then (if other > A then [AfterA { s = other }] else [])
                            else List.flatMap(whenAfter, List.filter(p -> {
                                let (s, k) = p
                                s > B
                            }, [pair])),
                        taken = if Option.withDefault(B, List.get(0, all)) > B
                            then (if Option.withDefault(B, List.get(0, sameAll)) > A
                                then [AfterA { s = B }] else [])
                            else [],
                        last = if lastT > B then (if lastS > A then [AfterA { s = lastS }] else [])
                            else [],
                        isA = folded > B,
                        mapped = List.map(after, late),
                        held = if List.all(y -> y > B, all) then List.map(after, all) else []
                    }
                }
                """), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of(), "st", List.of("B"),
                "ts", List.of(), "sa", List.of(), "m", Map.of()));

        List<?> afterA = List.of(Map.of("s", "B"));
        assertEquals(Map.of("isA", true, "mapped", afterA, "held", afterA, "inATuple", List.of(),
                "taken", List.of(), "last", List.of()), out);
    }

    /** Two sums of the same cases count them in two orders, so a value made as one and standing as
     *  the other is no one number, and a body deciding by it is read as any other. */
    @Test
    void aValueOfOneSumStandingAsAnotherIsDecidedBy() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo

                data A
                data B
                data S = A | B
                data T = B | A
                data In = { s: S, st: Set<Int> }
                data Out = { v: Bool }

                behavior run : (r: In) -> Out constructs Out

                let same (x: S): S = x
                let folded (r: In): T = Set.fold((acc, n) -> same(acc), r.s, r.st)
                let run (r) = Out { v = (match folded(r) with | A -> true | B -> false) }
                """));
    }

    /** What a function accumulates is known only when it answers no more than it is told: over a pair
     *  it moves along, each reading grows one of the two. */
    @Test
    void aFunctionIsReadUntilWhatItAccumulatesGrowsNoMore() {
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let overNothing (n: Int): S =
                    List.fold((acc, x) -> match acc with | A -> B | B -> A, A, [])
                let matching (m: Map<String, A>): Map<String, S> =
                    Map.updateIfPresent("k", x -> match x with | A -> B | B -> A, m)
                let along (xs: List<S>): (S, S) = List.fold((acc, x) -> {
                    let (a, b) = acc
                    (x, a)
                }, (A, A), xs)
                """));
    }

    /** What the callee applies it to is a case, and what it takes is the sum its answer grows that
     *  to. */
    @Test
    void aFunctionTakingACaseIsRefusedWhereItsAnswerGrowsIt() {
        assertEquals("E1317", refused("""
                let toS (x: A): S = B
                let f (m: Map<String, A>): Map<String, S> = Map.updateIfPresent("k", toS, m)
                """).diagnostic().code());
    }

    /** What several positions of a value say nothing of, a function given says. */
    @Test
    void whatAnEmptyListInsideAnotherHoldsIsTheFunctionsToSay() {
        String filtering = """
                let f (p: (List<Int>) -> Bool): List<List<String>> = List.filter(%s, [[]])
                """;
        assertEquals("E1812", refused(filtering.formatted("p")).diagnostic().code());
        assertDoesNotThrow(() -> Compiler.compile(MODEL + filtering.formatted("x -> p(x)")),
                "a lambda alone is read taking what the values say, and says nothing of its own");
    }

    /** Which sum a case grows to is said by what each holds: a declaration the program does not
     *  use here changes nothing, whatever it is called, and where two of them would do and neither
     *  is the other's, none is taken. */
    @Test
    void theSumACaseGrowsToIsTheNarrowestThatTakesWhatIsAnswered() {
        String model = """
                module demo

                data A
                data B
                data C
                data S = A | B
                """;
        String grown = """
                let answered (n: Int): S = List.fold((acc, x) -> B, A, [n])
                let matched (m: Map<String, A>): Map<String, S> =
                    Map.updateIfPresent("k", x -> match x with | A -> B | B -> A, m)
                """;
        String unused = """
                data Another = A | C
                data Every = A | B | C
                """;
        assertDoesNotThrow(() -> Compiler.compile(model + unused + grown));
        assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo

                data A
                data B
                data C
                data D
                data One = A | B | C
                data Other = A | B | D
                let answered (n: Int) = List.fold((acc, x) -> B, A, [n])
                """));
    }

    /** Trying a function at one sum leaves nothing for the next, so the order two sums are declared
     *  in is not the one that would do. */
    @Test
    void theOrderSumsAreDeclaredInDecidesNothing() {
        for (String sums : List.of("data S = A | B | C\ndata T = A | B | D\n",
                "data T = A | B | D\ndata S = A | B | C\n")) {
            String fold = """
                    module demo

                    data A
                    data B
                    data C
                    data D
                    %slet f (ns: Set<Int>)%s = Set.fold((a, n) -> B, A, ns)
                    """;
            assertDoesNotThrow(() -> Compiler.compile(fold.formatted(sums, ": S")), sums);
            assertDoesNotThrow(() -> Compiler.compile(fold.formatted(sums, ": T")), sums);
            assertThrows(CompileException.class,
                    () -> Compiler.compile(fold.formatted(sums, "")), sums);
        }
    }

    /** What a function declares it takes is said however the function is written, and a value of the
     *  application is held to it. */
    @Test
    void aDeclaredFunctionSaysWhatItTakesHoweverItIsWritten() {
        for (String given : List.of("ints", "if c then ints else ints", "p",
                "if c then p else p")) {
            assertEquals("E1812", refused("""
                    let ints (x: List<Int>): Bool = true
                    let f (c: Bool, p: (List<Int>) -> Bool): List<List<String>> =
                        List.filter(%s, [[]])
                    """.formatted(given)).diagnostic().code(), given);
        }
    }

    /** And under whatever name it is given, that being the function it names. */
    @Test
    void aDeclaredFunctionSaysWhatItTakesUnderAnyName() {
        for (String given : List.of("g", "h")) {
            assertEquals("E1812", refused("""
                    let ints (x: List<Int>): Bool = true
                    let f (n: Int): List<List<String>> = {
                        let g = ints
                        let h = g
                        List.filter(%s, [[]])
                    }
                    """.formatted(given)).diagnostic().code(), given);
        }
    }

    /** A function bound to a name is given what leaves open what it holds, as one written there
     *  is. */
    @Test
    void aFunctionUnderANameIsGivenWhatHoldsNothing() {
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let f (c: Bool, s: S): List<(S, List<Int>)> = {
                    let g = x -> true
                    List.filter(if c then g else g, [(s, [])])
                }
                """));
    }

    /** Its uses decide what it takes all together, where no two of them go together. */
    @Test
    void theUsesOfAFunctionUnderANameAreWeighedTogether() {
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let f (s: S) = {
                    let g = x -> x
                    (g((A, A)), g((B, s)), g((s, B)))
                }
                """));
    }

    @Test
    void aFunctionOfAnotherNumberOfParametersIsRefused() {
        for (String given : List.of("List.filter(p, [1])", "List.filter((if c then p else p), [1])",
                "List.mapIndexed(q, [])")) {
            assertEquals("E1317", refused("""
                    let f (c: Bool, p: (Int, Int) -> Bool, q: (Int) -> Bool) =\s""" + given + "\n")
                    .diagnostic().code(), given);
        }
    }

    @Test
    void argumentsNoOneOfWhichTakesTheOtherAreRefused() {
        assertEquals("E1317",
                refused("let f (xs: List<B>): Bool = List.contains(A, xs)\n").diagnostic().code());
    }

    @Test
    void aSumPutAmongOneOfItsCasesIsNotASetOfThatCase() {
        refused("let f (s: S, sa: Set<A>): Set<A> = Set.insert(s, sa)\n");
    }

    /** An enumeration's order is its declaration's, and two of them place the same cases
     *  differently: which one a set of both is sorted by is the author's to say. */
    @Test
    void valuesOfTwoEnumerationsAreOrderedByTheOneThatIsNamed() {
        assertEquals("E1816", refused("let f (r: In) = List.sort(Set.toList(Set.union(r.st, r.ts)))\n")
                .diagnostic().code());
        for (String fold : List.of("List.fold((acc, n) -> t, s, [1])",
                "Set.fold((acc, x) -> t, s, st)")) {
            assertEquals("E1816", refused("let f (s: S, t: T, st: Set<S>) = List.sort([" + fold
                    + "])\n").diagnostic().code(), fold);
        }
        for (String fold : List.of("List.fold((acc, n) -> %s, s, [1])",
                "Set.fold((acc, x) -> %s, s, st)", "List.foldRight((n, acc) -> %s, s, [1])",
                "Map.updateIfPresent(\"k\", acc -> %s, Map.insert(\"k\", s, Map.empty))")) {
            assertEquals("E1816", refused("let f (s: S, t: T, st: Set<S>) = " + fold.formatted(
                    "if List.length(List.sort([acc])) == 1 then t else t") + "\n")
                    .diagnostic().code(), fold);
        }
        for (String fold : List.of("List.fold((acc, n) -> %s, (s, []), [1])",
                "Set.fold((acc, x) -> %s, (s, []), st)",
                "Map.updateIfPresent(\"k\", acc -> %s, Map.insert(\"k\", (s, []), Map.empty))")) {
            assertEquals("E1816", refused("let f (s: S, t: T, st: Set<S>) = " + fold.formatted("""
                    {
                        let (one, other) = acc
                        (if List.length(List.sort([one])) == 1 then t else t, [])
                    }""") + "\n").diagnostic().code(), fold);
        }
        for (String uses : List.of("(sorted(s), sorted(t))", "(sorted(t), sorted(s))")) {
            assertEquals("E1816", refused("""
                    let f (s: S, t: T) = {
                        let sorted = x -> List.sort([x])
                        %s
                    }
                    """.formatted(uses)).diagnostic().code(), uses);
        }
        assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                let f (r: In): List<S> = {
                    let merged: Set<S> = Set.union(r.st, r.ts)
                    List.sort(Set.toList(merged))
                }
                let g (s: S, t: T): List<S> = {
                    let last: S = List.fold((acc, n) -> t, s, [1])
                    List.sort([last])
                }
                """));
    }
}
