package souther.compiler.inputs;

import souther.compiler.check.ElementBindings;
import souther.compiler.types.ValueName;

import java.util.Objects;

/**
 * What is known of a body wherever in it a reading stands: the same however many names were bound on
 * the way there.
 *
 * <p>Apart from the names, because it is one value for all of them. Most of what it holds are the
 * trees of the body and of the values it builds, which are worth hashing once.
 */
final class BodyRead {

    /** What the operations of the language in the body hand their closures, and what each binding
     *  of it holds. */
    private final ElementBindings elements;
    /** What the values built here are defined as, and where a definition is read: whichever tree
     *  this is of, the definitions are in the one an analysis reads. */
    private final ValueDefinitions values;
    /** Whether an operation the language defines the meaning of is left standing in this tree. */
    private final boolean callsStand;
    /** What the declarations put under the parameters. */
    private final DeclaredInput declared;
    /** The behaviors a row stands in for. */
    private final souther.compiler.carrier.Membership<ValueName.Behavior> dependencies;
    /** {@link #hashCode}, worked out the first time it is asked; nought where it has not been. */
    private int hash;

    BodyRead(ElementBindings elements, ValueDefinitions values, boolean callsStand,
             DeclaredInput declared,
             souther.compiler.carrier.Membership<ValueName.Behavior> dependencies) {
        this.elements = elements;
        this.values = Objects.requireNonNull(values,
                "a reading says what the values it meets are defined as, if none");
        this.callsStand = callsStand;
        this.declared = declared;
        this.dependencies = Objects.requireNonNull(dependencies,
                "a body says which calls a row stands in for, if none");
    }

    ElementBindings elements() {
        return elements;
    }

    ValueDefinitions values() {
        return values;
    }

    boolean callsStand() {
        return callsStand;
    }

    DeclaredInput declared() {
        return declared;
    }

    souther.compiler.carrier.Membership<ValueName.Behavior> dependencies() {
        return dependencies;
    }

    /** The same, with {@code elements} for what is handed its closures. */
    BodyRead holding(ElementBindings elements) {
        return new BodyRead(elements, values, callsStand, declared, dependencies);
    }

    /**
     * The same, where another body is read as well, the one a call names or a rule is: what that
     * one binds to the elements of what, beside what this one does. Its bindings are its own, so
     * none of them is one of these, and the values it builds are defined beside the ones this one
     * does. It is held in the tree that keeps the language's operations standing as calls.
     */
    BodyRead entering(ElementBindings called) {
        return new BodyRead(elements.and(called), values.and(called), true, declared,
                dependencies);
    }

    /** The same, where a row stands in for no call. */
    BodyRead standingNothingIn() {
        return new BodyRead(elements, values, callsStand, declared,
                souther.compiler.carrier.Membership.none());
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof BodyRead that && callsStand == that.callsStand
                && hashCode() == that.hashCode()
                && declared.equals(that.declared)
                && dependencies.equals(that.dependencies)
                && elements.equals(that.elements)
                && values.equals(that.values));
    }

    @Override
    public int hashCode() {
        int h = hash;
        if (h == 0) {
            h = Objects.hash(elements, values, callsStand, declared, dependencies);
            hash = h;
        }
        return h;
    }
}
