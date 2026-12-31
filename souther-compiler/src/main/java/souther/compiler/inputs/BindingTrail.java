package souther.compiler.inputs;

import souther.compiler.types.BindingId;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The bindings a reading of where a value came from is inside, so that a walk over the binding graph
 * stops where it arrives at one it is already answering.
 *
 * <p>The whole of what stops such a walk. Everything else it does descends an expression — a field's
 * target, a call's argument, a {@code let}'s body — and a tree is finite, so a step that stays
 * inside one is a step nothing has to bound. What a name was bound to on the way to a reading is read
 * in the names bound before it, and those are fewer. What is left is what is recorded of a whole
 * body and read in whatever names the walk is in: what handed a name the elements of a container,
 * which binding another's elements are the same as, what a name of a container holds anywhere.
 * Those steps are the graph, and this is where the graph is kept acyclic.
 *
 * <p><b>The way here and not the ways gone.</b> A binding leaves the trail when the walk that
 * entered it comes back, so two attempts one after the other are two walks and neither is the
 * other's cycle: a name is answered for by what it holds, and where that reaches no position, by
 * being an element of a container — the same binding, twice, along different ways. A set that only
 * grew would refuse the second for having been to the first, and the answer would depend on which
 * order the attempts happen to be written in.
 *
 * <p>What a cycle is, is that this compiler's own representation is not what it says it is. What is
 * violated is that the lineage built here runs one way: the record of which binding another's
 * elements came from is written where the operation that made them still stood. A walk that arrives back at
 * a binding it is answering has been handed a graph nothing here builds.
 *
 * <p>So it is raised rather than reported. A walk that answered "no position" for it would say of a
 * model that it states no rule where a position, and a reader has no way to tell that from a model
 * that states none.
 */
final class BindingTrail {

    /** A binding, of the body as {@code entered} says it was: one body entered by two calls binds
     *  its names once for each. */
    private record Met(BindingId binding, Object entered) {

        @Override
        public boolean equals(Object other) {
            return other instanceof Met that && entered == that.entered
                    && binding.equals(that.binding);
        }

        @Override
        public int hashCode() {
            return 31 * binding.hashCode() + System.identityHashCode(entered);
        }
    }

    private final Set<Met> active = new HashSet<>();

    /** {@link #through(BindingId, Object, Supplier)}, for a walk that stays in one body. */
    <T> T through(BindingId binding, Supplier<T> answer) {
        return through(binding, null, answer);
    }

    /**
     * {@code answer}, worked out with {@code binding} on the way, in the body as {@code entered}
     * says it was ({@link BindingEnvironment#entered}).
     *
     * <p>Wrapped around the step rather than checked before it, so that leaving is not something a
     * caller can forget on the way out of an arm.
     */
    <T> T through(BindingId binding, Object entered, Supplier<T> answer) {
        Met met = new Met(binding, entered);
        if (!active.add(met)) {
            throw new ReadThroughItself(binding);
        }
        try {
            return answer.get();
        } finally {
            active.remove(met);
        }
    }

    /** A binding whose value is read through the binding itself. */
    static final class ReadThroughItself extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        ReadThroughItself(BindingId binding) {
            super("the value of " + binding + " is read through " + binding);
        }
    }
}
