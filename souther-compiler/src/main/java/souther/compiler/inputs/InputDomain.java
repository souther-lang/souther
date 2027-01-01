package souther.compiler.inputs;

import souther.compiler.check.DeclaredSig;
import souther.compiler.check.NumberAt;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.SpecImplementation;
import souther.compiler.check.DeclarationReadings;
import souther.compiler.check.AtomSpace;
import souther.compiler.check.Carrier;
import souther.compiler.check.DeclarationKind;
import souther.compiler.check.Shape;
import souther.compiler.check.DeclaredBounds;
import souther.compiler.check.DeclaredCoordinates;
import souther.compiler.check.ElementGuarantee;
import souther.compiler.check.RuleCitation;
import souther.compiler.check.RuleKey;
import souther.compiler.check.FieldDomains;
import souther.compiler.check.NarrowedBounds;
import souther.compiler.check.NumericMeasures;
import souther.compiler.check.ReadableFields;
import souther.compiler.check.ReadingPolicy;
import souther.compiler.check.TypeCardinality;
import souther.compiler.check.TypeView;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.ValueTransformation;
import souther.compiler.semantics.TakenArguments;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ModelOccurrences;
import souther.compiler.types.ValueName;
import souther.compiler.values.AdmissibleSet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What can arrive at each position of one behavior's input, read once.
 *
 * <p>The single answer four measures are projections of. What cases a signature is owed, what
 * classes a position divides into, what arms a row is owed and what a body's {@code unreachable}
 * claims are held against all come from here — derived separately they disagreed, and the disagreement
 * had a direction: the reading that knew about the rules refused a case, and the reading that knew
 * only the type asked for a row at it.
 *
 * <p><b>The walk is here and not in a reader.</b> A reader with its own walk has its own set of
 * positions, and a position one of them never visited is one it can say nothing about while another
 * answers for it. So every position a behavior's input has is read, whatever any reader goes on to
 * do with it — including the ones a reader gives up in favour of what is under them, and the ones
 * dropped past a budget.
 *
 * <p>Which is a claim about the reading and not about the steps it is made of. What is readable off
 * a value is one fact and is {@link ReadableFields}'s; how far to follow what a position has under
 * it, and what is read where it lands, are this reading's. A reader wanting a step alone takes it
 * from the owner of the question it is a step of, and takes none of the meaning here with it.
 *
 * <p><b>A position may exist only under a narrowing of another.</b> What a case of a sum declares is
 * declared whether or not anything constructs one, so those fields are positions of the input and are
 * read here — at a path carrying the narrowing they stand under ({@link Refinement}), which is what
 * says a row has to be that case for them to be reached at all. Which branches are walked is settled
 * by what the position came back owing rather than by what its type has: a case the rules refuse has
 * no positions to cover, exactly as a value whose rules contradict has none.
 *
 * <p><b>How far down it goes is settled by the declarations and not by a count.</b> Every path that
 * opens no declaration twice is followed to its end, however many steps that is: how deeply an
 * author nests a record decides nothing about whether the rules written at the bottom of it are
 * measured. What ends a path is returning to a declaration already open on it ({@link
 * ExpansionTrace}) — the occurrence is read, and only unfolding it again is refused. Held to a
 * number of steps instead, a rule one step past that number drew no line, and a threshold an author
 * had written once was never asked for.
 *
 * <p><b>And a reading is closed over the finite paths the behavior's measurement names.</b> Two
 * roads reach a position and both are taken here. Enumeration asks what positions a type can have
 * and answers without reference to any body, which is why it has to stop somewhere; a demand
 * ({@link InputDemand}) names one path, adds nothing to the enumeration, and ends because the path
 * does. Both are read by the same walk and the same reading of the declarations, so what comes back
 * is one account of one input.
 *
 * <p>Once built, a reading never acquires another position, rule root or constraint. Everything
 * derived from it — what a report counts, what the rules leave a quantity, what a row is asked
 * for — is taken from it once and cannot be told about a position afterwards, so a reading that
 * grew one when somebody looked it up would answer a question by what had been asked before it. A
 * path nobody demanded is a path this has no position for, whoever asks and whenever.
 *
 * <p><b>Where a value is built is still not one of these positions.</b> The generator goes on until
 * there is a value to build, which is further down than a report is about. Those paths are written the
 * same way and are about something else, so they are never looked up here.
 *
 * <p>Nothing a body writes reaches this. A {@code guard}'s line, a {@code match} arm and an
 * {@code unreachable} are statements about the same positions and are read against this rather than
 * into it — which is what keeps a body from moving the denominator it is measured by.
 */
public final class InputDomain {

    /**
     * The declaration a position's rules are read of, and where that value stands.
     *
     * <p>One reading per rule-owning value and not one per record met on the way down: a clause on
     * the outer record relates positions at any depth it can name, and rebuilding the reading at
     * each record is how a clause stopped reaching the field it was about.
     *
     * <p><b>What starts a new one is a descent crossing a boundary of rule ownership</b>, which is
     * wherever the value below is one a declaration writes its own clauses about. Narrowing into a
     * case is one — what a {@code GlobalQuery} says about its {@code tag} is written in
     * {@code GlobalQuery} and cannot be written in the sum — and so is entering what a container
     * holds, since what {@code Tag} says about itself is written in {@code Tag} however the position
     * is reached. Both go through {@link #takeTheRulesOver} and nothing else does, which is what a
     * shape this compiler learns to walk later has to do to have its rules read at all (#1072).
     *
     * <p>Kept as the declarations rather than as a reading of them, for the reason the parameters
     * are: what is answered with is compared as a value by whatever decides that a compile changed
     * nothing.
     *
     * <p><b>And with the condition it was opened under.</b> A reading of one of these holds of the
     * rows the opening admits and not of every row, so a reader that met them all together would
     * have every case of every sum holding at once ({@link RootOpening}). Recorded here because it
     * is known here and nowhere else: the descent that opens the reading is what says whether it
     * crossed a narrowing or a container, and a reader working it back out of the path would be
     * answering from the steps rather than from the descent that took them.
     */
    public record RuleRoot(TermPath at, Type type, RootOpening opening) {}

    private final List<Position> positions;
    private final Map<TermPath, Position> byPath;
    private final Map<BindingId, String> read;
    /** What the behavior takes, kept as it was written. Values and nothing else: what is answered
     * with is compared as a value by whatever decides an edit changed nothing, and a reading holds a
     * way of reading the declarations rather than a statement about them. */
    private final List<Parameter> parameters;
    /** Every declaration whose rules reach a position of this input, and where it stands. One per
     * parameter, and one more wherever a descent crossed a boundary of rule ownership — see
     * {@link RuleRoot}. */
    private final List<RuleRoot> roots;
    private final ReadingPolicy policy;
    /** The day the values this reading proposes are chosen near, kept so that a world put back
     *  together from this one chooses them on the same day ({@link RuleReadingContext#today}). */
    private final Today today;
    /** Where a name written at one position stands, wherever that is not the position of the same
     * name one step down. Made by the walk that made the positions, so that what a name reaches and
     * what the reading produced are one answer. */
    private final NameReach reach;
    /** Everything the rules of the values this reading opened placed, in the words each of them was
     * written in. What became of each is {@link #placements()}. */
    private final List<PlacementSeed> placed;
    /**
     * The clauses of those declarations that placed no end, once per conjunct.
     *
     * <p>Held at this level because a rule relating two positions is about the input and not about
     * either of them: hung on a position it would be one of that position's rules, which is the
     * reading a relation may not be given.
     *
     * <p>No part of what makes two readings one. These are the clauses the declarations wrote, so
     * a reading with the same parameters under the same policy has the same ones — a reading that
     * agreed about the parameters and disagreed here would be disagreeing with itself.
     */
    private final List<ClauseWithoutAnEnd> clauses;
    /**
     * Every sum this reading met and what became of each of its cases.
     *
     * <p>What says whether a sum has a value at all, which is a question about the whole list of
     * them rather than about any one case.
     *
     * <p>No part of what makes two readings one, for the reason {@link #clauses} is not: the same
     * parameters walked under the same policy meet the same cases, so a reading that agreed about
     * the positions and disagreed here would be disagreeing with itself.
     */
    private final List<CasesRead> cases;

    /**
     * Where the declarations this walk read get what somebody has already made of them.
     *
     * <p>Kept because a later reader of the same declarations is a later reader of the same
     * declarations. What a position is offered and why it was offered no more are asked of the
     * rules of the record a parameter is, long after the walk that read them — asked with nothing
     * to borrow, that reader reads every one of them again.
     *
     * <p>No part of what makes two readings one. It is a capability rather than a value: two of
     * them built from one store answer alike and compare unlike, so a reading that took this into
     * the comparison would say a walk taken again came to something else.
     */
    private final DeclarationReadings machines;

    /**
     * The behaviors a row stands in for: what one of them answers arrives at a row as a position's
     * value does, from what the row was written with ({@link #dependencies()}).
     */
    private final souther.compiler.carrier.Membership<ValueName.Behavior> dependencies;

    /**
     * What {@link #hashCode} came to, worked out at the first asking; zero until then.
     *
     * <p>Kept because this is a key: every measure of a behavior asks the revision for the reading
     * of its input by this value, and the hash walks every position read. What it is worked out
     * from is fixed when this is made, so the first answer is every answer, and two threads working
     * it out at once both arrive at it.
     */
    private int hash;

    private InputDomain(List<Position> positions, Map<BindingId, String> read,
                        List<Parameter> parameters, List<RuleRoot> roots, ReadingPolicy policy,
                        Today today, NameReach reach,
                        List<PlacementSeed> placed,
                        List<ClauseWithoutAnEnd> clauses, List<CasesRead> cases,
                        DeclarationReadings machines,
                        souther.compiler.carrier.Membership<ValueName.Behavior> dependencies) {
        this.machines = Objects.requireNonNull(machines, "a reading says where it borrows from");
        this.dependencies = Objects.requireNonNull(dependencies,
                "a reading says what a row stands in for, if only nothing");
        this.cases = List.copyOf(cases);
        this.placed = List.copyOf(placed);
        this.clauses = List.copyOf(clauses);
        this.positions = List.copyOf(positions);
        this.read = Map.copyOf(read);
        this.parameters = List.copyOf(parameters);
        this.roots = List.copyOf(roots);
        // Every one of these is what a walk that ran came back with. A reading is made by walking
        // an input and no other way, so there is no state of this in which one of them is missing —
        // and a reader asking how the names in it are read gets the policy it was read under
        // whatever the walk found.
        this.policy = Objects.requireNonNull(policy, "a reading is made under a policy");
        this.today = Objects.requireNonNull(today, "a reading is made on a day");
        this.reach = Objects.requireNonNull(reach, "a reading says what its names reach");
        Map<TermPath, Position> at = new LinkedHashMap<>();
        // The first reading of a path stands. A path is where a rule and a row meet, so two
        // readings under one path would be the position answering differently depending on which
        // reader looked it up.
        positions.forEach(each -> at.putIfAbsent(each.path(), each));
        this.byPath = Map.copyOf(at);
    }

    /**
     * Two of these are one where they read one input the same way.
     *
     * <p>The question it answers is whether a reading taken again came to what the last one came
     * to. Every measure that needs a denominator reads this, and what stops the work an edit costs
     * is the answer holding it comparing equal to the one it replaces — so a reading that came back
     * saying only which run made it would put every measure of every behavior through again.
     *
     * <p>What the walk was given and what it produced, and not {@link #byPath}, which is the
     * positions under the paths they were read at. A reading that reached the same positions and
     * disagreed here would be this class disagreeing with itself.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof InputDomain that
                && positions.equals(that.positions)
                && read.equals(that.read)
                && parameters.equals(that.parameters)
                && roots.equals(that.roots)
                && java.util.Objects.equals(policy, that.policy)
                && today.equals(that.today)
                && reach.equals(that.reach)
                && placed.equals(that.placed)
                && dependencies.equals(that.dependencies);
    }

    @Override
    public int hashCode() {
        int known = hash;
        if (known == 0) {
            known = Objects.hash(positions, read, parameters, roots, policy, today, reach, placed,
                    dependencies);
            hash = known;
        }
        return known;
    }

    /**
     * One thing a behavior is applied to: what it is called, what it holds, and which binding a body
     * reads it as.
     *
     * <p>Taken together because they are one fact — three lists a caller can get out of step is how
     * a position comes to be named after one parameter and read off another.
     *
     * @param name    what a report calls the position, which is the name the <em>declaration</em>
     *                wrote: a behavior states what it takes, and an implementation may bind the same
     *                thing under another spelling
     * @param binding what a body's reads of it carry, or null where no implementation binds it. What
     *                a binding is cannot be worked out from how it was spelled ({@link BindingId}),
     *                which is why the two are both here and neither stands in for the other
     */
    public record Parameter(String name, BindingId binding, Type type) {}

    /**
     * Every position of an input, in the order the parameters are declared and descended into, where
     * no body names a path the enumeration does not.
     *
     * <p>What a row stands in for is asked of every caller and supplied by none: an input read
     * without its behavior's own account of its dependencies would read a fork on one of their
     * answers as a value the model computes, and nothing would say so. And where the counts of the
     * declarations it reaches are asked for, which is the caller's to say for the reason the
     * reading closed over a demand gives.
     */
    public static InputDomain of(
            List<Parameter> parameters, RuleReadingContext reading,
            TypeCardinality.Counts counted,
            souther.compiler.carrier.Membership<ValueName.Behavior> dependencies) {
        return of(parameters, reading, counted, InputDemand.NONE, dependencies);
    }

    /**
     * The same, closed over the finite paths a behavior's measurement names as well.
     *
     * <p><b>Both ways to a position, taken here and nowhere afterwards.</b> The enumeration finds
     * what positions a type can have and stops where a path returns to a declaration already open on
     * it; a demand names one path, which ends because the path does. Both are read by the same walk
     * and the same declaration reading, so what comes back is one reading with one account of what
     * it holds — a position, its rule root, and the constraints its declarations put on it.
     *
     * <p><b>And it never grows after this.</b> A reading that resolved a path when somebody looked
     * one up would answer a question differently depending on what had been asked before it, and
     * everything derived from it — what a report counts, what a quantity is left, what a row is
     * asked for — is taken from it once. So a path nobody demanded is a path this has no position
     * for, whoever asks and whenever.
     *
     * <p>{@code reading} is the world the walk reads in and hands down whole, and where each
     * declaration this opens borrows what somebody has already made of it. What outlives the walk
     * is the policy and the lender alone, kept here for the readers of those same declarations
     * that come after the walk ({@link #machines}).
     *
     * <p>{@code counted} is where how many values each declaration the reading reaches has is
     * asked, which is what a set's or a map's size is bounded by
     * ({@link TypeCardinality#mostItHoldsApart}). Asked of the caller and supplied by nobody: a
     * caller holding a compilation hands over the counts it keeps, so a declaration is counted
     * once for the compilation and this reading depends on the count it read; one with nowhere to
     * ask says so ({@link TypeCardinality.Counts#workedOutIn}). Supplied here instead, a caller
     * holding a compilation could leave it out and read bounds that no edit to the declarations
     * moves.
     *
     * @param dependencies the behaviors a row of this behavior stands in for ({@link
     *                     #dependencies()})
     */
    public static InputDomain of(
            List<Parameter> parameters, RuleReadingContext reading,
            TypeCardinality.Counts counted, InputDemand demand,
            souther.compiler.carrier.Membership<ValueName.Behavior> dependencies) {
        List<Position> found = new ArrayList<>();
        List<RuleRoot> roots = new ArrayList<>();
        Map<BindingId, String> read = new LinkedHashMap<>();
        // Where a reading ended with the rules under a position still to be read, and what took
        // them over. Kept across the whole walk because the two halves happen at different steps of
        // it: the reading says it stopped as the position is read, and the descent says who took
        // the rules as it opens the reading that did.
        RuleHandoffs handoffs = new RuleHandoffs();
        // Written as the positions are made, so that a name reaches a position exactly where this
        // walk produced one.
        NameReach.Observed observed = new NameReach.Observed();
        // Everything the rules of every value this reading opened placed, gathered as each reading
        // is opened. What became of each of them is asked once the positions are all in hand.
        Gathered account = new Gathered();
        for (Parameter parameter : parameters) {
            if (parameter.binding() != null) {
                read.putIfAbsent(parameter.binding(), parameter.name());
            }
            TermPath at = TermPath.of(parameter.name());
            roots.add(new RuleRoot(at, parameter.type(), new RootOpening.Taken()));
            PlacedRules rules = PlacedRules.of(at, parameter.type(), reading);
            Reach first = Reach.enumerating(demand.under(at));
            account.from(rules, first);
            // One walk, carrying the paths the measurement named under this parameter. Walked once
            // per demand instead, two paths sharing a prefix would open that prefix's declaration
            // twice, place its rules twice, and record a second answer where the ledger of what was
            // handed on keeps one — so a reading assembled from replays would depend on how many
            // demands ran through it.
            walk(at, parameter.type(), ExpansionTrace.NONE, reading, counted, rules, found, roots,
                    java.util.Set.of(), handoffs, observed, account, first.alsoNaming(rules));
        }
        // And only now, because a handoff is discharged by a descent that happens after the
        // position above it has been read. Held the other way round, every position that hands its
        // rules on would have to be read after everything under it, and the order positions are
        // reported in is the order they are declared and descended into.
        List<Position> settled = found.stream()
                .map(each -> shortOfHandedOnRules(each, handoffs.standingAt(each.path())))
                .toList();
        // Whatever the walk found, including nothing. A behavior declaring no parameters has an
        // input with no positions in it, and that is a reading that was made rather than one that
        // was not: it holds the parameters it was given, the policy it was read under and the names
        // it reached. Answered with a value standing for no reading at all, an input nobody could
        // read would be the same value as an input there was nothing to read.
        return new InputDomain(settled, read, parameters, roots, reading.policy(),
                reading.today(), observed.reach(),
                account.placed(), account.clauses(), observed.cases(), reading.retainedReadings(),
                dependencies);
    }

    /**
     * What every declaration this walk opened put forward, kept as the walk goes.
     *
     * <p>One value because they are filled together, at the one step that opens a declaration's
     * rules. Threaded as two lists, a reading that opened a declaration would have had two places to
     * remember to write to, and a walk added later writes to whichever its author noticed.
     */
    private static final class Gathered {

        private final List<PlacementSeed> placed = new ArrayList<>();
        private final List<ClauseWithoutAnEnd> clauses = new ArrayList<>();

        /**
         * What {@code rules} put forward, ends and clauses alike, of those that {@code reach} says
         * this reading is owed an answer for.
         */
        void from(PlacedRules rules, Reach reach) {
            rules.placed().stream().filter(reach::owes).forEach(placed::add);
            for (ClauseWithoutAnEnd clause : rules.clausesWithoutAnEnd()) {
                clauses.add(reach.enumerating() ? clause : clause.readOnlyThroughANaming());
            }
        }

        List<PlacementSeed> placed() {
            return List.copyOf(placed);
        }

        List<ClauseWithoutAnEnd> clauses() {
            return List.copyOf(clauses);
        }
    }

    /**
     * The same, of a declaration and the implementation that binds its parameters.
     *
     * <p>What each parameter is called and what it holds arrive as one thing, from the walk that
     * admitted them. What is put beside them here is the implementation: which binding a body's
     * reads of a parameter carry.
     *
     * <p>{@code arriving} says which binder each declared input arrives in, where something
     * implements the behavior. It is asked of {@link SpecImplementation} and not measured off the
     * front of the implementation's parameter list: a behavior takes the behaviors it depends on
     * beside its inputs, so the two lists are not the same length and where one stops is that
     * reading's to say. Empty where nothing implements the behavior, which has the positions all the
     * same and nothing to read them through.
     *
     * <p>That reading is a comparison and this one is not. A binder may be missing, or stand where
     * the declaration asks for nothing, which is why {@code arriving} says at which position each
     * one landed; the declaration's own parameters and their types were never two things to line up.
     *
     * <p>Those behaviors are what {@code dependencies} names ({@link #dependencies()}), and
     * {@code counted} is where the counts of the declarations it reaches are asked for.
     */
    public static InputDomain of(DeclaredSig declared,
                                 List<SpecImplementation.ParameterBinding.AnInput> arriving,
                                 RuleReadingContext reading, TypeCardinality.Counts counted,
                                 InputDemand demand,
                                 souther.compiler.carrier.Membership<ValueName.Behavior> dependencies) {
        Map<Integer, BindingId> bindings = new LinkedHashMap<>();
        for (SpecImplementation.ParameterBinding.AnInput input : arriving) {
            bindings.put(input.at(), input.written().binder().binding());
        }
        List<Parameter> parameters = new ArrayList<>();
        int at = 0;
        for (DeclaredSig.Input input : declared.inputs()) {
            parameters.add(new Parameter(input.name(), bindings.get(at++), input.type()));
        }
        return of(parameters, reading, counted, demand, dependencies);
    }

    /**
     * The same, of an input nothing reads a body against.
     *
     * <p>The positions are the same either way — what a behavior takes is what it declares — and
     * what is absent is the means to tell one of its parameters from a name a body binds under the
     * same spelling. So this is the reading for a caller with no body in hand, and a caller with one
     * that used it would find every claim and every comparison naming nothing. What a row stands in
     * for is still the caller's to say, as it is for every reading of an input.
     */
    public static InputDomain of(
            DeclaredSig declared, RuleReadingContext reading, TypeCardinality.Counts counted,
            souther.compiler.carrier.Membership<ValueName.Behavior> dependencies) {
        return of(declared, List.of(), reading, counted, InputDemand.NONE, dependencies);
    }

    /** The positions, in the order they were read. */
    public List<Position> positions() {
        return positions;
    }

    /**
     * What the behavior takes, in the order it declares them.
     *
     * <p>What this reading was made from, so that a reader needing the parameters takes the ones it
     * was read at rather than assembling its own from a signature — two lists of what one behavior
     * takes are two chances to disagree about which position a row's value goes to.
     */
    public List<Parameter> parameters() {
        return parameters;
    }

    /** How the names in it are read, which is the policy this reading was made under. */
    public ReadingPolicy policy() {
        return policy;
    }

    /** The day this reading was made on. */
    public Today today() {
        return today;
    }

    /** Where this reading borrowed what had already been made of the declarations it read, for a
     *  reader of those same declarations that comes after it. */
    public DeclarationReadings machines() {
        return machines;
    }

    /**
     * The position at {@code path}, or null where this reading has none there.
     *
     * <p>Null for two unlike paths: one below where this reading stops, and one that is not a
     * position of this behavior at all. Neither is a path a value is built at — those are the
     * generator's and are not looked up here, because a construction recipe puts positions under a
     * sum where the declaration has none and no reading of the declaration would ever hold them.
     */
    public Position at(TermPath path) {
        return byPath.get(path);
    }

    /** Where a name written at one position stands, as this walk observed it. */
    public NameReach reach() {
        return reach;
    }

    /** Whose rules reach the positions of this input, for a reader composing a value at them. */
    public RuleRoots ruleRoots() {
        return new RuleRoots(roots);
    }

    /**
     * The address a rule naming {@code path} would write it at, or null where this reading has no
     * value whose rules can name it.
     *
     * <p>Asked here and not worked out from how the path is spelled. Which value's rules reach which
     * positions is what {@link RuleRoot} settles, and a caller building one from the head of a path
     * would have a second answer to it — right for as long as every such path starts at a parameter,
     * and quietly wrong the first time one does not.
     *
     * <p>The value the path is under and not the innermost one it passes through. A rule written in
     * a behavior names a position from the parameter, so the parameter is what it is read of; a rule
     * of a case is written in the case and reaches this by naming nothing above it.
     *
     * <p><b>The name comes back with the value, because it is why that value was chosen.</b> A root
     * is one of these only where its rules can name the place, so the name is already worked out
     * when the answer is made. Handed back as the root alone, a caller writes the address itself
     * and asks the same question again — and gets a "no name" answer for a root chosen because it
     * had one.
     */
    public RuleAddress rootNaming(TermPath path) {
        for (RuleRoot root : roots) {
            if (root.at().equals(TermPath.of(path.head()))) {
                RuleAddress address = RuleAddress.of(root.at(), path);
                if (address != null) {
                    return address;
                }
            }
        }
        return null;
    }

    /**
     * Everything the rules of this input's values placed, and what became of each of them.
     *
     * <p>The whole of what a build has to account for on this side. Every rule that placed anything
     * is here, and every one of them ends somewhere said out loud — filed at a position, refused by
     * the reading, or left with nowhere to go and a reason for it. Counted from the filings alone, a
     * rule this compiler had nowhere to put would be a rule nobody wrote.
     */
    public List<PlacementFiling> placements() {
        List<PlacementFiling> out = new ArrayList<>();
        for (PlacementSeed each : placed) {
            out.add(file(each));
        }
        return List.copyOf(out);
    }

    /**
     * The clauses of this input's declarations that placed no end, and where each is written about.
     *
     * <p>Handed over rather than read here. What a clause states about the values of this input is
     * settled in the vocabulary a line is drawn in, which is the measure's and not this reading's —
     * so this says which clauses there are and where they are read against, and says nothing about
     * what any of them comes to.
     *
     * <p>Every one of them, whatever this reading made of it. A clause set aside here is one the
     * reading that draws lines may still read: the two name their atoms differently, and a rule over
     * a number this reading has no atom for is a rule that one names two positions in.
     */
    public List<ClauseWithoutAnEnd> clausesWithoutAnEnd() {
        return clauses;
    }

    /**
     * Every position the dotted name {@code named}, written in the rules of the value at
     * {@code root}, stands at.
     *
     * <p>One name and any number of positions. A name is written once and a value is of one case, so
     * a name naming a field the cases of a sum share stands under each of them — and where two such
     * sums are on the way, at each pairing of their cases. Which is why this is taken a step at a
     * time against what the walk observed rather than by rewriting the name and reading the types
     * again: crossing at the first sum settles which positions the second step is asked of.
     *
     * <p>Empty where nothing this walk produced answers to the name. That is the whole of what is
     * said: a case the reading left, a field below where it stops and a name of nothing at all are
     * not told apart here, and a caller that has to tell them apart asks {@link #reach} what became
     * of each case.
     */
    public List<TermPath> positionsNamed(TermPath root, RuleKey named) {
        return follow(root, named).reached();
    }

    /**
     * What becomes of {@code seed} at every place the name it was written at reaches.
     *
     * <p>The one crossing from what a rule wrote to where a row goes. Everything a rule places comes
     * through here — an end a clause put on a number, the values a clause admits, a line a body drew
     * — because what differs between them is what is said and never where, and a second reading of
     * where would be a second answer to which rules reach which positions.
     *
     * <p>Never nothing. A name that reaches no position comes back saying so, with what the reading
     * was left with at the position it stopped at, so that a reader further on never has an absence
     * to make a cause out of.
     */
    public PlacementFiling file(PlacementSeed seed) {
        Followed followed = follow(seed.address().root(), seed.address().key());
        // A rule wrote this name, and a rule names a location only where the language reads one —
        // so a place this reading has no such name under is this reading disagreeing with the
        // language. Not a limitation to tell an author about, and not something to hand on as one.
        if (!followed.unnamed().isEmpty()) {
            throw new IllegalStateException(
                    "`" + seed.by() + "` names " + seed.address() + ", and this reading puts no "
                            + "such name where it looked: " + followed.unnamed());
        }
        List<PlacementOutcome> outcomes = new ArrayList<>();
        followed.reached().forEach(each -> outcomes.add(
                new PlacementOutcome.Filed(new PositionId(each))));
        outcomes.addAll(followed.otherwise());
        return new PlacementFiling(FOLLOWED, seed, outcomes);
    }

    /**
     * That a name was followed, which is the only way a filing is made.
     *
     * <p>Its constructor is this class's own, so nothing else can say a name was followed — which is
     * what keeps a filing from being a list of outcomes a caller assembled. A caller that could
     * write one could answer for one case of three and leave the other two unsaid, and being
     * non-empty would not notice.
     */
    static final class Following {
        private Following() {}
    }

    private static final Following FOLLOWED = new Following();

    /**
     * Where following a name got to, what became of it everywhere it did not, and the places it
     * reached that this reading has no such name under.
     *
     * <p>The third is said and not judged. A name nobody wrote that names nothing is a question with
     * the answer "nowhere"; the same name written by a rule is this reading disagreeing with the
     * language about what may be written, since a rule names a location only where the language
     * reads one. Which of the two it is turns on who asked, so the walk says what it saw and the
     * caller that knows decides.
     */
    private record Followed(List<TermPath> reached, List<PlacementOutcome> otherwise,
                            List<String> unnamed) {}

    /**
     * Follow a name from the value it was written in, a step at a time.
     *
     * <p>A step at a time and not by rewriting the name: crossing at the first sum settles which
     * positions the next step is asked of, so a name naming a field two shared sums down stands at
     * every pairing of their cases. Composed from the whole name at once, the pairing would be
     * something this had to work out rather than something it walks into.
     */
    private Followed follow(TermPath root, RuleKey named) {
        List<PlacementOutcome> otherwise = new ArrayList<>();
        List<String> unnamed = new ArrayList<>();
        List<TermPath> frontier = List.of(root);
        // A name of no steps is the value itself, which is where the walk already is.
        for (String step : named.steps()) {
            List<TermPath> next = new ArrayList<>();
            for (TermPath at : frontier) {
                List<TermPath> across = reach.across(at, step);
                List<NameReach.NotStanding> stopped = reach.notStanding(at, step);
                if (!across.isEmpty() || !stopped.isEmpty()) {
                    next.addAll(across);
                    // Under this case the name stands nowhere, and the reading of the case said
                    // where it stopped. One per case, since the readings need not have stopped
                    // alike.
                    stopped.forEach(each -> otherwise.add(new PlacementOutcome.Unresolved(
                            new PlacementOutcome.Reason.TheReadingStoppedThere(
                                    new PositionId(at.refine(each.branch())), each.why()))));
                    // A name crossing into the cases reaches every case, so a case the reading left
                    // is a place this name got to and stops at. Read from what the walk wrote down
                    // about that case, never from the name having one place fewer to stand.
                    reach.branchesNotEntered().stream()
                            .filter(each -> each.at().equals(at))
                            .forEach(each -> otherwise.add(new PlacementOutcome.Refused(each)));
                    continue;
                }
                // An ordinary name, which is at the position of that name one step down — and only
                // where the walk made one.
                TermPath under = at.then(step);
                if (byPath.containsKey(under)) {
                    next.add(under);
                    continue;
                }
                PlacementOutcome.Reason why = whyNothingAt(at);
                if (why != null) {
                    otherwise.add(new PlacementOutcome.Unresolved(why));
                } else {
                    // Nothing of that name, and the reading did not stop here. Whether that is a
                    // question or a contradiction turns on whether a rule wrote the name, which
                    // this does not know — so it is said and the caller that knows decides.
                    unnamed.add(at + " has no `" + step + "` under it: " + (byPath.get(at) == null
                            ? "no position there" : byPath.get(at).structure()));
                }
            }
            frontier = next;
        }
        return new Followed(List.copyOf(frontier), List.copyOf(otherwise), List.copyOf(unnamed));
    }

    /**
     * What the reading was left with where a name stopped, which is only ever that it stopped.
     *
     * <p>The position's own answer and not a second opinion about it. A reading that stopped says so
     * where it stopped ({@link StructuralInspection.Continuation.Blocked}), and that is what an
     * author is owed.
     *
     * <p><b>There is no other answer.</b> A rule names a location only where the language reads one
     * there, and wherever the language reads one this reading has a position or a crossing for it: a
     * record's fields are its positions, a name a sum's cases share crosses into them, and a field of
     * what a sequence, an option or a map holds is not readable without opening it. So a name that
     * gets here having reached a position this reading did not stop at is this reading disagreeing
     * with the language about what may be written — which is not a limitation an author can be told
     * about, and not something to hand on as one.
     */
    private PlacementOutcome.Reason whyNothingAt(TermPath at) {
        Position position = byPath.get(at);
        if (position != null
                && position.structure() instanceof StructuralInspection.Retained retained
                && retained.continuation()
                        instanceof StructuralInspection.Continuation.Blocked blocked) {
            return new PlacementOutcome.Reason.TheReadingStoppedThere(
                    new PositionId(at), blocked.why());
        }
        return null;
    }

    /**
     * Whether what stands at {@code path} holds its elements in the order a row writes them: a list,
     * whose order is the row's, and not a set or a map, whose order is the type's.
     */
    public boolean holdsItsElementsInTheOrderWritten(TermPath path, RuleReadingSource source) {
        return isAList(path, source);
    }

    /**
     * Whether what stands at {@code path} may hold one element over again: a list, and not a set
     * or the keys of a map, each of which holds a value once.
     */
    public boolean holdsAnElementOverAgain(TermPath path, RuleReadingSource source) {
        return isAList(path, source);
    }

    /**
     * Whether what stands at {@code path} holds each of its elements once and in no order: a set,
     * under whatever names it wears. A map holds a key once, and is not asked this.
     */
    public boolean holdsEachElementOnce(TermPath path, RuleReadingSource source) {
        return shapeAt(path, source) instanceof Shape.Sequence(Shape.Sequence.Kind kind, var _)
                && kind == Shape.Sequence.Kind.SET;
    }

    /** What one entry of the container at {@code path} holds: its element, and the key a map
     *  files it under. */
    public List<TermPath> entryOf(TermPath path, RuleReadingSource source) {
        return shapeAt(path, source) instanceof Shape.Mapping
                ? List.of(path.element(), path.key()) : List.of(path.element());
    }

    /** Whether what stands at {@code path} is a list, under whatever names it wears. */
    private boolean isAList(TermPath path, RuleReadingSource source) {
        return shapeAt(path, source) instanceof Shape.Sequence(Shape.Sequence.Kind kind, var _)
                && kind == Shape.Sequence.Kind.LIST;
    }

    /** The shape of what stands at {@code path}, or null where nothing is read there. */
    private Shape shapeAt(TermPath path, RuleReadingSource source) {
        Type type = typeAt(path, source);
        return type == null ? null : TypeView.shapeOf(type, source.inners(), source.symbols(),
                source.kinds(), source.sums());
    }

    /**
     * What stands at {@code path} as this reading has it, or null where it reaches nothing there.
     *
     * <p>The position first and the declarations only where there is none, which is the one
     * resolution of where a term sits. A caller that walked the declarations itself would answer
     * with what a field was declared as before anything narrowed it, and a caller that took the
     * position alone would have nothing under a path this reading stopped. Both readers of this —
     * what a term is measured on, and whether an operation may be taken of it — get the same answer
     * because there is one.
     */
    public Type typeAt(TermPath path, RuleReadingSource source) {
        Position position = at(path);
        if (position != null) {
            return position.type();
        }
        // Under a position the walk stopped at, what the declarations say at each step is the only
        // answer there is.
        Type declared = declared(source).typeAt(path);
        return declared != null ? declared : underTheCases(path);
    }

    /**
     * What a name read at a sum is, read off the positions it stands at under the cases, or null
     * where it stands under none or under cases that disagree.
     *
     * <p>For a name only some of the sum's cases spread — {@code code}, which {@code Station} and
     * {@code Hospital} spread and {@code Renkei} does not — read on a value a fork left those cases.
     * The declarations of the sum have no such name, since a value of the sum may be the case
     * without it; the cases holding it do, and where it stands under them is what the walk wrote
     * down ({@link NameReach#standingOf}). Sharing is nominal, so the cases holding it declare one
     * type for it, and a name they disagree about is none this answers for.
     */
    private Type underTheCases(TermPath path) {
        List<NameReach.CaseStanding> standings = switch (reach.standingOf(path)) {
            case NameReach.Standing.UnderTheCases it -> it.standings();
            case NameReach.Standing.CasesIncomplete it -> it.standings();
            case NameReach.Standing.AtThePathItself _ -> List.of();
        };
        Type out = null;
        for (NameReach.CaseStanding each : standings) {
            Position under = at(each.position());
            Type here = under != null ? under.type() : underTheCases(each.position());
            if (here == null || (out != null && !out.equals(here))) {
                return null;
            }
            out = here;
        }
        return out;
    }

    /**
     * What the declarations put at a path of this input, read off them alone under
     * {@code source}.
     *
     * <p>For a walk of a body, which has to spell a position the way this reading does before the
     * reading exists ({@link DeclaredInput}). Made when asked and not held: what reads the
     * declarations is a capability, and this is a value.
     */
    public DeclaredInput declared(RuleReadingSource source) {
        return DeclaredInput.of(parameters, source);
    }

    /**
     * This reading and what it says about its numbers, as one value.
     *
     * <p>The way a reader that uses both gets them. Which position a name stands at and what a
     * number there is measured on are two questions such a reader asks together, and asked of two
     * values it was handed separately they can be of two behaviors — a parameter spelled the same
     * way in both is all it takes. So the pairing is made here, where the second is made from the
     * first, and there is nowhere else to make one.
     */
    public InputReading reading(RuleReadingSource source) {
        return new InputReading(this, quantities(source), source);
    }

    /**
     * The same input, asked about a quantity over several of its positions.
     *
     * <p>The relational half of what a reading of an input can say. A {@link Position} answers about
     * itself, and a rule relating two of them divides neither — so a caller holding a form asks here
     * rather than composing the positions' answers, which cannot carry a relation whatever each of
     * them says.
     *
     * <p><b>A capability, and not part of what this answers with.</b> Asking the declarations a
     * further question takes a way of reading them, and what is answered with is compared as a value
     * by whatever decides that a compile changed nothing — so this is built where it is used and
     * never kept here. Which is also why it takes the symbols rather than holding them: the reading
     * of an input says what it says, and this is how something else goes on asking.
     *
     * <p><b>Once per reader.</b> What comes back reads each parameter's declarations, so a caller
     * that built one per comparison would read every parameter of every behavior once per
     * comparison written about it. Built at the top of whatever is walking, and handed down.
     */
    public Quantities quantities(RuleReadingSource source) {
        // The world this reading was made in, put back together from what it kept: the same rules
        // under the same budget, borrowing what this reading's own walk made.
        RuleReadingContext world =
                source == null ? null : RuleReadingContext.of(source, policy, machines, today);
        Map<TermPath, OpenedRules> byRoot = new LinkedHashMap<>();
        for (RuleRoot root : roots) {
            // The first reading under a path stands, for the same reason the first reading of a
            // position does: two roots at one path would be one place answering differently
            // depending on which reader looked it up.
            //
            // And with the condition it was opened under, which is what says whose rows its rules
            // are about. Read without it, the cases of a sum are rules about every row and refuse
            // an input between them.
            byRoot.computeIfAbsent(root.at(),
                    at -> new OpenedRules(
                            PlacedRules.of(at, root.type(), world),
                            root.opening()));
        }
        // Where a term's subject stands, handed over already answered. What comes back asks a
        // position first and the declarations under one the reading stopped above, which is the one
        // resolution of it — worked out again from the positions this hands over, a rule about a
        // name every case of a sum spreads would be read as naming nothing.
        // The same world, handed on whole. What a quantity reaches below is a declaration this
        // reading already reached, so it is read from the same rules under the same budget.
        return ReadQuantities.of(byRoot, byRoot.keySet(), byPath, cases,
                path -> typeAt(path, source), world, new TotalsOfTheInput(this, source));
    }

    /**
     * What a body's read of each binding names, for a reader that walks a tree.
     *
     * <p>Keyed by the binding and never by the spelling. A body may bind a name its own behavior
     * already binds — {@code let f = defaulted(f)} — and the two are different values under one
     * word, so a reader matching the word reads the inner one as the outer.
     *
     * <p>A behavior's parameters are bound more than once. The implementation binds them where the
     * body reads them, and the declaration binds them where its own {@code ensures} clauses do; a
     * reading is handed the bindings of the tree it is walking, and one given the others finds every
     * comparison about nothing. What is here is the implementation's, which is what this reading was
     * made from.
     */
    public Map<BindingId, String> parameterReads() {
        return read;
    }

    /**
     * The behaviors a row of this behavior stands in for, which are the ones it declares it depends
     * on.
     *
     * <p>Beside the positions because a row controls both. What it writes at a position and what it
     * stands a dependency in with are the two things it is composed of, and a reading of the body
     * that knew only the first would read a fork on a dependency's answer as a value the model
     * computes.
     */
    public souther.compiler.carrier.Membership<ValueName.Behavior> dependencies() {
        return dependencies;
    }

    /**
     * {@code position} with the rules it handed on counted as unread, because nothing took them.
     *
     * <p>Made here and not asked of the position, which does not know it. A reading of a value ends
     * where no declaration stands to be read and the rules under the position become another
     * reading's; whether one was opened is settled by the descent past this position, and that
     * happens after the position has been read and reported. Answering it would be a way to write a
     * {@link Position} down, and there being no such way is what keeps one position to one answer.
     *
     * <p>Read off the ledger and not off whether a reading exists somewhere under the path: an
     * obligation discharged by whatever happens to be below it is one no descent ever had to meet
     * ({@link RuleHandoffs}).
     *
     * <p><b>This is where the two readings are joined, and the only place that may be.</b> The
     * ledger knows that no recipient was named; the structural reading knows whether the walk could
     * go into the position at all. Neither is the provenance on its own, and whoever asked later
     * would be joining whatever state each phase still happened to be holding — which for the
     * structural side is nothing, since a position a body's rule measures keeps no continuation
     * (issue #1084). So the answer is settled here and carried from here.
     *
     * <p>Added to whatever the position already found. A reading that lost a clause of its own and
     * handed rules on that nobody took is short of both, and answering with the first was how the
     * second went missing.
     */
    private static Position shortOfHandedOnRules(Position position, boolean standing) {
        if (!standing) {
            return position;
        }
        ReadPosition read = (ReadPosition) position;
        java.util.Set<RulesLeftUnread> left =
                new java.util.LinkedHashSet<>(read.rulesLeftUnread());
        left.add(new RulesLeftUnread.HandoffNotAccepted());
        return new ReadPosition(read.path(), read.view(), read.bounds(),
                read.nothingExists(), read.projection(), read.everyValueLeftIsHeld(),
                read.declared(), read.reading(), read.obligations(), read.admitted(),
                read.orderedRegion(), read.rulesWithoutALine(), read.endsLeftOpen(),
                read.unansweredQuestions(),
                left, read.structure());
    }

    /**
     * What this step of the reading is doing.
     *
     * <p>Two roads reach a position and one walk takes both, so every step has to say which of them
     * it is on. Enumerating is following what a type has; demanding is following what the
     * measurement named. A step is usually on both — the paths a measurement names mostly run
     * through positions the enumeration finds anyway — and the two part only under a position the
     * enumeration stopped at, where the demands go on alone.
     *
     * <p>Taken as one value rather than as three arguments, because the three change together and a
     * caller that moved one without the others would be describing a step that does not exist.
     *
     * @param demanded    the paths the measurement named that are at or under this position, which
     *                    is what decides where the reading goes on once the enumeration has stopped
     * @param enumerating whether every step to here is one the enumeration itself takes. Where it is
     *                    not, this position is here because the measurement named it and its
     *                    siblings are not
     * @param handedOn    whether the position above passed its rules down to here. False under a
     *                    position the reading stopped at: what is owed there is owed by the reading
     *                    that stopped, and a demand walking past it discharges none of it
     */
    private record Reach(List<TermPath> demanded, boolean enumerating, boolean handedOn) {

        static Reach enumerating(List<TermPath> demanded) {
            return new Reach(demanded, true, true);
        }

        /**
         * The same with the paths {@code rules} name added to what is demanded.
         *
         * <p>A rule of a value that names a place under it asks the reading to go there however far
         * the listing of positions goes, as a path the body names does. Left out, a rule naming a
         * place past the end of the listing would draw a line nobody is owed a row at.
         *
         * <p>Only the rules of a value the listing itself opens. A value reached because a path
         * was named is read for that path, and its own rules naming places further down would ask
         * for another copy of the same type, and so on without end: the depth is the one rule's,
         * written where the listing opened the value.
         */
        Reach alsoNaming(PlacedRules rules) {
            if (!enumerating) {
                return this;
            }
            java.util.Set<TermPath> named = new java.util.LinkedHashSet<>(demanded);
            for (RuleKey key : rules.namedPlaces()) {
                TermPath path = rules.root();
                for (String step : key.steps()) {
                    path = path.then(step);
                }
                named.add(path);
            }
            return new Reach(List.copyOf(named), enumerating, handedOn);
        }

        /**
         * Whether the reading is owed an answer for where {@code seed} puts its end.
         *
         * <p>Every placement of a value the listing opens. A value reached because a path was named
         * answers only for the places that naming reaches: its rules written about places further
         * down are about another copy of the type, which nothing here lists or asks for.
         */
        boolean owes(PlacementSeed seed) {
            return enumerating || demands(seed.address().root(), seed.address().key());
        }

        /** Whether a path the naming reaches is at, under or above the place {@code key} calls,
         *  narrowings to cases aside ({@link TermPath#bearsOn}). */
        private boolean demands(TermPath root, RuleKey key) {
            TermPath place = root;
            for (String step : key.steps()) {
                place = place.then(step);
            }
            for (TermPath each : demanded) {
                if (each.bearsOn(place)) {
                    return true;
                }
            }
            return false;
        }

        /** Whether this position is one the reading reports, rather than one it walked through. */
        boolean reports(TermPath at) {
            return enumerating || demanded.contains(at);
        }

        /** The same at {@code child}: the demands that go on through it, and what the step is. */
        Reach into(TermPath child, boolean stopped) {
            List<TermPath> on = new ArrayList<>();
            for (TermPath each : demanded) {
                if (each.isAtOrUnder(child)) {
                    on.add(each);
                }
            }
            return new Reach(on, enumerating && !stopped, handedOn && !stopped);
        }

        /**
         * The same at the case {@code branch} of the sum at {@code sum}: the demands under the
         * case, and a demand at a name that crosses into it ({@code crossing}), which is a demand
         * at that name under the case — the value at the name is the one under whichever case the
         * row is.
         */
        Reach intoTheCase(TermPath sum, Refinement branch, Set<String> crossing,
                          boolean stopped) {
            TermPath narrowed = sum.refine(branch);
            List<TermPath> on = new ArrayList<>();
            for (TermPath each : demanded) {
                TermPath under = each.isAtOrUnder(narrowed) ? each
                        : SharedNames.under(each, sum, branch, crossing);
                if (under != null) {
                    on.add(under);
                }
            }
            return new Reach(on, enumerating && !stopped, handedOn && !stopped);
        }

        /** Whether the reading goes on into the position this reaches. */
        boolean enters() {
            return enumerating || !demanded.isEmpty();
        }
    }

    /**
     * One position, read, and then what is under it.
     *
     * <p>What is under a position is walked whether or not the position itself came to anything.
     * Only a product has children, and a product states no distinction of its own and carries no
     * end, so nothing is read here that a reader would have to weigh against the position above
     * it — and a reader that gives a position up in favour of its fields finds them read either
     * way.
     */
    private static void walk(TermPath path, Type type, ExpansionTrace ancestry,
                             RuleReadingContext reading, TypeCardinality.Counts counted,
                             PlacedRules placed, List<Position> found,
                             List<RuleRoot> roots, java.util.Set<Type> visited,
                             RuleHandoffs handoffs, NameReach.Observed observed,
                             Gathered account, Reach reach) {
        RuleReadingSource source = reading.source();
        // The proof first, and before anything is read off the position. A shape a reading is not
        // made of is this compiler disagreeing with itself about what may stand at a position, and
        // it is refused here rather than arriving further down as a position nothing divides.
        ReadablePosition input = ReadablePosition.of(
                TypeView.of(type, source.inners(), source.symbols(), source.kinds(),
                        source.sums()));
        // What the position's type states, read once and handed to both readings of it. What a sum's
        // cases are decides which classes the position has and which branches stand under it, and a
        // second reading of that here would be the two disagreeing about which cases there are.
        List<Case> declared =
                Distinctions.ofType(input.view().shape(), source.symbols(), source.kinds(),
                        source.sums());
        // Asked of the occurrence and answered before anything under it is opened, never before the
        // occurrence itself is read. What stands here is read whichever time round it is — the
        // classes of a sum, the ends its rules put on it — and what is refused is unfolding the
        // declaration a second time on this path.
        TypeSymbol unfolds = ExpansionTrace.unfoldedBy(input.shape());
        // And asked only where this reading is enumerating. What has to terminate is the listing of
        // what positions a type can have; a reading following one path the model named has the path
        // for a bound and needs no other, which is why the same walk answers both questions and
        // stops for only one of them.
        TermPath already = reach.enumerating() ? ancestry.openedAt(unfolds) : null;
        // Closing the listing here is a bound this walk puts on itself. The position is read like
        // any other, and what stands under it is what stood under the declaration where it was
        // first opened, whose rules were handed on there. A place a rule names below this one is
        // demanded when the rule's value is opened, so it is read whether or not the listing goes
        // that far.
        StructuralInspection structure = StructuralInspection.of(input.shape(), declared);
        Position here = read(input, path, reading, counted, placed, structure, declared);
        // Passing through an occurrence is not finding a position. A reading following a path the
        // model named opens every declaration on the way — that is how it knows which step to take
        // and whose rules reach the end of it — and what it reports is the end. Published all the
        // way down, one threshold written five links into a chain would put four sums into the
        // measure and ask for a row at each of them, which is the listing this reading does not do.
        if (reach.reports(path)) {
            found.add(here);
        }
        // Said as the position is read and before anything under it is walked, so that a descent
        // that never happens leaves the obligation standing rather than never making one.
        if (already == null && reach.handedOn() && placed.handsTheRulesOnAt(path)) {
            handoffs.owes(placed.root(), path);
        }
        // Handed down and never back up, so that two fields declared as one type are two positions
        // and both are read. Shared between them, the second would come back as a path returning to
        // where it had been, which is a different fact entirely.
        ExpansionTrace deeper = ancestry.opening(unfolds, path);
        // What the descent may take, which is what the shape has. The listing having closed decides
        // where the enumeration goes next and does not change what stands under the type, so a path
        // the measurement named goes on through here while its siblings do not.
        switch (structure) {
            case StructuralInspection.Decomposed decomposed -> {
                for (Map.Entry<String, Type> field : decomposed.under().entrySet()) {
                    Reach on = reach.into(path.then(field.getKey()), already != null);
                    if (!on.enters()) {
                        continue;
                    }
                    walk(path.then(field.getKey()), field.getValue(), deeper, reading, counted,
                            // A field is a value of its own, so a sum met under it is one this walk
                            // has not taken apart however many were taken apart above.
                            placed, found, roots, java.util.Set.of(), handoffs, observed, account,
                            on);
                }
            }
            case StructuralInspection.Retained retained ->
                    under(retained.continuation(), here, path, input, deeper, reading, counted,
                            placed, found, roots, visited, handoffs, observed, account,
                            reach, already != null);
        }
    }

    /**
     * The names readable at this position that a value of one of its cases carries, which is empty
     * for every position but a sum whose cases all spread one declaration.
     *
     * <p>Asked of {@link ReadableFields}, which is what makes those names readable on a value of the
     * sum at all. Taken from what a case declares instead, a field one case has and another has not
     * would be a name this said could be written at the sum, and the reading would reach positions
     * the language refuses to name.
     *
     * <p>Asked where the branches are and nowhere else, so a shape whose readable names are its own
     * positions is not a case this has to hold an answer for: a name crosses a narrowing or it is
     * reached without one.
     */
    private static List<String> sharedAt(ReadablePosition input) {
        return List.copyOf(ReadableFields.of(input.shape()).declaredFields().keySet());
    }

    /**
     * The names that cross into {@code branch}: the ones a value of the sum reads ({@code shared}),
     * and the ones a value of a case of the sum that holds this one reads.
     *
     * <p>A case that is itself a sum is a type a value of the position can be read as — an arm
     * naming {@code OnceKind} binds one — and what its cases all spread is readable on such a value
     * whether or not the cases beside it spread it too. {@code Station} and {@code Hospital}
     * spreading {@code Common} put {@code code} under each, readable on a {@code OnceKind} and not
     * on a {@code VisitKind} that may be a {@code Renkei}. So the name stands at the sum, under the
     * cases it reaches, exactly as a name every case spreads does; what tells the two apart is only
     * which cases a value reading it can be, and that is what the way to the read says.
     *
     * <p>Read off the same answer that makes the names readable ({@link ReadableFields}), asked of
     * each case the sum lists that is a sum and holds this one, down through the cases those list.
     * Sharing stays nominal: a field two cases happen to name alike is not shared by them.
     */
    private static Set<String> readUnder(List<String> shared, ReadablePosition input,
                                         Refinement branch, RuleReadingSource source) {
        Set<String> out = new java.util.LinkedHashSet<>(shared);
        if (input.shape() instanceof Shape.Sum sum && branch instanceof Refinement.SumCase leaf) {
            readByACaseHolding(sum.name(), leaf.leaf(), source, out, new HashSet<>());
        }
        return out;
    }

    /** What {@link #readUnder} adds for the cases {@code sum} lists, and the cases under those. */
    private static void readByACaseHolding(TypeSymbol sum, TypeSymbol leaf, RuleReadingSource source,
                                           Set<String> out, Set<TypeSymbol> met) {
        if (!(sum instanceof TypeSymbol.AtModule at) || !met.add(sum)) {
            return;
        }
        List<TypeSymbol> listed = source.declarations().listed().of(at.key());
        if (listed == null) {
            return;
        }
        for (TypeSymbol each : listed) {
            if (!(each instanceof TypeSymbol.AtModule member)
                    || source.kinds().of(member.key()) != DeclarationKind.SUM) {
                continue;
            }
            Type asIs = Type.ref(each);
            if (!AtomSpace.subjectAtoms(asIs, source.kinds(), source.sums()).contains(leaf)) {
                continue;
            }
            out.addAll(ReadableFields.of(TypeView.shapeOf(asIs, source.inners(), source.symbols(),
                    source.kinds(), source.sums())).declaredFields().keySet());
            readByACaseHolding(each, leaf, source, out, met);
        }
    }

    /**
     * What follows a position that stands, walked.
     *
     * <p>Beside the position and never instead of it: what a list holds is read, and the list is
     * still a position with a length of its own that this reading has already answered for; a case
     * puts positions under the sum, and the sum still divides into its cases.
     *
     * <p><b>Owed and not merely declared.</b> A case the rules refuse has no positions to cover —
     * every field of it is a row nobody can write — and the branches walked are the ones the
     * position came back owing, so that what a report counts at the position and what it measures
     * under it come from one reading of it. Which is also why the widening the obligations may have
     * applied travels with them: where the rules were set aside, they are set aside for the
     * positions under the case as much as for the case.
     *
     * <p>And it is where the rules the position handed on are passed to somebody. Which positions
     * they are passed to is settled here, from the branches this position is owed at — never worked
     * out afterwards from the readings that exist, since a reading opened under the position for
     * some other reason is not one anybody handed anything to.
     */
    private static void under(StructuralInspection.Continuation continuation, Position here,
                              TermPath path, ReadablePosition input, ExpansionTrace ancestry,
                              RuleReadingContext reading, TypeCardinality.Counts counted,
                              PlacedRules placed, List<Position> found, List<RuleRoot> roots,
                              java.util.Set<Type> visited, RuleHandoffs handoffs,
                              NameReach.Observed observed, Gathered account,
                              Reach reach, boolean stopped) {
        switch (continuation) {
            // Nothing is opened under the position, so a handoff made there stays standing. Which
            // is the answer whichever of the two this is: a shape this compiler does not enter and
            // a depth this walk stops at both leave the rules under it read by nobody.
            case StructuralInspection.Continuation.None _,
                 StructuralInspection.Continuation.Blocked _ -> { }
            case StructuralInspection.Continuation.Elements elements ->
                    inside(List.of(new Held(path.element(), elements.element(),
                                    placed.guaranteedOfEveryElementAt(path))), path, ancestry,
                            reading, counted, placed, found, roots, handoffs, observed, account,
                            reach, stopped);
            // The keys first, which is the order a map is written in: a row writes each entry as
            // its key and then the value under it.
            case StructuralInspection.Continuation.Entries entries ->
                    inside(List.of(new Held(path.key(), entries.key()),
                                    new Held(path.element(), entries.value())), path, ancestry,
                            reading, counted, placed, found, roots, handoffs, observed, account,
                            reach, stopped);
            case StructuralInspection.Continuation.Branches branches -> {
                // Asked where the branches are, which is the only place a name can cross one.
                List<String> shared = sharedAt(input);
                Set<Refinement> owed = owed(here);
                List<StructuralInspection.Branch> standing = new ArrayList<>();
                List<TermPath> passedTo = new ArrayList<>();
                for (StructuralInspection.Branch branch : branches.branches()) {
                    // Said of every case, including the ones this walk turns back at, because what
                    // a reader of a sum asks is answered over the whole list of them: a sum has a
                    // value wherever any case does.
                    if (!reach.intoTheCase(path, branch.refinement(),
                            readUnder(shared, input, branch.refinement(), reading.source()),
                            stopped).enters()) {
                        // How far the walk goes, and not anything the model says about this case.
                        observed.became(path, branch.refinement(), new CaseOutcome.NotWalked());
                        continue;
                    }
                    // A branch that is the whole of a value puts no position anywhere, and one the
                    // rules leave nothing at has no row to be written at it. Neither is a place the
                    // rules were passed to, so neither is owed a reading.
                    //
                    // Whether the rules leave the case is asked first, because it is the question
                    // the other one presupposes: that naming a case builds it says there is nothing
                    // under it to read, and says nothing about whether a value may stand there at
                    // all. Asked the other way round, a case the rules refuse comes back standing
                    // on its own wherever it holds nothing — which is a case with no value being
                    // recorded as the plainest kind of value there is, and read as one by everything
                    // that asks whether a sum has a value.
                    if (!owed.contains(branch.refinement())) {
                        observed.became(path, branch.refinement(),
                                new CaseOutcome.RefusedByTheRules());
                        continue;
                    }
                    if (branch.under() == null) {
                        // A name has nowhere to stand under a case that holds nothing, which is not
                        // a shortfall and is not the answer below. Said apart from it so that a
                        // reader of what became of this case reads which it was.
                        observed.became(path, branch.refinement(), new CaseOutcome.StandsAlone());
                        continue;
                    }
                    standing.add(branch);
                    passedTo.add(path.refine(branch.refinement()));
                }
                if (!stopped) {
                    handoffs.passesTo(placed.root(), path, passedTo);
                }
                List<List<RuleRoot>> openedUnder = new ArrayList<>();
                for (StructuralInspection.Branch branch : standing) {
                    int before = found.size();
                    int rootsBefore = roots.size();
                    // What the value above calls the positions under this case, where it calls them
                    // anything: the names a value of the sum, or of a case of it holding this one,
                    // reads — and nothing else.
                    SharedNames crossing = new SharedNames(path, branch.refinement(),
                            readUnder(shared, input, branch.refinement(), reading.source()));
                    // Handed down as the reading of the case is opened, so a clause written above
                    // is read at the position it is about by the one reading of that position.
                    // Nothing to hand down where nothing crosses, which is not the same as the case
                    // standing under no narrowing — that is what the opening beside this says.
                    PlacedRules.Reaching reaching =
                            shared.isEmpty() ? null : new PlacedRules.Reaching(placed, crossing);
                    walkBranch(branch, placed.root(), path, ancestry, reading, counted, found,
                            roots,
                            visited, handoffs, observed, reaching,
                            new RootOpening.Refined(placed.root(), crossing), account,
                            reach.intoTheCase(path, branch.refinement(), crossing.names(),
                                    stopped));
                    crossed(observed, crossing, found, before);
                    openedUnder.add(List.copyOf(roots.subList(rootsBefore, roots.size())));
                }
                roots.addAll(elementsAtTheSharedNames(path, shared, standing, openedUnder,
                        placed.root()));
            }
        }
    }

    /**
     * The elements of a container every case of the sum at {@code sum} holds under a name they all
     * spread, opened at the name as values of their own.
     *
     * <p>A condition reads such an element at the name — {@code List.any(t -> t > 3, e.tags)} over
     * a sum whose cases all spread {@code tags} — and the reading of each case opens it only under
     * that case. What an element's rules say is written in the element's type and holds of every
     * element wherever the container stands, so where every case opened the same element as the
     * same type, it is opened at the name too, inside the container the name is; a term read there
     * is then one these rules name, and not one under nothing this behavior takes.
     *
     * <p>Only an element reached from the name by fields and containers. A narrowing below the
     * name is a case of a value the cases each hold, and opened at the name it would be every case
     * at once.
     *
     * @param openedUnder what the reading of each of {@code standing} opened, in the same order
     * @param outer       where the rules of the value the sum stands in were read
     */
    private static List<RuleRoot> elementsAtTheSharedNames(
            TermPath sum, List<String> shared, List<StructuralInspection.Branch> standing,
            List<List<RuleRoot>> openedUnder, TermPath outer) {
        if (shared.isEmpty() || standing.isEmpty()) {
            return List.of();
        }
        Map<TermPath, Type> agreed = null;
        for (int i = 0; i < standing.size(); i++) {
            TermPath narrowed = sum.refine(standing.get(i).refinement());
            Map<TermPath, Type> here = new LinkedHashMap<>();
            for (RuleRoot each : openedUnder.get(i)) {
                TermPath atTheName = each.opening() instanceof RootOpening.Inside
                        ? atTheName(each.at(), narrowed, sum, shared) : null;
                if (atTheName != null) {
                    here.putIfAbsent(atTheName, each.type());
                }
            }
            if (agreed == null) {
                agreed = here;
            } else {
                agreed.entrySet().removeIf(each -> !each.getValue().equals(here.get(each.getKey())));
            }
        }
        List<RuleRoot> out = new ArrayList<>();
        agreed.forEach((at, type) -> out.add(new RuleRoot(at, type,
                new RootOpening.Inside(outer, containerOf(at)))));
        return List.copyOf(out);
    }

    /**
     * {@code under}, a place below the case {@code narrowed} of the sum at {@code sum}, as the name
     * the sum's value reads it at — or null where it is reached by no name every case spreads, or
     * by a narrowing below one.
     */
    private static TermPath atTheName(TermPath under, TermPath narrowed, TermPath sum,
                                      List<String> shared) {
        if (!under.isAtOrUnder(narrowed) || under.steps().size() == narrowed.steps().size()) {
            return null;
        }
        List<TermPath.Step> below =
                under.steps().subList(narrowed.steps().size(), under.steps().size());
        if (!(below.getFirst() instanceof TermPath.Step.Field first)
                || !shared.contains(first.name())
                || below.stream().anyMatch(TermPath.Step.Refine.class::isInstance)) {
            return null;
        }
        return under.movedFrom(narrowed, sum);
    }

    /** The container an element opened at {@code element} is an element of: the path without the
     *  step into it. */
    private static TermPath containerOf(TermPath element) {
        return element.prefix(element.steps().size() - 1);
    }

    /**
     * One position inside a container: where it is, what stands there, and what the container
     * states of every element it holds.
     *
     * @param inherited what the rules of the value the container is in say of each element, which
     *                  is empty for a part that is no element of a sequence
     */
    private record Held(TermPath at, Type type, List<ElementGuarantee> inherited) {

        Held(TermPath at, Type type) {
            this(at, type, List.of());
        }
    }

    /**
     * The positions inside the container at {@code container}, opened.
     *
     * <p>Whichever parts of the container they are — what a list holds, a map's keys and its values
     * — they are opened the one way, and only the path and the type say which. So what is decided
     * about entering one, handing the rules to it and what its rules hold under is decided once for
     * all of them, and the rules are handed to every part entered in one handoff, since the ledger
     * keeps one per container.
     */
    private static void inside(List<Held> parts, TermPath container,
                               ExpansionTrace ancestry, RuleReadingContext reading,
                               TypeCardinality.Counts counted,
                               PlacedRules placed, List<Position> found, List<RuleRoot> roots,
                               RuleHandoffs handoffs, NameReach.Observed observed,
                               Gathered account, Reach reach, boolean stopped) {
        List<Held> entered = new ArrayList<>();
        List<Reach> ons = new ArrayList<>();
        for (Held part : parts) {
            Reach on = reach.into(part.at(), stopped);
            if (on.enters()) {
                entered.add(part);
                ons.add(on);
            }
        }
        if (entered.isEmpty()) {
            return;
        }
        // Not where the reading stopped here. What a demand reaches past a stop is reached by the
        // demand, and saying the rules were passed on would have the ledger record a recipient for
        // an obligation this reading never discharged.
        if (!stopped) {
            handoffs.passesTo(placed.root(), container, entered.stream().map(Held::at).toList());
        }
        // No clause crosses into what a container holds: what a clause of the value out here says is
        // written about the container, and what it holds is a value with a declaration of its own.
        // What does arrive is what such a clause states of every element, which is a fact about each
        // of them and is read as a rule of the element it holds of.
        for (int i = 0; i < entered.size(); i++) {
            takeTheRulesOver(placed.root(), container, entered.get(i).at(), entered.get(i).type(),
                    ancestry, reading, counted, found, roots, Set.of(), handoffs, observed, null,
                    new RootOpening.Inside(placed.root(), container), account, ons.get(i),
                    entered.get(i).inherited());
        }
    }

    /**
     * Say where the names the cases share stand, now that this case has been walked.
     *
     * <p>Asked of the positions this branch just produced, which is what keeps a crossing from
     * naming a position nobody made: a field deeper than this reading goes and a case it turned back
     * out of both leave the name with one place fewer to stand, and neither leaves a crossing to be
     * read as one.
     *
     * @param from  where the walk's positions began before this branch was walked, so that what is
     *              looked through is what this branch put there
     */
    private static void crossed(NameReach.Observed observed, SharedNames crossing,
                                List<Position> found, int from) {
        if (crossing.names().isEmpty()) {
            return;
        }
        TermPath at = crossing.sum();
        TermPath narrowed = at.refine(crossing.branch());
        List<Position> made = found.subList(from, found.size());
        for (String field : crossing.names()) {
            // What the value above calls this position, asked of the one thing that answers it —
            // which is what the reading of the position asks when a clause of that value is read
            // here. Worked out again, this would be a second statement of one relation, and a break
            // in either would leave the other answering as though nothing had happened: the rules
            // would stop arriving and the account would go on saying they had.
            TermPath stands = made.stream()
                    .map(Position::path)
                    .filter(each -> at.then(field).equals(crossing.outerPathOf(each)))
                    .findFirst().orElse(null);
            if (stands != null) {
                observed.crosses(at, field, crossing.branch(), stands);
                continue;
            }
            // Nowhere under this case, and the reading of the case is what says why. Asked of the
            // sum instead, there would be nothing to say: a sum is read whatever the depth, so its
            // silence would be read as the model putting no such field here.
            BlockReason.AboutThePosition why = whereItStopped(made, narrowed);
            if (why != null) {
                observed.doesNotStand(at, field, crossing.branch(), why);
            }
        }
    }

    /** What the reading of the case standing at {@code narrowed} was left with, or null where it was
     *  not left with anything — which is a case that was read to the end. */
    private static BlockReason.AboutThePosition whereItStopped(List<Position> made,
                                                               TermPath narrowed) {
        for (Position each : made) {
            if (each.path().equals(narrowed)
                    && each.structure() instanceof StructuralInspection.Retained retained
                    && retained.continuation()
                            instanceof StructuralInspection.Continuation.Blocked blocked) {
                return blocked.why();
            }
        }
        return null;
    }

    /**
     * Open a reading at a position the rules were passed to, and say that it took them.
     *
     * <p>The one way a reading of a value begins under another. What a case of a sum holds and what
     * a container holds are values with declarations of their own, and a clause is not written across
     * either boundary: what {@code Tag} says about itself is written in {@code Tag}, whether the
     * position is reached by narrowing an optional or by being one of however many a list holds. So
     * both cross here, and a shape this compiler learns to walk later is a shape whose rules are
     * read only if it comes through this too.
     *
     * <p>Taking the rules over is said here and not worked out afterwards from the readings that
     * exist. A reading opened under a position for some other reason is not one anybody handed
     * anything to, and letting it discharge the obligation would read the absence of a failure as
     * evidence that something was read (#1072).
     */
    private static void takeTheRulesOver(TermPath by, TermPath at, TermPath opened, Type type,
                                         ExpansionTrace ancestry, RuleReadingContext reading,
                                         TypeCardinality.Counts counted,
                                         List<Position> found, List<RuleRoot> roots,
                                         java.util.Set<Type> visited, RuleHandoffs handoffs,
                                         NameReach.Observed observed,
                                         PlacedRules.Reaching crossing, RootOpening opening,
                                         Gathered account, Reach reach,
                                         List<ElementGuarantee> inherited) {
        roots.add(new RuleRoot(opened, type, opening));
        // Said where a reading is actually opened, so that a case recorded as opened is one there
        // is somewhere to ask about. Said where the branch was chosen instead, a descent that turns
        // back at a value it has already been at would leave a case pointing at a reading nobody
        // made.
        if (opening instanceof RootOpening.Refined it) {
            observed.became(it.crossing().sum(), it.crossing().branch(), new CaseOutcome.Opened());
        }
        if (reach.handedOn()) {
            handoffs.accepts(by, at, opened);
        }
        PlacedRules rules = PlacedRules.of(opened, type, reading, crossing, inherited);
        // Said as the reading of this value is opened, so that what a build has to account for is
        // what the rules of the values it read actually placed.
        account.from(rules, reach);
        walk(opened, type, ancestry, reading, counted, rules, found, roots, visited,
                handoffs, observed, account, reach.alsoNaming(rules));
    }

    /**
     * One branch of a position, where the reading still owes it and something stands under it.
     *
     * <p><b>A narrowing takes no level.</b> {@code query@GlobalQuery.limit} is the same distance
     * from the parameter as {@code query.limit} is under a record parameter, because naming which
     * case a value turned out to be does not move into it. Counted as a level, the same field would
     * be measured or not according to whether an author wrote a sum around the record it is in.
     *
     * <p>And the rules under it are the case's. A clause is not written across a narrowing: what a
     * {@code GlobalQuery} says about its {@code tag} is written in {@code GlobalQuery}, so a new
     * root begins here and the reading of the sum's own value has nothing to say below it.
     */
    private static void walkBranch(StructuralInspection.Branch branch, TermPath by, TermPath path,
                                   ExpansionTrace ancestry, RuleReadingContext reading,
                                   TypeCardinality.Counts counted,
                                   List<Position> found, List<RuleRoot> roots,
                                   java.util.Set<Type> visited, RuleHandoffs handoffs,
                                   NameReach.Observed observed, PlacedRules.Reaching crossing,
                                   RootOpening opening,
                                   Gathered account, Reach reach) {
        // <b>A descent that costs no level stops only where it returns to a value it has already
        // been at without a step into one.</b> That is the whole of the rule, and what it is keyed
        // on is the value reached and never the narrowing taken: a narrowing is an edge and the
        // thing that has to terminate is a state, and the two agree only where the edge decides the
        // state. A case of a sum does decide it — the case names the type — and whether an optional
        // holds anything does not, so an `Option<Option<Int>>` read on the narrowing would be one
        // `Some` deep for ever after.
        //
        // Kept per branch of the walk and dropped at every step into a value, because a value met
        // under a field is one this walk has been nowhere near.
        //
        // And no reading is opened, so nothing takes the rules of this case over and the handoff
        // above stays standing. The rules were read where the value was first met, at a position
        // this walk already reported; saying they were read here as well would be one reading
        // discharging an obligation raised somewhere it never went.
        if (visited.contains(branch.under())) {
            // Where the descent stops, and nothing under this case was read. What is known about it
            // is nothing, which is not what the rules leaving nothing at it would be.
            observed.became(path, branch.refinement(), new CaseOutcome.NotWalked());
            return;
        }
        java.util.Set<Type> deeper = new java.util.LinkedHashSet<>(visited);
        deeper.add(branch.under());
        takeTheRulesOver(by, path, path.refine(branch.refinement()), branch.under(), ancestry,
                reading, counted, found, roots, deeper, handoffs, observed, crossing, opening,
                account, reach, List.of());
    }

    /**
     * The branches at which the reading of {@code position} still owes a row.
     *
     * <p>Said in the words a branch is in, through the one relating of the two
     * ({@link Refinement#of}). Matched on the kind of distinction here, a branch of a kind this
     * happened not to name would be a branch nothing owes and nothing walks.
     *
     * <p>Read once for every branch of the position, so each branch is found in one step rather than
     * by reading every case the position owes, which for a sum is as many as it has branches.
     */
    private static Set<Refinement> owed(Position position) {
        Set<Refinement> owed = new HashSet<>();
        for (Case each : position.obligationCases()) {
            Refinement refinement = Refinement.of(each);
            if (refinement != null) {
                owed.add(refinement);
            }
        }
        return owed;
    }

    /**
     * The reading of one position.
     *
     * <p>Which numbers it has and what its rules leave each of them are asked together because they
     * are one reading: the numbers come off the type, and every end an author placed is placed on
     * one of them.
     */
    private static Position read(ReadablePosition input, TermPath path, RuleReadingContext world,
                                 TypeCardinality.Counts counted, PlacedRules placed,
                                 StructuralInspection structure, List<Case> declared) {
        RuleReadingSource source = world.source();
        TypeView view = input.view();
        Type type = view.declared();
        Carrier carried =
                Carrier.ofValue(type, source.declarations());
        ValueName.Stdlib taken = NumericMeasures.takenOf(type, source.inners());
        // The ends the value this sits in places on this position, which its own type says nothing
        // about. Read beside the type's own rules and not after them: a clause naming one coordinate
        // and a constant places an end wherever it is written, so where the rule was written is not
        // what decides whether there is a line here (ADR-0090).
        List<FieldDomains.Placed> stated = placed.placedAt(path);
        // Where the reading that turns this type's clauses into constraints put an end on the
        // value. Read for the check below and for nothing else: what bounds the position is the
        // reading of the clauses as they are written ({@code boundsOn}), and a second answer about
        // the same clauses is one this would have to choose between rather than intersect.
        List<FieldDomains.Placed> constrained =
                DeclaredCoordinates.placedOnItsOwnValue(type, world);
        // And the ends the value's own conjuncts state that no comparison says: a rule about the
        // strings places no comparison, and a conjunct that placed no end can still move one.
        List<FieldDomains.Placed> movedHere = placed.ownEndsAt(path);
        RulesWithNoLine.Gathered found = new RulesWithNoLine.Gathered();
        // The numbers this position has, which its type settles and no rule votes on.
        List<NumberAt.OfWhatNumber> kinds = numbersOf(taken);
        // And every end placed here is on one of them, whichever reading found it. Nothing is filed
        // out: an end names the number it was placed on, and each of the bounds below takes the
        // ends that name its own.
        everyEndIsOnANumberOfThisPosition(kinds, constrained, path);
        everyEndIsOnANumberOfThisPosition(kinds, movedHere, path);
        everyEndIsOnANumberOfThisPosition(kinds, stated, path);
        // A value whose rules contradict has no positions to cover: every edge of every field of it
        // is a row nobody can write, which is not the same answer as a field nothing bounds.
        boolean nothingExists = placed.bounds().infeasible(placed.answers());
        // Which values the position may hold, and how much of what its rules say was read. The same
        // reading the numbers come from and a separate question of it: a rule can name the values a
        // position holds without stating where they stop, and one that states where they stop
        // without naming any of them.
        AdmissibleSet admitted =
                placed.admits(path, souther.compiler.check.TypeOps.base(type, source.inners()));
        List<PositionBounds> bounds = new ArrayList<>();
        for (NumberAt.OfWhatNumber kind : kinds) {
            bounds.add(boundsOn(kind, path, type, taken, world, counted, carried, placed,
                    movedHere, stated, nothingExists));
        }
        rulesWithoutALineAt(placed, path, type, source, found);
        // Everything left open about the rules of this position: what the accounting of the
        // declaration's clauses could not classify, and what this walk itself could not. The ones
        // nothing classified go into the gathering beside the findings, so that what the position's
        // rules came to is one value and a caller asking whether a reading stopped here has one
        // place to ask.
        List<StandingQuestion> exact = standingAt(placed, path, found);
        RulesWithNoLine noLine = found.found();
        List<RuleWithoutALine> withoutALine = noLine.reported();
        List<StandingQuestion> open = new ArrayList<>(noLine.unclassified());
        open.addAll(exact);

        // What the position's own distinctions are crossed with is what stands there, which is the
        // number those distinctions divide. A count taken of the position runs on another order,
        // and a case crossed with a range of it would be kept or refused by where a length falls.
        ReadingResult reading = crossed(declared, view,
                whatIsLeft(bounds, new NumericTerm.ValueOf(path)),
                admitted, source, noLine, nothingExists, type);
        return new ReadPosition(path, view, bounds, nothingExists,
                placed.projection(path), placed.everyValueLeftIsHeld(path), declared, reading,
                ObligationDomain.of(reading, declared), admitted, placed.orderedRegionAt(path),
                withoutALine,
                // And which of those rules the reading of ends is still owed an end of. The
                // finding above says what became of the rule here; this says the reading did not
                // run out, which nothing else at this position says once the walk that classifies
                // has stopped at the choice.
                //
                // Every one of them, whether or not a choice is answerable for it: which of the
                // two the finding above was written for is a question about what an author can do,
                // and the measure is asking whether the line was derived.
                placed.endsLeftOpenAt(path).stream()
                        .map(each -> new EndLeftOpen(each.rule(), each.byChoice() != null))
                        .toList(),
                // What the rules of this position leave open. Asked of the accounting rather than
                // read off the completeness beside it: one reading being short of a position's
                // rules is that reading's business, and a rule another reading took in is not a
                // rule left unread.
                //
                // And beside those, the rules nothing worked out the questions of, from both
                // readings that can leave one.
                open,
                // And whether the rules were reached at all, asked of the gathering that knows.
                // No question is raised where nothing was seen, so an empty list beside it would
                // say every rule was accounted for. Read off the reading's own reason instead, a
                // position carrying both a rule it could not read and a subtree it never entered
                // answered with the first and lost the second.
                //
                // Only this reading's own loss is known here. Whether a handing over was taken up
                // is the descent's to say, and it is added afterwards
                // ({@link #shortOfHandedOnRules}).
                placed.everyRuleReachedAt(path) ? java.util.Set.of()
                        : java.util.Set.of(new RulesLeftUnread.ClauseOfThisReadingWasUnread()),
                structure);
    }

    /**
     * What the position's declarations leave standing.
     *
     * <p>The type's own distinctions crossed with the rules, and where the type states none, the
     * values the rules name. Asked in this order rather than merged: what a type states is what the
     * position's values are, and a rule naming some of them divides what is left rather than
     * replacing it.
     *
     * <p>A type nothing could be read off answers neither, and says so: an empty reading and a
     * reading that could not be made read alike and are not the same claim.
     */
    private static ReadingResult crossed(List<Case> declared, TypeView view,
                                         NumericDomain.Bounds admissible, AdmissibleSet admitted,
                                         RuleReadingSource source,
                                         RulesWithNoLine found,
                                         boolean nothingExists, Type type) {
        BlockReason.AboutThePosition unreadable = Distinctions.unreadableAt(view);
        if (unreadable != null) {
            return new ReadingResult.Unsupported(unreadable);
        }
        BlockReason.RuleReadingStopped here = found.aReadingThatStopped();
        if (!declared.isEmpty()) {
            return Crossing.of(declared, view, admissible, admitted, source.declarations(), here);
        }
        // The values a rule named, where the type states no division. Not crossed with anything:
        // the reading that named them is the reading of the rules, and a value the rules single out
        // is one they admit. Nothing is read for a value whose own rules contradict — there is no
        // value of it for a rule to have named.
        List<Case> named = nothingExists ? List.of()
                : Distinctions.leftBy(declared, admitted, type, source.inners());
        BlockReason.ReadingStopReason why = admitted.whyPartial() != null
                ? Crossing.stopped(admitted.whyPartial()) : here;
        if (why != null) {
            return new ReadingResult.Partial(named, List.of(), why);
        }
        return admitted.alternativesNotSeparated()
                ? new ReadingResult.NotSeparated(named, List.of())
                : new ReadingResult.Complete(named, List.of());
    }

    /**
     * The numbers a position of a type counted by {@code taken} has.
     *
     * <p><b>The type's answer, and not the rules'.</b> What stands at the position is one of them
     * wherever the position is; the second is there where the type declares an operation that
     * counts its values. A rule is free to write about some further number of the place — what an
     * absolute value comes to, what two of its fields add up to — and none of those is a number the
     * position has: a measure of one would divide values this place does not hold.
     *
     * <p>Which is a qualification and never a choice. Both numbers are the position's whatever the
     * rules say about either, and a rule that placed an end on one of them has said which number it
     * is about — so there is nothing here to pick between, and a reader picking would be taking a
     * line the author can read away in favour of another.
     *
     * <p>What stands at the position comes first, so that a reader walking these meets the number
     * every position has before the one only some do.
     */
    private static List<NumberAt.OfWhatNumber> numbersOf(ValueName.Stdlib taken) {
        NumberAt.OfWhatNumber own = NumberAt.OfWhatNumber.OWN_VALUE;
        return taken == null ? List.of(own)
                : List.of(own, new NumberAt.OfWhatNumber.OfWhatAnOperationAnswers(taken,
                        TakenArguments.NONE, ValueTransformation.NONE));
    }

    /** What the rules leave one of a position's numbers, or null where the position has no such
     *  number. */
    private static NumericDomain.Bounds whatIsLeft(List<PositionBounds> bounds,
                                                   NumericTerm.FromOnePosition term) {
        for (PositionBounds each : bounds) {
            if (each.term().equals(term)) {
                return each.admissible();
            }
        }
        return null;
    }

    /**
     * What the rules leave one number of one position.
     *
     * <p>Every answer here is about {@code kind} and about no other number of the place. What its
     * conjuncts state, and what they moved that no comparison says — a rule about the strings at a
     * position leaves them running between two places and orders nothing. Each list holds ends of
     * every number, and each is asked for this one's; they are intersected, and every rule that put
     * an end where it is kept.
     *
     * <p><b>One reading of the type's own clauses, and it is the one that reaches the statements
     * inside them.</b> Reading each authored conjunct as one comparison answers about fewer of them
     * — it makes nothing of a conjunction written under a denial, and nothing of
     * {@code String.length(value) * 2 >= 4}, of a disequality that moves a floor or of an equality
     * stating both ends — and it names its ends by the conjunct, because the statements are where
     * it never went. Intersected with this one, its ends met these at the same value under a name
     * of a different grain, and the model owed two rows for one line.
     */
    private static PositionBounds boundsOn(NumberAt.OfWhatNumber kind, TermPath path, Type type,
                                           ValueName.Stdlib taken,
                                           RuleReadingContext world,
                                           TypeCardinality.Counts counted, Carrier carried,
                                           PlacedRules placed,
                                           List<FieldDomains.Placed> movedHere,
                                           List<FieldDomains.Placed> stated,
                                           boolean nothingExists) {
        RuleReadingSource source = world.source();
        NumericTerm.FromOnePosition term = switch (kind) {
            case NumberAt.OfWhatNumber.OfItsOwnValue _ -> new NumericTerm.ValueOf(path);
            case NumberAt.OfWhatNumber.OfWhatAnOperationAnswers answered ->
                    NumericTerm.TakenOf.of(taken, new ObservationSource(path, answered.from()),
                            TakenArguments.NONE, type, source.inners(), source.symbols());
            case NumberAt.OfWhatNumber.OfHowManyCodePointsAreIn count ->
                    NumericTerm.CodePointClassCount.of(path, count.counted(), count.through(),
                            type, source.inners());
            case NumberAt.OfWhatNumber.OfWhatItsCodePointsComeTo _ ->
                    NumericTerm.CodePointValueSum.of(path, type, source.inners());
            case NumberAt.OfWhatNumber.OfTheCodePointAt point ->
                    NumericTerm.CodePointAt.of(path, point.index(), type, source.inners());
            // No clause of a declaration states how often a value occurs among the elements
            // beside it, so none is read at a position here.
            case NumberAt.OfWhatNumber.OfItsMultiplicity _ -> throw new IllegalStateException(
                    "a clause of a declaration was read as a rule about how often the value at "
                            + path + " occurs");
            case NumberAt.OfWhatNumber.OfItsOccurrencesInEveryContainer _ ->
                    throw new IllegalStateException("a clause of a declaration was read as a rule"
                            + " about how often the value at " + path
                            + " occurs in every container");
            case NumberAt.OfWhatNumber.OfTheOccurrencesOfAKey asked ->
                    throw new IllegalStateException("a clause of a declaration was read as a rule"
                            + " about how often the value at " + path + " equals " + asked.key());
            // Nor what the elements of a key come to.
            case NumberAt.OfWhatNumber.OfTheExtremeOfItsKey extreme ->
                    throw new IllegalStateException("a clause of a declaration was read as a rule"
                            + " about " + extreme.spelledAt(path.toString()));
            // Nor which step of a coarser order the value falls in.
            case NumberAt.OfWhatNumber.OfTheWholeUnitsOf units ->
                    throw new IllegalStateException("a clause of a declaration was read as a rule"
                            + " about " + units.operation() + "(" + path + ")");
        };
        if (term == null) {
            throw new IllegalStateException(
                    "this reading has " + path + " counted by " + taken
                            + ", which is not what its type is counted by: " + Type.show(type));
        }
        Carrier on = carrierOn(kind, carried);
        DeclaredBounds.Bounds own = on == null ? null
                : DeclaredBounds.and(
                        DeclaredBounds.placed(movedHere, kind, on),
                        DeclaredBounds.placed(stated, kind, on));
        // A record's rule relates the numbers its fields hold, so it reaches the term that is one of
        // them and no other: a cap on a field says nothing about how long the string beside it is.
        //
        // Exhaustive, with no `default`. Whether a clause of the record reaches a number is asked
        // per kind of number, so one added is a question put here rather than an arm that takes
        // whichever answer it was not named in.
        NarrowedBounds projected = switch (term) {
            case NumericTerm.ValueOf _ -> placed.at(path);
            case NumericTerm.TakenOf _, NumericTerm.CodePointClassCount _,
                 NumericTerm.CodePointValueSum _, NumericTerm.CodePointAt _,
                 NumericTerm.WholeUnitsOf _ -> NarrowedBounds.NOTHING;
        };
        // Where a line is taken in to is asked of the rules alone: a program that stops working a
        // rule out past a number draws no line at it.
        NarrowedBounds statedEnds = term instanceof NumericTerm.ValueOf ? placed.statedAt(path)
                : NarrowedBounds.NOTHING;
        return new PositionBounds(term,
                // Two questions of one pair of readings, and they do not have one answer. What the
                // term's values can be is every rule about it intersected; where it is divided is
                // only where its own type draws a line, because a clause relating two fields is not
                // a partition of one.
                nothingExists ? null
                        : TypeBounds.admissible(own == null ? null : own.range(),
                                projected.bounds(), term, heldBy(kind, type,
                                        placed.keptApartAt(path), world, counted)),
                own, statedEnds, placed.statedLeftAt(path, kind),
                // Where the number actually stops, which the ends as written do not say: a clause
                // placing one at 0 beside a clause that takes the 0 away leaves a number whose
                // first value is 1. A line is drawn where the rules alone stop it, just above.
                placed.leftAt(path, kind), placed.runsLeftAt(path, kind));
    }

    /**
     * What holding things apart leaves {@code kind} of the position beyond what the number
     * guarantees itself, or null where it leaves nothing more.
     *
     * <p>How many a container holds, where what it holds apart has few enough values to say
     * ({@link TypeCardinality#mostItHoldsApart}). The count the type declares is the one a position
     * holding one has, so it is that number and no other this bounds.
     *
     * @param held what the rules of the value holding the position keep its elements apart at
     */
    private static NumericDomain.Bounds heldBy(NumberAt.OfWhatNumber kind, Type type,
                                               List<List<String>> held,
                                               RuleReadingContext world,
                                               TypeCardinality.Counts counted) {
        if (!(kind instanceof NumberAt.OfWhatNumber.OfWhatAnOperationAnswers)) {
            return null;
        }
        long most = TypeCardinality.mostItHoldsApart(type, held, world, counted);
        return most < 0 ? null
                : new NumericDomain.Bounds(null, Endpoint.inclusive(Count.of(most)));
    }

    /**
     * What the ends on that number are read on.
     *
     * <p>A count is a whole number whatever it counts, so nothing about the type decides how its
     * sizes are spaced; what stands at the position is read on whatever its own values are compared
     * on, which is nothing where nothing here compares them.
     */
    private static Carrier carrierOn(NumberAt.OfWhatNumber kind, Carrier carried) {
        return switch (kind) {
            case NumberAt.OfWhatNumber.OfItsOwnValue _ -> carried;
            case NumberAt.OfWhatNumber.OfWhatAnOperationAnswers _,
                 NumberAt.OfWhatNumber.OfHowManyCodePointsAreIn _,
                 NumberAt.OfWhatNumber.OfWhatItsCodePointsComeTo _,
                 NumberAt.OfWhatNumber.OfTheCodePointAt _,
                 NumberAt.OfWhatNumber.OfItsMultiplicity _,
                 NumberAt.OfWhatNumber.OfItsOccurrencesInEveryContainer _,
                 NumberAt.OfWhatNumber.OfTheOccurrencesOfAKey _ -> Carrier.WHOLE;
            // The steps a value falls in are counted on the order the operation answers, which is
            // the term's own orders to say (TermOrders.answered) and not a classification of the
            // kind: a date counts days where the date-time it falls on counts seconds.
            case NumberAt.OfWhatNumber.OfTheWholeUnitsOf steps -> throw new IllegalStateException(
                    "the steps " + steps.operation() + " counts are counted on the order it"
                            + " answers on, which a clause of a declaration does not name");
            // One of the values standing there, so on their order; one of their steps, on the
            // order the steps are counted on.
            case NumberAt.OfWhatNumber.OfTheExtremeOfItsKey extreme -> {
                if (extreme.through() != null) {
                    throw new IllegalStateException("the end of the steps "
                            + extreme.through() + " counts is counted on the order it answers on,"
                            + " which a clause of a declaration does not name");
                }
                yield carried;
            }
        };
    }

    /**
     * That every end placed here is on a number this position has.
     *
     * <p>Not a fact about the model and nothing an author can act on: the two sides are one
     * question asked twice of the same type. Which numbers a position has is
     * {@link NumericMeasures#takenOf} of the type at the path, and the operation an end names is
     * that same answer, recorded where the clause was read. So an end on some other number is the
     * two readings having parted, and there is nothing to report about it because no model reaches
     * it — checked here, where both are in hand, rather than left as an end that quietly bounds
     * nothing.
     */
    private static void everyEndIsOnANumberOfThisPosition(List<NumberAt.OfWhatNumber> numbers,
                                                          List<FieldDomains.Placed> ends,
                                                          TermPath path) {
        for (FieldDomains.Placed each : ends) {
            if (!numbers.contains(each.at().of())) {
                throw new IllegalStateException(path + " has the numbers " + numbers
                        + ", and a rule placed an end on " + each.at().of()
                        + "; the reading of what a position is counted by and the reading of what a"
                        + " clause counted disagree");
            }
        }
    }

    /**
     * The number one rule of a declaration is about, as a finding names it.
     *
     * <p><b>The rule's own answer and not this reading's.</b> Which number a position is measured
     * at and which number a rule is about are two questions, and they coincide only while a
     * position has at most one number taken of it. Answered with the term this reading chose for
     * the position, a rule about one operation's number would be filed at another's the day a
     * second is taken of the same place — which is the identity this coordinate exists to keep.
     *
     * <p>The operation comes from the clause's reading, which recorded it against the count, and
     * the path from this one. Neither can name the term alone: a path is held there as a spelling,
     * and one parsed back out of a spelling is a path this compiler made up.
     *
     * <p>No falling back to the position. A rule with an operation beside it is a rule about that
     * operation's number, so a term that cannot be built from the two is the reading of the clause
     * and the reading of the position disagreeing about what stands here — which is this compiler
     * contradicting itself rather than something the model left out.
     */
    private static FilingCoordinate filedAt(TermPath path, NumberAt<RuleKey> at,
                                            Type type, RuleReadingSource source) {
        return FilingCoordinate.of(termAt(path, at, type, source));
    }

    /**
     * The number a coordinate of a declaration's own reading names, in this input's vocabulary.
     *
     * <p><b>The one crossing.</b> The operation comes from that reading, which recorded it against
     * the count, and the path from this one — and neither names the term alone: a path is held over
     * there as a key relative to the value the clauses are written on, and one parsed back out of a
     * spelling is a path this compiler made up.
     *
     * <p>Shared by the two things that cross here, a finding about a rule and a question a rule
     * raised, because it is one crossing and not a repetition. Written at each of them, the two
     * would be free to differ by a round of edits, and what they disagreed about would be which
     * number a rule is about.
     *
     * <p><b>One arm per kind of coordinate, and no falling back to the position.</b> A coordinate
     * this does not classify is not one measured by its own values; written as a test for the
     * operation with the position as the other answer, a kind added later would arrive here as a
     * term about something the model never wrote, and the reading of it would be applied to
     * whatever stood at the path.
     */
    private static NumericTerm termAt(TermPath path, NumberAt<RuleKey> at,
                                      Type type, RuleReadingSource source) {
        return switch (at.of()) {
            case NumberAt.OfWhatNumber.OfItsOwnValue _ -> new NumericTerm.ValueOf(path);
            case NumberAt.OfWhatNumber.OfWhatAnOperationAnswers answered ->
                    takenBy(answered.operation(),
                            new ObservationSource(path, answered.from()), type, source);
            case NumberAt.OfWhatNumber.OfHowManyCodePointsAreIn count -> {
                NumericTerm.CodePointClassCount counted = NumericTerm.CodePointClassCount.of(path,
                        count.counted(), count.through(), type, source.inners());
                if (counted == null) {
                    throw new IllegalStateException("a count of the code points of `" + path
                            + "` was asked for, and what stands there is no string");
                }
                yield counted;
            }
            case NumberAt.OfWhatNumber.OfWhatItsCodePointsComeTo _ -> {
                NumericTerm.CodePointValueSum summed =
                        NumericTerm.CodePointValueSum.of(path, type, source.inners());
                if (summed == null) {
                    throw new IllegalStateException("what the code points of `" + path
                            + "` come to was asked for, and what stands there is no string");
                }
                yield summed;
            }
            case NumberAt.OfWhatNumber.OfTheCodePointAt point -> {
                NumericTerm.CodePointAt one = NumericTerm.CodePointAt.of(path, point.index(),
                        type, source.inners());
                if (one == null) {
                    throw new IllegalStateException("a code point of `" + path + "` was asked"
                            + " for, and what stands there is no string");
                }
                yield one;
            }
            case NumberAt.OfWhatNumber.OfTheWholeUnitsOf units -> {
                NumericTerm.WholeUnitsOf steps = NumericTerm.WholeUnitsOf.of(
                        (ValueName.Stdlib) units.operation(), path, type, source.inners(),
                        source.declarations());
                if (steps == null) {
                    throw new IllegalStateException("the steps " + units.operation() + " counts of `"
                            + path + "` were asked for, and what stands there is not what it counts");
                }
                yield steps;
            }
            case NumberAt.OfWhatNumber.OfItsMultiplicity _ -> {
                List<TermPath> holding = path.containersHoldingIt();
                NumericTerm.Multiplicity multiplicity = holding.isEmpty() ? null
                        : NumericTerm.Multiplicity.of(holding.getLast(), path);
                if (multiplicity == null) {
                    throw new IllegalStateException("the multiplicity of `" + path + "` was asked"
                            + " for, and nothing holds it as an element");
                }
                yield multiplicity;
            }
            case NumberAt.OfWhatNumber.OfItsOccurrencesInEveryContainer _ -> {
                NumericTerm.OccurrencesOfItsValue occurrences = NumericTerm.OccurrencesOfItsValue.of(
                        RunSource.overEveryOccurrenceAt(path) instanceof
                                RunSource.FlattenedOccurrences flat ? flat : null);
                if (occurrences == null) {
                    throw new IllegalStateException("how often `" + path + "` occurs in every"
                            + " container was asked for, and it stands inside fewer than two");
                }
                yield occurrences;
            }
            case NumberAt.OfWhatNumber.OfTheOccurrencesOfAKey asked ->
                    throw new IllegalStateException("how often the value at " + path + " equals "
                            + asked.key() + " was asked for by name, and no declaration names it");
            case NumberAt.OfWhatNumber.OfTheExtremeOfItsKey extremeOf -> {
                NumericTerm.WholeUnitsOf steps = extremeOf.through() == null ? null
                        : NumericTerm.WholeUnitsOf.of((ValueName.Stdlib) extremeOf.through(), path,
                                type, source.inners(), source.declarations());
                NumericTerm.ExtremeOfItsKey extreme = extremeOf.through() != null && steps == null
                        ? null : NumericTerm.ExtremeOfItsKey.ofTheValueAt(path, extremeOf.key(),
                                extremeOf.extreme(), steps);
                if (extreme == null) {
                    throw new IllegalStateException(extremeOf.spelledAt(path.toString())
                            + " was asked for, and nothing holds `" + path + "` as an element");
                }
                yield extreme;
            }
        };
    }

    /**
     * The term for what {@code by} answers of what stands at {@code path}.
     *
     * <p>Both refusals are this compiler contradicting itself rather than something the model left
     * out, which is why neither is an answer a caller can act on.
     */
    private static NumericTerm takenBy(ValueName by, ObservationSource of, Type type,
                                       RuleReadingSource source) {
        TermPath path = of.position();
        // The operation a count is taken by is one the library declares, which is what the reading
        // that recorded the count went to. Anything else here is that reading and this one holding
        // different ideas of what an operation is.
        if (!(by instanceof ValueName.Stdlib operation)) {
            throw new IllegalStateException("a clause of `" + path + "` was read as a rule about `"
                    + by + "`, which is not an operation a number is taken by");
        }
        NumericTerm.TakenOf taken = NumericTerm.TakenOf.of(operation, of, TakenArguments.NONE,
                type, source.inners(), source.symbols());
        if (taken == null) {
            throw new IllegalStateException("a clause of `" + path + "` was read as a rule about `"
                    + by + "`, and that takes no number of what stands there");
        }
        return taken;
    }

    /**
     * What the rules of this position leave open, in this input's vocabulary.
     *
     * <p>The questions crossed here, where the root the walk started at and the type standing at
     * the position both are. The reading that raised them knows its positions by a key relative to
     * the value its clauses are written on; what everything past here compares is a term path.
     * Which number of a position a question is about crosses unchanged — it is a resolved name, and
     * no capability of either side is asked about it.
     *
     * <p><b>And the rules nothing classified, which cross without any of that.</b> What such a rule
     * raises is the part that was not read, so there is no subject to translate and none is made:
     * the place crosses as where a reader is sent to look, which is not what the rule is about.
     *
     * <p>From both readings that can leave one. The accounting says what the declaration's clauses
     * left undecided; this walk says what it could not decide itself, which no accounting has —
     * which of a position's numbers it is measured at is settled here. Taken from the accounting
     * alone, a position both of whose coordinates are spoken for came back with nothing standing at
     * it and its measures closed over a rule this compiler could not use.
     *
     * <p>The questions nothing classified are put into the gathering and the rest are returned, so
     * that everything saying a reading stopped here is in one value. Kept in a list of its own
     * beside it, a caller asking what stopped had two places to ask and answered from whichever it
     * had in hand.
     */
    private static List<StandingQuestion> standingAt(PlacedRules placed, TermPath path,
                                                     RulesWithNoLine.Gathered found) {
        List<StandingQuestion> out = new ArrayList<>();
        for (PlacedRules.RuleUnclassifiedAt each : placed.unclassified(path)) {
            // One question per thing that stopped it. A published question carries one reason, and
            // a classification can have been stopped by more than one — a clause read a branch at a
            // time is stopped by whatever stopped each branch — so they are asked as the several
            // questions they are rather than one of them standing for the rest.
            // And one for each call the arithmetic stopped at for it: two calls that stop one rule
            // at one place are two things to look at.
            each.at().why().forEach(why ->
                    each.sentTo(why).forEach(sentTo ->
                            found.asked(StandingQuestion.BoundaryUndetermined.of(each.cited(),
                                    ModelOccurrences.NONE, FilingCoordinate.at(path), sentTo,
                                    why))));
        }
        for (souther.compiler.check.RuleAccounting.Unanswered each : placed.unanswered(path)) {
            out.add(StandingQuestion.Exact.of(each.cited(),
                    switch (each.owed()) {
                        case souther.compiler.check.Owed.AdmittedValues _ ->
                                new InputQuestion.AboutAPosition(path);
                        // The place and nothing else. Which number of it the rule is about is the
                        // same value on both sides, so the crossing cannot lose it and cannot fail
                        // to make it: a question about a number this compiler could not read is
                        // asked here exactly as one it could.
                        case souther.compiler.check.Owed.Boundary it ->
                                new InputQuestion.AboutANumber(it.on().at(path));
                    },
                    // What the reading that would have answered was short of, in this compiler's
                    // own terms. The crossing is where the two readings' vocabularies become one:
                    // out here a reader is owed what was missing, and which reading was asked is
                    // provenance a document has no business writing a different word for.
                    each.why().stopped()));
        }
        return List.copyOf(out);
    }

    /**
     * The rules saying where this position's values stop that nothing turned into an end.
     *
     * <p>The invariant's half of what a {@code guard}'s comparison is asked. Both draw lines
     * (ADR-0090) and both can be written in a form this does not read, and only one of them was
     * saying so — a bound it dropped left the position looking like one no rule bounds, which is
     * what the declaration above it denies.
     *
     * <p>Read off the one reading that draws lines from clauses ({@link FieldDomains#noLineAt}) and
     * not walked again here. A second walk over the position's own type answered for the clauses
     * written on it and knew nothing of the clauses written on the value it sits in, so a record's
     * rule about one of its fields was dropped in silence; and where both had something to say
     * about one clause, the report printed two causes for it.
     *
     * <p>One finding per rule, as a {@code guard}'s comparison is. Two clauses stopped by the same
     * limit at one position are two things for a reader to lift and are two findings: which clause
     * to rewrite is what an author acts on, and a position is not it. Kept per reason, the second
     * of them was dropped as a repeat of the first.
     */
    private static void rulesWithoutALineAt(PlacedRules placed, TermPath path, Type type,
                                            RuleReadingSource source,
                                            RulesWithNoLine.Gathered out) {
        for (FieldDomains.NoLine each : placed.noLineAt(path)) {
            // The rule the reading of ends was holding when it gave up, carried rather than left
            // behind. It is a clause of an invariant, so it has a name and the handle is that name.
            //
            // At the number that rule is about, which the rule itself says. Nothing is missing here
            // for the position to stand in for: a clause was read far enough to be about one number
            // or the other, and it is only the line that nothing came of.
            out.add(new RuleCitation.Named(each.part().rule()),
                    filedAt(path, each.at(), type, source),
                    each.sentTo(),
                    each.why());
        }
        // And the rules whose end here a choice in them left open. Beside the walk's own findings
        // and not among them: that walk stops at a choice, so a comparison written under one is a
        // rule it never had in hand, and what became of it is what the reading of ends said once
        // the branches were settled.
        //
        // Only where a choice is answerable, because that is what this sentence says. An end left
        // open with no choice behind it is left open all the same, and what it leaves the measure
        // short of is said where the measure is; said here, an author would be sent to a branch
        // their own rule does not have.
        for (FieldDomains.EndLeftOpen each : placed.endsLeftOpenAt(path)) {
            if (each.byChoice() == null) {
                continue;
            }
            // With the part the choice is written in, which is where a reader goes: the parts
            // beside it read perfectly well and what they act on is inside this one. Two parts of
            // one clause agree about everything else, so this is the whole of what keeps them two
            // entries.
            out.add(new RuleCitation.Named(each.rule()),
                    filedAt(path, each.at(), type, source),
                    each.byChoice().sentTo(),
                    new BlockReason.EndLeftOpenByAChoice());
        }
    }

}
