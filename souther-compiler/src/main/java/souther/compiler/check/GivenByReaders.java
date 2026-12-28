package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.function.Predicate;

/**
 * Which applications of a function a reader has a say in the arguments of: that of the function
 * itself, that of what it answers, that of what this answers in turn, and so on.
 *
 * <p>Each is its own. With {@code let g = h -> h(true)}, a reader handed {@code g(w)} applies what
 * {@code w} answers, and what {@code w} takes is a {@code Bool} whatever it does. One handed
 * {@code w} says what that takes as well.
 *
 * @param applications the bit {@code n} for the application after {@code n} others. The sign stands
 *                     for every one further on
 */
record GivenByReaders(long applications) {

    static final GivenByReaders NOTHING = new GivenByReaders(0);
    /** What a function takes, and nothing of what it answers. */
    static final GivenByReaders WHAT_IT_TAKES = new GivenByReaders(1);
    /** What a reader handed the function itself gives it. */
    static final GivenByReaders ALL_IT_MAY_BE = new GivenByReaders(-1);

    boolean isNothing() {
        return applications == 0;
    }

    /** Whether what the function itself takes is among them. */
    boolean isWhatItTakes() {
        return (applications & 1) != 0;
    }

    /** What is given to what a function answers, where this is given to the function. */
    GivenByReaders toItsAnswer() {
        return new GivenByReaders(applications >> 1);
    }

    /** What is given to a function, where this is given to what it answers. One too far on to have
     *  a bit of its own is among those the sign stands for. */
    GivenByReaders toWhatAnswersIt() {
        return new GivenByReaders((applications << 1) | (applications & Long.MIN_VALUE));
    }

    GivenByReaders and(GivenByReaders other) {
        return new GivenByReaders(applications | other.applications);
    }

    /** What one written as {@code function} is given, where a reader has a say in the types that
     *  are {@code said}. */
    static GivenByReaders where(Type.FnOf function, Predicate<Type> said) {
        GivenByReaders takes = function.params().stream().anyMatch(said) ? WHAT_IT_TAKES : NOTHING;
        return function.result() instanceof Type.FnOf inner
                ? takes.and(where(inner, said).toWhatAnswersIt()) : takes;
    }
}
