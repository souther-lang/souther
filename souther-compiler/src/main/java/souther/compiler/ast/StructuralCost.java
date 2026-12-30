package souther.compiler.ast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a source construct costs, and the bound a module is held to.
 *
 * <p>The compiler descends what it builds by recursion, so a construction that can make what it
 * builds deeper than what was read can take the stack with it. What bounds that is a number over
 * what the source wrote — the statements in a block, the arguments of an application, the values a
 * name reaches — and not the depth of any tree the compiler happens to build from it. The two are
 * not the same question: folding a block's statements into a spine or into a list changes the tree's
 * depth and changes nothing about the source, and a bound on the tree would make what compiles
 * depend on which one this compiler chose.
 *
 * <p>The cost composes:
 *
 * <pre>
 *   cost(a name, a literal)       = 1
 *   cost(a construct)             = 1 + the deepest of what it holds
 *   cost(an expanded application) = its argument count + the deepest of what it holds
 *   cost(a name reaching a value) = that value's cost, where the value is substituted
 * </pre>
 *
 * <p>An expanded application costs its arguments rather than one because each of them is bound:
 * expanding {@code h(a, b)} writes a binding per argument, and elaborating the expansion writes one
 * more per bound parameter. An application that is not expanded writes no bindings — a call to a
 * recursive helper is lowered to a method and called, and its arguments are arguments — so it costs
 * one, like any other construct. What is counted is what the compiler will build, and a call it
 * will not splice builds nothing per argument.
 *
 * <p>A block and a pattern have algebras of their own — a block the steps its statements take, a
 * pattern the bindings it introduces and the one level it takes them out of a value at — and
 * neither is written here. Folding either of them writes exactly what its algebra says it costs, so
 * what is left for this to do is what the rule for a construct does with anything, a level at a
 * time. That the folds do write exactly that is held by a test for each of them, which is what
 * makes reading the tree the same thing as reading the source rather than an approximation of it.
 *
 * <p>Neither number is read off the tree: both are counted from what the author wrote, and the tree
 * is only where they are read from.
 *
 * <p>The rules are checks and not a running total. The same body is asked about where it is
 * written, and again where a value carrying it is substituted into another — the second asks a
 * larger question than the first, and answering both does not charge the body twice.
 */
public final class StructuralCost {

    /**
     * The most any definition may cost.
     *
     * <p>Composed of the two bounds the language already states, because a bound on what may be
     * written has to leave the things that may be written room to be written together. The largest
     * application a definition may hold takes 255 arguments, which is what a generated method holds
     * ({@code [#generated-methods-fit-jvm-parameter-slots]}), and costs one more than that. Nesting
     * is bounded at 64 as the source is read ({@code [#source-nesting-is-bounded]}), and that
     * nesting is not refused afterwards for being nesting. Their sum is what it takes to write the
     * one inside the other, and a bound under it would be a bound at which two things the language
     * permits cannot be put together.
     *
     * <p>It is not derived from where the compiler's own walks give out. That number belongs to
     * this implementation and moves with it, and a bound read off it would make the language follow
     * the compiler. It runs the other way: this is what the compiler is required to hold, on the
     * stack it is supported on, and what the walks manage is how that requirement is checked rather
     * than where it came from.
     *
     * <p>Source needs far less. The deepest definition in the bundled prelude, the benchmark corpus
     * and souther-lang/examples costs 35, over 721 of them.
     */
    public static final int MAX = 320;

    private StructuralCost() {}

    /**
     * What {@code e} costs as written, with nothing substituted into it — so no application is an
     * expanded one, and none of them costs more than a construct.
     *
     * <p>Measured on the tree, which is what the rules are about. A construct the source writes and
     * the compiler keeps is a level either way; a construct the compiler folds — a block into
     * bindings, a pattern into the bindings it takes out of a value — is required to fold into
     * exactly what the rule says it costs, and a test holds each of them to that. So there is one
     * number and one way of arriving at it, rather than a rule and a measurement that have to be
     * kept in step.
     */
    public static int of(Ast.Expr e) {
        // Nothing is substituted into a tree the parser has just built: what a name reaches is an
        // answer resolution gives, and this is asked before it. So every node costs a level and the
        // walk is the count of them.
        List<Ast.Expr> todo = new ArrayList<>();
        todo.add(e);
        int most = 0;
        Map<Ast.Expr, Integer> above = new java.util.IdentityHashMap<>();
        above.put(e, 0);
        while (!todo.isEmpty()) {
            Ast.Expr node = todo.remove(todo.size() - 1);
            if (node == null) {
                continue;
            }
            int at = above.get(node) + 1;
            most = Math.max(most, at);
            Ast.forEachChild(node, child -> {
                above.put(child, at);
                todo.add(child);
            });
        }
        return most;
    }

    /** What one node costs where it stands. A block's statements and a pattern's bindings are
     *  bindings by the time this reads them, so the rule for a construct counts them a level each,
     *  which is what those rules say they cost. */
    private static int here(Hir.Expr e, boolean expanded) {
        return expanded && e instanceof Hir.Apply apply ? Math.max(1, apply.args().size()) : 1;
    }

    /**
     * What a name reaches, for counting what substituting it would cost: the body substituted
     * there, or null where the name stands for itself.
     *
     * <p>Asked of a name that names something. Nothing is substituted for one that names nothing,
     * so the question does not arise for it, and asking it would be asking what a name reaches of a
     * name that reaches nowhere.
     */
    @FunctionalInterface
    public interface Reaches {
        Hir.Expr substitutedAt(Hir.Var.Denoting name);
    }

    /**
     * What {@code root} costs once everything it names is substituted into it, and the name the
     * count was inside when it passed {@link #MAX}.
     *
     * @param costs what this comes to, where nothing gave up counting it. Where {@link #composed}
     *              did — it stops at the first way down that goes past the bound — this is what the
     *              count had reached there, which is past the bound and is not the whole of what the
     *              definition comes to. What is being asked of that walk is which side of the bound
     *              this falls on, and that is all it answers. {@link #of} counts the whole way
     * @param past the name whose substitution took it past, or null where it did not go past
     */
    public record Composed(int costs, Hir.Var past) {

        /** Whether this is more than a definition may say. */
        public boolean isPastTheBound() {
            return past != null;
        }
    }

    /**
     * What {@code root} costs with what it names substituted into it, counted only as far as it has
     * to be.
     *
     * <p>Stopped at the first way down that goes past the bound, rather than finished — and past it
     * by as much as that way down took, which an expanded application can make its argument count
     * at once. What is being asked is which side of the bound this falls on, and a module whose
     * values compose without end — a chain of ten thousand, each naming the one before — is a
     * question that can be answered a few hundred of them in. Counting it out would walk the whole
     * chain to say what the first stretch of it already said.
     *
     * <p>A name already being substituted is not substituted again. Reaching the bound is not
     * enough to come back from a value defined as itself: {@code let v = v} is a body that is
     * nothing but the name, so going round it substitutes without ever counting a level, and the
     * count that was to stop the walk never moves. That module is refused as the cycle it is, but
     * not by this and not before it — this is asked before a body is expanded, which is earlier
     * than the expansion that finds the cycle by re-entering it.
     */
    public static Composed composed(Hir.Expr root, Reaches reaches) {
        // What each value counted to its end comes to. That is the same wherever it is named, since
        // the count begins at its body and nothing above it is part of it, so a value named twice
        // is counted once. One that goes past the bound is in none of it: the walk stops there.
        Map<String, Integer> known = new HashMap<>();
        // The bodies being counted, each named in the one before it. They are held here and not on
        // the call stack, since a chain of values is as long as the module makes it.
        List<Counting> within = new ArrayList<>();
        Set<String> beingCounted = new HashSet<>();
        within.add(new Counting(null, 0, root));
        while (true) {
            Counting body = within.getLast();
            if (body.todo.isEmpty()) {
                within.removeLast();
                if (within.isEmpty()) {
                    return new Composed(body.most, null);
                }
                known.put(body.name.reaches(), body.most);
                beingCounted.remove(body.name.reaches());
                // Within the bound, since every way down the body took was asked as it was taken.
                Counting around = within.getLast();
                around.most = Math.max(around.most, body.above - around.above + body.most);
                continue;
            }
            Step step = body.todo.removeLast();
            // Asked of the name only where something is being substituted for it. What a name
            // reaches is an answer resolution gives, and the tree this is measured on before that
            // has none — a definition is counted as written the moment it is parsed, and nothing is
            // substituted into it there.
            if (step.node() instanceof Hir.Var.Denoting name
                    && !beingCounted.contains(name.reaches())
                    && reaches.substitutedAt(name) instanceof Hir.Expr substituted) {
                int above = body.above + step.above();
                Integer costs = known.get(name.reaches());
                if (costs != null && above + costs <= MAX) {
                    body.most = Math.max(body.most, step.above() + costs);
                } else {
                    // Not counted yet, or to be gone into for the name that takes it past from here.
                    beingCounted.add(name.reaches());
                    within.add(new Counting(name, above, substituted));
                }
                continue;
            }
            int at = step.above() + here(step.node(), isExpanded(step.node(), reaches));
            body.most = Math.max(body.most, at);
            if (body.above + at > MAX) {
                return new Composed(body.above + at, body.name);
            }
            Hir.forEachChild(step.node(), child -> body.comesTo(child, at));
        }
    }

    /**
     * Whether {@code expanded}, whose applications are expanded already, is no more than a definition
     * may be: an application costs here what it does where it is yet to be expanded, as many as the
     * bindings it writes.
     *
     * <p>Only what applying a declaration comes to is held to the bound before it is expanded. A
     * function a binding holds is a construct wherever it is applied, so what expanding those comes
     * to is asked of the expansion.
     */
    public static boolean isWithinTheBound(Hir.Expr expanded) {
        List<Step> todo = new ArrayList<>();
        todo.add(new Step(expanded, 0));
        while (!todo.isEmpty()) {
            Step step = todo.removeLast();
            int at = step.above() + (step.node() instanceof Hir.Expansion copy
                    ? Math.max(1, copy.bound().size()) : 1);
            if (at > MAX) {
                return false;
            }
            Hir.forEachChild(step.node(), child -> {
                if (child != null) {
                    todo.add(new Step(child, at));
                }
            });
        }
        return true;
    }

    /** Whether applying this splices a body here, which is what makes its arguments bindings. */
    private static boolean isExpanded(Hir.Expr e, Reaches reaches) {
        return e instanceof Hir.Apply apply
                && apply.function() instanceof Hir.Var.Denoting applied
                && reaches.substitutedAt(applied) != null;
    }

    /** One node left to count, and what is above it in the body it stands in. */
    private record Step(Hir.Expr node, int above) {}

    /**
     * One body being counted: the root, or what a name reaches.
     *
     * <p>That name is known by what it reaches — the key the table is asked with — rather than by
     * how it was spelled. Two spellings can reach one declaration and one spelling can reach two, so
     * going by spellings would call a walk round on itself where it is not, and let one through
     * where it is.
     */
    private static final class Counting {

        /** The name it is substituted for, or null for the root. */
        private final Hir.Var.Denoting name;
        /** What is above it, from the root down. */
        private final int above;
        private final List<Step> todo = new ArrayList<>();
        /** The most that any way down counted so far comes to, from this body on. */
        private int most;

        private Counting(Hir.Var.Denoting name, int above, Hir.Expr body) {
            this.name = name;
            this.above = above;
            comesTo(body, 0);
        }

        private void comesTo(Hir.Expr node, int above) {
            if (node != null) {
                todo.add(new Step(node, above));
            }
        }
    }
}
