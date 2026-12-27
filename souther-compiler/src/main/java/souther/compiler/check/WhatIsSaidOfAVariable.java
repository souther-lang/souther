package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.List;

/**
 * What an application has read of one of its variables, and the type that comes to.
 *
 * <p>A variable is undecided, decided, or decided in part: {@code []} says it is a list and not of
 * what. Which of them it is is read off the type and never off there being one, position by
 * position, so a value that said nothing at a position leaves it to whatever is read next, and one
 * that did say is not moved there ({@link #stand}).
 *
 * <p>Every reading is kept, and each decision is made from all of them. The type decided does not
 * say what decided it: the cases two sums share may be the type of a value written so, which a sum
 * beside it names, or what is left of two names, which no reading after them chooses between.
 */
final class WhatIsSaidOfAVariable {

    /** The argument of a reading weighed before, whose place is no longer in hand. */
    static final int EARLIER = -1;

    private final List<OneTypeForAVariable.Reading> said = new ArrayList<>();
    /** What the position the application stands in takes the variable as, or null. */
    private final Type expected;
    private Type stands;
    private Type type;

    private WhatIsSaidOfAVariable(Type expected, Type stands) {
        this.expected = expected;
        this.stands = stands;
        this.type = stands;
        if (stands != null) {
            said.add(new OneTypeForAVariable.Reading(stands, false, EARLIER));
        }
    }

    /** One the position the application stands in takes as {@code expected}, null being nothing. */
    static WhatIsSaidOfAVariable expectedAs(Type expected) {
        return new WhatIsSaidOfAVariable(expected, expected);
    }

    /** One already standing at {@code stands}, null being nothing. */
    static WhatIsSaidOfAVariable standingAt(Type stands) {
        return new WhatIsSaidOfAVariable(null, stands);
    }

    /** What the variable is, or null where nothing has been said of it. */
    Type type() {
        return type;
    }

    /**
     * Weighs {@code now} with everything said before. Where they do not go together, what is kept is
     * what was said before the one that parts from the rest, and so is what the variable is; that one
     * is written at the place of its argument in {@code fits}.
     */
    void weigh(List<OneTypeForAVariable.Reading> now, DeclarationKinds kinds, SumCases sums,
               Fit[] fits) {
        List<OneTypeForAVariable.Reading> all = with(now);
        if (all.size() == said.size()) {
            return;
        }
        // What was said before goes together, so the one that parts is never among it.
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(all, kinds, sums);
        if (answer.disagrees() != null) {
            fits[all.get(answer.goTogether()).argument()] = answer.disagrees();
        }
        keep(all.subList(said.size(), answer.goTogether()));
        type = OneTypeForAVariable.completed(stands, answer.type());
    }

    /**
     * Reads what functions that are given this variable answer it by, writing at the place of each
     * of {@code answers} in {@code fits} what it does not go with. What such a function answers is
     * handed to it again as the variable, so it is a value of it as much as the one it began with,
     * and the variable is what they come to together: a fold's accumulator is its seed and what its
     * step answers.
     *
     * <p>Where they come to no type any of them names, it is the narrowest of the {@code enclosing}
     * sums of what the variable is so far that takes them all. Where the position the application
     * stands in takes what they come to, the variable is what that position says.
     */
    void grow(List<Type> answers, EnclosingSums enclosing, Fit[] fits) {
        if (type != null && answers.stream().allMatch(type::equals)) {
            return;
        }
        List<OneTypeForAVariable.Reading> answered = new ArrayList<>();
        for (int i = 0; i < answers.size(); i++) {
            answered.add(new OneTypeForAVariable.Reading(answers.get(i), false, i));
        }
        List<OneTypeForAVariable.Reading> all = with(answered);
        OneTypeForAVariable.Answer together =
                OneTypeForAVariable.of(all, enclosing.kinds(), enclosing.sums());
        Type come = together.type();
        if (together.disagrees() != null) {
            come = enclosing.narrowest(enclosing.of(type).stream()
                    .filter(sum -> answers.stream().allMatch(each -> enclosing.takes(sum, each)))
                    .toList());
            if (come == null) {
                fits[all.get(together.goTogether()).argument()] = together.disagrees();
                return;
            }
            all.add(new OneTypeForAVariable.Reading(come, false, EARLIER));
        }
        keep(all.subList(said.size(), all.size()));
        type = OneTypeForAVariable.expectedAs(expected, come, enclosing.kinds(),
                enclosing.sums());
        if (stands != null) {
            stands = type;
        }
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

    private void keep(List<OneTypeForAVariable.Reading> readings) {
        for (OneTypeForAVariable.Reading reading : List.copyOf(readings)) {
            said.add(earlier(reading));
        }
    }

    /** Says that something is bound at what the variable is so far, which no later reading moves. */
    void stand() {
        stands = type;
    }

    private static OneTypeForAVariable.Reading earlier(OneTypeForAVariable.Reading reading) {
        return new OneTypeForAVariable.Reading(reading.type(), reading.taken(), EARLIER);
    }
}
