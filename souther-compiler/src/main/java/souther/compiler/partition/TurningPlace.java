package souther.compiler.partition;

import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Rel;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Where an answer about a number turns over along its order, and how the number stands to that
 * place where the answer is yes.
 *
 * <p>The place alone says that something changes there and not on which side of it: {@code n >= 2}
 * and {@code n > 2} turn at one place, and the number at it is answered as those above it by the
 * one and as those below it by the other. So whoever is told where an answer turns is told both.
 *
 * @param at      the place
 * @param holding how the number stands to it where the answer is yes
 */
record TurningPlace<T>(T at, Rel holding) {

    /** The places of {@code turns}, for a reader that chooses a number at each and between them. */
    static <T> List<T> places(List<TurningPlace<T>> turns) {
        return turns.stream().map(TurningPlace::at).toList();
    }

    /** Whether two values of {@code run} are answered differently, {@code against} being which way
     *  a place stands to this one. */
    boolean parts(NumericDomain.Bounds run, ToIntFunction<Place> against) {
        int low = run.min() == null ? -1 : against.applyAsInt(run.min().at());
        int high = run.max() == null ? 1 : against.applyAsInt(run.max().at());
        Set<Boolean> answers = new HashSet<>();
        if (low < 0) {
            answers.add(holding.holds(-1));
        }
        if ((low < 0 || (low == 0 && run.min().inclusive()))
                && (high > 0 || (high == 0 && run.max().inclusive()))) {
            answers.add(holding.holds(0));
        }
        if (high > 0) {
            answers.add(holding.holds(1));
        }
        return answers.size() > 1;
    }
}
