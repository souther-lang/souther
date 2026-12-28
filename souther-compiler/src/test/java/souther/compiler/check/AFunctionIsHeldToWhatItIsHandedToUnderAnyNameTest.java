package souther.compiler.check;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.WhereItSits;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.Primary;
import souther.compiler.diag.msg.DataMessage;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.diag.msg.Message;
import souther.compiler.diag.msg.NameMessage;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A name of a function handed to a function parameter is the block that applies it (spec §blocks),
 * whatever holds the function: a value nobody wrote the type of, a value naming another, a library
 * operation, a choice, a local name, what a {@code depends on} brought. So it is taken where the
 * types agree and refused where they do not, whether or not the callee applies what it is given.
 *
 * <p>One model holds every row, a behavior to each, and a refusal is told by the line it is at.
 */
class AFunctionIsHeldToWhatItIsHandedToUnderAnyNameTest {

    private static final String MODEL = """
            module m exposing ( Out )
            data Out = Int
                invariant value > 0
            behavior inj : (n: Int) -> Int
            behavior clock : () -> Int
            behavior fixed : () -> Int
            let fixed = 7
            let inc (x: Int) = x + 1
            let adder (n: Int) = (x) -> x + n
            let ofHelper = inc
            let ofCall = adder(1)
            let ofLibrary = Int.abs
            let ofChoice = if 1 > 0 then inc else adder(2)
            let ofValue = ofCall
            let typed: (Int) -> Int = x -> x
            let ofTyped = typed
            let ofBlock = {
                let h = inc
                h
            }
            let ofMatch = match List.get(0, [ 1 ]) with
                | Some y -> inc
                | None -> inc
            let answering (n: Int): (Int) -> Int = x -> x
            let seven = 7
            let applies (f: (Int) -> Int, n: Int): Int = f(n)
            let ignores (f: (Int) -> Int, n: Int): Int = n
            let appliesText (f: (Int) -> String, n: Int): String = f(n)
            let ignoresText (f: (Int) -> String, n: Int): Int = n
            let ignoresTwo (f: (Int, Int) -> Int, n: Int): Int = n
            let appliesBoth (f: (Int) -> Int, g: (Int) -> String, n: Int): Int =
                f(n) + String.length(g(n))
            let ofA (f: (A) -> Int, n: Int): Int = n
            let ofB (f: (B) -> Int, n: Int): Int = n
            let toA (f: (Int) -> A, n: Int): Int = n
            let ofText (f: (String) -> String, s: String): String = f(s)
            data A
            data B
            data S = A | B
            let ofSum (s: S): Int = match s with
                | A -> 1
                | B -> 2
            let ofAny (s: S) = 1
            let same (s: S): S = s
            let onlyA (a: A): Int = 1
            let aToA (f: (A) -> A, n: Int): Int = onlyA(f(A))
            let handsSumOn (f: (S) -> Int, n: Int): Int = ofA(f, n)
            let run (f: () -> Int, n: Int): Int = f() + n
            let handsFirst (f: ((Int) -> Int, Int) -> Int, n: Int): Int = f(inc, n)
            let handsTwo (f: ((A) -> S, Int) -> Int, n: Int): Int = f(x -> A, n) + f(same, n)
            let ofList (fs: List<(Int) -> S>, n: Int): Int = n
            let ofOptional (f: Option<(Int) -> S>, n: Int): Int = n
            partial let ofListAgain (fs: List<(Int) -> S>, n: Int): Int =
                if n <= 0 then 0 else ofListAgain(fs, n - 1)
            let handsOn (f: (Int) -> String, n: Int): Int = ignoresText(f, n)
            let runs (f: () -> Int, n: Int): Int = run(f, n)
            partial let again (f: (Int) -> Int, n: Int): Int =
                if n <= 0 then 0 else f(n) + again(f, n - 1)
            """;

    private static final List<String> VALUES =
            List.of("ofHelper", "ofCall", "ofLibrary", "ofChoice", "ofValue", "typed",
                    "ofTyped", "ofMatch", "ofBlock");

    @Test
    void whatAgreesIsTakenAndWhatDoesNotIsRefusedWhereItIsHandedOver() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : VALUES) {
            rows.put("applies(" + f + ", n)", List.of());
            rows.put("ignoresText(" + f + ", n)", List.of("E1317"));
        }
        rows.put("List.length([ appliesText(ofBlock, n) ])", List.of("E1317"));
        rows.put("ignores(ofCall, n)", List.of());
        rows.put("List.length(List.map(ofCall, [ n ]))", List.of());
        rows.put("{ let g = ofCall; let h = g; ignores(h, n) }", List.of());
        rows.put("String.length(appliesText(ofCall, n))", List.of("E1805"));
        rows.put("handsOn(ofCall, n)", List.of("E1317"));
        rows.put("{ let g = ofCall; List.length([ appliesText(g, n) ]) }", List.of("E1317"));
        rows.put("ignoresTwo(ofCall, n)", List.of("E1802"));
        rows.put("{ let g = ofCall; appliesBoth(g, g, n) }", List.of("E1317"));
        rows.put("{ let g = ofCall; let h = g; ignoresText(h, n) }", List.of("E1317"));
        rows.put("(if n > 0 then ofCall else ofCall)(n)", List.of());
        rows.put("{ let g = (x) -> x + 1; again(g, n) }", List.of());
        rows.put("ignores(seven, n)", List.of("E1803"));
        rows.put("{ let g = seven; let h = g; ignores(h, n) }", List.of("E1803"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** What a use gives stands where the call writes it, whatever is written beside it, and where
     *  the function is handed over it is what the declaration there says. */
    @Test
    void whatAUseGivesIsReadAtThePlaceItIsWritten() {
        String open = "{ let f: (Int) -> Int = if n > 0 then inc else x -> x; let g = ";
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String second : List.of("g(f, n)", "handsFirst(g, n)")) {
            rows.put(open + "(h, x) -> h(x); g(inc, n) + " + second + " }", List.of());
            rows.put(open + "(x, h) -> 1; g(n, inc) + " + second + " }", List.of("E1807"));
        }
        rows.put(open + "(h, x) -> 1; g(String.length, n) + handsFirst(g, n) }", List.of("E1807"));
        rows.put("handsTwo((h, x) -> ofSum(h(A)) + x, n)", List.of());

        assertEquals(rows, said(rows, "", ""));
    }

    /** Functions no one of which stands for the others are of the type the position they are
     *  written in states, wherever several are written in one. */
    @Test
    void functionsWrittenInOnePositionAreOfTheTypeItStates() {
        String open = "{ let a: (Int) -> A = x -> A; let b: (Int) -> B = x -> B; let v: ";
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String chosen : List.of("if n > 0 then a else %s",
                "if Out(n) as ok then a else %s", "match same(A) with; | A -> a; | B -> %s")) {
            rows.put(open + "(Int) -> S = " + chosen.formatted("b") + "; n }", List.of());
        }
        rows.put(open + "List<(Int) -> S> = [ a, b ]; n }", List.of());
        rows.put(open + "List<(Int) -> S> = if n > 0 then [ a ] else [ b ]; n }", List.of());
        rows.put(open + "List<(Int) -> S> = [ a, inc ]; n }", List.of("E1318"));
        rows.put(open + "Option<(Int) -> S> = if n > 0 then x -> A else None; n }", List.of());

        assertEquals(rows, said(rows, "", ""));
    }

    /** What a parameter is declared to take is stated to the argument whatever is applied: a helper
     *  expanded, one that is not, a function chosen as it runs, a function under another name. */
    @Test
    void anArgumentIsReadWhereItsParametersTypeIsStated() {
        String open = "{ let a: (Int) -> A = x -> A; let b: (Int) -> B = x -> B; "
                + "let g: (List<(Int) -> S>, Int) -> Int = "
                + "if n > 0 then (fs, x) -> x else (fs, x) -> 1; "
                + "let k: ((Int) -> S, Int) -> Int = if n > 0 then (f, x) -> x else (f, x) -> 1; "
                + "let named = ofList; ";
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String applied : List.of("ofList", "ofListAgain", "g", "named")) {
            rows.put(open + applied + "([ a, b ], n) }", List.of());
            rows.put(open + applied + "([ a ] ++ [ x -> B ], n) }", List.of());
            rows.put(open + applied + "([ a, inc ], n) }", List.of("E1318"));
        }
        rows.put(open + "k(if n > 0 then x -> A else x -> B, n) }", List.of());
        rows.put(open + "k(if n > 0 then x -> A else x -> 1, n) }", List.of("E1807"));
        rows.put(open + "k(x -> A) }", List.of("E1802"));
        rows.put(open + "ofOptional(Some(if n > 0 then a else b), n) }", List.of());
        rows.put(open + "ofOptional(if n > 0 then a else None, n) }", List.of());
        rows.put(open + "ofOptional(a, n) }", List.of("E1317"));
        // What another use gives is not what a declaration says: this one may say more.
        rows.put("{ let h = (f, x) -> f(x); h(ofSum, A) + h(onlyA, A) }", List.of());
        rows.put("{ let h = (f, x) -> f(x); h(x -> x, n) + h(inc, n) }", List.of());
        // One branch says what the other takes, whichever use is written first and with no other.
        String chosen = "{ let h = (f, x) -> f(x); let k: ((Int) -> Int, Int) -> Int = h; ";
        String lambda = "h(if n > 0 then inc else x -> x, n)";
        rows.put(chosen + lambda + " }", List.of());
        rows.put(chosen + lambda + " + h(inc, n) }", List.of());
        rows.put(chosen + "h(inc, n) + " + lambda + " }", List.of());
        rows.put(chosen + "h(if n > 0 then inc else x -> \"s\", n) + h(inc, n) }",
                List.of("E1807"));
        rows.put(chosen + "k(if n > 0 then inc else inc, n) + k(inc, n) }", List.of());

        assertEquals(rows, said(rows, "", ""));
    }

    /** What is written on a function is held where it is applied and where nothing applies it. */
    @Test
    void theTypeWrittenOnAFunctionIsHeldWhateverIsDoneWithIt() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("inc", "ofTyped", "x -> x")) {
            rows.put("{ let g: (Int) -> Int = " + f + "; applies(g, g(n)) }", List.of());
            rows.put("{ let g: (Int) -> String = " + f + "; n }", List.of("E1317"));
            rows.put("{ let g: (Int) -> String = " + f + "; List.length([ g(n) ]) }",
                    List.of("E1317"));
            rows.put("{ let g: (Int) -> String = " + f + "; let k: (Int) -> String = x -> g(x); n }",
                    List.of("E1317"));
            rows.put("{ let g: (Int) -> Int = " + f + "; let h: (Int) -> String = g; "
                    + "List.length([ h(n) ]) }", List.of("E1317"));
        }
        rows.put("{ let g: (Int) -> Int = x -> x; List.length([ g(\"a\") ]) }", List.of("E1317"));
        rows.put("List.length([ typed(\"a\") ])", List.of("E1317"));
        rows.put("List.length([ answering(1)(\"a\") ])", List.of("E1317"));
        rows.put("{ let g: String = inc; n }", List.of("E1810"));
        rows.put("{ let g: Int = seven; run(g, g) }", List.of());
        rows.put("{ let g: () -> Int = seven; run(g, n) }", List.of());
        rows.put("{ let g: String = seven; n }", List.of("E1317"));
        rows.put("{ let g: String = seven; run(g, n) }", List.of("E1317"));
        rows.put("{ let g: () -> String = seven; run(g, n) }", List.of("E1317"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** A function kept only to be held to its type is no part of what runs. */
    @Test
    void aFunctionNothingAppliesIsCheckedAndNotEmitted() {
        String model = """
                module m exposing ( t )
                behavior t : (n: Int) -> Int
                let t (n) = {
                    %s
                    n
                }
                """;

        assertArrayEquals(behaviorOf(model.formatted("")),
                behaviorOf(model.formatted("let g: (Int) -> Int = x -> x")));
    }

    /** A function taking another number of arguments than the parameter it is handed to is refused
     *  for the call that handed it over, under a local name too, though the callee applies it. */
    @Test
    void anotherNumberOfArgumentsIsSaidOfTheCallThatHandedTheFunctionOver() {
        List<Diagnostic> said = ACompiledModel.diagnosticsOf(Compilation.ofSource("""
                module m exposing ( t )
                let appliesTwo (f: (Int, Int) -> Int, n: Int): Int = f(n, n)
                behavior t : (n: Int) -> Int
                let t (n) = {
                    let g = x -> x
                    appliesTwo(g, n)
                }
                """, "m"));

        assertEquals(List.of(new HelperMessage.TheBlockTakesAnotherNumberOfArguments("f",
                "appliesTwo", "2", "1")), said.stream().map(Diagnostic::said).toList());
    }

    /** A function taking another number of arguments than the type written on it is refused, though
     *  every use of it gives as many as it takes. */
    @Test
    void theTypeWrittenOnAFunctionSaysHowManyArgumentsItTakes() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("inc", "ofTyped", "x -> x")) {
            rows.put("{ let g: (Int, Int) -> Int = " + f + "; n }", List.of("E1802"));
        }
        for (String use : List.of("g(n)", "applies(g, n)")) {
            rows.put("{ let g: (Int, Int) -> Int = x -> x; " + use + " }", List.of("E1802"));
        }
        rows.put("{ let g: (Int, Int) -> Int = ofBlock; n }", List.of("E1802"));
        rows.put("{ let g: (Int) -> Int = Int.max; n }", List.of("E1802"));
        rows.put("{ let g: (Int) -> Int = Int.max; g(n, n) }", List.of("E1802"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** A lambda bound under no type takes its type from an application, under whatever name, or from
     *  where it is handed over. One nothing gives a type is refused, unless what would is a name
     *  that denotes nothing. */
    @Test
    void aBoundLambdaHasATypeWhetherOrNotAnythingReadsIt() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("{ let g = x -> x; n }", List.of("E1808"));
        rows.put("{ let g = x -> x; let h = g; n }", List.of("E1808"));
        rows.put("{ let g = x -> x; let h = y -> g(y); n }", List.of("E1808"));
        rows.put("{ let g = x -> x; g(n) }", List.of());
        rows.put("{ let g = x -> x; let h = g; h(n) }", List.of());
        rows.put("{ let g = x -> x; ignores(g, n) }", List.of());
        rows.put("{ let g = x -> String.length(x); ignores(g, n) }", List.of("E1317"));
        rows.put("{ let g = x -> x; applies(nope, g(n)) }", List.of("E1023"));
        rows.put("{ let g = x -> nope(x); n }", List.of("E1023"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** A binding holding a function has one type, whatever name, call or annotation it is used
     *  through, and one that takes what every use gives it is one type. */
    @Test
    void aFunctionBindingHasOneTypeOverEveryUseOfIt() {
        String two = "; g(n) + String.length(g(\"a\")) }";
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("x -> x", "if n > 0 then x -> x else x -> x")) {
            rows.put("{ let g = " + f + two, List.of("E1807"));
            rows.put("{ let g = " + f + "; g(n) + g(n) }", List.of());
        }
        for (String use : List.of("let h = g; g(n) + String.length(h(\"a\"))",
                "let h = ofHelper; g(n) + String.length(g(\"a\"))",
                "let h: (Int) -> Int = g; let k: (String) -> String = g; h(n) + String.length(k(\"a\"))",
                "applies(g, n) + String.length(ofText(g, \"a\"))",
                "ignores(g, n) + String.length(g(\"a\"))",
                "let h = g; ignores(h, n) + String.length(g(\"a\"))",
                "let h: (Int) -> Int = g; n + String.length(g(\"a\"))",
                "ignores(x -> g(x) + 1, n) + String.length(g(\"a\"))",
                "let k: (Int) -> Int = x -> g(x); n + String.length(g(\"a\"))",
                "let s = \"a\"; again(g, n) + String.length(g(s))",
                "List.length(List.map(g, [ n ])) + String.length(g(\"a\"))",
                "let k = y -> g(y); k(n) + String.length(g(\"a\"))")) {
            rows.put("{ let g = x -> x; " + use + " }", List.of("E1807"));
        }
        // Written to take the sum, it is given where either case is. One of another case, or one
        // answering the sum where a case is wanted, is not.
        for (String use : List.of("ofA(g, n) + ofB(g, n)", "List.length(List.map(g, [ A ]))")) {
            rows.put("{ let g: (S) -> Int = x -> ofSum(x); " + use + " }", List.of());
        }
        rows.put("{ let g: (A) -> Int = x -> 1; ofB(g, n) }", List.of("E1317"));
        rows.put("{ let g: (Int) -> S = x -> A; toA(g, n) }", List.of("E1317"));
        rows.put("List.length([ n ]) + List.length([ \"a\" ])", List.of());
        rows.put("{ let g = List.length; g([ n ]) + g([ \"a\" ]) }", List.of("E1807"));
        rows.put("{ let g = x -> x; let ys = [ n ]; g(n) + List.length(List.map(g, ys)) }",
                List.of());
        rows.put("{ let g = x -> List.length(x); g([]) + g([ n ]) }", List.of());
        for (String f : List.of("x -> ofSum(x)",
                "if n > 0 then x -> ofSum(x) else x -> ofSum(x)")) {
            rows.put("{ let s: S = B; let g = " + f + "; g(A) + g(s) }", List.of());
            rows.put("{ let s: S = B; let g = " + f + "; g(A) + g(B) + g(s) }", List.of());
            rows.put("{ let g = " + f + "; g(A) + g(B) }", List.of("E1807"));
        }
        rows.put("{ let g: (S) -> Int = x -> ofSum(x); g(A) + g(B) }", List.of());

        assertEquals(rows, said(rows, "", ""));
    }

    /** A name's declaration says what a binding given it takes, so every use of it is held to that
     *  and none to another, whether the declaration writes what it answers or leaves it off. */
    @Test
    void aBindingGivenANameTakesWhatItsDeclarationSays() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("ofSum", "ofAny", "if n > 0 then ofSum else ofSum")) {
            for (String use : List.of("g(A) + g(B)", "let h = g; h(B) + g(A)",
                    "ofA(g, n) + ofB(g, n)", "List.length(List.map(g, [ A ])) + g(B)")) {
                rows.put("{ let g = " + f + "; " + use + " }", List.of());
            }
        }
        rows.put("{ let g = onlyA; g(A) + g(B) }", List.of("E1317"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** What a lambda's uses give it between them is what it takes at each: its body is read at that
     *  and so is what it answers, as it is where the type is written or the lambda is chosen. */
    @Test
    void aLambdaIsReadAtWhatAllItsUsesGiveIt() {
        String matching = "x -> match x with; | A -> 1; | B -> 2";
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("x -> x", "if n > 0 then x -> x else x -> x")) {
            rows.put("{ let s: S = B; let g = " + f + "; ofSum(g(A)) + ofSum(g(s)) }", List.of());
            rows.put("{ let s: S = B; let g = " + f + "; onlyA(g(A)) + ofSum(g(s)) }",
                    List.of("E1317"));
        }
        rows.put("{ let s: S = B; let g = x -> x; aToA(g, n) + ofSum(g(s)) }", List.of("E1317"));
        rows.put("{ let s: S = B; let g = " + matching + "; g(A) + g(s) }", List.of());
        rows.put("{ let s: S = B; let g = " + matching + "; g(s) + g(A) }", List.of());
        rows.put("{ let g = " + matching + "; g(A) + g(A) }", List.of("E1202"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** What a use gives may rest on what another function answers, or on what the function itself
     *  does, so whether the uses agree is asked once every one of them is known. */
    @Test
    void whetherUsesAgreeIsAskedOnceWhatTheyRestOnIsKnown() {
        String open = "{ let s: S = B; let f = ";
        Map<String, List<String>> rows = new LinkedHashMap<>();
        Map.of("x -> x", "y -> 1",
                "if n > 0 then x -> x else x -> x", "if n > 0 then y -> 1 else y -> 2")
                .forEach((f, g) -> {
                    String both = open + f + "; let g = " + g + "; ";
                    rows.put(both + "g(f(A)) + g(B) + ofSum(f(s)) }", List.of());
                    rows.put(both + "ofSum(f(s)) + g(B) + g(f(A)) }", List.of());
                    rows.put(both + "g(f(A)) + g(B) }", List.of("E1807"));
                    rows.put(open + f + "; ofSum(f(f(A))) }", List.of());
                });
        for (String f : List.of("x -> [ x ]", "if n > 0 then x -> [ x ] else x -> [ x ]")) {
            rows.put(open + f + "; if f(A) == f(s) then 1 else 2 }", List.of());
        }
        for (String f : List.of("x -> if n > 0 then x else B",
                "if n > 0 then x -> if n > 0 then x else B else x -> if n > 0 then x else B")) {
            rows.put(open + f + "; ofSum(f(B)) + ofSum(f(f(A))) }", List.of());
        }
        rows.put(open + "if n > 0 then x -> List.length(x) else x -> 1; f([]) }", List.of());
        rows.put(open + "if n > 0 then x -> 1 else x -> 2; "
                + "let k = if n > 0 then (h, x) -> h(A) else (h, x) -> h(A); "
                + "k(f, A) + f(A) + k(ofSum, s) }", List.of());

        assertEquals(rows, said(rows, "", ""));
    }

    /** A function given what it answers takes a type that would have to hold itself where it answers
     *  a list of what it takes, and there is none. */
    @Test
    void aFunctionWhoseTypeWouldHoldItselfIsRefused() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("x -> [ x ]", "if n > 0 then x -> [ x ] else x -> [ x ]")) {
            rows.put("{ let f = " + f + "; List.length(f(f([]))) }", List.of("E1807"));
            rows.put("{ let f = " + f + "; let g = y -> [ y ]; "
                    + "List.length(f(g([]))) + List.length(g(f([]))) }", List.of("E1807"));
            rows.put("{ let f = " + f + "; let g = y -> [ y ]; let h = z -> [ z ]; "
                    + "List.length(h(g(f([])))) }", List.of());
        }

        assertEquals(rows, said(rows, "", ""));
    }

    /** One that puts what stands at one position inside another takes more at each use, and what it
     *  takes is a type however many uses that takes to be known. */
    @Test
    void aFunctionFillingOnePositionFromAnotherTakesWhatThatComesTo() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("{ let g = p -> { let (x, y, z) = p; ([ y ], [ z ], []) }; "
                + "let (a, b, c) = g(g(g(([], [], [])))); List.length(c) }", List.of());

        assertEquals(rows, said(rows, "", ""));
    }

    /** A function chosen between lambdas is used wherever something says what is taken there, and
     *  one used with another number of arguments is refused for that number. */
    @Test
    void aFunctionChosenBetweenLambdasIsUsedAsOneWrittenOnceIs() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("x -> 1", "if n > 0 then x -> 1 else x -> 2")) {
            String g = "{ let g = " + f + "; ";
            rows.put(g + "let h: (A) -> Int = g; n }", List.of());
            rows.put(g + "let hs: List<(A) -> Int> = [ g ]; n }", List.of());
            rows.put(g + "n }", List.of("E1808"));
            rows.put(g + "g(n, n) }", List.of("E1802"));
            rows.put(g + "ignoresTwo(g, n) }", List.of("E1802"));
            rows.put(g + "g(nope(n)) }", List.of("E1023"));
        }

        assertEquals(rows, said(rows, "", ""));
    }

    /** What a use gives a function is read where the use stands, so it may rest on a name bound
     *  between the two. */
    @Test
    void aUseMayRestOnANameBoundAfterTheFunction() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("x -> ofSum(x)",
                "if n > 0 then x -> ofSum(x) else x -> ofSum(x)")) {
            rows.put("{ let g = " + f + "; let s: S = B; g(A) + g(s) }", List.of());
            rows.put("{ let g = " + f + "; let ys = [ same(A) ]; List.length(List.map(g, ys)) }",
                    List.of());
            rows.put("{ let g = " + f + "; let h = g; let ys = [ same(A) ]; "
                    + "g(A) + List.length(List.map(h, ys)) }", List.of());
            rows.put("{ let g = " + f + "; let a = A; let b = B; g(a) + g(b) }", List.of("E1807"));
        }

        assertEquals(rows, said(rows, "", ""));
    }

    /** A function is given where one taking less, or answering more, is taken, whatever wrote it
     *  and wherever it is given, and nowhere the other way round. */
    @Test
    void aFunctionOfTheSumStandsWhereOneOfACaseIsTaken() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (String f : List.of("x -> 1", "if n > 0 then x -> 1 else x -> ofSum(x)", "ofSum")) {
            String g = "{ let g: (S) -> Int = " + f + "; ";
            for (String use : List.of("ofA(g, n)", "List.length(List.map(g, [ A ]))",
                    "let h: (A) -> Int = g; h(A)", "let gs: List<(A) -> Int> = [ g ]; n")) {
                rows.put(g + use + " }", List.of());
            }
        }
        rows.put("handsSumOn(ofSum, n)", List.of());
        rows.put("{ let g: (S) -> Int = ofSum; ofA(if n > 0 then g else onlyA, n) }", List.of());
        for (String f : List.of("x -> x", "if n > 0 then x -> x else x -> x")) {
            rows.put("{ let g: (S) -> S = " + f + "; aToA(g, n) }", List.of("E1317"));
        }
        rows.put("{ let g: (A) -> Int = if n > 0 then x -> 1 else x -> 2; "
                + "let h: (S) -> Int = g; n }", List.of("E1317"));

        assertEquals(rows, said(rows, "", ""));
    }

    /** What stands as a function of a case is the function it is when it runs. */
    @Test
    void aFunctionStandingAsAnotherRunsAsItself() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module m exposing ( t )
                data A
                data B
                data S = A | B
                let number (s: S): Int = match s with
                    | A -> 1
                    | B -> 2
                let ofA (f: (A) -> Int): Int = f(A)
                let handsOn (f: (S) -> Int): Int = ofA(f)
                behavior t : (n: Int) -> Int
                let t (n) = {
                    let s: S = if n > 0 then B else A
                    let chosen: (S) -> Int = if n > 0 then x -> number(x) else x -> 7
                    let kept: List<(A) -> Int> = [ chosen ]
                    let held: Option<(A) -> Int> = Some(x -> 0)
                    let named: (A) -> Int = chosen
                    let g = x -> match x with
                        | A -> 10
                        | B -> 20
                    let mapped = List.sum(List.map(chosen, [ A, A ]))
                    ofA(chosen) + handsOn(number) + named(A) + List.length(kept) + mapped + g(A) + g(s)
                }
                example t
                    | "all" : (1) -> 36
                """));
    }

    /** Every reader of a body reads its functions at the same types: of a value, of a recursion, of
     *  a clause, and of what another module reaches. */
    @Test
    void aBodyIsReadAlikeWhereverItStands() {
        String body = """
                {
                    let g = x -> match x with
                        | A -> 1
                        | B -> 2
                    g(A) + g(%s)
                }
                """;
        Compilation c = ACompiledModel.compiles(Compilation.ofSources(List.of("""
                module lib exposing ( A, B, S, ofB, reached )
                data Kept
                data A
                data B
                data S = A | B
                let ofB: S = B
                """ + "let reached (s: S): Int = " + body.formatted("s"), """
                module app exposing ( t )
                import lib ( A, B, S, ofB, reached )
                """ + "let held = " + body.formatted("ofB")
                + "let count (s: S): Int = " + body.formatted("s")
                + "partial let down (s: S, n: Int): Int = if n > 0 then down(s, n - 1) else "
                + body.formatted("s") + """
                data Held = { s: S, n: Int }
                    invariant count(s) > n
                behavior t : (n: Int) -> Int
                    ensures value > count(ofB) + n
                let t (n) = held + down(B, n) + reached(B) + Held { s = B, n = n }.n
                example t
                    | "all" : (1) -> 10
                """), ModulePath.EMPTY));

        assertTrue(c.db().ask(new Bodies.RecursionAtACall("app", "down")).present());
    }

    private static final String SUMS = """
            data A
            data B
            data C
            data S = A | B
            data T = B | A
            data U = A | B | C
            """;

    /** One function is not read at one type for one use and at another for the next, wherever it is
     *  bound and wherever what it is bound in is copied to: the two sums order their cases each
     *  their own way, and what both come to does not order them. */
    @Test
    void aFunctionIsOfOneTypeWhereverWhatBindsItIsCopied() {
        String open = "{\n    let k = x -> x > A\n    (a, b) -> k(a) == k(b)\n}\n";
        String both = "{\n    let k = x -> x > A\n    k(s) == k(t)\n}\n";
        Map<List<String>, List<String>> rows = new LinkedHashMap<>();
        rows.put(List.of("let u (s: S, t: T) = " + both), List.of("E1319"));
        rows.put(List.of("data D = { s: S, t: T }\n    invariant " + both), List.of("E1319"));
        rows.put(List.of("behavior b : (s: S, t: T) -> Bool\n    ensures value == " + both
                + "let b (s, t) = true\n"), List.of("E1319"));
        String made = "let made (n: Int) = " + open;
        rows.put(List.of(made + "let u (s: S, t: T) = made(1)(s, t)\n"), List.of("E1319"));
        rows.put(List.of(made + "let u (s: S, w: U) = made(1)(s, w)\n"), List.of("E1808"));
        rows.put(List.of(made + "let u (s: S, t: S) = made(1)(s, t)\n"), List.of());
        rows.put(List.of("import lib ( S, T, made )\nlet u (s: S, t: T) = made(1)(s, t)\n",
                "module lib exposing ( A, B, C, S, T, U, made )\n" + SUMS + made),
                List.of("E1319"));
        String answered = "{\n    let k = n -> x -> x > A\n    k(1)(s) == k(2)(t)\n}\n";
        rows.put(List.of("let u (s: S, t: T) = " + answered), List.of("E1319"));
        rows.put(List.of("let u (s: S, t: S) = " + answered), List.of());

        Map<List<String>, List<String>> said = new LinkedHashMap<>();
        rows.keySet().forEach(row -> {
            List<String> sources = new ArrayList<>(row);
            sources.set(0, "module m\n" + (row.size() == 1 ? SUMS : "") + row.getFirst());
            said.put(row, ACompiledModel.diagnosticsOf(
                            Compilation.ofSources(sources, ModulePath.EMPTY))
                    .stream().map(Diagnostic::code).toList());
        });

        assertEquals(rows, said);
    }

    /** What a function is given is said by what its callee writes and by nothing its body was read
     *  at before that was known: neither the sums declared beside it nor whether the callee's own
     *  answer is known has a part in it. */
    @Test
    void aFunctionHandedOverIsGivenWhatTheCalleeWrites() {
        ACompiledModel.compiles(Compilation.ofSource("module m\n" + SUMS + """
                let folded (n: Int): S = {
                    let step = (x, i) -> if x > A then A else B
                    List.fold(step, A, [ n ])
                }
                let later (p: (S) -> Bool, t: T) = x -> p(t) == x
                let handed (n: Int): Bool = {
                    let k = x -> x > A
                    let j: (Bool) -> Bool = later(k, B)
                    j(true)
                }
                """, "m"));
    }

    /** A function bound in a body is read there with all that the body may name, and one that a
     *  function answers is given what that answer is. */
    @Test
    void aFunctionIsReadWithAllThatItsBodyMayName() {
        ACompiledModel.compiles(Compilation.ofSource("""
                module m
                behavior twice : (n: Int) -> Int
                let twice (n) = n * 2
                behavior sent : (n: Int) -> Int
                let applied (f: (Int) -> Int, n: Int): Int = f(n)
                let curried (f: (Int) -> (Int) -> Int): Int = f(1)(2)
                behavior run : (n: Int) -> Int
                    depends on sent
                let run (n, sent) = {
                    let k = x -> x + n
                    let of = twice
                    let c = x -> y -> z -> x + y + z
                    let d = x -> y -> k(x) + y
                    let none = List.map(x -> x, List.map(k, []))
                    let all = List.fold((acc, x) -> k(acc), 0, [])
                    applied(sent, k(1)) + of(all) + c(1)(2)(3) + d(1)(2) + curried(d)
                }
                """, "m"));
    }

    /** A rule a clause states beside such a function is still known where a value is built. */
    @Test
    void aClauseHoldingAFunctionOfTheSumIsReadForWhatItStates() {
        ACompiledModel.refusedWith(List.of("E2010"), Compilation.ofSource("""
                module m exposing ( t )
                data A
                data B
                data S = A | B
                let count (s: S): Int = {
                    let g = x -> match x with
                        | A -> 1
                        | B -> 2
                    g(A) + g(s)
                }
                data Held = { s: S, n: Int }
                    invariant n > 0 && count(s) > 0
                behavior t : (n: Int) -> Int
                let t (n) = Held { s = B, n = 0 }.n
                """, "m"));
    }

    /** A call that gives another number of arguments leaves the bodies beside it to be checked. */
    @Test
    void aBodyThatDoesNotExpandHidesNoOther() {
        ACompiledModel.refusedWith(List.of("E1802", "E1317"), Compilation.ofSource("""
                module m exposing ( t, u )
                let inc (x: Int) = x + 1
                behavior t : (n: Int) -> Int
                let t (n) = inc(n, n)
                behavior u : (n: Int) -> Int
                let u (n) = "a"
                """, "m"));
    }

    /** A message names what the source names, and an argument of anything else by its place. */
    @Test
    void aMessageShowsNoNameThisCompilerComposed() {
        for (String body : List.of("{\n    let g: (String) -> Int = inc\n    g(n)\n}",
                "opens(n)", "answering(1)(\"a\")", "{\n    let Amount(x) = y -> y\n    n\n}")) {
            CompileException refused = assertThrows(CompileException.class,
                    () -> Compiler.compile("""
                            module m exposing ( t )
                            data Amount = Int
                            let inc (x: Int) = x + 1
                            let opens (Amount(x)) = x
                            let answering (n: Int): (Int) -> Int = x -> x
                            behavior t : (n: Int) -> Int
                            let t (n) = %s
                            """.formatted(body)));

            assertFalse(refused.getMessage().contains("$"), refused.getMessage());
            assertFalse(refused.getMessage().contains("of  "), refused.getMessage());
        }
    }

    /** A value is called what the source calls it at that place, whatever holds it there. */
    @Test
    void aValueIsNamedAsItIsWritten() {
        Map<String, Message> rows = new LinkedHashMap<>();
        for (String type : List.of("", ": Int")) {
            rows.put("{\n    let g" + type + " = seven\n    applies(g, n)\n}",
                    new HelperMessage.AValueWhereAFunctionIsTaken("f", "applies", "g"));
        }
        rows.put("{\n    let g: (Int) -> Int = seven\n    ignores(g, n)\n}",
                new NameMessage.ItIsNotAFunctionHere("seven"));
        rows.put("P { ...seven }.k", new DataMessage.SpreadIsNotADataValue("seven"));

        Map<String, Message> said = new LinkedHashMap<>();
        rows.keySet().forEach(body -> said.put(body,
                ACompiledModel.diagnosticsOf(Compilation.ofSource("""
                        module m exposing ( t )
                        data P = { k: Int }
                        let seven = 7
                        let applies (f: (Int) -> Int, n: Int): Int = f(n)
                        let ignores (f: (Int) -> Int, n: Int): Int = n
                        behavior t : (n: Int) -> Int
                        let t (n) = %s
                        """.formatted(body), "m")).getFirst().said()));

        assertEquals(rows, said);
    }

    private static byte[] behaviorOf(String model) {
        return Compiler.compile(model).get("m.$Behavior$T$Impl").bytes();
    }

    /** A lambda answering a case answers it as the sum its written type says. */
    @Test
    void aCaseIsAnsweredAsTheSumTheFunctionIsWrittenToAnswer() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module m exposing ( t )
                data A
                data B
                data S = A | B
                let ofValue: (Int) -> S = x -> A
                let ofHelper (n: Int): (Int) -> S = x -> B
                let number (s: S): Int = match s with
                    | A -> 1
                    | B -> 2
                behavior t : (n: Int) -> Int
                let t (n) = {
                    let g: (Int) -> S = x -> A
                    let unused: (Int) -> S = x -> A
                    let shown = match g(n) with
                        | A -> 1
                        | B -> 2
                    shown + number(ofValue(n)) + number(ofHelper(1)(n))
                }
                example t
                    | "all three" : (1) -> 4
                """));
    }

    /** What says an argument is a function is what it is read to be, however it is written. */
    @Test
    void whatIsWorkedOutToBeAFunctionIsTakenWhereOneIs() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("applies(if n > 0 then x -> x else inc, n)", List.of());
        rows.put("applies({ let h = inc; h }, n)", List.of());
        rows.put("applies(adder(n), n)", List.of());
        rows.put("List.length(List.map(z -> List.fold((g, f) -> f, inc, [ inc ])(z), [ n ]))",
                List.of());
        rows.put("applies(1 + n, n)", List.of("E1804"));
        rows.put("applies(if n > 0 then inc else (x, y) -> x, n)", List.of("E1802"));
        rows.put("applies(if n > 0 then inc else x -> \"a\", n)", List.of("E1807"));
        for (String call : List.of("ignores(%s, n)", "again(%s, n)",
                "List.length(List.map(%s, [ n ]))",
                "{ let g: ((Int) -> Int) -> Int = h -> h(n); g(inc) + g(%s) }")) {
            rows.put(call.formatted("if n > 0 then inc else ofCall"), List.of());
            rows.put(call.formatted("if n > 0 then 1 else 2"), List.of("E1804"));
        }

        assertEquals(rows, said(rows, "", ""));
    }

    /** Worked out once, and applied wherever the function handed it applies it. */
    @Test
    void aFunctionWorkedOutAtAnArgumentIsTheOneApplied() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module m exposing ( t )
                let inc (x: Int) = x + 1
                let twice (f: (Int) -> Int, n: Int): Int = f(f(n))
                behavior t : (n: Int) -> Int
                let t (n) = {
                    let g: ((Int) -> Int) -> Int = h -> h(n)
                    let chosen = if n > 1 then x -> x * n else inc
                    let sure = if n > 9 then unreachable "no" else inc
                    twice(if n > 1 then x -> x * n else inc, 1) + g(if n > 1 then chosen else inc)
                        + twice(sure, n)
                }
                example t
                    | "multiplies" : (3) -> 23
                    | "increments" : (1) -> 8
                """));
    }

    /** A value of another module is held under the type written on it, whatever value names it. */
    @Test
    void aValueNamingAnotherModulesFunctionHoldsItUnderTheTypeWrittenOnIt() {
        Compilation c = Compilation.ofSources(List.of("""
                module lib exposing ( bump )
                let bump: (Int) -> Int = x -> x
                """, """
                module app exposing ( t )
                import lib ( bump )
                let ofImported = bump
                let held = [ bump ]
                behavior t : (n: Int) -> Int
                let t (n) = ofImported(n) + List.length(held)
                example t
                    | "both" : (2) -> 3
                """), ModulePath.EMPTY);

        assertEquals(List.of(), ACompiledModel.diagnosticsOf(c));
    }

    @Test
    void whatADependencyBroughtIsHeldUnderANameOfItsOwn() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("applies(inj, n)", List.of());
        rows.put("{ let g = inj; g(n) }", List.of());
        rows.put("{ let g = inj; applies(g, n) }", List.of());

        assertEquals(rows, said(rows, " depends on inj", ", inj"));
    }

    /** A definition with no parameters is what stands where a function of nothing is taken. */
    @Test
    void aFunctionOfNothingIsHandedOverToo() {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("run(clock, n)", List.of());
        rows.put("runs(clock, n)", List.of());
        rows.put("run(fixed, clock())", List.of());
        rows.put("run(seven, clock())", List.of());
        rows.put("{ let g = seven; let h = g; run(h, clock()) }", List.of());
        rows.put("{ let g = seven; g() + clock() }", List.of());
        rows.put("{ let g = clock; run(g, g()) }", List.of());

        assertEquals(rows, said(rows, " depends on clock", ", clock"));
    }

    /** A row's position takes a value, so a function named there is refused as what it is. */
    @Test
    void aFunctionNamedByARowIsRefused() {
        Map<String, String> said = Map.of("(ofBehavior) -> 1", "E1024", "(1) -> ofBehavior", "E1024",
                "(inc) -> 1", "E1812", "(1) -> inc", "E1905");
        said.forEach((row, code) -> ACompiledModel.refusedWith(List.of(code), Compilation.ofSource("""
                module m exposing ( ofBehavior )
                let inc (x: Int) = x + 1
                behavior ofBehavior : (n: Int) -> Int
                let ofBehavior (n) = n
                example ofBehavior
                    | "row" : %s
                """.formatted(row), "m")));
    }

    /** Asked what the value holds, the recursion answers as the call it stays. */
    @Test
    void aValueOfARecursionNobodyTypedIsRefusedForTheRecursion() {
        Compilation c = Compilation.ofSource("""
                module m
                let down (x: Int) = if x > 0 then down(x - 1) else 0
                let v = down(3)
                """, "m");

        ACompiledModel.refusedWith(List.of("E1813"), c);
    }

    /** What the compiler says of each row, each the body of a behavior of its own. */
    private static Map<String, List<String>> said(Map<String, List<String>> rows, String clause,
                                                  String parameter) {
        StringBuilder source = new StringBuilder(MODEL);
        Map<String, List<String>> out = new LinkedHashMap<>();
        TreeMap<Integer, String> rowFrom = new TreeMap<>();
        for (String row : rows.keySet()) {
            int at = rowFrom.size();
            rowFrom.put((int) source.toString().lines().count() + 1, row);
            out.put(row, new ArrayList<>());
            source.append("behavior t").append(at).append(" : (n: Int) -> Int").append(clause)
                    .append("\nlet t").append(at).append(" (n").append(parameter).append(") = ")
                    .append(row.replace("{ ", "{\n    ").replace("; |", "\n        |")
                            .replace("; ", "\n    ").replace(" }", "\n}")).append('\n');
        }
        String model = source.toString();
        Compilation c = Compilation.ofSources(List.of(model), ModulePath.EMPTY);
        for (Diagnostic each : ACompiledModel.diagnosticsOf(c)) {
            int line = WhereItSits.in(model,
                    ((Primary.InSource) each.primary()).place().region()).start().line();
            out.get(rowFrom.floorEntry(line).getValue()).add(each.code());
        }
        return out;
    }
}
