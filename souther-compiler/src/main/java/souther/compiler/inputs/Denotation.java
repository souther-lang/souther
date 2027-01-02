package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.HowAValueIsMade;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;

import java.util.Objects;
import java.util.function.UnaryOperator;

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
        return in(at -> at.on(choices));
    }

    /** The same value, read in what {@code where} makes of what it is read in. */
    public Denotation in(UnaryOperator<InputReads> where) {
        InputReads there = where.apply(at);
        return there == at ? this : new Denotation(value, there);
    }

    /** Which value this is ({@link ValueRead}), whatever else the names it stands in hold and
     *  whatever is taken of a choice there. */
    ValueRead what() {
        return at.names().valueOf(value);
    }

    /**
     * How this is made of which values, where it is one value wherever it is made so of them. Null
     * where it is made no such way ({@link HowAValueIsMade}), and where a function it is handed
     * asks something: what that asks for one call, it asks again for another.
     */
    public HowAValueIsMade.Of made(Symbols symbols, DeclarationNewtypes newtypes) {
        HowAValueIsMade.Of made = HowAValueIsMade.of(value);
        boolean asksAgain = made != null && made.how() instanceof HowAValueIsMade.Called
                && !made.parts().stream().allMatch(each -> WhatABodyReads.appliesToOneAnswer(
                        at.standing(each, symbols, newtypes).value()));
        return asksAgain ? null : made;
    }

    /** The application of each closure this is read on. */
    public ApplicationsOn readOn() {
        return at.names().applications();
    }

    /**
     * Whether what {@code that} is read to is what this is: the readings are one but for what was
     * handed on the way to them ({@link InputReads#butForWhatIsHanded}), and the two are one value
     * ({@link #what}), whatever was handed to a name either reads being among what it is.
     *
     * <p>Three relations. Equal, two of these are one value read in equal names with equal choices
     * taken. Read as one another, they are one value with equal choices taken, in names that differ
     * at most in what was handed to ones the value does not read. Of one value ({@link #what}),
     * they are all that a choice is taken of. Each of the first two says the third, so a choice
     * taken of the one is taken of the other, as the same.
     *
     * <p>The first does not say the second. What a reading is but for what was handed is told by
     * where on the way the last value was handed, which equal readings may have come to apart
     * ({@link BindingEnvironment#butForWhatIsHanded}). So two that are equal may be said not to be
     * read as one another, and the value is read again where it need not be: this is for what may
     * be taken again, and asks for no more than that what it says so of may be.
     *
     * <p>Said of what the two are and not of what reading one of them asked after, so an answer
     * kept by it is right whether or not the reading that made it was itself given kept answers.
     */
    public boolean isReadAs(Denotation that) {
        return at.butForWhatIsHanded().equals(that.at.butForWhatIsHanded())
                && what().equals(that.what());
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
