package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.TypeMessage.AModelTypeOwnsTheAbsence;
import souther.compiler.diag.msg.TypeMessage.AParameterCarriesAnOptional;
import souther.compiler.diag.msg.TypeMessage.AnOutputCarriesAnOptional;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * `Option<T>` is the name of the type a `?` field has, and a model may write it, and make one with
 * `Some` and `None`, anywhere inside the model. Where it may not stand is a behavior's boundary, where
 * the vocabulary is the model's own and absence belongs to the data that carries it.
 */
class OptionAsAWrittenTypeTest {

    private static final String HEAD = """
            module demo

            data Amount = Int
            data Receipt = { total: Amount }
            """;

    private static CompileException err(String model) {
        return assertThrows(CompileException.class, () -> Compiler.compile(model));
    }

    /** The compile was refused for an optional at a behavior's boundary, input or output. */
    private static void assertRefusedForAnOptional(CompileException e) {
        assertTrue(e.diagnostics().stream().map(Diagnostic::said)
                        .anyMatch(said -> said instanceof AParameterCarriesAnOptional
                                || said instanceof AnOutputCarriesAnOptional),
                e.getMessage());
    }

    /** The parameters the compile was refused over for carrying an optional. */
    private static List<String> parametersRefusedForAnOptional(CompileException e) {
        return e.diagnostics().stream().map(Diagnostic::said)
                .filter(said -> said instanceof AParameterCarriesAnOptional)
                .map(said -> ((AParameterCarriesAnOptional) said).parameter())
                .toList();
    }

    // --- reading an optional: the type may be written -------------------------------------------

    @Test
    void aDataFieldMayNameTheType() {
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                data Note = { text: Option<String> }
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt
                let bill (a) = Receipt { total = a }
                """));
    }

    @Test
    void aHelperMayNameTheTypeItReadsAndPassesOn() {
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt, Amount
                let firstOf (xs: List<Int>) : Option<Int> = List.get(0, xs)
                let orZero (o: Option<Int>) : Int = Option.withDefault(0, o)
                let bill (a) = Receipt { total = Amount(orZero(firstOf([ 1 ]))) }
                """));
    }

    @Test
    void aRecursiveHelperMayDeclareAnOptionalReturn() {
        // A recursive helper must declare its return type (spec §fn-declaration), so naming the type is the only
        // way to write this one at all. It answers the binding that holds what it read.
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt, Amount
                partial let firstOver (n: Int, xs: List<Int>) : Option<Int> = {
                    let head = List.get(0, xs)
                    match head with
                        | Some v -> if v > n then head else firstOver(n, List.drop(1, xs))
                        | None -> head
                }
                let bill (a) = Receipt { total = Amount(Option.withDefault(0, firstOver(1, [ 1, 2 ]))) }
                """));
    }

    @Test
    void aRecursiveHelperMayAnswerAnOptionalItMakes() {
        // The same helper writing what it answers in each arm rather than passing on what it read.
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt, Amount
                partial let firstOver (n: Int, xs: List<Int>) : Option<Int> =
                    match List.get(0, xs) with
                        | Some v -> if v > n then Some(v) else firstOver(n, List.drop(1, xs))
                        | None -> None
                let bill (a) = Receipt { total = Amount(Option.withDefault(0, firstOver(1, [ 1, 2 ]))) }
                """));
    }

    @Test
    void aFilterMapStepMayDropEverything() {
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt, Amount
                let drop (n: Int) : Option<Int> = match List.get(0, [ n ]) with
                    | Some v -> None
                    | None -> None
                let bill (a) = Receipt { total = Amount(List.length(List.filterMap(drop, [ 1, 2 ]))) }
                """));
    }

    @Test
    void aFunctionTypeMayNameTheTypeItsResultIs() {
        // A function-typed parameter must be annotated (spec §fn-declaration), so a combinator taking a step that
        // answers an optional needs the name too.
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt, Amount
                let keep (n: Int) : Option<Int> = List.get(0, [ n ])
                let firstKept (step: (Int) -> Option<Int>, xs: List<Int>) : Int =
                    Option.withDefault(0, List.get(0, List.filterMap(step, xs)))
                let bill (a) = Receipt { total = Amount(firstKept(keep, [ 1, 2 ])) }
                """));
    }

    @Test
    void aLocalBindingMayNameTheTypeItReads() {
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                behavior bill : (a: Amount) -> Receipt
                    constructs Receipt, Amount
                let bill (a) = {
                    let p: Option<Int> = List.get(0, [ 1 ])
                    Receipt { total = Amount(Option.withDefault(0, p)) }
                }
                """));
    }

    // --- making an optional: `Some` and `None`, and a value given to a `?` field -----------------

    @Test
    void aFieldTakesAnOptionalMadeByARule() {
        // The wrap reaches the branches of the value being given to the field.
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                data Note = { text: String? }
                behavior write : (a: Amount) -> Note
                    constructs Note
                let write (a) = Note { text = if a.value > 0 then "positive" else None }
                """));
    }

    /** What each expression comes to for an input of 2, worked out by the code it compiles to. */
    @Test
    void anOptionalIsMadeAnywhereAnExpressionStands() throws Exception {
        Map<String, Long> comesTo = new LinkedHashMap<>();
        comesTo.put("Option.withDefault(9, None)", 9L);
        comesTo.put("Option.withDefault(9, Some(n))", 2L);
        comesTo.put("orNine(None)", 9L);
        comesTo.put("orNine(Some(n))", 2L);
        comesTo.put("orNine(nothing(n))", 9L);
        comesTo.put("orNine(small(n))", 2L);
        comesTo.put("orNine(small(n + 5))", 9L);
        comesTo.put("orNine(if n > 5 then None else Some(n))", 2L);
        comesTo.put("orNine(if n > 5 then Some(n) else None)", 9L);
        comesTo.put("orNine(match small(n) with | Some v -> Some(v + 1) | None -> None)", 3L);
        comesTo.put("{ let p = None orNine(p) }", 9L);
        comesTo.put("{ let p: Option<Int> = None orNine(p) }", 9L);
        comesTo.put("{ let p = Some(n) orNine(p) }", 2L);
        comesTo.put("List.length(List.filterMap(x -> None, [ 1, 2, 3 ]))", 0L);
        comesTo.put("List.sum(List.filterMap(x -> if x > 1 then Some(x) else None, [ 1, 2, 3 ]))",
                5L);
        comesTo.put("List.sum(List.filterMap(small, [ 1, 7, 3 ]))", 4L);
        comesTo.put("List.length([ None, Some(n) ])", 2L);
        comesTo.put("if Some(n) == Some(2) then 1 else 0", 1L);
        comesTo.put("if small(n) == nothing(n) then 1 else 0", 0L);
        // An optional of an optional holds an absence of its own.
        comesTo.put("match Some(nothing(n)) with | Some v -> orNine(v) | None -> 0", 9L);
        comesTo.put("depth(Some(None))", 1L);
        comesTo.put("depth(Some(Some(n)))", 2L);
        comesTo.put("depth(None)", 0L);
        // A case is held as the sum the optional is of.
        comesTo.put("weight(None)", 9L);
        comesTo.put("weight(Some(Full))", 1L);
        comesTo.put("weight(if n > 5 then Some(Full) else Some(Empty))", 0L);

        for (Map.Entry<String, Long> each : comesTo.entrySet()) {
            assertEquals(each.getValue(), answerOf(each.getKey()), each.getKey());
        }
    }

    private static Object answerOf(String expression) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data Full
                data Empty
                data Level = Full | Empty

                let orNine (o: Option<Int>) : Int = Option.withDefault(9, o)
                let nothing (n: Int) : Option<Int> = None
                let small (n: Int) : Option<Int> = if n > 5 then None else Some(n)
                let depth (o: Option<Option<Int>>) : Int = match o with
                    | Some held -> match held with
                        | Some v -> 2
                        | None -> 1
                    | None -> 0
                let weight (o: Option<Level>) : Int = match o with
                    | Some level -> match level with
                        | Full -> 1
                        | Empty -> 0
                    | None -> 9

                behavior count : (n: Int) -> Int
                let count (n) =
                """ + "    " + expression + "\n"),
                OptionAsAWrittenTypeTest.class.getClassLoader());
        return Codecs.apply(
                Emitted.behavior(loader, "demo", "count").getConstructor().newInstance(), 2L);
    }

    /** Stating an optional type wraps nothing: a value standing there is not one. */
    @Test
    void aValueOnItsOwnIsNoOptionalOutsideAField() {
        for (String helper : new String[] {
                "let keep (n: Int) : Option<Int> = n",
                "let keep (n: Int) : Option<Int> = { let p: Option<Int> = n p }",
        }) {
            CompileException e = err(HEAD + helper + """

                    behavior bill : (a: Amount) -> Receipt
                        constructs Receipt, Amount
                    let bill (a) = Receipt { total = Amount(Option.withDefault(7, keep(1))) }
                    """);
            assertTrue(e.getMessage().contains("Int?"), helper + " :: " + e.getMessage());
        }
    }

    /** The branches of an `if` or a `match` standing where an optional type is stated are each held
     *  as one, whatever states it. */
    @Test
    void aBranchIsHeldAsTheOptionalItsPositionStates() throws Exception {
        assertEquals(2L, answerOf("""
                {
                        let p: Option<Int> = if n > 5 then None else n
                        orNine(p)
                    }"""));
        assertEquals(3L, answerOf("""
                {
                        let p: Option<Int> = match small(n) with
                            | Some v -> v + 1
                            | None -> None
                        orNine(p)
                    }"""));
    }

    @Test
    void someTakesOneValue() {
        for (String some : new String[] {"Some()", "Some(1, 2)"}) {
            CompileException e = err(HEAD + """
                    behavior bill : (a: Amount) -> Int
                    let bill (a) =
                    """ + "    Option.withDefault(7, " + some + ")\n");
            assertTrue(e.getMessage().contains("Some"), some + " :: " + e.getMessage());
        }
    }

    // --- the boundary of a behavior -------------------------------------------------------------

    @Test
    void aBehaviorMayNotOutputAnOptional() {
        CompileException e = err(HEAD + """
                behavior bill : (a: Amount) -> Option<Int>
                let bill (a) = List.get(0, [ 1 ])
                """);
        assertRefusedForAnOptional(e);
        assertTrue(e.diagnostics().stream().flatMap(d -> d.notes().stream())
                        .anyMatch(n -> n.said() instanceof AModelTypeOwnsTheAbsence),
                "the message points at the domain sum: " + e.getMessage());
    }

    @Test
    void aBehaviorMayNotTakeAnOptional() {
        // A parameter is a boundary, and the model's own vocabulary is what crosses it.
        CompileException e = err(HEAD + """
                behavior bill : (o: Option<Int>) -> Receipt
                    constructs Receipt, Amount
                let bill (o) = Receipt { total = Amount(Option.withDefault(0, o)) }
                """);
        assertEquals(List.of("o"), parametersRefusedForAnOptional(e), e.getMessage());
    }

    @Test
    void anOptionalInsideAnOutputIsRefusedToo() {
        // The optional is not the output; it is what the output carries. The rule is asked of the
        // boundary's shape, so a collection is descended.
        CompileException e = err(HEAD + """
                behavior bill : (a: Amount) -> List<Option<Int>>
                let bill (a) = [ List.get(0, [ 1 ]) ]
                """);
        assertRefusedForAnOptional(e);
    }

    @Test
    void anOptionalUnderAMapValueIsRefused() {
        CompileException e = err(HEAD + """
                behavior bill : (a: Amount) -> Map<String, Option<Int>>
                let bill (a) = Map.singleton("k", List.get(0, [ 1 ]))
                """);
        assertRefusedForAnOptional(e);
    }

    @Test
    void anOptionalAsASetElementIsRefused() {
        CompileException e = err(HEAD + """
                behavior bill : (a: Amount) -> Set<Option<Int>>
                let bill (a) = Set.singleton(List.get(0, [ 1 ]))
                """);
        assertRefusedForAnOptional(e);
    }

    @Test
    void anOptionalAsAMapKeyIsRefusedAsAKeyThatCannotBeWritten() {
        // A key position asks first whether what stands there can be written as a boundary key, and
        // the answer about an optional is no. Reported the other way round, the advice would be to
        // write `Int` — which earns the key rule immediately, because the optional was never the
        // reason there.
        CompileException e = err(HEAD + """
                behavior bill : (m: Map<Option<Int>, String>) -> Receipt
                    constructs Receipt, Amount
                let bill (m) = Receipt { total = Amount(Map.size(m)) }
                """);
        assertTrue(e.getMessage().contains("keyed by"), e.getMessage());
        assertTrue(e.getMessage().contains("E1314"), e.getMessage());
    }

    @Test
    void anOptionalInsideAnInputIsRefusedToo() {
        CompileException e = err(HEAD + """
                behavior bill : (os: List<Option<Int>>) -> Receipt
                    constructs Receipt, Amount
                let bill (os) = Receipt { total = Amount(List.length(os)) }
                """);
        assertEquals(List.of("os"), parametersRefusedForAnOptional(e), e.getMessage());
    }

    @Test
    void aCompositionIsNoLongerBlamedForAnOptionalOutput() {
        // Before, the pair was reported as unable to compose (E1701), which is accurate and unhelpful:
        // what the author wrote is an output the language refuses.
        CompileException e = err(HEAD + """
                behavior first : (a: Amount) -> Option<Int>
                let first (a) = List.get(0, [ 1 ])
                behavior second : (n: Int) -> Receipt
                    constructs Receipt, Amount
                let second (n) = Receipt { total = Amount(n) }
                behavior both = first >-> second
                """);
        assertRefusedForAnOptional(e);
    }

    @Test
    void aBehaviorMayStillOutputADataWithAnOptionalField() {
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                data Note = { text: String? }
                behavior write : (a: Amount) -> Note
                    constructs Note
                let write (a) = Note { text = None }
                """));
    }

    @Test
    void aBehaviorMayStillTakeADataWithAnOptionalField() {
        // The walk stops at a nominal data: absence a data owns is written on its field, and that
        // data's own decoder is what reads it. Both sides of the boundary read the same way.
        assertDoesNotThrow(() -> Compiler.compile(HEAD + """
                data Note = { text: String? }
                behavior read : (n: Note) -> Receipt
                    constructs Receipt, Amount
                let read (n) = Receipt { total = Amount(1) }
                """));
    }
}
