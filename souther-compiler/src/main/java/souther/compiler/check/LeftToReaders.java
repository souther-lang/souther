package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BinOp;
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
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Stream;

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
    private final Function<Hir.Expr, Type> cameTo;

    private LeftToReaders(Definition definition, Set<BindingId> names,
                          Function<Hir.Expr, BindingId> functionNamedBy,
                          Function<Hir.Expr, Type> cameTo) {
        this.definition = definition;
        this.body = definition.body();
        this.names = names;
        this.functionNamedBy = functionNamedBy;
        this.cameTo = cameTo;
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
     * @param cameTo the type each part of the definition was found to be of, {@link Type#NEVER}
     *               where nothing is known of it
     */
    static LeftToReaders in(Definition definition, Set<BindingId> unknown,
                            Function<Hir.Expr, BindingId> functionNamedBy,
                            Function<Hir.Expr, Type> cameTo) {
        Hir.Expr body = definition.body();
        LeftToReaders reaching = new LeftToReaders(definition, new HashSet<>(unknown),
                functionNamedBy, cameTo);
        reaching.holdings(body);
        reaching.names.addAll(definition.open());
        reaching.given(body, Given.AND_WHAT_IT_ANSWERS_TOO);
        reaching.expects(body);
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

    /** Whether what a reader says is given to {@code function} and to nothing that it answers. */
    boolean isGivenOnlyWhatItTakes(BindingId function) {
        return given(function) == Given.WHAT_IT_TAKES;
    }

    /** The names bound in the body that are left to its readers. */
    Set<BindingId> names() {
        return Collections.unmodifiableSet(names);
    }

    /**
     * Whether {@code at}, a part of the body, reads as it does whatever a reader says. A reader has
     * a say in that by the parts of it that are reached, and by what is expected where it stands,
     * which comes from what the definition answers down to the first part that is given none of what
     * is expected around it ({@link #handsOn}) or reads the same whatever that is
     * ({@link #readsAsItIs}). A binding is what it binds: what is said of the body it is in force
     * over is said of that body.
     *
     * @param read what each part of {@code at} read before it was refused came to. One that came to
     *             no type did for something refused ahead of it: where that is settled it is what
     *             is wrong, and where it is not, neither is {@code at}
     */
    boolean settled(Hir.Expr at, Map<Hir.Expr, Type> read) {
        if (isRefusedForItsParts(at, read)) {
            return true;
        }
        if (read.entrySet().stream().anyMatch(each -> isOfNoType(each.getValue())
                && mayRefuse(at, each.getKey()))) {
            return false;
        }
        Deque<Hir.Expr> around = new ArrayDeque<>();
        if (!pathTo(at instanceof Hir.LetIn li ? li.value() : at, body, around)) {
            return false;
        }
        Hir.Expr inside = null;
        for (Hir.Expr each : around) {   // the innermost first
            if (inside != null && (readsAsItIs(inside) || !handsOn(each, inside))) {
                return true;
            }
            boolean onlyBindsOver = each instanceof Hir.LetIn && inside != null;
            if (!onlyBindsOver && (of.contains(each) || mayBeRefusedForOneReached(each))) {
                return false;
            }
            inside = each;
        }
        return inside != null && readsAsItIs(inside);
    }

    /** Whether what the parts of {@code at} come to is enough to refuse it, wherever it stands. A
     *  choice is, where the branches of it that were {@code read} agree: what is expected of one is
     *  asked only of what they come to together. So is what is given an argument, or joined to a
     *  value, of a form it never takes. */
    private boolean isRefusedForItsParts(Hir.Expr at, Map<Hir.Expr, Type> read) {
        return switch (at) {
            case Hir.If _, Hir.IfConstructed _, Hir.Match _, Hir.ListComp _ -> !read.isEmpty()
                    && read.entrySet().stream().noneMatch(each -> of.contains(each.getKey())
                            || isOfNoType(each.getValue()))
                    && read.entrySet().stream().filter(each -> handsOn(at, each.getKey()))
                            .map(Map.Entry::getValue).distinct().count() <= 1;
            case Hir.Apply call -> call.args().stream()
                    .anyMatch(each -> neverTakes(takenAt(call, each), comesTo(each)));
            case Hir.Expansion ex -> ex.bound().stream()
                    .anyMatch(each -> each.declaredType() != null
                            && neverTakes(TypeOps.resolveParamType(each.declaredType()),
                                    comesTo(each.value())));
            case Hir.Binary two when isOfItsOperands(two) -> {
                Type left = comesTo(two.left());
                Type right = comesTo(two.right());
                yield neverTakes(left, right) || Stream.of(left, right)
                        .anyMatch(each -> each instanceof Type.Prim && each != Type.STRING);
            }
            default -> false;
        };
    }

    /** What {@code e} was found to be of, {@link Type#NEVER} where a reader has a say in that. A
     *  lambda is of what its body is, and not of what it takes. */
    private Type comesTo(Hir.Expr e) {
        if (of.contains(e)) {
            return Type.NEVER;
        }
        return e instanceof Hir.Block lambda
                ? Type.fn(Collections.nCopies(lambda.params().size(), Type.NEVER),
                        comesTo(lambda.body()))
                : cameTo.apply(e);
    }

    /** Whether one written as {@code takes}, or null where nothing says, takes nothing of the form
     *  {@code is} has, whatever its variables stand for. What a declared name takes is not asked. */
    private static boolean neverTakes(Type takes, Type is) {
        return switch (takes) {
            case Type.Prim prim when is instanceof Type.Prim -> !prim.equals(is);
            case Type.FnOf function when is instanceof Type.FnOf given ->
                    neverTakes(function.result(), given.result());
            case Type.ListOf list when is instanceof Type.ListOf given ->
                    neverTakes(list.element(), given.element());
            case Type.Prim _ -> is instanceof Type.Compound;
            case Type.Compound _ -> is instanceof Type.Prim
                    || (is instanceof Type.Compound && takes.getClass() != is.getClass());
            case null, default -> false;
        };
    }

    private static boolean isOfNoType(Type type) {
        return Type.mentions(type, t -> t instanceof Type.Never);
    }

    /** Whether a part of {@code e} is of a type a reader has a say in, which {@code e} may be refused
     *  for though what it answers is not of that. One that nothing is known of yet fits where a type
     *  is stated, and is not why {@code e} is refused there. */
    private boolean mayBeRefusedForOneReached(Hir.Expr e) {
        boolean[] one = {false};
        Hir.forEachChild(e, child -> one[0] |= of.contains(child) && mayRefuse(e, child));
        return one[0];
    }

    /** Whether {@code e} may be refused for what {@code part} of it is, not known here. */
    private boolean mayRefuse(Hir.Expr e, Hir.Expr part) {
        return !(cameTo.apply(part) instanceof Type.Never && isOfAStatedType(e, part));
    }

    /** Whether {@code e} states the type of {@code part} where that stands in it. */
    private boolean isOfAStatedType(Hir.Expr e, Hir.Expr part) {
        return switch (e) {
            case Hir.Binary two -> two.op().joinsTwoConditions();
            case Hir.NewData _ -> true;
            case Hir.Apply call -> takenAt(call, part) instanceof Type takes
                    && variablesIn(takes).isEmpty();
            default -> false;
        };
    }

    /** What the parameter that {@code part} is given to is written as, or null where {@code part} is
     *  no argument of {@code call} or nothing written says. */
    private Type takenAt(Hir.Apply call, Hir.Expr part) {
        if (!(written(call.function()) instanceof Type.FnOf function)) {
            return null;
        }
        int at = 0;
        while (at < call.args().size() && call.args().get(at) != part) {
            at++;
        }
        return at < Math.min(call.args().size(), function.params().size())
                ? function.params().get(at) : null;
    }

    /** Whether {@code e} is read the same whatever is expected of it. What is expected of an
     *  application is asked only where a function it is handed may leave its answer open. What
     *  applying a name comes to is what the name is written as or, where it holds no function its
     *  uses say the type of, what it holds. */
    private boolean readsAsItIs(Hir.Expr e) {
        return switch (e) {
            case Hir.Binary two -> !isOfItsOperands(two);
            case Hir.Apply call -> written(call.function()) instanceof Type.FnOf function
                    ? variablesIn(function.result()).isEmpty()
                            || function.params().stream().noneMatch(Type.FnOf.class::isInstance)
                    : call.function() instanceof Hir.Var.Denoting name
                            && name.denotes() instanceof ValueName.Local
                            && functionNamedBy.apply(name) == null;
            case Hir.Expansion ex -> answersAStatedType(ex) || Stream.concat(
                            ex.bound().stream().map(Hir.Bound::declaredType),
                            ex.given().stream().map(Hir.Given::declaredType))
                    .noneMatch(each -> each == null || each.asFn() != null);
            case Hir.Neg _, Hir.FieldAccess _, Hir.TupleGet _, Hir.NewData _ -> true;
            default -> false;
        };
    }

    /** Whether what is expected of {@code two} is expected of each of its operands. */
    private static boolean isOfItsOperands(Hir.Binary two) {
        return two.op() == BinOp.CONCAT;
    }

    /** Whether {@code part} of {@code e} is read as what is expected of {@code e} says. */
    private boolean handsOn(Hir.Expr e, Hir.Expr part) {
        return switch (e) {
            case Hir.If _, Hir.IfConstructed _, Hir.Match _, Hir.LetIn _ ->
                    Elaborator.answeredBy(e).stream().anyMatch(each -> each == part);
            case Hir.ListComp comp -> comp.element() == part;
            case Hir.Expansion ex -> ex.body() == part ? !answersAStatedType(ex)
                    : ex.bound().stream()
                            .noneMatch(each -> each.value() == part && isWritten(each));
            case Hir.Apply call -> !(takenAt(call, part) instanceof Type takes)
                    || !variablesIn(takes).isEmpty();
            default -> !readsAsItIs(e);
        };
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
            case Hir.Expansion ex -> answersAStatedType(ex) ? List.of() : List.of(ex.body());
            case Hir.ListComp comp -> List.of(comp.element());
            case Hir.NewData _ -> List.of();
            case Hir.Binary _ when Elaborator.answersATruth(e) ->
                    List.of();
            default -> {
                List<Hir.Expr> parts = new ArrayList<>();
                Hir.forEachChild(e, parts::add);
                yield Collections.unmodifiableList(parts);
            }
        };
    }

    /** Whether what {@code ex} is a copy of is declared to answer a type with no variable in it. */
    private static boolean answersAStatedType(Hir.Expansion ex) {
        return ex.declaredReturn() != null
                && variablesIn(TypeOps.resolveParamType(ex.declaredReturn())).isEmpty();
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
        switch (e) {
            case Hir.Block _ -> { }
            case Hir.Apply _ when what == Given.NOTHING -> { }
            case Hir.Apply call when written(call.function()) instanceof Type.FnOf is ->
                    ofTheAnswer(call, is, (arg, takes) -> {
                        if (takes instanceof Type.FnOf) {
                            lambdasOf(arg).forEach(each -> given(each.body(), what));
                        } else {
                            given(arg, what);
                        }
                    });
            case Hir.Apply call when isAnOptional(call) ->
                    call.args().forEach(each -> given(each, what));
            case Hir.Apply _ -> { }
            case Hir.Expansion ex -> given(ex.body(), what);
            default -> Hir.forEachChild(e, each -> {
                if (handsOn(e, each)) {
                    given(each, what);
                }
            });
        }
    }

    /**
     * Says that a reader may expect what it will of what {@code e} answers. What the variables of an
     * application come to by that is what the functions handed to it are given, so what those bind
     * is reached. A value bound to a name is expected nothing of, whatever is of the name.
     */
    private void expects(Hir.Expr e) {
        if (readsAsItIs(e)) {
            return;
        }
        switch (e) {
            case Hir.Block block -> expects(block.body());
            case Hir.Apply call when written(call.function()) instanceof Type.FnOf is ->
                    ofTheAnswer(call, is, (arg, takes) -> {
                        if (takes instanceof Type.FnOf handed) {
                            expects(arg, handed, variablesIn(is.result()));
                        }
                    });
            case Hir.Apply call when isAnOptional(call) -> call.args().forEach(this::expects);
            case Hir.Apply _ -> { }
            case Hir.Expansion ex -> expects(ex.body());
            default -> Hir.forEachChild(e, each -> {
                if (handsOn(e, each)) {
                    expects(each);
                }
            });
        }
    }

    /** The same of {@code function}, handed over as {@code handed} where what is expected is said of
     *  the variables {@code expected}. */
    private void expects(Hir.Expr function, Type.FnOf handed, Set<Type> expected) {
        if (!(function instanceof Hir.Block) && isGiven(handed, expected)) {
            given(function, Given.AND_WHAT_IT_ANSWERS_TOO);
        }
        for (Hir.Block lambda : lambdasOf(function)) {
            for (int i = 0; i < Math.min(lambda.params().size(), handed.params().size()); i++) {
                if (!Collections.disjoint(variablesIn(handed.params().get(i)), expected)) {
                    bound(lambda.params().get(i));
                }
            }
            if (!Collections.disjoint(variablesIn(handed.result()), expected)) {
                expects(lambda.body());
            }
        }
    }

    /** Hands {@code each} the arguments of {@code call}, of what is written as {@code function},
     *  whose types are written with a variable that its answer is, and what they are taken as. */
    private static void ofTheAnswer(Hir.Apply call, Type.FnOf function,
                                    BiConsumer<Hir.Expr, Type> each) {
        Set<Type> answered = variablesIn(function.result());
        for (int i = 0; i < Math.min(function.params().size(), call.args().size()); i++) {
            Type takes = function.params().get(i);
            if (!Collections.disjoint(variablesIn(takes), answered)) {
                each.accept(call.args().get(i), takes);
            }
        }
    }

    /** Whether {@code call} is the optional holding what it is given, which is expected of that as
     *  it is of the optional. */
    private static boolean isAnOptional(Hir.Apply call) {
        return call.function() instanceof Hir.Var.Denoting name
                && ValueName.Builtin.SOME.equals(name.denotes());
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
