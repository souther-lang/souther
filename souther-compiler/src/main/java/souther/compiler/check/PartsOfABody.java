package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The parts one reading of a body came to, for reading again only those that rest on a function that
 * came to take more.
 *
 * <p>The body is a part, and inside it so is what a {@code let} binds and each expression that may
 * be of one type whatever those inside it are of ({@link #standsApart}). What a part gave the
 * functions it uses is held with it, and is replaced by what it gives when it is read again. So all
 * that every use gives is in hand after each round, as it is after a reading of the whole body, and
 * is weighed by the same rule ({@link OneTypeForABinding#settleByWhatChanged}). A round reads each
 * part after those inside it and after the bindings it names, at what was settled before the round,
 * and what a use gives in it is told to no other use before it ends.
 *
 * <p>A part is read again where a function it asks of took more, where a name it reads is bound to
 * another type, or where a part inside it comes to another type. Read again, it takes each part
 * inside it that none of this is so of as that was.
 *
 * <p>What is read while the variables of an application are being settled is no part of its own: it
 * may say something of those variables, which are the application's. It is read again with the part
 * that application is.
 *
 * <p>What the rounds settle is all they are for. The body is read whole after them, and what it
 * comes to and what it is refused for are that reading's to say. A round in which a part is refused,
 * or that comes to anything a reading of the whole body would have to weigh otherwise, is dropped,
 * and that reading takes over from the round before it.
 */
final class PartsOfABody {

    /** What was said while something was read, in the order it was. */
    private sealed interface Entry permits Gave, Said {}

    private record Gave(OneTypeForABinding.Parameter parameter, Type given) implements Entry {}

    /** What reading a part, or something inside one that is read once and answered again, said, but
     *  for what the parts inside it did. */
    static final class Said implements Entry {
        private final List<Entry> entries = new ArrayList<>();
        /** What was read and put back, or answered again: it gives nothing, and what it rests on is
         *  rested on all the same. */
        private final List<Said> restsOn = new ArrayList<>();
        private final Set<BindingId> asked = new HashSet<>();
        private final Set<BindingId> bodies = new HashSet<>();
    }

    /**
     * How a part is read.
     *
     * @param in    reads it in a scope
     * @param comes what whatever stands around it takes from it: the {@link Scope.Binding} it
     *              makes, or the type it is of
     * @param here  what it was read as, for a reader in another scope where it comes to the same
     */
    record Reader<T>(Function<Scope, T> in, Function<T, Object> comes,
                     BiFunction<T, Scope, T> here) {}

    private static final class Part {
        private final Hir.Expr at;
        private final Part around;
        private Scope env;
        private Type expected;
        private Reader<?> reader;
        /** Where it stands among the parts: after those inside it, and before what follows it. */
        private int order;
        private Said said = new Said();
        private Object read;
        private Object came;
        /** The parts inside it and in no other inside it, by where they stand. */
        private Map<Hir.Expr, Part> inside = new IdentityHashMap<>();
        /** The same by the reading of it before the one being made. */
        private Map<Hir.Expr, Part> before = Map.of();
        private Map<OneTypeForABinding.Parameter, Set<Type>> gives = Map.of();
        /** Every name read in it, or null until that is asked. */
        private Set<BindingId> names;
        private boolean gone;

        private Part(Hir.Expr at, Part around) {
            this.at = at;
            this.around = around;
        }

        private void isRead(Scope env, Type expected, Reader<?> reader) {
            this.env = env;
            this.expected = expected;
            this.reader = reader;
        }

        /** The {@code let} whose binding it makes, or null where it makes none. The body is a part
         *  as an expression, a {@code let} or not. */
        private Hir.LetIn let() {
            return (around != null && at instanceof Hir.LetIn li) ? li : null;
        }

        /** The binding it makes, or null where it makes none. */
        private BindingId binds() {
            return let() == null ? null : let().binder().id();
        }

        /** The expression that is read for it. */
        private Hir.Expr whole() {
            return let() == null ? at : let().value();
        }

        private Set<BindingId> names() {
            if (names == null) {
                names = ApplicationsRead.namedIn(whole());
            }
            return names;
        }

        /** The names read in it and in no part inside it. */
        private Set<BindingId> ownNames() {
            return ApplicationsRead.namedIn(whole(), wholes(inside.values()));
        }
    }

    private static Set<Hir.Expr> wholes(Collection<Part> of) {
        Set<Hir.Expr> all = Collections.newSetFromMap(new IdentityHashMap<>());
        of.forEach(each -> all.add(each.whole()));
        return Collections.unmodifiableSet(all);
    }

    private final OneTypeForABinding functions;
    private final WrittenOver writtenOver;
    /** The body, or null until it is read. */
    private Part body;
    /** The part being read, or null outside the body. */
    private Part within;
    /** What is being read says what it does here, or null where no part is being read. */
    private Said now;
    /** Whether what is read now is no part of its own, but of the one it is read in. */
    private boolean whole;
    private int met;
    /** Whether anything but the body was read, or gave a function something. */
    private boolean readOutside;
    private Rounds rounds;

    PartsOfABody(OneTypeForABinding functions, WrittenOver writtenOver) {
        this.functions = functions;
        this.writtenOver = writtenOver;
    }

    /** Begins a reading of the whole body. */
    void clear() {
        body = null;
        within = null;
        now = null;
        whole = false;
        met = 0;
        readOutside = false;
    }

    /**
     * Whether {@code e} is read as a part where it is come to as an expression: the body, which is
     * come to outside every part, and what may be of the type it was where something inside it is of
     * another. A collection or a tuple is of another type with what it holds, a {@code let} is what
     * its body is, and neither they nor what stands in none keeps anything from being read again.
     */
    boolean standsApart(Hir.Expr e) {
        return within == null || switch (e) {
            case Hir.Apply _, Hir.Expansion _, Hir.Match _, Hir.If _, Hir.IfConstructed _,
                 Hir.Binary _, Hir.NewData _, Hir.FieldAccess _, Hir.TupleGet _ -> true;
            default -> false;
        };
    }

    /** What {@code reader} makes of {@code at} in {@code env}, where {@code expected} is taken, held
     *  as a part. */
    <T> T reading(Hir.Expr at, Scope env, Type expected, Reader<T> reader) {
        if (whole || env.decisions() != null || !functions.readsTheWholeForItsUses()) {
            return reader.in().apply(env);
        }
        if (within == null) {
            if (body != null) {
                readOutside = true;
                return reader.in().apply(env);
            }
            body = new Part(at, null);
            body.isRead(env, expected, reader);
            return firstRead(body, reader);
        }
        Part once = within.inside.get(at);
        if (once != null) {
            // Come to again in one reading of what is around it. Read as it was, all it says is
            // said; read as anything else, it is of what it stands in.
            boolean alike = once.env == env && Objects.equals(once.expected, expected);
            return asAWhole(alike ? new Said() : now, () -> reader.in().apply(env));
        }
        Part part = rounds == null ? new Part(at, within) : within.before.get(at);
        if (part == null || part.gone) {
            return asAWhole(now, () -> reader.in().apply(env));
        }
        if (rounds != null && rounds.standsAsItWas(part, env, expected)) {
            inside(part);
            @SuppressWarnings("unchecked")   // what is read at one place is read by one reader
            T read = (T) part.read;
            return reader.here().apply(read, env);
        }
        part.isRead(env, expected, reader);
        T read;
        try {
            read = rounds == null ? firstRead(part, reader) : rounds.readInside(part, reader);
        } catch (CompileException | Unanswerable refused) {
            now.restsOn.add(all(part));
            part.gone = true;
            throw refused;
        }
        inside(part);
        return read;
    }

    /** Says that {@code part} stands in what is being read. Where that is put back it gives nothing,
     *  and what is being read rests on it as on what it read itself. */
    private void inside(Part part) {
        Map<Hir.Expr, Part> parts = within.inside;
        Said here = now;
        parts.put(part.at, part);
        writtenOver.wrote(() -> {
            parts.remove(part.at);
            here.restsOn.add(all(part));
        });
    }

    /** What {@code part} and those inside it said. */
    private static Said all(Part part) {
        Said all = new Said();
        all.restsOn.add(part.said);
        part.inside.values().forEach(each -> all.restsOn.add(all(each)));
        return all;
    }

    private <T> T firstRead(Part part, Reader<T> reader) {
        T read = readAs(part, part.said, reader, part.env);
        part.order = met++;
        return read;
    }

    /** What {@code reader} makes of {@code part} in {@code env}, which says what it does in
     *  {@code said}. */
    private <T> T readAs(Part part, Said said, Reader<T> reader, Scope env) {
        Part around = within;
        Said saidAround = now;
        within = part;
        now = said;
        try {
            T read = reader.in().apply(env);
            part.read = read;
            part.came = reader.comes().apply(read);
            return read;
        } finally {
            within = around;
            now = saidAround;
        }
    }

    private <T> T asAWhole(Said said, Supplier<T> reading) {
        boolean wholeAround = whole;
        Said around = now;
        whole = true;
        now = said;
        try {
            return reading.get();
        } finally {
            whole = wholeAround;
            now = around;
        }
    }

    /** Says that what is being read gives {@code parameter} a value of type {@code given}. */
    void gives(OneTypeForABinding.Parameter parameter, Type given) {
        if (now == null) {
            readOutside = true;
            return;
        }
        says(new Gave(parameter, given));
    }

    private void says(Entry entry) {
        Said here = now;
        here.entries.add(entry);
        writtenOver.wrote(() -> {
            if (here.entries.removeLast() instanceof Said dropped) {
                here.restsOn.add(dropped);
            }
        });
    }

    /** Says that what is being read asks what is known of {@code function}. */
    void asks(BindingId function) {
        if (now != null) {
            now.asked.add(function);
        }
    }

    /** Says that what is being read asks what the body of {@code function} comes to. */
    void asksTheBodyOf(BindingId function) {
        if (now != null) {
            now.bodies.add(function);
        }
    }

    /** Runs {@code reading}, saying in {@code said} what it says. */
    void into(Said said, Runnable reading) {
        if (now == null) {
            reading.run();
            return;
        }
        Said around = now;
        now = said;
        try {
            reading.run();
        } finally {
            now = around;
            says(said);
        }
    }

    /** The same, where what is read is held to be answered to whatever asks for it, and so is of
     *  each of those as a whole. */
    void intoOneHeld(Said said, Runnable reading) {
        asAWhole(now, () -> {
            into(said, reading);
            return null;
        });
    }

    /** Says again what was {@code said}, that being said already in this reading of the body. */
    void again(Said said) {
        if (now != null) {
            says(said);
        }
    }

    /** Says that what is being read rests on what was {@code said}, which gives nothing here. */
    void restsOn(Said said) {
        if (now != null) {
            now.restsOn.add(said);
        }
    }

    /**
     * Settles what the functions take by reading again, round after round, the parts that rest on
     * one that came to take more, {@code moved} being what did by the end of the reading of the
     * whole body. Ends where nothing moves, or where a round is dropped.
     */
    void settle(Set<OneTypeForABinding.Parameter> moved) {
        if (readOutside || body == null) {
            return;
        }
        rounds = new Rounds();
        try {
            Set<OneTypeForABinding.Parameter> last = rounds.canBegin() ? moved : null;
            while (last != null && !last.isEmpty()) {
                last = rounds.next(last);
            }
        } finally {
            rounds = null;
        }
    }

    private final class Rounds {

        private final Map<BindingId, Set<Part>> naming = new HashMap<>();
        private final Map<BindingId, Set<Part>> asking = new HashMap<>();
        private final Map<BindingId, Set<Part>> readingTheBody = new HashMap<>();
        /** What each part gives each parameter, by the order the parts stand in. */
        private final Map<OneTypeForABinding.Parameter, NavigableMap<Integer, Set<Type>>> given =
                new HashMap<>();
        /** The bindings that came to another type than the whole body was read with. */
        private final Map<BindingId, Scope.Binding> bound = new HashMap<>();
        /** The parts this round is still to read. */
        private final NavigableMap<Integer, Part> toRead = new TreeMap<>();
        /** The parts being read, the innermost last. */
        private final Deque<Part> reading = new ArrayDeque<>();
        /** The parameters that this round has something else said of than the last. */
        private final Set<OneTypeForABinding.Parameter> changed = new LinkedHashSet<>();

        /** Whether the parts may be read again apart: each binding a part makes stands for the
         *  parts naming it as that part made it. */
        boolean canBegin() {
            List<Part> all = new ArrayList<>();
            addAll(body, all);
            Map<BindingId, Object> made = new HashMap<>();
            for (Part part : all) {
                if (part.binds() != null && made.put(part.binds(), part.came) != null) {
                    return false;
                }
            }
            for (Part part : all) {
                for (BindingId name : part.ownNames()) {
                    Object by = made.get(name);
                    if (by != null && part.env.holds(name)
                            && part.env.bindings().get(name) != by) {
                        return false;
                    }
                }
                holds(part);
            }
            changed.clear();
            return true;
        }

        private static void addAll(Part part, List<Part> to) {
            to.add(part);
            part.inside.values().forEach(each -> addAll(each, to));
        }

        private static void add(Map<BindingId, Set<Part>> to, BindingId of, Part part) {
            to.computeIfAbsent(of, _ -> new LinkedHashSet<>()).add(part);
        }

        /** Has {@code part} give what it said when it was last read and nothing else, and be read
         *  again for what it then rested on. */
        private void holds(Part part) {
            part.ownNames().forEach(each -> add(naming, each, part));
            addRestedOn(part.said, part, newSaidSet());
            Map<OneTypeForABinding.Parameter, Set<Type>> gives = new LinkedHashMap<>();
            addGiven(part.said, gives, newSaidSet());
            nowGives(part, gives);
        }

        private void nowGives(Part part, Map<OneTypeForABinding.Parameter, Set<Type>> gives) {
            part.gives.keySet().forEach(each -> {
                if (!gives.containsKey(each)) {
                    given.get(each).remove(part.order);
                    changed.add(each);
                }
            });
            gives.forEach((parameter, types) -> {
                if (!types.equals(part.gives.get(parameter))) {
                    given.computeIfAbsent(parameter, _ -> new TreeMap<>()).put(part.order, types);
                    changed.add(parameter);
                }
            });
            part.gives = gives;
        }

        /** Says that {@code part} is no longer come to, nor what stands inside it. */
        private void leaves(Part part) {
            nowGives(part, Map.of());
            part.gone = true;
            part.inside.values().forEach(this::leaves);
        }

        private static Set<Said> newSaidSet() {
            return Collections.newSetFromMap(new IdentityHashMap<>());
        }

        private static void addGiven(Said said, Map<OneTypeForABinding.Parameter, Set<Type>> to,
                                     Set<Said> met) {
            if (!met.add(said)) {
                return;
            }
            for (Entry each : said.entries) {
                switch (each) {
                    case Gave gave -> to.computeIfAbsent(gave.parameter(),
                            _ -> new LinkedHashSet<>()).add(gave.given());
                    case Said inside -> addGiven(inside, to, met);
                }
            }
        }

        private void addRestedOn(Said said, Part part, Set<Said> met) {
            if (!met.add(said)) {
                return;
            }
            said.asked.forEach(each -> add(asking, each, part));
            said.bodies.forEach(each -> add(readingTheBody, each, part));
            said.restsOn.forEach(each -> addRestedOn(each, part, met));
            for (Entry each : said.entries) {
                if (each instanceof Said inside) {
                    addRestedOn(inside, part, met);
                }
            }
        }

        /** One round, after which the parameters it answers take more, or null where it is
         *  dropped. */
        Set<OneTypeForABinding.Parameter> next(Set<OneTypeForABinding.Parameter> moved) {
            changed.clear();
            changed.addAll(moved);
            for (OneTypeForABinding.Parameter each : moved) {
                readAfter(-1, asking.get(each.function()));
            }
            while (!toRead.isEmpty()) {
                Part part = toRead.pollFirstEntry().getValue();
                if (part.gone) {
                    continue;
                }
                Scope env = part.env;
                for (BindingId name : part.names()) {
                    Scope.Binding is = bound.get(name);
                    if (is != null && env.holds(name)) {
                        env = env.withNow(name, is);
                    }
                }
                part.env = env;
                functions.forgetsApplications();
                try {
                    readAgain(part, part.reader);
                } catch (CompileException | Unanswerable _) {
                    return null;   // the reading of the whole body says what for
                }
            }
            return functions.settleByWhatChanged(changed, this::givenTo);
        }

        private void readAfter(int order, Set<Part> of) {
            if (of != null) {
                of.stream().filter(each -> each.order > order && !each.gone
                                && !reading.contains(each))
                        .forEach(each -> toRead.put(each.order, each));
            }
        }

        /** Whether {@code part}, come to in {@code env} where {@code expected} is taken, is what it
         *  was last read as. */
        boolean standsAsItWas(Part part, Scope env, Type expected) {
            return !toRead.containsKey(part.order) && Objects.equals(part.expected, expected)
                    && part.names().stream().allMatch(name -> Objects.equals(
                            env.bindings().get(name),
                            bound.getOrDefault(name, part.env.bindings().get(name))));
        }

        /** Reads {@code part} again inside the one around it. */
        <T> T readInside(Part part, Reader<T> reader) {
            toRead.remove(part.order);
            return readAgain(part, reader);
        }

        private <T> T readAgain(Part part, Reader<T> reader) {
            Object came = part.came;
            part.before = part.inside;
            part.inside = new IdentityHashMap<>();
            Said said = new Said();
            reading.addLast(part);
            T read;
            try {
                read = readAs(part, said, reader, part.env);
            } finally {
                reading.removeLast();
                part.said = said;
            }
            part.before.values().stream().filter(each -> part.inside.get(each.at) != each)
                    .forEach(this::leaves);
            part.before = Map.of();
            holds(part);
            comesTo(part, !part.came.equals(came));
            return read;
        }

        /** Has what rests on {@code part}, read again, be read again after it, where that came to
         *  {@code another} type than it was. */
        private void comesTo(Part part, boolean another) {
            BindingId binds = part.binds();
            if (binds == null) {
                if (another && part.around != null && !reading.contains(part.around)) {
                    toRead.put(part.around.order, part.around);
                }
                return;
            }
            if (another) {
                bound.put(binds, (Scope.Binding) part.came);
                readAfter(part.order, naming.get(binds));
                readAfter(part.order, asking.get(binds));
            }
            readAfter(part.order, readingTheBody.get(binds));
        }

        /** All that the uses of a function give {@code parameter}, in the order they stand in. */
        private Set<Type> givenTo(OneTypeForABinding.Parameter parameter) {
            Set<Type> all = new LinkedHashSet<>();
            given.getOrDefault(parameter, Collections.emptyNavigableMap()).values()
                    .forEach(all::addAll);
            return Collections.unmodifiableSet(all);
        }
    }
}
