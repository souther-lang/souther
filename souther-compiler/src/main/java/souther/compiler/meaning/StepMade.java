package souther.compiler.meaning;

import souther.compiler.identity.DecidedByTheRest;

import java.util.Objects;

/**
 * A step made out of the rest of the step that holds it, kept there so that whoever goes into the
 * one that holds it goes into the one step.
 *
 * <p>Nothing the holder is. The rest of the holder decides what is made of it, so every one of
 * these is equal to every other and hashes alike, and the holder compares, hashes and is written
 * out by the rest. The step made goes into the same steps the rest does: compared as well, each of
 * those would be gone into once by way of the rest and once by way of this, and twice as often for
 * every such step inside another. A holder says so at the component ({@link DecidedByTheRest}).
 */
final class StepMade {

    private final Derivation step;

    StepMade(Derivation step) {
        this.step = Objects.requireNonNull(step, "a step was made");
    }

    /** The step made, the one object however often it is asked for. */
    Derivation step() {
        return step;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StepMade;
    }

    @Override
    public int hashCode() {
        return 0;
    }

    @Override
    public String toString() {
        return "a step made of the rest";
    }
}
