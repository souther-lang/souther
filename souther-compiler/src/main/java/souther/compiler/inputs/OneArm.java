package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.core.Core;

import java.util.Objects;

/**
 * One arm of a choice, entered: what it answers, read with what the arm binds and with what taking
 * it settles ({@link InputReads#choosing}).
 *
 * @param choice  the choice, read where it stands
 * @param part    which of its arms this is, as {@link Choice} numbers them
 * @param takenOn the runs that take it
 * @param answers what the arm answers, read inside it
 */
public record OneArm(Denotation choice, int part, RunsWhere takenOn, Denotation answers) {

    public OneArm {
        Objects.requireNonNull(choice, "an arm is of a choice");
        Objects.requireNonNull(takenOn, "an arm is taken by some runs");
        Objects.requireNonNull(answers, "an arm answers something");
    }

    /** The choice itself, as the node it is. */
    public Core node() {
        return Core.withoutStanding(choice.value());
    }

    /** The same arm, answering {@code other}. */
    public OneArm answering(Denotation other) {
        return new OneArm(choice, part, takenOn, other);
    }

    /** {@code reads} on this arm, where the choice is what the arm answers. */
    public InputReads on(InputReads reads) {
        return reads.taking(choice, answers).knowing(takenOn);
    }
}
