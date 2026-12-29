package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.RuleReadings;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.Quantity;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.types.ValueName;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * What a division leaves of one form moved by a number is what it leaves of the form, moved round
 * the divisor: {@code floorMod(f + c, m)} is {@code r} exactly where {@code floorMod(f, m)} is
 * {@code floorMod(r - c, m)}. So statements of remainders of one form moved by different numbers
 * are statements of one remainder, and a way asking of it remainders that leave none in common is
 * a way no row takes.
 *
 * <p>Put to the way directly, with each statement written as the condition of a body leaves it, and
 * asked of the way's own reading and of the search for what no input takes alike. Which statements
 * are read as one is held to working the remainders out in
 * {@link EveryReaderOfARemainderMovedByANumberReadsItAsOneTest}.
 */
class RemaindersOfOneFormMovedByNumbersAreHeldTogetherOnAWayTest {

    private static final ConditionReportAnchor WHERE =
            new ConditionReportAnchor.WhereTheReadingMetIt("m",
                    new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, 0));

    private static final NumericTerm A = new NumericTerm.ValueOf(TermPath.of("r").then("a"));
    private static final NumericTerm D = new NumericTerm.ValueOf(TermPath.of("r").then("d"));
    private static final ValueName FLOOR_MOD = ValueName.Stdlib.operation("Int", "floorMod");

    /** Saturday on two days two apart: no remainder of the form leaves six at both. */
    @Test
    void remaindersOfAFormMovedApartThatLeaveNoneInCommonAreNoWay() {
        assertClosed(leaves(0, 7, 6, 6), leaves(2, 7, 6, 6));
    }

    /** Saturday and the Monday two days on are one remainder of the form, six. */
    @Test
    void remaindersOfAFormMovedApartThatLeaveOneInCommonAreAWay() {
        assertOpen(leaves(0, 7, 6, 6), leaves(2, 7, 1, 1));
    }

    /** Closed by the way's own reading and by the search for what no input takes alike, on the
     *  same statements. */
    private static void assertClosed(OnTheWay... onTheWay) {
        WayToTheBorder way = new WayToTheBorder(List.of(onTheWay));
        Reachability read = Reachability.of(way, region());
        Reachability.NumbersLeaveNone numbers = assertInstanceOf(
                Reachability.NumbersLeaveNone.class, read,
                () -> "remainders that leave none in common are a way no row takes: " + read);
        Optional<NoInputTakesIt> none = way.takenByNoInput(region(), () -> true);
        assertEquals(Optional.of(new NoInputTakesIt.TheConditionsClash(
                new NoInputTakesIt.Clash.RemaindersLeaveNone(numbers))), none);
    }

    private static void assertOpen(OnTheWay... onTheWay) {
        WayToTheBorder way = new WayToTheBorder(List.of(onTheWay));
        assertInstanceOf(Reachability.Reaching.class, Reachability.of(way, region()));
        assertEquals(Optional.empty(), way.takenByNoInput(region(), () -> true));
    }

    /** {@code floorMod(a - d + moved, divisor)} held to the remainders from {@code low} to
     *  {@code high}. */
    private static OnTheWay leaves(long moved, long divisor, long low, long high) {
        Map<NumericTerm, ExactRatio> coefs = new LinkedHashMap<>();
        coefs.put(A, ExactRatio.ONE);
        coefs.put(D, ExactRatio.of(-1));
        Quantity.RemainderOfADividend remainder = Quantity.RemainderOfADividend.ofTheInput(
                FLOOR_MOD, new LinearForm<>(ExactRatio.of(moved), coefs),
                BigInteger.valueOf(divisor));
        return new OnTheWay.TakenIn(WHERE, new RowDemand.OnARemainder(remainder,
                WholeNumberRuns.one(BigInteger.valueOf(low), BigInteger.valueOf(high))),
                NamedElements.NONE);
    }

    private static SearchRegion region() {
        Compilation compilation = ACompiledModel.answered("""
                module m

                data R = { a: Int, d: Int }
                data Yes

                behavior f : (r: R) -> Yes
                let f (r) = Yes
                """);
        var inputs = compilation.db().ask(new Adequacy.Inputs("m")).value().get("f");
        assertNotNull(inputs, "the model under test compiles");
        return inputs.reading(RuleReadings.of(compilation, "m")).quantities().region();
    }
}
