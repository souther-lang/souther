package souther.compiler.check;

import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Predicate;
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
        if (types.contains(Type.ERRONEOUS)) {
            return new OneTypeForAPosition(Type.ERRONEOUS, types.size());
        }
        // Each way of being one type is lost for good at the first of them that is not of it, so one
        // walk says both how far it goes and what those are. The way that goes farthest is theirs.
        OneTypeForAPosition joined = joined(types);
        if (joined.goTogether == types.size() || expected == null) {
            return joined;
        }
        if (expected instanceof Type.Union) {
            return joined.or(namedIn(expected, types));
        }
        // What the functions answer is asked first: the position may be one a type is only tried at,
        // and would hide a name one of them answers.
        OneTypeForAPosition functions = expected instanceof Type.FnOf handed
                ? joined.or(functions(handed, types, kinds, sums)) : joined;
        return Type.mentions(expected, t -> t instanceof Type.Open) ? functions
                : functions.or(new OneTypeForAPosition(expected, leading(types, t ->
                        TypeOps.assignable(t, expected, kinds, sums))));
    }

    /** This, or {@code other} where that goes farther. */
    private OneTypeForAPosition or(OneTypeForAPosition other) {
        return other.goTogether > goTogether ? other : this;
    }

    /** How many of {@code types}, from the first, are {@code each} or say nothing of a value. */
    private static int leading(List<Type> types, Predicate<Type> each) {
        int leading = 0;
        while (leading < types.size() && (BottomInfer.answersNoValue(types.get(leading))
                || each.test(types.get(leading)))) {
            leading++;
        }
        return leading;
    }

    private static OneTypeForAPosition joined(List<Type> types) {
        Type joined = types.getFirst();
        for (int i = 1; i < types.size(); i++) {
            Type with = TypeOps.join(joined, types.get(i));
            if (with == null) {
                return new OneTypeForAPosition(joined, i);
            }
            joined = with;
        }
        return new OneTypeForAPosition(joined, types.size());
    }

    /** {@code types} as the names they have of those {@code union} does. */
    private static OneTypeForAPosition namedIn(Type union, List<Type> types) {
        Set<TypeSymbol> names = new LinkedHashSet<>();
        int leading = leading(types, t -> {
            boolean named = TypeOps.subtypeOf(t, union);
            if (named) {
                names.addAll(TypeOps.namesOf(t));
            }
            return named;
        });
        return new OneTypeForAPosition(names.isEmpty() ? union : TypeOps.caseSetType(names),
                leading);
    }

    /** {@code types} as one function where {@code handed} says what it is given: of what all of them
     *  take where that is one type, and otherwise of what each is handed. It answers what any of
     *  them may. */
    private static OneTypeForAPosition functions(Type.FnOf handed, List<Type> types,
                                                 DeclarationKinds kinds, SumCases sums) {
        Predicate<Type.FnOf> takesWhatIsHanded = each -> IntStream
                .range(0, handed.params().size()).allMatch(i -> isKnown(handed.params().get(i))
                        && TypeOps.assignable(handed.params().get(i), each.params().get(i), kinds,
                                sums));
        Type.FnOf so = null;
        for (int i = 0; i < types.size(); i++) {
            if (BottomInfer.answersNoValue(types.get(i))) {
                continue;
            }
            Type.FnOf with = !Type.ofOneShape(handed, types.get(i)) ? null
                    : beside(so, (Type.FnOf) types.get(i), handed, takesWhatIsHanded, kinds, sums);
            if (with == null) {
                return new OneTypeForAPosition(so == null ? handed : so, i);
            }
            so = with;
        }
        return new OneTypeForAPosition(so == null ? handed : so, types.size());
    }

    /** The function {@code so} is with {@code each} beside it, null being none so far, or null where
     *  they are none. */
    private static Type.FnOf beside(Type.FnOf so, Type.FnOf each, Type.FnOf handed,
                                    Predicate<Type.FnOf> takesWhatIsHanded, DeclarationKinds kinds,
                                    SumCases sums) {
        if (so == null || so.equals(each)) {
            return each;
        }
        boolean alike = so.params().equals(each.params());
        if (!alike && !(takesWhatIsHanded.test(so) && takesWhatIsHanded.test(each))) {
            return null;
        }
        Type answer = either(so.result(), each.result(), kinds, sums);
        return answer == null ? null : new Type.FnOf(alike ? so.params() : handed.params(), answer);
    }

    private static boolean isKnown(Type type) {
        return !BottomInfer.answersNoValue(type)
                && !Type.mentions(type, t -> t instanceof Type.Open);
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
