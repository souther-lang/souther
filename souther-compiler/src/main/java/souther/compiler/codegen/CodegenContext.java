package souther.compiler.codegen;

import souther.compiler.core.Core;
import souther.compiler.core.EnsuresEnforcement;
import souther.compiler.coverage.ConditionOutcomeSite;
import souther.compiler.coverage.CoverageSites;
import souther.compiler.coverage.RunSite;
import souther.compiler.coverage.WalkProbe;
import souther.compiler.core.Kernel;
import souther.compiler.core.KernelSignature;
import souther.compiler.core.KernelSignatures;
import souther.compiler.core.ValueShape;
import souther.compiler.Reserved;
import souther.compiler.check.DerivedSymbols;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ListedCases;
import souther.compiler.check.NewtypeInners;
import souther.compiler.check.StandingSignature;
import souther.compiler.check.PublishedDeclarations;
import souther.compiler.check.SumCases;
import souther.compiler.ast.Hir;
import souther.compiler.diag.PhysicalPos;
import souther.compiler.diag.QuotedFrom;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.check.TypeOps;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.JvmClassNames;
import souther.compiler.jvm.LinkageProjection;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.ValueName;

import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.constant.ClassDesc;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.MethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.Set;

import static souther.compiler.codegen.Descriptors.*;

/**
 * The module-wide state every generator shares: the symbol table and package map, the name
 * resolution built on them (a type or behavior name to its {@link ClassDesc}), and the sink for the
 * synthetic {@code Fn} classes escaping lambdas compile to. It resolves names and types; it never
 * touches a {@code CodeBuilder}. One instance is built per module in {@link Backend#generate} and
 * handed to {@link Backend.Gen}, and later to the codec and value-class generators.
 */
final class CodegenContext {

    final String pkg;
    final DerivedSymbols symbols;
    /** What the declarations an emitted class names say about themselves. Beside {@link #symbols}
     *  and not read off it, for the reason {@code PublishedDeclarations} gives. */
    final PublishedDeclarations published;

    /** Which form each declaration was written in, for the emissions that only have to tell a sum
     *  from anything else. */
    final DeclarationKinds kinds;

    /** Which cases each sum an emitted class names lists, read off {@link #symbols} and so through
     *  the door its reads are recorded at: what a class is built against is what its reads
     *  record. */
    final ListedCases listed;

    /** What a value of each sum an emitted class names can be, descended from {@link #listed}. */
    final SumCases sums;

    /** What each declaration that wears one value wraps, for the readings that go through the
     *  name. */
    final NewtypeInners inners;

    /**
     * What the language declares of its kernels: what each takes and answers, as the compilation
     * that checked these bodies settled it.
     *
     * <p>Handed in rather than fetched. A backend that could reach the library would be a backend
     * that could ask it anything, and what it has business asking is what the operation it is
     * emitting a call to was declared with — which is a decision of the language, already made and
     * already carried. Given the value, there is no arrangement under which this emits against one
     * reading and the program says another.
     */
    private final KernelSignatures kernels;

    /** What {@code kernel} was declared to take and answer. */
    KernelSignature kernelSignature(Kernel kernel) {
        return kernels.signatureOf(kernel);
    }
    final Map<String, List<GeneratedClass>> caseToSums;
    final Map<String, String> typePackage;
    /** The names the module publishes ({@code Hir.Module#published}); only these are public. */
    final Set<String> exposed;
    /**
     * What a call this module leaves standing is typed against, by the name it is reached by.
     *
     * <p>The same answer the check typed those calls against, handed over rather than worked out
     * again. The emitter re-types the expressions it emits — a clause, a rule — and a table built
     * here out of what this module happens to emit would answer for the methods written rather than
     * for the names a call can hold, which is a narrower question and not the one being asked.
     */
    final Map<String, StandingSignature> standingCalls;

    /**
     * The texts this module's code was read from, for the debug table.
     *
     * <p>Handed in for the run and not asked for. What line an instruction's code is at is what its
     * file is laid out as at the moment, and a backend that could go and find that out would be a
     * backend that reads the workspace; what it has business knowing is the texts the compilation
     * it is emitting for was given.
     */
    private final TextsOfModules layouts;

    /**
     * Which text the classes generated here are of.
     *
     * <p>A class carries one {@code SourceFile}, and it is this module's. So this is the one text
     * whose line numbers a class generated here can be read against: a place in any other text has
     * no line to contribute, because whatever line that place is at is a line of a file the class
     * does not name, and the file it does name may be shorter than it.
     */
    private final QuotedFrom home;

    /** Where a place sits in the text this module's classes name, or null where it sits in another
     *  text or this compilation holds none. */
    PhysicalPos sits(SourcePos place) {
        if (place == null || !home.equals(place.quotedFrom())) {
            return null;
        }
        return layouts.resolve(place);
    }

    /**
     * Where a place is written, as data rather than as a line of a class
     * ({@link TextsOfModules#writtenAt}).
     *
     * <p>Beside {@link #sits} and not a looser {@code sits}. A line table can only name the class's
     * own text, so that one refuses every other; a construction's site is said to whoever reads a
     * run, which can be told a module and a place in its text, so this answers for any text this
     * compilation holds.
     */
    Optional<TextsOfModules.WrittenAt> writtenAt(SourcePos place) {
        return layouts.writtenAt(place);
    }

    /** Synthetic {@code Fn} classes generated for escaping lambdas (spec §blocks), merged into the
     * module output once every behavior is generated. */
    private final Map<GeneratedClass, byte[]> synthClasses = new LinkedHashMap<>();
    private int lambdaCounter = 0;

    /** The constants the patterns this module's classes run are loaded from. */
    final PatternConstants patterns = new PatternConstants();

    /**
     * Where what a behavior, a declared type or a published value offers on the JVM is read, and
     * where reading another module's is recorded.
     *
     * <p>How a behavior is held, applied and built is read off its projection and nowhere else —
     * this module's own as much as another's, so the field a class holds a behavior in, the
     * constructor that fills it and every call on it are one answer. The declarations this module's
     * code reads through {@link #symbols}, {@link #published}, {@link #kinds} and {@link #inners}
     * are recorded through the same reader, which those were built reading into.
     */
    private final LinkageReader linkage;

    /** What {@code behavior} offers: how it is held, applied and built. */
    LinkageProjection.Behavior behavior(ValueName.Behavior behavior) {
        return linkage.behavior(behavior);
    }

    /** What the declared type at {@code key} offers: its form, its class, what a read finds. */
    LinkageProjection.Data declaredType(TypeKey key) {
        return linkage.data(key);
    }

    /**
     * Which declarations are newtypes, as their projections say, so asking it of one is reading
     * that one projection and nothing under it.
     *
     * <p>The language declares no newtype, and nothing provides a projection of what it declares,
     * so a declaration of its own is answered without one.
     */
    DeclarationNewtypes newtypes() {
        return key -> !Reserved.isNamespace(key.module())
                && declaredType(key).form() == LinkageProjection.Form.NEWTYPE;
    }

    /**
     * The entry a product or a newtype is built through: its {@code __construct}, as what the type
     * offers says. Read where any class calls it — its own module's included — and where its own
     * class declares it, so the call and the method are one answer.
     */
    LinkageProjection.Invocation construction(TypeSymbol.AtModule type) {
        return declaredType(type.key()).construction().orElseThrow(() ->
                new IllegalStateException("`" + type + "` is built through an entry and offers"
                        + " none"));
    }

    /**
     * The name of the domain's entry beside the entry called {@code offered}, which a host calls.
     *
     * <p>The two take the same values and keep the same clauses; the domain's does not let what it
     * is handed in, since generated code hands it only values the domain built. Its name holds a
     * {@code :}, which the JVM takes in a method's name and neither Java nor Kotlin source can write,
     * so no host can call it or override it (spec
     * {@code [#the-domains-entry-is-no-name-a-host-can-write]}).
     */
    static String inside(String offered) {
        return offered + ":inside";
    }

    /** The access of a domain's entry: public, so generated code of any module reaches it, and
     *  synthetic, since no source declares it — which is also what keeps it out of what a reader of
     *  the Java API is shown. */
    static final int INSIDE_ACCESS = ClassFile.ACC_PUBLIC | ClassFile.ACC_SYNTHETIC;

    /** The domain's entry beside a value class's constructor: a static taking the fields and
     *  answering the value built of them as they are handed. */
    static final String NEW_INSIDE = inside("new");

    /** Builds a {@code value} of the fields on the stack, typed {@code fields}, through the domain's
     *  entry beside its constructor ({@link #NEW_INSIDE}). */
    static void newInside(CodeBuilder code, ClassDesc value, ClassDesc... fields) {
        code.invokestatic(value, NEW_INSIDE, MethodTypeDesc.of(value, fields));
    }

    /** The entry generated code builds {@code type} through: the domain's entry beside the one the
     *  type offers ({@link #construction}). */
    LinkageProjection.Invocation constructionInside(TypeSymbol.AtModule type) {
        return inside(construction(type));
    }

    /** The domain's entry beside {@code offered}: the same class, the same values, the name
     *  {@link #inside(String)} gives. Generated code builds a value and calls a behavior's
     *  implementation through it, whichever module declares them. */
    static LinkageProjection.Invocation inside(LinkageProjection.Invocation offered) {
        return new LinkageProjection.Invocation(offered.opcode(), offered.owner(),
                inside(offered.method()), offered.descriptor());
    }

    /** Emits the instruction {@code invocation} describes. */
    static void invoke(CodeBuilder code, LinkageProjection.Invocation invocation) {
        switch (invocation.opcode()) {
            case STATIC -> code.invokestatic(invocation.ownerClass(), invocation.method(),
                    invocation.methodType());
            case VIRTUAL -> code.invokevirtual(invocation.ownerClass(), invocation.method(),
                    invocation.methodType());
            case INTERFACE -> code.invokeinterface(invocation.ownerClass(), invocation.method(),
                    invocation.methodType());
        }
    }

    /** What the published value {@code value} offers: its entry, and what it answers. */
    LinkageProjection.Value publishedValue(ValueName.Helper value) {
        return linkage.value(value);
    }

    /**
     * Where each behavior's declared relation is checked, as it was decided before emission.
     *
     * <p>Set rather than worked out, for the reason it is a decision and not a pair of facts: the
     * emitter is adding to a set of injected names while it runs, so a reader here would be reading
     * that set at whatever point it happened to be at.
     */
    private Map<ValueName.Behavior, EnsuresEnforcement> ensuresChecks = Map.of();

    void setEnsuresChecks(Map<ValueName.Behavior, EnsuresEnforcement> checks) {
        this.ensuresChecks = Map.copyOf(checks);
    }

    /**
     * What is being done about the clause of {@code behavior}, one this module declares — which is
     * where its {@code apply} is emitted. A call reads whether it checks what comes back off the
     * callee's projection instead, the same answer for a callee of any module.
     */
    EnsuresEnforcement ensuresCheckOf(ValueName.Behavior behavior) {
        return EnsuresEnforcement.in(ensuresChecks, pkg, behavior);
    }

    private Map<TypeSymbol.AtModule, ValueShape> shapes = Map.of();

    void setValueShapes(Map<TypeSymbol.AtModule, ValueShape> shapes) {
        this.shapes = shapes;
    }

    /**
     * What a value of {@code named} is made of and what must hold of one, as the check answered it.
     *
     * <p>The fields and the clauses together, because binding a field and running a clause are two
     * halves of one environment. Null for a data no module here declares — nothing asks, since a
     * value class is emitted where its type is declared.
     */
    ValueShape shapeOf(TypeSymbol.AtModule named) {
        return shapes.get(named);
    }

    /**
     * The arms to record, where this generation is one that measures. Empty otherwise, which is every
     * generation whose classes are meant to be shipped.
     *
     * <p>Keyed by the identity of the nodes being emitted, so what is set here has to be the plan made
     * from <em>these</em> bodies. Core nodes are records: a plan made from an equal body would answer
     * for the wrong arm and never say so.
     */
    private souther.compiler.coverage.CoverageSites.Plan coverage =
            souther.compiler.coverage.CoverageSites.Plan.NONE;

    void setCoveragePlan(souther.compiler.coverage.CoverageSites.Plan plan) {
        this.coverage = plan;
    }

    /**
     * The forks whose arms are written without their siblings: the ones a method they stood in could
     * not hold with them. Asked by identity, for the reason the plan is.
     */
    private Set<Core> notCarrying =
            Collections.newSetFromMap(new IdentityHashMap<>());

    /** Every fork this emission wrote a sibling into, in the order it did. */
    private final List<Core> carriedSoFar = new ArrayList<>();

    void setNotCarrying(Set<Core> forks) {
        this.notCarrying = forks;
    }

    /** How many forks this emission has written a sibling into, which is where a definition about
     *  to be written starts counting its own. */
    int carriedCount() {
        return carriedSoFar.size();
    }

    /** The forks written with a sibling since {@code from}. */
    List<Core> carriedSince(int from) {
        return List.copyOf(carriedSoFar.subList(from, carriedSoFar.size()));
    }

    boolean measuring() {
        return !coverage.hasNoProbes();
    }

    /**
     * Whether this generation counts what the code goes through.
     *
     * <p>A separate question from {@link #measuring}, and it has to stay separate. Coverage is asked
     * for by a measurement and is about one module's arms; a budget is what every evaluation is held
     * to and covers every module a row reaches. A generation may do either, both, or neither, and the
     * two are planned differently — an arm is a numbered node of a body the plan was made from, while
     * a counted point is any loop the emitter emits, including ones in a decoder that no body has a
     * node for.
     */
    private boolean counting;

    void setCounting(boolean counting) {
        this.counting = counting;
    }

    boolean counting() {
        return counting;
    }

    /** Whether this generation says where each step that may end a run is written
     *  ({@link Instrumentation#saysWhereRunsStop}). */
    private boolean sayingWhereRunsStop;

    void setSayingWhereRunsStop(boolean saying) {
        this.sayingWhereRunsStop = saying;
    }

    boolean sayingWhereRunsStop() {
        return sayingWhereRunsStop;
    }

    /**
     * One counted point, where this generation counts them.
     *
     * <p>Every loop the emitter emits goes through here, so a loop added later cannot be a loop that
     * nothing counts. Put on the branch that goes back rather than at the loop's entry: what is being
     * counted is going round again, and a loop that runs no iterations should cost nothing.
     *
     * <p>Emits nothing at all for a generation whose classes ship, so a jar carries no reference to
     * the compiler.
     */
    void countOneStep(java.lang.classfile.CodeBuilder code) {
        if (counting) {
            code.invokestatic(Descriptors.CD_EvaluationContext, "tick",
                    Descriptors.MTD_EvaluationContext_count);
        }
    }

    /**
     * A call to the runtime static {@code owner.method}, its arguments on the stack in the order
     * {@code shipped} takes them.
     *
     * <p>Where this generation counts and the call's work grows with what it is handed, the
     * evaluation's checkpoint goes on the stack after them and the entry called is the one that
     * takes it last; everywhere else the call is {@code shipped} as it stands. Every call into the
     * runtime goes through here, so whether an evaluated class hands one in is decided once, by the
     * {@link Work} each call states, and a class that ships names neither the checkpoint nor this
     * compiler.
     */
    void callRuntime(CodeBuilder code, ClassDesc owner, String method, MethodTypeDesc shipped, Work work) {
        callRuntime(code, owner, method, shipped, work, false);
    }

    /** {@link #callRuntime(CodeBuilder, ClassDesc, String, MethodTypeDesc, Work)} for a static
     *  declared on an interface. */
    void callRuntime(CodeBuilder code, ClassDesc owner, String method, MethodTypeDesc shipped, Work work,
                     boolean onAnInterface) {
        if (work == Work.CHECKPOINTED && counting) {
            pushCheckpoint(code);
            code.invokestatic(owner, method, counted(shipped), onAnInterface);
        } else {
            code.invokestatic(owner, method, shipped, onAnInterface);
        }
    }

    /**
     * The runtime static {@code owner.method} as the handle a call site binds into a function.
     *
     * <p>A function made from a handle may be kept and applied by a later evaluation, so it cannot
     * hold a checkpoint. Where this generation counts and the operation's work grows with what it is
     * handed, the handle is the operation of the same name and type on
     * {@code BoundUnderEvaluation}, which asks for the evaluation's checkpoint each time it is
     * applied.
     */
    DirectMethodHandleDesc boundRuntime(ClassDesc owner, String method, MethodTypeDesc desc, Work work) {
        ClassDesc bound = work == Work.CHECKPOINTED && counting ? Descriptors.CD_BoundUnderEvaluation : owner;
        return MethodHandleDesc.ofMethod(DirectMethodHandleDesc.Kind.STATIC, bound, method, desc);
    }

    /** The evaluation's checkpoint, on the stack: only ever emitted where this generation counts. */
    void pushCheckpoint(CodeBuilder code) {
        if (!counting) {
            throw new IllegalStateException("a class that ships asked for the evaluation's checkpoint");
        }
        code.invokestatic(Descriptors.CD_EvaluationContext, "checkpoint",
                Descriptors.MTD_EvaluationContext_checkpoint);
    }

    /** The entry an evaluated class calls in place of one {@code shipped}: the same, with the
     *  checkpoint taken last. */
    static MethodTypeDesc counted(MethodTypeDesc shipped) {
        return shipped.insertParameterTypes(shipped.parameterCount(), Descriptors.CD_WorkCheckpoint);
    }

    /**
     * The arm numbers of one node, in the order the emitter emits them.
     *
     * <p>Throws where a measuring generation meets a node the plan does not know. Only bodies the plan
     * was made from ask this, so a node it does not hold is a plan made from other nodes than these —
     * and going on would leave an arm that ran reported as one no row reaches, which reads as a gap in
     * the model rather than as a fault in the measurement.
     */
    int[] probesOf(Core node) {
        int[] arms = coverage.probesOf(node);
        if (arms == null) {
            throw new IllegalStateException("no probe was planned for a "
                    + node.getClass().getSimpleName() + " at " + node.pos()
                    + "; the plan was made from other nodes than these");
        }
        return arms;
    }

    /** The parts of the siblings the measuring classes carry in arm {@code part} of {@code node}:
     *  none at a fork a method could not hold them in, and the plan's everywhere else. */
    int[] carriedAt(Core node, int part) {
        if (notCarrying.contains(node)) {
            return new int[0];
        }
        int[] carried = coverage.carriedAt(node, part);
        if (carried.length > 0
                && (carriedSoFar.isEmpty() || carriedSoFar.getLast() != node)) {
            carriedSoFar.add(node);
        }
        return carried;
    }

    /**
     * Where this comparison's value is recorded, or empty where it is not one of a guard's condition.
     *
     * <p>Not the loud lookup {@link #probesOf} is. An arm the plan does not hold is a plan made from
     * other nodes; a comparison it does not hold is any comparison written outside a condition, which
     * is most of them.
     */
    Optional<ConditionOutcomeSite> comparisonSiteOf(Core comparison) {
        // Which comparison the node is, then where a run through it is written down: the catalog
        // answers the first for every comparison the bodies hold, and the plan the second for the
        // ones it instruments. The emitter is walking the tree, so the node is how it gets in.
        return coverage.comparisons().occurrenceAt(comparison)
                .flatMap(coverage::emissionSiteOf);
    }

    /**
     * Where the answer this node works out is recorded, or empty where it is not where an
     * application the model states answers. Absent is ordinary, as for a comparison.
     */
    Optional<ConditionOutcomeSite> answerSiteOf(Core node) {
        return coverage.answerSiteOf(node);
    }

    /**
     * Where entering the walk {@code call} is emitted for is recorded, or empty where the plan
     * numbered none there. Absent is ordinary: a walk no row that stands can reach has no site.
     */
    Optional<WalkProbe> walkSiteOf(Core call) {
        return coverage.walkSiteOf(call);
    }

    /**
     * Whether the measuring classes carry the switch at the walk {@code call}: not where a method
     * could not hold it, and everywhere else the plan numbered one.
     */
    boolean carriesTheWalk(Core call) {
        if (notCarrying.contains(call) || coverage.walkSiteOf(call).isEmpty()) {
            return false;
        }
        if (carriedSoFar.isEmpty() || carriedSoFar.getLast() != call) {
            carriedSoFar.add(call);
        }
        return true;
    }

    /** Records that one planned arm was emitted. */
    void emitted(int site) {
        emittedSites.add(site);
    }

    private final Set<Integer> emittedSites = new java.util.LinkedHashSet<>();

    /**
     * Which planned arms never reached the bytecode.
     *
     * <p>What makes an omission loud. A body the emitter walks without counting its arms — a path
     * nobody thought to say either way about — takes the arms of that behavior out of the measurement
     * silently, and every one of them is then reported as an arm no row goes through.
     */
    List<Integer> plannedButNotEmitted() {
        // Every place the plan named: its sites, and where the applications it records answer. An
        // answer at a comparison's node is at the comparison's place, so the places are a set.
        Set<RunSite> planned = new LinkedHashSet<>();
        for (CoverageSites.Site site : coverage.sites()) {
            planned.add(site.index());
        }
        for (CoverageSites.AnswerSite answer : coverage.answers()) {
            planned.add(answer.index());
        }
        for (CoverageSites.WalkSite walk : coverage.walks()) {
            planned.add(walk.index());
        }
        List<Integer> missing = new java.util.ArrayList<>();
        for (RunSite place : planned) {
            // By the number, because what was emitted is what was written into the code: this is
            // the side of the boundary where a place is a constant in a call, and both families
            // are written the same way there.
            if (!emittedSites.contains(place.raw())) {
                missing.add(place.raw());
            }
        }
        return missing;
    }

    /** The module being generated. Module is package (spec §modules), so this is also {@link #pkg}. */
    String module() {
        return pkg;
    }

    /** The JVM type a behavior is held as, in a field and as a constructor parameter. */
    ClassDesc requiredFieldType(ValueName.Behavior name) {
        return behavior(name).heldAsClass();
    }

    /** The typed {@code apply} descriptor of one of this module's behaviors, by the rule its
     * projection is made by ({@link BehaviorAbi#typedApply}). A collection keeps its
     * {@code java.util.List/Map/Set} (or runtime {@code Option}) interface — not degraded to
     * {@code Object} — with the element type carried by {@link #applySignatureOrNull}. */
    MethodTypeDesc typedApplyDesc(ValueName.Behavior name, List<Type> paramTypes, Type retType) {
        return BehaviorAbi.typedApply(paramTypes, retType, cdBehaviorResult(name), this::caseClass);
    }

    /** The JVM reference type an {@code apply} slot takes for {@code t} ({@link
     * BehaviorAbi#applyParamType}). */
    ClassDesc applyParamType(Type t, ValueName.Behavior name) {
        return BehaviorAbi.applyParamType(t, cdBehaviorResult(name), this::caseClass);
    }

    /** A generic {@code Signature} for a typed {@code apply}, or null when no param/return is a
     * collection (the raw descriptor then already names every type). Mirrors the data-factory signature:
     * a collection element is carried via {@link JvmTypes#genericSig}, everything else by its descriptor. */
    String applySignatureOrNull(ValueName.Behavior name, List<Type> params, Type ret) {
        boolean anyContainer = JvmTypes.genericSig(ret, this) != null;
        for (Type p : params) {
            anyContainer |= JvmTypes.genericSig(p, this) != null;
        }
        if (!anyContainer) {
            return null;
        }
        StringBuilder sb = new StringBuilder("(");
        for (Type p : params) {
            sb.append(applySigElem(p, name));
        }
        return sb.append(")").append(applySigElem(ret, name)).toString();
    }

    private String applySigElem(Type t, ValueName.Behavior name) {
        String g = JvmTypes.genericSig(t, this);
        return g != null ? g : applyParamType(t, name).descriptorString();
    }

    /** The signature-form of a single {@code Behavior<In, Out>} type argument: a collection carries its
     * element type; a data/primitive/union its descriptor; a truly erased type (var/tuple/fn) yields
     * null, which suppresses the whole generic {@code Behavior} signature. */
    String sigRefOrNull(Type t, ValueName.Behavior name) {
        String g = JvmTypes.genericSig(t, this);
        if (g != null) {
            return g;
        }
        ClassDesc r = refTypeOrNull(t, name);
        return r != null ? r.descriptorString() : null;
    }

    CodegenContext(String pkg, DerivedSymbols symbols, PublishedDeclarations published,
                   DeclarationKinds kinds,
                   NewtypeInners inners,
                   KernelSignatures kernels,
                   Map<String, List<GeneratedClass>> caseToSums,
                   Map<String, String> typePackage, Set<String> exposed,
                   Map<String, StandingSignature> standingCalls, TextsOfModules layouts,
                   QuotedFrom home,
                   LinkageReader linkage) {
        this.linkage = Objects.requireNonNull(linkage,
                "what a module's classes are built against is read through one place");
        this.layouts = layouts;
        this.home = Objects.requireNonNull(home, "the classes of a module are of the text it was read from");
        this.pkg = pkg;
        this.symbols = symbols;
        this.published = published;
        this.kinds = kinds;
        this.listed = ListedCases.asWritten(symbols);
        this.sums = SumCases.asWrittenOnceEach(kinds, listed);
        this.inners = inners;
        this.kernels = kernels;
        this.caseToSums = caseToSums;
        this.typePackage = typePackage;
        this.exposed = exposed;
        this.standingCalls = standingCalls;
    }

    /** {@code ACC_PUBLIC} when the module publishes the name, else 0. */
    int pub(String name) {
        return exposed.contains(name) ? ClassFile.ACC_PUBLIC : 0;
    }

    // The same handful of classes is turned into a descriptor again at every emission site, and
    // ClassDesc.of re-validates the name on each call, so this keeps what it has already built. It
    // lives on the context, so it is per module generated and never outlives it.
    private final Map<GeneratedClass, ClassDesc> descs = new HashMap<>();

    /** The class {@code cd} of this module, built as every generated class is and saying what each
     * member class it names is. */
    byte[] build(ClassDesc cd, Consumer<ClassBuilder> handler) {
        return Descriptors.build(cd, linkage.memberClasses(cd), handler);
    }

    /** The descriptor of a generated class. What it is called is {@link SoutherJvmAbi}'s to say; this
     * only remembers the answer. A class of another module's declaration named here is a class this
     * module is built against, and is recorded as that declaration. */
    ClassDesc cd(GeneratedClass generated) {
        // Asked when a class is first named and not at each reference to it: the answer does not
        // change, and a reference to a class of another module reads that module's exposing.
        return descs.computeIfAbsent(generated, g -> {
            linkage.named(g);
            if (g instanceof GeneratedClass.Value value
                    && value.type() instanceof TypeSymbol.AtModule declared
                    && !symbols.scope().isExposed(declared)) {
                throw new AClassEmittedHereIsOneAnotherModuleKeepsToItself(declared);
            }
            return SoutherJvmAbi.nameOf(g).classDesc();
        });
    }

    /**
     * The code being emitted names the class of a type its own module does not expose.
     *
     * <p>Such a class is package-private, so the JVM refuses the reference when the code runs. What
     * a module publishes is held to this where it is published (E1628), and a module that imports
     * one refused there is not emitted, so a compiler that gets here has emitted a reference that
     * check did not know to ask about. It is a fault of this compiler and no author's to fix, so it
     * is not a diagnostic.
     */
    static final class AClassEmittedHereIsOneAnotherModuleKeepsToItself
            extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        AClassEmittedHereIsOneAnotherModuleKeepsToItself(TypeSymbol type) {
            super("the class of `" + type + "` is emitted into a module that cannot reach it");
        }
    }

    /** The class of a type, from the module that declares it — nothing to look up, since a
     * {@link TypeSymbol} already says where it lives. */
    ClassDesc cd(TypeSymbol name) {
        return cd(new GeneratedClass.Value(name));
    }

    /** The class of a declaration of the module being generated. */
    ClassDesc cd(Hir.Def def) {
        return cd(def.declares());
    }

    ClassDesc cdBehavior(ValueName.Behavior name) {
        return cd(new GeneratedClass.BehaviorInterface(name.module(), name.name()));
    }

    /** The implementation class behind a fn/pipe behavior's public interface. The interface is what
     * Java code declares; the implementation holds the fields, constructor and {@code apply}, and is
     * what a pipeline instantiates. Injected behaviors have none (their abstract base is the named
     * class). */
    ClassDesc cdBehaviorImpl(ValueName.Behavior name) {
        return cd(new GeneratedClass.BehaviorImpl(name.module(), name.name()));
    }

    /**
     * The result-union class of a behavior, in the module that declared the behavior. Nothing declares
     * this class — the backend makes it up — so placing it in the module being generated would be
     * right only for a behavior declared here. An imported one is called on a typed {@code apply}
     * naming this class, and the class lives where the behavior does.
     */
    ClassDesc cdBehaviorResult(ValueName.Behavior name) {
        return cd(new GeneratedClass.BehaviorResult(name.module(), name.name()));
    }

    /**
     * The bridge case a non-local union member reaches its result unions through, in the module that
     * declares the union. A member this module declared implements the union itself; a primitive or
     * a type another module emitted cannot be given that interface, so this module emits a record
     * holding the value and implementing the union in its stead. One per member per module: it
     * carries every result union of this module the member belongs to, which is the rule a local case
     * class already follows (spec §jvm-anonymous-union).
     */
    ClassDesc bridgeCaseClass(TypeSymbol member) {
        return cd(new GeneratedClass.BridgeCase(pkg, member));
    }

    /** The class a union member occupies in the union: itself when this module declared it, its
     * bridge case otherwise. What {@code permits} lists, and what a value of the union is at the
     * {@code apply} boundary. */
    ClassDesc resultMemberClass(TypeSymbol member) {
        return isLocalMember(member) ? cd(member) : bridgeCaseClass(member);
    }

    /** Whether {@code member} is a type this module declares, and so carries its result unions
     * itself. What the language declares never is — no module emits a primitive or the prelude's
     * data — nor is a type another module emitted. */
    boolean isLocalMember(TypeSymbol member) {
        return JvmClassNames.isLocalMember(pkg, member);
    }

    /** The members of {@code out} that reach their union through a bridge case, in the order the
     * union lists them. Empty when {@code out} is not a union, or when every member of it is a type
     * this module declared — then the union's JVM form and its Souther form are the same values and
     * neither boundary converts anything. */
    List<TypeSymbol> bridgedMembers(Type out) {
        return JvmClassNames.bridgedMembers(pkg, out, kinds, sums);
    }

    /** The method name for a definition the module emits: the domain's entry for it
     * ({@link #inside(String)}), since what it takes is what generated code hands it and a host is
     * to name no way to hand it anything. A module-own helper is entered by its bare name; one
     * reached under a qualified name ({@code List.foldFrom}) has the dot mangled to {@code $}, since
     * a JVM method name cannot contain a dot. Public because an {@code example} run looks its
     * operand's method up by this name, and the name is decided here. */
    public static String helperMethod(String name) {
        return inside(name.replace('.', '$'));
    }

    /** The JVM class of an output case. The built-in {@code DivisionByZero}/{@code NotANumber} need
     * no special case: their {@link TypeSymbol} names {@code souther.runtime}, which is where they are. An
     * invariant violation is no longer a case — it aborts (spec §algebraic-types, §violation-destination) —
     * so there is no 制約違反 case here. */
    ClassDesc caseClass(TypeSymbol typeName) {
        return cd(typeName);
    }

    /** The class a value standing as a case of a union is held as, and so the class every reader
     * that tells the cases apart at run time tests it against — a {@code match}, the routing between
     * a composition's stages, an output's boundary and an {@code ensures}. A primitive case is its
     * box; any other case is its data class, which its resolved name already names. */
    ClassDesc caseCarrierClass(TypeSymbol caseName) {
        if (!caseName.isPrimitive()) {
            return caseClass(caseName);
        }
        // The boxed carrier of the primitive the name spells, taken from the one table that says
        // which class carries which primitive rather than from a second copy of it here.
        Type.Prim prim = caseName.primitiveKind();
        ClassDesc boxed = prim == null ? null : JvmTypes.boxedPrim(prim);
        if (boxed != null) {
            return boxed;
        }
        // Option's `Some`/`None` are named here as well, being declared by no module, and never
        // reach this: an Option match dispatches on the runtime Option classes, not on an arm's
        // own name. Anything else naming no class is a resolution that should not have happened.
        throw new IllegalStateException("no class for the case " + caseName);
    }

    ClassDesc[] caseInterfaces(String name) {
        List<ClassDesc> ifaces = new ArrayList<>();
        for (GeneratedClass sum : caseToSums.getOrDefault(name, List.of())) {
            ifaces.add(cd(sum));
        }
        return ifaces.toArray(new ClassDesc[0]);
    }

    /**
     * The single reference class a behavior's input or output success type maps to, for a generic
     * {@code Behavior<In, Out>} signature: the behavior's {@code Result} interface for an anonymous union, the
     * named data/sum for a single case, the boxed class for a primitive. Returns {@code null} for a
     * list/option/map, which has no single reference class to name here.
     */
    ClassDesc refTypeOrNull(Type t, ValueName.Behavior behaviorName) {
        return BehaviorAbi.refTypeOrNull(t,
                t instanceof Type.Union ? cdBehaviorResult(behaviorName) : null, this::caseClass);
    }

    Map<String, Type> fieldTypes(Hir.Data data) {
        return TypeOps.fieldTypes(data, symbols);
    }

    /**
     * {@code data}'s fields in the order a value lays them out — the components the class is
     * emitted with, and the parameters its constructor takes.
     *
     * <p><b>The order is asked of what answers it</b> ({@link TypeOps#fieldLayout}) and the types
     * are read by name. {@link #fieldTypes} says which type stands at each name and says nothing
     * about where a field stands, so an emitter taking a parameter order off it would be a second
     * place that decided the layout — and the day the two disagreed, a construction the check
     * lined up one way would be handed over another.
     *
     * <p>Asked once per class emitted and walked thereafter, so that every part of it — the
     * components, the fields, the constructor, the accessors — is laid out by the one answer.
     */
    SequencedMap<String, Type> laidOutFields(Hir.Data data) {
        SequencedMap<String, Type> out = new LinkedHashMap<>();
        Map<String, Type> types = fieldTypes(data);
        for (String field : TypeOps.fieldLayout(data, symbols)) {
            out.put(field, types.get(field));
        }
        return out;
    }

    Type successType(Hir.RetType ret) {
        return TypeOps.successType(ret);
    }

    // --- synthetic-class sink ---

    /** The next id for an escaping lambda's generated {@code $Fn} class (spec §blocks). */
    int nextLambdaId() {
        return lambdaCounter++;
    }

    void addSynth(GeneratedClass.Lambda lambda, byte[] bytes) {
        synthClasses.put(lambda, bytes);
    }

    /** The synthetic classes made since this was last asked, for merging into the module output. */
    Map<GeneratedClass, byte[]> takeSynthClasses() {
        Map<GeneratedClass, byte[]> made = new LinkedHashMap<>(synthClasses);
        synthClasses.clear();
        return Collections.unmodifiableMap(made);
    }

    /** The class the methods being emitted call one another on: the model's
     *  ({@link GeneratedClass.Helpers}) until the rows are what is being emitted. */
    private GeneratedClass methodsOn;

    void setMethodsOn(GeneratedClass methodsOn) {
        this.methodsOn = methodsOn;
    }

    GeneratedClass holdingMethods() {
        return methodsOn;
    }

    ClassDesc methodsOn() {
        return cd(methodsOn);
    }
}
