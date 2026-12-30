package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.ast.StructuralCost;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.types.Type;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Reads the expressions of a body one inside another no deeper than a definition may be, however
 * deep the body is.
 *
 * <p>An expansion puts a body where each application of it stands, which makes one as deep as all
 * the bodies it is made of together. Every expression others stand in makes them one deeper, and so
 * every one of them is what a reading may go back to and what may be read before what it stands in.
 * Were it only some, a reading would go back past the others, and come again to all that stand
 * beside one another in one of those for each that is put off.
 *
 * <p>Come to one deeper than that, the reading is abandoned back to the innermost expression no
 * more than half as deep, and what was being read past that is read from there, the innermost first
 * and before what it stands in ({@link #readsFromHere}). What was read past half of the bound is
 * held ({@link ApplicationsRead}), and answers for itself where what it stands in comes to it.
 *
 * <p>Of those being read past half, the first is read from there, and then each that is at least
 * twice as far from there as the last. So any other is less than half as far down one of these as it
 * was from there, and one that many stand beside one another in has room for all of them after it
 * was halved so a few times. They are few enough that what stands in each may be gone over to hold
 * it, and the last of them goes on past the bound by at least a quarter of it.
 *
 * <p>Each is read as it was come to, with all that was said by then: what a function takes is found
 * from its uses in the order the body has them, and that is the order they are read in.
 */
final class ReadFromLessDeep {

    private final ApplicationsRead held;
    /** Where what is too deep to be read where it stands is read from, or null where nothing is
     *  being read. */
    private From from;

    ReadFromLessDeep(ApplicationsRead held) {
        this.held = held;
    }

    /** An expression to be read by {@code reader}, and what it is read in. */
    private record ToRead(Hir.Expr e, Scope env, CheckContext ctx, Type expected,
                          Supplier<Core> reader) {

        /** What puts back all that is said and decided now, where this is come to. */
        Runnable asItIsNow() {
            Substitution around = env.decisions();
            Runnable decided = around == null ? () -> { } : around.mark();
            Runnable said = ctx.functions().asItIsNow();
            return () -> {
                decided.run();
                said.run();
            };
        }
    }

    /** One that is being read, or waits to be: {@code deep} expressions down is where it is read,
     *  and {@code asItWasComeTo} puts back all that was said since it was come to. */
    private record Waiting(ToRead toRead, int deep, Runnable asItWasComeTo) {}

    /** An expression being read {@code deep} expressions down, which is no more than half as deep
     *  as one may be, counted from the {@code outermost} being read. Those {@code beingRead} are
     *  the ones past that, each inside the one before it. One that is {@code readWhereItStands} is
     *  one that what it is read as from there does not answer for. */
    private static final class From {
        private final int outermost;
        private final int deep;
        private final Deque<Waiting> beingRead = new ArrayDeque<>();
        private final Set<Hir.Expr> readWhereItStands = Collections.newSetFromMap(new IdentityHashMap<>());
        /** What is to be read from there before all else, the last of them first. */
        private final Deque<Waiting> waiting = new ArrayDeque<>();

        private From(int outermost, int deep) {
            this.outermost = outermost;
            this.deep = deep;
        }

        /** Whether what is so {@code deep} is past where others may be read from. */
        private boolean isPastHalf(int deep) {
            return deep - outermost > noDeeperThan() / 2;
        }

        private boolean isTooDeep(Waiting e) {
            return e.deep() - outermost > noDeeperThan() && mayBePutOff(e);
        }

        private boolean mayBePutOff(Waiting e) {
            return !readWhereItStands.contains(e.toRead().e());
        }

        /** Has what is being read down to {@code tooDeep} read from there: the first of them, and
         *  each at least twice as far from there as the last. */
        private void puts(Waiting tooDeep) {
            beingRead.addLast(tooDeep);
            int next = deep + 1;
            for (Waiting each : beingRead) {
                if (each.deep() >= next && mayBePutOff(each)) {
                    waiting.push(new Waiting(each.toRead(), deep, each.asItWasComeTo()));
                    next = each.deep() + each.deep() - deep;
                }
            }
            beingRead.removeLast();
        }
    }

    /** {@code e} as {@code reader} reads it. */
    static Core of(Hir.Expr e, Scope env, CheckContext ctx, Type expected, Supplier<Core> reader) {
        return (ctx.functions() == null || !othersStandIn(e)) ? reader.get()
                : ctx.functions().applications().fromLessDeep()
                        .comesTo(new ToRead(e, env, ctx, expected, reader));
    }

    /** Whether reading {@code e} where it stands reads others. A function is read by what it is
     *  handed to, and what is in it as what it stands in is. */
    private static boolean othersStandIn(Hir.Expr e) {
        return switch (e) {
            case Hir.IntLit _, Hir.DecimalLit _, Hir.StringLit _, Hir.BoolLit _, Hir.Var _,
                 Hir.Unreachable _, Hir.Block _ -> false;
            default -> true;
        };
    }

    private Core comesTo(ToRead toRead) {
        if (COUNTING != null) {
            COUNTING.comeTo++;
        }
        int deep = toRead.ctx().functions().deep();
        if (from == null || !from.isPastHalf(deep)) {
            return readsFromHere(new Waiting(toRead, deep, toRead.asItIsNow()));
        }
        if (isHeld(toRead)) {
            return readAndHeld(toRead);
        }
        Waiting here = new Waiting(toRead, deep, toRead.asItIsNow());
        if (from.isTooDeep(here)) {
            from.puts(here);
            throw new ReadBeforeWhatItStandsIn();
        }
        from.beingRead.addLast(here);
        try {
            return readAndHeld(toRead);
        } finally {
            from.beingRead.removeLast();
        }
    }

    /**
     * What {@code whole} is read as, what is too deep in it being read before it where nothing else
     * in it is nearer.
     *
     * <p>That is read here as it was come to, and then what it stands in is read from its start, as
     * that was come to. That comes to it again, which is answered by what it was read as, and says
     * there what it said. Where it was not, it is read where it stands, so that none is put off for
     * ever.
     */
    private Core readsFromHere(Waiting whole) {
        From around = from;
        from = new From(around == null ? whole.deep() : around.outermost, whole.deep());
        try {
            while (true) {
                Waiting here = from.waiting.isEmpty() ? whole : from.waiting.getFirst();
                here.asItWasComeTo().run();
                try {
                    if (here == whole) {
                        return reads(whole.toRead(), whole.toRead().reader());
                    }
                    readsAhead(here);
                    from.waiting.pop();
                } catch (ReadBeforeWhatItStandsIn _) {
                    // what is to be read first waits before it now
                }
            }
        } finally {
            from = around;
        }
    }

    private void readsAhead(Waiting ahead) {
        boolean readBefore = isHeld(ahead.toRead());
        if (!readBefore) {
            try {
                var _ = readAndHeld(ahead.toRead());
            } catch (CompileException | Unanswerable _) {
                // what it stands in is, where it comes to it
            }
            ahead.asItWasComeTo().run();
        }
        if (readBefore || !isHeld(ahead.toRead())) {
            from.readWhereItStands.add(ahead.toRead().e());
        }
    }

    /** Whether {@code toRead}, come to now, is answered by what it was read as before. */
    private boolean isHeld(ToRead toRead) {
        return held.holds(toRead.e(), toRead.env(), toRead.ctx(), toRead.expected());
    }

    /** What {@code toRead} is read as, held for where it is come to again. An application is held by
     *  what reads it. */
    private Core readAndHeld(ToRead toRead) {
        return reads(toRead, toRead.e() instanceof Hir.Apply || toRead.e() instanceof Hir.Expansion
                ? toRead.reader()
                : () -> ApplicationsRead.of(toRead.e(), toRead.env(), toRead.ctx(),
                        toRead.expected(), toRead.reader()));
    }

    private static Core reads(ToRead toRead, Supplier<Core> reader) {
        if (COUNTING != null) {
            COUNTING.deepest = Math.max(COUNTING.deepest, toRead.ctx().functions().deep());
        }
        return reader.get();
    }

    /** Where a test in this package counts, and null everywhere else. */
    static Counting COUNTING;

    /** How often an expression was come to, and how many expressions the deepest was read in, where
     *  one is put off that is deeper than {@code noDeeperThan}. */
    static final class Counting {
        private final int noDeeperThan;
        long comeTo;
        int deepest;

        Counting(int noDeeperThan) {
            this.noDeeperThan = noDeeperThan;
        }
    }

    private static int noDeeperThan() {
        return COUNTING == null ? StructuralCost.MAX : COUNTING.noDeeperThan;
    }
}
