package souther.compiler.check;

import souther.compiler.stdlib.Stdlib;
import souther.compiler.types.BinOp;
import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Settles the type of every helper parameter the author left unwritten, reading it off the helper's
 * own body (spec §fn-declaration, issue #176) and writing it back onto the parameter (issue #178).
 *
 * <p>Writing it back is what makes the type reach the helper's expansion. A helper call is rewritten
 * to {@code let $k_p = arg in <body>} carrying the parameter's type onto the binding, so a value the
 * helper knows to be a sum is not narrowed to the case the caller passed when the body is re-checked
 * inline. That happens in {@link Lower}, before the type checker runs, so a type the checker settles
 * would arrive too late — the type is settled here instead, on the tree, and the inliner reads it
 * like any written one. The type is written as a reference with no surface text (see
 * {@link Hir.TypeRef#of}): what a parameter denotes is decided, and no source stands for it.
 *
 * <p>Settling is best-effort and reports nothing. A parameter its body does not determine is left as
 * it was, for {@link HelperTyping} to report where it reports today — so a helper that cannot be
 * typed still names the use that left it open, and one broken helper still does not hide the errors
 * in the rest of the module.
 */
final class HelperParams {

    private HelperParams() {}

    /**
     * {@code module} with each settleable helper parameter carrying the type its body gives it. One
     * helper's settled type can settle the next one's — {@code describe}'s parameter is determined
     * only by passing it to {@code hold}, whose own parameter the body settles — so the rounds run
     * until nothing new is settled.
     *
     * <p>{@code published} is what the modules it imports publish to it. A body calls an imported
     * helper as it does one beside it, and either says what it takes. Asked for only where a
     * parameter is unwritten and a body names what another module declares.
     */
    static Hir.Module settle(Hir.Module module, Symbols symbols, DeclarationAccess declarations,
                             Map<ValueName.Behavior, ReqSig> reqSigs,
                             PublishedImports published) {
        if (!hasOpenParam(module)) {
            return module;   // nothing to settle: don't build the inliner (it scans the whole prelude)
        }
        ClosedImports imported = module.fns().stream().anyMatch(fn -> fn.body() != null
                && FunctionTypes.namesAnImport(fn.writtenBody()))
                ? published.closedUnder(InliningPolicy.FULL) : ClosedImports.none(InliningPolicy.FULL);
        Hir.Module current = module;
        while (true) {
            Hir.Module next = settleOnce(current, symbols, declarations, reqSigs, imported);
            if (next == current) {
                return current;
            }
            current = next;
        }
    }

    /** One round: returns {@code m} itself when no parameter was settled. */
    private static Hir.Module settleOnce(Hir.Module m, Symbols symbols,
                                         DeclarationAccess declarations,
                                         Map<ValueName.Behavior, ReqSig> reqSigs,
                                         ClosedImports imported) {
        if (!hasOpenParam(m)) {
            return m;
        }
        // What settles a parameter is the type of the body it is used in, which is read off a tree
        // that shares each value it names as the tree a body is checked as does.
        HelperInliner inliner = HelperInliner.forModule(m, imported, symbols.library(),
                ValueAtAReference.SHARED_PER_REGION);
        // The addresses this module holds its own recursions at, which is what the loop below has:
        // it walks the definitions and asks whether each is one of them.
        Set<String> recursive = new LinkedHashSet<>();
        inliner.recursiveHelpers().forEach(
                reference -> recursive.add(reference.rendered()));
        // Every recursion in reach, not only what this module declares: settling reads a body with its
        // calls expanded, and a call the expansion left standing has to be typeable there whether or
        // not this module has taken the callee on. One that does not declare its types gives up the
        // helpers that call it and no other.
        Scope outermost = Scope.OF_WHAT_IS_EXPANDED
                .reaching(HelperTyping.recursiveCallSigsInReach(inliner));
        Map<String, Hir.FnDef> settled = new LinkedHashMap<>();
        for (HelperEntry entry : inliner.held().values()) {
            Hir.FnDef h = entry.definition();
            if (recursive.contains(h.name())) {
                continue;   // a recursive helper is not inlined and declares its parameters (spec §fn-declaration)
            }
            Hir.FnDef s = settle(h, inliner, symbols, declarations, reqSigs, outermost);
            if (s != null) {
                settled.put(h.name(), s);
            }
        }
        if (settled.isEmpty()) {
            return m;
        }
        // Both, and each back where it was. A helper the module took on to emit has parameters to
        // settle like any other, and one written back into the wrong component would be a
        // declaration this module never wrote.
        return m.withFns(written(m.fns(), settled)).withTakenOn(written(m.takenOn(), settled));
    }

    /** {@code fns} with each one that {@code settled} answered for replaced by what it settled to. */
    private static List<Hir.FnDef> written(List<Hir.FnDef> fns, Map<String, Hir.FnDef> settled) {
        List<Hir.FnDef> out = new ArrayList<>();
        for (Hir.FnDef fn : fns) {
            out.add(settled.getOrDefault(fn.name(), fn));
        }
        return out;
    }

    /**
     * Whether {@code m} has a helper parameter with no type written on it — the only thing there is
     * to settle. A behavior's implementation is not a helper: its parameters are typed from the
     * behavior and carry no type of their own, so counting them would answer yes for every module
     * that implements a behavior and this would never skip anything.
     */
    private static boolean hasOpenParam(Hir.Module m) {
        Set<String> behaviors = new HashSet<>();
        for (Hir.BehaviorDef b : m.behaviors()) {
            behaviors.add(b.name());
        }
        for (List<Hir.FnDef> fns : List.of(m.fns(), m.takenOn())) {
            for (Hir.FnDef fn : fns) {
                if (behaviors.contains(fn.name())) {
                    continue;
                }
                for (Hir.FnParam p : fn.params()) {
                    if (p.type() == null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The type {@code body} gives {@code param}, or null where it gives none — the same reading that
     * settles a helper's own parameter, for a lambda whose parameter type the signature it was given
     * to left open and no application will settle. Reports nothing: it is asked where a type is
     * wanted, not where one is required.
     */
    static Type readFromBody(Hir.Binder param, Hir.Expr body, Scope env, CheckContext ctx,
                             Type answers) {
        try {
            return readingApart(ctx).typeOf(param, body, env, answers);
        } catch (CompileException | Unanswerable _) {
            // The two ways a body has no type to give: it does not type, and it depends on a name
            // that denotes nothing. Anything else thrown here is this compiler being wrong about
            // itself, and reading it as "no answer" would leave a signature unchecked over it.
            return null;
        }
    }

    /** What {@code e} answers one of, each in the scope it is read in, as a reading of parameters
     *  has it. */
    static List<Reading> answeredIn(Hir.Expr e, Scope env, CheckContext ctx) {
        return readingApart(ctx).answeredIn(e, env);
    }

    /** One reading that says nothing to the check {@code ctx} is of. */
    private static BodyTyping readingApart(CheckContext ctx) {
        return new BodyTyping(new CheckContext(ctx.symbols(), ctx.declarations(),
                ctx.reachedLocations(), null, ctx.reqs()));
    }

    /** An expression and the scope it is read in, which holds what is bound over it. */
    record Reading(Hir.Expr expr, Scope scope) {}

    /** {@code h} with its determinable parameters typed, read in {@code outermost}, or null when none
     *  of them is. */
    private static Hir.FnDef settle(Hir.FnDef h, HelperInliner inliner, Symbols symbols,
                                    DeclarationAccess declarations,
                                    Map<ValueName.Behavior, ReqSig> reqSigs,
                                    Scope outermost) {
        List<Integer> open = new ArrayList<>();
        Scope env = outermost;
        Hir.Expr body;
        try {
            for (int i = 0; i < h.params().size(); i++) {
                Hir.FnParam p = h.params().get(i);
                if (p.type() == null) {
                    open.add(i);
                } else {
                    env = env.with(p.binder(), TypeOps.resolveParamType(p.type()));
                }
            }
            if (open.isEmpty()) {
                return null;
            }
            body = inliner.inline(h.writtenBody(), inliner.bodyOf(h.name()));
        } catch (CompileException _) {
            return null;   // a written type or a call that does not resolve; the check reports it
        }
        // Settling reports nothing, so neither what typing the body would say nor what left a
        // parameter open is pointed anywhere.
        Map<Integer, Type> found = determine(h, open, env, body,
                new CheckContext(symbols, declarations, ReachedValueLocations.NOT_HELD, null,
                        reqSigs), new HashMap<>());
        if (found.isEmpty()) {
            return null;
        }
        Map<Type.Open, Type> owned = new HashMap<>();
        for (Hir.FnParam p : h.params()) {
            if (p.type() != null) {
                eachOpen(TypeOps.resolveParamType(p.type()), v -> {
                    owned.put(v, v);
                    return v;
                });
            }
        }
        List<Hir.FnParam> params = new ArrayList<>();
        for (int i = 0; i < h.params().size(); i++) {
            Hir.FnParam p = h.params().get(i);
            Type t = found.get(i);
            params.add(t == null ? p
                    : new Hir.FnParam(p.binder(),
                            Hir.RetType.of(generalize(t, owned, i), p.pos()),
                            Hir.ParameterTypeFrom.INFERRED));
        }
        return new Hir.FnDef(h.written(), h.declaredIn(), params, h.declaredReturn(), h.body(),
                h.modifiers(), h.role(), h.pos());
    }

    /**
     * {@code t} as this helper's own signature says it, with every variable an expansion inside the
     * body left open written as a variable of the helper.
     *
     * <p>Reading the body is what settles a parameter, and what the body settles it to may be open:
     * {@code let has (xs, y) = List.contains(y, xs)} learns that {@code xs} holds whatever {@code y} is
     * and no more. That is an answer — it says the two are one thing — but it is the helper's answer
     * now, not the expansion's. A variable of one application decides once, when that application is
     * typed; a variable of a declaration decides at each call of it, which is what {@code has} needs.
     *
     * <p>{@code owned} is one map for the whole helper, so a variable two parameters share stays one
     * variable and {@code has([ 1 ], "x")} is still refused. It holds the variables the helper has
     * already, each as itself. Any other is named for {@code param}, the first parameter found to
     * hold it, and for nothing a reading of the body made: the body is read again with this written
     * on the parameter, and a name that reading makes must not be one of these.
     */
    private static Type generalize(Type t, Map<Type.Open, Type> owned, int param) {
        return eachOpen(t, v -> {
            Type own = owned.get(v);
            if (own == null) {
                own = Type.inferredVar("of parameter " + param + "." + owned.size());
                owned.put(v, own);
            }
            return own;
        });
    }

    /** {@code t} with every variable in it as {@code at} answers for it. */
    private static Type eachOpen(Type t, Function<Type.Open, Type> at) {
        return t instanceof Type.Open v ? at.apply(v)
                : Type.mapChildren(t, child -> eachOpen(child, at));
    }

    /**
     * The type {@code body} gives each of {@code open}, by index. A parameter a later round settles
     * can settle an earlier one — {@code f(x, y)} where {@code y}'s type follows from {@code x}'s —
     * so the rounds run to a fixpoint, and the order the parameters are declared in is no part of
     * it. {@code leftOpen} collects, for each parameter still open, what left it so. {@code ctx} is
     * what the body is checked in, so that what is refused reading it here is refused there.
     *
     * <p>What a body gets wrong is not decided here. A type the rest of the body disagrees with is
     * reported by the standalone check that follows, at the position of the disagreement, and a
     * mistake that keeps a parameter from being settled is handed back with that parameter, so it
     * is reported as the mistake it is rather than as a parameter nothing determined.
     */
    static Map<Integer, Type> determine(Hir.FnDef h, List<Integer> open, Scope env,
                                        Hir.Expr body, CheckContext ctx,
                                        Map<Integer, LeftOpen> leftOpen) {
        BodyTyping typing = new BodyTyping(ctx);
        Type answers = declaredReturn(h);
        Map<Integer, Type> found = new LinkedHashMap<>();
        List<Integer> value = new ArrayList<>();
        for (int idx : open) {
            // a function-typed parameter is annotated, not settled (spec §fn-declaration); reading a value type
            // off one would hide the report that says so.
            if (!isApplied(body, h.params().get(idx).binder())) {
                value.add(idx);
            }
        }
        // Where the body asks two things that do not go together, which of them is kept follows the
        // order the body reads the parameters in, and not the one they are declared in.
        List<BindingId> read = List.copyOf(typing.bindings.readFromOutside(body));
        value.sort(Comparator.comparingInt(
                idx -> read.indexOf(h.params().get(idx).binder().id())));
        // Every one of them is open to the first reading, whichever is read first.
        typing.leavingOut(value.stream().map(idx -> h.params().get(idx).binder().id()).toList());
        Map<Integer, OpenUse> openUses = new HashMap<>();
        Map<BindingId, Unread> why = new HashMap<>();
        // Every parameter still asked about is read against the same thing, what the rounds before
        // found. Weaker evidence is taken only where no stronger says anything more of any of them:
        // a type stated whole by what takes the parameter, then one stated by what it stands beside,
        // then one that leaves what the parameter holds open. One found by what takes it is not asked
        // about again. One left open is, for what the others turn out to be may state it whole. One
        // stated by what it stands beside is once no more of the others are found, for they may state
        // a value beside it that is more: what it is only widens so, and the rounds end.
        Set<Integer> asked = new LinkedHashSet<>(value);
        List<Integer> reading = value;
        while (!reading.isEmpty()) {
            boolean ofStated = states(found.get(reading.getFirst()));
            Map<Integer, Type> stated = new LinkedHashMap<>();
            Map<Integer, Type> leftOpenInside = new LinkedHashMap<>();
            for (Evidence evidence : Evidence.values()) {
                List<Integer> withheld = new ArrayList<>();
                for (int idx : reading) {
                    Hir.Binder param = h.params().get(idx).binder();
                    Scope beside = besideOf(h, idx, env, found);
                    Type before = found.get(idx);
                    // One stated is no reading of the parameter to go by, or it would bear itself out.
                    Type t = typing.typeOf(param, body, beside, answers,
                            states(before) ? null : before, othersOf(h, idx, beside), evidence);
                    if (states(t)) {
                        boolean taken = evidence == Evidence.WHAT_TAKES_IT;
                        if (taken) {
                            asked.remove(idx);
                        }
                        if (!states(before)
                                || (taken ? !t.equals(before) : typing.widens(before, t))) {
                            stated.put(idx, t);
                        }
                        continue;
                    }
                    if (typing.withheld()) {
                        withheld.add(idx);
                    }
                    if (t != null) {
                        // What a call left open is a variable of the body to every reader after it.
                        leftOpenInside.put(idx, eachOpen(t, v -> v instanceof Type.MetaVar
                                ? Type.inferredVar(v.toString()) : v));
                    } else if (!found.containsKey(idx)) {
                        openUses.put(idx, typing.openUse());
                        why.put(param.id(), typing.why());
                    }
                }
                if (!stated.isEmpty()) {
                    break;
                }
                reading = withheld;
            }
            leftOpenInside.keySet().removeAll(found.keySet());
            Map<Integer, Type> learned = stated.isEmpty() ? leftOpenInside : stated;
            learned.keySet().forEach(idx -> why.remove(h.params().get(idx).binder().id()));
            found.putAll(learned);
            Map<Boolean, List<Integer>> next = asked.stream()
                    .collect(Collectors.partitioningBy(idx -> states(found.get(idx))));
            boolean more = !learned.isEmpty();
            reading = (more && !next.get(false).isEmpty()) ? next.get(false)
                    : (value.size() > 1 && (more || !ofStated)) ? next.get(true) : List.of();
        }
        for (int idx : value) {
            BindingId param = h.params().get(idx).binder().id();
            if (!found.containsKey(idx)) {
                leftOpen.put(idx, new LeftOpen(openUses.get(idx), refused(param, why)));
            }
        }
        // What the readings settled about a variable may be settled while a later parameter is read,
        // so what each of them is, is asked for once every parameter is in. `bothContain (xs, ys, y)`
        // learns that the two calls' elements are one thing only while `y` is being read, and `xs`
        // was answered before that.
        Map<Integer, Type> settled = new LinkedHashMap<>();
        for (Map.Entry<Integer, Type> e : found.entrySet()) {
            settled.put(e.getKey(), typing.asSettled(e.getValue()));
        }
        return settled;
    }

    /** Whether {@code t} says all of what a value is. */
    private static boolean states(Type t) {
        return t != null && !Type.mentions(t, x -> x instanceof Type.Open);
    }

    /** {@code env} with what is {@code found} of every parameter of {@code h} but {@code idx}. */
    private static Scope besideOf(Hir.FnDef h, int idx, Scope env, Map<Integer, Type> found) {
        Scope beside = env;
        for (Map.Entry<Integer, Type> each : found.entrySet()) {
            if (each.getKey() != idx) {
                beside = beside.with(h.params().get(each.getKey()).binder(), each.getValue());
            }
        }
        return beside;
    }

    /**
     * What every parameter of {@code h} other than {@code idx} is known to be — written beside it or
     * settled in an earlier round. A variable standing in one of these is one the body has tied to a
     * value this walk is not working out, which is what makes it evidence rather than the question.
     */
    private static List<Type> othersOf(Hir.FnDef h, int idx, Scope env) {
        List<Type> others = new ArrayList<>();
        for (int i = 0; i < h.params().size(); i++) {
            if (i == idx) {
                continue;
            }
            Type t = env.typeOf(h.params().get(i).binder().id());
            if (t != null) {
                others.add(t);
            }
        }
        return others;
    }

    /**
     * A use of a parameter that named no type, and how the body reached it. Reading a field off it
     * is one of the two ways a body can leave a parameter with nothing at all, and it is the one the
     * language decided elsewhere rather than one this rule could widen: reaching a type from a field
     * is a structural question a nominal model does not ask. The report says which it was.
     */
    record OpenUse(Hir.Var use, boolean readAField) {}

    /**
     * What a parameter was left open by. {@code use} is null where the body was read past none, and
     * {@code refused} is null where the body was read and says nothing of the parameter. Otherwise
     * it is the mistake standing where the body would have said it, in this parameter's own reading
     * or in that of one it takes its type from: what is wrong is that, and not that nothing was
     * written on the parameter.
     */
    record LeftOpen(OpenUse use, Refusal refused) {}

    /** The mistake that keeps {@code at} open, met reading it or a parameter it waits for. */
    private static Refusal refused(BindingId at, Map<BindingId, Unread> why) {
        Set<BindingId> asked = new LinkedHashSet<>(List.of(at));
        Deque<BindingId> toAsk = new ArrayDeque<>(asked);
        while (!toAsk.isEmpty()) {
            Unread left = why.get(toAsk.remove());
            if (left == null) {
                continue;   // settled, or a binding the walk read in place of the parameter
            }
            if (left.refused() != null) {
                return left.refused();
            }
            for (BindingId next : left.waitsFor()) {
                if (asked.add(next)) {
                    toAsk.add(next);
                }
            }
        }
        return null;
    }

    /**
     * Whether {@code param} is applied in {@code e} — the shape only a function parameter has.
     */
    static boolean isApplied(Hir.Expr e, Hir.Binder param) {
        BindingId id = param.id();
        return exists(e, x -> x instanceof Hir.Apply call && refersTo(call.function(), id));
    }

    /** Whether {@code e} holds a use of {@code param} anywhere inside it. */
    static boolean mentions(Hir.Expr e, Hir.Binder param) {
        return exists(e, x -> refersTo(x, param.id()));
    }

    /**
     * Whether {@code e} is a use of the binding {@code id} — the binding it is, not the name it was
     * written with (ADR-0067). A binder that rebinds the name introduces another binding, so a
     * same-named lambda parameter, {@code let} or arm binding answers no without a walk that has to
     * know which node kinds bind: what the name resolved to already says it.
     */
    private static boolean refersTo(Hir.Expr e, BindingId id) {
        return e instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local && local.id().equals(id);
    }

    /** Whether anything inside {@code e}, or {@code e} itself, satisfies {@code leaf}. */
    private static boolean exists(Hir.Expr e, Predicate<Hir.Expr> leaf) {
        if (leaf.test(e)) {
            return true;
        }
        boolean[] found = {false};
        TypeChecker.forEachChild(e, c -> {
            if (!found[0]) {
                found[0] = exists(c, leaf);
            }
        });
        return found[0];
    }

    /** The return type {@code h} declares, or null where it declares none or names something unknown. */
    private static Type declaredReturn(Hir.FnDef h) {
        if (h.declaredReturn() == null) {
            return null;
        }
        try {
            return TypeOps.successType(h.declaredReturn());
        } catch (CompileException _) {
            return null;   // a return type that does not resolve; the check reports it
        }
    }

    /**
     * One parameter's type read out of the helper's body. The whole body is read, so a position after
     * a use that named no type still determines it; the order the body is written decides only which
     * of several determining positions wins.
     *
     * <p>It answers with a type or with nothing; it never reports a type error. A type the rest of the
     * body disagrees with is reported by the standalone check that follows, at the position of the
     * disagreement, so type errors keep coming from one place ({@link Elaborator}). Where nothing
     * names a type, {@link #openUse()} is a use that named none, for the report to point at.
     */
    private static final class BodyTyping {
        private final Symbols symbols;
        /** What a value of each sum this body names can be. */
        private final SumCases sums;
        /** Which form each of those declarations was written in. */
        private final DeclarationKinds kinds;
        private final CheckContext ctx;
        private final Map<ValueName.Behavior, ReqSig> reqSigs;
        /** What each call in this body has decided for the variables its callee left open. One
         * decision per call, read by every parameter that reaches it — and by the walk one step
         * inside a closure, which reads calls of the same body. */
        private final Freshening freshening;
        /** What the places read so far state outright. */
        private TypesSaid pinned = TypesSaid.NOTHING;
        /** What the reading of the body now being made goes by. */
        private Evidence heard = Evidence.WHAT_TAKES_IT;
        /** Whether something was left unsaid that the values say. Where nothing was, hearing them
         *  says nothing more. */
        private boolean withheld;
        /** What the uses of each {@code let} this reading passes take it as. One reads those after it
         *  that use it, so each is worked out once and not once for every way it is come to. */
        private Map<BindingId, UsesOf> letsRead = new HashMap<>();
        /** What each expression of the body reads, one for the body as {@link #freshening} is. */
        private final Bindings bindings;
        /** Whether what is read for may be a function. A parameter that is one is written so. */
        private boolean mayBeAFunction;
        /** Whether the position now being read is a field read off its child. */
        private boolean readingAField;
        /** What every other parameter of this helper is known to be, for {@link #saysWhatAnotherHolds}. */
        private List<Type> otherParameters = List.of();
        /** Every reading of a parameter that leaves what it holds open, and what they settle. One
         * for the body: the shape is one parameter's, and what it settles about a variable is every
         * parameter's, because they are read in one body. */
        private final Readings readings = new Readings();
        private OpenUse openUse;
        private Unread why = Unread.NOTHING;
        /** What kept the arguments of the call being read from saying what a function handed over
         *  beside them takes. */
        private Unread besides = Unread.NOTHING;
        /** Each binding the walk met whose type it could not state whole, with what kept it from
         *  doing so. One for the body, as {@link #freshening} is: a binding is one binding however
         *  many readings pass it, and each writes what it found. */
        private final Map<BindingId, Unread> leftOut;
        /** What each binding met of no written type holds. */
        private final Map<BindingId, Reading> bound;

        BodyTyping(CheckContext ctx) {
            this(ctx, new Freshening(), new HashMap<>(), new HashMap<>(), new Bindings());
        }

        /** The walk one step inside a closure reads the calls of the same body, so what those calls
         * decided is the same decision. Deciding again would name two applications alike — the count
         * a name carries starts over with the reader — and unifying them would say the two hold one
         * thing. */
        BodyTyping(CheckContext ctx, Freshening freshening, Map<BindingId, Unread> leftOut,
                   Map<BindingId, Reading> bound, Bindings bindings) {
            this.bindings = bindings;
            this.freshening = freshening;
            this.leftOut = leftOut;
            this.bound = bound;
            this.symbols = ctx.symbols();
            this.sums = ctx.declarations().sums();
            this.kinds = ctx.declarations().kinds();
            this.ctx = ctx;
            this.reqSigs = ctx.reqs();
        }

        /**
         * The type {@code body} gives {@code target}, or null when it gives none. {@code answers} is
         * what the body as a whole is asked for — the helper's declared return type, where it wrote
         * one — so a body that answers the parameter itself takes the type written beside it.
         *
         * <p>A type stated outright wins over one that leaves what the value holds open, wherever
         * either was found: the walk keeps going past an open answer, and takes it only where nothing
         * states the whole type. Two open answers that do not agree leave the parameter as open as it
         * was — the body asked for two different things and neither is what it is.
         */
        Type typeOf(Hir.Binder target, Hir.Expr body, Scope env, Type answers) {
            Type t = typeOf(target, body, env, answers, null, List.of(), Evidence.WHAT_TAKES_IT);
            return (states(t) || !withheld) ? t : typeOf(target, body, env, answers, t, List.of(),
                    Evidence.WHAT_STANDS_BESIDE_IT_TOO);
        }

        /** The same, going by {@code evidence} alone, with {@code others} what the parameters beside
         *  this one are known to be. {@code soFar} is what an earlier reading gave and left open
         *  inside, or null: it is one more reading of the same value. */
        Type typeOf(Hir.Binder target, Hir.Expr body, Scope env, Type answers, Type soFar,
                    List<Type> others, Evidence evidence) {
            this.otherParameters = others;
            this.heard = evidence;
            this.letsRead = new HashMap<>();
            this.readings.forParameter();
            if (soFar != null) {
                offer(soFar);
            }
            return readFor(target, body, env, answers);
        }

        /** Whether the values the parameter stands beside have more to say than the last
         *  {@link #typeOf} heard. */
        boolean withheld() {
            return withheld;
        }

        /** What one reading of {@code body} by what is {@link #heard} gives {@code target}. */
        private Type readFor(Hir.Binder target, Hir.Expr body, Scope env, Type answers) {
            this.pinned = TypesSaid.NOTHING;
            this.openUse = null;
            this.why = Unread.NOTHING;
            this.besides = Unread.NOTHING;
            this.leftOut.put(target.id(), new Unread(null, Set.of(target.id())));
            // A recursive helper's call is left standing rather than expanded, so the neighbouring
            // expression a parameter takes its type from can be one — `x + count(t)` reads `count(t)`
            // to type `x`. Its signature is in `env`, and every inner scope is derived from that one
            // (spec §fn-declaration). What is bound wins over it, as it does everywhere else.
            this.withheld = false;
            visit(body, env, target.id(), answers);
            return found();
        }

        /** What the readings settle, asked for once the body is read: one that says what a variable
         *  is may arrive after the readings that used it, so nothing before that is the answer. */
        private Type found() {
            return pinned.type() != null ? pinned.type() : readings.answer();
        }

        /**
         * What {@code value}, standing where the parameter has to go with it, says the parameter is.
         * Not an answer while what takes the parameter is still being heard: it says how narrow the
         * parameter may not be, and how wide it is says whatever takes it.
         */
        private Type beside(Supplier<Type> value) {
            if (heard == Evidence.WHAT_TAKES_IT) {
                withheld = true;
                return null;
            }
            return value.get();
        }

        /**
         * One answer that leaves what the value holds open. Where the walk already has one, the two
         * are merged rather than the first winning: they are two readings of one parameter, so what
         * one of them states and the other leaves open is stated. Where they disagree about what the
         * value is, the parameter has no answer here. What settles them is unification, done locally
         * and symmetrically: nothing it settles reaches past this parameter, so a set of readings
         * that does not go through leaves nothing behind.
         */
        private void offer(Type t) {
            readings.add(t);
        }

        /** {@code t} with what the readings of this body have settled written through it. */
        Type asSettled(Type t) {
            return readings.asSettled(t);
        }

        /** {@code open} have no type yet, and what is read with one of them waits for it. */
        void leavingOut(List<BindingId> open) {
            open.forEach(each -> leftOut.put(each, new Unread(null, Set.of(each))));
        }

        /** A position that would have said what the parameter is holds {@code refusal}. */
        private void refusedFor(Refusal refusal) {
            why = why.and(new Unread(refusal, Set.of()));
        }

        /** What kept the positions that would have said what the parameter is from saying it, from
         *  the last {@link #typeOf} that found none. */
        Unread why() {
            return why;
        }

        /** A use of the parameter that named no type, from the last {@link #typeOf} that found none. */
        OpenUse openUse() {
            return openUse;
        }

        /**
         * Reads {@code e} for the type it gives {@code target}. {@code expected} is what this position
         * is asked for, which every arm passes on in its own terms: an operand names it for the
         * operand beside it, an arm for its sibling arms, a call for its arguments. A use of the
         * parameter standing at a position that names a type is what settles it, so the same rule
         * answers a bare use, a use one arm down, and a use inside a construction.
         */
        private void visit(Hir.Expr e, Scope env, BindingId target, Type expected) {
            if (answered() || !mentions(e, target)) {
                return;
            }
            switch (e) {
                case Hir.Var v when refersTo(v, target) -> {
                    pin(expected);
                    if (pinned.type() == null) {
                        // The use to point at is the first one; whether the body only ever read a
                        // field off the parameter is decided by all of them, because that is what
                        // makes reading a field the reason rather than one of the things it did.
                        openUse = openUse == null ? new OpenUse(v, readingAField)
                                : new OpenUse(openUse.use(), openUse.readAField() && readingAField);
                    }
                }
                case Hir.LetIn li -> visitLet(li, env, target, expected);
                case Hir.Expansion ex -> visitExpansion(ex, env, target, expected);
                case Hir.Materialised m -> visit(m.body(), env, target, expected);
                // A value takes no parameter, so a build of one uses none.
                case Hir.ValueBuild _, Hir.ValueInvocation _ -> { }
                case Hir.Binary bin -> {
                    visitOperand(bin.left(), bin.right(), bin.op(), false, env, target);
                    visitOperand(bin.right(), bin.left(), bin.op(), true, env, target);
                }
                case Hir.If iff -> {
                    visit(iff.cond(), env, target, Type.BOOL);
                    visitShared(answeredIn(iff, env), target, expected);
                }
                case Hir.Match m -> visitMatch(m, env, target, expected);
                case Hir.ListLit list -> visitShared(readings(list.elements(), env), target,
                        expected instanceof Type.ListOf l ? l.element() : null);
                // A row's brackets never reach a helper's parameter inference: a helper is written in
                // the module and a row is not one of its call sites. Walked all the same, so that what
                // is inside is not skipped by a reader that only knows one of the two spellings.
                case Hir.RowCollection row -> visitShared(readings(row.elements(), env), target,
                        expected instanceof Type.ListOf l ? l.element() : null);
                case Hir.Apply call -> visitArgs(call, env, target, expected);
                case Hir.NewData nd -> visitInits(nd, env, target);
                // What it builds is written on it, so nothing is asked of that.
                case Hir.IfConstructed ic -> {
                    visit(ic.construct(), env, target, null);
                    visitShared(answeredIn(ic, env), target, expected);
                }
                case Hir.ListComp comp -> {
                    for (Hir.Expr guard : comp.guards()) {
                        visit(guard, env, target, Type.BOOL);
                    }
                    visit(comp.element(), env, target,
                            expected instanceof Type.ListOf list ? list.element() : null);
                }
                case Hir.Tuple tuple -> visitTuple(tuple, env, target, expected);
                case Hir.Block block -> {
                    // A closure is read against what it was handed: its parameters are in force over
                    // its body at the types the position gives them, and its body answers the result.
                    Type.FnOf want = expected instanceof Type.FnOf fn
                            && fn.params().size() == block.params().size() ? fn : null;
                    visit(block.body(), want == null ? env : walking(env, block, want), target,
                            want == null ? null : want.result());
                }
                // The operand of a unary minus is the number the whole expression is, so what the
                // position asks of one it asks of the other.
                case Hir.Neg neg -> visit(neg.operand(), env, target, expected);
                // A field is read off a value, and reading it says nothing about what that value is;
                // an element is taken out of a tuple the same way. Neither asks its child anything.
                // Which of the two a use was reached by is remembered, because reading a field is a
                // question a nominal model does not ask, and the report says so.
                case Hir.FieldAccess fa -> {
                    boolean outer = readingAField;
                    readingAField = true;
                    visit(fa.target(), env, target, null);
                    readingAField = outer;
                }
                case Hir.TupleGet tg -> visit(tg.tuple(), env, target, null);
                // Nothing inside to ask: a literal has no children, and `unreachable` carries a
                // reason rather than an expression.
                case Hir.IntLit _, Hir.DecimalLit _, Hir.StringLit _, Hir.BoolLit _,
                        Hir.Unreachable _, Hir.Var _ -> { }
            }
        }

        /**
         * The elements of a tuple, each asked for what the position gives that element. A tuple type
         * reaches its elements one by one, so a written {@code (String, Int)} says what the second
         * element is without anything else in the body saying it.
         */
        private void visitTuple(Hir.Tuple tuple, Scope env, BindingId target, Type expected) {
            List<Type> want = expected instanceof Type.TupleOf te
                    && te.elements().size() == tuple.elements().size() ? te.elements() : null;
            for (int i = 0; i < tuple.elements().size(); i++) {
                visit(tuple.elements().get(i), env, target, want == null ? null : want.get(i));
            }
        }

        /**
         * One operand of an operator, asked for what the operator asks of it. The two operands are not
         * always one type — scaling a numeric newtype asks the other side for the base it wraps — so
         * what is asked is answered where that rule is stated rather than restated here.
         *
         * <p>Arithmetic and the joining of conditions take their operands at a type. A comparison and
         * a concatenation take a value of a sum beside one of its cases, so there the other operand
         * is a value standing beside this one.
         */
        private void visitOperand(Hir.Expr operand, Hir.Expr beside, BinOp op, boolean onTheRight,
                                  Scope env, BindingId target) {
            if (answered() || !mentions(operand, target)) {
                return;
            }
            Type other = (op.answersANumber() || op.joinsTwoConditions()) ? typed(beside, env)
                    : beside(() -> typed(beside, env));
            visit(operand, env, target,
                    BinaryElaborator.operandBeside(op, other, onTheRight, symbols));
        }

        /**
         * What {@code e} answers one of ({@link Elaborator#answeredBy}), each in the scope it is
         * read in, which holds what {@code e} binds over it: the value an attempt built, what an
         * arm's pattern binds, a {@code let} and the bindings of a call expanded. An arm that no
         * scope is known for ({@link #inArm}) is left out.
         */
        private List<Reading> answeredIn(Hir.Expr e, Scope env) {
            return switch (e) {
                case Hir.IfConstructed ic -> {
                    Scope built = ic.binder() != null && ic.construct() instanceof Hir.NewData nd
                            && nd.typeName() instanceof Hir.Name.Denoting names
                            ? env.with(ic.binder(), Type.ref(names.type())) : env;
                    List<Reading> arms = new ArrayList<>(List.of(new Reading(ic.then(), built)));
                    ic.els().forEach(arm -> arms.add(new Reading(arm.body(), env)));
                    yield Collections.unmodifiableList(arms);
                }
                case Hir.Match m -> {
                    Type scrutinee = read(m.scrutinee(), env).type();
                    yield m.cases().stream().flatMap(c -> inArm(c, scrutinee, env)
                            .map(in -> new Reading(c.body(), in)).stream()).toList();
                }
                case Hir.LetIn li -> List.of(new Reading(li.body(),
                        bound(li, resolved(li.declaredType()), env)));
                case Hir.Expansion ex -> {
                    Scope inner = env;
                    for (Hir.Bound each : ex.bound()) {
                        inner = bound(each, resolved(each.declaredType()), inner);
                    }
                    yield List.of(new Reading(ex.body(), inner));
                }
                default -> readings(Elaborator.answeredBy(e), env);
            };
        }

        /** What stands where an argument is given, and what it is declared as where it comes from, or
         *  null where only reading it says. */
        private record Given(Reading reading, Type declared) {}

        /**
         * The functions {@code e} may be, standing where one is taken, each in the scope it is read
         * in. A choice is each of what it chooses between and a name bound here is what the binding
         * holds, which is gone through at one of its names: {@code named} is those that were. What a
         * call is declared to answer is that function, whatever its body does.
         */
        private Stream<Given> functionsIn(Hir.Expr e, Scope env, Set<BindingId> named) {
            Reading here = new Reading(e, env);
            if (e instanceof Hir.Expansion ex
                    && Elaborator.declaredFunction(ex) instanceof Type.FnOf declared) {
                return Stream.of(new Given(here, declared));
            }
            List<Reading> answered = answeredIn(e, env);
            if (e instanceof Hir.Var.Denoting name && name.denotes() instanceof ValueName.Local local
                    && bound.get(local.id()) instanceof Reading held) {
                if (!named.add(local.id())) {
                    return Stream.empty();
                }
                answered = List.of(held);
            }
            return answered.isEmpty() ? Stream.of(new Given(here, null)) : answered.stream()
                    .flatMap(each -> functionsIn(each.expr(), each.scope(), named));
        }

        /** {@code expressions} read in one scope, in the order they are written. */
        private static List<Reading> readings(List<Hir.Expr> expressions, Scope scope) {
            List<Reading> out = new ArrayList<>();
            for (Hir.Expr e : expressions) {
                out.add(new Reading(e, scope));
            }
            return out;
        }

        /**
         * Reads positions that answer one type — the operands of an operator, the arms of an {@code if}
         * or a {@code match} or an attempted construction, the elements of a collection literal. Each is
         * asked for what the enclosing position states, and otherwise for what one of the others
         * answers: they share a type, so one of them answering is the answer for all of them.
         *
         * <p>What counts as answering is a type the parameter could take, which is the same question
         * asked of the answer itself. A position holding the parameter is not asked — this scope cannot
         * type it, which is the question being worked out — and one that answers no type does not end
         * the search: an empty collection and an {@code unreachable} stand in a position without saying
         * what it holds, and the position after them may say it.
         */
        private void visitShared(List<Reading> readings, BindingId target, Type expected) {
            if (readings.stream().noneMatch(r -> mentions(r.expr(), target))) {
                return;
            }
            // A type stated outright is the answer wherever it comes from, and only where nothing
            // states one does a reading that says what the value is and leaves what it holds open
            // become it. The enclosing position and the arms beside this one are both asked, in that
            // order, so `List.length(if b then xs else [1, 2, 3])` takes the `List<Int>` the other arm
            // states and `List.length(if b then xs else [])` takes the List the position asks for.
            Type answers = firstAnswer(expected, readings, target);
            for (Reading r : readings) {
                visit(r.expr(), r.scope(), target, answers);
            }
        }

        /**
         * What positions answering one type answer, taking a stated answer over one that leaves what
         * the value holds open. Both the enclosing position and the arms beside the parameter are
         * asked; an arm holding the parameter is not, because this scope cannot type it.
         */
        private Type firstAnswer(Type expected, List<Reading> readings, BindingId target) {
            // A function asked for is asked of each arm: what stands beside one is no more of it.
            if (settles(expected) || expected instanceof Type.FnOf) {
                return expected;
            }
            // An arm is asked before the position, because an arm that answers a variable already
            // attached to another parameter says these positions hold one thing, where the position
            // has only just minted one for this parameter and says nothing about the arms.
            Type carried = beside(() -> {
                Type stated = answered(readings, target, this::settles);
                return stated != null ? stated
                        : answered(readings, target, this::determinesOuterType);
            });
            return carried != null ? carried : determinesOuterType(expected) ? expected : null;
        }

        /** What those of {@code readings} that answer a type {@code takes} accepts answer together,
         *  or null where none does. */
        private Type answered(List<Reading> readings, BindingId target, Predicate<Type> takes) {
            TypesSaid said = TypesSaid.NOTHING;
            for (Reading r : readings) {
                if (!mentions(r.expr(), target)) {
                    Type t = typed(r.expr(), r.scope());
                    said = takes.test(t) ? said.with(t, types -> OneTypeForAVariable.come(
                            types, false, kinds, sums)) : said;
                }
            }
            return said.type();
        }

        /** Whether a value of {@code to} may be more than one of {@code from}, which all are. */
        private boolean widens(Type from, Type to) {
            return TypeOps.assignable(from, to, kinds, sums)
                    && !TypeOps.assignable(to, from, kinds, sums);
        }

        /**
         * What the places reading one value have it be together, or null where they do not go
         * together. A use of a function hands it what it takes and is handed what it answers. So
         * what a function takes is what all its uses give it, whatever is being heard (spec
         * §a-function-binding-has-one-type), and what it answers is read as any value is, on its
         * own: two uses that part there still say what it takes.
         */
        private Type asRead(Collection<Type> types) {
            List<Type> each = List.copyOf(types);
            if (!(each.getFirst() instanceof Type.FnOf)) {
                return OneTypeForAVariable.come(each, heard == Evidence.WHAT_TAKES_IT, kinds, sums);
            }
            return OneTypeForAVariable.atEachPosition(each, (held, given) -> {
                if (given) {
                    return OneTypeForAVariable.come(held, false, kinds, sums);
                }
                TypesSaid answered = TypesSaid.NOTHING;
                for (Type one : held) {
                    answered = answered.with(one, this::asRead);
                }
                return answered.type();
            });
        }

        /**
         * A {@code let} demands a type of its value: the one written on it, or the callee's declared
         * parameter type, which the inliner carries onto the binding a helper call becomes. Where it
         * demands none, the constraint passes along the binding: {@code let y = x in y * 2} types
         * {@code x} through {@code y}, which is the shape a call to another body-typed helper inlines
         * to. A value the parameter is only part of is asked for what the uses of the binding take. A
         * binding spelled like the parameter is another binding, and reads as one.
         *
         * <p>What the binding demands is read as it stands. The type on a binding a helper's
         * expansion writes is the callee's signature with what that application decided already
         * written into it, so two bindings of one expansion demand one variable and two expansions
         * demand two.
         */
        private void visitLet(Hir.LetIn li, Scope env, BindingId target, Type expected) {
            Type demanded = resolved(li.declaredType());
            if (isParam(li.value(), target)) {
                pin(demanded);
                visitAsTheParameter(li.binder(), li.body(), env, target, expected);
            }
            visit(li.value(), env, target, demanded != null ? demanded
                    : askedByUses(li.binder(), li.value(), li.body(), env, target, expected));
            if (!answered() && mentions(li.body(), target)) {
                visit(li.body(), bound(li, demanded, env), target, expected);
            }
        }

        /** What is asked of {@code value}, held by a binding that says nothing of it, whether a
         *  {@code let} or an expanded call writes the binding: what its uses in {@code body} take.
         *  Null where the parameter is no part of the value, or is all of it and its uses are the
         *  parameter's. */
        private Type askedByUses(Hir.Binder binding, Hir.Expr value, Hir.Expr body, Scope env,
                                 BindingId target, Type expected) {
            return (isParam(value, target) || !mentions(value, target)) ? null
                    : taken(binding, body, env, expected, letsRead, true);
        }

        /** Reads {@code body} for {@code binding}, which holds the parameter and nothing else: what
         *  its uses take is what the parameter is. It is left out of the scope, or its uses would be
         *  answered by its own type. */
        private void visitAsTheParameter(Hir.Binder binding, Hir.Expr body, Scope env,
                                         BindingId target, Type expected) {
            OpenUse use = openUse;
            leftOut.put(binding.id(), new Unread(null, Set.of(target)));
            visit(body, env, binding.id(), expected);
            openUse = use;   // its uses are the binding's, not the parameter's
        }

        /** What the uses in {@code body} of {@code binding}, bound there, take it as, or null where
         *  they do not say. {@code known} is what was found of the bindings the same walk passes, and
         *  {@code held} whether a value is bound there, which may be a function. */
        private Type taken(Hir.Binder binding, Hir.Expr body, Scope env, Type expected,
                           Map<BindingId, UsesOf> known, boolean held) {
            UsesOf uses = known.get(binding.id());
            if (uses == null) {
                BodyTyping within = new BodyTyping(ctx, freshening, leftOut, bound,
                        bindings);
                within.otherParameters = otherParameters;
                within.heard = heard;
                within.letsRead = known;
                within.mayBeAFunction = held;
                Type take = within.readFor(binding, body, env, expected);
                uses = new UsesOf(take, within.withheld, take == null ? within.why : Unread.NOTHING);
                known.put(binding.id(), uses);
            }
            withheld |= uses.withheld();
            besides = besides.and(uses.why());
            return uses.take();
        }

        /** What the uses of a binding take it as, null where they do not say, with whether values
         *  they stand beside do and what kept them from saying it. */
        private record UsesOf(Type take, boolean withheld, Unread why) {}

        /**
         * An expansion demands of each argument what the callee declared for it. The declarations
         * arrive already instantiated into that one application's variables, so a variable the
         * signature wrote in two places is one variable here and a reading of either settles both —
         * which is what makes {@code let has (xs, y) = List.contains(y, xs)} say that {@code y} is an
         * element of {@code xs}.
         *
         * <p>Where the callee declares all of what it takes and answers, that is the whole of what the
         * call asks, as it is of a call left standing. The body is read for what the callee does not
         * declare, and for what the expansion as a whole is read for. Not for the callee's
         * declared result: this walk asks what a position demands of the parameter, and a result the
         * callee declared demands nothing of it — it is what the callee promises its caller. Reading
         * the body against it settles the parameter by a type the call site never asked for.
         */
        private void visitExpansion(Hir.Expansion ex, Scope env, BindingId target, Type expected) {
            Unread outside = besides;
            besides = Unread.NOTHING;
            List<Argument> arguments = Argument.of(ex);
            List<Type> demands = demanded(new Substitution(ex.application(), env.decisions()),
                    Elaborator.declaredResult(ex), arguments, env, target, expected);
            List<Type> asked = new ArrayList<>(demands);
            for (Hir.Bound b : ex.bound()) {
                if (demands.get(b.argument()) == null && mentions(b.value(), target)) {
                    asked.set(b.argument(), askedByUses(b.binder(), b.value(), ex.body(),
                            inForce(ex, demands, env, b), target, expected));
                }
            }
            visitArguments(arguments.stream().map(Argument::value).toList(), asked, env, target);
            if (!declaresAll(ex)) {
                for (Hir.Bound b : ex.bound()) {
                    if (!answered() && isParam(b.value(), target)) {
                        visitAsTheParameter(b.binder(), ex.body(), inForce(ex, demands, env, b),
                                target, expected);
                    }
                }
                if (!answered() && mentions(ex.body(), target)) {
                    visit(ex.body(), inForce(ex, demands, env, null), target, expected);
                }
            }
            besides = outside;
        }

        /** Each argument of a call, asked for what the call asks of it. A closure is asked for the
         *  type declared of it like any other, and reading one against what it was handed is what
         *  that asking means. */
        private void visitArguments(List<Hir.Expr> arguments, List<Type> demands, Scope env,
                                    BindingId target) {
            Unread here = besides;
            for (int i = 0; i < arguments.size(); i++) {
                besides = here;
                visit(arguments.get(i), env, target, demands == null ? null : demands.get(i));
            }
        }

        /** An argument of a call: what the callee declares there, null being nothing, in the
         *  variables of that one application, what stands there, and what that is declared as where
         *  it comes from, or null where only reading it says. */
        private record Argument(Type declared, Hir.Expr value, Type arrivesAs) {

            /** The arguments of {@code ex}, in the order the call writes them. A function the body
             *  still names is bound as well as given, and is one argument. */
            static List<Argument> of(Hir.Expansion ex) {
                Map<Integer, Argument> written = new TreeMap<>();
                ex.bound().forEach(b -> written.put(b.argument(),
                        new Argument(resolved(b.declaredType()), b.value(), null)));
                ex.given().forEach(g -> written.put(g.argument(),
                        new Argument(resolved(g.declaredType()), g.value(), g.arrivesAs() == null
                                ? null : Elaborator.instantiated(resolved(g.arrivesAs()), ex))));
                return List.copyOf(written.values());
            }

            /** What stands there: each function it may be where one is taken, and otherwise the
             *  value. */
            List<Given> given(BodyTyping reading, Scope env) {
                return declared instanceof Type.FnOf && arrivesAs == null
                        ? reading.functionsIn(value, env, new HashSet<>()).toList()
                        : List.of(new Given(new Reading(value, env), arrivesAs));
            }
        }

        private static Type resolved(Hir.RetType written) {
            return written == null ? null : TypeOps.resolveParamType(written);
        }

        /** A lambda given where a function of type {@code step} is declared, and the scope it is
         *  written in. */
        private record Closure(Type.FnOf step, Hir.Block lambda, Scope scope) {}

        /**
         * What a call asks of each of its arguments, whichever way the call is read: left standing,
         * or expanded into its callee's body.
         *
         * <p>A signature relates its positions by the variables it writes at them, so what is asked
         * at one follows from what stands at the others. A value given says that a variable is no
         * narrower than the value. A place that takes the variable says that it is no wider than
         * what is taken there, and there are two kinds of those: a function given, which is handed
         * it, and the position the call stands in, which is handed the result. A function that has
         * its type says both at once, of what it takes and of what it answers; a lambda has its
         * type from the call, and is read for each. What is asked is the
         * widest that all of those take ({@link Substitution#whatTakes}), and what the values come
         * to where nothing takes it and no other use in the body says what the parameter is
         * ({@link Substitution#widest}).
         *
         * <p>Each is read once what it needs is known: a function at what the values and the
         * position say it is handed, and what it answers at what the functions together take. What
         * does not go with what was said before it says nothing. Nothing is reported here: a call
         * that does not fit is refused by the check.
         *
         * @param decided  what this one application decides, of which nothing is said yet
         * @param result   what the callee declares it answers, or null where it declares nothing
         * @param expected what the position the call stands in asks for, or null
         */
        private List<Type> demanded(Substitution decided, Type result, List<Argument> arguments,
                                    Scope env, BindingId target, Type expected) {
            if (arguments.stream().noneMatch(each -> isOpen(each.declared()))) {
                return arguments.stream().map(Argument::declared).toList();
            }
            List<Type> declared = new ArrayList<>();
            List<Type> said = new ArrayList<>();
            List<Closure> closures = new ArrayList<>();
            for (Argument each : arguments) {
                if (!isOpen(each.declared())) {
                    continue;
                }
                for (Given part : each.given(this, env)) {
                    Hir.Expr value = part.reading().expr();
                    Scope scope = part.reading().scope();
                    if (part.declared() != null) {
                        declared.add(each.declared());
                        said.add(part.declared());
                    } else if (value instanceof Hir.Block lambda) {
                        if (each.declared() instanceof Type.FnOf step
                                && step.params().size() == lambda.params().size()) {
                            closures.add(new Closure(step, lambda, scope));
                        }
                    } else if (!mentions(value, target)) {
                        // One holding the parameter is the question being worked out.
                        Neighbour is = read(value, scope);
                        Unread left = is.type() == null ? is.why() : whyOpen(value, scope);
                        besides = besides.and(left);
                        if (saysOfTheParameter(each.declared(), arguments, target)) {
                            why = why.and(left);
                        }
                        if (is.type() != null) {
                            declared.add(each.declared());
                            said.add(is.type());
                        }
                    }
                }
            }
            say(decided, declared, said);
            if (result != null && determinesOuterType(expected)) {
                say(decided, List.of(taking(result)), List.of(taking(expected)));
            }
            declared.clear();
            said.clear();
            for (Closure each : closures) {
                readClosure(each, (Type.FnOf) asked(decided, each.step()), decided, declared, said);
            }
            say(decided, declared, said);
            declared.clear();
            said.clear();
            for (Closure each : closures) {
                // Reading what one answers reads all of it, and all that is written inside it.
                if (!saysOfTheParameter(each.step().result(), arguments, target)) {
                    continue;
                }
                Type answers = typed(each.lambda().body(),
                        walking(each, decided, (Type.FnOf) asked(decided, each.step())));
                if (answers != null) {
                    declared.add(each.step().result());
                    said.add(answers);
                }
            }
            say(decided, declared, said);
            return arguments.stream().map(each -> each.declared() == null ? null
                    : asked(decided, each.declared())).toList();
        }

        /** What {@code decided} asks of a value given where {@code declared} is written. */
        private Type asked(Substitution decided, Type declared) {
            if (heard == Evidence.WHAT_STANDS_BESIDE_IT_TOO) {
                return decided.widest(declared, kinds, sums);
            }
            Type taken = decided.whatTakes(declared, kinds, sums);
            withheld = withheld || decided.hasDecidedSomeOf(taken);
            return taken;
        }

        /** Has {@code decided} be told all of {@code said} together, or none of it where that does
         *  not go together with what was said before. */
        private void say(Substitution decided, List<Type> declared, List<Type> said) {
            Runnable unsaid = decided.mark();
            if (!decided.decideTogether(declared, said, kinds, sums).stream()
                    .allMatch(Fit.Fits.class::isInstance)) {
                unsaid.run();
            }
        }

        private static boolean isOpen(Type t) {
            return t != null && Type.mentions(t, x -> x instanceof Type.Open);
        }

        /** {@code env} with every binding of the expansion in force but {@code except}. */
        private Scope inForce(Hir.Expansion ex, List<Type> demands, Scope env, Hir.Bound except) {
            Scope inner = env;
            for (Hir.Bound each : ex.bound()) {
                if (each != except) {
                    inner = bound(each, demands.get(each.argument()), inner);
                }
            }
            return inner;
        }

        /**
         * {@code env} with what the binding is in force as. The written type says it, except where it
         * names a type variable: the binding a helper's expansion writes carries the callee's declared
         * type, so a combinator's {@code List<'a>} would stand in front of the {@code List<Int>} the
         * argument actually is. A variable names nothing (spec §fn-declaration), so what the value is wins there.
         */
        private Scope bound(Hir.LetIn li, Type demanded, Scope env) {
            return bound(li.binder(), li.declaredType(), li.value(), demanded, env);
        }

        private Scope bound(Hir.Bound b, Type demanded, Scope env) {
            return bound(b.binder(), b.declaredType(), b.value(), demanded, env);
        }

        private Scope bound(Hir.Binder binder, Hir.RetType declared, Hir.Expr value, Type demanded,
                            Scope env) {
            Type type = demanded;
            if (declared == null) {
                bound.put(binder.id(), new Reading(value, env));
            }
            if (type == null || Type.mentions(type, x -> x instanceof Type.Open)) {
                Neighbour is = read(value, env);
                Type carried = is.type() == null ? null
                        : Elaborator.carriedType(declared, is.type(), kinds, sums);
                if (carried != null) {
                    type = carried;
                }
                // Told to whoever reads the binding: one nothing asks about costs the parameter
                // nothing.
                leftOut.put(binder.id(), is.type() == null ? is.why()
                        : whyOpen(value, env));
            }
            return type == null ? env : env.with(binder, type);
        }

        /**
         * Each arm of a {@code match}, asked for what the match as a whole is asked for and otherwise
         * for what a sibling arm answers — the arms have one type. An arm is read in a scope its own
         * binding is in force over, which is what the scrutinee's type gives: the case a named-sum arm
         * binds, or the element an {@code Option} arm unwraps.
         */
        private void visitMatch(Hir.Match m, Scope env, BindingId target, Type expected) {
            visit(m.scrutinee(), env, target, null);
            if (answered()) {
                return;
            }
            List<Reading> arms = answeredIn(m, env);
            boolean unread = arms.size() < m.cases().size() && m.cases().stream()
                    .filter(c -> mentions(c.body(), target))
                    .anyMatch(c -> arms.stream().noneMatch(arm -> arm.expr() == c.body()));
            visitShared(arms, target, expected);
            if (pinned.type() == null && unread) {
                why = why.and(read(withoutItsAnswers(m), env).why());
            }
        }

        /** {@code m} with nothing answered in its arms, which is refused for what is wrong with its
         *  subject or with what its arms select, and for nothing in what they answer. */
        private static Hir.Match withoutItsAnswers(Hir.Match m) {
            List<Hir.Case> cases = new ArrayList<>();
            for (Hir.Case c : m.cases()) {
                cases.add(new Hir.Case(c.caseTypes(), c.binding(),
                        new Hir.Unreachable("", c.body().pos(), c.body().region()),
                        c.unwrapAsserts(), c.pos()));
            }
            return new Hir.Match(m.scrutinee(), cases, m.origin(), m.pos(), m.region());
        }

        /**
         * The scope arm {@code c}'s body is read in, as the elaboration of the match brings it into
         * force, or nothing where the arm binds a name and the elaboration would refuse it.
         *
         * <p>An arm that binds nothing is read in {@code env} whatever the subject is: there is
         * nothing for it to bring into force, and a subject this reading cannot type — a parameter
         * still open — leaves the body as readable as it was.
         *
         * <p>An arm that binds a name and has no scope is not read, rather than read in
         * {@code env}: what the name holds is not known, and a body read without it would type its
         * uses of the name as whatever {@code env} says that name is. Refused, it is the
         * elaboration's to report, and settling reports nothing.
         */
        private Optional<Scope> inArm(Hir.Case c, Type scrutinee, Scope env) {
            if (c.binding() == null) {
                return Optional.of(env);
            }
            try {
                return MatchElaborator.inArm(c, scrutinee, env, ctx);
            } catch (CompileException | Unanswerable _) {
                return Optional.empty();
            }
        }

        /**
         * Each argument of a call, asked for the type the callee declares of that argument. Where the
         * declaration carries type variables, they are solved at this call first — from the arguments
         * that do not hold the parameter and from what the call as a whole is asked for — so a
         * parameter passed where a signature says {@code 'a} takes what {@code 'a} turned out to be.
         * Nothing is reported: a call the checker will refuse leaves the variables unsolved, and the
         * parameter stays as open as it was.
         */
        private void visitArgs(Hir.Apply call, Scope env, BindingId target, Type expected) {
            Type.FnOf sig = null;
            try {
                sig = calleeSignature(call, env);
                if (call.answered() == null) {
                    refusedFor(new Refusal.Reported(new Unanswerable(call.pos())));
                }
            } catch (Unanswerable reported) {
                refusedFor(new Refusal.Reported(reported));
            }
            Unread outside = besides;
            besides = Unread.NOTHING;
            List<Type> params = sig == null || sig.params().size() != call.args().size()
                    ? null : demanded(call, sig, env, target, expected);
            if (sig != null && params == null) {
                refusedFor(new Refusal.Mistake(
                        AnotherNumberOfArguments.ofWhatIsDeclared(call, sig.params().size())));
            }
            visitArguments(call.args(), params, env, target);
            besides = outside;
            visit(call.function(), env, target, null);
        }

        /**
         * The signature's variables that a closure argument settles. A combinator names its element only
         * through the closure it hands it to — nothing else in {@code List.map((v) -> v * 2, xs)} says
         * what {@code xs} holds — so the closure's parameters are read the way a helper's are, by the
         * same rule one step in. Only the positions its body determines are said, {@code takes} at the
         * place of what is declared in {@code taking}; nothing is settled here, so that what several
         * closures say is settled together.
         */
        private void readClosure(Closure closure, Type.FnOf known, Substitution decided,
                                 List<Type> taking, List<Type> takes) {
            Hir.Block lambda = closure.lambda();
            // `known` is its step with what the arguments beside it have settled, as the closure sees
            // it: its parameters are in force over its body at those types, and its result is what
            // the body is asked for.
            // `List.find((v) -> v, xs)` says the body answers a Bool, which is what settles `v` —
            // and `v` is the element, so it settles what `xs` holds.
            Scope inner = walking(closure, decided, known);
            for (int i = 0; i < lambda.params().size(); i++) {
                // What the closure is handed is read anew each time, and its bindings with it.
                Type t = taken(lambda.params().get(i), lambda.body(), inner, known.result(),
                        new HashMap<>(), false);
                if (t != null) {
                    // only a position the closure's body settled
                    taking.add(taking(closure.step().params().get(i)));
                    takes.add(taking(t));
                }
            }
        }

        /** A function taking {@code t}, which is how what a closure takes is said: a reading of it as
         *  a value would have the widest of several stand where only the narrowest is taken by all. */
        private static Type taking(Type t) {
            return Type.fn(List.of(t), Type.BOOL);
        }

        /** The scope {@code closure} is written in, with its parameters in force as {@code known}
         *  says. An application inside it is told apart from the one it is given to, which
         *  {@code decided} is of, by standing in it. */
        private Scope walking(Closure closure, Substitution decided, Type.FnOf known) {
            return walking(closure.scope().deciding(decided), closure.lambda(), known);
        }

        /**
         * {@code env} with the lambda's own parameters bound to the types the call gives them. A
         * combinator says what it hands its closure — {@code List.map} over a {@code List<Int>} walks
         * Ints — so an operand beside the lambda's parameter is a value of known type, as it is
         * anywhere else, and so is one that is what another parameter of the helper holds, whatever
         * that turns out to be. A parameter the call says neither of (an accumulator seeded with
         * {@code []}) is left unbound rather than bound to a bottom nothing follows from.
         */
        private Scope walking(Scope env, Hir.Block lambda, Type.FnOf step) {
            Scope walked = env;
            for (int i = 0; i < lambda.params().size() && i < step.params().size(); i++) {
                Type t = step.params().get(i);
                if (determinesOuterType(t) && !Type.mentions(t,
                        x -> x instanceof Type.Open v && !saysWhatAnotherHolds(v))) {
                    walked = walked.with(lambda.params().get(i), t);
                } else {
                    leftOut.put(lambda.params().get(i).id(), besides);
                }
            }
            return walked;
        }

        /**
         * {@code sig}'s parameter types with the variables this call site settles substituted in, and
         * the ones it does not settle minted as this parameter's own ({@link Freshening}) — the
         * declaration wrote them, so they are the declaration's rather than anything this body links.
         */
        private List<Type> demanded(Hir.Apply call, Type.FnOf sig, Scope env, BindingId target,
                                    Type expected) {
            EnclosingSums none = EnclosingSums.none(kinds, sums);
            ValueName callee = call.answered().denotes();
            SignatureApplication applied = callee instanceof ValueName.Local
                    ? SignatureApplication.ofHeld(callee, sig, env, none)
                    : SignatureApplication.ofDeclaration(callee, sig, env.decisions(), none);
            List<Argument> arguments = new ArrayList<>();
            for (int i = 0; i < call.args().size(); i++) {
                arguments.add(new Argument(applied.signature().params().get(i),
                        call.args().get(i), null));
            }
            // What this call decided for the variables it left open, and over it what this walk
            // solved. The decision belongs to the call, so every parameter reading it reads the same
            // one, and what the call solved outright wins over what it only named.
            Map<String, Type> open = freshening.of(call, sig.params());
            return demanded(applied.decided(), applied.signature().result(), arguments, env, target,
                    expected).stream().map(each -> applied.leaving(each, open)).toList();
        }

        /** Whether what an argument declared {@code declared} is would say something of one of
         *  {@code arguments} that holds {@code target}. */
        private boolean saysOfTheParameter(Type declared, List<Argument> arguments,
                                                  BindingId target) {
            return arguments.stream().anyMatch(each -> mentions(each.value(), target)
                    && shareAVariable(declared, each.declared()));
        }

        /** Each field of a construction, asked for the type that field holds. */
        private void visitInits(Hir.NewData nd, Scope env, BindingId target) {
            Hir.Data data = nd.typeName() instanceof Hir.Name.Denoting names
                    && symbols.declaredNode(names.type()) instanceof Hir.Data d
                    ? d : null;
            for (Hir.FieldInit init : nd.inits()) {
                Type field = data == null ? null
                        : TypeOps.fieldType(data, init.name(), symbols);
                if (field == null && mentions(init.value(), target)) {
                    if (data != null) {
                        refusedFor(new Refusal.Mistake(
                                DataChecker.notAFieldOf(init, nd.typeName().written())));
                    } else if (!(nd.typeName() instanceof Hir.Name.Denoting)) {
                        refusedFor(new Refusal.Reported(new Unanswerable(nd.pos())));
                    }
                }
                visit(init.value(), env, target, field);
            }
        }

        /**
         * The parameter types {@code call}'s callee declares, or null when nothing here declares them.
         * What is applied may be something this body binds — a function-typed parameter, which is
         * always written (spec §fn-declaration), or a binding holding a function — and a written type is a
         * declaration wherever it stands, so it is read first. Beyond that: a helper that annotates its
         * parameters has already been inlined into this body, where its annotation is on the binding
         * the call became, and a newtype's constructor {@code X(v)} has already been desugared to a
         * construction; what is left to read is an injected behavior, a recursive helper and an
         * intrinsic. A built-in that is neither an intrinsic nor a self-hosted helper states its
         * parameter types only inside {@link CallElaborator}, so an argument of one is not read here —
         * the parameter is annotated instead.
         */
        private Type.FnOf calleeSignature(Hir.Apply call, Scope env) {
            // What is applied names no declaration, so there is no signature to read: the name is
            // reported where it is written, and the argument is left to be read on its own.
            if (call.answered() == null) {
                return null;
            }
            if (call.answered().denotes() instanceof ValueName.Local local) {
                // What is applied is this binding, whatever else carries its spelling. A declaration
                // of the same name is a different thing, so where the scope cannot say what the
                // binding holds, nothing here can.
                return env.typeOf(local.id()) instanceof Type.FnOf sig ? sig : null;
            }
            String fn = call.answered().reaches();
            // Asked of the declaration: two modules may declare a behavior of one name, and what is
            // applied here is the one this call was resolved to.
            if (call.answered().denotes() instanceof ValueName.Behavior behavior) {
                ReqSig req = reqSigs.get(behavior);
                if (req != null) {
                    return new Type.FnOf(req.params(), req.success());
                }
            }
            StandingSignature.Declared recursive =
                    env.standingOn(call.answered().denotes(), fn, call.pos());
            if (recursive != null) {
                return recursive.type();
            }
            // Only a kernel's signature: a Souther-bodied library callee here is a recursive
            // helper, and those are answered above with the types their call site instantiated.
            // Whether the name is a kernel is a fact about the library, asked of it and asked with
            // the operation this call was resolved to rather than with the name it renders as.
            if (!(call.answered().denotes() instanceof ValueName.Stdlib.Operation operation)) {
                return null;
            }
            Stdlib.Intrinsic kernel = symbols.library().intrinsicOf(operation);
            if (kernel == null) {
                return null;
            }
            return new Type.FnOf(kernel.signature().parameters(), kernel.signature().result());
        }

        private boolean isParam(Hir.Expr e, BindingId target) {
            return refersTo(e, target);
        }

        /**
         * {@code t} taken as the parameter's type. Of several places that state one outright the
         * parameter is what they all take, or what all the values it stands beside may stand as, and
         * one that does not go with those before it is refused where it stands. One whose outer
         * constructor the body decided and whose inside it left open is kept aside: a position
         * further down may state the whole type, and a concrete answer is always preferred to an
         * open one.
         */
        private void pin(Type t) {
            if (settles(t)) {
                pinned = pinned.with(t, this::asRead);
            } else if (mayBeAFunction && t instanceof Type.FnOf) {
                // What a use leaves open of it that use says nothing of.
                pinned = pinned.with(eachOpen(t, _ -> Type.NOTHING), this::asRead);
            } else if (determinesOuterType(t)) {
                offer(t);
            }
        }

        /** Whether nothing read from here on says more: something stated a type, and no place takes
         *  less of it and no value is more. Either may be said only where it holds a declared type:
         *  a sum is taken as less, and a case of one stands beside more. A use says of a function
         *  what that use gives it, so another always may say more. */
        private boolean answered() {
            return pinned.type() != null && !Type.mentions(pinned.type(), t ->
                    t instanceof Type.FnOf || t instanceof Type.Union
                            || (t instanceof Type.Ref(TypeSymbol.AtModule named)
                                    && (heard == Evidence.WHAT_STANDS_BESIDE_IT_TOO
                                            || kinds.isSum(named.key()))));
        }

        /**
         * Whether {@code t} is a type the parameter can take: not a function type (which must be
         * written), not a signature's type variable, and not one that answers no value — the bottom
         * an empty collection carries, the {@code Never} an {@code unreachable} arm answers with, the
         * type a reported error stands in for. Each of those leaves the parameter as open as it was:
         * an arm determines its sibling only where it answers a value (ADR-0066), and `Never` is
         * exactly the arm that answers none.
         */
        private boolean settles(Type t) {
            return determinesOuterType(t) && !Type.mentions(t, x -> x instanceof Type.Open);
        }

        /**
         * Whether {@code t} says what the value is, with only what it holds left open — its outermost
         * layer denotes a type constructor, and nothing inside it answers no value.
         *
         * <p>This is the one question, and {@link #settles} is it with what a value holds required to
         * be stated as well. Asking about the outermost layer is what tells the two apart: a variable
         * inside {@code List<'a>} leaves the element open, and a variable standing alone leaves
         * everything open. It is stated over what a type is rather than over a list of the
         * constructors there are, so a constructor added later means what this already says of it.
         *
         * <p>A function type is refused where the value is one: a parameter that is applied is written
         * (spec §fn-declaration). A collection of functions is not that — it is a value the expansion carries
         * like any other — so the question is asked of the outermost layer here as it is everywhere
         * else. A type that answers no value is refused at any depth, which is the existing rule
         * about the bottom an empty collection carries; that one says nothing about what it holds
         * either, and this is not the place to revisit it. The cheap question is asked first, because
         * a bare variable and a function type are the common answers here and neither needs a walk.
         */
        private boolean determinesOuterType(Type t) {
            if (t == null) {
                return false;
            }
            boolean outer = switch (t) {
                case Type.Open v -> saysWhatAnotherHolds(v);
                case Type.FnOf _, Type.Nothing _, Type.Never _, Type.Erroneous _ -> false;
                case Type.Prim _, Type.Ref _, Type.Union _, Type.ListOf _, Type.SetOf _,
                        Type.MapOf _, Type.OptionOf _, Type.TupleOf _ -> true;
            };
            return outer && !Type.mentions(t, BottomInfer::answersNoValue);
        }

        /**
         * Whether {@code v} standing alone says what this parameter holds: it stands in what another
         * parameter of this helper is known to be. That parameter's type was settled without reading
         * this one — a parameter is settled on its own, and an argument holding the parameter being
         * settled is not read — so it is evidence rather than the question asked back.
         *
         * <p>Where the variable stands is not enough on its own. A binding the body made from this
         * parameter carries it too, and taking that for evidence would let a parameter be settled by
         * what was built out of it: {@code let f (v) = let xs = [v] in List.contains(v, xs)} says
         * nothing about {@code v} that {@code v} did not say first. Only the other parameters count.
         *
         * <p>A variable the core wrote, and one standing only where this parameter is being worked
         * out, say nothing: {@code let id (v) = v} is open however the walk reached it.
         */
        private boolean saysWhatAnotherHolds(Type.Open v) {
            Type is = readings.asSettled(v);
            for (Type other : otherParameters) {
                if (Type.mentions(readings.asSettled(other), x -> x.equals(is))) {
                    return true;
                }
            }
            return false;
        }

        /** The type of a neighbouring expression, or null where this scope cannot type it. */
        private Type typed(Hir.Expr e, Scope env) {
            Neighbour read = read(e, env);
            why = why.and(read.why());
            return read.type();
        }

        /** What a neighbouring expression came to: its type, or null and what kept it from having
         *  one. Whether that is what leaves the parameter open is the reader's to say. */
        private record Neighbour(Type type, Unread why) {}

        private Neighbour read(Hir.Expr e, Scope env) {
            // One that reads a binding this walk left out of the scope has no type there, and the
            // refusal reading it would come to is told to nobody.
            Set<BindingId> open = open(e, env);
            if (open.stream().anyMatch(each -> leftOut.containsKey(each) && !env.holds(each))) {
                return new Neighbour(null, why(open));
            }
            // As a body is read, functions it binds included: a refusal that only a lesser reading
            // meets is no mistake of the body.
            try {
                return new Neighbour(Elaborator.elaborateWhole(e, env, ctx, null).type(),
                        Unread.NOTHING);
            } catch (CompileException mistake) {
                return new Neighbour(null, whyNot(e, env, new Refusal.Mistake(mistake)));
            } catch (Unanswerable reported) {
                return new Neighbour(null, whyNot(e, env, new Refusal.Reported(reported)));
            }
        }

        /**
         * What kept {@code e} from being typed in {@code env}, refused there with {@code refusal}.
         *
         * <p>The refusal is a mistake of the body only where every binding {@code e} reads from
         * outside itself is held at a type stated whole. That a name was resolved says that it is a
         * binding, and not that this walk knows its type: where one is not known, the refusal may be
         * of the reading, and what kept that binding is what kept this. A function is not read on
         * its own anywhere, so a refusal of one says nothing either.
         */
        private Unread whyNot(Hir.Expr e, Scope env, Refusal refusal) {
            Set<BindingId> open = open(e, env);
            return open.isEmpty() && !Elaborator.producesFunction(e)
                    ? new Unread(refusal, Set.of()) : why(open);
        }

        /** What kept the bindings {@code e} reads from being known, where one of them is not. */
        private Unread whyOpen(Hir.Expr e, Scope env) {
            return why(open(e, env));
        }

        private Unread why(Set<BindingId> open) {
            Unread all = Unread.NOTHING;
            for (BindingId each : open) {
                all = all.and(leftOut.getOrDefault(each, Unread.NOTHING));
            }
            return all;
        }

        /** The bindings {@code e} reads from outside itself that {@code env} does not hold at a type
         *  stated whole, in the order they are read. */
        private Set<BindingId> open(Hir.Expr e, Scope env) {
            Set<BindingId> open = new LinkedHashSet<>();
            for (BindingId each : bindings.readFromOutside(e)) {
                Type held = env.typeOf(each);
                if (held == null || isOpen(held)) {
                    open.add(each);
                }
            }
            return Collections.unmodifiableSet(open);
        }

        /** Whether {@code e} holds a use of {@code id} anywhere inside it. */
        private boolean mentions(Hir.Expr e, BindingId id) {
            return bindings.reads(e, id);
        }

        /** Whether {@code a} and {@code b} leave one variable open between them, so that what
         *  settles it in either says it of the other. */
        private static boolean shareAVariable(Type a, Type b) {
            return a != null && b != null && Type.mentions(a,
                    x -> x instanceof Type.Open && Type.mentions(b, x::equals));
        }
    }

    /** What a reading of a body goes by to say what a parameter is. */
    private enum Evidence {
        /** The places that take the parameter, which say how wide it may be. */
        WHAT_TAKES_IT,
        /** Those, and the values the parameter has to go with, which say only how narrow it may
         *  not be. */
        WHAT_STANDS_BESIDE_IT_TOO
    }

    /**
     * Whether what {@code ex} asks of its arguments is all declared, so that its body says nothing of
     * them that the declaration does not. The body of a function bound where it is applied reads
     * what is around it as well, which no declaration of its own speaks of.
     */
    private static boolean declaresAll(Hir.Expansion ex) {
        return !(ex.callee() instanceof ValueName.Local) && ex.declaredReturn() != null
                && ex.bound().stream().allMatch(b -> b.declaredType() != null)
                && ex.given().stream().allMatch(g -> g.declaredType() != null);
    }

    /**
     * Where the bindings of one body are read and made. The body is laid out once, in the order it
     * is written, and an expression is the stretch of it that holds what is inside: the walk asks
     * what an expression reads at every one it passes, and none is gone through again for it.
     */
    private static final class Bindings {

        /** Each binding where it is read or made, in the order written. */
        private final List<BindingId> named = new ArrayList<>();
        /** Where in {@link #named} each binding is read. */
        private final Map<BindingId, NavigableSet<Integer>> readAt = new HashMap<>();
        /** Where in {@link #named} each binding is made. */
        private final Map<BindingId, NavigableSet<Integer>> madeAt = new HashMap<>();
        private final Map<Hir.Expr, Stretch> laidOut = new IdentityHashMap<>();

        /** What of {@link #named} is inside one expression. */
        private record Stretch(int from, int to) {

            boolean holdsOneOf(NavigableSet<Integer> places) {
                Integer next = places == null ? null : places.ceiling(from);
                return next != null && next < to;
            }
        }

        /** Whether {@code e} reads {@code id} anywhere inside it. */
        boolean reads(Hir.Expr e, BindingId id) {
            return in(e).holdsOneOf(readAt.get(id));
        }

        /** The bindings {@code e} reads and does not make, in the order they are read. */
        Set<BindingId> readFromOutside(Hir.Expr e) {
            Stretch in = in(e);
            Set<BindingId> outside = new LinkedHashSet<>(named.subList(in.from(), in.to()));
            outside.removeIf(each -> in.holdsOneOf(madeAt.get(each)));
            return Collections.unmodifiableSet(outside);
        }

        private Stretch in(Hir.Expr e) {
            Stretch already = laidOut.get(e);
            return already != null ? already : layOut(e);
        }

        private Stretch layOut(Hir.Expr e) {
            int from = named.size();
            made(e).forEach(binder -> name(binder.id(), madeAt));
            if (e instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local) {
                name(local.id(), readAt);
            }
            if (e instanceof Hir.Expansion ex) {
                // What is given leaves no binding, and is read where the call writes it.
                ex.given().forEach(given -> layOut(given.value()));
                ex.bound().forEach(each -> layOut(each.value()));
                if (!declaresAll(ex)) {
                    layOut(ex.body());
                }
            } else {
                TypeChecker.forEachChild(e, this::layOut);
            }
            Stretch all = new Stretch(from, named.size());
            laidOut.put(e, all);
            return all;
        }

        private void name(BindingId id, Map<BindingId, NavigableSet<Integer>> places) {
            places.computeIfAbsent(id, _ -> new TreeSet<>()).add(named.size());
            named.add(id);
        }

        /** What {@code e} binds. A kind of binder not listed here leaves what it binds among what is
         *  read from outside, which claims nothing of it. */
        private static Stream<Hir.Binder> made(Hir.Expr e) {
            return switch (e) {
                case Hir.LetIn li -> Stream.of(li.binder());
                case Hir.Expansion ex -> ex.bound().stream().map(Hir.Bound::binder);
                case Hir.Block block -> block.params().stream();
                case Hir.IfConstructed ic -> Stream.of(ic.binder());
                case Hir.Match m -> m.cases().stream().map(Hir.Case::binding)
                        .filter(Objects::nonNull);
                default -> Stream.empty();
            };
        }
    }

    /** What stands where a body would have said what a parameter is. */
    sealed interface Refusal {

        /** What the check of the body raises for it. */
        RuntimeException raised();

        /** A mistake nobody has reported. */
        record Mistake(CompileException raised) implements Refusal {}

        /** Something resting on what is reported where it is written. */
        record Reported(Unanswerable raised) implements Refusal {}
    }

    /**
     * Why a reading came to no type: what was refused in it, and the parameters it needed that have
     * no type themselves, in the order it met them. Neither where the body simply says nothing.
     */
    private record Unread(Refusal refused, Set<BindingId> waitsFor) {

        static final Unread NOTHING = new Unread(null, Set.of());

        Unread and(Unread other) {
            if (other == NOTHING || other == this) {
                return this;
            }
            if (this == NOTHING) {
                return other;
            }
            Set<BindingId> both = new LinkedHashSet<>(waitsFor);
            both.addAll(other.waitsFor);
            return new Unread(refused != null ? refused : other.refused,
                    Collections.unmodifiableSet(both));
        }
    }
}
