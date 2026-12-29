package souther.compiler.numeric;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A rule over positions no rule relates to a position bounds nothing of it but whether any value is
 * left at all, so the position is shown the whole of its run where that rule is shown to leave some
 * point — and not where nothing shows one.
 *
 * <p>Enumerated rather than argued. Every position runs nought to seven, so the whole numbers there
 * are all the points there are, and what {@code c} is left is read off them. The rules over
 * {@code a} and {@code b} are written at random, most of them neither a bound nor a difference, so
 * nothing proves them and the run of {@code c} is shown only through a point of the box they hold.
 */
class ARuleOverOtherPositionsLeavesARunWholeOnlyWhereSomePointHoldsItTest {

    private static final int LOW = 0;
    private static final int HIGH = 7;
    private static final int STATES = 1000;
    private static final List<Rel> EVERY_REL =
            List.of(Rel.GE, Rel.GT, Rel.LE, Rel.LT, Rel.EQ, Rel.NE);

    /** {@code Σ coefs·position + constant  rel  0}, as a rule is written before it is read. */
    private record Written(Map<String, Long> coefs, long constant, Rel rel) {}

    @Test
    void theRunShownIsOneEveryValueOfWhichSomePointCarries() {
        Random random = new Random(2678);
        int shownBesideAnUnprovenRule = 0;
        int leftNothing = 0;
        for (int s = 0; s < STATES; s++) {
            List<Written> rules = new ArrayList<>();
            for (int r = 1 + random.nextInt(2); r > 0; r--) {
                rules.add(ruleOverAAndB(random));
            }
            NumericDomain<String> domain = domainOf(rules);
            NumericDomain.Bounds run = told(domain, endless("a", "b", "c"))
                    .wholeRunOf("c");
            boolean somePoint = somePointHolds(rules);
            if (!somePoint) {
                leftNothing++;
                assertNull(run, () -> "no point holds " + rules + ", and c was shown " + run);
                continue;
            }
            if (run != null) {
                assertEquals(new NumericDomain.Bounds(Endpoint.inclusive(Count.of(LOW)),
                        Endpoint.inclusive(Count.of(HIGH))), run, rules::toString);
                if (!(domain.projectionCertification()
                        instanceof ProjectionCertification.Certified)) {
                    shownBesideAnUnprovenRule++;
                }
            }
        }
        assertTrue(shownBesideAnUnprovenRule > 0,
                "no state showed c's run beside a rule nothing proves, so a point was never asked");
        assertTrue(leftNothing > 0,
                "no state left no point, so whether one is asked for was never asked");
    }

    /**
     * {@code 4h - 3s < 0}, as a rule over two decimals, bounds nothing of a whole number apart from
     * both: {@code h} at nought and {@code s} at seven hold it.
     */
    @Test
    void aRuleOverTwoDecimalsNothingProvesLeavesAWholeNumberApartItsRun() {
        Map<String, Long> coefs = new LinkedHashMap<>();
        coefs.put("a", 4L);
        coefs.put("b", -3L);
        Map<String, Granularity> spacing = Map.of("a", Granularity.DENSE,
                "b", Granularity.DENSE, "c", Granularity.DISCRETE);
        NumericDomain<String> domain = told(
                domainOf(List.of(new Written(coefs, 0, Rel.LT)), spacing), endless("a", "b", "c"));

        assertEquals(new ProjectionCertification.NotEveryRuleIsProven(),
                domain.projectionCertification());
        assertEquals(new NumericDomain.Bounds(Endpoint.inclusive(Count.of(LOW)),
                Endpoint.inclusive(Count.of(HIGH))), domain.wholeRunOf("c"));
        assertNull(domain.wholeRunOf("a"),
                "a rule nothing proves leaves its own positions no run");
    }

    /**
     * A system the domain was not told where every atom's order stops is not shown to leave a
     * row, whatever point of the rules holds it: {@code a + b <= 7}, held at nought, beside
     * {@code c} leaves {@code c} its run only where {@code a} and {@code b} were told of, and a
     * domain met with one that was told is told too.
     */
    @Test
    void aSystemWithAnAtomTheDomainWasNotToldTheOrderOfLeavesNoRow() {
        Map<String, Long> coefs = new LinkedHashMap<>();
        coefs.put("a", 1L);
        coefs.put("b", 1L);
        NumericDomain<String> domain = domainOf(List.of(new Written(coefs, -HIGH, Rel.LE)));

        assertNull(told(domain, endless("a", "c")).wholeRunOf("c"));
        assertEquals(run(LOW, HIGH),
                told(domain, endless("a", "b", "c")).wholeRunOf("c"));
        NumericDomain<String> told = told(
                NumericDomain.top(CanonicalOrder.asTheyAreSpelled()), endless("a", "b", "c"));
        assertEquals(run(LOW, HIGH), domain.meet(told).wholeRunOf("c"));
        assertEquals(run(LOW, HIGH), told(domain, endless("a", "b", "c"))
                .over(each -> each + "'", CanonicalOrder.asTheyAreSpelled()).wholeRunOf("c'"));
    }

    /**
     * A limit on a sum, {@code a + b <= 5} over two whole numbers from nought to seven, leaves each
     * of its atoms the run it leaves with the other at its least: any value of one up to five has
     * the other at nought. A rule that is no box and no limit on a sum beside it — {@code 2a < 3c}
     * — leaves its atoms no run, as it does alone.
     */
    @Test
    void aLimitOnASumLeavesEachOfItsAtomsTheRunItLeavesWithTheOthersAtTheirLeast() {
        Map<String, Long> limit = new LinkedHashMap<>();
        limit.put("a", 1L);
        limit.put("b", 1L);
        NumericDomain<String> alone = told(
                domainOf(List.of(new Written(limit, -5, Rel.LE))), endless("a", "b", "c"));
        assertEquals(run(LOW, 5), alone.wholeRunOf("a"));
        assertEquals(run(LOW, 5), alone.wholeRunOf("b"));
        assertEquals(run(LOW, HIGH), alone.wholeRunOf("c"));

        Map<String, Long> mixed = new LinkedHashMap<>();
        mixed.put("a", 2L);
        mixed.put("c", -3L);
        NumericDomain<String> beside = told(domainOf(
                List.of(new Written(limit, -5, Rel.LE), new Written(mixed, 0, Rel.LT))),
                endless("a", "b", "c"));
        assertNull(beside.wholeRunOf("a"));
        assertNull(beside.wholeRunOf("b"));
    }

    /**
     * A value held off a number the boxes already lie past — {@code b /= 0} beside {@code b >= 0},
     * which sides {@code b} to one or more — leaves a limit on a sum, {@code a + b <= 5}, the runs
     * it leaves without the hole, whichever was written first. A value held off one inside a box,
     * or a sum of two atoms whose boxes meet where it holds, is a hole the corner is not read
     * past.
     */
    @Test
    void aHoleTheBoxesLieOutsideOfLeavesALimitOnASumItsRuns() {
        Written limit = new Written(coefsOf("a", 1, "b", 1), -5, Rel.LE);
        Written hole = over("b", 1, Rel.NE);
        Written sided = new Written(Map.of("b", 1L), -1, Rel.GE);
        for (List<Written> rules : List.of(List.of(limit, hole), List.of(hole, limit),
                List.of(limit, sided))) {
            NumericDomain<String> domain = told(domainOf(rules), endless("a", "b", "c"));
            assertEquals(run(LOW, 4), domain.wholeRunOf("a"), rules::toString);
            assertEquals(run(1, 5), domain.wholeRunOf("b"), rules::toString);
            assertEquals(run(LOW, HIGH), domain.wholeRunOf("c"), rules::toString);
        }

        NumericDomain<String> inside = told(domainOf(
                List.of(limit, new Written(Map.of("b", 1L), -3, Rel.NE))), endless("a", "b", "c"));
        assertNull(inside.wholeRunOf("b"));

        NumericDomain<String> equal = told(domainOf(
                List.of(limit, new Written(coefsOf("a", 1, "b", -1), 0, Rel.NE))),
                endless("a", "b", "c"));
        assertNull(equal.wholeRunOf("b"));
    }

    /**
     * A rule every point of the boxes holds says nothing at the low corner, however it is written:
     * {@code a = 0} beside a limit on {@code a + b + c} reads as {@code a >= 0} with
     * {@code a <= 0} does.
     */
    @Test
    void aRuleTheBoxesHoldThroughoutLeavesALimitOnASumItsRunsHoweverItIsWritten() {
        Written limit = new Written(Map.of("a", 1L, "b", 1L, "c", 1L), -5, Rel.LE);
        List<List<Written>> writings = List.of(
                List.of(limit, over("a", 1, Rel.EQ)),
                List.of(over("a", 1, Rel.EQ), limit),
                List.of(limit, over("a", 1, Rel.GE), over("a", 1, Rel.LE)));
        for (List<Written> rules : writings) {
            NumericDomain<String> domain = told(domainOf(rules), endless("a", "b", "c"));
            assertEquals(run(LOW, 5), domain.wholeRunOf("b"), rules::toString);
            assertEquals(run(LOW, 5), domain.wholeRunOf("c"), rules::toString);
        }
        NumericDomain<String> held = told(domainOf(writings.getFirst()), endless("a", "b", "c"));
        assertEquals(run(LOW, LOW), held.wholeRunOf("a"));
    }

    /**
     * A half-space the boxes lie inside of is no rule at the corner either, with a weight of
     * either sign: {@code a - b <= 5} beside {@code a + b <= 5}, whose boxes run nought to five.
     */
    @Test
    void aHalfSpaceTheBoxesLieInsideOfLeavesALimitOnASumItsRuns() {
        Written limit = new Written(coefsOf("a", 1, "b", 1), -5, Rel.LE);
        Written difference = new Written(coefsOf("a", 1, "b", -1), -5, Rel.LE);
        Written strictDifference = new Written(coefsOf("a", 1, "b", -1), -6, Rel.LT);
        for (Written redundant : List.of(difference, strictDifference)) {
            NumericDomain<String> domain = told(domainOf(List.of(limit, redundant)),
                    endless("a", "b", "c"));
            assertEquals(run(LOW, 5), domain.wholeRunOf("a"), redundant::toString);
            assertEquals(run(LOW, 5), domain.wholeRunOf("b"), redundant::toString);
        }
        // It is not held at a = 5, b = 0, so a is not left its whole run.
        NumericDomain<String> cuts = told(domainOf(List.of(limit,
                new Written(coefsOf("a", 1, "b", -1), -4, Rel.LE))), endless("a", "b", "c"));
        assertNull(cuts.wholeRunOf("a"));
    }

    /**
     * A bound the box reaches is held only where it is not strict: over two decimals from nought
     * and in sum to one, {@code a - b <= 1} is held at {@code a = 1, b = 0} and
     * {@code a - b < 1} is not, which leaves {@code a} no whole run, since one is not a value it
     * takes beside the limit.
     */
    @Test
    void aStrictBoundTheBoxReachesIsNotHeldThroughoutIt() {
        Map<String, Granularity> spacing = Map.of("a", Granularity.DENSE,
                "b", Granularity.DENSE, "c", Granularity.DISCRETE);
        Written limit = new Written(coefsOf("a", 1, "b", 1), -1, Rel.LE);
        NumericDomain<String> held = told(domainOf(List.of(limit,
                new Written(coefsOf("a", 1, "b", -1), -1, Rel.LE)), spacing),
                endless("a", "b", "c"));
        assertEquals(run(LOW, 1), held.wholeRunOf("a"));
        NumericDomain<String> cuts = told(domainOf(List.of(limit,
                new Written(coefsOf("a", 1, "b", -1), -1, Rel.LT)), spacing),
                endless("a", "b", "c"));
        assertNull(cuts.wholeRunOf("a"));
    }

    /**
     * The end of a box is taken or left out as the bound is: over two decimals kept above nought
     * and under one in sum, {@code a - b < 1} is held by the open boxes, and {@code a - b < 0}
     * is not.
     */
    @Test
    void aHalfSpaceAnOpenBoxEndMeetsIsHeldOnlyWhereTheBoundIsPast() {
        Map<String, Granularity> spacing = Map.of("a", Granularity.DENSE,
                "b", Granularity.DENSE, "c", Granularity.DISCRETE);
        Written positiveA = over("a", 1, Rel.GT);
        Written positiveB = over("b", 1, Rel.GT);
        Written limit = new Written(coefsOf("a", 1, "b", 1), -1, Rel.LT);
        NumericDomain.Bounds open = new NumericDomain.Bounds(Endpoint.exclusive(Count.of(0)),
                Endpoint.exclusive(Count.of(1)));
        NumericDomain<String> held = told(domainOf(List.of(positiveA, positiveB, limit,
                new Written(coefsOf("a", 1, "b", -1), -1, Rel.LT)), spacing),
                endless("a", "b", "c"));
        assertEquals(open, held.wholeRunOf("a"));
        assertEquals(open, held.wholeRunOf("b"));
        NumericDomain<String> cuts = told(domainOf(List.of(positiveA, positiveB, limit,
                new Written(coefsOf("a", 1, "b", -1), 0, Rel.LT)), spacing),
                endless("a", "b", "c"));
        assertNull(cuts.wholeRunOf("a"));
    }

    /**
     * What a limit on a sum leaves a run does not depend on a rule every point of the rectangle
     * its solutions fill holds, whichever shape the rule is written in: a bound, an equality or a
     * hole, with a weight of either sign. Enumerated over whole numbers from nought to seven.
     */
    @Test
    void aRuleTheSolutionsRectangleHoldsChangesNoRunOfALimitOnASum() {
        Random random = new Random(29442);
        Map<Rel, Integer> asked = new LinkedHashMap<>();
        // Twice as many, since most of what is written cuts the rectangle and is passed over.
        for (int s = 0; s < 2 * STATES; s++) {
            List<Written> system = new ArrayList<>(List.of(new Written(
                    coefsOf("a", 1 + random.nextInt(3), "b", 1 + random.nextInt(3)),
                    -random.nextInt(16), Rel.LE)));
            if (random.nextBoolean()) {
                system.add(new Written(Map.of(random.nextBoolean() ? "a" : "b", 1L),
                        -random.nextInt(HIGH + 1), Rel.LE));
            }
            int[] rectangle = rectangleOf(system);
            if (rectangle == null) {
                continue;
            }
            Rel rel = EVERY_REL.get(random.nextInt(EVERY_REL.size()));
            Written redundant = new Written(coefsOf("a", random.nextInt(7) - 3L,
                    "b", random.nextInt(7) - 3L), random.nextInt(21) - 10L, rel);
            if (redundant.coefs().values().stream().allMatch(weight -> weight == 0)
                    || !holdsOnTheRectangle(redundant, rectangle)) {
                continue;
            }
            asked.merge(rel, 1, Integer::sum);
            NumericDomain<String> without = told(domainOf(system), endless("a", "b", "c"));
            NumericDomain<String> with = told(domainOf(concat(system, List.of(redundant))),
                    endless("a", "b", "c"));
            for (String atom : List.of("a", "b")) {
                assertEquals(without.wholeRunOf(atom), with.wholeRunOf(atom),
                        () -> atom + " under " + system + " with " + redundant);
            }
        }
        for (Rel rel : EVERY_REL) {
            assertTrue(asked.getOrDefault(rel, 0) > 0, "no redundant " + rel + " was asked");
        }
    }

    /** The least and greatest {@code a} and {@code b} of the whole points of the box that hold
     *  {@code rules}, as {@code {aLow, aHigh, bLow, bHigh}} — or null where none does. */
    private static int[] rectangleOf(List<Written> rules) {
        int[] out = {HIGH + 1, -1, HIGH + 1, -1};
        for (int a = LOW; a <= HIGH; a++) {
            for (int b = LOW; b <= HIGH; b++) {
                Map<String, Integer> point = Map.of("a", a, "b", b);
                if (rules.stream().allMatch(each -> holdsAt(each, point))) {
                    out[0] = Math.min(out[0], a);
                    out[1] = Math.max(out[1], a);
                    out[2] = Math.min(out[2], b);
                    out[3] = Math.max(out[3], b);
                }
            }
        }
        return out[1] < 0 ? null : out;
    }

    /** Whether the sum of {@code rule}, over the reals between its least and greatest on the
     *  corners of {@code rectangle}, lies where the rule holds. Not a point at a time: whole
     *  numbers hold {@code 2b /= 7} everywhere, and that is no fact about the boxes. */
    private static boolean holdsOnTheRectangle(Written rule, int[] rectangle) {
        long least = Long.MAX_VALUE;
        long greatest = Long.MIN_VALUE;
        for (int a : new int[] {rectangle[0], rectangle[1]}) {
            for (int b : new int[] {rectangle[2], rectangle[3]}) {
                long sum = rule.constant() + rule.coefs().getOrDefault("a", 0L) * a
                        + rule.coefs().getOrDefault("b", 0L) * b;
                least = Math.min(least, sum);
                greatest = Math.max(greatest, sum);
            }
        }
        return switch (rule.rel()) {
            case LT -> greatest < 0;
            case LE -> greatest <= 0;
            case GT -> least > 0;
            case GE -> least >= 0;
            case EQ -> least == 0 && greatest == 0;
            case NE -> least > 0 || greatest < 0;
        };
    }

    /**
     * Enumerated: a limit on a sum beside holes and bounds written at random, and every whole
     * number of a run shown of {@code a} or {@code b} has a value of the other that holds all the
     * rules. The holes outside the boxes are among the states, so a run shown through them is
     * asked of the points and not of the example above.
     */
    @Test
    void aRunShownBesideHolesIsOneEveryValueOfWhichTheOtherCompletes() {
        Random random = new Random(2944);
        int shownBesideAHole = 0;
        for (int s = 0; s < STATES; s++) {
            List<Written> rules = new ArrayList<>(List.of(new Written(
                    coefsOf("a", 1 + random.nextInt(3), "b", 1 + random.nextInt(3)),
                    -random.nextInt(16), Rel.LE)));
            for (int r = random.nextInt(3); r >= 0; r--) {
                String atom = random.nextBoolean() ? "a" : "b";
                Rel rel = List.of(Rel.NE, Rel.NE, Rel.GE, Rel.LE).get(random.nextInt(4));
                rules.add(new Written(Map.of(atom, 1L), -random.nextInt(HIGH + 3) + 1L, rel));
            }
            NumericDomain<String> domain = told(domainOf(rules), endless("a", "b", "c"));
            for (String atom : List.of("a", "b")) {
                NumericDomain.Bounds run = domain.wholeRunOf(atom);
                if (run == null) {
                    continue;
                }
                if (rules.stream().anyMatch(each -> each.rel() == Rel.NE)) {
                    shownBesideAHole++;
                }
                for (int value = LOW; value <= HIGH; value++) {
                    if (!run.meet(run(value, value)).holdsAValue()) {
                        continue;
                    }
                    int taken = value;
                    String other = atom.equals("a") ? "b" : "a";
                    boolean completes = false;
                    for (int rest = LOW; rest <= HIGH && !completes; rest++) {
                        Map<String, Integer> point = Map.of(atom, taken, other, rest);
                        completes = rules.stream().allMatch(each -> holdsAt(each, point));
                    }
                    assertTrue(completes, () -> atom + " = " + taken + " in " + run
                            + " has no completion under " + rules);
                }
            }
        }
        assertTrue(shownBesideAHole > 0, "no run was shown beside a hole, so none was asked");
    }

    /** The whole numbers from three below the box to three above it that {@code shown} says are
     *  taken. */
    private static List<Integer> takenFrom(NumericDomain.RunBesidesItsHoles shown) {
        List<Integer> taken = new ArrayList<>();
        for (int value = LOW - 3; value <= HIGH + 3; value++) {
            if (shown.takenWithin(NumericDomain.Bounds.OPEN).holds(BigInteger.valueOf(value))) {
                taken.add(value);
            }
        }
        return taken;
    }

    private static List<Integer> values(int from, int to, int... except) {
        List<Integer> out = new ArrayList<>();
        for (int value = from; value <= to; value++) {
            int at = value;
            if (Arrays.stream(except).noneMatch(each -> each == at)) {
                out.add(value);
            }
        }
        return out;
    }

    /**
     * A whole number the rules hold away from values is taken at every other value of its run, so
     * long as no rule ties it to another number: one hole, several, one at an end of the run, one
     * the run does not reach, and one that is no whole number all leave the run but for the whole
     * numbers held away. Nothing is taken where the holes leave nothing, and a hole beside a
     * relation to another number is read no apart.
     */
    @Test
    void aWholeNumberHeldAwayFromValuesIsTakenAtEveryOtherValueOfItsRun() {
        Written a = over("a", 1, Rel.GE);
        assertEquals(values(LOW, HIGH, 0), takenFrom(besidesItsHoles("a", over("a", 1, Rel.NE))));
        assertEquals(values(LOW, HIGH, 0, 1), takenFrom(besidesItsHoles("a", over("a", 1, Rel.NE),
                new Written(Map.of("a", 1L), -1, Rel.NE))));
        assertEquals(values(LOW, HIGH, 5), takenFrom(besidesItsHoles("a", a,
                new Written(Map.of("a", 1L), -5, Rel.NE))));
        assertEquals(values(LOW, HIGH, HIGH), takenFrom(besidesItsHoles("a",
                new Written(Map.of("a", 1L), -HIGH, Rel.NE))));
        assertEquals(values(LOW, HIGH), takenFrom(besidesItsHoles("a",
                new Written(Map.of("a", 1L), -(HIGH + 2), Rel.NE))));
        assertNull(besidesItsHoles("a", new Written(Map.of("a", 2L), -3, Rel.NE)),
                "no whole number is held away, so there is no hole to read apart");
        assertEquals(values(LOW, HIGH, 0), takenFrom(besidesItsHoles("a", over("a", 1, Rel.NE),
                new Written(Map.of("b", 1L), -3, Rel.NE))));
        assertEquals(values(3, HIGH, 5), takenFrom(besidesItsHoles("a",
                new Written(Map.of("a", 1L), -3, Rel.GE),
                new Written(Map.of("a", 1L), -5, Rel.NE))));

        assertNull(besidesItsHoles("a", over("a", 1, Rel.EQ), over("a", 1, Rel.NE)),
                "no number is left, and no number is taken");
        assertNull(besidesItsHoles("a", new Written(Map.of("a", 1L), -3, Rel.GE),
                new Written(Map.of("a", 1L), -3, Rel.LE), new Written(Map.of("a", 1L), -3, Rel.NE)));
        assertNull(besidesItsHoles("a", over("a", 1, Rel.NE), new Written(coefsOf("a", 1, "b", -1),
                0, Rel.EQ)), "a hole beside a relation to another number is not read apart");
        assertNull(besidesItsHoles("a", over("a", 1, Rel.NE), new Written(coefsOf("a", 1, "b", 1),
                -HIGH, Rel.LE)));
        assertNull(besidesItsHoles("a", a), "no hole is for wholeRunOf to say");
    }

    /** A dense number held away from a value still takes every value near it, so what it takes
     *  is the run {@code wholeRunOf} answers and no whole numbers. */
    @Test
    void aDenseNumberHeldAwayFromAValueHasNoWholeNumbersTaken() {
        Map<String, Granularity> dense = Map.of("a", Granularity.DENSE, "b", Granularity.DISCRETE,
                "c", Granularity.DISCRETE);
        NumericDomain<String> domain = told(domainOf(List.of(over("a", 1, Rel.NE)), dense),
                endless("a", "b", "c"));
        assertNull(domain.wholeRunBesidesItsHolesOf("a"));
    }

    /**
     * Enumerated: rules written at random over three whole numbers from nought to seven — bounds
     * and holes, some of them tying two of the numbers. Every whole number a run besides holes
     * says is taken is one some point of the rules carries, and where no rule ties a number to
     * another the numbers it says are taken are exactly those. A number a rule ties to another is
     * never read apart.
     */
    @Test
    void theWholeNumbersTakenBesideHolesAreExactlyThoseSomePointCarries() {
        Random random = new Random(3134);
        int exact = 0;
        int tied = 0;
        for (int s = 0; s < STATES; s++) {
            List<Written> rules = new ArrayList<>();
            for (int r = 1 + random.nextInt(4); r > 0; r--) {
                String atom = List.of("a", "b", "c").get(random.nextInt(3));
                Rel rel = List.of(Rel.NE, Rel.NE, Rel.GE, Rel.LE).get(random.nextInt(4));
                rules.add(new Written(Map.of(atom, 1L), -(random.nextInt(HIGH + 4) - 1L), rel));
            }
            boolean tying = random.nextInt(4) == 0;
            if (tying) {
                rules.add(new Written(coefsOf("a", 1, "b", random.nextBoolean() ? 1 : -1),
                        -random.nextInt(HIGH + 1), random.nextBoolean() ? Rel.LE : Rel.NE));
            }
            NumericDomain<String> domain = told(domainOf(rules), endless("a", "b", "c"));
            boolean[][] carried = valuesCarried(rules);
            for (String atom : List.of("a", "b", "c")) {
                NumericDomain.RunBesidesItsHoles shown = domain.wholeRunBesidesItsHolesOf(atom);
                boolean tiedToAnother = tying && !atom.equals("c");
                if (tiedToAnother) {
                    tied++;
                    assertNull(shown, () -> atom + " is tied by a rule of " + rules);
                    continue;
                }
                if (shown == null) {
                    continue;
                }
                List<Integer> taken = takenFrom(shown);
                int index = List.of("a", "b", "c").indexOf(atom);
                List<Integer> carrying = new ArrayList<>();
                for (int value = LOW; value <= HIGH; value++) {
                    if (carried[index][value]) {
                        carrying.add(value);
                    }
                }
                assertEquals(carrying, taken, () -> atom + " under " + rules);
                exact++;
            }
        }
        assertTrue(exact > STATES / 2, "numbers were read apart in " + exact + " reads");
        assertTrue(tied > 0, "no number was tied by a rule, so the tie was never asked");
    }

    /** {@code atom} read apart from its holes under {@code rules}, over whole numbers from
     *  nought to seven. */
    private static NumericDomain.RunBesidesItsHoles besidesItsHoles(String atom,
                                                                   Written... rules) {
        return told(domainOf(List.of(rules)), endless("a", "b", "c"))
                .wholeRunBesidesItsHolesOf(atom);
    }

    /**
     * Over two decimals kept above nought, {@code a + b < 1} leaves each the whole open run from
     * nought to one: for any {@code a} below one, a {@code b} between nought and what {@code a}
     * leaves exists. A least end that is left out is not a value the atom takes, and the proof
     * does not stand any atom on a value near it.
     */
    @Test
    void aLimitOnASumOverDecimalsKeptAboveNoughtLeavesEachTheOpenRun() {
        Map<String, Long> limit = new LinkedHashMap<>();
        limit.put("a", 1L);
        limit.put("b", 1L);
        Map<String, Granularity> spacing = Map.of("a", Granularity.DENSE,
                "b", Granularity.DENSE, "c", Granularity.DISCRETE);
        NumericDomain<String> domain = told(domainOf(List.of(
                new Written(Map.of("a", 1L), 0, Rel.GT),
                new Written(Map.of("b", 1L), 0, Rel.GT), new Written(limit, -1, Rel.LT)), spacing),
                endless("a", "b", "c"));
        NumericDomain.Bounds open = new NumericDomain.Bounds(Endpoint.exclusive(Count.of(0)),
                Endpoint.exclusive(Count.of(1)));
        assertEquals(open, domain.wholeRunOf("a"));
        assertEquals(open, domain.wholeRunOf("b"));
        assertEquals(run(LOW, HIGH), domain.wholeRunOf("c"));

        // At the limit itself, with the least ends left out, nothing is left.
        NumericDomain<String> none = told(domainOf(List.of(
                new Written(Map.of("a", 1L), 0, Rel.GT),
                new Written(Map.of("b", 1L), 0, Rel.GT), new Written(limit, 0, Rel.LE)), spacing),
                endless("a", "b", "c"));
        assertNull(none.wholeRunOf("a"));
        assertNull(none.wholeRunOf("c"));
    }

    /**
     * Rules over two decimals kept above nought that no difference holds — {@code 2a < 3b}, with
     * or without {@code a + b < 1} — leave a point, since each bound taken strictly still leaves
     * rational values and the set is open. So a whole number beside them, which they bound
     * nothing of, is left its run: no value is picked near an open end for the point.
     */
    @Test
    void rulesOverOpenDecimalsThatLeaveAnOpenSetLeaveAWholeNumberApartItsRun() {
        Map<String, Granularity> spacing = Map.of("a", Granularity.DENSE,
                "b", Granularity.DENSE, "c", Granularity.DISCRETE);
        List<Written> above = List.of(over("a", 1, Rel.GT), over("b", 1, Rel.GT));
        List<Written> skew = List.of(new Written(coefsOf("a", 2, "b", -3), 0, Rel.LT));
        List<Written> bounded = List.of(new Written(coefsOf("a", 1, "b", 1), -1, Rel.LT));
        for (List<Written> extra : List.of(skew, concat(skew, bounded),
                List.of(new Written(coefsOf("a", 4, "b", -3), 0, Rel.LT),
                        new Written(coefsOf("a", -1, "b", 2), -1, Rel.LT)))) {
            NumericDomain<String> domain = told(domainOf(concat(above, extra), spacing),
                    endless("a", "b", "c"));
            assertEquals(run(LOW, HIGH), domain.wholeRunOf("c"), extra::toString);
        }
        // No point meets 2a < 3b and 3b < a beside a, b > 0.
        NumericDomain<String> none = told(domainOf(concat(concat(above, skew),
                List.of(new Written(coefsOf("a", -1, "b", 3), 0, Rel.LT))), spacing),
                endless("a", "b", "c"));
        assertNull(none.wholeRunOf("c"));
    }

    /**
     * Whenever the rules over two decimals are shown to leave a point, one is there: the rules are
     * strict, written at random over weights of three either way, and a grid of twenty-fourths
     * across the box holds a point of every one of them that was shown to.
     */
    @Test
    void rulesOverTwoDecimalsShownToLeaveAPointLeaveOne() {
        Random random = new Random(26782);
        Map<String, Granularity> spacing = Map.of("a", Granularity.DENSE,
                "b", Granularity.DENSE, "c", Granularity.DISCRETE);
        int shown = 0;
        // Twice as many, since strict rules that no point of the grid holds are seldom written.
        for (int s = 0; s < 2 * STATES; s++) {
            List<Written> rules = new ArrayList<>(List.of(over("a", 1, Rel.GT),
                    over("b", 1, Rel.GT)));
            for (int r = 1 + random.nextInt(3); r > 0; r--) {
                long a = random.nextInt(7) - 3L;
                long b = random.nextInt(7) - 3L;
                if (a != 0 || b != 0) {
                    rules.add(new Written(coefsOf("a", a, "b", b), random.nextInt(7) - 3L,
                            random.nextBoolean() ? Rel.LT : Rel.GT));
                }
            }
            NumericDomain<String> domain = told(domainOf(rules, spacing),
                    endless("a", "b", "c"));
            if (domain.wholeRunOf("c") == null) {
                continue;
            }
            shown++;
            assertTrue(aGridPointHolds(rules), rules::toString);
        }
        assertTrue(shown > STATES / 2, "a point was shown in " + shown + " systems");
    }

    /** Whether a point of the grid of twenty-fourths over the box holds every one of
     *  {@code rules}. */
    private static boolean aGridPointHolds(List<Written> rules) {
        int steps = 24;
        int n = rules.size();
        long[] onA = new long[n];
        long[] onB = new long[n];
        long[] constant = new long[n];
        for (int r = 0; r < n; r++) {
            onA[r] = rules.get(r).coefs().getOrDefault("a", 0L);
            onB[r] = rules.get(r).coefs().getOrDefault("b", 0L);
            constant[r] = rules.get(r).constant() * steps;
        }
        for (int a = 0; a <= HIGH * steps; a++) {
            for (int b = 0; b <= HIGH * steps; b++) {
                int r = 0;
                while (r < n && holdsScaled(rules.get(r).rel(),
                        constant[r] + onA[r] * a + onB[r] * b)) {
                    r++;
                }
                if (r == n) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean holdsScaled(Rel rel, long sum) {
        return switch (rel) {
            case LT -> sum < 0;
            case LE -> sum <= 0;
            case GT -> sum > 0;
            case GE -> sum >= 0;
            case EQ -> sum == 0;
            case NE -> sum != 0;
        };
    }

    private static Written over(String atom, long weight, Rel rel) {
        return new Written(Map.of(atom, weight), 0, rel);
    }

    private static Map<String, Long> coefsOf(String one, long weight, String other, long by) {
        Map<String, Long> coefs = new LinkedHashMap<>();
        coefs.put(one, weight);
        coefs.put(other, by);
        return coefs;
    }

    private static List<Written> concat(List<Written> first, List<Written> second) {
        List<Written> out = new ArrayList<>(first);
        out.addAll(second);
        return out;
    }

    /**
     * A limit on a sum is held at the low corner of the orders the atoms are counted on and not
     * of their boxes: {@code a + b <= 5} beside orders that start at three has its box's corner at
     * nought, which holds it, and no row, since the rows start at three each.
     */
    @Test
    void aLimitOnASumTheLowCornerOfTheOrdersBreaksLeavesNoRun() {
        Map<String, Long> limit = new LinkedHashMap<>();
        limit.put("a", 1L);
        limit.put("b", 1L);
        Map<String, NumericDomain.Bounds> orders = endless("a", "b", "c");
        NumericDomain.Bounds fromThree = new NumericDomain.Bounds(
                Endpoint.inclusive(Count.of(3)), null);
        orders.put("a", fromThree);
        orders.put("b", fromThree);
        NumericDomain<String> domain = told(
                domainOf(List.of(new Written(limit, -5, Rel.LE))), orders);
        assertNull(domain.wholeRunOf("a"));
        assertNull(domain.wholeRunOf("b"));
        assertNull(domain.wholeRunOf("c"));
    }

    /**
     * Limits on sums over three whole numbers from nought to seven, the lower ends raised at
     * random: every value of a run shown of an atom is one some point of the rules carries. And
     * a run is shown of some atom in most of the states, so the limits are being read.
     */
    @Test
    void aRunShownOfAnAtomUnderLimitsOnSumsIsCarriedByPointsOfTheRules() {
        Random random = new Random(2678);
        int shown = 0;
        for (int s = 0; s < STATES; s++) {
            List<Written> rules = new ArrayList<>();
            for (int r = 1 + random.nextInt(2); r > 0; r--) {
                Map<String, Long> limit = new LinkedHashMap<>();
                List<String> atoms = new ArrayList<>(List.of("a", "b", "c"));
                Collections.shuffle(atoms, random);
                // At least two atoms are weighed, so every state holds a limit on a sum.
                for (String atom : atoms.subList(0, 2 + random.nextInt(2))) {
                    limit.put(atom, 1L + random.nextInt(2));
                }
                rules.add(new Written(limit, -(2L + random.nextInt(2 * HIGH)),
                        random.nextBoolean() ? Rel.LE : Rel.LT));
            }
            for (String atom : List.of("a", "b", "c")) {
                int least = random.nextInt(3);
                if (least > 0) {
                    rules.add(new Written(Map.of(atom, 1L), -least, Rel.GE));
                }
            }
            NumericDomain<String> domain = told(domainOf(rules), endless("a", "b", "c"));
            boolean[][] carried = valuesCarried(rules);
            for (String atom : List.of("a", "b", "c")) {
                NumericDomain.Bounds run = domain.wholeRunOf(atom);
                if (run == null) {
                    continue;
                }
                shown++;
                for (int v = LOW; v <= HIGH; v++) {
                    if (run.admits(ExactRatio.of(v))) {
                        assertTrue(carried[List.of("a", "b", "c").indexOf(atom)][v],
                                () -> atom + " was shown " + run + " beside " + rules);
                    }
                }
            }
        }
        assertTrue(shown > STATES, "a run was shown in " + shown + " reads, so the limits on"
                + " sums were not being read");
    }

    /** For each of {@code a}, {@code b} and {@code c}, in that order, the values of the box some
     *  whole point holding every one of {@code rules} stands it at. */
    private static boolean[][] valuesCarried(List<Written> rules) {
        boolean[][] carried = new boolean[3][HIGH + 1];
        Map<String, Integer> point = new LinkedHashMap<>();
        for (int a = LOW; a <= HIGH; a++) {
            for (int b = LOW; b <= HIGH; b++) {
                for (int c = LOW; c <= HIGH; c++) {
                    point.put("a", a);
                    point.put("b", b);
                    point.put("c", c);
                    if (rules.stream().allMatch(each -> holdsAt(each, point))) {
                        carried[0][a] = true;
                        carried[1][b] = true;
                        carried[2][c] = true;
                    }
                }
            }
        }
        return carried;
    }

    /** What the types of {@code spacing} say, which for these positions is how they are spaced
     *  and nothing of where they stop: the ends are told apart, as a reader does that learns
     *  them after it has the rules. */
    private static Map<String, NumberSpace> spaced(Map<String, Granularity> spacing) {
        Map<String, NumberSpace> out = new LinkedHashMap<>();
        spacing.forEach((atom, how) -> out.put(atom, NumberSpace.spacedOnly(how)));
        return out;
    }

    /** {@code domain} told where the order of each of {@code ends} stops, spaced as it already is
     *  and, for a position it has no rule about, as whole numbers. */
    private static NumericDomain<String> told(NumericDomain<String> domain,
                                              Map<String, NumericDomain.Bounds> ends) {
        Map<String, NumberSpace> told = new LinkedHashMap<>();
        ends.forEach((atom, stops) -> {
            Granularity how = domain.spacingOf(atom);
            told.put(atom, NumberSpace.stopping(how == null ? Granularity.DISCRETE : how, stops));
        });
        return domain.told(told);
    }

    /** Each of {@code atoms} on an order with no end either way. */
    private static Map<String, NumericDomain.Bounds> endless(String... atoms) {
        Map<String, NumericDomain.Bounds> out = new LinkedHashMap<>();
        for (String atom : atoms) {
            out.put(atom, NumericDomain.Bounds.OPEN);
        }
        return out;
    }

    private static final long GREATEST = Long.MAX_VALUE;

    /** Where an {@code Int} stops. */
    private static final NumericDomain.Bounds AN_INT = new NumericDomain.Bounds(
            Endpoint.inclusive(Count.of(Long.MIN_VALUE)), Endpoint.inclusive(Count.of(GREATEST)));

    /**
     * A month and a day of one date held before another's — {@code d - e + 100m - 100n <= -1}, the
     * parts nothing else bounds — is held by a point inside where the parts stop, a month of one
     * and of two: the run of {@code c} beside it is shown, as it is on orders with no end.
     */
    @Test
    void aRuleOverPartsOfDatesIsHeldInsideWhereThePartsStop() {
        Map<String, Long> coefs = new LinkedHashMap<>();
        coefs.put("d", 1L);
        coefs.put("e", -1L);
        coefs.put("m", 100L);
        coefs.put("n", -100L);
        NumericDomain<String> domain = beside(new Written(coefs, 1, Rel.LE));
        NumericDomain.Bounds day = run(1, 31);
        NumericDomain.Bounds month = run(1, 12);

        Map<String, NumericDomain.Bounds> parts = new LinkedHashMap<>(endless("c"));
        parts.putAll(Map.of("d", day, "e", day, "m", month, "n", month));
        assertEquals(run(LOW, HIGH), told(domain, parts).wholeRunOf("c"));
        assertEquals(run(LOW, HIGH), told(domain, endless("c", "d", "e", "m", "n"))
                .wholeRunOf("c"));
    }

    /**
     * {@code a - 2b >= M - 1} beside {@code b >= 1}, the greatest {@code Int} at {@code M}, holds
     * only an {@code a} past it: a point of the rules, and no row. On {@code Int}s, the run of
     * {@code c} beside them is not shown; on orders with no end, the rules' point stands for one.
     * Held a step lower, at {@code M - 2}, {@code a} at {@code M} beside {@code b} at one holds it
     * inside, and the run is shown.
     */
    @Test
    void aRuleOnlyAValuePastWhereItsOrderStopsHoldsLeavesNoRun() {
        Map<String, Long> weighed = new LinkedHashMap<>();
        weighed.put("a", 1L);
        weighed.put("b", -2L);
        Written b = new Written(Map.of("b", 1L), -1, Rel.GE);
        NumericDomain<String> past = beside(new Written(weighed, -(GREATEST - 1), Rel.GE), b);
        NumericDomain<String> inside = beside(new Written(weighed, -(GREATEST - 2), Rel.GE), b);

        assertNull(told(past,onInts()).wholeRunOf("c"));
        assertEquals(run(LOW, HIGH),
                told(past,endless("a", "b", "c")).wholeRunOf("c"));
        assertEquals(run(LOW, HIGH), told(inside,onInts()).wholeRunOf("c"));
    }

    /** {@code a} and {@code b} on the {@code Int}s, beside {@code c} on an order with no end. */
    private static Map<String, NumericDomain.Bounds> onInts() {
        Map<String, NumericDomain.Bounds> out = new LinkedHashMap<>(endless("c"));
        out.put("a", AN_INT);
        out.put("b", AN_INT);
        return out;
    }

    /**
     * The same of a difference the box and its differences prove, {@code a - b >= M} beside
     * {@code b >= 1}: proven, and still held only past where an {@code Int} stops.
     */
    @Test
    void aProvenRuleOnlyAValuePastWhereItsOrderStopsHoldsLeavesNoRun() {
        Map<String, Long> apart = new LinkedHashMap<>();
        apart.put("a", 1L);
        apart.put("b", -1L);
        NumericDomain<String> domain = beside(new Written(apart, -GREATEST, Rel.GE),
                new Written(Map.of("b", 1L), -1, Rel.GE));

        assertNull(told(domain, onInts()).wholeRunOf("c"));
        assertEquals(run(LOW, HIGH),
                told(domain, endless("a", "b", "c")).wholeRunOf("c"));
    }

    /** {@code rules} over whole numbers nothing bounds, beside {@code c} from nought to seven. */
    private static NumericDomain<String> beside(Written... rules) {
        Map<String, Granularity> whole = new LinkedHashMap<>();
        for (String atom : List.of("a", "b", "c", "d", "e", "m", "n")) {
            whole.put(atom, Granularity.DISCRETE);
        }
        List<Written> system = new ArrayList<>(List.of(new Written(Map.of("c", 1L), -LOW, Rel.GE),
                new Written(Map.of("c", 1L), -HIGH, Rel.LE)));
        system.addAll(List.of(rules));
        NumericDomain<String> domain = NumericDomain.top(CanonicalOrder.asTheyAreSpelled());
        for (Written each : system) {
            domain = domain.assume(formOf(each), each.rel(), spaced(whole));
        }
        return domain;
    }

    private static NumericDomain.Bounds run(long low, long high) {
        return new NumericDomain.Bounds(Endpoint.inclusive(Count.of(low)),
                Endpoint.inclusive(Count.of(high)));
    }

    /**
     * Three rules over three whole numbers from nought to four that no point holds, though the
     * ranges each leaves hold a value and nothing the reading of ranges does finds them empty.
     * The rules over the three leave {@code c} no run, since no row is left at all.
     */
    @Test
    void rulesOverOtherPositionsNoPointHoldsLeaveNoRun() {
        List<Written> rules = List.of(over(-2, -2, 2, 1, Rel.LE), over(-3, -2, 3, -2, Rel.GE),
                over(1, -3, -1, -8, Rel.LE));
        Map<String, Granularity> whole = Map.of("a", Granularity.DISCRETE,
                "b", Granularity.DISCRETE, "d", Granularity.DISCRETE, "c", Granularity.DISCRETE);
        NumericDomain<String> domain = NumericDomain.top(CanonicalOrder.asTheyAreSpelled());
        List<Written> system = new ArrayList<>();
        for (String position : List.of("a", "b", "d")) {
            system.add(new Written(Map.of(position, 1L), 0, Rel.GE));
            system.add(new Written(Map.of(position, 1L), -4, Rel.LE));
        }
        system.add(new Written(Map.of("c", 1L), -LOW, Rel.GE));
        system.add(new Written(Map.of("c", 1L), -HIGH, Rel.LE));
        system.addAll(rules);
        for (Written each : system) {
            domain = domain.assume(formOf(each), each.rel(), spaced(whole));
        }
        for (int a = 0; a <= 4; a++) {
            for (int b = 0; b <= 4; b++) {
                for (int d = 0; d <= 4; d++) {
                    Map<String, Integer> point = Map.of("a", a, "b", b, "d", d);
                    assertTrue(!rules.stream().allMatch(each -> holdsAt(each, point)),
                            point::toString);
                }
            }
        }

        assertNull(told(domain, endless("a", "b", "c", "d")).wholeRunOf("c"));
    }

    /** {@code a·a + b·b + d·d + constant  rel  0}. */
    private static Written over(long a, long b, long d, long constant, Rel rel) {
        Map<String, Long> coefs = new LinkedHashMap<>();
        coefs.put("a", a);
        coefs.put("b", b);
        coefs.put("d", d);
        return new Written(coefs, constant, rel);
    }

    private static Written ruleOverAAndB(Random random) {
        Map<String, Long> coefs = new LinkedHashMap<>();
        long a = random.nextInt(7) - 3L;
        long b = random.nextInt(7) - 3L;
        if (a != 0) {
            coefs.put("a", a);
        }
        if (b != 0 || coefs.isEmpty()) {
            coefs.put("b", b == 0 ? 1 : b);
        }
        Rel rel = List.of(Rel.LE, Rel.LT, Rel.GE, Rel.EQ, Rel.NE).get(random.nextInt(5));
        return new Written(coefs, random.nextInt(31) - 15L, rel);
    }

    /** Whether some whole point of the box holds every one of {@code rules}. */
    private static boolean somePointHolds(List<Written> rules) {
        for (int a = LOW; a <= HIGH; a++) {
            for (int b = LOW; b <= HIGH; b++) {
                Map<String, Integer> point = Map.of("a", a, "b", b);
                if (rules.stream().allMatch(each -> holdsAt(each, point))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean holdsAt(Written rule, Map<String, Integer> point) {
        long sum = rule.constant();
        for (Map.Entry<String, Long> each : rule.coefs().entrySet()) {
            sum += each.getValue() * point.get(each.getKey());
        }
        return switch (rule.rel()) {
            case LT -> sum < 0;
            case LE -> sum <= 0;
            case GT -> sum > 0;
            case GE -> sum >= 0;
            case EQ -> sum == 0;
            case NE -> sum != 0;
        };
    }

    private static NumericDomain<String> domainOf(List<Written> rules) {
        return domainOf(rules, Map.of("a", Granularity.DISCRETE, "b", Granularity.DISCRETE,
                "c", Granularity.DISCRETE));
    }

    /** The rules, beside the bounds that make the points enumerated all the points there are. */
    private static NumericDomain<String> domainOf(List<Written> rules,
                                                  Map<String, Granularity> spacing) {
        List<Written> system = new ArrayList<>();
        for (String position : List.of("a", "b", "c")) {
            system.add(new Written(Map.of(position, 1L), -LOW, Rel.GE));
            system.add(new Written(Map.of(position, 1L), -HIGH, Rel.LE));
        }
        system.addAll(rules);
        NumericDomain<String> domain = NumericDomain.top(CanonicalOrder.asTheyAreSpelled());
        for (Written each : system) {
            domain = domain.assume(formOf(each), each.rel(), spaced(spacing));
        }
        return domain;
    }

    private static LinearForm<String> formOf(Written written) {
        LinearForm<String> form = LinearForm.constant(ExactRatio.of(written.constant()));
        for (Map.Entry<String, Long> each : written.coefs().entrySet()) {
            form = SmallForm.small(form)
                    .plus(LinearForm.weighing(each.getKey(), ExactRatio.of(each.getValue()))).form();
        }
        return form;
    }
}
