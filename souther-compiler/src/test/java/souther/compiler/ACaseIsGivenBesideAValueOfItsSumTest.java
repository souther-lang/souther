package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.DiagnosticPlace;
import souther.compiler.diag.Primary;
import souther.compiler.diag.Region;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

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

    /** Each of {@code definitions} is refused with {@code code}. A module says what the first of
     *  its definitions is refused for, so each is written in one of its own. */
    private static void eachRefusedWith(String code, List<String> definitions) {
        definitions.forEach(each ->
                assertEquals(code, refused(each + "\n").diagnostic().code(), each));
    }

    /** The same, where {@code codes} says the code of each. */
    private static void eachRefusedWith(Map<String, String> codes) {
        codes.forEach((each, code) -> eachRefusedWith(code, List.of(each)));
    }

    /** `g2` is given `T`, and `C`, which goes with neither name of the two cases. The one it takes
     *  is what `g0` answers, which is given what `g2` answers: each has the other lose its name, and
     *  the readings end with both taking a `C`, which `pick` does not. */
    @Test
    void functionsThatHaveOneAnotherLoseTheNameOfASumComeToTakeAllTheyAreGiven() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> eachRefusedWith("E1317", List.of("""
                data C

                let pick (u: S): Int = match u with | A -> 1 | B -> 2

                let t (s: S, t: T, b: Bool): Int = {
                    let g0 = x -> x
                    let g2 = if b then g0 else (q -> q)
                    let h = (x, y) -> (match g0(A) with | A -> g2(C) | B -> x)
                    List.sum([ pick(g2(g0(A))), pick(h(g0(s), g2(t))), pick(h(s, s)) ])
                }
                """)));
    }

    @Test
    void theCallAnswersWhatItDoesWithTheCaseBoundAtTheSum() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Answers = { withDefault: S, piped: S, listHas: Bool, setHas: Bool,
                    inserted: Set<S>, put: Map<String, S>, updated: Map<String, S>, joined: Set<S>,
                    applied: S }
                data Out = { asWritten: Answers, asBound: Answers }

                behavior run : (r: In) -> Out constructs Out, Answers

                let run (r) = {
                    let a: S = A
                    let sa: Set<S> = r.sa
                    let same: (A) -> A = x -> x
                    let other: (S) -> S = x -> B
                    let sameToS: (A) -> S = same
                    Out {
                        asWritten = Answers {
                            withDefault = Option.withDefault(A, r.o),
                            piped = r.o |> Option.withDefault(A),
                            listHas = List.contains(A, r.xs),
                            setHas = Set.contains(A, r.st),
                            inserted = Set.insert(A, r.st),
                            put = Map.insert("k", A, r.m),
                            updated = Map.updateOrInsert("k", A, v -> v, r.m),
                            joined = Set.union(r.sa, r.st),
                            applied = Option.withDefault(same, Some(other))(A)
                        },
                        asBound = Answers {
                            withDefault = Option.withDefault(a, r.o),
                            piped = r.o |> Option.withDefault(a),
                            listHas = List.contains(a, r.xs),
                            setHas = Set.contains(a, r.st),
                            inserted = Set.insert(a, r.st),
                            put = Map.insert("k", a, r.m),
                            updated = Map.updateOrInsert("k", a, v -> v, r.m),
                            joined = Set.union(sa, r.st),
                            applied = Option.withDefault(sameToS, Some(other))(A)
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
        assertEquals("B", written.get("applied"), "an `A -> A` beside an `S -> S`");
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
     *  the fold began with, however the fold is compiled and however the step is handed over: written
     *  there, under a name, under a name of that name, or as a choice of either. The two sums place
     *  the cases in the two orders, so the first of a sorted list says which was taken; and a value
     *  answered as one and standing as the other is no number of either. */
    @Test
    void theSumThePositionNamesIsTheOneAStepReadsAt() throws Exception {
        String step = "(acc, x) -> Option.withDefault(first(acc), List.get(0, List.sort([acc, A])))";
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Out = { written: S, overAList: S, named: S, again: S, chosen: S, either: S,
                    isA: Bool }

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
                    let overAList: S = List.fold(%1$s, t(r), r.xs)
                    let named: S = Set.fold(g, t(r), r.st)
                    let again: S = Set.fold(k, t(r), r.st)
                    let chosen: S = Set.fold(if c then one else one, t(r), r.st)
                    let either: S = Set.fold(if c then (%1$s) else (%1$s), t(r), r.st)
                    Out { written = written, overAList = overAList, named = named, again = again,
                        chosen = chosen, either = either,
                        isA = (match written with | A -> true | B -> false) }
                }
                """.formatted(step)), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of("B"), "st", List.of("B"),
                "ts", List.of(), "sa", List.of(), "m", Map.of()));

        assertEquals(Map.of("written", "A", "overAList", "A", "named", "A", "again", "A",
                "chosen", "A", "either", "A", "isA", true), out);
    }

    /** And where no position names a sum, it is refused however it is handed over: what a function
     *  bound to a choice of it answers, or one standing in a block, is said of the accumulator too. */
    @Test
    void aLambdaOrderingByNoOneSumIsRefusedHoweverItIsHandedOver() {
        String step = "(acc, x) -> List.fold((n, y) -> y, acc, List.sort([acc, s]))";
        eachRefusedWith("E1816", List.of("""
                let f (c: Bool, s: S, t: T) = {
                    let g = %s
                    let k = if c then g else g
                    Set.fold(k, t, Set.singleton(1))
                }
                """.formatted(step), """
                let f (s: S, t: T) = {
                    Set.fold({
                        let g = %s
                        g
                    }, t, Set.singleton(1))
                }
                """.formatted(step)));
    }

    /** One used at two sums takes the cases under neither name, and so does a function it hands
     *  what it takes on to. Nor does the first of the two leave its name behind: not where a fold is
     *  what gives it one of them, and not in what one fold hands on to another. */
    @Test
    void aFunctionGivenTwoSumsIsOfNeitherName() {
        eachRefusedWith(Map.of("""
                let f (s: S, t: T) = {
                    let g = x -> List.sort([x])
                    let k = x -> g(x)
                    (k(t), k(s))
                }
                """, "E1816", """
                let f (s: S, t: T) = {
                    let g = (x, i) -> {
                        let above = x > A
                        x
                    }
                    (List.fold(g, t, [1]), g(s, 1))
                }
                """, "E1319", """
                let f (c: Bool, s: S, t: T) = {
                    let g = (acc, x) -> if x == A then acc else x
                    let k = if c then g else g
                    List.sort([List.fold(k, List.fold(k, A, [t]), [s])])
                }
                """, "E1816"));
    }

    /** What a function a step applies is given elsewhere names the sum the step answers, whether the
     *  fold is written before that use or after it, and the step under a name or in the fold. */
    @Test
    void aFoldIsOfTheSumItsStepsHelperIsGivenElsewhere() {
        assertDoesNotThrow(() -> checks(MODEL + """
                let before (s: S) = {
                    let k = x -> if x > A then x else x
                    let g = (x, i) -> if i > 0 then x else k(x)
                    let a = List.fold(g, A, [1])
                    let b = k(s)
                    (a > A, b)
                }
                let after (s: S) = {
                    let k = x -> if x == A then x else B
                    let b = k(s)
                    let a = List.fold((x, i) -> if x > A then x else k(x), A, [1])
                    (a > A, b)
                }
                """));
    }

    /** Given two sums one of which takes the other, it is of the wider. */
    @Test
    void aFunctionGivenASumAndAWiderOneIsOfTheWider() {
        assertDoesNotThrow(() -> checks(MODEL + """
                data C
                data U = A | B | C
                let f (s: S, u: U) = {
                    let g = (m, j) -> if m > j then m else j
                    (List.fold(g, A, [s]), List.fold(g, A, [u]))
                }
                """));
    }

    /** A choice of a named lambda and one written there is one function, though other uses of the
     *  name have it take more, or take it under no name. */
    @Test
    void aNameTakingMoreIsChosenBesideALambda() {
        assertDoesNotThrow(() -> checks(MODEL + """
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
        assertDoesNotThrow(() -> checks(MODEL + fold.formatted("S")));
        assertEquals("E1816", refused(fold.formatted("T")).diagnostic().code());
    }

    /** What a fold comes to is the sum its step reads at, though the step's own name takes that and
     *  a wider one. A name of a declared function beside it is typed for every reader of this. */
    @Test
    void aFoldIsOfTheSumItsStepReadsAtWhateverNamesTheStep() {
        assertDoesNotThrow(() -> checks("""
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

    /** Where a function is given less before it is given more, what stands after it is read all the
     *  same. */
    @Test
    void aFoldAfterAFunctionGivenLessFirstIsReadAllTheSame() {
        assertDoesNotThrow(() -> checks(MODEL + """
                let f (n: Int, s: S) = {
                    let g = x -> match x with
                        | A -> A
                        | B -> A
                    let step = (x, i) -> match x with
                        | A -> B
                        | B -> A
                    (g(B), g(s), List.fold(step, B, [n]))
                }
                """));
    }

    /** What a reader says of the function a definition answers is said of one given what that
     *  answers, which is no less left to the reader for being given nowhere else. */
    @Test
    void aFunctionGivenWhatAnOpenOneAnswersIsLeftOpenWithIt() {
        assertDoesNotThrow(() -> checks(MODEL + """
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
        eachRefusedWith(Map.of("""
                let f (n: Int) = {
                    let z = n + "a"
                    y -> {
                        let k = x -> x
                        k(y)
                    }
                }
                """, "E1324", """
                let f (n: Int) = {
                    let z: Int = x -> x
                    y -> y
                }
                """, "E1810", """
                let f (n: Int) = y ->
                    match y with
                    | A -> {
                        let h = x -> x
                        (h(n), h(true))
                    }
                    | B -> (n, true)
                """, "E1807", """
                let f (n: Int) = y -> {
                    let w = x -> x
                    let u = w
                    (y, n)
                }
                """, "E1808", """
                let f (n: Int) = y -> {
                    let w = x -> x
                    let g = z -> w
                    let u = g(y)
                    y
                }
                """, "E1808"));
        assertDoesNotThrow(() -> checks(MODEL + """
                let f (xs) = {
                    let w = x -> x
                    let u = w
                    List.map(u, xs)
                }
                let use (s: S): List<S> = f([s])
                """), "what a list holds is a reader's to say where the parameter leaves it open");
    }

    /** So it is where what is wrong is the answer itself: a reader gives and expects what it does of
     *  that, and none of it is the number of arguments a function takes, what is compared, what is
     *  chosen by, or the form of what an argument is. Answered by another definition, the function
     *  is what one written there would be. */
    @Test
    void anAnswerNoReaderCanTakeIsRefusedWhereItIsWritten() {
        String made = """
                let take (p: (Int) -> Bool): Bool = true
                let made (n: Int) = y -> {
                    let w = (x, z) -> x == z
                    %s
                }""";
        String adding = "let adder (n: Int): (Int) -> Int = x -> x + n\nlet made (n: Int) = ";
        eachRefusedWith(Map.of(
                made.formatted("let a = w(y, 0)\n    take(w)"), "E1802",
                made.formatted("take(n) == true"), "E1803",
                made.formatted("if n then 1 else 2"), "E1317",
                made.formatted("List.map(q -> q, n)"), "E1317",
                made.formatted("y ++ n"), "E1319",
                adding + "adder(\"a\")", "E1317",
                adding + "{\n    let v = x -> x\n    adder(n)\n}", "E1808"));
    }

    /** A reader expects what it does of a function inside what is answered too, and what that one
     *  is given says what those it applies take. */
    @Test
    void whatAReaderExpectsOfAPartOfTheAnswerIsLeftToIt() {
        assertDoesNotThrow(() -> checks(MODEL + """
                let made (n: Int) = y -> {
                    let w = x -> x == B
                    let a = w(A)
                    [w]
                }
                let applying (n: Int) = y -> {
                    let v = x -> n
                    let w = x -> v(true)
                    [w]
                }
                """));
    }

    /** Handed what a function answers, a reader gives that function nothing, whatever holds the
     *  answer: what it takes is what it is applied to, by another function as well. That is a
     *  reader's to say only where that one applies it to what a reader gives. */
    @Test
    void whatAReaderGivesAnAnswerIsNotGivenToTheFunctionAnsweringIt() {
        String made = """
                let f%s (n: Int) = y -> {
                    let w = x -> x
                    let g = h -> h(%s)
                    let a = w(n)
                    %s
                }
                """;
        List<String> answers = List.of("g(w)", "(a, g(w), y)", "[g(w)]", "Some(g(w))");
        eachRefusedWith("E1317",
                answers.stream().map(answer -> made.formatted("", "true", answer)).toList());
        assertDoesNotThrow(() -> checks(MODEL + IntStream.range(0, answers.size())
                .mapToObj(i -> made.formatted(i, "y", answers.get(i)))
                .collect(Collectors.joining())));
    }

    /** What a function is given says its type wherever that is written and whatever else names it:
     *  an application copied out beside a name of it, one of two chosen between, one handed to a
     *  function, and one answered by a function that is given what a reader says. */
    @Test
    void whatAFunctionIsGivenSaysItsTypeWhateverElseNamesIt() {
        assertDoesNotThrow(() -> checks(MODEL + """
                let copied (n: Int) = y -> {
                    let w = x -> x
                    let g = z -> w
                    let u = g(y)
                    w(y)
                }
                let chosen (n: Int) = y -> {
                    let w = x -> x
                    let u = if n > 0 then w else w
                    w(y)
                }
                let handed (n: Int) = y -> {
                    let w = x -> x
                    let g = h -> n
                    let u = g(w)
                    w(y)
                }
                let answered (s: S) = y -> {
                    let w = x -> x
                    let g = z -> w
                    let u = g(y)
                    let v = (w(A), w(s))
                    y
                }
                let use (s: S, b: Bool): Bool = copied(1)(answered(s)(b))
                """));
    }

    /** Functions answering functions take together what each does, which of them is met first
     *  deciding nothing: a {@code B} for one of {@code A | B} and one of {@code B | C}. */
    @Test
    void functionsAnsweringFunctionsTakeWhatAllOfThemDo() {
        assertDoesNotThrow(() -> checks(MODEL + """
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
        assertEquals("E1816", refused("""
                data C
                data U = A | B | C
                let p (i: Int): S = A
                let q (i: Int): T = A
                let f (u: U) = List.sort(List.map(match u with | A -> p | B -> q | C -> p, [1]))
                """).diagnostic().code());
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
        assertDoesNotThrow(() -> checks(MODEL + made.formatted("s")
                + "let use (s: S): S = made(s)(s)\n"));
        assertEquals("E1807", refused(made.formatted("1")).diagnostic().code());
    }

    /** What a function answers while less is known of what it takes goes with less than what it
     *  answers in the end. A function given that is of the type taking all it is given in the end,
     *  whichever of its uses is written first. */
    @Test
    void whatAFunctionAnswersOnTheWayDecidesNothingInEitherOrder() {
        // `g1` is given a `B`, an `S`, and the `S | C` that `g0` answers once it takes an `S`.
        takenInWhicheverOrder(ANSWERS_MORE + ANSWERS_ITSELF, "g1(g0(g1(B)))", "g0(g1(s))");
        takenInWhicheverOrder(ANSWERS_MORE + ANSWERS_ITSELF, "g1(g0(B))", "g0(g1(s))");
        // And here nothing it is given takes a `C` and an `S`, so there is no such type.
        refusedInWhicheverOrder("E1807", ANSWERS_ITSELF, "g1(if b then B else C)", "g1(s)");
    }

    /** What a function answers and is applied to is among what it is given: `g1` given an `S` and a
     *  `C` answers an `S | C`, and has that type where it is given that, and none where it is not. */
    @Test
    void whatAFunctionAnswersIsWhatItIsGivenWhereItIsAppliedToThat() {
        takenInWhicheverOrder(ANSWERS_ITSELF, "g1(C)", "g1(g1(s))");
        refusedInWhicheverOrder("E1807", ANSWERS_ITSELF, "g1(C)", "g1(s)");
        // One whose branches put a `C` beside the `S` it is given answers a type taking both.
        takenInWhicheverOrder(ANSWERS_MORE, "g0(g0(s))", "g0(C)");
    }

    /** Functions given what one another answer take together what all of it comes to. */
    @Test
    void functionsGivenWhatOneAnotherAnswerAreOfOneTypeInEveryOrder() {
        takenInWhicheverOrder(ANSWERS_MORE + ANSWERS_ITSELF,
                "g1(s)", "g1(g0(A))", "g0(g1(A))", "g0(C)");
    }

    /** What is refused is the function given what does not go together, and not another for being
     *  given what that one answers. */
    @Test
    void theFunctionGivenWhatDoesNotGoTogetherIsTheOneRefused() {
        assertEquals(Set.of(new HelperMessage.TheFunctionIsAppliedAtTwoTypes("g0", "A", "C"),
                        new HelperMessage.TheFunctionIsAppliedAtTwoTypes("g0", "C", "A")),
                refused(inWhicheverOrder("    let g0 = x -> x\n" + ANSWERS_ITSELF,
                        "g1(g0(A))", "g1(s)", "g0(C)")).diagnostics().stream()
                        .map(Diagnostic::said)
                        .collect(Collectors.toSet()));
    }

    /** A function given functions takes one of all that each of them takes, once those are of the
     *  type they come to: `g1` is given the `g0` that is found to take an `S` after that. */
    @Test
    void aFunctionGivenAnotherTakesWhatThatComesToBe() {
        String functions = """
                    let g0 = x -> x
                    let g1 = x -> x
                    let g2 = x -> x
                    let f = g1(g0)
                """;
        takenInWhicheverOrder(functions, "f(A)", "g0(g2(A))", "g2(s)");
    }

    /** What it answers once it takes one of those it is given may be what takes them all: `g0` given
     *  an `S` answers an `S | C` for a `B`, and so is given that. */
    @Test
    void whatAFunctionAnswersTakingOneOfThoseItIsGivenMayTakeThemAll() {
        takenInWhicheverOrder(ANSWERS_MORE, "g0(s)", "g0(g0(B))");
        // The same where another function is given what it answers.
        takenInWhicheverOrder(
                ANSWERS_MORE + "    let h = y -> pickU(g0(y))\n", "if h(s) > 1 then A else B",
                "if h(g0(B)) > 1 then A else B");
        // Taking a `B | C` it answers as much for a `B`, and nothing it is given takes an `S` too.
        refusedInWhicheverOrder("E1807", ANSWERS_MORE, "g0(s)", "g0(if b then B else C)");
    }

    /** Of the types a function is read taking, the one the body reads at is its type, and not one
     *  that something else in the body is refused for: `h` is given the `U -> U` that `f` is and the
     *  `A -> A` that `g` is while it is applied to an `A` alone. */
    @Test
    void whatAFunctionTakesIsWhatTheBodyReadsAt() {
        String functions = """
                    let g = x -> x
                    let f = x -> x
                    let h = (k, y) -> if b then k(y) else y
                """;
        takenInWhicheverOrder(functions, "f(asU(A))",
                "if pickU(g(A)) > 1 then A else h(x -> h(f, A), h(g, asU(A)))");
    }

    /** Handing a function over is no use that gives it what takes all it is given: `g1` given an `S`
     *  and a `C` is of no type to be handed over as, whatever it is handed through. */
    @Test
    void handingAFunctionOverDoesNotSayWhatNoUseOfItGives() {
        String ignores = ANSWERS_ITSELF + "    let h = k -> A\n";
        Map<String, String> handed = Map.of(
                "", "h(g1)",
                "    let z = g1\n", "h(z)",
                "    let z = q -> h(q)\n", "z(g1)",
                "    let z = y -> g1\n", "h(z(1))",
                "    let z = x -> g1(x)\n", "h(if b then g1 else z)");
        handed.forEach((more, use) ->
                refusedInWhicheverOrder("E1807", ignores + more, "g1(s)", "g1(C)", use));
        refusedInWhicheverOrder("E1807", ignores, "g1(s)", "g1(C)", "h(g1)", "h(x -> g1(x))");
        takenInWhicheverOrder(ignores, "g1(s)", "g1(C)", "h(g1)", "g1(g1(s))");
    }

    /** Functions handed to one parameter that nothing writes the type of are of one type there: what
     *  a use gives one, or a type written on it, says what the other takes, and where the two do not
     *  go together there is none. */
    @Test
    void functionsHandedToOneParameterTakeWhatOneOfThemIsGiven() {
        String two = ANSWERS_ITSELF + "    let g2 = x -> x\n    let h = k -> A\n";
        takenInWhicheverOrder(two, "g1(s)", "g2(A)", "h(g1)", "h(g2)");
        takenInWhicheverOrder(two, "g1(asU(s))", "g2(C)", "h(g1)", "h(g2)");
        refusedInWhicheverOrder("E1807", two, "g1(s)", "g2(C)", "h(g1)", "h(g2)");
        String one = ANSWERS_ITSELF + "    let h = k -> A\n";
        takenInWhicheverOrder(one, "g1(A)", "h(g1)", "h(asS)");
        refusedInWhicheverOrder("E1807", one, "g1(C)", "h(g1)", "h(asS)");
    }

    private static final String TAKES_MORE = "    let g: (U) -> B = x -> B\n";

    /** A function is given what stands where it is taken. So one that stands as another handed over
     *  has the rest take no more than that other does: `g` stands as the `S -> S` that `asS` is. */
    @Test
    void aFunctionTakingMoreThanAnotherHasNoneTakeMore() {
        String functions = ANSWERS_ITSELF + TAKES_MORE;
        String applies = functions + "    let h = k -> k(B)\n";
        takenInWhicheverOrder(applies, "g1(B)", "h(g1)", "h(asS)", "h(g)");
        takenInWhicheverOrder(functions + "    let h = ks -> A\n",
                "g1(B)", "h([g1])", "h([asS])", "h([g])");
        takenInWhicheverOrder(applies + "    let i = j -> A\n", "g1(B)", "h(asS)", "h(g)", "i(h)");
    }

    /** What functions come to takes what each of them does, and answers what all of them do, which
     *  may be of two of them: a `U` is answered by the one and an `A` taken by the other. */
    @Test
    void whatFunctionsComeToMayTakeWhatOneDoesAndAnswerWhatAnotherDoes() {
        String functions = "    let w: (A) -> A = x -> x\n    let h = k -> k(A)\n";
        takenInWhicheverOrder(functions, "h(w)", "h(asU)");
        takenInWhicheverOrder(functions + ANSWERS_ITSELF, "h(w)", "h(g1)", "g1(asU(s))");
        // No value is one that both of these take.
        refusedInWhicheverOrder("E1807", functions + "    let v: (C) -> A = x -> A\n", "h(w)", "h(v)");
        // And neither of these answers all that the two do.
        refusedInWhicheverOrder("E1807", functions + "    let v: (A) -> C = x -> C\n", "h(w)", "h(v)");
    }

    /** A function is told what those handed beside it take also where none of them answers all that
     *  the others do, and may be the one that does once it takes that. */
    @Test
    void aFunctionToldWhatTheOthersTakeMayAnswerWhatTheyAllDo() {
        String functions = ANSWERS_MORE + "    let v: (S) -> C = x -> C\n    let h = k -> k(A)\n";
        takenInWhicheverOrder(functions, "h(asS)", "h(v)", "h(g0)");
        refusedInWhicheverOrder("E1807", functions + "    let o = g0(A)\n", "h(asS)", "h(v)");
    }

    /** A function goes with nothing that is none, nor with one of another number of arguments,
     *  whichever is met first and whatever takes what they answer. */
    @Test
    void aFunctionBesideWhatIsNoFunctionOfItsShapeIsOfNoTypeWithIt() {
        String functions = "    let w: (A) -> List<A> = x -> [x]\n    let h = k -> A\n";
        refusedInWhicheverOrder("E1807", functions, "h(w)", "h([s])");
        refusedInWhicheverOrder("E1807", functions, "h([w])", "h([[s]])");
        refusedInWhicheverOrder("E1807",
                functions + "    let v: (A, A) -> List<S> = (x, y) -> [x]\n", "h(w)", "h(v)");
    }

    /** What a parameter taking functions takes is what those are of in the end, and nothing of what
     *  they were taken as before: `g2` is given what `g1` answers, an `A` until that is found to take
     *  an `S`. */
    @Test
    void aParameterTakesTheFunctionsHandedToItAsWhatTheyComeToBe() {
        String functions = ANSWERS_ITSELF + "    let g2 = x -> x\n";
        for (String h : List.of("k -> k(s)", "k -> { let q = k\n q(s) }")) {
            takenInWhicheverOrder(functions + "    let h = " + h + "\n",
                    "h(g2)", "g2(g1(A))", "g1(s)");
        }
        takenInWhicheverOrder(functions + "    let h = (k, y) -> k(y)\n",
                "h(g2, s)", "g2(g1(A))", "g1(s)");
    }

    /** What a function is handed may leave a parameter with no type, and that leave out what it was
     *  handed: the readings end all the same. */
    @Test
    void functionsThatTakeAwayWhatOneAnotherAreGivenComeToAnEnd() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> eachRefusedWith("E1807", List.of("""
                data C
                data D

                let t (t: T, b: Bool) = {
                    let g0 = x -> x
                    let g1 = if b then g0 else (y -> t)
                    let h = (k, y) -> if b then k(y) else y
                    ([(if b then h(x -> D, C) else g1(g1(B))), C], h(g0, B), g1(t))
                }
                """)));
    }

    /** What is wrong with a body is a part that is wrong whatever its functions take, and not that a
     *  function given that part is given nothing that takes the rest. */
    @Test
    void aFunctionGivenWhatIsRefusedIsNotSaidToBeUsedAtTwoTypes() {
        refusedInWhicheverOrder("E1317", ANSWERS_MORE, "g0(A)", "g0(g0(asS(C)))");
    }

    private static final String ANSWERS_MORE = "    let g0 = x -> if b then x else C\n";
    private static final String ANSWERS_ITSELF = "    let g1 = x -> x\n";

    private static void takenInWhicheverOrder(String functions, String... uses) {
        String every = inWhicheverOrder(functions, uses);
        assertDoesNotThrow(() -> checks(MODEL + every), every);
    }

    /** Holds {@code source} to be typed, which is as far as most of what is asked here goes. */
    private static void checks(String source) {
        ACompiledModel.checks(Compilation.ofSource(source, "demo"));
    }

    /** Each order is refused with {@code code}, and that once. */
    private static void refusedInWhicheverOrder(String code, String functions, String... uses) {
        String every = inWhicheverOrder(functions, uses);
        assertEquals(Collections.nCopies(uses.length, code),
                refused(every).diagnostics().stream().map(Diagnostic::code).toList(), every);
    }

    /** {@code uses} beginning at each of them in turn, so that each stands first once and any two
     *  stand both ways round. */
    private static Stream<List<String>> orders(List<String> uses) {
        return IntStream.range(0, uses.size()).mapToObj(first -> Stream.concat(
                uses.stream().skip(first), uses.stream().limit(first)).toList());
    }

    /** For each of the {@link #orders} of {@code uses}, a behavior binding {@code functions} and
     *  using them as those say. They stand in one module, each being refused by itself. */
    private static String inWhicheverOrder(String functions, String... uses) {
        StringBuilder every = new StringBuilder("""
                data C
                data U = A | B | C

                let pickU (u: U): Int = match u with | A -> 1 | B -> 2 | C -> 3
                let asS (z: S): S = z
                let asU (z: U): U = z
                """);
        orders(List.of(uses)).forEach(order -> every.append("""

                behavior t%1$d : (s: S, b: Bool) -> Int
                let t%1$d (s, b) = {
                %2$s    List.sum([ %3$s ])
                }
                """.formatted(every.length(), functions, order.stream()
                        .map("pickU(%s)"::formatted).collect(Collectors.joining(", ")))));
        return every.toString();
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
     *  counts in its own order. What holds of them in theirs says nothing of what it is handed. One
     *  that a definition answers applies functions handed over at a type written on another binding
     *  or a parameter, or given what a type written answers, and those are of what that says
     *  whatever a reader gives the one answered. */
    @Test
    void aFunctionTakingOneSumIsGivenValuesOfAnother() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data AfterA = { s: S } invariant s > A
                data Out = { isA: Bool, mapped: List<AfterA>, held: List<AfterA>,
                    inATuple: List<AfterA>, taken: List<AfterA>, last: List<AfterA>,
                    answered: List<Bool> }

                behavior run : (r: In) -> Out constructs Out, AfterA

                let t (r: In): T = A
                let asS (s: S): S = s
                let apply (p: (S) -> Bool, t: T): Bool = p(t)
                let walk (p: (S) -> Bool, t: T): Bool = List.all(p, [t])
                let named (c: Bool) = y -> {
                    let w = x -> x > A
                    let a: (S) -> Bool = w
                    a(y) == w(B)
                }
                let chosen (c: Bool) = y -> {
                    let w = if c then (x -> x > A) else (x -> false)
                    apply(w, y)
                }
                let walked (c: Bool) = y -> {
                    let w = x -> x > A
                    walk(w, y) == w(y)
                }
                let valued (c: Bool) = y -> {
                    let w = x -> x > A
                    w(asS(y)) == w(B)
                }
                let run (r) = {
                    let b: T = B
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
                        answered = [named(true)(t(r)), named(true)(b), chosen(true)(t(r)),
                            chosen(true)(b), chosen(false)(b), walked(true)(other),
                            valued(true)(t(r)), valued(true)(b)],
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
                "taken", List.of(), "last", List.of(), "answered",
                List.of(false, true, false, true, false, true, false, true)), out);
    }

    /** Two sums of the same cases count them in two orders, so a value made as one and standing as
     *  the other is no one number, and a body deciding by it is read as any other. */
    @Test
    void aValueOfOneSumStandingAsAnotherIsDecidedBy() {
        assertDoesNotThrow(() -> checks("""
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
        assertDoesNotThrow(() -> checks(MODEL + """
                let overNothing (n: Int): S =
                    List.fold((acc, x) -> match acc with | A -> B | B -> A, A, [])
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

    /** What several positions of a value say nothing of, a declared function given says, whether it is
     *  given there, chosen there or given under a name. A function written there says nothing of its
     *  own, under a name or not. */
    @Test
    void whatAnEmptyListInsideAnotherHoldsIsADeclaredFunctionsToSay() {
        eachRefusedWith("E1812", List.of("""
                let f (p: (List<Int>) -> Bool): List<List<String>> = List.filter(p, [[]])
                """, """
                let f (c: Bool, p: (List<Int>) -> Bool): List<List<String>> =
                    List.filter(if c then p else p, [[]])
                """, """
                let ints (x: List<Int>): Bool = true
                let f (n: Int): List<List<String>> = {
                    let g = ints
                    List.filter(g, [[]])
                }
                """));
        assertDoesNotThrow(() -> checks(MODEL + """
                let written (p: (List<Int>) -> Bool): List<List<String>> =
                    List.filter(x -> p(x), [[]])
                let named (c: Bool, s: S): List<(S, List<Int>)> = {
                    let g = x -> true
                    List.filter(if c then g else g, [(s, [])])
                }
                """));
    }

    /** Which sum a case grows to is said by what each holds: a declaration the program does not
     *  use here changes nothing, whatever it is called. */
    @Test
    void theSumACaseGrowsToIsTheNarrowestThatTakesWhatIsAnswered() {
        assertDoesNotThrow(() -> checks("""
                module demo

                data A
                data B
                data C
                data S = A | B
                data Another = A | C
                data Every = A | B | C
                let answered (n: Int): S = List.fold((acc, x) -> B, A, [n])
                let matched (m: Map<String, A>): Map<String, S> =
                    Map.updateIfPresent("k", x -> match x with | A -> B | B -> A, m)
                """));
    }

    /** Trying a function at one sum leaves nothing for the next, whichever of the two that would do
     *  is the one the position names. Where it names neither, none is taken. */
    @Test
    void whichOfTwoSumsWouldDoIsThePositionsToName() {
        String fold = """
                module demo

                data A
                data B
                data C
                data D
                data T = A | B | D
                data S = A | B | C
                """;
        assertDoesNotThrow(() -> checks(fold + """
                let f (ns: Set<Int>): S = Set.fold((a, n) -> B, A, ns)
                let g (ns: Set<Int>): T = Set.fold((a, n) -> B, A, ns)
                """));
        assertThrows(CompileException.class, () -> Compiler.compile(fold + """
                let f (ns: Set<Int>) = Set.fold((a, n) -> B, A, ns)
                """));
    }

    /** What a reader gives is given to the lambda it comes to, however many answer one another
     *  before it and by whatever name the definition answers it. */
    @Test
    void whatAReaderGivesReachesTheLambdaItIsGivenTo() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Out = { last: Int, middle: Int, first: Int, answered: Int, named: Int }

                let last (n: Int) = y -> {
                    let g = a -> b -> c -> a * 100 + b * 10 + c
                    g(n)(n)(y)
                }
                let middle (n: Int) = y -> {
                    let g = a -> b -> c -> a * 100 + b * 10 + c
                    g(n)(y)(n)
                }
                let first (n: Int) = y -> {
                    let g = a -> b -> c -> a * 100 + b * 10 + c
                    g(y)(n)(n)
                }
                let answered (n: Int) = {
                    let g = a -> b -> a * 10 + b
                    g(n)
                }
                let named (n: Int) = {
                    let g = b -> n * 10 + b
                    g
                }

                behavior run : (r: In) -> Out constructs Out

                let run (r) = Out {
                    last = last(2)(7), middle = middle(2)(7), first = first(2)(7),
                    answered = answered(2)(7), named = named(2)(7)
                }
                """), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of(), "st", List.of(),
                "ts", List.of(), "sa", List.of(), "m", Map.of()));

        assertEquals(List.of(227L, 272L, 722L, 27L, 27L),
                Stream.of("last", "middle", "first", "answered", "named")
                        .map(each -> ((Number) out.get(each)).longValue()).toList());
    }

    /** The type written on a function is written of what it answers, in a clause as in a body and
     *  where a copied body binds that. */
    @Test
    void whatAFunctionOfAWrittenTypeAnswersIsLeftOpenNowhere() {
        String two = "{\n let g = y -> %s\n g(true)(A) && g(true)(s)\n}";
        String named = "let mk (q: Int, y: Bool) = {\n let w = x -> y\n w\n}\n";
        for (String clause : List.of(two.formatted("x -> y"),
                two.formatted("(q -> mk(q, y))(1)"))) {
            assertDoesNotThrow(() -> checks(MODEL + named
                    + "data Held = { s: S } invariant " + clause + "\n"), clause);
        }
    }

    /** A function with no name is not refused under the name of the one that answers it: it is
     *  reported where the type it does not go with is written, and pointed at. */
    @Test
    void aFunctionAnsweredAtTwoTypesIsPointedAt() {
        Map<String, String> bodies = Map.of("x -> y", "%s", "(q -> [x -> y])(n)", "List<%s>");
        bodies.forEach((body, held) -> {
            String f = "let f (n: Int) = {\n let g = y -> " + body
                    + "\n let a: " + held.formatted("(A) -> Bool") + " = g(true)"
                    + "\n let b: " + held.formatted("(Int) -> Bool") + " = g(true)\n true\n}\n";
            Diagnostic said = refused(f).diagnostic();
            Region at = ((Primary.InSource) said.primary()).place().region();
            Region function = ((DiagnosticPlace.InSource) said.secondary().getFirst().place())
                    .region();
            int first = WhereItSits.in(MODEL + f, function).start().line();

            assertEquals(new HelperMessage.AFunctionAnsweredIsUsedAtTwoTypes("A", "Int"),
                    said.said());
            assertEquals("x -> y", WhereItSits.underlined(MODEL + f, function));
            assertEquals(first + 2, WhereItSits.in(MODEL + f, at).start().line(), body);
        });
    }

    /** A definition giving a function two types is refused once and for that, whatever reads it: a
     *  copy of its body would be refused for one of the two. */
    @Test
    void whatReadsADefinitionThatIsRefusedSaysNothingOfIt() {
        String f = "let f (n: Int): Bool = {\n let g = x -> x > 0\n g(n) && g(true)\n}\n";
        String value = "let f: Bool = {\n let g = x -> x > 0\n g(1) && g(true)\n}\n";
        List<List<String>> read = List.of(
                List.of("module lib exposing (f)\n" + f),
                List.of("module lib exposing (f)\nlet use (n: Int) = f(n)\n" + f),
                List.of("module lib exposing (f)\n" + f
                        + "behavior b : (n: Int) -> Int ensures (f(n))\nlet b (n) = n\n"),
                List.of("module lib exposing (f)\n" + f + "data D = { n: Int } invariant f(n)\n"),
                List.of("module lib exposing (f)\n" + f,
                        "module demo\nimport lib (f)\nlet use (n: Int) = f(n)\n"),
                List.of("module lib exposing (f)\n" + value,
                        "module demo\nimport lib (f)\nlet use (n: Int) = f\n"));

        for (List<String> modules : read) {
            CompileException refused = assertThrows(CompileException.class,
                    () -> Compiler.compileModules(modules));
            assertEquals(List.of(
                            new HelperMessage.TheFunctionIsAppliedAtTwoTypes("g", "Int", "Bool")),
                    refused.diagnostics().stream().map(Diagnostic::said).toList(),
                    () -> String.join("", modules));
        }
    }

    /** A reader copying a body that gives a function two types gives that copy two as well, and what
     *  is refused is the body the function is bound in. */
    @Test
    void aFunctionOfTwoTypesIsRefusedInTheDefinitionBindingIt() {
        CompileException refused = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                let last (s: Bool) = use(s)
                let use (s: Bool) = made(1)(s)
                let made (n: Int) = y -> {
                  let w = x -> x
                  let u = x -> w(true)
                  w(n) == u(y)
                }
                """));

        assertEquals(List.of(
                        new HelperMessage.TheFunctionIsAppliedAtTwoTypes("w", "Bool", "Int")),
                refused.diagnostics().stream().map(Diagnostic::said).toList());
    }

    /** A clause giving a function two types is refused by itself, and the rest of the module is
     *  checked. */
    @Test
    void whatElseIsWrongIsSaidBesideAClauseThatIsRefused() {
        CompileException refused = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo
                data D = { n: Int } invariant {
                  let g = x -> true
                  g(n) && g(true)
                }
                let f (n: Int): Bool = n && true
                """));

        assertEquals(List.of("E1807", "E1317"),
                refused.diagnostics().stream().map(Diagnostic::code).toList());
    }

    /** A definition with a function of no one type is not read again where it is named, whichever
     *  of what is wrong in it is said. */
    @Test
    void whatIsWrongBesideAFunctionOfNoOneTypeIsNotSaidAgainWhereTheDefinitionIsNamed() {
        String made = """
                let asS (z: S): S = z
                let made (n: Int) = {
                  let g = x -> A
                  let one = g(C)
                  let two = g(B)
                  %s
                  y -> y
                }
                let use (s: S): S = made(1)(s)
                """;

        for (String beside : List.of("let three = g(asS(C))", "let three = asS(C)")) {
            CompileException refused = assertThrows(CompileException.class,
                    () -> Compiler.compile(MODEL + "data C\n" + made.formatted(beside)), beside);
            assertEquals(1, refused.diagnostics().size(), () -> beside + refused.diagnostics());
        }
    }

    /** What is wrong at one line is one problem, in however many modules the line is read. */
    @Test
    void whatIsWrongInADefinitionIsSaidOnceOverTheModulesReadingIt() {
        CompileException refused = assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(
                        "module lib exposing (f)\nlet f (n: Int): Bool = n && true\n",
                        "module demo\nimport lib (f)\nlet use (n: Int) = f(n)\n")));

        assertEquals(1, refused.diagnostics().size());
    }

    /** What a function held in an answer takes is said by every type written for that, each of its
     *  parameters by itself: neither a name for it nor which type is written first has a say. */
    @Test
    void aFunctionHeldInAnAnswerIsOfOneTypeNamedOrNotInEitherOrder() {
        String f = "behavior f%1$d : (n: Int) -> Bool\nlet f%1$d (n) = {\n let g = y -> %2$s\n"
                + " let a: List<%3$s -> Bool> = g(true)\n let b: List<%4$s -> Bool> = %5$s\n true\n}\n";
        StringBuilder taken = new StringBuilder(MODEL);
        StringBuilder ordering = new StringBuilder(MODEL);
        for (String held : List.of("[%s]", "{\n let w = %s\n [w]\n}", "List.map(q -> %s, [1])",
                "(q -> [%s])(n)")) {
            for (String b : List.of("g(true)", "{\n let r: (Bool) -> List<%s -> Bool> = g\n r(true)\n}")) {
                taken.append(f.formatted(taken.length(), held.formatted("(x, z) -> y"), "(S, A)",
                        "(A, S)", b.formatted("(A, S)")));
                String ordered = held.formatted("x -> x > A");
                ordering.append(f.formatted(ordering.length(), ordered, "(S)", "(T)",
                        b.formatted("(T)")));
                ordering.append(f.formatted(ordering.length(), ordered, "(T)", "(S)",
                        b.formatted("(S)")));
            }
        }
        assertDoesNotThrow(() -> checks(taken.toString()));
        // A body is refused once, so sixteen refusals are one of each.
        ACompiledModel.refusedWith(Collections.nCopies(16, "E1319"),
                Compilation.ofSource(ordering.toString(), "demo"));
    }

    @Test
    void whatNoReaderPutsRightIsRefusedByWhateverNameItIsAnswered() {
        Map<String, String> codes = new LinkedHashMap<>();
        for (String answered : List.of("y -> %s", "{\n let r = y -> %s\n r\n}",
                "{\n let r = k -> y -> %s\n r(n)\n}")) {
            codes.put("let f (n: Int) = " + answered.formatted("1 == \"s\""), "E1319");
            codes.put("let f (n: Int) = " + answered.formatted("{\n let w = q -> q\n y\n}"),
                    "E1808");
        }
        eachRefusedWith(codes);
    }

    /** Its uses decide what it takes all together, where no two of them go together. */
    @Test
    void theUsesOfAFunctionUnderANameAreWeighedTogether() {
        assertDoesNotThrow(() -> checks(MODEL + """
                let f (s: S) = {
                    let g = x -> x
                    (g((A, A)), g((B, s)), g((s, B)))
                }
                """));
    }

    /** Arguments no one of which takes the other, a sum put among one of its cases where a set of that
     *  case is to be answered, and a function of another number of parameters are none of them
     *  given. */
    @Test
    void whatDoesNotGoTogetherIsRefused() {
        eachRefusedWith(Map.of(
                "let f (xs: List<B>): Bool = List.contains(A, xs)", "E1317",
                "let f (s: S, sa: Set<A>): Set<A> = Set.insert(s, sa)", "E1812",
                "let f (p: (Int, Int) -> Bool) = List.filter(p, [1])", "E1317",
                "let f (q: (Int) -> Bool) = List.mapIndexed(q, [])", "E1317"));
    }

    /** An enumeration's order is its declaration's, and two of them place the same cases
     *  differently: which one a set of both is sorted by is the author's to say. */
    @Test
    void valuesOfTwoEnumerationsAreOrderedByTheOneThatIsNamed() {
        eachRefusedWith("E1816", List.of(
                "let f (r: In) = List.sort(Set.toList(Set.union(r.st, r.ts)))",
                "let f (s: S, t: T, st: Set<S>) = List.sort([Set.fold((acc, x) -> t, s, st)])", """
                let f (s: S, t: T) =
                    List.fold((acc, n) -> if List.length(List.sort([acc])) == 1 then t else t, s, [1])
                """, """
                let f (s: S, t: T) = Map.updateIfPresent("k", acc -> {
                    let (one, other) = acc
                    (if List.length(List.sort([one])) == 1 then t else t, [])
                }, Map.insert("k", (s, []), Map.empty))
                """));
        assertDoesNotThrow(() -> checks(MODEL + """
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
