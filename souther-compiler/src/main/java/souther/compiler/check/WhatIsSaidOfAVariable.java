package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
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
 * @param expected what the position the application stands in takes the variable as, or null
 * @param named    whether that position names what the variable grows to
 * @param stands   what something is bound at, or null
 * @param type     what the variable is, or null where nothing has been said of it
 * @param fillings how often what was open of it was filled with something open again, or null where
 *                 nothing has been said of it
 */
record WhatIsSaidOfAVariable(List<OneTypeForAVariable.Reading> said, Type expected, boolean named,
                             Type stands, Type type, Fillings fillings) {

    /** The argument of a reading weighed before, whose place is no longer in hand. */
    static final int EARLIER = -1;

    WhatIsSaidOfAVariable {
        said = List.copyOf(said);
    }

    /** One already standing at {@code stands}, null being nothing, that the position the application
     *  stands in takes as {@code expected}, null again being nothing. */
    static WhatIsSaidOfAVariable standingAt(Type stands, Type expected) {
        return new WhatIsSaidOfAVariable(stands == null ? List.of() : List.of(earlier(stands)),
                expected, false, stands, stands, Fillings.since(stands));
    }

    /** This, reached by reading again what began with {@code before}, null being nothing. */
    WhatIsSaidOfAVariable following(WhatIsSaidOfAVariable before) {
        return (before == null || before.fillings == null) ? this
                : new WhatIsSaidOfAVariable(said, expected, named, stands, type,
                        before.fillings.and(before.type, type));
    }

    /** This with each type in it as {@code at} answers. */
    WhatIsSaidOfAVariable map(UnaryOperator<Type> at) {
        UnaryOperator<Type> each = held -> held == null ? null : at.apply(held);
        return new WhatIsSaidOfAVariable(said.stream().map(reading ->
                new OneTypeForAVariable.Reading(at.apply(reading.type()), reading.taken(),
                        reading.argument())).toList(), each.apply(expected), named,
                each.apply(stands), each.apply(type),
                fillings == null ? null : fillings.map(each));
    }

    /**
     * This with the variable having come to {@code now} by {@code all}, what is kept of them being
     * {@code kept}. Where they are said {@code again} by functions that answered before and that has
     * no end ({@link Fillings}), this is as it was, and the one of {@code all} that has it go on is
     * written at its place in {@code fits}.
     */
    private WhatIsSaidOfAVariable cameTo(Type now, List<OneTypeForAVariable.Reading> all,
                                         List<OneTypeForAVariable.Reading> kept, boolean named,
                                         Type stands, boolean again, Fit[] fits) {
        if (!again || type == null || BottomInfer.answersNoValue(type)) {
            return new WhatIsSaidOfAVariable(kept, expected, named, stands, now,
                    Fillings.since(now));
        }
        if (fillings.haveNoEnd(type, now)) {
            all.stream().filter(each -> each.argument() != EARLIER
                            && Fillings.fills(type, each.type())).findFirst()
                    .ifPresent(each -> fits[each.argument()] =
                            new Fit.Disagrees(type, each.type()));
            return this;
        }
        return new WhatIsSaidOfAVariable(kept, expected, named, stands, now,
                fillings.and(type, now));
    }

    /**
     * How often what was open of a variable was filled with something open again, by functions
     * answering again.
     *
     * <p>A function handed what it answers inside something more, as {@code x -> [ x ]} is where the
     * two are one variable, is of no type: each reading of it fills what was left open with something
     * open again. Once every function has answered, all they put into the variable themselves is in
     * {@code first}, and what is still open there is filled only from other positions of it. Where
     * there is a type, no position is filled from itself, by way of others or not. So at each filling
     * some position is filled for the last time, and the one after {@code times} of them finds that
     * many positions filled and staying as they are. What the variable is at any other position moves
     * up among types of one shape, which ends of itself.
     *
     * @param first what the variable was when all that answers it had
     * @param times how many fillings there were since
     */
    record Fillings(Type first, int times) {

        /** None since the variable was {@code first}, null being nothing. */
        private static Fillings since(Type first) {
            return first == null ? null : new Fillings(first, 0);
        }

        private Fillings map(UnaryOperator<Type> at) {
            return new Fillings(at.apply(first), times);
        }

        /** These and the variable coming from {@code before} to {@code now}. */
        private Fillings and(Type before, Type now) {
            return fills(before, now) ? new Fillings(first, times + 1) : this;
        }

        /** Whether the variable coming from {@code before} to {@code now} shows it to have no type. */
        private boolean haveNoEnd(Type before, Type now) {
            return fills(before, now) && staying(first, before, now) < times;
        }

        /** How many positions open in {@code first} were filled in {@code before} and are not
         *  filled further in {@code now}. */
        private static int staying(Type first, Type before, Type now) {
            if (first instanceof Type.Nothing) {
                return (before instanceof Type.Nothing || fills(before, now)) ? 0 : 1;
            }
            if (!Type.ofOneShape(first, before) || !Type.ofOneShape(before, now)) {
                return 0;
            }
            List<Type> held = new ArrayList<>();
            Type.forEachChild(before, held::add);
            List<Type> holds = new ArrayList<>();
            Type.forEachChild(now, holds::add);
            int[] at = {0, 0};
            Type.forEachChild(first, child -> {
                at[1] += staying(child, held.get(at[0]), holds.get(at[0]));
                at[0]++;
            });
            return at[1];
        }

        /** Whether {@code now} has something open inside a type where {@code before} is open. */
        private static boolean fills(Type before, Type now) {
            if (before instanceof Type.Nothing) {
                return now instanceof Type.Compound
                        && Type.mentions(now, each -> each instanceof Type.Nothing);
            }
            return Type.ofOneShape(before, now) && !Type.everyPaired(before, now,
                    (one, other) -> !fills(one, other));
        }
    }

    /**
     * Weighs {@code now} with everything said before. Where they do not go together, what is kept is
     * what was said before the one that parts from the rest, and so is what the variable is; that one
     * is written at the place of its argument in {@code fits}. Values that part and are each what the
     * position takes are values of what it takes. {@code again} is whether all of them are said by
     * functions that answered before.
     */
    WhatIsSaidOfAVariable weigh(List<OneTypeForAVariable.Reading> now, DeclarationKinds kinds,
                                SumCases sums, boolean again, Fit[] fits) {
        List<OneTypeForAVariable.Reading> all = with(now);
        if (all.size() == said.size()) {
            return this;
        }
        // What was said before goes together, so the one that parts is never among it.
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(all, kinds, sums);
        if (answer.disagrees() != null && expected != null && all.stream().allMatch(each ->
                !each.taken() && TypeOps.assignable(each.type(), expected, kinds, sums))) {
            return cameTo(OneTypeForAVariable.completed(stands, expected), all, kept(all, expected),
                    named, stands, again, fits);
        }
        if (answer.disagrees() != null) {
            fits[all.get(answer.goTogether()).argument()] = answer.disagrees();
        }
        return cameTo(OneTypeForAVariable.completed(stands, answer.type()), all,
                kept(all.subList(0, answer.goTogether()), null), named, stands, again, fits);
    }

    /** This with the position the application stands in naming it: what that position says wherever
     *  that takes what the values came to. */
    WhatIsSaidOfAVariable named(DeclarationKinds kinds, SumCases sums) {
        if (expected == null) {
            return this;
        }
        Type now = type == null ? expected
                : OneTypeForAVariable.expectedAs(expected, type, kinds, sums);
        return now.equals(type)
                ? new WhatIsSaidOfAVariable(said, expected, true, stands, type, fillings)
                : new WhatIsSaidOfAVariable(kept(said, now), expected, true, now, now,
                        Fillings.since(now));
    }

    /**
     * Reads what functions that are given this variable answer it by, writing at the place of each
     * of {@code answered} in {@code fits} what it does not go with. What such a function answers is
     * handed to it again as the variable, so it is a value of it as much as the one it began with,
     * and the variable is what they come to together: a fold's accumulator is its seed and what its
     * step answers.
     *
     * <p>Where they come to no type any of them names, it is the one {@code which} answers of the
     * {@code enclosing} sums of what the variable is so far that take them all, null being none.
     * Where the position the application stands in names it and takes what they come to, the variable
     * is what that position says. {@code again} is whether all of them answered before.
     */
    WhatIsSaidOfAVariable grow(List<OneTypeForAVariable.Reading> answered, EnclosingSums enclosing,
                               Function<List<Type>, Type> which, boolean again, Fit[] fits) {
        if (type != null && answered.stream().allMatch(each -> each.type().equals(type))) {
            return this;
        }
        List<OneTypeForAVariable.Reading> all = with(answered);
        OneTypeForAVariable.Answer together =
                OneTypeForAVariable.of(all, enclosing.kinds(), enclosing.sums());
        Type come = together.type();
        if (together.disagrees() != null) {
            come = which.apply(enclosing.of(type).stream()
                    .filter(sum -> answered.stream().allMatch(each -> each.taken()
                            ? enclosing.takes(each.type(), sum)
                            : enclosing.takes(sum, each.type())))
                    .toList());
            if (come == null) {
                fits[all.get(together.goTogether()).argument()] = together.disagrees();
                return this;
            }
        }
        Type now = named ? OneTypeForAVariable.expectedAs(expected, come, enclosing.kinds(),
                enclosing.sums()) : come;
        return cameTo(now, all, kept(all, together.disagrees() == null ? null : come), named,
                stands == null ? null : now, again, fits);
    }

    /** This with something bound at what the variable is so far, which no later reading moves. */
    WhatIsSaidOfAVariable standing() {
        return new WhatIsSaidOfAVariable(said, expected, named, type, type, fillings);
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
