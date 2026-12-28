package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.core.Core;
import souther.compiler.core.IntNegation;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Dates;
import souther.compiler.numeric.DateTimes;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.Instants;
import souther.compiler.numeric.NumberSpace;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.Times;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.Towards;
import souther.compiler.numeric.UsualPlace;
import souther.compiler.numeric.ValueOrder;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.numeric.WholeNumberSet;
import souther.compiler.observe.ObservedValue;
import souther.compiler.regex.Language;
import net.unit8.notation199x.pattern.Meter;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;
import souther.compiler.values.Admits;
import souther.compiler.values.StringMachineAnswers;
import souther.compiler.values.TextExtents;
import souther.compiler.values.Value;
import souther.compiler.values.ValueSet;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * An order a rule is read against and a value is written back at, and the only place either
 * direction is crossed.
 *
 * <p>A type takes part by having an order-preserving count for its values <em>and a way back</em>.
 * Whether a type has both is this question, asked here and nowhere else: it was answered in three
 * places that disagreed — a predicate deciding what a report said, a reader deciding what an
 * invariant bounded, and a table deciding how a value was written back — so a {@code Date} was a
 * carrier to one of them and not to another, and the disagreement showed up as a bound that
 * vanished without a word.
 *
 * <p><b>One type and not two.</b> Reading a rule and writing a value were separate types while a
 * {@code Time} and an {@code Instant} could be read and not written, and what kept them apart was
 * two conversions nobody had written rather than anything about the values. Written, the two are
 * carriers like the rest and the smaller type had no members left: a distinction no value takes is
 * one nothing can check, and the next reader would have had to guess what it claimed (issue #846).
 *
 * <p><b>Closed both ways.</b> Everything that turns a value into a {@link Count} and everything that
 * turns a {@link Count} back into a value is a method here. Outside them nothing may read a count as
 * a number a model wrote, or build a value out of one: those were the leaks, and each of them was a
 * reader that had a carrier available and did not ask it. A reader that sniffed a written temporal
 * for a {@code T} to decide whether it was counting days or seconds is the shape they all had — the
 * declared type says which, and guessing from the text is a second answer to a question already
 * answered.
 *
 * <p><b>Sealed, so a carrier added is one every reader has to answer for.</b> Each switch below is
 * over these eight and nothing else, which is what makes a ninth a build failure rather than a wrong
 * value. That mattered least while every carrier's counts looked like numbers a model might write;
 * an ordinal is a small integer, which is the most plausible-looking wrong value of them all and the
 * one a report is least likely to give away.
 *
 * <p><b>Which types have one</b> is {@link #ofValue}, and it is the one table. Deciding twice is
 * what left a {@code Date} a carrier to one reader and not to another.
 */
public sealed interface Carrier extends ValueOrder {

    /** A whole number: an {@code Int}, and every size. */
    record Whole() implements Carrier {}

    /** A decimal. */
    record Dense() implements Carrier {}

    /** A day count, standing for a date. */
    record Days() implements Carrier {}

    /** A second count, standing for a date-time. Apart from {@link Days}: two units in one carrier
     *  would leave a line drawn on a day beside one drawn on a second with nothing saying which. */
    record Seconds() implements Carrier {}

    /**
     * A second of the day, standing for a time of day.
     *
     * <p>A {@code Time} is held to the second (spec §a-local-temporal-is-held-to-the-second), so the
     * day runs from 0 to 86399 and the value beside a line is the second next to it.
     */
    record SecondsOfDay() implements Carrier {}

    /**
     * A nanosecond from the epoch, standing for a moment on the timeline.
     *
     * <p>Apart from {@link Seconds} because the units differ: an {@code Instant} is held to the
     * nanosecond (spec §an-instant-carries-what-a-timestamp-said) and a {@code DateTime} to the
     * second, and two units in one carrier would leave a line drawn at one of them with nothing
     * saying which.
     */
    record Nanos() implements Carrier {}

    /**
     * A string, standing for itself.
     *
     * <p>The one carrier with no count under it. What that costs is the value beside a line and
     * nothing else: a string has no predecessor, so the row just below a line cannot be written —
     * which is what {@link Granularity#DENSE} already says of a carrier, and is the same answer a
     * {@code Decimal} and a date-time get. What it does not cost is the line itself, the classes
     * either side of it, or the row at it, and those were being lost with it.
     */
    record Text() implements Carrier {}

    /**
     * The place a case takes in its enumeration's declaration, standing for the case.
     *
     * <p>Carries the cases because the count means nothing without them: 1 is a day, a second, a
     * number and {@code Qualified} depending on what is being counted, and only here is that ever
     * decided. Which enumeration a value is ordered by belongs to the sum rather than to the case —
     * a unit data may be listed by two sums that place it differently — so the sum is named as well.
     *
     * @param enumeration the sum whose declaration order this counts in
     * @param cases       its leaf cases, in that order
     */
    record Ordinal(TypeSymbol enumeration, List<TypeSymbol> cases) implements Carrier {

        public Ordinal {
            cases = List.copyOf(cases);
        }

        /** Where {@code name} comes in the declaration, or null where this enumeration has no such
         * case — which is a value of some other type and not a place on this order. */
        public Place at(TypeSymbol name) {
            int index = cases.indexOf(name);
            return index < 0 ? null : Count.of(index);
        }

        /** Where each case {@code kept} keeps comes in the declaration, in that order. */
        public List<Place> placesOf(Predicate<TypeSymbol> kept) {
            List<Place> out = new ArrayList<>();
            for (int index = 0; index < cases.size(); index++) {
                if (kept.test(cases.get(index))) {
                    out.add(Count.of(index));
                }
            }
            return out;
        }

        /** The case at a count, which must be one this carrier holds ({@link #requiredOnGrid}). */
        public TypeSymbol caseAt(Place count) {
            Place held = requiredOnGrid(count);
            return cases.get(Count.number(held).at().intValueExact());
        }
    }

    Carrier WHOLE = new Whole();
    Carrier DENSE = new Dense();
    Carrier DATE = new Days();
    Carrier MOMENT = new Seconds();
    Carrier TIME = new SecondsOfDay();
    Carrier INSTANT = new Nanos();

    Carrier TEXT = new Text();

    /**
     * The carrier of {@code type} where the type settles it without the declarations, and null where
     * answering would need them or nothing orders it.
     *
     * <p>Beside {@link #ofValue} and not instead of it — the same table, asked where there are no
     * declarations to hand. A primitive is what it is; a name is a declaration's question, since
     * which sum places a case and what a newtype wraps are answers only the declarations have. So a
     * name comes back unanswered here rather than guessed at.
     *
     * <p>So a question asked this way is not asked of an operation declared over a name, and what
     * that costs is measurable: the names in the library's own signatures are its error unions and
     * the sum a rounding mode is, and every operation carrying one carries a primitive beside it
     * that answers. None of them falls out of range on this account.
     */
    static Carrier ofPrimitive(Type type) {
        return type instanceof Type.Prim
                ? ofValue(type, DeclarationAccess.NONE)
                : null;
    }

    /**
     * Whether values of {@code type} count to a number.
     *
     * <p>Wider than {@link NumericAnswers#isANumber} and asked where the arithmetic is over counts
     * rather than over numbers a model wrote: a date is not a number and counts days, so a
     * difference of two of them is a number of days. Answered here because this is the one table
     * saying which types have an order with counts under it. Answered beside a reader instead, the
     * reader owns a classification it also consumes, and the next reader either borrows from it or
     * writes a second table — and a type that is a carrier to one of them and not to the other is
     * what that costs.
     *
     * <p>Asked without the declarations, as {@link #ofPrimitive} is: the type settles it and a name
     * comes back unanswered. What that leaves out is measured there.
     */
    static boolean countsToANumber(Type type) {
        Carrier carrier = ofPrimitive(type);
        return carrier != null && carrier.counts();
    }

    /**
     * The carrier a location's own content is counted on, or null where nothing here orders it.
     *
     * <p>Asked of what the names wrap, so a newtype answers as the value it carries — which is what
     * makes {@code data Cutoff = Date} the same carrier as a bare {@code Date}, and
     * {@code data StageN = Stage} the same carrier as a bare {@code Stage}.
     */
    static Carrier ofValue(Type type, DeclarationAccess declarations) {
        // Which order a value of this type is compared on is {@link Ordering}'s, and this asks it
        // rather than deciding what an enumeration is a second time. Every one of its answers is
        // answered for here, so an order added there is one this has to place or say it has no
        // count for — the direction #856 went silent in was a reader measuring what another refused.
        Ordering how = Ordering.of(type, declarations);
        if (how == null) {
            return null;
        }
        Type base = TypeOps.base(type, declarations.inners());
        return switch (how.opened()) {
            // Being ordered is not being counted: two dates order alike whatever a line on one is
            // counted in, and which count that is belongs here and is asked of the type.
            case Ordering.Longs _, Ordering.Natural _, Ordering.Strings _ -> countOf(base);
            // What is left is the one thing a carrier asks that an order does not: whether the
            // position's values range over the whole of it. A case and a union of cases are
            // comparable on their sum's order without ranging over it, and a position declared as
            // one case, given the sum's counts, was asked for a row at a value it cannot hold.
            case Ordering.Places places -> base instanceof Type.Ref ref
                    && ref.name().equals(places.enumeration())
                    ? ordinalOf(places, declarations.sums()) : null;
            // `opened` answers for the value with the names off, which is never one still wearing
            // them.
            case Ordering.Wrapped _ ->
                    throw new IllegalStateException("an opened order is never a wrapped one: " + type);
        };
    }

    /**
     * Whether a value of {@code came} read as one of {@code type} is the one number at both.
     *
     * <p>An enumeration counts a case by where its declaration writes it, so one value is a number
     * of each enumeration listing it and they are different numbers. What was worked out of it in
     * one of them says nothing of it in another: {@code s > A} of an {@code s} that stands as a
     * value of one is no cut on the order of the other.
     */
    static boolean countedAlike(Type type, Type came, DeclarationAccess declarations) {
        return type.equals(came) || !(ofValue(type, declarations) instanceof Ordinal here)
                || here.equals(ofValue(came, declarations));
    }

    /** The count a primitive's values are placed on. */
    private static Carrier countOf(Type base) {
        if (!(base instanceof Type.Prim prim)) {
            return null;
        }
        return switch (prim) {
            case INT -> WHOLE;
            case DECIMAL -> DENSE;
            case DATE -> Carrier.DATE;
            case DATETIME -> MOMENT;
            case TIME -> Carrier.TIME;
            case INSTANT -> Carrier.INSTANT;
            // `String` is ordered lexicographically and stands for itself, having no count to
            // embed into and needing none. `Bool` is not ordered at all.
            case STRING -> TEXT;
            // A Rational is ordered and is still on no carrier. A carrier is what a position's
            // values are placed on, and no position is declared Rational: the type has no external
            // form, so no input holds one and no row is ever written at one (ADR-0116). Answered
            // here beside the counted primitives rather than left to the ordering question above,
            // which this one is not the same as.
            case RATIONAL -> null;
            case BOOL -> null;
        };
    }

    /** The cases in the order they are declared, which is the order itself and not a set: what
     *  {@code sums} answers for the enumeration the order already named. */
    private static Carrier ordinalOf(Ordering.Places places, SumCases sums) {
        return places.enumeration() instanceof TypeSymbol.AtModule at
                && sums.of(at) instanceof SumCases.Enumeration enumeration
                ? new Ordinal(places.enumeration(), enumeration.cases())
                : null;
    }

    /**
     * Whether this order's places count to a number.
     *
     * <p>What makes the distance between two of its values a value itself. Seven of the eight count;
     * a string is ordered and has no number under it, so two strings a rule holds apart stand in an
     * order and stand no measurable distance apart. Asked here rather than by testing for the one
     * carrier, so a ninth added answers it the way it answers everything else about itself.
     */
    default boolean counts() {
        return !(this instanceof Text);
    }

    /**
     * Whether a value on this order is a whole number, so that no value stands between a number
     * and the next. Asked here and not by testing for the carrier where it is asked, so a number of
     * the input and a value named in the body, each asked what it is counted on, are answered by
     * one table.
     */
    default boolean countsInWholeNumbers() {
        return this instanceof Whole;
    }

    /**
     * Whether every value on this order is a whole number of its own unit: a whole number, a count
     * of days, of seconds, of seconds of the day, or of nanoseconds. What is asked of the numbers
     * of the input by a reader that holds a value to be one of those and says nothing of what the
     * unit is — the days a date stands for are whole, though no value of a date is a whole number.
     *
     * <p>A switch with nothing to fall through to, so that a ninth carrier says for itself.
     */
    default boolean wholeInItsUnit() {
        return switch (this) {
            case Whole _, Days _, Seconds _, SecondsOfDay _, Nanos _ -> true;
            case Dense _, Text _, Ordinal _ -> false;
        };
    }

    /**
     * Whether a value written out on this order is a constant of the arithmetic over the input's
     * numbers.
     *
     * <p>Every order that counts but an enumeration's. A case written out names which case a value
     * is, and the place it takes in the order its cases are declared in is no quantity a comparison
     * with it is about: {@code l == Level(Mid)} asks which case {@code l} is. Read as the count
     * {@code 1}, it would be a line on that order — and the same case written bare, which stands on
     * no carrier at all, would not, so one comparison would be read two ways by how it was spelled.
     *
     * <p>A switch with nothing to fall through to: a ninth carrier says for itself whether a value
     * written on it is a number to add.
     */
    default boolean writesAConstant() {
        return switch (this) {
            case Whole _, Dense _, Days _, Seconds _, SecondsOfDay _, Nanos _ -> true;
            case Ordinal _, Text _ -> false;
        };
    }

    /**
     * Whether a rule can weigh a value on this order by a number.
     *
     * <p>Apart from {@link #counts}, and further in. A date counts to a number and the number counts
     * from an origin nobody wrote: twice a date is twice as many days since an epoch, which is not a
     * date and is not a quantity any model states. The same of a time of day, a moment, and the
     * place a case takes in its enumeration. What is left is the two orders whose numbers are the
     * model's own — a whole number and a decimal — and a multiple of one of those is a quantity a
     * rule can be written about.
     *
     * <p>Which is why a distance between two of the rest is still a quantity: {@link
     * #sharesCountSpaceWith} is about coefficients of one and minus one, where the origins cancel.
     * Any other pair of weights leaves the origin in, and the line is one nobody could write.
     *
     * <p>A switch with nothing to fall through to, as every question about these is: a ninth carrier
     * says for itself whether its counts are numbers a model weighs.
     */
    default boolean canBeWeighed() {
        return switch (this) {
            case Whole _, Dense _ -> true;
            case Days _, Seconds _, SecondsOfDay _, Nanos _, Ordinal _, Text _ -> false;
        };
    }

    /**
     * Whether a value on this order stands somewhere relative to a value on that one.
     *
     * <p>What a rule comparing two positions needs of the orders they are written back on, and the
     * whole of it. Where the counts are one arithmetic the two stand a number apart; where the order
     * is one and has no counts at all they stand above or below or level, which is a comparison and
     * is not a distance. Both are lines a model draws and neither is a claim the other makes.
     *
     * <p>Written as the second disjunct rather than by making {@link #sharesCountSpaceWith}
     * reflexive. A string shares its counts with nothing because it has none, and saying otherwise
     * to make one caller shorter would leave that one meaning two things — the pair that has no
     * number between them is exactly the pair a caller must not go on to measure.
     */
    default boolean standsAgainst(Carrier other) {
        return sharesCountSpaceWith(other) || (equals(other) && !counts());
    }

    /**
     * Whether both carriers' counts are numbers of one origin and one scale, so that subtracting one
     * from the other with coefficients of one and minus one names a distance without converting
     * anything.
     *
     * <p>What a quantity has to answer before it is read as how far two positions stand apart
     * ({@code BorderQuantity.Apart}). A form over several positions needs nothing of the kind: its
     * coefficients are where a conversion is written, which is how a date-time built out of a date
     * and a time comes to {@code b - 86400 * d - t} over three carriers that share no counts at all.
     * A distance has no coefficients to carry one, so what it takes is asked here.
     *
     * <p><b>Not "the same kind of number".</b> A second count and a nanosecond count are both a
     * position on one timeline and are not one count: what a step of one means differs, so the
     * difference of a second and a nanosecond is a number in neither. A second of the day and a
     * second of an epoch are the same step from different origins, which is the same answer for the
     * other reason. Told apart by whether a value could be converted, both pairs would have come
     * back true and the distance would have been off by whatever the conversion was.
     *
     * <p><b>Not reflexive, and that is the definition rather than an omission.</b> A string has no
     * count, so there is no count space it shares with anything — including another string. Two
     * strings still stand in an order and still meet, which is a quantity's own answer
     * ({@link #counts}) and not this one's. Made reflexive to look tidier, this would say two
     * strings stand a measurable distance apart.
     */
    default boolean sharesCountSpaceWith(Carrier other) {
        return switch (this) {
            // Whole numbers and decimals are written on one line and step differently along it,
            // which is a question about the values beside a distance and not about the distance.
            case Whole _, Dense _ -> other instanceof Whole || other instanceof Dense;
            case Days _ -> other instanceof Days;
            case Seconds _ -> other instanceof Seconds;
            case SecondsOfDay _ -> other instanceof SecondsOfDay;
            case Nanos _ -> other instanceof Nanos;
            // The enumeration and not the cases. What a count means here is the place in one
            // declaration's order, so two sums are two spaces however alike their case lists are.
            case Ordinal ordinal -> other instanceof Ordinal them
                    && ordinal.enumeration().equals(them.enumeration());
            case Text _ -> false;
        };
    }

    /** How the counts on this carrier are spaced, which is what decides whether a strict bound has a
     * next count to step to. */
    default Granularity spacing() {
        return switch (this) {
            // A date-time steps too: it is held to the second (spec
            // §a-local-temporal-is-held-to-the-second), which is the decision `DateTimes` recorded
            // as nobody's, so a strict bound on one has a count to sharpen onto. A time of day and a
            // moment step for the same reason, each at its own unit.
            case Whole _, Days _, Ordinal _, Seconds _, SecondsOfDay _, Nanos _ ->
                    Granularity.DISCRETE;
            // No smallest step this language names. A strict bound then leaves its end on the count
            // it names and says that count is not one of its own, rather than inventing a step in.
            // A string has no next string this language names — naming it means choosing a
            // character this language does not name either — so a strict bound leaves its end on the
            // value it names and the row beside a line is not asked for.
            case Dense _, Text _ -> Granularity.DENSE;
        };
    }

    /**
     * How the values of this order lie, for a reader that argues from there being another value
     * between two: {@link Granularity#DENSE} only where there is one, which is a decimal's and
     * not a string's — nothing lies between {@code "a"} and {@code "a\0"} though this language
     * names no next string ({@link #spacing}) — and null for an order that is neither.
     */
    default Granularity spacingBetweenValues() {
        return switch (spacing()) {
            case DISCRETE -> Granularity.DISCRETE;
            case DENSE -> this instanceof Dense ? Granularity.DENSE : null;
        };
    }

    /**
     * Every value this order has, as the ends it runs between.
     *
     * <p>Where a reading of the rules starts. Neither the spacing nor the literals say it, and a
     * reading that started every position unbounded has no way to find out that a rule states an end
     * the order does not reach: {@code value < ""} leaves a range open below, and what is below the
     * empty string is nothing.
     */
    @Override
    default OrderedInterval extent() {
        return switch (this) {
            case Whole _ -> Extents.WHOLE;
            // Every number, so no end either way.
            case Dense _ -> OrderedInterval.OPEN;
            case Days _ -> Extents.DAYS;
            case Seconds _ -> Extents.SECONDS;
            case SecondsOfDay _ -> Extents.SECONDS_OF_DAY;
            case Nanos _ -> Extents.NANOS;
            // Every string is at or above the empty one, and there is no longest string.
            case Text _ -> Extents.TEXT;
            case Ordinal ordinal -> between(Count.of(0), Count.of(ordinal.cases().size() - 1L));
        };
    }

    /** Every value this order has, as the run {@link #extent} is: open on a side it has no end. */
    default NumericDomain.Bounds whereItStops() {
        return new NumericDomain.Bounds(extent().low(), extent().high());
    }

    /**
     * What this order says of the values of an atom counted on it — how they are spaced and where
     * the order stops — as the one thing a numeric domain is told of an atom.
     */
    default NumberSpace space() {
        return NumberSpace.stopping(spacing(), whereItStops());
    }

    /**
     * Every value this order has, as a relation between two of its values is read over: open where
     * the order stops only because what carries it does, and ending where a value a model writes
     * stands at the end.
     *
     * <p>The two kinds of end are told apart here and nowhere else. The first and last case of an
     * enumeration, the empty string and the first and last second of a day are values a model
     * holds: {@code a < b} is false at the last case whatever {@code b} is, and that is a class of
     * {@code a} the model wrote. The least and greatest {@code Int}, and the first and last day,
     * moment and instant written down here, are where the representation stops; no rule a model
     * writes is about them, so a relation that comes out one way only there is read as though the
     * order ran on ({@link #extent} still says where it stops). A decimal has no end at all.
     */
    default NumericDomain.Bounds asARelationReadsIt() {
        return switch (this) {
            case Whole _, Dense _, Days _, Seconds _, Nanos _ -> NumericDomain.Bounds.OPEN;
            case SecondsOfDay _, Text _, Ordinal _ -> whereItStops();
        };
    }

    /**
     * Whether a run the arithmetic leaves a value related to others is every value it takes on
     * this order: the order has no end a model holds ({@link #asARelationReadsIt}).
     *
     * <p>The arithmetic holds no such end, so a run it leaves is cut at the end only afterwards,
     * and what the rules and the end leave together is narrower: held above another case, a case
     * is never the first, though the run says nothing of it. A value nothing relates is a run its
     * own ends cut, and the two readings agree there; one a rule relates to others is read off the
     * run only where there is no end to cut it.
     */
    default boolean leavesARelatedRunWhole() {
        return asARelationReadsIt().saysNothing();
    }

    /** The greatest whole number this order holds, or null where it holds no greatest or none this
     *  reads as a number. */
    default BigInteger greatestWholeNumber() {
        return extent().high() == null || !(extent().high().at() instanceof Count greatest)
                ? null : greatest.exactly().floor().orNull();
    }

    /** The least whole number this order holds, or null where it holds no least or none this reads
     *  as a number. */
    default BigInteger leastWholeNumber() {
        return extent().low() == null || !(extent().low().at() instanceof Count least)
                ? null : least.exactly().ceiling().orNull();
    }

    /**
     * Whether a value counted on {@code one} and a value counted on {@code other} stand on one
     * order, so that where one stands can be compared with where the other does: two numbers,
     * whatever each counts, two strings, and two cases of one enumeration. Two enumerations each
     * count where a case comes in their own declaration, so a case of one stands nowhere on the
     * other's order, however they compare as values.
     */
    static boolean onOneOrder(Carrier one, Carrier other) {
        return switch (one) {
            case Ordinal _ -> one.equals(other);
            case Text _ -> other instanceof Text;
            case Whole _, Dense _, Days _, Seconds _, SecondsOfDay _, Nanos _ ->
                    !(other instanceof Ordinal) && !(other instanceof Text);
        };
    }

    /**
     * The ends of the orders that have the same ends every time they are asked.
     *
     * <p>Where a reading starts is asked of every leaf of every clause, and of every position of
     * every choice — so the answer for an {@code Int} was two counts and two ends built afresh at
     * each of them. An enumeration is not here: its ends come from how many cases were declared,
     * and there is one of these for each declaration rather than one for the language.
     */
    final class Extents {

        private Extents() {
        }

        private static final OrderedInterval WHOLE =
                between(Count.of(Long.MIN_VALUE), Count.of(Long.MAX_VALUE));
        private static final OrderedInterval DAYS =
                between(Count.of(java.time.LocalDate.MIN.toEpochDay()),
                        Count.of(java.time.LocalDate.MAX.toEpochDay()));
        private static final OrderedInterval SECONDS = between(DateTimes.MIN, DateTimes.MAX);
        private static final OrderedInterval SECONDS_OF_DAY = between(Times.MIN, Times.MAX);
        private static final OrderedInterval NANOS = between(Instants.MIN, Instants.MAX);
        private static final OrderedInterval TEXT = new OrderedInterval(
                Endpoint.inclusive(souther.compiler.numeric.Text.of("")), null);
    }

    private static OrderedInterval between(Place low, Place high) {
        return new OrderedInterval(Endpoint.inclusive(low), Endpoint.inclusive(high));
    }

    /**
     * A range of this order with no value in it, which is what a rule stepping past its end leaves.
     *
     * <p>Written as ends of this order rather than as a flag on the range, so that a range holding
     * nothing is the same kind of thing however it was arrived at: two rules whose ends cross leave
     * one of these, and so does one rule naming an end the order does not reach.
     *
     * <p>Only a stepping order can be stepped off, and every stepping order this has stops at both
     * ends — there is no last decimal and no last string, and neither steps. So the end is there to
     * be named, and a carrier that reached here without one is a mistake in this compiler.
     */
    default OrderedInterval nothing() {
        OrderedInterval extent = extent();
        Endpoint end = extent.high() != null ? extent.high() : extent.low();
        if (end == null) {
            throw new IllegalStateException("an order with no end was stepped off: " + this);
        }
        // Open at one place, on both sides of it: nothing is above a value and below it at once.
        return new OrderedInterval(Endpoint.exclusive(end.at()), Endpoint.exclusive(end.at()));
    }

    /**
     * The count as this carrier can actually hold it, or null where it holds nothing there.
     *
     * <p>Not every number between two of this carrier's counts is one of them. Halfway between two
     * adjacent moments is a number and not a date-time, because what a date-time can be written as
     * sits on a grid at the second.
     *
     * <p>Asked wherever a count is about to stand for a value. Left unasked, a class open at both
     * ends between two adjacent moments offered the count between them, which was written back as one
     * of the ends — a row labelled for a class it is not in.
     */
    default Place onTheGrid(Place count) {
        if (count == null) {
            return null;
        }
        return switch (this) {
            // A decimal holds every number and a string is every string: the ranges and the values
            // are the same things. Its own, though — this is where a carrier says which places are
            // its, so a place of some other carrier is not one of them however little else would
            // have noticed.
            case Dense _ -> count instanceof Count ? count : null;
            case Text _ -> count instanceof souther.compiler.numeric.Text ? count : null;
            // A whole number, a day count, an ordinal, a second of the day and a nanosecond step, so
            // a number between two of them is neither, and each stops where what carries it stops.
            // Asked here rather than at each place that steps one, because a step off the end is the
            // same non-value however it was reached — and an enumeration's ends are the nearest of
            // them all, one step past its last case.
            case Whole _, Ordinal _, Days _, SecondsOfDay _, Nanos _ ->
                    countsWhole(count) && extent().admits(count) ? count : null;
            // Where the calendar stops first, and then on the grid inside it. A date-time is
            // bounded at both ends and spaced besides, and asking the writer alone would be asking
            // it to answer for a count it exists to write — which it does by throwing, out of a
            // question whose whole job is to answer no.
            //
            // Round-tripped and then held to itself. The writer floors a count onto the second, so
            // returning what came back would answer "the nearest count this carrier holds" to a
            // question that asks whether it holds this one. A caller reading that as a yes offers a
            // value between two moments as one of them.
            case Seconds _ -> {
                if (!(count instanceof Count) || !DateTimes.holds(count)) {
                    yield null;
                }
                Place written = DateTimes.secondOf(DateTimes.written(count));
                yield written != null && written.sameAs(count) ? count : null;
            }
        };
    }

    /**
     * {@code place}, once this carrier has confirmed it is one of the places it holds
     * ({@link #onTheGrid}).
     *
     * <p>A place a value is about to be read or written at is asked for on this carrier's own
     * grid ({@link #onTheGrid}'s own doc), and every reader downstream of that point — the digits,
     * the case, the date — works because the place is one this carrier answers for. That was a
     * caller's discipline to remember rather than a fact this enforced, so a place built off the
     * grid reached a narrowing conversion as itself, a {@code java.math} refusal from inside a
     * checker rather than the invariant violation it is. Asked here instead, once, at the choke
     * point every reader of a place passes through.
     *
     * @throws IllegalArgumentException where {@code place} is not one of this carrier's own
     */
    default Place requiredOnGrid(Place place) {
        Place held = onTheGrid(place);
        if (held == null) {
            throw new IllegalArgumentException(
                    "a place read or written as a value must be one this carrier holds: " + place);
        }
        return held;
    }

    /** Whether a place counts to a whole number, which is what a stepping order is made of. A place
     * that is not a number is not one. */
    private static boolean countsWhole(Place at) {
        return at instanceof Count count && count.whole();
    }

    /**
     * The count a rule's literal names on this carrier, or null where the expression names none.
     *
     * <p>Which literals a rule may be bounded by is a fact about what carries the value and not about
     * the reader that wants one, so it is answered here. It was being answered separately by each
     * reader instead, and an invariant and a {@code guard} at one position admitted different rules
     * with only one of them saying so.
     *
     * <p><b>No names to take off.</b> The {@link #literalOf(ValueStanding.Standing, Symbols)} beside
     * this one peels a
     * newtype's construction, and this one does not, which is a difference in what the two are handed
     * rather than one of them forgetting: a rule may not construct a data, so a bound is never one
     * (E1105 for an invariant, E1017 for an {@code ensures}). Peeling here would be a rule about
     * expressions this compiler refuses to have, and nothing would keep it right. Those refusals are
     * therefore load-bearing for a reader that does not name them, and
     * {@code AConstructionIsWrittenInABodyAndNotInARuleTest} is where they are held.
     */
    default Place literalOf(Hir.Expr e) {
        return switch (this) {
            case Whole _ -> Count.of(NumericLiterals.wholeLiteralOf(e));
            case Dense _ -> Count.of(NumericLiterals.literalOf(e));
            case Days _ -> temporal(e, Dates::dayOf);
            case Seconds _ -> temporal(e, DateTimes::secondOf);
            case SecondsOfDay _ -> temporal(e, Times::secondOf);
            case Nanos _ -> temporal(e, Instants::nanoOf);
            // A case is named rather than written, so the literal is a name and what it denotes says
            // which case it is. Read off the denotation and not the text: a case is reachable under
            // an alias, and two enumerations may declare cases spelled the same way.
            case Ordinal ordinal -> e instanceof Hir.Var.Denoting v
                    && v.denotes() instanceof ValueName.OfType named
                    ? ordinal.at(named.type()) : null;
            case Text _ -> e instanceof Hir.StringLit lit
                    ? souther.compiler.numeric.Text.of(lit.value()) : null;
        };
    }

    /**
     * The count a rule's literal names on this carrier, read from the body's own representation.
     *
     * <p>The pair of the reading above. A {@code guard}'s comparison reaches its reader as
     * {@code Core} and an invariant's bound as {@code Hir}, and a rule read at one and not the other
     * is a rule about the representation rather than about the model — which is what the two readers
     * deciding separately what a literal is already cost once.
     *
     * <p><b>Handed a value with what it is read in, and never an expression alone.</b> A value
     * written behind a name is the value written: {@code s == a} under {@code let a = Alice} states
     * what {@code s == Alice} states. Which names stand for which values is the environment's answer
     * and not this carrier's, so what comes here is the value as the reader's walk stands at it, and
     * every part taken off it — what a newtype wraps, what a minus negates — is followed where the
     * value was written before it is read ({@link ValueStanding.Standing#part}). Handed the
     * expression alone, a carrier would either read no name or follow names for itself, and the
     * second is a reader's own account of what a name means.
     */
    default Place literalOf(ValueStanding.Standing<?, ?> value, Symbols symbols) {
        ValueStanding.Standing<?, ?> standing = bare(value, symbols);
        Core bare = Core.withoutStanding(standing.value());
        return switch (this) {
            case Whole _, Dense _ -> switch (bare) {
                case Core.Int i -> onTheGrid(Count.of(i.value()));
                case Core.Decimal d -> onTheGrid(Count.of(d.value()));
                // A minus in front of a value is part of the value written down, and these are the
                // only carriers with one to write: nothing negates a date, a case or a string.
                case Core.Neg n -> {
                    ValueStanding.Standing<?, ?> operand = standing.part(n.operand());
                    if (IntNegation.isTheLeastInt(Core.withoutStanding(operand.value()))) {
                        yield null;
                    }
                    Place inner = literalOf(operand, symbols);
                    yield inner == null ? null : Count.number(inner).negate();
                }
                case null, default -> null;
            };
            case Days _, Seconds _, SecondsOfDay _, Nanos _ ->
                    bare instanceof Core.Temporal written
                            ? placeOf(new ObservedValue.Temporal(written.text())) : null;
            // A case, which is named rather than written. Where the position counts in some other
            // enumeration's declaration this is a value of neither, and that is said by `at`.
            case Ordinal ordinal ->
                    bare instanceof Core.UnitValue unit ? ordinal.at(unit.data()) : null;
            case Text _ -> bare instanceof Core.Str str
                    ? souther.compiler.numeric.Text.of(str.value()) : null;
        };
    }

    /**
     * What {@code e} writes, with the names around it taken off.
     *
     * <p>A newtype's construction around a value is that value at this position, and it is taken off
     * here for the reason {@link #ofValue} reads through one to find the carrier at all: a name is
     * not a step, and what carries the value is what the name wraps. The two walks are the same walk
     * and have to reach the same place — a position sent to a carrier by one and left unreadable by
     * the other has a carrier and no way to read the values its own model writes at it.
     *
     * <p>Which is what it cost: the peeling asked whether the base was a number, so
     * {@code Amount < Amount(100)} drew a line and {@code Cutoff < Cutoff(Time("16:00:00"))} drew
     * none, over the same construction and for no reason either type states. Every carrier's
     * newtypes are read now, and a carrier added is read with them.
     *
     * <p>What makes something one is the declaration and never the shape: a data of one field that
     * is not a newtype wraps its value rather than being it, so its construction is a value of its
     * own and is left alone.
     *
     * <p>What a construction wraps is followed where the construction was written, so a name inside
     * it is the value it was given: {@code Code(c)} under {@code let c = "x"} is {@code "x"}.
     *
     * <p>The one taking off, for every reader asking what value a comparison was written against:
     * which case {@code Level(Mid)} is, asked of a case compared with a value, is asked here too,
     * or the order would read the case and the reading of cases would not.
     */
    static ValueStanding.Standing<?, ?> bare(ValueStanding.Standing<?, ?> written,
                                             Symbols symbols) {
        ValueStanding.Standing<?, ?> at = written;
        // A value written down is the value it is whatever type it stands as.
        while (Core.withoutStanding(at.value()) instanceof Core.Construct nd
                && !nd.values().isEmpty()
                && TypeOps.isSingleValueNewtype(Type.ref(nd.typeName()), symbols)) {
            at = at.part(nd.values().get(0).value());
        }
        return at;
    }

    /** The count a written temporal is, or null where the expression is not one of that kind. A
     *  temporal is written as a literal with its text spelled out (spec
     *  §a-temporal-value-is-written-as-a-literal), so it is read here rather than run. Which
     *  construction it is comes from the callee, for the reason {@link #written} gives.
     *
     *  <p>Whether the callee builds anything is {@link ValueName.Stdlib#constructs}, which is where
     *  that is settled. Being the namespace rather than an operation of it is the wider question: a
     *  namespace that builds nothing is one of these too, and the text handed to {@code countOf}
     *  would then be parsed as a moment because of where it stands. */
    private static Count temporal(Hir.Expr e,
                                  java.util.function.Function<String, Count> countOf) {
        return e instanceof Hir.Apply call && call.answered() != null
                && call.answered().denotes() instanceof ValueName.Stdlib lib
                && lib.constructs() != null
                && call.args().size() == 1 && call.args().get(0) instanceof Hir.StringLit iso
                ? countOf.apply(iso.value()) : null;
    }

    /**
     * A place inside a pair of ends, or null where they hold none.
     *
     * <p>The one way a range gives up a value, so that nothing deciding what to write reads an end
     * and loses whether the range holds it. An end the range holds is the place taken: it is inside
     * whatever other end there is, and it is what a boundary wants written anyway. An end the range
     * stops short of is not one, and over a carrier whose values do not step there is nothing beside
     * it to take instead — so the place comes from inside, between the ends where both are known and
     * a step in from the only one where there is one.
     *
     * <p>Asked of the carrier because the answer is the carrier's arithmetic. It sat on the ends
     * themselves, which is where it could only ever be a number's answer, and a carrier whose values
     * are not numbers had nothing to say through it.
     *
     * <p><b>What comes back is a value this carrier holds.</b> Which is one answer and not two:
     * {@link #onTheGrid} says which places are this carrier's, and a value chosen without asking it
     * is a value a caller has to check and may find refused — with nothing to tell it whether the
     * range held another. A caller that filtered afterwards lost the value at the very end of the
     * order every time a rule reached past it.
     *
     * <p>Null is this composing none and never the range holding none. Above a strict bound on a
     * string it declines deliberately: every string with that one as a prefix is inside, which of
     * them is a choice, and a choice made here puts a character nobody wrote into a row somebody has
     * to read.
     *
     * <p>From whichever end of the range the caller wants the value nearest. Which end is a
     * question about the range and is asked here, where the arithmetic that answers it already is.
     * Decided by the caller instead, a reader that wanted the value beside a line reached for a
     * second way of getting one — "some value other than the line's" — and the two ways were one
     * policy said twice, only one of them on purpose. That is the shape a run bounded at both ends
     * was already lost to once (issue #903).
     *
     * <p><b>And nearest the number's usual place where the side it is entered from is one nobody
     * drew.</b> A date is near today ({@link UsualPlace}): a range of dates with no end below, or
     * with the calendar's first day for one, entered from below gives up the date in it nearest
     * today and not the first day there is. A side a rule drew is the range's own and is where the
     * value is taken, as the value beside a line is. Asked here and of every caller, so that no
     * reader of a range chooses a date by a rule of its own.
     */
    default Place somethingInside(Endpoint low, Endpoint high, Towards from, UsualPlace usual) {
        if (usual instanceof UsualPlace.Near near
                && near.leftOpenAt(from == Towards.ABOVE ? low : high, from == Towards.ABOVE)) {
            Place nearest = nearestTo(near, low, high);
            if (nearest != null) {
                return nearest;
            }
        }
        return entered(low, high, from);
    }

    /**
     * A value standing for the range from {@code low} to {@code high}, which no end of it is asked
     * for: where the number is usually near, where the range is left open on either side of it,
     * and otherwise from the low end, as {@link #somethingInside} enters it from below.
     *
     * <p>The other question from the one beside a line. A value standing for a class has no end
     * it wants to be beside, so a range of dates nobody bounded above is as open as one nobody
     * bounded below, and a date standing for it is the date in it nearest today. A range a rule
     * closed on both sides is entered from its end, so the values offered are the ones its rule
     * names.
     */
    default Place aPlaceInside(Endpoint low, Endpoint high, UsualPlace usual) {
        if (usual instanceof UsualPlace.Near near && near.leftOpenIn(low, high)) {
            Place nearest = nearestTo(near, low, high);
            if (nearest != null) {
                return nearest;
            }
        }
        return entered(low, high, Towards.ABOVE);
    }

    /** The place from {@code low} to {@code high} nearest {@code near}: it, where the range holds
     *  it, and the end on its side where the range stops short of it. */
    private Place nearestTo(UsualPlace.Near near, Endpoint low, Endpoint high) {
        Place above = entered(Endpoint.lower(low, Endpoint.inclusive(near.at())), high,
                Towards.ABOVE);
        return above != null ? above : entered(low, high, Towards.BELOW);
    }

    /**
     * Where a value of this order is looked for first where no rule says, or
     * {@link UsualPlace#NONE} where it has no such place and a value is taken from the ends of its
     * range.
     *
     * <p>A date at {@code today}, and a date-time and a moment at the start of it — the moment in
     * UTC, which is what a moment is written in. The ends of these orders are the first and the
     * last day the calendar has, and their counts start at 1970; a row written at either is no
     * case of anybody's domain. A time of day has no day to be near, and its order starts at
     * midnight, which is a time a reader writes.
     */
    default UsualPlace usualPlace(Today today) {
        Place at = switch (this) {
            case Days _ -> today.day();
            case Seconds _ -> DateTimes.secondOf(today.date().atStartOfDay());
            case Nanos _ -> Instants.nanoOf(today.date().atStartOfDay(ZoneOffset.UTC).toInstant());
            case Whole _, Dense _, SecondsOfDay _, Ordinal _, Text _ -> null;
        };
        if (at == null) {
            return UsualPlace.NONE;
        }
        OrderedInterval own = extent();
        return new UsualPlace.Near(at, own.low().at(), own.high().at());
    }

    /** The value {@code low} to {@code high} gives up from the end {@code from} names, as
     *  {@link #somethingInside} gives it where no usual place is asked of. */
    private Place entered(Endpoint low, Endpoint high, Towards from) {
        if (this instanceof Text) {
            return someStringInside(low, high, from);
        }
        Granularity spacing = spacing();
        if (spacing == Granularity.DISCRETE) {
            // Held inside what this order reaches before a count is taken from it. A range that runs
            // past an end of the order starts at a count this carrier holds nothing at, and
            // {@link #onTheGrid} refuses that count — so a range from before the first time of day
            // to a second inside the day offered the count it started at, which is no time, while
            // the first second of the day lay in the range and was never offered. Which is the
            // range giving up no value where it holds one, and it is this that decides what the
            // range gives up.
            OrderedInterval reaches = extent();
            Endpoint lo = whole(Endpoint.lower(low, reaches.low()), true);
            Endpoint hi = whole(Endpoint.upper(high, reaches.high()), false);
            if (!Endpoint.someValueLiesBetween(lo, hi)) {
                return null;
            }
            // Which end is taken is still the range's own, and only where it has one. Read off the
            // held ends instead, a range nothing bounds below is bounded by the order and the value
            // taken is the first count the order has — the least whole number there is, offered as
            // the row an author should write.
            Endpoint wanted = from == Towards.ABOVE ? low : high;
            Endpoint other = from == Towards.ABOVE ? high : low;
            Endpoint taken = from == Towards.ABOVE ? lo : hi;
            Endpoint away = from == Towards.ABOVE ? hi : lo;
            // And zero where nothing bounds it either way, whichever end was asked for: a range with
            // no end has no end to be near, and the order's own is not one -- reached for there, the
            // greatest whole number there is would be the row an author is handed.
            return wanted != null ? taken.at() : other != null ? away.at() : Count.ZERO;
        }
        if (!Endpoint.someValueLiesBetween(low, high)) {
            return null;
        }
        if (from == Towards.BELOW) {
            if (high == null) {
                return low == null ? Count.ZERO
                        : low.inclusive() ? low.at() : oneFrom(count(low), ExactRatio.ONE);
            }
            if (high.inclusive()) {
                return high.at();
            }
            // Open above, so the place is not the end. Halfway to the other end where there is one,
            // and one in where there is not.
            return low == null ? oneFrom(count(high), ExactRatio.ONE.negated())
                    : halfway(count(low), count(high));
        }
        if (low == null) {
            return high == null ? Count.ZERO
                    : high.inclusive() ? high.at() : oneFrom(count(high), ExactRatio.ONE.negated());
        }
        if (low.inclusive()) {
            return low.at();
        }
        // Open below, so the place is not the end. Halfway to the other end where there is one — a
        // count the dense carrier holds, and inside both — and one in where there is not.
        return high == null ? oneFrom(count(low), ExactRatio.ONE)
                : halfway(count(low), count(high));
    }

    /**
     * The count {@code by} from {@code at} on an order with no step, or null where this could not
     * hold it.
     *
     * <p>Not a step: this order has none, and one is only a distance that lands inside a range open
     * on the far side. Worked out exactly and made a count only at the end, so where the number is
     * one this has no room for, the answer is the null every caller here already reads as this
     * composing nothing — never the range holding nothing.
     */
    private static Count oneFrom(Count at, ExactRatio by) {
        return composed(at.exactly().plus(by));
    }

    /** The count halfway between two, or null where this could not hold it, for the same reason
     *  as {@link #oneFrom}. Exact, since half a decimal is a decimal. */
    private static Count halfway(Count low, Count high) {
        return composed(low.exactly().plus(high.exactly())
                .flatMap(summed -> summed.dividedBy(ExactRatio.of(2))));
    }

    /** The count a number is, or null where the arithmetic could not hold the number or the host
     *  had no room to write its count out: this composing nothing, which is what every caller here
     *  reads null as, and never the range holding nothing. */
    private static Count composed(ExactAnswer<ExactRatio> number) {
        return switch (number.flatMap(Count::written)) {
            case ExactAnswer.Held<Optional<Count>> held -> held.value().orElse(null);
            case ExactAnswer.Unheld<Optional<Count>> _ -> null;
        };
    }

    /**
     * A string inside a pair of ends, or null where nothing here names one.
     *
     * <p>An end the range holds is the string taken: it is what a boundary wants written anyway.
     * Below an end the range stops short of, the empty string is under every other one and is taken
     * — the least of them, and not a string this made up.
     *
     * <p>Above an end the range stops short of, nothing. Every string with that one as a prefix is
     * greater, so a value exists; which one it is is a choice, and a choice made here would be a
     * character this compiler picked appearing in a row somebody has to read. That is the same
     * restraint a decimal and a date-time already get above a strict bound, reached for the same
     * reason: the language names no next value, and inventing one tests a rule the model never
     * stated.
     */
    private static Place someStringInside(Endpoint low, Endpoint high, Towards from) {
        if (!Endpoint.someValueLiesBetween(low, high)) {
            return null;
        }
        // An end the range holds is the string taken, and the one the caller asked to be near first.
        // Only the lower one was looked at, so `"a" < x <= "b"` came back with nothing while holding
        // a value the model itself wrote two characters away.
        Endpoint first = from == Towards.ABOVE ? low : high;
        Endpoint second = from == Towards.ABOVE ? high : low;
        if (first != null && first.inclusive()) {
            return first.at();
        }
        if (second != null && second.inclusive()) {
            return second.at();
        }
        // Open above a string, and every string with that one as a prefix is inside. Which of them
        // is a choice, and a choice made here puts a character nobody wrote into a row somebody has
        // to read — the restraint a decimal and a date-time already get above a strict bound.
        if (low != null) {
            return null;
        }
        // Open below one, and the empty string is under every other. The least there is, not one
        // this made up.
        return high == null || !high.at().spelled().isEmpty()
                ? souther.compiler.numeric.Text.of("") : null;
    }

    /** An end moved onto the nearest whole count the range holds, which is always one it holds. */
    private static Endpoint whole(Endpoint end, boolean lower) {
        if (end == null) {
            return null;
        }
        java.math.RoundingMode away = lower ? java.math.RoundingMode.CEILING
                : java.math.RoundingMode.FLOOR;
        if (end.inclusive()) {
            return Endpoint.inclusive(count(end).rounded(away));
        }
        java.math.RoundingMode into = lower ? java.math.RoundingMode.FLOOR
                : java.math.RoundingMode.CEILING;
        Count step = count(end).rounded(into);
        Count beside = lower ? step.plus(1) : step.minus(1);
        // Where no count is the whole number beside it, the same whole numbers are the ones past
        // `step` itself, which says it without a number nothing holds.
        return beside == null ? Endpoint.exclusive(step) : Endpoint.inclusive(beside);
    }

    /** The count an end is at. Only reached from the arithmetic above, which every carrier that has
     * none skips before it gets here. */
    private static Count count(Endpoint end) {
        if (!(end.at() instanceof Count at)) {
            throw new IllegalStateException("a carrier with no counts reached the arithmetic: " + end);
        }
        return at;
    }

    /**
     * A place the position holds that is none of {@code singled}, or null where this found none.
     *
     * <p>Where the values step, the one beside a singled-out value is the nearest thing to it and is
     * tried first. Over a carrier whose values do not step there is no step to take: a value bounded
     * to `+[0, 1]+` and singled out at `+0.5+` steps to `+1.5+` and `+-0.5+`, both outside, and
     * neither says anything about whether the class has values — it holds `+0+`, `+1+` and everything
     * between. So the ends of what the position admits are asked, and a value between them, before
     * any step is.
     *
     * <p>Null is this having found none and never the class being empty. Nothing here enumerates a
     * range, so what a caller may say about an empty answer is that it composed nothing.
     *
     * <p><b>Both vocabularies a position is read in.</b> {@code within} is where the rules leave the
     * number this order counts, and {@code admits} is which values the declarations leave standing
     * — a rule about how many a value holds lands in the second and says nothing in the first. So
     * every candidate is put to both: asked of the range alone, a string bounded below by its
     * length is offered the empty string, which the declarations refuse.
     *
     * <p><b>What the set offers is asked of the set the class holds, and not of the position's.</b>
     * The values singled out are taken away first, and the value is looked for in what is left.
     * Asked the other way round — a value out of what the position admits, refused afterwards
     * where it is one of the singled ones — the answer would be no value at all whenever the set's
     * own first answer happened to be a value the class exists to exclude, and a class the
     * declarations leave inhabited would say nothing stands for it.
     *
     * @param admits which values the position holds, through whatever names they are written under
     * @param meter  what taking the singled values out of a language of them may cost. Handed in
     *               rather than made here: whose allowance a machine is built out of is the
     *               caller's to say, and an order that named one would be spending at every
     *               position without anything having granted it
     * @param usual  where the number is usually near ({@link #aPlaceInside}). Where a range left
     *               open on a side holds it, the place nearest it is tried before any other:
     *               a value singled out by a rule is no reason for the others to be chosen beside
     *               it, and a date other than one in 2300 is a date near today
     */
    default Place somethingOtherThan(PlacesApart singled, NumericDomain.Bounds within,
                                     ValueSet admits, Meter meter, UsualPlace usual) {
        Endpoint low = within == null ? null : within.min();
        Endpoint high = within == null ? null : within.max();
        Place nearUsual = usual instanceof UsualPlace.Near near && near.leftOpenIn(low, high)
                ? aPlaceInside(low, high, usual) : null;
        java.util.List<Place> stepped = new ArrayList<>();
        for (Place from : singled.places()) {
            if (from instanceof Count count) {
                // Where the values step, the step. Where they do not, the place one away is no
                // neighbour and only one more candidate, so a place this could not hold is left out
                // and the rest are still tried.
                if (spacing() == Granularity.DENSE) {
                    for (ExactRatio away : List.of(ExactRatio.ONE, ExactRatio.ONE.negated())) {
                        Count beside = oneFrom(count, away);
                        if (beside != null) {
                            stepped.add(beside);
                        }
                    }
                } else {
                    Count above = count.plus(1);
                    if (above != null) {
                        stepped.add(above);
                    }
                    Count below = count.minus(1);
                    if (below != null) {
                        stepped.add(below);
                    }
                }
            }
        }
        java.util.List<Place> inside = new ArrayList<>();
        if (within != null) {
            for (Endpoint end : java.util.Arrays.asList(within.min(), within.max())) {
                if (end != null && end.inclusive()) {
                    inside.add(end.at());
                }
            }
            // The range's own low end, as a range with no usual place is entered.
            inside.add(aPlaceInside(within.min(), within.max(), UsualPlace.NONE));
            // Between the place singled out and each end, which is where a range with no step still
            // has room once the ends themselves are singled out too.
            for (Place from : singled.places()) {
                for (Endpoint end : java.util.Arrays.asList(within.min(), within.max())) {
                    if (end != null) {
                        inside.add(somethingInside(Endpoint.exclusive(from), end, Towards.ABOVE,
                                UsualPlace.NONE));
                        inside.add(somethingInside(end, Endpoint.exclusive(from), Towards.ABOVE,
                                UsualPlace.NONE));
                    }
                }
            }
        }
        java.util.List<Place> tried = new ArrayList<>();
        if (nearUsual != null) {
            tried.add(nearUsual);
        }
        if (spacing() == Granularity.DENSE) {
            tried.addAll(inside);
            tried.addAll(stepped);
        } else {
            tried.addAll(stepped);
            tried.addAll(inside);
        }
        for (Place candidate : tried) {
            Place each = taken(candidate, singled, within, admits);
            if (each != null) {
                return each;
            }
        }
        // And the class's own values, once the order has nothing left to offer. What the loop above
        // does is prefer: the value beside the one singled out and the ends of the range read
        // better in a row than anything worked out of a set, and each of them is put to all three
        // ways of being refused. What it is not is exhaustive — so where every one of them is
        // refused, the question is asked of the values themselves and answered exactly.
        //
        // Asked here and not among them, because this builds a machine over strings. A position
        // whose rules say nothing about its values is the common case and the order answers it with
        // the first candidate it has, so the machine would be built at every position for an answer
        // already in hand.
        return somewhereIn(admits, rangeOf(within), singled, meter);
    }

    /** The run of this order {@code bounds} names, which is the whole of it where nothing bounds
     *  the position. */
    private static OrderedInterval rangeOf(NumericDomain.Bounds bounds) {
        return bounds == null ? new OrderedInterval(null, null)
                : new OrderedInterval(bounds.min(), bounds.max());
    }

    /**
     * {@code candidate} where the position holds it and the class it is wanted for does, or null.
     *
     * <p>One place the answer is decided, and every candidate goes through it. The two vocabularies
     * and the values singled out are three ways to be refused, and a candidate source that checked
     * two of them would be a value offered for a class by whichever route composed it.
     */
    private Place taken(Place candidate, PlacesApart singled,
                        NumericDomain.Bounds within, ValueSet admits) {
        // On the carrier's grid before it is asked anything. Halfway between two adjacent moments
        // is neither of them as a number and is one of them once written, so a class of everything
        // else was offered one of the values it exists to exclude.
        Place at = candidate == null ? null : onTheGrid(candidate);
        return at != null && (within == null || within.admits(at))
                && admitted(admits, at)
                && !singled.has(at) ? at : null;
    }

    /**
     * Whether the position's values take {@code at} in.
     *
     * <p>A place this order has no written value for is left in. What the set says is which values
     * the declarations leave, and a carrier that writes none of them back has nothing to put to it
     * — refused here, every class of a date would lose the representative the order composed.
     *
     * <p><b>For a candidate already in hand, and never for finding one.</b> A caller choosing a value
     * out of a run and asking this afterwards is the search stopping at the first thing it reached:
     * where the answer is no, the run may hold another value the set admits and this says nothing
     * about it, and a class the declarations leave inhabited comes back with no representative. What
     * finding one is is {@link #somewhereIn}, which narrows the search by the set instead of judging
     * what came back. This is asked where a candidate comes from a policy the set does not encode —
     * the end of a run a boundary is named for is one — and a caller that gets no for every such
     * candidate goes on to ask that one.
     */
    default boolean admitted(ValueSet admits, Place at) {
        Value wrote = valueAt(at);
        return wrote == null || admits.has(wrote);
    }

    /**
     * Every place {@code set} names on this order, in the order the set names them, where it names
     * finitely many; null where it does not.
     *
     * <p>The places an order with no step to take can still be walked through: the set says which
     * they are, so nothing has to be stepped to. A value the order holds no place for is left out,
     * as {@link #somewhereIn} leaves it out.
     */
    default List<Place> everyPlaceOf(ValueSet set) {
        if (!(set instanceof ValueSet.Finite finite)) {
            return null;
        }
        List<Place> out = new ArrayList<>();
        for (Value each : finite.values()) {
            Place at = placeOf(each);
            if (at != null) {
                out.add(at);
            }
        }
        return out;
    }

    /**
     * A place this order holds inside {@code range} that {@code set} admits and none of
     * {@code apart} stands at, or null where this composed none.
     *
     * <p><b>One question over the three at once, and never a value chosen out of one of them and
     * put to the others.</b> A value picked out of the set and refused afterwards for lying outside
     * the range is the search stopping at the first thing it happened to reach: the set may hold a
     * value inside the range and never be asked for it, and what a reader is told is that a class
     * the declarations leave inhabited has nothing to stand for it. The same the other way round
     * for the values held apart. So each of the three narrows what is looked through rather than
     * judging what came back.
     *
     * <p>Here because it is a crossing and this is where both directions of one are made. A set
     * knows which values it holds and nothing about what counts them: {@link ValueSet.Cofinite} is
     * every value of the carrier but a few, and which values those are is a question only an order
     * has an answer to.
     *
     * <p>What a source can carry, which is not the same as what the set holds: a set of control
     * characters has a value to offer and none to write, and a row nobody can paste is not a row.
     *
     * @param apart places whose values are not wanted, which is what a class away from the ones a
     *              body singled out is
     * @param meter what building the machine a set of strings needs may cost
     */
    default Place somewhereIn(ValueSet set, OrderedInterval range, PlacesApart apart, Meter meter) {
        Place inHand = somewhereInHand(set, range, apart);
        // Where the order's own candidates answered, that is the value: they read better in a row
        // than anything worked out of a machine, and the common case is a position whose rules say
        // nothing about its values.
        //
        // And where they did not, they are not a proof for a set of strings. What they are is a
        // handful, and a run away from that handful holds values none of them names — so the
        // question goes to the crossing below, which answers it exactly. Read as an answer, a rule
        // stating a run of the strings came back as one nothing could write a value in.
        if (inHand != null || !(this instanceof Text)) {
            return inHand;
        }
        OrderedInterval held = extent().meet(range);
        if (held.holdsNothing()) {
            return null;
        }
        return switch (set) {
            // The values kept out are in hand and the ones left are not, and a language names its
            // strings and does not list them: what is left of either inside the run and away from
            // the places held apart is a machine — which is the crossing between a set of strings
            // and a run of the order, and the reading of extents is where that is made.
            case ValueSet.Cofinite it -> writableIn(it, held, apart, meter);
            case ValueSet.Matching it -> writableIn(it, held, apart, meter);
            case ValueSet.Finite _, ValueSet.WholeRuns _, ValueSet.WholeSteps _ -> null;
        };
    }

    /**
     * The same crossing where it needs no machine: a place this order holds inside {@code range}
     * that {@code set} admits and none of {@code apart} stands at, found among the values the set
     * has in hand or the order's own candidates — or null where neither holds one.
     *
     * <p>For a caller with no allowance to spend on a machine. Null is not that the run holds no
     * such value, since a set of strings may hold one only a machine finds ({@link #somewhereIn});
     * it is that nothing in hand does.
     */
    default Place somewhereInHand(ValueSet set, OrderedInterval range, PlacesApart apart) {
        OrderedInterval held = extent().meet(range);
        if (held.holdsNothing()) {
            return null;
        }
        return switch (set) {
            // Named outright, so the first of them this order places inside the run and holds apart
            // from none.
            case ValueSet.Finite it -> it.values().stream().map(this::placeOf)
                    .filter(at -> at != null && held.admits(at) && !apart.has(at))
                    .findFirst().orElse(null);
            case ValueSet.Cofinite it -> firstHeldIn(held, anchorIn(range), it.excluded(), apart);
            // The one shape whose values are not in hand, and so none of them is.
            case ValueSet.Matching _ -> null;
            // Each run met with the run of the order in turn, and walked from its first number as
            // a run of the order is. Whole numbers, so only an order counted in ones holds them as
            // a run.
            case ValueSet.WholeRuns it -> {
                if (!(this instanceof Whole)) {
                    yield null;
                }
                for (WholeNumberRuns.Run run : wholeNumbersOf(it, held).runs()) {
                    OrderedInterval inside = new OrderedInterval(endAt(run.from()), endAt(run.to()))
                            .meet(held);
                    Place at = firstHeldIn(inside, anchorIn(inside), Set.of(), apart);
                    if (at != null) {
                        yield at;
                    }
                }
                yield null;
            }
            // Members of the progressions inside the run, taken one at a time from the one
            // nearest the run's low end and no more of them than the values held apart can stand
            // in front of.
            case ValueSet.WholeSteps it -> {
                if (!(this instanceof Whole)) {
                    yield null;
                }
                WholeNumberSet inside = it.numbers().and(WholeNumberSet.ofRuns(
                        WholeNumberRuns.between(held.low(), held.high())));
                BigInteger from = inside.least() != null ? inside.least()
                        : inside.nearestMember(BigInteger.ZERO, Set.of());
                // As many members as there are values held apart and one more: distinct members
                // cannot all be among those held apart, so the last of them is one that is not.
                for (int tried = 0; from != null && tried <= apart.count(); tried++) {
                    OrderedInterval one = new OrderedInterval(endAt(from), endAt(from));
                    Place at = firstHeldIn(one, anchorIn(one), Set.of(), apart);
                    if (at != null) {
                        yield at;
                    }
                    from = inside.leastAtOrAbove(from.add(BigInteger.ONE));
                }
                yield null;
            }
        };
    }

    /** The whole numbers of {@code set} inside {@code range}, read off the ends of both. */
    private static WholeNumberRuns wholeNumbersOf(ValueSet.WholeRuns set, OrderedInterval range) {
        return set.numbers().and(WholeNumberRuns.between(range.low(), range.high()));
    }

    /** An end held at {@code number}, or none where there is no number. */
    private static Endpoint endAt(BigInteger number) {
        return number == null ? null : Endpoint.inclusive(new Count(new BigDecimal(number)));
    }

    /**
     * A string of {@code set} that lies inside {@code held}, stands at none of {@code apart}, and a
     * source can carry, or null where the crossing names none or ran out.
     *
     * <p>Asked of the reading of extents whatever shape the set is in. Which strings a set holds
     * inside a run of the order is one question, and a set that lists the values it leaves out
     * answers it the same way a set that names a language does — that one is every string less a
     * handful, which is a language as much as any other. So the shapes differ in what they cost and
     * not in what they come to: asked one way for one of them, a rule stating a run of the strings
     * was answered as a rule nothing could write a value for.
     *
     * <p>What comes back is a value a source can carry, which is narrower than what the set holds: a
     * set whose strings are all control characters has a value to offer and none to write, and a row
     * nobody can paste is not a row.
     */
    private Place writableIn(ValueSet set, OrderedInterval held, PlacesApart apart, Meter meter) {
        Language strings = TextExtents.stringsIn(set, held, meter);
        // Only the words the run leaves in, which the language answers about for nothing. A word it
        // does not hold is one the machine built to take it out would be built to change nothing.
        Language left = strings == null ? null
                : strings.without(textsAt(apart).stream().filter(strings::has).toList(), meter);
        String some = left == null ? null : left.someWritten();
        return some == null ? null : souther.compiler.numeric.Text.of(some);
    }

    /**
     * The first value this order holds inside {@code range} that is neither excluded nor held
     * apart, or null where this composed none.
     *
     * <p>Where the values are looked for is what the order says about its own spacing, and never
     * how a place happens to be written. An order that steps runs out of values to rule out: the
     * two lists name finitely many between them, so a walk one longer than that reaches a value
     * neither of them names wherever the run holds one. An order with no step never runs out that
     * way — a run holding every number between two of them is not walked through by counting — so
     * what is looked at there is the stretches the named values leave, each of which the order can
     * already give up a value from.
     *
     * <p><b>One value is what is wanted, so one is what is made.</b> Each candidate is composed and
     * put to the run at once. Written as a list of them all and read afterwards, the walk composes
     * every value it might have needed before it looks at the first — and the first is the answer
     * almost always, while the walk is as long as the values ruled out. A position singling out a
     * great many strings would have a string of every length up to that many written out to answer
     * with the shortest.
     */
    private Place firstHeldIn(OrderedInterval range, Place from, Set<Value> excluded,
                              PlacesApart apart) {
        int named = excluded.size() + apart.count();
        // A string has no step and nothing between two others that this language names — the string
        // above one is a character nobody wrote. What it has is a least value with every longer one
        // after it, and the ones a source can carry are what a row wants, so the run is walked by
        // length through a letter anybody can paste. A run of the order bounded away from those
        // holds none of them, and what covers that is the ends of the run — among the candidates
        // before this is reached.
        if (this instanceof Text) {
            for (int step = 0; step <= named; step++) {
                Place at = heldAt(souther.compiler.numeric.Text.of("a".repeat(step)),
                        range, excluded, apart);
                if (at != null) {
                    return at;
                }
            }
            return null;
        }
        if (spacing() == Granularity.DENSE) {
            return betweenTheNamed(range, ruledOutIn(range, excluded, apart), excluded, apart);
        }
        if (!(from instanceof Count start)) {
            return null;
        }
        for (int step = 0; step <= named; step++) {
            Place above = heldAt(start.plus(step), range, excluded, apart);
            if (above != null) {
                return above;
            }
            Place below = heldAt(start.minus(step), range, excluded, apart);
            if (below != null) {
                return below;
            }
        }
        return null;
    }

    /**
     * {@code candidate} where this order holds it inside {@code range} and neither list names it,
     * or null.
     *
     * <p>One place a candidate is decided, whichever of the searches composed it. Each of them
     * deciding for itself is three readings of what a value away from the ones ruled out is, and
     * the day one of them learns about a fourth way of being refused the other two do not.
     */
    private Place heldAt(Place candidate, OrderedInterval range, Set<Value> excluded,
                         PlacesApart apart) {
        Place at = candidate == null ? null : onTheGrid(candidate);
        Value wrote = at == null ? null : valueAt(at);
        return wrote != null && range.admits(at) && !excluded.contains(wrote) && !apart.has(at)
                ? at : null;
    }

    /** The places inside {@code range} that {@code excluded} or {@code apart} names, in the order
     *  they lie in. */
    private List<Place> ruledOutIn(OrderedInterval range, Set<Value> excluded, PlacesApart apart) {
        List<Place> out = new ArrayList<>();
        for (Value each : excluded) {
            Place at = placeOf(each);
            if (at != null && range.admits(at)) {
                out.add(at);
            }
        }
        for (Place each : apart.places()) {
            if (range.admits(each)) {
                out.add(each);
            }
        }
        out.sort(null);
        return out;
    }

    /**
     * A value out of the first stretch {@code named} leaves inside {@code range} that holds one.
     *
     * <p>What a run with no step has instead of a walk. The values named are finitely many and the
     * run between two of them holds values without end, so a run holding anything the two lists do
     * not name holds it in one of these stretches — and which value a stretch gives up is the
     * order's own answer ({@link #somethingInside}) rather than a second way of writing a number.
     */
    private Place betweenTheNamed(OrderedInterval range, List<Place> named, Set<Value> excluded,
                                  PlacesApart apart) {
        Endpoint from = range.low();
        for (Place at : named) {
            Place found = heldAt(somethingInside(from, Endpoint.exclusive(at), Towards.ABOVE,
                            UsualPlace.NONE),
                    range, excluded, apart);
            if (found != null) {
                return found;
            }
            from = Endpoint.exclusive(at);
        }
        return heldAt(somethingInside(from, range.high(), Towards.ABOVE, UsualPlace.NONE), range,
                excluded, apart);
    }

    /**
     * Where a walk over {@code range} starts.
     *
     * <p>An end the caller named, and the count of nothing where it named neither. What the run is
     * met with is where the order stops, and every stepping order stops somewhere a walk would
     * never come back from — anchored there, a position nothing bounds is walked from the least
     * count there is and the value it composes is one no reader would write.
     *
     * <p>Asked of whether this order counts, and not of which carriers do. A walk that named them
     * would be a second list of the carriers with counts, and the day one is added the walk would
     * start nowhere at a carrier the rest of this answers about.
     *
     * <p><b>And a place the run holds, where a strict end names one it does not.</b> The walk spends
     * a step for each value it was told to keep away from, which is what makes it enough: a stretch
     * that long holds a value none of them names. Started at a value the run itself leaves out, the
     * first of those steps is spent arriving rather than searching, and a run whose values were all
     * held apart but one came back with nothing standing in it.
     */
    private Place anchorIn(OrderedInterval range) {
        Endpoint end = range.low() != null ? range.low() : range.high();
        if (end == null) {
            return counts() ? Count.ZERO : null;
        }
        if (end.inclusive() || spacing() != Granularity.DISCRETE
                || !(end.at() instanceof Count at)) {
            return end.at();
        }
        // The count beside the one named, which is where a run this order steps along begins. Null
        // where the order has no count there, which is the order saying the run begins nowhere.
        return onTheGrid(range.low() != null ? at.plus(1) : at.minus(1));
    }

    /** The strings standing at {@code places}, which is what a language can be asked to leave out. */
    private List<String> textsAt(PlacesApart places) {
        List<String> out = new ArrayList<>();
        for (Place at : places.places()) {
            if (valueAt(at) instanceof Value.Text text) {
                out.add(text.value());
            }
        }
        return out;
    }

    /**
     * The range of this order that {@code bounds} names, where {@code bounds} counts what this
     * order counts.
     *
     * <p>The one crossing between the two, and it is here because this is where a count and a value
     * of this order are the same fact said twice. What the numbers prove about a position is a pair
     * of ends in the count space its atom lives in; what a reading of an order holds is a pair of
     * ends on the order. The two are written the same way and are not the same thing — a day count
     * is a number and a date is not — so the crossing is a question about the carrier and never a
     * pair of ends passed across.
     *
     * <p>Nothing where this order counts nothing. A string stands in an order and no number stands
     * under it, so a bound in a count space is about some other position and not this one — and
     * saying it says nothing here is the difference between a reading that could not speak and one
     * that spoke and placed no edge.
     */
    default PositionRestriction within(NumericDomain.Bounds bounds) {
        return counts()
                ? new PositionRestriction.Within(new OrderedInterval(bounds.min(), bounds.max()))
                : new PositionRestriction.NotSpokenOf();
    }

    /**
     * Whether any value this order holds inside {@code range} is one {@code set} admits.
     *
     * <p>The one place a set of values and a range on an order are put together. Each of them is
     * read from the rules by a reading of its own, and neither has a word for what the other holds
     * — a pattern names no ends and an ordering names no finite set — so what they have in common
     * is a question about the order they are both about, and this is the order.
     *
     * <p><b>One position, and nothing about any other.</b> Which alternative of a reading survives
     * is a question about a whole product and belongs to whoever holds the alternatives
     * ({@link souther.compiler.values.AdmissibleValues#anyAlternativeAdmits}). What is answered here
     * is one position's, so that a carrier added later answers what a carrier has to answer and not
     * what a reading does.
     *
     * <p>{@link souther.compiler.values.Emptiness#UNDECIDED} where this order cannot say. A pattern over a carrier that is
     * not the strings is a set belonging to no position of this order rather than one this refuses,
     * and a machine the allowance will not pay for is a question that waits — neither of them is a
     * value being ruled out.
     *
     * @param meter what may be built to answer, where answering takes a machine
     */
    default souther.compiler.values.Emptiness meets(ValueSet set, OrderedInterval range, Meter meter) {
        return meets(set, range, meter, StringMachineAnswers.NONE);
    }

    /**
     * The same, borrowing a machine {@code machines} has already made where one is needed.
     *
     * @param machines where an answer about the strings somebody has already worked out is lent
     *                 from; what it lends costs {@code meter} nothing
     */
    default souther.compiler.values.Emptiness meets(ValueSet set, OrderedInterval range, Meter meter,
                                                    StringMachineAnswers machines) {
        if (set instanceof ValueSet.Matching it && !range.holdsNothing()) {
            return this instanceof Text ? stringsInside(it.language(), range, meter, machines)
                    : souther.compiler.values.Emptiness.UNDECIDED;
        }
        return meetsWithoutBuilding(set, range);
    }

    /**
     * Whether {@code set} is shown to admit no value this order holds inside {@code range}, so far
     * as that can be said without building anything.
     *
     * <p>For a reader holding no allowance and asking only for the refusal. A set that names its
     * values, or every value but a few, meets a range by looking at those few; a language names its
     * strings and does not list them, and what is left of it inside a range is a machine — so that
     * one is not shown to admit nothing here, which is a question that waits and not a value being
     * let in.
     */
    default boolean admitsNothingIn(ValueSet set, OrderedInterval range) {
        return meetsWithoutBuilding(set, range).isEmpty();
    }

    /** {@link #meets} of a set that is not a language, which needs nothing built. */
    private souther.compiler.values.Emptiness meetsWithoutBuilding(ValueSet set,
                                                                   OrderedInterval range) {
        if (range.holdsNothing()) {
            return souther.compiler.values.Emptiness.EMPTY;
        }
        return switch (set) {
            case ValueSet.Finite it -> anyOf(it.values(), range);
            // Every value of the order is admitted, and the range holds one.
            case ValueSet.Cofinite it -> it.excluded().isEmpty()
                    ? souther.compiler.values.Emptiness.NONEMPTY : somethingNotExcluded(it.excluded(), range);
            case ValueSet.Matching _ -> souther.compiler.values.Emptiness.UNDECIDED;
            // Whether a run reaches into the range, which the ends of both say.
            case ValueSet.WholeRuns it -> !(this instanceof Whole)
                    ? souther.compiler.values.Emptiness.UNDECIDED
                    : wholeNumbersOf(it, range).isNone() ? souther.compiler.values.Emptiness.EMPTY
                    : souther.compiler.values.Emptiness.NONEMPTY;
            // Whether the progressions reach into the range, which their ends and remainders say.
            case ValueSet.WholeSteps it -> !(this instanceof Whole)
                    ? souther.compiler.values.Emptiness.UNDECIDED
                    : it.numbers().and(WholeNumberSet.ofRuns(WholeNumberRuns.between(
                            range.low(), range.high()))).isNone()
                    ? souther.compiler.values.Emptiness.EMPTY
                    : souther.compiler.values.Emptiness.NONEMPTY;
        };
    }

    /**
     * Which values this order holds inside {@code range} that {@code set} admits.
     *
     * <p>{@link #meets} answering with the values rather than with whether there are any, for a
     * reader relating one position to another. Whether a denial between two blocks leaves anything
     * turns on which values each of them is left and not on whether it is left some, so the
     * question a relation asks is this one — and it is here, beside the answer about one position,
     * because a set and a range are put together in one place or in two that come to disagree.
     *
     * <p>Three answers, and the middle one is what keeps a relation cheap. A block left more values
     * than a caller will count is one that never runs out for want of a value to take, so a reader
     * relating a handful of blocks may stop counting rather than enumerate an order — and a block
     * this cannot say the values of is a block a relation says nothing about, which is what every
     * widening here is.
     *
     * @param atMost how many values a caller will count. Its own and not this order's: how many
     *               there have to be before the answer stops mattering is a question about what the
     *               caller is relating
     */
    default Admits valuesShared(ValueSet set, OrderedInterval range, int atMost) {
        OrderedInterval held = extent().meet(range);
        if (held.holdsNothing()) {
            return new Admits.These(Set.of());
        }
        return switch (set) {
            case ValueSet.Finite it -> named(it.values(), held, atMost);
            case ValueSet.Cofinite it -> placed(held, it.excluded(), atMost);
            // A language is a description of a machine rather than the set it comes to, and
            // building one to relate two positions would spend a position's allowance on a question
            // about a pair.
            case ValueSet.Matching _ -> new Admits.NotKnown();
            // Counted off the ends of the runs inside the range, and written down only where they
            // are few enough to be.
            case ValueSet.WholeRuns it -> {
                if (!(this instanceof Whole)) {
                    yield new Admits.NotKnown();
                }
                WholeNumberRuns inside = wholeNumbersOf(it, held);
                BigInteger many = inside.count();
                if (many == null || many.compareTo(BigInteger.valueOf(atMost)) > 0) {
                    yield new Admits.MoreThanCounted();
                }
                Set<Value> out = new LinkedHashSet<>();
                for (WholeNumberRuns.Run run : inside.runs()) {
                    for (BigInteger n = run.from(); n.compareTo(run.to()) <= 0;
                         n = n.add(BigInteger.ONE)) {
                        out.add(valueAt(new Count(new BigDecimal(n))));
                    }
                }
                yield Admits.of(out, atMost);
            }
            // Members counted off one at a time, and not at all beyond what a caller counts.
            case ValueSet.WholeSteps it -> {
                if (!(this instanceof Whole)) {
                    yield new Admits.NotKnown();
                }
                WholeNumberSet inside = it.numbers().and(WholeNumberSet.ofRuns(
                        WholeNumberRuns.between(held.low(), held.high())));
                Set<Value> out = new LinkedHashSet<>();
                BigInteger from = inside.least() != null ? inside.least()
                        : inside.nearestMember(BigInteger.ZERO, Set.of());
                if (inside.least() == null && from != null) {
                    // No least to count from, so the members are many unless few lie either side.
                    yield new Admits.MoreThanCounted();
                }
                for (BigInteger at = from; at != null; at = inside.leastAtOrAbove(
                        at.add(BigInteger.ONE))) {
                    if (out.size() >= atMost) {
                        yield new Admits.MoreThanCounted();
                    }
                    out.add(valueAt(new Count(new BigDecimal(at))));
                }
                yield Admits.of(out, atMost);
            }
        };
    }

    /**
     * The same, of a block whose positions may be on no order at all.
     *
     * <p>Here rather than at the caller, because a block on no order is a case of the question and
     * not a case of who is asking. Such a block has no range for its values to be met with, so a
     * set naming them is the whole of what it holds; every other shape is one only an order can say
     * the values of, since what a written set leaves out is every value there is. Answered where a
     * caller happens to notice the absence, that caller would be deciding what a value and an order
     * come to, which is what this type is for — and the second answer would count differently from
     * this one the first time either changed.
     */
    static Admits leftAt(Carrier carrier, ValueSet set, OrderedInterval range, int atMost) {
        if (carrier != null) {
            return carrier.valuesShared(set, range, atMost);
        }
        return set instanceof ValueSet.Finite it ? Admits.of(it.values(), atMost)
                : new Admits.NotKnown();
    }

    /** Which of {@code values} lie inside {@code range}, unknown where one of them is not a value
     *  this order places at all. */
    private Admits named(java.util.Set<Value> values, OrderedInterval range, int atMost) {
        Set<Value> out = new LinkedHashSet<>();
        for (Value each : values) {
            Place at = placeOf(each);
            if (at == null) {
                return new Admits.NotKnown();
            }
            if (range.admits(at)) {
                out.add(each);
            }
        }
        return Admits.of(out, atMost);
    }

    /** Which values {@code range} holds that {@code excluded} does not name, where they are few
     *  enough to write down. */
    private Admits placed(OrderedInterval range, Set<Value> excluded, int atMost) {
        List<Place> held = firstPlacesIn(range, atMost + excluded.size() + 1);
        if (held == null) {
            return new Admits.MoreThanCounted();
        }
        Set<Value> away = new LinkedHashSet<>();
        for (Value each : excluded) {
            Place at = placeOf(each);
            if (at == null) {
                return new Admits.NotKnown();
            }
            away.add(valueAt(at));
        }
        Set<Value> out = new LinkedHashSet<>();
        for (Place at : held) {
            Value value = valueAt(at);
            if (value == null) {
                return new Admits.NotKnown();
            }
            if (!away.contains(value)) {
                out.add(value);
            }
        }
        return Admits.of(out, atMost);
    }

    /**
     * The value at a place on this order, or null where this order has no way of writing one down.
     *
     * <p>{@link #placeOf} the other way round, and here for the reason that one is: a value and
     * where it sits are the same fact said twice, and the crossing between them is the carrier's.
     * The temporal carriers place no written value, so nothing here writes one back.
     */
    default Value valueAt(Place at) {
        return switch (this) {
            case Whole _, Dense _ -> Value.number(Count.number(at).at());
            case Text _ -> Value.text(((souther.compiler.numeric.Text) at).at());
            case Ordinal it -> Value.of(it.caseAt(at));
            case Days _, Seconds _, SecondsOfDay _, Nanos _ -> null;
        };
    }

    /** Whether one of {@code values} is inside {@code range}, undecided where a value of the set is
     *  not one this order places at all. */
    private souther.compiler.values.Emptiness anyOf(java.util.Set<Value> values, OrderedInterval range) {
        boolean placed = true;
        for (Value each : values) {
            Place at = placeOf(each);
            if (at == null) {
                placed = false;
            } else if (range.admits(at)) {
                return souther.compiler.values.Emptiness.NONEMPTY;
            }
        }
        return placed ? souther.compiler.values.Emptiness.EMPTY : souther.compiler.values.Emptiness.UNDECIDED;
    }

    /**
     * Whether {@code range} holds a value none of {@code excluded} is.
     *
     * <p>Answered by taking the values the range holds, and only as many of them as could be
     * excluded: a range holding more than that holds one of them whatever the exclusions are, and
     * counting further would be enumerating an order to answer a question about a handful of values.
     */
    private souther.compiler.values.Emptiness somethingNotExcluded(Set<Value> excluded, OrderedInterval range) {
        List<Place> held = firstPlacesIn(range, excluded.size() + 1);
        if (held == null) {
            return souther.compiler.values.Emptiness.NONEMPTY;
        }
        List<Place> away = new ArrayList<>(excluded.size());
        excluded.forEach(each -> {
            Place at = placeOf(each);
            if (at != null) {
                away.add(at);
            }
        });
        for (Place each : held) {
            if (away.stream().noneMatch(each::sameAs)) {
                return souther.compiler.values.Emptiness.NONEMPTY;
            }
        }
        return souther.compiler.values.Emptiness.EMPTY;
    }

    /**
     * The first {@code atMost} places {@code range} holds, or null where it holds more than that.
     *
     * <p>Null is the range holding more and never this declining to look: what it answers is a
     * question about how many, and a caller reads it as the range being wider than the values it
     * was asked about.
     */
    default List<Place> firstPlacesIn(OrderedInterval range, int atMost) {
        OrderedInterval held = extent().meet(range);
        Endpoint low = held.low();
        Endpoint high = held.high();
        if (low == null || high == null) {
            return null;
        }
        List<Place> out = new ArrayList<>();
        if (this instanceof Text) {
            souther.compiler.numeric.Text at = (souther.compiler.numeric.Text) low.at();
            if (!low.inclusive()) {
                at = at.justAbove();
            }
            while (Endpoint.someValueLiesBetween(Endpoint.inclusive(at), high)) {
                if (out.size() == atMost) {
                    return null;
                }
                out.add(at);
                at = at.justAbove();
            }
            return out;
        }
        if (spacing() == Granularity.DENSE) {
            // Between two places that are not one place there is always another, so a range holding
            // few values is a range holding one: both ends at one place, and both of them its own.
            return low.inclusive() && high.inclusive() && low.at().sameAs(high.at())
                    ? List.of(low.at()) : null;
        }
        Count first = Count.number(low.at());
        Count last = Count.number(high.at());
        if (!low.inclusive()) {
            first = first.plus(1);
        }
        if (!high.inclusive()) {
            last = last.minus(1);
        }
        // A step no count is has no count past it either, so the places end there.
        if (first == null || last == null) {
            return out;
        }
        for (Count at = first; at != null && at.compareTo(last) <= 0; at = at.plus(1)) {
            if (out.size() == atMost) {
                return null;
            }
            out.add(at);
        }
        return out;
    }

    /**
     * Whether any string {@code language} admits lies inside {@code range}.
     *
     * <p>The range is met with what this order holds first, so what is asked about is a stretch
     * whose ends are strings; the question itself is {@link TextExtents#inside}, asked of
     * {@code machines} so that a pair somebody has already asked about is answered from what they
     * made.
     */
    private souther.compiler.values.Emptiness stringsInside(Language language, OrderedInterval range,
                                                            Meter meter, StringMachineAnswers machines) {
        return machines.inside(language, extent().meet(range), meter);
    }

    /**
     * Where a written value sits on this order, or null where it is not a value of this order.
     *
     * <p>Beside {@link #placeOf(ObservedValue)} and not instead of it: that one places a value read
     * back from a run, and this one places a value a rule named. What they have in common is the
     * order, which is here, and what they differ in is where the value came from.
     *
     * <p>The temporal carriers place none. A date is ordered and has a count that stands for it, and
     * a rule naming one reaches the reading of the order rather than the reading of values — so
     * nothing ever asks this to place one, and answering would be a second way for a date to be
     * written down.
     */
    default Place placeOf(Value value) {
        return switch (this) {
            case Whole _, Dense _ -> value instanceof Value.Number it
                    ? onTheGrid(Count.of(it.value())) : null;
            case Text _ -> value instanceof Value.Text it
                    ? souther.compiler.numeric.Text.of(it.value()) : null;
            case Ordinal it -> value instanceof Value.Case one ? it.at(one.data()) : null;
            case Days _, Seconds _, SecondsOfDay _, Nanos _ -> null;
        };
    }

    /**
     * The count an observed value is on this carrier, or null where the value is not one of this
     * carrier's.
     *
     * <p>Null is about the value and not about this: a {@code Text} where a date was expected is a
     * value the position does not hold, and a caller with a reason to keep is the one that has it.
     *
     * <p>A newtype is not a step in a path, so what sits at a position may be the construction with
     * the value one inside it. Reached through rather than refused, which is how a wrapped number and
     * a bare one are the same count.
     */
    default Place placeOf(ObservedValue value) {
        ObservedValue at = value instanceof ObservedValue.Constructed c && c.field("value") != null
                ? c.field("value") : value;
        return switch (this) {
            // A whole number written as a decimal is the same count; whether the position admits a
            // fraction is the range's question and not this one's.
            case Whole _, Dense _ -> switch (at) {
                case ObservedValue.Integer i -> Count.of(i.value());
                case ObservedValue.Decimal d -> Count.of(d.value());
                case null, default -> null;
            };
            case Days _ -> at instanceof ObservedValue.Temporal t ? Dates.dayOf(t.iso()) : null;
            case Seconds _ ->
                    at instanceof ObservedValue.Temporal t ? DateTimes.secondOf(t.iso()) : null;
            case SecondsOfDay _ ->
                    at instanceof ObservedValue.Temporal t ? Times.secondOf(t.iso()) : null;
            case Nanos _ ->
                    at instanceof ObservedValue.Temporal t ? Instants.nanoOf(t.iso()) : null;
            // A case carries nothing but which case it is, so the observation is its name.
            case Ordinal ordinal ->
                    at instanceof ObservedValue.Unit u ? ordinal.at(u.type()) : null;
            case Text _ -> at instanceof ObservedValue.Text t
                    ? souther.compiler.numeric.Text.of(t.value()) : null;
        };
    }

    /**
     * The value a count stands for, as an observation of it would look.
     *
     * <p>The one place a count leaves the algebra. A date is a day count inside the ranges and a date
     * everywhere a person reads it, and the conversion sitting here is what keeps a cut, a report and
     * a fixture from disagreeing about which of the two a line is drawn at.
     */
    default ObservedValue valueOf(Place count) {
        return switch (this) {
            case Whole _ ->
                    new ObservedValue.Integer(Count.number(requiredOnGrid(count)).at().longValueExact());
            case Dense _ -> new ObservedValue.Decimal(Count.number(count).at());
            case Days _ -> new ObservedValue.Temporal(Dates.written(requiredOnGrid(count)));
            case Seconds _ -> new ObservedValue.Temporal(DateTimes.written(requiredOnGrid(count)));
            case SecondsOfDay _ -> new ObservedValue.Temporal(Times.written(requiredOnGrid(count)));
            case Nanos _ -> new ObservedValue.Temporal(Instants.written(requiredOnGrid(count)));
            case Ordinal ordinal -> new ObservedValue.Unit(ordinal.caseAt(count));
            case Text _ -> new ObservedValue.Text(count.spelled());
        };
    }

    /**
     * A count as an author would write the value it stands for. A report that printed the count
     * itself would name a line at a number nobody wrote.
     *
     * <p>The number and not how many places it was written to, which is the same thing that makes
     * two cuts one cut ({@link Place#key()}). A line an invariant and a {@code guard} both draw is
     * one line recorded once, and the spelling it keeps is whichever rule reached it first — so a
     * label that preserved places would print one line two ways depending on the order the rules
     * were read in.
     *
     * <p>Written through {@link Place#spelled}, which is that same number in digits. Naming a line
     * and writing one are two questions, and a reader here is asking the second.
     *
     * <p>A line may fall where the carrier has no value: a rule about a date shifted by a year of
     * days draws its line a year past the last date there is. The line is real and so is the way a
     * rule about it is read — the values on the near side are what the rule divides — but no date
     * is written there, so it is named by the count in the carrier's own unit, which no reader can
     * take for a value.
     */
    default String written(Place count) {
        return switch (this) {
            case Whole _, Dense _ -> count.spelled();
            case Days _ -> onTheGrid(count) == null ? "day " + count.spelled()
                    : Dates.written(count);
            case Seconds _ -> onTheGrid(count) == null ? "second " + count.spelled()
                    : DateTimes.written(count);
            case SecondsOfDay _ -> onTheGrid(count) == null ? "second of the day " + count.spelled()
                    : Times.written(count);
            case Nanos _ -> onTheGrid(count) == null ? "nanosecond " + count.spelled()
                    : Instants.written(count);
            // The case's name, which is the only thing a person ever writes at such a position. An
            // ordinal in a report would name a line at a number the model does not contain.
            case Ordinal ordinal -> ordinal.caseAt(count).name();
            // Bare, as a date and a case are. A row's own description is quoted text, so a quote
            // here ends it early and the rest of the line lands where the input goes.
            case Text _ -> count.spelled();
        };
    }
}
