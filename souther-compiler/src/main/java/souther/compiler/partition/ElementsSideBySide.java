package souther.compiler.partition;

import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.TypeView;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.WhichValue;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Which elements one container may hold beside which: no two that hold one value at a place its
 * rules keep them apart at ({@link ElementsKeptApart}).
 *
 * <p>Values that answer alike everything asked of an element are one to what is asked and not to
 * this: which of them an element is, is chosen with the elements beside it ({@link #chosen}) and
 * never before they are known. Taken first, one value stands for every other like it, and two
 * such values that share what the rules keep apart are a container no row holds, where others
 * like them are one it does.
 */
final class ElementsSideBySide {

    private final Type element;
    private final List<List<String>> apart;
    private final BehaviorInputs walks;
    private final Function<Type, TypeView> views;
    /** What each element asked about holds at each of the places, in their order. */
    private final Map<ObservedValue, List<Object>> held = new HashMap<>();

    /**
     * The elements of a container of {@code element}, as its rules keep them apart.
     *
     * @param element what an element is declared as
     * @param apart   the fields no two elements share a value at, none for the element itself
     */
    ElementsSideBySide(Type element, List<List<String>> apart, RuleReadingContext reading) {
        this.element = element;
        this.apart = List.copyOf(apart);
        this.walks = new BehaviorInputs(List.of(), List.of(), reading.source(), reading.policy());
        this.views = walks.cachedViews();
    }

    /**
     * A container of {@code elements}, of the type {@code container} reads, or null where one of
     * them is written as nothing. Written under the type's names, the container itself under none:
     * what is chosen is the elements, and the names go on as every value a row writes wears them.
     */
    static FixtureTemplate written(List<ObservedValue> elements, TypeView container,
                                   RuleReadingContext reading) {
        return ObservedFixtures.of(new ObservedValue.Sequence(elements),
                reading.source().inners().terminal(container.declared()), reading)
                instanceof ObservedFixtures.Writing.Written<FixtureTemplate>(FixtureTemplate one)
                ? WornNames.under(container.wrappers(), one, reading.source()) : null;
    }

    /** Whether any element may stand beside any, one value held twice included. */
    boolean anyMayRepeat() {
        return apart.isEmpty();
    }

    /** Whether one container may hold {@code each} beside every one of {@code others}. */
    boolean standsBeside(ObservedValue each, List<ObservedValue> others) {
        List<Object> mine = held(each);
        for (ObservedValue other : others) {
            List<Object> its = held(other);
            for (int at = 0; at < mine.size(); at++) {
                if (mine.get(at) != null && mine.get(at).equals(its.get(at))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether one container may hold all of {@code elements}. */
    boolean standTogether(List<ObservedValue> elements) {
        if (anyMayRepeat()) {
            return true;
        }
        Together one = new Together();
        for (ObservedValue each : elements) {
            if (!one.hasPlaceFor(each)) {
                return false;
            }
            one.add(each);
        }
        return true;
    }

    /** Elements of one container, as what they hold at each place: another is asked against all of
     *  them at once, and not against each. */
    private final class Together {

        private final List<Set<Object>> taken = new ArrayList<>();
        private final List<ObservedValue> elements = new ArrayList<>();

        Together() {
            apart.forEach(_ -> taken.add(new HashSet<>()));
        }

        boolean hasPlaceFor(ObservedValue each) {
            List<Object> its = held(each);
            for (int at = 0; at < its.size(); at++) {
                if (its.get(at) != null && taken.get(at).contains(its.get(at))) {
                    return false;
                }
            }
            return true;
        }

        void add(ObservedValue each) {
            List<Object> its = held(each);
            for (int at = 0; at < its.size(); at++) {
                if (its.get(at) != null) {
                    taken.get(at).add(its.get(at));
                }
            }
            elements.add(each);
        }
    }

    /** What {@code each} holds at each place, null where it holds nothing that was read there. */
    private List<Object> held(ObservedValue each) {
        return held.computeIfAbsent(each, one -> {
            List<Object> out = new ArrayList<>();
            for (List<String> fields : apart) {
                ObservedValue at = walks.readingAt(one, element, fields, views);
                WhichValue which = at == null ? null : WhichValue.of(at);
                out.add(which == null ? null : which.surely());
            }
            return Collections.unmodifiableList(out);
        });
    }

    /**
     * Some of the things a container is made of, in one of several ways: each way is as many
     * things as it lists, each one of the candidates listed for it.
     */
    record InOneOf(List<List<List<ObservedValue>>> ways) {}

    /**
     * An element for each candidate list of one way of each of {@code groups}, all of them in one
     * container: the first candidates that stand together — or null where none do, or where
     * {@code tries} ran out looking, which it then says.
     */
    List<ObservedValue> chosen(List<InOneOf> groups, Tries tries) {
        if (anyMayRepeat()) {
            return inTurn(groups);
        }
        List<List<ObservedValue>> found = new ArrayList<>();
        DepthFirst.walk(new Chosen(0, List.of(), List.of()), tries, at -> at.past(groups, this),
                at -> {
                    found.add(at.taken());
                    return false;
                });
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * The same for containers that hold them between them, where two kept apart in one may stand in
     * two: in one container where they can, and otherwise each candidate as often as the next, so
     * that as few are alike as may be.
     */
    List<ObservedValue> chosenForSeveral(List<InOneOf> groups, Tries tries) {
        List<ObservedValue> inOne = chosen(groups, tries);
        return inOne != null ? inOne : inTurn(groups);
    }

    /** One candidate for each list of the first way of each group: the first of a list the first
     *  time it is met, and the next each time it is met again where elements are kept apart. */
    private List<ObservedValue> inTurn(List<InOneOf> groups) {
        Map<List<ObservedValue>, Integer> met = new IdentityHashMap<>();
        List<ObservedValue> out = new ArrayList<>();
        for (InOneOf group : groups) {
            for (List<ObservedValue> among : group.ways().getFirst()) {
                int times = anyMayRepeat() ? 0 : met.merge(among, 1, Integer::sum) - 1;
                out.add(among.get(times % among.size()));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * {@code elements} shared out over containers of {@code sizes}, in order, each holding
     * elements that stand together — or null where there is no room for that here: the elements as
     * they are listed where that is such a sharing.
     *
     * <p>Otherwise one at a time, those alike to the most others first, each into the container with
     * the most room left of those it may stand in. Where elements are kept apart at one place, one
     * container holds one element of each value there, and this finds a sharing wherever there is
     * one: the values held most often need the most containers, and
     * taking them from the roomiest leaves the rest of the values the most containers with room.
     * So nothing is gone back on, and a grouping with no room is known for one in a single pass.
     * Kept apart at several places, a sharing may be missed.
     */
    List<List<ObservedValue>> sharedOver(List<Integer> sizes, List<ObservedValue> elements) {
        List<List<ObservedValue>> listed = new ArrayList<>();
        int from = 0;
        for (int size : sizes) {
            listed.add(elements.subList(from, from + size));
            from += size;
        }
        if (listed.stream().allMatch(this::standTogether)) {
            return Collections.unmodifiableList(listed);
        }
        List<Together> out = new ArrayList<>();
        sizes.forEach(_ -> out.add(new Together()));
        for (ObservedValue each : mostAlikeFirst(elements)) {
            Together roomiest = null;
            int most = 0;
            for (int at = 0; at < sizes.size(); at++) {
                int room = sizes.get(at) - out.get(at).elements.size();
                if (room > most && out.get(at).hasPlaceFor(each)) {
                    roomiest = out.get(at);
                    most = room;
                }
            }
            if (roomiest == null) {
                return null;
            }
            roomiest.add(each);
        }
        return out.stream().map(each -> Collections.unmodifiableList(each.elements)).toList();
    }

    /** {@code elements}, those with the most holding what they hold at one place first, and ones
     *  holding one value there together. */
    private List<ObservedValue> mostAlikeFirst(List<ObservedValue> elements) {
        record Alike(int many, int first) {}
        List<Map<Object, Alike>> byPlace = new ArrayList<>();
        for (int place = 0; place < apart.size(); place++) {
            Map<Object, Alike> byValue = new HashMap<>();
            for (int at = 0; at < elements.size(); at++) {
                Object its = held(elements.get(at)).get(place);
                if (its != null) {
                    byValue.merge(its, new Alike(1, at),
                            (so, _) -> new Alike(so.many() + 1, so.first()));
                }
            }
            byPlace.add(byValue);
        }
        Alike alone = new Alike(0, elements.size());
        Comparator<Alike> order = Comparator.comparingInt(Alike::many).reversed()
                .thenComparingInt(Alike::first);
        Map<ObservedValue, Alike> most = new HashMap<>();
        for (ObservedValue each : elements) {
            most.computeIfAbsent(each, one -> {
                Alike out = alone;
                for (int place = 0; place < byPlace.size(); place++) {
                    Alike there = byPlace.get(place).get(held(one).get(place));
                    out = (there != null && order.compare(there, out) < 0) ? there : out;
                }
                return out;
            });
        }
        return elements.stream().sorted(Comparator.comparing(most::get, order)).toList();
    }

    /**
     * What is chosen so far.
     *
     * @param group the groups a way is taken of
     * @param left  what is still to be chosen of the last of them
     * @param taken what is chosen, in order
     */
    private record Chosen(int group, List<List<ObservedValue>> left,
                          List<ObservedValue> taken) {

        /** What is chosen with one more, or with a way of the next group taken, worked out as they
         *  are asked for; null where nothing is left to choose. */
        Iterable<Chosen> past(List<InOneOf> groups, ElementsSideBySide stand) {
            if (left.isEmpty()) {
                return group == groups.size() ? null : () -> groups.get(group).ways().stream()
                        .map(way -> new Chosen(group + 1, way, taken)).iterator();
            }
            return () -> left.getFirst().stream().filter(each -> stand.standsBeside(each, taken))
                    .map(this::with).iterator();
        }

        private Chosen with(ObservedValue each) {
            List<ObservedValue> more = new ArrayList<>(taken);
            more.add(each);
            return new Chosen(group, left.subList(1, left.size()),
                    Collections.unmodifiableList(more));
        }
    }
}
