package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.semantics.TakenAs;

import java.math.BigInteger;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a date's count of days leaves by a divisor is held beside what its parts are left: a walk
 * meets the dates of both, and says there are none only where it went as far as both repeat. The
 * dates are told here by {@link LocalDate}, and not by the class.
 */
class WhatTheDayCountedLeavesIsAClassOfDatesTest {

    private static final LocalDate A_SUNDAY = LocalDate.of(2026, 1, 4);

    private static final DatePartsLeft SUNDAYS = daysLeaving(A_SUNDAY.toEpochDay(), 7);

    private static DatePartsLeft daysLeaving(long residue, long modulus) {
        return DatePartsLeft.onDaysOf(new Congruences(BigInteger.valueOf(residue),
                BigInteger.valueOf(modulus)));
    }

    private static DatePartsLeft at(TakenAs.DatePart part, long value) {
        return DatePartsLeft.leaving(part, WholeNumberRuns.of(List.of(BigInteger.valueOf(value))));
    }

    /** The Sundays that are the thirteenth of their month, from either end of two years. */
    @Test
    void aWalkMeetsTheDatesOfTheWeekdayAndThePartAlike() {
        DatePartsLeft both = SUNDAYS.and(at(TakenAs.DatePart.DAY, 13));
        LocalDate first = LocalDate.of(2025, 1, 1);
        LocalDate last = LocalDate.of(2026, 12, 31);
        List<Long> expected = new ArrayList<>();
        for (LocalDate each = first; !each.isAfter(last); each = each.plusDays(1)) {
            boolean one = each.getDayOfWeek() == DayOfWeek.SUNDAY && each.getDayOfMonth() == 13;
            assertEquals(one, both.holds(each.toEpochDay()), each.toString());
            if (one) {
                expected.add(each.toEpochDay());
            }
        }
        BigInteger from = BigInteger.valueOf(first.toEpochDay());
        BigInteger to = BigInteger.valueOf(last.toEpochDay());

        DatePartsLeft.Walked upward = both.walk(from, to, true, 100);
        assertEquals(expected, upward.days());
        assertFalse(upward.leftSome());
        assertEquals(expected.reversed(), both.walk(to, from, false, 100).days());
    }

    /** The calendar repeats in a whole number of weeks, so four hundred years show that the first
     *  day of a century that is a multiple of four hundred is never a Sunday: it is a Saturday. */
    @Test
    void aWalkOfWhatBothRepeatInShowsThereIsNone() {
        DatePartsLeft newYears = SUNDAYS.and(DatePartsLeft.yearLeaving(400, Set.of(0)))
                .and(at(TakenAs.DatePart.MONTH, 1)).and(at(TakenAs.DatePart.DAY, 1));

        assertEquals(DayOfWeek.SATURDAY, LocalDate.of(2000, 1, 1).getDayOfWeek());
        assertFalse(newYears.leaveADate());
    }

    /** By eleven the days repeat with the calendar in eleven cycles of it, and a first of January
     *  of a multiple of four hundred is met where four hundred years hold none. */
    @Test
    void aDivisorTheCalendarDoesNotRepeatInIsWalkedPastOneCycle() {
        LocalDate there = LocalDate.of(4000, 1, 1);
        DatePartsLeft one = daysLeaving(there.toEpochDay(), 11)
                .and(DatePartsLeft.yearLeaving(400, Set.of(0)))
                .and(at(TakenAs.DatePart.MONTH, 1)).and(at(TakenAs.DatePart.DAY, 1));

        DatePartsLeft.Walked walked = one.walk(
                BigInteger.valueOf(LocalDate.of(2000, 1, 1).toEpochDay()), null, true, 1);
        assertEquals(List.of(there.toEpochDay()), walked.days());
    }

    /** A step longer than the calendar's cycle is taken in one, and a class whose only day lies
     *  outside the calendar holds none. */
    @Test
    void aDivisorLongerThanTheCalendarsCycleIsSteppedOver() {
        long step = 5_000_000_000L;
        DatePartsLeft sparse = daysLeaving(3, step);
        assertEquals(List.of(3L, 3 + step), sparse.walk(BigInteger.ZERO, null, true, 2).days());

        DatePartsLeft none = DatePartsLeft.onDaysOf(new Congruences(
                BigInteger.TWO.pow(70), BigInteger.TWO.pow(80)));
        assertFalse(none.leaveADate());
        assertSame(HeldClass.NO_VALUE,
                new HeldClass.OfDays(none).within(OrderedRuns.of(NumericDomain.Bounds.OPEN),
                        PlacesApart.NONE));
    }

    /** Only days of the class are looked at, past a year these do not leave as past any other: one
     *  day in a million million is left of a calendar that has under a million million of them, and
     *  none of its years is met by the four divisors. */
    @Test
    void aYearNotLeftIsPassedToTheNextDayOfTheClass() {
        DatePartsLeft sparse = daysLeaving(0, 1_000_000_000_000L);
        for (int divisor : new int[] {101, 103, 107, 109}) {
            sparse = sparse.and(DatePartsLeft.yearLeaving(divisor, Set.of(0)));
        }
        DatePartsLeft one = sparse;
        assertTimeoutPreemptively(Duration.ofMillis(200), () -> {
            assertFalse(one.leaveADate());
            assertEquals(List.of(), one.walk(null, null, false, 1).days());
        });
    }

    /** The twenty-ninth of February of a multiple of four hundred is a date, and by a divisor both
     *  repeat in only after longer than a walk goes, a walk that met none says some may be left. */
    @Test
    void aWalkThatStoppedShortSaysSo() {
        DatePartsLeft rare = daysLeaving(1, 1_000_003)
                .and(DatePartsLeft.yearLeaving(400, Set.of(0)))
                .and(at(TakenAs.DatePart.DAY, 29)).and(at(TakenAs.DatePart.MONTH, 2));
        for (boolean upward : new boolean[] {true, false}) {
            DatePartsLeft.Walked walked = rare.walk(BigInteger.ZERO, null, upward, 1);
            assertTrue(walked.days().isEmpty());
            assertTrue(walked.leftSome());
        }
        HeldClass held = new HeldClass.OfDays(rare);
        OrderedInterval aRunWithNone = OrderedInterval.leftBy(Rel.EQ, Count.of(-10));
        assertSame(HeldClass.NO_VALUE, held.within(OrderedRuns.of(aRunWithNone), PlacesApart.NONE));
        assertSame(held, held.within(OrderedRuns.of(List.of(aRunWithNone,
                OrderedInterval.leftBy(Rel.GE, Count.of(0)))), PlacesApart.NONE),
                "and a run holding none beside it is no proof of the one the walk stopped in");
    }

    /** Held by the year's remainders alone, a walk that stopped short asks what is left once they
     *  are set aside, which is every date. */
    @Test
    void aWalkHeldByOneRuleAloneAsksOfEveryDateOnceItIsSetAside() {
        DatePartsLeft rare = DatePartsLeft.yearLeaving(101, Set.of(0))
                .and(DatePartsLeft.yearLeaving(103, Set.of(0)))
                .and(DatePartsLeft.yearLeaving(107, Set.of(0)));
        DatePartsLeft.Walked walked =
                rare.walk(BigInteger.valueOf(A_SUNDAY.toEpochDay()), null, true, 1);
        assertTrue(walked.days().isEmpty());
        assertTrue(walked.leftSome());
        assertEquals(rare, DatePartsLeft.EVERY_DATE.and(rare));
    }

    /** The thirty-first of February is no date, though the day and the year are each held to a
     *  divisor beside it that takes longer to repeat than a walk goes. */
    @Test
    void partsThatLeaveNoDateLeaveNoneHeldToADivisorToo() {
        assertFalse(at(TakenAs.DatePart.DAY, 31).and(at(TakenAs.DatePart.MONTH, 2))
                .and(daysLeaving(1, 365)).and(DatePartsLeft.yearLeaving(101, Set.of(3)))
                .leaveADate());
    }

    /** Two classes of days meet in one, or in none; a Sunday is no Monday. */
    @Test
    void twoClassesOfDaysAreMet() {
        DatePartsLeft mondays = daysLeaving(A_SUNDAY.plusDays(1).toEpochDay(), 7);
        assertNull(SUNDAYS.and(mondays));
        assertSame(HeldClass.NO_VALUE,
                new HeldClass.OfDays(SUNDAYS).and(new HeldClass.OfDays(mondays)));

        HeldClass everyOther = new HeldClass.OfDays(SUNDAYS)
                .and(new HeldClass.OfDays(daysLeaving(A_SUNDAY.toEpochDay(), 2)));
        assertInstanceOf(HeldClass.OfDays.class, everyOther);
        assertTrue(everyOther.holds(BigInteger.valueOf(A_SUNDAY.toEpochDay())));
        assertFalse(everyOther.holds(BigInteger.valueOf(A_SUNDAY.plusWeeks(1).toEpochDay())));
        assertTrue(everyOther.holds(BigInteger.valueOf(A_SUNDAY.plusWeeks(2).toEpochDay())));
    }
}
