package souther.compiler.meaning;

import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Forms each read on its own, put together as one form.
 *
 * <p>A value the body works out is one value, by the binding that names it or the call that answers
 * it, and beside that a quantity carries what the reading that met it found: where the reading of
 * what made the value stopped, and what a walk hands it as ({@link Quantity.OfABinding},
 * {@link Quantity.OfACall}). Two readings of one value may have gone different distances, so what
 * they found differs where the value does not. Put together as they are, the two would be two
 * numbers of one form, and a value less itself would not be nought.
 *
 * <p>So every reading of one value stands in the form put together as one quantity, carrying what
 * any of them found: a value one reading stopped inside is one a reading stopped inside, whatever
 * another did not get to.
 */
public final class FormsReadApart {

    /** What was found of each value, by the quantity it is with nothing found of it. */
    private final Map<Quantity, Quantity> found = new HashMap<>();

    /** Whether two readings of some value found different things. */
    private boolean differ;

    private FormsReadApart() {
    }

    /** {@code one} less {@code other}. */
    public static ExactAnswer<LinearForm<Quantity>> difference(LinearForm<Quantity> one,
                                                               LinearForm<Quantity> other) {
        return sum(List.of(one, other.negate()));
    }

    /** The sum of {@code forms}, or which way the exact arithmetic could not hold it. */
    public static ExactAnswer<LinearForm<Quantity>> sum(List<LinearForm<Quantity>> forms) {
        FormsReadApart values = new FormsReadApart();
        forms.forEach(values::meet);
        return LinearForm.sum(values.differ ? values.eachOnce(forms) : forms);
    }

    private void meet(LinearForm<Quantity> form) {
        for (Quantity each : form.coefs().keySet()) {
            if (each instanceof Quantity.RemainderOfADividend remainder) {
                meet(remainder.dividend());
            } else if (alone(each) instanceof Quantity value) {
                Quantity before = found.putIfAbsent(value, each);
                if (before != null && !before.equals(each)) {
                    found.put(value, together(before, each));
                    differ = true;
                }
            }
        }
    }

    /** {@code each} with nothing found of it, or null where it is no value the body works out. */
    private static Quantity alone(Quantity each) {
        return switch (each) {
            case Quantity.OfABinding(var binding, var steps, var type, var _, var _) ->
                    new Quantity.OfABinding(binding, steps, type, Optional.empty(),
                            Optional.empty());
            case Quantity.OfACall(var call, var type, var _) ->
                    new Quantity.OfACall(call, type, Optional.empty());
            default -> null;
        };
    }

    /**
     * One value, with what either reading of it found. What a walk hands it as says what the value
     * is, and so is kept over where a reading stopped; of two stops the one met first is, as of
     * two stops in one form.
     */
    private static Quantity together(Quantity before, Quantity after) {
        return switch (before) {
            case Quantity.OfABinding one when one.handed().isEmpty()
                    && after instanceof Quantity.OfABinding other
                    && (one.madeOf().isEmpty() || other.handed().isPresent()) -> other;
            case Quantity.OfACall one when one.madeOf().isEmpty() -> after;
            default -> before;
        };
    }

    /** {@code forms} with every value in them the one quantity found of it: each number a form of
     *  its own, so that two of one form that come to one value are added as two forms' are. */
    private List<LinearForm<Quantity>> eachOnce(List<LinearForm<Quantity>> forms) {
        List<LinearForm<Quantity>> out = new ArrayList<>();
        for (LinearForm<Quantity> form : forms) {
            out.add(LinearForm.constant(form.constant()));
            for (Map.Entry<Quantity, ExactRatio> each : form.coefs().entrySet()) {
                out.add(LinearForm.weighing(asFound(each.getKey()), each.getValue()));
            }
        }
        return out;
    }

    private Quantity asFound(Quantity each) {
        if (each instanceof Quantity.RemainderOfADividend(var operation, var dividend, var by)) {
            // A dividend no longer over any number is no dividend, and is left as it was read.
            return LinearForm.sum(eachOnce(List.of(dividend)))
                    instanceof ExactAnswer.Held<LinearForm<Quantity>>(var once)
                    && !once.coefs().isEmpty()
                    ? new Quantity.RemainderOfADividend(operation, once, by) : each;
        }
        return alone(each) instanceof Quantity value ? found.get(value) : each;
    }
}
