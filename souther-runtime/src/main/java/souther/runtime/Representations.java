package souther.runtime;

import org.jspecify.annotations.Nullable;
import souther.exact.ExactDecimals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The order a boundary writes a collection's members in, and it is the order of their <em>external
 * representations</em> — not of the Souther values behind them. A {@code Set}'s element is only
 * required to answer equality, so most of them have no ordering at all (the compiler's
 * {@code Ordering} finds one for seven primitives, a value one enumeration orders, and a newtype
 * over either, and for nothing else); ordering by what is written instead is defined for
 * every member a boundary can carry, because having an external representation is what being a
 * boundary type means.
 *
 * <p>The law the rest of it rests on: <strong>comparing two forms answers zero exactly when they are
 * the same JSON value.</strong> Same, there, treats an object's member order as insignificant and
 * everything else as significant — an array's order is part of what it is, and so is the form a
 * number is written in. Without that last part two members that no comparison separates would keep
 * whatever order the trie handed them, which is the construction history this class exists to
 * remove. {@link #canonicalNumber} means the encoders never hand it two forms of one amount, so the
 * tie-break there is what leaves the order total for any pair rather than only for the expected
 * ones.
 *
 * <p>An object's member order is ignored so that the comparison does not depend on the thing it is
 * used to decide. Reading members in key order is what makes the answer independent of who produced
 * the value. Two forms this class calls the same are nonetheless written byte for byte the same,
 * because the members being compared are of one type — an array's members are a {@code Set<T>}'s and
 * so are all {@code T}, and a sum's cases are told apart by the discriminator they carry — and one
 * type's members are written in one order: a data's in declaration order, a map's in key order.
 *
 * <p>Who moves what, because it is easy to read one of these as another:
 *
 * <ul>
 *   <li>{@link #sortedObject} reorders its own members and does not touch what they hold.
 *   <li>{@link #compareExternalForms} descends into members and reorders nothing.
 *   <li>A nested {@code Set} or {@code Map} is already sorted by its own encoder before it arrives.
 *   <li>A product data's fields stay in declaration order. That is a different contract and this
 *       class does not have an opinion about it.
 * </ul>
 *
 * <p>The forms are the closed set the encoders emit: {@code null}, a {@code Boolean}, a {@code Long}
 * or {@code BigDecimal}, a {@code String} (a temporal is written as one), a {@code List} and a
 * {@code Map}. Anything else is refused rather than given some order, because a carrier that reached
 * here unrecognised means the codec contract broke, and a silently wrong order is the one failure
 * that would not be noticed.
 */
public final class Representations {

    private static final int NULL = 0;
    private static final int FALSE = 1;
    private static final int TRUE = 2;
    private static final int NUMBER = 3;
    private static final int STRING = 4;
    private static final int ARRAY = 5;
    private static final int OBJECT = 6;

    private Representations() {}

    /**
     * The amount, written the one way an amount is written. Scale records how a number was written
     * and not how much it is — the language drops it from identity (spec {@code [#primitives]}) —
     * so a boundary that kept it would write two equal values two ways.
     *
     * <p>{@code stripTrailingZeros} alone is not the form: it answers {@code 1E+2} for a hundred,
     * and a hundred is written {@code 100}. A negative scale is what an exponent is, so setting the
     * scale back to zero is what asks for the digits.
     *
     * <p>Which is bounded, because asking for the digits is what an exponent lets a caller not pay
     * for: {@code 1E+1000000} is eleven characters and a million and one digits, so spelling every
     * amount out would let a small input ask for an arbitrarily large one. The cut is
     * {@link ExactDecimals#MAX_SPELT_OUT_DIGITS}, and it falls on the amount rather than on the value
     * that carried it — the two forms of one amount reach the same side of it, which is what keeps
     * this a function of the amount.
     */
    public static BigDecimal canonicalNumber(BigDecimal amount) {
        return canonicalNumber(amount, WorkCheckpoint.NONE);
    }

    /** {@link #canonicalNumber(BigDecimal)}, paying for the zeros taken off to {@code checkpoint}.
     *  What is spelled out after that is no more than {@link ExactDecimals#MAX_SPELT_OUT_DIGITS}. */
    public static BigDecimal canonicalNumber(BigDecimal amount, WorkCheckpoint checkpoint) {
        BigDecimal stripped = DecimalMath.leastDigits(amount, checkpoint);
        if (stripped.scale() >= 0) {
            return stripped;
        }
        // in long, because a scale at the floor asks for more digits than an int can count
        long allowed = ExactDecimals.MAX_SPELT_OUT_DIGITS + (long) stripped.scale();
        return ExactDecimals.hasAtMostDigits(stripped, allowed) ? stripped.setScale(0) : stripped;
    }

    /** The members of an encoded array, in ascending order of their own external representation. */
    public static Object sortedArray(@Nullable Object encoded) {
        return sortedArray(encoded, WorkCheckpoint.NONE);
    }

    /** {@link #sortedArray(Object)}, passing {@code checkpoint} once for each comparison and inside
     *  each, as the members are compared. */
    public static Object sortedArray(@Nullable Object encoded, WorkCheckpoint checkpoint) {
        if (!(encoded instanceof List<?> members)) {
            throw notAnExternalForm(encoded);
        }
        return sortedMembers(members, checkpoint);
    }

    /** The members of an encoded object, in ascending order of their keys. */
    public static Object sortedObject(@Nullable Object encoded) {
        return sortedObject(encoded, WorkCheckpoint.NONE);
    }

    /** {@link #sortedObject(Object)}, passing {@code checkpoint} once for each member and each
     *  comparison of two keys, and inside it. */
    public static Object sortedObject(@Nullable Object encoded, WorkCheckpoint checkpoint) {
        if (!(encoded instanceof Map<?, ?> members)) {
            throw notAnExternalForm(encoded);
        }
        return byKey(members, checkpoint);
    }

    /**
     * Where {@code a} is written relative to {@code b}: {@code null} first, then {@code false},
     * {@code true}, numbers, strings, arrays and objects. Numbers compare as amounts and then by the
     * form they are written in; strings by scalar value, the language's own order on them
     * ({@link Strings#compare}); arrays element by element with the shorter one first; objects as
     * their members read in key order.
     */
    public static int compareExternalForms(@Nullable Object a, @Nullable Object b) {
        return compare(a, b, null, WorkCheckpoint.NONE);
    }

    /** {@link #compareExternalForms(Object, Object)}, passing {@code checkpoint} once for each member
     *  compared and inside each. */
    public static int compareExternalForms(@Nullable Object a, @Nullable Object b, WorkCheckpoint checkpoint) {
        return compare(a, b, null, checkpoint);
    }

    private static int compare(@Nullable Object a, @Nullable Object b, @Nullable KeyOrders orders,
                               WorkCheckpoint checkpoint) {
        int form = rank(a);
        int other = rank(b);
        if (form != other) {
            return Integer.compare(form, other);
        }
        if (a == null || b == null) {
            // the ranks agree, so both are null: the rank is the whole of what a null is
            return 0;
        }
        return switch (form) {
            case NULL, FALSE, TRUE -> 0;
            case NUMBER -> compareNumbers(a, b, checkpoint);
            case STRING -> Strings.compare((String) a, (String) b, checkpoint);
            case ARRAY -> compareArrays((List<?>) a, (List<?>) b, orders, checkpoint);
            default -> compareObjects((Map<?, ?>) a, (Map<?, ?>) b, orders, checkpoint);
        };
    }

    /**
     * Whether the two are written the same, answered on its own terms rather than by asking
     * {@link #compareExternalForms} for a zero, so that the two are a check on each other. That is
     * the whole of what it is for, so it is not public: what a boundary needs is the order.
     *
     * <p>It takes no shortcut for two references that are the same object. One would be right about
     * the answer and wrong about the domain — a container may be a form this class writes while what
     * it holds is not — and stopping at the outside would accept, at one entry point, what the other
     * refuses.
     */
    static boolean representationEquals(@Nullable Object a, @Nullable Object b) {
        int form = rank(a);
        if (form != rank(b)) {
            return false;
        }
        if (a == null || b == null) {
            // the ranks agree, so both are null: the rank is the whole of what a null is
            return true;
        }
        return switch (form) {
            case NULL, FALSE, TRUE -> true;
            case NUMBER -> asWritten(a).equals(asWritten(b));
            case STRING -> a.equals(b);
            case ARRAY -> sameArray((List<?>) a, (List<?>) b);
            default -> sameObject((Map<?, ?>) a, (Map<?, ?>) b);
        };
    }

    private static int rank(@Nullable Object v) {
        return switch (v) {
            case null -> NULL;
            case Boolean b -> b ? TRUE : FALSE;
            case Long _ -> NUMBER;
            case BigDecimal _ -> NUMBER;
            case String _ -> STRING;
            case List<?> _ -> ARRAY;
            case Map<?, ?> _ -> OBJECT;
            default -> throw notAnExternalForm(v);
        };
    }

    /**
     * The amount decides, and where it cannot, the form does. Two {@code Decimal}s that differ only
     * in scale are one amount (the language drops scale from identity) and two numbers on the wire,
     * so leaving them tied would let whichever arrived first stay first.
     */
    private static int compareNumbers(Object a, Object b, WorkCheckpoint checkpoint) {
        if (a instanceof Long x && b instanceof Long y) {
            return Long.compare(x, y);
        }
        int byAmount = (int) DecimalMath.compare(asAmount(a), asAmount(b), checkpoint);
        if (byAmount != 0) {
            return byAmount;
        }
        if (checkpoint != WorkCheckpoint.NONE) {
            // Each is written out, which turns its digits into text.
            long bits = Math.max(HostWork.bits(asAmount(a)), HostWork.bits(asAmount(b)));
            checkpoint.spend(2 * HostWork.product(bits, bits));
        }
        return asWritten(a).compareTo(asWritten(b));
    }

    private static BigDecimal asAmount(Object number) {
        return number instanceof BigDecimal d ? d : BigDecimal.valueOf((Long) number);
    }

    /** What the encoder writes for this number — which is what each carrier's own toString is. */
    private static String asWritten(Object number) {
        return number.toString();
    }

    private static int compareArrays(List<?> a, List<?> b, @Nullable KeyOrders orders,
                                     WorkCheckpoint checkpoint) {
        Iterator<?> xs = a.iterator();
        Iterator<?> ys = b.iterator();
        while (xs.hasNext() && ys.hasNext()) {
            checkpoint.pass();
            int c = compare(xs.next(), ys.next(), orders, checkpoint);
            if (c != 0) {
                return c;
            }
        }
        return Integer.compare(a.size(), b.size());
    }

    private static int compareObjects(Map<?, ?> a, Map<?, ?> b, @Nullable KeyOrders orders,
                                      WorkCheckpoint checkpoint) {
        List<String> xs = keysOf(a, orders, checkpoint);
        List<String> ys = keysOf(b, orders, checkpoint);
        for (int i = 0; i < Math.min(xs.size(), ys.size()); i++) {
            checkpoint.pass();
            int byKey = Strings.compare(xs.get(i), ys.get(i), checkpoint);
            if (byKey != 0) {
                return byKey;
            }
            int byValue = compare(a.get(xs.get(i)), b.get(ys.get(i)), orders, checkpoint);
            if (byValue != 0) {
                return byValue;
            }
        }
        return Integer.compare(xs.size(), ys.size());
    }

    private static boolean sameArray(List<?> a, List<?> b) {
        if (a.size() != b.size()) {
            return false;
        }
        Iterator<?> xs = a.iterator();
        Iterator<?> ys = b.iterator();
        while (xs.hasNext()) {
            if (!representationEquals(xs.next(), ys.next())) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameObject(Map<?, ?> a, Map<?, ?> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (Map.Entry<?, ?> e : a.entrySet()) {
            requireKey(e.getKey());
            // containsKey rather than a null from get: a member that is written null and a member
            // that is not there are two different objects, and get cannot tell them apart
            if (!b.containsKey(e.getKey()) || !representationEquals(e.getValue(), b.get(e.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /** The members in order, in a host list: an external form can hold {@code null}, which a
     *  {@code List} of the language cannot, and the members arrived as one host list already, so a
     *  copy as long as it has a place wherever it did. */
    private static List<Object> sortedMembers(List<?> members, WorkCheckpoint checkpoint) {
        List<Object> out = new ArrayList<>(members);
        KeyOrders orders = new KeyOrders(checkpoint);
        out.sort((a, b) -> {
            checkpoint.pass();
            return compare(a, b, orders, checkpoint);
        });
        return out;
    }

    /**
     * The key order each object is read in, remembered for the length of one sort. A sort asks about
     * the same member O(log n) times and reads it the same way every time, so working the order out
     * per comparison is the sort's cost over again — and it is the whole of it for a member that is
     * an object, which every member of a {@code Set} of data is.
     *
     * <p>Kept by identity, not by equality: two members that are written the same are still two
     * objects, and asking whether they are equal is the question being answered. The map is made on
     * first use, so a {@code Set} of strings or numbers never allocates one.
     */
    private static final class KeyOrders {

        private final WorkCheckpoint checkpoint;
        private @Nullable Map<Object, List<String>> known;

        KeyOrders(WorkCheckpoint checkpoint) {
            this.checkpoint = checkpoint;
        }

        List<String> of(Map<?, ?> members) {
            Map<Object, List<String>> cache = known;
            if (cache == null) {
                cache = new IdentityHashMap<>();
                known = cache;
            }
            return cache.computeIfAbsent(members, m -> sortedKeys((Map<?, ?>) m, checkpoint));
        }
    }

    private static List<String> keysOf(Map<?, ?> members, @Nullable KeyOrders orders,
                                       WorkCheckpoint checkpoint) {
        return orders == null ? sortedKeys(members, checkpoint) : orders.of(members);
    }

    private static Map<String, Object> byKey(Map<?, ?> members, WorkCheckpoint checkpoint) {
        List<String> keys = sortedKeys(members, checkpoint);
        Map<String, Object> out = LinkedHashMap.newLinkedHashMap(keys.size());
        for (String key : keys) {
            checkpoint.pass();
            out.put(key, members.get(key));
        }
        return out;
    }

    private static List<String> sortedKeys(Map<?, ?> members, WorkCheckpoint checkpoint) {
        PersistentVector.Builder<String> keys = new PersistentVector.Builder<>(Filling.AN_ANSWER);
        for (Object key : members.keySet()) {
            checkpoint.pass();
            keys.add(requireKey(key));
        }
        return Sorting.stably(keys.build(), (a, b) -> Strings.compare(a, b, checkpoint), checkpoint);
    }

    /** A boundary object is keyed by strings, so a key that is not one means the codec broke. */
    private static String requireKey(@Nullable Object key) {
        if (key instanceof String s) {
            return s;
        }
        throw notAnExternalForm(key == null ? "a null key" : key);
    }

    /** One refusal, so a carrier the encoders do not emit is reported the same wherever it lands. */
    private static IllegalStateException notAnExternalForm(@Nullable Object v) {
        return new IllegalStateException("not a Souther external representation: " + switch (v) {
            case null -> "nothing at all";     // null is a form, but it is not an array or an object
            case String said -> said;          // a phrase from the caller, not a value's own class
            default -> v.getClass();
        });
    }
}
