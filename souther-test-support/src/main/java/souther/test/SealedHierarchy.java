package souther.test;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The types under a sealed type, read off what it permits, all the way down: a permitted type that
 * is itself sealed is descended into, however deep the hierarchy is.
 *
 * <p>A test that reads a hierarchy one level, or two written out, holds what the hierarchy is today
 * and counts an intermediate sealed type added later as if it were an arm. Asked here, the depth is
 * the types' and not the test's.
 */
public final class SealedHierarchy {

    private SealedHierarchy() {
    }

    /** The types under {@code type} that permit nothing further: the arms a value is one of. */
    public static Set<Class<?>> leaves(Class<?> type) {
        Set<Class<?>> out = new LinkedHashSet<>();
        for (Class<?> each : permitted(type)) {
            if (each.isSealed()) {
                out.addAll(leaves(each));
            } else {
                out.add(each);
            }
        }
        return out;
    }

    /** Every type under {@code type}, a sealed one between it and the leaves included. */
    public static Set<Class<?>> under(Class<?> type) {
        Set<Class<?>> out = new LinkedHashSet<>();
        for (Class<?> each : permitted(type)) {
            out.add(each);
            if (each.isSealed()) {
                out.addAll(under(each));
            }
        }
        return out;
    }

    private static Class<?>[] permitted(Class<?> type) {
        if (!type.isSealed()) {
            throw new IllegalArgumentException(type.getName() + " is not sealed, so nothing is under it");
        }
        return type.getPermittedSubclasses();
    }
}
