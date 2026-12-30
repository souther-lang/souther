package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ReadersOfAGraph;
import souther.compiler.collect.EachPairOnce;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.CompoundSamples;
import souther.compiler.meaning.WhyNotTaken;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.types.ModelOccurrences;
import souther.test.ClosedWorldContract;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every reader of the conditions on a way asks each condition once, however many alternatives hold
 * it.
 *
 * <p>A condition of several ways holds the conditions of its alternatives, and a name used twice
 * puts one in two of them, so the conditions on a way are a graph and the ways down a chain of
 * them are two to its length ({@link ReadersOfAGraph}). Asked of a chain of conditions each holding
 * the one before it in both alternatives, as a way and as a condition, and of counts each holding
 * it on both sides of the statement counted, which are the conditions that hold conditions.
 */
@ClosedWorldContract
class EveryReaderOfAWayAsksEachConditionOnceTest {

    /** Readers whose work is the ways down, which is what they are for. */
    private static final Map<String, String> BY_THEIR_NATURE = Map.of(
            "WayToTheBorder.toString", "the text of the way, as long as the ways down to its parts");

    /** Readers that answer on the chain of the kind named, so that finding none is not a pass. */
    private static final Set<String> MUST_ANSWER = Set.of(
            "SaidOnTheWay.retold on counts" + ReadersOfAGraph.BESIDE_ONE_ALIKE,
            "SaidOnTheWay$Filing.each on counts",
            "ElementsOnTheWay.namedIn on counts",
            "ElementsOnTheWay.carried on counts" + ReadersOfAGraph.BESIDE_ONE_ALIKE,
            "WayToTheBorder.positionsOf on counts",
            "WayToTheBorder.turnsOn on choices of relations",
            "DecisionPath.takenIn on choices of relations");

    private static ConditionOccurrence condition(String mine, int which) {
        return new ConditionOccurrence(mine, ConditionOccurrence.Reading.DECIDING, which);
    }

    private static ConditionReportAnchor anchor(String mine, int which) {
        return new ConditionReportAnchor.WhereTheReadingMetIt("example.ruled",
                condition(mine, which));
    }

    private static OnTheWay.Declined declined(String mine, int which) {
        return new OnTheWay.Declined(condition(mine, which), anchor(mine, which),
                new WhyNotTaken.OutsideDomain(WhyNotTaken.DomainLimit.A_QUANTITY_ON_NO_ORDER));
    }

    /** Each condition of {@code mine} holds the one before it in both alternatives, and its own in
     *  one. */
    private static OnTheWay chainOf(String mine, int length) {
        OnTheWay held = declined(mine, 0);
        for (int at = 1; at <= length; at++) {
            held = OnTheWay.OneOf.of(condition(mine, at), anchor(mine, at),
                    List.of(List.of(held), List.of(held, declined(mine, at))), Optional.empty());
        }
        return held;
    }

    /** The same of {@code relations}, which a reader looking for what is not known does not stop
     *  at. */
    private static OnTheWay choicesOfRelations(String mine, int length) {
        OnTheWay held = aRelation(mine, 0);
        for (int at = 1; at <= length; at++) {
            held = OnTheWay.OneOf.of(condition(mine, at), anchor(mine, at),
                    List.of(List.of(held), List.of(held, aRelation(mine, at))), Optional.empty());
        }
        return held;
    }

    /** Each count holds the condition before it as what its one statement asks on both sides. */
    private static OnTheWay counts(String mine, int length) {
        OnTheWay held = aRelation(mine, 0);
        for (int at = 1; at <= length; at++) {
            held = new OnTheWay.Counted(condition(mine, at), anchor(mine, at),
                    List.of(new OnTheWay.Counted.Statement(1, List.of(held), List.of(held))),
                    List.of(1), CompoundSamples.truth("counted" + at));
        }
        return held;
    }

    private static OnTheWay aRelation(String mine, int which) {
        return new OnTheWay.TakenIn(anchor(mine, which), new RowDemand.Relational(
                new TakenConstraint.Affine(LinearForm.atom(
                        new NumericTerm.ValueOf(TermPath.of("n" + which))), Rel.GT)),
                NamedElements.NONE);
    }

    private static ReadersOfAGraph.Chain chain(String label, ReadersOfAGraph.Making making) {
        return new ReadersOfAGraph.Chain(label, OnTheWay.class, making, Map.of(
                OnTheWay.class, () -> aRelation("beside", 0),
                SaidOnTheWay.class, () -> SaidOnTheWay.NONE,
                SaidOnTheWay.Filing.class, SaidOnTheWay.Filing::new,
                ModelOccurrences.class, () -> ModelOccurrences.NONE,
                ElementsNamed.class, () -> ElementsNamed.NONE,
                EachPairOnce.class, EachPairOnce::new,
                TermPath.class, () -> TermPath.of("a")));
    }

    @Test
    void noReaderOfTheConditionsOnAWayGoesDownEveryWayToThem() throws Exception {
        ReadersOfAGraph.Findings found = ReadersOfAGraph.askEach(List.of(
                chain("conditions", EveryReaderOfAWayAsksEachConditionOnceTest::chainOf),
                chain("choices of relations",
                        EveryReaderOfAWayAsksEachConditionOnceTest::choicesOfRelations),
                chain("counts", EveryReaderOfAWayAsksEachConditionOnceTest::counts),
                new ReadersOfAGraph.Chain("a way of conditions", WayToTheBorder.class,
                        (mine, length) -> new WayToTheBorder(List.of(chainOf(mine, length))))),
                BY_THEIR_NATURE);

        assertEquals(List.of(), found.slow());
        assertEquals(List.of(), found.unanswered(MUST_ANSWER));
        assertEquals(List.of(), ReadersOfAGraph.goingInAgain(
                chain("counts", EveryReaderOfAWayAsksEachConditionOnceTest::counts), Map.of()));
    }

    /** Counts one inside another, as deep as the statements a derivation concludes are, on the
     *  stack the compiler is run with. */
    @Test
    void everyReaderGoesAsDeepAsWhatADerivationConcludesAsks() throws Exception {
        ReadersOfAGraph.Depths found = ReadersOfAGraph.askDeep(
                chain("counts", EveryReaderOfAWayAsksEachConditionOnceTest::counts),
                CompositionBudget.PARTS_A_DERIVATION_CONCLUDES.maximum() - 1, 4L << 20, Map.of());

        assertEquals(Set.of(), found.ranOut());
        assertEquals(List.of(), found.unanswered(Set.of("WayToTheBorder.turnsOn on counts")));
    }
}
