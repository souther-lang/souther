package souther.compiler.partition;

import souther.compiler.check.ChosenIn;
import souther.compiler.check.ClauseRead;
import souther.compiler.check.DeclarationReadings;
import souther.compiler.check.EntryHeld;
import souther.compiler.check.FieldDomains;
import souther.compiler.check.PlacesTheRulesRead;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Symbols;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.NameReach;
import souther.compiler.inputs.Quantities;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.RuleRoots;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.Proposition;
import souther.compiler.numeric.Today;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One behavior's input as it was read, and where the model divides it.
 *
 * <p><b>One reading, and the geometry measured against it.</b> The walk a row's values are written
 * by and the orders its numbers are measured on both follow from one reading of one behavior's
 * declarations; where the values are divided does not — a body draws lines the declarations say
 * nothing about — so the classes come from a measurement made against that reading rather than from
 * the reading itself. Handed over as separate values, a caller could give a search the walk of one
 * reading and the orders of another, or classes measured against a third: two behaviors taking a
 * parameter spelled the same way is all it takes, and then a row is composed on one measurement's
 * orders and read back by another's walk. There is one value here, so there is nothing to put
 * together wrongly — and one place makes it, from one {@code (module, behavior)}.
 *
 * <p><b>What a reader gets is a projection of this and never its parts.</b> Placing a row's values
 * takes the walk and some of the classes, and looking for a row at a line takes the walk and that
 * line: both are the walk beside something measured, which is exactly the pairing above. So a
 * reader asks here for {@link MeasuredAxes} or a {@link BorderReading}, and neither can be made
 * anywhere else — what a projection holds is this measurement's own geometry rather than geometry
 * that agreed with it. Which is not the same thing: whether a value is this measurement's is
 * whether this measurement has it, and comparing its attributes instead is a derivation of that
 * with one more attribute to it every time somebody finds a way past.
 *
 * <p><b>The reading itself does not come through.</b> What is offered is the two questions a search
 * asks — where a value is written, and what a number there is measured on — and not a way of asking
 * the reading anything else. A construction plan's coordinate is spelled with the same
 * {@link TermPath} as a position of the input, so a search that could reach the reading could look
 * one up in it and be told that a place it is building at is not a position of anything.
 */
public final class MeasuredInput {

    private final String behavior;
    private final BehaviorInputs written;
    private final Quantities quantities;
    private final Partitions.Partitioning divided;
    /**
     * Where the declarations this input reaches get what the walk that read it already made of
     * them.
     *
     * <p>Kept because choosing a value reads those declarations again. A probe fixes a coordinate
     * and reads what is left beside it, which is a reading of its own every time; what the
     * declarations' string rules come to is not, and is what the walk has already worked out.
     *
     * <p>No part of what makes two of these one. It is a capability: two built from one store
     * answer alike and compare unlike, so a comparison that took it in would say a reading taken
     * again was another reading.
     */
    private final DeclarationReadings machines;
    /**
     * Where the walk that read this input saw a name of one value stand at a position of another.
     *
     * <p>Held because composing a value has to tell a position this reading was left short of from
     * a path it answers for no position at: a name every case of a sum spreads is written above the
     * values answering it, and a rule may be written at that name. What says which of the two a
     * path is is where the walk saw the name stand, and that is an observation of the reading
     * rather than something a later reader could work out from how the path is spelled.
     *
     * <p>This projection of the reading and not the reading. A search that could reach the reading
     * could look a construction plan's coordinate up in it, which is the thing this class keeps
     * impossible.
     */
    private final NameReach reach;
    /**
     * Whose rules reach each position a value is composed at.
     *
     * <p>Held because a value composed under a case, or inside a container, is held to the rules of
     * the case or the element as much as to the parameter's, and which of them reach a position is
     * what the reading settled when it opened them. Worked out again from the value being built, it
     * would be a second answer that agrees only while every value built is the parameter's own
     * record.
     *
     * <p>Part of what makes two of these one: two readings whose rules reach a position differently
     * compose differently there.
     */
    private final RuleRoots ruleRoots;
    /**
     * The day the reading was made on, which every value chosen for a row is chosen near.
     *
     * <p>Part of what makes two of these one: two readings made on different days offer different
     * values.
     */
    private final Today today;
    /**
     * What has been offered at a position, by its type and what the rules leave it.
     *
     * <p>Kept because every point a search looks for a row at composes the row again, and each
     * position it does not fix is offered the same values at every one of them: what stands for a
     * type within a range is the reading's answer and nothing a point brings. So the answer is the
     * input's, worked out once for it.
     *
     * <p>No part of what makes two of these one, for the reason {@link #machines} is not: it is
     * derived from what is compared and from the reading, and two of these that compare equal would
     * fill it alike.
     *
     * <p>The whole answer, with what building it met: a search reading the values from here and
     * why they are short from a second build would hold two answers that agree only while the
     * builds do.
     */
    private final Map<Offered, Proposals> offered = new ConcurrentHashMap<>();
    /** What has been offered with a position displaced as well
     *  ({@link #displacedRepresentativesOf}), kept as {@link #offered} is. */
    private final Map<Offered, Proposals> displaced = new ConcurrentHashMap<>();
    /**
     * Which values' rules name each position, as {@link #ruleRoots} answers it.
     *
     * <p>Kept because every value composed for every point asks it of the same positions, and the
     * answer is the reading's and nothing a point brings. No part of what makes two of these one,
     * for the reason {@link #offered} is not.
     */
    private final Map<TermPath, List<RuleRoots.Naming>> named = new ConcurrentHashMap<>();
    /**
     * What the rules of every value written at each position keep apart there, with nothing
     * settled.
     *
     * <p>Kept because every edge composed at a container asks it of the same position, and with
     * nothing settled the answer is the reading's and nothing an edge brings. No part of what
     * makes two of these one, for the reason {@link #offered} is not.
     */
    private final Map<TermPath, List<List<String>>> keptApart = new ConcurrentHashMap<>();
    /**
     * The relations of the statements put to the rows of this input ({@link #putToRows}).
     *
     * <p>Kept because every reading of every line where a part of a statement decides puts that
     * part to rows again: the statements are many, one for each place a line decides, and the
     * relations in them are the comparisons of the model, each met again in every statement of the
     * lines it decides. What one comes to put to rows is the relation's and this reading's
     * quantities', and nothing a line brings. No part of what makes two of these one, for the
     * reason {@link #offered} is not.
     */
    private final Map<AStatementAtARow.RelationRead, AStatementAtARow.OneRelation> relations =
            new ConcurrentHashMap<>();
    /**
     * What the rules of the values standing in this input need its containers to hold
     * ({@link #membersTheRulesNeed}).
     *
     * <p>Worked out with the input because every way composed for every point asks it, and it is
     * the reading's and nothing a way brings. No part of what makes two of these one: it is
     * derived from {@link #ruleRoots} and the rules read.
     */
    private final ContentsAsked membersNeeded;
    /**
     * The clauses of the values standing in the elements of this input's containers
     * ({@link ElementRules#byPlace}).
     *
     * <p>Worked out with the input because every choice of elements asks it, and it is the
     * reading's and nothing a choice brings. No part of what makes two of these one: it is derived
     * from {@link #ruleRoots} and the rules read.
     */
    private final Map<TermPath, List<AStatementAtARow>> clausesInside;

    /** A position as what it is offered turns on: the values one is chosen out of and how much it
     *  holds — and not which values the rules admit, which nothing offered here reads. */
    private record Offered(Type type, ChosenIn chosen, FieldDomains.Held held) {

        Offered(Type type, FieldDomains.ConstructionLimits limits) {
            this(type, limits.chosen(), limits.held());
        }
    }

    private MeasuredInput(String behavior, BehaviorInputs written, Quantities quantities,
                          Partitions.Partitioning divided, DeclarationReadings machines,
                          NameReach reach, RuleRoots ruleRoots, Today today,
                          Map<TermPath, List<AStatementAtARow>> clausesInside) {
        this.clausesInside = clausesInside;
        this.machines = machines;
        this.today = today;
        this.behavior = behavior;
        this.written = written;
        this.quantities = quantities;
        this.divided = divided;
        this.reach = reach;
        this.ruleRoots = ruleRoots;
        this.membersNeeded = membersNeeded(ruleRoots, written.rules());
    }

    /**
     * The input {@code read} was made of, divided by {@code divided}.
     *
     * <p>The one way to make one. What a row is written by and what its numbers are measured on are
     * both taken from the reading rather than from the caller, and the measurement is held to it: a
     * measure of a number the reading cannot answer for is a measure of another behavior's input,
     * whatever it is named after.
     *
     * <p><b>The whole measurement and not a list of axes.</b> What a reader wants of it is several
     * projections — every measure, the ones that divide their number into classes, the ones a
     * search can derive a value at — and a caller handed one list works the others out beside this
     * one. The lines are here for the same reason: a border is measured against this reading like
     * an axis is, and taking one from a partitioning beside this would be the pairing this type
     * exists to remove.
     *
     * @param behavior what the rows are written for, which every axis agrees with
     */
    public static MeasuredInput of(String behavior, InputReading read,
                                   Partitions.Partitioning divided) {
        if (behavior == null || behavior.isEmpty()) {
            throw new IllegalArgumentException("a row is written for a behavior with a name");
        }
        for (Axis axis : divided.axes()) {
            // An axis of another behavior, which is a subject assembled from two measurements. The
            // name would then be one of two answers rather than the subject's, and whichever
            // sentence read it would be right about one of them.
            if (!axis.id().behavior().equals(behavior)) {
                throw new IllegalArgumentException(
                        "an axis of " + axis.id().behavior() + " in the subject of " + behavior
                                + ": " + axis.id());
            }
            // And a measure of a number this reading takes nothing of, which is what an axis
            // derived at another reading of a behavior spelled the same way comes to. The reading
            // refuses such a term, so asking it is the check.
            read.quantities().ordersOf(axis.term());
        }
        return new MeasuredInput(behavior, BehaviorInputs.of(read), read.quantities(), divided,
                read.domain().machines(), read.domain().reach(), read.domain().ruleRoots(),
                read.domain().today(), ElementRules.clausesInside(behavior, read));
    }

    /**
     * Two of these are one where they were read and divided alike.
     *
     * <p>Written out because this is held in an answer, and what an answer holds is compared by
     * whatever decides that a compile changed nothing. The reading itself compares as the capability
     * it is — one per behavior per compile — so what this says is what the record it replaced said.
     *
     * <p>Where a name stands is one of these and not a capability. It decides what a search
     * composes a value from, so two of these that answer unlike are not one measurement, whatever
     * the lists beside it say.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof MeasuredInput that
                && behavior.equals(that.behavior)
                && written.equals(that.written)
                && quantities.equals(that.quantities)
                && divided.equals(that.divided)
                && reach.equals(that.reach)
                && ruleRoots.equals(that.ruleRoots)
                && today.equals(that.today);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(behavior, written, quantities, divided, reach, ruleRoots,
                today);
    }

    @Override
    public String toString() {
        return "MeasuredInput[" + behavior + " over " + divided.axes().size() + " axes]";
    }

    /** What the rows are written for. */
    public String behavior() {
        return behavior;
    }

    /**
     * The walk into what a row writes: what the inputs are called, what they are, and what those
     * names denote.
     *
     * <p>For composing a value and for neither of the two questions below. Reading a value back is
     * done through a projection of this measurement ({@link MeasuredAxes}, {@link BorderReading}),
     * because a walk is only ever right beside geometry measured against the same reading. What a
     * number at a position is measured on is the reading's ({@link #quantities()}), and where the
     * model divides one is the measure's.
     */
    public BehaviorInputs inputs() {
        return written;
    }

    /** Where a reader of the declarations this input reaches borrows what the walk that read it
     *  already made of them. */
    public DeclarationReadings machines() {
        return machines;
    }

    /** What the rules reaching this input leave its numbers. */
    public Quantities quantities() {
        return quantities;
    }

    /**
     * {@code stated}, ready to be asked of the rows of this input ({@link AStatementAtARow#of}),
     * with each of its relations read once for this input however many statements hold it.
     */
    AStatementAtARow putToRows(Proposition stated, String behavior) {
        return AStatementAtARow.readBy(stated, behavior, quantities, relations);
    }

    /**
     * {@code stated}, a case a line decides in, asked of the rows of this input at some element of
     * a list of every whole number between two it weighs ({@link ACaseAskedAtSomeElement}) — or
     * nothing where it weighs none.
     */
    Optional<ACaseAskedAtSomeElement> putToRowsAtSomeElement(Proposition stated,
                                                             String behavior) {
        return ACaseAskedAtSomeElement.of(stated, behavior, quantities, relations);
    }

    /**
     * Where the walk that read this input saw a name of one value stand at a position of another.
     *
     * <p>For a reader deciding where a row writes to move a number. A number is read where the
     * rules name it and the value answering it is written where a row puts one, and the two part at
     * a name every case of a sum spreads — so a reader that has to write asks this rather than
     * taking the place a term names for the place a value goes.
     *
     * <p>This projection of the reading and not a way to ask the reading anything else, which is
     * what the whole of this class is about.
     */
    NameReach reach() {
        return reach;
    }

    /**
     * Every value whose rules name {@code path}, as the reading opened them
     * ({@link RuleRoots#naming}).
     */
    List<RuleRoots.Naming> rulesNaming(TermPath path) {
        return named.computeIfAbsent(path, ruleRoots::naming);
    }

    /**
     * Which containers of this input the rules of the values standing in it need to hold a member
     * of the same value, as a way's demands are said ({@link ContentsAsked.Asked}): every value
     * whose rules reach a position ({@link RuleRoots}), each member a clause of it cannot be true
     * without ({@link PlacesTheRulesRead#membersNeeded}), at the places where the value stands.
     *
     * <p>A value standing in the elements of one container is asked of every element, and the
     * demand is the plan's to meet in each element it writes. One inside two containers or more is
     * asked of none here: what is asked inside an element names no container further in.
     *
     * <p>And the positions it holds apart: two keys of one container that the rules ask different
     * numbers of the value of can not be one key, since a map holds one value under a key.
     */
    ContentsAsked membersTheRulesNeed() {
        return membersNeeded;
    }

    private static ContentsAsked membersNeeded(RuleRoots ruleRoots, RuleReadingSource source) {
        List<ContentsAsked.Asked> out = new ArrayList<>();
        for (InputDomain.RuleRoot root : ruleRoots.roots()) {
            List<TermPath> holding = root.at().containersHoldingIt();
            if (holding.size() > 1) {
                continue;
            }
            Optional<ContentsAsked.Around> around = holding.isEmpty() ? Optional.empty()
                    : Optional.of(ContentsAsked.Around.over(holding.getFirst(), false));
            for (ClauseRead read : PlacesTheRulesRead.membersNeeded(root.type(), source)) {
                ClauseRead.Member member = read.member().orElseThrow();
                out.add(new ContentsAsked.Asked(root.at().then(read.at().steps()),
                        member.lookedFor().placedAs(key -> root.at().then(key.steps())),
                        true, member.asAKey(), member.valueIn(), around));
            }
        }
        List<RowDemand.OneValueAtBoth> apart = new ArrayList<>();
        for (int i = 0; i < out.size(); i++) {
            for (int j = i + 1; j < out.size(); j++) {
                ContentsAsked.Asked one = out.get(i);
                ContentsAsked.Asked other = out.get(j);
                if (one.container().equals(other.container()) && one.around().equals(other.around())
                        && one.valueIn().isPresent() && other.valueIn().isPresent()
                        && EntryHeld.leaveNoNumberInCommon(one.valueIn().get(),
                                other.valueIn().get())) {
                    RowDemand.OneValueAtBoth pair =
                            RowDemand.OneValueAtBoth.of(one.valueAt().orElseThrow(),
                                    other.valueAt().orElseThrow(), false);
                    if (pair != null) {
                        apart.add(pair);
                    }
                }
            }
        }
        return new ContentsAsked(out, apart, List.of());
    }

    /**
     * What the rules of every value written at {@code path} keep apart there, with nothing a row
     * fixes read in ({@link ConstructionRules#heldAt}, {@link ElementsKeptApart#heldBy}).
     */
    List<List<String>> keptApartAt(TermPath path) {
        return keptApart.computeIfAbsent(path, at ->
                ElementsKeptApart.heldBy(ConstructionRules.of(this, Map.of()).heldAt(at)));
    }

    /** What the elements of the container written at {@code path} are held to: what is kept apart
     *  there ({@link #keptApartAt}), and the clauses of the values standing in them. */
    ElementRules rulesOfTheElementsAt(TermPath path) {
        return new ElementRules(keptApartAt(path), clausesInside);
    }

    /**
     * Where the model divides its positions, whole.
     *
     * <p>For a reader whose question is about the measurement rather than about a row: which
     * positions came back with nothing to divide them by, which rules drew no line, how far the
     * enumeration got. Placing a row's values is not one of those questions and goes through the
     * projections below, which carry the walk the values are found by.
     */
    public Partitions.Partitioning partitioning() {
        return divided;
    }

    /**
     * What was measured at each of its positions, in the order the reading found them.
     *
     * <p>The shape the measurement has. A number is measured at a location and a location may be
     * measured at several, so which location a measure is of is where the measure sits — a reader
     * that needs both walks this rather than putting them back together from how a path is
     * spelled. The two projections below are this flattened.
     */
    public List<MeasuredPosition> measurements() {
        List<MeasuredPosition> out = new ArrayList<>(divided.measurements().size());
        for (PositionMeasurements at : divided.measurements()) {
            out.add(new MeasuredPosition(this, at));
        }
        return List.copyOf(out);
    }

    /**
     * What a search composing a value at one of its positions is given beside the region: the sets
     * the declarations leave those positions, where a name of one value stands in another, and what
     * looking in one may cost.
     *
     * <p>Off this measurement and not worked out again by whoever searches. The sets are the
     * reading's answer about the model, and the region a search runs inside is arithmetic — a caller
     * that had only the second would compose a value the first refuses, with nothing on the way back
     * able to tell it so.
     *
     * <p>Built when asked rather than held here. What it holds is a set per position and an allowance
     * to spend, and an allowance is a capability — kept as a field it would be part of an answer that
     * is compared, which is the arrangement {@link #machines} is under and the reason a walk that
     * reads answers for settled equality would have one more place to explain. So a caller that asks
     * at every point of a border walks the positions at every point, and one that wants it once holds
     * it once.
     */
    public WitnessSearch witnessSearch() {
        return Partitions.witnessSearch(divided.measurements(), reach, today);
    }

    /**
     * The values that stand for {@code type} at a position the rules leave {@code limits} —
     * {@link Partitions#representativesHolding}, read once for this input.
     *
     * <p>Looked up and then filled rather than filled where it is missing: what is offered for one
     * type reads the types inside it, and a map filled while it is being filled is not one a
     * reading may count on.
     */
    Proposals representativesHolding(Type type, FieldDomains.ConstructionLimits limits) {
        return keptIn(offered, new Offered(type, limits),
                () -> Partitions.representativesHolding(type, ruleReading(), limits));
    }

    /**
     * The same position's values with the one its rules leave next to the first beside them —
     * {@link Partitions#displacedRepresentativesOf}, read once for this input. For a position the
     * rules leave some value.
     */
    Proposals displacedRepresentativesOf(Type type, FieldDomains.ConstructionLimits limits) {
        return keptIn(displaced, new Offered(type, limits),
                () -> Partitions.displacedRepresentativesOf(type, ruleReading(), limits));
    }

    private static Proposals keptIn(Map<Offered, Proposals> kept, Offered at,
                                    Supplier<Proposals> making) {
        Proposals already = kept.get(at);
        if (already != null) {
            return already;
        }
        Proposals made = making.get();
        Proposals raced = kept.putIfAbsent(at, made);
        return raced != null ? raced : made;
    }

    /** Every measure of its positions, in the order the rules name the numbers. */
    public MeasuredAxes axes() {
        return new MeasuredAxes(this, divided.axes());
    }

    /**
     * The measures that divide their number into classes, which is what a partition is counted
     * over.
     *
     * <p>A measure may be a boundary and no partition, and such a number has no class for a value
     * to fall in. Asked here rather than filtered by whoever wants them, so that what a partition
     * is over is one answer.
     */
    public MeasuredAxes partitionAxes() {
        return new MeasuredAxes(this, divided.partitionAxes());
    }

    /**
     * This measurement's reading of the line it read where {@code asked} is.
     *
     * <p>Where a border becomes something a row can be looked for at. Which lines there are was
     * settled when this input was measured, so what makes one this measurement's is that this
     * measurement drew it — not that its behavior, its numbers, the position it is on and the
     * orders it is measured on each agree with this one. Those are the attributes of a value that
     * already has an identity, and comparing them one at a time is a derivation with no end: every
     * one that goes unchecked is a line read against a measurement that never drew it.
     *
     * <p><b>The line this measurement holds comes back, and not the one handed in.</b> What a
     * reader of a line goes on to ask — what it demands of a row, where the run below it stops — is
     * answered off the value it holds, so a caller's copy would be read instead of the reading's
     * own. Told apart by {@link Border#sameReadingAs}: the same border met in the same place owing
     * the same things is this line, whatever was written beside it where the caller got it.
     *
     * <p><b>A quantity a transformation produced comes back through here.</b> Moving a quantity to
     * another number ({@link LinearQuantity#movedTo}) is done on the quantity alone and carries
     * nothing of where it was measured, so what comes out is geometry again rather than a reading
     * of it — and a line this measurement never drew is not one it can read a row at.
     */
    public BorderReading at(Border asked) {
        return readingOf(asked, divided.held(asked));
    }

    /**
     * This measurement's lines for a caller that reads many of them ({@link #at} of each): asked
     * one at a time, every line drawn is met for each line asked
     * ({@link Partitions.Partitioning#lines}).
     */
    public Lines lines() {
        Partitions.HeldLines held = divided.lines();
        return asked -> readingOf(asked, held.held(asked));
    }

    /** The lines of one measurement, each read where it is ({@link #lines}). */
    @FunctionalInterface
    public interface Lines {

        /** This measurement's reading of the line it read where {@code asked} is ({@link #at}). */
        BorderReading at(Border asked);
    }

    private BorderReading readingOf(Border asked, Border held) {
        if (held == null) {
            throw new IllegalArgumentException("the measurement of " + behavior
                    + " read no line where this one is: " + asked.cut());
        }
        return new BorderReading(this, held);
    }

    /**
     * The same three facts a row is read by, which is the point of holding one value.
     *
     * <p>Written out here as well, a row would be generated from one reading of what the behavior
     * takes and read back by another — and how a position is written is exactly what the two came
     * to disagree about.
     */
    public List<String> parameters() {
        return written.parameters();
    }

    public List<Type> types() {
        return written.types();
    }

    public Symbols symbols() {
        return written.symbols();
    }

    /** The scope and the clause representation this was read with, for whatever reads a
     *  declaration's rules again under it. */
    public RuleReadingSource rules() {
        return written.rules();
    }

    /**
     * The world a reader of this input's declarations reads in, whole.
     *
     * <p>Where the rules come from, what a reading may spend, and what the walk that read this
     * input already made of the declarations it met. Handed over together because a reader given
     * two of the three and left to find the last reads the same declarations again, once per
     * position that arrives at one.
     */
    public RuleReadingContext ruleReading() {
        return RuleReadingContext.of(rules(), written.policy(), machines, today);
    }

    /**
     * Whether the model divides this position into a class spelled this way.
     *
     * <p>The one place the question is answered, and asked of the whole measurement rather than of
     * a projection of it. What a projection holds is what some reader is looking at; whether the
     * model divides a position is what the model says, and answered from a projection the two
     * would come back as one {@code false}.
     */
    public boolean divides(ClassOfAPosition owed) {
        for (Axis axis : divided.axes()) {
            if (!axis.id().equals(owed.at())) {
                continue;
            }
            for (PartitionClass cls : axis.classes()) {
                if (cls.id().equals(owed.classId())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * One location of a measured input, and what the model divides it by.
     *
     * <p>What a reader answering about a location holds: the account of what its reading came to,
     * and the measures made there, each of them already beside the input they were measured at. A
     * reader walking these never has a measure in one hand and a location in the other.
     */
    public static final class MeasuredPosition {

        private final MeasuredInput subject;
        private final PositionMeasurements measured;

        private MeasuredPosition(MeasuredInput subject, PositionMeasurements measured) {
            this.subject = subject;
            this.measured = measured;
        }

        /** What this location's reading came to. */
        public PositionAccount position() {
            return measured.position();
        }

        /** The measures here that divide their number into classes. */
        public MeasuredAxes partitionAxes() {
            return new MeasuredAxes(subject, measured.partitionAxes());
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof MeasuredPosition that
                    && subject.equals(that.subject)
                    && measured.equals(that.measured);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(subject, measured);
        }

        @Override
        public String toString() {
            return "MeasuredPosition[" + measured.position().path() + "]";
        }
    }

    /**
     * Some of one measurement's axes, in an order, with the input they were measured at.
     *
     * <p>What a reader placing values actually holds. Every question about where a row sits takes
     * the walk and the classes together, and this is the two as one value — so a reader cannot be
     * handed classes from one measurement beside a walk from another.
     *
     * <p><b>Made only from a measurement, and narrowed only by what it already holds.</b> The ways
     * to make one are {@link MeasuredInput#axes()}, {@link MeasuredInput#partitionAxes()} and the
     * two below, all of which select from this measurement's own axes. There is no way to name an
     * axis from outside and have it admitted, so a foreign axis has no road in and nothing has to
     * check for one.
     *
     * <p><b>An order and not a set.</b> A search fixes its positions in an order and names a place
     * in the assignment by the index, so two of these over the same axes in different orders are
     * two different readings of the same row.
     */
    public static final class MeasuredAxes {

        private final MeasuredInput subject;
        private final List<Axis> axes;

        /** What a row requires for each axis's position to exist, and for it to stand at each of
         *  the axis's classes: the first of each row is the position's, then one per class.
         *  Filled as it is first asked. A search asks it of the same few classes for every row it
         *  writes, and the answer is read off the axis alone. Two threads asking at once each
         *  build the same value, and a value whose fields are all final is seen whole by whichever
         *  reads it. */
        private final Requirements[][] required;

        private MeasuredAxes(MeasuredInput subject, List<Axis> axes) {
            this.subject = subject;
            this.axes = List.copyOf(axes);
            this.required = new Requirements[this.axes.size()][];
            for (int at = 0; at < required.length; at++) {
                required[at] = new Requirements[1 + this.axes.get(at).classes().size()];
            }
        }

        /** What a row has to be for the {@code axis}th position to exist in it
         *  ({@link Axis#requirements}). */
        public Requirements requirements(int axis) {
            Requirements known = required[axis][0];
            if (known == null) {
                known = axes.get(axis).requirements();
                required[axis][0] = known;
            }
            return known;
        }

        /** What a row standing the {@code axis}th position at its class {@code cls} requires
         *  ({@link Axis#requiring}). */
        public Requirements requiring(int axis, int cls) {
            Requirements known = required[axis][1 + cls];
            if (known == null) {
                Axis at = axes.get(axis);
                known = at.requiring(at.classes().get(cls));
                required[axis][1 + cls] = known;
            }
            return known;
        }

        /** The measurement these were measured at, and the walk a row of it is written by. */
        public MeasuredInput subject() {
            return subject;
        }

        /** The axes themselves, for a reader whose question is about the geometry alone. */
        public List<Axis> axes() {
            return axes;
        }

        public int size() {
            return axes.size();
        }

        public Axis get(int at) {
            return axes.get(at);
        }

        /**
         * The ones {@code admits} keeps, which is a narrowing and never a widening.
         *
         * <p>Takes what to keep rather than which to take. A caller naming axes would be handing
         * identities in, and an identity handed in is one that came from somewhere — which is the
         * road a foreign axis would take. A predicate names none.
         */
        MeasuredAxes where(Predicate<Axis> admits) {
            List<Axis> kept = new ArrayList<>(axes.size());
            for (Axis axis : axes) {
                if (admits.test(axis)) {
                    kept.add(axis);
                }
            }
            return new MeasuredAxes(subject, kept);
        }

        /** The same axes in the order {@code by} puts them in. */
        MeasuredAxes sortedBy(Comparator<Axis> by) {
            List<Axis> ordered = new ArrayList<>(axes);
            ordered.sort(by);
            return new MeasuredAxes(subject, ordered);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof MeasuredAxes that
                    && subject.equals(that.subject)
                    && axes.equals(that.axes);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(subject, axes);
        }

        @Override
        public String toString() {
            return "MeasuredAxes[" + subject.behavior() + " over " + axes.size() + " axes]";
        }
    }

    /**
     * One measurement's reading of one of its lines.
     *
     * <p>The border beside the walk a row of this input is read by, for the reason
     * {@link MeasuredAxes} is: whether a row stands at a line is asked of the row's values, and the
     * values are found by walking. Two behaviors taking a parameter spelled the same way have a
     * line apiece at the same spelling, and read through the wrong walk one of them answers about
     * the other's rows.
     *
     * <p>Made only by {@link MeasuredInput#at}, which answers the line asked for with the one this
     * measurement read where it is. So the border here is the reading's own, and not one that was
     * handed in and let through.
     */
    public static final class BorderReading {

        private final MeasuredInput subject;
        private final Border border;

        private BorderReading(MeasuredInput subject, Border border) {
            this.subject = subject;
            this.border = border;
        }

        /** The measurement this line was read at. */
        public MeasuredInput subject() {
            return subject;
        }

        /** The line itself. */
        public Border border() {
            return border;
        }

        /** What it is a border of. */
        public BorderQuantity quantity() {
            return border.cut().of();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof BorderReading that
                    && subject.equals(that.subject)
                    && border.equals(that.border);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(subject, border);
        }

        @Override
        public String toString() {
            return "BorderReading[" + subject.behavior() + " at " + border.cut() + "]";
        }
    }
}
