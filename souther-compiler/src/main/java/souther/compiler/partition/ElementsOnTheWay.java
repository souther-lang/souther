package souther.compiler.partition;

import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.Requirements;
import souther.compiler.meaning.WhyNotTaken;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A way as statements of one value at each position: what a composer that writes one value there,
 * and a region that measures one, are handed of it.
 *
 * <p>A region, a requirement and a truth asked are each keyed by position, and a position inside a
 * container's elements says an element and not which one: composed together, {@code a.n < 0} and
 * {@code b.n >= 1} over {@code x.items} say one element is both, and a way {@code [-1, 1]} takes is
 * shown taken by none. So for each element of a container, the conditions read of it through one
 * name are taken in and the ones read through another are declined. The region a way leaves is then
 * still every row that arrives, since what it does not take in only leaves it wider, and a condition
 * of the row itself is never given up for it.
 *
 * <p>The name kept is the one the border is read through, where the border reads that element:
 * what is looked for there is a value of that element. Elsewhere it is the first name the way met
 * it by. Where the border reads one element through two names, or through one and through a name
 * whose element is not known, nothing on the way is kept for it.
 *
 * <p>Whether a row takes a way at all is not asked of this. Conditions of two elements are told
 * apart by their names there ({@link HeldOfEachElement}), and none is given up. This is made of a
 * way where it is handed on, and of the conditions the way itself states: what a condition of
 * several ways holds is stated along one of them, and is kept where that way is made.
 *
 * <p>Only what the names say. A condition whose names stood for no element is the row's, and one
 * whose names were not worked out names nothing here; both are taken as they stand.
 *
 * @param entries the conditions of the way, in their order, each as it stands or declined
 * @param held    the elements the way holds, by the one name it holds each by: the border's, and
 *                the ones its conditions were kept by
 */
record ElementsOnTheWay(List<OnTheWay> entries, ElementsNamed held) {

    /**
     * Why a condition read of another element than the one the way holds was not taken in: what
     * it states was read, and the way has no place for a second element beside the first.
     */
    static final List<WhyNotTaken> ANOTHER_ELEMENT = List.of(new WhyNotTaken.OutsideDomain(
            WhyNotTaken.DomainLimit.ANOTHER_ELEMENT_THAN_THE_WAY_HOLDS));

    /**
     * {@code way} beside {@code border}, the elements the border is read of.
     *
     * <p>What the row is asked is taken in first, whatever its place: a case of the row's decides
     * where a name the cases of a sum share stands, and by it two elements of two containers may
     * come to one position. The second of them is then another element as well, though no name says
     * so, and is told by what it requires holding beside the row and not beside the first.
     */
    static ElementsOnTheWay of(List<OnTheWay> way, ElementsNamed border) {
        if (way.stream().allMatch(each -> namedByItself(each).isEmpty())) {
            return new ElementsOnTheWay(way, border);
        }
        Requirements required = Requirements.NONE;
        for (OnTheWay each : way) {
            if (each instanceof OnTheWay.Narrowed ofTheRow && namedByItself(each).isEmpty()
                    && required.merge(ofTheRow.requirements())
                            instanceof Requirements.Merge.Merged(Requirements both)) {
                required = both;
            }
        }
        ElementsNamed held = border;
        List<OnTheWay> entries = new ArrayList<>(way.size());
        for (OnTheWay each : way) {
            ElementsNamed named = namedByItself(each);
            boolean stands = named.isEmpty() || named.ofOneValueEachBeside(held);
            if (stands && !named.isEmpty() && each instanceof OnTheWay.Narrowed narrowed) {
                switch (required.merge(narrowed.requirements())) {
                    case Requirements.Merge.Merged(Requirements both) -> required = both;
                    case Requirements.Merge.Conflict _ -> stands = false;
                }
            }
            held = stands ? held.and(named) : held;
            entries.add(stands ? each : declined(each));
        }
        return new ElementsOnTheWay(Collections.unmodifiableList(entries), held);
    }

    /** {@code inside}, a condition the way holds inside another, as it is kept where that states
     *  it: declined where it reads an element through another name than the way holds it by. */
    OnTheWay asHeld(OnTheWay inside) {
        ElementsNamed named = namedByItself(inside);
        return (named.isEmpty() || named.ofOneValueEachBeside(held)) ? inside : declined(inside);
    }

    /** The elements the names in what {@code entry} states of its own stood for: none for a
     *  condition of several ways or a count, which states what is inside it along some way. */
    static ElementsNamed namedByItself(OnTheWay entry) {
        return switch (entry) {
            case OnTheWay.TakenIn taken -> taken.named().elements();
            case OnTheWay.Narrowed narrowed -> narrowed.named().elements();
            case OnTheWay.OneOf _, OnTheWay.Counted _, OnTheWay.Settled _,
                 OnTheWay.Declined _ -> ElementsNamed.NONE;
        };
    }

    /** The elements the names in {@code entry} stood for, inside every way it leaves a row and
     *  every statement it counts as well. */
    static ElementsNamed namedIn(OnTheWay entry) {
        return switch (entry) {
            // Worked out once, where the condition holding others was made.
            case OnTheWay.OneOf several -> several.elementsNamed();
            case OnTheWay.Counted counted -> counted.elementsNamed();
            case OnTheWay.TakenIn _, OnTheWay.Narrowed _, OnTheWay.Settled _,
                 OnTheWay.Declined _ -> namedByItself(entry);
        };
    }

    /** The elements the names in every one of {@code entries} stood for. */
    static ElementsNamed namedInEach(List<OnTheWay> entries) {
        return ElementsNamed.allOf(entries.stream().map(ElementsOnTheWay::namedIn).toList());
    }

    /** The elements the names in every condition inside {@code entry} stood for. */
    static ElementsNamed namedInside(OnTheWay entry) {
        return namedInEach(entry.inside().stream().flatMap(List::stream).toList());
    }

    /** {@code entry}, which reads an element through another name than the way holds it by,
     *  declined at its condition. */
    private static OnTheWay declined(OnTheWay entry) {
        return new OnTheWay.Declined(conditionOf(entry), entry.anchor(), ANOTHER_ELEMENT);
    }

    /** The condition {@code entry} was read off: one that names an element names it. */
    static ConditionOccurrence conditionOf(OnTheWay entry) {
        return switch (entry) {
            case OnTheWay.TakenIn taken -> taken.named().condition();
            case OnTheWay.Narrowed narrowed -> narrowed.named().condition();
            case OnTheWay.OneOf several -> several.condition();
            case OnTheWay.Counted counted -> counted.condition();
            case OnTheWay.Settled _, OnTheWay.Declined _ -> throw new IllegalStateException(
                    "a condition that names no element is never declined for one: " + entry);
        };
    }
}
