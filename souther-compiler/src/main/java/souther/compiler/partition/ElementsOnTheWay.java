package souther.compiler.partition;

import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.Requirements;
import souther.compiler.inputs.SearchRegion;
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
public record ElementsOnTheWay(List<OnTheWay> entries, ElementsNamed held) {

    /**
     * Why a condition read of another element than the one the way holds was not taken in: what
     * it states was read, and the way has no place for a second element beside the first.
     */
    static final List<WhyNotTaken> ANOTHER_ELEMENT = List.of(new WhyNotTaken.OutsideDomain(
            WhyNotTaken.DomainLimit.ANOTHER_ELEMENT_THAN_THE_WAY_HOLDS));

    /**
     * {@code stated}, and what follows from the statements among them of one element
     * ({@link RemaindersOfAnElement}), beside {@code border}, the elements the border is read of.
     *
     * <p>What the row is asked is taken in first, whatever its place: a case of the row's decides
     * where a name the cases of a sum share stands, and by it two elements of two containers may
     * come to one position. The second of them is then another element as well, though no name says
     * so, and is told by what it requires holding beside the row and not beside the first.
     */
    static ElementsOnTheWay of(List<OnTheWay> stated, ElementsNamed border) {
        List<OnTheWay> way = RemaindersOfAnElement.withWhatFollows(stated);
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

    /** {@code entries}, which state what a row past the way is past as well or instead, holding
     *  each element by the name the way holds it by. */
    WayToTheBorder heldBy(List<OnTheWay> entries) {
        return new WayToTheBorder(entries, held);
    }

    /** Whether {@code entry} and everything inside it reads each element through one name, and
     *  through no other than the way holds it by. */
    boolean holdsThoseOf(OnTheWay entry) {
        return namedIn(entry).ofOneValueEachBeside(held);
    }

    /** {@code inside}, a condition the way holds inside another, as it is kept where that states
     *  it: declined where it reads an element through another name than the way holds it by. */
    OnTheWay asHeld(OnTheWay inside) {
        ElementsNamed named = namedByItself(inside);
        return (named.isEmpty() || named.ofOneValueEachBeside(held)) ? inside : declined(inside);
    }

    /**
     * {@code base} narrowed by what of the {@link OnTheWay.TakenIn} entries a region can say, in
     * the order they are written.
     *
     * <p>Three things hold of what comes back, and the first two are {@link SearchRegion}'s own:
     *
     * <pre>what reaches the border ⊆ this ⊆ what the declarations leave</pre>
     *
     * <p>A {@link OnTheWay.Declined} entry never narrows it — it is the record that something on the
     * way is not represented in what comes back. Nor does a {@link OnTheWay.Settled} one, which asks
     * nothing of a row or is a way none takes ({@link WayToTheBorder#neverComesOut}).
     *
     * <p>And what a {@link OnTheWay.TakenIn} entry asks is what a composer builds a row to meet;
     * the region carries the part of it a region can say, which is settled where the entry is made
     * rather than hoped for here. A relation is that whole; that some element meets something is
     * the container holding one; that every element does is nothing a region says, since a
     * container holding none meets it and a region reads a term inside the elements as one that is
     * there. Nor is the region narrower for each relation: a constraint the rules already hold is
     * taken in again and leaves it where it was. What holds is the one thing a reader of an account
     * acts on — that the region a search runs over admits every row that meets what was taken in.
     */
    public SearchRegion narrowing(SearchRegion base) {
        return WayToTheBorder.withTheYearsLeftBy(base.narrowingsKept().through(base,
                takenIntoTheRegion(), TakenConstraint::narrowing),
                asking(RowDemand.OnARemainder.class));
    }

    /**
     * What {@link #narrowing} takes into a region, in the order it takes it in: the region a way
     * leaves is the base with each of these taken in, and the years the remainders of the way
     * leave a date ({@link WayToTheBorder#withTheYearsLeftBy}), and nothing else.
     */
    public List<TakenConstraint> takenIntoTheRegion() {
        return entries.stream().flatMap(each -> WayToTheBorder.takenInBy(each).stream()).toList();
    }

    /**
     * What has to be true of the parameters for a row to reach the border, off the narrowings the
     * way took in.
     *
     * <p>The other half of what a region is. A region says which numbers a position may hold and has
     * no word for which case a value turned out to be, so a fork on the way lands here — and a
     * composer holding both is holding the whole of what this reading could state.
     *
     * <p>Or nothing, where two narrowings on the way cannot hold together. That is a way no row
     * takes, which is a fact about the model and not something to compose against: read as an
     * absence of requirements, a row would be composed for a border down a path nothing reaches.
     */
    public Requirements.Merge requirements() {
        Requirements out = Requirements.NONE;
        for (OnTheWay each : entries) {
            if (each instanceof OnTheWay.Narrowed narrowed) {
                Requirements.Merge both = out.merge(narrowed.requirements());
                if (!(both instanceof Requirements.Merge.Merged merged)) {
                    return both;
                }
                out = merged.requirements();
            }
        }
        return new Requirements.Merge.Merged(out);
    }

    /**
     * Which value each {@code Bool} position the way read is asked to hold, off the truths it took
     * in — the third of what a row has to be, beside {@link #narrowing} and {@link #requirements}.
     *
     * <p>Or the position asked for both, which is a way no row takes for the reason two narrowings
     * no position holds together are: whichever condition said which, no value is both.
     */
    public TruthsAsked.Merge truths() {
        return TruthsAsked.of(asking(RowDemand.ATruth.class));
    }

    /** Each demand of {@code kind} the way asks of a row. */
    private <T> List<T> asking(Class<T> kind) {
        return takenIn().stream().map(OnTheWay.TakenIn::demand)
                .filter(kind::isInstance).map(kind::cast).toList();
    }

    /**
     * What the way asks of a row, each where it was taken in. Only some of them narrow a region
     * built from this: what every element meets leaves it as it is, since a container holding none
     * meets it.
     */
    public List<OnTheWay.TakenIn> takenIn() {
        return only(entries, OnTheWay.TakenIn.class);
    }

    private static <T> List<T> only(List<OnTheWay> entries, Class<T> kind) {
        return entries.stream().filter(kind::isInstance).map(kind::cast).toList();
    }

    /** The ones this reading could state in neither vocabulary, which is what a search composing
     *  against both of them still does not represent — inside an alternative as much as beside
     *  one. */
    public List<OnTheWay.Declined> declined() {
        return only(stated(), OnTheWay.Declined.class);
    }

    /**
     * Every condition the way states, in the order it states them: a condition of several ways,
     * and after it what each of its alternatives states, in the order they are kept.
     *
     * <p>The one walk of the way's conditions that goes inside an alternative, so that a reader
     * placing something on the way and a reader asking what it declined go inside it alike. Placed
     * by the conditions on top alone, two conditions inside one alternative and inside another
     * would be at no place of the way, and what came of them in whatever order it was put
     * together in.
     *
     * <p>As a composer is handed them. One inside an alternative is held against the elements the
     * way itself holds, whichever alternative is taken; what else is declined along the
     * alternatives chosen together is said by the way they make.
     */
    public List<OnTheWay> stated() {
        List<OnTheWay> out = new ArrayList<>();
        OnTheWay.eachOnce(entries, each -> out.add(asHeld(each)));
        return List.copyOf(out);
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
