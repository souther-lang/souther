package souther.compiler.observe;

import souther.compiler.numeric.DateTimes;
import souther.compiler.numeric.Times;
import souther.exact.ExactDecimals;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Which value an observation is, as the language tells values apart, for a reader holding no
 * declaration of its type.
 *
 * <p>An observation keeps how its value was come by, which is not always part of which value it
 * is: a decimal is the amount it stands for at whatever scale it was observed, and a moment the
 * moment whichever of its spellings was read. So two observations are compared by these and never
 * as records.
 *
 * <p>Two answers, since an observation of a sequence does not say whether it is a list or a set.
 * Holding the same in the same order, two are one value either way; not holding the same, they
 * are two either way; and holding the same in another order, they are one as sets and two as
 * lists, which is told by neither.
 *
 * @param surely  equal for two observations that are one value whatever their types are
 * @param perhaps equal for two observations that are one value where some types make them so
 */
public record WhichValue(Object surely, Object perhaps) {

    /** Which value {@code observed} is, or null where some part of it was not read. */
    public static WhichValue of(ObservedValue observed) {
        return switch (observed) {
            case ObservedValue.Bool _, ObservedValue.Integer _, ObservedValue.Ratio _,
                 ObservedValue.Text _, ObservedValue.Unit _, ObservedValue.Absent _ ->
                    told(observed);
            case ObservedValue.Decimal(var value) ->
                    told(new ObservedValue.Decimal(ExactDecimals.leastDigits(value)));
            case ObservedValue.Temporal moment ->
                    told(new ObservedValue.Temporal(inItsOneSpelling(moment)));
            case ObservedValue.Present(ObservedValue held) -> madeOf("Present", List.of(held),
                    each -> each, each -> each);
            case ObservedValue.Constructed(var type, var fields) -> {
                List<String> names = List.copyOf(fields.keySet());
                yield madeOf(type, names.stream().map(fields::get).toList(),
                        each -> byName(names, each), each -> byName(names, each));
            }
            case ObservedValue.Tuple(List<ObservedValue> parts) ->
                    madeOf("Tuple", parts, each -> each, each -> each);
            case ObservedValue.Sequence(List<ObservedValue> elements) ->
                    madeOf("Sequence", elements, each -> each, WhichValue::inNoOrder);
            case ObservedValue.Mapping(List<ObservedValue.Entry> entries) ->
                    madeOf("Mapping", entries.stream().<ObservedValue>map(each ->
                            new ObservedValue.Tuple(List.of(each.key(), each.value()))).toList(),
                            WhichValue::inNoOrder, WhichValue::inNoOrder);
            case ObservedValue.Unknown _, ObservedValue.Truncated _ -> null;
        };
    }

    /** Whether the observation says which value it is whatever its type is, so that another one
     *  is it or is not. */
    public boolean isTold() {
        return surely.equals(perhaps);
    }

    private static WhichValue told(ObservedValue value) {
        return new WhichValue(value, value);
    }

    /** What is {@code of}, made of {@code parts}: one value with another where {@code surely}, or
     *  {@code perhaps}, of what their parts are is one. */
    private static WhichValue madeOf(Object of, List<ObservedValue> parts,
                                     Function<List<Object>, Object> surely,
                                     Function<List<Object>, Object> perhaps) {
        List<Object> one = new ArrayList<>();
        List<Object> mayBe = new ArrayList<>();
        for (ObservedValue part : parts) {
            WhichValue each = of(part);
            if (each == null) {
                return null;
            }
            one.add(each.surely());
            mayBe.add(each.perhaps());
        }
        return new WhichValue(List.of(of, surely.apply(one)), List.of(of, perhaps.apply(mayBe)));
    }

    private static Object byName(List<String> names, List<Object> parts) {
        Map<String, Object> out = new HashMap<>();
        for (int at = 0; at < names.size(); at++) {
            out.put(names.get(at), parts.get(at));
        }
        return out;
    }

    /** How many of each there are, which is what they hold in whatever order. */
    private static Object inNoOrder(Collection<Object> parts) {
        Map<Object, Integer> out = new HashMap<>();
        parts.forEach(each -> out.merge(each, 1, Integer::sum));
        return out;
    }

    /** The moment as the run time spells it; a text that is no moment is itself. */
    private static String inItsOneSpelling(ObservedValue.Temporal moment) {
        String iso = moment.iso();
        try {
            return switch (moment.primitive()) {
                case DATE -> LocalDate.parse(iso).toString();
                case TIME -> Times.written(LocalTime.parse(iso));
                case DATETIME -> DateTimes.written(LocalDateTime.parse(iso));
                default -> Instant.parse(iso).toString();
            };
        } catch (DateTimeParseException _) {
            return iso;
        }
    }
}
