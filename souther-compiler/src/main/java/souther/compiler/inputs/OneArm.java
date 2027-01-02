package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.core.Core;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * One arm of a choice, entered: what it answers, read with what the arm binds and with what taking
 * it settles ({@link InputReads#choosing}).
 *
 * @param choice  the choice, read where it stands
 * @param part    which of its arms this is, as {@link Choice} numbers them
 * @param answers what the arm answers, read inside it
 * @param arms    the runs that take each arm of the choice, this one among them
 */
public record OneArm(Denotation choice, int part, Denotation answers, List<RunsWhere> arms) {

    public OneArm {
        Objects.requireNonNull(choice, "an arm is of a choice");
        Objects.requireNonNull(answers, "an arm answers something");
        arms = List.copyOf(arms);
    }

    /** The choice itself, as the node it is. */
    public Core node() {
        return Core.withoutStanding(choice.value());
    }

    /** What is asked to tell which arm of the choice a run takes: the same of every choice decided
     *  together with it. */
    public Set<WhatDecides<?>> decidedBy() {
        return RunsWhere.askedOf(arms);
    }

    /** The same arm, answering {@code other}. */
    public OneArm answering(Denotation other) {
        return new OneArm(choice, part, other, arms);
    }

    /**
     * {@code reads} on this arm, where the choice is what the arm answers: one of the readings the
     * arms of the choice split it into ({@link ChoicesTaken#splitInto}).
     *
     * <p>An {@code if} splits it into none. The ways down a chain of them are the ways a run can
     * go, and not the product of their arms, so its arms are counted in all where they are read and
     * not along the way.
     */
    public InputReads on(InputReads reads) {
        return (node() instanceof Core.If ? reads : reads.splitInto(arms))
                .taking(choice, answers, 1).knowing(arms.get(part));
    }
}
