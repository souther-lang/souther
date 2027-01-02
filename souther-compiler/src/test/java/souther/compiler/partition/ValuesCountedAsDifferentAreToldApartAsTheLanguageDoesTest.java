package souther.compiler.partition;

import souther.compiler.DefaultStdlib;
import souther.compiler.TestDay;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.Symbols;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.numeric.Place;
import souther.compiler.observe.Limits;
import souther.compiler.observe.ObservedValue;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How many different values the elements meeting a statement hold is told by equality of their
 * observations only where that is the language's sameness, and a value it is not for may be one of
 * the others or another, so it is counted as one that is unread.
 *
 * <p>A decimal observed at two scales is one amount, which counting two of them would not say.
 */
class ValuesCountedAsDifferentAreToldApartAsTheLanguageDoesTest {

    private static final TermPath ELEMENTS = TermPath.of("xs");
    private static final DecisionSubject.AnInput VALUE =
            new DecisionSubject.AnInput(ELEMENTS.element());

    private static final Proposition ANY = new Proposition.Present(VALUE, true);

    @Test
    void valuesThatAreToldAreCountedOnceEach() {
        assertEquals(new AStatementAtARow.HowManyAtARow(2, 0, Set.of()),
                differentIn(new ObservedValue.Text("A"), new ObservedValue.Text("A"),
                        new ObservedValue.Text("B")));
    }

    @Test
    void aDecimalAtTwoScalesIsCountedOnce() {
        assertEquals(new AStatementAtARow.HowManyAtARow(1, 0, Set.of()),
                differentIn(new ObservedValue.Decimal(new BigDecimal("1.0")),
                        new ObservedValue.Decimal(new BigDecimal("1.00"))));
    }

    /** Two sequences holding the same in another order are one value as sets and two as lists. */
    @Test
    void whatIsOneValueByItsTypeOnlyIsCountedAsOneThatCouldBeTwo() {
        ObservedValue one = new ObservedValue.Integer(1);
        ObservedValue two = new ObservedValue.Integer(2);

        assertEquals(new AStatementAtARow.HowManyAtARow(1, 1, Set.of(ReadingGap.SAMENESS_NOT_TOLD)),
                differentIn(new ObservedValue.Sequence(List.of(one, two)),
                        new ObservedValue.Sequence(List.of(two, one))));
    }

    /** And where the row is read as what its positions are declared as, the order of a list tells
     *  two apart and the order of a set does not. */
    @Test
    void sequencesInARowThatSaysTheirTypeAreCountedAsThatTypeTellsThem() {
        ObservedValue one = new ObservedValue.Integer(1);
        ObservedValue two = new ObservedValue.Integer(2);
        ObservedValue held = new ObservedValue.Sequence(List.of(
                new ObservedValue.Sequence(List.of(one, two)),
                new ObservedValue.Sequence(List.of(two, one))));
        RuleReadingContext reading = RuleReadingContext.unshared(
                RuleReadings.ofNoClauseFiled(Symbols.none(DefaultStdlib.get())),
                ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);

        assertEquals(new AStatementAtARow.HowManyAtARow(2, 0, Set.of()),
                differentIn(ElementValues.alone(ELEMENTS, Type.list(Type.list(Type.INT)), held,
                        reading)));
        assertEquals(new AStatementAtARow.HowManyAtARow(1, 0, Set.of()),
                differentIn(ElementValues.alone(ELEMENTS, Type.list(Type.set(Type.INT)), held,
                        reading)));
    }

    /** What stopped a value is said, and not that its sameness is not told: a wider run reads it
     *  whole, and nothing wider tells the sameness of a decimal. */
    @Test
    void aValueThatWasNotReadInFullIsSaidAsThatAndNotAsNotBeingToldTheSameness() {
        for (ObservedValue stopped : List.of(
                new ObservedValue.Unknown("nothing read it"),
                new ObservedValue.Truncated(Limits.DEFAULT.nodesFigure()))) {
            AStatementAtARow.HowManyAtARow counted =
                    differentIn(new ObservedValue.Text("A"), stopped);

            assertEquals(1, counted.meet());
            assertTrue(counted.why().contains(ReadingGap.ofAComparisonOf(stopped)),
                    () -> "what stopped it is said: " + counted);
            assertFalse(counted.why().contains(ReadingGap.SAMENESS_NOT_TOLD),
                    () -> "and not that its sameness is not told: " + counted);
        }
    }

    private static AStatementAtARow.HowManyAtARow differentIn(ObservedValue... held) {
        return differentIn(new Elements(List.of(held)));
    }

    private static AStatementAtARow.HowManyAtARow differentIn(BorderQuantity.Observation row) {
        return AStatementAtARow.of(ANY, "f", null).howManyIn(ELEMENTS,
                Optional.of(new Quantity.TheValue.AtAPlace(VALUE)), Optional.empty(), row);
    }

    /** A row whose container holds one element for each value. */
    private record Elements(List<ObservedValue> held) implements BorderQuantity.Observation {

        @Override
        public WalkResult<ObservationAtPoint> at(TermPath path) {
            return WalkResult.couldNotWalk();
        }

        @Override
        public WalkResult<List<ObservedValue>> everyValueAt(TermPath path) {
            throw new AssertionError("a count of different values reads one value of each element");
        }

        @Override
        public Place fixedAt(NumericTerm term) {
            return null;
        }

        @Override
        public WalkResult<List<BorderQuantity.Observation>> eachElementOf(TermPath container) {
            return WalkResult.reached(held.stream()
                    .<BorderQuantity.Observation>map(Element::new).toList());
        }
    }

    /** One element, holding the value at the place the element is read at. */
    private record Element(ObservedValue value) implements BorderQuantity.Observation {

        @Override
        public WalkResult<ObservationAtPoint> at(TermPath path) {
            return WalkResult.reached(new ObservationAtPoint.Value(value));
        }

        @Override
        public WalkResult<List<ObservedValue>> everyValueAt(TermPath path) {
            throw new AssertionError("a count of different values reads one value of each element");
        }

        @Override
        public Place fixedAt(NumericTerm term) {
            return null;
        }

        @Override
        public WalkResult<List<BorderQuantity.Observation>> eachElementOf(TermPath container) {
            return WalkResult.couldNotWalk();
        }
    }
}
