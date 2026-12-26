package souther.compiler;

import souther.compiler.diag.SourceLayouts;
import souther.compiler.diag.SourceRendering;
import org.junit.jupiter.api.Test;

import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.report.AdequacyReport;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A rule holding a part of the date at a position, or its remainder by a written divisor, at a value
 * is read into the values the position may hold — and is said to be read only where it was.
 *
 * <p>Two halves of one reading, and each without the other is wrong. Said to be read with the
 * values left as they were, a border asks for a row at the fifteenth of a month nobody can write a
 * value of the position at; with the values held and the rule left unaccounted, a reader is sent to
 * a clause that was carried out. So each rule here is asked both: whether it stands, and what the
 * border made of the dates or numbers it does not leave.
 *
 * <p>Only what the values hold exactly. A remainder is held as the one class it leaves, so a rule
 * leaving it several numbers is not; a choice between two days is composed as the range they span,
 * which holds the days between, so it is not either. Both stand as they did.
 */
class ARuleOnAPartOfADateOrARemainderIsReadIntoTheValuesItLeavesTest {

    /** One module with a behavior for each rule, so that it is compiled and measured once. */
    private static final String REPORT = reportOf("""
            module probe.p

            data FirstOfAMonth = Date
                invariant 1 == Date.day(value)

            data LeapDay = Date
                invariant Date.day(value) == 29 && Date.month(value) == 2

            data Thousands = Int
                invariant Int.floorMod(value, 1000) == 0

            data ThousandsMoved = Int
                invariant Int.floorMod(value - 1000, 1000) == 0

            data Sundays = { aSunday: Date }
                invariant Int.floorMod(Date.daysBetween(Date("2026-01-04"), aSunday), 7) == 0

            data SeveralRemainders = Int
                invariant Int.floorMod(value, 7) >= 3

            data EitherDay = Date
                invariant Date.day(value) == 1 || Date.day(value) == 15

            behavior onTheFirst : (v: FirstOfAMonth) -> Bool
            let onTheFirst (v) = v.value > Date("2024-05-15")
            example onTheFirst
                | "after" : (FirstOfAMonth(Date("2024-08-01"))) -> true
                | "before" : (FirstOfAMonth(Date("2024-01-01"))) -> false

            behavior onALeapDay : (v: LeapDay) -> Bool
            let onALeapDay (v) = v.value > Date("2025-01-01")
            example onALeapDay
                | "after" : (LeapDay(Date("2032-02-29"))) -> true
                | "before" : (LeapDay(Date("2020-02-29"))) -> false

            behavior onThousands : (v: Thousands) -> Bool
            let onThousands (v) = v.value > -5500
            example onThousands
                | "after" : (Thousands(0)) -> true
                | "before" : (Thousands(-9000)) -> false

            behavior onThousandsMoved : (v: ThousandsMoved) -> Int
            let onThousandsMoved (v) = v.value
            example onThousandsMoved
                | "nothing" : (ThousandsMoved(0)) -> 0
                | "a thousand" : (ThousandsMoved(1000)) -> 1000

            behavior onSundays : (v: Sundays) -> Bool
            let onSundays (v) = v.aSunday > Date("2026-01-07")
            example onSundays
                | "after" : (Sundays { aSunday = Date("2026-01-11") }) -> true
                | "before" : (Sundays { aSunday = Date("2026-01-04") }) -> false

            behavior onSeveral : (v: SeveralRemainders) -> Bool
            let onSeveral (v) = v.value > 10
            example onSeveral
                | "after" : (SeveralRemainders(12)) -> true
                | "before" : (SeveralRemainders(3)) -> false

            behavior onEither : (v: EitherDay) -> Bool
            let onEither (v) = v.value > Date("2024-05-10")
            example onEither
                | "after" : (EitherDay(Date("2024-06-01"))) -> true
                | "before" : (EitherDay(Date("2024-01-01"))) -> false
            """);

    private static String reportOf(String source) {
        Compilation compilation = Compilation.ofSource(source, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);
        return AdequacyReport.of(compilation)
                .humanInEnglish(SourceRendering.namedByIdentity(SourceLayouts.NONE));
    }

    /** What the report says of {@code behavior}: the lines set further in below its own. */
    private static List<String> saidOf(String behavior) {
        List<String> said = REPORT.lines()
                .dropWhile(line -> !line.startsWith("  " + behavior + " "))
                .skip(1).takeWhile(line -> line.startsWith("    "))
                .map(String::strip).toList();
        assertFalse(said.isEmpty(), () -> behavior + " is not in\n" + REPORT);
        return said;
    }

    private static List<String> standing(String behavior) {
        return saidOf(behavior).stream().filter(line -> line.contains("not accounted for"))
                .toList();
    }

    /** The rule is accounted for, the points {@code excluded} are owed no row, and the rows that
     *  are written cover the rest. */
    private static void readWhole(String behavior, List<String> excluded) {
        List<String> said = saidOf(behavior);
        assertEquals(List.of(), said.stream().filter(line -> line.startsWith("!")
                || line.startsWith("?") || line.contains("not accounted for")).toList(), REPORT);
        assertEquals(excluded, said.stream()
                .filter(line -> line.contains("excluded — no value can stand there")).toList(),
                REPORT);
    }

    private static List<String> bothPointsAt(String line) {
        return List.of("· no ON point is owed at " + line
                        + " (comparison@null): excluded — no value can stand there",
                "· no OFF point is owed at " + line
                        + " (comparison@null): excluded — no value can stand there");
    }

    /** The two points beside a line drawn on the fifteenth are dates no first of a month is. */
    @Test
    void theFirstOfEachMonthIsReadAndTheDatesBetweenAreNoPointsOfTheBorder() {
        readWhole("onTheFirst", bothPointsAt("v = 2024-05-15"));
    }

    /** The twenty-ninth of February, which only some years have: what is excluded is read off the
     *  calendar. */
    @Test
    void daysOnlySomeYearsHaveAreReadOffTheCalendar() {
        readWhole("onALeapDay", bothPointsAt("v = 2025-01-01"));
    }

    /** Whole thousands below nought: the remainder is a floor remainder, so minus five thousand is
     *  one of them and minus five thousand five hundred and the number past it are not. */
    @Test
    void wholeThousandsAreReadBelowNought() {
        readWhole("onThousands", bothPointsAt("v = -5500"));
    }

    /** A remainder of the value moved is read as the remainder of the value is: where the body
     *  draws no line, and where it draws one on a date held to Sundays by the days since one. */
    @Test
    void aRemainderOfTheValueMovedIsReadIntoTheValuesItLeaves() {
        readWhole("onThousandsMoved", List.of());
        readWhole("onSundays", bothPointsAt("v.aSunday = 2026-01-07"));
    }

    /**
     * A remainder left several numbers, and a choice between two days, stand as they did, in the
     * words they were told.
     *
     * <p>The control on the ones above. Each is read by the same reading of the numbers an
     * operation answers, and what it leaves the values is more than one class or a range holding
     * days neither branch names — taken in, it would be a rule nobody carried out said to be read.
     */
    @Test
    void whatTheValuesDoNotHoldExactlyStandsAsItDid() {
        assertEquals(List.of(
                        "· not accounted for: invariant SeveralRemainders #1 — which values may"
                                + " stand at v: it is about a value made from this one, and what it"
                                + " says about the values here is not worked out",
                        "· not accounted for: invariant SeveralRemainders #1 — whether the values"
                                + " stop on v: it is about a value made from this one, and what it"
                                + " says about the values here is not worked out"),
                standing("onSeveral"));
        assertEquals(List.of(
                        "· not accounted for: invariant EitherDay #1 — which values may stand at v:"
                                + " written in a form this compiler does not read"),
                standing("onEither"));
    }
}
