package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.types.BindingId;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A value: a node of a tree, and what each name it reads is.
 *
 * <p>Neither alone is one. A closure's body is one node however many elements the closure is applied
 * to, and an arm binds one name however often it is entered. And the whole of what a node is read in
 * ({@link Denotation}) is more than the value: a name bound beside the ones it reads makes no other
 * value of it. So the names it reads are held and no more, each as what it is — a value it was given
 * among it as a value again, and so read down to what reads no name. That comes to an end: a value
 * given is read in names bound before it, and a container is written outside the closure handed its
 * elements, and so reads no name of that closure.
 *
 * <p>Held by the environment it was worked out in, once for each node
 * ({@link BindingEnvironment#valueOf}), so that a value many others read is one of these. Two found
 * alike are not gone into again ({@link KnownAlike}).
 */
final class ValueRead {

    /**
     * What a name a value reads is.
     *
     * @param held       the binding it is so by
     * @param handed     the value written out an application handed it, or null
     * @param containers where the name is an element and no one value, the containers it is one of:
     *                   which elements those are turns on what the names a container reads are
     * @param said       {@code held}, each value in it as a value ({@link WhatANameIs#saidWith})
     */
    private record NameRead(WhatANameIs held, Core handed, List<ValueRead> containers,
                            List<Object> said) {

        static NameRead of(BindingId name, BindingEnvironment here) {
            WhatANameIs held = here.holdingOf(name);
            Core handed = here.handedTo(name);
            List<ValueRead> containers = (held.at().isPresent() || handed != null) ? List.of()
                    : here.handedFrom(name).stream().map(each -> here.valueOf(each.container()))
                            .toList();
            return new NameRead(held, handed, containers,
                    held.saidWith(given -> given.at().valueOf(given.value())));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof NameRead that && Objects.equals(handed, that.handed)
                    && (held == that.held || said.equals(that.said))
                    && containers.equals(that.containers);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(handed);
        }
    }

    private final Core node;
    private final Object place;
    private final Map<BindingId, NameRead> names = new HashMap<>();
    private final KnownAlike equalTo = new KnownAlike();

    /** The value {@code node} is in {@code here}. */
    ValueRead(Core node, BindingEnvironment here) {
        this.node = node;
        this.place = placeOf(node);
        for (BindingId name : WhatABodyReads.freeIn(node)) {
            names.put(name, NameRead.of(name, here));
        }
    }

    /** What {@code e} is of the tree, whatever type it stands as: the node, or for a name what binds
     *  it, since a name is the value it is wherever it is written. */
    static Object placeOf(Core e) {
        Core node = Core.withoutStanding(e);
        return node instanceof Core.Read name ? name.binding() : node;
    }

    Core node() {
        return node;
    }

    /** {@link #placeOf} the node. */
    Object place() {
        return place;
    }

    /** Whether the names read are the same, whatever node reads them. */
    boolean readsTheSameAs(ValueRead that) {
        return names.equals(that.names);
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
        boolean equal = (place == that.place || place.equals(that.place)) && readsTheSameAs(that);
        if (equal) {
            equalTo.foundTo(that.equalTo);
        }
        return equal;
    }

    /** By how many names are read, which is of the node: a value is held among others by the place
     *  it is chosen at ({@link WhatIsChosen}), and never by this. */
    @Override
    public int hashCode() {
        return names.size();
    }

    @Override
    public String toString() {
        return node + " reading " + names.keySet();
    }
}
