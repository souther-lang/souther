package souther.compiler.inputs;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * A question whose answer about a value is made of its answers about the values that one is made of,
 * as what answers it says what those are.
 *
 * <p>Values are made of one another as a graph: a name read twice is one value read twice. So each
 * is asked once and its answer kept ({@link #known}, {@link #keep}), and a question put here says
 * one step and nothing of how the steps are walked. How many names stand between a value and what
 * it is made of is a model's to say, so the walk goes down no call for each.
 *
 * @param <K> a value, as the question is told which
 * @param <A> what is answered of one
 */
interface OfEachValue<K, A> {

    /** What was answered of {@code value} before, or null. */
    A known(K value);

    void keep(K value, A answer);

    /** The values {@code value} is made of, and its answer out of theirs. */
    Step<K, A> step(K value);

    /** The name {@code value} is, as it is met there; null where it is none. */
    default NameMet nameMet(K value) {
        return null;
    }

    /** One step: {@code made} is handed the answers of {@code parts}, in their order. */
    record Step<K, A>(List<K> parts, Function<List<A>, A> made) {}

    /** A value being answered, and the answers its parts had so far. */
    record Making<K, A>(K of, Step<K, A> step, List<A> made) {}

    /**
     * What is answered of {@code asked}.
     *
     * <p>A value given is read in names bound before it, a container is written outside the closure
     * handed its elements, and what the body binds beside the way does not read the name it binds,
     * so this comes to an end. A name made of itself is a graph nothing here builds, and is raised
     * as one ({@link BindingTrail}).
     */
    default A of(K asked) {
        A before = known(asked);
        if (before != null) {
            return before;
        }
        Deque<Making<K, A>> open = new ArrayDeque<>();
        Set<NameMet> met = new HashSet<>();
        open.push(begun(asked, met));
        while (true) {
            Making<K, A> last = open.peek();
            if (last.made().size() < last.step().parts().size()) {
                K next = last.step().parts().get(last.made().size());
                A part = known(next);
                if (part == null) {
                    open.push(begun(next, met));
                } else {
                    last.made().add(part);
                }
                continue;
            }
            A made = last.step().made().apply(last.made());
            keep(last.of(), made);
            open.pop();
            if (open.isEmpty()) {
                return made;
            }
            open.peek().made().add(made);
            met.remove(nameMet(last.of()));
        }
    }

    private Making<K, A> begun(K value, Set<NameMet> met) {
        if (nameMet(value) instanceof NameMet name && !met.add(name)) {
            throw new BindingTrail.ReadThroughItself(name);
        }
        return new Making<>(value, step(value), new ArrayList<>());
    }
}
