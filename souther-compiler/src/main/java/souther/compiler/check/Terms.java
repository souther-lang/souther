package souther.compiler.check;

import souther.compiler.semantics.Accumulation;
import souther.compiler.semantics.AnswerAspect;
import net.unit8.notation199x.pattern.CodePoints;
import souther.compiler.partition.CaseMaps;
import souther.compiler.semantics.BuiltFrom;
import souther.compiler.semantics.SizeAgainstItsSource;
import souther.compiler.types.BindingOwner;
import souther.compiler.semantics.CaseMapping;
import souther.compiler.semantics.CodePointClass;
import souther.compiler.semantics.OperationLaw;
import souther.compiler.semantics.LawNumber;
import souther.compiler.semantics.LawProposition;
import souther.compiler.semantics.LawSubject;
import souther.compiler.semantics.NumericResult;
import souther.compiler.proof.Slot;
import souther.compiler.types.ApplicationDerivationCause;
import souther.compiler.types.ApplicationOrigin;
import souther.compiler.types.BinOp;
import souther.compiler.types.ReferenceDerivationCause;
import souther.compiler.types.ReferenceOrigin;
import souther.compiler.ast.Hir;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.numeric.NumberSpace;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.numeric.WholeForm;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.core.CompleteSignature;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.BindingId;
import souther.compiler.types.Refinement;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ReachName;
import souther.compiler.types.ValueName;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * What a value is to the invariant-discharge check: where it is, what it is called, and whether
 * anything can be said of it.
 *
 * <p>One question asked in one place. A guard states something of a value and a clause is read
 * against a value, and the two meet only by being named alike — so the naming is here rather than at
 * either end of it, and asking it of a name gives the same answer as asking it of the expression the
 * name was bound to. That is what makes naming an expression not change what is known of it.
 *
 * <p>Three answers, and they are not the same question. Where a value is, is a {@link Location} and
 * is what the seeding writes about. What a value is called, is a key: two expressions with one key
 * compute one value, which is the whole of what the fact set knows. What can be said of a value, is
 * whether a clause read against it could ever be discharged — a location always can, and so does a
 * number this grammar names, whatever computes it; a value of another kind only where a rule or a
 * guard reaches it — and it is what decides whether a construction is reported at all.
 *
 * <p>The middle question does not wait on the third. A value is called something because it can be
 * pointed at, and what is known of it is a separate matter that may well be nothing. Deciding the
 * one by the other is circular where it matters most: the first guard about a value would be read
 * under a naming that guard is what establishes.
 */
final class Terms {

    /**
     * The world a declaration read from here is read in: where its clauses come from, what the
     * reading may spend, and what has already been made of it.
     *
     * <p>Handed down rather than made. Two readings of one declaration under different policies
     * answer a position differently and nothing reading one knows which the compilation asked for;
     * a source composed here would be one nothing else can name, and a lender chosen here would be
     * chosen past whatever bound the reading this walk stands inside was made under. So the three
     * arrive together and are handed on together ({@link RuleReadingContext}).
     */
    private final RuleReadingContext ruleReading;

    private final Symbols symbols;

    /** The declarations' clauses as this reading reads them, expanded from the world's source. */
    private final Clauses clauses;

    /** What a value of each sum this reading was made against can be, for the readings below that
     *  ask which declarations are sums and what their cases are. */
    SumCases sums() {
        return ruleReading.source().sums();
    }

    /** Which form each declaration this reading was made against was written in. */
    DeclarationKinds kinds() {
        return ruleReading.source().kinds();
    }

    /** Which of the declarations this reading was made against wear one value, for the readings
     *  below that ask where reading a field goes. */
    DeclarationNewtypes newtypes() {
        return ruleReading.source().newtypes();
    }

    /** What each of them wears one of, for the readings below that go through the name. */
    NewtypeInners newtypeInners() {
        return ruleReading.source().inners();
    }

    /** Everything asked of the declarations this reading was made against, for the readings below
     *  that ask what orders a value. */
    DeclarationAccess declarations() {
        return ruleReading.source().declarations();
    }

    /**
     * What a clause states, read through this very reading.
     *
     * <p>Here and not built by each caller, so that there is one of it. {@link Predicates} holds
     * nothing but the reading it was given, so two of them would answer alike today — and the day
     * one of them remembers something, two of them are two readers.
     */
    private final Predicates predicates;

    /**
     * What a type guarantees of a value.
     *
     * <p>The one there is. A reader that built its own would be a second owner of an answer this
     * whole reading exists to have one of, and the day it remembers anything the two are two
     * readers — the argument {@link #predicates} is held here for, and the same one.
     */
    private final TypeGuarantees guarantees;

    /** Getting to the positions that reading is asked about, which is nobody's semantics. */
    private final GuaranteeWalk walk;

    private final Map<TypeSymbol, java.util.Optional<Type>> affineScalarBases = new HashMap<>();
    /** The order each atom this has named is counted on, which is where how its values are spaced
     * is read from. Kept here because this is where an atom's name is made: the key and the kind of
     * number behind it are decided in one step, and anywhere else would be a second place that has
     * to agree about which is which. */
    private final Map<FactSubject, Carrier> atomCarriers = new HashMap<>();

    /**
     * Every value each atom's own kind of number can take, for the atoms named at an expression.
     *
     * <p>Beside the spacing and for the reason the spacing is here: both are what an atom's type
     * says of it, and the type is known where the atom is named. What it is for is arithmetic: a
     * form is composed over numbers of any size, so what a recipe derives can be a number the value
     * never is — {@code Long.MIN_VALUE / -1} works out to one past the whole-number range, and the
     * operation that would have answered it aborts (spec §stdlib-int). Held against the atom rather
     * than in each recipe, so that a recipe added later is held to it without being asked.
     */
    private final Map<FactSubject, NumericDomain.Bounds> atomExtents = new HashMap<>();
    /**
     * The terms this reading has built, each held under the one instance standing for it.
     *
     * <p>What a term is made of is a graph and not a tree: a name read twice is one value read twice,
     * and {@code let (a, b) = t} reads {@code t} twice by itself. A term holds its parts rather than
     * a copy of them, and carries the hash they were hashed into, so a chain of them costs a link per
     * link. Sharing is what makes the comparison stop at the first line; it is not what makes two
     * terms equal ({@link Term}).
     */
    private final Term.Interner interned = new Term.Interner();

    /** How the walk that writes a container out reads names here ({@link ElementsReading}). */
    private final ElementsReading elements = new ElementsReading();

    /**
     * The values each atom read off how a container was built has had what it carries filed from,
     * each with the environment it was read in, told apart by identity ({@link #sizeAtomFor},
     * {@link #howManyAreInAtomFor}). Such an atom is named wherever a clause reads it, and what it
     * carries walks how the containers were built, naming the atoms of what they were built from
     * and filing theirs in turn; read off the same values it is the same answer every time, so it
     * is worked out once. A walk that worked it out again at every naming would walk each atom
     * below once for every way down to it, and two containers each built by adding are as many
     * ways as there are orders to take the two sides' additions in. Read off other values, it is
     * read again and held to be the answer the first gave ({@link #carrying}), which is what says
     * one atom is one value however it was reached.
     */
    private final Map<FactSubject, Set<ReadOff>> filedFrom = new HashMap<>();

    /**
     * What this reading knows about each atom it has named by knowing which value it is: how the
     * value was reached, and what it carries whatever reached it ({@link AtomKnowledge}).
     *
     * <p>One table and not one per kind of thing worth knowing. Held as a table of recipes beside a
     * table of walks, the two were enumerated by name wherever an atom was read, and what a reader
     * did not enumerate an atom silently did not have — which is how a size named inside a
     * reduction's step came out with nothing known of it whatever the step did with it (#988). It
     * also let one atom stand in both tables at once, which is two answers to what one value is, and
     * neither table could see it.
     *
     * <p>What is held is what was read at naming time, as numbers. Nothing in it is a tree to be
     * read again and nothing in it holds what the names around a call denoted — a walk whose parts
     * could not be read then is not recorded at all, rather than recorded as somewhere to go back
     * to.
     */
    private final Map<FactSubject, AtomKnowledge> knowledge = new HashMap<>();

    /** Where each atom a computation was recorded for stands among them, in the order they were
     *  recorded in. */
    private final Map<FactSubject, Integer> recordedAt = new HashMap<>();

    /**
     * Where {@code atom} stands among the atoms a computation was recorded for, in the order they
     * were recorded in. A recipe is recorded after the atoms it is over, so this is an order the
     * operands of a recipe come before it in, and one that does not depend on how any map hands its
     * keys over.
     *
     * @throws IllegalStateException where no computation was recorded for {@code atom}
     */
    int recordedAt(FactSubject atom) {
        Integer at = recordedAt.get(atom);
        if (at == null) {
            throw new IllegalStateException("no computation was recorded for `" + atom.rendered() + "`");
        }
        return at;
    }

    /** The runs of answers the forms read against this take into a reading, which are let go where
     *  something is recorded about an atom they were made from. */
    final DerivedNumericFacts.Plans derivationPlans = new DerivedNumericFacts.Plans();

    /** The subject each evaluation this could not name is, made once per occurrence: a node, on the
     * application of the function value it is written in ({@link MadeOnce}), so two nodes are two
     * evaluations however alike they are written, and one node is one on each application. */
    private final MadeOnce outsideEveryApplication = MadeOnce.outside();

    /** How many evaluations have been named. */
    private int evaluationsNamed;

    /** What each node a rewrite built stands for, so an occurrence keeps its identity through one. */
    private final IdentityHashMap<Core, Core> builtFrom = new IdentityHashMap<>();

    /**
     * What this knows about {@code atom}, which is never null: an atom nothing was recorded about is
     * one known to be reached no way and to carry nothing.
     *
     * <p>One lookup and three questions. What a reader wants of an atom is not one thing — which
     * atoms it reads, whether a recipe has to be put through a reading, what holds of it in every
     * reading — and answering them from one record is what keeps a reader from having to know how
     * many tables there are ({@link AtomKnowledge}).
     */
    AtomKnowledge knowledgeOf(FactSubject atom) {
        AtomKnowledge had = knowledge.get(atom);
        return had == null ? AtomKnowledge.nothing() : had;
    }

    /** Whether anything at all has been recorded about any atom, which is what says a reading has
     * nothing to derive rather than nothing to derive it from. */
    boolean knowsAnything() {
        return !knowledge.isEmpty();
    }

    /**
     * Records that {@code atom} was reached by {@code how}.
     *
     * <p>One value is reached one way. An atom recorded as reached two ways is the naming and the
     * reading disagreeing about which value the atom is, and every bound derived under that name is
     * about neither of them — which is as true of a walk recorded beside a piece of arithmetic as of
     * two pieces of arithmetic, and was checked only within each table until they were one.
     */
    void computedBy(FactSubject atom, AtomKnowledge.Computation how) {
        AtomKnowledge had = knowledgeOf(atom);
        if (!(had.computation() instanceof AtomKnowledge.Computation.None)
                && !sameComputation(had.computation(), how)) {
            throw new OneTermTwoDerivations("atom `" + atom.rendered() + "` was reached as "
                    + had.computation() + " and as " + how);
        }
        if (had.computation() instanceof AtomKnowledge.Computation.None) {
            recordedAt.put(atom, recordedAt.size());
        }
        knowledge.put(atom, had.computedBy(how));
        derivationPlans.knowledgeChanged(atom);
    }

    /**
     * Records that {@code atom} carries {@code facts} whatever reached it.
     *
     * <p>One answer whoever named it. What a value carries is a function of which value it is, so
     * two namings of one atom that came to different answers is one of them having read a rule the
     * other did not — and merging the two would make what an atom carries depend on how many readers
     * had got to it, with the reader that asked first answered from half of it.
     *
     * <p>Saying nothing is not one of the two answers. An expression may be named while the reading
     * cannot make out the operation behind it — a library operation applied bare reaches the naming
     * as an application and reaches {@link #asOperator} as nothing — and what comes back then is not
     * "this value carries nothing" but "this reader had nothing to read". Both writings are one
     * value and one atom, so the reading that did make out the operation answers for it, and nothing
     * about the order they were named in shows through: an absence never replaces an answer and
     * never disagrees with one. Two answers that are both answers still disagree, which is the case
     * this is here for.
     */
    void carrying(FactSubject atom, List<NumericConstraint> facts) {
        AtomKnowledge had = knowledgeOf(atom);
        if (facts.isEmpty()) {
            return;
        }
        if (!had.intrinsic().isEmpty() && !sameFacts(had.intrinsic(), facts)) {
            throw new OneTermTwoIntrinsicAnswers("atom `" + atom.rendered() + "` carries "
                    + had.intrinsic() + " and carries " + facts);
        }
        knowledge.put(atom, had.carrying(facts));
        derivationPlans.knowledgeChanged(atom);
    }

    /**
     * Every atom {@code form} reaches: the ones it names, and the ones a recipe filed against those
     * is read from, however deep.
     *
     * <p>Naming one is not the same as being about one. {@code acc * x.value} is a product the
     * fragment cannot carry, so the form is a single atom and the two it was computed from are under
     * the recipe filed against that atom — and a reader that took the form's own atoms for what the
     * expression is about would miss both of them. Answered here because both tables are here.
     *
     * <p>What is followed is what the recipe is <em>read from</em> and not what it is arithmetic
     * over. The two are the same for a product, whose operands are its arithmetic, and they come
     * apart the moment a recipe holds something that decides which of its parts answers rather than
     * being one of them. Which is which is the recipe's own answer ({@link Derivation#formsRead})
     * and not this walk's: a reader deciding it by which components happen to be forms would be
     * answering a semantic question by a naming convention, and this is the reader that would go
     * wrong quietly — a form it does not reach leaves the places under it unbounded and nothing else
     * says so ({@link StepInputFacts}).
     *
     * <p>Both kinds of edge, and a closure taken with a visited set. What an atom carries relates it
     * to other values as surely as a recipe reads from them — a size no greater than the size of
     * what it was built from is a statement about two atoms, and reaching one of them without the
     * other leaves the relation saying nothing. Repetition is where this stops and is not an error:
     * intrinsic relations carry no ordering, so an atom reachable from itself through them is two
     * true statements rather than a value built out of itself. That is the opposite of what
     * repetition means over computation edges alone, which is why the two walks are separate and
     * neither is written in terms of the other ({@link DerivedNumericFacts}).
     */
    Set<FactSubject> reached(LinearForm<FactSubject> form) {
        return reachedFrom(form.coefs().keySet());
    }

    /**
     * Every atom reading {@code from} reaches by what those values carry, and no further.
     *
     * <p>The narrower of the two reachings and a different question from {@link #reachedFrom}. What
     * is wanted where a recipe is put through a reading is the values a relation drags in —
     * {@code Decimal.toInt} carries that its answer is within one of what it rounded, and what it
     * rounded may be arithmetic nothing else names. The values under a recipe are not wanted there:
     * reading a recipe reads its operands itself, and asking for them again multiplies with every
     * arm a reading is copied into ({@link ContextMultiplicity}).
     */
    Set<FactSubject> carriedReachFrom(java.util.Collection<FactSubject> from) {
        Set<FactSubject> out = new java.util.LinkedHashSet<>();
        java.util.Deque<FactSubject> todo = new java.util.ArrayDeque<>(from);
        while (!todo.isEmpty()) {
            FactSubject atom = todo.poll();
            if (!out.add(atom)) {
                continue;
            }
            for (NumericConstraint fact : knowledgeOf(atom).intrinsic()) {
                todo.addAll(fact.atoms());
            }
        }
        return out;
    }

    /** Every atom reading {@code from} reaches, the ones named among them. */
    Set<FactSubject> reachedFrom(java.util.Collection<FactSubject> from) {
        Set<FactSubject> out = new java.util.LinkedHashSet<>();
        java.util.Deque<FactSubject> todo = new java.util.ArrayDeque<>(from);
        while (!todo.isEmpty()) {
            FactSubject atom = todo.poll();
            if (!out.add(atom)) {
                continue;
            }
            todo.addAll(knowledgeOf(atom).directlyReads(atom));
        }
        return out;
    }

    /**
     * What every value reachable from {@code from} carries, as relations.
     *
     * <p>The closure and not the atoms themselves. What a size carries relates it to the size of
     * what it was built from, and that one carries its own being at or above nought — so a reader
     * taking in only what the atoms it named carry would take in the relation and leave the value at
     * the other end of it unspoken for.
     */
    List<NumericConstraint> carriedBy(java.util.Collection<FactSubject> from) {
        List<NumericConstraint> out = new ArrayList<>();
        Set<FactSubject> reached = reachedFrom(from);
        for (FactSubject atom : reached) {
            out.addAll(knowledgeOf(atom).intrinsic());
        }
        out.addAll(relationsAmongCounts(reached));
        out.addAll(relationsAmongTotals(reached));
        return out;
    }

    /** What this reading may spend, which the compilation set and nothing here makes. */
    ReadingPolicy policy() {
        return ruleReading.policy();
    }

    /** The world the readings below this one are made in, which is the one this was handed. */
    RuleReadingContext ruleReading() {
        return ruleReading;
    }

    /** What a clause states, read through this reading. */
    Predicates predicates() {
        return predicates;
    }

    /** What a type guarantees of a value, read through this reading. */
    TypeGuarantees guarantees() {
        return guarantees;
    }

    /** The positions under a value, walked for a reader of this reading. */
    GuaranteeWalk walk() {
        return walk;
    }

    /**
     * A reading over {@code reading}'s tree, made in the world {@code ruleReading} is of.
     *
     * <p>The clauses are this reading's own and are made here rather than handed in. What they are
     * read from is the world's source, and a reader that was handed both could hand a pair that
     * disagree — clauses of one module and a world naming another — which is a reading of neither.
     * Made here there is one source and nothing to keep agreeing.
     *
     * <p>What they are for is what lets a recipe say what choosing an arm settles where the arm
     * binds a value: the answer is what that value's type guarantees, read through the one reading
     * of a declaration there is ({@link TypeGuarantees}).
     */
    Terms(Of reading, RuleReadingContext ruleReading) {
        this(reading, ruleReading, ValueTemplates.NONE);
    }

    /**
     * The same, over a tree that builds values it does not hold the bodies of.
     *
     * <p>What such a build is is what its template is, so this asks {@code templates} where a build
     * is entered or named, and nowhere else: a reader of this class meets the meaning of a value and
     * not the edge that stands for it.
     */
    Terms(Of reading, RuleReadingContext ruleReading, ValueTemplates templates) {
        this(reading, ruleReading, templates, ElementBindings.NONE, ReachabilityAnswers.NONE);
    }

    /**
     * The same, over a tree whose walks the expansions that wrote it said what of
     * ({@code elements}): a list such a walk built is written out from that, where the operation
     * that made it no longer stands. And asking whether a state reaches nothing of
     * {@code reachability}, which the engine this reads for owns.
     */
    Terms(Of reading, RuleReadingContext ruleReading, ValueTemplates templates,
          ElementBindings elements, ReachabilityAnswers reachability) {
        this(reading, ruleReading, templates, elements, reachability,
                AnswersForEveryArgument.NONE);
    }

    /**
     * The same, asking {@code closureAnswers} how many a closure answers at most for every
     * argument it can be handed.
     */
    Terms(Of reading, RuleReadingContext ruleReading, ValueTemplates templates,
          ElementBindings elements, ReachabilityAnswers reachability,
          AnswersForEveryArgument closureAnswers) {
        this.closureAnswers = Objects.requireNonNull(closureAnswers,
                "how many a closure answers was asked of someone, or of nobody");
        this.templates = templates;
        this.walksWrittenDown = Objects.requireNonNull(elements,
                "a tree's walks were said what of, or nothing was");
        this.reachability = Objects.requireNonNull(reachability,
                "whether a state reaches nothing is kept somewhere, or nowhere");
        this.ruleReading = ruleReading;
        this.symbols = ruleReading.source().symbols();
        this.reading = reading;
        this.clauses = new Clauses(ruleReading.source());
        this.predicates = new Predicates(this);
        this.guarantees = new TypeGuarantees(symbols, clauses, predicates);
        this.walk = new GuaranteeWalk(guarantees, newtypes());
    }

    /** Whether a state reaches nothing, for the readers walking with this one. */
    ReachabilityAnswers reachability() {
        return reachability;
    }

    /** The clauses this reading is over, for a reader beside it that asks what a declaration
     *  states. The same ones this reads, since a second set read from the same source is a second
     *  expansion of what one of them already holds. */
    Clauses clauses() {
        return clauses;
    }

    /**
     * Which tree a reading is over, which decides whether a shape with no term says anything about
     * this compiler.
     *
     * <p>The discharge reader is handed a tree where the language's own operations are still
     * operations, so a shape it has no term for is a shape nothing here has got round to. The tree
     * that runs has those operations expanded into the folds they are, and meeting one of those is
     * the representation rather than a gap — recorded as a gap it would say this compiler cannot
     * name {@code List.map} when what it cannot name is a fold nobody wrote.
     */
    enum Of {
        /** The tree the invariant-discharge analysis reads. */
        THE_DISCHARGE_TREE,
        /** The tree the backend emits, which every measure is taken over. */
        THE_TREE_THAT_RUNS
    }

    private final Of reading;

    /** What a value built in the tree this reads comes to. */
    private final ValueTemplates templates;

    /** What the expansions that wrote the tree this reads wrote down of its walks, which is what a
     *  list a walk built is written out from ({@link ElementBindings#assembledAt}). */
    private final ElementBindings walksWrittenDown;

    /** Whether a state reaches nothing, as the readers this lends itself to ask it. */
    private final ReachabilityAnswers reachability;

    /** How many a closure answers at most for every argument, as the engine this reads for
     *  works it out. */
    private final AnswersForEveryArgument closureAnswers;

    /** What each template is called, by the reading it was asked for: named once however many
     *  builds of it there are. */
    private final Map<Leaf, Map<Core, Naming>> namedTemplates = new HashMap<>();

    /** The environment a template is read in: what a value means does not turn on where it is
     *  built, so one environment answers for every build of it. */
    private final Denotations insideATemplate = Denotations.none();

    /** The environment a template is read in. */
    Denotations insideATemplate() {
        return insideATemplate;
    }

    /**
     * Where a test in this package reads the shapes this had no term for, and null everywhere else.
     *
     * <p>Beside {@link InvariantChecker#WATCHING} and for the same reason. A shape with no term is
     * silent, and silence is what a value nothing can be said of produces as well — so the difference
     * between this compiler being unfinished and a value being unnameable has nowhere else to be
     * read, and a difference nothing can read stops being true without anything failing.
     */
    static List<String> UNSUPPORTED;

    /** The operator {@code e} is, where it is a library call written as a function, or {@code e}
     * itself. Reading it as the operator is what puts it on the one path the operator already has,
     * rather than on a second path that would have to be kept saying the same thing.
     *
     * <p>What is read is the value evaluated, so a type the value stands as at its position is set
     * aside first: what the value is does not turn on it. */
    static Core asOperator(Core standing) {
        Core e = Core.withoutStanding(standing);
        ValueName operation = operationOf(e);
        List<Core> args = argsOf(e);
        if (operation == null || args.size() != 2) {
            return e;
        }
        BinOp op = DischargeRules.operator(operation);
        // Not a comparison any source wrote: a call read as the operator it stands for, over its
        // arguments as they were passed.
        return op == null ? e : new Core.Binary(op, args.get(0), args.get(1),
                Core.BinaryReading.AS_THEY_STAND, ConstructOccurrence.unwritten(), e.type(),
                e.pos());
    }

    /**
     * The library operation {@code e} calls, or null where it calls none.
     *
     * <p>Asked of the operation the call resolved to and not of the representation it is in. A body
     * that runs holds {@code Int.add} as a call to a library name and the tree a declaration's rules
     * are read in holds it standing, and the arithmetic is the same arithmetic — read in one
     * representation and not the other, a rule the check enforced was one the measure reported as
     * unread. {@link NumericMeasures} already asks about a size call this way.
     */
    static ValueName operationOf(Core e) {
        return switch (Core.withoutStanding(e)) {
            case Core.Call call when call.fn() instanceof Core.Reached reached
                    && reached.name() instanceof souther.compiler.types.ReachName.OfLibrary library ->
                    library.denotes();
            case Core.PreservedCall preserved -> preserved.operation();
            case null, default -> null;
        };
    }

    /** What {@code e} hands over, where it is a call, and nothing where it is not. */
    static List<Core> argsOf(Core e) {
        return switch (Core.withoutStanding(e)) {
            case Core.Call call -> call.args();
            case Core.PreservedCall preserved -> preserved.args();
            case null, default -> List.of();
        };
    }

    /**
     * The affine walk: literals and {@code +}/{@code -} compose; every other node is read as a leaf
     * ({@link #leafOf}, which decides whether it is an atom, a location, or opaque).
     *
     * <p>A node this has a rule for and cannot compose is read as a leaf as well. Reading the
     * structure of a value and naming the value are two questions: a variable product is outside the
     * fragment, and it is still one value, so what a guard states of it is still about the thing the
     * clause reads. Answering the first question with {@code null} and never asking the second is
     * what made {@code a * b} name nothing where it is written and something where it is bound —
     * which is a name changing what can be said of an expression.
     *
     * <p>The environment is what carries a binding, and what this walk is told about one is an
     * expression. It once answered a binder's reads with the form its value had — a second account
     * of what a name means, beside the one {@link Denotations} keeps, and weaker than it by exactly
     * the values the arithmetic cannot read. Inside a reduction's step, where nothing else enters a
     * binding, that weaker account was the only one there was and a helper taking a record ended the
     * read (ADR-0106). What is handed in now is {@link #readThrough}, which says which value a name
     * denotes and cannot say what its arithmetic comes to, so there is nowhere for such an account
     * to be written.
     */
    LinearForm<FactSubject> affineOf(Core raw, Denotations at) {
        return AffineForms.of(raw, at, affineReading, affineAnswers, affineFolds);
    }

    /** {@code raw} as arithmetic over the calls {@code taken} names, read as {@link #affineOf}
     *  reads arithmetic ({@link AffineForms#overTheCalls}). */
    LinearForm<AffineForms.ACall<Denotations>> overTheCalls(Core raw, Denotations at,
                                                            Predicate<Core> taken) {
        return AffineForms.of(raw, at, AffineForms.overTheCalls(affineReading, taken));
    }

    /**
     * What each name the affine reading followed came to, by the value it was given and the
     * environment it was read in.
     *
     * <p>Held for as long as this is, because the reading is this one's and the same question has
     * the same answer every time it is asked. It is asked again from inside itself — the facts an
     * operation states of what it was given and what a condition compares are read while a value
     * is being read — and a value named twice by the value before it, over a chain of them, is read
     * once for each question rather than once for each way down to it.
     */
    private final BindingWalk.Answers<AffineForms.Outcome<FactSubject, Denotations>> affineAnswers =
            new BindingWalk.Answers<>();

    /**
     * What each name the affine reading folded came to, by the environment it was read in — held
     * for as long as this is, for the same reason. A walk asks the form of each operator it passes,
     * and every one of them over a chain of names folds the names under it.
     */
    private final FoldedValue.Kept affineFolds = new FoldedValue.Kept();

    /**
     * What {@code stated}, read in {@code at}, states of the arguments of the operation one of its
     * sides is the sign of ({@link TheSignOfAnOrder#read}), read in this check's environment
     * ({@link #signSides}) — or null where it states nothing of them.
     *
     * <p>Held for as long as this is, for the reason {@link #affineAnswers} is. A clause is read
     * again wherever the check reads it — on every path that owes it, at every leaf a reading of
     * the clauses meets — and each time its comparison is the same nodes read in the same
     * environment, so the sign is read once for all of them. Asked by those nodes and that
     * environment as the objects they are, as a name's answer is ({@link BindingWalk}): the same
     * question asked of equal ones is worked out again and answers alike.
     *
     * <p>Worked out before it is held, and not inside the table: reading the sides reads names
     * and arithmetic through this, and nothing promises that none of that asks a sign again.
     */
    TheSignOfAnOrder.Read<Denotations> signOf(StatedComparison stated, Denotations at) {
        SignAsked asked = new SignAsked(stated, at);
        Optional<TheSignOfAnOrder.Read<Denotations>> held = signs.get(asked);
        if (held == null) {
            held = Optional.ofNullable(TheSignOfAnOrder.read(stated, at, signSides));
            signs.put(asked, held);
        }
        return held.orElse(null);
    }

    private final Map<SignAsked, Optional<TheSignOfAnOrder.Read<Denotations>>> signs =
            new HashMap<>();

    /** A comparison and the environment it is read in, the nodes and the environment by what
     *  object they are, and what it claims by what it claims. */
    private static final class SignAsked {
        private final StatedComparison stated;
        private final Denotations at;

        SignAsked(StatedComparison stated, Denotations at) {
            this.stated = stated;
            this.at = at;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof SignAsked asked && asked.stated.left() == stated.left()
                    && asked.stated.right() == stated.right()
                    && asked.stated.reading() == stated.reading()
                    && asked.stated.claim().equals(stated.claim()) && asked.at == at;
        }

        @Override
        public int hashCode() {
            return 31 * (31 * (31 * System.identityHashCode(stated.left())
                    + System.identityHashCode(stated.right())) + stated.claim().hashCode())
                    + System.identityHashCode(at);
        }
    }

    /**
     * What this check answers about its environment for a comparison of a sign: a name is what it
     * was given, as everywhere a value is read here ({@link #readThrough}), and the number against
     * it is read and not matched, so {@code compare(a, b) > zero} under {@code let zero = 0} is the
     * condition it looks like.
     *
     * <p>Where a name was given is where its value is read, which for this check is the environment
     * at the comparison: a binding tells itself from every other, so nothing bound later answers
     * for a name the arguments hold.
     */
    private final TheSignOfAnOrder.Sides<Denotations> signSides = new SignSides();

    /** {@link #signSides}. */
    private final class SignSides implements TheSignOfAnOrder.Sides<Denotations> {

        @Override
        public ValueStanding.ReadThrough<Denotations> standing(Core e, Denotations at) {
            Core value = e;
            Denotations in = at;
            while (Core.withoutStanding(value) instanceof Core.Read name
                    && readThrough(name, in)
                            instanceof ValueStanding.ReadThrough<Denotations> through) {
                value = through.value();
                in = through.at();
            }
            return new ValueStanding.ReadThrough<>(value, in);
        }

        @Override
        public ExactRatio constant(Core e, Denotations at) {
            LinearForm<FactSubject> read = affineOf(e, at);
            return read == null || !read.coefs().isEmpty() ? null : read.constant();
        }

        @Override
        public LinearForm<AffineForms.ACall<Denotations>> overTheCalls(
                Core e, Denotations at, Predicate<Core> taken) {
            return Terms.this.overTheCalls(e, at, taken);
        }

        @Override
        public DeclarationAccess declarations() {
            return Terms.this.declarations();
        }

        @Override
        public DeclarationNewtypes newtypes() {
            return Terms.this.newtypes();
        }
    }

    /**
     * The same, saying where the reading stopped where it did, and naming only the atoms
     * {@code names} accepts.
     *
     * <p>Beside the above and carrying what it discards. Which expression had no rule here is a
     * fact about that expression, and a caller handed nothing back had to reconstruct it from the
     * shape of what it asked about — which is a second account of this walk, written by whoever
     * needed one. The environment travels with the expression for the reason
     * {@link ValueStanding.ReadThrough} gives.
     *
     * <p>The narrowing is for a reader whose subjects are narrower than this one's. What may be named here is what
     * the discharge procedure can carry a fact about, which is every number it can identify; what a
     * measure may name is a coordinate of the value a clause is written about, which is fewer. A
     * reader that took this one's atoms and then found it had no coordinate for one of them was
     * holding a form it could not use and had thrown away the expression that made it — after which
     * what it said about the rule came from the shape of the whole side.
     *
     * <p>So the narrowing goes in rather than the failure coming out. An expression whose value this
     * reader cannot name is one the walk stops at, and a stop comes back with the expression and the
     * environment it was read in, like every other.
     */
    AffineForms.Outcome<FactSubject, Denotations> outcomeOf(Core raw, Denotations at,
            java.util.function.Predicate<FactSubject> names) {
        return AffineForms.outcome(raw, at, new AffineForms.Reading<FactSubject, Denotations>() {

            @Override
            public Symbols symbols() {
                return Terms.this.symbols;
            }

            @Override
            public DeclarationAccess declarations() {
                return Terms.this.declarations();
            }

            @Override
            public LinearForm<FactSubject> leafOf(Core e, Denotations where) {
                LinearForm<FactSubject> named = affineReading.leafOf(e, where);
                return named == null || named.coefs().keySet().stream().allMatch(names)
                        ? named : null;
            }

            @Override
            public Denotations inside(Core.LetIn li, Denotations where) {
                return affineReading.inside(li, where);
            }

            @Override
            public ValueStanding.ReadThrough<Denotations> readThrough(Core.Read read,
                                                                    Denotations where) {
                return affineReading.readThrough(read, where);
            }

            @Override
            public java.util.List<ValueStanding.ReadThrough<Denotations>> alternativesOf(
                    Core.Read read, Denotations where) {
                return affineReading.alternativesOf(read, where);
            }

            @Override
            public boolean readsThrough(Core.FieldAccess fa, Denotations where) {
                return affineReading.readsThrough(fa, where);
            }
        });
    }

    /**
     * What this reader answers about its own environment, which is the whole of what is its own
     * about the walk.
     *
     * <p>Which nodes compose is a fact about the language and is {@link AffineForms}'s; what a leaf
     * is called, what a name means inside a binding, and which value a name denotes are this
     * reader's. The measure that finds the line a rule draws reads the same tree through the same
     * walk with its own answers to these.
     */
    private final AffineForms.Reading<FactSubject, Denotations> affineReading =
            new AffineForms.Reading<>() {

                @Override
                public Symbols symbols() {
                    return Terms.this.symbols;
                }

                @Override
                public DeclarationAccess declarations() {
                    return Terms.this.declarations();
                }

                @Override
                public LinearForm<FactSubject> leafOf(Core e, Denotations at) {
                    return Terms.this.leafOf(e, at);
                }

                @Override
                public Denotations inside(Core.LetIn li, Denotations at) {
                    return Terms.this.inside(li, at);
                }

                @Override
                public ValueStanding.ReadThrough<Denotations> readThrough(Core.Read read,
                                                                        Denotations at) {
                    return Terms.this.readThrough(read, at);
                }

                @Override
                public Object standingOf(Core.Read read, Denotations at) {
                    Object stands = at.standingOf(read.binding());
                    return stands != null ? stands : at;
                }

                /**
                 * No name here stands for several values.
                 *
                 * <p>What this reads is a clause a declaration wrote, whose names are the fields of
                 * the declaration and the bindings a body gave values to. An operation that hands a
                 * closure the elements of a container is what puts several values under one name,
                 * and the elements a rule of a declaration is written over are not bound by one:
                 * such a clause is read once for the value in front of it.
                 */
                @Override
                public java.util.List<ValueStanding.ReadThrough<Denotations>> alternativesOf(
                        Core.Read read, Denotations at) {
                    return null;
                }

                @Override
                public boolean readsThrough(Core.FieldAccess fa, Denotations at) {
                    // A newtype's `.value` read off something that is not a place: what it wraps is
                    // what it is, which is the rule a location is keyed by ({@link #pathKey}) read of
                    // a computed value too. Without it `f(x).value` is one value where the same call
                    // given a name is the arithmetic its body wrote.
                    return !isAPlace(fa.target(), at)
                            && !Location.isStep(fa.target().type(), fa.field(), newtypes());
                }
            };

    /**
     * The environment {@code li}'s body is read in: {@code li}'s binder entered as what its
     * initializer denotes.
     *
     * <p>The one place a {@code let} is entered. Every reader that goes inside one comes through
     * here — the region walk on its way into a body ({@link PathEngine#bindLet}), and this class
     * reading the arithmetic a helper's expansion became — so what a name means is settled once and
     * no reader interprets a binder for itself. Two accounts of it is what #867 was: the arithmetic
     * reader's own account could not carry a binding holding a record, and inside a reduction's step
     * it was the only account there was.
     *
     * <p>The initializer is read in the environment outside the binding, and the binder is entered
     * as what that reading found. What is recorded about the name is recorded under that denotation
     * and not under the binding; recording it under the binding is what made a named subexpression a
     * term of its own, answering differently from the very expression it was given (#676).
     *
     * <p>Nothing here branches on what kind of value the initializer is. A number, a record, a sum,
     * a value written into the source: the binder denotes it, and which of those it is decides what
     * can be said about it later and not whether the binding may be entered at all.
     */
    Denotations inside(Core.LetIn li, Denotations at) {
        Map<Denotations, Denotations> under =
                entered.computeIfAbsent(li, _ -> new IdentityHashMap<>());
        Denotations had = under.get(at);
        if (had != null) {
            return had;
        }
        Denotations made = entering(li.binder().binding(), li.value(), at, at);
        if (made != at) {
            under.put(at, made);
        }
        return made;
    }

    /**
     * {@code at} with {@code binding} the name of {@code value}, which is read in {@code valueAt}:
     * what a {@code let} enters, where the two are one environment, and what an application of a
     * step enters for its parameter, where the value was written wherever the container or option
     * it came out of was.
     */
    private Denotations entering(BindingId binding, Core value, Denotations valueAt,
                                 Denotations at) {
        // What the binder is given: the value, or where it is a build of one, what that value is.
        // Asked once and handed to every question below, so the environment holds the body it
        // answered about and not the edge that stood for it. The type the binding is in force at
        // says nothing about which value it holds, so that is set aside.
        Core bare = Core.withoutStanding(value);
        Core built = templates.builtBy(bare);
        Core given = built != null ? built : bare;
        // Entering a binding a walk is already inside is not a second binding of it. A branch is
        // read from where its conditional stood, which is inside these, over a tree that still holds
        // them.
        ValueStanding.ReadThrough<Denotations> had = at.givenTo(binding);
        if (had != null && had.value() == given) {
            return at;
        }
        // The names a value's body holds are its own, so it is read where nothing outside it is in
        // force, and the same environment answers for every build of it. Every reading of the name
        // reads the value there, and not only the ones below.
        Denotations reading = built != null ? insideATemplate : valueAt;
        // What the name is about is what it was given is about. Where even the identity reading has
        // nothing to name — an expression answering nothing at all — the name is what there is, and
        // it is one value however many times it is read.
        FactSubject about = subjectOf(given, reading);
        return at.binding(binding, given, reading == at ? null : reading,
                about != null ? about : placeSubject(binding), locationOf(given, reading),
                bodyKey(given, reading), numericMeaningOf(given, reading));
    }

    /**
     * What each binding this has entered means, under each environment it was entered in.
     *
     * <p>One binding under one environment means one thing. Which value the name is about, where it
     * is, what the term grammar calls it and which arithmetic it is are all decided by the binder,
     * its initializer and what the names around it mean — so the second reader to enter it is
     * asking a question that already has an answer rather than asking for a second one.
     *
     * <p>Which is what keeps an initializer from being read once per reader of the binding. Naming
     * a {@code let} reads the initializer to name it and then enters the binding, and entering it
     * reads the initializer twice over — once for which value it is and once for what the term
     * grammar calls it. Where an initializer holds a binding of its own, each of those three
     * readings reaches the inner one and starts the three again, so a chain of bindings would be
     * read three times to the length of the chain.
     *
     * <p>Held by identity on both. Two environments equal to each other are two answers to one
     * question and either will do; what this holds is the one environment the three readings of a
     * binding are handed, which arrives as the object the walk above them stands in.
     */
    private final IdentityHashMap<Core.LetIn, Map<Denotations, Denotations>> entered =
            new IdentityHashMap<>();

    /**
     * What {@code e} folds to where every part of it is written out, or {@code null} where any part
     * of it is computed at run time and there is nothing to fold.
     *
     * <p>Folded against {@code symbols}, because which operations fold is a fact about the library
     * the expression was resolved against and not about the expression.
     *
     * <p>And read where it stands, which is what {@code at} is for. A helper call is expanded as a
     * binding over the helper's body, so a value an author wrote at the call is read through a name;
     * asked of the tree alone, {@code atLeast(value, 1)} states a rule about no value this can name
     * where {@code value >= 1} states one. The readings that ask this are the ones saying which
     * values a position holds and which strings a format admits, and both are about the values an
     * author wrote. A value the body builds is what it is defined as, as it is to the reading of an
     * input ({@link FoldedValue}).
     */
    Object folded(Core e, Denotations at) {
        return CoreConstantEval.against(symbols, at, templates).eval(e).orElse(null);
    }

    /**
     * What an operator over two forms comes to under the rule this arithmetic has for it: the form,
     * or why there is none.
     *
     * <p>The reasons are the rule's own and not the expression's. A reader that says why a reading
     * stopped asks this; one that only needs a form takes {@link #formOrNull}, where every reason
     * is no form.
     */
    sealed interface Operated<A> {

        /** The form the parts come to. */
        record Form<A>(LinearForm<A> form) implements Operated<A> {}

        /**
         * Arithmetic no form over the atoms says: a product of two unknowns, a quotient by one.
         *
         * @param over the atoms each of which, were it a constant, would make it a form: the one
         *             atom of a factor of a product that weighs one, and the one atom of a divisor
         *             that weighs one. An atom beside another in its factor is not among them,
         *             since a constant there leaves the other multiplied
         */
        record NotLinear<A>(NonAffineOperation operation, Set<A> over) implements Operated<A> {

            public NotLinear {
                over = Set.copyOf(over);
            }
        }

        /** A quotient by nought, which no run has a number for. */
        record NoNumberOnARun<A>() implements Operated<A> {}

        /** A number of the form, worked out exactly, that could not be held. */
        record NotHeld<A>(UnheldNumber why) implements Operated<A> {}

        /** The form, or null whatever the reason there is none. */
        default LinearForm<A> formOrNull() {
            return this instanceof Form<A>(LinearForm<A> form) ? form : null;
        }

        /** {@code answer} as the form it holds or the number it could not. */
        static <A> Operated<A> of(ExactAnswer<LinearForm<A>> answer) {
            return switch (answer) {
                case ExactAnswer.Held<LinearForm<A>>(LinearForm<A> form) -> new Form<>(form);
                case ExactAnswer.Unheld<LinearForm<A>>(UnheldNumber why) -> new NotHeld<>(why);
            };
        }
    }

    /** The product of two forms: a scalar multiply where one side is a bare constant. */
    static <A> Operated<A> product(LinearForm<A> a, LinearForm<A> b) {
        ExactAnswer<LinearForm<A>> scaled = a.productWith(b);
        if (scaled != null) {
            return Operated.of(scaled);
        }
        Set<A> over = new HashSet<>(theOneAtomOf(a));
        over.addAll(theOneAtomOf(b));
        return new Operated.NotLinear<>(NonAffineOperation.PRODUCT_OF_NON_CONSTANT_VALUES, over);
    }

    /** The atom {@code form} weighs, where it weighs one and no other; none otherwise. */
    private static <A> Set<A> theOneAtomOf(LinearForm<A> form) {
        return form.coefs().size() == 1 ? form.coefs().keySet() : Set.of();
    }

    /**
     * The quotient of two forms: the first with each of its numbers divided by a constant divisor.
     *
     * <p><b>Constant is what the divisor was read as and not how it was spelled.</b> A form with no
     * coefficients is a number whatever expression came to it, so {@code x / 2}, {@code x / (1 + 1)}
     * and {@code x / two} are one reading — which is what keeps naming a value from changing what is
     * made of the expression it was named out of. A divisor with an atom in it is a form no scalar
     * scales, and it is not arithmetic this composes.
     *
     * <p>Unlike a product, which is a scalar multiply from either side: {@code 1 / x} states an
     * inverse and is outside this fragment however plain it looks.
     *
     * <p>A divisor of nought divides nothing, and the operation it was written in aborts wherever it
     * is reached — so there is no value for a form to be about, and composing one would state an
     * arithmetic meaning for an expression that answers nothing.
     *
     * <p>Divided, and not multiplied by a reciprocal: the reciprocal of a divisor at the least
     * exponent has no exponent, while a form over that divisor can be one whose numbers are all
     * held.
     */
    static <A> Operated<A> quotient(LinearForm<A> a, LinearForm<A> b) {
        if (!b.coefs().isEmpty()) {
            return new Operated.NotLinear<>(NonAffineOperation.DIVISION_BY_NON_CONSTANT_VALUE,
                    theOneAtomOf(b));
        }
        if (b.constant().isZero()) {
            return new Operated.NoNumberOnARun<>();
        }
        return Operated.of(a.dividedBy(b.constant()));
    }

    /** The sum or the difference of two forms. */
    static <A> Operated<A> sum(LinearForm<A> a, LinearForm<A> b, boolean subtract) {
        return Operated.of(subtract ? a.minus(b) : a.plus(b));
    }

    /** A node the affine walk composes nothing out of, as a form: a numeric atom, what a name was
     * given, or {@code null}. */
    private LinearForm<FactSubject> leafOf(Core n, Denotations at) {
        Core written = writtenValue(n, at);
        if (written != null && written != n) {
            return affineOf(written, at);
        }
        // A list written out has as many elements as it is written with, whatever they are.
        BigDecimal counted = writtenSize(n, at);
        if (counted != null) {
            return LinearForm.constant(ExactRatio.of(counted));
        }
        FactSubject atom = atomOf(n, at);
        return atom == null ? null : LinearForm.atom(atom);
    }

    /**
     * What a name denotes, where the name and the expression it was given are one value (spec
     * §invariant-discharge-terms): whatever kind of value that is, so that a field or an element
     * taken off a record or tuple given a name is read off what was written, as the reading of an
     * input reads it. Reading the name as an atom of its own leaves a guard on it saying nothing
     * about the value it was built from.
     *
     * <p>A name given a location is not this — {@link #atomOf} answers that with the location, which
     * is what the seeding wrote about.
     *
     * <p>What is answered is the expression, and the environment it is read in. Reading it is
     * {@link AffineForms}'s: this once did the reading itself, and a caller that can answer with a
     * form is a caller that can keep an account of the arithmetic beside the one walk that has one.
     */
    ValueStanding.ReadThrough<Denotations> readThrough(Core.Read read, Denotations at) {
        if (at.locationOf(read.binding()) != null) {
            return null;
        }
        // Where the value is read is the environment's answer (Denotations#givenTo): the one at the
        // read for a binding entered as the walk goes, and where the value was written for one
        // handed in from somewhere the walk never entered.
        ValueStanding.ReadThrough<Denotations> given = at.givenTo(read.binding());
        return given == null || given.value() == read ? null : given;
    }

    /**
     * How many elements a size call over a container written out counts, or {@code null} where its
     * argument is not one ({@link ElementsWrittenOut#sizeOf}, which the reading of an input counts
     * by as well).
     *
     * <p>What the elements are is not asked. Whether a value is <em>written</em>
     * ({@link #isWritten}) is a question about the whole of it, down to every part, and it is the
     * right question where a construction is read as the value it builds — there a computed part is
     * a value the source does not hold. Counting reads the line the list is written on, and three
     * elements written there are three however each was arrived at. Asking the stronger question
     * left a list of parameters with a length nothing knew, and an invariant over it with no guard
     * an author could write: the length is not a value any condition could settle.
     */
    BigDecimal writtenSize(Core e, Denotations at) {
        Core container = DischargeRules.sizeArgOf(e);
        if (container == null) {
            return null;
        }
        OptionalLong counted = writtenCount(container, at);
        return counted.isPresent() ? BigDecimal.valueOf(counted.getAsLong()) : null;
    }

    /** How many elements {@code container}, followed through the names it was given, was written
     *  out with on every run ({@link ElementsWrittenOut#sizeOf}), or empty where it was not. What a
     *  size of it read as a number is, and what the atom a size of it is named by carries. */
    OptionalLong writtenCount(Core container, Denotations at) {
        Given written = given(container, at);
        return ElementsWrittenOut.sizeOf(
                new ElementsWrittenOut.Stood<>(written.value(), written.at()), elements);
    }

    /**
     * Every element {@code container}, read in {@code at} and followed through the names it was
     * given, holds on every run, each with where it is read and its place among what a walk of the
     * container writes out ({@link PlacedElement}) — or null where it is not written out, or one of
     * them is there on some runs and not others.
     */
    List<PlacedElement> elementsOnEveryRun(Core container, Denotations at) {
        Given written = given(container, at);
        return placedElements(written.value(), written.at());
    }

    /** Whether the walk handing {@code element} its elements is the one an operation applies its
     *  closure by to every element it was handed
     *  ({@link ElementBindings#walksWhatItsOperationHandsEachElementOf}). */
    boolean walksWhatItsOperationHandsEachElementOf(BindingId element) {
        return walksWrittenDown.walksWhatItsOperationHandsEachElementOf(element);
    }

    /** How a walk of the elements of a container ({@link ElementsWrittenOut}) reads names here. */
    ElementsWrittenOut.Reading<Denotations> elementsReading() {
        return elements;
    }

    /** An expression a value is written at, and the environment that expression is read in — which
     * travel together, since following a name into a binding is what makes them differ. */
    record Given(Core value, Denotations at) {}

    /**
     * Which arithmetic a value is, and the environment its operands are read in — which travel
     * together for the reason an expression and its environment do ({@link Given}): the operands
     * are expressions, and a meaning found through a name holds the ones that name was given, whose
     * own names mean something where they were written and not where the meaning is asked.
     */
    record Computed(NumericMeaning meaning, Denotations at) {

        Computed {
            Objects.requireNonNull(meaning, "some arithmetic");
            Objects.requireNonNull(at, "read somewhere");
        }

        /** {@code meaning} read in {@code at}, or null where there is no arithmetic to read. */
        static Computed in(NumericMeaning meaning, Denotations at) {
            return meaning == null ? null : new Computed(meaning, at);
        }
    }

    /**
     * The expression {@code e}'s value is written at, and where it is read.
     *
     * <p>A name is not a way of building a value, and neither is a binding. {@code xs} given
     * {@code List.map(f, ys)} is that call, and a helper the discharge tree expanded is
     * {@code let $0 = ys in List.map(f, $0)} and is that call too — so a reader asking what a value
     * is asks here, and what comes back is the expression that built it beside the environment its
     * names mean something in.
     *
     * <p>One peeler and not one per reader. Every reader of a value meets the same two ways of
     * re-naming one, and each that answered for itself answered for the shapes its author had met:
     * a container read through its name and not through a binding, a closure's answer read through
     * neither. What is left to the reader is what is genuinely about the value — the fields a
     * construction is built from, the arithmetic a number is — and never how it was written down.
     *
     * <p><b>This is what the environment holds and not what a reading is licensed to follow.</b>
     * Every name a binding gives a value to is peeled here, which is the question a reader asking
     * what was built wants answered. What one occurrence may be read as another is a narrower
     * answer with an owner of its own ({@link ValueStanding.Names#readThrough}), and the walk that
     * resolves an occurrence under it is held to that owner rather than to this one — so the two
     * are not made one, however alike the shapes they peel look.
     */
    Given given(Core e, Denotations at) {
        return switch (e) {
            // A value standing as a wider type is still that value, built the way it was built.
            case Core.Widen w -> given(w.value(), at);
            case Core.Read r -> {
                ValueStanding.ReadThrough<Denotations> given = at.givenTo(r.binding());
                yield given == null || given.value() == e ? new Given(e, at)
                        : given(given.value(), given.at());
            }
            case Core.LetIn li -> given(li.body(), inside(li, at));
            case null, default -> new Given(e, at);
        };
    }

    /**
     * That a list a walk grows holds no more than its step adds at each element, as many times as
     * there are elements walked: {@code size <= most * how many the walk goes over}.
     *
     * <p>Read off the walk and its step, and no operation's name reaches it: whatever builds a list
     * by adding to it at each element holds that much at most, and the most the step adds is what
     * its adds say they write out.
     */
    private List<NumericConstraint> noMoreThanTheStepAddsForEach(FactSubject atom, Core built,
                                                                 Denotations at) {
        if (!(Core.withoutStanding(built) instanceof Core.Call call)
                || call.fn() != Core.Emitted.BUILD_LIST) {
            return List.of();
        }
        Core.Block step = blockOf(call.args().get(0), at);
        FactSubject walked = sizeOfWhatItHolds(call.args().get(1), at);
        OptionalLong most = step == null ? OptionalLong.empty()
                : mostAdded(step.body(), step, at);
        LinearForm<FactSubject> over = most.isPresent() && walked != null
                ? LinearForm.atom(walked).times(ExactRatio.of(most.getAsLong())).orNull() : null;
        LinearForm<FactSubject> form = over == null ? null
                : LinearForm.atom(atom).minus(over).orNull();
        return form == null ? List.of() : List.of(new NumericConstraint(form, Rel.LE));
    }

    /** The most a step adds to the list its walk grows in one application, or empty where that is
     *  not written down: the most of the arms of a choice, and what each add writes out — or, where
     *  an add writes out no list, what {@code closure} answers for every argument. */
    private OptionalLong mostAdded(Core step, Core.Block closure, Denotations at) {
        return switch (Core.withoutStanding(step)) {
            case Core.Call add when add.fn() == Core.Emitted.GROW_LIST ->
                    mostHeldBy(add.args().get(1), closure, at);
            case Core.If choice -> larger(mostAdded(choice.then(), closure, at),
                    mostAdded(choice.els(), closure, at));
            case Core.IfConstructed choice -> {
                OptionalLong most = mostAdded(choice.then(), closure, at);
                for (Core.ElseArm arm : choice.els()) {
                    most = larger(most, mostAdded(arm.body(), closure, at));
                }
                yield most;
            }
            case Core.Match choice -> {
                OptionalLong most = OptionalLong.of(0);
                for (Core.Case arm : choice.cases()) {
                    most = larger(most, mostAdded(arm.body(), closure, at));
                }
                yield most;
            }
            case Core.LetIn bound -> grows(bound.value()) ? OptionalLong.empty()
                    : mostAdded(bound.body(), closure, at);
            case Core other -> grows(other) ? OptionalLong.empty() : OptionalLong.of(0);
        };
    }

    /** The bound of two alternatives, which holds of either: the larger, and none where either has
     *  none. Not for two proofs of one bound ({@link #least}). */
    private static OptionalLong larger(OptionalLong one, OptionalLong other) {
        return one.isPresent() && other.isPresent()
                ? OptionalLong.of(Math.max(one.getAsLong(), other.getAsLong()))
                : OptionalLong.empty();
    }

    /**
     * The bound two independent proofs of the same bound come to together: each holds, so the
     * smaller does, and the one that shows a bound where the other shows none is the bound.
     *
     * <p>The opposite of {@link #larger}, which joins alternatives and so needs both. A reader that
     * takes whichever proof answered first leaves the other's bound unused wherever it is the
     * smaller.
     */
    static OptionalLong least(OptionalLong one, OptionalLong other) {
        if (one.isEmpty()) {
            return other;
        }
        return other.isEmpty() ? one : OptionalLong.of(Math.min(one.getAsLong(), other.getAsLong()));
    }

    /**
     * The most elements the list {@code answer} holds, the least of what each reading of it shows:
     * the elements it is written out with ({@link ElementsWrittenOut}), what its term says of its
     * choices ({@link #mostWritten}), and what the type of the parameter of {@code closure} leaves
     * it for every argument ({@link AnswersForEveryArgument}).
     *
     * <p>The last is the dearest, and is asked only where the others leave more than one: what a
     * bound of one or none can still gain from it is to be none, which a walk over the list does
     * not ask.
     */
    private OptionalLong mostHeldBy(Core answer, Core.Block closure, Denotations at) {
        OptionalLong counted = mostWrittenCount(answer, at);
        if (counted.isPresent() && counted.getAsLong() <= 1) {
            return counted;
        }
        Term written = bodyKey(answer, at);
        OptionalLong most = least(counted,
                written == null ? OptionalLong.empty() : mostWritten(written));
        if (most.isPresent() && most.getAsLong() <= 1) {
            return most;
        }
        return least(most, closureAnswers.mostOf(answer, closure, at));
    }

    /** Whether {@code e} adds to the list a walk grows, outside any walk inside it. */
    private static boolean grows(Core e) {
        Core here = Core.withoutStanding(e);
        if (here instanceof Core.Block) {
            return false;
        }
        boolean[] adds = {here instanceof Core.Call c && c.fn() == Core.Emitted.GROW_LIST};
        Core.forEachChild(e, child -> adds[0] |= grows(child));
        return adds[0];
    }

    /** The most elements {@code container}, followed through the names it was given, was written
     *  out with on any run ({@link ElementsWrittenOut#mostOf}), or empty where it was not. */
    OptionalLong mostWrittenCount(Core container, Denotations at) {
        Given written = given(container, at);
        return ElementsWrittenOut.mostOf(
                new ElementsWrittenOut.Stood<>(written.value(), written.at()), elements);
    }

    /** Whether {@code term} is, or is built over, a value the grammar ran out at. A term is a graph,
     *  so each is asked once. */
    private static boolean namesAnEvaluation(Term term, Map<Term, Boolean> asked) {
        Boolean known = asked.get(term);
        if (known != null) {
            return known;
        }
        boolean names = term.shape() == Term.Shape.EVALUATION;
        for (Term part : term.parts()) {
            names |= namesAnEvaluation(part, asked);
        }
        asked.put(term, names);
        return names;
    }

    /**
     * The operation {@code value} is an application of, read through the operations that keep the
     * size of what they were built from to the one whose size it is ({@link #sizeSourceOf}, which
     * does the same of a term), and where its arguments are read.
     */
    private ExpandedApplication peeledApplicationOf(Core value, Denotations at) {
        Given reading = given(value, at);
        AnOperationApplied applied = AnOperationApplied.of(reading.value());
        if (applied == null) {
            return null;
        }
        BuiltFrom<DeclaredArgument> built =
                DefaultBoundOperationFacts.get().buildsItsResultFrom(applied.operation());
        Core source = built == null || built.size() != SizeAgainstItsSource.SAME ? null
                : applied.argument(built.from());
        return source == null ? new ExpandedApplication(applied, reading.at())
                : peeledApplicationOf(source, reading.at());
    }

    /** The term a size is really the size of: an operation that keeps the size of what it was built
     *  from is peeled away ({@link DischargeRules#sizeSource}, which does the same of an expression
     *  and stops at a name). */
    private static Term sizeSourceOf(Term container) {
        ValueName operation = container.calledOperation();
        BuiltFrom<DeclaredArgument> built = operation == null ? null
                : DefaultBoundOperationFacts.get().buildsItsResultFrom(operation);
        if (built != null && built.size() == SizeAgainstItsSource.SAME) {
            int at = CallArguments.positionOf(built.from(), operation);
            if (at >= 0 && at < container.parts().size()) {
                return sizeSourceOf(container.parts().get(at));
            }
        }
        return container;
    }

    /** An operation applied to the arguments an expansion of it was handed, and where they are
     *  read. */
    record ExpandedApplication(AnOperationApplied applied, Denotations at) {}

    /**
     * The operation {@code e} is the expansion of, applied to what the expansion was handed — or
     * null where {@code e} is not the result of an expansion of one.
     *
     * <p>An expansion binds each argument the call was handed, in the order the callee declares
     * them, to a binding that belongs to the expansion ({@link BindingOwner.Expansion}), and the
     * body of the callee follows. What the body does with them is the callee's own definition,
     * and what its declaration states of the answer is stated of the arguments, which are read
     * where the call was written: the bindings are not in scope where the answer is used, and the
     * arguments are what they stand for.
     *
     * <p>Only the arguments the expansion binds, from the first on and without a gap, are the ones
     * recovered: an argument it does not bind is not read off the body, so the application may hold
     * fewer arguments than the declaration has, and a reader takes an argument it finds absent
     * ({@link AnOperationApplied#argument}) as one it knows nothing of.
     */
    ExpandedApplication expandedApplicationOf(Core e, Denotations at) {
        return switch (e) {
            case Core.Widen w -> expandedApplicationOf(w.value(), at);
            case Core.Read r -> {
                ValueStanding.ReadThrough<Denotations> given = at.givenTo(r.binding());
                yield given == null || given.value() == e ? null
                        : expandedApplicationOf(given.value(), given.at());
            }
            // An expansion of a helper, or of an operation that says nothing of how many it holds,
            // is what its body answers: read through its bindings, as the value is.
            case Core.LetIn li when li.binder().binding().owner()
                    instanceof BindingOwner.Expansion expansion
                    && !(DefaultBoundOperationFacts.get().settled(expansion.expanded(),
                            OperationLaw.Observed.SIZE)
                            instanceof BoundOperationFacts.Settled.ByALaw) ->
                    expandedApplicationOf(li.body(), inside(li, at));
            case Core.LetIn li when li.binder().binding().owner()
                    instanceof BindingOwner.Expansion expansion -> {
                Map<Integer, Core> handed = new TreeMap<>();
                Core rest = li;
                while (Core.withoutStanding(rest) instanceof Core.LetIn each
                        && each.binder().binding().owner().equals(expansion)) {
                    handed.put(each.binder().binding().ordinal(), each.value());
                    rest = each.body();
                }
                // The bindings of the owner run on into the ones the callee's body makes, numbered
                // after the parameters; the arguments are the ones from the first, without a gap,
                // and a law names a parameter by its place among them.
                List<Core> args = new ArrayList<>();
                for (Core one = handed.get(0); one != null; one = handed.get(args.size())) {
                    args.add(one);
                }
                if (args.isEmpty()) {
                    yield null;
                }
                yield new ExpandedApplication(
                        new AnOperationApplied(expansion.expanded(), args), at);
            }
            case null, default -> null;
        };
    }

    static <A> LinearForm<A> negate(LinearForm<A> f) {
        return f == null ? null : f.negate();
    }

    /**
     * The sum or the difference of two forms, or null where either is no form or a number of the
     * result has no representation.
     *
     * <p>Null is the one word this boundary has, and it is enough for what stands on it: a fact
     * about a comparison is stated from a form, and a comparison with no form states none. The
     * reading of a comparison that has to tell the two apart, because it answers a reader with which
     * one it was, asks {@link #sum} itself.
     */
    static <A> LinearForm<A> add(LinearForm<A> a, LinearForm<A> b, boolean subtract) {
        return a == null || b == null ? null : sum(a, b, subtract).formOrNull();
    }

    /**
     * The canonical atom key of a numeric value: a location ({@code x}, {@code p.a}, a newtype's
     * value), a size call over a nameable container, or anything else {@link #termKey} names — and
     * {@code null} where the value is not a number the domain carries, or where the term grammar
     * names it nothing. A call the representation did not keep standing is the second of those: what
     * a behavior answered is outside that grammar, so it is no more an atom than it was.
     *
     * <p>An atom exists because a value can be pointed at, not because anything is known of it. Two
     * writings of one value are one atom and so one unknown, which is the whole of what an atom
     * asserts; what is known of it is what a guard states and nothing else. Requiring something to
     * have been said before a value could be an atom made the first guard about a value the one that
     * could not be read, since it was read to decide whether that value had a name at all.
     */
    FactSubject atomOf(Core e, Denotations at) {
        FactSubject size = sizeAtomOf(e, at);
        if (size != null) {
            return size;
        }
        // Read where it is going to be an answer, and not before: what a value is called is a walk
        // of the whole expression, and a value of a type the domain carries nothing of takes no atom
        // however it was written.
        return carriesANumber(e, at) ? atomOfIdentity(subjectOf(e, at), e.type(), e, at) : null;
    }

    /**
     * The atom of the number {@code e} answers, where it answers it as the case carrying
     * {@code carried} rather than as its own value.
     *
     * <p>Same identity, different type. An operation answering {@code Int | DivisionByZero} carries
     * no number itself, so {@link #atomOf} names none for it — the number is what one of its cases
     * holds, and the arm that opens that case names it. Which is right, and it leaves a caller
     * standing at the call with no way to ask about the number the call would answer: the arm is
     * further on than the question is.
     *
     * <p>So the atom is asked for here at the type the case carries. It is the atom the arm names
     * and not one beside it — an arm's binding is an alias for what the operation answered, so both
     * are the operation's own identity held to that type's spacing, and whichever asks first is
     * where it is recorded.
     */
    FactSubject atomOfTheCaseCarrying(Core e, Type carried, Denotations at) {
        return carriesANumber(carried) ? atomOfIdentity(subjectOf(e, at), carried, e, at) : null;
    }

    /**
     * What a position is called, and the atom it is where the numeric domain carries one.
     *
     * <p>Both from one reading. Where a value is a number the domain carries, its atom <em>is</em>
     * its subject — the same identity, recorded with how that type's values are spaced. Asked
     * separately the expression is read once for each, and a caller asking it of every level of a
     * field chain pays more than the chain is long (#826).
     *
     * <p>Not every position is both. A size takes an atom the symbolic reader builds over the
     * container it counts, which is not what the position is called; and a position of a type the
     * domain carries nothing of — an enumeration, a string — is called something and is no number.
     */
    Position positionOf(Core e, Denotations at) {
        FactSubject size = sizeAtomOf(e, at);
        FactSubject key = subjectOf(e, at);
        if (size != null) {
            return new Position(key, size);
        }
        return new Position(key,
                carriesANumber(e, at) ? atomOfIdentity(key, e.type(), e, at) : null);
    }

    /** What a position is called, and the atom it is — either may be absent. */
    record Position(FactSubject key, FactSubject atom) {}

    /**
     * Whether the numeric domain carries values of what {@code e} answers at all. A number the term
     * grammar cannot read is still a number, which is why an atom asks this of the type and not of
     * whether the expression has a symbolic key.
     *
     * <p><b>Asked of the carrier, which is the one authority for what counts.</b> A date is counted
     * in days and a time of day in seconds, and a rule relating two of them states a distance as
     * readily as a rule over two whole numbers does. Which of the two scalars a type reaches is a
     * narrower question and answers about fewer carriers than the arithmetic here can hold.
     *
     * <p>A string is a carrier and counts nothing: its values are ordered and stand no measurable
     * distance apart, which is a difference the carrier already answers.
     *
     * <p>A value standing as another type is called what it is called where it was made, and is one
     * number: the one it is counted as there. Two enumerations of the same cases count them in two
     * orders, so where one stands as the other, under a name given it or not, the position is no
     * number of this value.
     */
    private boolean carriesANumber(Core e, Denotations at) {
        Carrier carrier = Carrier.ofValue(e.type(), declarations());
        return carrier != null && carrier.counts() && (!(carrier instanceof Carrier.Ordinal)
                || Carrier.countedAlike(e.type(), given(e, at).value().type(), declarations()));
    }

    /** Whether a value of {@code came} standing as one of {@code type} is the one number at both
     *  ({@link Carrier#countedAlike}), and so is each value it holds. */
    boolean countedAlike(Type type, Type came) {
        return Carrier.countedAlike(type, came, declarations())
                && (!Type.ofOneShape(type, came) || Type.everyPaired(type, came, this::countedAlike));
    }

    /** The same, of a type a caller already holds. */
    private boolean carriesANumber(Type t) {
        Carrier carrier = Carrier.ofValue(t, declarations());
        return carrier != null && carrier.counts();
    }

    /** {@code identity} as the atom of a value of {@code type} computed at {@code e}: held to how
     * that type's values are spaced, and recorded against the arithmetic it was built by. The type
     * is a parameter because it is not always {@code e}'s own — an operation answering a union
     * computes a number one of its cases carries.
     *
     * <p>None where the value is already named as counted by another enumeration. What a value is
     * called does not say which enumeration it is read as: an element of one list is one value
     * whether the list stands as a list of one or of the other. It is a number of each, and the name
     * is of the first. */
    private FactSubject atomOfIdentity(FactSubject identity, Type type, Core e, Denotations at) {
        if (countedByAnother(identity, carrierOf(type))) {
            return null;
        }
        FactSubject atom = named(identity, carrierOf(type));
        if (atom != null) {
            // Of the type itself, which is what the carrier is asked of. An atom named with nothing
            // said about where its counts run starts every rule about it from a range that admits
            // what the order does not hold.
            atomExtents.putIfAbsent(atom, extentOf(type));
            // What the value carries is filed where the value is named, so that a reader holding the
            // atom and no tree has it. Asked of the operation the value came from, whichever surface
            // it was written on — the same normalisation the recipe is read through.
            IntrinsicNumericFacts.Carried carried =
                    asOperator(e) instanceof Core.PreservedCall call
                            ? IntrinsicNumericFacts.ofCall(call, atom, at, this) : null;
            recording(atom, e, type, at, carried == null ? List.of() : carried.where());
            if (carried != null) {
                carrying(atom, carried.always());
            }
            ValueName operation = identity.identity().calledOperation();
            if (operation != null && DefaultBoundOperationFacts.get()
                    .divisorOfAFloorRemainder(operation).isPresent()) {
                remaindersAsWritten.putIfAbsent(atom, new ValueStanding.ReadThrough<>(e, at));
            }
        }
        return atom;
    }

    /** The expression each atom standing for a floor remainder was named at, with the environment
     *  it is read in. Kept here because nothing past the naming holds either. */
    private final Map<FactSubject, ValueStanding.ReadThrough<Denotations>> remaindersAsWritten =
            new HashMap<>();

    /**
     * The floor remainder {@code atom} stands for, its dividend read as a form over whole numbers —
     * or null where it stands for none this named, its dividend is no such form, or its divisor is
     * no whole number other than nought the same on every run.
     */
    RemainderOfAForm<FactSubject> remainderOf(FactSubject atom) {
        ValueStanding.ReadThrough<Denotations> written = remaindersAsWritten.get(atom);
        if (written == null) {
            return null;
        }
        ValueStanding.ReadThrough<Denotations> side =
                signSides.standing(written.value(), written.at());
        ValueName operation = operationOf(side.value());
        List<Core> args = argsOf(side.value());
        OptionalInt divides = operation == null ? OptionalInt.empty()
                : DefaultBoundOperationFacts.get().divisorOfAFloorRemainder(operation);
        if (divides.isEmpty() || args.size() != 2) {
            return null;
        }
        int divisorAt = divides.getAsInt();
        LinearForm<FactSubject> by = affineOf(args.get(divisorAt), side.at());
        BigInteger divisor = (by == null || !by.coefs().isEmpty()) ? null
                : by.constant().wholeOrNull();
        LinearForm<FactSubject> over = affineOf(args.get(1 - divisorAt), side.at());
        WholeForm<FactSubject> dividend = over == null ? null : over.overWholeNumbers();
        return (divisor == null || divisor.signum() == 0 || dividend == null) ? null
                : new RemainderOfAForm<>(operation, divisorAt, dividend, divisor);
    }

    /**
     * Every value {@code atom} can be, or null where nothing said.
     *
     * <p>What the kind of number holds and not what a declaration narrows it to. A value of a
     * newtype has satisfied that newtype's invariant, and a construction being checked is the
     * question of whether it does — so reading the declared range here would answer the question
     * with itself. What is read is the carrier under it, which is the machine's range and is true of
     * every value that exists at all.
     */
    NumericDomain.Bounds extentOf(FactSubject atom) {
        return atomExtents.get(atom);
    }

    /** A walk or an accumulation is the one recipe its atom has, so a guarantee beside it is a
     * naming that disagrees with itself. */
    private static void refusingGuarantees(FactSubject atom,
                                           List<ConditionalConstraint> guarantees) {
        if (!guarantees.isEmpty()) {
            throw new IllegalStateException("atom `" + atom.rendered() + "` is a walk or an"
                    + " accumulation, which records one recipe, and was also given " + guarantees);
        }
    }

    /**
     * Records how {@code atom} was computed, where it stands for arithmetic the affine fragment
     * cannot carry.
     *
     * <p>Here because this is where such an atom is named, and the name is what everything else
     * about it is filed under: a second place deciding which expressions are products would be a
     * second answer to keep in step with this one. It is the same reason the spacing of an atom is
     * recorded here ({@link #named}).
     *
     * <p>What is recorded is how the value was computed and not what it lies between. What it lies
     * between depends on what the path assumed, and the path is not something the naming of an
     * expression knows — which is why the walk that reads the operands is not handed one.
     *
     * <p>{@code guarantees} are what the operation states of its answer where its arguments stand a
     * way the call does not settle. They are recorded as a recipe beside whatever else computed the
     * value: whether the arguments stand so is a question about the values they are, which a recipe
     * answers with its operands derived first ({@link DerivedNumericFacts}), and not one about the
     * path. A walk or an accumulation states none.
     */
    private void recording(FactSubject atom, Core e, Type answered, Denotations at,
                           List<ConditionalConstraint> guarantees) {
        // What was computed first, and the representation only where nothing was. Asked the other
        // way round, a value the table states arithmetic for reached the walk reader because the
        // reading had kept its call standing — so which of the two answered turned on how the tree
        // was written, which is what a meaning read once exists to stop deciding.
        // Its operands read where they were written, which is not here where the value came
        // through a name.
        Computed computed = numericMeaningOf(e, answered, at);
        Derivation made;
        if (computed != null) {
            made = recipeFor(computed.meaning(), computed.at());
        } else if (asOperator(e) instanceof Core.PreservedCall call
                && Reductions.reducing(call, at) instanceof Reductions.Reducing walk) {
            refusingGuarantees(atom, guarantees);
            recordingWalk(atom, walk, e, at);
            return;
        } else if (asOperator(e) instanceof Core.PreservedCall accumulation
                && Accumulations.accumulating(accumulation)
                        instanceof Accumulations.Accumulating accumulating) {
            refusingGuarantees(atom, guarantees);
            recordingAccumulation(atom, accumulating, e, at);
            return;
        } else {
            // What is left is a value that is one of several. Asked last because being one of
            // several is what a value is where nothing else says what it was computed from — a
            // choice between two quotients is a choice, and each of its arms is a quotient.
            //
            // What sends a reading here is that the value was none of the above, and not that the
            // reading above it came to nothing: a walk this cannot read every part of is still a
            // walk, and reading it a second way as the arms of a choice would answer about a value
            // by whichever reader happened to get furthest. That is the same order the arithmetic is
            // in — a meaning with no recipe stops rather than falling through — and it is why the
            // question asked of a call is whether it is a walk rather than whether one was recorded.
            //
            // A call whose operation the library defines in cases that are no choice between its
            // values answers what the case reached computes, and is one of those answers in the
            // same way.
            Core operator = asOperator(e);
            Choice choice = Choice.of(operator);
            made = choice != null ? chosen(choice, at)
                    : operator instanceof Core.PreservedCall call ? definedByCases(call, at) : null;
        }
        if (!guarantees.isEmpty()) {
            Derivation guaranteed = new Derivation.GuaranteedWhere(guarantees);
            made = made == null ? guaranteed : new Derivation.Each(List.of(made, guaranteed));
        }
        if (made == null) {
            return;
        }
        computedBy(atom, new AtomKnowledge.Computation.Derived(made));
    }

    /**
     * Records the walk {@code atom} is the answer of, where every part of it is a number this reads.
     *
     * <p>Whether the call is a reduction at all is settled before this is called and not inside it.
     * That question decides which reading owns the value, and a reader answering it here could only
     * report the answer by declining to record — which the caller would have to read as "not a
     * walk", and it is not.
     *
     * <p>Here for the reason {@link #recording} is here: an atom's name is made in this class, and
     * what is filed against a name belongs where the name is made. What is filed is numbers — a form
     * for the seed, a form for what the step answers, an atom for the accumulator, and what holds of
     * everything else the step is handed. Read now, because now is when what the names around the
     * call denote is known; kept as values, because a table that outlives a reading may not hold one.
     *
     * <p>The step's parameters are entered as places of their own before the step is read. They are
     * places: a walk hands its step a value the step may state things about, and reading it as an
     * evaluation of the node it is written at would give one parameter two atoms where the step reads
     * it twice.
     *
     * <p>A step this cannot read as a form is recorded as nothing rather than as a walk with a part
     * missing. What it cannot read is narrower than the arithmetic: a step is one value, and a value
     * this composes nothing out of is named all the same, so a step that branches is a form over the
     * choice it is and is bounded by what its arms answer ({@link Derivation.Chosen}). What stays
     * outside is a seed that is what some behavior answered.
     *
     * <p>Nor is a walk recorded whose step takes the accumulator counted another way than the walk
     * answers it, as a step written to take one enumeration is where the walk builds another of the
     * same cases. What it answers is handed to it again as another number, so the numbers it is
     * handed are not the ones it answered.
     */
    private void recordingWalk(FactSubject atom, Reductions.Reducing walk, Core e, Denotations at) {
        int accumulated = walk.step().params().indexOf(walk.accumulator());
        if (!countedAlike(e.type(), walk.step().paramTypes().get(accumulated))) {
            return;
        }
        LinearForm<FactSubject> seed = affineOf(walk.seed(), at);
        if (seed == null) {
            return;
        }
        // Named against the walk and not against the bindings the step was written with: the walk's
        // own atom normalises those bindings, so two readings of one walk are one atom and would
        // otherwise carry two accumulators under it (Term.Shape.HANDED).
        List<Core.Binder> params = walk.step().params();
        FactSubject accumulator = null;
        Denotations inside = at;
        for (int i = 0; i < params.size(); i++) {
            FactSubject handed = FactSubject.of(interned.handed(atom.identity(), i));
            inside = inside.location(params.get(i).binding(), handed, handed.identity());
            if (params.get(i) == walk.accumulator()) {
                accumulator = handed;
            }
        }
        LinearForm<FactSubject> step = affineOf(walk.step().body(), inside);
        if (step == null) {
            return;
        }
        // The accumulator is a number of the kind the walk answers, whether or not the step read it:
        // a step that ignores it names it nowhere, and a range is still asserted about it here.
        named(accumulator, carrierOf(e.type()));
        // What the step reaches is asked after the step has been read, which is what names the atoms
        // inside it and files what each of them carries. A place a relation of theirs names is one
        // this has to keep, so the reaching is taken over both kinds of edge and not over the
        // recipes alone ({@link #reached}).
        InductiveBounds.Walk made = new InductiveBounds.Walk(seed, accumulator, step,
                StepInputFacts.of(walk, inside, this, reached(step)));
        computedBy(atom, new AtomKnowledge.Computation.Reduction(made));
    }

    /**
     * Records the walk {@code atom} is the answer of, where the operation is handed no step and no
     * seed and what it repeats is what it means ({@link Accumulations}).
     *
     * <p>The same walk, made of the same numbers. {@link InductiveBounds} is written against a seed,
     * an accumulator, a step and what holds of what the step is handed, and asks for no tree and no
     * operation's name — so an accumulation is one of its walks as soon as those four are made, and
     * a total written {@code List.sum(ns)} is proved by what proves the fold that spells it out.
     *
     * <p>Nothing is expanded to get them. The accumulator and the element are places of this walk,
     * as a reduction's parameters are, and the seed is the identity the operation starts from read
     * at the type the call answers — not a literal written into a tree for the types to be inferred
     * off again, which is the reading ADR-0082 has going the other way.
     *
     * <p>Both places are named with how their values are spaced, for the reason
     * {@link #recordingWalk} names its accumulator: {@link InductiveBounds} asks the domain to
     * assume a range for the accumulator, and a range asserted about an atom whose spacing was never
     * recorded is one the domain refuses — which would be a walk of the right shape that settles
     * nothing.
     */
    private void recordingAccumulation(FactSubject atom, Accumulations.Accumulating accumulating,
                                       Core e, Denotations at) {
        Carrier spacing = carrierOf(e.type());
        FactSubject accumulator =
                named(FactSubject.of(interned.handed(atom.identity(), 0)), spacing);
        FactSubject element = named(FactSubject.of(interned.handed(atom.identity(), 1)), spacing);
        LinearForm<FactSubject> seed = startedFrom(accumulating.what().identity());
        LinearForm<FactSubject> step =
                repeating(accumulating.what().combine(), accumulator, element, spacing);
        if (seed == null || step == null) {
            return;
        }
        UniversalElementFacts elements =
                UniversalElementFacts.of(accumulating.container(), at, this);
        computedBy(atom, new AtomKnowledge.Computation.Reduction(new InductiveBounds.Walk(
                seed, accumulator, step,
                StepInputFacts.ofTheElement(elements, element, this, reached(step)))));
    }

    /** How the totals of lists stand to each other ({@link WhatATotalIsMadeOf}). */
    private final WhatATotalIsMadeOf totals = new WhatATotalIsMadeOf(interned,
            (key, like) -> named(key, carrierOf(like)), key -> named(key, Carrier.WHOLE));

    /** The relations among the totals of lists among {@code atoms}. */
    List<NumericConstraint> relationsAmongTotals(Collection<FactSubject> atoms) {
        return totals.among(atoms);
    }

    /** The value an accumulation starts from, as a number — or null where the domain carries no such
     * value. The empty list a {@code List.concat} starts from is a value the library states and this
     * reading has no number for, which is a fact about this reading. */
    private LinearForm<FactSubject> startedFrom(Accumulation.Identity identity) {
        return switch (identity) {
            case ZERO -> LinearForm.constant(ExactRatio.ZERO);
            case ONE -> LinearForm.constant(ExactRatio.ONE);
            case EMPTY -> null;
        };
    }

    /**
     * The step an accumulation repeats, as a form over the two places it is applied to — or null
     * where the domain carries no such arithmetic.
     *
     * <p>A product is not a form, so it is an atom that stands for one, recorded against the recipe
     * that says what it is — the same recipe the naming makes of a product written in a fold's step,
     * so what proves one proves the other. Under the induction hypothesis the two operands are both
     * bounded and the recipe answers a range; read with nothing assumed of the accumulator it
     * answers none, which is what leaves the unprovable candidates unproved.
     */
    private LinearForm<FactSubject> repeating(Accumulation.Combine combine,
                                              FactSubject accumulator, FactSubject element,
                                              Carrier spacing) {
        return switch (combine) {
            case ADD -> LinearForm.sumOfAtoms(accumulator, element);
            case MULTIPLY -> {
                FactSubject product = named(FactSubject.of(interned.operator(
                        BinOp.MUL, accumulator.identity(), element.identity())), spacing);
                computedBy(product, new AtomKnowledge.Computation.Derived(new Derivation.Product(
                        LinearForm.atom(accumulator), LinearForm.atom(element))));
                yield LinearForm.atom(product);
            }
            case APPEND -> null;
        };
    }

    /**
     * The recipe {@code meaning} is, or null where the numeric fragment derives nothing in it.
     *
     * <p>Two questions and not one. What was computed is {@link NumericMeaning} and is the
     * operation's own semantics; what of it this can prove in is a recipe, and it is less — a
     * meaning with no recipe is arithmetic this reads and derives nothing from, which the exact
     * quotient {@code /} answers is.
     */
    private Derivation recipeFor(NumericMeaning meaning, Denotations at) {
        if (meaning == null) {
            return null;
        }
        return switch (meaning) {
            case NumericMeaning.Operator(BinOp op, Core left, Core right) ->
                    op == BinOp.MUL ? product(left, right, at) : null;
            case NumericMeaning.TruncatingQuotient(Core dividend, Core divisor) ->
                    divided(dividend, divisor, at, Derivation.TruncatingQuotient::new);
            case NumericMeaning.TruncatingRemainder(Core dividend, Core divisor) ->
                    divided(dividend, divisor, at, Derivation.TruncatingRemainder::new);
            case NumericMeaning.RoundedQuotient(Core dividend, Core divisor, Core scale, Core _) ->
                    rounded(dividend, divisor, scale, at);
        };
    }

    /** The product of {@code left} and {@code right}, or null where either factor is a value nothing
     * can be said of. A factor that is a written constant is not this: that product is a scalar
     * multiply and the fragment carries it ({@link #product(LinearForm, LinearForm)}). */
    private Derivation product(Core left, Core right, Denotations at) {
        LinearForm<FactSubject> over = affineOf(left, at);
        LinearForm<FactSubject> by = affineOf(right, at);
        return over == null || by == null ? null : new Derivation.Product(over, by);
    }

    /**
     * The environment an arm's answer is read in: {@code at} with what choosing that arm binds
     * entered.
     *
     * <p>Here for the reason {@link #inside} is here. What a binder denotes is this class's answer,
     * and a reader deciding it for itself is a second account of it — weaker than the first wherever
     * it was written for a narrower purpose. An arm's binder was the one binder without that rule:
     * the walk over a region worked it out in {@link PathEngine} and the naming of an expression
     * could not reach it, which is why an arm whose body read what the arm bound was named against
     * an environment the name was not in and got no recipe at all.
     *
     * <p>Denotations and nothing else. What choosing an arm <em>settles</em> — the constraints of a
     * condition, what a construction guarantees, what a case refines the scrutinee to — is a
     * different question, needs a domain to settle it against, and is answered where that domain is
     * ({@link DerivedBounds}). A {@link Known} or a {@link NumericConstraint} coming back from
     * here would be this reader answering it a second way.
     */
    Denotations choosing(Choice.Decides decidedBy, Denotations at) {
        return chose(decidedBy, at).at();
    }

    /**
     * Where a reading stands once an arm is chosen, and the value that arm opened.
     *
     * <p>Both halves from one reader. Which value an arm opens and where the reading then stands are
     * one answer about one node, and a second method working the first out for itself would be a
     * second account of a node that has an owner — the thing the sum
     * ({@link Choice.Decides}) is a sum for. So this is the only reader here that names the ways of
     * deciding, and what wants either half asks it.
     *
     * @param opened the value the arm brought into being, or null where it brought none: a
     *               condition names values that stand whatever arm is chosen, a departure was taken
     *               where nothing was built, and an operation whose arms are chosen by how its
     *               arguments stand relates arguments that were already there
     */
    record Chose(Denotations at, Core.Read opened) {}

    /** The same question {@link #choosing} answers, with what it opened said beside it. */
    Chose chose(Choice.Decides decidedBy, Denotations at) {
        return switch (decidedBy) {
            // A condition binds nothing. What it settles is read where the arm is read.
            case Choice.Decides.ACondition _ -> new Chose(at, null);
            // A departure is taken where nothing was built, so it has nothing to enter.
            case Choice.Decides.ItDeparted _ -> new Chose(at, null);
            case Choice.Decides.ACase(Core.Case arm, Core scrutinee) ->
                    new Chose(opening(arm, scrutinee, at), openedByArm(arm));
            case Choice.Decides.ItWasBuilt(Core.IfConstructed ic) -> {
                Core.Read root = read(ic.binder(), ic.construct().type(), ic.pos());
                yield new Chose(entering(root, at), root);
            }
            // An operation defined by cases answers a value the call was already given, written
            // where the call is. It introduces no name, so there is nothing to enter.
            case Choice.Decides.ByArgumentRelations _ -> new Chose(at, null);
        };
    }

    /** What a {@code match} arm binds, or null where it binds nothing — which is the same condition
     * {@link #opening} leaves the reading where it found it under. */
    private static Core.Read openedByArm(Core.Case arm) {
        return arm.binder() == null ? null : read(arm.binder(), arm.bindType(), arm.pos());
    }

    /**
     * The arm's binding entered as the value it opens.
     *
     * <p>An arm that names one case of a declared sum, and one that names several, bind the value
     * they were given — the case's own class is what is tested and the value read is that instance
     * ({@link Refinement.Direct}). So the arm is not introducing a value; it is saying which case the
     * one already there is, and what it binds is about that same value. Entered as a place all the
     * same, because a place is what a clause may be read against and what the seeding writes about,
     * and which value it is and what may be done with it are two answers.
     *
     * <p>Introduced afresh where the two are really different values. An optional's present carrier
     * binds what stands under it, which is not the optional.
     *
     * <p>Held one way and not two: an arm that made a second subject for the value it opened had
     * every fact about the answer filed under one and every fact the arm added under the other, and
     * the two agreed only for as long as nothing could tell them apart (#824).
     */
    private Denotations opening(Core.Case arm, Core scrutinee, Denotations at) {
        if (arm.binder() == null) {
            return at;
        }
        Core.Read root = read(arm.binder(), arm.bindType(), arm.pos());
        Opens opens = opens(arm, scrutinee, at);
        return opens == null
                ? entering(root, at)
                : at.opened(root.binding(), opens.value(), opens.subject(),
                        placeTerm(root.binding()), opens.numeric());
    }

    /** {@code at} with {@code root} entered as a location: somewhere nothing else names, holding a
     * value of its type. */
    private Denotations entering(Core.Read root, Denotations at) {
        return at.location(root.binding(), placeSubject(root.binding()),
                placeTerm(root.binding()));
    }

    /** What an arm's binding stands for: the value the walk reached where the two are one value, and
     * the subject facts about it are filed under, and which arithmetic it is.
     *
     * <p>Taken together because they are one answer about one binding, and handing them over apart is
     * how one of them was left behind. Three answers and not one: the value is where it came from,
     * which is how a rule declared about an answer is found through however many names the answer
     * went by, and the arithmetic is what was computed to make it. An arm opening the number a
     * library operation answered as a case is where the two are furthest apart — the value it stands
     * for is the union, and the number it is is a quotient of two operands the union does not carry.
     *
     * <p>What the term grammar names it by is not among them, and is the place it is. A binding an
     * arm opens is a place — that is what lets a clause be read against it — and a place is named by
     * where it is: the two readers of what a binding's term is ({@link #keyOfNowhere},
     * {@link #computesAsWhatItWasGiven}) are the readers of a binding that is <em>not</em> one.
     * A term written here would be a second account of what names a binding, and the one nobody
     * reads. */
    private record Opens(Core value, FactSubject subject, Computed numeric) {}

    /**
     * What the arm's binding opens, or null where nothing here says.
     *
     * <p>Asked of what the arm's name stands for and not of what the arm looks like. A name for the
     * matched value stands for the scrutinee and is about it, whichever carrier was tested. A name
     * for what stands under an optional's present carrier is a different value, named as what that
     * optional holds. It stands for the value the optional holds where that is written down
     * ({@link #heldValue}), and for nothing otherwise — no expression here is that value, so it is
     * about something while standing for nothing. An arm with no name opens nothing.
     */
    private Opens opens(Core.Case arm, Core scrutinee, Denotations at) {
        FactSubject of = subjectOf(scrutinee, at);
        if (of == null) {
            return null;
        }
        return switch (arm.binding()) {
            case Core.ArmBinding.Selected selected ->
                    mayTake(arm, scrutinee, at)
                            ? arithmetic(selected.type(), scrutinee, at)
                            : null;
            case Core.ArmBinding.Payload _ -> new Opens(heldValue(scrutinee, at), heldBy(of), null);
            case Core.ArmBinding.Unbound _ -> null;
        };
    }

    /**
     * Whether some leaf the scrutinee, read as the value it comes to, can be is one the arm takes.
     *
     * <p>A tree read with a split replaced by one of its arms has a scrutinee that is only that
     * arm's value. An arm taking none of the leaves that value can be is one no run enters in that
     * reading: {@link PathEngine#takingItsCases} reads it as reaching nothing, and the name it binds
     * stands for nothing the scrutinee says — a place of its own type, which is all that can be said
     * of it where this is asked on its own.
     *
     * <p>An intersection and not an inclusion. An arm over a sum the scrutinee's leaf is under, or
     * over several leaves one of which it is, takes it although neither is assignable from it. What
     * the arm takes is the pattern's ({@link Core.ResolvedPattern#takes}) and not the type its name
     * is given, which for several alternatives is the whole of what was matched.
     *
     * <p>Answered as taking it wherever the type names no leaf, which is what no reading of the
     * scrutinee has said anything against.
     */
    boolean mayTake(Core.Case arm, Core scrutinee, Denotations at) {
        if (arm.pattern() == null) {
            return true;
        }
        List<TypeSymbol> leaves =
                AtomSpace.subjectAtoms(given(scrutinee, at).value().type(), kinds(), sums());
        return leaves.isEmpty() || leaves.stream().anyMatch(arm.pattern()::takes);
    }

    /**
     * The value {@code option} holds where it holds one and that value is written down, or null
     * where it is not.
     *
     * <p>What the option holds is {@link WhatAnOptionHolds}'s, which the reading of an input follows
     * as well — the element a lookup in a list written out picks, or a closure's answer on what
     * another option holds. What the arm is handed is read in the arm, so it is that value as one
     * written down: the value itself where it is one, and otherwise what it comes to where it was
     * made.
     */
    private Core heldValue(Core option, Denotations at) {
        ElementsWrittenOut.Stood<Denotations> held = WhatAnOptionHolds.of(option, at, elements);
        if (held == null) {
            return null;
        }
        Given value = given(held.value(), held.at());
        return isWritten(value.value()) ? value.value()
                : writtenAs(value.value(), folded(value.value(), value.at()));
    }

    /**
     * How the walks that write a container out ({@link ElementsWrittenOut}) and follow what an
     * option holds ({@link WhatAnOptionHolds}) read names here: as everything else here follows
     * them ({@link #given}), with a closure's parameter entered as a {@code let} enters its binder.
     *
     * <p>What an option holds is answered as the value it is, where it is one: here no option holds
     * a place of an input, so an option no operation made holds nothing said.
     */
    private final class ElementsReading
            implements WhatAnOptionHolds.Reading<Denotations, ElementsWrittenOut.Stood<Denotations>> {

        @Override
        public Symbols symbols() {
            return symbols;
        }

        @Override
        public ElementsWrittenOut.Stood<Denotations> standing(Core e, Denotations at) {
            Given stood = given(e, at);
            return new ElementsWrittenOut.Stood<>(stood.value(), stood.at());
        }

        @Override
        public Denotations handing(Denotations at, BindingId element,
                                   ElementsWrittenOut.Stood<Denotations> value,
                                   ElementsWrittenOut.Place.Applied<Denotations> on) {
            return entering(element, value.value(), value.at(), at.on(theOne(on)));
        }

        @Override
        public Denotations choosing(Denotations at, Choice.Decides decidedBy) {
            return Terms.this.choosing(decidedBy, at);
        }

        @Override
        public Optional<Object> folded(ElementsWrittenOut.Stood<Denotations> value) {
            return Optional.ofNullable(Terms.this.folded(value.value(), value.at()));
        }

        @Override
        public ElementBindings.AssembledWalk assembledAt(BindingId element, Denotations at) {
            return walksWrittenDown.assembledAt(element);
        }

        @Override
        public ElementsWrittenOut.Stood<Denotations> anElement(
                ElementsWrittenOut.Stood<Denotations> element) {
            return element;
        }

        @Override
        public ElementsWrittenOut.Stood<Denotations> madeByAClosure(
                ElementsWrittenOut.Stood<Denotations> answered,
                ElementsWrittenOut.Stood<Denotations> handed) {
            return answered;
        }

        @Override
        public Denotations holding(Denotations at, BindingId parameter,
                                   ElementsWrittenOut.Stood<Denotations> handed,
                                   ElementsWrittenOut.Place.Applied<Denotations> on) {
            return handed == null ? at.on(theOne(on)) : handing(at, parameter, handed, on);
        }

        @Override
        public ElementsWrittenOut.Stood<Denotations> otherwise(
                ElementsWrittenOut.Stood<Denotations> option, AnOperationApplied applied) {
            return null;
        }

        @Override
        public ElementsWrittenOut.Stood<Denotations> unsaid() {
            return null;
        }
    }

    /**
     * Every element {@code container}, read in {@code at}, holds where it is written out with each
     * of them there on every run or on none ({@link ElementsWrittenOut#onEveryRun}), each with where
     * it is read and the ones there on none left out — or null where it is not written out, or one
     * of them is there on some runs and not others.
     */
    List<ElementsWrittenOut.Stood<Denotations>> writtenElements(Core container, Denotations at) {
        List<PlacedElement> placed = placedElements(container, at);
        return placed == null ? null : placed.stream().map(each -> each.one().value()).toList();
    }

    /**
     * One element a container holds on every run, and which of the elements a walk of the container
     * writes out it is, counting from nought and counting those there on no run too.
     *
     * <p>The place is the walk's and not the count of what is left: which elements are left is
     * decided by whoever reads them, and two readers deciding apart would number one element two
     * ways.
     */
    record PlacedElement(int written, ElementsWrittenOut.Occurrence<Denotations> one) {}

    /** The same as {@link #writtenElements}, each element with its place ({@link PlacedElement}). */
    private List<PlacedElement> placedElements(Core container, Denotations at) {
        if (!(ElementsWrittenOut.of(new ElementsWrittenOut.Stood<>(container, at), elements)
                instanceof ElementsWrittenOut.Walked.Each<Denotations>(var each))) {
            return null;
        }
        List<PlacedElement> there = new ArrayList<>();
        for (int written = 0; written < each.size(); written++) {
            ElementsWrittenOut.Occurrence<Denotations> one = each.get(written);
            Boolean kept = ElementsWrittenOut.onEveryRun(one, elements);
            if (kept == null) {
                return null;
            }
            if (kept) {
                there.add(new PlacedElement(written, one));
            }
        }
        return there;
    }

    /** {@code value} written down as the literal of {@code folded}, or null where it folded to none
     *  this writes. */
    private static Core writtenAs(Core value, Object folded) {
        return switch (folded) {
            case Long n -> new Core.Int(n, value.type(), value.pos());
            case BigDecimal d -> new Core.Decimal(d, value.type(), value.pos());
            case String s -> new Core.Str(s, value.type(), value.pos());
            case Boolean b -> new Core.Bool(b, value.type(), value.pos());
            case null, default -> null;
        };
    }

    /**
     * The arm's binding as the number a library operation computed, where the case it opened is
     * where that operation answers one — and as the value the walk reached otherwise.
     *
     * <p>Which case was opened is decided here and the arithmetic is not. What an operation computes
     * and where it answers it is one row of one table (spec §invariant-discharge-arithmetic), and
     * this reads the row: a reader that recognised {@code divide} for itself would be a second place
     * deciding which spellings are divisions, and the next operation answering a number as a case
     * would be a third.
     *
     * <p>Read through the names the call was given, as everything else about a scrutinee is: {@code
     * let q = Int.truncatingDivide(a, b)} and a {@code match} written straight over the call are the same
     * program, and a binding between the two is a name for the call rather than a step away from it.
     */
    private Opens arithmetic(Type carried, Core scrutinee, Denotations at) {
        Given called = originating(scrutinee, at, new HashSet<>());
        NumericResult<DeclaredArgument> result = called == null ? null
                : DischargeRules.numericResult(operationOf(called.value()));
        if (result == null || !(result.at() instanceof NumericResult.Answered.InTheCaseCarrying(
                Type answersIn)) || !answersIn.equals(carried)) {
            return new Opens(scrutinee, subjectOf(scrutinee, at), null);
        }
        NumericMeaning meaning = computedBy(result, argsOf(called.value()), carried);
        FactSubject subject = meaning == null ? null
                : subjectOpenedAs(meaning, carried, called.value(), called.at());
        // A call the term grammar cannot name leaves the number it answers named by nothing this can
        // relate to anything else, and a binding standing for the value it opened is what an arm has
        // always given. Nothing is lost by declining here; what is lost by naming it anyway is the
        // one thing an atom asserts, which is that two writings of it are one value.
        return subject == null ? new Opens(scrutinee, subjectOf(scrutinee, at), null)
                : new Opens(scrutinee, subject, Computed.in(meaning, called.at()));
    }

    /** The call {@code value} came from, through however many names it was given, and where it is
     * read — or null where it came from something else. What an operation computes is a question
     * about the operation, not about which tree is being read, so a call in either representation
     * is one; and its arguments mean something where it was written, which is not where the last
     * name was read. */
    Given originating(Core standing, Denotations at, Set<BindingId> seen) {
        Core value = Core.withoutStanding(standing);
        if (operationOf(value) != null) {
            return new Given(value, at);
        }
        if (value instanceof Core.Read read && seen.add(read.binding())) {
            ValueStanding.ReadThrough<Denotations> given = at.givenTo(read.binding());
            return given == null || given.value() == value ? null
                    : originating(given.value(), given.at(), seen);
        }
        return null;
    }

    /**
     * The recipe {@code choice} is, or null where it is no choice or an arm of it is one this cannot
     * read.
     *
     * <p>Every arm or none. What the value is, is one of these, so a recipe over a subset of them is
     * a range the value can be outside of.
     *
     * <p>Which values those are is {@link Choice}'s answer and not this method's. Asked there so
     * that the readers of that question cannot come to disagree about it, which they had — an
     * attempted construction answers one of several and three spellings of the question left it out.
     *
     * <p>Each arm is read in the environment choosing it puts the reading in ({@link #choosing}), so
     * an arm whose body reads what the arm itself bound reads a name that is entered. What choosing
     * it states is recorded beside it as relations ({@link Conditions#settledBy}), which the naming
     * of an expression may hold: a relation is the same wherever it is read, and what it comes to
     * against a domain is not ({@link #recording}).
     *
     * <p>The decider itself is read where it stands, outside the arm: a condition and a scrutinee
     * are written where the choice is, and the binder an arm introduces scopes over the arm alone.
     */
    private Derivation chosen(Choice choice, Denotations at) {
        if (choice == null) {
            return null;
        }
        List<Derivation.Chosen.Arm> arms = new ArrayList<>();
        for (Choice.Arm arm : choice.arms()) {
            Terms.Chose chose = chose(arm.decidedBy(), at);
            LinearForm<FactSubject> form = affineOf(arm.answers(), chose.at());
            if (form == null) {
                return null;
            }
            arms.add(new Derivation.Chosen.Arm(form, settledBy(arm.decidedBy(), at, chose)));
        }
        return new Derivation.Chosen(arms);
    }

    /**
     * The recipe {@code call} is where its operation is defined in cases, one arm for each: what
     * the case answers, settled by how the values it was given stand there — or null where it is
     * defined in none, or a case names a value this cannot read.
     *
     * <p>The cases are {@link Choice#casesOf}'s, the one reading of the library's definitions in the
     * values a call was given, which the reading of an input reads them through as well. So
     * {@code Int.abs(-48)} is the 48 its first case answers, its second case asking a value below
     * nought to stand at or above it.
     *
     * <p>Every case or none, for the reason {@link #chosen} gives.
     */
    private Derivation definedByCases(Core.PreservedCall call, Denotations at) {
        List<Choice.ADefinitionCase> cases = Choice.casesOf(call);
        if (cases.isEmpty()) {
            return null;
        }
        List<Derivation.Chosen.Arm> arms = new ArrayList<>();
        for (Choice.ADefinitionCase each : cases) {
            LinearForm<FactSubject> answer = formOver(each.answers(), at);
            if (answer == null) {
                return null;
            }
            List<NumericConstraint> settles = new ArrayList<>();
            for (Choice.FormsStand stands : each.given()) {
                LinearForm<FactSubject> left = formOver(stands.left(), at);
                LinearForm<FactSubject> right = formOver(stands.right(), at);
                LinearForm<FactSubject> apart = left == null || right == null ? null
                        : left.minus(right).orNull();
                if (apart == null) {
                    return null;
                }
                settles.add(new NumericConstraint(apart, stands.rel()));
            }
            arms.add(new Derivation.Chosen.Arm(answer, settles));
        }
        return new Derivation.Chosen(arms);
    }

    /** {@code form}, each value it is written over read as the form it is in {@code at} — or null
     *  where one of them reads as none, or the sum has no representation. */
    private LinearForm<FactSubject> formOver(LinearForm<Core> form, Denotations at) {
        return form.over(value -> affineOf(value, at));
    }

    /**
     * Everything choosing {@code decidedBy} settles, as relations.
     *
     * <p>Two sources and one question. What a condition states is read where the condition is
     * written, which is {@code outside} the arm; what a type guarantees of what the arm bound is
     * read where that name stands, which is {@code inside} it. Both are relations, and a relation
     * is the same statement wherever it was read, so they stand together beside the arm.
     */
    private List<NumericConstraint> settledBy(Choice.Decides decidedBy, Denotations outside,
                                              Chose chose) {
        List<NumericConstraint> out =
                new ArrayList<>(Conditions.settledBy(this, decidedBy, outside));
        out.addAll(guaranteedBy(chose.opened(), chose.at()));
        return out;
    }

    /**
     * What the type of the value choosing {@code decidedBy} opens guarantees of it, as relations.
     *
     * <p>The other half of what choosing an arm settles. A {@code match} arm binds the scrutinee
     * refined to the case it names, and an attempt binds what it built; either way the value was
     * built through its type's checked constructor, so what that type states holds of it. That is
     * the same argument a seeding rests on for a parameter, and it is the same reading — asked here
     * of a value a recipe names rather than of a place a walk stands at.
     *
     * <p>Under the arm and not beside it. The value only exists because that arm was chosen, so what
     * it guarantees is stated of that arm and of no other.
     *
     * <p>Nothing for an arm that opened no value, which is {@link #chose}'s answer and not this
     * method's: asking the node a second time here would be a second account of it.
     *
     * <p>Only the relations. A clause states what it states, and what a recipe can record beside an
     * arm is a relation ({@link NumericConstraint}); a fact about a value is settled where facts
     * are, and leaving it out costs precision where taking it in as something else would not be
     * sound.
     */
    private List<NumericConstraint> guaranteedBy(Core.Read root, Denotations inside) {
        if (root == null) {
            return List.of();
        }
        List<NumericConstraint> out = new ArrayList<>();
        // Every position, because this question has no depth in it. What the value guarantees is
        // what its type states wherever the rule is written, and a bound here would make a
        // derivation depend on how deeply an author nested a field rather than on what was declared.
        walk.from(root, RuleKey.THE_VALUE, inside, GuaranteeWalk.Scope.everyName(),
                (path, guarantee) -> out.addAll(guarantee.owed().relations()));
        return Collections.unmodifiableList(out);
    }

    /**
     * The quotient {@code b} is, or null where there is no rule about it.
     *
     * <p>Only over whole numbers, which is what having a {@link NumericMeaning.TruncatingQuotient}
     * at all says: what {@code Int.truncatingDivide} answers is the whole number left by truncating
     * toward zero, and a quotient rounded to a scale ({@code Decimal.divide}) is other arithmetic
     * and not a quotient this reads. That choice is the operation's and not the path's — the
     * operator's own quotient is exact and has no fraction to place, so it is not among these at
     * all.
     *
     * <p>The divisor is a form, as the factors of a product are. Whether the path holds it away from
     * zero, and whether it is the kind of value the operator's divisor could be at all, are asked
     * where the recipe is read ({@link DerivedNumericFacts}): the first because the answer is the path's
     * and one expression is read under more than one, and the second because it is a question about
     * a range and no range is known here. Held as a written number, this had to refuse every divisor
     * with a coefficient in it, and a day count guarded above zero went unread.
     */
    private Derivation divided(Core over, Core by, Denotations at, Divided made) {
        LinearForm<FactSubject> numerator = affineOf(over, at);
        LinearForm<FactSubject> divisor = affineOf(by, at);
        Derivation.DivisorExtent extent = divisorExtentOf(by.type());
        if (numerator == null || divisor == null || extent == null) {
            return null;
        }
        return made.of(numerator, divisor, extent);
    }

    /** The recipe a divide rounded to a scale is, or null where the fragment derives nothing in it.
     * The scale is a form, as the divisor is: whether it comes to one number is what a reading
     * proves of it, and one expression is read under more than one reading. */
    private Derivation rounded(Core over, Core by, Core places, Denotations at) {
        LinearForm<FactSubject> numerator = affineOf(over, at);
        LinearForm<FactSubject> divisor = affineOf(by, at);
        Derivation.DivisorExtent extent = divisorExtentOf(by.type());
        if (numerator == null || divisor == null || extent == null) {
            return null;
        }
        LinearForm<FactSubject> scale = affineOf(places, at);
        return scale == null ? null
                : new Derivation.RoundedQuotient(numerator, divisor, extent, scale);
    }

    /** Which of the two answers of one division a recipe is about. Both are read off the same three
     * parts, so what tells them apart is which recipe is made and nothing else. */
    private interface Divided {
        Derivation of(LinearForm<FactSubject> numerator, LinearForm<FactSubject> divisor,
                      Derivation.DivisorExtent divisorExtent);
    }

    /**
     * Every value a position of {@code type} can take, or null where nothing orders its values.
     *
     * <p>What the operator divides by is a value of its own type, and the arithmetic a form is
     * composed of runs over numbers of any size — so a form can name a number the operand never is.
     * Read off the carrier, which is where what a type's values run between is written down and the
     * one place it is ({@link Carrier#extent}).
     *
     * <p>A type with no carrier is asked about rather than assumed away. Which operands {@code /}
     * has is settled where it is typed and not here, so a divisor of a type nothing orders is a
     * rule this declines — which is what it does with everything else it cannot read — rather than a
     * dereference of a null. A rule written about an operand nothing orders is a rule about the
     * program, and stopping the compile over one would answer a question about the model with a
     * failure of this compiler.
     */
    private NumericDomain.Bounds extentOf(Type type) {
        Carrier carrier = Carrier.ofValue(type, declarations());
        return carrier == null ? null : extentOf(carrier);
    }

    private static NumericDomain.Bounds extentOf(Carrier carrier) {
        OrderedInterval extent = carrier.extent();
        return new NumericDomain.Bounds(extent.low(), extent.high());
    }

    /** Every value a divisor of {@code type} can take, and how they are spaced, or null where
     * nothing orders its values. Both are read off one carrier ({@link #extentOf(Type)}). */
    private Derivation.DivisorExtent divisorExtentOf(Type type) {
        Carrier carrier = Carrier.ofValue(type, declarations());
        return carrier == null ? null
                : new Derivation.DivisorExtent(extentOf(carrier), carrier.spacing());
    }

    /**
     * Whether two readings computed a value the same way.
     *
     * <p>Asked of the numbers and not of how they are written: a coefficient of {@code 0.10} and one
     * of {@code 0.1} are one number, and a record's own equality says they are two. What this is for
     * is catching the check naming two values alike, and a difference in scale is not that.
     *
     * <p>Asked of the recipe ({@link Derivation#sameAs}) and not worked out here from what it is
     * read from. Those are two questions: what a recipe is read from is a set of forms to reach, and
     * a reader comparing recipes by that list takes two recipes with the same forms grouped
     * differently for one. A choice is where the grouping carries meaning — a relation states what
     * it states of the arm it stands beside — so a recipe added later answers for its own shape
     * rather than being compared by a case somebody remembered to write.
     */
    static boolean sameDerivation(Derivation a, Derivation b) {
        return a.sameAs(b, SAME_NUMBERS);
    }

    /** Whether two readings reached a value the same way. A walk is compared by the numbers it was
     * read as, which is what it is here. */
    private static boolean sameComputation(AtomKnowledge.Computation a, AtomKnowledge.Computation b) {
        return switch (a) {
            case AtomKnowledge.Computation.None _ ->
                    b instanceof AtomKnowledge.Computation.None;
            case AtomKnowledge.Computation.Derived(Derivation recipe) ->
                    b instanceof AtomKnowledge.Computation.Derived it
                            && sameDerivation(recipe, it.recipe());
            case AtomKnowledge.Computation.Reduction(InductiveBounds.Walk walk) ->
                    b instanceof AtomKnowledge.Computation.Reduction it && walk.equals(it.walk());
        };
    }

    /** Whether two readings came to the same answer about what a value carries. Compared on the
     * numbers and not on the records' own equality, for the reason a recipe is: {@code 0.10} and
     * {@code 0.1} are one number, and two readings differing in nothing but a scale are not this
     * check disagreeing with itself. */
    private static boolean sameFacts(List<NumericConstraint> a, List<NumericConstraint> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!SAME_NUMBERS.relations(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** How the numbers in a recipe are compared, which is this reading's answer and not the
     * recipe's: what is being caught is the check naming two values alike, and a difference in
     * scale is not that. */
    private static final Derivation.Same SAME_NUMBERS = new Derivation.Same() {

        @Override
        public boolean forms(LinearForm<FactSubject> a, LinearForm<FactSubject> b) {
            return AffineForms.sameForm(a, b);
        }

        @Override
        public boolean extents(Derivation.DivisorExtent a, Derivation.DivisorExtent b) {
            return (a == null || b == null) ? a == b
                    : a.spacing() == b.spacing() && sameExtent(a.within(), b.within());
        }
    };

    /** Whether two extents run between the same places. Asked on the order and not of the record's
     * own equality, for the reason the numbers are: {@code 0.00} and {@code 0} are one place, and
     * two readings differing in nothing but a scale are not this check disagreeing with itself. */
    private static boolean sameExtent(NumericDomain.Bounds a, NumericDomain.Bounds b) {
        return sameEnd(a.min(), b.min()) && sameEnd(a.max(), b.max());
    }

    private static boolean sameEnd(Endpoint a, Endpoint b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.inclusive() == b.inclusive() && a.at().sameAs(b.at());
    }

    /**
     * One atom this said was computed two ways.
     *
     * <p>Beside {@link OneTermTwoKinds} and for its reason. A term is a value, and a value is
     * computed by whatever computes it — so an atom recorded as two different pieces of arithmetic
     * is the naming and the reading disagreeing about which value the atom is, and every bound
     * derived under that name is about neither of them.
     */
    static final class OneTermTwoDerivations extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        OneTermTwoDerivations(String message) {
            super(message);
        }
    }

    /**
     * One atom this said carries two different things.
     *
     * <p>Beside {@link OneTermTwoDerivations} and for its reason. What a value carries is a function
     * of which value it is, so two namings answering differently is one of them having read a rule
     * the other did not — and the reader that asked between them was answered from half of it.
     */
    static final class OneTermTwoIntrinsicAnswers extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        OneTermTwoIntrinsicAnswers(String message) {
            super(message);
        }
    }

    /** What a walk answers, the seed it answers where it walks none, and how many it walked over. */
    record WalkOver(FactSubject answer, LinearForm<FactSubject> seed, FactSubject walked) {}

    /**
     * What {@code call} walks over where it is a reduction or an accumulation, or null where it is
     * neither or this names none of the three.
     *
     * <p>Asked of the expression and not kept of the atom: a walk is one value however many places
     * walk equal values, and how many the container it walked holds is the place's.
     */
    WalkOver walkOver(Core call, Denotations at) {
        if (!(asOperator(call) instanceof Core.PreservedCall operation)) {
            return null;
        }
        Reductions.Reducing walk = Reductions.reducing(operation, at);
        Accumulations.Accumulating accumulating = walk == null
                ? Accumulations.accumulating(operation) : null;
        Core container = walk != null ? walk.container()
                : accumulating == null ? null : accumulating.container();
        LinearForm<FactSubject> seed = walk != null ? affineOf(walk.seed(), at)
                : accumulating == null ? null : startedFrom(accumulating.what().identity());
        FactSubject answer = container == null || seed == null ? null : atomOf(call, at);
        FactSubject walked = answer == null ? null : sizeOfWhatItHolds(container, at);
        return walked == null ? null : new WalkOver(answer, seed, walked);
    }

    /** The values {@code side} is a sum of, taken through sums and differences: what a form over
     *  it is made of before any of them is more than one value. */
    static void additiveLeaves(Core side, List<Core> out) {
        if (Core.withoutStanding(side) instanceof Core.Binary joined
                && (joined.op() == BinOp.ADD || joined.op() == BinOp.SUB)) {
            additiveLeaves(joined.left(), out);
            additiveLeaves(joined.right(), out);
        } else {
            out.add(side);
        }
    }

    /** The atom of the size {@code e} takes of a container this can name, or null where it takes
     * none or names none. */
    FactSubject sizeAtomOf(Core e, Denotations at) {
        Core container = DischargeRules.sizeArgOf(e);
        return container == null ? null
                : sizeAtomFor(((Core.PreservedCall) e).operation(), container, at);
    }

    /**
     * The atom the size {@code size} of {@code container} is, named and with what it carries filed.
     *
     * <p>The one route to a size's atom, so that a size named while reading a clause and a size named
     * while relating one container to another are one value that carries one thing. Reached from
     * {@link IntrinsicNumericFacts} as well, which states one edge of a chain and leaves the rest to
     * the naming of the atom at the other end of it — so the chain is walked by this, once per atom,
     * rather than by a reader that had to remember to walk it.
     *
     * <p>Two readings of the container and they are not one. What the atom is <em>called</em> is read
     * off the container as written, which is how it has always been named and is what makes a size
     * over a name and a size over the expression it was given one atom ({@link #bodyKey} is what
     * resolves the name). What the atom <em>carries</em> is read off the value that name was given,
     * because the rules are about how the container was built and a name is not a way of building
     * one. Resolving before naming makes naming fail where the value has no key of its own though
     * the name has; asking the rules of the name instead states nothing where the expression states
     * something, and one atom then has two answers.
     */
    FactSubject sizeAtomFor(ValueName size, Core container, Denotations at) {
        Core source = DischargeRules.sizeSource(container);
        Term counted = bodyKey(source, at);
        // A list a walk grows that the term grammar cannot read is still one value, and what its
        // step adds bounds how many it holds, so its size is named by the evaluation it is
        // ({@link #identityOf}) and that is what hangs off it.
        if (counted == null && Core.withoutStanding(given(source, at).value())
                instanceof Core.Call walk && walk.fn() == Core.Emitted.BUILD_LIST) {
            counted = identityOf(source, at);
        }
        return counted == null ? null : sizeAtomOf(size, counted, container, at);
    }

    /**
     * The same, of a container already named: {@code whole} is its term and {@code container} the
     * expression it was read from, which is consulted for what it is and how it was built and never
     * for what to call anything. What a size carries is a property of which value it is, so the
     * atoms it is related to are named by the parts of that term, and the atom a route reaches it
     * through is the one every other route reaches.
     */
    FactSubject sizeAtomOf(ValueName size, Term whole, Core container, Denotations at) {
        // An operation that keeps the size of what it was built from has the size of its source, so
        // the two are one atom however the value was reached: through a name or as written.
        Term counted = sizeSourceOf(whole);
        FactSubject atom = sizeKeyOf(size, counted);
        if (atom != null) {
            // The rules are about how the container was built, so they are read of the expression
            // that built it — and in the environment that expression's own names mean something in,
            // which is not the one the name was read in where a binding stands between them.
            Given built = sizedBy(container, at);
            if (!firstFiledFrom(atom, new ReadOff(built, null))) {
                return atom;
            }
            if (namesAnEvaluation(counted, new IdentityHashMap<>())) {
                // A value the term grammar could not read, or one read off such a value, is named
                // by the evaluation it is, and the expressions it was handed are all there is to
                // name what it is related to by: each route spells those its own way, so none of
                // it is a property of the value. What its structure says of how many it holds is.
                List<NumericConstraint> structural = new ArrayList<>(
                        IntrinsicNumericFacts.ofAnythingCounted(size, atom));
                structural.addAll(noMoreThanTheStepAddsForEach(atom, built.value(), built.at()));
                carrying(atom, structural);
                return atom;
            }
            // Where the term is a call, the operation it is a call of is the one whose laws apply,
            // whether the value was reached as the call or as the expansion the call was made into:
            // the same laws, over the parts of the same term.
            ExpandedApplication expanded = expandedApplicationOf(container, at);
            ExpandedApplication peeled = peeledApplicationOf(built.value(), built.at());
            AnOperationApplied direct = peeled == null ? null : peeled.applied();
            ValueName calledBy = counted.calledOperation();
            boolean expansionIsTheCall = calledBy != null && expanded != null
                    && calledBy.equals(expanded.applied().operation())
                    && (direct == null || !calledBy.equals(direct.operation()));
            Denotations appliedAt = expansionIsTheCall ? expanded.at()
                    : peeled == null ? built.at() : peeled.at();
            AnOperationApplied applied = overThePartsOf(counted,
                    expansionIsTheCall ? expanded.applied() : direct, appliedAt);
            Term call = applied != null && applied.operation().equals(calledBy) ? counted : null;
            List<NumericConstraint> carried = new ArrayList<>(IntrinsicNumericFacts.ofSize(
                    size, applied, atom, appliedAt, this, counted));
            carried.addAll(sizesRelatedAtACall(
                    overThePartsOf(counted, AnOperationApplied.of(built.value()), built.at()),
                    built.at()));
            carried.addAll(noMoreThanTheStepAddsForEach(atom, built.value(), built.at()));
            carried.addAll(howManyPiecesAreParted(atom, counted));
            // What the operation this container is the expansion of says of how many it holds,
            // said of the arguments the expansion was handed, where the term is a call of another.
            AnOperationApplied expansion = expanded == null || expansionIsTheCall ? null
                    : overThePartsOf(counted, expanded.applied(), expanded.at());
            boolean expansionSaysMore = expansion != null;
            if (expansionSaysMore) {
                carried.addAll(IntrinsicNumericFacts.ofTheSizeLaw(expansion, atom,
                        expanded.at(), this, null));
            }
            // A relation of the atom to itself says nothing, and is what a law over a construction
            // that keeps its source's size comes to once the two are one atom.
            carried.removeIf(each -> each.form().coefs().isEmpty());
            carrying(atom, carried);
            Derivation held = expansionSaysMore
                    ? IntrinsicNumericFacts.heldWhereItsLawsSay(expansion, atom,
                            expanded.at(), this, null)
                    : IntrinsicNumericFacts.heldWhereItsLawsSay(applied, atom, appliedAt, this,
                            call);
            if (held != null) {
                computedBy(atom, new AtomKnowledge.Computation.Derived(held));
            }
        }
        return atom;
    }

    /**
     * {@code applied}, where what it says of the value {@code whole} names is said of what
     * {@code whole} is built over, and null where it is not.
     *
     * <p>What an atom carries is a property of its term, so a law of an operation names the atoms
     * of the arguments the term is made of: the call's own parts where the term is a call of that
     * operation, and otherwise the arguments the expression was handed, each of which has to be a
     * part of the term. One that is not is a value the term does not mention, and naming it would
     * state a fact of this atom that another route to the same term has no way to state.
     *
     * <p>That is a question of what the atom is related to and not of whether the law holds: the
     * law holds of {@code applied} because {@code applied} is read off the expression the
     * container was built by, so it is about the container's own value. The test only keeps a fact
     * stated by one route from naming what the other routes to the term cannot. An argument with no
     * term of its own passes it, and names no atom ({@link #sizeAtomFor}), so a law over it states
     * nothing.
     */
    private AnOperationApplied overThePartsOf(Term whole, AnOperationApplied applied,
                                              Denotations at) {
        if (applied == null || applied.operation().equals(whole.calledOperation())) {
            return applied;
        }
        for (Core each : applied.args()) {
            Term argument = bodyKey(each, at);
            if (argument != null && !whole.holds(argument)) {
                return null;
            }
        }
        return applied;
    }

    /**
     * What the library proves of the sizes of what {@code container}'s operation answers beside
     * what other operations answer on the same arguments, as equalities and bounds between the
     * atoms of those sizes: {@code take} and {@code drop} at one count over one list are the whole
     * list between them.
     *
     * <p>Only a relation of sizes alone ({@link LawProposition.Compared#ofSizesOnly}) is read: one
     * that compares a size with a number of another kind is left, for what reads those numbers to
     * take, and is not half read here. Of those, only where each argument it names is a value
     * this names. The size of an answer the relation names and the call does not is named as a
     * call of that operation over the same arguments, counted by what that answer is counted by
     * ({@link #sizeKeyOf}): the atom a clause reading that call names, which carries what it
     * carries where that clause names it.
     */
    private List<NumericConstraint> sizesRelatedAtACall(AnOperationApplied applied,
                                                        Denotations at) {
        if (applied == null) {
            return List.of();
        }
        List<NumericConstraint> out = new ArrayList<>();
        for (LawProposition<Slot> each : DefaultBoundOperationFacts.get()
                .provedRelationsOf(applied.operation())) {
            if (each instanceof LawProposition.Compared<Slot> compared
                    && compared.ofSizesOnly()) {
                LinearForm<FactSubject> read = compared.form().over(
                        number -> sizeNamedByARelation(number, applied, at));
                if (read != null) {
                    out.add(new NumericConstraint(read, compared.states()));
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** The size atom {@code number} names over the arguments {@code applied} was handed, or null
     *  where it is no size or names a value this cannot. */
    private LinearForm<FactSubject> sizeNamedByARelation(LawNumber<Slot> number,
                                                         AnOperationApplied applied,
                                                         Denotations at) {
        if (!(number instanceof LawNumber.SizeOf<Slot>(var of))) {
            return null;
        }
        FactSubject atom;
        if (of instanceof LawSubject.Argument<Slot>(Slot.Place(int position))) {
            atom = position < applied.args().size()
                    ? sizeOfWhatItHolds(applied.args().get(position), at) : null;
        } else {
            Term answer = termOfARelatedValue(of, applied, at);
            ValueName counts = answer == null ? null : whatItsAnswerIsCountedBy(of);
            atom = counts == null ? null : sizeKeyOf(counts, answer);
        }
        return atom == null ? null : LinearForm.atom(atom);
    }

    /** What the answer a relation names is counted by, as what it is answers — or null where it
     *  names no operation, or an answer nothing counts. Of the answer itself, and not of the call
     *  the relation is read at: the two answers are not always of one kind. */
    private ValueName whatItsAnswerIsCountedBy(LawSubject<Slot> answer) {
        if (!(answer instanceof LawSubject.AnswerOf<Slot>(var operation, var _))) {
            return null;
        }
        CompleteSignature signature = Preserved.byTheLanguagesOwnOperations()
                .signatureOf(operation);
        return signature == null ? null
                : NumericMeasures.takenOf(signature.result(), newtypeInners());
    }

    /** What a value a relation names keys as over the arguments {@code applied} was handed, or
     *  null where it names an argument that is not there. */
    private Term termOfARelatedValue(LawSubject<Slot> subject, AnOperationApplied applied,
                                     Denotations at) {
        return switch (subject) {
            case LawSubject.Argument<Slot>(Slot.Place(int position)) ->
                    position < applied.args().size()
                            ? bodyKey(applied.args().get(position), at) : null;
            case LawSubject.AnswerOf<Slot>(var operation, var args) -> {
                List<Term> keys = new ArrayList<>();
                for (LawSubject<Slot> arg : args) {
                    Term key = termOfARelatedValue(arg, applied, at);
                    if (key == null) {
                        yield null;
                    }
                    keys.add(key);
                }
                yield interned.called(operation, keys);
            }
            default -> null;
        };
    }

    /**
     * The atom how many elements of {@code container} are {@code value} is, named and with what it
     * carries filed — or null where either is no value this names.
     *
     * <p>The container as written and not peeled to the source of its size: a list reversed holds
     * as many as the list, and which of its elements are a value is a different question whose
     * answer the building does not keep for every way of building one.
     */
    FactSubject howManyAreAtomFor(Core container, Core value, AddsWhatItDoesNotHold.Of of,
                                  Denotations at) {
        return howManyAre(bodyKey(container, at), bodyKey(value, at), of,
                sizeOfWhatItHolds(container, at));
    }

    /** The same, of a container and a value a proposition read off another tree says it of, named
     *  the way {@link #howManyAreAtomFor} names them, so the two are one number; {@code size} is
     *  what the container's type is counted by, or null where nothing counts it. */
    FactSubject howManyAreAtPlace(FactSubject container, FactSubject value,
                                  AddsWhatItDoesNotHold.Of of, ValueName size) {
        return container == null || value == null ? null
                : howManyAre(container.identity(), value.identity(), of,
                        size == null ? null : sizeAtPlace(size, container));
    }

    /**
     * The atom how many elements of {@code counted} {@code holder} holds is — among its elements,
     * or among its keys, as {@code of} says — named and with what it carries filed, or null where
     * either is no value this names.
     *
     * <p>Named off the containers as written and carrying what the values they were given were
     * built by, as a size is ({@link #sizeAtomFor}). Where one of them was built by an operation
     * that adds to what a holder held ({@link AddsWhatItDoesNotHold}), what it holds is the
     * holder's and what was added: so of the elements counted, the built container holds those the
     * holder held and at most those of what was added, and a counted container built that way has
     * those the holder had and at most those added among the ones held.
     */
    FactSubject howManyAreInAtomFor(Core counted, Core holder, AddsWhatItDoesNotHold.Of of,
                                    Denotations at) {
        return howManyAreIn(new Given(counted, at), new Given(holder, at), of);
    }

    /**
     * The atom how many elements of {@code container} come out on the holding side of
     * {@code aspect} is — each element itself where {@code closure} is null, and otherwise what
     * that closure answers of each — named and with what it carries filed, or null where either is
     * no value this names.
     *
     * <p>A count of the container's elements, so never below nought and never above how many it
     * holds. Where the closure answers the denial of another's, it is how many there are less how
     * many the other holds of, so that asking of either is asking of one number.
     */
    LinearForm<FactSubject> howManyMeetFor(Core container, Core closure, AnswerAspect aspect,
                                           Denotations at) {
        Core source = container;
        Term counted = bodyKey(source, at);
        Term by = closure == null ? null : bodyKey(closure, at);
        if (counted == null || (closure != null && by == null)) {
            return null;
        }
        // The elements that hold something are those whose size is at least one: a statement
        // about how many they hold, counted as any other.
        Term holding = aspect == AnswerAspect.EMPTINESS ? holdingSomething(container, closure, by, at)
                : null;
        AnswerAspect asked = holding == null ? aspect : AnswerAspect.TRUTH;
        by = holding == null ? by : holding;
        // What a statement holds of among the elements a filter kept is what it and the filter's
        // statement hold of together among the elements the filter was handed.
        for (DischargeRules.KeptWhereItHolds kept = by == null || asked != AnswerAspect.TRUTH ? null
                : keptBy(source); kept != null; kept = keptBy(source)) {
            Term both = interned.closureAnsweringBoth(bodyKey(kept.closure(), at), by);
            Term handed = bodyKey(kept.source(), at);
            if (both == null || handed == null) {
                break;
            }
            by = both;
            counted = handed;
            source = kept.source();
        }
        // Of a statement over whole numbers, the count of the set it holds of or of the numbers it
        // leaves, whichever the order puts first: the count of the other is how many there are
        // less this one. Of any other statement, the one that denies another is counted as that.
        // A statement and its denial are counted by the one the order of terms puts first, and
        // the count of the other is how many there are less that one.
        Term counting = by;
        boolean denies = false;
        Term opposite = by == null || asked != AnswerAspect.TRUTH ? null
                : interned.normalClosure(interned.closureDenying(by));
        if (opposite != null) {
            counting = interned.normalClosure(by);
            denies = Term.inOneOrder(opposite, counting) < 0;
            counting = denies ? opposite : counting;
        }
        FactSubject atom = named(interned.howManyMeet(counted, counting, asked), Carrier.WHOLE);
        if (atom == null) {
            return null;
        }
        FactSubject all = sizeOfWhatItHolds(source, at);
        if (firstFiledFrom(atom, readOff(container, closure, at))) {
            carrying(atom, amongTheElements(atom, source, at));
        }
        Term.StatementOverWholeNumbers statement = counting == null ? null
                : counting.statementOverWholeNumbers();
        if (statement != null && asked == AnswerAspect.TRUTH) {
            wholeNumberCounts.putIfAbsent(atom, new CountOfWholeNumbers(counted,
                    statement.subject(), statement.runs(), all));
        }
        if (!denies) {
            return LinearForm.atom(atom);
        }
        return all == null ? null : LinearForm.atom(all).minus(LinearForm.atom(atom)).orNull();
    }

    /**
     * The closure that answers true of what holds at least one, where {@code closure} answers a
     * container (or, where it is null, the elements are) of a type something counts: its size is
     * not below one. Null where nothing counts what is answered.
     */
    private Term holdingSomething(Core container, Core closure, Term by, Denotations at) {
        Term size = sizeOfEach(container, closure, by, at);
        WholeNumberRuns atLeastOne = WholeNumberRuns.standing(Rel.GE, ExactRatio.ONE);
        return size == null || atLeastOne == null ? null
                : interned.closureAnswering(size, atLeastOne);
    }

    /** How many each element holds — or each answer of {@code closure}, where it has one — as a
     *  term of the closure's parameter, or null where nothing counts what is held. */
    private Term sizeOfEach(Core container, Core closure, Term by, Denotations at) {
        Core.Block block = closure == null ? null : blockOf(closure, at);
        Type answered = closure == null
                ? Type.elementOf(TypeOps.base(Core.withoutStanding(container).type(),
                        newtypeInners()))
                : block == null ? null : block.body().type();
        ValueName measure = answered == null ? null
                : NumericMeasures.takenOf(answered, newtypeInners());
        return measure == null ? null : interned.called(measure,
                List.of(closure == null ? interned.bound(0, 0) : by.parts().getFirst()));
    }

    /** What {@code container} keeps of what it was handed and by what, where it is the answer of
     *  an operation declared to keep the elements a closure holds of, or the entries it holds of
     *  the key and the value — and null where it is not. */
    private static DischargeRules.KeptWhereItHolds keptBy(Core container) {
        if (!(Core.withoutStanding(container) instanceof Core.PreservedCall call)) {
            return null;
        }
        DischargeRules.KeptWhereItHolds elements = DischargeRules.keptElements(call);
        return elements != null ? elements : DischargeRules.keptEntries(call);
    }

    /** What a count of the elements that fall in a set of whole numbers is a count of: the
     *  container as named, the set, and how many the container holds. */
    private record CountOfWholeNumbers(Term container, Term subject, WholeNumberRuns runs,
                                       FactSubject all) {}

    /** The counts named so far that are of a set of whole numbers, by the atom that counts. */
    private final Map<FactSubject, CountOfWholeNumbers> wholeNumberCounts = new HashMap<>();

    /** What a sum of how many each element holds is a sum of: the container as named, and how
     *  many each element holds as a term of the closure's parameter. */
    private record SumOfWhatEachHolds(Term container, Term held) {}

    /** The sums named so far of how many each element holds, by the atom. */
    private final Map<FactSubject, SumOfWhatEachHolds> sumsOfWhatEachHolds = new HashMap<>();

    /**
     * How the counts among {@code atoms} of the elements of one container that fall in sets of
     * whole numbers stand to each other: no more than the count of a set it is inside, no more
     * than how many there are together with the count of a set it shares nothing with, and no
     * fewer than how many there are together with the count of a set that with it is every number.
     *
     * <p>Worked out of the atoms a question reaches and not filed against either of two counts,
     * for the reason what an atom carries is the same whenever it is asked: which other counts
     * have been named by the time one is, is the order the program was read in.
     */
    List<NumericConstraint> relationsAmongCounts(Collection<FactSubject> atoms) {
        Map<Map.Entry<Term, Term>, List<FactSubject>> counting = new LinkedHashMap<>();
        for (FactSubject atom : atoms) {
            CountOfWholeNumbers counted = wholeNumberCounts.get(atom);
            if (counted != null) {
                counting.computeIfAbsent(Map.entry(counted.container(), counted.subject()),
                        key -> new ArrayList<>()).add(atom);
            }
        }
        List<NumericConstraint> out = new ArrayList<>();
        if (counting.isEmpty()) {
            return out;
        }
        for (List<FactSubject> counts : counting.values()) {
            for (int i = 0; i < counts.size(); i++) {
                for (int j = i + 1; j < counts.size(); j++) {
                    relationBetween(counts.get(i), counts.get(j), out);
                }
            }
        }
        for (FactSubject sum : atoms) {
            SumOfWhatEachHolds of = sumsOfWhatEachHolds.get(sum);
            if (of != null) {
                for (FactSubject count : counting.getOrDefault(
                        Map.entry(of.container(), of.held()), List.of())) {
                    sumNoLessThan(sum, count, out);
                }
            }
        }
        return out;
    }

    /**
     * That a sum of how many each element holds is no less than the least that can be held, for
     * as many as hold at least that, both of the set a count is of and of the numbers it leaves:
     * the elements that hold at least three hold three each at the least, so the sum is no
     * less than three for each.
     */
    private void sumNoLessThan(FactSubject sum, FactSubject count, List<NumericConstraint> out) {
        SumOfWhatEachHolds of = sumsOfWhatEachHolds.get(sum);
        CountOfWholeNumbers counted = wholeNumberCounts.get(count);
        if (!counted.container().equals(of.container()) || !counted.subject().equals(of.held())) {
            return;
        }
        for (boolean leave : new boolean[] {false, true}) {
            WholeNumberRuns held = leave ? counted.runs().others() : counted.runs();
            BigInteger least = held.runs().isEmpty() ? null : held.runs().getFirst().from();
            LinearForm<FactSubject> many = leave
                    ? (counted.all() == null ? null
                            : LinearForm.atom(counted.all()).minus(LinearForm.atom(count)).orNull())
                    : LinearForm.atom(count);
            LinearForm<FactSubject> atLeast = least == null || least.signum() < 1
                    || least.bitLength() > Long.SIZE - 1 || many == null ? null
                    : many.times(ExactRatio.of(least.longValue())).orNull();
            LinearForm<FactSubject> over = atLeast == null ? null
                    : LinearForm.atom(sum).minus(atLeast).orNull();
            if (over != null) {
                out.add(new NumericConstraint(over, Rel.GE));
            }
        }
    }

    private void relationBetween(FactSubject one, FactSubject other,
                                 List<NumericConstraint> out) {
        CountOfWholeNumbers here = wholeNumberCounts.get(one);
        CountOfWholeNumbers there = wholeNumberCounts.get(other);
        if (!here.container().equals(there.container()) || !here.subject().equals(there.subject())) {
            return;
        }
        if (here.runs().and(there.runs().others()).isNone()) {
            out.add(new NumericConstraint(LinearForm.difference(one, other), Rel.LE));
        }
        if (there.runs().and(here.runs().others()).isNone()) {
            out.add(new NumericConstraint(LinearForm.difference(other, one), Rel.LE));
        }
        LinearForm<FactSubject> both = LinearForm.atom(one).plus(LinearForm.atom(other)).orNull();
        LinearForm<FactSubject> together = here.all() == null || both == null ? null
                : both.minus(LinearForm.atom(here.all())).orNull();
        if (together != null && here.runs().and(there.runs()).isNone()) {
            out.add(new NumericConstraint(together, Rel.LE));
        }
        if (together != null && here.runs().or(there.runs()).isEvery()) {
            out.add(new NumericConstraint(together, Rel.GE));
        }
    }

    /**
     * The atom how many different values the elements of {@code container} come to is — the
     * elements or their keys as {@code of} says where {@code closure} is null, and otherwise what
     * that closure answers of each — named and with what it carries filed, or null where either is
     * no value this names.
     *
     * <p>Never below nought and never above how many the container holds, and at least one where
     * it holds something: one element is one value.
     */
    FactSubject howManyDifferentAtomFor(Core container, Core closure, AddsWhatItDoesNotHold.Of of,
                                        Denotations at) {
        return measureOfEach(container, closure, at,
                (counted, by) -> interned.howManyDifferent(counted, by, of), atom -> {
                    carrying(atom, amongTheElements(atom, container, at));
                    FactSubject holds = sizeOfWhatItHolds(container, at);
                    LinearForm<FactSubject> past = holds == null ? null
                            : LinearForm.atomMinusConstant(holds, ExactRatio.ONE);
                    if (past != null) {
                        guaranteedWhere(atom, past, LinearForm.atomMinusConstant(atom,
                                ExactRatio.ONE), Rel.GE);
                    }
                });
    }

    /**
     * The atom a measure of the elements of {@code container} is — over each element where
     * {@code closure} is null, and otherwise over what that closure answers of each — named by
     * {@code identity} of the two terms, and with what {@code filing} says it carries filed once;
     * or null where either is no value this names.
     */
    private FactSubject measureOfEach(Core container, Core closure, Denotations at,
                                      BinaryOperator<Term> identity,
                                      Consumer<FactSubject> filing) {
        Term counted = bodyKey(container, at);
        Term by = closure == null ? null : bodyKey(closure, at);
        if (counted == null || (closure != null && by == null)) {
            return null;
        }
        FactSubject atom = named(identity.apply(counted, by), Carrier.WHOLE);
        if (atom != null && firstFiledFrom(atom, readOff(container, closure, at))) {
            filing.accept(atom);
        }
        return atom;
    }

    /** Where {@code when} stands {@code rel} to nought, {@code then} does too: recorded of
     *  {@code atom} as a recipe, since which case holds is the path's to say. */
    private void guaranteedWhere(FactSubject atom, LinearForm<FactSubject> when,
                                 LinearForm<FactSubject> then, Rel rel) {
        computedBy(atom, new AtomKnowledge.Computation.Derived(new Derivation.GuaranteedWhere(
                List.of(new ConditionalConstraint(new NumericConstraint(when, rel),
                        new NumericConstraint(then, rel))))));
    }

    /**
     * The atom how many the elements of {@code container} hold, added up, is — each element where
     * {@code closure} is null, and otherwise what that closure answers of each — named and with
     * what it carries filed, or null where either is no value this names.
     *
     * <p>No fewer than how many of them hold something, each of which holds at least one, and
     * nought where none does.
     */
    FactSubject sumOfSizesAtomFor(Core container, Core closure, Denotations at) {
        Term counted = bodyKey(container, at);
        Term by = closure == null ? null : bodyKey(closure, at);
        if (counted == null || (closure != null && by == null)) {
            return null;
        }
        return sumOfSizesAtomOf(counted, by,
                NumericMeasures.takenOf(Core.withoutStanding(container).type(), newtypeInners()),
                elementMeasureOf(container, closure, at));
    }

    /** What counts each element of {@code container}, or each answer of {@code closure} where it
     *  has one, or null where nothing counts what is held. */
    ValueName elementMeasureOf(Core container, Core closure, Denotations at) {
        Core.Block block = closure == null ? null : blockOf(closure, at);
        Type answered = closure == null
                ? Type.elementOf(TypeOps.base(Core.withoutStanding(container).type(),
                        newtypeInners()))
                : block == null ? null : block.body().type();
        return answered == null ? null : NumericMeasures.takenOf(answered, newtypeInners());
    }

    /**
     * The same, of a container and a closure already named, {@code measure} being what counts the
     * container. The two measures are part of which sum the atom is, and what it carries is worked
     * out from its identity alone, so that every route that names it files the same and the check
     * that it was filed is a memo and not a choice of the first route.
     *
     * <p>Never below nought. And where the closure answers lists written out, the sum is that many
     * of each element's, or no more than the most any of them writes out.
     */
    FactSubject sumOfSizesAtomOf(Term container, Term closure, ValueName measure,
                                 ValueName elementMeasure) {
        FactSubject atom = named(interned.sumOfSizes(container, closure,
                new Term.CountedBy(measure, elementMeasure)), Carrier.WHOLE);
        if (atom != null && knowledgeOf(atom).intrinsic().isEmpty()) {
            List<NumericConstraint> facts = new ArrayList<>();
            // No fewer than how many of the elements hold something, each of which holds at least
            // one, and nought where none does.
            LinearForm<FactSubject> nonEmpty = howManyHoldSomething(container, closure, measure,
                    elementMeasure);
            LinearForm<FactSubject> over = nonEmpty == null ? null
                    : LinearForm.atom(atom).minus(nonEmpty).orNull();
            facts.add(new NumericConstraint(over == null ? LinearForm.atom(atom) : over, Rel.GE));
            if (over != null) {
                guaranteedWhere(atom, nonEmpty, LinearForm.atom(atom), Rel.LE);
            }
            Term held = closure == null && elementMeasure != null
                    ? interned.called(elementMeasure, List.of(interned.bound(0, 0))) : null;
            if (held != null) {
                sumsOfWhatEachHolds.putIfAbsent(atom, new SumOfWhatEachHolds(container, held));
            }
            FactSubject all = measure == null ? null : sizeKeyOf(measure, container);
            Term answer = closure == null ? null : closure.answerOfAClosureOfOneParameter();
            OptionalLong most = answer == null ? OptionalLong.empty() : mostWritten(answer);
            if (all != null && most.isPresent()) {
                LinearForm<FactSubject> times = LinearForm.atom(all).times(
                        ExactRatio.of(most.getAsLong())).orNull();
                LinearForm<FactSubject> missing = times == null ? null
                        : LinearForm.atom(atom).minus(times).orNull();
                if (missing != null) {
                    facts.add(new NumericConstraint(missing,
                            written(answer) ? Rel.EQ : Rel.LE));
                }
            }
            carrying(atom, facts);
        }
        return atom;
    }

    /**
     * How many of the elements of {@code container} hold something — each, or each answer of
     * {@code closure} where it has one — named by the terms alone, or null where nothing counts
     * what is held. The count of the elements that come out on the holding side of a statement
     * that what they hold is no smaller than one, and the one a statement and its denial are
     * counted by is the one the order of terms puts first, so the count of the other is how many
     * there are less that one.
     */
    LinearForm<FactSubject> howManyHoldSomething(Term container, Term closure,
                                                 ValueName measure, ValueName elementMeasure) {
        WholeNumberRuns atLeastOne = WholeNumberRuns.standing(Rel.GE, ExactRatio.ONE);
        Term answer = closure == null ? interned.bound(0, 0)
                : closure.answerOfAClosureOfOneParameter();
        if (elementMeasure == null || atLeastOne == null || answer == null) {
            return null;
        }
        Term size = interned.called(elementMeasure, List.of(answer));
        Term by = interned.closureAnswering(size, atLeastOne);
        Term opposite = interned.normalClosure(interned.closureDenying(by));
        Term counting = interned.normalClosure(by);
        boolean denies = Term.inOneOrder(opposite, counting) < 0;
        counting = denies ? opposite : counting;
        FactSubject atom = named(interned.howManyMeet(container, counting, AnswerAspect.TRUTH),
                Carrier.WHOLE);
        FactSubject all = measure == null ? null : sizeKeyOf(measure, container);
        if (atom == null) {
            return null;
        }
        if (knowledgeOf(atom).intrinsic().isEmpty()) {
            List<NumericConstraint> among = new ArrayList<>();
            among.add(new NumericConstraint(LinearForm.atom(atom), Rel.GE));
            if (all != null) {
                among.add(new NumericConstraint(LinearForm.difference(atom, all), Rel.LE));
            }
            carrying(atom, among);
        }
        Term.StatementOverWholeNumbers statement = counting.statementOverWholeNumbers();
        if (statement != null) {
            wholeNumberCounts.putIfAbsent(atom, new CountOfWholeNumbers(container,
                    statement.subject(), statement.runs(), all));
        }
        if (!denies) {
            return LinearForm.atom(atom);
        }
        return all == null ? null : LinearForm.atom(all).minus(LinearForm.atom(atom)).orNull();
    }

    /** The most elements the list {@code answer} is written with holds, where it is a list written
     *  out or a choice between them, or empty where it is anything else. */
    static OptionalLong mostWritten(Term answer) {
        return switch (answer.shape()) {
            case LIST -> OptionalLong.of(answer.parts().size());
            case EMPTY_LIST -> OptionalLong.of(0);
            case CHOICE -> larger(mostWritten(answer.parts().get(1)),
                    mostWritten(answer.parts().get(2)));
            case ATTEMPTED, MATCHED -> {
                OptionalLong most = OptionalLong.of(0);
                for (Term arm : answer.parts().subList(1, answer.parts().size())) {
                    most = larger(most, mostWritten(arm));
                }
                yield most;
            }
            default -> OptionalLong.empty();
        };
    }

    /** Whether {@code answer} is a list written out, the same number whatever the closure is
     *  handed. */
    private static boolean written(Term answer) {
        return answer.shape() == Term.Shape.LIST || answer.shape() == Term.Shape.EMPTY_LIST;
    }

    /**
     * The atom how many of the code points of {@code string} are in {@code counted} is, named and
     * with what it carries filed, or null where the string is no value this names.
     *
     * <p>Never below nought and never above how many code points the string holds, which is the
     * number its length is.
     */
    FactSubject codePointsAtomFor(Core string, CodePointClass counted, Denotations at) {
        Term of = bodyKey(string, at);
        return of == null ? null : codePointsAtomOf(of, counted);
    }

    /**
     * The same, of a string already named. What the atom carries is a property of which value it is
     * and is worked out from its term alone, so that every route that names it files the same.
     */
    private FactSubject codePointsAtomOf(Term string, CodePointClass counted) {
        FactSubject atom = named(interned.codePoints(string, counted), Carrier.WHOLE);
        if (atom != null && knowledgeOf(atom).intrinsic().isEmpty()) {
            List<NumericConstraint> carried = new ArrayList<>();
            // Never below nought and never above how many code points the string holds.
            carried.add(new NumericConstraint(LinearForm.atom(atom), Rel.GE));
            ValueName length = NumericMeasures.takenOf(Type.STRING, newtypeInners());
            FactSubject all = length == null ? null : sizeKeyOf(length, string);
            if (all != null) {
                carried.add(new NumericConstraint(LinearForm.difference(atom, all), Rel.LE));
            }
            carried.addAll(noMoreThanWhatWasConverted(atom, string, counted));
            carrying(atom, carried);
        }
        return atom;
    }

    /**
     * That the code point {@code counted} stands in {@code string}, a string made by case
     * conversions, no more times than in the string they were done to: a code point the
     * conversions leave, make of no other, and make nothing else into
     * ({@link CaseMaps#makesNoOccurrenceOf}). Said of one written code point, and nothing of any
     * class; a conversion is no map on the code points of a class in general.
     */
    private List<NumericConstraint> noMoreThanWhatWasConverted(FactSubject atom, Term string,
                                                               CodePointClass counted) {
        if (!(counted instanceof CodePointClass.OneOf(CodePoints held)) || held.size() != 1) {
            return List.of();
        }
        List<ValueName> done = new ArrayList<>();
        Term source = string;
        while (source.calledOperation() != null && source.parts().size() == 1
                && CaseMapping.isAConversion(source.calledOperation())) {
            done.add(source.calledOperation());
            source = source.parts().getFirst();
        }
        CaseMapping mapping = CaseMapping.NONE;
        for (ValueName operation : done.reversed()) {
            mapping = CaseMapping.applying(operation, mapping);
        }
        if (done.isEmpty() || !CaseMaps.makesNoOccurrenceOf(mapping, held.least())) {
            return List.of();
        }
        FactSubject before = codePointsAtomOf(source, counted);
        return before == null ? List.of() : List.of(new NumericConstraint(
                LinearForm.difference(atom, before), Rel.LE));
    }

    /**
     * How many pieces {@code parted} is, where it is a call that parts a string at a separator
     * written as one code point: one more than the times the separator stands in the string
     * ({@link BoundOperationFacts.Pieces#howManyPartedAt}). A separator that is longer, or is not
     * written out, says nothing. Said of the term and not of the expression it was read from.
     */
    private List<NumericConstraint> howManyPiecesAreParted(FactSubject atom, Term parted) {
        ValueName operation = parted.calledOperation();
        BoundOperationFacts.Pieces pieces = operation == null ? null
                : DefaultBoundOperationFacts.get().piecesOf(operation);
        if (pieces == null || pieces.separator().isEmpty()) {
            return List.of();
        }
        int separatorAt = CallArguments.positionOf(pieces.separator().get(), operation);
        int stringAt = CallArguments.positionOf(pieces.string(), operation);
        if (separatorAt < 0 || stringAt < 0 || separatorAt >= parted.parts().size()
                || stringAt >= parted.parts().size()
                || parted.parts().get(separatorAt).shape() != Term.Shape.STRING) {
            return List.of();
        }
        String written = (String) parted.parts().get(separatorAt).carried();
        if (written.codePointCount(0, written.length()) != 1
                || (written.length() == 1 && Character.isSurrogate(written.charAt(0)))) {
            return List.of();
        }
        LinearForm<FactSubject> says = pieces.howManyPartedAt(written.codePointAt(0)).over(
                number -> number instanceof LawNumber.CodePointsOf<DeclaredArgument>(
                        LawSubject.Argument<DeclaredArgument>(DeclaredArgument of), var counted)
                        && of.equals(pieces.string())
                        ? Optional.ofNullable(codePointsAtomOf(parted.parts().get(stringAt),
                                counted)).map(LinearForm::atom).orElse(null) : null);
        LinearForm<FactSubject> missing = says == null ? null
                : LinearForm.atom(atom).minus(says).orNull();
        return missing == null ? List.of() : List.of(new NumericConstraint(missing, Rel.EQ));
    }

    /** What {@code container} and {@code closure} were given, each where it stands, as the values
     *  an atom over them is read off. */
    private ReadOff readOff(Core container, Core closure, Denotations at) {
        return new ReadOff(given(container, at), closure == null ? null : given(closure, at));
    }

    /** That {@code atom} counts some of what {@code container} holds: at least none, and no more
     *  than all of it, where its size is one this names. */
    private List<NumericConstraint> amongTheElements(FactSubject atom, Core container,
                                                     Denotations at) {
        List<NumericConstraint> out = new ArrayList<>();
        out.add(new NumericConstraint(LinearForm.atom(atom), Rel.GE));
        FactSubject holds = sizeOfWhatItHolds(container, at);
        if (holds != null) {
            out.add(new NumericConstraint(LinearForm.difference(atom, holds), Rel.LE));
        }
        return out;
    }

    /** The atom of how many {@code container} holds, by the measure its type is counted by, or
     *  null where nothing counts it or this cannot name the count. */
    FactSubject sizeOfWhatItHolds(Core container, Denotations at) {
        ValueName counts = NumericMeasures.takenOf(Core.withoutStanding(container).type(),
                newtypeInners());
        return counts == null ? null : sizeAtomFor(counts, container, at);
    }

    /** Whether {@code among} holds each of its elements once, or each of its keys once, as
     *  {@code of} says: a set its elements and a map its keys. */
    private static boolean holdsEachOnce(Given among, AddsWhatItDoesNotHold.Of of) {
        Type type = Core.withoutStanding(among.value()).type();
        return of == AddsWhatItDoesNotHold.Of.ELEMENTS ? type instanceof Type.SetOf
                : type instanceof Type.MapOf;
    }

    private FactSubject howManyAreIn(Given counted, Given holder, AddsWhatItDoesNotHold.Of of) {
        Term countedKey = bodyKey(counted.value(), counted.at());
        Term holderKey = bodyKey(holder.value(), holder.at());
        if (countedKey == null || holderKey == null) {
            return null;
        }
        // Of two containers that hold each value once, how many of one the other holds is how
        // many of the other the one holds: the values they have in common, whichever is counted.
        boolean inCommon = holdsEachOnce(counted, of) && holdsEachOnce(holder, of);
        if (inCommon && Term.inOneOrder(holderKey, countedKey) < 0) {
            return howManyAreIn(holder, counted, of);
        }
        FactSubject atom = named(interned.howManyAreIn(countedKey, holderKey, of), Carrier.WHOLE);
        if (atom == null) {
            return null;
        }
        Given holderBuilt = given(holder.value(), holder.at());
        Given countedBuilt = given(counted.value(), counted.at());
        if (!firstFiledFrom(atom, new ReadOff(countedBuilt, holderBuilt))) {
            return atom;
        }
        List<NumericConstraint> carried = new ArrayList<>();
        // A count, and so never below nought, and never above how many there are of what is
        // counted — or of what holds them, where each holds a value once and the count is the
        // values in common.
        carried.add(new NumericConstraint(LinearForm.atom(atom), Rel.GE));
        for (Given among : inCommon ? List.of(counted, holder) : List.of(counted)) {
            FactSubject all = sizeOfWhatItHolds(among.value(), among.at());
            if (all != null) {
                carried.add(new NumericConstraint(LinearForm.difference(atom, all), Rel.LE));
            }
        }
        // One side at a time, and a side that took in another container's elements before a side
        // that took in one value. Taking both sides at every step names a count for every pair of
        // the values the two sides added, and what bounds a step that added one value is how many
        // of the other side are that value: read only where a condition says it of the other side
        // as it stands, so it says nothing while the other side is still built. A step that took
        // in a container's elements is bounded by counts of two containers, each of which is
        // read on in turn, so it is taken first and the values added are left until the other
        // side is down to what a condition can speak of.
        AddedTo onTheHolder = addedTo(holderBuilt, of);
        AddedTo onTheCounted = addedTo(countedBuilt, of);
        boolean holderFirst = onTheHolder != null
                && (!onTheHolder.oneValue() || onTheCounted == null || onTheCounted.oneValue());
        AddedTo added = holderFirst ? onTheHolder : null;
        AddedTo grown = holderFirst ? null : onTheCounted;
        if (added != null) {
            between(atom, howManyAreIn(counted, added.before(), of), added.oneValue()
                    ? howManyAre(countedKey, bodyKey(added.what().value(), added.what().at()), of,
                            sizeOfWhatItHolds(counted.value(), counted.at()))
                    : howManyAreIn(counted, added.what(), of), carried);
        }
        if (grown != null) {
            between(atom, howManyAreIn(grown.before(), holder, of), grown.oneValue()
                    ? howManyAre(holderKey, bodyKey(grown.what().value(), grown.what().at()), of,
                            sizeOfWhatItHolds(holder.value(), holder.at()))
                    : howManyAreIn(grown.what(), holder, of), carried);
        }
        carrying(atom, carried);
        return atom;
    }

    /** Whether {@code atom} has had nothing filed from {@code from} yet, which it has from now
     *  on ({@link #filedFrom}). */
    private boolean firstFiledFrom(FactSubject atom, ReadOff from) {
        return filedFrom.computeIfAbsent(atom, _ -> new HashSet<>()).add(from);
    }

    /**
     * The values what an atom carries is read off, each where it was read: one container, or the
     * one counted from and the one holding them. By identity, values and environments alike,
     * which is what an answer read off them is the same answer for.
     */
    private static final class ReadOff {

        private final Given one;
        private final Given other;

        ReadOff(Given one, Given other) {
            this.one = one;
            this.other = other;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ReadOff that && same(one, that.one) && same(other, that.other);
        }

        @Override
        public int hashCode() {
            return 31 * identity(one) + identity(other);
        }

        private static boolean same(Given a, Given b) {
            return a == null ? b == null
                    : b != null && a.value() == b.value() && a.at() == b.at();
        }

        private static int identity(Given g) {
            return g == null ? 0
                    : 31 * System.identityHashCode(g.value()) + System.identityHashCode(g.at());
        }
    }

    /**
     * What a container was built from by adding to what a holder held, where what it adds is held
     * as {@code of} says: the holder, and the one value or the container whose elements were
     * added, each where the building reads it — or null where it was built otherwise.
     */
    private static AddedTo addedTo(Given built, AddsWhatItDoesNotHold.Of of) {
        AnOperationApplied applied = AnOperationApplied.of(built.value());
        AddsWhatItDoesNotHold adds = applied == null ? null
                : DefaultBoundOperationFacts.get().addsWhatItDoesNotHold(applied.operation());
        DeclaredArgument what = switch (adds) {
            case null -> null;
            case AddsWhatItDoesNotHold.OneValue one -> one.of() == of ? one.value() : null;
            case AddsWhatItDoesNotHold.TheElementsOf elements ->
                    of == AddsWhatItDoesNotHold.Of.ELEMENTS ? elements.from() : null;
        };
        Core before = what == null ? null : applied.argument(adds.holder());
        Core added = what == null ? null : applied.argument(what);
        return before == null || added == null ? null
                : new AddedTo(new Given(before, built.at()), new Given(added, built.at()),
                        adds instanceof AddsWhatItDoesNotHold.OneValue);
    }

    /** A holder and what was added to it: one value, or the elements of a container. */
    private record AddedTo(Given before, Given what, boolean oneValue) {}

    /**
     * {@code atom} at least {@code before} and at most {@code before} and {@code added} together,
     * where both are named: a container that is a holder and what was added holds what the holder
     * held of the elements counted, and those of what was added at most.
     */
    private static void between(FactSubject atom, FactSubject before, FactSubject added,
                                List<NumericConstraint> out) {
        if (before == null || added == null) {
            return;
        }
        LinearForm<FactSubject> past = LinearForm.difference(atom, before);
        out.add(new NumericConstraint(past, Rel.GE));
        LinearForm<FactSubject> beyond = past.minus(LinearForm.atom(added)).orNull();
        if (beyond != null) {
            out.add(new NumericConstraint(beyond, Rel.LE));
        }
    }

    /**
     * The atom how many elements of {@code within}, or keys, are {@code counted} is, carrying that
     * it is a count of some of them: never below nought, and never above {@code holds}, how many
     * {@code within} holds, where that is named. Every route that names one names {@code holds}
     * the way the size of the container is named everywhere, so they file one answer.
     */
    private FactSubject howManyAre(Term within, Term counted, AddsWhatItDoesNotHold.Of of,
                                   FactSubject holds) {
        if (within == null || counted == null) {
            return null;
        }
        FactSubject atom = named(interned.howManyAre(within, counted, of), Carrier.WHOLE);
        if (atom != null) {
            List<NumericConstraint> carried = new ArrayList<>();
            carried.add(new NumericConstraint(LinearForm.atom(atom), Rel.GE));
            if (holds != null) {
                carried.add(new NumericConstraint(LinearForm.difference(atom, holds), Rel.LE));
            }
            carrying(atom, carried);
        }
        return atom;
    }

    /**
     * The value whose size {@code container}'s is, where it stands: through each name to the value
     * it was given, and through each building as many as its source to that source, until neither
     * leads further.
     *
     * <p>Both, and in turn, because the atom is named through both: a size of
     * {@code List.reverse(xs)} is the size of {@code xs}, and {@code xs} may be a name for a value
     * built some other way. Stopping at the first of them would read a name where the atom is named
     * after the value behind it, and one atom would carry what the value says and, named the other
     * way, what a name says.
     */
    private Given sizedBy(Core container, Denotations at) {
        Given given = given(container, at);
        Core source = DischargeRules.sizeSource(given.value());
        return source == Core.withoutStanding(given.value()) ? new Given(source, given.at())
                : sizedBy(source, given.at());
    }

    /**
     * The value at {@code place}, of type {@code type}, as the atom a rule reading it names — or null
     * where it is no number the domain carries.
     *
     * <p>For a reader that holds a place and not the expression that reads it: what a proposition
     * read off another tree says of a position. Named the way {@link #atomOfIdentity} names one, so
     * the atom a guard here names and the atom such a proposition names are one.
     */
    FactSubject atomAt(FactSubject place, Type type) {
        Carrier carrier = place == null ? null : Carrier.ofValue(type, declarations());
        if (carrier == null || !carrier.counts() || countedByAnother(place, carrier)) {
            return null;
        }
        FactSubject atom = named(place, carrier);
        if (atom != null) {
            atomExtents.putIfAbsent(atom, extentOf(type));
        }
        return atom;
    }

    /** What {@code remainder} leaves of what stands at {@code place} when divided by
     *  {@code divisor}, named as the call that takes it is: the call over the place and the number
     *  written, so a guard on it and a body's name for the call are about one number. */
    FactSubject remainderAtPlace(ValueName remainder, FactSubject place, long divisor) {
        return place == null ? null
                : named(interned.called(remainder,
                        List.of(place.identity(), interned.written(divisor))),
                        Carrier.WHOLE);
    }

    /**
     * What {@code remainder} by {@code divisor} leaves of {@code constant} and each atom of
     * {@code weighed} weighed by its number, named by the operation, the constant, each weight with
     * its atom and the divisor — so a guard on it in one condition and one in the next are about
     * one number. The atoms are taken in the order given, which is the caller's to hold the same
     * for one form.
     *
     * <p>Named as a call of the operation over all of those, which is no call the source writes: a
     * written call of the remainder has its dividend and its divisor and nothing else.
     */
    FactSubject remainderOfAForm(ValueName remainder,
                                 List<Map.Entry<FactSubject, BigDecimal>> weighed,
                                 BigDecimal constant, long divisor) {
        List<Term> named = new ArrayList<>();
        named.add(interned.written(constant));
        for (Map.Entry<FactSubject, BigDecimal> each : weighed) {
            named.add(interned.written(each.getValue()));
            named.add(each.getKey().identity());
        }
        named.add(interned.written(divisor));
        return named(interned.called(remainder, named), Carrier.WHOLE);
    }

    /** The size {@code size} takes of what stands at {@code place}, named as {@link #sizeKeyOf}
     *  names it, so a guard on the size here and a proposition about it are about one atom. */
    FactSubject sizeAtPlace(ValueName size, FactSubject place) {
        return place == null ? null : sizeKeyOf(size, place.identity());
    }

    /**
     * The part {@code part} takes of the time or date at {@code place}, named as the whole number
     * it is: the call that takes it and nothing besides, as a size is, so a guard on the hour of a
     * time and a body that bound the call to a name are about one number.
     */
    FactSubject partAtPlace(ValueName part, FactSubject place) {
        return place == null ? null : named(interned.called(part, List.of(place.identity())),
                Carrier.WHOLE);
    }

    /** The size {@code size} takes of {@code container}, named as the whole number it is. A size
     * counts elements, so there is nothing to decide about how its values are spaced. It is the call
     * that takes it and nothing besides, which is the term a clause reading one builds and the term a
     * guard stating one builds — so the two are one value rather than two writings that have to keep
     * spelling each other alike. */
    private FactSubject sizeKeyOf(ValueName size, Term container) {
        return named(interned.called(size, List.of(container)), Carrier.WHOLE);
    }


    /**
     * The atom a rule counting {@code e} would have bounded, or null where there is no such atom.
     *
     * <p>Written because the identity is not the field's name. A size is keyed on the shape
     * {@code length(<what the container keys as>)}, and what the container keys as is a location —
     * {@code demo.Bag.fields.0} and not {@code xs} — so a caller spelling that shape itself would be
     * agreeing with this by hand at every place it asked. What a value of a type is counted by is
     * {@link NumericMeasures}' answer, and the container's key is {@link #bodyKey}'s, and this is the
     * two of them put together in the one order they go together in.
     *
     * <p>Recognised and not made. {@link #sizeKeyOf} names a shape whether or not anything has
     * spoken about it, which is what a clause reading one needs; a reader asking what was said about
     * a field wants the name a clause already gave it, and answering with a fresh one would put an
     * atom nothing bounds into the domain and call that an answer.
     */
    FactSubject takenAtomOf(Core e, Type type, Denotations at) {
        ValueName.Stdlib counts = NumericMeasures.takenOf(type, newtypeInners());
        if (counts == null) {
            return null;
        }
        Term container = bodyKey(e, at);
        return container == null ? null : FactSubject.of(interned.calledIfBuilt(counts, List.of(container)));
    }

    /**
     * One term this gave two kinds of number.
     *
     * <p>Apart from the shapes this check declines, and for a reason. Declining is about a rule it
     * has no words for, and the run-time check stands for what it declined. This is about one of the
     * check's own terms: a term is a value, and a value is one kind of number, so every relation
     * recorded against a term that is two of them relates the wrong things — and a body that came
     * back with nothing to say for that reason is a body whose invariants all discharge, said in the
     * same words.
     *
     * <p>What it is about has narrowed. A term was a string written out of its parts, and two values
     * could write one — a collision this would catch only where the two happened to be numbers spaced
     * differently. Terms are held by what they are made of now, so that route is gone and what is
     * left is the check handing one value two spacings.
     */
    static final class OneTermTwoKinds extends IllegalStateException {
         private static final long serialVersionUID = 1L;

        OneTermTwoKinds(String message) {
            super(message);
        }
    }

    /** Whether {@code subject} is named as counted by an enumeration, and {@code carrier} is another
     *  enumeration's count. */
    private boolean countedByAnother(FactSubject subject, Carrier carrier) {
        return carrier instanceof Carrier.Ordinal
                && atomCarriers.get(subject) instanceof Carrier.Ordinal had && !had.equals(carrier);
    }

    /** {@code key}, with the order its values are counted on recorded against it. A key is what a
     * value is called and a kind is what the value is, so one key is one kind: two would mean this
     * named two values alike, and everything recorded under the name would be about neither of
     * them. */
    private FactSubject named(Term key, Carrier carrier) {
        return key == null ? null : named(FactSubject.of(key), carrier);
    }

    /** The same, of a subject already made. Both spellings record here, so an atom reached by either
     * is held to the one kind. */
    private FactSubject named(FactSubject subject, Carrier carrier) {
        if (subject == null) {
            return null;
        }
        Carrier had = atomCarriers.putIfAbsent(subject, carrier);
        if (had != null && !had.equals(carrier)) {
            throw new OneTermTwoKinds("atom `" + subject.rendered() + "` is " + had
                    + " and " + carrier);
        }
        return subject;
    }

    /**
     * The order {@code atom}'s values are counted on, or null where this did not name it.
     *
     * <p>What a reader holding values of the atom holds them on: a value of a date is a date, and a
     * remainder or a size is a whole number, whatever the arithmetic around either reads alike.
     */
    Carrier carrierOf(FactSubject atom) {
        return atomCarriers.get(atom);
    }

    /**
     * The order the values of a numeric type are counted on, which is where how they are spaced is
     * read from.
     *
     * <p>The carrier's answer, which is where the spacing of every order this language has is
     * written. An atom cannot be named without one, so a spacing decided here from whichever of two
     * scalars a type reaches would leave every other counted carrier out of the domain rather than
     * in it.
     */
    Carrier carrierOf(Type t) {
        Carrier carrier = Carrier.ofValue(t, declarations());
        if (carrier == null || !carrier.counts()) {
            throw new IllegalStateException("not a number the domain carries: " + Type.show(t));
        }
        return carrier;
    }

    /** What the type of every atom {@code f} is written over says of its values — its spacing and
     * where its order stops — for the domain to record as one. Every one of them was named here, so
     * one that is not is a form built somewhere this cannot answer for. */
    Map<FactSubject, NumberSpace> spacesOf(LinearForm<FactSubject> f) {
        return spacesOfAtoms(f.coefs().keySet());
    }

    /** The space of {@code atom}, or nothing where no form was ever written over it: a place a
     *  closure was handed and never read is one no form names. */
    Map<FactSubject, NumberSpace> spacesOfIfNamed(FactSubject atom) {
        Carrier carrier = atomCarriers.get(atom);
        return carrier == null ? Map.of() : Map.of(atom, spaceOf(atom, carrier));
    }

    private Map<FactSubject, NumberSpace> spacesOfAtoms(Set<FactSubject> atoms) {
        Map<FactSubject, NumberSpace> out = new HashMap<>();
        for (FactSubject atom : atoms) {
            Carrier carrier = atomCarriers.get(atom);
            if (carrier == null) {
                throw new IllegalStateException("atom `" + atom.rendered() + "` was not named here");
            }
            out.put(atom, spaceOf(atom, carrier));
        }
        return out;
    }

    /**
     * What the domain is told of the values of {@code atom}: its carrier's space, except for an
     * exact total, which is a number the type of the call answering it may not hold and so has
     * the spacing of the type and no end.
     *
     * <p>No end is said of it because none is known to the domain, which is less than saying it
     * has none: an exact total is not unbounded as a claim, and no reader may take it for one. It
     * is what keeps every law over exact totals true of the totals themselves, whether or not the
     * call over them answers.
     */
    private static NumberSpace spaceOf(FactSubject atom, Carrier carrier) {
        return atom.identity().shape() == Term.Shape.EXACT_TOTAL
                ? NumberSpace.spacedOnly(carrier.spacing()) : carrier.space();
    }

    /** An expression's canonical key: a location names itself, and everything else is read
     * structurally. */
    Term bodyKey(Core e, Denotations at) {
        return termKey(e, at, new HashMap<>(), 0, Leaf.SYMBOLIC);
    }

    /** The identity a fact about {@code e} is filed under: the same algebra, taking an atom of its
     * own where the grammar runs out rather than answering nothing. */
    private Term identityOf(Core e, Denotations at) {
        return termKey(e, at, new HashMap<>(), 0, Leaf.AN_EVALUATION);
    }

    /**
     * The subject a fact about {@code e} is about: the atom where the numeric domain carries one, and
     * the canonical key of the expression otherwise.
     *
     * <p>One place answers it. Three readers worked the same fallback out for themselves, and a
     * reader that decides for itself which of the two a value is named by is a reader that can decide
     * it differently from the one beside it.
     */
    FactSubject subjectOf(Core e, Denotations at) {
        return FactSubject.of(identityOf(e, at));
    }

    /**
     * Which arithmetic the value at {@code e} is, or null where it is arithmetic this does not read.
     *
     * <p>One reading of that question, whatever surface the value arrived on. An expression written
     * as an operator, a call to the library's function form of one, and a name an arm bound to the
     * number a library operation answered as a case all reach the same meaning, so a term, an atom
     * and a recipe are built off one answer rather than off three readings of three shapes (#959).
     *
     * <p>An arm's binding is answered from the environment, which is where a binder's meaning is
     * (ADR-0106): the arm decided which case it opened and wrote what that case carries down, and
     * this reads it rather than working the match out again from here.
     */
    Computed numericMeaningOf(Core e, Denotations at) {
        return numericMeaningOf(e, e.type(), at);
    }

    /**
     * The same, where the value being asked about is not {@code e}'s own but the one a case of it
     * carries.
     *
     * <p>{@code answered} is which of the two: an operation stating its arithmetic answers it
     * directly or as one case of a union ({@link NumericResult.Answered}), and reading the row only
     * at the first left a divide unreadable at the call and readable at the arm that opens it. Which
     * is right for what an arm binds and wrong for a reader standing where the call is — the same
     * arithmetic, asked before there is an arm.
     */
    Computed numericMeaningOf(Core standing, Type answered, Denotations at) {
        Core e = Core.withoutStanding(standing);
        if (e instanceof Core.Read read) {
            return at.numericOf(read.binding());
        }
        // The table, of a call, whatever the row says it computes. Asked through `asOperator`
        // instead, this read the rows that are operators and no others — so a row the library was
        // answered for was a row this could not see, which is the silence the table exists to
        // remove. `asOperator` still writes a call as the operator it stands for, which is what
        // names the value; what it computes is answered here.
        NumericResult<DeclaredArgument> result = DischargeRules.numericResult(operationOf(e));
        NumericMeaning computed = result != null && answersIn(result, answered)
                ? computedBy(result, argsOf(e), answered) : null;
        if (computed != null) {
            return Computed.in(computed, at);
        }
        Computed whole = aWholeNumberOfAQuotient(e, at);
        if (whole != null) {
            return whole;
        }
        // An operator answers a number, and the domain carries the numbers on a carrier. Exact
        // division answers one that is on none — a Rational is a number and no position holds one
        // (ADR-0116) — so there is no atom for it to be about and no meaning to give. Asked of the
        // carrier, which is what every other reader here asks, rather than of the operator: the rule
        // is about what the operation answers with and not about which sign was written.
        if (e instanceof Core.Binary b && b.op().answersANumber() && carriesANumber(b.type())) {
            return new Computed(new NumericMeaning.Operator(b.op(), b.left(), b.right()), at);
        }
        return null;
    }

    /**
     * {@code e} as a quotient rounded to a scale of nought, where it rounds the exact quotient
     * {@code /} answers to a whole number — or null where it is no such rounding.
     *
     * <p>The quotient has no meaning of its own here: a Rational is on no carrier and nothing is
     * named of one. Rounded to a whole number it is a value of the narrowing's carrier, and every way
     * of rounding lands it on one of the two whole numbers the exact quotient lies between, which is
     * what a quotient rounded to a scale is at the scale nought.
     *
     * <p>The quotient is read through the names it was given ({@link #given}), and its dividend and
     * divisor where it was written.
     */
    private Computed aWholeNumberOfAQuotient(Core e, Denotations at) {
        AnOperationApplied applied = AnOperationApplied.of(e);
        BoundOperationFact.RoundsToAStep rounds = applied == null ? null
                : DefaultBoundOperationFacts.get().roundsToAWholeNumber(applied.operation());
        Core value = rounds == null ? null : applied.argument(rounds.value());
        Given rounded = value == null ? null : given(value, at);
        if (rounded == null
                || !(Core.withoutStanding(rounded.value()) instanceof Core.Binary quotient)
                || quotient.op() != BinOp.DIV) {
            return null;
        }
        return new Computed(new NumericMeaning.RoundedQuotient(quotient.left(), quotient.right(),
                new Core.Int(0, Type.INT, e.pos()), applied.argument(rounds.mode())), rounded.at());
    }

    /** Whether {@code result} says the operation answers a value of {@code answered}: its own, or
     * the one the case carrying that type holds. */
    private static boolean answersIn(NumericResult<DeclaredArgument> result, Type answered) {
        return result.at() instanceof NumericResult.Answered.Directly
                || (result.at() instanceof NumericResult.Answered.InTheCaseCarrying(Type carried)
                        && carried.equals(answered));
    }

    /**
     * The number {@code result} says a call handing over {@code args} computes, where it answers it
     * as a value of {@code answered}.
     *
     * <p>The one place a row is turned into a meaning. Which arithmetic a row states does not depend
     * on where the operation answers it — a row is a pair of those two answers and every pair of
     * them is writable — so a reader that made the meaning itself would be a reader that had to be
     * told about the next pair. Both the call read where it stands and the arm that opens a case
     * come through here, which is what keeps one value from being two meanings depending on which
     * of the two reached it.
     *
     * <p>Null where {@code answered} is on no carrier. A row states what is computed of exact
     * values, which a {@code Rational} has though nothing counts one; a meaning is a number on a
     * carrier, and giving one to a number with none is what made a measure and a discharge read
     * one comparison two ways. Asked here, where the row is turned into a meaning, so that no
     * reader of a row needs telling.
     */
    NumericMeaning computedBy(NumericResult<DeclaredArgument> result, List<Core> args,
                              Type answered) {
        if (!carriesANumber(answered)) {
            return null;
        }
        return NumericMeanings.of(result.computes(), args);
    }

    /**
     * What the value {@code meaning} computes is about, where a case of {@code scrutinee} opened it.
     *
     * <p>Named by the arithmetic it is, or by the case it arrived at. An operation whose value case
     * carries what an operator computes is the first: where the operation answers a sum as one case
     * of a union, that case carries the very value {@code a + b} is. So is the truncating quotient,
     * which is named by the divide it is — the {@code /} operator answers an exact quotient, and an
     * exact quotient is on no carrier and makes no term at all (ADR-0116), so that identity is this
     * quotient's alone. A remainder and a quotient rounded to a scale are the other: no arithmetic
     * names them, so what they are is the value that case opens out of that call, and naming them by
     * the call itself would file the union and the number it carries under one key.
     */
    FactSubject subjectOpenedAs(NumericMeaning meaning, Type carried, Core scrutinee,
                                Denotations at) {
        Term key = openedKey(meaning, carried, scrutinee, at);
        return key == null ? null : FactSubject.of(key);
    }

    /** The arithmetic written as an operator, as an identity. */
    private Term written(BinOp op, Core left, Core right, Denotations at) {
        Term over = identityOf(left, at);
        Term by = identityOf(right, at);
        return over == null || by == null ? null : interned.operator(op, over, by);
    }

    /**
     * What the value one case opens is filed under, as a term.
     *
     * <p>Built with an atom of its own where the grammar runs out, as every identity is: what is
     * wanted is which value a fact is about, and a value the symbolic reader cannot read is still
     * one value. The symbolic reading of an arm's binding is the place it is, and is not this
     * ({@link PathEngine}).
     */
    private Term openedKey(NumericMeaning meaning, Type carried, Core scrutinee, Denotations at) {
        return switch (meaning) {
            // The truncating quotient of two values, which is what the operation computes and what
            // the arm's binding is. Spelled as a divide, and the exact quotient the `/` operator
            // answers makes no term at all — a Rational is on no carrier, so nothing is named of one
            // (ADR-0116) — so this identity is the truncating quotient's alone.
            case NumericMeaning.TruncatingQuotient(Core dividend, Core divisor) ->
                    written(BinOp.DIV, dividend, divisor, at);
            case NumericMeaning.Operator(BinOp op, Core left, Core right) ->
                    written(op, left, right, at);
            case NumericMeaning.TruncatingRemainder _, NumericMeaning.RoundedQuotient _ -> {
                Term of = identityOf(scrutinee, at);
                yield of == null ? null : interned.opened(of, carried);
            }
        };
    }

    /**
     * The subject the place {@code binding} is: what a fact about a binding nothing else names is
     * about.
     *
     * <p>Here because identity is built here and nowhere else. {@link Denotations} records what each
     * binding's subject is and is handed it; asked to work it out from what the binding denotes, it
     * would be a second authority on which value something is, and the two would answer differently
     * the moment a binding names a value that is not a place.
     */
    FactSubject placeSubject(BindingId binding) {
        return FactSubject.of(placeTerm(binding));
    }

    /** What the term grammar names the place {@code binding} is by: the place it is. Said here for
     * the same reason every other term is. */
    Term placeTerm(BindingId binding) {
        return interned.at(Location.of(binding));
    }

    /**
     * The place {@code path} names under {@code root} — the value itself where the name has no
     * steps.
     *
     * <p>Here because the fields of a chain are read onto a term here and nowhere else. What answers
     * by name is {@link InvariantChecker#seedFields}, and what a walk names is a term; putting the
     * one back on the other is this, so a reader of both does not spell the join itself.
     */
    FactSubject under(FactSubject root, RuleKey path) {
        return root == null ? null
                : FactSubject.of(interned.on(root.identity(), path.steps()));
    }

    /**
     * The subject of what the present optional {@code optional} holds.
     *
     * <p>An optional and what stands under it are two values, so opening one is the only place a
     * {@code match} arm names something other than the value it was given. Which value that is
     * follows from the optional's own — two arms opening one optional open one value — and it is
     * asked here for the same reason every other identity is.
     */
    FactSubject heldBy(FactSubject optional) {
        return optional == null ? null : FactSubject.of(interned.held(optional.identity()));
    }

    /**
     * The subject one evaluation of {@code e} is, read in {@code at} — the same one every time this
     * occurrence is asked about, and one no other occurrence can be given.
     *
     * <p>Kept in a table rather than made afresh, because a subject made twice is two subjects and a
     * fact filed under the first is then about neither. The table is keyed by the node and by the
     * application {@code at} reads it on, which is what an occurrence is here: two writings of one
     * call are two nodes and so two evaluations, which is the answer for a value nothing may share
     * and the safe answer for one that may — and one writing in the body of a function value is
     * worked out once for each value the function is applied to, which are as many values.
     */
    private EvaluationId evaluationIdOf(Core e, Denotations at) {
        if (e == null) {
            return null;
        }
        return applicationOf(at).evaluationOf(asWritten(e),
                node -> new EvaluationId(shapeOf(node), node.pos(), evaluationsNamed++));
    }

    private MadeOnce applicationOf(Denotations at) {
        return at.application() == null ? outsideEveryApplication : at.application();
    }

    /** What {@code place} is, as the one object it is on every reading that comes to it. */
    private MadeOnce theOne(ElementsWrittenOut.Place<Denotations> place) {
        return switch (place) {
            case ElementsWrittenOut.Place.Held<Denotations>(var by, int index) ->
                    applicationOf(by.at()).holding(writtenAs(by), index);
            case ElementsWrittenOut.Place.Applied<Denotations>(var step, var to) ->
                    applicationOf(step.at()).over(writtenAs(step), theOne(to));
            case ElementsWrittenOut.Place.Among<Denotations>(var made, var inside) ->
                    theOne(made).over(writtenAs(made.step()), theOne(inside));
        };
    }

    /** The node {@code stood} was written as, whatever type it stands as. */
    private Core writtenAs(ElementsWrittenOut.Stood<Denotations> stood) {
        return asWritten(Core.withoutStanding(stood.value()));
    }

    /**
     * Records that {@code made} is {@code from} built again — the same evaluation, reached through a
     * tree this check rewrote rather than through the one the author wrote.
     *
     * <p>Held here because which occurrence a node is, is an identity question, and identity has one
     * authority. A reading that replaces a conditional rebuilds every node on the way to it
     * ({@code Core.mapAll} makes a new parent whenever a child changed), so the very same call
     * arrives as a different object in each reading. Left unrecorded, each reading would give it an
     * evaluation of its own, and a fact taken in one would be about nothing in the next.
     *
     * <p>A rebuild is not a second evaluation. Two calls written out are two nodes and never come
     * through here, and one call in the body of a function value is told apart by the application it
     * is read on ({@link MadeOnce}), so what really is evaluated twice stays apart.
     */
    void rebuilt(Core made, Core from) {
        if (made != from) {
            builtFrom.put(made, from);
        }
    }

    /** The node {@code e} was built from, however many rewrites ago — and {@code e} itself where it
     * is the one that was written. */
    Core asWritten(Core e) {
        Core from = e;
        Core next;
        while ((next = builtFrom.get(from)) != null) {
            from = next;
        }
        return from;
    }

    /** What to call an evaluation in a message: the kind of expression it is. */
    private static String shapeOf(Core e) {
        return switch (Core.withoutStanding(e)) {
            case Core.Call _ -> "an answer";
            case Core.Apply _ -> "what a function value answered";
            default -> "a value";
        };
    }

    /**
     * How a value a construction is being given is named where a clause reads it: a location names
     * itself, and a container built from one by an operation the table covers names that
     * construction. Anything else names nothing.
     *
     * <p>What is named. A location is: the seeding writes about locations, so a clause reading one
     * reads something. A container built by an operation the table covers is, since the table is a
     * rule about it. A number the term grammar names is, whatever computes it — the domain carries
     * it, and a clause reading it reads an unknown the guards may or may not have settled. A number
     * that grammar names nothing, such as what a behavior answered, is not. A value of any other kind
     * is named
     * only where a guard on this path spoke about it, since a clause reading it has otherwise nothing
     * to be read against.
     *
     * <p>What is not named is not thereby discharged. Its construction is silent, and the silence is
     * this check's flagging policy rather than a proof: the run-time check stands for the whole of
     * such an invariant. Widening it is a matter of naming more values here.
     */
    FactSubject reportableSite(Core e, Denotations at, Known k) {
        // A value written out is not a site at all. There is nothing to state of `"xyz"` that the
        // text does not already say, so there is no guard an author could add — and this is a rule
        // about what is worth reporting, not about what is known. Asked of the text rather than of
        // which arm a denotation is, since what was written is a fact about the value however it is
        // reached. Kept out of the judgment below rather than answered as "not readable": a written
        // value's key is one a guard naming a literal puts in `spoken` (`x == "xyz"` speaks of both
        // sides), so folded into the judgment it would come back readable through the second half.
        if (writtenValue(e, at) != null) {
            return null;
        }
        FactSubject subject = subjectOf(e, at);
        if (subject == null) {
            return null;
        }
        return intrinsicallyReadable(e, at) || k.speaksOf(subject) ? subject : null;
    }

    /**
     * Whether the check's own semantics make {@code e} something a clause can be read against, before
     * anything a path has said.
     *
     * <p>A place is: the seeding writes about places, whatever their type states. A computed value is
     * where the numeric domain built a form for it or a rule says how it was made. Anything else is
     * not, and stays not until a guard on the path speaks of it — which is the other half of the
     * question and is asked of {@link Known}, not here.
     *
     * <p>Asked of the expression, so a name for it answers the same. That is what makes naming an
     * expression not change what is known of it. And asked of the value as it was made: standing as
     * a value of another enumeration it is another number, and no less one that can be read.
     */
    boolean intrinsicallyReadable(Core e, Denotations at) {
        return isAPlace(e, at) || (bodyKey(e, at) != null
                && (affineOf(Core.withoutStanding(e), at) != null || namedByRule(e, at)));
    }

    /**
     * The canonical key of an expression as a term, or {@code null} when nothing here can be named.
     * Two expressions with one key compute one value, which is the whole of what the fact set knows:
     * a guard and an invariant clause state the same predicate exactly when their calls key alike.
     *
     * <p>A location keys as the location it is, so which value a term is about is the binding it is
     * rooted at. A closure parameter is keyed by where it is bound rather than by its binding, so
     * {@code r -> r.a} and {@code row -> row.a} are one term while a free name inside the closure is
     * still the value it is and so is part of the term. Anything outside this grammar keys as
     * {@code null}, and the clause reading it is left opaque.
     */
    private Term termKey(Core raw, Denotations at, Map<BindingId, Term> bound, int depth,
                         Leaf leaf) {
        long[] counting = COUNTING_WALKS;
        if (counting != null) {
            counting[0]++;
        }
        return naming(raw, at, bound, depth, leaf).term();
    }

    /** Where a test in this package counts the walks this reading started, and null everywhere else.
     *  Beside {@link #FOLLOWED} and for the same reason: what a reading answers says nothing about
     *  how many times it read the tree to answer it, so a reader that goes over an expression once
     *  and a reader that goes over it once per name above it compile alike, and what separates them
     *  has nowhere else to be read. Counted where a walk begins, which is every canonical key
     *  whatever asked for it. */
    static long[] COUNTING_WALKS;

    /** Where a test counts the nodes the walks name, and null everywhere else. A walk counted once
     *  where it begins says nothing of how far it goes, and a reader that names each node once and
     *  one that names every node again below each one it passes start the same walks. */
    static long[] COUNTING_NAMED;

    /** Where a test counts the names a chain read off a construction writes out, and null
     *  everywhere else. A chain read off anything else is the one the interner extends, and writes
     *  out none. */
    static long[] COUNTING_READ_OFF;

    /**
     * What a walk over an expression does where the term grammar runs out.
     *
     * <p>Two readings, one walk. The symbolic domain wants to know whether it can read a value's
     * structure, and an answer of "no" is what leaves a clause over it opaque. Asking what a fact
     * about that value would be filed under is a different question with a different right answer:
     * the value is still one value, and it takes an atom equal to itself and to nothing else. Written
     * as two walks they would be two structural rules to keep agreeing, which is what a second
     * identity algebra would have been.
     */
    enum Leaf {
        /** Runs out: the shape has no term, and neither has anything built from it. */
        SYMBOLIC,
        /** Takes an atom of its own, so that what is built over it composes. */
        AN_EVALUATION
    }

    /** {@code c}'s arguments, with a size call's container peeled back to the one whose size it is.
     * Only where an identity is being built: what the symbolic reader keys a size as is its own
     * question, and answering it here would move a key nothing asked to be moved. */
    private List<Core> sizedOver(Core.PreservedCall c, Leaf leaf) {
        Core container = leaf == Leaf.AN_EVALUATION ? DischargeRules.sizeArgOf(c) : null;
        return container == null ? c.args() : List.of(DischargeRules.sizeSource(container));
    }

    /** The naming to answer with where the grammar runs out, which is nothing or the evaluation
     * itself. */
    private Naming ranOut(Core raw, Denotations at, Leaf leaf, Naming absent) {
        return leaf == Leaf.AN_EVALUATION
                ? new Naming.Named(interned.evaluated(evaluationIdOf(raw, at))) : absent;
    }

    /**
     * What {@code raw} is called, or why it is called nothing.
     *
     * <p>Exhaustive over {@link Core} and carrying no default: a shape added to the language is a
     * compile error here rather than a value the check silently has nothing to say about. Which is
     * what the shapes below were — a call this reading kept standing fell through to nothing, so a
     * construction over one was left to the run-time check while the same construction over the same
     * helper expanded into the body was reported (#722).
     *
     * <p>A value is named by what computes it, where what computes it is a function of named parts.
     * So the parts decide most of this, and what decides the rest is what is being called: a module's
     * own helper is pure, the language's own operations are, and what an injected behavior answers is
     * not. That a call is still standing here is not one of the questions — whether a helper was
     * expanded into this body is a fact about the reading, not about the value it answers.
     */
    private Naming naming(Core raw, Denotations at, Map<BindingId, Term> bound, int depth,
                          Leaf leaf) {
        Naming named = namingOf(raw, at, bound, depth, leaf);
        if (named instanceof Naming.Named it) {
            orderOfTheValue(it.term(), raw.type());
        }
        return named;
    }

    /**
     * Files the order the value {@code term} names is counted on, as the type of the expression it
     * was named from says.
     *
     * <p>Of every term and not only the ones taking an atom: an operation answers a type of its own,
     * which is not the type of what it was given. {@code Decimal.fromInt} takes a whole number and
     * answers a decimal, {@code Decimal.toInt} the other way about, and a reader asking what a
     * product of two of them may come to has to ask the product and not guess it from the two.
     * Two types for one term are not one order, so the term is filed as having none.
     */
    private void orderOfTheValue(Term term, Type type) {
        Carrier carrier = type == null ? null : countedOrderOf(type);
        if (carrier == null) {
            return;
        }
        Carrier had = termCarriers.putIfAbsent(term, carrier);
        if (had != null && !had.equals(carrier)) {
            termsOfTwoOrders.add(term);
        }
    }

    /** The order the value {@code term} names is counted on, or null where it is not known or the
     *  term was met on two. */
    Carrier carrierOfTerm(Term term) {
        if (termsOfTwoOrders.contains(term)) {
            return null;
        }
        Carrier carrier = termCarriers.get(term);
        return carrier != null ? carrier : atomCarriers.get(FactSubject.of(term));
    }

    /** The order each type is counted on, asked of the declarations once: every term named asks
     *  it of the type of the expression it came from, and the types met are few. */
    private final Map<Type, Optional<Carrier>> countedOrders = new HashMap<>();

    /** The order {@code type} is counted on, or null where its values are not counted. */
    private Carrier countedOrderOf(Type type) {
        Optional<Carrier> known = countedOrders.get(type);
        if (known == null) {
            known = Optional.ofNullable(Carrier.ofValue(type, declarations()))
                    .filter(Carrier::counts);
            countedOrders.put(type, known);
        }
        return known.orElse(null);
    }

    private final Map<Term, Carrier> termCarriers = new HashMap<>();
    private final Set<Term> termsOfTwoOrders = new HashSet<>();

    private Naming namingOf(Core raw, Denotations at, Map<BindingId, Term> bound, int depth,
                            Leaf leaf) {
        long[] counting = COUNTING_NAMED;
        if (counting != null) {
            counting[0]++;
        }
        // A list written with no elements has no element to say its type, and is the empty list of
        // whatever it stands as — asked before what it stands as is taken off. What the library
        // works out over none of them, a sum or a product, is a number of that element type, and
        // two of them are two values.
        if (Core.withoutStanding(raw) instanceof Core.ListLit l && l.elements().isEmpty()) {
            return new Naming.Named(interned.emptyList(raw.type()));
        }
        Core e = asOperator(raw);
        BindingId root = rootBinding(e);
        if (root != null) {
            Term here = bound.get(root);
            if (here != null && leaf == Leaf.AN_EVALUATION && here.shape() == Term.Shape.BUILT) {
                return new Naming.Named(readOff(here, stepsAlong(e).steps()));
            }
            return here != null ? new Naming.Named(interned.on(here, stepsAlong(e).steps()))
                    : Naming.of(pathKey(e, at, leaf), Naming.Reason.A_BINDING_STANDS_FOR_NOTHING);
        }
        return switch (e) {
            // A field read off a record built right there is what the record was given for it: the
            // record is named as the construction it is, and its steps read off that.
            case Core.FieldAccess _, Core.FieldProjection _
                    when leaf == Leaf.AN_EVALUATION
                            && stepsAlong(e) instanceof Steps(Core head, FieldPath steps)
                            && Core.withoutStanding(head) instanceof Core.Construct built ->
                    named(naming(built, at, bound, depth, leaf), record -> readOff(record, steps));
            case Core.Read _, Core.FieldAccess _, Core.FieldProjection _ ->
                    Naming.of(pathKey(e, at, leaf), Naming.Reason.A_BINDING_STANDS_FOR_NOTHING);
            case Core.Int i -> new Naming.Named(interned.written(i.value()));
            case Core.Decimal d -> new Naming.Named(interned.written(d.value()));
            case Core.Str str -> new Naming.Named(interned.written(str.value()));
            case Core.Bool b -> new Naming.Named(interned.written(b.value()));
            // Named as the construction it is written as, which is the term two writings of one
            // date already shared when this arrived here as a call. The text alone would be the term
            // the string of it has, and a `Date` is not the text of one.
            case Core.Temporal t -> new Naming.Named(interned.called(
                    ValueName.Stdlib.namespace(t.kind().shown()),
                    List.of(interned.written(t.text()))));
            case Core.UnitValue u -> new Naming.Named(interned.unit(u.data()));
            // A build of a value is named as the value is: what it comes to does not turn on where
            // it is built, so it is named once, from the template, in the environment a template
            // is read in.
            case Core.MaterialisedValue m -> {
                Core template = templates.bodyOf(m);
                Map<Core, Naming> named = namedTemplates.computeIfAbsent(leaf,
                        _ -> new IdentityHashMap<>());
                Naming known = named.get(template);
                if (known == null) {
                    known = naming(template, insideATemplate, new HashMap<>(), 0, leaf);
                    named.put(template, known);
                }
                yield known;
            }
            case Core.Neg n -> over(List.of(n.operand()), at, bound, depth, leaf,
                    ps -> interned.negated(ps.get(0)));
            case Core.Binary b -> binary(b, at, bound, depth, leaf);
            case Core.ListLit l -> over(l.elements(), at, bound, depth, leaf, interned::list);
            case Core.Tuple t -> over(t.elements(), at, bound, depth, leaf, interned::tuple);
            case Core.TupleGet g -> over(List.of(g.tuple()), at, bound, depth, leaf,
                    ps -> interned.part(ps.get(0), g.index()));
            case Core.If iff -> over(List.of(iff.cond(), iff.then(), iff.els()), at, bound, depth, leaf,
                    ps -> interned.choice(ps.get(0), ps.get(1), ps.get(2)));
            case Core.OptionSome s -> over(List.of(s.value()), at, bound, depth, leaf,
                    ps -> interned.some(ps.get(0)));
            case Core.OptionNone none -> new Naming.Named(interned.none(none.type()));
            // A value is the value it is whatever type it stands as.
            case Core.Widen w -> naming(w.value(), at, bound, depth, leaf);
            case Core.Block b -> {
                List<Core.Binder> params = b.params();
                for (int i = 0; i < params.size(); i++) {
                    bound.put(params.get(i).binding(), interned.bound(depth, i));
                }
                Naming result = named(naming(b.body(), at, bound, depth + 1, leaf),
                        body -> interned.closure(params.size(), body));
                params.forEach(p -> bound.remove(p.binding()));
                yield result;
            }
            // A binding is named by what its body is named, read inside it. What a name means is the
            // environment's answer (ADR-0106), and {@link #inside} is where that is settled — so
            // `id(lo)`, which an expansion leaves as a binding over a read of it, is the term `lo`
            // is, and a rule written through a helper is about the position the same rule written
            // out is about.
            //
            // Named as a shape of its own instead, the binding was a term nothing else equalled:
            // the very defect the environment already avoids one level down (#676), reappearing
            // where the expression is named rather than where the fact is filed. The parameter's
            // reads went through the de Bruijn map below, which is what a closure needs — a lambda's
            // parameter stands for no value — and what a binding does not.
            case Core.LetIn li -> {
                // Two environments, because they answer two questions. What a name denotes is the
                // environment's ({@link #inside}, ADR-0106), and the body is read inside it. What a
                // name is called is this walk's own, and a binder is called what it was given —
                // read under the names in scope here, so a closure's parameter keeps the index it
                // was bound at. Entered in the first alone, `x -> let y = x in y` lost `x`'s place
                // in the closure and stopped being the term `x -> x` is.
                Naming value = naming(li.value(), at, bound, depth, leaf);
                if (value instanceof Naming.Unnamed absent) {
                    yield absent;
                }
                BindingId binder = li.binder().binding();
                bound.put(binder, value.term());
                Naming result = naming(li.body(), inside(li, at), bound, depth, leaf);
                bound.remove(binder);
                yield result;
            }
            // A construction is a pure function of its fields, and a closure that builds one is what a
            // mapping usually is. The fields are held in declaration order, so two sites writing them
            // in different orders — or one of them through a spread — write one term.
            case Core.Construct nd -> over(nd.values().stream().map(Core.FieldValue::value).toList(),
                    at, bound, depth, leaf,
                    ps -> interned.built(nd.typeName(),
                            nd.values().stream().map(Core.FieldValue::field).toList(), ps));
            case Core.Match m -> {
                List<Naming> answers = new ArrayList<>();
                for (Core.Case arm : m.cases()) {
                    if (arm.binder() == null) {
                        answers.add(naming(arm.body(), at, bound, depth + 1, leaf));
                        continue;
                    }
                    BindingId binder = arm.binder().binding();
                    bound.put(binder, interned.bound(depth, 0));
                    answers.add(naming(arm.body(), at, bound, depth + 1, leaf));
                    bound.remove(binder);
                }
                Naming scrutinee = naming(m.scrutinee(), at, bound, depth, leaf);
                yield joined(scrutinee, answers,
                        parts -> interned.matched(parts.get(0),
                                m.cases().stream().map(Core.Case::caseTypes).toList(),
                                parts.subList(1, parts.size())));
            }
            case Core.IfConstructed ic -> {
                Naming built = naming(ic.construct(), at, bound, depth, leaf);
                BindingId binder = ic.binder().binding();
                bound.put(binder, interned.bound(depth, 0));
                List<Naming> answers = new ArrayList<>();
                answers.add(naming(ic.then(), at, bound, depth + 1, leaf));
                bound.remove(binder);
                for (Core.ElseArm arm : ic.els()) {
                    answers.add(naming(arm.body(), at, bound, depth, leaf));
                }
                yield joined(built, answers,
                        parts -> interned.attempted(parts.get(0),
                                ic.els().stream().map(arm -> arm.clause().orElse("")).toList(),
                                parts.subList(1, parts.size())));
            }
            // What the language's own operations answer, and what a module's own helper answers, are
            // functions of what they were given: the first because the language defines them, the
            // second because a helper is pure (spec §fn-rules). What an injected behavior answers is
            // neither, and a call to one is named by nothing.
            // A size is keyed over the container it is really the size of. An operation that answers
            // exactly as many as it was given does not change the number, which the discharge table
            // states as a relation between the two values (`Cardinality.SAME`) rather than as
            // something this check happens to follow — so it is an equality identity may read.
            case Core.PreservedCall c -> AnOperationApplied.asTheOperationItAgreesWith(c)
                    instanceof AnOperationApplied joined
                    ? over(joined.args(), at, bound, depth, leaf,
                            ps -> interned.called(joined.operation(), ps))
                    : over(sizedOver(c, leaf), at, bound, depth, leaf,
                            ps -> calledUnder(c.settled(), c.operation(), ps));
            case Core.Call c -> switch (c.fn()) {
                case Core.Reached reached -> switch (answersOf(reached.denotes())) {
                    case Naming.OfAName.AnswersNothing none ->
                            ranOut(raw, at, leaf, new Naming.Opaque(none.reason()));
                    case Naming.OfAName.Answers _ -> over(c.args(), at, bound, depth, leaf,
                            ps -> calledUnder(c.settlement() instanceof Core.CallSettlement.AtKernel(
                                    var _, Core.KernelFact fact) ? fact
                                    : Core.KernelFact.None.INSTANCE, reached.denotes(), ps));
                };
                // A walk this compiler minted for a shape the backend lowers as a whole. The reading
                // this check is given keeps no such call, so one arriving is a pass having run over a
                // tree it was not written for rather than a value nothing can be said of.
                case Core.Emitted emitted ->
                        ranOut(raw, at, leaf, unsupported(emitted.rendered()));
            };
            case Core.Apply _ -> ranOut(raw, at, leaf,
                    new Naming.Opaque(Naming.Reason.A_FUNCTION_VALUE_WAS_APPLIED));
            case Core.Unreachable _ -> new Naming.Opaque(Naming.Reason.NOTHING_IS_ANSWERED);
        };
    }

    /**
     * Whether {@code callee} answers a value two writings of a call to it share.
     *
     * <p>Asked of what the name was resolved to and of nothing else. A module's own helper is pure
     * and total, a value definition's body obeys a helper's rules, and the language's own operations
     * are what the language says they are — so a call to any of them answers one value wherever it is
     * written with the same arguments. Whether the reading this check is given expanded that helper
     * into the body is a fact about the reading and not about the value, which is why it is not asked
     * here: a helper that recurses is left standing and a helper that does not is expanded, and the
     * two answer the same question about the same call.
     *
     * <p>What a behavior answered is named by nothing (spec §invariant-discharge-terms). An injected
     * one could not be: its implementation is outside the language and may read the outside world, so
     * two asks are two answers. What is applied through a binding is the same — the binding may hold
     * an injected behavior, and what it holds is not a question about the name.
     */
    private Naming.OfAName answersOf(ValueName callee) {
        return switch (callee) {
            case ValueName.Behavior _ ->
                    new Naming.OfAName.AnswersNothing(Naming.Reason.A_BEHAVIOR_ANSWERED);
            case ValueName.Local _ ->
                    new Naming.OfAName.AnswersNothing(Naming.Reason.A_FUNCTION_VALUE_WAS_APPLIED);
            case ValueName.Helper _, ValueName.Stdlib _, ValueName.Builtin _, ValueName.OfType _ ->
                    new Naming.OfAName.Answers();
        };
    }

    /** A shape this has no term for, recorded where a test can read that it happened. */
    private Naming unsupported(String form) {
        List<String> watching = reading == Of.THE_DISCHARGE_TREE ? UNSUPPORTED : null;
        if (watching != null) {
            watching.add(form);
        }
        return new Naming.Unsupported(form);
    }

    /** {@code made} of what {@code first} and {@code rest} name, or the first of them that names
     * nothing. */
    private Naming joined(Naming first, List<Naming> rest,
                          java.util.function.Function<List<Term>, Term> made) {
        List<Term> terms = new ArrayList<>();
        if (first instanceof Naming.Unnamed absent) {
            return absent;
        }
        terms.add(first.term());
        for (Naming one : rest) {
            if (one instanceof Naming.Unnamed absent) {
                return absent;
            }
            terms.add(one.term());
        }
        return new Naming.Named(made.apply(terms));
    }

    /** {@code made} of what {@code naming} names, or why it names nothing. */
    private Naming named(Naming naming, java.util.function.UnaryOperator<Term> made) {
        return naming instanceof Naming.Unnamed absent ? absent
                : new Naming.Named(made.apply(naming.term()));
    }

    /**
     * The call of {@code operation} over {@code args}, where the checker settled {@code fact} about
     * it. One that orders the elements of a list by an enumeration's declaration is handed the
     * places they take there ({@link Term.Shape#PLACED}), as a comparison on it is of its sides'.
     */
    private Term calledUnder(Core.KernelFact fact, ValueName operation, List<Term> args) {
        TypeSymbol order = fact instanceof Core.KernelFact.OrderingSubject ordered
                ? Ordering.enumerationOf(ordered.ordering()) : null;
        if (order == null) {
            return interned.called(operation, args);
        }
        // The list is the last each of them takes, after the key where there is one.
        List<Term> placed = new ArrayList<>(args);
        placed.add(interned.placed(order, placed.removeLast()));
        return interned.called(operation, placed);
    }

    /**
     * What a binary is named by: what the comparison it is states, or the operator over its two
     * operands.
     *
     * <p>Recognised here, where the node is. A comparison of two values is named by what it placed
     * ({@link ComparisonClaim#canonical}), so the six ways to write one come to what they state and
     * two clauses comparing the same two values meet as one term. Handed the
     * operator instead, what a comparison states would be read a second time below the point where
     * it was already settled. What is left is an operator the interner takes as written.
     *
     * <p>One on the order of an enumeration is of the places its sides take there
     * ({@link Term.Shape#PLACED}), so that what is above what in one is no answer about another.
     */
    private Naming binary(Core.Binary b, Denotations at, Map<BindingId, Term> bound, int depth,
                          Leaf leaf) {
        List<Core> sides = List.of(b.left(), b.right());
        ComparisonClaim placed = Comparison.of(b).map(Comparison::claim).orElse(null);
        if (placed != null) {
            TypeSymbol order = Ordering.enumerationOf(b.ordering());
            return over(sides, at, bound, depth, leaf, ps -> comparisonTerm(placed, order == null
                    ? ps : ps.stream().map(side -> interned.placed(order, side)).toList()));
        }
        if (leaf == Leaf.AN_EVALUATION) {
            return over(sides, at, bound, depth, leaf, ps -> joinedText(b, ps));
        }
        return over(sides, at, bound, depth, leaf, ps -> operatorTerm(b, ps));
    }

    /**
     * Two texts joined: the text they come to where both sides are written texts, and the operator
     * over them otherwise — as every operator but a join is.
     *
     * <p>Built into the term, where a number a term comes to is read off it ({@link
     * Term#foldedWholeNumber}), because a text is filed under what it is: a rule about a string is
     * a rule about one text, and {@code "J" ++ "P"} is the text {@code "JP"} is. Asked of the terms
     * the sides already are — a name is what it was entered as — so a chain of names is joined a
     * link at a time and never followed again from its head. What joining comes to is {@link
     * ConstantAlgebra}'s, which the fold asks as well.
     */
    private Term joinedText(Core.Binary b, List<Term> sides) {
        String left = sides.get(0).writtenText();
        String right = sides.get(1).writtenText();
        if (b.op() == BinOp.CONCAT && left != null && right != null
                && ConstantAlgebra.binary(b.op(), left, right).orElse(null) instanceof String text) {
            return interned.written(text);
        }
        return operatorTerm(b, sides);
    }

    /** The term a comparison is: what the claim says it states, over the terms its two sides are. */
    private Term comparisonTerm(ComparisonClaim placed, List<Term> sides) {
        return interned.comparison(placed.canonical(sides.get(0), sides.get(1)));
    }

    /** The term a binary that placed no comparison is: the operator it was written with, over the
     * terms its two operands are — except a join, which is the call of the operation it is
     * ({@link AnOperationApplied}), so that {@code a ++ b} and {@code List.append(a, b)} are one
     * term and what either is, is said of both. */
    private Term operatorTerm(Core.Binary b, List<Term> sides) {
        if (b.op() == BinOp.CONCAT && AnOperationApplied.of(b) instanceof AnOperationApplied joined) {
            return interned.called(joined.operation(), sides);
        }
        return interned.operator(b.op(), sides.get(0), sides.get(1));
    }

    /** {@code made} of the terms {@code parts} are, or null where any of them is named by nothing. */
    private Naming over(List<Core> parts, Denotations at, Map<BindingId, Term> bound, int depth,
                        Leaf leaf, java.util.function.Function<List<Term>, Term> made) {
        List<Term> terms = new ArrayList<>();
        for (Core part : parts) {
            Naming one = naming(part, at, bound, depth, leaf);
            if (one instanceof Naming.Unnamed absent) {
                return absent;
            }
            terms.add(one.term());
        }
        return new Naming.Named(made.apply(terms));
    }

    /** The binding at the head of a {@code x}/{@code x.a.b} chain, or {@code null} if {@code e} is not
     * one. */
    static BindingId rootBinding(Core e) {
        return switch (Core.withoutStanding(e)) {
            case Core.Read r -> r.binding();
            case Core.FieldAccess fa -> rootBinding(fa.target());
            case Core.FieldProjection p -> rootBinding(p.base());
            default -> null;
        };
    }

    /** What a chain reads its names off, and the names along it that are steps. */
    private record Steps(Core head, FieldPath steps) {}

    /**
     * What a {@code x.a.b} chain reads its names off, or {@code e} itself where it is no chain, with
     * the names that are steps of a value — the rule {@link #subjectKey} reads a chain by, so a
     * chain named off what its head is and the same chain filed under its head's subject are one
     * term: a newtype's own {@code value} is the value under the name and no step ({@link
     * Location#isStep}).
     */
    private Steps stepsAlong(Core standing) {
        return switch (Core.withoutStanding(standing)) {
            case Core.FieldAccess fa -> {
                Steps under = stepsAlong(fa.target());
                yield Location.isStep(fa.target().type(), fa.field(), newtypes())
                        ? new Steps(under.head(), under.steps().then(fa.field())) : under;
            }
            case Core.FieldProjection p -> {
                Steps under = stepsAlong(p.base());
                yield new Steps(under.head(), under.steps().then(stepsOf(p)));
            }
            case Core other -> new Steps(other, FieldPath.NONE);
        };
    }

    /**
     * The key of a chain rooted at a binding: what the binding at its head is about, with the fields
     * read from it.
     *
     * <p>Which value the head is, is the walk's answer and not this one's. A binding is entered with
     * the subject facts about it are filed under ({@link Denotations.Means}), and reading it back is
     * all that happens here — where working it out again from what the binding denotes was a second
     * authority on identity, and one that cannot answer for a binding that names a value the grammar
     * has no term for. That is what a {@code match} arm needs: the value it opens is the one the
     * scrutinee already is, and a reading that derives identity from how the binding was introduced
     * has no way to say so.
     *
     * <p>Asked of the identity reading only. What the term grammar can name without taking an atom
     * is a different question with a different answer — a call to a behavior is named by nothing —
     * and {@link Leaf#SYMBOLIC} is where it is asked, so that reading still works from what the
     * binding denotes.
     *
     * <p>A newtype's {@code .value} is the same value as the newtype, which is {@link Location}'s
     * rule and is read here of any subject, so a value keyed one way through a binding and the other
     * way through a field is one value.
     */
    Term pathKey(Core e, Denotations at, Leaf leaf) {
        if (leaf == Leaf.AN_EVALUATION) {
            return subjectKey(e, at);
        }
        Location located = locationOf(e, at);
        return located != null ? interned.at(located) : keyOfNowhere(e, at);
    }

    /**
     * The subject of a chain: what its head was entered as, with the fields read off it.
     *
     * <p>A head nothing entered is a value this reading knows nothing about, and it takes an atom of
     * its own — the same answer a shape outside the grammar gets, for the same reason.
     *
     * <p>Always answers. Every value has an identity, whether or not anything can be said about it,
     * so there is no reading here that comes back with nothing and no step that has to allow for one.
     * The reading beside this one does — what the term grammar can name runs out, and says so with
     * {@code null} — and the two are not the same question.
     */
    private Term subjectKey(Core standing, Denotations at) {
        Core e = Core.withoutStanding(standing);
        return switch (e) {
            case Core.Read r -> {
                FactSubject subject = at.subject(r.binding());
                yield subject != null ? subject.identity()
                        : interned.evaluated(evaluationIdOf(e, at));
            }
            case Core.FieldAccess fa ->
                    Location.isStep(fa.target().type(), fa.field(), newtypes())
                            ? readOff(subjectKey(fa.target(), at), FieldPath.NONE.then(fa.field()))
                            : subjectKey(fa.target(), at);
            // The rule above taken a name at a time, along the names rather than down the stack.
            // The steps are read off together: a term read on by one name and then another is the
            // term read on by both, and building each one between is a term per name.
            case Core.FieldProjection p -> readOff(subjectKey(p.base(), at), stepsOf(p));
            default -> interned.evaluated(evaluationIdOf(e, at));
        };
    }

    /**
     * {@code fields} read off {@code base}, where a field of a construction is what the construction
     * gave it.
     *
     * <p>A record built of written values is those values, so a field read off one is the value
     * written into it: {@code Prefix { p = "JP" }.p} is the text {@code "JP"} is. Only of an
     * identity. What the symbolic reading reads is the chain that was written, and the interner
     * builds the same chain for both, so this stands beside {@link Term.Interner#on} rather than in
     * it.
     */
    private Term readOff(Term base, FieldPath fields) {
        // Most chains are read off a place or a value nothing built here, and those are the chain
        // the interner makes, which a projection's steps are already worked out for.
        if (base.shape() != Term.Shape.BUILT || fields.isEmpty()) {
            return interned.on(base, fields);
        }
        List<String> names = fields.names();
        long[] counting = COUNTING_READ_OFF;
        if (counting != null) {
            counting[0] += names.size();
        }
        Term reached = base;
        int read = 0;
        while (read < names.size()) {
            Term given = reached.givenTo(names.get(read));
            if (given == null) {
                break;
            }
            reached = given;
            read++;
        }
        return read == 0 ? interned.on(base, fields)
                : interned.on(reached, FieldPath.of(names.subList(read, names.size())));
    }

    /** The names of {@code p} that are steps of a position, the first one first: a newtype's own
     *  {@code value} is the value under the name and no step ({@link Location#isStep}). */
    private FieldPath stepsOf(Core.FieldProjection p) {
        return stepsOf(p.base().type(), p.steps());
    }

    /** The same, of the chain {@code steps} read off a value of {@code base}. */
    private FieldPath stepsOf(Type base, Core.FieldProjection.Steps steps) {
        // The names not yet worked out under this base, the nearest to the base on top.
        Deque<Core.FieldProjection.Steps> unread = new ArrayDeque<>();
        FieldPath out = FieldPath.NONE;
        Type from = base;
        for (Core.FieldProjection.Steps at = steps; at != null; at = at.before()) {
            Located held = located.get(at);
            if (held != null && held.base().equals(base)) {
                out = held.steps();
                from = at.last().type();
                break;
            }
            unread.push(at);
        }
        // Each chain worked out here is the one before it with its last name read on, so none of
        // them is a copy of the one before.
        while (!unread.isEmpty()) {
            Core.FieldProjection.Steps next = unread.pop();
            if (Location.isStep(from, next.last().field(), newtypes())) {
                out = out.then(next.last().field());
            }
            located.put(next, new Located(base, out));
            from = next.last().type();
        }
        return out;
    }

    /**
     * Of {@code p} and the projections shorter than it, the longest whose subject is one {@code
     * among} holds, or null where none is: what {@link #subjectOf} names each of them, asked of
     * {@code among} in turn, the longest first.
     *
     * <p>Kept for each chain of names, under the value they are read off and what is asked. A chain
     * shares every name but its last with the chain one shorter, and the clauses of a value read
     * under a chain of declarations are read at projections sharing the chain down to that value —
     * so the longest held under a chain is the chain's own subject where that is held and the answer
     * for the chain one shorter where it is not, and going down a chain stops at the first chain
     * already answered. Gone down the whole of each, a reading of the rules of every value under it
     * would pay the depth of each rule's projection once per rule.
     *
     * <p>Where two chains name the same subject — a newtype's {@code value} is no step — the longer
     * is the one met first going down, which is the one this answers with.
     */
    Along longestHeld(Core.FieldProjection p, Denotations at, Term.Chains among) {
        Term base = subjectKey(p.base(), at);
        Type baseType = p.base().type();
        Map<Core.FieldProjection.Steps, Along> answered = heldAlong.computeIfAbsent(
                new HeldUnder(among, base, baseType), _ -> new IdentityHashMap<>());
        List<Core.FieldProjection.Steps> asked = new ArrayList<>();
        Along found = null;
        for (Core.FieldProjection.Steps each = p.steps(); each != null; each = each.before()) {
            if (answered.containsKey(each)) {
                found = answered.get(each);
                break;
            }
            asked.add(each);
            Term named = interned.on(base, stepsOf(baseType, each));
            if (among.holds(named)) {
                found = new Along(each, FactSubject.of(named));
                break;
            }
        }
        for (Core.FieldProjection.Steps each : asked) {
            answered.put(each, found);
        }
        return found;
    }

    /** What {@link #longestHeld} answered, by what was asked, the value the names are read off and
     *  its type, and then by the chain of names — which is shared, so held by which chain it is. */
    private final Map<HeldUnder, Map<Core.FieldProjection.Steps, Along>> heldAlong =
            new HashMap<>();

    /** What a chain's longest held projection is asked of and read off. */
    private record HeldUnder(Term.Chains among, Term base, Type baseType) {}

    /**
     * The first of the subexpressions standing at {@code e} ({@link Core#subexpressionsAt}) whose
     * subject {@code among} holds, or null where none is: {@code e}'s own, or for a projection, its
     * own or that of the longest projection shorter than it ({@link #longestHeld}).
     */
    FactSubject heldAt(Core e, Denotations at, Term.Chains among) {
        if (e instanceof Core.FieldProjection p) {
            Along held = longestHeld(p, at, among);
            return held == null ? null : held.subject();
        }
        FactSubject here = subjectOf(e, at);
        return here != null && among.holds(here.identity()) ? here : null;
    }

    /**
     * A projection a table holds the subject of.
     *
     * @param upTo    the names of the projection
     * @param subject what it is called
     */
    record Along(Core.FieldProjection.Steps upTo, FactSubject subject) {}

    /**
     * The names of each projection's chain that reach somewhere, by the chain, for this reading.
     *
     * <p>A chain shares its names with every chain one name shorter, and a value read under a chain
     * of names is asked about at every name of it — so worked out from the whole chain each time,
     * a chain as long as the names are deep costs the square of that for one reading. Kept by
     * identity because a chain is shared rather than copied, and a chain made again elsewhere is
     * worked out again rather than hashed along its whole length.
     */
    private final Map<Core.FieldProjection.Steps, Located> located = new IdentityHashMap<>();

    /** The names of a chain that reach somewhere, read off {@code base}: which of a chain's names
     *  are steps turns on what the first is read off. */
    private record Located(Type base, FieldPath steps) {}

    /**
     * The same, for a chain already found to be nowhere — so what it is read from is nowhere too.
     *
     * <p>A chain names a location exactly when the binding at its head does ({@link Location#of}
     * answers {@code x.a.b} by answering {@code x} and then reading the fields off it, and reading a
     * field off somewhere never reaches nowhere). So a chain that is nowhere is one whose every step
     * is nowhere, and the question is answered once for the whole of it rather than again at each
     * step — asked at each step it walks what is left of the chain each time, and a chain costs more
     * than the chain is long (#826).
     */
    private Term keyOfNowhere(Core e, Denotations at) {
        return switch (Core.withoutStanding(e)) {
            // What the walk recorded the term grammar names it by, and null where it names it by
            // nothing. A chain is asked of this only once it has been found not to be a place.
            case Core.Read r -> at.termOf(r.binding());
            case Core.FieldAccess fa -> {
                if (!Location.isStep(fa.target().type(), fa.field(), newtypes())) {
                    yield keyOfNowhere(fa.target(), at);
                }
                Term base = keyOfNowhere(fa.target(), at);
                yield base == null ? null : interned.on(base, List.of(fa.field()));
            }
            case Core.FieldProjection p -> {
                Term base = keyOfNowhere(p.base(), at);
                yield base == null ? null : interned.on(base, stepsOf(p));
            }
            default -> null;
        };
    }

    /**
     * Whether {@code binding}'s name may be read as the workings of the expression it was given: what
     * that expression is arithmetic over, what rule names it, read of the name as well.
     *
     * <p>Asked here rather than left as which arm a denotation is. Two readers tested one arm of
     * one classification for it, and an arm of a sum is a poor way to ask: the arm they tested said
     * what a binding is not — not a place, not text, not nameless — so what those readers meant held
     * by falling through the others, and removing an arm silently widened what they read. Named, the
     * question is one thing to answer and one thing to get wrong.
     *
     * <p>Not the same as following what a name was given. {@link #writtenValue} does that too, and
     * does it whatever the name denotes, because what was written is a fact about the value however
     * it is reached. This is about carrying a computation across a name, which a name given text or
     * given a place does not do: the text folds and the place is the atom, and neither is arithmetic
     * to read through to.
     *
     * <p>Worked out from what is asked elsewhere: where the binding is, what names it, and what it
     * was written as. Each of those is a question of its own with an answer of its own, and this one
     * is the three of them together — where a classification holding all three at once made the
     * answer to one of them depend on which other answers were left.
     */
    boolean computesAsWhatItWasGiven(BindingId binding, Denotations at) {
        ValueStanding.ReadThrough<Denotations> given = at.givenTo(binding);
        return at.locationOf(binding) == null && at.termOf(binding) != null
                && (given == null || writtenValue(given.value(), given.at()) == null);
    }

    /**
     * Whether {@code e} is a place: somewhere the seeding writes about, whatever value happens to be
     * there.
     *
     * <p>Asked as a question about what may be done with it, and not by taking the location and
     * reading nothing off it but whether there was one. The two came apart when an arm stopped making
     * a value of its own: what a {@code match} opens is a place, so a clause may be read against it
     * and the seeding writes about it, while which value it is, is the one the scrutinee already was.
     * A reader wanting the second asks {@link #subjectOf}, and a reader holding a {@link Location} to
     * decide the first is one step away from deciding the second from it too.
     */
    boolean isAPlace(Core e, Denotations at) {
        return locationOf(e, at) != null;
    }

    /** The location {@code e} is, or {@code null} where it is a computed value rather than a place.
     *
     * <p>For the two readings that want the location itself: what a binding denotes, and what the
     * term grammar names a chain by. A reader that only wants to know whether there is one asks
     * {@link #isAPlace}. */
    Location locationOf(Core e, Denotations at) {
        return Location.of(e, newtypes(), at::locationOf, this::stepsOf);
    }

    /**
     * What {@code e} is written as, where it is a written value or a name given one — and
     * {@code null} where it is computed from anything.
     *
     * <p>Found by following what a name was given, however many names deep, and asked of what the
     * following ends at. A name is what it was given whatever kind of thing that is, so this is one
     * rule and not one per kind of binding: a {@code match} arm opening a value written into the
     * source opens that written value, for the same reason a {@code let} given it does.
     *
     * <p>{@code seen} ends a chain that has no end. Nothing the walk records is one — a binding is
     * entered under what stood before it — but a reading that follows what it is handed says what it
     * does with a chain it was handed, rather than leaving it to whoever built it.
     */
    Core writtenValue(Core e, Denotations at) {
        return writtenValue(e, at, new HashSet<>());
    }

    /** Where a test counts the steps this takes following what a name was given, and null everywhere
     * else. What a chain of names costs is not something an answer says. */
    static long[] FOLLOWED;

    /**
     * What the end of the chain from {@code binding} was written as, and the value it was given when
     * that was worked out.
     *
     * <p>Kept because the answer is about the binding and not about the ask. A reading of arithmetic
     * follows a name, then follows what that name was given, and so on down, so a chain of names was
     * walked once per link and cost the square of its length. What is remembered is the following and
     * not the fact — a binding still stands for what it was given, and this says only that the
     * following of it has been done.
     *
     * <p>Held against the environment it was worked out in, and thrown away when that is not the one
     * being asked about. What a name was given is the walk's answer, and the walk answers differently
     * as it goes: a name whose chain reaches a binding the walk had not entered yet reaches nothing,
     * and the same name reaches text once it has. Remembered across the two, the earlier answer would
     * stand where the later one is owed — and it did, over three constructions, until the environment
     * became part of what is remembered.
     */
    private record Followed(Denotations at, Core given, Core written) {}

    private final Map<BindingId, Followed> followed = new HashMap<>();

    private Core writtenValue(Core standing, Denotations at, Set<BindingId> seen) {
        long[] counting = FOLLOWED;
        if (counting != null) {
            counting[0]++;
        }
        Core e = Core.withoutStanding(standing);
        if (e instanceof Core.Read r) {
            ValueStanding.ReadThrough<Denotations> givenTo = at.givenTo(r.binding());
            Core given = givenTo == null ? null : givenTo.value();
            if (given == null || given == e) {
                return null;
            }
            Followed had = followed.get(r.binding());
            if (had != null && had.at() == at && had.given() == given) {
                return had.written();
            }
            if (!seen.add(r.binding())) {
                return null;
            }
            Core written = writtenValue(given, givenTo.at(), seen);
            followed.put(r.binding(), new Followed(at, given, written));
            return written;
        }
        return isWritten(e) ? e : null;
    }

    /**
     * Whether {@code e} is a value written out rather than computed from anything: a literal, and a
     * list or a construction whose every part is one. A table written into the source is this — every
     * row of it is there to read — and there is no guard an author could add about it, which is what
     * naming it at a construction site would ask for.
     */
    static boolean isWritten(Core e) {
        return isWritten(e, new HashSet<>());
    }

    /** The same, where {@code written} names the bindings an expansion introduced for values that
     * were themselves written. A helper called on written arguments is a written value: what it
     * expands to binds each argument and reads it back, which is the source's own text moved. */
    static boolean isWritten(Core e, Set<BindingId> written) {
        return switch (Core.withoutStanding(e)) {
            // A temporal is one of the literals the language has (spec
            // §a-temporal-value-is-written-as-a-literal), so it is written wherever it stands, as
            // {@link #writtenLiteralOf} writes it back out.
            case Core.Int _, Core.Decimal _, Core.Str _, Core.Bool _, Core.Temporal _,
                 Core.UnitValue _ -> true;
            case Core.Neg n -> isWritten(n.operand(), written);
            case Core.Read r -> written.contains(r.binding());
            case Core.ListLit list -> list.elements().stream().allMatch(x -> isWritten(x, written));
            case Core.Tuple t -> t.elements().stream().allMatch(x -> isWritten(x, written));
            case Core.OptionSome s -> isWritten(s.value(), written);
            case Core.Construct nd ->
                    nd.values().stream().allMatch(v -> isWritten(v.value(), written));
            case Core.LetIn li -> {
                if (!isWritten(li.value(), written)) {
                    yield false;
                }
                BindingId binder = li.binder().binding();
                written.add(binder);
                boolean result = isWritten(li.body(), written);
                written.remove(binder);
                yield result;
            }
            default -> false;
        };
    }

    /** Whether {@code e} is a container built by an operation the preservation table covers, over an
     * argument that is itself named. */
    boolean builtByRule(Core e, Denotations at) {
        if (!(Core.withoutStanding(e) instanceof Core.PreservedCall call)) {
            return false;
        }
        DischargeRules.Source built = DischargeRules.builtFrom(call);
        return built != null && namedByRule(built.container(), at);
    }

    /** What a name answered, and the environment it answered under — the environment because a
     * binding entered after the answer is a name this one could reach that it could not before. */
    private record Named(Denotations at, boolean named) {}

    /** What each name followed came to, so that a name read twice is followed once. A value a name
     * was given may read two more names, and each of those two more again, so a walk that asks the
     * question afresh at each occurrence asks it as many times as the names multiply out to. */
    private final Map<BindingId, Named> named = new HashMap<>();

    /**
     * Whether {@code e} names something without a guard having to have spoken about it: it is read all
     * the way down. A location is; so is a value composed of ones by a shape the term grammar reads —
     * a concatenation, a conditional, arithmetic, a container the preservation table covers. A call
     * the check has no rule about is not, and neither is anything built from one: nothing follows from
     * naming it, and its construction is left to the run-time check.
     */
    boolean namedByRule(Core standing, Denotations at) {
        Core e = Core.withoutStanding(standing);
        if (isAPlace(e, at)) {
            return true;
        }
        if (e instanceof Core.Read r) {
            // The name is the expression it was given, so the question is asked of that expression.
            // It was a flag recorded when the binding was entered, which is a second record of what
            // the initializer already answers.
            Named had = named.get(r.binding());
            if (had != null && had.at() == at) {
                return had.named();
            }
            ValueStanding.ReadThrough<Denotations> given = at.givenTo(r.binding());
            boolean answer = computesAsWhatItWasGiven(r.binding(), at) && given != null
                    && given.value() != e
                    && (affineOf(Core.withoutStanding(given.value()), given.at()) != null
                            || namedByRule(given.value(), given.at()));
            named.put(r.binding(), new Named(at, answer));
            return answer;
        }
        Core read = asOperator(e);
        if (read instanceof Core.PreservedCall call
                && !DischargeRules.readsAsATerm(call.operation())) {
            return builtByRule(read, at);
        }
        // A call the representation did not keep standing answers something this check has no rule
        // about, whatever the operation behind it was.
        if (read instanceof Core.Call || read instanceof Core.Apply) {
            return false;
        }
        // Arithmetic is the numeric domain's to name. Where the domain builds a form, that form is
        // what a clause is read against; where it declines to — a variable product, an integer divide
        // — declining is a decision about what this check reasons over, and reporting a construction
        // it has decided not to reason over would be reporting the decision as the author's to fix.
        if (read instanceof Core.Binary bin && bin.op().answersANumber()) {
            return false;
        }
        // A conditional is one of its branches and which one is not decided here. Saying only that it
        // is that term reports every construction over one, including where both branches satisfy the
        // clause. Reading it is checking the construction on each branch under its own condition,
        // which this walk does not do, so it is not named until it does.
        if (read instanceof Core.If) {
            return false;
        }
        boolean[] all = {true};
        // A closure is not part of what names the value: the tables are rules about how many elements
        // there are and where they came from, and how each one is made has no bearing on either.
        Core.forEachChild(read, child -> all[0] = all[0]
                && (Core.withoutStanding(child) instanceof Core.Block
                        || namedByRule(child, at)));
        return all[0];
    }

    // --- what the two representations share ----------------------------------------------------

    /**
     * {@code e} as the literal the author would have written for it, or null where it is not one:
     * a number, a text, a truth, a temporal, a case of an enumeration, and a number negated. What
     * reads this reads a literal ({@link Carrier#literalOf(Hir.Expr)}), and anything else — a sum, an
     * operation over values — is computed and answers with nothing.
     *
     * <p><b>A literal and nothing wider.</b> Each form has at most one part that is itself read, so
     * this follows one way down and is as long as the chain of names it follows. Written as a
     * rendering of any expression it built a tree for a sum of names nobody read, and a value that
     * names another twice, over a chain of them, is a tree that doubles at each link. What a value
     * comes to at compile time is {@link CoreConstantEval}'s, and a reader that wants the answer and
     * not the literal asks {@link #folded}.
     *
     * <p><b>Read where it stands.</b> A helper call is expanded as a binding over the helper's body
     * (spec §invariant-discharge-representation), so a value an author wrote at a call stands under
     * one — and a rule stating its value through a helper said nothing where the same rule written
     * out said what it says. A binding is the value its body is, with the binder standing for what
     * it was given.
     *
     * <p>Which is asked of two things, because a binding reaches a reading two ways. One is still in
     * the tree, where the value is in the node beside the name. The other was consumed as the shape
     * of the clause ({@link ClauseExpr.Scoped}) and is left in {@code at}, which is the reading's
     * own environment and answers what a name was given. Neither is a second account of what a name
     * means: what a name <em>denotes</em> is {@link #inside}'s, and this is the written value's own
     * question.
     */
    static Hir.Expr writtenLiteralOf(Core e, Denotations at) {
        return writtenLiteralOf(e, at, new HashMap<>());
    }

    /**
     * The application this writing composes, said by the one the value was folded from.
     *
     * <p>Writing a value back out as the construction it was written as makes a new application:
     * the one that was folded away is not this one, and what this says is which it stands for. That
     * is the same act over any application that can be told from every other of its kind — one the
     * author wrote, the one inside a block a name was expanded into, one another pass derived — so
     * none of them is read for which kind it was.
     *
     * <p>A value composed for a fixture is the other case, and it is not derived from anything: two
     * of them carry the same answer, so a derivation of one would be a value equal to a derivation
     * of the other while claiming to be an occurrence of its own. What is written back from a
     * composed thing is another composed thing, and it says so.
     */
    private static ApplicationOrigin writtenBackFrom(ApplicationOrigin folded) {
        return ApplicationOrigin.composedOutOf(folded, 0,
                ApplicationDerivationCause.ApplicationWrittenBack::new);
    }

    private static Hir.Expr writtenLiteralOf(Core e, Denotations at, Map<BindingId, Core> given) {
        // Written over nothing, every one of them. A value rendered back out of what was computed is
        // the value and not the characters any of it came from: the fold has already been over them,
        // and what it arrived at may be a number no line of the file spells.
        return switch (Core.withoutStanding(e)) {
            // A binding is the value its body is, with the binder standing for what it was given.
            case Core.LetIn li -> {
                BindingId binder = li.binder().binding();
                given.put(binder, li.value());
                Hir.Expr result = writtenLiteralOf(li.body(), at, given);
                given.remove(binder);
                yield result;
            }
            // And a name whose binding the clause's shape already consumed stands for what the
            // environment says it was given — which is the same rule, asked where the binding is no
            // longer in the tree ({@link ClauseExpr.Scoped}).
            case Core.Read r when given.containsKey(r.binding()) ->
                    writtenLiteralOf(given.get(r.binding()), at, given);
            // Read where the environment says it is, under none of the bindings this tree makes
            // around the read, since it was written where the reading was told of it.
            case Core.Read r when at.givenTo(r.binding()) instanceof
                    ValueStanding.ReadThrough<Denotations>(Core value, Denotations readIn) ->
                    writtenLiteralOf(value, readIn, new HashMap<>());
            case Core.Int i -> new Hir.IntLit(i.value(), i.pos(), null);
            case Core.Decimal d -> new Hir.DecimalLit(d.value(), d.pos(), null);
            case Core.Str s -> new Hir.StringLit(s.value(), s.pos(), null);
            case Core.Bool b -> new Hir.BoolLit(b.value(), b.pos(), null);
            case Core.Neg n -> {
                Hir.Expr operand = writtenLiteralOf(n.operand(), at, given);
                yield operand == null ? null : new Hir.Neg(operand, n.pos(), null);
            }
            // A construction the library writes over one text is how a temporal is written where
            // the representation keeps the call standing, and its text is its one part.
            case Core.PreservedCall call when call.args().size() == 1 -> {
                Hir.Expr text = writtenLiteralOf(call.args().getFirst(), at, given);
                // The operation is named again here because the name the author wrote is gone by
                // now, and the application they wrote is what made that necessary. Both occurrences
                // are this writing's, and each is said by what it stands for.
                yield !(text instanceof Hir.StringLit) ? null
                        : Hir.Apply.synthetic(call.operation().name(), reachOf(call.operation()),
                                ReferenceOrigin.composedOutOf(call.reference(), 0,
                                        ReferenceDerivationCause.ReferenceWrittenBack::new),
                                writtenBackFrom(call.application()), List.of(text), call.pos(),
                                null);
            }
            // A temporal is written as a literal with its text spelled out (spec
            // §a-temporal-value-is-written-as-a-literal). Rendered here for the same reason every
            // other written form is: it is a value the author wrote, and a reader handed nothing for
            // it reads the rule around it as a rule about something unknown. Written back as the
            // construction it was written as, which is the form a report and `ConstEval` read.
            //
            // This used to be held to the calls answering a temporal — which took any behavior
            // answering a `Date` over written arguments for a date the source spells out, and let a
            // line be drawn where the compiler knows no value. What is written is the node now, and
            // nothing here decides it.
            case Core.Temporal t -> {
                ValueName.Stdlib.Namespace namespace =
                        ValueName.Stdlib.namespace(t.kind().shown());
                // A namespace is not a declaration, so there is no reference of one to be. The
                // application is this writing's, said by the construction the value was folded from.
                yield Hir.Apply.synthetic(namespace.qualified(),
                        new ReachName.TheNamespace(namespace), null,
                        writtenBackFrom(t.application()),
                        List.of(new Hir.StringLit(t.text(), t.pos(), null)), t.pos(), null);
            }
            // A case of an enumeration is written by naming it, so the value is the name.
            case Core.UnitValue unit -> {
                ValueName.OfType named = new ValueName.OfType(unit.data().name(), unit.data());
                // Read back out of a checked tree, where no reference of the source is left to
                // carry: what this stands for is the case the value is.
                yield Hir.Var.respelled(unit.data().name(), new ReachName.InScope(named), null,
                        unit.pos(), null);
            }
            case null, default -> null;
        };
    }

    // --- helpers -------------------------------------------------------------------------------


    /** A read of {@code binder}, as the expression naming the value it holds. */
    static Core.Read read(Core.Binder binder, Type type, SourcePos pos) {
        return new Core.Read(binder.name(), binder.binding(), type, pos);
    }

    /** The block {@code e} is, following a name given one: a lambda handed to an operation the
     * representation keeps standing is never applied here, so it is bound to a name like any other
     * value and reaches the call as that name. Only a block read where the name is: its body is
     * read where the call applies it, and one written where the environment says something else
     * is in force would have its names read in the wrong place, so it is no block here. */
    static Core.Block blockOf(Core standing, Denotations at) {
        Core e = Core.withoutStanding(standing);
        if (e instanceof Core.Block b) {
            return b;
        }
        return e instanceof Core.Read r
                && at.givenTo(r.binding()) instanceof ValueStanding.ReadThrough<Denotations>(
                        Core value, Denotations readIn)
                && readIn == at && Core.withoutStanding(value) instanceof Core.Block b ? b : null;
    }


    /** The type of {@code field} read from {@code owner}, or null where nothing of that name is
     * readable there. What a value has of its own is the one reading's answer, so a field every case
     * of a sum spreads is read off the sum here exactly as it is where a body reads one. */
    Type fieldType(Type owner, String field) {
        return ValueReading.of(owner, newtypeInners(), kinds(), symbols, sums()).named().get(field);
    }

    /** What a container hands its closure: a list's or set's element, a map's value (the key is the
     * other closure parameter and is not the one the table credits), an option's payload, and a
     * function's first parameter where what is held is the closure itself. */
    static Type elementType(Type t) {
        return Type.elementOf(t);
    }

    /**
     * The number the affine domain can carry a value of {@code t} as, or null where it can carry
     * none.
     *
     * <p>This is the analyser's own capability and is named for the domain that has it. Two other
     * questions read like it and are not it: whether arithmetic is closed over the type, which the
     * language answers only for a newtype directly over a number ({@link
     * TypeOps#directNumericNewtypeBase}, spec §newtype-arithmetic), and whether the type is an
     * ordered number, which reaches the recursive base ({@link TypeOps#base}, ADR-0047). Answering
     * this one with the first is how a comparison the language accepts stopped reaching the
     * reasoning.
     *
     * <p>The carrier and not a yes: a caller that has to know whether it is stepping through whole
     * numbers or dense ones would otherwise classify the type a second time, and two classifications
     * of one type are two chances to disagree.
     *
     * <p>Every number the language calls one, today: the domain holds a scalar, and a value the
     * language compares as a number is one it can hold. The two are answered by one call for that
     * reason and not because they are one question — an equality reaches values no domain carries,
     * and a type being comparable is no promise that an affine domain can hold it. Where those come
     * apart this stops delegating; until then the delegation is what says why the answers agree.
     *
     * <p>Remembered by the type it names — asked at every leaf of every affine walk, and answering it
     * walks the declaration's fields.
     */
    Type affineScalarBase(Type t) {
        if (t == Type.INT || t == Type.DECIMAL) {
            return t;
        }
        if (!(t instanceof Type.Ref ref)) {
            return TypeOps.numericBase(t, newtypeInners());
        }
        return affineScalarBases.computeIfAbsent(ref.name(),
                _ -> java.util.Optional.ofNullable(TypeOps.numericBase(t, newtypeInners())))
                .orElse(null);
    }

    /** How a preserved call's operation is reached: it is the library's, named under the alias the
     * library publishes it under. A call this representation kept standing applies an operation —
     * the namespace applied is a construction, and is written back as one. */
    private static ReachName.Declaration reachOf(ValueName operation) {
        return new ReachName.OfLibrary((ValueName.Stdlib.Operation) operation);
    }

}
