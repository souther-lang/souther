package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.TestDay;
import souther.compiler.check.ChosenIn;
import souther.compiler.check.FieldDomains;
import souther.compiler.check.NumberAt;
import souther.compiler.check.RuleKey;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.TypeView;
import souther.compiler.numeric.Count;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A value between the ends of where a position runs that no value stands at is stepped past, and
 * the next one that can stand there is offered.
 *
 * <p>Whether a rule names the value ({@code a /= 3}) or the program stops working a rule out at it
 * ({@code Int.floorMod(0, a - 3)}) is not a difference to whoever chooses a value: the two leave the
 * same ones. And neither is whether one value is chosen for a field or several for a set, which walk
 * the values in one order.
 */
class AValueNoneStandsAtIsSteppedPastWhereverOneIsChosenTest {

    private static RuleReadingContext reading(String declaration) {
        RuleReadingSource rules = RuleReadings.ofSource("module demo\n\n" + declaration);
        return RuleReadingContext.unshared(rules, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
    }

    private static TypeSymbol.AtModule subject(RuleReadingContext reading) {
        return TypeSymbols.declared(
                new TypeKey(reading.source().symbols().module(), "Subject"));
    }

    /** The values offered for a field {@code a} of a record under {@code rule}, a second one among
     *  them. */
    private static List<String> offeredFor(String rule) {
        RuleReadingContext reading = reading("""
                data Subject = { a: Int }
                    invariant %s
                """.formatted(rule));
        return Partitions.displacedRepresentativesOf(Type.INT, reading,
                        FieldDomains.of(subject(reading), reading).composing(Map.of())
                                .at(RuleKey.of("a")))
                .values().stream().map(FixtureTemplate::text).toList();
    }

    /** The first three values a set of a type over {@code carrier} under {@code rule} is filled
     *  with. */
    private static List<String> elementsOf(String carrier, String rule) {
        RuleReadingContext reading = reading("""
                data Subject = %s
                    invariant %s
                """.formatted(carrier, rule));
        RuleReadingSource source = reading.source();
        IntFunction<FixtureTemplate> each = Partitions.valuesInside(
                TypeView.of(Type.ref(subject(reading)), source.inners(), source.symbols(),
                        source.kinds(), source.sums()), ChosenIn.ANYWHERE, reading);
        return IntStream.range(0, 3).mapToObj(each).filter(Objects::nonNull)
                .map(FixtureTemplate::text).toList();
    }

    @Test
    void theMembersOfAClassAreTheSameWhetherTheHoleIsStatedOrWorkedOut() {
        String stopped = "Int.floorMod(a, 7) == 3 && Int.floorMod(0, a - 3) == 0";
        for (String rule : List.of(stopped, stopped + " && a /= 3",
                "Int.floorMod(a, 7) == 3 && a /= 3")) {
            assertEquals(List.of("-4", "10"), offeredFor(rule).stream()
                    .filter(each -> Math.floorMod(Long.parseLong(each), 7) == 3).toList(), rule);
        }
    }

    /** The first run holds one member the rules leave and the second value is one of the next. */
    @Test
    void theSecondValueIsOfTheNextRunWhereTheFirstHoldsNoOther() {
        List<String> offered = offeredFor("Int.floorMod(a, 7) == 3"
                + " && ((a >= 9 && a <= 11) || a >= 30)");
        assertEquals(List.of("10", "31"), offered.stream()
                .filter(each -> Math.floorMod(Long.parseLong(each), 7) == 3).toList());
    }

    /** Outward from nought, since no rule stops the value on either side. */
    @Test
    void aRunIsSteppedPastEveryHoleItIsEnteredAt() {
        assertEquals(List.of("-1", "2"), offeredFor("a /= 0 && Int.floorMod(0, a - 1) == 0"));
    }

    /** A rule keeping two fields apart is a hole in the one once the other is settled, and none
     *  before it is. */
    @Test
    void aFieldKeptApartFromASettledOneIsHeldAwayFromWhereThatStands() {
        RuleReadingContext reading = reading("""
                data Subject = { a: Int, b: Int }
                    invariant a - 2 * b /= 1
                """);
        FieldDomains read = FieldDomains.of(subject(reading), reading);
        NumberAt<RuleKey> b = new NumberAt<>(RuleKey.of("b"), NumberAt.OfWhatNumber.OWN_VALUE);
        ChosenIn settled = read.composing(Map.of(b, Count.of(3))).at(RuleKey.of("a")).chosen();
        assertFalse(settled.holds(Count.of(7)));
        assertTrue(settled.holds(Count.of(6)));
        assertTrue(read.composing(Map.of()).at(RuleKey.of("a")).chosen().holds(Count.of(7)));
    }

    @Test
    void theElementsOfASetStepPastTheSameHoles() {
        assertEquals(List.of("Subject(-4)", "Subject(10)", "Subject(-11)"), elementsOf("Int",
                "Int.floorMod(value, 7) == 3 && Int.floorMod(0, value - 3) == 0"));
        assertEquals(List.of("Subject(-1)", "Subject(2)", "Subject(-2)"), elementsOf("Int",
                "value /= 0 && Int.floorMod(0, value - 1) == 0"));
    }

    /** What lies between two runs is no value either, and past the last of one run is the next. */
    @Test
    void theElementsOfASetAreOfTheRunsTheOrderLeaves() {
        assertEquals(List.of("Subject(1)", "Subject(2)", "Subject(9)"), elementsOf("Int",
                "value >= 1 && (value <= 2 || value >= 9)"));
    }

    /** An order with no step has a value past the hole all the same, and only the one is named. */
    @Test
    void aDecimalHeldAwayFromWhereItsRunIsEnteredIsAnother() {
        assertEquals(List.of("Subject(1m)"), elementsOf("Decimal", "10.0m / value /= 7.0m"));
    }
}
