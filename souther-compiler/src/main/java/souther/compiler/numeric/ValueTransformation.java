package souther.compiler.numeric;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Objects;

/**
 * How the value a number is taken of was derived from the one standing at a position.
 *
 * <p>Not part of what is taken. {@code Date.year} takes the year of whatever date it is given, and
 * what differs between the year of {@code b} and the year of {@code Date.addDays(-1, b)} is the
 * date it is given. Kept apart from the operation's arguments, which are the values the operation
 * itself was handed beside the one it takes its number of.
 *
 * <p>Only what has a meaning that composes and an answer to which positions it can be written back
 * to: nothing, a shift of a date, and a whole number made by weighing and moving. A transformation
 * of another kind is one more arm, and every reader stops compiling until it says what it does with
 * it.
 */
public sealed interface ValueTransformation {

    /** The value at the position, as it stands. */
    ValueTransformation NONE = new Identity();

    /** The transformation of {@code translation}, which is none where it moves nothing anywhere. */
    static ValueTransformation of(DateTranslation translation) {
        Objects.requireNonNull(translation, "a shift of a date says what it shifts by");
        return translation.isNone() ? NONE : new DateShift(translation);
    }

    /** The value at the position. */
    record Identity() implements ValueTransformation {
    }

    /** The date at the position, moved by days and defined where the translation says. */
    record DateShift(DateTranslation translation) implements ValueTransformation {

        public DateShift {
            Objects.requireNonNull(translation, "a shift of a date says what it shifts by");
            if (translation.isNone()) {
                throw new IllegalArgumentException(
                        "a shift that moves nothing anywhere is the identity, which is NONE");
            }
        }
    }

    /**
     * What the value at a position is counted in where a whole number is made of it.
     *
     * <p>Two records and not an enumeration, because a question about a number carries this and what
     * a question carries is made of records and sealed interfaces.
     */
    sealed interface Counted permits Counted.WholeNumber, Counted.Days {

        /** The value is a whole number, and is the count itself. */
        record WholeNumber() implements Counted {}

        /** The value is a date, counted in days from the first of January 1970. */
        record Days() implements Counted {}

        Counted WHOLE_NUMBER = new WholeNumber();

        Counted DAYS = new Days();
    }

    /**
     * The whole number {@code weight * v + constant}, where {@code v} is the value at the position
     * counted as {@code counted} says.
     *
     * <p>Over the whole numbers: whether a run gets through working it out is no part of this.
     */
    record WholeNumberMade(BigInteger weight, BigInteger constant, Counted counted)
            implements ValueTransformation {

        public WholeNumberMade {
            Objects.requireNonNull(constant, "a number made of a value says what is added to it");
            Objects.requireNonNull(counted, "a number made of a value says what counts the value");
            if (weight.signum() == 0) {
                throw new IllegalArgumentException(
                        "a number that weighs the value by nought is not made of it");
            }
            if (counted instanceof Counted.WholeNumber && weight.equals(BigInteger.ONE)
                    && constant.signum() == 0) {
                throw new IllegalArgumentException(
                        "a whole number neither weighed nor moved is the identity, which is NONE");
            }
        }

        private String around(String value) {
            boolean forwards = weight.equals(BigInteger.ONE);
            if (counted instanceof Counted.Days && weight.abs().equals(BigInteger.ONE)) {
                BigInteger against = forwards ? constant.negate() : constant;
                if (against.compareTo(BigInteger.valueOf(LocalDate.MIN.toEpochDay())) >= 0
                        && against.compareTo(
                                BigInteger.valueOf(LocalDate.MAX.toEpochDay())) <= 0) {
                    LocalDate date = LocalDate.ofEpochDay(against.longValueExact());
                    return forwards ? "(" + value + " - " + date + ")"
                            : "(" + date + " - " + value + ")";
                }
            }
            String weighed = forwards ? value : weight + " * " + value;
            return constant.signum() == 0 ? "(" + weighed + ")"
                    : "(" + weighed + (constant.signum() < 0 ? " - " : " + ") + constant.abs()
                            + ")";
        }
    }

    /** The whole number {@code weight * v + constant} made of a value counted as {@code counted}
     *  says, which is none where it is the value itself. */
    static ValueTransformation ofWholeNumber(BigInteger weight, BigInteger constant,
                                             Counted counted) {
        boolean theValueItself = counted instanceof Counted.WholeNumber
                && weight.equals(BigInteger.ONE) && constant.signum() == 0;
        return theValueItself ? NONE : new WholeNumberMade(weight, constant, counted);
    }

    /** The translation of a date this is, which is none where the value is taken as it stands. A
     *  number made of the value is no date, and is refused. */
    default DateTranslation translation() {
        return switch (this) {
            case Identity _ -> DateTranslation.none();
            case DateShift shift -> shift.translation();
            case WholeNumberMade made -> throw new IllegalStateException(
                    "a whole number made of a value is no date moved by days: " + made);
        };
    }

    /** {@code value} as it is written where it has been transformed by this. */
    default String writtenAround(String value) {
        return switch (this) {
            case Identity _ -> value;
            case DateShift shift -> "(" + value + " " + shift.translation() + ")";
            case WholeNumberMade made -> made.around(value);
        };
    }
}
