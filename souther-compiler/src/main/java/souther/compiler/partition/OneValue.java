package souther.compiler.partition;

import souther.compiler.identity.DecidedByTheRest;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.Quantity;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * One value that conditions on a way are about: two of them say something together only where they
 * are about one value, and this is what says whether they are.
 *
 * <p>Neither where a condition is written nor what it states says so. Two copies of the model's
 * code write one statement in one place and are each met at an application of its own, where one
 * binding holds two values. So whoever reads two statements beside each other, parts the choices
 * that cannot bear on one another, keeps what two ways share, or says what a conclusion was drawn
 * from asks it of this, and never of the binding or of the statement alone.
 */
sealed interface OneValue {

    /** The value of the input at {@code path}, which is one for a whole row. */
    record At(TermPath path) implements OneValue {}

    /** The value {@code binding} holds at the application {@code where} is. */
    record OfARun(Application where, Quantity.OfABinding binding) implements OneValue {

        /** The value that is this on one way and {@code other}, of the same binding, on another. */
        OfARun orOnAnotherWay(OfARun other) {
            return equals(other) ? this : new OfARun(new Either(where, other.where), binding);
        }

        /** Whether this is {@code other}, or is it on one of the ways this is of. */
        boolean isOnSomeWay(OfARun other) {
            return binding.equals(other.binding) && where.isOnSomeWay(other.where);
        }
    }

    /** An application of the code, where a binding holds one value. */
    sealed interface Application {

        /** Whether this is {@code other}, or is it on one of the ways this is of. */
        default boolean isOnSomeWay(Application other) {
            Application here = this;
            while (here instanceof Either either && !here.equals(other)) {
                if (either.other.isOnSomeWay(other)) {
                    return true;
                }
                here = either.one;
            }
            return here.equals(other);
        }
    }

    /** Where {@code condition} is met: a condition is met at one application, and what another
     *  condition reads of a binding may be read at another. */
    record Met(ConditionOccurrence condition) implements Application {}

    /**
     * The application that is {@code one} on one way and {@code other} on another, for what is said
     * whichever of the two a row takes. Two values are one there only where they are one on each.
     *
     * <p>Ways are put together one after another, so {@code one} is as deep as there were ways:
     * hashed when it is made, and gone along and not down into.
     */
    record Either(Application one, Application other, @DecidedByTheRest int hash)
            implements Application {

        public Either {
            hash = 31 * one.hashCode() + other.hashCode();
        }

        Either(Application one, Application other) {
            this(one, other, 0);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object o) {
            Object here = this;
            Object there = o;
            while (here instanceof Either mine && there instanceof Either theirs
                    && here != there) {
                if (mine.hash != theirs.hash || !mine.other.equals(theirs.other)) {
                    return false;
                }
                here = mine.one;
                there = theirs.one;
            }
            return here == there || (here instanceof Met && here.equals(there));
        }

        /** The applications in the order the ways were put together. */
        @Override
        public String toString() {
            StringBuilder out = new StringBuilder("]");
            Application here = this;
            while (here instanceof Either either) {
                out.insert(0, ", " + either.other);
                here = either.one;
            }
            return out.insert(0, "Either[" + here).toString();
        }
    }

    /** Each of {@code paths} as the value there. */
    static Set<OneValue> at(Set<TermPath> paths) {
        Set<OneValue> out = new LinkedHashSet<>();
        paths.forEach(path -> out.add(new At(path)));
        return Collections.unmodifiableSet(out);
    }

    /** Whether what is said of this may say something of {@code other}: what is asked of a value
     *  of the input is asked of what is inside it, and of it narrowed to a case
     *  ({@link TermPath#bearsOn}). */
    default boolean bearsOn(OneValue other) {
        return (this instanceof At(TermPath here) && other instanceof At(TermPath there))
                ? here.bearsOn(there) : equals(other);
    }
}
