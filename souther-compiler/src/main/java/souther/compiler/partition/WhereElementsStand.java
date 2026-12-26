package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.check.HeldClass;
import souther.compiler.inputs.DecimalPoints;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.partition.ContainersAddingUp.Ends;
import souther.compiler.partition.ContainersAddingUp.Split;
import souther.compiler.partition.ContainersAddingUp.Spread;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * The values the elements a total is spread over may each hold: the runs the declarations leave
 * them, and the class they are held to in every one.
 *
 * <p>A total is shared out by moving elements along one run of an order with a step
 * ({@link ContainersAddingUp#splitting}), and this puts the elements' values into that shape. The
 * members of a class of remainders are counted — the number {@code residue + modulus * y} is its
 * {@code y}th — so that each count of them is a value and a total of the values is a total of the
 * counts. And where the values are runs apart, each element is given a run before it is given a
 * value, since moving one along the ends around them all leaves it in a gap between.
 *
 * <p>The elements of one container are given at most two of the runs. Which is some of the ways
 * they can stand and not every one, as the shapes a total is spread in are.
 */
final class WhereElementsStand {

    /** The runs, lowest first and at least one: of the values, or of the counts of the members. */
    private final List<Ends> runs;
    /** The ends around every run. */
    private final Ends around;
    /** The class the values are the members of, or null where they are every value of the runs. */
    private final Congruences members;
    private final Carrier elements;

    private WhereElementsStand(List<Ends> runs, Congruences members, Carrier elements) {
        this.runs = List.copyOf(runs);
        Ends first = runs.getFirst();
        Ends last = runs.getLast();
        this.around = runs.size() == 1 ? first : new Ends(first.from(), first.downTo(), last.upTo(),
                new NumericDomain.Bounds(first.runs().min(), last.runs().max()));
        this.members = members;
        this.elements = elements;
    }

    /**
     * Where {@code element} stands inside {@code between}, by what {@code within} leaves it, or
     * null where no value was found for one to hold.
     *
     * @param between where the element's value runs, or null where nothing stops it
     */
    static WhereElementsStand of(NumericTerm.ValueOf element, NumericDomain.Bounds between,
                                 SearchRegion within, Carrier elements) {
        HeldClass held = within.classAt(element);
        if (held instanceof HeldClass.NoValue) {
            return null;
        }
        Congruences members = (held.countsOn(elements)
                && held instanceof HeldClass.OfResidues(Congruences residues)) ? residues : null;
        List<Ends> runs = new ArrayList<>();
        for (NumericDomain.Bounds run : LevelRealizer.runsOf(
                between == null ? NumericDomain.Bounds.OPEN : between, element, within)) {
            Ends ends = Ends.of(members == null ? run : countedAlong(members, held.hull(run)),
                    elements);
            if (ends != null) {
                runs.add(ends);
            }
        }
        return runs.isEmpty() ? null : new WhereElementsStand(runs, members, elements);
    }

    /** The counts of the members between the ends of {@code run}, each end a member. */
    private static NumericDomain.Bounds countedAlong(Congruences members,
                                                     NumericDomain.Bounds run) {
        return new NumericDomain.Bounds(countOf(members, run.min()), countOf(members, run.max()));
    }

    private static Endpoint countOf(Congruences members, Endpoint end) {
        if (end == null) {
            return null;
        }
        BigInteger member = Count.number(end.at()).exactly().wholeOrNull();
        return new Endpoint(Count.of(new BigDecimal(
                member.subtract(members.residue()).divide(members.modulus()))), end.inclusive());
    }

    /** A value an element that carries no share of the total holds. */
    BigDecimal one() {
        return valueAt(around.from().at());
    }

    /**
     * Whether {@code many} elements can come to {@code total} at all, by the ends around the runs
     * and by what that many members of the class add up to ({@link Ends#reaches}).
     */
    boolean reaches(BigDecimal total, int many) {
        BigDecimal counted = countedTotal(total, many);
        return counted != null && around.reaches(counted, many);
    }

    /**
     * The values {@code many} elements hold for the container to come to {@code total}, by one
     * {@link Spread}, no two of them alike where {@code apart}.
     */
    Split splitting(BigDecimal total, int many, Spread how, boolean apart) {
        BigDecimal counted = countedTotal(total, many);
        if (counted == null) {
            return new Split.None();
        }
        Split split = runs.size() == 1 || many == 0
                ? ContainersAddingUp.splitting(counted, many, around, how, elements, apart)
                : overTwoRuns(counted, many, how, apart);
        return (members != null && split instanceof Split.Some(List<BigDecimal> counts))
                ? new Split.Some(counts.stream().map(this::valueAt).toList()) : split;
    }

    /**
     * {@code total} as a total of what the runs are of, or null where no {@code many} members of
     * the class add up to it.
     */
    private BigDecimal countedTotal(BigDecimal total, int many) {
        if (members == null) {
            return total;
        }
        if (!(ExactRatio.of(total).wholeOrNull() instanceof BigInteger whole)) {
            return null;
        }
        BigInteger[] counted = whole.subtract(members.residue().multiply(BigInteger.valueOf(many)))
                .divideAndRemainder(members.modulus());
        return counted[1].signum() == 0 ? new BigDecimal(counted[0]) : null;
    }

    private BigDecimal valueAt(BigDecimal counted) {
        return members == null ? counted : new BigDecimal(ExactRatio.of(counted).wholeOrNull()
                .multiply(members.modulus()).add(members.residue()));
    }

    /**
     * The first way found of giving each element one of two runs and spreading the total inside
     * them: as many in the higher as will do where the difference is massed, and as few where it is
     * level.
     */
    private Split overTwoRuns(BigDecimal total, int many, Spread how, boolean apart) {
        UnheldNumber unheld = null;
        if (!around.reaches(total, many)) {
            return new Split.None();
        }
        for (int low = 0; low < runs.size() - 1; low++) {
            for (int high = low + 1; high < runs.size(); high++) {
                for (int step : IntStream.rangeClosed(0, many).toArray()) {
                    int inHigh = how == Spread.MASSED ? many - step : step;
                    switch (inTheRuns(runs.get(low), many - inHigh, runs.get(high), inHigh, total,
                            how, apart)) {
                        case Split.Some some -> {
                            return some;
                        }
                        case Split.NotWorkedOut(UnheldNumber why) -> unheld = why;
                        case Split.None _ -> { }
                    }
                }
            }
        }
        return unheld == null ? new Split.None() : new Split.NotWorkedOut(unheld);
    }

    /** {@code inLow} elements in one run and {@code inHigh} in the other, coming to {@code total}
     *  together. */
    private Split inTheRuns(Ends low, int inLow, Ends high, int inHigh, BigDecimal total,
                            Spread how, boolean apart) {
        ExactAnswer<Split> made = shareOf(low, inLow, high, inHigh, total, apart).flatMap(share -> {
            if (share.isEmpty()) {
                return ExactAnswer.held(new Split.None());
            }
            return ExactRatio.of(total).minus(ExactRatio.of(share.get()))
                    .flatMap(DecimalPoints::writtenForARow)
                    .flatMap(rest -> ExactAnswer.held(rest.isEmpty()
                            ? new Split.NotWorkedOut(UnheldNumber.NO_REPRESENTATION_EXISTS)
                            : together(ContainersAddingUp.splitting(share.get(), inLow, low, how,
                                            elements, apart),
                                    ContainersAddingUp.splitting(rest.get(), inHigh, high, how,
                                            elements, apart))));
        });
        return switch (made) {
            case ExactAnswer.Held<Split> held -> held.value();
            case ExactAnswer.Unheld<Split> unheld -> new Split.NotWorkedOut(unheld.why());
        };
    }

    private static Split together(Split one, Split other) {
        if (!(one instanceof Split.Some(List<BigDecimal> values))) {
            return one;
        }
        if (!(other instanceof Split.Some(List<BigDecimal> more))) {
            return other;
        }
        List<BigDecimal> both = new ArrayList<>(values);
        both.addAll(more);
        return new Split.Some(List.copyOf(both));
    }

    /**
     * How much of {@code total} the elements in the lower run come to: the least they can that
     * leaves the others a total they reach, or empty where there is no such share.
     */
    private ExactAnswer<Optional<BigDecimal>> shareOf(Ends low, int inLow, Ends high, int inHigh,
                                                      BigDecimal total, boolean apart) {
        ExactRatio whole = ExactRatio.of(total);
        return furthest(low.downTo(), inLow, apart ? 1 : 0).flatMap(least ->
                furthest(low.upTo(), inLow, apart ? -1 : 0).flatMap(most ->
                furthest(high.upTo(), inHigh, apart ? -1 : 0).flatMap(theirMost ->
                furthest(high.downTo(), inHigh, apart ? 1 : 0).flatMap(theirLeast ->
                leaving(whole, theirMost).flatMap(atLeast ->
                leaving(whole, theirLeast).flatMap(atMost -> {
                    Optional<ExactRatio> from = tighter(least, atLeast, 1);
                    Optional<ExactRatio> to = tighter(most, atMost, -1);
                    if (from.isPresent() && to.isPresent()
                            && from.get().compareTo(to.get()) > 0) {
                        return ExactAnswer.held(Optional.empty());
                    }
                    return DecimalPoints.writtenForARow(from.or(() -> to)
                            .orElse(low.from().exactly()));
                }))))));
    }

    /**
     * What {@code many} elements come to standing at {@code end}, or as near it as they can no two
     * alike where {@code inward} says which way that moves them; empty where the end names no value.
     */
    private static ExactAnswer<Optional<ExactRatio>> furthest(Count end, int many, int inward) {
        if (many == 0) {
            return ExactAnswer.held(Optional.of(ExactRatio.ZERO));
        }
        if (end == null) {
            return ExactAnswer.held(Optional.empty());
        }
        return end.exactly().times(ExactRatio.of(many))
                .flatMap(at -> at.plus(ExactRatio.of((long) inward * many * (many - 1) / 2)))
                .flatMap(at -> ExactAnswer.held(Optional.of(at)));
    }

    private static ExactAnswer<Optional<ExactRatio>> leaving(ExactRatio total,
                                                             Optional<ExactRatio> taken) {
        return taken.isEmpty() ? ExactAnswer.held(Optional.empty())
                : total.minus(taken.get()).flatMap(left -> ExactAnswer.held(Optional.of(left)));
    }

    /** The greater of two where {@code sign} is above nought and the lesser where it is below, an
     *  absent one stopping nothing. */
    private static Optional<ExactRatio> tighter(Optional<ExactRatio> one, Optional<ExactRatio> other,
                                                int sign) {
        if (one.isEmpty() || other.isEmpty()) {
            return one.or(() -> other);
        }
        return Integer.signum(one.get().compareTo(other.get())) * sign >= 0 ? one : other;
    }
}
