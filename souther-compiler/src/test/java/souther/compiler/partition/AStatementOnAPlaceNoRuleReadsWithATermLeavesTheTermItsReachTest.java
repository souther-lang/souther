package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.UnreadBesideItsStops;
import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.report.AdequacyReport;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a way states of one place of a record says something of another place of it only where a
 * rule of the declarations reads the two together. A guard on {@code a.days} leaves
 * {@code a.amount} the values it took before, though a rule reads {@code amount} alone.
 */
class AStatementOnAPlaceNoRuleReadsWithATermLeavesTheTermItsReachTest {

    private static final String PAY = """
            data Pay = { days: Int, amount: Int }
                invariant amount >= 0
            """;

    private static final String PREAMBLE = """
            module demo

            %s
            data Ok
            data No

            behavior f : (a: Pay, b: Pay, c: Pay) -> Ok | No
            let f (a, b, c) = {
                %s
                Ok
            }
            """;

    /** The grade of a total is the last row whose lower bound the total reaches. */
    private static final String GRADES = """
            data Row = { grade: Int, lowerBound: Int }
            let table: List<Row> = [ Row { grade = 1, lowerBound = 0 },
                                     Row { grade = 2, lowerBound = 100 } ]
            let gradeRowFor (m: Int): Row =
                List.fold((acc, r) -> if r.lowerBound <= m then r else acc,
                          Row { grade = 0, lowerBound = 0 }, table)
            """;

    private static final String KEPT = keptOf("a, b, c");

    private static String keptOf(String months) {
        return "List.filter(r -> r.days >= 17, [" + months + "])";
    }

    /** The places the report says nothing is read of, beside a stop nothing tells
     *  ({@link UnreadBesideItsStops}): an amount has no greatest value, and a total of three may
     *  pass its type. */
    private static List<String> unread(String data, String body) {
        Compilation compilation = Compilation.ofSource(PREAMBLE.formatted(data, body), "Main");
        compilation.measure(Adequacy.Asked.reportOnly(Adequacy.Level.WITNESS));
        ACompiledModel.compiles(compilation);
        return AdequacyReport.of(compilation)
                .humanInEnglish(SourceRendering.namedByIdentity(compilation.texts())).lines()
                .filter(line -> line.contains("not read:")
                        && !line.contains(UnreadBesideItsStops.STOPS_NOT_ALL_TOLD))
                .map(line -> line.replaceAll(".*about `([^`]*)`.*", "$1"))
                .toList();
    }

    /** A guard on the days of one record and a sum of the amounts of two: a rule reads the amount
     *  alone, so the days say nothing of it. */
    @Test
    void aGuardOnAnotherPlaceOfARecordLeavesTheSumAsItWas() {
        assertEquals(List.of(),
                unread(PAY, "guard a.days >= 17 && a.amount + b.amount >= 100 else No"));
    }

    /** The control: the same guard on the days of another record. */
    @Test
    void aGuardOnAnotherRecordLeavesTheSumAsItWas() {
        assertEquals(List.of(),
                unread(PAY, "guard c.days >= 17 && a.amount + b.amount >= 100 else No"));
    }

    /** Which months are kept is stated of each month's days, and the total is of their amounts. */
    @Test
    void aTotalOverTheMonthsKeptIsRead() {
        assertEquals(List.of(), unread(PAY, "let p = " + KEPT
                + "\n    guard List.sum(List.map(r -> r.amount, p)) >= 100 else No"));
    }

    /** The shape of a grade looked up for the average of the months kept, of two months and two
     *  grades: an average of one month or of both, on either side of a bound that is not nought. */
    @Test
    void anAverageOverTheMonthsKeptHeldAgainstATableIsRead() {
        List<String> unread = unread(PAY + GRADES, "let p = " + keptOf("a, b") + """

                guard List.length(p) >= 1 else No
                guard gradeRowFor(Rational.toInt(DOWN, List.sum(List.map(r -> r.amount, p))
                                                       / List.length(p))).grade >= 2 else No""");
        // An amount has no greatest value, so the total of two under the quotient may pass its
        // type, and an amount is not shown to reach every value; which months are kept is read.
        assertTrue(unread.stream().allMatch(place -> place.endsWith(".amount")),
                unread.toString());
    }

    /** Each term takes its own amount only where its own days allow. */
    @Test
    void aTermTakenOnlyWhereItsOwnDaysAllowAreRead() {
        assertEquals(List.of(), unread(PAY, """
                guard (if a.days >= 17 then a.amount else 0)
                    + (if b.days >= 17 then b.amount else 0) >= 100 else No"""));
    }

    /** A rule that holds the amount to the days moves it with them, and the guard on the days
     *  says something of it again: what it did not show before it still does not. */
    @Test
    void aRuleHoldingTheAmountToTheDaysKeepsTheGuardOnThem() {
        List<String> unread = unread("""
                data Pay = { days: Int, amount: Int }
                    invariant amount >= 0
                    invariant amount >= days
                """, "guard a.days >= 17 && a.amount + b.amount >= 100 else No");
        assertTrue(unread.contains("b.amount"), unread.toString());
    }

    /** The rule need not read the two together itself: it holds the amount to a third place that
     *  another holds to the days. */
    @Test
    void aRuleThroughAThirdPlaceKeepsTheGuardOnTheDays() {
        List<String> unread = unread("""
                data Pay = { days: Int, extra: Int, amount: Int }
                    invariant amount >= extra
                    invariant extra >= days
                """, "guard a.days >= 17 && a.amount + b.amount >= 100 else No");
        assertTrue(unread.contains("b.amount"), unread.toString());
    }
}
