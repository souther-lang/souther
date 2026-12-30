package souther.compiler.partition;

import souther.compiler.core.Core;
import souther.compiler.core.Evaluated;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputWork;

import java.util.Set;

/**
 * Every node of the tree under {@code root} that a run works out whenever it works {@code root} out
 * ({@link Evaluated#runningWhenever}), by which node {@code root} is.
 *
 * <p>For a reader that holds a part and what it stands in, and was not handed on the way down
 * whether anything decides that the part runs. The parts of one tree are asked about one by one,
 * so the tree is walked for all of them and not for each.
 */
record WhatRunsWhenever(Core root) implements InputWork<Set<Core>> {

    /** Whether a run that works {@code root} out works {@code part}, a node of its tree, out. */
    static boolean runs(Core part, Core root, InputReading read) {
        return itself(root, read).contains(Core.withoutStanding(part));
    }

    /** Every node, bare and told apart by identity, that a run working {@code root} out works out,
     *  {@code root} included. */
    static Set<Core> itself(Core root, InputReading read) {
        return read.settled(new WhatRunsWhenever(root));
    }

    @Override
    public Set<Core> workedOut(InputReading.Answering by) {
        return Evaluated.runningWhenever(root);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WhatRunsWhenever that && root == that.root;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(root);
    }
}
