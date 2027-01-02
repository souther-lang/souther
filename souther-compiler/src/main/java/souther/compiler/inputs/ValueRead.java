package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A value: an expression, and what each name it reads is.
 *
 * <p>Neither alone is one. A closure's body is one expression however many elements the closure is
 * applied to, and an arm binds one name however often it is entered. And the whole of what an
 * expression is read in ({@link Denotation}) is more than the value: a name bound beside the ones
 * it reads makes no other value of it. So the values it is made of are held and no more: of an
 * expression, each name it reads; of a name, what it was given, and where it is an element and no
 * one value, the containers it is one of. What decides a choice is told one step further, by how it
 * is worked out of which values, and not by the node that is written ({@link #workedOut}).
 *
 * <p><b>Two are equal where they are one value, and there is no other way two values are told
 * apart.</b> An expression works out its answer and nothing else, so two written alike, reading the
 * same, are one value wherever each is written. What a choice is taken of ({@link ChoicesTaken})
 * and what an answer kept is taken again for ({@link Denotation#isReadAs}) are both asked of this,
 * so that what is one value to either is one to the other: a choice taken of one of two equal
 * values is taken of both.
 *
 * <p>Held by the environment it was worked out in, once for each expression and each name
 * ({@link BindingEnvironment#valueOf}), so that a value many others are made of is one of these.
 * Two found alike are not gone into again ({@link KnownAlike}). How many names stand between a
 * value and what it is made of is a model's to say, so neither making one nor comparing two goes
 * down a call for each.
 */
final class ValueRead implements ChoicesTaken.Settled {

    /** What an expression or a name is of the tree ({@link #placeOf}), or what works the value out
     *  ({@link #workedOut}). */
    private final Object place;
    /** Of a name, what is said of it apart from the values it is made of. */
    private final List<Object> said;
    private final List<ValueRead> parts;
    /** Whether which of the two parts is which says nothing of the value. */
    private final boolean aPair;
    private final int hash;
    private final KnownAlike equalTo = new KnownAlike();

    private ValueRead(Object place, List<Object> said, List<ValueRead> parts) {
        this(place, said, parts, false);
    }

    private ValueRead(Object place, List<Object> said, List<ValueRead> parts, boolean aPair) {
        this.place = place;
        this.said = said;
        this.parts = List.copyOf(parts);
        this.aPair = aPair;
        int h = 31 * (place instanceof Core node ? Core.hashWithoutWalking(node) : place.hashCode())
                + said.hashCode();
        for (ValueRead each : parts) {
            h = (aPair ? h : 31 * h) + each.hash;
        }
        this.hash = h;
    }

    /** The value {@code how} works out of {@code parts}, wherever it is written: {@code how} says
     *  nothing of where, and works out one answer of the same values. */
    static ValueRead workedOut(Object how, List<ValueRead> parts) {
        return new ValueRead(how, List.of(), parts);
    }

    /** The same, of two values {@code how} says one thing of whichever way round they are. */
    static ValueRead workedOutOfAPair(Object how, ValueRead one, ValueRead other) {
        return new ValueRead(how, List.of(), List.of(one, other), true);
    }

    /** What {@code e} is of the tree, whatever type it stands as: the node, or for a name what binds
     *  it, since a name is the value it is wherever it is written. */
    static Object placeOf(Core e) {
        Core node = Core.withoutStanding(e);
        return node instanceof Core.Read name ? name.binding() : node;
    }

    /** Whether this is at {@code place}, as any value equal to this is. */
    boolean isAt(Object place) {
        return this.place.equals(place);
    }

    /** What was answered of the values of one environment. */
    static final class Known<A> {

        private final Map<BindingId, A> names = new ConcurrentHashMap<>();
        private final Map<Object, A> nodes =
                Collections.synchronizedMap(new IdentityHashMap<>());

        A at(Object place) {
            return place instanceof BindingId name ? names.get(name) : nodes.get(place);
        }

        void keep(Object place, A made) {
            if (place instanceof BindingId name) {
                names.put(name, made);
            } else {
                nodes.put(place, made);
            }
        }
    }

    /** What is at a place, read in an environment. */
    record Asked(Object place, BindingEnvironment here) {

        ValueRead known() {
            return here.valuesRead().at(place);
        }

        /** The name this is, as it is met there; null where it is none. */
        NameMet nameMet() {
            return place instanceof BindingId name ? new NameMet(name, here) : null;
        }
    }

    /** Which value what is at a place is, by what is there and which value each name it reads is. */
    private static final OfEachValue<Asked, ValueRead> BY_WHERE_IT_STANDS = new OfEachValue<>() {

        @Override
        public ValueRead known(Asked value) {
            return value.known();
        }

        @Override
        public void keep(Asked value, ValueRead made) {
            value.here().valuesRead().keep(value.place(), made);
        }

        @Override
        public NameMet nameMet(Asked value) {
            return value.nameMet();
        }

        @Override
        public Step<Asked, ValueRead> step(Asked value) {
            if (value.place() instanceof BindingId name) {
                MadeOf of = madeOf(name, value.here());
                return new Step<>(of.values(), made -> new ValueRead(name, of.said(), made));
            }
            return new Step<>(WhatABodyReads.freeIn((Core) value.place()).stream()
                    .map(name -> new Asked(name, value.here())).toList(),
                    made -> new ValueRead(value.place(), List.of(), made));
        }
    };

    /** What is said of a name apart from the values it is made of, and those values. */
    record MadeOf(List<Object> said, List<Asked> values) {}

    /**
     * What the name {@code name} is made of.
     *
     * <p>The value an application handed it is one of the values, and so is each container it is an
     * element of where nothing says which element it is. Where nothing on the way here bound it,
     * what the body binds it to beside the way is what its elements are read from
     * ({@link BindingEnvironment#boundAnywhereInTheBody}).
     */
    static MadeOf madeOf(BindingId name, BindingEnvironment here) {
        List<Asked> parts = new ArrayList<>();
        WhatANameIs held = here.holdingOf(name);
        List<Object> itself = held.saidWith(given -> {
            parts.add(new Asked(placeOf(given.value()), given.at().names()));
            return "a value";
        });
        int given = parts.size();
        Core handed = here.handedTo(name);
        if (handed != null) {
            parts.add(new Asked(placeOf(handed), here));
        } else if (held.at().isEmpty()) {
            here.handedFrom(name).forEach(each ->
                    parts.add(new Asked(placeOf(each.container()), here)));
            if (parts.isEmpty() && here.boundAnywhereInTheBody(name) instanceof Core beside) {
                parts.add(new Asked(placeOf(beside), here));
            }
        }
        return new MadeOf(List.of(itself, given, handed != null), parts);
    }

    /** The value what is at {@code place} ({@link #placeOf}) is in {@code here}. */
    static ValueRead of(Object place, BindingEnvironment here) {
        return BY_WHERE_IT_STANDS.of(new Asked(place, here));
    }

    /** What works this value out, where it is a {@code kind}; null where it is anything else. */
    <T> T of(Class<T> kind) {
        return kind.isInstance(place) ? kind.cast(place) : null;
    }

    @Override
    public ValueRead value() {
        return this;
    }

    /** Whether this is made, however far down, of what one of {@code names} is. */
    boolean reads(Set<BindingId> names) {
        Set<ValueRead> met = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<ValueRead> open = new ArrayDeque<>();
        open.push(this);
        while (!open.isEmpty()) {
            ValueRead each = open.pop();
            if (each.place instanceof BindingId name && names.contains(name)) {
                return true;
            }
            if (met.add(each)) {
                each.parts.forEach(open::push);
            }
        }
        return false;
    }

    /** The values this is made of. */
    List<ValueRead> parts() {
        return parts;
    }

    /** Two values held against each other, and how many of the values they are made of were found
     *  alike so far. */
    private static final class Comparing {

        private final ValueRead one;
        private final ValueRead other;
        private int alike;
        /** Whether the parts are held each against the other's other one. */
        private boolean crossed;

        Comparing(ValueRead one, ValueRead other) {
            this.one = one;
            this.other = other;
        }

        /** The part of the other value the next part of the one is held against. */
        ValueRead theirs() {
            return other.parts.get(crossed ? 1 - alike : alike);
        }

        /** Whether there is another way round to hold the parts, which is then the one taken. */
        boolean turnsRound() {
            boolean turns = one.aPair && !crossed;
            crossed |= turns;
            alike = 0;
            return turns;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ValueRead that)) {
            return false;
        }
        if (equalTo.to(that.equalTo)) {
            return true;
        }
        if (!isAlikeButForItsParts(that)) {
            return false;
        }
        Deque<Comparing> open = new ArrayDeque<>();
        open.push(new Comparing(this, that));
        while (!open.isEmpty()) {
            Comparing last = open.peek();
            if (last.alike == last.one.parts.size()) {
                last.one.equalTo.foundTo(last.other.equalTo);
                open.pop();
                if (!open.isEmpty()) {
                    open.peek().alike++;
                }
                continue;
            }
            ValueRead mine = last.one.parts.get(last.alike);
            ValueRead theirs = last.theirs();
            if (mine == theirs || mine.equalTo.to(theirs.equalTo)) {
                last.alike++;
            } else if (mine.isAlikeButForItsParts(theirs)) {
                open.push(new Comparing(mine, theirs));
            } else {
                // Two values are unlike where a part is, but for a pair not yet turned round.
                while (!open.isEmpty() && !open.peek().turnsRound()) {
                    open.pop();
                }
                if (open.isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isAlikeButForItsParts(ValueRead that) {
        return hash == that.hash && parts.size() == that.parts.size()
                && aPair == that.aPair && said.equals(that.said)
                && place.equals(that.place);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return place + (parts.isEmpty() ? ""
                : " made of " + parts.stream().map(each -> each.place).toList());
    }
}
