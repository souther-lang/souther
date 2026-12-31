package souther.compiler.partition;

import souther.compiler.partition.OneOfEach.Step;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What a way holds together of one kind, each of the element it is stated of.
 *
 * <p>A position inside a container's elements says an element and not which one, and what is stated
 * there through a name is stated of the element the name stands for. So two statements are of one
 * value, and can contradict each other, only where they were read through one name, or where one of
 * them was read through none and so is of whichever element stands there.
 *
 * <p>Held as one account of what is stated through no name, and one for each element of that and
 * what is stated of it. What two elements are stated never meets.
 *
 * <p>A way's walk holds these for each alternative it takes, so a statement taken in makes another
 * of these and leaves the one it was taken into as it was.
 *
 * @param <K> which element something is stated of
 * @param <A> what one account holds: a step that changes nothing answers the account it was given
 */
final class HeldOfEachElement<K, A> {

    /** What {@code K} says of a statement read through no name. */
    private final K none;

    private final A throughNoName;

    /** For each element something was stated of, that with what is stated through no name. */
    private final Map<K, A> ofEach;

    private HeldOfEachElement(K none, A throughNoName, Map<K, A> ofEach) {
        this.none = none;
        this.throughNoName = throughNoName;
        this.ofEach = ofEach;
    }

    /** Nothing stated, an account of which is {@code nothing}. */
    static <K, A> HeldOfEachElement<K, A> nothing(K none, A nothing) {
        return new HeldOfEachElement<>(none, nothing, Map.of());
    }

    /** These with {@code more} taken into every account that is of {@code element}, or why no row
     *  is where that and what was stated of one value before are. */
    <R> Step<HeldOfEachElement<K, A>, R> taking(K element, Function<A, Step<A, R>> more) {
        if (!element.equals(none)) {
            A before = ofEach.getOrDefault(element, throughNoName);
            return switch (more.apply(before)) {
                case Step.Held<A, R>(A held) -> {
                    if (held == before && ofEach.containsKey(element)) {
                        yield new Step.Held<>(this);
                    }
                    Map<K, A> elements = new LinkedHashMap<>(ofEach);
                    elements.put(element, held);
                    yield new Step.Held<>(new HeldOfEachElement<>(none, throughNoName, elements));
                }
                case Step.Closed<A, R> closed -> Step.Closed.workedOut(closed::why);
            };
        }
        A alone;
        switch (more.apply(throughNoName)) {
            case Step.Held<A, R>(A held) -> alone = held;
            case Step.Closed<A, R> closed -> {
                return Step.Closed.workedOut(closed::why);
            }
        }
        boolean changed = alone != throughNoName;
        Map<K, A> elements = new LinkedHashMap<>();
        for (Map.Entry<K, A> each : ofEach.entrySet()) {
            switch (more.apply(each.getValue())) {
                case Step.Held<A, R>(A held) -> {
                    changed |= held != each.getValue();
                    elements.put(each.getKey(), held);
                }
                case Step.Closed<A, R> closed -> {
                    return Step.Closed.workedOut(closed::why);
                }
            }
        }
        return new Step.Held<>(changed ? new HeldOfEachElement<>(none, alone, elements) : this);
    }
}
