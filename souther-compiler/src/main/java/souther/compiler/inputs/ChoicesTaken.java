package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.numeric.LinearForm;
import souther.compiler.types.BindingId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
    static final ChoicesTaken NONE = new ChoicesTaken(1, null, Map.of(), Map.of());

    /**
     * What something settled is taken as: a value as another value, or as a number of the arguments
     * the call it is was given; what decides a choice as one of its arms.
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

        /** Of what decides a choice ({@link WhatDecides}), the arm a run takes, as the choice
         *  numbers them. */
        record AnArm(int part) implements TakenAs {}
    }

    /** What is settled on the way here: a value, as another value or a form, or what decides a
     *  choice, as the arm it comes out to. */
    sealed interface Settled permits ValueRead, WhatDecides {}

    /**
     * That {@code what} is taken as {@code as}, over what {@code older} says: a choice as the answer
     * of the arm the reading is on, a call of an operation defined by cases as what the case the
     * reading is on answers, what decides the choice as the arm.
     *
     * @param hash of this and everything older, worked out as it is made: a chain is asked for it
     *             wherever a reading is a key
     */
    private record Taken(Settled what, TakenAs as, Taken older, int hash) {

        Taken(Settled what, TakenAs as, Taken older) {
            this(what, as, older, 31 * (31 * what.hashCode() + as.hashCode())
                    + (older == null ? 0 : older.hash()));
        }

        /** Whether {@code one} and {@code other} take the same values as the same, newest first. */
        static boolean alike(Taken one, Taken other) {
            Taken mine = one;
            Taken theirs = other;
            while (mine != theirs) {
                if (mine == null || theirs == null || mine.hash != theirs.hash
                        || !mine.what.equals(theirs.what) || !mine.as.equals(theirs.as)) {
                    return false;
                }
                mine = mine.older;
                theirs = theirs.older;
            }
            return true;
        }
    }

    private final long readings;
    private final Taken taken;
    private final Map<BindingId, Long> widths;
    private final Map<ValueRead, Denotation> settled;
    private ChoicesTaken untaken;

    /**
     * What is taken on one way, and how many readings of a condition that makes it one of.
     *
     * @param readings how many readings of one condition reading it here is one of: the product of
     *                 how many values each closure on the way down is applied to, and how many arms
     *                 each choice taken on the way down has
     * @param taken    what each value is taken as, the latest first; null where none is
     * @param widths   for each parameter a closure on the way down was applied through, how many
     *                 values it is handed: the applications of closures are among {@code readings}
     *                 as the product of these, the rest being the arms of choices taken
     * @param settled  for each name that may hold one of several values where it is bound, the one
     *                 of them it is read as ({@link #settling}), with no choice of its own
     */
    private ChoicesTaken(long readings, Taken taken, Map<BindingId, Long> widths,
                         Map<ValueRead, Denotation> settled) {
        this.readings = readings;
        this.taken = taken;
        this.widths = Map.copyOf(widths);
        this.settled = Map.copyOf(settled);
        long applications = applicationsNotThrough(Set.of());
        if (readings % applications != 0) {
            throw new IllegalStateException("the applications of closures are among the"
                    + " readings a reading is one of, and so a factor of them: "
                    + applications + " of " + readings);
        }
    }

    long readings() {
        return readings;
    }

    /** What {@code e}, read in {@code here}, is taken as, or null where it is not taken. */
    TakenAs of(Core e, BindingEnvironment here) {
        if (taken == null) {
            return null;
        }
        // Asked of every expression read, and nearly always of one at no place a choice is of: what
        // its names are is worked out only where it is.
        Object place = ValueRead.placeOf(e);
        for (Taken at = taken; at != null; at = at.older()) {
            if (at.what() instanceof ValueRead value && value.isAt(place)
                    && value.equals(here.valueOf(e))) {
                return at.as();
            }
        }
        return null;
    }

    /** Which arm {@code what} comes out to on the way here, or null where nothing on it says. */
    Integer armOf(WhatDecides what) {
        for (Taken at = taken; at != null; at = at.older()) {
            if (at.as() instanceof TakenAs.AnArm(int part) && at.what().equals(what)) {
                return part;
            }
        }
        return null;
    }

    /** Whether something on the way here says which arm of a choice is taken. */
    boolean decidesAny() {
        for (Taken at = taken; at != null; at = at.older()) {
            if (at.as() instanceof TakenAs.AnArm) {
                return true;
            }
        }
        return false;
    }

    /** These, and {@code what} taken as {@code as}, on one of {@code arms} readings for each these
     *  are on. */
    ChoicesTaken taking(Settled what, TakenAs as, int arms) {
        return new ChoicesTaken(readings * arms, new Taken(what, as, taken), widths, settled);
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
        return new ChoicesTaken(readings, taken, widths, wider);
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
        return value.on(new ChoicesTaken(readings, taken, widths, others));
    }

    /** Whether some name is read as one of the values it may hold. */
    boolean settlesAny() {
        return !settled.isEmpty();
    }

    /** These, with nothing taken as another value or a form. */
    ChoicesTaken untaken() {
        if (taken == null) {
            return this;
        }
        if (untaken == null) {
            untaken = new ChoicesTaken(readings, null, widths, settled);
        }
        return untaken;
    }

    /** These, on one of {@code readings} readings, the ones beyond these being applications of a
     *  closure handed as many values through each parameter as {@code through} says. */
    ChoicesTaken onEachApplication(long readings, Map<BindingId, Long> through) {
        Map<BindingId, Long> wider = new HashMap<>(widths);
        through.forEach((binding, width) -> wider.merge(binding, width, (a, b) -> a * b));
        return new ChoicesTaken(readings, taken, wider, settled);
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
        return this == other || (other instanceof ChoicesTaken that && readings == that.readings
                && widths.equals(that.widths) && Taken.alike(taken, that.taken)
                && settled.equals(that.settled));
    }

    @Override
    public int hashCode() {
        return Objects.hash(readings, taken == null ? 0 : taken.hash(), widths, settled);
    }

    @Override
    public String toString() {
        List<Settled> values = new ArrayList<>();
        for (Taken at = taken; at != null; at = at.older()) {
            values.add(at.what());
        }
        return "ChoicesTaken[readings=" + readings + ", taken=" + values + ", settled="
                + settled.keySet() + "]";
    }
}
