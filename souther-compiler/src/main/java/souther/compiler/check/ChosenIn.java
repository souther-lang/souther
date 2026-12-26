package souther.compiler.check;

import souther.compiler.numeric.Count;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.UsualPlace;

import java.util.List;

/**
 * The values one is chosen out of, and which of the ends around them no rule placed.
 *
 * <p>Everything that keeps a value out, as one: the runs the values lie in, the ones held apart
 * inside a run, and the class every one of them is of. A value is one of these where all of them
 * hold it, and whether there is any is asked of them together ({@link #holdsNothing}) — each can
 * hold a value where the three hold none, as two runs beside the multiples of three may have one
 * between them. So a reader is handed this and never one of them, and a rule met with it is met
 * with each.
 *
 * <p>Two questions. Which values can be made is the one above. Which of them is offered first is the
 * other, and an end only the working out puts says nothing about it: {@code a + 100 < b} leaves
 * {@code a} open, and what is written there is nought and not the greatest number the sum answers
 * at. Such an end is kept in the run and is not where the run is entered.
 *
 * <p>A value held apart is no end, whoever holds it apart: {@code 100 / a} and {@code a /= 0} leave
 * the same values, and the run is entered where it would be and nought is stepped past.
 *
 * @param runs      the runs a value stands in, lowest first: one with no end where nothing stops it,
 *                  and none where no value can stand
 * @param workedOut the ends the working out of the rules puts on a side no rule stops
 * @param apart     the values no value stands at, wherever the runs are
 * @param heldTo    the class every value is of, which is none where the rules hold it to none
 */
public record ChosenIn(OrderedRuns runs, NumericDomain.Bounds workedOut,
                       PlacesApart apart, HeldClass heldTo) {

    /** Every value, which nothing keeps out. */
    public static final ChosenIn ANYWHERE = ofTheRules(NumericDomain.Bounds.OPEN);

    /** No value at all. */
    public static final ChosenIn NOWHERE = new ChosenIn(OrderedRuns.nothing(),
            NumericDomain.Bounds.OPEN, PlacesApart.NONE, HeldClass.NONE);

    public ChosenIn {
        if (runs == null || workedOut == null || apart == null || heldTo == null) {
            throw new IllegalArgumentException("a run with no end is open, and says so");
        }
    }

    /** The values of {@code within}, every end of which a rule placed. */
    public static ChosenIn ofTheRules(NumericDomain.Bounds within) {
        return new ChosenIn(OrderedRuns.of(within), NumericDomain.Bounds.OPEN, PlacesApart.NONE,
                HeldClass.NONE);
    }

    /** The values of both. */
    public ChosenIn meet(ChosenIn other) {
        return new ChosenIn(runs.meet(other.runs), workedOut.meet(other.workedOut),
                apart.and(other.apart), heldTo.and(other.heldTo));
    }

    /** The values of each run by itself, lowest first. */
    public List<ChosenIn> eachRun() {
        return runs.isOneRun() ? List.of(this) : runs.runs().stream()
                .map(run -> new ChosenIn(OrderedRuns.of(run), workedOut, apart, heldTo)).toList();
    }

    /** The ends around every run, which is where the values stop and not which there are: a place
     *  between them is one a value stands at only where this {@link #holds} it. */
    public NumericDomain.Bounds run() {
        return runs.ends();
    }

    /** Whether nothing keeps a value out. */
    public boolean saysNothing() {
        return equals(ANYWHERE);
    }

    /**
     * Whether these are shown to be no value at all. Not the other way about: a class whose
     * members were not all looked at is one a value may be of.
     */
    public boolean holdsNothing() {
        return runs.holdsNothing() || heldTo.within(runs, apart) instanceof HeldClass.NoValue;
    }

    /** Whether a value can stand at {@code at}. */
    public boolean holds(Place at) {
        return runs.admits(at) && !apart.has(at) && heldTo.holds(at);
    }

    /** The ends around every run that a rule placed, and no other. */
    public NumericDomain.Bounds placedByRules() {
        NumericDomain.Bounds run = run();
        boolean below = run.min() != null && workedOut.min() != null
                && run.min().at().compareTo(workedOut.min().at()) <= 0;
        boolean above = run.max() != null && workedOut.max() != null
                && run.max().at().compareTo(workedOut.max().at()) >= 0;
        return (!below && !above) ? run : new NumericDomain.Bounds(
                below ? null : run.min(), above ? null : run.max());
    }

    /**
     * Where the run is entered on {@code carrier}: where the order is usually near, which a side no
     * rule stops is as open to as one with no end — and on an order that is near nowhere, the end a
     * rule placed, or nought where none did.
     */
    public UsualPlace enteredNear(Carrier carrier, Today today) {
        UsualPlace usual = carrier.usualPlace(today);
        NumericDomain.Bounds run = run();
        NumericDomain.Bounds placed = placedByRules();
        if (placed.equals(run)) {
            return usual;
        }
        Place least = (placed.min() != null || run.min() == null) ? null : run.min().at();
        Place greatest = (placed.max() != null || run.max() == null) ? null : run.max().at();
        return switch (usual) {
            case UsualPlace.Near(Place at, Place first, Place last) -> new UsualPlace.Near(at,
                    least == null ? first : least, greatest == null ? last : greatest);
            case UsualPlace.None _ when placed.min() != null -> usual;
            case UsualPlace.None _ -> new UsualPlace.Near(
                    placed.max() == null ? Count.ZERO : placed.max().at(), least, greatest);
        };
    }
}
