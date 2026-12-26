package souther.compiler.check;

import souther.compiler.core.Core;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.WholeNumberRuns;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * The clauses reaching a value, read for where the numbers its operations answer stop.
 *
 * <p>The third reading of one clause tree, beside which values may stand at a position and where
 * the position's own order stops. A rule about how long the string at a place is says nothing about
 * which strings stand there and nothing about where they stop: it is a line on a whole number, and
 * that number is the one it is a line on.
 *
 * <p><b>Leaves, and not the connectives over them</b>, for the reason {@link OrderedReading} gives.
 * What a conjunction or a choice of these comes to is composed where both of the readings that
 * decide a branch's fate are held ({@link Confinement.Planned#either}), so a choice between two
 * bounds on one length settles to what the two of them leave together and a bound in a branch
 * nobody can be in settles to nothing. Read off the leaves alone, a bound written under a
 * {@code ||} would be a bound every value has to meet.
 *
 * <p><b>Only what an operation answers</b> ({@link DerivedNumber}). Where the values at a position
 * stop is the reading of ends' and is settled there; keyed alike, the two would be two mechanisms
 * over one order, and the line a report draws would be whichever of them was asked.
 *
 * <p><b>Which number a leaf is about is not decided here.</b> That is what the leaf states, and it
 * is answered where the arithmetic of the comparison is ({@link StatedLines}) — the same answer the
 * attribution of an end to a conjunct runs on. Asked again here, off which side is spelled as a
 * name, a rule whose coordinate is written inside an expression would be a rule this reading is not
 * about, and the choice above it would come back saying the model draws no line.
 *
 * <p>So this answers one question: whether a range can be read for the number the leaf states a
 * line on. A line it could not place leaves that number where it was and says so
 * ({@link Read.LeftOpen}), because the two are not the same fact — a number no rule spoke of
 * runs as far as it ever did, and one a rule stopped somewhere nobody worked out is a line this
 * compiler owes an answer for.
 */
final class BoundaryReading {

    private final Terms terms;
    /** Which number an expression is, for the numbers an operation answers of this value. */
    private final Map<FactSubject, DerivedNumber> byName;
    /** What each of those numbers is ordered on, under the number itself: a leaf is read for every
     *  clause of every value, so nothing here searches for one. */
    private final Map<DerivedNumber, Carrier> carriers;
    /** And what the clauses call each of them, for the same reason. */
    private final Map<DerivedNumber, FactSubject> subjects;
    /** Every name the clauses give each position itself, which is what a leaf this reads whole
     *  was about: a rule about how long the string at a place is is a rule about the place. */
    private final Map<RuleKey, Set<FactSubject>> positions;
    /** Whether a leaf read at an environment is worked out at every value the rules leave. */
    private final BiPredicate<Core, Denotations> workedOut;
    /** Where the rules leave the numbers, all of them together. */
    private final NumericDomain<FactSubject> left;

    private BoundaryReading(Terms terms, Map<FactSubject, DerivedNumber> byName,
                            Map<DerivedNumber, Carrier> carriers,
                            Map<RuleKey, Set<FactSubject>> positions,
                            BiPredicate<Core, Denotations> workedOut,
                            NumericDomain<FactSubject> left) {
        this.workedOut = workedOut;
        this.left = left;
        this.terms = terms;
        this.byName = byName;
        this.carriers = carriers;
        this.positions = positions;
        Map<DerivedNumber, FactSubject> named = new LinkedHashMap<>();
        byName.forEach((subject, number) -> named.put(number, subject));
        this.subjects = named;
    }

    /**
     * A reading with nothing to read, for a value none of whose places is measured.
     *
     * <p>Made once. Most values have no operation answering a number of them, and a leaf of every
     * clause of every one of them is read through this.
     */
    private static final BoundaryReading NOTHING =
            new BoundaryReading(null, Map.of(), Map.of(), Map.of(), (_, _) -> false, null);

    /**
     * The reading of the numbers {@code numbers} names, whose orders {@code carriers} gives, of the
     * positions {@code positions} names.
     *
     * <p>No environment is held, as the readings beside it hold none: which environment a leaf is
     * read at is where the leaf stands, and the fold hands that down.
     *
     * @param workedOut whether a leaf, at the environment it is read in, is worked out at every
     *                  value the rules leave. Asked of the leaf and not of the number it is about:
     *                  one number is written many ways, and each of them stops at values of its own
     * @param left      where the rules leave the numbers together, which is what the values of a
     *                  position are held to: a leaf is carried out on them where that is
     */
    static BoundaryReading of(Terms terms, Map<FactSubject, DerivedNumber> numbers,
                              Map<DerivedNumber, Carrier> carriers,
                              Map<RuleKey, Set<FactSubject>> positions,
                              BiPredicate<Core, Denotations> workedOut,
                              NumericDomain<FactSubject> left) {
        return numbers.isEmpty() ? NOTHING
                : new BoundaryReading(terms, new LinkedHashMap<>(numbers),
                        new LinkedHashMap<>(carriers), new LinkedHashMap<>(positions), workedOut,
                        left);
    }

    /** Whether this value has no number an operation answers, so no leaf of it is one this reads. */
    boolean holdsNoNumber() {
        return byName.isEmpty();
    }

    /**
     * What one leaf did to the number it states a line on.
     *
     * <p>Three answers and not a range beside a flag. A number no rule spoke of and one a rule
     * stopped somewhere nobody worked out are both absent from a range, and only the second is an
     * end this compiler owes an answer for — read off the range alone, the two are one.
     */
    sealed interface Read {

        /** The leaf states a line on none of the numbers this reading holds. */
        record NoLineStated() implements Read {}

        /**
         * It stops {@code number} inside {@code range}.
         *
         * @param takenOf the position the number is answered of, by every name the clauses give
         *                it. Empty where no name of this value stands for the position itself
         * @param carriedOut whether the values the reading of the position holds are ones the leaf
         *                holds of, and it is worked out at each of them
         */
        record Bounded(DerivedNumber number, FactSubject subject, OrderedInterval range,
                       OrderedRuns runs, Set<FactSubject> takenOf, boolean carriedOut)
                implements Read {

            public Bounded {
                takenOf = Set.copyOf(takenOf);
            }

            /**
             * The positions this leaf is read whole at, which is {@link #takenOf} where the range
             * holds a value and none where it does not.
             *
             * <p>Three states, and this answers only the first. A rule this reading could not
             * place is {@link LeftOpen}. A rule it read whose range holds a value is taken in. A
             * rule it read whose range holds none is read and admits nothing — which is not the
             * first state and is not taken in either: the question it raises about the position
             * is a real one, as for a comparison whose positions cancel to something no row
             * satisfies, and whether the input is empty is the one prover's to say. That it was
             * read is said beside the question, by the finding that its line falls outside what
             * its number ever holds.
             *
             * <p>And only where the reading of the position's values holds what the range leaves the
             * number ({@link BoundaryReading#carriedOutOn}). A range that reading holds more or less
             * of is a rule this one read and nobody carried out on the values.
             *
             * <p>And only where the leaf is worked out at each of those values. The range is the
             * rule over the whole numbers, and a value the program stops at working the rule out is
             * no value of the position: where the rules do not leave it out, the range bounds the
             * values and is not what the rule says of them.
             */
            Set<FactSubject> readWholeAt() {
                return carriedOut ? takenOf : Set.of();
            }
        }

        /**
         * It stops {@code number} somewhere nothing here worked out.
         *
         * <p>The line is named ({@link OpenEnd}) because what a choice does to it is about this
         * line and not about the number: a rule stating two lines on one length may have one of
         * them settled by an alternative and the other written where no alternative reaches, and
         * told apart by the number the second would answer for the first.
         */
        record LeftOpen(OpenEnd end, FactSubject subject) implements Read {}
    }

    private static final Read NOTHING_STATED = new Read.NoLineStated();

    /** Where one leaf leaves the number it states a line on, or nothing where it states none. */
    Read leaf(StatedLines.Statement stated, Core e, boolean positive, Denotations at) {
        if (!(stated instanceof StatedLines.Statement.OnADerivedNumber said)) {
            return NOTHING_STATED;
        }
        FactSubject subject = subjectOf(said.number());
        if (subject == null || !(Core.withoutStanding(e) instanceof Core.Binary bin)) {
            return NOTHING_STATED;
        }
        OrderedLeaf.Read<DerivedNumber> read = OrderedLeaf.of(bin, positive, at, terms,
                each -> byName.get(terms.subjectOf(each, at)), carriers::get);
        // The ends the rule states, held inside the order and with none of the order's own added.
        // Every count stops at the largest whole number whether or not a rule was written, and this
        // reading is read for the line an author drew — taken whole, every rule about a length
        // would put an end at a place no clause of it mentions.
        //
        // And the number the leaf was said to state a line on, which is not always one this reading
        // can find a side for: the arithmetic reaches a coordinate written inside an expression and
        // the walk over the two sides does not. Such a line is one this reading left open, and
        // saying so is what keeps a choice offering it from reading as a model that draws none.
        // A disequality on a number whose values are read back whole stops it nowhere and takes one
        // value out of it: no end is placed, and the runs say what is left. Where the number holds
        // no runs and the rules together leave it none of what is taken out, nothing is.
        if (read.left() instanceof OrderedLeaf.Left.PlacesNoEnd<DerivedNumber> excluding
                && excluding.number().equals(said.number()) && excluding.runs() != null
                && carriedOutOn(said.number(), excluding.runs())) {
            return new Read.Bounded(excluding.number(), subject, OrderedInterval.OPEN,
                    said.number().carriesOut(WholeNumberRuns.in(excluding.runs()))
                            ? excluding.runs()
                            : OrderedRuns.of(OrderedInterval.OPEN),
                    positions.getOrDefault(excluding.number().position(), Set.of()),
                    workedOut.test(e, at));
        }
        if (!(read.left() instanceof OrderedLeaf.Left.Leaves<DerivedNumber> it)
                || !it.number().equals(said.number())) {
            return new Read.LeftOpen(new OpenEnd(said.number()), subject);
        }
        // Whatever the ends came to, crossed ones included. That a rule leaves the number no value
        // is not that no rule spoke of it: the first takes every value of a choice into the
        // alternative beside it, and the second leaves that alternative saying nothing about the
        // number at all. Told apart where they compose ({@link BoundaryState}), and collapsed here
        // they would arrive there as one.
        OrderedRuns runs = OrderedRuns.of(it.stated());
        return new Read.Bounded(it.number(), subject, it.stated(), runs,
                positions.getOrDefault(it.number().position(), Set.of()),
                carriedOutOn(it.number(), runs) && workedOut.test(e, at));
    }

    /**
     * Whether a leaf leaving {@code number} in {@code runs} is carried out on the values the reading
     * of the position holds: it holds them to those runs, or to what all of the rules leave the
     * number, and that is inside them.
     *
     * <p>The second because that reading holds a number to what the rules leave it together and not
     * to what one leaf does. {@code Int.floorMod(value, 7) >= 3} is no one remainder; beside a rule
     * leaving three or less it is, and each of the two is then carried out.
     */
    private boolean carriedOutOn(DerivedNumber number, OrderedRuns runs) {
        WholeNumberRuns stated = WholeNumberRuns.in(runs);
        if (stated.isNone() || number.carriesOut(stated)) {
            return !stated.isNone();
        }
        WholeNumberRuns held = number.leftBy(left, byName);
        return number.isHeldAt(held) && held.and(stated).equals(held);
    }

    /** What the clauses call {@code number}, which is the name every other reader files it
     *  under. Kept the other way round beside {@link #byName} rather than searched for: a leaf is
     *  read for every clause of every value. */
    private FactSubject subjectOf(DerivedNumber number) {
        return subjects.get(number);
    }
}
