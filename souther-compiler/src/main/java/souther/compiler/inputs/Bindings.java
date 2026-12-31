package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.types.BindingId;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * What each name bound on the way to a reading holds: a value, and the reading the binding was made
 * in.
 *
 * <p>One table for whatever binds a name — a {@code let}, an arm, an attempt, a call handing a
 * parameter an argument, an application handing one an element — because what binding one is does
 * not turn on which it was: the name stands for that value, read in the names in force there. Which
 * it was is kept beside the value ({@link How}), for a reader whose question is about that.
 *
 * <p>The binding made last wins where a name was bound more than once, as a body a call enters
 * inside itself binds its parameters.
 */
final class Bindings {

    /** How a name came to hold what it holds. */
    enum How {

        /** What the body gave it: a {@code let}, or an arm naming what was matched. */
        GIVEN_BY_THE_BODY,

        /** What an {@code if ... as} built, which the name stands for only where the building
         *  succeeded. */
        BUILT_BY_AN_ATTEMPT,

        /** What a call, an application of a closure or an arm opening a value handed it. */
        HANDED_OVER
    }

    /**
     * What a name holds, whichever way it came to.
     *
     * @param as the value, and the reading the binding was made in, with no choice taken there:
     *           which choices are taken is the reader's to say ({@link ChoicesTaken})
     */
    record Bound(Denotation as, How how) {

        Bound {
            as = as.on(ChoicesTaken.NONE);
        }
    }

    /**
     * What a name was handed, hashed by the value too, as its hash is worked out once: two calls of
     * one body bind the same names, and differ in what they were handed and in nothing else.
     */
    private static int hashOf(BindingId name, Bound bound) {
        return bound.how() == How.HANDED_OVER ? name.hashCode() ^ bound.as().hashCode()
                : name.hashCode();
    }

    /** One entering of a body, told from every other and from nothing else. */
    private static final class Entered {}

    static final Bindings NONE = new Bindings(Map.of(), null, false, 0, new Entered());

    /**
     * How many bindings are kept beside the table before they are written into a new one.
     *
     * <p>Going inside a binding is done once for every {@code let} between a walk's start and the
     * name it asks about, so the cost of one is the cost of a chain of them squared. A table copied
     * at each is what that square is made of; a few kept apart and searched newest first are what
     * keeps a lookup as short as the number kept, and the table is copied once for that many.
     */
    private static final int KEPT_APART = 16;

    /** One binding, over the ones made before it. */
    private record Layer(BindingId name, Bound bound, Layer older, int depth) {}

    /** What was bound before {@link #newest}, in the order it was. */
    private final Map<BindingId, Bound> table;
    private final Layer newest;
    private final boolean anyHandedOver;
    /** The sum of {@link #hashOf} over what each name holds, kept as each is bound. */
    private final int hash;
    /** The body last entered on the way here: by a call, or by what handed a name of it a value.
     *  No part of what these are. */
    private final Entered entered;
    private volatile Map<BindingId, Bound> whole;

    private Bindings(Map<BindingId, Bound> table, Layer newest, boolean anyHandedOver, int hash,
                     Entered entered) {
        this.table = table;
        this.newest = newest;
        this.anyHandedOver = anyHandedOver;
        this.hash = hash;
        this.entered = entered;
    }

    /** These, in a body entered here. */
    Bindings inABodyEntered() {
        return new Bindings(table, newest, anyHandedOver, hash, new Entered());
    }

    /**
     * Which entering of a body these are the names in force after. One body entered twice binds its
     * names twice, so a walk that met a name comes back to the same one only where this is the same
     * as well ({@link BindingTrail}).
     */
    Object entered() {
        return entered;
    }

    /** These, with {@code name} holding {@code bound}. */
    Bindings with(BindingId name, Bound bound) {
        int depth = newest == null ? 1 : newest.depth() + 1;
        Layer inner = new Layer(name, bound, newest, depth);
        Bound was = of(name);
        boolean handed = bound.how() == How.HANDED_OVER;
        int wider = hash - (was == null ? 0 : hashOf(name, was)) + hashOf(name, bound);
        Entered within = handed ? new Entered() : entered;
        return depth <= KEPT_APART
                ? new Bindings(table, inner, anyHandedOver || handed, wider, within)
                : new Bindings(written(table, inner), null, anyHandedOver || handed, wider,
                        within);
    }

    /** What {@code name} holds, or null where nothing bound it on the way here. */
    Bound of(BindingId name) {
        for (Layer layer = newest; layer != null; layer = layer.older()) {
            if (layer.name().equals(name)) {
                return layer.bound();
            }
        }
        return table.get(name);
    }

    /** Whether any name here was handed what it holds. */
    boolean anyHandedOver() {
        return anyHandedOver;
    }

    /** Every name bound and what it holds, in the order each was bound to that. */
    Map<BindingId, Bound> each() {
        Map<BindingId, Bound> made = whole;
        if (made == null) {
            made = newest == null ? table : written(table, newest);
            whole = made;
        }
        return made;
    }

    /**
     * {@code table} with the bindings of {@code newest} and the layers older than it written into
     * it, the nearest binding of a name winning. Sized for every binding it will hold, and handed
     * out unmodifiable: whatever was made from these shares it.
     */
    private static Map<BindingId, Bound> written(Map<BindingId, Bound> table, Layer newest) {
        Layer[] inOrder = new Layer[newest.depth()];
        for (Layer layer = newest; layer != null; layer = layer.older()) {
            inOrder[layer.depth() - 1] = layer;
        }
        LinkedHashMap<BindingId, Bound> wider =
                LinkedHashMap.newLinkedHashMap(table.size() + inOrder.length);
        wider.putAll(table);
        for (Layer layer : inOrder) {
            wider.putLast(layer.name(), layer.bound());
        }
        return Collections.unmodifiableMap(wider);
    }

    /**
     * Whether these and {@code that} bind the same names, each to the same value the same way, read
     * in readings {@code readAlike} says are alike.
     *
     * <p>Asked of the names in the order they were bound. A value is read in the names bound before
     * its own, so by the time a pair of readings is asked of, the ones the two hold have been, and
     * comparing two chains goes no deeper than one binding however long they are.
     */
    boolean alike(Bindings that, BiPredicate<InputReads, InputReads> readAlike) {
        if (this == that) {
            return true;
        }
        Map<BindingId, Bound> mine = each();
        Map<BindingId, Bound> theirs = that.each();
        if (mine == theirs) {
            return true;
        }
        if (mine.size() != theirs.size()) {
            return false;
        }
        for (Map.Entry<BindingId, Bound> each : mine.entrySet()) {
            Bound one = each.getValue();
            Bound other = theirs.get(each.getKey());
            if (one != other && (other == null || one.how() != other.how()
                    || !sameValue(one.as().value(), other.as().value())
                    || !readAlike.test(one.as().at(), other.as().at()))) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameValue(Core one, Core other) {
        return one == other || one.equals(other);
    }

    /**
     * A hash of the parts of what {@link #alike} compares that are cheap to hash.
     *
     * <p>What the body gave a name is hashed by the name alone: a value is a tree, and an
     * environment made at every name a reading follows would walk every tree bound on the way at
     * each. What a name was handed is hashed as well ({@link #hashOf}).
     */
    int hashOfWhatIsBound() {
        return hash;
    }

    @Override
    public String toString() {
        return each().keySet().toString();
    }
}
