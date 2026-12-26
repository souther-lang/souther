package souther.compiler.check;

import souther.compiler.inputs.RepresentationBounds;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.numeric.WholeForm;
import souther.compiler.semantics.Arithmetic;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.semantics.TakenAs;
import souther.compiler.types.ValueName;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;
import java.util.function.Function;

/**
 * A number an operation answers of what stands at a place, and never what stands there.
 *
 * <p>{@link NumberAt} says which of the numbers at a place a subject is, and both kinds are one type
 * there because a reader that has to say what two readings of one name came to needs them under one
 * subject. This is the half an operation answers, and it is its own type because one order has one
 * owner: where the values at a position stop is the reading of ends' ({@link OrderedReading}), and
 * how long the string standing there is is another order this reading holds.
 *
 * <p><b>The rule is fixed by what can be built and not by a convention.</b> There is no way to make
 * one of these out of a place's own value — {@link #of} answers with nothing for one — so a reading
 * keyed by these cannot come to hold a range the ends already own. Left as a {@code NumberAt} under
 * a comment, a position's own value put in by mistake would join and meet perfectly happily, and
 * what came out is two mechanisms settling one order and a report answering from whichever ran last.
 *
 * @param position where the number is read from
 * @param operation the operation that answers it, as it resolved. Two spellings reaching one
 *                  operation are one number, and two operations over one place are two
 * @param arguments what the operation was given beside the value at {@code position}, which is part
 *                  of which number this is: two takings differing only there are two numbers, and a
 *                  reading keyed by these without them would hold one order for both
 * @param from      what the value the operation took its number of was made from the one at
 *                  {@code position}: the year of a date and the year of it a day on are two numbers,
 *                  and so are the remainders of a value and of the value less a thousand
 */
record DerivedNumber(RuleKey position, ValueName operation, TakenArguments arguments,
                     ValueTransformation from) {

    DerivedNumber {
        if (position == null || operation == null || arguments == null || from == null) {
            throw new IllegalArgumentException("a derived number is what some operation answers"
                    + " of somewhere, with whatever it was given beside that value and whatever"
                    + " the value was made from the one standing there");
        }
    }

    /** The number {@code at} is, or null where it is what stands at the place rather than
     *  something answered of it. */
    static DerivedNumber of(NumberAt<RuleKey> at) {
        return at.of() instanceof NumberAt.OfWhatNumber.OfWhatAnOperationAnswers taken
                ? new DerivedNumber(at.position(), taken.operation(), taken.arguments(),
                        taken.from())
                : null;
    }

    /**
     * Whether the values at {@link #position} are read back out of what the rules leave this number,
     * beyond the counts every position of a counted type has: a part of the date standing there, or
     * the remainder by a written divisor of the value or of a whole number made of it.
     *
     * <p>Those are the numbers the reading of a position's values holds a class for
     * ({@link FieldDomains#classAt}). Any other number an
     * operation answers is one nothing turns back into values, and a line on it read as a line on the
     * position would be an account of a rule nobody carried out.
     */
    boolean holdsTheValuesOf() {
        return switch (how()) {
            case TakenAs.PartOfDate _ ->
                    from instanceof ValueTransformation.Identity && arguments.none();
            case TakenAs.TheFloorRemainder remainder ->
                    !(from instanceof ValueTransformation.DateShift)
                            && remainder.settledBy(arguments)
                            && arguments.byPosition().size() == 1;
            case null, default -> false;
        };
    }

    /**
     * The number {@code atom} stands for, where it is one the values of a place are read back out of
     * ({@link #holdsTheValuesOf}): a part of the date standing there, or what is left of a whole
     * number made of what stands there alone — or null where it is not.
     *
     * <p>The one reading of such a number, made where the terms it is spelled in are held and handed
     * on. The reading of derived numbers takes a rule on one in, and the reading of a place's values
     * holds them to what the rules leave it ({@link FieldDomains#classAt}); read apart, one could
     * take in a rule the other holds no class for, and the account would name a rule nobody carried
     * out.
     *
     * @param positionOf the place each atom is the value of, or null where it is of none
     * @param carrierOf  what the values at a place are ordered on
     */
    static DerivedNumber readBack(FactSubject atom, Terms terms,
                                  Function<FactSubject, RuleKey> positionOf,
                                  Function<RuleKey, Carrier> carrierOf) {
        RemainderOfAForm<FactSubject> remainder = terms.remainderOf(atom);
        if (remainder != null) {
            return ofARemainder(remainder, positionOf, carrierOf);
        }
        Term call = atom.identity();
        ValueName operation = call.calledOperation();
        if (operation == null || call.parts().size() != 1) {
            return null;
        }
        RuleKey path = positionOf.apply(FactSubject.of(call.parts().getFirst()));
        if (path == null) {
            return null;
        }
        DerivedNumber number = new DerivedNumber(path, operation, TakenArguments.NONE,
                ValueTransformation.NONE);
        return number.holdsTheValuesOf() ? number : null;
    }

    /**
     * The number {@code remainder} is of the one place its dividend weighs, or null where it weighs
     * none or several, or the place is ordered on neither whole numbers nor days.
     *
     * <p>Of one place and never of several projected onto one: what a remainder of {@code a + b}
     * leaves {@code a} is every value it had.
     *
     * <p>And one number however the dividend is written. What is left of {@code value} and of
     * {@code value + 7} by seven is the same at every value, so the weight and the constant are held
     * as the numbers nearest nought that leave what they leave by the divisor. Which values the
     * dividend as written is worked out at is no part of the number, and is read where the clause
     * is ({@link PathCompletion#workedOut}).
     */
    private static DerivedNumber ofARemainder(RemainderOfAForm<FactSubject> remainder,
                                              Function<FactSubject, RuleKey> positionOf,
                                              Function<RuleKey, Carrier> carrierOf) {
        WholeForm<FactSubject> dividend = remainder.dividend();
        if (dividend.weights().size() != 1) {
            return null;
        }
        Map.Entry<FactSubject, BigInteger> weighed =
                dividend.weights().entrySet().iterator().next();
        RuleKey path = positionOf.apply(weighed.getKey());
        Carrier carrier = path == null ? null : carrierOf.apply(path);
        ValueTransformation.Counted counted = carrier instanceof Carrier.Whole
                ? ValueTransformation.Counted.WHOLE_NUMBER
                : carrier instanceof Carrier.Days ? ValueTransformation.Counted.DAYS : null;
        if (counted == null) {
            return null;
        }
        BigInteger by = remainder.divisor().abs();
        BigInteger weight = nearestNought(weighed.getValue(), by);
        DerivedNumber number = new DerivedNumber(path, remainder.operation(),
                TakenArguments.at(remainder.divisorAt(), new BigDecimal(remainder.divisor())),
                // A weight the divisor divides leaves one remainder at every value, and is still a
                // number made of the value: nought weighs it out of the number.
                ValueTransformation.ofWholeNumber(weight.signum() == 0 ? by : weight,
                        nearestNought(dividend.constant(), by), counted));
        return number.holdsTheValuesOf() ? number : null;
    }

    /**
     * Where {@code left} leaves this number: what it leaves it under every atom of {@code spelled}
     * that is this number, together.
     *
     * <p>An atom is a spelling, and the algebra relates two of one number no more than any two: a
     * remainder held to three or more as {@code Int.floorMod(value, 7)} and to three or less as
     * {@code Int.floorMod(value + 7, 7)} is three. So the number is what its ranges are met under.
     */
    NumericDomain.Bounds leftBy(NumericDomain<FactSubject> left,
                                Map<FactSubject, DerivedNumber> spelled) {
        NumericDomain.Bounds here = NumericDomain.Bounds.OPEN;
        for (Map.Entry<FactSubject, DerivedNumber> each : spelled.entrySet()) {
            if (each.getValue().equals(this)) {
                here = here.meet(left.boundsOf(each.getKey()));
            }
        }
        return here;
    }

    /** The number nearest nought that leaves by {@code divisor} what {@code whole} leaves, the one
     *  above nought where two are as near. */
    private static BigInteger nearestNought(BigInteger whole, BigInteger divisor) {
        BigInteger left = whole.mod(divisor);
        return left.shiftLeft(1).compareTo(divisor) > 0 ? left.subtract(divisor) : left;
    }

    /**
     * Whether the values {@code range} leaves this number are the values the reading of the
     * position holds of it ({@link #leaves}), so that a rule leaving it there is carried out whole.
     *
     * <p>A count of any range is, and so is a part of a date — the days are walked for it. A remainder
     * is only where the range is one number, since what is held of a value is the one class it leaves
     * by the divisor: {@code Int.floorMod(value, 7) >= 3} leaves four classes, and held as one of them
     * or as none it would be a rule read as more or less than it says.
     */
    boolean carriesOut(OrderedInterval range) {
        return switch (how()) {
            case TakenAs.HowManyItHolds _, TakenAs.PartOfDate _ -> true;
            case TakenAs.TheFloorRemainder _ ->
                    new NumericDomain.Bounds(range.low(), range.high()).holdsOneWholeNumber() != null;
            case null, default -> false;
        };
    }

    /**
     * Whether the values {@code runs} leaves this number are the values the reading of the
     * position holds of it, so that a rule leaving it there is carried out whole.
     *
     * <p>A run is asked as {@link #carriesOut(OrderedInterval)} asks it. Several are carried out
     * only by a count, whose values are held as the numbers they are: a part of a date and a
     * remainder are read back as one range or one class.
     */
    boolean carriesOut(OrderedRuns runs) {
        if (runs.holdsNothing()) {
            return false;
        }
        if (runs.isOneRun()) {
            return carriesOut(runs.hull());
        }
        return holdsItsHolesAsRuns();
    }

    /**
     * Whether the values left this number are read back out of it whole where the rules take some
     * out from between its ends: the length of a string, whose values the strings a position holds
     * are taken from ({@code StringsHeld}). The size of a container is counted and holds its ends
     * and nothing between them, so a hole in it is a rule nothing reads.
     */
    boolean holdsItsHolesAsRuns() {
        return RepresentationBounds.isTheLengthOfAString(operation);
    }

    /**
     * The class {@code left} on this number holds the values at {@link #position} to — the same
     * reading {@link #carriesOut} says is whole, beside it so that the two cannot part: a part of the
     * date left in a range, and a remainder left at one number. None where the range says nothing
     * or is not one this holds a class for.
     */
    HeldClass leaves(NumericDomain.Bounds left) {
        return switch (how()) {
            case TakenAs.PartOfDate part when left.min() != null || left.max() != null ->
                    new HeldClass.OfDays(new DatePartsLeft(Map.of(part.part(), left)));
            case TakenAs.TheFloorRemainder remainder
                    when left.holdsOneWholeNumber() instanceof BigInteger residue
                            && remainder.read(arguments) instanceof BigDecimal divisor
                            && Arithmetic.AFloorRemainder.wholeDivisorOf(divisor)
                                    instanceof BigInteger by ->
                    leavingARemainderOf(residue, by);
            case null, default -> HeldClass.NONE;
        };
    }

    /**
     * The values at {@link #position} whose number made as {@link #from} says leaves {@code residue}
     * by {@code divisor}: no value where the divisor leaves no such remainder or none of the numbers
     * made leaves it, as no number twice a whole number leaves one by four.
     */
    private HeldClass leavingARemainderOf(BigInteger residue, BigInteger divisor) {
        if (residue.signum() * divisor.signum() < 0
                || residue.abs().compareTo(divisor.abs()) >= 0) {
            return HeldClass.NO_VALUE;
        }
        return switch (from) {
            case ValueTransformation.Identity _ ->
                    new HeldClass.OfResidues(new Congruences(residue, divisor.abs()));
            case ValueTransformation.WholeNumberMade(BigInteger weight, BigInteger constant,
                                                     ValueTransformation.Counted counted) -> {
                Congruences left = Congruences.solving(weight, constant.subtract(residue),
                        divisor.abs());
                if (left == null) {
                    yield HeldClass.NO_VALUE;
                }
                yield switch (counted) {
                    case ValueTransformation.Counted.WholeNumber _ ->
                            new HeldClass.OfResidues(left);
                    // Every day is no class of days.
                    case ValueTransformation.Counted.Days _ ->
                            left.modulus().equals(BigInteger.ONE) ? HeldClass.NONE
                                    : new HeldClass.OfDays(DatePartsLeft.onDaysOf(left));
                };
            }
            case ValueTransformation.DateShift _ -> HeldClass.NONE;
        };
    }

    /** The part of the date this is, where it is a part taken of the date as it stands, and null
     *  where it is any other number. */
    TakenAs.DatePart partOfTheDate() {
        return (from instanceof ValueTransformation.Identity && arguments.none()
                && how() instanceof TakenAs.PartOfDate(TakenAs.DatePart part)) ? part : null;
    }

    /** What this number's operation takes of the value, given what it was given beside it. */
    private TakenAs how() {
        return DefaultBoundOperationFacts.get().takenAs(operation, arguments);
    }

    /** The same number as the subject every other reader knows it by. */
    NumberAt<RuleKey> asNumber() {
        return NumberAt.takenOf(position, operation, arguments, from);
    }

    @Override
    public String toString() {
        return operation + arguments.writtenWith(from.writtenAround(position.toString()));
    }
}
