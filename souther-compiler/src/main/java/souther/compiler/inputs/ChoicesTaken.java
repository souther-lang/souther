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
import java.util.function.Predicate;
import java.util.stream.Collectors;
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
            new ChoicesTaken(1, Map.of(), RunsWhere.EVERY, Map.of(), Map.of(), Set.of());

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
    private final RunsWhere here;
    private final Map<BindingId, Long> widths;
    private final Map<ValueRead, Denotation> settled;
    private final Set<Split> splits;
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
     *                 how many values each closure on the way down is applied to, and how many ways
     *                 the choices it is split on the way down by tell the runs apart
     * @param taken    what each value is taken as: a choice as the answer of the arm the reading is
     *                 on, a call of an operation defined by cases as what the case the reading is
     *                 on answers
     * @param here     the runs that entered the arms entered
     * @param widths   for each parameter a closure on the way down was applied through, how many
     *                 values it is handed: the applications of closures are among {@code readings}
     *                 as the product of these, the rest being the arms of choices taken
     * @param settled  for each name that may hold one of several values where it is bound, the one
     *                 of them it is read as ({@link #settling}), with no choice of its own
     * @param splits   what the choices it is split by told apart, each with no question another
     *                 asks: how many ways each of them comes to is a factor of {@code readings}
     */
    private ChoicesTaken(long readings, Map<ValueRead, TakenAs> taken,
                         RunsWhere here, Map<BindingId, Long> widths,
                         Map<ValueRead, Denotation> settled, Set<Split> splits) {
        this.readings = readings;
        this.taken = Map.copyOf(taken);
        this.here = here;
        this.widths = Map.copyOf(widths);
        this.settled = Map.copyOf(settled);
        this.splits = Set.copyOf(splits);
        this.hash = Objects.hash(readings, spread(this.taken), spread(here.where()), this.widths,
                this.settled, this.splits);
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

    /** Whether some run here is among {@code runs}. */
    boolean meets(RunsWhere runs) {
        return !here.and(runs).isNone();
    }

    /** Whether something on the way here says how what decides a choice came out. */
    boolean decidesAny() {
        return !here.equals(RunsWhere.EVERY);
    }

    /** These, and {@code what} taken as {@code as}, on one of {@code arms} readings for each these
     *  are on. */
    ChoicesTaken taking(ValueRead what, TakenAs as, int arms) {
        Map<ValueRead, TakenAs> wider = new HashMap<>(taken);
        wider.put(what, as);
        return new ChoicesTaken(readings * arms, wider, here, widths, settled, splits);
    }

    /** These, on the runs here that are among {@code runs}. */
    ChoicesTaken knowing(RunsWhere runs) {
        RunsWhere fewer = here.and(runs);
        return fewer.equals(here) ? this
                : new ChoicesTaken(readings, taken, fewer, widths, settled, splits);
    }

    /**
     * What some choices told apart, as the runs of each way they can come out together.
     *
     * @param ways the runs of each way, no run among two of them
     */
    private record Split(Set<RunsWhere> ways) {

        Split {
            ways = Set.copyOf(ways);
        }

        Set<WhatDecides<?>> asked() {
            return RunsWhere.askedOf(List.copyOf(ways));
        }

        /** The ways the choices of this and of {@code other} come out together on some run. */
        Split and(Split other) {
            return new Split(ways.stream().flatMap(one -> other.ways.stream().map(one::and))
                    .filter(both -> !both.isNone()).collect(Collectors.toSet()));
        }
    }

    /**
     * These, on one of the readings there are where each is split by a choice whose arms are taken
     * by the runs {@code arms}.
     *
     * <p>A choice tells runs apart by what it asks. Beside one that asks something else it makes as
     * many readings of each as it has arms, and beside one asking the same it makes of the two
     * together as many as there are ways for both to come out: a run on an arm of the one is on
     * some arms of the other and not on the rest.
     */
    ChoicesTaken splitInto(List<RunsWhere> arms) {
        Split all = new Split(Set.copyOf(arms));
        if (all.ways().size() < arms.size()) {
            // Nothing is said that tells two of the arms apart, so nor is which goes with what.
            return new ChoicesTaken(readings * arms.size(), taken, here, widths, settled, splits);
        }
        Set<Split> others = new HashSet<>(splits);
        long before = 1;
        for (Split each : splits) {
            if (!Collections.disjoint(each.asked(), RunsWhere.askedOf(arms))) {
                others.remove(each);
                before *= each.ways().size();
                all = all.and(each);
            }
        }
        others.add(all);
        return new ChoicesTaken(readings / before * all.ways().size(), taken, here, widths,
                settled, others);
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
        if (all.containsAll(taken.keySet()) && all.containsAll(here.asked())
                && all.containsAll(settled.keySet())
                && splits.stream().allMatch(each -> !Collections.disjoint(each.asked(), all))) {
            return this;
        }
        return new ChoicesTaken(readings, only(taken, all), here.only(all), widths,
                only(settled, all), splits.stream().filter(each ->
                        !Collections.disjoint(each.asked(), all)).collect(Collectors.toSet()));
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
        Predicate<Settled> apart = each -> !each.value().reads(names);
        Stream.of(taken.keySet(), here.asked(), settled.keySet()).flatMap(Set::stream)
                .filter(apart).forEach(kept::add);
        Set<Split> apartFromThem = splits.stream().filter(each ->
                each.asked().stream().allMatch(apart)).collect(Collectors.toSet());
        return (kept.size() == taken.size() + here.asked().size() + settled.size()
                && apartFromThem.size() == splits.size()) ? this
                : new ChoicesTaken(readings, only(taken, kept), here.only(kept), widths,
                        only(settled, kept), apartFromThem);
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
        return new ChoicesTaken(readings, taken, here, widths, wider, splits);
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
        return value.on(new ChoicesTaken(readings, taken, this.here, widths, others, splits));
    }

    /** Whether some name is read as one of the values it may hold. */
    boolean settlesAny() {
        return !settled.isEmpty();
    }

    /** These, with nothing taken as another value or a form. */
    ChoicesTaken untaken() {
        if (taken.isEmpty() && !decidesAny() && splits.isEmpty()) {
            return this;
        }
        if (untaken == null) {
            untaken = new ChoicesTaken(readings, Map.of(), RunsWhere.EVERY, widths, settled,
                    Set.of());
        }
        return untaken;
    }

    /** These, on one of {@code readings} readings, the ones beyond these being applications of a
     *  closure handed as many values through each parameter as {@code through} says. */
    ChoicesTaken onEachApplication(long readings, Map<BindingId, Long> through) {
        Map<BindingId, Long> wider = new HashMap<>(widths);
        through.forEach((binding, width) -> wider.merge(binding, width, (a, b) -> a * b));
        return new ChoicesTaken(readings, taken, here, wider, settled, splits);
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
                && taken.equals(that.taken) && here.equals(that.here)
                && settled.equals(that.settled) && splits.equals(that.splits));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "ChoicesTaken[readings=" + readings + ", taken=" + taken.keySet() + ", here="
                + here + ", settled=" + settled.keySet() + "]";
    }
}
