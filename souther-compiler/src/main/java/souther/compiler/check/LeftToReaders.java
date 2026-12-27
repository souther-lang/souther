package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Which names bound in a definition are of a type that what reads the definition may have a say in.
 *
 * <p>A reader says what the functions the definition answers are given. That is carried on by what
 * they answer: to a name bound to it, to a function handed it or handed over beside it, and to what
 * that function answers in turn. A name none of this reaches is of the type the definition gives
 * it, whoever reads that.
 *
 * <p>What may be reached is taken to be: which position of a call says which other is the
 * signature's, and is not asked here.
 */
final class LeftToReaders {

    private final Set<BindingId> left;
    private final Function<Hir.Expr, BindingId> functionNamedBy;

    private LeftToReaders(Set<BindingId> left, Function<Hir.Expr, BindingId> functionNamedBy) {
        this.left = left;
        this.functionNamedBy = functionNamedBy;
    }

    /**
     * The names bound in {@code body} that what is said of those in {@code from} reaches, with
     * those.
     *
     * @param functionNamedBy the binding of the function an expression names or applies one to
     *                        come to, or null where it does neither
     */
    static Set<BindingId> in(Hir.Expr body, Set<BindingId> from,
                             Function<Hir.Expr, BindingId> functionNamedBy) {
        LeftToReaders reaching = new LeftToReaders(new HashSet<>(from), functionNamedBy);
        int before;
        do {
            before = reaching.left.size();
            reaching.reaches(body);
        } while (reaching.left.size() > before);
        return Collections.unmodifiableSet(reaching.left);
    }

    /** Whether {@code e} holds a name reached so far, noting each name bound in it that is reached
     *  for that. */
    private boolean reaches(Hir.Expr e) {
        List<Hir.Expr> children = new ArrayList<>();
        Hir.forEachChild(e, children::add);
        List<Hir.Expr> reached = children.stream().filter(this::reaches).toList();
        switch (e) {
            case Hir.LetIn li -> {
                // What an author wrote on it is its type, whatever it is given.
                if (li.annotation() == null && reached.contains(li.value())) {
                    left.add(li.binder().id());
                }
                if (left.contains(li.binder().id())) {
                    given(li.value());
                }
            }
            case Hir.Block _ -> { }
            default -> {
                if (!reached.isEmpty()) {
                    children.forEach(this::given);
                }
                if (e instanceof Hir.Match match && reached.contains(match.scrutinee())) {
                    match.cases().stream().map(Hir.Case::binding).forEach(this::bound);
                }
                if (e instanceof Hir.Expansion ex) {
                    ex.bound().stream().filter(each -> reached.contains(each.value()))
                            .forEach(each -> bound(each.binder()));
                }
            }
        }
        return !reached.isEmpty() || (e instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local && left.contains(local.id()))
                || (functionNamedBy.apply(e) instanceof BindingId named && left.contains(named));
    }

    private void bound(Hir.Binder binder) {
        if (binder != null) {
            left.add(binder.id());
        }
    }

    /** Says that what the function {@code e} is, where it is one, is given is reached. */
    private void given(Hir.Expr e) {
        if (functionNamedBy.apply(e) instanceof BindingId function) {
            left.add(function);
        }
        if (e instanceof Hir.Block block) {
            block.params().forEach(this::bound);
        }
        Elaborator.answeredBy(e).forEach(this::given);
    }
}
