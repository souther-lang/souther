package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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

    /** The one of {@code among} every other takes, or null where there is none. Several of the same
     *  cases are those cases under no name ({@link OneTypeForAVariable}). */
    Type narrowest(List<Type> among) {
        List<OneTypeForAVariable.Reading> least = new ArrayList<>();
        for (Type sum : among) {
            if (among.stream().allMatch(other -> takes(other, sum))) {
                least.add(new OneTypeForAVariable.Reading(sum, false, least.size()));
            }
        }
        return least.isEmpty() ? null : OneTypeForAVariable.of(least, kinds, sums).type();
    }
}
