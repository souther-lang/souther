package souther.compiler.partition;

import java.util.Set;

/**
 * What looking for a row left undone over a stretch of it, beside whatever the stretch found out.
 *
 * <p>One value of both ways that happens, so that whoever puts a stretch together is handed the two
 * at once. Neither is anything about the values that were tried: what was found out of those
 * stands, and is no more than what was found out of those.
 *
 * @param figures      the figures the looking stopped at, each one somebody can raise
 * @param aBuildRanOut whether building a value ran out, so that what the model says of that value,
 *                     and of every row it would have stood in, was not found out. No figure
 *                     reaches it
 */
public record LeftUndone(Set<CompositionBudget> figures, boolean aBuildRanOut) {

    public LeftUndone {
        figures = Set.copyOf(figures);
    }

    /** Whether everything there was to look at was looked at. */
    public boolean nothing() {
        return figures.isEmpty() && !aBuildRanOut;
    }
}
