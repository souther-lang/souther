package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ValueName;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Binds the function that a function a binding holds answers, and each one held in what it answers.
 *
 * <p>What a lambda answered by another takes is said by the uses of what applying that one answers,
 * as what a bound one takes is by the uses of its name. With a binding of its own it is read as any
 * other bound function is ({@link OneTypeForABinding}): {@code let g = x -> y -> x + y} is read as
 * {@code let g = x -> { let g' = y -> x + y  g' }}, and {@code g(1)} names {@code g'}. So is
 * {@code let g = x -> [y -> x + y]} as {@code let g = x -> [{ let g' = y -> x + y  g' }]}: a type
 * written for the list has {@code g'} handed over there. A lambda is of the type it would be of
 * under a name its author gave it, there being one way that is found.
 *
 * <p>Every reading that has the uses of a body say what its functions take is of the body so
 * written: the one that finds the types to write on a definition, and the one that types what is
 * run or read of it. A function whose definition does not say its type has it said in a copy, by the
 * second alone. No tree that is kept holds these bindings.
 *
 * <p>The binding it makes goes by the name and the place of the one it is made for, whose type is
 * what an author writes to say the type of it. What is wrong with the function itself is not said
 * under that name, which is another function's ({@link #binds}).
 */
final class FunctionsAnswered {

    /** The bindings read so far that hold a function. */
    private final Set<BindingId> functions = new HashSet<>();

    private FunctionsAnswered() {}

    /** {@code body} with each of those functions bound. */
    static Hir.Expr boundIn(Hir.Expr body) {
        return bindsAFunction(body) ? new FunctionsAnswered().bound(body) : body;
    }

    /** Whether {@code function} is a binding made here, of a function that another answers or holds
     *  in what it answers. */
    static boolean binds(BindingId function) {
        return function.owner() instanceof BindingOwner.Synthesized made
                && made.pass() == BindingOwner.Pass.FUNCTION_TYPES;
    }

    /** Whether {@code e} itself is such a binding. */
    static boolean bindsOneHere(Hir.Expr e) {
        return e instanceof Hir.LetIn li && !li.annotated() && holdsALambda(li.value());
    }

    /** Whether a lambda stands in what a binding in {@code e} of no written type holds. */
    private static boolean bindsAFunction(Hir.Expr e) {
        boolean[] found = {bindsOneHere(e)};
        Hir.forEachChild(e, child -> found[0] = found[0] || bindsAFunction(child));
        return found[0];
    }

    /**
     * Whether what {@code body} answers is a lambda no type is written for: one written there, one
     * held by a binding of no written type that is named there, or one that applying either answers.
     * What it takes is said where {@code body} is copied to, whichever of these it is written as.
     * A function some declaration says the type of is none, under whatever name it is answered.
     */
    static boolean answersAnUntypedLambda(Hir.Expr body) {
        return new LambdaOf(_ -> null, FunctionsAnswered::isDeclared).in(body, 0) != null;
    }

    /** Whether a declaration says what the function {@code e} is takes. */
    private static boolean isDeclared(Hir.Expr e) {
        return (e instanceof Hir.Block block && block.named() != null
                        && (block.named().declaredTakes() != null
                                || block.named().target() instanceof ValueName.Behavior))
                || (e instanceof Hir.Expansion ex && Elaborator.declaredFunction(ex) != null);
    }

    /** The lambda that {@code e} comes to, or the first of them where it is one of several, or null
     *  where there is none. A name bound around {@code e}, or an application of one, is of what
     *  {@code held} answers, which is null where it knows none. */
    static Hir.Block lambdaIn(Hir.Expr e, Function<Hir.Expr, Hir.Expr> held) {
        return new LambdaOf(held, _ -> false).in(e, 0);
    }

    /** One walk of what an expression comes to, that goes into nothing {@code leavingOut} takes. */
    private static final class LambdaOf {

        private final Function<Hir.Expr, Hir.Expr> held;
        private final Predicate<Hir.Expr> leavingOut;
        /** What each name bound in what was walked holds. */
        private final Map<BindingId, Hir.Expr> inside = new HashMap<>();
        /** What was asked of each expression, by how many times it is applied: once is enough. */
        private final Map<Hir.Expr, Set<Integer>> asked = new IdentityHashMap<>();

        private LambdaOf(Function<Hir.Expr, Hir.Expr> held, Predicate<Hir.Expr> leavingOut) {
            this.held = held;
            this.leavingOut = leavingOut;
        }

        /** The lambda {@code e} is, applied {@code times} times. */
        private Hir.Block in(Hir.Expr e, int times) {
            if (leavingOut.test(e)
                    || !asked.computeIfAbsent(e, _ -> new HashSet<>()).add(times)) {
                return null;
            }
            if (e instanceof Hir.Block block) {
                return times == 0 ? block : in(block.body(), times - 1);
            }
            if (e instanceof Hir.Var.Denoting name && name.denotes() instanceof ValueName.Local local
                    && inside.get(local.id()) instanceof Hir.Expr value) {
                return in(value, times);
            }
            if (held.apply(e) instanceof Hir.Expr value) {
                return in(value, times);
            }
            if (e instanceof Hir.Apply call) {
                return in(call.function(), times + 1);
            }
            if (e instanceof Hir.LetIn li && !li.annotated()) {
                inside.put(li.binder().id(), li.value());
            }
            for (Hir.Expr each : Elaborator.answeredBy(e)) {
                if (in(each, times) instanceof Hir.Block lambda) {
                    return lambda;
                }
            }
            return null;
        }
    }

    private static boolean holdsALambda(Hir.Expr e) {
        return e instanceof Hir.Block
                || Elaborator.answeredBy(e).stream().anyMatch(FunctionsAnswered::holdsALambda);
    }

    private Hir.Expr bound(Hir.Expr e) {
        if (!(e instanceof Hir.LetIn li)) {
            return Hir.mapChildren(e, this::bound, name -> name);
        }
        Hir.Expr value = bound(li.value());
        if (answersAFunction(value)) {
            functions.add(li.binder().id());
        }
        // Under the one it is made for, so that each copy of that has its own.
        Hir.Binders binders = new Hir.Binders(new BindingOwner.Synthesized(li.binder().id().owner(),
                BindingOwner.Pass.FUNCTION_TYPES, li.binder().id().ordinal()));
        return new Hir.LetIn(li.binder(), li.annotated() ? value : answering(value, li, binders),
                li.declaredType(), li.annotated(), li.opens(), bound(li.body()), li.pos(),
                li.region());
    }

    /** {@code value}, what {@code holds} binds or a part of that it answers, with what the function
     *  it is answers bound. */
    private Hir.Expr answering(Hir.Expr value, Hir.LetIn holds, Hir.Binders binders) {
        if (!(value instanceof Hir.Block block)) {
            return inThose(value, Elaborator.answeredBy(value),
                    each -> answering(each, holds, binders));
        }
        Hir.Expr body = held(block.body(), holds, binders);
        return body == block.body() ? block : new Hir.Block(block.params(), body, block.rule(),
                block.expandedFrom(), block.named(), block.pos(), block.region());
    }

    /** {@code e}, what the function {@code holds} binds answers or a part that is held in that, with
     *  each function it is or holds bound. One held in it is a function of the binding as the one
     *  answered is: what is said of either is weighed with all else that is. */
    private Hir.Expr held(Hir.Expr e, Hir.LetIn holds, Hir.Binders binders) {
        if (!answersAFunction(e)) {
            return inThose(inThose(e, holdsAsItsOwn(e), each -> held(each, holds, binders)),
                    givenIn(e), each -> answersAFunction(each) ? answering(each, holds, binders)
                            : held(each, holds, binders));
        }
        if (comesToAName(e)) {
            return e;
        }
        Hir.Binder answers = binders.binder(holds.name(), holds.pos());
        return new Hir.LetIn(answers, answering(e, holds, binders), null,
                Hir.Var.local(answers, e.pos()), holds.pos(), e.region());
    }

    /** The parts of {@code e} that a function standing there is held in what {@code e} comes to. */
    private static List<Hir.Expr> holdsAsItsOwn(Hir.Expr e) {
        return switch (e) {
            case Hir.ListLit list -> list.elements();
            case Hir.Tuple tuple -> tuple.elements();
            case Hir.ListComp comp -> List.of(comp.element());
            case Hir.Binary two when LeftToReaders.isOfItsOperands(two) ->
                    List.of(two.left(), two.right());
            case Hir.Apply call when call.function() instanceof Hir.Var.Denoting name
                    && ValueName.Builtin.SOME.equals(name.denotes()) -> call.args();
            default -> Elaborator.answeredBy(e);
        };
    }

    /** What {@code e}, where it is an application, gives what it applies. What is held in any of it,
     *  or answered by a function that is, may be held in what that answers. A function given is one
     *  of the type it is taken at, and has no uses of its own to say another. */
    private static List<Hir.Expr> givenIn(Hir.Expr e) {
        return switch (e) {
            case Hir.Apply call when holdsAsItsOwn(call).isEmpty() -> call.args();
            case Hir.Expansion ex -> ex.bound().stream().map(Hir.Bound::value).toList();
            default -> List.of();
        };
    }

    /** {@code e} with {@code written} in place of each of {@code parts}, which are children of it. */
    private static Hir.Expr inThose(Hir.Expr e, List<Hir.Expr> parts,
                                    UnaryOperator<Hir.Expr> written) {
        return parts.isEmpty() ? e : Hir.mapChildren(e,
                child -> parts.stream().anyMatch(each -> each == child) ? written.apply(child)
                        : child, name -> name);
    }

    /** Whether {@code e} comes to a name under its bindings, which is bound as it is. */
    private static boolean comesToAName(Hir.Expr e) {
        Hir.Expr answered = e;
        while (answered instanceof Hir.LetIn li) {
            answered = li.body();
        }
        return answered instanceof Hir.Var;
    }

    /** Whether {@code e} is a lambda, a name of one, or a choice of either under whatever
     *  bindings. */
    private boolean answersAFunction(Hir.Expr e) {
        return e instanceof Hir.Block
                || (e instanceof Hir.Var.Denoting name
                        && name.denotes() instanceof ValueName.Local local
                        && functions.contains(local.id()))
                || Elaborator.answeredBy(e).stream().anyMatch(this::answersAFunction);
    }
}
