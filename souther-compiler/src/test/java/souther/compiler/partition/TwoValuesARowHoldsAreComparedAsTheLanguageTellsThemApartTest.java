package souther.compiler.partition;

import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Proposition;
import souther.compiler.numeric.Place;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.values.Operand;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Two values a row holds are compared as the language tells values apart, and not as the
 * observations of them are written.
 *
 * <p>A decimal observed at two scales is one amount. A sequence is a list or a set by where it
 * stands, which an observation does not say, so two holding the same in another order are not told
 * to be one value or two; every other two are.
 */
class TwoValuesARowHoldsAreComparedAsTheLanguageTellsThemApartTest {

    private static final TermPath ONE = TermPath.of("a");
    private static final TermPath OTHER = TermPath.of("b");

    private static final TypeSymbol CODE = TypeSymbols.declared(new TypeKey("probe", "Code"));

    private static final AStatementAtARow.Answer NOT_TOLD =
            new AStatementAtARow.Answer.CouldNotTell(
            Set.of(ReadingGap.SAMENESS_NOT_TOLD));

    @Test
    void valuesWhoseFormIsTheirSamenessAreSaidToBeTheSameOrNot() {
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                text("A"), text("A"));
        assertBoth(AStatementAtARow.Answer.FAILS, AStatementAtARow.Answer.HOLDS,
                text("A"), text("B"));
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                new ObservedValue.Integer(1), new ObservedValue.Integer(1));
        assertBoth(AStatementAtARow.Answer.FAILS, AStatementAtARow.Answer.HOLDS,
                new ObservedValue.Integer(1), new ObservedValue.Integer(2));
    }

    @Test
    void aNewtypeIsTheSameWhereWhatItWrapsIs() {
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                wrapped(text("A")), wrapped(text("A")));
        assertBoth(AStatementAtARow.Answer.FAILS, AStatementAtARow.Answer.HOLDS,
                wrapped(text("A")), wrapped(text("B")));
    }

    @Test
    void aDecimalIsTheAmountItIsAtWhateverScale() {
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                decimal("1.0"), decimal("1.00"));
        assertBoth(AStatementAtARow.Answer.FAILS, AStatementAtARow.Answer.HOLDS,
                decimal("1.0"), decimal("1.01"));
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                wrapped(decimal("1.0")), wrapped(decimal("1.00")));
    }

    @Test
    void aMomentIsTheMomentItIsInWhateverSpelling() {
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                new ObservedValue.Temporal("16:00"), new ObservedValue.Temporal("16:00:00"));
        assertBoth(AStatementAtARow.Answer.FAILS, AStatementAtARow.Answer.HOLDS,
                new ObservedValue.Temporal("16:00"), new ObservedValue.Temporal("16:00:01"));
    }

    /** Only the order two sequences hold the same values in is what their type decides. */
    @Test
    void twoSequencesAreNotToldOnlyWhereTheyHoldTheSameInAnotherOrder() {
        ObservedValue oneThenTwo =
                sequence(new ObservedValue.Integer(1), new ObservedValue.Integer(2));
        ObservedValue twoThenOne =
                sequence(new ObservedValue.Integer(2), new ObservedValue.Integer(1));
        ObservedValue one = sequence(new ObservedValue.Integer(1));

        assertBoth(NOT_TOLD, NOT_TOLD, oneThenTwo, twoThenOne);
        assertBoth(NOT_TOLD, NOT_TOLD, wrapped(oneThenTwo), wrapped(twoThenOne));
        assertBoth(AStatementAtARow.Answer.HOLDS, AStatementAtARow.Answer.FAILS,
                oneThenTwo, oneThenTwo);
        assertBoth(AStatementAtARow.Answer.FAILS, AStatementAtARow.Answer.HOLDS, oneThenTwo, one);
    }

    @Test
    void whatWasNotReadInFullIsSaidAsThatAndNotAsNotBeingToldTheSameness() {
        ObservedValue stopped = new ObservedValue.Unknown("nothing read it");
        AStatementAtARow.Answer why = new AStatementAtARow.Answer.CouldNotTell(
                Set.of(ReadingGap.ofAComparisonOf(stopped)));

        assertBoth(why, why, stopped, text("A"));
        assertBoth(why, why, wrapped(stopped), wrapped(text("A")));
    }

    private static void assertBoth(AStatementAtARow.Answer same, AStatementAtARow.Answer denied,
                                   ObservedValue one, ObservedValue other) {
        Proposition stated = new Proposition.SameValue(new DecisionSubject.AnInput(ONE),
                new Operand.At<>(new DecisionSubject.AnInput(OTHER)), true);
        Map<TermPath, ObservationAtPoint> row = Map.of(
                ONE, new ObservationAtPoint.Value(one), OTHER, new ObservationAtPoint.Value(other));

        assertEquals(same, at(stated, row), "as stated: " + one + " and " + other);
        assertEquals(denied, at(stated.denied(), row), "denied: " + one + " and " + other);
    }

    private static ObservedValue text(String value) {
        return new ObservedValue.Text(value);
    }

    private static ObservedValue decimal(String value) {
        return new ObservedValue.Decimal(new BigDecimal(value));
    }

    private static ObservedValue wrapped(ObservedValue value) {
        return new ObservedValue.Constructed(CODE, Map.of("value", value));
    }

    private static ObservedValue sequence(ObservedValue... elements) {
        return new ObservedValue.Sequence(List.of(elements));
    }

    private static AStatementAtARow.Answer at(Proposition stated,
                                              Map<TermPath, ObservationAtPoint> walked) {
        return AStatementAtARow.of(stated, "f", null).at(new AnObservationOfAForm() {

            @Override
            public Place fixedAt(NumericTerm term) {
                return null;
            }

            @Override
            public WalkResult<ObservationAtPoint> at(TermPath path) {
                ObservationAtPoint there = walked.get(path);
                return there == null ? WalkResult.couldNotWalk() : WalkResult.reached(there);
            }

            @Override
            public WalkResult<List<ObservedValue>> everyValueAt(TermPath path) {
                throw new AssertionError("a sameness of two positions is not read over a run");
            }
        });
    }
}
