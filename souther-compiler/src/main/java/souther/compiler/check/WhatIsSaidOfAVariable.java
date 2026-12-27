package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * What an application has read of one of its variables, and the type that comes to.
 *
 * <p>A variable is undecided, decided, or decided in part: {@code []} says it is a list and not of
 * what. Which of them it is is read off the type and never off there being one, position by
 * position, so a value that said nothing at a position leaves it to whatever is read next, and one
 * that did say is not moved there ({@link #stand}).
 */
final class WhatIsSaidOfAVariable {

    /** The argument of a reading weighed before, whose place is no longer in hand. */
    static final int EARLIER = -1;

    private final List<OneTypeForAVariable.Reading> said = new ArrayList<>();
    private Type stands;
    private Type type;

    WhatIsSaidOfAVariable() {
    }

    /** A variable already standing at {@code stands}, of which nothing more has been read. */
    WhatIsSaidOfAVariable(Type stands) {
        this.stands = stands;
        this.type = stands;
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
        List<OneTypeForAVariable.Reading> all = new ArrayList<>(said);
        for (OneTypeForAVariable.Reading reading : now) {
            // A body applying one function many times says the same of a variable each time.
            if (!said.contains(earlier(reading))) {
                all.add(reading);
            }
        }
        if (all.size() == said.size()) {
            return;
        }
        // What was said before goes together, so the one that parts is never among it.
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(all, kinds, sums);
        if (answer.disagrees() != null) {
            fits[all.get(answer.goTogether()).argument()] = answer.disagrees();
        }
        for (OneTypeForAVariable.Reading reading
                : List.copyOf(all.subList(said.size(), answer.goTogether()))) {
            said.add(earlier(reading));
        }
        type = OneTypeForAVariable.completed(stands, answer.type());
    }

    /**
     * Reads what functions that are given this variable answer it by, writing at the place of each
     * of {@code answers} in {@code fits} what it does not go with. What such a function answers is
     * handed to it again as the variable, so it is a value of it as much as the one it began with,
     * and the variable is what they come to together: a fold's accumulator is its seed and what its
     * step answers.
     *
     * <p>Where what stands takes the answers, with what it left open filled in by them, it stays.
     * Where they come to no type any of them names, it is the sum {@code enclosing} answers for what
     * the variable is so far, if that takes them all.
     */
    void grow(List<Type> answers, DeclarationKinds kinds, SumCases sums,
              UnaryOperator<Type> enclosing, Fit[] fits) {
        if (type != null && answers.stream().allMatch(type::equals)) {
            return;
        }
        List<OneTypeForAVariable.Reading> all = new ArrayList<>(said);
        if (stands != null) {
            all.add(new OneTypeForAVariable.Reading(stands, false, EARLIER));
        }
        List<OneTypeForAVariable.Reading> answered = new ArrayList<>();
        for (int i = 0; i < answers.size(); i++) {
            answered.add(new OneTypeForAVariable.Reading(answers.get(i), false, i));
        }
        OneTypeForAVariable.Answer alone = OneTypeForAVariable.of(answered, kinds, sums);
        Type filled = type == null || alone.disagrees() != null
                ? type : OneTypeForAVariable.completed(type, alone.type());
        if (filled != null && takes(filled, answers, kinds, sums)) {
            become(filled);
            return;
        }
        all.addAll(answered);
        OneTypeForAVariable.Answer together = OneTypeForAVariable.of(all, kinds, sums);
        if (together.disagrees() == null) {
            become(together.type());
            return;
        }
        Type sum = type == null ? null : enclosing.apply(type);
        if (sum != null && takes(sum, answers, kinds, sums)) {
            become(sum);
            return;
        }
        int parts = all.get(together.goTogether()).argument();
        if (parts != EARLIER) {
            fits[parts] = together.disagrees();
        }
    }

    /** Has the variable be {@code now}, which everything read so far goes together with. */
    private void become(Type now) {
        OneTypeForAVariable.Reading reading = new OneTypeForAVariable.Reading(now, false, EARLIER);
        if (!said.contains(reading)) {
            said.add(reading);
        }
        if (stands != null) {
            stands = now;
        }
        type = now;
    }

    private static boolean takes(Type type, List<Type> answers, DeclarationKinds kinds,
                                 SumCases sums) {
        return answers.stream().allMatch(each -> TypeOps.assignable(each, type, kinds, sums));
    }

    /** Says that something is bound at what the variable is so far, which no later reading moves. */
    void stand() {
        stands = type;
    }

    private static OneTypeForAVariable.Reading earlier(OneTypeForAVariable.Reading reading) {
        return new OneTypeForAVariable.Reading(reading.type(), reading.taken(), EARLIER);
    }
}
