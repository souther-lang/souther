package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * What several places say one variable is, with the type they come to together
 * ({@link OneTypeForAVariable}). That type does not say which places it came from, so each is kept
 * for when one more is found to say something, and which were met first decides nothing.
 *
 * @param each what each place says
 * @param type what they come to, or null where nothing is said or they do not go together
 */
record TypesSaid(Set<Type> each, Type type) {

    static final TypesSaid NOTHING = new TypesSaid(Set.of(), null);

    TypesSaid {
        each = Collections.unmodifiableSet(new LinkedHashSet<>(each));
    }

    /** What one place says, null being nothing. */
    static TypesSaid only(Type type) {
        return type == null ? NOTHING : new TypesSaid(Set.of(type), type);
    }

    /** What {@code each} place says, {@code taken} being whether it is what a place takes the
     *  variable as and not a value of it. */
    static TypesSaid of(Set<Type> each, boolean taken, DeclarationKinds kinds, SumCases sums) {
        if (each.size() < 2) {
            return each.isEmpty() ? NOTHING : only(each.iterator().next());
        }
        List<OneTypeForAVariable.Reading> readings = each.stream()
                .map(type -> new OneTypeForAVariable.Reading(type, taken, 0)).toList();
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(readings, kinds, sums);
        return new TypesSaid(each, answer.disagrees() == null ? answer.type() : null);
    }

    /** This and what {@code other} places say. */
    TypesSaid and(TypesSaid other, boolean taken, DeclarationKinds kinds, SumCases sums) {
        if (each.containsAll(other.each)) {
            return this;
        }
        Set<Type> all = new LinkedHashSet<>(each);
        all.addAll(other.each);
        return of(all, taken, kinds, sums);
    }

    /** This with each type in it as {@code at} answers. */
    TypesSaid map(UnaryOperator<Type> at) {
        Set<Type> mapped = new LinkedHashSet<>();
        each.stream().map(at).filter(Objects::nonNull).forEach(mapped::add);
        return new TypesSaid(mapped, type == null ? null : at.apply(type));
    }
}
