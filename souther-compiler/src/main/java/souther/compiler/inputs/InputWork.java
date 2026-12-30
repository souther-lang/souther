package souther.compiler.inputs;

/**
 * A question of one reading of the input, carrying how it is answered: what it asks and the reading
 * it is asked of settle the answer, and nothing else does.
 *
 * <p>So the same question asked by two readers comes to the same answer, and a reading of the input
 * that has answered it once hands the answer to whoever asks next ({@link InputReading#settled}).
 * What one condition of a body states is asked for the lines it draws, for the ways to what stands
 * after it, for the decisions it makes and for the site it is written at, and each of those readers
 * asks without knowing whether another has.
 *
 * <p>Two of these are the same question where they are equal, so one is a record of everything its
 * answer is worked out from. A node of a body in it is told apart by which node it is
 * ({@code NodeRead}), since two written alike may be read under different names and asking a whole
 * tree what it says costs as much as the tree.
 *
 * <p><b>Nobody else answers one.</b> It is answered by who holds {@link InputReading.Answering},
 * which a reading of the input makes and hands to the question it is answering. A reader that is
 * handed the reading of the input alone can ask and cannot answer, so an analysis whose making
 * takes the first is started by a question and by nothing beside it, and is made once.
 *
 * <p>Not for a reading in the middle of a reader that has met elements, been told what a candidate
 * says, or carries a walk's names: what the reader is left with is part of what such a reading
 * comes to. Those are kept inside the reader, compared with the state they were made in and told
 * again ({@code SharedReads}).
 *
 * @param <A> what the question comes to, never null: an empty answer is an answer, and is kept
 */
public interface InputWork<A> {

    /** The answer, worked out here and now, asking whatever else it needs of the reading
     *  {@code by} is of. */
    A workedOut(InputReading.Answering by);
}
