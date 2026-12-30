package souther.compiler.inputs;

import souther.compiler.check.Carrier;
import souther.compiler.check.StatedComparison;
import souther.compiler.check.ComparisonClaim;
import souther.compiler.check.ComparisonPlacement;
import souther.compiler.core.Core;
import souther.compiler.numeric.Place;

import java.util.Optional;

/**
 * The number of the input a comparison of a body is about.
 *
 * <p>Which number, and not where the comparison puts it: that is what the comparison states, read
 * once for every reader of it, and a place worked out here off the other operand would be a second
 * account of it that finds less.
 */
public final class ComparedNumber {

    private ComparedNumber() {
    }

    /**
     * What one comparison of a body draws: the number, where the line falls on it, and what the
     * rule placed there.
     *
     * <p>Everything a line is, in one value, made where all of it is known. A reader handed the
     * reading and a {@code boolean} saying it draws a line still holds the parts that may be absent
     * and the classification of an operator that places nothing, and has to take them apart again —
     * so this is what such a reader is handed instead, and there is no state of it in which a line
     * is missing a part of itself.
     *
     * @param term   the position the line is on
     * @param at     where on its order the line falls
     * @param orders the order it is read and written back on
     * @param claim  what the rule placed there
     */
    public record DrawnLine(NumericTerm.FromOnePosition term, Place at, TermOrders orders,
                            ComparisonClaim claim) {

        public DrawnLine {
            // A line is drawn on a position's own number, which is the narrower kind of term, and
            // the orders say which number they are of. Refused here rather than carried into a
            // document that reads a line on one number against the order of another.
            orders.areOf(term);
        }
    }

    /**
     * The number {@code binary} is about, or null where it is no comparison or names no number of
     * this input at all.
     *
     * <p><b>The way in for a reader of any binary a walk met.</b> Not for one holding a recognised
     * comparison: it would arrive with what the operator placed and leave through a door that reads
     * the operator for itself, and the classification it was handed would be worked out a second
     * time. Such a reader asks {@link #lineOf}. Kept to this package so that the difference is
     * javac's to enforce rather than a habit — {@link ComparedNumbers} is the one way in from
     * outside, and what it reads is a body's binaries.
     */
    static NumericTerm of(Core.Binary binary, InputReading read, InputReads reads) {
        if (!(ComparisonPlacement.of(binary.op()) instanceof ComparisonClaim claim)) {
            return null;
        }
        OnASide side = sideOf(binary.left(), binary.right(), claim, read, reads);
        return side == null ? null : side.named().term();
    }

    /**
     * The line {@code comparison} draws on one position, or null where it draws none there.
     *
     * <p><b>The way in for a reader that has a comparison.</b> What the rule placed comes from the
     * comparison, so nothing here reads an operator, and there is no case for one that places
     * nothing — this answers with a line or with nothing, and never with a reading that has to be
     * asked what it is.
     *
     * <p>The same side and the same turn as {@link #of}, because which side a comparison is about
     * is one question. Answered here a second time, a rule written with the number on the right
     * would be about one position for a reader that came this way and another for one that came the
     * other.
     */
    public static DrawnLine lineOf(StatedComparison comparison, InputReading read,
                                   InputReads reads) {
        OnASide side = sideOf(comparison.left(), comparison.right(), comparison.claim(), read,
                reads);
        NumericTerm.FromOnePosition position =
                side == null ? null : side.named().term().atOnePosition();
        if (position == null || side.at() == null || side.named().orders() == null) {
            return null;
        }
        ComparisonClaim claim = comparison.claim();
        return new DrawnLine(position, side.at(), side.named().orders(),
                side.turned() ? claim.turned() : claim);
    }

    /**
     * Whether the number the line of {@code comparison} is drawn on is the one written on the right,
     * so that above the line is where the right side is above the left — or nothing where no line
     * is drawn on one number.
     *
     * <p>Asked of the reading {@link #lineOf} makes and not of the claim it hands over, which says
     * the same of a value singled out whichever side it was written on.
     */
    public static Optional<Boolean> writtenOnTheRight(StatedComparison comparison,
                                                      InputReading read, InputReads reads) {
        OnASide side = sideOf(comparison.left(), comparison.right(), comparison.claim(), read,
                reads);
        return side == null || side.at() == null ? Optional.empty() : Optional.of(side.turned());
    }

    /**
     * Which side of a binary the reading is about, and whether saying so turned the two round.
     *
     * <p>Whichever side draws a line, and the left where neither does and it names a number. A
     * number on the left that the right is not a value of is still the number the comparison is
     * about, unless the right is a number the left is a value of — then the line is on that one,
     * and the comparison is read turned round.
     */
    private static OnASide sideOf(Core one, Core other, ComparisonPlacement placed,
                                  InputReading read, InputReads reads) {
        OnASide left = onOneSide(one, other, false, placed, read, reads);
        if (left != null && left.at() != null) {
            return left;
        }
        OnASide right = onOneSide(other, one, true, placed, read, reads);
        return right != null && right.at() != null ? right : left != null ? left : right;
    }

    /**
     * What {@code side} names, or null where it names no number of this input.
     *
     * <p>Both sides are read where they stand. The number is what this reading says {@code side}
     * names, and the other side is the value it stands for here — a value given a name, a parameter
     * a helper was handed, a value the module declares — before the order is asked where it falls.
     * Read as written, a value behind a name would place no line where the same value written out
     * places one.
     *
     * <p>A case of an enumeration held equal to the value, or not, places nothing on the order the
     * cases are declared in: it asks which case the value is ({@link CaseCompared}), and the case
     * declared after it is no nearer to it than any other. The order is what an order relation
     * asks, and only that places a case on it.
     */
    private static OnASide onOneSide(Core side, Core other, boolean turned,
                                     ComparisonPlacement placed, InputReading read,
                                     InputReads reads) {
        Named named = namedBy(side, read, reads);
        if (named == null) {
            return null;
        }
        Carrier order = named.orders() == null ? null : named.orders().answered();
        boolean placesOnTheOrder = order != null
                && !(order instanceof Carrier.Ordinal && placed instanceof ComparisonClaim.Singled);
        return new OnASide(named, placesOnTheOrder
                ? order.literalOf(reads.standingValue(other, read.symbols(), read.newtypes()),
                        read.symbols())
                : null,
                turned);
    }

    /** One side's number, where the other side falls on its order, and whether reading it this way
     *  put the two round the other way. */
    private record OnASide(Named named, Place at, boolean turned) { }

    /** The number an expression names together with the orders it is read and counted on, or null
     *  where it names none. */
    private static Named namedBy(Core e, InputReading read, InputReads reads) {
        NumericTerm term = InputNumber.ofAlone(e, read.domain(), reads, read.rules());
        if (term == null) {
            return null;
        }
        TermOrders orders = read.quantities().ordersOf(term);
        return new Named(term, orders == null || orders.answered() == null ? null : orders);
    }

    /** The number an expression names, and what it is counted on where this reading puts an order
     *  under it. Both, because a comparison may name a number the reading orders by nothing. */
    private record Named(NumericTerm term, TermOrders orders) {

        private Named {
            if (orders != null) {
                orders.areOf(term);
            }
        }
    }
}
