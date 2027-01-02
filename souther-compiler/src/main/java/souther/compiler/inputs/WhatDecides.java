package souther.compiler.inputs;

import java.util.Objects;

/**
 * What a run asks to find the arm of a choice it takes: one question of one value.
 *
 * <p>A question of a value has one answer on a run. So two choices that ask one question of one
 * value are decided together, wherever each is written and however each names its arms. The value
 * alone is not what is asked: which case it is and whether it can be built are two questions, and
 * an answer to either says nothing of the other.
 *
 * @param <O> what an answer to the question is
 */
public sealed interface WhatDecides<O> extends ChoicesTaken.Settled {

    /** Whether a truth holds. Asked of a truth and not of its denial, which is the same question
     *  ({@link ValueAsMade#undenied}). */
    record WhetherItHolds(ValueRead value) implements WhatDecides<Boolean> {

        public WhetherItHolds {
            Objects.requireNonNull(value, "what holds is a value");
        }
    }

    /** Which case a value is. */
    record WhichCaseItIs(ValueRead value) implements WhatDecides<Refinement> {

        public WhichCaseItIs {
            Objects.requireNonNull(value, "a case is a case of a value");
        }
    }

    /** What an attempt to build a value comes to. */
    record WhatBuildingItComesTo(ValueRead value) implements WhatDecides<Attempted> {

        public WhatBuildingItComesTo {
            Objects.requireNonNull(value, "an attempt is to build a value");
        }
    }

    /** What an attempt comes to. */
    sealed interface Attempted {

        /** The value is built. */
        record Built() implements Attempted {}

        /** The value is not built, for the clause {@code clause}. */
        record Refused(String clause) implements Attempted {}
    }
}
