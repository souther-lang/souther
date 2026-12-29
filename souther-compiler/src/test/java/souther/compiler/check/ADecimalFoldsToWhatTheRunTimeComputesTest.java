package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.runtime.DecimalMath;
import souther.runtime.RoundingMode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the fold makes of a decimal operation is what the run time computes.
 *
 * <p>A rule folded to true over a value is the reason the value is said to exist, so a fold that
 * rounded or compared differently from the run time would show values to exist that a program
 * refuses. Each operation is folded as a rule of a declaration and asked whether a value of it is
 * shown to exist: the rule states the run time's own answer, so it holds exactly where the fold
 * agrees, and a rule stating any other answer is one nothing is shown of.
 */
class ADecimalFoldsToWhatTheRunTimeComputesTest {

    private static final Map<String, RoundingMode> MODES = Map.of(
            "HALF_UP", souther.runtime.HALF_UP.INSTANCE,
            "HALF_EVEN", souther.runtime.HALF_EVEN.INSTANCE,
            "HALF_DOWN", souther.runtime.HALF_DOWN.INSTANCE,
            "UP", souther.runtime.UP.INSTANCE,
            "DOWN", souther.runtime.DOWN.INSTANCE,
            "CEILING", souther.runtime.CEILING.INSTANCE,
            "FLOOR", souther.runtime.FLOOR.INSTANCE);

    private static final List<String> NUMBERS =
            List.of("0.25m", "0.35m", "-0.25m", "-1.5m", "2.5m", "1.005m", "123.456m", "0.0m");

    private static boolean holdsAValue(String rule) {
        return holdsAValue(rule, List.of());
    }

    /** Whether a value of the subject is shown to exist, the model being refused with {@code codes}. */
    private static boolean holdsAValue(String rule, List<String> codes) {
        return holdingAValue(List.of(rule), codes).contains(rule);
    }

    /** Which of {@code rules} a value is shown to exist under, each the rule of a declaration of
     *  its own in one model, which is refused with {@code codes}. */
    private static Set<String> holdingAValue(List<String> rules, List<String> codes) {
        StringBuilder source = new StringBuilder("module example.folded\n");
        for (int at = 0; at < rules.size(); at++) {
            source.append("""

                    data Subject%d = { a: Int, b: Int }
                        invariant only = %s
                    """.formatted(at, rules.get(at)));
        }
        source.append("""

                data Ok

                behavior take : (n: Subject0) -> Ok
                let take (n) = Ok
                """);
        Compilation compilation = ACompiledModel.refusedWith(codes,
                Compilation.ofSource(source.toString(), "Main"));
        String module = compilation.modules().get(0);
        RuleReadingContext reading = RuleReadingContext.unshared(
                RuleReadings.of(compilation, module), ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        Set<String> holding = new HashSet<>();
        for (int at = 0; at < rules.size(); at++) {
            TypeSymbol subject = TypeSymbols.declared(new TypeKey(module, "Subject" + at));
            if (Rules.of(subject, reading).bounds().shownToHoldAValue()) {
                holding.add(rules.get(at));
            }
        }
        return holding;
    }

    /** A rule needing the product of the two numbers to fold, so no bound speaks for it. */
    private static String about(String decimal, String expected) {
        return "a * b == 0 && " + comparedEqual(decimal, expected);
    }

    private static String comparedEqual(String decimal, String expected) {
        return "Decimal.compare(" + decimal + ", " + expected + ") == 0";
    }

    /**
     * One rule for each way of rounding to each scale, of every number at once: no value is shown to
     * exist under it where any one of them folds to another answer.
     */
    @Test
    void aRoundingIsWhatTheRunTimeRoundsTo() {
        List<String> rules = new ArrayList<>();
        for (Map.Entry<String, RoundingMode> mode : MODES.entrySet()) {
            for (int scale = 0; scale <= 2; scale++) {
                StringBuilder rule = new StringBuilder("a * b == 0");
                for (String number : NUMBERS) {
                    BigDecimal written = new BigDecimal(number.substring(0, number.length() - 1));
                    String expected = DecimalMath.round(scale, mode.getValue(), written)
                            .toPlainString() + "m";
                    rule.append(" && ").append(comparedEqual("Decimal.round(" + scale + ", "
                            + mode.getKey() + ", " + number + ")", expected));
                }
                rules.add(rule.toString());
            }
        }
        Set<String> holding = holdingAValue(rules, List.of());
        assertEquals(List.of(), rules.stream().filter(rule -> !holding.contains(rule)).toList(),
                "each of these holds at run time");
    }

    @Test
    void aRoundingTheRunTimeDoesNotAnswerIsNotShown() {
        assertFalse(holdsAValue(about("Decimal.round(1, HALF_UP, 0.25m)", "0.2m"), List.of("E1013")),
                "half up takes 0.25 to 0.3");
        assertEquals(new BigDecimal("0.3"),
                DecimalMath.round(1, souther.runtime.HALF_UP.INSTANCE, new BigDecimal("0.25")));
    }

    @Test
    void aComparisonIsByAmountAndNotByHowADecimalIsWritten() {
        assertTrue(holdsAValue("a * b == 0 && Decimal.compare(1.50m, 1.5m) == 0"));
        assertEquals(0L, DecimalMath.compare(new BigDecimal("1.50"), new BigDecimal("1.5")));
        assertTrue(holdsAValue("a * b == 0 && Decimal.compare(1.5m, 2.5m) == -1"));
        assertEquals(-1L, DecimalMath.compare(new BigDecimal("1.5"), new BigDecimal("2.5")));
    }

    @Test
    void aWholeNumberIsTheDecimalItWritesExactly() {
        assertTrue(holdsAValue(about("Decimal.fromInt(7)", "7.0m")));
        assertEquals(0L, DecimalMath.compare(DecimalMath.fromInt(7), new BigDecimal("7.0")));
    }
}
