package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.numeric.LinearForm;
import souther.compiler.types.BindingId;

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
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * What a reading takes choices as on the way it is on, and how many readings of one condition that
 * makes it one of.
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

    /** No choice taken, on the one reading a condition has then. */
    static final ChoicesTaken NONE =
            new ChoicesTaken(1, Map.of(), Map.of(), Map.of(), Map.of());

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

    private final long readings;
    private final Map<ValueRead, TakenAs> taken;
    private final Map<WhatDecides, HowItCameOut> cameOut;
    private final Map<BindingId, Long> widths;
    private final Map<ValueRead, Denotation> settled;
    private final int hash;
    private ChoicesTaken untaken;
    /** {@link #bearingOn}, by what the value asked of turns on, once it was asked: the set is the
     *  one kept of the value, so a value read here again is read in the same reading. No part of
     *  what this is. */
    private volatile Map<Object, ChoicesTaken> narrowed;

    /**
     * What is taken on one way, and how many readings of a condition that makes it one of.
     *
     * @param readings how many readings of one condition reading it here is one of: the product of
     *                 how many values each closure on the way down is applied to, and how many arms
     *                 each choice taken on the way down has
     * @param taken    what each value is taken as: a choice as the answer of the arm the reading is
     *                 on, a call of an operation defined by cases as what the case the reading is
     *                 on answers
     * @param cameOut  how each value that decides a choice came out, on the arms entered
     * @param widths   for each parameter a closure on the way down was applied through, how many
     *                 values it is handed: the applications of closures are among {@code readings}
     *                 as the product of these, the rest being the arms of choices taken
     * @param settled  for each name that may hold one of several values where it is bound, the one
     *                 of them it is read as ({@link #settling}), with no choice of its own
     */
    private ChoicesTaken(long readings, Map<ValueRead, TakenAs> taken,
                         Map<WhatDecides, HowItCameOut> cameOut, Map<BindingId, Long> widths,
                         Map<ValueRead, Denotation> settled) {
        this.readings = readings;
        this.taken = Map.copyOf(taken);
        this.cameOut = Map.copyOf(cameOut);
        this.widths = Map.copyOf(widths);
        this.settled = Map.copyOf(settled);
        this.hash = Objects.hash(readings, spread(this.taken), spread(this.cameOut), this.widths,
                this.settled);
        long applications = applicationsNotThrough(Set.of());
        if (readings % applications != 0) {
            throw new IllegalStateException("the applications of closures are among the"
                    + " readings a reading is one of, and so a factor of them: "
                    + applications + " of " + readings);
        }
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

    long readings() {
        return readings;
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

    /** How {@code what} came out on the way here, or null where nothing on it says. */
    HowItCameOut of(WhatDecides what) {
        return cameOut.get(what);
    }

    /** Whether something on the way here says how what decides a choice came out. */
    boolean decidesAny() {
        return !cameOut.isEmpty();
    }

    /** These, and {@code what} taken as {@code as}, on one of {@code arms} readings for each these
     *  are on. */
    ChoicesTaken taking(ValueRead what, TakenAs as, int arms) {
        Map<ValueRead, TakenAs> wider = new HashMap<>(taken);
        wider.put(what, as);
        return new ChoicesTaken(readings * arms, wider, cameOut, widths, settled);
    }

    /** These, and that each of {@code how} came out as it says. */
    ChoicesTaken knowing(Map<WhatDecides, HowItCameOut> how) {
        if (how.isEmpty()) {
            return this;
        }
        Map<WhatDecides, HowItCameOut> wider = new HashMap<>(cameOut);
        how.forEach((what, as) -> wider.merge(what, as, HowItCameOut::and));
        return wider.equals(cameOut) ? this
                : new ChoicesTaken(readings, taken, wider, widths, settled);
    }

    /** Whether nothing is settled of any value here. */
    boolean settlesNothing() {
        return taken.isEmpty() && cameOut.isEmpty() && settled.isEmpty();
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
        Map<Object, ChoicesTaken> known = narrowed;
        if (known == null) {
            known = Collections.synchronizedMap(new IdentityHashMap<>());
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
        Set<Settled> all = new HashSet<>(own.of());
        Deque<Denotation> standingIn = new ArrayDeque<>(standingInFor(own.of()));
        while (!standingIn.isEmpty()) {
            WhatAValueTurnsOn.On each = turnsOn.apply(standingIn.pop());
            if (each.anything()) {
                return this;
            }
            Set<Settled> further = new HashSet<>(each.of());
            further.removeAll(all);
            all.addAll(further);
            standingIn.addAll(standingInFor(further));
        }
        if (all.containsAll(taken.keySet()) && all.containsAll(cameOut.keySet())
                && all.containsAll(settled.keySet())) {
            return this;
        }
        return new ChoicesTaken(readings, only(taken, all), only(cameOut, all), widths,
                only(settled, all));
    }

    /** The values read in the place of those of {@code values} taken as another or read as one of
     *  several. */
    private List<Denotation> standingInFor(Set<Settled> values) {
        List<Denotation> out = new ArrayList<>();
        taken.forEach((what, as) -> {
            if (values.contains(what) && as instanceof TakenAs.AValue(Denotation other)) {
                out.add(other);
            }
        });
        settled.forEach((what, as) -> {
            if (values.contains(what)) {
                out.add(as);
            }
        });
        return Collections.unmodifiableList(out);
    }

    /** These, with nothing settled of a value that reads one of {@code names}. */
    ChoicesTaken apartFrom(Set<BindingId> names) {
        Set<Settled> kept = new HashSet<>();
        Stream.of(taken.keySet(), cameOut.keySet(), settled.keySet()).flatMap(Set::stream)
                .filter(each -> !each.value().reads(names)).forEach(kept::add);
        return kept.size() == taken.size() + cameOut.size() + settled.size() ? this
                : new ChoicesTaken(readings, only(taken, kept), only(cameOut, kept), widths,
                        only(settled, kept));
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
        return new ChoicesTaken(readings, taken, cameOut, widths, wider);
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
        return value.on(new ChoicesTaken(readings, taken, cameOut, widths, others));
    }

    /** Whether some name is read as one of the values it may hold. */
    boolean settlesAny() {
        return !settled.isEmpty();
    }

    /** These, with nothing taken as another value or a form. */
    ChoicesTaken untaken() {
        if (taken.isEmpty() && cameOut.isEmpty()) {
            return this;
        }
        if (untaken == null) {
            untaken = new ChoicesTaken(readings, Map.of(), Map.of(), widths, settled);
        }
        return untaken;
    }

    /** These, on one of {@code readings} readings, the ones beyond these being applications of a
     *  closure handed as many values through each parameter as {@code through} says. */
    ChoicesTaken onEachApplication(long readings, Map<BindingId, Long> through) {
        Map<BindingId, Long> wider = new HashMap<>(widths);
        through.forEach((binding, width) -> wider.merge(binding, width, (a, b) -> a * b));
        return new ChoicesTaken(readings, taken, cameOut, wider, settled);
    }

    /** How many of the readings are the applications of closures through parameters other than
     *  {@code turnedOn}. */
    long applicationsNotThrough(Set<BindingId> turnedOn) {
        long product = 1;
        for (Map.Entry<BindingId, Long> each : widths.entrySet()) {
            if (each.getValue() < 1) {
                throw new IllegalStateException("a parameter is handed some value: " + each);
            }
            if (!turnedOn.contains(each.getKey())) {
                product *= each.getValue();
            }
        }
        return product;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof ChoicesTaken that && hash == that.hash
                && readings == that.readings && widths.equals(that.widths)
                && taken.equals(that.taken) && cameOut.equals(that.cameOut)
                && settled.equals(that.settled));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "ChoicesTaken[readings=" + readings + ", taken=" + taken.keySet() + ", cameOut="
                + cameOut + ", settled=" + settled.keySet() + "]";
    }
}
