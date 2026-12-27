package souther.compiler.partition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import souther.compiler.check.Carrier;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

/**
 * Where every remainder of one demand disagrees with the choice made for the demand before it, that
 * choice is given up and the next one is tried, and where there is no next one there is no number.
 */
class RemaindersThatDisagreeLeaveNoNumberTest {

    @Test
    void aNumberThatIsOddLeavesNoTwoOfFour() {
        assertEquals(new RemainderSolutions.Answer.NoneThere(), solved(leaving(2, 1), leaving(4, 2)));
    }

    @Test
    void theNextRemainderIsTriedWhereTheFirstAgreesWithNone() {
        assertEquals(new RemainderSolutions.Answer.Found(BigInteger.ONE),
                solved(new RemainderSolutions.Demand(BigDecimal.valueOf(3),
                        new NumericSet.AwayFrom(List.of(Count.of(2))), null), leaving(6, 1)));
    }

    private static RemainderSolutions.Demand leaving(long divisor, long remainder) {
        Place wanted = Count.of(remainder);
        return new RemainderSolutions.Demand(BigDecimal.valueOf(divisor),
                new NumericSet.At(wanted), null);
    }

    private static RemainderSolutions.Answer solved(RemainderSolutions.Demand... demands) {
        return RemainderSolutions.solve(List.of(demands),
                new RemainderSolutions.Value(NumericDomain.Bounds.OPEN, null, at -> false),
                new Carrier.Whole());
    }
}
