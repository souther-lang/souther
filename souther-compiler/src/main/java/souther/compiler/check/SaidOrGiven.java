package souther.compiler.check;

import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What a reading says, one thing at a time: what a use gives, or all that another reading said. */
sealed interface SaidOrGiven {

    /** A use giving {@code parameter} a value of type {@code given}. */
    record Gave(OneTypeForABinding.Parameter parameter, Type given) implements SaidOrGiven {}

    /**
     * What one reading of something in a body said of the functions the body binds: what it gave
     * them, and what of them it rests on.
     *
     * <p>What was read once and answered to each that asked is one of these, and stands as that in
     * what each of those said: it is never written out into them. A body applied at many places
     * rests on a function once, however many of those there are.
     *
     * <p>It is written to while what it is of is being read, and while a reading that was tried
     * there is being put back. Whoever holds it after that ({@link WhatIsSaid}) reads it as it then
     * is.
     */
    final class Said implements SaidOrGiven {

        private final List<SaidOrGiven> entries = new ArrayList<>();
        private final List<Said> restsOn = new ArrayList<>();
        private final Set<BindingId> asked = new HashSet<>();
        private final Set<BindingId> bodies = new HashSet<>();

        /** Says {@code entry} here, after what is said. */
        void says(SaidOrGiven entry) {
            entries.add(entry);
        }

        /** Puts back what was said here last. What that rested on was read to find it did not hold,
         *  and so is rested on all the same. */
        void putsBackTheLast() {
            if (entries.removeLast() instanceof Said dropped) {
                restsOn(dropped);
            }
        }

        /** Says that this rests on what {@code other} does, and gives nothing that gave. */
        void restsOn(Said other) {
            restsOn.add(other);
        }

        /** Says that this rests on what is known of {@code function}. */
        void asks(BindingId function) {
            asked.add(function);
        }

        /** Says that this rests on what the body of {@code function} comes to. */
        void asksTheBodyOf(BindingId function) {
            bodies.add(function);
        }

        /** What was given and said here, in the order it was. */
        List<SaidOrGiven> entries() {
            return Collections.unmodifiableList(entries);
        }

        /** The functions this rests itself on what is known of. */
        Set<BindingId> asked() {
            return Collections.unmodifiableSet(asked);
        }

        /** The functions whose bodies this rests on itself. */
        Set<BindingId> bodies() {
            return Collections.unmodifiableSet(bodies);
        }

        /** What else was said that this rests on, each once. */
        Set<Said> others() {
            Set<Said> others = new LinkedHashSet<>(restsOn);
            for (SaidOrGiven each : entries) {
                if (each instanceof Said said) {
                    others.add(said);
                }
            }
            return Collections.unmodifiableSet(others);
        }
    }
}
