package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;

import java.util.Objects;
import java.util.Optional;

/**
 * A truth, as what a run asks to find out whether it holds: one question of one value
 * ({@link WhatDecides.WhetherItHolds}), and the answer to it on which the truth holds.
 *
 * <p>Two truths that ask one question come out together on every run, alike or the one where the
 * other does not. So what decides how a choice goes and what keeps an element of a container are
 * told apart by this, and not by where either is written or what else was handed on the way there.
 *
 * @param question what is asked
 * @param holding  the answer on which the truth holds
 */
public record ATruthAsked(WhatDecides.WhetherItHolds question, boolean holding) {

    public ATruthAsked {
        Objects.requireNonNull(question, "a truth is found out by asking something");
    }

    /** What is asked to find out whether {@code truth} holds. */
    public static ATruthAsked of(Denotation truth, Symbols symbols, DeclarationNewtypes newtypes) {
        return of(new ValueAsMade(symbols, newtypes).of(truth));
    }

    static ATruthAsked of(ValueRead truth) {
        ValueRead asked = ValueAsMade.undenied(truth);
        return new ATruthAsked(new WhatDecides.WhetherItHolds(asked), asked == truth);
    }

    /** The runs on which the truth came out as {@code holds}. */
    RunsWhere where(boolean holds) {
        return RunsWhere.of(question, HowItCameOut.as(holds == holding));
    }

    /** {@code reads}, on those of its runs on which the truth came out as {@code holds}. */
    public InputReads on(InputReads reads, boolean holds) {
        return reads.knowing(where(holds));
    }

    /** How {@code truth} comes out on every run that is where it is read, or empty where nothing on
     *  the way there settles it. */
    public static Optional<Boolean> settled(Denotation truth, Symbols symbols,
                                            DeclarationNewtypes newtypes) {
        return truth.at().decidesAny() ? of(truth, symbols, newtypes).settledOn(truth.at())
                : Optional.empty();
    }

    private Optional<Boolean> settledOn(InputReads reads) {
        boolean mayHold = reads.isOnSomeRunOf(where(true));
        return mayHold == reads.isOnSomeRunOf(where(false)) ? Optional.empty()
                : Optional.of(mayHold);
    }
}
