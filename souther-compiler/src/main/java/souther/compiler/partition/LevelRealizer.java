package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.ClassMembers;
import souther.compiler.check.HeldClass;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.NumericTerms;
import souther.compiler.inputs.ReadingsOfEachValue;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.numeric.AdditiveImage;
import souther.compiler.numeric.AffinePreimage;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.numeric.WholeForm;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.LaterNumbersEliminated;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.Towards;
import net.unit8.notation199x.pattern.Meter;
import souther.compiler.values.ValueSet;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Where each position has to stand for a row to be at one coverage item.
 *
 * <p><b>Apart from {@link BorderQuantity} on purpose.</b> What a border means and where a row at one
 * of its points is are two questions: the first is settled by the rule and the order it cut, and the
 * second depends on what every other rule leaves, on what this compiler can search, and on how long
 * it is willing to look. Answered together, a quantity would carry a solver and every reading of a
 * border would be paying for one.
 *
 * <p>What it is handed is a {@link Standing} — a constraint, not a shape of line — so a quantity
 * added later brings work here only where it needs a kind of search that is not already written.
 *
 * <p>No search here decides that an item cannot be reached. A refusal is a refusal of what was
 * tried, and {@link Realization} keeps that apart from a proof: read as one, a search that ran out
 * said the model refuses an edge it merely could not compose (ADR-0091). What does decide it are the
 * proofs the rules themselves make, and they are asked for before anything is looked for — a region
 * shown to hold nothing, and a region that leaves the item's quantity no value the item asks for
 * ({@link StandingImpossibility}). A walk of the whole of what is left is the third, and the only
 * one of the three a search has any part in.
 */
public final class LevelRealizer {

    /**
     * The proofs this realizer has made, which it answers again from rather than make twice.
     *
     * <p>Held as long as the realizer is, so a caller that makes one for a search decides how long
     * the regions the search asked about are kept.
     */
    private final ProofsOfNoValue proofs = new ProofsOfNoValue();

    /**
     * Whether a search may take the first assignment of its positions straight to the rules
     * ({@code straightDescent}) before it walks for one.
     */
    private boolean straight = true;

    /**
     * This realizer, whose searches only walk from here on, for a test holding the descent to what
     * the walk finds: the two are one search and what separates them is how often the rules are
     * read.
     */
    LevelRealizer walkingOnly() {
        straight = false;
        return this;
    }

    /**
     * Where the positions have to stand for a row to be at this item, or why this found nowhere.
     *
     * <p>The region is handed in per item and is no part of this. Where a row may be written depends
     * on what the rules a row has to pass before it reaches this item leave, which is a fact about
     * where the item's rule is written rather than about the behavior — held here, one region would
     * answer for every item of a body and the search for a border deep in it would run over values
     * nothing arriving there can hold.
     *
     * @param within where a row for this item may be written. Never wider than what the declarations
     *               leave and never narrower than what reaches the item, which is what makes an
     *               exhausted walk of it a proof
     */
    public Realization realize(Standing standing, SearchRegion within,
                               WitnessSearch looking) {
        return realize(standing, within, looking, ValuesTried.NONE);
    }

    /**
     * Whether the region leaves the item no value at all, which {@link #realize} answers
     * {@link Realization.Impossible} for before it looks for one.
     *
     * <p>Asked on its own by a reader that needs the fact and no row: a class a line cuts lies
     * wholly outside the case the line is read in when the region of that case leaves it nothing.
     */
    public boolean leavesNoValue(PointSearchGoal goal, SearchRegion within) {
        if (within.emptiness().isPresent()) {
            return true;
        }
        return goal instanceof PointSearchGoal.ByConstraints(Standing constraint)
                && proofs.provesImpossible(within, constraint);
    }

    /**
     * The same, leaving out the places this point was already composed at.
     *
     * <p>Asked again because the row a place was built into did not stand at the point, which is
     * the one thing that answers it and is settled after this has returned. So what comes back is a
     * candidate and not a witness, and a caller that reads it as one has stopped at the first place
     * the region admits.
     *
     * <p>The exclusions are the caller's and are not kept here. A search that remembered what it
     * had offered would answer differently on two askings of one question, and what it had offered
     * would outlive the point it was offered for.
     */
    public Realization realize(Standing standing, SearchRegion within,
                               WitnessSearch looking, ValuesTried tried) {
        if (within == null) {
            throw new IllegalArgumentException(
                    "a search looks inside a region, and there is always one: an item nothing on the"
                            + " way to it narrows is searched for in what the declarations leave,"
                            + " which is an answer and not an absence");
        }
        // The other vocabulary a position is read in, and it is not optional either. A search that
        // may be handed none is a search that composes without asking what the position holds,
        // which is how a boundary came to be offered a value the declarations refuse.
        if (looking == null) {
            throw new IllegalArgumentException(
                    "a value is composed at a position, and what that position admits is an answer"
                            + " the reading already has: a search that may be handed none is one"
                            + " that composes without asking");
        }
        // Where every position the item names runs in this region, read once and here.
        //
        // <p>Two ways for the rules to settle the item before anything is looked for, and this is
        // both of them. The region may admit no assignment — the rules a row passes on the way can
        // close it between them — and it may admit one while leaving a position the item names
        // nowhere to stand, which an input holding an empty collection does to every position
        // inside it. Either way no place a walk of it reaches is a row, and a walk would end at a
        // figure of this compiler's with nothing to show: a proof about the model reported as this
        // compiler falling short, which is the one thing a reader may act on arriving as one of the
        // things they may not (ADR-0091).
        //
        // <p>Read here rather than where each search wants it, so that there is one reader of it and
        // the searches below are handed ranges. Asked again down there, the answer that is not a
        // range would have to be turned into something a range-shaped reader could hold — which is
        // the collapse this whole class of defect is.
        Map<NumericTerm, NumericDomain.Bounds> runs = new LinkedHashMap<>();
        if (within.emptiness().isPresent()) {
            return new Realization.Impossible();
        }
        // The item's own quantity, asked of the region before its positions are. A rule spanning
        // two of them leaves a fact about the pair, and every position can run somewhere while what
        // they come to between them runs nowhere — or runs somewhere, and nowhere the item asks
        // for, which is what the rules on the way to a border and the border itself say between
        // them. Neither is readable off the positions one at a time.
        if (proofs.provesImpossible(within, standing)) {
            return new Realization.Impossible();
        }
        for (NumericTerm term : termsOf(standing)) {
            switch (within.projectionOf(term)) {
                case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                        runs.put(term, held == null ? NumericDomain.Bounds.OPEN : held);
                case NumericDomain.FormProjection.NothingIsLeft _ -> {
                    return new Realization.Impossible();
                }
                case null -> runs.put(term, NumericDomain.Bounds.OPEN);
            }
        }
        // What the rules prove of the item holds whether or not a row can be written for it, so it
        // is answered above. Past it every search writes the numbers it places, and a number no row
        // writes, a product no one number holds at a value, is one nothing below is asked about:
        // an item over it is composed for by nothing here, and nothing is said of whether a row
        // exists.
        if (!RealizationTarget.writesEvery(termsOf(standing))) {
            return Realization.Unknown.nothingComposedOne();
        }
        // The values the rules name, where the item's quantity is one a value comes to, before any
        // walk: they are all there is, and where they settle the item no walk is asked. Where
        // they do not, what reading them fell short of is said beside what the walk comes to.
        CompositionShortfall namedShortOf;
        switch (amongTheValuesNamed(standing, within, tried)) {
            case AmongTheNamed.Settled(Realization answer) -> {
                return answer;
            }
            case AmongTheNamed.Open(CompositionShortfall shortOf) -> namedShortOf = shortOf;
        }
        return alsoShortOf(walked(standing, within, runs, looking, tried), namedShortOf);
    }

    /** The walk each kind of item is looked for by. */
    private Realization walked(Standing standing, SearchRegion within,
                               Map<NumericTerm, NumericDomain.Bounds> runs,
                               WitnessSearch looking, ValuesTried tried) {
        return switch (standing) {
            case Standing.OfOneCoordinate one -> ofOne(one, within, runs, looking, tried);
            case Standing.OfTwoOnOneCarrier two -> ofTwo(two, within, runs, looking, tried);
            case Standing.OfAForm over -> ofAForm(over, within, runs, tried);
            case Standing.OfARemainder remainder ->
                    ofARemainder(remainder, within, runs, looking, tried);
            case Standing.OfARemainderAndAForm both ->
                    ofARemainderAndAForm(both, within, runs, tried);
            case Standing.OfAProduct product -> ofAProduct(product, within, runs, tried);
            case Standing.OfARemainderByAnInput remainder ->
                    ofARemainderByAnInput(remainder, within, runs, tried);
            case Standing.OfACount count -> ofACount(count, within, looking, tried);
            case Standing.OfACountAndAForm both ->
                    ofACountAndAForm(both, within, runs, looking, tried);
        };
    }

    /**
     * A count the item asks the sum of, with a form of the input's numbers added to it, and a
     * place for each number of the form and for each number the statement reads beside an element.
     *
     * <p>The count and the form are met together: a count is chosen, the form is asked to come to
     * what is left of the level, and the numbers that come of it are fixed before the elements are
     * chosen against them. Which counts to try is the same {@link #ofACount} walks, from none up;
     * a level is reached by many of them and by none, and which a row is built at is the first
     * that a place can be found for.
     *
     * <p>Never a proof. That no count and no place of the form add up to the level is no
     * statement about the counts the walk did not look at, so the walk that finds none leaves the
     * item open, as a form does when the walk of it is spent.
     */
    private Realization ofACountAndAForm(Standing.OfACountAndAForm over, SearchRegion within,
                                         Map<NumericTerm, NumericDomain.Bounds> runs,
                                         WitnessSearch looking, ValuesTried tried) {
        RealizationTarget.ACount counted = new RealizationTarget.ACount(over.count());
        List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms = targetsOf(over.form());
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        Set<CompositionCapacity> unheld = new HashSet<>();
        Set<CompositionRepertoire> notAllOf = EnumSet.noneOf(CompositionRepertoire.class);
        Steps steps = new Steps();
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(over.where(), over.levels());
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        int most = CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();
        for (Level level : offered.levels()) {
            for (int many = 0; many <= most; many++) {
                // What the form is left to come to once this many elements are counted.
                if (!(level.asAnExactNumber().minus(ExactRatio.of(many))
                        instanceof ExactAnswer.Held<ExactRatio>(ExactRatio rest))) {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.COUNTS_AN_ITEM_IS_TRIED_AT,
                            UnheldNumber.NO_REPRESENTATION_EXISTS));
                    continue;
                }
                if (steps.spentSaying(stoppedBy)) {
                    continue;
                }
                // The count is the one being tried, and stands beside the form's numbers in the
                // arrangement a row is built from. The numbers beside the elements are chosen after
                // this walk, so an arrangement that has them is asked of the rows already tried
                // when it is whole ({@link #found}).
                Search search = new Search(terms, over.on(), within, runs, tried, steps,
                        Map.of(counted, Count.of(many)));
                Reached reached = search.solve(rest);
                stoppedBy.addAll(search.stoppedBy());
                unheld.addAll(search.unheld());
                if (reached != Reached.FOUND) {
                    continue;
                }
                Map<RealizationTarget, Place> fixing = new LinkedHashMap<>(search.fixing());
                SearchRegion placed = within;
                for (Map.Entry<RealizationTarget, Place> each : fixing.entrySet()) {
                    if (each.getKey() instanceof RealizationTarget.OfANumber number) {
                        placed = placed.given(number.term(), each.getValue());
                    }
                }
                switch (over.count().placesBeside(placed, many > 0, looking)) {
                    case NumericWitness.Standing.Found beside -> {
                        fixing.put(counted, Count.of(many));
                        for (NumericWitness.Standing.Found.Placed each : beside.inFixingOrder()) {
                            if (over.count().standsBeside(each.term())) {
                                fixing.putIfAbsent(RealizationTarget.ofATakenIn(each.term()),
                                        each.place());
                            }
                        }
                        Realization made = found(fixing, within, tried);
                        if (made instanceof Realization.Found) {
                            return made;
                        }
                    }
                    case NumericWitness.Standing.ProvedImpossible _ -> { }
                    case NumericWitness.Standing.NotFound(CompositionShortfall met) -> {
                        stoppedBy.addAll(met.figures());
                        notAllOf.addAll(met.populations());
                        unheld.addAll(met.unheld());
                    }
                }
            }
        }
        // The counts past the last tried are counts left untried, and no proof about them.
        stoppedBy.add(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH);
        return Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, notAllOf, unheld);
    }

    /**
     * A count the item asks for, and a place for each number the statement reads beside an
     * element.
     *
     * <p>Not which elements. A count is met by many containers, and which of them a row holds is
     * the composing's choice ({@link CardinalityComposer}); a count and the numbers beside it are
     * what a row is asked to be built at, and the numbers are numbers of the row and are put to
     * the rules as any item's are. Which counts to try is {@link LevelCandidateSource}'s, as it is
     * for any item.
     *
     * <p>The numbers beside an element are placed together, with an element meeting the statement
     * where the count is one or more ({@link CountedElements#placesBeside}).
     *
     * <p>Never a proof. That no container holds so many elements meeting the statement is not
     * something a walk over counts settles: the elements are the composing's to choose, and a count
     * nothing here composed is a count left open — even where no element the region leaves meets
     * the statement, since the region was narrowed by the statement here and not by the rules.
     */
    private Realization ofACount(Standing.OfACount count, SearchRegion within,
                                 WitnessSearch looking, ValuesTried tried) {
        RealizationTarget.ACount counted = new RealizationTarget.ACount(count.count());
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        Set<CompositionCapacity> unheld = new HashSet<>();
        Set<CompositionRepertoire> notAllOf = EnumSet.noneOf(CompositionRepertoire.class);
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(count.where(), count.count().levels());
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        for (Level level : offered.levels()) {
            // A count is whole and from none, so a level below none is no count at all; one this
            // could not write as a count is a number not held, and said as that.
            Count asked;
            switch (Count.written(level.asAnExactNumber())) {
                case ExactAnswer.Held<Optional<Count>>(Optional<Count> written)
                        when written.isPresent() -> asked = written.get();
                case ExactAnswer.Held<Optional<Count>> _ -> {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.COUNTS_AN_ITEM_IS_TRIED_AT,
                            UnheldNumber.NO_REPRESENTATION_EXISTS));
                    continue;
                }
                case ExactAnswer.Unheld<Optional<Count>> notHeld -> {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.COUNTS_AN_ITEM_IS_TRIED_AT, notHeld.why()));
                    continue;
                }
            }
            if (asked.at().signum() < 0) {
                continue;
            }
            switch (count.count().placesBeside(within, asked.at().signum() > 0, looking)) {
                case NumericWitness.Standing.Found beside -> {
                    Map<RealizationTarget, Place> fixing = new LinkedHashMap<>();
                    fixing.put(counted, asked);
                    for (NumericWitness.Standing.Found.Placed each : beside.inFixingOrder()) {
                        if (count.count().standsBeside(each.term())) {
                            fixing.put(RealizationTarget.ofATakenIn(each.term()), each.place());
                        }
                    }
                    Realization made = found(fixing, within, tried);
                    if (made instanceof Realization.Found) {
                        return made;
                    }
                }
                case NumericWitness.Standing.ProvedImpossible _ -> { }
                case NumericWitness.Standing.NotFound(CompositionShortfall met) -> {
                    stoppedBy.addAll(met.figures());
                    notAllOf.addAll(met.populations());
                    unheld.addAll(met.unheld());
                }
            }
        }
        return Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, notAllOf, unheld);
    }

    /**
     * Every position the item asks a value at: where the item names them in an order, that one,
     * and where it is a form, the order its terms are walked in.
     *
     * <p>Of a count, the numbers its statement reads beside an element and none of the elements'.
     * An element is chosen and not asked to stand anywhere: where the rules leave it nowhere the
     * container holds none, which is a count of none, so the elements' numbers settle nothing here.
     */
    private static List<NumericTerm> termsOf(Standing standing) {
        return switch (standing) {
            case Standing.OfOneCoordinate one -> List.of(one.term());
            case Standing.OfTwoOnOneCarrier two -> List.of(two.on(), two.against());
            case Standing.OfAForm over -> NumericTerms.inOrder(over.form().coefs().keySet());
            case Standing.OfARemainder over ->
                    NumericTerms.inOrder(over.dividend().coefs().keySet());
            case Standing.OfARemainderAndAForm over -> {
                List<NumericTerm> out = new ArrayList<>(
                        NumericTerms.inOrder(over.dividend().coefs().keySet()));
                out.addAll(NumericTerms.inOrder(over.added().coefs().keySet()));
                yield List.copyOf(out);
            }
            case Standing.OfAProduct over -> List.of(over.one(), over.other());
            case Standing.OfARemainderByAnInput over -> List.of(over.dividend(), over.divisor());
            case Standing.OfACount count -> count.numbers().stream()
                    .filter(count.count()::standsBeside).toList();
            case Standing.OfACountAndAForm both -> {
                List<NumericTerm> out = new ArrayList<>(NumericTerms.inOrder(
                        both.form().coefs().keySet()));
                both.count().numbersBeside().stream()
                        .filter(term -> !out.contains(term))
                        .forEach(out::add);
                yield List.copyOf(out);
            }
        };
    }

    /** One position at a place of its own carrier that the item accepts. */
    private Realization ofOne(Standing.OfOneCoordinate one,
                              SearchRegion within,
                              Map<NumericTerm, NumericDomain.Bounds> runs,
                              WitnessSearch looking, ValuesTried tried) {
        HeldClass members = one.term() instanceof NumericTerm.ValueOf value
                ? within.classAt(value) : HeldClass.NONE;
        // An item in a gap a choice of ranges in the declarations left between two runs is one
        // every alternative refuses, which they say. Offered there, each place would be refused
        // when the row is built and the item reported as one nothing was found for.
        if (one.term() instanceof NumericTerm.ValueOf value
                && inNoDeclaredRun(one.where(), one.of(), runs.get(one.term()),
                        within.orderedRegionAt(value))) {
            return new Realization.Impossible();
        }
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        // A place the rules refuse once it stands with the rest of the row is not offered again
        // here: the places a point is offered are the ones before it that were not refused, and a
        // search that handed back the one it was just refused would be read as having found nothing
        // else to offer.
        List<Place> refused = new ArrayList<>();
        for (int offered = 0; offered < PLACES_A_POSITION_IS_OFFERED; offered++) {
            Place at = placeMeeting(one.where(), one.term(), one.of(), runs.get(one.term()),
                    members, looking, within, tried, Map.of(), refused, stoppedBy);
            if (at == null) {
                return stoppedShort(stoppedBy);
            }
            Realization made =
                    found(Map.of(RealizationTarget.ofAPlace(one.term()), at), within, tried);
            if (made instanceof Realization.Found) {
                return made;
            }
            refused.add(at);
        }
        stoppedBy.add(CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED);
        return stoppedShort(stoppedBy);
    }

    /** How many places one point of a position is offered before a search says it stopped. */
    private static final int PLACES_A_POSITION_IS_OFFERED =
            CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED.maximum();

    /**
     * Nothing composed, and the figures the search ran out of where it ran out of any.
     *
     * <p>The word is the walk's and the figures are beside it ({@link Realization.Unknown}): a search
     * that met none composed nothing, and one that met one left places untried.
     */
    private static Realization stoppedShort(Set<CompositionBudget> stoppedBy) {
        return stoppedBy.isEmpty() ? Realization.Unknown.nothingComposedOne()
                : Realization.Unknown.leftOpen(
                        Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED, stoppedBy,
                        Set.of(), Set.of());
    }

    /**
     * Two positions, both fixed at once.
     *
     * <p>Which is the whole of what makes the row one at the item. A search that settled one and left
     * the other to its own range would produce a row beside the line as readily as one on it.
     *
     * <p>The place the second stands at is a place both of them admit, which is the rules' answer
     * about the pair. Where they leave none, nothing is composed — and that is reported as a search
     * that found nothing rather than as a proof, because two ranges leaving no place in common is a
     * fact about the ranges and the pair may be refused or admitted by a rule neither range holds.
     *
     * <p><b>From either position, because a relation has no first coordinate.</b> Which of the two
     * is settled before the other is asked is this search's own arrangement and is no part of what
     * the rule said, so both arrangements are tried and the pair is what either of them reaches. A
     * relation over an order that names a value above any of its own and none below one — which
     * every order over strings is — is composable from the lower position and from neither other
     * way round, so settling the same one of the two always made {@code a < b} answerable and
     * {@code b > a} not.
     */
    private Realization ofTwo(Standing.OfTwoOnOneCarrier two,
                              SearchRegion within,
                              Map<NumericTerm, NumericDomain.Bounds> runs,
                              WitnessSearch looking, ValuesTried tried) {
        // What each reading left behind, in the three vocabularies there are for it. Kept apart
        // all the way here: how a walk ended says which of them it is, and a reader told the wrong
        // one is sent to raise a figure that reached its end or told that no number would have
        // helped where one would.
        java.util.Set<CompositionBudget> stoppedBy =
                java.util.EnumSet.noneOf(CompositionBudget.class);
        java.util.Set<CompositionRepertoire> notAllOf =
                java.util.EnumSet.noneOf(CompositionRepertoire.class);
        Set<CompositionCapacity> unheld = new HashSet<>();
        for (Reading reading : readings(two)) {
            NumericDomain.Bounds settled = runs.get(reading.settles());
            // Walked a run at a time and tried as one line of places: which run a place is in is
            // no part of what is asked of it.
            List<Place> tryAt = new ArrayList<>();
            for (NumericDomain.Bounds together : runsOfTheLine(reading, two.of(), runs, within)) {
                Outwards.Walked walked = alongTheLine(together, two.of(), reading.anchors(),
                        within, looking);
                if (walked == null) {
                    // Nothing composed a place to anchor at, which is this run's own answer and
                    // says nothing about how much of the line was looked at.
                    continue;
                }
                // How the walk ended, put to the vocabulary that ending belongs to. Read over the
                // endings rather than off a boolean made from them: a walk that met the figure and
                // one that had no step to take are both walks that did not try every place, and
                // told apart only afterwards they were named for each other.
                switch (walked.ended()) {
                    case HAVING_TRIED_THEM_ALL -> { }
                    case AT_THE_FIGURE_OF_CANDIDATES ->
                            stoppedBy.add(CompositionBudget.PLACES_A_PAIR_IS_TRIED_AT);
                    case AT_THE_FIGURE_OF_PLACES_LOOKED_AT ->
                            stoppedBy.add(CompositionBudget.PLACES_A_PAIR_IS_LOOKED_AT);
                    case WITH_NO_STEP_TO_TAKE -> notAllOf.add(
                            CompositionRepertoire.PLACES_A_PAIR_IS_TRIED_AT_ON_A_LINE);
                    // Neither a figure nor an order without a step: raising a figure reaches no
                    // place this could not hold, and the order has a next place. So it is the third
                    // vocabulary, with which of the two ways the place went unheld.
                    case AT_A_PLACE_IT_COULD_NOT_HOLD -> unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.PLACES_A_PAIR_IS_WALKED_TO,
                            walked.unheld()));
                }
                walked.forEach(tryAt::add);
            }
            for (Place common : tryAt) {
                // Where the settled one has to stand relative to the anchored one: the place the
                // level's distance from it, and then whatever the item asks of that place.
                // Arithmetic on the carrier's counts and not a walk along it — a walk is an
                // addition that only exists where the order has a smallest step, so a rule over two
                // decimals had no pair anything could compose.
                // Null where the carrier's arithmetic could not put the item's levels beside the
                // place the other position stands at — read on, an item with no level in it was
                // handed to a reader that asks where its level falls.
                // And where this could not hold the place a level moves this one to, this place
                // composed nothing and the next one is tried. Another place or the other reading
                // may compose a pair; where none does, the place not held is said with the answer
                // below, since it is a place this left untried and not one it found empty.
                Related related = relativeTo(reading.where(), common, two.of());
                if (related.unheld() != null) {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.PLACES_A_DISTANCE_MOVES_A_POSITION_TO,
                            related.unheld()));
                    continue;
                }
                Criterion here = related.where();
                Place at = here == null ? null
                        : placeMeeting(here, reading.settles(), two.of(), settled,
                                reading.settles() instanceof NumericTerm.ValueOf value
                                        ? within.classAt(value) : HeldClass.NONE,
                                looking, within, tried,
                                Map.of(RealizationTarget.ofAPlace(reading.anchors()), common),
                                List.of(), stoppedBy);
                if (at == null) {
                    continue;
                }
                Map<RealizationTarget, Place> fixing = new LinkedHashMap<>();
                fixing.put(RealizationTarget.ofAPlace(reading.settles()), at);
                fixing.put(RealizationTarget.ofAPlace(reading.anchors()), common);
                if (found(fixing, within, tried) instanceof Realization.Found made) {
                    return made;
                }
            }
        }
        // Nothing was composed, which is what a pair the ranges leave no place for comes to and
        // what this has always said. What a walk left is said beside that answer rather than in
        // place of it, each in its own vocabulary: raising a figure goes past it, raising anything
        // reaches no second place on an order that has no step, and a place not held is reached by
        // a host with more room or by nothing. The two readings may leave different ones, and all
        // of them go.
        // Which word they come back with is {@link Realization.Unknown#leftOpen}'s to say.
        return Realization.Unknown.leftOpen(Realization.Unknown.Reason.NOTHING_COMPOSED_ONE,
                stoppedBy, notAllOf, unheld);
    }

    /**
     * The runs of places {@code reading} may be anchored at: where both positions can stand
     * ({@link #commonRange}), inside a run the declarations leave each.
     *
     * <p>At one level the settled position stands at the level's distance from the anchored one and
     * nowhere else, so its own runs are moved by that distance and met with the anchored one's. Past
     * a level it may stand any further off, in whichever of its runs that is, which is asked once a
     * place is anchored ({@link #placeMeeting}).
     */
    private static List<NumericDomain.Bounds> runsOfTheLine(
            Reading reading, Carrier carrier, Map<NumericTerm, NumericDomain.Bounds> runs,
            SearchRegion within) {
        NumericDomain.Bounds settled = runs.get(reading.settles());
        List<NumericDomain.Bounds> settling = reading.where() instanceof Criterion.AtTheLevel
                ? runsOf(settled, reading.settles(), within) : Collections.singletonList(settled);
        ExactRatio apart = distance(reading.where().anchor());
        List<NumericDomain.Bounds> out = new ArrayList<>();
        for (NumericDomain.Bounds anchored
                : runsOf(runs.get(reading.anchors()), reading.anchors(), within)) {
            for (NumericDomain.Bounds each : settling) {
                out.add(commonRange(each, anchored, carrier, apart));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * One way round to search a pair: which position is settled first, and what is asked of it once
     * the other is standing somewhere.
     *
     * <p>The criterion travels with the pair because it is about a quantity, and the quantity is
     * how far one of them stands from the other — which is two quantities for two positions
     * ({@link Criterion#reflected()}). A reading that carried the positions and left the criterion
     * alone would ask the second one for the distance the first one owes.
     *
     * @param settles the position a place is composed for, given where the other one stands
     * @param anchors the position a place is taken for first, from what both of them admit
     */
    private record Reading(NumericTerm.FromOnePosition settles,
                           NumericTerm.FromOnePosition anchors, Criterion where) {}

    /**
     * The ways round to search this pair, in the order they are tried.
     *
     * <p>Both, always, and the first is the one the rule was written as. Which of them reaches a
     * pair is an answer about the order the positions are on and not about the item, so trying only
     * the one that comes to hand is what made the same relation answerable written one way and not
     * the other.
     */
    private static List<Reading> readings(Standing.OfTwoOnOneCarrier two) {
        return List.of(new Reading(two.on(), two.against(), two.where()),
                new Reading(two.against(), two.on(), two.where().reflected()));
    }

    /**
     * How many places along a line a pair is tried at before this stops.
     *
     * <p>Small on purpose. Every place offered here is one the anchored position may stand at, and
     * a pair that is not written at the first few is rarely written further along. What it costs to
     * walk past the places it may not stand at is the other figure's.
     */
    private static final int HOW_MANY_PLACES_A_PAIR_IS_TRIED_AT =
            CompositionBudget.PLACES_A_PAIR_IS_TRIED_AT.maximum();

    /**
     * How many places of that line are walked past to find them.
     *
     * <p>Wider than the figure above, and a figure of its own: what the declarations leave the
     * anchored position and what a rule holds it away from take places out of the middle of the
     * line, and a walk that steps past one of those has not tried a pair there.
     */
    private static final int HOW_MANY_PLACES_A_PAIR_IS_LOOKED_AT =
            CompositionBudget.PLACES_A_PAIR_IS_LOOKED_AT.maximum();

    /**
     * The places to try the pair at, from the one the ranges leave outward.
     *
     * <p>Every place on the line carries the pair as well as any other — where they stand is a
     * witness and the line is the item ({@link Standing.OfTwoOnOneCarrier}) — so one that the rules
     * refuse is one to step off rather than an answer.
     *
     * <p>Which is a distinction the ranges cannot make. A place is chosen from what the two ranges
     * leave and whether it stands is the rules' to say, and a range has no word for a value taken
     * out of the middle of it: before anything narrowed a search, nothing the ranges left was ever
     * refused and the two never disagreed. A region draws one value out and the pair at it is the
     * only pair on the line that cannot be written.
     *
     * <p>One place where the carrier's values do not count. There is no next place to step to, so
     * the one the ranges leave is the whole of what this can name — and the walk says so, because
     * it is not the whole of what the line holds.
     *
     * <p>Null where nothing composed a place to start from, which is this one's own answer and not
     * something to ask a walk about: a walk of no places would have to say whether there were more,
     * and there was never a walk.
     */
    private static Outwards.Walked alongTheLine(NumericDomain.Bounds together, Carrier carrier,
                                                NumericTerm.FromOnePosition anchored,
                                                SearchRegion within,
                                                WitnessSearch looking) {
        // Every narrowing the anchored position stands under, and not the common range alone. What
        // the ranges leave is where the pair can be at all; what the declarations leave that
        // position and what a rule holds it away from are two more, and a place taken from the
        // first and refused by either of the others is a pair reported as one nothing composed.
        //
        // Composed from and not narrowed by, because the place walked here is written into a row.
        // A pair standing at a value out of a set nobody established is the same row this class
        // declines to offer at one position, offered because it was reached through two.
        ValueSet admits = looking.toComposeFrom(anchored, within).toCrossTheRunWith();
        if (admits == null) {
            return null;
        }
        PlacesApart apart = within.apartAt(anchored);
        Place first = carrier.somethingOtherThan(apart, together, admits, looking.meter(),
                looking.startingAt(anchored, carrier));
        return first == null ? null
                : Outwards.from(first, Count.of(1), carrier, together,
                        HOW_MANY_PLACES_A_PAIR_IS_TRIED_AT, HOW_MANY_PLACES_A_PAIR_IS_LOOKED_AT,
                        admits, apart);
    }

    /**
     * The place {@code from} moved by the distance a level names, or null where the carrier holds
     * none there.
     *
     * <p>The distance is a number on the carrier's counts, so this is addition. Where the carrier's
     * values do not count there is no distance to add, and the only level such a quantity takes is
     * the one where the two meet — so the place is the one they meet at and any other level names
     * nothing.
     *
     * <p>Added exactly and put on the carrier only at the end, so a distance no decimal writes
     * reaches the carrier as the number it is and the carrier says there is no value there.
     *
     */
    private static MovedTo movedBy(Place from, Level level, Carrier carrier) {
        ExactRatio apart = distance(level);
        if (!carrier.counts()) {
            return new MovedTo(apart.isZero() ? from : null, null, null);
        }
        // Where this cannot hold the place the distance moves to, this compiler composed nothing
        // from `from` — never the carrier holding nothing there. The caller trying one place after
        // another is the one that knows what that means, so which of the two this was travels with
        // the answer rather than being told apart by a caught exception.
        return switch (Count.number(from).exactly().plus(apart)) {
            case ExactAnswer.Unheld<ExactRatio> unheld -> new MovedTo(null, unheld.why(), null);
            // And the count put on the carrier: a host with no room to write it out composed
            // nothing from `from` either, and says so the same way.
            case ExactAnswer.Held<ExactRatio> held -> switch (Count.written(held.value())) {
                case ExactAnswer.Unheld<Optional<Count>> unheldCount ->
                        new MovedTo(null, unheldCount.why(), null);
                case ExactAnswer.Held<Optional<Count>> written -> {
                    Place on = written.value().map(carrier::onTheGrid).orElse(null);
                    yield new MovedTo(on, null, on != null || written.value().isEmpty() ? null
                            : pastTheEnd(written.value().get(), carrier));
                }
            };
        };
    }

    /** Which end of {@code carrier} {@code count} is past, or null where it is past neither and is
     *  only off the grid between two places. */
    private static Towards pastTheEnd(Count count, Carrier carrier) {
        OrderedInterval extent = carrier.extent();
        if (extent.low() != null && count.compareTo(extent.low().at()) < 0) {
            return Towards.BELOW;
        }
        if (extent.high() != null && count.compareTo(extent.high().at()) > 0) {
            return Towards.ABOVE;
        }
        return null;
    }

    /** Where a distance moved a place to: the place, which way the exact arithmetic could not
     *  hold the sum, or which end of the carrier the count lies past. None set is the carrier
     *  holding nothing there that this can name — a count between two of its places. */
    private record MovedTo(Place place, UnheldNumber unheld, Towards past) {}

    /**
     * The number a level of the distance between two positions is.
     *
     * <p>Established by every caller: a distance is a number, and a level of it on an order with no
     * numbers reaching here is this compiler having mixed two orders.
     */
    private static ExactRatio distance(Level level) {
        ExactRatio at = level.asANumber();
        if (at == null) {
            throw new IllegalStateException("a distance that is no number: " + level);
        }
        return at;
    }

    /**
     * Every position of a form, at values that put the form where the item asks.
     *
     * <p>Depth-first over the positions, each of them standing where {@link CandidateDomain} says it
     * may: inside the run its own rules leave, and on the coset the coefficients of the rest can
     * land on. Both are facts that settle the position without looking and both are in the set
     * rather than beside it — held as a test applied after choosing, the second one settled nothing
     * wherever the first left a single candidate to choose.
     *
     * <p>Over whole numbers and over decimals alike. A position whose values fill is held to a coset
     * that is dense and is still not every value, so what it can be given is one member of that and
     * never the next one along.
     *
     * <p><b>Three answers, and the difference between them is the point.</b> A walk of a position
     * every value of which could be tried and was proves the level is out of reach; running past the
     * budget, or standing a position somewhere it has more values than this looked at, proves
     * nothing at all (ADR-0091). Reported as one, a search that ran out would take a coverage item
     * away.
     *
     * <p>A side is asked for at the first level past the one it starts from, and then at the next,
     * for as many as {@link LevelCandidateSource} offers. Which levels those are, and how many, is
     * that one's answer: whether a row can be composed at one of them is this one's, and the two are
     * apart so that how long this is willing to look does not read as a fact about the order.
     */
    private Realization ofAForm(Standing.OfAForm over,
                                SearchRegion within,
                                Map<NumericTerm, NumericDomain.Bounds> runs, ValuesTried tried) {
        LevelSpace levels = over.levels();
        // In the form's own order and not the map's. A form is a map, so the order its coefficients
        // were recorded in is a hash order — and which position is solved last decides whether the
        // walk finds an answer inside its budget, so an answer that depended on it would depend on
        // nothing a reader can see.
        List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms = targetsOf(over.form());
        boolean bounded = true;
        // Every budget any of the level walks ran out of. Collected and not chosen between: two
        // levels stopped by two figures are two things this compiler declined to do, and a reader
        // asking what would let the search go further is owed both.
        java.util.Set<CompositionBudget> stoppedBy =
                java.util.EnumSet.noneOf(CompositionBudget.class);
        Set<CompositionCapacity> unheld = new HashSet<>();
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(over.where(), levels);
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        // The item's steps, over every level it is asked at ({@link Steps}).
        Steps steps = new Steps();
        for (Level level : offered.levels()) {
            LevelWalk walk = walkLevel(over.form(), terms, over.on(), level.asAnExactNumber(),
                    within, runs, tried, stoppedBy, unheld, steps);
            if (walk.found() != null) {
                return walk.found();
            }
            bounded &= walk.exhausted();
        }
        // A point asks for one level and a side asks for any level past one, so only the first can
        // be settled by looking: a walk of the whole box that reaches the level nothing else does is
        // a proof, and a side that none of the levels tried reached is a side this stopped looking
        // at.
        if (bounded && over.where() instanceof Criterion.AtTheLevel) {
            return new Realization.Impossible();
        }
        // A side is never settled by looking, so what this comes back with is that something was
        // left untried — which is what it has always come back with, whether or not a figure of
        // this compiler's was reached. The figures are said beside that answer and do not choose
        // it, which is why the answer is not named for one of them running out. Nor for a value it
        // could not hold, which goes beside the figures in its own vocabulary.
        return Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, Set.of(), unheld);
    }

    /**
     * What reading the values the rules name a position at came to: the item's answer, or that
     * the item's own walk is to be asked, and what the reading fell short of on the way.
     *
     * <p>Two answers and not a null. That the item is no quantity of named values and that one of
     * its values was a number this could not hold both leave the walk to be asked, and only the
     * second is something of this compiler's that the walk's answer, where it settles nothing, is
     * short of besides.
     */
    private sealed interface AmongTheNamed {

        /** What the values named settle of the item. */
        record Settled(Realization answer) implements AmongTheNamed {}

        /** Nothing settled, and what of this compiler's the reading met, which is none where the
         *  item is no quantity of the values named. */
        record Open(CompositionShortfall shortOf) implements AmongTheNamed {}
    }

    /**
     * The values the rules name the item's position at, read for what each comes to of the item's
     * quantity, where its quantity is one a value comes to.
     */
    private AmongTheNamed amongTheValuesNamed(Standing standing, SearchRegion within,
                                              ValuesTried tried) {
        return switch (standing) {
            // Two numbers of one position stand apart by what one value comes to of both, where
            // the order counts and the distance is their difference.
            case Standing.OfTwoOnOneCarrier two when two.of().counts() -> amongTheValuesNamed(
                    LinearForm.difference(two.on(), two.against()), two.where(), within, tried);
            case Standing.OfAForm over ->
                    amongTheValuesNamed(over.form(), over.where(), within, tried);
            // A remainder of a form over numbers of one position is what one value leaves, as a
            // form over them is what one value comes to.
            case Standing.OfARemainder over -> amongTheValuesNamed(
                    over.dividend().coefs().keySet(),
                    values -> OrderedAffineBoundary.remainderAt(over.dividend(), over.divisor(),
                            values), over.where(), within, tried);
            case Standing.OfAProduct over -> {
                List<NumericTerm> both = List.of(over.one(), over.other());
                yield amongTheValuesNamed(both,
                        values -> OrderedAffineBoundary.productAt(both, values), over.where(),
                        within, tried);
            }
            case Standing.OfARemainderByAnInput over -> {
                List<NumericTerm> both = List.of(over.dividend(), over.divisor());
                yield amongTheValuesNamed(both,
                        values -> OrderedAffineBoundary.remainderByAnInputAt(over.dividend(),
                                over.divisor(), values), over.where(), within, tried);
            }
            case Standing.OfOneCoordinate _, Standing.OfTwoOnOneCarrier _,
                 Standing.OfARemainderAndAForm _, Standing.OfACount _,
                 Standing.OfACountAndAForm _ -> new AmongTheNamed.Open(CompositionShortfall.NONE);
        };
    }

    /**
     * A form over numbers of one position whose rules name finitely many values, at what one of
     * those values comes to where {@code where} asks.
     *
     * <p>Each value read through every term together and the form worked out of what that one
     * value reads as ({@link SearchRegion#readingsOfEach}), and never each term placed on its own:
     * {@code c - Int.floorMod(c, 3)} of {@code 4}, {@code 8} and {@code 10} comes to three, six
     * and nine, and a number for {@code c} and a remainder chosen apart reach five, which no value
     * does — and reach nine through a value the rules refuse.
     *
     * <p>Every value the position admits is one of these, so where none comes to a level the item
     * asks, the item is out of reach — a side as well as a point, since the values are all there
     * is to look at. A value that comes to one and that no row was made of says nothing about the
     * others, and nothing about the item.
     */
    private AmongTheNamed amongTheValuesNamed(LinearForm<NumericTerm> form, Criterion where,
                                              SearchRegion within, ValuesTried tried) {
        return amongTheValuesNamed(form.coefs().keySet(),
                values -> OrderedAffineBoundary.at(form, values).map(Optional::of), where, within,
                tried);
    }

    /**
     * The same, of a quantity over {@code terms} that is at the level {@code comesTo} says where
     * its terms read as given — or at none, as a remainder of a form that comes to no whole number
     * is.
     *
     * <p>A value whose level this could not hold is one that may be the row, so where no other
     * value is one, nothing is settled: the item's walk is asked, which reaches the values another
     * way, and the number not held is said beside whatever it comes back with.
     */
    private AmongTheNamed amongTheValuesNamed(
            Collection<NumericTerm> over,
            Function<Map<NumericTerm, Place>, ExactAnswer<Optional<ExactRatio>>> comesTo,
            Criterion where, SearchRegion within, ValuesTried tried) {
        List<NumericTerm.FromOnePosition> terms = new ArrayList<>();
        for (NumericTerm each : NumericTerms.inOrder(over)) {
            if (each.atOnePosition() == null) {
                return new AmongTheNamed.Open(CompositionShortfall.NONE);
            }
            terms.add(each.atOnePosition());
        }
        ReadingsOfEachValue named = within.readingsOfEach(terms);
        if (named == null) {
            return new AmongTheNamed.Open(CompositionShortfall.NONE);
        }
        boolean cameToOne = false;
        Set<CompositionCapacity> unheld = new HashSet<>();
        for (ReadingsOfEachValue.Read each : named.each()) {
            Optional<ExactRatio> level;
            switch (comesTo.apply(each.numbers())) {
                case ExactAnswer.Held<Optional<ExactRatio>>(Optional<ExactRatio> held) ->
                        level = held;
                case ExactAnswer.Unheld<Optional<ExactRatio>> notHeld -> {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.WHAT_A_VALUE_NAMED_COMES_TO, notHeld.why()));
                    continue;
                }
            }
            if (level.isEmpty() || !where.holds(new Level.OfTheQuantity(level.get()))) {
                continue;
            }
            cameToOne = true;
            Map<RealizationTarget, Place> fixing = new LinkedHashMap<>();
            each.numbers().forEach(
                    (term, number) -> fixing.put(RealizationTarget.ofATakenIn(term), number));
            Realization made = found(fixing, within, tried);
            if (made instanceof Realization.Found) {
                return new AmongTheNamed.Settled(made);
            }
        }
        if (!unheld.isEmpty()) {
            return new AmongTheNamed.Open(CompositionShortfall.of(Set.of(), Set.of(), unheld));
        }
        return new AmongTheNamed.Settled(cameToOne ? Realization.Unknown.nothingComposedOne()
                : new Realization.Impossible());
    }

    /**
     * What each number of a form is realized as, in the form's own order and not the map's. A form
     * is a map, so the order its coefficients were recorded in is a hash order — and which position
     * is solved last decides whether the walk finds an answer inside its budget, so an answer that
     * depended on it would depend on nothing a reader can see.
     *
     * <p>Every number is realized by rebuilding one value, so what the walk assigns is a demand and
     * there is one for each term of the form. Whether a term has one is asked once, where the item
     * is taken in ({@link #realize}), and this is asked only of an item that passed it.
     */
    private static List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> targetsOf(
            LinearForm<NumericTerm> form) {
        List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms = new ArrayList<>();
        for (Map.Entry<NumericTerm, ExactRatio> each : AffineReading.ordered(form)) {
            terms.add(Map.entry(RealizationTarget.ofATakenIn(each.getKey()), each.getValue()));
        }
        return terms;
    }

    /**
     * What walking a form at one level came to: a realization where a row was found, and otherwise
     * whether the walk proved that nothing stands there.
     *
     * @param found the realization, or null where the walk found none
     * @param exhausted whether every assignment the level has was tried and none stands
     */
    private record LevelWalk(Realization found, boolean exhausted) {}

    /**
     * The form held at one level, walked as {@link #ofAForm} walks each level it is offered.
     *
     * <p>The budgets the walk ran out of go to {@code stoppedBy} and {@code unheld}, which the
     * caller reads over every level it walked.
     */
    private LevelWalk walkLevel(LinearForm<NumericTerm> form,
                                List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms,
                                Map<NumericTerm, Carrier> on, ExactRatio target,
                                SearchRegion within,
                                Map<NumericTerm, NumericDomain.Bounds> runs, ValuesTried tried,
                                Set<CompositionBudget> stoppedBy,
                                Set<CompositionCapacity> unheld, Steps steps) {
        return walkLevel(form, terms, on, target, within, runs, tried, stoppedBy, unheld, steps,
                Map.of());
    }

    /**
     * The same, for a form that is one part of an item: {@code alongside} is what the other parts
     * were placed at, and a row is asked for at the two together.
     *
     * @param steps what the item's walks have spent between them
     */
    private LevelWalk walkLevel(LinearForm<NumericTerm> form,
                                List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms,
                                Map<NumericTerm, Carrier> on, ExactRatio target,
                                SearchRegion within,
                                Map<NumericTerm, NumericDomain.Bounds> runs, ValuesTried tried,
                                Set<CompositionBudget> stoppedBy,
                                Set<CompositionCapacity> unheld, Steps steps,
                                Map<RealizationTarget, Place> alongside) {
        if (steps.spentSaying(stoppedBy)) {
            return new LevelWalk(null, false);
        }
        AtTheLevel here = atTheLevel(form, target, within, runs);
        if (here == null) {
            // The rules leave nothing at this level: a proof about it and about no other.
            return new LevelWalk(null, true);
        }
        Search search = new Search(terms, on, here.region(), here.runs(), tried, steps,
                alongside);
        Reached reached = search.solve(target);
        stoppedBy.addAll(search.stoppedBy());
        unheld.addAll(search.unheld());
        if (reached == Reached.FOUND) {
            Map<RealizationTarget, Place> fixing = new LinkedHashMap<>(alongside);
            fixing.putAll(search.fixing());
            Realization made = found(fixing, within, tried);
            if (made instanceof Realization.Found) {
                return new LevelWalk(made, false);
            }
            // An assignment the walk reached that no row came of. Nothing about the level follows
            // from it: what refused the row is the writing of it and not the rules the walk held
            // the assignment to.
            return new LevelWalk(null, false);
        }
        return new LevelWalk(null, reached == Reached.EXHAUSTED);
    }

    /**
     * A form whose remainder by a written number the item asks for, held at the values of the form
     * that leave it.
     *
     * <p>The remainders the criterion offers are walked as the levels of any quantity are, and each
     * is a class of values of the form: those the divisor leaves the remainder at, among those the
     * form's own coefficients reach. A class that is empty is proof that the form never leaves the
     * remainder, whatever the rules say. Where it is not, its members nearest the run the rules
     * leave the form are walked as levels of the form, and the first a row stands at is the answer.
     *
     * <p>A walk of a class is a proof only where it was the whole of the class: a run with an end
     * nothing bounds has members past the last one tried, and a point is settled by looking only
     * where every member was.
     */
    private Realization ofARemainder(Standing.OfARemainder over, SearchRegion within,
                                     Map<NumericTerm, NumericDomain.Bounds> runs,
                                     WitnessSearch looking, ValuesTried tried) {
        NumericWitness.Standing congruent = asACongruence(over, within, looking, tried);
        if (congruent instanceof NumericWitness.Standing.Found standing) {
            Map<NumericTerm, Place> placed = new LinkedHashMap<>();
            for (NumericWitness.Standing.Found.Placed each : standing.inFixingOrder()) {
                placed.put(each.term(), each.place());
            }
            return found(fixingOf(placed), within, tried);
        }
        // What the walk of the numbers fell short of is said beside what the class walk meets
        // where that comes back with nothing too: raising either may find the row. A proof the
        // class walk makes is of every value of the form, and settles both.
        CompositionShortfall numbersShortOf =
                congruent instanceof NumericWitness.Standing.NotFound(CompositionShortfall met)
                        ? met : CompositionShortfall.NONE;
        WholeForm<NumericTerm> whole = over.dividend().overWholeNumbers();
        if (whole == null) {
            return notOfWholeNumbers(over.dividend(), numbersShortOf);
        }
        LinearForm<NumericTerm> form = new LinearForm<>(ExactRatio.ZERO, over.dividend().coefs());
        BigInteger moved = whole.constant();
        Steps steps = new Steps();
        // What the coefficients reach: every multiple of the step they generate.
        Congruences reached = new Congruences(BigInteger.ZERO, whole.step());
        List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms = targetsOf(form);
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        Set<CompositionCapacity> unheld = new HashSet<>();
        boolean bounded = true;
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(over.where(), over.levels());
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        NumericDomain.Bounds reach = NumericDomain.Bounds.OPEN;
        switch (within.projectionOf(form)) {
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                    reach = held == null ? NumericDomain.Bounds.OPEN : held;
            case NumericDomain.FormProjection.NothingIsLeft _ -> {
                return new Realization.Impossible();
            }
            case null -> { }
        }
        for (Level level : offered.levels()) {
            ExactRatio asked = level.asAnExactNumber();
            if (asked == null || !asked.isWhole()
                    || !(asked.floor() instanceof ExactAnswer.Held<BigInteger> remainder)
                    || remainder.value().signum() < 0
                    || remainder.value().compareTo(over.divisor()) >= 0
                    || !over.remainders().holds(remainder.value())) {
                // A remainder the divisor cannot leave, or the way to the item does not: no value
                // of the form along the way is at it.
                continue;
            }
            Congruences wanted = new Congruences(remainder.value().subtract(moved), over.divisor())
                    .meet(reached);
            if (wanted == null) {
                continue;
            }
            ClassMembers members = ClassMembers.within(wanted, reach, null,
                    VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT);
            if (members.stoppedShort()) {
                stoppedBy.add(CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED);
                bounded = false;
            }
            for (BigInteger at : members.values()) {
                LevelWalk walk = walkLevel(form, terms, over.on(), ExactRatio.of(at), within, runs,
                        tried, stoppedBy, unheld, steps);
                if (walk.found() != null) {
                    return walk.found();
                }
                bounded &= walk.exhausted();
                // A member whose walk spent every step it is given says the next one is as far from
                // an answer: members of one class are walked at the same cost, so one that ran out
                // would take a second whole allowance for nothing.
                if (!walk.exhausted()
                        && stoppedBy.contains(CompositionBudget.STEPS_A_SEARCH_MAY_TAKE)) {
                    break;
                }
            }
        }
        if (bounded && over.where() instanceof Criterion.AtTheLevel) {
            return new Realization.Impossible();
        }
        return alsoShortOf(Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, Set.of(), unheld), numbersShortOf);
    }

    /**
     * What a walk of the values of {@code dividend} as a class of whole numbers says where it is no
     * form of whole numbers the host writes: nothing walked, and so nothing settled — a part of one
     * read as the whole number below it would be a class the form never comes round in, and a walk
     * of it could prove there is no row where there is ({@link NumericWitness#notOfWholeNumbers}).
     */
    private static Realization notOfWholeNumbers(LinearForm<NumericTerm> dividend,
                                                 CompositionShortfall earlier) {
        return alsoShortOf(Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED, Set.of(), Set.of(),
                Set.of()), NumericWitness.notOfWholeNumbers(dividend).and(earlier));
    }

    /**
     * {@code made}, with what an earlier look at the same item fell short of said beside it where
     * it settles nothing. A row or a proof is the item's answer whatever the earlier look met:
     * what it fell short of is a reason a row may still be found, and there is one or there is
     * none.
     */
    private static Realization alsoShortOf(Realization made, CompositionShortfall earlier) {
        return made instanceof Realization.Unknown left ? left.alsoShortOf(earlier) : made;
    }

    /**
     * Where the numbers stand at a remainder the criterion offers, walked as the region leaves
     * them with the last held to the class the others leave it ({@link NumericWitness.Congruent}),
     * a row composed with them — or null where the form is no form of whole numbers the host
     * writes, which a congruence is not held of, and which the class walk declines in turn. Where
     * none was found, the class walk of the form's values is asked after, and what this walk fell
     * short of is said beside what that one meets.
     *
     * <p>Asked first because it puts no value of the form ahead of its numbers. A value chosen
     * from the run the region leaves the form is one its numbers may come to only at places no
     * row is written at — a string's length beside what its code points come to — while each
     * number walked from where it usually is reaches one they come to together.
     */
    private NumericWitness.Standing asACongruence(Standing.OfARemainder over,
                                                  SearchRegion within, WitnessSearch looking,
                                                  ValuesTried tried) {
        WholeForm<NumericTerm> whole = over.dividend().overWholeNumbers();
        if (whole == null) {
            return null;
        }
        List<NumericTerm> terms = new ArrayList<>();
        for (Map.Entry<NumericTerm, ExactRatio> each : AffineReading.ordered(over.dividend())) {
            terms.add(each.getKey());
        }
        List<NumericWitness.Congruent> congruents = new ArrayList<>();
        for (Level level : LevelCandidateSource.forItem(over.where(), over.levels()).levels()) {
            ExactRatio asked = level.asAnExactNumber();
            if (asked != null && asked.wholeOrNull() instanceof BigInteger r
                    && r.signum() >= 0 && r.compareTo(over.divisor()) < 0
                    && over.remainders().holds(r)) {
                congruents.add(new NumericWitness.Congruent(whole, over.divisor(), r));
            }
        }
        // An assignment a row was already built from is stepped past inside the walk, which then
        // tries the next value of the last number rather than handing the same one back.
        NumericWitness.Composing notTried = standing -> found(fixingOf(standing), within, tried)
                instanceof Realization.Found ? new NumericWitness.Composed.Built()
                : new NumericWitness.Composed.NotBuilt(CompositionShortfall.NONE);
        return NumericWitness.of(within, terms, over.on()::get, looking, notTried, congruents);
    }

    /** Each number standing at its place, as the target a row is composed for. */
    private static Map<RealizationTarget, Place> fixingOf(Map<NumericTerm, Place> standing) {
        Map<RealizationTarget, Place> fixing = new LinkedHashMap<>();
        standing.forEach((term, at) -> fixing.put(RealizationTarget.ofATakenIn(term), at));
        return fixing;
    }

    /**
     * A form whose remainder by a written number is added to a form of other numbers, held at a
     * level of the sum.
     *
     * <p>A remainder is chosen, nought up to one below the divisor, and the other numbers are
     * asked to come to what is left of the level. Where they do, the dividend is held at the
     * values that leave the remainder, among those its coefficients reach, as {@link #ofARemainder}
     * holds it; the other numbers having been placed first, the dividend is walked in what the
     * rules leave it beside them.
     *
     * <p>The remainders worth choosing are those the added numbers can make up the level with: the
     * run the rules leave them, taken off the level, bounds the remainder, and a remainder outside
     * it is out of reach whatever the dividend does. Within it they are tried from the least, as
     * many as {@link CompositionBudget#REMAINDERS_A_SUM_IS_TRIED_AT}.
     *
     * <p>The added numbers and the dividend share no number, so only the rules can tie them: a
     * placement of the added numbers the dividend then cannot be walked beside says nothing of the
     * other placements. Each remainder is therefore tried at every placement the added numbers
     * have, one after another, until one stands or none is left.
     *
     * <p>A point is out of reach only where each remainder was refused without a placement of the
     * added numbers having been tried: outside the run, no value of the dividend leaving it, the
     * rules leaving the added numbers nothing at what is left, or a complete walk of them finding
     * none. A side is never settled by looking.
     */
    private Realization ofARemainderAndAForm(Standing.OfARemainderAndAForm over,
                                             SearchRegion within,
                                             Map<NumericTerm, NumericDomain.Bounds> runs,
                                             ValuesTried tried) {
        WholeForm<NumericTerm> whole = over.dividend().overWholeNumbers();
        if (whole == null) {
            return notOfWholeNumbers(over.dividend(), CompositionShortfall.NONE);
        }
        LinearForm<NumericTerm> form = new LinearForm<>(ExactRatio.ZERO, over.dividend().coefs());
        BigInteger moved = whole.constant();
        Congruences reached = new Congruences(BigInteger.ZERO, whole.step());
        List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> dividendTerms = targetsOf(form);
        List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> addedTerms =
                targetsOf(over.added());
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        Set<CompositionCapacity> unheld = new HashSet<>();
        boolean bounded = true;
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(over.where(), over.levels());
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        Steps steps = new Steps();
        // What the rules leave the added numbers, asked once: the remainders a level can be made
        // up with are the level less these.
        NumericDomain.Bounds addedRuns = NumericDomain.Bounds.OPEN;
        switch (within.projectionOf(over.added())) {
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                    addedRuns = held == null ? NumericDomain.Bounds.OPEN : held;
            case NumericDomain.FormProjection.NothingIsLeft _ -> {
                return new Realization.Impossible();
            }
            case null -> { }
        }
        NumericDomain.Bounds dividendRuns = NumericDomain.Bounds.OPEN;
        switch (within.projectionOf(form)) {
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                    dividendRuns = held == null ? NumericDomain.Bounds.OPEN : held;
            case NumericDomain.FormProjection.NothingIsLeft _ -> {
                return new Realization.Impossible();
            }
            case null -> { }
        }
        int most = CompositionBudget.REMAINDERS_A_SUM_IS_TRIED_AT.maximum();
        int placementsMost = CompositionBudget.ASSIGNMENTS_A_SEARCH_COMPOSES.maximum();
        for (Level level : offered.levels()) {
            ExactRatio asked = level.asAnExactNumber();
            if (asked == null) {
                bounded = false;
                continue;
            }
            BigInteger[] between = remaindersBetween(asked, addedRuns, over.divisor());
            if (between == null) {
                bounded = false;
                continue;
            }
            int triedAt = 0;
            for (BigInteger remainder = between[0]; remainder.compareTo(between[1]) <= 0;
                 remainder = remainder.add(BigInteger.ONE)) {
                // A remainder the way to the item turns away is one no row along it is at, and
                // costs nothing to pass.
                if (!over.remainders().holds(remainder)) {
                    continue;
                }
                if (triedAt++ >= most) {
                    stoppedBy.add(CompositionBudget.REMAINDERS_A_SUM_IS_TRIED_AT);
                    bounded = false;
                    break;
                }
                if (!(asked.minus(ExactRatio.of(remainder))
                        instanceof ExactAnswer.Held<ExactRatio>(ExactRatio rest))) {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.COUNTS_AN_ITEM_IS_TRIED_AT,
                            UnheldNumber.NO_REPRESENTATION_EXISTS));
                    bounded = false;
                    continue;
                }
                if (steps.spentSaying(stoppedBy)) {
                    bounded = false;
                    continue;
                }
                Congruences wanted = new Congruences(remainder.subtract(moved), over.divisor())
                        .meet(reached);
                if (wanted == null) {
                    continue;
                }
                // No value of the dividend that the rules leave it, whatever the added numbers
                // are placed at, leaves this remainder: it is out of reach before any is placed.
                ClassMembers leftToIt = ClassMembers.within(wanted, dividendRuns, null,
                        VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT);
                if (leftToIt.values().isEmpty() && !leftToIt.stoppedShort()) {
                    continue;
                }
                AtTheLevel beside = atTheLevel(over.added(), rest, within, runs);
                if (beside == null) {
                    continue;
                }
                // Each placement of the added numbers in turn: one the dividend cannot be walked
                // beside is set aside, and the next is asked for. What is set aside is a placement
                // of the added numbers alone, since the dividend's are not known when they are
                // placed, so the arrangements a row was already built from are asked of the
                // dividend's walk, which stands beside the whole of them.
                ValuesTried setAside = new ValuesTried(List.of());
                for (int placements = 0; ; placements++) {
                    Search search = new Search(addedTerms, over.addedOn(), beside.region(),
                            beside.runs(), setAside, steps, Map.of());
                    Reached placedAt = search.solve(rest);
                    stoppedBy.addAll(search.stoppedBy());
                    unheld.addAll(search.unheld());
                    if (placedAt != Reached.FOUND) {
                        // A walk that set a placement aside gave it up, and proves nothing.
                        bounded &= placedAt == Reached.EXHAUSTED && placements == 0;
                        break;
                    }
                    // There is a placement more than the figure allows, which is what the figure
                    // then stopped.
                    if (placements >= placementsMost) {
                        stoppedBy.add(CompositionBudget.ASSIGNMENTS_A_SEARCH_COMPOSES);
                        bounded = false;
                        break;
                    }
                    Map<RealizationTarget, Place> placed = search.fixing();
                    bounded = false;
                    LevelWalk walk = dividendBeside(over, form, dividendTerms, wanted, placed,
                            within, runs, tried, stoppedBy, unheld, steps);
                    if (walk.found() != null) {
                        return walk.found();
                    }
                    if (stoppedBy.contains(CompositionBudget.STEPS_A_SEARCH_MAY_TAKE)) {
                        break;
                    }
                    List<Map<RealizationTarget, Place>> rejected =
                            new ArrayList<>(setAside.rejected());
                    rejected.add(placed);
                    setAside = new ValuesTried(rejected);
                }
            }
        }
        if (bounded && over.where() instanceof Criterion.AtTheLevel) {
            return new Realization.Impossible();
        }
        return Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, Set.of(), unheld);
    }

    /**
     * The remainders a level can be made up with when the numbers added to the remainder run
     * {@code addedRuns}: from the level less the most they come to, to the level less the least,
     * within nought and one below the divisor. An end the rules do not set leaves that side of the
     * remainders as the divisor does. Empty (the first above the second) where no remainder is
     * left, and null where the level or an end could not be held.
     *
     * <p>Widened by an end that is excluded rather than narrowed by it: a remainder tried that
     * could not have been needed costs a walk, and one left out that could have been is a proof
     * that is not one.
     */
    private static BigInteger[] remaindersBetween(ExactRatio level,
                                                  NumericDomain.Bounds addedRuns,
                                                  BigInteger divisor) {
        BigInteger least = BigInteger.ZERO;
        BigInteger most = divisor.subtract(BigInteger.ONE);
        if (addedRuns.max() != null && addedRuns.max().at() instanceof Count top) {
            // The level less the most the added numbers come to.
            if (!(level.minus(top.exactly()) instanceof ExactAnswer.Held<ExactRatio> low)
                    || !(low.value().negated().floor() instanceof ExactAnswer.Held<BigInteger>(
                            BigInteger negatedFloor))) {
                return null;
            }
            least = least.max(negatedFloor.negate());
        }
        if (addedRuns.min() != null && addedRuns.min().at() instanceof Count bottom) {
            if (!(level.minus(bottom.exactly()) instanceof ExactAnswer.Held<ExactRatio> high)
                    || !(high.value().floor() instanceof ExactAnswer.Held<BigInteger> floor)) {
                return null;
            }
            most = most.min(floor.value());
        }
        return new BigInteger[] {least, most};
    }

    /**
     * The dividend walked at the values that leave {@code wanted}'s remainder, beside the added
     * numbers placed at {@code placed}: the walk of a class as {@link #ofARemainder} makes it, in
     * what the rules leave the dividend once those are fixed.
     */
    private LevelWalk dividendBeside(Standing.OfARemainderAndAForm over, LinearForm<NumericTerm> form,
                                     List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms,
                                     Congruences wanted, Map<RealizationTarget, Place> placed,
                                     SearchRegion within,
                                     Map<NumericTerm, NumericDomain.Bounds> runs,
                                     ValuesTried tried, Set<CompositionBudget> stoppedBy,
                                     Set<CompositionCapacity> unheld, Steps steps) {
        SearchRegion given = within;
        for (Map.Entry<RealizationTarget, Place> number : placed.entrySet()) {
            if (number.getKey() instanceof RealizationTarget.OfANumber of) {
                given = given.given(of.term(), number.getValue());
            }
        }
        NumericDomain.Bounds reach = NumericDomain.Bounds.OPEN;
        switch (given.projectionOf(form)) {
            case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                    reach = held == null ? NumericDomain.Bounds.OPEN : held;
            case NumericDomain.FormProjection.NothingIsLeft _ -> {
                return new LevelWalk(null, true);
            }
            case null -> { }
        }
        ClassMembers members = ClassMembers.within(wanted, reach, null,
                VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT);
        if (members.stoppedShort()) {
            stoppedBy.add(CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED);
        }
        boolean exhausted = !members.stoppedShort();
        for (BigInteger at : members.values()) {
            LevelWalk walk = walkLevel(form, terms, over.on(), ExactRatio.of(at), given, runs,
                    tried, stoppedBy, unheld, steps, placed);
            if (walk.found() != null) {
                return walk;
            }
            exhausted &= walk.exhausted();
            if (!walk.exhausted() && stoppedBy.contains(CompositionBudget.STEPS_A_SEARCH_MAY_TAKE)) {
                break;
            }
        }
        return new LevelWalk(null, exhausted);
    }

    /**
     * Two whole numbers whose product the item asks for, held at a pair that multiplies to it.
     *
     * <p>The levels the criterion offers are walked as any quantity's are, and each is reached by
     * the pairs its divisors make: the first factor at a divisor of it or at the level over that
     * divisor, either sign, and the second at the level over the first. Nought is reached wherever
     * either factor is nought, whatever the other holds. A pair the declarations refuse is no row,
     * and the first they do not refuse is the answer.
     *
     * <p>A point is out of reach only where every pair was asked and refused: every number up to
     * the square root of the level was tried as a divisor within the figure, or, at nought, the
     * declarations hold neither factor at nought. A side, as for any quantity, is never settled by
     * looking.
     *
     * <p>A pair with a factor outside the run the region leaves it is refused by that run, and the
     * rules are read again only for a pair inside both runs — once, since that reading is the
     * whole of what {@link #found} asks of a pair fixing nothing but numbers.
     *
     * @param runs where the region leaves each factor
     */
    private Realization ofAProduct(Standing.OfAProduct over, SearchRegion within,
                                   Map<NumericTerm, NumericDomain.Bounds> runs,
                                   ValuesTried tried) {
        List<NumericTerm> both = List.of(over.one(), over.other());
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        boolean bounded = true;
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(over.where(), over.levels());
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        for (Level level : offered.levels()) {
            ExactRatio asked = level.asAnExactNumber();
            if (asked == null || !asked.isWhole()
                    || !(asked.floor() instanceof ExactAnswer.Held<BigInteger>(BigInteger product))) {
                // A level no two whole numbers multiply to.
                continue;
            }
            // A level past where the type stops is a product the run stops at, which no row has;
            // that the point is the relation's own is not settled by it either way.
            if (!Carrier.WHOLE.extent().admits(Count.of(new BigDecimal(product)))) {
                bounded = false;
                continue;
            }
            PairsMultiplyingTo pairs = PairsMultiplyingTo.of(product);
            if (!pairs.everyOne()) {
                stoppedBy.add(CompositionBudget.DIVISORS_OF_A_PRODUCT_TRIED);
                bounded = false;
            }
            for (Map<Integer, BigInteger> pair : pairs.each()) {
                Map<NumericTerm, Place> standing = new LinkedHashMap<>();
                Map<RealizationTarget, Place> fixing = new LinkedHashMap<>();
                pair.forEach((at, value) -> {
                    Place place = Count.of(new BigDecimal(value));
                    standing.put(both.get(at), place);
                    fixing.put(RealizationTarget.ofATakenIn(both.get(at)), place);
                });
                // A pair outside where the region leaves a factor is refused by a proof, and says
                // nothing of the others.
                if (!standing.entrySet().stream().allMatch(
                        each -> runs.get(each.getKey()).admits(each.getValue()))) {
                    continue;
                }
                // A pair tried before proves nothing either way.
                if (tried.holds(fixing)) {
                    bounded = false;
                    continue;
                }
                // Any other pair is the answer, or refused by the rules, which is a proof too.
                Realization made = found(fixing, within, tried);
                if (made instanceof Realization.Found) {
                    return made;
                }
            }
        }
        if (bounded && over.where() instanceof Criterion.AtTheLevel) {
            return new Realization.Impossible();
        }
        return Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, Set.of(), Set.of());
    }

    /**
     * One whole number divided by another, whose remainder the item asks for, held at a pair that
     * leaves it.
     *
     * <p>The remainders the criterion offers are walked as any quantity's are, and each is reached
     * by a divisor that can leave it — one above it in size, and of its sign where it has one —
     * with the dividend a class of values: the remainder more than a whole number of turns of the
     * divisor. The divisors are tried nearest nought first, and for each the dividends the rules
     * leave beside it are the members of the class that lie inside the run they leave. The first
     * pair the declarations do not refuse is the answer.
     *
     * <p>A point is out of reach only where every pair was asked and refused: every divisor the run
     * leaves was tried and every member of its class that the run leaves the dividend was
     * refused. A side, as for any quantity, is never settled by looking.
     *
     * @param runs where the region leaves each number
     */
    private Realization ofARemainderByAnInput(Standing.OfARemainderByAnInput over,
                                              SearchRegion within,
                                              Map<NumericTerm, NumericDomain.Bounds> runs,
                                              ValuesTried tried) {
        Set<CompositionBudget> stoppedBy = EnumSet.noneOf(CompositionBudget.class);
        boolean bounded = true;
        LevelCandidateSource.Offered offered =
                LevelCandidateSource.forItem(over.where(), over.levels());
        if (offered.stoppedShort()) {
            stoppedBy.add(CompositionBudget.LEVELS_A_SIDE_IS_ASKED_AT);
        }
        for (Level level : offered.levels()) {
            ExactRatio asked = level.asAnExactNumber();
            if (asked == null || !asked.isWhole()
                    || !(asked.floor() instanceof ExactAnswer.Held<BigInteger>(
                            BigInteger remainder))) {
                // A level no whole number leaves.
                continue;
            }
            DivisorsLeaving divisors = DivisorsLeaving.of(remainder, runs.get(over.divisor()));
            for (BigInteger divisor = divisors.next(); divisor != null;
                    divisor = divisors.next()) {
                Place divisorAt = Count.of(new BigDecimal(divisor));
                NumericDomain.Bounds dividends = switch (within
                        .given(Map.<NumericTerm, Place>of(over.divisor(), divisorAt))
                        .projectionOf(over.dividend())) {
                    case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                            held == null ? NumericDomain.Bounds.OPEN : held;
                    // A divisor the rules leave the dividend nowhere beside is refused by a proof.
                    case NumericDomain.FormProjection.NothingIsLeft _ -> null;
                    case null -> NumericDomain.Bounds.OPEN;
                };
                if (dividends == null) {
                    continue;
                }
                ClassMembers members = ClassMembers.within(
                        new Congruences(remainder, divisor.abs()), dividends, null,
                        VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT);
                if (members.stoppedShort()) {
                    stoppedBy.add(CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED);
                    bounded = false;
                }
                for (BigInteger dividend : members.values()) {
                    // A member past where the type stops is no number a row holds, which the run
                    // as the rules read it does not say.
                    if (!Carrier.WHOLE.extent().admits(Count.of(new BigDecimal(dividend)))) {
                        continue;
                    }
                    Map<RealizationTarget, Place> fixing = new LinkedHashMap<>();
                    fixing.put(RealizationTarget.ofAPlace(over.dividend()),
                            Count.of(new BigDecimal(dividend)));
                    fixing.put(RealizationTarget.ofAPlace(over.divisor()), divisorAt);
                    // A pair tried before proves nothing either way.
                    if (tried.holds(fixing)) {
                        bounded = false;
                        continue;
                    }
                    Realization made = found(fixing, within, tried);
                    if (made instanceof Realization.Found) {
                        return made;
                    }
                }
            }
            if (divisors.leftSome()) {
                stoppedBy.add(CompositionBudget.DIVISORS_OF_A_REMAINDER_TRIED);
                bounded = false;
            }
        }
        if (bounded && over.where() instanceof Criterion.AtTheLevel) {
            return new Realization.Impossible();
        }
        return Realization.Unknown.leftOpen(
                Realization.Unknown.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                stoppedBy, Set.of(), Set.of());
    }

    /**
     * What {@code run} holds of the whole numbers a row's number can be, each end inclusive.
     *
     * <p>A run a relation reads is open where the type stops ({@code Carrier.asARelationReadsIt}),
     * which is the right account of where a relation divides a position and the wrong one of which
     * numbers a row can hold: a divisor past the greatest {@code Int} is a number, and no row has
     * it. So the numbers a search chooses are asked of this and not of the run as it was read.
     */
    private static NumericDomain.Bounds withinTheType(NumericDomain.Bounds run) {
        BigInteger low = Carrier.WHOLE.extent().low().wholeAdmitted(true);
        BigInteger high = Carrier.WHOLE.extent().high().wholeAdmitted(false);
        if (run.min() != null) {
            low = low.max(run.min().wholeAdmitted(true));
        }
        if (run.max() != null) {
            high = high.min(run.max().wholeAdmitted(false));
        }
        return new NumericDomain.Bounds(Endpoint.inclusive(Count.of(new BigDecimal(low))),
                Endpoint.inclusive(Count.of(new BigDecimal(high))));
    }

    /**
     * The values a divisor can have to leave one remainder, nearest nought first, and whether they
     * are every such value the run holds.
     *
     * <p>A remainder is below its divisor in size and has its sign: nought is left by any divisor
     * but nought, a remainder above nought by a divisor above it, and one below nought by a divisor
     * below it. The divisors of the two signs are taken in turn by their size, the positive one
     * first where two stand as far from nought. Handed out one at a time, so a search that finds
     * its row at the first pays for the first.
     */
    private static final class DivisorsLeaving {

        private final BigInteger low;
        private final BigInteger high;
        private BigInteger positive;
        private BigInteger negative;
        private int handedOut;

        private DivisorsLeaving(BigInteger low, BigInteger high, BigInteger positive,
                                BigInteger negative) {
            this.low = low;
            this.high = high;
            this.positive = positive;
            this.negative = negative;
        }

        static DivisorsLeaving of(BigInteger remainder, NumericDomain.Bounds run) {
            NumericDomain.Bounds held = withinTheType(run);
            BigInteger low = held.min().wholeAdmitted(true);
            BigInteger high = held.max().wholeAdmitted(false);
            // The nearest divisor of each sign that can leave it.
            BigInteger above = remainder.signum() >= 0 ? remainder.add(BigInteger.ONE) : null;
            BigInteger below = remainder.signum() <= 0 ? remainder.subtract(BigInteger.ONE) : null;
            return new DivisorsLeaving(low, high,
                    above == null ? null : low != null && low.compareTo(above) > 0 ? low : above,
                    below == null ? null
                            : high != null && high.compareTo(below) < 0 ? high : below);
        }

        private boolean hasPositive() {
            return positive != null && (high == null || positive.compareTo(high) <= 0);
        }

        private boolean hasNegative() {
            return negative != null && (low == null || negative.compareTo(low) >= 0);
        }

        /** The next divisor to try, or null where none is left or the figure is spent. */
        BigInteger next() {
            if (handedOut == CompositionBudget.DIVISORS_OF_A_REMAINDER_TRIED.maximum()
                    || !(hasPositive() || hasNegative())) {
                return null;
            }
            handedOut++;
            BigInteger out;
            if (hasPositive() && (!hasNegative() || positive.compareTo(negative.negate()) <= 0)) {
                out = positive;
                positive = positive.add(BigInteger.ONE);
            } else {
                out = negative;
                negative = negative.subtract(BigInteger.ONE);
            }
            return out;
        }

        /** Whether the figure was spent with divisors the run holds not handed out. */
        boolean leftSome() {
            return hasPositive() || hasNegative();
        }
    }

    /**
     * The pairs of whole numbers whose product is one level, each as the factors it fixes by their
     * place in the product, and whether they are every such pair.
     *
     * <p>Nought is each factor at nought alone, since the other may then be anything. Any other
     * level is each divisor tried, from one up to the square root of the level, and for each that
     * divides it the four pairs it makes: the divisor or the level over it first, with either sign,
     * and the second whatever makes the product. Every pair is among those once every number up to
     * the square root was tried, which the figure on divisors may stop short of.
     *
     * @param each     the pairs, those of the smaller divisors first
     * @param everyOne whether every pair whose product is the level is among them
     */
    private record PairsMultiplyingTo(List<Map<Integer, BigInteger>> each, boolean everyOne) {

        static PairsMultiplyingTo of(BigInteger product) {
            List<Map<Integer, BigInteger>> out = new ArrayList<>();
            if (product.signum() == 0) {
                out.add(Map.of(0, BigInteger.ZERO));
                out.add(Map.of(1, BigInteger.ZERO));
                return new PairsMultiplyingTo(out, true);
            }
            BigInteger magnitude = product.abs();
            int tried = 0;
            BigInteger divisor = BigInteger.ONE;
            while (divisor.multiply(divisor).compareTo(magnitude) <= 0) {
                if (tried == CompositionBudget.DIVISORS_OF_A_PRODUCT_TRIED.maximum()) {
                    return new PairsMultiplyingTo(out, false);
                }
                tried++;
                BigInteger[] quotientAndRemainder = magnitude.divideAndRemainder(divisor);
                if (quotientAndRemainder[1].signum() == 0) {
                    BigInteger over = quotientAndRemainder[0];
                    // The divisor and the level over it are one number only at a square root,
                    // where its two pairs would be the other two again.
                    List<BigInteger> firsts = over.equals(divisor)
                            ? List.of(divisor, divisor.negate())
                            : List.of(divisor, divisor.negate(), over, over.negate());
                    for (BigInteger first : firsts) {
                        out.add(theFactors(first, product.divide(first)));
                    }
                }
                divisor = divisor.add(BigInteger.ONE);
            }
            return new PairsMultiplyingTo(out, true);
        }

        /** The first factor then the second, in that order wherever the pair is walked. */
        private static Map<Integer, BigInteger> theFactors(BigInteger first, BigInteger second) {
            Map<Integer, BigInteger> pair = new LinkedHashMap<>();
            pair.put(0, first);
            pair.put(1, second);
            return pair;
        }
    }

    /**
     * The bounds among {@code bounds} that reach {@code terms}: each weighing one of them, or a
     * number a bound reaching them weighs. The others hold numbers no bound on the way to the terms
     * names, so they leave what the bounds together leave each term as it is, and eliminating them
     * is work that tells nothing about the terms. In the order {@code bounds} has them.
     */
    static <A> List<LaterNumbersEliminated.Bound<A>> reaching(
            Collection<A> terms, List<LaterNumbersEliminated.Bound<A>> bounds) {
        Set<A> reached = new HashSet<>(terms);
        boolean[] taken = new boolean[bounds.size()];
        for (boolean grew = true; grew; ) {
            grew = false;
            for (int each = 0; each < bounds.size(); each++) {
                Set<A> weighs = bounds.get(each).form().coefs().keySet();
                if (!taken[each] && weighs.stream().anyMatch(reached::contains)) {
                    taken[each] = true;
                    reached.addAll(weighs);
                    grew = true;
                }
            }
        }
        List<LaterNumbersEliminated.Bound<A>> out = new ArrayList<>();
        for (int each = 0; each < bounds.size(); each++) {
            if (taken[each]) {
                out.add(bounds.get(each));
            }
        }
        return out;
    }

    /**
     * What an elimination leaves each number at its place in the order: its level, or none where
     * the elimination stopped short of it, so that it is walked by what the region alone leaves
     * it. Null only where no rational values meet the bounds, which is a proof that nothing does;
     * an elimination stopped short proves nothing of the kind.
     */
    static <A> List<List<LaterNumbersEliminated.Bound<A>>> levelsOf(
            LaterNumbersEliminated<A> eliminated) {
        return switch (eliminated) {
            case LaterNumbersEliminated.Eliminated<A> all -> all.levels();
            case LaterNumbersEliminated.NoneLeft<A> _ -> null;
            case LaterNumbersEliminated.StoppedShort<A> stopped -> {
                List<List<LaterNumbersEliminated.Bound<A>>> reached = new ArrayList<>();
                for (int place = 0; place < stopped.place(); place++) {
                    reached.add(List.of());
                }
                reached.addAll(stopped.reached());
                yield reached;
            }
        };
    }

    /**
     * Where {@code end} puts a position: at or below it where {@code above}, at or over it
     * otherwise, and short of it where {@code strict}; null where no place can be written.
     *
     * <p>A whole position is put at the nearest whole number on the side the bound leaves, which
     * is where the whole values it leaves stop. Any other is put at {@code end} where a decimal
     * writes it, and otherwise at a decimal past it ({@link Search#written}), which keeps every
     * value the bound leaves: the walk takes nothing out that the bound did not.
     */
    static Endpoint endAt(ExactRatio end, boolean strict, boolean above, boolean whole) {
        if (whole) {
            ExactAnswer<BigInteger> next = above ? end.floor() : end.ceiling();
            if (!(next instanceof ExactAnswer.Held<BigInteger>(BigInteger at))) {
                return null;
            }
            if (strict && end.isWhole()) {
                at = above ? at.subtract(BigInteger.ONE) : at.add(BigInteger.ONE);
            }
            return Endpoint.inclusive(Count.of(new BigDecimal(at)));
        }
        Count written = Search.written(end, above ? RoundingMode.CEILING : RoundingMode.FLOOR);
        if (written == null) {
            return null;
        }
        return new Endpoint(written, !(strict && written.exactly().compareTo(end) == 0));
    }

    /** The region a walk of one level is held to, and where each position runs in it. */
    private record AtTheLevel(SearchRegion region, Map<NumericTerm, NumericDomain.Bounds> runs) {}

    /**
     * The rules with the form's own equation at {@code target} taken in, or null where they are
     * then left nothing.
     *
     * <p>Each position's run is read from a region that carries the equation and the rules it was
     * already held to, so it is narrower wherever a rule relates the positions. A run is a bound
     * and not a set: it can still hold values the other positions cannot complete, which is why
     * the walk puts every whole assignment to the rules at its end. Narrowing, and only for this
     * level: the region is no statement about the side. Where the region cannot carry the
     * equation, the walk is handed what it had.
     */
    private static AtTheLevel atTheLevel(LinearForm<NumericTerm> form, ExactRatio target,
                                         SearchRegion within,
                                         Map<NumericTerm, NumericDomain.Bounds> runs) {
        LinearForm<NumericTerm> equation = new LinearForm<>(target.negated(), form.coefs());
        if (!(within.assuming(equation, Rel.EQ) instanceof SearchRegion.Assumption.Taken(
                SearchRegion narrowed))) {
            return new AtTheLevel(within, runs);
        }
        if (narrowed.emptiness().isPresent()) {
            return null;
        }
        Map<NumericTerm, NumericDomain.Bounds> narrowedRuns = new LinkedHashMap<>();
        for (NumericTerm term : form.coefs().keySet()) {
            switch (narrowed.projectionOf(term)) {
                case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                        narrowedRuns.put(term, held == null ? NumericDomain.Bounds.OPEN : held);
                case NumericDomain.FormProjection.NothingIsLeft _ -> {
                    return null;
                }
                case null -> narrowedRuns.put(term, NumericDomain.Bounds.OPEN);
            }
        }
        return new AtTheLevel(narrowed, narrowedRuns);
    }

    /**
     * The steps the walks of one item have taken between them.
     *
     * <p>Held by the item and not by a walk: an item that walks once for each level, remainder or
     * class member it tries would otherwise be allowed the figure for each of them, and what it
     * may spend would be the figure multiplied by every way it can ask.
     */
    private static final class Steps {
        private int taken;
        /**
         * The pairs of bounds the eliminations of the item's searches have put together
         * ({@link Search#eliminated}), held to the figure apart from {@link #taken}. An
         * elimination only narrows what a walk tries, and a walk spends what it would without
         * one: what it costs is never a step a walk could not take. One that finds the figure
         * spent eliminates nothing, and its walk is as it was without it.
         */
        private long paired;

        /**
         * Whether the walks have taken every step there is between them, saying the figure into
         * {@code stoppedBy} where they have. A walk asked after that would stop at its first step,
         * say the figure and come back having walked nothing; this is that answer without the
         * region narrowed or the search built for it. What the item counts on the way to the
         * walks it would have asked is counted still: a figure of its own that it reaches is a
         * second thing it left untried.
         */
        boolean spentSaying(Set<CompositionBudget> stoppedBy) {
            if (taken <= STEPS_A_SEARCH_MAY_TAKE) {
                return false;
            }
            stoppedBy.add(CompositionBudget.STEPS_A_SEARCH_MAY_TAKE);
            return true;
        }
    }

    /** How many assignments the search will try before it stops and says it did not settle it. */
    private static final int STEPS_A_SEARCH_MAY_TAKE =
            CompositionBudget.STEPS_A_SEARCH_MAY_TAKE.maximum();

    /**
     * How many values of a progression nothing bounds are tried.
     *
     * <p>Small on purpose, and it buys something narrower than it looks. The values are already the
     * ones that leave the rest a residue their coefficients land on, so what stepping along it walks
     * past is what the rules take out — and a rule takes values out one region at a time. Nothing
     * here is a proof at any length: a run without an end is not walked to the end.
     *
     * <p><b>Values and not distances.</b> Sixteen of the first is thirty-three of the second where
     * both sides are open, and the two units were mixed here once: this was written as a count of
     * distances and then handed to {@link Outwards}, which counts what it yields. Counted in values
     * for the same reason that one does — it is what a run gives up, and a bound on anything else
     * has to be turned into one before it means anything.
     *
     * <p><b>More than one is needed by models that exist.</b> A disequality takes one value out of
     * the middle of a run without moving either end, so a position carrying one looks unbounded to
     * anything reading ranges and is refused at exactly one place — which is where the coset's own
     * member can land. Cut to one value, {@code a + b = 0} over two positions held away from zero
     * comes back as a search that stopped, and the row at it is one step along.
     *
     * <p>How many past that is not measured. Every progression the suite reaches gives up its row by
     * the second value, and what would ask for a third is a run with two holes in it beside each
     * other.
     */
    private static final int VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT =
            CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED.maximum();

    /**
     * What a walk of one position came to.
     *
     * <p><b>Three, because two of them mean opposite things about an empty hand.</b> A position
     * every value of which was tried leaves nothing more to try, and a walk of the whole form that
     * ends this way is what makes {@link Realization.Impossible} a proof. A position that ran on, or
     * that has no next value, leaves the question exactly where it was. Held as one boolean and set
     * from wherever a walk gave up, the two were the same answer and a level nothing reached could
     * not be told from a level nothing looked for.
     */
    private enum Reached {

        /** An assignment of every position, standing where the item asks. */
        FOUND,

        /** Every value there was to try was tried, and none of them was one. A proof. */
        EXHAUSTED,

        /** The walk stopped short of that, and nothing follows from its coming back empty. */
        INCOMPLETE
    }

    /** How often one search reads the declarations again with a position fixed. Each of them is a
     *  reading of every rule reaching the form's positions, and what it buys is skipping
     *  assignments the rules refuse — worth paying for a search that ends quickly and not for one
     *  walking a box a hundred thousand wide. */
    private static final int HOW_OFTEN_THE_RULES_ARE_ASKED_AGAIN =
            CompositionBudget.TIMES_THE_RULES_ARE_ASKED_AGAIN.maximum();


    /** How far a derived end is written out where the division that makes it does not end. Any
     *  number of them is sound while the rounding goes outward; this many keeps the bound close
     *  enough that the walk it bounds is still short. */
    private static final int DIGITS_A_DERIVED_END_KEEPS = 32;

    /**
     * The search itself: an assignment of every position of a form, or nothing.
     *
     * <p>Depth-first over the positions, each of them standing where {@link CandidateDomain} says
     * it may. Both of the things that settle a position without looking are in that set rather than
     * beside it: what the remaining positions can add up to, and what their coefficients can land on.
     * Held as a test the walk applied after choosing, the second one settled nothing wherever the
     * first left one candidate to choose.
     *
     * <p>What a walk comes to is {@link Reached}, and the three answers do not collapse. A position
     * whose values could all be tried and were is what makes an empty-handed walk a proof; one that
     * ran on, or that has no next value to step to, leaves the question open however far it was
     * taken.
     */
    private final class Search {

        private final List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms;
        /**
         * The order each position is read and written on, in the order the terms are walked.
         *
         * <p>One apiece rather than one for the form. Every question the walk asks of an order is
         * about a position — whether its values step, what its next value is, how far it may be
         * moved — and answering them from one order handed to the whole form walked a decimal
         * position over the whole numbers, or the other way about, wherever a form's positions were
         * not written back the same way.
         */
        private final Carrier[] carriers;
        /** Where a row for the item being searched for may be written. */
        private final SearchRegion within;
        /**
         * The assignments a row was already built from that did not stand at the point.
         *
         * <p>Held whole and asked at the end of the walk, which is where an assignment exists. A
         * walk that took one of these out a position at a time would take out every assignment
         * standing that position there, and the ones nothing has tried are most of them.
         */
        private final ValuesTried tried;
        private final Place[] at;
        /**
         * Where each term runs before anything is fixed, worked out once.
         *
         * <p>What the positions from here on can add up to is asked at every step of the walk and
         * of every term still to be chosen, and it is the same answer every time: it is asked of the
         * rules as they stand and not of the rules as this walk has narrowed them. Asked afresh each
         * time, a bounded walk of a wide box pays for a projection per step per term where it used
         * to pay for a lookup.
         */
        private final NumericDomain.Bounds[] runsBetween;
        /**
         * What the positions from each one on can add up to, worked out once.
         *
         * <p>A form names no position twice and weighs none of them by nothing — {@link
         * LinearForm} drops a coefficient the moment it comes to zero — so every
         * suffix of it is a form and has an image.
         */
        private final AdditiveImage[] fromHere;
        /** What this walk and the others of its item have spent. */
        private final Steps steps;
        /** What the other parts of the item were placed at, which this walk's positions are
         *  placed beside. */
        private final Map<RealizationTarget, Place> alongside;
        private int asked;
        /** Which budgets of this compiler's this walk ran out of, recorded where each ran out. What
         *  it came back with says that nothing was reached and not what kept it from reaching. */
        private final java.util.Set<CompositionBudget> stoppedBy =
                java.util.EnumSet.noneOf(CompositionBudget.class);
        /** Which values this walk reached and could not hold, recorded where each was met. */
        private final Set<CompositionCapacity> unheld = new HashSet<>();

        java.util.Set<CompositionBudget> stoppedBy() {
            return stoppedBy;
        }

        Set<CompositionCapacity> unheld() {
            return unheld;
        }

        /** Whether there is room for another assignment, marking the budget where there is not. */
        private boolean stepsLeft() {
            if (steps.taken > STEPS_A_SEARCH_MAY_TAKE) {
                stoppedBy.add(CompositionBudget.STEPS_A_SEARCH_MAY_TAKE);
                return false;
            }
            return true;
        }

        Search(List<Map.Entry<RealizationTarget.OfANumber, ExactRatio>> terms,
               Map<NumericTerm, Carrier> on, SearchRegion within,
               Map<NumericTerm, NumericDomain.Bounds> runs, ValuesTried tried, Steps steps,
               Map<RealizationTarget, Place> alongside) {
            this.tried = tried;
            this.steps = steps;
            this.alongside = Collections.unmodifiableMap(new LinkedHashMap<>(alongside));
            this.terms = terms;
            this.carriers = new Carrier[terms.size()];
            for (int i = 0; i < terms.size(); i++) {
                carriers[i] = on.get(terms.get(i).getKey().term());
            }
            this.within = within;
            this.at = new Place[terms.size()];
            this.runsBetween = new NumericDomain.Bounds[terms.size()];
            for (int i = 0; i < terms.size(); i++) {
                runsBetween[i] = runs.get(terms.get(i).getKey().term());
            }
            this.fromHere = new AdditiveImage[terms.size()];
            for (int i = 0; i < terms.size(); i++) {
                Map<NumericTerm, ExactRatio> coefs = new LinkedHashMap<>();
                for (int j = i; j < terms.size(); j++) {
                    coefs.put(terms.get(j).getKey().term(), terms.get(j).getValue());
                }
                // Each term's own spacing, which is what the image was always asking for: a sum of
                // whole numbers lands on whole numbers, and one decimal among them makes it dense.
                fromHere[i] = AdditiveImage.of(coefs, term -> on.get(term).spacing());
            }
        }

        Reached solve(ExactRatio target) {
            Reached direct = straight ? straightDescent(target) : null;
            if (direct != null) {
                return direct;
            }
            levels = eliminated();
            return levels == null ? Reached.EXHAUSTED : walk(0, target, within);
        }

        /**
         * For each position, at its place in the walk, the bounds the forms the region took in leave
         * it and the positions before it once those after it are eliminated
         * ({@link LaterNumbersEliminated}); null where they leave no rational assignment at all,
         * which is a proof that the region holds none.
         *
         * <p>What lets the walk give each position only values the rest can complete. The region
         * reads those forms one bound at a time, and where a bound weighs three positions or more it
         * leaves a position wider than the bounds together do; the walk would then try value after
         * value of it that no values of the positions after it complete, each shown to leave nothing
         * only once enough of them are fixed. Eliminated in the walk's order, the bounds at a
         * position's level, with the positions before it at their values, leave exactly the
         * values some rational values of the rest complete.
         *
         * <p>Only the bounds that reach the positions are eliminated ({@link #reaching}): the rest
         * are of numbers nothing on the way to a position names, and leave every level as it is.
         * The pairs the elimination puts together are held to the figure apart from the steps the
         * walks take ({@link Steps#paired}), so the walk is allowed every step it was without it.
         * Where it stops short, the positions it did not reach are walked by what the region
         * alone leaves them, as before.
         */
        private List<List<LaterNumbersEliminated.Bound<NumericTerm>>> eliminated() {
            List<NumericTerm> order = new ArrayList<>();
            terms.forEach(each -> order.add(each.getKey().term()));
            List<LaterNumbersEliminated.Bound<NumericTerm>> bounds =
                    reaching(order, within.boundsTakenIn());
            Set<NumericTerm> after = new LinkedHashSet<>();
            bounds.forEach(each -> after.addAll(each.form().coefs().keySet()));
            after.removeAll(order);
            order.addAll(after);
            LaterNumbersEliminated<NumericTerm> eliminated = LaterNumbersEliminated.of(bounds,
                    order, Math.max(0, STEPS_A_SEARCH_MAY_TAKE - steps.paired));
            steps.paired += eliminated.pairsCombined();
            return levelsOf(eliminated);
        }

        /**
         * Where the bounds at position {@code i}'s level leave it with the positions before it at
         * the values the walk gave them ({@link #eliminated}); open where its level holds none.
         *
         * <p>Each end is where {@link #endAt} puts it.
         */
        private NumericDomain.Bounds leftByWhatWasTakenIn(int i) {
            if (i >= levels.size() || levels.get(i).isEmpty()) {
                return NumericDomain.Bounds.OPEN;
            }
            Map<NumericTerm, ExactRatio> given = new HashMap<>();
            for (int j = 0; j < i; j++) {
                if (!(at[j] instanceof Count count)) {
                    return NumericDomain.Bounds.OPEN;
                }
                given.put(terms.get(j).getKey().term(), count.exactly());
            }
            NumericTerm term = terms.get(i).getKey().term();
            boolean whole = carriers[i].spacing() == Granularity.DISCRETE;
            Endpoint min = null;
            Endpoint max = null;
            for (LaterNumbersEliminated.Bound<NumericTerm> each : levels.get(i)) {
                ExactRatio weight = each.form().coefs().get(term);
                Map<NumericTerm, ExactRatio> others = new LinkedHashMap<>(each.form().coefs());
                others.remove(term);
                ExactRatio rest = WholeValuesMeeting.valueOf(
                        new LinearForm<>(each.form().constant(), others), given);
                // weight · term + rest is below nought, so term is on one side of -rest / weight.
                if (weight == null || rest == null || !(rest.negated().dividedBy(weight)
                        instanceof ExactAnswer.Held<ExactRatio>(ExactRatio end))) {
                    continue;
                }
                boolean above = weight.signum() > 0;
                Endpoint at = endAt(end, each.strict(), above, whole);
                if (at == null) {
                    continue;
                }
                if (above) {
                    max = Endpoint.upper(max, at);
                } else {
                    min = Endpoint.lower(min, at);
                }
            }
            return new NumericDomain.Bounds(min, max);
        }

        /** What {@link #eliminated} left each position, once the walk asked. */
        private List<List<LaterNumbersEliminated.Bound<NumericTerm>>> levels;

        /**
         * The walk's first candidate at every position, taken against the runs the positions had
         * before anything was fixed, and the whole assignment held against the rules once.
         *
         * <p>The walk reads the declarations again with each position fixed, to find where the next
         * one may stand and to skip a value the rules refuse. That is the same search only if two
         * things hold, and they are two:
         *
         * <p>No region on the way to the assignment was shown empty. A settled reading of the whole
         * assignment shows nothing the readings on the way do not
         * ({@link SearchRegion#emptinessIsSettled}): a region shown empty is shown empty with more
         * said of it, so an assignment the settled reading does not show empty is one no region on
         * the way to it was shown empty of.
         *
         * <p>And the first value of each position is the same. The wider run a position has before
         * anything is fixed holds the narrower run it has once the positions before it are
         * ({@link SearchRegion#runsOnlyNarrowWhenFixed}), and so does its class; the value of the
         * assignment lies in the narrower run because the reading that does not show the assignment
         * empty leaves it there, and a value that is first in the wider run and lies in the narrower
         * one is first in it — which is the value the walk takes.
         *
         * <p>So this answers only where the region says the second of the numbers this fixes, and
         * where the whole assignment is not refused and the reading that says so is settled.
         * Anywhere else it answers null with nothing changed, and the walk runs as it would have.
         * The budgets are spent as the walk would have spent them, and a search that could not
         * afford them all is left to the walk.
         *
         * <p>What the walk meets at a narrower run that this does not is the arithmetic of the
         * same coefficients and amounts owed, so a value it cannot hold is one this cannot either,
         * and is left to the walk by the same exit.
         */
        private Reached straightDescent(ExactRatio target) {
            int last = terms.size() - 1;
            if (last < 1
                    || asked + last > HOW_OFTEN_THE_RULES_ARE_ASKED_AGAIN
                    || steps.taken + terms.size() > STEPS_A_SEARCH_MAY_TAKE
                    || !within.runsOnlyNarrowWhenFixed(
                            terms.stream().map(each -> each.getKey().term()).toList())) {
                return null;
            }
            lastSaid = null;
            Set<CompositionCapacity> unheldBefore = new HashSet<>(unheld);
            ExactRatio owed = target;
            for (int i = 0; i < last; i++) {
                ExactRatio coef = terms.get(i).getValue();
                NumericDomain.Bounds left = leaving(i + 1, owed, coef, ranBetween(i));
                List<CandidateDomain> may = mayStandIn(i, owed, coef, left, within);
                BigDecimal first = may.isEmpty() ? null : firstOf(may.getFirst());
                if (first == null || !(coef.times(ExactRatio.of(first)).flatMap(owed::minus)
                        instanceof ExactAnswer.Held<ExactRatio> remaining)) {
                    return noStraightDescent(unheldBefore);
                }
                at[i] = new Count(first);
                owed = remaining.value();
            }
            ExactRatio coef = terms.get(last).getValue();
            if (solving(last, owed, coef, leaving(last + 1, owed, coef, ranBetween(last)))
                    != Reached.FOUND || lastSaid != Said.NOT_REFUSED_AND_SETTLED) {
                return noStraightDescent(unheldBefore);
            }
            asked += last;
            steps.taken += terms.size();
            return Reached.FOUND;
        }

        /** Where position {@code i} runs before anything is fixed. */
        private NumericDomain.Bounds ranBetween(int i) {
            return runsBetween[i] == null ? NumericDomain.Bounds.OPEN : runsBetween[i];
        }

        /** Nothing left standing and nothing left over from a straight descent that did not
         *  reach a row. */
        private Reached noStraightDescent(Set<CompositionCapacity> unheldBefore) {
            Arrays.fill(at, null);
            unheld.retainAll(unheldBefore);
            return null;
        }

        /** The first value {@code may} offers a position, written as the walk writes it, or null
         *  where the walk does not take its first value from a set of this kind in one step. */
        private BigDecimal firstOf(CandidateDomain may) {
            return switch (may) {
                case CandidateDomain.One only -> only.at().at();
                case CandidateDomain.Walking every -> {
                    int aligned = Math.max(every.first().scale(), every.by().scale());
                    try {
                        yield every.first().setScale(aligned);
                    } catch (ArithmeticException cannotAlign) {
                        yield null;
                    }
                }
                default -> null;
            };
        }

        /**
         * What the item stands at once this walk's positions do: what the other parts of the item
         * were placed at, and this walk's own.
         *
         * <p>What {@link ValuesTried} holds is whole arrangements, and one is only the same as
         * another with the same targets standing at the same places. A walk asking it of its own
         * positions alone would match none of them wherever the item has other parts.
         */
        private Map<RealizationTarget, Place> wholeArrangement() {
            Map<RealizationTarget, Place> whole = new LinkedHashMap<>(alongside);
            whole.putAll(fixing());
            return whole;
        }

        /**
         * Where every position stands, which exists only after a walk that reached a row.
         *
         * <p>Refused otherwise rather than answered with the positions that happen to be fixed. A
         * walk that came back {@link Reached#EXHAUSTED} leaves the ones it gave up on standing
         * nowhere, and a map with nothing under a key is a row somebody is offered with a position
         * missing from it.
         */
        Map<RealizationTarget, Place> fixing() {
            Map<RealizationTarget, Place> out = new LinkedHashMap<>();
            for (int i = 0; i < terms.size(); i++) {
                if (at[i] == null) {
                    throw new IllegalStateException(
                            "a walk that did not reach a row has no assignment to hand over:"
                                    + " nothing stands at `" + terms.get(i).getKey() + "`");
                }
                out.put(terms.get(i).getKey(), at[i]);
            }
            return out;
        }

        /**
         * The walk from one position on, given what the positions before it left owed.
         *
         * <p>The last position is solved and every other is chosen from {@link CandidateDomain}. What
         * comes back says which of the three things happened, and the difference between the last two
         * is the whole reason this is not a boolean: a position all of whose values were tried leaves
         * an empty-handed walk a proof, and one that was cut short leaves it nothing at all.
         */
        private Reached walk(int i, ExactRatio owed,
                             SearchRegion here) {
            steps.taken++;
            if (!stepsLeft()) {
                return Reached.INCOMPLETE;
            }
            ExactRatio coef = terms.get(i).getValue();
            // Where this position runs under what the walk has fixed above it, which is not what it
            // runs in the region the search was handed. The rules leaving it nothing here is a proof
            // about this branch and about no other: the values fixed above took it away, and the
            // walk is standing where it can try a different one. So the branch is exhausted — which
            // is what {@link Reached#EXHAUSTED} says and what a value the rules refuse gets — rather
            // than the item being settled, which would say of every branch what holds of this one.
            NumericDomain.Bounds runs;
            switch (here.projectionOf(terms.get(i).getKey().term())) {
                case NumericDomain.FormProjection.Within(NumericDomain.Bounds held) ->
                        runs = held == null ? NumericDomain.Bounds.OPEN : held;
                case NumericDomain.FormProjection.NothingIsLeft _ -> {
                    return Reached.EXHAUSTED;
                }
                case null -> runs = NumericDomain.Bounds.OPEN;
            }
            runs = runs.meet(leftByWhatWasTakenIn(i));
            if (!runs.holdsAValue()) {
                return Reached.EXHAUSTED;
            }
            // Narrowed by what the positions after this one can add up to. Left at the position's own
            // ends, a box a million wide is walked a million times and the budget runs out on
            // `a + b <= 2000000` — an equation with one answer.
            NumericDomain.Bounds left = leaving(i + 1, owed, coef, runs);
            if (i == terms.size() - 1) {
                return solving(i, owed, coef, left);
            }
            // Every value there was to try was tried only where that is so of each run.
            Reached weakest = Reached.EXHAUSTED;
            for (CandidateDomain may : mayStandIn(i, owed, coef, left, here)) {
                Reached reached = tryingEach(i, may, owed, coef, here);
                if (reached == Reached.FOUND) {
                    return Reached.FOUND;
                }
                if (reached == Reached.INCOMPLETE) {
                    weakest = Reached.INCOMPLETE;
                }
            }
            return weakest;
        }

        /**
         * Where position {@code i} may stand inside {@code left}, one set for each run the
         * declarations leave it that holds any, lowest first.
         *
         * <p>The run, and the values of it that leave the rest a residue their coefficients land on.
         * Both are proofs, and the second is in the set rather than beside it — a residue off what
         * the rest can reach is one no assignment of them arrives at, and a position offering one
         * candidate has nothing for a test applied afterwards to leave.
         *
         * <p>And the numbers the position's own rules hold it to: a value of the class that the rest
         * cannot complete, and a value the rest can complete that is not of it, are one refusal, and
         * a walk that kept them apart tries what neither leaves.
         */
        private List<CandidateDomain> mayStandIn(int i, ExactRatio owed, ExactRatio coef,
                                                 NumericDomain.Bounds left, SearchRegion here) {
            NumericTerm term = terms.get(i).getKey().term();
            AffinePreimage reaches = fromHere[i + 1].affinePreimage(coef, owed, carriers[i].spacing());
            AffinePreimage held = term instanceof NumericTerm.ValueOf value
                    && here.classAt(value) instanceof HeldClass.OfResidues(Congruences residues)
                    ? reaches.heldTo(residues) : reaches;
            return runsOf(left, term, here).stream().map(run -> CandidateDomain.of(held, run))
                    .filter(may -> !(may instanceof CandidateDomain.None)).toList();
        }

        /** The walk of everything after position {@code i}, with it at each value {@code may}
         *  offers. */
        private Reached tryingEach(int i, CandidateDomain may, ExactRatio owed, ExactRatio coef,
                                   SearchRegion here) {
            return switch (may) {
                case CandidateDomain.None _ -> Reached.EXHAUSTED;
                case CandidateDomain.One only -> trying(i, only.at().at(), owed, coef, here);
                // One value out of a coset whose values fill. There is no next one to step to, so
                // what this walked was never the whole of it however the value turned out.
                case CandidateDomain.Somewhere one ->
                        trying(i, one.at().at(), owed, coef, here) == Reached.FOUND
                                ? Reached.FOUND : Reached.INCOMPLETE;
                case CandidateDomain.Walking every -> walking(i, every, owed, coef, here);
                case CandidateDomain.Outward on -> outward(i, on, owed, coef, here);
                // Neither a proof nor a set: this position's own coset could not be cut to the run
                // at all. Never `EXHAUSTED`, which the rules leaving nothing here is not — this
                // compiler simply could not say what they leave.
                case CandidateDomain.NotWorkedOut it -> {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                            it.why()));
                    yield Reached.INCOMPLETE;
                }
            };
        }

        /**
         * This position held at one value, and the walk of everything after it.
         *
         * <p>A value the rules are left nothing beside is stepped past here rather than offered and
         * refused where the row is built: refused there, one candidate coming back rejected is
         * reported as every value having been tried. Nothing being left is proved by the rules, so
         * stepping past it takes nothing out of a walk that reaches the end.
         */
        private Reached tryingRatio(int i, ExactRatio x, ExactRatio owed, ExactRatio coef,
                                    SearchRegion here) {
            // A value the host has no room to write out is a value this walk cannot try, which is
            // not a proof the rules leave nothing there: the third vocabulary and `INCOMPLETE`.
            return switch (x.writtenDecimal()) {
                case ExactAnswer.Unheld<Optional<BigDecimal>> unheldValue -> {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.VALUES_OF_A_PROGRESSION_WALKED_TO,
                            unheldValue.why()));
                    yield Reached.INCOMPLETE;
                }
                case ExactAnswer.Held<Optional<BigDecimal>> written ->
                        trying(i, written.value().orElse(null), owed, coef, here);
            };
        }

        private Reached trying(int i, BigDecimal x, ExactRatio owed,
                               ExactRatio coef, SearchRegion here) {
            SearchRegion next =
                    narrowing(here, terms.get(i).getKey().term(), x);
            if (next == null) {
                // A value the region refuses is a step of the walk as one it takes is: the
                // narrowing was worked out either way, and a run of values every one of them
                // refused would otherwise be walked to its end at no cost to the figure.
                steps.taken++;
                return Reached.EXHAUSTED;
            }
            // A value tried can put what is owed after it out of the exact arithmetic's reach where
            // this position's own value is fine enough. That is never a proof the rules leave
            // nothing here — the walk simply could not go on past this value — so it is the third
            // vocabulary and `INCOMPLETE`, and this value is neither taken nor refused.
            ExactAnswer<ExactRatio> remaining = coef.times(ExactRatio.of(x)).flatMap(owed::minus);
            if (remaining instanceof ExactAnswer.Unheld<ExactRatio> unheldRest) {
                unheld.add(new CompositionCapacity(
                        CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                        unheldRest.why()));
                return Reached.INCOMPLETE;
            }
            at[i] = new Count(x);
            Reached reached = walk(i + 1, remaining.orNull(), next);
            if (reached != Reached.FOUND) {
                at[i] = null;
            }
            return reached;
        }

        /**
         * Every value of a run, in order, and what the walk of them all came to.
         *
         * <p>Only this and a position with one value or none can end in a proof. A walk that ends
         * because every value was tried is a proof exactly where each of those values was itself
         * walked to the end, which is why what comes back is the weakest of the children rather than
         * the last of them.
         */
        private Reached walking(int i, CandidateDomain.Walking every, ExactRatio owed,
                                ExactRatio coef,
                                SearchRegion here) {
            // Aligned once, to the wider of the two scales, rather than let every step of what may
            // be a run a hundred thousand wide rescale `by` against `x` on its own: once `first` and
            // `by` share a scale, every further `add` between them holds it and builds no digit to
            // align them. The exact walk below is still what a scale this host cannot align in one
            // decimal falls back to — this is a faster route to the values that arithmetic already
            // proves reachable, not a wider one.
            BigDecimal first = every.first();
            BigDecimal by = every.by();
            int aligned = Math.max(first.scale(), by.scale());
            BigDecimal alignedFirst;
            BigDecimal alignedBy;
            try {
                alignedFirst = first.setScale(aligned);
                alignedBy = by.setScale(aligned);
            } catch (ArithmeticException cannotAlign) {
                return walkingExactly(i, every, owed, coef, here);
            }
            return walkingAtOneScale(i, alignedFirst, alignedBy, every.last(), owed, coef, here);
        }

        /**
         * {@code every}, walked at the one scale {@code first} and {@code by} were aligned to.
         *
         * <p>Every step is a same-scale sum, so no step builds digits to align the two. What a
         * same-scale sum can still meet is a value with more digits than the host holds, and a
         * step that meets one is carried on in exact ratios from the value just tried — which says
         * that value could not be held, the same as a walk that was exact from the start.
         *
         * <p>No step is taken past the last value. The next value after the last is no value of
         * the run, and forming it is work that can only refuse.
         */
        private Reached walkingAtOneScale(int i, BigDecimal first, BigDecimal by, BigDecimal last,
                                          ExactRatio owed, ExactRatio coef,
                                          SearchRegion here) {
            Reached weakest = Reached.EXHAUSTED;
            BigDecimal x = first;
            for (;;) {
                Reached reached = trying(i, x, owed, coef, here);
                if (reached == Reached.FOUND) {
                    return Reached.FOUND;
                }
                if (reached == Reached.INCOMPLETE) {
                    weakest = Reached.INCOMPLETE;
                }
                if (!stepsLeft()) {
                    return Reached.INCOMPLETE;
                }
                if (x.compareTo(last) >= 0) {
                    return weakest;
                }
                try {
                    x = x.add(by);
                } catch (ArithmeticException noRoom) {
                    return onExactly(i, ExactRatio.of(x), ExactRatio.of(by),
                            ExactRatio.of(last), weakest, owed, coef, here);
                }
            }
        }

        /**
         * {@code every}, walked in exact ratios: what a run this host cannot align {@code first}
         * and {@code by} to one scale for falls back to.
         *
         * <p>Worked out exactly and never asked of the two decimals directly: a run whose first and
         * step are ordinary can still meet a next value the exact arithmetic could not hold, and
         * stepping past that one is never a proof the run was walked to the end.
         */
        private Reached walkingExactly(int i, CandidateDomain.Walking every, ExactRatio owed,
                                       ExactRatio coef,
                                       SearchRegion here) {
            ExactRatio x = ExactRatio.of(every.first());
            ExactRatio last = ExactRatio.of(every.last());
            Reached reached = tryingRatio(i, x, owed, coef, here);
            if (reached == Reached.FOUND) {
                return Reached.FOUND;
            }
            Reached weakest = reached == Reached.INCOMPLETE ? Reached.INCOMPLETE : Reached.EXHAUSTED;
            if (!stepsLeft()) {
                return Reached.INCOMPLETE;
            }
            if (x.compareTo(last) >= 0) {
                return weakest;
            }
            return onExactly(i, x, ExactRatio.of(every.by()), last, weakest, owed, coef, here);
        }

        /**
         * The rest of a run after {@code tried}, walked in exact ratios, where {@code weakest} is
         * what the values up to and including {@code tried} came to.
         */
        private Reached onExactly(int i, ExactRatio tried, ExactRatio step, ExactRatio last,
                                  Reached upToTried, ExactRatio owed, ExactRatio coef,
                                  SearchRegion here) {
            ExactRatio x = tried;
            Reached weakest = upToTried;
            for (;;) {
                ExactAnswer<ExactRatio> next = x.plus(step);
                if (next instanceof ExactAnswer.Unheld<ExactRatio> unheldNext) {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.VALUES_OF_A_PROGRESSION_WALKED_TO,
                            unheldNext.why()));
                    return Reached.INCOMPLETE;
                }
                x = next.orNull();
                Reached reached = tryingRatio(i, x, owed, coef, here);
                if (reached == Reached.FOUND) {
                    return Reached.FOUND;
                }
                if (reached == Reached.INCOMPLETE) {
                    weakest = Reached.INCOMPLETE;
                }
                if (!stepsLeft()) {
                    return Reached.INCOMPLETE;
                }
                if (x.compareTo(last) >= 0) {
                    return weakest;
                }
            }
        }

        /**
         * A progression nothing bounds, from the value it names outward.
         *
         * <p>Never a proof. What is walked is a run without an end, so an empty-handed walk of as
         * many of its values as this is willing to take says only that those values were not the
         * one.
         *
         * <p>More than one of them, for what the rules can do to a value the arithmetic leaves: the
         * coset says which values leave the rest something they reach, and a rule the region carries
         * can refuse one of those without refusing the next. How many are worth trying is this
         * search's own answer — {@link Outwards} carries the order they are tried in and no
         * allowance of its own, and what a step past a refused value buys is not the same question
         * here as it is for a pair on a line.
         */
        private Reached outward(int i, CandidateDomain.Outward on, ExactRatio owed,
                                ExactRatio coef,
                                SearchRegion here) {
            // The coset is what the arithmetic leaves the position and the run is where the rules
            // leave it; what the declarations leave its values is not given to this search, so
            // there is no set here to narrow by and the identity of that crossing is what goes in.
            // Each value is still put to the region below, which is where a rule that refuses one
            // of them answers.
            Outwards.Walked walked = Outwards.from(new Count(on.from()), new Count(on.by()),
                    carriers[i], on.within(), VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT,
                    VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT,
                    ValueSet.ANY, PlacesApart.NONE);
            for (Place x : walked) {
                if (trying(i, Count.number(x).at(), owed, coef, here) == Reached.FOUND) {
                    return Reached.FOUND;
                }
                if (!stepsLeft()) {
                    return Reached.INCOMPLETE;
                }
            }
            // Never a proof either way: a run without an end is not walked to the end, and a walk
            // of every value this had is still a walk of a progression. What the figure adds is
            // only said where the run held one more and this did not take it — added whenever the
            // walk came back empty, it would name a figure over a run that had nothing further in
            // it, which is this compiler claiming to have been stopped where it was not.
            switch (walked.ended()) {
                case HAVING_TRIED_THEM_ALL -> { }
                // One figure named twice, because this walk is given no set and no holes: every
                // place of the run is a place to take, so the looking and the taking are the same
                // number and the reader is owed the same one whichever arm the walk ended on.
                case AT_THE_FIGURE_OF_CANDIDATES, AT_THE_FIGURE_OF_PLACES_LOOKED_AT ->
                        stoppedBy.add(CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED);
                // A progression is a sum of counts, and a sum exists only over orders that count
                // ({@link LevelSpace#addedUpOver}). So a walk of one that had no step to take is a
                // form over an order with no arithmetic, which is refused before a search is built.
                case WITH_NO_STEP_TO_TAKE -> throw new IllegalStateException(
                        "a progression over an order with no step: " + carriers[i]);
                // Stopped at a value this could not hold, which no figure reaches past: the third
                // vocabulary, with which of the two ways it went unheld.
                case AT_A_PLACE_IT_COULD_NOT_HOLD -> unheld.add(new CompositionCapacity(
                        CompositionCapacity.Where.VALUES_OF_A_PROGRESSION_WALKED_TO,
                        walked.unheld()));
            }
            return Reached.INCOMPLETE;
        }

        /**
         * The last position, solved rather than tried, and every way it can fail is a proof.
         *
         * <p>The division itself is exact. What decides the answer is whether the quotient is a
         * value the position holds: where its values step, a whole number; where they fill, a number
         * a model can write. A third is neither, and what that says is that this prefix has no last
         * value — never that this compiler could not find one.
         *
         * <p>Then the ends themselves, which say whether they are their own values, and then the
         * rules with every position fixed — the one place a whole assignment exists to be held
         * against them. Each of the three refuses on something proved, so a walk that ends here
         * empty-handed has ended.
         */
        private Reached solving(int i, ExactRatio owed, ExactRatio coef,
                                NumericDomain.Bounds left) {
            // The quotient itself can be a value no ratio holds, where what is owed and what this
            // position weighs stand at the two ends of the exponents. That is this walk meeting the
            // arithmetic's own limit, the same as the value below being too fine to write.
            ExactRatio quotient;
            switch (owed.dividedBy(coef)) {
                case ExactAnswer.Held<ExactRatio> held -> quotient = held.value();
                case ExactAnswer.Unheld<ExactRatio> unheldQuotient -> {
                    unheld.add(new CompositionCapacity(
                            CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                            unheldQuotient.why()));
                    return Reached.INCOMPLETE;
                }
            }
            BigDecimal solved;
            if (carriers[i].spacing() == souther.compiler.numeric.Granularity.DISCRETE) {
                if (!quotient.isWhole()) {
                    return Reached.EXHAUSTED;
                }
                // Whole, and still one the exact arithmetic can meet no room for: a whole quotient
                // this fine can be one whose digits are past what this host addresses. Not a proof
                // either way, the same as every other place this walk meets the arithmetic's own
                // limit — `INCOMPLETE`, with the third vocabulary saying which value it was.
                switch (quotient.truncated()) {
                    case ExactAnswer.Held<java.math.BigInteger> held ->
                            solved = new BigDecimal(held.value());
                    case ExactAnswer.Unheld<java.math.BigInteger> unheldQuotient -> {
                        unheld.add(new CompositionCapacity(
                                CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                                unheldQuotient.why()));
                        return Reached.INCOMPLETE;
                    }
                }
            } else {
                switch (quotient.writtenDecimal()) {
                    case ExactAnswer.Held<Optional<BigDecimal>> written -> {
                        // No decimal is the quotient, so no value of a dense position is.
                        if (written.value().isEmpty()) {
                            return Reached.EXHAUSTED;
                        }
                        solved = written.value().get();
                    }
                    case ExactAnswer.Unheld<Optional<BigDecimal>> unheldQuotient -> {
                        unheld.add(new CompositionCapacity(
                                CompositionCapacity.Where.VALUES_A_POSITION_ON_THE_WAY_IS_WALKED_TO,
                                unheldQuotient.why()));
                        return Reached.INCOMPLETE;
                    }
                }
            }
            // Held against the ends themselves, which say whether they are their own values. A bound
            // of `> 0` leaves one and not zero, and rounding the end to a number first loses which of
            // the two it is.
            if (!left.admits(new Count(solved))) {
                return Reached.EXHAUSTED;
            }
            at[i] = new Count(solved);
            Said said = theDeclarationsSaid();
            if (said == Said.REFUSED) {
                at[i] = null;
                return Reached.EXHAUSTED;
            }
            lastSaid = said;
            // And not one a row was already built from that did not stand. Stepped past like a
            // value the rules leave nothing beside, and said as a walk that was cut short rather
            // than one that tried everything: what took this assignment away is this compiler
            // having looked, so a walk that gave it up proves nothing about the level.
            if (tried.holds(wholeArrangement())) {
                at[i] = null;
                return Reached.INCOMPLETE;
            }
            return Reached.FOUND;
        }

        /**
         * The rules with one more position fixed, or null where they are then left nothing.
         *
         * <p>Narrowing, and only that. Null is a proof and the value is skipped on it, so a walk
         * that skips every one of them has still walked everything there was.
         *
         * <p><b>Asked while it is worth asking.</b> Each of these reads the declarations reaching the
         * positions again, and a box wide enough to walk for a hundred thousand steps is wide enough
         * to read them a hundred thousand times. Past {@link #HOW_OFTEN_THE_RULES_ARE_ASKED_AGAIN}
         * the walk carries on against what the rules left before anything was fixed, which is wider
         * and is sound: it offers assignments this would have skipped, and skips none it would have
         * kept.
         *
         * <p>What giving this up may not give up is the answer. An assignment out of the wider box
         * that nothing held against the rules is one the record can refuse, and offered as a row it
         * comes back refused where it is built — which is the defect this reading exists to remove,
         * arriving by way of a budget. So the last step is {@link #theDeclarationsSaid} and is
         * not budgeted.
         */
        private SearchRegion narrowing(
                SearchRegion here, NumericTerm term,
                BigDecimal at) {
            if (asked >= HOW_OFTEN_THE_RULES_ARE_ASKED_AGAIN) {
                return here;
            }
            asked++;
            SearchRegion next = here.given(term, new Count(at));
            return next.emptiness().isPresent() ? null : next;
        }

        /**
         * What the rules said, with every position of the form fixed at what the walk chose: that
         * they leave nothing, that they were not shown to, or that they were not and the reading
         * of them is settled ({@link Said}).
         *
         * <p>Not that a value exists. Nothing here builds one, and the rules leaving something is
         * not the same as something being writable — what settles that is the row itself, where it
         * is built. What this refuses is narrower and is the whole of what was wrong: an assignment
         * the rules are already known to refuse, offered as a row and reported as though the point
         * had nothing at it.
         *
         * <p>Asked of the whole assignment and not of the last position, because that is what an
         * assignment is. Where the narrowing above ran out, the values chosen before this one were
         * never put to the rules at all, so asking about the last of them alone would hold the walk
         * to nothing it had not already checked.
         */
        private Said theDeclarationsSaid() {
            java.util.Map<RealizationTarget, Place> all = new LinkedHashMap<>();
            for (int j = 0; j < terms.size(); j++) {
                all.put(terms.get(j).getKey(), at[j]);
            }
            return declarationsSaid(all, within);
        }

        /** What the declarations said of the last whole assignment {@link #solving} held against
         *  them and did not find refused; null before one. */
        private Said lastSaid;

        /**
         * The run this position has, narrowed by what the positions after it can add up to.
         *
         * <p>The interval half of where it may stand and not the whole of it. What the rest can add
         * up to is an interval; what this one has to contribute for the residue to land in it is
         * another; both are proofs, so the run is the tighter of them and not the position's own
         * ends. Which values of that run leave the rest a residue their coefficients land on is the
         * other half, and {@link CandidateDomain} is where the two meet.
         *
         * <p>Read off the rules as they stood before anything was fixed. A form's suffix has a run
         * inside the region at hand as well, and it is narrower wherever a rule relates the
         * positions — asking for that one is the change the walk's own cost note argues against, and
         * it is a question of its own rather than part of where a position may stand.
         */
        private NumericDomain.Bounds leaving(int rest, ExactRatio owed, ExactRatio coef,
                                             NumericDomain.Bounds within) {
            ExactRatio[] reach = reach(rest);
            if (reach == null || coef.isZero()) {
                return within;
            }
            // owed - coef * x must lie in [reach0, reach1], so coef * x lies in
            // [owed - reach1, owed - reach0]. Where `owed` and a reach a model's own decimals put
            // far enough apart in scale meet an arithmetic that cannot sum them, this narrows by
            // nothing rather than by a value it cannot hold — the same answer `reach` itself gives
            // for an end nothing bounds.
            ExactRatio oneApart = owed.minus(reach[1]).orNull();
            ExactRatio otherApart = owed.minus(reach[0]).orNull();
            if (oneApart == null || otherApart == null) {
                return within;
            }
            ExactRatio one = oneApart.dividedBy(coef).orNull();
            ExactRatio other = otherApart.dividedBy(coef).orNull();
            if (one == null || other == null) {
                return within;
            }
            ExactRatio low = one.compareTo(other) <= 0 ? one : other;
            ExactRatio high = one.compareTo(other) <= 0 ? other : one;
            Count lowWritten = written(low, java.math.RoundingMode.FLOOR);
            Count highWritten = written(high, java.math.RoundingMode.CEILING);
            if (lowWritten == null || highWritten == null) {
                return within;
            }
            return new NumericDomain.Bounds(
                    Endpoint.lower(within.min(), Endpoint.inclusive(lowWritten)),
                    Endpoint.upper(within.max(), Endpoint.inclusive(highWritten)));
        }

        /**
         * A derived end as a count somebody could write: the number itself where a decimal is it,
         * and rounded the way {@code towards} says where none is.
         *
         * <p><b>Outward and never inward.</b> What this bounds is a proof — a value outside it is one
         * no assignment of the rest completes — so a bound rounded the wrong way takes a value the
         * box holds out of the walk, and a walk that then finds nothing calls the level unreachable.
         * Rounded to sixteen digits at the nearest, {@code a = 10000000000000001} was rounded to
         * {@code 10000000000000000} and the one pair that meets the line was proved not to exist.
         *
         * <p>The division above is exact, so what is left here is only that the interval algebra
         * this end is handed to counts in decimals. A third has none, and the number written out for
         * it is past where the rules stop rather than short of it.
         */
        private static Count written(ExactRatio at, java.math.RoundingMode towards) {
            // No end where the host has no room to write the count out: the end is dropped and the
            // range is wider, which is sound for the reason above.
            if (!(Count.written(at) instanceof ExactAnswer.Held<Optional<Count>> exactly)) {
                return null;
            }
            if (exactly.value().isPresent()) {
                return exactly.value().get();
            }
            BigDecimal outward =
                    at.asDecimal(towards, DIGITS_A_DERIVED_END_KEEPS).orNull();
            return outward == null ? null : new Count(outward);
        }

        /**
         * The least and the greatest the positions from {@code i} on can add up to, or null where
         * one of them is unbounded and there is nothing to say.
         */
        private ExactRatio[] reach(int i) {
            List<ExactRatio> leasts = new ArrayList<>();
            List<ExactRatio> mosts = new ArrayList<>();
            for (int j = i; j < terms.size(); j++) {
                NumericDomain.Bounds within = runsBetween[j];
                ExactRatio coef = terms.get(j).getValue();
                ExactRatio low = numberOf(within.min());
                ExactRatio high = numberOf(within.max());
                if (low == null || high == null) {
                    return null;
                }
                ExactRatio one = coef.times(low).orNull();
                ExactRatio other = coef.times(high).orNull();
                if (one == null || other == null) {
                    return null;
                }
                // A model's own ends can be far enough apart in scale, running, that the exact
                // arithmetic cannot carry the product or the sum this narrowing is built from.
                // Nothing to say is already this method's own answer for an end nothing bounds, so
                // an unheld number reads the same way: `leaving` narrows by nothing rather than by
                // a value this cannot hold. The terms are summed as one sum each, which holds no
                // partial sum: the order they come in is the positions' names, and a run of
                // additions would be refused or not by it.
                leasts.add(one.compareTo(other) <= 0 ? one : other);
                mosts.add(one.compareTo(other) <= 0 ? other : one);
            }
            ExactRatio least = ExactRatio.sum(leasts).orNull();
            ExactRatio most = ExactRatio.sum(mosts).orNull();
            if (least == null || most == null) {
                return null;
            }
            return new ExactRatio[] {least, most};
        }

        private static ExactRatio numberOf(Endpoint end) {
            return end == null || !(end.at() instanceof Count count) ? null : count.exactly();
        }

    }

    /** Where {@code where} lands relative to {@code common}, or which way the exact arithmetic could
     *  not hold a level it needed to move — the first such reason met, said instead of the item that
     *  reason stopped {@link #relativeTo} composing. */
    private record Related(Criterion where, UnheldNumber unheld) {}

    /**
     * The item read as a question about one place of one carrier, given where the other position
     * stands.
     *
     * <p>A level of a distance says nothing about a carrier's order until the other end of it is
     * known. Once it is, an item about the pair is an item about one place — which is why the two
     * are searched for by one procedure rather than by two that agreed by being written alike.
     */
    private static Related relativeTo(Criterion where, Place common, Carrier of) {
        // Every level of the item read as the place it lands on once the other end of the line is
        // known. Mapped one level at a time and not by handing one place to all of them: a run has
        // two ends and a line between them, and a mapping that gave them all the same place left a
        // run that said nothing about which side of the line it lay — so a search took whatever the
        // declared domain offered first and a row on the line came back for a point past it.
        // Where a level lands is said as on a place, past one end of the carrier, or nowhere, and
        // which of them it is decides what it means: a line with no place is an item this order
        // cannot be read as at all, and a run's end past the carrier on its own outer side is a run
        // that reaches as far as the carrier does ({@link Band#mappedBy}).
        UnheldNumber[] unheld = {null};
        Function<Level, Band.Landing> onto = level -> {
            MovedTo moved = movedBy(common, level, of);
            if (moved.unheld() != null && unheld[0] == null) {
                unheld[0] = moved.unheld();
            }
            if (moved.place() != null) {
                return new Band.Landing.On(new Level.OnACarrier(of, moved.place()));
            }
            return moved.past() != null ? new Band.Landing.PastTheEnd(moved.past())
                    : new Band.Landing.Nowhere();
        };
        Criterion mapped = switch (where) {
            case Criterion.AtTheLevel at -> only(new Criterion.AtTheLevel(onto.apply(at.at())
                    .level()), onto.apply(at.at()).level());
            case Criterion.Within within -> {
                Band run = within.band().mappedBy(onto);
                yield run == null ? null : new Criterion.Within(run,
                        within.except() == null ? null : onto.apply(within.except()).level(),
                        within.away());
            }
        };
        return new Related(unheld[0] == null ? mapped : null, unheld[0]);
    }

    /** An item, unless the level it is written against has no place on this order. */
    private static Criterion only(Criterion made, Level against) {
        return against == null ? null : made;
    }

    /**
     * A place of {@code carrier} the item accepts, or null where this composes none.
     *
     * <p>Composed and then asked. Which place stands at an item and whether a place is at that item
     * are two answers, and the second already exists — worked out apart, the two came apart. So what
     * is composed is put back to the item, and a place the item does not accept stands for nothing:
     * a row offered for a side that is really at the point against the line is a row an author pastes
     * and re-measures to find the item still uncovered.
     */
    private static Place placeMeeting(Criterion where, NumericTerm.FromOnePosition term,
                                      Carrier carrier, NumericDomain.Bounds bounds,
                                      HeldClass members, WitnessSearch looking,
                                      SearchRegion region, ValuesTried tried,
                                      Map<RealizationTarget, Place> given,
                                      List<Place> refused, Set<CompositionBudget> stoppedBy) {
        PlacesApart apart = tried.apartFor(RealizationTarget.ofAPlace(term), given);
        if (!refused.isEmpty()) {
            List<Place> held = new ArrayList<>(apart.places());
            held.addAll(refused);
            apart = PlacesApart.of(held);
        }
        Place offered = switch (where) {
            // The level itself, and the set is not asked. A point on a line stands where the rule
            // wrote it; held to what the declarations admit, a line drawn at a value they refuse
            // would stop being an item rather than being reported as one nothing can stand at.
            // A level already tried with the rest of them standing where they stand now is not
            // offered again. The rule wrote one place here and a row built from that arrangement
            // did not stand, so there is nothing else to offer under it — said as nothing composed
            // rather than as the same place a second time, which a caller asking again would read
            // as a search that had not moved.
            case Criterion.AtTheLevel at ->
                    apart.has(at.at().asAPlace()) ? null : at.at().asAPlace();
            // Nothing composed where nothing worked out what the position holds. Which is this
            // compiler's own limit and is reported in the word it has for one: a run searched against
            // a set nobody established would offer a row at a position whose rules were never read.
            // A path the reading puts no position at is not that, and the run is what a value there
            // is composed from.
            case Criterion.Within within -> {
                ValueSet admits = looking.toComposeFrom(term, region).toCrossTheRunWith();
                OrderedRuns declared = term instanceof NumericTerm.ValueOf value
                        ? region.orderedRegionAt(value) : null;
                yield admits == null ? null
                        : someValueIn(within, carrier, bounds, declared, admits, members, apart,
                                looking::meter, stoppedBy);
            }
        };
        if (offered == null) {
            return null;
        }
        // The grid is asked first and separately. What a carrier's values are spaced by says what a
        // place may be sharpened onto and does not promise that every number between two counts is
        // one of them, which is the carrier's question rather than the item's.
        Place onTheGrid = carrier.onTheGrid(offered);
        return onTheGrid != null && accepts(where, carrier, onTheGrid) ? onTheGrid : null;
    }

    /**
     * Whether the item holds no place of {@code carrier} inside any of {@code declared} — false
     * where nothing was declared apart, since then the region's own answer is the whole of it.
     */
    private static boolean inNoDeclaredRun(Criterion where, Carrier carrier,
                                           NumericDomain.Bounds bounds, OrderedRuns declared) {
        if (declared == null) {
            return false;
        }
        return switch (where) {
            case Criterion.AtTheLevel at -> {
                Place place = at.at().asAPlace();
                yield place != null
                        && declared.runs().stream().noneMatch(run -> run.admits(place));
            }
            case Criterion.Within within -> declared.partsOf(bounds).stream()
                    .allMatch(part -> within.runsInside(carrier, part.min(), part.max())
                            .isEmpty());
        };
    }

    /**
     * The parts of {@code bounds} inside each run the declarations leave the value {@code term} is,
     * lowest first; {@code bounds} alone where they left it one, or where the term is a number
     * taken of a value and no value itself.
     *
     * <p>What a walk of a position goes over. Between two runs is a gap every alternative refuses,
     * and one walk over the ends around them spends what it may try inside it.
     */
    static List<NumericDomain.Bounds> runsOf(NumericDomain.Bounds bounds, NumericTerm term,
                                             SearchRegion within) {
        return runsOf(bounds, term instanceof NumericTerm.ValueOf value
                ? within.orderedRegionAt(value) : null);
    }

    /** The parts of {@code bounds} inside each of {@code declared}, lowest first; {@code bounds}
     *  alone where nothing was declared apart ({@link OrderedRuns#partsOf}). */
    static List<NumericDomain.Bounds> runsOf(NumericDomain.Bounds bounds, OrderedRuns declared) {
        return declared == null ? Collections.singletonList(bounds) : declared.partsOf(bounds);
    }

    /**
     * A place inside the run this item is, that the position's values take in.
     *
     * <p>The end the item is named for is tried first, in each run in turn. That is what makes the
     * row one beside the boundary rather than one at the far side of the partition, and the item
     * carries which end it is: asked for a second time by a caller, a run could be read from the end
     * it is not named for, which is one decision given from two places.
     *
     * <p>And the values themselves once every one of those ends is refused. Which is the same
     * arrangement {@link Carrier#somethingOtherThan} is under, reached for the same reason: the ends
     * read better in a row than anything worked out of a set, and they are not exhaustive — a run
     * bounded by a rule about one number of the position starts at the one value a rule about another
     * refuses, and nothing about the run says so. The set is crossed with the run rather than asked
     * on its own, so a value it holds inside the run is not lost to whichever value it names first.
     *
     * <p><b>An allowance per crossing, which is why what arrives is the way to get one.</b> An item
     * is a region and a region is as many runs as the rules leave it, so this crosses the set with
     * each of them in turn — and a meter spends down. Shared between the runs, what the first
     * crossing cost would be taken off what the second may spend, and whether a run is answered
     * would follow from where it came in the order they are looked at. Which order that is is a
     * searching policy and no answer about the values ({@link LevelRegion}).
     *
     * <p>Where a choice of ranges in the declarations left the value runs apart, the item is
     * crossed with each of them: {@code bounds} is the ends around them, and an end of the item
     * that falls in a gap is a place every alternative refuses.
     *
     * @param declared the runs the declarations left the value, or null where they left one
     */
    private static Place someValueIn(Criterion.Within within, Carrier carrier,
                                     NumericDomain.Bounds bounds, OrderedRuns declared,
                                     ValueSet admits, HeldClass members, PlacesApart apart,
                                     Supplier<Meter> allowance, Set<CompositionBudget> stoppedBy) {
        LevelSpace space = LevelSpace.onACarrier(carrier);
        List<LevelInterval> runs = new ArrayList<>();
        for (NumericDomain.Bounds each : runsOf(bounds, declared)) {
            runs.addAll(within.runsInside(carrier, each.min(), each.max()));
        }
        // A value held to a class is a value of the class, so the places are drawn from it. What
        // walks the run does not know the class, and a place it names that is outside it is one the
        // rules refuse: the second walk below is no way to a member the first did not reach.
        if (!(members instanceof HeldClass.None)) {
            return someMemberIn(within, runs, carrier, admits, members, apart, stoppedBy);
        }
        for (LevelInterval look : runs) {
            // And not one this point was already tried at. The run's own representative is the
            // cheap answer and stays the first one offered; offered again after the row built from
            // it did not stand, it would be the whole of what a second asking ever reaches, and the
            // search below it would never be asked.
            if (space.witness(look, within.away()).level() instanceof Level.OnACarrier on
                    && carrier.admitted(admits, on.at()) && !apart.has(on.at())) {
                return on.at();
            }
        }
        for (LevelInterval look : runs) {
            OrderedInterval run = runOf(look, carrier);
            Place held = run == null ? null
                    : carrier.somewhereIn(admits, run, apart, allowance.get());
            if (held != null) {
                return held;
            }
        }
        return null;
    }

    /**
     * The first member of a class that a run of the item holds and the position's values take in,
     * which is not one already tried or refused — or null where none is.
     *
     * <p>Every run in turn, each from the end the item is named for, so the row is the one beside
     * the boundary. A run is a number of the class at its ends only by luck, which is why the ends
     * are not what is offered: what a place is held apart for is asked of each member in turn, and a
     * member refused leaves the next one to try rather than the search having nothing to go on.
     *
     * <p>Where the runs held more members than were looked at, that is said beside the answer: a
     * search that left members untried found no proof that there is none.
     */
    private static Place someMemberIn(Criterion.Within within, List<LevelInterval> runs,
                                      Carrier carrier, ValueSet admits, HeldClass members,
                                      PlacesApart apart, Set<CompositionBudget> stoppedBy) {
        boolean leftSome = false;
        for (LevelInterval look : runs) {
            OrderedInterval run = runOf(look, carrier);
            if (run == null) {
                continue;
            }
            ClassMembers inside = members.within(
                    new NumericDomain.Bounds(run.low(), run.high()), within.away(),
                    VALUES_A_PROGRESSION_WITHOUT_AN_END_IS_TRIED_AT);
            for (Place each : inside.notApart(apart)) {
                if (carrier.admitted(admits, each)) {
                    return each;
                }
            }
            leftSome |= inside.stoppedShort();
        }
        if (leftSome) {
            stoppedBy.add(CompositionBudget.VALUES_OF_AN_UNBOUNDED_PROGRESSION_TRIED);
        }
        return null;
    }

    /**
     * One run of the levels as a run of the carrier's own places, or null where its ends are not
     * places of the position.
     *
     * <p>Null where an end says how much of the quantity a rule wrote rather than a value of it. Such
     * a run is in the written form's units, and a set of the position's values has nothing to say
     * about a number in them — put to one, the set would be answering about a value nobody holds.
     */
    static OrderedInterval runOf(LevelInterval look, Carrier carrier) {
        Endpoint low = endOf(look.low(), carrier);
        Endpoint high = endOf(look.high(), carrier);
        boolean lost = (look.low() != null && low == null)
                || (look.high() != null && high == null);
        return lost ? null : new OrderedInterval(low, high);
    }

    /** One end of such a run, or null where it is not a place of the position. */
    private static Endpoint endOf(Bound end, Carrier carrier) {
        if (end == null || !end.at().per().equals(ExactRatio.ONE)) {
            return null;
        }
        return end.at().written() instanceof Level.OnACarrier on && on.of().equals(carrier)
                ? new Endpoint(on.at(), end.inclusive()) : null;
    }

    /**
     * Whether a place of {@code carrier} is at this item.
     *
     * <p>The item's own answer and not a second reading of it. Whether a value stands at an item is
     * one question with one answer ({@link Criterion#holds}); worked out again from an order and a
     * level the item was written against, the two came apart wherever the item is a run — a run has
     * two ends and a line, and one comparison cannot say all three.
     */
    private static boolean accepts(Criterion where, Carrier carrier, Place at) {
        return where.holds(new Level.OnACarrier(carrier, at));
    }

    /**
     * Where both positions of a line between them can stand, once the level's distance is taken off
     * the first.
     *
     * <p>What proves a row can be written on such a line. The line is where the two positions are
     * equal, so a row on it writes one place at both — and whether one exists is the two positions'
     * ranges read together, which is a question the rules answer without anything being built.
     *
     * <p>Null is not a proof of the opposite. Two ranges that leave no place leave none, and that is a
     * fact about the rules; a range this could not read in full is a range this did not read, and the
     * caller is the one holding whether that happened.
     */
    static NumericDomain.Bounds commonRange(NumericDomain.Bounds on, NumericDomain.Bounds against,
                                            Carrier carrier, ExactRatio apart) {
        NumericDomain.Bounds moved = carrier.counts() ? shifted(on, apart.negated()) : on;
        return new NumericDomain.Bounds(
                Endpoint.lower(moved == null ? null : moved.min(),
                        against == null ? null : against.min()),
                Endpoint.upper(moved == null ? null : moved.max(),
                        against == null ? null : against.max()));
    }

    /**
     * What the rules leave one position, read as what they leave the other one standing that far
     * from it.
     *
     * <p>The distance is part of the question. Two positions each left {@code [0, 100]} have every
     * place in common where the rule cuts where they meet, and only {@code [1, 100]} where it holds
     * them one apart — the pair at zero would put the first at minus one, which its own rules
     * refuse. Intersected without the distance, the search offered exactly that pair and the report
     * said every value tried had been refused.
     */
    private static NumericDomain.Bounds shifted(NumericDomain.Bounds bounds, ExactRatio by) {
        if (bounds == null) {
            return null;
        }
        return new NumericDomain.Bounds(moved(bounds.min(), by), moved(bounds.max(), by));
    }

    /**
     * An end moved by the distance, or no end where the place it moves to is none this can write.
     *
     * <p>Dropping the end widens the range, and that is sound here: what this bounds is where a
     * search starts looking, and every placement it composes is put back to the rules before it is
     * handed back ({@link #found}). A wider start costs looking and never offers a placement the
     * rules refuse.
     */
    private static Endpoint moved(Endpoint end, ExactRatio by) {
        if (end == null || !(end.at() instanceof Count count)) {
            return end;
        }
        ExactRatio moved = count.exactly().plus(by).orNull();
        if (moved == null) {
            return null;
        }
        // And none where the host has no room to write the count out, for the same reason.
        return switch (Count.written(moved)) {
            case ExactAnswer.Held<Optional<Count>> written ->
                    written.value().map(at -> new Endpoint(at, end.inclusive())).orElse(null);
            case ExactAnswer.Unheld<Optional<Count>> _ -> null;
        };
    }

    /**
     * Where a row would stand at an item, by the way such a row is found ({@link PointSearchGoal}),
     * leaving out the places already tried — or why nothing is offered.
     *
     * <p><b>The one way in, whichever way the row is found.</b> What the rules prove before
     * anything is looked for is proved here first for both: a region shown to hold nothing holds
     * no row, solved for or run. Each way of finding one asked apart, a way added later would have
     * to remember the proof, and a search that did not would say a candidate was missing where
     * the model leaves nothing.
     *
     * <p>Then the item's own: a constraint is solved for, with the proofs only a constraint can
     * make ({@link #realize(Standing, SearchRegion, WitnessSearch, ValuesTried)}); a number only a
     * run works out is offered its next candidate ({@link RowsARunIsTriedFor}), held to the rules
     * as every placement is, and nothing is solved for or run here. What a row built at it works
     * out is read where it is run.
     */
    public Realization realize(PointSearchGoal goal, SearchRegion within, WitnessSearch looking,
                               ValuesTried tried) {
        if (within == null || looking == null) {
            throw new IllegalArgumentException("a search looks inside a region, at positions whose"
                    + " values it asks what they admit: " + within + ", " + looking);
        }
        if (within.emptiness().isPresent()) {
            return new Realization.Impossible();
        }
        return switch (goal) {
            case PointSearchGoal.ByConstraints(Standing constraint) ->
                    realize(constraint, within, looking, tried);
            case PointSearchGoal.ByObservation observed -> nextCandidate(observed, within, tried);
        };
    }

    /**
     * The first candidate for {@code goal} that was not tried and the rules were not shown to
     * refuse, or that every one of them was: the population is said, and nothing is proved of it.
     * A goal with no candidate says that none was composed, since there is no population to say.
     */
    private Realization nextCandidate(PointSearchGoal.ByObservation goal, SearchRegion within,
                                      ValuesTried tried) {
        List<Map<RealizationTarget, Place>> candidates = RowsARunIsTriedFor.candidates(goal);
        if (candidates.isEmpty()) {
            return Realization.Unknown.nothingComposedOne();
        }
        for (Map<RealizationTarget, Place> each : candidates) {
            if (found(each, within, tried) instanceof Realization.Found offered) {
                return offered;
            }
        }
        return Realization.Unknown.searchLeftSomethingUntried(Set.of(),
                Set.of(RowsARunIsTriedFor.repertoireOf(goal)));
    }

    /**
     * A placement handed back, or nothing composed where the rules were shown to leave none.
     *
     * <p><b>The one place a placement becomes an answer.</b> What a search may hand back is the same
     * thing whatever it was searching for — one position at a place of its carrier, two of them a
     * distance apart, a form at a level — and each of those was written on its own. Written on its
     * own, each also had to remember the last step, and two of the three did not: a shape whose
     * search is added later inherits the obligation only if there is one place that carries it.
     *
     * <p>What it means is that the rules were not shown to refuse this placement. Not that a value
     * exists — nothing here builds one, and an emptiness nobody proved is not a value proven to
     * exist. What it removes is narrower and is what a search over ranges gets wrong: a placement
     * the rules are already known to refuse, offered as a row and then reported as though the point
     * had nothing at it.
     *
     * <p><b>And the same for an arrangement a row was already built from.</b> A caller that asks
     * again has asked again for a reason, and one handed back what it handed back before spends
     * every value it is allowed on the one arrangement. Each search narrows by what was tried where
     * it can — a carrier is asked for a place away from them, a walk steps past an arrangement it
     * reaches — and this is where that stops being each search's to remember.
     */
    private Realization found(Map<RealizationTarget, Place> fixing,
                              SearchRegion within, ValuesTried tried) {
        if (tried.holds(fixing)) {
            return Realization.Unknown.nothingComposedOne();
        }
        return theDeclarationsHaveNotRefused(fixing, within)
                ? new Realization.Found(fixing)
                : Realization.Unknown.nothingComposedOne();
    }

    /**
     * Whether the declarations — the types and the rules written on them — with every position of
     * an item fixed at what was chosen, were not shown to leave nothing.
     *
     * <p>Not that a value exists. Nothing here builds one, and an emptiness nobody proved is not a
     * value proven to exist — what settles that is the row itself, where it is built. What this
     * refuses is narrower and is the whole of what a search over ranges gets wrong: an assignment
     * the rules are already known to refuse, offered as a row and then reported as though the point
     * had nothing at it.
     *
     * <p>Of the whole assignment, because that is what an assignment is. A relation between two
     * positions is in neither of their ranges, so a walk that held each of them to its own ends has
     * checked nothing about the pair.
     *
     * <p><b>Places that are not numbers settle nothing here, so a placement made of them is handed
     * back unheld.</b> A rule relating two strings is one the arithmetic has no word for, and what
     * it leaves them is not something this can be asked — so what is promised is that a placement
     * the rules were shown to refuse is not offered, and it is promised where the rules can be asked
     * about the values in it. Anything more would be a claim about an order this reading does not
     * reach.
     */
    private boolean theDeclarationsHaveNotRefused(Map<RealizationTarget, Place> fixing,
                                           SearchRegion within) {
        return declarationsSaid(fixing, within) != Said.REFUSED;
    }

    /**
     * What the declarations said of a whole assignment.
     *
     * <p>{@link #NOT_REFUSED_AND_SETTLED} is more than not being refused. A region nothing showed
     * empty may be one the readings stopped short of, and then a region it refines can have been
     * shown empty where this was not ({@link SearchRegion#emptinessIsSettled}). Only a settled one
     * lets a reader skip asking the regions on the way to it.
     */
    private enum Said {
        REFUSED,
        NOT_REFUSED,
        NOT_REFUSED_AND_SETTLED
    }

    private Said declarationsSaid(Map<RealizationTarget, Place> fixing, SearchRegion within) {
        Map<NumericTerm, Place> standing = new LinkedHashMap<>();
        // A count is no number the region holds a range of; the numbers fixed beside it are.
        fixing.forEach((target, at) -> {
            if (target instanceof RealizationTarget.OfANumber number) {
                standing.put(number.term(), at);
            }
        });
        if (standing.isEmpty()) {
            return Said.NOT_REFUSED;
        }
        SearchRegion whole = within.given(standing);
        if (whole.emptiness().isPresent()) {
            return Said.REFUSED;
        }
        return whole.emptinessIsSettled() ? Said.NOT_REFUSED_AND_SETTLED : Said.NOT_REFUSED;
    }
}
