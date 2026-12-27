package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A fixture supplies a value of the type the position is written under, and says so itself.
 *
 * <p>What holds a row to the position's name is the one elaboration every definition goes through:
 * a row's operand is compiled as this module's code, against the type its position requires, so
 * another name over the same base, and no name at all, are refused the way they are refused in any
 * body — by the language's own type rules, at the position that mismatches. No decoder stands
 * between a row and the value it states, so there is nothing left that could supply a name the row
 * did not write.
 *
 * <p>Both ways round. A nominal position takes one of the names it holds; a primitive or a
 * collection takes a value under no name, since an `AmountN` is one wherever it is written and its
 * representation reading as an `Int` does not make it one.
 *
 * <p>Held at every position a value stands at rather than at the outermost one: a field of a record,
 * an element of a list, an argument of a helper, the value under a newtype and every position inside
 * what a helper answered with are each a position of their own.
 *
 * <p>An expected value is not held to any of it. A row may state what the behavior does not answer
 * with, and reporting that disagreement is what the row is for, so what a row expects is compared
 * rather than admitted.
 *
 * <p>What a spread supplies is not a value of the position: {@code Filed { ...d, filedOn = on }}
 * copies a {@code Document}'s fields, and holding {@code d} to being a {@code Filed} would refuse
 * the language's own way of writing one. So the frame a spread opens states no value of its own,
 * while every frame under it states one as any other does.
 *
 * <p>Every row that is admitted stands in one model. A row that is refused is the only one its model
 * reports, so each of those is a model of its own and declares no more than such a row names.
 */
class ADecoderMayNotSupplyANameAFixtureDidNotWriteTest {

    private static final String BASE = """
            module demo

            data Ok

            data AmountN = Int
            data AmountNN = AmountN
            data OtherAmountN = Int

            data A = { id: Int }
            data B = { id: Int }
            data S = A | B

            data Approved = { id: Int }
            data Rejected = { why: String }
            data Decision = Approved | Rejected
            data DecisionN = Decision

            data Order = { amount: AmountN }
            data Held = { amount: AmountN? }
            data IntList = List<Int>
            data Document = { amount: AmountN }
            data Filed = { amount: AmountN, filedOn: Date }

            behavior takesInt : (n: Int) -> Ok
            let takesInt (n) = Ok

            behavior takesAmount : (a: AmountN) -> Ok
            let takesAmount (a) = Ok

            behavior takesNested : (a: AmountNN) -> Ok
            let takesNested (a) = Ok

            behavior takesOrder : (o: Order) -> Ok
            let takesOrder (o) = Ok

            behavior takesMany : (a: List<AmountN>) -> Ok
            let takesMany (a) = Ok

            behavior takesIntList : (l: List<Int>) -> Ok
            let takesIntList (l) = Ok

            behavior takesSet : (s: Set<AmountN>) -> Ok
            let takesSet (s) = Ok

            behavior takesMap : (m: Map<String, AmountN>) -> Ok
            let takesMap (m) = Ok

            behavior takesHeld : (h: Held) -> Ok
            let takesHeld (h) = Ok

            behavior takesA : (a: A) -> Ok
            let takesA (a) = Ok

            behavior takesS : (s: S) -> Ok
            let takesS (s) = Ok

            behavior takesFiled : (f: Filed) -> Ok
            let takesFiled (f) = Ok

            behavior echo : (d: DecisionN) -> DecisionN
            let echo (d) = d

            let wrapped (n: Int): AmountN = AmountN(n)
            let bare (n: Int): Int = n
            let otherWrapped (n: Int): OtherAmountN = OtherAmountN(n)
            let inferredWrapped (n: Int) = AmountN(n)
            let inferredBare (n: Int) = n
            let identity (a: AmountN): AmountN = a
            let ints (n: Int): List<Int> = [n]
            let intSet (n: Int): Set<Int> = Set.fromList([n])
            let intMap (n: Int): Map<String, Int> = Map.fromList([("a", n)])
            let pickAmount (o: Held) = o.amount

            let doc: Document = Document { amount = AmountN(1) }
            let viaDoc: Document = doc
            let docOf (n: Int): Document = Document { amount = AmountN(n) }
            let builtDoc: Document = docOf(1)

            let full: Held = Held { amount = AmountN(1) }
            let empty: Held = Held { amount = None }

            """;

    /** Every row states a value of its position, and every one of them runs. */
    @Test
    void aRowThatSaysItsPositionsNameIsAdmitted() {
        assertDoesNotThrow(() -> Compiler.compile(BASE + """
                example takesInt
                    | "a primitive asks for no name" : (1) -> Ok

                example takesAmount
                    | "a newtype under its own name" : (AmountN(1)) -> Ok
                    | "a helper answering with the name" : (wrapped(1)) -> Ok
                    | "one that does not declare it" : (inferredWrapped(1)) -> Ok
                    | "an argument under its name" : (identity(AmountN(1))) -> Ok

                example takesNested
                    | "every layer" : (AmountNN(AmountN(1))) -> Ok

                example takesOrder
                    | "a field" : (Order { amount = AmountN(1) }) -> Ok

                example takesMany
                    | "an element" : ([AmountN(1), AmountN(2)]) -> Ok

                example takesA
                    | "a record" : (A { id = 1 }) -> Ok

                example takesS
                    | "one case of a sum" : (A { id = 1 }) -> Ok
                    | "and the other" : (B { id = 2 }) -> Ok

                example echo
                    | "a newtype over a sum, and what ran on it"
                        : (DecisionN(Approved { id = 1 })) -> DecisionN(Approved { id = 1 })

                example takesHeld
                    | "what an optional holds" : (Held { amount = AmountN(1) }) -> Ok
                    | "the same, written out" : (Held { amount = Some(AmountN(1)) }) -> Ok
                    | "absence" : (Held { amount = None }) -> Ok
                    | "an optional read" : (Held { amount = pickAmount(full) }) -> Ok
                    | "an absence read" : (Held { amount = pickAmount(empty) }) -> Ok

                example takesFiled
                    | "a spread" : (Filed { ...doc, filedOn = Date("2026-01-01") }) -> Ok
                    | "through a name" : (Filed { ...viaDoc, filedOn = Date("2026-01-01") }) -> Ok
                    | "of what was built" : (Filed { ...builtDoc, filedOn = Date("2026-01-01") }) -> Ok
                """));
    }

    /** A row that does not: the type its position requires, what is written there, the code the
     *  language answers with at that position in any body, and the names the sentence gives. */
    private record Refused(String position, String operand, String code, String... names) {}

    /** One of each kind of position, and at a kind that has more than one way to miss the name, one
     *  of each way. */
    private static final List<Refused> REFUSED = List.of(
            // no name over it, another name over the same base, a layer left off
            new Refused("AmountN", "1", "E1812", "AmountN", "Int"),
            new Refused("AmountN", "OtherAmountN(1)", "E1812", "AmountN", "OtherAmountN"),
            new Refused("AmountNN", "AmountN(1)", "E1812", "AmountNN", "AmountN"),
            // a name where the position wears none
            new Refused("Int", "AmountN(1)", "E1812", "Int", "AmountN"),
            // what a helper answered with, and every position inside it
            new Refused("AmountN", "bare(1)", "E1812", "AmountN", "Int"),
            new Refused("List<AmountN>", "[bare(1)]", "E1812", "List<AmountN>", "List<Int>"),
            // a field, beside a spread too, an element, an argument, and under a newtype
            new Refused("Order", "Order { amount = 1 }", "E1317", "AmountN", "Int"),
            new Refused("Order", "Order { ...order, amount = 1 }", "E1317", "AmountN", "Int"),
            new Refused("List<AmountN>", "[AmountN(1), 2]", "E1318", "AmountN"),
            new Refused("AmountN", "identity(1)", "E1317", "AmountN", "Int"),
            new Refused("AmountN", "AmountN(OtherAmountN(1))", "E1317", "Int", "OtherAmountN"),
            // a record of the same shape
            new Refused("Order", "Same { amount = AmountN(1) }", "E1812", "Order", "Same"),
            // under an optional, wrapped by the field or written, and an optional where none is taken
            new Refused("Held", "Held { amount = 1 }", "E1317", "AmountN"),
            new Refused("Held", "Held { amount = Some(1) }", "E1317", "AmountN"),
            new Refused("AmountN", "None", "E1812", "AmountN"));

    @Test
    void aRowThatDoesNotIsRefusedByTheRuleOfThatPosition() {
        assertAll(REFUSED.stream().map(each -> () -> {
            CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                    module demo
                    data AmountN = Int
                    data AmountNN = AmountN
                    data OtherAmountN = Int
                    data Order = { amount: AmountN }
                    data Same = { amount: AmountN }
                    data Held = { amount: AmountN? }
                    let bare (n: Int) = n
                    let identity (a: AmountN) = a
                    let order = Order { amount = AmountN(1) }
                    behavior takes : (x: %s) -> Int
                    let takes (x) = 1
                    example takes
                        | (%s) -> 1
                    """.formatted(each.position(), each.operand())), each.operand());
            assertEquals(List.of(each.code()),
                    e.diagnostics().stream().map(Diagnostic::code).toList(), each.operand());
            for (String name : each.names()) {
                assertTrue(e.getMessage().contains(name),
                        "`" + name + "` is said: " + e.getMessage());
            }
        }));
    }

    /**
     * Where the rule stops. A row may state what the behavior does not answer with, and reporting
     * that disagreement is what the row is for, so an expected value is built and compared rather
     * than held to its position — a number expected where an {@code AmountN} comes out is a mismatch
     * the row reports and not a fixture that could not be built.
     */
    @Test
    void anExpectedValueIsComparedAndNotAdmitted() {
        List<Diagnostic> told = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo

                data AmountN = Int

                behavior amountOf : (n: Int) -> AmountN
                    constructs AmountN
                let amountOf (n) = AmountN(n)

                let bare (n: Int): Int = n

                example amountOf
                    | "under its name" : (1) -> AmountN(1)
                    | "with none" : (1) -> 1
                    | "a helper's" : (1) -> bare(1)
                """)).diagnostics();
        assertEquals(List.of("E1905", "E1905"), told.stream().map(Diagnostic::code).toList());
    }
}
