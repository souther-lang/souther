package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Within one concluding a part nothing read is what stopped it: one stop is one part however often
 * it is concluded, and two stops are two parts however alike they are ({@link Conclusion}). And
 * whatever a step took of another, what that turned on is what it turns on.
 */
class APartNothingReadIsTheStopItWasMadeAtTest {

    private static final Derivation LINES_HOLD_AND_ROWS_DO_NOT = new Derivation.LinesWithoutRows(
            new Derivation.WrittenOut(true), new Derivation.WrittenOut(false));

    /** Two stops for one reason, of two conditions. */
    private static final Derivation ONE = stopped();
    private static final Derivation OTHER = stopped();

    private static final Derivation LINES_HOLD_AND_NOTHING_READ_THE_ROWS =
            new Derivation.LinesWithoutRows(new Derivation.WrittenOut(true), ONE);

    private static Derivation stopped() {
        return new Derivation.Stopped(new WhyUnread.NoMeasureOfItsSize(), false);
    }

    private static Derivation valueOf(int name) {
        return new Derivation.ATruthOfASubject(new DecisionSubject.AnInput(
                TermPath.of("items").element(), new ValueIdentity.OfAnElement(
                        new BindingId(new BindingOwner.OfValue("probe", "f"), name))), true);
    }

    /** Two ways given their totals in one reading turn on what the reading turns on, both. */
    @Test
    void whatTwoWaysTakeOfOneReadingTellsItsLinesFromItsRowsInBoth() {
        Derivation ways = new Derivation.Joined(ConditionJoin.BOTH, aWay(1), aWay(2));
        Conclusion rows = new Conclusion(Optional.empty());
        assertEquals(new Proposition.Always(false), rows.of(ways));
        assertEquals(new Proposition.Always(true), rows.drawingLines(ways).of(ways));
    }

    private static Derivation aWay(long kept) {
        return new Derivation.WithTheTotalsOfAWay(LINES_HOLD_AND_ROWS_DO_NOT,
                new Quantity.TheKeptTotal(1, false), List.of(),
                Optional.of(new Quantity.TheKeptTotal(2, true)), kept, false);
    }

    /** An arm of an arm is taken where two conditions hold, each of which nothing read. */
    @Test
    void theConditionsOfAnArmOfAnArmAreTwoWhereNothingReadEither() {
        Derivation read = new Derivation.AComparisonRead(Derivation.ComparisonReading.BY_A_LAW,
                new Relation.Affine(LinearForm.atom(new DecisionAtom.OfTheInput(
                        new NumericTerm.ValueOf(TermPath.of("x")))), Rel.GT), true,
                Derivation.AComparisonRead.Facing.NOTHING_WRITTEN);
        Derivation nothing = new Derivation.WrittenOut(true);
        Derivation choice = new Derivation.IfThenElse(ONE,
                new Derivation.IfThenElse(OTHER, read, nothing), nothing);
        Proposition reached = MeaningsOfABody.Meaning.relationsDownTheArmsOf(choice,
                new Conclusion(Optional.empty())).getFirst().reached();
        assertEquals(2, reached.partsHeld().size(), reached::spelledOut);
    }

    /** And so are the condition of an arm and what decides the way of a total read on it. */
    @Test
    void whereAWayIsTakenHoldsWhatDecidesItBesideWhereItIsRead() {
        Conclusion at = new Conclusion(Optional.empty());
        Derivation.WaysWrittenWhenAsked ways = new Derivation.WaysWrittenWhenAsked(
                new KeptWays(List.of(List.of(new KeptWays.Keep(0, true))), 1), Map.of(0, OTHER),
                new Derivation.WrittenOut(true), List.of(LinearForm.constant(ExactRatio.ONE)),
                new Quantity.TheKeptTotal(1, false), Optional.empty(), 0, Map.of(), false);
        ways.forEachWay(at, at.of(ONE), (taken, _) ->
                assertEquals(2, taken.get().partsHeld().size(), taken.get()::spelledOut));
    }

    /** Two values at one element's position are one stop, for the rows, for the lines and however
     *  often the meaning is asked for; and two statements of another value are two. */
    @Test
    void aStatementOfAnotherValueAtAPositionIsTheOnePartHoweverOftenItIsAsked() {
        Derivation how = new Derivation.Joined(ConditionJoin.BOTH, LINES_HOLD_AND_NOTHING_READ_THE_ROWS,
                new Derivation.Joined(ConditionJoin.BOTH, valueOf(1),
                        new Derivation.Joined(ConditionJoin.BOTH, valueOf(2), valueOf(3))));
        Conclusion at = new Conclusion(Optional.empty());
        Proposition rows = at.meaningOf(how).states();
        Proposition lines = at.drawingLines(how).meaningOf(how).states();
        assertEquals(rows, at.meaningOf(how).states());
        assertNotEquals(rows, lines);
        assertEquals(3, lines.partsHeld().size(), lines::spelledOut);
        assertTrue(Set.copyOf(rows.partsHeld()).containsAll(lines.partsHeld()),
                () -> lines.spelledOut() + " of " + rows.spelledOut());
    }

    /** A total no number holds is one stop, though what decides the way it is of is told apart for
     *  the rows and for the lines, so that the ways are concluded for each. */
    @Test
    void aTotalNoNumberHoldsIsTheOnePartForTheRowsAndForTheLines() {
        Derivation ways = new Derivation.WaysWrittenWhenAsked(
                new KeptWays(List.of(List.of(new KeptWays.Keep(0, true)),
                        List.of(new KeptWays.Keep(0, true))), 1),
                Map.of(0, LINES_HOLD_AND_NOTHING_READ_THE_ROWS), new Derivation.WrittenOut(true),
                List.of(LinearForm.constant(ExactRatio.tenTo(1_000_000_000L)),
                        LinearForm.constant(ExactRatio.ONE)),
                new Quantity.TheKeptTotal(1, false), Optional.empty(), 0, Map.of(), false);
        Conclusion at = new Conclusion(Optional.empty());
        List<Integer> asked = numbersNotHeld(at.of(ways));
        assertEquals(1, asked.size());
        assertEquals(asked, numbersNotHeld(at.drawingLines(ways).of(ways)));
    }

    private static final ACarriedValue CARRIED = ACarriedValue.made();

    /** What tells the lines from the rows: something of its own, something supposed under it, and
     *  something whoever concludes it supposes, which the lines ask and the rows do not. */
    private static final List<Derivation> TELLING_LINES_FROM_ROWS = List.of(
            LINES_HOLD_AND_NOTHING_READ_THE_ROWS,
            new Derivation.LinesWithoutRows(new Derivation.Supposing(
                    new Derivation.WhatAWalkCarried(CARRIED), CARRIED, true), ONE),
            new Derivation.LinesWithoutRows(new Derivation.WhatAWalkCarried(CARRIED), ONE));

    /** What decides which way is taken, and what a reader asks of it, is no part of which total
     *  no number holds: few ways, written out as steps, and many, held to be written out. */
    @Test
    void aTotalNoNumberHoldsIsThePartOfItsWayWhateverDecidesTheWay() {
        for (int elements : new int[] {2, 7}) {
            for (Derivation first : TELLING_LINES_FROM_ROWS) {
                Conclusion at = new Conclusion(Optional.empty());
                Derivation ways = keptApart(elements, first);
                for (Conclusion each : List.of(at, at.supposing(CARRIED, true))) {
                    List<Integer> rows = numbersNotHeld(each.of(ways));
                    List<Integer> lines = numbersNotHeld(each.drawingLines(ways).of(ways));
                    assertFalse(lines.isEmpty());
                    assertTrue(rows.containsAll(lines), () -> lines + " of " + rows);
                }
                assertTrue(Collections.disjoint(numbersNotHeld(at.of(ways)),
                        numbersNotHeld(at.of(keptApart(elements, first)))));
            }
        }
    }

    /** What a step is given up as is one part for the rows and for the lines, and another for each
     *  way of supposing what the step can turn on, whichever of the two is what turns on it. */
    @Test
    void aStepGivenUpIsThePartOfTheStepUnderWhatItCanTurnOn() {
        Conclusion at = new Conclusion(Optional.empty());
        Derivation ways = keptApart(7, TELLING_LINES_FROM_ROWS.getLast());
        Set<Proposition> parts = new HashSet<>();
        for (Conclusion each : List.of(at, at.supposing(CARRIED, true),
                at.supposing(CARRIED, false))) {
            Proposition rows = givenUpAs(each.of(ways));
            assertEquals(rows, givenUpAs(each.drawingLines(ways).of(ways)));
            assertTrue(parts.add(rows), rows::spelledOut);
        }
    }

    private static Proposition givenUpAs(Proposition stated) {
        return assertInstanceOf(Proposition.OfTheWays.class, stated).ways().pastTheParts();
    }

    /** Elements each kept by a truth of its own, the first by {@code first}, whose total no number
     *  holds where the first is kept beside another. */
    private static Derivation keptApart(int elements, Derivation first) {
        List<List<KeptWays.Keep>> keptBy = new ArrayList<>();
        Map<Integer, Derivation> conditions = new HashMap<>();
        List<LinearForm<Quantity>> forms = new ArrayList<>();
        for (int i = 0; i < elements; i++) {
            keptBy.add(List.of(new KeptWays.Keep(i, true)));
            conditions.put(i, i == 0 ? first : new Derivation.ATruthOfASubject(
                    new DecisionSubject.AnInput(TermPath.of("t" + i)), true));
            forms.add(LinearForm.constant(
                    i == 0 ? ExactRatio.tenTo(1_000_000_000L) : ExactRatio.ONE));
        }
        return new Derivation.WaysWrittenWhenAsked(new KeptWays(keptBy, elements), conditions,
                new Derivation.WrittenOut(true), forms, new Quantity.TheKeptTotal(1, false),
                Optional.empty(), 0, Map.of(), false);
    }

    /** Which parts of {@code stated} nothing read because a number is not held. */
    private static List<Integer> numbersNotHeld(Proposition stated) {
        if (stated instanceof Proposition.OfTheWays ways) {
            return numbersNotHeld(ways.written());
        }
        return stated instanceof Proposition.Unread unread
                ? unread.why() instanceof WhyUnread.ANumberNotHeld ? List.of(unread.ordinal())
                        : List.of()
                : stated.partsHeld().stream().flatMap(each -> numbersNotHeld(each).stream())
                        .distinct().toList();
    }

    /** A step made out of another is the one step to whoever goes into that one, so what it was
     *  concluded as is found by a reader that walks the derivation. */
    @Test
    void whoeverGoesIntoAStepGoesIntoTheStepsItWasConcludedFrom() {
        Derivation ways = new Derivation.WaysWrittenWhenAsked(
                new KeptWays(List.of(List.of(new KeptWays.Keep(0, true))), 1), Map.of(0, ONE),
                new Derivation.WrittenOut(true), List.of(LinearForm.constant(ExactRatio.ONE)),
                new Quantity.TheKeptTotal(1, false), Optional.empty(), 0, Map.of(), false);
        Derivation equal = new Derivation.SomeElementEqualToAKey(
                NumericTerm.OccurrencesOfAKey.of(new RunSource.FlattenedOccurrences(
                        TermPath.of("items").element().element()), TermPath.of("key")));
        for (Derivation each : List.of(ways, equal)) {
            Set<Derivation> concluded = Collections.newSetFromMap(new IdentityHashMap<>());
            concluded.addAll(new Conclusion(Optional.empty()).everyStepOf(each).keySet());
            assertTrue(concluded.containsAll(WrittenLines.premisesOf(each)), each::toString);
        }
    }

    /** What a step made of the rest goes into, the rest goes into: compared, hashed or written out
     *  with it, ways kept by ways would be gone into twice as often for each one inside another. */
    @Test
    void aStepMadeOfTheRestIsNoPartOfWhichStepHoldsIt() {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            Derivation one = keptByWays(40);
            Derivation other = keptByWays(40);
            assertEquals(one, other);
            assertEquals(one.hashCode(), other.hashCode());
            assertEquals(one.toString(), other.toString());
        });
    }

    /** The ways an element is kept, kept by the ways another is, {@code deep} times over. */
    private static Derivation keptByWays(int deep) {
        Derivation at = ONE;
        for (int i = 0; i < deep; i++) {
            at = new Derivation.WaysWrittenWhenAsked(
                    new KeptWays(List.of(List.of(new KeptWays.Keep(0, true))), 1), Map.of(0, at),
                    new Derivation.WrittenOut(true), List.of(LinearForm.constant(ExactRatio.ONE)),
                    new Quantity.TheKeptTotal(1, false), Optional.empty(), 0, Map.of(), false);
        }
        return at;
    }
}
