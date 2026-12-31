package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.HeldIn;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.TermPath;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * What a condition on a way states inside a container is stated of the element its name stands
 * for: whether a row takes the way is asked of every condition as that ({@link
 * WayToTheBorder#along}), and what a composer is handed of the way is what it states of one element
 * of each container ({@link ElementsOnTheWay}).
 *
 * <p>Asked of ways written out here: truths at an element of {@code x.items}, each read through a
 * name for the element, and a truth of the row, {@code x.open}.
 */
class AWayHoldsOneElementOfAContainerTest {

    private static final TermPath ITEMS = TermPath.of("x").then("items");
    private static final TermPath PAID = ITEMS.element().then("paid");
    private static final TermPath OPEN = TermPath.of("x").then("open");

    private static final BindingOwner OWNER = new BindingOwner.OfValue("probe", "f");
    private static final BindingId A = new BindingId(OWNER, 1);
    private static final BindingId B = new BindingId(OWNER, 2);

    private static final ElementsNamed.Slot AN_ITEM = new ElementsNamed.Slot(
            new InputReads.ContainerOf.AtAPosition(ITEMS), HeldIn.Part.ELEMENT);

    private static ConditionOccurrence condition(int ordinal) {
        return new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, ordinal);
    }

    private static ConditionReportAnchor anchor(int ordinal) {
        return new ConditionReportAnchor.WhereTheReadingMetIt("probe", condition(ordinal));
    }

    private static ElementsNamed named(BindingId... names) {
        return ElementsNamed.of(List.of(names).stream()
                .map(name -> new ElementsNamed.Named(AN_ITEM, name)).toList());
    }

    /** That what stands at {@code at} is {@code held}, the condition numbered {@code ordinal},
     *  read through {@code names}. */
    private static OnTheWay truth(int ordinal, TermPath at, boolean held, BindingId... names) {
        return new OnTheWay.TakenIn(anchor(ordinal), new RowDemand.ATruth(at, held),
                NamedElements.of(condition(ordinal), named(names)));
    }

    private static OnTheWay truth(int ordinal, TermPath at, BindingId... names) {
        return truth(ordinal, at, true, names);
    }

    private static OnTheWay declined(int ordinal) {
        return new OnTheWay.Declined(condition(ordinal), anchor(ordinal),
                ElementsOnTheWay.ANOTHER_ELEMENT, Optional.empty(), Optional.empty());
    }

    private static OnTheWay eitherOf(int ordinal, List<OnTheWay> one, List<OnTheWay> other) {
        return OnTheWay.OneOf.of(condition(ordinal), anchor(ordinal), List.of(one, other),
                Optional.empty());
    }

    private static boolean someRowTakes(List<OnTheWay> way) {
        return !(new WayToTheBorder(way).along() instanceof OneOfEach.Walked.Closed);
    }

    /**
     * No row takes a way exactly where two conditions on it ask one value for both truths: read
     * through one name, or one of them through none. Whatever is asked of another element, and
     * wherever on the way it stands, is nothing to that.
     */
    @Test
    void twoConditionsContradictEachOtherOnlyAboutOneElement() {
        List<OnTheWay> beside = List.of(
                eitherOf(3, List.of(truth(3, PAID, A)), List.of(truth(3, PAID, B))),
                truth(4, OPEN));
        assertTakenByNoRow(true, truth(0, PAID, A), truth(1, PAID, false, A), beside);
        assertTakenByNoRow(true, truth(0, PAID, A), truth(1, PAID, false), beside);
        assertTakenByNoRow(false, truth(0, PAID, A), truth(1, PAID, false, B), beside);
    }

    private static void assertTakenByNoRow(boolean none, OnTheWay one, OnTheWay other,
                                           List<OnTheWay> beside) {
        List<OnTheWay> way = new ArrayList<>(beside);
        way.add(one);
        way.add(other);
        for (List<OnTheWay> ordered : ordersOf(way)) {
            assertEquals(!none, someRowTakes(ordered), ordered::toString);
        }
    }

    private static List<List<OnTheWay>> ordersOf(List<OnTheWay> way) {
        if (way.isEmpty()) {
            return List.of(List.of());
        }
        List<List<OnTheWay>> orders = new ArrayList<>();
        for (OnTheWay first : way) {
            List<OnTheWay> rest = new ArrayList<>(way);
            rest.remove(first);
            for (List<OnTheWay> after : ordersOf(rest)) {
                List<OnTheWay> order = new ArrayList<>(List.of(first));
                order.addAll(after);
                orders.add(order);
            }
        }
        return Collections.unmodifiableList(orders);
    }

    /** A way no name stood for an element on is handed on as it is. */
    @Test
    void aWayOfTheRowIsHandedOnAsItIs() {
        List<OnTheWay> way = List.of(truth(0, OPEN), truth(1, PAID));
        assertSame(way, handedOn(way, ElementsNamed.NONE));
    }

    /** The first name the way met the element by is kept, what was read through another is
     *  declined, and the row's condition stays. */
    @Test
    void theFirstNameMetIsKept() {
        assertEquals(List.of(truth(0, PAID, A), declined(1), truth(2, OPEN), truth(3, PAID, A)),
                handedOn(List.of(truth(0, PAID, A), truth(1, PAID, B), truth(2, OPEN),
                        truth(3, PAID, A)), ElementsNamed.NONE));
    }

    /** Where the border reads the element, the name it reads it through is kept. */
    @Test
    void theNameTheBorderReadsIsKept() {
        assertEquals(List.of(declined(0), truth(1, PAID, B)),
                handedOn(List.of(truth(0, PAID, A), truth(1, PAID, B)), named(B)));
    }

    /** Where the border reads the element through two names, nothing on the way is kept for it;
     *  a condition read through two names is declined whatever is kept. */
    @Test
    void twoNamesAtOnceAreNoOneElement() {
        assertEquals(List.of(declined(0), truth(1, OPEN)),
                handedOn(List.of(truth(0, PAID, A), truth(1, OPEN)), named(A, B)));
        assertEquals(List.of(truth(0, PAID, A), declined(1)),
                handedOn(List.of(truth(0, PAID, A), truth(1, PAID, A, B)), ElementsNamed.NONE));
    }

    /** Where the border reads the element through a name and through one not known, no name is
     *  the one it reads it through: nothing on the way is kept for the element. */
    @Test
    void anElementAlsoReadThroughAnUnknownNameIsKeptForNoName() {
        ElementsNamed border = ElementsNamed.of(
                List.of(new ElementsNamed.Named(AN_ITEM, B)), Set.of(AN_ITEM));
        assertEquals(List.of(declined(0), declined(1)),
                handedOn(List.of(truth(0, PAID, A), truth(1, PAID, B)), border));
    }

    /** A condition of several ways is on the way as it was made, and the way made along one of its
     *  alternatives holds the element by the name the whole way does. */
    @Test
    void whatIsChosenOfAConditionIsHeldByTheNameTheWayHoldsItBy() {
        OnTheWay several = eitherOf(1, List.of(truth(1, PAID, B), truth(1, OPEN)),
                List.of(truth(1, OPEN)));
        ElementsOnTheWay way =
                new WayToTheBorder(List.of(several, truth(0, PAID, A))).ofOneElementEach();

        assertSame(several, way.entries().getFirst());
        assertEquals(List.of(declined(1), truth(1, OPEN), truth(0, PAID, A)),
                way.heldBy(List.of(truth(1, PAID, B), truth(1, OPEN), truth(0, PAID, A)))
                        .ofOneElementEach().entries());
    }

    private static List<OnTheWay> handedOn(List<OnTheWay> way, ElementsNamed border) {
        return ElementsOnTheWay.of(way, border).entries();
    }
}
