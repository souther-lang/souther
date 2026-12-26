package souther.compiler.check;

import souther.compiler.numeric.Count;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.PlacesApart;
import souther.compiler.numeric.Today;
import souther.compiler.numeric.UsualPlace;

/**
 * A run of values one is chosen out of, and which of its ends no rule placed.
 *
 * <p>Two questions. Which values can be made is the run without the ones held apart from it: past
 * either end, and at one of those, a value is one the rules refuse or one the program stops at
 * working a rule out. Which of them is offered first is the other, and an end only the working out
 * puts says nothing about it: {@code a + 100 < b} leaves {@code a} open, and what is written there
 * is nought and not the greatest number the sum answers at. Such an end is kept in the run and is
 * not where the run is entered.
 *
 * <p>A value held apart is no end, whoever holds it apart: {@code 100 / a} and {@code a /= 0} leave
 * the same values, and the run is entered where it would be and nought is stepped past.
 *
 * @param run       where a value stands, {@link NumericDomain.Bounds#OPEN} where nothing stops it
 * @param workedOut the ends the working out of the rules puts on a side no rule stops
 * @param apart     the values no value stands at, wherever the run is
 */
public record ChosenIn(NumericDomain.Bounds run, NumericDomain.Bounds workedOut,
                       PlacesApart apart) {

    /** A run nothing stops. */
    public static final ChosenIn ANYWHERE = new ChosenIn(NumericDomain.Bounds.OPEN,
            NumericDomain.Bounds.OPEN, PlacesApart.NONE);

    public ChosenIn {
        if (run == null || workedOut == null || apart == null) {
            throw new IllegalArgumentException("a run with no end is open, and says so");
        }
    }

    /** The run {@code within}, every end of which a rule placed, or {@link #ANYWHERE} where it is
     *  null. */
    public static ChosenIn ofTheRules(NumericDomain.Bounds within) {
        return within == null ? ANYWHERE
                : new ChosenIn(within, NumericDomain.Bounds.OPEN, PlacesApart.NONE);
    }

    /** The values of both. */
    public ChosenIn meet(ChosenIn other) {
        return new ChosenIn(run.meet(other.run), workedOut.meet(other.workedOut),
                apart.and(other.apart));
    }

    /** The values of this that {@code part} of its run holds. */
    public ChosenIn inside(NumericDomain.Bounds part) {
        return new ChosenIn(part, workedOut, apart);
    }

    /** Whether nothing keeps a value out. */
    public boolean saysNothing() {
        return run.saysNothing() && apart.isEmpty();
    }

    /** Whether a value can stand at {@code at}. */
    public boolean holds(Place at) {
        return run.admits(at) && !apart.has(at);
    }

    /** The run with the ends a rule placed and no other. */
    public NumericDomain.Bounds placedByRules() {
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
