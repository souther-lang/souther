package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * What an application has read of one of its variables, and the type that comes to.
 *
 * <p>A variable is undecided, decided, or decided in part: {@code []} says it is a list and not of
 * what. Which of them it is is read off the type and never off there being one, position by
 * position, so a value that said nothing at a position leaves it to whatever is read next, and one
 * that did say is not moved there ({@link #standing}).
 *
 * <p>Every reading is kept, and each decision is made from all of them. The type decided does not
 * say what decided it: the cases two sums share may be the type of a value written so, which a sum
 * beside it names, or what is left of two names, which no reading after them chooses between.
 *
 * <p>Nothing here is written over. Reading more answers another of these, so what was said before a
 * reading that is only tried is still in hand after it.
 *
 * @param said     every reading so far
 * @param expected what the position the application stands in takes the variable as
 * @param named    whether that position names what the variable grows to
 * @param stands   what something is bound at
 * @param type     what the variable is, or null where nothing has been said of it
 */
record WhatIsSaidOfAVariable(List<OneTypeForAVariable.Reading> said, TypesSaid expected,
                             boolean named, TypesSaid stands, Type type) {

    /** The argument of a reading weighed before, whose place is no longer in hand. */
    static final int EARLIER = -1;

    WhatIsSaidOfAVariable {
        said = List.copyOf(said);
    }

    /** One already standing at {@code stands}, null being nothing, that the position the application
     *  stands in takes as {@code expected}. */
    static WhatIsSaidOfAVariable standingAt(Type stands, TypesSaid expected) {
        return new WhatIsSaidOfAVariable(stands == null ? List.of() : List.of(earlier(stands)),
                expected, false, TypesSaid.only(stands), stands);
    }

    /** This with each type in it as {@code at} answers. */
    WhatIsSaidOfAVariable map(UnaryOperator<Type> at) {
        return new WhatIsSaidOfAVariable(said.stream().map(reading ->
                new OneTypeForAVariable.Reading(at.apply(reading.type()), reading.taken(),
                        reading.argument())).toList(), expected.map(at), named, stands.map(at),
                type == null ? null : at.apply(type));
    }

    /** This with nothing read of the variable yet, and what is taken and bound as it was. */
    WhatIsSaidOfAVariable unread() {
        return new WhatIsSaidOfAVariable(List.of(), expected, named, stands, null);
    }

    /**
     * This where {@code other} is of the same variable: what is taken and bound is what either says.
     * What two positions take it as together is what both take, and what two things are bound at is
     * what both may stand as. Where there is no such type, they say nothing of it, and each is held
     * to what the variable is.
     */
    WhatIsSaidOfAVariable beside(WhatIsSaidOfAVariable other, DeclarationKinds kinds,
                                 SumCases sums) {
        return new WhatIsSaidOfAVariable(said, expected.and(other.expected, true, kinds, sums),
                named || other.named, stands.and(other.stands, false, kinds, sums), type);
    }

    /**
     * Weighs {@code now} with everything said before. Where they do not go together, what is kept is
     * what was said before the one that parts from the rest, and so is what the variable is; that one
     * is written at the place of its argument in {@code fits}. Values that part and are each what the
     * position takes are values of what it takes.
     */
    WhatIsSaidOfAVariable weigh(List<OneTypeForAVariable.Reading> now, DeclarationKinds kinds,
                                SumCases sums, Fit[] fits) {
        List<OneTypeForAVariable.Reading> all = with(now);
        if (all.size() == said.size()) {
            return this;
        }
        // What was said before goes together, so the one that parts is never among it.
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(all, kinds, sums);
        Type position = expected.type();
        if (answer.disagrees() != null && position != null && all.stream().allMatch(each ->
                !each.taken() && TypeOps.assignable(each.type(), position, kinds, sums))) {
            return new WhatIsSaidOfAVariable(kept(all, position), expected, named, stands,
                    OneTypeForAVariable.completed(stands.type(), position));
        }
        if (answer.disagrees() != null) {
            fits[all.get(answer.goTogether()).argument()] = answer.disagrees();
        }
        return new WhatIsSaidOfAVariable(kept(all.subList(0, answer.goTogether()), null), expected,
                named, stands, OneTypeForAVariable.completed(stands.type(), answer.type()));
    }

    /** This with the position the application stands in naming it: what that position says wherever
     *  that takes what the values came to. */
    WhatIsSaidOfAVariable named(DeclarationKinds kinds, SumCases sums) {
        Type position = expected.type();
        if (position == null) {
            return this;
        }
        Type now = type == null ? position
                : OneTypeForAVariable.expectedAs(position, type, kinds, sums);
        return now.equals(type)
                ? new WhatIsSaidOfAVariable(said, expected, true, stands, type)
                : new WhatIsSaidOfAVariable(kept(said, now), expected, true, TypesSaid.only(now),
                        now);
    }

    /**
     * Reads what functions that are given this variable answer it by, writing at the place of each
     * of {@code answered} in {@code fits} what it does not go with. What such a function answers is
     * handed to it again as the variable, so it is a value of it as much as the one it began with,
     * and the variable is what they come to together: a fold's accumulator is its seed and what its
     * step answers.
     *
     * <p>Where they come to no type any of them names, it is what the variable is so far if that
     * takes them all, as what a function says it takes may, and otherwise the one {@code which}
     * answers of the {@code enclosing} sums of that which take them all, null being none.
     * Where the position the application stands in names it and takes what they come to, the variable
     * is what that position says.
     */
    WhatIsSaidOfAVariable grow(List<OneTypeForAVariable.Reading> answered, EnclosingSums enclosing,
                               Function<List<Type>, Type> which, Fit[] fits) {
        if (type != null && answered.stream().allMatch(each -> each.type().equals(type))) {
            return this;
        }
        List<OneTypeForAVariable.Reading> all = with(answered);
        OneTypeForAVariable.Answer together =
                OneTypeForAVariable.of(all, enclosing.kinds(), enclosing.sums());
        Type come = together.type();
        if (together.disagrees() != null) {
            Predicate<Type> takesThemAll = sum -> answered.stream().allMatch(each -> each.taken()
                    ? enclosing.takes(each.type(), sum) : enclosing.takes(sum, each.type()));
            come = (type != null && takesThemAll.test(type)) ? type
                    : which.apply(enclosing.of(type).stream().filter(takesThemAll).toList());
            if (come == null) {
                fits[all.get(together.goTogether()).argument()] = together.disagrees();
                return this;
            }
        }
        Type now = named ? OneTypeForAVariable.expectedAs(expected.type(), come, enclosing.kinds(),
                enclosing.sums()) : come;
        return new WhatIsSaidOfAVariable(kept(all, together.disagrees() == null ? null : come),
                expected, named, stands.type() == null ? stands : TypesSaid.only(now), now);
    }

    /** This with something bound at what the variable is so far, which no later reading moves. */
    WhatIsSaidOfAVariable standing() {
        return new WhatIsSaidOfAVariable(said, expected, named, TypesSaid.only(type), type);
    }

    /** What every place that takes the variable takes, or null where none does or there is nothing
     *  they all take. */
    Type takenAs(DeclarationKinds kinds, SumCases sums) {
        Set<Type> taken = new LinkedHashSet<>();
        said.stream().filter(OneTypeForAVariable.Reading::taken)
                .forEach(reading -> taken.add(reading.type()));
        return TypesSaid.of(taken, true, kinds, sums).type();
    }

    /** What was said before, and those of {@code now} that were not said then. */
    private List<OneTypeForAVariable.Reading> with(List<OneTypeForAVariable.Reading> now) {
        List<OneTypeForAVariable.Reading> all = new ArrayList<>(said);
        for (OneTypeForAVariable.Reading reading : now) {
            // A body applying one function many times says the same of a variable each time.
            if (!said.contains(earlier(reading))) {
                all.add(reading);
            }
        }
        return all;
    }

    /** {@code readings} as ones weighed before, and one of {@code beside} where that is not null. */
    private static List<OneTypeForAVariable.Reading> kept(
            List<OneTypeForAVariable.Reading> readings, Type beside) {
        List<OneTypeForAVariable.Reading> kept = new ArrayList<>();
        readings.forEach(reading -> kept.add(earlier(reading)));
        if (beside != null) {
            kept.add(earlier(beside));
        }
        return Collections.unmodifiableList(kept);
    }

    private static OneTypeForAVariable.Reading earlier(Type type) {
        return new OneTypeForAVariable.Reading(type, false, EARLIER);
    }

    private static OneTypeForAVariable.Reading earlier(OneTypeForAVariable.Reading reading) {
        return new OneTypeForAVariable.Reading(reading.type(), reading.taken(), EARLIER);
    }
}
