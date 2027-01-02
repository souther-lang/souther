package souther.compiler.inputs;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.RuleReadings;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ways two choices by one question come out together are the ways of each that share an answer,
 * and finding them asks after each answer, and not after each way of the one with each of the
 * other.
 */
class WhatTwoChoicesByOneQuestionTellApartIsToldByTheAnswerTest {

    private static final WhatDecides<?> QUESTION =
            new WhatDecides.WhichCaseItIs(ValueRead.workedOut("a value", List.of()));

    /** Every way of putting three answers and all the rest into the ways of a choice, against the
     *  ways of the one and of the other that some answer is on both of. */
    @Test
    void theWaysTogetherAreTheOnesSomeAnswerIsOn() {
        List<List<HowItCameOut<?>>> every = partitionsOf(List.of(1, 2, 3));
        for (List<HowItCameOut<?>> one : every) {
            for (List<HowItCameOut<?>> other : every) {
                List<HowItCameOut<?>> both = new ArrayList<>();
                for (HowItCameOut<?> way : one) {
                    other.stream().map(each -> met(way, each)).filter(each -> !each.isNone())
                            .forEach(both::add);
                }
                WhichWay together = WhichWay.of(QUESTION, one)
                        .together(WhichWay.of(QUESTION, other));
                assertEquals(WhichWay.of(QUESTION, both), together, () -> one + " and " + other);
                assertEquals(both.size(), together.many(), () -> one + " and " + other);
            }
        }
    }

    /** The cases two by two, and two by two from the second on: twice the ways, asked after twice
     *  as often. */
    @Test
    void theAnswersAreAskedAfterAsOftenAsThereAreAnswers() {
        assertEquals(List.of(16L, 32L), List.of(shifted(8).many(), shifted(16).many()));
        assertTrue(askedFor(16) < 3 * askedFor(8),
                () -> askedFor(8) + " times for eight ways and " + askedFor(16) + " for sixteen");
    }

    /** How they come out together is of the two, so being on another arm, or meeting the other
     *  first, asks after nothing. */
    @Test
    void askedAgainOfOneReadingNoAnswerIsAskedAfter() {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module w1
                behavior m : (n: Int) -> Int
                let m (n) = n
                """, "Main"));
        InputReading read = compilation.db().ask(new Adequacy.Inputs("w1")).value().get("m")
                .reading(RuleReadings.of(compilation, "w1"));
        WhichWay one = WhichWay.of(QUESTION, twoByTwo(2, 0));
        WhichWay other = WhichWay.of(QUESTION, twoByTwo(2, 1));
        assertEquals(4, one.and(other, read).many());
        ACase.asked = 0;
        assertEquals(4, one.and(other, read).many());
        assertEquals(4, other.and(one, read).many());
        assertEquals(0, ACase.asked);
    }

    /** Each answer of a way half of them are on, asked which way it is on: twice the answers are
     *  asked after twice as often, and not once more for each other answer on the way. */
    @Test
    void whichWayAnAnswerIsOnAsksAfterThatAnswer() {
        assertTrue(askedForEachOfTwoHalves(16) < 3 * askedForEachOfTwoHalves(8));
    }

    private static int askedForEachOfTwoHalves(int half) {
        WhichWay halves = WhichWay.of(QUESTION, List.of(casesFrom(0, half), casesFrom(half, half)));
        ACase.asked = 0;
        for (int which = 0; which < 2 * half; which++) {
            assertEquals(1, halves.met(HowItCameOut.as(new ACase(which))).size());
        }
        return ACase.asked;
    }

    private static HowItCameOut<?> casesFrom(int first, int many) {
        return HowItCameOut.oneOf(
                IntStream.range(first, first + many).mapToObj(ACase::new).toList());
    }

    /** The arms of a choice written in another order part the answers the same, and two that are
     *  equal say the same of every answer. */
    @Test
    void theOrderTheWaysAreListedInIsNoPartOfThem() {
        for (List<HowItCameOut<?>> ways : partitionsOf(List.of(1, 2, 3))) {
            WhichWay one = WhichWay.of(QUESTION, ways);
            WhichWay other = WhichWay.of(QUESTION, ways.reversed());
            assertEquals(one, other);
            for (int answer = 1; answer <= 4; answer++) {
                HowItCameOut<?> how = HowItCameOut.as(answer);
                assertEquals(one.met(how), other.met(how), () -> ways + " and " + how);
            }
        }
    }

    private static int askedFor(int ways) {
        ACase.asked = 0;
        shifted(ways);
        return ACase.asked;
    }

    private static WhichWay shifted(int ways) {
        return WhichWay.of(QUESTION, twoByTwo(ways, 0))
                .together(WhichWay.of(QUESTION, twoByTwo(ways, 1)));
    }

    private static List<HowItCameOut<?>> twoByTwo(int ways, int from) {
        return IntStream.range(0, ways).<HowItCameOut<?>>mapToObj(way -> HowItCameOut.oneOf(
                List.of(new ACase(2 * way + from), new ACase((2 * way + from + 1) % (2 * ways)))))
                .toList();
    }

    /** A case that counts how often one is looked up. */
    private record ACase(int which) {

        private static int asked;

        @Override
        public int hashCode() {
            asked++;
            return Integer.hashCode(which);
        }
    }

    @SuppressWarnings("unchecked")
    private static HowItCameOut<Object> met(HowItCameOut<?> one, HowItCameOut<?> other) {
        return ((HowItCameOut<Object>) one).and((HowItCameOut<Object>) other);
    }

    /** Each way of parting {@code answers} and the rest: no way for the rest, a way of their own,
     *  which names every answer another way does. */
    private static List<List<HowItCameOut<?>>> partitionsOf(List<Object> answers) {
        List<List<HowItCameOut<?>>> out = new ArrayList<>();
        for (List<Set<Object>> parted : partedInto(answers)) {
            List<HowItCameOut<?>> named = new ArrayList<>();
            parted.forEach(each -> named.add(HowItCameOut.oneOf(each)));
            out.add(named);
            List<HowItCameOut<?>> besideTheRest = new ArrayList<>(named);
            besideTheRest.add(HowItCameOut.noneOf(answers));
            out.add(besideTheRest);
        }
        return out;
    }

    private static List<List<Set<Object>>> partedInto(List<Object> answers) {
        List<List<Set<Object>>> out = new ArrayList<>(List.of(List.of()));
        for (Object answer : answers) {
            List<List<Set<Object>>> wider = new ArrayList<>();
            for (List<Set<Object>> parted : out) {
                for (int at = 0; at <= parted.size(); at++) {
                    List<Set<Object>> with = new ArrayList<>(parted);
                    if (at == parted.size()) {
                        with.add(Set.of(answer));
                    } else {
                        Set<Object> joined = new HashSet<>(parted.get(at));
                        joined.add(answer);
                        with.set(at, joined);
                    }
                    wider.add(with);
                }
            }
            out = wider;
        }
        return out;
    }
}
