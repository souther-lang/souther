package souther.compiler.check;

import souther.compiler.values.AdmissibleValues;
import souther.compiler.values.StringFacts;
import souther.compiler.values.StringMachineAnswers;
import souther.compiler.values.Allowance;
import souther.compiler.values.ConjoinedAdmissibleValues;
import souther.compiler.values.StoppedReading;
import souther.compiler.values.UnreadReason;
import souther.compiler.ast.Hir;
import souther.compiler.check.Combinators.Handed;
import souther.compiler.check.PathEngine.Entered;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumberSpace;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Rel;
import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.core.Evaluated;
import souther.compiler.coverage.Arrivals;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.DiagnosticPlace;
import souther.compiler.diag.SourcePos;
import souther.compiler.inputs.BlockReason;
import souther.compiler.inputs.ChoiceToLift;
import souther.compiler.inputs.RuleSite;
import souther.compiler.inputs.WhatARelationLeavesUndivided;
import souther.compiler.types.BindingId;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ReachName;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;
import souther.compiler.values.TextExtent;
import souther.compiler.values.ValueSet;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.SequencedMap;
import java.util.SequencedSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The intraprocedural invariant-discharge check (spec §invariant-discharge). It walks a behavior's
 * body threading what holds where it stands ({@link Known}), seeded from the input types'
 * invariants and refined along each {@code guard}/{@code if} guard (a {@code guard} is already an
 * {@code if} here). At every construction whose invariant it can carry, it asks whether what is known
 * there <em>discharges</em> it, or refutes it. A construction proven to violate its invariant on a
 * reachable path is a compile error (the path-sensitive generalization of the constant check
 * {@code Amount(-5)}); one it cannot prove is a warning (a possible abort — see below for what an
 * author answers it with). An invariant naming something it cannot name is left opaque (no
 * diagnostic; the run-time check stays), so every flagged construction is one whose clauses could be
 * read at the values it is being given.
 *
 * <p>What an author answers that warning with is one modelling question and not a list of moves:
 * whether the inputs the construction fails for are inputs the behavior takes. Where they are, the
 * failure is a business one and is written as a branch — by a guard, or by attempting the
 * construction, which is the same answer with the invariant written once instead of twice
 * (ADR-0070). Where they are not, the relation belongs to a data that owns it, and that data need
 * not already exist: a relation between two parameters belongs to no input, so writing it means
 * introducing the input that holds them both. Leaving the construction as written leaves the
 * warning unanswered — the run-time check still stands there, as it stands under every
 * construction, but standing is not an answer to what this check reported.
 *
 * <p>A violation is reported in the terms it was reached in, and no stronger: {@link Known} carries
 * beside itself the reading with nothing a condition on the path settled, and a clause that reading
 * already refutes is one the construction fails wherever it is written. Which of the things known
 * here settled the rest is not asked — nothing records what a refutation used, so a violation the
 * values alone do not settle is said that way and not blamed on a guard.
 *
 * <p>What it reads is Core: the body in the representation the rules are written at
 * ({@link InliningPolicy#DISCHARGE}), typed by the checker like any other, and each declaration's
 * invariant typed the same way against the fields it is written over. A clause is then read at a
 * construction by putting the value each field is being given where that field is read — one
 * expression in one representation, so what a clause says and what the body says meet as terms
 * rather than as two spellings that have to be kept agreeing.
 *
 * <p>Which value a fact is about is the binding a name was answered with ({@link Location}), so a
 * body that binds one spelling twice states two things and nothing has to be forgotten when it does.
 *
 * <p>What is here is the walk: where to look, what is known where, and what to say about a
 * construction. What it looks <em>with</em> is beside it — {@link DischargeRules} for what the
 * language's operations keep, {@link Clauses} for a declaration's invariant read at a value,
 * {@link Terms} for where a value is and what can be said of it, {@link Predicates} for what a clause
 * owes and what a guard settles. Each of those is a question with one answer, and the walk is what
 * asks them in order.
 *
 * <p>The walk mirrors {@link TotalityChecker}: a {@code switch} over {@link Core} threading an
 * immutable environment. It falls open on the limits it has named — a clause it cannot type, a call
 * its expansion left standing that it has no signature for ({@link SecondaryClauseReading}) — so a
 * limit of this analysis can never reject a valid program. It falls open on nothing else. A failure
 * nobody named a limit is this compiler disagreeing with itself, and swallowing one produces a
 * behavior with no findings, which is what a behavior whose invariants all discharge produces.
 */
public final class InvariantChecker {

    /**
     * What one analysis came to.
     *
     * <p>{@code status} is not about the model. It says whether an analysis ran: one that never had
     * a representation to read produces exactly what one that read everything and found nothing
     * produces, and a consumer reading only the two lists cannot tell them apart. Production does
     * not need to — the run-time check is the backstop either way — but a test asserting that a
     * construction is discharged is asserting something about an analysis that ran, and without this
     * it would pass just as well on one that did not.
     */
    record Findings(List<CompileException> errors, List<InvariantFinding> warnings, Status status,
                    DeparturesNoRunTakes departures, ConstructionsShownToHold shownToHold) {

        /** What an analysis that was never run has to say, which is nothing and says so. A caller
         *  without the representation this reads takes this rather than running the analysis over
         *  an empty one — the same findings, and the opposite claim about the module. */
        static Findings notRun() {
            return new Findings(List.of(), List.of(), Status.ABANDONED, DeparturesNoRunTakes.NONE,
                    ConstructionsShownToHold.NONE);
        }
    }

    /**
     * Whether an analysis ran at all. {@code ABANDONED} is a body there was no representation of,
     * which is not analyzed rather than analyzed and found to hold nothing.
     *
     * <p>Not the same question as whether every clause was read. A clause this reading stopped on
     * comes back {@link TypedClause.Stopped} and the walk goes on to the next one, so a run can be
     * {@code COMPLETE} and still have met a limit; what it met is recorded where it was met
     * ({@link #gaveUp}), and what a construction was left owing is the reading's own answer.
     */
    enum Status { COMPLETE, ABANDONED }

    /** One analysis that stopped, and the limit it stopped on. */
    record GaveUp(String where, WhatTheCheckCannotRead why) {}

    /**
     * Where a test in this package reads the analyses that fell over, and null everywhere else.
     *
     * <p>Beside {@link #WATCHING} and for the same reason. Stopping is silent by design: what keeps
     * this check from ever rejecting a valid program also keeps it from saying it stopped. A body
     * with no discharge to run is not recorded here — there was nothing to stop on — so what lands
     * here is only the limits this reading actually met.
     */
    static List<GaveUp> GAVE_UP;

    /**
     * One construction and what this check found on it: the verdict on the invariant, and the names
     * it could have written out on either side of it.
     *
     * <p>The whole judgment and not the verdict alone, so that a test can hold the two apart. What a
     * clause with no name costs is a name and not a judgment, and read from a rendered warning that
     * difference is only visible where the wording changes.
     */
    record Said(String type, SourcePos pos, Judgment judgment) {

        Verdict verdict() {
            return judgment.verdict();
        }
    }

    /**
     * Where a test in this package reads the verdicts a check reached, and null everywhere else.
     *
     * <p>What the check <em>says</em> is its findings, and a verdict is not one of them: two of the
     * four are silent, and which of those two a construction came out as is exactly what no
     * diagnostic reports. A test holding that difference has nowhere else to read it, and a
     * distinction nothing can read is one that stops being true without anything failing.
     */
    static List<Said> WATCHING;

    /** One case split this walk decided about: how many times a reading of the body had already been
     * copied where the split stood, how many arms it has, and whether it was opened. */
    record Opening(int factor, int width, boolean opened) {}

    /**
     * Where a test in this package reads how far the splits down a path were opened, and null
     * everywhere else.
     *
     * <p>Beside {@link #WATCHING} and for the same reason, which this rule ran into rather than
     * being written for. How far splits are opened says nothing on its own: a split left unopened
     * leaves a value the reading has to bound some other way, and where another way answers — the
     * arms of a choice, taken together ({@link Derivation.Chosen}) — the construction over it is
     * discharged exactly as it is where the split was opened. So a test reading a warning was
     * reading the two together, and the day a second route bounded the same value it stopped
     * observing the bound at all.
     */
    static List<Opening> OPENING;

    /** One opened split: how many binders it stood inside, and whether what it handed its
     * continuation is the state that was read inside them. */
    record Carried(int binders, boolean handedOnWhatWasReadInside) {}

    /**
     * Where a test in this package reads what an opened split handed the expression it stands in,
     * one entry per split opened, and null everywhere else.
     *
     * <p>Beside {@link #OPENING} and for the reason that one gives. A split standing inside binders
     * is read inside them, and what it settles there is stated where the continuation is not — so
     * what may be handed on is that something leaves and not what was found. No diagnostic says
     * this: the facts that differ are about the binders themselves, which a continuation outside
     * cannot name, so nothing downstream reads them either way. What a reading of a warning would
     * be reading is whether some other route happened to establish the same thing.
     */
    static List<Carried> CARRIED;

    /**
     * What this check reads: one behavior's body and the invariants of the types around it, both in
     * the representation the rules are written at ({@link InliningPolicy#DISCHARGE}) rather than the
     * one the backend emits from.
     *
     * <p>{@code rules} says where the declarations' clauses are answered from, asked by a
     * declaration's address. Where the declaration was written decides nothing about what is read
     * of it: one this module wrote, one a module compiled beside it wrote, and one published as
     * classes and read back by this front end (spec §published-modules) all come back as what their
     * own module expanded, and a construction of any of them comes to the same verdict (spec
     * §invariant-discharge-representation).
     *
     * <p>What it may answer instead is that a declaration's clauses could not be worked out at all.
     * That is a rule this check did not reach and is recorded as one; it is never read as a
     * declaration with no rules, which is the same empty list and the opposite fact.
     *
     * <p>The scope those clauses mean something in is the source's, and is what this check reads
     * every name in. One value and not a scope beside a lookup, so that what is read and what a
     * reading made here is filed under cannot come from two places.
     */
    public record Source(Hir.Expr body, ElementProvenance elements, RuleReadingContext reading,
                         Map<ValueName.Behavior, AssumedContract> contracts,
                         SequencedMap<ReachName.Declaration, Template> templates) {

        public Source {
            contracts = Map.copyOf(contracts);
            templates = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(templates));
        }
    }

    /**
     * What a value means as the analysis reads it: its body as the checker typed it, with what its
     * expansion said of the elements of the bindings that body writes.
     *
     * <p>One of these for each value the body builds, and for each value those build in turn. Its
     * bindings are its own, so what is said of them is said of no other body's. Typed once for the
     * value, whichever bodies build it: it is the meaning of a value that takes nothing.
     */
    public record Template(Core body, ElementProvenance elements) { }

    /**
     * How far the splits down one path are opened, which this walk holds itself to and does not own.
     *
     * <p>{@link ContextMultiplicity} owns it, because the walk over a region is not the only reader
     * that copies a reading by opening a split, and a limit belonging to one of them would say
     * nothing to the other. What this walk copies is a reading of the body; what the reading of a
     * derived value copies is an evaluation of the recipes. Different work, one way of multiplying
     * it, and it is the multiplying that is bounded.
     */
    private static final ContextMultiplicity ONE_READING = ContextMultiplicity.ofOneReading();


    /** The rules this check reads a program by: entering a binding, taking a condition as holding,
     * and reading what a type guarantees. Held apart from the check ({@link PathEngine}) because the
     * question they add up to — can anything stand here — has more than this one reader, and a
     * second walk deriving it again would be a second set of rules. */
    private final PathEngine engine;
    /** The declarations' invariants, typed where they are declared and read where a value is built. */
    private final Clauses clauses;
    /** Where a value is, what it is called, and what can be said of it. */
    private final Terms terms;
    /** What a clause owes and what a guard settles. */
    private final Predicates predicates;
    /** Whether an evaluation can answer, which is what decides that a continuation is reached. */
    private final PathCompletion completion;
    /**
     * The answers for the one declaration this check is seeding, where it is seeding one: what a
     * plan of it admits where somebody made that already, and where the strings a set holds stop.
     *
     * <p>A declaration is read again for every conjunct whose contribution to an end has to be
     * worked out by asking what the rules leave without it, and each of those readings meets the
     * same sets. Where a set stops does not turn on which reading is asking, so it is not this
     * reading's to keep: it is asked of these, which answer from what the store keeps for the
     * declaration, from what the revision has worked out about the sets themselves, and walk what
     * neither of them has.
     */
    private StringMachineAnswers answers;
    private final List<CompileException> errors = new ArrayList<>();
    private final List<InvariantFinding> warnings = new ArrayList<>();
    /** Each copy of an attempt read, with each departure as whether no reading of it found a run
     *  taking it. */
    private final Map<ConstructOccurrence, List<Boolean>> departures = new LinkedHashMap<>();
    /** What each construction read came out as, by the node itself. */
    private final Map<Core, Verdict> verdicts = new IdentityHashMap<>();
    /** Each copy of a construction read, as whether every reading of it proved every clause. */
    private final Map<ConstructionsShownToHold.Copy, Boolean> proved = new LinkedHashMap<>();

    /** What each value the body builds comes to. */
    private final ValueTemplates templates;

    /** Whether a run comes back from each template this has read, by the tree that is the template.
     *  A value means the same wherever it is built, so what is owed inside it is owed once, and
     *  whether it answers is one fact for every build of it. */
    private final Map<Core, Boolean> templateAnswers = new IdentityHashMap<>();

    private InvariantChecker(RuleReadingContext reading) {
        this(reading, Map.of());
    }

    private InvariantChecker(RuleReadingContext reading,
                             Map<ValueName.Behavior, AssumedContract> contracts) {
        this(reading, contracts, ValueTemplates.NONE);
    }

    private InvariantChecker(RuleReadingContext reading,
                             Map<ValueName.Behavior, AssumedContract> contracts,
                             ValueTemplates templates) {
        this.templates = templates;
        this.engine = new PathEngine(reading, contracts, Terms.Of.THE_DISCHARGE_TREE, templates);
        // Borrowing nothing, since no declaration is being seeded yet, and knowing what the
        // revision knows: where a set stops is the same answer whoever met it.
        this.answers = StringMachineAnswers.unborrowed(reading.readings().revision());
        // Named here because this check reads them directly and often. They are the engine's, not a
        // second copy: one engine builds them once and everything below sees those.
        this.clauses = engine.clauses();
        this.terms = engine.terms();
        this.predicates = engine.predicates();
        this.completion = new PathCompletion(this.terms, this.predicates);
    }

    /**
     * How a clause of {@code data}'s invariant can be discharged, read on its own — the construction
     * is assumed to name what it is given, so what is left is the clause's own shape. {@code at} is
     * where the clause is written, which is the pre-expansion position; {@code clause} is that clause
     * in the representation the check reads.
     */
    public static ClauseDischarge capabilityOf(ClausesForDischarge.ClauseReading clause,
                                               TypeSymbol.AtModule named,
                                               RuleReadingContext reading) {
        InvariantChecker c = new InvariantChecker(reading);
        // Read over the declaration's own fields, each standing for itself: a construction hands one
        // value per field, so a clause naming a field names something wherever it is built. These
        // stand for a value rather than holding one, so they are entered as locations and nothing is
        // seeded of them — what a clause owes is the question, and answering it here would be
        // assuming it.
        return c.capabilityOf(clause,
                _ -> c.clauses.typed(clause.asExpanded(), named),
                Denotations.none().locations(c.clauses.bindingsOf(named).values(),
                        c.terms::placeSubject, c.terms::placeTerm),
                named.name());
    }

    /**
     * How a statement of the model can be discharged, read on its own: what the check can make of it
     * where the names in it stand for themselves.
     *
     * <p>Not a question about invariants. A data's clause and a behavior's rule are the same
     * expression fragment read the same way, and what tells them apart — which names stand for what,
     * and where those names come from — is settled by {@code locations} before this is asked. Held
     * here because the answer is what this check can read, and a second reader working that out from
     * the outside would be deciding it by what it happened to manage.
     *
     * <p>One answer, and the answer has a shape. What is written as one thing can be read as several
     * — a rule that names a helper is one thing to its author and is whatever that helper states to
     * this — so the answer may hold several {@link RequiredPart}s, every one of which has to be
     * established, and a part may admit several {@link StaticRoute}s, any one of which establishes
     * it. Flattened into one set of readings, a clause needing a bound in one part and a term in
     * another said that either guard discharges it, and the half an author did not pick is the one
     * they are about to be surprised by.
     *
     * <p>Where the answers are said is the clause's and is not passed in. A position that can be
     * passed can be passed from the wrong tree — which is what an expansion of the clause is, and
     * what every reader of this had to be told not to take it from. Handed the clause itself, there
     * is nothing left to get wrong: it says where it was written and what it comes to, and the two
     * were made together ({@link ClausesForDischarge}).
     *
     * @param conjunct the conjunct, as written and as this check reads it
     * @param locations the names it may read, each standing for itself
     * @param reading the world the rule is read in — the symbols that type the form here and the
     *                invariants it may reach, what the reading may spend where it does not finish,
     *                and where it borrows what has already been made of a declaration. Handed over
     *                whole rather than assembled by each reader
     * @param describing what is being read, for the record a fail-open leaves behind
     */
    static ClauseDischarge capabilityOf(StatedContract.Conjunct conjunct,
                                        Denotations locations, RuleReadingContext reading,
                                        String describing) {
        return new InvariantChecker(reading)
                .capabilityOf(conjunct.stated(), conjunct.at(), locations, describing);
    }

    /** What turns the read form of a clause into the tree this check walks, which is the reader's to
     * say: a declaration's clause is typed over its fields and a behavior's rule over its signature. */
    @FunctionalInterface
    interface Typing {
        TypedClause type(Hir.Expr read);
    }

    /**
     * What the reading made of {@code clause}, over the tree its reader types it into.
     *
     * <p>The typing is total. What a clause can stop this reading on is settled where the clause is
     * typed ({@link SecondaryClauseReading}) and arrives as {@link TypedClause.Stopped}; the reading
     * below reaches {@link CapabilityResult.AnalysisStopped} from that answer. A clause that could
     * not be typed is not a clause found to be outside the fragment: being inside it is what was
     * never asked.
     */
    private ClauseDischarge capabilityOf(ClausesForDischarge.ClauseReading clause,
                                         Typing typing, Denotations locations, String describing) {
        return capabilityOf(typing.type(clause.read()), clause.at(), locations, describing);
    }

    /** The obligation {@code at} raises, and what came of reading {@code stated} for it. */
    private ClauseDischarge capabilityOf(TypedClause stated, SourcePos at, Denotations locations,
                                         String describing) {
        return new ClauseDischarge(new DischargeObligation(at),
                readingOf(stated, locations, describing));
    }

    /**
     * What the check made of {@code stated}: what the walk that reads clauses answered of it, or
     * that it never got to the end.
     *
     * <p>Nothing is worked out here. The fold, the parts and what the walk stopped on are that
     * walk's own answers, taken from the expression it normalizes and reads. Asked before it — of
     * the form an author wrote — {@code Int.compare(1, 2) >= 0} is a call and folds to nothing, and
     * the clause came back as a bound any guard implying it would discharge.
     */
    private CapabilityResult readingOf(TypedClause typed, Denotations locations, String describing) {
        if (!(typed instanceof TypedClause.Typed it)) {
            return new CapabilityResult.AnalysisStopped("typing " + describing);
        }
        return CapabilityResult.of(predicates.assumed(it.value(), locations, false));
    }

    /**
     * What the invariants reaching a value of {@code data} leave each of its fields able to hold, and
     * the atom each field is named by.
     *
     * <p>The same seeding a parameter of that type gets ({@link PathEngine#seedAt}), read for what it says of
     * the values instead of for what it discharges. A record's own clause relates its fields; each
     * field's type bounds that field on its own; and both land in one state over the same atoms,
     * which is what lets a bound reach one field through another.
     *
     * @param constraints everything the clauses were read as, whichever domain each of them reached.
     *                    The whole state and not one domain of it: what a caller asks of a
     *                    declaration is whether any value of it exists, and that is a question about
     *                    all of them at once ({@link ConstraintState#isBottom})
     * @param atoms the atom each field's own value is, for the fields that are numbers
     * @param keys what each field is called where it is not a number — which every named position
     *             has, and which a number has as well. A position is looked up by both, since a
     *             clause reaching it may be recognised by either
     * @param held the atom the count of each field is, for the fields whose values are counted by
     *             something. A field is in one of these two or in neither, never in both: what
     *             names a number is its own value and what names a list is how much of it there is
     * @param everyClauseRead whether every clause of the declaration was taken into the domain. False
     *                        where one could not be typed or held nothing this reads — the bounds are
     *                        then weaker than what the declaration actually says, and a caller
     *                        turning one into an obligation has to know that
     * @param notGathered where a clause of the value did not reach the readings at all, and what
     *                 stopped it there. A clause that could not be typed, and a walk that stopped
     *                 leaving rules nobody else reads ({@link PathEngine#leftBy}): in both, a rule
     *                 of the declaration is one no reading here ever saw, so no reading can say it
     *                 took that part of the declaration in. Not a walk that handed the rules on —
     *                 those are {@link #handedOn()}, and they are somebody's to read rather than
     *                 nobody's
     *
     *                 <p><b>And what stopped, not only where.</b> Seven things leave a position here
     *                 and they are not one fact: a walk that went as far as the fields it could
     *                 afford is one a run allowed more would go past, and a clause nothing could
     *                 type is not. Held as the paths alone, the seven arrived downstream as one word
     *                 and anything asking a question the paths do not answer had nothing to read.
     *                 More than one per position, because a position can be short in more than one
     *                 way
     *
     *                 <p>Where and not whether, because a rule that narrows what stands at a name
     *                 writes that name, and a clause written under one field writes no name outside
     *                 that field. Recorded as one flag for the value, a stop under a regex-bounded
     *                 code spoiled the plain {@code Int} beside it, and a report said a rule about
     *                 that {@code Int} may have gone unread when nothing was written about it at
     *                 all. A stop at {@link RuleKey#THE_VALUE} is the declaration's own clause and
     *                 does reach every name of it.
     *
     *                 <p>A different question from {@code everyClauseRead}, which is one reading's
     *                 account of the clauses it was handed: a clause that reading could not turn
     *                 into an obligation is one another reading may have taken in whole, and
     *                 borrowing that answer would settle each reading's completeness by a fragment
     *                 that is not its own
     * @param handedOn the positions this reading ended at with a declaration still to be read under
     *                 them, which is an obligation on whoever walks the positions rather than
     *                 anything wrong here — see {@link Gathering#handedOn}
     * @param admitted which values may stand at each name the reading wrote. Answered here because
     *                 a name is filed under more than one subject and what it admits is the sets of
     *                 those met — which is a machine, and the purse that pays for it is the one this
     *                 reading was read under. Left to a caller, the caller would need that purse to
     *                 finish an answer this reading started, and every later holder of this reading
     *                 would be holding one
     * @param unreadAt everything that stopped the reading from speaking for each name, empty where
     *                 nothing did. Beside {@link #admitted} and never after it: a name whose sets
     *                 could not be met is one this widened, and the two arrive together or a reader
     *                 is handed every value with nothing saying why
     * @param notSeparated the names whose values this reading cannot show are the whole of what the
     *                 rules leave
     * @param stringMachines what this reading answered its string questions from and what it made
     *                 answering them. Carried by the reading because the reading is what came to
     *                 them: asked of the lender afterwards, what comes back is what was there to
     *                 borrow before this reading built anything
     * @param asStated {@code constraints} without the ends working the clauses out puts on the
     *                 numbers, for a reader asking where a rule draws a line and not where a value is
     * @param readBack the numbers the values at a place are read back out of
     *                 ({@link DerivedNumber#readBack}), under the atom each stands under. Carried
     *                 because the terms that say what an atom is made of are this reading's
     */
    record Seeded(ConstraintState<FactSubject> constraints, ConstraintState<FactSubject> asStated,
                  Map<RuleKey, FactSubject> atoms,
                  Map<RuleKey, FactSubject> keys,
                  Map<RuleKey, FieldDomains.Counted> held, Reading reading, ReadingEvidence took,
                  boolean everyClauseRead, Map<RuleKey, Set<RulesMissed>> notGathered,
                  Set<RuleKey> unreadOfEveryValue, Set<RuleKey> handedOn,
                  List<Written> readings,
                  Map<FactSubject, NumberSpace> spaces,
                  List<ComputedNumbers.Computed> computed,
                  Map<RuleKey, ValueSet> admitted,
                  Map<RuleKey, List<StoppedReading>> unreadAt,
                  Set<RuleKey> notSeparated,
                  StringFacts stringMachines,
                  Map<RuleRef.Invariant, Map<FactSubject, Set<ChoiceToLift>>> endsLeftOpen,
                  Map<RuleRef.Invariant, Map<OpenEnd, Set<ChoiceToLift>>> boundsLeftOpen,
                  BoundaryState derived, SettledOrderEnvelope settledOrder,
                  Map<RuleKey, OrderedRuns> orderedRegions,
                  Map<RuleKey, List<ElementGuarantee>> guarantees,
                  Map<FactSubject, DerivedNumber> readBack,
                  Map<String, FieldsReadTogether> together) {

        /** The atom each count is recorded against, for a reader that wants the subject and not
         *  which operation it is a count of. Projected rather than kept beside {@link #held()}: two
         *  maps of one thing are what this pair was before (#1027). */
        Map<RuleKey, FactSubject> heldAtoms() {
            Map<RuleKey, FactSubject> out = new LinkedHashMap<>();
            held.forEach((path, counted) -> out.put(path, counted.atom()));
            return out;
        }

        /**
         * The same for one name, or null where nothing counts what is there.
         *
         * <p>Beside the projection and not through it, because of how a count asks. Settling the
         * size at a number and seeing whether anything is left is one question per number, and a
         * reader answering each of them out of {@link #heldAtoms()} builds the whole projection
         * once per size it asks about.
         */
        FactSubject heldAtomAt(RuleKey path) {
            FieldDomains.Counted counted = held.get(path);
            return counted == null ? null : counted.atom();
        }

        /**
         * Both subjects the name {@code path} answers to.
         *
         * <p>A number has one of each and everything else has the second, and a clause is filed
         * under whichever the reading recognised. Answered here because which subjects a name is
         * filed under is how this reading files them: read from outside, a caller would be walking
         * two of these maps and would be answering for a filing it does not own.
         */
        List<FactSubject> named(RuleKey path) {
            return InvariantChecker.named(atoms, keys, path);
        }

        /** Every name this reading wrote — see {@link InvariantChecker#written}. */
        Set<RuleKey> written() {
            return InvariantChecker.written(atoms, keys);
        }

        /**
         * Whether a declaration this reading reached wrote clauses nobody could work out.
         *
         * <p>One of the ways a rule goes ungathered and not all of them. A reading that stopped
         * where it could afford to go no further has said nothing about a rule failing to arrive,
         * and the two decide different things: the first is met again by a wider run, and the
         * second is a rule the model states that nothing here has read. A reader that turns the
         * lack into a refusal to publish an answer at all wants this one and not
         * {@link FieldDomains#everyRuleReachedAt}, which is every stop there is.
         *
         * <p>Its own declarations and the ones it reaches through a spread alike. Which of them the
         * clauses were missing from is not recorded, because a clause of any declaration reached
         * can be about any name of this one — so what the reading is short of is the reading's and
         * not one name's.
         */
        boolean clausesNotExpanded() {
            return notGathered.values().stream().flatMap(Set::stream)
                    .anyMatch(why -> why instanceof RulesMissed.ClausesNotExpanded);
        }

        public Seeded {
            // Insertion order: what is read off this is a list of causes a report prints, and the
            // causes at one position are printed in the order the reading met them.
            Map<RuleKey, Set<RulesMissed>> missed = new LinkedHashMap<>();
            notGathered.forEach((path, why) -> missed.put(path,
                    Collections.unmodifiableSet(new LinkedHashSet<>(why))));
            notGathered = Collections.unmodifiableMap(missed);
            unreadOfEveryValue = Set.copyOf(unreadOfEveryValue);
            handedOn = Set.copyOf(handedOn);
            // In the order the readings were made, which is the order the declarations write their
            // clauses: what is read off these is a list of causes a report prints.
            readings = List.copyOf(readings);
            // In the order the declaration writes its names, for the reason above: what is read off
            // these is what a report says about each place, and a walk over a salted order would
            // list them by a rule of this JVM run's.
            admitted = Collections.unmodifiableMap(new LinkedHashMap<>(admitted));
            unreadAt = Collections.unmodifiableMap(new LinkedHashMap<>(unreadAt));
            notSeparated = Collections.unmodifiableSet(new LinkedHashSet<>(notSeparated));
        }

        /** The numbers alone, for the readers that are about intervals. Whether a value exists is
         * asked of {@link #constraints} and is never read off this. */
        NumericDomain<FactSubject> numbers() {
            return constraints.numbers();
        }
    }

    /**
     * How far a seeding reads at each name it meets.
     *
     * <p>Two questions and not one. Leaving a declaration's own clauses out is what a reader asking
     * which declaration moved an end does: everything under that name still guarantees what it
     * guarantees, and only the one clause is taken away. Stopping at a name is what a reader
     * supposing that name has values does: nothing under it is read at all, because what is under it
     * is exactly what leaves it without them.
     *
     * <p>Told apart because one of them was doing for both. A name whose own clauses were skipped
     * was still descended into, so a value supposed to exist came back impossible by the rules of
     * what it wraps — the supposing undone one step in, by the same walk that honoured it.
     *
     * <p><b>One of them is asked of a rule and the other of a position, and they are different
     * types for that reason.</b> Which rules are left out is a property of each rule — the
     * declaration that wrote it — and a rule a spread carries in was written where it was written,
     * whatever value it is being read at. Which names are not read at all is a property of the
     * position. The two are the same name only where a declaration writes its own clauses and
     * spreads nothing, and asked alike a spread rule was left in whatever a reader asked for, so
     * every end it held was held by nobody a report could name.
     *
     * @param withoutClauses which rules are left out, what is under the declarations that wrote
     *                       them still being read
     * @param stopAt         which declarations are not read at all
     * @param about          the fields of the declaration that are read, with the rules reading
     *                       them, or null where every field is
     */
    record Reach(RulesLeftOut withoutClauses, PartsLeftOut withoutParts, Set<TypeSymbol> stopAt,
                 FieldsReadTogether about) {

        /** Every rule, wherever it is written. */
        static final Reach EVERYTHING =
                new Reach(RulesLeftOut.NONE, PartsLeftOut.NONE, Set.of(), null);

        /**
         * Whether this reads the declaration whole: every rule it wrote, at every name it reaches.
         *
         * <p>Asked here rather than compared where it matters, because what a reader wants to know
         * is whether the reading it is about to ask for is the declaration's own — and a reader
         * that wrote the comparison out would be deciding what that means again wherever it wrote
         * it.
         */
        boolean everything() {
            return equals(EVERYTHING);
        }

        /** Every rule but the ones {@code these} wrote. */
        static Reach withoutClausesOf(Set<? extends TypeSymbol> these) {
            return new Reach(new RulesLeftOut(Set.copyOf(these)), PartsLeftOut.NONE, Set.of(), null);
        }

        /** This, of the fields {@code these} and the rules reading them and of no others. */
        Reach about(FieldsReadTogether these) {
            return new Reach(withoutClauses, withoutParts, stopAt, these);
        }

        /** {@code fields} without the ones this does not read. */
        private <T> Map<String, T> read(Map<String, T> fields) {
            if (about == null) {
                return fields;
            }
            Map<String, T> out = new LinkedHashMap<>(fields);
            out.keySet().retainAll(about.fields());
            return Collections.unmodifiableMap(out);
        }

        /**
         * Every rule, with one conjunct of one of them left out.
         *
         * <p>What a reader asking what that conjunct was holding compares against. Everything else
         * the declaration says is still read, which is the whole of the difference from
         * {@link #withoutClausesOf}: a clause has as many conjuncts as the author wrote, and taking
         * the clause away answers for all of them at once.
         */
        static Reach withoutParts(Set<PartId<RuleRef.Invariant>> parts) {
            return new Reach(RulesLeftOut.NONE, PartsLeftOut.without(parts), Set.of(), null);
        }

        /**
         * Every rule that is not reached through one of {@code these}, they being supposed to hold
         * values whatever is written under them.
         *
         * <p>Supposing nothing is reading the declaration whole, and is {@link #EVERYTHING}.
         */
        static Reach stoppingAt(Set<TypeSymbol> these) {
            return new Reach(RulesLeftOut.NONE, PartsLeftOut.NONE, Set.copyOf(these), null);
        }
    }

    /**
     * {@link Seeded} for one declaration, read in the world a walk carries, asking where that world
     * borrows from for what somebody has already made of its string rules before building any of
     * it. A declaration this cannot read is one whose fields it says nothing about, which is the
     * same answer as a declaration with no rules — so nothing about the declaration throws.
     * {@link Terms.OneTermTwoKinds} is not about the declaration, and nothing below here catches it.
     *
     * <p>Where it borrows from is decided by the world it is handed — including where that world
     * was bounded for a reading under way ({@link RuleReadingContext#whileTheAnswerIsMade}), which a
     * reader choosing a lender for itself would be choosing past.
     */
    static Seeded seedFields(TypeSymbol.AtModule named, RuleReadingContext reading) {
        return seedFields(named, reading, Map.of(), Reach.EVERYTHING);
    }

    /**
     * The same, with some of the fields settled at a value and reading only as far as {@code reach}
     * says at each name it meets.
     *
     * <p>What is left for the others, given those. The same domain and the same closure — settling
     * a field is one more assertion into it — so what comes back is the range each remaining field
     * can still take, which is where a row completing that assignment has to look.
     *
     * <p>What a rule did is read by asking what happens without it. Which clause moved an edge is
     * not something the closure records — it answers with a number and not with how it got there —
     * and this is that question put to the same reader rather than answered by a second one: seed
     * the value again without one declaration's clauses, and an end that moves is an end that
     * declaration was holding. Supposing a declaration has values is the other thing {@code reach}
     * says, and it is not that one — see {@link Reach}.
     *
     * <p>The canonical reading is the declaration's rules read whole: nothing settled at a value,
     * nothing left out at any name it reaches. Every question that reaches the declaration and has
     * nothing of its own to suppose asks for that one reading, and there is nothing to tell two of
     * them apart — the same declaration, the same world, the same terms. So the first is made and
     * the rest are lent it, for as long as the world it was read from is the one it was read from,
     * which is what the world's lender is answering for.
     *
     * <p>A reading with something settled or something left out is not that reading and is made
     * here every time. It belongs to the question that asked for it: what it leaves out is that
     * question's, and the next question leaves out something else.
     */
    static Seeded seedFields(TypeSymbol.AtModule named, RuleReadingContext reading,
                             Map<NumberAt<RuleKey>, Count> settled, Reach reach) {
        return readFields(named, reading, settled, reach).seeded();
    }

    /**
     * The same, as the reading it is rather than as what the seeding left.
     *
     * <p>Which of the two a caller wants turns on whether it derives anything. What is worked out
     * from a reading is worked out once and kept with it, so a caller that derives asks for the
     * reading and is handed what the last of them made; one that only reads the seeding off has
     * nothing to keep and takes {@link #seedFields}.
     *
     * <p><b>Whether the reading is the declaration's canonical one is decided here and nowhere
     * else.</b> A reading with something settled or something left out is not that one: it belongs
     * to the question that asked for it, and what it derives belongs there too. Both come back as
     * the same kind of thing, so no reader downstream has to put the question again to know what it
     * may keep.
     */
    static DeclarationReading readFields(TypeSymbol.AtModule named, RuleReadingContext reading,
                                         Map<NumberAt<RuleKey>, Count> settled, Reach reach) {
        return readFields(named, reading, settled, reach, null);
    }

    /**
     * The same, of a value that also holds what a container states of every element.
     *
     * <p>Never the declaration's canonical reading, whatever is settled or left out: what the
     * container states reaches this value where the container puts it and nowhere else, so what is
     * made of it belongs to the position that asked. Where no declaration stands under the value
     * ({@code named} is null) there is no declaration for a reading to be canonical of.
     */
    static DeclarationReading readFields(TypeSymbol.AtModule named, RuleReadingContext reading,
                                         Map<NumberAt<RuleKey>, Count> settled, Reach reach,
                                         Inherited inherited) {
        // What the declaration's string rules came to, asked for before anything else. Where a store
        // is answering, making that answer is what makes the declaration's canonical reading — so a
        // borrower asks for the machines and then looks for the reading, rather than reading for
        // itself and standing a second reading beside the answer's.
        DeclarationReadings readings = reading.readings();
        if (inherited != null) {
            return DeclarationReading.of(named, seedFieldsFresh(named, reading, settled, reach,
                    named == null ? readings.ofAValueWithNoDeclaration()
                            : readings.of(named.key()),
                    inherited));
        }
        if (!settled.isEmpty() || !reach.everything()) {
            return DeclarationReading.of(named, seedFieldsFresh(named, reading, settled, reach,
                    readings.of(named.key()), null));
        }
        // The canonical reading is the one of the declaration it is the same reading as, which is
        // a name beneath this one where this one adds nothing to read. Whose that is, is an answer
        // about the compilation's declarations, so it is taken only for a source that reads them as
        // the compilation does: a source of a reader's own may say something else of the names.
        TypeSymbol.AtModule owner = reading.source().origin() instanceof AModulesRules
                ? readings.ownerOf(named) : named;
        StringMachineAnswers answers = readings.of(owner.key());
        return readings.reading(owner, reading.source().origin(), reading.policy(),
                () -> seedFieldsFresh(owner, reading, settled, reach, answers, null));
    }

    /**
     * How many readings of a declaration have been made, for a test holding a reader to when it
     * reads.
     *
     * <p>Counted rather than timed. What a caller is held to is that fixing a number reads nothing,
     * that asking a question reads once, and that a second asker of the same declaration reads not
     * at all — which is a shape and not a speed, and a measurement of the speed would pass on an
     * implementation that had the shape wrong.
     *
     * <p>Counted where a reading is made and not where one is asked for. The two parted when a
     * reading came to be lendable: a borrower asks and does not read, and a count taken at the
     * asking would say the sharing never happened.
     */
    public static long readingsMade() {
        return READINGS.get();
    }

    private static final AtomicLong READINGS = new AtomicLong();

    /**
     * The reading itself, made here and nowhere else.
     *
     * <p>What {@link #seedFields} does when it has nothing to lend. Separate from it so that a
     * lender making the canonical reading of a declaration — which is a reader like any other —
     * does not arrive back at the borrowing entry it is answering for, and so that what counts as a
     * reading made is where the reading is made.
     */
    private static Seeded seedFieldsFresh(TypeSymbol.AtModule named, RuleReadingContext world,
                             Map<NumberAt<RuleKey>, Count> settled, Reach reach,
                             StringMachineAnswers answers, Inherited inherited) {
        if (named == null && inherited == null) {
            throw new IllegalArgumentException("a reading is of a declaration's rules or of what a"
                    + " container states of its elements, and this is of neither");
        }
        READINGS.incrementAndGet();
        Symbols symbols = world.source().symbols();
        ReadingPolicy policy = world.policy();
        // The world this was handed, handed on: a reader below is given what this reader was given.
        InvariantChecker c = new InvariantChecker(world);
        c.answers = answers;
        // A newtype's value is the same location as the newtype, so it is at no name of its own and
        // its fields are the first step there is. Read from the world rather than off a node handed
        // in, and turned into a name here, where the names a rule may write are decided.
        //
        // A value no declaration stands under — what a container holds, which is a string or a
        // number — is read the same way: it is its own value and nothing else, and the rules that
        // reach it are the ones the container states of every element.
        ReadOf subject = named == null ? ReadOf.ofAnElement(inherited)
                : ReadOf.ofADeclaration(named, c, reach);
        boolean atTheValue = subject.atTheValue();
        Map<String, Type> fields = subject.fields();
        Map<String, BindingId> bindings = subject.bindings();
        Denotations at = Denotations.none()
                .locations(bindings.values(), c.terms::placeSubject, c.terms::placeTerm);
        Known k = c.engine.nothingKnown();
        boolean read = true;
        // A clause nothing could type never reaches `written`, so no reading below sees it and none
        // of them can spoil a position for it. That is a fact about what was handed over rather
        // than about any one reading, and it is recorded here where the handing over happens.
        //
        // With what stopped, and not the paths alone. One position can be short in more than one
        // way — a walk that went no further and a clause of its own nobody could type — and a set
        // of paths is where the seven causes became one.
        Map<RuleKey, Set<RulesMissed>> notGathered = new LinkedHashMap<>();
        // And of those, the ones a construction cannot get out of: what a position admits and
        // whether an edge of it may be promised are two questions, and a stop answers them apart.
        Set<RuleKey> unreadOfEveryValue = new LinkedHashSet<>();
        // The positions this reading ended at with the rules under them still to be read by
        // somebody. Kept apart from the stops above because it is an obligation and not a finding:
        // whether anything took the rules over is settled by whoever walks the positions, and the
        // answer is not in this reading at all.
        Set<RuleKey> handedOn = new LinkedHashSet<>();
        List<Written> written = new ArrayList<>();
        List<WorkedClause> worked = new ArrayList<>();
        ReadingEvidence took = new ReadingEvidence();
        // What the bounds are able to state of each rule, as the reading that builds them says it.
        // Per part, because a rule is represented where every part of it is: a conjunct the bounds
        // hold nothing of leaves the range wider than the rule however well the conjunct beside it
        // went, and a set unioned over the whole clause says the opposite.
        Gathering gathering = new Gathering() {

            @Override
            public void gathered(RuleRef.Invariant from, Core clause,
                                 List<Clauses.StatedPart> parts,
                                 Map<PartId<RuleRef.Invariant>,
                                         Map<ClauseOccurrence, PartAsRead>> constrained,
                                 Set<FactSubject> spokenFor, Denotations readAt) {
                Written here = Written.of(new ReadingId(written.size()), clause, parts,
                        reach.withoutParts(), constrained);
                worked.add(new WorkedClause(written.size(), here.view(), readAt));
                written.add(here);
                spokenFor.forEach(spoken -> took.record(from, spoken));
            }

            @Override
            public void missed(RuleKey path, RulesMissed why) {
                notGathered.computeIfAbsent(path, _ -> new LinkedHashSet<>()).add(why);
                if (why.borne() == Borne.BY_EVERY_VALUE) {
                    unreadOfEveryValue.add(path);
                }
            }

            @Override
            public void handedOn(RuleKey path) {
                handedOn.add(path);
            }

        };
        // Not read at all, which is a question about this position and is asked once.
        boolean opened = subject.opened();
        // And whether any rule of it was left out, which is asked of each rule. The two are
        // recorded at different grains on purpose: what is left out is a rule, and what is
        // missing from this reading is the position, since a clause of this declaration can
        // name any position of it.
        boolean skipped = false;
        PublishedRules rules = subject.rules();
        if (!opened && !rules.reached().isEmpty()) {
            gathering.missed(RuleKey.THE_VALUE, new RulesMissed.PositionNotOpened());
        }
        // A rule that never arrived, as against one this reading declined or could not read. It
        // is recorded whether or not the position was opened: what it says is that the clauses
        // of some declaration reached here were never worked out, which is true of this position
        // however far the reading went into it.
        if (!rules.everyRuleReached()) {
            read = false;
            gathering.missed(RuleKey.THE_VALUE, new RulesMissed.ClausesNotExpanded());
        }
        // The places a rule defines as a number made of others, to be asked once every rule of
        // the value has been taken in: whether the rule leaves what it is made of free turns on
        // what the other rules hold of both.
        List<ComputedNumbers.Defining> definitions = new ArrayList<>();
        // What the parts say of every element of a container, and which part says it. Placed at the
        // names the containers have once those are known.
        List<Quantified> stating = new ArrayList<>();
        Function<Term, ComputedNumber.Range> orders = ComputedNumbers.ordersOf(c.terms);
        List<ClauseToRead> toRead = new ArrayList<>();
        if (opened) {
            for (ClauseMeaning declared : rules.reached()) {
                RuleRef.Invariant rule = new RuleRef.Invariant(declared.ref());
                if (reach.about() == null || reach.about().rules().contains(rule)) {
                    toRead.add(new ClauseToRead(rule, c.clauses.stated(declared)));
                }
            }
        }
        // What a container states of every element, as clauses of the value standing here and read
        // like the rest. Each is a part of the container's own rule and keeps its name, so what it
        // says is attributed to the rule that was written. What cannot be carried over is never
        // dropped unsaid: a position that said it held everything the rules leave it would be wrong
        // about a value the container refuses.
        if (opened && inherited != null) {
            Set<RuleRef.Invariant> readAsItsOwn = new HashSet<>();
            toRead.forEach(each -> readAsItsOwn.add(each.origin()));
            ElementStatements.CarriedOver carried = ElementStatements.carry(
                    inherited.guarantees(),
                    new ElementStatements.Frame(atTheValue, inherited.type(), fields, bindings),
                    c.clauses, readAsItsOwn);
            carried.clauses().forEach((rule, clause) -> toRead.add(new ClauseToRead(rule, clause)));
            if (carried.someLeftOut()) {
                read = false;
                gathering.missed(RuleKey.THE_VALUE, new RulesMissed.ClausesNotExpanded());
            }
        }
        for (ClauseToRead each : toRead) {
            // Where this clause becomes a rule of the model something can be attributed to.
            // Everything below carries the origin as it is: what is written down here is read
            // back by a report, and a reader handed the clause reference instead would have to
            // decide for itself which of the rules that draw a line it was looking at. It is
            // also what says whether this reader asked for the rule at all.
            RuleRef.Invariant origin = each.origin();
            if (reach.withoutClauses().excludes(origin)) {
                skipped = true;
                continue;
            }
            if (each.states() == null) {
                read = false;
                gathering.missed(RuleKey.THE_VALUE, new RulesMissed.ClauseNotTyped());
                continue;
            }
            Core stated = each.states().states();
            // The clause as one reading, and the parts its author wrote as subtrees of it. Which
            // parts there are was settled where the clause was split; nothing here decides it.
            // The shape of the whole clause, read out of the tree once. The parts are subtrees of
            // it, so what a reader says about an occurrence of one is said in the numbering the
            // clause hands out rather than in a numbering that starts wherever a part does.
            ClauseView view = reach.withoutParts().viewOf(c.clauses.partsOf(each.states()));
            // A part at a time, and the ones this world holds. Which parts a clause has was settled
            // where it was split, so a part left out is one left out of the list — never a node a
            // walk was told to step over.
            //
            // What this reading makes of each occurrence is kept beside the reading rather than
            // written into a table every reading shares: a clause is read once per place the walk
            // opens a value at, and a table holding all of them together has nothing to say which
            // reading an entry came from.
            Map<PartId<RuleRef.Invariant>, Map<ClauseOccurrence, PartAsRead>> constrained =
                    new LinkedHashMap<>();
            Predicates.Owed owed = null;
            for (Clauses.StatedPart part : view.present()) {
                Predicates.Owed said = c.predicates.assumed(part.of(), at, false,
                        (of, _, came) -> constrained
                                .computeIfAbsent(part.id(), _ -> new LinkedHashMap<>())
                                .put(of.at(), new PartAsRead(of, partRead(came))));
                owed = owed == null ? said : owed.and(said);
                c.predicates.quantifiedBy(part, at, true, stating);
            }
            worked.add(new WorkedClause(written.size(), view, at));
            written.add(new Written(new ReadingId(written.size()), stated, view, constrained,
                    Map.of(), Map.of()));
            if (owed == null) {
                owed = Predicates.Owed.unread();
            }
            // And the reading that builds the numeric constraints, said by what it produced.
            // `value * 2 >= 4` is beyond the two readings below and is taken in here about the
            // position itself; `value * value >= 4` comes back about an atom standing for the
            // product, which is not the position and is not a reading of it.
            Predicates.subjectsIn(owed).forEach(spoken -> took.record(origin, spoken));
            List<ComputedNumbers.Defining> defining =
                    ComputedNumbers.definingIn(origin, owed, orders);
            definitions.addAll(defining);
            if (defining.size() != owed.parts().size()
                    || owed.folded() != Predicates.Fold.NOT_DECIDED) {
                took.notOnlyDefinitions(origin);
            }
            read &= !owed.unreadable();
            k = c.predicates.assume(owed, k, Known.Held.OF_THE_VALUE);
        }
        if (skipped) {
            // A rule of this value that no reading here took in, said once however many were
            // left out: what is recorded is which position is short, and the position is this
            // value either way.
            gathering.missed(RuleKey.THE_VALUE, new RulesMissed.ClauseNotAsked());
        }
        // And what each field's own type says of it, at the field's own location. A depth of one
        // is already spent on the record, so this reaches the field's newtype and stops where the
        // seeding of a parameter would.
        for (Map.Entry<String, BindingId> field : bindings.entrySet()) {
            Type type = fields.get(field.getKey());
            if (type != null) {
                // Every position: this is the reading a boundary is derived from, and a rule
                // the construction must satisfy is a rule wherever in the value it sits.
                k = c.engine.seedAt(new Core.Read(field.getKey(), field.getValue(), type, NOWHERE),
                        atTheValue ? RuleKey.THE_VALUE : RuleKey.of(field.getKey()),
                        k, at, new GuaranteeWalk.Extent.EveryName(), gathering, reach);
            }
        }
        // A value is one the clauses are worked out of and come to true, which the forms they came
        // to do not say: they are the clauses over the whole numbers. What a run needs of the
        // numbers to work each part out is kept with the reading, for the projection and for what
        // is shown to exist. Asked once the fields' own types are in, so that what a type already
        // holds is not asked of a clause again.
        //
        // It limits the values too, and what weighs one number is what that number may be, which the
        // values are held to once the clauses are read ({@code ofOneNumber}): a value the program
        // stops at is no value of the declaration, at an end of the others or between them. It is
        // no rule the author wrote, so no reading of the clauses is given it and it draws no line.
        // What weighs several is a relation, and is left to the projection to say it does not hold.
        ClauseWorkingOut working = new ClauseWorkingOut(c.completion, c.predicates, k,
                c.terms::inside);
        Known workedOut = k;
        Set<NumericConstraint> ofOneNumber = new LinkedHashSet<>();
        for (WorkedClause each : worked) {
            Map<PartId<RuleRef.Invariant>, WorkingOutNeeds> needs = new LinkedHashMap<>();
            for (Clauses.StatedPart part : each.view().present()) {
                WorkingOutNeeds asked = working.of(part.of(), each.at());
                needs.put(part.id(), asked);
                if (!asked.bindingsRead()) {
                    took.notOnlyDefinitions(part.id().rule());
                }
                for (NumericConstraint one : asked.asked()) {
                    workedOut = workedOut.taking(one.form(), one.rel(), Known.Held.OF_THE_VALUE,
                            c.terms.spacesOf(one.form()));
                    if (one.atoms().size() == 1 && c.leavesAValueOut(one)) {
                        ofOneNumber.add(one);
                        // With what the number ever comes to, which no rule may have spoken of: a
                        // remainder by two held to nought or less is nought.
                        c.terms.carriedBy(one.atoms()).stream()
                                .filter(carried -> carried.atoms().equals(one.atoms()))
                                .forEach(ofOneNumber::add);
                    }
                }
            }
            written.set(each.reading(), written.get(each.reading()).alsoWorkedOut(needs));
        }
        if (c.engine.reachability().reachesNothing(workedOut)
                && !c.engine.reachability().reachesNothing(k)) {
            k = workedOut;
            for (Written each : written) {
                each.view().present().forEach(part -> {
                    WorkingOutNeeds asked = each.workedOutAt(part.id());
                    if (asked != null) {
                        asked.asked().forEach(one -> one.atoms()
                                .forEach(spoken -> took.record(part.id().rule(), spoken)));
                    }
                });
            }
        }
        Map<RuleKey, FactSubject> atoms = new LinkedHashMap<>();
        Map<RuleKey, Type> typeAt = new LinkedHashMap<>();
        Map<RuleKey, FieldDomains.Counted> held = new LinkedHashMap<>();
        Map<RuleKey, FactSubject> keys = new LinkedHashMap<>();
        for (Map.Entry<String, BindingId> field : bindings.entrySet()) {
            Type type = fields.get(field.getKey());
            if (type != null) {
                // A newtype's value is the same location as the newtype, so it is at no name of
                // its own and its fields are the first step there is. Named `value`, every
                // position of a record inside a newtype was filed one step deeper than anything
                // asks for.
                c.name(new Core.Read(field.getKey(), field.getValue(), type, NOWHERE),
                        atTheValue ? RuleKey.THE_VALUE : RuleKey.of(field.getKey()),
                        type, at, symbols, 1, atoms, typeAt, held, keys);
            }
        }
        // Which values each position is left, off the clauses the walk reached. What reached this
        // value is the walk's answer and is given to both readings; what each of them makes of a
        // clause is its own, so neither can widen the other's idea of what it was handed.
        Map<FactSubject, Type> positions = positions(atoms, keys, typeAt);
        // How a choice holds what it leaves, settled over the whole declaration before any of
        // it is read. Its clauses are met, so what they come to together is the product of what
        // each comes to, and a bound on that bounds every step of the fold — which is why the
        // question is asked once here rather than of each clause as it arrives.
        long expansion = policy.expansionOf(written.stream().map(Written::clause).toList());
        Alternatives alternatives = policy.holdsApart(expansion)
                ? Alternatives.APART : Alternatives.MERGED;
        // Which fields can be read again without the rest, for whoever asks what the rules leave
        // one with some of them taken away. None where the choices are not held apart: that is
        // settled by all of the rules together, and fewer of them would be read more exactly.
        Map<String, FieldsReadTogether> together = Map.of();
        if (!atTheValue && inherited == null && reach.everything()
                && alternatives == Alternatives.APART) {
            Map<RuleRef.Invariant, Core> clauses = new LinkedHashMap<>();
            toRead.stream().filter(each -> each.states() != null)
                    .forEach(each -> clauses.put(each.origin(), each.states().states()));
            together = FieldsReadTogether.of(bindings, clauses);
        }
        // What puts two sets of values together, and what it is allowed to build doing it. One
        // for the whole of this value and not one per clause: what a position finally admits is
        // met from every rule that reached it, so a pattern in one clause and a pattern in
        // another pay into the same machine. Made per position inside — a complicated rule at
        // one position may not spend what a plain one at another was going to need, or which of
        // the two went unanswered would turn on the order they were written in.
        Allowance<FactSubject> allowed =
                policy.allowanceForAdmittedValues(c.answers.lending());
        Map<RuleRef.Invariant, ReadByClauses.OfARule> narrowedBy = new LinkedHashMap<>();
        // What the rules leave, held to where each number is worked out: a leaf that asks nothing
        // more of it is worked out at every value there is.
        Known evaluated = k;
        for (NumericConstraint one : ofOneNumber) {
            evaluated = evaluated.taking(one.form(), one.rel(), Known.Held.OF_THE_VALUE,
                    c.terms.spacesOf(one.form()));
        }
        Known ofTheValues = evaluated;
        BiPredicate<Core, Denotations> workedOutWhole = (leaf, reads) -> {
            WorkingOutNeeds more = c.completion.workedOut(leaf, ofTheValues, reads);
            return more.read() && more.asked().isEmpty();
        };
        // The numbers this value's clauses can be about, read before any of them is, and every
        // reader below is given this one table. A number only the working out asks something of is
        // one of them: the terms of {@code floorMod(value, 2) + n - (floorMod(value, 2) + n)}
        // cancel in what the rule says, and the sum still stops at every odd value.
        Coordinates numbers = c.coordinatesOf(atoms, keys, held, typeAt,
                ofTheValues.numbers());
        // One reader for this value's positions, used over however many clauses reach it, and
        // the one that decides the choices in what they came to.
        //
        // What a builder of a declaration keeps apart or holds to an entry is that declaration's,
        // so a value no declaration stands under has none of it.
        Map<FactSubject, List<List<String>>> keptApart = named == null ? Map.of()
                : keptApartAt(named, atoms, keys, typeAt, world.source());
        StatedByClauses.Reading reader = StatedByClauses
                .readingOf(c.terms, positions, symbols, alternatives, allowed, c.answers,
                        c.linesStatedAgainst(numbers),
                        boundariesOf(c.terms, numbers, workedOutWhole),
                        keptApart, named == null
                                ? new StatedByClauses.BuiltFor(Map.of(), Set.of(), Set.of())
                                : builtFor(named, atoms, keys, keptApart, world));
        // What each clause said and what each part of it said, kept as they were read and
        // asked afterwards. Which branch of a choice anybody can take turns on clauses not yet
        // read and on machines nobody has made at this point, and every one of these questions
        // has a different answer for a branch that survives and one that does not — a clause's
        // adoption included. Asked here, a reading answered from what it happened to hold, and
        // an account named a rule of a branch nothing satisfies.
        //
        // Kept in the order they were read and not in a map keyed by what a node happens to be,
        // because the order these are worked out in is the order the allowance is spent in: a
        // walk over an identity map would make what a declaration can be told exactly turn on
        // where its clauses landed in a table.
        StatedByClauses.Asked<Written> asked = new StatedByClauses.Asked<>();
        for (Written each : written) {
            // A clause this world holds no part of is no rule of it. Read as one, the reading would
            // compose a tree of nothing at all, which is not the shape a clause has.
            //
            // Read off what the world holds rather than worked out from the tree: which parts are
            // here was settled when the clause was viewed, and a walk of the shape to find out
            // would be the same answer at the cost of building one.
            if (each.parts().isEmpty()) {
                continue;
            }
            // And the clause read in this world. A reader asking what one conjunct was holding
            // compares two readings of this declaration, and they are two readings of one world
            // only where the conjunct is out of both — which is what left a choice composed the
            // same way with the conjunct and without it, so that every end it was holding came back
            // held by nobody.
            // Which rule the clause is of, read off the parts that say it. A conjunct carries the
            // rule it is of, and every one of these is a conjunct of the same clause, so the first
            // of them answers for all — asked here, where the reading is known to have parts.
            asked.read(reader, at, each, each.parts().getFirst().id().rule(),
                    each.clause(), each.view());
        }
        // And now that every rule about this value has been said, what its positions admit is
        // worked out — and with it what each clause and each part of it took in, since a branch
        // decided is what every one of those turns on. Once, and here: a position's answer is
        // met out of every clause that reached it, so anything built before the last of them
        // arrived would be built out of less than the rules say — and which of two ways of
        // writing the same rules was affordable would be a fact about the writing.
        StatedByClauses.Answered<Written> answered = asked.resolve(reader, allowed,
                policy.allowanceForWhatARuleLeaves(allowed));
        // What the answer has left, before a word of the account is read.
        int unspent = spentBy(allowed);
        AdmissibleValues<FactSubject> values = answered.whole().values();
        // And where a choice of a rule left an end of it open, which is the reading of ends saying
        // what became of its own clause. Read off the account rather than walked for: the answer is
        // composed over the tree the author wrote, with the branches nobody can be in already
        // dropped, and a walk here would be asking a second time about a shape the settlement has
        // finished with.
        Map<RuleRef.Invariant, Map<FactSubject, Set<ChoiceToLift>>> endsLeftOpen =
                new LinkedHashMap<>();
        Map<RuleRef.Invariant, Map<OpenEnd, Set<ChoiceToLift>>> boundsLeftOpen =
                new LinkedHashMap<>();
        answered.perClause().forEach((each, one) -> {
            narrowedBy.put(each.from(), one);
            // Here, and here alone, what a reading met becomes what an author wrote. Everything
            // above is coordinates of the tree this reading was built over, which two constructions
            // of one declaration number differently ({@link ClauseOccurrence}); what is filed is
            // the part its author wrote, which is the same whichever reading met it. Two readings
            // short of one thing about one part are one fact from here on.
            Map<ClauseOccurrence, InvariantStatementId> wrote = statementsOf(each);
            // With the statements each was decided in beside it, which are not part of the fact:
            // one choice a helper wrote, copied into two conjuncts, is one thing to look at — and
            // whether some other reading took a statement in is what decides whether its fact is
            // any account of the rule.
            one.account().aboutARule().forEach(met -> {
                InvariantStatementId in = wroteIt(met.at(), wrote);
                took.stoppedBy(each.from(), met.of(in.part()), in);
            });
            // Only the rules with one, so that a reader asking a position what is left open there
            // walks the rules that have something rather than every rule of the declaration.
            //
            // And only what a choice is answerable for. An end left open under a conjunction is one
            // the rule's own questions already leave standing, and a second account of it is one
            // stop said twice — so it does not cross.
            one.account().endsLeftOpen().byNumber().forEach((position, behind) -> {
                if (behind.underAChoice()) {
                    endsLeftOpen.computeIfAbsent(each.from(), _ -> new LinkedHashMap<>())
                            .computeIfAbsent(position, _ -> new LinkedHashSet<>())
                            .addAll(wroteAll(behind, wrote));
                }
            });
            one.account().boundsLeftOpen().forEach((number, behind) -> {
                if (behind.underAChoice()) {
                    boundsLeftOpen.computeIfAbsent(each.from(), _ -> new LinkedHashMap<>())
                            .computeIfAbsent(number, _ -> new LinkedHashSet<>())
                            .addAll(wroteAll(behind, wrote));
                }
            });
        });
        // And each reading with the account of its own parts, which is what the walk below reads
        // them off. One rule is read once per place the walk opens a value at, and each of those
        // readings walks the tree a substitution built for it — so an account of every reading
        // together is one whose entries are told apart by which objects those substitutions
        // allocated, and a reader walking one reading finds another reading's answer as readily.
        List<Written> accounted = new ArrayList<>(written.size());
        for (Written each : written) {
            accounted.add(each.alsoAdopting(answered.perPart().getOrDefault(each, List.of())));
        }
        // And the same after it. Reading the account is reading an answer: the whole was worked
        // out once above, and what each clause and each part of it took in is looked up in
        // that. Worked out again per clause instead, asking what a rule adopted bought machines
        // the answer had no use for — so how exactly the rest of the declaration could be
        // answered depended on how much of its own account somebody had read.
        //
        // An assertion because it is about this compiler and not about any model, and here
        // rather than in one test because every declaration a corpus holds goes through it.
        // What comes after this line is the answer being carried on with, which may spend.
        assert unspent == spentBy(allowed)
                : "reading the account of " + subject.name() + " spent its allowance";
        // What was counted bounds what was built, which is the whole of why counting before
        // reading is enough. It is an induction and its steps are held where they are taken —
        // a leaf is one alternative, a choice holds at most the sum and a conjunction at most
        // the product (`WhatACountTakenBeforeReadingPromisesAboutWhatIsBuilt`) — and it reaches
        // a clause at all because the count and the reading are one fold over it, so there is
        // no second walk to disagree about which shape is a choice.
        //
        // This is where the two ends are tied, over whatever declarations a corpus holds. An
        // assertion because it is about this compiler and not about the model: what it would say
        // if it were false is that a count this reading was bounded by did not bound it, which is
        // not something an author can act on.
        assert alternatives == Alternatives.MERGED
                || heldApart(values) <= expansion
                : "a reading of " + subject.name() + " expanded to " + heldApart(values)
                        + " alternatives past a counted " + expansion;
        // The places the rules define from others, with everything the rules hold in hand: the
        // places a definition is made of are free where the number cannot come to what the
        // defined place refuses, and then the definition says nothing of any of them.
        // What the rules leave each place is asked of the values as they were read, which is the
        // constraints the reading below ends in; the ranges of the algebra alone are the hulls.
        ConstraintState<FactSubject> constraints = k.constraints()
                .takingRead(answered.whole().confinement(), allowed, c.answers);
        ComputedNumbers.Account account = new ReadAccount(c.terms, constraints.values());
        for (ComputedNumbers.Defining each : definitions) {
            took.defines(each.rule(), each.definition().defined());
            // Only where every clause of the value was read: a rule this did not read may hold
            // any place the number is made of, or the place it defines, to fewer numbers.
            if (read && notGathered.isEmpty()
                    && ComputedNumbers.leavesFree(each.definition(), k.numbers(), account)) {
                took.freedByDefinition(each.rule(), each.definition().operands());
            } else {
                took.notOnlyDefinitions(each.rule());
            }
        }
        // And which of the clauses place an edge, asked once the positions have names to be
        // recognised by.
        Reading reading = c.directsIn(accounted, at, numbers, took,
                new RulesRead(narrowedBy), settled.isEmpty() && reach.everything()
                        ? new WithoutAPart(named, inherited, world, c.answers) : null);
        // Where the order of every number the rules speak of stops, off the order each was named
        // on: a row of this value holds them inside those ends, and they go with the rules
        // wherever the rules are carried. Every one, since an atom is named on an order or not at
        // all — a count on the whole numbers, whatever it counts.
        Map<FactSubject, NumberSpace> told = new LinkedHashMap<>();
        for (FactSubject atom : constraints.numbers().atomsSpokenOf()) {
            Carrier order = c.terms.carrierOf(atom);
            if (order != null) {
                // Spaced as the rules have it: the ends are what this adds.
                told.put(atom, NumberSpace.stopping(
                        constraints.numbers().spacingOf(atom), order.whereItStops()));
            }
        }
        constraints = constraints.told(told);
        // What each atom's type says of its values, kept so that settling one afterwards states
        // the equality the same way this does. A count is a whole number of things whatever the
        // things are spaced by; a position's own value is spaced by its type.
        Map<FactSubject, NumberSpace> spaces = new LinkedHashMap<>();
        atoms.forEach((path, atom) -> {
            Type type = typeAt.get(path);
            if (type != null) {
                spaces.put(atom, c.terms.carrierOf(type).space());
            }
        });
        held.forEach((path, counted) -> {
            Carrier order = c.terms.carrierOf(counted.atom());
            spaces.put(counted.atom(), order == null
                    ? NumberSpace.spacedOnly(Granularity.DISCRETE)
                    : NumberSpace.stopping(Granularity.DISCRETE, order.whereItStops()));
        });
        for (Map.Entry<NumberAt<RuleKey>, Count> each : settled.entrySet()) {
            NumberAt<RuleKey> where = each.getKey();
            // The number the caller settled, which is the position's own value or the count
            // taken of it. Two coordinates at one path and two atoms: a reading that resolved
            // only the first left a rule over two counts unconditioned while the same rule was
            // read whole when it was asked about.
            FactSubject atom = switch (where.of()) {
                case NumberAt.OfWhatNumber.OfItsOwnValue _ -> atoms.get(where.position());
                // A count and nothing else. What a clause of a value has words for is the
                // position and how much it holds; a number some other operation answers of the
                // same location is a quantity the declarations never mention, so what they say
                // about it is nothing rather than whatever stands in the count's slot (#1027).
                case NumberAt.OfWhatNumber.OfWhatAnOperationAnswers taken ->
                        NumericMeasures.isMeasure(taken.operation())
                                ? atomOf(held.get(where.position())) : null;
                // Nothing a clause is written about either: no declaration says how many of a
                // string's code points are in a class, what they come to, which one stands at an
                // index, or what the elements of a key come to.
                case NumberAt.OfWhatNumber.OfHowManyCodePointsAreIn _,
                     NumberAt.OfWhatNumber.OfWhatItsCodePointsComeTo _,
                     NumberAt.OfWhatNumber.OfTheCodePointAt _,
                     NumberAt.OfWhatNumber.OfTheWholeUnitsOf _,
                     NumberAt.OfWhatNumber.OfItsMultiplicity _,
                     NumberAt.OfWhatNumber.OfItsOccurrencesInEveryContainer _,
                     NumberAt.OfWhatNumber.OfTheOccurrencesOfAKey _,
                     NumberAt.OfWhatNumber.OfTheExtremeOfItsKey _ -> null;
            };
            if (atom == null) {
                continue;
            }
            // A count is a whole number of things, whatever the values counted are spaced by.
            NumberSpace space = spaces.get(atom);
            if (space == null) {
                continue;
            }
            constraints = ConstraintState.settling(constraints, atom, each.getValue(), space);
        }
        List<ComputedNumbers.Computed> computed = ComputedNumbers.in(constraints, orders);
        constraints = ComputedNumbers.settled(constraints, computed);
        // And what working the clauses out asks of each number. Kept beside what the clauses
        // leave and not in place of it: where a value is takes both, and where a line is drawn is
        // the clauses' alone.
        ConstraintState<FactSubject> asStated = constraints;
        for (NumericConstraint one : ofOneNumber) {
            constraints = constraints.taking(one.form(), one.rel(), c.terms.spacesOf(one.form()));
        }
        if (constraints != asStated) {
            reading = reading.alsoWithoutALine(
                    linesNoValueReaches(reading.directs(), accounted, numbers, asStated.numbers(),
                            constraints.numbers()));
        }
        // And what stands at each name the reading wrote, which is the last of this answer and is
        // built here because here is where the purse is. A name is filed under a subject the
        // interval algebra knows it by and a subject everything else knows it by, and what it
        // admits is what both leave — a machine, out of the same allowance every rule that reached
        // the name paid into. Handed over unfinished, whoever asked would need this purse to
        // finish it, and a reading kept by a reader that only asks questions of it would be
        // keeping an allowance.
        Map<RuleKey, ValueSet> admitted = new LinkedHashMap<>();
        Map<RuleKey, List<StoppedReading>> unreadAt = new LinkedHashMap<>();
        Set<RuleKey> notSeparated = new LinkedHashSet<>();
        ConjoinedAdmissibleValues<FactSubject> readAs = constraints.values();
        for (RuleKey field : written(atoms, keys)) {
            ValueSet here = ValueSet.ANY;
            List<StoppedReading> why = new ArrayList<>();
            // Not asked at all where the reading admits nothing. What it holds there is not the
            // relation's projections — those are empty wherever the relation is — but where the
            // arithmetic had got to when it learned that no value of this type exists, so whether
            // it is exact is a question about a projection nobody is being shown. And the answer
            // owed about such a declaration is that it has no values, which is said elsewhere and
            // is not made truer by a note about how the values were held.
            boolean separated = true;
            for (FactSubject name : named(atoms, keys, field)) {
                // Where it could not be built, the set widens and says so in the same breath —
                // which is the list below.
                Allowance.Composed made =
                        allowed.meet(readAs.blockOf(name), here, readAs.at(name));
                here = made.set();
                if (made.gaveUp()) {
                    StoppedReading wide = StoppedReading.ofTheValues(
                            UnreadReason.EXACT_VALUES_TOO_COSTLY, made.refused());
                    if (!why.contains(wide)) {
                        why.add(wide);
                    }
                }
                separated = separated && readAs.projectionExactAt(name);
                // Every one of them. Two subjects of one name are two ways the same rules were
                // filed, and a rule filed under one of them is not the rule filed under the other:
                // an ordering the interval algebra knows the place by and a pattern the values
                // reading knows it by stop this reading in two ways, and each is a rule of the
                // author's to act on. Said once here — a limit met under both names is one limit.
                for (StoppedReading each : readAs.stoppedAt(name)) {
                    if (!why.contains(each)) {
                        why.add(each);
                    }
                }
            }
            admitted.put(field, here);
            if (!why.isEmpty()) {
                unreadAt.put(field, List.copyOf(why));
            }
            if (!separated) {
                notSeparated.add(field);
            }
        }
        Map<RuleKey, List<FactSubject>> aliases = aliasesOf(atoms, keys);
        return new Seeded(constraints, asStated, atoms, keys, held, reading, took, read,
                notGathered, unreadOfEveryValue, Set.copyOf(handedOn),
                accounted, Map.copyOf(spaces), computed, admitted, unreadAt, notSeparated,
                c.answers.facts(),
                Collections.unmodifiableMap(new LinkedHashMap<>(endsLeftOpen)),
                Collections.unmodifiableMap(new LinkedHashMap<>(boundsLeftOpen)),
                // Where every rule reaching this value leaves the numbers its operations answer,
                // taken from the reading with the choices settled. The interval algebra never
                // enters an alternative, so this is the one answer that says where a choice of two
                // bounds on a length stops it.
                answered.whole().confinement().derived(),
                // And the same of the positions themselves, which the same reading settled and
                // nothing carried out of it. Both names each position answers to, because a clause
                // is filed under whichever the reading that read it recognised — asked of one, what
                // a choice left a position would turn on how the rule was spelled.
                answered.whole().confinement().envelopeOver(aliases),
                // And what the order leaves each position, for whoever chooses a value there: the
                // envelope's ends hold the gaps between runs.
                Map.copyOf(answered.whole().confinement().orderedRegionsOver(aliases)),
                guaranteesAt(stating, k, atoms, keys), numbers.readBack(), together);
    }

    /**
     * Whether {@code one}, which weighs one number, leaves out a value of the order it is counted
     * on. One that does not says nothing of a value there is: every date is nearer a written one
     * than an {@code Int} can count.
     */
    private boolean leavesAValueOut(NumericConstraint one) {
        FactSubject atom = one.atoms().iterator().next();
        Carrier order = terms.carrierOf(atom);
        return order == null || !ConstraintState.top(FactSubject.inOneOrder())
                .taking(atom, order.whereItStops(), terms.spacesOf(one.form())).numbers()
                .entails(one.form(), one.rel());
    }

    /** Whether two ends stop a run at one place, no end being one of them. */
    private static boolean sameEnd(Endpoint one, Endpoint other) {
        return one == null ? other == null : one.sameAs(other);
    }

    /**
     * The ends {@code placed} that no value gets to, each said as a line outside what its number
     * ever holds: those on a side where {@code left}, held to where the program works the rules
     * out, stops short of {@code stated}, where the rules alone do.
     */
    private static List<FieldDomains.NoLine> linesNoValueReaches(
            List<Direct> placed, List<Written> written, Coordinates numbers,
            NumericDomain<FactSubject> stated, NumericDomain<FactSubject> left) {
        Map<NumberAt<RuleKey>, FactSubject> atomOf = new LinkedHashMap<>();
        numbers.forEach((name, coordinate) -> {
            if (stated.atomsSpokenOf().contains(name)) {
                atomOf.putIfAbsent(coordinate.at(), name);
            }
        });
        Map<PartId<RuleRef.Invariant>, Core> parts = new HashMap<>();
        written.forEach(each -> each.view().present()
                .forEach(part -> parts.put(part.id(), part.of().written())));
        Set<FieldDomains.NoLine> out = new LinkedHashSet<>();
        for (Direct each : placed) {
            FactSubject atom = atomOf.get(each.at());
            if (atom == null) {
                continue;
            }
            NumericDomain.Bounds alone = stated.boundsOf(atom);
            NumericDomain.Bounds held = left.boundsOf(atom);
            boolean reached = each.bound().lower() ? sameEnd(alone.min(), held.min())
                    : sameEnd(alone.max(), held.max());
            PartId<RuleRef.Invariant> part = each.statement().part();
            if (!reached) {
                out.add(new FieldDomains.NoLine(each.at(), part, parts.get(part),
                        UnreadComparison.outsideWhatTheQuantityHolds()));
            }
        }
        return List.copyOf(out);
    }

    /**
     * What a rule of this value states of every element of the container at each name, with the
     * part that states it.
     *
     * <p>The quantifier's {@code through} is how far it travels, and it is not read here: this is
     * the container the rule names, whose elements are the ones the predicate holds of.
     */
    private static Map<RuleKey, List<ElementGuarantee>> guaranteesAt(
            List<Quantified> stating, Known known, Map<RuleKey, FactSubject> atoms,
            Map<RuleKey, FactSubject> keys) {
        // What this value's rules state, and what the rules of the types of its fields state, which
        // the reading of those types handed over with the part that states each.
        List<Quantified> ofRules = Stream.concat(stating.stream(), known.quantified().stream())
                .filter(each -> each.origin().isPresent()).toList();
        if (ofRules.isEmpty()) {
            return Map.of();
        }
        // Which names each subject answers to, worked out once rather than for every statement.
        Map<FactSubject, List<RuleKey>> namedBy = new LinkedHashMap<>();
        for (RuleKey path : written(atoms, keys)) {
            for (FactSubject subject : named(atoms, keys, path)) {
                namedBy.computeIfAbsent(subject, _ -> new ArrayList<>()).add(path);
            }
        }
        Map<RuleKey, List<ElementGuarantee>> out = new LinkedHashMap<>();
        for (Quantified each : ofRules) {
            ElementGuarantee guarantee = each.asGuarantee().orElseThrow();
            for (RuleKey path : namedBy.getOrDefault(each.container(), List.of())) {
                List<ElementGuarantee> there = out.computeIfAbsent(path, _ -> new ArrayList<>());
                if (!there.contains(guarantee)) {
                    there.add(guarantee);
                }
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * One clause a reading takes in: the rule it is of, and what it states with the parts it is
     * written as.
     *
     * @param states what the clause states, or null where there is no form of it to read
     */
    private record ClauseToRead(RuleRef.Invariant origin, Clauses.AsStated states) {}

    /**
     * The value a reading is of, as it names its places and what is read of it.
     *
     * <p>A declaration says what its places are and which rules it writes. A value no declaration
     * stands under — what a container holds, a string or a number — is its own value and nothing
     * else, and is read for what its container states of it. Said once, here, and not at every
     * place a reading asks.
     *
     * @param name       what a message calls the value
     * @param atTheValue whether the value is its own value, and not a record of fields
     * @param fields     what each name of the value is a place of, and of what type
     * @param bindings   the binding each name of the value stands for
     * @param opened     whether the reading goes into the value, which is a question about this
     *                   position and is asked once
     * @param rules      every rule the value's declaration was handed, none where there is none
     */
    private record ReadOf(String name, boolean atTheValue, Map<String, Type> fields,
                          Map<String, BindingId> bindings, boolean opened, PublishedRules rules) {

        /** A newtype's value is the same location as the newtype, so it is at no name of its own
         *  and its fields are the first step there is. */
        static ReadOf ofADeclaration(TypeSymbol.AtModule named, InvariantChecker c, Reach reach) {
            return new ReadOf(named.name(), DeclarationFacts.isNewtype(named, c.terms.newtypes()),
                    reach.read(c.clauses.fieldsOf(named)), reach.read(c.clauses.bindingsOf(named)),
                    !reach.stopAt().contains(named), c.clauses.of(named));
        }

        static ReadOf ofAnElement(Inherited inherited) {
            return new ReadOf("a value no declaration stands under", true,
                    Map.of(ElementStatements.THE_VALUE, inherited.type()),
                    Map.of(ElementStatements.THE_VALUE, inherited.binding()), true,
                    new PublishedRules(List.of(), true));
        }
    }

    /**
     * The rules a container states of every element, brought to the value one of its elements is.
     *
     * <p>Read as clauses of that value in addition to any it has of its own, and kept out of the
     * reading a declaration has wherever it is asked: what holds of an element holds of it where the
     * container is, and the same declaration elsewhere has no such rule.
     *
     * @param type       what the element is, which is what no declaration says where it has none
     * @param guarantees what the container states of every element
     */
    record Inherited(Type type, List<ElementGuarantee> guarantees) {

        Inherited {
            if (type == null || guarantees.isEmpty()) {
                throw new IllegalArgumentException(
                        "an element inherits something from its container, and is of some type");
            }
            guarantees = List.copyOf(guarantees);
        }

        /**
         * The binding the element is read through: the parameter the container's first statement
         * names it by. A value no declaration stands under has no binding of its own, and this is
         * the element as that statement spoke of it; every other statement's parameter is put for
         * it in {@link ElementStatements}.
         */
        BindingId binding() {
            return guarantees.getFirst().predicate().params().getFirst().binding();
        }
    }

    /**
     * Every name a reading wrote, which is every name that answers to either subject.
     *
     * <p>A number is called one thing by the interval algebra and another by everything else, and
     * the two are filed as they are found — so a walk over one of the maps would leave a name held
     * only by the other answering from a default, which is the widest thing there is to say and is
     * said about a place a clause may well have narrowed.
     *
     * <p>The keys and then the atoms, which is the keys: an atom is named from a body key, so a
     * name with an atom has a key and the second pass adds nothing. A size has no key and is not
     * one of these — it is a number taken of what stands at a name. So the order is the walk's, and
     * the walk's is the declaration's.
     */
    private static Set<RuleKey> written(Map<RuleKey, FactSubject> atoms,
                                        Map<RuleKey, FactSubject> keys) {
        Set<RuleKey> out = new LinkedHashSet<>(keys.keySet());
        out.addAll(atoms.keySet());
        return out;
    }

    /** Both subjects the name {@code path} answers to — see {@link Seeded#named}. Over the two maps
     *  rather than over a reading, so that the reading itself can be answered for before there is
     *  one to ask. */
    private static List<FactSubject> named(Map<RuleKey, FactSubject> atoms,
                                           Map<RuleKey, FactSubject> keys, RuleKey path) {
        List<FactSubject> names = new ArrayList<>();
        FactSubject atom = atoms.get(path);
        if (atom != null) {
            names.add(atom);
        }
        FactSubject key = keys.get(path);
        if (key != null) {
            names.add(key);
        }
        return names;
    }

    /**
     * Every name every position of this value answers to, keyed by the position.
     *
     * <p>The names alone, and never a count's. What a count is is a number taken of what stands at
     * a name, and where it stops is settled by a reading of its own ({@link BoundaryState}) — put
     * in here, one path would carry two orders and whichever was met last would be the one a line
     * was drawn from.
     */
    private static Map<RuleKey, List<FactSubject>> aliasesOf(Map<RuleKey, FactSubject> atoms,
                                                             Map<RuleKey, FactSubject> keys) {
        Map<RuleKey, List<FactSubject>> out = new LinkedHashMap<>();
        written(atoms, keys).forEach(path -> out.put(path, named(atoms, keys, path)));
        return out;
    }

    /** The atom of a count that may not be there, which every lookup of one wants. */
    private static FactSubject atomOf(FieldDomains.Counted counted) {
        return counted == null ? null : counted.atom();
    }

    /** How many alternatives a reading came to, a reading that admits nothing holding none. */
    private static int heldApart(AdmissibleValues<FactSubject> values) {
        return values.held() instanceof AdmissibleValues.Held.Alternatives<FactSubject> it
                ? it.boxes().size() : 0;
    }

    /**
     * The atom each position under {@code value} is named by, keyed by the path it is reached at.
     *
     * <p>The walk {@link PathEngine#seedAt} took, over the same reads, so a position the seeding
     * put a bound on is a position this can name. Two levels down as well as one: a clause on a
     * record relates a field of a field to something, and the bound that leaves on it is read at
     * the path it sits at rather than at the record it happens to be inside.
     *
     * <p>A name wrapped round a value is not a step of the path ({@link Location#isStep}), which is
     * the rule the rest of this already reads by: the atom of {@code w.value.n} <em>is</em> the atom
     * of {@code w.n}, so naming the position {@code w.value.n} files it under a path nothing asks
     * about. Counted as a step, a wrapper was where the walk stopped, and every position under one
     * went unnamed — so the clauses of a record inside a newtype reached the domain and nothing could
     * ask for what they left.
     */
    private void name(Core value, RuleKey path, Type type, Denotations at, Symbols symbols,
                      int depth, Map<RuleKey, FactSubject> atoms, Map<RuleKey, Type> typeAt,
                      Map<RuleKey, FieldDomains.Counted> held, Map<RuleKey, FactSubject> keys) {
        // What the position is called, and the atom it is. Asked together, because where a position
        // is a number the domain carries the two are one identity read once — and this asks it of
        // every level of a chain, so reading it twice costs more than the chain is long.
        //
        // Both, because a position may have either or both, and which it has is `Terms.positionOf`'s
        // answer. What is done here is recording that answer; classifying the position's type again
        // would be a second table, and the two would agree until one of them learned something.
        Terms.Position position = terms.positionOf(value, at);
        FactSubject atom = position.atom();
        if (atom != null) {
            atoms.put(path, atom);
        }
        FactSubject key = position.key();
        if (key != null) {
            keys.put(path, key);
        }
        if (atom != null || key != null) {
            typeAt.put(path, type);
        }
        // And what a rule counting this position spoke about, which is not what the position is. A
        // list is no number and has no atom above; the count of it has one, and a reader asking how
        // much the position holds is asking about that one.
        // The atom and the operation it counts by, which are one value. What the clauses of a value
        // have words for is the position and how much it holds, and the second of those is one
        // operation — the one that counts what the position's type holds. A coordinate that recorded
        // only "not the value" brought a count and a number some other operation answers of the same
        // location to one name (#1027).
        ValueName countsIt = NumericMeasures.takenOf(type, terms.newtypeInners());
        FactSubject counted = countsIt == null ? null : terms.takenAtomOf(value, type, at);
        if (counted != null) {
            held.put(path, new FieldDomains.Counted(counted, countsIt));
        }
        // Through the names, to the value that has the fields. Each is read at the path it is worn
        // under, since wearing a name is not being somewhere else. How far the names reach is
        // `TypeOps`' answer and not a second walk of its own: a declaration that wraps its own kind
        // ends that walk, and a copy of it here is a place the two could come to disagree.
        Core inner = value;
        Type worn = type;
        for (TypeOps.Layer layer : TypeOps.newtypeChain(type, terms.newtypeInners())) {
            Type under = terms.newtypeInners().under(Type.ref(layer.named()));
            if (under == null) {
                break;
            }
            // One node however many names come off, since how many there are is as long as the
            // declarations chain.
            inner = Core.FieldProjection.then(inner, "value", under, NOWHERE);
            worn = under;
        }
        if (depth > GuaranteeWalk.FIELDS_SEEDED) {
            return;
        }
        // What a clause of this value may name is the reading's answer and not a second
        // classification here: a record's fields, and the part a sum's cases share, which is
        // readable on a value of the sum exactly as a field of a record is. Which of these names a
        // row writes a value at is somewhere else's question — a name every case of a sum spreads
        // is written at the sum and stands under each of the cases.
        //
        // A name still worn here is one the walk above could not take off, which is a declaration
        // that returns to itself. Its `value` is this very value, so following it names the same
        // thing again a step deeper than anything asks about.
        Map<String, Type> under = switch (ValueReading.of(
                worn, terms.newtypeInners(), terms.kinds(), symbols, terms.sums())) {
            case ValueReading.AtAValue read -> read.named();
            // Every name that comes off has come off above, so a name still worn is a declaration
            // that returns to itself: what it wraps is the value already being read, and reading it
            // again names that value at a path one `value` deeper than anything asks about.
            case ValueReading.UnderAName _ -> Map.of();
        };
        for (Map.Entry<String, Type> field : under.entrySet()) {
            name(Core.FieldProjection.then(inner, field.getKey(), field.getValue(), NOWHERE),
                    path.then(field.getKey()), field.getValue(), at, symbols, depth + 1,
                    atoms, typeAt, held, keys);
        }
    }

    /**
     * The rules about a container and a place beside it that the builders of {@code named} keep,
     * by the subjects the positions are filed under: the same rules, read the same way, as the
     * builders are told ({@link FieldDomains#entriesHeldAt}, {@link FieldDomains#sidesBalancedAt}).
     */
    private static StatedByClauses.BuiltFor builtFor(
            TypeSymbol.AtModule named, Map<RuleKey, FactSubject> atoms,
            Map<RuleKey, FactSubject> keys, Map<FactSubject, List<List<String>>> keptApart,
            RuleReadingContext world) {
        RuleReadingSource source = world.source();
        Map<FactSubject, Set<FactSubject>> entryKeys = new LinkedHashMap<>();
        // Of the maps whose keys are free: a map the builders hold to an entry under a key they may
        // not be able to for the key chosen is one whose key the rule does say something of.
        EntryHeld.freelyKeyedOn(named, world).forEach((map, requirements) -> {
            for (FactSubject container : subjectsAt(map, atoms, keys)) {
                // A map keyed by a value written has no free key, so every key here is a place.
                for (EntryHeld.Requirement each : requirements) {
                    each.key().place().ifPresent(at ->
                            entryKeys.computeIfAbsent(container, _ -> new LinkedHashSet<>())
                                    .addAll(subjectsAt(at, atoms, keys)));
                }
            }
        });
        // A list whose elements are also kept apart is not balanced by the builders: they make the
        // elements differ in the side and the amount, and keep nothing else apart.
        Set<FactSubject> lists = new LinkedHashSet<>();
        SidesBalanced.writtenOn(named, source).keySet().forEach(list -> {
            for (FactSubject each : subjectsAt(list, atoms, keys)) {
                if (!keptApart.containsKey(each)) {
                    lists.add(each);
                }
            }
        });
        Set<FactSubject> noEntryHolds = new LinkedHashSet<>();
        for (RuleKey map : EntryHeld.askingForNoEntry(named, world)) {
            noEntryHolds.addAll(subjectsAt(map, atoms, keys));
        }
        return new StatedByClauses.BuiltFor(entryKeys, lists, noEntryHolds);
    }

    /** Every subject the position at {@code path} is filed under. */
    private static List<FactSubject> subjectsAt(RuleKey path, Map<RuleKey, FactSubject> atoms,
                                                Map<RuleKey, FactSubject> keys) {
        List<FactSubject> out = new ArrayList<>();
        if (keys.get(path) != null) {
            out.add(keys.get(path));
        }
        if (atoms.get(path) != null) {
            out.add(atoms.get(path));
        }
        return out;
    }

    /**
     * What the builders of each position of a value of {@code named} keep its elements apart at,
     * for the positions where they keep anything apart ({@link ElementsApart#keptAt}).
     *
     * <p>Asked of the builders' reading: the containers composed for a position are what the
     * reading of how its elements stand to each other speaks for. Each name's rules are read once
     * for the whole value, however many of its positions pass through the name.
     */
    private static Map<FactSubject, List<List<String>>> keptApartAt(
            TypeSymbol.AtModule named, Map<RuleKey, FactSubject> atoms,
            Map<RuleKey, FactSubject> keys, Map<RuleKey, Type> typeAt, RuleReadingSource source) {
        Map<TypeSymbol.AtModule, Map<RuleKey, List<List<String>>>> written = new HashMap<>();
        Map<FactSubject, List<List<String>>> out = new LinkedHashMap<>();
        typeAt.forEach((path, there) -> {
            List<List<String>> kept = ElementsApart.keptAt(named, path, there,
                    each -> written.computeIfAbsent(each,
                            declared -> ElementsApart.writtenOn(declared, source)),
                    source);
            if (kept.isEmpty()) {
                return;
            }
            // Under every name the position has, as the reading files a clause under whichever
            // it recognised ({@link #positions}).
            FactSubject key = keys.get(path);
            if (key != null) {
                out.put(key, kept);
            }
            FactSubject atom = atoms.get(path);
            if (atom != null) {
                out.put(atom, kept);
            }
        });
        return out;
    }

    /**
     * The type at each position of a value, keyed by what that position is called.
     *
     * <p>Every position that has a name, and not only the ones that are numbers. Which values a
     * boolean or an enumeration has is as much an answer as which values an integer has, and a
     * reading keyed by the numeric atoms alone had no word for the first two. Where a position has
     * both names — a number is called one thing by the interval algebra and another by everything
     * else — both are filed, since a clause reaching it may be recognised by either.
     */
    private static Map<FactSubject, Type> positions(Map<RuleKey, FactSubject> atoms,
                                             Map<RuleKey, FactSubject> keys,
                                             Map<RuleKey, Type> typeAt) {
        Map<FactSubject, Type> out = new LinkedHashMap<>();
        typeAt.forEach((path, type) -> {
            FactSubject key = keys.get(path);
            if (key != null) {
                out.put(key, type);
            }
            FactSubject atom = atoms.get(path);
            if (atom != null) {
                out.put(atom, type);
            }
        });
        return out;
    }

    /**
     * One end a clause places on one coordinate of a value, and the declaration that placed it.
     *
     * <p>Separate from the bounds a projection leaves, because placing an edge and taking one in are
     * separate acts (ADR-0090). {@code a < b} beside {@code b <= 10} leaves {@code a} stopping at 9
     * and places nothing on it: that 9 is where {@code b} stops, and a position whose only limit is
     * another position's is one the model draws no line through. Only what is here may be a line.
     *
     * @param at       where the coordinate sits, read from the value these are of, and which of the
     *                 numbers there this end is on — a count taken of the position, or its value
     * @param statement which statement of which conjunct placed it, which is what names the line.
     *                 The clause and not the declaration it is on: two clauses of one declaration
     *                 placing an end at one value are two rules a row could be owed to, and held as
     *                 declarations they came back as one. And the statement and not the conjunct:
     *                 one conjunct states as many rules as the reading arrives at inside it, and
     *                 each of them places its own end
     * @param stands   where, and in which reading, the part that placed it is. One part states as
     *                 many rules as its author wrote into it and each of them stands somewhere, so
     *                 what says which of them this end came of is the place; and a rule is read
     *                 once per place the walk opens a value at, so which reading placed it is the
     *                 other half of the same answer
     */
    record Direct(NumberAt<RuleKey> at, InvariantStatementId statement, InvariantBound bound,
                  ReadingPlace stands) {

        /** What the value's rules call where the end was placed. Never which end it is: one name
         *  carries more than one number and {@link #at} is what says which of them this is. */
        RuleKey path() {
            return at.position();
        }

        /** Which conjunct the statement is of, which is what a rule is named by. Read off the
         *  statement rather than carried beside it: the two would be free to disagree about which
         *  conjunct a statement belongs to. */
        PartId<RuleRef.Invariant> part() {
            return statement.part();
        }
    }

    /**
     * Which of the readings this walk opened one is.
     *
     * <p>Issued by the walk that opens them, counted from nought, and meaning nothing away from it
     * — a reading of one declaration and a reading of another are both the first thing their walk
     * did. What pairs it with the declaration is the walk holding both.
     *
     * <p>Here so that two readings are two because the walk opened two, and not because the trees
     * a substitution built for them happen to differ. A clause is read once per place the walk
     * opens a value at, and what each of those made of a part is the reading's own; told apart by
     * the representation instead, two readings that arrived at the same tree would be one, and
     * which of them that was would be a fact about the substitution.
     */
    record ReadingId(int ordinal) {

        ReadingId {
            if (ordinal < 0) {
                throw new IllegalArgumentException("a reading is counted from zero: " + ordinal);
            }
        }

        @Override
        public String toString() {
            return "reading #" + ordinal;
        }
    }

    /**
     * One place in one reading of a clause, which is what an answer about a part is filed under.
     *
     * <p>An occurrence is a coordinate of a clause and every clause has a first one, so it says
     * where without saying whose. A rule is read once per place the walk opens a value at, and what
     * each of those readings made of the place it stands at is that reading's — the same rule read
     * at {@code was} and at {@code now} raises the questions of {@code was} at one and of
     * {@code now} at the other, and they are two answers about one written conjunct.
     *
     * <p>Which is what the node used to say and what saying only the coordinate leaves out. Each
     * reading walked the tree a substitution built for it, so the node was where and whose at once;
     * held apart, both halves have to be here.
     */
    record ReadingPlace(ReadingId reading, ClauseOccurrence at) {

        ReadingPlace {
            if (reading == null || at == null) {
                throw new IllegalArgumentException("a place is somewhere, in some reading");
            }
        }

        @Override
        public String toString() {
            return reading + " " + at;
        }
    }

    /**
     * What a conjunct handed to the next reading is one of: which part of which rule, and where in
     * that part the comparison stands.
     *
     * <p><b>The occurrence, because one authored part states more than one comparison.</b> A denial
     * is carried to the leaves as a clause is read, so a conjunction an author wrote as a denied
     * choice is one part and two comparisons — and both are handed on, because each is a rule the
     * reading that draws lines has something to do with. Named by the part alone, the second is the
     * first said again and the reading below never sees it.
     *
     * <p><b>And the place is not here, because one conjunct read twice is one conjunct.</b> A rule
     * is read once per place the walk opens a value at, so a record holding two of a type is two
     * readings of that type's clause — one written rule, and a row is owed for it once. Named by
     * the place as well, each reading would hand on its own and the model would owe a row per
     * place it happens to be carried to.
     *
     * <p>Which is why this is neither {@link ReadingPlace} nor {@link PartId} but the statement:
     * one hand-over per comparison the reading arrived at inside a conjunct, however many places
     * that conjunct was read at.
     */
    record HandOver(InvariantStatementId statement) {

        HandOver {
            if (statement == null) {
                throw new IllegalArgumentException(
                        "a conjunct handed on is part of some rule, somewhere in it");
            }
        }
    }

    /**
     * One clause reaching a value, rebased onto the positions of that value, which clause it is,
     * and the parts its author wrote it in.
     *
     * <p>The clause is what the readings of values and of order are asked about: its conjuncts meet
     * inside one reading, and a branch one of them rules out is ruled out there. The parts are what
     * a line drawn on a position is attributed to, and each of them is a subtree of that same
     * reading — carrying which part of the clause it is, settled where the clause was split.
     *
     * <p>And which reading of them this is ({@link ReadingId}), because what it made of each part
     * is its own and a rule is read once per place the walk opens a value at.
     *
     * <p>Which rule the clause is of is said by the parts and is not kept beside them. A part
     * carries the rule it is a conjunct of, so a reading that held one as well would be keeping the
     * same fact twice — and two of them can be built disagreeing, which is a reading filing an
     * answer under one rule while describing another.
     */
    record Written(ReadingId opened, Core clause, ClauseView view,
                   Map<PartId<RuleRef.Invariant>, Map<ClauseOccurrence, PartAsRead>>
                           constrained,
                   Map<ClauseOccurrence, ReadByClauses.OfAPart> adopted,
                   Map<PartId<RuleRef.Invariant>, WorkingOutNeeds> workedOut) {

        Written {
            constrained = Map.copyOf(constrained);
            workedOut = Map.copyOf(workedOut);
        }

        /**
         * Hashed by which reading it is, which two that are equal share.
         *
         * <p>The clause and what the reading made of it are trees and tables, and hashing them is a
         * walk of all of them at every lookup of a reading by itself: as long as the clause is,
         * and the clause of a chain of values is as long as the chain. What tells one reading from
         * another is its number, and the rest is compared only between two that share one.
         */
        @Override
        public int hashCode() {
            return opened.hashCode();
        }

        /** The clause {@code authored} was written in, as {@code world} holds it, with what the
         *  reading that built it made of each occurrence of each part it holds. */
        static Written of(ReadingId opened, Core clause, List<Clauses.StatedPart> authored,
                          PartsLeftOut world,
                          Map<PartId<RuleRef.Invariant>,
                                  Map<ClauseOccurrence, PartAsRead>> constrained) {
            if (authored.isEmpty()) {
                throw new IllegalArgumentException("a clause reaching a value is written in parts");
            }
            return new Written(opened, clause, world.viewOf(authored), constrained, Map.of(),
                    Map.of());
        }

        /**
         * The same reading, with what a run needs of the numbers to work each of its parts out.
         *
         * <p>Held by the reading it is an account of, for the reason {@link #alsoAdopting} is: it is
         * read once what holds where the value is built is known, which is after the reading of the
         * clause was made.
         */
        Written alsoWorkedOut(Map<PartId<RuleRef.Invariant>, WorkingOutNeeds> needs) {
            return new Written(opened, clause, view, constrained, adopted, needs);
        }

        /** What a run needs to work the part {@code part} out, or null where this reading did not
         *  ask — which is not the same as its needing nothing. */
        WorkingOutNeeds workedOutAt(PartId<RuleRef.Invariant> part) {
            return workedOut.get(part);
        }

        /**
         * The same reading, with the account it came to once every branch of the value was decided.
         *
         * <p>Held by the reading it is an account of. A clause is read once per place the walk
         * opens a value at, and the readings of one rule walk trees a substitution built for each
         * of them — so an account of all of them together is told apart by nothing but which
         * objects those substitutions happened to allocate.
         */
        Written alsoAdopting(
                List<Map.Entry<ClauseOccurrence, ReadByClauses.OfAPart>> account) {
            Map<ClauseOccurrence, ReadByClauses.OfAPart> out = new LinkedHashMap<>();
            account.forEach(each -> out.put(each.getKey(), each.getValue()));
            return new Written(opened, clause, view, constrained,
                    Collections.unmodifiableMap(out), workedOut);
        }

        /** What this reading made of the part at {@code at}, or null where it read no such part —
         *  which is not the same as having read it and made nothing of it. */
        ReadByClauses.OfAPart adoptedAt(ClauseOccurrence at) {
            return adopted.get(at);
        }

        /**
         * What the reading that built this made of one occurrence of one of its parts, or null
         * where it read no such occurrence — which is not the same as having read it and made
         * nothing of it.
         *
         * <p>Held by the reading that made it rather than looked up in a table every reading
         * writes into. A clause is read once per place the walk opens a value at, so a table
         * holding all of them together has to say which reading each entry came from — and the
         * only thing that said so was which objects a substitution happened to allocate.
         */
        PartRead read(PartId<RuleRef.Invariant> part, ClauseOccurrence at) {
            Map<ClauseOccurrence, PartAsRead> said = constrained.get(part);
            PartAsRead one = said == null ? null : said.get(at);
            return one == null ? null : one.said();
        }

        /** Which rule of the model this is — see {@link ClauseView#rule}. */
        RuleRef.Invariant from() {
            return view.rule();
        }

        /**
         * The parts of it this reading's world holds, which is what every walk over this clause
         * reads.
         *
         * <p>The only parts a walk can reach from here. What the author wrote is spent above, on
         * naming the rule; offered beside these, a walk would have both lists and would have to be
         * written to take the right one — which is what left the connectives composed over
         * conjuncts every walk beside them had left out.
         */
        List<Clauses.StatedPart> parts() {
            return view.present();
        }

        /**
         * The clause as it comes out where each part {@code settled} names holds or fails as it
         * says, every other part as written — or null where a part named is not one this can put
         * in place.
         *
         * <p>Each such part is put in place at its own node, by the value of the node at which it
         * holds or fails: a part denied holds where the node it denies is false. The rest of the
         * clause stays as it was written, with the bindings it is read under and the order it is
         * worked out in, so a binding the part names nothing of is still worked out, and one that
         * stops a run still stops it. What comes out is the clause as one part of it stands with the
         * others answered: a question about one part of a clause asked of the whole of it, which
         * holds the other parts to the same values.
         */
        Core withPartsSettled(Map<PartId<RuleRef.Invariant>, Boolean> settled) {
            Map<Core, Core> at = new IdentityHashMap<>();
            for (Clauses.StatedPart each : parts()) {
                Boolean holds = settled.get(each.id());
                if (holds == null) {
                    continue;
                }
                if (!(each.of() instanceof ClauseExpr.Part part)) {
                    return null;
                }
                at.put(part.of(), new Core.Bool(holds == part.positive(), Type.BOOL,
                        part.of().pos()));
            }
            if (at.size() != settled.size()) {
                return null;
            }
            return replaced(clause, at);
        }

        /** {@code e} with each node {@code at} names, the very node, put in place of. */
        private static Core replaced(Core e, Map<Core, Core> at) {
            Core put = at.get(e);
            return put != null ? put
                    : Core.mapAll(e, child -> replaced(child, at), name -> name);
        }
    }

    /**
     * Which statement each occurrence of {@code reading}'s tree is written in, and so which
     * conjunct its author wrote ({@link InvariantStatementId#part}).
     *
     * <p>The statement because it is what a reading takes in or leaves standing, and a conjunct
     * states more than one wherever a helper's body joined two rules or a denial was carried into a
     * choice. Numbered by the one walk that numbers them ({@link ConjunctStatements}), which is the
     * numbering every reading of the clause is handed; counted here as well, the two would disagree
     * the day either changes what a conjunct states.
     *
     * <p>The occurrences inside a statement and no others. A reading decides at a leaf it read or
     * at a choice it took whole, and both are inside the statement that holds them; a conjunction
     * or a binding above the statements is where none of them decides anything, and a fact said to
     * be decided there is refused ({@link #wroteIt}) rather than spread over every statement.
     */
    static Map<ClauseOccurrence, InvariantStatementId> statementsOf(Written reading) {
        Map<ClauseOccurrence, InvariantStatementId> out = new HashMap<>();
        reading.parts().forEach(part -> ConjunctStatements.of(part)
                .forEach(each -> under(each.said(), each.statement(), out)));
        return out;
    }

    /**
     * Every occurrence of {@code shape} filed under {@code in}, which is what it is written in.
     *
     * <p>Over the shape and not over what some reading of it happened to reach. A walk that stopped
     * where a reading did would leave the coordinates it never got to naming no part, and what was
     * decided under a choice it gave up at is exactly what has to cross.
     */
    private static void under(ClauseExpr shape, InvariantStatementId in,
                              Map<ClauseOccurrence, InvariantStatementId> out) {
        out.put(shape.at(), in);
        switch (shape) {
            case ClauseExpr.Leaf _ -> { }
            case ClauseExpr.Joined it -> {
                under(it.left(), in, out);
                under(it.right(), in, out);
            }
            case ClauseExpr.Scoped it -> under(it.body(), in, out);
        }
    }

    /**
     * What its author wrote {@code at} in, refusing a coordinate of no part of the reading.
     *
     * <p>Every coordinate that reaches here was handed out by the same reading, so one that names
     * no part of it is this compiler's two answers disagreeing rather than a fact about a model.
     * Answered with nothing, what a rule is answerable for would be filed under no part and a
     * report would have nowhere to send anybody.
     */
    private static InvariantStatementId wroteIt(
            ClauseOccurrence at, Map<ClauseOccurrence, InvariantStatementId> wrote) {
        InvariantStatementId in = wrote.get(at);
        if (in == null) {
            throw new IllegalStateException(
                    "a reading decided something at " + at + ", which is no part of it");
        }
        return in;
    }

    /** Each of {@code behind}'s choices, as what a reader is owed and where they go about it. */
    private static Set<ChoiceToLift> wroteAll(
            EndsLeftOpen.Behind behind, Map<ClauseOccurrence, InvariantStatementId> wrote) {
        Set<ChoiceToLift> out = new LinkedHashSet<>();
        behind.named().forEach(choice -> out.add(new ChoiceToLift(choice.writtenAs(),
                RuleSite.at(choice.writtenAs().origin(),
                        wroteIt(choice.writtenIn(), wrote).part()))));
        return out;
    }

    /**
     * How much an allowance has spent in all, for holding an answer to what it spent between two
     * moments.
     *
     * <p>One number and not a purse for every position this reading knows about. A purse belongs
     * to a factor, and which factors there are is settled by the rules rather than before them, so
     * a list of the expected ones would leave out the one an equality made.
     */
    private static int spentBy(Allowance<FactSubject> allowed) {
        return allowed.spentSoFar();
    }

    /**
     * Whether the value a stop left unread is one every value of what is being read has.
     *
     * <p>Two questions are asked of one stop and they do not have one answer. What a position admits
     * is short wherever a rule about it went unread; whether an edge may be promised is about what a
     * construction has to satisfy, and a rule about a value the construction need not make refuses
     * nothing at an edge of a field it must.
     *
     * <p>Which of the two a stop was is known where the stop is taken and nowhere after it, so it is
     * said there. Read off the path instead, a reader would be deciding from a spelling what the
     * walk knew.
     *
     * <p><b>Asked only of a stop, and never of a handing on.</b> Every way a walk stops short
     * leaves its rules unread and this says how much of the position they were about; whether some
     * rule below belongs to a reading opened elsewhere is a separate answer the reading gives beside
     * what it read ({@link Gathering#handedOn}). Nothing here decides that, and a position may
     * truthfully be both.
     */
    enum Borne {

        /** A construction has to make this value, so a rule under it can refuse the construction. */
        BY_EVERY_VALUE,

        /**
         * A value the construction need not make, so a rule under it refuses no construction.
         *
         * <p>The same reach {@link #BY_EVERY_VALUE} has, and for the same reason: a rule four records
         * down the required chain refuses the outermost construction exactly as one on its own
         * fields does.
         *
         * <p>Which stops leave this is {@link PathEngine#leftBy}'s answer. What is worth knowing
         * here is that a required field of a type already entered comes back with this word and is
         * borne by every value: such a value cannot be built — a record that must hold its own kind
         * has no values — so no construction and no edge is decided by the answer. A model that
         * could be built there is one this would have to be told apart from.
         */
        BY_SOME_VALUES
    }

    /**
     * Told what a walk over a value gathers, as it gathers it.
     *
     * <p>What it found and what it lost, because the second is not visible in the first. A clause
     * that states nothing the check can read is dropped before any reading sees it, and which
     * position it governed is what is not known about it — so a collector told only of the clauses
     * that arrived would take them for every clause there is, and answer for a declaration on the
     * strength of rules it never saw.
     */
    interface Gathering {

        /**
         * The clause {@code from}, rebased onto the positions of the value being read, and the
         * parts its author wrote it in.
         *
         * <p>Both, because two readings ask for two things about one clause: what it states is read
         * as one thing, and what an author is answerable for is a part. The parts arrive carrying
         * which part of the clause each is, so nothing here has to work that out of the tree.
         *
         * @param spokenFor the positions the reading that builds the numeric constraints took it in
         *                  about, said by that reading. Handed over here rather than worked out
         *                  afterwards: what a reading adopted is the reading's to say, and a caller
         *                  deciding it from the clause's shape is guessing at another reader's
         *                  semantics
         * @param readAt    the bindings the clause was read under
         */
        void gathered(RuleRef.Invariant from, Core clause, List<Clauses.StatedPart> parts,
                      Map<PartId<RuleRef.Invariant>, Map<ClauseOccurrence, PartAsRead>>
                              constrained,
                      Set<FactSubject> spokenFor, Denotations readAt);

        /**
         * A rule of this value that reached no reading, either because it could not be stated or
         * because the walk did not go where it is written.
         *
         * <p>Which rule is not said, and there is nothing to say: a clause that could not be stated
         * is one whose position is exactly what is unknown about it, and a subtree that was not
         * entered holds rules nobody here has read. What a collector does with it is the same
         * either way.
         *
         * <p>Which is true of the rule and was taken for true of the cause. What stopped is
         * {@link RulesMissed}, and it is carried rather than turned into what it costs: a collector
         * that wants to know whether a wider run would get past it has to be able to ask, and a
         * {@link Borne} is the answer to a different question.
         */
        void missed(RuleKey path, RulesMissed why);

        /**
         * A position where this reading ends and the rules under it become another reading's.
         *
         * <p>Not a rule missed. Nothing is declared at the position for this reading to take in,
         * and what is written under it is written about a value one position down, where a reading
         * of that declaration is opened and a row meets it. Which stops arrive here is
         * {@link PathEngine#leftBy}'s answer.
         *
         * <p>So this is an obligation and not a finding: something has to have taken the rules over,
         * and whoever walks the positions is the only one who can say whether anything did. Recorded
         * as a miss, the position above reported a rule nobody could ever discharge, because the
         * walk had gone to the rule at the position below (#1072). Read as nothing at all, a
         * position under which no reading was ever opened would claim to have read rules it never
         * saw.
         */
        void handedOn(RuleKey path);

    }

    /**
     * What the rest of the rules leave a place of the declaration being read, one conjunct left
     * out, for the declaration's own reading while it is made.
     *
     * <p>What a relation asks of the places it is written over is what the rest of the rules leave
     * them, since what it leaves them itself is what the relation is being asked about. Each
     * conjunct asked about is read again once, without it, and each place asked of once: a clause
     * is read at every place the walk opens a value at, and asks again each time.
     *
     * <p>The reading made without a conjunct borrows the machines this reading has come to when it
     * is asked, and what it builds stays with it rather than in what this reading comes to
     * ({@link FieldDomains#withoutParts}). It asks nothing of the kind itself, so none is made
     * inside another. Handed down the walk and not kept: it holds this reading's own answers,
     * which nothing outlives the reading with.
     */
    static final class WithoutAPart {

        private final TypeSymbol.AtModule named;
        private final Inherited inherited;
        private final RuleReadingContext world;
        private final StringMachineAnswers machines;
        private final Map<PartId<RuleRef.Invariant>, FieldDomains> read = new HashMap<>();
        private final Map<PartId<RuleRef.Invariant>, Map<RuleKey, Optional<NumericDomain.Bounds>>>
                runs = new HashMap<>();

        WithoutAPart(TypeSymbol.AtModule named, Inherited inherited, RuleReadingContext world,
                     StringMachineAnswers machines) {
            this.named = named;
            this.inherited = inherited;
            this.world = world;
            this.machines = machines;
        }

        /** A run every value of which the rules other than {@code part} leave the value at
         *  {@code place}, or null where none is shown ({@link FieldDomains#wholeRunAt}). */
        NumericDomain.Bounds runAt(PartId<RuleRef.Invariant> part, RuleKey place) {
            return runs.computeIfAbsent(part, _ -> new HashMap<>())
                    .computeIfAbsent(place, at -> Optional.ofNullable(read.computeIfAbsent(part,
                            each -> FieldDomains.withoutParts(named, inherited, world, Set.of(each),
                                    machines.facts()))
                            .wholeRunAt(at)))
                    .orElse(null);
        }
    }

    /**
     * What each rule's own tree came to, once every branch of the value is decided.
     *
     * <p>What a part of a rule came to is not here. That is the reading's own and is held by the
     * reading that made it ({@link Written#adoptedAt}), because a rule is read once per place the
     * walk opens a value at and an answer about a part means nothing without saying which of those
     * readings said it.
     *
     * @param byRule  what each rule's own tree came to, which is the only thing that answers what
     *                that rule did to a position. The declaration's answer is met from every rule
     *                reaching the position, so a reader taking it for one rule's would lend a rule
     *                that narrows nothing whatever its neighbours narrowed
     */
    record RulesRead(Map<RuleRef.Invariant, ReadByClauses.OfARule> byRule) {

        /** What {@code rule}'s own tree left, or null where no reading answered over it. */
        ReadByClauses.OfARule ruleIn(RuleRef rule) {
            return byRule.get(rule);
        }
    }

    /**
     * A part of a rule that the readings which seeded the value never read.
     *
     * <p>The seeding hands the whole clause to the readings this walk goes back over, so the two
     * meet the same parts. Where they do not, what one of them says about a conjunct is being asked
     * for a conjunct it never saw — and read as "nothing constrained here" it would answer for the
     * position that conjunct names.
     *
     * <p>Not a rule this reading declines. The seeding hands over the same clause the readings went
     * back over, so the two meet the same parts by construction — and where they do not, both of
     * this compiler's accounts of one clause are standing and they are not the same clause. A value
     * that came back with nothing to say for that reason reads exactly like a value whose rules were
     * all read.
     */
    static final class APartNoReadingSaw extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        APartNoReadingSaw(Core part) {
            super("a part of a rule the readings that seeded it never read: " + part);
        }
    }

    /** What one reading of one part came to, as the reading itself says it. */
    static PartRead partRead(Predicates.Owed said) {
        List<NumericConstraint> stated = new ArrayList<>();
        for (Predicates.Part eachC : said.parts()) {
            if (!(eachC instanceof Predicates.Part.Carried carriedC)) {
                continue;
            }
            Predicates.Clause c = carriedC.clause();
            if (c.numeric() != null) {
                stated.add(c.numeric());
            }
        }
        // What the predicate says of its arguments is stated of them as well, and a projection
        // taking the clause has to hold it to say it holds the clause.
        stated.addAll(said.following());
        return new PartRead(Predicates.subjectsIn(said), Predicates.narrowableIn(said), stated);
    }

    /**
     * What the reading that builds the bounds made of one part of one rule.
     *
     * <p>What it was handed and not what the state looked like afterwards. A loss read off the
     * difference between two states is a loss the second occurrence of cannot be seen — the domain
     * holds which kinds of loss an atom has and not how many times each happened, so a second hole
     * dropped at an atom that already has one adds nothing to look for. And a loss is in any case a
     * fact about the step it happened at, while what a reader wants is whether the projection ends
     * up holding the rule. Both are answered by keeping what was given and asking the projection
     * this reading ended with, which is neither a second reading of the clause nor a summary of the
     * states in between.
     *
     * @param constrained the positions this part was read as speaking of, by any channel
     * @param narrowable  the atoms it was handed a form for
     * @param stated      the forms themselves, to be asked of the projection at the end
     */
    record PartRead(Set<FactSubject> constrained, Set<FactSubject> narrowable,
                    List<NumericConstraint> stated) {

        PartRead {
            constrained = Set.copyOf(constrained);
            narrowable = Set.copyOf(narrowable);
            stated = List.copyOf(stated);
        }
    }

    /**
     * One clause reaching a value as it was read, kept until the fields' types are in and what a
     * run needs of the numbers to work it out can be told from what those already hold. A clause of
     * the declaration, or of the type of a value inside it: each is worked out wherever a value of
     * the declaration is made, and stops the making of it alike.
     *
     * @param reading which of the readings it is, where what that comes to is filed
     * @param view    the parts it was written in
     * @param at      the bindings it was read under
     */
    private record WorkedClause(int reading, ClauseView view, Denotations at) {}

    /**
     * One occurrence of a part as that reading read it: the shape it is, and what the reading made
     * of it.
     *
     * <p>The shape and not the node alone. A reader of this asks what the occurrence is written as
     * and which nodes it was spelled as, and the shape is where that is already answered; read off
     * the node, it would be the connectives recognised a second time.
     */
    record PartAsRead(ClauseExpr of, PartRead said) {}

    /**
     * A coordinate a clause reaching this value could be about.
     *
     * <p>The term itself, and not a path beside a flag saying a number was taken of it. A number
     * taken of a position is taken <em>by an operation</em>, and this reading knows which — a
     * {@code Counted} is recorded with it. Summarised as a boolean on the way out, two operations
     * over one path came back as one coordinate, and every reader downstream had a path and a flag
     * where the model had a term.
     *
     * @param carrier what its values are ordered on, or null where nothing here draws a line on
     *                them. Here rather than left out, because a coordinate is a coordinate whether
     *                or not an end can be read on it: gated on having one, a rule written about a
     *                position no line is drawn on named nothing, and the reading that could say so
     *                had never heard of the position
     */
    private record Coordinate(NumberAt<RuleKey> at, Carrier carrier) {

        /** What the value's rules call it. Never what it is: two numbers can be taken at one name,
         *  and {@link #at} is what tells them apart. */
        RuleKey path() {
            return at.position();
        }
    }

    /**
     * The numbers the clauses of one value can be about, each under the name they write for it, and
     * the same names held as chains, so that a chain of names read off the value can be asked which
     * of its shorter chains names one of them without naming each.
     *
     * <p>Made together and carried together, so the chains are of this table's names and no other.
     *
     * @param byPath every name a place is written under, the place's own value and every number
     *               taken of it alike. Made with the table: every statement of every clause asks it,
     *               and worked out per statement it was a walk of the whole table each time
     * @param readBack the numbers an operation answers of a place that the values there are read
     *               back out of ({@link DerivedNumber#holdsTheValuesOf}), under the name the clauses
     *               write for each. Apart from {@code byName} because they are no number the place
     *               has: an end is placed on, a form is read over and a relation is drawn between
     *               the numbers there, and none of those is said of a part of a date. A reader that
     *               wants these — which number one whole side of a comparison is, and the reading
     *               of the numbers an operation answers — asks for them by name
     * @param left   where the rules leave the numbers together, at the values the program works
     *               them out at
     */
    private record Coordinates(Map<FactSubject, Coordinate> byName, Term.Chains chains,
                               Map<RuleKey, Set<FactSubject>> byPath,
                               Map<FactSubject, DerivedNumber> readBack,
                               NumericDomain<FactSubject> left) {

        static Coordinates of(Map<FactSubject, Coordinate> byName,
                              Map<FactSubject, DerivedNumber> readBack,
                              NumericDomain<FactSubject> left) {
            List<Term> held = new ArrayList<>(byName.size());
            Map<RuleKey, Set<FactSubject>> byPath = new LinkedHashMap<>();
            for (Map.Entry<FactSubject, Coordinate> each : byName.entrySet()) {
                held.add(each.getKey().identity());
                byPath.computeIfAbsent(each.getValue().path(), _ -> new LinkedHashSet<>())
                        .add(each.getKey());
            }
            return new Coordinates(Collections.unmodifiableMap(byName), new Term.Chains(held),
                    Collections.unmodifiableMap(byPath), Collections.unmodifiableMap(readBack),
                    left);
        }

        /** Whether the rules together leave {@code number} one value. */
        boolean leaveOne(DerivedNumber number) {
            return number.leftBy(left, readBack).theOneNumber() != null;
        }

        Coordinate get(FactSubject name) {
            return byName.get(name);
        }

        /** The number {@code name} is where it is one the values are read back out of, or null. */
        Coordinate readBackAs(FactSubject name) {
            DerivedNumber number = readBack.get(name);
            return number == null ? null : new Coordinate(number.asNumber(), Carrier.WHOLE);
        }

        /** Every name {@code path} is written under, or none where this value has no such place. */
        Set<FactSubject> namesAt(RuleKey path) {
            return byPath.getOrDefault(path, Set.of());
        }

        boolean containsKey(FactSubject name) {
            return byName.containsKey(name);
        }

        Set<Map.Entry<FactSubject, Coordinate>> entrySet() {
            return byName.entrySet();
        }

        void forEach(BiConsumer<FactSubject, Coordinate> each) {
            byName.forEach(each);
        }
    }

    /**
     * What the clauses of one value place on its coordinates, and which declarations relate each of
     * them to something else.
     *
     * <p>The second is what says who took an edge in. A bound is moved by a clause comparing the
     * coordinate to another, and which declaration wrote that clause is not read off the value's own
     * name: the same relation can be written on the record, on a record inside it, or on a name
     * wrapped round either, and only the one that wrote it has anything to answer for.
     *
     * @param narrowers the declarations whose clauses compare each coordinate to something without
     *                  placing an end on it, outermost first. A declaration a module wrote, because
     *                  a clause is written on one: what reaches here is the {@code declaredOn} of
     *                  the clause's own reference, and a reader asking which module took an edge in
     *                  has the answer without a cast that could come back empty
     * @param raised    what each clause reaching this value raises, keyed on the rule it is.
     *                  Beside the ends rather than derived from them: a clause that placed no end
     *                  may have raised a question all the same, and a clause that placed one raised
     *                  more than the line. Nothing here says whether anything answered
     * @param raisedByPart the same, kept for each place in the rule's clause. A conjunction is one
     *                  rule the author wrote, and what it raises is what its conjuncts raise
     *                  together — so a reader that found one conjunct wanting and reached for the
     *                  rule's questions would name the positions of the conjunct written beside it
     *                  as well. Per place and not per part, because one part states as many rules
     *                  as its author wrote into it and each of them raises its own questions
     * @param naming    which parts of the clauses name each place, as the walk met them. What a
     *                  rule can refuse is a value of the places it names, so this is where a rule
     *                  the bounds do not state is shown to leave a position alone
     *                  ({@link FieldDomains#projectionAt})
     */
    record Reading(List<Direct> directs, List<FieldDomains.NoLine> noLines,
                   List<FieldDomains.WithoutAnEnd> withoutAnEnd,
                   List<FieldDomains.AboutOneCoordinate> aboutOneCoordinate,
                   Map<RuleKey, List<TypeSymbol.AtModule>> narrowers,
                   Map<RuleRef.Invariant, Required> raised,
                   Map<ReadingPlace, Required> raisedByPart,
                   Map<FieldDomains.BoundaryQuestion, FieldDomains.BoundaryStanding> standing,
                   Map<RuleKey, Set<PartReading>> naming) {

        /** The same, with {@code more} said of rules whose lines no value reaches. */
        Reading alsoWithoutALine(List<FieldDomains.NoLine> more) {
            if (more.isEmpty()) {
                return this;
            }
            List<FieldDomains.NoLine> both = new ArrayList<>(noLines);
            both.addAll(more);
            return new Reading(directs, Collections.unmodifiableList(both), withoutAnEnd,
                    aboutOneCoordinate, narrowers, raised, raisedByPart, standing, naming);
        }
    }

    /**
     * The numbers the clauses of one value can be about, each under the name they write for it.
     *
     * <p>Made before any clause is read, because two readings want it. The walk that classifies a
     * comparison asks which number a rule places its end on; the fold that reads the clause tree
     * asks which of the positions a leaf orders, so that a rule bounding a length is not taken for
     * one whose end nothing worked out. Built twice, the two would answer about two tables the day
     * one of them learned a number the other had not.
     *
     * @param left where the rules and their working out leave every number either speaks of, among
     *             which are the numbers an operation answers of a position that are no count of it
     */
    private Coordinates coordinatesOf(Map<RuleKey, FactSubject> atoms,
                                      Map<RuleKey, FactSubject> keys,
                                      Map<RuleKey, FieldDomains.Counted> held,
                                      Map<RuleKey, Type> typeAt,
                                      NumericDomain<FactSubject> left) {
        Map<FactSubject, Coordinate> byName = new LinkedHashMap<>();
        keys.forEach((path, key) -> {
            Carrier carrier =
                    Carrier.ofValue(typeAt.get(path), terms.declarations());
            byName.put(key, new Coordinate(NumberAt.valueOf(path), carrier));
            FactSubject atom = atoms.get(path);
            if (atom != null) {
                byName.put(atom, new Coordinate(NumberAt.valueOf(path), carrier));
            }
        });
        // A count is a whole number whatever it counts, so nothing about the container decides how
        // its sizes are spaced. The operation it is a count of comes from the reading that recorded
        // it: dropped here and rebuilt as "a number was taken", two operations over one path were
        // one coordinate and a report could not tell them apart.
        held.forEach((path, counted) -> byName.put(counted.atom(),
                new Coordinate(NumberAt.takenAsItStands(path, counted.by()),
                        Carrier.WHOLE)));
        // And, kept apart, the numbers an operation answers of a position that the values there are
        // read back out of ({@link DerivedNumber#holdsTheValuesOf}): a part of the date standing
        // there, and the remainder by a written divisor of a number made of what stands there.
        // Which of them a value has is which ones its clauses speak of, since a divisor is written
        // in a clause and not in a type.
        Map<FactSubject, RuleKey> positionOf = new LinkedHashMap<>();
        atoms.forEach((path, atom) -> positionOf.putIfAbsent(atom, path));
        Map<FactSubject, DerivedNumber> readBack = new LinkedHashMap<>();
        for (FactSubject each : left.atomsSpokenOf()) {
            DerivedNumber number = DerivedNumber.readBack(each, terms, positionOf::get,
                    path -> Carrier.ofValue(typeAt.get(path), terms.declarations()));
            if (number != null && !byName.containsKey(each)) {
                readBack.put(each, number);
            }
        }
        return Coordinates.of(byName, readBack, left);
    }

    /**
     * Which parts of the clauses reaching one value name each of its places, worked out the first
     * time a relation asks.
     *
     * <p>What a relation between two places leaves undivided turns on what the other place
     * reaches, and a place no part but the relation's own names reaches every value its type holds
     * where its type is all it is: every rule written about it, on its own type or on any value it
     * sits in, is a part reaching this value and naming it.
     */
    private final class PartsNaming {

        private final List<Written> stated;
        private final Denotations at;
        private final Coordinates byName;
        private Map<RuleKey, Set<PartReading>> named;
        private Map<RuleKey, Set<PartReading>> byPlace;
        /** Which places the parts tie together, made the first time a tie is asked about. */
        private TiedPlaces tied;

        PartsNaming(List<Written> stated, Denotations at, Coordinates byName) {
            this.stated = stated;
            this.at = at;
            this.byName = byName;
        }

        /** Whether {@code part} is the only part naming {@code path}, or a place at or under it,
         *  or one it is under — and was seen naming it, so that what is said rests on the walk
         *  having met the place and not on its having met nothing there. */
        boolean onlyNamedBy(RuleKey path, PartId<RuleRef.Invariant> part) {
            boolean seen = false;
            for (Map.Entry<RuleKey, Set<PartReading>> each : named().entrySet()) {
                if (each.getKey().isAtOrUnder(path) || path.isAtOrUnder(each.getKey())) {
                    if (!each.getValue().stream().allMatch(read -> read.part().equals(part))) {
                        return false;
                    }
                    seen = true;
                }
            }
            return seen;
        }

        /**
         * Whether the parts other than {@code part} tie {@code one} to {@code other}: one of them
         * names a place at, under or over each, or names a place at one of them beside a place
         * another such part ties to the other.
         *
         * <p>Two places no chain of such parts joins take what the rest leave each of them
         * whatever the other takes, so what the rest leave the two together is every pair of what
         * they leave each. Under {@code low <= mid && mid <= high}, the first part leaves
         * {@code mid} tied to {@code high} by the second and {@code low} tied to nothing.
         */
        boolean tiedWithout(PartId<RuleRef.Invariant> part, RuleKey one, RuleKey other) {
            if (tied == null) {
                tied = TiedPlaces.of(byPlace());
            }
            return tied.tiedWithout(part, one, other);
        }

        /** Every place a part names, with the readings of parts naming it, in the order the walk
         *  met them. */
        Map<RuleKey, Set<PartReading>> byPlace() {
            if (byPlace == null) {
                Map<RuleKey, Set<PartReading>> out = new LinkedHashMap<>();
                named().forEach((place, parts) -> out.put(place, Collections.unmodifiableSet(
                        new LinkedHashSet<>(parts))));
                byPlace = Collections.unmodifiableMap(out);
            }
            return byPlace;
        }

        private Map<RuleKey, Set<PartReading>> named() {
            if (named == null) {
                named = new LinkedHashMap<>();
                stated.forEach(each -> each.parts().forEach(part ->
                        ConjunctStatements.of(part).forEach(reached -> {
                            for (Coordinate one : coordinatesIn(reached.said().of(),
                                    inside(reached.crossed(), at), byName,
                                    Arrivals.inTheTree(each.clause()))) {
                                named.computeIfAbsent(one.path(), _ -> new LinkedHashSet<>())
                                        .add(new PartReading(each.opened(), part.id()));
                            }
                        })));
            }
            return named;
        }
    }

    /**
     * One part of a clause as one reading of it met it.
     *
     * <p>A rule is read once per place the walk opens a value at, and what one reading of a part
     * names is that reading's: a newtype's rule read at two fields names each of them, and does
     * not relate the two.
     */
    record PartReading(ReadingId reading, PartId<RuleRef.Invariant> part) {}

    /**
     * Which of the clauses in {@code stated} place an edge, and what each of them raises.
     *
     * @param withoutAPart what the rest of the rules leave a place with one conjunct left out, or
     *                     null where this is not the declaration's own reading
     */
    private Reading directsIn(List<Written> stated, Denotations at,
                                   Coordinates byName,
                                   ReadingEvidence took, RulesRead rules,
                                   WithoutAPart withoutAPart) {
        List<Direct> out = new ArrayList<>();
        // Sets in the order they were filed: one finding is filed by every rule that comes to it, and
        // a list asked whether it holds one already is asked across everything filed before.
        SequencedMap<Object, FieldDomains.NoLine> noLines = new LinkedHashMap<>();
        SequencedMap<HandOver, FieldDomains.WithoutAnEnd> withoutAnEnd = new LinkedHashMap<>();
        SequencedMap<Candidate, Set<InvariantStatementId>> aboutOneCoordinate = new LinkedHashMap<>();
        Map<RuleKey, SequencedSet<TypeSymbol.AtModule>> narrowers = new LinkedHashMap<>();
        Map<RuleRef.Invariant, Required> raised = new LinkedHashMap<>();
        Map<ReadingPlace, Required> raisedByPart = new LinkedHashMap<>();
        Map<FieldDomains.BoundaryQuestion, FieldDomains.BoundaryStanding> standing =
                new LinkedHashMap<>();
        PartsNaming partsNaming = new PartsNaming(stated, at, byName);
        // The parts this world holds, which is the same list every other walk over these clauses
        // was given: a part one of them reached that another never read is a value whose rules were
        // not gathered ({@link APartNoReadingSaw}). One list and not one rule each of them
        // consults, so the agreement is not something a walk has to be written to keep.
        stated.forEach(each -> each.parts().forEach(part ->
                // The part as the clause was read into, walked from there. Read out of the tree
                // again, the occurrences under one part would be numbered afresh from wherever the
                // part begins, and an answer filed by the reading that seeded it would be asked
                // for under a number this walk made up.
                //
                // Which statements the conjunct states, and what each is called, come from the one
                // walk that numbers them ({@link ConjunctStatements}). Counted here, this would be a
                // second answer to what a conjunct states, and a reading that made less of a clause
                // than another would name the same rule differently.
                ConjunctStatements.of(part).forEach(reached ->
                        direct(reached.said(), reached.statement(), each, part.id(),
                                inside(reached.crossed(), at), byName, out, noLines,
                                withoutAnEnd, aboutOneCoordinate, narrowers,
                                raised, took, rules, raisedByPart, standing, partsNaming,
                                withoutAPart))));
        // Insertion order, kept: `Map.copyOf` iterates in an order salted once per JVM run, and
        // what a report prints for a position is these in the order the declaration writes them.
        return new Reading(List.copyOf(out), List.copyOf(noLines.values()),
                List.copyOf(withoutAnEnd.values()),
                // Made once each, from the statements gathered under them: a candidate rebuilt as
                // the walk met another statement copied what it had so far every time.
                aboutOneCoordinate.entrySet().stream()
                        .map(each -> new FieldDomains.AboutOneCoordinate(
                                each.getKey().at(), each.getValue()))
                        .toList(),
                narrowers.entrySet().stream().collect(Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, each -> List.copyOf(each.getValue()))),
                Collections.unmodifiableMap(new LinkedHashMap<>(raised)),
                Collections.unmodifiableMap(new LinkedHashMap<>(raisedByPart)),
                Collections.unmodifiableMap(new LinkedHashMap<>(standing)),
                partsNaming.byPlace());
    }

    /** What {@code clause} raises, taken together with whatever its other conjuncts raised. */
    private static void raises(Map<RuleRef.Invariant, Required> into, RuleRef.Invariant rule,
                               ClauseStates states) {
        into.merge(rule, Required.ofInvariant(states), Required::and);
    }

    /**
     * What one part of {@code rule} raises, and — where this reading made nothing of it — whether
     * anything else took that part in.
     *
     * <p>Asked of the part and not of the clause. A conjunction is one rule the author wrote and is
     * read a conjunct at a time; evidence gathered for the whole answers a clause half of which
     * nothing read on the strength of the half that was, which is how `value >= 1 && value * value
     * >= 4` came back with nothing to say while the same two rules written apart were reported.
     *
     * @param stoppedOn what the arithmetic stopped on in this part, or null where it read it to the
     *                  end or the part is no comparison
     */
    private void settle(Core part, RuleRef.Invariant rule, Written of,
                        InvariantStatementId statement, ClauseOccurrence at,
                        ClauseStates states, InvariantBound.Read placed,
                        Coordinates byName, Map<RuleRef.Invariant, Required> raised,
                        ReadingEvidence took,
                        Map<ReadingPlace, Required> raisedByPart,
                        WhereTheFormStopped stoppedOn) {
        raises(raised, rule, states);
        // And what this part of it raises, kept apart from what the rule raises. A reader that found
        // one conjunct wanting reaches for this: the questions of the conjunct written beside it are
        // not what that conjunct left standing.
        raisedByPart.merge(new ReadingPlace(of.opened(), at),
                Required.ofInvariant(states), Required::and);
        // The positions this part is about, by every name each answers to, since a reading files a
        // clause under whichever name it recognised.
        Set<FactSubject> about = new LinkedHashSet<>();
        for (RuleKey each : states.about()) {
            about.addAll(byName.namesAt(each));
        }
        // A part the reading of ends took in is accounted for by that reading, whatever shape the
        // clause has. Asked of the reading and not of the shape: the two were one question while a
        // bound this could fold was the only clause that arrived here as a bound, and reading the
        // shape for it would say that `value <= 10 * 2` went unadopted by a reading that never got
        // to look at it. Recorded as taken in at the statement, so that what another reading was
        // short of in it is no account of a statement beside it that nothing took in.
        //
        // A bound past where the order stops is not named here, and the walk below is what it gets.
        // On a position's own value it leaves nothing standing all the same — the numeric reading
        // took the comparison in, whatever the order had at the far end — and that is asserted
        // rather than arranged for
        // (`AQuestionExistsBecauseTheModelStatesItAndNotBecauseAReadingSucceeded`), since a second
        // arm nothing observes is one that goes on being written after it stops being true. On a
        // number taken of a position no reading takes it in, and the question it raises stands as
        // a real one: the rule admits nothing, and whether the input is empty is the prover's to
        // say. That it was read is said by the finding its caller files beside it.
        if (placed instanceof InvariantBound.Read.AnEnd) {
            about.forEach(name -> took.tookInStatement(statement, name));
            return;
        }
        if (about.isEmpty()) {
            return;
        }
        ReadByClauses.OfAPart adopted = of.adoptedAt(at);
        Set<FactSubject> here = adopted == null ? null : adopted.adopted();
        // What this very reading made of this very part, as it said so when it read it. Asked
        // again here, the part was read a second time, and two readings of one conjunct agree only
        // for as long as nobody changes one of them.
        //
        // Absent rather than empty where the walk reaches a part the reading never read, which is
        // not a part that constrained nothing: read as one, a conjunct nobody saw would answer for
        // the position it names. The seeding hands the whole clause to the same reader this walks,
        // so there is no such part — and if the two ever come apart, this value reads as one whose
        // rules were not gathered rather than as one whose rules were read and said nothing.
        PartRead read = of.read(statement.part(), at);
        Set<FactSubject> constrained = read == null ? null : read.constrained();
        if (here == null || constrained == null) {
            throw new APartNoReadingSaw(part);
        }
        // And what some reading took this part in at is recorded as taken in, per part and only
        // here. Asked of the whole clause, the clause is taken in only where one reading read every
        // part of it, and a part one reading read whole is a part this records anyway:
        // `value /= "abc" && String.length(value) == 3` is read by the values on one side and by
        // the numbers an operation answers on the other, and came back as a rule nothing read. A
        // part nothing took in is still left standing below, and that outranks this.
        //
        // Taken in at a position only where it was taken in under every name the position answers
        // to. The question stands where any of them is left standing, and a statement counted as
        // taken in under the others would take what stopped the reading of values there out of
        // the account of that very question.
        Set<FactSubject> standing = new LinkedHashSet<>();
        for (RuleKey each : states.about()) {
            Set<FactSubject> names = byName.namesAt(each);
            boolean left = false;
            for (FactSubject name : names) {
                // Which reading adopted the statement is what the set of values being exact for it
                // turns on, and `here` is what any of the four readings adopted.
                if (adopted.byValues().took(name)) {
                    took.valuesAdopted(statement);
                }
                if (here.contains(name)) {
                    took.record(rule, name);
                } else if (!constrained.contains(name)
                        && !took.isFreedByDefinition(rule, name)) {
                    standing.add(name);
                    left = true;
                }
            }
            if (!left) {
                names.forEach(name -> took.tookInStatement(statement, name));
            }
        }
        if (standing.isEmpty()) {
            return;
        }
        took.leftStanding(rule, standing);
        // And where the arithmetic stopped on it, at each position nothing took it in at. The
        // reading of numeric constraints takes in what the arithmetic reads, so where that stopped
        // is what that reading was given up on — which an equality says nowhere else, having no
        // line for a stop to be said beside. Filed at the written comparison, the place the
        // reading of values files what it could not take apart in it, so the two are said of one
        // thing an author wrote.
        if (stoppedOn != null) {
            RuleSite site = RuleSite.at(AdmissibleReading.wroteIt(part).origin(), statement.part());
            BlockReason.RuleReadingStopped why = stoppedOn.said();
            RuleSite sentTo = stoppedOn.sentTo();
            standing.forEach(name -> took.stoppedOnTheForm(rule,
                    new FormShortfall(site, sentTo, why, name), statement));
        }
    }

    /**
     * Where a statement stands: the reading at the conjunct, entered into each binding the walk
     * crossed to reach it.
     *
     * <p>What crossing a binding means is this reading's and is spent here. The walk that numbers
     * the statements hands the bindings over rather than entering them, because a reading that has
     * no environment to carry crosses the same binding by doing nothing — said there, one reader's
     * answer would be every reader's.
     */
    private Denotations inside(List<ClauseExpr.Scoped> crossed, Denotations at) {
        Denotations here = at;
        for (ClauseExpr.Scoped each : crossed) {
            here = terms.inside(each.binding(), here);
        }
        return here;
    }

    /**
     * One part of a clause: its ends and what it relates, read where it stands.
     *
     * <p>Both answers from one reading of the part. A comparison either places an end on a
     * coordinate or relates one to something else, and which of the two it did is the same question
     * asked once — read apart, the second would be a walk that had to agree with this one about which
     * comparisons it had already accounted for.
     *
     * <p>Which part of which rule this is arrives with it, and so does which statement of that part
     * ({@link ConjunctStatements}). Which parts a clause has is what its author wrote and is settled
     * where the clause was split, and which statements a part states is settled where they are
     * numbered, so nothing here recognises a connective or counts anything: a second walk with a
     * counter of its own calls one authored part two the day the two disagree about which parts
     * there are.
     *
     * <p>A binding is crossed before this and never descended into as a part. The body is what the
     * part states, read inside it (ADR-0106) — so a rule stating its end through a helper places the
     * line the same rule written out places — and a helper calling a helper is bindings all the way
     * down. What a helper's body joined is still this one part, and this reading has one end for it.
     */
    private void direct(ClauseExpr.Part said, InvariantStatementId statement,
                        Written of, PartId<RuleRef.Invariant> part, Denotations at,
                        Coordinates byName, List<Direct> out,
                        SequencedMap<Object, FieldDomains.NoLine> noLines,
                        SequencedMap<HandOver, FieldDomains.WithoutAnEnd> withoutAnEnd,
                        SequencedMap<Candidate, Set<InvariantStatementId>> naming,
                        Map<RuleKey, SequencedSet<TypeSymbol.AtModule>> narrowers,
                        Map<RuleRef.Invariant, Required> raised, ReadingEvidence took,
                        RulesRead rules,
                        Map<ReadingPlace, Required> raisedByPart,
                        Map<FieldDomains.BoundaryQuestion,
                                FieldDomains.BoundaryStanding> standing,
                        PartsNaming partsNaming, WithoutAPart withoutAPart) {
        // Which rule this is a part of, asked of the part. Carried beside it, a reading could be
        // given a part of one rule and told it was reading another.
        RuleRef.Invariant from = part.rule();
        // The rule this part states, which is what every reading below is of. Under a denial that
        // is what the denial denies, and the denial itself is spent where the comparison is read
        // ({@link StatedComparison#of}) rather than carried down as a flag each reader applies.
        // Taken as the outermost of what the shape was spelled as, this is the {@code not} an
        // author wrote, which is no comparison — and a rule written under one placed no end, drew
        // no line and was about no number, while the reading that turns clauses into sets read it
        // perfectly well.
        Core clause = said.of();
        // Whether an expression answers a value, of the clause this part was read out of. The root
        // and not the part: a binding is crossed before this, and the part under it is one the
        // binding is evaluated before — read as a root of its own, the name that binding gave would
        // be free and an arm depending on it would answer a value the clause never comes to.
        Arrivals answering = Arrivals.inTheTree(of.clause());
        // What a rule about the strings at a position says about where they stop, which is a rule
        // of this conjunct as much as an ordering written here is. Beside the reading of
        // comparisons and not inside it: what such a rule states is not a comparison and has no
        // sides to walk, and it reaches a position a comparison could reach as readily.
        //
        // Before the reading below, which needs to know: a conjunct that stated where the values
        // stop has a line, and is not one an author is owed a sentence about for having drawn none.
        RunsRead runs = runsOf(new ReadingPlace(of.opened(), said.at()), of, statement, byName, out);
        // What an author wrote and where, which is what a sentence about the rule points at. A rule
        // written under a denial is shown as the denial: that is what is on the line.
        restricting(said.written(), said.at(), from, of, part, byName, rules, noLines, runs);
        aChoiceAboutOneCoordinate(said, statement, at, byName, naming);
        // Where this clause is recognised as a comparison, and the one place it is. What each
        // reader below wants is what the recognition established — the two sides to walk, and what
        // the rule states of them — so each is handed that rather than the node it was read off.
        // Asked again below, the question is answered a second time and every reader has a case to
        // invent an answer for: the one where the operator compares nothing, which the recognition
        // here already took out.
        //
        // Of the part and its polarity together, so what comes back is the comparison the clause
        // states. A reader handed the operator and told separately how the clause stands is a
        // reader that has to remember to put the two together, which is the one thing this walk
        // was not doing.
        StatedComparison comparison = Conditions.statedBy(terms, said, at);
        if (comparison == null) {
            // Nothing written as a comparison, so there is no reading of one for the classification
            // to be handed: what is below reads a clause for the end it places on a position and
            // for which declarations narrowed that position, and neither is a thing another shape
            // of rule states.
            settle(clause, from, of, statement, said.at(),
                    states(clause, at, byName, null, null, Set.of(), answering, runs),
                    new InvariantBound.Read.NoEnd(),
                    byName, raised, took, raisedByPart, null);
            return;
        }
        Core.Binary bin = (Core.Binary) clause;
        // And the one reading of the arithmetic over it, handed to each of the questions asked of
        // it: what the clause states, and what a reader is left with where no end came of it.
        CanonicalForm read = canonicalFormOf(comparison, at, byName);
        // What it stopped on, where it did: the same word for a rule ordering the values that drew
        // no line and for a part of any comparison that nothing took in. A rule that orders a
        // number the rules leave one value drew no line because there is none, and stopped nowhere.
        boolean leavesOne = read instanceof CanonicalForm.NotRead
                && leavesItsNumberOneValue(said, at, byName, of);
        WhereTheFormStopped formStopped = leavesOne ? null
                : whereTheFormStopped(read, byName, answering);
        // The places a line over several of them relates and is not shown to leave undivided,
        // worked out once: the question the clause leaves standing at each and what a report is
        // told of it are one answer.
        Set<RuleKey> notShown = new LinkedHashSet<>();
        if (read instanceof CanonicalForm.Over over && over.positions().size() > 1
                && comparison.claim() instanceof ComparisonClaim.Cut) {
            Set<RuleKey> undivided = undividedBy(over, part, partsNaming, withoutAPart == null
                    ? _ -> null : place -> withoutAPart.runAt(part, place));
            over.positions().stream().filter(place -> !undivided.contains(place))
                    .forEach(notShown::add);
        }
        // What the rule states, with the denial already in it.
        ComparisonClaim asWritten = comparison.claim();
        // Which number this conjunct is about, written down before anything is asked about what it
        // did to it. Every shape of rule alike: whether an end is read from it below decides which
        // reader states where the values stop, and decides nothing about which conjuncts account
        // for where they stop.
        aboutOneCoordinate(read, statement, naming);
        // What the comparison states of the coordinate it names, read from whichever side bears
        // one, as `0 <= value` says what `value >= 0` says. The turn is spent making this, so no
        // reader below holds a claim beside a note about which way round it was written.
        //
        // Above what the claim is, because which number the rule is about does not turn on that. A
        // rule that names a value is about the number it names as plainly as one that orders the
        // values around it, and the lookup done under the ordering alone was one every other
        // reading of the clause had to do again for itself.
        StatedComparison.Numbered<Coordinate> numbered =
                comparison.at(each -> byName.get(nameOf(each, at)));
        if (asWritten instanceof ComparisonClaim.Singled named && !named.holdsAtTheValue()) {
            settle(bin, from, of, statement, said.at(),
                    states(bin, at, byName, read, formStopped, notShown, answering, runs),
                    new InvariantBound.Read.NoEnd(),
                    byName, raised, took, raisedByPart, formStopped);
            // And handed on, which is not the same as being reported. A rule that rules one value
            // out places no end and is no failure of this reading, so there is nothing here for an
            // author to lift and there is a conjunct for the reading that draws lines to make what
            // it can of.
            withoutAnEnd.putIfAbsent(new HandOver(statement),
                    new FieldDomains.WithoutAnEnd(statement, comparison, said.written().pos(),
                            of.clause(), noFormSaysIt(read)));
            return;
        }
        // An end where the other side is a constant, and a relation everywhere else. Which it is
        // cannot be asked of the other side's name: what a clause compares a coordinate to may be a
        // position deeper than this names, or arithmetic over several, and neither is a number an
        // edge can be put at. So the end is attempted and what fails to be one may have moved one.
        // A line is placed only where an end was read. A rule stating an end past the last value of
        // the order places none — there is no value to draw a line at — and it is not a relation
        // either: what it compares the coordinate to is a constant this read perfectly. So it falls
        // out here rather than being filed as a clause that could have moved an edge.
        InvariantBound.Read end = numbered != null
                && numbered.claim() instanceof ComparisonClaim.Cut cut
                ? InvariantBound.at(cut, Terms.writtenLiteralOf(numbered.other(), at),
                        numbered.number().carrier())
                : new InvariantBound.Read.NoEnd();
        Coordinate about = numbered == null ? null : numbered.number();
        // What the clause is about, asked of the comparison and not of what `end` came to. A
        // coordinate compared for order against something naming no other coordinate states where
        // the values stop, whether or not the number on the other side is one this could fold.
        ClauseStates shape = states(bin, at, byName, read, formStopped, notShown, answering, runs);
        // And nothing of this value on the other side. `ARelation` is only what
        // `Relates.twoPositions` recognises, which wants each whole side to be a position — so
        // `width <= height + 1` is not one, and read as a bound it raised a question about where
        // `width` stops that no reading can ever answer, because a rule relating two positions
        // places no end (ADR-0090). The reader already knows: the reason it records for such a
        // comparison is `ComparisonRelatingTwoValues`.
        if (about != null && numbered.claim() instanceof ComparisonClaim.Cut
                && coordinatesIn(numbered.other(), at, byName, answering).isEmpty()
                && shape instanceof ClauseStates.SomethingElse named) {
            Set<RuleKey> names = new LinkedHashSet<>(named.named());
            // The name the bound sits at, which the walk over the comparison writes anyway. Added
            // so that the arm cannot be reached with nothing to be about.
            names.add(about.path());
            // And the number the line is on, which is the coordinate this reading already holds. Not
            // rebuilt from the name: which of the numbers at a name a line is on is what the
            // operation beside it says, and a reader handed the name alone has to ask something
            // else.
            shape = new ClauseStates.ABound(about.at(), names);
        }
        // And where this part raises the question of where the values there stop and no end came of
        // it, the answer to that question. Made once, when the question is first met: which limit
        // it is is read off the coordinate the question is keyed by, and the coordinate is what
        // carries the carrier — so the same reading of the same carrier is what any part raising
        // this question would come to, and it is done once rather than done again and reconciled.
        // What a part met afterwards adds is itself.
        if (shape instanceof ClauseStates.ABound stated
                && end instanceof InvariantBound.Read.NoEnd) {
            // Once per number the clause stops the values on. A comparison states one, which is
            // what this arm is reached from; written for that one alone, a clause stating two would
            // leave the second question with nothing standing against it.
            stated.lines().forEach(line ->
                    standing.compute(new FieldDomains.BoundaryQuestion(from, line),
                            (question, had) -> had == null
                                    ? new FieldDomains.BoundaryStanding(
                                            UnreadComparison.whereALineWouldFall(
                                                    about.carrier() != null),
                                            List.of(part))
                                    : had.and(part)));
        }
        settle(bin, from, of, statement, said.at(), shape, end, byName, raised, took,
                raisedByPart, formStopped);
        if (end instanceof InvariantBound.Read.NoEnd) {
            // A rule saying where the values stop that no end came out of, said as that. Here,
            // where the reading gave up, because this is the reading a report's line would have
            // come from: the reading that turns clauses into sets of values has no word for a range
            // and calls every bound unread, and the accounting beside it answers whether anything
            // took the rule in — which a construction's discharge check does for a clause no line
            // was drawn from. Neither of them is the question, and both were being asked it.
            //
            // Per rule and not per position, as a `guard`'s comparison already is (spec
            // §example-partition). A position carries more than one statement, and an end read at
            // it says nothing about the rule beside it: kept as what the position was left with,
            // a bound on a field's own type swallowed the record's clause about the same field.
            if (!leavesOne) {
                noLineDrawn(read, bin, part, at, byName, answering, notShown, noLines);
            }
            // The hand-over beside the finding, and not read off it. Both come of this conjunct
            // having no end, and they answer different questions: what an author is owed a word
            // about, and what the next reading is given to read.
            withoutAnEnd.putIfAbsent(new HandOver(statement),
                    new FieldDomains.WithoutAnEnd(statement, comparison, said.written().pos(),
                            of.clause(), noFormSaysIt(read)));
            // The declaration and not the clause. Which declaration took an edge in is what ADR-0090
            // names beside a line, and what a reader is sent to look at is the declaration holding
            // the relation.
            relating(clause, from.clause().id().declaredOn(), at, byName, narrowers);
            return;
        }
        // A rule read to the end whose end is past the last value of the order, said as that. It
        // admits nothing, which is a fact about the rule and not a limit of any reading, so the
        // finding is the one a comparison whose line falls outside its quantity gets. Unsaid, the
        // only word left about it was the reading of values' own: that it is written in a form
        // nothing here reads.
        if (end instanceof InvariantBound.Read.PastWhereTheOrderStops) {
            file(about, part, clause, UnreadComparison.outsideWhatTheQuantityHolds(), noLines);
        }
        if (end instanceof InvariantBound.Read.AnEnd placed) {
            out.add(new Direct(about.at(), statement, placed.bound(),
                    new ReadingPlace(of.opened(), said.at())));
        }
    }


    /**
     * Whether the statement orders a number an operation answers that the rules together leave one
     * value, and the values at the position were held to it.
     *
     * <p>A number left one value stops on no line: {@code Int.floorMod(value, 7) >= 3} beside
     * {@code Int.floorMod(value, 7) <= 3} is {@code Int.floorMod(value, 7) == 3}, which orders
     * nothing. Which of the two an author wrote is not a difference between the values left, so it
     * is none in what is said of the rule.
     */
    private boolean leavesItsNumberOneValue(ClauseExpr.Part said, Denotations at,
                                            Coordinates byName, Written of) {
        ReadByClauses.OfAPart account = of.adoptedAt(said.at());
        return account != null
                && lineStatedIn(said.of(), said.positive(), at, byName,
                        Arrivals.everyArmIsTakenForAValue())
                        instanceof StatedLines.Statement.OnADerivedNumber on
                && byName.leaveOne(on.number())
                && byName.namesAt(on.number().position()).stream()
                        .anyMatch(account.byDerivedNumbers()::took);
    }

    /**
     * A choice written about one of this value's numbers, put forward as a candidate for the end
     * the rules leave on it.
     *
     * <p>No line is drawn here. This walk stops at a choice, so what a choice leaves a number is
     * not something it has — that is composed where the branches have their fate
     * ({@link Confinement.Planned#either}) and is what the rules leave. What is written down is
     * that this part is about that number, which is what the attribution of an end to a conjunct
     * runs over ({@link FieldDomains#movedEnds}): a part with no end of its own that moves one is
     * exactly the case that machinery exists for, and a choice is one.
     *
     * <p>One per number the leaves under it state a line on, and never a claim that this choice is
     * why the end is there: whether taking the part away moves the end is the counterfactual's, and
     * a candidate that moves none is named nowhere. Which is why they are put forward for every
     * number the leaves name and not for the ones a choice was newly given an answer about — a
     * candidate costs a counterfactual and claims nothing, and a rule saying which of them may be
     * one would be a second place deciding what a choice does.
     */
    private void aChoiceAboutOneCoordinate(ClauseExpr.Part said, InvariantStatementId statement,
                                           Denotations at, Coordinates byName,
                                           SequencedMap<Candidate, Set<InvariantStatementId>> naming) {
        // The shape the walk is already holding. Read again from the node, this would be a second
        // reading of the clause's structure, and one made under a polarity of its own: a choice an
        // author wrote as a denied conjunction is a choice, and the shape says so.
        if (!(said instanceof ClauseExpr.Joined joined)
                || joined.how() != ConditionJoin.EITHER) {
            return;
        }
        // Of the choice's own statement, because that is the statement there is. This walk stops at
        // a choice, so what is under it is how the choice states its rule and not a statement of
        // the conjunct — a leaf of one is reached by no reading that files an answer about it, and
        // naming it here would be a statement nobody issued.
        numbersALineIsStatedOn(joined, at, byName)
                .forEach(number -> aboutOneCoordinate(number, statement, naming));
    }

    /**
     * The numbers the leaves under {@code stated} say the values stop somewhere on.
     *
     * <p>A walk for what the leaves state and never for what the clause comes to. Which values a
     * choice leaves is settled where the branches have their fate, and nothing here asks: a leaf
     * under an {@code &&} and one under a {@code ||} state the same line, and this is that answer
     * gathered over whatever an author wrote between them.
     *
     * <p>A leaf stating a line on a number this reading cannot name brings nothing, as one stating
     * no line does. What each number here is is a candidate and no more — whether the part is why
     * an end is there is the counterfactual's answer ({@link FieldDomains#movedEnds}) — so a leaf
     * with no number to offer has nothing to put forward either way.
     *
     */
    private Set<NumberAt<RuleKey>> numbersALineIsStatedOn(ClauseExpr stated, Denotations at,
                                                          Coordinates byName) {
        return switch (stated) {
            // A binding is crossed and never a leaf of its own: what the part states is what its
            // body states, read inside it — so a rule stating its line through a helper states the
            // line the same rule written out states.
            case ClauseExpr.Scoped it ->
                    numbersALineIsStatedOn(it.body(), terms.inside(it.binding(), at), byName);
            case ClauseExpr.Joined it -> {
                Set<NumberAt<RuleKey>> both =
                        new LinkedHashSet<>(numbersALineIsStatedOn(it.left(), at, byName));
                both.addAll(numbersALineIsStatedOn(it.right(), at, byName));
                yield both;
            }
            // The one number the rule is over, which is the same answer the attribution of an end
            // to a conjunct is put forward on. A rule over several is a line between them and an
            // end at none, so it puts nothing forward.
            // The clause this leaf was read out of does not reach here either, and what is asked
            // is which number the rule is over rather than which arms it may come to.
            case ClauseExpr.Leaf it -> switch (lineStatedIn(it.of(), it.positive(), at, byName,
                    Arrivals.everyArmIsTakenForAValue())) {
                case StatedLines.Statement.OnWhatStandsAtAPosition found ->
                        Set.of(found.number());
                case StatedLines.Statement.OnADerivedNumber found ->
                        Set.of(found.number().asNumber());
                case StatedLines.Statement.NoLine _,
                     StatedLines.Statement.Between _,
                     StatedLines.Statement.AdmitsNothing _,
                     StatedLines.Statement.OnANumberNotNamed _ -> Set.of();
            };
        };
    }

    /**
     * The reading of the numbers this value's operations answer, out of the one table of them.
     *
     * <p>Only those: where the values at a position stop is the reading of ends' order and is
     * settled there, and a number that cannot be made into one of these cannot reach this reading
     * ({@link DerivedNumber}).
     */
    private static BoundaryReading boundariesOf(Terms terms, Coordinates byName,
                                                BiPredicate<Core, Denotations> workedOut) {
        Map<FactSubject, DerivedNumber> numbers = new LinkedHashMap<>();
        Map<DerivedNumber, Carrier> carriers = new LinkedHashMap<>();
        Map<RuleKey, Set<FactSubject>> positions = new LinkedHashMap<>();
        Map<FactSubject, Coordinate> every = new LinkedHashMap<>();
        byName.forEach(every::put);
        // And the numbers the values are read back out of, which this reading reads as it reads a
        // count: a line on what the operation answers.
        byName.readBack().keySet().forEach(name -> every.put(name, byName.readBackAs(name)));
        every.forEach((name, coordinate) -> {
            DerivedNumber number = DerivedNumber.of(coordinate.at());
            if (number == null || coordinate.carrier() == null) {
                return;
            }
            numbers.put(name, number);
            carriers.put(number, coordinate.carrier());
            // The names of the place the number is taken of, out of the table's own index of them:
            // the ones standing for the place's own value and not for another number taken of it.
            positions.computeIfAbsent(number.position(), path -> {
                Set<FactSubject> own = new LinkedHashSet<>();
                byName.namesAt(path).forEach(each -> {
                    if (byName.get(each).at().of() instanceof NumberAt.OfWhatNumber.OfItsOwnValue) {
                        own.add(each);
                    }
                });
                return own;
            });
        });
        return BoundaryReading.of(terms, numbers, carriers, positions, workedOut, byName.left());
    }

    /**
     * The classification of one leaf, for the fold that reads the clause tree.
     *
     * <p>Bound to the table of numbers rather than made from it again, so that the reading which
     * says a rule bounds a length is the same one the walk over comparisons uses. What the fold
     * does with the answer is its own ({@link StatedByClauses.Reading#whole}); what is answered
     * here is a fact about the clause, which is why it is asked of the reader holding the
     * arithmetic.
     */
    private StatedLines linesStatedAgainst(Coordinates byName) {
        return new StatedLines() {

            @Override
            public StatedLines.Statement of(Core leaf, boolean positive, Denotations at) {
                // One reader over however many clauses reach this value, handed a leaf and not the
                // clause it was read out of — so there is no tree here to root a reading of
                // arrivals at, and the part is the one thing it must not be rooted at.
                return lineStatedIn(leaf, positive, at, byName,
                        Arrivals.everyArmIsTakenForAValue());
            }

            @Override
            public Set<FactSubject> waitingOnAReader(StatedLines.Statement stated,
                                                     Set<FactSubject> named) {
                return switch (stated) {
                    case StatedLines.Statement.NoLine _ -> Set.of();
                    // A line between several of this value's numbers falls at none of them, so
                    // nothing about where any one of them stops is waiting on a reader.
                    case StatedLines.Statement.Between _ -> Set.of();
                    // Which position it is about is what reading further would say, so every
                    // position the leaf writes is one whose end waits on a reader.
                    case StatedLines.Statement.OnANumberNotNamed _ -> named;
                    // And a rule no row meets settles nothing for the alternative beside it. What
                    // the choice comes to is that alternative, whose end is where it was — so the
                    // positions this rule writes stay waiting, and nothing here strikes them off
                    // on the strength of a branch nobody is in.
                    case StatedLines.Statement.AdmitsNothing _ -> named;
                    case StatedLines.Statement.OnWhatStandsAtAPosition it ->
                            ownValuesAmong(named, it.number(), byName);
                    // A line on a number an operation answers leaves the position's own order
                    // exactly where it was. Whether that line was placed is the reading that holds
                    // those numbers' answer, and it is filed under the number rather than here.
                    case StatedLines.Statement.OnADerivedNumber _ -> Set.of();
                };
            }
        };
    }

    /** The positions of {@code named} that {@code number} is the value standing at. */
    private static Set<FactSubject> ownValuesAmong(Set<FactSubject> named,
                                                   NumberAt<RuleKey> number,
                                                   Coordinates byName) {
        Set<FactSubject> out = new LinkedHashSet<>();
        for (FactSubject each : named) {
            Coordinate here = byName.get(each);
            if (here != null && here.at().equals(number)) {
                out.add(each);
            }
        }
        return out;
    }

    private static final StatedLines.Statement NO_LINE = new StatedLines.Statement.NoLine();
    private static final StatedLines.Statement BETWEEN = new StatedLines.Statement.Between();
    private static final StatedLines.Statement ELSEWHERE =
            new StatedLines.Statement.OnANumberNotNamed();
    private static final StatedLines.Statement ADMITS_NOTHING =
            new StatedLines.Statement.AdmitsNothing();

    /**
     * Which of this value's numbers one leaf says the values stop on.
     *
     * <p>The three ways a leaf can state no line, told apart by what this reader has and the ends
     * have not. A rule that is no comparison says which values may stand somewhere and orders none
     * of them. A denial of one value rules that value out and leaves every other where it was. And
     * a comparison whose positions cancel holds of every row there is, which the arithmetic settles
     * and a reading of the sides cannot — {@code n - n >= 0} names {@code n} twice and stops it
     * nowhere.
     *
     * <p>Then which number the line falls on, which is what the canonical form of the comparison
     * says and is not read off the sides. A rule whose coordinate is written inside an expression —
     * {@code String.length(s) * 2 >= 4} — is a rule about that coordinate, and a reading that
     * looked for a name spelled as a whole side would call it a rule about nothing.
     */
    private StatedLines.Statement lineStatedIn(Core leaf, boolean positive, Denotations at,
                                               Coordinates byName,
                                               Arrivals answering) {
        if (!(Core.withoutStanding(leaf) instanceof Core.Binary bin)) {
            return NO_LINE;
        }
        StatedComparison read = Conditions.statedBy(terms, bin, positive, at);
        if (read == null) {
            return NO_LINE;
        }
        if (read.claim() instanceof ComparisonClaim.Singled singled
                && !singled.holdsAtTheValue()) {
            // A denial of one value places no line. Of a number an operation answers it is still
            // a rule about that number, which the reading of those numbers keeps the values of: it
            // is told which number, and places no end ({@link BoundaryReading#leaf}).
            return canonicalFormOf(read, at, byName) instanceof CanonicalForm.Over over
                    && over.numbers().size() == 1
                    && statedOn(over.numbers().iterator().next())
                            instanceof StatedLines.Statement.OnADerivedNumber derived
                    && derived.number().holdsItsHolesAsRuns()
                    ? derived : NO_LINE;
        }
        // Whether the rule holds one of this value's positions to another, which is a fact about
        // the two sides and not about the arithmetic: {@code n >= m + 1} is over two numbers and
        // holds no position to a position, so the end at each of them is one a reader is still owed.
        // Asked of the canonical form, the two would be one answer and a bound against something
        // built from a position would read as a line that falls at neither.
        if (Relates.twoPositions(read, e -> {
            FactSubject named = nameOf(e, at);
            return named != null && byName.containsKey(named) ? named : null;
        })) {
            return BETWEEN;
        }
        return switch (canonicalFormOf(read, at, byName)) {
            // The walk stopped inside a side. Where one whole side is a position and the other
            // names none, the line is on that position and the arithmetic stopping says nothing
            // about it: what it could not read is an order it has no words for, and a rule holding
            // a string or a case of an enumeration against a constant states where those values
            // stop as plainly as a bound on a number does.
            //
            // Anywhere else, which number the rule stops the values on is what reading further
            // would say — and every number the leaf writes about is one waiting on that reading,
            // the numbers an operation answers among them.
            case CanonicalForm.NotRead _ -> {
                Coordinate against =
                        heldAgainstAConstant(read, at, byName, answering);
                yield against == null ? ELSEWHERE : statedOn(against);
            }
            // The positions cancelled, and what is left is a number against a number. Asked of the
            // comparison the clause states, which already holds the denial, so a rule admitting
            // nothing and one restricting nothing are told apart here and not by a reader pairing
            // this with a polarity of its own.
            case CanonicalForm.CutsNothing form ->
                    form.holdsOfEveryRow() ? NO_LINE : ADMITS_NOTHING;
            // Over one number, which is the line's. Over several, and holding no position to a
            // position, the rule stops the values somewhere on one of them and which is what
            // reading further would say — the same answer as a number with no name at all.
            case CanonicalForm.Over over -> over.numbers().size() == 1
                    ? statedOn(over.numbers().iterator().next()) : ELSEWHERE;
            // Both sides read, and the difference has no number. What the clause states is a line
            // somewhere over the numbers it names, and where is what writing the difference down
            // would say — the same answer as a form over several, and for the same reason: nothing
            // was established about where the values stop.
            case CanonicalForm.NoRatioHolds _ -> ELSEWHERE;
        };
    }

    /**
     * The position one whole side of {@code bin} is, where the other side names none, or null
     * where the comparison is not of that shape.
     *
     * <p>The one shape the arithmetic answers nothing about and a line still falls on. Asked of the
     * two sides whole, which is the same question {@link Relates#twoPositions} asks and the answer
     * it did not have a use for: a comparison naming one position and holding it against something
     * with no position in it stops that position's values, whatever the order is made of.
     *
     * <p>Reached only where the form was not read. A comparison the arithmetic followed is
     * classified by what it followed to, so this adds no second answer to a question that has one —
     * it answers where the first reading said it had none, and it says a number rather than a
     * narrower one.
     */
    private Coordinate heldAgainstAConstant(StatedComparison stated, Denotations at,
                                            Coordinates byName,
                                            Arrivals answering) {
        // A whole side may be a number the values are read back out of as well, which is the one
        // place a line on one is found: no form is read over such a number.
        Coordinate left = wholeSide(nameOf(stated.left(), at), byName);
        Coordinate right = wholeSide(nameOf(stated.right(), at), byName);
        if (left != null && right == null
                && coordinatesIn(stated.right(), at, byName, answering).isEmpty()) {
            return left;
        }
        if (right != null && left == null
                && coordinatesIn(stated.left(), at, byName, answering).isEmpty()) {
            return right;
        }
        return null;
    }

    /** The number a whole side named {@code name} is, among those the position has and those the
     *  values are read back out of, or null where it is neither. */
    private static Coordinate wholeSide(FactSubject name, Coordinates byName) {
        Coordinate held = byName.get(name);
        return held != null ? held : byName.readBackAs(name);
    }

    /** Which of the two a line on {@code number} is, said by the number itself. */
    private static StatedLines.Statement statedOn(Coordinate number) {
        DerivedNumber derived = DerivedNumber.of(number.at());
        return derived == null
                ? new StatedLines.Statement.OnWhatStandsAtAPosition(number.at())
                : new StatedLines.Statement.OnADerivedNumber(derived);
    }

    /**
     * What {@code e} is called where a coordinate is looked up.
     *
     * <p>{@link Terms#atomOf} first, which is what a size call is known by: the shape a size keys as
     * is held under a name of its own, and the shape itself is not that name. Read off the shape,
     * every rule counting a field looked like a rule about nothing.
     *
     * <p>Then what the position is called, for the positions that are ordered and are not numbers. An
     * enumeration has no atom and a clause can still say where its values stop.
     */
    private FactSubject nameOf(Core e, Denotations at) {
        return terms.subjectOf(e, at);
    }

    /**
     * What a comparison that placed no end is about.
     *
     * <p>Asked of the shape and not of what the reading managed. A rule relating two coordinates was
     * read to the end — both sides were recognised — and raises no question about one position; a
     * rule this made nothing of raises the same question every other rule about a position's values
     * raises, and is answered or not by whichever reading could take it in.
     *
     * <p>A relation raises no question at a place only where it is shown to leave the place
     * undivided. At a place where the other side is not shown to reach every value, some value
     * there may settle the rule whatever the other holds, so which values may stand there is a
     * question it raises, and what stopped it being answered is said with it.
     *
     * @param read      what this reader's arithmetic made of the clause, or null where the clause is
     *                  no comparison. Handed in rather than read here: which clauses are comparisons
     *                  is settled where one is recognised, and a second reading of it here is a
     *                  second answer to that question
     * @param notShown  the places a line over several of them relates and is not shown to leave
     *                  undivided
     * @param stoppedOn what the arithmetic stopped on in {@code read}, or null where it did not stop
     *                  ({@link #whereTheFormStopped})
     */
    private ClauseStates states(Core clause, Denotations at,
                                Coordinates byName, CanonicalForm read,
                                WhereTheFormStopped stoppedOn, Set<RuleKey> notShown,
                                Arrivals answering, RunsRead runs) {
        List<RuleKey> found = new ArrayList<>();
        namedIn(clause, at, byName, answering, found);
        // What the rule cuts, ahead of what it looks like. Which values a rule restricts is settled
        // by the quantity its canonical form cuts, and that is the rule `UnreadComparison.why` is
        // written around one layer down — asked of what the rule cuts, and of the sides only where
        // that is unreadable. This reader was still asking the sides, so `lo - lo >= 0` came out as
        // a rule about `lo` and raised the questions a rule about a position raises: which values
        // may stand there, and where they stop. It states neither, so nothing could answer either.
        //
        // Only the empty quantity is read off here. A quantity over positions leaves which of them
        // the rule is about to the walk, which reads the same clause with the same coordinates, and
        // where the arithmetic read no quantity there is no fact to outrank a spelling with. The
        // order is what matters: a semantic answer, wherever this reader has one, comes first — so
        // the arithmetic growing able to read more moves this classification with it and nothing
        // below has to be touched.
        //
        // And only where the clause names a position at all. `1 >= 0` cuts nothing either, and it
        // is not a rule that restricts no value of this position — it is a rule about nowhere, said
        // by the one authority for that question, which is whether the value is mentioned.
        if (!found.isEmpty() && read instanceof CanonicalForm.CutsNothing nothing
                && nothing.holdsOfEveryRow()) {
            return new ClauseStates.NoRestriction();
        }
        Function<Core, Object> positionIn = e -> {
            FactSubject named = nameOf(e, at);
            return named != null && byName.containsKey(named) ? named : null;
        };
        if (read == null ? Relates.twoPositions(clause, positionIn)
                : Relates.twoPositions(read.comparison(), positionIn)) {
            return notShown.isEmpty() ? new ClauseStates.ARelation()
                    : new ClauseStates.SomethingElse(notShown, whereItStopped(notShown));
        }
        SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> stopped =
                stoppedOnTheFormOf(found, stoppedOn);
        whereItStopped(notShown).forEach((name, why) ->
                stopped.merge(name, why, InvariantChecker::alsoSaying));
        // And where whether it states one was not worked out, the question stands with no answer.
        // Left out, a limit of this compiler would come out as a rule that raises no such question,
        // which is what a rule read to the end and stating no bound comes out as.
        //
        // Both readings' reasons at a name either of them stopped at, since either is a thing that
        // would have to change: written over the other, whichever ran second would be the only one
        // an author was sent to.
        runs.undecided(byName).forEach((name, why) -> stopped.merge(name, why, InvariantChecker::alsoSaying));
        // What a rule about the strings at a position came to, where this conjunct is one. Such a
        // rule states where the values stop exactly when the strings it admits run between places
        // the order does not already hold them, which is the reading's own answer and not something
        // read back off the ends it produced. Every number it came to, because one clause read a
        // branch at a time can state a line on one and leave the next standing.
        Set<NumberAt<RuleKey>> lines = runs.bounding();
        return lines.isEmpty()
                ? ClauseStates.SomethingElse.naming(found).unread(stopped)
                : new ClauseStates.ABound(lines, new LinkedHashSet<>(found), stopped);
    }

    /** At each place a relation is not shown to leave undivided, that this is what stopped it. */
    private static SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> whereItStopped(
            Set<RuleKey> notShown) {
        SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> out = new LinkedHashMap<>();
        notShown.forEach(place ->
                out.put(place, List.of(new BlockReason.RelationNotShownToReachEveryValue())));
        return out;
    }

    /**
     * What stopped the reading of this clause's form, or null where it ran to the end.
     *
     * <p>What it decides is whether the clause states where the values stop. A comparison the
     * arithmetic took apart says so or does not, and either way the classification is made; one it
     * did not says neither, and what would settle it is reading further.
     *
     * <p>Which values may stand at the names the clause writes is not asked here and is not what
     * this is about. {@code value * value >= 4} restricts them whether or not anything folds the
     * product, and a form nobody read is no reason to stop asking a question the model raises.
     *
     * <p><b>What the reading afterwards made of the clause is not read here.</b> The shape of the
     * expression is the model, and this is asked of it: a quantity is what an answer about this
     * classification is given in, and taking one would put the answer inside the thing it is an
     * answer about.
     */
    private static SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> stoppedOnTheFormOf(
            List<RuleKey> found, WhereTheFormStopped stoppedOn) {
        SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> out = new LinkedHashMap<>();
        // Only a rule that orders the values. An equality singles one out and puts no end anywhere,
        // which is what it states and not what a reading of it managed — so however little of the
        // form was read, there is no line for anything to be undecided about.
        if (stoppedOn == null || !stoppedOn.ordersTheValues()) {
            return out;
        }
        // The same answer at each name the conjunct writes, because the form is what would settle
        // any of them: one comparison has one arithmetic, and where that stopped no name it writes
        // has a line worked out. What differs between names is settled per conjunct and arrives
        // here as separate readings of separate comparisons, which is why this is asked per name
        // rather than said once of the clause.
        BlockReason.RuleReadingStopped why = stoppedOn.said();
        found.forEach(each -> out.put(each, List.of(why)));
        return out;
    }

    /**
     * What the arithmetic stopped on in one comparison, worked out the first time a question asks
     * and not before.
     *
     * <p>Handed to both questions that ask it: whether a rule ordering the values has a line
     * ({@link #stoppedOnTheFormOf}), and what a part no reading took in was given up on
     * ({@link #settle}). The arithmetic is one for both, so the word is. Most comparisons the
     * arithmetic stops on are asked neither — an equality some reading took in raises no line and
     * leaves nothing standing — and the word is a walk of the expression it stopped at, so it is
     * not paid for one nobody reads.
     */
    private final class WhereTheFormStopped {

        private final CanonicalForm.NotRead stopped;
        private final Coordinates byName;
        private final Arrivals answering;
        private BlockReason.RuleReadingStopped said;

        private WhereTheFormStopped(CanonicalForm.NotRead stopped, Coordinates byName,
                                    Arrivals answering) {
            this.stopped = stopped;
            this.byName = byName;
            this.answering = answering;
        }

        BlockReason.RuleReadingStopped said() {
            if (said == null) {
                said = UnreadComparison.notAboutOwnValues(
                        placesIn(stopped.stoppedAt(), stopped.under(), byName, answering).origin(),
                        stopped.decided());
            }
            return said;
        }

        /** Where a reader goes about the stop: the call the arithmetic stopped at, or the rule
         *  itself where that is no call its author wrote. */
        RuleSite sentTo() {
            return RuleSite.ofTheCallStoppedAt(stopped.failedAt())
                    .orElse(RuleSite.theRuleItself());
        }

        /** Whether the comparison it stopped on orders the values, rather than singling one out. */
        boolean ordersTheValues() {
            return stopped.comparison().claim() instanceof ComparisonClaim.Cut;
        }
    }

    /** Where the arithmetic stopped in {@code read}, or null where it read it to the end. */
    private WhereTheFormStopped whereTheFormStopped(CanonicalForm read, Coordinates byName,
                                                   Arrivals answering) {
        return read instanceof CanonicalForm.NotRead stopped
                ? new WhereTheFormStopped(stopped, byName, answering) : null;
    }

    /**
     * The positions {@code e} names, which is what a clause this made nothing of can cost.
     *
     * <p>It cannot cost a position it does not name: nothing here relates one position to another —
     * that is the arm above — so a rule narrowing a position names it. The same walk
     * {@link #relating} makes, and for the same reason: a coordinate names itself, and nothing under
     * it is a coordinate of its own.
     */
    private void namedIn(Core e, Denotations at, Coordinates byName,
                         Arrivals answering, List<RuleKey> out) {
        for (Coordinate each : coordinatesIn(e, at, byName, answering)) {
            if (!out.contains(each.path())) {
                out.add(each.path());
            }
        }
    }

    /**
     * The coordinates {@code e} names, one per place, in the order the walk meets them.
     *
     * <p>Where a place answers to more than one name — a number is called one thing by the interval
     * algebra and another by everything else — the first is kept, which is the value's own
     * coordinate rather than a count taken of it. What is asked of one of these afterwards is what
     * its values are ordered on, and a count is ordered as a whole number whatever it counts.
     */
    private List<Coordinate> coordinatesIn(Core e, Denotations at,
                                           Coordinates byName,
                                           Arrivals answering) {
        Places places = placesIn(e, at, byName, answering);
        List<Coordinate> out = new ArrayList<>();
        for (RuleKey path : places.origin().positions()) {
            out.add(places.met().get(path));
        }
        return out;
    }

    /**
     * The same for a comparison, which is the two sides one after the other.
     *
     * <p>A comparison stands at no place of the value, so what it names is what its sides name and
     * the sides are what there is to walk. Read off a node holding both, this would be the same
     * walk reached through a value the readers below have no reason to hold.
     */
    private List<Coordinate> coordinatesIn(StatedComparison comparison, Denotations at,
                                           Coordinates byName,
                                           Arrivals answering) {
        List<Coordinate> out =
                new ArrayList<>(coordinatesIn(comparison.left(), at, byName, answering));
        out.addAll(coordinatesIn(comparison.right(), at, byName, answering));
        return out;
    }

    /**
     * What one expression is made of here, and which coordinate each place it named turned out to
     * be.
     *
     * <p>By the place and not by the whole of what a coordinate is. One place answers to more than
     * one name and the names carry the same rules, so a clause about one position is named once —
     * held under the coordinate instead, two names of one place would be two.
     */
    private record Places(ValueOrigin<RuleKey> origin, Map<RuleKey, Coordinate> met) {}


    /** What the place {@code path} is counted on, off whichever side of the comparison met it. */
    private static Carrier carrierAt(RuleKey path, Places left, Places right) {
        Coordinate here = left.met().containsKey(path) ? left.met().get(path)
                : right.met().get(path);
        return here == null ? null : here.carrier();
    }

    /**
     * What {@code e} is made of, in this reader's places.
     *
     * <p>The walk is {@link ValueOrigin}'s, so a clause and a {@code guard}'s comparison of the same
     * shape are taken apart the same way. What is this reader's own is the lookup: a clause names a
     * coordinate of the value it is written about, where a body names a position of an input.
     */
    private Places placesIn(Core e, Denotations at, Coordinates byName,
                            Arrivals answering) {
        Map<RuleKey, Coordinate> met = new LinkedHashMap<>();
        ValueOrigin<RuleKey> origin = ValueOrigin.of(e, at,
                new ValueOrigin.Reading<RuleKey, Denotations>() {

            @Override
            public RuleKey positionOf(Core here, Denotations where) {
                FactSubject named = nameOf(here, where);
                Coordinate found = named == null ? null : byName.get(named);
                if (found == null) {
                    return null;
                }
                met.putIfAbsent(found.path(), found);
                return found.path();
            }

            /** Looked up in the table's chains, the names walked once: the same subject
             *  {@link #positionOf} names each projection by, without naming each. */
            @Override
            public ValueOrigin.Reading.Along<RuleKey> positionAlong(Core.FieldProjection p,
                                                                    Denotations where) {
                Terms.Along held = terms.longestHeld(p, where, byName.chains());
                if (held == null) {
                    return null;
                }
                Coordinate found = byName.get(held.subject());
                met.putIfAbsent(found.path(), found);
                return new ValueOrigin.Reading.Along<>(held.upTo(), found.path());
            }

            /** A clause is written about the value in front of it, and there is no operation here
             *  that hands one of its parts out under a name of its own. */
            @Override
            public RuleKey madeFrom(Core here, Denotations where) {
                return null;
            }

            /**
             * What a name denotes, and the environment a {@code let}'s body is read in, both off
             * {@link Terms} — which is where a binding is entered for every reader that goes inside
             * one. Answered here instead, this would be a third account of what a name means beside
             * the two that already agree.
             */
            @Override
            public ValueStanding.ReadThrough<Denotations> readThrough(Core.Read name,
                                                                    Denotations where) {
                return terms.readThrough(name, where);
            }

            @Override
            public Denotations inside(Core.LetIn li, Denotations where) {
                return terms.inside(li, where);
            }

            /**
             * And an arm that opened a name is one this reader does not go inside, which it says
             * rather than reading the arm where the fork stands.
             *
             * <p>What a clause is about is one of a pair. The reading of values reads the same
             * conjunct and says which coordinates it constrained, and a coordinate this names that
             * the other never reached is a question standing with nothing to account for it
             * ({@link FieldDomains.AStandingQuestionWithNoAccount}) — which is the two coming
             * apart, not a fact about the model. That reading does not go inside a name an arm
             * opened, so neither does this one, and a clause whose arm reads what the arm bound
             * names one position fewer than it is about.
             *
             * <p>Which arms those are is {@link Terms}' answer and not a list kept here. It says
             * what choosing an arm binds and what that arm opened, and an arm that opened nothing
             * is read where the fork stands by every reader — a condition settles what it settles
             * wherever it is read, and a departure was taken where nothing was built.
             */
            @Override
            public ValueOrigin.Opened<Denotations> choosing(Choice.Decides decidedBy,
                                                            Denotations where) {
                Terms.Chose chose = terms.chose(decidedBy, where);
                return chose.opened() == null ? new ValueOrigin.Opened.Entered<>(chose.at())
                        : new ValueOrigin.Opened.NotEntered<>();
            }

            /** Whether an expression answers a value, of the tree this reading was made for, as
             *  for a body's reading next door. */
            @Override
            public boolean answers(Core here, Denotations where) {
                return answering.at(here);
            }
        });
        return new Places(origin, met);
    }

    /**
     * What one ordering comparison that placed no end leaves for a report to say, at each position
     * it names.
     *
     * <p>Only an ordering. A rule of another shape — a format, a membership, an equality — says
     * which values exist and not where they stop, so naming it as a line nothing read would send an
     * author after a boundary nobody wrote; and an equality names a value rather than an end, which
     * a report has nowhere to put — saying it went unread would state an obligation that does not
     * exist yet.
     *
     * <p>One finding per position and not one per clause, because that is what a reader acts on and
     * what a {@code guard}'s comparison already produces: a clause relating two coordinates has no
     * single position to be filed under, and both sides of it are positions this drew no line
     * through.
     *
     * <p>Which limit stopped it is {@link UnreadComparison}'s, so a {@code guard} of this shape
     * cannot come to a different answer. What is read here is only what each side of the comparison
     * came to, which is this reader's own way of looking a coordinate up.
     *
     * <p><b>And which positions there are findings for is the quantity's where there is one.</b>
     * The walk says what each place the comparison mentions is called and which came first; the
     * quantity says which of them the rule is about. Taken from the walk, {@code x + y - y <= 20}
     * left a finding at {@code y} of a rule its own canonical form had cancelled — and the word
     * left there was the word for {@code x}.
     *
     * <p>The reading and nothing beside it. The node to walk, what the rule states of its sides and
     * what the arithmetic made of them are three readings of one comparison, and handed over as
     * three arguments they are as much one comparison as the caller left them.
     */
    private void noLineDrawn(CanonicalForm read, Core clause, PartId<RuleRef.Invariant> part,
                            Denotations at,
                            Coordinates byName, Arrivals answering, Set<RuleKey> notShown,
                            SequencedMap<Object, FieldDomains.NoLine> out) {
        if (!(read.comparison().claim() instanceof ComparisonClaim.Cut)) {
            return;
        }
        StatedComparison comparison = read.comparison();
        Places left = placesIn(comparison.left(), at, byName, answering);
        Places right = placesIn(comparison.right(), at, byName, answering);
        Predicate<RuleKey> ordered = place -> carrierAt(place, left, right) != null;
        Map<RuleKey, Coordinate> met = new LinkedHashMap<>();
        for (Coordinate each : coordinatesIn(comparison, at, byName, answering)) {
            met.putIfAbsent(each.path(), each);
        }
        switch (cuts(read, byName, answering)) {
            case UnreadComparison.Quantity.Read<RuleKey> quantity -> {
                BlockReason.RuleWithoutLineReason why =
                        UnreadComparison.ofTheQuantity(quantity, ordered);
                // A relation divides no place only where it is shown to: at every other place it
                // relates, the other side is not shown to reach every value there.
                for (RuleKey path : UnreadComparison.filedAt(quantity, List.copyOf(met.keySet()))) {
                    file(met.get(path), part, clause,
                            why instanceof BlockReason.ComparisonRelatingTwoValues
                                    && notShown.contains(path)
                                    ? new BlockReason.RelationNotShownToReachEveryValue() : why,
                            out);
                }
            }
            // Where the reading stopped there is no quantity to be a subject, so every place the
            // walk met is asked, and asked for itself.
            case UnreadComparison.Quantity.NotRead<RuleKey> notRead -> {
                // And sent to the call the arithmetic stopped at, the same at every place since it
                // is one comparison's one stop.
                RuleSite sentTo = read instanceof CanonicalForm.NotRead stopped
                        ? RuleSite.ofTheCallStoppedAt(stopped.failedAt())
                                .orElse(RuleSite.theRuleItself())
                        : RuleSite.theRuleItself();
                for (Coordinate each : met.values()) {
                    file(each, part, clause, sentTo,
                            UnreadComparison.whereItStopped(ruleAt(each, left, right), notRead,
                                    ordered),
                            out);
                }
            }
        }
    }

    /**
     * The places a form over several of a value's places, held as its clause holds it, is shown to
     * leave undivided ({@link WhatARelationLeavesUndivided}).
     *
     * <p>A place takes every value its type holds where it is the value there, not a number taken
     * of it, and no part but this one names it: the rules of its type and of every value it sits in
     * are parts reaching this value, and one of them naming the place narrows what it takes. That
     * is also what leaves it tied to nothing — the only rule naming it is the one being asked of —
     * and where a place may lie is every value of its order, open where the order stops only
     * because what carries it does ({@link Carrier#asARelationReadsIt}). Two such places on one
     * carrier take the same values, so a form over the two alone is also asked of how far apart
     * they are ({@link WhatARelationLeavesUndivided#ofTheirDifference}), with nothing else held of
     * them.
     *
     * <p>A place another part names takes what the rest of the rules leave it, this part left
     * out: under {@code b >= c && a >= b}, what {@code a >= b} asks of {@code b} is what
     * {@code b >= c} leaves it, and {@code c} free leaves it every value. The rest may hold it
     * beside the places they name, so that is taken only where no chain of the rest ties it to
     * another place of the form ({@link PartsNaming#tiedWithout}): an amount held at nought or
     * more beside another, or the middle of {@code low <= mid && mid <= high} as the first part
     * asks of it. What the rest leave it is then also every value it may
     * take, and a place some values of which the clause holds at whatever the others are is one it
     * refuses no value of ({@link #refusesNoValueOf}).
     *
     * @param leftWithoutIt the run every value of which the rules other than this part leave the
     *                      value at a place, or null where none is shown
     */
    private static Set<RuleKey> undividedBy(CanonicalForm.Over over,
                                            PartId<RuleRef.Invariant> part,
                                            PartsNaming partsNaming,
                                            Function<RuleKey, NumericDomain.Bounds> leftWithoutIt) {
        List<Map.Entry<Coordinate, ExactRatio>> weighed = List.copyOf(over.weights().entrySet());
        // Which places no part but this one names, which is what ties a place to nothing.
        List<Boolean> alone = new ArrayList<>();
        for (Map.Entry<Coordinate, ExactRatio> each : weighed) {
            if (each.getValue() == null || each.getValue().signum() == 0) {
                return Set.of();
            }
            Coordinate at = each.getKey();
            boolean itsOwn = at.at().of() instanceof NumberAt.OfWhatNumber.OfItsOwnValue;
            alone.add(itsOwn && partsNaming.onlyNamedBy(at.path(), part));
        }
        List<WhatARelationLeavesUndivided.Term<RuleKey>> terms = new ArrayList<>();
        // The same terms, each taking the values of its carrier, for how far apart two of them are.
        List<WhatARelationLeavesUndivided.Term<RuleKey>> apart = new ArrayList<>();
        for (int i = 0; i < weighed.size(); i++) {
            Coordinate at = weighed.get(i).getKey();
            ExactRatio weight = weighed.get(i).getValue();
            boolean itsPlace = at.at().of() instanceof NumberAt.OfWhatNumber.OfItsOwnValue;
            boolean every = alone.get(i);
            // Every value of the place, ending where its order ends at a value a model holds.
            NumericDomain.Bounds values = at.carrier() == null ? NumericDomain.Bounds.OPEN
                    : at.carrier().asARelationReadsIt();
            NumericDomain.Bounds stops = at.carrier() == null ? null : at.carrier().whereItStops();
            // What the rest leave a place another part names, taken only where the rest tie it to
            // no other place of the form, each of which is the value at its place: otherwise it may
            // be held beside one of them. And only on an order with no end a model holds, which
            // would cut the run afterwards (Carrier#leavesARelatedRunWhole).
            NumericDomain.Bounds left = null;
            if (!every && itsPlace && apartFromTheOthers(weighed, i, part, partsNaming)
                    && at.carrier() != null && at.carrier().leavesARelatedRunWhole()) {
                NumericDomain.Bounds run = leftWithoutIt.apply(at.path());
                left = run == null ? null : run.meet(values);
            }
            // Where the rest leave it a run, that is every value it may take: the rest hold too.
            terms.add(new WhatARelationLeavesUndivided.Term<>(List.of(at.path()), weight,
                    left != null ? left : values, every ? values : left, null, itsPlace,
                    at.carrier() == null ? null : at.carrier().spacingBetweenValues(), stops));
            apart.add(new WhatARelationLeavesUndivided.Term<>(List.of(at.path()), weight,
                    values, every ? values : null, every ? at.carrier() : null, itsPlace,
                    at.carrier() == null ? null : at.carrier().spacingBetweenValues(), stops));
        }
        // Where the type the places take stops: read only where the two take the same values, so
        // the first place's is the other's.
        Carrier first = over.weights().keySet().iterator().next().carrier();
        NumericDomain.Bounds extent = first == null ? NumericDomain.Bounds.OPEN
                : first.whereItStops();
        Rel relation = over.comparison().claim().statedRelation();
        BiPredicate<RuleKey, RuleKey> overlap =
                (one, other) -> one.isAtOrUnder(other) || other.isAtOrUnder(one);
        // A term is shown to take anything only where nothing ties it to the others, so nothing
        // else needs saying of a pair.
        Set<RuleKey> out = new LinkedHashSet<>(WhatARelationLeavesUndivided.of(terms,
                over.constant(), relation, overlap, (one, other) -> true,
                first == null ? null : first.greatestWholeNumber()));
        out.addAll(WhatARelationLeavesUndivided.ofTheirDifference(apart,
                over.constant() == null ? null
                        : WhatARelationLeavesUndivided.Beside.just(over.constant()), relation,
                List.of(), new WhatARelationLeavesUndivided.WhereTheRepresentationStops(extent),
                overlap, first == null ? null : first.greatestWholeNumber(),
                WhatARelationLeavesUndivided.Operations.NONE, true));
        for (int i = 0; i < terms.size(); i++) {
            Carrier carrier = weighed.get(i).getKey().carrier();
            if (!out.containsAll(terms.get(i).madeOf()) && carrier != null
                    && refusesNoValueOf(terms, i, over.constant(), relation, overlap,
                            carrier.greatestWholeNumber())) {
                out.addAll(terms.get(i).madeOf());
            }
        }
        return Collections.unmodifiableSet(out);
    }

    /**
     * Whether a clause held as an invariant holds, at every value the term at {@code at} may take,
     * at some row the rest leave: some runs of its values hold the relation whatever the others
     * are, and the values between leave it either way ({@link WhatARelationLeavesUndivided.Leaves}).
     *
     * <p>A run a clause comes out true at is one it refuses no row of, so a value there is held to
     * nothing by this clause. Under {@code total <= subtotal} with both at nought or more, a total of
     * nought is below every subtotal; every other total has a subtotal on each side. What an
     * invariant refuses is no class of the place, so the line a body's comparison would draw at
     * nought is none here. A run the clause fails at is a value no row takes, which the rule
     * narrows the place to without stating an end, and nothing is shown.
     *
     * <p>Only where every other term is shown to take some run of values: a run holding the
     * relation whatever the others are needs the others to be something.
     */
    private static boolean refusesNoValueOf(List<WhatARelationLeavesUndivided.Term<RuleKey>> terms,
                                            int at, ExactRatio constant, Rel relation,
                                            BiPredicate<RuleKey, RuleKey> overlap,
                                            BigInteger greatest) {
        for (int i = 0; i < terms.size(); i++) {
            if (i != at && terms.get(i).realizes() == null) {
                return false;
            }
        }
        return WhatARelationLeavesUndivided.leavesOf(terms, at, constant, relation, overlap,
                (one, other) -> true, terms.get(at).spacing(), greatest)
                instanceof WhatARelationLeavesUndivided.Leaves.Settled settled
                && settled.runs().stream().allMatch(WhatARelationLeavesUndivided.SettledRun::holds);
    }

    /** Whether every place of {@code weighed} but the one at {@code at} is the value at its place,
     *  and the parts other than {@code part} tie none of them to the one at {@code at}. */
    private static boolean apartFromTheOthers(List<Map.Entry<Coordinate, ExactRatio>> weighed,
                                              int at, PartId<RuleRef.Invariant> part,
                                              PartsNaming partsNaming) {
        RuleKey here = weighed.get(at).getKey().path();
        for (int i = 0; i < weighed.size(); i++) {
            Coordinate other = weighed.get(i).getKey();
            if (i != at && (!(other.at().of() instanceof NumberAt.OfWhatNumber.OfItsOwnValue)
                    || partsNaming.tiedWithout(part, here, other.path()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * What a rule filed at {@code where} is about, as this reader knows it.
     *
     * <p>What this reader supplies is what it calls the place. Whether the rule states anything
     * about the values standing there is the same question a body's comparison is held to, and is
     * answered where both readers meet it.
     */
    private static RuleAt<RuleKey> ruleAt(Coordinate where, Places left, Places right) {
        return UnreadComparison.subjectAt(where.path(), left.origin(), right.origin());
    }

    /**
     * Written down where this conjunct holds a position's values down and places no end on them.
     *
     * <p>Everything outside what an invariant admits is refused at construction (E1903), so such a
     * rule restricts the position and the values it leaves out are no class of it (ADR-0090). Said
     * as a division, the sentence a reader is shown tells them the model divides a position its own
     * declaration says cannot hold the other side; passed over in silence, the position comes back
     * with no classes and nothing saying why, and a reader downstream takes the silence for the
     * model dividing it no way at all.
     *
     * <p><b>Nothing here reads the rule.</b> What a clause states about the values at a position is
     * worked out once, by the reading that turns clauses into sets, and every question below is put
     * to whichever answer owns it — so a predicate this compiler learns to read, a language that
     * turns out to be finite, and a congruence read one day all arrive without a word of this
     * changing. Read a second time here, this walk would be deciding for itself what a rule means
     * about a position, which is the one thing that has to have a single owner.
     *
     * <p><b>And every question is asked at the scope of what is filed.</b> What is written down
     * names one rule and one of its conjuncts, so what the conjunct contributed is asked of that
     * conjunct and what the rule left is asked of that rule's own tree. Taken from the declaration's
     * answer, which is met from every rule reaching the position, {@code invariant value == 7}
     * beside a rule that says nothing lends the second its narrowing — and the reason goes out
     * against the one rule that holds the position to nothing.
     */
    private void restricting(Core clause, ClauseOccurrence at, RuleRef.Invariant from,
                             Written of, PartId<RuleRef.Invariant> part,
                             Coordinates byName, RulesRead rules,
                             SequencedMap<Object, FieldDomains.NoLine> noLines, RunsRead runs) {
        ReadByClauses.OfAPart account = of.adoptedAt(at);
        ReadByClauses.OfARule rule = rules.ruleIn(from);
        if (account == null || rule == null) {
            return;
        }
        for (Map.Entry<FactSubject, Coordinate> each : byName.entrySet()) {
            FactSubject position = each.getKey();
            // What this conjunct did to the position, asked of each reading about its own work. A
            // part that put no constraint on the values restricts nothing, whatever else it settled
            // — a dead branch settles every position it named by imposing nothing on it — and one
            // that placed an end has a line, which is accounted for by whoever draws lines.
            // A part that put no constraint on the values restricts nothing, and one that placed an
            // end has a line — from the ordering it wrote, or from the run of the strings it
            // admits, which are the two ways a conjunct states where the values stop.
            if (!account.restricts(position) || account.stops(position)
                    || runs.bounds(position)) {
                continue;
            }
            // And where whether it states where the values stop was not worked out, nothing was
            // established about that. What is written down is what stopped it: said as a rule read
            // to the end without a line, a limit of this compiler would be published as a fact
            // about the model.
            // One finding per reason. A clause read a branch at a time can be stopped by one thing
            // in one branch and another in the next, and those send an author to two different
            // places; the first of them standing for the rest would make which one they are sent to
            // turn on which branch was written first.
            List<BlockReason.RuleReadingStopped> stopped = runs.stoppedAt(position);
            if (!stopped.isEmpty()) {
                stopped.forEach(why -> add(noLines,
                        new FieldDomains.NoLine(each.getValue().at(), part, clause, why)));
                continue;
            }
            // And where the position could not hand its rules on as sets, the same thing is
            // outstanding and no rule of it is why. Written down all the same: what a reader takes
            // from an absence here is that the model draws no line, and the truth is that nobody
            // worked out whether it does.
            BlockReason.RulesNotHandedOnAsSets notHandedOn = runs.notPublishedAt(position);
            if (notHandedOn != null) {
                add(noLines, new FieldDomains.NoLine(each.getValue().at(), part, clause,
                        notHandedOn));
                continue;
            }
            // And what the rule itself came to once its own choices are decided and its own
            // languages built, which is what says whether it holds the position down at all: in
            // `value == 5 || value /= 5` each side names values and the rule leaves the position
            // exactly as wide as it was.
            if (!rule.narrows(position)) {
                continue;
            }
            FieldDomains.NoLine said = new FieldDomains.NoLine(each.getValue().at(), part, clause,
                    new BlockReason.RuleRestrictingToAdmittedValues());
            add(noLines, said);
        }
    }

    /**
     * Both lists, the second's after the first's, each reason once — and a reason in both, met at
     * every figure either met it at ({@link BlockReason#factOf}).
     */
    private static List<BlockReason.RuleReadingStopped> alsoSaying(
            List<BlockReason.RuleReadingStopped> these,
            List<BlockReason.RuleReadingStopped> those) {
        Map<Object, BlockReason.RuleReadingStopped> out = new LinkedHashMap<>();
        these.forEach(each -> out.merge(BlockReason.factOf(each), each, BlockReason::together));
        those.forEach(each -> out.merge(BlockReason.factOf(each), each, BlockReason::together));
        return List.copyOf(out.values());
    }

    /**
     * One finding per rule and reason, however many readers arrive at it, and filed where the first
     * of them was: a second met at another figure is the same finding, met at both.
     */
    private static void add(SequencedMap<Object, FieldDomains.NoLine> noLines,
                            FieldDomains.NoLine said) {
        noLines.merge(said.key(), said, FieldDomains.NoLine::together);
    }

    /**
     * Where a rule about the strings at a position leaves that position, and which number it is
     * about.
     *
     * <p>Two answers of one recognition and neither read off the other. Which of a position's
     * numbers such a rule is written about is settled by the call, so it is written down whatever
     * became of the text in it — a format written out of a constant a module cannot reach is a rule
     * about the string as plainly as one written out. Where the strings stop is a further question,
     * asked only of a language this has, and answered under its own allowance.
     *
     * <p><b>Nothing here reads the rule.</b> What each conjunct states about the strings at a
     * position is worked out once, by the reading that turns clauses into sets, and arrives as the
     * position and the plan it left there. Read a second time here, this walk would be deciding for
     * itself what a predicate means about a position.
     *
     * <p>The ends stand beside the ends an ordering places and are the same kind of thing: this
     * conjunct states them, and which of them survives the rules beside it is
     * {@link DeclaredBounds.End#tighter}'s. So they go where a comparison's own end goes and not
     * among the ends worked out from what the rules leave together — a run is what this conjunct
     * admits, and no counterfactual is needed to find out that it placed it.
     *
     * <p>Only on the position's own value. A string is the one value with two numbers, and what a
     * run of the strings says is about the order they are written on and not about how many
     * characters they hold; a rule about the length is a rule about a whole number and is read
     * where whole numbers are.
     */
    private RunsRead runsOf(ReadingPlace stands,
                        Written of, InvariantStatementId statement,
                        Coordinates byName, List<Direct> out) {
        ReadByClauses.OfAPart account = of.adoptedAt(stands.at());
        if (account == null) {
            return RunsRead.NOTHING;
        }
        Map<FactSubject, Run> byPosition = new LinkedHashMap<>();
        account.aboutStrings().forEach((position, stated) -> {
            Coordinate found = byName.get(position);
            if (found == null) {
                return;
            }
            // The value's own number, built here rather than taken from the coordinate in hand: a
            // position measured by a count of itself has one of those, and a rule about the strings
            // is about neither that count nor whichever of the two this map happens to hold.
            NumberAt<RuleKey> value = NumberAt.valueOf(found.path());
            // And the strings only where the rule was read to them. What a rule this could not read
            // admits is not every string; it is not known, and a run read off what the reading left
            // would be a run of a set the rule does not have. Whether it states where the values
            // stop is undecided, which is not the same as its stating that they stop nowhere.
            switch (stated) {
                case AdmittedStrings.Admitting it ->
                        byPosition.put(position, placed(it.set(), value, statement, stands, out));
                case AdmittedStrings.NotKnown it ->
                        byPosition.put(position, new Run.Undecided(it.why()));
                // And a rule of a position that could not hand its sets on leaves the question
                // standing with nothing about the rule to say. What was not made is the position's
                // group of them, which this rule is no more answerable for than the one beside it.
                case AdmittedStrings.NotPublished it ->
                        byPosition.put(position, new Run.NotPublished(it.why()));
            }
        });
        return new RunsRead(byPosition);
    }

    /**
     * One position's ends, where the rule's strings are a run that holds it.
     *
     * <p>Three answers of the reading and three things to do. A run holds the values between two
     * places, and each of those the order does not already hold is an end this conjunct placed. A
     * language that is not one run leaves the position where it was. And a reading that ran out of
     * what it may build has established nothing, so what is written down is that it stopped —
     * folded into the second, a limit of this compiler would be published as a rule that draws no
     * line, which is a sentence about the model.
     *
     * <p>A run holding the position where the order already holds it is not one it bounds. Every
     * string is at or above the string of nothing, so a rule leaving the values from there upwards
     * with no end above them has said where none of them stop — and it is a run all the same, which
     * is why what is asked of it is which of its ends the rule placed.
     */
    private Run placed(ValueSet set, NumberAt<RuleKey> value, InvariantStatementId statement,
                       ReadingPlace stands, List<Direct> out) {
        return switch (extentOf(set)) {
            // A run holding one string is the rule naming a value rather than bounding a range, and
            // a value it names is a distinction of the position rather than an edge on it.
            case TextExtent.One run when run.holdsOneValue() -> new Run.NotBounding();
            case TextExtent.One run -> {
                boolean placed = false;
                if (run.holdsFromAbove()) {
                    placed = true;
                    out.add(new Direct(value, statement,
                            new InvariantBound(true, Endpoint.inclusive(run.first())), stands));
                }
                if (run.after() != null) {
                    placed = true;
                    out.add(new Direct(value, statement,
                            new InvariantBound(false, Endpoint.exclusive(run.after())), stands));
                }
                yield placed ? new Run.Bounding(value) : new Run.NotBounding();
            }
            case TextExtent.NoNamedRun _ -> new Run.NotBounding();
            // The strings are a run, and an end of it is no value a line can be drawn at. That is
            // not the rule drawing no line: it is what was not established about the run.
            case TextExtent.NotEstablished _ ->
                    new Run.Undecided(List.of(new BlockReason.OrderedExtentEndIsNoValue()));
            case TextExtent.NotBuilt it ->
                    new Run.Undecided(List.of(new BlockReason.OrderedExtentTooCostly(it.stopped())));
        };
    }

    /**
     * Where the strings {@code set} holds stop, answered once for the set wherever it is asked.
     *
     * <p>The same set comes back as often as the declaration is read, and it comes back again for
     * every conjunct whose contribution to an end is worked out by asking what the rules leave
     * without it. Where a set stops does not turn on which of those readings is asking, so it is
     * answered once — the allowance each answer is made under is the same, which is what makes the
     * second asking the same question rather than a cheaper one.
     *
     * <p>Filed under the set and not under a plan for one. Two rules whose strings came out the same
     * are one question here, and a plan is what would be built rather than what was — filed under
     * one, a hit would have to stand for two plans meaning the same thing, and this reading's
     * answer would depend on something no reader can see.
     */
    private TextExtent extentOf(ValueSet set) {
        return answers.extentOf(set);
    }

    /**
     * What one conjunct's rule about the strings at one position came to.
     *
     * <p>Three answers, and every reader of them takes the one it is given rather than working it
     * out again from what was produced. The ends this conjunct placed, the question it raises about
     * where the values stop, and whether an author is owed a word about a rule that drew no line
     * are three readings of this one answer — read back off the ends instead, the classification
     * would be derived from the thing it classifies.
     */
    sealed interface Run {

        /** The conjunct states where the values stop on {@code number}. */
        record Bounding(NumberAt<RuleKey> number) implements Run {}

        /** It states which strings stand there and stops them nowhere: the strings it admits are
         *  not one stretch of the order, or the stretch they make is one the order already holds. */
        record NotBounding() implements Run {}

        /**
         * Whether it states where the values stop was not worked out, and what stopped it.
         *
         * <p>Every reason, in the order the clause writes them. Two branches of one choice can be
         * stopped by two different things and those go out under two different words, so which of
         * them a reader is shown may not turn on which branch was written first.
         */
        record Undecided(List<BlockReason.RuleReadingStopped> why) implements Run {}

        /**
         * The position could not hand its rules on as the sets they leave, so there was no set to
         * ask.
         *
         * <p>Its own answer and not a reason of this rule's. What was not made is the position's
         * whole group of sets and no rule of it is answerable for that, so this carries no reason
         * to name one with — what it says is that the question about this conjunct stands, and the
         * one word for why is the position's ({@link BlockReason.RulesNotHandedOnAsSets}).
         *
         * @param why the position's word for it, which is the position's and carried here only to
         *            be said
         */
        record NotPublished(BlockReason.RulesNotHandedOnAsSets why) implements Run {}
    }

    /** What one conjunct's rules about strings came to, per position. */
    record RunsRead(Map<FactSubject, Run> byPosition) {

        static final RunsRead NOTHING = new RunsRead(Map.of());

        /**
         * The numbers this conjunct states the values stop on, in the order they were read.
         *
         * <p>Every one of them. One clause is read a branch at a time and the branches are joined,
         * so what it comes to is an answer per position — and a clause whose branches all state a
         * run at two positions states one at each. Held as one number, which of them a reader is
         * told about would be a choice nothing here may make.
         */
        Set<NumberAt<RuleKey>> bounding() {
            Set<NumberAt<RuleKey>> out = new LinkedHashSet<>();
            byPosition.values().forEach(each -> {
                if (each instanceof Run.Bounding it) {
                    out.add(it.number());
                }
            });
            return out;
        }

        /** What stopped the reading at each name it stopped at, for the classification to carry. */
        private SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> undecided(
                Coordinates byName) {
            SequencedMap<RuleKey, List<BlockReason.RuleReadingStopped>> out = new LinkedHashMap<>();
            byPosition.forEach((position, run) -> {
                Coordinate found = byName.get(position);
                if (run instanceof Run.Undecided it && found != null) {
                    out.put(found.path(), it.why());
                }
            });
            return out;
        }

        /** Whether this conjunct has a line at {@code position} — see {@link Run.Bounding}. */
        boolean bounds(FactSubject position) {
            return byPosition.get(position) instanceof Run.Bounding;
        }

        /** What stopped the reading at {@code position}, or null where nothing did. */
        List<BlockReason.RuleReadingStopped> stoppedAt(FactSubject position) {
            return byPosition.get(position) instanceof Run.Undecided it ? it.why() : List.of();
        }

        /**
         * Why this conjunct's rule about the strings at {@code position} was not handed on as a
         * set, or null where the position handed it on or the conjunct states none there.
         *
         * <p>Asked apart from {@link #stoppedAt} because the answer is not one of that one's. Those
         * are reasons about a rule and this one is about the position, and the two would be one
         * list only by giving the position's shortfall a rule to be filed against.
         */
        BlockReason.RulesNotHandedOnAsSets notPublishedAt(FactSubject position) {
            return byPosition.get(position) instanceof Run.NotPublished it ? it.why() : null;
        }

    }

    /**
     * Written down where this conjunct placed no end and its quantity is over one coordinate.
     *
     * <p>Off the canonical quantity, which is what says which number a rule is about. A rule naming
     * a value, one holding the value away from one, and one whose arithmetic no end could be read
     * from are three ways of leaving a coordinate somewhere without saying where — and read off the
     * spelling of a side instead, the third is a rule about nothing at all: {@code value * 2 >= 4}
     * has a bare name on neither side.
     *
     * <p>One coordinate, which is what leaves a relation out: a rule over a form on two of them is
     * about the pair, and an end attributed to it at either would be an end of a number it does not
     * divide.
     *
     * <p>What the rule does to that number is nobody's answer here. It is read afterwards, from
     * what the rules leave the coordinate without this conjunct
     * ({@link FieldDomains#movedEndsOf}).
     */
    private static void aboutOneCoordinate(CanonicalForm read, InvariantStatementId statement,
                                          SequencedMap<Candidate, Set<InvariantStatementId>> out) {
        if (!(read instanceof CanonicalForm.Over over) || over.numbers().size() != 1) {
            return;
        }
        aboutOneCoordinate(over.numbers().iterator().next().at(), statement, out);
    }

    /**
     * One conjunct's quantity over one number, as the walk gathers the statements that reach it.
     *
     * <p>What the candidates are being collected under while the clause is read, and no part of what
     * a reading answers. A candidate is made once, from the statements gathered here, rather than
     * remade with one more statement in it each time the walk meets another — which copied the set
     * it had grown so far, once per statement, for every statement.
     */
    private record Candidate(NumberAt<RuleKey> at, PartId<RuleRef.Invariant> part) {}

    /**
     * One candidate, kept once, with the statement that reached this number written into it.
     *
     * <p>A part reaching one number twice is one thing to ask a counterfactual about, because
     * taking a part away takes away everything it stated. Which statements those were is another
     * question and is kept: the intervention is the conjunct's, and what tells the end on this
     * number from the end the same conjunct accounts for on another is which of its statements are
     * about which.
     */
    private static void aboutOneCoordinate(NumberAt<RuleKey> at, InvariantStatementId statement,
                                           SequencedMap<Candidate, Set<InvariantStatementId>> out) {
        out.computeIfAbsent(new Candidate(at, statement.part()), _ -> new LinkedHashSet<>())
                .add(statement);
    }

    /** One finding, kept once. A coordinate reached twice is one place with one thing to say. */
    private static void file(Coordinate where, PartId<RuleRef.Invariant> part, Core clause,
                             BlockReason.RuleWithoutLineReason why,
                             SequencedMap<Object, FieldDomains.NoLine> out) {
        file(where, part, clause, RuleSite.theRuleItself(), why, out);
    }

    /** The same, sent to {@code sentTo}: two calls that stop one part at one place are two. */
    private static void file(Coordinate where, PartId<RuleRef.Invariant> part, Core clause,
                             RuleSite sentTo, BlockReason.RuleWithoutLineReason why,
                             SequencedMap<Object, FieldDomains.NoLine> out) {
        add(out, new FieldDomains.NoLine(where.at(), part, clause, sentTo, why));
    }

    /**
     * What this reader's arithmetic made of one recognised comparison.
     *
     * <p>Two questions come off one reading. Which coordinates the quantity is over is what says
     * whether a rule relates two positions or bounds one, and what is left when they cancel is what
     * says whether the rule holds of every row. Read separately, each reader calls the same
     * arithmetic on the same two sides and the answers agree only for as long as the calls are kept
     * the same, which is why the assessment a {@code guard}'s comparison goes through is one
     * reading as well.
     *
     * <p><b>The comparison it was read of, in every case.</b> A reader below has the node to walk
     * and what the rule states of its sides without going back to either: this is what one
     * comparison came to, and not a result standing beside a comparison somebody handed over with
     * it.
     *
     * <p><b>And the number left over only where there is one.</b> A residue is what the two sides
     * come to once the positions have gone, so there is one exactly where the canonical form has no
     * position left in it. Held beside a quantity that says the same thing, the two are one fact
     * with two accounts, and a reader asking the residue whether the positions cancelled is
     * answered by whichever account its writer kept in step. Here the residue is a field of the one
     * case that has one: a residue standing beside a position is not refused, it is unwritable.
     */
    private sealed interface CanonicalForm {

        /** The comparison this is the reading of, as the clause states it — the denial the clause
         *  was read under is already inside the claim, so nothing below applies one. */
        StatedComparison comparison();

        /**
         * The canonical form has no position left in it, and this is what {@code left - right} came
         * to.
         *
         * <p>Which is not the same as the comparison naming no position: {@code lo - lo > 0} and
         * {@code 1 > 0} both arrive here, and what tells them apart is whether the clause names a
         * position at all — asked by the one authority for that question, which is the walk over
         * the clause, and not by this.
         */
        record CutsNothing(StatedComparison comparison, ExactRatio residue)
                implements CanonicalForm {

            /**
             * Whether the comparison holds of every row there is.
             *
             * <p>Asked only here, because only here is there a number for it to be true of.
             * {@code lo - lo >= 0} is {@code 0 >= 0}, which every row satisfies; {@code lo - lo >=
             * 1} is {@code 0 >= 1}, which no row satisfies, and a rule that admits nothing is the
             * opposite of one that restricts nothing. Read off the empty quantity alone, the two
             * came out alike.
             *
             * <p>Every comparison and not the orderings alone. Which operator is written is no part
             * of whether a rule states anything: {@code lo - lo == 0} holds of every row exactly as
             * the first one does, and an author who wrote it would have been told that which values
             * may stand at {@code lo} is a question nothing answered. What the comparison decides
             * is what the residue has to be, and which way the residue has to stand is what the
             * relation it states is answered at.
             *
             * <p>Of the comparison the clause states, which is where the denial has already gone.
             * Asked of the one an author spelled, this answers about {@code 0 >= 0} for a clause
             * stating {@code 0 < 0}, and a reader has to pair it with a polarity to get back what
             * the rule says — which is the pairing being remembered once per reader.
             */
            boolean holdsOfEveryRow() {
                return comparison.claim().statedRelation().holds(residue.signum());
            }
        }

        /**
         * The arithmetic read no form here, and what it was looking at when it stopped.
         *
         * <p>The node and the environment it was read in, which is what the walk stopped at. Not
         * what a reader downstream makes of them: which subject that expression is about is an
         * answer, and holding it here would put an answer inside what a classification is asked of.
         */
        record NotRead(StatedComparison comparison, Core stoppedAt, Core failedAt,
                       Denotations under, Optional<NonAffineOperation> decided)
                implements CanonicalForm {}

        /**
         * Each side was read as a form, and the difference of the two has no representation.
         *
         * <p>Its own arm beside {@link CutsNothing} and {@link NotRead}: no position was cancelled
         * and no reading stopped, and what is missing is a number.
         */
        record NoRatioHolds(StatedComparison comparison) implements CanonicalForm {}

        /**
         * The canonical form is over these numbers.
         *
         * <p>One arm for one and for several. How many there are is what an answer turns on — a
         * rule over one bounds it, a rule over two relates them — and that is read off the set
         * where the answer is given. Split here, this would be carrying the answer's distinction
         * in the classification's vocabulary.
         *
         * <p><b>The numbers and not the names.</b> A name carries more than one — a string has its
         * own order and its length — so a form over two numbers of one name is over two things, and
         * counting the names would call it one. What the places are is read off these
         * ({@link #positions}), which is the direction that loses nothing.
         *
         * <p><b>A set and no order.</b> These are the atoms the canonical form has a coefficient
         * for, and what a form is does not say which of them comes first. A reader that needs them
         * in an order gets one from the walk over the clause, which met them somewhere
         * ({@code UnreadComparison.over}). Typed as a sequence, this would promise an order that is
         * whatever a hash of the atoms happened to give.
         */
        record Over(StatedComparison comparison, Set<Coordinate> numbers,
                    Map<Coordinate, ExactRatio> weights, ExactRatio constant)
                implements CanonicalForm {

            public Over {
                if (numbers.isEmpty()) {
                    throw new IllegalArgumentException(
                            "a form over no number is one whose positions cancelled, which is"
                                    + " the arm with the residue");
                }
                numbers = Set.copyOf(numbers);
                weights = Collections.unmodifiableMap(new LinkedHashMap<>(weights));
                if (!weights.keySet().equals(numbers)) {
                    throw new IllegalArgumentException("each number of a form is weighed: "
                            + weights + " over " + numbers);
                }
                // One name and two of its numbers is a form the language cannot write today, since
                // a shape declares one measure of itself. Refused here rather than passed on: the
                // answer for such a form is neither of the two a reader has — it is over one name
                // and over two numbers — so a reader handed either would be told what the form does
                // not say.
                if (numbers.stream().map(Coordinate::path).distinct().count() == 1
                        && numbers.size() != 1) {
                    throw new IllegalStateException(
                            "a form over one name and more than one of its numbers: " + numbers);
                }
            }

            /** The places these numbers are at, which is fewer than the numbers wherever one name
             *  carries two. */
            Set<RuleKey> positions() {
                Set<RuleKey> out = new LinkedHashSet<>();
                numbers.forEach(each -> out.add(each.path()));
                return out;
            }
        }
    }

    /**
     * What the form cuts, in the words {@link UnreadComparison} reads.
     *
     * <p><b>The projection runs this way and only this way.</b> A canonical form is what the clause
     * came to; a quantity is the vocabulary the answer about it is given in, and which arm it is
     * turns on how many positions are left and on what the walk met where the reading stopped. So
     * an answer is made from a classification, and no classification is made from an answer — which
     * is what {@code Required} being independent of the readers rests on one layer up.
     *
     * <p>Here rather than on the form, so that the classification's own value names nothing
     * {@link UnreadComparison} declares. Held as a field of it, the two would be one reading with
     * two accounts and the answer would be inside the thing it is an answer about.
     */
    private UnreadComparison.Quantity<RuleKey> cuts(CanonicalForm form,
                                                    Coordinates byName,
                                                    Arrivals answering) {
        return switch (form) {
            case CanonicalForm.NotRead it -> new UnreadComparison.Quantity.NotRead<>(
                    placesIn(it.stoppedAt(), it.under(), byName, answering).origin(),
                    it.decided());
            case CanonicalForm.CutsNothing _ -> new UnreadComparison.Quantity.CutsNothing<>();
            case CanonicalForm.NoRatioHolds _ -> new UnreadComparison.Quantity.NoRatioHolds<>();
            case CanonicalForm.Over it -> it.positions().size() == 1
                    ? new UnreadComparison.Quantity.OverOne<>(it.positions().iterator().next())
                    : new UnreadComparison.Quantity.OverSeveral<>(it.positions());
        };
    }

    /**
     * Whether the arithmetic of {@code read} stopped at an operation it names as one no form says,
     * which is what each place the comparison names is told
     * ({@link UnreadComparison#whereItStopped}). A stop at a value this reading has no atom for
     * names no operation, and says nothing a line another reading draws would contradict.
     */
    private static boolean noFormSaysIt(CanonicalForm read) {
        return read instanceof CanonicalForm.NotRead stopped && stopped.decided().isPresent();
    }

    /**
     * That reading, made once for a comparison.
     *
     * <p>Of a comparison and not of a node, because whether the operator compares is settled where
     * one is recognised and a caller has to hold that to get here. Taking the node, this would
     * settle it a second time and owe an answer for the case where it does not compare — a case
     * nothing reaches, so nothing would notice what the answer came to be.
     *
     * <p>This reader's own, because the atoms are: a clause names a coordinate of the value it is
     * written about. What is done with the answer is {@link UnreadComparison}'s, so a {@code guard}
     * of the same shape in a body two declarations away is described in the same words — which is
     * what {@code invariant Int.add(length.value, width.value) <= 150} and the guard beside it are.
     */
    private CanonicalForm canonicalFormOf(StatedComparison recognised, Denotations at,
                                          Coordinates byName) {
        // Named against this reader's own coordinates rather than against every number the
        // discharge procedure can identify. A value that is a number and is no coordinate of the
        // subject is one the walk stops at, so the expression and its environment come back
        // together — read as an atom and found unprojectable afterwards, both were already gone.
        AffineForms.Outcome<FactSubject, Denotations> left =
                terms.outcomeOf(recognised.left(), at, byName::containsKey);
        AffineForms.Outcome<FactSubject, Denotations> right =
                terms.outcomeOf(recognised.right(), at, byName::containsKey);
        for (AffineForms.Outcome<FactSubject, Denotations> side : List.of(left, right)) {
            if (side instanceof AffineForms.Outcome.StoppedAt<FactSubject, Denotations> stopped) {
                return new CanonicalForm.NotRead(recognised, stopped.node(),
                        stopped.firstStop().node(), stopped.at(),
                        stopped.why().nonAffineOperation());
            }
        }
        // Each side is a form, and the difference of the two can be one no ratio holds. That is a
        // reading that ran to the end and cannot write down what it found, which the clause is
        // told as such and not as one that cuts nothing or one nothing read.
        if (!(((AffineForms.Outcome.Composed<FactSubject, Denotations>) left).form()
                .minus(((AffineForms.Outcome.Composed<FactSubject, Denotations>) right).form())
                instanceof ExactAnswer.Held<LinearForm<FactSubject>> difference)) {
            return new CanonicalForm.NoRatioHolds(recognised);
        }
        LinearForm<FactSubject> whole = difference.value();
        // The numbers the form is left over, counted as numbers. A path carries more than one — a
        // string has its own order and its length — so a form over two numbers of one name is over
        // two things, and counting the names would call it one.
        Set<Coordinate> numbers = new LinkedHashSet<>();
        // And what each is weighed by, which two names for one number weigh together — null where
        // that is no number held.
        Map<Coordinate, ExactRatio> weights = new LinkedHashMap<>();
        for (Map.Entry<FactSubject, ExactRatio> each : whole.coefs().entrySet()) {
            Coordinate number = byName.get(each.getKey());
            numbers.add(number);
            // Asked whether the number was weighed before, and not read off the weight: a sum no
            // number holds is null, and is no weight to start again from.
            weights.put(number, !weights.containsKey(number) ? each.getValue()
                    : weights.get(number) == null ? null
                    : weights.get(number).plus(each.getValue()).orNull());
        }
        return numbers.isEmpty() ? new CanonicalForm.CutsNothing(recognised, whole.constant())
                : new CanonicalForm.Over(recognised, numbers, weights, whole.constant());
    }

    /**
     * Files {@code from} under every coordinate this comparison could carry a bound to.
     *
     * <p>Every coordinate it names and not only the two it compares: a bound reaches a position
     * along the differences, so a clause reading {@code a} is a way {@code a}'s edge can have been
     * moved even where the number came from somewhere further off.
     */
    private void relating(Core clause, TypeSymbol.AtModule from, Denotations at,
                          Coordinates byName,
                          Map<RuleKey, SequencedSet<TypeSymbol.AtModule>> narrowers) {
        // Every subexpression standing here and not only the node: a projection's shorter
        // projections are not children, and each may be the coordinate.
        FactSubject named = terms.heldAt(clause, at, byName.chains());
        if (named != null) {
            narrowers.computeIfAbsent(byName.get(named).path(), _ -> new LinkedHashSet<>())
                    .add(from);
            return;   // a coordinate names itself and nothing under it is one of its own
        }
        Core.forEachChild(clause, child -> relating(child, from, at, byName, narrowers));
    }







    /** A position read from no source, for the reads this makes to stand at. */
    private static final SourcePos NOWHERE = new SourcePos(0, 0);

    /**
     * Analyzes one behavior body against the bindings its inputs are. What a clause of it may stop
     * this reading on is settled where the clause is typed and arrives as an answer
     * ({@link SecondaryClauseReading}), so the walk here runs to the end or the compile stops: a
     * failure the walk raises is this compiler's and not the body's. A {@code null} body is one the
     * analysis representation could not be built or typed for, and is not analyzed at all, which is
     * the {@code ABANDONED} this answers with.
     */
    static Findings analyze(Core body, RuleReadingContext reading,
                            Map<ValueName.Behavior, AssumedContract> contracts,
                            Scope params) {
        return analyze(body, reading, contracts, params, ValueTemplates.NONE);
    }

    /**
     * The same, over a body that builds values whose bodies are held in {@code templates}.
     */
    static Findings analyze(Core body, RuleReadingContext reading,
                            Map<ValueName.Behavior, AssumedContract> contracts,
                            Scope params, ValueTemplates templates) {
        InvariantChecker c = new InvariantChecker(reading, contracts, templates);
        if (body == null) {
            return Findings.notRun();
        }
        c.entering(body, c.parametersEntered(params, body.pos()));
        Set<ConstructionsShownToHold.Copy> shown = new LinkedHashSet<>();
        c.proved.forEach((copy, holds) -> {
            if (holds) {
                shown.add(copy);
            }
        });
        return new Findings(c.errors, c.warnings, Status.COMPLETE,
                new DeparturesNoRunTakes(c.departures), new ConstructionsShownToHold(shown));
    }

    /**
     * Whether the check discharges every clause of {@code made} from what the declarations say of
     * {@code params} alone, over the values {@code templates} say what they are defined as: no
     * guard above it is read, so what holds here holds wherever it is built, and the construction
     * never aborts. A construction the check cannot read, or cannot
     * settle, is not discharged.
     */
    public static boolean discharges(Core.Construct made, RuleReadingContext reading,
                                     Scope params, ValueTemplates templates) {
        InvariantChecker c = new InvariantChecker(reading, Map.of(), templates);
        // Only the parameters it reads: what the declarations say of another says nothing of it,
        // and taking every one of a behavior's in is most of what asking costs.
        c.entering(made, c.parametersEntered(params, WhatABodyReads.namesReadBy(made, made),
                made.pos()));
        return c.errors.isEmpty() && c.verdicts.get(made) == Verdict.PROVED;
    }

    /** What is known once every parameter in {@code params} is taken in. */
    private Entered parametersEntered(Scope params, SourcePos at) {
        return parametersEntered(params, params.bindings().keySet(), at);
    }

    /** What is known once the parameters in {@code params} that are in {@code among} are taken
     *  in. */
    private Entered parametersEntered(Scope params, Set<BindingId> among, SourcePos at) {
        Entered in = engine.nothingEntered();
        for (Map.Entry<BindingId, Scope.Binding> p : params.bindings().entrySet()) {
            if (among.contains(p.getKey())) {
                in = enter(new Core.Read(p.getValue().name(), p.getKey(), p.getValue().type(),
                        at), in.known(), in.at());
            }
        }
        return in;
    }

    private void entering(Core body, Entered in) {
        entering(body, in.known(), in.at(), ONE_READING);
    }

    /**
     * Records a limit this reading stopped on, for a test in this package to read.
     *
     * <p>It takes a {@link WhatTheCheckCannotRead} and nothing wider, which is the whole of how the
     * two questions are kept apart. One is about the program and about how much of it this compiler
     * can follow, and falling open on it is right: the run-time check stands, and a limit of this
     * analysis may never reject a valid program. The other is about the compiler — a node refusing
     * to be built, a walk reaching a state it says cannot exist — and there is no reading of the
     * program under which it is acceptable.
     *
     * <p>Which of the two a failure is, is not decided here and is not decided from its type. It is
     * decided where the limit was met, by whoever had the standing to say so, and what arrives here
     * is that decision. A failure nobody made one of cannot reach this method: it is not caught
     * anywhere below, and it stops the compile as what it is.
     */
    static void gaveUp(String where, WhatTheCheckCannotRead why) {
        List<GaveUp> watching = GAVE_UP;
        if (watching != null) {
            watching.add(new GaveUp(where, why));
        }
    }

    // --- the walk ------------------------------------------------------------------------------

    /**
     * Walks {@code e} as a region of its own, over what holds where the region begins.
     *
     * <p>Nothing more than that, and it used to be more. What the answers under {@code e} guarantee
     * was read here, over the whole subtree, before anything in it was walked — so a construction
     * standing in an argument was judged under what the call around it promises about the very
     * answer that argument has not yet produced, and under what a sibling evaluated after it
     * answers. Facts flowed backwards through the evaluation. They are taken in where the walk
     * evaluates the expression that answers them now ({@link PathEngine#answeredHere}), which is
     * the order they hold in.
     *
     * <p>What the region left, which is not the same as what holds outside it. An arm is read under
     * the condition that chose it and a binding's body under what the binding holds, and a caller
     * standing outside is somewhere none of that is true — so what a caller may take from this is
     * whether anything leaves at all, and the rest only where it can say that this region is the
     * whole of the way on ({@link #carriedOnFrom}).
     *
     * <p>Which is the whole of why this answers at all. It answered nothing while the walk did, and
     * kept on answering nothing after the walk began carrying what a step leaves into the next — so
     * every region boundary was a place the two halves came apart again: the facts were dropped,
     * rightly, and the one thing a caller is owed went with them. There is one rule and it is
     * applied at every boundary, rather than at the boundary a defect was found at.
     *
     * <p>Nothing reaches what this was handed, so there is nothing under it to be about. Asked here
     * and again in the walk, because the walk is itself where the conditions can come to contradict.
     */
    private Known entering(Core e, Known given, Denotations at, ContextMultiplicity copies) {
        if (engine.reachability().reachesNothing(given)) {
            return given;
        }
        return walk(e, given, at, copies);
    }

    /**
     * What a fork leaves a continuation: what stood before it, what each way out of it left, and
     * where the ways were read.
     *
     * <p>A way that reaches nothing is not a way out. Where none is left, no run leaves the fork and
     * the continuation is reached by nothing — which is the fork's completion and is a different
     * thing from any of its arms' facts.
     *
     * <p>Where exactly one is left, what that way settled holds of the continuation. Not a branch
     * fact escaping its branch: a continuation reached through one way and through no other is
     * reached under what that way settled, and calling it a branch fact there would be reading the
     * fork as though it still had two.
     *
     * <p>And only where that way was read where the continuation stands. An arm reads its binding
     * under denotations the continuation is outside of, and what is stated there names a place a
     * caller cannot see; what survives such a way is that something did, and no more.
     *
     * <p>Which is what {@link Entered} is taken for and not a {@code Known} beside a
     * {@code Denotations}. Those are the two halves of one answer — a state and where it is stated —
     * and handed over as two parameters they can be got from two places: a state settled inside a
     * binder, paired with the denotations outside it, reads as a state that holds out there. Taken
     * as the pair, that is not a thing a caller can write.
     *
     * <p>Where more than one is left, what stood before the fork. Two states have no join here —
     * making one is a different thing to build — and what stood before them is what they still
     * agree on.
     */
    private Known carriedOnFrom(Entered before, List<Entered> ways) {
        List<Entered> left = ways.stream()
                .filter(w -> !engine.reachability().reachesNothing(w.known())).toList();
        if (left.isEmpty()) {
            return before.known().reachingNothing();
        }
        return left.size() == 1 && left.getFirst().at() == before.at()
                ? left.getFirst().known() : before.known();
    }

    /**
     * What is known after the value a {@code let} is given has been evaluated.
     *
     * <p>A closure is read where it is applied, and a build of a value is read where the value is
     * held: what a value comes to does not turn on where it is built, so the constructions in it
     * are owed once, under nothing that was assumed on the way to any build of it.
     */
    private Known walkedValue(Core value, Known k, Denotations at, ContextMultiplicity copies) {
        return switch (Core.withoutStanding(value)) {
            case Core.Block _ -> k;
            case Core.MaterialisedValue build -> {
                Core template = templates.bodyOf(build);
                Boolean answers = templateAnswers.get(template);
                if (answers == null) {
                    Known left = entering(template, engine.nothingKnown(), engine.insideATemplate(),
                            ONE_READING);
                    answers = !engine.reachability().reachesNothing(left);
                    templateAnswers.put(template, answers);
                }
                // What the value constructs is judged once, where it is held, and what was learned
                // there is not the caller's. Whether it comes back is: an evaluation no run carries
                // a value on from is one nothing written after is reached from, whichever build
                // asked.
                yield answers ? k : k.reachingNothing();
            }
            default -> walk(value, k, at, copies);
        };
    }

    /**
     * One step of a region, over facts that already hold where the step begins — and what a
     * continuation of {@code e} inside this region may take out of it.
     *
     * <p><b>What is answered is what {@code e} having answered leaves true.</b> Everything
     * {@code e} evaluates on its way is walked first and in the order it runs
     * ({@link souther.compiler.core.Evaluated}), each handing what it left to the next, and what
     * {@code e} itself guarantees is added last ({@link PathEngine#answeredHere}) — because an
     * evaluation answers after the values it was computed from have answered. A construction is
     * therefore judged under what its own fields have answered and under nothing that is evaluated
     * after it.
     *
     * <p><b>Branch facts do not come out.</b> An arm is read under the condition that chose it and
     * a binding's body under what the binding holds, and neither is true of a continuation standing
     * outside; those are regions of their own ({@link #entering}) and answer nothing back. What
     * comes out of a fork is what the fork's own strict prefix left — its condition, its scrutinee,
     * the construction an attempt tried — and what the fork itself guarantees.
     *
     * <p>So a step that reaches nothing answers a state that reaches nothing, and every step after
     * it in the same region is handed one.
     */
    private Known walk(Core e, Known k, Denotations at, ContextMultiplicity copies) {
        if (engine.reachability().reachesNothing(k)) {
            return k;
        }
        // Standing as a wider type evaluates nothing, constructs nothing and settles nothing: what
        // is walked is what it holds, and what that leaves is what this leaves.
        if (e instanceof Core.Widen w) {
            return walk(w.value(), k, at, copies);
        }
        Core.LetIn standing = bindingInValueIn(e);
        if (standing != null) {
            // A call this analysis expanded is a binding holding what it was given, and where that
            // binding stands inside a value — under a field read, under one side of a comparison —
            // it is not one the walk steps into. What it holds is then a name nothing has entered,
            // which denotes nothing: the chain off it names no location, and a construction over a
            // term nothing can name is owed no clause at all. Entered here, what is left is the tree
            // the source would have written with a `let`, which is the tree the rest of this walk
            // already reads — so a construction moved into a helper reads the terms its caller's
            // guards settled, which is what the expansion is for.
            Known held = walkedValue(standing.value(), k, at, copies);
            Entered in = bindLet(standing, held, at);
            // The rebuilt tree is the whole of this expression, so it is the one way on. What it
            // settles is inside the binder the expansion introduced and does not come back out;
            // that no run leaves it is about this expression and does.
            return carriedOnFrom(new Entered(held, at), List.of(new Entered(
                    entering(without(e, Set.of(standing), standing.body()), in.known(), in.at(),
                            copies),
                    in.at())));
        }
        SplitSite site = splitValueIn(e);
        Split split = site == null ? null : splitOf(site.split());
        // What the arms' readings are copied to, which is the same for every arm of the split: a
        // split is opened for all of them or for none, so nothing here spends against a sibling.
        ContextMultiplicity inAnArm = split == null ? null : opens(copies, split.arms().size());
        if (inAnArm != null) {
            // A case split in a value position is one of its arms, and which one is decided by what
            // it asks — an `if` by its condition, a `match` by which case the scrutinee is. So this
            // is read once with each arm standing there, under what choosing that arm settles, and
            // what the readings find is said once. Every place such a value can be given — to a
            // field, to a name, to a guard — is this one place.
            Core value = site.split();
            // Everything about the split is read where it stands, which is inside every binder on the
            // way down to it and not at the outer place the reading is decided on: what it asks, and
            // what the asking's own subtree is. Read at the outer place, what it asks names binders
            // nothing has entered, which denote nothing — it would settle nothing, and a construction
            // written inside it would be one nothing can be said of.
            Entered inside = scopeOf(site, k, at);
            Known within = inside.known();
            Denotations there = inside.at();
            // What the split asks is evaluated before any arm is, so it is walked here and what it
            // leaves is what the arms are read under.
            within = walk(split.asked(), within, there, copies);
            Set<Core> alike = sameSplit(e, at, value, there);
            // The readings start from where the split stood, not from outside it. The tree each is
            // given still holds those binders and walks into them again, which is why entering one
            // already entered is nothing: a second transition would forget what the arm settled.
            List<Map<Occurrence, Reported>> readings = new ArrayList<>();
            List<Entered> ways = new ArrayList<>();
            for (Arm arm : split.arms()) {
                Entered under = arm.under().entering(within, there);
                Read read = reading(without(e, alike, arm.body()), under.known(), under.at(),
                        inAnArm);
                readings.add(read.found());
                ways.add(new Entered(read.left(), under.at()));
            }
            say(readings);
            // The readings are the ways this expression is left, one per arm, and they are two
            // answers rather than one: what each found is said once ({@link #say}), and whether any
            // of them leaves anything at all is what a continuation after the split is reached by.
            // What the split asks was read inside every binder on the way down to it, so what it
            // settled is stated where the continuation is not. Taking it back out is the same rule
            // again — the binders are a region and the asking is its one way — and it is asked
            // before the arms are folded, so that what the arms are held against is a state the
            // caller can read.
            Known prefix = carriedOnFrom(new Entered(k, at), List.of(new Entered(within, there)));
            carried(site.scope().size(), prefix == within);
            return carriedOnFrom(new Entered(prefix, at), ways);
        }
        Known evaluated = switch (e) {
            case Core.Construct made -> {
                // The fields are what a construction evaluates, and it is built once they have all
                // answered — so it is judged after them and under what they left, and not before
                // them under what stood outside.
                Known out = evaluating(made, k, at, copies);
                if (engine.reachability().reachesNothing(out)) {
                    yield out;
                }
                // A construction the value fails wherever it is built is one that aborts, so what
                // is written after it is written after nothing — the same shape as an operation
                // that answers no value, and taken in through the same door. So is one no way the
                // conditions on the path come apart in reaches.
                yield carriedOn(out, judge(made, out, at, copies));
            }
            case Core.If iff -> {
                Known out = walk(iff.cond(), k, at, copies);
                Known held = entering(iff.then(),
                        predicates.assumeCond(iff.cond(), out, at, true).known(), at, copies);
                Known otherwise = entering(iff.els(),
                        predicates.assumeCond(iff.cond(), out, at, false).known(), at, copies);
                yield carriedOnFrom(new Entered(out, at),
                        List.of(new Entered(held, at), new Entered(otherwise, at)));
            }
            case Core.IfConstructed ic -> {
                // The attempt's own construction cannot abort — a failing invariant is the else
                // branch — so it is checked for a decided violation and never warned about as a
                // possible one. Its field values are walked on their own so a construction nested
                // inside an argument is still an ordinary, aborting one.
                Known out = evaluating(ic.construct(), k, at, copies);
                if (engine.reachability().reachesNothing(out)) {
                    yield out;
                }
                // An attempt is the one construction a failing invariant does not abort: the
                // departure is taken and the run carries on, so what this comes out as says nothing
                // about whether anything is reached — but one no way reaches is reached by nothing,
                // and neither is what follows it.
                out = carriedOn(out, judgeAttempt(ic, out, at, copies));
                if (engine.reachability().reachesNothing(out)) {
                    yield out;
                }
                // Reaching `then` is the construction having held, so the binding carries the type's
                // invariant exactly as an input of that type does — which is a location, and not the
                // construction read again. What the construction denotes is what the check could say
                // of the attempt, and an attempt is written where it could not say enough: an
                // expression it cannot name denotes nothing, and inheriting that would drop the one
                // thing reaching this branch established.
                Entered in = engine.enteringBuilt(Choice.Decides.ofBuilt(ic), out, at);
                List<Entered> ways = new ArrayList<>();
                ways.add(new Entered(entering(ic.then(), in.known(), in.at(), copies), in.at()));
                // Each departure stands where the invariant did not hold, and nothing was built
                // there, so none of them is seeded with anything the attempt would have guaranteed.
                Known departing = out;
                ic.els().forEach(arm ->
                        ways.add(new Entered(entering(arm.body(), departing, at, copies), at)));
                yield carriedOnFrom(new Entered(out, at), ways);
            }
            case Core.LetIn li -> {
                // A closure is read where it is applied: what its parameter holds is decided there,
                // and reading it here would read every construction in it with the element unknown.
                Known out = walkedValue(li.value(), k, at, copies);
                Entered in = bindLet(li, out, at);
                // The body is the one way on: what a `let` answers is what its body answers, so a
                // body no run leaves is a `let` no run leaves.
                yield carriedOnFrom(new Entered(out, at), List.of(new Entered(
                        entering(li.body(), in.known(), in.at(), copies), in.at())));
            }
            case Core.Match m -> {
                Known out = walk(m.scrutinee(), k, at, copies);
                List<Entered> ways = new ArrayList<>();
                for (Core.Case c : m.cases()) {
                    // What the arm binds is a value of the case's type, reached only here, so it is
                    // a location this arm introduces and it carries what that type guarantees. What
                    // the scrutinee itself guarantees was read where the scrutinee stands, the part
                    // its cases share included, and is not read again under the case.
                    // The scrutinee travels with the arm: what a caller may assume of an answer is
                    // decided by which behavior answered and which case this arm opened, and the
                    // first of those is a question about what is being matched.
                    Entered in = engine.enteringArm(c, m.scrutinee(), out, at);
                    ways.add(new Entered(entering(c.body(), in.known(), in.at(), copies), in.at()));
                }
                yield carriedOnFrom(new Entered(out, at), ways);
            }
            case Core.PreservedCall call -> walkCall(call, k, at, copies);
            // A closure the reading stopped at, reached as a value like any other. What its body
            // answers is decided where the closure is applied, so nothing out here read it, and it
            // is a region of its own however it was arrived at.
            case Core.Block block -> {
                Core.forEachChild(block, b -> entering(b, k, at, copies));
                yield k;
            }
            default -> evaluating(e, k, at, copies);
        };
        if (engine.reachability().reachesNothing(evaluated)) {
            return evaluated;
        }
        // Between the values this was computed from and what it answers, which is the one point the
        // question can be asked at: the operands have answered and this has not, so nothing here
        // assumes the very answer whose existence is being asked about. What comes back is about
        // the transition and is given to the continuation alone — this evaluation was walked, and a
        // construction standing among the values it was waiting on was judged on the way.
        Known carried = carriedOn(evaluated, completion.of(e, evaluated, at));
        return engine.reachability().reachesNothing(carried) ? carried
                : engine.answeredHere(e, carried, at);
    }

    /**
     * {@code known} as a continuation of the evaluation {@code done} is about.
     *
     * <p>The one place a completion becomes a state, and the reason there is one: what shows that an
     * evaluation answers nothing differs — a primitive's arithmetic here, a construction the values
     * refuse there, and whatever comes to show it next — and what follows from it does not. The
     * proof is not read. What to tell an author about an evaluation no run leaves is a question
     * about diagnostics, and answering it here would tie a reporting policy to the mechanism.
     */
    private static Known carriedOn(Known known, Completion done) {
        return done instanceof Completion.CannotComplete ? known.reachingNothing() : known;
    }

    /**
     * What {@code e} evaluates, walked in the order it runs, each step handed what the one before it
     * left.
     *
     * <p>The order is {@link Evaluated}'s and not this walk's: a construction runs the field
     * declared first and not the one written first, and a second account of that here would be a
     * second thing to keep in step with the emitter. So is which steps run at all — a
     * short-circuiting operator's right operand runs on the runs its left did not answer for, and a
     * walk that decided that for itself would be a second reading of what {@code &&} means.
     *
     * <p>A step that runs only sometimes is a region, entered under what has to hold for it to run.
     * Which is the same treatment a branch gets and for the same reason: what it settles is true
     * only there, and an evaluation inside it that answers nothing stops nothing outside it.
     */
    private Known evaluating(Core e, Known k, Denotations at, ContextMultiplicity copies) {
        Known out = k;
        for (Evaluated.Step step : Evaluated.inOrder(e)) {
            switch (step) {
                case Evaluated.Step.Always(Core each) -> out = walk(each, out, at, copies);
                case Evaluated.Step.OnlyWhere(Core asked, boolean comesOut, Core each) -> {
                    // Two ways on, and the operator is the fork between them: the runs that
                    // evaluated this step, and the runs the left already answered for. A run leaves
                    // the operator down one of them, so what it leaves is what they leave.
                    Known taken = entering(each,
                            predicates.assumeCond(asked, out, at, comesOut).known(), at, copies);
                    Known skipped = predicates.assumeCond(asked, out, at, !comesOut).known();
                    out = carriedOnFrom(new Entered(out, at),
                            List.of(new Entered(taken, at), new Entered(skipped, at)));
                }
            }
        }
        return out;
    }

    /** Records what an opened split handed on, where a test in this package is reading them. */
    private static void carried(int binders, boolean handedOnWhatWasReadInside) {
        List<Carried> watching = CARRIED;
        if (watching != null) {
            watching.add(new Carried(binders, handedOnWhatWasReadInside));
        }
    }

    /**
     * Walks a call the representation kept standing, entering a combinator closure's parameters as
     * the locations the application introduces — the element at the container's element type, and
     * every other at what the closure was typed with — so a construction inside the closure is
     * analyzed rather than left opaque. A closure is where its parameters are values, which is here
     * and not where the block is written.
     *
     * <p><b>Every argument first, and the closure's body after all of them.</b> Evaluating a closure
     * position makes the function; the body runs inside the operation, which is entered once every
     * argument has answered. {@code List.map} takes the function before the container, so a body
     * read as the argument list was walked was read before the container was evaluated — under a
     * state missing what the container answered, and on runs the container's own evaluation stops
     * before the operation is ever entered. The first is the backward reading this walk was
     * straightened to end; the second is a construction judged after an abort, which is what all of
     * this is about. Both come of reading the body where the closure is written rather than where it
     * runs.
     */
    private Known walkCall(Core.PreservedCall call, Known k, Denotations at,
                           ContextMultiplicity copies) {
        Handed handed = Combinators.handedTo(call, at);
        // The arguments run in the order they are written, each over what the ones before it left.
        // A closure position evaluates nothing: it makes a function.
        Known out = k;
        for (Core arg : call.args()) {
            // The closure is asked by identity: a call may write one expression twice, and only the
            // argument the operation applies is the one an element arrives in.
            if (handed == null || arg != handed.closure()) {
                out = walk(arg, out, at, copies);
            }
        }
        if (handed == null || engine.reachability().reachesNothing(out)) {
            // Nothing leaves the arguments, so the operation is never entered and the closure is
            // never applied.
            return out;
        }
        Core container = handed.container();
        // Read as what the container holds, except where the closure takes it counted another way:
        // its body then reads another number than the container's element is.
        Type held = Terms.elementType(container.type());
        Type taken = handed.step().paramTypes()
                .get(handed.step().params().indexOf(handed.element()));
        Type elem = terms.countedAlike(taken, held) ? held : taken;
        // The container is read under what every argument answered, which is what holds where the
        // operation is entered.
        List<ElementRelation> relations = predicates.elementRelations(container, out, at);
        Core.Read element = Terms.read(handed.element(), elem, handed.step().pos());
        // an element of a container is not a location the body can otherwise name
        Entered in = enter(element, out, at);   // the element carries its type's invariant
        // What a fold hands its step beside the element is a value of the type it was seeded
        // with, built through that type's checked constructor like any other — so it carries
        // that type's invariant, and the accumulator is not the one binding that has to give
        // its newtype up to be reasoned about.
        in = enterOthers(handed, in);
        Known k2 = in.known();
        for (ElementRelation q : relations) {
            k2 = predicates.instantiate(q, element, k2, in.at());
        }
        // A region of its own, and what it leaves stays in it: the body runs once per element, on
        // no element where the container is empty, and what it settles is not what the call answers.
        entering(handed.step().body(), k2, in.at(), copies);
        return out;
    }

    /** {@code in} with the closure's parameters other than the element entered at the types the
     * closure was typed with. A closure typed as anything but a function hands its parameters
     * nothing this can name, and they stay out. */
    private Entered enterOthers(Handed handed, Entered in) {
        if (!(handed.step().type() instanceof Type.FnOf fn)) {
            return in;
        }
        List<Core.Binder> params = handed.step().params();
        Entered out = in;
        for (int i = 0; i < params.size() && i < fn.params().size(); i++) {
            if (params.get(i) == handed.element()) {
                continue;
            }
            // A call the representation kept standing was applied to a signature that accepted it,
            // so its closure is typed. Answering an untyped parameter with the element's type would
            // seed another type's invariant at a place this cannot read, so it is not answered.
            Type given = fn.params().get(i);
            if (given == null) {
                throw new IllegalStateException("a closure a preserved call applies has an untyped"
                        + " parameter, so what it is handed cannot be said");
            }
            Core.Read read = Terms.read(params.get(i), given, handed.step().pos());
            out = enter(read, out.known(), out.at());
            // The operation hands this parameter the place of the element it is handed beside it.
            if (params.get(i) == handed.position()) {
                out = new Entered(predicates.placeIn(read, handed.container(), out.known(), out.at()),
                        out.at());
            }
        }
        return out;
    }

    // --- the discharge check -------------------------------------------------------------------

    /**
     * What this check says about one construction. Every value a body makes is one of these, so
     * there is nothing to recognise here: a construction was settled where the tree was built, and
     * what it builds and what each of its fields is given came with it.
     *
     * <p>Answered as what a run past it comes to: nothing, where the value fails wherever it is
     * built and the construction is not an attempt, or where no way the conditions on the path come
     * apart in reaches it — which is no value built, and nothing is said of it.
     *
     * <p>Whether the conditions on the path leave a way at all is not asked here. It is kept where
     * they are taken in ({@link Predicates#assumeCond}), so a path they leave no way along reaches
     * nothing before any construction on it is walked, whatever that construction's invariant
     * comes to. What can still be found here is a way nothing enters under what was learned of the
     * values after the conditions were taken in, and only where the invariant is taken apart.
     */
    private Completion judge(Core.Construct made, Known k, Denotations at,
                             ContextMultiplicity copies) {
        TypeSymbol.AtModule type = engine.verdicts().productOf(made);
        if (type == null) {
            return Completion.MAY;
        }
        Judgment judged = engine.verdicts().of(made, type, k, at, copies);
        if (judged == null) {
            return new Completion.CannotComplete(new Completion.NoCompletionProof.NoWayIn(made));
        }
        report(made, type, made.pos(), false, judged);
        return refused(judged)
                ? new Completion.CannotComplete(
                        new Completion.NoCompletionProof.RefutedConstruction(made))
                : Completion.MAY;
    }

    /**
     * The same of an attempt's construction, which does not abort — a failing invariant is a
     * departure taken — and whose departures no run takes on this reading are recorded
     * ({@link DeparturesNoRunTakes}).
     */
    private Completion judgeAttempt(Core.IfConstructed attempt, Known k, Denotations at,
                                    ContextMultiplicity copies) {
        Core.Construct made = attempt.construct();
        TypeSymbol.AtModule type = engine.verdicts().productOf(made);
        if (type == null) {
            return Completion.MAY;
        }
        Judgment judged = engine.verdicts().of(made, type, k, at, copies);
        departures.merge(attempt.place().occurrence(),
                engine.verdicts().departuresUnder(attempt, type, judged, at),
                DeparturesNoRunTakes::together);
        if (judged == null) {
            return new Completion.CannotComplete(new Completion.NoCompletionProof.NoWayIn(made));
        }
        report(made, type, made.pos(), true, judged);
        return Completion.MAY;
    }

    /** Whether the value a construction builds is one its invariant rejects wherever it is built,
     * which is the construction aborting. Which verdicts those are is {@link Verdict#refuted}'s to
     * say and is not counted again here — a second spelling of one set is a second set a verdict
     * added later can land in differently. */
    private static boolean refused(Judgment judged) {
        return judged.verdict().refuted();
    }

    /**
     * How a construction came out. A construction is checked before it is reported so that one
     * written over a case split can be checked on each arm and answered once — which of the arms'
     * values it is is not decided here, so what holds of the construction is what holds of all.
     */
    enum Verdict {
        /** Every clause is discharged. */
        PROVED,
        /** A clause names something the check cannot read at this construction, and no clause is
         * unproven: nothing is owed here because nothing could be asked. Silent, as a discharge is,
         * and not the same thing — the run-time check is what stands for the clause, and an author
         * who reads the silence as a proof is reading something that was never attempted. */
        UNREPRESENTABLE,
        /** A clause is expressible and unproven: the construction may abort. */
        UNKNOWN,
        /** A clause the reading without the path's assumptions already refutes, so the invariant
         * fails wherever the construction is written. */
        REFUTED_ALONE,
        /** A clause the full reading refutes and that reading does not. Something known here beyond
         * the values themselves settled it; which of the things known here is not asked, so this
         * does not say a condition on the path was one of them. */
        REFUTED_NOT_ALONE;

        boolean refuted() {
            return this == REFUTED_ALONE || this == REFUTED_NOT_ALONE;
        }

        /** Whether the reading found nothing that may fail: every clause it could read is
         * discharged. Not the same question as whether anything is reported — what is reported is
         * settled at {@link #report}, and this is what the two readings of one construction are
         * combined by. */
        boolean holds() {
            return this == PROVED || this == UNREPRESENTABLE;
        }

        /**
         * What holds of a value that is one of two. It is discharged where both are, and it is proven
         * to fail only where both fail — a construction one branch satisfies does not definitely
         * violate, whichever branch is taken. Everything else is possible and unproven.
         *
         * <p>Where both fail and only one of them fails on the values alone, the two together are
         * said not to: what is claimed of the construction is what the weaker of the two readings
         * supports. The other direction is the clauses of one invariant, which are conjoined rather
         * than alternative and are combined at {@link ConstructionVerdicts#of} the other way round.
         *
         * <p>A branch nothing reaches finds nothing to combine: {@link #reading} answers it with no
         * findings at all, and a position only one branch found is read as discharged on the other.
         */
        static Verdict of(Verdict a, Verdict b) {
            if (a == b) {
                return a;
            }
            if (a.refuted() && b.refuted()) {
                return REFUTED_NOT_ALONE;
            }
            // Neither reading found anything that may fail, and they are not the same reading: one
            // discharged the invariant and the other could not read it. So neither does this, and
            // what it is not is the invariant proven of both.
            return a.holds() && b.holds() ? UNREPRESENTABLE : UNKNOWN;
        }
    }

    /**
     * The clauses one construction was judged against, in the order they were declared, with what
     * was proved about each.
     *
     * <p>A sequence and not a map, because the sequence is part of what this says: a report names
     * the clauses in it and labels their places in it, so two of these holding the same clauses in
     * different orders are two reports. A map keyed by the clause would say the same thing and
     * compare as though it did not — {@code Map.equals} is about entries — and this is held inside
     * an answer that is kept or discarded by what {@code equals} says. Written as a sequence, the
     * comparison that comes for free is the one that is right.
     *
     * <p>Each clause once. Which of the three a clause came out as is one answer, and a clause
     * reached twice — through two spreads, or read again under a rewrite — is one clause, joined
     * where it is recorded ({@link ConstructionVerdicts}). Two entries for one clause would be this check
     * disagreeing with itself about a clause it read, and there would be no answer to which of them
     * a report is about.
     *
     * <p>Copied on the way in, since what a walk was building is not what an answer holds: an answer
     * that went on being written into after it was answered with is one whose readers were told about
     * it before it was what it is.
     */
    record ClauseJudgments(List<Judged> inOrder) {

        static final ClauseJudgments NONE = new ClauseJudgments(List.of());

        ClauseJudgments {
            inOrder = List.copyOf(inOrder);
            Set<Clause.Id> once = new LinkedHashSet<>();
            for (Judged one : inOrder) {
                if (!once.add(one.clause().id())) {
                    throw new Clause.NotOneClause("clause " + one.clause().id()
                            + " was judged twice at one construction");
                }
            }
        }

        /** What a walk recorded, in the order it recorded it. */
        static ClauseJudgments of(SequencedMap<Clause.Id, Judged> recorded) {
            return new ClauseJudgments(List.copyOf(recorded.sequencedValues()));
        }

        /** What was proved about {@code clause} here, or null where this did not read it. */
        Judged at(Clause.Id clause) {
            for (Judged one : inOrder) {
                if (one.clause().id().equals(clause)) {
                    return one;
                }
            }
            return null;
        }

        boolean isEmpty() {
            return inOrder.isEmpty();
        }
    }

    /**
     * One clause and what was proved about it.
     *
     * <p>The pair rather than a clause on one of two lists, so that a clause cannot be on two of
     * them: which of the three a clause came out as is one answer, and the set of clauses this check
     * read is partitioned by it rather than covered by sets that have to be kept apart.
     */
    record Judged(Clause.Ref clause, ClauseStatus status) {

        static Judged merge(Judged a, Judged b) {
            return new Judged(Clause.Ref.merge(a.clause(), b.clause()),
                    ClauseStatus.of(a.status(), b.status()));
        }

        /** The same, where the other reading did not read this clause. */
        Judged whereTheOtherReadingSaysNothing() {
            return new Judged(clause, status.whereTheOtherReadingSaysNothing());
        }
    }

    /**
     * What the check found: the verdict on the invariant, and the names of the clauses on each side
     * of it.
     *
     * <p>The verdict alone is what used to come back, and it is the conjunction's answer: a reader
     * told that a construction may violate "its invariant" is told nothing they can act on where the
     * type declares five clauses and four of them are settled.
     *
     * <p>{@code found} holds every clause that was read and what was proved about each, whether or
     * not the author named it and whether or not this compile can point at where it was written.
     * What a diagnostic can do with one of them is asked of the clause: that a warning could not
     * name a clause never meant there was no clause, and it does not now mean there is nowhere to
     * send a reader either.
     *
     * <p>One map and not a set per side, so a clause is on exactly one of them. The sides are read
     * off it: {@link #settled()} is what the guards establish, {@link #refuted()} is what the value
     * fails, and {@link #unsettled()} is the two nothing known there establishes — which is the
     * question E2011 asks and E2010 does not.
     *
     * <p>In the order the clauses were declared, which {@link ClauseJudgments} holds and is part of
     * what this says.
     *
     * <p>{@code held} is a different question about the same clauses: which of them hold wherever
     * the value is built, every part of each read and established — a clause that folds to what it
     * is read with among them, though it owes nothing and so is not in {@code found}. A clause not
     * in it is one a run may fail, which is what an attempt's departure is taken on.
     */
    record Judgment(Verdict verdict, ClauseJudgments found, Set<Clause.Id> held) {

        Judgment {
            held = Collections.unmodifiableSet(new LinkedHashSet<>(held));
        }

        /**
         * What two readings of one construction found, together.
         *
         * <p>A clause is unsettled here if either reading left it so — what one branch established
         * is not established where the other did not — and refuted where either refuted it, a value
         * one branch rejects being a value rejected on a path that is reachable.
         *
         * <p>A clause only one of the readings read at all is a clause the other did not establish,
         * so it is kept where it stands and dropped where it was settled. What is kept for a clause
         * both readings found is the two joined rather than whichever arrived first: the readings
         * differ in what they could prove and not in what the declaration says, so the one fact that
         * may be in one and missing from the other is where the clause can be quoted from — and
         * taking the first would let the order the walk combines branches in decide whether a
         * warning points anywhere.
         */
        static Judgment of(Judgment a, Judgment b) {
            List<Judged> found = new ArrayList<>();
            for (Judged one : a.found().inOrder()) {
                Judged also = b.found().at(one.clause().id());
                if (also != null) {
                    found.add(Judged.merge(one, also));
                } else if (one.status().unsettled()) {
                    found.add(one.whereTheOtherReadingSaysNothing());
                }
            }
            for (Judged one : b.found().inOrder()) {
                if (a.found().at(one.clause().id()) == null && one.status().unsettled()) {
                    found.add(one.whereTheOtherReadingSaysNothing());
                }
            }
            // A clause holds of a value that is one of two where it holds of both.
            Set<Clause.Id> held = new LinkedHashSet<>(a.held());
            held.retainAll(b.held());
            return new Judgment(Verdict.of(a.verdict(), b.verdict()),
                    new ClauseJudgments(found), held);
        }

        /** The clauses nothing known there establishes — the ones this check could not settle and
         * the ones the value fails, which is what E2011 is about. */
        SequencedMap<Clause.Id, Clause.Ref> unsettled() {
            return where(ClauseStatus::unsettled);
        }

        /** The clauses the guards establish. */
        SequencedMap<Clause.Id, Clause.Ref> settled() {
            return where(status -> status == ClauseStatus.SETTLED);
        }

        /** The clauses the value being built fails wherever it is built, which is what E2010 is
         * about — and not every clause left standing beside them. */
        SequencedMap<Clause.Id, Clause.Ref> refuted() {
            return where(status -> status == ClauseStatus.REFUTED);
        }

        /**
         * The clauses a path read here fails, where no clause is failed on all of them.
         *
         * <p>What E2010 is about when the branches above a construction fail different clauses. The
         * invariant is refused whichever way the value comes, so the error stands; which clause it
         * is depends on the path, so none of them is one the value fails and the reader is sent to
         * each of them under what is true of it.
         */
        SequencedMap<Clause.Id, Clause.Ref> refutedSomewhere() {
            return where(status -> status == ClauseStatus.REFUTED_SOMEWHERE);
        }

        private SequencedMap<Clause.Id, Clause.Ref> where(Predicate<ClauseStatus> which) {
            SequencedMap<Clause.Id, Clause.Ref> side = new LinkedHashMap<>();
            for (Judged one : found.inOrder()) {
                if (which.test(one.status())) {
                    side.put(one.clause().id(), one.clause());
                }
            }
            return side;
        }

        /** Whether a diagnostic can name a clause nothing known there establishes. Not whether there
         * was one: a clause the author wrote no name on is in here and cannot be named. */
        boolean canNameUnsettled() {
            return canName(unsettled());
        }

        /** Whether a diagnostic can name a clause that was established there. Not whether there
         * was one, for the same reason. */
        boolean canNameSettled() {
            return canName(settled());
        }

        /** Whether a diagnostic can name a clause the value fails. */
        boolean canNameRefuted() {
            return canName(refuted());
        }

        private static boolean canName(SequencedMap<Clause.Id, Clause.Ref> side) {
            return side.values().stream().anyMatch(clause -> clause.name().isPresent());
        }

        /**
         * Where the clauses on a side are, in the order they were declared — every one of them,
         * whether or not this compile has a file to quote it from.
         *
         * <p>Asked of {@code written} rather than read off the clauses. A judgment says which
         * clauses it is about, and where each of them is written is the declaration's answer: taken
         * from the judgment, a report would point where the clause was when the judgment was made.
         */
        static Stream<DiagnosticPlace> pointsTo(
                SequencedMap<Clause.Id, Clause.Ref> side, ClauseLocations written) {
            return side.keySet().stream().map(written::of);
        }
    }

    /** Says what {@code verdict} found. A definite violation is an error and an unproven one a
     * warning; a discharged or non-expressible invariant says nothing. An {@code attempted}
     * construction raises no warning: what the warning reports is a possible abort, and an attempt
     * takes its else branch instead. */
    private void report(Core at, TypeSymbol.AtModule type, SourcePos pos, boolean attempted,
                        Judgment judgment) {
        Verdict verdict = judgment.verdict();
        verdicts.put(at, verdict);
        if (Core.withoutStanding(at) instanceof Core.Construct made) {
            proved.merge(ConstructionsShownToHold.Copy.of(made), verdict == Verdict.PROVED,
                    Boolean::logicalAnd);
        }
        List<Said> watching = WATCHING;
        if (watching != null && capturing == null) {
            watching.add(new Said(type.key().name(), pos, judgment));
        }
        if (capturing != null) {
            capturing.found().put(new Occurrence(asWritten(at)),
                    new Reported(type, pos, judgment, attempted));
            return;
        }
        switch (verdict) {
            // Said here and not handed on. A refusal is why this body has no meaning to emit, and it
            // travels as the exception that stops the check — there is no answer about this body for
            // a reader of findings to be reading, so there is nothing for a place to be looked up
            // later by.
            case REFUTED_ALONE, REFUTED_NOT_ALONE ->
                    errors.add(CompileException.of(new InvariantFinding(type, pos, judgment)
                            .reportedAs(clauses.written())));
            case UNKNOWN -> {
                if (!attempted) {
                    warnings.add(new InvariantFinding(type, pos, judgment));
                }
            }
            // Nothing was asked here, so nothing is said. Whether that is the right thing to say of a
            // construction the check could not read is a question about what E2011 reports, and this
            // answers it the way it has always been answered.
            case UNREPRESENTABLE -> { }
            case PROVED -> { }
        }
    }

    /** What a construction came out as where it is being read on a branch rather than said. */
    private record Reported(TypeSymbol.AtModule type, SourcePos pos, Judgment judgment, boolean attempted) {}

    /**
     * Which construction a reading found: the one in the body as it was written. A reading is that
     * body with a case split replaced, so the constructions along the way to the replacement are
     * rebuilt — those are the same construction given a different value, and they answer together.
     * One written inside the replacement is only in the reading that reached it, and one beside it
     * is the very node, unchanged.
     */
    private record Occurrence(Core of) {

        @Override
        public boolean equals(Object other) {
            return other instanceof Occurrence x && x.of == of;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(of);
        }
    }

    /** The node {@code e} was built from, however many rewrites ago. Asked of {@link Terms}, which
     * is where which-occurrence-is-this is answered: a construction and an evaluation are told apart
     * by the same rewrites, and two records of that would be two things to keep agreeing. */
    private Core asWritten(Core e) {
        return terms.asWritten(e);
    }

    /**
     * Where a walk is reading one arm, what it finds is collected here rather than said. A body
     * read on each arm of a case split reads every construction after it once per arm, and one
     * construction is one answer: it is the arms together that decide, the same as for a
     * construction the split is written inside.
     */
    private Capture capturing;

    /** What a reading has found so far. */
    private record Capture(Map<Occurrence, Reported> found) {

        static Capture empty() {
            return new Capture(new LinkedHashMap<>());
        }
    }

    /**
     * One reading of an expression: what it found, and what it left.
     *
     * <p>Two answers and not one. What was found is said once over all the readings, since one
     * construction read on each arm is one construction ({@link #say}); what was left is per
     * reading, since it is that arm's run that either carries on or does not. Answered together
     * because they come of one walk, and a reader that had only the first would have to decide from
     * an empty list of findings whether the arm found nothing or was never entered — which are
     * different things and neither is the other's evidence.
     */
    private record Read(Map<Occurrence, Reported> found, Known left) {}

    /** What reading {@code e} finds, and what it leaves. A branch nothing reaches finds nothing,
     * which is the walk's answer ({@link Known#reachesNothing}) and not a second one taken here:
     * this collects what the reading found and decides nothing about whether there was anything to
     * find. */
    private Read reading(Core e, Known k, Denotations at, ContextMultiplicity copies) {
        Capture outer = capturing;
        Capture mine = Capture.empty();
        capturing = mine;
        Known left;
        try {
            left = entering(e, k, at, copies);
        } finally {
            capturing = outer;
        }
        return new Read(mine.found(), left);
    }

    /**
     * A case split a value is handed, and the bindings in scope where it stands. A case split is a
     * node answering one of several arms where which one is decided by something a reading can
     * assume — an {@code if} by its condition, a {@code match} by which case the scrutinee is — and
     * which arms those are is settled where the split is read, so nothing reading a site asks which of the
     * forms it was handed.
     *
     * <p>The node and the scope go together: a node is found by searching down from the outside, and
     * what it means is settled by where it was found, so a search that answered with the node alone
     * would leave the reading to work the scope out again — which is what it got wrong.
     *
     * <p>Every binder the search descends through is carried, and not only the ones a construction
     * outside could have been read against. What stands in scope decides two things: what the
     * condition settles about the value being built, and what the condition's own subtree means —
     * a construction written inside a condition is a construction like any other, and reading it
     * where its binders are not entered is reading it as something nothing can be said of.
     */
    private record SplitSite(Core split, List<Binder> scope) {

        static SplitSite at(Core split) {
            return new SplitSite(split, List.of());
        }


        /** One binder the split stands inside, as the environment its body is read in. */
        private interface Binder {
            Entered entering(PathEngine engine, Known k, Denotations at);
        }

        /** The same site, read from outside {@code binder} — so {@code binder} is the outermost of
         * what it is inside. */
        SplitSite under(Binder binder) {
            List<Binder> outer = new ArrayList<>();
            outer.add(binder);
            outer.addAll(scope);
            return new SplitSite(split, List.copyOf(outer));
        }

        /** A {@code let}'s body, read with the name standing for what it was given. */
        static Binder of(Core.LetIn li) {
            return (engine, k, at) -> engine.bindLet(li, k, at);
        }

        /** An attempted construction's success branch, read with the binding carrying the invariant
         * the attempt established. */
        static Binder of(Core.IfConstructed ic) {
            return (engine, k, at) ->
                    engine.enteringBuilt(Choice.Decides.ofBuilt(ic), k, at);
        }
    }

    /** One arm of a case split: what stands there, and what choosing it settles. */
    private record Arm(Core body, Choosing under) {}

    /** What choosing an arm settles, as somewhere to enter rather than as facts already derived.
     * Deferred because how many arms there are is what decides whether any of them is entered, and
     * entering one of a {@code match}'s is not free. */
    @FunctionalInterface
    private interface Choosing {

        Entered entering(Known within, Denotations there);
    }

    /**
     * A case split taken apart: what it asks to decide which arm it answers, and the arms it answers
     * one of.
     *
     * <p>One enumeration of the forms, so that nothing reading a split asks which of them it was
     * handed and no two readers can come to disagree about what a form's arms are. Its width is the
     * number of arms, which is what a reading of the body costs to open it.
     */
    private record Split(Core asked, List<Arm> arms) {}

    /** What the readings of the arms of a split {@code width} arms wide are copied to, where the
     * body has already been copied {@code copies} times, or null where opening it would compound
     * past the limit.
     *
     * <p>{@link ContextMultiplicity#opening} decides it and this reports the decision, so what the
     * walk does and what a test in this package reads cannot come apart. */
    private static ContextMultiplicity opens(ContextMultiplicity copies, int width) {
        ContextMultiplicity opened = copies.opening(width);
        List<Opening> watching = OPENING;
        if (watching != null) {
            watching.add(new Opening(copies.factor(), width, opened != null));
        }
        return opened;
    }

    /**
     * What {@code split} asks and what its arms are.
     *
     * <p>Which values it answers one of, and what it asks to decide between them, are
     * {@link Choice}'s — this adds only what choosing each arm settles, which is the part needing an
     * environment. Read off the choice rather than off the node a second time: a reader taking the
     * arms out of the tree itself is a second answer to a question that has an owner, which is what
     * put an attempted construction outside every reading of it.
     *
     * <p>What a split asks is read where it stands, and read whatever it is: a construction written
     * in a condition or in a scrutinee is a construction like any other.
     */
    private Split splitOf(Core split) {
        Choice choice = Choice.of(split);
        if (choice == null) {
            throw new IllegalStateException("a site was opened at "
                    + split.getClass().getSimpleName() + ", which answers one value —"
                    + " isASplit and Choice.of were given a form one of them has not");
        }
        Core asked = null;
        List<Arm> arms = new ArrayList<>(choice.arms().size());
        for (Choice.Arm arm : choice.arms()) {
            Opened opened = opening(arm.decidedBy(), split);
            // The same node and not an equal one. Every arm of a split is decided by the one node
            // the choice was read off, so this is the node arriving as many times as there are arms;
            // a producer handing each arm its own has made something this reads by asking one thing
            // and there is no one thing to ask. Compared by identity because that is what is being
            // claimed, and because what stands in a scrutinee is a tree of any size.
            if (asked != null && asked != opened.asked()) {
                throw new IllegalStateException("the arms of a split at " + split.pos()
                        + " are decided by more than one node, and a split is read by asking one");
            }
            asked = opened.asked();
            arms.add(new Arm(arm.answers(), opened.choosing()));
        }
        return new Split(asked, arms);
    }

    /** What a split reads of one arm: the node deciding between the arms, and what choosing this one
     * settles.
     *
     * <p>Both out of one switch because both are this reader's projection of the same thing. What a
     * split asks is not a component of a choice — an operation defined by cases is decided by how its
     * arguments stand and by no node written down — so it is read here, from the way of deciding, by
     * the one reader that needs it. */
    private record Opened(Core asked, Choosing choosing) {}

    /**
     * What choosing the arm {@code decides} chose settles, as somewhere to enter.
     *
     * <p>The one reader here that has to grow when a kind of choice does, and the reason
     * {@link Choice.Decides} is a sum: a kind added without an arm here does not compile. Answering
     * by {@link Choice.Kind} instead let a kind be declared a split and reach no reader that opens
     * one — a decision recorded and then not carried out, which is a tripwire that reads as holding.
     *
     * <p>An attempt is not entered here. It is a choice this walk does not open as a split
     * ({@link #isASplit}) — it binds what it built, and the walk reads it where it stands with that
     * binding entered — so reaching this with one is the two disagreeing rather than a case to
     * handle.
     */
    private Opened opening(Choice.Decides decides, Core split) {
        return switch (decides) {
            case Choice.Decides.ACondition c -> new Opened(c.cond(), (within, there) -> new Entered(
                    predicates.assumeCond(c.cond(), within, there, c.holding()).known(), there));
            case Choice.Decides.ACase c -> new Opened(c.scrutinee(), (within, there) ->
                    engine.enteringArm(c.arm(), c.scrutinee(), within, there));
            case Choice.Decides.ItWasBuilt _ -> throw notOpened(split,
                    "an attempted construction", "it is read where it stands with what it built"
                            + " bound");
            case Choice.Decides.ItDeparted _ -> throw notOpened(split,
                    "an attempted construction", "it is read where it stands with what it built"
                            + " bound");
            case Choice.Decides.ByArgumentRelations _ -> throw notOpened(split,
                    "an operation the library defines by cases", "there is no node to ask — what"
                            + " decides it is how its arguments stand, and the value is bounded by"
                            + " what its cases answer");
        };
    }

    /** Where the node being opened is, asked of the node and not of the way of deciding. A way of
     * deciding an arm need carry no node at all, and a message that read one off it had a position
     * for some of them and nothing for the rest. */
    private static IllegalStateException notOpened(Core split, String what, String instead) {
        return new IllegalStateException(what + " at " + split.pos()
                + " was opened as a case split, which this walk does not do — " + instead);
    }

    /**
     * Whether {@code e} is a case split this walk opens where it stands in a value position.
     *
     * <p>Not the same question as whether it is a choice, and answered from that one so the two
     * cannot drift. Every choice is a value that is one of several ({@link Choice}); a split is a
     * choice this walk reads by putting each arm where the choice stood and reading the body again.
     * An attempt is a choice and is not one of these: it binds what it built, and the walk reads it
     * where it stands with that binding entered ({@link PathEngine#enteringBuilt}) rather than by
     * substituting its arms. An operation the library defines by cases is not one either, and for a
     * plainer reason: a split is read by asking the node that decides it, and how two arguments stand
     * is not a node anybody wrote. Where it stands inside a value the walk does not read it that way and
     * the value is bounded by its arms instead ({@link Derivation.Chosen}).
     *
     * <p>Written as a switch over {@link Choice.Kind} with no default, so a kind of choice added
     * later is one this stops at until someone says which of the two it is. That is not by itself
     * enough and was once all there was: a kind can be answered {@code true} here and still reach no
     * reader that opens one. What carries the decision out is that this is the one gate — {@link
     * #splitIn} finds a site by asking it, and {@link #splitOf} reads the arms off the same
     * {@link Choice} — and that {@link Terms#choosing} switches over {@link Choice.Decides}, which is
     * sealed, so a kind declared a split with nothing to enter it by does not compile.
     */
    private static boolean isASplit(Core e) {
        Choice choice = Choice.of(e);
        return choice != null && switch (choice.kind()) {
            case A_CONDITION, A_CASE -> true;
            case AN_ATTEMPT, THE_ARGUMENTS -> false;
        };
    }

    /**
     * The first binding standing inside a value {@code e} is handed, or {@code null} where it is
     * handed none. What those values are is the same account as {@link #splitValueIn}'s: a
     * binding the walk steps into next is one it enters itself.
     */
    private static Core.LetIn bindingInValueIn(Core e) {
        return switch (e) {
            case Core.If iff -> bindingIn(iff.cond());
            case Core.IfConstructed ic -> bindingIn(ic.construct());
            case Core.LetIn li -> bindingIn(li.value());
            case Core.Match m -> bindingIn(m.scrutinee());
            default -> bindingIn(e);
        };
    }

    /**
     * The first binding standing inside {@code e}, or {@code null} where none stands there.
     *
     * <p>Where it looks is where the value is computed on the way to {@code e}'s own value, and it
     * stops at every place that is not: a branch, an arm, a departure and a closure's body are each
     * read with something entered that is not entered here — the condition that chose the branch,
     * what the arm binds, what the attempt built, what the closure was applied to. A binding lifted
     * out of one of those would be read where none of that holds, which is a construction read
     * against fewer facts than the source wrote it under. Each of them is where the walk goes next,
     * and what stands inside them is found again there, under what holds there.
     */
    private static Core.LetIn bindingIn(Core e) {
        return switch (e) {
            case Core.Block _ -> null;
            case Core.LetIn li -> li;
            case Core.If iff -> bindingIn(iff.cond());
            case Core.IfConstructed ic -> bindingIn(ic.construct());
            case Core.Match m -> bindingIn(m.scrutinee());
            default -> {
                Core.LetIn[] found = new Core.LetIn[1];
                Core.forEachChild(e, child -> {
                    if (found[0] == null) {
                        found[0] = bindingIn(child);
                    }
                });
                yield found[0];
            }
        };
    }

    /**
     * The first case split {@code e} gives a value to, or {@code null} where it gives none. A split
     * in tail position — an {@code if}'s own branches, a {@code let}'s body, a case's body — is where
     * the walk goes next rather than a value it is handed, and a closure's body is read where the
     * closure is applied.
     */
    private static SplitSite splitValueIn(Core e) {
        return switch (e) {
            // Where the walk goes next is not a value it is handed: an `if`'s own branches, a `let`'s
            // body and a case's body are read after this, each with what is known there.
            case Core.If iff -> splitIn(iff.cond());
            case Core.IfConstructed ic -> splitIn(ic.construct());
            case Core.LetIn li -> splitIn(li.value());
            case Core.Match m -> splitIn(m.scrutinee());
            default -> splitIn(e);
        };
    }

    /** The first case split inside a value, with what it is inside. Everything under one is part of
     * it, including the body of a binding an expansion introduced — {@code let $0 = r in if $0.a > b
     * then ...} is a helper called on an argument, which is one value however many bindings writing
     * it took. Those bindings are what the split is read in the scope of; a binding is not in
     * scope for the value it is itself given, so a split found there is inside nothing. */
    private static SplitSite splitIn(Core e) {
        if (e instanceof Core.Block) {
            return null;   // read where the closure is applied
        }
        if (e instanceof Core.LetIn li) {
            SplitSite given = splitIn(li.value());
            if (given != null) {
                return given;
            }
            SplitSite inside = splitIn(li.body());
            return inside == null ? null
                    : inside.under(SplitSite.of(li));
        }
        if (e instanceof Core.Match m) {
            // What it asks is computed on the way to its own value, so a split found there is inside
            // nothing and is the one to open. The `match` itself is the next one: it answers one of
            // its arms, and its arms are read as arms rather than searched for a split to lift out
            // of one — which is what leaves an arm's binding standing for the value it opened.
            SplitSite asked = splitIn(m.scrutinee());
            if (asked != null) {
                return asked;
            }
        }
        if (e instanceof Core.IfConstructed ic) {
            SplitSite tried = splitIn(ic.construct());
            if (tried != null) {
                return tried;
            }
            SplitSite held = splitIn(ic.then());
            if (held != null) {
                return held.under(SplitSite.of(ic));
            }
            // A departure stands where the invariant did not hold and nothing was built, so it is
            // inside nothing the attempt would have guaranteed.
            for (Core.ElseArm arm : ic.els()) {
                SplitSite departed = splitIn(arm.body());
                if (departed != null) {
                    return departed;
                }
            }
            return null;
        }
        // Asked after the descents above and not instead of them: where a split stands inside what
        // this node computes on the way to its own value, that one is the one to open. Which nodes
        // reach here at all is the one question about it ({@link #isASplit}), so a kind of choice is
        // opened by this walk or is not, and never by one reader and not another.
        if (isASplit(e)) {
            return SplitSite.at(e);
        }
        SplitSite[] found = {null};
        Core.forEachChild(e, child -> {
            if (found[0] == null) {
                found[0] = splitIn(child);
            }
        });
        return found[0];
    }

    /**
     * {@code e} with every occurrence of {@code was} replaced by {@code becomes}. Occurrence is by
     * what it computes and not by where it is written: an author who writes one case split twice —
     * once to guard on and once to build from — wrote one value, and reading the two as two would
     * make the guard say nothing about what is built.
     */
    private Core without(Core e, Set<Core> was, Core becomes) {
        if (was.contains(e)) {
            return becomes;
        }
        if (e instanceof Core.Block) {
            return e;
        }
        Core made = Core.mapAll(e, child -> without(child, was, becomes), name -> name);
        if (made != e) {
            terms.rebuilt(made, e);
            // What an attempt tries to build is rebuilt through the construction slot, which does not
            // come back through here, so its rebuild is recorded here instead. Unrecorded, the two
            // readings key one construction under two occurrences, and the branch that refutes it is
            // said on its own rather than answered by the branch that proves it.
            if (made instanceof Core.IfConstructed x && e instanceof Core.IfConstructed from
                    && x.construct() != from.construct()) {
                terms.rebuilt(x.construct(), from.construct());
            }
        }
        return made;
    }

    /**
     * Every case split in {@code e} that computes what {@code value} computes, {@code value}
     * included. Asked once for all the readings, since which nodes those are does not depend on which
     * arm is being read.
     *
     * <p>Two environments, because a key means something only beside the environment it was read
     * in. {@code there} is where {@code value} stands and is what its key is read in; {@code at} is
     * where {@code e} stands, and each candidate is keyed where it stands inside {@code e}. A helper
     * called twice is two bindings of one argument, and read in the first one's environment the
     * second one's name denotes nothing.
     */
    private Set<Core> sameSplit(Core e, Denotations at, Core value, Denotations there) {
        Set<Core> alike = Collections.newSetFromMap(new IdentityHashMap<>());
        alike.add(value);
        Term key = terms.bodyKey(value, there);
        if (key != null) {
            collectAlike(e, key, at, alike);
        }
        return alike;
    }

    /**
     * The splits under {@code e} keyed as {@code key} is, {@code e} standing at {@code at}.
     *
     * <p>Every child is visited, and what a binder over one means is {@link Terms}' answer: a
     * {@code let}'s body is read {@link Terms#inside} it, and an arm of a {@code match} or of an
     * attempt under what {@link Terms#choosing} that arm binds. The forms that open a scope are the
     * ones named here.
     */
    private void collectAlike(Core e, Term key, Denotations at, Set<Core> alike) {
        if (e instanceof Core.Block) {
            return;
        }
        if (isASplit(e) && key.equals(terms.bodyKey(e, at))) {
            alike.add(e);
            return;
        }
        if (e instanceof Core.LetIn li) {
            collectAlike(li.value(), key, at, alike);
            collectAlike(li.body(), key, terms.inside(li, at), alike);
            return;
        }
        if (e instanceof Core.Match m) {
            collectAlike(m.scrutinee(), key, at, alike);
            collectArms(Choice.of(m), key, at, alike);
            return;
        }
        if (e instanceof Core.IfConstructed ic) {
            collectAlike(ic.construct(), key, at, alike);
            collectArms(Choice.of(ic), key, at, alike);
            return;
        }
        Core.forEachChild(e, child -> collectAlike(child, key, at, alike));
    }

    /**
     * The splits under the arms of {@code choice}, each read under what choosing that arm binds.
     *
     * <p>Only for a choice whose arms are the bodies of the node it was read off, which a
     * {@code match} and an attempt are. The forms that bind are named by {@link #collectAlike} and
     * not found by asking {@link Choice}: which value a node is one of is that type's question, and
     * where a binder's scope begins is not.
     */
    private void collectArms(Choice choice, Term key, Denotations at, Set<Core> alike) {
        for (Choice.Arm arm : choice.arms()) {
            collectAlike(arm.answers(), key, terms.choosing(arm.decidedBy(), at), alike);
        }
    }

    /**
     * Says of each construction the readings reached what all of them together decide. One that only
     * some readings reached is decided by those: the others did not discharge it because it was not
     * there to discharge.
     *
     * <p>As many readings as the split has arms, folded rather than taken two at a time. What that
     * rests on is {@link Judgment#of}, which is a join written so that the order branches are
     * combined in decides nothing — a clause both readings found is the two merged, and one only
     * one of them found is kept where it is unsettled. Folded over three arms or over two, the
     * answer is the same answer.
     */
    private void say(List<Map<Occurrence, Reported>> readings) {
        Set<Occurrence> at = new LinkedHashSet<>();
        readings.forEach(found -> at.addAll(found.keySet()));
        for (Occurrence one : at) {
            Reported said = null;
            Judgment judgment = null;
            for (Map<Occurrence, Reported> found : readings) {
                Reported reached = found.get(one);
                if (reached == null) {
                    continue;
                }
                said = said == null ? reached : said;
                judgment = judgment == null ? reached.judgment()
                        : Judgment.of(judgment, reached.judgment());
            }
            report(one.of(), said.type(), said.pos(), said.attempted(), judgment);
        }
    }

    // --- introducing a binding -----------------------------------------------------------------

    /** Where {@code site}'s case split stands: {@code k} and {@code at} with every binder it is
     * inside entered, outermost first. */
    private Entered scopeOf(SplitSite site, Known k, Denotations at) {
        Entered in = new Entered(k, at);
        for (SplitSite.Binder binder : site.scope()) {
            in = binder.entering(engine, in.known(), in.at());
        }
        return in;
    }

    private Entered bindLet(Core.LetIn li, Known k, Denotations at) {
        return engine.bindLet(li, k, at);
    }

    private Entered enter(Core.Read root, Known known, Denotations at) {
        return engine.enter(root, known, at);
    }
}
