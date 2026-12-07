package souther.runtime;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * What a value a host hands over has to be to enter the domain as a value of its type, one part per
 * kind of type (spec {@code [#jvm-nullness]}, {@code [#what-crosses-the-boundary-has-an-external-representation]}).
 *
 * <p>The compiler composes the parts for a type once, at the crossing, from the type's structure: a
 * container's part is handed the part of what it holds. Each part answers the value as the runtime
 * represents that type — a list, set and map rebuilt into the runtime's own collections, so that
 * nothing the host still holds reaches into it, and their members admitted by the parts they were
 * handed — or refuses it with a {@link ConstraintViolation}. A {@code null} is refused everywhere:
 * no value of any type is one.
 *
 * <p>Every part asks for its own carrier before anything else. That is what lets a union be a chain
 * of members tried in turn ({@link #either}): the last member's part refuses what no member is, and
 * nothing has to stand at the end of the chain to say so.
 *
 * <p>A value the domain built is not handed to these. Which values are is the compiler's to say,
 * from where the value comes from; nothing about the value itself says it, since anything here can
 * be called by a host with whatever it likes.
 */
public final class Admissions {

    private Admissions() {}

    /** {@code value} where it is a {@code carrier} — a value whose class says all there is to its
     *  type: a number, a decimal, a date, an instant, a value of a declared type. */
    public static Object carrier(Class<?> carrier, @Nullable Object value) {
        if (value == null) {
            throw new ConstraintViolation("a null crossed into the domain where a "
                    + carrier.getName() + " was owed");
        }
        if (!carrier.isInstance(value)) {
            throw new ConstraintViolation("a " + value.getClass().getName()
                    + " crossed into the domain where a " + carrier.getName() + " was owed");
        }
        return value;
    }

    /** A {@code Time} or a {@code DateTime}: a {@code carrier} holding no fraction of a second
     *  ({@code [#a-local-temporal-is-held-to-the-second]}), which a value read back would drop. */
    public static Object toTheSecond(Class<?> carrier, @Nullable Object value) {
        Object held = carrier(carrier, value);
        if (!Temporals.toTheSecond(held)) {
            throw new ConstraintViolation("a " + carrier.getName() + " crossed into the domain"
                    + " holding a fraction of a second, which it does not hold: " + held);
        }
        return held;
    }

    /** A {@code String}, as {@link Strings#admit} lets text in. */
    public static Object text(@Nullable Object value) {
        return text(value, WorkCheckpoint.NONE);
    }

    /** {@link #text(Object)}, passing {@code checkpoint} as the text is read. */
    public static Object text(@Nullable Object value, WorkCheckpoint checkpoint) {
        return Strings.admit((String) carrier(String.class, value), checkpoint);
    }

    /** A {@code List}: each element through {@code element}, in order, into a list of the
     *  runtime's. */
    public static Object list(Function<Object, Object> element, @Nullable Object value) {
        return list(element, value, WorkCheckpoint.NONE);
    }

    /** {@link #list(Function, Object)}, passing {@code checkpoint} once for each element. */
    public static Object list(Function<Object, Object> element, @Nullable Object value,
                              WorkCheckpoint checkpoint) {
        PersistentVector.Builder<Object> out = new PersistentVector.Builder<>();
        for (Object each : (Collection<?>) carrier(List.class, value)) {
            checkpoint.pass();
            out.add(element.apply(each));
        }
        return out.build();
    }

    /** A {@code Set}: each element through {@code element} into a set of the runtime's, indexed by
     *  the language's equality. Two elements the host's set held apart and the language calls one
     *  are one member: a set says only which values are in it. */
    public static Object set(Function<Object, Object> element, @Nullable Object value) {
        return set(element, value, WorkCheckpoint.NONE);
    }

    /** {@link #set(Function, Object)}, passing {@code checkpoint} once for each element and as
     *  elements are compared. */
    public static Object set(Function<Object, Object> element, @Nullable Object value,
                             WorkCheckpoint checkpoint) {
        PersistentHashMap.Builder<Object, Object> out = new PersistentHashMap.Builder<>(checkpoint);
        for (Object each : (Set<?>) carrier(Set.class, value)) {
            checkpoint.pass();
            out.set(element.apply(each), PersistentHashSet.PRESENT);
        }
        return PersistentHashSet.sealed(out);
    }

    /**
     * A {@code Map}: each key through {@code key} and each value through {@code value}, into a map
     * of the runtime's. Two keys the host's map held apart and the language calls one are refused,
     * whatever their values: the host said it was handing over a map, and keeping either entry
     * would be a map it did not describe. The map being filled is what is asked whether a key is
     * already held, so the equality that refuses is the one that indexes.
     */
    public static Object map(Function<Object, Object> key, Function<Object, Object> value,
                             @Nullable Object map) {
        return map(key, value, map, WorkCheckpoint.NONE);
    }

    /** {@link #map(Function, Function, Object)}, passing {@code checkpoint} once for each entry and
     *  as keys are compared. */
    public static Object map(Function<Object, Object> key, Function<Object, Object> value,
                             @Nullable Object map, WorkCheckpoint checkpoint) {
        PersistentHashMap.Builder<Object, Object> out = new PersistentHashMap.Builder<>(checkpoint);
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) carrier(Map.class, map)).entrySet()) {
            checkpoint.pass();
            Object admitted = key.apply(entry.getKey());
            if (!out.add(admitted, value.apply(entry.getValue()))) {
                throw new ConstraintViolation("two keys of a map crossing into the domain are one"
                        + " key: " + admitted);
            }
        }
        return out.build();
    }

    /** An optional: a {@code Some}'s value through {@code element}; a {@code None} as it is. */
    public static Object option(Function<Object, Object> element, @Nullable Object value) {
        return carrier(Option.class, value) instanceof Option.Some<?> some
                ? Option.some(element.apply(some.value()))
                : Option.none();
    }

    /** A member of a union: through {@code admitted} where {@code value} is a {@code member}, and
     *  through {@code otherwise} — the rest of the union's members — where it is not. */
    public static Object either(Class<?> member, Function<Object, Object> admitted,
                                Function<Object, Object> otherwise, @Nullable Object value) {
        if (value == null) {
            throw new ConstraintViolation("a null crossed into the domain where a member of a union"
                    + " was owed");
        }
        return member.isInstance(value) ? admitted.apply(value) : otherwise.apply(value);
    }
}
