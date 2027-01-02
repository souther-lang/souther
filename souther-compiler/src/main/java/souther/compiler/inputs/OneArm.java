package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.core.Core;

import java.util.Objects;

/**
 * One arm of a choice, entered: what it answers, read with what the arm binds and with what taking
 * it settles ({@link InputReads#choosing}).
 *
 * @param choice  the choice, read where it stands
 * @param written the arm, as {@link Choice} reads it
 * @param takenOn the runs that take it
 * @param answers what the arm answers, read inside it
 */
public record OneArm(Denotation choice, Choice.Arm written, RunsWhere takenOn, Denotation answers) {

    public OneArm {
        Objects.requireNonNull(choice, "an arm is of a choice");
        Objects.requireNonNull(written, "an arm is written in its choice");
        Objects.requireNonNull(takenOn, "an arm is taken by some runs");
        Objects.requireNonNull(answers, "an arm answers something");
    }

    /** The choice itself, as the node it is. */
    public Core node() {
        return Core.withoutStanding(choice.value());
    }

    /** What decides it. */
    public Choice.Decides decidedBy() {
        return written.decidedBy();
    }

    /** Which arm of the choice it is, in the order {@link Choice} holds them. */
    public int part() {
        return decidedBy().part();
    }

    /** The same arm, answering {@code other}. */
    public OneArm answering(Denotation other) {
        return new OneArm(choice, written, takenOn, other);
    }

    /** {@code reads} on this arm, where the choice is what the arm answers. */
    public InputReads on(InputReads reads) {
        return among(reads.taking(choice, answers));
    }

    /** {@code reads}, on those of its runs that take this arm: what is settled of a run that takes
     *  it is settled of whatever else that run works out. */
    public InputReads among(InputReads reads) {
        return reads.knowing(takenOn);
    }
}
