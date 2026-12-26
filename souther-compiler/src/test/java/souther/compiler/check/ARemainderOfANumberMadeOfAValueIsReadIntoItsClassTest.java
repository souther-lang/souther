package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.function.LongPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * A rule leaving the remainder of a number made of a value at one number holds the value to exactly
 * the values whose remainder that is, worked out here by dividing and not by solving.
 */
class ARemainderOfANumberMadeOfAValueIsReadIntoItsClassTest {

    private static final ValueName FLOOR_MOD = ValueName.Stdlib.operation("Int", "floorMod");

    /** One model with a field for each rule read here, so that it is compiled once. No rule but the
     *  one of {@code a} and {@code b} names two fields. */
    private static final Compilation MODEL = ACompiledModel.answered("""
            module w1
            data Numbers = { moved: Int, takenFrom: Int, weighed: Int, met: Int, either: Int,
                             several: Int, a: Int, b: Int, spelt: Int }
                invariant Int.floorMod(moved + 0, 7) == 3
                    && 0 == Int.floorMod(1 - takenFrom, 7)
                    && Int.floorMod(2 * weighed + 1, 0 - 7) == 0
                    && Int.floorMod(met - 1, 4) == 0 && Int.floorMod(met + 1, 6) == 0
                    && (Int.floorMod(either, 7) == 0 || Int.floorMod(either + 1, 7) == 0)
                    && Int.floorMod(several - 1, 7) >= 3
                    && Int.floorMod(a + b, 7) == 0
                    && Int.floorMod(spelt, 7) >= 3 && Int.floorMod(8 * spelt - 7, 7) <= 3

            data Dates = { from: Date, to: Date, someDays: Date, daysPast: Date, yearPast: Date,
                           yearInside: Date, partsPast: Date }
                invariant Int.floorMod(Date.daysBetween(from, Date("2026-01-04")), 7) == 0
                    && Int.floorMod(Date.daysBetween(Date("2026-01-04"), to), 7) == 0
                    && Int.floorMod(Date.daysBetween(Date("2026-01-04"), someDays), 7) >= 1
                    && Int.floorMod(Date.daysBetween(Date("2026-01-04"), daysPast)
                            * 100000000, 7) == 0
                    && Date.year(yearPast) * 10000000000000000 >= 0
                    && Date.year(yearInside) * 12 >= 0
                    && (Date.year(partsPast) + Date.month(partsPast)) * 10000000000000000 >= 0

            data ByNought = Int
                invariant Int.floorMod(value + 1, 0) == 0
            """);

    private static final FieldDomains NUMBERS = read("Numbers");

    private static final FieldDomains DATES = read("Dates");

    private static FieldDomains read(String type) {
        RuleReadingSource rules = RuleReadings.of(MODEL, MODEL.modules().get(0));
        return FieldDomains.of(TypeSymbols.declared(new TypeKey("w1", type)),
                RuleReadingContext.unshared(rules, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY));
    }

    private static DerivedNumber remainder(long weight, long constant, long divisor,
                                           ValueTransformation.Counted counted) {
        return new DerivedNumber(RuleKey.THE_VALUE, FLOOR_MOD,
                TakenArguments.at(1, BigDecimal.valueOf(divisor)),
                ValueTransformation.ofWholeNumber(BigInteger.valueOf(weight),
                        BigInteger.valueOf(constant), counted));
    }

    private static NumericDomain.Bounds only(long value) {
        Endpoint end = Endpoint.inclusive(Count.of(value));
        return new NumericDomain.Bounds(end, end);
    }

    /** A weight of either sign, sharing a factor with the divisor and not, a divisor of either
     *  sign, and every remainder up to one no division by it leaves on either side: over a run of
     *  values longer than the class takes to repeat. */
    @Test
    void theClassIsTheValuesWhoseRemainderItIs() {
        for (ValueTransformation.Counted counted : List.of(
                ValueTransformation.Counted.WHOLE_NUMBER, ValueTransformation.Counted.DAYS)) {
            for (long weight : new long[] {-2, 1, 3}) {
                for (long constant : new long[] {0, -1}) {
                    for (long divisor : new long[] {-4, 4}) {
                        DerivedNumber number = remainder(weight, constant, divisor, counted);
                        for (long left = -4; left <= 4; left++) {
                            long residue = left;
                            assertHolds(number.leaves(only(left)), -2, 2,
                                    v -> Math.floorMod(weight * v + constant, divisor) == residue,
                                    number + " == " + left);
                        }
                    }
                }
            }
        }
    }

    private static void assertHolds(HeldClass held, long from, long to, LongPredicate expected,
                                    String what) {
        for (long value = from; value <= to; value++) {
            long at = value;
            assertEquals(expected.test(value), held.holds(BigInteger.valueOf(value)),
                    () -> what + " at " + at + ", held to " + held);
        }
    }

    /** Two numbers made of one value are two numbers, however alike their divisors. */
    @Test
    void theRemaindersOfAValueAndOfTheValueMovedAreTwoNumbers() {
        assertNotEquals(remainder(1, 0, 7, ValueTransformation.Counted.WHOLE_NUMBER),
                remainder(1, 1, 7, ValueTransformation.Counted.WHOLE_NUMBER));
    }

    private static void holdsWhere(String field, long from, long to, LongPredicate expected) {
        assertHolds(NUMBERS.classAt(RuleKey.of(field)), from, to, expected, field);
    }

    @Test
    void aClauseIsReadWhicheverWayItsDividendIsMade() {
        holdsWhere("moved", 0, 6, v -> v == 3);
        holdsWhere("takenFrom", 0, 6, v -> v == 1);
        holdsWhere("weighed", 0, 6, v -> v == 3);
    }

    /** Two rules together are the values of both, each remainder told from the other. */
    @Test
    void twoRemaindersOfOneValueAreMet() {
        holdsWhere("met", 0, 11, v -> v == 5);
    }

    /** One remainder under two spellings is left what both rules leave it, though neither leaves it
     *  one number. */
    @Test
    void theRangesOfOneRemainderAreMetHoweverItIsSpelt() {
        holdsWhere("spelt", 0, 6, v -> v == 3);
    }

    /** A choice of two remainders is no one class: held to both it would refuse values the rule
     *  admits. A remainder left several numbers is several classes. And a remainder of two places
     *  leaves each of them every value it had. */
    @Test
    void whatIsNoOneClassOfOneValueIsHeldToNone() {
        for (String field : List.of("either", "several", "a", "b")) {
            assertInstanceOf(HeldClass.None.class, NUMBERS.classAt(RuleKey.of(field)), field);
        }
    }

    /** The days between a date and a written one, counted either way. */
    @Test
    void theDaysToAWrittenDateHoldADateToItsDayOfTheWeek() {
        long monday = LocalDate.of(2026, 1, 5).toEpochDay();
        for (String field : List.of("from", "to")) {
            assertHolds(DATES.classAt(RuleKey.of(field)), monday, monday + 6,
                    v -> LocalDate.ofEpochDay(v).getDayOfWeek() == DayOfWeek.SUNDAY, field);
        }
    }

    /** A day of the week is all a rule of it says of the date, so every date of the class is a
     *  value, and so is every date of a year weighed inside an {@code Int}. A number of the date
     *  weighed past one stops the program at some of the dates: where the number is one, the dates
     *  end where it does, and where it is made of two no end of either says which dates those are.
     *  A remainder left several numbers is held by no class. Neither of the last two is said to be
     *  all there is. */
    @Test
    void theRulesOfADateAreWholeWhereEveryDateTheyLeaveIsAValue() {
        for (String field : List.of("to", "yearInside", "yearPast")) {
            assertInstanceOf(DateRules.Whole.class,
                    DATES.rulesOfTheDateAt(RuleKey.of(field)), field);
        }
        long from = LocalDate.of(2026, 1, 4).toEpochDay();
        DateRules.Whole daysPast = assertInstanceOf(DateRules.Whole.class,
                DATES.rulesOfTheDateAt(RuleKey.of("daysPast")));
        assertEquals(from + Long.MIN_VALUE / 100_000_000, daysPast.least());
        assertEquals(from + Long.MAX_VALUE / 100_000_000, daysPast.most());
        for (String field : List.of("partsPast", "someDays")) {
            assertInstanceOf(DateRules.NotWhole.class,
                    DATES.rulesOfTheDateAt(RuleKey.of(field)), field);
        }
    }

    /** A divisor of nought is no divisor, and the rule leaves the value no class. */
    @Test
    void aDivisorOfNoughtHoldsTheValueToNoClass() {
        assertInstanceOf(HeldClass.None.class, read("ByNought").classAt(RuleKey.THE_VALUE));
    }

    /** No value leaves two remainders by one divisor, so a type held to both has none. */
    @Test
    void aValueHeldToTwoRemaindersByOneDivisorIsATypeWithNoValue() {
        ACompiledModel.refusedWith(List.of("E1013"), Compilation.ofSource("""
                module w1
                data Amount = Int
                    invariant Int.floorMod(value, 7) == 0 && Int.floorMod(value + 1, 7) == 0
                """, "Main"));
    }
}
