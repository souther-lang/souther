package souther.compiler.meaning;

/**
 * What a derivation can be concluded one way or the other under, which a step of it asks and
 * whoever concludes it supposes ({@link Conclusion}).
 *
 * <p>What a step comes to is settled by the step and by how each of these it asked was supposed. So
 * a step is concluded once for each way of supposing what it asks, however many derivations hold it
 * and whatever else was supposed; and everything a conclusion turns on beside the step is one of
 * these, since what is not asked as one is told apart by nothing.
 */
public sealed interface Supposition permits ACarriedValue, Supposition.LinesAreDrawn {

    /**
     * That what is concluded is read for the lines it draws and not for the rows it asks, which a
     * step saying the two apart asks ({@link Derivation.LinesWithoutRows}). Where nobody supposes
     * it, it is the rows that are asked.
     */
    enum LinesAreDrawn implements Supposition {
        LINES_ARE_DRAWN
    }
}
