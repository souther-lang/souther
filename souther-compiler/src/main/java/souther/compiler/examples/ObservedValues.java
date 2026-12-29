package souther.compiler.examples;

import souther.compiler.ast.Hir;
import souther.compiler.check.Symbols;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.jvm.GeneratedClasses;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.observe.Limits;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.TypeSymbol;
import souther.runtime.Rational;
import souther.runtime.Tuple;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads a decoded value into the form the compiler owns ({@link ObservedValue}).
 *
 * <p>Here rather than in {@code souther.compiler.observe} because the rules for what a data's fields
 * are — following the {@code ...includes} it composes in, and a newtype's single {@code value} — are
 * {@link NeutralForm}'s, and a second statement of them would drift from the first. This walk is the
 * one {@link NeutralForm#of} makes in the other direction: that one produces the form a decoder reads,
 * this one produces the form a measure reads.
 *
 * <p>The walk never fails. A value it cannot read becomes {@link ObservedValue.Unknown}, which says
 * why, and an observation {@link Limits} stopped becomes {@link ObservedValue.Truncated}, which says
 * that and which of the limits it was — a measure that cannot classify a row has to say so rather
 * than count the row as covering nothing. The second is not the same as a large value: the node
 * budget is one for the whole walk, so a small value observed after a large sibling is truncated
 * as well.
 */
final class ObservedValues {

    private final Symbols symbols;
    private final NeutralForm neutral;
    private final Limits limits;
    /** How many nodes the whole observation may still hold. One budget for the walk, not per subtree. */
    private int budget;

    private final Optionals optionals;

    private ObservedValues(Symbols symbols, NeutralForm neutral, Limits limits,
                           Optionals optionals) {
        this.symbols = symbols;
        this.neutral = neutral;
        this.limits = limits;
        this.budget = limits.maxNodes();
        this.optionals = optionals;
    }

    /** What an optional holding a value is read as. */
    enum Optionals {

        /** The value it holds: what stands at a position a boundary carries, where a value written
         *  on its own is wrapped. */
        READ_THROUGH,

        /** An optional holding that value ({@link ObservedValue.Present}): what a helper answers
         *  with, where a value and an optional holding it are of two types. */
        KEPT
    }

    /** Observes one decoded value under {@code limits}. */
    static ObservedValue of(Object live, Symbols symbols, NeutralForm neutral, Limits limits) {
        return of(live, symbols, neutral, limits, Optionals.READ_THROUGH);
    }

    static ObservedValue of(Object live, Symbols symbols, NeutralForm neutral, Limits limits,
                            Optionals optionals) {
        return new ObservedValues(symbols, neutral, limits, optionals).walk(live, 0);
    }

    private ObservedValue walk(Object live, int depth) {
        // What is walked was built by the evaluation, and is as large as it was built: one node, one
        // counted point, as one time round a loop of the evaluated code is.
        EvaluationContext.tick();
        // Read through, an optional holding a value is that value (spec §absence-is-written-as-null),
        // so what is read is what it holds and the envelope is not a node of what was read. Asked
        // before the budget, because the budget bounds the value that is kept: charged for, the same
        // value would be kept or dropped depending on whether the position it stood at was optional.
        if (optionals == Optionals.READ_THROUGH && isPresent(live)) {
            Object held = read(live, "value", neutral.ownership());
            return held == FAILED
                    ? new ObservedValue.Unknown("an optional's value could not be read")
                    : walk(held, depth);
        }
        if (budget-- <= 0) {
            return new ObservedValue.Truncated(limits.nodesFigure());
        }
        if (depth > limits.maxDepth()) {
            return new ObservedValue.Truncated(limits.depthFigure());
        }
        return switch (live) {
            case null -> new ObservedValue.Unknown("a null reached the observer");
            case Boolean b -> new ObservedValue.Bool(b);
            case Long l -> new ObservedValue.Integer(l);
            case java.lang.Integer i -> new ObservedValue.Integer(i.longValue());
            case BigDecimal d -> new ObservedValue.Decimal(d);
            case String s -> text(s);
            case java.time.LocalDate d -> new ObservedValue.Temporal(d.toString());
            // Spelled to the second by whatever writes the value everywhere else. `toString` drops
            // the seconds at zero on both of these, so an observation carried `16:00` where a line
            // drawn at the same value is named `16:00:00` — one value in two spellings, and the
            // report holding both is the one a reader compares them in.
            case java.time.LocalTime t ->
                    new ObservedValue.Temporal(souther.compiler.numeric.Times.written(t));
            case java.time.LocalDateTime d ->
                    new ObservedValue.Temporal(souther.compiler.numeric.DateTimes.written(d));
            case java.time.Instant i -> new ObservedValue.Temporal(i.toString());
            case Rational r -> new ObservedValue.Ratio(new ExactRatio(r.numerator(),
                    r.denominator(), r.twos(), r.fives()));
            case Tuple t -> tuple(t, depth);
            case Map<?, ?> m -> mapping(m, depth);
            case Iterable<?> it -> sequence(it, depth);
            default -> constructed(live, depth);
        };
    }

    /** Whether a live value is an optional holding a value. */
    static boolean isPresent(Object live) {
        return live != null && NeutralForm.simpleName(live).equals("Option$Some");
    }

    private ObservedValue tuple(Tuple t, int depth) {
        List<ObservedValue> parts = new ArrayList<>(t.size());
        for (int i = 0; i < t.size(); i++) {
            parts.add(walk(t.get(i), depth + 1));
        }
        return new ObservedValue.Tuple(parts);
    }

    private ObservedValue text(String s) {
        return s.length() <= limits.maxText()
                ? new ObservedValue.Text(s)
                : new ObservedValue.Truncated(limits.textFigure());
    }

    /** A collection past the element limit is dropped whole rather than kept as a prefix. A prefix
     * is not the value that was written, and returned as a {@link ObservedValue.Sequence} it would
     * be the same thing as a complete observation of a shorter collection — nothing about the two
     * would differ. {@link ObservedValue.Truncated} keeps the one fact that stays true: the
     * observation stopped. */
    private ObservedValue sequence(Iterable<?> it, int depth) {
        List<ObservedValue> out = new ArrayList<>();
        for (Object e : it) {
            if (out.size() >= limits.maxElements()) {
                return new ObservedValue.Truncated(limits.elementsFigure());
            }
            out.add(walk(e, depth + 1));
        }
        return new ObservedValue.Sequence(out);
    }

    private ObservedValue mapping(Map<?, ?> m, int depth) {
        if (m.size() > limits.maxElements()) {
            return new ObservedValue.Truncated(limits.elementsFigure());
        }
        List<ObservedValue.Entry> out = new ArrayList<>(m.size());
        for (Map.Entry<?, ?> e : m.entrySet()) {
            out.add(new ObservedValue.Entry(walk(e.getKey(), depth + 1), walk(e.getValue(), depth + 1)));
        }
        return new ObservedValue.Mapping(out);
    }

    private ObservedValue constructed(Object live, int depth) {
        String name = NeutralForm.simpleName(live);
        // An optional holding nothing is a value of its own — what a fixture writes by leaving the
        // field out (spec §optional). One holding a value arrives here only where optionals are
        // kept: read through, what it holds is what stands here and the walk began at that.
        if (name.equals("Option$None")) {
            return new ObservedValue.Absent();
        }
        if (isPresent(live)) {
            return new ObservedValue.Present(field(live, "value", depth));
        }
        TypeSymbol type = neutral.typeOf(live);
        if (type == null) {
            return new ObservedValue.Unknown("`" + name + "` is not a type this module can name");
        }
        if (!(symbols.declaredNode(type) instanceof Hir.Data)) {
            return new ObservedValue.Unit(type);   // a case that carries nothing
        }
        Map<String, ObservedValue> fields = ObservedValue.fields();
        // A newtype's `value` is among these, since that is the field it is written with.
        for (String each : neutral.fieldTypes(type).keySet()) {
            fields.put(each, field(live, each, depth));
        }
        return new ObservedValue.Constructed(type, fields);
    }

    private ObservedValue field(Object live, String name, int depth) {
        Object value = read(live, name, neutral.ownership());
        return value == FAILED
                ? new ObservedValue.Unknown("`" + name + "` could not be read from `"
                        + NeutralForm.simpleName(live) + "`")
                : walk(value, depth + 1);
    }

    /** A sentinel for "the accessor did not answer", so that a field holding {@code null} and a field
     * that could not be read stay different things. */
    private static final Object FAILED = new Object();

    /** One field, through the accessor every data has (ADR-0065). The class may be package-private, so
     * the declared method is taken and opened, the way a codec is. */
    static Object readOrNull(Object live, String name, ValueOwnership ownership) {
        Object value = read(live, name, ownership);
        return value == FAILED ? null : value;
    }

    private static Object read(Object live, String name, ValueOwnership ownership) {
        try {
            return ownership.read(live,
                    () -> GeneratedClasses.accessor(live.getClass(), name).invoke(live));
        } catch (ValueOwnership.NotRead _) {
            return FAILED;
        }
    }

}
