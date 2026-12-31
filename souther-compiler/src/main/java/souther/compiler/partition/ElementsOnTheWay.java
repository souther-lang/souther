package souther.compiler.partition;

import souther.compiler.collect.EachNodeOnce;
import souther.compiler.collect.EachPairOnce;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.meaning.WhyNotTaken;
import souther.compiler.types.ModelOccurrences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which conditions on a way may be composed as statements of one value.
 *
 * <p>A region, a requirement and a truth asked are each keyed by position, and a position inside a
 * container's elements says an element and not which one: composed together, {@code a.n < 0} and
 * {@code b.n >= 1} over {@code x.items} say one element is both, and a way {@code [-1, 1]} takes is
 * shown taken by none. So for each element of a container, the conditions read of it through one
 * name are taken in and the ones read through another are declined. The region a way leaves is then
 * still every row that arrives, since what it does not take in only leaves it wider, and a condition
 * on the row itself is never given up for it.
 *
 * <p>The name kept is the one the border is read through, where the border reads that element:
 * what is looked for there is a value of that element. Elsewhere it is the first name the way met
 * it by. Where the border reads one element through two names, or through one and through a name
 * whose element is not known, nothing on the way is kept for it.
 *
 * <p>A name is held along a way, and a condition of several ways is a way for each: what one of
 * its alternatives holds an element by is nothing to the others, and past it a run holds what any
 * of them may. So a condition is asked beside every name a run to it may hold, alternatives and
 * statements counted are gone into, and what is declined is the one statement that reads another
 * element, beside which the rest of its alternative stands. Whichever alternatives are then chosen,
 * no two conditions on the way they make read one element through two names.
 *
 * <p>Only what the names say. A condition whose names stood for no element is the row's, and one
 * whose names were not worked out names nothing here; both are taken as they stand.
 */
final class ElementsOnTheWay {

    /** What each condition was kept as beside the names held at it, a condition held in several
     *  places being kept once for each way its elements are held before those. */
    private final Map<ElementsNamed, EachNodeOnce<OnTheWay, OnTheWay>> once = new HashMap<>();

    private ElementsOnTheWay() {}

    /**
     * Why a condition read of another element than the one the way holds was not taken in: what
     * it states was read, and the way has no place for a second element beside the first.
     */
    static final List<WhyNotTaken> ANOTHER_ELEMENT = List.of(new WhyNotTaken.OutsideDomain(
            WhyNotTaken.DomainLimit.ANOTHER_ELEMENT_THAN_THE_WAY_HOLDS));

    /**
     * {@code way} with every condition read of an element through a name other than the one kept
     * for that element declined — {@code way} itself where none is.
     *
     * @param border the elements the border is read of, which decide the name kept for each of
     *               them; {@link ElementsNamed#NONE} where the way is asked of no border
     */
    static List<OnTheWay> keptToOneElementEach(List<OnTheWay> way, ElementsNamed border) {
        return new ElementsOnTheWay().kept(way, border);
    }

    /** {@code way} with each condition kept beside {@code held} and what the ones before it hold
     *  — {@code way} itself where all of them stand. */
    private List<OnTheWay> kept(List<OnTheWay> way, ElementsNamed held) {
        ElementsNamed so = held;
        List<OnTheWay> out = new ArrayList<>(way.size());
        boolean changed = false;
        for (OnTheWay each : way) {
            OnTheWay now = kept(each, so);
            so = so.and(namedIn(now));
            changed |= now != each;
            out.add(now);
        }
        return changed ? Collections.unmodifiableList(out) : way;
    }

    /** {@code entry} beside {@code held}: itself where each element it reads is read through the
     *  one name held for it, and otherwise what of it is. */
    private OnTheWay kept(OnTheWay entry, ElementsNamed held) {
        ElementsNamed named = namedIn(entry);
        if (named.ofOneValueEachBeside(held)) {
            return entry;
        }
        return once.computeIfAbsent(held.atTheSlotsOf(named), _ -> new EachNodeOnce<>())
                .of(entry, _ -> switch (entry) {
                    case OnTheWay.OneOf several -> kept(several, held);
                    case OnTheWay.Counted counted -> kept(counted, held);
                    case OnTheWay.TakenIn _, OnTheWay.Narrowed _, OnTheWay.Settled _,
                         OnTheWay.Declined _ -> declined(entry);
                });
    }

    /** {@code several} with each alternative kept as the way it is. Past an alternative nothing is
     *  taken in of, a row met nothing this says, so then nothing is said of the condition. */
    private OnTheWay kept(OnTheWay.OneOf several, ElementsNamed held) {
        List<List<OnTheWay>> ways = new ArrayList<>();
        boolean changed = false;
        for (List<OnTheWay> way : several.alternatives()) {
            List<OnTheWay> now = kept(way, held);
            changed |= now != way;
            ways.add(now);
        }
        if (!changed) {
            return several;
        }
        return ways.stream().anyMatch(ElementsOnTheWay::takesNothingIn) ? declined(several)
                : several.asking(ways);
    }

    /** {@code counted} with each side of each statement kept as a way beside the statements before
     *  it, every one of which a run comes out some side of. */
    private OnTheWay kept(OnTheWay.Counted counted, ElementsNamed held) {
        ElementsNamed so = held;
        List<OnTheWay.Counted.Statement> statements = new ArrayList<>();
        boolean changed = false;
        for (OnTheWay.Counted.Statement each : counted.statements()) {
            List<OnTheWay> holding = kept(each.holding(), so);
            List<OnTheWay> failing = kept(each.failing(), so);
            so = so.and(namedInEach(holding)).and(namedInEach(failing));
            changed |= holding != each.holding() || failing != each.failing();
            statements.add(new OnTheWay.Counted.Statement(each.weight(), holding, failing));
        }
        if (!changed) {
            return counted;
        }
        return statements.stream().allMatch(each -> takesNothingIn(each.holding())
                && takesNothingIn(each.failing())) ? declined(counted)
                : counted.asking(statements);
    }

    private static boolean takesNothingIn(List<OnTheWay> way) {
        return way.stream().allMatch(OnTheWay.Declined.class::isInstance);
    }

    /**
     * A way kept to one element each, and who put each entry on it.
     *
     * @param way  the way, as {@link #keptToOneElementEach(List, ElementsNamed)} says it
     * @param said what put each entry of {@code way} there: a condition declined for another
     *             element is told of the copies that put the condition it was made of
     */
    record Kept(List<OnTheWay> way, SaidOnTheWay said) { }

    /**
     * {@link #keptToOneElementEach(List, ElementsNamed)} of {@code way}, with what put each entry
     * of it there carried over to the entry that stands for it now.
     *
     * <p>A declined condition is a value of its own, and who put things on a way is filed by the
     * value: told only of the condition it was made of, a gap that names the declined one is read
     * off nothing and a report cannot say where it came from.
     */
    static Kept keptToOneElementEach(List<OnTheWay> way, ElementsNamed border, SaidOnTheWay said) {
        List<OnTheWay> kept = keptToOneElementEach(way, border);
        if (kept == way) {
            return new Kept(way, said);
        }
        SaidOnTheWay.Filing filing = new SaidOnTheWay.Filing();
        EachPairOnce<OnTheWay> met = new EachPairOnce<>();
        for (int at = 0; at < way.size(); at++) {
            carried(kept.get(at), way.get(at), said, filing, met);
        }
        return new Kept(kept, new SaidOnTheWay(filing.said().entries(), said.stated(),
                said.unstated()));
    }

    /**
     * What put {@code was} on the way, told of {@code now}, the entry that stands for it, and the
     * same of what is inside the two.
     *
     * <p>Filed as the way is told, which is in its order, and together where several entries have
     * become one: two conditions of one place declined for one reason are one declined condition,
     * put there by whatever put either. What was inside a condition that is declined whole is not
     * on the way, so it is not told of.
     *
     * @throws IllegalArgumentException where {@code now} stands and is not of the shape of
     *                                  {@code was}
     */
    private static void carried(OnTheWay now, OnTheWay was, SaidOnTheWay said,
                                SaidOnTheWay.Filing into, EachPairOnce<OnTheWay> met) {
        if (!met.first(now, was)) {
            return;
        }
        into.alone(now, said.entries().getOrDefault(was, ModelOccurrences.NONE));
        if (now instanceof OnTheWay.Declined) {
            return;
        }
        List<List<OnTheWay>> inside = now.inside();
        List<List<OnTheWay>> before = was.inside();
        if (!inside.stream().map(List::size).toList()
                .equals(before.stream().map(List::size).toList())) {
            throw new IllegalArgumentException("a condition kept holds an entry for each it held: "
                    + now.anchor() + " beside " + was.anchor());
        }
        for (int held = 0; held < inside.size(); held++) {
            for (int at = 0; at < inside.get(held).size(); at++) {
                carried(inside.get(held).get(at), before.get(held).get(at), said, into, met);
            }
        }
    }

    /** The elements the names in {@code entry} stood for, inside every way it leaves a row and
     *  every statement it counts as well. */
    static ElementsNamed namedIn(OnTheWay entry) {
        return switch (entry) {
            case OnTheWay.TakenIn taken -> taken.named().elements();
            case OnTheWay.Narrowed narrowed -> narrowed.named().elements();
            // Worked out once, where the condition holding others was made.
            case OnTheWay.OneOf several -> several.elementsNamed();
            case OnTheWay.Counted counted -> counted.elementsNamed();
            case OnTheWay.Settled _, OnTheWay.Declined _ -> ElementsNamed.NONE;
        };
    }

    /** The elements the names in every condition inside {@code entry} stood for. */
    static ElementsNamed namedInside(OnTheWay entry) {
        return namedInEach(entry.inside().stream().flatMap(List::stream).toList());
    }

    private static ElementsNamed namedInEach(List<OnTheWay> entries) {
        return ElementsNamed.allOf(entries.stream().map(ElementsOnTheWay::namedIn).toList());
    }

    /** {@code entry}, which reads an element through another name than the way holds it by,
     *  declined at its condition. */
    private static OnTheWay declined(OnTheWay entry) {
        return new OnTheWay.Declined(conditionOf(entry), entry.anchor(), ANOTHER_ELEMENT);
    }

    /** The condition {@code entry} was read off: one that names an element names it. */
    static ConditionOccurrence conditionOf(OnTheWay entry) {
        return switch (entry) {
            case OnTheWay.TakenIn taken -> taken.named().condition();
            case OnTheWay.Narrowed narrowed -> narrowed.named().condition();
            case OnTheWay.OneOf several -> several.condition();
            case OnTheWay.Counted counted -> counted.condition();
            case OnTheWay.Settled _, OnTheWay.Declined _ -> throw new IllegalStateException(
                    "a condition that names no element is never declined for one: " + entry);
        };
    }
}
