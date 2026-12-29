package souther.compiler.check;

import souther.compiler.check.SaidOrGiven.Said;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the parts of a body say of its functions now, as each was last read.
 *
 * <p>What several of them were answered with one reading of ({@link Said}) is held once, with who
 * holds it. So what a function is given counts that reading once, and what rests on a function is
 * found by going from what asked of it to those that hold that, each met once.
 */
final class WhatIsSaid {

    /** One reading, held by {@code holders} and by a part where it is that part's own. */
    private static final class Held {
        /** What else it rests on, as it was when it came to be held. */
        private final Set<Said> others;
        private final Set<Said> holders = Collections.newSetFromMap(new IdentityHashMap<>());
        private PartOfABody part;
        /** How many times it is said by what gives what it gave. */
        private int given;
        /** The place after which every part resting on it was {@linkplain #restingOn answered}, as
         *  it is for each that holds it, or {@link #NOWHERE}. */
        private int answeredAfter = NOWHERE;

        private Held(Set<Said> others) {
            this.others = others;
        }
    }

    private static final int NOWHERE = Integer.MAX_VALUE;

    private final Map<Said, Held> held = new IdentityHashMap<>();
    /** Those answered after some place since a round began. */
    private final List<Held> answered = new ArrayList<>();
    private final Map<BindingId, Set<Said>> asking = new HashMap<>();
    private final Map<BindingId, Set<Said>> readingTheBody = new HashMap<>();
    /** What each parameter is given, with how many times that is said. */
    private final Map<OneTypeForABinding.Parameter, Map<Type, Integer>> gives = new HashMap<>();
    /** The parameters of which something else came to be said in this round. */
    private final Set<OneTypeForABinding.Parameter> changed = new LinkedHashSet<>();

    /** Has {@code part} say {@code now}, and what it said before no more. */
    void says(PartOfABody part, Said now) {
        Said before = part.held();
        holds(now).part = part;
        gives(now);
        part.isHeldTo(now);
        if (before != null) {
            isSaidNoMore(before);
        }
    }

    /** Has {@code part} say nothing. */
    void saysNothing(PartOfABody part) {
        Said before = part.held();
        if (before != null) {
            part.isHeldTo(null);
            isSaidNoMore(before);
        }
    }

    private void isSaidNoMore(Said before) {
        givesNoMore(before);
        Held was = held.get(before);
        was.part = null;
        goesWhereNoneHolds(before, was);
    }

    private Held holds(Said said) {
        Held known = held.get(said);
        if (known != null) {
            return known;
        }
        Held now = new Held(said.others());
        held.put(said, now);
        said.asked().forEach(each -> asking.computeIfAbsent(each, _ -> ofIdentity()).add(said));
        said.bodies().forEach(each ->
                readingTheBody.computeIfAbsent(each, _ -> ofIdentity()).add(said));
        now.others.forEach(each -> {
            Held other = holds(each);
            other.holders.add(said);
            isToBeAnsweredAgain(other);
        });
        return now;
    }

    /** Has what rests on {@code one} be answered again, one more holding it than was answered. What
     *  it rests on was answered with it, or was not and rests on nothing that was. */
    private void isToBeAnsweredAgain(Held one) {
        if (one.answeredAfter != NOWHERE) {
            one.answeredAfter = NOWHERE;
            one.others.forEach(each -> isToBeAnsweredAgain(held.get(each)));
        }
    }

    private void goesWhereNoneHolds(Said said, Held was) {
        if (was.part != null || !was.holders.isEmpty()) {
            return;
        }
        held.remove(said);
        said.asked().forEach(each -> asking.get(each).remove(said));
        said.bodies().forEach(each -> readingTheBody.get(each).remove(said));
        was.others.forEach(each -> {
            Held other = held.get(each);
            other.holders.remove(said);
            goesWhereNoneHolds(each, other);
        });
    }

    private void gives(Said said) {
        if (held.get(said).given++ > 0) {
            return;
        }
        for (SaidOrGiven each : said.entries()) {
            switch (each) {
                case Said other -> gives(other);
                case SaidOrGiven.Gave gave -> {
                    if (gives.computeIfAbsent(gave.parameter(), _ -> new LinkedHashMap<>())
                            .merge(gave.given(), 1, Integer::sum) == 1) {
                        changed.add(gave.parameter());
                    }
                }
            }
        }
    }

    private void givesNoMore(Said said) {
        if (--held.get(said).given > 0) {
            return;
        }
        for (SaidOrGiven each : said.entries()) {
            switch (each) {
                case Said other -> givesNoMore(other);
                case SaidOrGiven.Gave gave -> {
                    if (gives.get(gave.parameter()).computeIfPresent(gave.given(),
                            (_, times) -> times == 1 ? null : times - 1) == null) {
                        changed.add(gave.parameter());
                    }
                }
            }
        }
    }

    /** All that the uses of a function give {@code parameter}. */
    Set<Type> givenTo(OneTypeForABinding.Parameter parameter) {
        return Collections.unmodifiableSet(
                gives.getOrDefault(parameter, Collections.emptyMap()).keySet());
    }

    /** The parameters of which something else is said than when the round began. */
    Set<OneTypeForABinding.Parameter> changed() {
        return Collections.unmodifiableSet(changed);
    }

    /** Begins a round, in which no part is answered yet as resting on anything. */
    void beginsARound() {
        changed.clear();
        answered.forEach(each -> each.answeredAfter = NOWHERE);
        answered.clear();
    }

    /** The parts that rest on the type of one of {@code functions} and stand after {@code order},
     *  but for those already answered in this round that say what they did then. */
    List<PartOfABody> askingOf(Collection<BindingId> functions, int order) {
        return restingOn(asking, functions, order);
    }

    /** The same of those that rest on what the body of {@code function} comes to. */
    List<PartOfABody> readingTheBodyOf(BindingId function, int order) {
        return restingOn(readingTheBody, List.of(function), order);
    }

    /** Goes from what rests on one of {@code functions} itself to all that holds that. Several of
     *  the functions one shared reading rests on may move in one round, and what holds it is gone
     *  through for the first of them alone. */
    private List<PartOfABody> restingOn(Map<BindingId, Set<Said>> index,
                                        Collection<BindingId> functions, int order) {
        Deque<Held> next = new ArrayDeque<>();
        functions.forEach(each -> answers(index.getOrDefault(each, Set.of()), order, next));
        List<PartOfABody> parts = new ArrayList<>();
        while (!next.isEmpty()) {
            Held one = next.poll();
            if (one.part != null && one.part.order() > order) {
                parts.add(one.part);
            }
            answers(one.holders, order, next);
        }
        return Collections.unmodifiableList(parts);
    }

    private void answers(Set<Said> all, int order, Deque<Held> to) {
        for (Said each : all) {
            Held one = held.get(each);
            if (one.answeredAfter > order) {
                one.answeredAfter = order;
                answered.add(one);
                to.add(one);
            }
        }
    }

    private static Set<Said> ofIdentity() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }
}
