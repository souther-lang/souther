package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.DeclaredBounds;
import souther.compiler.check.ElementsApart;
import souther.compiler.diag.msg.SearchMessage;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeOps;
import souther.compiler.check.TypeView;
import souther.compiler.inputs.ElementProjection;
import souther.compiler.inputs.ElementValue;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermOrders;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Spelling;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Text;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.Towards;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.numeric.UsualPlace;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.WhichValue;
import souther.compiler.types.Type;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SequencedMap;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Containers with so many of their elements meeting each of some statements.
 *
 * <p>What a count asks of a row is elements, and whether an element meets a statement turns on the
 * element's own number and on whatever else the statement reads. The numbers beside an element are
 * fixed before this is asked, as numbers of the row; this chooses elements against them.
 *
 * <p><b>Elements by what they answer.</b> Where each relation over the element turns over is worked
 * out once ({@link AStatementAtARow#turnsAt}). Between two of those places, and at each of them,
 * every relation reads any value the same way, so a value from each is every way an element can
 * answer them. Each value is read for every statement on the container at once, the way a row's
 * element is read, and the values are grouped by what they answer: one group for each way of
 * answering all the statements together. A value a statement could not be read at is neither
 * counted for it nor against it. It goes in no group, and what kept it out is said.
 *
 * <p><b>Then how many of each.</b> A container of so many elements is so many from each group, and
 * it meets every count where the elements of the groups that meet each statement are as many as
 * that count asks. The sizes are walked from none up, and each way of sharing a size out among the
 * groups that meets every count is a container.
 *
 * <p>A list holds one value as often as it likes. A set holds each value once, so a group is drawn
 * on for as many different values as it is asked for, and where it has too few that sharing builds
 * nothing. Which is no proof that no container meets the counts: the values of a group are the
 * ones this named, and a run holds others.
 *
 * <p>Every container is read again as a whole before it is offered. What the groups promise is what
 * each value answered alone, and reading the container is what a row's reading does.
 */
final class CardinalityComposer {

    private static final int MOST_ELEMENTS =
            CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    private static final int MOST_OFFERED =
            CompositionBudget.CONTAINERS_A_COUNT_IS_OFFERED.maximum();

    private static final int MOST_SHARES =
            CompositionBudget.SHARES_A_COUNT_IS_TRIED_AT.maximum();

    private static final int MOST_COUNTS_OF_KEYS =
            CompositionBudget.COUNTS_OF_KEYS_TRIED.maximum();

    /** Every count of elements: what is asked of a thing the values are grouped by and no count
     *  of which is asked. */
    private static final LevelRegion ANY_COUNT = LevelRegion.of(new LevelInterval(
            Bound.at(new Level.OfTheQuantity(ExactRatio.ZERO), true), null));

    /**
     * Containers of {@code sourceType}, written at {@code container}, meeting every one of
     * {@code counts} at the set {@code demands} asks it for, with some element standing in the set
     * asked of each of {@code standingAt}, coming to one of the numbers asked of each of
     * {@code totals}, and holding as many elements as {@code manyItHolds} is asked for where it is
     * not null.
     *
     * @param together   statements the elements are to meet together, each one of several ways the
     *                   elements may take — which every container composed here meets
     * @param related    what the counts and how many the container holds are held to, each
     *                   relation over counts among {@code counts} — which every container composed
     *                   here meets
     * @param standingAt the element itself, each asked to stand in a set: a value the row places at
     *                   an element, which some element of the container is
     * @param totals     what the container is asked to come to, each with the numbers tried for it
     * @param measuring  the orders the input's numbers are counted on, which a number inside an
     *                   element chosen among its values is read at
     * @param within     the region with every number of the row a count's statement reads beside
     *                   an element standing at one value
     */
    static TermRealizations.Realization compose(Type sourceType, ElementRules ofElements,
                                                TermPath container,
                                                List<RealizationTarget.ACount> counts,
                                                List<RealizationTarget.ElementsMeetingTogether>
                                                        together,
                                                List<AggregateRelation> related,
                                                SequencedMap<RealizationTarget, AskedAt> demands,
                                                RealizationTarget.OfANumber manyItHolds,
                                                List<RealizationTarget.OfANumber> standingAt,
                                                List<ContainerAsAWhole.ATotal> totals,
                                                Quantities measuring, SearchRegion within,
                                                RuleReadingContext reading) {
        RuleReadingSource ruleSource = reading.source();
        List<Asked> asked = new ArrayList<>();
        // Each count as the counts it is asked for, and not as the one a row was named at: the
        // item and every condition on the way that ask for it leave a region, and which count of
        // it the container holds is chosen here.
        for (RealizationTarget.ACount each : counts) {
            AskedAt at = demands.get(each);
            if (at == null) {
                return none(new SearchMessage.NothingSaysHowManyElementsMeet(
                        String.valueOf(container), String.valueOf(each)));
            }
            asked.add(new Asked.SoManyMeeting(each.count().perElement(), at.about().values(),
                    each.count().differentAt(), each.count().across()));
        }
        // Where a count is of the different values the elements meeting a statement hold, every
        // element is chosen apart from the others at that place: then each counts once, and the
        // sharings, which count elements, count the values.
        Quantity.TheValue apartAt = null;
        for (RealizationTarget.ACount each : counts) {
            Quantity.TheValue at = each.count().differentAt().orElse(null);
            if (at != null && apartAt != null && !apartAt.equals(at)) {
                return notChosen(new SearchMessage.TheValuesAreCountedAtTwoPlaces(
                        String.valueOf(container), String.valueOf(apartAt), String.valueOf(at)));
            }
            apartAt = at != null ? at : apartAt;
        }
        List<Joint> joints = new ArrayList<>();
        for (AggregateRelation each : related) {
            Joint joint = Joint.of(each, counts);
            if (joint == null) {
                return none(new SearchMessage.NothingSaysHowManyElementsMeetEachOf(
                        String.valueOf(container), String.valueOf(each.counted())));
            }
            joints.add(joint);
        }
        NumericSet size = null;
        if (manyItHolds != null) {
            AskedAt holds = demands.get(manyItHolds);
            if (holds == null || holds.walking() == null) {
                return none(new SearchMessage.NothingSaysHowManyElementsItHolds(
                        String.valueOf(container)));
            }
            size = holds.walking();
        }
        Optional<TermPath> across = counts.isEmpty() ? Optional.empty()
                : counts.getFirst().count().across();
        if (counts.stream().anyMatch(each -> !each.count().across().equals(across))) {
            return notChosen(new SearchMessage.CountedInOneAndAcrossAll(String.valueOf(container)));
        }
        if (across.isPresent()) {
            if (!joints.isEmpty()) {
                return notChosen(new SearchMessage.CountedAcrossAndHowManyOneHoldsIsAskedOfOne(
                        String.valueOf(container)));
            }
            if (!totals.isEmpty()) {
                return notChosen(new SearchMessage.CountedAcrossTheContainersHoldingThem(
                        String.valueOf(container)));
            }
            return composeAcross(asked, standingAt, demands, container, across.get(), size,
                    together, sourceType, ofElements, apartAt, measuring, within, reading);
        }
        TypeView view = ruleSource.viewOf(sourceType);
        if (!(view.shape() instanceof Shape.Sequence holding)
                || !container.element().outermostContainer().equals(container)) {
            return notChosen(new SearchMessage.NoListOrSetWrittenWhereItStands(
                    String.valueOf(container)));
        }
        // A statement the elements meet together is one their values meet, which is what they are
        // chosen among their values for.
        List<AStatementAtARow> stated = new ArrayList<>();
        for (RealizationTarget.ElementsMeetingTogether each : together) {
            stated.add(AStatementAtARow.of(each.stated(), each.behavior(), measuring));
        }
        ElementsSideBySide stand = new ElementsSideBySide(holding.element(),
                ElementsApart.at(view, ofElements.keptApart(), reading), reading);
        if (!stated.isEmpty()) {
            return amongItsValues(asked, stated, joints, standingAt, totals, demands, container,
                    size, sourceType, view, holding, ofElements, apartAt, measuring, within,
                    reading, stand, new Standing.WhereItIsWritten(sourceType, stand, reading));
        }
        // What another container is made to hold for the elements chooses none of their values,
        // so none are chosen apart that way.
        if (standingAt.isEmpty() && totals.isEmpty() && apartAt == null && !counts.isEmpty()
                && counts.stream().allMatch(each -> ACountHandedOn.of(each.count()).isPresent())) {
            List<ACountHandedOn> handed = new ArrayList<>();
            List<OptionalInt> meeting = new ArrayList<>();
            for (RealizationTarget.ACount each : counts) {
                handed.add(ACountHandedOn.of(each.count()).orElseThrow());
                meeting.add(ACountHandedOn.counted(demands.get(each)));
            }
            return handingOn(asked, handed, meeting, joints, size, view, ofElements.keptApart(),
                    reading);
        }
        // Every element is chosen among the values it is read at whole, whether it is one number
        // or several, whether or not the different values of a place are counted, and whether or
        // not what it answers reads the container as a whole.
        return amongItsValues(asked, List.of(), joints, standingAt, totals, demands, container,
                size, sourceType, view, holding, ofElements, apartAt, measuring, within, reading,
                stand, new Standing.WhereItIsWritten(sourceType, stand, reading));
    }

    /**
     * Containers inside the elements of the container at {@code across}, every element of all of
     * them together meeting the counts asked of their different values.
     *
     * <p>How many elements of each kind there are is worked out as for one container of them
     * ({@link #amongItsValues}), which is every element there is, read as held by the one element
     * of the outer container ({@link ElementValues#asTheOneElementOf}): how many different values
     * the elements meeting a statement hold, and what the elements under one value come to, are
     * the same however they are shared out over the containers, so long as what each is asked
     * reads nothing of the element holding its container — which that one element, holding
     * nothing but the container, does not walk to. Which elements of those kinds they are is
     * chosen with the containers they stand in
     * ({@link NestedContainersAddingUp.Written#holding}).
     *
     * <p>Not where something is asked of how many elements one of the containers holds, nor of a
     * statement its elements meet together: either is a question about one container, and the
     * elements are chosen for all of them.
     */
    private static TermRealizations.Realization composeAcross(
            List<Asked> asked, List<RealizationTarget.OfANumber> standingAt,
            SequencedMap<RealizationTarget, AskedAt> demands, TermPath container, TermPath across,
            NumericSet size, List<RealizationTarget.ElementsMeetingTogether> together,
            Type sourceType, ElementRules ofElements, Quantity.TheValue apartAt,
            Quantities measuring, SearchRegion within, RuleReadingContext reading) {
        if (size != null || !together.isEmpty()) {
            return notChosen(new SearchMessage.AskedOfOneOfTheContainers(String.valueOf(container)));
        }
        for (Asked each : asked) {
            if (each instanceof Asked.SoManyMeeting(AStatementAtARow perElement, _, _, _)
                    && !perElement.answersHoweverTheElementsAreSharedOut(container, across)) {
                return notChosen(new SearchMessage.WhatAnElementAnswersReadsAContainerHoldingIt(
                        String.valueOf(container)));
            }
        }
        for (RealizationTarget.OfANumber each : standingAt) {
            if (AStatementAtARow.readsAroundTheElement(each.term(), container, across)) {
                return notChosen(new SearchMessage.ReadOffAContainerHoldingAnElement(
                        String.valueOf(each.term()), String.valueOf(container)));
            }
        }
        RuleReadingSource ruleSource = reading.source();
        NestedContainersAddingUp.Inside inner =
                NestedContainersAddingUp.ofTheContainerAt(sourceType, container, reading);
        if (inner == null || !across.equals(container.element().outermostContainer())) {
            return notChosen(new SearchMessage.NoListOrSetInsideTheElements(
                    String.valueOf(container)));
        }
        TypeView view = ruleSource.viewOf(inner.type());
        if (!(view.shape() instanceof Shape.Sequence holding)) {
            return notChosen(new SearchMessage.NoListOrSet(String.valueOf(container)));
        }
        return amongItsValues(asked, List.of(), List.of(), standingAt, List.of(), demands,
                container, null, inner.type(), view, holding,
                new ElementRules(inner.keptApart(), ofElements.byPlace()), apartAt, measuring,
                within, reading, new ElementsSideBySide(holding.element(),
                        ElementsApart.at(view, inner.keptApart(), reading), reading),
                new Standing.AcrossTheElementsOf(across,
                        new NestedContainersAddingUp(container.element()).writtenIn(sourceType,
                                ofElements.keptApart(), within, reading)));
    }

    /**
     * Where the elements chosen for a container stand in the input: the row a container of them
     * is read as, and the rows written holding them.
     */
    sealed interface Standing {

        /** Whether the elements are those of one container, and not of several put end to end:
         *  what one may hold, and hold beside what, is nothing of several. */
        boolean ofOneContainer();

        /** The most elements there is room for where they stand, as far as that is not what the
         *  region leaves the container itself. */
        long most();

        /** Whether which of several elements alike to what is asked of them is written is anything
         *  to the rules of where they stand. */
        boolean tellsElementsApart();

        /** {@code holding}, a row holding a container of the elements chosen, as it is read. */
        BorderQuantity.Observation read(BorderQuantity.Observation holding);

        /**
         * At most {@code room} rows holding {@code many} elements chosen from {@code among} that
         * meet {@code meets}, with what writing them met — or null where there is none to write.
         *
         * @param tries what choosing them is held to, and says it ran out of
         */
        TermRealizations.Realization written(List<ElementsSideBySide.InOneOf> among, int many,
                                             int room, Tries tries,
                                             Predicate<List<ObservedValue>> meets);

        /** The container where it stands, of {@code type}. */
        record WhereItIsWritten(Type type, ElementsSideBySide stand, RuleReadingContext reading)
                implements Standing {

            @Override
            public boolean ofOneContainer() {
                return true;
            }

            @Override
            public long most() {
                return Long.MAX_VALUE;
            }

            @Override
            public boolean tellsElementsApart() {
                return !stand.anyMayRepeat();
            }

            @Override
            public BorderQuantity.Observation read(BorderQuantity.Observation holding) {
                return holding;
            }

            @Override
            public TermRealizations.Realization written(
                    List<ElementsSideBySide.InOneOf> among, int many, int room, Tries tries,
                    Predicate<List<ObservedValue>> meets) {
                ElementsSideBySide.Placed placed = stand.placed(List.of(many), among, null, tries,
                        each -> meets.test(each.elements()));
                if (placed == null) {
                    return null;
                }
                RuleReadingSource source = reading.source();
                TypeView container = source.viewOf(type);
                FixtureTemplate one = ElementsSideBySide.written(placed.elements(), container,
                        reading);
                return one == null ? null : new TermRealizations.Realization.Built(List.of(one),
                        CompositionShortfall.NONE);
            }
        }

        /**
         * The containers {@code in} inside the elements of the one at {@code across}, all of
         * them put end to end: read as the one element of it holding them
         * all, and written shared out over them ({@link #composeAcross}).
         */
        record AcrossTheElementsOf(TermPath across, NestedContainersAddingUp.Written in)
                implements Standing {

            @Override
            public boolean ofOneContainer() {
                return false;
            }

            @Override
            public long most() {
                return in.most();
            }

            @Override
            public boolean tellsElementsApart() {
                return in.tellsElementsApart();
            }

            @Override
            public BorderQuantity.Observation read(BorderQuantity.Observation holding) {
                return ElementValues.asTheOneElementOf(across, holding);
            }

            @Override
            public TermRealizations.Realization written(
                    List<ElementsSideBySide.InOneOf> among, int many, int room, Tries tries,
                    Predicate<List<ObservedValue>> meets) {
                return in.holding(among, many, room, tries, meets);
            }
        }
    }

    /**
     * Containers counted only for statements that hold of other containers, with as many elements
     * meeting each as {@code meeting} says, and at every size that leaves room for them.
     *
     * <p>Which elements meet a statement is nothing the elements themselves turn on: each meets it
     * by what another container is made to hold for it, and that container is handed what makes the
     * first so many meet it and the rest not ({@link ACountHandedOn}). So a container of each size
     * from the most counted up is offered, holding whatever the element's own rules admit — no two
     * equal where some are counted and others not — and what it comes to beside is said as written
     * some of: which elements a row could hold instead is not walked here, so composing nothing is
     * no answer about the model.
     *
     * @param handed  what each count hands on, in the order of {@code asked}
     * @param meeting how many elements meet each count's statement, in the order of {@code asked}:
     *                what {@link ACountHandedOn#counted} says of the number each is asked at, and
     *                nothing where it says nothing
     * @param keptApart what the rules of the value holding the container keep its elements apart
     *                  at, which every container offered here keeps as well
     */
    private static TermRealizations.Realization handingOn(List<Asked> asked,
                                                          List<ACountHandedOn> handed,
                                                          List<OptionalInt> meeting,
                                                          List<Joint> joints,
                                                          NumericSet size, TypeView view,
                                                          List<List<String>> keptApart,
                                                          RuleReadingContext reading) {
        List<FixtureTemplate> built = new ArrayList<>();
        Set<CompositionBudget> refused = EnumSet.noneOf(CompositionBudget.class);
        CompositionShortfall met = CompositionShortfall.NONE;
        int least = 0;
        for (int i = 0; i < meeting.size(); i++) {
            // No count up to the most elements a container for one is composed with: the figure
            // stopped it, and is said.
            if (meeting.get(i).isEmpty()) {
                return new TermRealizations.Realization.Stopped(CompositionShortfall.of(
                        Set.of(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH),
                        Set.of(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT), Set.of()));
            }
            if (!(asked.get(i) instanceof Asked.SoManyMeeting count)
                    || !count.asMany(meeting.get(i).getAsInt())) {
                return new TermRealizations.Realization.Unexhausted(CompositionShortfall.of(
                        Set.of(), Set.of(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT),
                        Set.of()), new SearchMessage.NoCountWalkedIsOneAContainerMeets());
            }
            least = Math.max(least, meeting.get(i).getAsInt());
        }
        DeclaredBounds.CountRange declared = DeclaredBounds.countsHeld(view, reading, null);
        CountsLookedFor sizes = CountsLookedFor.of(size)
                .between(Math.max(least, declared.least()), declared.most());
        if (sizes.someAreLarger()) {
            refused.add(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH);
        }
        offering:
        for (int elements : sizes.walked()) {
            // Of the elements this many that meet each statement and this many in all, the
            // relations among the counts hold.
            int[] atThisSize = new int[meeting.size()];
            for (int i = 0; i < atThisSize.length; i++) {
                atThisSize[i] = meeting.get(i).getAsInt();
            }
            if (!Joint.allHold(joints, elements, atThisSize)) {
                continue;
            }
            // Where some of the elements meet a statement and the rest do not, the other container
            // holds the value of each that does and none equal to that of each that does not, so
            // no two of them may be equal: a container of that many apart is what is asked for.
            // Elsewhere any container of that size is.
            // Apart at what each such statement's other container is asked about, which is what
            // tells the elements on its two sides apart.
            List<List<String>> splitAt = new ArrayList<>();
            boolean cannotSplit = false;
            for (int i = 0; i < meeting.size(); i++) {
                int counted = meeting.get(i).getAsInt();
                if (counted > 0 && counted < elements) {
                    List<String> fields = handed.get(i).fieldsToTheValue();
                    cannotSplit |= fields == null;
                    if (fields != null && !splitAt.contains(fields)) {
                        splitAt.add(fields);
                    }
                }
            }
            List<FixtureTemplate> ofThatSize = new ArrayList<>();
            if (cannotSplit) {
                continue;
            }
            // What building them met is carried on as what the offer was short of: a container
            // of that many whose elements' values were cut at a figure is one this did not build.
            Proposals made = !splitAt.isEmpty()
                    ? Witnesses.apart(view, elements, splitAt, keptApart, reading)
                    : Witnesses.ofSize(view, elements, keptApart, reading, Set.of());
            ofThatSize.addAll(made.values());
            met = met.and(made.met());
            for (FixtureTemplate bare : ofThatSize) {
                FixtureTemplate one = WornNames.under(view.wrappers(), bare, reading.source());
                if (one == null) {
                    continue;
                }
                // One more to offer than the figure lets through: what stopped it is said.
                if (built.size() == MOST_OFFERED) {
                    refused.add(CompositionBudget.CONTAINERS_A_COUNT_IS_OFFERED);
                    break offering;
                }
                built.add(one);
            }
        }
        CompositionShortfall rest = CompositionShortfall.of(refused,
                Set.of(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT), Set.of()).and(met);
        if (!built.isEmpty()) {
            return new TermRealizations.Realization.Built(built, rest);
        }
        if (!rest.figures().isEmpty()) {
            return new TermRealizations.Realization.Stopped(rest);
        }
        return new TermRealizations.Realization.Unexhausted(rest,
                new SearchMessage.NoSizeHasRoomForTheCount());
    }

    /**
     * Containers meeting every count {@code asked}, with elements chosen among the values an
     * element is read at whole ({@link ValuesOfAnElement}): every value of each part that has only
     * so many, and at each number the values the statements part its run at.
     *
     * <p>Each value is read whole, the way a row holding a container of it alone is read, for every
     * statement at once; the values are grouped by what they answer and shared out among the counts
     * as numbers are ({@link Sharing}); and each container is read again whole before it is offered.
     * Read the way a row is, a value answers here what it answers in a row — so elements meeting
     * the statements different ways, which no element written alike does, are a container this
     * offers.
     *
     * <p>Where some part of the element is one nothing here chooses values of, or the counts ask
     * something beside the elements' statements, the container is no container chosen this way
     * and is said to be that.
     *
     * <p><b>And statements the elements meet together, one of several ways.</b> What such a
     * statement says of each element — what some element meets, how many meet something — is one
     * more thing each value answers and the values are grouped by, with no count of it asked. A
     * sharing is turned away as soon as how many elements of it may meet each of those leaves the
     * statement no way of holding ({@link AStatementAtARow#counting}), so which of its ways the
     * container takes is the sharing's and none is taken first; and a container is offered only
     * where the statement holds of it, read with some element of it standing where the row reads
     * one.
     *
     * @param counted    what the counts ask, one for each
     * @param together   statements the elements meet together, each about {@code container} alone
     * @param joints     what the counts and how many the container holds are held to
     * @param standingAt numbers inside an element, each asked to stand in a set: a value the row
     *                   places there, which some element of the container holds
     * @param totals     what the row asks the container to come to, beside the counts
     *                   ({@link ContainerAsAWhole})
     * @param holding    what the container is, a list or a set
     * @param inAContainer which elements one container of them may hold beside which
     * @param standing   where the elements chosen stand in the input: how a container of them is
     *                   read, and the rows written holding them
     */
    private static TermRealizations.Realization amongItsValues(List<Asked> counted,
                                                               List<AStatementAtARow> together,
                                                               List<Joint> joints,
                                                               List<RealizationTarget.OfANumber>
                                                                       standingAt,
                                                               List<ContainerAsAWhole.ATotal>
                                                                       totals,
                                                               SequencedMap<RealizationTarget,
                                                                       AskedAt> demands,
                                                               TermPath container,
                                                               NumericSet size, Type sourceType,
                                                               TypeView view,
                                                               Shape.Sequence holding,
                                                               ElementRules ofElements,
                                                               Quantity.TheValue apartAt,
                                                               Quantities measuring,
                                                               SearchRegion within,
                                                               RuleReadingContext reading,
                                                               ElementsSideBySide inAContainer,
                                                               Standing standing) {
        List<Asked> asked = new ArrayList<>(counted);
        for (RealizationTarget.OfANumber each : standingAt) {
            AskedAt at = demands.get(each);
            TermOrders orders = measuring.ordersOf(each.term());
            Carrier on = orders == null ? null : orders.observed();
            // Only a set of runs: the elements are chosen where standing in the set turns over, and
            // a set of progressions turns at every number it steps over, which no list holds.
            if (at == null || !(at.walking() instanceof NumericSet.OfRuns runs) || on == null) {
                return none(new SearchMessage.NothingSaysWhereItStandsInsideAnElement(
                        String.valueOf(each.term()), String.valueOf(container)));
            }
            asked.add(new Asked.SomeElementAt(each.term().subjectPath(), runs, on));
        }
        // What each statement of the elements together says of one element, once however many of
        // them say it, with no count of it asked: where in what is asked each is.
        List<Together> statements = new ArrayList<>();
        Map<Spelling, Integer> saidOfAnElement = new LinkedHashMap<>();
        for (AStatementAtARow each : together) {
            Map<Spelling, Integer> at = new LinkedHashMap<>();
            each.ofEachElementOf(container).forEach((key, perElement) -> {
                Integer index = saidOfAnElement.get(key);
                if (index == null) {
                    index = asked.size();
                    asked.add(new Asked.SoManyMeeting(perElement, ANY_COUNT, Optional.empty(),
                            Optional.empty()));
                    saidOfAnElement.put(key, index);
                }
                at.put(key, index);
            });
            statements.add(new Together(each.counting(container, at, MOST_ELEMENTS)));
        }
        // What an element read whole answers of each, which is what the element is chosen by.
        List<Function<BorderQuantity.Observation, AStatementAtARow.Answer>> ofAnElement =
                new ArrayList<>();
        for (Asked each : asked) {
            ofAnElement.add(switch (each) {
                case Asked.SoManyMeeting many -> many.perElement()::at;
                case Asked.SomeElementAt some -> some::ofAnElement;
            });
        }
        // Elements a container's rules keep apart are chosen among more than one value of each
        // part. Of several containers put end to end, two that are kept apart in each may be
        // alike in two of them, so there what is drawn is held to no such rule as a whole, and is
        // in each of the containers.
        ElementsSideBySide stand = standing.ofOneContainer() ? inAContainer
                : new ElementsSideBySide(holding.element(), List.of(), reading);
        boolean once = !stand.anyMayRepeat();
        Tries draws = new Tries(MOST_SHARES);
        Set<CompositionCapacity> unheld = new LinkedHashSet<>();
        Set<CompositionRepertoire> unnamed = EnumSet.noneOf(CompositionRepertoire.class);
        Set<CompositionBudget> refused = EnumSet.noneOf(CompositionBudget.class);
        List<FixtureTemplate> built = new ArrayList<>();
        Set<ReadingGap> unread = new LinkedHashSet<>();
        // The numbers the statements read beside an element, each at the one value the row was
        // fixed at, which the row an element is read in holds too ({@link #withNumbersBeside}).
        Map<NumericTerm, Place> outside = settledOutside(asked, container, within);
        // The numbers of the container as a whole the row asks or the statements read, each fixed
        // at one number before an element is chosen: what an element answers reads them.
        ContainerAsAWhole whole = ContainerAsAWhole.of(container, view,
                standing.ofOneContainer(), asked, totals, outside, size, measuring, within, reading);
        if (whole == null) {
            return notChosen(new SearchMessage.ATotalOfAPlaceWhoseNumbersAreNotWhole(
                    String.valueOf(container)));
        }
        // The container of none needs no element and no choice of those numbers — what it comes
        // to is read off it — so it is looked at first and apart from both, and offered where the
        // row and the region leave it, as every container is ({@link ContainerAsAWhole#ofNone}).
        ContainerAsAWhole.Fixed ofNone = whole.ofNone();
        if (CountsLookedFor.of(size).holds(0) && ofNone != null
                && ofNone.holding(within, 0).admits(List.of(), List.of(), stand)) {
            BorderQuantity.Observation none = standing.read(withNumbersBeside(
                    ElementValues.holding(container, reading, sourceType, List.of()), outside));
            written(List.of(), 0, draws,
                    _ -> meetsWhatIsAsked(none, asked, container, false, together),
                    standing, built, refused, unnamed, unheld);
        }
        TermRealizations.Together choices = whole.isEmpty()
                ? new TermRealizations.Together(List.of(List.of()), CompositionShortfall.NONE)
                : whole.choices();
        // Whether any choice of the numbers of the whole left an element a value: where none did,
        // the choices not tried are no more than the ones tried, and what stopped them is nothing.
        boolean anElementCanBe = false;
        // Which numbers of an element are moved is which are added up, whatever they are to come
        // to, and so is what can be asked of it before they are.
        Set<TermPath> placesMoved = whole.placesMoved();
        boolean moved = !placesMoved.isEmpty();
        ElementRules beforeMoved = ofElements.before(placesMoved);
        for (List<Place> chosen : choices.each()) {
            ContainerAsAWhole.Fixed fixed = whole.at(chosen);
            Map<NumericTerm, Place> beside = fixed.beside(outside);
            // Where inside an element the numbers are that values are listed at, which is where
            // an element is asked of the region at ({@link ContainerAsAWhole.Sized#admits}).
            Set<TermPath> listedAt = new LinkedHashSet<>();
            // Where the different values at a place are counted, the values that place is chosen
            // at are as many as a container has elements, and the elements are listed holding one
            // of them there at a time: which value a group is under is apart from what it holds
            // ({@link UnderEachValue}), and listed against every value of the other parts, those
            // values would fill the listing in place of the others'.
            NumbersListed numbers = (at, part, kind, each) -> {
                listedAt.add(at);
                return numbersAt(at, kind, asked, ofElements, apartAt, measuring, within, beside,
                        each, unheld, unnamed, refused, reading.today(), part, reading);
            };
            ListedByValue byValue = listedByValue(container, holding.element(), reading,
                    beforeMoved, apartAt,
                    turnsOn(asked, totals, apartAt),
                    standing.tellsElementsApart() ? MOST_ELEMENTS : 1,
                    numbers);
            List<TermPath> parts = List.copyOf(listedAt);
            if (byValue == null || (apartAt != null && byValue.values() == 0)) {
                if (whole.isEmpty() && built.isEmpty()) {
                    return byValue == null
                            ? notChosen(new SearchMessage.APartNeitherOneOfSoManyNorNumbers(
                                    String.valueOf(container)))
                            : notChosen(new SearchMessage.TheDifferentValuesAreCounted(
                                    String.valueOf(apartAt), String.valueOf(container)));
                }
                unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
                continue;
            }
            ElementValues ofTheElement = byValue.first();
            ValuesOfAnElement.Listed listed = ofTheElement.listed();
            if (!listed.all()) {
                refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG);
            }
            boolean someListed = byValue.listsSome();
            anElementCanBe |= someListed;
            Function<List<ObservedValue>, BorderQuantity.Observation> holdingThem =
                    values -> standing.read(withNumbersBeside(
                            ofTheElement.holding(sourceType, values), outside));
            // What a group of elements answers is read with the numbers of the whole standing
            // where they are fixed ({@link ContainerAsAWhole.Fixed#beside}): what it answers in
            // any container coming to them, and not what the group alone comes to.
            Function<List<ObservedValue>, BorderQuantity.Observation> readingOf =
                    group -> standing.read(withNumbersBeside(
                            ofTheElement.holding(sourceType, group), beside));
            // Where an element is moved, it is to one its rules take that answers as it did: the
            // runs say so of what turns over at a number, and nothing but the element of what does
            // not, as what a remainder is.
            Map<ObservedValue, List<AStatementAtARow.Answer>> answers = new HashMap<>();
            Function<ObservedValue, List<AStatementAtARow.Answer>> answering = each ->
                    answers.computeIfAbsent(each, one -> {
                        BorderQuantity.Observation row = readingOf.apply(List.of(one));
                        return ofAnElement.stream().map(asks -> asks.apply(row)).toList();
                    });
            Predicate<ObservedValue> rulesTake = each ->
                    !ofElements.refuseAnyOf(container.element(), ofTheElement.alone(each));
            // Where the different values at a place are counted, what is shared out is the
            // elements holding one value there together, each group with a value of its own: how
            // many values a count has is how many such groups it has, whatever each holds.
            // Elsewhere, each element on its own.
            Groups<?> groups;
            IntUnaryOperator capacity;
            Function<int[], List<ElementsSideBySide.InOneOf>> drawing;
            if (apartAt == null) {
                Groups<ObservedValue> every = Groups.none();
                for (ObservedValue value : listed.values()) {
                    BorderQuantity.Observation row = readingOf.apply(List.of(value));
                    every.add(value, i -> ofAnElement.get(i).apply(row), asked.size());
                }
                Groups<ObservedValue> kept = every.keptBy(asked);
                groups = kept;
                capacity = g -> once ? kept.values().get(g).size() : Integer.MAX_VALUE;
                drawing = share -> List.of(ElementsSideBySide.InOneOf.each(kept.drawn(share)));
            } else {
                UnderEachValue under = UnderEachValue.of(byValue, readingOf, container, apartAt,
                        asked, once, refused);
                groups = under.groups();
                capacity = under::capacity;
                drawing = share -> under.drawn(eachAsOften(share).stream().map(List::of).toList(),
                        standing.tellsElementsApart(), moved);
            }
            unread.addAll(groups.unread());
            Sharing sharing = new Sharing(groups, asked, statements, joints, capacity,
                    new Tries(MOST_SHARES));
            boolean stopped = false;
            // From one: the container of none was looked at before any choice.
            CountsLookedFor sizes = CountsLookedFor.of(size).between(1, standing.most());
            for (int elements : sizes.walked()) {
                // Nor where the totals fixed ask two things of one place for so many elements, or
                // the region leaves so many nothing coming to them: no elements meet both, which
                // is said before any is drawn.
                if ((fixed.many() != null && elements != fixed.many())
                        || !fixed.comesTogetherIn(elements)) {
                    continue;
                }
                ContainerAsAWhole.Sized sized = fixed.holding(within, elements);
                if (!sized.leavesSomething()) {
                    continue;
                }
                boolean walkedThem = sharing.each(elements, share -> {
                    // At or past it: one choice of the elements may be written as several rows.
                    if (built.size() >= MOST_OFFERED) {
                        return false;
                    }
                    List<ElementsSideBySide.InOneOf> among = drawing.apply(share);
                    if (among == null) {
                        return true;
                    }
                    boolean heldTogether = sharing.holdsTogether();
                    Predicate<List<ObservedValue>> meets = values -> meetsWhatIsAsked(
                            holdingThem.apply(values), asked, container, heldTogether, together);
                    Tries tries = draws;
                    // A total is asked of one container, so its elements are drawn first and
                    // moved to come to every total fixed, in the groups they were drawn in.
                    if (moved) {
                        ElementsSideBySide.Placed placed =
                                inAContainer.placed(List.of(elements), among, null, draws, _ -> true);
                        List<ObservedValue> values = placed == null ? null
                                : sized.spread(ContainerAsAWhole.Drawn.of(placed, among, apartAt,
                                                each -> valueAt(ofTheElement.alone(each), apartAt),
                                                rulesTake, answering),
                                        place -> turnsOf(place, asked, beside), parts, stand,
                                        met -> note(met, refused, unnamed, unheld));
                        if (values == null) {
                            return true;
                        }
                        among = List.of(ElementsSideBySide.InOneOf.these(values));
                        tries = new Tries(1);
                    }
                    written(among, elements, tries,
                            values -> sized.admits(values, parts, stand) && meets.test(values),
                            standing, built, refused, unnamed, unheld);
                    return true;
                });
                if (!walkedThem) {
                    refused.add(sharing.spent() ? CompositionBudget.SHARES_A_COUNT_IS_TRIED_AT
                            : CompositionBudget.CONTAINERS_A_COUNT_IS_OFFERED);
                    stopped = true;
                    break;
                }
            }
            if (stopped) {
                break;
            }
            // A size past those leaves something untried only where an element can be at all.
            if (someListed && fixed.many() == null && sizes.someAreLarger()) {
                refused.add(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH);
            }
        }
        if (!unread.isEmpty()) {
            unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
        }
        if (draws.cutShort()) {
            refused.add(CompositionBudget.SHARES_A_COUNT_IS_TRIED_AT);
        }
        // Where no choice was tried at all, nothing was learned of an element, and every choice
        // not tried is left as the walk of them left it.
        if (anElementCanBe || choices.each().isEmpty()) {
            note(choices.rest(), refused, unnamed, unheld);
        }
        CompositionShortfall rest = CompositionShortfall.of(refused, unnamed, unheld);
        if (!built.isEmpty()) {
            return new TermRealizations.Realization.Built(built, rest);
        }
        if (!rest.figures().isEmpty()) {
            return new TermRealizations.Realization.Stopped(rest);
        }
        if (!rest.nothing()) {
            return new TermRealizations.Realization.Unexhausted(rest,
                    new SearchMessage.AnElementAStatementCouldNotBeReadAt(String.valueOf(unread)));
        }
        // No element can be at all, so the container of none is the one container there is, and
        // what an element would have turned on is nothing to choose by.
        if (!anElementCanBe) {
            return none(new SearchMessage.NoElementIsLeftAValue(String.valueOf(container)));
        }
        SearchMessage alone = chosenAlone(asked, container, apartAt);
        return alone != null ? notChosen(alone)
                : none(new SearchMessage.NoContainerMeetsEveryCount(String.valueOf(container)));
    }

    /** Whether a container of elements that are {@code all} read whole meets everything
     *  {@code asked} and every statement of its elements together.
     *
     * @param heldTogether whether the way the elements were shared out already shows the
     *                     statements of the elements together hold, so they are not read again
     */
    private static boolean meetsWhatIsAsked(BorderQuantity.Observation all, List<Asked> asked,
                                            TermPath container, boolean heldTogether,
                                            List<AStatementAtARow> together) {
        for (Asked each : asked) {
            // A count reads the container through the row and not the values handed it.
            if (!(each.over(container, List.of(), all) instanceof AStatementAtARow.Answer.Holds)) {
                return false;
            }
        }
        return heldTogether || heldTogether(together, container, all);
    }

    /**
     * Writes containers of {@code many} elements chosen from {@code among} that meet
     * {@code meets}; what the writing met is kept beside what the composing met.
     */
    private static void written(List<ElementsSideBySide.InOneOf> among, int many, Tries tries,
                                Predicate<List<ObservedValue>> meets, Standing standing,
                                List<FixtureTemplate> built, Set<CompositionBudget> refused,
                                Set<CompositionRepertoire> unnamed,
                                Set<CompositionCapacity> unheld) {
        TermRealizations.Realization rows = standing.written(among, many,
                MOST_OFFERED - built.size(), tries, meets);
        if (rows == null) {
            return;
        }
        if (rows instanceof TermRealizations.Realization.Built made) {
            made.values().forEach(built::add);
        }
        note(rows.shortfall(), refused, unnamed, unheld);
    }

    /** Adds what {@code met} holds to what is kept of each kind. */
    private static void note(CompositionShortfall met, Set<CompositionBudget> refused,
                             Set<CompositionRepertoire> unnamed,
                             Set<CompositionCapacity> unheld) {
        refused.addAll(met.figures());
        unnamed.addAll(met.populations());
        unheld.addAll(met.unheld());
    }

    /**
     * Where what an element answers of {@code asked} turns over at the number standing at
     * {@code place} inside it, with the numbers in {@code beside} standing where they are — or
     * null where some statement's turning could not be worked out.
     */
    private static List<TurningPlace<ExactRatio>> turnsOf(TermPath place, List<Asked> asked,
                                                          Map<NumericTerm, Place> beside) {
        NumericTerm term = new NumericTerm.ValueOf(place);
        List<TurningPlace<ExactRatio>> out = new ArrayList<>();
        for (Asked one : asked) {
            List<TurningPlace<ExactRatio>> where = one.turnsAt(term, beside);
            if (where == null) {
                return null;
            }
            out.addAll(where);
        }
        return out;
    }

    /**
     * Why finding no container of {@code container} for {@code asked} shows none, or null where it
     * does. The elements are chosen by what a row holding a group of them alone answers — the
     * elements under one value at {@code under}, or one element where it is null — and that is
     * what the group comes to in any container only where an element's answer turns on nothing
     * beyond its group and not on the order its elements are handed in
     * ({@link AStatementAtARow.TurnsOn}). Elsewhere a container chosen that way is still read
     * whole before it is offered, so what is offered holds; what is not found is not shown absent.
     */
    private static SearchMessage chosenAlone(List<Asked> asked, TermPath container,
                                      Quantity.TheValue under) {
        AStatementAtARow.TurnsOn turns = AStatementAtARow.TurnsOn.THE_ELEMENT;
        for (Asked each : asked) {
            turns = turns.orMore(each.turnsOnAmong(container, under));
        }
        return switch (turns) {
            case THE_ELEMENT, THOSE_UNDER_ITS_VALUE -> null;
            case THE_ORDER_OF_THOSE_UNDER_ITS_VALUE -> new SearchMessage.TurnsOnWhichIsHandedLast(
                    String.valueOf(container), String.valueOf(under));
            case OTHER_ELEMENTS -> under == null
                    ? new SearchMessage.TurnsOnTheElementsBesideIt(String.valueOf(container))
                    : new SearchMessage.TurnsOnElementsNotHoldingItsValue(
                            String.valueOf(container), String.valueOf(under));
        };
    }

    /**
     * A statement the elements of a container meet together, read as what it comes to from how
     * many of them meet each thing it says of one element — each where it is in what the elements
     * are asked.
     */
    private record Together(AStatementAtARow.Counting counting) {}

    /**
     * What counts of a container's elements and how many it holds are held to
     * ({@link AggregateRelation}), with each count where it stands among what is asked.
     *
     * @param relation what the counts and the size are held to
     * @param at       where each of the relation's counts stands among what is asked, in the order
     *                 of {@link AggregateRelation#counts}
     */
    private record Joint(AggregateRelation relation, List<Integer> at) {

        /** This over {@code counts}, the counts asked of the container, or null where one the
         *  relation weighs is not among them. */
        static Joint of(AggregateRelation relation,
                        List<RealizationTarget.ACount> counts) {
            List<Integer> at = new ArrayList<>();
            for (Quantity.HowMany each : relation.counts().keySet()) {
                int found = -1;
                for (int i = 0; i < counts.size() && found < 0; i++) {
                    CountedElements count = counts.get(i).count();
                    if (count.counted().equals(each)) {
                        found = i;
                    }
                }
                if (found < 0) {
                    return null;
                }
                at.add(found);
            }
            return new Joint(relation, List.copyOf(at));
        }

        /** Whether every one of {@code joints} holds of a container of {@code size} elements of
         *  which {@code meeting} meet each thing asked. */
        static boolean allHold(List<Joint> joints, int size, int[] meeting) {
            for (Joint each : joints) {
                if (!each.holdsAt(size, meeting)) {
                    return false;
                }
            }
            return true;
        }

        /** Whether the relation holds where {@code size} elements are shared out so that
         *  {@code meeting} meet each thing asked. */
        boolean holdsAt(int size, int[] meeting) {
            return relation.holdsAt(size, ofTheRelation(meeting))
                    instanceof ExactAnswer.Held<Boolean>(Boolean holds) && holds;
        }

        private int[] ofTheRelation(int[] meeting) {
            int[] out = new int[at.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = meeting[at.get(i)];
            }
            return out;
        }
    }

    /**
     * Whether every one of {@code together} holds of the container {@code row} holds, read with
     * one element of it standing where a row reads one — the same element for all of them, since
     * what they say of the element a row stands at is said of one element. A container holding
     * none is read as it stands.
     */
    private static boolean heldTogether(List<AStatementAtARow> together, TermPath container,
                                        BorderQuantity.Observation row) {
        if (together.isEmpty()) {
            return true;
        }
        if (!(row.eachElementOf(container) instanceof WalkResult.Reached<
                List<BorderQuantity.Observation>>(var elements))) {
            return false;
        }
        for (BorderQuantity.Observation standing : elements.isEmpty() ? List.of(row) : elements) {
            if (together.stream().allMatch(each ->
                    each.at(standing) instanceof AStatementAtARow.Answer.Holds)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The numbers {@code asked} reads whose turns are turns of {@code term}, a number of an
     * element, where the elements are grouped under the value at {@code apartAt}.
     *
     * @param asItself the number itself, and an end of it gathered under that value, of every
     *                 element: the end of a group is one of its elements' numbers, so it turns
     *                 where an element's does
     * @param addedUp  a total of it gathered under that value, of every element: a group of so
     *                 many elements comes to a total at a place where its elements stand at about
     *                 that place shared among them, through what each element adds of it
     */
    private record TurningWith(List<NumericTerm> asItself, List<AddedOfIt> addedUp) {}

    /**
     * A total gathered under the value, and what an element adds to it of the number it turns
     * with: {@code weight} times the number, and {@code beside} — the form of the element's case,
     * where the case chooses the form.
     */
    private record AddedOfIt(NumericTerm total, ExactRatio weight, ExactRatio beside,
                             boolean fromTheLast) {

        /**
         * Where the number stands for one of {@code shared} elements to add a share of
         * {@code at}, or null where it stands nowhere. A total from the last element put is
         * shared by no element before that one, so it is what one element adds alone.
         */
        ExactRatio standingFor(ExactRatio at, int shared) {
            if (fromTheLast && shared != 1) {
                return null;
            }
            return at.dividedBy(ExactRatio.of(shared)).orNull() instanceof ExactRatio share
                    && share.minus(beside).orNull() instanceof ExactRatio left
                    ? left.dividedBy(weight).orNull() : null;
        }
    }

    private static TurningWith turningWith(NumericTerm term, Quantity.TheValue apartAt,
                                           List<Asked> asked) {
        List<NumericTerm> asItself = new ArrayList<>(List.of(term));
        List<AddedOfIt> addedUp = new ArrayList<>();
        if (apartAt == null) {
            return new TurningWith(asItself, addedUp);
        }
        for (Asked one : asked) {
            if (!(one instanceof Asked.SoManyMeeting(AStatementAtARow perElement, _, _, _))) {
                continue;
            }
            for (NumericTerm number : perElement.numbers()) {
                // Of the elements a statement keeps as well: the shares are where a kept element
                // is chosen, and whether it is kept is what reading the group says.
                if (!(number instanceof NumericTerm.GatheredUnderItsKey gathered)
                        || !apartAt.isWhereFiled(gathered.key(), gathered.elements())) {
                    continue;
                }
                ElementProjection place = ElementProjection.below(gathered.elements(),
                        term.subjectPath());
                // Each form an element's case may add through the place is a way the total comes
                // to a figure, so each is a place to stand at.
                for (ElementValue.Affine adds : place == null ? List.<ElementValue.Affine>of()
                        : addedThrough(gathered.value(), place)) {
                    ExactRatio weight = adds.form().coefs().get(place);
                    switch (gathered.gathering()) {
                        case NumericTerm.GatheredUnderItsKey.Gathering.End _ -> {
                            if (ExactRatio.ONE.equals(weight) && adds.form().constant().isZero()
                                    && !asItself.contains(number)) {
                                asItself.add(number);
                            }
                        }
                        case NumericTerm.GatheredUnderItsKey.Gathering.Total _,
                             NumericTerm.GatheredUnderItsKey.Gathering.SinceAPut _ -> {
                            AddedOfIt added = new AddedOfIt(number, weight,
                                    adds.form().constant(), gathered.gathering()
                                            instanceof NumericTerm.GatheredUnderItsKey.Gathering
                                                    .SinceAPut);
                            if (!addedUp.contains(added)) {
                                addedUp.add(added);
                            }
                        }
                    }
                }
            }
        }
        return new TurningWith(asItself, addedUp);
    }

    /**
     * What an element adds to a number gathered of {@code value}, where that is {@code place}
     * of it weighed and nothing else of it: the value itself, or the form of each case the place
     * is under, and of what no arm takes, each once — none where it is neither.
     */
    static List<ElementValue.Affine> addedThrough(ElementValue value, ElementProjection place) {
        return switch (value) {
            case ElementValue.Affine affine -> affine.form().coefs().size() == 1
                    && affine.form().coefs().get(place) instanceof ExactRatio weight
                    && weight.signum() != 0 ? List.of(affine) : List.of();
            case ElementValue.OfItsCase chosen -> {
                List<ElementValue> each = new ArrayList<>();
                chosen.arms().forEach(arm -> each.add(arm.value()));
                if (chosen.rest() != null) {
                    each.add(chosen.rest());
                }
                List<ElementValue.Affine> found = new ArrayList<>();
                for (ElementValue one : each) {
                    for (ElementValue.Affine form : addedThrough(one, place)) {
                        if (!found.contains(form)) {
                            found.add(form);
                        }
                    }
                }
                yield found;
            }
            default -> List.of();
        };
    }

    /**
     * The values of the number at {@code at} inside an element that are read for {@code asked}:
     * each place a statement turns over at, and {@code each} values of every run between them,
     * inside what the rules leave it and values of {@code part} — or null where the number is on
     * no order, or where a statement turns over at it could not be worked out.
     *
     * <p>Where the different values at {@code apartAt} are counted, an end of the number at
     * {@code at} gathered under the value there turns where the number does, and a total of it
     * turns, over a group of so many elements, where the number stands at that share of the place
     * ({@link #turningWith}): those shares are where an element is chosen too.
     *
     * <p>And each place a clause of the element tells values of that run apart at, without the
     * values the clauses refuse ({@link ElementRules}): the values of a part stand for one another
     * only where they are all ones an element may hold.
     */
    static InParts<ObservedValue> numbersAt(TermPath at, OfTheType part, List<Asked> asked,
                                            ElementRules ofElements, Quantity.TheValue apartAt,
                                            Quantities measuring, SearchRegion within,
                                            Map<NumericTerm, Place> beside, int each,
                                            Set<CompositionCapacity> unheld,
                                            Set<CompositionRepertoire> unnamed,
                                            Set<CompositionBudget> refused, Today today,
                                            TypeView view, RuleReadingContext reading) {
        asked = withWhatIsSaidOfTheInnerElements(asked, at);
        // What stands at a container is read as how many it holds, a count.
        boolean howMany = view.shape() instanceof Shape.Sequence;
        NumericTerm term = howMany ? sizeAsked(at, asked) : new NumericTerm.ValueOf(at);
        if (howMany && term == null) {
            // The sizes past the figure are not listed, and a statement over how many of its
            // elements meet something may be met only at one of them.
            refused.add(CompositionBudget.ELEMENTS_AN_INNER_CONTAINER_IS_LISTED_WITH);
            return sizesNoneIsAskedOf();
        }
        if (term == null) {
            return null;
        }
        TermOrders orders = measuring.ordersOf(term);
        Carrier carrier = orders == null ? null : howMany ? orders.answered() : orders.observed();
        if (carrier == null) {
            return null;
        }
        NumericDomain.Bounds run =
                NumericDomain.FormProjection.runLeftBy(within.projectionOf(term));
        if (run == null) {
            return new InParts<>(List.of());
        }
        TurningWith turning = turningWith(term, apartAt, asked);
        List<AStatementAtARow> clauses = ofElements.reading(at);
        InParts<Place> places;
        List<NumericDomain.Bounds> parts = List.of(run);
        if (carrier.counts()) {
            List<ExactRatio> turns = new ArrayList<>();
            for (Asked one : asked) {
                for (NumericTerm number : turning.asItself()) {
                    List<TurningPlace<ExactRatio>> where = one.turnsAt(number, beside);
                    if (where == null) {
                        return null;
                    }
                    turns.addAll(TurningPlace.places(where));
                }
                for (AddedOfIt added : turning.addedUp()) {
                    List<TurningPlace<ExactRatio>> where = one.turnsAt(added.total(), beside);
                    if (where == null) {
                        return null;
                    }
                    for (ExactRatio total : TurningPlace.places(where)) {
                        for (int shared = 1; shared <= MOST_ELEMENTS; shared++) {
                            ExactRatio standing = added.standingFor(total, shared);
                            if (standing != null) {
                                turns.add(standing);
                            }
                        }
                    }
                }
            }
            for (AStatementAtARow clause : clauses) {
                List<TurningPlace<ExactRatio>> where = clause.turnsInside(run, term, beside);
                if (where != null) {
                    turns.addAll(TurningPlace.places(where));
                }
            }
            parts = partsAlong(carrier, run, turns, unheld);
            places = valuesOfEach(carrier, parts, each, UsualPlaces.of(term, carrier, today),
                    unnamed);
        } else {
            List<Place> turns = new ArrayList<>();
            for (Asked one : asked) {
                for (NumericTerm number : turning.asItself()) {
                    List<TurningPlace<Place>> where = one.placesTurnedAt(number, beside);
                    if (where == null) {
                        return null;
                    }
                    turns.addAll(TurningPlace.places(where));
                }
            }
            for (AStatementAtARow clause : clauses) {
                List<TurningPlace<Place>> where = clause.placesTurnedInside(run, term, beside);
                if (where != null) {
                    turns.addAll(TurningPlace.places(where));
                }
            }
            places = valuesAlongAnOrder(carrier, run, turns, each, part, unnamed);
        }
        // A value is of the part that says the most of it: what is taken of it stands where the
        // statements turn there, which the run its own number lies in does not say. The runs hold
        // the rest: every value where nothing taken is read, and otherwise those whose part of
        // what is taken no value was asked for in.
        InParts<ObservedValue> byWhatIsTaken = valuesByWhatIsTaken(at, view, asked, clauses,
                carrier, parts, each, measuring, within, beside, unheld, unnamed, refused, reading);
        Set<ObservedValue> told = new HashSet<>(byWhatIsTaken.values());
        InParts<ObservedValue> every = InParts.together(List.of(
                places.map(carrier::valueOf).only(value -> !told.contains(value)), byWhatIsTaken));
        return (howMany || !ofElements.sayAnythingOf(at)) ? every
                : every.only(value -> !ofElements.refuse(at, new AnElementRead(
                        at.containersHoldingIt().getLast(), at, List.of(value))));
    }

    /**
     * {@code asked}, and what each statement in it says of each element of the containers inside
     * an element that {@code at} stands in: a number inside those turns where that does, as a
     * number of the element turns where the statement over the element does.
     */
    private static List<Asked> withWhatIsSaidOfTheInnerElements(List<Asked> asked, TermPath at) {
        List<TermPath> inner = at.containersHoldingIt();
        if (inner.size() < 2) {
            return asked;
        }
        List<Asked> out = new ArrayList<>(asked);
        for (Asked one : asked) {
            if (one instanceof Asked.SoManyMeeting(AStatementAtARow perElement, _, _, _)) {
                for (TermPath container : inner.subList(1, inner.size())) {
                    perElement.ofEachElementOf(container).values().forEach(each -> out.add(
                            new Asked.SoManyMeeting(each, ANY_COUNT, Optional.empty(),
                                    Optional.empty())));
                }
            }
        }
        return out;
    }

    /** The most elements a container is listed holding where no statement reads how many it holds. */
    private static final int MOST_HELD_UNASKED =
            CompositionBudget.ELEMENTS_AN_INNER_CONTAINER_IS_LISTED_WITH.maximum();

    /**
     * The sizes a container is listed at where no statement reads how many it holds: none up to
     * {@link #MOST_HELD_UNASKED}, which tell apart a statement over which of its elements meet
     * something — none, one, several, and more than that.
     */
    private static InParts<ObservedValue> sizesNoneIsAskedOf() {
        List<ObservedValue> sizes = new ArrayList<>();
        for (int size = 0; size <= MOST_HELD_UNASKED; size++) {
            sizes.add(new ObservedValue.Integer(size));
        }
        return InParts.eachOfItsOwn(sizes);
    }

    /** How many the container at {@code at} holds, as a statement asked reads it — or null where
     *  none reads it. */
    private static NumericTerm sizeAsked(TermPath at, List<Asked> asked) {
        for (Asked one : asked) {
            if (one instanceof Asked.SoManyMeeting(AStatementAtARow perElement, _, _, _)) {
                for (NumericTerm number : perElement.numbers()) {
                    if (NumbersOfTheWhole.howManyItHolds(number, at)) {
                        return number;
                    }
                }
            }
        }
        return null;
    }

    /**
     * The values at {@code at} by what is taken of them: the month of a date, how long a string is,
     * what a number leaves of a divisor.
     *
     * <p>A statement over what is taken of a value turns at a number of that, which is no place of
     * the value's own order, so a value chosen along that order may be on either side of it. Each
     * number taken is parted where the statements turn as the value's own number is
     * ({@link #partsAlong}), and a value is asked for with each number in a part of its own, for
     * every choice of the parts up to the figure said in {@code refused}. Which value that is, and
     * whether there is one, is the answer of what builds a value for the numbers taken of one
     * place together ({@link TermRealizations#jointRealizationOf}), read through the bare type:
     * the value comes back as the template {@link FixtureTemplate#on} writes, which
     * {@link FixtureTemplate#observed} reads.
     *
     * <p>The value's own number is parted as well, so each choice is asked for in each run of
     * {@code parts} besides, and for as many different values there as the caller wants of one
     * part: a set holding several elements the statements read alike holds different ones.
     *
     * <p>A clause of the element parts them as a statement does. Where nothing parts what a number
     * is left, that is one part and a value is asked for in it: the run the rules leave the number
     * is a thing the value has to meet, and the value's own order does not say where it does.
     *
     * @param along the order the value stands on
     * @param parts the parts the statements part that order into
     * @param each  how many different values one part is to have
     */
    private static InParts<ObservedValue> valuesByWhatIsTaken(
            TermPath at, TypeView view, List<Asked> asked, List<AStatementAtARow> clauses,
            Carrier along, List<NumericDomain.Bounds> parts, int each, Quantities measuring,
            SearchRegion within, Map<NumericTerm, Place> beside,
            Set<CompositionCapacity> unheld, Set<CompositionRepertoire> unnamed,
            Set<CompositionBudget> refused, RuleReadingContext reading) {
        if (view.shape() instanceof Shape.Sequence) {
            return new InParts<>(List.of());
        }
        int most = CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG.maximum();
        Set<NumericTerm.FromOnePosition> numbers = new LinkedHashSet<>();
        for (Asked one : asked) {
            if (one instanceof Asked.SoManyMeeting(AStatementAtARow perElement, _, _, _)) {
                numbers.addAll(takenOf(at, perElement));
            }
        }
        clauses.forEach(clause -> numbers.addAll(takenOf(at, clause)));
        List<Taken> taken = new ArrayList<>();
        for (NumericTerm.FromOnePosition number : numbers) {
            TermOrders orders = measuring.ordersOf(number);
            NumericDomain.Bounds run =
                    NumericDomain.FormProjection.runLeftBy(within.projectionOf(number));
            if (run == null) {
                return new InParts<>(List.of());
            }
            taken.add(new Taken(number, orders == null ? null : orders.answered(), run));
        }
        // One value answers every number taken of it at once, so what is built is a value for each
        // choice of a part for each number, and the choices are as many as the values an element is
        // chosen among.
        //
        // A number is parted alike beside every choice of the others, and so once, unless a
        // statement relates it to another. Those are parted by where the other stands, and twice,
        // since for the first of them that is known only once the second is chosen. The first is
        // the one of the fewest places, each of which may be tried.
        List<Taken> related = taken.stream().filter(number -> number.carrier() != null
                        && (asked.stream().anyMatch(
                                one -> one.turnsAt(number.number(), beside) == null)
                        || clauses.stream().anyMatch(
                                one -> one.turnsAt(number.number(), beside) == null)))
                .sorted(Comparator.comparingInt(number ->
                        number.places(most).map(List::size).orElse(Integer.MAX_VALUE)))
                .toList();
        List<Taken> parted = new ArrayList<>(taken);
        parted.removeAll(related);
        parted.addAll(related);
        if (taken.size() > 1) {
            parted.addAll(related);
        }
        Map<NumericTerm, Place> somewhere = new LinkedHashMap<>(beside);
        taken.forEach(one -> one.somewhere().ifPresent(place -> somewhere.put(one.number(), place)));
        List<SequencedMap<RealizationTarget, AskedAt>> choices = List.of(new LinkedHashMap<>());
        for (Taken number : parted) {
            RealizationTarget target = RealizationTarget.ofAPlace(number.number());
            List<Place> triedAt = (!related.isEmpty() && number.equals(related.getFirst()))
                    ? number.places(most).orElseGet(number::ends) : number.ends();
            BiFunction<NumericDomain.Bounds, Map<NumericTerm, Place>, List<Optional<AskedAt>>> into =
                    (inside, standing) -> {
                        if (number.carrier() == null) {
                            // On no order, it is in no part and no value is built for it.
                            unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
                            return List.of(Optional.empty());
                        }
                        return partsAskedFor(number.carrier(), inside,
                                turnsOfWhatIsTaken(number, triedAt, asked, clauses, standing,
                                        somewhere, unnamed), unheld).stream()
                                .map(Optional::of).toList();
                    };
            List<Optional<AskedAt>> alike =
                    related.contains(number) ? null : into.apply(number.run(), beside);
            List<SequencedMap<RealizationTarget, AskedAt>> with = new ArrayList<>();
            for (InParts.Pair<SequencedMap<RealizationTarget, AskedAt>, Optional<AskedAt>> pair
                    : InParts.pairs(choices, chosen -> {
                        if (alike != null) {
                            return alike;
                        }
                        AskedAt already = chosen.get(target);
                        return into.apply(
                                already == null ? number.run() : already.walking().extent(),
                                standingBeside(beside, chosen));
                    }, most + 1)) {
                SequencedMap<RealizationTarget, AskedAt> one = new LinkedHashMap<>(pair.first());
                pair.second().ifPresent(asking -> one.put(target, asking));
                with.add(one);
            }
            choices = with;
        }
        if (choices.size() > most) {
            refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG);
            choices = choices.subList(0, most);
        }
        Type bare = TypeOps.base(view.declared(), reading.source().inners());
        RealizationTarget.OfANumber itself =
                RealizationTarget.ofAPlace(new NumericTerm.ValueOf(at));
        List<List<ObservedValue>> out = new ArrayList<>();
        int size = 0;
        List<OfOnePart> open = new ArrayList<>();
        for (SequencedMap<RealizationTarget, AskedAt> demands : choices) {
            if (demands.isEmpty()) {
                continue;
            }
            List<ObservedValue> found =
                    valuesOf(TermRealizations.jointRealizationOf(demands.keySet())
                            instanceof TermRealizations.JointRealization.Supported(var builder)
                            ? builder.from(bare, ElementRules.NONE, demands, measuring, within,
                                    reading, DemandsInside.NOTHING)
                            : null, unheld, unnamed, refused);
            if (found.isEmpty()) {
                unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
                continue;
            }
            size += found.size();
            if (!along.counts()) {
                out.add(found);
                continue;
            }
            for (NumericDomain.Bounds part : parts) {
                List<ObservedValue> held = new ArrayList<>(found.stream()
                        .filter(value -> part.admits(along.placeOf(value))).toList());
                out.add(held);
                Set<RealizationTarget> both = new LinkedHashSet<>(demands.keySet());
                both.add(itself);
                if (part.onePlace() == null && held.size() < each
                        && TermRealizations.jointRealizationOf(both)
                                instanceof TermRealizations.JointRealization.Supported(
                                        var builder)) {
                    List<Place> had = new ArrayList<>(held.stream().map(along::placeOf).toList());
                    open.add(new OfOnePart(held, had, builder.oneAfterAnother(bare, demands,
                            itself, part, had, along, measuring, within, reading)));
                }
            }
        }
        // One more of every part at a time, so that the figure leaves no part out for more of
        // another.
        for (int held = 0; held < each && !open.isEmpty(); held++) {
            List<OfOnePart> still = new ArrayList<>();
            for (OfOnePart one : open) {
                if (one.had().size() > held) {
                    still.add(one);
                    continue;
                }
                if (size >= most) {
                    refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG);
                    break;
                }
                List<ObservedValue> more =
                        valuesOf(one.another().get(), unheld, unnamed, refused);
                if (!more.isEmpty()) {
                    size += more.size();
                    one.held().addAll(more);
                    more.forEach(value -> one.had().add(along.placeOf(value)));
                    still.add(one);
                }
            }
            open = still;
        }
        return InParts.of(out);
    }

    /** The values of one choice of the numbers taken of a value that lie in one part of the
     *  value's own order: those had already, the place of each, and what gives another. */
    private record OfOnePart(List<ObservedValue> held, List<Place> had,
                             Supplier<TermRealizations.Realization> another) {}

    /** The numbers {@code stated} reads that are taken of the value at {@code at}. */
    private static List<NumericTerm.FromOnePosition> takenOf(TermPath at,
                                                             AStatementAtARow stated) {
        List<NumericTerm.FromOnePosition> out = new ArrayList<>();
        for (NumericTerm number : stated.numbers()) {
            if (number instanceof NumericTerm.FromOnePosition from
                    && !(number instanceof NumericTerm.ValueOf) && at.equals(from.position())) {
                out.add(from);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** A number taken of a value, the order it is on, or null where it is on none, and what the
     *  rules leave it. */
    private record Taken(NumericTerm.FromOnePosition number, Carrier carrier,
                         NumericDomain.Bounds run) {

        /**
         * Every place the number may stand at, or nothing where those are more than a choice among
         * {@code most} values has room for with another number below, at and above where each of
         * them puts it.
         */
        Optional<List<Place>> places(int most) {
            return Optional.ofNullable(carrier.firstPlacesIn(
                    new OrderedInterval(run.min(), run.max()), most / 3));
        }

        /** The ends of the run that are written down. */
        List<Place> ends() {
            List<Place> out = new ArrayList<>();
            for (Endpoint end : Arrays.asList(run.min(), run.max())) {
                if (end != null) {
                    out.add(end.at());
                }
            }
            return Collections.unmodifiableList(out);
        }

        /** Some place of the run, or nothing where none is named. */
        Optional<Place> somewhere() {
            return carrier == null ? Optional.empty() : Optional.ofNullable(
                    carrier.somethingInside(run.min(), run.max(), Towards.ABOVE, UsualPlace.NONE));
        }
    }

    /**
     * Where {@code asked} and {@code clauses} turn on {@code number}, with the numbers of
     * {@code beside} where that says.
     *
     * <p>A statement relating two numbers of one value turns on each where the other stands, so the
     * first of them has no place of its own to turn at. It is put at every place it may stand at,
     * where those are few: with it at one, where the statement turns on the other is known, and the
     * two meet wherever some value has them meet. Where they are not few, or the statement relates
     * it to something no choice here settles, it is put at the ends of its run, where a relation
     * that some value meets strictly is met so.
     *
     * @param triedAt   where the number is put for a statement the others settle: every place it
     *                  may stand at where it is the one tried so, and the ends of its run else
     * @param somewhere {@code beside} with each number taken of the value at some place: a
     *                  statement that turns nowhere known even so reads something else
     * @param unnamed   told where nothing says where a statement turns and there is no place to
     *                  try, which is not the number turning nowhere
     */
    private static List<ExactRatio> turnsOfWhatIsTaken(Taken number, List<Place> triedAt,
                                                       List<Asked> asked,
                                                       List<AStatementAtARow> clauses,
                                                       Map<NumericTerm, Place> beside,
                                                       Map<NumericTerm, Place> somewhere,
                                                       Set<CompositionRepertoire> unnamed) {
        List<BiFunction<NumericTerm, Map<NumericTerm, Place>, List<TurningPlace<ExactRatio>>>>
                turning = new ArrayList<>();
        asked.forEach(one -> turning.add(one::turnsAt));
        clauses.forEach(one -> turning.add((term, standing) ->
                one.turnsInside(number.run(), term, standing)));
        List<ExactRatio> turns = new ArrayList<>();
        for (BiFunction<NumericTerm, Map<NumericTerm, Place>, List<TurningPlace<ExactRatio>>> one
                : turning) {
            List<TurningPlace<ExactRatio>> where = one.apply(number.number(), beside);
            if (where != null) {
                turns.addAll(TurningPlace.places(where));
                continue;
            }
            boolean settledByTheOthers = one.apply(number.number(), somewhere) != null;
            List<Place> tried = settledByTheOthers ? triedAt : number.ends();
            if (tried.isEmpty()) {
                unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
            }
            tried.forEach(place -> turns.add(Count.number(place).exactly()));
        }
        return Collections.unmodifiableList(turns);
    }

    /** {@code beside}, with each number {@code chosen} asks for at one place standing there. */
    private static Map<NumericTerm, Place> standingBeside(
            Map<NumericTerm, Place> beside, SequencedMap<RealizationTarget, AskedAt> chosen) {
        Map<NumericTerm, Place> out = new LinkedHashMap<>(beside);
        chosen.forEach((target, part) -> {
            if (target instanceof RealizationTarget.OfANumber number
                    && part.walking() instanceof NumericSet.At(Place at)) {
                out.put(number.term(), at);
            }
        });
        return out;
    }

    /** The values {@code realized} built, as elements, with what kept it from more of them. */
    private static List<ObservedValue> valuesOf(TermRealizations.Realization realized,
                                                Set<CompositionCapacity> unheld,
                                                Set<CompositionRepertoire> unnamed,
                                                Set<CompositionBudget> refused) {
        if (realized == null) {
            return List.of();
        }
        note(realized.shortfall(), refused, unnamed, unheld);
        List<ObservedValue> out = new ArrayList<>();
        if (realized instanceof TermRealizations.Realization.Built built) {
            for (FixtureTemplate each : built.values()) {
                ObservedValue value = each.observed();
                if (value == null) {
                    unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
                } else if (!out.contains(value)) {
                    out.add(value);
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** The parts {@code turns} part {@code run} into that hold a value of {@code carrier}, each as
     *  what is asked of a number put in it: the places turned at first, and then the runs. */
    private static List<AskedAt> partsAskedFor(Carrier carrier, NumericDomain.Bounds run,
                                               List<ExactRatio> turns,
                                               Set<CompositionCapacity> unheld) {
        return partsAlong(carrier, run, turns, unheld).stream()
                .filter(part -> carrier.somethingInside(part.min(), part.max(), Towards.ABOVE,
                        UsualPlace.NONE) != null)
                .sorted(Comparator.comparing(part -> part.onePlace() == null))
                .map(part -> AskedAt.theClass(NumericSet.ofTheRun(part, carrier), carrier))
                .toList();
    }

    /**
     * Containers of {@code sourceType} holding some element as often as {@code alike} asks, and as
     * many elements as {@code manyItHolds} asks where it is not null.
     *
     * <p>Which value it is that occurs is no part of what is asked: any one value occurring that
     * often answers it, so one is taken from the values the element's own number leaves and the
     * container is that value as many times as asked, with other values beside it where the size
     * asked for is larger. The elements are those values and nothing else is chosen for them, so
     * the key is the element itself.
     */
    static TermRealizations.Realization composeAlike(Type sourceType,
                                                     ElementRules ofElements,
                                                     RealizationTarget.OfANumber alike,
                                                     RealizationTarget.OfANumber manyItHolds,
                                                     SequencedMap<RealizationTarget, AskedAt> demands,
                                                     Quantities measuring, SearchRegion within,
                                                     RuleReadingContext reading) {
        // Among the elements of one container, which is a count of the elements alike at a place;
        // or among those of them a statement keeps, which is the same count with the statement
        // put to every value chosen.
        TermPath place;
        KeptOccurrences kept = null;
        switch (alike.term()) {
            case NumericTerm.Multiplicity among -> place = among.place();
            case NumericTerm.OccurrencesOfItsValue among -> {
                place = among.subjectPath();
                kept = among.selection();
            }
            default -> throw new IllegalStateException(alike.term() + " is no count of how often"
                    + " an element's value occurs");
        }
        TermPath container = alike.term() instanceof NumericTerm.Multiplicity among
                ? among.container() : place.containersHoldingIt().getFirst();
        RuleReadingSource ruleSource = reading.source();
        AskedAt asked = demands.get(alike);
        if (asked == null || asked.walking() == null) {
            return none(new SearchMessage.NothingSaysHowOftenAnElementOccurs(
                    String.valueOf(container)));
        }
        NumericSet wanted = asked.walking();
        NumericSet size = null;
        if (manyItHolds != null) {
            AskedAt holds = demands.get(manyItHolds);
            if (holds == null || holds.walking() == null) {
                return none(new SearchMessage.NothingSaysHowManyElementsItHolds(
                        String.valueOf(container)));
            }
            size = holds.walking();
        }
        TypeView view = ruleSource.viewOf(sourceType);
        if (!(view.shape() instanceof Shape.Sequence holding)
                || !container.element().outermostContainer().equals(container)) {
            return notChosen(new SearchMessage.NoListOrSetToHoldAnElementAsOften(
                    String.valueOf(container), String.valueOf(sourceType)));
        }
        // How often and how many in all, each as far as the rules leave the other: no more alike
        // than the container holds, and one where its elements are apart at what they are alike at.
        DeclaredBounds.CountRange left =
                ContainersAddingUp.howMany(view, container, within, reading, null);
        CountsLookedFor sizes = left == null ? CountsLookedFor.NONE
                : CountsLookedFor.of(size).between(left.least(), left.most());
        boolean once = ElementsApart.at(view, ofElements.keptApart(), reading).stream()
                .anyMatch(run -> container.element().then(run).isAtOrUnder(place));
        CountsLookedFor counts = CountsLookedFor.of(wanted)
                .between(1, once ? 1 : Long.MAX_VALUE).within(sizes);
        // Alike at a place inside the element, the elements holding one value there are chosen
        // together, as many as asked, among the values each is read at whole.
        if (!place.equals(container.element())) {
            return alikeUnderOneValue(sourceType, view, holding, container, place, kept, counts,
                    sizes, size != null, ofElements, measuring, within, reading);
        }
        NumericTerm own = new NumericTerm.ValueOf(container.element());
        TermOrders orders = measuring.ordersOf(own);
        Carrier carrier = orders == null ? null : orders.observed();
        if (carrier == null) {
            return notChosen(new SearchMessage.AnElementIsOnNoOrder(String.valueOf(container)));
        }
        if (NumericDomain.FormProjection.runLeftBy(within.projectionOf(own)) == null) {
            return none(new SearchMessage.NoValueForAnElement(String.valueOf(container)));
        }
        // One value to repeat and as many different ones beside it as the size leaves room for.
        Set<CompositionCapacity> unheld = new LinkedHashSet<>();
        Set<CompositionRepertoire> unnamed = EnumSet.noneOf(CompositionRepertoire.class);
        TypeView ofTheElement = ruleSource.viewOf(holding.element());
        // As many values as a container may hold different ones: a plain string order names
        // only the empty string.
        OfTheType repeated = OfTheType.manyOf(ofTheElement, reading);
        Set<CompositionBudget> refused = EnumSet.noneOf(CompositionBudget.class);
        List<ObservedValue> candidates = valuesToCount(kept, ofElements, container, place, carrier,
                ofTheElement, repeated, measuring, within, reading, unheld, unnamed, refused);
        if (candidates == null) {
            return notChosen(new SearchMessage.WhereItTurnsOverCouldNotBeWorkedOut(
                    String.valueOf(kept.spelling()), String.valueOf(container)));
        }
        List<ObservedValue> beside = candidates.isEmpty() ? List.of()
                : valuesBeside(List.of(candidates.getFirst()), carrier, kept == null ? candidates
                        : valuesToCount(null, ofElements, container, place, carrier,
                                ofTheElement, repeated,
                                measuring, within, reading, unheld, unnamed, refused));
        List<FixtureTemplate> built = candidates.isEmpty() ? List.of()
                : alikeAmong(counts, sizes, size != null, refused, (often, total) ->
                        total - often > beside.size() ? null
                                : ElementsSideBySide.written(asOften(candidates.getFirst(), often,
                                        beside.subList(0, total - often)), view, reading));
        CompositionShortfall rest = CompositionShortfall.of(refused, unnamed, unheld);
        if (!built.isEmpty()) {
            return new TermRealizations.Realization.Built(built, rest);
        }
        if (!rest.figures().isEmpty()) {
            return new TermRealizations.Realization.Stopped(rest);
        }
        if (!rest.nothing()) {
            return new TermRealizations.Realization.Unexhausted(rest, null);
        }
        return none(new SearchMessage.NoContainerHoldsAnElementAsOften(String.valueOf(container)));
    }

    /**
     * What {@code writes} writes of one value as often as {@code counts} says in a container of as
     * many elements as {@code sizes} says, no count being past every size.
     *
     * <p>A container holding a value that often is still one with an element beside it taken away,
     * so where no size was asked for the smallest answers if any does, and a larger one is left
     * out by nothing.
     */
    private static List<FixtureTemplate> alikeAmong(CountsLookedFor counts, CountsLookedFor sizes,
                                                    boolean sizeAsked,
                                                    Set<CompositionBudget> refused,
                                                    BiFunction<Integer, Integer,
                                                            FixtureTemplate> writes) {
        List<FixtureTemplate> built = new ArrayList<>();
        for (int often : counts.walked()) {
            for (int total : sizes.from(often).walked()) {
                if (built.size() >= MOST_OFFERED) {
                    break;
                }
                FixtureTemplate one = writes.apply(often, total);
                if (one != null) {
                    built.add(one);
                    if (!sizeAsked) {
                        break;
                    }
                }
            }
        }
        if (!counts.isNone()) {
            CountsLookedFor beside = sizes.from(counts.least());
            if (counts.someAreLarger()
                    || (sizeAsked ? beside.someAreLarger() : beside.walked().isEmpty())) {
                refused.add(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH);
            }
        }
        return Collections.unmodifiableList(built);
    }

    /**
     * Containers holding, at {@code place} inside their elements, some value as often as
     * {@code counts} says among the elements {@code kept} keeps — every element where it is null —
     * and as many elements as {@code sizes} says ({@link #alikeAmong}).
     *
     * <p>The elements holding that value are one group chosen among the groups of elements under
     * one value ({@link HeldUnder}), with as many as asked of them kept; the rest are each the one
     * element under a value of its own, so none of them is held as often unless it is asked to
     * be. The container is the parameter, its elements chosen among the values each is read at
     * whole.
     */
    private static TermRealizations.Realization alikeUnderOneValue(
            Type sourceType, TypeView view, Shape.Sequence holding, TermPath container,
            TermPath place, KeptOccurrences kept, CountsLookedFor counts, CountsLookedFor sizes,
            boolean sizeAsked, ElementRules ofElements, Quantities measuring, SearchRegion within,
            RuleReadingContext reading) {
        List<Asked> asked = kept == null ? List.of()
                : List.of(new Asked.SoManyMeeting(kept.perElement(), ANY_COUNT, Optional.empty(),
                        Optional.empty()));
        Set<CompositionCapacity> unheld = new LinkedHashSet<>();
        Set<CompositionRepertoire> unnamed = EnumSet.noneOf(CompositionRepertoire.class);
        Set<CompositionBudget> refused = EnumSet.noneOf(CompositionBudget.class);
        Map<NumericTerm, Place> beside = settledOutside(asked, container, within);
        ElementsSideBySide stand = new ElementsSideBySide(holding.element(),
                ElementsApart.at(view, ofElements.keptApart(), reading), reading);
        Tries draws = new Tries(MOST_SHARES);
        Quantity.TheValue value = new Quantity.TheValue.AtAPlace(new DecisionSubject.AnInput(place));
        ListedByValue byValue = listedByValue(container, holding.element(), reading, ofElements,
                value, turnsOn(asked, List.of(), value), stand.anyMayRepeat() ? 1 : MOST_ELEMENTS,
                (at, part, kind, each) -> numbersAt(at, kind, asked, ofElements, null, measuring,
                        within, beside, each, unheld, unnamed, refused, reading.today(), part,
                        reading));
        if (byValue == null) {
            return notChosen(new SearchMessage.APartNeitherOneOfSoManyNorNumbers(
                    String.valueOf(container)));
        }
        if (byValue.values() == 0) {
            return notChosen(new SearchMessage.AnElementIsAlikeAnother(String.valueOf(container),
                    String.valueOf(place)));
        }
        ElementValues ofTheElement = byValue.first();
        if (!ofTheElement.listed().all()) {
            refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG);
        }
        UnderEachValue under = UnderEachValue.of(byValue,
                values -> withNumbersBeside(ofTheElement.holding(sourceType, values), beside),
                container, value, asked, !stand.anyMayRepeat(), refused);
        Groups<HeldUnder> groups = under.groups();
        // The groups are listed smallest first, and any of them may be the one under the value: one
        // holding more elements than are kept is one a container of this size may take where one
        // holding no more cannot.
        List<FixtureTemplate> built = alikeAmong(counts, sizes, sizeAsked, refused,
                (often, total) -> IntStream.range(0, groups.weights().size())
                        .mapToObj(asOften -> asOftenUnderOneValue(groups, under, asOften, often,
                                total, kept != null, stand, draws, sourceType, reading))
                        .filter(Objects::nonNull).findFirst().orElse(null));
        if (!groups.unread().isEmpty()) {
            unnamed.add(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT);
        }
        if (draws.cutShort()) {
            refused.add(CompositionBudget.SHARES_A_COUNT_IS_TRIED_AT);
        }
        CompositionShortfall rest = CompositionShortfall.of(refused, unnamed, unheld);
        if (!built.isEmpty()) {
            return new TermRealizations.Realization.Built(built, rest);
        }
        if (!rest.figures().isEmpty()) {
            return new TermRealizations.Realization.Stopped(rest);
        }
        if (!rest.nothing()) {
            return new TermRealizations.Realization.Unexhausted(rest, groups.unreadSaid());
        }
        SearchMessage alone = chosenAlone(asked, container, value);
        return alone != null ? notChosen(alone)
                : none(new SearchMessage.NoContainerHoldsAValueAtAsOften(
                        String.valueOf(container), String.valueOf(place)));
    }

    /**
     * A container of {@code total} elements whose {@code asOften}-th group comes to a value
     * occurring {@code often} times, or null where that group does not or no container is that.
     *
     * <p>How often a value occurs is of the elements under it a statement keeps, where
     * {@code kept}, and of every one of them otherwise: a group may hold elements the statement
     * does not keep beside those it does, and is as many elements as it holds whichever. The rest
     * of the container is groups of one element, each under a value of its own.
     */
    private static FixtureTemplate asOftenUnderOneValue(Groups<HeldUnder> groups,
                                                        UnderEachValue under, int asOften,
                                                        int often, int total, boolean kept,
                                                        ElementsSideBySide stand, Tries draws,
                                                        Type sourceType,
                                                        RuleReadingContext reading) {
        int holds = groups.weights().get(asOften);
        if ((kept ? groups.counts().get(asOften)[0] : holds) != often || holds > total) {
            return null;
        }
        List<Integer> ofOne = IntStream.range(0, groups.weights().size())
                .filter(g -> groups.weights().get(g) == 1).boxed().toList();
        List<List<Integer>> kinds = new ArrayList<>(Collections.nCopies(total - holds, ofOne));
        kinds.addFirst(List.of(asOften));
        List<ElementsSideBySide.InOneOf> among = under.drawn(kinds, !stand.anyMayRepeat(), false);
        ElementsSideBySide.Placed placed = among == null ? null
                : stand.placed(List.of(total), among, null, draws, _ -> true);
        return placed != null && ObservedFixtures.of(new ObservedValue.Sequence(placed.elements()),
                sourceType, reading) instanceof ObservedFixtures.Writing.Written<FixtureTemplate>(
                        FixtureTemplate one) ? one : null;
    }

    /**
     * Containers inside the elements of another holding some value as often as asked, in all of
     * them put end to end.
     *
     * <p>Which value it is that occurs is no part of what is asked: any one occurring that often
     * answers it, so one is taken from the values the place leaves and written as many times as
     * asked, spread over the containers, with other values beside it where the containers need
     * more leaves than the repeated value gives them ({@link NestedContainersAddingUp.Written}).
     * The values are the elements themselves: a place inside an element is a second thing the
     * elements are chosen at.
     */
    static TermRealizations.Realization composeAcrossContainers(
            Type sourceType, ElementRules ofElements, RealizationTarget.OfANumber alike,
            SequencedMap<RealizationTarget, AskedAt> demands, Quantities measuring,
            SearchRegion within, RuleReadingContext reading) {
        NumericTerm.OccurrencesOfItsValue term = (NumericTerm.OccurrencesOfItsValue) alike.term();
        TermPath place = term.subjectPath();
        AskedAt asked = demands.get(alike);
        if (asked == null || asked.walking() == null) {
            return none(new SearchMessage.NothingSaysHowOftenAValueOccurs(String.valueOf(place)));
        }
        NumericSet wanted = asked.walking();
        List<TermPath> chain = place.containersHoldingIt();
        TypeView leaf = NestedContainersAddingUp.ofTheLeaves(sourceType, place, reading);
        if (chain.size() < 2 || !place.equals(chain.getLast().element()) || leaf == null) {
            return notChosen(new SearchMessage.AValueIsNotAnElementOfItsContainer(
                    String.valueOf(place)));
        }
        NumericTerm own = new NumericTerm.ValueOf(place);
        TermOrders orders = measuring.ordersOf(own);
        Carrier carrier = orders == null ? null : orders.observed();
        if (carrier == null) {
            return notChosen(new SearchMessage.AValueIsOnNoOrder(String.valueOf(place)));
        }
        if (NumericDomain.FormProjection.runLeftBy(within.projectionOf(own)) == null) {
            return none(new SearchMessage.NoValueAt(String.valueOf(place)));
        }
        Set<CompositionCapacity> unheld = new LinkedHashSet<>();
        Set<CompositionRepertoire> unnamed = EnumSet.noneOf(CompositionRepertoire.class);
        Set<CompositionBudget> refused = EnumSet.noneOf(CompositionBudget.class);
        KeptOccurrences kept = term.selection();
        OfTheType leaves = OfTheType.of(leaf, reading);
        List<ObservedValue> candidates = valuesToCount(kept, ofElements, chain.getLast(), place,
                carrier, leaf, leaves, measuring, within, reading, unheld, unnamed, refused);
        if (candidates == null) {
            return notChosen(new SearchMessage.WhereItTurnsOverCouldNotBeWorkedOut(
                    String.valueOf(kept.spelling()), String.valueOf(chain.getLast())));
        }
        if (candidates.isEmpty()) {
            return new UnbuiltAttempts().came(CompositionShortfall.of(refused, unnamed, unheld),
                    none(kept == null ? new SearchMessage.NoValueToRepeat(String.valueOf(place))
                            : new SearchMessage.NoValueToRepeatThatKeeps(String.valueOf(place),
                                    String.valueOf(kept.spelling()))));
        }
        List<ObservedValue> beside = valuesBeside(List.of(candidates.getFirst()), carrier,
                kept == null ? candidates
                : valuesToCount(null, ofElements, chain.getLast(), place, carrier, leaf, leaves,
                        measuring,
                        within, reading, unheld, unnamed, refused));
        NestedContainersAddingUp.Written containers = new NestedContainersAddingUp(place)
                .writtenIn(sourceType, ofElements.keptApart(), within, reading);
        return ValuesCountedFor.in(containers, List.of(candidates.getFirst()),
                List.of(CountsLookedFor.of(wanted).from(1)), beside, refused, unnamed, unheld,
                new SearchMessage.NoContainersHoldAValueAsOften(String.valueOf(place)));
    }

    /**
     * Containers inside the elements of another holding the value of an input as often as asked,
     * in all of them put end to end.
     *
     * <p>The values counted for are the keys', which the row fixed: they are not chosen here, and
     * each occurs nought times where the containers hold other values or none. Each is written as
     * many times as asked, spread over the containers ({@link NestedContainersAddingUp.Written}),
     * with values beside them that are none of them where the containers need more leaves than
     * they give. Keys the row fixed at one value are one value, counted once, and a count asked of
     * each of them is a count they all hold.
     */
    static TermRealizations.Realization composeAcrossContainersEqualToAKey(
            Type sourceType, ElementRules ofElements,
            List<RealizationTarget.OfANumber> targets,
            SequencedMap<RealizationTarget, AskedAt> demands, Quantities measuring,
            SearchRegion within, RuleReadingContext reading) {
        TermPath place = ((NumericTerm.OccurrencesOfAKey) targets.getFirst().term())
                .subjectPath();
        // Each value counted for, with every count asked of it.
        List<Place> values = new ArrayList<>();
        List<List<NumericSet>> wanted = new ArrayList<>();
        for (RealizationTarget.OfANumber each : targets) {
            NumericTerm.OccurrencesOfAKey term = (NumericTerm.OccurrencesOfAKey) each.term();
            AskedAt asked = demands.get(each);
            if (asked == null || asked.walking() == null) {
                return none(new SearchMessage.NothingSaysHowOftenTheValueOccursAt(
                        String.valueOf(term.key()), String.valueOf(place)));
            }
            Place value = within == null ? null
                    : settled(within, new NumericTerm.ValueOf(term.key()));
            if (value == null) {
                return notChosen(new SearchMessage.StandsAtNoOneValue(String.valueOf(term.key())));
            }
            int at = 0;
            while (at < values.size() && !values.get(at).sameAs(value)) {
                at++;
            }
            if (at == values.size()) {
                values.add(value);
                wanted.add(new ArrayList<>());
            }
            wanted.get(at).add(asked.walking());
        }
        List<TermPath> chain = place.containersHoldingIt();
        TypeView leaf = NestedContainersAddingUp.ofTheLeaves(sourceType, place, reading);
        if (chain.size() < 2 || !place.equals(chain.getLast().element()) || leaf == null) {
            return notChosen(new SearchMessage.AValueIsNotAnElementOfItsContainer(
                    String.valueOf(place)));
        }
        NumericTerm own = new NumericTerm.ValueOf(place);
        TermOrders orders = measuring.ordersOf(own);
        Carrier carrier = orders == null ? null : orders.observed();
        if (carrier == null) {
            return notChosen(new SearchMessage.AValueIsOnNoOrder(String.valueOf(place)));
        }
        NumericDomain.Bounds run =
                NumericDomain.FormProjection.runLeftBy(within.projectionOf(own));
        if (run == null) {
            return none(new SearchMessage.NoValueAt(String.valueOf(place)));
        }
        Set<CompositionCapacity> unheld = new LinkedHashSet<>();
        Set<CompositionRepertoire> unnamed = EnumSet.noneOf(CompositionRepertoire.class);
        Set<CompositionBudget> refused = EnumSet.noneOf(CompositionBudget.class);
        List<ObservedValue> counted = values.stream().map(each ->
                ObservedValue.wrapped(leaf.wrappers(), carrier.valueOf(each))).toList();
        List<ObservedValue> beside = valuesBeside(counted, carrier,
                valuesToCount(null, ofElements, chain.getLast(), place, carrier, leaf,
                        OfTheType.of(leaf, reading), measuring, within, reading, unheld, unnamed,
                        refused));
        // A value the rules leave no place for occurs not once.
        for (int at = 0; at < values.size(); at++) {
            if (!run.admits(values.get(at))) {
                wanted.get(at).add(new NumericSet.At(Count.of(0)));
            }
        }
        NestedContainersAddingUp.Written containers = new NestedContainersAddingUp(place)
                .writtenIn(sourceType, ofElements.keptApart(), within, reading);
        return ValuesCountedFor.in(containers, counted,
                wanted.stream().map(CountsLookedFor::of).toList(), beside, refused, unnamed, unheld,
                new SearchMessage.NoContainersHoldTheKeysAsOften(String.valueOf(place)));
    }

    /**
     * The counts of several values tried one value at a time, each as often as it is looked for and
     * with others beside them, and no more combinations than {@link #MOST_COUNTS_OF_KEYS}.
     *
     * <p>The values take their elements from the same containers, so a value is looked for as often
     * as the containers have room for beside those before it and the fewest of each after it, and
     * is tried as often as the most elements a container is composed with leaves beside the same.
     *
     * <p>The combinations multiply with the keys, and a walk that built nothing is stopped by
     * neither the leaves nor the containers offered, which count what was built; so the
     * combinations tried are counted of their own.
     */
    static final class ValuesCountedFor {

        /** How a container is composed with elements, in at most {@code room} rows. */
        interface Composes {

            TermRealizations.Realization compose(List<ObservedValue> elements, int room);
        }

        private final List<ObservedValue> values;
        private final List<CountsLookedFor> wanted;
        private final List<ObservedValue> beside;
        private final long fewest;
        private final long most;
        private final Composes composes;
        private final long[] fewestAfter;
        final List<FixtureTemplate> built = new ArrayList<>();
        CompositionShortfall rest = CompositionShortfall.NONE;
        final UnbuiltAttempts unbuilt = new UnbuiltAttempts();
        boolean cutShort;
        boolean spent;
        int tried;

        /**
         * A search that has tried nothing yet.
         *
         * @param values the values counted for, no two alike
         * @param wanted how often each is looked for
         * @param beside the values that may stand beside them
         * @param fewest the fewest elements the containers hold between them
         * @param most   the most of them
         */
        ValuesCountedFor(List<ObservedValue> values, List<CountsLookedFor> wanted,
                         List<ObservedValue> beside, long fewest, long most, Composes composes) {
            this.values = values;
            this.wanted = wanted;
            this.beside = beside;
            this.fewest = fewest;
            this.most = most;
            this.composes = composes;
            this.fewestAfter = new long[values.size() + 1];
            if (this.wanted.stream().noneMatch(CountsLookedFor::isNone)) {
                for (int at = values.size() - 1; at >= 0; at--) {
                    fewestAfter[at] = fewestAfter[at + 1] + this.wanted.get(at).least();
                }
            }
        }

        /** What the search for {@code values} in {@code containers} comes to, {@code refused} and
         *  the two beside it being what listing the values met, and {@code nothing} what is said
         *  where there are no such containers. */
        static TermRealizations.Realization in(NestedContainersAddingUp.Written containers,
                                               List<ObservedValue> values,
                                               List<CountsLookedFor> wanted,
                                               List<ObservedValue> beside,
                                               Set<CompositionBudget> refused,
                                               Set<CompositionRepertoire> unnamed,
                                               Set<CompositionCapacity> unheld,
                                               SearchMessage nothing) {
            Tries draws = new Tries(MOST_SHARES);
            ValuesCountedFor search = new ValuesCountedFor(values,
                    wanted.stream().map(each -> each.between(0, containers.mostAlike())).toList(),
                    beside, containers.fewest(), containers.most(),
                    (elements, room) -> containers.holding(
                            List.of(ElementsSideBySide.InOneOf.these(elements)), elements.size(),
                            room, draws, _ -> true));
            search.run();
            if (search.cutShort) {
                refused.add(CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH);
            }
            if (draws.cutShort()) {
                refused.add(CompositionBudget.SHARES_A_COUNT_IS_TRIED_AT);
            }
            if (search.spent) {
                refused.add(CompositionBudget.COUNTS_OF_KEYS_TRIED);
            }
            CompositionShortfall rest = search.rest.and(
                    CompositionShortfall.of(refused, unnamed, unheld));
            return search.built.isEmpty() ? search.unbuilt.came(rest, none(nothing))
                    : new TermRealizations.Realization.Built(search.built, rest);
        }

        /** Tries every combination there is, up to the figures. */
        void run() {
            if (wanted.stream().noneMatch(CountsLookedFor::isNone)) {
                counting(0, List.of());
            }
        }

        /** Value {@code at} and those after it counted, beside {@code held} of the ones before. */
        private void counting(int at, List<ObservedValue> held) {
            if (built.size() >= MOST_OFFERED || spent) {
                return;
            }
            if (tried++ >= MOST_COUNTS_OF_KEYS) {
                spent = true;
                return;
            }
            if (at == values.size()) {
                composing(held);
                return;
            }
            long others = held.size() + fewestAfter[at + 1];
            CountsLookedFor counts = wanted.get(at).between(0, most - others);
            for (int often : counts.walkedBeside(others)) {
                counting(at + 1, asOften(values.get(at), often, held));
            }
            cutShort |= counts.someAreLargerBeside(others);
        }

        private void composing(List<ObservedValue> held) {
            CountsLookedFor all = CountsLookedFor.of(List.of()).between(
                    Math.max(fewest, held.size()),
                    Math.min(most, held.size() + (long) beside.size()));
            for (int many : all.walked()) {
                if (tried++ >= MOST_COUNTS_OF_KEYS) {
                    spent = true;
                    return;
                }
                TermRealizations.Realization one = composes.compose(
                        together(held, beside.subList(0, many - held.size())),
                        MOST_OFFERED - built.size());
                if (one instanceof TermRealizations.Realization.Built made) {
                    built.addAll(made.values());
                    rest = rest.and(made.rest());
                    return;
                }
                unbuilt.add(one);
            }
            cutShort |= all.someAreLarger();
        }
    }

    /**
     * The values a count of how often one occurs may be composed with: those the rules leave
     * {@code place}, and where {@code kept} keeps only some occurrences, of them the ones it keeps
     * with the value put to it as the one element of {@code container} — a value chosen to be
     * counted is one the container's elements are kept for. Null where the places the statement
     * turns over at could not be worked out.
     *
     * <p>A value standing beside the one counted is any the rules leave, kept by the statement or
     * not, since a value other than the counted one adds nothing to its count: what this answers
     * where nothing is kept.
     */
    private static List<ObservedValue> valuesToCount(KeptOccurrences kept, ElementRules ofElements,
                                             TermPath container, TermPath place,
                                             Carrier carrier, TypeView view, OfTheType element, Quantities measuring,
                                             SearchRegion within, RuleReadingContext reading,
                                             Set<CompositionCapacity> unheld,
                                             Set<CompositionRepertoire> unnamed,
                                             Set<CompositionBudget> refused) {
        List<Asked> asked = kept == null ? List.of() : List.of(new Asked.SoManyMeeting(
                kept.perElement(), ANY_COUNT, Optional.empty(), Optional.empty()));
        InParts<ObservedValue> values = numbersAt(place, element, asked, ofElements, null,
                measuring, within, Map.of(), MOST_ELEMENTS + 1, unheld, unnamed, refused,
                reading.today(), view, reading);
        return values == null ? null : values.values().stream()
                .filter(each -> kept == null || kept.perElement().at(new AnElementRead(container,
                        place, List.of(each))) instanceof AStatementAtARow.Answer.Holds)
                .filter(each -> element.admits(carrier.placeOf(each)))
                .map(each -> ObservedValue.wrapped(view.wrappers(), each)).toList();
    }

    /** {@code value} held {@code often} times, and {@code others} beside it. */
    private static List<ObservedValue> asOften(ObservedValue value, int often,
                                               List<ObservedValue> others) {
        return together(Collections.nCopies(often, value), others);
    }

    private static List<ObservedValue> together(List<ObservedValue> some,
                                                List<ObservedValue> others) {
        List<ObservedValue> out = new ArrayList<>(some);
        out.addAll(others);
        return Collections.unmodifiableList(out);
    }

    /** {@code values} without those {@code counted}, which are the ones that may stand beside
     *  them. */
    private static List<ObservedValue> valuesBeside(List<ObservedValue> counted, Carrier carrier,
                                                    List<ObservedValue> values) {
        List<Place> those = counted.stream().map(carrier::placeOf).toList();
        return values.stream()
                .filter(each -> those.stream().noneMatch(carrier.placeOf(each)::sameAs)).toList();
    }

    /**
     * The type a value named along an order that is not counted is a value of, so that what is
     * named is one a row can hold.
     *
     * <p>The order knows nothing of the type. Walked from where a run starts nowhere, the first
     * string is the empty one, and a rule giving each label a letter refuses every row holding
     * it; a string the type's rules refuse is no value of the place however it lies along the
     * order. So a value the order names is offered where the type admits it, and inside a run
     * where it admits none of those, strings the type admits there are: first those written for
     * a value of the type wherever it stands, so a row holds the one the other rows hold, then
     * those its rules leave inside the run ({@link Partitions#stringsTheRulesLeave}).
     *
     * @param strings what the type's rules leave its strings, or null where they leave every one
     *                or nothing is known of the type, and every value the order names is offered
     * @param written the strings written for values of the type ({@link Witnesses#stringsOf}),
     *                which its rules admit
     */
    record OfTheType(Partitions.StringsTheRulesLeave strings, List<String> written) {

        OfTheType {
            written = List.copyOf(written);
        }

        /** Nothing known of the type, so every value the order names. */
        static final OfTheType ANY = new OfTheType(null, List.of());

        /** The type {@code view} reads, its rules read by {@code reading}. */
        static OfTheType of(TypeView view, RuleReadingContext reading) {
            Partitions.StringsTheRulesLeave strings = Partitions.stringsTheRulesLeave(view, reading);
            return strings == null ? ANY : new OfTheType(strings,
                    Witnesses.stringsOf(view.declared(), MOST_ELEMENTS + 1, reading).stream()
                            .filter(strings::admits).toList());
        }

        /**
         * The same, where as many different values of it as elements are to be offered: with
         * the strings written for a value of the type offered whatever its rules leave, since
         * the order names one string where nothing bounds it and elements apart at a place hold
         * a different one each.
         */
        static OfTheType manyOf(TypeView view, RuleReadingContext reading) {
            Partitions.StringsTheRulesLeave strings = Partitions.stringsTheRulesLeave(view, reading);
            return new OfTheType(strings,
                    Witnesses.stringsOf(view.declared(), MOST_ELEMENTS + 1, reading).stream()
                            .filter(each -> strings == null || strings.admits(each)).toList());
        }

        /** Whether {@code place} is a value of the type: a string its rules admit, or any place
         *  of an order that holds no strings. */
        boolean admits(Place place) {
            return strings == null || !(place instanceof Text text) || strings.admits(text.at());
        }

        /** Up to {@code many} strings the type admits between {@code low} and {@code high}. */
        List<Place> inside(Endpoint low, Endpoint high, int many) {
            NumericDomain.Bounds run = new NumericDomain.Bounds(low, high);
            List<Place> out = new ArrayList<>();
            for (String each : written) {
                if (out.size() < many && run.admits(Text.of(each))) {
                    out.add(Text.of(each));
                }
            }
            if (strings == null) {
                return out;
            }
            for (String each : strings.inside(low, high, many - out.size())) {
                if (out.stream().noneMatch(Text.of(each)::sameAs)) {
                    out.add(Text.of(each));
                }
            }
            return out;
        }
    }

    /**
     * One thing the elements of the container are asked, and how many of them are to answer it.
     *
     * <p>Two kinds, and one walk over both. How many elements meet a statement is a count; an
     * element standing at a value the row placed there is some element being one of a set. Both
     * are a question each value answers and a number of the elements that answer it, so a container
     * composed for both is composed by sharing elements out among what they answer together.
     */
    sealed interface Asked {

        /** Whether a container with {@code meeting} elements answering this has as many as this
         *  asks. */
        boolean asMany(int meeting);

        /** Where an element's answer to this turns over, with the numbers beside it where {@code
         *  beside} says; null where that could not be worked out. */
        List<TurningPlace<ExactRatio>> turnsAt(NumericTerm element, Map<NumericTerm, Place> beside);

        /** How many totals in a row {@code total} is tried at for an element of whole numbers to
         *  stand where this puts it ({@link AStatementAtARow#remaindersOf}). */
        int remaindersOf(NumericTerm total);

        /** The places an element turns over at, where its values are ordered and not counted, with
         *  the positions beside it where {@code beside} says; null where that could not be worked
         *  out. */
        List<TurningPlace<Place>> placesTurnedAt(NumericTerm element,
                                                 Map<NumericTerm, Place> beside);

        /** Whether a container of {@code values}, read whole as {@code row}, has as many elements
         *  answering this as it asks — for every count the reading leaves, where one was not read. */
        AStatementAtARow.Answer over(TermPath container, List<Place> values,
                                     BorderQuantity.Observation row);

        /**
         * How many this counts among the elements of {@code container} {@code row} holds: the
         * least, and how many more where something could not be read — or null where the walk
         * could not reach the container.
         */
        AStatementAtARow.HowManyAtARow among(TermPath container, BorderQuantity.Observation row);

        /** Whether what an element of {@code container} answers of this may turn on which value
         *  stands at {@code at} inside it ({@link AStatementAtARow#readsTheValueAt}). */
        boolean readsTheValueAt(TermPath container, Quantity.TheValue at);

        /** Whether what an element answers of this may turn on which value stands at {@code at}
         *  in it ({@link AStatementAtARow#turnsOnTheValueAt}). */
        boolean turnsOnTheValueAt(TermPath at);

        /** What an element of {@code container} answers of this turns on, the elements held as
         *  groups under one value at {@code under}, or each on its own where it is null
         *  ({@link AStatementAtARow#turnsOnAmong}). */
        AStatementAtARow.TurnsOn turnsOnAmong(TermPath container, Quantity.TheValue under);

        /**
         * How many elements meet {@code perElement}: one of the counts {@code wanted} holds.
         *
         * @param across the container whose elements each hold one of the containers whose
         *               elements are counted, where those are every element of all of them
         *               ({@link #composeAcross}): what an element turns on is asked of them all
         */
        record SoManyMeeting(AStatementAtARow perElement, LevelRegion wanted,
                             Optional<Quantity.TheValue> differentAt, Optional<TermPath> across)
                implements Asked {

            /** Read the way the row's own reading reads the count: of the elements, or of the
             *  different values they hold where that is what is counted. */
            @Override
            public AStatementAtARow.Answer over(TermPath container, List<Place> values,
                                                BorderQuantity.Observation row) {
                AStatementAtARow.HowManyAtARow counted = among(container, row);
                return counted == null
                        ? new AStatementAtARow.Answer.CouldNotTell(Set.of(ReadingGap.COULD_NOT_WALK))
                        : counted.whether(n -> ExactAnswer.held(asMany(n)));
            }

            /** The elements meeting the statement, or the different values they hold where that
             *  is what is counted — of the one container composed, which is every element there
             *  is where a count is of all the containers inside the elements of another put end
             *  to end ({@link #composeAcross}). */
            @Override
            public AStatementAtARow.HowManyAtARow among(TermPath container,
                                                        BorderQuantity.Observation row) {
                return perElement.howManyIn(container, differentAt, Optional.empty(), row);
            }

            @Override
            public boolean readsTheValueAt(TermPath container, Quantity.TheValue at) {
                return perElement.readsTheValueAt(container, at, across);
            }

            @Override
            public boolean turnsOnTheValueAt(TermPath at) {
                return perElement.turnsOnTheValueAt(at) || differentAt
                        .filter(value -> AStatementAtARow.readAt(value.places(), at)).isPresent();
            }

            @Override
            public AStatementAtARow.TurnsOn turnsOnAmong(TermPath container,
                                                         Quantity.TheValue under) {
                return perElement.turnsOnAmong(container, under, across);
            }

            @Override
            public boolean asMany(int meeting) {
                return wanted.contains(new Level.OfTheQuantity(ExactRatio.of(meeting)));
            }

            @Override
            public List<TurningPlace<ExactRatio>> turnsAt(NumericTerm element,
                                                          Map<NumericTerm, Place> beside) {
                return perElement.turnsAt(element, beside);
            }

            @Override
            public int remaindersOf(NumericTerm total) {
                return perElement.remaindersOf(total);
            }

            @Override
            public List<TurningPlace<Place>> placesTurnedAt(NumericTerm element,
                                                            Map<NumericTerm, Place> beside) {
                return perElement.placesTurnedAt(element, beside);
            }
        }

        /**
         * Some element whose number at {@code at}, a position inside it, stands in {@code set} on
         * the order {@code on} — what a row placing a number inside an element asks, where the
         * elements are chosen among the values each is read at whole.
         */
        record SomeElementAt(TermPath at, NumericSet.OfRuns set, Carrier on) implements Asked {

            /** Whether the element {@code row} is read as holds a number at {@code at} in the
             *  set; failing where it holds nothing there. */
            AStatementAtARow.Answer ofAnElement(BorderQuantity.Observation row) {
                return switch (row.at(at)) {
                    case WalkResult.CouldNotWalk<ObservationAtPoint> _ ->
                            new AStatementAtARow.Answer.CouldNotTell(
                                    Set.of(ReadingGap.COULD_NOT_WALK));
                    case WalkResult.Reached(ObservationAtPoint.Value(ObservedValue value)) -> {
                        Place place = on.placeOf(value);
                        yield place == null
                                ? new AStatementAtARow.Answer.CouldNotTell(
                                        Set.of(ReadingGap.COULD_NOT_WALK))
                                : set.holds(place, on) ? AStatementAtARow.Answer.HOLDS
                                        : AStatementAtARow.Answer.FAILS;
                    }
                    case WalkResult.Reached<ObservationAtPoint> _ -> AStatementAtARow.Answer.FAILS;
                };
            }

            @Override
            public boolean asMany(int meeting) {
                return meeting >= 1;
            }

            @Override
            public AStatementAtARow.Answer over(TermPath container, List<Place> values,
                                                BorderQuantity.Observation row) {
                if (!(row.eachElementOf(container) instanceof WalkResult.Reached<
                        List<BorderQuantity.Observation>>(var elements))) {
                    return new AStatementAtARow.Answer.CouldNotTell(
                            Set.of(ReadingGap.COULD_NOT_WALK));
                }
                for (BorderQuantity.Observation each : elements) {
                    if (ofAnElement(each) instanceof AStatementAtARow.Answer.Holds) {
                        return AStatementAtARow.Answer.HOLDS;
                    }
                }
                return AStatementAtARow.Answer.FAILS;
            }

            /** The elements whose number stands in the set. */
            @Override
            public AStatementAtARow.HowManyAtARow among(TermPath container,
                                                        BorderQuantity.Observation row) {
                if (!(row.eachElementOf(container) instanceof WalkResult.Reached<
                        List<BorderQuantity.Observation>>(var elements))) {
                    return null;
                }
                int meet = 0;
                int unread = 0;
                Set<ReadingGap> why = new LinkedHashSet<>();
                for (BorderQuantity.Observation each : elements) {
                    switch (ofAnElement(each)) {
                        case AStatementAtARow.Answer.Holds _ -> meet++;
                        case AStatementAtARow.Answer.Fails _ -> { }
                        case AStatementAtARow.Answer.CouldNotTell(var stopped) -> {
                            unread++;
                            why.addAll(stopped);
                        }
                    }
                }
                return new AStatementAtARow.HowManyAtARow(meet, unread, why);
            }

            /** Where what reads the number this asks of reads the value
             *  ({@link Quantity.TheValue#isReadAlong}). */
            @Override
            public boolean readsTheValueAt(TermPath container, Quantity.TheValue place) {
                return place.isReadAlong(at);
            }

            @Override
            public boolean turnsOnTheValueAt(TermPath place) {
                return at.standsAtOrUnder(place);
            }

            /** A number at one place inside the element. */
            @Override
            public AStatementAtARow.TurnsOn turnsOnAmong(TermPath container,
                                                         Quantity.TheValue under) {
                return AStatementAtARow.TurnsOn.THE_ELEMENT;
            }

            /** A value asked at an element reads no total. */
            @Override
            public int remaindersOf(NumericTerm total) {
                return 1;
            }

            /** Where standing in the set turns over, which the set says
             *  ({@link NumericSet.OfRuns#turnsAt}), for the value this is about: what is taken of
             *  it stands on an order of its own, where the set says nothing. */
            @Override
            public List<TurningPlace<ExactRatio>> turnsAt(NumericTerm element,
                                                          Map<NumericTerm, Place> beside) {
                return isAbout(element)
                        ? set.turnsAt().stream().map(turn -> new TurningPlace<>(
                                Count.number(turn.at()).exactly(), turn.holding())).toList()
                        : List.of();
            }

            /** The same on an order with no numbers, where the places are the answer. */
            @Override
            public List<TurningPlace<Place>> placesTurnedAt(NumericTerm element,
                                                            Map<NumericTerm, Place> beside) {
                return isAbout(element) ? set.turnsAt() : List.of();
            }

            private boolean isAbout(NumericTerm element) {
                return element instanceof NumericTerm.ValueOf(TermPath of) && of.equals(at);
            }
        }
    }

    /**
     * The numbers {@code asked} reads that are one number of the row and no number of
     * {@code container} as a whole, each at the one value the region leaves it at; a number the
     * region leaves at more or none is not among them.
     *
     * <p>One number of the row is what stands beside every element alike
     * ({@link NumbersOfTheWhole#oneNumberOfTheRow}): an input outside every container, or what
     * another container comes to. What is of this container as a whole is fixed with its elements
     * ({@link ContainerAsAWhole}) and does not stand beside them. A row of the container alone
     * holds none of these, so it is read holding them where they were fixed
     * ({@link #withNumbersBeside}).
     */
    static Map<NumericTerm, Place> settledOutside(List<Asked> asked, TermPath container,
                                                  SearchRegion within) {
        Map<NumericTerm, Place> out = new LinkedHashMap<>();
        for (Asked one : asked) {
            if (!(one instanceof Asked.SoManyMeeting(AStatementAtARow perElement, _, _, _))) {
                continue;
            }
            for (NumericTerm term : perElement.numbers()) {
                if (!NumbersOfTheWhole.standsBeside(term, container)) {
                    continue;
                }
                Place at = settled(within, term);
                if (at != null) {
                    out.put(term, at);
                }
            }
        }
        return out;
    }

    /**
     * The values an element of a container is chosen among, listed holding one value of a place at
     * a time.
     *
     * @param values how many values the place is chosen at, whichever elements hold them
     * @param first  the listing holding the first of them
     * @param under  the listing holding any of them, by its place among them, null where none is
     * @param apart  whether which elements there are turns on the value they are listed holding: a
     *               clause of the element ties it to the rest of the element, or not every case
     *               an element may be holds every one of them
     */
    private record ListedByValue(int values, ElementValues first,
                                 IntFunction<ValuesOfAnElement.Listed> under, boolean apart) {

        /** Whether an element is listed at all, holding whichever value. */
        boolean listsSome() {
            return !first.listed().values().isEmpty() || (apart && IntStream.range(1, values)
                    .mapToObj(under).anyMatch(each -> each != null && each.inParts().size() > 0));
        }
    }

    /**
     * Which values the places a value is held at may hold, each place the ones its own rules leave
     * it: a value of an element of several cases is one of any of theirs, and is held by an
     * element of the cases whose place may hold it and of no other.
     */
    private static final class HeldWhere {

        private final Map<TermPath, Map<WhichValue, ObservedValue>> at = new HashMap<>();
        private final Set<WhichValue> every = new LinkedHashSet<>();

        /** {@code there}, the values chosen at {@code place}, each once. */
        void add(TermPath place, List<ObservedValue> there,
                 Function<ObservedValue, WhichValue> which) {
            Map<WhichValue, ObservedValue> held = at.computeIfAbsent(place, _ -> new HashMap<>());
            for (ObservedValue each : there) {
                WhichValue one = which.apply(each);
                held.putIfAbsent(one, each);
                every.add(one);
            }
        }

        /** The values any of the places may hold, in the order they were met. */
        List<WhichValue> values() {
            return List.copyOf(every);
        }

        /** Whether every one of the places may hold every one of the values. */
        boolean everywhere() {
            return at.values().stream().allMatch(held -> held.size() == every.size());
        }

        /** {@code value} as {@code place} holds it, and nothing where it may not. */
        InParts<ObservedValue> holding(TermPath place, WhichValue value) {
            ObservedValue held = at.getOrDefault(place, Map.of()).get(value);
            return InParts.eachOfItsOwn(held == null ? List.of() : List.of(held));
        }
    }

    /** Whether which value stands at a place in an element is anything to what is asked of the
     *  elements: to one of {@code asked}, to a total of them, or to which value is told from
     *  which at {@code apartAt}, where that is not null. */
    private static Predicate<TermPath> turnsOn(List<Asked> asked,
                                               List<ContainerAsAWhole.ATotal> totals,
                                               Quantity.TheValue apartAt) {
        return at -> asked.stream().anyMatch(each -> each.turnsOnTheValueAt(at))
                || totals.stream().anyMatch(each ->
                        AStatementAtARow.readAt(each.term().placesReadOff(), at))
                || (apartAt != null && AStatementAtARow.readAt(apartAt.places(), at));
    }

    /** The values a number inside an element is listed at, values of {@code kind}: {@code each}
     *  of every part of it, or null where none are chosen there ({@link #numbersAt}). */
    private interface NumbersListed {

        InParts<ObservedValue> at(TermPath at, TypeView part, OfTheType kind, int each);
    }

    /**
     * The values of the element of {@code container}, of type {@code element}, listed holding one
     * value at {@code place} at a time — or null where some part has no values to choose among.
     *
     * <p>Each number is chosen at what {@code chosenAt} says, and {@code place} holds one of the
     * values listed there for each listing, whatever kind of part it is; the elements of each are
     * in parts by the places {@code asked} says something turns on. The listings are alike but for
     * that one value, so an element of one stands where the same element of another does — but
     * where a clause ties that value to the rest of the element, which leaves each listing elements
     * of its own. A number is listed at {@code each} values of every part of it, and one that the
     * values at {@code place} are made of at as many as a container has elements, which is how many
     * of those may have to differ. Where the element's case chooses the place, the value is held at
     * the place of each case, so the values are those of any of them, and an element is listed
     * holding one where its own case may ({@link HeldWhere}).
     */
    private static ListedByValue listedByValue(
            TermPath container, Type element, RuleReadingContext reading, ElementRules ofElements,
            Quantity.TheValue place, Predicate<TermPath> asked,
            int each, NumbersListed chosenAt) {
        List<TermPath> heldAt = place == null ? List.of() : place.heldAt();
        HeldWhere held = new HeldWhere();
        // What a part is chosen at is the same whichever listing it is for, and is worked out once.
        Map<TermPath, Optional<InParts<ObservedValue>>> chosen = new HashMap<>();
        BiFunction<TermPath, TypeView, InParts<ObservedValue>> numbers = (at, part) -> {
            Optional<InParts<ObservedValue>> known = chosen.get(at);
            if (known == null) {
                boolean ofTheValues = heldAt.stream().anyMatch(at::isAtOrUnder);
                known = Optional.ofNullable(chosenAt.at(at, part,
                        ofTheValues ? OfTheType.manyOf(part, reading) : OfTheType.of(part, reading),
                        ofTheValues ? MOST_ELEMENTS : each));
                chosen.put(at, known);
            }
            return known.orElse(null);
        };
        ElementValues first = ElementValues.of(container, element, reading, ofElements, asked,
                numbers, (at, read, every) -> {
                    if (!heldAt.contains(at)) {
                        return every.get();
                    }
                    InParts<ObservedValue> there = every.get();
                    if (there == null) {
                        return null;
                    }
                    held.add(at, there.values(), one -> reading.source().whichValue(one,
                            read.declared()));
                    return held.every.isEmpty() ? there
                            : held.holding(at, held.every.iterator().next());
                });
        if (first == null) {
            return null;
        }
        List<WhichValue> values = held.values();
        return new ListedByValue(values.size(), first, value -> {
            if (value == 0) {
                return first.listed();
            }
            ElementValues holdingIt = ElementValues.of(container, element, reading, ofElements,
                    asked, numbers, (at, _, every) -> heldAt.contains(at)
                            ? held.holding(at, values.get(value)) : every.get());
            return holdingIt == null ? null : holdingIt.listed();
        }, place != null && (!held.everywhere() || ofElements.tieTheValueAt(container, place)));
    }

    /**
     * A group of the elements of a container under one value at the place whose different values
     * are counted: which value, as its place among those the place is chosen at, and, for each
     * element it holds, which part of the elements listed holding that value the element is of.
     * Which of the part it is, is nothing to what the group answers, and is chosen where the
     * elements beside it are known ({@link ElementsSideBySide}).
     */
    private record HeldUnder(int value, List<Integer> ofParts) {

        HeldUnder {
            ofParts = List.copyOf(ofParts);
        }
    }

    /**
     * The groups of the elements of a container under one value at the place whose different
     * values are counted, and the containers drawn of them.
     *
     * <p>What one group is to a count is what a row holding it alone has of it. How many different
     * values meet a statement is one or none — the value is counted or not, whatever the statement
     * is asked of — and how many elements meet one is how many of the group's do. So a container of
     * several groups, no two under one value, has of every count what they have between them, and
     * the sharings count it that way ({@link Sharing}).
     *
     * <p>Which value a group is under is apart from what its elements are: the elements are
     * listed holding one value at the place, and a group drawn under another is the same elements
     * listed holding that one. Where nothing asked reads the value itself — only which elements
     * hold one value, as how often it occurs and what they come to do — a group answers alike
     * under every value, so the groups are listed under the first and a container draws each
     * under a value of its own. Where something does, they are listed under each value, and which
     * group takes which value is a matching.
     */
    private static final class UnderEachValue {

        private final int values;
        private final IntFunction<ValuesOfAnElement.Listed> listedUnder;
        private final Map<Integer, List<List<ObservedValue>>> listed = new HashMap<>();
        /** The values the figure stopped the listing under. */
        private final Set<Integer> cut = new HashSet<>();
        private final boolean alike;
        private final boolean byItsElements;
        private Groups<HeldUnder> groups;
        private final List<Set<Integer>> under = new ArrayList<>();

        private UnderEachValue(int values, IntFunction<ValuesOfAnElement.Listed> listedUnder,
                               boolean alike, boolean byItsElements) {
            this.values = values;
            this.listedUnder = listedUnder;
            this.alike = alike;
            this.byItsElements = byItsElements;
        }

        /**
         * Every group of the elements listed under one of the values of {@code byValue}, by what each
         * comes to of every one of {@code asked}, without those a count asking for none of what
         * they meet rules out: those holding one element first, then two, and so on — no more of
         * them than the values an element is chosen among, which is the figure put in
         * {@code refused} where it stops the listing. A group a count could not be read at is in
         * none, and what kept it out is said.
         *
         * @param once no element is held twice, which elements their rules keep apart are not
         */
        static UnderEachValue of(ListedByValue byValue,
                                 Function<List<ObservedValue>, BorderQuantity.Observation> holding,
                                 TermPath container, Quantity.TheValue at, List<Asked> asked,
                                 boolean once, Set<CompositionBudget> refused) {
            int values = byValue.values();
            boolean alike = !byValue.apart()
                    && asked.stream().noneMatch(each -> each.readsTheValueAt(container, at));
            boolean byItsElements = readOffItsElements(asked, container, at);
            UnderEachValue out = new UnderEachValue(values, byValue.under(), alike, byItsElements);
            Groups<HeldUnder> every = Groups.none();
            // What each listed element comes to alone, by the value it is listed under: read once
            // and put together for every group holding it, where that is what a group comes to.
            Map<Integer, List<AStatementAtARow.HowManyAtARow[]>> alone = new HashMap<>();
            Map<Integer, Sharing> sharings = new HashMap<>();
            Tries left = new Tries(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG.maximum());
            listing:
            for (int size = 1; size <= MOST_ELEMENTS; size++) {
                boolean some = false;
                for (int value = 0; value < (alike ? Math.min(values, 1) : values); value++) {
                    List<List<ObservedValue>> parts = out.parts(value);
                    if (out.cut.contains(value)) {
                        refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG);
                    }
                    int under = value;
                    List<AStatementAtARow.HowManyAtARow[]> each = !byItsElements ? null
                            : alone.computeIfAbsent(value, _ -> eachAlone(
                                    parts.stream().map(List::getFirst).toList(), holding,
                                    container, asked));
                    Sharing sharing = sharings.computeIfAbsent(value, _ -> new Sharing(
                            Groups.ofOneEach(parts.size()), List.of(), List.of(), List.of(),
                            part -> once ? parts.get(part).size() : MOST_ELEMENTS, left));
                    // A choice was turned away for the figure, which is the one thing that does.
                    if (!sharing.each(size, share -> {
                        HeldUnder group = new HeldUnder(under, eachAsOften(share));
                        if (byItsElements) {
                            addOfItsElements(every, group, each, asked);
                        } else {
                            add(every, group, holding.apply(group.ofParts().stream()
                                    .map(part -> parts.get(part).getFirst()).toList()),
                                    container, asked);
                        }
                        return true;
                    })) {
                        refused.add(CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG);
                        break listing;
                    }
                    some |= sharing.hasRoomFor(size);
                }
                if (!some) {
                    break;
                }
            }
            out.groups = every.keptBy(asked);
            for (List<HeldUnder> kind : out.groups.values()) {
                Set<Integer> held = new LinkedHashSet<>();
                kind.forEach(each -> held.add(each.value()));
                out.under.add(held);
            }
            return out;
        }

        /** The groups, by what each comes to of every count. */
        Groups<HeldUnder> groups() {
            return groups;
        }

        /** How many groups of the {@code kind}-th kind one container may hold: one under each
         *  value they may be drawn under. */
        int capacity(int kind) {
            return alike ? values : under.get(kind).size();
        }

        /**
         * The elements listed holding the value at its place among those the place is chosen at,
         * in parts whose elements are one to what a group comes to. Where that is what each of its
         * elements comes to alone, elements that answer alike are; where it is not, each element
         * is a part of its own.
         */
        private List<List<ObservedValue>> parts(int value) {
            return listed.computeIfAbsent(value, v -> {
                ValuesOfAnElement.Listed under = listedUnder.apply(v);
                if (under != null && !under.all()) {
                    cut.add(v);
                }
                InParts<ObservedValue> there =
                        under == null ? new InParts<>(List.of()) : under.inParts();
                return (byItsElements ? there : InParts.eachOfItsOwn(there.values())).parts()
                        .stream().map(InParts.Part::values).toList();
            });
        }

        /** {@code group}, which {@code row} holds alone, put with those coming to what it does
         *  of every count, or in none where one could not be read. */
        private static void add(Groups<HeldUnder> into, HeldUnder group,
                                BorderQuantity.Observation row, TermPath container,
                                List<Asked> asked) {
            int[] counted = new int[asked.size()];
            for (int i = 0; i < asked.size(); i++) {
                AStatementAtARow.HowManyAtARow read = asked.get(i).among(container, row);
                if (read == null) {
                    into.unread().add(ReadingGap.COULD_NOT_WALK);
                    return;
                }
                if (read.unread() > 0) {
                    into.unread().addAll(read.why());
                    return;
                }
                counted[i] = read.meet();
            }
            into.add(group, group.ofParts().size(), counted);
        }

        /**
         * Whether what a group of the elements of {@code container} under one value at {@code at}
         * comes to of every one of {@code asked} is what its elements come to alone, put together:
         * what each element answers turns on the element alone, and every count is of the
         * elements meeting a statement or of the different values at {@code at} they hold — one
         * value for the whole group, held where some element of it meets the statement.
         */
        private static boolean readOffItsElements(List<Asked> asked, TermPath container,
                                                  Quantity.TheValue at) {
            for (Asked each : asked) {
                if (each.turnsOnAmong(container, at) != AStatementAtARow.TurnsOn.THE_ELEMENT) {
                    return false;
                }
                if (each instanceof Asked.SoManyMeeting(var _, var _,
                        Optional<Quantity.TheValue> differentAt, var _)
                        && differentAt.isPresent() && !differentAt.get().equals(at)) {
                    return false;
                }
            }
            return true;
        }

        /** What each of {@code of} comes to of every one of {@code asked}, read at a row holding
         *  it alone — null where the walk could not reach the container. */
        private static List<AStatementAtARow.HowManyAtARow[]> eachAlone(
                List<ObservedValue> of,
                Function<List<ObservedValue>, BorderQuantity.Observation> holding,
                TermPath container, List<Asked> asked) {
            List<AStatementAtARow.HowManyAtARow[]> out = new ArrayList<>();
            for (ObservedValue element : of) {
                BorderQuantity.Observation row = holding.apply(List.of(element));
                AStatementAtARow.HowManyAtARow[] read =
                        new AStatementAtARow.HowManyAtARow[asked.size()];
                for (int i = 0; i < asked.size(); i++) {
                    read[i] = asked.get(i).among(container, row);
                }
                out.add(read);
            }
            return out;
        }

        /**
         * {@code group} put with those coming to what it does of every count, as its elements
         * come to it alone ({@link #readOffItsElements}): as many as meet a statement, or one value
         * where some element meets it and none where none does — or in none where one could not
         * be read.
         */
        private static void addOfItsElements(Groups<HeldUnder> into, HeldUnder group,
                                             List<AStatementAtARow.HowManyAtARow[]> alone,
                                             List<Asked> asked) {
            int[] counted = new int[asked.size()];
            for (int i = 0; i < asked.size(); i++) {
                boolean ofTheValue = asked.get(i) instanceof Asked.SoManyMeeting(var _, var _,
                        Optional<Quantity.TheValue> differentAt, var _) && differentAt.isPresent();
                int meet = 0;
                int unread = 0;
                Set<ReadingGap> why = new LinkedHashSet<>();
                for (int one : group.ofParts()) {
                    AStatementAtARow.HowManyAtARow read = alone.get(one)[i];
                    if (read == null) {
                        into.unread().add(ReadingGap.COULD_NOT_WALK);
                        return;
                    }
                    meet = ofTheValue ? Math.max(meet, read.meet()) : meet + read.meet();
                    unread = ofTheValue ? Math.max(unread, read.unread()) : unread + read.unread();
                    why.addAll(read.why());
                }
                if (ofTheValue && meet > 0) {
                    unread = 0;
                }
                if (unread > 0) {
                    into.unread().addAll(why);
                    return;
                }
                counted[i] = meet;
            }
            into.add(group, group.ofParts().size(), counted);
        }

        /**
         * What the elements of a group for each of {@code kinds}, of one of the kinds listed for
         * it, are chosen among, no two of the groups under one value — or null where no choice of
         * values is that.
         *
         * <p>Which group takes which value is a matching of the groups asked for to the values
         * their kinds hold groups under, found by turning a value over to another group where the
         * one holding it can take another: a value taken first by a kind that could have taken
         * others is no reason a kind holding only that value goes without. Each group is drawn
         * under the value matched to it first. Where some elements cannot stand beside others, the
         * values and the elements are one choice, and every other value it may be under is a way
         * to draw it too. So it is where elements are moved, which start from any that answers as
         * they do; but where a group answers alike under every value, being moved takes it to the
         * others, and the value matched is the only one it is drawn under.
         *
         * @param tellsElementsApart whether some elements cannot stand beside others; where any
         *                           may and none is moved, the first way drawn is the only one
         * @param moved              whether the elements are moved from where they are drawn
         */
        List<ElementsSideBySide.InOneOf> drawn(List<List<Integer>> kinds,
                                               boolean tellsElementsApart, boolean moved) {
            boolean underEvery = tellsElementsApart || (moved && !alike);
            List<Set<Integer>> mayBe = kinds.stream().map(this::valuesOf).toList();
            Map<Integer, Integer> takenBy = new HashMap<>();
            for (int slot = 0; slot < kinds.size(); slot++) {
                if (!matched(slot, mayBe, takenBy, new HashSet<>())) {
                    return null;
                }
            }
            int[] valueOf = new int[kinds.size()];
            takenBy.forEach((value, slot) -> valueOf[slot] = value);
            List<ElementsSideBySide.InOneOf> out = new ArrayList<>();
            for (int slot = 0; slot < kinds.size(); slot++) {
                List<Integer> of = kinds.get(slot);
                int matched = valueOf[slot];
                Set<Integer> others = mayBe.get(slot);
                out.add(new ElementsSideBySide.InOneOf(!underEvery
                        ? waysUnder(matched, of).limit(moved ? Long.MAX_VALUE : 1).toList()
                        : () -> Stream.concat(Stream.of(matched),
                                        others.stream().filter(value -> value != matched))
                                .flatMap(value -> waysUnder(value, of)).iterator()));
            }
            return Collections.unmodifiableList(out);
        }

        /** The values a group of one of {@code kinds} may be drawn under. */
        private Set<Integer> valuesOf(List<Integer> kinds) {
            Set<Integer> out = new LinkedHashSet<>();
            for (int kind : kinds) {
                out.addAll(alike ? IntStream.range(0, values).boxed().toList() : under.get(kind));
            }
            return Collections.unmodifiableSet(out);
        }

        /** The groups of one of {@code kinds} drawn under {@code value}. */
        private Stream<ElementsSideBySide.Way> waysUnder(int value, List<Integer> kinds) {
            List<List<ObservedValue>> parts = parts(value);
            // Listed under another value, the elements are in the parts they were in under the
            // first: only the value differs, and a listing that came out otherwise is drawn from
            // none.
            if (alike && parts.size() != parts(0).size()) {
                return Stream.empty();
            }
            return kinds.stream().flatMap(kind -> groups.values().get(kind).stream())
                    .filter(each -> alike || each.value() == value)
                    .map(each -> new ElementsSideBySide.Way(value,
                            each.ofParts().stream().map(parts::get).toList()));
        }

        private static boolean matched(int slot, List<Set<Integer>> mayBe,
                                       Map<Integer, Integer> takenBy, Set<Integer> tried) {
            for (int value : mayBe.get(slot)) {
                if (!takenBy.containsKey(value)) {
                    takenBy.put(value, slot);
                    return true;
                }
            }
            for (int value : mayBe.get(slot)) {
                if (tried.add(value) && matched(takenBy.get(value), mayBe, takenBy, tried)) {
                    takenBy.put(value, slot);
                    return true;
                }
            }
            return false;
        }
    }

    /** {@code row}, holding {@code beside} where there is any: a row asked once for each way the
     *  elements are shared out is not wrapped for nothing. */
    static BorderQuantity.Observation withNumbersBeside(
            BorderQuantity.Observation row, Map<NumericTerm, Place> beside) {
        return beside.isEmpty() ? row : new WithNumbersBeside(row, beside);
    }

    /**
     * A row holding the numbers beside its elements at the places they were fixed at, which a row
     * of the container alone does not hold ({@link BorderQuantity.Observation#fixedAt}).
     */
    private record WithNumbersBeside(BorderQuantity.Observation holding,
                                     Map<NumericTerm, Place> beside)
            implements BorderQuantity.Observation {

        @Override
        public WalkResult<ObservationAtPoint> at(TermPath path) {
            return holding.at(path);
        }

        @Override
        public WhichValue whichStandsAt(TermPath path, ObservedValue observed) {
            return holding.whichStandsAt(path, observed);
        }

        @Override
        public Place fixedAt(NumericTerm term) {
            Place fixed = beside.get(term);
            return fixed != null ? fixed : holding.fixedAt(term);
        }

        @Override
        public WalkResult<List<ObservedValue>> everyValueAt(TermPath path) {
            return holding.everyValueAt(path);
        }

        @Override
        public WalkResult<List<BorderQuantity.Observation>> eachElementOf(TermPath of) {
            return switch (holding.eachElementOf(of)) {
                case WalkResult.CouldNotWalk<List<BorderQuantity.Observation>> _ ->
                        WalkResult.couldNotWalk();
                case WalkResult.Reached<List<BorderQuantity.Observation>>(var elements) ->
                        WalkResult.reached(elements.stream()
                                .<BorderQuantity.Observation>map(each ->
                                        new WithNumbersBeside(each, beside))
                                .toList());
            };
        }
    }

    /** The one place the region leaves {@code term} at, or null where it leaves more or none. */
    static Place settled(SearchRegion within, NumericTerm term) {
        NumericDomain.Bounds run =
                NumericDomain.FormProjection.runLeftBy(within.projectionOf(term));
        return run == null ? null : run.onePlace();
    }

    /**
     * Values of the element inside {@code run}, by the part each is of: those of each of the parts
     * {@code turns} part it into ({@link #partsAlong}), as {@link #valuesOfEach} takes them.
     */
    static InParts<Place> valuesAlong(Carrier carrier, NumericDomain.Bounds run,
                                      List<ExactRatio> turns, int each, UsualPlace usual,
                                      Set<CompositionCapacity> unheld,
                                      Set<CompositionRepertoire> unnamed) {
        return valuesOfEach(carrier, partsAlong(carrier, run, turns, unheld), each, usual,
                unnamed);
    }

    /**
     * Values of each of {@code parts}, the parts of one run: the one place of a part that is one,
     * and up to {@code each} different values of every other.
     *
     * <p>Where relations part the run, nearest the place each part is bounded by, which is the value
     * beside the line an author would write ({@link #walked}). Where none does, the run is the
     * values an element may hold and there is no line to be beside: the values standing for it are
     * the ones near where the values are usually near ({@link #standingIn}).
     *
     * @param usual where the values are usually near, which a run no relation parts stands near
     *              and a part left open on the side it is entered from is walked from
     */
    private static InParts<Place> valuesOfEach(Carrier carrier, List<NumericDomain.Bounds> parts,
                                               int each, UsualPlace usual,
                                               Set<CompositionRepertoire> unnamed) {
        List<List<Place>> out = new ArrayList<>();
        for (NumericDomain.Bounds part : parts) {
            Place turn = part.onePlace();
            if (turn != null) {
                out.add(List.of(turn));
            } else if (parts.size() == 1) {
                out.add(standingIn(carrier, part.min(), part.max(), each, usual, unnamed));
            } else {
                out.add(walked(carrier, part.min(), part.max(), each, usual, unnamed));
            }
        }
        return InParts.of(out);
    }

    /**
     * What the places {@code turns} part {@code run} into, in order: each place among them a value
     * of {@code carrier} can be, and every run between two of them and past the last.
     *
     * <p>Every value of a part answers every relation that turns at these places the same way, so a
     * value of each part is every way a value of the run answers them. Whoever chooses elements for
     * a statement chooses one of each part, whether the number parted is the element's own or one
     * taken of it.
     *
     * <p>Where a relation turns is a number and not always a value: {@code 3 * x > 1} turns at a
     * third, which no element is. The run is parted at the exact places it turns at inside it, and
     * at none outside it. Only then is a part written as decimals ({@link #inward}), and only
     * inward, so no value is dropped from a part and none from beside it is let in.
     */
    private static List<NumericDomain.Bounds> partsAlong(Carrier carrier, NumericDomain.Bounds run,
                                                         List<ExactRatio> turns,
                                                         Set<CompositionCapacity> unheld) {
        ExactEnd low = ExactEnd.of(run.min());
        ExactEnd high = ExactEnd.of(run.max());
        List<ExactRatio> inside = turns.stream().distinct().sorted()
                .filter(turn -> (low == null || low.leavesAbove(turn))
                        && (high == null || high.leavesBelow(turn)))
                .toList();
        List<NumericDomain.Bounds> out = new ArrayList<>();
        ExactEnd from = low;
        for (int i = 0; i <= inside.size(); i++) {
            ExactEnd to = high;
            if (i < inside.size()) {
                switch (Count.written(inside.get(i))) {
                    case ExactAnswer.Held<Optional<Count>>(Optional<Count> written) ->
                            to = new ExactEnd(inside.get(i), false,
                                    written.map(Endpoint::exclusive).orElse(null));
                    // A place the host had no room to write out still parts the run there, as an
                    // end no decimal is known to be; the value it may be is a number not held and
                    // is said.
                    case ExactAnswer.Unheld<Optional<Count>>(UnheldNumber why) -> {
                        to = new ExactEnd(inside.get(i), false, null);
                        unheld.add(new CompositionCapacity(
                                CompositionCapacity.Where.PLACES_AN_ELEMENT_TURNS_AT, why));
                    }
                }
            }
            switch (inward(from, to)) {
                case Part.Between(Endpoint lo, Endpoint hi) ->
                        out.add(new NumericDomain.Bounds(lo, hi));
                case Part.Empty _ -> { }
                // A part this could not write leaves its values unoffered, which is a number not
                // held and is said.
                case Part.NotWorkedOut(UnheldNumber why) -> unheld.add(new CompositionCapacity(
                        CompositionCapacity.Where.PLACES_AN_ELEMENT_TURNS_AT, why));
            }
            if (i < inside.size()) {
                if (to.written() != null) {
                    Place value = carrier.onTheGrid(to.written().at());
                    if (value != null) {
                        out.add(new NumericDomain.Bounds(Endpoint.inclusive(value),
                                Endpoint.inclusive(value)));
                    }
                }
                from = to;
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Values of an element inside {@code run}, for an order that is not counted: each place a
     * relation turns at that the run holds, and up to {@code each} different values from every run
     * between two of them and past the last, each of these a part.
     *
     * <p>No arithmetic parts the run here, since there is no distance between two values of the
     * order. A place a relation turns at is a value and the run between two of them is walked from
     * the carrier, which names a value inside it where there is one.
     */
    static InParts<Place> valuesAlongAnOrder(Carrier carrier, NumericDomain.Bounds run,
                                             List<Place> turns, int each, OfTheType element,
                                             Set<CompositionRepertoire> unnamed) {
        List<Place> inside = new ArrayList<>();
        for (Place turn : turns) {
            if (run.admits(turn) && inside.stream().noneMatch(turn::sameAs)) {
                inside.add(turn);
            }
        }
        inside.sort(Place::compareTo);
        List<List<Place>> out = new ArrayList<>();
        Endpoint from = run.min();
        for (Place turn : inside) {
            out.add(admitted(carrier, from, Endpoint.exclusive(turn), each, element, unnamed));
            // A place the type refuses still parts the run, and is no value to offer.
            if (element.admits(turn)) {
                out.add(List.of(turn));
            }
            from = Endpoint.exclusive(turn);
        }
        out.add(admitted(carrier, from, run.max(), each, element, unnamed));
        return InParts.of(out);
    }

    /**
     * Up to {@code each} values of {@code element} from {@code low} to {@code high} along an order
     * that is not counted: those the order names there that the type admits, then, short of that
     * many, ones the type admits there. A part the order names nothing in is said only where
     * nothing is offered in it.
     */
    private static List<Place> admitted(Carrier carrier, Endpoint low, Endpoint high, int each,
                                        OfTheType element, Set<CompositionRepertoire> unnamed) {
        Set<CompositionRepertoire> named = EnumSet.noneOf(CompositionRepertoire.class);
        // An order that does not count, which a string's is: no place on it is usually near.
        List<Place> out = new ArrayList<>(walked(carrier, low, high, each, UsualPlace.NONE, named)
                .stream()
                .filter(element::admits).toList());
        if (out.size() < each) {
            for (Place more : element.inside(low, high, each)) {
                if (out.size() < each && out.stream().noneMatch(more::sameAs)) {
                    out.add(more);
                }
            }
        }
        if (out.isEmpty()) {
            unnamed.addAll(named);
        }
        return out;
    }

    /**
     * One end of a part of a run, at the exact number it is; a missing end is none.
     *
     * @param at        where the part ends
     * @param inclusive whether a value at {@code at} is in the part
     * @param written   the end as a decimal, where one is {@code at}; null where none is
     */
    private record ExactEnd(ExactRatio at, boolean inclusive, Endpoint written) {

        static ExactEnd of(Endpoint end) {
            return end == null ? null
                    : new ExactEnd(Count.number(end.at()).exactly(), end.inclusive(), end);
        }

        /** Whether this, as a lower end, leaves {@code turn} inside. */
        boolean leavesAbove(ExactRatio turn) {
            int compared = at.compareTo(turn);
            return compared < 0 || (compared == 0 && inclusive);
        }

        /** Whether this, as an upper end, leaves {@code turn} inside. */
        boolean leavesBelow(ExactRatio turn) {
            int compared = at.compareTo(turn);
            return compared > 0 || (compared == 0 && inclusive);
        }
    }

    /** A part of a run between two exact ends, as the decimals it is walked between. */
    private sealed interface Part {

        /** Walked between these; either may be missing. */
        record Between(Endpoint low, Endpoint high) implements Part {}

        /** Nothing is between the ends. */
        record Empty() implements Part {}

        /** The ends could not be written, for this. */
        record NotWorkedOut(UnheldNumber why) implements Part {}
    }

    /**
     * The part between {@code low} and {@code high}, with each end that no decimal is moved inward
     * to the nearest decimal at as many places as the part is narrow, and held there.
     *
     * <p>An end that is a decimal stays where it is, as open or closed as it was, and a part whose
     * ends both are is walked between them with no arithmetic at all — however few places apart
     * they stand. Only an end no decimal is asks how wide the part is: as many places as the width
     * stands above ten to the minus of ({@link ExactRatio#placesItStandsAbove}), so one step of the
     * last place is less than the part is wide, a decimal stands in it, and every decimal between
     * the moved ends is one of the part's. That count is read off the width's order, and the end is
     * rounded by {@link ExactRatio#asDecimal}; neither forms a number as large as the count says.
     */
    private static Part inward(ExactEnd low, ExactEnd high) {
        boolean lowWritten = low == null || low.written() != null;
        boolean highWritten = high == null || high.written() != null;
        if (lowWritten && highWritten) {
            return new Part.Between(low == null ? null : low.written(),
                    high == null ? null : high.written());
        }
        int places = 1;
        if (low != null && high != null) {
            switch (high.at().minus(low.at())) {
                case ExactAnswer.Held<ExactRatio>(ExactRatio width) -> {
                    // One end is no decimal, so the part holds a single place only where that end
                    // is closed, and no end that no decimal is ever is.
                    if (width.signum() <= 0) {
                        return new Part.Empty();
                    }
                    OptionalInt standsAbove = width.placesItStandsAbove();
                    if (standsAbove.isEmpty()) {
                        return new Part.NotWorkedOut(UnheldNumber.MORE_ROOM_COULD_ANSWER);
                    }
                    places = standsAbove.getAsInt();
                }
                case ExactAnswer.Unheld<ExactRatio>(UnheldNumber why) -> {
                    return new Part.NotWorkedOut(why);
                }
            }
        }
        ExactAnswer<Endpoint> lo = lowWritten ? null : roundedIn(low, places, RoundingMode.CEILING);
        ExactAnswer<Endpoint> hi = highWritten ? null : roundedIn(high, places, RoundingMode.FLOOR);
        for (ExactAnswer<Endpoint> end : Arrays.asList(lo, hi)) {
            if (end instanceof ExactAnswer.Unheld<Endpoint>(UnheldNumber why)) {
                return new Part.NotWorkedOut(why);
            }
        }
        return new Part.Between(lo == null ? (low == null ? null : low.written()) : lo.orNull(),
                hi == null ? (high == null ? null : high.written()) : hi.orNull());
    }

    /** {@code end}, which no decimal is known to be, as the decimal at {@code places} on the side of
     *  it {@code towards} says — inside the part, and so held, unless that decimal is the end
     *  itself, which is then as open or closed as the end. */
    private static ExactAnswer<Endpoint> roundedIn(ExactEnd end, int places, RoundingMode towards) {
        return end.at().asDecimal(towards, places).map(at -> {
            Count count = Count.of(at);
            return count.exactly().compareTo(end.at()) == 0
                    ? new Endpoint(count, end.inclusive()) : Endpoint.inclusive(count);
        });
    }

    /**
     * Up to {@code each} different values of a part of a run between two places a relation turns
     * at, from the end there is: the value beside the line an author would write
     * ({@link Carrier#somethingInside}).
     *
     * <p>Or from where the value is usually near, where the side the part is entered from is one
     * nobody drew: the dates of a part open below are today's and those either side of it, above
     * before below, as every outward walk here takes them. Walked one way only from there, a part
     * whose far end is before today would give up today's nearest date and nothing else.
     *
     * <p>A run that holds a value and of which the carrier named none is put in {@code unnamed}:
     * a string above every string a rule wrote is there and is not one this invents, and the run
     * left without a value is this compiler's reach and no answer about the model.
     */
    private static List<Place> walked(Carrier carrier, Endpoint low, Endpoint high, int each,
                                      UsualPlace usual, Set<CompositionRepertoire> unnamed) {
        Towards from = low == null && high != null ? Towards.BELOW : Towards.ABOVE;
        Place first = Endpoint.someValueLiesBetween(low, high)
                ? carrier.somethingInside(low, high, from, usual) : null;
        boolean outward = usual instanceof UsualPlace.Near near
                && near.leftOpenAt(from == Towards.ABOVE ? low : high, from == Towards.ABOVE);
        return steppedFrom(first, carrier, low, high, each, from, outward, unnamed);
    }

    /**
     * Up to {@code each} different values standing for a run no relation parts, which no end of it
     * is asked for ({@link Carrier#aPlaceInside}): where the value is usually near, where the run is
     * left open on either side, and the values either side of it — and otherwise from the run's
     * end, as {@link #walked} takes them.
     *
     * <p>The other question from the one a part beside a line asks. A run of the values an element
     * may hold, bounded only by what its type admits, has no line to be beside: a set of dates from
     * the year 2000 on is today and the days either side of it, as a single such date is today
     * ({@link Partitions}), and not the first of January 2000 and the days after it.
     */
    private static List<Place> standingIn(Carrier carrier, Endpoint low, Endpoint high, int each,
                                          UsualPlace usual, Set<CompositionRepertoire> unnamed) {
        Towards from = low == null && high != null ? Towards.BELOW : Towards.ABOVE;
        Place first = Endpoint.someValueLiesBetween(low, high)
                ? carrier.aPlaceInside(low, high, usual) : null;
        boolean outward = usual instanceof UsualPlace.Near near && near.leftOpenIn(low, high);
        return steppedFrom(first, carrier, low, high, each, from, outward, unnamed);
    }

    /**
     * {@code first} and the values after it, up to {@code each} of them: stepping away from the end
     * {@code from} names, or outward from {@code first} on both sides, the one above before the one
     * below, where {@code outward}.
     */
    private static List<Place> steppedFrom(Place first, Carrier carrier, Endpoint low,
                                           Endpoint high, int each, Towards from, boolean outward,
                                           Set<CompositionRepertoire> unnamed) {
        List<Place> out = new ArrayList<>();
        if (first == null) {
            if (Endpoint.someValueLiesBetween(low, high)) {
                unnamed.add(CompositionRepertoire.PLACES_IN_A_RUN_THAT_ARE_NAMED);
            }
            return out;
        }
        out.add(first);
        // Each side carried from the last place it reached: above it entered from below, below it
        // from above, so each next value is the one beside the last on its side.
        Endpoint lo = Endpoint.exclusive(first);
        Endpoint hi = Endpoint.exclusive(first);
        boolean aboveLeft = outward || from == Towards.ABOVE;
        boolean belowLeft = outward || from == Towards.BELOW;
        while (out.size() < each && (aboveLeft || belowLeft)) {
            if (aboveLeft) {
                Place next = Endpoint.someValueLiesBetween(lo, high)
                        ? carrier.somethingInside(lo, high, Towards.ABOVE, UsualPlace.NONE) : null;
                if (next == null || out.stream().anyMatch(next::sameAs)) {
                    aboveLeft = false;
                } else {
                    out.add(next);
                    lo = Endpoint.exclusive(next);
                }
            }
            if (belowLeft && out.size() < each) {
                Place next = Endpoint.someValueLiesBetween(low, hi)
                        ? carrier.somethingInside(low, hi, Towards.BELOW, UsualPlace.NONE) : null;
                if (next == null || out.stream().anyMatch(next::sameAs)) {
                    belowLeft = false;
                } else {
                    out.add(next);
                    hi = Endpoint.exclusive(next);
                }
            }
        }
        return out;
    }

    /**
     * What is shared out, grouped by what each comes to of every count, in the order they were
     * named: elements, each one element and one or none of each count, or the elements holding
     * one value together ({@link HeldUnder}), each as many elements as it holds and as many of
     * each count as a row holding it alone has.
     *
     * @param counts  each group's part of every count, one per count
     * @param weights how many elements each of a group's values is
     * @param values  each group's values
     * @param unread  what kept a value out of every group, where something did
     */
    private record Groups<V>(List<int[]> counts, List<Integer> weights, List<List<V>> values,
                             Set<ReadingGap> unread) {

        static <V> Groups<V> none() {
            return new Groups<>(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                    new LinkedHashSet<>());
        }

        /** So many groups of one element each, asked nothing. */
        static Groups<Void> ofOneEach(int groups) {
            return new Groups<>(Collections.nCopies(groups, new int[0]),
                    Collections.nCopies(groups, 1), List.of(), Set.of());
        }

        /**
         * {@code value}, one element, put in the group of values answering every statement the
         * way it does — the {@code i}-th as {@code answering} says — or in none where some
         * statement could not be read at it.
         */
        void add(V value, IntFunction<AStatementAtARow.Answer> answering, int statements) {
            int[] answer = new int[statements];
            for (int i = 0; i < statements; i++) {
                switch (answering.apply(i)) {
                    case AStatementAtARow.Answer.Holds _ -> answer[i] = 1;
                    case AStatementAtARow.Answer.Fails _ -> answer[i] = 0;
                    case AStatementAtARow.Answer.CouldNotTell(var why) -> {
                        unread.addAll(why);
                        return;
                    }
                }
            }
            add(value, 1, answer);
        }

        /** {@code value}, {@code weight} elements, put in the group of those coming to
         *  {@code counted} of every count. */
        void add(V value, int weight, int[] counted) {
            for (int at = 0; at < counts.size(); at++) {
                if (weights.get(at) == weight && Arrays.equals(counts.get(at), counted)) {
                    values.get(at).add(value);
                    return;
                }
            }
            counts.add(counted);
            weights.add(weight);
            values.add(new ArrayList<>(List.of(value)));
        }

        /**
         * These without the groups a count asking that no element meet its statement rules out:
         * a container holding one of their values meets no sharing, so none is looked at.
         */
        Groups<V> keptBy(List<Asked> asked) {
            Groups<V> kept = new Groups<>(new ArrayList<>(), new ArrayList<>(),
                    new ArrayList<>(), unread);
            groups:
            for (int g = 0; g < counts.size(); g++) {
                for (int i = 0; i < asked.size(); i++) {
                    if (counts.get(g)[i] > 0 && noneMayMeet(asked.get(i))) {
                        continue groups;
                    }
                }
                kept.counts.add(counts.get(g));
                kept.weights.add(weights.get(g));
                kept.values.add(values.get(g));
            }
            return kept;
        }

        /** Whether {@code asked} leaves no count of elements meeting it above none, as far as a
         *  container is composed. */
        private static boolean noneMayMeet(Asked asked) {
            for (int meeting = 1; meeting <= MOST_ELEMENTS; meeting++) {
                if (asked.asMany(meeting)) {
                    return false;
                }
            }
            return true;
        }

        /** The values each element of a share is one of: those of its group. */
        List<List<V>> drawn(int[] share) {
            return eachAsOften(share).stream().map(values::get).toList();
        }

        SearchMessage unreadSaid() {
            return new SearchMessage.AnElementAStatementCouldNotBeReadAt(String.valueOf(unread));
        }
    }

    /** Which value {@code element}, an element read alone, holds at {@code at}, or null where that is
     *  not told. */
    private static Object valueAt(BorderQuantity.Observation element, Quantity.TheValue at) {
        TermPath place = AStatementAtARow.placeOf(element, at);
        ObservedValue value = AStatementAtARow.valueAt(element, place);
        WhichValue which = value == null ? null : element.whichStandsAt(place, value);
        return which == null ? null : which.surely();
    }

    /** Which group each thing {@code share} draws is of, one entry for each, in order. */
    private static List<Integer> eachAsOften(int[] share) {
        List<Integer> out = new ArrayList<>();
        for (int g = 0; g < share.length; g++) {
            out.addAll(Collections.nCopies(share[g], g));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Every way of sharing a size out among the groups that meets every count, in the order the
     * groups were found and with the first group's share largest first.
     */
    private static final class Sharing {

        private final Groups<?> groups;
        private final List<Asked> asked;
        private final List<Together> together;
        private final List<Joint> joints;

        /** How many elements the sharings being looked at share out. */
        private int elements;

        /** How many of a group's values one sharing may draw, by the group. */
        private final IntUnaryOperator capacity;

        /** How many more sharings this may look at, over every size it is asked for: each one
         *  handed over and each that falls away before every element is shared out. */
        private final Tries left;

        /** Whether some group from the {@code g}-th on meets the {@code i}-th thing asked, at
         *  {@code [g][i]}: worked out once, from the last group back. */
        private final boolean[][] meetableFrom;

        /** How many elements the groups from the {@code g}-th on have room for between them, no
         *  more told apart than a container is composed with. */
        private final int[] roomFrom;

        /** The least number of elements from {@code n} on that the {@code i}-th thing asked is met
         *  by, at {@code [i][n]}, and one past the most a container holds where none is. Which
         *  numbers meet it is the same for every sharing, so it is asked once of each number. */
        private final int[][] leastFrom;

        /** How many more elements may yet meet each thing asked, filled in where a sharing is
         *  asked whether it can still come to what is asked. */
        private final int[] more;

        /** No more elements, which is what a sharing whose every element is shared out has. */
        private final int[] none;

        /** How many of the elements of the sharing handed over last meet each thing asked. */
        private int[] handedOver;

        /**
         * Sharings of the elements among {@code groups} that meet everything {@code asked}, and
         * that leave each of {@code together} a way of holding.
         *
         * <p>A value of a group is as many elements as the group weighs, and adds the group's
         * part of each count; no part is more than the elements it is, so every element left
         * adds at most one to a count.
         *
         * @param capacity how many of a group's values one sharing may draw, by the group
         * @param left     how many sharings this looks at, over every size it is asked for, none of
         *                 them more than a container is composed with
         */
        Sharing(Groups<?> groups, List<Asked> asked, List<Together> together, List<Joint> joints,
                IntUnaryOperator capacity, Tries left) {
            this.groups = groups;
            this.asked = asked;
            this.together = together;
            this.joints = joints;
            this.capacity = capacity;
            this.left = left;
            int count = groups.counts().size();
            this.meetableFrom = new boolean[count + 1][asked.size()];
            this.roomFrom = new int[count + 1];
            for (int g = count - 1; g >= 0; g--) {
                int[] counted = groups.counts().get(g);
                roomFrom[g] = (int) Math.min(MOST_ELEMENTS, roomFrom[g + 1]
                        + (long) capacity.applyAsInt(g) * groups.weights().get(g));
                for (int i = 0; i < asked.size(); i++) {
                    meetableFrom[g][i] = counted[i] > 0 || meetableFrom[g + 1][i];
                }
            }
            this.leastFrom = new int[asked.size()][MOST_ELEMENTS + 2];
            for (int i = 0; i < asked.size(); i++) {
                leastFrom[i][MOST_ELEMENTS + 1] = MOST_ELEMENTS + 1;
                for (int n = MOST_ELEMENTS; n >= 0; n--) {
                    leastFrom[i][n] = asked.get(i).asMany(n) ? n : leastFrom[i][n + 1];
                }
            }
            this.more = new int[asked.size()];
            this.none = new int[asked.size()];
        }

        /**
         * Hands each sharing of {@code elements} that meets every count to {@code take}, in order,
         * until {@code take} answers that it has enough or the sharings this may look at are
         * spent.
         *
         * @return whether every sharing of that size was looked at
         */
        boolean each(int elements, Predicate<int[]> take) {
            if (!hasRoomFor(elements)) {
                return true;
            }
            this.elements = elements;
            return DepthFirst.walk(new Shared(0, elements, new int[groups.counts().size()],
                    new int[asked.size()]), left, this::sharingsPast, way -> {
                        if (!meetsEveryCount(way.meeting())) {
                            return true;
                        }
                        handedOver = way.meeting();
                        return take.test(way.share());
                    }) == DepthFirst.Walked.EVERY_END_REACHED;
        }

        /** Whether the groups have {@code elements} elements between them. */
        boolean hasRoomFor(int elements) {
            return elements <= roomFrom[0];
        }

        /** Whether a sharing was left unlooked at for the figure, which is what the walk was
         *  stopped by and not the sharings running out. */
        boolean spent() {
            return left.cutShort();
        }

        /**
         * The groups before {@code g} shared out.
         *
         * @param remaining the elements left to share out among the rest
         * @param share     how many of each group's values the sharing draws
         * @param meeting   how many of the elements shared out meet each thing asked
         */
        private record Shared(int g, int remaining, int[] share, int[] meeting) {}

        /**
         * The sharings one group past {@code at}, the most of its values first — none where the
         * elements left cannot bring every count to what it asks, or have already taken one past
         * it, which is no sharing whatever the rest of it is — or null where every element is
         * shared out. None leaves more elements than the groups after it have room for.
         */
        private Iterable<Shared> sharingsPast(Shared at) {
            int g = at.g();
            if (at.remaining() == 0) {
                return null;
            }
            if (g == at.share().length || !stillMeetable(at.meeting(), g, at.remaining())) {
                return List.of();
            }
            int weight = groups.weights().get(g);
            int most = Math.min(at.remaining() / weight, capacity.applyAsInt(g));
            int[] counted = groups.counts().get(g);
            return () -> new Iterator<>() {

                private int n = most;

                @Override
                public boolean hasNext() {
                    return n >= 0 && at.remaining() - n * weight <= roomFrom[g + 1];
                }

                @Override
                public Shared next() {
                    if (!hasNext()) {
                        throw new NoSuchElementException();
                    }
                    int drawn = n--;
                    if (drawn == 0) {
                        return new Shared(g + 1, at.remaining(), at.share(), at.meeting());
                    }
                    int[] share = at.share().clone();
                    share[g] = drawn;
                    int[] meeting = at.meeting().clone();
                    for (int i = 0; i < counted.length; i++) {
                        meeting[i] += drawn * counted[i];
                    }
                    return new Shared(g + 1, at.remaining() - drawn * weight, share, meeting);
                }
            };
        }

        /**
         * Whether every count can still come to what it asks, with {@code meeting} elements of the
         * groups before {@code from} meeting each statement and {@code remaining} elements still to
         * share out among the rest: somewhere between what it has and what it would have were every
         * element left one meeting it.
         */
        private boolean stillMeetable(int[] meeting, int from, int remaining) {
            for (int i = 0; i < asked.size(); i++) {
                more[i] = meetableFrom[from][i] ? remaining : 0;
                if (leastFrom[i][meeting[i]] > meeting[i] + more[i]) {
                    return false;
                }
            }
            return leavesAWay(meeting, more);
        }

        /**
         * Whether every statement of the elements together still has a way of holding, with
         * {@code meeting} elements meeting each thing asked and up to {@code more} besides.
         */
        private boolean leavesAWay(int[] meeting, int[] more) {
            for (Together each : together) {
                if (each.counting().at(meeting, more) == AStatementAtARow.Counting.FAILS) {
                    return false;
                }
            }
            return true;
        }

        /** Whether a sharing every element of which is shared out, {@code meeting} of them
         *  meeting each thing asked, meets every count, holds every relation among the counts and
         *  leaves every statement a way. */
        private boolean meetsEveryCount(int[] meeting) {
            for (int i = 0; i < asked.size(); i++) {
                if (leastFrom[i][meeting[i]] != meeting[i]) {
                    return false;
                }
            }
            return Joint.allHold(joints, elements, meeting) && leavesAWay(meeting, none);
        }

        /**
         * Whether every statement of the elements together holds of the sharing handed over last,
         * by how many of its elements meet each thing asked, whatever else the elements are — so
         * a container of it need not be read for them. Asked while the sharing is in hand.
         */
        boolean holdsTogether() {
            for (Together each : together) {
                if (each.counting().at(handedOver, none) != AStatementAtARow.Counting.HOLDS) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * A row holding nothing but a container of these elements, read the way a row is.
     *
     * <p>Each element is a reading of its own ({@link #elements}), and the container is walked
     * through them. Anything else the statements ask for — a position this does not hold, the
     * elements of another container — could not be walked, which a statement reads as not being
     * able to tell and never as failing.
     */
    record AnElementRead(TermPath container, TermPath element,
                                 List<ObservedValue> held) implements BorderQuantity.Observation {

        /** Each element, read as this row with that element chosen. */
        List<BorderQuantity.Observation> elements() {
            List<BorderQuantity.Observation> out = new ArrayList<>();
            for (ObservedValue each : held) {
                out.add(new AnElementRead(container, element, List.of(each)));
            }
            return out;
        }

        @Override
        public WalkResult<ObservationAtPoint> at(TermPath path) {
            return path.equals(element) && held.size() == 1
                    ? WalkResult.reached(new ObservationAtPoint.Value(held.getFirst()))
                    : WalkResult.couldNotWalk();
        }

        /** Nothing is fixed beside the elements: the row holds them and nothing else. */
        @Override
        public Place fixedAt(NumericTerm term) {
            return null;
        }

        @Override
        public WalkResult<List<ObservedValue>> everyValueAt(TermPath path) {
            return path.equals(element) ? WalkResult.reached(held) : WalkResult.couldNotWalk();
        }

        @Override
        public WalkResult<List<BorderQuantity.Observation>> eachElementOf(TermPath of) {
            return of.equals(container) ? WalkResult.reached(elements())
                    : WalkResult.couldNotWalk();
        }
    }

    static TermRealizations.Realization none(SearchMessage why) {
        return new TermRealizations.Realization.None(
                Generator.UnresolvedCombination.Reason.NOTHING_COMPOSES_ONE, why);
    }

    /** Elements of a kind nothing here chooses, which is the population and no proof. */
    static TermRealizations.Realization notChosen(SearchMessage why) {
        return new TermRealizations.Realization.Unexhausted(CompositionShortfall.writing(
                Set.of(CompositionRepertoire.ELEMENTS_CHOSEN_FOR_A_COUNT)), why);
    }

    private CardinalityComposer() {}
}
