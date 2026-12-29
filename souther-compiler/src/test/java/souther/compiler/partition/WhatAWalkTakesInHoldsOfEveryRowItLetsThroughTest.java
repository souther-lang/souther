package souther.compiler.partition;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.NonAffineOperation;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.ValueDefinitions;
import souther.compiler.meaning.WhyNotTaken;
import souther.compiler.meaning.WhyUnread;
import souther.compiler.numeric.LinearForm;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.types.ValueName;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a walk took in on the way to a comparison holds of every row that gets there.
 *
 * <p>The inclusion {@link souther.compiler.inputs.SearchRegion} rests on, at the place it is
 * established. A region is narrowed by exactly these cuts, so a cut that does not hold of a row
 * that arrives is a region that excludes it — and a row for a border is then looked for outside the
 * set of rows that could ever meet it, which is the one direction a coverage measure may not move
 * in.
 *
 * <p>Held against the condition itself rather than against a region. What a domain does with a cut
 * is the domain's, and two accounts of one condition can leave one region identical; an answer read
 * off the region would hold as well for a walk that took in something the condition never said.
 *
 * <p>And every shape is answered for. A condition this reading has no words for and one it read and
 * could place no constraint from are both on the list as declines, so a comparison reached under
 * nothing at all is told from one reached past something nothing could carry — which reading a
 * report gets is the whole of what an author has to go on.
 */
class WhatAWalkTakesInHoldsOfEveryRowItLetsThroughTest {

    private static final String MODEL = """
            module example.walk

            data Pair = { x: Int, y: Int }

            behavior simple : (p: Pair) -> Bool
            let simple (p) = p.x > 0

            behavior both : (p: Pair) -> Bool
            let both (p) = p.x > 0 && p.y > 10

            behavior either : (p: Pair) -> Bool
            let either (p) = p.x > 0 || p.y > 10

            behavior affineSum : (p: Pair) -> Bool
            let affineSum (p) = p.x + 2 * p.y <= 7

            behavior withACall : (p: Pair) -> Bool
            let withACall (p) = p.x > 0 && Int.max(p.y, 3) > 10

            behavior withAnUnreadCall : (p: Pair) -> Bool
            let withAnUnreadCall (p) = p.x > 0 && Int.floorMod(p.y, p.x) > 1

            behavior product : (p: Pair) -> Bool
            let product (p) = 2 * p.x * p.x > 8

            behavior productThroughACall : (p: Pair) -> Bool
            let productThroughACall (p) = Decimal.fromInt(2 * p.x * p.x) > Decimal.fromInt(8)

            behavior nested : (p: Pair) -> Bool
            let nested (p) = (p.x > 0 || p.y > 1) && p.y < 5
            """;

    /** The same conditions, as Java reads them. */
    private static final Map<String, BiPredicate<Integer, Integer>> MEANS = Map.of(
            "simple", (x, y) -> x > 0,
            "both", (x, y) -> x > 0 && y > 10,
            "either", (x, y) -> x > 0 || y > 10,
            "affineSum", (x, y) -> x + 2 * y <= 7,
            "withACall", (x, y) -> x > 0 && Math.max(y, 3) > 10,
            "withAnUnreadCall", (x, y) -> x > 0 && Math.floorMod(y, x) > 1,
            "product", (x, y) -> 2 * x * x > 8,
            "productThroughACall", (x, y) -> 2 * x * x > 8,
            "nested", (x, y) -> (x > 0 || y > 1) && y < 5);

    /** What each behavior's body states, by the behavior and which way it comes out. */
    private static Map<String, Map<Boolean, List<OnTheWay>>> stated;

    @BeforeAll
    static void readTheModel() {
        Compilation compilation = ACompiledModel.answered(MODEL);
        stated = MEANS.keySet().stream().collect(Collectors.toUnmodifiableMap(each -> each,
                each -> Map.of(true, List.copyOf(read(compilation, each, true)),
                        false, List.copyOf(read(compilation, each, false)))));
    }

    /**
     * What {@code behavior}'s body states, coming out {@code holding}.
     *
     * <p>A body that is one condition, so that what is asked here is the rule itself and not a walk
     * of a body that happens to reach it.
     */
    private static List<OnTheWay> stating(String behavior, boolean holding) {
        return stated.get(behavior).get(holding);
    }

    private static List<OnTheWay> read(Compilation compilation, String behavior,
                                       boolean holding) {
        String module = compilation.modules().get(0);
        Bodies.Elaborated checked = compilation.db().ask(new Bodies.Checked(module)).value();
        assertNotNull(checked, "the model under test compiles");
        Core body = checked.behaviorBodies().get(behavior);
        assertNotNull(body, () -> "the model under test writes " + behavior);
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        souther.compiler.inputs.InputDomain inputs =
                compilation.db().ask(new Adequacy.Inputs(module)).value().get(behavior);
        InputReads reads = InputReads.ofParameters(inputs.parameterReads(), inputs.declared(rules),
                checked.elementBindings().get(behavior),
                ValueDefinitions.of(checked.analysisBodies().get(behavior), rules.newtypes()),
                inputs.dependencies());
        InputReading read = inputs.reading(rules);
        return ReachingCuts.stating(Condition.of(body, reads, rules.symbols(), rules.newtypes(),
                new ConditionNumbering(module, behavior, ConditionOccurrence.Reading.DIVIDING)),
                read, holding,
                WhatConditionsState.of(read)).entries();
    }

    /** Whether {@code cut} holds where {@code x} and {@code y} stand at these values. */
    private static boolean holdsAt(TakenConstraint.Affine cut, int x, int y) {
        LinearForm<NumericTerm> form = cut.form();
        ExactRatio value = form.constant();
        for (Map.Entry<NumericTerm, ExactRatio> each
                : form.coefs().entrySet()) {
            String term = each.getKey().toString();
            assertTrue(term.endsWith("x") || term.endsWith("y"),
                    () -> "the cuts of this model are over its two positions: " + term);
            value = each.getValue().times(ExactRatio.of(term.endsWith("x") ? x : y))
                    .flatMap(value::plus).orNull();
        }
        int against = value.signum();
        return switch (cut.rel()) {
            case GE -> against >= 0;
            case GT -> against > 0;
            case LE -> against <= 0;
            case LT -> against < 0;
            case EQ -> against == 0;
            case NE -> against != 0;
        };
    }

    /**
     * Every cut taken in holds of every row that comes out that way.
     *
     * <p>Walked over the whole grid rather than sampled, so that a cut wrong by one is caught at the
     * value it is wrong at: the thresholds these conditions name are all inside it.
     */
    @Test
    void whatWasTakenInHoldsWhereverTheConditionComesOutThatWay() {
        for (String behavior : MEANS.keySet()) {
            for (boolean holding : List.of(true, false)) {
                // The arithmetic's, which is the vocabulary this model's conditions land in: every
                // position of it counts to a number. What a bound on an order that counts nothing
                // holds of is asked where such a model is written. A condition taken in for the run
                // to decide is no cut and narrows no region, so it is nothing to hold here.
                List<TakenConstraint.Affine> cuts = stating(behavior, holding).stream()
                        .filter(each -> each instanceof OnTheWay.TakenIn)
                        .map(each -> ((OnTheWay.TakenIn) each).demand())
                        .filter(RowDemand.Relational.class::isInstance)
                        .map(each -> ((RowDemand.Relational) each).constraint())
                        .map(TakenConstraint.Affine.class::cast)
                        .toList();
                for (int x = -4; x <= 13; x++) {
                    for (int y = -4; y <= 13; y++) {
                        if (MEANS.get(behavior).test(x, y) != holding) {
                            continue;   // this row does not come here, so nothing is claimed of it
                        }
                        for (TakenConstraint.Affine cut : cuts) {
                            int atX = x;
                            int atY = y;
                            assertTrue(holdsAt(cut, x, y),
                                    () -> behavior + " coming out " + holding + " does not state "
                                            + cut + ", which fails at x=" + atX + " y=" + atY);
                        }
                    }
                }
            }
        }
    }

    /**
     * And every shape of condition is answered for.
     *
     * <p>An empty answer is the one thing this may not come back with. A comparison at the top of a
     * body has nothing on the way to it and a comparison past a condition nothing could read has
     * something on the way that is not represented — said with an empty list, the two are one
     * answer, and the second is the one that costs an author a search they cannot account for.
     */
    @Test
    void everyShapeOfConditionIsAnsweredFor() {
        for (String behavior : MEANS.keySet()) {
            for (boolean holding : List.of(true, false)) {
                assertFalse(stating(behavior, holding).isEmpty(),
                        () -> behavior + " coming out " + holding + " says nothing at all");
            }
        }
    }

    /**
     * The two ways round a fork's operators say one of two things, and neither is approximated.
     *
     * <p>{@code A && B} coming out false says one of them failed and names neither. Taking either
     * would narrow a region on something no row here satisfies, so it is put on the way whole, at
     * the whole condition, as its two alternatives — each a way a row is looked for along — and
     * what every arriving row met is what it met along one of them.
     */
    @Test
    void anArmThatStatesOneOfTwoThingsIsOnTheWayAsItsAlternatives() {
        for (List<OnTheWay> stated : List.of(stating("both", false), stating("either", true))) {
            OnTheWay.OneOf several = assertInstanceOf(OnTheWay.OneOf.class,
                    assertOne(stated), () -> "one entry, at the whole condition: " + stated);
            assertEquals(2, several.alternatives().size(), () -> "an alternative per operand: "
                    + several);
            assertTrue(several.alternatives().stream().allMatch(each -> each.size() == 1
                            && each.getFirst() instanceof OnTheWay.TakenIn),
                    () -> "each operand taken in on its own alternative: " + several);
        }
        assertEquals(List.of(), whys("both", true), "and both operands are taken in the other way");
        assertEquals(List.of(), whys("either", false));
    }

    private static OnTheWay assertOne(List<OnTheWay> stated) {
        assertEquals(1, stated.size(), () -> "one entry: " + stated);
        return stated.getFirst();
    }

    /**
     * A comparison this reading could not turn into a cut says that, and says no more.
     *
     * <p>Not the answer the same comparison gets for drawing no line. That question is
     * {@link souther.compiler.check.UnreadComparison}'s and its answers are about boundaries: a
     * relation between two positions stops a line there and is carried here without trouble, and a
     * comparison of two constants comes back there as a form nothing reads when what is true of it
     * is that it constrains no position.
     */
    @Test
    void aComparisonItCouldNotTurnIntoACutSaysThatAndNoMore() {
        WhyNotTaken product = new WhyNotTaken.MeaningUnread(new WhyUnread.OutsideTheLinearFragment(
                NonAffineOperation.PRODUCT_OF_NON_CONSTANT_VALUES));
        assertEquals(List.of(product), whys("product", true));
        // The same product handed to an operation the library says answers what it was handed:
        // the call is where the reading stopped, and why is what stopped its argument.
        assertEquals(List.of(product), whys("productThroughACall", true));
        // The affine operand is taken in beside it: a conjunction coming out true says both, and
        // one of them being unreadable is no reason to lose the other.
        assertEquals(List.of(new WhyNotTaken.MeaningUnread(
                        new WhyUnread.NoFormOfWhatItAnswers(
                                new ValueName.Stdlib.Operation("Int", "floorMod")))),
                whys("withAnUnreadCall", true));
        assertEquals(1, stating("withAnUnreadCall", true).stream()
                .filter(each -> each instanceof OnTheWay.TakenIn).count());
    }

    /** What the walk declined, and why, in the order it met them. */
    private static List<WhyNotTaken> whys(String behavior, boolean holding) {
        return stating(behavior, holding).stream()
                .filter(each -> each instanceof OnTheWay.Declined)
                .flatMap(each -> ((OnTheWay.Declined) each).whys().stream())
                .toList();
    }
}
