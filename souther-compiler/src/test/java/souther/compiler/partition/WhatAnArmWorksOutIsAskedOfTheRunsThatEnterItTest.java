package souther.compiler.partition;

import org.junit.jupiter.api.Test;
import souther.compiler.check.StatedComparison;
import souther.compiler.core.Core;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReading;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What an arm works out is worked out only by the runs that enter it, so what entering it states
 * holds of the numbers those runs work out: {@code n - 1} on the arm {@code n > 5} ends no run.
 * What was worked out before the arm was entered is worked out by every run, whichever arm it then
 * takes, and the arm says nothing of it.
 */
class WhatAnArmWorksOutIsAskedOfTheRunsThatEnterItTest {

    /** Whether working out the left side of the one comparison against {@code k} {@code body}
     *  writes, over {@code n}, ends no run, asked as a reading that passed it over asks. The
     *  conditions of the arms are comparisons of their own and are not asked. */
    private static boolean theLeftSideEndsNoRun(String body) {
        return askedOfTheLeftSide(body).endsNoRun();
    }

    /** Whether the left side ends no run, and how many comparisons were read to say so. */
    private record Asked(boolean endsNoRun, long comparisonsRead) {}

    private static Asked askedOfTheLeftSide(String body) {
        return askedOfTheLeftSide(body, new WorkedOutToReachIt[1]);
    }

    /** The same, with what was asked left in {@code asked}. */
    private static Asked askedOfTheLeftSide(String body, WorkedOutToReachIt[] asked) {
        ReadComparisons read = ReadComparisons.ofTheAnalysis("""
                module w1
                data T = { p1: Bool, p2: Bool, p3: Bool, p4: Bool, p5: Bool, p6: Bool,
                    q1: Int, q2: Int, q3: Int, q4: Int, q5: Int, q6: Int }
                behavior m : (n: Int, k: Int, t: T) -> Bool
                let m (n, k, t) = %s
                """.formatted(body), "m");
        List<ComparisonReadings.Reading> againstK = read.comparisons().stream()
                .filter(each -> each.statement()
                        instanceof ComparisonReadings.Stated.AComparison compared
                        && Core.withoutStanding(compared.comparison().right())
                                instanceof Core.Read name && name.name().equals("k"))
                .toList();
        assertEquals(1, againstK.size(), () -> "one comparison against k: " + read.comparisons());
        ComparisonReadings.Reading only = againstK.getFirst();
        StatedComparison stated =
                ((ComparisonReadings.Stated.AComparison) only.statement()).comparison();
        InputReading fresh = read.inputs().reading(read.rules());
        asked[0] = WorkedOutToReachIt.of(fresh);
        long[] comparisons = {0};
        Pullback.COMPARISONS_READ = comparisons;
        try {
            boolean endsNoRun = asked[0]
                    .endsNoRunWhereItWasPassedOver(new Denotation(stated.left(), only.reads()));
            return new Asked(endsNoRun, comparisons[0]);
        } finally {
            Pullback.COMPARISONS_READ = null;
        }
    }

    @Test
    void anOperationTheConditionOfItsArmKeepsWithinItsTypeEndsNoRun() {
        assertTrue(theLeftSideEndsNoRun("(if n > 5 then n - 1 else 3) >= k"));
    }

    @Test
    void theSameOperationOnTheOtherArmMayEndOne() {
        assertFalse(theLeftSideEndsNoRun("(if n > 5 then 3 else n - 1) >= k"));
    }

    @Test
    void aValueBoundBeforeTheArmIsWorkedOutOnEveryRun() {
        assertFalse(theLeftSideEndsNoRun("{ let x = n + 1 \n (if n < 0 then x else 0) >= k }"));
    }

    @Test
    void aValueBoundOnTheArmIsWorkedOutOnlyByTheRunsThatEnterIt() {
        assertTrue(theLeftSideEndsNoRun(
                "(if n > 5 then { let x = n - 1 \n x } else 3) >= k"));
    }

    @Test
    void anArmNoRunEntersWithTheOneAboveItEndsNoRun() {
        assertTrue(theLeftSideEndsNoRun(
                "(if n > 5 then (if n < 3 then n + 1 else 0) else 0) >= k"));
    }

    @Test
    void whatANameComesToOnAnArmIsNotWhatItComesToBesideIt() {
        assertFalse(theLeftSideEndsNoRun(
                "{ let p = Int.max(n, 0) \n Int.max(if n < 5 then p + 1 else 0, p + 1) >= k }"));
    }

    @Test
    void theConditionOfAnArmIsReadOnlyWhereSomethingOnItMayEndARun() {
        assertEquals(new Asked(true, 0), askedOfTheLeftSide("(if n > 5 then n else 3) >= k"));
    }

    @Test
    void anArmPastArmsNoRunEntersTogetherHasItsConditionUnread() {
        assertEquals(new Asked(true, 2), askedOfTheLeftSide("(if n > 5 then (if n < 3 then"
                + " (if n > 10 then n + 1 else 0) else 0) else 0) >= k"));
    }

    /** An arm a truth decides leaves every number where it was, so what a name comes to past such
     *  arms is one answer, whichever of them a run entered: as many more for the same number of
     *  names, and not for each way through the arms. */
    @Test
    void whatANameComesToIsKeptByWhatTheArmsLeaveOfTheInput() {
        asManyMoreAreKeptForAsManyMoreNames("t.p%d");
    }

    /** An arm of a condition on a number the name is not worked out of leaves the name what it
     *  was, however it narrows that number. */
    @Test
    void whatANameComesToIsNotAskedAgainPastArmsOfNumbersItDoesNotRead() {
        asManyMoreAreKeptForAsManyMoreNames("t.q%d > 0");
    }

    private static void asManyMoreAreKeptForAsManyMoreNames(String condition) {
        long two = answersKept(2, condition);
        long four = answersKept(4, condition);
        assertTrue(four > two, "what each name comes to is kept");
        assertEquals(four - two, answersKept(6, condition) - four);
    }

    /** {@code t.q1 < 10} says nothing of {@code n} by itself: it bounds {@code n} by the arm
     *  before it, so a name worked out of {@code n} alone is asked past both. */
    @Test
    void anArmOfANumberRelatedToWhatANameReadsIsAskedPast() {
        String past = "{ let b = if t.p1 then n else 0 \n (if n < t.q1 then"
                + " (if %s then b + 9223372036854775797 else 0) else 0) >= k }";
        assertTrue(askedOfTheLeftSide(past.formatted("t.q1 < 10")).endsNoRun());
        assertFalse(askedOfTheLeftSide(past.formatted("t.q2 < 10")).endsNoRun());
    }

    /** How many answers of what a value comes to are kept, asking the last of a chain of
     *  {@code names}, each the one before it on both arms of a choice by a {@code condition} of
     *  its own. */
    private static long answersKept(int names, String condition) {
        StringBuilder body = new StringBuilder("{ let a0 = 0 \n ");
        for (int i = 1; i <= names; i++) {
            body.append("let a%d = if %s then a%d + 1 else a%d \n "
                    .formatted(i, condition.formatted(i), i - 1, i - 1));
        }
        WorkedOutToReachIt[] asked = {null};
        assertTrue(askedOfTheLeftSide(body + "a" + names + " >= k }", asked).endsNoRun());
        return WhatAnswersHold.heldBy(asked[0]).places(WhereAValueComesFrom.class);
    }
}
