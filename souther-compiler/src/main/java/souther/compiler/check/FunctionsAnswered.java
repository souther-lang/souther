package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ValueName;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Binds the function that a function a binding holds answers.
 *
 * <p>What a lambda answered by another takes is said by the uses of what applying that one answers,
 * as what a bound one takes is by the uses of its name. With a binding of its own it is read as any
 * other bound function is ({@link OneTypeForABinding}): {@code let g = x -> y -> x + y} is read as
 * {@code let g = x -> { let g' = y -> x + y  g' }}, and {@code g(1)} names {@code g'}.
 *
 * <p>Written for that reading alone. The binding it makes goes by the name and the place of the one
 * the author wrote, so what is said of it is said of that.
 */
final class FunctionsAnswered {

    private final Hir.Binders binders;
    /** The bindings read so far that hold a function. */
    private final Set<BindingId> functions = new HashSet<>();

    private FunctionsAnswered(BindingOwner within) {
        this.binders = new Hir.Binders(new BindingOwner.Synthesized(within,
                BindingOwner.Pass.FUNCTION_TYPES, 0));
    }

    /** {@code body}, written into {@code within}, with each of those functions bound. */
    static Hir.Expr bound(Hir.Expr body, BindingOwner within) {
        return new FunctionsAnswered(within).bound(body);
    }

    private Hir.Expr bound(Hir.Expr e) {
        if (!(e instanceof Hir.LetIn li)) {
            return Hir.mapChildren(e, this::bound, name -> name);
        }
        Hir.Expr value = bound(li.value());
        if (answersAFunction(value)) {
            functions.add(li.binder().id());
        }
        return new Hir.LetIn(li.binder(), li.annotated() ? value : answering(value, li),
                li.declaredType(), li.annotated(), li.opens(), bound(li.body()), li.pos(),
                li.region());
    }

    /** {@code value}, what {@code holds} binds or a part of that it answers, with what the function
     *  it is answers bound. */
    private Hir.Expr answering(Hir.Expr value, Hir.LetIn holds) {
        if (!(value instanceof Hir.Block block)) {
            List<Hir.Expr> answered = Elaborator.answeredBy(value);
            return answered.isEmpty() ? value : Hir.mapChildren(value,
                    child -> answered.stream().anyMatch(each -> each == child)
                            ? answering(child, holds) : child, name -> name);
        }
        if (!answersAFunction(block.body())) {
            return value;
        }
        Hir.Binder answers = binders.binder(holds.name(), holds.pos());
        return new Hir.Block(block.params(), new Hir.LetIn(answers,
                answering(block.body(), holds), null, Hir.Var.local(answers, block.body().pos()),
                holds.pos(), block.body().region()), block.rule(), block.expandedFrom(),
                block.named(), block.pos(), block.region());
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
