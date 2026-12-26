package souther.compiler.check;

import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.DateTranslation;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.semantics.TakenAs;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Where the rules of a value leave each part of the date standing at one of its positions, and which
 * of the days counted they leave it.
 *
 * <p>What a range on the date cannot say. {@code Date.day(value) == 1} leaves the first of every
 * month, and the dates between two of them are dates of the order that no value of the position is.
 * Read as the ends of the date alone, the rule says nothing, and a search choosing a date would
 * offer the fifteenth.
 *
 * <p>Of the date as it stands. A part of the date a day later is a part of another date, and what it
 * leaves this one is a walk over the days, not a part of this one.
 *
 * <p>Walked over the days and not solved over the parts, because the parts constrain each other: how
 * far the days of a month run turns on the month, and February's on the year. Every day walked is a
 * day the calendar has, so no date is offered that the calendar does not have, and none it has is
 * missed for want of a part nobody spoke of.
 *
 * @param byPart the range each part the rules spoke of is left in. A part they said nothing of is
 *               absent, and runs as far as the calendar has it
 * @param yearsLeave what the year leaves by each divisor the rules spoke of: the remainders it may
 *                   leave. A divisor they said nothing of is absent
 * @param days the days the date may be by what its count of days leaves by a divisor, whatever its
 *             parts: a day of the week is one of these by seven. The class by one, which is every
 *             day, where the rules said nothing of it
 */
public record DatePartsLeft(Map<TakenAs.DatePart, NumericDomain.Bounds> byPart,
                            Map<Integer, Set<Integer>> yearsLeave, Congruences days) {

    /** Every day there is. */
    private static final Congruences EVERY_DAY =
            new Congruences(BigInteger.ZERO, BigInteger.ONE);

    /** The days of one cycle of the Gregorian calendar, which repeats every four hundred years: a
     *  walk of the parts of a date that went this far has met every combination of them there is.
     *  The remainders a year leaves repeat in no cycle of this length unless their divisors divide
     *  four hundred ({@link #cyclesBeforeTheClassRepeats}). */
    public static final long DAYS_OF_A_CYCLE = 146_097;

    /** The years of one cycle of the calendar. */
    private static final int YEARS_OF_A_CYCLE = 400;

    /** How many cycles of the calendar a walk goes without meeting a day before it says it stopped
     *  short, where the cycle of the class it walks is more than that: ten thousand years, in each
     *  of which a walk takes at most a step for the year and one for each month. */
    static final int MOST_CYCLES_WALKED = 25;

    /** The first and last days the calendar has. */
    public static final long FIRST_DAY = LocalDate.MIN.toEpochDay();
    public static final long LAST_DAY = LocalDate.MAX.toEpochDay();

    public DatePartsLeft {
        if (byPart.isEmpty() && yearsLeave.isEmpty() && days.equals(EVERY_DAY)) {
            throw new IllegalArgumentException("a date nothing was said of the parts or the day of"
                    + " leaves every date, which is no class of them");
        }
        byPart = Collections.unmodifiableMap(new EnumMap<>(
                byPart.isEmpty() ? new EnumMap<>(TakenAs.DatePart.class) : byPart));
        Map<Integer, Set<Integer>> copied = new TreeMap<>();
        yearsLeave.forEach((divisor, remainders) -> {
            if (divisor <= 0) {
                throw new IllegalArgumentException("a year leaves a remainder by a divisor above"
                        + " nought: " + divisor);
            }
            copied.put(divisor, Set.copyOf(remainders));
        });
        yearsLeave = Collections.unmodifiableMap(copied);
    }

    /** What the rules leave of the parts of a date, where they said nothing of the year's
     *  remainders or of the day's. */
    public DatePartsLeft(Map<TakenAs.DatePart, NumericDomain.Bounds> byPart) {
        this(byPart, Map.of(), EVERY_DAY);
    }

    /** The date whose year leaves one of {@code remainders} by {@code divisor}. */
    public static DatePartsLeft yearLeaving(int divisor, Set<Integer> remainders) {
        return new DatePartsLeft(Map.of(), Map.of(divisor, remainders), EVERY_DAY);
    }

    /** The date whose count of days is of {@code days}, which is not every day. */
    public static DatePartsLeft onDaysOf(Congruences days) {
        return new DatePartsLeft(Map.of(), Map.of(), days);
    }

    /**
     * The days met walking from one day towards another, and whether the walk stopped with days
     * still unwalked that may hold more.
     */
    public record Walked(List<Long> days, boolean leftSome) {

        public Walked {
            days = List.copyOf(days);
        }
    }

    /** The dates both of these leave: each part, and the day, met with what the other leaves it —
     *  or null where no day is of both of the days' classes. */
    public DatePartsLeft and(DatePartsLeft other) {
        Congruences shared = days.meet(other.days);
        if (shared == null) {
            return null;
        }
        Map<TakenAs.DatePart, NumericDomain.Bounds> both = new EnumMap<>(TakenAs.DatePart.class);
        both.putAll(byPart);
        other.byPart.forEach((part, bounds) -> both.merge(part, bounds, NumericDomain.Bounds::meet));
        Map<Integer, Set<Integer>> remainders = new TreeMap<>(yearsLeave);
        other.yearsLeave.forEach((divisor, left) -> remainders.merge(divisor, left, (one, two) -> {
            Set<Integer> ofBoth = new TreeSet<>(one);
            ofBoth.retainAll(two);
            return ofBoth;
        }));
        return new DatePartsLeft(both, remainders, shared);
    }

    /** Whether {@code part} is left at {@code value}. */
    public boolean leaves(TakenAs.DatePart part, int value) {
        NumericDomain.Bounds left = byPart.get(part);
        if (left != null && !left.admits(ExactRatio.of(value))) {
            return false;
        }
        if (part != TakenAs.DatePart.YEAR) {
            return true;
        }
        for (Map.Entry<Integer, Set<Integer>> each : yearsLeave.entrySet()) {
            if (!each.getValue().contains(Math.floorMod(value, each.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /** What the rules leave of a date they say nothing of: every date the calendar has. */
    public static final DatePartsLeft EVERY_DATE =
            new DatePartsLeft(Map.of(TakenAs.DatePart.YEAR, NumericDomain.Bounds.OPEN));

    /** How many of the days these leave are met before a search for a date with a part, once
     *  moved, gives up: more than a leap cycle of years, and a date a day leaves that the move
     *  brings to the part is met long before in every class the rules write today. */
    private static final int MOST_DAYS_MET = 4_096;

    /**
     * Whether a date these leave, moved as {@code moved} moves it, has {@code part} at
     * {@code value}, shown by a day met: one of these the move is defined at and brings to the
     * part. The search is over the days the move is defined at, and for a year over the days whose
     * moved date is in it, so it starts where such a day can be and not at the calendar's first.
     * A search that gave up shows none and says nothing of whether there are some, so false here
     * is that this shows no such date and never that there is none.
     */
    public boolean someDateHas(TakenAs.DatePart part, int value, DateTranslation moved) {
        return aDateWith(part, value, moved) != null;
    }

    /** The date {@link #someDateHas} met, before it is moved, or null where it met none. */
    public LocalDate aDateWith(TakenAs.DatePart part, int value, DateTranslation moved) {
        return aDateWithin(part, value, value, moved);
    }

    /**
     * A date these leave, before it is moved, whose {@code part} once moved is from
     * {@code least} to {@code most}, both counted — or null where the search met none, which
     * says nothing of whether there is one ({@link #someDateHas}).
     */
    public LocalDate aDateWithin(TakenAs.DatePart part, int least, int most,
                                 DateTranslation moved) {
        long from = moved.first();
        long to = moved.last();
        if (part == TakenAs.DatePart.YEAR) {
            int first = Math.max(least, LocalDate.MIN.getYear());
            int last = Math.min(most, LocalDate.MAX.getYear());
            if (first > last) {
                return null;
            }
            from = Math.max(from, LocalDate.of(first, 1, 1).toEpochDay() - moved.offsetDays());
            to = Math.min(to, LocalDate.of(last, 12, 31).toEpochDay() - moved.offsetDays());
        }
        for (long day : walk(BigInteger.valueOf(from), BigInteger.valueOf(to), true,
                MOST_DAYS_MET).days()) {
            int value = part.of(LocalDate.ofEpochDay(day + moved.offsetDays()));
            if (value >= least && value <= most) {
                return LocalDate.ofEpochDay(day);
            }
        }
        return null;
    }

    /** Whether the date {@code day} counts to is one these leave. */
    public boolean holds(long day) {
        if (day < FIRST_DAY || day > LAST_DAY || !days.holds(BigInteger.valueOf(day))) {
            return false;
        }
        LocalDate date = LocalDate.ofEpochDay(day);
        return leaves(TakenAs.DatePart.YEAR, TakenAs.DatePart.YEAR.of(date))
                && leaves(TakenAs.DatePart.MONTH, TakenAs.DatePart.MONTH.of(date))
                && leaves(TakenAs.DatePart.DAY, TakenAs.DatePart.DAY.of(date));
    }

    /**
     * How many cycles of the calendar the dates these leave repeat in: the years the calendar
     * repeats in and each divisor the year is held to divide a whole number of them, the divisor
     * the day is held to divides their days, and the days these leave at one day they leave at the
     * day that many cycles on.
     */
    BigInteger cyclesBeforeTheClassRepeats() {
        BigInteger years = BigInteger.valueOf(YEARS_OF_A_CYCLE);
        for (int divisor : yearsLeave.keySet()) {
            BigInteger by = BigInteger.valueOf(divisor);
            years = years.multiply(by).divide(years.gcd(by));
        }
        BigInteger cycles = years.divide(BigInteger.valueOf(YEARS_OF_A_CYCLE));
        BigInteger ofDays = cycles.multiply(BigInteger.valueOf(DAYS_OF_A_CYCLE));
        return cycles.multiply(days.modulus().divide(days.modulus().gcd(ofDays)));
    }

    /**
     * The most days a walk goes on without meeting one before it says it stopped short:
     * {@link #MOST_CYCLES_WALKED} cycles of the calendar, or as many steps of the days' class where
     * a step of that is longer than a cycle.
     */
    private BigInteger mostDaysUnmet() {
        return BigInteger.valueOf(DAYS_OF_A_CYCLE).max(days.modulus())
                .multiply(BigInteger.valueOf(MOST_CYCLES_WALKED));
    }

    /** The first day after {@code day} in the days' class, or the last one before it, and one past
     *  {@code end} where that is further. */
    private long nextOfTheClass(long day, boolean upward, long end) {
        BigInteger past = BigInteger.valueOf(upward ? end + 1 : end - 1);
        return (upward ? days.leastAtOrAbove(BigInteger.valueOf(day + 1)).min(past)
                : days.greatestAtOrBelow(BigInteger.valueOf(day - 1)).max(past)).longValueExact();
    }

    /** Whether some date the calendar has may be one these leave: not where a walk over them
     *  met none and went as far as there is. */
    public boolean leaveADate() {
        if (yearsLeave.values().stream().anyMatch(Set::isEmpty)) {
            return false;
        }
        Walked first = walk(null, null, true, 1);
        return !first.days().isEmpty() || first.leftSome();
    }

    /**
     * The days these hold met walking from {@code from} towards {@code to}, at most {@code most} of
     * them: from one day of the days' class to the next, and a month or a year at a time past one
     * these do not leave.
     *
     * <p>Over the days the run, the calendar and the years these leave have in common, and nothing
     * where they have none. A run reaching past the calendar holds no day there, and cut to the
     * calendar end by end it would name the calendar's last day for a run that lies wholly after it.
     * The years first, since a year is the one part that does not come round again. Past that, a walk
     * that went a whole cycle of the class beyond the last day it met has met every combination of
     * the parts there is ({@link #cyclesBeforeTheClassRepeats}), so it ends there and says it left
     * none. A class whose cycle is longer than a walk goes ({@link #mostDaysUnmet}) is walked no
     * further than that, and says it left some unless fewer of the rules leave none there
     * ({@link #someMayBeLeft}), for the days past it are not met.
     *
     * @param from the day the walk starts at, or null for the calendar's end on that side
     * @param to   the day it goes no further than, or null for the calendar's end on that side
     */
    public Walked walk(BigInteger from, BigInteger to, boolean upward, int most) {
        BigInteger low = upward ? from : to;
        BigInteger high = upward ? to : from;
        BigInteger firstHeld = BigInteger.valueOf(FIRST_DAY);
        BigInteger lastHeld = BigInteger.valueOf(LAST_DAY);
        NumericDomain.Bounds years = byPart.get(TakenAs.DatePart.YEAR);
        if (years != null && years.min() != null && wholeYear(years, true) instanceof Long first) {
            firstHeld = BigInteger.valueOf(LocalDate.of(first.intValue(), 1, 1).toEpochDay());
        }
        if (years != null && years.max() != null && wholeYear(years, false) instanceof Long last) {
            lastHeld = BigInteger.valueOf(LocalDate.of(last.intValue(), 12, 31).toEpochDay());
        }
        BigInteger lowest = low == null ? firstHeld : low.max(firstHeld);
        BigInteger highest = high == null ? lastHeld : high.min(lastHeld);
        List<Long> out = new ArrayList<>();
        if (lowest.compareTo(highest) > 0) {
            return new Walked(out, false);
        }
        BigInteger cycle = cyclesBeforeTheClassRepeats()
                .multiply(BigInteger.valueOf(DAYS_OF_A_CYCLE));
        BigInteger furthest = mostDaysUnmet();
        boolean wholeClass = cycle.compareTo(furthest) <= 0;
        // A walk is over the calendar, whose days a whole number of this type counts, so a figure
        // past that is never reached.
        long unmetToTheEnd = (wholeClass ? cycle : furthest)
                .min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
        long end = (upward ? highest : lowest).longValueExact();
        long unmet = 0;
        long day = (upward ? lowest : highest).longValueExact();
        while (upward ? day <= end : day >= end) {
            if (out.size() >= most) {
                return new Walked(out, true);
            }
            LocalDate date = LocalDate.ofEpochDay(day);
            int year = TakenAs.DatePart.YEAR.of(date);
            long next;
            if (!leaves(TakenAs.DatePart.YEAR, year)) {
                // Nothing of this year is held, so the walk goes to the first day of the next one,
                // or the last day of the one before. The last year the calendar has has no next.
                next = !upward ? LocalDate.of(year, 1, 1).toEpochDay() - 1
                        : year == LocalDate.MAX.getYear() ? LAST_DAY + 1
                        : LocalDate.of(year + 1, 1, 1).toEpochDay();
            } else if (!leaves(TakenAs.DatePart.MONTH, TakenAs.DatePart.MONTH.of(date))) {
                // Nothing of this month is held, so the walk goes to the first day of the next one,
                // or the last day of the one before. The last month the calendar has has no next.
                next = !upward ? date.withDayOfMonth(1).toEpochDay() - 1
                        : TakenAs.DatePart.YEAR.of(date) == LocalDate.MAX.getYear()
                                && TakenAs.DatePart.MONTH.of(date) == 12 ? LAST_DAY + 1
                        : date.withDayOfMonth(1).plusMonths(1).toEpochDay();
            } else {
                if (days.holds(BigInteger.valueOf(day))
                        && leaves(TakenAs.DatePart.DAY, TakenAs.DatePart.DAY.of(date))) {
                    out.add(day);
                    unmet = 0;
                }
                next = nextOfTheClass(day, upward, end);
            }
            unmet += Math.abs(next - day);
            if (unmet > unmetToTheEnd) {
                return new Walked(out, !wholeClass
                        && someMayBeLeft(BigInteger.valueOf(next), BigInteger.valueOf(end), upward));
            }
            day = next;
        }
        return new Walked(out, false);
    }

    /**
     * Whether the days from {@code from} to {@code to}, which a walk stopped short of, may hold one
     * of these: not where the days left by fewer of the rules hold none there. What the parts are
     * left comes round sooner than what the day or the year is held to divide does, so a walk that
     * is too short for all of them together may be long enough to show the parts leave nothing.
     */
    private boolean someMayBeLeft(BigInteger from, BigInteger to, boolean upward) {
        DatePartsLeft wider;
        if (!days.equals(EVERY_DAY)) {
            wider = new DatePartsLeft(byPart, yearsLeave, EVERY_DAY);
        } else if (!yearsLeave.isEmpty()) {
            wider = new DatePartsLeft(byPart, Map.of(), EVERY_DAY);
        } else {
            return true;
        }
        Walked walked = wider.walk(from, to, upward, 1);
        return !walked.days().isEmpty() || walked.leftSome();
    }

    /** The nearest year an end of {@code years} admits, inside the calendar, or null where the end
     *  names no number this reads. */
    private static Long wholeYear(NumericDomain.Bounds years, boolean lower) {
        BigInteger whole = (lower ? years.min() : years.max()).wholeAdmitted(lower);
        if (whole == null) {
            return null;
        }
        return whole.max(BigInteger.valueOf(LocalDate.MIN.getYear()))
                .min(BigInteger.valueOf(LocalDate.MAX.getYear())).longValueExact();
    }
}
