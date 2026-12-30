package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.ReadersOfAGraph;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.partition.CompositionBudget;
import souther.test.OnItsOwnStack;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * How much of the stack a statement inside another takes to read.
 *
 * <p>A derivation concludes a statement of up to
 * {@link CompositionBudget#PARTS_A_DERIVATION_CONCLUDES} parts, each of which may stand inside the
 * one before it, so a reading goes that deep. What a reading puts between a statement and its part
 * — a stream, a function handed to one that calls it — stands on the stack once for each of them,
 * and is what decides whether it gets there.
 *
 * <p>Asked two ways. The ways down the parts are counted in frames, which are the same whatever
 * the machine has compiled of them; and the readers themselves are handed a statement that deep.
 */
class AStatementAsDeepAsADerivationConcludesIsReadOnTheStackOfTheBuildTest {

    /** The stack the compiler is run with, whole. What a reading stands on is a fixed part, which
     *  the machine keeps free at the end of every stack, beside what each statement takes, so a
     *  part of the depth on the same part of the stack is another question. */
    private static final long STACK = 4L << 20;

    /**
     * How many parts the statements asked of come to: as many as a derivation concludes, a
     * statement being a part of itself. Those of one part each, which a count of one is
     * ({@link #counts}), stand that deep one inside another, and none stands deeper.
     */
    private static final int PARTS = CompositionBudget.PARTS_A_DERIVATION_CONCLUDES.maximum();

    /** What {@link #joins} adds each time: a conjunction, a disjunction, and a part beside in
     *  each. */
    private static final int PARTS_OF_ONE_JOINING = 4;

    /** The reading, what it says of a statement as the test hands it over and as it is written,
     *  and the way down the parts. */
    private static final int FRAMES_OF_ONE_STATEMENT = 4;

    /** Readers that go down the joins for themselves or build something of them, which are to
     *  answer: a reader that refused would be asked nothing of its depth. */
    private static final Set<String> MUST_ANSWER = Set.of(
            "Proposition.denied on joins", "Proposition.withTheValuesItHoldsCompared on joins",
            "CountsWrittenOut.writesNothingOutOf on joins", "WhereEachLineDecides.lifted on joins",
            "TheElementComesRound.in on joins", "TruthOutcomes.of on joins",
            "BorderQuantity$HowMany.said on joins", "Cutting.saysNothingOfAnElement on joins",
            "MeaningAssumptions.comparesOnlyNumbers on joins", "DemandReading.projected on joins",
            "DemandReading.heldBy on joins");

    /** The same of counts: those that go into a count and leave it one. */
    private static final Set<String> MUST_ANSWER_ON_COUNTS = Set.of(
            "AStatementAtARow.askable(Proposition) on counts",
            "AStatementAtARow.askableBesideItsRelations on counts",
            "AStatementAtARow.askableBesideItsRelationsAndItsStops on counts",
            "AStatementAtARow.turnsOnWhatWasNotRead on counts",
            "CountsWrittenOut.writesNothingOutOf on counts",
            "WhereEachLineDecides.lifted on counts", "WhereEachLineDecides.assuming on counts",
            "WhereEachLineDecides.with on counts", "ReadThroughNames.atThePositions on counts");

    /** Readers that are not asked, with why: their time on a statement this deep goes elsewhere than
     *  into reading it down, or they cannot be asked with the statement alone. */
    private static final Map<String, String> NOT_FOR_THEIR_DEPTH = Map.of(
            "Proposition$SoManyHold.counting", "it is handed the weight of every statement beside it",
            "TheCaseALineDecidesIn$LaidOut.of", "it is handed the place of every part beside it",
            "TheCaseALineDecidesIn$LaidOut.lay", "it is handed the place of every part beside it",
            "WhereEachLineDecides.held", "the message of the error it throws names the statement",
            "DecisionCondition$AStatement.of", "it denies over and over, and denying is asked",
            "WhereEachLineDecides.heldAgainstItsDenial",
            "it joins what two readings come to, each of which is asked");

    /** Each way down the parts, as a reading that answers how deep the stack is at the innermost
     *  statement. */
    private static Map<String, ToIntFunction<Proposition>> waysDown() {
        Map<String, ToIntFunction<Proposition>> ways = new LinkedHashMap<>();
        ways.put("anyPart", stated -> deepest(stated, Proposition::anyPart, false));
        ways.put("everyPart", stated -> deepest(stated, Proposition::everyPart, true));
        ways.put("eachPart", stated -> deepest(stated, (each, again) -> {
            each.eachPart(again);
            return true;
        }, true));
        ways.put("sumOverParts", stated -> deepest(stated, Proposition::sumOverParts, 1L));
        ways.put("foldParts", stated -> deepest(stated, (each, again) ->
                each.foldParts(1, Math::max, again), 1));
        ways.put("overParts", stated -> deepest(stated, (each, again) -> {
            boolean all = true;
            for (boolean part : each.overParts(again)) {
                all &= part;
            }
            return all;
        }, true));
        ways.put("withEachPart", stated -> deepest(stated, Proposition::withEachPart, stated));
        ways.put("whereEachPartIs", stated -> deepest(stated, Proposition::whereEachPartIs,
                Optional.of(stated)));
        return ways;
    }

    private static <R> int deepest(Proposition stated, StatementReading.At<R> goingOn, R atALeaf) {
        int[] frames = {0};
        StatementReading.<R>over((each, again) -> {
            if (!each.partsHeld().isEmpty()) {
                return goingOn.of(each, again);
            }
            frames[0] = Math.max(frames[0],
                    StackWalker.getInstance().walk(all -> (int) all.count()));
            return atALeaf;
        }).read(stated);
        return frames[0];
    }

    @Test
    void onlyTheReadingAndTheWayDownStandBetweenAStatementAndItsPart() {
        Map<String, Integer> past = new LinkedHashMap<>();
        waysDown().forEach((way, framesAt) -> {
            int each = framesAt.applyAsInt(joins("s", 4)) - framesAt.applyAsInt(joins("s", 3));
            // A join of each kind is one level of this.
            if (each > 2 * FRAMES_OF_ONE_STATEMENT) {
                past.put(way, each);
            }
        });

        assertEquals(Map.of(), past, "frames for a conjunction in a disjunction");
    }

    /** Joins one inside another, of statements named {@code mine}. */
    private static Proposition joins(String mine, int times) {
        return inside(mine, times, held -> new Proposition.All(List.of(
                new Proposition.Any(List.of(held, CompoundSamples.truth(mine + "b"))),
                CompoundSamples.truth(mine + "c"))));
    }

    /** Counts one inside another, of a statement named {@code mine}. */
    private static Proposition counts(String mine, int times) {
        return inside(mine, times, held ->
                new Proposition.SoManyHold(List.of(held), List.of(1), List.of(1)));
    }

    private static Proposition inside(String mine, int times, UnaryOperator<Proposition> around) {
        Proposition held = CompoundSamples.truth(mine);
        for (int at = 0; at < times; at++) {
            held = around.apply(held);
        }
        return held;
    }

    /** Every reader there is, found and not listed, of a conjunction in a disjunction in turn. */
    @Test
    void everyReaderGoesAsDeepIntoJoinsAsADerivationConcludes() throws IOException {
        everyReaderAnswersOn("joins", (mine, length) -> joins(mine, length),
                (PARTS - 1) / PARTS_OF_ONE_JOINING, MUST_ANSWER);
    }

    /** Every reader there is, of a count of one statement in a count. */
    @Test
    void everyReaderGoesAsDeepIntoCountsAsADerivationConcludes() throws IOException {
        everyReaderAnswersOn("counts", (mine, length) -> counts(mine, length), PARTS - 1,
                MUST_ANSWER_ON_COUNTS);
    }

    private static void everyReaderAnswersOn(String label, ReadersOfAGraph.Making making,
                                             int length, Set<String> mustAnswer)
            throws IOException {
        ReadersOfAGraph.Depths found = ReadersOfAGraph.askDeep(chain(label, making), length,
                STACK, NOT_FOR_THEIR_DEPTH);

        assertEquals(Set.of(), found.ranOut());
        assertEquals(List.of(), found.unanswered(mustAnswer), "readers that were to answer and did"
                + " not (" + found.answered().size() + " answered, " + found.refused()
                + " refused)");
    }

    private static ReadersOfAGraph.Chain chain(String label, ReadersOfAGraph.Making making) {
        InputReading reading = CompoundSamples.reading();
        return new ReadersOfAGraph.Chain(label, Proposition.class, making, Map.of(
                DecisionSubject.class, () -> new DecisionSubject.AnInput(TermPath.of("a")),
                Proposition.class, () -> CompoundSamples.truth("beside"),
                InputReading.class, () -> reading,
                SearchRegion.class, () -> reading.quantities().region()));
    }

    /** What a reader gathers of a part is not gathered again for each statement the part is
     *  inside, which on a statement this deep is thousands of times. */
    @Test
    void noReaderGoesIntoAPartAgainForEachStatementItIsInside() throws IOException {
        String held = "a count written out is charged with its parts again inside each count it is"
                + " in, up to the figure its parts are held to and no further";
        Map<String, String> notAsked = new LinkedHashMap<>(NOT_FOR_THEIR_DEPTH);
        for (String each : List.of("CountsWrittenOut.of(Proposition)",
                "CountsWrittenOut.of(Proposition, boolean, Map)",
                "AnswerAsAnInput.ofTheRow(Proposition, Map)",
                "DemandReading.asked(Proposition, InputReading)",
                "WhatTheDeclarationsLeave.whetherRuledOut")) {
            notAsked.put(each, held);
        }

        assertEquals(List.of(), ReadersOfAGraph.goingInAgain(chain("counts",
                (mine, length) -> counts(mine, length)), notAsked));
    }

    /** The part innermost in the counts come out, which makes each count anew on the way back. */
    @Test
    void aCountIsMadeAnewAsDeepAsADerivationConcludes() {
        Proposition counts = counts("innermost", PARTS - 1);

        Throwable thrown = OnItsOwnStack.run("a part come out", STACK, () ->
                WhereEachLineDecides.with(counts, CompoundSamples.truth("innermost"), true));

        assertNull(thrown);
    }
}
