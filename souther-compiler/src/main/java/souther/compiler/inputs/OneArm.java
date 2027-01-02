package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;

import java.util.Objects;

/**
 * One arm of a choice, entered: what it answers, read with what the arm binds and with what taking
 * it settles ({@link InputReads#choosing}).
 *
 * @param choice  the choice, read where it stands
 * @param part    which of its arms this is, as {@link Choice} numbers them
 * @param answers what the arm answers, read inside it
 */
public record OneArm(Denotation choice, int part, Denotation answers) {

    public OneArm {
        Objects.requireNonNull(choice, "an arm is of a choice");
        Objects.requireNonNull(answers, "an arm answers something");
    }

    /** Arm {@code part} of {@code choice}. */
    public static OneArm of(Denotation choice, int part, Symbols symbols,
                            DeclarationNewtypes newtypes) {
        Choice.Arm arm = Choice.of(Core.withoutStanding(choice.value())).arms().get(part);
        return new OneArm(choice, part, new Denotation(arm.answers(),
                choice.at().choosing(arm.decidedBy(), symbols, newtypes)));
    }

    /** The choice itself, as the node it is. */
    public Core node() {
        return Core.withoutStanding(choice.value());
    }

    /** {@code reads} on this arm, where the choice is what the arm answers, as one of
     *  {@code readings} readings for each it is one of ({@link InputReads#taking}). */
    public InputReads on(InputReads reads, int readings, Symbols symbols,
                         DeclarationNewtypes newtypes) {
        return reads.taking(choice, answers, readings).knowing(WhatDecides.settledBy(
                Choice.decidingArm(node(), part), choice.at(), symbols, newtypes));
    }
}
