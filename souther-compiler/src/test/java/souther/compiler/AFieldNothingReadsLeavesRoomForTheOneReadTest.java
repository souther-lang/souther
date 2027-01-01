package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An element is found for what a statement asks of one field of it, whatever the fields beside that
 * one may hold: how many values those have is no reason to leave out a value of the one read.
 *
 * <p>Each element here has more values than are listed, and the field read stands where a listing
 * that took the others' values for differences would stop before reaching its second one.
 */
class AFieldNothingReadsLeavesRoomForTheOneReadTest {

    private static void everyRuleIsTaken(String element, String statement) {
        everyRuleIsTakenOf("Set", element, "Set.size(Set.filter(x -> " + statement + ", xs)) == 1");
    }

    private static void everyRuleIsTakenOf(String container, String element, String condition) {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.notShownIn("""
                module probe

                data Red
                data Green
                data Blue
                data Color = Red | Green | Blue
                %s

                behavior f : (xs: %s<Item>) -> Bool
                let f (xs) = if %s then true else false
                """.formatted(element, container, condition), "probe", TestDay.DATE), condition);
    }

    @Test
    void besideTruths() {
        everyRuleIsTaken("""
                data Inner = { active: Bool, b0: Bool, b1: Bool, b2: Bool, b3: Bool }
                data Item = { a0: Bool, a1: Bool, a2: Bool, a3: Bool, details: Inner }
                """, "x.details.active");
    }

    @Test
    void besideCasesAndOptionals() {
        everyRuleIsTaken("""
                data Inner = { active: Bool, c: Color, o: Bool?, p: Bool? }
                data Item = { d: Color, e: Color, q: Bool?, details: Inner }
                """, "x.details.active");
    }

    /** What is asked is whether the optional is there, and nothing of what it holds. */
    @Test
    void insideAnOptionalAskedOnlyWhetherItIsThere() {
        everyRuleIsTaken("""
                data Inner = { b0: Bool, b1: Bool, b2: Bool, b3: Bool }
                data Outer = { active: Bool, c0: Bool, c1: Bool, c2: Bool, c3: Bool }
                data Item = { inner: Inner?, outer: Outer }
                """, "x.outer.active && (match x.inner with | Some i -> true | None -> false)");
    }

    /** A rule of the record tells their values apart, and no longer once it has been asked. */
    @Test
    void besideFieldsARuleOfTheirRecordReads() {
        everyRuleIsTaken("""
                data Inner = { active: Bool, b0: Bool, b1: Bool, b2: Bool, b3: Bool, b4: Bool }
                    invariant b0 || b1 || b2 || b3 || b4
                data Item = { a0: Bool, a1: Bool, a2: Bool, a3: Bool, details: Inner }
                """, "x.details.active");
    }

    /** The values of the number differ in what is taken of it, which is what is read. */
    @Test
    void besideTruthsWhereWhatIsTakenOfANumberIsRead() {
        everyRuleIsTaken("""
                data Inner = { n: Int, b0: Bool, b1: Bool, b2: Bool, b3: Bool }
                data Item = { a0: Bool, a1: Bool, a2: Bool, a3: Bool, details: Inner }
                """, "Int.floorMod(x.details.n, 3) == 1");
    }

    /** The values listed first are refused by a rule between two fields, which says nothing of the
     *  others those fields hold: the total is come to by some of them. */
    @Test
    void besideATotalOfAFieldARuleHoldsAgainstAnother() {
        everyRuleIsTakenOf("List", """
                data Item = { on: Bool, n: Int, m: Int }
                    invariant n > m
                """, "List.sum(List.map(x -> x.m, xs)) > 12"
                + " && List.length(List.filter(x -> x.on, xs)) == 1");
    }
}
