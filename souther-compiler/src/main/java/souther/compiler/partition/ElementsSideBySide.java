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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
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
    /** What stands at each of them, as it is declared, null where nothing says. */
    private final List<Type> declared;
    private final BehaviorInputs walks;
    /** What each element asked about holds at each of the places, in their order. */
    private final Map<ObservedValue, List<Object>> held = new HashMap<>();
    /** Which value each element asked about is. */
    private final Map<ObservedValue, Object> which = new HashMap<>();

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
        this.declared = this.apart.stream().map(fields ->
                walks.typeRead(element, BehaviorInputs.fieldSteps(fields))).toList();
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
            one = one.with(new Stands(one.holds().size(), each, one.holds().size()), its);
        }
        return true;
    }

    /** What {@code each} holds at each place, null where it holds nothing that was read there. */
    private List<Object> held(ObservedValue each) {
        return apart.isEmpty() ? List.of() : held.computeIfAbsent(each, one -> {
            List<Object> out = new ArrayList<>();
            for (int place = 0; place < apart.size(); place++) {
                ObservedValue at = walks.readingAt(one, element, apart.get(place));
                WhichValue which = at == null ? null
                        : walks.whichValue(at, declared.get(place));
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
     * What tells the containers filled apart beside how much each takes: the values holding them,
     * where the rules keep those apart by what their containers hold.
     *
     * @param ordered whether the order of its elements is part of which value a container is
     * @param of      which container of holders the holder of each one filled is in
     * @param apart   whether no two holders in one container may hold the same elements; where
     *                not, it is containers further out that are told apart by them
     */
    record Holders(boolean ordered, List<Integer> of, boolean apart) {

        Holders {
            of = List.copyOf(of);
        }
    }

    /**
     * Elements chosen and where each stands.
     *
     * @param ways     the way each group was taken, in their order
     * @param elements every element, in the order they were asked for
     * @param shares   the elements of each container, in the order it holds them
     */
    record Placed(List<Way> ways, List<ObservedValue> elements,
                  List<List<ObservedValue>> shares) {}

    /**
     * Elements for one way of each of {@code groups}, no two ways under one thing, standing in
     * containers of {@code sizes} that are filled by them, which {@code accepted} takes — or null
     * where there are none, or where {@code tries} ran out looking, which it then says.
     *
     * <p>Which way, which elements and which container are one choice: what the rules keep apart
     * is asked of the elements of one container, so an element settled before its container is
     * known, or a way before its elements are, is settled by less than decides it. What the rules
     * keep apart further out is asked of what the containers hold, and is decided by the same
     * choice: a choice is done where it is taken, and the search goes on past one that is not. One
     * container is the case of one size.
     *
     * <p>The element with the fewest places left is placed next, in front of everything that could
     * take them, and one with none is a dead end at once. Of what may stand there, what is unlike
     * the elements placed already goes first, in the container holding it the fewest times, and of
     * those the one with the most room.
     *
     * <p>Two searches come as far as one another where nothing still asked tells what they chose
     * apart, and such a search goes on once: what is still to be placed, what the containers still
     * take, and — where their holders are told apart by it — what they hold. So of elements
     * nothing tells apart one is placed, and where no two of any are, the first choice is every one.
     *
     * @param holders what tells the containers apart by what they hold, or null where nothing does
     */
    Placed placed(List<Integer> sizes, List<InOneOf> groups, Holders holders, Tries tries,
                  Predicate<Placed> accepted) {
        Placing from = new Placing(List.of(), List.of(), Set.of(),
                sizes.stream().map(room -> new Filled(room, List.of(), List.of())).toList());
        Set<Rest> come = new HashSet<>();
        Predicate<Placing> fresh = at -> heldApart(at, holders) && come.add(rest(at, holders));
        List<Placed> found = new ArrayList<>();
        if (fresh.test(from)) {
            DepthFirst.walk(from, tries, at -> past(at, groups, holders, fresh), at -> {
                Placed one = at.placed();
                if (accepted.test(one)) {
                    found.add(one);
                }
                return found.isEmpty();
            });
        }
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Whether no two full containers whose holders are kept apart by what they hold hold the
     *  same. */
    private boolean heldApart(Placing at, Holders holders) {
        if (holders == null || !holders.apart()) {
            return true;
        }
        Set<List<Object>> full = new HashSet<>();
        for (int in = 0; in < at.filled().size(); in++) {
            if (at.filled().get(in).room() == 0
                    && !full.add(List.of(holders.of().get(in), held(at, in, holders)))) {
                return false;
            }
        }
        return true;
    }

    /** What the {@code in}-th container holds: which value stands where in it, where the order of
     *  them counts, and which values do otherwise. */
    private Object held(Placing at, int in, Holders holders) {
        Map<Integer, Object> values = new HashMap<>();
        at.filled().get(in).holds().forEach(each ->
                values.put(each.at(), which(each.element())));
        return holders.ordered() ? values : Set.copyOf(values.values());
    }

    /** Which value {@code each} is as an element, itself where that is not told. */
    private Object which(ObservedValue each) {
        return which.computeIfAbsent(each, one -> {
            WhichValue told = walks.whichValue(one, element);
            return told == null ? one : told.surely();
        });
    }

    /** {@code among}, told apart by what each holds where the rules keep elements apart, and by
     *  which value it is where containers are told apart by what they hold. */
    private Among toldApart(List<ObservedValue> among, Holders holders) {
        Map<Object, ObservedValue> out = new LinkedHashMap<>();
        for (ObservedValue each : among) {
            List<Object> its = held(each);
            out.putIfAbsent(holders == null ? its : List.of(its, which(each)), each);
        }
        return new Among(List.copyOf(out.values()), List.copyOf(out.keySet()));
    }

    /** What the rest of a search come to {@code at} turns on. */
    private Rest rest(Placing at, Holders holders) {
        Map<Object, Integer> each = new HashMap<>();
        for (int in = 0; in < at.filled().size(); in++) {
            Object alone = at.filled().get(in).rest();
            each.merge(holders == null ? alone
                    : List.of(alone, holders.of().get(in), held(at, in, holders)), 1, Integer::sum);
        }
        return new Rest(at.ways().size(), at.open().stream().map(Open::among).map(Among::told).toList(), at.under(),
                Collections.unmodifiableMap(each));
    }

    /** The states one choice past {@code at} that are {@code fresh}, or null where nothing is left
     *  to choose. */
    private Iterable<Placing> past(Placing at, List<InOneOf> groups, Holders holders,
                                   Predicate<Placing> fresh) {
        if (at.open().isEmpty()) {
            if (at.ways().size() == groups.size()) {
                return at.filled().stream().allMatch(each -> each.room() == 0) ? null : List.of();
            }
            return () -> StreamSupport.stream(groups.get(at.ways().size()).ways().spliterator(), false)
                    .filter(way -> way.under() == null || !at.under().contains(way.under()))
                    .map(way -> at.taking(way, among -> toldApart(among, holders)))
                    .filter(fresh).iterator();
        }
        List<Place> next = null;
        // Two that are one of the same have the same places.
        Set<List<Object>> asked = new HashSet<>();
        for (int open = 0; open < at.open().size() && (next == null || next.size() > 1); open++) {
            if (!asked.add(at.open().get(open).among().told())) {
                continue;
            }
            List<Place> places = placesOf(at, open, holders);
            if (next == null || places.size() < next.size()) {
                next = places;
            }
        }
        List<Place> first = next;
        return () -> first.stream().map(place -> at.placing(place, held(place.element())))
                .filter(fresh).iterator();
    }

    /** Where the {@code open}-th element still to be placed may stand, the places to take first in
     *  front: in which container, and where in it too where the order of them is asked. */
    private List<Place> placesOf(Placing at, int open, Holders holders) {
        List<Place> out = new ArrayList<>();
        boolean ordered = holders != null && holders.ordered();
        Open asked = at.open().get(open);
        for (ObservedValue each : asked.among().each()) {
            List<Object> its = held(each);
            int alike = (int) at.filled().stream().filter(one -> !one.takes(its)).count();
            for (int in = 0; in < at.filled().size(); in++) {
                int to = in;
                Filled one = at.filled().get(in);
                if (one.room() > 0 && one.takes(its)) {
                    int holds = one.holding(each);
                    (ordered ? one.free() : IntStream.of(asked.which())).forEach(slot ->
                            out.add(new Place(open, each, to, slot, alike, holds, one.room())));
                }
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
     * @param at    where in it ({@link Stands#at})
     * @param alike how many containers hold an element it is kept apart from
     * @param holds how often the container holds it already
     * @param room  how many more the container takes
     */
    private record Place(int open, ObservedValue element, int in, int at, int alike, int holds,
                         int room) {}

    /**
     * An element still to be placed.
     *
     * @param which which of them all it is
     * @param among what it is one of
     */
    private record Open(int which, Among among) {}

    /**
     * What an element is one of, the first of those nothing still asked tells apart.
     *
     * @param told what tells each from the others
     */
    private record Among(List<ObservedValue> each, List<Object> told) {}

    /** An element placed: which of them all it is, and what it stands after in its container —
     *  those at less: as they were asked for, where nothing turns on it. */
    private record Stands(int which, ObservedValue element, int at) {}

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

        /** Where in it nothing stands yet, the first in front. */
        IntStream free() {
            return IntStream.range(0, holds.size() + room).filter(at ->
                    holds.stream().noneMatch(each -> each.at() == at));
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

        /** What of this the elements still to stand here turn on. */
        private Object rest() {
            return List.of(room, holds.isEmpty() ? Set.of() : taken);
        }
    }

    /**
     * What the rest of a search turns on: the groups still to come, what is open, what the ways
     * taken are under, and how many containers still take what, and hold what where that is still
     * asked, whichever they are.
     */
    private record Rest(int group, List<List<Object>> open, Set<Object> under,
                        Map<Object, Integer> filled) {}

    /**
     * What is chosen so far.
     *
     * @param ways   the way taken of each group that one is taken of
     * @param open   the elements of those ways still to be placed
     * @param under  what those ways are under
     * @param filled the containers
     */
    private record Placing(List<Way> ways, List<Open> open, Set<Object> under, List<Filled> filled) {

        /** This with {@code way} taken of the next group, {@code toldApart} saying which of what an
         *  element is one of are more than one. */
        Placing taking(Way way,
                       Function<List<ObservedValue>, Among> toldApart) {
            int placed = filled.stream().mapToInt(each -> each.holds().size()).sum();
            List<Open> opened = new ArrayList<>();
            for (List<ObservedValue> among : way.among()) {
                opened.add(new Open(placed + opened.size(), toldApart.apply(among)));
            }
            Set<Object> also = new HashSet<>(under);
            if (way.under() != null) {
                also.add(way.under());
            }
            List<Way> taken = new ArrayList<>(ways);
            taken.add(way);
            return new Placing(Collections.unmodifiableList(taken), Collections.unmodifiableList(opened),
                    Collections.unmodifiableSet(also), filled);
        }

        /** This with an element holding {@code its} at each place standing at {@code place}. */
        Placing placing(Place place, List<Object> its) {
            List<Open> left = new ArrayList<>(open);
            Open one = left.remove(place.open());
            List<Filled> with = new ArrayList<>(filled);
            with.set(place.in(), with.get(place.in())
                    .with(new Stands(one.which(), place.element(), place.at()), its));
            return new Placing(ways, Collections.unmodifiableList(left), under,
                    Collections.unmodifiableList(with));
        }

        Placed placed() {
            return new Placed(ways, inOrder(filled.stream().flatMap(each -> each.holds().stream()),
                            Stands::which),
                    filled.stream().map(each -> inOrder(each.holds().stream(), Stands::at))
                            .toList());
        }

        private static List<ObservedValue> inOrder(Stream<Stands> some, ToIntFunction<Stands> by) {
            return some.sorted(Comparator.comparingInt(by)).map(Stands::element).toList();
        }
    }
}
