package souther.compiler.check;

import souther.compiler.ast.Hir;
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
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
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
 * <p>Any other expression is held likewise where it is read before what it stands in, or stands so
 * deep that it may be ({@link ReadFromLessDeep}).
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
    /** What each application read more than once names from outside it, which is asked of no other. */
    private final Map<Hir.Expr, Set<BindingId>> named = new IdentityHashMap<>();
    /** What was known of each function that each application being read asked of, when it first
     *  did, the innermost application last. */
    private final Deque<Map<BindingId, OneTypeForABinding.Known>> asked = new ArrayDeque<>();
    private final ReadFromLessDeep fromLessDeep = new ReadFromLessDeep(this);

    ApplicationsRead(OneTypeForABinding functions) {
        this.functions = functions;
    }

    /** One that holds no reading, which this is where none was held. */
    ApplicationsRead anew() {
        return readings.isEmpty() ? this : new ApplicationsRead(functions);
    }

    /** Where the expressions these are read among are read from. */
    ReadFromLessDeep fromLessDeep() {
        return fromLessDeep;
    }

    /** Whether {@code e}, come to so, is answered by what it was read as before. */
    boolean holds(Hir.Expr e, Scope env, CheckContext ctx, Type expected) {
        return before(e, env, ctx, expected) != null;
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
        ApplicationsRead applications = ctx.functions().applications();
        Reading before = applications.before(application, env, ctx, expected);
        if (before != null) {
            return applications.again(before);
        }
        Begun begun = applications.new Begun(env);
        try {
            begun.read = reader.get();
        } catch (CompileException | Unanswerable e) {
            begun.refused = e;
        } finally {
            begun.ends();
        }
        return begun.answers(application, env, ctx, expected);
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
        Set<BindingId> names = namedFromOutside(application);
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

    /** Every binding a name in {@code e} reads that is not bound inside it. One that is is held by
     *  no scope {@code e} is read in, and tells no two of them apart. */
    private Set<BindingId> namedFromOutside(Hir.Expr e) {
        Set<BindingId> before = named.get(e);
        if (before != null) {
            return before;
        }
        Set<BindingId> names = new HashSet<>();
        Set<BindingId> bound = new HashSet<>();
        addNamedFromOutside(e, names, bound);
        names.removeAll(bound);
        named.put(e, names);
        return names;
    }

    private void addNamedFromOutside(Hir.Expr e, Set<BindingId> names, Set<BindingId> bound) {
        Set<BindingId> before = named.get(e);
        if (before != null) {
            names.addAll(before);
            return;
        }
        addNamedBy(e, names);
        HelperInliner.bindersOf(e, binder -> bound.add(binder.id()));
        forEachIn(e, each -> addNamedFromOutside(each, names, bound));
    }

    /** Every binding a name in {@code e} reads. */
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
        addNamedBy(e, to);
        forEachIn(e, each -> addNamedIn(each, apart, to));
    }

    /** Adds what {@code e} itself names. */
    private static void addNamedBy(Hir.Expr e, Set<BindingId> to) {
        ValueName denotes = switch (e) {
            case Hir.Var.Denoting v -> v.denotes();
            case Hir.Apply call when call.answered() != null -> call.answered().denotes();
            case Hir.Expansion ex -> ex.callee();
            default -> null;
        };
        if (denotes instanceof ValueName.Local local) {
            to.add(local.id());
        }
    }

    private static void forEachIn(Hir.Expr e, Consumer<Hir.Expr> each) {
        if (e instanceof Hir.Expansion ex) {
            // Read against the signature, and no child of what runs.
            ex.given().forEach(given -> each.accept(given.value()));
        }
        Hir.forEachChild(e, each);
    }
}
