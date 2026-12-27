package souther.compiler.partition;

import souther.compiler.check.ScopeStep;
import souther.compiler.core.Core;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;

/**
 * What the values a truth reads stand for, as the reading of the input says — the questions a
 * reading of which answers a truth can give asks of it.
 *
 * <p>Answered with the reading and not with an expression alone. Handed the expression a name
 * denotes and nothing else, a reader of a closure walks into it without knowing what the closure
 * is handed: a parameter given the elements of a list written out is one of written values, which
 * the reading of the input knows ({@code ReadMeaning.OneOf}) and an expression cannot say. Readers
 * that answered these for themselves would answer them in as many places as there are readers, and
 * the way a body is walked and what a way past a condition asks of a row would come apart over a
 * predicate the source settles.
 *
 * <p><b>Read where they stand.</b> The answers are about one reading of the body, and a walk that
 * goes on into a {@code let}, an arm or a closure has gone where names are bound that the reading
 * it started in does not hold: a helper expanded inside a closure binds its own parameters there.
 * So a walk steps these with it ({@link #entering}), and what a name denotes comes back with the
 * reading it stands in ({@link #denotes}) — an expression handed on without it is asked about in a
 * reading it is not in, and a field of the helper's parameter is a position the outer reading
 * cannot name.
 */
interface WhatNamesStandFor {

    /** The reading these names are read in. */
    InputReads reads();

    /** The reading of the input the names are read against. */
    InputReading read();

    /** What {@code e} stands for, through every name that is one value, and the reading it stands
     *  in there; itself, here, where it is none. */
    Denotation denotes(Core e);

    /** What {@code e} stands as, through every name that is one value and every binding whose body
     *  is the value, and the reading it stands in there. */
    Denotation standing(Core e);

    /** The same questions asked in {@code reads}, where a denotation went. */
    WhatNamesStandFor in(InputReads reads);

    /** The same questions asked one step down, through {@code step}. */
    WhatNamesStandFor entering(ScopeStep step);

    static WhatNamesStandFor in(InputReads reads, InputReading read) {
        return new In(reads, read);
    }

    /**
     * The answers the reading of the input gives, with the names as {@code reads} has them.
     *
     * <p>Moved along a walk as the environment is ({@link #entering}), and so asking nothing of the
     * input's domain itself: the arithmetic that reads a comparison against it is handed
     * {@code read} and asks there.
     */
    record In(InputReads reads, InputReading read) implements WhatNamesStandFor {

        @Override
        public Denotation denotes(Core e) {
            return reads.denotes(e, read.rules().symbols(), read.rules().newtypes());
        }

        @Override
        public Denotation standing(Core e) {
            return reads.standing(e, read.rules().symbols(), read.rules().newtypes());
        }

        @Override
        public WhatNamesStandFor in(InputReads other) {
            return other == reads ? this : new In(other, read);
        }

        @Override
        public WhatNamesStandFor entering(ScopeStep step) {
            return in(reads.entering(step, read.rules().symbols(), read.rules().newtypes()));
        }
    }
}
