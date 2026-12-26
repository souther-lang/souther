package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.check.CoverageObligation;
import souther.compiler.check.RuleRef;
import souther.compiler.inputs.BlockReason;
import souther.compiler.inputs.RuleWithoutALine;
import souther.compiler.partition.NotOwedReason;
import souther.compiler.partition.PointRole;
import souther.compiler.query.Adequacy;
import souther.compiler.query.BorderAssessment;
import souther.compiler.query.ItemAssessment;
import souther.compiler.report.AdequacyReport;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    private static final AdequacyReport.ModuleReport MEASURED = measured("""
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

            data WorkedOutNearNought = Int
                invariant Int.floorMod(value * 1000000000000000000, 7) == 0

            data HoledNearNought = Int
                invariant value * 1000000000000000000 /= 5 && value <= 500

            data HoldingOne = { held: WorkedOutNearNought }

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

            behavior onWorkedOutNearNought : (v: WorkedOutNearNought) -> Bool
            let onWorkedOutNearNought (v) = v.value > 7
            example onWorkedOutNearNought
                | "seven" : (WorkedOutNearNought(7)) -> false
                | "nought" : (WorkedOutNearNought(0)) -> false

            behavior onHoldingOne : (v: HoldingOne) -> Bool
            let onHoldingOne (v) = v.held.value > 7
            example onHoldingOne
                | "seven" : (HoldingOne { held = WorkedOutNearNought(7) }) -> false
                | "nought" : (HoldingOne { held = WorkedOutNearNought(0) }) -> false

            behavior onHoledNearNought : (v: HoledNearNought) -> Bool
            let onHoledNearNought (v) = v.value > 9
            example onHoledNearNought
                | "nine" : (HoledNearNought(9)) -> false
                | "nought" : (HoledNearNought(0)) -> false

            behavior onEither : (v: EitherDay) -> Bool
            let onEither (v) = v.value > Date("2024-05-10")
            example onEither
                | "after" : (EitherDay(Date("2024-06-01"))) -> true
                | "before" : (EitherDay(Date("2024-01-01"))) -> false

            data ThreeByTwoRules = Int
                invariant Int.floorMod(value, 7) >= 3
                invariant Int.floorMod(value + 7, 7) <= 3

            behavior onThreeByTwoRules : (v: ThreeByTwoRules) -> Bool
            let onThreeByTwoRules (v) = v.value > 12
            example onThreeByTwoRules
                | "after" : (ThreeByTwoRules(17)) -> true
                | "before" : (ThreeByTwoRules(3)) -> false

            data StoppedAtEachThird = Int
                invariant (Int.floorMod(value, 3) + 9223372036854775806)
                    - (Int.floorMod(value, 3) + 9223372036854775806) == 0

            behavior onStoppedAtEachThird : (v: StoppedAtEachThird) -> Bool
            let onStoppedAtEachThird (v) = v.value == 2
            example onStoppedAtEachThird
                | "below" : (StoppedAtEachThird(1)) -> false
                | "above" : (StoppedAtEachThird(3)) -> false

            data StoppedAtThree = Int
                invariant Int.floorMod(0, value - 3) == 0

            behavior onStoppedAtThree : (v: StoppedAtThree) -> Bool
            let onStoppedAtThree (v) = v.value > 3
            example onStoppedAtThree
                | "above" : (StoppedAtThree(4)) -> true
                | "below" : (StoppedAtThree(2)) -> false

            data CapOfThousands = { cap: Int, held: List<Thousands> }
                invariant List.sum(List.map(.value, held)) == cap

            behavior onTheCap : (v: CapOfThousands) -> Bool
            let onTheCap (v) = v.cap > 50
            example onTheCap
                | "below" : (CapOfThousands { cap = 0, held = [] }) -> false
                | "above" : (CapOfThousands { cap = 1000, held = [Thousands(1000)] }) -> true
            """);

    /** The two points at a line itself, one on each side of it. */
    private static final Set<PointRole> BOTH_AT_THE_LINE = Set.of(PointRole.ON, PointRole.OFF);

    private static AdequacyReport.ModuleReport measured(String source) {
        return AdequacyReport.of(ACompiledModel.compiles(
                ACompiledModel.measured(source, Adequacy.Asked.fullReport())))
                .modules().getFirst();
    }

    private static AdequacyReport.BehaviorReport behavior(String name) {
        return MEASURED.behaviors().stream().filter(each -> each.name().equals(name))
                .findFirst().orElseThrow();
    }

    /** One question a rule left standing: which measures it holds open, and what stopped the
     *  reading of it. */
    private record Standing(Set<CoverageObligation.Measure> open,
                            List<BlockReason.QuestionStandingReason> on) {}

    private static List<Standing> standing(String behavior) {
        return behavior(behavior).partition().unanswered().stream()
                .map(each -> new Standing(Arrays.stream(CoverageObligation.Measure.values())
                        .filter(each::holdsOpen).collect(Collectors.toSet()),
                        each.stopped().all())).toList();
    }

    /** The points of the lines the body of {@code behavior} draws that no value can stand at. */
    private static Set<PointRole> excludedAt(String behavior) {
        return behavior(behavior).lines().stream().flatMap(line -> line.points().stream())
                .filter(each -> each.item().equals(new ItemAssessment.NotOwed(
                        NotOwedReason.NO_VALUE_CAN_STAND_THERE)))
                .map(BorderAssessment.Point::role).collect(Collectors.toSet());
    }

    /** The rule is accounted for, the points {@code excluded} are owed no row, and the rows that
     *  are written cover the rest. A body drawing no line leaves a position undivided, which asks
     *  no row. */
    private static void readWhole(String behavior, Set<PointRole> excluded) {
        assertEquals(List.of(), standing(behavior));
        assertEquals(List.of(), behavior(behavior).findings().stream()
                .filter(each -> each.kind() != Adequacy.Kind.PARTITION_NOT_DERIVABLE).toList());
        assertEquals(excluded, excludedAt(behavior));
    }

    /** Whether {@code owners} holds the declaration {@code name}. */
    private static boolean isOf(List<Adequacy.DeclaredDebt.Owner> owners, String name) {
        return owners.stream().anyMatch(each -> each.declaration().name().equals(name));
    }

    /** The two points beside a line drawn on the fifteenth are dates no first of a month is. */
    @Test
    void theFirstOfEachMonthIsReadAndTheDatesBetweenAreNoPointsOfTheBorder() {
        readWhole("onTheFirst", BOTH_AT_THE_LINE);
    }

    /** The twenty-ninth of February, which only some years have: what is excluded is read off the
     *  calendar. */
    @Test
    void daysOnlySomeYearsHaveAreReadOffTheCalendar() {
        readWhole("onALeapDay", BOTH_AT_THE_LINE);
    }

    /** Whole thousands below nought: the remainder is a floor remainder, so minus five thousand is
     *  one of them and minus five thousand five hundred and the number past it are not. */
    @Test
    void wholeThousandsAreReadBelowNought() {
        readWhole("onThousands", BOTH_AT_THE_LINE);
    }

    /** A remainder of the value moved is read as the remainder of the value is: where the body
     *  draws no line, and where it draws one on a date held to Sundays by the days since one. */
    @Test
    void aRemainderOfTheValueMovedIsReadIntoTheValuesItLeaves() {
        readWhole("onThousandsMoved", Set.of());
        readWhole("onSundays", BOTH_AT_THE_LINE);
    }

    /** Two rules that together leave a remainder one value are read as the one that names it: which
     *  values the rules leave is of the rules together, and neither leaves a class alone. */
    @Test
    void twoRulesLeavingARemainderOneValueAreReadIntoItsClass() {
        readWhole("onThreeByTwoRules", BOTH_AT_THE_LINE);
    }

    /** Where a rule is worked out at two remainders of three, no range and no class says which
     *  values it leaves, and a row at one of the third is not owed on the strength of the range.
     *  Nor is one at a field held to the total of a container, whose elements come to thousands. */
    @Test
    void noRowIsOwedAtAValueNothingShowsIsLeft() {
        for (String behavior : List.of("onStoppedAtEachThird", "onTheCap")) {
            assertEquals(List.of(), behavior(behavior).of(Adequacy.Kind.BOUNDARY_UNMET), behavior);
        }
    }

    /**
     * A rule the program stops at working out past nine holds the values to those it is worked out
     * at, a remainder or not, and those of a value holding one: no row is owed past them. And the
     * nine is no line of the rule's, so none is owed at it either; the line the rule does draw, at
     * five hundred, is one no value gets to, and is said to be.
     */
    @Test
    void noRowIsOwedWhereTheRuleCannotBeWorkedOut() {
        for (String behavior
                : List.of("onWorkedOutNearNought", "onHoldingOne", "onHoledNearNought")) {
            assertEquals(List.of(), behavior(behavior).of(Adequacy.Kind.AXIS_CLASS_UNCOVERED));
            assertEquals(List.of(), behavior(behavior).of(Adequacy.Kind.BOUNDARY_UNMET));
        }
        assertTrue(MEASURED.owedByDeclarations().owed().lines().stream()
                .noneMatch(line -> isOf(line.owners(), "HoledNearNought")));
        assertEquals(List.of(new BlockReason.ComparisonCuttingOutsideDomain()),
                behavior("onHoledNearNought").partition().rulesWithoutALine().stream()
                        .filter(each -> each.rule() instanceof RuleRef.Invariant)
                        .map(RuleWithoutALine::why).toList());
    }

    /** One value between others at which the rule cannot be worked out is owed no row, as one a rule
     *  names is not: the line is drawn at three, and three is the value none stands at. */
    @Test
    void noRowIsOwedAtTheOneValueTheRuleCannotBeWorkedOutAt() {
        assertEquals(Set.of(PointRole.OFF), excludedAt("onStoppedAtThree"));
        assertEquals(List.of(), behavior("onStoppedAtThree").of(Adequacy.Kind.BOUNDARY_UNMET));
    }

    /**
     * A remainder left several numbers, and a choice between two days, stand as they did, for the
     * reasons they did.
     *
     * <p>The control on the ones above. Each is read by the same reading of the numbers an
     * operation answers, and what it leaves the values is more than one class or a range holding
     * days neither branch names — taken in, it would be a rule nobody carried out said to be read.
     */
    @Test
    void whatTheValuesDoNotHoldExactlyStandsAsItDid() {
        assertEquals(List.of(
                        new Standing(Set.of(CoverageObligation.Measure.PARTITION),
                                List.of(new BlockReason.RuleAboutADerivedValue())),
                        new Standing(Set.of(CoverageObligation.Measure.BOUNDARY),
                                List.of(new BlockReason.RuleAboutADerivedValue()))),
                standing("onSeveral"));
        assertEquals(List.of(new Standing(Set.of(CoverageObligation.Measure.PARTITION),
                        List.of(new BlockReason.UnreadValueRule()))),
                standing("onEither"));
    }
}
