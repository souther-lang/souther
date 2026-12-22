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
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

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
 * <p>Nothing here asks whether a value is one the rules admit. What a newtype accepts is the
 * decoder's to say where the row is built, as for every value a composer proposes
 * ({@link Witnesses}).
 */
final class ValuesOfAnElement {

    private ValuesOfAnElement() {
    }

    /**
     * The values listed, and whether they are every value the parts were read at.
     *
     * @param values the values, in the order the declarations write their cases and fields
     * @param all    whether they are every one; false where {@code most} stopped the listing
     */
    record Listed(List<ObservedValue> values, boolean all) {

        Listed {
            values = List.copyOf(values);
        }
    }

    /**
     * As many as {@code most} values of {@code type} standing at {@code at}; null where some part
     * of it is one nothing here chooses values of.
     *
     * @param numbersAt the values a number standing at a position, of the type read there, is
     *                  read at, or null where none are chosen there
     */
    static Listed of(Type type, TermPath at, RuleReadingContext reading, int most,
                     BiFunction<TermPath, TypeView, List<ObservedValue>> numbersAt) {
        Walk walk = new Walk();
        List<ObservedValue> out = valuesOf(type, at, NO_RULE_HERE, reading, most + 1, numbersAt,
                walk);
        if (out == null) {
            return null;
        }
        return out.size() > most ? new Listed(out.subList(0, most), false)
                : new Listed(out, !walk.left);
    }

    /**
     * What one listing carries down the type it walks: the records it is inside, which a type
     * written in terms of itself would walk for ever, and whether a container of a size it was
     * asked for was left out.
     */
    private static final class Walk {

        private final Set<TypeSymbol> expanding = new HashSet<>();
        private boolean left;
    }

    /** What a place no rule is written about admits: every value, read in full. */
    private static final AdmissibleSet NO_RULE_HERE = AdmissibleSet.complete(ValueSet.ANY);

    /**
     * Up to {@code most} values of {@code type} standing at {@code at}, or null where some part of
     * it is one nothing here chooses values of, or a type written in terms of itself.
     *
     * <p>None where there is no room for one: what holds this part has used its room up, and the
     * listing above it is the one that says it stopped.
     *
     * <p>Of what the place divides into under its rules ({@link PartitionClasses#casesAt}) — the
     * truths, cases and named values the rules of the names it wears and of the record it is a
     * field of leave — and not of every one its type has: a value the place's rules refuse is
     * listed only to be refused where the container holding it is built.
     *
     * @param atThePlace which values the rules of the record this is a field of admit here
     */
    private static List<ObservedValue> valuesOf(Type type, TermPath at, AdmissibleSet atThePlace,
                                                RuleReadingContext reading, int most,
                                                BiFunction<TermPath, TypeView, List<ObservedValue>> numbersAt,
                                                Walk walk) {
        if (most <= 0) {
            return List.of();
        }
        RuleReadingSource source = reading.source();
        TypeView view = TypeView.of(type, source.inners(), source.symbols(), source.kinds(),
                source.sums());
        List<Case> left = PartitionClasses.casesAt(view, atThePlace, reading);
        List<ObservedValue> bare = switch (view.shape()) {
            // The truths or the named values the place is left, where every one of them can be
            // written as a row reads it; otherwise what the statements part the values at.
            case Shape.Scalar scalar when scalar.prim() == Type.Prim.BOOL -> {
                List<ObservedValue> truths = new ArrayList<>();
                for (boolean each : new boolean[] {false, true}) {
                    if (left.contains(new Case.Truth(each))) {
                        truths.add(new ObservedValue.Bool(each));
                    }
                }
                yield truths;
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
                yield whole && !named.isEmpty() ? named : numbersAt.apply(at, view);
            }
            case Shape.Unit unit -> List.of(new ObservedValue.Unit(unit.name()));
            case Shape.Product product -> {
                if (!walk.expanding.add(product.name())) {
                    yield null;
                }
                List<ObservedValue> made = recordsOf(product, at, reading, most, numbersAt,
                        walk);
                walk.expanding.remove(product.name());
                yield made;
            }
            // Each case where it stands under the narrowing to it, which is where what is read
            // of a field of the case is read.
            case Shape.Sum sum -> {
                List<ObservedValue> made = new ArrayList<>();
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
                    List<ObservedValue> ofTheCase = valuesOf(Type.ref(each),
                            at.refine(Refinement.of(new Case.SumCase(each, oneValue))),
                            NO_RULE_HERE, reading, most - made.size(), numbersAt, walk);
                    if (ofTheCase == null) {
                        yield null;
                    }
                    made.addAll(ofTheCase);
                    if (made.size() >= most) {
                        break;
                    }
                }
                yield made;
            }
            case Shape.Optional optional -> {
                List<ObservedValue> held = valuesOf(optional.element(),
                        at.refine(Refinement.of(new Case.Presence(true))), NO_RULE_HERE, reading,
                        most - 1, numbersAt, walk);
                if (held == null) {
                    yield null;
                }
                List<ObservedValue> made = new ArrayList<>();
                made.add(new ObservedValue.Absent());
                made.addAll(held);
                yield made;
            }
            // The number standing at a container is how many it holds, so its values are the
            // containers of each of those sizes, over the values of an element.
            case Shape.Sequence sequence -> {
                List<ObservedValue> sizes = numbersAt.apply(at, view);
                List<ObservedValue> elements = sizes == null ? null
                        : valuesOf(sequence.element(), at.element(), NO_RULE_HERE, reading, most,
                                numbersAt, walk);
                yield elements == null ? null
                        : containersOf(sequence.kind(), sizes, elements, most, walk);
            }
            case Shape.Mapping _, Shape.Unresolved _, Shape.Cases _,
                 Shape.Tuple _, Shape.Function _, Shape.Uninhabited _, Shape.Bottom _,
                 Shape.Erroneous _, Shape.Undecided _ -> null;
        };
        if (bare == null) {
            return null;
        }
        // The names the type wears, the outermost around the rest.
        List<ObservedValue> out = new ArrayList<>();
        for (ObservedValue each : bare) {
            ObservedValue worn = each;
            List<TypeSymbol> names = view.wrappers();
            for (int name = names.size() - 1; name >= 0; name--) {
                worn = new ObservedValue.Constructed(names.get(name), Map.of("value", worn));
            }
            out.add(worn);
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Up to {@code most} containers, those of each of {@code sizes} in turn: of a list, every
     * element at every position, so each order the elements may stand in, which a statement may
     * read; of a set, each choice of that many distinct elements once, since it has no order.
     */
    private static List<ObservedValue> containersOf(Shape.Sequence.Kind kind,
                                                    List<ObservedValue> sizes,
                                                    List<ObservedValue> elements, int most,
                                                    Walk walk) {
        List<ObservedValue> out = new ArrayList<>();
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
            takenFrom(kind == Shape.Sequence.Kind.SET, (int) held, 0, elements,
                    new ArrayList<>(), most, out);
        }
        return out;
    }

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
                                  List<ObservedValue> elements, List<ObservedValue> taken, int most,
                                  List<ObservedValue> out) {
        if (out.size() >= most || (distinct && elements.size() - from < left)) {
            return;
        }
        if (left == 0) {
            out.add(new ObservedValue.Sequence(taken));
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

    /** Up to {@code most} records of {@code product}: every field at each of its values, the
     *  first field changing slowest, and each field at the values the record's rules leave it. */
    private static List<ObservedValue> recordsOf(Shape.Product product, TermPath at,
                                                 RuleReadingContext reading, int most,
                                                 BiFunction<TermPath, TypeView, List<ObservedValue>> numbersAt,
                                                 Walk walk) {
        List<Map<String, ObservedValue>> made = new ArrayList<>();
        made.add(new LinkedHashMap<>());
        for (Map.Entry<String, Type> field : product.fields().entrySet()) {
            // A record no module declared writes no rule, and leaves the field what its type does.
            AdmissibleSet atTheField = product.name() instanceof TypeSymbol.AtModule record
                    ? Partitions.admittedAt(record, field.getKey(), reading) : NO_RULE_HERE;
            List<ObservedValue> values = valuesOf(field.getValue(), at.then(field.getKey()),
                    atTheField, reading, most, numbersAt, walk);
            if (values == null) {
                return null;
            }
            List<Map<String, ObservedValue>> wider = new ArrayList<>();
            for (Map<String, ObservedValue> before : made) {
                for (ObservedValue each : values) {
                    if (wider.size() == most) {
                        break;
                    }
                    Map<String, ObservedValue> with = new LinkedHashMap<>(before);
                    with.put(field.getKey(), each);
                    wider.add(with);
                }
            }
            made = wider;
        }
        List<ObservedValue> out = new ArrayList<>();
        for (Map<String, ObservedValue> fields : made) {
            out.add(new ObservedValue.Constructed(product.name(), fields));
        }
        return out;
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
