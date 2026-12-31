package souther.compiler.inputs;

import java.util.function.BiFunction;

/**
 * A question of one reading of the input: what is asked, a {@code K}, and the one way of answering
 * it, which comes to an {@code A}. What is asked and the reading it is asked of settle the answer,
 * and nothing else does.
 *
 * <p>So the same thing asked by two readers comes to the same answer, and a reading of the input
 * that has answered it once hands the answer to whoever asks next ({@link InputReading#settled}).
 * What one condition of a body states is asked for the lines it draws, for the ways to what stands
 * after it, for the decisions it makes and for the site it is written at, and each of those readers
 * asks without knowing whether another has.
 *
 * <p><b>The question says what it comes to, and not what is asked.</b> Answers are kept under the
 * question they answer, so what is handed back is what this very question came to. Two things asked
 * are the same where they are equal, so a {@code K} is a record of everything the answer is worked
 * out from. A node of a body in it is told apart by which node it is ({@code NodeRead}), since two
 * written alike may be read under different names and asking a whole tree what it says costs as much
 * as the tree.
 *
 * <p>Two questions whose answers are worked out from one thing ask that one thing, and each takes
 * what it needs from its answer. Kept apart under two questions, one analysis gone through by both
 * is gone through twice, which nothing here can see.
 *
 * <p>Not for a reading in the middle of a reader that has met elements, been told what a candidate
 * says, or carries a walk's names: what the reader is left with is part of what such a reading
 * comes to. Those are kept inside the reader, compared with the state they were made in and told
 * again ({@code SharedReads}).
 *
 * @param <K> what is asked
 * @param <A> what it comes to, never null: an empty answer is an answer, and is kept
 */
public final class ReadingQuestion<K extends Record, A> {

    private final BiFunction<K, InputReading.Answering, A> answer;

    /** The question {@code answer} answers, asking whatever else it needs of the reading it is
     *  asked of. */
    public ReadingQuestion(BiFunction<K, InputReading.Answering, A> answer) {
        this.answer = answer;
    }

    A answered(K asked, InputReading.Answering by) {
        return answer.apply(asked, by);
    }
}
