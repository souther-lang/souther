package souther.compiler.partition;

import souther.compiler.check.RuleReadingSource;
import souther.compiler.core.Core;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.WhatDecides;

import java.util.Objects;

/**
 * One arm of a choice, as a reader of each of its arms is handed it: everything a reading of what
 * the arm answers needs to know of where it stands.
 *
 * @param choice  the choice, read where it stands
 * @param part    which of its arms this is, as {@link souther.compiler.check.Choice} numbers them
 * @param answers what the arm answers, read on this arm ({@link InputReads#onTheArm}) with what
 *                the arm binds
 */
record OneArm(Denotation choice, int part, Denotation answers) {

    OneArm {
        Objects.requireNonNull(choice, "an arm is of a choice");
        Objects.requireNonNull(answers, "an arm answers something");
    }

    /** Arm {@code part} of {@code choice}, which answers {@code answer}, read with the names
     *  {@code inside} has. */
    static OneArm of(Denotation choice, int part, Core answer, InputReads inside,
                     RuleReadingSource rules) {
        return new OneArm(choice, part, new Denotation(answer,
                inside.onTheArm(choice, part, rules.symbols(), rules.newtypes())));
    }

    /** The choice itself, as the node it is. */
    Core node() {
        return Core.withoutStanding(choice.value());
    }

    /** What decides the choice: of every choice decided together with this one, the same. */
    WhatDecides decidedBy(RuleReadingSource rules) {
        return WhatDecides.of(choice, rules.symbols(), rules.newtypes());
    }

    /** {@code reads} on this arm, where the choice is what the arm answers, as one of
     *  {@code readings} readings for each it is one of ({@link InputReads#taking}). */
    InputReads on(InputReads reads, int readings, RuleReadingSource rules) {
        return reads.taking(choice, answers, readings)
                .onTheArm(choice, part, rules.symbols(), rules.newtypes());
    }
}
