package souther.compiler.check;

import souther.compiler.numeric.WholeForm;
import souther.compiler.types.ValueName;

import java.math.BigInteger;

/**
 * What a division leaves with its quotient floored, where the dividend is a form over whole numbers
 * and the divisor is a number written.
 *
 * <p>Of the dividend as arithmetic and not as it is spelled: {@code Int.floorMod(value, 7)} and
 * {@code Int.floorMod(value + 0, 7)} are one of these, and the days between a date and a written one
 * are a form over the date.
 *
 * @param operation the operation that answers the remainder
 * @param divisorAt which argument of it the divisor is
 * @param dividend  what is divided, over the whole numbers: whether a run gets through working it
 *                  out is no part of this
 * @param divisor   what it is divided by, with its sign and never nought
 */
record RemainderOfAForm<A>(ValueName operation, int divisorAt, WholeForm<A> dividend,
                           BigInteger divisor) {

    RemainderOfAForm {
        if (divisor.signum() == 0) {
            throw new IllegalArgumentException("a division by nought leaves nothing");
        }
    }
}
