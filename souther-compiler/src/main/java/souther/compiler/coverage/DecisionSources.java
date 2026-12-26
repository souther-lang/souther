package souther.compiler.coverage;

import souther.compiler.ast.Hir;
import souther.compiler.check.HelperEntry;
import souther.compiler.stdlib.Stdlib;
import souther.compiler.types.BindingId;
import souther.compiler.types.ReachName;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Who owns the rule a fork decides by, read off the declaration that wrote the fork.
 *
 * <p>A helper spliced into a body twice writes one fork, and covering its arms through the second
 * call site establishes nothing the first did not — so its copies are one thing to cover. That holds
 * while the helper decides for itself. It stops holding where the caller hands the decision in: the
 * arms of {@code List.filter} are decided by whatever rule this call site supplied, and two calls
 * supplying two rules are two rules, neither of them exercised by a row through the other.
 *
 * <p>Which of the two a fork is, is written in the declaration. A parameter of function type is the
 * caller handing in a rule; a parameter of any other type is the caller handing in data for the
 * declaration's own rule to read. {@code atLeast(18, x)} and {@code atLeast(65, y)} are one fork
 * deciding one way about two numbers, and {@code decide(b: Bool)} is one fork however many bodies
 * call it — the argument is not the rule.
 *
 * <p>So this is a fact about a declaration and not about a tree that ran. Worked out from the shape
 * of a condition after expansion instead, the two are not tellable apart at all: the argument has
 * been substituted in either case, and what is left is one expression that says nothing about who
 * decided. Keyed by {@link SourceConstructOrigin}, which the front end mints once per construct and every
 * copy carries.
 *
 * <p><b>What a condition rests on, and not what it applies.</b> A fork depending on a rule it was
 * handed need not apply it: the rule can be given a name and applied under that, or handed to
 * another helper whose answer the fork tests. Asked as "does this condition apply a function
 * parameter", both of those come back as the declaration deciding for itself, and the rules two call
 * sites supplied are counted as one — which is a rule nothing exercised reported as covered. So the
 * question is asked of the whole condition and followed through the bindings it reads and the
 * helpers it calls. Helpers are not recursive, so following them ends.
 */
public record DecisionSources(Map<SourceConstructOrigin, DecisionSource> byFork, boolean read) {

    /**
     * No reading was taken.
     *
     * <p>Told from a reading that was taken and found nothing, which is what a module with no forks
     * comes to. A caller handed this one has no declarations behind it and gets the answer that was
     * given before any of this was read: copies of a fork are one thing to cover. A caller handed a
     * reading that was taken gets refused where it holds no entry, because there the absence is the
     * bookkeeping having missed a fork rather than there being nothing to say.
     */
    public static final DecisionSources NONE = new DecisionSources(Map.of(), false);

    public DecisionSources(Map<SourceConstructOrigin, DecisionSource> byFork) {
        this(byFork, true);
    }

    public DecisionSources {
        byFork = Map.copyOf(byFork);
    }

    /**
     * Who decides at {@code fork}.
     *
     * <p>Refused where nothing was read about it. Both answers are written down, so having no
     * entry is not one of them: it says this reading never saw the fork, which is a fact about the
     * bookkeeping and not about the model. Answered {@code Own} instead, every copy of a fork the
     * caller decides would be counted as one — the very thing this exists to stop — and the day a
     * lowering makes a fork out of something new, it would go on being counted that way with
     * nothing saying so.
     */
    public DecisionSource at(SourceConstructOrigin fork) {
        DecisionSource said = byFork.get(fork);
        if (said == null && !read) {
            return DecisionSource.OWN;
        }
        if (said == null) {
            throw new IllegalStateException("no declaration this reading was handed wrote " + fork
                    + "; a fork the arms are counted at is one whose decision somebody owns, and"
                    + " answering that nobody does counts every copy of it as one");
        }
        return said;
    }

    /**
     * What {@code declarations} say about the forks they write, keyed the way a call reaches them.
     *
     * <p>Read in two passes because one declaration's forks can rest on another's answer. The first
     * settles which arguments each declaration answers out of ({@link AnswerDependencies}); the
     * second reads the forks with those summaries in hand, and projects them onto the parameters
     * that carry a rule.
     */
    public static DecisionSources of(
            Stdlib library,
            Map<ReachName.Declaration,
                    HelperEntry> reachable,
            Map<ReachName.Declaration, Hir.FnDef> own) {
        // Keyed by the reference a call reaches each by, which is what the forks below are looked
        // up by and what a call carries. Rendered into a string here, this would be a summary
        // joined to a call by a spelling, which is the join the reference exists to make
        // unnecessary.
        Map<ReachName.Declaration, Hir.FnDef> ofTheLibrary = new LinkedHashMap<>();
        Map<ReachName.Declaration, Hir.FnDef> declarations = new LinkedHashMap<>();
        reachable.forEach((reference, entry) ->
                (reference instanceof ReachName.OfLibrary ? ofTheLibrary : declarations)
                        .put(reference, entry.definition()));
        declarations.putAll(own);
        // The library first, as one part of the reading: it calls nothing a module writes, so what
        // its forks rest on is the same whatever reaches it.
        LibraryPart lower = LibraryPart.of(library, ofTheLibrary);
        AnswerDependencies answersOn = AnswerDependencies.of(declarations, lower.answersOn());
        Map<SourceConstructOrigin, DecisionSource> byFork = new LinkedHashMap<>(lower.byFork());
        declarations.forEach((declaration, fn) -> forks(declaration, fn, answersOn,
                each -> declarations.getOrDefault(each, ofTheLibrary.get(each)), byFork));
        return new DecisionSources(byFork);
    }

    /**
     * What the library's own declarations answer out of and say about the forks they write.
     *
     * <p>A function of the library and of nothing a module writes, since the library calls nothing
     * a module declares — and every module's table reaches every operation it writes, so every
     * reading of every module was reading the whole of it again. Kept once for a library that
     * every one of them reaches whole: the declarations handed over are the library's own
     * definitions and no others. A table reaching some of them, or other definitions under the
     * library's names, is read as it is.
     */
    private record LibraryPart(AnswerDependencies answersOn,
                               Map<SourceConstructOrigin, DecisionSource> byFork) {

        private static final Map<Stdlib, LibraryPart> KEPT =
                Collections.synchronizedMap(new WeakHashMap<>());

        LibraryPart {
            byFork = Collections.unmodifiableMap(new LinkedHashMap<>(byFork));
        }

        static LibraryPart of(Stdlib library, Map<ReachName.Declaration, Hir.FnDef> handed) {
            if (library == null || !isTheWhole(library, handed)) {
                return read(handed);
            }
            LibraryPart kept = KEPT.get(library);
            if (kept == null) {
                kept = read(handed);
                KEPT.put(library, kept);
            }
            return kept;
        }

        /** Whether {@code handed} is every definition {@code library} writes, each the very one
         *  it holds. */
        private static boolean isTheWhole(Stdlib library,
                                          Map<ReachName.Declaration, Hir.FnDef> handed) {
            Map<ValueName.Stdlib.Operation, Hir.FnDef> written = library.helpers();
            if (written.size() != handed.size()) {
                return false;
            }
            for (Map.Entry<ReachName.Declaration, Hir.FnDef> each : handed.entrySet()) {
                if (!(each.getKey() instanceof ReachName.OfLibrary(var operation))
                        || written.get(operation) != each.getValue()) {
                    return false;
                }
            }
            return true;
        }

        private static LibraryPart read(Map<ReachName.Declaration, Hir.FnDef> handed) {
            AnswerDependencies answersOn = AnswerDependencies.of(handed);
            Map<SourceConstructOrigin, DecisionSource> byFork = new LinkedHashMap<>();
            handed.forEach((declaration, fn) ->
                    forks(declaration, fn, answersOn, handed::get, byFork));
            return new LibraryPart(answersOn, byFork);
        }
    }

    private static void forks(ReachName.Declaration declaration,
                              Hir.FnDef fn, AnswerDependencies answersOn,
                              Function<ReachName.Declaration, Hir.FnDef> definitions,
                              Map<SourceConstructOrigin, DecisionSource> out) {
        if (!(fn.body() instanceof Hir.FnBody.Written written)) {
            return;
        }
        Set<BindingId> functions = new HashSet<>();
        usedAsFunctions(written.expr(), definitions, new HashMap<>(), NamedCallables.NONE,
                functions);
        forks(written.expr(), declaration, Rules.of(fn, functions), answersOn,
                new LinkedHashMap<>(), NamedCallables.NONE, Set.of(), out);
    }

    /**
     * Which bindings {@code e} uses as functions, into {@code functions}: one it applies, one it
     * hands to a parameter that is a function, and one it gives a name so used. A lambda's parameter
     * is written with no type, so its use is what says it carries a rule. The parameters of a lambda
     * a name holds go into {@code lambdas}.
     */
    private static void usedAsFunctions(Hir.Expr e,
                                        Function<ReachName.Declaration, Hir.FnDef> definitions,
                                        Map<BindingId, List<Hir.Binder>> lambdas,
                                        NamedCallables named, Set<BindingId> functions) {
        if (e instanceof Hir.LetIn let) {
            // The value before the body, which is where what it holds is applied.
            usedAsFunctions(let.value(), definitions, lambdas, named, functions);
            if (let.value() instanceof Hir.Block held) {
                lambdas.put(let.binder().binding(), held.params());
            }
            usedAsFunctions(let.body(), definitions, lambdas,
                    named.and(let.binder().binding(), let.value()), functions);
            if (functions.contains(let.binder().binding())) {
                local(let.value()).ifPresent(functions::add);
            }
            return;
        }
        Hir.forEachChild(e,
                child -> usedAsFunctions(child, definitions, lambdas, named, functions));
        if (e instanceof Hir.Apply call) {
            local(call.function()).ifPresent(functions::add);
            for (int i = 0; i < call.args().size(); i++) {
                if (takesAFunction(call.function(), i, definitions, lambdas, named, functions)) {
                    local(call.args().get(i)).ifPresent(functions::add);
                }
            }
        }
    }

    /** Whether what {@code applied} names takes a function at {@code slot}. */
    private static boolean takesAFunction(Hir.Expr applied, int slot,
                                          Function<ReachName.Declaration, Hir.FnDef> definitions,
                                          Map<BindingId, List<Hir.Binder>> lambdas,
                                          NamedCallables named, Set<BindingId> functions) {
        if (!(applied instanceof Hir.Var.Denoting callee)) {
            return false;
        }
        List<Hir.Binder> lambda = local(callee).map(lambdas::get).orElse(null);
        if (lambda != null) {
            return slot < lambda.size() && functions.contains(lambda.get(slot).binding());
        }
        ReachName.Declaration reached = named.reached(callee);
        Hir.FnDef fn = reached == null ? null : definitions.apply(reached);
        return fn != null && slot < fn.params().size() && carriesARule(fn.params().get(slot));
    }

    private static Optional<BindingId> local(Hir.Expr e) {
        return e instanceof Hir.Var.Denoting read && read.denotes() instanceof ValueName.Local local
                ? Optional.of(local.id()) : Optional.empty();
    }

    /** Whether {@code param} is one of function type. What the caller hands to it is the rule the
     *  body decides by; what it hands to any other is what that rule reads. */
    private static boolean carriesARule(Hir.FnParam param) {
        return param.type() != null && param.type().asFn() != null;
    }

    /**
     * Every fork {@code e} writes, under the names in force where each of them stands.
     *
     * <p>Carried down rather than taken again at the fork. A rule bound to a name a line above the
     * fork that reads it is in force there and nowhere in the condition, so a reading that started
     * afresh at each fork found the name and not what it stands for — and called a fork the caller
     * decides the declaration's own.
     *
     * <p>{@code verdicts} are the names in force that stand for nothing but what the rules
     * answered, which a condition reading one is settled by the same as one applying the rule.
     */
    private static void forks(Hir.Expr e,
                              ReachName.Declaration declaration, Rules rules,
                              AnswerDependencies answersOn, Map<BindingId, Set<Integer>> bound,
                              NamedCallables named, Set<BindingId> verdicts,
                              Map<SourceConstructOrigin, DecisionSource> out) {
        switch (e) {
            case Hir.If iff -> said(iff.origin(), iff.cond(), declaration, rules, answersOn, bound,
                    named, verdicts, out);
            // Every construct that bears arms, and by what settles which arm is taken. A `match`
            // decides by its subject as an `if` decides by its condition, and a construction that
            // may fail by the value it is given — so a rule the caller supplied reaches all three
            // the same way. Left out, the arms of a `match` over a rule the caller wrote were one
            // obligation however many rules were handed in.
            case Hir.Match match -> said(match.origin(), match.scrutinee(), declaration, rules,
                    answersOn, bound, named, verdicts, out);
            case Hir.IfConstructed made -> said(made.origin(), made.construct(), declaration, rules,
                    answersOn, bound, named, verdicts, out);
            // The guards of a comprehension are forks of the lowering rather than of the source, and
            // the lowering runs after the rule has been substituted in. Read here, where the rule is
            // still a parameter: read afterwards, a guard resting on a rule the caller supplied is a
            // fork nothing wrote and every copy of it is counted as one.
            case Hir.ListComp comp -> {
                for (int i = 0; i < comp.guards().size(); i++) {
                    said(comp.forkOfGuard(i), comp.guards().get(i), declaration, rules,
                            answersOn, bound, named, verdicts, out);
                }
            }
            case Hir.LetIn let when let.binder() != null && let.binder().binding() != null -> {
                Set<Integer> holds = new LinkedHashSet<>();
                rules.restsOn(let.value(), answersOn, bound, named, holds);
                forks(let.value(), declaration, rules, answersOn, bound, named, verdicts, out);
                Map<BindingId, Set<Integer>> wider = new LinkedHashMap<>(bound);
                wider.put(let.binder().binding(), holds);
                Set<BindingId> widerVerdicts = verdicts;
                if (rules.isTheirVerdict(let.value(), verdicts)) {
                    widerVerdicts = new LinkedHashSet<>(verdicts);
                    widerVerdicts.add(let.binder().binding());
                }
                forks(let.body(), declaration, rules, answersOn, wider,
                        named.and(let.binder().binding(), let.value()), widerVerdicts, out);
                return;
            }
            case Hir.Block lambda -> {
                forks(lambda.body(), declaration, rules.within(lambda), answersOn, bound, named,
                        verdicts, out);
                return;
            }
            default -> { }
        }
        Hir.forEachChild(e,
                child -> forks(child, declaration, rules, answersOn, bound, named, verdicts, out));
    }

    private static void said(SourceConstructOrigin fork, Hir.Expr cond,
                             ReachName.Declaration declaration, Rules rules,
                             AnswerDependencies answersOn,
                             Map<BindingId, Set<Integer>> bound, NamedCallables named,
                             Set<BindingId> verdicts,
                             Map<SourceConstructOrigin, DecisionSource> out) {
        Set<Integer> on = new LinkedHashSet<>();
        rules.restsOn(cond, answersOn, bound, named, on);
        out.putIfAbsent(fork, on.isEmpty() ? DecisionSource.OWN
                : on.contains(Rules.OF_A_LAMBDA) ? DecisionSource.HANDED_TO_A_LAMBDA
                : new DecisionSource.Supplied(declaration, rules.inTheOrderDeclared(on),
                        rules.isTheirVerdict(cond, verdicts)));
    }

    /**
     * The rules one declaration was handed: its function parameters, by binding to the slot each
     * stands at among all the parameters, and the names of all the parameters by slot. Inside a
     * lambda, those of its parameters its declaration uses as {@code functions} are rules too, and
     * stand at {@link #OF_A_LAMBDA}, which is no slot of the declaration's.
     */
    private record Rules(Map<BindingId, Integer> byBinding, List<String> inOrder,
                         Set<BindingId> functions) {

        static final int OF_A_LAMBDA = -1;

        Rules within(Hir.Block lambda) {
            Map<BindingId, Integer> wider = new LinkedHashMap<>(byBinding);
            lambda.params().stream().map(Hir.Binder::binding).filter(functions::contains)
                    .forEach(each -> wider.put(each, OF_A_LAMBDA));
            return new Rules(wider, inOrder, functions);
        }

        /** The parameters at {@code slots}, named, in the order the declaration names them. */
        List<String> inTheOrderDeclared(Set<Integer> slots) {
            List<String> out = new ArrayList<>();
            for (int slot = 0; slot < inOrder.size(); slot++) {
                if (slots.contains(slot)) {
                    out.add(inOrder.get(slot));
                }
            }
            return out;
        }

        static Rules of(Hir.FnDef fn, Set<BindingId> functions) {
            Map<BindingId, Integer> byBinding = new LinkedHashMap<>();
            List<String> inOrder = new ArrayList<>();
            for (int slot = 0; slot < fn.params().size(); slot++) {
                Hir.FnParam param = fn.params().get(slot);
                inOrder.add(param.name());
                if (carriesARule(param) && param.binder() != null && param.binder().binding() != null) {
                    byBinding.put(param.binder().binding(), slot);
                }
            }
            return new Rules(byBinding, inOrder, functions);
        }

        /**
         * Whether the truth of {@code e} is nothing but what the rules answered: a call of one of
         * them, a name that stands for one ({@code verdicts}), or such truths joined by
         * {@code &&} and {@code ||}.
         *
         * <p>Anything else in the condition — a lookup in what the declaration has gathered, a
         * count, a comparison, a helper's answer — is the declaration's own, and the fork is
         * decided by that with a rule feeding it. Asked narrowly on purpose: a condition this
         * cannot read as the rules' verdict is left to the declaration, which owes no row, so a
         * form this does not know is one that stops owing a row and never one that starts.
         */
        boolean isTheirVerdict(Hir.Expr e, Set<BindingId> verdicts) {
            return switch (e) {
                case Hir.Apply call when call.function() instanceof Hir.Var.Denoting callee
                        && callee.denotes() instanceof ValueName.Local local ->
                        byBinding.containsKey(local.id());
                case Hir.Var.Denoting read when read.denotes() instanceof ValueName.Local local ->
                        verdicts.contains(local.id());
                case Hir.Binary joined when joined.op().joinsTwoConditions() ->
                        isTheirVerdict(joined.left(), verdicts)
                                && isTheirVerdict(joined.right(), verdicts);
                default -> false;
            };
        }

        /**
         * The slots of these rules the value of {@code e} rests on.
         *
         * <p>Three ways a value can rest on one, and a reading short of all three calls a call
         * site's rule the declaration's own. It applies it; or it reads a name the rule was bound
         * to, which is followed; or it hands the rule to a helper whose answer it uses, which is
         * followed through that helper's own summary. All three are
         * {@link AnswerDependencies#dependsOn}, read over the parameters that carry a rule.
         */
        void restsOn(Hir.Expr e, AnswerDependencies answersOn,
                     Map<BindingId, Set<Integer>> bound, NamedCallables named, Set<Integer> out) {
            AnswerDependencies.dependsOn(e, byBinding, answersOn::of, bound, named, out);
        }
    }
}
