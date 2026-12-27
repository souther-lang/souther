package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The positions of what one variable of an application is that are other variables'.
 *
 * <p>Each position of a type is decided on its own, so a position another variable stands at takes
 * nothing from those beside it: what is said there is said of that variable
 * ({@link VariablesTogether}), and what is said anywhere else is weighed as it is where nothing is
 * open.
 *
 * @param at a type holding the variable at each of those positions; what it holds at any other says
 *           nothing
 */
record PositionsOfOthers(Type at) {

    static boolean holdsAVariable(Type type) {
        return Type.mentions(type, each -> each instanceof Type.MetaVar);
    }

    static Set<Type.MetaVar> variablesIn(Type type) {
        Set<Type.MetaVar> variables = new LinkedHashSet<>();
        Type.mentions(type, each -> {
            if (each instanceof Type.MetaVar variable) {
                variables.add(variable);
            }
            return false;   // a collector, not a test: every position is visited
        });
        return Collections.unmodifiableSet(variables);
    }

    Set<Type.MetaVar> variables() {
        return variablesIn(at);
    }

    /** What {@code type}, null being nothing, says where {@code variable} stands, or null where it
     *  says nothing there. */
    Type said(Type type, Type.MetaVar variable) {
        return type == null ? null : said(type, at, variable);
    }

    private static Type said(Type type, Type at, Type.MetaVar variable) {
        if (at.equals(variable)) {
            return type instanceof Type.Nothing ? null : type;
        }
        Type[] there = {null};
        if (Type.ofOneShape(type, at)) {
            Type.everyPaired(type, at, (is, here) -> {
                there[0] = said(is, here, variable);
                return there[0] == null;
            });
        }
        return there[0];
    }

    /** {@code type} saying nothing at any of them. */
    Type without(Type type) {
        return without(type, at);
    }

    private static Type without(Type type, Type at) {
        return at instanceof Type.MetaVar ? Type.NOTHING
                : Type.ofOneShape(type, at) ? Type.zipped(type, at, PositionsOfOthers::without)
                        : type;
    }

    /** {@code type} with the variable at each of them. */
    Type with(Type type) {
        return with(type, at);
    }

    private static Type with(Type type, Type at) {
        return at instanceof Type.MetaVar ? at
                : Type.ofOneShape(type, at) ? Type.zipped(type, at, PositionsOfOthers::with) : type;
    }
}
