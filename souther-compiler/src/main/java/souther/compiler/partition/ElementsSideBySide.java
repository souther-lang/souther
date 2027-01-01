package souther.compiler.partition;

import souther.compiler.check.NewtypeInners;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeView;
import souther.compiler.observe.ObservedValue;
import souther.compiler.observe.Position;
import souther.compiler.observe.ValueTypes;
import souther.compiler.observe.WhichValue;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Which elements one container may hold beside which: no two that hold one value at a place its
 * rules keep them apart at ({@link ElementsKeptApart}).
 *
 * <p>Values that answer alike everything asked of an element are one to what is asked and not to
 * this: which of them an element is, is chosen with the elements beside it ({@link #placed}) and
 * never before they are known. Taken first, one value stands for every other like it, and two
 * such values that share what the rules keep apart are a container no row holds, where others
 * like them are one it does.
 */
final class ElementsSideBySide {

    private final Type element;
    private final List<List<String>> apart;
    /** What stands at each of them, as it is declared. */
    private final List<Position> declared;
    private final BehaviorInputs walks;
    private final Function<Type, TypeView> views;
    private final ValueTypes types;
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
        NewtypeInners inners = reading.source().inners();
        this.types = ValueTypes.over(owner -> {
            Type wraps = owner instanceof TypeSymbol.AtModule at ? inners.of(at.key()) : null;
            return wraps != null ? Map.of(NewtypeInners.THE_ONE_VALUE, wraps)
                    : views.apply(Type.ref(owner)).shape() instanceof Shape.Product record
                            ? record.fields() : Map.of();
        });
        this.declared = this.apart.stream().map(fields -> walks.typeRead(element,
                        BehaviorInputs.fieldSteps(fields), views))
                .map(type -> type == null ? Position.UNREAD : Position.at(type)).toList();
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
        Filled one = new Filled(elements.size(), List.of(), List.of());
        for (ObservedValue each : elements) {
            List<Object> its = held(each);
            if (!one.takes(its)) {
                return false;
            }
            one = one.with(new Stands(one.holds().size(), each), its);
        }
        return true;
    }

    /** What {@code each} holds at each place, null where it holds nothing that was read there. */
    private List<Object> held(ObservedValue each) {
        return held.computeIfAbsent(each, one -> {
            List<Object> out = new ArrayList<>();
            for (int place = 0; place < apart.size(); place++) {
                ObservedValue at = walks.readingAt(one, element, apart.get(place), views);
                WhichValue which = at == null ? null
                        : WhichValue.of(at, declared.get(place), types);
                out.add(which == null ? null : which.surely());
            }
            return Collections.unmodifiableList(out);
        });
    }

    /**
     * Elements to be chosen together, in one of several ways.
     *
     * @param ways the ways, the ones to take first in front, worked out as they are asked for
     */
    record InOneOf(Iterable<Way> ways) {

        /** One element for each list of {@code among}, and nothing to choose between. */
        static InOneOf each(List<List<ObservedValue>> among) {
            return new InOneOf(List.of(new Way(null, among)));
        }

        /** {@code elements} as they are. */
        static InOneOf these(List<ObservedValue> elements) {
            return each(elements.stream().map(List::of).toList());
        }
    }

    /**
     * One way some elements are chosen.
     *
     * @param under what no two ways taken are under alike, null for a way under nothing
     * @param among what each of the elements is one of
     */
    record Way(Object under, List<List<ObservedValue>> among) {

        Way {
            among = List.copyOf(among);
        }
    }

    /**
     * Elements chosen and where each stands.
     *
     * @param elements every element, in the order they were asked for
     * @param shares   the elements of each container, in that order too
     */
    record Placed(List<ObservedValue> elements, List<List<ObservedValue>> shares) {}

    /**
     * Elements for one way of each of {@code groups}, no two ways under one thing, standing in
     * containers of {@code sizes} that are filled by them — or null where there are none, or
     * where {@code tries} ran out looking, which it then says.
     *
     * <p>Which way, which elements and which container are one choice: what the rules keep apart
     * is asked of the elements of one container, so an element settled before its container is
     * known, or a way before its elements are, is settled by less than decides it. One container
     * is the case of one size.
     *
     * <p>The element with the fewest places left is placed next, in front of everything that could
     * take them, and one with none is a dead end at once. Of what may stand there, what is unlike
     * the elements placed already goes first, in the container holding it the fewest times, and of
     * those the one with the most room. What is still to be placed and what the containers still
     * take are all that the rest of a search turns on, so a search come to them twice, by
     * containers or groups changing places, goes on once.
     */
    Placed placed(List<Integer> sizes, List<InOneOf> groups, Tries tries) {
        Placing from = new Placing(0, List.of(), Set.of(),
                sizes.stream().map(room -> new Filled(room, List.of(), List.of())).toList());
        // Where any element may stand beside any, the first way down arrives.
        Set<Rest> come = new HashSet<>();
        Predicate<Placing> fresh = at -> anyMayRepeat() || come.add(at.rest());
        List<Placing> found = new ArrayList<>();
        DepthFirst.walk(from, tries, at -> past(at, groups, fresh), at -> {
            found.add(at);
            return false;
        });
        return found.isEmpty() ? null : found.getFirst().placed();
    }

    /** The states one choice past {@code at} that are {@code fresh}, or null where nothing is left
     *  to choose. */
    private Iterable<Placing> past(Placing at, List<InOneOf> groups, Predicate<Placing> fresh) {
        if (at.open().isEmpty()) {
            if (at.group() == groups.size()) {
                return at.filled().stream().allMatch(each -> each.room() == 0) ? null : List.of();
            }
            return () -> StreamSupport.stream(groups.get(at.group()).ways().spliterator(), false)
                    .filter(way -> way.under() == null || !at.under().contains(way.under()))
                    .map(at::taking).filter(fresh).iterator();
        }
        List<Place> next = null;
        for (int open = 0; open < (anyMayRepeat() ? 1 : at.open().size()); open++) {
            List<Place> places = placesOf(at, open);
            if (next == null || places.size() < next.size()) {
                next = places;
            }
        }
        List<Place> first = next;
        return () -> first.stream().map(place -> at.placing(place, held(place.element())))
                .filter(fresh).iterator();
    }

    /** Where the {@code open}-th element still to be placed may stand, the places to take first in
     *  front. */
    private List<Place> placesOf(Placing at, int open) {
        List<Place> out = new ArrayList<>();
        // What an element holds is asked only where one is there to be unlike.
        boolean beside = at.filled().stream().anyMatch(one -> !one.holds().isEmpty());
        for (ObservedValue each : at.open().get(open).among()) {
            List<Object> its = beside ? held(each) : null;
            int alike = (int) at.filled().stream().filter(one -> !one.takes(its)).count();
            for (int in = 0; in < at.filled().size(); in++) {
                Filled one = at.filled().get(in);
                if (one.room() > 0 && one.takes(its)) {
                    out.add(new Place(open, each, in, alike, one.holding(each), one.room()));
                }
            }
            // The first value is as good as the next, so the rest would only be more of the same.
            if (anyMayRepeat()) {
                break;
            }
        }
        out.sort(Comparator.comparingInt(Place::alike).thenComparingInt(Place::holds)
                .thenComparing(Comparator.comparingInt(Place::room).reversed()));
        return Collections.unmodifiableList(out);
    }

    /**
     * A place an element may take.
     *
     * @param open  which of the elements still to be placed it is
     * @param in    which container it stands in
     * @param alike how many containers hold an element it is kept apart from
     * @param holds how often the container holds it already
     * @param room  how many more the container takes
     */
    private record Place(int open, ObservedValue element, int in, int alike, int holds, int room) {}

    /** An element still to be placed: which of them all it is, and what it is one of. */
    private record Open(int which, List<ObservedValue> among) {}

    /** An element placed: which of them all it is. */
    private record Stands(int which, ObservedValue element) {}

    /**
     * A container being filled.
     *
     * @param room  how many more elements it takes
     * @param holds the elements it holds
     * @param taken what they hold at each place the rules keep them apart at, by the place
     */
    private record Filled(int room, List<Stands> holds, List<Set<Object>> taken) {

        /** Whether an element holding {@code its} at each place may stand here. */
        boolean takes(List<Object> its) {
            for (int at = 0; at < taken.size(); at++) {
                if (its.get(at) != null && taken.get(at).contains(its.get(at))) {
                    return false;
                }
            }
            return true;
        }

        int holding(ObservedValue each) {
            return (int) holds.stream().filter(one -> one.element().equals(each)).count();
        }

        Filled with(Stands each, List<Object> its) {
            List<Stands> more = new ArrayList<>(holds);
            more.add(each);
            List<Set<Object>> also = new ArrayList<>();
            for (int at = 0; at < its.size(); at++) {
                Set<Object> there = new HashSet<>(taken.isEmpty() ? Set.of() : taken.get(at));
                if (its.get(at) != null) {
                    there.add(its.get(at));
                }
                also.add(there);
            }
            return new Filled(room - 1, Collections.unmodifiableList(more),
                    Collections.unmodifiableList(also));
        }

        /** What of this the rest of a search turns on. */
        private Object rest() {
            return List.of(room, holds.isEmpty() ? Set.of() : taken);
        }
    }

    /**
     * What the rest of a search turns on: the groups still to come, what is open, what the ways
     * taken are under, and how many containers still take what, whichever they are.
     */
    private record Rest(int group, List<List<ObservedValue>> open, Set<Object> under,
                        Map<Object, Integer> filled) {}

    /**
     * What is chosen so far.
     *
     * @param group  the groups a way is taken of
     * @param open   the elements of those ways still to be placed
     * @param under  what those ways are under
     * @param filled the containers
     */
    private record Placing(int group, List<Open> open, Set<Object> under, List<Filled> filled) {

        /** This with {@code way} taken of the next group. */
        Placing taking(Way way) {
            int placed = filled.stream().mapToInt(each -> each.holds().size()).sum();
            List<Open> opened = new ArrayList<>();
            for (List<ObservedValue> among : way.among()) {
                opened.add(new Open(placed + opened.size(), among));
            }
            Set<Object> also = new HashSet<>(under);
            if (way.under() != null) {
                also.add(way.under());
            }
            return new Placing(group + 1, Collections.unmodifiableList(opened),
                    Collections.unmodifiableSet(also), filled);
        }

        /** This with an element holding {@code its} at each place standing at {@code place}. */
        Placing placing(Place place, List<Object> its) {
            List<Open> left = new ArrayList<>(open);
            Open one = left.remove(place.open());
            List<Filled> with = new ArrayList<>(filled);
            with.set(place.in(), with.get(place.in())
                    .with(new Stands(one.which(), place.element()), its));
            return new Placing(group, Collections.unmodifiableList(left), under,
                    Collections.unmodifiableList(with));
        }

        Rest rest() {
            Map<Object, Integer> each = new HashMap<>();
            filled.forEach(one -> each.merge(one.rest(), 1, Integer::sum));
            return new Rest(group, open.stream().map(Open::among).toList(), under,
                    Collections.unmodifiableMap(each));
        }

        Placed placed() {
            return new Placed(inOrder(filled.stream().flatMap(each -> each.holds().stream())),
                    filled.stream().map(each -> inOrder(each.holds().stream())).toList());
        }

        private static List<ObservedValue> inOrder(Stream<Stands> some) {
            return some.sorted(Comparator.comparingInt(Stands::which)).map(Stands::element)
                    .toList();
        }
    }
}
