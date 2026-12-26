package souther.compiler.partition;

import souther.compiler.check.DatePartsLeft;
import souther.compiler.numeric.DateTranslation;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Rel;
import souther.compiler.semantics.TakenAs;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Dates at which statements of their parts all hold, found and then checked against the
 * calendar: the year, the month and the day of one date are three numbers a region holds apart,
 * and a statement weighing two of them may hold of numbers no date gives — the thirtieth of
 * February — or of some that one date does, February 2000.
 *
 * <p>Where none is found, that none hold is said only where nothing that could hold the statements
 * was passed by ({@link YearsAWayAllows.Looked}): no day whose sums are past what a whole number
 * holds, no year the search does not look at, and no dates made that the statements as written do
 * not hold. The search looks at a few of the years the statements leave and turns away what is
 * past what it looks through at all, and where it does either nothing is said
 * ({@link Otherwise#NOT_SHOWN}).
 *
 * <p>A date's parts are written as its year and, for each part, what that part comes to beside
 * the year. The second comes round with the calendar's cycle of four hundred years, so it is read
 * once over a cycle for each kind of year, and each statement is then a statement of the years of
 * the dates alone, which {@link YearsAWayAllows#holding} chooses. Years are taken only where the
 * dates are made of them and checked part by part against every statement as written: a year the
 * date may be only some days of need not have a day giving what the cycle has in that year.
 */
final class DatesThatHoldEveryStatement {

    /** How many choices of what the parts come to beside the years are looked through, over all
     *  the dates together. */
    static final int MOST_CHOICES = 4_096;

    /** A part of the date numbered {@code date}, taken after it is moved. */
    record Part(int date, TakenAs.DatePart which, DateTranslation moved) {}

    /** The weighed {@code parts} and {@code constant}, held against nought as {@code relation}. */
    record Statement(Map<Part, Long> parts, long constant, Rel relation) {}

    /** What {@link #some} answers of the statements. */
    sealed interface Answer {}

    /** Dates, one for each date asked of, at which every statement holds. */
    record Found(List<LocalDate> dates) implements Answer {

        Found {
            dates = List.copyOf(dates);
        }
    }

    /** No dates found. */
    enum Otherwise implements Answer {
        /** No dates hold every statement: every one that could was looked at. */
        NONE_HOLD,
        /** Whether any do is not shown. */
        NOT_SHOWN
    }

    private DatesThatHoldEveryStatement() {
    }

    /**
     * Dates, one for each of {@code days}, at which every statement holds, every part of them is
     * taken of a day its move is defined at, and each is of its class; or that no dates do; or
     * neither shown.
     *
     * <p>The class is asked of each day as it is made, and not of the dates found: the first date
     * the statements leave need not be of the class where another of them is. What the class
     * leaves each part is also a statement of that part, so a choice of what the parts come to
     * that no day of the class gives is turned away before any day is made of it.
     *
     * @param days    the dates each date may be, as the days a move by nothing is defined at
     * @param classes the class each date is of ({@link DatePartsLeft#EVERY_DATE} where it is of
     *                none), in the order of {@code days}
     */
    static Answer some(List<Statement> given, List<DateTranslation> days,
                       List<DatePartsLeft> classes) {
        int dates = days.size();
        // The years are chosen together by YearsAWayAllows, which chooses them for so many dates.
        if (dates == 0 || dates > YearsAWayAllows.MOST_DATES || classes.size() != dates) {
            return Otherwise.NOT_SHOWN;
        }
        List<Statement> statements = new ArrayList<>(given);
        for (int date = 0; date < dates; date++) {
            statements.addAll(statementsOf(classes.get(date), date));
        }
        List<List<Part>> partsOf = new ArrayList<>();
        List<DateTranslation> wherever = new ArrayList<>();
        for (int date = 0; date < dates; date++) {
            partsOf.add(new ArrayList<>());
            wherever.add(days.get(date));
        }
        for (Statement statement : statements) {
            for (Part part : statement.parts().keySet()) {
                if (part.date() < 0 || part.date() >= dates) {
                    return Otherwise.NOT_SHOWN;
                }
                if (!partsOf.get(part.date()).contains(part)) {
                    partsOf.get(part.date()).add(part);
                }
                DateTranslation every = wherever.get(part.date());
                wherever.set(part.date(), every == null ? null
                        : every.definedOnlyWhere(part.moved()));
            }
        }
        YearsAWayAllows.Looked looked = new YearsAWayAllows.Looked();
        List<int[]> allowed = new ArrayList<>();
        List<Map<List<Long>, Kind>> kinds = new ArrayList<>();
        long choices = 1;
        for (int date = 0; date < dates; date++) {
            DateTranslation every = wherever.get(date);
            if (every == null) {
                return Otherwise.NOT_SHOWN;
            }
            // Every year a day of it is in, those it holds only some days of among them: a day
            // is taken only where every move is defined at it, as aDayOf asks.
            allowed.add(new int[] {LocalDate.ofEpochDay(every.first()).getYear(),
                    LocalDate.ofEpochDay(every.last()).getYear()});
            Map<List<Long>, Kind> ofIt = kindsOf(statements, partsOf.get(date), looked);
            kinds.add(ofIt);
            choices *= ofIt.size();
            if (choices > MOST_CHOICES) {
                return Otherwise.NOT_SHOWN;
            }
        }
        LocalDate[] found = choose(statements, partsOf, kinds, allowed, wherever, classes,
                looked, new ArrayList<>());
        if (found != null) {
            return new Found(List.of(found));
        }
        return looked.everything() ? Otherwise.NONE_HOLD : Otherwise.NOT_SHOWN;
    }

    /**
     * What {@code left} leaves each part of the date numbered {@code date}, as statements of the
     * part: at or above its least number and at or below its greatest. A number between them the part
     * is not left, an end no statement holds and a part left no number at all are left to the class,
     * which every day made is asked of.
     */
    private static List<Statement> statementsOf(DatePartsLeft left, int date) {
        List<Statement> out = new ArrayList<>();
        left.byPart().forEach((part, numbers) -> {
            if (numbers.isNone()) {
                return;
            }
            Map<Part, Long> weighed = Map.of(new Part(date, part, DateTranslation.none()), 1L);
            if (wholeOrNull(numbers.runs().getFirst().from()) instanceof Long least) {
                out.add(new Statement(weighed, -least, Rel.GE));
            }
            if (wholeOrNull(numbers.runs().getLast().to()) instanceof Long most) {
                out.add(new Statement(weighed, -most, Rel.LE));
            }
        });
        return out;
    }

    /** {@code whole} as a whole number whose negation a statement's constant holds, or null. */
    private static Long wholeOrNull(BigInteger whole) {
        return (whole == null || whole.bitLength() >= Long.SIZE - 1) ? null
                : whole.longValueExact();
    }

    /**
     * What the parts of a date come to beside its year, at the days of some years of a cycle:
     * {@code beside} is what the statements' parts of the date come to, the year left out, and
     * {@code years} the years of a cycle a day giving the parts that is.
     */
    private record Kind(BitSet years, Set<List<Integer>> beside) {}

    /**
     * The kinds of a date's days, by what the date's parts come to in each statement beside the
     * weighed year. Days at which a sum is past what a whole number holds are of no kind: no date
     * found there holds every statement as {@link #everyStatementHoldsAt} asks it, and the other
     * days are kinds all the same. Such a day is passed by, and {@code looked} is told.
     */
    private static Map<List<Long>, Kind> kindsOf(List<Statement> statements, List<Part> parts,
                                                 YearsAWayAllows.Looked looked) {
        List<PartsOfADateOverACycle.Moved> asked = parts.stream().map(part ->
                new PartsOfADateOverACycle.Moved(part.which(), part.moved().offsetDays()))
                .toList();
        Map<List<Long>, Kind> out = new LinkedHashMap<>();
        for (PartsOfADateOverACycle.Given each : PartsOfADateOverACycle.of(asked)) {
            List<Long> sums = sumsOf(statements, parts, each.values());
            if (sums == null) {
                looked.missed();
            } else {
                Kind kind = out.computeIfAbsent(sums, _ -> new Kind(
                        new BitSet(PartsOfADateOverACycle.YEARS_OF_A_CYCLE),
                        new LinkedHashSet<>()));
                kind.years().or(each.years());
                kind.beside().add(each.values());
            }
        }
        return out;
    }

    /** What {@code parts} coming to {@code values} come to in each statement, or null where a
     *  sum is past what a whole number holds. */
    private static List<Long> sumsOf(List<Statement> statements, List<Part> parts,
                                     List<Integer> values) {
        List<Long> out = new ArrayList<>(statements.size());
        for (Statement statement : statements) {
            BigInteger sum = BigInteger.ZERO;
            for (int at = 0; at < parts.size(); at++) {
                Long weight = statement.parts().get(parts.get(at));
                if (weight != null) {
                    sum = sum.add(BigInteger.valueOf(weight)
                            .multiply(BigInteger.valueOf(values.get(at))));
                }
            }
            if (sum.bitLength() >= Long.SIZE) {
                return null;
            }
            out.add(sum.longValue());
        }
        return List.copyOf(out);
    }

    /**
     * Dates for the kinds still to be chosen after {@code chosen}, taken in turn: at each choice
     * of a kind for every date, the years are chosen and the dates are made in them and checked —
     * or null. What is passed by on the way is told to {@code looked}.
     */
    private static LocalDate[] choose(List<Statement> statements, List<List<Part>> partsOf,
                                      List<Map<List<Long>, Kind>> kinds, List<int[]> allowed,
                                      List<DateTranslation> wherever,
                                      List<DatePartsLeft> classes,
                                      YearsAWayAllows.Looked looked,
                                      List<Map.Entry<List<Long>, Kind>> chosen) {
        if (chosen.size() < kinds.size()) {
            for (Map.Entry<List<Long>, Kind> kind : kinds.get(chosen.size()).entrySet()) {
                chosen.add(kind);
                LocalDate[] found = choose(statements, partsOf, kinds, allowed, wherever, classes,
                        looked, chosen);
                chosen.removeLast();
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
        List<YearsAWayAllows.Statement> ofTheYears = new ArrayList<>();
        for (int at = 0; at < statements.size(); at++) {
            Statement statement = statements.get(at);
            long constant = statement.constant();
            List<YearsAWayAllows.Year> years = new ArrayList<>();
            for (int date = 0; date < chosen.size(); date++) {
                try {
                    constant = Math.addExact(constant, chosen.get(date).getKey().get(at));
                } catch (ArithmeticException _) {
                    looked.missed();
                    return null;
                }
                long weight = 0;
                for (Map.Entry<Part, Long> part : statement.parts().entrySet()) {
                    if (part.getKey().date() == date
                            && part.getKey().which() == TakenAs.DatePart.YEAR) {
                        try {
                            weight = Math.addExact(weight, part.getValue());
                        } catch (ArithmeticException _) {
                            looked.missed();
                            return null;
                        }
                    }
                }
                if (weight != 0) {
                    years.add(new YearsAWayAllows.Year(date, ExactRatio.of(weight),
                            DateTranslation.none()));
                }
            }
            ofTheYears.add(new YearsAWayAllows.Statement(years, ExactRatio.of(constant),
                    statement.relation()));
        }
        List<BitSet> ofTheCycle = chosen.stream().map(kind -> kind.getValue().years()).toList();
        // A year the date may be only some days of may have none giving the kind, so the years
        // are taken only where the dates are made in them and hold every statement as written.
        // A year with no day of the kind holds no date of it. Dates made that the statements as
        // written do not hold are of the kind, whose sums hold them, so another day of it may:
        // that day is passed by. A year with no day of the kind in the date's class holds no
        // date of it either, which is every day of the year asked.
        List<Map<Long, Optional<LocalDate>>> dayIn = new ArrayList<>();
        chosen.forEach(_ -> dayIn.add(new HashMap<>()));
        return YearsAWayAllows.holding(ofTheYears, ofTheCycle, allowed, years -> {
            LocalDate[] dates = new LocalDate[years.length];
            for (int date = 0; date < dates.length; date++) {
                int of = date;
                dates[date] = dayIn.get(date).computeIfAbsent(years[date], year ->
                        Optional.ofNullable(aDayOf(partsOf.get(of), chosen.get(of).getValue(),
                                year, wherever.get(of), classes.get(of)))).orElse(null);
                if (dates[date] == null) {
                    return null;
                }
            }
            if (everyStatementHoldsAt(statements, dates)) {
                return dates;
            }
            looked.missed();
            return null;
        }, looked);
    }

    /** A day of {@code year} of {@code left} every move is defined at whose parts come to one of
     *  {@code kind}'s beside the year, or null where there is none. */
    private static LocalDate aDayOf(List<Part> parts, Kind kind, long year,
                                   DateTranslation wherever, DatePartsLeft left) {
        if (!left.leaves(TakenAs.DatePart.YEAR, (int) year)) {
            return null;
        }
        LocalDate first = LocalDate.of((int) year, 1, 1);
        for (int at = 0; at < first.lengthOfYear(); at++) {
            long day = first.toEpochDay() + at;
            if (!wherever.definedAt(day) || !left.holds(day)) {
                continue;
            }
            List<Integer> beside = new ArrayList<>(parts.size());
            for (Part part : parts) {
                LocalDate moved = LocalDate.ofEpochDay(day + part.moved().offsetDays());
                beside.add(part.which() == TakenAs.DatePart.YEAR
                        ? moved.getYear() - (int) year : part.which().of(moved));
            }
            if (kind.beside().contains(beside)) {
                return LocalDate.ofEpochDay(day);
            }
        }
        return null;
    }

    /**
     * Whether every statement holds at {@code dates}, each part taken of its date moved at a day
     * the move is defined at, and every term of it and its constant, their sizes added, inside
     * what a whole number holds: then no order the program adds them in passes it.
     */
    static boolean everyStatementHoldsAt(List<Statement> statements, LocalDate[] dates) {
        BigInteger greatest = BigInteger.valueOf(Long.MAX_VALUE);
        for (Statement statement : statements) {
            BigInteger sum = BigInteger.valueOf(statement.constant());
            BigInteger size = sum.abs();
            for (Map.Entry<Part, Long> each : statement.parts().entrySet()) {
                Part part = each.getKey();
                long origin = dates[part.date()].toEpochDay();
                if (!part.moved().definedAt(origin)) {
                    return false;
                }
                LocalDate moved = LocalDate.ofEpochDay(origin + part.moved().offsetDays());
                BigInteger term = BigInteger.valueOf(each.getValue())
                        .multiply(BigInteger.valueOf(part.which().of(moved)));
                sum = sum.add(term);
                size = size.add(term.abs());
            }
            if (size.compareTo(greatest) > 0 || !statement.relation().holds(sum.signum())) {
                return false;
            }
        }
        return true;
    }
}
