package souther.compiler.check;

import souther.compiler.semantics.ConditionJoin;
import souther.compiler.semantics.PieceOfAnElement;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.semantics.TakenAs;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.inputs.BlockReason;
import souther.compiler.inputs.ChoiceToLift;
import souther.compiler.inputs.RepresentationBounds;
import souther.compiler.inputs.RuleSite;
import souther.compiler.numeric.AffineConstraint;
import souther.compiler.numeric.CanonicalOrder;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.NumberSpace;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.revision.RevisionKnowledge;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.values.AdmissibleSet;
import souther.compiler.values.TextExtents;
import souther.compiler.values.StringFacts;
import souther.compiler.values.StringMachineAnswers;
import souther.compiler.values.StoppedReading;
import souther.compiler.values.UnreadReason;
import souther.compiler.values.Value;
import souther.compiler.values.ValueSet;

import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactCut;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.ProjectionCertification;
import souther.compiler.semantics.AnswerAspect;
import souther.compiler.semantics.LawProposition;
import souther.compiler.semantics.OperationLaw;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import souther.compiler.types.ValueName;

import java.util.Optional;
import java.util.SequencedMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * What a record leaves each of its fields able to hold.
 *
 * <p>Not what the field's own type admits. A clause relating two fields — {@code startsAt < endsAt} —
 * is a rule about pairs, and what one field can hold is that rule projected onto it: with both ends
 * of a day bounded at 1440, {@code startsAt} stops at 1439, because a 1440 would need an
 * {@code endsAt} the day has no room for. Reading the field's type alone names values the record
 * refuses.
 *
 * <p>The bounds are as wide as what the rules could be read as, and only that. {@link #projection}
 * says how much of them that was: a clause outside the fragment — a call, a pattern, a sum of three
 * terms — narrows nothing here, so where one is present these bounds admit values nothing can build.
 * Wide is the safe direction for deciding a value is impossible and the wrong direction for deciding
 * that an edge can be written, which is why the two answers are handed over together.
 *
 * <p><b>Asked by what this value's own rules call a place ({@link RuleKey}), and never by where a
 * row writes a value.</b> The two part at a sum whose cases share a spread: what the cases share is
 * named at the sum, and a row writes it under whichever case it turned out to be. So a place a rule
 * of this value cannot name — inside a container, under a case — has no answer here rather than an
 * answer nothing was written at, and taking a name to the places it stands at is somebody else's
 * ({@code InputDomain}).
 */
public final class FieldDomains {

    /** No name anywhere, for the reading that reached none. Unmodifiable, as every other part
     * of {@link #NONE} is: a shared constant handing out a map anybody could add to is a value one
     * caller can change under the rest. */
    private static final SequencedMap<FactSubject, RuleKey> NOTHING_NAMED =
            java.util.Collections.unmodifiableSequencedMap(new LinkedHashMap<>());

    /**
     * Nothing known of any field.
     *
     * <p>Which is not the same as a value with nothing written about it, and answers as the first:
     * no clause of anything was gathered here, so {@link #admits} says of every name that the
     * reading never reached the rules about it ({@link UnreadReason#NOT_REACHED}). A caller holding
     * this holds it because it chose not to read a declaration or had none to read, and neither of
     * those is a reading that found no rules.
     */
    public static final FieldDomains NONE =
            new FieldDomains(Map.of(), Map.of(), Map.of(), Map.of(), Set.of(), List.of(), List.of(),
                    List.of(), List.of(), PartsLeftOut.NONE, Map.of(),
                    Map.of(), Map.of(), Map.of(), new ReadingEvidence(), Map.of(),
                    Map.of(RuleKey.THE_VALUE, Set.of(new RulesMissed.NoReadingWasMade())), Set.of(),
                    NOTHING_NAMED,
                    ConstraintState.top(FactSubject.inOneOrder()),
                    ConstraintState.top(FactSubject.inOneOrder()), null, null, Map.of(),
                    Set.of(RuleKey.THE_VALUE),
                    Map.of(), Map.of(), List.of(), Map.of(), List.of(), StringFacts.NONE,
                    RevisionKnowledge.NONE,
                    Map.of(), Map.of(), BoundaryState.nothing(),
                    SettledOrderEnvelope.nothing(), Map.of(), null, Map.of(), Map.of(), Map.of());

    private final Map<RuleKey, NumericDomain.Bounds> byName;
    /** The ends the record's own clauses place, which is a different question from the range they
     * leave — see {@link #placedAt}. */
    private final List<InvariantChecker.Direct> directs;
    /** The rules saying where a coordinate's values stop that no end came out of — see
     * {@link #noLineAt}. */
    private final List<NoLine> noLines;
    /** The conjuncts this reading got no end out of, for whoever reads them next — see
     * {@link #withoutAnEnd}. */
    private final List<WithoutAnEnd> withoutAnEnd;
    /** The conjuncts whose quantity is over one number — see {@link #aboutOneCoordinate}. */
    private final List<AboutOneCoordinate> aboutOneCoordinate;
    /**
     * Which conjunct this reading was asked to leave out, so that a reading standing in for a
     * counterfactual is not asked one of its own.
     *
     * <p>What a conjunct was holding is read by comparing two readings, and the one being compared
     * against has no such question of its own to answer: asked, it would read itself again without
     * one of its conjuncts, and again, and never come back.
     */
    private final PartsLeftOut withoutParts;
    /** The surviving ends attributed to the conjuncts that account for them, worked out once — see
     *  {@link #movedEnds}. */
    private volatile List<Placed> moved;
    /** What each clause reaching this value raises, keyed on the rule it is. */
    private final Map<RuleRef.Invariant, Required> raised;
    /** The same per part of each clause. A reader that found one conjunct wanting names what that
     *  conjunct is about, and not what the conjunct written beside it raised. */
    private final Map<InvariantChecker.ReadingPlace, Required> raisedByPart;

    /** What the reading answered for each boundary question it raised and left standing. */
    private final Map<BoundaryQuestion, BoundaryStanding> standing;
    /** Which parts of the clauses name each place — see {@link #projectionAt}. */
    private final Map<RuleKey, Set<InvariantChecker.PartReading>> naming;
    /** Where a choice of a rule left an end of it open — see {@link #endsLeftOpenAt}. */
    private final Map<RuleRef.Invariant, Map<FactSubject, Set<ChoiceToLift>>> endsLeftOpen;
    /**
     * Where the rules leave the numbers this value's operations answer, with every choice settled.
     *
     * <p>Beside the interval algebra and not inside it. That one never enters an alternative — what
     * a construction owes is asked of the clause as written — so a choice between two bounds on a
     * length leaves it nothing, and where those two branches together stop the length is known only
     * to the reading that composed them.
     *
     * <p><b>Read where a line is looked for and nowhere else.</b> It is an envelope: two branches
     * naming one size each leave the run between them, and no value has the sizes in between. So
     * {@link #leftAt} takes it — a line falls at the outermost end either way — and
     * {@link #projection} does not, because being inside the envelope is not being a value the
     * rules admit.
     */
    private final BoundaryState derived;
    /**
     * And where the same reading left the positions themselves, which the interval algebra cannot
     * reach for the same reason ({@link SettledOrderEnvelope}).
     *
     * <p>The two are one arrangement asked of two kinds of number, and which of them answers is
     * decided by the number and never by the caller: a position's own order is settled where the
     * branches have their fate and a count's is settled beside it, so each kind has one reader
     * holding it and {@link #leftAt} picks between them off the coordinate it was handed.
     */
    private final SettledOrderEnvelope settledOrder;
    /**
     * What the order leaves each position some rule of it stopped: one run, runs apart, or none.
     *
     * <p>Not the envelope above, whose ends hold the gaps between runs: this is read where a value
     * is chosen ({@link Composing#at}), and a value chosen between the envelope's ends may be one
     * every alternative refuses.
     */
    private final Map<RuleKey, OrderedRuns> orderedRegions;
    /** Which choice an author is sent to for a line on one of those numbers that nothing placed —
     *  see {@link #endsLeftOpenAt}. */
    private final Map<RuleRef.Invariant, Map<OpenEnd, Set<ChoiceToLift>>> boundsLeftOpen;
    /** Which readings took each clause in, as each of them said so. */
    private final ReadingEvidence took;
    /** The accounting, worked out once. Every name of a value asks the same question of it. */
    private volatile Map<RuleRef.Invariant, RuleAccounting> accounting;
    /** Which declarations relate each coordinate to something else, and so could have moved where it
     * stops — see {@link #narrowedBy}. */
    private final Map<RuleKey, List<TypeSymbol.AtModule>> narrowers;
    /** What each name has to hold, kept apart from what each name is. Same numbers, different
     * question — see {@link Held}. */
    private final Map<RuleKey, NumericDomain.Bounds> heldByName;
    /** Which values may stand at each name — see {@link #admits}. */
    private final Map<RuleKey, ValueSet> admittedByName;
    /** Everything that stopped the reading from speaking for a name, for the ones it could not
     * speak for. A name not here is one the reading took every rule about into the set — see
     * {@link #admits}. Every reason and not the first: a name is written by as many parts of as
     * many clauses as the author wrote about it, and two of them stop this reading in two ways that
     * are lifted by different work. */
    private final Map<RuleKey, List<StoppedReading>> unreadByName;

    /** The names the reading of values could not show hold exactly, resolved onto names as the
     *  values are. Asked of each name rather than of the reading: the proposition is quantified
     *  over them, and a name a lost correlation never reached keeps its own answer. */
    private final Set<RuleKey> notSeparatedByName;
    /** Where a clause of this value did not reach the readings at all, as the names the stops
     * happened at and what stopped there — see {@link #admits}. */
    private final Map<RuleKey, Set<RulesMissed>> notGathered;
    /** Where this reading ended with a declaration still to be read under the name, which is an
     * obligation on whoever walks them rather than anything wrong here — see
     * {@link #handedOn()}. */
    private final Set<RuleKey> handedOn;
    /** And of those, the names a construction has to make a value at. What a name admits is
     *  short wherever a rule about it went unread; whether an edge of it may be promised is about
     *  what every value of this has to satisfy, and a rule inside an optional is not that. */
    private final Set<RuleKey> unreadOfEveryValue;
    /** What each subject of this value's reading is called, in the order the value declares them.
     * What a domain holds is a subject; which name of the value that is, is known here. */
    private final SequencedMap<FactSubject, RuleKey> namedBy;
    /** Everything the clauses were read as, kept whole. Whether any value of this exists is a
     * question about all of it and is asked of it; the numbers are read out of it where a bound is
     * what a caller is after. */
    private final ConstraintState<FactSubject> constraints;
    /** The clauses alone, without the ends working them out puts on the numbers, which
     * {@link #constraints} holds too. Where a value stands is asked of that and where a rule draws
     * a line is asked of this: a program that stops past a number is no rule stopping there. */
    private final ConstraintState<FactSubject> asStated;
    /** What this was read from, so that it can be read again without one declaration's clauses —
     *  the declaration the reading is of, which a lent reading may have of a name beneath the one
     *  asked about. Null where the value stands under no declaration — a string or a number a
     *  container holds — which is a reading of {@link #inherited} alone. The rules a container
     *  states are named by the part that states each, so what a rule came from is never read off
     *  this. */
    private final TypeSymbol.AtModule named;
    /** What a container states of every element, where this is the reading of one of its elements;
     *  null where it is not. Held to read the value again without a rule of it. */
    private final InvariantChecker.Inherited inherited;
    /** What a rule of this value states of every element of the container at each name. */
    private final Map<RuleKey, List<ElementGuarantee>> guarantees;
    /** The scope and the representation together, so that a second reading of this declaration reads
     *  the same tree. Held apart, a counterfactual could be taken against the other form and what
     *  moved would be read as what a rule did. */
    private final RuleReadingSource source;
    private final Map<NumberAt<RuleKey>, Count> settled;
    /** What this value was read under, so that reading it again for what one rule did reads it the
     *  same way. A second reading of one declaration under another policy would answer a name
     *  differently while both stayed sound, and what moved would be read as what the rule did. */
    private final ReadingPolicy policy;
    /** The day this value was read on, kept with the policy for the same reason. */
    private final Today today;
    /** The atom a range is taken of at each name: what stands there, and the count of it where a
     *  count is taken. A name with neither has no range to be exact about. */
    private final Map<RuleKey, FactSubject> atomAt;
    private final Map<RuleKey, Counted> countAt;
    /** What the reading that builds the bounds made of each part of each rule. Per part, because a
     *  rule is represented where every part of it is. */
    private final List<InvariantChecker.Written> readings;
    /** How each atom's values are spaced, so that settling one afterwards states the same equality
     *  the reading would have stated for it. */
    private final Map<FactSubject, NumberSpace> spaces;
    /**
     * The string machines this reading answered from and made.
     *
     * <p>A value, and the one a store keeps under the declaration. What it holds is a fact about a
     * plan, a set or a language beside a stretch, and which reading built it does not enter into
     * what it says — so a counterfactual of this reading is handed it rather than building the same
     * machines again ({@link #counterfactual}). Leaving rules out changes which plans a reading
     * meets, not what any one of them admits.
     *
     * <p>The facts and not the lender they came from. A lender asks a store, and this is reachable
     * from an answer: what a {@link NarrowedBounds} defers its names to is a reading of this, so a
     * store's capability kept here would be kept in an answer.
     */
    private final StringFacts stringMachines;

    /**
     * What the revision this was read under has worked out, for the readings this one makes of
     * what its rules would leave without a clause.
     *
     * <p>A capability and not facts, and here rather than in what a reading came to: it is the
     * revision's and is dropped with it, while what a reading came to is a value a store keeps.
     * Held whole, so that a counterfactual of this reading knows everything the revision does
     * without this having to hear about each kind of work.
     */
    private final RevisionKnowledge revision;

    /**
     * The counterfactual readings this one has been asked for, kept under what each reads
     * ({@link #counterfactual}).
     *
     * <p>Beside the state rather than part of it. Each is the reading this already is, read out for
     * what one rule did, so nothing here answers anything the rules of this value do not already
     * say.
     */
    private final Map<InvariantChecker.Reach, FieldDomains> counterfactuals = new HashMap<>();

    /** Each field of the declaration with the ones its rules read it together with, or none where
     *  the fields are not to be read apart. */
    private final Map<String, FieldsReadTogether> together;

    /** Whether the rules leave no value, once asked ({@link #leavesNoValue}). */
    private volatile Boolean noValue;

    /**
     * The class each place is held to ({@link #classAt}), kept under the place.
     *
     * <p>Asked at every projection of a number of the place, and the answer turns on the rules of
     * this value alone, so it is worked out once for each place and not once for each question.
     */
    private final Map<RuleKey, HeldClass> classes = new ConcurrentHashMap<>();

    /** What the rules hold the date at each place to ({@link #rulesOfTheDateAt}), kept under the
     *  place for the same reason: asked at every point of every line on a part of it. */
    private final Map<RuleKey, DateRules> dateRules = new ConcurrentHashMap<>();

    /**
     * The readings of the declarations this value's fields and the elements of its containers are
     * of, each made when a question is first put to it ({@link #readingOf}).
     *
     * <p>Beside the state, as {@link #counterfactuals} are: each is that declaration read in the
     * world this one was, and nothing here answers anything its rules do not already say.
     */
    private final Map<TypeSymbol.AtModule, FieldDomains> beneath = new ConcurrentHashMap<>();

    /**
     * The value written down at each set of places tied together, with some of them held to
     * constants, that every rule naming one of them holds of ({@link #writtenOver}) — kept for the
     * same reason {@link #classes} is: asked at every place a projection is asked of and for every
     * value a builder writes there, and the answer turns on the rules of this value alone.
     */
    private final Map<Joint, Optional<Map<RuleKey, Object>>> heldTogether =
            new ConcurrentHashMap<>();

    /** Which places the parts of this value's rules tie together, made the first time it is
     *  asked ({@link #tied}). */
    private volatile TiedPlaces tied;

    /**
     * A set of places tied together, with the constants some of them are held to.
     *
     * @param together the places
     * @param held     the constants, as the fold reads one, at the places among them a caller has
     *                 already put a value at; none where a value of all of them is asked for
     */
    private record Joint(Set<RuleKey> together, Map<RuleKey, Object> held) {

        Joint {
            together = Set.copyOf(together);
            held = Map.copyOf(held);
        }
    }

    /** What {@link #projection} answers, worked out the first time it is asked. */
    private volatile ProjectionEvidence projected;

    /** What {@link #projection} is made of, worked out the first time it is asked. */
    private volatile Gathered gathered;

    /** What {@link #countsRelatedToAnotherNumber} answers, worked out the first time it is asked. */
    private volatile Set<FactSubject> relatedCounts;

    /** What {@link #projectionAt} answers at each place, kept for the same reason as
     *  {@link #classes}. */
    private final Map<RuleKey, ProjectionEvidence> projectedAt = new ConcurrentHashMap<>();

    /** The place {@link #classLeavingNothing} found, worked out the first time it is asked. */
    private volatile Optional<RuleKey> leavingNothing;

    /** What {@link #limitsOfTheValue} says, worked out the first time it is asked. */
    private volatile ConstructionLimits ofTheValue;

    /**
     * The numbers the values at a place are read back out of, by the atom the place stands under and
     * then by the atom the rules speak of each number under ({@link #readBackOf}).
     */
    private final Map<FactSubject, Map<FactSubject, DerivedNumber>> readBackOfEachPlace;

    /**
     * What the rules keep the elements of each place apart at ({@link #keptApartAt}), and what the
     * rules written on each declaration on the way keep apart, kept for the same reason
     * {@link #classes} is: the answers turn on the rules of this value alone.
     */
    private final Map<RuleKey, List<List<String>>> keptApart = new ConcurrentHashMap<>();

    private final Map<TypeSymbol.AtModule, Map<RuleKey, List<List<String>>>> writtenApart =
            new ConcurrentHashMap<>();

    /** What the rules of this value ask each map of ({@link #entriesHeldAt}), read the first time
     *  it is asked. */
    private volatile Map<RuleKey, List<EntryHeld.Requirement>> entriesHeld;

    /** The numbers these rules write as arithmetic over places, each with the order its steps
     *  answer on: settling a place states an equality on an atom the rules already have, so they
     *  are the same for every settling. Read with the rules, where the terms that know those
     *  orders are. */
    private final List<ComputedNumbers.Computed> computedNumbers;

    /** What the rules of this value ask of each list about its sides
     *  ({@link #sidesBalancedAt}), read the first time it is asked. */
    private volatile Map<RuleKey, List<SidesBalanced.Requirement>> sidesBalanced;

    private FieldDomains(Map<RuleKey, NumericDomain.Bounds> byName,
                         Map<RuleKey, NumericDomain.Bounds> heldByName,
                         Map<RuleKey, ValueSet> admittedByName,
                         Map<RuleKey, List<StoppedReading>> unreadByName,
                         Set<RuleKey> notSeparatedByName,
                         List<InvariantChecker.Direct> directs, List<NoLine> noLines,
                         List<WithoutAnEnd> withoutAnEnd, List<AboutOneCoordinate> aboutOneCoordinate,
                         PartsLeftOut withoutParts,
                         Map<RuleRef.Invariant, Required> raised,
                         Map<InvariantChecker.ReadingPlace, Required> raisedByPart,
                         Map<BoundaryQuestion, BoundaryStanding> standing,
                         Map<RuleKey, Set<InvariantChecker.PartReading>> naming,
                         ReadingEvidence took,
                         Map<RuleKey, List<TypeSymbol.AtModule>> narrowers,
                         Map<RuleKey, Set<RulesMissed>> notGathered, Set<RuleKey> handedOn,
                         SequencedMap<FactSubject, RuleKey> namedBy,
                         ConstraintState<FactSubject> constraints,
                         ConstraintState<FactSubject> asStated, TypeSymbol.AtModule named,
                         RuleReadingContext readIn,
                         Map<NumberAt<RuleKey>, Count> settled,
                         Set<RuleKey> unreadOfEveryValue,
                         Map<RuleKey, FactSubject> atomAt, Map<RuleKey, Counted> countAt,
                         List<InvariantChecker.Written> readings,
                         Map<FactSubject, NumberSpace> spaces,
                         List<ComputedNumbers.Computed> computedNumbers,
                         StringFacts stringMachines, RevisionKnowledge revision,
                         Map<RuleRef.Invariant, Map<FactSubject, Set<ChoiceToLift>>> endsLeftOpen,
                         Map<RuleRef.Invariant, Map<OpenEnd, Set<ChoiceToLift>>> boundsLeftOpen,
                         BoundaryState derived, SettledOrderEnvelope settledOrder,
                         Map<RuleKey, OrderedRuns> orderedRegions,
                         InvariantChecker.Inherited inherited,
                         Map<RuleKey, List<ElementGuarantee>> guarantees,
                         Map<FactSubject, DerivedNumber> readBack,
                         Map<String, FieldsReadTogether> together) {
        this.together = together;
        Map<FactSubject, Map<FactSubject, DerivedNumber>> ofEachPlace = new HashMap<>();
        readBack.forEach((atom, number) ->
                ofEachPlace.computeIfAbsent(atomAt.get(number.position()),
                        _ -> new LinkedHashMap<>()).put(atom, number));
        this.readBackOfEachPlace = ofEachPlace;
        this.inherited = inherited;
        this.guarantees = guarantees;
        this.orderedRegions = orderedRegions;
        this.endsLeftOpen = endsLeftOpen;
        this.boundsLeftOpen = boundsLeftOpen;
        this.derived = derived;
        this.settledOrder = settledOrder;
        this.stringMachines = stringMachines;
        // What is kept of the world this was read in: the rules and the budget, to read again
        // under. Not the lender — a counterfactual of this reading borrows what this reading made
        // (borrowing) — and nothing where no reading was made.
        this.source = readIn == null ? null : readIn.source();
        this.policy = readIn == null ? null : readIn.policy();
        this.today = readIn == null ? null : readIn.today();
        this.revision = revision;
        this.byName = byName;
        this.heldByName = heldByName;
        this.admittedByName = admittedByName;
        this.unreadByName = unreadByName;
        this.notSeparatedByName = notSeparatedByName;
        this.directs = directs;
        this.noLines = noLines;
        this.withoutAnEnd = List.copyOf(withoutAnEnd);
        this.aboutOneCoordinate = List.copyOf(aboutOneCoordinate);
        this.withoutParts = withoutParts;
        this.raised = raised;
        this.raisedByPart = raisedByPart;
        this.standing = standing;
        this.naming = naming;
        this.took = took;
        this.narrowers = narrowers;
        this.notGathered = notGathered;
        this.handedOn = handedOn;
        this.namedBy = namedBy;
        this.constraints = constraints;
        this.asStated = asStated;
        this.named = named;
        this.settled = settled;
        this.unreadOfEveryValue = unreadOfEveryValue;
        this.atomAt = atomAt;
        this.countAt = countAt;
        this.readings = readings;
        this.spaces = spaces;
        this.computedNumbers = computedNumbers;
    }

    /**
     * Whether the rules contradict, so that no value of this type exists at all.
     *
     * <p>A separate answer from a field nothing bounds. Both leave no bounds to read, and one of them
     * means every name here holds anything while the other means none of them holds anything: a
     * report that took the second for the first would ask for rows at edges of a value nobody can
     * build.
     *
     * <p>Asked of the whole state and not of the numbers in it. A rule reaches whichever domain has
     * a word for it, so a contradiction can be held entirely by a domain that has nothing to do with
     * intervals — and a reading that asked the numbers alone answered that a value exists because
     * the domain it asked had never heard of the rules.
     *
     * <p>And of the classes a place is held to, which that state holds as atoms of their own
     * ({@link #classLeavingNothing}), and of where the numbers' orders stop: a value holds each
     * number inside its order, so rules only numbers past an end hold leave no value
     * ({@link NumericDomain#leavesNoRow}). Asked here, of a value, and not of the state wherever it
     * is read: a region a reading narrowed to nothing reads as a region nothing is said of.
     */
    public boolean infeasible() {
        return constraints.isBottom() || classLeavingNothing() != null
                || constraints.numbers().leavesNoRow();
    }

    /** The same, borrowing what {@code machines} has already made where deciding takes one. */
    public boolean infeasible(StringMachineAnswers machines) {
        return constraints.isBottom(machines) || classLeavingNothing() != null
                || constraints.numbers().leavesNoRow();
    }

    /**
     * Why the rules leave no value, or empty where they may leave one.
     *
     * <p>{@link #infeasible} with the answer instead of the fact. Asked of the same state and never
     * assembled beside it: a caller reading one of them and deciding the other for itself would have
     * two accounts of one reading to keep in step.
     *
     * <p>The places are this value's, in the order it declares them. What a state holds is a
     * subject, and what this value's rules call the place it is at is known here and nowhere else.
     */
    public Optional<Emptiness> holdsNothing() {
        return constraints.holdsNothing(spelled(namedBy)).or(this::aClassHoldsNothing)
                .or(this::noRowOfTheNumbers);
    }

    /** The same, borrowing what {@code machines} has already made where deciding takes one. */
    public Optional<Emptiness> holdsNothing(StringMachineAnswers machines) {
        return constraints.holdsNothing(spelled(namedBy), machines).or(this::aClassHoldsNothing)
                .or(this::noRowOfTheNumbers);
    }

    /** The rules contradicting where the numbers' orders stop, as the general sentence: what
     *  they leave holds no number inside its order ({@link NumericDomain#leavesNoRow}). */
    private Optional<Emptiness> noRowOfTheNumbers() {
        return constraints.numbers().leavesNoRow()
                ? Optional.of(new Emptiness.ConflictingRules()) : Optional.empty();
    }

    /**
     * The place whose class holds no value, as the proof says it: the rules leave the place no value
     * its order holds, which is what two remainders no number leaves and a day the month never has
     * are, as two equalities naming different values are.
     */
    private Optional<Emptiness> aClassHoldsNothing() {
        RuleKey path = classLeavingNothing();
        return path == null ? Optional.empty()
                : Optional.of(new Emptiness.AtAField(whereOf(path),
                        new Emptiness.EmptyOrderedInterval()));
    }

    /**
     * Where each subject sits, as a proof of emptiness says it.
     *
     * <p>A proof names a place to a reader, so what it carries out of here is the spelling — except
     * for the one thing every reading agrees on, which is whether the place is the value itself.
     * That is a case and not an empty spelling, so no reader recovers it by comparing text.
     */
    private static <A> SequencedMap<A, Emptiness.AtAField.Where> spelled(
            SequencedMap<A, RuleKey> named) {
        SequencedMap<A, Emptiness.AtAField.Where> out = new LinkedHashMap<>();
        named.forEach((subject, name) -> out.put(subject, whereOf(name)));
        return out;
    }

    /** Where {@code name} sits, as a proof of emptiness says it. */
    private static Emptiness.AtAField.Where whereOf(RuleKey name) {
        return name.isTheValueItself() ? new Emptiness.AtAField.Where.TheValueItself()
                : new Emptiness.AtAField.Where.In(name.toString());
    }

    /**
     * What the record declared as {@code named} leaves its fields able to hold.
     *
     * <p>The declaration is read here rather than handed in. What is written about a record's
     * fields is this reading's question, so the body it is written on is this reading's to fetch —
     * a caller made to fetch one has a declaration in its hands for a question that was never its
     * own, and can read the record's structure back out of it.
     *
     * <p>Read in the world a walk carries, which leaves a reader nothing to choose: handed the world
     * it was given, it reads in the one its caller read in and hands the same one on. A reader with
     * no store behind it says so where it makes that world ({@link RuleReadingContext#unshared}).
     */
    public static FieldDomains of(TypeSymbol.AtModule named, RuleReadingContext reading) {
        return of(named, reading, Map.of());
    }

    /**
     * The same, with some fields already settled at a value.
     *
     * <p>Projecting a range and completing an assignment are two questions of one rule set. A row at
     * {@code startsAt = 1439} needs an {@code endsAt} the record will accept beside it, and that is
     * not read off {@code endsAt}'s own range — which still runs from 1 — but off what is left of it
     * once the other end is fixed, which is 1440 and nothing else.
     */
    public static FieldDomains of(TypeSymbol.AtModule named, RuleReadingContext reading,
                                  Map<RuleKey, Count> settled) {
        // A name declaring no record leaves nothing about fields it has not got, which is what
        // nothing written comes to here. The same answer the other readers of a declaration give
        // when handed such a name, because it is the same fact about the name rather than three
        // opinions about the caller.
        return reading.source().kinds().of(named.key()) == DeclarationKind.PRODUCT
                ? of(named, reading, atValues(settled), InvariantChecker.Reach.EVERYTHING)
                : NONE;
    }

    /** Settlings written as names, read as what stands at each. What a caller naming a place means
     *  is the value there; a count taken of one is a coordinate it has to name. */
    public static Map<NumberAt<RuleKey>, Count> atValues(Map<RuleKey, Count> settled) {
        Map<NumberAt<RuleKey>, Count> out = new LinkedHashMap<>();
        settled.forEach((path, at) -> out.put(NumberAt.valueOf(path), at));
        return out;
    }

    /**
     * The same, off {@code read}, a reading made only as far as {@code reach} says and with
     * nothing settled.
     *
     * <p>What a reader asking "would this hold anything if that one did" needs, handed the reading
     * the supposing made ({@link Supposing#readingOf}). A value said to have none is one whose
     * rules say so, and those rules are read wherever it is reached — its own and the ones under
     * whatever it wraps — so supposing it has a value is not reading it at all. A record holding it
     * is otherwise told it holds nothing by the very rules the supposing was about.
     */
    static FieldDomains of(DeclarationReading read, RuleReadingContext reading,
                           InvariantChecker.Reach reach) {
        return read.fields(seeded -> leftBy(seeded, read.owner(), reading, Map.of(), reach, null));
    }

    /**
     * What the value one element of a container is leaves its places able to hold, given what the
     * container states of every element.
     *
     * <p>{@code named} is the declaration the element wears, or null where it wears none — a string
     * or a number a container holds. A value with no declaration has no rules of its own to read,
     * so what it holds is what the container's rules leave it.
     */
    public static FieldDomains ofElement(TypeSymbol.AtModule named, Type type,
                                         List<ElementGuarantee> guarantees,
                                         RuleReadingContext reading) {
        return of(named, reading, Map.of(), InvariantChecker.Reach.EVERYTHING,
                new InvariantChecker.Inherited(type, guarantees));
    }

    /** The same, reading only as far as {@code reach} says — see {@link #narrowedBy}. */
    private static FieldDomains of(TypeSymbol.AtModule named, RuleReadingContext reading,
                                   Map<NumberAt<RuleKey>, Count> settled,
                                   InvariantChecker.Reach reach) {
        return of(named, reading, settled, reach, null);
    }

    private static FieldDomains of(TypeSymbol.AtModule named, RuleReadingContext reading,
                                   Map<NumberAt<RuleKey>, Count> settled,
                                   InvariantChecker.Reach reach,
                                   InvariantChecker.Inherited inherited) {
        // A newtype is read the same way, and only its bounds are not worth handing back: its value
        // is the value it is, so there are no siblings to relate. Everything else is the same
        // question — its own rules can hold a hole no range keeps, and they can contradict, and both
        // answers were being given away by treating it as a value with nothing to say.
        //
        // Asked of the reading and kept there. What the rules leave is decided by the reading and
        // by nothing the asker brings, and the ends its conjuncts moved are read by reading the
        // declaration again without each of them — so a second asker working this out again puts
        // the whole attribution a second time. Which readings are kept and which belong to one
        // question is settled where a reading is asked for, and is not asked again here.
        //
        // Under the declaration the reading is of, which a lent reading may have of a name beneath
        // the one asked about: the terms are bound under that one, and what is derived is kept with
        // the reading for every asker after the first.
        DeclarationReading read =
                InvariantChecker.readFields(named, reading, settled, reach, inherited);
        return read.fields(seeded ->
                leftBy(seeded, read.owner(), reading, settled, reach, inherited));
    }

    /** What the reading {@code seeded} leaves the fields able to hold, under the terms it was made
     *  with. */
    private static FieldDomains leftBy(InvariantChecker.Seeded seeded, TypeSymbol.AtModule named,
                                       RuleReadingContext reading,
                                       Map<NumberAt<RuleKey>, Count> settled,
                                       InvariantChecker.Reach reach,
                                       InvariantChecker.Inherited inherited) {
        Map<RuleKey, NumericDomain.Bounds> out = new LinkedHashMap<>();
        seeded.atoms().forEach((field, atom) -> {
            // The value itself is at no name of its own, and its range is the one thing not worth
            // handing back: it is the same value this is of, so there is no sibling to relate it
            // to. What sits under it is another matter — a record inside a newtype has fields, and
            // they are named with ranges like any other.
            if (field.isTheValueItself()) {
                return;
            }
            NumericDomain.Bounds bounds = seeded.numbers().boundsOf(atom);
            if (!bounds.saysNothing()) {
                out.put(field, bounds);
            }
        });
        // Which values may stand at each name is read off the reading and not worked out here. What
        // a name admits is the sets of the subjects it is filed under met, which takes a machine —
        // and the purse that pays for it is the one the clauses were read under, which is the
        // reading's and stays there.
        //
        // Every one of them and not only the fields: what a name wraps is at no name of its own,
        // and it is what a reader of a newtype asks about.
        //
        // Resolved here rather than handed over as atoms. An atom is a name the seeding gave a shape
        // and means nothing once the reading that named it is gone, so a caller holding one could
        // only ask the domain it came from — which is this one, while it is still here.
        Map<RuleKey, NumericDomain.Bounds> holds = new LinkedHashMap<>();
        seeded.heldAtoms().forEach((field, atom) -> {
            if (field.isTheValueItself()) {
                return;
            }
            NumericDomain.Bounds bounds = seeded.numbers().boundsOf(atom);
            if (!bounds.saysNothing()) {
                holds.put(field, bounds);
            }
        });
        // Classifying the rules is a second reading of every one of them, and the bounds are the
        // whole of what a caller filling a row needs. Asked when the answer is, and not before.
        // Every subject a name answers to, filed under the name, in the order the value declares
        // them. A proof that names a place is settled by this order: read off a domain's own map,
        // the place named would be the one whose clause was read first.
        SequencedMap<FactSubject, RuleKey> placeOf = new LinkedHashMap<>();
        seeded.written().forEach(field ->
                seeded.named(field).forEach(term -> placeOf.putIfAbsent(term, field)));
        return new FieldDomains(Map.copyOf(out), Map.copyOf(holds), Map.copyOf(seeded.admitted()),
                Map.copyOf(seeded.unreadAt()), Set.copyOf(seeded.notSeparated()),
                seeded.reading().directs(), seeded.reading().noLines(),
                seeded.reading().withoutAnEnd(), seeded.reading().aboutOneCoordinate(),
                reach.withoutParts(),
                seeded.reading().raised(), seeded.reading().raisedByPart(),
                seeded.reading().standing(), seeded.reading().naming(), seeded.took(),
                seeded.reading().narrowers(),
                seeded.notGathered(), seeded.handedOn(), placeOf,
                seeded.constraints(), seeded.asStated(), named, reading, settled,
                seeded.unreadOfEveryValue(), seeded.atoms(), seeded.held(),
                seeded.readings(), seeded.spaces(), seeded.computed(), seeded.stringMachines(),
                // What the revision has worked out, which is what a counterfactual of this reading
                // borrows its work from.
                reading.readings().revision(),
                seeded.endsLeftOpen(), seeded.boundsLeftOpen(), seeded.derived(),
                seeded.settledOrder(), seeded.orderedRegions(), inherited, seeded.guarantees(),
                seeded.readBack(), seeded.together());
    }

    /**
     * An end one clause of this record places on one coordinate of it, and the rule that placed
     * it.
     *
     * <p>Not a bound the range happens to have. {@link #at} answers what may stand at a name, which
     * every rule reaching it takes part in; this answers which clause said where it stops, which only
     * a clause naming that one coordinate and a constant does. A line may be drawn at one of these
     * and at nothing else (ADR-0090), so handing back the range instead would make a relational rule
     * into a partition of a place it never mentioned.
     *
     * @param at    which number at which name the end is on. The number and not a name beside a
     *              flag: one name carries more than one, and which of them an end is on is what
     *              the operation beside the name says
     * @param from  what this reading established about what put the end here. The evidence and not
     *              the line it comes to: which lines an end is owed to is a question about the end,
     *              and this is one piece of what was found there
     *              ({@link DeclaredBounds.End#drawn})
     * @param lower whether this bounds the coordinate below; otherwise above
     */
    public record Placed(NumberAt<RuleKey> at, LineProvenance from, boolean lower,
                         Endpoint end) {

        /** What the value's rules call where the end sits. Never which number it is on: that is
         *  {@link #at}, and reading one off the other is what the pair exists to stop. */
        public RuleKey path() {
            return at.position();
        }

        /** Which conjunct is behind the end, which is what a rule is named by. Both answers have
         *  one, and which of the two this is is what says how much is known about the statements
         *  under it. */
        public PartId<RuleRef.Invariant> part() {
            return from.part();
        }
    }

    /**
     * One conjunct this reading recognised as a comparison and got no end out of, handed on for
     * another reading to make what it can of.
     *
     * <p><b>Not {@link NoLine}, and neither one implies the other.</b> That is a finding: this
     * reading owed a line, could not draw one, and says so to an author. This is a hand-over: a
     * conjunct leaves here with nothing settled about it, and what it comes to is the next
     * reading's answer. A rule that names a value is the case that tells them apart — an equality
     * and a disequality place no end and are no failure of anything, so they are handed on and
     * nothing is reported. Built from the findings, the hand-over carried whatever the report
     * happened to have a sentence for, and a rule this reading owes nothing about could not be
     * passed along at all.
     *
     * <p>Nothing settled, save whether the arithmetic named an operation no form says. Which line a
     * comparison draws is the next reading's to say, and it may read what this one set aside: the
     * two name numbers with different atoms. But where the arithmetic stopped at an operation it
     * names — a product of two values that are not constants, a quotient by one — every place the
     * comparison names is told that no line on its values says it, and that is said of the
     * comparison and not of this reading's atoms.
     *
     * <p>What the conjunct states, and not the node it was written as. Which number it is about,
     * and what it does to that number, are the next reading's to establish in its own vocabulary —
     * said here, this would be the reading that placed no end answering the question it just failed
     * to answer. What it compares, though, is not that question: it is what this reading was handed
     * and had to establish to get this far, and a reader given the node instead reads the operator
     * again — which, for a rule written under a denial, is the comparison that holds exactly where
     * the rule does not.
     *
     * @param statement which statement of which conjunct it is, as the reading that arrived at it
     *                  names it. The statement and not the conjunct: a conjunct written under a
     *                  denial states one comparison per leaf, and named by the conjunct the second
     *                  of them is the first handed on again
     * @param states    what the conjunct compares and what it claims of the two sides
     * @param wrote     where the author wrote it, for whoever reports about the clause. A position
     *                  and not the expression, so there is nothing here to read a meaning off a
     *                  second time
     * @param root      the clause this conjunct was read out of. Carried because a reader below
     *                  asks whether an expression answers a value, which is rooted: the sides of
     *                  the comparison are what a binding above them is evaluated before, and read
     *                  as trees of their own they have that name free. Not a meaning to read off a
     *                  second time — nothing here reads the tree, and whoever asks the rooted
     *                  question needs to be able to name it
     * @param noFormSaysIt whether the arithmetic stopped in a side at an operation it names as one
     *                  no form says, which each place the comparison names is told. A line the
     *                  next reading drew of it would say of the same comparison that a line says it
     */
    public record WithoutAnEnd(InvariantStatementId statement, StatedComparison states,
                               SourcePos wrote, Core root, boolean noFormSaysIt) {

        public WithoutAnEnd {
            if (statement == null || states == null || wrote == null || root == null) {
                throw new IllegalArgumentException("a conjunct handed on is some clause's"
                        + " comparison, written somewhere, read out of that clause");
            }
        }

        /** Which conjunct the statement is of, which is what a rule is named by. */
        public PartId<RuleRef.Invariant> part() {
            return statement.part();
        }
    }

    /**
     * One authored conjunct whose quantity is over exactly one coordinate.
     *
     * <p><b>Read off the canonical quantity and not off how a side was spelled.</b> Which number a
     * rule is about is what its arithmetic came to: {@code value * 2 >= 4} is about the value and
     * leaves it at two, and a reader looking for a bare name on one side finds none and calls it a
     * rule about nothing. The same reading was already made for a {@code guard}'s comparison, where
     * {@code a + 1 <= 10} had been classified as naming no position.
     *
     * <p><b>Whether an end was read from it is no part of what this is.</b> A rule ordering the
     * values, one naming a value, one holding the value away from one and one whose arithmetic no
     * end could be read from are four ways of leaving a coordinate somewhere, and which of them is
     * which decides nothing about who accounts for where it stops: {@code value >= 2} and
     * {@code value * 2 >= 4} each put the values at two, and a population split by end-shape can
     * attribute the end to one of them and not the other. Written into the identity, that split
     * comes back as "this one is direct, so it is no candidate".
     *
     * <p>Exactly one coordinate. A rule over a form on two of them is about the pair, and an end
     * attributed to it at either would be an end of a number the rule does not divide — that rule
     * draws its line as a relation and is owed a row there instead.
     *
     * <p>What such a rule does to the number is not here and is not this reading's: it is read by
     * asking what the rules leave the coordinate without it, and comparing ({@link #movedEndsOf}).
     *
     * <p><b>The part and not what inside it was read.</b> This is what a counterfactual reading is
     * asked without, and what such a reading can be asked without is a part its author wrote: an
     * author told a rule holds an end rewrites the conjunct they typed, and half of a rule named
     * through a helper is not something they can take away. So a part stating two rules that both
     * reach one number is one candidate here — carrying the subtree each was read from, it was two,
     * and a reading asked without either of them was asked without the part they share, which named
     * the same part twice as holding an end it holds once.
     *
     * <p><b>And the statements of it that reached this number, kept beside the part.</b> They are
     * not what the counterfactual intervenes on and they are what an answer about this number is
     * told apart by: a conjunct reaching two numbers is one candidate at each of them, and the two
     * are one thing said twice unless each says which of the conjunct's statements it is about.
     *
     * <p>Which part it is is read off them rather than held beside them, so that a candidate has one
     * way to the rule it is about and cannot be built naming two.
     *
     * @param at         the number its quantity is over
     * @param statements the statements of one part which reached this number
     */
    public record AboutOneCoordinate(NumberAt<RuleKey> at,
                                     Set<InvariantStatementId> statements) {

        public AboutOneCoordinate {
            if (at == null) {
                throw new IllegalArgumentException("a quantity over one number is some rule's");
            }
            statements = Set.copyOf(statements);
            if (statements.isEmpty()) {
                throw new IllegalArgumentException(
                        "a candidate is something one part of a rule states");
            }
            if (statements.stream().map(InvariantStatementId::part).distinct().count() != 1) {
                throw new IllegalArgumentException(
                        "a candidate is the statements of one part: " + statements);
            }
        }

        /** Which part of which rule it is, which every one of its statements is of. */
        public PartId<RuleRef.Invariant> part() {
            return statements.iterator().next().part();
        }

    }

    /**
     * A rule about where one coordinate's values stop that this reading placed no end from, and
     * what stopped it.
     *
     * <p>The other half of {@link Placed} and produced by the same reading of the same clause, which
     * is what keeps the two from disagreeing about what a rule is. Read by a walk of its own, a
     * second reader answered for the clauses on the type standing at a name and knew nothing of the
     * ones written on the value it sits in — so a clause of a record was dropped without a word
     * while a {@code guard} of the same shape named both the places it compared (ADR-0090).
     *
     * <p>One per name the rule writes, since a rule relating two coordinates is filed under
     * neither of them alone.
     *
     * @param at   where the coordinate sits, and which of the numbers there the end was to be on.
     *             One name carries both — a {@code String} bounded on its length has an end on the
     *             count and values of its own — and a rule stopped at one of them is no account of
     *             the other, so the two travel together
     * @param part which part of which rule this is. A rule is read a part at a time and a reason
     *             belongs to the one it came out of: asked of the rule and the name alone,
     *             {@code x <= y && x <= 10 * 2} said its bound went unread because a comparison
     *             relates two places, which is what the part beside it does. Named rather than read
     *             back off the text: a reader holding the expression alone has no way to say which
     *             of two identical parts it is
     * @param read the part itself
     * @param sentTo where a reader goes about it: the call the arithmetic stopped at where that is
     *             why, and the rule itself otherwise
     * @param why  what would have to change before this rule could be a line, in this compiler's
     *             own terms
     */
    public record NoLine(NumberAt<RuleKey> at, PartId<RuleRef.Invariant> part, Core read,
                         RuleSite sentTo, BlockReason.RuleWithoutLineReason why) {

        /** A rule without a line that is sent to the rule itself. */
        NoLine(NumberAt<RuleKey> at, PartId<RuleRef.Invariant> part, Core read,
               BlockReason.RuleWithoutLineReason why) {
            this(at, part, read, RuleSite.theRuleItself(), why);
        }

        /** What the value's rules call where the end was to have been placed. */
        public RuleKey path() {
            return at.position();
        }

        /** What tells two of these apart: all of it, with the figures its reason was met at left
         *  out ({@link BlockReason#factOf}). Two calls that stop one part at one place are two
         *  things to look at. */
        Object key() {
            return List.of(at, part, read, sentTo, BlockReason.factOf(why));
        }

        /** Two readers' account of one of these, as one, met at every figure either met it at. */
        NoLine together(NoLine other) {
            return new NoLine(at, part, read, sentTo, BlockReason.together(why, other.why));
        }
    }

    /**
     * One rule, one coordinate: the question of where the values there stop.
     *
     * <p>What a reader of an accounting asks about, and the key its answer is held under. A rule is
     * read a conjunct at a time and any number of them may draw the same line, so the parts are not
     * this — held under them, an answer had to be put back together from whatever rows a finer key
     * happened to hold.
     */
    public record BoundaryQuestion(RuleRef.Invariant from, NumberAt<RuleKey> at) {}

    /**
     * A boundary question the reading of ends did not answer, and everything behind it.
     *
     * <p><b>One reason and several conjuncts, which are two different multiplicities.</b> Which
     * limit stopped the reading is read off the coordinate — a carrier lines are drawn on wants a
     * reader for the form, and one nothing draws a line on wants the carrier
     * ({@link UnreadComparison#whereALineWouldFall}) — so every part of the rule that raises this
     * question comes to the same word. How many parts are standing behind it is what an author has
     * left to lift, and that is its own count.
     *
     * <p>Made where the question is raised and not gathered from the findings afterwards. Gathered,
     * the answer was whatever the rows filed under a finer key came to, and the day two of them
     * differed a reader would have been handed both with nothing saying which the question's is.
     *
     * <p><b>A part met afterwards adds itself and cannot bring a reason.</b> {@link #and} takes the
     * part and nothing else, so there is never a second word to reconcile — and no place where one
     * could be dropped for being second. Written the other way, with each part making a whole
     * answer and the two merged, the merge had to choose, and choosing quietly is a worse version
     * of the gathering this replaced: it turns a producer that has come apart into one word decided
     * by the order the conjuncts are written in.
     *
     * @param conjuncts the parts of the rule still standing behind it, in the order they are
     *                  written
     */
    public record BoundaryStanding(
            BlockReason.RuleReadingStopped why,
            List<PartId<RuleRef.Invariant>> conjuncts) {

        public BoundaryStanding {
            if (why == null) {
                throw new IllegalArgumentException("a question left standing says why");
            }
            if (conjuncts.isEmpty()) {
                throw new IllegalArgumentException(
                        "and says which part of the rule is standing behind it");
            }
            conjuncts = List.copyOf(conjuncts);
        }

        /** The same answer, with {@code part} standing behind it too. */
        BoundaryStanding and(PartId<RuleRef.Invariant> part) {
            if (conjuncts.contains(part)) {
                return this;
            }
            List<PartId<RuleRef.Invariant>> both = new ArrayList<>(conjuncts);
            both.add(part);
            return new BoundaryStanding(why, both);
        }
    }

    /**
     * The declarations that moved where the coordinate at {@code path} stops, and none where the
     * ones relating it to something else left it where it would be without them.
     *
     * <p>Which declaration wrote the relation, and not which value the coordinate sits in. The same
     * relation can be written on the record, on a record inside it, or on a name wrapped round
     * either, and an edge said to have been taken in by a declaration holding no clause about the
     * pair sends a reader to a line that is not there.
     *
     * <p>Several where several hold it, in one order whoever found them. Which of them settled the
     * number is not always a question this can answer — a bound arrives along a path through the
     * differences and clauses can reach an end only together — and {@link EndNarrowing} says which
     * of its questions an answer came out of, including the one where none of them told the
     * candidates apart.
     *
     * <p>None where {@code left}, the end asked about, is not where the clauses alone stop it: a
     * coordinate the program stops at working a clause out is moved by no declaration's relation.
     */
    private List<TypeSymbol.AtModule> narrowedBy(RuleKey path, Endpoint left, boolean lower) {
        List<TypeSymbol.AtModule> candidates = narrowers.get(path);
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        NumericDomain.Bounds here = statedOn(path);
        Endpoint end = here == null ? null : lower ? here.min() : here.max();
        if (end == null || !end.equals(left)) {
            return List.of();
        }
        return EndNarrowing.read(end, candidates,
                removed -> endWithout(removed, path, lower)).names();
    }

    /**
     * Where the coordinate at {@code path} stops on the side asked for, read again without the
     * clauses of the declarations {@code removed} names.
     *
     * <p>Which reading an end is compared against is the whole of what {@link EndNarrowing} means by
     * an answer, and a second way of standing one up is a second place for that comparison to be
     * written a different way round.
     */
    private Endpoint endWithout(Set<TypeSymbol.AtModule> removed, RuleKey path, boolean lower) {
        NumericDomain.Bounds bounds = readAgain(InvariantChecker.Reach.withoutClausesOf(removed),
                path, FieldDomains::statedOn);
        return bounds == null ? null : lower ? bounds.min() : bounds.max();
    }

    /**
     * This value read again without the rules {@code parts} name, everything else it says being
     * read.
     *
     * <p>For a reader that asks what the rest of the rules leave a position once rules it has shown
     * to hold nothing a row at its line needs are put aside. The reading is the one every
     * counterfactual here is, made once for the same rules left out.
     */
    public FieldDomains leavingOut(Set<PartId<RuleRef.Invariant>> parts) {
        return parts.isEmpty() ? this : counterfactual(InvariantChecker.Reach.withoutParts(parts));
    }

    /**
     * What {@code asked} answers of where the numbers at {@code path} stop, in this value read
     * again as far as {@code reach} says.
     *
     * <p>Only the fields some rule reads together with the one {@code path} is in can answer it
     * ({@link FieldsReadTogether}), so only those are read. Where no rule of this declaration reads
     * that field, what it is left is what its own type leaves it, and the question is that
     * declaration's — asked there, every place of that type is answered by one reading.
     *
     * <p>Every field is read where the rules leave no value, since what refuses it may be about any
     * of them and then nothing any field is left is a value.
     */
    NumericDomain.Bounds readAgain(InvariantChecker.Reach reach, RuleKey path,
                                   BiFunction<FieldDomains, RuleKey, NumericDomain.Bounds> asked) {
        if (path.isTheValueItself() || together.isEmpty() || leavesNoValue()) {
            return asked.apply(counterfactual(reach), path);
        }
        String field = path.steps().getFirst();
        FieldsReadTogether read = together.get(field);
        if (read.rules().isEmpty() && settled.isEmpty()
                && source.fieldTypes().of(named).get(field)
                        instanceof Type.Ref(TypeSymbol.AtModule type)
                && source.kinds().of(type.key()) == DeclarationKind.PRODUCT) {
            return readingOf(type).readAgain(reach, path.withinItsFirstField(), asked);
        }
        return asked.apply(counterfactual(reach.about(read)), path);
    }

    /** {@link #infeasible}, asked once and of the machines this reading made. */
    private boolean leavesNoValue() {
        Boolean known = noValue;
        if (known == null) {
            known = infeasible(StringMachineAnswers.borrowing(stringMachines, revision));
            noValue = known;
        }
        return known;
    }

    /**
     * This value read again as far as {@code reach} says, made when the first question asks for
     * it.
     *
     * <p>What it comes to is decided by which rules are read: not by the name the question was
     * asked at, and not by which side of a coordinate is being attributed.
     *
     * <p>The one place a counterfactual of this reading is stood up, so that what one is — the
     * declaration, its source, what it may spend, what it leaves out, and what it is handed rather
     * than builds ({@link DeclarationReadings#borrowing}) — is settled once. The
     * questions that leave the same rules out get the reading that was made: both ends of a
     * coordinate leave the same rules out, a declaration reaching several of a record's names
     * leaves them out again at each of them, and the questions {@link EndNarrowing} puts ask for
     * the reading without every candidate and the one without a single candidate, which where
     * there is one candidate are the same reading.
     */
    private FieldDomains counterfactual(InvariantChecker.Reach reach) {
        return counterfactuals.computeIfAbsent(reach, _ -> of(named,
                RuleReadingContext.of(source, policy,
                        DeclarationReadings.borrowing(named == null ? null : named.key(),
                                stringMachines, revision),
                        today),
                settled, reach, inherited));
    }

    /**
     * {@code named} read again without {@code parts}, for the reading of it under way: what the
     * rest of the rules leave once those conjuncts are taken away.
     *
     * <p>Asked from inside the declaration's own reading, before there is a value of this type to
     * ask it of, so what is borrowed is the machines that reading has come to so far
     * ({@code machines}) — and the reading made here keeps what it builds to itself, as every
     * counterfactual does ({@link DeclarationReadings#borrowing}).
     */
    static FieldDomains withoutParts(TypeSymbol.AtModule named,
                                     InvariantChecker.Inherited inherited,
                                     RuleReadingContext reading,
                                     Set<PartId<RuleRef.Invariant>> parts, StringFacts machines) {
        return of(named,
                reading.forACounterfactual(named == null ? null : named.key(), machines),
                Map.of(), InvariantChecker.Reach.withoutParts(parts), inherited);
    }

    /** What a rule of this value states of every element of the container at {@code place}. */
    public List<ElementGuarantee> guaranteesAt(RuleKey place) {
        return guarantees.getOrDefault(place, List.of());
    }

    /**
     * The same rules with these coordinates settled, for a caller building a value at a position
     * under them.
     *
     * <p><b>The clauses are not read again.</b> A settling is an equality on an atom taken onto
     * everything else the clauses came to, which is exactly what the reading does with one at the
     * end of its own work ({@link ConstraintState#settling}) — so stating it here and stating it
     * there are the same statement, and reading a declaration once per settled number is paying
     * for the clauses over again to arrive where this already is.
     *
     * <p>Not {@link #constraintsOver}. What a caller composing a value wants is where one position
     * stops and how many it holds, which is a question one value's rules answer alone; what a caller
     * reading an input wants is the constraints themselves, said together with another parameter's
     * before anything is settled — so the two are handed over as two, and neither of them can be
     * asked for the other.
     */
    public Composing composing(Map<NumberAt<RuleKey>, Count> fixed) {
        ConstraintState<FactSubject> settledIn = settling(constraints, fixed);
        return new Composing(settledIn,
                asStated == constraints ? settledIn : settling(asStated, fixed), atomAt, countAt,
                this::keptApartAt, this::admits, this::classAt, this::orderedRegionAt);
    }

    /**
     * The rules these came to, about the same subjects under a caller's names.
     *
     * <p>For a caller that holds the readings of several values at once and has to say what they
     * leave together. What a rule says is a relation between subjects, and it says the same thing
     * whatever they are called — so what is handed over is these rules renamed and never a fresh
     * reading of the declaration.
     *
     * <p>Nothing settled. A caller that fixes a position does so over everything it holds, once and
     * in its own names, after the readings are said together; settled here, the same position would
     * be settled once per reading that names it, and the answer the caller keeps would turn on what
     * it fixed.
     *
     * <p><b>The whole state and not the numbers alone.</b> Which values a name admits, which
     * predicates hold and where an ordering stops are as much a part of what the rules leave as
     * the arithmetic is, and a caller given the numbers alone would have to ask this reading
     * whether anything is left — which makes two answerers of one question, the weaker of them
     * the one with a place to name, and which of them speaks settled by the order they are asked
     * in. Handed over whole, the caller has one state to ask and this has none.
     *
     * <p><b>Every subject a rule is about is carried, whether or not the caller has a coordinate
     * for it.</b> A reading relates subjects at coordinates and subjects at none, and a rule
     * reaching one of the latter still holds two of the former apart: left behind, that rule
     * would be gone and what the rules leave would come back wider than it is. So a subject with
     * no coordinate is named by {@code otherwise}, out of the subject itself, and the caller is
     * given something to be equal to rather than something to read — what makes two of them one
     * subject was settled here, and a caller inventing its own answer to that would put two
     * apart or two together.
     *
     * <p>The naming is held to naming two subjects two subjects, across every domain of
     * <em>this</em> reading at once ({@link InjectiveRenaming}). A caller whose {@code named}
     * and {@code otherwise} send two of these subjects to one name is told so rather than handed
     * a state where a predicate of one subject settles another and an ordering of one bounds
     * another. What keeps two readings apart is not this — each of them is renamed under a
     * renaming of its own — and is whatever the caller's names carry of where a subject came
     * from.
     */
    public <B> Carried<B> constraintsOver(Function<NumberAt<RuleKey>, B> named,
                                          Function<TotalSpokenOf, B> totals,
                                          Function<Object, B> otherwise,
                                          CanonicalOrder<B> order) {
        Map<FactSubject, NumberAt<RuleKey>> where = new LinkedHashMap<>();
        atomAt.forEach((path, atom) -> at(where, atom, NumberAt.valueOf(path)));
        countAt.forEach((path, counted) -> at(where, counted.atom(),
                NumberAt.takenAsItStands(path, counted.by())));
        // And every other subject this reading knows a name for, which is what a caller can
        // name and what these two maps are narrower than: they hold the numbers, and a name
        // holds whatever stands there. Left to `otherwise`, a subject of a name would be
        // carried as something to be equal to and nothing more — so a rule of one value about a
        // name its cases share and a rule of the case about the same name would arrive as two
        // subjects, and every reading that has no word for a number would stop meeting at the
        // narrowing.
        namedBy.forEach((atom, path) -> {
            if (!where.containsKey(atom)) {
                at(where, atom, NumberAt.valueOf(path));
            }
        });
        // And a total of a container this value names, under the name the caller gives the number
        // it is, where it gives one: the term a body reading the same total holds, so what the
        // rules say of it reaches whoever asks about that term. A name some other subject has
        // already is left to `otherwise`, which keeps two subjects two — two writings of one
        // total the rules did not see as one are then related by nothing, which is wider and never
        // wrong.
        Set<B> taken = new HashSet<>();
        where.values().forEach(claim -> taken.add(named.apply(claim)));
        Map<FactSubject, B> asTotals = new HashMap<>();
        for (FactSubject atom : constraints.numbers().atomsSpokenOf()) {
            TotalSpokenOf total = where.containsKey(atom) ? null : totalOf(atom.identity());
            B name = total == null ? null : totals.apply(total);
            if (name != null && taken.add(name)) {
                asTotals.put(atom, name);
            }
        }
        InjectiveRenaming<FactSubject, B> naming = InjectiveRenaming.of(atom -> {
            NumberAt<RuleKey> claim = where.get(atom);
            B total = claim == null ? asTotals.get(atom) : null;
            return claim != null ? named.apply(claim) : total != null ? total
                    : otherwise.apply(atom);
        });
        // Spelled, because what a caller does with these is name a place to a reader. The
        // names themselves belong to the value whose rules these are, and a caller holding the
        // state has renamed its subjects to its own.
        SequencedMap<B, String> carried = new LinkedHashMap<>();
        namedBy.forEach((atom, path) -> carried.put(naming.apply(atom), path.toString()));
        return new Carried<>(constraints.renamed(naming, order), carried);
    }

    /**
     * One number filed at one coordinate.
     *
     * <p>Refused rather than overwritten where a subject arrives at two of them. Two coordinates
     * that are one number is this reading saying something a caller has two names for, and
     * whichever of them went unnamed would be a coordinate the constraints say nothing about —
     * so what the caller was told the rules leave there would be everything.
     */
    private static void at(Map<FactSubject, NumberAt<RuleKey>> where, FactSubject atom,
                           NumberAt<RuleKey> claim) {
        NumberAt<RuleKey> had = where.put(atom, claim);
        if (had != null && !had.equals(claim)) {
            throw new IllegalStateException("one number is at `" + had.position() + "` and at `"
                    + claim.position() + "`, so neither name is the whole of it");
        }
    }

    /** {@code state} with an equality on each settled coordinate taken onto it. */
    private ConstraintState<FactSubject> settling(ConstraintState<FactSubject> state,
                                                  Map<NumberAt<RuleKey>, Count> fixed) {
        ConstraintState<FactSubject> taken = state;
        for (Map.Entry<NumberAt<RuleKey>, Count> each : fixed.entrySet()) {
            NumberAt<RuleKey> where = each.getKey();
            FactSubject atom = subjectAt(where.position(), where.of());
            NumberSpace space = atom == null ? null : spaces.get(atom);
            // A coordinate no range is taken of here settles nothing, which is less than the caller
            // said and is the safe direction: what is left is wider than what they asked about.
            if (space != null) {
                taken = ConstraintState.settling(taken, atom, each.getValue(), space);
            }
        }
        return ComputedNumbers.settled(taken, computedNumbers);
    }

    /**
     * One value's rules with some of its coordinates settled, read for building a value under them.
     *
     * <p>Not a {@link FieldDomains}. What it answers is read off the
     * constraints as they now stand, so a position is told where it stops under everything chosen
     * before it — which is the reading a search choosing one position at a time is entitled to, and
     * the one it would otherwise get by reading the declaration over at every position.
     */
    public static final class Composing {

        private final ConstraintState<FactSubject> constraints;
        /** The clauses alone under the same settling ({@link FieldDomains#asStated}). */
        private final ConstraintState<FactSubject> asStated;
        private final Map<RuleKey, FactSubject> atomAt;
        private final Map<RuleKey, Counted> countAt;

        /** What the rules keep the elements at each place apart at, which no settling moves:
         *  the reading this was taken off answers it ({@link FieldDomains#keptApartAt}). */
        private final Function<RuleKey, List<List<String>>> keptApartAt;

        /** Which values may stand at each place, as the reading this was taken off has them
         *  ({@link FieldDomains#admits}). */
        private final Function<RuleKey, AdmissibleSet> admits;

        /** The class the values at each place are held to, as the reading this was taken off has
         *  it ({@link FieldDomains#classAt}). A settling only takes values away, so a class read
         *  before it still holds every value left after it. */
        private final Function<RuleKey, HeldClass> classAt;

        /** What the order leaves each place, or null where no rule of it stops the place, as the
         *  reading this was taken off has it ({@link FieldDomains#orderedRegionAt}). Met with where
         *  the value stops under the settling, which only takes values away. */
        private final Function<RuleKey, OrderedRuns> orderedAt;

        private Composing(ConstraintState<FactSubject> constraints,
                          ConstraintState<FactSubject> asStated,
                          Map<RuleKey, FactSubject> atomAt, Map<RuleKey, Counted> countAt,
                          Function<RuleKey, List<List<String>>> keptApartAt,
                          Function<RuleKey, AdmissibleSet> admits,
                          Function<RuleKey, HeldClass> classAt,
                          Function<RuleKey, OrderedRuns> orderedAt) {
            this.constraints = constraints;
            this.asStated = asStated;
            this.atomAt = atomAt;
            this.countAt = countAt;
            this.keptApartAt = keptApartAt;
            this.admits = admits;
            this.classAt = classAt;
            this.orderedAt = orderedAt;
        }

        /**
         * What a caller building a value at {@code path} chooses against.
         *
         * <p>The value's own range and what it holds are handed over together and stay apart
         * ({@link Held}). A caller filling a position needs both — which values may stand there,
         * and how many a collection there must hold — and the two are numbers of different things.
         *
         * <p>And which values may stand there, as the reading has them before anything is
         * settled. A settling only takes values away, so the set read before it is still an upper
         * bound after it — and a set is what says which of a type's values the rules leave, which
         * no range on a string or on the cases of an enumeration can.
         */
        public ConstructionLimits at(RuleKey path) {
            if (path == null) {
                return ConstructionLimits.NONE;
            }
            // The value itself is where its rules leave it and of the class they hold it to, as a
            // field is: a whole newtype nobody reads is chosen by them. How much it holds and which
            // values may stand there are what a caller builds it of.
            if (path.isTheValueItself()) {
                return ConstructionLimits.of(
                        constraints.numbers().isBottom() ? ChosenIn.ANYWHERE
                                : chosenIn(atomAt.get(path)),
                        orderedAt.apply(path), null, ConstructionLimits.NONE.admits(),
                        classAt.apply(path));
            }
            Counted counted = countAt.get(path);
            NumericDomain.Bounds held = counted == null ? null
                    : saidOf(chosenIn(counted.atom()).run());
            List<List<String>> apart = keptApartAt.apply(path);
            Held holds = held == null && apart.isEmpty() ? null
                    : new Held(held == null ? NumericDomain.Bounds.OPEN : held, apart);
            // Numbers that admit no assignment leave the value nowhere, which is an answer and not
            // a pair of open ends: read as those, a settling the rules refuse would offer every
            // value there is.
            if (atomAt.get(path) != null && constraints.numbers().isBottom()) {
                return ConstructionLimits.leavingNothing(holds, admits.apply(path),
                        classAt.apply(path));
            }
            return ConstructionLimits.of(chosenIn(atomAt.get(path)), orderedAt.apply(path),
                    holds, admits.apply(path), classAt.apply(path));
        }

        /** Where a value of one subject is chosen: between the ends the program works the clauses
         *  out at, told apart from the ends the clauses place. */
        private ChosenIn chosenIn(FactSubject atom) {
            if (atom == null) {
                return ChosenIn.ANYWHERE;
            }
            NumericDomain.Bounds stated = asStated.numbers().boundsOf(atom);
            NumericDomain.Bounds held = asStated == constraints ? stated
                    : constraints.numbers().boundsOf(atom);
            return new ChosenIn(held, new NumericDomain.Bounds(
                    stated.min() == null ? held.min() : null,
                    stated.max() == null ? held.max() : null),
                    constraints.numbers().apartAt(atom));
        }

        /** {@code bounds}, or null where they say nothing. */
        private static NumericDomain.Bounds saidOf(NumericDomain.Bounds bounds) {
            return bounds.saysNothing() ? null : bounds;
        }
    }

    /**
     * What a caller composing a value at one position chooses against.
     *
     * <p>A projection of constraints and not a reading. Every other answer of a
     * {@link FieldDomains} is worked out while the declaration is being read; these two are read
     * off the state the clauses came to, so they can be asked again of that state with a coordinate
     * settled into it — which is the whole reason a search choosing one position at a time does not
     * have to read the declaration once per position it chooses.
     *
     * @param chosen  where the value standing at the position is chosen — the ends around
     *                {@code ordered} wherever that holds a value
     * @param ordered what the order leaves the value, met with every rule this was worked out of:
     *                one run, runs apart, or none, which is a position no value can stand at.
     *                Null where no rule of the order stops it short of {@code chosen}
     * @param held    how many a collection there holds, or null where no rule counts it
     * @param admits  which values may stand at the position, read in full and naming none where
     *                the rules say nothing about which
     * @param heldTo  the class the value there is held to besides where it stops: a value chosen
     *                between the ends is one of the class, or the rules refuse it
     */
    public record ConstructionLimits(ChosenIn chosen, OrderedRuns ordered,
                                     Held held, AdmissibleSet admits, HeldClass heldTo) {

        public ConstructionLimits {
            if (chosen == null || admits == null || heldTo == null) {
                throw new IllegalArgumentException(
                        "a position says which values may stand there, every one of them included,"
                                + " and which class they are of, which is none where it is none");
            }
            if (ordered != null && !ordered.holdsNothing()
                    && !ordered.hull().equals(new OrderedInterval(
                            chosen.run().min(), chosen.run().max()))) {
                throw new IllegalArgumentException("where the value stops is the ends around what"
                        + " the order leaves it: " + chosen + " beside " + ordered);
            }
        }

        /** Where the value standing at the position stops, or null where nothing stops it. */
        public NumericDomain.Bounds values() {
            return chosen.run().saysNothing() ? null : chosen.run();
        }

        /** Whether a value can stand at {@code at}: where one is chosen, in a run the order leaves
         *  and of the class it is held to. */
        public boolean holds(Place at) {
            return chosen.holds(at) && (ordered == null || ordered.admits(at)) && heldTo.holds(at);
        }

        /**
         * The limits of a value the order leaves {@code ordered}, met with where {@code chosen}
         * stops it, and with the ends around what is left as where it stops.
         *
         * <p>Every shape the meet comes to is kept. One run is where the value stops, and is no
         * reason to drop what the order said; none is a position nothing can stand at, and is not
         * the range it was met with.
         *
         * @param ordered what the order leaves the position, or null where no rule of it stops it
         */
        public static ConstructionLimits of(ChosenIn chosen, OrderedRuns ordered,
                                            Held held, AdmissibleSet admits, HeldClass heldTo) {
            if (ordered == null) {
                return new ConstructionLimits(chosen, null, held, admits, heldTo);
            }
            OrderedRuns left = ordered.meet(OrderedRuns.of(
                    new OrderedInterval(chosen.run().min(), chosen.run().max())));
            if (left.holdsNothing()) {
                return new ConstructionLimits(chosen, left, held, admits, heldTo);
            }
            OrderedInterval around = left.hull();
            return new ConstructionLimits(
                    chosen.inside(new NumericDomain.Bounds(around.low(), around.high())),
                    left, held, admits, heldTo);
        }

        /**
         * What these limits and {@code other} leave the position together, which is what two
         * values' rules naming one position leave it.
         *
         * <p>Each answer is an over-approximation of the values a row may write there, so the
         * meet is too: it narrows by each value's rules and never takes out a value both admit.
         * Every part is met, and the order's region in whatever shape it comes to.
         */
        public ConstructionLimits meet(ConstructionLimits other) {
            OrderedRuns both = ordered == null ? other.ordered
                    : other.ordered == null ? ordered : ordered.meet(other.ordered);
            return of(chosen.meet(other.chosen), both, meet(held, other.held),
                    admits.narrower(other.admits), heldTo.and(other.heldTo));
        }

        /** Both answers about how many a collection holds: how many the two leave together, and
         *  every run either keeps the elements apart at. */
        private static Held meet(Held one, Held other) {
            if (one == null || other == null) {
                return one == null ? other : one;
            }
            List<List<String>> apart = new ArrayList<>(one.keptApart());
            apart.addAll(other.keptApart());
            return new Held(one.bounds().meet(other.bounds()), List.copyOf(apart));
        }

        /** The same limits, where the rules leave the value nothing at all. */
        static ConstructionLimits leavingNothing(Held held, AdmissibleSet admits,
                                                 HeldClass heldTo) {
            return new ConstructionLimits(ChosenIn.ANYWHERE, OrderedRuns.nothing(), held, admits,
                    heldTo);
        }

        /**
         * Where a value is chosen in, lowest first: each run the order leaves, or where the value
         * stops where the order says nothing more — and none where no value can stand.
         */
        public List<ChosenIn> runs() {
            return ordered == null ? List.of(chosen) : ordered.partsOf(null).stream()
                    .map(run -> chosen.inside(run == null ? NumericDomain.Bounds.OPEN : run))
                    .toList();
        }

        /** Whether the rules leave the position no value at all, so nothing is to be offered. */
        public boolean leavesNothing() {
            return ordered != null && ordered.holdsNothing();
        }

        /**
         * The values {@link #admits} names, which is what a value chosen out of a class is put to:
         * the values it is, or the values it keeps out — and every value where it names neither, as
         * a set read off a pattern does not.
         */
        public ValuesNamed valuesNamed() {
            return switch (admits.approximation()) {
                case ValueSet.Finite it -> new ValuesNamed(it.values(), true);
                case ValueSet.Cofinite it -> new ValuesNamed(it.excluded(), false);
                default -> ValuesNamed.EVERY;
            };
        }

        /**
         * Values a set names, and whether they are its values or the ones it keeps out.
         *
         * <p>Values and nothing that is not one, so two of these are equal exactly where they name
         * the same values — which a set holding a machine it was read through is not, and is why
         * this is its own type and not the set it was read off.
         *
         * @param values       the values named
         * @param areTheValues whether they are the set's values, rather than the ones it keeps out
         */
        public record ValuesNamed(Set<Value> values, boolean areTheValues) {

            public ValuesNamed {
                values = Set.copyOf(values);
            }

            /** Every value, which keeps none out. */
            public static final ValuesNamed EVERY = new ValuesNamed(Set.of(), false);

            /** The same values as a set a carrier can be asked of. */
            public ValueSet asASet() {
                return areTheValues ? new ValueSet.Finite(values)
                        : values.isEmpty() ? ValueSet.ANY : new ValueSet.Cofinite(values);
            }
        }

        /** A position the rules reach in no way. */
        public static final ConstructionLimits NONE =
                new ConstructionLimits(ChosenIn.ANYWHERE, null, null,
                        AdmissibleSet.complete(ValueSet.ANY), HeldClass.NONE);
    }

    /**
     * One value's rules in a caller's vocabulary, and what each of its subjects is called there.
     *
     * <p>The two together because they are read together and would disagree apart. A proof that
     * nothing is left names a place by looking a subject up in these, so a caller holding a state
     * renamed one way and these renamed another would have a proof pointing at a place the state
     * has no rule about — and nothing would say so, because both halves are well formed.
     *
     * @param named what the declaration's own rules call the place each subject is at, spelled.
     *              What a caller out here calls the same place is that caller's to write, since it
     *              is the one that knows what the value it read is a part of
     */
    public record Carried<B>(ConstraintState<B> constraints, SequencedMap<B, String> named) {

        public Carried {
            named = java.util.Collections.unmodifiableSequencedMap(
                    new java.util.LinkedHashMap<>(named));
        }
    }

    /**
     * What each clause reaching this value raises, keyed on the rule it is.
     *
     * <p>Questions and not answers. A clause is here whether or not anything took it in, which is
     * what makes it a list of what has to be settled rather than a list of what this compiler
     * managed — the second is what a completeness written per reader amounts to, and it says the
     * model was read in full for exactly as long as nobody adds a reader.
     */
    public Map<RuleRef.Invariant, Required> required() {
        return raised;
    }

    /**
     * Whether any rule at all was written about this value.
     *
     * <p>The declarations it spreads included, because a clause of one of those is a rule of every
     * value that spreads it — asked of the declaration's own clauses, a case that writes none of its
     * own would come back having said nothing while a spread clause of its was being read here.
     *
     * <p>Its own answer and not one read off something else. That a declaration is one clauses may
     * be written on is a different question, and every {@code data} answers it yes; that the rules
     * leave the bounds exactly representable is another, and a value with no rules answers it yes as
     * well, having lost nothing on the way to a box. Either taken for this says a value spoke when
     * it did not.
     */
    public boolean anythingWasWritten() {
        return !accounting().isEmpty();
    }

    /**
     * Every rule reaching this value, every question it raises, and what answered each.
     *
     * <p>The questions come from the rules and the answers from whichever reading took the rule in.
     * Which is the whole arrangement: an ordering bound and an equality raise the same question
     * about which values may stand at a name, and it is answered by the reading of ends in the
     * first case and by the reading of values in the second — so a completeness read off either
     * reading alone reports a model that was read in full as one this compiler could not read.
     */
    public Map<RuleRef.Invariant, RuleAccounting> accounting() {
        Map<RuleRef.Invariant, RuleAccounting> had = accounting;
        if (had != null) {
            return had;
        }
        Map<RuleRef.Invariant, RuleAccounting> out = new LinkedHashMap<>();
        raised.forEach((rule, required) ->
                out.put(rule,
                        RuleAccounting.of(rule, required, owed -> answered(rule, owed))));
        // Insertion order, which is the order the declaration writes its clauses. `Map.copyOf`
        // iterates in an order salted once per JVM run, and these reach a checked-in document.
        accounting = java.util.Collections.unmodifiableMap(out);
        return accounting;
    }

    /**
     * What answered one question of one rule.
     *
     * <p>One arm each, and no arm to fence off. A clause of a `data` is written about a name of
     * it or about a number at one, which is what the readings here answer about; a place between two
     * numbers is a comparison's and reaches no accounting of one value's clauses. That was a throw
     * here while the question was an obligation beside a subject and the pair admitted combinations
     * nothing raises.
     */
    private RuleAccounting.Outcome answered(RuleRef.Invariant rule, Owed owed) {
        return switch (owed) {
            case Owed.AdmittedValues it -> admissionAnswered(rule, it.path());
            case Owed.Boundary it -> boundaryAnswered(rule, it.on());
        };
    }

    /**
     * What answered "where does the line fall" for one rule at one name.
     *
     * <p>The reading that turns a clause into an end, asked for its own account. It keeps one where
     * a rule says where the values stop and no end came of it ({@link NoLine}), so the absence of
     * one is the reading having got there: either it placed the end, or it read the rule to the end
     * and found the order stops past where the rule points. The second is the line understood and
     * not a reading that fell short — whether a value can be written at it is a question about
     * composing a row, and no rule answers for that (#854).
     *
     * <p>Asked per rule and per name, as the admission question is. A bound on a field's own
     * type and a clause of the record about the same field are two rules, and an end read for one
     * says nothing about the other.
     *
     * <p><b>Looked up and not worked out.</b> The reading made this answer where it raised the
     * question, so what is here is a lookup under the question's own key. Put together from the
     * findings instead, an answer keyed at {@code (rule, coordinate)} was rebuilt out of rows keyed
     * at {@code (rule, conjunct, coordinate)} and came to whatever those rows held — which made a
     * question's word depend on a table nobody had asked it of, and left every reader downstream
     * looking at a list where the model has one answer.
     */
    private RuleAccounting.Outcome boundaryAnswered(RuleRef.Invariant rule,
                                                    NumberAt<RuleKey> where) {
        BoundaryStanding said = rule instanceof RuleRef.Invariant invariant
                ? standing.get(new BoundaryQuestion(invariant, where)) : null;
        return said == null
                ? new RuleAccounting.Outcome.Accounted(RuleAccounting.Reader.THE_END_READING)
                : new RuleAccounting.Outcome.Unaccounted(
                        new RuleAccounting.Why.TheEndReadingSays(said));
    }

    /**
     * What answered "which values may stand here" for one rule at one name.
     *
     * <p>Any reading that took the rule in will do, and that is the whole of it. A question is
     * unanswered exactly where no reading adopted the clause — not where the reading that names the
     * question was short of the rules at that name, which is a fact about that reading and is true
     * at every number an invariant bounds.
     *
     * <p>Asked per rule and never per name. One clause's failure is not the account of the
     * clause beside it: {@code value >= 1} leaves the reading of values short at a name, and
     * {@code value == 7} written beside it was taken in whole.
     */
    private RuleAccounting.Outcome admissionAnswered(RuleRef.Invariant rule, RuleKey at) {
        List<FactSubject> named = named(at);
        // A part of the rule nothing took in outranks everything else about it. An end placed by
        // one conjunct is not an account of the conjunct written beside it.
        if (took.anyLeftStanding(rule, named)) {
            return new RuleAccounting.Outcome.Unaccounted(
                    stoppedBy(rule, at, named));
        }
        // The reading that turns this clause into where the values stop, said by the end it placed.
        if (directs.stream()
                .anyMatch(d -> d.part().rule().equals(rule) && d.path().equals(at))) {
            return new RuleAccounting.Outcome.Accounted(RuleAccounting.Reader.THE_END_READING);
        }
        // And the readings that hold what a clause says about the values themselves, each said by
        // that reading at the point it adopted the clause.
        if (took.tookIn(rule, named)) {
            return new RuleAccounting.Outcome.Accounted(RuleAccounting.Reader.THE_VALUE_READING);
        }
        return new RuleAccounting.Outcome.Unaccounted(stoppedBy(rule, at, named));
    }

    /**
     * Everything the reading of values was stopped by, of {@code rule} at {@code named}.
     *
     * <p>What a rule is answerable for is asked of the rule and never of the name. Two clauses
     * reach one name and are short of this reading in two ways, and the name holds what both of
     * them came to — so a rule answered from there is named beside a limit that belongs to its
     * neighbour, which is the misattribution the whole accounting is asked per rule to avoid.
     *
     * <p><b>And what the name holds that no rule is answerable for, which is not a fallback.</b>
     * An allowance run down by everything a position admits is a fact about the answer and not
     * about any rule that paid into it ({@link UnreadReason.About#THE_ANSWER}), so
     * {@link ReadingEvidence#stoppedBy} refuses such a reason rather than filing it under a rule
     * and it is read off the name instead. It still
     * accounts for this question: the rule was read and the values its position may hold were not
     * worked out, so the question stands whatever else does. Taken only where the rule had nothing
     * of its own, a rule short in both ways went out short in one — an author rewrites the form and
     * the position is as wide as it was, for a limit nothing named.
     *
     * <p>Each in its own carrier, and neither made into the other. What a rule is answerable for
     * stands at a place an author wrote and what the answer was short of stands at no place at all,
     * so the two are held apart all the way out and a reader is never offered a source to look at
     * for the half that has none.
     *
     * <p>Both empty is the accounting coming apart. The rule was met by the walk that asks and by
     * nothing that reads, and neither the rule nor the position has a word for it.
     */
    private RuleAccounting.Why stoppedBy(RuleRef.Invariant rule, RuleKey at,
                                         List<FactSubject> named) {
        // What a rule is answerable for, as the facts it is answerable for. Asked for the reasons
        // alone here, the written places they were decided at would be gone one call before the
        // account that names the rule, and two facts about two clauses would arrive as one.
        Set<RuleShortfall> why = took.stoppedBy(rule, named);
        // Where the arithmetic stopped on a part nothing took in, which is the rule's as well and
        // is said beside what the reading of values could not take apart.
        Set<FormShortfall> form = took.stoppedOnTheForm(rule, named);
        // And what the answer this question waited on was short of, which is the name's and is
        // taken beside the rule's rather than where the rule has none of its own.
        Set<StoppedReading> answered = new LinkedHashSet<>();
        unreadByName.getOrDefault(at, List.of()).stream()
                .filter(each -> standsBesideARulesOwnAccount(each.why()))
                .forEach(answered::add);
        if (why.isEmpty() && form.isEmpty() && answered.isEmpty()) {
            throw new AStandingQuestionWithNoAccount(rule, named);
        }
        return new RuleAccounting.Why.TheValueReadingSays(why, form,
                took.decidedWhereTheArithmeticStopped(rule, why), new AnswerShortfalls(answered));
    }

    /**
     * Whether {@code why} accounts for a question a rule left standing without being filed under
     * the rule.
     *
     * <p>Named and asked once, because it is the whole of what the name is read for above: written
     * inline as a test of the shape a reason is not, a reason of the third kind would account for a
     * question out of a place nothing looked at. Its three answers are the three kinds a reason is
     * about, so a reason added to any of them is decided here rather than by where it happens to be
     * written.
     *
     * <p>A reason about the answer does: an allowance run down by everything a position admits is a
     * fact about what the rules come to and about none of them, so no rule is answerable for it and
     * none is filed — and the question of every rule whose position waited on that answer stands on
     * it. A reason about a rule does not come this way, being filed under its rule already. A reason
     * about neither accounts for nothing, which is what it says: the reading never got to the
     * position, so there is no question of a rule there for it to be an account of.
     */
    static boolean standsBesideARulesOwnAccount(UnreadReason why) {
        return switch (why.about()) {
            case THE_ANSWER -> true;
            case A_RULE, NEITHER -> false;
        };
    }

    /**
     * A question left standing that neither a rule nor the answer has an account of.
     *
     * <p>Two walks and one clause. A rule reaches this reading, which either adopts it or records
     * where it gave up; a question stands where nothing adopted it. So a question standing with no
     * account under the rule and none at the name either is the two coming apart — the rule was met
     * by the walk that asks and by nothing that reads.
     *
     * <p>Not a rule this has no words for. A question stands and nothing accounts for it, which is
     * two of this compiler's accounts disagreeing about what it asked. Answered as a rule it cannot
     * read, an author is told that this compiler has no word for what they wrote — a sentence about
     * their model, printed because of something that happened here.
     */
    static final class AStandingQuestionWithNoAccount extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        AStandingQuestionWithNoAccount(RuleRef rule, List<FactSubject> named) {
            super("a question stands that nothing accounts for: " + rule + " at " + named);
        }
    }

    /**
     * The calls the arithmetic stopped at on a part of {@code rule}, at the place {@code at}, for
     * the reason {@code why}: where a reader is sent about it. Empty where it stopped at none, and
     * the reader is sent to the rule.
     */
    public Set<RuleSite> sentToWhereTheArithmeticStopped(RuleRef rule, RuleKey at,
                                                         BlockReason.RuleReadingStopped why) {
        return rule instanceof RuleRef.Invariant invariant
                ? took.sentToWhereTheFormStopped(invariant, named(at), why) : Set.of();
    }

    /** Every subject the place at {@code path} answers to. */
    private java.util.List<FactSubject> named(RuleKey path) {
        return namedBy.entrySet().stream().filter(e -> e.getValue().equals(path))
                .map(Map.Entry::getKey).toList();
    }

    /**
     * Every end the rules place, wherever it is.
     *
     * <p>The ends read off an ordering, and the surviving ends the conjuncts about a number account
     * for. Both are ends the declaration's rules put where they are, and which of the two an end
     * came from is not a difference a reader of ends has any use for:
     * {@code String.length(value) /= 0} leaves the length starting at one exactly as
     * {@code String.length(value) >= 1} does, and a row at one is owed to whichever of them the
     * author wrote.
     *
     * <p>Not read off the comparison, which is what tells them apart at the other end of the
     * question. Where an ordering places an end is in the rule; which conjuncts account for where
     * the values actually stop is in everything the rules say together, and it is read by asking
     * what they leave without them ({@link #movedEnds}).
     *
     */
    public List<Placed> placed() {
        List<Placed> out = new ArrayList<>(stated());
        out.addAll(movedEnds());
        return List.copyOf(out);
    }

    /**
     * The ends the conjuncts state, each against the conjunct that states it.
     *
     * <p>Apart from {@link #movedEnds}, and the difference is where the answer comes from. An end
     * here is in the conjunct: an ordering places one, and a rule about the strings at a position
     * leaves them running from one place to another. Those are read off the rule alone, so which
     * conjunct they belong to needs no working out. What the other list holds is the ends the rules
     * leave together, attributed by asking what they would leave without each conjunct.
     *
     * <p>Apart for a reader that names lines. Which conjunct an end is owed to is what a row is
     * written against, and the two lists answer that differently: an end here is owed to the
     * conjunct it is written in, and one there to whichever conjuncts account for it. A reader
     * asking only how wide the values are wants neither answer and takes {@link #placed}.
     */
    public List<Placed> stated() {
        return directs.stream()
                .map(each -> new Placed(each.at(),
                        new LineProvenance.Direct(each.statement()),
                        each.bound().lower(), each.bound().end()))
                .toList();
    }

    /**
     * The surviving ends, each written down against the conjuncts that account for it.
     *
     * <p>Apart from the ends an ordering placed, because a reader naming lines wants them apart:
     * these are attributed by asking what the rules leave without each conjunct, which is a
     * different kind of answer from an end a conjunct states. Where the values actually stop is the
     * same fact either way, which is why a reader asking only that takes {@link #placed}.
     *
     * <p>Worked out once. Each of them costs a reading of the declaration, and both the readers
     * that want them apart and the ones that want them together ask through here.
     */
    public List<Placed> movedEnds() {
        List<Placed> had = moved;
        if (had != null) {
            return had;
        }
        List<Placed> out = new ArrayList<>();
        // A reading standing in for a counterfactual answers none of these. It exists to say what
        // the conjuncts of the reading above it were holding; asked the same question, it would
        // read itself again without some of its own and never come back.
        if (!withoutParts.leavesAnythingOut()) {
            byCoordinate().forEach((at, candidates) -> {
                if (!needsAttributing(candidates)) {
                    return;
                }
                NumericDomain.Bounds with = leftBy(asStated, at.position(), at.of());
                if (with == null) {
                    return;
                }
                accountedFor(at, candidates, with.min(), true, out);
                accountedFor(at, candidates, with.max(), false, out);
            });
        }
        List<Placed> answer = List.copyOf(out);
        moved = answer;
        return answer;
    }

    /** Every conjunct about one number, gathered by the number it is about. */
    private Map<NumberAt<RuleKey>, List<AboutOneCoordinate>> byCoordinate() {
        Map<NumberAt<RuleKey>, List<AboutOneCoordinate>> byNumber = new LinkedHashMap<>();
        aboutOneCoordinate.forEach(each ->
                byNumber.computeIfAbsent(each.at(), _ -> new ArrayList<>()).add(each));
        return byNumber;
    }

    /**
     * Whether the conjuncts about one number are attributed here at all.
     *
     * <p><b>A dispatch and not a shortcut.</b> Where every one of them placed an end, where the
     * values stop and who put them there is what the reading of ends already answers, and this
     * change does not take that over: {@code value >= 5} beside {@code value > 4} is two rules at
     * one value and two rows to write, which {@link DeclaredBounds.End#tighter} has always said.
     *
     * <p>What it could not say is what an end owes to a conjunct it never saw. A rule that placed
     * no end can move where the values stop — a hole at an edge, an arithmetic no end was read from
     * — and it is invisible to a projection of ends, so where one of those is about the same number
     * the whole set is attributed here instead. Split by end-shape, the two kinds of conjunct are
     * attributed by two mechanisms with two principles and neither can see the other's candidates.
     *
     * <p>Not read as the two agreeing wherever they are both asked. They do not: a length is never
     * negative, so {@code String.length(value) >= 0} places an end at nought that the rules leave
     * there whether or not anybody wrote it, and taking the clause away moves nothing. The reading
     * of ends names it and a counterfactual names nobody — which is why the case where the ends
     * answer for themselves is left with them.
     */
    private boolean needsAttributing(List<AboutOneCoordinate> candidates) {
        // The statements the reading of comparisons placed an end from, and not the conjuncts they
        // are of. A conjunct written under a denial states one comparison per leaf, so a leaf that
        // placed an end says nothing about the leaf beside it — asked of the conjunct, a statement
        // whose sibling placed an end reads as already accounted for and is never attributed at
        // all, which is a candidate dropped where the two ends of one conjunct are on two numbers.
        Set<InvariantStatementId> ends = directs.stream()
                .map(InvariantChecker.Direct::statement)
                .collect(java.util.stream.Collectors.toSet());
        return candidates.stream().anyMatch(each -> !ends.containsAll(each.statements()));
    }

    /**
     * Which of {@code candidates} account for the end on one side, written down as ends they placed.
     *
     * <p>The three questions {@link EndNarrowing} asks, put to authored conjuncts. Only the first
     * of them was asked before — whether the end moves when this conjunct alone is taken away —
     * and a model writing one rule twice answered no to it twice: neither copy is missed on its
     * own, and the end came back owed to nobody.
     *
     * <p>Every candidate the answer names, whatever the reading of ends made of it. A conjunct that
     * placed an end of its own is named here at the end the rules actually leave, which is not
     * always the end it placed: {@code value >= 0} beside {@code value /= 0} put its own end at
     * nought and holds the one at one, and a row at nought is a row at a value the rules refuse.
     * The two ends meet in {@link DeclaredBounds.End#tighter}, which keeps the tighter and merges
     * the rules that drew it — so a candidate named here and placing an end there comes out as one
     * debt at one place.
     */
    private void accountedFor(NumberAt<RuleKey> at, List<AboutOneCoordinate> candidates,
                              Endpoint end, boolean lower, List<Placed> out) {
        if (end == null) {
            return;
        }
        for (AboutOneCoordinate each : EndNarrowing.read(end, candidates,
                removed -> sideWithout(removed, at, lower), inWrittenOrder()).names()) {
            out.add(new Placed(at, new LineProvenance.Counterfactual(each.statements()),
                    lower, end));
        }
    }

    /** Where the coordinate stops on one side with these conjuncts taken away. */
    private Endpoint sideWithout(Set<AboutOneCoordinate> removed, NumberAt<RuleKey> at,
                                 boolean lower) {
        NumericDomain.Bounds without = readAgain(InvariantChecker.Reach.withoutParts(
                        removed.stream().map(AboutOneCoordinate::part).collect(Collectors.toSet())),
                at.position(), (read, path) -> read.statedLeftAt(path, at.of()));
        return without == null ? null : lower ? without.min() : without.max();
    }

    /**
     * The order these are answered in, which is the order the author wrote them.
     *
     * <p>What identifies a clause and never what a report calls it. A clause is the declaration it
     * is written on and which of that declaration's clauses it is ({@link Clause.Id}); the name a
     * report prints holds neither the module nor the ordinal, so two modules each declaring a
     * {@code Span} give their clauses one key — and a comparator that answers nought leaves a
     * stable sort holding the order the walk collected them in, which is the one thing this order
     * exists to keep out of the answer.
     *
     * <p>The declaration, then which clause of it, then which conjunct of that. The last is what
     * tells two lines of one rule apart everywhere else
     * ({@link souther.compiler.partition.AuthoredLine}), and the first two are what tell two
     * clauses apart wherever they are written.
     */
    private static java.util.Comparator<AboutOneCoordinate> inWrittenOrder() {
        return java.util.Comparator
                .comparing((AboutOneCoordinate each) -> each.part().rule().clause().id()
                        .declaredOn())
                .thenComparingInt(each -> each.part().rule().clause().id().ordinal())
                .thenComparingInt(each -> each.part().ordinal());
    }

    /** The ends the rules place on the coordinates at {@code path}, in the order they were read. */
    public List<Placed> placedAt(RuleKey path) {
        return placed().stream().filter(each -> each.path().equals(path)).toList();
    }

    /**
     * The rules about where the coordinates at {@code path} stop that no end came out of, in the
     * order they were read.
     *
     * <p>Beside {@link #placedAt} and not instead of it. One name carries more than one
     * statement, so a rule here says nothing about whether an end was placed at the same name
     * and an end there says nothing about this — read as one answer, a bound on a field's own type
     * silenced the record's clause about the same field.
     */
    public List<NoLine> noLineAt(RuleKey path) {
        return noLines.stream().filter(each -> each.path().equals(path)).toList();
    }

    /**
     * The rules whose end at {@code path} a choice in them left open, in the order they were read.
     *
     * <p>Beside {@link #noLineAt} and answering something it cannot. That one is a rule the walk
     * over the written clause reached and got no end out of, and the walk stops at a choice — so a
     * comparison written under one is a rule it never had in hand. This is what the reading of ends
     * says became of the same clause once the branches were settled: an end it did not work out, at
     * a position a choice was shown to leave as wide as the branch nobody could read.
     *
     * <p><b>Only where a choice is answerable.</b> An end left open under a conjunction is one the
     * rule's own account already says was not reached, and a second sentence about it would be one
     * finding for one stop said twice. What a choice leaves open has no other sentence, which is
     * what this is for.
     */
    public List<EndLeftOpen> endsLeftOpenAt(RuleKey path) {
        List<EndLeftOpen> out = new ArrayList<>();
        endsLeftOpen.forEach((rule, open) -> open.forEach((position, sites) -> {
            // Only the ends of this name. Which of them a choice is answerable for was settled
            // where the reading was filed: an end left open with no choice between it and the walk
            // that raises a rule's questions is one those questions already leave standing, and a
            // second account of it is one stop said twice, so it never crossed.
            if (!path.equals(namedBy.get(position))) {
                return;
            }
            said(numberOf(path, position), rule, sites, out);
        }));
        // And the lines on the numbers this value's operations answer that nothing placed, which
        // is the other reading's answer arriving by the same road. Where the choice left one open
        // is that reading's ({@link BoundaryState}); which choice to send an author to is what the
        // account of the rule kept, and the two are met before either reaches here.
        boundsLeftOpen.forEach((rule, open) -> open.forEach((end, sites) -> {
            if (!path.equals(end.number().position())) {
                return;
            }
            said(end.number().asNumber(), rule, sites, out);
        }));
        return List.copyOf(out);
    }

    /** One end left open, said once per part an author can be sent to and once where none can
     *  be named. */
    private static void said(NumberAt<RuleKey> at, RuleRef.Invariant rule,
                             Set<ChoiceToLift> choices, List<EndLeftOpen> out) {
        if (choices.isEmpty()) {
            out.add(new EndLeftOpen(at, rule, null));
            return;
        }
        choices.forEach(each -> out.add(new EndLeftOpen(at, rule, each)));
    }

    /**
     * A rule whose end at one of a name's numbers this reading did not work out, and the choice an
     * author is sent to for it.
     *
     * <p>At the number and not at the name. A {@code String} has its own order and the length of
     * it, and an end left open at one of them says nothing about the other — filed at the name, a
     * report would say where the values stop was left undecided at whichever number it happened to
     * ask about.
     *
     * <p><b>One of these per choice, and one where no choice is answerable.</b> Two choices of one
     * rule leaving one end open are two things to lift, and lifting either leaves the end where it
     * was; the measure they leave short is the one line, which is what folds them again
     * ({@code ClosureGap.LineNotDerived}). Filed as one entry per end, the count an author acts on
     * would be a fact about which choice the walk met first.
     *
     * @param byChoice where inside the rule to send an author about the choice, or null where none
     *                 is answerable — the end was left open beside an alternative nobody can be in,
     *                 and there is no branch for an author to look at. Not a reason to say nothing:
     *                 the line at the position was still not derived, and that is the measure's
     *                 business rather than the author's
     */
    public record EndLeftOpen(NumberAt<RuleKey> at, RuleRef.Invariant rule,
                              ChoiceToLift byChoice) {}

    /** Which of {@code path}'s numbers {@code position} is, as this reading named them. */
    private NumberAt<RuleKey> numberOf(RuleKey path, FactSubject position) {
        Counted counted = countAt.get(path);
        return counted != null && counted.atom().equals(position)
                ? NumberAt.takenAsItStands(path, counted.by()) : NumberAt.valueOf(path);
    }

    /**
     * The same, wherever they are filed.
     *
     * <p>For a reader whose subject is the clause rather than a name. A rule relating two
     * coordinates is filed at each of them, so a reader after the rule meets it once per coordinate
     * and a reader after a name meets each of its rules once — and neither can be had by asking
     * the other and putting the answers back together, since which coordinates a rule was filed at
     * is not what the rule is.
     */
    public List<NoLine> noLines() {
        return List.copyOf(noLines);
    }

    /**
     * The conjuncts this reading got no end out of, in the order they were read.
     *
     * <p>What is handed on, and not what is reported. Which of these the next reading makes
     * something of is its answer and no part of this list: a rule naming a value is here because
     * nothing about it was settled, not because anything about it fell short.
     */
    public List<WithoutAnEnd> withoutAnEnd() {
        return withoutAnEnd;
    }

    /**
     * The conjuncts whose quantity is over one number, in the order they were read.
     *
     * <p>Every shape of rule alike, whatever the reading of ends made of it. Which of them accounts
     * for where the values stop is not here: it is a fact about everything the rules say together,
     * read by {@link #movedEnds} and not written down as each conjunct arrives.
     */
    public List<AboutOneCoordinate> aboutOneCoordinate() {
        return aboutOneCoordinate;
    }

    /**
     * The surviving ends {@code over} accounts for, which is what its conjunct was holding.
     *
     * <p>The answer {@link #movedEnds} came to, read back for one conjunct. What it rests on is
     * there: which of the conjuncts about a number account for where its values stop, asked as the
     * three questions {@link EndNarrowing} puts to a declaration.
     *
     * <p><b>Against the rules and not against the ends they placed.</b> A conjunct can place no end
     * and still hold one — a hole at an edge, an arithmetic no end was read from — so a
     * counterfactual over the ends would take nothing away from it and answer that nothing moved.
     * What is left out is the conjunct itself, and what is compared is what the whole reading
     * leaves.
     *
     * <p>Empty where this conjunct accounts for nothing: a hole with values either side of it is a
     * hole and no end of a range says where it is, and a clause restating what the carrier already
     * states leaves the values where they were.
     */
    public List<InvariantBound> movedEndsOf(AboutOneCoordinate over) {
        return movedEnds().stream()
                .filter(each -> each.part().equals(over.part()) && each.at().equals(over.at()))
                .map(each -> new InvariantBound(each.lower(), each.end()))
                .toList();
    }

    /**
     * The declaration this reading was made under.
     *
     * <p>Which is not always the one a clause it holds was written on. A name wrapped round a record
     * is read as a governing declaration of its own, and the clauses of the record beneath it are
     * read under that name — so the bindings its reads carry are this declaration's, and a caller
     * matching them against the writing declaration's alone finds none of them.
     *
     * <p>Nor always the one a caller asked about. A name that writes nothing over another that
     * writes nothing is lent that one's reading, and this is the one the reading is of.
     */
    public TypeSymbol.AtModule named() {
        return named;
    }

    /**
     * How much the value at a name has to hold, which is not what the value there is.
     *
     * <p>Its own type because the numbers are the same numbers. {@code >= 2} at a field is a range of
     * that field's values where the field is a number, and a count of what it holds where a rule
     * counts it — and a caller handed a bare {@link NumericDomain.Bounds} has nothing to stop it
     * reading one as the other. There is one such mistake in this already: the atom a size rule
     * bounds is the size's, and writing it under the field is how a list would come to be told it
     * must be at least 2.
     *
     * <p>And which of its elements may stand beside each other, where a rule of the value holding
     * it says no two of them are alike ({@link ElementsApart#heldAt}). That too is what the value
     * there has to hold rather than what it is, and a builder of the value at a field is told both
     * by the one thing that knows the field is held.
     *
     * @param bounds    how many it holds, open where no rule counts it
     * @param keptApart the runs of fields its elements are kept apart at, as {@link ElementsApart}
     *                  writes them; empty where no rule keeps them apart
     */
    public record Held(NumericDomain.Bounds bounds, List<List<String>> keptApart) {

        public Held {
            if (bounds == null) {
                throw new IllegalArgumentException("a floor with no bounds is no floor");
            }
            keptApart = List.copyOf(keptApart);
        }
    }

    /**
     * What the rules say the value at {@code path} holds, or {@code null} where they count it in no
     * way this read and keep none of its elements apart.
     *
     * <p>Read off the measure the type standing there names ({@link NumericMeasures#takenOf}), so a
     * field this can answer for is one whose values are counted by something. A field of a number has
     * no such measure and is answered by {@link #at} instead; the two never speak about one field.
     */
    public Held heldAt(RuleKey path) {
        NumericDomain.Bounds bounds = heldByName.get(path);
        List<List<String>> apart = keptApartAt(path);
        return bounds == null && apart.isEmpty() ? null
                : new Held(bounds == null ? NumericDomain.Bounds.OPEN : bounds, apart);
    }

    /**
     * What the rules of this value ask of the map at {@code path} beside the fields they name, or
     * nothing where they ask none of it.
     *
     * <p>A builder of the value is told it as it is told what the elements of a container are kept
     * apart at: the rules do not change with where the search is, so they are read once.
     */
    public List<EntryHeld.Requirement> entriesHeldAt(RuleKey path) {
        if (named == null || source == null || path.isTheValueItself()) {
            return List.of();
        }
        Map<RuleKey, List<EntryHeld.Requirement>> held = entriesHeld;
        if (held == null) {
            held = EntryHeld.writtenOn(named, source);
            entriesHeld = held;
        }
        return held.getOrDefault(path, List.of());
    }

    /**
     * What the rules of this value ask of the list at {@code path} about its sides, or nothing
     * where they ask none of it ({@link SidesBalanced}), read once like {@link #entriesHeldAt}.
     */
    public List<SidesBalanced.Requirement> sidesBalancedAt(RuleKey path) {
        if (named == null || source == null || path.isTheValueItself()) {
            return List.of();
        }
        Map<RuleKey, List<SidesBalanced.Requirement>> held = sidesBalanced;
        if (held == null) {
            held = SidesBalanced.writtenOn(named, source);
            sidesBalanced = held;
        }
        return held.getOrDefault(path, List.of());
    }

    /** What the rules keep the elements of the value at {@code path} apart at, worked out once for
     *  each place since it turns on the rules of this value alone. */
    private List<List<String>> keptApartAt(RuleKey path) {
        if (named == null || source == null || path.isTheValueItself()) {
            return List.of();
        }
        return keptApart.computeIfAbsent(path, at -> ElementsApart.heldAt(new Type.Ref(named), at,
                each -> writtenApart.computeIfAbsent(each,
                        declared -> ElementsApart.writtenOn(declared, source)),
                source));
    }

    /**
     * Which number of {@code path} the rules take as a count of what it holds, or null where they
     * take none.
     *
     * <p><b>The owner of which number that is.</b> A caller holding a place and wanting the count
     * there has two things it could ask: what a reading of the input decided to measure the position
     * at, and what the rules of the value it sits in are about. Those are not the same — a rule can
     * relate the length of a list to a field beside it while the position itself is read by its own
     * value — and a caller asking the first for the second is told there is no count wherever the
     * clause that mentions it is written about something else as well.
     */
    public NumberAt<RuleKey> countedAt(RuleKey path) {
        Counted counted = countAt.get(path);
        return counted == null ? null : NumberAt.takenAsItStands(path, counted.by());
    }

    /**
     * What the order leaves the value at {@code path} — one run, runs apart, or none — or null
     * where no rule of the order stops it short of its order's own ends.
     *
     * <p>Beside {@link #admits} and read off the same reading of the clauses. What a position
     * admits is a set of values, and this is on the position's order: a date has no value in a set
     * and a run of days is still a run of its order.
     */
    public OrderedRuns orderedRegionAt(RuleKey path) {
        return orderedRegions.get(path);
    }

    /**
     * Which values may stand at {@code path}, and how much of its rules was read.
     *
     * <p>{@link ValueSet#ANY} where the rules leave it open, which is also what a name nothing
     * was written about comes to — told apart from a name this could not read by the
     * completeness beside it, which is why the two are handed over as one value
     * ({@link AdmissibleSet}).
     *
     * <p>{@code path} is read from the value these are of, as {@link #at} is, and what a name wraps
     * is at {@link RuleKey#THE_VALUE}. A range is not handed back there and this is: a newtype's
     * value is the value the newtype is, so it is what a reader of one asks about.
     *
     * <p>The name's own reason comes first where there is one. A rule written about this name that
     * could not be read is what an author would act on; that the gathering stopped somewhere else
     * in the value is true as well and is the coarser of the two.
     */
    public AdmissibleSet admits(RuleKey path) {
        ValueSet values = standingAt(path, admittedByName.getOrDefault(path, ValueSet.ANY));
        // What the reading could not hold together, at this name and not at every one of them.
        // A choice reaching across two names leaves those two unable to show their projections
        // once something is met with it; a third the choice never named is answered by its own
        // clauses and keeps them. Beside whatever the name's own rules came to rather than
        // instead of it — a rule went unread or it did not, and that question is answered the same
        // whichever way this one is.
        Set<AdmissibleSet.Widening> spread = notSeparatedByName.contains(path)
                ? Set.of(new AdmissibleSet.Widening.AlternativesNotSeparated()) : Set.of();
        List<StoppedReading> here = unreadByName.getOrDefault(path, List.of());
        if (!here.isEmpty()) {
            // One widening per reason. A set of them is what {@link AdmissibleSet.Completeness} is
            // for — a reader looking for either finds it — and folding the several a name was
            // stopped by into one would choose among an author's rules here, where the only thing
            // to choose by is which was met first.
            return AdmissibleSet.wider(values, with(spread, here.stream()
                    .<AdmissibleSet.Widening>map(AdmissibleSet.Widening.RuleUnread::new).toList()));
        }
        // A clause that never reached the readings cannot have spoiled the name it was about,
        // because no reading here ever saw which name that was. A walk that fell over and a
        // clause nothing could type are both that, and both leave maps that read exactly like a
        // value with no rules — so what the gathering knows about itself is asked, rather than
        // guessed from the maps being empty.
        //
        // Not `projection`, which is what the bounds state of the rules. A clause the interval
        // algebra holds nothing of may be one this reading took in whole, so borrowing that answer
        // would settle this reading's completeness by a reading that is not this one.
        if (!everyRuleReachedAt(path)) {
            return AdmissibleSet.wider(values, with(spread,
                    List.of(new AdmissibleSet.Widening.RuleUnread(
                            StoppedReading.of(whyNothingReached(path))))));
        }
        return spread.isEmpty() ? AdmissibleSet.complete(values)
                : AdmissibleSet.wider(values, spread);
    }


    /** The numbers between the ends of where the value at {@code path} runs that no value stands at,
     *  whether a rule names them or the program stops working one out there. */
    public PlacesApart apartAt(RuleKey path) {
        FactSubject place = atomAt.get(path);
        return place == null ? PlacesApart.NONE : constraints.numbers().apartAt(place);
    }

    /**
     * {@code values} without the numbers it names that no value stands at: the program stops working
     * a rule out there, which no reading of the values a rule states says.
     *
     * <p>Only where it names the values it is. Every other set is one on an order, which this has
     * no carrier to write a number of, and a reader that has one asks {@link #apartAt}.
     */
    private ValueSet standingAt(RuleKey path, ValueSet values) {
        if (!(values instanceof ValueSet.Finite named)) {
            return values;
        }
        PlacesApart apart = apartAt(path);
        return apart.isEmpty() ? values : new ValueSet.Finite(named.values().stream()
                .filter(each -> !(each instanceof Value.Number number
                        && apart.has(Count.of(number.value()))))
                .collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    /** {@code these} and the rule's own reasons, in the order they are written here: a rule's own
     *  reason is what an author acts on, and what the reading could not hold together is beside
     *  them. */
    private static Set<AdmissibleSet.Widening> with(Set<AdmissibleSet.Widening> these,
                                                    List<AdmissibleSet.Widening> rules) {
        Set<AdmissibleSet.Widening> out = new LinkedHashSet<>(rules);
        out.addAll(these);
        return out;
    }

    /**
     * Whether the gathering reached whatever rules are written at {@code path}.
     *
     * <p>A stop reaches the name it happened at and every name under it, and no further. A rule
     * that narrows what stands at a name writes that name, and a clause written inside one field
     * writes no name outside that field — so a walk that declined to enter a regex-bounded code has
     * said nothing about the plain {@code Int} beside it.
     *
     * <p>A stop at {@link RuleKey#THE_VALUE} is different in kind and is why the names are compared
     * rather than counted: the declaration's own clause can write any name of it, so a clause of it
     * that never arrived leaves every name short of its rules.
     *
     * <p>Asked here rather than read off what a reading came back short of. A name can be both
     * — a rule that arrived and could not be read, beside a subtree the walk never entered — and
     * {@link #admits} answers with the first of the two because it has one slot to answer in, so
     * reach taken from there is lost wherever another reason won it. A caller that wants to know
     * whether anything is out of sight wants this.
     */
    public boolean everyRuleReachedAt(RuleKey path) {
        return reaches(notGathered.keySet(), path);
    }

    /**
     * Which of the two ways of never reaching a position's rules this one is.
     *
     * <p>Every stop that reaches the position is read and not the first of them. A stop past the
     * depth this reading could afford is one a run allowed to read further would go past; every
     * other stop is met again however much a run allows — so a position two stops reach is short
     * after the depth is raised, and saying otherwise would send a person to measure the same thing
     * twice. Which makes the depth answer the one that has to hold of all of them.
     *
     * <p>Asked only where {@link #everyRuleReachedAt} has already said something stopped, so the
     * set walked here is never empty and the answer is never the depth by vacuity.
     */
    private UnreadReason whyNothingReached(RuleKey path) {
        Set<RulesMissed> reaching = new LinkedHashSet<>();
        notGathered.forEach((stopped, why) -> {
            if (path.isAtOrUnder(stopped)) {
                reaching.addAll(why);
            }
        });
        return whyNothingReached(reaching);
    }

    /**
     * The same, of the stops themselves, which is where the answer is decided.
     *
     * <p>Taken apart from the walk over the paths so that what the coarsening is can be held to a
     * table. Which stops reach a position is arithmetic on paths; which reason a set of stops comes
     * to is the decision, and it is the one worth writing down.
     *
     * <p>Two switches and no {@code default} on either, rather than one figure picked out and
     * everything else falling past it. A way of going ungathered added later, or a fourth way for
     * the walk to stop, would otherwise be answered here as one no allowance changes — silently,
     * and by the arm nobody wrote.
     */
    static UnreadReason whyNothingReached(Set<RulesMissed> stops) {
        boolean depth = false;
        for (RulesMissed why : stops) {
            boolean afford = switch (why) {
                case RulesMissed.WalkStopped(GuaranteeWalk.Stop stop) -> switch (stop) {
                    case PAST_THE_DEPTH -> true;
                    case ASKED_TO_STOP, ALREADY_ENTERED -> false;
                };
                case RulesMissed.ClauseNotTyped _, RulesMissed.ClauseLost _,
                     RulesMissed.PositionNotOpened _, RulesMissed.ClauseNotAsked _,
                     RulesMissed.ClausesNotExpanded _,
                     RulesMissed.NoReadingWasMade _, RulesMissed.ReadingFellOver _ -> false;
            };
            if (!afford) {
                return UnreadReason.NOT_REACHED;
            }
            depth = true;
        }
        return depth ? UnreadReason.NOT_REACHED_PAST_DEPTH_LIMIT : UnreadReason.NOT_REACHED;
    }

    /**
     * The names this reading ended at with a declaration still to be read under them.
     *
     * <p>Not something wrong with the reading, and not an answer about the name either. What
     * stands at one of these is a container, an optional, or a choice between declarations, and what
     * is written under it is written about a value one step down — so the rules pass to whatever
     * reading is opened there, and whether one was is a fact about the walk rather than about this
     * reading of a declaration.
     *
     * <p>Handed over so that the walk can discharge them, one at a time and against the readings it
     * actually opened. Answered here instead, the only thing this could say is whether the type
     * graph has a rule somewhere below, which leaves the name above short of a rule no row could
     * ever supply.
     */
    public Set<RuleKey> handedOn() {
        return handedOn;
    }

    /** Whether {@code path} is out from under every stop in {@code stops}. A stop reaches the name
     *  it happened at and every name under it, and a stop at {@link RuleKey#THE_VALUE} is the
     *  declaration's own clause and reaches every name of it. */
    private static boolean reaches(Set<RuleKey> stops, RuleKey path) {
        for (RuleKey stopped : stops) {
            if (path.isAtOrUnder(stopped)) {
                return false;
            }
        }
        return true;
    }

    /**
     * What stands at {@code path} can hold, with the declarations holding each end.
     *
     * <p>{@code path} is read from the value these are of: {@code startsAt} for a field, and
     * {@code interval.startsAt} for a field of a field. A clause on the outer record names places
     * at any depth it can, so what it leaves them is read at the depth it left it at rather than at
     * the record each of them happens to sit in.
     *
     * <p>The ends and the names together, because which declaration holds an end is worked out
     * against that end and is true of no other ({@link NarrowedBounds}). Handed out apart, a caller
     * meeting these with another reading's kept both sets of names and one of the two ends.
     *
     */
    public NarrowedBounds at(RuleKey path) {
        return namedAt(path, byName.get(path));
    }

    /**
     * The same, of the clauses alone: where a line is drawn, which is no matter of where the
     * program stops working one of them out.
     */
    public NarrowedBounds statedAt(RuleKey path) {
        return namedAt(path, statedOn(path));
    }

    /** Where the clauses alone stop the coordinate at {@code path}, or null where they do not. */
    private NumericDomain.Bounds statedOn(RuleKey path) {
        FactSubject atom = atomAt.get(path);
        NumericDomain.Bounds stated = atom == null ? null : asStated.numbers().boundsOf(atom);
        return (stated == null || stated.saysNothing()) ? null : stated;
    }

    /** {@code here} as what the coordinate at {@code path} is left, with who holds each end. */
    private NarrowedBounds namedAt(RuleKey path, NumericDomain.Bounds here) {
        // The ends now and the names when they are asked for. Answering who holds an end reads this
        // declaration again without the clauses of every declaration that wrote a relation about
        // the coordinate, and again per candidate where taking them away moved the end, and the
        // callers standing a fixture in a field's range ask a field at a time and read only the
        // ends.
        return here == null ? NarrowedBounds.NOTHING
                : NarrowedBounds.deferred(here,
                        () -> narrowedBy(path, here.min(), true),
                        () -> narrowedBy(path, here.max(), false));
    }

    /**
     * That the reading names the rule the algebra could not prove, since only the reading can.
     *
     * <p>An assertion beside the cause that is filed when it does not hold, and not instead of it.
     * The two lists are walked by different code — the algebra's own rules, and the constraints each
     * reading handed over — and a drift between them shows up nowhere else, which is worth stopping
     * a build over where assertions are on. Where they are off there is still an answer, because
     * declining to promise an edge is sound whatever went wrong.
     */
    private static void assertSomethingWentUnstated(Set<ProjectionEvidence.Cause.Lossy> lossy) {
        assert !lossy.isEmpty()
                : "the algebra proved no rule of its own and this reading names none";
    }

    /**
     * A rule as a sort key, which is the author's word for it or what it is where they wrote none.
     *
     * <p>Spelled here because what it is for is here. Nobody is shown this: what a reader is sent to
     * a rule by is a citation, which carries a place for the rules that have no name, and an order
     * has no place to put one.
     */
    private static String orderOf(RuleRef rule) {
        return switch (rule) {
            case RuleRef.Named it -> it.citedName();
            case RuleRef.Written it -> "the " + it.whatItIs();
        };
    }

    /** What a cause is filed under, so that two runs print them the same way round. */
    private static String orderOf(ProjectionEvidence.Cause cause) {
        return switch (cause) {
            case ProjectionEvidence.Cause.Unavailable it -> "1 " + it.path();
            case ProjectionEvidence.Cause.Unrepresented it ->
                    "2 " + orderOf(it.rule()) + " " + it.path();
            case ProjectionEvidence.Cause.Lossy it ->
                    "3 " + orderOf(it.rule()) + " " + it.atom() + " " + it.unstated();
            case ProjectionEvidence.Cause.OperatorsNotShownToAnswer it ->
                    "3 " + orderOf(it.rule());
            case ProjectionEvidence.Cause.Rounded it -> "4 " + it.atom();
            case ProjectionEvidence.Cause.NothingIsLeft _ -> "5";
            case ProjectionEvidence.Cause.PositionsSpacedDifferently _ -> "6";
            case ProjectionEvidence.Cause.ARuleTheReadingCannotName _ -> "7";
            case ProjectionEvidence.Cause.ArithmeticCouldNotHoldANumber _ -> "8";
            // Last, because it is the one cause about the pair of readings rather than about
            // anything either of them met.
            case ProjectionEvidence.Cause.TwoValuesStateRulesAboutIt _ -> "9";
        };
    }

    /**
     * What the rules hold the value at {@code path} to besides where it runs, met with where it runs
     * and with the values they admit there.
     *
     * <p>Read off what the rules leave each remainder and each part of the date, and not off how a
     * clause spells it: {@code Int.floorMod(value, 1000) == 0} and a pair of bounds that meet at
     * nought leave the value in the same class, and so do {@code Date.day(value) == 1} and a pair of
     * bounds meeting at one. A part asked of the date moved by days is no part of this one, so only a
     * part taken of the date as it stands is read.
     *
     * <p>The one place a class meets the rest of what the rules leave the value. A class says which
     * values of the order there are and nothing of where they run, and what a rule leaves the value
     * itself says the opposite: {@code value == 1} beside a remainder of nought by two is two
     * statements each of which some value meets, and no value meets both. Met here, a class with no
     * member where the value runs is {@link HeldClass.NoValue}, and every reader — whether the value
     * exists, which values a search may choose, which points a border owes — reads that answer
     * rather than meeting the two again for itself.
     */
    public HeldClass classAt(RuleKey path) {
        return classes.computeIfAbsent(path, this::classOf);
    }

    /**
     * The place whose class the rules leave no value of, or null where every place's class holds
     * one: remainders no whole number leaves together, or parts no date of the calendar has.
     *
     * <p>A contradiction the numeric state does not hold, because a remainder and a part of a date
     * are each an atom of their own there, and what ties them to the value is read here. Asked of
     * every place once.
     */
    private RuleKey classLeavingNothing() {
        if (leavingNothing == null) {
            RuleKey found = null;
            for (Map.Entry<RuleKey, FactSubject> each : atomAt.entrySet()) {
                // Only a place some number is taken of can be held to a class, and only one held
                // away from some of its values can be left none of the ones its rules name. Most
                // are neither.
                if (readBackOf(each.getValue()).isEmpty()
                        && apartAt(each.getKey()).isEmpty()) {
                    continue;
                }
                if (classAt(each.getKey()) instanceof HeldClass.NoValue) {
                    found = each.getKey();
                    break;
                }
            }
            leavingNothing = Optional.ofNullable(found);
        }
        return leavingNothing.orElse(null);
    }

    /**
     * The numbers the rules speak of that the values of {@code place} are read back out of, by the
     * atom each is spoken of under: the ones the reading of derived numbers was given, and no
     * second reading of what an atom is made of.
     */
    private Map<FactSubject, DerivedNumber> readBackOf(FactSubject place) {
        return readBackOfEachPlace.getOrDefault(place, Map.of());
    }

    /**
     * The class {@link #classAt} says, worked out: the class the numbers taken of the place hold it
     * to, met with where the place runs and with the values admitted there.
     */
    private HeldClass classOf(RuleKey path) {
        FactSubject place = atomAt.get(path);
        if (place == null) {
            return HeldClass.NONE;
        }
        HeldClass held = classTakenOf(place).within(constraints.numbers().boundsOf(place),
                apartAt(path));
        // And the values the rules name there, where they name finitely many: none of them of the
        // class, or none left standing, leaves the place nothing, which no range of them shows —
        // the numbers one and three run over two, which is even, and neither of them is. A value
        // that is no number is one the class says nothing of.
        if (admits(path).approximation() instanceof ValueSet.Finite named
                && named.values().stream().noneMatch(each -> !(each instanceof Value.Number number)
                        || held.holds(Count.of(number.value())))) {
            return HeldClass.NO_VALUE;
        }
        return held;
    }

    /**
     * The class the numbers taken of {@code place} hold it to, each the one the reading of derived
     * numbers reads ({@link DerivedNumber#readBack}) and turned into a class by the same number
     * ({@link DerivedNumber#leaves}) — so a rule that reading takes in is one this holds a class
     * for, and the account and the values cannot part.
     *
     * <p>Each number read off the envelope the rules leave it, without the numbers they hold it away
     * from, and not off the numbers the projection names: a number held inside a range by rules the
     * projection lost is a number the range still holds, so reading the range keeps every value the
     * rules leave — and under a conjunction it lies inside what any one rule left, so a remainder a
     * rule left at one number is left at that number here, or at none.
     */
    private HeldClass classTakenOf(FactSubject place) {
        HeldClass held = HeldClass.NONE;
        for (DerivedNumber number : new LinkedHashSet<>(readBackOf(place).values())) {
            held = held.and(number.leaves(leftOf(place, number)));
        }
        return held;
    }

    /** What the rules leave {@code number} of {@code place} ({@link DerivedNumber#leftBy}). */
    private WholeNumberRuns leftOf(FactSubject place, DerivedNumber number) {
        return number.leftBy(constraints.numbers(), readBackOf(place));
    }

    /**
     * What the declarations hold the date at {@code path} to, where that is shown to be the whole
     * of what they say of it, or that it is not.
     *
     * <p>For a reader proving that a date with some part exists, which a range of each part cannot
     * answer: a date between the ends of every part is still one a rule of two parts, a choice or
     * a hole may refuse. So the date is read whole or not at all — as the strings at a place are
     * by {@link #setBoundsAndRunsAreTheRulesAt} — and whole is shown, never assumed of a rule
     * nothing here took apart.
     *
     * <p>Whole where every rule reaching the value was read, and every part of one that is about
     * the date is held by the algebra over the value's names and the parts taken of the date as it
     * stands ({@link #unstatedOver}): a choice is held by no rule of the algebra, and a part of the
     * date moved is a number of another date. And where every rule of the algebra weighing a
     * number of the date weighs the date alone, by an end, or its parts as it stands alone: a hole
     * in the date is no end, and a rule tying it to another place leaves it what the other leaves.
     */
    public DateRules rulesOfTheDateAt(RuleKey path) {
        return dateRules.computeIfAbsent(path, this::dateRulesOf);
    }

    /** {@link #rulesOfTheDateAt}, worked out. */
    private DateRules dateRulesOf(RuleKey path) {
        FactSubject place = atomAt.get(path);
        // A rule's own reason for going unread at the name is filed under the rule, and the parts
        // of it that matter are asked below; a reason about the answer is filed under no rule, so
        // it is asked here, as the strings at a place are.
        if (place == null || !notGathered.isEmpty() || !unreadOfEveryValue.isEmpty()
                || unreadByName.getOrDefault(path, List.of()).stream()
                        .anyMatch(each -> standsBesideARulesOwnAccount(each.why()))
                || gathered().others().stream().anyMatch(
                        ProjectionEvidence.Cause.OperatorsNotShownToAnswer.class::isInstance)) {
            return DateRules.NOT_WHOLE;
        }
        Map<FactSubject, TakenAs.DatePart> parts = partsTakenOf(place);
        Set<FactSubject> remainders = remaindersTheClassHolds(place);
        // A rule on a number made of the date is held over the whole numbers, and a date the program
        // stops at working that number out is no value.
        if (!workedOutAtEveryValueOf(place)) {
            return DateRules.NOT_WHOLE;
        }
        Set<FactSubject> held = rangedOfTheValue();
        held.addAll(parts.keySet());
        held.addAll(remainders);
        // A part that raised no question is filed under the value it is written on, which is
        // about every name of it.
        if (unstatedOver(held).stream().anyMatch(each -> each.paths().contains(path)
                || each.paths().contains(RuleKey.THE_VALUE))) {
            return DateRules.NOT_WHOLE;
        }
        Set<FactSubject> ofTheDate = new HashSet<>();
        for (FactSubject atom : constraints.numbers().atomsSpokenOf()) {
            if (mentions(atom.identity(), place.identity())) {
                ofTheDate.add(atom);
            }
        }
        BigInteger least = BigInteger.valueOf(DatePartsLeft.FIRST_DAY);
        BigInteger most = BigInteger.valueOf(DatePartsLeft.LAST_DAY);
        List<RuleOfDateParts> out = new ArrayList<>();
        for (AffineConstraint<FactSubject> rule
                : constraints.numbers().rulesWeighingAny(ofTheDate)) {
            if (weighsOnly(rule, Set.of(place))) {
                DaysBetween ends = wholeDaysOf(rule, place);
                if (ends == null) {
                    return DateRules.NOT_WHOLE;
                }
                least = least.max(ends.least());
                most = most.min(ends.most());
                continue;
            }
            if (aRuleOfOneOf(rule, parts.keySet()) || aRuleOfOneOf(rule, remainders)) {
                continue;
            }
            RuleOfDateParts read = ruleOfTheParts(rule, parts);
            if (read == null) {
                return DateRules.NOT_WHOLE;
            }
            out.add(read);
        }
        // Held a day past the calendar at most, so that ends past it say no date rather than a
        // number a day count does not hold.
        BigInteger first = BigInteger.valueOf(DatePartsLeft.FIRST_DAY);
        BigInteger last = BigInteger.valueOf(DatePartsLeft.LAST_DAY);
        return new DateRules.Whole(least.min(last.add(BigInteger.ONE)).longValueExact(),
                most.max(first.subtract(BigInteger.ONE)).longValueExact(), classAt(path), out);
    }

    /** The parts taken of the date {@code place} stands for as it stands, by the atom each is held
     *  under. */
    private Map<FactSubject, TakenAs.DatePart> partsTakenOf(FactSubject place) {
        Map<FactSubject, TakenAs.DatePart> parts = new HashMap<>();
        readBackOf(place).forEach((atom, number) -> {
            if (number.partOfTheDate() instanceof TakenAs.DatePart part) {
                parts.put(atom, part);
            }
        });
        return Collections.unmodifiableMap(parts);
    }

    /** The remainders of numbers made of {@code place} that the rules leave at values the class of
     *  the place holds whole ({@link DerivedNumber#carriesOut}). */
    private Set<FactSubject> remaindersTheClassHolds(FactSubject place) {
        Set<FactSubject> remainders = new HashSet<>();
        // Once a number and not once an atom: every spelling of one remainder is left the same.
        Map<DerivedNumber, Boolean> held = new HashMap<>();
        readBackOf(place).forEach((atom, number) -> {
            if (number.partOfTheDate() == null && held.computeIfAbsent(number,
                    each -> each.carriesOut(leftOf(place, each)))) {
                remainders.add(atom);
            }
        });
        return Collections.unmodifiableSet(remainders);
    }

    /** Whether every rule is shown to be worked out at each value the rules leave {@code place}:
     *  all a run needs of the numbers to work one out was read, and what it needs of the place, or
     *  of a number made of it, holds wherever the rules leave them. */
    private boolean workedOutAtEveryValueOf(FactSubject place) {
        return readings.stream().flatMap(reading -> reading.workedOut().values().stream())
                .allMatch(needs -> needs.read() && needs.asked().stream()
                        .filter(each -> each.atoms().stream().anyMatch(
                                atom -> mentions(atom.identity(), place.identity())))
                        .allMatch(each -> constraints.numbers()
                                .provenByTheBoxAndItsDifferences(each.form(), each.rel())));
    }

    /** Whether {@code term} is {@code place} or is made of it, at any depth: a part of a date
     *  moved is made of the date. */
    private static boolean mentions(Term term, Term place) {
        return term.equals(place) || term.parts().stream().anyMatch(each -> mentions(each, place));
    }

    /** Whether {@code rule} says what one of {@code these} may be on its own, which the class holds:
     *  the range it is left in, and the numbers in it that it is held away from. */
    private static boolean aRuleOfOneOf(AffineConstraint<FactSubject> rule,
                                        Set<FactSubject> these) {
        return rule.form().coefs().size() == 1 && weighsOnly(rule, these);
    }

    /** Whether every number {@code rule} weighs is one of {@code these}. */
    private static boolean weighsOnly(AffineConstraint<FactSubject> rule, Set<FactSubject> these) {
        return these.containsAll(rule.form().coefs().keySet());
    }

    /** The days from {@code least} to {@code most}, both counted. */
    private record DaysBetween(BigInteger least, BigInteger most) {}

    /**
     * The first and last day a rule of the date {@code place} alone leaves it, as whole numbers of
     * days, or null where the rule is a hole or its bound divides into no number held: a hole is
     * no end, and leaving it out would say a day it refuses is one of the date's.
     */
    private static DaysBetween wholeDaysOf(AffineConstraint<FactSubject> rule,
                                           FactSubject place) {
        ExactRatio weight = rule.form().coefs().get(place);
        return switch (rule) {
            case AffineConstraint.Disequality<FactSubject> _ -> null;
            case AffineConstraint.Equality<FactSubject> at ->
                    (at.at().dividedBy(weight) instanceof ExactAnswer.Held<ExactRatio>(
                            ExactRatio day) && day.wholeOrNull() instanceof BigInteger whole)
                            ? new DaysBetween(whole, whole) : null;
            case AffineConstraint.HalfSpace<FactSubject> half -> {
                if (!(half.bound().at().dividedBy(weight)
                        instanceof ExactAnswer.Held<ExactRatio>(ExactRatio at))) {
                    yield null;
                }
                boolean below = weight.signum() > 0;
                ExactCut day = new ExactCut(at, half.bound().inclusive());
                BigInteger end = (below ? day.greatestWhole() : day.leastWhole()).orNull();
                if (end == null) {
                    yield null;
                }
                yield below ? new DaysBetween(BigInteger.valueOf(DatePartsLeft.FIRST_DAY), end)
                        : new DaysBetween(end, BigInteger.valueOf(DatePartsLeft.LAST_DAY));
            }
        };
    }

    /**
     * {@code rule} as a rule of the parts {@code parts} names, or null where it weighs a number
     * that is none of them, or two that are one part: the rules hold those two apart, and read as
     * one part the rule would say something else.
     */
    private static RuleOfDateParts ruleOfTheParts(AffineConstraint<FactSubject> rule,
                                                  Map<FactSubject, TakenAs.DatePart> parts) {
        Map<FactSubject, ExactRatio> coefs = rule.form().coefs();
        if (!parts.keySet().containsAll(coefs.keySet())) {
            return null;
        }
        Map<TakenAs.DatePart, ExactRatio> weights = new EnumMap<>(TakenAs.DatePart.class);
        coefs.forEach((atom, weight) -> weights.put(parts.get(atom), weight));
        if (weights.size() != coefs.size()) {
            return null;
        }
        return switch (rule) {
            case AffineConstraint.HalfSpace<FactSubject> half -> new RuleOfDateParts(weights,
                    half.bound().at().negated(), half.bound().inclusive() ? Rel.LE : Rel.LT);
            case AffineConstraint.Equality<FactSubject> at ->
                    new RuleOfDateParts(weights, at.at().negated(), Rel.EQ);
            case AffineConstraint.Disequality<FactSubject> hole ->
                    new RuleOfDateParts(weights, hole.at().negated(), Rel.NE);
        };
    }

    /**
     * What every rule reaching this value leaves what stands at {@code path}, the value itself
     * included.
     *
     * <p>A different question from {@link #at}, which is what the value a name sits in projects
     * onto it — a sibling's business, and a newtype's value has no siblings, which is why that one
     * has nothing to say about it. This is where the number stops once everything written about it
     * has been taken in, and a caller that has to know where a line actually falls wants this: a
     * clause placing an end at 0 beside one that takes the 0 away leaves a number whose first
     * value is 1, and the end as written is not where it starts.
     */
    public NumericDomain.Bounds leftAt(RuleKey path, NumberAt.OfWhatNumber kind) {
        return leftBy(constraints, path, kind);
    }

    /** The same, of the clauses alone, which is what a line is drawn at ({@link #statedAt}). */
    public NumericDomain.Bounds statedLeftAt(RuleKey path, NumberAt.OfWhatNumber kind) {
        return leftBy(asStated, path, kind);
    }

    /** {@link #leftAt}, of the numbers {@code state} holds. */
    private NumericDomain.Bounds leftBy(ConstraintState<FactSubject> state, RuleKey path,
                                        NumberAt.OfWhatNumber kind) {
        // The axis the caller is on, and not whichever of the two this name happens to have. A
        // `String` is measured two ways — its own order, and the length of it — and answering with
        // the wrong one clamps a line drawn on one axis by the range of the other.
        FactSubject atom = subjectAt(path, kind);
        OrderedInterval settled = settledAt(path, kind);
        // A position ordered on something the interval algebra has no words for is at no atom of
        // its own, and the rules stop it all the same: what a choice of two bounds on a string
        // leaves is settled by the reading that composes the connectives, and where there is no
        // algebra to meet with, that answer is the whole of what is known.
        //
        // Of a position and not of what an operation answers. A count is a whole number whatever it
        // counts, so the algebra has words for every one of them and a count with no atom is one no
        // range was taken of here — which is what a caller reads a missing answer as, and is not
        // something this has anything to add to.
        if (atom == null) {
            return kind instanceof NumberAt.OfWhatNumber.OfItsOwnValue && settled != null
                    ? new NumericDomain.Bounds(settled.low(), settled.high()) : null;
        }
        NumericDomain.Bounds held = state.numbers().boundsOf(atom);
        // And what the choices leave it, which the algebra has no way to: it reads a clause as
        // written and never enters an alternative, so a number bounded in both branches of a
        // choice comes back from it unbounded. Met rather than preferred — the two are readings of
        // the same rules and each holds what the other cannot.
        //
        // Which of the two readings holds that answer is decided by the number and not here. A
        // position's own order is settled where the branches have their fate and a count's is
        // settled beside it, so each kind has one reader holding it: asked of one of them for both,
        // whichever kind that reader has no word for comes back from the algebra alone, which is
        // what left a bound written under a choice out of every line this compiler draws.
        return settled == null ? held
                : held.meet(new NumericDomain.Bounds(settled.low(), settled.high()));
    }

    /**
     * Whether {@code shape} is a choice the reading of the numbers an operation answers took in
     * whole: it composed the alternatives exactly, which it does only where each of them states a
     * rule about those numbers and about nothing the other readings hold of the same position
     * ({@link StatedByClauses.Part}). Asked of that reading's own account of the part, and not
     * worked out again from the shape of the clause.
     */
    private static boolean isAChoiceTheNumbersTookInWhole(InvariantChecker.Written reading,
                                                          ClauseExpr shape) {
        ReadByClauses.OfAPart account = reading.adopted().get(shape.at());
        return shape instanceof ClauseExpr.Joined joined
                && !(joined.how() == ConditionJoin.BOTH && joined.positive())
                && account != null && account.byDerivedNumbers().tookEveryPartInWhole();
    }

    /**
     * The values {@link #leftAt} leaves the number {@code kind} of {@code path}, as the runs they
     * lie in, or null where this has no word for them.
     *
     * <p>The same rules as {@link #leftAt} and the same reading, which answers the two together:
     * what it composed of the ends is {@code leftAt}'s, and what it composed of the values is
     * here. Met with the ends {@code leftAt} gives, so that a rule only the interval algebra read
     * narrows the runs as it narrows the ends.
     *
     * <p>Said only where the runs are the whole of what the rules leave the length
     * ({@link #setBoundsAndRunsAreTheRulesAt}), and then said however many runs there are: a
     * reader given these holds the strings as the set of the position met with them, and a rule
     * nothing states is a string it holds that the position does not. So null is the one answer
     * that says nothing, and a value that is the same as the ends is not told apart by being
     * absent. Runs are not the ends: a choice met with a bound can leave one run that stops short
     * of the end the bound placed — {@code length <= 8 && (length < 8 || length > 8)} leaves up
     * to seven and its end is eight — and a rule can take out a length past the ends.
     */
    public OrderedRuns runsLeftAt(RuleKey path, NumberAt.OfWhatNumber kind) {
        if (!(kind instanceof NumberAt.OfWhatNumber.OfWhatAnOperationAnswers)
                || !setBoundsAndRunsAreTheRulesAt(path)) {
            return null;
        }
        DerivedNumber number = DerivedNumber.of(new NumberAt<>(path, kind));
        OrderedRuns runs = number == null ? null : derived.runsAt(number);
        NumericDomain.Bounds ends = runs == null ? null : leftAt(path, kind);
        return ends == null ? runs
                : runs.meet(OrderedRuns.of(new OrderedInterval(ends.min(), ends.max())));
    }

    /**
     * Where the reading that composed this value's connectives stops one of its numbers, or null
     * where no line may be drawn on it.
     *
     * <p>Null for a number no rule spoke of and for one the rules leave no value at, which are the
     * two neither reader writes down: the first runs as far as it ever did, and what has been read
     * in the second is that the rules contradict — which is said by whoever answers whether a value
     * exists, and a line off those ends would fall where the order does not reach.
     */
    private OrderedInterval settledAt(RuleKey path, NumberAt.OfWhatNumber kind) {
        return switch (kind) {
            case NumberAt.OfWhatNumber.OfItsOwnValue _ -> settledOrder.knownAt(path);
            case NumberAt.OfWhatNumber.OfWhatAnOperationAnswers _ -> {
                // Nothing to look for where no choice settled a number of this value, which is most
                // of them. Asked all the same, every lookup builds a number to find nothing under,
                // and this one is asked once per candidate per counterfactual.
                if (derived.byNumber().isEmpty()) {
                    yield null;
                }
                DerivedNumber number = DerivedNumber.of(new NumberAt<>(path, kind));
                yield number == null ? null : derived.knownAt(number);
            }
            // No choice settles how many of a string's code points are in a class, what they come
            // to, which one stands at an index, how often a value occurs among its neighbours, or
            // the end of the values of a key: nothing the declarations write is about them.
            case NumberAt.OfWhatNumber.OfHowManyCodePointsAreIn _,
                 NumberAt.OfWhatNumber.OfWhatItsCodePointsComeTo _,
                 NumberAt.OfWhatNumber.OfTheCodePointAt _,
                 NumberAt.OfWhatNumber.OfTheWholeUnitsOf _,
                 NumberAt.OfWhatNumber.OfItsMultiplicity _,
                 NumberAt.OfWhatNumber.OfItsOccurrencesInEveryContainer _,
                 NumberAt.OfWhatNumber.OfTheOccurrencesOfAKey _,
                 NumberAt.OfWhatNumber.OfTheExtremeOfItsKey _ -> null;
        };
    }

    /**
     * A count one path has: the atom the clauses name it by, and the operation it is a count of.
     *
     * <p>One value and not two maps. The atom is what a rule about the count is recorded against and
     * the operation is what a coordinate names it by, and they are true of the same count — held
     * apart, a path could have one and not the other, and the pairing would be whatever the two
     * fill sites remembered. That is the shape of defect this whole change is about (#1027), and it
     * arrived here as part of the repair for it.
     */
    public record Counted(FactSubject atom, ValueName by) {

        public Counted {
            java.util.Objects.requireNonNull(atom, "a count is recorded against an atom");
            java.util.Objects.requireNonNull(by, "and is a count of some operation");
        }
    }

    /**
     * The count the declarations write of the value at {@code path}, with where they leave it, or
     * null where they write none.
     *
     * <p>Asked the other way round from {@link #leftAt}, and that is the whole of why it is its own
     * question. There a caller names the number it is on and is answered about that one; here a
     * caller has no number in mind and wants the one the declarations wrote — which is what a
     * reader crossing the two vocabularies of a position has, since what it is looking for is
     * whether there is a rule about a number at all.
     *
     * <p>Which operation, and not just the range. A range says where the number stops and says
     * nothing about what the number is of, and a caller working out which values it leaves has to
     * know the second — read off the position's shape instead, that would be this reading's answer
     * about which operations a shape has, worked out a second time somewhere else.
     */
    public CountLeft countLeftAt(RuleKey path) {
        Counted counted = countAt.get(path);
        if (counted == null) {
            return null;
        }
        return new CountLeft(counted.by(), leftAt(path,
                new NumberAt.OfWhatNumber.OfWhatAnOperationAnswers(counted.by(),
                        TakenArguments.NONE, ValueTransformation.NONE)));
    }

    /**
     * A count the declarations write of a value, and where they leave it.
     *
     * <p>The two together because neither answers a reader on its own: a range with no operation is
     * a run of numbers nothing says what of, and an operation with no range is a number nothing
     * bounded.
     */
    public record CountLeft(ValueName by, NumericDomain.Bounds left) {

        public CountLeft {
            java.util.Objects.requireNonNull(by, "a count is of some operation");
        }
    }

    /**
     * A number an operation accumulates over what is made of each element of a container of this
     * value, such as {@code List.sum(List.map(.amount, fs))}: a number of the container as a whole,
     * which no field of an element and no count of it says.
     *
     * <p>Said as what the rule wrote and not as the number a body would read: which number that is
     * — a taking of the container, or a run over a place of its elements or over what is computed
     * of each — is the input's reading to settle, and it settles it in one place for a rule and a
     * body alike ({@link #constraintsOver}).
     *
     * @param container what this value calls the container
     * @param each      what each element adds, as a form of the fields read off it; the element
     *                  itself where those are none. Fields of the element and not a name of this
     *                  value: what an element holds is a value with a declaration of its own, and
     *                  none of this value's rules is written at a name inside it
     */
    public record TotalSpokenOf(RuleKey container, ValueName operation,
                                LinearForm<List<String>> each) {

        public TotalSpokenOf {
            Objects.requireNonNull(container, "a total is of some container");
            Objects.requireNonNull(operation, "taken by some operation");
            Objects.requireNonNull(each, "of something made of each element");
        }
    }

    /**
     * The total {@code call} is, or null where it is none: an operation that accumulates what a
     * container holds, called on a place of this value or on what a closure of one parameter
     * makes of each element of one ({@code List.map}), where that is a form of the element's
     * fields.
     */
    private TotalSpokenOf totalOf(Term call) {
        ValueName operation = call.calledOperation();
        if (operation == null || call.parts().size() != 1
                || DefaultBoundOperationFacts.get().accumulates(operation) == null) {
            return null;
        }
        Term walked = call.parts().getFirst();
        LinearForm<List<String>> each = LinearForm.atom(List.of());
        BoundOperationFacts.Assembled mapped = walked.calledOperation() == null ? null
                : DefaultBoundOperationFacts.get().assembles(walked.calledOperation());
        if (mapped != null && mapped.piece() == PieceOfAnElement.THE_CLOSURES_ANSWER
                && walked.parts().size() == 2) {
            each = walked.parts().get(mapped.closure().position()).formAClosureOfOneAnswers();
            walked = walked.parts().get(mapped.source().position());
        }
        RuleKey container = each == null ? null : namedBy.get(FactSubject.of(walked));
        return container == null ? null : new TotalSpokenOf(container, operation, each);
    }

    /** The atom of a count this reading may not have, which is what every lookup of one wants. */
    private static FactSubject atomOf(Counted counted) {
        return counted == null ? null : counted.atom();
    }

    /**
     * The subject the clauses of a value write one coordinate of it under, or null where they write
     * none.
     *
     * <p>Null for an operation the clause vocabulary has no word for, which is not a gap. What a
     * clause is written about is the value at a name or how much it holds; a guard bounding
     * {@code Time.hour(t)} names a number the declarations never mention, so what they say about it
     * is nothing — and nothing is what a lookup finding no subject already means everywhere here.
     */
    private FactSubject subjectAt(RuleKey path, NumberAt.OfWhatNumber kind) {
        return switch (kind) {
            case NumberAt.OfWhatNumber.OfItsOwnValue _ -> atomAt.get(path);
            case NumberAt.OfWhatNumber.OfWhatAnOperationAnswers taken ->
                    souther.compiler.check.NumericMeasures.isMeasure(taken.operation())
                            ? atomOf(countAt.get(path)) : null;
            // A number the declarations never mention.
            case NumberAt.OfWhatNumber.OfHowManyCodePointsAreIn _,
                 NumberAt.OfWhatNumber.OfWhatItsCodePointsComeTo _,
                 NumberAt.OfWhatNumber.OfTheCodePointAt _,
                 NumberAt.OfWhatNumber.OfTheWholeUnitsOf _,
                 NumberAt.OfWhatNumber.OfItsMultiplicity _,
                 NumberAt.OfWhatNumber.OfItsOccurrencesInEveryContainer _,
                 NumberAt.OfWhatNumber.OfTheOccurrencesOfAKey _,
                 NumberAt.OfWhatNumber.OfTheExtremeOfItsKey _ -> null;
        };
    }

    /**
     * A run every value of which the rules leave the value at {@code path}, or null where none is
     * shown: what the bounds say is shown to be the whole of what the rules leave ({@link
     * #projection}), and the run is the one the arithmetic shows the value fills
     * ({@link NumericDomain#wholeRunOf}).
     */
    NumericDomain.Bounds wholeRunAt(RuleKey path) {
        FactSubject atom = atomAt.get(path);
        return atom == null || !projectionAt(path).isCertified() ? null
                : constraints.numbers().wholeRunOf(atom);
    }

    /**
     * How much of what the rules say the bounds at {@code place} are able to state.
     *
     * <p>What {@link #projection} says, except where everything that stood in its way is a rule
     * shown to stand apart from the place ({@link ProjectionEvidence.StandsApart}). The algebra was
     * given every rule but those and proved what it was given, and each of those names a place no
     * rule relates to this one and leaves that place some value: so every value the bounds leave
     * this place is part of a whole value, whatever those rules refuse.
     *
     * <p>Anything else in the way is in the way here too. A rule the reading never met may name any
     * place, a rule the algebra was given and could not prove may be about this one, and a value
     * whose rules leave nothing has no place to be exact about.
     */
    public ProjectionEvidence projectionAt(RuleKey place) {
        // Not computeIfAbsent: showing a rule apart asks the readings of other declarations,
        // and an update of this map is not to be held open while they are read.
        ProjectionEvidence known = projectedAt.get(place);
        if (known == null) {
            known = projectionWorkedOutAt(place);
            projectedAt.putIfAbsent(place, known);
        }
        return known;
    }

    /** {@link #projectionAt}, worked out. */
    private ProjectionEvidence projectionWorkedOutAt(RuleKey place) {
        ProjectionEvidence whole = projection();
        if (place.isTheValueItself()
                || !(constraints.numbers().projectionCertification()
                        instanceof ProjectionCertification.Certified(var by))) {
            return whole;
        }
        List<ProjectionEvidence.StandsApart> apart = standingApart(whole, place, asked());
        return apart == null ? whole : new ProjectionEvidence.CertifiedExact(by, apart);
    }

    /**
     * The rules shown to stand apart from {@code place}, where they are all that kept
     * {@code whole} from being certified — or null where it is certified, or where anything else
     * stood in its way.
     *
     * @param place the place asked about, or null where what is asked is whether this value holds
     *              anything at all, which no place has to stand apart from
     * @param asked the declarations a value of which is being shown to exist, this one among them:
     *              a value holding one of its own kind is not shown to exist by asking it again
     */
    private List<ProjectionEvidence.StandsApart> standingApart(ProjectionEvidence whole,
                                                               RuleKey place,
                                                               Set<TypeSymbol.AtModule> asked) {
        if (!(whole instanceof ProjectionEvidence.NotCertified(
                        List<ProjectionEvidence.Cause> causes))
                || !notGathered.isEmpty()
                || !(constraints.numbers().projectionCertification()
                        instanceof ProjectionCertification.Certified)) {
            return null;
        }
        Set<RuleRef> unheld = new LinkedHashSet<>();
        for (ProjectionEvidence.Cause each : causes) {
            if (operatorsOfOnlyADefinition(each, place) || theImageOfOnlyADefinition(each, place)) {
                continue;
            }
            if (!(each instanceof ProjectionEvidence.Cause.Unrepresented(RuleRef rule, String _))) {
                return null;
            }
            unheld.add(rule);
        }
        Map<InvariantChecker.PartReading, Set<RuleKey>> placesOf = tied().placesOf();
        List<ProjectionEvidence.StandsApart> apart = new ArrayList<>();
        for (RuleRef rule : unheld) {
            List<ProjectionEvidence.StandsApart> shown =
                    standsApart(rule, place, placesOf, asked);
            if (shown == null) {
                return null;
            }
            shown.stream().filter(one -> !apart.contains(one)).forEach(apart::add);
        }
        return apart;
    }

    /**
     * Whether {@code cause} is that the operators of a rule are not shown to answer, the rule
     * saying nothing but that places are numbers made of places it leaves free
     * ({@link ComputedNumbers#leavesFree}).
     *
     * <p>Such a rule is met by the number it comes to at any places: every step of the number is
     * held inside the order it is worked out in, and the number lies inside what the defined place
     * admits. So the operators answer wherever the rest of the rules put the places, and a value
     * exists where the rest has one. That is the question asked where {@code place} is null.
     *
     * <p>Of a place the number is made of it says as much: the rule leaves that place as free as
     * it was ({@link ReadingEvidence#isFreedByDefinition}), so every value the rest of the rules
     * leave it is in a whole value, with the defined place at the number. Of the defined place it
     * says nothing, since the values the bounds leave there are the image of the number and not a
     * box.
     *
     * @param place the place asked about, or null where what is asked is whether a value exists
     */
    private boolean operatorsOfOnlyADefinition(ProjectionEvidence.Cause cause, RuleKey place) {
        return cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer(RuleRef rule)
                && asksAwayFromWhatOnlyADefinitionDefines(rule, place);
    }

    /**
     * Whether {@code cause} is that the bounds hold the hull of what a place defined by a rule
     * comes to ({@link ReadingEvidence#definitions}), the rule saying nothing but such
     * definitions: asked of whether a value exists, or of a place the number is made of, the
     * hull says no less than the image does, as {@link #operatorsOfOnlyADefinition} says of
     * the operators. Of the defined place it says what it says, which is the hull.
     */
    private boolean theImageOfOnlyADefinition(ProjectionEvidence.Cause cause, RuleKey place) {
        return cause instanceof ProjectionEvidence.Cause.Lossy(RuleRef rule, FactSubject defined,
                        var _)
                && rule instanceof RuleRef.Invariant invariant
                && took.definitions().getOrDefault(invariant, Set.of()).contains(defined)
                && asksAwayFromWhatOnlyADefinitionDefines(rule, place);
    }

    /** Whether {@code rule} says nothing but that places are numbers made of places it leaves
     *  free, and {@code place} is none it defines: null, asking whether a value exists, or one of
     *  the places it leaves free. */
    private boolean asksAwayFromWhatOnlyADefinitionDefines(RuleRef rule, RuleKey place) {
        return took.isOnlyDefining(rule)
                && (place == null || (rule instanceof RuleRef.Invariant invariant
                        && atomAt.get(place) instanceof FactSubject at
                        && took.isFreedByDefinition(invariant, at)));
    }

    /** Which places the parts of this value's rules tie together, made the first time it is
     *  asked: the answer turns on the parts naming each place, which are this value's alone. */
    private TiedPlaces tied() {
        TiedPlaces known = tied;
        if (known == null) {
            known = TiedPlaces.of(naming);
            tied = known;
        }
        return known;
    }

    /**
     * Where {@code rule} stands apart from {@code place}, at each place a reading of it names, or
     * null where that is not shown.
     *
     * <p>The places a reading names are tied to one another and to every place a part naming one
     * of them names, and so on ({@link TiedPlaces}); a part naming a place above one
     * reads it as well. Shown where none of the places tied to a reading's is the value itself, or
     * at, under or above {@code place}, and the rules are shown to leave them some value together
     * ({@link #holdTogether}). No part ties them to anything else, so that value stands beside
     * every value the rest of the rules leave, and what the rest leave {@code place} is what all of
     * them do. Each reading is its own: a newtype's rule read at two fields refuses a value of each,
     * and a value of one has nothing to do with the other.
     *
     * @param placesOf the places each reading of a part names
     */
    private List<ProjectionEvidence.StandsApart> standsApart(
            RuleRef rule, RuleKey place, Map<InvariantChecker.PartReading, Set<RuleKey>> placesOf,
            Set<TypeSymbol.AtModule> asked) {
        List<ProjectionEvidence.StandsApart> out = new ArrayList<>();
        for (Map.Entry<InvariantChecker.PartReading, Set<RuleKey>> read : placesOf.entrySet()) {
            if (!read.getKey().part().rule().equals(rule)) {
                continue;
            }
            Set<RuleKey> together = tied().tiedTo(read.getValue().iterator().next());
            if (!apartFrom(together, place)
                    || !holdTogether(together, placesOf, asked)) {
                return null;
            }
            read.getValue().stream().map(at -> new ProjectionEvidence.StandsApart(rule, at))
                    .filter(each -> !out.contains(each)).forEach(out::add);
        }
        return out.isEmpty() ? null : out;
    }

    /** Whether none of {@code tied} is the value itself, or at, under or above {@code place} —
     *  which is null where no place is asked about. */
    private static boolean apartFrom(Set<RuleKey> tied, RuleKey place) {
        return tied.stream().noneMatch(at -> at.isTheValueItself()
                || (place != null && (at.isAtOrUnder(place) || place.isAtOrUnder(at))));
    }

    /**
     * Whether the rules are shown to leave the places {@code tied} some value together, where no
     * part ties them to any other place.
     *
     * <p>One place is shown to hold a value as {@link #holdsAValueAt} shows it. Several are shown
     * by a value of this declaration at the fields they are in that every part naming one of them
     * holds of ({@link ADeclarationsWitness}): each value at each place may be refused by a rule
     * about another, so a value of each is not a value of all of them.
     */
    private boolean holdTogether(Set<RuleKey> together,
                                 Map<InvariantChecker.PartReading, Set<RuleKey>> placesOf,
                                 Set<TypeSymbol.AtModule> asked) {
        if (together.size() == 1) {
            return holdsAValueAt(together.iterator().next(), placesOf, asked);
        }
        return writtenAt(new Joint(together, Map.of())).isPresent();
    }

    /** {@link #writtenOver} of {@code joint}, worked out once for each. */
    private Optional<Map<RuleKey, Object>> writtenAt(Joint joint) {
        // No declaration stands under the value, so there are no fields to write a value at.
        if (named == null) {
            return Optional.empty();
        }
        return heldTogether.computeIfAbsent(joint, this::writtenOver);
    }

    /**
     * Where {@code place} is one of a set of places a rule the bounds do not hold ties together,
     * the constant at each place of that set, as the fold reads one, in a value written down that
     * every part naming one of them holds of and that holds each place {@code fixed} names among
     * them at what it gives — empty where {@code place} is in no such set or no such value is
     * written down.
     *
     * <p>What a builder of a value of this declaration offers at those places. Chosen a place at a
     * time against what the rules leave each, the second of {@code String.contains("q", a)} and
     * {@code String.contains(a, b)} was chosen against nothing, since what a rule relating two
     * strings leaves one is not a set of strings, and the value was refused.
     *
     * <p>Asked with what the builder has already put at the others, because the value is one value
     * of all of them. A part of a value found with nothing held, written beside another value at
     * the rest, is a value the rules were never shown to hold of: under
     * {@code String.contains(a, b)} the empty string at both is a value, and an empty {@code b}
     * beside an {@code a} of {@code "x"} is none.
     *
     * @param fixed the constants, as the fold reads one, a builder has already put at places of this
     *              value
     */
    public Map<RuleKey, Object> writtenTogether(RuleKey place, Map<RuleKey, Object> fixed) {
        Set<RuleKey> together = tied().tiedTo(place);
        if (together.size() < 2 || !apartFrom(together, null)
                || !namedByARuleTheBoundsDoNotHold(together)) {
            return Map.of();
        }
        Map<RuleKey, Object> held = new LinkedHashMap<>();
        fixed.forEach((at, value) -> {
            if (together.stream().anyMatch(at::isAtOrUnder)) {
                held.put(at, value);
            }
        });
        return writtenAt(new Joint(together, held)).orElse(Map.of());
    }

    /** Whether a part of a rule the bounds do not hold names one of {@code places}. */
    private boolean namedByARuleTheBoundsDoNotHold(Set<RuleKey> places) {
        if (!(projection() instanceof ProjectionEvidence.NotCertified(
                List<ProjectionEvidence.Cause> causes))) {
            return false;
        }
        Set<RuleRef> unheld = new HashSet<>();
        causes.forEach(each -> {
            if (each instanceof ProjectionEvidence.Cause.Unrepresented(RuleRef rule, String _)) {
                unheld.add(rule);
            }
        });
        return places.stream().anyMatch(at -> naming.getOrDefault(at, Set.of()).stream()
                .anyMatch(read -> unheld.contains(read.part().rule())));
    }

    /**
     * A value of this declaration at the fields the places {@code joint} ties together are in,
     * holding the constants it holds some of them to, that every part naming one of them holds of,
     * as the constant at each of those places and at each place under one of them — see
     * {@link #holdTogether}.
     *
     * <p>Asked of each clause such a part is in, as it comes out where its other parts hold
     * ({@link InvariantChecker.Written#withPartsSettled}). Those name places no part ties to these,
     * and are shown to hold of the places they name by what is shown of those. Asked of the whole
     * clause, a part about a field not written here stopped the clause from folding, and a rule
     * written as one clause of two parts was not shown where the same two written as two clauses
     * were. A binding the clause is read under is still worked out, and one naming a field not
     * written here stops the fold as it did.
     */
    private Optional<Map<RuleKey, Object>> writtenOver(Joint joint) {
        Set<RuleKey> together = joint.together();
        Set<String> fields = new LinkedHashSet<>();
        together.forEach(at -> fields.add(at.steps().getFirst()));
        Map<InvariantChecker.ReadingId, Set<PartId<RuleRef.Invariant>>> kept =
                new LinkedHashMap<>();
        together.forEach(at -> naming.getOrDefault(at, Set.of()).forEach(read ->
                kept.computeIfAbsent(read.reading(), _ -> new LinkedHashSet<>())
                        .add(read.part())));
        Map<Core, Set<Set<PartId<RuleRef.Invariant>>>> seen = new IdentityHashMap<>();
        List<Core> rules = new ArrayList<>();
        for (InvariantChecker.Written each : readings) {
            Set<PartId<RuleRef.Invariant>> parts = kept.get(each.opened());
            if (parts == null
                    || !seen.computeIfAbsent(each.clause(), _ -> new HashSet<>()).add(parts)) {
                continue;
            }
            Map<PartId<RuleRef.Invariant>, Boolean> others = new LinkedHashMap<>();
            each.parts().stream().map(Clauses.StatedPart::id)
                    .filter(id -> !parts.contains(id))
                    .forEach(id -> others.put(id, Boolean.TRUE));
            Core held = each.withPartsSettled(others);
            if (held == null) {
                return Optional.empty();
            }
            rules.add(held);
        }
        Map<List<String>, Object> pinned = new LinkedHashMap<>();
        joint.held().forEach((at, value) -> pinned.put(at.steps(), value));
        Map<List<String>, Object> written = ADeclarationsWitness.written(source, named, fields,
                rules, this::stringsAdmittedAt, pinned);
        if (written == null) {
            return Optional.empty();
        }
        // The fields are written whole, and only the places these are or are under are this
        // value's to offer: the rest of a field is the rest of the rules'.
        Map<RuleKey, Object> out = new LinkedHashMap<>();
        written.forEach((steps, value) -> {
            RuleKey place = placeReachedBy(steps);
            if (place != null && together.stream().anyMatch(place::isAtOrUnder)) {
                out.put(place, value);
            }
        });
        return Optional.of(out);
    }

    /**
     * Whether the rules are shown to leave the place {@code at} some value, at a place only parts
     * naming nothing else name.
     *
     * <p>That one value is there, and nothing about the rest: what the place admits stays as it was
     * read. Two ways to show it. A set read in full with a value in it is one. The other is for a
     * container whose elements are values of a declaration of their own, which no set read here
     * speaks for: one of no element or of one is shown to be a value where the arithmetic leaves
     * it that size, every part naming it is either a bound on its size the arithmetic took in or a
     * call whose law holds of every container that size ({@link WhatALawSaysOfAFewElements}), and,
     * for one element, the element's declaration is shown to hold a value. Under
     * {@code List.length(value) >= 1 && List.allDistinctBy(.product, value)}, a list of one line is
     * that value whatever the line is. And a value no set read here holds whole is shown to be
     * there where the rules say only where one number taken of it falls ({@link #answeredOfIt}).
     *
     * <p>Which of the two a part is is asked of the part. A bound on the size is one the bounds
     * hold, as the rule it is a part of is held where every part of it is, and a part beside it in
     * the same clause the bounds do not hold is a part of its own: asked of the rule, the bound was
     * taken for a call, and a clause written as the two joined was not shown where the same two
     * written as two clauses were.
     */
    private boolean holdsAValueAt(RuleKey at,
                                  Map<InvariantChecker.PartReading, Set<RuleKey>> placesOf,
                                  Set<TypeSymbol.AtModule> asked) {
        if (!handedOn.contains(at)) {
            AdmissibleSet left = admits(at);
            return (left.completeness() instanceof AdmissibleSet.Completeness.Complete
                    && TextExtents.shownToHoldAValue(left.approximation()))
                    || answeredOfIt(at);
        }
        Counted counted = countAt.get(at);
        NumericDomain.Bounds sizes = counted == null ? NumericDomain.Bounds.OPEN
                : constraints.numbers().wholeRunOf(counted.atom());
        if (sizes == null) {
            return false;
        }
        List<IntFunction<Boolean>> laws = new ArrayList<>();
        for (InvariantChecker.PartReading read : naming.getOrDefault(at, Set.of())) {
            InvariantChecker.Written written = writtenBy(read.reading());
            if (written == null || !placesOf.get(read).equals(Set.of(at))) {
                return false;
            }
            if (boundsOnlyTheSize(written, read.part(), counted)) {
                continue;
            }
            IntFunction<Boolean> law = lawOfThePart(written, read.part());
            if (law == null) {
                return false;
            }
            laws.add(law);
        }
        for (int size = 0; size <= 1; size++) {
            int held = size;
            if (sizes.admits(ExactRatio.of(size))
                    && laws.stream().allMatch(law -> Boolean.TRUE.equals(law.apply(held)))
                    && (size == 0 || elementHoldsAValue(at, asked))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether every rule naming the place {@code at} says where one number an operation answers of
     * it falls and nothing else, the operation answers every number it can give of some value, and
     * the rules leave that number a value.
     *
     * <p>Then a value of the place answers a number the rules leave, and that is all they ask of
     * it. Under {@code Date.day(value) == 1}, the first of any month is that value. One number and
     * not several: each of {@code Date.day} and {@code Date.month} answers every number it can give,
     * and a day and a month the rules leave one at a time may still be no date together.
     *
     * <p>Every part is a comparison of its own, whose forms are over that number alone and are the
     * part as the bounds hold it, so what the run leaves is what the part admits. And every part is
     * written as the call held against a whole number and nothing besides
     * ({@link #comparesACallWithAWholeNumber}): the forms are what the part comes to, and say
     * nothing of whether a value gets through working it out. {@code Date.day(value) + M > 0}
     * comes to a day above nought less the greatest {@code Int}, and no date is one it holds of.
     */
    private boolean answeredOfIt(RuleKey at) {
        FactSubject place = atomAt.get(at);
        if (place == null || classAt(at) instanceof HeldClass.NoValue) {
            return false;
        }
        Set<FactSubject> numbers = constraints.numbers().atomsSpokenOf();
        FactSubject answered = null;
        for (InvariantChecker.PartReading read : naming.getOrDefault(at, Set.of())) {
            InvariantChecker.Written written = writtenBy(read.reading());
            Map<ClauseOccurrence, InvariantChecker.PartAsRead> parts =
                    written == null ? null : written.constrained().get(read.part());
            if (parts == null || parts.isEmpty()) {
                return false;
            }
            for (InvariantChecker.PartAsRead each : parts.values()) {
                InvariantChecker.PartRead said = each.said();
                if (!(each.of() instanceof ClauseExpr.Leaf leaf)
                        || !comparesACallWithAWholeNumber(leaf.of())
                        || said.narrowable().size() != 1
                        || said.stated().isEmpty()) {
                    return false;
                }
                FactSubject atom = said.narrowable().iterator().next();
                // The comparison is a subject as well, which a fact about it is keyed on: what
                // it may not name is another number.
                if (!said.constrained().stream().filter(numbers::contains)
                                .collect(Collectors.toSet()).equals(Set.of(atom))
                        || !said.stated().stream().allMatch(stated ->
                                stated.form().coefs().keySet().equals(Set.of(atom)))
                        || (answered != null && !answered.equals(atom))) {
                    return false;
                }
                answered = atom;
            }
        }
        if (answered == null || answered.identity().parts().size() != 1
                || !answered.identity().parts().getFirst().equals(place.identity())) {
            return false;
        }
        ValueName operation = answered.identity().calledOperation();
        NumericDomain.Bounds run = constraints.numbers().wholeRunOf(answered);
        return operation != null
                && DefaultBoundOperationFacts.get().everyAnswerItCanGiveHasASourceValue(operation)
                && run != null && run.holdsAValue();
    }

    /**
     * Whether {@code part} is written as a call on places held against a whole number, either way
     * round, with nothing worked out beside them: the comparison of two whole numbers answers, so
     * the part is worked out wherever the call is.
     */
    private static boolean comparesACallWithAWholeNumber(Core part) {
        Comparison compared = Core.withoutStanding(part) instanceof Core.Binary binary
                ? Comparison.of(binary).orElse(null) : null;
        if (compared == null) {
            return false;
        }
        Core left = Core.withoutStanding(compared.left());
        Core right = Core.withoutStanding(compared.right());
        return (aCallOnPlaces(left) && right instanceof Core.Int)
                || (left instanceof Core.Int && aCallOnPlaces(right));
    }

    /** Whether {@code e} is a call each argument of which is a place read as it is: one written
     *  to a function, or one kept as the library operation it calls. */
    private static boolean aCallOnPlaces(Core e) {
        List<Core> args = switch (Core.withoutStanding(e)) {
            case Core.Call call -> call.args();
            case Core.PreservedCall kept -> kept.args();
            default -> null;
        };
        return args != null && args.stream().allMatch(FieldDomains::readOffAsItStands);
    }

    /** The reading {@code opened}, or null where none of this value's readings is. */
    private InvariantChecker.Written writtenBy(InvariantChecker.ReadingId opened) {
        for (InvariantChecker.Written each : readings) {
            if (each.opened().equals(opened)) {
                return each;
            }
        }
        return null;
    }

    /**
     * What {@code written}'s clause comes to at a container of nought or one element, where
     * {@code part} is a call of an operation whose truth a law settles, the container being one of
     * its arguments as written, and the clause's other parts hold — or null where it is not.
     *
     * <p>The container is the one argument that is a value read off as it stands: the others are a
     * closure or another value the law says nothing of at that size, and a law that turns on them
     * answers null for every size.
     *
     * <p>The clause is worked out with the part put in place by what the law says of the call and
     * the other parts held to hold ({@link InvariantChecker.Written#withPartsSettled}), which they
     * are shown to by what is asked of the places they name. A binding the clause is read under is
     * worked out as written, and one naming a place stops the fold, so no size is answered.
     */
    private IntFunction<Boolean> lawOfThePart(InvariantChecker.Written written,
                                              PartId<RuleRef.Invariant> part) {
        ClauseExpr.Leaf stated = written.parts().stream()
                .filter(each -> each.id().equals(part))
                .map(Clauses.StatedPart::of)
                .filter(ClauseExpr.Leaf.class::isInstance).map(ClauseExpr.Leaf.class::cast)
                .findFirst().orElse(null);
        if (stated == null
                || !(Core.withoutStanding(stated.of()) instanceof Core.PreservedCall call)
                || !(DefaultBoundOperationFacts.get().settled(call.declared().operation(),
                        OperationLaw.Observed.TRUTH)
                        instanceof BoundOperationFacts.Settled.ByALaw(
                                OperationLaw.Observation<DeclaredArgument>(
                                        AnswerAspect aspect,
                                        LawProposition<DeclaredArgument> law), var _))
                || aspect != AnswerAspect.TRUTH) {
            return null;
        }
        int container = -1;
        for (int i = 0; i < call.args().size(); i++) {
            if (readOffAsItStands(call.args().get(i))) {
                if (container >= 0) {
                    return null;
                }
                container = i;
            }
        }
        if (container < 0) {
            return null;
        }
        int at = container;
        Map<PartId<RuleRef.Invariant>, Boolean> others = new LinkedHashMap<>();
        written.parts().stream().map(Clauses.StatedPart::id).filter(id -> !id.equals(part))
                .forEach(id -> others.put(id, Boolean.TRUE));
        CoreConstantEval fold = CoreConstantEval.against(source.symbols(), Denotations.none());
        return size -> {
            Boolean answers = WhatALawSaysOfAFewElements.holds(law, at, size);
            if (answers == null) {
                return null;
            }
            Map<PartId<RuleRef.Invariant>, Boolean> settled = new LinkedHashMap<>(others);
            settled.put(part, answers == stated.positive());
            Core clause = written.withPartsSettled(settled);
            if (clause == null) {
                return null;
            }
            return fold.eval(clause).orElse(null) instanceof Boolean holds ? holds : null;
        };
    }

    /** Whether {@code value} is a value read off as it stands: a name, or a field of one, whatever
     *  wider type it is let stand as. */
    private static boolean readOffAsItStands(Core value) {
        return switch (value) {
            case Core.Widen widen -> readOffAsItStands(widen.value());
            case Core.Read _ -> true;
            case Core.FieldAccess access -> readOffAsItStands(access.target());
            case Core.FieldProjection projection -> readOffAsItStands(projection.base());
            default -> false;
        };
    }

    /** Whether every reading of {@code part} in {@code written} states something of how many
     *  {@code counted} counts and of nothing else. */
    private static boolean boundsOnlyTheSize(InvariantChecker.Written written,
                                             PartId<RuleRef.Invariant> part, Counted counted) {
        Map<ClauseOccurrence, InvariantChecker.PartAsRead> read = written.constrained().get(part);
        if (counted == null || read == null || read.isEmpty()) {
            return false;
        }
        Set<FactSubject> size = Set.of(counted.atom());
        return read.values().stream().allMatch(each -> each.said().narrowable().equals(size)
                && !each.said().stated().isEmpty()
                && each.said().stated().stream().allMatch(stated ->
                        size.containsAll(stated.form().coefs().keySet())));
    }

    /**
     * Whether a value of the declaration the elements of the container at {@code at} are of is
     * shown to exist — none where they are not of a declaration this reads.
     */
    private boolean elementHoldsAValue(RuleKey at, Set<TypeSymbol.AtModule> asked) {
        TypeSymbol.AtModule element = elementOf(at);
        if (element == null || asked.contains(element)) {
            return false;
        }
        Set<TypeSymbol.AtModule> deeper = new LinkedHashSet<>(asked);
        deeper.add(element);
        return readingOf(element).shownToHoldAValue(deeper);
    }

    /** {@code declaration} read in the world this value was, made when it is first asked for. */
    private FieldDomains readingOf(TypeSymbol.AtModule declaration) {
        FieldDomains known = beneath.get(declaration);
        if (known == null) {
            known = of(declaration, RuleReadingContext.of(source, policy,
                    DeclarationReadings.borrowing(named.key(), stringMachines, revision), today));
            beneath.putIfAbsent(declaration, known);
        }
        return known;
    }

    /** The declaration the elements of the list or set at {@code at} are of, or null where they are
     *  not of one, or {@code at} is not reached through fields. */
    private TypeSymbol.AtModule elementOf(RuleKey at) {
        if (named == null) {
            return null;
        }
        Type here = new Type.Ref(named);
        for (String step : at.steps()) {
            if (!(source.inners().terminal(here) instanceof Type.Ref(TypeSymbol.AtModule record))) {
                return null;
            }
            here = source.fieldTypes().of(record).get(step);
            if (here == null) {
                return null;
            }
        }
        Type element = switch (source.inners().terminal(here)) {
            case Type.ListOf list -> list.element();
            case Type.SetOf set -> set.element();
            case null, default -> null;
        };
        return element instanceof Type.Ref(TypeSymbol.AtModule declared) ? declared : null;
    }

    /**
     * Whether some value of this declaration is shown to exist.
     *
     * <p>Where what the bounds say is certified, or every rule in its way stands apart and is shown
     * to leave its place a value ({@link #standingApart}); and every container whose elements are
     * read as a declaration of their own is shown to hold a value as well
     * ({@link #holdsAValueAt}). A certificate speaks for this value's own rules and for none of
     * those.
     */
    public boolean shownToHoldAValue() {
        return shownToHoldAValue(asked());
    }

    /** The same, where {@code asked} are the declarations already being asked, so that one holding
     *  itself is not asked again. */
    private boolean shownToHoldAValue(Set<TypeSymbol.AtModule> asked) {
        if (!notGathered.isEmpty() || infeasible()) {
            return false;
        }
        ProjectionEvidence whole = projection();
        Set<RuleKey> shown = new LinkedHashSet<>();
        if (!(whole instanceof ProjectionEvidence.CertifiedExact)) {
            List<ProjectionEvidence.StandsApart> apart = standingApart(whole, null, asked);
            if (apart == null) {
                return handedOn.isEmpty() && holdsInAWitness();
            }
            apart.forEach(each -> shown.add(each.at()));
        }
        Map<InvariantChecker.PartReading, Set<RuleKey>> placesOf = tied().placesOf();
        for (RuleKey container : handedOn) {
            Set<RuleKey> together = tied().tiedTo(container);
            if (!shown.contains(container) && (!apartFrom(together, null)
                    || !holdTogether(together, placesOf, asked))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether a value of this declaration is written down that every rule of it holds of
     * ({@link ADeclarationsWitness}).
     *
     * <p>What shows a value to exist where the bounds are not the whole of what the rules leave: a
     * rule relating several numbers to one another states no end, so no certificate speaks for the
     * declaration, and a value is exhibited instead. Asked of the rules as the reading of this
     * declaration holds them, each over the bindings of its fields.
     */
    private boolean holdsInAWitness() {
        return writtenWhole(Map.of()) != null;
    }

    /**
     * Whether a value of this declaration is written down holding the constants {@code held} at
     * the places they name, that every rule of the declaration holds of. Where none is, the
     * places are not shown to hold those numbers together, which says nothing about whether a
     * value does.
     *
     * <p>Asked only where every clause of the declaration was gathered: a clause left out is a
     * rule the value written is not held to, so a value written would stand for none of them.
     *
     * @param held the constant at each place, by the fields that reach it, as the fold reads a
     *             constant: a {@code Long} for an {@code Int}, a {@code BigDecimal} for a
     *             {@code Decimal}
     */
    public boolean holdsAValueWith(Map<RuleKey, Object> held) {
        if (!notGathered.isEmpty()) {
            return false;
        }
        Map<List<String>, Object> pinned = new LinkedHashMap<>();
        held.forEach((at, value) -> pinned.put(at.steps(), value));
        return writtenWhole(pinned) != null;
    }

    /** {@link ADeclarationsWitness#written} of every rule of the declaration over all its fields,
     *  holding {@code pinned}, or null where no value is written. */
    private Map<List<String>, Object> writtenWhole(Map<List<String>, Object> pinned) {
        // A witness is a value of a declaration with its fields written down. A value no declaration
        // stands under has no fields to write, so none is exhibited.
        if (named == null) {
            return null;
        }
        Map<Core, Boolean> seen = new IdentityHashMap<>();
        List<Core> rules = new ArrayList<>();
        for (InvariantChecker.Written each : readings) {
            if (seen.put(each.clause(), Boolean.TRUE) == null) {
                rules.add(each.clause());
            }
        }
        return ADeclarationsWitness.written(source, named, Set.copyOf(source.layout().of(named)),
                rules, this::stringsAdmittedAt, pinned);
    }

    /** A string the reading of this declaration admits at {@code place}: the least one its
     *  language holds, or each string a finite set lists. */
    private List<String> stringsAdmittedAt(List<String> steps) {
        RuleKey place = placeReachedBy(steps);
        return place == null ? List.of() : admits(place).approximation().stringsItNames();
    }

    /**
     * The name the reading knows the place the fields {@code steps} reach by, or null where it
     * knows it by none.
     *
     * <p>Found among those it has rather than made: what a rule may name is decided where names
     * are read, and this has no say in it.
     */
    private RuleKey placeReachedBy(List<String> steps) {
        return admittedByName.keySet().stream()
                .filter(each -> each.steps().equals(steps)).findFirst().orElse(null);
    }

    /**
     * How much of what the rules say these bounds are able to state.
     *
     * <p>Asked of the value and not of one name in it, because what it licenses is existential:
     * a row at an edge is a whole value with that edge in it, and a rule about some other name
     * can refuse to be part of any such value. Two labels on one record that cannot both be written
     * leave every number beside them with edges nothing can reach, however plainly the numbers
     * themselves were read.
     *
     * <p>Read off the reading that made the bounds and not off a second walk of the declarations.
     * A walk classifying each rule by its shape asks what could have become a bound, which is an
     * answer about this compiler's interval algebra wearing the model's words — and it went on
     * saying a rule was unread where the algebra had taken it in whole.
     *
     * <p>Where this is not exact the bounds still hold: every value they exclude is truly excluded,
     * and a value they admit may be one nothing can build. What settles such an edge is a witness.
     *
     * <p>Worked out the first time it is asked: the answer turns on the readings of this value
     * alone, and it is asked again at every place a projection is asked of.
     */
    public ProjectionEvidence projection() {
        ProjectionEvidence known = projected;
        if (known == null) {
            known = evidenceLeaving(List.of());
            projected = known;
        }
        return known;
    }

    /**
     * What {@link #projection} says of what the readings were given, which it is made of and which
     * the question below is made of as well.
     *
     * @param others        every cause but a part left unrepresented, unordered
     * @param certification what the algebra says of the ranges it derived
     * @param unstated      the parts of rules the bounds hold nothing of
     */
    private record Gathered(List<ProjectionEvidence.Cause> others,
                            souther.compiler.numeric.ProjectionCertification certification,
                            List<PartUnstated> unstated) {}

    /**
     * One occurrence of a part the bounds hold nothing of.
     *
     * <p>Whether the set of values holds the statement it is a statement of whole: what is needed to
     * take it out of what stands in the way of the bounds where the set holds it. A cause names a
     * rule and a place, which is as far as an author is sent; whether the set holds a rule is a
     * question about one statement of it, asked where the statement is known.
     *
     * @param paths          the names the occurrence is about
     * @param valuesHoldWhole false for a connective or a binding above the statements, which no
     *                        reading decides anything at
     * @param runsHoldWhole  whether the part is a choice between bounds on the length of one
     *                        string, which the runs of the length hold whole beside the ends
     *                        ({@link #runsLeftAt}). A cause all the same for what reads the ends
     *                        and the set without the runs: they hold nothing of it
     * @param classHoldsWhole whether the part leaves a remainder of the value the one number the
     *                        class of the value holds it to ({@link #remaindersTheClassHolds})
     */
    private record PartUnstated(RuleRef.Invariant rule, Set<RuleKey> paths,
                                boolean valuesHoldWhole, boolean runsHoldWhole,
                                boolean classHoldsWhole) {}

    /** An occurrence of a part the bounds hold nothing of, the names it is about, and whether
     *  the runs of a length or the class of the value hold it whole. */
    private record Occurrence(ClauseOccurrence at, Set<RuleKey> paths, boolean runsHoldWhole,
                              boolean classHoldsWhole) {}

    /**
     * What {@link #projection} says with {@code setAside} not counted among what stands in the way.
     *
     * <p>One reading of the rules, and the one {@link #projection} is: a part set aside is a part
     * the bounds still state nothing of, and what that leaves is a question for whoever takes it
     * from somewhere else.
     */
    private ProjectionEvidence evidenceLeaving(List<PartUnstated> setAside) {
        Gathered read = gathered();
        List<ProjectionEvidence.Cause> causes = new ArrayList<>(read.others());
        // Said once per rule and place, after every reading of the rule has been met. A clause is
        // read once per place the walk opens a value at, and what a rule left a place without is
        // one fact about the rule however many readings there were.
        Set<ProjectionEvidence.Cause> unrepresented = new LinkedHashSet<>();
        for (PartUnstated each : read.unstated()) {
            if (!setAside.contains(each)) {
                each.paths().forEach(path -> unrepresented.add(
                        new ProjectionEvidence.Cause.Unrepresented(each.rule(), path.toString())));
            }
        }
        causes.addAll(unrepresented);
        // In an order that does not move between runs. Parts are keyed by the node the tree holds,
        // which is an identity, and a map keyed on one iterates by where the addresses landed — so
        // a value with two conjuncts short of the bounds printed its two causes in whichever order
        // this run happened to give them. Sorted rather than kept in insertion order, because the
        // causes come from several producers and there is no one order they arrive in.
        causes.sort(java.util.Comparator.comparing(FieldDomains::orderOf));
        if (read.certification() instanceof souther.compiler.numeric.ProjectionCertification
                .Certified(var by) && causes.isEmpty()) {
            return new ProjectionEvidence.CertifiedExact(by, List.of());
        }
        return new ProjectionEvidence.NotCertified(causes);
    }

    /**
     * Whether the set of values at {@code place}, met with what the bounds say of its count, is
     * what the rules leave it.
     *
     * <p>Where some statement the bounds hold nothing of is one the set of values holds whole, and
     * the rest of what the rules say about the place is stated by the bounds exactly. The set holds
     * the first and the count the second, so a string that is in the set and has a count the bounds
     * leave is a string no statement refuses.
     *
     * <p>A statement the set holds is taken out of what stands in the way only where it is about the
     * place alone. What stands in the way after that is left to be shown apart from the place, as
     * it is for the bounds ({@link #projectionAt}): rules about other places that leave them some
     * value and are related to nothing here. And no number of the place may be related to a number
     * of any other, which would let what another place holds change which counts are left here.
     */
    public boolean valuesAndCountAreTheRulesAt(RuleKey place) {
        Counted counted = countAt.get(place);
        if (counted == null || !notGathered.isEmpty()) {
            return false;
        }
        // A set short because what the rules leave was not built is short of no rule, and a count
        // met with it is no more than the set was.
        if (unreadByName.getOrDefault(place, List.of()).stream()
                .anyMatch(each -> standsBesideARulesOwnAccount(each.why()))) {
            return false;
        }
        Gathered read = gathered();
        if (!(read.certification() instanceof ProjectionCertification.Certified)
                || countsRelatedToAnotherNumber().contains(counted.atom())) {
            return false;
        }
        List<PartUnstated> heldHere = read.unstated().stream()
                .filter(each -> each.valuesHoldWhole() && each.paths().equals(Set.of(place)))
                .toList();
        if (heldHere.isEmpty()) {
            return false;
        }
        ProjectionEvidence rest = evidenceLeaving(heldHere);
        return rest.isCertified() || standingApart(rest, place, asked()) != null;
    }

    /**
     * Whether the range the bounds leave the number at {@code place} and the class it is held to
     * ({@link #classAt}) are between them what the rules leave it.
     *
     * <p>Said as {@link #valuesAndCountAreTheRulesAt} says it of a string: the parts the class holds
     * whole are taken out of what stands in the way, and the rest is stated by the bounds or stands
     * apart from the place. And no rule relates the number, or a remainder of it, to another number,
     * which would let what another place holds change which members of the class are left here.
     */
    public boolean rangeAndClassAreTheRulesAt(RuleKey place) {
        FactSubject number = atomAt.get(place);
        if (number == null || readBackOf(number).isEmpty() || !notGathered.isEmpty()) {
            return false;
        }
        Gathered read = gathered();
        List<PartUnstated> heldHere = read.unstated().stream()
                .filter(each -> each.classHoldsWhole() && each.paths().equals(Set.of(place)))
                .toList();
        if (heldHere.isEmpty()
                || !(read.certification() instanceof ProjectionCertification.Certified)) {
            return false;
        }
        Set<FactSubject> remainders = remaindersTheClassHolds(number);
        Set<FactSubject> ofTheNumber = new HashSet<>();
        for (FactSubject atom : constraints.numbers().atomsSpokenOf()) {
            if (mentions(atom.identity(), number.identity())) {
                ofTheNumber.add(atom);
            }
        }
        // A value the number itself is held away from is no end of the range and is not of what the
        // class says, so it is a rule neither of them states.
        if (!apartAt(place).isEmpty()
                || !constraints.numbers().rulesWeighingAny(ofTheNumber).stream()
                        .allMatch(rule -> aRuleOfOneOf(rule, Set.of(number))
                                || aRuleOfOneOf(rule, remainders))) {
            return false;
        }
        ProjectionEvidence rest = evidenceLeaving(heldHere);
        return rest.isCertified() || standingApart(rest, place, asked()) != null;
    }

    /**
     * What a value of this declaration is chosen in with nothing beside it settled, read the first
     * time it is asked: the answer turns on the rules of this value alone, and every value offered
     * of the type asks it.
     */
    ConstructionLimits limitsOfTheValue() {
        ConstructionLimits known = ofTheValue;
        if (known == null) {
            known = composing(Map.of()).at(RuleKey.THE_VALUE);
            ofTheValue = known;
        }
        return known;
    }

    /**
     * The declarations being asked about when this is asked whether it holds a value: the one this
     * is a reading of, and none where there is none — a value no declaration stands under has no
     * declaration to be asked again.
     */
    private Set<TypeSymbol.AtModule> asked() {
        return named == null ? Set.of() : Set.of(named);
    }

    /**
     * Whether the set of values, the ends of the length at {@code place} and the runs held beside
     * the ends ({@link #runsLeftAt}) are the whole of what the rules leave the string there.
     *
     * <p>Not {@link #valuesAndCountAreTheRulesAt}, which is what makes the set read in full, and
     * nothing says of a position the set is read in full for that the ends leave a hole in it: a
     * reader of that answer holds the length as the ends and would hold the strings of the hole.
     * This is the answer for a reader that holds the runs as well, so it has the same conditions
     * with one more thing allowed to stand in the way: the lengths taken out, which are held.
     *
     * <p>The rules the set holds whole are taken out of what stands in the way, as there; and what
     * is left is nothing, or the lengths a rule takes out from between the ends of the count.
     */
    private boolean setBoundsAndRunsAreTheRulesAt(RuleKey place) {
        Counted counted = countAt.get(place);
        if (counted == null || !notGathered.isEmpty()
                || !RepresentationBounds.isTheLengthOfAString(counted.by())
                || unreadByName.getOrDefault(place, List.of()).stream()
                        .anyMatch(each -> standsBesideARulesOwnAccount(each.why()))) {
            return false;
        }
        Gathered read = gathered();
        // A rule the algebra did not prove is named by a cause beside it ({@link #gathered}), so a
        // refusal of that kind is told apart below by what the causes are.
        if (!(read.certification() instanceof ProjectionCertification.Certified
                || read.certification() instanceof ProjectionCertification.NotEveryRuleIsProven)
                || countsRelatedToAnotherNumber().contains(counted.atom())) {
            return false;
        }
        List<PartUnstated> heldHere = read.unstated().stream()
                .filter(each -> (each.valuesHoldWhole() || each.runsHoldWhole())
                        && each.paths().equals(Set.of(place)))
                .toList();
        ProjectionEvidence rest = evidenceLeaving(heldHere);
        return rest.isCertified() || onlyTheHolesTheRunsHold(rest, counted);
    }

    /**
     * Whether what stands in the way of {@code rest} is the lengths a rule takes out from between
     * the ends of the count {@code counted}, which the runs of the derived number hold
     * ({@link #runsLeftAt}) and the ends do not.
     *
     * <p>Only holes in that count: a hole in another is a rule the bounds and the set between
     * them do not state, and the runs hold none of it.
     */
    private static boolean onlyTheHolesTheRunsHold(ProjectionEvidence rest, Counted counted) {
        return rest instanceof ProjectionEvidence.NotCertified(var causes)
                && causes.stream().allMatch(each ->
                        each instanceof ProjectionEvidence.Cause.Lossy lossy
                                && lossy.unstated().equals(
                                        Set.of(ProjectionEvidence.Cause.Unstated.A_HOLE))
                                && lossy.atom().equals(counted.atom()));
    }

    /** The counts some stated constraint relates to another number, worked out the first time it
     *  is asked. */
    private Set<FactSubject> countsRelatedToAnotherNumber() {
        Set<FactSubject> known = relatedCounts;
        if (known == null) {
            Set<FactSubject> counts = new HashSet<>();
            countAt.values().forEach(counted -> counts.add(counted.atom()));
            Set<FactSubject> related = new HashSet<>();
            for (InvariantChecker.Written reading : readings) {
                for (Map<ClauseOccurrence, InvariantChecker.PartAsRead> byOccurrence
                        : reading.constrained().values()) {
                    for (InvariantChecker.PartAsRead one : byOccurrence.values()) {
                        for (NumericConstraint each : one.said().stated()) {
                            Set<FactSubject> atoms = each.atoms();
                            if (atoms.size() > 1) {
                                atoms.stream().filter(counts::contains).forEach(related::add);
                            }
                        }
                    }
                }
            }
            known = Set.copyOf(related);
            relatedCounts = known;
        }
        return known;
    }

    /** What {@link #projection} is made of, read off the readings the first time it is asked. */
    private Gathered gathered() {
        Gathered known = gathered;
        if (known == null) {
            known = gatheredFromTheReadings();
            gathered = known;
        }
        return known;
    }

    /** {@link #gathered}, read off the readings. */
    private Gathered gatheredFromTheReadings() {
        List<ProjectionEvidence.Cause> causes = new ArrayList<>();
        // A rule that never arrived first. Which rule it was is not known here and there is nothing
        // to say: what a stop leaves is a name and every name under it.
        // Spelled, since what a cause carries is read by an author rather than looked up.
        for (RuleKey stopped : unreadOfEveryValue) {
            causes.add(new ProjectionEvidence.Cause.Unavailable(stopped.toString()));
        }
        Set<FactSubject> ranged = rangedOfTheValue();
        return gatheredBeside(causes, ranged, unstatedOver(ranged));
    }

    /**
     * Every name of this value, by the atom a range of it is taken under. A rule that narrowed one
     * of these is in the bounds; a rule that narrowed only an atom standing for an arithmetic this
     * cannot carry narrowed nothing anybody reads off them.
     */
    private Set<FactSubject> rangedOfTheValue() {
        Set<FactSubject> ranged = new LinkedHashSet<>(atomAt.values());
        countAt.values().forEach(counted -> ranged.add(counted.atom()));
        return ranged;
    }

    /**
     * The parts of rules nothing {@code ranged} holds a range of was narrowed by: what a reading
     * that holds those atoms and nothing else holds nothing of, by the names each part is about.
     *
     * <p>Asked of every rule the reading was handed, and not of the questions the rules raise. A
     * pattern raises none — which values may stand somewhere and where a line falls are not what
     * it is about — and it is still a way the value can be refused at an edge of the number beside
     * it.
     */
    private List<PartUnstated> unstatedOver(Set<FactSubject> ranged) {
        List<PartUnstated> unstated = new ArrayList<>();
        Set<FactSubject> ofAClass = new HashSet<>();
        readBackOfEachPlace.keySet().forEach(place ->
                ofAClass.addAll(remaindersTheClassHolds(place)));
        readings.forEach(reading -> {
            RuleRef.Invariant rule = reading.from();
            // What this reading left unrepresented, told to the statement each is a statement of
            // once the part has been walked.
            List<Occurrence> pending = new ArrayList<>();
            // Where in the clause this reading recorded a shape, which is what a conjunction below
            // asks about its two halves.
            Set<ClauseOccurrence> recorded = new LinkedHashSet<>();
            reading.constrained().values().forEach(byOccurrence ->
                    byOccurrence.values().forEach(one -> recorded.add(one.of().at())));
            // A part at a time, and any one of them is enough. A conjunct the bounds hold nothing of
            // leaves the range wider than the rule however well the conjunct written beside it went,
            // and a set unioned over the whole clause answers for the failing half with the other
            // one — which is the same shape as reading a clause's evidence for one of its parts.
            reading.constrained().values().forEach(byOccurrence ->
                    byOccurrence.values().forEach(one -> {
                Set<RuleKey> told = new LinkedHashSet<>();
                ClauseExpr shape = one.of();
                InvariantChecker.PartRead read = one.said();
                // A conjunction says what its conjuncts say, and they are here beside it. Asked of
                // the conjunction as well, a rule whose halves are each held in a language of their
                // own — a date bounded at both ends, read by the comparison rather than by the
                // interval algebra — answers for neither half and fails on the node above them.
                //
                // Which shapes are conjunctions is read off the shape and never off the operator
                // it was written with: what a connective composes is settled where a clause is read
                // out of the tree ({@link ClauseExpr}), and a denial written above one turns the
                // conjunction its author wrote into a choice between the denials of its halves.
                if (shape instanceof ClauseExpr.Joined it && it.how() == ConditionJoin.BOTH
                        && it.positive()
                        && recorded.contains(it.left().at())
                        && recorded.contains(it.right().at())) {
                    return;
                }
                if (read.narrowable().stream().anyMatch(ranged::contains)) {
                    return;
                }
                // Or the end this part placed, which is the same part in the bounds said by the
                // other reading of it: an ordered value that is not a number takes its range from
                // the comparison rather than from the interval algebra, and counting only the
                // algebra calls a bounded `Date` a rule the bounds do not hold — and takes every
                // boundary beside it down with it.
                // The place in this reading, which is what an end was filed under. A coordinate on
                // its own would answer here with an end another reading of the same rule placed at
                // the same conjunct — a rule held at two of a value's fields is read twice, and
                // what each reading placed is about the field it was read at.
                InvariantChecker.ReadingPlace stands =
                        new InvariantChecker.ReadingPlace(reading.opened(), shape.at());
                if (directs.stream().anyMatch(d -> d.stands().equals(stands))) {
                    return;
                }
                // What this part is about, and not what the rule is. A conjunction is one rule the
                // author wrote and what it raises is what its conjuncts raise together, so a reader
                // reaching for the rule's questions here would name the places of the conjunct
                // written beside this one — the half the bounds do hold — among the ones they do
                // not.
                Required required = raisedByPart.get(stands);
                if (required != null) {
                    required.obligations().forEach(owed -> {
                        switch (owed) {
                            case Owed.AdmittedValues it -> told.add(it.path());
                            case Owed.Boundary it -> told.add(it.on().position());
                        }
                    });
                }
                // A part that raised no question is about the value it is written on, which is the
                // name of no steps.
                if (required == null || required.obligations().isEmpty()) {
                    told.add(RuleKey.THE_VALUE);
                }
                // A choice between bounds on the length of one string is still a part the bounds
                // hold nothing of: they hold the ends of each alternative, and the lengths the
                // choice takes out from between them are held beside them as runs.
                pending.add(new Occurrence(shape.at(), told,
                        isAChoiceTheNumbersTookInWhole(reading, shape),
                        read.narrowable().stream().anyMatch(ofAClass::contains)));
            }));
            if (pending.isEmpty()) {
                return;
            }
            // Which statement each is a statement of, and so whether the set of values holds it:
            // asked of the statement and not of the authored part holding it, which a helper's body
            // makes more than one.
            Map<ClauseOccurrence, InvariantStatementId> statements =
                    InvariantChecker.statementsOf(reading);
            for (Occurrence each : pending) {
                InvariantStatementId statement = statements.get(each.at());
                unstated.add(new PartUnstated(rule, each.paths(),
                        statement != null && took.valuesHoldWhole(statement),
                        each.runsHoldWhole(), each.classHoldsWhole()));
            }
        });
        return unstated;
    }

    /**
     * {@link #gathered}, with {@code causes} already found and the parts {@code unstated} the
     * bounds over {@code ranged} hold nothing of: what the algebra was given and does not hold, and
     * what it made of the ranges it derived.
     */
    private Gathered gatheredBeside(List<ProjectionEvidence.Cause> causes, Set<FactSubject> ranged,
                                    List<PartUnstated> unstated) {
        // And what the algebra was given and what it projects does not hold.
        //
        // Asked of what was derived and of nothing else. Asking the whole state whether it holds a
        // rule is asking the rule to stand on itself — every rule that went unstated comes back
        // proven — so what is asked is whether the box and the relations its closure holds between
        // its subjects state it, which is less than the rules and more than the ranges by
        // themselves.
        //
        // And asked of the rules after everything has been worked out, rather than read back from
        // marks left as each rule arrived. A mark left at that moment is a history: a rule that
        // narrowed nothing when it was read left one behind after a later rule made it bite, so a
        // range that had become the whole of what the rules say still carried a note that it was
        // not. What could not be stated is a property of the rule and of what the rules were found
        // to leave, and it is worked out from those.
        Set<ProjectionEvidence.Cause.Lossy> lossy = new LinkedHashSet<>();
        readings.forEach(reading -> reading.constrained().values().forEach(byOccurrence ->
                byOccurrence.values().forEach(one -> {
            RuleRef.Invariant rule = reading.from();
            for (NumericConstraint each : one.said().stated()) {
                if (!constraints.numbers()
                        .provenByTheBoxAndItsDifferences(each.form(), each.rel())) {
                    for (FactSubject atom : each.atoms()) {
                        lossy.add(new ProjectionEvidence.Cause.Lossy(rule, atom,
                                Set.of(each.rel() == Rel.NE
                                        ? ProjectionEvidence.Cause.Unstated.A_HOLE
                                        : ProjectionEvidence.Cause.Unstated.A_RELATION)));
                    }
                    continue;
                }
                // Proved, and still not stated where it is proved of an atom standing for an
                // arithmetic over the places: the box holds that atom as the hull of what the
                // arithmetic comes to, free of the places it is made of, and a place tied to it
                // takes the arithmetic's values and not the hull's. A product of a quantity of one
                // or two and a price up to ten is never eleven, though the hull holds it.
                if (each.atoms().stream().anyMatch(ComputedNumbers::standsForArithmetic)) {
                    each.atoms().stream().filter(ranged::contains).forEach(atom ->
                            lossy.add(new ProjectionEvidence.Cause.Lossy(rule, atom,
                                    Set.of(ProjectionEvidence.Cause.Unstated.A_RELATION))));
                }
            }
        })));
        // And what a run needs of the numbers to work each rule out, which the bounds are the rule
        // over the whole numbers and so say nothing of. Asked of the same state as above: what is
        // needed and is not held is a relation the range cannot carry, and what could not be
        // said is a cause of its own. Nor is it carried where it is held of a number that is no
        // place's own and only by what is needed: the range of that number is no range of the
        // place it is made of, which holds values that leave it outside.
        Set<ProjectionEvidence.Cause> unsaid = new LinkedHashSet<>();
        readings.forEach(reading -> reading.workedOut().forEach((part, needs) -> {
            for (NumericConstraint each : needs.asked()) {
                if (constraints.numbers()
                        .provenByTheBoxAndItsDifferences(each.form(), each.rel())
                        && (ranged.containsAll(each.atoms()) || asStated.numbers()
                                .provenByTheBoxAndItsDifferences(each.form(), each.rel()))) {
                    continue;
                }
                for (FactSubject atom : each.atoms()) {
                    lossy.add(new ProjectionEvidence.Cause.Lossy(part.rule(), atom,
                            Set.of(each.rel() == Rel.NE
                                    ? ProjectionEvidence.Cause.Unstated.A_HOLE
                                    : ProjectionEvidence.Cause.Unstated.A_RELATION)));
                }
            }
            if (!needs.read()) {
                unsaid.add(new ProjectionEvidence.Cause.OperatorsNotShownToAnswer(
                        part.rule()));
            }
        }));
        causes.addAll(lossy);
        causes.addAll(unsaid);
        // And whether the ends handed over are the ends the rules drew. Asked of every subject the
        // algebra speaks of, because this is not about any one rule: the reasoning reached the edge
        // exactly and the writing could not carry it.
        constraints.numbers().atomsSpokenOf().stream()
                .filter(atom -> !constraints.numbers().endsAreWrittenExactly(atom))
                .forEach(atom -> causes.add(new ProjectionEvidence.Cause.Rounded(atom)));
        // And what the algebra made of the ranges it derived. Asked of it rather than worked out
        // here, refusals included: the derivation is there and so is the theorem an answer rests on,
        // and a reason recovered on this side of the boundary from what was left over names the
        // wrong one wherever two things are in the way at once.
        souther.compiler.numeric.ProjectionCertification certification =
                constraints.numbers().projectionCertification();
        switch (certification) {
            case souther.compiler.numeric.ProjectionCertification.Certified _ -> { }
            case souther.compiler.numeric.ProjectionCertification.NothingIsLeft _ ->
                    causes.add(new ProjectionEvidence.Cause.NothingIsLeft());
            case souther.compiler.numeric.ProjectionCertification.PositionsSpacedDifferently _ ->
                    causes.add(new ProjectionEvidence.Cause.PositionsSpacedDifferently());
            case souther.compiler.numeric.ProjectionCertification.ArithmeticLeftTheClosureIncomplete _ ->
                    causes.add(new ProjectionEvidence.Cause.ArithmeticCouldNotHoldANumber());
            // Which rule it was is this side's to say, and it is already said: the algebra holds the
            // rules as it read them, and the name an author would recognise is on the reading that
            // handed them over. Asserted rather than defended against, because the two walk
            // different lists — the algebra's own rules, and the constraints each reading handed
            // over — and a list that has drifted shows up nowhere else.
            case souther.compiler.numeric.ProjectionCertification.NotEveryRuleIsProven _ -> {
                assertSomethingWentUnstated(lossy);
                if (lossy.isEmpty()) {
                    causes.add(new ProjectionEvidence.Cause.ARuleTheReadingCannotName());
                }
            }
        }
        return new Gathered(causes, certification, unstated);
    }

}
