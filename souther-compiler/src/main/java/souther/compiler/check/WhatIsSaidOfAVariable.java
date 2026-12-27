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

    /** Says that something is bound at what the variable is so far, which no later reading moves. */
    void stand() {
        stands = type;
    }

    private static OneTypeForAVariable.Reading earlier(OneTypeForAVariable.Reading reading) {
        return new OneTypeForAVariable.Reading(reading.type(), reading.taken(), EARLIER);
    }
}
