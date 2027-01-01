package souther.compiler.inputs;

import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What each name in force at a reading is ({@link WhatANameIs}).
 *
 * <p>Made one binding at a time, each over the ones made before it, and never changed: a reading
 * further in shares all that a reading further out holds. A name bound more than once is what it was
 * bound to last, and nothing of what it was before.
 *
 * <p>A value, equal to another that holds the same of the same names, however each came to. What a
 * name holds is read in bindings made before its own, so these hold one another, and what two of
 * them share is reached along as many ways as there are names between: which are known equal is kept
 * ({@link KnownAlike}), which changes what a comparison costs and never what it answers.
 */
final class Bindings {

    /**
     * How many bindings are searched one by one before a table of them all is made.
     *
     * <p>A binding is made for every {@code let} between a walk's start and the name it asks about,
     * and a table copied at each is the length of that chain squared. A few searched newest first
     * keep a lookup as short as the number of them, and a table is made once for that many.
     */
    private static final int SEARCHED = 16;

    /** Everything bound up to the last of these a table was made at. */
    private final Map<BindingId, WhatANameIs> table;
    /** These without the last binding made, or null where none was made over the table. */
    private final Bindings older;
    private final BindingId name;
    private final WhatANameIs holding;
    /** How many bindings were made since the table. */
    private final int sinceTable;
    /** The last of these, this included, that is one looked for
     *  ({@link WhatANameIs#isLookedFor}), or null. */
    private final Bindings lookedFor;
    /** The sum over the names of what each is hashed to with what it holds, kept as each is bound. */
    private final int hash;
    private final KnownAlike equalTo = new KnownAlike();
    /** {@link #butForWhatIsHanded}, once it was asked. */
    private Bindings butForWhatIsHanded;

    private Bindings(Map<BindingId, WhatANameIs> table, Bindings older, BindingId name,
                     WhatANameIs holding, int sinceTable, int hash) {
        this.table = table;
        this.older = older;
        this.name = name;
        this.holding = holding;
        this.sinceTable = sinceTable;
        this.hash = hash;
        if (holding != null && holding.isLookedFor()) {
            this.lookedFor = this;
        } else {
            this.lookedFor = older == null ? null : older.lookedFor;
        }
    }

    /** Where each of {@code roots} stands at a position and nothing else is bound. */
    static Bindings standingAt(Map<BindingId, TermPath> roots) {
        Map<BindingId, WhatANameIs> table = LinkedHashMap.newLinkedHashMap(roots.size());
        int hash = 0;
        for (Map.Entry<BindingId, TermPath> each : roots.entrySet()) {
            WhatANameIs held = WhatANameIs.standingAt(each.getValue());
            table.put(each.getKey(), held);
            hash += hashOf(each.getKey(), held);
        }
        return new Bindings(Collections.unmodifiableMap(table), null, null, null, 0, hash);
    }

    private static int hashOf(BindingId name, WhatANameIs held) {
        return name.hashCode() ^ (31 * held.hashCode());
    }

    /** These, with {@code name} being {@code held} and nothing it was before. */
    Bindings with(BindingId name, WhatANameIs held) {
        WhatANameIs was = of(name);
        int wider = hash - (was == null ? 0 : hashOf(name, was)) + hashOf(name, held);
        if (sinceTable < SEARCHED) {
            return new Bindings(table, this, name, held, sinceTable + 1, wider);
        }
        Map<BindingId, WhatANameIs> all = each();
        all.remove(name);
        all.put(name, held);
        return new Bindings(Collections.unmodifiableMap(all), this, name, held, 0, wider);
    }

    /** What {@code name} is, or null where nothing on the way here bound it. */
    WhatANameIs of(BindingId name) {
        Bindings at = this;
        while (at.sinceTable > 0) {
            if (at.name.equals(name)) {
                return at.holding;
            }
            at = at.older;
        }
        return table.get(name);
    }

    /** Every name bound and what it is, in the order each was last bound: a new table, for whoever
     *  asks to add to. */
    private Map<BindingId, WhatANameIs> each() {
        Deque<Bindings> since = new ArrayDeque<>(SEARCHED);
        for (Bindings at = this; at.sinceTable > 0; at = at.older) {
            since.push(at);
        }
        LinkedHashMap<BindingId, WhatANameIs> all =
                LinkedHashMap.newLinkedHashMap(table.size() + since.size() + 1);
        all.putAll(table);
        for (Bindings at : since) {
            all.putLast(at.name, at.holding);
        }
        return all;
    }

    /**
     * The names that are looked for ({@link WhatANameIs#isLookedFor}), in the order each was last
     * bound. Asked of those alone and not of every name in force.
     *
     * <p>Come to newest first, so where a name is met first is where it was bound last, and what it
     * is is what it is asked by name ({@link #of}). Whether two bindings hold one instance says
     * nothing of which is the later.
     */
    Map<BindingId, WhatANameIs> lookedFor() {
        LinkedHashMap<BindingId, WhatANameIs> out = new LinkedHashMap<>();
        Bindings at = lookedFor;
        while (at != null) {
            if (!out.containsKey(at.name) && of(at.name) instanceof WhatANameIs held
                    && held.isLookedFor()) {
                out.putFirst(at.name, held);
            }
            at = at.older == null ? null : at.older.lookedFor;
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * These as {@code here}, whose they are, holds them but for the values handed on the way
     * ({@link WhatANameIs#butForWhatIsHanded}).
     *
     * <p>Only what was bound over {@code before}, the ones there were when a value was last handed,
     * is read with the same values handed as {@code here}. Which ones that is does not change as
     * more is bound, so each is turned over once, for every reading that holds it.
     */
    Bindings butForWhatIsHanded(Bindings before, BindingEnvironment here) {
        Deque<Bindings> since = new ArrayDeque<>();
        Bindings at = this;
        while (at != before && at.butForWhatIsHanded == null) {
            since.push(at);
            at = at.older;
        }
        Bindings made = at == before ? before : at.butForWhatIsHanded;
        for (Bindings each : since) {
            WhatANameIs held = each.holding.butForWhatIsHanded(here);
            made = (made == each.older && held == each.holding) ? each
                    : made.with(each.name, held);
            each.butForWhatIsHanded = made;
        }
        return made;
    }

    /**
     * Whether these hold the same of the same names as {@code other}.
     *
     * <p>Two that were bound in one order are held against each other binding by binding, back to
     * where they are one or are known equal, and then from there on in the order they were bound: by
     * the time what a name holds is compared, the bindings it is read in have been. So a comparison
     * goes one binding deep, and over each binding once. Bound in different orders, they are
     * compared as the tables they are, and by the order of the names looked for, which is the order
     * they are found in ({@link #lookedFor}).
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Bindings that)) {
            return false;
        }
        if (equalTo.to(that.equalTo)) {
            return true;
        }
        boolean equal = hash == that.hash && holdsTheSameAs(that);
        if (equal) {
            equalTo.foundTo(that.equalTo);
        }
        return equal;
    }

    private boolean holdsTheSameAs(Bindings that) {
        Set<BindingId> last = new HashSet<>();
        Deque<Bindings> mine = new ArrayDeque<>();
        Deque<Bindings> theirs = new ArrayDeque<>();
        // How many of the oldest compared have no name under them that was bound again: up to each
        // of those, all there is has been compared.
        int whole = 0;
        Bindings one = this;
        Bindings two = that;
        while (one != two && !one.equalTo.to(two.equalTo)) {
            if (one.older == null || two.older == null || !one.name.equals(two.name)) {
                if (one.older == null && two.older == null && one.table.equals(two.table)) {
                    one.equalTo.foundTo(two.equalTo);
                    break;
                }
                return each().equals(that.each()) && List.copyOf(lookedFor().keySet())
                        .equals(List.copyOf(that.lookedFor().keySet()));
            }
            if (last.add(one.name)) {
                mine.push(one);
                theirs.push(two);
                whole++;
            } else {
                whole = 0;
            }
            one = one.older;
            two = two.older;
        }
        for (; !mine.isEmpty(); whole--) {
            one = mine.pop();
            two = theirs.pop();
            if (!one.holding.equals(two.holding)) {
                return false;
            }
            if (whole > 0) {
                one.equalTo.foundTo(two.equalTo);
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return each().toString();
    }
}
