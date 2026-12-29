package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.ast.WrittenName;
import souther.compiler.core.CompleteSignature;
import souther.compiler.diag.CompileException;
import souther.compiler.stdlib.Stdlib;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.MaterialisationSite;
import souther.compiler.types.ReachName;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes on each binding of a function the type its uses give it, where the author wrote none
 * (spec §a-function-binding-has-one-type).
 *
 * <p>Read off the body as it is written, each call standing on what its declaration says it takes
 * and answers. A function handed over is handed to a function type there, and what the callee does
 * with it is no use the caller wrote. In an expansion that place is gone: what is left is the
 * function applied to whatever the callee's body gives it. So this comes before any expansion, and
 * every representation expanded from the body holds the one type.
 *
 * <p>This is the only place that decides it. An expansion reads each use on a copy of its own, and
 * would take a function at a type apiece where this found it one and refused the body at that. So
 * each binding leaves here in one of three ways: with its type written on it; in a definition that
 * is refused, whatever its expansion comes to; or with nothing in its definition to say what it
 * takes, and then what a copy of that definition gives it is held to being one type where it is
 * copied to. That one function is left to the copies leaves no other to them: what no reader of the
 * definition has a say in is written, or refused, here.
 *
 * <p>Whether an expansion would take a function at a type apiece is asked of what leaves here: the
 * definitions are read again with the types written on them. A type written on one function is
 * written of all that it answers, so it says that of functions that no binding of the author's
 * holds, and of those a copied body binds.
 */
public final class FunctionTypes {

    private final Symbols symbols;
    private final DeclarationAccess declarations;
    private final Map<ValueName.Behavior, ReqSig> reqSigs;
    private final Map<ValueName.Behavior, ReqSig> calleeSigs;
    private final HelperTable table;
    private final HelperGraph graph;
    private final HelperInliner standing;
    private final Preserved.Settling values = new Preserved.Settling();
    private final Map<String, StandingSignature> signatures = new HashMap<>();
    /** {@link #signatures} as a scope holds it, or null where one was signed since. Every body read
     *  between two that are signed is read against this one copy. */
    private Map<String, StandingSignature> standingCalls;
    private final Set<ReachName.Declaration> asked = new HashSet<>();
    /** The values whose own body is of no type, and the helpers whose is of none wherever they are
     *  called. */
    private final Set<ReachName.Declaration> ofNoType = new HashSet<>();
    /** Those that hold a function whose type what reads them says, and those that name one. */
    private final Set<ReachName.Declaration> typedWhereRead = new HashSet<>();
    private final Map<String, Refused> refused = new LinkedHashMap<>();
    private final Map<String, CompileException> why = new LinkedHashMap<>();
    /** What each clause that is refused is refused for. */
    private final List<CompileException> clausesRefused = new ArrayList<>();
    /** The definitions of this module refused before this reads any, whose functions no reader is
     *  refused for as well. */
    private final Set<ValueName> refusedAlready;
    /** Whether each declaration asked about binds a function no type is written on, or copies one
     *  that does. */
    private final Map<ReachName.Declaration, Boolean> holdsOneLeftOpen = new HashMap<>();
    /** The names of the definitions giving more than one type to a function that none was written
     *  on by reading them. */
    private final Set<String> givingMoreThanOne = new HashSet<>();

    /**
     * A module with the type of each function a binding holds written on the binding.
     *
     * @param refused the definitions binding a function that are refused as they are written, by
     *                name. What for is {@link Settling}'s to say
     */
    public record Written(Hir.Module module, Map<String, Refused> refused) {
        public Written {
            refused = Collections.unmodifiableMap(new LinkedHashMap<>(refused));
        }
    }

    /** When what a definition is refused for as it is written is said. */
    public enum Refused {
        /** Whatever its expansion is refused for: a function used at two types is why some copy of
         *  it does not hold. */
        OF_TWO_TYPES,
        /** Once its expansion holds. What is wrong in both is said as it is of the expansion. */
        OF_ANYTHING_ELSE
    }

    /** What settling a module came to, and what each definition it refuses is refused for. */
    public record Settling(Written written, Map<String, CompileException> why) {
        public Settling {
            why = Collections.unmodifiableMap(new LinkedHashMap<>(why));
        }
    }

    /** What a check of the definitions of a module asks of how they hold as they are written. */
    public interface AsWritten {

        /** When {@code definition} is refused, or null where it holds. */
        Refused refused(String definition);

        /** What a definition that is refused is refused for. */
        CompileException why(String definition);
    }

    private FunctionTypes(HelperTable table, Symbols symbols, DeclarationAccess declarations,
                          Map<ValueName.Behavior, ReqSig> reqSigs,
                          Map<ValueName.Behavior, ReqSig> calleeSigs,
                          Set<ValueName> refusedAlready) {
        this.refusedAlready = refusedAlready;
        this.symbols = symbols;
        this.declarations = declarations;
        this.reqSigs = reqSigs;
        this.calleeSigs = calleeSigs;
        this.table = table;
        this.graph = HelperGraph.of(table);
        this.standing = HelperInliner.over(table, graph, ValueAtAReference.SHARED_PER_REGION)
                .namingBehaviors(InjectionSigs.arities(calleeSigs))
                .leavingStanding(reaches -> signatures.containsKey(reaches.rendered()));
        // A call of any of them stands wherever it is copied to, so what one is called under is here
        // whichever body is read and whatever it names itself.
        this.signatures.putAll(HelperTyping.recursiveCallSigsInReach(this.standing));
    }

    private static FunctionTypes of(Hir.Module module, Symbols symbols,
                                    DeclarationAccess declarations,
                                    Map<ValueName.Behavior, ReqSig> reqSigs,
                                    Map<ValueName.Behavior, ReqSig> calleeSigs,
                                    ClosedImports imports) {
        return new FunctionTypes(HelperTable.of(module, imports, InliningPolicy.DISCHARGE,
                symbols.library()), symbols, declarations, reqSigs, calleeSigs, Set.of());
    }

    /** What reads {@code written}, the module this read, with the types this wrote on it. */
    private FunctionTypes over(Hir.Module written, ClosedImports imports) {
        return new FunctionTypes(HelperTable.of(written, imports, InliningPolicy.DISCHARGE,
                symbols.library()), symbols, declarations, reqSigs, calleeSigs,
                refusedOf(written));
    }

    /** The definitions of {@code module} this refused. */
    private Set<ValueName> refusedOf(Hir.Module module) {
        return refused.keySet().stream().map(name -> new ValueName.Helper(module.name(), name))
                .collect(Collectors.toUnmodifiableSet());
    }

    private void refuse(String definition, Refused as, CompileException why) {
        if (refused.putIfAbsent(definition, as) == null) {
            this.why.put(definition, why);
        }
    }

    /**
     * {@code module} with the type of each function a binding holds written on the binding.
     *
     * @param reqSigs what the behaviors a body is handed take and answer
     * @param calleeSigs what those a body may call by name do
     * @param published what the modules it imports publish to it, asked for only where a body binds a
     *                  function or names what another module declares
     */
    static Settling written(Hir.Module module, Symbols symbols, DeclarationAccess declarations,
                            Map<ValueName.Behavior, ReqSig> reqSigs,
                            Map<ValueName.Behavior, ReqSig> calleeSigs,
                            PublishedImports published) {
        Set<String> binding = binding(module, module.fns());
        if (binding.isEmpty() && module.fns().stream().noneMatch(fn -> fn.body() != null
                && namesAnImport(fn.writtenBody()))) {
            return new Settling(new Written(module, Map.of()), Map.of());
        }
        Map<String, Hir.SpecBehavior> behaviors = new HashMap<>();
        for (Hir.BehaviorDef each : module.behaviors()) {
            if (each instanceof Hir.SpecBehavior spec) {
                behaviors.put(spec.name(), spec);
            }
        }
        ClosedImports imported = published.closedUnder(InliningPolicy.DISCHARGE);
        FunctionTypes types = of(module, symbols, declarations, reqSigs, calleeSigs, imported);
        Hir.Module written = types.written(module, binding, behaviors);
        // One binding none is read as well where one is copied into it that is open yet, or where it
        // answers one of another module.
        FunctionTypes after = types.over(written, imported);
        written.fns().stream().filter(fn -> fn.body() != null && (binding.contains(fn.name())
                        ? types.givingMoreThanOne.contains(fn.name())
                        : after.copiesOneLeftOpen(fn.writtenBody())
                                || leavesAFunctionUntyped(fn, after.table::reached)))
                .forEach(fn -> after.refuseLeftOpen(fn, behaviors.get(fn.name())));
        after.refused.forEach((name, as) -> types.refuse(name, as, after.why.get(name)));
        return new Settling(new Written(written, types.refused), types.why);
    }

    /**
     * The same of what a clause is read from: the clauses, and the definitions one may name. A
     * clause calls no behavior, and neither does what it calls. What one of those definitions is
     * refused for is said where the module's are checked.
     */
    static ForClauses writtenForClauses(Hir.Module module, Symbols symbols,
                                        DeclarationAccess declarations,
                                        PublishedImports published) {
        Set<String> binding = binding(module, reachedByClauses(module));
        if (binding.isEmpty() && clauses(module).noneMatch(clause ->
                bindsAFunction(clause) || namesAnImport(clause))) {
            return new ForClauses(module, List.of());
        }
        ClosedImports imported = published.closedUnder(InliningPolicy.DISCHARGE);
        FunctionTypes types = of(module, symbols, declarations, Map.of(), Map.of(), imported);
        Hir.Module written = types.written(module, binding, Map.of());
        FunctionTypes after = types.over(written, imported);
        Hir.Module clauses = written.withDefs(module.defs().stream().map(after::written).toList())
                .withBehaviors(module.behaviors().stream()
                        .map(each -> after.written(module.name(), each)).toList());
        return new ForClauses(clauses, after.clausesRefused);
    }

    /** A module as its clauses are read from it, and what each clause that is refused is refused
     *  for. One that is has no meaning there ({@link #ofNoMeaning}), and the rest are read. */
    record ForClauses(Hir.Module module, List<CompileException> refused) {
        ForClauses {
            refused = List.copyOf(refused);
        }
    }

    /** Those of {@code among} that bind a function or answer one, declaring no type for it. What is
     *  wrong with one answering a function is said here or, where its readers have a say in it, by
     *  each of them: checked by itself, it has no type to be read at. One answering what another
     *  module declares is not among them. */
    private static Set<String> binding(Hir.Module module, Collection<Hir.FnDef> among) {
        Map<String, Hir.FnDef> helpers = HelperInliner.helpersOf(module);
        return among.stream().filter(fn -> fn.body() != null && (bindsAFunction(fn.writtenBody())
                        || leavesAFunctionUntyped(fn, each -> each instanceof ReachName.Own own
                                ? helpers.get(own.denotes().name()) : null)))
                .map(Hir.FnDef::name).collect(Collectors.toSet());
    }

    /** Whether {@code fn} answers a function and declares no type for it, {@code declaring} giving
     *  the definition a name reaches or null. */
    private static boolean leavesAFunctionUntyped(Hir.FnDef fn,
            Function<ReachName.Declaration, Hir.FnDef> declaring) {
        return fn.declaredReturn() == null && answersAFunction(fn.writtenBody(), declaring);
    }

    /** Whether {@code e} answers a function: one written there, or what a definition declares or
     *  answers in turn. */
    private static boolean answersAFunction(Hir.Expr e,
            Function<ReachName.Declaration, Hir.FnDef> declaring) {
        return answersAFunction(e, declaring, new HashSet<>());
    }

    private static boolean answersAFunction(Hir.Expr e,
            Function<ReachName.Declaration, Hir.FnDef> declaring, Set<Hir.FnDef> asked) {
        Hir.Expr applied = e;
        while (applied instanceof Hir.Apply call) {
            applied = call.function();
        }
        if (applied instanceof Hir.Block) {
            return true;
        }
        if (!(applied instanceof Hir.Var.Denoting name)) {
            return Elaborator.answeredBy(e).stream()
                    .anyMatch(each -> answersAFunction(each, declaring, asked));
        }
        if (!(name.denotes() instanceof ValueName.Helper)
                || !(name.reachesADeclaration() instanceof ReachName.Declaration declared)
                || !(declaring.apply(declared) instanceof Hir.FnDef fn)) {
            return false;
        }
        if (applied == e && !fn.params().isEmpty()) {
            return true;
        }
        if (fn.declaredReturn() != null) {
            return fn.declaredReturn().asFn() != null;
        }
        return fn.body() != null && asked.add(fn)
                && answersAFunction(fn.writtenBody(), declaring, asked);
    }

    /** The definitions of {@code module} its clauses name, and those the bodies of these do. */
    private static List<Hir.FnDef> reachedByClauses(Hir.Module module) {
        Map<String, Hir.FnDef> helpers = HelperInliner.helpersOf(module);
        Map<String, Hir.FnDef> named = new LinkedHashMap<>();
        Deque<Hir.Expr> toRead = new ArrayDeque<>(clauses(module).toList());
        while (!toRead.isEmpty()) {
            for (ReachName.Declaration each : reached(toRead.pop())) {
                Hir.FnDef helper = each instanceof ReachName.Own own
                        ? helpers.get(own.denotes().name()) : null;
                if (helper != null && named.putIfAbsent(helper.name(), helper) == null
                        && helper.body() != null) {
                    toRead.push(helper.writtenBody());
                }
            }
        }
        return List.copyOf(named.values());
    }

    private static Stream<Hir.Expr> clauses(Hir.Module module) {
        return Stream.concat(module.defs().stream()
                        .flatMap(def -> def instanceof Hir.Data data ? clauses(data)
                                : Stream.empty()),
                module.behaviors().stream()
                        .flatMap(each -> each instanceof Hir.SpecBehavior spec ? clauses(spec)
                                : Stream.empty()));
    }

    private static Stream<Hir.Expr> clauses(Hir.Data data) {
        return data.invariants().stream().map(Hir.InvariantClause::expr);
    }

    private static Stream<Hir.Expr> clauses(Hir.SpecBehavior spec) {
        return spec.ensures().stream().flatMap(clause -> clause.arms().stream())
                .map(Hir.EnsuresArm::expr);
    }

    /** Whether {@code e} names what another module declares, so that what the imports publish has to
     *  be read with it: the body named says what it takes, and may hold a function that is open
     *  there. */
    static boolean namesAnImport(Hir.Expr e) {
        return reached(e).stream().anyMatch(each -> each instanceof ReachName.OfModule);
    }

    /** Whether {@code e} binds a function, or one left open is copied into it. */
    private boolean standsOnAFunction(Hir.Expr e) {
        return bindsAFunction(e) || copiesOneLeftOpen(e);
    }

    /** Whether a body {@code e} reaches binds a function that no type is written on. */
    private boolean copiesOneLeftOpen(Hir.Expr e) {
        boolean open = false;
        for (ReachName.Declaration each : reached(e)) {
            if (!holdsOneLeftOpen.containsKey(each)) {
                holdsOneLeftOpen.put(each, false);
                Hir.FnDef named = table.reached(each);
                holdsOneLeftOpen.put(each, named != null && named.body() != null
                        && ((bindsAFunction(named.writtenBody())
                                && !refusedAlready.contains(each.denotes()))
                        || copiesOneLeftOpen(named.writtenBody())));
            }
            open |= holdsOneLeftOpen.get(each);
        }
        return open;
    }

    private Hir.Module written(Hir.Module module, Set<String> binding,
                               Map<String, Hir.SpecBehavior> behaviors) {
        Map<String, Read> reads = new HashMap<>();
        for (Hir.FnDef fn : module.fns()) {
            if (binding.contains(fn.name())
                    && read(fn, behaviors.get(fn.name())) instanceof Read read) {
                reads.put(fn.name(), read);
            }
        }
        // Each was read over the others as they are written, so a function of two types was met in
        // the definition binding it and again in every copy of that.
        // One refused for a copy is as it was written: that copy has no meaning in it either.
        Set<ValueName> refusedHere = refusedOf(module);
        for (String name : List.copyOf(refused.keySet())) {
            if (refused.get(name) == Refused.OF_TWO_TYPES
                    && isInACopyOf(refusedHere, reads.get(name).functions().refusedIn())) {
                refused.remove(name);
                why.remove(name);
                reads.remove(name);
            }
        }
        return module.withFns(module.fns().stream().map(fn -> reads.get(fn.name())
                instanceof Read read ? written(fn, read) : fn).toList());
    }

    /** {@code fn} with the types its own body settles written in it, or {@link #ofNoMeaning} where a
     *  function in it is of two. */
    private Hir.FnDef written(Hir.FnDef fn, Read read) {
        if (refused.get(fn.name()) == Refused.OF_TWO_TYPES) {
            return fn.withBody(new Hir.FnBody.Written(ofNoMeaning(fn.writtenBody())));
        }
        Hir.Expr body = fn.writtenBody();
        Map<BindingId, Hir.FnType> found = new LinkedHashMap<>(writtenIn(body, read.functions()));
        if (read.settledHere() != null) {
            found.keySet().retainAll(read.settledHere());
        }
        if (!read.functions().givenMoreThanOne(found.keySet()).isEmpty()) {
            givingMoreThanOne.add(fn.name());
        }
        return found.isEmpty() ? fn
                : fn.withBody(new Hir.FnBody.Written(writtenOn(body, found)));
    }

    /**
     * {@code body}, the whole of a definition or a clause that is refused, for what reads it: behind
     * a name that denotes nothing, which is what one resting on something reported already is
     * ({@link Unanswerable}).
     *
     * <p>A copy of a definition's body would be refused at a line of the definition, for one of the
     * uses its author is told do not agree. Whatever reads it, in whichever module, would then say
     * of it what is not said where it is checked. What the body names is still there to be walked.
     */
    private static Hir.Expr ofNoMeaning(Hir.Expr body) {
        Hir.Expr nothing = new Hir.Var.Unanswered(WrittenName.synthetic("refused", body.pos()),
                null, null);
        return new Hir.Tuple(List.of(nothing, body), body.pos(), body.region());
    }

    /** Refuses {@code fn}, read with every type written that is, where it still gives a function more
     *  than one. */
    private void refuseLeftOpen(Hir.FnDef fn, Hir.SpecBehavior spec) {
        Read read = read(fn, spec);
        if (read != null) {
            leftOpen(read.functions()).ifPresent(
                    why -> refuse(fn.name(), Refused.OF_ANYTHING_ELSE, why));
        }
    }

    /** What reading a definition as it is written found of each function in it. {@code settledHere}
     *  is those that what reads the definition has no say in, where the rest is left to it, and
     *  null where none is. */
    private record Read(OneTypeForABinding functions, Set<BindingId> settledHere) {}

    /** Reads {@code fn} as it is written, refusing it where that is to be, or answers null where
     *  that is not to be read. */
    private Read read(Hir.FnDef fn, Hir.SpecBehavior spec) {
        Scope env = Scope.OF_WHAT_IS_EXPANDED;
        Type answers;
        Set<BindingId> open = new HashSet<>();
        Map<BindingId, ValueName.Behavior> injected = Map.of();
        if (spec == null) {
            for (Hir.FnParam p : fn.params()) {
                if (p.type() == null) {
                    return null;
                }
                Type takes = TypeOps.resolveParamType(p.type());
                env = env.with(p.binder(), takes);
                if (Type.mentions(takes, t -> t instanceof Type.Open)) {
                    open.add(p.binder().id());
                }
            }
            answers = fn.declaredReturn() == null ? null : TypeOps.successType(fn.declaredReturn());
        } else {
            SpecImplementation.Implemented implemented = SpecImplementation.align(spec, fn);
            for (SpecImplementation.ParameterBinding.AnInput input : implemented.declaredInputs()) {
                env = env.with(input.written().binder(),
                        TypeOps.successType(input.declared().type()));
            }
            injected = implemented.injectedBindings();
            answers = TypeOps.successType(spec.ret());
        }
        OneTypeForABinding functions = functions();
        Hir.Expr read = null;
        Set<BindingId> settledHere = null;
        try {
            read = standing(fn, injected);
            if (read == null) {
                return null;
            }
            Elaborator.elaborateOver(functions, read, reaching(env), context(injected), answers);
            if (answers == null && functions.ofNoKnownType(false) instanceof Hir.LetIn unsaid) {
                throw Elaborator.ofNoKnownType(unsaid);
            }
        } catch (Unanswerable _) {
            return null;
        } catch (CompileException e) {
            boolean toItsReaders = answers == null && mayBeSaidWhereRead(read, functions);
            if (toItsReaders && read == null) {
                return null;
            }
            CompileException settled = e;
            Scope around = reaching(env);
            LeftToReaders.Definition definition = new LeftToReaders.Definition(read, open,
                    name -> declared(name, around));
            if (toItsReaders) {
                Elaborator.elaborateForItsReaders(functions, read, around, context(injected));
                settled = functions.refusedWhateverIsSaid(definition);
            }
            if (settled == null) {
                settledHere = functions.settledIn(definition);
            } else {
                refuse(fn.name(), functions.refusedOne() ? Refused.OF_TWO_TYPES
                        : Refused.OF_ANYTHING_ELSE, settled);
            }
        }
        return new Read(functions, settledHere);
    }

    /** The type declared of what {@code name} names, in {@code around} or by what declares it, or null
     *  where neither says one. */
    private Type declared(Hir.Var.Denoting name, Scope around) {
        return switch (name.denotes()) {
            case ValueName.Behavior behavior when calleeSigs.get(behavior) instanceof ReqSig sig ->
                    Type.fn(sig.params(), sig.success());
            case ValueName.Stdlib.Operation operation when symbols.library()
                    .intrinsicOf(operation) instanceof Stdlib.Intrinsic kernel ->
                    Type.fn(kernel.signature().parameters(), kernel.signature().result());
            case ValueName.Stdlib.Operation operation when Preserved.byTheLanguagesOwnOperations()
                    .signatureOf(operation) instanceof CompleteSignature kept
                    && !kept.params().isEmpty() -> Type.fn(kept.params(), kept.result());
            default -> around.of(name.denotes(), name.reaches());
        };
    }

    /** Whether {@code read}, a body declaring no answer, was refused with something yet to be said
     *  that a copy of it may have said: it answers a function, or binds one that nothing in it says
     *  the type of. */
    private boolean mayBeSaidWhereRead(Hir.Expr read, OneTypeForABinding functions) {
        return read == null || answersAFunction(read, table::reached)
                || functions.ofNoKnownType(false) != null;
    }

    /** What a body with every type written on it that is, and {@code functions} as it was read, is
     *  refused for: the first function it gives more than one type, which has to say what it takes.
     *  One bound in a definition that is refused is said there. */
    private Optional<CompileException> leftOpen(OneTypeForABinding functions) {
        return functions.givenMoreThanOne(Set.of()).stream()
                .filter(li -> !isInACopyOf(refusedAlready, li.binder().id().owner()))
                .findFirst().map(FunctionTypes::leftOpen);
    }

    private static CompileException leftOpen(Hir.LetIn li) {
        return Elaborator.ofNoKnownType(li, li.binder().pos());
    }

    /** Whether what {@code owner} owns was bound in a copy of one of {@code definitions}, or in one
     *  standing inside such a copy. */
    private static boolean isInACopyOf(Set<ValueName> definitions, BindingOwner owner) {
        return switch (owner) {
            case BindingOwner.Expansion copy -> definitions.contains(copy.expanded())
                    || isInACopyOf(definitions, copy.within());
            case BindingOwner.Build built -> definitions.contains(built.value())
                    || isInACopyOf(definitions, built.within());
            case BindingOwner.Synthesized made -> isInACopyOf(definitions, made.within());
            case BindingOwner.OfValue _, BindingOwner.OfSignature _, BindingOwner.OfFields _,
                 BindingOwner.OfData _ -> false;
        };
    }

    /** {@code def} with those types written in its clauses. */
    private Hir.Def written(Hir.Def def) {
        if (!(def instanceof Hir.Data data)
                || clauses(data).noneMatch(this::standsOnAFunction)) {
            return def;
        }
        Scope fields;
        try {
            fields = DataChecker.fieldScope(data.declares(), TypeOps.fieldTypes(data, symbols),
                    FieldBindings.asWritten(symbols));
        } catch (CompileException | Unanswerable _) {
            return def;   // what its fields are is refused where the declaration is read
        }
        BindingOwner owner = new BindingOwner.OfData(data.declares());
        WrittenOwner.Declaration writer =
                new WrittenOwner.Declaration(data.declares().key());
        return new Hir.Data(data.written(), data.declares(), data.newtype(), data.includes(),
                data.fields(), Hir.mapClauses(data.invariants(), (ordinal, clause) ->
                        writtenClause(clause, List.of(fields), owner,
                                new MaterialisationSite.Invariant(writer, ordinal))),
                data.pos());
    }

    /** The same of the clauses of {@code behavior}. An arm of several cases is one rule for each,
     *  and what it binds is one function in all of them. */
    private Hir.BehaviorDef written(String module, Hir.BehaviorDef behavior) {
        if (!(behavior instanceof Hir.SpecBehavior spec)
                || clauses(spec).noneMatch(this::standsOnAFunction)) {
            return behavior;
        }
        BehaviorContract contract;
        try {
            contract = BehaviorChecker.contractAsWritten(spec, module, declarations.listed(),
                    declarations.kinds(), declarations.sums());
        } catch (CompileException | Unanswerable _) {
            return behavior;   // refused where the declaration is read
        }
        BindingOwner owner = BehaviorContract.ownerOf(contract.behavior());
        WrittenOwner.Stated stated = new WrittenOwner.Stated(module, spec.name());
        List<Hir.EnsuresClause> clauses = new ArrayList<>();
        int ordinal = 0;
        for (int at = 0; at < spec.ensures().size(); at++) {
            Hir.EnsuresClause clause = spec.ensures().get(at);
            List<Hir.EnsuresArm> arms = new ArrayList<>();
            for (int each = 0; each < clause.arms().size(); each++) {
                Hir.EnsuresArm arm = clause.arms().get(each);
                int rule = ordinal++;
                List<Scope> scopes = contract.rules().stream()
                        .filter(one -> one.id().arm() == rule)
                        .map(one -> BehaviorChecker.scopeOf(contract, one)).toList();
                arms.add(arm.with(writtenClause(arm.expr(), scopes, owner,
                        new MaterialisationSite.Ensures(stated, at, each))));
            }
            clauses.add(new Hir.EnsuresClause(clause.name(), List.copyOf(arms), clause.pos(),
                    clause.region()));
        }
        return new Hir.SpecBehavior(spec.written(), spec.params(), spec.ret(), spec.constructs(),
                spec.dependsOn(), List.copyOf(clauses), spec.pos());
    }

    /** {@code clause} with those types written in it, or refused where reading it for them is. */
    private Hir.Expr writtenClause(Hir.Expr clause, List<Scope> scopes, BindingOwner owner,
                                   MaterialisationSite root) {
        try {
            return writtenOn(clause, inAClause(clause, scopes, owner, root));
        } catch (CompileException refused) {
            clausesRefused.add(refused);
            return ofNoMeaning(clause);
        }
    }

    /** The type of each function {@code clause} binds, read in each of {@code scopes}. */
    private Map<BindingId, Hir.FnType> inAClause(Hir.Expr clause, List<Scope> scopes,
                                                BindingOwner owner, MaterialisationSite root) {
        if (!standsOnAFunction(clause)) {
            return Map.of();
        }
        Map<BindingId, Hir.FnType> found = new LinkedHashMap<>();
        for (Scope scope : scopes) {
            OneTypeForABinding functions = clauseRead(clause, scope, owner, root);
            if (functions == null) {
                return Map.of();
            }
            Map<BindingId, Hir.FnType> here = writtenIn(clause, functions);
            if (!functions.givenMoreThanOne(here.keySet()).isEmpty()) {
                OneTypeForABinding after = clauseRead(writtenOn(clause, here), scope, owner, root);
                Optional<CompileException> open = after == null ? Optional.empty()
                        : leftOpen(after);
                if (open.isPresent()) {
                    throw open.get();
                }
            }
            for (Hir.LetIn li : bound(clause)) {
                Hir.FnType type = here.get(li.binder().id());
                if (type != null && found.putIfAbsent(li.binder().id(), type)
                        instanceof Hir.FnType before && !before.equals(type)) {
                    throw leftOpen(li);
                }
            }
        }
        return Collections.unmodifiableMap(found);
    }

    /** What reading {@code clause} in {@code scope} found of each function in it, or null where it
     *  is not to be read. */
    private OneTypeForABinding clauseRead(Hir.Expr clause, Scope scope, BindingOwner owner,
                                          MaterialisationSite root) {
        OneTypeForABinding functions = functions();
        try {
            if (restsOnWhatIsRefused(clause)) {
                return null;
            }
            Elaborator.elaborateOver(functions, FunctionsAnswered.boundIn(Lower.desugarExpr(
                            reading().inline(clause, owner, root))),
                    reaching(scope), context(Map.of()), null);
        } catch (Unanswerable _) {
            return null;
        }
        return functions;
    }

    /** What {@code functions} found of each function bound in {@code body} itself, and not of those
     *  bound in what is copied into it. */
    private static Map<BindingId, Hir.FnType> writtenIn(Hir.Expr body,
                                                       OneTypeForABinding functions) {
        Map<BindingId, Hir.FnType> found = new LinkedHashMap<>(functions.types());
        found.keySet().retainAll(bound(body).stream().map(li -> li.binder().id())
                .collect(Collectors.toSet()));
        return Collections.unmodifiableMap(found);
    }

    private OneTypeForABinding functions() {
        return new OneTypeForABinding(declarations.kinds(), declarations.sums());
    }

    private static boolean bindsAFunction(Hir.Expr e) {
        return !bound(e).isEmpty();
    }

    /** The bindings in {@code e} of what may be a function, that no type is written on. */
    private static List<Hir.LetIn> bound(Hir.Expr e) {
        List<Hir.LetIn> bound = new ArrayList<>();
        bound(e, bound);
        return Collections.unmodifiableList(bound);
    }

    private static void bound(Hir.Expr e, List<Hir.LetIn> to) {
        if (e instanceof Hir.LetIn li && !li.annotated() && mayBeAFunction(li.value())) {
            to.add(li);
        }
        Hir.forEachChild(e, child -> bound(child, to));
    }

    /** Whether {@code e} is of a form that answers a function. Another name of a local binding is
     *  left out: what is asked of it is asked where that one is bound. */
    private static boolean mayBeAFunction(Hir.Expr e) {
        return e instanceof Hir.Block || e instanceof Hir.If || e instanceof Hir.Match
                || e instanceof Hir.IfConstructed || e instanceof Hir.LetIn
                || (e instanceof Hir.Var.Denoting named
                        && !(named.denotes() instanceof ValueName.Local));
    }

    private static Hir.Expr writtenOn(Hir.Expr e, Map<BindingId, Hir.FnType> types) {
        if (types.isEmpty()) {
            return e;
        }
        Hir.Expr within = Hir.mapChildren(e, child -> writtenOn(child, types), name -> name);
        return within instanceof Hir.LetIn li && !li.annotated()
                && types.get(li.binder().id()) instanceof Hir.FnType type
                ? new Hir.LetIn(li.binder(), li.value(),
                        Hir.RetType.of(List.of(type), li.pos()), true,
                        li.opens(), li.body(), li.pos(), li.region())
                : within;
    }

    /** The body of {@code fn} as it is written, each call of what is signed standing, or null where
     *  it names what is of no type. */
    private Hir.Expr standing(Hir.FnDef fn, Map<BindingId, ValueName.Behavior> injected) {
        // The module is refused for what is of no type. Reading this over a copy of that body would
        // refuse it again, once for each path to it.
        if (restsOnWhatIsRefused(fn.writtenBody())) {
            return null;
        }
        // One handed over is the function it stands for, which how many it takes is needed to write.
        Map<BindingId, Integer> takes = new HashMap<>();
        injected.forEach((parameter, behavior) -> {
            if (reqSigs.get(behavior) instanceof ReqSig sig) {
                takes.put(parameter, sig.params().size());
            }
        });
        return FunctionsAnswered.boundIn(Lower.desugarExpr(
                reading().inline(fn.writtenBody(), takes, standing.bodyOf(fn.name()))));
    }

    /** Whether {@code e} names what is of no type, everything it names being signed. */
    private boolean restsOnWhatIsRefused(Hir.Expr e) {
        List<ReachName.Declaration> names = reached(e);
        names.forEach(this::sign);
        return names.stream().anyMatch(ofNoType::contains);
    }

    private HelperInliner reading() {
        return standing.readingSettledValues(Preserved.valuesAlreadySettled(values), _ -> null);
    }

    private CheckContext context(Map<BindingId, ValueName.Behavior> injected) {
        return new CheckContext(symbols, declarations, ReachedValueLocations.NOT_HELD, null,
                reqSigs).withCallees(calleeSigs).withDependencies(injected)
                .preserving(Preserved.byTheLanguagesOwnOperations()
                        .withValuesBuiltAsTemplates(values.snapshot()));
    }

    /** Whether a function is written in {@code e}, or a helper it names is one whose body is copied
     *  into it: what that takes may be known only where {@code e} is called. */
    private boolean writesAFunction(Hir.Expr e) {
        if (e instanceof Hir.Block || (e instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Helper
                && v.reachesADeclaration() instanceof ReachName.Declaration declared
                && table.reached(declared) instanceof Hir.FnDef named && !named.params().isEmpty()
                && !ofNoType.contains(declared)
                && !signatures.containsKey(declared.rendered()))) {
            return true;
        }
        boolean[] found = {false};
        Hir.forEachChild(e, child -> found[0] = found[0] || writesAFunction(child));
        return found[0];
    }

    /** The declarations of this module {@code e} names. */
    private static List<ReachName.Declaration> reached(Hir.Expr e) {
        List<ReachName.Declaration> all = new ArrayList<>();
        reached(e, all);
        return Collections.unmodifiableList(all);
    }

    private static void reached(Hir.Expr e, List<ReachName.Declaration> all) {
        if (e instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Helper
                && v.reachesADeclaration() instanceof ReachName.Declaration declared) {
            all.add(declared);
        }
        Hir.forEachChild(e, child -> reached(child, all));
    }

    /** Works out what a call of {@code declared} stands on, where its declaration and its body say
     *  the whole of it. */
    private void sign(ReachName.Declaration declared) {
        Hir.FnDef fn = table.reached(declared);
        if (fn == null || fn.body() == null || !asked.add(declared)) {
            return;
        }
        if (graph.recurses(declared)) {
            // A call of it stands on what it declares or on nothing, there being no copy of its
            // body to read instead, and it is refused for what it does not declare.
            if (signatures.get(declared.rendered()) instanceof StandingSignature.Unreadable) {
                ofNoType.add(declared);
            }
            return;
        }
        Scope env = Scope.OF_WHAT_IS_EXPANDED;
        List<Type> takes = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Hir.FnParam p : fn.params()) {
            if (p.type() == null) {
                return;
            }
            Type type = TypeOps.resolveParamType(p.type());
            takes.add(type);
            names.add(p.name());
            env = env.with(p.binder(), type);
        }
        Type answers = fn.declaredReturn() == null ? answered(declared, fn, env)
                : TypeOps.successType(fn.declaredReturn());
        if (answers == null) {
            return;
        }
        if (!fn.params().isEmpty()) {
            signed(declared, new StandingSignature.Declared(names, new Type.FnOf(takes, answers)));
        } else if (answers instanceof Type.FnOf function) {
            signed(declared, new StandingSignature.Declared(
                    function.params().stream().map(_ -> fn.name()).toList(), function));
        } else {
            values.settled(CompleteSignature.ofSettledValue(declared.denotes(), answers));
        }
    }

    private void signed(ReachName.Declaration declared, StandingSignature signature) {
        signatures.put(declared.rendered(), signature);
        standingCalls = null;
    }

    /** {@code env} with what each call left standing is typed against. */
    private Scope reaching(Scope env) {
        if (standingCalls == null) {
            standingCalls = Map.copyOf(signatures);
        }
        return env.reaching(standingCalls);
    }

    /** What the body of {@code fn} answers in {@code env}, or null where that is not its own to say
     *  and a copy of the body is read at each reference. */
    private Type answered(ReachName.Declaration declared, Hir.FnDef fn, Scope env) {
        OneTypeForABinding functions = functions();
        Hir.Expr read = null;
        Type answers = null;
        try {
            List<ReachName.Declaration> names = reached(fn.writtenBody());
            names.forEach(this::sign);
            if (names.stream().anyMatch(typedWhereRead::contains)) {
                // Read here, it would be read over that copy once more for each path to it.
                typedWhereRead.add(declared);
                return null;
            }
            read = standing(fn, Map.of());
            if (read != null) {
                answers = Elaborator.elaborateOver(functions, read, reaching(env),
                        context(Map.of()), null).type();
            }
        } catch (CompileException | Unanswerable _) {
            if (read != null && mayBeSaidWhereRead(read, functions)) {
                typedWhereRead.add(declared);
                return null;
            }
        }
        if (answers == null) {
            if (fn.params().isEmpty() || !writesAFunction(fn.writtenBody())) {
                ofNoType.add(declared);
            }
            return null;
        }
        if (functions.ofNoKnownType(false) != null) {
            typedWhereRead.add(declared);
            return null;
        }
        // A value holding a function is of the type its own body says, whatever applies it. What a
        // helper answers with one is typed where it is called.
        return (answers instanceof Type.FnOf && !fn.params().isEmpty()) ? null : answers;
    }
}
