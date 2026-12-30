package souther.compiler.check;

import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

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
 * other's, and no sum is looked for that the application does not name. Within a collection, a tuple
 * or a function the question is asked of each position on its own, and what a function takes is
 * said of the other side: what is given is taken there.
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
     * @param disagrees  the two that do not go together, or null where all of them do
     * @param goTogether how many of the readings, from the first, go together: all of them, or
     *                   those before the one that disagrees
     */
    record Answer(Type type, Fit.Disagrees disagrees, int goTogether) {}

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
        // Most variables are said one thing of, and there is nothing to weigh that against.
        Type first = readings.getFirst().type();
        Type type = readings.stream().skip(1).allMatch(reading -> first.equals(reading.type()))
                ? first : together(readings, kinds, sums);
        if (type != null) {
            return new Answer(type, null, readings.size());
        }
        // Two that part may still go together beside a third that takes both, so the one that
        // disagrees is the one no reading before it makes up for.
        int before = readings.size() - 1;
        Type came = together(readings.subList(0, before), kinds, sums);
        while (came == null) {
            before--;
            came = together(readings.subList(0, before), kinds, sums);
        }
        return new Answer(came, new Fit.Disagrees(came, readings.get(before).type()), before);
    }

    /** The one type {@code types}, of which there is at least one, come to, or null where they come
     *  to none: for a reader that asks nothing of which of them parts from the rest, which takes
     *  weighing them again without each. {@code taken} is whether functions take them. */
    static Type come(Collection<Type> types, boolean taken, DeclarationKinds kinds, SumCases sums) {
        return types.size() == 1 ? types.iterator().next()
                : together(types.stream().map(each -> new Reading(each, taken, 0)).toList(), kinds,
                        sums);
    }

    /**
     * The one type all of {@code readings} go together at, or null where they do not. One reading
     * alone goes together.
     *
     * <p>A variable a use of the declaration decides says of a position that it is what the variable
     * is elsewhere, and not what that is. So it parts from nothing that says what a value there is,
     * and is what the position comes to only where nothing does.
     */
    private static Type together(List<Reading> readings, DeclarationKinds kinds, SumCases sums) {
        Type type = asTheyStand(readings, kinds, sums);
        if (type != null || readings.stream().noneMatch(each -> Type.mentions(each.type(),
                OneTypeForAVariable::isDecidedByAUse))) {
            return type;
        }
        Type stated = asTheyStand(readings.stream().map(each -> new Reading(
                whatIsStated(each.type()), each.taken(), each.argument())).toList(), kinds, sums);
        for (Reading each : readings) {
            stated = stated == null ? null : completed(stated, each.type());
        }
        return stated;
    }

    private static boolean isDecidedByAUse(Type t) {
        return t instanceof Type.Var variable && variable.inferred();
    }

    /** {@code t} saying nothing at each position such a variable stands at. */
    private static Type whatIsStated(Type t) {
        return isDecidedByAUse(t) ? Type.NOTHING
                : Type.mapChildren(t, OneTypeForAVariable::whatIsStated);
    }

    private static Type asTheyStand(List<Reading> readings, DeclarationKinds kinds, SumCases sums) {
        List<Type> given = types(readings, false);
        List<Type> taken = types(readings, true);
        Type type = atThisPosition(given, taken, kinds, sums);
        boolean related = type != null && (given.stream().allMatch(BottomInfer::answersNoValue)
                || taken.stream().allMatch(function ->
                        TypeOps.assignable(type, function, kinds, sums)
                                || TypeOps.assignable(function, type, kinds, sums)));
        return related ? type : null;
    }

    /**
     * What the values {@code given} say here, or what the functions take where none of them says
     * anything. Asked of each position a collection or a tuple holds: {@code [[]]} says it is a list
     * of lists, and what those hold is a function's to say.
     */
    private static Type atThisPosition(List<Type> given, List<Type> taken, DeclarationKinds kinds,
                                       SumCases sums) {
        List<Type> values = saying(given);
        List<Type> functions = saying(taken);
        if (values.isEmpty()) {
            return functions.isEmpty()
                    ? ofNoValue(Stream.concat(given.stream(), taken.stream()).toList())
                    : common(functions, true, kinds, sums);
        }
        Type first = values.getFirst();
        List<Type> beside = functions.stream().filter(t -> Type.ofOneShape(first, t)).toList();
        if (beside.isEmpty() || first instanceof Type.FnOf
                || !values.stream().allMatch(t -> Type.ofOneShape(first, t))) {
            return common(values, false, kinds, sums);
        }
        List<List<Type>> ofValues = children(values);
        List<List<Type>> ofFunctions = children(beside);
        List<Type> come = new ArrayList<>();
        for (int i = 0; i < ofValues.getFirst().size(); i++) {
            Type at = atThisPosition(at(ofValues, i), at(ofFunctions, i), kinds, sums);
            if (at == null) {
                return null;
            }
            come.add(at);
        }
        var next = come.iterator();
        return Type.mapChildren(first, _ -> next.next());
    }

    private static List<List<Type>> children(List<Type> types) {
        List<List<Type>> held = new ArrayList<>();
        for (Type each : types) {
            List<Type> children = new ArrayList<>();
            Type.forEachChild(each, children::add);
            held.add(children);
        }
        return Collections.unmodifiableList(held);
    }

    private static List<Type> at(List<List<Type>> held, int position) {
        return held.stream().map(children -> children.get(position)).toList();
    }

    /**
     * What a variable is that something is bound at {@code stands} for, once everything said of it
     * comes to {@code said}: {@code stands} at each position it says something, and {@code said}
     * where it does not. Null for {@code stands} is nothing bound.
     */
    static Type completed(Type stands, Type said) {
        if (stands == null || BottomInfer.answersNoValue(stands)) {
            return said;
        }
        if (!(stands instanceof Type.Compound) || !Type.ofOneShape(stands, said)) {
            return stands;
        }
        List<Type> come = new ArrayList<>();
        Type.everyPaired(stands, said, (one, other) -> {
            come.add(completed(one, other));
            return true;
        });
        var next = come.iterator();
        return Type.mapChildren(stands, _ -> next.next());
    }

    /**
     * What a variable that comes to {@code come} is where the position its application stands in takes
     * it as {@code expected}, null being nothing: {@code expected} wherever that takes what the
     * variable came to, each position a collection or a tuple holds asked on its own.
     */
    static Type expectedAs(Type expected, Type come, DeclarationKinds kinds, SumCases sums) {
        if (expected == null || BottomInfer.answersNoValue(expected)) {
            return come;
        }
        if (!(expected instanceof Type.FnOf) && Type.ofOneShape(expected, come)) {
            return Type.zipped(expected, come, (one, other) -> expectedAs(one, other, kinds, sums));
        }
        return TypeOps.assignable(come, expected, kinds, sums) ? expected : come;
    }

    /** Those of {@code types} that say what a value is. */
    private static List<Type> saying(List<Type> types) {
        return types.stream().filter(t -> !BottomInfer.answersNoValue(t)).toList();
    }

    private static List<Type> types(List<Reading> readings, boolean taken) {
        return readings.stream().filter(r -> r.taken() == taken).map(Reading::type).toList();
    }

    /** The type of {@code types} every one of them goes to, or null where there is none: that each
     *  may stand as or, {@code taken} by functions, that a value of may be handed to each. */
    private static Type common(List<Type> types, boolean taken, DeclarationKinds kinds,
                               SumCases sums) {
        List<Type> saying = types.stream().filter(t -> !BottomInfer.answersNoValue(t)).distinct()
                .toList();
        if (saying.isEmpty()) {
            return ofNoValue(types);
        }
        if (saying.size() == 1) {
            return saying.getFirst();
        }
        // What a type holds at one position says nothing of another, so it is not one of them that is
        // looked for: one taking all the rest may still hold a name at one position that another of
        // them holds a different name at, and of two functions the one may take less and the other
        // answer more.
        if (saying.getFirst() instanceof Type.Compound) {
            return atEachPosition(saying,
                    (at, turned) -> common(at, taken != turned, kinds, sums));
        }
        List<Type> takingAll = saying.stream().filter(as -> saying.stream().allMatch(is ->
                TypeOps.assignable(taken ? as : is, taken ? is : as, kinds, sums))).toList();
        if (takingAll.size() == 1) {
            List<Type> named = sumsNamedAmong(takingAll, kinds, sums);
            return named.size() == 1 ? named.getFirst() : takingAll.getFirst();
        }
        return !takingAll.isEmpty() && takingAll.stream().allMatch(TypeOps::isDataLike)
                ? ofOneCaseSet(takingAll, kinds, sums) : null;
    }

    /** The sums that {@code types}, each of which may stand as any other, name. Where none of them is
     *  one, one named beside its own cases, as by a branch answering a value of it where another
     *  answers a case, is. */
    private static List<Type> sumsNamedAmong(List<Type> types, DeclarationKinds kinds,
                                             SumCases sums) {
        Predicate<Type> isSum = t -> t instanceof Type.Ref(TypeSymbol.AtModule at)
                && kinds.isSum(at.key());
        List<Type> named = types.stream().filter(isSum).toList();
        return !named.isEmpty() ? named : types.stream().filter(Type.Union.class::isInstance)
                .flatMap(t -> ((Type.Union) t).members().stream()).<Type>map(Type::ref).distinct()
                .filter(isSum)
                .filter(t -> TypeOps.assignable(types.getFirst(), t, kinds, sums)).toList();
    }

    /** What {@code types}, each of which may stand as any other, are one type as. */
    private static Type ofOneCaseSet(List<Type> types, DeclarationKinds kinds, SumCases sums) {
        List<Type> named = sumsNamedAmong(types, kinds, sums);
        return named.size() == 1 ? named.getFirst()
                : TypeOps.caseSetType(new LinkedHashSet<>(
                        AtomSpace.subjectAtoms(types.getFirst(), kinds, sums)));
    }

    /** What the types held at one position come to, or null where that is none. It is {@code turned}
     *  where what holds them is a function that takes them: what stands as such a function takes as
     *  much as it does or more, where at any other position it holds as much or less. */
    interface AtAPosition {
        Type come(List<Type> held, boolean turned);
    }

    /** {@code types} as one type, each position of it what {@code come} answers of what they hold
     *  there, or null where they are not of one shape or that answers null at one of them. */
    static Type atEachPosition(List<Type> types, AtAPosition come) {
        Type first = types.getFirst();
        if (!types.stream().allMatch(each -> Type.ofOneShape(first, each))) {
            return null;
        }
        List<List<Type>> held = children(types);
        List<Type> each = new ArrayList<>();
        for (int i = 0; i < held.getFirst().size(); i++) {
            Type at = come.come(at(held, i),
                    first instanceof Type.FnOf function && i < function.params().size());
            if (at == null) {
                return null;
            }
            each.add(at);
        }
        var next = each.iterator();
        return Type.mapChildren(first, _ -> next.next());
    }

    /** What {@code types} come to where none of them says what a value is: that something was
     *  already refused, then that no value arrives, then that nothing is held yet. */
    private static Type ofNoValue(List<Type> types) {
        return types.contains(Type.ERRONEOUS) ? Type.ERRONEOUS
                : types.contains(Type.NEVER) ? Type.NEVER : Type.NOTHING;
    }
}
