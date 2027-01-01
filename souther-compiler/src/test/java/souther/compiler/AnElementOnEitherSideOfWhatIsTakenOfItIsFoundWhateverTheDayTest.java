package souther.compiler;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A statement over a number taken of an element has an element found on each side of it, whatever
 * day the rows are written on.
 *
 * <p>The day decides which of the elements on a side is offered. An element that is on a side only
 * because the day is there is one no row has on the other days, so each statement here is asked on a
 * day that stands on one side of it only.
 */
class AnElementOnEitherSideOfWhatIsTakenOfItIsFoundWhateverTheDayTest {

    private static final LocalDate IN_JANUARY = LocalDate.of(2027, 1, 1);

    private static void everyRuleIsTaken(LocalDate day, String inputs, String names,
                                         String condition) {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.notShownIn("""
                module probe

                data Rates = { since: Date }
                data Deal = { on: Date, n: Int }

                behavior f : (%s) -> Bool
                let f (%s) = if %s then true else false
                """.formatted(inputs, names, condition), "probe", day), condition + " on " + day);
    }

    /** How many elements meet {@code statement}. */
    private static String counted(String statement) {
        return "List.length(List.filter(x -> " + statement + ", xs))";
    }

    @Test
    void theMonthOfEveryElement() {
        for (LocalDate day : List.of(IN_JANUARY, LocalDate.of(2027, 6, 15),
                LocalDate.of(2028, 2, 29), LocalDate.of(2026, 12, 31))) {
            for (int month : List.of(1, 12)) {
                everyRuleIsTaken(day, "xs: List<Date>", "xs",
                        counted("Date.month(x) == " + month) + " == List.length(xs)");
            }
        }
    }

    @Test
    void theYearOfEveryElementAgainstTheYearOfAnotherInput() {
        everyRuleIsTaken(TestDay.DATE, "xs: List<Date>, rates: Rates", "xs, rates",
                counted("Date.year(x) == Date.year(rates.since)") + " == List.length(xs)");
    }

    /** The element's own place and the number taken of it are met by one date. */
    @Test
    void theMonthOfAnElementBeforeADate() {
        everyRuleIsTaken(IN_JANUARY, "xs: List<Date>", "xs",
                counted("x < Date(\"2020-03-01\") && Date.month(x) == 6") + " == 1");
    }

    /** As many different dates as the statement counts stand in one month. */
    @Test
    void severalDifferentElementsOfOneMonth() {
        everyRuleIsTaken(IN_JANUARY, "xs: Set<Date>", "xs",
                "Set.size(Set.filter(x -> Date.month(x) == 6, xs)) == 2");
    }

    /** A date is a field of the elements, and the other field has more values than are paired with
     *  every date. */
    @Test
    void theMonthOfAFieldOfDifferentElements() {
        everyRuleIsTaken(IN_JANUARY, "xs: Set<Deal>", "xs",
                "Set.size(Set.filter(x -> Date.month(x.on) == 3, xs)) == 1");
    }

    /** Each date is one choice of a part for each of three numbers, among all the choices of the
     *  parts both statements turn at. */
    @Test
    void severalElementsEachAtItsOwnYearMonthAndDay() {
        everyRuleIsTaken(IN_JANUARY, "xs: List<Date>", "xs",
                "List.any(x -> Date.year(x) == 2026 && Date.month(x) == 3 && Date.day(x) == 1, xs)"
                        + " && List.any(x -> Date.year(x) == 2027 && Date.month(x) == 6"
                        + " && Date.day(x) == 10, xs)");
    }

    /** Neither number has a place of its own the statement turns at; each turns where the other
     *  stands, whichever of them is read first. */
    @Test
    void twoNumbersOfOneElementAgainstEachOther() {
        everyRuleIsTaken(IN_JANUARY, "xs: List<Date>", "xs",
                counted("Date.month(x) == Date.day(x)") + " < List.length(xs)");
        everyRuleIsTaken(IN_JANUARY, "xs: List<Date>", "xs",
                counted("Date.month(x) == 31 - Date.day(x)") + " == 2");
    }

    /** The same of a value with no day to it: a remainder of nought is where nought stands. */
    @Test
    void theRemainderOfEveryElement() {
        everyRuleIsTaken(TestDay.DATE, "xs: List<Int>", "xs",
                counted("Int.floorMod(x, 3) == 0") + " < List.length(xs)");
    }
}
