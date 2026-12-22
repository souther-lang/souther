package souther.compiler.publish;

import org.junit.jupiter.api.Test;

import souther.compiler.observe.Figure;
import souther.compiler.observe.Incompleteness;
import souther.compiler.observe.Limits;
import souther.compiler.observe.RunSensitivity;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.partition.ReadingGap;
import souther.compiler.query.EstablishmentGap;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Every canonical publication order holds all of its kind, and no kind has two of them.
 *
 * <p>Of the orders that are written down, and not of every kind of reason there is. A kind that
 * arrives in the order the model has is published in that one ({@link SourceOrdered}) and has
 * nothing written for it here.
 *
 * <p>An order is a sequence, so repeats, pairs out of order and two members in one place are all
 * things a sequence cannot hold. What a sequence can be wrong about is holding fewer members than
 * the kind has — a reason nothing would ever publish — and about there being a second sequence over
 * the same kind somewhere else, which is the thing that puts two lines of one block in two orders.
 * Both are asked of every order there is rather than of the one somebody was editing.
 *
 * <p>The population is read off the declarations. What the kinds are is read off the types, and
 * which orders exist is read off the one place that declares them — so an order added, or a member
 * added to a kind, arrives here without anybody adding a line.
 *
 * <p>That nothing else declares one is not asked here. It is a question about who calls the two
 * factories rather than about what any class holds, and it is asked of the compiled code in
 * {@code OnlyOnePlaceDeclaresAPublicationOrderTest}.
 */
class ACanonicalPublicationOrderIsCompleteAndOnePerKindTest {

    /**
     * Every order holds every member of its kind, once each.
     *
     * <p>The one property a written sequence cannot carry for itself. A member the order leaves out
     * is one a report could be owed and no order anywhere would place — the widening would be made,
     * every other test would go on passing, and the sentence would quietly answer a narrower
     * question than the type does.
     */
    @Test
    void everyOrderHoldsEveryMemberOfItsKind() throws Exception {
        for (Map.Entry<String, CanonicalSelection.Order<?>> each : declaredOrders().entrySet()) {
            List<Object> slots = membersAtThePlacesOf(each.getValue());
            assertEquals(universeOf(slots), new LinkedHashSet<>(slots),
                    () -> each.getKey() + " does not say every member of its kind, or says one"
                            + " nothing else does");
            assertEquals(slots.size(), Set.copyOf(slots).size(),
                    () -> each.getKey() + " says a member twice");
        }
    }

    /**
     * One kind, one order.
     *
     * <p>What the whole of this is for. A kind said in two places — an observation's code is said of
     * a reading that stopped short and again of a value nothing could read back — put in order twice
     * would put the same pair of reasons in two orders on two lines of one block, and nothing in
     * either line would say which was meant.
     */
    @Test
    void noKindIsPutInOrderTwice() throws Exception {
        Map<Class<?>, String> byKind = new LinkedHashMap<>();
        for (Map.Entry<String, CanonicalSelection.Order<?>> each : declaredOrders().entrySet()) {
            Class<?> kind = kindOf(membersAtThePlacesOf(each.getValue()));
            String already = byKind.put(kind, each.getKey());
            assertEquals(null, already,
                    () -> kind.getSimpleName() + " is put in order by " + already + " and by "
                            + each.getKey() + ", and the two are free to differ");
        }
    }

    /**
     * A kind written out of another kind's order carries that order and does not restate it.
     *
     * <p>The reading gaps are the observation codes with the one reason that is no observation's
     * after them. Written again rather than composed, the two would be two orders over the codes
     * that agree until somebody moves one of them. An observation is placed at its code, since
     * the figures it carries are what it was met at.
     */
    @Test
    void theReadingGapsAreTheObservationCodesAndNotASecondOrderOverThem() {
        List<Object> codesInReadingOrder = new ArrayList<>();
        for (Object place : PublicationOrders.READING_GAPS.slots()) {
            if (place instanceof Incompleteness.Code it) {
                codesInReadingOrder.add(it);
            }
        }

        assertEquals(PublicationOrders.OBSERVATION_CODES.slots(), codesInReadingOrder,
                "a reading that met an observation's code is that code, and there is one order"
                        + " over the codes");
    }

    /**
     * What comes out of an order is that order with what was not held left out.
     *
     * <p>Said of the mechanism rather than of a value it made, and of every order at once. The
     * order the members arrived in is the walk's, so a selection that kept any of it would be a
     * report a reader cannot compare with the last run.
     */
    @Test
    void whatIsKeptIsTheOrderItselfWithWhatIsHeldLeftIn() throws Exception {
        for (Map.Entry<String, CanonicalSelection.Order<?>> each : declaredOrders().entrySet()) {
            List<Object> slots = membersAtThePlacesOf(each.getValue());
            if (slots.getFirst() instanceof Class<?>) {
                // An order over arms places values this cannot make: what a member of one holds is
                // the arm's, and building one here would be this test deciding it.
                continue;
            }
            @SuppressWarnings("unchecked")
            CanonicalSelection.Order<Object> order =
                    (CanonicalSelection.Order<Object>) each.getValue();

            assertEquals(slots, order.keep(slots).written(),
                    () -> each.getKey() + " does not keep everything it holds");
            assertEquals(slots, order.keep(slots.reversed()).written(),
                    () -> each.getKey() + " kept the order they arrived in");
            assertEquals(List.of(), order.keep(List.of()).written(),
                    () -> each.getKey() + " made something of nothing being held");
            assertEquals(List.of(slots.getLast()), order.keep(List.of(slots.getLast())).written(),
                    () -> each.getKey() + " does not keep one of them on its own");
        }
    }

    /**
     * An observation is placed at its code whatever figure it was met at, so one code met at two
     * figures is two members for one place, which a holder makes one before it asks.
     */
    @Test
    void oneCodeAtTwoFiguresIsTwoMembersForOnePlace() {
        assertThrows(IllegalArgumentException.class,
                () -> PublicationOrders.READING_GAPS.keep(List.of(
                        ReadingGap.of(Incompleteness.Cause.at(Incompleteness.Code.VALUE_TRUNCATED,
                                Limits.DEFAULT.nodesFigure())),
                        ReadingGap.of(Incompleteness.Cause.at(Incompleteness.Code.VALUE_TRUNCATED,
                                Limits.DEFAULT.textFigure())))),
                "one code at two figures is one reason, and the order is not what makes it one");
    }

    /**
     * A member with no place in the order is refused rather than dropped.
     *
     * <p>Dropped, it would be a reason something is open that no report anywhere says. What is
     * handed over is what was met, and an order that cannot place one of them is the order being
     * wrong rather than the reason.
     */
    @Test
    void aMemberWithNoPlaceInTheOrderIsRefused() {
        @SuppressWarnings("unchecked")
        CanonicalSelection.Order<Object> codes =
                (CanonicalSelection.Order<Object>) (CanonicalSelection.Order<?>)
                        PublicationOrders.OBSERVATION_CODES;

        assertThrows(IllegalArgumentException.class,
                () -> codes.keep(List.of(ReadingGap.NO_VALUE)),
                "a member of another kind has no place here, and saying so is the answer");
    }

    /**
     * Two members in one place are refused, and one member arriving twice is one member.
     *
     * <p>The two are not the same thing. A reason met at seven readings is one reason, and a place
     * with room for one that two different things want is an order that cannot say what happened.
     */
    @Test
    void twoMembersInOnePlaceAreRefusedAndOneMetTwiceIsOne() {
        assertEquals(List.of(Incompleteness.Code.VALUE_TRUNCATED),
                PublicationOrders.OBSERVATION_CODES.keep(List.of(
                        Incompleteness.Code.VALUE_TRUNCATED,
                        Incompleteness.Code.VALUE_TRUNCATED)).written(),
                "one reason met twice is one reason");
        assertThrows(IllegalArgumentException.class,
                () -> PublicationOrders.ESTABLISHMENT_GAPS.keep(List.of(
                        EstablishmentGap.Observation.of(
                                List.of(Incompleteness.Code.VALUE_TRUNCATED),
                                List.of(Limits.DEFAULT.nodesFigure())),
                        EstablishmentGap.Observation.of(
                                List.of(Incompleteness.Code.VALUE_UNREADABLE), List.of()))),
                "two observations are one observation naming both, and putting them in order is"
                        + " not what makes them one");
    }

    /** Every order this compiler publishes anything in, by the name it is declared under. */
    private static Map<String, CanonicalSelection.Order<?>> declaredOrders() throws Exception {
        Map<String, CanonicalSelection.Order<?>> out = new LinkedHashMap<>();
        for (Field each : PublicationOrders.class.getDeclaredFields()) {
            if (each.getType().equals(CanonicalSelection.Order.class)
                    && Modifier.isStatic(each.getModifiers())) {
                each.setAccessible(true);
                out.put(each.getName(), (CanonicalSelection.Order<?>) each.get(null));
            }
        }
        assertTrue(out.size() > 1, "the orders are read off the declarations, and this found none");
        return out;
    }

    /**
     * A member of {@code order} at each of its places, in order.
     *
     * <p>The places themselves wherever they are members. The reading gaps place an observation at
     * its code, since what it carries beside the code is the figure it was met at and not a reason
     * of its own; there the member is an observation of that code.
     */
    private static List<Object> membersAtThePlacesOf(CanonicalSelection.Order<?> order) {
        if (order != PublicationOrders.READING_GAPS) {
            return order.slots();
        }
        List<Object> out = new ArrayList<>();
        for (Object place : order.slots()) {
            out.add(place instanceof Incompleteness.Code code ? anObservationOf(code)
                    : place == ReadingGap.CasesNotWorkedOut.class ? CASES_NOT_WORKED_OUT : place);
        }
        return out;
    }

    /** Cases nobody worked out, at a figure: the place is the kind, whatever figures it was met
     *  at, as an observation's is its code. */
    private static final ReadingGap CASES_NOT_WORKED_OUT = new ReadingGap.CasesNotWorkedOut(
            List.of(new Figure.Budget(CompositionBudget.CASES_A_LINE_IS_TAKEN_APART_INTO,
                    CompositionBudget.CASES_A_LINE_IS_TAKEN_APART_INTO.declared())));

    /** An observation of {@code code}, at a figure where a figure is what decides it. */
    private static ReadingGap anObservationOf(Incompleteness.Code code) {
        return ReadingGap.of(code.runSensitivity() == RunSensitivity.MAY_CHANGE
                ? Incompleteness.Cause.at(code, Limits.DEFAULT.nodesFigure())
                : Incompleteness.Cause.of(code));
    }

    /** What kind an order is over, read off what it places. */
    private static Class<?> kindOf(List<Object> slots) {
        Object first = slots.getFirst();
        if (first instanceof Class<?> arm) {
            return sealedOver(arm);
        }
        if (first instanceof Enum<?> constant) {
            return constant.getDeclaringClass();
        }
        if (!anArm(first.getClass()) && namesOnly(first.getClass())) {
            return first.getClass();
        }
        return sealedOver(first.getClass());
    }

    /** Every member the kind of {@code slots} has. */
    private static Set<Object> universeOf(List<Object> slots) throws Exception {
        Object first = slots.getFirst();
        if (first instanceof Class<?> arm) {
            return new LinkedHashSet<>(List.of(sealedOver(arm).getPermittedSubclasses()));
        }
        if (first instanceof Enum<?> constant) {
            return new LinkedHashSet<>(List.of(constant.getDeclaringClass().getEnumConstants()));
        }
        if (!anArm(first.getClass()) && namesOnly(first.getClass())) {
            return new LinkedHashSet<>(valuesOf(first.getClass()));
        }
        Set<Object> out = new LinkedHashSet<>();
        for (Class<?> arm : sealedOver(first.getClass()).getPermittedSubclasses()) {
            out.addAll(valuesOf(arm));
        }
        return out;
    }

    /**
     * Every value one arm of a sum has.
     *
     * <p>Read off the arm rather than written down beside it. An arm this cannot enumerate says so
     * — the check is then one nobody can rely on, and a reader is told which arm to say how to
     * count rather than left with a test that quietly stopped covering it.
     */
    private static List<Object> valuesOf(Class<?> arm) throws Exception {
        if (arm == ReadingGap.Observation.class) {
            // One per code, whatever figure it was met at: the figure is where it was met.
            List<Object> out = new ArrayList<>();
            for (Incompleteness.Code code : Incompleteness.Code.values()) {
                out.add(anObservationOf(code));
            }
            return Collections.unmodifiableList(out);
        }
        if (arm == ReadingGap.ReachNotRead.class) {
            // One per word, whatever figure it was met at: the figure is where it was met.
            List<Object> out = new ArrayList<>();
            for (ReadingGap.ReachNotRead.Why why : ReadingGap.ReachNotRead.Why.values()) {
                out.add(new ReadingGap.ReachNotRead(why));
            }
            return Collections.unmodifiableList(out);
        }
        if (arm == ReadingGap.CasesNotWorkedOut.class) {
            // One, whatever figures it was met at.
            return List.of(CASES_NOT_WORKED_OUT);
        }
        RecordComponent[] held = arm.getRecordComponents();
        if (held == null) {
            return fail(arm.getSimpleName() + " is not a record, and this does not know what values"
                    + " it has: say here how they are counted");
        }
        if (held.length == 0) {
            return List.of(arm.getDeclaredConstructor().newInstance());
        }
        if (namesOnly(arm)) {
            // Every combination of the names it holds, one component at a time.
            Class<?>[] types = new Class<?>[held.length];
            List<List<Object>> combinations = List.of(List.of());
            for (int i = 0; i < held.length; i++) {
                types[i] = held[i].getType();
                List<List<Object>> longer = new ArrayList<>();
                for (List<Object> prefix : combinations) {
                    for (Object constant : types[i].getEnumConstants()) {
                        List<Object> next = new ArrayList<>(prefix);
                        next.add(constant);
                        longer.add(next);
                    }
                }
                combinations = longer;
            }
            List<Object> out = new ArrayList<>();
            for (List<Object> each : combinations) {
                out.add(arm.getDeclaredConstructor(types).newInstance(each.toArray()));
            }
            return Collections.unmodifiableList(out);
        }
        return fail(arm.getSimpleName() + " holds more than names of something finite, so the"
                + " values it has are not something this can count: say here how they are");
    }

    /** Whether a kind is a record of names and nothing else, whose values are every combination
     *  of them. */
    private static boolean namesOnly(Class<?> kind) {
        RecordComponent[] held = kind.getRecordComponents();
        if (held == null || held.length == 0) {
            return false;
        }
        for (RecordComponent each : held) {
            if (!each.getType().isEnum()) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code kind} is one arm of a sum, which is then the kind an order over it is of. */
    private static boolean anArm(Class<?> kind) {
        for (Class<?> each : kind.getInterfaces()) {
            if (each.isSealed()) {
                return true;
            }
        }
        return false;
    }

    /** The sum {@code arm} is one of. */
    private static Class<?> sealedOver(Class<?> arm) {
        for (Class<?> each : arm.getInterfaces()) {
            if (each.isSealed()) {
                return each;
            }
        }
        return fail(arm.getSimpleName() + " is placed by an order and is no arm of a sum, so what"
                + " the kind is cannot be read off it");
    }

}
