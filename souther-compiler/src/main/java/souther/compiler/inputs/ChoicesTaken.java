package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.numeric.LinearForm;
import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * What a reading takes choices as on the way it is on, and how many values each closure on the way
 * was applied to.
 *
 * <p>Apart from the names a reading holds, because the two change for different reasons. What a name
 * stands for is settled where it was bound, and nothing bound after it answers for it; what a choice
 * is taken as holds of whatever is read under it, wherever that was bound. So a value is read in the
 * names it was bound under and with the choices of the reading it is reached from, and neither has to
 * be worked out of the other.
 *
 * <p><b>A choice is of a value, and is told by it.</b> Where a node or a name comes round again as
 * another value — on another application of the closure it is written in, or bound again — nothing
 * taken before is taken of it; and wherever the value a choice is of is reached, through whatever
 * name or written out again, it is taken ({@link ValueRead}). So two of these that are equal take
 * the same of every value there is to ask after.
 *
 * <p>A value, compared by which values it takes and what it takes them as. What one is taken as is
 * held in the names it stands in and with no choice of its own: the choices in force where it is met
 * are this whole value, so a chain of them holds each once.
 */
final class ChoicesTaken {

    /** No choice taken, on no application. */
    static final ChoicesTaken NONE =
            new ChoicesTaken(Map.of(), RunsWhere.EVERY, Map.of(), Map.of());

    /**
     * What something settled is taken as: a value as another value, or as a number of the arguments
     * the call it is was given.
     */
    sealed interface TakenAs {

        /** Another value, in the names it stands in. */
        record AValue(Denotation value) implements TakenAs {

            public AValue {
                value = value.on(NONE);
            }
        }

        /** A form of the values the call the node is was given, read where the call stands. */
        record AFormOfItsArguments(LinearForm<Core> form) implements TakenAs {}
    }

    /** What something is settled of on the way here: a value taken as another or a form, a name
     *  read as one of the values it may hold, or what decides a choice. */
    sealed interface Settled permits ValueRead, WhatDecides {

        /** The value it is settled of. */
        ValueRead value();
    }

    private final Map<ValueRead, TakenAs> taken;
    private final RunsWhere here;
    private final Map<BindingId, Long> widths;
    private final Map<ValueRead, Denotation> settled;
    private final int hash;
    private ChoicesTaken untaken;
    /** {@link #bearingOn}, by what the value asked of turns on, once it was asked: there is one
     *  kept of each value, so a value read here again is read in the same reading. No part of what
     *  this is. */
    private volatile Map<WhatAValueTurnsOn.On, ChoicesTaken> narrowed;
    /** What is settled here of what each value asked of turns on ({@link #settledOf}). No part of
     *  what this is. */
    private volatile Map<WhatAValueTurnsOn.On, Set<Settled>> settledOf;

    /**
     * What is taken on one way.
     *
     * @param taken   what each value is taken as: a choice as the answer of the arm the reading is
     *                on, a call of an operation defined by cases as what the case the reading is
     *                on answers
     * @param here    the runs that entered the arms entered
     * @param widths  for each parameter a closure on the way down was applied through, how many
     *                values it is handed: which application the reading is on is one of as many as
     *                the product of these
     * @param settled for each name that may hold one of several values where it is bound, the one
     *                of them it is read as ({@link #settling}), with no choice of its own
     */
    private ChoicesTaken(Map<ValueRead, TakenAs> taken, RunsWhere here,
                         Map<BindingId, Long> widths, Map<ValueRead, Denotation> settled) {
        this.taken = Map.copyOf(taken);
        this.here = here;
        this.widths = Map.copyOf(widths);
        this.settled = Map.copyOf(settled);
        this.hash = Objects.hash(spread(this.taken), spread(here.where()), this.widths,
                this.settled);
    }

    /** A hash of {@code of} that tells two apart where one holds of each key what the other holds
     *  of the next: readings kept by these differ in nothing else. */
    private static int spread(Map<?, ?> of) {
        int all = 0;
        for (Map.Entry<?, ?> each : of.entrySet()) {
            int one = (31 * each.getKey().hashCode() + each.getValue().hashCode()) * 0x9E3779B9;
            all += one ^ (one >>> 15);
        }
        return all;
    }

    /** What {@code e}, read in {@code here}, is taken as, or null where it is not taken. */
    TakenAs of(Core e, BindingEnvironment here) {
        if (taken.isEmpty()) {
            return null;
        }
        // Asked of every expression read, and nearly always of one at no place a choice is of: what
        // its names are is worked out only where it is.
        Object place = ValueRead.placeOf(e);
        for (ValueRead each : taken.keySet()) {
            if (each.isAt(place)) {
                return taken.get(here.valueOf(e));
            }
        }
        return null;
    }

    /** The numbers of those of {@code arms} some run here takes. */
    BitSet met(RunsWhere.OfEachArm arms) {
        return arms.met(here);
    }

    /** Whether something on the way here says how what decides a choice came out. */
    boolean decidesAny() {
        return !here.equals(RunsWhere.EVERY);
    }

    /** These, and {@code what} taken as {@code as}. */
    ChoicesTaken taking(ValueRead what, TakenAs as) {
        Map<ValueRead, TakenAs> wider = new HashMap<>(taken);
        wider.put(what, as);
        return new ChoicesTaken(wider, here, widths, settled);
    }

    /** These, on the runs here that are among {@code runs}. */
    ChoicesTaken knowing(RunsWhere runs) {
        RunsWhere fewer = here.and(runs);
        return fewer.equals(here) ? this
                : new ChoicesTaken(taken, fewer, widths, settled);
    }

    /** Whether nothing is settled of any value here. */
    boolean settlesNothing() {
        return taken.isEmpty() && !decidesAny() && settled.isEmpty();
    }

    /**
     * These, with what is settled of what {@code turnsOn} says a value turns on and of nothing
     * else. What a value is taken as is read in its place, so what that turns on is kept with it.
     */
    ChoicesTaken bearingOn(Denotation value, Function<Denotation, WhatAValueTurnsOn.On> turnsOn) {
        WhatAValueTurnsOn.On own = turnsOn.apply(value);
        if (own.anything()) {
            return this;
        }
        Map<WhatAValueTurnsOn.On, ChoicesTaken> known = narrowed;
        if (known == null) {
            known = new ConcurrentHashMap<>();
            narrowed = known;
        }
        ChoicesTaken before = known.get(own);
        if (before == null) {
            before = bearingOn(own, turnsOn);
            known.put(own, before);
        }
        return before;
    }

    private ChoicesTaken bearingOn(WhatAValueTurnsOn.On own,
                                   Function<Denotation, WhatAValueTurnsOn.On> turnsOn) {
        Set<Settled> all = new HashSet<>();
        Deque<WhatAValueTurnsOn.On> open = new ArrayDeque<>(List.of(own));
        while (!open.isEmpty()) {
            WhatAValueTurnsOn.On each = open.pop();
            if (each.anything()) {
                return this;
            }
            List<Settled> further = settledOf(each).stream().filter(all::add).toList();
            standingInFor(further).forEach(value -> open.push(turnsOn.apply(value)));
        }
        return keeping(all);
    }

    /**
     * What is settled here of what a value turning on {@code on} turns on. What is settled of two
     * values together is what is settled of either, so it is put together of what is settled of
     * each part, and a part two values share is gone through once.
     */
    private Set<Settled> settledOf(WhatAValueTurnsOn.On on) {
        Map<WhatAValueTurnsOn.On, Set<Settled>> known = settledOf;
        if (known == null) {
            known = new ConcurrentHashMap<>();
            settledOf = known;
        }
        return new SettledOfEach(this, known).of(on);
    }

    /** {@link #settledOf}, asked of each thing a value turns on. */
    private record SettledOfEach(ChoicesTaken here, Map<WhatAValueTurnsOn.On, Set<Settled>> kept)
            implements OfEachValue<WhatAValueTurnsOn.On, Set<Settled>> {

        @Override
        public Set<Settled> known(WhatAValueTurnsOn.On on) {
            return kept.get(on);
        }

        @Override
        public void keep(WhatAValueTurnsOn.On on, Set<Settled> settled) {
            kept.put(on, settled);
        }

        @Override
        public Step<WhatAValueTurnsOn.On, Set<Settled>> step(WhatAValueTurnsOn.On on) {
            return new Step<>(on.parts(), made -> {
                Set<Settled> widest = Set.of();
                for (Set<Settled> each : made) {
                    widest = each.size() > widest.size() ? each : widest;
                }
                Set<Settled> all = new HashSet<>();
                for (Set<Settled> each : made) {
                    if (each != widest) {
                        all.addAll(each);
                    }
                }
                for (Settled each : on.own()) {
                    if (here.settles(each)) {
                        all.add(each);
                    }
                }
                if (widest.containsAll(all)) {
                    return widest;
                }
                all.addAll(widest);
                return Collections.unmodifiableSet(all);
            });
        }
    }

    /** Whether anything is settled of {@code what} here. */
    private boolean settles(Settled what) {
        return switch (what) {
            case ValueRead value -> taken.containsKey(value) || settled.containsKey(value);
            case WhatDecides<?> asked -> here.where().containsKey(asked);
        };
    }

    /** These, with what is settled of {@code kept} and of nothing else, each of which something is
     *  settled of. */
    private ChoicesTaken keeping(Set<Settled> kept) {
        return Stream.of(taken.keySet(), here.asked(), settled.keySet())
                .allMatch(kept::containsAll) ? this
                : new ChoicesTaken(only(taken, kept), here.only(kept), widths,
                        only(settled, kept));
    }

    /** The values read in the place of those of {@code values} taken as another or read as one of
     *  several. */
    private List<Denotation> standingInFor(List<Settled> values) {
        List<Denotation> out = new ArrayList<>();
        for (Settled each : values) {
            if (each instanceof ValueRead value) {
                if (taken.get(value) instanceof TakenAs.AValue(Denotation other)) {
                    out.add(other);
                }
                if (settled.get(value) instanceof Denotation other) {
                    out.add(other);
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** These, with nothing settled of a value that reads one of {@code names}. */
    ChoicesTaken apartFrom(Set<BindingId> names) {
        Set<Settled> kept = new HashSet<>();
        Predicate<Settled> apart = each -> !each.value().reads(names);
        Stream.of(taken.keySet(), here.asked(), settled.keySet()).flatMap(Set::stream)
                .filter(apart).forEach(kept::add);
        return keeping(kept);
    }

    private static <K, V> Map<K, V> only(Map<K, V> of, Set<Settled> kept) {
        Map<K, V> out = new HashMap<>(of);
        out.keySet().retainAll(kept);
        return out;
    }

    /**
     * These, and {@code name}, a name, read as {@code value}, one of the values it may hold.
     *
     * <p>Which of them it is, is the reader's to say and not the binding's: where the name is bound
     * it may hold any of them, and a name bound to it before the reader said which holds the same
     * one. So it goes with the arms taken, and reaches every name whatever it was bound after.
     */
    ChoicesTaken settling(ValueRead name, Denotation value) {
        Map<ValueRead, Denotation> wider = new HashMap<>(settled);
        wider.put(name, value.on(NONE));
        return new ChoicesTaken(taken, here, widths, wider);
    }

    /**
     * What the name {@code binding}, read in {@code here}, is read as, or null where these do not
     * say.
     *
     * <p>Read with these and without what they say of the name: the value was there for the name to
     * hold before the name was read as it, so the name in it is not this one.
     */
    Denotation settled(BindingId binding, BindingEnvironment here) {
        if (settled.isEmpty()) {
            return null;
        }
        ValueRead what = here.valueOf(binding);
        Denotation value = settled.get(what);
        if (value == null) {
            return null;
        }
        Map<ValueRead, Denotation> others = new HashMap<>(settled);
        others.remove(what);
        return value.on(new ChoicesTaken(taken, this.here, widths, others));
    }

    /** Whether some name is read as one of the values it may hold. */
    boolean settlesAny() {
        return !settled.isEmpty();
    }

    /** These, with nothing taken as another value or a form. */
    ChoicesTaken untaken() {
        if (taken.isEmpty() && !decidesAny()) {
            return this;
        }
        if (untaken == null) {
            untaken = new ChoicesTaken(Map.of(), RunsWhere.EVERY, widths, settled);
        }
        return untaken;
    }

    /** These, on one of the applications of a closure handed as many values through each parameter
     *  as {@code through} says. */
    ChoicesTaken onEachApplication(Map<BindingId, Long> through) {
        Map<BindingId, Long> wider = new HashMap<>(widths);
        through.forEach((binding, width) -> wider.merge(binding, width, (a, b) -> a * b));
        return new ChoicesTaken(taken, here, wider, settled);
    }

    /** How many applications of closures this is on one of. */
    long applications() {
        return applicationsThrough(widths.keySet());
    }

    /** How many of them differ in what was handed through one of {@code turnedOn}. */
    long applicationsThrough(Set<BindingId> turnedOn) {
        return widths.entrySet().stream().filter(each -> turnedOn.contains(each.getKey()))
                .mapToLong(Map.Entry::getValue).reduce(1, (a, b) -> a * b);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof ChoicesTaken that && hash == that.hash
                && widths.equals(that.widths)
                && taken.equals(that.taken) && here.equals(that.here)
                && settled.equals(that.settled));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "ChoicesTaken[taken=" + taken.keySet() + ", here="
                + here + ", settled=" + settled.keySet() + "]";
    }
}
