package souther.compiler.inputs;

import souther.compiler.types.BindingId;

import java.util.Objects;

/**
 * A name as a walk came to it: the place that binds it, and the binding made there on the way to the
 * reading it was met in ({@link InputReads#met}).
 *
 * <p>Three things are told apart, each by what it is. The place in a tree that binds a name is a
 * {@link BindingId}, and is one however often it is passed. The binding made there on one passing is
 * this: a body two calls enter binds its parameter twice, to a value each. And whether two bindings
 * hold the same is whether what they hold is equal ({@link WhatANameIs}), however each was made.
 *
 * <p>A walk that follows names stops where it comes round to a name it has met, and it is this it
 * has met. A walk that remembered the place alone would take the parameter of a second call for the
 * one of the first, and leave what the second was handed unread: how much is read of
 * {@code f(f(x))} would turn on whether {@code f} was called or written out.
 *
 * <p>Told from another by which binding it is, not by what that holds. It is what a walk remembers
 * and no part of any answer.
 */
public final class NameMet {

    private final BindingId name;
    private final Object madeBy;

    /**
     * The name {@code name} as {@code madeBy} bound it.
     *
     * @param madeBy the binding as it was made, or what stands for one where nothing on the way
     *               bound the name: which entering of its body it is met in
     */
    NameMet(BindingId name, Object madeBy) {
        this.name = Objects.requireNonNull(name, "a name is bound somewhere");
        this.madeBy = madeBy;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NameMet that && madeBy == that.madeBy && name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return 31 * name.hashCode() + System.identityHashCode(madeBy);
    }

    @Override
    public String toString() {
        return name.toString();
    }
}
