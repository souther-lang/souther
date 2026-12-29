package souther.compiler.check;

import souther.compiler.ast.DefinitionName;
import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;
import souther.compiler.types.ReachName;
import souther.compiler.types.ValueName;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.BehaviorMessage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Checks that recursion is total by default (spec §fn-declaration): a module-own recursive helper
 * that is not {@code partial} must terminate, proven by <em>size-change termination</em> (Lee–Jones–
 * Ben-Amram) over the structural sub-term order. Every recursive call is a size-change graph relating
 * caller parameters to callee arguments: an argument that is a strictly smaller part of a parameter
 * (a sub-term from a {@code match} on a field or a case, or a value handed to a container combinator's
 * closure — a list element, or an {@code Option}'s unwrapped payload) is a strict ({@code <}) arc; an
 * argument passed through unchanged is a non-increasing
 * ({@code =}) arc. Composing these graphs to a fixpoint, the recursion terminates iff every idempotent
 * cycle carries a strictly decreasing parameter. Self-referential data is finite by construction (the
 * inhabitability check), so a proven descent bottoms out — the helper terminates, and its examples can
 * be evaluated at compile time.
 *
 * <p>This subsumes self-recursion (a group of one) and mutual recursion (a strongly-connected group)
 * in one analysis; it accepts strictly more than a single-decreasing-position check, e.g. structural
 * lexicographic recursion. A {@code partial} helper opts out (it is not checked and may not terminate);
 * if any member of a mutually-recursive group is {@code partial} the whole group is skipped — a cycle
 * through an unchecked member cannot be certified, so its other members are not independently certified
 * either. The stdlib's {@code List.foldFrom} (index recursion) is proved to end where the library is
 * read, from its body and the law of reading an element at an index — only the helpers this module
 * declared are checked here, whatever else it emits beside them. Numeric
 * ({@code n - 1}) and index ({@code i + 1}) recursion are not structural (Souther has no inductive
 * {@code Nat}) and must be {@code partial}.
 */
final class TotalityChecker {

    /** The composition-closure of a group's size-change graphs is bounded above by the number of
     * distinct labeled graphs, which grows with parameter count; a group of many-parameter helpers
     * could otherwise blow up the worklist and hang the check. When the closure exceeds this many
     * graphs the group is rejected as too complex to prove total (conservative — sound, not accepted). */
    private static final int MAX_CLOSURE = 50_000;

    private TotalityChecker() {}

    /** Checks every non-{@code partial}, module-own recursive helper (or group) for size-change
     * termination. Each group is proved from its own calls, so one that is not proved goes to
     * {@code refused} and those after it are still checked. */
    static void check(HelperInliner inliner, Consumer<CompileException> refused) {
        // What this module holds, at the addresses it holds them. Where a call's reference is held
        // is the table's answer ({@link HelperInliner#heldAt}), so this walk matches a call by what
        // it reaches and goes on naming what the author wrote, without keeping a correspondence of
        // its own.
        Map<String, Hir.FnDef> own = new LinkedHashMap<>();
        inliner.held().values().forEach(
                entry -> own.put(entry.address().text(), entry.definition()));
        Set<ReachName.Declaration> handled = new HashSet<>();
        // Asked of the whole graph, prelude included, so only once a group of this module's own is
        // there to be checked.
        Map<ReachName.Declaration, List<ReachName.Declaration>> cycles = null;
        for (ReachName.Declaration reference : inliner.recursiveHelpers()) {
            // What the inliner answers is what this module holds, so each has an address here. One
            // without is refused rather than passed over: passed over, it is a recursion nobody
            // proved total.
            DefinitionName at = inliner.heldAt(reference);
            Hir.FnDef h = at == null ? null : own.get(at.text());
            if (h == null) {
                throw new IllegalStateException("`" + reference.rendered()
                        + "` is a recursive helper of this module and is held nowhere in it");
            }
            // Only what this module declared is checked here. A recursive helper another module
            // published carries its declaring module's guarantee (ADR-0098), and its own module
            // proved it. The library's are proved where the library is read: its walk ends from
            // any index by its own body and the law of reading an element, and a recursion of the
            // library's nothing proved is refused rather than taken on trust. Asked of the
            // declaration: the name it is reached by here says nothing about who wrote it, and
            // `List.foldFrom` does not even hold the module it came from.
            if (!h.declaredBy(inliner.moduleName())) {
                if (reference instanceof ReachName.OfLibrary(var library)
                        && !Reductions.endsWhereverItStarts(library)) {
                    throw new IllegalStateException("`" + reference.rendered() + "` is a recursion"
                            + " of the library's, and nothing proves it ends");
                }
                continue;
            }
            if (!handled.add(reference)) {
                continue;   // a sibling of an already-analyzed group
            }
            if (cycles == null) {
                cycles = inliner.callCycles();
            }
            Map<ReachName.Declaration, String> group = groupOf(reference,
                    cycles.getOrDefault(reference, List.of()), inliner, own);
            handled.addAll(group.keySet());
            Set<String> names = new LinkedHashSet<>(group.values());
            // `partial` opts out; a `partial` anywhere in a mutual group opts the whole group out.
            if (names.stream().anyMatch(m -> own.get(m).partial())) {
                continue;
            }
            Built built = buildScgs(group, own, inliner);
            Set<Scg> closure = close(built.scgs());
            if (closure == null) {
                refused.accept(tooComplex(names, own));
            } else if (!isSizeChangeTerminating(closure)) {
                refused.accept(notTerminating(names, own, built.firstCall()));
            }
        }
    }

    /**
     * The group {@code reference} is checked in: {@code cycle}, the call cycle it is on, each member
     * at the address this module holds it.
     *
     * <p>The cycle is the one the call graph answers ({@link HelperInliner#callCycles}), which is the
     * graph that said {@code reference} recurses. The size-change criterion holds of no graphs at all,
     * so a group that came out without {@code reference} would be proven total without its calls ever
     * being read. The graph answers the two with one predicate; this still refuses a cycle that does
     * not hold {@code reference}, because an answer that could leave it out is one this check would
     * otherwise accept in silence.
     *
     * <p>Every member is held here. A cycle through a helper this module declared stays among its
     * own: nothing it reaches — an import, the library — calls back into it.
     */
    private static Map<ReachName.Declaration, String> groupOf(ReachName.Declaration reference,
                                                           List<ReachName.Declaration> cycle,
                                                           HelperInliner inliner,
                                                           Map<String, Hir.FnDef> own) {
        if (!cycle.contains(reference)) {
            throw new IllegalStateException("`" + reference.rendered()
                    + "` recurses and is not on the call cycle answered for it");
        }
        Map<ReachName.Declaration, String> group = new LinkedHashMap<>();
        for (ReachName.Declaration member : cycle) {
            DefinitionName at = inliner.heldAt(member);
            if (at == null || !own.containsKey(at.text())) {
                throw new IllegalStateException("`" + member.rendered() + "` is on the call cycle of `"
                        + reference.rendered() + "` and is not held by the module that declared it");
            }
            group.put(member, at.text());
        }
        return group;
    }

    /** The rejection for a group that is not size-change terminating. A group of one keeps the
     * structural-recursion message, reported at a representative self-call; a larger group reports the
     * mutual failure at its lexicographically-first member (a stable anchor). */
    private static CompileException notTerminating(Set<String> group, Map<String, Hir.FnDef> own,
                                                   Map<String, Hir.Apply> firstCall) {
        if (group.size() == 1) {
            String name = group.iterator().next();
            Hir.FnDef h = own.get(name);
            Hir.Apply at = firstCall.get(name);
            return at == null
                    ? error(h, new BehaviorMessage.NotStructurallyRecursive(name))
                    : error(at, new BehaviorMessage.NotStructurallyRecursive(name));
        }
        Hir.FnDef anchor = own.get(java.util.Collections.min(group));
        String members = backtickJoin(group);
        return error(anchor, new BehaviorMessage.NotSizeChangeTerminating(members));
    }

    /** The rejection for a group whose size-change closure exceeds {@link #MAX_CLOSURE}: it may or may
     * not terminate, but it is too complex to decide, so it is rejected conservatively. */
    private static CompileException tooComplex(Set<String> group, Map<String, Hir.FnDef> own) {
        Hir.FnDef anchor = own.get(java.util.Collections.min(group));
        String members = backtickJoin(group);
        return error(anchor, new BehaviorMessage.TooComplexToProveTotal(members));
    }

    // --- size-change graphs -------------------------------------------------

    /** A size-change arc label: {@code LT} is a strict ({@code <}) decrease, {@code EQ} is
     * non-increasing ({@code =}); a {@code null} cell is an unknown relation (no arc). */
    private enum Rel { LT, EQ }

    /** The size-change graph of one call edge {@code from -> to}: {@code m[i][j]} relates parameter
     * {@code i} of the caller to argument position {@code j} (parameter {@code j}) of the callee.
     * Equality is by value over {@code from}, {@code to}, and the matrix — required, since the closure
     * lives in a {@code HashSet} and idempotence is tested with {@code equals}. */
    private static final class Scg {
        final String from;
        final String to;
        final Rel[][] m;

        Scg(String from, String to, Rel[][] m) {
            this.from = from;
            this.to = to;
            this.m = m;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Scg other)) {
                return false;
            }
            return from.equals(other.from) && to.equals(other.to) && Arrays.deepEquals(m, other.m);
        }

        @Override
        public int hashCode() {
            return (from.hashCode() * 31 + to.hashCode()) * 31 + Arrays.deepHashCode(m);
        }
    }

    /** The size-change graphs of a group, plus a representative self/mutual call per member (its
     * source position for a rejection message — recorded here so the reject path need not re-walk). */
    private record Built(List<Scg> scgs, Map<String, Hir.Apply> firstCall) {}

    /** Builds the per-call-edge size-change graphs for every member of {@code group}. A call is
     * matched to a member by the declaration it applies, and a graph is labelled with where the
     * member is held. */
    private static Built buildScgs(Map<ReachName.Declaration, String> group,
                                   Map<String, Hir.FnDef> own, HelperInliner inliner) {
        List<Scg> scgs = new ArrayList<>();
        Map<String, Hir.Apply> firstCall = new HashMap<>();
        for (String f : group.values()) {
            Hir.FnDef def = own.get(f);
            List<Hir.FnParam> params = def.params();
            // which bindings the parameters are, not what they are spelled: a `let` inside the
             // body may write a parameter's name, and it is another value
            Set<BindingId> paramNames = new HashSet<>();
            Map<BindingId, Integer> idxOf = new HashMap<>();
            for (int i = 0; i < params.size(); i++) {
                paramNames.add(params.get(i).binder().id());
                idxOf.put(params.get(i).binder().id(), i);
            }
            List<RecCall> calls = new ArrayList<>();
            walk(def.writtenBody(), new Members(group, inliner), paramNames, new HashMap<>(),
                    new HashMap<>(), calls);
            for (RecCall rc : calls) {
                firstCall.putIfAbsent(f, rc.call());
                int toArity = own.get(rc.callee()).params().size();
                Rel[][] m = new Rel[params.size()][toArity];
                int cols = Math.min(toArity, rc.args().size());
                for (int j = 0; j < cols; j++) {
                    ArgRelation rel = rc.args().get(j);
                    Set<BindingId> strict = rel.strict();
                    Set<BindingId> root = rel.roots();
                    for (BindingId p : strict) {
                        m[idxOf.get(p)][j] = Rel.LT;
                    }
                    for (BindingId p : root) {
                        if (!strict.contains(p) && m[idxOf.get(p)][j] == null) {
                            m[idxOf.get(p)][j] = Rel.EQ;
                        }
                    }
                }
                scgs.add(new Scg(f, rc.callee(), m));
            }
        }
        return new Built(scgs, firstCall);
    }

    /** Relational composition {@code a;b} ({@code a.to == b.from}): an arc {@code i -> k} is {@code LT}
     * if some middle {@code j} carries a strict arc on either side, else {@code EQ} if some {@code j}
     * carries two {@code EQ} arcs, else absent. */
    private static Scg compose(Scg a, Scg b) {
        int rows = a.m.length;
        int cols = b.m.length > 0 ? b.m[0].length : 0;
        int mid = a.m.length > 0 ? a.m[0].length : 0;
        Rel[][] r = new Rel[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int k = 0; k < cols; k++) {
                Rel best = null;
                for (int j = 0; j < mid && j < b.m.length; j++) {
                    Rel aj = a.m[i][j];
                    Rel bj = b.m[j][k];
                    if (aj == null || bj == null) {
                        continue;
                    }
                    if (aj == Rel.LT || bj == Rel.LT) {
                        best = Rel.LT;
                        break;
                    }
                    best = Rel.EQ;
                }
                r[i][k] = best;
            }
        }
        return new Scg(a.from, b.to, r);
    }

    /** Closes {@code base} under composition to a fixpoint, or returns {@code null} if the closure
     * exceeds {@link #MAX_CLOSURE} (the group is then rejected as too complex — never accepted unproven).
     * Finite otherwise: the arcs range over a two-element label set on fixed dimensions and
     * {@code from}/{@code to} over a finite group, so only finitely many distinct graphs exist. */
    private static Set<Scg> close(List<Scg> base) {
        Set<Scg> all = new HashSet<>(base);
        java.util.Deque<Scg> work = new java.util.ArrayDeque<>(base);
        while (!work.isEmpty()) {
            if (all.size() > MAX_CLOSURE) {
                return null;
            }
            Scg x = work.poll();
            for (Scg y : new ArrayList<>(all)) {
                if (x.to.equals(y.from)) {
                    Scg c = compose(x, y);
                    if (all.add(c)) {
                        work.add(c);
                    }
                }
                if (y.to.equals(x.from)) {
                    Scg c = compose(y, x);
                    if (all.add(c)) {
                        work.add(c);
                    }
                }
            }
        }
        return all;
    }

    /** The Lee–Jones–Ben-Amram criterion: the group terminates iff every idempotent self-loop in the
     * closure carries a strictly decreasing parameter (a diagonal {@code LT}). An unknown relation is
     * no arc, so acceptance always rests on a proven descent — a non-terminating helper is never
     * accepted. */
    private static boolean isSizeChangeTerminating(Set<Scg> closure) {
        for (Scg g : closure) {
            if (!g.from.equals(g.to) || !compose(g, g).equals(g)) {
                continue;   // only idempotent self-loops witness a cycle
            }
            boolean strictDiagonal = false;
            for (int i = 0; i < g.m.length; i++) {
                if (i < g.m[i].length && g.m[i][i] == Rel.LT) {
                    strictDiagonal = true;
                    break;
                }
            }
            if (!strictDiagonal) {
                return false;
            }
        }
        return true;
    }

    /** What one argument of a recorded call is, relative to the caller's parameters: the parameters
     * it is strictly smaller than, and the parameters it is a (possibly-improper) descendant of.
     * Settled where the call is found, from the {@code lt}/{@code eq} relations in scope there —
     * not carried past that point, since nothing later asks a scope-dependent question, only this
     * one, already-settled answer for this one argument. */
    private record ArgRelation(Set<BindingId> strict, Set<BindingId> roots) {}

    /** A recorded recursive call to a group member, with each argument's relation to the caller's
     * parameters already settled at the call. */
    private record RecCall(String callee, Hir.Apply call, List<ArgRelation> args) {}

    /** The group a walk records calls to: each member by the declaration it is, at the address it is
     * held. */
    private record Members(Map<ReachName.Declaration, String> heldAt, HelperInliner inliner) {

        /** Where the member {@code call} applies is held, or null where it applies none. Asked the
         * way the call graph asks it ({@link HelperInliner#called}), so a call recorded here is an
         * edge of the cycle the group was taken from. */
        String calledAt(Hir.Apply call) {
            ReachName.Declaration applied = inliner.called(call);
            return applied == null ? null : heldAt.get(applied);
        }
    }

    /**
     * Walks {@code e}, threading {@code lt} (each local -&gt; the parameters it is a strictly smaller
     * part of) and {@code eq} (each local -&gt; the parameters it is exactly equal to, e.g. a {@code let}
     * alias), and records every call to a member of {@code group}. A {@code match} case binding is a
     * strictly smaller part of the parameters the scrutinee is rooted at; a {@code let} carries the
     * strict or equal relation of its value forward.
     *
     * <p>{@code lt} and {@code eq} are one shared, mutable map apiece for the whole walk: a scope
     * entered here is left the same way — add before recursing into it, remove after — rather than
     * copied, since nothing keeps either map past this walk (a {@link RecCall} keeps only the
     * {@link ArgRelation}s it already asked for). A DFS backtracks, so no branch this returns to
     * ever needed a binding another branch added.
     */
    private static void walk(Hir.Expr e, Members group, Set<BindingId> paramNames,
                             Map<BindingId, Set<BindingId>> lt, Map<BindingId, Set<BindingId>> eq,
                             List<RecCall> calls) {
        switch (e) {
            case Hir.Match m -> {
                walk(m.scrutinee(), group, paramNames, lt, eq, calls);
                Set<BindingId> rooted = rootParams(m.scrutinee(), lt, eq, paramNames);
                for (Hir.Case c : m.cases()) {
                    if (c.binding() == null || rooted.isEmpty()) {
                        walk(c.body(), group, paramNames, lt, eq, calls);
                        continue;
                    }
                    BindingId added = c.binding().id();
                    lt.put(added, rooted);   // the bound value is smaller than each root
                    walk(c.body(), group, paramNames, lt, eq, calls);
                    lt.remove(added);
                }
            }
            case Hir.LetIn li -> {
                walk(li.value(), group, paramNames, lt, eq, calls);
                Set<BindingId> smaller = strictSmaller(li.value(), lt, eq, paramNames);
                Set<BindingId> equal = eqRoots(li.value(), eq, paramNames);
                BindingId binder = li.binder().id();
                if (!smaller.isEmpty()) {
                    lt.put(binder, smaller);
                }
                if (!equal.isEmpty()) {
                    eq.put(binder, equal);
                }
                walk(li.body(), group, paramNames, lt, eq, calls);
                if (!smaller.isEmpty()) {
                    lt.remove(binder);
                }
                if (!equal.isEmpty()) {
                    eq.remove(binder);
                }
            }
            case Hir.Apply call -> {
                // Matched by the declaration it applies, and recorded at the address that member is
                // held, which is what the definitions are keyed by. The spelling is what a report
                // quotes and decides neither.
                String callee = group.calledAt(call);
                if (callee != null) {
                    List<ArgRelation> args = new ArrayList<>();
                    for (Hir.Expr arg : call.args()) {
                        args.add(new ArgRelation(strictSmaller(arg, lt, eq, paramNames),
                                rootParams(arg, lt, eq, paramNames)));
                    }
                    calls.add(new RecCall(callee, call, args));
                }
                Combinators.Written handed = Combinators.handedTo(call);
                for (Hir.Expr arg : call.args()) {
                    // The closure is asked by identity: a call may write one expression twice, and
                    // only the argument the operation applies is the one an element arrives in.
                    if (handed == null || arg != handed.step()) {
                        walk(arg, group, paramNames, lt, eq, calls);
                        continue;
                    }
                    // The step consumes the container argument; each value it is handed (a list
                    // element, a map's value, or an option's unwrapped payload) is a sub-term of that
                    // container, so if the container is (part of) a parameter, the value is a strictly
                    // smaller part of it. Bind the element parameter accordingly for the step body. An
                    // operation the library states no such thing of is treated as handing its closure
                    // nothing, which rejects a recursion rather than wrongly accepting one; a
                    // freshly-constructed container (`Some(p)`) roots at no parameter, so its payload
                    // is not credited as smaller either.
                    Set<BindingId> elemRoots = rootParams(handed.container(), lt, eq, paramNames);
                    BindingId element = handed.element().id();
                    if (!elemRoots.isEmpty()) {
                        lt.put(element, elemRoots);
                    }
                    walk(handed.step().body(), group, paramNames, lt, eq, calls);
                    if (!elemRoots.isEmpty()) {
                        lt.remove(element);
                    }
                }
            }
            default -> forEachChild(e, child -> walk(child, group, paramNames, lt, eq, calls));
        }
    }

    /** The parameters {@code e} is a (possibly-improper) descendant of — a parameter itself, an exact
     * alias of one (through {@code eq}), a field chain rooted at one, or a local already known to be
     * smaller than one. Used for a {@code match} scrutinee: unwrapping a case of such a value yields a
     * strictly smaller part. */
    private static Set<BindingId> rootParams(Hir.Expr e, Map<BindingId, Set<BindingId>> lt,
                                          Map<BindingId, Set<BindingId>> eq, Set<BindingId> paramNames) {
        return switch (e) {
            case Hir.Var.Denoting v when v.denotes() instanceof ValueName.Local local -> {
                Set<BindingId> s = new HashSet<>();
                if (paramNames.contains(local.id())) {
                    s.add(local.id());
                }
                s.addAll(lt.getOrDefault(local.id(), Set.of()));
                s.addAll(eq.getOrDefault(local.id(), Set.of()));
                yield s;
            }
            case Hir.FieldAccess fa -> rootParams(fa.target(), lt, eq, paramNames);
            default -> Set.of();
        };
    }

    /** The parameters {@code e} is a <em>strictly</em> smaller part of — a field access (a field is
     * strictly smaller than its target), or a local already known to be smaller. A bare parameter, or
     * an exact alias of one, is not strictly smaller than itself. */
    private static Set<BindingId> strictSmaller(Hir.Expr e, Map<BindingId, Set<BindingId>> lt,
                                             Map<BindingId, Set<BindingId>> eq, Set<BindingId> paramNames) {
        return switch (e) {
            case Hir.Var.Denoting v when v.denotes() instanceof ValueName.Local local ->
                    lt.getOrDefault(local.id(), Set.of());
            case Hir.FieldAccess fa -> rootParams(fa.target(), lt, eq, paramNames);
            default -> Set.of();
        };
    }

    /** The parameters {@code e} is <em>exactly equal</em> to — a bare parameter or an alias of one. A
     * field access is strictly smaller, not equal, so it is not here (it is in {@link #strictSmaller}). */
    private static Set<BindingId> eqRoots(Hir.Expr e, Map<BindingId, Set<BindingId>> eq,
                                          Set<BindingId> paramNames) {
        if (e instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local) {
            Set<BindingId> s = new HashSet<>();
            if (paramNames.contains(local.id())) {
                s.add(local.id());
            }
            s.addAll(eq.getOrDefault(local.id(), Set.of()));
            return Collections.unmodifiableSet(s);
        }
        return Set.of();
    }

    private static String backtickJoin(Set<String> names) {
        List<String> sorted = new ArrayList<>(names);
        java.util.Collections.sort(sorted);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append('`').append(sorted.get(i)).append('`');
        }
        return sb.toString();
    }

    /** Said at the helper's own name: `let` comes first, and a report anchored at the definition
     *  underlines the keyword rather than what it is about. */
    private static <M extends souther.compiler.diag.msg.Message & souther.compiler.diag.msg.Reported>
            CompileException error(Hir.FnDef h, M said) {
        return CompileException.of(Diagnostic.at(h.written().reportedAt()).say(said).build());
    }

    private static <M extends souther.compiler.diag.msg.Message & souther.compiler.diag.msg.Reported>
            CompileException error(Hir.Apply call, M said) {
        return CompileException.of(Diagnostic.at(call.appliedAt()).say(said).build());
    }

    // --- a direct-child visitor mirroring the one in HelperInliner/TypeChecker ---

    /** Applies {@code f} to every direct subexpression of {@code e}; the one exhaustive walk
     * lives on the AST, so a node kind added later cannot be skipped here unnoticed. */
    private static void forEachChild(Hir.Expr e, java.util.function.Consumer<Hir.Expr> f) {
        Hir.forEachChild(e, f);
    }
}
