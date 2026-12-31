package souther.compiler.inputs;

import souther.compiler.core.Core;
import souther.compiler.types.BindingId;

/**
 * What a choice is of: a value ({@link ValueRead}), and the place in the tree that chooses.
 *
 * <p>Two values written alike are chosen each on its own, so the node is told from one equal to it.
 * A name is the value it is wherever it is written, so its place is what binds it.
 *
 * <p>Compared by what the names are and not by which binding was made, since the readings this is
 * part of are: two readings that hold the same must take the same of the same value.
 */
final class WhatIsChosen {

    private final ValueRead value;

    private WhatIsChosen(ValueRead value) {
        this.value = value;
    }

    /** What a choice of {@code node}, read in {@code here}, is of. */
    static WhatIsChosen of(Core node, BindingEnvironment here) {
        return new WhatIsChosen(here.valueOf(node));
    }

    /** Whether this is {@code node}, read in {@code here}. What the names are is looked at only
     *  where the place is this one's. */
    boolean is(Core node, BindingEnvironment here) {
        return isAt(ValueRead.placeOf(node)) && value.readsTheSameAs(here.valueOf(node));
    }

    /** Whether this is the name {@code binding}, read in {@code here}. */
    boolean isTheName(BindingId binding, BindingEnvironment here) {
        return isAt(binding) && is(value.node(), here);
    }

    private boolean isAt(Object place) {
        return value.place() == place
                || (value.place() instanceof BindingId name && name.equals(place));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof WhatIsChosen that && isAt(that.value.place())
                && value.readsTheSameAs(that.value));
    }

    @Override
    public int hashCode() {
        return value.place() instanceof BindingId name ? name.hashCode()
                : System.identityHashCode(value.place());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
