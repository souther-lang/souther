package souther.compiler.inputs;

import souther.compiler.check.Carrier;
import souther.compiler.check.StatedComparison;
import souther.compiler.check.ComparisonClaim;
import souther.compiler.check.ComparisonPlacement;
import souther.compiler.core.Core;
import souther.compiler.numeric.Place;
import souther.compiler.observe.ObservedValue;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * One binary of a body, said as the number it is about and what its operator places on that number.
 *
 * <p>The one reading of a comparison. Which number is compared, which side of it the comparison
 * keeps, and where the other side falls on that number's order are one answer and not three — a
 * reader that worked out any of them for itself would be reading the comparison a second time, and
 * two readings of one comparison are two answers as soon as they are asked under different bindings.
 *
 * <p><b>The place is on the number's order, and never on the position's.</b>
 * {@code Time.minute(slot.at) >= 30} names thirty on the order minutes are counted on; what stands
 * at {@code slot.at} is a time, and half past midnight is what that thirty would be there. The two
 * coincide only where the number is what the position holds.
 *
 * @param term   the number the comparison is about. A number over a run of values is one of these
 *               too: it is what the comparison is about, and it is answered by no single position
 * @param orders the order the number is written on and the one it is counted on, or null where
 *               nothing puts an order under it
 * @param placed what the comparison says of the values either side of {@link #at}, turned round
 *               where the number was written on the right. The wide classification, because what
 *               reaches this reading is any binary a walk met: an arithmetic operator names numbers
 *               too and places nothing on them
 * @param at     where the other side falls on the number's order, or null where it is not a value
 *               that order writes — another position, a value this compiler does not place
 * @param against the number of this input the other side names, where it names one: the second
 *                of two positions held against each other. Null where the other side is a value
 *                or names no number here
 */
public record ComparedNumber(NumericTerm term, TermOrders orders, ComparisonPlacement placed,
                             Place at, NumericTerm against) {

    public ComparedNumber {
        // The orders say which number they are of, and the number is held here as well because a
        // comparison may name one this reading puts no order under. Where there are orders, the two
        // are one thing said twice, and the second is refused here.
        if (orders != null) {
            orders.areOf(term);
        }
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
     * What {@code binary} says, or null where it names no number of this input at all.
     *
     * <p><b>The way in for a reader of any binary a walk met.</b> Not for one holding a recognised
     * comparison: it would arrive with what the operator placed and leave through a door that reads
     * the operator for itself, and the classification it was handed would be worked out a second
     * time. Such a reader asks {@link #lineOf}. Kept to this package so that the difference is
     * javac's to enforce rather than a habit — {@link ComparedNumbers} is the one way in from
     * outside, and what it reads is a body's binaries.
     *
     * <p>What is answered here is layered: the number always, and the place and the side only where
     * the other operand is a value the number's order writes. A reader wanting a line asks for one
     * ({@link #line}); a reader wanting to know what the decision is about takes the number and
     * needs no more.
     */
    static ComparedNumber of(Core.Binary binary, InputReading read, InputReads reads) {
        ComparisonPlacement placed = ComparisonPlacement.of(binary.op());
        OnASide side = sideOf(binary.left(), binary.right(), placed, read, reads);
        if (side == null) {
            return null;
        }
        // The other side as a number only where it is no value the order writes: a value placed
        // on the order is the line, and asked as a number it would be the same side twice.
        Named other = side.at() != null ? null
                : namedBy(side.turned() ? binary.left() : binary.right(), read, reads);
        // Turned round as what it states and not as the operator it would have been written with:
        // which side a number stands on is how the source was spelled, and what the rule places is
        // read off the operator once.
        return new ComparedNumber(side.named().term(), side.named().orders(),
                side.turned() ? placed.turned() : placed, side.at(),
                other == null ? null : other.term());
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
        return new OnASide(named, placesOnTheOrder ? placeOf(other, order, read, reads) : null,
                turned);
    }

    /** Where {@code value} falls on {@code order}: the place it writes, or the place of the number
     *  it is worked out to be where it is written as arithmetic on numbers written down. */
    private static Place placeOf(Core value, Carrier order, InputReading read, InputReads reads) {
        Place written = order.literalOf(
                reads.standingValue(value, read.symbols(), read.newtypes()), read.symbols());
        if (written != null) {
            return written;
        }
        return switch (reads.folded(value, read.symbols(), read.newtypes()).orElse(null)) {
            case Long whole -> order.placeOf(new ObservedValue.Integer(whole));
            case BigDecimal decimal -> order.placeOf(new ObservedValue.Decimal(decimal));
            case null, default -> null;
        };
    }

    /** One side's number, where the other side falls on its order, and whether reading it this way
     *  put the two round the other way. */
    private record OnASide(Named named, Place at, boolean turned) { }

    /** The number this is about where one position answers it, and null where none does. */
    public NumericTerm.FromOnePosition atOnePosition() {
        return term.atOnePosition();
    }

    /**
     * Where this says a line falls, or null where it says no line falls anywhere.
     *
     * <p>All of it together, because a line is all of it. A comparison naming a number over a run
     * divides no position; one whose other side is another position states how far two of them
     * stand apart and is read elsewhere; one whose other side is a value the order does not write
     * is a rule this compiler did not read; and an operator that placed nothing drew nothing.
     *
     * <p><b>The one narrowing, and it hands over what it established.</b> This is where a reading
     * of any binary a walk met becomes a line, so it is where an operator that places nothing stops
     * — and every reader below takes {@link DrawnLine}, which has no case for one.
     */
    public DrawnLine line() {
        NumericTerm.FromOnePosition position = atOnePosition();
        if (at == null || orders == null || position == null) {
            return null;
        }
        return placed instanceof ComparisonClaim claim
                ? new DrawnLine(position, at, orders, claim) : null;
    }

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
