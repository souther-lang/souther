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

    private static final RuleKey VALUE = RuleKey.THE_VALUE;

    private static DerivedNumber remainder(long weight, long constant, long divisor,
                                           ValueTransformation.Counted counted) {
        return new DerivedNumber(VALUE, FLOOR_MOD, TakenArguments.at(1, BigDecimal.valueOf(divisor)),
                ValueTransformation.ofWholeNumber(BigInteger.valueOf(weight),
                        BigInteger.valueOf(constant), counted));
    }

    private static NumericDomain.Bounds only(long value) {
        Endpoint end = Endpoint.inclusive(Count.of(value));
        return new NumericDomain.Bounds(end, end);
    }

    /** Every weight, constant, divisor of either sign and remainder of a small range, those a
     *  division never leaves among them. */
    @Test
    void theClassIsTheValuesWhoseRemainderItIs() {
        for (ValueTransformation.Counted counted : List.of(
                ValueTransformation.Counted.WHOLE_NUMBER, ValueTransformation.Counted.DAYS)) {
            for (long weight : new long[] {-3, -2, -1, 1, 2, 3, 4}) {
                for (long constant = -3; constant <= 3; constant++) {
                    for (long divisor : new long[] {-6, -4, -1, 1, 4, 6}) {
                        DerivedNumber number = remainder(weight, constant, divisor, counted);
                        for (long left = -6; left <= 6; left++) {
                            HeldClass held = number.leaves(only(left));
                            for (long value = -13; value <= 13; value++) {
                                assertEquals(
                                        Math.floorMod(weight * value + constant, divisor) == left,
                                        held.holds(BigInteger.valueOf(value)),
                                        number + " == " + left + " at " + value);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Two numbers made of one value are two numbers, however alike their divisors. */
    @Test
    void theRemaindersOfAValueAndOfTheValueMovedAreTwoNumbers() {
        assertNotEquals(remainder(1, 0, 7, ValueTransformation.Counted.WHOLE_NUMBER),
                remainder(1, 1, 7, ValueTransformation.Counted.WHOLE_NUMBER));
    }

    /** What the declaration of a {@code type} holding {@code clause} leaves its value. */
    private static FieldDomains read(String type, String clause) {
        Compilation compilation = ACompiledModel.answered("""
                module w1
                data Amount = %s
                    invariant %s
                """.formatted(type, clause));
        RuleReadingSource rules = RuleReadings.of(compilation, compilation.modules().get(0));
        return FieldDomains.of(TypeSymbols.declared(new TypeKey("w1", "Amount")),
                RuleReadingContext.unshared(rules, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY));
    }

    private static HeldClass classLeft(String type, String clause) {
        return read(type, clause).classAt(VALUE);
    }

    private static void holdsWhere(String type, String clause, long around,
                                   LongPredicate expected) {
        HeldClass held = classLeft(type, clause);
        for (long value = around - 50; value <= around + 50; value++) {
            assertEquals(expected.test(value), held.holds(BigInteger.valueOf(value)),
                    clause + " at " + value + ", held to " + held);
        }
    }

    @Test
    void aClauseIsReadWhicheverWayItsDividendIsMade() {
        holdsWhere("Int", "Int.floorMod(value + 0, 7) == 3", 0, v -> Math.floorMod(v, 7) == 3);
        holdsWhere("Int", "0 == Int.floorMod(1 - value, 7)", 0,
                v -> Math.floorMod(1 - v, 7) == 0);
        holdsWhere("Int", "Int.floorMod(2 * value + 1, 0 - 7) == 0", 0,
                v -> Math.floorMod(v, 7) == 3);
    }

    /** Two rules together are the values of both, each remainder told from the other. */
    @Test
    void twoRemaindersOfOneValueAreMet() {
        holdsWhere("Int", "Int.floorMod(value - 1, 4) == 0 && Int.floorMod(value + 1, 6) == 0", 0,
                v -> Math.floorMod(v, 12) == 5);
    }

    /** A choice of two remainders leaves the values of either, which is no one class: held to both
     *  it would refuse values the rule admits. */
    @Test
    void aChoiceOfTwoRemaindersIsHeldToNeither() {
        assertInstanceOf(HeldClass.None.class, classLeft("Int",
                "Int.floorMod(value, 7) == 0 || Int.floorMod(value + 1, 7) == 0"));
    }

    /** A remainder left several numbers is several classes, and is held as none of them. */
    @Test
    void aRemainderLeftSeveralNumbersIsHeldToNoClass() {
        assertInstanceOf(HeldClass.None.class,
                classLeft("Int", "Int.floorMod(value - 1, 7) >= 3"));
    }

    /** The days between a date and a written one, counted either way. */
    @Test
    void theDaysToAWrittenDateHoldADateToItsDayOfTheWeek() {
        LocalDate sunday = LocalDate.of(2026, 1, 4);
        for (String days : List.of("Date(\"2026-01-04\"), value", "value, Date(\"2026-01-04\")")) {
            holdsWhere("Date", "Int.floorMod(Date.daysBetween(" + days + "), 7) == 0",
                    sunday.toEpochDay(),
                    v -> LocalDate.ofEpochDay(v).getDayOfWeek() == DayOfWeek.SUNDAY);
        }
        holdsWhere("Date", "Int.floorMod(Date.daysBetween(Date(\"2026-01-04\"), value), 7) == 0"
                        + " && Date.day(value) == 1", LocalDate.of(2026, 2, 1).toEpochDay(),
                v -> LocalDate.ofEpochDay(v).getDayOfWeek() == DayOfWeek.SUNDAY
                        && LocalDate.ofEpochDay(v).getDayOfMonth() == 1);
    }

    /** A day of the week is all a rule of it says of the date, so every date of the class is a value.
     *  Days weighed past what an {@code Int} holds stop the program at some dates of the class, and
     *  a remainder left several numbers is held by no class: neither is said to be all there is. */
    @Test
    void aDayOfTheWeekIsTheWholeOfWhatItsRuleSaysOfTheDate() {
        String days = "Date.daysBetween(Date(\"2026-01-04\"), value)";
        assertInstanceOf(DateRules.Whole.class, read("Date",
                "Int.floorMod(" + days + ", 7) == 0").rulesOfTheDateAt(VALUE));
        assertInstanceOf(DateRules.NotWhole.class, read("Date",
                "Int.floorMod(" + days + " * 100000000, 7) == 0").rulesOfTheDateAt(VALUE));
        assertInstanceOf(DateRules.NotWhole.class, read("Date",
                "Int.floorMod(" + days + ", 7) >= 1").rulesOfTheDateAt(VALUE));
    }

    /** A year weighed past what an {@code Int} holds stops the program at most dates, whether or
     *  not a remainder is held beside it; a year weighed inside one stops it at none. */
    @Test
    void aPartWeighedPastAnIntIsNotTheWholeOfWhatItsRuleSays() {
        String sundays = "Int.floorMod(Date.daysBetween(Date(\"2026-01-04\"), value), 7) == 0";
        String past = "Date.year(value) * 10000000000000000 >= 0";
        String inside = "Date.year(value) * 12 >= 0";
        for (String clause : List.of(past, sundays + " && " + past)) {
            assertInstanceOf(DateRules.NotWhole.class,
                    read("Date", clause).rulesOfTheDateAt(VALUE), clause);
        }
        for (String clause : List.of(inside, sundays + " && " + inside)) {
            assertInstanceOf(DateRules.Whole.class,
                    read("Date", clause).rulesOfTheDateAt(VALUE), clause);
        }
    }

    /** A divisor of nought is no divisor: the rule leaves the value no class, and is not said to be
     *  read whole. */
    @Test
    void aDivisorOfNoughtHoldsTheValueToNoClass() {
        FieldDomains read = read("Date",
                "Int.floorMod(Date.daysBetween(Date(\"2026-01-04\"), value), 0) == 0");
        assertInstanceOf(HeldClass.None.class, read.classAt(VALUE));
        assertInstanceOf(DateRules.NotWhole.class, read.rulesOfTheDateAt(VALUE));
    }

    /** A remainder of two places leaves each of them every value it had. */
    @Test
    void aRemainderOfTwoPlacesIsOfNeither() {
        Compilation compilation = ACompiledModel.answered("""
                module w1
                data Pair = { a: Int, b: Int }
                    invariant Int.floorMod(a + b, 7) == 0
                """);
        RuleReadingSource rules = RuleReadings.of(compilation, compilation.modules().get(0));
        FieldDomains read = FieldDomains.of(TypeSymbols.declared(new TypeKey("w1", "Pair")),
                RuleReadingContext.unshared(rules, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY));
        for (String field : List.of("a", "b")) {
            assertInstanceOf(HeldClass.None.class, read.classAt(RuleKey.of(field)), field);
        }
    }

    /** No number twice a whole number leaves one by four, and no value leaves two remainders by
     *  one divisor: a type held to either has no value. */
    @Test
    void aRemainderNoNumberMadeLeavesIsATypeWithNoValue() {
        for (String clause : List.of("Int.floorMod(2 * value, 4) == 1",
                "Int.floorMod(value, 7) == 0 && Int.floorMod(value + 1, 7) == 0")) {
            ACompiledModel.refusedWith(List.of("E1013"), Compilation.ofSource("""
                    module w1
                    data Amount = Int
                        invariant %s
                    """.formatted(clause), "Main"));
        }
    }
}
