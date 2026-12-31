package souther.compiler.partition;

import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What a row has to be for a search to reach one border, in the words a composer works in.
 *
 * <p>{@link WayToTheBorder} is the account of the walk and this is what a composer may act on. The
 * two are one value read twice and never two values kept in step: this is derived from that
 * wherever somebody needs it, and nothing puts a condition here that is not on the account.
 *
 * <p><b>Every vocabulary, and none stands in for another.</b> A region says which numbers a
 * position may hold and has no word for which case a value turned out to be; a requirement says
 * which case and orders nothing; and a truth says which of a {@code Bool}'s two values stands at a
 * position, which is neither a number nor a case. Handed only the first, a composer wrote rows in
 * whichever arm the values happened to fall in; handed only the second, it wrote rows a guard above
 * turned back. The row is one row and what it has to be is one value, so every composer is handed
 * all of them here and none works one of them out from the way for itself.
 *
 * <p><b>Of the whole row and not of the positions an item names.</b> Where the item asks a position
 * to stand is what a search solves for; what this says of the same row holds of every position of
 * it, the solved-for ones included. Read as though the two were about different halves of a row, a
 * search fixed one position against the way and filled the rest against the declarations — which is
 * how a row came to carry a line's value and reach nothing.
 *
 * <p>Nothing here says a row that meets it arrives. A condition the walk could not state narrows
 * nothing here, so what this admits holds every row that reaches the border and may hold rows that
 * do not — the inclusion {@link SearchRegion} promises, kept whole once the second vocabulary is
 * beside it.
 *
 * <p><b>What was declined is not carried here.</b> It travels with the answer, on the
 * {@link WayToTheBorder} an outcome of a search keeps, and a composer does nothing with it: what a
 * row is composed against is what could be stated, and a copy of the rest sitting in the composer's
 * input would be a second list of one thing with nobody reading it.
 */
public sealed interface Reachability {

    /**
     * Whether some row is not shown to be kept off this way: the way is one a row may take, and
     * some region that between them hold every row past it is not shown empty.
     *
     * <p>The one definition of "may be reached" for a run that needs no row to have been seen
     * there. No proof that a row arrives — the reading of the way is an inclusion, and a way it
     * cannot take in leaves the region as wide as the declarations do — so this is true of a way
     * it could not settle as much as of one a row takes, and false only on a proof that none does.
     */
    default boolean leavesARow() {
        return this instanceof Reaching reaching
                && reaching.holdingEveryRow().stream()
                .anyMatch(region -> region.emptiness().isEmpty());
    }

    /**
     * The way as a composer reads it, or the fact that nothing takes it.
     *
     * @param declarations what the declarations leave, which the way narrows
     */
    static Reachability of(WayToTheBorder way, SearchRegion declarations) {
        ElementsOnTheWay handed = way.ofOneElementEach();
        Reachability taken = taking(way, handed, declarations);
        if (!(taken instanceof Reaching whole)) {
            return taken;
        }
        // Whether the conditions on the way hold together is the walk's to say, on a way with
        // nothing of several ways on it as much as on one with: a count asked twice, or a case a
        // relation's term needs, closes a way as a case asked twice does. Where a condition came
        // out one of several ways, a row is past it along one of them, and where every way of
        // some of them closes, nothing reaches.
        return switch (way.along()) {
            case OneOfEach.Walked.Closed<OnTheWay, Reachability>(var _, var why) -> why;
            case OneOfEach.Walked.Stopped<OnTheWay, Reachability>(var figure) ->
                    whole.splitAs(new Ways.Whole(way.severalWays(), figure, List.of(), List.of(),
                            new ReadFrom(way, declarations)));
            case OneOfEach.Walked.Open<OnTheWay, Reachability> _
                    when way.severalWays().isEmpty() -> whole;
            case OneOfEach.Walked.Open<OnTheWay, Reachability>(var ways, var stoppedBy) -> {
                List<Reaching> along = new ArrayList<>();
                List<Optional<List<OnTheWay>>> chosenAs = new ArrayList<>();
                for (OneOfEach.Way<OnTheWay> one : ways) {
                    switch (one) {
                        case OneOfEach.Way.Chosen<OnTheWay>(var entries, var _) -> {
                            along.add(reaching(handed.heldBy(entries), declarations));
                            chosenAs.add(Optional.of(entries));
                        }
                        // A condition the walk left as it stands is one this way was not split
                        // at past the figure, and is said as one, so that a row composed along
                        // it is not taken to have met it.
                        case OneOfEach.Way.LeftUnchosen<OnTheWay>(var chosen, var unchosen) -> {
                            along.add(reaching(handed.heldBy(chosen), declarations)
                                    .splitAs(new Ways.Whole(unchosen, stoppedBy, List.of(),
                                            List.of(), new ReadFrom(handed.heldBy(
                                                    Stream.concat(chosen.stream(),
                                                            unchosen.stream()).toList()),
                                                    declarations))));
                            chosenAs.add(Optional.empty());
                        }
                    }
                }
                // Every way a row takes is among them, so a search looking along each looks
                // along every row past the way, and what all of them state the way states.
                // Otherwise they are looked along first, each narrower than the way, and past
                // them the way is looked along whole — which every row past it is on, so none of
                // them being closed proves nothing — and the conditions it was not looked along
                // each way of say so.
                yield whole.splitAs(stoppedBy == null ? new Ways.Each(along, chosenAs)
                        : new Ways.Whole(way.severalWays(), stoppedBy, along, chosenAs,
                                new ReadFrom(way, declarations)));
            }
        };
    }

    /** {@code way} with what a run to the border got past working out
     *  ({@link Reaching#gettingPast}) taken in, where it is a way a row reaches. */
    static Reachability gettingPast(Reachability way, DemandReading.Answered answered) {
        return way instanceof Reaching reaching ? reaching.gettingPast(answered) : way;
    }

    /** {@code way}, one the walk found holds together, as a composer reads it. */
    private static Reaching reaching(WayToTheBorder way, SearchRegion declarations) {
        if (taking(way, way.ofOneElementEach(), declarations) instanceof Reaching open) {
            return open;
        }
        throw new IllegalStateException("a way the walk found open asks nothing twice, since the"
                + " walk asks of it all that is asked here");
    }

    /** {@code way}, {@code handed} as a composer is, read in its own vocabularies and not split. */
    private static Reachability taking(WayToTheBorder way, ElementsOnTheWay handed,
                                       SearchRegion declarations) {
        Optional<OnTheWay.Settled> never = way.neverComesOut();
        if (never.isPresent()) {
            return new NothingComesOutThatWay(never.get());
        }
        Requirements required;
        switch (handed.requirements()) {
            case Requirements.Merge.Merged(var both) -> required = both;
            case Requirements.Merge.Conflict conflict -> {
                return new NothingReaches(new TwoAtOnce.Cases(conflict));
            }
        }
        return switch (handed.truths()) {
            case TruthsAsked.Merge.Merged(var truths) -> new Reaching(
                    handed.narrowing(declarations), required, truths, handed.takenIn(), Ways.ONE,
                    handed.declined(), Optional.of(handed.takenIntoTheRegion()));
            case TruthsAsked.Merge.Conflict(var at) -> new NothingReaches(new TwoAtOnce.Truths(at));
        };
    }

    /**
     * Nothing stood on the way, so a row for the border is whatever the declarations leave.
     *
     * <p>{@link WayToTheBorder#UNTOUCHED} read here, and written out rather than sent through
     * {@link #of}: an account with nothing on it narrows nothing and asks nothing, so there is one
     * answer and no arm for the other one to arrive by.
     */
    static Reaching untouched(SearchRegion declarations) {
        return new Reaching(declarations, Requirements.NONE, TruthsAsked.NONE, List.of(),
                Ways.ONE, List.of(), Optional.of(List.of()));
    }

    /**
     * Whether a way is looked along as each of the ways a condition of several ways on it splits
     * it into ({@link OnTheWay#alternatives}).
     *
     * <p>Three answers and not a list that is sometimes empty. A way not split because nothing on
     * it came out one of several ways, and one not split because they were more than are looked
     * along, are looked for the same way and are not the same news: along each, a row is composed
     * against more than along the whole, so the second may be missing a row the first would have.
     */
    sealed interface Ways {

        /** Not split, and nothing in it to split at: no condition on it came out one of several
         *  ways. */
        Ways ONE = new One();

        /** What a search looks along: each way this is split into, or none past this one. */
        default List<Reaching> along() {
            return List.of();
        }

        /**
         * The conditions the walk chose for each of {@link #along}, the way at the same place:
         * none for a way it left some of them unchosen on. Kept beside the ways they were read
         * from, out of the one walk, so that a question asked of the conditions of a way is asked
         * of that way.
         */
        default List<Optional<List<OnTheWay>>> chosenAs() {
            return List.of();
        }

        /** Not split, and nothing in it to split at. */
        record One() implements Ways {}

        /**
         * Split into every way some row may take, each narrower than the way whole: every
         * combination of one open alternative of each condition of several ways
         * ({@link OneOfEach}). A way the rules leave nothing along is not among them, so one alone
         * is left where the rules close every other.
         *
         * <p>Every row past the way is along one of them, so what every one of them states is what
         * the way states, and what one states is no more than one way's. Where the figure left
         * some combination out, the way is not this but {@link Whole}.
         *
         * @param along    one or more
         * @param chosenAs the conditions each of them was chosen as ({@link Ways#chosenAs})
         */
        record Each(List<Reaching> along, List<Optional<List<OnTheWay>>> chosenAs)
                implements Ways {

            public Each {
                along = List.copyOf(along);
                chosenAs = List.copyOf(chosenAs);
                if (along.isEmpty() || chosenAs.size() != along.size()) {
                    throw new IllegalArgumentException("a way split is split into the ways some"
                            + " row may take, and has one, each with what it was chosen as");
                }
            }
        }

        /**
         * Not split whole, though {@code unsplit} came out one of several ways: the ways they split
         * it into are more than {@code figure} lets this look along or look for, so the first of
         * them are looked along and past them it is looked along whole.
         *
         * <p>The ones looked along are each enough for a row, and any of them may be the one an
         * author wrote the condition for, so they are not given up for the rest. The way whole is
         * still looked along past them, and only it says nothing reaches, since a row may be on a
         * way not among them.
         *
         * @param unsplit the conditions of several ways on it, in the order the walk met them
         * @param along    the ways the figure let through that some row may take, looked along
         *                 before the way whole; none where every one of them was closed
         * @param chosenAs the conditions each of them was chosen as ({@link Ways#chosenAs})
         * @param from     what the way was read from, which a reader asking about some of its
         *                 places reads again with each choice as it shows it comes to for them
         */
        record Whole(List<OnTheWay> unsplit, CompositionBudget figure, List<Reaching> along,
                     List<Optional<List<OnTheWay>>> chosenAs, ReadFrom from)
                implements Ways {

            public Whole {
                unsplit = List.copyOf(unsplit);
                along = List.copyOf(along);
                chosenAs = List.copyOf(chosenAs);
                if (unsplit.isEmpty() || figure == null || from == null
                        || chosenAs.size() != along.size()
                        || !unsplit.stream().allMatch(OnTheWay::splitsTheWay)) {
                    throw new IllegalArgumentException("a way looked along whole past a figure has"
                            + " a condition of several ways on it, a figure it met, and an account"
                            + " it was read from");
                }
            }

            /**
             * Whether some condition it was not split at is one a row is composed against whole
             * along it — a statement the elements of one container meet together
             * ({@link RealizationTarget.ElementsMeetingTogether}) — so that along the way whole a
             * row meets more of it than along any one way the figure let through.
             *
             * @param behavior the behavior whose input the way reads
             */
            public boolean composedAgainstWhole(String behavior) {
                return unsplit.stream().anyMatch(each ->
                        metTogether(behavior, each).isPresent());
            }

            /** What {@code each}, a condition it was not split at, states as a statement the
             *  elements of one container meet together
             *  ({@link RealizationTarget.ElementsMeetingTogether#of}): nothing where it reads an
             *  element through another name than the way holds it by. */
            Optional<RealizationTarget.ElementsMeetingTogether> metTogether(String behavior,
                                                                            OnTheWay each) {
                return from.way().ofOneElementEach().holdsThoseOf(each)
                        ? RealizationTarget.ElementsMeetingTogether.of(behavior, each)
                        : Optional.empty();
            }
        }
    }

    /**
     * The account a way looked along whole was read from, what the declarations left before it,
     * what the run to the border got past working out since, in order, and the region the rows
     * that got past it are in.
     *
     * <p>Kept so that a reader concluding something of some places only reads the way again with
     * each choice as it shows it comes to for those places, and reads it the one way every way is
     * read ({@link #of}) rather than working out the ways of what it put together itself. What was
     * got past is taken in again as it was the first time ({@link Reaching#gettingPast}), so the
     * way read again holds each of its regions, and where a representation stopped on it, as the
     * way it was read from does.
     *
     * @param region the declarations narrowed by what the run got past, where a representation
     *               stops as well: what the rows that get past it may hold
     */
    record ReadFrom(WayToTheBorder way, SearchRegion declarations,
                    List<DemandReading.Answered> gotPast, SearchRegion region) {

        public ReadFrom {
            if (way == null || declarations == null || region == null) {
                throw new IllegalArgumentException("a way is read from an account, over what the"
                        + " declarations leave");
            }
            gotPast = List.copyOf(gotPast);
        }

        ReadFrom(WayToTheBorder way, SearchRegion declarations) {
            this(way, declarations, List.of(), declarations);
        }

        /** This, with {@code answered} got past after what was, which narrowed the rows' region
         *  by {@code narrowing}. */
        ReadFrom gettingPast(DemandReading.Answered answered, List<TakenConstraint> narrowing) {
            List<DemandReading.Answered> all = new ArrayList<>(gotPast);
            all.add(answered);
            return new ReadFrom(way, declarations, all,
                    TakenConstraint.narrowedBy(narrowing, region));
        }

        /** {@code onTheWay}, conditions some of which are this way's, read over the same
         *  declarations and past what this way got past, holding the elements this way holds. */
        public Reachability readAs(List<OnTheWay> onTheWay) {
            Reachability read = Reachability.of(way.ofOneElementEach().heldBy(onTheWay),
                    declarations);
            if (!(read instanceof Reaching reaching)) {
                return read;
            }
            for (DemandReading.Answered each : gotPast) {
                reaching = reaching.gettingPast(each);
            }
            return reaching;
        }
    }

    /**
     * Where a row for the border may be written, and what it has to be to get there.
     *
     * @param truths          which value each {@code Bool} position the way read is to hold — the
     *                        third vocabulary, which every composer writes the way it writes a
     *                        case it is required to be, and none works out from the way itself
     * @param boundedOnTheWay what the walk asked of a row on the way, which a composer has to
     *                        compose a row to meet rather than read off {@code region}: some of it
     *                        narrowed the region and some of it, what every element meets, did not.
     *                        The demands and not the positions read off them: a demand over two
     *                        positions is one statement about the pair, and a composer holding a
     *                        bag of positions has no way to tell which of them it may settle apart
     *                        from the others
     * @param ways            where a condition on the way came out one of several ways, whether it
     *                        is split into each way some row may take ({@link Ways})
     * @param declined        what the way states that none of the above holds: a row past it is
     *                        held to more than {@code region} says, and where the values of two
     *                        positions lie against one another is not all it says
     * @param narrowedBy      what the declarations were narrowed by to make {@code region}, in
     *                        order ({@link ElementsOnTheWay#takenIntoTheRegion}) — or empty where
     *                        the region was made some other way. Two ways of one reading narrowed by
     *                        the same are over one region, which the region's own value does not
     *                        say
     * @param gotPast         what the run to the border got past working out narrowed the region
     *                        by, which no condition of the way states
     * @param gotPastOfTheRelation what the working out of the border's own relation narrowed the
     *                        region by, kept apart from {@code gotPast} so that a reader holding
     *                        the run against a statement of the way does not take the relation's
     *                        working for the run's
     * @param tied            the places that run ties together, or may stop on where nothing says
     *                        when, which a region does not say
     * @param unsaid          whether that run may stop on something no place names, so that no
     *                        number is known free of what it works out
     * @param owed            the operators that run may stop at whose owner says where they
     *                        answer, each owed a proof some run gets past it
     *                        ({@link DemandReading.Answered#owed})
     * @param before          what the applications a run walking one element does not make work
     *                        out ({@link DemandReading.Answered#before})
     * @param relationStands  where the relation is worked out
     *                        ({@link DemandReading.Answered#relationStands})
     * @param arrived         the region the way leaves before a run has got past anything: what a
     *                        stop that can be stated is asked of, so that no operator is held by
     *                        what another narrows after it
     * @param gotPastAtTheEnds those of {@code gotPast} put on a row where a number is one its type
     *                        holds ({@link DemandReading.Answered#atTheEnds})
     * @param leftByTheModel  the region the model leaves: {@code region} but for where a
     *                        representation stops on the run to the border, which is no line the
     *                        model draws ({@link DemandReading.Answered#withoutTheEnds}). Made by
     *                        the same steps as {@code region}, from the same region the way
     *                        leaves, so it holds every row {@code region} does. What a relation
     *                        divides is read off it; a row is searched for in {@code region}
     * @param narrowedByTheModel what the declarations were narrowed by to make
     *                        {@code leftByTheModel}, as {@code narrowedBy} is of {@code region}
     */
    record Reaching(SearchRegion region, Requirements requirements, TruthsAsked truths,
                    List<OnTheWay.TakenIn> boundedOnTheWay, Ways ways,
                    List<OnTheWay.Declined> declined,
                    Optional<List<TakenConstraint>> narrowedBy,
                    List<TakenConstraint> gotPast, List<TakenConstraint> gotPastOfTheRelation,
                    List<DemandReading.Tie> tied, boolean unsaid,
                    List<Pullback.StopObligation> owed,
                    List<DemandReading.PriorApplications> before,
                    Pullback.WorkedOutWhere relationStands, SearchRegion arrived,
                    List<TakenConstraint> gotPastAtTheEnds, SearchRegion leftByTheModel,
                    Optional<List<TakenConstraint>> narrowedByTheModel)
            implements Reachability {

        public Reaching {
            if (arrived == null || region == null || requirements == null || truths == null || ways == null
                    || declined == null || narrowedBy == null || gotPast == null
                    || gotPastOfTheRelation == null
                    || tied == null || owed == null || before == null
                    || relationStands == null || leftByTheModel == null
                    || narrowedByTheModel == null) {
                throw new IllegalArgumentException(
                        "a way a row reaches leaves it somewhere and asks something of it");
            }
            boundedOnTheWay = List.copyOf(boundedOnTheWay);
            declined = List.copyOf(declined);
            narrowedBy = narrowedBy.map(List::copyOf);
            narrowedByTheModel = narrowedByTheModel.map(List::copyOf);
            gotPast = List.copyOf(gotPast);
            gotPastOfTheRelation = List.copyOf(gotPastOfTheRelation);
            gotPastAtTheEnds = List.copyOf(gotPastAtTheEnds);
            tied = List.copyOf(tied);
            owed = List.copyOf(owed);
            before = List.copyOf(before);
        }

        /** A way a run has got past nothing on that a region says or that ties places. */
        public Reaching(SearchRegion region, Requirements requirements, TruthsAsked truths,
                        List<OnTheWay.TakenIn> boundedOnTheWay, Ways ways,
                        List<OnTheWay.Declined> declined,
                        Optional<List<TakenConstraint>> narrowedBy) {
            this(region, requirements, truths, boundedOnTheWay, ways, declined, narrowedBy,
                    List.of(), List.of(), List.of(), false, List.of(), List.of(),
                    Pullback.WorkedOutWhere.ALWAYS, region, List.of(), region, narrowedBy);
        }

        /** What a composer is asked of a row on the way: {@link #boundedOnTheWay}, each as the
         *  statement a row is composed toward ({@link OnTheWay.TakenIn#forComposing}). */
        List<OnTheWay.TakenIn> composing() {
            return boundedOnTheWay.stream()
                    .flatMap(each -> each.forComposing().stream()).toList();
        }

        /** What the run to the border asks of a row, as the readers of the relation there are
         *  handed it: the narrowing of the run and of the relation's own working kept apart. */
        DemandReading.Answered gotPastAsAsked() {
            return new DemandReading.Answered(gotPast, gotPastOfTheRelation, tied, unsaid, owed,
                    before, relationStands, gotPastAtTheEnds);
        }

        /** The ways this is split into, each narrower than this one; none where it is not
         *  split. */
        public List<Reaching> along() {
            return ways.along();
        }

        /**
         * The ways a row is composed along to witness this one, in the order they are tried: each
         * way this is split into, looked at the same way, and this whole where the split is not
         * every way a row may take, which includes where it is none.
         *
         * <p>Not {@link #along()}, which a walk that follows the split reads and which is empty
         * for a way that is not split. A search that asks this of each way it tries would ask the
         * way itself again; it asks it of the way it was given.
         */
        public List<Reaching> waysToTryForARow() {
            return switch (ways) {
                case Ways.One _ -> List.of(this);
                case Ways.Each each -> each.along().stream()
                        .flatMap(way -> way.waysToTryForARow().stream())
                        .toList();
                case Ways.Whole whole -> Stream.concat(
                        whole.along().stream().flatMap(way -> way.waysToTryForARow().stream()),
                        Stream.of(this)).toList();
            };
        }

        /**
         * Regions that between them hold every row past this way: the region of each way it is
         * split into, where it is split into every way a row may take, and its own region
         * otherwise.
         *
         * <p>What a question about the rows that arrive somewhere is asked of. The region alone
         * spans every way, so a choice between runs of one number leaves the values between the
         * runs in it: a line drawn there looks reached when no way a row takes gets to it, and a
         * value there stands beside a line as if a row held it. Past a figure
         * the ways looked along are not every way, so only the region whole is a statement about
         * every row.
         */
        public List<SearchRegion> holdingEveryRow() {
            return switch (ways) {
                case Ways.Each each -> each.along().stream().map(Reaching::region).toList();
                case Ways.One _, Ways.Whole _ -> List.of(region);
            };
        }

        /** The same way, split as {@code split} says. What the way asks of a row is the same
         *  however it is split, so it is not worked out again. */
        Reaching splitAs(Ways split) {
            return new Reaching(region, requirements, truths, boundedOnTheWay, split, declined,
                    narrowedBy, gotPast, gotPastOfTheRelation, tied, unsaid, owed, before,
                    relationStands, arrived, gotPastAtTheEnds, leftByTheModel,
                    narrowedByTheModel);
        }

        /** Whether every row of {@code region} meets {@code each}, shown by no row meeting its
         *  denial; a condition of a shape that has none is not shown to be met. */
        private static boolean heldAtEveryRow(TakenConstraint each, SearchRegion before,
                                              SearchRegion region) {
            return each instanceof TakenConstraint.Affine(var form, var rel, var _)
                    && (TakenConstraint.holdsOverTheRunsOf(form, rel, before)
                            || TakenConstraint.nothingMeetsAll(
                                    List.of(new TakenConstraint.Affine(form, rel.denied())),
                                    region));
        }

        /**
         * Whether where each number {@code each} names runs is shown on one side or the other of
         * taking it in, so that its not moving ({@link #movesAny}) is something shown. A number of
         * no one position has no run, and one whose run is shown on neither side has none to
         * compare: unmoved there is only unshown. Nor is a constraint naming no number shown to
         * hold by moving none.
         */
        private static boolean runsShown(TakenConstraint each, SearchRegion before,
                                         SearchRegion after) {
            if (each.terms().isEmpty()) {
                return false;
            }
            for (NumericTerm term : each.terms()) {
                if (!(term instanceof NumericTerm.FromOnePosition one)
                        || (before.wholeRunOf(one) == null && after.wholeRunOf(one) == null)) {
                    return false;
                }
            }
            return true;
        }

        /** Whether taking {@code each} in moves where a number it names runs or what is held
         *  apart from it, going from {@code before} to {@code after}. */
        private static boolean movesAny(TakenConstraint each, SearchRegion before,
                                        SearchRegion after) {
            for (NumericTerm term : each.terms()) {
                if (term instanceof NumericTerm.FromOnePosition one
                        && (!Objects.equals(after.wholeRunOf(one), before.wholeRunOf(one))
                                || !after.apartAt(one).equals(before.apartAt(one)))) {
                    return true;
                }
            }
            return false;
        }

        /**
         * This with {@code these}, what the run to the border got past working out, taken into the
         * region of it and of each way it is split into. A way they leave no input is kept as it
         * is, with what they tie and what they leave unsaid: the walk proves that no row arrives
         * there, from the same operators, and says so; a region narrowed to nothing here would
         * be one more reader's account of it.
         */
        Reaching gettingPast(DemandReading.Answered answered) {
            if (answered.equals(DemandReading.Answered.NOTHING)) {
                return this;
            }
            List<DemandReading.Tie> ties = new ArrayList<>(tied);
            // A stop is released where the way to the operator holds what it asks, and never by
            // what a run got past in this or another operator.
            answered.tied().stream()
                    .filter(each -> each.asked().filter(read ->
                            DemandReading.heldOver(read, arrived)).isEmpty())
                    .forEach(ties::add);
            NarrowedPast past = OneReading.narrowedPast(region, answered,
                    () -> narrowedPast(region, answered));
            List<TakenConstraint> narrowing = past.narrowing();
            SearchRegion narrowed = past.narrowed();
            Optional<List<TakenConstraint>> by = narrowedBy.map(was -> {
                List<TakenConstraint> both = new ArrayList<>(was);
                both.addAll(narrowing);
                return both;
            });
            Ways split = switch (ways) {
                case Ways.One one -> one;
                case Ways.Each each -> new Ways.Each(each.along().stream()
                        .map(one -> one.gettingPast(answered)).toList(), each.chosenAs());
                // Read again past what the run got past, so that a reader reading the way again
                // is as narrow as this one, in each of its regions.
                case Ways.Whole whole -> new Ways.Whole(whole.unsplit(), whole.figure(),
                        whole.along().stream().map(one -> one.gettingPast(answered)).toList(),
                        whole.chosenAs(), whole.from().gettingPast(answered, narrowing));
            };
            boolean unsaidNow = unsaid || answered.unsaid();
            List<Pullback.StopObligation> owedNow = new ArrayList<>(owed);
            owedNow.addAll(answered.owed());
            List<DemandReading.PriorApplications> beforeNow = new ArrayList<>(before);
            beforeNow.addAll(answered.before());
            Pullback.WorkedOutWhere relationNow = relationStands.and(answered.relationStands());
            if (past.leavesNone()) {
                return new Reaching(region, requirements, truths, boundedOnTheWay, split,
                        declined, narrowedBy, gotPast, gotPastOfTheRelation, ties, unsaidNow,
                        owedNow, beforeNow, relationNow, arrived, gotPastAtTheEnds,
                        leftByTheModel, narrowedByTheModel);
            }
            List<TakenConstraint> gotPastNow = new ArrayList<>(gotPast);
            gotPastNow.addAll(past.onTheWay());
            List<TakenConstraint> ofTheRelationNow = new ArrayList<>(gotPastOfTheRelation);
            ofTheRelationNow.addAll(past.ofTheRelation());
            List<TakenConstraint> atTheEndsNow = new ArrayList<>(gotPastAtTheEnds);
            past.onTheWay().stream().filter(answered.atTheEnds()::contains)
                    .forEach(atTheEndsNow::add);
            // The model's region is narrowed by the same answers but where a representation
            // stops, and whether each of them is anything new is asked of it, so that no statement
            // the model makes is dropped for being met by an end.
            // Where neither has met an end the two are one region narrowed by one list, which is
            // the narrowing already done.
            DemandReading.Answered ofTheModel = answered.withoutTheEnds();
            NarrowedPast modelPast = ofTheModel == answered && leftByTheModel == region ? past
                    : OneReading.narrowedPast(leftByTheModel, ofTheModel,
                            () -> narrowedPast(leftByTheModel, ofTheModel));
            SearchRegion modelNow = modelPast.leavesNone() ? leftByTheModel : modelPast.narrowed();
            Optional<List<TakenConstraint>> modelBy = modelPast.leavesNone() ? narrowedByTheModel
                    : narrowedByTheModel.map(was -> {
                        List<TakenConstraint> both = new ArrayList<>(was);
                        both.addAll(modelPast.narrowing());
                        return both;
                    });
            return new Reaching(narrowed, requirements, truths, boundedOnTheWay, split, declined,
                    by, gotPastNow, ofTheRelationNow, ties, unsaidNow, owedNow, beforeNow,
                    relationNow, arrived, atTheEndsNow, modelNow, modelBy);
        }

        /**
         * What {@code answered} narrows {@code region} by, the region it leaves, and whether that
         * leaves no input.
         *
         * <p>Of the region and what was got past alone, and nothing else a way holds: the ways a
         * way is split into share their region with it wherever what they ask that it does not is
         * nothing a region says, so one region is narrowed by one run's answers for many ways.
         */
        static NarrowedPast narrowedPast(SearchRegion region, DemandReading.Answered answered) {
            // Only what narrows: a bound the region already holds is nothing a reader of this
            // way is to be told of.
            List<TakenConstraint> onTheWay = new ArrayList<>();
            List<TakenConstraint> ofTheRelation = new ArrayList<>();
            SearchRegion narrowed = region;
            // The run's first, so that a constraint both the run and the relation's own working
            // narrow by is the run's, and the relation's own is what the run did not already say.
            for (boolean own : new boolean[] {false, true}) {
                for (TakenConstraint each : own ? answered.ofTheRelation()
                        : answered.onTheWay()) {
                    SearchRegion next = each.narrowing(narrowed);
                    // One number that no run of moves is one the region already holds, where the
                    // runs are shown; where they are not, that none moved says nothing, and it is
                    // asked as several are. Several say how they go together, which no run of one
                    // of them shows: a sum held below a greatest value leaves each its values and
                    // the pair fewer. Unless every row of the region meets it, which leaves them
                    // as they are.
                    boolean keeps = each.terms().size() > 1
                            ? !heldAtEveryRow(each, region, narrowed)
                            : movesAny(each, narrowed, next)
                                    || (!runsShown(each, narrowed, next)
                                            && !heldAtEveryRow(each, region, narrowed));
                    if (keeps) {
                        (own ? ofTheRelation : onTheWay).add(each);
                        narrowed = next;
                    }
                }
            }
            // A region nothing moved is the one the way already had, which is asked nothing again.
            return new NarrowedPast(onTheWay, ofTheRelation, narrowed,
                    (!onTheWay.isEmpty() || !ofTheRelation.isEmpty())
                            && narrowed.emptiness().isPresent());
        }

        /**
         * What a run's answers narrow a region by ({@link #narrowedPast}).
         *
         * @param onTheWay      the constraints of the run to the relation that moved the region,
         *                      in the order taken in
         * @param ofTheRelation the constraints of the relation's own working that moved it after
         *                      them
         * @param narrowed      the region they leave
         * @param leavesNone    whether that is no input, which a way keeps its region for
         */
        record NarrowedPast(List<TakenConstraint> onTheWay, List<TakenConstraint> ofTheRelation,
                            SearchRegion narrowed, boolean leavesNone) {

            NarrowedPast {
                onTheWay = List.copyOf(onTheWay);
                ofTheRelation = List.copyOf(ofTheRelation);
            }

            /** What moved the region, whichever it came of. */
            List<TakenConstraint> narrowing() {
                List<TakenConstraint> both = new ArrayList<>(onTheWay);
                both.addAll(ofTheRelation);
                return both;
            }
        }

        /**
         * The cases this takes a row through, with the ones each of {@code items} is written
         * under — or the first item written under a case this does not take.
         *
         * <p>A row is one value, so what the way says and where an item's numbers are written are
         * one set of cases. A line read at a name the cases of a sum share is read under each case,
         * and the way to it may take a row through only some of them — or, split at the cases a
         * narrowing leaves, through one of them along each way. Asked before anything is composed
         * for the item, so that a reading off the way is the model's answer about it and not a
         * search that tried values and came to nothing.
         */
        public Written writing(Collection<? extends RealizationTarget> items) {
            Requirements required = requirements;
            for (RealizationTarget each : items) {
                if (!(required.merge(each.writeRoot().requirements())
                        instanceof Requirements.Merge.Merged(Requirements both))) {
                    return new Written.OffTheWay(each);
                }
                required = both;
            }
            return new Written.Under(required);
        }
    }

    /** Where an item is written, against the cases a way takes a row through
     *  ({@link Reaching#writing}). */
    sealed interface Written {

        /** Every item is written under a case the way takes, and these are the cases together. */
        record Under(Requirements required) implements Written {}

        /** {@code item} is written under a case the way does not take. */
        record OffTheWay(RealizationTarget item) implements Written {}
    }

    /**
     * The way asks one position to be two things at once, so no row takes it.
     *
     * <p>A fact about the model rather than a search that came up short. Two arms of two forks on
     * one position are reached by no value, and a search told to compose against the two of them
     * would report every candidate refused — which reads as a model that admits nothing where what
     * happened is that nothing arrives here at all.
     */
    record NothingReaches(TwoAtOnce why) implements Reachability {

        public NothingReaches {
            if (why == null) {
                throw new IllegalArgumentException("a way nothing takes asks some position twice");
            }
        }
    }

    /**
     * The statements of numbers on the way leave no value in common, so no row takes it: relations
     * that weigh one form of terms alike and leave no point of the line, remainders of one form
     * moved by numbers that leave no remainder of the form, or remainders of one element that no
     * element leaves.
     *
     * <p>A fact about the model like {@link NothingReaches}, and not that: no position is asked
     * twice. The terms may be read from several positions, and it is the relation between them
     * that the statements contradict, so there is no position to name. What proves it is the
     * statements, which this carries.
     *
     * @param statements the statements of the way, of which some of one form leave nothing
     */
    record NumbersLeaveNone(List<RowDemand.OfACondition> statements) implements Reachability {

        public NumbersLeaveNone {
            if (statements == null || statements.isEmpty()) {
                throw new IllegalArgumentException("numbers that leave none are some statements");
            }
            statements = List.copyOf(statements);
        }
    }

    /**
     * Which position a way asks to be two things, in the vocabulary it asked them in.
     *
     * <p>Two, because a position is asked two ways: to be a case, and to hold one of the two values
     * a {@code Bool} has. Both are the one fact {@link NothingReaches} says, and each says which
     * position.
     */
    sealed interface TwoAtOnce {

        /** The position asked twice. */
        TermPath at();

        /** Two cases of it that leave no case in common. */
        record Cases(Requirements.Merge.Conflict conflict) implements TwoAtOnce {

            public Cases {
                if (conflict == null) {
                    throw new IllegalArgumentException("two cases of some position");
                }
            }

            @Override
            public TermPath at() {
                return conflict.at();
            }
        }

        /** Both values of a {@code Bool}. */
        record Truths(TermPath at) implements TwoAtOnce {

            public Truths {
                if (at == null) {
                    throw new IllegalArgumentException("both values of some position");
                }
            }
        }

        /**
         * How many elements of the container at {@code at} meet a statement, asked to be in two
         * regions that leave it no count in common: some element meeting it and none, or two
         * counts apart.
         */
        record Counts(TermPath at) implements TwoAtOnce {

            public Counts {
                if (at == null) {
                    throw new IllegalArgumentException("two counts of the elements of some"
                            + " container");
                }
            }
        }
    }

    /**
     * A condition on the way comes out the other way for every row, so no row takes it.
     *
     * <p>The same kind of fact as the one above and not a search that came up short: what settles
     * it is what the source wrote — a predicate that always holds, sides whose difference is the
     * same on every row — and a search composing against it would report every candidate refused
     * for a way nothing arrives at.
     */
    record NothingComesOutThatWay(OnTheWay.Settled condition) implements Reachability {

        public NothingComesOutThatWay {
            if (condition == null || condition.thisWay()) {
                throw new IllegalArgumentException(
                        "a way no row takes is closed by a condition no row brings out that way: "
                                + condition);
            }
        }
    }
}
