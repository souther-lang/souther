package souther.compiler.partition;

import souther.compiler.collect.SharingMap;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.EmptyInput;
import souther.compiler.inputs.NameReach;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.PositionsAStatementReads.ReadSubject;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.ReadThroughNames;
import souther.compiler.meaning.ValueIdentity;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.partition.OneOfEach.Step;
import souther.compiler.semantics.TakenAs;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * How a row for one border came to be looked for where it is: every condition on the way, in the
 * order the walk met them.
 *
 * <p>An account and not a place. Where a row is looked for is {@link #narrowing(SearchRegion)} and
 * {@link #requirements()} of what the declarations leave, and those are worked out from this
 * whenever somebody needs them — so they cannot come to say different things, because there is only
 * one of them. A pair kept side by side would be values that have to agree and nothing able to check
 * that they do: {@link SearchRegion} answers questions about values and does not say which
 * conditions it was built from, on purpose.
 *
 * <p><b>Three vocabularies, because a condition lands in one of them or in none.</b> What a
 * comparison states is a relation over values and what a fork states is which case a value turned
 * out to be, and neither says the other: a region has no word for a case, and a narrowing orders
 * nothing. The comparisons divide again, because the values a carrier holds are not always numbers:
 * an inequality over a form of them is the arithmetic's, and a position held against a written value
 * on an order that counts nothing is a bound on that order ({@link TakenConstraint}). And a truth
 * of a {@code Bool} position is neither: it is a value, which a region has no order for and a
 * narrowing has no case for ({@link #truths()}). So a search composing a row against this reads
 * them all, and what it still does not represent is {@link #declined()}.
 *
 * <p><b>This is what an answer keeps.</b> A region is a way of asking rather than something that
 * says what it is, and one kept in an answer carries the whole reading of a module's rules — down to
 * the store the reading was made against — into a value two compilations of one source have to
 * compare equal. What a reader of a finished search wants from it is what the way declined, which is
 * here; what a search wants is the region, and a search is where the region is built.
 *
 * <p>What a report may say from this is what the entries say and no more. That some condition was
 * declined does not make the region wider than the rows that reach the border: a condition the
 * arithmetic could not take in may have been implied by the ones it did, or may hold everywhere.
 * What is known is that not everything on the way is represented in it.
 *
 * <p><b>Two questions, and only one of them gives a condition up.</b> Whether a row takes the way
 * is asked of every condition on it, each of the element it was read of ({@link #along}). What a
 * composer is handed of it is said at positions, which have room for one element of a container
 * each, so that is the way as the border holds its elements ({@link #ofOneElementEach}): what
 * {@link #narrowing}, {@link #requirements}, {@link #truths} and {@link #takenIn} state, with the
 * rest among the {@link #declined()}.
 *
 * @param onTheWay every condition on it, as the walk met it
 * @param border   the elements the border is read of, by the names it is read through
 */
public record WayToTheBorder(List<OnTheWay> onTheWay, ElementsNamed border) {

    /** Nothing on the way to take in.
     *
     * <p>Which is a border of a rule that is about the values rather than about a place in a body:
     * an invariant holds wherever a value stands, so there is nowhere for a row to have come from.
     * Said by the empty account rather than by the absence of one. */
    public static final WayToTheBorder UNTOUCHED =
            new WayToTheBorder(List.of(), ElementsNamed.NONE);

    public WayToTheBorder {
        onTheWay = List.copyOf(onTheWay);
        Objects.requireNonNull(border, "the elements the border is read of, or none");
    }

    /**
     * {@code onTheWay} as a way that is only asked whether a row arrives: to no border, so the
     * first name met for each element is the one its element is composed by.
     *
     * <p>What it leaves out only widens the region the way states, so every row that arrives is
     * still in it. It is no way to look for a value of an element in: a point at one element
     * composed with a region kept to another element's name is a point refuted for no reason.
     */
    public WayToTheBorder(List<OnTheWay> onTheWay) {
        this(onTheWay, ElementsNamed.NONE);
    }

    /** The conditions on it as statements of one value at each position, which is what a composer
     *  and a region are handed ({@link ElementsOnTheWay}): each as it stands, or declined where it
     *  reads an element through another name than the way holds it by. */
    public List<OnTheWay> ofOneElementEach() {
        return ElementsOnTheWay.of(onTheWay, border).entries();
    }

    /** {@code entries}, which state what a row past this way is past as well or instead, holding
     *  each element by the name this way holds it by. */
    WayToTheBorder holdingItsElements(List<OnTheWay> entries) {
        return new WayToTheBorder(entries, ElementsOnTheWay.of(onTheWay, border).held());
    }

    /** Whether {@code entry} and everything inside it reads each element through one name, and
     *  through no other than this way holds it by. */
    boolean holdsTheElementsOf(OnTheWay entry) {
        return ElementsOnTheWay.namedIn(entry).ofOneValueEachBeside(
                ElementsOnTheWay.of(onTheWay, border).held());
    }

    /** Whether each element anything on this way reads, inside a condition as much as beside one,
     *  is read through one name: then a position stands for one value along the whole of it. */
    boolean readsEachElementByOneName() {
        return ElementsOnTheWay.namedInEach(onTheWay).ofOneValueEachBeside(border);
    }

    /**
     * Whether a row reaches the border whatever it holds: nothing on the way asks anything of it,
     * and nothing on the way went unread.
     *
     * <p>Which is what makes a value the declarations admit a row at the border. Where something on
     * the way does ask — a comparison taken in, a narrowing, a condition this reading declined — a
     * value the declarations admit may be one no row arriving at the border holds, and what the
     * declarations prove about it is about the position and not about the border.
     */
    public boolean asksNothingOfARow() {
        return onTheWay.stream().allMatch(each ->
                each instanceof OnTheWay.Settled settled && settled.thisWay());
    }

    /**
     * {@code base} narrowed by what of the {@link OnTheWay.TakenIn} entries a region can say, in
     * the order they are written.
     *
     * <p>Three things hold of what comes back, and the first two are {@link SearchRegion}'s own:
     *
     * <pre>what reaches the border ⊆ this ⊆ what the declarations leave</pre>
     *
     * <p>A {@link OnTheWay.Declined} entry never narrows it — it is the record that something on the
     * way is not represented in what comes back. Nor does a {@link OnTheWay.Settled} one, which asks
     * nothing of a row or is a way none takes ({@link #neverComesOut}).
     *
     * <p>And what a {@link OnTheWay.TakenIn} entry asks is what a composer builds a row to meet;
     * the region carries the part of it a region can say, which is settled where the entry is made
     * rather than hoped for here. A relation is that whole; that some element meets something is
     * the container holding one; that every element does is nothing a region says, since a
     * container holding none meets it and a region reads a term inside the elements as one that is
     * there. Nor is the region narrower for each relation: a constraint the rules already hold is
     * taken in again and leaves it where it was. What holds is the one thing a reader of an account
     * acts on — that the region a search runs over admits every row that meets what was taken in.
     */
    public SearchRegion narrowing(SearchRegion base) {
        List<RowDemand.OnARemainder> remainders = new ArrayList<>();
        for (OnTheWay each : ofOneElementEach()) {
            if (each instanceof OnTheWay.TakenIn(var _, RowDemand.OnARemainder remainder, var _,
                    var _)) {
                remainders.add(remainder);
            }
        }
        return withTheYearsLeftBy(base.narrowingsKept().through(base, takenIntoTheRegion(),
                TakenConstraint::narrowing), remainders);
    }

    /**
     * {@code region}, narrowed by what a way takes into it ({@link #takenIntoTheRegion}), with the
     * days of each date held to the years {@code remainders} leave it ({@link #withTheYearsItLeaves}):
     * what a region is narrowed by that is no constraint a region takes in, and which every reader
     * that narrows a region by a way's statements again takes in after them, as {@link #narrowing}
     * does.
     */
    static SearchRegion withTheYearsLeftBy(SearchRegion region,
                                           List<RowDemand.OnARemainder> remainders) {
        SearchRegion narrowed = region;
        for (RowDemand.OnARemainder each : remainders) {
            narrowed = withTheYearsItLeaves(narrowed, each);
        }
        return narrowed;
    }

    /**
     * {@code region} with the days of a date held to the ones whose year leaves a remainder
     * {@code remainder} does, where it is a remainder of the year of one date alone.
     *
     * <p>The class a remainder leaves is no run, so {@link #takenInBy} gives a region nothing of
     * it, and a search for the date chose it first and met the remainder after: a date standing
     * where the year leaves another one. Held here, the days the search offers are ones the year
     * of which leaves it.
     */
    private static SearchRegion withTheYearsItLeaves(SearchRegion region,
                                                     RowDemand.OnARemainder remainder) {
        LinearForm<NumericTerm> dividend = remainder.remainder().overTheInput();
        if (dividend.coefs().size() != 1 || !dividend.constant().isWhole()
                || !(dividend.constant().floor() instanceof ExactAnswer.Held<BigInteger>(
                        BigInteger moved))
                || remainder.remainder().divisor().compareTo(MOST_DIVISOR_A_YEAR_IS_HELD_BY) > 0) {
            return region;
        }
        Map.Entry<NumericTerm, ExactRatio> only = dividend.coefs().entrySet().iterator().next();
        if (!only.getValue().equals(ExactRatio.ONE)
                || !(only.getKey() instanceof NumericTerm.TakenOf year)
                || !(year.takenAs() instanceof TakenAs.PartOfDate(var part))
                || part != TakenAs.DatePart.YEAR
                || year.transformation().translation().offsetDays() != 0) {
            return region;
        }
        int divisor = remainder.remainder().divisor().intValueExact();
        return region.assumingTheYearLeaves(new NumericTerm.ValueOf(year.position()), divisor,
                yearsLeaving(moved, divisor, remainder.leaves()));
    }

    /**
     * The remainders by {@code divisor} a year may leave where the year moved by {@code moved}
     * leaves one that {@code leaves} holds: each such remainder less the move.
     *
     * <p>The move is any whole number, so it is reduced by the divisor before it is taken from
     * anything, and not narrowed to the bits a machine integer holds, which leaves another
     * remainder.
     */
    static Set<Integer> yearsLeaving(BigInteger moved, int divisor, WholeNumberRuns leaves) {
        int shift = moved.mod(BigInteger.valueOf(divisor)).intValueExact();
        Set<Integer> years = new TreeSet<>();
        BigInteger last = BigInteger.valueOf(divisor - 1L);
        // Each run is taken between the remainders there are, which is as many numbers as the
        // divisor and no more, whatever the ends of the run are.
        for (WholeNumberRuns.Run run : leaves.runs()) {
            if ((run.from() != null && run.from().compareTo(last) > 0)
                    || (run.to() != null && run.to().signum() < 0)) {
                continue;
            }
            int from = (run.from() == null || run.from().signum() < 0) ? 0
                    : run.from().intValueExact();
            int to = (run.to() == null || run.to().compareTo(last) > 0) ? divisor - 1
                    : run.to().intValueExact();
            IntStream.rangeClosed(from, to)
                    .forEach(left -> years.add(Math.floorMod(left - shift, divisor)));
        }
        return years;
    }

    /** How large a divisor of a year a date is held to what it leaves of: the walk of the days of
     *  the class goes no further than a few cycles of the calendar, and says some may be left
     *  where the class repeats in more than that. */
    private static final BigInteger MOST_DIVISOR_A_YEAR_IS_HELD_BY = BigInteger.valueOf(400);

    /**
     * What {@link #narrowing} takes into a region, in the order it takes it in: the region a way
     * leaves is the base with each of these taken in, and the years the remainders of the way
     * leave a date ({@link #withTheYearsLeftBy}), and nothing else.
     */
    public List<TakenConstraint> takenIntoTheRegion() {
        List<TakenConstraint> out = new ArrayList<>();
        for (OnTheWay each : ofOneElementEach()) {
            out.addAll(takenInBy(each));
        }
        return List.copyOf(out);
    }

    /**
     * Whether no input takes this way, proved: the walk a composer reads ({@link #along}), with the
     * numbers each condition states taken into {@code declarations} as it goes, so that a way of
     * several is closed where the numbers chosen along it leave nothing, and not only where two
     * conditions ask for two cases.
     *
     * <p>Only a proof: what the region cannot take in leaves it as it was, a walk stopped by a
     * figure proves nothing, and neither does a group of choices closing beside a group that was
     * not looked at. Numbers inside a container are not taken in, since a region reads such a term
     * as the one element there and the way may be about two.
     *
     * <p>{@code takesIn} is asked before each condition is taken into the region, and a condition
     * it refuses is taken in as nothing: the region stays as it was, which proves nothing past it.
     */
    Optional<NoInputTakesIt> takenByNoInput(SearchRegion declarations, BooleanSupplier takesIn) {
        return OneOfEach.walk(onTheWay, numbered(declarations, takesIn),
                CompositionBudget.CHOICES_ON_A_WAY_LOOKED_AT,
                CompositionBudget.WAYS_A_WAY_IS_LOOKED_ALONG)
                instanceof OneOfEach.Walked.Closed<OnTheWay, NoInputTakesIt>(var _, var why)
                ? Optional.of(why) : Optional.empty();
    }

    /** What a way holds together so far, beside what its numbers leave of the input. */
    private record Numbered(HeldTogether held, SearchRegion region) {}

    /** {@link #ASKED_OF_A_ROW}, with what the numbers of each entry leave of {@code declarations}
     *  taken in as well, wherever {@code takesIn} lets one more be. */
    private static OneOfEach.Vocabulary<OnTheWay, Numbered, NoInputTakesIt> numbered(
            SearchRegion declarations, BooleanSupplier takesIn) {
        return new OneOfEach.Vocabulary<>() {

            @Override
            public List<List<OnTheWay>> alternatives(OnTheWay entry) {
                return ASKED_OF_A_ROW.alternatives(entry);
            }

            @Override
            public Set<TermPath> positions(OnTheWay entry) {
                return ASKED_OF_A_ROW.positions(entry);
            }

            @Override
            public Numbered nothing() {
                return new Numbered(ASKED_OF_A_ROW.nothing(), declarations);
            }

            @Override
            public Step<Numbered, NoInputTakesIt> with(Numbered so, OnTheWay entry) {
                if (entry instanceof OnTheWay.Counted counted) {
                    return CountedWays.admits(this, so, counted);
                }
                return switch (takenIn(so.held(), entry)) {
                    case Step.Closed<HeldTogether, Reachability> closed -> Step.Closed.workedOut(
                            () -> new NoInputTakesIt.TheConditionsClash(switch (closed.why()) {
                                case Reachability.NothingReaches(var what) ->
                                        new NoInputTakesIt.Clash.TwoAtOnce(what);
                                case Reachability.NothingComesOutThatWay(var condition) ->
                                        new NoInputTakesIt.Clash.NeverComesOutSo(condition);
                                case Reachability.NumbersLeaveNone numbers ->
                                        new NoInputTakesIt.Clash.RemaindersLeaveNone(numbers);
                                case Reachability.Reaching _ -> throw new IllegalStateException(
                                        "a way taken in closes on why nothing reaches it");
                            }));
                    case Step.Held<HeldTogether, Reachability>(var held) -> {
                        SearchRegion region = ofOnePosition(entry) && takesIn.getAsBoolean()
                                ? narrowedBy(so.region(), entry) : so.region();
                        Optional<EmptyInput> empty = region == so.region() ? Optional.empty()
                                : region.emptiness();
                        yield empty.isPresent()
                                ? new Step.Closed<>(new NoInputTakesIt.TheNumbersLeaveNone(
                                        empty.get()))
                                : new Step.Held<>(new Numbered(held, region));
                    }
                };
            }
        };
    }

    /**
     * Each way {@code able} is split into ({@link Reachability.Reaching#along}), at the same place,
     * its conditions as the walk chose them ({@link Reachability.Ways#chosenAs}) taken in over
     * {@code declarations}, the declarations {@code able} was read over, and ready to be asked
     * what more beside it would leave: an empty one where the walk left some of its conditions
     * unchosen there.
     *
     * <p>Worked out once for the way and asked as often as anyone likes: each question takes what
     * it asks in beside what the way already took in, and leaves that as it was.
     */
    public static List<Optional<Assuming>> assumingAlong(Reachability.Reaching able,
                                                         SearchRegion declarations) {
        OneOfEach.Vocabulary<OnTheWay, Numbered, NoInputTakesIt> vocabulary =
                numbered(declarations, () -> true);
        return able.ways().chosenAs().stream()
                .map(chosen -> chosen.map(entries -> new Assuming(vocabulary,
                        Assuming.taken(vocabulary, vocabulary.nothing(), entries))))
                .toList();
    }

    /**
     * One way chosen to the end, taken in, asked what more beside it would leave.
     *
     * <p>Held for as long as a question about the way is being asked, and kept by nothing that is
     * an answer: what it holds is how far a walk got, which no answer is about.
     */
    public static final class Assuming {

        private final OneOfEach.Vocabulary<OnTheWay, Numbered, NoInputTakesIt> vocabulary;

        /** What the way took in, or null where taking it in left no row. */
        private final Numbered taken;

        private Assuming(OneOfEach.Vocabulary<OnTheWay, Numbered, NoInputTakesIt> vocabulary,
                         Numbered taken) {
            this.vocabulary = vocabulary;
            this.taken = taken;
        }

        /** {@code entries} taken in after {@code so}, or null where some of them leave no row. */
        private static Numbered taken(OneOfEach.Vocabulary<OnTheWay, Numbered, NoInputTakesIt>
                                              vocabulary, Numbered so, List<OnTheWay> entries) {
            Numbered at = so;
            for (OnTheWay entry : entries) {
                if (!(vocabulary.with(at, entry)
                        instanceof Step.Held<Numbered, NoInputTakesIt>(var held))) {
                    return null;
                }
                at = held;
            }
            return at;
        }

        /**
         * Whether {@code more}, taken in beside the way, is shown to leave no row: a proof where
         * true, and nothing at all where false. A choice among them leaves none only where every
         * way of it leaves none.
         *
         * <p>True only on a proof that no input takes them together: cases or truths asked two
         * ways, counts or remainders that leave nothing, or a region of the declarations shown
         * empty. A count whose choices were not walked to the end is taken in as leaving rows
         * ({@link CountedWays#admits}), and an entry nothing here reads leaves the way as it was,
         * so running out of a figure, or not reading something, is never a proof here.
         */
        public boolean leavesNone(List<OnTheWay> more) {
            if (taken == null) {
                return true;
            }
            // Walked a choice at a time: each alternative of an entry that comes out one of several
            // ways, and an entry that does not taken in beside what is already. A way that closes
            // is an end, and so is one that takes everything in and is still open — which is a row
            // left, and ends the walk. A proof only where every end was reached and each closed:
            // a walk the figure stopped proves nothing closed
            // ({@link CompositionBudget#CHOICES_ON_A_WAY_LOOKED_AT}).
            return DepthFirst.walk(new Left(taken, more),
                    new Tries(CompositionBudget.CHOICES_ON_A_WAY_LOOKED_AT.maximum()),
                    this::past, open -> false) == DepthFirst.Walked.EVERY_END_REACHED;
        }

        /** Each way past {@code at} of its first entry still to take in: the way of each of its
         *  alternatives, or of it taken in, and none where taking it in closes the way. Null where
         *  everything was taken in. */
        private Iterable<Left> past(Left at) {
            if (at.more().isEmpty()) {
                return null;
            }
            OnTheWay first = at.more().getFirst();
            List<OnTheWay> rest = at.more().subList(1, at.more().size());
            List<List<OnTheWay>> ways = vocabulary.alternatives(first);
            if (ways != null) {
                return () -> ways.stream().map(one -> {
                    List<OnTheWay> along = new ArrayList<>(one);
                    along.addAll(rest);
                    return new Left(at.so(), along);
                }).iterator();
            }
            return switch (vocabulary.with(at.so(), first)) {
                case Step.Closed<Numbered, NoInputTakesIt> _ -> List.of();
                case Step.Held<Numbered, NoInputTakesIt>(var held) -> List.of(new Left(held, rest));
            };
        }

        /** What a way took in so far, and what is still to take in beside it. */
        private record Left(Numbered so, List<OnTheWay> more) {}
    }

    /** Whether every position {@code entry} asks about is one value of a run's own, outside every
     *  container. */
    static boolean ofOnePosition(OnTheWay entry) {
        return ASKED_OF_A_ROW.positions(entry).stream().noneMatch(TermPath::insideAContainer);
    }

    /** {@code region} with what the one entry {@code each} says of a row taken in
     *  ({@link #narrowing}). */
    private static SearchRegion narrowedBy(SearchRegion region, OnTheWay each) {
        for (TakenConstraint taken : takenInBy(each)) {
            region = taken.narrowing(region);
        }
        return region;
    }

    /** What the one entry {@code each} takes into a region, in order ({@link #narrowing}). */
    private static List<TakenConstraint> takenInBy(OnTheWay each) {
        // What a narrowing says on the position's own order, which a region can carry: the
        // cases it leaves out are values no row past it holds.
        if (each instanceof OnTheWay.Narrowed narrowed) {
            return List.copyOf(narrowed.onItsOrder());
        }
        if (each instanceof OnTheWay.TakenIn taken) {
            return switch (taken.demand()) {
                // Taken in, and the region is asked to take it in: an entry here is one the
                // region said it could carry when the walk recorded it.
                case RowDemand.Relational(var relation) -> List.of(relation);
                // That some element meets these says nothing every row past it holds of each
                // element, so the region is narrowed only by the container holding one. What
                // the element meets is composed where the row is.
                case RowDemand.Exists(var _, var _, var holdingOne, var _) ->
                        List.of(holdingOne.constraint());
                // That every element meets these, which a container holding none does. A
                // region reads a term inside the elements as the value of one that is there,
                // so narrowed on, it would leave nothing where the rules leave the element
                // nothing — and the way past an empty container would be proved closed. And
                // the container is not held to holding none either, since elements meeting
                // these are a way past it too.
                case RowDemand.ForAll _ -> List.of();
                // How many elements meet a statement, which is no number a region holds.
                case RowDemand.SoMany _ -> List.of();
                // The values of a form that leave a remainder are a class, which a region holds
                // no run of.
                case RowDemand.OnARemainder _ -> List.of();
                // A statement no composer writes toward, which a region holds nothing of.
                case RowDemand.ForTheRun _ -> List.of();
                // Which of two values stands at a position no region measures. The row is
                // written with it where the row is composed, and the region says nothing of it.
                case RowDemand.ATruth _ -> List.of();
                // Two values being one on no order, which no region measures either.
                case RowDemand.OneValueAtBoth _ -> List.of();
            };
        }
        return List.of();
    }

    /**
     * What has to be true of the parameters for a row to reach the border, off the narrowings the
     * way took in.
     *
     * <p>The other half of what a region is. A region says which numbers a position may hold and has
     * no word for which case a value turned out to be, so a fork on the way lands here — and a
     * composer holding both is holding the whole of what this reading could state.
     *
     * <p>Or nothing, where two narrowings on the way cannot hold together. That is a way no row
     * takes, which is a fact about the model and not something to compose against: read as an
     * absence of requirements, a row would be composed for a border down a path nothing reaches.
     */
    public Requirements.Merge requirements() {
        Requirements out = Requirements.NONE;
        for (OnTheWay each : ofOneElementEach()) {
            if (each instanceof OnTheWay.Narrowed narrowed) {
                Requirements.Merge both = out.merge(narrowed.requirements());
                if (!(both instanceof Requirements.Merge.Merged merged)) {
                    return both;
                }
                out = merged.requirements();
            }
        }
        return new Requirements.Merge.Merged(out);
    }

    /**
     * Which value each {@code Bool} position the way read is asked to hold, off the truths it took
     * in — the third of what a row has to be, beside {@link #narrowing} and {@link #requirements}.
     *
     * <p>Or the position asked for both, which is a way no row takes for the reason two narrowings
     * no position holds together are: whichever condition said which, no value is both.
     */
    public TruthsAsked.Merge truths() {
        List<RowDemand.ATruth> asked = new ArrayList<>();
        for (OnTheWay each : ofOneElementEach()) {
            if (each instanceof OnTheWay.TakenIn(var _, RowDemand.ATruth truth, var _, var _)) {
                asked.add(truth);
            }
        }
        return TruthsAsked.of(asked);
    }

    /**
     * What the way asks of a row, each where it was taken in. Only some of them narrow a region
     * built from this: what every element meets leaves it as it is, since a container holding none
     * meets it.
     */
    public List<OnTheWay.TakenIn> takenIn() {
        List<OnTheWay.TakenIn> out = new ArrayList<>();
        for (OnTheWay each : ofOneElementEach()) {
            if (each instanceof OnTheWay.TakenIn taken) {
                out.add(taken);
            }
        }
        return List.copyOf(out);
    }

    /**
     * The first condition on the way that no row brings out the way the walk went, or empty where
     * every one of them can be.
     *
     * <p>A fact about the model, as two narrowings no position can hold together are
     * ({@link #requirements()}): a border down such a way is one nothing reaches, and a row
     * composed for it would be one for a way no input takes.
     */
    public Optional<OnTheWay.Settled> neverComesOut() {
        for (OnTheWay each : onTheWay) {
            if (each instanceof OnTheWay.Settled settled && !settled.thisWay()) {
                return Optional.of(settled);
            }
        }
        return Optional.empty();
    }

    /** The ones this reading could state in neither vocabulary, which is what a search composing
     *  against both of them still does not represent — inside an alternative as much as beside
     *  one. */
    public List<OnTheWay.Declined> declined() {
        List<OnTheWay.Declined> out = new ArrayList<>();
        for (OnTheWay each : stated()) {
            if (each instanceof OnTheWay.Declined left) {
                out.add(left);
            }
        }
        return List.copyOf(out);
    }

    /**
     * Every condition the way states, in the order it states them: a condition of several ways,
     * and after it what each of its alternatives states, in the order they are kept.
     *
     * <p>The one walk of the way's conditions that goes inside an alternative, so that a reader
     * placing something on the way and a reader asking what it declined go inside it alike. Placed
     * by the conditions on top alone, two conditions inside one alternative and inside another
     * would be at no place of the way, and what came of them in whatever order it was put
     * together in.
     *
     * <p>As a composer is handed them ({@link #ofOneElementEach}). One inside an alternative is
     * held against the elements the way itself holds, whichever alternative is taken; what else
     * is declined along the alternatives chosen together is said by the way they make.
     */
    public List<OnTheWay> stated() {
        ElementsOnTheWay elements = ElementsOnTheWay.of(onTheWay, border);
        List<OnTheWay> out = new ArrayList<>();
        OnTheWay.eachOnce(elements.entries(), each -> out.add(elements.asHeld(each)));
        return List.copyOf(out);
    }

    /**
     * This way with each condition of several ways {@code chosen} names taken as every alternative
     * it names, where it stands, and every other left as it is.
     *
     * <p>By the condition and not by where it stands, so that what was chosen along one way is
     * chosen along another that takes the same condition in: a guard below another takes the
     * other's condition in, and a row held past the first along one of its ways is past it along
     * that way wherever it goes next.
     *
     * <p>Every alternative named, all at once. A row held to two alternatives of one condition is
     * held to both: some element of one container meeting a predicate and some element of another
     * meeting its own hold together, and whether two cases of one value do is what reading the way
     * says ({@link Reachability#of}), as for any two conditions on it.
     */
    public WayToTheBorder choosing(Map<OnTheWay, Set<Integer>> chosen) {
        return chosen.isEmpty() ? this : new WayToTheBorder(choosing(onTheWay, chosen), border);
    }

    private static List<OnTheWay> choosing(List<OnTheWay> entries,
                                           Map<OnTheWay, Set<Integer>> chosen) {
        List<OnTheWay> out = new ArrayList<>();
        for (OnTheWay each : entries) {
            Set<Integer> taken = each.ofSeveralWays() ? chosen.get(each) : null;
            if (taken == null) {
                out.add(each);
            } else {
                for (int alternative : taken) {
                    out.addAll(choosing(each.alternatives().get(alternative), chosen));
                }
            }
        }
        return out;
    }

    /**
     * The positions what {@code entry} asks of a row places: what the walk of a way groups its
     * choices by, and a reader asking what holding a row to it writes asks as well.
     *
     * <p>Places only. A condition this reading has no words for, a choice inside a count, and a
     * value a binding holds that a statement only a run checks reads place nothing here, though
     * each may turn on anything; a group of choices put apart on that is only read less closely.
     * Whether an entry is shown to have nothing to do with something is {@link #turnsOn}'s.
     */
    static Set<TermPath> positionsOf(OnTheWay entry) {
        return ASKED_OF_A_ROW.positions(entry);
    }

    /**
     * The positions what {@code entry} asks of a row places ({@link #positionsOf}), inside every
     * alternative it leaves a row and every statement it counts as well — places only, as
     * {@link #positionsOf} says.
     */
    static Set<TermPath> positionsInside(OnTheWay entry) {
        Set<TermPath> out = new LinkedHashSet<>();
        OnTheWay.eachOnce(List.of(entry), one -> {
            // A count places what the conditions inside it do, and each of those is met here.
            if (!(one instanceof OnTheWay.Counted)) {
                out.addAll(positionsOf(one));
            }
        });
        return out;
    }

    /**
     * Whether {@code entry} is shown to ask nothing of the value at {@code at}: what it turns on
     * ({@link #turnsOn}) is known and does not bear on {@code at}
     * ({@link ReadSubject#bearOnEachOther}). Not shown where a condition inside it is one this
     * reading has no words for, or a statement only a run checks reads a value a binding holds,
     * either of which may ask anything.
     */
    static boolean asksNothingOf(TermPath at, OnTheWay entry) {
        Set<ReadSubject> on = turnsOn(entry);
        return on != null && !ReadSubject.bearOnEachOther(on, Set.of(new ReadSubject.At(at)));
    }

    /** The conditions on this way a row is past one of several ways of
     *  ({@link OnTheWay#alternatives}), in the order the walk met them. */
    public List<OnTheWay> severalWays() {
        return onTheWay.stream().filter(OnTheWay::splitsTheWay).toList();
    }

    /**
     * The ways a row past this one may take, each with one alternative of conditions of several
     * ways taken in where it stands ({@link OnTheWay#alternatives}) — or why no row takes any of
     * them, for the cases, the truths or the counts it asks.
     *
     * <p>A narrowing leaving several cases is one of them. The way whole states the cases it
     * leaves, and a row along it is one of those cases, so it is composed along each.
     *
     * <p>Every row past this way is past one alternative of each such condition. Conditions that
     * turn on no position in common are chosen apart ({@link OneOfEach}); the ways handed on are
     * every combination of their open alternatives where the figure lets them all be, and
     * otherwise some of them with the figure that left the rest. A way with no such condition on
     * it is judged by the same walk, as the one way it is.
     */
    OneOfEach.Walked<OnTheWay, Reachability> along() {
        return OneReading.walked(onTheWay, this::walkedAlong);
    }

    /** {@link #along}, walked. */
    private OneOfEach.Walked<OnTheWay, Reachability> walkedAlong() {
        // A way with no count on it is walked as it always was, with the walk's own figures.
        if (stated().stream().noneMatch(OnTheWay.Counted.class::isInstance)) {
            return walked(onTheWay, ASKED_OF_A_ROW);
        }
        return CountedWays.walkedWithCounts(onTheWay, ASKED_OF_A_ROW, WayToTheBorder::walked);
    }

    private static OneOfEach.Walked<OnTheWay, Reachability> walked(
            List<OnTheWay> entries,
            OneOfEach.Vocabulary<OnTheWay, HeldTogether, Reachability> vocabulary) {
        return OneOfEach.walk(entries, vocabulary,
                CompositionBudget.CHOICES_ON_A_WAY_LOOKED_AT,
                CompositionBudget.WAYS_A_WAY_IS_LOOKED_ALONG);
    }

    /**
     * What a way asks of a row as far as whether its conditions hold together: the cases it
     * requires and the truths it asks, which are what two conditions on one way contradict each
     * other in ({@link Reachability#of}), a condition no row brings out the way taken — and how
     * many elements meet each statement it counts, which two conditions asking for counts that
     * leave none in common contradict each other in as well.
     *
     * <p><b>Each of the value it is stated of.</b> A position inside a container says an element
     * and not which one, so what a condition states there is held against what others state of the
     * element its names stand for, and never against what is stated through another name: some
     * element may meet one and another the other ({@link HeldOfEachElement}). So no condition is
     * given up for the names it was read through, and which conditions a way holds together turns
     * on no order they are met in.
     *
     * <p>A way's walk holds these for each alternative it takes, so each step makes another of
     * these and shares with the one it was made from what the step left alone.
     *
     * @param values the cases and the truths asked
     * @param counts what is left of each count asked, by its spelling
     * @param numbers the relations of numbers it has taken in, which statements of one form
     *                leave no point of the line in common: only of numbers inside no container
     * @param remainders the remainders it has taken in, which statements of one remainder leave
     *                   none of in common
     */
    private record HeldTogether(HeldOfEachElement<ValueIdentity, Asked> values,
                                HeldOfEachElement<ElementsNamed,
                                        SharingMap<String, LevelRegion>> counts,
                                FormsHeld numbers,
                                HeldOfEachElement<ElementsNamed, RemaindersHeld> remainders) {

        static final HeldTogether NOTHING = new HeldTogether(
                HeldOfEachElement.nothing(ValueIdentity.AT_THE_POSITION,
                        new Asked(Requirements.NONE, SharingMap.empty())),
                HeldOfEachElement.nothing(ElementsNamed.NONE, SharingMap.empty()), FormsHeld.NONE,
                HeldOfEachElement.nothing(ElementsNamed.NONE, RemaindersHeld.NONE));

        /** The cases and the truths one value and the row are asked. */
        private record Asked(Requirements cases, SharingMap<TermPath, Boolean> truths) {

            Step<Asked, Reachability> requiring(Requirements more) {
                return switch (cases.merge(more)) {
                    case Requirements.Merge.Merged(Requirements both) -> new Step.Held<>(
                            both == cases ? this : new Asked(both, truths));
                    case Requirements.Merge.Conflict conflict -> new Step.Closed<>(
                            new Reachability.NothingReaches(
                                    new Reachability.TwoAtOnce.Cases(conflict)));
                };
            }

            Step<Asked, Reachability> asking(RowDemand.ATruth more) {
                Boolean before = truths.get(more.at());
                if (before == null) {
                    return new Step.Held<>(new Asked(cases, truths.with(more.at(), more.held())));
                }
                return before == more.held() ? new Step.Held<>(this)
                        : new Step.Closed<>(new Reachability.NothingReaches(
                                new Reachability.TwoAtOnce.Truths(more.at())));
            }
        }

        /** What a step made of one of these, put among the rest by {@code together}. */
        private static <H> Step<HeldTogether, Reachability> with(
                Step<H, Reachability> taken, Function<H, HeldTogether> together) {
            return switch (taken) {
                case Step.Held<H, Reachability>(H held) ->
                        new Step.Held<>(together.apply(held));
                case Step.Closed<H, Reachability> closed -> Step.Closed.workedOut(closed::why);
            };
        }

        private Step<HeldTogether, Reachability> asked(
                ValueIdentity of, Function<Asked, Step<Asked, Reachability>> more) {
            return with(values.taking(of, more), held -> held == values ? this
                    : new HeldTogether(held, counts, numbers, remainders));
        }

        /** These with the truth {@code more}, read through {@code names}, asked as well. */
        Step<HeldTogether, Reachability> asking(RowDemand.ATruth more, ElementsNamed names) {
            return asked(ReadThroughNames.identityAt(more.at(), names), held -> held.asking(more));
        }

        /**
         * These with {@code more}, read through {@code names}, required as well.
         *
         * <p>Each position it requires something at is of the value the names say there: what is
         * required of an element's own case and of a value inside another container the element
         * holds are requirements of two values, however they were stated together. And a case of
         * the row's own decides where a name the cases share stands, for what is asked of an
         * element as much as for what is asked beside it, so where two names meet goes with each.
         */
        Step<HeldTogether, Reachability> requiring(Requirements more, ElementsNamed names) {
            if (names.isEmpty()) {
                return asked(ValueIdentity.AT_THE_POSITION, held -> held.requiring(more));
            }
            Map<ValueIdentity, Map<TermPath, CasesLeft>> ofEach = new LinkedHashMap<>();
            more.refinements().forEach((at, cases) -> ofEach
                    .computeIfAbsent(ReadThroughNames.identityAt(at, names),
                            _ -> new LinkedHashMap<>())
                    .put(at, cases));
            HeldTogether so = this;
            for (Map.Entry<ValueIdentity, Map<TermPath, CasesLeft>> each : ofEach.entrySet()) {
                Requirements ofIt = new Requirements(each.getValue(), more.crossings());
                switch (so.asked(each.getKey(), held -> held.requiring(ofIt))) {
                    case Step.Held<HeldTogether, Reachability>(HeldTogether held) -> so = held;
                    case Step.Closed<HeldTogether, Reachability> closed -> {
                        return closed;
                    }
                }
            }
            return new Step.Held<>(so);
        }

        /** These with the cases each number of {@code relation}, read through {@code names}, is
         *  written under required as well. */
        Step<HeldTogether, Reachability> standing(RowDemand.Relational relation,
                                                  ElementsNamed names) {
            HeldTogether so = this;
            for (NumericTerm term : relation.terms()) {
                switch (so.requiring(term.subjectPath().requirements(), names)) {
                    case Step.Held<HeldTogether, Reachability>(HeldTogether held) -> so = held;
                    case Step.Closed<HeldTogether, Reachability> closed -> {
                        return closed;
                    }
                }
            }
            return new Step.Held<>(so);
        }

        /**
         * These with what {@code added}, read of {@code elements}, leaves of its remainder held
         * against what the others did, or why no row is where that leaves it none.
         *
         * <p>Asked where cases and truths are, by the way's own reading and by the search for
         * what no input takes alike: a region holds no class a remainder leaves, so the
         * declarations' region says nothing of these, and this is the one place that does.
         */
        Step<HeldTogether, Reachability> leaving(RowDemand.OnARemainder added,
                                                 ElementsNamed elements) {
            return with(remainders.taking(elements, before -> switch (before.taking(added)) {
                // Said in the statements that prove it: one that follows from statements only a
                // run checks is said as those.
                case RemaindersHeld.Taken.NoneLeft(var ofIt) -> Step.Closed.workedOut(
                        () -> new Reachability.NumbersLeaveNone(ofIt.stream()
                                .flatMap(each -> each.provedBy().stream()).distinct().toList()));
                case RemaindersHeld.Taken.Held(var held) -> new Step.Held<>(held);
            }), held -> new HeldTogether(values, counts, numbers, held));
        }

        /**
         * These with what {@code entry} says of numbers held against what the others did, or why
         * no row is where that leaves it none. An entry that states no relation of numbers
         * changes nothing.
         *
         * <p>Only the way's own reading proves this. The search for what no input takes
         * ({@code numbered}) leaves it to the region of the declarations, which says what the
         * same statements leave of the input together with what the declarations hold, and that
         * is the account it reports in.
         */
        Step<HeldTogether, Reachability> relating(OnTheWay entry) {
            if (!(entry instanceof OnTheWay.TakenIn(var _, RowDemand.Relational(
                    TakenConstraint.Affine affine), var _, var _))) {
                return new Step.Held<>(this);
            }
            // The ones taken in before have not been proved to leave none, since the way was
            // open, so only the statements of this one's form can newly be proved to.
            return switch (numbers.taking(affine)) {
                case FormsHeld.Taken.NoPointLeft(var ofItsForm) ->
                        new Step.Closed<>(new Reachability.NumbersLeaveNone(ofItsForm.stream()
                                .<RowDemand.OfACondition>map(RowDemand.Relational::new)
                                .toList()));
                case FormsHeld.Taken.Held(var forms) -> new Step.Held<>(
                        new HeldTogether(values, counts, forms, remainders));
            };
        }

        /** These with the count {@code counted}, one {@link AStatementAtARow#countIn} answers,
         *  read of {@code elements} and asked to be in {@code region}, or why no row is where
         *  that leaves it none. */
        Step<HeldTogether, Reachability> counting(Quantity counted, ElementsNamed elements,
                                                  LevelRegion region) {
            String spelled = counted.spelled();
            return with(counts.taking(elements, asked -> {
                LevelRegion before = asked.get(spelled);
                LevelRegion left = before == null ? region : before.meet(region);
                return left.parts().isEmpty()
                        ? new Step.Closed<>(new Reachability.NothingReaches(
                                new Reachability.TwoAtOnce.Counts(AStatementAtARow
                                        .elementsOf(counted).container().inputPosition())))
                        : new Step.Held<>(asked.with(spelled, left));
            }), held -> new HeldTogether(values, held, numbers, remainders));
        }
    }

    /** One or more elements, which some element meeting a statement is the count of. */
    private static final LevelRegion ONE_OR_MORE = LevelRegion.of(new LevelInterval(
            Bound.at(new Level.OfTheQuantity(ExactRatio.ONE), true), null));

    /** No element, which every element meeting the denial of a statement is the count of. */
    private static final LevelRegion NONE = LevelRegion.point(new Level.OfTheQuantity(
            ExactRatio.ZERO));

    private static final OneOfEach.Vocabulary<OnTheWay, HeldTogether, Reachability> ASKED_OF_A_ROW =
            new OneOfEach.Vocabulary<>() {

                @Override
                public List<List<OnTheWay>> alternatives(OnTheWay entry) {
                    return entry.ofSeveralWays() ? entry.alternatives() : null;
                }

                @Override
                public Set<TermPath> positions(OnTheWay entry) {
                    return switch (entry) {
                        case OnTheWay.TakenIn taken -> taken.demand().positions();
                        case OnTheWay.Narrowed narrowed -> {
                            Requirements required = narrowed.requirements();
                            Set<TermPath> out = new LinkedHashSet<>(
                                    required.refinements().keySet());
                            for (NameReach.Crossing each : required.crossings()) {
                                out.add(each.at());
                                out.add(each.to());
                            }
                            yield out;
                        }
                        case OnTheWay.Counted counted -> {
                            Set<TermPath> out = new LinkedHashSet<>();
                            OnTheWay.eachOnce(List.of(counted),
                                    Collections.newSetFromMap(new IdentityHashMap<>()), one -> {
                                        if (!(one instanceof OnTheWay.Counted)) {
                                            out.addAll(positions(one));
                                        }
                                    }, OnTheWay.Counted.class::isInstance);
                            yield out;
                        }
                        case OnTheWay.Settled _, OnTheWay.Declined _, OnTheWay.OneOf _ ->
                                Set.of();
                    };
                }

                @Override
                public HeldTogether nothing() {
                    return HeldTogether.NOTHING;
                }

                /** {@code so} with {@code entry} taken in, or why no row takes them together. */
                @Override
                public Step<HeldTogether, Reachability> with(HeldTogether so, OnTheWay entry) {
                    if (entry instanceof OnTheWay.Counted counted) {
                        return CountedWays.admits(this, so, counted);
                    }
                    return switch (takenIn(so, entry)) {
                        case Step.Held<HeldTogether, Reachability>(var held) ->
                                held.relating(entry);
                        case Step.Closed<HeldTogether, Reachability> closed -> closed;
                    };
                }

                /** What is held is a value, and a count is looked into with steps of its own
                 *  ({@link CountedWays#admits}). */
                @Override
                public boolean answersAlone() {
                    return true;
                }
            };

    /**
     * What whether {@code entry} holds turns on — the positions, and the values bindings hold that
     * a statement only a run checks reads — or null where it turns on something neither says: the
     * one account of what an entry depends on, inside every alternative it leaves a row and every
     * statement it counts, on either side, however deep. A reader that asks a question without an
     * entry, as one the entry has nothing to do with, asks it here.
     *
     * <p>An entry that places nothing is no entry that turns on nothing: a statement the run only
     * checks places nowhere and turns on what it reads, which it says itself
     * ({@link PositionsAStatementReads#everyPlaceAndValueOf}), and a condition declined was not
     * read, so neither is ever taken to leave a position alone. A choice among ways turns on what
     * all its ways turn on.
     */
    static Set<ReadSubject> turnsOn(OnTheWay entry) {
        Set<ReadSubject> out = new LinkedHashSet<>();
        return addPlacesTurnedOn(entry, out, Collections.newSetFromMap(new IdentityHashMap<>()))
                ? out : null;
    }

    /** False where {@code entry} or one inside it turns on something not known, which ends the
     *  walk; so an entry among {@code met} added what it turns on. */
    private static boolean addPlacesTurnedOn(OnTheWay entry, Set<ReadSubject> into,
                                             Set<OnTheWay> met) {
        if (!met.add(entry) || entry instanceof OnTheWay.Settled) {
            return true;
        }
        if (entry instanceof OnTheWay.Declined) {
            return false;
        }
        // A count turns on what each statement it counts turns on, held or failing: what it
        // places is not all a statement of it may read. One no statement of which says anything
        // is not known.
        if (entry instanceof OnTheWay.Counted counted
                && counted.inside().stream().allMatch(List::isEmpty)) {
            return false;
        }
        if (entry.ofSeveralWays() || entry instanceof OnTheWay.Counted) {
            for (List<OnTheWay> way : entry.ofSeveralWays() ? entry.alternatives()
                    : entry.inside()) {
                for (OnTheWay each : way) {
                    if (!addPlacesTurnedOn(each, into, met)) {
                        return false;
                    }
                }
            }
            return true;
        }
        if (entry instanceof OnTheWay.TakenIn taken
                && taken.demand() instanceof RowDemand.ForTheRun run) {
            Optional<Set<ReadSubject>> read =
                    PositionsAStatementReads.everyPlaceAndValueOf(run.statement());
            if (read.isEmpty() || read.get().isEmpty()) {
                return false;
            }
            into.addAll(read.get());
            return true;
        }
        Set<TermPath> at = ASKED_OF_A_ROW.positions(entry);
        if (at.isEmpty()) {
            return false;
        }
        at.forEach(path -> into.add(new ReadSubject.At(path)));
        return true;
    }

    /** {@code so} with {@code entry} taken in as far as the cases, truths and counts it asks go;
     *  what its numbers say beside the others is {@link HeldTogether#relating}. */
    private static Step<HeldTogether, Reachability> takenIn(HeldTogether so, OnTheWay entry) {
        ElementsNamed elements = ElementsOnTheWay.namedByItself(entry);
        // Read of no one value, it is no statement of a value another could contradict.
        if (elements.readsNoOneValue()) {
            return new Step.Held<>(so);
        }
        return switch (entry) {
            case OnTheWay.Settled settled -> settled.thisWay() ? new Step.Held<>(so)
                    : new Step.Closed<>(new Reachability.NothingComesOutThatWay(settled));
            case OnTheWay.Narrowed narrowed -> so.requiring(narrowed.requirements(), elements);
            case OnTheWay.TakenIn(var _, RowDemand.ATruth truth, var _, var _) ->
                    so.asking(truth, elements);
            case OnTheWay.TakenIn(var _, RowDemand.Exists exists, var _, var _)
                    when exists.counted().isPresent() ->
                    so.counting(exists.counted().get(), elements, ONE_OR_MORE);
            case OnTheWay.TakenIn(var _, RowDemand.ForAll every, var _, var _)
                    when every.counted().isPresent() ->
                    so.counting(every.counted().get(), elements, NONE);
            case OnTheWay.TakenIn(var _, RowDemand.SoMany many, var _, var _)
                    when !many.againstNumbers() ->
                    so.counting(many.count(), elements, many.counts().values());
            case OnTheWay.TakenIn(var _, RowDemand.OnARemainder remainder, var _, var _) ->
                    so.leaving(remainder, elements);
            // A relation over a number written under a case is a relation of a value that is
            // that case: the number is nowhere else.
            case OnTheWay.TakenIn(var _, RowDemand.Relational relation, var _, var _) ->
                    so.standing(relation, elements);
            // A count is judged where its statements are taken in, beside the rest of the way
            // ({@link CountedWays}), and asks nothing of cases or truths on its own.
            case OnTheWay.TakenIn _, OnTheWay.Declined _, OnTheWay.OneOf _,
                 OnTheWay.Counted _ -> new Step.Held<>(so);
        };
    }
}
