package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.core.CompleteSignature;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.types.BindingId;
import souther.compiler.types.ReachName;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Writes on each binding of a function the type its uses give it, where the author wrote none
 * (spec §a-function-binding-has-one-type).
 *
 * <p>Read off the body as it is written, each call standing on what its declaration says it takes
 * and answers. A function handed over is handed to a function type there, and what the callee does
 * with it is no use the caller wrote. In an expansion that place is gone: what is left is the
 * function applied to whatever the callee's body gives it. So this comes before any expansion, and
 * every representation expanded from the body holds the one type.
 */
public final class FunctionTypes {

    private final Symbols symbols;
    private final DeclarationAccess declarations;
    private final Map<ValueName.Behavior, ReqSig> reqSigs;
    private final HelperTable table;
    private final HelperInliner standing;
    private final Preserved.Settling values = new Preserved.Settling();
    private final Map<String, StandingSignature> signatures = new HashMap<>();
    private final Set<ReachName.Declaration> asked = new HashSet<>();
    /** The values whose own body is of no type, and the helpers whose is of none wherever they are
     *  called. */
    private final Set<ReachName.Declaration> ofNoType = new HashSet<>();
    private final Map<String, AtTwoTypes> refused = new LinkedHashMap<>();

    /**
     * A module with the type of each function a binding holds written on the binding.
     *
     * @param refused by the name of each definition binding a function that has no one type over its
     *                uses, what it is refused for
     */
    public record Written(Hir.Module module, Map<String, AtTwoTypes> refused) {
        public Written {
            refused = Collections.unmodifiableMap(new LinkedHashMap<>(refused));
        }
    }

    /** The use at {@code at} that gives a function a type its other uses do not. */
    public record AtTwoTypes(SourcePos at, HelperMessage.TheFunctionIsAppliedAtTwoTypes said) {

        public CompileException refusal() {
            return CompileException.of(Diagnostic.at(at).say(said).build());
        }
    }

    private FunctionTypes(HelperTable table, Symbols symbols, DeclarationAccess declarations,
                          Map<ValueName.Behavior, ReqSig> reqSigs) {
        this.symbols = symbols;
        this.declarations = declarations;
        this.reqSigs = reqSigs;
        this.table = table;
        this.standing = HelperInliner.over(table, HelperGraph.of(table),
                        ValueAtAReference.SHARED_PER_REGION)
                .leavingStanding(reaches -> signatures.containsKey(reaches.rendered()));
    }

    /**
     * {@code module} with the type of each function a binding holds written on the binding.
     *
     * @param imports what the modules it imports publish to it, asked for only where a body binds a
     *                function
     */
    static Written written(Hir.Module module, Symbols symbols, DeclarationAccess declarations,
                           Map<ValueName.Behavior, ReqSig> reqSigs,
                           Supplier<ClosedImports> imports) {
        Map<String, Hir.SpecBehavior> behaviors = new HashMap<>();
        for (Hir.BehaviorDef each : module.behaviors()) {
            if (each instanceof Hir.SpecBehavior spec) {
                behaviors.put(spec.name(), spec);
            }
        }
        return written(module, module.fns(), behaviors, symbols, declarations, reqSigs, imports);
    }

    /** The same of the definitions a clause may name: a clause calls no behavior, and neither does
     *  what it calls. What one of them is refused for is said where the module's are checked. */
    static Hir.Module writtenOnHelpers(Hir.Module module, Symbols symbols,
                                       DeclarationAccess declarations,
                                       Supplier<ClosedImports> imports) {
        return written(module, HelperInliner.helpersOf(module).values(), Map.of(), symbols,
                declarations, Map.of(), imports).module();
    }

    private static Written written(Hir.Module module, Collection<Hir.FnDef> among,
                                      Map<String, Hir.SpecBehavior> behaviors, Symbols symbols,
                                      DeclarationAccess declarations,
                                      Map<ValueName.Behavior, ReqSig> reqSigs,
                                      Supplier<ClosedImports> imports) {
        Set<String> binding = among.stream()
                .filter(fn -> fn.body() != null && bindsAFunction(fn.writtenBody()))
                .map(Hir.FnDef::name).collect(Collectors.toSet());
        if (binding.isEmpty()) {
            return new Written(module, Map.of());
        }
        FunctionTypes types = new FunctionTypes(HelperTable.of(module, imports.get(),
                InliningPolicy.DISCHARGE, symbols.library()), symbols, declarations, reqSigs);
        return new Written(module.withFns(module.fns().stream().map(fn -> binding.contains(fn.name())
                ? types.written(fn, behaviors.get(fn.name())) : fn).toList()), types.refused);
    }

    private Hir.FnDef written(Hir.FnDef fn, Hir.SpecBehavior spec) {
        Scope env = Scope.OF_WHAT_IS_EXPANDED;
        Type answers;
        Map<BindingId, ValueName.Behavior> injected = Map.of();
        if (spec == null) {
            for (Hir.FnParam p : fn.params()) {
                if (p.type() == null) {
                    return fn;
                }
                env = env.with(p.binder(), TypeOps.resolveParamType(p.type()));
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
        typed(fn, env, answers, injected, functions);
        if (functions.ofNoOneType() != null) {
            refused.put(fn.name(), functions.ofNoOneType());
            return fn;
        }
        Map<BindingId, Type.FnOf> found = functions.types();
        return found.isEmpty() ? fn
                : fn.withBody(new Hir.FnBody.Written(writtenOn(fn.writtenBody(), found)));
    }

    private OneTypeForABinding functions() {
        return new OneTypeForABinding(declarations.kinds(), declarations.sums());
    }

    private static boolean bindsAFunction(Hir.Expr e) {
        if (e instanceof Hir.LetIn li && !li.annotated() && mayBeAFunction(li.value())) {
            return true;
        }
        boolean[] found = {false};
        Hir.forEachChild(e, child -> found[0] = found[0] || bindsAFunction(child));
        return found[0];
    }

    /** Whether {@code e} is of a form that answers a function. Another name of a local binding is
     *  left out: what is asked of it is asked where that one is bound. */
    private static boolean mayBeAFunction(Hir.Expr e) {
        return e instanceof Hir.Block || e instanceof Hir.If || e instanceof Hir.Match
                || e instanceof Hir.IfConstructed || e instanceof Hir.LetIn
                || (e instanceof Hir.Var.Denoting named
                        && !(named.denotes() instanceof ValueName.Local));
    }

    private static Hir.Expr writtenOn(Hir.Expr e, Map<BindingId, Type.FnOf> types) {
        Hir.Expr within = Hir.mapChildren(e, child -> writtenOn(child, types), name -> name);
        return within instanceof Hir.LetIn li && !li.annotated()
                && types.get(li.binder().id()) instanceof Type.FnOf type
                ? new Hir.LetIn(li.binder(), li.value(), Hir.RetType.of(type, li.pos()), true,
                        li.opens(), li.body(), li.pos(), li.region())
                : within;
    }

    /** What the body of {@code fn} is, read as it is written over the {@code functions} it binds, and
     *  null where it is refused. What for is said by the check of what it is expanded to, save for a
     *  function of no one type, which an expansion does not show. */
    private Core typed(Hir.FnDef fn, Scope env, Type answers,
                       Map<BindingId, ValueName.Behavior> injected,
                       OneTypeForABinding functions) {
        List<ReachName.Declaration> names = reached(fn.writtenBody());
        names.forEach(this::sign);
        if (names.stream().anyMatch(ofNoType::contains)) {
            // The module is refused for what that declares. Reading this over a copy of its body would
            // refuse it again, once for each path to it.
            return null;
        }
        CheckContext ctx = new CheckContext(symbols, declarations, ReachedValueLocations.NOT_HELD,
                null, reqSigs).withDependencies(injected)
                .preserving(Preserved.byTheLanguagesOwnOperations()
                        .withValuesBuiltAsTemplates(values.snapshot()));
        try {
            Hir.Expr body = Lower.desugarExpr(standing.readingSettledValues(
                            Preserved.valuesAlreadySettled(values), _ -> null)
                    .inline(fn.writtenBody(), standing.bodyOf(fn.name())));
            return Elaborator.elaborateWhole(body, env.reaching(signatures), ctx, answers,
                    functions);
        } catch (CompileException | Unanswerable _) {
            return null;
        }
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
        Type answers = fn.declaredReturn() == null ? null
                : TypeOps.successType(fn.declaredReturn());
        if (answers == null) {
            Core body = typed(fn, env, null, Map.of(), functions());
            // A value holding a function is of the type its own body says, whatever applies it. What
            // a helper answers with one is typed where it is called.
            if (body == null && (fn.params().isEmpty() || !writesAFunction(fn.writtenBody()))) {
                ofNoType.add(declared);
            }
            if (body == null || (body.type() instanceof Type.FnOf && !fn.params().isEmpty())) {
                return;
            }
            answers = body.type();
        }
        if (!fn.params().isEmpty()) {
            signatures.put(declared.rendered(),
                    new StandingSignature(names, new Type.FnOf(takes, answers)));
        } else if (answers instanceof Type.FnOf function) {
            signatures.put(declared.rendered(), new StandingSignature(
                    function.params().stream().map(_ -> fn.name()).toList(), function));
        } else {
            values.settled(CompleteSignature.ofSettledValue(declared.denotes(), answers));
        }
    }
}
