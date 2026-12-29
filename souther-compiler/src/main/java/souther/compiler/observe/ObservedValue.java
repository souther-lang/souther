package souther.compiler.observe;

import souther.compiler.cst.CstLexer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A value an {@code example} row handed a behavior, in a form the compiler owns.
 *
 * <p>A row's input is built by running the derived decoder, so what comes back is an instance of a
 * class the {@code MemoryClassLoader} defined for this compile. Keeping that instance is what a query
 * answer must not do: the answer is memoised, so it would hold the loader, and the loader holds every
 * generated class of that revision. In a language server, where a revision arrives on every save, the
 * classes of every previous revision would stay reachable through the answers that named them.
 *
 * <p>So the decoded value is read once, here, into records that name types by {@link TypeSymbol} and
 * hold nothing that came from the generated classes. It is bounded as well as owned ({@link Limits}):
 * taking the value out of its loader does not make it small, and an answer that keeps a ten-thousand
 * element list keeps it for as long as it is memoised.
 *
 * <p>Being a record is not being immutable. The collection-holding cases copy what they are given, so
 * a caller that keeps its list cannot change what an answer already reported.
 *
 * <p>Nothing here is ordered by a hash. Where an observation is written out — JSON, a snapshot, a
 * message — the writer sorts, because a report that changes between runs cannot be compared between
 * runs.
 */
public sealed interface ObservedValue {

    /**
     * Whether two observations of this kind are the same value exactly where they are equal as
     * records, so that a reader holding no declaration may compare them with {@code equals}.
     *
     * <p>Equality of the record is what the form of an observation says, and the form is the
     * language's identity only where nothing outside the observation decides it. A ratio is in one
     * form per value, so its form is that identity. A decimal is the
     * amount it stands for at whatever scale it was observed, which {@code BigDecimal.equals}
     * does not say. A sequence is a list or a set by the position it stands at, and an observation
     * does not carry that. A moment is kept as the text it was written as. None of these is
     * answered here, and a construction is answered only where each field it holds is.
     *
     * <p>Exhaustive without a default, so a kind of observation added later is decided here
     * before it is compared anywhere.
     */
    default boolean isSameWhereEqual() {
        return switch (this) {
            case Bool _, Integer _, Ratio _, Text _, Unit _ -> true;
            case Constructed constructed -> constructed.fields().values().stream()
                    .allMatch(ObservedValue::isSameWhereEqual);
            case Present(ObservedValue held) -> held.isSameWhereEqual();
            case Tuple(List<ObservedValue> parts) -> parts.stream()
                    .allMatch(ObservedValue::isSameWhereEqual);
            case Decimal _, Temporal _, Sequence _, Mapping _, Absent _, Unknown _,
                 Truncated _ -> false;
        };
    }

    record Bool(boolean value) implements ObservedValue {}

    /** A whole number: Souther's {@code Int}, and the inner value of a newtype over one. */
    record Integer(long value) implements ObservedValue {}

    record Decimal(BigDecimal value) implements ObservedValue {}

    /**
     * A {@code Rational}: {@code numerator / denominator × 2^twos × 5^fives}. It crosses no
     * boundary, so no behavior is handed one or answers with one: this is what a computation inside
     * the model came to.
     *
     * <p>Four numbers, so that whatever ran the row says one without a type of this compiler's
     * arithmetic. Put in one form per value however it was handed over, so two that are equal have
     * the same four.
     */
    record Ratio(BigInteger numerator, BigInteger denominator, long twos, long fives)
            implements ObservedValue {

        public Ratio {
            ExactRatio value = new ExactRatio(numerator, denominator, twos, fives);
            numerator = value.numeratorWithoutUnits();
            denominator = value.denominatorWithoutUnits();
            twos = value.twos();
            fives = value.fives();
        }

        /** As source writes it, one whole number over another. */
        public String written() {
            return new ExactRatio(numerator, denominator, twos, fives).spelledAsAQuotient();
        }
    }

    record Text(String value) implements ObservedValue {}

    /** A {@code Date} or {@code DateTime}, kept as the ISO text it was written as. Separate from
     * {@link Text} so a rule over dates is never compared against a rule over strings. */
    record Temporal(String iso) implements ObservedValue {

        /** As source writes it: the construction of its type over its text, so it is never read
         *  as the text that spells it. */
        public String written() {
            return primitive().shown() + "(" + CstLexer.literalOf(iso) + ")";
        }
    }

    /** A unit data — a case that carries nothing. Its identity is its name. */
    record Unit(TypeSymbol type) implements ObservedValue {}

    /**
     * A data with fields, and a newtype, whose single field is {@code value} (spec §data). A field
     * whose value is an empty optional is present here with {@link Absent}, rather than left out, so
     * that reading a field chain answers "empty" instead of "not there".
     */
    record Constructed(TypeSymbol type, Map<String, ObservedValue> fields) implements ObservedValue {
        public Constructed {
            fields = Map.copyOf(fields);
        }

        public ObservedValue field(String name) {
            return fields.get(name);
        }
    }

    /** A {@code List} or a {@code Set}. Which one it was is the declared type's to say, not the value's. */
    record Sequence(List<ObservedValue> elements) implements ObservedValue {
        public Sequence {
            elements = List.copyOf(elements);
        }
    }

    /** A {@code Map}, as its entries. Not a {@link Sequence} of pairs: an entry has a key and a value,
     * and flattening it would make the reader restate which is which. */
    record Mapping(List<Entry> entries) implements ObservedValue {
        public Mapping {
            entries = List.copyOf(entries);
        }

        /** The values, in the order the entries are held — what a walk over a map is handed as the
         *  element. Made each time it is asked for, so a reader going through them asks once and
         *  walks what it was given. */
        public List<ObservedValue> values() {
            return entries.stream().map(Entry::value).toList();
        }
    }

    record Entry(ObservedValue key, ObservedValue value) {}

    /** Several values carried together, in their order. Like a {@link Ratio}, no value a boundary
     *  carries. */
    record Tuple(List<ObservedValue> parts) implements ObservedValue {
        public Tuple {
            parts = List.copyOf(parts);
        }
    }

    /** An optional that holds nothing. */
    record Absent() implements ObservedValue {}

    /**
     * An optional that holds {@code value}, where the reading keeps the optional.
     *
     * <p>Most do not. An optional a boundary carries stands at a {@code ?} field, where a value
     * written on its own is wrapped, so an observation of what crossed one is the value held there
     * and this is not in it. What a computation inside the model answers with is another matter:
     * {@code Some(3)} and {@code 3} are two values there, and of two types.
     */
    record Present(ObservedValue value) implements ObservedValue {}

    /** A value that could not be read back. Carries why, so a measure can say it could not decide
     * rather than reporting a gap it did not see. */
    record Unknown(String reason) implements ObservedValue {}

    /**
     * An observation {@link Limits} stopped. Not the same as a large value: the node budget is one
     * for the whole walk, so a small value observed after a large sibling arrives here too.
     *
     * <p>Nothing about the value, and which limit it was. A position is divided by the cases of its
     * type or by where a rule cuts its range, never by how large a value is, so the size of what
     * was dropped is nothing a reader of the value asks. Which of the limits the walk compared it
     * against and stopped at is asked, by the report that says an observation was stopped by a
     * limit, and is known only here: the walk is the one place the depth, the nodes, the elements
     * and the text are told apart.
     *
     * <p>Two of these being equal is Java saying they were stopped at one figure, and is not two
     * observations being the same value.
     *
     * @param at the limit the walk stopped at, as it stood on the walk
     */
    record Truncated(Figure at) implements ObservedValue {

        public Truncated {
            if (at == null) {
                throw new IllegalArgumentException("an observation a limit stopped says which");
            }
        }
    }

    /**
     * The value under {@code worn}: a newtype is observed as its construction, whose one field is
     * {@code value} (spec §data).
     *
     * <p>The one place an observation has names taken off it. What a row wrote is what arrives, and
     * every reader that walks into one — a class asking which case it is, a walk on its way to a
     * field under it, a computation of an element choosing its arm — takes them off the same way
     * and by the names the declaration puts there, so that a record whose own field is called
     * {@code value} is never mistaken for a name worn over one.
     */
    static ObservedValue inside(List<TypeSymbol> worn, ObservedValue value) {
        ObservedValue at = value;
        for (TypeSymbol name : worn) {
            if (!(at instanceof Constructed constructed) || !name.equals(constructed.type())) {
                return at;
            }
            ObservedValue held = constructed.field("value");
            if (held == null) {
                // The construction is there and what it holds is not, which is what an observation
                // stopped one layer down leaves. Handed on as it stands: why there is no value is
                // the observation's to say and not something to be read off the outside of it.
                return at;
            }
            at = held;
        }
        return at;
    }

    /**
     * The value a position holds that is a scalar, under whatever newtypes it is written in: the
     * value itself, or the one inside the construction of a newtype, however many deep.
     *
     * <p>For a reader that already knows the position holds a scalar — a string, a number — and
     * so that a construction there can only be a newtype over one: a record cannot stand where
     * a scalar does, so its own field called {@code value} is never taken for a name worn over a
     * value. A construction holding no value, which is what an observation stopped one layer down
     * leaves, is handed back as it stands.
     */
    static ObservedValue scalarInside(ObservedValue value) {
        ObservedValue at = value;
        while (at instanceof Constructed constructed && constructed.field("value") != null) {
            at = constructed.field("value");
        }
        return at;
    }

    /**
     * The value under {@code worn} where it wears every one of them, or null where it does not.
     *
     * <p>The same names taken off the same way, for a reader that needs the value to be one of the
     * position's. {@link #inside} stops where a name is not there and hands back what it has,
     * which is right for a class asking what it can of a value; a reader writing the value back
     * under the position's names would put a name on that the value never wore.
     */
    static ObservedValue wearing(List<TypeSymbol> worn, ObservedValue value) {
        ObservedValue at = value;
        for (TypeSymbol name : worn) {
            if (!(at instanceof Constructed constructed) || !name.equals(constructed.type())
                    || constructed.field("value") == null) {
                return null;
            }
            at = constructed.field("value");
        }
        return at;
    }

    /**
     * {@code inside} under every name of {@code worn}, the outermost first: the value {@link
     * #wearing} would take those names off.
     */
    static ObservedValue wrapped(List<TypeSymbol> worn, ObservedValue inside) {
        ObservedValue at = inside;
        for (int name = worn.size() - 1; name >= 0; name--) {
            at = new Constructed(worn.get(name), Map.of("value", at));
        }
        return at;
    }

    /**
     * Why nothing can be read here, or null where there is a value to read.
     *
     * <p>Two of these cases stand where a value would have been rather than being one, and what they
     * say is a fact about the observation: a limit stopped it, or it could not be read back. Neither
     * is a judgement anything downstream makes, and the case that is left over is the whole of what
     * a reader further on is entitled to interpret.
     *
     * <p>So the cases are named once, here, where they are declared. A reader that meets one is at
     * the end of what it can do with the value and says this; a walk that meets one on the way to
     * somewhere else hands it on unchanged, because where along a path an observation stopped is not
     * something it stopped differently for.
     *
     * <p>Nothing readable answers here. A value the limits shortened is not kept — a text past its
     * length and a collection past its count are replaced whole — so no case is a value and a reason
     * at once, and this can stay the narrow question it is.
     */
    default Incompleteness.Code unread() {
        Incompleteness.Cause cause = cause();
        return cause == null ? null : cause.code();
    }

    /**
     * The same, with the figure the walk stopped at where a limit stopped it, or null where there
     * is a value to read.
     *
     * <p>For a reader that hands the reason on to where a person is told it: a value a limit
     * stopped is said with the limit, and only the value knows which.
     */
    default Incompleteness.Cause cause() {
        return switch (this) {
            case Truncated(Figure at) -> Incompleteness.Cause.at(
                    Incompleteness.Code.VALUE_TRUNCATED, at);
            case Unknown _ -> Incompleteness.Cause.of(Incompleteness.Code.VALUE_UNREADABLE);
            default -> null;
        };
    }

    /**
     * Which primitive a value with no parts is of, or null where it has parts.
     *
     * <p>Answered by the value, because three readers want it and each would otherwise answer it for
     * itself: whether a text wrote a value of a position's type, whether two values are of one type,
     * and what to call them where they are not. A reader that worked it out on its own worked it out
     * from what it had — and one of them had a decoder, which reads a whole number where a
     * {@code Decimal} stands because a boundary carries one that way. What a text wrote is not that:
     * {@code 1} is an {@code Int} and {@code 1m} is a {@code Decimal}, and the language makes that
     * difference written.
     *
     * <p>A temporal is which one its text spells. An observation keeps the ISO form rather than the
     * class it arrived in, and the four spell themselves apart.
     */
    default Type.Prim primitive() {
        return switch (this) {
            case Bool _ -> Type.Prim.BOOL;
            case Integer _ -> Type.Prim.INT;
            case Decimal _ -> Type.Prim.DECIMAL;
            case Ratio _ -> Type.Prim.RATIONAL;
            case Text _ -> Type.Prim.STRING;
            case Temporal t -> {
                String iso = t.iso();
                if (iso.endsWith("Z")) {
                    yield Type.Prim.INSTANT;
                }
                yield iso.contains("T") ? Type.Prim.DATETIME
                        : iso.contains("-") ? Type.Prim.DATE : Type.Prim.TIME;
            }
            case Unit _, Constructed _, Absent _, Present _, Tuple _, Sequence _, Mapping _,
                 Unknown _, Truncated _ -> null;
        };
    }

    /**
     * The declaration this value is of, or null where nothing declares it.
     *
     * <p>A case is the type it is: a data with fields is that data, and a case carrying nothing is
     * the name it is. A value with no parts is of no declaration — which is the same answer the
     * reading that produced it gives, and not a case it could not name.
     */
    default TypeSymbol declaredAs() {
        return switch (this) {
            case Constructed c -> c.type();
            case Unit u -> u.type();
            default -> null;
        };
    }

    /** An empty map with a stable iteration order, for building a {@link Constructed}. */
    static Map<String, ObservedValue> fields() {
        return new LinkedHashMap<>();
    }
}
