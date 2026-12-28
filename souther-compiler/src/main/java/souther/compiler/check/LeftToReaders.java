package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * What in a definition is of a type that what reads the definition may have a say in.
 *
 * <p>A reader says what the functions the definition answers are given, and what the definition's own
 * parameters are where it leaves their types open. That is carried on from an expression to what
 * takes its type from it ({@link #typedBy}): to a name bound to it, to a function applied to it,
 * and to what that function answers in turn. What none of this reaches is of the type the
 * definition gives it, whoever reads that, and so is what is wrong with it.
 *
 * <p>It is carried no further than a type that is written. What stands where one is written is of
 * that type whatever is given to it, so a function handed over there is given what is written and
 * nothing of what is given to it from there. A signature carries it by the variables it writes at
 * more than one position, and by nothing else. Where nothing says what a function takes, what it
 * answers and what it is handed may each be reached by any of what it is given.
 */
final class LeftToReaders {

    /** What a reader has a function given. One applied is given what it takes, and what it answers
     *  is given nothing until that is applied too. */
    private enum Given { NOTHING, WHAT_IT_TAKES, AND_WHAT_IT_ANSWERS_TOO }

    private final Definition definition;
    private final Hir.Expr body;
    private final Set<BindingId> names;
    /** What a reader has the function each name is given, where that is anything. */
    private final Map<BindingId, Given> given = new HashMap<>();
    /** The parts of the body found to be of a type a reader has a say in. */
    private final Set<Hir.Expr> of = Collections.newSetFromMap(new IdentityHashMap<>());
    /** What each name bound in the body holds, where no type is written on it. */
    private final Map<BindingId, Hir.Expr> holding = new HashMap<>();
    /** The type written on each name bound in the body that has one. */
    private final Map<BindingId, Type> writtenOn = new HashMap<>();
    /** What {@linkplain #written(Hir.Expr) says the type} of what each of those asked of holds. */
    private final Map<BindingId, Optional<Type>> writtenHeld = new HashMap<>();
    /** The lambdas each of those asked of may be, or none where it may be anything else. */
    private final Map<BindingId, Set<Hir.Block>> lambdasHeld = new HashMap<>();
    /** What was {@linkplain #given(Hir.Expr, Given) said} of each part. */
    private final Map<Hir.Expr, Given> saidOf = new IdentityHashMap<>();
    private final Function<Hir.Expr, BindingId> functionNamedBy;

    private LeftToReaders(Definition definition, Set<BindingId> names,
                          Function<Hir.Expr, BindingId> functionNamedBy) {
        this.definition = definition;
        this.body = definition.body();
        this.names = names;
        this.functionNamedBy = functionNamedBy;
    }

    /** A definition as its readers find it: its {@code body}, those of its parameters whose types it
     *  leaves {@code open}, and the type {@code declared} of what is named in the body and bound
     *  outside it, or null where nothing declares one. */
    record Definition(Hir.Expr body, Set<BindingId> open,
                      Function<Hir.Var.Denoting, Type> declared) {
        Definition {
            open = Set.copyOf(open);
        }
    }

    /**
     * What is left to readers of {@code definition}, the names in {@code unknown} being so for
     * nothing in it saying their type.
     *
     * @param functionNamedBy the binding of the function an expression names or applies one to
     *                        come to, or null where it does neither
     */
    static LeftToReaders in(Definition definition, Set<BindingId> unknown,
                            Function<Hir.Expr, BindingId> functionNamedBy) {
        Hir.Expr body = definition.body();
        LeftToReaders reaching =
                new LeftToReaders(definition, new HashSet<>(unknown), functionNamedBy);
        reaching.holdings(body);
        reaching.names.addAll(definition.open());
        reaching.given(body, Given.AND_WHAT_IT_ANSWERS_TOO);
        int before;
        do {
            before = reaching.found();
            reaching.reaches(body);
        } while (reaching.found() > before);
        return reaching;
    }

    /** How much was found so far, which only grows. */
    private int found() {
        return names.size() + of.size() + given.values().stream().mapToInt(Given::ordinal).sum();
    }

    private void holdings(Hir.Expr e) {
        if (e instanceof Hir.LetIn li) {
            if (li.annotation() == null) {
                holding.put(li.binder().id(), li.value());
            } else {
                writtenOn.put(li.binder().id(), TypeOps.resolveParamType(li.annotation()));
            }
        }
        if (e instanceof Hir.Expansion ex) {
            ex.bound().stream().filter(LeftToReaders::isWritten).forEach(each ->
                    writtenOn.put(each.binder().id(),
                            TypeOps.resolveParamType(each.declaredType())));
        }
        Hir.forEachChild(e, this::holdings);
    }

    /** Whether the parameter {@code bound} fills is declared of a type with no variable in it. */
    private static boolean isWritten(Hir.Bound bound) {
        return bound.declaredType() != null
                && variablesIn(TypeOps.resolveParamType(bound.declaredType())).isEmpty();
    }

    private static Set<Type> variablesIn(Type type) {
        Set<Type> variables = new HashSet<>();
        Type.mentions(type, each -> {
            if (each instanceof Type.Open) {
                variables.add(each);
            }
            return false;   // a collector, not a test: every position is visited
        });
        return Collections.unmodifiableSet(variables);
    }

    /** The type written of {@code e} where it is a name or an application of what has one, or null.
     *  What an application answers is left out where its signature has a variable say it. */
    private Type written(Hir.Expr e) {
        if (e instanceof Hir.Apply call) {
            return (written(call.function()) instanceof Type.FnOf function
                    && variablesIn(function.result()).isEmpty()) ? function.result() : null;
        }
        if (!(e instanceof Hir.Var.Denoting name)) {
            return null;
        }
        if (!(name.denotes() instanceof ValueName.Local local)) {
            return definition.declared().apply(name);
        }
        BindingId binding = local.id();
        if (definition.open().contains(binding) || writtenOn.containsKey(binding)) {
            return writtenOn.get(binding);
        }
        Hir.Expr held = holding.get(binding);
        if (held == null) {
            return definition.declared().apply(name);
        }
        Optional<Type> before = writtenHeld.get(binding);
        if (before == null) {
            before = Optional.ofNullable(written(held));
            writtenHeld.put(binding, before);
        }
        return before.orElse(null);
    }

    /** Whether a reader may say what the function {@code function} binds takes: something it says is
     *  given to that function. That it is of a type a reader has a say in is not enough, which one
     *  is for what its body names. */
    boolean mayBeGiven(BindingId function) {
        return given(function) != Given.NOTHING;
    }

    /** The names bound in the body that are left to its readers. */
    Set<BindingId> names() {
        return Collections.unmodifiableSet(names);
    }

    /**
     * Whether the type of {@code at}, a part of the body, is settled in it: neither it nor what it
     * stands in is reached. What that stands in ends where a value is bound, at which nothing but
     * the binding says a type. What the definition answers itself is a reader's to say. A binding
     * is what it binds: what is said of the body it is in force over is said of that body.
     */
    boolean settled(Hir.Expr at) {
        Deque<Hir.Expr> around = new ArrayDeque<>();
        if (!pathTo(at instanceof Hir.LetIn li ? li.value() : at, body, around)) {
            return false;
        }
        Hir.Expr inside = null;
        for (Hir.Expr each : around) {   // the innermost first
            if (each instanceof Hir.LetIn li && inside == li.value()) {
                return true;
            }
            boolean onlyBindsOver = each instanceof Hir.LetIn && inside != null;
            if (!onlyBindsOver && (of.contains(each) || holdsOneReached(each))) {
                return false;
            }
            inside = each;
        }
        return false;
    }

    /** Whether a part of {@code e} is of a type a reader has a say in. An application may be refused
     *  for one that what it answers is not of. */
    private boolean holdsOneReached(Hir.Expr e) {
        boolean[] one = {false};
        Hir.forEachChild(e, child -> one[0] |= of.contains(child));
        return one[0];
    }

    /** Puts {@code at} and all that it stands in, up to {@code in}, on {@code around}, the innermost
     *  first, and answers whether it stands there. */
    private static boolean pathTo(Hir.Expr at, Hir.Expr in, Deque<Hir.Expr> around) {
        if (at == in) {
            around.addLast(in);
            return true;
        }
        List<Hir.Expr> children = new ArrayList<>();
        Hir.forEachChild(in, children::add);
        for (Hir.Expr child : children) {
            if (pathTo(at, child, around)) {
                around.addLast(in);
                return true;
            }
        }
        return false;
    }

    /** Whether {@code e} holds a name reached so far, noting each name bound in it that is reached
     *  for that. */
    private boolean reaches(Hir.Expr e) {
        Hir.forEachChild(e, this::reaches);
        boolean is = isOfWhatItHolds(e) || (e instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local && names.contains(local.id()))
                || (functionNamedBy.apply(e) instanceof BindingId named && names.contains(named));
        if (is) {
            of.add(e);
        }
        return is;
    }

    /** Notes what {@code e} has reached in turn, and answers whether it is of what is reached for
     *  holding what is. */
    private boolean isOfWhatItHolds(Hir.Expr e) {
        if (e instanceof Hir.Apply call) {
            return applied(call);
        }
        if (e instanceof Hir.LetIn li && li.annotation() == null) {
            BindingId binding = li.binder().id();
            if (of.contains(li.value())) {
                names.add(binding);
            }
            if (names.contains(binding) || given(binding) != Given.NOTHING) {
                given(li.value(), given(binding));
            }
        }
        if (e instanceof Hir.Match match && of.contains(match.scrutinee())) {
            match.cases().stream().filter(each -> !bindsWhatItNames(each))
                    .map(Hir.Case::binding).forEach(this::bound);
        }
        if (e instanceof Hir.Expansion ex) {
            ex.bound().stream().filter(each -> !isWritten(each)).forEach(each -> {
                if (of.contains(each.value())) {
                    bound(each.binder());
                }
                given(each.value(), given(each.binder().id()));
            });
        }
        List<Hir.Expr> says = typedBy(e);
        if (says.stream().noneMatch(of::contains)) {
            return false;
        }
        if (!(e instanceof Hir.LetIn) && !(e instanceof Hir.Block)) {
            // Beside what is reached it may be of a type that says. It is given nothing by standing
            // there.
            says.forEach(each -> given(each, Given.NOTHING));
        }
        return true;
    }

    /** Whether what {@code arm} binds is of the one type it names, whatever that is a case of. */
    private static boolean bindsWhatItNames(Hir.Case arm) {
        return arm.caseTypes().size() == 1
                && arm.caseTypes().getFirst() instanceof Hir.Name.Denoting named
                && named.type() instanceof TypeSymbol.AtModule;
    }

    /** The parts of {@code e}, which is no application, that its type comes of. What is compared or
     *  chosen by says nothing of it, and what is built is of the type it is built as. */
    private static List<Hir.Expr> typedBy(Hir.Expr e) {
        return switch (e) {
            case Hir.If _, Hir.IfConstructed _, Hir.Match _, Hir.LetIn _ -> Elaborator.answeredBy(e);
            case Hir.Expansion ex -> (ex.declaredReturn() != null
                    && variablesIn(TypeOps.resolveParamType(ex.declaredReturn())).isEmpty())
                    ? List.of() : List.of(ex.body());
            case Hir.ListComp comp -> List.of(comp.element());
            case Hir.NewData _ -> List.of();
            case Hir.Binary two when two.op().compares() || two.op().joinsTwoConditions() ->
                    List.of();
            default -> {
                List<Hir.Expr> parts = new ArrayList<>();
                Hir.forEachChild(e, parts::add);
                yield Collections.unmodifiableList(parts);
            }
        };
    }

    /** The same of {@code call}, by what is written of what it applies, or else by its body where
     *  that is in hand. */
    private boolean applied(Hir.Apply call) {
        if (written(call.function()) instanceof Type.FnOf function) {
            return applied(call, function);
        }
        Set<Hir.Block> lambdas = lambdasOf(call.function());
        if (!lambdas.isEmpty()) {
            applied(call, lambdas);
            return lambdas.stream().anyMatch(each -> of.contains(each.body()));
        }
        if (!of.contains(call.function()) && call.args().stream().noneMatch(of::contains)) {
            return false;
        }
        // Nothing says what it does with what it is given, and it may give a function it is handed
        // anything.
        given(call.function(), Given.WHAT_IT_TAKES);
        call.args().forEach(each -> given(each, Given.AND_WHAT_IT_ANSWERS_TOO));
        return true;
    }

    /** The same of {@code call}, of what is written as {@code function}. A variable is what every
     *  argument written with it says, and what a function taking it answers may come of it. */
    private boolean applied(Hir.Apply call, Type.FnOf function) {
        List<Type> takes = function.params();
        Set<Type> reached = new HashSet<>();
        int before;
        do {
            before = reached.size();
            for (int i = 0; i < Math.min(takes.size(), call.args().size()); i++) {
                if (of.contains(call.args().get(i))) {
                    reached.addAll(variablesIn(takes.get(i)));
                }
                if (takes.get(i) instanceof Type.FnOf handed && isGiven(handed, reached)) {
                    reached.addAll(variablesIn(handed.result()));
                }
            }
        } while (reached.size() > before);
        for (int i = 0; i < Math.min(takes.size(), call.args().size()); i++) {
            if (!Collections.disjoint(variablesIn(takes.get(i)), reached)) {
                given(call.args().get(i),
                        (takes.get(i) instanceof Type.FnOf handed && !isGiven(handed, reached))
                                ? Given.NOTHING : Given.AND_WHAT_IT_ANSWERS_TOO);
            }
        }
        return !Collections.disjoint(variablesIn(function.result()), reached);
    }

    /** Whether one written as {@code function} is given what one of {@code reached} is, or answers
     *  one that is. */
    private static boolean isGiven(Type.FnOf function, Set<Type> reached) {
        return function.params().stream()
                        .anyMatch(each -> !Collections.disjoint(variablesIn(each), reached))
                || (function.result() instanceof Type.FnOf inner && isGiven(inner, reached));
    }

    /** Notes what {@code call}, of what is one of {@code lambdas}, gives that and what it hands
     *  over: each parameter is of what its argument is, and a function handed over is given what
     *  the body gives the parameter. */
    private void applied(Hir.Apply call, Set<Hir.Block> lambdas) {
        for (int i = 0; i < call.args().size(); i++) {
            Hir.Expr arg = call.args().get(i);
            boolean isReached = of.contains(arg);
            if (isReached && functionNamedBy.apply(call.function()) instanceof BindingId function) {
                names.add(function);
                raise(function, Given.WHAT_IT_TAKES);
            }
            for (Hir.Block lambda : lambdas) {
                if (i < lambda.params().size()) {
                    Hir.Binder takes = lambda.params().get(i);
                    if (isReached) {
                        bound(takes);
                    }
                    if (given(takes.id()) != Given.NOTHING) {
                        given(arg, given(takes.id()));
                    }
                }
            }
        }
    }

    private void bound(Hir.Binder binder) {
        if (binder != null) {
            names.add(binder.id());
        }
    }

    /** Says that the type of the function {@code e} is, where it is one, is reached, and that a
     *  reader has it given {@code what}. Said of one part again, that says nothing more. */
    private void given(Hir.Expr e, Given what) {
        Given before = saidOf.get(e);
        if (before != null && before.compareTo(what) >= 0) {
            return;
        }
        saidOf.put(e, what);
        BindingId function = functionNamedBy.apply(e);
        if (function != null) {
            names.add(function);
            raise(function, what);
        } else if (e instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local) {
            raise(local.id(), what);
        } else if (e instanceof Hir.Apply call && what != Given.NOTHING) {
            // What it applies is given nothing by that, only what that answers is.
            Set<Hir.Block> lambdas = lambdasOf(call.function());
            lambdas.forEach(each -> given(each.body(), what));
            if (lambdas.isEmpty() && call.function() instanceof Hir.Var.Denoting v
                    && v.denotes() instanceof ValueName.Local local) {
                raise(local.id(), Given.AND_WHAT_IT_ANSWERS_TOO);
            }
        }
        if (e instanceof Hir.Block block && what != Given.NOTHING) {
            block.params().forEach(this::bound);
            if (what == Given.AND_WHAT_IT_ANSWERS_TOO) {
                given(block.body(), what);
            }
        }
        Elaborator.answeredBy(e).forEach(each -> given(each, what));
    }

    private void raise(BindingId name, Given what) {
        if (what.compareTo(given(name)) > 0) {
            given.put(name, what);
        }
    }

    private Given given(BindingId name) {
        return given.getOrDefault(name, Given.NOTHING);
    }

    /** The lambdas that {@code e} may be, or none where it may be anything else. */
    private Set<Hir.Block> lambdasOf(Hir.Expr e) {
        if (e instanceof Hir.Block block) {
            return Collections.singleton(block);
        }
        BindingId function = functionNamedBy.apply(e);
        if (function == null && e instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local) {
            function = local.id();
        }
        if (function == null) {
            return lambdasOf(Elaborator.answeredBy(e));
        }
        Set<Hir.Block> held = lambdasHeld.get(function);
        if (held == null) {
            Hir.Expr value = holding.get(function);
            held = value == null ? Set.of() : lambdasOf(value);
            lambdasHeld.put(function, held);
        }
        return held;
    }

    private Set<Hir.Block> lambdasOf(List<Hir.Expr> oneOf) {
        Set<Hir.Block> all = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Hir.Expr each : oneOf) {
            Set<Hir.Block> lambdas = lambdasOf(each);
            if (lambdas.isEmpty()) {
                return Set.of();
            }
            all.addAll(lambdas);
        }
        return Collections.unmodifiableSet(all);
    }
}
