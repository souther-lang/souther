package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.List;

/**
 * Whether reading functions again, each at what the readings before had them take, comes to an end.
 *
 * <p>A function handed what it answers inside something more, as {@code x -> [ x ]} is where the two
 * are one, is of no type: each reading of it fills what was left open with something open again.
 * That is not to be seen of one variable alone. What fills a position of one may be a position of
 * another, so what is looked at is all that the functions take and answer, together.
 *
 * <p>Once every function has answered, all that they put there themselves is in {@code first}, and
 * what is still open is filled only from other positions. Where there is a type and a function only
 * puts what it takes somewhere, no position is filled from itself, by way of others or not. So at
 * each filling some position is filled for the last time, and the one after {@code times} of them
 * finds that many positions filled and staying as they are. What stands at any other position moves
 * up among types of one shape, which ends of itself.
 *
 * <p>A function may also take apart what is still open, and answer more of it once that is filled.
 * What that comes to may be a type and is not always told here from what comes to none: it is then
 * refused, and a type written at the application says it.
 *
 * <p>A position is open where what stands there states nothing ({@link BottomInfer#answersNoValue}).
 *
 * @param first what they were when every function that answers had
 * @param now   what they are
 * @param times how often something open was filled with something open again since the first
 */
record Fillings(List<Type> first, List<Type> now, int times) {

    Fillings {
        first = List.copyOf(first);
        now = List.copyOf(now);
    }

    /** None yet, something having answered for the first time. */
    static Fillings since(List<Type> first) {
        return new Fillings(first, first, 0);
    }

    /** These, and what they came to by every function being read again. */
    Fillings and(List<Type> next) {
        return new Fillings(first, next, fill(next) ? times + 1 : times);
    }

    /** Whether their coming to {@code next} shows that they come to no type. */
    boolean haveNoEnd(List<Type> next) {
        if (!fill(next)) {
            return false;
        }
        int staying = 0;
        for (int i = 0; i < first.size(); i++) {
            staying += staying(first.get(i), now.get(i), next.get(i));
        }
        return staying < times;
    }

    private boolean fill(List<Type> next) {
        for (int i = 0; i < now.size(); i++) {
            if (fills(now.get(i), next.get(i))) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code next} has something open inside a type where {@code now} is open. */
    static boolean fills(Type now, Type next) {
        if (BottomInfer.answersNoValue(now)) {
            return next instanceof Type.Compound
                    && Type.mentions(next, BottomInfer::answersNoValue);
        }
        return Type.ofOneShape(now, next)
                && !Type.everyPaired(now, next, (one, other) -> !fills(one, other));
    }

    /** How many positions open in {@code first} are filled in {@code now} and not filled further in
     *  {@code next}. */
    private static int staying(Type first, Type now, Type next) {
        if (BottomInfer.answersNoValue(first)) {
            return (BottomInfer.answersNoValue(now) || fills(now, next)) ? 0 : 1;
        }
        if (!Type.ofOneShape(first, now) || !Type.ofOneShape(now, next)) {
            return 0;
        }
        List<Type> of = held(first);
        List<Type> are = held(now);
        List<Type> come = held(next);
        int staying = 0;
        for (int i = 0; i < of.size(); i++) {
            staying += staying(of.get(i), are.get(i), come.get(i));
        }
        return staying;
    }

    private static List<Type> held(Type type) {
        List<Type> held = new ArrayList<>();
        Type.forEachChild(type, held::add);
        return held;
    }
}
