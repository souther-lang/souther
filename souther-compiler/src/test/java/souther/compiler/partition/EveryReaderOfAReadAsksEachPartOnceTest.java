package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ReadersOfAGraph;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.CompoundSamples;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Proposition;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.types.ModelOccurrences;
import souther.test.ClosedWorldContract;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Every reader of what a condition asks of a row asks each part of it once, however many
 * alternatives hold it.
 *
 * <p>What a condition asks is one of several things where a name was used twice, so the reads are
 * a graph and the ways down a chain of them are two to its length ({@link ReadersOfAGraph}). Asked
 * of a chain of reads each holding the one before it in both alternatives, and of counts each
 * holding it on both sides of the statement counted, which are the reads that hold reads.
 */
@ClosedWorldContract
class EveryReaderOfAReadAsksEachPartOnceTest {

    /** Readers that cannot be asked with a read alone. */
    private static final Map<String, String> NOT_ASKED = Map.of(
            "DemandReading$OfEachRead.putTogether",
            "it is handed a read whose parts were put together before it");

    /** Readers that answer on the chain of the kind named, so that finding none is not a pass. */
    private static final Set<String> MUST_ANSWER = Set.of(
            "DemandReading$ReadOff.of on counts",
            "DemandReading$ReadOff.elementsOf on counts",
            "DemandReading$ReadOff.alike on counts" + ReadersOfAGraph.BESIDE_ONE_ALIKE,
            "DemandReading.waysOf(List, List, boolean, Some, InputReading) on choices of relations",
            "DemandReading.placesOfRelations on choices of relations",
            "DemandReading.heldOver(Read, SearchRegion) on choices of relations",
            "AnAnswerComposed.written(List) on choices of relations");

    /** Each read holds the one before it in both alternatives, and what {@code beside} says in
     *  one. A read carries no name, and nothing is kept by what a read is equal to. */
    private static DemandReading.Read choices(int length, IntFunction<DemandReading.Read> beside) {
        DemandReading.Read held = beside.apply(0);
        for (int at = 1; at <= length; at++) {
            held = new DemandReading.Read.OneOf(List.of(List.of(held),
                    List.of(held, beside.apply(at))), Optional.empty());
        }
        return held;
    }

    /** Each count holds the read before it as what its one statement asks on both sides. */
    private static DemandReading.Read counts(int length) {
        DemandReading.Read held = aRelation(0);
        for (int at = 1; at <= length; at++) {
            held = new DemandReading.Read.Counted(List.of(
                    new DemandReading.Read.Counted.Statement(1, List.of(held), List.of(held))),
                    List.of(1), CompoundSamples.truth("counted" + at));
        }
        return held;
    }

    /** A relation the declarations do not hold, which a reader looking for one that is held or
     *  is something else does not stop at. */
    private static DemandReading.Read aRelation(int at) {
        return new DemandReading.Read.Demands(new RowDemand.Relational(new TakenConstraint.Affine(
                new LinearForm<>(ExactRatio.of(at),
                        Map.of(new NumericTerm.ValueOf(TermPath.of("n")), ExactRatio.ONE)),
                Rel.GT)));
    }

    private static ReadersOfAGraph.Chain chain(String label, IntFunction<Object> of) {
        InputReading reading = CompoundSamples.reading();
        ConditionOccurrence condition =
                new ConditionOccurrence("f", ConditionOccurrence.Reading.DECIDING, 0);
        return new ReadersOfAGraph.Chain(label, DemandReading.Read.class,
                (_, length) -> of.apply(length), Map.ofEntries(
                Map.entry(DemandReading.Read.class, () -> new DemandReading.Read.Settled(true)),
                Map.entry(DemandReading.ReadOff.class, () -> new DemandReading.ReadOff(
                        DemandReading.OfEachRead.copies(Map.of(), ModelOccurrences.NONE),
                        DemandReading.OfEachRead.elements(Map.of(), ElementsNamed.NONE))),
                Map.entry(DemandReading.OfEachRead.class, () -> DemandReading.OfEachRead.copies(
                        Map.of(), ModelOccurrences.NONE)),
                Map.entry(Proposition.Some.class, () -> CompoundSamples.holding(
                        Proposition.Some.class, CompoundSamples.truth("met"), null,
                        new DecisionSubject.AnInput(TermPath.of("c")))),
                Map.entry(InputReading.class, () -> reading),
                Map.entry(SearchRegion.class, () -> reading.quantities().region()),
                Map.entry(ConditionOccurrence.class, () -> condition),
                Map.entry(ConditionReportAnchor.class,
                        () -> new ConditionReportAnchor.WhereTheReadingMetIt("m", condition)),
                Map.entry(SaidOnTheWay.Filing.class, SaidOnTheWay.Filing::new),
                Map.entry(Optional.class, Optional::empty)));
    }

    /** One statement read twice comes to two graphs that share no node and share each of their own
     *  as the other does, which are the reads a condition read again is compared by. */
    @Test
    void whatOneStatementAsksReadTwiceIsComparedWithoutGoingDownEveryWay() {
        InputReading reading = CompoundSamples.reading();
        Proposition counted = CompoundSamples.truth("a");
        for (int at = 0; at < 40; at++) {
            counted = new Proposition.SoManyHold(List.of(counted), List.of(1), List.of(1));
        }
        Proposition stated = counted;
        List<DemandReading.Read> one =
                DemandReading.projectedOff(null, stated, reading, ModelOccurrences.NONE).reads();
        List<DemandReading.Read> again =
                DemandReading.projectedOff(null, stated, reading, ModelOccurrences.NONE).reads();

        assertInstanceOf(DemandReading.Read.Counted.class, one.getFirst());
        assertNotSame(one.getFirst(), again.getFirst());
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertEquals(one, again));
    }

    @Test
    void noReaderOfWhatAConditionAsksGoesDownEveryWayToItsParts() throws Exception {
        ReadersOfAGraph.Findings found = ReadersOfAGraph.askEach(List.of(
                chain("choices of what is settled", length -> choices(length,
                        at -> new DemandReading.Read.Settled(at % 2 == 0))),
                chain("choices of relations", length -> choices(length,
                        EveryReaderOfAReadAsksEachPartOnceTest::aRelation)),
                chain("counts", EveryReaderOfAReadAsksEachPartOnceTest::counts)),
                NOT_ASKED);

        assertEquals(List.of(), found.slow());
        assertEquals(List.of(), found.unanswered(MUST_ANSWER));
        assertEquals(List.of(), ReadersOfAGraph.goingInAgain(
                chain("counts", EveryReaderOfAReadAsksEachPartOnceTest::counts), NOT_ASKED));
    }

    /** Counts one inside another, as deep as the statements a derivation concludes are, on the
     *  stack the compiler is run with. */
    @Test
    void everyReaderGoesAsDeepAsWhatADerivationConcludesAsks() throws Exception {
        ReadersOfAGraph.Depths found = ReadersOfAGraph.askDeep(
                chain("counts", EveryReaderOfAReadAsksEachPartOnceTest::counts),
                CompositionBudget.PARTS_A_DERIVATION_CONCLUDES.maximum() - 1, 4L << 20,
                NOT_ASKED);

        assertEquals(Set.of(), found.ranOut());
        assertEquals(List.of(), found.unanswered(Set.of("ReachingCuts.onTheWay on counts")));
    }
}
