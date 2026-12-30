package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Two readings of one value that found different things of it are one number of the form they are
 * put together in, which carries what either found.
 */
class AValueReadTwoDistancesIsOneNumberOfAFormTest {

    private static final LinearForm<Quantity> NOUGHT = LinearForm.constant(ExactRatio.ZERO);
    private static final Quantity STOPPED = value(0, Optional.of(new WhyUnread.NotArithmetic()));
    private static final Quantity NOT_FOLLOWED = value(0, Optional.empty());

    @Test
    void aValueLessItselfIsNought() {
        assertEquals(ExactAnswer.held(NOUGHT), less(STOPPED, NOT_FOLLOWED));
        assertEquals(ExactAnswer.held(NOUGHT), less(NOT_FOLLOWED, STOPPED));
    }

    @Test
    void soIsARemainderOfIt() {
        assertEquals(ExactAnswer.held(NOUGHT), less(remainder(STOPPED), remainder(NOT_FOLLOWED)));
    }

    /** A reader taking the value for one read to the end would be told so by the reading that did
     *  not follow it. */
    @Test
    void whatIsLeftCarriesTheStop() {
        ExactAnswer<LinearForm<Quantity>> twice = ExactAnswer.held(
                LinearForm.weighing(STOPPED, ExactRatio.of(2)));

        assertEquals(twice, FormsReadApart.sum(
                List.of(LinearForm.atom(STOPPED), LinearForm.atom(NOT_FOLLOWED))));
        assertEquals(twice, FormsReadApart.sum(
                List.of(LinearForm.atom(NOT_FOLLOWED), LinearForm.atom(STOPPED))));
    }

    @Test
    void twoValuesAreTwoNumbers() {
        Quantity other = value(1, Optional.empty());

        assertEquals(LinearForm.atom(STOPPED).minus(LinearForm.atom(other)),
                less(STOPPED, other));
    }

    private static ExactAnswer<LinearForm<Quantity>> less(Quantity one, Quantity other) {
        return FormsReadApart.difference(LinearForm.atom(one), LinearForm.atom(other));
    }

    private static Quantity value(int binding, Optional<WhyUnread> madeOf) {
        return new Quantity.OfABinding(
                new BindingId(new BindingOwner.OfValue("demo", "f"), binding), List.of(), Type.INT,
                madeOf, Optional.empty());
    }

    private static Quantity remainder(Quantity of) {
        return new Quantity.RemainderOfADividend(ValueName.Stdlib.operation("Int", "floorMod"),
                LinearForm.atom(of), BigInteger.TWO);
    }
}
