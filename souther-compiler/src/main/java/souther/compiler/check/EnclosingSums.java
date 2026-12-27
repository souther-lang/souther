package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * The sums a case may be taken as where what is said beside it has it be more than that case, and
 * which of several it is.
 *
 * <p>Which one is worked out from what each holds, and from no name: a sum that does not take what
 * was said is none of them, and of those that do it is the one every other takes. Where there is no
 * such one the program has not said which, and none is chosen for it.
 *
 * @param declaredWith the sums declared with a case that list it, none for what is no case
 */
record EnclosingSums(DeclarationKinds kinds, SumCases sums,
                     Function<Type, List<Type>> declaredWith) {

    EnclosingSums {
        Objects.requireNonNull(kinds, "which form each declaration was written in");
        Objects.requireNonNull(sums, "what a value of each sum can be");
    }

    /** For a reader with no declarations to look among. */
    static EnclosingSums none(DeclarationKinds kinds, SumCases sums) {
        return new EnclosingSums(kinds, sums, _ -> List.of());
    }

    /** The sums {@code type} may be taken as, in no order that means anything. */
    List<Type> of(Type type) {
        return type == null ? List.of() : declaredWith.apply(type);
    }

    boolean takes(Type sum, Type answer) {
        return TypeOps.assignable(answer, sum, kinds, sums);
    }

    /** The one of {@code among} every other takes, or null where there is none. */
    Type narrowest(List<Type> among) {
        return narrowest(among, Set.of());
    }

    /** The same, where the program names the ones in {@code named}. Several of the same cases are
     *  those of them it names, or all where it names none, and more than one of those is their
     *  cases under no name ({@link OneTypeForAVariable}). */
    Type narrowest(List<Type> among, Set<Type> named) {
        List<Type> least = among.stream()
                .filter(sum -> among.stream().allMatch(other -> takes(other, sum))).toList();
        List<Type> said = least.stream().filter(named::contains).toList();
        return least.isEmpty() ? null : together(said.isEmpty() ? least : said);
    }

    /** What values of all of {@code types} come to, or null where they come to nothing. */
    Type together(List<Type> types) {
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(types.stream()
                .map(each -> new OneTypeForAVariable.Reading(each, false, 0)).toList(), kinds, sums);
        return answer.disagrees() == null ? answer.type() : null;
    }
}
