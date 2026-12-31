package souther.compiler.inputs;

import souther.compiler.types.BindingId;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * What a name is, as what bound it last says: everything there is to say of it, in one value.
 *
 * <p><b>A name is what bound it last, and that says all of it.</b> Several things may be said of one
 * binding at once — an arm narrowing a position gives its name the place and the value matched, one
 * opening a lookup gives it the entry — so they are parts of one value and not entries of a table
 * each. What a name is is worked out whole and the name is bound to it once
 * ({@link BindingEnvironment#binding}), which replaces whatever the name was: nothing an earlier
 * binding said of the name is left beside what the later one says, and no reader has to know which
 * of two is the later. A part not said is said not to be.
 *
 * <p>Which operations hand the name elements is no part of this. That is written of the body, the
 * same on every way through it, and not of a binding made on the way here.
 *
 * <p>Every value held is read where the binding was made, with no choice taken: which choices are
 * taken is the reader's to say ({@link ChoicesTaken}). That is seen to here, for every part, and not
 * by whoever makes one.
 *
 * @param at             the position the name stands at
 * @param given          the value it was given. A name handed one of the values written out, which
 *                       reads no name, is given none here: the value is the application's
 *                       ({@link BindingEnvironment#handing})
 * @param opened         what the arm binding it opened
 * @param entry          the entry a lookup picked out that it is the value of. By the name and not
 *                       by the element it stands at: two names for entries of one map are two
 *                       entries at one element
 * @param inAnAnswer     the place inside what a dependency answered it stands at
 * @param oneOf          the values it is one of, where an arm left it some of those its container
 *                       was written with
 * @param picked         the element of a list at an index written down it is
 * @param turnsOn        the names an application handed one of the values written out that what it
 *                       was given reads: a name may stand at a position, which says nothing of
 *                       which application chose it
 * @param onAnApplication whether an application of a closure handed it what it is
 */
record WhatANameIs(Optional<TermPath> at, Optional<Given> given,
                   Optional<InputReads.ArmOpened> opened,
                   Optional<InputReads.EntryLookedUp> entry,
                   Optional<InputReads.AnAnswerAt> inAnAnswer,
                   Optional<List<ReadMeaning.Occurrence>> oneOf,
                   Optional<InputReads.PickedAtAnIndex> picked,
                   Set<BindingId> turnsOn, boolean onAnApplication) {

    /** A value a name was given and where that is read, with how the name came to hold it. */
    record Given(Denotation value, How how) {

        Given {
            Objects.requireNonNull(value, "a name was given something");
            Objects.requireNonNull(how, "a name given a value was given it some way");
        }
    }

    /** How a name came to hold the value it was given. */
    enum How {

        /** The body gave it: a {@code let}, or an arm naming what was matched. */
        GIVEN_BY_THE_BODY,

        /** An {@code if ... as} built it, and the name stands for it only where the building
         *  succeeded. */
        BUILT_BY_AN_ATTEMPT,

        /** A call, an application of a closure or an arm opening a value handed it. */
        HANDED_OVER
    }

    /** Of which nothing is said. */
    static final WhatANameIs NOTHING_SAID = new WhatANameIs(Optional.empty(), Optional.empty(),
            Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
            Optional.empty(), Set.of(), false);

    WhatANameIs {
        Objects.requireNonNull(at, "a name stands at a position or at none");
        Objects.requireNonNull(entry, "a name is the value of an entry or of none");
        given = given.map(each ->
                new Given(each.value().on(ChoicesTaken.NONE), each.how()));
        opened = opened.map(each -> each instanceof InputReads.ElementOpened(var call, var entered)
                ? new InputReads.ElementOpened(call.on(ChoicesTaken.NONE), entered) : each);
        inAnAnswer = inAnAnswer.map(each -> each.on(ChoicesTaken.NONE));
        oneOf = oneOf.map(values ->
                values.stream().map(each -> each.on(ChoicesTaken.NONE)).toList());
        picked = picked.map(each -> each.on(ChoicesTaken.NONE));
        turnsOn = Set.copyOf(turnsOn);
    }

    /** The name of the position {@code at}. */
    static WhatANameIs standingAt(TermPath at) {
        return NOTHING_SAID.alsoAt(at);
    }

    /** The name of {@code value}, which it came to hold as {@code how} says. */
    static WhatANameIs of(Denotation value, How how) {
        return NOTHING_SAID.given(Optional.of(new Given(value, how)));
    }

    /** The name of one of {@code values}. */
    static WhatANameIs oneOf(List<ReadMeaning.Occurrence> values) {
        return new WhatANameIs(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.of(values), Optional.empty(), Set.of(), false);
    }

    /** The name of the place {@code at} inside what a dependency answered. */
    static WhatANameIs inAnAnswer(InputReads.AnAnswerAt at) {
        return new WhatANameIs(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(at), Optional.empty(), Optional.empty(), Set.of(), false);
    }

    /** The same, standing at {@code at} as well. */
    WhatANameIs alsoAt(TermPath at) {
        return new WhatANameIs(Optional.of(at), given, opened, entry, inAnAnswer, oneOf, picked,
                turnsOn, onAnApplication);
    }

    /** The same, bound by an arm that opened {@code opened}. */
    WhatANameIs opening(InputReads.ArmOpened opened) {
        return new WhatANameIs(at, given, Optional.of(opened), entry, inAnAnswer, oneOf, picked,
                turnsOn, onAnApplication);
    }

    /** The same, the value of the entry {@code entry}. */
    WhatANameIs ofTheEntry(InputReads.EntryLookedUp entry) {
        return new WhatANameIs(at, given, opened, Optional.of(entry), inAnAnswer, oneOf, picked,
                turnsOn, onAnApplication);
    }

    /** The same, the element {@code picked}. */
    WhatANameIs picking(InputReads.PickedAtAnIndex picked) {
        return new WhatANameIs(at, given, opened, entry, inAnAnswer, oneOf, Optional.of(picked),
                turnsOn, onAnApplication);
    }

    /** The same, turning on the applications through {@code names} as well. */
    WhatANameIs turningOn(Set<BindingId> names) {
        if (turnsOn.containsAll(names)) {
            return this;
        }
        Set<BindingId> both = new HashSet<>(turnsOn);
        both.addAll(names);
        return new WhatANameIs(at, given, opened, entry, inAnAnswer, oneOf, picked, both,
                onAnApplication);
    }

    /** The same, handed by an application of a closure. */
    WhatANameIs byAnApplication() {
        return new WhatANameIs(at, given, opened, entry, inAnAnswer, oneOf, picked, turnsOn, true);
    }

    /** The same, with {@code given} for the value it was given. */
    private WhatANameIs given(Optional<Given> given) {
        return new WhatANameIs(at, given, opened, entry, inAnAnswer, oneOf, picked, turnsOn,
                onAnApplication);
    }

    /** What the name was given, however it came to hold it, or null. */
    Denotation value() {
        return given.map(Given::value).orElse(null);
    }

    /** What the name was handed over, or null where the body gave it its value or nothing did. */
    Denotation handedOver() {
        return givenAs(How.HANDED_OVER);
    }

    /** What an attempt built for the name, or null. */
    Denotation built() {
        return givenAs(How.BUILT_BY_AN_ATTEMPT);
    }

    private Denotation givenAs(How how) {
        return (given.isPresent() && given.get().how() == how) ? given.get().value() : null;
    }

    /**
     * All of this in one order, with what {@code as} makes of it for each value in it: what the name
     * is where a value is less than all that it is read in ({@link ValueRead}).
     */
    List<Object> saidWith(Function<Denotation, Object> as) {
        return List.of(at, given.map(each -> List.of(each.how(), as.apply(each.value()))), opened,
                entry, inAnAnswer.map(each -> List.of(each.evaluation(), each.steps(),
                        each.arguments().stream().map(argument ->
                                as.apply(new Denotation(argument, each.at()))).toList())),
                oneOf.map(values -> values.stream().map(each -> each.saidWith(as)).toList()),
                picked.map(each -> List.of(each.index(), each.handedByAnApplication(),
                        as.apply(each.list()))), turnsOn, onAnApplication);
    }

    /** Whether there is something here a reader looks for among the names rather than by one. */
    boolean isLookedFor() {
        return entry.isPresent() || picked.isPresent() || built() != null;
    }

    /**
     * The same as a name of {@code here} holds it, but for the values handed on the way
     * ({@link BindingEnvironment#butForWhatIsHanded}).
     *
     * <p>A value bound since the last of them was handed is read with the same ones handed as is
     * read here, so where it is read is compared without them too. One bound before is read without
     * the later ones: what it reads is no answer of {@code here}, and stays as it is.
     */
    WhatANameIs butForWhatIsHanded(BindingEnvironment here) {
        Denotation value = value();
        return (value == null || !value.at().isHandedWhat(here)) ? this
                : given(given.map(each -> new Given(new Denotation(value.value(),
                        value.at().readingButForWhatIsHanded()), each.how())));
    }

    /**
     * Of what these are compared by, the parts that are cheap to hash.
     *
     * <p>What the body gave a name is left out: a value is a tree, and a reading made at every name
     * a walk follows would walk every tree bound on the way at each. What a name was handed is in,
     * as its hash is worked out once: two calls of one body bind the same names, and differ in what
     * they were handed and in nothing else.
     */
    @Override
    public int hashCode() {
        int h = at.hashCode();
        h = 31 * h + Objects.hashCode(handedOver());
        h = 31 * h + (opened.isPresent() ? 1 : 0) + (entry.isPresent() ? 2 : 0)
                + (inAnAnswer.isPresent() ? 4 : 0) + (oneOf.isPresent() ? 8 : 0)
                + (picked.isPresent() ? 16 : 0) + (onAnApplication ? 32 : 0)
                + (given.isPresent() ? 64 : 0) + (built() != null ? 128 : 0);
        return h;
    }
}
