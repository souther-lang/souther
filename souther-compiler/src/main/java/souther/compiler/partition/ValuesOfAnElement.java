package souther.compiler.partition;

import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Shape;
import souther.compiler.check.TypeView;
import souther.compiler.inputs.Case;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.TermPath;
import souther.compiler.observe.ObservedValue;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.values.AdmissibleSet;
import souther.compiler.values.Value;
import souther.compiler.values.ValueSet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The values an element is chosen among, where what is asked of it is read of each whole: every
 * value of each part of it that has only so many, and at each part that is a number the values
 * the statements part its run at.
 *
 * <p>A truth, a case of a sum, a record of such parts and an optional of one are each one of
 * finitely many, so every one of them is read. A number has values without end, and what the
 * statements asked of the element say of it is where they turn over, so the values standing for
 * each run between those places are the ones read ({@code numbersAt}). A container is each size
 * its statements turn at, over the values of its element. A part that is none of these — a text,
 * a map — has values nothing here chooses among, and an element holding one is not one of these.
 *
 * <p>Written the way the values a run holds are read back, so that what is read of one is what a
 * row holding it would be read as: a name the type wears around another is a construction holding
 * the value under {@code value}, and a case of a sum is its own construction.
 *
 * <p>A value a clause of its own is shown to fail of is left out where it is made, before anything
 * is made of it ({@link ElementRules#leave}): one value of a part stands for the rest of them, and
 * one no row can hold stands for none. A clause that could not be read refuses nothing, and what
 * it accepts is the decoder's to say where the row is built, as for every value a composer proposes
 * ({@link Witnesses}). The values a number is read at are {@code numbersAt}'s, which leaves out
 * what the clauses of that place refuse itself.
 */
final class ValuesOfAnElement {

    private ValuesOfAnElement() {
    }

    /**
     * The values listed, and whether they are every value the parts were read at.
     *
     * @param inParts the values, in the parts what is asked of them tells them apart by
     * @param all     whether they are every one; false where {@code most} stopped the listing
     */
    record Listed(InParts<ObservedValue> inParts, boolean all) {

        /** The values, one of each part before a second of any ({@link InParts#values}). */
        List<ObservedValue> values() {
            return inParts.values();
        }
    }

    /**
     * As many as {@code most} values of {@code type} standing at {@code at}; null where some part
     * of it is one nothing here chooses values of.
     *
     * @param ofElements the clauses of the values standing at {@code at} and inside it
     * @param asked      whether what is asked of the whole turns on which value stands at a place,
     *                   which is what the values listed are in parts by
     * @param numbersAt the values a number standing at a position, of the type read there, is
     *                  read at, or null where none are chosen there
     */
    static Listed of(Type type, TermPath at, RuleReadingContext reading, int most,
                     ElementRules ofElements, Predicate<TermPath> asked,
                     BiFunction<TermPath, TypeView, InParts<ObservedValue>> numbersAt) {
        return of(type, at, reading, most, ofElements, asked, numbersAt,
                (_, every) -> every.get());
    }

    /** Which values one listing holds at a place, of the ones the place may hold. */
    interface Taken {

        /**
         * The values to hold at {@code place}, without the names its type wears.
         *
         * @param every the values chosen among there, whatever kind of part the place is, worked
         *              out where it is asked for them; null where nothing here chooses any
         */
        InParts<ObservedValue> at(TermPath place, Supplier<InParts<ObservedValue>> every);
    }

    /** The same, holding at each place what {@code taken} takes of the values there. */
    static Listed of(Type type, TermPath at, RuleReadingContext reading, int most,
                     ElementRules ofElements, Predicate<TermPath> asked,
                     BiFunction<TermPath, TypeView, InParts<ObservedValue>> numbersAt,
                     Taken taken) {
        Walk walk = new Walk(ofElements, asked, taken);
        InParts<ObservedValue> out = valuesOf(type, at, NO_RULE_HERE, reading, most + 1, numbersAt,
                walk);
        if (out == null) {
            return null;
        }
        return out.size() > most ? new Listed(out.upTo(most), false)
                : new Listed(out, !walk.left);
    }

    /**
     * What one listing carries down the type it walks: the clauses of what it meets and what is
     * asked of the whole, the records it is inside, which a type written in terms of itself would
     * walk for ever, and whether something was left out — a container of a size it was asked for,
     * or what there was no room for.
     */
    private static final class Walk {

        private final ElementRules ofElements;
        private final Predicate<TermPath> asked;
        private final Taken taken;
        private final Map<TermPath, Boolean> askedAt = new HashMap<>();
        private final Set<TypeSymbol> expanding = new HashSet<>();
        private boolean left;

        private Walk(ElementRules ofElements, Predicate<TermPath> asked, Taken taken) {
            this.ofElements = ofElements;
            this.asked = asked;
            this.taken = taken;
        }

        /** Whether something still to be asked of the value made at {@code of} turns on which
         *  value stands at {@code place} in it: what is asked of the whole, or a clause of a
         *  value it is a part of. Its own clauses have been asked. */
        private boolean stillAsked(TermPath of, TermPath place) {
            return askedAt.computeIfAbsent(place, asked::test)
                    || ofElements.askedAroundOf(of, place);
        }

        /** {@code values}, {@code most} of them at the most. What is left out is said here, since
         *  how many come of the rest may be fewer than there was room for. */
        private InParts<ObservedValue> upTo(InParts<ObservedValue> values, int most) {
            left |= values.size() > most;
            return values.upTo(most);
        }
    }

    /** What a place no rule is written about admits: every value, read in full. */
    private static final AdmissibleSet NO_RULE_HERE = AdmissibleSet.complete(ValueSet.ANY);

    /**
     * Up to {@code most} values of {@code type} standing at {@code at}, or null where some part of
     * it is one nothing here chooses values of, or a type written in terms of itself.
     *
     * <p>In parts that are told apart where something still to be asked tells them apart: what
     * stands at a place — a truth, a case, a named value, a run of numbers, containers of one make
     * — is a difference there, and every difference nothing asks about any more is let go of once
     * the value's own clauses have been asked ({@link Walk#stillAsked}). A place nothing reads
     * leaves one part however many values it has, whatever its type and however deep it stands.
     *
     * <p>Of what the place divides into under its rules ({@link PartitionClasses#casesAt}) — the
     * truths, cases and named values the rules of the names it wears and of the record it is a
     * field of leave — and not of every one its type has: a value the place's rules refuse is
     * listed only to be refused where the container holding it is built.
     *
     * @param atThePlace which values the rules of the record this is a field of admit here
     */
    private static InParts<ObservedValue> valuesOf(Type type, TermPath at, AdmissibleSet atThePlace,
                                                   RuleReadingContext reading, int most,
                                                   BiFunction<TermPath, TypeView, InParts<ObservedValue>> numbersAt,
                                                   Walk walk) {
        RuleReadingSource source = reading.source();
        TypeView view = TypeView.of(type, source.inners(), source.symbols(), source.kinds(),
                source.sums());
        InParts<ObservedValue> bare = walk.taken.at(at, () -> {
            InParts<ObservedValue> every =
                    bareOf(view, at, atThePlace, reading, most, numbersAt, walk);
            return (every == null || view.shape() instanceof Shape.Scalar) ? every
                    : walk.ofElements.leave(at, every, value -> ElementValues.alone(at, type,
                            ObservedValue.wrapped(view.wrappers(), value), reading));
        });
        // The names the type wears, the outermost around the rest.
        return bare == null ? null
                : bare.map(each -> ObservedValue.wrapped(view.wrappers(), each))
                        .toldApartAt(place -> walk.stillAsked(at, place));
    }

    /** {@link #valuesOf} of a place read as {@code view}, without the names it wears and before
     *  the clauses of a value made of parts are asked. */
    private static InParts<ObservedValue> bareOf(
            TypeView view, TermPath at, AdmissibleSet atThePlace, RuleReadingContext reading,
            int most, BiFunction<TermPath, TypeView, InParts<ObservedValue>> numbersAt,
            Walk walk) {
        RuleReadingSource source = reading.source();
        List<Case> left = PartitionClasses.casesAt(view, atThePlace, reading);
        return switch (view.shape()) {
            // The truths or the named values the place is left, where every one of them can be
            // written as a row reads it; otherwise what the statements part the values at.
            case Shape.Scalar scalar when scalar.prim() == Type.Prim.BOOL -> {
                List<ObservedValue> truths = new ArrayList<>();
                for (boolean each : new boolean[] {false, true}) {
                    if (left.contains(new Case.Truth(each))) {
                        truths.add(new ObservedValue.Bool(each));
                    }
                }
                yield InParts.eachOfItsOwn(truths).at(at);
            }
            case Shape.Scalar scalar -> {
                List<ObservedValue> named = new ArrayList<>();
                boolean whole = true;
                for (Case each : left) {
                    ObservedValue one = switch (each) {
                        case Case.Truth truth -> new ObservedValue.Bool(truth.value());
                        case Case.Named value -> observed(value.value(), scalar.prim());
                        case Case.Presence _, Case.SumCase _ -> null;
                    };
                    if (one == null) {
                        whole = false;
                    } else {
                        named.add(one);
                    }
                }
                InParts<ObservedValue> those = (whole && !named.isEmpty())
                        ? InParts.eachOfItsOwn(named) : numbersAt.apply(at, view);
                yield those == null ? null : those.at(at);
            }
            case Shape.Unit unit ->
                    InParts.eachOfItsOwn(List.of(new ObservedValue.Unit(unit.name())));
            case Shape.Product product -> {
                if (!walk.expanding.add(product.name())) {
                    yield null;
                }
                InParts<ObservedValue> made = recordsOf(product, at, reading, most, numbersAt,
                        walk);
                walk.expanding.remove(product.name());
                yield made;
            }
            // Each case where it stands under the narrowing to it, which is where what is read
            // of a field of the case is read.
            case Shape.Sum sum -> {
                List<InParts<ObservedValue>> made = new ArrayList<>();
                Set<TypeSymbol> kept = new HashSet<>();
                left.forEach(each -> {
                    if (each instanceof Case.SumCase one) {
                        kept.add(one.leaf());
                    }
                });
                for (TypeSymbol each : sum.reaches().cases()) {
                    if (!kept.contains(each)) {
                        continue;
                    }
                    boolean oneValue = TypeView.of(Type.ref(each), source.inners(),
                            source.symbols(), source.kinds(), source.sums()).shape()
                            instanceof Shape.Unit;
                    InParts<ObservedValue> ofTheCase = valuesOf(Type.ref(each),
                            at.refine(Refinement.of(new Case.SumCase(each, oneValue))),
                            NO_RULE_HERE, reading, most, numbersAt, walk);
                    if (ofTheCase == null) {
                        yield null;
                    }
                    made.add(ofTheCase);
                }
                yield walk.upTo(InParts.eitherAt(at, made), most);
            }
            case Shape.Optional optional -> {
                InParts<ObservedValue> held = valuesOf(optional.element(),
                        at.refine(Refinement.of(new Case.Presence(true))), NO_RULE_HERE, reading,
                        most, numbersAt, walk);
                yield held == null ? null : walk.upTo(InParts.eitherAt(at, List.of(
                        InParts.eachOfItsOwn(List.of(new ObservedValue.Absent())), held)), most);
            }
            // The number standing at a container is how many it holds, so its values are the
            // containers of each of those sizes, over the values of an element.
            case Shape.Sequence sequence -> {
                InParts<ObservedValue> sizes = numbersAt.apply(at, view);
                InParts<ObservedValue> elements = sizes == null ? null
                        : valuesOf(sequence.element(), at.element(), NO_RULE_HERE, reading, most,
                                numbersAt, walk);
                yield elements == null ? null
                        : containersOf(sequence.kind(), sizes.values(), elements, most, walk)
                                .at(at);
            }
            case Shape.Mapping _, Shape.Unresolved _, Shape.Cases _,
                 Shape.Tuple _, Shape.Function _, Shape.Uninhabited _, Shape.Bottom _,
                 Shape.Erroneous _, Shape.Undecided _ -> null;
        };
    }

    /**
     * Up to {@code most} containers, those of each of {@code sizes} in turn: of a list, every
     * element at every position, so each order the elements may stand in, which a statement may
     * read; of a set, each choice of that many distinct elements once, since it has no order.
     * Containers are of one part where their elements are of the same parts: in the same places for
     * a list, and as many of each for a set.
     */
    private static InParts<ObservedValue> containersOf(Shape.Sequence.Kind kind,
                                                       List<ObservedValue> sizes,
                                                       InParts<ObservedValue> elements, int most,
                                                       Walk walk) {
        List<Of> every = new ArrayList<>();
        Map<ObservedValue, Integer> partOf = new HashMap<>();
        for (int part = 0; part < elements.parts().size(); part++) {
            for (ObservedValue each : elements.parts().get(part).values()) {
                partOf.putIfAbsent(each, part);
            }
        }
        elements.values().forEach(each -> every.add(new Of(partOf.get(each), each)));
        boolean distinct = kind == Shape.Sequence.Kind.SET;
        Map<List<Integer>, List<ObservedValue>> out = new LinkedHashMap<>();
        int made = 0;
        for (ObservedValue size : sizes) {
            if (!(size instanceof ObservedValue.Integer(long held)) || held < 0) {
                continue;
            }
            // A container holds no more elements than a count is composed with, so a larger size
            // is a container left out, and the listing says so.
            if (held > MOST_HELD) {
                walk.left = true;
                continue;
            }
            List<List<Of>> ofThisSize = new ArrayList<>();
            takenFrom(distinct, (int) held, 0, every, new ArrayList<>(), most - made, ofThisSize);
            made += ofThisSize.size();
            for (List<Of> each : ofThisSize) {
                List<Integer> parts = (distinct ? each.stream().map(Of::part).sorted()
                        : each.stream().map(Of::part)).toList();
                out.computeIfAbsent(parts, _ -> new ArrayList<>()).add(
                        new ObservedValue.Sequence(each.stream().map(Of::value).toList()));
            }
        }
        walk.left |= made >= most;
        return InParts.of(List.copyOf(out.values()));
    }

    /** An element, and the part it is of. */
    private record Of(int part, ObservedValue value) {}

    /** The most elements a container of the listing holds. */
    private static final int MOST_HELD =
            CompositionBudget.ELEMENTS_A_COUNT_IS_COMPOSED_WITH.maximum();

    /**
     * Each container of {@code left} more elements after {@code taken}, into {@code out} while it
     * holds fewer than {@code most}.
     *
     * <p>Bounded by {@code most} because every branch walked ends at a container: a set is taken
     * from the elements after the last one taken, and one with fewer of them left than it still
     * needs is no set at all, so it is not walked. A walk into it would go through every choice of
     * the elements before it and end at none — as many choices as there are sets of them, none of
     * them a container the bound counts.
     */
    private static void takenFrom(boolean distinct, int left, int from,
                                  List<Of> elements, List<Of> taken, int most,
                                  List<List<Of>> out) {
        if (out.size() >= most || (distinct && elements.size() - from < left)) {
            return;
        }
        if (left == 0) {
            out.add(List.copyOf(taken));
            return;
        }
        for (int each = from; each < elements.size(); each++) {
            taken.add(elements.get(each));
            // A set holds each element once and in no order, so what follows is taken from the
            // elements after this one; a list is each element at each position.
            takenFrom(distinct, left - 1, distinct ? each + 1 : 0, elements, taken, most, out);
            taken.removeLast();
        }
    }

    /** Up to {@code most} records of {@code product}, each field at the values the record's rules
     *  leave it, in a part for each choice of a part for every field. */
    private static InParts<ObservedValue> recordsOf(Shape.Product product, TermPath at,
                                                    RuleReadingContext reading, int most,
                                                    BiFunction<TermPath, TypeView, InParts<ObservedValue>> numbersAt,
                                                    Walk walk) {
        InParts<Map<String, ObservedValue>> made =
                InParts.eachOfItsOwn(List.of(new LinkedHashMap<>()));
        for (Map.Entry<String, Type> field : product.fields().entrySet()) {
            // A record no module declared writes no rule, and leaves the field what its type does.
            AdmissibleSet atTheField = product.name() instanceof TypeSymbol.AtModule record
                    ? Partitions.admittedAt(record, field.getKey(), reading) : NO_RULE_HERE;
            InParts<ObservedValue> values = valuesOf(field.getValue(), at.then(field.getKey()),
                    atTheField, reading, most, numbersAt, walk);
            if (values == null) {
                return null;
            }
            walk.left |= (long) made.size() * values.size() > most;
            made = made.with(values, most, (before, each) -> {
                Map<String, ObservedValue> with = new LinkedHashMap<>(before);
                with.put(field.getKey(), each);
                return with;
            });
        }
        return made.map(fields -> new ObservedValue.Constructed(product.name(), fields));
    }

    /**
     * {@code value}, a value a rule named at a place of {@code prim}, as a row holding it reads —
     * or null where this has no such reading of it: a carrier read as something other than its
     * text, or a whole number past what a row holds one in.
     */
    private static ObservedValue observed(Value value, Type.Prim prim) {
        return switch (value) {
            case Value.Text text -> prim == Type.Prim.STRING
                    ? new ObservedValue.Text(text.value()) : null;
            case Value.Truth truth -> new ObservedValue.Bool(truth.value());
            case Value.Number number -> switch (prim) {
                case INT -> number.value().compareTo(LEAST) >= 0
                        && number.value().compareTo(MOST) <= 0
                        ? new ObservedValue.Integer(number.value().longValue()) : null;
                case DECIMAL -> new ObservedValue.Decimal(number.value());
                case BOOL, STRING, RATIONAL, DATE, TIME, DATETIME, INSTANT -> null;
            };
            case Value.Case one -> new ObservedValue.Unit(one.data());
        };
    }

    private static final BigDecimal LEAST = BigDecimal.valueOf(Long.MIN_VALUE);
    private static final BigDecimal MOST = BigDecimal.valueOf(Long.MAX_VALUE);
}
