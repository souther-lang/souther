package souther.compiler.codegen;

import souther.compiler.query.Bodies;

import souther.compiler.check.EmittedDefinition;
import souther.compiler.codegen.BodyGen.Places;
import souther.compiler.check.Boundary;
import souther.compiler.check.DerivedSymbols;
import souther.compiler.check.DeclarationKinds;
import souther.compiler.check.NewtypeInners;
import souther.compiler.check.StandingSignature;
import souther.compiler.check.PublishedDeclarations;
import souther.compiler.ast.DefinitionRole;
import souther.compiler.ast.Hir;
import souther.compiler.ast.WrittenName;
import souther.compiler.check.BehaviorRequirement;
import souther.compiler.check.Requirements;
import souther.compiler.core.Contract;
import souther.compiler.core.ValueShape;
import souther.compiler.check.Sig;
import souther.compiler.check.SpecImplementation;
import souther.compiler.core.EnsuresEnforcement;
import souther.compiler.core.KernelSignatures;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.core.Composition;
import souther.compiler.core.Core;
import souther.compiler.core.GrowingFold;
import souther.compiler.coverage.WalkRewrite;

import souther.compiler.coverage.CoverageSites;
import souther.compiler.coverage.WalkProbe;
import souther.compiler.generated.ProbeImage;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.LinkageProjection;
import souther.compiler.jvm.MemberClasses;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.ValueName;
import java.lang.classfile.Annotation;
import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassSignature;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;
import java.lang.classfile.MethodSignature;
import java.lang.classfile.attribute.PermittedSubclassesAttribute;
import java.lang.classfile.attribute.RuntimeInvisibleAnnotationsAttribute;
import java.lang.classfile.attribute.SignatureAttribute;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.LinkedHashSet;
import java.util.Set;
import static souther.compiler.codegen.Descriptors.*;
import static souther.compiler.codegen.JvmTypes.*;

/**
 * The ClassFile-API backend (spec §jvm-output, §compiler-pipeline). Emits JVM bytecode directly for each
 * {@code data}: the value class (private ctor + invariant-checking
 * {@code __construct}) and nested {@code $Dec}/{@code $Enc} classes. Fields may reference
 * other data types; object decoders accumulate every field error (spec §case-propagation).
 */
public final class Backend {

    private final CodegenContext ctx;
    /** Aliases of {@link CodegenContext#pkg}/{@link CodegenContext#symbols}, read as bare names by
     * the code still living here. */
    private final String pkg;
    private final DerivedSymbols symbols;

    private final CodecGen codec;
    private final ValueClassGen value;
    /** The checker's elaborated bodies: what this emits from (issue #81). */
    private final Bodies.Elaborated checked;
    private final EnsuresGen ensures;

    /**
     * Every fn {@code module} emits a method for: what its source declared, and what it took on to
     * emit because it reaches a recursive helper it did not write.
     *
     * <p>The two are one question down here and two everywhere above. What may be walked, what must
     * be proven total, what the module publishes — each of those is about the declaring module and
     * reads the component the fn is in; a class being written is about neither, because a method is a
     * method.
     */
    private static List<Hir.FnDef> emitted(Hir.Module module) {
        List<Hir.FnDef> all = new ArrayList<>(module.fns());
        all.addAll(module.takenOn());
        return all;
    }

    private Backend(CodegenContext ctx, Bodies.Elaborated checked) {
        this.ctx = ctx;
        this.pkg = ctx.pkg;
        this.symbols = ctx.symbols;
        this.codec = new CodecGen(ctx);
        this.value = new ValueClassGen(ctx, codec);
        this.checked = checked;
        this.ensures = new EnsuresGen(ctx);
    }

    /**
     * Where {@code behavior}'s declared relation is checked.
     *
     * <p>Asked of the context, which is where the decision was put for the emitters to read. Kept
     * here as well it would be one decision in two fields filled from one argument, and the whole
     * point of there being one value is that there is one reading of it — a later change setting one
     * and not the other is a check emitted in a place the other half disagrees with.
     */
    private EnsuresEnforcement checkOf(ValueName.Behavior behavior) {
        return ctx.ensuresCheckOf(behavior);
    }

    /** The definition the checker elaborated for {@code name}, under the same invariant as
     * {@link #elaborated}. */
    private static EmittedDefinition emittedDefinition(Map<String, EmittedDefinition> definitions,
                                                       String name) {
        EmittedDefinition definition = definitions.get(name);
        if (definition == null) {
            throw new IllegalStateException("no elaborated body for `" + name + "`");
        }
        return definition;
    }

    /**
     * {@code body} as it is emitted: a walk whose list is another walk's answer is one loop with
     * it, unless the classes record what runs. Joined, the loop goes over the inner walk's list and
     * runs the outer step where the inner one adds, so it is neither walk of the two the source
     * wrote, and a rewrite of either one ({@link WalkRewrite}) would be a rewrite of neither. The
     * classes that measure keep each walk the loop it is; the others join them, which changes when
     * each step runs and no answer.
     */
    private Core emittedForm(Core body) {
        return ctx.measuring() ? body : GrowingFold.joins(body, ctx.symbols.theWalk());
    }

    /** The body the checker elaborated for {@code name}. Codegen runs only on a module that type
     * checked, and the check elaborates every body the backend emits, so a missing one is a compiler
     * invariant violation rather than something to emit around. */
    private static Core elaborated(Map<String, Core> bodies, String name) {
        Core body = bodies.get(name);
        if (body == null) {
            throw new IllegalStateException("no elaborated body for `" + name + "`");
        }
        return body;
    }

    /** {@code ACC_PUBLIC} when the module publishes the name, else 0. */
    private int pub(String name) {
        return ctx.pub(name);
    }

    /** Generates a module's classes. {@code symbols} covers own plus imported definitions;
     * {@code typePackage} maps an imported type or behavior name to its declaring module (spec §modules);
     * {@code requirements} says what each behavior takes injected and in
     * what order — the answer the example verifier reads too, so a fake reaches the parameter this
     * constructor binds it to; {@code checked} carries the type checker's elaborated bodies, which is what
     * the emitter reads instead of inferring types again; {@code shapes} says what a value of each
     * declared data is made of, what must hold of one and how the boundary checks each clause, which
     * is what a construction is refused by and a derived decoder reports with (spec §decoder-error),
     * and is the checker's answer rather than this emitter's;
     * {@code linkage} is where what every behavior, type and value these classes link against offers
     * is read, and where reading another module's is recorded — {@code symbols}, {@code published}
     * and {@code kinds} read into it too. Whether a behavior of the module is implemented, unwritten
     * or supplied by Java is read there as well, and nowhere else. */
    public static Emissions generate(Hir.Module module, DerivedSymbols symbols,
                                               PublishedDeclarations published,
                                               DeclarationKinds kinds,
                                               KernelSignatures kernels,
                                               Map<String, String> typePackage,
                                               Map<ValueName.Behavior, Sig> sigs,
                                               Map<String, List<BehaviorRequirement>> requirements,
                                               Bodies.Elaborated checked,
                                               Map<ValueName.Behavior, Composition> compositions,
                                               Map<TypeSymbol.AtModule, ValueShape> shapes,
                                               Map<ValueName.Behavior, EnsuresEnforcement> checks,
                                               Map<String, StandingSignature> standingCalls,
                                               TextsOfModules layouts,
                                               LinkageReader linkage) {
        return written(module, Optional.empty(), symbols, published, kinds, kernels, typePackage,
                sigs, requirements, checked, compositions, shapes, checks, standingCalls, layouts,
                linkage, Instrumentation.NONE);
    }

    /**
     * The same classes, counting what the code goes through and recording which arms it took, and
     * beside them the class {@code rows} are run on ({@link GeneratedClass.RowMethods}).
     *
     * <p>{@code module} is the model and {@code rows} is every definition emitted for its rows
     * alone. The class for them is emitted whether or not there are any, so whoever runs a method
     * of an evaluated module finds it on that class or on the one it extends.
     *
     * <p>An overload rather than a mode on the one signature, because these classes are not the
     * module's classes. They call into the compiler, they are never written out, and the only things
     * that ask for them are an evaluation and a measurement. Anything that ships goes through the
     * signature above and gets bytecode with no reference to either in it at all.
     *
     * <p>Where {@code instrumentation} asks for coverage, the arms numbered are the arms of
     * {@code checked}, and the plan that numbers them is made here from those bodies. The emitter
     * looks each node up by identity, so a plan of any other bodies addresses none of the nodes
     * being walked — which is why there is nowhere for a caller to supply one.
     */
    public static Emissions generate(Hir.Module module, List<Hir.FnDef> rows,
                                               DerivedSymbols symbols,
                                               PublishedDeclarations published,
                                               DeclarationKinds kinds,
                                               KernelSignatures kernels,
                                               Map<String, String> typePackage,
                                               Map<ValueName.Behavior, Sig> sigs,
                                               Map<String, List<BehaviorRequirement>> requirements,
                                               Bodies.Elaborated checked,
                                               Map<ValueName.Behavior, Composition> compositions,
                                               Map<TypeSymbol.AtModule, ValueShape> shapes,
                                               Map<ValueName.Behavior, EnsuresEnforcement> checks,
                                               Map<String, StandingSignature> standingCalls,
                                               TextsOfModules layouts,
                                               LinkageReader linkage,
                                               Instrumentation instrumentation) {
        return written(module, Optional.of(rows), symbols, published, kinds, kernels, typePackage,
                sigs, requirements, checked, compositions, shapes, checks, standingCalls, layouts,
                linkage, instrumentation);
    }

    private static Emissions written(Hir.Module module, Optional<List<Hir.FnDef>> rows,
                                     DerivedSymbols symbols,
                                     PublishedDeclarations published,
                                     DeclarationKinds kinds,
                                     KernelSignatures kernels,
                                     Map<String, String> typePackage,
                                     Map<ValueName.Behavior, Sig> sigs,
                                     Map<String, List<BehaviorRequirement>> requirements,
                                     Bodies.Elaborated checked,
                                     Map<ValueName.Behavior, Composition> compositions,
                                     Map<TypeSymbol.AtModule, ValueShape> shapes,
                                     Map<ValueName.Behavior, EnsuresEnforcement> checks,
                                     Map<String, StandingSignature> standingCalls,
                                     TextsOfModules layouts,
                                     LinkageReader linkage,
                                     Instrumentation instrumentation) {
        // The forks whose siblings a method could not hold, found by writing it and gathered across
        // as many writings as it takes: a method the JVM refuses only because of the siblings in it
        // is written again without them, so measuring a model never makes it a model that does not
        // compile. Which siblings went is what the classes carry, and the image says so.
        Set<Core> notCarrying = Collections.newSetFromMap(new IdentityHashMap<>());
        while (true) {
            try {
                return generating(module, rows, symbols, published, kinds, kernels, typePackage, sigs,
                        requirements, checked, compositions, shapes, checks, standingCalls,
                        layouts, linkage, instrumentation, notCarrying);
            } catch (CarriedPastTheMethod e) {
                // Each writing leaves out more, so this ends: a definition that is still too large
                // with nothing of its siblings in it is the model's to be told about.
                if (!notCarrying.addAll(e.forks())) {
                    throw e.limit();
                }
            } catch (IllegalArgumentException e) {
                // Something the writer would not hold, from a member no definition here claimed — a
                // synthesised class, a shared one. It belongs to the module, which is as near as
                // anything gets to naming it.
                throw asLimit(e, WrittenName.synthetic(module.name(), module.pos()));
            }
        }
    }

    /**
     * A definition the writer refused for its size while it carried siblings of the arms in it.
     *
     * <p>Not yet the author's: the siblings are this compiler's, there to measure the model, and a
     * method holding the model's own code without them may be one the JVM holds. So the module is
     * written again without them, and only a definition too large without them is said as one.
     *
     * <p>It carries the forks the definition wrote siblings in, and what the author is told if the
     * definition is too large without them.
     */
    private static final class CarriedPastTheMethod extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /** Caught within the one emission that threw it and never written anywhere. */
        private final transient List<Core> forks;

        private final RuntimeException limit;

        CarriedPastTheMethod(List<Core> forks, RuntimeException limit) {
            super(limit.getMessage(), null, false, false);
            this.forks = List.copyOf(forks);
            this.limit = limit;
        }

        List<Core> forks() {
            return forks;
        }

        RuntimeException limit() {
            return limit;
        }
    }

    private static Emissions generating(Hir.Module module, Optional<List<Hir.FnDef>> rows,
                                        DerivedSymbols symbols,
                                        PublishedDeclarations published,
                                        DeclarationKinds kinds,
                                        KernelSignatures kernels,
                                                  Map<String, String> typePackage,
                                                  Map<ValueName.Behavior, Sig> sigs,
                                                  Map<String, List<BehaviorRequirement>> requirements,
                                                  Bodies.Elaborated checked,
                                                  Map<ValueName.Behavior, Composition> compositions,
                                                  Map<TypeSymbol.AtModule, ValueShape> shapes,
                                                  Map<ValueName.Behavior, EnsuresEnforcement> checks,
                                                  Map<String, StandingSignature> standingCalls,
                                                  TextsOfModules layouts,
                                                  LinkageReader linkage,
                                                  Instrumentation instrumentation,
                                                  Set<Core> notCarrying) {
        Map<String, List<GeneratedClass>> caseToSums = new HashMap<>();
        for (Hir.Def def : module.defs()) {
            if (def instanceof Hir.SumData sum) {
                for (Hir.Name caseName : sum.cases()) {
                    caseToSums.computeIfAbsent(names(caseName).name(), k -> new ArrayList<>())
                            .add(new GeneratedClass.Value(sum.declares()));
                }
            }
        }
        // What the module emits as a method of its own rather than as a behavior — a value, a helper
        // left standing where it recurses, an entry (`LoweringRole.Emitted`) — is a static method on
        // the module's `$Fns` class, and what is emitted for its rows alone is one on `$Rows`.
        Set<String> behaviorNames = new HashSet<>();
        for (Hir.BehaviorDef bd : module.behaviors()) {
            behaviorNames.add(bd.name());
        }
        // Both components: a method is emitted for what the module declared and for what it took on
        // to emit, and by the time a class is written there is no difference between them.
        Map<String, Hir.FnDef> methods = new LinkedHashMap<>();
        for (Hir.FnDef fn : emitted(module)) {
            if (!behaviorNames.contains(fn.name())) {
                methods.put(fn.name(), fn);
            }
        }
        Map<String, Hir.FnDef> rowMethods = new LinkedHashMap<>();
        rows.orElse(List.of()).forEach(fn -> rowMethods.put(fn.name(), fn));
        // What a name wraps is read off the declarations, for the check a codec's expressions are
        // elaborated in, so each declaration read through it is recorded as one the classes were
        // built against. How a value is compared is not read through it: that is read off the
        // projection of the declared type compared, which says it.
        CodegenContext ctx = new CodegenContext(module.name(), symbols, published, kinds,
                NewtypeInners.asWritten(symbols), kernels,
                caseToSums, typePackage,
                module.published(), standingCalls, layouts,
                module.pos().quotedFrom(), linkage);
        ctx.setValueShapes(shapes);
        ctx.setEnsuresChecks(checks);
        // The one place a coverage plan is made, and it is made from the bodies about to be emitted.
        // Every number the emitter writes into the bytecode and every number a report reads back
        // comes from this call, so there is no second numbering for either of them to disagree with.
        CoverageSites.Plan coverage = instrumentation.measuresCoverage()
                ? checked.plan() : CoverageSites.Plan.NONE;
        // Said off what was asked for and not off what the plan came to hold. A module whose bodies
        // have no arm to number is a module a run leaves an empty account of, which is not the same
        // as one a run leaves no account of at all.
        // And which siblings the classes carry, which is the plan's less the forks a method could not
        // hold them in: what a run may ask for is what was written, and a reading of the runs is
        // handed this image rather than the plan for that reason.
        // A walk's switch is left out with the siblings of the method it stands in, for the same
        // reason, and the walk is then one no run can be asked to rewrite.
        Set<Integer> leftOut = new HashSet<>();
        Set<Integer> walksLeftOut = new HashSet<>();
        for (Core node : notCarrying) {
            Optional<WalkProbe> walk = coverage.walkSiteOf(node);
            if (walk.isPresent()) {
                walksLeftOut.add(walk.get().raw());
                continue;
            }
            for (int site : coverage.probesOf(node)) {
                if (site != CoverageSites.NO_SITE) {
                    leftOut.add(site);
                }
            }
        }
        ProbeImage probes = instrumentation.measuresCoverage()
                ? new ProbeImage.Instrumented(coverage.identity(),
                        coverage.replacements().carryingNothingAt(leftOut),
                        coverage.walkRewrites().carryingNothingAt(walksLeftOut))
                : new ProbeImage.Uninstrumented();
        ctx.setCoveragePlan(coverage);
        ctx.setNotCarrying(notCarrying);
        ctx.setCounting(instrumentation.counting());
        ctx.setSayingWhereRunsStop(instrumentation.saysWhereRunsStop());
        ctx.setMethodsOn(new GeneratedClass.Helpers(module.name()));
        Backend b = new Backend(ctx, checked);
        // Before anything is written: a declaration wide enough that its generated method cannot hold
        // its arguments produces a class the JVM refuses at load time, and nothing downstream notices.
        Map<String, Hir.FnDef> everyMethod = new LinkedHashMap<>(methods);
        everyMethod.putAll(rowMethods);
        JvmLimits.checkParameterSlots(module, ctx, everyMethod, sigs, requirements);
        // That no two classes this module is generated as are one is settled by the check, before a
        // module reaches here (JvmClassNames); a second writing of one name is the emissions' own
        // refusal.
        // A behavior whose output is an anonymous union gets a generated sealed interface, the
        // Result of its class, that its cases implement (spec §jvm-anonymous-union). Register those case->interface links
        // in caseToSums before the data classes are generated, so each case class picks the interface
        // up in withInterfaceSymbols. The interface classes themselves are emitted below.
        Map<GeneratedClass.BehaviorResult, Boundary.Alternatives> behaviorResults =
                b.behaviorResultInterfaces(module, sigs);
        // A case class carries the result unions it belongs to as interfaces it implements, and that
        // list is settled when its own module is generated. A member this module declared takes the
        // interface on itself. A primitive and a type another module emitted cannot: `java.lang.Long`
        // is the JDK's, and giving an imported class an interface from here would make a module's
        // bytecode depend on which modules import it — the mirror of what ADR-0024 refuses. Such a
        // member reaches the union through a bridge case this module emits instead (ADR-0057).
        Map<TypeSymbol, List<GeneratedClass.BehaviorResult>> bridgeCases = new LinkedHashMap<>();
        behaviorResults.forEach((union, alternatives) -> {
            for (TypeSymbol member : alternatives.atoms()) {
                if (b.ctx.isLocalMember(member)) {
                    caseToSums.computeIfAbsent(member.name(), k -> new ArrayList<>()).add(union);
                } else {
                    bridgeCases.computeIfAbsent(member, k -> new ArrayList<>()).add(union);
                }
            }
        });
        Emissions out = new Emissions(module.name(), probes);
        behaviorResults.forEach((union, alternatives) -> {
            // the union and its encoder belong to the behavior whose output they are, not to the
            // module, though the behavior did not write them
            Hir.BehaviorDef owner = b.behaviorNamed(module, union.behavior());
            emitting(ctx, owner.written(), () -> {
                out.put(union, b.generateBehaviorResult(union, alternatives));
                out.put(new GeneratedClass.Encoder(union),
                        b.codec.generateResultUnionEncoder(union, alternatives));
                out.put(new GeneratedClass.Codec(union),
                        b.codec.generateResultUnionCodec(union, alternatives));
            });
        });
        // A bridge case is shared by every union that reaches its member, so no one behavior owns it;
        // it is left to the module, which the outermost boundary answers for.
        bridgeCases.forEach((member, unions) ->
                out.put(new GeneratedClass.BridgeCase(module.name(), member),
                        b.value.generateBridgeCase(member, unions)));
        for (Hir.Def def : module.defs()) {
            emitting(ctx, def.written(), () -> {
                switch (def) {
                    case Hir.Data data -> b.value.generateData(data, out);
                    case Hir.SumData sum -> b.value.generateSum(sum, out);
                    case Hir.UnitData unit -> b.value.generateUnit(unit, out);
                }
            });
        }
        // Injection targets (spec §injected-behavior): the module's own become an abstract base class a
        // Java implementation extends (§java-base-class). Imported injection targets (their base lives
        // in the declaring module) are requirements too, so a composition here injects and binds them
        // (spec §composition-with-requirements) — but no base is generated for them here.
        //
        // Whether a behavior is one of these is the whole of what decides whether a class holding it
        // reads it from a field or builds it. Being held as a field by something else does not make
        // a behavior injected: one may be a dependency of one behavior and a stage another builds.
        //
        // Beside them, and not among them: a behavior Souther is to implement and nobody has is
        // nothing to inject — no base is emitted for it, so there is nothing a caller could be handed.
        for (Hir.BehaviorDef bd : module.behaviors()) {
            ValueName.Behavior declared = new ValueName.Behavior(module.name(), bd.name());
            if (bd instanceof Hir.SpecBehavior spec && ctx.behavior(declared).realization()
                    == LinkageProjection.Realization.SUPPLIED_BY_JAVA) {
                List<Type> reqParams = new ArrayList<>();
                for (Hir.Param p : spec.params()) {
                    reqParams.add(b.successType(p.type()));
                }
                // Unit output cases get a no-arg factory (a unit has nothing to validate, so it is
                // built directly). A field-bearing constructed type gets a typed factory, but only
                // when the behavior declares it in `constructs` — that declaration is the authority
                // to build it (spec §asymmetric-interop), and unlike a unit it cannot be told apart from a decoded
                // pass-through output (会員) by shape alone.
                List<TypeSymbol> unitCases = new ArrayList<>();
                for (Hir.TypeTerm term : spec.ret().cases()) {
                    if (term instanceof Hir.TypeRef t && t.denotes() instanceof Type.Ref r
                            && b.symbols.declaredNode(r.name()) instanceof Hir.UnitData) {
                        unitCases.add(r.name());
                    }
                }
                List<TypeSymbol> dataConstructs = new ArrayList<>();
                Set<TypeSymbol> seenConstruct = new HashSet<>();
                if (spec.constructs() != null) {
                    for (Hir.Name tn : spec.constructs()) {
                        // a field-bearing data or newtype; de-duplicated so a repeated `constructs`
                        // entry does not emit the factory method twice (a duplicate-method class file)
                        if (b.symbols.declaredNode(names(tn)) instanceof Hir.Data
                                && seenConstruct.add(names(tn))) {
                            dataConstructs.add(names(tn));
                        }
                    }
                }
                emitting(ctx, spec.written(), () ->
                        out.put(new GeneratedClass.BehaviorInterface(module.name(), spec.name()),
                                b.generateRequiredBase(spec.name(), unitCases, dataConstructs,
                                        reqParams, b.successType(spec.ret()))));
            }
        }
        // What each behavior of this module takes injected, worked out once and read here and at an
        // example (Bodies.Requirements): the order is this constructor's parameter order. A stage
        // another module declares is built by what its projection says it is built with, and how
        // every behavior a class here holds is held is what its projection says too.
        Map<ValueName.Behavior, List<ValueName.Behavior>> behaviorDeps = new LinkedHashMap<>();
        for (Map.Entry<String, List<BehaviorRequirement>> e : requirements.entrySet()) {
            behaviorDeps.put(new ValueName.Behavior(module.name(), e.getKey()),
                    Requirements.names(e.getValue()));
        }
        // Which definition implements each behavior, and which of that definition's parameters are
        // the declared inputs, asked once for the module rather than worked out here: the snapshot's
        // assembler reads its binders from the same answer, so which local an input arrives in
        // cannot be one thing there and another here.
        Map<String, SpecImplementation.Implemented> implementations =
                SpecImplementation.implementationsOf(module);
        for (Hir.BehaviorDef bd : module.behaviors()) {
            emitting(ctx, bd.written(), () -> {
                // The class a declared relation is checked by, emitted by the module that declares
                // it whichever of the two places the check is called from. A crossing is in the
                // caller's bytecode and calls this one, so the rule has one home and a caller has
                // nothing of it to restate.
                ValueName.Behavior named = new ValueName.Behavior(module.name(), bd.name());
                Contract contract = b.checkOf(named).contract();
                if (contract != null) {
                    out.put(new GeneratedClass.Ensures(
                                    new GeneratedClass.BehaviorInterface(module.name(), bd.name())),
                            b.ensures.generate(contract));
                }
                switch (bd) {
                    case Hir.SpecBehavior spec -> {
                        // What this behavior is decided by its projection, which is where the
                        // module's classification reaches the classes. The definition is what an
                        // implemented one is emitted from, and is asked for only there: whether
                        // one is at hand says nothing of which of the three this is.
                        switch (ctx.behavior(named).realization()) {
                            case IMPLEMENTED -> {
                                // Bodies arrive with their helper calls already inlined (the Lower
                                // stage, ADR-0021), and are emitted as-is.
                                // The logic, where this elaboration entitles a class for it. What
                                // it entitles is the emission, and it is asked here rather than
                                // worked out beside it — so what is emitted and what the
                                // elaboration was numbered over cannot be two answers. The bodies
                                // it holds are not that question: a body may be here for a
                                // behavior whose implementation this image may not carry, and a
                                // composition has no body at all.
                                if (checked.emitsTheImplementationOf(spec.name())) {
                                    SpecImplementation.Implemented implemented =
                                            implementations.get(spec.name());
                                    // What this emitter takes, said here rather than by the
                                    // reading that divided the parameters: an editor reads a
                                    // definition whose parameters do not line up and answers what
                                    // it can about it, and this may not run on one at all. The
                                    // division is the same either way; what differs is who may
                                    // act on it.
                                    if (!implemented.hasCompleteShape()) {
                                        throw new IllegalStateException("`" + module.name() + "."
                                                + spec.name() + "` is emitted from an"
                                                + " implementation whose parameters the"
                                                + " declaration does not account for");
                                    }
                                    // a fn-implemented behavior: the $Impl holds the logic, the
                                    // public interface (behaviorClass) is what Java code declares
                                    // (spec §jvm-anonymous-union).
                                    out.put(new GeneratedClass.BehaviorImpl(module.name(),
                                                    spec.name()),
                                            b.generateSpecFn(spec, implemented));
                                } else {
                                    // Written down where it is decided. What is missing from the
                                    // classes cannot say whether this compile owed one, and a row
                                    // about the behavior is told two different things by the two
                                    // answers.
                                    out.leftOut(spec.name());
                                }
                                // The declaration whether or not the logic behind it is here, so
                                // what this module offers a caller is what its source says either
                                // way.
                                List<Type> pts = new ArrayList<>();
                                for (Hir.Param p : spec.params()) {
                                    pts.add(b.successType(p.type()));
                                }
                                out.put(new GeneratedClass.BehaviorInterface(module.name(),
                                                spec.name()),
                                        b.generateBehaviorInterface(spec.name(), pts,
                                                b.successType(spec.ret()), requiredBy(spec)));
                            }
                            case UNWRITTEN -> {
                                // Souther's to implement and not written (spec
                                // §unwritten-behavior). The declaration is emitted so its name
                                // exists; nothing that would need the body it has not got is.
                                List<Type> pts = new ArrayList<>();
                                for (Hir.Param p : spec.params()) {
                                    pts.add(b.successType(p.type()));
                                }
                                out.put(new GeneratedClass.BehaviorInterface(module.name(),
                                                spec.name()),
                                        b.generateUnwrittenBehaviorInterface(spec.name(), pts,
                                                b.successType(spec.ret())));
                            }
                            case SUPPLIED_BY_JAVA -> {
                                // Its abstract base was generated above (spec §java-base-class).
                            }
                        }
                    }
                    case Hir.PipeBehavior pipe -> {
                        // The same question the body above asks, and asked of the same answer. A
                        // composition applies its stages by constructing their implementations, so
                        // one whose stage is not in this image is a class referencing a class
                        // nothing emitted.
                        if (checked.emitsTheImplementationOf(pipe.name())) {
                            out.put(new GeneratedClass.BehaviorImpl(module.name(), pipe.name()),
                                    b.generatePipe(pipe, composedOf(compositions, named), sigs,
                                            behaviorDeps));
                        } else {
                            out.leftOut(pipe.name());
                        }
                        Sig sig = declaredSig(module.name(), pipe, sigs);
                        out.put(new GeneratedClass.BehaviorInterface(module.name(), pipe.name()),
                                b.generateBehaviorInterface(pipe.name(), sig.inputTypes(), sig.outputType(),
                                        constructionRequirementsOf(behaviorDeps, named)));
                    }
                }
            });
        }
        if (!methods.isEmpty()) {
            // Another class extends it where the rows are emitted, and is there whatever they are:
            // the model's class says the same with rows and without.
            b.emitMethods(module, methods, Optional.empty(),
                    rows.isPresent() ? 0 : ClassFile.ACC_FINAL, out);
        }
        // Which definition is the entry of which value is what its role says. The name it is emitted
        // under is an address and is never read back for a meaning.
        Map<String, ValueName.Helper> entries = new LinkedHashMap<>();
        for (Hir.FnDef fn : methods.values()) {
            if (fn.role() instanceof DefinitionRole.PublishedValueEntry entry) {
                entries.put(fn.name(), entry.of());
            }
        }
        if (!entries.isEmpty()) {
            out.put(new GeneratedClass.Values(module.name()), b.generateValues(entries));
        }
        out.putAll(ctx.takeSynthClasses());   // escaping lambdas compiled to Fn classes (spec §blocks)
        out.nested(linkage);
        if (rows.isPresent()) {
            out.theModelIsWhole();
            Optional<ClassDesc> theModels =
                    methods.isEmpty() ? Optional.empty() : Optional.of(ctx.methodsOn());
            ctx.setMethodsOn(new GeneratedClass.RowMethods(module.name()));
            b.emitMethods(module, rowMethods, theModels, ClassFile.ACC_FINAL, out);
            out.putAll(ctx.takeSynthClasses());
        }
        // Every site the plan numbered has to be in the bytecode. A missing arm comes back as an arm
        // no row goes through and a missing comparison as a line no row reached, and both read as the
        // model being short of rows rather than the measurement being short of probes. A body the
        // emitter walks without counting is how that happens, and it is silent at the site — so it is
        // caught here, where the plan and what was emitted can be compared.
        List<Integer> missed = b.ctx.plannedButNotEmitted();
        if (!missed.isEmpty()) {
            throw new IllegalStateException("the plan numbered " + missed.size()
                    + " site(s) that nothing emitted: " + missed
                    + "; a body was walked without counting what it holds");
        }
        out.linked(linkage.recordsProvided(), linkage.recordsRead());
        return out;
    }

    /**
     * Emits {@code methods} on the class the context has them call one another on, extending
     * {@code superclass} where there is one.
     *
     * <p>The methods share one class, so the writer names a method rather than a definition: a
     * method it would not write is the definition whose name it is, and a pool it would not hold
     * belongs to all of them and so to the module. So does a text too long for a constant: one
     * writer refuses it as the method is written and another only as the class is, and the
     * definition it is said at may not turn on which JDK runs this.
     */
    private void emitMethods(Hir.Module module, Map<String, Hir.FnDef> methods,
                             Optional<ClassDesc> superclass, int flags, Emissions out) {
        int from = ctx.carriedCount();
        try {
            out.put(ctx.holdingMethods(), generateMethods(methods, superclass, flags));
        } catch (IllegalArgumentException e) {
            JvmLimits.Exceeded exceeded = JvmLimits.exceeded(e);
            Hir.FnDef helper = exceeded == null ? null : helperNamed(methods, exceeded.method());
            throw refusedFor(ctx, from, e, helper == null
                    ? asLimit(e, WrittenName.synthetic(module.name(), module.pos()))
                    : asLimit(e, helper.written()));
        }
    }

    /**
     * Emits one definition, saying what the class file writer would not hold as that definition.
     *
     * <p>How long a method is and how many constants a class refers to are not known before it is
     * written, so unlike an argument count they cannot be checked at the declaration. What the writer
     * says names its own rule and the method it was writing, and the author has no way back from
     * either to what they wrote — so it is said here, where the definition being emitted is in hand.
     * A refusal that names no limit is not this compiler's to answer for and goes on unchanged.
     *
     * <p>Unless the definition carried siblings of its arms. Those are this compiler's, written to
     * measure the model, so a class past a count the JVM sets with them in it is not yet the
     * author's to be told about: it is written again without them ({@link CarriedPastTheMethod}).
     */
    private static void emitting(CodegenContext ctx, WrittenName written, Runnable emit) {
        int from = ctx.carriedCount();
        try {
            emit.run();
        } catch (IllegalArgumentException e) {
            throw refusedFor(ctx, from, e, asLimit(e, written));
        }
    }

    /**
     * What a refusal of the writer is, given which forks the definition carried siblings in since
     * {@code from}: one to write again without them where it went past a count and carried some,
     * and {@code said} otherwise.
     *
     * <p>Any count, not only the length of a method. A sibling's body adds constants as well as
     * instructions, and each emission here writes whole classes, so a pool that overflowed did so
     * in a class these forks are in. A text too long for a constant is not among them: a sibling is
     * another arm of the same fork, so its texts are the author's, already in the class without it.
     */
    private static RuntimeException refusedFor(CodegenContext ctx, int from,
                                               IllegalArgumentException e, RuntimeException said) {
        List<Core> carried = ctx.carriedSince(from);
        return JvmLimits.exceeded(e) instanceof JvmLimits.Counted && !carried.isEmpty()
                ? new CarriedPastTheMethod(carried, said) : said;
    }

    /**
     * The refusal as the diagnostic for {@code written}, or unchanged where it names no limit this
     * compiler answers for.
     *
     * <p>Open to what writes onto a class after the backend has emitted it. What a module carries
     * for its readers is written onto its classes afterwards, and the class file refuses that by the
     * same rules as anything emitted here.
     */
    public static RuntimeException asLimit(IllegalArgumentException e, WrittenName written) {
        JvmLimits.Exceeded exceeded = JvmLimits.exceeded(e);
        return exceeded == null ? e : JvmLimits.tooLarge(exceeded, written);
    }

    /** The one of {@code helpers} emitted as {@code method}, or null if the name is not one of
     *  theirs. */
    private static Hir.FnDef helperNamed(Map<String, Hir.FnDef> helpers, String method) {
        if (method == null) {
            return null;
        }
        for (Hir.FnDef helper : helpers.values()) {
            if (CodegenContext.helperMethod(helper.name()).equals(method)) {
                return helper;
            }
        }
        return null;
    }

    /** The method a definition is emitted as, for a caller outside this package: an
     * {@code example} run looks its operand's method up by name, and the name is decided in one
     * place. */
    public static String helperMethod(String helper) {
        return CodegenContext.helperMethod(helper);
    }

    /** The {@code $Ensures} method checking an answer, and with {@code byCase} the one checking a
     * case, for a caller outside this package: a row validating a fixture runs it. */
    public static String ensuresCheck(boolean byCase) {
        return byCase ? EnsuresGen.CHECK_CASE : EnsuresGen.CHECK;
    }

    /** The {@code $Ctfe} method checking the whole invariant, for a caller outside this package: the
     * compile-time check of a constant construction. */
    public static String invariantCheck() {
        return ValueClassGen.CTFE_CHECK;
    }

    /** The {@code $Ctfe} method checking the clause declared {@code i}th, for a caller outside this
     * package: the compile-time check of a constant construction asks one clause at a time, so that a
     * constant the compiler rejects names the rule it broke. */
    public static String clauseCheck(int index) {
        return ValueClassGen.ctfeClauseCheck(index);
    }

    /**
     * Emits what the module runs as methods of its own as {@code static} methods on a package-private
     * class, {@code $Fns} for the model's and {@code $Rows} for what only its rows run (spec
     * §fn-declaration). Each parameter and the return are boxed as
     * {@code Object} across the method boundary, unboxed on entry and boxed on return, so a self- or
     * mutual call of a helper is a plain {@code invokestatic} — the recursion the inliner cannot
     * express. The body is emitted through the same {@code emitTail} path a behavior uses; none of
     * these is a behavior, so none has injected fields.
     *
     * <p>A value's method records where a run went through it, as a behavior's body does: the plan
     * numbered its places ({@link EmittedDefinition#onARun()}). A helper a run passes through
     * records which way each of its comparisons came out and nothing of its arms, which is what the
     * plan numbered of it. The others are numbered nowhere, and are emitted without a probe.
     */
    private byte[] generateMethods(Map<String, Hir.FnDef> methods, Optional<ClassDesc> superclass,
                                   int flags) {
        ClassDesc cdFns = ctx.methodsOn();
        return ctx.build(cdFns, cb -> {
            cb.withFlags(flags | ClassFile.ACC_SUPER);   // package-private, not exposed
            superclass.ifPresent(cb::withSuperclass);
            for (Hir.FnDef h : methods.values()) {
                EmittedDefinition definition = emittedDefinition(checked.emittedDefinitions(),
                        h.name());
                int n = definition.parameters().size();
                ClassDesc[] params = new ClassDesc[n];
                java.util.Arrays.fill(params, CD_Object);
                MethodTypeDesc desc = MethodTypeDesc.of(CD_Object, params);
                String called = CodegenContext.helperMethod(h.name());
                // Where the depth is counted, what every caller reaches is the counting wrapper and the
                // body moves aside. A recursive call is an `invokestatic` of the called name (a tail
                // call to the same helper loops instead and adds no frame), so putting the counting
                // there is what makes a recursion count itself however it is reached — from a row, from
                // a fixture's helper, or from another helper in its group. The body's name holds
                // `$$`, which the name of no definition comes to: a qualified name's dots are
                // each one `$` between two parts, so `X$$body` is not the `X.body` of anything.
                // The body set aside is called by its wrapper alone, so it is private. What callers
                // reach is the module's own: a helper another module uses is carried into that
                // module's own, so no caller is in another package.
                String emitted = ctx.counting() ? called + "$$body" : called;
                if (ctx.counting()) {
                    cb.withMethodBody(called, desc, ClassFile.ACC_SYNTHETIC | ClassFile.ACC_STATIC,
                            code -> emitDepthCounted(code, cdFns, emitted, desc, n));
                }
                cb.withMethodBody(emitted, desc, ClassFile.ACC_STATIC
                        | (ctx.counting() ? ClassFile.ACC_PRIVATE : ClassFile.ACC_SYNTHETIC),
                        code -> {
                    BodyGen gen = new BodyGen(ctx, code, null, cdFns, n,
                            switch (definition.onARun()) {
                                case PLACES_COUNTED -> Places.COUNTED;
                                case PASSED_THROUGH -> Places.COMPARISONS;
                                case APART -> Places.NUMBERED_NOWHERE;
                            });
                    for (int i = 0; i < n; i++) {
                        // a function parameter arrives as an Fn value (a closure); every other parameter
                        // as its boxed value. The type is the one the check settled for it.
                        EmittedDefinition.Parameter parameter = definition.parameters().get(i);
                        Type pt = parameter.type();
                        code.aload(i);
                        int slot = gen.slot(pt);
                        unbox(code, pt, slot);
                        gen.bind(parameter.binder(), slot, pt);
                    }
                    // A tail-position call to this same helper loops back here instead of recursing,
                    // so a self-tail-recursive helper runs in constant stack.
                    gen.beginSelfRecursion(h.name(),
                            definition.parameters().stream()
                                    .map(EmittedDefinition.Parameter::binder).toList());
                    // a recursive helper declares its return type; thread it so a tail-position fold
                    // over an empty seed materialises its step at the declared type, not a bottom (#70)
                    Type helperReturn = h.declaredReturn() == null ? null : successType(h.declaredReturn());
                    gen.emitTail(emittedForm(definition.body()), cdFns, Set.of(), helperReturn);
                });
            }
        });
    }

    /**
     * Emits the class another module reads this module's published values through: one public
     * static method per value, named as the value is, that answers with what the value's entry on
     * {@code $Fns} answers with.
     *
     * <p>The entry is where the value is built, in a region of its own that binds what the value
     * needs once. This only hands it on across the module boundary, which is why it is the only
     * public member: the class the bodies are on stays package-private.
     */
    private byte[] generateValues(Map<String, ValueName.Helper> entries) {
        ClassDesc cdFns = ctx.cd(new GeneratedClass.Helpers(pkg));
        ClassDesc cdValues = ctx.cd(new GeneratedClass.Values(pkg));
        MethodTypeDesc desc = MethodTypeDesc.of(CD_Object);
        return ctx.build(cdValues, cb -> {
            cb.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER
                    | ClassFile.ACC_SYNTHETIC);
            // An entry exists only for a value the module exposes, so each is public: it is what
            // another module calls. It is called by the value's own name and runs the definition
            // the module emitted for it.
            entries.forEach((method, value) -> cb.withMethodBody(value.name(), desc,
                    ClassFile.ACC_STATIC | ClassFile.ACC_SYNTHETIC | ClassFile.ACC_PUBLIC,
                    code -> {
                        code.invokestatic(cdFns, CodegenContext.helperMethod(method), desc);
                        code.areturn();
                    }));
        });
    }

    /**
     * The helper as its callers reach it while an evaluation is counting: one frame counted in, the
     * body applied, and the frame counted out however the body leaves.
     *
     * <p>A wrapper rather than counting inside the body, because leaving has to be counted on every
     * path out and the body has many — every arm of every {@code match} returns on its own. One
     * catch-all handler around one call says the same thing once, and says it for the exceptional path
     * as well, which is the path that matters: a row is given up on by an exception thrown from inside
     * the code, so the depth of a helper it was inside has to come back down as that leaves.
     *
     * <p>Counting the depth is not the same as counting the steps, and neither stands in for the
     * other. A recursion that goes deep in few steps is stopped by this before the stack it runs on
     * runs out, which is what stops how deep it may go from being an answer the JVM gives.
     */
    private static void emitDepthCounted(CodeBuilder code, ClassDesc owner, String body,
                                         MethodTypeDesc desc, int arity) {
        Label from = code.newLabel();
        Label to = code.newLabel();
        Label unwinding = code.newLabel();
        code.invokestatic(CD_EvaluationContext, "enter", MTD_EvaluationContext_count);
        code.labelBinding(from);
        for (int i = 0; i < arity; i++) {
            code.aload(i);
        }
        code.invokestatic(owner, body, desc);
        code.labelBinding(to);
        code.invokestatic(CD_EvaluationContext, "leave", MTD_EvaluationContext_count);
        code.areturn();
        code.exceptionCatchAll(from, to, unwinding);
        code.labelBinding(unwinding);
        code.astore(arity);
        code.invokestatic(CD_EvaluationContext, "leave", MTD_EvaluationContext_count);
        code.aload(arity);
        code.athrow();
    }

    /** Emits injected required-behavior fields plus the matching constructor (or a no-arg ctor) on a
     * behavior's {@code $Impl}. The {@code of()}/{@code bind()} factories live on the public interface
     * ({@link #emitBehaviorFactory}), not here. */
    private void emitInjection(ClassBuilder cb, ClassDesc cdX, ValueName.Behavior own,
                               InjectionSlots held) {
        List<ValueName.Behavior> takes = new ArrayList<>();
        List<ClassDesc> params = new ArrayList<>();
        for (InjectionSlots.Slot slot : held.all()) {
            takes.add(slot.dependency());
            params.add(slot.type());
        }
        MethodTypeDesc ctorDesc = BehaviorAbi.constructor(params);
        itIsBuiltAsItsProjectionSays(own, takes, ctorDesc);
        if (held.isEmpty()) {
            emitPublicCtor(cb);
            return;
        }
        for (InjectionSlots.Slot slot : held.all()) {
            // a multi-input required behavior is stored as its own base class (invokevirtual), not the
            // unary Behavior — see CodegenContext.requiredFieldType
            // Read by this class alone: a lambda it builds is handed the dependency and keeps it.
            cb.withField(slot.fieldName(), slot.type(), ClassFile.ACC_PRIVATE | ClassFile.ACC_FINAL);
        }
        cb.withMethodBody("<init>", ctorDesc, ClassFile.ACC_PUBLIC, code -> {
            code.aload(0);
            code.invokespecial(CD_Object, "<init>", MTD_void);
            for (int i = 0; i < held.all().size(); i++) {
                InjectionSlots.Slot slot = held.all().get(i);
                code.aload(0);
                code.aload(i + 1);
                code.putfield(cdX, slot.fieldName(), slot.type());
            }
            code.return_();
        });
    }

    /**
     * That the implementation of {@code own} being emitted takes what its projection says a class
     * elsewhere builds it with.
     *
     * <p>What a class elsewhere links against is the projection, which this module records it
     * provides; the class is emitted from the slots the implementation holds. The two are made by one
     * rule from one answer about what each dependency is held as, so they agree — and where they do
     * not, this compiler has two answers to what the module offers, and the one a reader was told is
     * the one its classes do not have.
     */
    private void itIsBuiltAsItsProjectionSays(ValueName.Behavior own,
                                              List<ValueName.Behavior> takes,
                                              MethodTypeDesc constructor) {
        LinkageProjection.Construction said = ctx.behavior(own).construction().orElseThrow(() ->
                new IllegalStateException("`" + own + "` is emitted with an implementation its"
                        + " projection says it has none of"));
        if (!said.dependencies().equals(takes)
                || !said.constructor().equals(constructor.descriptorString())) {
            throw new IllegalStateException("`" + own + "` is emitted taking " + takes + " through "
                    + constructor.descriptorString() + ", and its projection says "
                    + said.dependencies() + " through " + said.constructor());
        }
    }

    /**
     * Emits the static factory a Java caller uses to build a fn/pipe behavior, on its public
     * interface (spec §jvm-behavior). {@code of()} for a behavior with no {@code depends on}; {@code bind(<named
     * required interfaces>)} for one that injects dependencies. Both return the interface type and
     * construct the {@code $Impl}, so the caller never names the implementation class.
     */
    private void emitBehaviorFactory(ClassBuilder cb, ClassDesc cdI, ClassDesc cdImpl,
                                     List<ValueName.Behavior> requireds) {
        if (requireds.isEmpty()) {
            cb.withMethodBody("of", MethodTypeDesc.of(cdI),
                    ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> {
                        code.new_(cdImpl);
                        code.dup();
                        code.invokespecial(cdImpl, "<init>", MTD_void);
                        code.areturn();
                    });
            return;
        }
        ClassDesc[] bindParams = new ClassDesc[requireds.size()];
        ClassDesc[] ctorParams = new ClassDesc[requireds.size()];
        for (int i = 0; i < requireds.size(); i++) {
            bindParams[i] = cdBehavior(requireds.get(i));   // the required's public interface / base
            ctorParams[i] = ctx.requiredFieldType(requireds.get(i));
        }
        MethodTypeDesc ctorDesc = MethodTypeDesc.of(ConstantDescs.CD_void, ctorParams);
        cb.withMethodBody("bind", MethodTypeDesc.of(cdI, bindParams),
                ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> {
                    code.new_(cdImpl);
                    code.dup();
                    for (int i = 0; i < requireds.size(); i++) {
                        code.aload(i);
                    }
                    code.invokespecial(cdImpl, "<init>", ctorDesc);
                    code.areturn();
                });
    }

    /**
     * Generates the abstract base class for a required behavior (spec §java-base-class): an abstract
     * {@code Behavior} that a Java implementation extends. The base exposes a {@code protected}
     * factory for what the implementation may build (spec §closed-construction). The two kinds are sourced differently.
     * A unit output case gets a no-arg factory: a unit has no invariant to validate, so it is built
     * directly, and it is taken from the output cases (an injected behavior may leave {@code constructs}
     * implicit, and a unit is safe to hand out either way). A field-bearing type gets a typed factory
     * built through its {@code __construct} so the invariant is checked, but only when the behavior
     * declares it in {@code constructs}: that declaration is the authority to build it (spec §asymmetric-interop), and
     * unlike a unit it cannot be told apart from a decoded pass-through output by shape alone. The typed
     * factory lets the implementation compose already-held values into its declared output without
     * round-tripping through the decoder. The data constructors stay non-public, so a subclass builds
     * exactly these and nothing else, from any package.
     *
     * <p>When both the input and output map to a concrete reference type, the base carries a generic {@code
     * Behavior<In, Out>} signature (spec §jvm-anonymous-union, §jvm-behavior) — {@code Out} is the behavior's
     * {@code Result} interface for an anonymous union output — so a Java author writes the real return type
     * rather than {@code Object}. If either side is a list/option/map (no single reference class), the
     * signature is omitted and the raw interface stands.
     */
    private byte[] generateRequiredBase(String name, List<TypeSymbol> unitCases, List<TypeSymbol> dataConstructs,
                                        List<Type> paramTypes, Type retType) {
        ClassDesc cdR = cdBehavior(name);
        // Injected-vs-unary is orthogonal to composition: one input is the unary Behavior<In,Out> (so
        // it can follow an arrow); any other count is a standalone abstract class with a typed
        // apply(A,B,...) — a first stage but never a later one — the same param-count branch a fn
        // behavior takes in generateBehaviorInterface. A `() -> R` produces rather than transforms:
        // there is no input to hand it, so it declares `apply()` instead of taking a value it ignores.
        boolean single = paramTypes.size() == 1;
        return ctx.build(cdR, cb -> {
            cb.withFlags(BehaviorAbi.classModifiers(
                    LinkageProjection.Realization.SUPPLIED_BY_JAVA, pub(name) != 0)
                    | ClassFile.ACC_SUPER);
            if (single) {
                withBehaviorSignature(cb, paramTypes.get(0), retType, name);
                cb.withInterfaceSymbols(CD_Behavior);
            } else {
                emitAbstractApply(cb, name, paramTypes, retType);
            }
            // protected no-arg ctor so subclasses in any package can call super()
            cb.withMethodBody("<init>", MTD_void, ClassFile.ACC_PROTECTED, code -> {
                code.aload(0);
                code.invokespecial(CD_Object, "<init>", MTD_void);
                code.return_();
            });
            for (TypeSymbol caseName : unitCases) {
                emitUnitFactory(cb, caseName);
            }
            for (TypeSymbol construct : dataConstructs) {   // a field-bearing data or a newtype
                emitDataFactory(cb, construct);
            }
        });
    }

    /** A no-arg factory for a unit case: the type has exactly one value, so it hands that out. */
    private void emitUnitFactory(ClassBuilder cb, TypeSymbol typeName) {
        ClassDesc caseCd = ctx.cd(typeName);
        cb.withMethodBody(SoutherJvmAbi.factoryOf(typeName), MethodTypeDesc.of(caseCd),
                ClassFile.ACC_PROTECTED | ClassFile.ACC_FINAL, code -> {
                    loadSharedInstance(code, caseCd);
                    code.areturn();
                });
    }

    /** A factory taking the data's fields (in declaration order) and building it through
     * {@code __construct}, so the invariant is checked and a violation aborts (spec §algebraic-types) — the same
     * path an in-domain construction takes, not a decode of an external representation.
     *
     * <p>{@code protected}, so it is not only in-domain: an injected behavior's Java implementation
     * subclasses the behavior base class this is generated onto, and calls it directly with
     * whatever field values its own Java code holds. A field arriving that way is a crossing, and
     * {@code __construct} lets it in ({@link Admission}). */
    private void emitDataFactory(ClassBuilder cb, TypeSymbol construct) {
        // The type as the `constructs` clause resolved it: an entry there may name a type another
        // module declares, and the class of one is that module's.
        Hir.Data data = (Hir.Data) symbols.declaredNode(construct);
        ClassDesc cdType = ctx.cd(construct);
        SequencedMap<String, Type> fields = ctx.laidOutFields(data);
        ClassDesc[] fieldDs = fieldDescs(fields, ctx);
        String sig = factorySignature(fields, cdType);
        cb.withMethod(SoutherJvmAbi.factoryOf(construct), MethodTypeDesc.of(cdType, fieldDs),
                ClassFile.ACC_PROTECTED | ClassFile.ACC_FINAL, mb -> {
                    if (sig != null) mb.with(SignatureAttribute.of(MethodSignature.parseFrom(sig)));
                    mb.withCode(code -> {
                        int slot = 1;   // slot 0 is `this`
                        for (Type t : fields.values()) {
                            load(code, slot, t);
                            slot += width(t);
                        }
                        CodegenContext.invoke(code, ctx.construction(data.declares()));
                        code.invokestatic(CD_ConstraintViolation, "orThrow", MTD_orThrow);
                        code.checkcast(cdType);
                        code.areturn();
                    });
                });
    }

    /** A generic method {@code Signature} for a factory whose fields include a container
     * (List/Set/Map/Option), else {@code null}. Mirrors the value-class accessor signature (spec §field-visibility)
     * so a Java caller passes {@code List<Line>} rather than a raw {@code List}. A non-container field
     * keeps its plain descriptor; the signature erases to the method's descriptor either way. */
    private String factorySignature(SequencedMap<String, Type> fields, ClassDesc ret) {
        boolean anyContainer = false;
        StringBuilder sb = new StringBuilder("(");
        for (Type t : fields.values()) {
            String g = JvmTypes.genericSig(t, ctx);
            if (g != null) {
                anyContainer = true;
                sb.append(g);
            } else {
                sb.append(jvmType(t, ctx).descriptorString());
            }
        }
        sb.append(")").append(ret.descriptorString());
        return anyContainer ? sb.toString() : null;
    }

    /**
     * Adds the source-level {@code Behavior<I, O>} signature to a generated single-input
     * behavior. Its erased JVM {@code apply} descriptor remains {@code Object -> Object}, but
     * Java callers then receive the declared input and outcome types without a cast.
     */
    private void withBehaviorSignature(ClassBuilder cb, Type input, Type output, String behaviorName) {
        // A collection In/Out keeps its element type (sigRefOrNull), so it no longer suppresses the
        // whole Behavior<In,Out> signature — only a truly erased type (var/tuple/fn) does (issue #57).
        String inSig = ctx.sigRefOrNull(input, own(behaviorName));
        String outSig = ctx.sigRefOrNull(output, own(behaviorName));
        if (inSig == null || outSig == null) {
            return;
        }
        String beh = CD_Behavior.descriptorString();
        beh = beh.substring(0, beh.length() - 1); // drop trailing ';' to insert type args
        String sig = CD_Object.descriptorString() + beh + "<" + inSig + outSig + ">;";
        cb.with(SignatureAttribute.of(ClassSignature.parseFrom(sig)));
    }

    /** Declares the abstract, typed multi-argument {@code apply(A,B,…)} of a multi-input behavior
     * (a fn interface or an injected base), with a generic {@code Signature} when a param/return is a
     * collection (issue #57). */
    private void emitAbstractApply(ClassBuilder cb, String name, List<Type> paramTypes, Type retType) {
        String sig = ctx.applySignatureOrNull(own(name), paramTypes, retType);
        MethodTypeDesc typed = ctx.typedApplyDesc(own(name), paramTypes, retType);
        // What a class elsewhere applies this behavior by is its projection, which says the same
        // rule over the same signature — so a difference is two answers to what this module offers.
        MethodTypeDesc offered = ctx.behavior(own(name)).apply().methodType();
        if (!offered.equals(typed)) {
            throw new IllegalStateException("`" + own(name) + "` declares apply"
                    + typed.descriptorString() + ", and its projection says a caller applies it by "
                    + offered.descriptorString());
        }
        cb.withMethod("apply", typed,
                ClassFile.ACC_PUBLIC | ClassFile.ACC_ABSTRACT, mb -> {
                    if (sig != null) {
                        mb.with(SignatureAttribute.of(MethodSignature.parseFrom(sig)));
                    }
                });
    }

    /**
     * The public interface a Java caller declares for a fn/pipe behavior (spec §jvm-anonymous-union). It hides the
     * generated {@code Result} union: the caller writes the behavior name and switches over the
     * cases. A single-input behavior's interface {@code extends Behavior<In, Out>} — so it composes
     * with {@code >->} and its {@code apply} return type is typed by inheritance; a multi-input one is
     * a standalone functional interface declaring a typed, multi-argument {@code apply}. Both carry the
     * static {@code of()}/{@code bind(...)} factory that builds the {@code $Impl}.
     */
    private byte[] generateBehaviorInterface(String name, List<Type> paramTypes, Type retType,
                                             List<ValueName.Behavior> dependsOn) {
        return behaviorInterface(name, paramTypes, retType, dependsOn);
    }

    /**
     * The same interface for a behavior Souther is to implement and nobody has (spec
     * §unwritten-behavior).
     *
     * <p>The name exists, so a module that imports it reads a declaration and a report can say what
     * it owes. What it does not carry is the {@code of()}/{@code bind(...)} factory: there is no
     * {@code $Impl} for it to build, and a factory naming a class nothing emitted is a link error
     * held until a caller reaches it. It is not the abstract base either — that base is what a Java
     * implementation extends, and this behavior's implementation is Souther's to write.
     */
    private byte[] generateUnwrittenBehaviorInterface(String name, List<Type> paramTypes,
                                                      Type retType) {
        return behaviorInterface(name, paramTypes, retType, null);
    }

    /** {@code dependsOn} null where there is no implementation to build, so no factory is written. */
    private byte[] behaviorInterface(String name, List<Type> paramTypes, Type retType,
                                     List<ValueName.Behavior> dependsOn) {
        ClassDesc cdI = cdBehavior(name);
        ClassDesc cdImpl = cdBehaviorImpl(name);
        boolean single = paramTypes.size() == 1;
        return ctx.build(cdI, cb -> {
            cb.withFlags(BehaviorAbi.classModifiers(dependsOn == null
                    ? LinkageProjection.Realization.UNWRITTEN
                    : LinkageProjection.Realization.IMPLEMENTED, pub(name) != 0));
            if (single) {
                cb.withInterfaceSymbols(CD_Behavior);   // extends Behavior<In, Out> (raw if untyped)
                withBehaviorSignature(cb, paramTypes.getFirst(), retType, name);
            } else {
                // no Behavior supertype (it takes one argument): declare the typed apply directly
                emitAbstractApply(cb, name, paramTypes, retType);
            }
            if (dependsOn != null) {
                emitBehaviorFactory(cb, cdI, cdImpl, dependsOn);
            }
        });
    }

    private MethodTypeDesc typedApplyDesc(String name, List<Type> paramTypes, Type retType) {
        return ctx.typedApplyDesc(own(name), paramTypes, retType);
    }

    /** Emits the covariant bridge that satisfies a multi-input interface's typed apply by delegating
     * to the erased {@code apply(Object...)Object} the body lives on. Skipped when the typed and
     * erased descriptors coincide (every param and the return degraded to {@code Object}), because
     * then the erased apply already implements the interface method. */
    private void emitTypedApplyBridge(ClassBuilder cb, ClassDesc cdImpl, MethodTypeDesc typed) {
        int n = typed.parameterCount();
        ClassDesc[] erasedParams = new ClassDesc[n];
        java.util.Arrays.fill(erasedParams, CD_Object);
        MethodTypeDesc erased = MethodTypeDesc.of(CD_Object, erasedParams);
        if (typed.equals(erased)) {
            return;
        }
        cb.withMethodBody("apply", typed, ClassFile.ACC_PUBLIC, code -> {
            code.aload(0);
            for (int i = 0; i < n; i++) {
                code.aload(i + 1);
            }
            code.invokevirtual(cdImpl, "apply", erased);
            ClassDesc ret = typed.returnType();
            if (!ret.equals(CD_Object)) {
                code.checkcast(ret);
            }
            code.areturn();
        });
    }

    /** The behavior of this module written under {@code name}. Every result union and every bridge
     *  case reaching here was built from one of these, so there is always one. */
    private Hir.BehaviorDef behaviorNamed(Hir.Module module, String name) {
        for (Hir.BehaviorDef bd : module.behaviors()) {
            if (bd.name().equals(name)) {
                return bd;
            }
        }
        throw new IllegalStateException("no behavior named " + name + " in " + module.name());
    }

    /** The result union of each behavior that has one, keyed by the behavior — which is what a result
     *  union is identified by. Keying by what the union is called would mean reading the behavior back
     *  out of the spelling to find whose it is. */
    private Map<GeneratedClass.BehaviorResult, Boundary.Alternatives> behaviorResultInterfaces(Hir.Module module,
                                                                 Map<ValueName.Behavior, Sig> sigs) {
        Map<GeneratedClass.BehaviorResult, Boundary.Alternatives> results = new LinkedHashMap<>();
        for (Hir.BehaviorDef bd : module.behaviors()) {
            Sig sig = sigs.get(new ValueName.Behavior(module.name(), bd.name()));
            if (sig == null || !(sig.outputType() instanceof Type.Union)) {
                continue;
            }
            // How a union's answer is written is settled once here and handed to the interface, the
            // encoder and the bridge cases, so none of them is in a position to work the form or a
            // tag out again.
            results.put(new GeneratedClass.BehaviorResult(module.name(), bd.name()),
                    Boundary.of(sig.outputType(), ctx.kinds, ctx.sums));
        }
        return results;
    }

    /**
     * Generates the sealed interface for a behavior's anonymous union output (spec §jvm-anonymous-union). A member
     * this module declared is permitted as itself; any other is permitted as its bridge case. The
     * union's {@code encoder()} is asked of its member type ({@link GeneratedClass.Codec}): a Java
     * consumer that switches reads a case and uses that case's own codec, and one that wants the
     * answer as it crosses a boundary asks the union, which writes the discriminator no member
     * writes on itself.
     */
    private byte[] generateBehaviorResult(GeneratedClass.BehaviorResult union,
                                          Boundary.Alternatives alternatives) {
        ClassDesc cdR = ctx.cd(union);
        List<ClassDesc> caseCds = new ArrayList<>();
        for (TypeSymbol member : alternatives.atoms()) {
            caseCds.add(ctx.resultMemberClass(member));
        }
        return ctx.build(cdR, cb -> {
            cb.withFlags(BehaviorAbi.UNION_MODIFIERS);
            cb.with(PermittedSubclassesAttribute.ofSymbols(caseCds));
        });
    }


    private Type successType(Hir.RetType ret) {
        return ctx.successType(ret);
    }

    /**
     * The version of what another module reaches across the boundary into a compiled one.
     *
     * <p>Two things are under it. One is what this package emits: the {@code __construct} descriptors
     * and visibilities, the codecs, a behavior's class and its methods, an output union's case names,
     * and the runtime types in those signatures. A change to any of it makes a previously built jar
     * unusable and has to move this number with it; a change confined to the inside of a generated
     * method does not touch it.
     *
     * <p>The other is the source a jar carries for a reader to compile: every declaration the module
     * publishes as text — a behavior's signature, a data and its invariant — and the body of every
     * value and helper it publishes ({@link souther.compiler.meta.ModuleMetadata}). Those are read
     * back by whichever compiler imports the module, so what the front end makes of them is a promise
     * the jar carries too — a change to how one of those texts is read moves this number as surely as
     * a change to a descriptor does, and it is the front end's change rather than this package's. A
     * rule that refuses text the front end used to admit is such a change: a jar written before it
     * may carry that text. So is one that reads admitted text as another type: a jar's writer and
     * its reader would then disagree about what a call it carries answers, and neither refuses. {@link souther.compiler.meta.ModuleReadback} refuses a jar whose number
     * disagrees, so the disagreement is reported as what it is instead of surfacing as an unresolved
     * name inside a body nobody wrote.
     *
     * <p>Nothing compares the front end with this number. What the annotations carry is recorded
     * under it and held to it; how the text they carry is read is not, so whoever changes a rule the
     * front end or the checker applies to a declaration or a published body is the one who moves it.
     *
     * <p>A third thing arrived with version 6: what a published helper's declaration promises. A helper
     * written without {@code partial} carries the termination guarantee for everything it reaches (spec
     * §fn-rules), so a reader answers the question off the word on the declaration and does not walk the
     * closure behind it. That only holds if the writer enforced the rule, which is why an older jar —
     * whose unmarked helper may reach a {@code partial} one — is refused rather than read.
     *
     * <p>Version 7 narrows what a published behavior's signature may be: an optional does not stand
     * anywhere in a behavior's boundary shape (spec §external-representation). A reader takes an
     * imported declaration as one the writer was held to, so a jar built when a parameter could be
     * written {@code Option<Int>} carries a signature this compiler would refuse, and calling it would
     * put the runtime's {@code Option} across a boundary that no longer admits one.
     *
     * <p>Version 8 narrows it again: a named type standing in a behavior's boundary is one a model
     * declares, so the vocabulary the language keeps for its own operations — what a division by zero
     * answers with, what a rounding takes — is not carried across one. A
     * module written without an {@code exposing} line publishes every behavior it declares, so a jar
     * built before this carries a public {@code Behavior<souther.runtime.DivisionByZero, …>} that this
     * compiler refuses to write.
     *
     * <p>Version 9 asks those rules of every signature rather than of every declaration. Admitting
     * what a boundary carries is now the making of the signature, so a composition's merged output is
     * subject to it — a case that retired out of a stage's answer is a name in what crosses like any
     * other — and so is a declaration read back from a jar. A jar built before this was trusted for
     * both: what its compiler checked was what its author wrote, and a composition it published, or a
     * declaration a reader takes on faith, was never asked.
     *
     * <p>Version 10 moves where the {@code "value"} envelope is written. A derived codec is now the
     * standalone representation of its type, and a sum's encoding adds what membership in that sum
     * requires (spec §sum-discrimination); before, a newtype that some sum listed had the envelope
     * written into its own codec, so what the type published depended on a declaration elsewhere. A
     * jar built before this carries a {@code $Enc} that writes {@code {"value": …}} and a
     * {@code $Dec} that demands it, which this compiler's sum encoder would wrap a second time and
     * its sum decoder would hand the inner value to.
     *
     * <p>Version 11 narrows what a string literal may be: it ends on the line it began on, and a
     * backslash is read only before {@code n}, {@code t}, {@code r}, a quote and another backslash
     * (spec §string-literal). A published helper's body travels in the jar as source and is read
     * back by the importing compiler (spec §exposed-values), so what a literal may be is part of
     * what a compiled module promises. A jar built before this may carry a body this compiler
     * cannot read — a literal that ran past its line — or one whose backslash the older compiler
     * dropped in silence and this one refuses.
     *
     * <p>Version 12 widens the same thing rather than narrowing it: {@code <-} is not a token, so a
     * {@code <} and the negation after it need no space between them and {@code a<-1} is a body this
     * compiler admits and copies into a jar as written. A reader is held to an equal version and not
     * merely a lower one, which is what makes the widening matter: an older compiler would take the
     * module for one it understands and then fail on a body whose {@code <-} its own lexer still
     * glues into a token no production of its own reads.
     *
     * <p>Version 13 settles what a name is made of: {@code XID_Start XID_Continue*} at Unicode
     * 17.0.0 (spec §identifier). It moves in both directions. A jar built before this may carry a
     * body naming something this compiler will not read — a name holding {@code $}, or beginning
     * with {@code _} — because the older compiler read Java's identifier rule. And a body written
     * now may name something an older compiler cannot read, since a name may hold a character
     * outside the basic plane, which the older one scanned by UTF-16 unit and refused. The same
     * number covers a later Unicode version, which admits names that were not names before.
     *
     * <p>Version 14 narrows what a temporal carries, and widens what the primitives are. A
     * {@code DateTime} is held to the second, so a jar built before this accepts
     * {@code "09:30:45.123"} at a field this compiler's decoder refuses, and a caller reading the
     * older jar's promise would be told a value crossed that no longer does. {@code Time} and
     * {@code Instant} are new primitives, so a jar built now may declare a boundary shape an older
     * compiler has no type for at all.
     *
     * <p>Version 15 widens which types may key a boundary map: a newtype is one exactly when what it
     * wraps is one, so a newtype over any of the four temporals, over an enumeration, or over
     * another such newtype crosses where before only a newtype directly over {@code String} did
     * (spec §collections). A signature is admitted again when it is read back out of a jar, and an
     * older compiler asked about {@code Map<LoanDate, Int>} would refuse a declaration this one
     * publishes.
     *
     * <p>Version 16 widens what a behavior's published declaration may say: it may carry an
     * {@code ensures}, relating what the behavior is given to what it answers. A signature is read
     * back out of a jar as the text that was written, so a declaration this compiler publishes is
     * one an older compiler's reader has no production for and refuses.
     *
     * <p>Version 17 changes what a published class calls the runtime with. A violated {@code ensures}
     * now records two things where it recorded one — the case the broken rule was declared for, and
     * the case the answer turned out to be — so a class emitted before this builds its abort with a
     * constructor that is no longer there. It would reach it only where a clause is already broken,
     * which is the worst place to find a jar and a runtime that were not built together. What a jar
     * declares is unchanged; what moved is what its own classes call.
     *
     * <p>What that number does not cover, and does not need to: where such a clause is checked.
     * Enforcement is not read back — a caller reaches an imported behavior through its signature and
     * its class, and nothing it reads says which of the two places the check was emitted in. A jar
     * published earlier in this same version carries clauses nothing runs, and one published now
     * carries clauses its own module runs, and a reader of either reads the same declaration. It
     * becomes a question the day a caller may assume a clause it did not check itself, and what has
     * to be decided then is which jars an assumption may rest on — the version being one way to
     * answer that, and this note being where the question was left.
     *
     * <p>That a check is emitted is one question and what the emitted code calls is another. The
     * first is not read back and needs no number. The second is not read back either and needs one
     * all the same: a class in a jar runs, and what it calls has to be there when it does.
     *
     * <p>Version 18 changes what a module's metadata carries: the behavior annotation held a flag
     * saying whether a behavior was injected and now holds a word naming its implementation, and the
     * reading asks for the word. A jar written before it carries metadata this reader takes for its
     * own and finds something else in, which sends an author after a corrupt artifact rather than
     * after a rebuild.
     *
     * <p>Version 19 widens what a published declaration may name and moves what an emitted class
     * calls, both for the one decision (ADR-0116). {@code Rational} becomes a primitive, so a
     * helper's published signature may name a type an older compiler has none for; and {@code /}
     * over two whole numbers stops reaching the truncating kernel, which is renamed with the
     * operation that computes it.
     *
     * <p>Version 20 is the other half of that decision and moves the second of those again. {@code /}
     * over two decimals answers the exact quotient, so the runtime no longer holds the rounding
     * divide the operator used to emit, and a class emitted under version 19 calls a method that is
     * not there. One decision moving the number twice is what the number is for: it is not a name
     * for a decision but a statement that a jar and a runtime were built together, and the two
     * halves shipped apart.
     *
     * <p>Version 21 changes where a value another module publishes runs. It runs in the module that
     * declares it, which now publishes a public {@code $Values} class holding one entry per value,
     * and a reader calls that entry instead of copying the value's body into its own methods. A
     * jar written before it has no entry to call. The module's metadata also records what each of
     * its values was settled as, which is what a reader types a call to the entry by, so a reader
     * of an older jar has no answer to type it with.
     *
     * <p>Version 22 strengthens what publishing a helper promises. A helper's body is compiled into
     * each module that imports it, so the module that publishes it now refuses a body that reaches
     * a type it keeps to itself, and a reader does not check that again. A jar written before it
     * was not held to that, and a reader that trusted one would emit a class the JVM refuses when
     * it runs.
     *
     * <p>Version 23 strengthens what a data's own generated constructor promises: every field that
     * reaches a {@code String} is canonicalized before it is stored, whichever of a data's several
     * construction doors a caller used to reach it. A crossing reads a named type's value without
     * walking into its fields, trusting that guarantee instead. A jar written before this version
     * has a constructor that does not give it, so a reader that trusted one could observe a field
     * value the carrier invariant says cannot exist.
     *
     * <p>Version 24 changes what a module's metadata carries: the behavior annotation says whether
     * its signature is one the behavior declared or the one a composition's stages compute, and the
     * reading asks for it. A jar written before it carries a composition as a declaration with
     * parameter names nobody wrote, which a reader would take for the module's own and call the
     * composition by name where it is composed with.
     *
     * <p>Version 25 has the behavior annotation say what constructing the behavior requires
     * injected, and the reading asks for it. A composition's requirements come from stages the jar
     * does not carry. A reader of a jar written before this version has no list for one, and a
     * composition it builds on one would be constructed without what those stages need.
     *
     * <p>Version 26 narrows what the front end reads a carried text as. The names one form binds at
     * once — a signature's parameters, a {@code let}'s or a lambda's parameters with what their
     * patterns bind, one destructuring {@code let}, one {@code match} arm — are refused where two are
     * alike. A jar written before it was not held to that: a signature or a published helper's body
     * it carries may bind one name twice, and this reader would refuse text its writer admitted.
     *
     * <p>Version 27 changes what a module's metadata carries: the module annotation records what
     * each of its declarations offers another module's classes and what its own classes assumed
     * about each declaration of another module they link against, and the reading asks for both.
     *
     * <p>Version 28 changes what the front end reads a carried helper's body as. A helper declaring
     * a union as its result answers that union where it is expanded, and its body is read against
     * it. A reader built under version 27 answers such a call with the narrower type the body
     * produces, so it would refuse a carried body that matches on such a call as matching on no sum,
     * and admit one that uses the call as the narrower type, which this reader refuses.
     *
     * <p>Version 29 changes what a module publishes. A module writing no {@code exposing} clause
     * publishes every declaration it makes, and one writing {@code exposing ()} publishes none. A
     * writer built under version 28 read both as one empty list: it offered an importer nothing of
     * the first, and made the classes of the second public and recorded its types as exposed. Read
     * under this rule, a jar of the first would be trusted for published helpers and values it
     * never carried, and one of the second would record an offer this reader says it did not make.
     *
     * <p>Version 30 changes what the checker reads a carried helper's body as. A fold whose seed
     * holds an empty collection has its step read at the accumulator the call settles, and not at
     * the seed's type. A reader built under version 29 read the accumulator's empty parts as a
     * list of nothing, which fits wherever it is used, so it would admit a carried body that uses
     * an element of the accumulator as something the element is not, which this reader refuses.
     *
     * <p>Version 31 changes what a module's metadata carries: the module annotation records what
     * each of its declarations offers another module to copy into its classes and what its own
     * classes copied of each declaration of another module, and the reading asks for both. A jar
     * written before it says nothing of what it copied, and would be admitted beside a dependency
     * whose helper or constant it carries a stale copy of.
     *
     * <p>Version 32 changes what a {@code String} is and how it is ordered. A {@code String} is a
     * sequence of Unicode scalar values, so every door text crosses in by refuses text holding half
     * of a surrogate pair — a generated decoder, a crossing from Java, a source literal, a pattern
     * that writes one — and {@code <} on text, a newtype's {@code compareTo} over it, the sort family
     * and the order a boundary writes in all compare scalar values rather than UTF-16 code units. A
     * class emitted under version 31 compares a text newtype by {@code String.compareTo} and lets
     * such text in, and a reader built under it admits a carried body writing such a literal or
     * pattern, which this reader refuses.
     *
     * <p>Version 33 changes which text a {@code String.matches} pattern is and what it means. The
     * pattern language is the specification's, read by the compiler, and no longer whatever
     * {@code java.util.regex} compiles; a class runs the pattern the compiler wrote from what the
     * pattern means rather than the author's text. A reader built under version 32 admits a carried
     * body whose pattern uses a lookaround, a back reference or a property, which this reader
     * refuses, and a class emitted under it hands the author's text to the JVM's engine.
     *
     * <p>Version 34 changes what the front end reads a carried body as where a function stands as a
     * value. A lambda answering a function is read against the function type its position gives it,
     * and a library or helper name standing alone takes the parameter types its declaration gives.
     * A reader built under version 33 refuses a carried body that holds either, which this reader
     * admits.
     *
     * <p>Version 35 changes what a copied clause or helper is identified as. The values of its own
     * module that it names are held in it, each written once where it is demanded and named by the
     * binding that holds it, and no longer written in full at every reference. The same declaration
     * is recorded as another text, so a module built under version 34 records copies that this
     * reader would hold to something other than what they were built from.
     *
     * <p>Version 36 changes what a published class calls the runtime with for a pattern. A
     * {@code String.matches} call and a decoder's format constraint load the machine the compiler
     * built as a constant of the class and hand the runtime that, where before they handed it text
     * for {@code java.util.regex}. A class emitted under version 35 calls a
     * {@code Strings.matches} that takes a string, which this runtime no longer has.
     *
     * <p>Version 37 changes which text a {@code String.matches} pattern is, what a behavior's class
     * is called, and which imports a module's metadata carries, and takes each from Unicode data
     * the language fixes rather than from the JDK a compile runs on. The hex digits of an escape
     * are the ASCII ones, a U+0000 written in the pattern stands for itself, and a backslash before
     * a letter or a decimal digit of Unicode 18.0.0 is refused whichever plane the character is on.
     * A reader built under version 36 admits a carried body whose pattern spells an escape with a
     * fullwidth digit, or puts a backslash before a letter past the basic plane or a digit its
     * JDK's tables do not know, all of which this reader refuses, and refuses one whose pattern
     * writes U+0000, which this reader admits. A behavior's class is capitalized by Unicode 18.0.0's
     * simple uppercase mapping of its first character, so a class emitted under version 36 for a
     * behavior beginning past the basic plane, or with a letter its JDK had no mapping for, is
     * called something this compiler does not link against. And a module's metadata carries the
     * import a name holding a character past the basic plane needs, which a writer under version
     * 36 left out.
     *
     * <p>Version 38 changes what a published class loads a pattern as and which patterns are read.
     * The constant is a {@code Predicate} made by {@code Patterns.read}, which a class asks
     * {@code test} of, where before it was a {@code StringPattern} the class handed to
     * {@code Strings.matches}; and the image it is made from begins with the format it is written
     * in. A class emitted under version 37 names a {@code StringPattern} and a
     * {@code Strings.matches} this runtime no longer has. A pattern is read within the three limits
     * every implementation holds a pattern to, so a carried body whose pattern writes a count past
     * the most a pattern may count, which a reader under version 37 refused as no pattern, is now a
     * pattern past a limit, and one whose machine has more states than a pattern may, which that
     * reader read and only its backend refused, is now refused where it is read.
     *
     * <p>Version 39 changes what a declared type offers another module's classes and what a class
     * comparing one is built against. A type's projection says how a value of it is compared as the
     * JVM holds it — through its own {@code compareTo}, or by the {@code __order} of the enumeration
     * that places it — and a newtype over a declared type is built against that one projection
     * rather than every declaration under it. A module written under version 38 records neither
     * the fact nor the projection alone, so what it says it provides and was built against is not
     * what this compiler works out for it.
     *
     * <p>Version 40 changes where what a behavior declares of its answer is checked, and what a
     * behavior offers another module's classes says so. An answer Java supplies is checked by every
     * class calling it, in whichever module, with the check the declaring module emits; a behavior's
     * projection carries that check, and a class calling it is built against it. A module written
     * under version 39 records no such fact, so what it says it provides is not what this compiler
     * works out for it, and its classes call another module's behavior without checking what comes
     * back.
     *
     * <p>Version 41 changes the rule a generated class is named by. A behavior's class is a member
     * of the class its module's behaviors are held in, the union it answers with a member of that
     * class, and a bridge case is named after the kind, the declaring module and the name of the
     * member it carries; none of them is a name a declaration of the module can have. A class
     * emitted under version 40 for a behavior, its union or a bridge case is called something this
     * compiler does not link against. What a behavior offers another module says what member class
     * its own class and its union are, which a class naming either writes of it.
     *
     * <p>Version 42 changes where a class's codecs are asked. They are static methods of a member
     * type of the class, {@code $Codec}, where a class emitted under version 41 has them on the
     * class itself, beside the accessors its fields are read by. A class calling
     * {@code Order.$Codec.encoder()} does not link against one emitted under 41, and what a data
     * and a behavior answering a union offer another module says what member class that is. It
     * also admits a field called what a no-argument method of {@code Object} is called, which a
     * class reads through the accessor {@link SoutherJvmAbi#fieldName} names and no class emitted
     * under 41 has. And a module, a type or a field called a word Java keeps is a package, a
     * class or an accessor of that word with {@code $} after it
     * ({@link SoutherJvmAbi#packageOf}, {@link SoutherJvmAbi#typeName}), where 41 wrote the word.
     *
     * <p>Version 43 changes how generated classes hand each other values. A data's constructor is
     * private, and generated code, a module's own or another's, builds a value and calls a
     * behavior's implementation through the domain's entries {@code new:inside},
     * {@code __construct:inside} and {@code apply:inside}, which no Java source can name and which
     * do not let in again what the domain built; what a behavior ensures is checked through
     * {@code check:inside}. A class emitted under 42 calls a data's package-private constructor,
     * which a class emitted under 43 does not have, and one emitted under 43 calls entries no class
     * emitted under 42 has. What Java hands over at a public entry is let in as the runtime holds
     * its type, a {@code Set} or a {@code Map} built again as the runtime's own, so a
     * module built under 42, whose decoders hand on JDK maps, hands another module a collection its
     * classes refuse to read.
     *
     * <p>Version 44 changes what a published definition may be written with. Its body and the clauses
     * naming it travel as source, and that source may make an optional anywhere an expression stands,
     * {@code Some(e)} and {@code None}, and may spread any expression into a construction. A reader of
     * 43 refuses each where it is written, in a text its author did not write and cannot edit, so a
     * module written under 44 is refused by it before its text is read. And what a module offers to
     * be copied, and what it copied, holds an operation of the language as its name and what it is
     * given, where 43 wrote out the body the operation has. What an operation of the library does is
     * therefore a rule this number stands for: a change to what one answers moves it, since no
     * record of a copy says it.
     *
     * <p>That is also where this number stops. It says whether a jar and this compiler agree on
     * what the metadata says and on the rules a declaration is turned into JVM facts by — a
     * behavior's class and methods, how one is held and built, a type's layout and codecs. It does
     * not say whether a jar agrees with the jars beside it: a module built against one version of a
     * dependency and read beside another is held, declaration by declaration, to what each
     * declaration it links against or copies offers now (spec
     * {@code [#a-published-module-agrees-with-what-it-was-built-against]},
     * {@code [#a-published-module-agrees-with-what-it-copied]}). An edit to a declaration moves
     * that and not this; an edit to a rule moves this.
     */
    public static final int BOUNDARY_VERSION = 44;

    /** Emits the class a module's own declarations are published on, carrying {@code declarations}.
     * What it says is the caller's; that it is built like every other generated class — the same Java
     * floor, the same {@code SourceFile} — is this package's. */
    public static byte[] moduleClass(String moduleName, Annotation declarations) {
        ClassDesc module = SoutherJvmAbi.nameOf(
                new GeneratedClass.ModuleDeclarations(moduleName)).classDesc();
        // It names itself and classes of the platform, and nothing of the module it stands for.
        return Descriptors.build(module, MemberClasses.said(List.of(), named ->
                ClassDesc.ofInternalName(named).equals(module) ? Optional.empty()
                        : MemberClasses.ofThisCompilers(named)), cb -> cb
                .withFlags(ClassFile.ACC_FINAL | ClassFile.ACC_SYNTHETIC)
                .with(RuntimeInvisibleAnnotationsAttribute.of(declarations)));
    }

    /**
     * A behavior this module declares, as the declaration it is.
     *
     * <p>The emitter is generating one module, so a bare name it reads off a declaration here is
     * that module's. A name that arrived from somewhere else is carried as a declaration already
     * and is not made into one here.
     */
    private ValueName.Behavior own(String behavior) {
        return new ValueName.Behavior(ctx.pkg, behavior);
    }

    private ClassDesc cdBehavior(String name) {
        return ctx.cdBehavior(own(name));
    }

    private ClassDesc cdBehavior(ValueName.Behavior name) {
        return ctx.cdBehavior(name);
    }

    private ClassDesc cdBehaviorImpl(String name) {
        return ctx.cdBehaviorImpl(own(name));
    }

    // --- sum data (sealed interface) ---

    // --- behaviors ---

    /**
     * Generates a behavior implemented by a {@code fn} (spec §fn-declaration). The behavior's inputs are the
     * {@code apply} arguments; its {@code depends on} are injected fields (§depends-on). The {@code fn}'s
     * leading parameters name the inputs (their types come from the behavior); the trailing ones
     * name the injected behaviors and are resolved as inline calls, not bound as locals.
     */
    private byte[] generateSpecFn(Hir.SpecBehavior spec, SpecImplementation.Implemented implemented) {
        ClassDesc cdB = cdBehaviorImpl(spec.name());   // the $Impl behind the public interface
        int n = spec.params().size();
        // declared dependencies, validated to equal what the fn calls (E1602/E1603); the same order is
        // used by pipeline callers (requirementSets), so the injected fields line up.
        InjectionSlots injected = InjectionSlots.of(requiredBy(spec), ctx);
        // What this body calls through a field is what this behavior holds, and nothing another
        // behavior of the module happens to depend on: a behavior this one names without depending
        // on it is built where it is called.
        Set<ValueName.Behavior> held = new LinkedHashSet<>(requiredBy(spec));
        ClassDesc[] applyParams = new ClassDesc[n];
        for (int i = 0; i < n; i++) {
            applyParams[i] = CD_Object;
        }
        MethodTypeDesc mtdApply = MethodTypeDesc.of(CD_Object, applyParams);
        // Where this behavior's declared relation is checked, decided before the emitter ran. Where
        // it is checked here, the body moves under a name of its own and `apply` becomes the wrapper
        // that runs it and then holds its answer to the contract — so every way in goes through the
        // check, including the typed bridge a multi-input interface is satisfied by.
        EnsuresEnforcement where = checkOf(new ValueName.Behavior(ctx.pkg, spec.name()));
        boolean heldHere = where instanceof EnsuresEnforcement.AtTheCallee;
        return ctx.build(cdB, cb -> {
            cb.withFlags(pub(spec.name()) | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER);
            // implements its public interface (which itself extends Behavior for a single-input one)
            cb.withInterfaceSymbols(cdBehavior(spec.name()));
            emitInjection(cb, cdB, new ValueName.Behavior(ctx.pkg, spec.name()), injected);
            List<Type> inputs = new ArrayList<>();
            for (Hir.Param p : spec.params()) {
                inputs.add(successType(p.type()));
            }
            emitAdmittingApply(cb, cdB, inputs, mtdApply);
            if (where instanceof EnsuresEnforcement.AtTheCallee(Contract _)) {
                emitCheckingApply(cb, cdB, spec, mtdApply, n);
            }
            cb.withMethodBody(heldHere ? "apply$body" : APPLY_INSIDE, mtdApply,
                    heldHere ? ClassFile.ACC_PRIVATE : CodegenContext.INSIDE_ACCESS, code -> {
                // A body the coverage plan is made from, so a body whose places are counted.
                BodyGen gen = new BodyGen(ctx, code, null, cdB, n + 1, Places.COUNTED);
                gen.injectsInto(successType(spec.ret()));
                gen.requireds(held, injected);
                for (SpecImplementation.ParameterBinding.AnInput input
                        : implemented.declaredInputs()) {
                    // the definition's input names the binding; its type comes from the behavior,
                    // paired with it where the parameters were divided rather than here
                    Type pt = successType(input.declared().type());
                    code.aload(input.at() + 1);
                    int slot = gen.slot(pt);
                    unbox(code, pt, slot);
                    Hir.Binder binder = input.written().binder();
                    gen.bind(binder.binding(), binder.name(), slot, pt);
                }
                // thread the behavior's declared output so a tail-position fold over an empty seed
                // materialises its step at the output type, not a bottom (issue #70)
                gen.emitTail(emittedForm(elaborated(checked.behaviorBodies(),
                                implemented.definition().name())),
                        cdB, held, successType(spec.ret()));
            });
            if (n != 1) {
                List<Type> pts = new ArrayList<>();
                for (Hir.Param p : spec.params()) {
                    pts.add(successType(p.type()));
                }
                emitTypedApplyBridge(cb, cdB, typedApplyDesc(spec.name(), pts, successType(spec.ret())));
            }
        });
    }


    /** The domain's entry beside a behavior implementation's {@code apply}
     *  ({@link CodegenContext#inside(String)}). */
    private static final String APPLY_INSIDE = CodegenContext.inside("apply");

    /**
     * The {@code apply} a host calls: every input let in ({@link Admission}), then
     * {@code apply:inside}.
     *
     * <p>Generated code calls {@code apply:inside} instead, with values the domain holds, whichever
     * module it is in ({@link CodegenContext#inside(LinkageProjection.Invocation)}); what each of
     * the two goes on to run — the contract where it is held here, and the body — is one method for
     * both.
     */
    private void emitAdmittingApply(ClassBuilder cb, ClassDesc cdB, List<Type> inputs,
                                    MethodTypeDesc mtdApply) {
        cb.withMethodBody("apply", mtdApply, ClassFile.ACC_PUBLIC, code -> {
            code.aload(0);
            for (int i = 0; i < inputs.size(); i++) {
                code.aload(i + 1);
                Admission.emit(ctx, code, inputs.get(i), mtdApply.parameterType(i));
            }
            code.invokevirtual(cdB, APPLY_INSIDE, mtdApply);
            code.areturn();
        });
    }

    /**
     * {@code apply:inside}, where the behavior's own body is what has to be held to its declaration.
     *
     * <p>The body keeps its own method and this one calls it. Woven into the body instead, the check
     * would go at each of the places a body returns by — and a body returns from inside a
     * {@code match} arm, from either side of a guard, from a departure — so the one that was missed
     * would be a path that answers without being held to anything, and nothing would say so.
     *
     * <p>What runs is the body, then the check, then the same value the body produced. The answer is
     * saved as it came, and what the check is handed is a copy read back through
     * {@link ResultBoundary#project}: the value the body produced is a member of the behavior's
     * declared union, and a member this module did not declare is carried in a bridge case. A rule
     * is written about the answer and not about how the boundary carries it, so it is read out of the
     * carrier first and the saved value — the one the caller is owed — is what is returned.
     *
     * <p>Nothing about how the body runs changes. It is still an instance method of this class, so
     * the injected dependencies it reads are the same fields it read before; it runs to completion
     * before anything here looks at its answer, so nothing is reordered around it; and a behavior
     * cannot call itself ({@link SpecChecker#checkBehaviorsDoNotRecurse}), so there is no path where
     * this wrapper stands between a behavior and its own recursion.
     */
    private void emitCheckingApply(ClassBuilder cb, ClassDesc cdB, Hir.SpecBehavior spec,
                                   MethodTypeDesc mtdApply, int n) {
        ClassDesc cdEnsures = ctx.cd(new GeneratedClass.Ensures(
                new GeneratedClass.BehaviorInterface(ctx.pkg, spec.name())));
        MethodTypeDesc mtdCheck = EnsuresGen.checkType(n);
        cb.withMethodBody(APPLY_INSIDE, mtdApply, CodegenContext.INSIDE_ACCESS, code -> {
            int answered = n + 1;    // this=0, the arguments are 1..n
            int carrier = n + 2;
            code.aload(0);
            for (int i = 0; i < n; i++) {
                code.aload(i + 1);
            }
            code.invokespecial(cdB, "apply$body", mtdApply);
            code.astore(answered);
            code.aload(answered);
            ResultBoundary.project(code, ctx.behavior(new ValueName.Behavior(ctx.pkg, spec.name())),
                    carrier);
            code.astore(carrier);
            for (int i = 0; i < n; i++) {
                code.aload(i + 1);
            }
            code.aload(carrier);
            code.invokestatic(cdEnsures, EnsuresGen.CHECK, mtdCheck);
            code.aload(answered);
            code.areturn();
        });
    }

    /**
     * A composition's own signature, worked out when the module's signatures were.
     *
     * <p>A composition resting on a stage that names nothing has none — it was abandoned there. A
     * module holding one is not emitted, so reaching this with no signature means the gate that
     * decides let something through that has no meaning, and there is nothing to emit for it.
     */
    private static Sig declaredSig(String module, Hir.PipeBehavior pipe,
                                   Map<ValueName.Behavior, Sig> sigs) {
        Sig sig = sigs.get(new ValueName.Behavior(module, pipe.name()));
        if (sig == null) {
            throw new IllegalStateException("`" + pipe.name() + "` reached codegen with no signature,"
                    + " at " + pipe.pos());
        }
        return sig;
    }

    /**
     * The routing settled for {@code named}.
     *
     * <p>A composition that reached codegen was checked, and a checked composition has one. Missing
     * means the two sets have come apart — a behavior emitted as a composition that the checker
     * never walked — which is not something to carry on past.
     */
    private static Composition composedOf(Map<ValueName.Behavior, Composition> compositions,
                                          ValueName.Behavior named) {
        Composition composed = compositions.get(named);
        if (composed == null) {
            throw new IllegalStateException("`" + named.name() + "` reached codegen as a"
                    + " composition with no routing settled for it");
        }
        return composed;
    }

    /** The behaviors a spec declares it depends on, by the name each is reached by. */
    private static List<ValueName.Behavior> requiredBy(Hir.SpecBehavior spec) {
        List<ValueName.Behavior> names = new ArrayList<>();
        for (Hir.Var req : spec.dependsOn()) {
            ValueName.Behavior reached = reachedBy(req);
            if (reached != null) {
                names.add(reached);
            }
        }
        return names;
    }

    /**
     * The declaration a type name written in a module being generated names.
     *
     * <p>Answered for the same reason {@link #reachedBy} is: what reaches the backend is an
     * elaboration a check handed over, and one is handed over only where
     * {@code Names.Sound} holds of the module — which resolution makes false as soon as it reports
     * a name denoting nothing.
     */
    static TypeSymbol names(Hir.Name name) {
        return switch (name) {
            case Hir.Name.Denoting d -> d.type();
            case Hir.Name.Unanswered u -> throw u.unexpectedHere();
        };
    }

    /**
     * The name a dependency or a pipeline stage is reached by.
     *
     * <p>Every name in a module reaching the backend was answered. An elaboration is handed over
     * only where {@code Names.Sound} holds of the module — whole or partial, both rest on it, and it
     * is false as soon as resolution reports a name denoting nothing; what is generated is built
     * from that answer and from nothing else. So one arriving here is not a mistake in the source —
     * it is this module being emitted with a hole in it, which is the thing that gate is for.
     *
     * <p>What a partial elaboration leaves out is an implementation and never a name. A behavior
     * whose implementation may not be made is declared here as its source declares it, so nothing
     * about which names resolve moves with what happened to check.
     */
    private static ValueName.Behavior reachedBy(Hir.Var named) {
        return switch (named) {
            case Hir.Var.Denoting d -> d.denotes() instanceof ValueName.Behavior behavior
                    ? behavior : null;
            case Hir.Var.Unanswered u -> throw u.unexpectedHere();
        };
    }

    /**
     * What constructing {@code named} takes injected, in its constructor's parameter order.
     *
     * <p>The requirements answer has an entry for every behavior the module declares, so a missing
     * one is that answer not holding together, and a class built as though it took nothing would
     * not link against what constructs it.
     */
    private static List<ValueName.Behavior> constructionRequirementsOf(
            Map<ValueName.Behavior, List<ValueName.Behavior>> behaviorDeps,
            ValueName.Behavior named) {
        List<ValueName.Behavior> required = behaviorDeps.get(named);
        if (required == null) {
            throw new IllegalStateException("`" + named + "` is declared and has no requirement"
                    + " set");
        }
        return required;
    }

    /**
     * The class behind a composed behavior: what {@code composed} says the composition does, in
     * bytecode.
     *
     * <p>Nothing here decides what a stage is offered. Which cases reach a stage, and what runs on
     * after it, is a fact about the Souther program and was settled where the composition was
     * checked; this walks the answer. A second walk of the declaration lived here, and what it
     * derived had to agree with what the composition's own signature was built from — two
     * derivations of one rule, one of them in a backend.
     */
    private byte[] generatePipe(Hir.PipeBehavior pipe, Composition composed,
                                Map<ValueName.Behavior, Sig> sigs,
                                Map<ValueName.Behavior, List<ValueName.Behavior>> behaviorDeps) {
        ClassDesc cdP = cdBehaviorImpl(pipe.name());   // the $Impl behind the public interface
        // the pipeline's injected fields are the union of its stages' requirements (spec
        // §composition-with-requirements)
        InjectionSlots reqStages =
                InjectionSlots.of(constructionRequirementsOf(behaviorDeps, own(pipe.name())), ctx);
        // the pipeline takes whatever its first stage takes (spec §sequential-composition), which is
        // what its own signature was built with
        Sig declared = declaredSig(ctx.pkg, pipe, sigs);
        int arity = declared.inputTypes().size();
        ClassDesc[] applyParams = new ClassDesc[arity];
        java.util.Arrays.fill(applyParams, CD_Object);
        MethodTypeDesc mtdApply = MethodTypeDesc.of(CD_Object, applyParams);

        return ctx.build(cdP, cb -> {
            cb.withFlags(pub(pipe.name()) | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER);
            // implements its public interface (which itself extends Behavior for a single-input one)
            cb.withInterfaceSymbols(cdBehavior(pipe.name()));
            emitInjection(cb, cdP, own(pipe.name()), reqStages);

            emitAdmittingApply(cb, cdP, declared.inputTypes(), mtdApply);
            cb.withMethodBody(APPLY_INSIDE, mtdApply, CodegenContext.INSIDE_ACCESS, code -> {
                // slot 1 always holds the running value (an output case, as an Object).
                List<Composition.Stage> stages = composed.stages();
                // stage 0 consumes the pipeline's arguments unconditionally
                applyFirstStage(code, cdP, stages.get(0).behavior(), arity, reqStages,
                        stages.get(0).answers(), arity + 1);
                Label end = code.newLabel();
                for (int i = 1; i < stages.size(); i++) {
                    Composition.Stage stage = stages.get(i);
                    switch (stage.routing()) {
                        // Anything the stage was not offered has left the main line: jump to the
                        // end rather than offering it to the stages after this one (spec
                        // §type-routing). Branching to the end is what makes a retired case
                        // unreachable without tagging it — the same case type may legitimately
                        // reappear on the main line downstream.
                        case Composition.Routing.OnCases on -> {
                            Label doApply = code.newLabel();
                            for (TypeSymbol caseName : on.accepted()) {
                                code.aload(1);
                                code.instanceOf(ctx.caseCarrierClass(caseName));
                                code.ifne(doApply);
                            }
                            code.goto_(end);
                            code.labelBinding(doApply);
                        }
                        case Composition.Routing.Always _ -> { }
                    }
                    applyStage(code, cdP, stage.behavior(), reqStages, stage.answers(), arity + 1);
                }
                code.labelBinding(end);
                code.aload(1);
                // The composition's own return: the running value is a Souther value, and this is
                // where it becomes a member of the union this composition answers with.
                ResultBoundary.inject(code, ctx, ctx.bridgedMembers(declared.outputType()),
                        arity + 1);
            });
            if (arity != 1) {
                emitTypedApplyBridge(cb, cdP,
                        typedApplyDesc(pipe.name(), declared.inputTypes(), declared.outputType()));
            }
        });
    }

    /**
     * Applies the first stage to the pipeline's own arguments, leaving the result in slot 1.
     *
     * <p>Only this stage may take other than one input (spec §sequential-composition). Such a behavior does not
     * implement {@code Behavior} — that interface takes one value — so it is called on its own
     * class rather than through the interface. An injected one is that class: the pipeline holds it
     * in the field it was bound to, and its {@code apply} is typed rather than erased (issue #57),
     * so the arguments are cast from the erased {@code apply(Object,…)} this body lives on. A
     * zero-input stage takes that same path with nothing to cast.
     */
    private void applyFirstStage(CodeBuilder code, ClassDesc cdP, ValueName.Behavior stage,
                                 int arity, InjectionSlots held, Type stageOut, int slot) {
        if (arity == 1) {
            applyStage(code, cdP, stage, held, stageOut, slot);
            return;
        }
        LinkageProjection.Behavior linked = ctx.behavior(stage);
        pushStage(code, cdP, linked, held);
        // What a stage Java supplies is applied by is its typed apply, so the arguments are cast
        // from the erased apply(Object,…) this body lives on; one built here is applied by the
        // erased entry on its implementation, and takes them as they are.
        LinkageProjection.Invocation apply = stageEntry(linked);
        for (int i = 0; i < arity; i++) {
            code.aload(i + 1);
            ClassDesc param = apply.methodType().parameterType(i);
            if (!param.equals(CD_Object)) {
                code.checkcast(param);
            }
        }
        CodegenContext.invoke(code, apply);
        projectStage(code, linked, slot);
        admitStageAnswer(code, linked, stageOut);
        checkStageAtCrossing(code, linked, arity, slot + 1);
        code.astore(1);
    }

    /**
     * The entry a stage is applied through: the typed {@code apply} of one Java supplies, and the
     * domain's entry on the implementation of one this compiler built, whichever module built it
     * ({@link CodegenContext#inside(LinkageProjection.Invocation)}).
     */
    private static LinkageProjection.Invocation stageEntry(LinkageProjection.Behavior linked) {
        return switch (linked.realization()) {
            case IMPLEMENTED -> CodegenContext.inside(linked.construction().orElseThrow().erasedApply());
            case SUPPLIED_BY_JAVA -> linked.apply();
            case UNWRITTEN -> throw unwrittenStage(linked.behavior());
        };
    }

    /**
     * Lets in the answer of a stage Java supplies, on the stack as {@code projectStage} left it. A
     * stage this compiler emitted answers with a value the domain built, and is not asked again.
     */
    private void admitStageAnswer(CodeBuilder code, LinkageProjection.Behavior linked, Type stageOut) {
        if (linked.realization() == LinkageProjection.Realization.SUPPLIED_BY_JAVA) {
            Admission.emit(ctx, code, stageOut, CD_Object);
        }
    }

    /** Applies one pipeline stage to the running value in slot 1, storing the result back. A stage
     * is a behavior, or a {@code Type.decoder}/{@code Type.encoder} boundary codec (spec §sequential-composition). */
    private void applyStage(CodeBuilder code, ClassDesc cdP, ValueName.Behavior stage,
                            InjectionSlots held, Type stageOut, int slot) {
        // decode/encode are boundary edges, not pipeline stages (spec §sequential-composition): `>->` composes
        // behaviors only.
        LinkageProjection.Behavior linked = ctx.behavior(stage);
        pushStage(code, cdP, linked, held);
        code.aload(1);
        CodegenContext.invoke(code, stageEntry(linked));
        projectStage(code, linked, slot);
        admitStageAnswer(code, linked, stageOut);
        checkStageAtCrossing(code, linked, 1, slot + 1);
        code.astore(1);
    }

    /**
     * Holds an injected stage's answer to what it declared, with the answer on the stack as the
     * boxed carrier {@code projectStage} left it and its arguments still in the slots they came in.
     *
     * <p>A stage whose body this compiler emits holds itself where it answers, so nothing is emitted
     * for it here — this is the same crossing a call from a body makes, at the place a pipeline
     * makes it, and asked of the stage's projection as that one is, whichever module declares the
     * stage. Read before the running value is stored back, because storing it is what overwrites
     * the argument a single-input stage was given.
     */
    private void checkStageAtCrossing(CodeBuilder code, LinkageProjection.Behavior stage,
                                      int arity, int carrier) {
        if (stage.checkedWhereCalled().isEmpty()) {
            return;
        }
        code.astore(carrier);
        for (int i = 0; i < arity; i++) {
            code.aload(i + 1);
        }
        code.aload(carrier);
        CodegenContext.invoke(code, stage.checkedWhereCalled().orElseThrow());
        code.aload(carrier);
    }

    /** A stage answered with a member of its own result union; the running value the next stage sees
     * is a Souther value again (spec §jvm-anonymous-union). The same conversion a body does after a call. */
    private void projectStage(CodeBuilder code, LinkageProjection.Behavior stage, int slot) {
        ResultBoundary.project(code, stage, slot);
    }

    /** Pushes the behavior object for a pipeline stage: an injected required field, or a fresh
     * body-behavior instance constructed with the required dependencies it declares (spec
     * §composition-with-requirements).
     *
     * <p>Which of the two is decided by the stage's realization and by nothing else. A behavior
     * with an implementation is built here even where another behavior of the module holds it as a
     * dependency: the composition was handed what that behavior requires, not the behavior. One
     * nobody has written is neither, and the checker refuses a composition over it (spec
     * §unwritten-behavior). */
    private void pushStage(CodeBuilder code, ClassDesc cdP, LinkageProjection.Behavior linked,
                           InjectionSlots held) {
        ValueName.Behavior stage = linked.behavior();
        switch (linked.realization()) {
            case SUPPLIED_BY_JAVA -> {
                InjectionSlots.Slot slot = held.of(stage);
                code.aload(0);
                code.getfield(cdP, slot.fieldName(), slot.type());
            }
            case IMPLEMENTED -> buildStage(code, cdP, stage, linked.construction().orElseThrow(),
                    held);
            case UNWRITTEN -> throw unwrittenStage(stage);
        }
    }

    private static IllegalStateException unwrittenStage(ValueName.Behavior stage) {
        return new IllegalStateException("`" + stage + "` is a stage here and nobody has written"
                + " it, so there is nothing to hold and nothing to build");
    }

    /** Constructs {@code stage}'s implementation from the composition's own fields. */
    private void buildStage(CodeBuilder code, ClassDesc cdP, ValueName.Behavior stage,
                            LinkageProjection.Construction built, InjectionSlots held) {
        code.new_(built.implementationClass());
        code.dup();
        List<ValueName.Behavior> deps = built.dependencies();
        for (int i = 0; i < deps.size(); i++) {
            // Reuse the composition's own field: it holds the dependency and hands it to the stage
            // it builds. Which field that is is the composition's to say — the stage keeps the same
            // dependency in a field of its own, at whatever position its own list puts it — so the
            // read is asked of the slots this class was emitted with.
            //
            // The field is typed by what the dependency's projection says it is held as, and the
            // stage's constructor takes it as what the stage's projection says: one fact about the
            // dependency, read twice, which a class that verifies has to find the same.
            InjectionSlots.Slot slot = held.of(deps.get(i));
            ClassDesc takes = built.constructorType().parameterType(i);
            if (!slot.type().equals(takes)) {
                throw new IllegalStateException("`" + stage + "` is built taking `" + deps.get(i)
                        + "` as " + takes.descriptorString() + ", and it is held here as "
                        + slot.type().descriptorString());
            }
            code.aload(0);
            code.getfield(cdP, slot.fieldName(), slot.type());
        }
        code.invokespecial(built.implementationClass(), "<init>", built.constructorType());
    }

    // --- value class members ---

    // --- source compatibility: which extra source decoders a type's shape supports (spec §codec-generation) ---

    // --- $Dec class ---

    /** Pushes each field value in declaration order, sourced from an explicit init or a spread. */

    // --- $Enc class ---

    // --- helpers ---

    private void unbox(CodeBuilder code, Type type, int slot) {
        JvmTypes.unbox(code, type, slot, ctx);
    }

}
