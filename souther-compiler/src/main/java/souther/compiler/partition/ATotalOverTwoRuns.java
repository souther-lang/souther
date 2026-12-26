package souther.compiler.partition;

import souther.compiler.check.Carrier;
import souther.compiler.inputs.DecimalPoints;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.UnheldNumber;
import souther.compiler.partition.ContainersAddingUp.Ends;
import souther.compiler.partition.ContainersAddingUp.Split;
import souther.compiler.partition.ContainersAddingUp.Spread;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * A total to be come to by so many elements in one run and so many in another, or by elements of one
 * run where the other is given none.
 *
 * <p><b>One step, decided here and used by all of it.</b> Elements no two of which are alike are set
 * a step apart, and an element beside an end that is no value stands a step inside it. On an order
 * with a step that is the order's. On one without, any distance will do, and which one is chosen
 * decides whether the elements have room: three of them a tenth apart come to three tenths at least,
 * and a hundredth apart they come to a tenth. So the step is worked out of the room there is
 * ({@link #step}), and what each run can come to, how the total is shared between the two and how
 * the elements of each are set apart are all worked out with that one.
 *
 * <p>Where the total leaves room for some step, one is found, so on an order without steps
 * {@link Split.None} is not said for want of a finer one: it is said where the ends leave no room at
 * all, and a step finer than a row is written at is a number not held.
 *
 * @param apart whether no two elements are to be alike
 */
record ATotalOverTwoRuns(BigDecimal total, Ends low, int inLow, Ends high, int inHigh, boolean apart,
                         Carrier elements) {

    /**
     * What some elements come to at the least or at the most, with every one of them against the end
     * of its run: {@code at}, moved {@code steps} steps inward.
     */
    private record Limit(ExactRatio at, long steps) {}

    /** The elements' values, those of the lower run first, by one {@link Spread}. */
    Split splitting(Spread how) {
        // What the lower run's elements come to is held by their own ends and by what the total
        // leaves the others, from either side.
        List<ExactAnswer<Limit>> floors = new ArrayList<>();
        List<ExactAnswer<Limit>> ceilings = new ArrayList<>();
        floors.add(against(low.downTo(), low.runs().min(), inLow));
        ceilings.add(against(low.upTo(), low.runs().max(), inLow));
        floors.add(leftBy(against(high.upTo(), high.runs().max(), inHigh)));
        ceilings.add(leftBy(against(high.downTo(), high.runs().min(), inHigh)));
        ExactAnswer<Split> made = everyOne(floors).flatMap(least ->
                everyOne(ceilings).flatMap(most ->
                step(least, most).flatMap(step -> step.signum() == 0
                        ? ExactAnswer.held(new Split.None())
                        : share(least, most, step).flatMap(share -> spread(share, step, how)))));
        return switch (made) {
            case ExactAnswer.Held<Split> held -> held.value();
            case ExactAnswer.Unheld<Split> unheld -> new Split.NotWorkedOut(unheld.why());
        };
    }

    /**
     * What {@code many} elements come to against an end of their run, or null where nothing stops
     * them that way.
     *
     * @param value the value at that end, or null where the order names none there
     * @param end   the end itself, which is no value where {@code value} is null
     */
    private ExactAnswer<Limit> against(Count value, Endpoint end, int many) {
        if (many == 0) {
            return ExactAnswer.held(new Limit(ExactRatio.ZERO, 0));
        }
        if (value == null && end == null) {
            return null;
        }
        long between = apart ? (long) many * (many - 1) / 2 : 0;
        long inside = value == null ? many : 0;
        return (value == null ? Count.number(end.at()) : value).exactly().times(ExactRatio.of(many))
                .flatMap(at -> ExactAnswer.held(new Limit(at, between + inside)));
    }

    /** What the total leaves the others where some come to {@code taken}. */
    private ExactAnswer<Limit> leftBy(ExactAnswer<Limit> taken) {
        return taken == null ? null : taken.flatMap(each -> ExactRatio.of(total).minus(each.at())
                .flatMap(left -> ExactAnswer.held(new Limit(left, each.steps()))));
    }

    /** The limits there are, or why one of them is not held. */
    private static ExactAnswer<List<Limit>> everyOne(List<ExactAnswer<Limit>> limits) {
        ExactAnswer<List<Limit>> out = ExactAnswer.held(List.of());
        for (ExactAnswer<Limit> each : limits) {
            if (each != null) {
                out = out.flatMap(before -> each.flatMap(limit -> {
                    List<Limit> with = new ArrayList<>(before);
                    with.add(limit);
                    return ExactAnswer.held(List.copyOf(with));
                }));
            }
        }
        return out;
    }

    /**
     * The step to use, or nought where the total leaves room for none.
     *
     * <p>Between a floor and a ceiling there is room for as many steps as both are moved by. An
     * order with a step has that one. One without is stepped at the places the numbers taking part
     * are written to, and at the first place finer that fits where that is too wide.
     */
    private ExactAnswer<ExactRatio> step(List<Limit> least, List<Limit> most) {
        boolean stepping = elements.spacing() == Granularity.DISCRETE;
        ExactRatio step = stepping ? ExactRatio.ONE
                : ExactRatio.tenTo(-Math.max(1L, Math.max(total.scale(), Math.max(
                        low.from().at().scale(), high.from().at().scale()))));
        for (Limit floor : least) {
            for (Limit ceiling : most) {
                ExactAnswer<ExactRatio> room = ceiling.at().minus(floor.at());
                long steps = floor.steps() + ceiling.steps();
                if (!(room instanceof ExactAnswer.Held<ExactRatio>(ExactRatio left))) {
                    return room;
                }
                if (left.signum() < 0 || (left.isZero() && steps > 0)) {
                    return ExactAnswer.held(ExactRatio.ZERO);
                }
                if (steps == 0) {
                    continue;
                }
                ExactAnswer<ExactRatio> widest = left.dividedBy(ExactRatio.of(steps));
                if (!(widest instanceof ExactAnswer.Held<ExactRatio>(ExactRatio fits))) {
                    return widest;
                }
                if (step.compareTo(fits) <= 0) {
                    continue;
                }
                if (stepping) {
                    return ExactAnswer.held(ExactRatio.ZERO);
                }
                OptionalInt places = fits.placesItStandsAbove();
                if (places.isEmpty()) {
                    return ExactAnswer.unheld(UnheldNumber.NO_REPRESENTATION_EXISTS);
                }
                step = ExactRatio.tenTo(-(long) places.getAsInt());
            }
        }
        return ExactAnswer.held(step);
    }

    /** What the lower run's elements come to: the least that leaves the others a total they reach,
     *  or the most where nothing stops them below. */
    private static ExactAnswer<BigDecimal> share(List<Limit> least, List<Limit> most,
                                                 ExactRatio step) {
        boolean fromBelow = !least.isEmpty();
        ExactAnswer<ExactRatio> out = null;
        for (Limit each : fromBelow ? least : most) {
            ExactAnswer<ExactRatio> at = step.times(ExactRatio.of(each.steps())).flatMap(by ->
                    fromBelow ? each.at().plus(by) : each.at().minus(by));
            out = out == null ? at : out.flatMap(before -> at.flatMap(next -> ExactAnswer.held(
                    (before.compareTo(next) < 0) == fromBelow ? next : before)));
        }
        return written(Objects.requireNonNull(out,
                "of two runs the lower stops above and the higher below"));
    }

    private ExactAnswer<Split> spread(BigDecimal share, ExactRatio step, Spread how) {
        return written(ExactRatio.of(total).minus(ExactRatio.of(share))).flatMap(rest ->
                inside(low, step).flatMap(lower ->
                inside(high, step).flatMap(higher -> ExactAnswer.held(together(
                        spread(share, inLow, lower, step, how),
                        spread(rest, inHigh, higher, step, how))))));
    }

    private Split spread(BigDecimal share, int many, Ends ends, ExactRatio step, Spread how) {
        return apart ? ContainersAddingUp.splittingApart(share, many, ends, how, elements, step)
                : ContainersAddingUp.splitting(share, many, ends, how, elements);
    }

    /** {@code ends} with a value at each end that has none: the one a step inside it. */
    private static ExactAnswer<Ends> inside(Ends ends, ExactRatio step) {
        return valueAt(ends.downTo(), ends.runs().min(), step).flatMap(down ->
                valueAt(ends.upTo(), ends.runs().max(), step.negated()).flatMap(up -> {
                    Count from = ends.from();
                    if (!down.isEmpty() && from.compareTo(down.getFirst()) < 0) {
                        from = down.getFirst();
                    }
                    if (!up.isEmpty() && from.compareTo(up.getFirst()) > 0) {
                        from = up.getFirst();
                    }
                    return ExactAnswer.held(new Ends(from, down.isEmpty() ? null : down.getFirst(),
                            up.isEmpty() ? null : up.getFirst(), ends.runs()));
                }));
    }

    /** The value against an end, or none where the run has no end there. */
    private static ExactAnswer<List<Count>> valueAt(Count value, Endpoint end, ExactRatio inward) {
        if (value != null || end == null) {
            return ExactAnswer.held(value == null ? List.of() : List.of(value));
        }
        return written(Count.number(end.at()).exactly().plus(inward))
                .flatMap(at -> ExactAnswer.held(List.of(Count.of(at))));
    }

    private static ExactAnswer<BigDecimal> written(ExactAnswer<ExactRatio> number) {
        return number.flatMap(DecimalPoints::writtenForARow).flatMap(at -> at.isEmpty()
                ? ExactAnswer.unheld(UnheldNumber.NO_REPRESENTATION_EXISTS)
                : ExactAnswer.held(at.get()));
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
}
