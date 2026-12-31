package souther.compiler.partition;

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
 * that cannot bear on one another, or says what a conclusion was drawn from asks it of this, and
 * never of the binding or of the statement alone.
 *
 * <p>Of one way. What two ways say of a value of a run is said of two values, and is put together
 * once each way has said what follows of the input ({@link WhatEveryWayStates}).
 */
sealed interface OneValue {

    /** The value of the input at {@code path}, which is one for a whole row. */
    record At(TermPath path) implements OneValue {}

    /**
     * The value {@code binding} holds where {@code condition} is met: a condition is met at one
     * application, and what another condition reads of the binding may be read at another.
     */
    record OfARun(ConditionOccurrence condition, Quantity.OfABinding binding)
            implements OneValue {}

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
