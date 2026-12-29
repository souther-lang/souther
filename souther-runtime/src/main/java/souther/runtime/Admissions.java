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
 * <p>Every part asks for its own carrier before anything else: a part that keeps the value asks
 * that its class is one no host can have made ({@link #carrier}), and one that rebuilds it asks only
 * what kind of thing it is, since nothing of it is kept. That is what lets a union be a chain
 * of members tried in turn ({@link #either}): the last member's part refuses what no member is, and
 * nothing has to stand at the end of the chain to say so.
 *
 * <p>A value the domain built is not handed to these. Which values are is the compiler's to say,
 * from where the value comes from; nothing about the value itself says it, since anything here can
 * be called by a host with whatever it likes.
 */
public final class Admissions {

    private Admissions() {}

    /**
     * {@code value} where it is a {@code carrier} — a value whose class says all there is to its
     * type, kept as the host made it: a number, a decimal, a date, an instant, a value of a declared
     * type.
     *
     * <p>Kept as it is, so its class has to be one no host can have made: the carrier itself, or a
     * class a sealed carrier permits. A subclass of an open carrier — a {@code BigDecimal} whose
     * {@code compareTo} answers what the host likes, and changes its answer later — is a value of
     * another type wearing the carrier's name, and is refused. A sealed carrier the compiler hands
     * here is closed all the way down: the classes it permits are final, or sealed and closed in
     * turn.
     */
    public static Object carrier(Class<?> carrier, @Nullable Object value) {
        Object held = present(carrier, value);
        if (held.getClass() != carrier && !(carrier.isSealed() && carrier.isInstance(held))) {
            throw notAdmitted("a " + held.getClass().getName()
                    + " crossed into the domain where a " + carrier.getName() + " was owed");
        }
        return held;
    }

    /** What a crossing ends with where what a host handed over is no value of the type owed. */
    static ConstraintViolation notAdmitted(String said) {
        return new ConstraintViolation(ViolationReason.NOT_ADMITTED, said);
    }

    /** {@code value} where it is any {@code kind} at all, for a part that rebuilds what it is
     *  handed into a value of the runtime's and keeps nothing of the host's. */
    private static Object rebuiltFrom(Class<?> kind, @Nullable Object value) {
        Object held = present(kind, value);
        if (!kind.isInstance(held)) {
            throw notAdmitted("a " + held.getClass().getName()
                    + " crossed into the domain where a " + kind.getName() + " was owed");
        }
        return held;
    }

    private static Object present(Class<?> owed, @Nullable Object value) {
        if (value == null) {
            throw notAdmitted("a null crossed into the domain where a "
                    + owed.getName() + " was owed");
        }
        return value;
    }

    /** A {@code Time} or a {@code DateTime}: a {@code carrier} holding no fraction of a second
     *  ({@code [#a-local-temporal-is-held-to-the-second]}), which a value read back would drop. */
    public static Object toTheSecond(Class<?> carrier, @Nullable Object value) {
        Object held = carrier(carrier, value);
        if (!Temporals.toTheSecond(held)) {
            throw notAdmitted("a " + carrier.getName() + " crossed into the domain"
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
        return list(element, value, checkpoint, Capacity.MOST_ELEMENTS);
    }

    /** {@link #list(Function, Object)} for a {@code List} of {@code most} elements at most: this is
     *  what a test that cannot build one that full asks of it. */
    static Object list(Function<Object, Object> element, @Nullable Object value,
                       WorkCheckpoint checkpoint, long most) {
        PersistentVector.Builder<Object> out =
                new PersistentVector.Builder<>(Filling.whatAHostHandedOver(most));
        for (Object each : (Collection<?>) rebuiltFrom(List.class, value)) {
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
        return set(element, value, checkpoint, Capacity.MOST_ELEMENTS);
    }

    /** {@link #set(Function, Object)} for a {@code Set} of {@code most} elements at most, for the
     *  reason {@link #list(Function, Object, WorkCheckpoint, long)} is. */
    static Object set(Function<Object, Object> element, @Nullable Object value,
                      WorkCheckpoint checkpoint, long most) {
        PersistentHashMap.Builder<Object, Object> out =
                new PersistentHashMap.Builder<>(Filling.whatAHostHandedOver(most), checkpoint);
        for (Object each : (Set<?>) rebuiltFrom(Set.class, value)) {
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
        return map(key, value, map, checkpoint, Capacity.MOST_ELEMENTS);
    }

    /** {@link #map(Function, Function, Object)} for a {@code Map} of {@code most} entries at most,
     *  for the reason {@link #list(Function, Object, WorkCheckpoint, long)} is. */
    static Object map(Function<Object, Object> key, Function<Object, Object> value,
                      @Nullable Object map, WorkCheckpoint checkpoint, long most) {
        PersistentHashMap.Builder<Object, Object> out =
                new PersistentHashMap.Builder<>(Filling.whatAHostHandedOver(most), checkpoint);
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) rebuiltFrom(Map.class, map)).entrySet()) {
            checkpoint.pass();
            Object admitted = key.apply(entry.getKey());
            switch (out.admit(admitted, value.apply(entry.getValue()))) {
                case ADMITTED -> { }
                case SAME_KEY -> throw notAdmitted("two keys of a map crossing into the domain are"
                        + " one key: " + admitted);
                case NO_PLACE -> throw notAdmitted("a map crossing into the domain has more keys"
                        + " than the " + most + " a Map holds");
            }
        }
        return out.build();
    }

    /** An optional: a {@code Some}'s value through {@code element}; a {@code None} as it is. */
    public static Object option(Function<Object, Object> element, @Nullable Object value) {
        return rebuiltFrom(Option.class, value) instanceof Option.Some<?> some
                ? Option.some(element.apply(some.value()))
                : Option.none();
    }

    /** A member of a union: through {@code admitted} where {@code value} is a {@code member}, and
     *  through {@code otherwise} — the rest of the union's members — where it is not. */
    public static Object either(Class<?> member, Function<Object, Object> admitted,
                                Function<Object, Object> otherwise, @Nullable Object value) {
        if (value == null) {
            throw notAdmitted("a null crossed into the domain where a member of a union"
                    + " was owed");
        }
        return member.isInstance(value) ? admitted.apply(value) : otherwise.apply(value);
    }
}
