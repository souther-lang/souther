package souther.compiler.inputs;

import souther.compiler.core.Core;

import java.util.Objects;

/**
 * A value a name stands for, and what that value is read in.
 *
 * <p>The two travel together because they are one answer. A value stands for the name in the
 * environment the binding was made in, which is not always the one the name was read in; handed the
 * expression alone, each reader supplies an environment of its own, and two readers that supply
 * different ones are two accounts of what the name means.
 *
 * <p>One type rather than a pair written out at each place that needs it. A name standing for one
 * value and a name standing for one of several are the same kind of answer differing in how many
 * there are ({@link ReadMeaning.Through}, {@link ReadMeaning.OneOf}), and a plurality that dropped
 * the environment would be the pairing holding for one value and not for several — which is the
 * distinction being made by how many there happen to be.
 *
 * <p>What was bound after the name is not in what the value is read in, and what was taken of the
 * choices on the way to the read is ({@link ChoicesTaken}): the first cannot answer for the value,
 * and the second holds of whatever is read under it.
 */
public record Denotation(Core value, InputReads at) {

    public Denotation {
        Objects.requireNonNull(value, "a name stands for a value");
        Objects.requireNonNull(at, "and the value is read in something");
    }

    /** The same value in the same names, with {@code choices} for what is taken there. */
    Denotation on(ChoicesTaken choices) {
        InputReads there = at.on(choices);
        return there == at ? this : new Denotation(value, there);
    }

    /**
     * Whether what {@code that} is read to is what this is: the readings are one but for what was
     * handed on the way to them ({@link InputReads#butForWhatIsHanded}), and the value is one in
     * both, whatever was handed to a name it reads being among what it is
     * ({@link BindingEnvironment#valueOf}).
     *
     * <p>Said of what the two are and not of what reading one of them asked after, so an answer
     * kept by it is right whether or not the reading that made it was itself given kept answers.
     */
    public boolean isReadAs(Denotation that) {
        return at.butForWhatIsHanded().equals(that.at.butForWhatIsHanded())
                && at.valueOf(value).equals(that.at.valueOf(that.value));
    }

    /** A number that is the same for any two {@link #isReadAs} calls the same. */
    public int readAsHash() {
        return at.butForWhatIsHanded().hashCode();
    }

    /** Asked wherever the names a value is read in are a key, so it does not walk the value. */
    @Override
    public int hashCode() {
        return 31 * Core.hashWithoutWalking(value) + at.hashCode();
    }
}
