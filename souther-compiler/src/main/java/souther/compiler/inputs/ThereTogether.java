package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BinaryOperator;

/**
 * What the elements of a container written out come to together, over every run.
 *
 * <p>An element is there on the runs that answer what it was kept by as it was kept
 * ({@link ReadMeaning.Occurrence#keptWhere}), and a question has one answer on a run
 * ({@link WhatDecides}). So two elements kept by one question are there together or apart as its
 * answer says, and what the elements come to is worked out for each answer and joined; elements
 * that no question is shared by are there whatever the others are. Taken each on its own, two arms
 * of one choice would both be there on a run no run is.
 *
 * @param <R> what is known of what an element comes to, and of several together
 */
public final class ThereTogether<R> {

    /** How many ways of answering the questions some elements share are told apart before those
     *  elements are each taken on their own, which holds every run and more. */
    private static final int MOST_WAYS = 64;

    /**
     * How what is known of some elements is put together.
     *
     * @param nothing  what no element comes to
     * @param together what two lots come to on a run that has both, or null where that is not
     *                 known
     * @param either   what is known where a run has one or the other
     */
    public record Amounts<R>(R nothing, BinaryOperator<R> together, BinaryOperator<R> either) {}

    /**
     * An element, and the runs it is there on.
     *
     * @param where   how each question that is not answered yet has to be
     * @param certain whether it is there on every run that answers so
     */
    private record Element<R>(R comesTo, Map<WhatDecides<?>, HowItCameOut<?>> where,
                              boolean certain) {}

    private final Amounts<R> amounts;
    private final Map<WhatDecides<?>, WhichWay> ways = new HashMap<>();

    private ThereTogether(Amounts<R> amounts) {
        this.amounts = amounts;
    }

    /** Whether some run brings everything in {@code keptWhere} out the way an element was kept by
     *  it: none does where two of them ask one question and want two answers. */
    public static boolean onSomeRun(List<ReadMeaning.Occurrence.Kept> keptWhere, Symbols symbols,
                                    DeclarationNewtypes newtypes) {
        return keptWhere.size() < 2 || !keptWhere.stream()
                .map(kept -> RunsWhere.keeping(kept, symbols, newtypes))
                .reduce(RunsWhere.EVERY, RunsWhere::and).isNone();
    }

    /** What {@code occurrences}, each there on some run ({@link #onSomeRun}), come to together,
     *  {@code each} of them, in their order, being what one comes to where it is there — or null
     *  where that is not known. */
    public static <R> R of(List<ReadMeaning.Occurrence> occurrences, List<R> each,
                           Symbols symbols, DeclarationNewtypes newtypes, Amounts<R> amounts) {
        ThereTogether<R> reading = new ThereTogether<>(amounts);
        List<Element<R>> elements = new ArrayList<>();
        for (int at = 0; at < each.size(); at++) {
            elements.add(reading.element(each.get(at), occurrences.get(at).keptWhere(), symbols,
                    newtypes));
        }
        return reading.of(elements, MOST_WAYS);
    }

    /** The element kept by {@code keptWhere}. */
    private Element<R> element(R comesTo, List<ReadMeaning.Occurrence.Kept> keptWhere,
                               Symbols symbols, DeclarationNewtypes newtypes) {
        Map<WhatDecides<?>, HowItCameOut<?>> where = new LinkedHashMap<>();
        boolean certain = true;
        for (ReadMeaning.Occurrence.Kept kept : keptWhere) {
            WhichWay told = switch (kept) {
                case ReadMeaning.Occurrence.Kept.ATruth(var truth, var _, var _) ->
                        WhichWay.ofATruth(ATruthAsked.of(truth, symbols, newtypes).question());
                case ReadMeaning.Occurrence.Kept.AnArm(var fork, var _) -> RunsWhere.takingEach(
                        fork.value(), fork.at(), symbols, newtypes).told();
            };
            // Where no one question tells the arms of a choice apart, what is said of an arm is
            // what a run taking it answers and not that one answering so takes it: the arm is left
            // one a run may take, whatever the others do.
            if (told == null) {
                certain = false;
                continue;
            }
            ways.merge(told.what(), told,
                    (had, here) -> had.equals(here) ? had : had.together(here));
            RunsWhere.keeping(kept, symbols, newtypes).where()
                    .forEach((what, how) -> where.merge(what, how, RunsWhere::both));
        }
        return new Element<>(comesTo, where, certain);
    }

    /** What {@code elements} come to, those that share a question read together in no more than
     *  {@code most} ways. */
    private R of(List<Element<R>> elements, int most) {
        R all = amounts.nothing();
        for (List<Element<R>> sharing : sharingAQuestion(elements)) {
            R some = ofThoseSharing(sharing, most);
            all = some == null ? null : amounts.together().apply(all, some);
            if (all == null) {
                return null;
            }
        }
        return all;
    }

    private R ofThoseSharing(List<Element<R>> sharing, int most) {
        WhichWay told = sharing.size() == 1 ? null : ways.get(mostShared(sharing));
        if (told == null || told.many() > most) {
            R all = amounts.nothing();
            for (Element<R> each : sharing) {
                R one = (each.certain() && each.where().isEmpty()) ? each.comesTo()
                        : amounts.either().apply(each.comesTo(), amounts.nothing());
                all = all == null ? null : amounts.together().apply(all, one);
            }
            return all;
        }
        R any = null;
        for (HowItCameOut<?> way : told.ways()) {
            R here = of(answering(sharing, told.what(), way), most / told.ways().size());
            if (here == null) {
                return null;
            }
            any = any == null ? here : amounts.either().apply(any, here);
        }
        return any;
    }

    /** Those of {@code sharing} there where {@code what} came out as {@code way} says, which is one
     *  of the ways every element kept by it tells apart. */
    private List<Element<R>> answering(List<Element<R>> sharing, WhatDecides<?> what,
                                       HowItCameOut<?> way) {
        List<Element<R>> there = new ArrayList<>();
        for (Element<R> each : sharing) {
            HowItCameOut<?> kept = each.where().get(what);
            if (kept == null) {
                there.add(each);
            } else if (!RunsWhere.both(kept, way).isNone()) {
                Map<WhatDecides<?>, HowItCameOut<?>> rest = new LinkedHashMap<>(each.where());
                rest.remove(what);
                there.add(new Element<>(each.comesTo(), rest, each.certain()));
            }
        }
        return there;
    }

    /** The question the most of {@code elements} are kept by, the first of them met where several
     *  are. */
    private static <R> WhatDecides<?> mostShared(List<Element<R>> elements) {
        Map<WhatDecides<?>, Integer> keeping = new LinkedHashMap<>();
        elements.forEach(each -> each.where().keySet()
                .forEach(what -> keeping.merge(what, 1, Integer::sum)));
        WhatDecides<?> most = null;
        for (Map.Entry<WhatDecides<?>, Integer> each : keeping.entrySet()) {
            if (most == null || each.getValue() > keeping.get(most)) {
                most = each.getKey();
            }
        }
        return most;
    }

    /** {@code elements} in lots no two of which are kept by one question. */
    private static <R> List<List<Element<R>>> sharingAQuestion(List<Element<R>> elements) {
        List<List<Element<R>>> lots = new ArrayList<>();
        Map<WhatDecides<?>, List<Element<R>>> keptBy = new LinkedHashMap<>();
        for (Element<R> each : elements) {
            List<Element<R>> lot = each.where().keySet().stream().map(keptBy::get)
                    .filter(Objects::nonNull).findFirst().orElse(null);
            if (lot == null) {
                lot = new ArrayList<>();
                lots.add(lot);
            }
            lot.add(each);
            for (WhatDecides<?> what : each.where().keySet()) {
                List<Element<R>> other = keptBy.put(what, lot);
                if (other != null && other != lot) {
                    List<Element<R>> into = lot;
                    lot.addAll(other);
                    other.clear();
                    keptBy.replaceAll((_, in) -> in == other ? into : in);
                }
            }
        }
        lots.removeIf(List::isEmpty);
        return lots;
    }
}
