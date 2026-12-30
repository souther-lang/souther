package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.ast.StructuralCost;
import souther.compiler.check.SaidOrGiven.Said;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.OccurrenceLineage;
import souther.compiler.types.Type;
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
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * What the applications of one body were read as, for a reader that comes to one of them again.
 *
 * <p>A function is read at more than one type before what it takes is decided, and so is the body of
 * an expansion. An application written inside is reached by each of those readings, and what it holds
 * inside it by each of its own, so working each out anew would take as many times longer at every
 * level one stands in another.
 *
 * <p>A reading is the same as one before it where its names stand for the same types, it asked
 * nothing of what an application it stands in decides, and as much was known of every function it
 * asked of as when that one first asked. What it said of those functions is said again with its
 * answer, and that is all there is of it. Any other is worked out anew.
 *
 * <p>So one read before what it stands in is read answers for it there, and that is how the
 * applications of a body are read one inside another no deeper than a definition may be, however
 * deep the body is. An expansion puts a body where each application of it stands, which makes one
 * as deep as all the bodies it is made of together. An application deeper than that is read before
 * what it stands in, and from less deep: from where the innermost application no more than half as
 * deep is ({@link #readsFromHere}).
 *
 * <p>What stands between those two is read again from its start, so what that loses is to be paid
 * for by what it gains. The outermost application past half of the bound is therefore read from
 * there too, with all that stands in it: as many as stand beside one another past the bound are
 * read in that one reading. Each time a reading is abandoned, no more than half the bound of
 * applications one inside another are lost and as many are read for good, and nothing that stands
 * around where they are read from is come to again.
 *
 * <p>It is read as it was come to, with all that was said by then: what a function takes is found
 * from its uses in the order the body has them, and that is the order they are read in.
 */
final class ApplicationsRead {

    /** What an application was read as, in {@code env} and where {@code expected} is taken: what
     *  was known of each function it {@code asked} of, and what says again what it said of them.
     *  One that was {@code refused}, or names what denotes nothing, said what it did before that,
     *  and was {@code read} as nothing. */
    private record Reading(Scope env, Type expected, List<BindingOwner> within,
                           OccurrenceLineage lineage,
                           Map<BindingId, OneTypeForABinding.Known> asked, Core read,
                           RuntimeException refused, Runnable said,
                           Said saidIn) {}

    private final OneTypeForABinding functions;
    private final Map<Hir.Expr, List<Reading>> readings = new IdentityHashMap<>();
    /** What each application read more than once names, which is asked of no other. */
    private final Map<Hir.Expr, Set<BindingId>> named = new IdentityHashMap<>();
    /** What was known of each function that each application being read asked of, when it first
     *  did, the innermost application last. */
    private final Deque<Map<BindingId, OneTypeForABinding.Known>> asked = new ArrayDeque<>();

    /** Where the applications too deep to be read where they stand are read from, or null where
     *  none is being read. */
    private From from;

    /** An application to be read by {@code reader}, and what it is read in. */
    private record ToRead(Hir.Expr application, Scope env, CheckContext ctx, Type expected,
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

    /** An application being read {@code deep} expressions down, which is no more than half as deep
     *  as one may be, counted from the {@code outermost} being read. Those {@code beingRead} from
     *  there are past that, each inside the one before it. One that is {@code readWhereItStands} is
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

        private boolean isTooDeep(Waiting application) {
            return application.deep() - outermost > noDeeperThan() && mayBePutOff(application);
        }

        private boolean mayBePutOff(Waiting application) {
            return !readWhereItStands.contains(application.toRead().application());
        }

        /** Has {@code tooDeep} read before what is being read, and after it the outermost of those
         *  it stands in from there. */
        private void puts(Waiting tooDeep) {
            beingRead.stream().filter(each -> each.deep() > deep && mayBePutOff(each)).findFirst()
                    .ifPresent(each -> waiting.push(fromHere(each)));
            waiting.push(fromHere(tooDeep));
        }

        private Waiting fromHere(Waiting application) {
            return new Waiting(application.toRead(), deep, application.asItWasComeTo());
        }
    }

    ApplicationsRead(OneTypeForABinding functions) {
        this.functions = functions;
    }

    /** One that holds no reading, which this is where none was held. */
    ApplicationsRead anew() {
        return readings.isEmpty() ? this : new ApplicationsRead(functions);
    }

    /** Says the application being read asks of the function {@code function} binds, before it is
     *  answered. */
    void asks(BindingId function) {
        if (!asked.isEmpty() && !asked.getLast().containsKey(function)) {
            asked.getLast().put(function, functions.known(function));
        }
    }

    /** {@code application} as {@code reader} reads it, or as it was read before where that is the
     *  same. */
    static Core of(Hir.Expr application, Scope env, CheckContext ctx, Type expected,
                   Supplier<Core> reader) {
        if (ctx.functions() == null) {
            return reader.get();
        }
        if (COUNTING != null) {
            COUNTING.comeTo++;
        }
        ApplicationsRead applications = ctx.functions().applications();
        Reading before = applications.before(application, env, ctx, expected);
        if (before != null) {
            return applications.again(before);
        }
        ToRead toRead = new ToRead(application, env, ctx, expected, reader);
        Waiting here = new Waiting(toRead, ctx.functions().deep(), toRead.asItIsNow());
        From from = applications.from;
        if (from == null || !from.isPastHalf(here.deep())) {
            return applications.readsFromHere(here);
        }
        if (from.isTooDeep(here)) {
            from.puts(here);
            throw new ReadBeforeWhatItStandsIn();
        }
        return applications.reads(here);
    }

    /**
     * What {@code whole} is read as, each application too deep in it being read before it where no
     * other in it is nearer.
     *
     * <p>One too deep is read here as it was come to, and then what it was too deep in is read from
     * its start, as that was come to. That comes to the same application again, which is answered
     * by what it was read as, and says there what it said. Where it was not, it is read where it
     * stands, so that none is put off for ever.
     */
    private Core readsFromHere(Waiting whole) {
        From around = from;
        from = new From(around == null ? whole.deep() : around.outermost, whole.deep());
        Deque<Waiting> waiting = from.waiting;
        waiting.push(whole);
        try {
            while (true) {
                Waiting here = waiting.getFirst();
                here.asItWasComeTo().run();
                try {
                    if (here == whole) {
                        return reads(here);
                    }
                    boolean readBefore = isAnswered(here.toRead());
                    if (!readBefore) {
                        readsAhead(here);
                        here.asItWasComeTo().run();
                    }
                    if (readBefore || !isAnswered(here.toRead())) {
                        from.readWhereItStands.add(here.toRead().application());
                    }
                    waiting.pop();
                } catch (ReadBeforeWhatItStandsIn _) {
                    // what is to be read first waits before it now
                }
            }
        } finally {
            from = around;
        }
    }

    /** Whether {@code application}, come to now, is answered by what it was read as before. */
    private boolean isAnswered(ToRead application) {
        return before(application.application(), application.env(), application.ctx(),
                application.expected()) != null;
    }

    private void readsAhead(Waiting ahead) {
        try {
            var _ = reads(ahead);
        } catch (CompileException | Unanswerable _) {
            // what it stands in is, where it comes to it
        }
    }

    /** Where a test in this package counts, and null everywhere else. */
    static Counting COUNTING;

    /** How often an application was come to, how many of those times it was read, and how many
     *  expressions the deepest was read in, where one is put off that is deeper than
     *  {@code noDeeperThan}. */
    static final class Counting {
        private final int noDeeperThan;
        long comeTo;
        long read;
        int deepest;

        Counting(int noDeeperThan) {
            this.noDeeperThan = noDeeperThan;
        }
    }

    private static int noDeeperThan() {
        return COUNTING == null ? StructuralCost.MAX : COUNTING.noDeeperThan;
    }

    private Core reads(Waiting reading) {
        ToRead here = reading.toRead();
        Counting counting = COUNTING;
        if (counting != null) {
            counting.read++;
            counting.deepest = Math.max(counting.deepest, reading.deep());
        }
        from.beingRead.addLast(reading);
        Begun begun = new Begun(here.env());
        try {
            begun.read = here.reader().get();
        } catch (CompileException | Unanswerable e) {
            begun.refused = e;
        } finally {
            begun.ends();
            from.beingRead.removeLast();
        }
        return begun.answers(here.application(), here.env(), here.ctx(), here.expected());
    }

    /** What was read {@code before}, all that it said being said again. */
    private Core again(Reading before) {
        alsoAsked(before.asked());
        functions.parts().restsOn(before.saidIn());
        before.said().run();
        if (before.refused() != null) {
            throw before.refused();
        }
        return before.read();
    }

    /** The reading of an application. What is held of it is held here and not where it is read,
     *  which stands on the call stack once for every application it is inside. */
    private final class Begun {

        private final long decided;
        private final int said = functions.said();
        private final Map<BindingId, OneTypeForABinding.Known> here = new HashMap<>();
        private final Said saidIn = new Said();
        private final PartsOfABody.Place place = functions.parts().opensInto(saidIn);
        private Core read;
        private RuntimeException refused;

        private Begun(Scope env) {
            decided = askedOfDecisions(env);
            asked.addLast(here);
        }

        private void ends() {
            if (place != null) {
                place.close();
            }
            asked.removeLast();
            alsoAsked(here);
        }

        /** What it was read as, held for whatever comes to it again. */
        private Core answers(Hir.Expr application, Scope env, CheckContext ctx, Type expected) {
            if (askedOfDecisions(env) == decided) {
                readings.computeIfAbsent(application, _ -> new ArrayList<>(1))
                        .add(new Reading(env, expected, ctx.within(), ctx.lineage(), here, read,
                                refused, functions.saidSince(said), saidIn));
            }
            if (refused != null) {
                throw refused;
            }
            return read;
        }
    }

    /** Says the application being read asked what one standing in it did. */
    private void alsoAsked(Map<BindingId, OneTypeForABinding.Known> inside) {
        if (!asked.isEmpty()) {
            inside.forEach(asked.getLast()::putIfAbsent);
        }
    }

    /** How often what the applications around one in {@code env} decide was asked from inside. */
    private static long askedOfDecisions(Scope env) {
        return env.decisions() == null ? 0 : env.decisions().askedFromInside();
    }

    private Reading before(Hir.Expr application, Scope env, CheckContext ctx, Type expected) {
        List<Reading> before = readings.get(application);
        if (before == null) {
            return null;
        }
        Set<BindingId> names = named.computeIfAbsent(application, ApplicationsRead::namedIn);
        for (Reading each : before) {
            if (Objects.equals(each.expected(), expected)
                    && each.env().readAgain() == env.readAgain()
                    && each.env().variablesOpen() == env.variablesOpen()
                    && names.stream().allMatch(name -> Objects.equals(each.env().typeOf(name),
                            env.typeOf(name)))
                    && each.asked().entrySet().stream().allMatch(function ->
                            function.getValue().equals(functions.known(function.getKey())))
                    && each.within().equals(ctx.within())
                    && each.lineage().equals(ctx.lineage())) {
                return each;
            }
        }
        return null;
    }

    /** Every binding a name in {@code e} reads. One bound inside is held by no scope {@code e} is
     *  read in, and tells no two of them apart. */
    static Set<BindingId> namedIn(Hir.Expr e) {
        return namedIn(e, Set.of());
    }

    /** The same, but for what is named in those of {@code apart}, which are held by identity. */
    static Set<BindingId> namedIn(Hir.Expr e, Set<Hir.Expr> apart) {
        Set<BindingId> names = new HashSet<>();
        addNamedIn(e, apart, names);
        return names;
    }

    private static void addNamedIn(Hir.Expr e, Set<Hir.Expr> apart, Set<BindingId> to) {
        if (!apart.isEmpty() && apart.contains(e)) {
            return;
        }
        ValueName denotes = switch (e) {
            case Hir.Var.Denoting v -> v.denotes();
            case Hir.Apply call when call.answered() != null -> call.answered().denotes();
            case Hir.Expansion ex -> ex.callee();
            default -> null;
        };
        if (denotes instanceof ValueName.Local local) {
            to.add(local.id());
        }
        if (e instanceof Hir.Expansion ex) {
            // Read against the signature, and no child of what runs.
            ex.given().forEach(given -> addNamedIn(given.value(), apart, to));
        }
        Hir.forEachChild(e, child -> addNamedIn(child, apart, to));
    }
}
