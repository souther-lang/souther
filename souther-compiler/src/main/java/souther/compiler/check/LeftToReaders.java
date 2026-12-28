package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;
import souther.compiler.types.ValueName;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * What in a definition is of a type that what reads the definition may have a say in.
 *
 * <p>A reader says what the functions the definition answers are given, and what the definition's own
 * parameters are where it leaves their types open. That is carried on: to a name bound to it, to a
 * function handed it or handed over beside it, and to what that function answers in turn. What none
 * of this reaches is of the type the definition gives it, whoever reads that, and so is what is
 * wrong with it.
 *
 * <p>What may be reached is taken to be: which position of a call says which other is the
 * signature's, and is not asked here.
 */
final class LeftToReaders {

    private final Hir.Expr body;
    private final Set<BindingId> names;
    /** Those of them that something a reader says is given to, and the other names of those. */
    private final Set<BindingId> given = new HashSet<>();
    private final Function<Hir.Expr, BindingId> functionNamedBy;

    private LeftToReaders(Hir.Expr body, Set<BindingId> names,
                          Function<Hir.Expr, BindingId> functionNamedBy) {
        this.body = body;
        this.names = names;
        this.functionNamedBy = functionNamedBy;
    }

    /** A definition as its readers find it: its {@code body}, and those of its parameters whose
     *  types it leaves {@code open}. */
    record Definition(Hir.Expr body, Set<BindingId> open) {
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
                new LeftToReaders(body, new HashSet<>(unknown), functionNamedBy);
        reaching.names.addAll(definition.open());
        reaching.given(body, true);
        int before;
        do {
            before = reaching.names.size() + reaching.given.size();
            reaching.reaches(body);
        } while (reaching.names.size() + reaching.given.size() > before);
        return reaching;
    }

    /** Whether a reader may say what the function {@code function} binds takes: something it says is
     *  given to that function. That it is of a type a reader has a say in is not enough, which one
     *  is for what its body names. */
    boolean mayBeGiven(BindingId function) {
        return given.contains(function);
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
            if (!onlyBindsOver && reaches(each)) {
                return false;
            }
            inside = each;
        }
        return false;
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
        List<Hir.Expr> children = new ArrayList<>();
        Hir.forEachChild(e, children::add);
        List<Hir.Expr> reached = children.stream().filter(this::reaches).toList();
        switch (e) {
            case Hir.LetIn li -> {
                // What an author wrote on it is its type, whatever it is given.
                if (li.annotation() == null && reached.contains(li.value())) {
                    names.add(li.binder().id());
                }
                if (names.contains(li.binder().id())) {
                    given(li.value(), given.contains(li.binder().id()));
                }
            }
            case Hir.Block _ -> { }
            default -> {
                if (!reached.isEmpty()) {
                    children.forEach(child -> given(child, true));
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
                && v.denotes() instanceof ValueName.Local local && names.contains(local.id()))
                || (functionNamedBy.apply(e) instanceof BindingId named && names.contains(named));
    }

    private void bound(Hir.Binder binder) {
        if (binder != null) {
            names.add(binder.id());
        }
    }

    /** Says that what the function {@code e} is, where it is one, is given is reached, and what one
     *  it answers is. Where it is {@code said}, it is given what is, and otherwise it is only of a
     *  value that is reached. */
    private void given(Hir.Expr e, boolean said) {
        if (functionNamedBy.apply(e) instanceof BindingId function) {
            names.add(function);
            if (said) {
                given.add(function);
            }
        }
        if (e instanceof Hir.Block block) {
            block.params().forEach(this::bound);
            given(block.body(), said);
        }
        Elaborator.answeredBy(e).forEach(each -> given(each, said));
    }
}
