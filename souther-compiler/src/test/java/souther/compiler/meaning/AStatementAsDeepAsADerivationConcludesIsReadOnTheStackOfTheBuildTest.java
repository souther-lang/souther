package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.DefaultStdlib;
import souther.compiler.ReadersOfAGraph;
import souther.compiler.TestDay;
import souther.compiler.carrier.Membership;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.Symbols;
import souther.compiler.check.TypeCardinality;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;
import souther.test.OnItsOwnStack;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    /** The stack the compiler is run with. */
    private static final long STACK = 4L << 20;

    private static final int DEPTH =
            CompositionBudget.PARTS_A_DERIVATION_CONCLUDES.maximum();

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

    /** Readers whose time on a statement this deep goes elsewhere than into reading it down. */
    private static final Map<String, String> NOT_FOR_THEIR_DEPTH = Map.of(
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
            for (Boolean _ : each.overParts(again)) {
                continue;
            }
            return true;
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
            int each = framesAt.applyAsInt(joins(4)) - framesAt.applyAsInt(joins(3));
            // A join of each kind is one level of this.
            if (each > 2 * FRAMES_OF_ONE_STATEMENT) {
                past.put(way, each);
            }
        });

        assertEquals(Map.of(), past, "frames for a conjunction in a disjunction");
    }

    private static Proposition inJoins(Proposition held) {
        return new Proposition.All(List.of(
                new Proposition.Any(List.of(held, CompoundSamples.truth("b"))),
                CompoundSamples.truth("c")));
    }

    private static Proposition inACount(Proposition held) {
        return new Proposition.SoManyHold(List.of(held), List.of(1), List.of(1));
    }

    private static Proposition joins(int times) {
        return inside(times, held -> inJoins(held));
    }

    private static Proposition inside(int times, UnaryOperator<Proposition> around) {
        Proposition held = CompoundSamples.truth("a");
        for (int at = 0; at < times; at++) {
            held = around.apply(held);
        }
        return held;
    }

    /** Every reader there is, found and not listed, of a conjunction in a disjunction in turn. */
    @Test
    void everyReaderGoesAsDeepIntoJoinsAsADerivationConcludes() throws IOException {
        InputReading reading = reading();
        ReadersOfAGraph.Chain joins = new ReadersOfAGraph.Chain("joins", Proposition.class,
                length -> joins(length), Map.of(
                        DecisionSubject.class,
                        () -> new DecisionSubject.AnInput(TermPath.of("a")),
                        Proposition.class, () -> CompoundSamples.truth("beside"),
                        InputReading.class, () -> reading,
                        SearchRegion.class, () -> reading.quantities().region()));

        Set<String> answered = new TreeSet<>();
        Set<String> ranOut = ReadersOfAGraph.runningOutOn(joins, DEPTH / 2, STACK,
                NOT_FOR_THEIR_DEPTH, answered);

        assertEquals(Set.of(), ranOut);
        Set<String> notAnswered = new TreeSet<>(MUST_ANSWER);
        notAnswered.removeAll(answered);
        assertEquals(Set.of(), notAnswered, "of the " + answered.size() + " that answered");
    }

    private static InputReading reading() {
        RuleReadingSource symbols =
                RuleReadings.ofNoClauseFiled(Symbols.none(DefaultStdlib.get()));
        RuleReadingContext context =
                RuleReadingContext.unshared(symbols, ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
        return InputDomain.of(List.of(new InputDomain.Parameter("a", null, Type.BOOL)), context,
                TypeCardinality.Counts.workedOutIn(context), Membership.none()).reading(symbols);
    }

    /** The readers that go into a count of statements and leave it a count. */
    @Test
    void aReaderGoesAsDeepIntoCountsAsADerivationConcludes() {
        DecisionSubject subject = new DecisionSubject.AnInput(TermPath.of("a"));
        Map<String, Consumer<Proposition>> readers = new LinkedHashMap<>();
        readers.put("counts written out", CountsWrittenOut::writesNothingOutOf);
        readers.put("quantifiers lifted", WhereEachLineDecides::lifted);
        readers.put("a part come out", stated ->
                WhereEachLineDecides.with(stated, CompoundSamples.truth("a"), true));
        readers.put("a subject assumed", stated ->
                WhereEachLineDecides.assuming(stated, subject, List.of()));
        readers.put("told at the positions", ReadThroughNames::atThePositions);
        Proposition counts = inside(DEPTH, held -> inACount(held));

        Set<String> ranOut = new TreeSet<>();
        readers.forEach((reader, read) -> {
            if (OnItsOwnStack.run(reader, STACK, () -> read.accept(counts)) != null) {
                ranOut.add(reader);
            }
        });

        assertEquals(Set.of(), ranOut);
    }
}
