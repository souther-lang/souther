package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.inputs.TermPath;
import souther.test.Allocated;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every statement a kind of statement holds in its components is one of the parts it says it
 * holds ({@link Proposition#partsHeld}), and its spelling tells two apart that differ in one.
 *
 * <p>Read off the components and not off a list kept here: a kind that comes to hold another
 * statement is a kind every reader of the parts has to meet, and the readers ask
 * {@code partsHeld} for them. A statement a search keeps of a node having nothing below was held
 * and met by none of them — not by the reader of what was left unread, nor by the count of what a
 * step concludes — until each was asked to read it.
 */
class EveryStatementAStatementHoldsIsAPartEveryReaderMeetsTest {

    private static Proposition truth(String at) {
        return new Proposition.Truth(new DecisionSubject.AnInput(TermPath.of(at)), true);
    }

    /** One of every kind that holds statements, each holding every one it can. */
    private static Map<Class<?>, Proposition> samples() {
        Map<Class<?>, Proposition> out = new LinkedHashMap<>();
        out.put(Proposition.WhereItAnswers.class,
                new Proposition.WhereItAnswers(truth("a"), truth("b")));
        out.put(Proposition.All.class, new Proposition.All(List.of(truth("a"), truth("b"))));
        out.put(Proposition.Any.class, new Proposition.Any(List.of(truth("a"), truth("b"))));
        out.put(Proposition.OnAnApplication.class,
                new Proposition.OnAnApplication(List.of(truth("a"), truth("b"))));
        out.put(Proposition.SoManyHold.class, new Proposition.SoManyHold(
                List.of(truth("a"), truth("b")), List.of(1, 2), List.of(1)));
        out.put(Proposition.Some.class, new Proposition.Some(
                new DecisionSubject.AnInput(TermPath.of("xs")), truth("a"), true));
        out.put(Proposition.SomeReachable.class, new Proposition.SomeReachable(TermPath.of("t"),
                TermPath.of("t"), List.of("children"), truth("t.a"),
                Optional.of(truth("t.leaf")), true));
        return out;
    }

    @Test
    void everyKindHoldingAStatementHasASampleHere() {
        Set<Class<?>> holding = new LinkedHashSet<>();
        for (Class<?> kind : Proposition.class.getPermittedSubclasses()) {
            for (RecordComponent component : kind.getRecordComponents()) {
                if (holdsStatements(component.getGenericType())) {
                    holding.add(kind);
                }
            }
        }
        assertEquals(holding, samples().keySet(), "a kind that holds statements and no sample here");
    }

    @Test
    void everyStatementInAComponentIsAPartHeld() throws Exception {
        for (Map.Entry<Class<?>, Proposition> each : samples().entrySet()) {
            List<Proposition> inComponents = new ArrayList<>();
            for (RecordComponent component : each.getKey().getRecordComponents()) {
                if (holdsStatements(component.getGenericType())) {
                    statementsIn(component.getAccessor().invoke(each.getValue()), inComponents);
                }
            }
            assertFalse(inComponents.isEmpty(), each.getKey().getSimpleName());
            assertEquals(inComponents, each.getValue().partsHeld(),
                    each.getKey().getSimpleName());
        }
    }

    /** Holding another statement for one of its parts, a statement is the one its kind makes of
     *  them, with everything else it says kept. */
    @Test
    void aStatementWithAPartPutAsAnotherIsTheOneHoldingTheOther() {
        DecisionSubject container = new DecisionSubject.AnInput(TermPath.of("xs"));
        Proposition one = truth("a");
        Proposition instead = truth("aa");
        for (Class<? extends Proposition> kind : CompoundSamples.COMPOUNDS) {
            // The ways are another writing of the statement they come to, which is what is put.
            boolean ways = kind == Proposition.OfTheWays.class;
            Proposition stated = CompoundSamples.holding(kind, one, truth("b"), container);
            Proposition put = stated.withEachPart(StatementReading.over((each, _) ->
                    (ways || each.equals(one)) ? instead : each));
            assertEquals(ways ? instead
                    : CompoundSamples.holding(kind, instead, truth("b"), container), put,
                    kind.getSimpleName());
        }
    }

    /** A statement none of whose parts changed is that statement and not another like it, and one
     *  a part of which comes to nothing comes to nothing. */
    @Test
    void aStatementNoPartOfWhichChangedIsItself() {
        DecisionSubject container = new DecisionSubject.AnInput(TermPath.of("xs"));
        for (Class<? extends Proposition> kind : CompoundSamples.COMPOUNDS) {
            Proposition stated = CompoundSamples.holding(kind, truth("a"), truth("b"), container);
            assertSame(stated, stated.withEachPart(StatementReading.over((each, _) -> each)),
                    kind.getSimpleName());
            assertEquals(Optional.empty(), stated.whereEachPartIs(
                    StatementReading.over((_, _) -> Optional.empty())), kind.getSimpleName());
        }
    }

    /** The first part that comes to nothing settles the answer, so no part after it is read. */
    @Test
    void noPartAfterTheFirstThatComesToNothingIsRead() {
        Proposition stated = Proposition.any(List.of(truth("a"), truth("b"), truth("c")));
        List<Proposition> parts = stated.partsHeld();
        List<Proposition> read = new ArrayList<>();
        StatementReading<Optional<Proposition>> reading = StatementReading.over((each, _) -> {
            read.add(each);
            return each == parts.get(1) ? Optional.empty() : Optional.of(each);
        });

        assertEquals(Optional.empty(), stated.whereEachPartIs(reading));
        assertEquals(parts.subList(0, 2), read);
    }

    /** A statement whose parts are each the part they were is handed back with no list of them
     *  gathered: a list of the parts alone is four bytes for each. */
    @Test
    void nothingIsGatheredForAStatementNoPartOfWhichChanged() {
        List<Proposition> parts = new ArrayList<>();
        for (int at = 0; at < 2_000; at++) {
            parts.add(truth("p" + at));
        }
        Proposition stated = new Proposition.All(parts);

        Runnable putEachBack = () -> {
            Proposition.OfOtherParts made = new Proposition.OfOtherParts(stated);
            stated.partsHeld().forEach(made::put);
            assertSame(stated, made.statement());
        };
        // Once before it is counted: the first run loads what it runs.
        putEachBack.run();
        long allocated = Allocated.byWhichMayBeNothing(putEachBack);

        assertTrue(allocated < 4L * parts.size(), () -> allocated + " bytes for " + parts.size()
                + " parts left as they are");
    }

    /** Two searches told apart only by what is said of the node having nothing below are two. */
    @Test
    void aSearchIsSpelledWithWhatItSaysOfNothingBelow() {
        Proposition.SomeReachable one = new Proposition.SomeReachable(TermPath.of("t"),
                TermPath.of("t"), List.of("children"), truth("t.a"),
                Optional.of(truth("t.leaf")), true);
        Proposition.SomeReachable other = new Proposition.SomeReachable(TermPath.of("t"),
                TermPath.of("t"), List.of("children"), truth("t.a"),
                Optional.of(truth("t.empty")), true);
        Proposition.SomeReachable unsaid = new Proposition.SomeReachable(TermPath.of("t"),
                TermPath.of("t"), List.of("children"), truth("t.a"), Optional.empty(), true);

        assertNotEquals(one.spelledOut(), other.spelledOut());
        assertNotEquals(one.spelledOut(), unsaid.spelledOut());
    }

    /** A part nothing read where the node has nothing below is a part nothing read. */
    @Test
    void aStopWhereNothingIsBelowIsAStop() {
        WhyUnread why = new WhyUnread.NoNumberOnARun();
        Proposition.SomeReachable reached = new Proposition.SomeReachable(TermPath.of("t"),
                TermPath.of("t"), List.of("children"), truth("t.a"),
                Optional.of(new Proposition.Unread(Optional.empty(), 0, why, false, true)), true);

        assertEquals(List.of(why), Proposition.stopsIn(reached));
    }

    private static boolean holdsStatements(Type type) {
        if (type == Proposition.class || type == PartsInOrder.class) {
            return true;
        }
        return type instanceof ParameterizedType generic
                && (generic.getRawType() == List.class || generic.getRawType() == Optional.class)
                && generic.getActualTypeArguments()[0] == Proposition.class;
    }

    private static void statementsIn(Object component, List<Proposition> into) {
        switch (component) {
            case Proposition one -> into.add(one);
            case Optional<?> maybe -> maybe.ifPresent(one -> into.add((Proposition) one));
            case List<?> each -> each.forEach(one -> into.add((Proposition) one));
            default -> throw new IllegalArgumentException("no statement in " + component);
        }
    }
}
