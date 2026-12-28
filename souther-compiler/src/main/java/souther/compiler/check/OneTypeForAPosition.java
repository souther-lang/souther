package souther.compiler.check;

import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.IntStream;

/**
 * The one type of the values that may stand at one position: the branches of an {@code if}, the arms
 * of a {@code match}, the elements of a list, what the two sides of a {@code ++} hold.
 *
 * <p>All of them are read together, so which is written first decides nothing. What some of them came
 * to is no type to weigh the rest with: it does not say which of them named it.
 *
 * <p>They are what they {@link TypeOps#join} at. Where that is nothing, the position may state a type
 * that takes each of them. A primitive joins nothing by itself — {@code Int} against {@code Decimal}
 * is a mistake wherever no union was asked for — so a branch answering a value and one answering the
 * reason there is none are settled by the output that was written.
 *
 * <p>Functions join only where they are one type, and otherwise by what the position says they are
 * handed. Each is then a function taking that, and what they answer is what one that applied the one
 * chosen would: any of what each does. Of sums of the same cases each name is kept in the type, since
 * a position this one stands in may hold one more.
 *
 * @param type       the type they agree on, or where they agree on none, what those before the one
 *                   that does not go with them come to
 * @param goTogether how many of them, from the first, agree: all, or those before that one
 */
record OneTypeForAPosition(Type type, int goTogether) {

    /** What {@code types}, of which there is at least one, come to where {@code expected} is taken,
     *  null being nothing. */
    static OneTypeForAPosition of(Type expected, List<Type> types, DeclarationKinds kinds,
                                  SumCases sums) {
        int together = types.size();
        Type type = agreed(expected, types, kinds, sums);
        // Two that part may go together beside a third, so the one that disagrees is the one no
        // other before it makes up for.
        while (type == null) {
            together--;
            type = agreed(expected, types.subList(0, together), kinds, sums);
        }
        return new OneTypeForAPosition(type, together);
    }

    /** The one type all of {@code types} are, or null where they agree on none. */
    private static Type agreed(Type expected, List<Type> types, DeclarationKinds kinds,
                               SumCases sums) {
        if (types.contains(Type.ERRONEOUS)) {
            return Type.ERRONEOUS;
        }
        Type joined = types.getFirst();
        for (int i = 1; i < types.size() && joined != null; i++) {
            joined = TypeOps.join(joined, types.get(i));
        }
        if (joined != null || expected == null) {
            return joined;
        }
        List<Type> values = types.stream().filter(t -> !BottomInfer.answersNoValue(t)).distinct()
                .toList();
        if (expected instanceof Type.Union) {
            if (!values.stream().allMatch(t -> TypeOps.subtypeOf(t, expected))) {
                return null;
            }
            Set<TypeSymbol> names = new LinkedHashSet<>();
            values.forEach(t -> names.addAll(TypeOps.namesOf(t)));
            return TypeOps.caseSetType(names);
        }
        // What the functions answer is asked first: the position may be one a type is only tried at,
        // and would hide a name one of them answers.
        Type function = expected instanceof Type.FnOf handed
                ? ofFunctions(handed, values, kinds, sums) : null;
        return function != null ? function
                : !Type.mentions(expected, t -> t instanceof Type.Open)
                        && values.stream().allMatch(t ->
                                TypeOps.assignable(t, expected, kinds, sums)) ? expected : null;
    }

    /** {@code values} as one function where {@code handed} says what it is given, or null where they
     *  are none. */
    private static Type ofFunctions(Type.FnOf handed, List<Type> values, DeclarationKinds kinds,
                                    SumCases sums) {
        if (!values.stream().allMatch(t -> Type.ofOneShape(handed, t))) {
            return null;
        }
        List<Type.FnOf> functions = values.stream().map(Type.FnOf.class::cast).toList();
        List<Type> takes = functions.getFirst().params();
        if (!functions.stream().allMatch(each -> each.params().equals(takes))) {
            boolean takeIt = functions.stream().allMatch(each -> IntStream
                    .range(0, takes.size()).allMatch(i -> isKnown(handed.params().get(i))
                            && TypeOps.assignable(handed.params().get(i), each.params().get(i),
                                    kinds, sums)));
            return takeIt ? answering(handed.params(), functions, kinds, sums) : null;
        }
        return answering(takes, functions, kinds, sums);
    }

    private static boolean isKnown(Type type) {
        return !BottomInfer.answersNoValue(type)
                && !Type.mentions(type, t -> t instanceof Type.Open);
    }

    /** The function taking {@code takes} that answers what any of {@code functions} may, or null
     *  where there is none. */
    private static Type answering(List<Type> takes, List<Type.FnOf> functions,
                                  DeclarationKinds kinds, SumCases sums) {
        Type answer = functions.getFirst().result();
        for (int i = 1; i < functions.size() && answer != null; i++) {
            answer = either(answer, functions.get(i).result(), kinds, sums);
        }
        return answer == null ? null : Type.fn(takes, answer);
    }

    /** What is {@code one} or {@code other}, or null where that is of no type: what they
     *  {@link TypeOps#join} at, a function they answer taking what {@link #both} of them take. A
     *  case beside a sum it is of says nothing more, so this is the same whichever two of several
     *  are taken first. */
    private static Type either(Type one, Type other, DeclarationKinds kinds, SumCases sums) {
        if (one instanceof Type.FnOf first && other instanceof Type.FnOf second
                && Type.ofOneShape(first, second)) {
            return function(first, second,
                    (here, there) -> both(here, there, kinds, sums),
                    (here, there) -> either(here, there, kinds, sums));
        }
        if (Type.ofOneShape(one, other)) {
            return Type.zipped(one, other, (a, b) -> either(a, b, kinds, sums));
        }
        Type joined = TypeOps.join(one, other);
        return joined instanceof Type.Union(Set<TypeSymbol> names)
                ? underTheWidestOf(names, kinds, sums) : joined;
    }

    /** What is {@code one} and {@code other} at once, or null where nothing is: of two sums the
     *  cases they share, under the names that have just those. It is what they share and not the
     *  narrower of the two, which there is not always one of, so this too is the same whichever two
     *  of several are taken first. */
    private static Type both(Type one, Type other, DeclarationKinds kinds, SumCases sums) {
        if (one.equals(other)) {
            return one;
        }
        if (one instanceof Type.FnOf first && other instanceof Type.FnOf second
                && Type.ofOneShape(first, second)) {
            return function(first, second,
                    (here, there) -> either(here, there, kinds, sums),
                    (here, there) -> both(here, there, kinds, sums));
        }
        if (Type.ofOneShape(one, other)) {
            return Type.zipped(one, other, (a, b) -> both(a, b, kinds, sums));
        }
        if (!TypeOps.isDataLike(one) || !TypeOps.isDataLike(other)) {
            return null;
        }
        Set<TypeSymbol> here = new LinkedHashSet<>(AtomSpace.subjectAtoms(one, kinds, sums));
        Set<TypeSymbol> there = new LinkedHashSet<>(AtomSpace.subjectAtoms(other, kinds, sums));
        if (here.equals(there)) {
            return either(one, other, kinds, sums);
        }
        Set<TypeSymbol> shared = new LinkedHashSet<>(here);
        shared.retainAll(there);
        return shared.isEmpty() ? null : shared.equals(here) ? one : shared.equals(there) ? other
                : TypeOps.caseSetType(shared);
    }

    /** The function that takes what {@code takes} answers of each two parameters and answers what
     *  {@code answers} does of the two results, or null where either answers nothing. */
    private static Type function(Type.FnOf one, Type.FnOf other, BinaryOperator<Type> takes,
                                 BinaryOperator<Type> answers) {
        List<Type> params = new ArrayList<>();
        for (int i = 0; i < one.params().size(); i++) {
            params.add(takes.apply(one.params().get(i), other.params().get(i)));
        }
        Type answer = answers.apply(one.result(), other.result());
        return (answer == null || params.contains(null)) ? null : Type.fn(params, answer);
    }

    /** The type of {@code names}, less each naming a part of what another does. */
    private static Type underTheWidestOf(Set<TypeSymbol> names, DeclarationKinds kinds,
                                         SumCases sums) {
        Set<TypeSymbol> kept = new LinkedHashSet<>(names);
        kept.removeIf(name -> names.stream().anyMatch(sum ->
                TypeOps.assignable(Type.ref(name), Type.ref(sum), kinds, sums)
                        && !TypeOps.assignable(Type.ref(sum), Type.ref(name), kinds, sums)));
        return TypeOps.caseSetType(kept);
    }
}
