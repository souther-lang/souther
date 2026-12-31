package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Rel;
import souther.compiler.types.BinOp;
import souther.compiler.types.Type;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * A comparison of what a division leaves of a value that is a place moved by a number, read as a
 * comparison of what the division leaves of the place.
 *
 * <p>{@code Int.floorMod(x + 1, 7) == 0} is no number taken of {@code x}: the number taken of a
 * place is taken of what stands there, and what stands there is {@code x} and not one more. It is
 * exact all the same. Moving a value by {@code k} moves its remainder by {@code k}, round the
 * divisor, so with {@code r} the remainder of {@code x} and {@code d} the divisor, the remainder of
 * {@code x + k} is {@code r + k} below {@code d - k} and {@code r + k - d} from there — and any
 * comparison of it is the comparison of {@code r} each of those two stretches says, the one stretch
 * or the other. A value taken from a number instead, {@code k - x}, is {@code k - r} where {@code r}
 * is no more than {@code k} and {@code k - r + d} above it.
 *
 * <p>So what is handed over is a tree of comparisons of the remainder of the place itself
 * ({@link ConstantComparison}), and the reading that holds those is the reading of any remainder of
 * a place. Nothing here is a second account of a remainder: a number taken of a place is still taken
 * of the place, and what moved it is arithmetic round the call that is peeled off before the call is
 * asked. A name given the call is read through to the call, so a comparison of the name is this
 * same comparison; a path holds the stretches as the values of the place's remainder they leave.
 * Against another value the stretches are the same two, and on each the moved remainder is the
 * place's moved by a number, compared with the value ({@link Read.AgainstAValue}).
 *
 * <p>What it reads is the arithmetic that leaves a place a place: a sum or a difference with a
 * written number, however it is spelled and however many deep, which is arithmetic the library
 * states of its operations ({@link DischargeRules#operator}). A divisor below nought is not read —
 * it answers the other side of nought and the stretches above are not its. Whether the place is one
 * whose remainder is a number of the place is the caller's to ask: the remainder of a form of several
 * places is a number of its own, its moving part of its dividend, and no stretch of another.
 */
public final class RemainderOfAShiftedValue {

    private RemainderOfAShiftedValue() {}

    /**
     * What a comparison states of the remainder of the place a value is moved from.
     *
     * @param <E> the environment the remainder is read in
     */
    public sealed interface Read<E> {

        /** The call of the same operation over the place itself and the same divisor. */
        Core.PreservedCall remainder();

        /** The call as it is written, over the moved value: the one a run works out. */
        Core.PreservedCall moved();

        /** Where {@link #remainder} is read, which is where the place is. */
        E at();

        /**
         * Against a whole number the same on every run.
         *
         * @param statement what holds of {@code remainder} exactly where the comparison holds
         */
        record AgainstANumber<E>(Core.PreservedCall remainder, Core.PreservedCall moved, E at,
                                 ConstantComparison statement) implements Read<E> {

            public AgainstANumber {
                Objects.requireNonNull(remainder, "a remainder is of something");
                Objects.requireNonNull(moved, "and is written of a value moved");
                Objects.requireNonNull(at, "read somewhere");
                Objects.requireNonNull(statement, "and the comparison states something of it");
            }
        }

        /**
         * Against another value: on each stretch of the place's remainder, the moved remainder is
         * the place's moved by a number, and the comparison is of that against the value.
         *
         * @param written how the moved remainder stands to {@code other}
         * @param other   the other side, read where the comparison is and not where the remainder
         *                is
         * @param stretches the stretches, each with what the moved remainder is on it
         */
        record AgainstAValue<E>(Core.PreservedCall remainder, Core.PreservedCall moved, E at,
                                Rel written, Core other, List<Stretch> stretches)
                implements Read<E> {

            public AgainstAValue {
                Objects.requireNonNull(remainder, "a remainder is of something");
                Objects.requireNonNull(moved, "and is written of a value moved");
                Objects.requireNonNull(at, "read somewhere");
                Objects.requireNonNull(written, "stands some way");
                Objects.requireNonNull(other, "to something");
                stretches = List.copyOf(stretches);
                if (stretches.isEmpty()) {
                    throw new IllegalArgumentException("a remainder lies on some stretch");
                }
            }
        }
    }

    /**
     * The remainder {@code r} of the place from {@code from} to {@code to}, of the remainders
     * nought to {@code most}, where the moved remainder is {@code r + by}, or {@code by - r} where
     * {@code negated}.
     */
    public record Stretch(BigInteger from, BigInteger to, BigInteger most, BigInteger by,
                          boolean negated) {

        /** That {@code r} is on this stretch, said as little as says it. */
        public ConstantComparison within() {
            return ConstantComparison.both(ConstantComparison.of(Rel.GE, from, BigInteger.ZERO, most),
                    ConstantComparison.of(Rel.LE, to, BigInteger.ZERO, most));
        }

        /**
         * That the moved remainder stands {@code rel} to {@code against} on this stretch, as what
         * it says of {@code r} there.
         */
        ConstantComparison standing(Rel rel, BigInteger against) {
            return negated ? inStretch(rel.turned(),by.subtract(against), from, to, most)
                    : inStretch(rel, against.subtract(by), from, to, most);
        }
    }

    /**
     * What {@code comparison}, read in {@code at}, states of the remainder of the place one of its
     * sides is the remainder of a moved value of — or null where neither side is such a remainder,
     * or the divisor is no number above nought.
     */
    public static <E> Read<E> read(StatedComparison comparison, E at,
                                   TheSignOfAnOrder.Sides<E> sides) {
        for (boolean remainderFirst : List.of(true, false)) {
            Located<E> found = locate(comparison, at, sides, remainderFirst);
            if (found == null) {
                continue;
            }
            Moved<E> moved = Moved.of(found.division().dividend(), found.at(), sides);
            OfADivision<E> unmoved = moved == null ? null : found.division().over(moved);
            if (unmoved == null) {
                continue;
            }
            List<Stretch> stretches = stretchesOf(found.divisor(), moved);
            if (found.against() == null) {
                // The moving is written into the comparison as a number, so it has to be one the
                // language writes.
                return stretches.stream().allMatch(each -> each.by().bitLength() < Long.SIZE)
                        ? new Read.AgainstAValue<>(unmoved.call(), found.division().call(),
                                unmoved.at(), found.written(), found.other(), stretches)
                        : null;
            }
            ConstantComparison statement = statementOf(found.written(), found.against(), stretches);
            if (statement == null) {
                return null;
            }
            return new Read.AgainstANumber<>(unmoved.call(), found.division().call(),
                    unmoved.at(), statement);
        }
        return null;
    }

    /**
     * The stretches of the remainder of the place by {@code divisor}, each with what the remainder
     * moved by {@code moved} is there: below the turn the place's moved by the number, and from it
     * moved by the number less the divisor — or, taken from a number, the number less the place's,
     * and a divisor more above it. The one account of the stretches: a comparison against a number
     * is read over them ({@link #statementOf}) and a comparison against a value is written on them.
     */
    static List<Stretch> stretchesOf(BigInteger divisor, Moved<?> moved) {
        BigInteger most = divisor.subtract(BigInteger.ONE);
        BigInteger by = moved.by().mod(divisor);
        List<Stretch> out = new ArrayList<>();
        if (!moved.negated()) {
            BigInteger turn = divisor.subtract(by);
            out.add(new Stretch(BigInteger.ZERO, turn.subtract(BigInteger.ONE), most, by, false));
            if (by.signum() != 0) {
                out.add(new Stretch(turn, most, most, by.subtract(divisor), false));
            }
        } else {
            out.add(new Stretch(BigInteger.ZERO, by, most, by, true));
            if (by.compareTo(most) < 0) {
                out.add(new Stretch(by.add(BigInteger.ONE), most, most, by.add(divisor), true));
            }
        }
        return out;
    }

    /**
     * What a division by a whole number above nought leaves of a dividend, as the call of the
     * library's floor remainder that says it.
     *
     * @param <E> the environment the call is read in
     * @param call the call, its dividend as it was written
     * @param at where the call was applied, which is where its arguments are read
     * @param divisor the number the dividend is divided by
     */
    public record OfADivision<E>(Core.PreservedCall call, E at, BigInteger divisor) {

        public OfADivision {
            Objects.requireNonNull(call, "a remainder is of something");
            Objects.requireNonNull(at, "read somewhere");
            if (divisor == null || divisor.signum() <= 0) {
                throw new IllegalArgumentException("a remainder by a number above nought: "
                        + divisor);
            }
        }

        /** The value the division is of. */
        public Core dividend() {
            return call.args().getFirst();
        }

        /**
         * The same division of the place the dividend is moved from by a number — or null where the
         * dividend is no place moved by a number, or the divisor is no number the language writes.
         *
         * <p>Whether a comparison of this remainder is one of that remainder over a stretch
         * ({@link RemainderOfAShiftedValue#read}) is the caller's: it turns on whether the place's
         * remainder is a number of the place, which is no question of the arithmetic here.
         */
        public OfADivision<E> unmoved(TheSignOfAnOrder.Sides<E> sides) {
            Moved<E> moved = Moved.of(dividend(), at, sides);
            return moved == null ? null : over(moved);
        }

        /**
         * The same division of the place {@code moved} is moved from, read where the place is.
         *
         * <p>The divisor is written as the number it is. The place may be read where the names the
         * divisor was written in are not, and a number is the same wherever it is read.
         */
        private OfADivision<E> over(Moved<E> moved) {
            if (divisor.bitLength() >= Long.SIZE) {
                return null;
            }
            int divides = DefaultBoundOperationFacts.get()
                    .divisorOfAFloorRemainder(call.operation()).orElseThrow();
            List<Core> args = new ArrayList<>(call.args());
            args.set(0, moved.place());
            args.set(divides, new Core.Int(divisor.longValue(), Type.INT,
                    call.args().get(divides).pos()));
            return new OfADivision<>(new Core.PreservedCall(call.declared(), args, call.place(),
                    call.settled(), call.type(), call.pos()), moved.at(), divisor);
        }
    }

    /**
     * The floor remainder {@code value}, read in {@code at}, is — or null where it is no call of
     * one, or its divisor is no whole number above nought the same on every run.
     *
     * <p>Nothing of what the remainder is compared with is asked: which number a call is does not
     * turn on the comparison it is met in, nor on whether it is met in one at all.
     */
    public static <E> OfADivision<E> ofADivision(Core value, E at,
                                                 TheSignOfAnOrder.Sides<E> sides) {
        ValueStanding.ReadThrough<E> side = sides.standing(value, at);
        if (!(Core.withoutStanding(side.value()) instanceof Core.PreservedCall call)) {
            return null;
        }
        OptionalInt divides = DefaultBoundOperationFacts.get()
                .divisorOfAFloorRemainder(call.operation());
        if (divides.isEmpty() || call.args().size() <= divides.getAsInt()) {
            return null;
        }
        BigInteger divisor = wholeOn(sides, call.args().get(divides.getAsInt()), side.at());
        return divisor == null || divisor.signum() <= 0
                ? null : new OfADivision<>(call, side.at(), divisor);
    }

    /**
     * The floor remainder that one side of {@code comparison} is, and what the other side is as a
     * whole number — or null where this side is no such remainder ({@link #ofADivision}).
     */
    private static <E> Located<E> locate(StatedComparison comparison, E at,
                                         TheSignOfAnOrder.Sides<E> sides,
                                         boolean remainderFirst) {
        Core spelled = remainderFirst ? comparison.left() : comparison.right();
        OfADivision<E> division = ofADivision(spelled, at, sides);
        if (division == null) {
            return null;
        }
        Core other = remainderFirst ? comparison.right() : comparison.left();
        BigInteger against = wholeOn(sides, other, at);
        Rel written = (remainderFirst ? comparison.claim() : comparison.claim().turned())
                .statedRelation();
        return new Located<>(division, other, against, written);
    }

    /**
     * A floor remainder one side of a comparison is, with the other side, and the number that side
     * is where it is a whole one the same on every run.
     */
    private record Located<E>(OfADivision<E> division, Core other, BigInteger against,
                              Rel written) {

        E at() {
            return division.at();
        }

        BigInteger divisor() {
            return division.divisor();
        }
    }

    /**
     * What holds of the remainder {@code r} of the place, where the remainder of the moved value
     * stands {@code rel} to {@code against}: on each of {@code stretches}, what the comparison says
     * of {@code r} there, the one stretch or the other.
     *
     * <p>On a stretch the moved remainder is {@code r + by}, so the comparison is of {@code r}
     * against the number less {@code by}; taken from a number, it is {@code by - r}, and the
     * comparison is the other way round, of {@code r} against {@code by} less the number.
     */
    static ConstantComparison statementOf(Rel rel, BigInteger against, List<Stretch> stretches) {
        ConstantComparison out = null;
        for (Stretch each : stretches) {
            ConstantComparison here = each.standing(rel, against);
            out = out == null ? here : ConstantComparison.either(out, here);
        }
        return out;
    }

    /**
     * That the remainder is between {@code from} and {@code to} and stands {@code rel} to
     * {@code against}, said as little as says it.
     *
     * <p>A stretch the comparison already lies inside needs no saying — {@code r == 6} is
     * {@code r >= 6 && r == 6} — and one it cannot reach is no stretch at all. Said in full, a
     * comparison whose two halves part would be read as a conjunction of two lines, and the rows on
     * the near side of either would be rows the other half refuses: the single line it is, drawn
     * twice, owed none of the rows it was owed written without the moving.
     */
    private static ConstantComparison inStretch(Rel rel, BigInteger against, BigInteger from,
                                                BigInteger to, BigInteger most) {
        if (from.compareTo(to) > 0) {
            return new ConstantComparison.Settled(false);
        }
        // What the comparison holds of, as the runs of remainders it holds on within the range.
        List<BigInteger[]> holdsOn = new ArrayList<>();
        BigInteger below = against.subtract(BigInteger.ONE);
        BigInteger above = against.add(BigInteger.ONE);
        switch (rel) {
            case EQ -> holdsOn.add(new BigInteger[] {against, against});
            case GE -> holdsOn.add(new BigInteger[] {against, most});
            case GT -> holdsOn.add(new BigInteger[] {above, most});
            case LE -> holdsOn.add(new BigInteger[] {BigInteger.ZERO, against});
            case LT -> holdsOn.add(new BigInteger[] {BigInteger.ZERO, below});
            case NE -> {
                holdsOn.add(new BigInteger[] {BigInteger.ZERO, below});
                holdsOn.add(new BigInteger[] {above, most});
            }
        }
        boolean reaches = false;
        boolean insideAll = true;
        BigInteger covered = BigInteger.ZERO;
        for (BigInteger[] run : holdsOn) {
            BigInteger low = run[0].max(BigInteger.ZERO);
            BigInteger high = run[1].min(most);
            if (low.compareTo(high) > 0) {
                continue;
            }
            BigInteger meetLow = low.max(from);
            BigInteger meetHigh = high.min(to);
            if (meetLow.compareTo(meetHigh) <= 0) {
                reaches = true;
                covered = covered.add(meetHigh.subtract(meetLow)).add(BigInteger.ONE);
            }
            insideAll &= low.compareTo(from) >= 0 && high.compareTo(to) <= 0;
        }
        if (!reaches) {
            return new ConstantComparison.Settled(false);
        }
        ConstantComparison saying = ConstantComparison.of(rel, against, BigInteger.ZERO, most);
        if (insideAll) {
            return saying;
        }
        ConstantComparison stretch = ConstantComparison.both(
                ConstantComparison.of(Rel.GE, from, BigInteger.ZERO, most),
                ConstantComparison.of(Rel.LE, to, BigInteger.ZERO, most));
        boolean wholeStretch = covered.equals(to.subtract(from).add(BigInteger.ONE));
        return wholeStretch ? stretch : ConstantComparison.both(stretch, saying);
    }

    /** The whole number {@code e} is on every run where it is read at {@code at}, or null where it
     *  is no number or none that is whole. */
    private static <E> BigInteger wholeOn(TheSignOfAnOrder.Sides<E> sides, Core e, E at) {
        ExactRatio number = sides.constant(e, at);
        return number == null ? null : number.wholeOrNull();
    }

    /**
     * A place moved by a number: the value is {@code by} added to the place, or {@code by} less the
     * place where {@code negated}.
     *
     * @param place the expression that is no further sum or difference with a written number
     * @param at    where the place is read, the names it was reached through having been followed
     */
    record Moved<E>(Core place, E at, BigInteger by, boolean negated) {

        /**
         * The place {@code value} is moved from, peeled one sum or difference at a time and kept as
         * one number moved the one way or the other — or null where {@code value} is no moved place
         * at all, which is a place or something this does not take apart.
         */
        static <E> Moved<E> of(Core value, E at, TheSignOfAnOrder.Sides<E> sides) {
            Core place = value;
            BigInteger by = BigInteger.ZERO;
            boolean negated = false;
            boolean peeled = false;
            E here = at;
            while (true) {
                ValueStanding.ReadThrough<E> through = sides.standing(place, here);
                SumOrDifference arithmetic = SumOrDifference.of(through.value());
                if (arithmetic == null) {
                    break;
                }
                BigInteger left = wholeOn(sides, arithmetic.left(), through.at());
                BigInteger right = wholeOn(sides, arithmetic.right(), through.at());
                if (left != null == (right != null)) {
                    break;
                }
                here = through.at();
                BigInteger sign = negated ? BigInteger.ONE.negate() : BigInteger.ONE;
                if (!arithmetic.subtracts()) {
                    by = by.add(sign.multiply(left != null ? left : right));
                    place = left != null ? arithmetic.right() : arithmetic.left();
                } else if (right != null) {
                    by = by.subtract(sign.multiply(right));
                    place = arithmetic.left();
                } else {
                    by = by.add(sign.multiply(left));
                    negated = !negated;
                    place = arithmetic.right();
                }
                peeled = true;
            }
            return peeled ? new Moved<>(place, here, by, negated) : null;
        }
    }

    /** A sum or a difference of two expressions, however it was written. */
    private record SumOrDifference(Core left, Core right, boolean subtracts) {

        /** The sum or difference {@code e} is, as the operator wrote it or as the library's
         *  operation that computes the same, or null where it is neither. */
        static SumOrDifference of(Core standing) {
            Core e = Core.withoutStanding(standing);
            BinOp op = e instanceof Core.Binary written ? written.op()
                    : e instanceof Core.PreservedCall call ? DischargeRules.operator(
                            call.operation()) : null;
            if (op != BinOp.ADD && op != BinOp.SUB) {
                return null;
            }
            List<Core> operands = e instanceof Core.Binary written
                    ? List.of(written.left(), written.right()) : ((Core.PreservedCall) e).args();
            return operands.size() == 2
                    ? new SumOrDifference(operands.get(0), operands.get(1), op == BinOp.SUB) : null;
        }
    }
}
