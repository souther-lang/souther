package souther.compiler.numeric;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A domain read over the positions asked about, and more rules said of them.
 *
 * <p>For a reader that asks a few positions of a domain holding many, saying another rule between
 * one question and the next. Said to the domain itself, each rule makes a domain whose every
 * position is put in order again before the first question is answered, so the questions of one
 * position cost what all of them weigh.
 *
 * <p>What is answered is what the domain would have: a position no rule joins to the ones asked
 * about cannot narrow them nor refuse them ({@link NumericDomain#partOf}), so only the parts that
 * weigh one are held here. A domain that holds nothing discharges anything whatever is asked, so
 * that one is read whole.
 *
 * <p>Written to by the one reader that made it, which is what lets the next question start from
 * what the ones before it brought in. Nothing of the domain is read before the first question.
 */
public final class NumbersReached<A> {

    private final NumericDomain<A> whole;
    private final Set<Integer> parts = new HashSet<>();
    private NumericDomain<A> here;

    public NumbersReached(NumericDomain<A> whole) {
        this.whole = whole;
    }

    /** The numbers, as they are for a question about {@code positions} and no other. */
    public NumericDomain<A> over(Set<A> positions) {
        if (whole.isBottom()) {
            return whole;
        }
        NumericDomain<A> out = here == null ? whole.withoutItsRules() : here;
        for (A position : positions) {
            int part = whole.partOf(position);
            if (part != NumericDomain.NO_PART && parts.add(part)) {
                out = out.alsoHolding(whole, part);
            }
        }
        here = out;
        return out;
    }

    /** Takes {@code f rel 0} in, for every question after this one. */
    public void take(LinearForm<A> f, Rel rel, Map<A, NumberSpace> spaces) {
        here = over(f.coefs().keySet()).assume(f, rel, spaces);
    }
}
