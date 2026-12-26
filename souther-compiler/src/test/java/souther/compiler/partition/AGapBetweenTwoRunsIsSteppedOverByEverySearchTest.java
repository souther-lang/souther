package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.carrier.Membership;
import souther.compiler.check.Carrier;
import souther.compiler.check.DeclaredSig;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.TypeCardinality;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Where the declarations leave a value two runs apart, a search looks in each of them, and an item
 * that only a value between them would meet is shown to be met by none.
 *
 * <p>Said of each search that walks a position's values — a distance between two, a form over
 * several, the positions a condition names — since each has a figure of its own to spend inside the
 * gap, and a gap wider than the figure is where the row past it is lost. The gap here is wider than
 * any of them.
 */
class AGapBetweenTwoRunsIsSteppedOverByEverySearchTest {

    /** {@code x} and {@code y} run in nought to ten or in a thousand to three thousand, and
     *  {@code between} runs where neither does. */
    private static final SearchRegion REGION = regionOf("""
            module g

            data Apart = Int
                invariant (value >= 0 && value <= 10) || (value >= 1000 && value <= 3000)

            data Between = Int
                invariant value >= 500 && value <= 600

            data Member = Int
                invariant value >= 0 && value <= 100 && Int.floorMod(value, 7) == 3

            data Amount = Decimal
                invariant (value >= 0m && value <= 0.2m) || (value >= 10m && value <= 10.2m)

            data Inside = Decimal
                invariant (value > 0m && value < 0.2m) || (value > 10m && value < 10.2m)

            data Ok

            behavior read : (x: Apart, y: Apart, between: Between, member: Member,
                             amount: Amount, inside: Inside) -> Ok
            """);

    private static final NumericTerm.ValueOf AMOUNT = term("amount");

    private static final NumericTerm.ValueOf INSIDE = term("inside");

    private static final Carrier DENSE = new Carrier.Dense();

    private static final NumericTerm.ValueOf MEMBER = term("member");

    private static final NumericTerm.ValueOf X = term("x");
    private static final NumericTerm.ValueOf Y = term("y");
    private static final NumericTerm.ValueOf BETWEEN = term("between");

    /** Both have to stand in the upper run, and the walk starts in the lower. */
    @Test
    void aDistanceIsMetInTheRunThatHoldsIt() {
        assertEquals(500, at(distance(X, Y, 500), X) - at(distance(X, Y, 500), Y));
    }

    /** Twice a thousand and three times ten: one number in each run. */
    @Test
    void aFormIsMetWithItsNumbersInDifferentRuns() {
        Realization made = form(X, 2, Y, 3, 2030);

        assertEquals(2030, 2 * at(made, X) + 3 * at(made, Y));
    }

    /** Equal to a number between the runs, the value is between them too, however it is asked. */
    @Test
    void anItemOnlyTheGapWouldMeetIsShownToBeOutOfReach() {
        assertInstanceOf(Realization.Impossible.class, distance(X, BETWEEN, 0));
        assertInstanceOf(Realization.Impossible.class, form(X, 1, BETWEEN, -1, 0));
    }

    /** A row composed with no value of the lower run is composed with one of the upper. */
    @Test
    void aPositionOnTheWayIsTriedInTheNextRunWhereTheFirstComposesNone() {
        assertInstanceOf(NumericWitness.Standing.Found.class,
                NumericWitness.of(REGION, List.of(X), _ -> Carrier.WHOLE, looking(),
                        standing -> standing.get(X).equals(Count.of(1000))
                                ? new NumericWitness.Composed.Built()
                                : new NumericWitness.Composed.Refuted()));
    }

    /** Past the lower run a value starts at the upper, and not where the condition was written. */
    @Test
    void whereAValueRunsPastTheFirstRunStartsAtTheNext() {
        SearchRegion pastTheFirst = REGION.assuming(
                new LinearForm<>(ExactRatio.of(-50), Map.of(X, ExactRatio.ONE)), Rel.GT).taken();

        assertEquals(new NumericDomain.FormProjection.Within(new NumericDomain.Bounds(
                        Endpoint.inclusive(Count.of(1000)), Endpoint.inclusive(Count.of(3000)))),
                pastTheFirst.projectionOf(X));
    }

    /** Between the ends alone, the one total puts what is left past a full element in the gap and
     *  the other an equal share. */
    @Test
    void aTotalIsSpreadOverElementsInTheRunsAndNotBetweenThem() {
        for (int total : List.of(3050, 1500)) {
            for (ContainersAddingUp.Spread how : ContainersAddingUp.Spread.values()) {
                List<BigDecimal> values = splitting(X, total, 3, how);

                assertEquals(total, values.stream().mapToInt(BigDecimal::intValueExact).sum());
                assertTrue(values.stream().allMatch(each ->
                        REGION.orderedRegionAt(X).admits(Count.of(each))), values::toString);
            }
        }
    }

    /** Three of the members of a class, whose totals are of a class of their own. */
    @Test
    void aTotalIsSpreadOverMembersOfTheClassTheElementsAreHeldTo() {
        for (ContainersAddingUp.Spread how : ContainersAddingUp.Spread.values()) {
            List<BigDecimal> values = splitting(MEMBER, 30, 3, how);

            assertEquals(30, values.stream().mapToInt(BigDecimal::intValueExact).sum());
            assertTrue(values.stream().allMatch(each -> each.intValueExact() % 7 == 3),
                    values::toString);
        }
        assertFalse(standing(MEMBER).reaches(BigDecimal.valueOf(31), 3));
    }

    /**
     * Decimals no two of which are alike are as near one another as the total needs them: a tenth
     * apart in either run or one in each, and nearer where five of them have two tenths to share or
     * where the ends are no values.
     */
    @Test
    void aTotalIsSpreadOverDecimalsApartByAsLittleAsTheyHaveRoomFor() {
        assertSpreadApart(AMOUNT, "0.1", 2);
        assertSpreadApart(AMOUNT, "10.1", 2);
        assertSpreadApart(AMOUNT, "20.1", 2);
        assertSpreadApart(AMOUNT, "0.4", 5);
        assertSpreadApart(INSIDE, "0.1", 2);
        assertSpreadApart(INSIDE, "10.35", 2);
    }

    /** At the end of a run there is room for one value and not for two, however near. */
    @Test
    void aTotalOnlyElementsAlikeComeToIsNotSpreadOverElementsApart() {
        for (ContainersAddingUp.Spread how : ContainersAddingUp.Spread.values()) {
            assertInstanceOf(ContainersAddingUp.Split.None.class,
                    standing(AMOUNT, DENSE).splitting(BigDecimal.ZERO, 2, how, true));
        }
    }

    private static void assertSpreadApart(NumericTerm.ValueOf element, String total, int many) {
        for (ContainersAddingUp.Spread how : ContainersAddingUp.Spread.values()) {
            List<BigDecimal> values = assertInstanceOf(ContainersAddingUp.Split.Some.class,
                    standing(element, DENSE).splitting(new BigDecimal(total), many, how, true),
                    total).values();

            assertEquals(0, new BigDecimal(total).compareTo(
                    values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)), values::toString);
            assertEquals(many, values.stream().map(BigDecimal::stripTrailingZeros).distinct()
                    .count(), values::toString);
            assertTrue(values.stream().allMatch(each ->
                    REGION.orderedRegionAt(element).admits(Count.of(each))), values::toString);
        }
    }

    private static List<BigDecimal> splitting(NumericTerm.ValueOf element, long total, int many,
                                              ContainersAddingUp.Spread how) {
        return assertInstanceOf(ContainersAddingUp.Split.Some.class,
                standing(element).splitting(BigDecimal.valueOf(total), many, how, false)).values();
    }

    private static WhereElementsStand standing(NumericTerm.ValueOf element) {
        return standing(element, Carrier.WHOLE);
    }

    private static WhereElementsStand standing(NumericTerm.ValueOf element, Carrier carrier) {
        return WhereElementsStand.of(element, null, REGION, carrier);
    }

    private static Realization distance(NumericTerm.ValueOf on, NumericTerm.ValueOf against,
                                        long apart) {
        return realize(new Standing.OfTwoOnOneCarrier(on, against, Carrier.WHOLE,
                new Criterion.AtTheLevel(Level.OfTheQuantity.of(apart))));
    }

    private static Realization form(NumericTerm.ValueOf one, long weight, NumericTerm.ValueOf other,
                                    long otherWeight, long level) {
        Map<NumericTerm, Carrier> on = new LinkedHashMap<>();
        on.put(one, Carrier.WHOLE);
        on.put(other, Carrier.WHOLE);
        return realize(new Standing.OfAForm(weighing(one, weight, other, otherWeight, 0), on,
                LevelSpace.steppingBy(ExactRatio.ONE),
                new Criterion.AtTheLevel(Level.OfTheQuantity.of(level))));
    }

    private static LinearForm<NumericTerm> weighing(NumericTerm one, long weight, NumericTerm other,
                                                    long otherWeight, long beside) {
        Map<NumericTerm, ExactRatio> weights = new LinkedHashMap<>();
        weights.put(one, ExactRatio.of(weight));
        weights.put(other, ExactRatio.of(otherWeight));
        return new LinearForm<>(ExactRatio.of(beside), weights);
    }

    private static Realization realize(Standing standing) {
        return new LevelRealizer().realize(standing, REGION, looking());
    }

    private static WitnessSearch looking() {
        return NothingTheDeclarationsRefuse.at(X.position(), Y.position(), BETWEEN.position());
    }

    /** The number {@code made} puts {@code term} at. */
    private static long at(Realization made, NumericTerm.ValueOf term) {
        Place at = assertInstanceOf(Realization.Found.class, made).fixing()
                .get(RealizationTarget.ofAPlace(term));
        return Count.number(at).at().longValueExact();
    }

    private static NumericTerm.ValueOf term(String name) {
        return new NumericTerm.ValueOf(TermPath.of(name));
    }

    private static SearchRegion regionOf(String source) {
        Compilation compilation = ACompiledModel.answered(source);
        String module = compilation.modules().get(0);
        Map<String, DeclaredSig> sigs =
                compilation.db().ask(new Bodies.DeclaredSignatures(module)).value();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        RuleReadingContext reading =
                RuleReadingContext.unshared(rules, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        return InputDomain.of(sigs.get("read"), reading,
                TypeCardinality.Counts.workedOutIn(reading), Membership.none())
                .quantities(rules).region();
    }
}
