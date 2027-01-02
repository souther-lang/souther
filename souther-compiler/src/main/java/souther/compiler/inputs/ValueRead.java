package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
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
    private final int hash;
    private final KnownAlike equalTo = new KnownAlike();

    private ValueRead(Object place, List<Object> said, List<ValueRead> parts) {
        this.place = place;
        this.said = said;
        this.parts = List.copyOf(parts);
        int h = 31 * (place instanceof Core node ? Core.hashWithoutWalking(node) : place.hashCode())
                + said.hashCode();
        for (ValueRead each : parts) {
            h = 31 * h + each.hash;
        }
        this.hash = h;
    }

    /** The value {@code how} works out of {@code parts}, wherever it is written: {@code how} says
     *  nothing of where, and works out one answer of the same values. */
    static ValueRead workedOut(Object how, List<ValueRead> parts) {
        return new ValueRead(how, List.of(), parts);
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

    /** The values worked out in one environment. */
    static final class Known {

        private final Map<BindingId, ValueRead> names = new ConcurrentHashMap<>();
        private final Map<Object, ValueRead> nodes =
                Collections.synchronizedMap(new IdentityHashMap<>());

        ValueRead at(Object place) {
            return place instanceof BindingId name ? names.get(name) : nodes.get(place);
        }

        void keep(Object place, ValueRead made) {
            if (place instanceof BindingId name) {
                names.put(name, made);
            } else {
                nodes.put(place, made);
            }
        }
    }

    /** What is at a place, read in an environment. */
    private record Asked(Object place, BindingEnvironment here) {

        ValueRead known() {
            return here.valuesRead().at(place);
        }
    }

    /** A value being made, and as many of the values it is made of as were made so far. */
    private static final class Making {

        private final Asked of;
        private final List<Object> said;
        private final List<Asked> parts = new ArrayList<>();
        private final List<ValueRead> made = new ArrayList<>();

        Making(Asked of) {
            this.of = of;
            if (of.place() instanceof BindingId name) {
                this.said = saidOf(name, of.here());
            } else {
                this.said = List.of();
                for (BindingId name : WhatABodyReads.freeIn((Core) of.place())) {
                    parts.add(new Asked(name, of.here()));
                }
            }
        }

        /**
         * What is said of {@code name}, the values it is made of left to {@link #parts}.
         *
         * <p>The value an application handed it is one of them, and so is each container it is an
         * element of where nothing says which element it is. Where nothing on the way here bound
         * it, what the body binds it to beside the way is what its elements are read from
         * ({@link BindingEnvironment#boundAnywhereInTheBody}).
         */
        private List<Object> saidOf(BindingId name, BindingEnvironment here) {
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
            return List.of(itself, given, handed != null);
        }
    }

    /**
     * The value what is at {@code place} ({@link #placeOf}) is in {@code here}.
     *
     * <p>A value given is read in names bound before it, a container is written outside the closure
     * handed its elements, and what the body binds beside the way does not read the name it binds,
     * so this comes to an end. A name made of itself is a graph nothing here builds, and is raised
     * as one ({@link BindingTrail}).
     */
    static ValueRead of(Object place, BindingEnvironment here) {
        Asked asked = new Asked(place, here);
        ValueRead known = asked.known();
        if (known != null) {
            return known;
        }
        Deque<Making> open = new ArrayDeque<>();
        Set<NameMet> met = new HashSet<>();
        open.push(begun(asked, met));
        while (true) {
            Making last = open.peek();
            if (last.made.size() < last.parts.size()) {
                Asked next = last.parts.get(last.made.size());
                ValueRead part = next.known();
                if (part == null) {
                    open.push(begun(next, met));
                } else {
                    last.made.add(part);
                }
                continue;
            }
            ValueRead made = new ValueRead(last.of.place(), last.said, last.made);
            last.of.here().valuesRead().keep(last.of.place(), made);
            open.pop();
            if (open.isEmpty()) {
                return made;
            }
            open.peek().made.add(made);
            if (last.of.place() instanceof BindingId name) {
                met.remove(new NameMet(name, last.of.here()));
            }
        }
    }

    private static Making begun(Asked asked, Set<NameMet> met) {
        if (asked.place() instanceof BindingId name) {
            NameMet here = new NameMet(name, asked.here());
            if (!met.add(here)) {
                throw new BindingTrail.ReadThroughItself(here);
            }
        }
        return new Making(asked);
    }

    /** Two values held against each other, and how many of the values they are made of were found
     *  alike so far. */
    private static final class Comparing {

        private final ValueRead one;
        private final ValueRead other;
        private int alike;

        Comparing(ValueRead one, ValueRead other) {
            this.one = one;
            this.other = other;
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
            ValueRead theirs = last.other.parts.get(last.alike);
            if (mine == theirs || mine.equalTo.to(theirs.equalTo)) {
                last.alike++;
            } else if (mine.isAlikeButForItsParts(theirs)) {
                open.push(new Comparing(mine, theirs));
            } else {
                return false;
            }
        }
        return true;
    }

    private boolean isAlikeButForItsParts(ValueRead that) {
        return hash == that.hash && parts.size() == that.parts.size() && said.equals(that.said)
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
