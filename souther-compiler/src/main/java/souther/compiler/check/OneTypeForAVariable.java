package souther.compiler.check;

import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * The one type a variable of a signature stands for in one application, worked out from everything
 * the application says of it.
 *
 * <p>A signature writes a variable at as many positions as it likes, and what is given at each says
 * something of it. No one of those decides it: the readings are taken together, so which of them
 * was written first changes nothing. Taken two at a time they would not come to that — {@code A}
 * and {@code B} go together at nothing, and beside a value of the sum holding both they do.
 *
 * <p>A value given says the variable is no narrower than its type. A function given that takes the
 * variable says it is no wider than what the function takes, since the function is handed whatever
 * the variable stands for. Where a value says anything, the variable is the narrowest type every
 * value given may stand as; where only functions do, it is the widest that each of them takes.
 *
 * <p>That type is one the readings hold. No union is made for two cases neither of which is the
 * other's, and no sum is looked for that the application does not name. Within a collection or a
 * tuple the question is asked of each position on its own.
 *
 * <p>Two sums of the same cases may each stand as the other, and a name says more than its cases —
 * an enumeration's order is its declaration's. One name among the readings is kept, over the same
 * cases written with none. Where there are several, choosing one would be choosing what its name
 * says as well, so the variable is the union of the cases they share and has no name.
 */
final class OneTypeForAVariable {

    private OneTypeForAVariable() {
    }

    /**
     * What one position says of a variable.
     *
     * @param type     the type standing where the variable is written
     * @param taken    whether a function takes it there, rather than a value being given
     * @param argument which argument says it, for the caller to report
     */
    record Reading(Type type, boolean taken, int argument) {}

    /**
     * What the readings come to.
     *
     * @param type      the type the variable stands for, or where the readings do not go together,
     *                  what those before the one that does not go with them came to
     * @param disagrees the two that do not go together, or null where all of them do
     * @param argument  which argument said what does not go with the rest, where one does not
     */
    record Answer(Type type, Fit.Disagrees disagrees, int argument) {}

    /** What is met at a position of a declared type and of what was given there: whether the
     *  position is read whole, or is gone inside. */
    interface Positions {
        boolean read(Type declared, Type actual, boolean taken);
    }

    /**
     * Visits the positions {@code declared} and {@code actual} line up at, saying of each whether a
     * function takes it. What a function takes is handed to it, so a function among what a function
     * takes is on the giving side again.
     */
    static void eachPosition(Type declared, Type actual, Positions at) {
        eachPosition(declared, actual, false, at);
    }

    private static void eachPosition(Type declared, Type actual, boolean taken, Positions at) {
        if (at.read(declared, actual, taken) || !Type.ofOneShape(declared, actual)) {
            return;
        }
        if (declared instanceof Type.FnOf wanted && actual instanceof Type.FnOf is) {
            for (int i = 0; i < wanted.params().size(); i++) {
                eachPosition(wanted.params().get(i), is.params().get(i), !taken, at);
            }
            eachPosition(wanted.result(), is.result(), taken, at);
            return;
        }
        Type.everyPaired(declared, actual, (d, a) -> {
            eachPosition(d, a, taken, at);
            return true;
        });
    }

    /**
     * What {@code readings}, of which there is at least one, come to.
     *
     * <p>A function taking less than a value given is not said here. The two are related, so the
     * variable has a type, and that the function does not fit it is the requirement each argument
     * is held to afterwards. What is said here is that there is no type to hold them to.
     */
    static Answer of(List<Reading> readings, DeclarationKinds kinds, SumCases sums) {
        List<Reading> given = saying(readings, false);
        List<Reading> deciding = !given.isEmpty() ? given : saying(readings, true);
        if (deciding.isEmpty()) {
            return new Answer(ofNoValue(types(readings)), null, -1);
        }
        BiPredicate<Type, Type> goes = goes(deciding == given, kinds, sums);
        Type type = common(types(deciding), goes, kinds, sums);
        if (type == null) {
            return partingAt(deciding, goes, kinds, sums);
        }
        if (deciding == given) {
            for (Reading function : saying(readings, true)) {
                if (!TypeOps.assignable(type, function.type(), kinds, sums)
                        && !TypeOps.assignable(function.type(), type, kinds, sums)) {
                    Reading value = given.getFirst();
                    return readings.indexOf(function) < readings.indexOf(value)
                            ? new Answer(type, new Fit.Disagrees(function.type(), value.type()),
                                    value.argument())
                            : new Answer(type, new Fit.Disagrees(type, function.type()),
                                    function.argument());
                }
            }
        }
        return new Answer(type, null, -1);
    }

    /** The first of {@code readings} that does not go with those before it. */
    private static Answer partingAt(List<Reading> readings, BiPredicate<Type, Type> goes,
                                    DeclarationKinds kinds, SumCases sums) {
        Type before = readings.getFirst().type();
        for (int i = 1; i < readings.size(); i++) {
            Type with = common(types(readings.subList(0, i + 1)), goes, kinds, sums);
            if (with == null) {
                Reading parts = readings.get(i);
                return new Answer(before, new Fit.Disagrees(before, parts.type()),
                        parts.argument());
            }
            before = with;
        }
        throw new IllegalStateException("readings that come to no type come to " + before);
    }

    /**
     * Whether another argument could have the variable stand for more than {@code type}, which is
     * what a reader that could not read every argument has to know before it says {@code type}. A
     * type that names no data and leaves nothing open is what the variable is whatever stands
     * beside it, or there is no application.
     */
    static boolean mayBeMore(Type type) {
        return Type.mentions(type, t -> TypeOps.isDataLike(t) || t instanceof Type.Open
                || BottomInfer.answersNoValue(t));
    }

    /** The readings on one side that say what a value is. */
    private static List<Reading> saying(List<Reading> readings, boolean taken) {
        return readings.stream().filter(r -> r.taken() == taken
                && !BottomInfer.answersNoValue(r.type())).toList();
    }

    private static List<Type> types(List<Reading> readings) {
        return readings.stream().map(Reading::type).toList();
    }

    /** Whether the first may be taken for the second where the second is what is looked for: a value
     *  may stand as it, or a function taking the first may be handed it. */
    private static BiPredicate<Type, Type> goes(boolean given, DeclarationKinds kinds,
                                                SumCases sums) {
        return given ? (is, as) -> TypeOps.assignable(is, as, kinds, sums)
                : (is, as) -> TypeOps.assignable(as, is, kinds, sums);
    }

    /** The type of {@code types} every one of them goes to, or null where there is none. */
    private static Type common(List<Type> types, BiPredicate<Type, Type> goes,
                               DeclarationKinds kinds, SumCases sums) {
        List<Type> saying = types.stream().filter(t -> !BottomInfer.answersNoValue(t)).distinct()
                .toList();
        if (saying.isEmpty()) {
            return ofNoValue(types);
        }
        if (saying.size() == 1) {
            return saying.getFirst();
        }
        // What a collection or a tuple holds at one position says nothing of another, so it is not
        // one of them that is looked for: one taking all the rest may still hold a name at one
        // position that another of them holds a different name at.
        if (!(saying.getFirst() instanceof Type.FnOf)
                && saying.getFirst() instanceof Type.Compound) {
            return atEachPosition(saying, goes, kinds, sums);
        }
        List<Type> takingAll = saying.stream()
                .filter(as -> saying.stream().allMatch(is -> goes.test(is, as))).toList();
        if (takingAll.size() < 2) {
            // Two functions neither of which stands as the other are two functions.
            return takingAll.isEmpty() ? null : takingAll.getFirst();
        }
        return takingAll.stream().allMatch(TypeOps::isDataLike)
                ? ofOneCaseSet(takingAll, kinds, sums)
                : atEachPosition(takingAll, goes, kinds, sums);
    }

    /** What {@code types}, each of which may stand as any other, are one type as. */
    private static Type ofOneCaseSet(List<Type> types, DeclarationKinds kinds, SumCases sums) {
        List<Type> named = types.stream().filter(t -> t instanceof Type.Ref(TypeSymbol.AtModule at)
                && kinds.isSum(at.key())).toList();
        return named.size() == 1 ? named.getFirst()
                : TypeOps.caseSetType(new LinkedHashSet<>(
                        AtomSpace.subjectAtoms(types.getFirst(), kinds, sums)));
    }

    /** {@code types} as one type, each position of it what they hold there come to, or null where
     *  they are not of one shape or come to nothing at one of them. */
    private static Type atEachPosition(List<Type> types, BiPredicate<Type, Type> goes,
                                       DeclarationKinds kinds, SumCases sums) {
        Type first = types.getFirst();
        List<List<Type>> held = new ArrayList<>();
        for (Type each : types) {
            if (!Type.ofOneShape(first, each)) {
                return null;
            }
            List<Type> children = new ArrayList<>();
            Type.forEachChild(each, children::add);
            held.add(children);
        }
        List<Type> come = new ArrayList<>();
        for (int i = 0; i < held.getFirst().size(); i++) {
            int position = i;
            Type at = common(held.stream().map(children -> children.get(position)).toList(), goes,
                    kinds, sums);
            if (at == null) {
                return null;
            }
            come.add(at);
        }
        var next = come.iterator();
        return Type.mapChildren(first, _ -> next.next());
    }

    /** What {@code types} come to where none of them says what a value is: that something was
     *  already refused, then that no value arrives, then that nothing is held yet. */
    private static Type ofNoValue(List<Type> types) {
        return types.contains(Type.ERRONEOUS) ? Type.ERRONEOUS
                : types.contains(Type.NEVER) ? Type.NEVER : Type.NOTHING;
    }
}
