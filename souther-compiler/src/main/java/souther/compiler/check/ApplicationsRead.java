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
 * as deep as all the bodies it is made of together. An application deeper than that is read first,
 * from where the outermost one is ({@link #readsFromHere}), and what it stands in is read after it.
 *
 * <p>Only one that names no function and binds none is. What a function takes is found from its
 * uses in the order the body has them, so a use read before those it comes after would not be told
 * what they say. One that does is read where it stands: how deep a function is read is
 * {@link OneTypeForABinding}'s to say.
 */
final class ApplicationsRead {

    /** What an application was read as, in {@code env} and where {@code expected} is taken: what
     *  was known of each function it {@code asked} of, and what says again what it said of them.
     *  One that was {@code refused} said what it did before that, and was {@code read} as nothing. */
    private record Reading(Scope env, Type expected, List<BindingOwner> within,
                           OccurrenceLineage lineage,
                           Map<BindingId, OneTypeForABinding.Known> asked, Core read,
                           CompileException refused, Runnable said,
                           Said saidIn) {}

    private final OneTypeForABinding functions;
    private final Map<Hir.Expr, List<Reading>> readings = new IdentityHashMap<>();
    /** What each application read more than once names, which is asked of no other. */
    private final Map<Hir.Expr, Set<BindingId>> named = new IdentityHashMap<>();
    /** What was known of each function that each application being read asked of, when it first
     *  did, the innermost application last. */
    private final Deque<Map<BindingId, OneTypeForABinding.Known>> asked = new ArrayDeque<>();

    /** Where the reading of an application inside others starts from, or null outside them all. */
    private From from;

    /** An application to be read by {@code reader}, and what it is read in. */
    private record ToRead(Hir.Expr application, Scope env, CheckContext ctx, Type expected,
                          Supplier<Core> reader) {}

    /** The outermost of the applications being read, {@code deep} expressions down where so many
     *  functions were {@code standing}, and each application that was put off to be read from
     *  there. The {@code next} of them is the one last come to. */
    private static final class From {
        private final int deep;
        private final int standing;
        private final Set<Hir.Expr> putOff = Collections.newSetFromMap(new IdentityHashMap<>());
        /** Abandons what is read from there, for the next to be read before it. */
        private final ReadBeforeWhatItStandsIn deeper = new ReadBeforeWhatItStandsIn();
        private ToRead next;

        private From(OneTypeForABinding functions) {
            deep = functions.deep();
            standing = functions.standingHere();
        }

        /** Whether what is read from there is read in the scope of the functions that stand now. */
        private boolean reaches(OneTypeForABinding functions) {
            return standing == functions.standingHere();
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
        ApplicationsRead applications = ctx.functions().applications();
        Reading before = applications.before(application, env, ctx, expected);
        if (before != null) {
            return applications.again(before);
        }
        ToRead here = new ToRead(application, env, ctx, expected, reader);
        From from = applications.from;
        if (from == null || !from.reaches(ctx.functions())) {
            return applications.readsFromHere(here);
        }
        if (ctx.functions().deep() - from.deep <= StructuralCost.MAX) {
            return applications.reads(here);
        }
        if (from.putOff.add(application) && !hasToDoWithAFunction(application, env)) {
            from.next = here;
            throw from.deeper;
        }
        // It is not what it comes to where it is read before. What is too deep in it is read from
        // it.
        return applications.readsFromHere(here);
    }

    /**
     * What {@code outermost} is read as, each application too deep in it being read before it.
     *
     * <p>One read before is only read: what it says is said by what it stands in, which comes to it
     * again and is answered by that reading. So is what it is refused for.
     */
    private Core readsFromHere(ToRead outermost) {
        From before = from;
        from = new From(functions);
        Deque<ToRead> toRead = new ArrayDeque<>();
        try {
            while (true) {
                Runnable unread = functions.mark();
                try {
                    if (toRead.isEmpty()) {
                        return reads(outermost);
                    }
                    readsAhead(toRead.getFirst());
                    toRead.removeFirst();
                } catch (ReadBeforeWhatItStandsIn deeper) {
                    if (deeper != from.deeper) {
                        throw deeper;
                    }
                    toRead.addFirst(from.next);
                }
                unread.run();
            }
        } finally {
            from = before;
        }
    }

    private void readsAhead(ToRead ahead) {
        try {
            var _ = reads(ahead);
        } catch (CompileException | Unanswerable _) {
            // what it stands in is, where it comes to it
        }
    }

    /** Whether {@code application} names a function that is bound around it in {@code env}, or binds
     *  one. It is walked on no call stack, being as deep as it is. */
    private static boolean hasToDoWithAFunction(Hir.Expr application, Scope env) {
        Deque<Hir.Expr> inside = new ArrayDeque<>();
        inside.push(application);
        while (!inside.isEmpty()) {
            Hir.Expr e = inside.pop();
            if (FunctionsAnswered.bindsOneHere(e)
                    || (localNamedBy(e) instanceof BindingId name
                            && env.typeOf(name) instanceof Type is && Type.holdsAFunction(is))) {
                return true;
            }
            if (e instanceof Hir.Expansion ex) {
                ex.given().forEach(given -> inside.push(given.value()));
            }
            Hir.forEachChild(e, inside::push);
        }
        return false;
    }

    private Core reads(ToRead here) {
        Begun begun = new Begun(here.env());
        try {
            begun.read = here.reader().get();
        } catch (CompileException e) {
            begun.refused = e;
        } finally {
            begun.ends();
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
        private CompileException refused;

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
        if (localNamedBy(e) instanceof BindingId name) {
            to.add(name);
        }
        if (e instanceof Hir.Expansion ex) {
            // Read against the signature, and no child of what runs.
            ex.given().forEach(given -> addNamedIn(given.value(), apart, to));
        }
        Hir.forEachChild(e, child -> addNamedIn(child, apart, to));
    }

    /** The binding that {@code e} itself names, or null where it names none. */
    private static BindingId localNamedBy(Hir.Expr e) {
        ValueName denotes = switch (e) {
            case Hir.Var.Denoting v -> v.denotes();
            case Hir.Apply call when call.answered() != null -> call.answered().denotes();
            case Hir.Expansion ex -> ex.callee();
            default -> null;
        };
        return denotes instanceof ValueName.Local local ? local.id() : null;
    }
}
