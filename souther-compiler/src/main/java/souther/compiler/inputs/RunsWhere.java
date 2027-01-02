package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;

import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The runs on which each of some questions was answered in some way ({@link WhatDecides},
 * {@link HowItCameOut}).
 *
 * <p>What it is to take an arm is to be one of these, and there is no other account of it. The runs
 * that get to an arm are the ones that got to the choice and are among the arm's ({@link #and}); an
 * arm is taken by some run here where those are any ({@link #isNone}); and how many ways two
 * choices tell the runs here apart is how many of those there are, over the arms of each
 * ({@link WaysApart}).
 *
 * @param where how each question was answered
 */
record RunsWhere(Map<WhatDecides<?>, HowItCameOut<?>> where) {

    /** Every run: nothing is said of any value. */
    static final RunsWhere EVERY = new RunsWhere(Map.of());

    RunsWhere {
        where = Map.copyOf(where);
    }

    /** The runs on which {@code what} came out as {@code how} says. */
    static <O> RunsWhere of(WhatDecides<O> what, HowItCameOut<O> how) {
        return new RunsWhere(Map.of(what, how));
    }

    /** The runs among both. */
    RunsWhere and(RunsWhere other) {
        Map<WhatDecides<?>, HowItCameOut<?>> both = new HashMap<>(where);
        other.where.forEach((what, how) -> both.merge(what, how, RunsWhere::both));
        return new RunsWhere(both);
    }

    /** What is said of one question by two answers to it, which are of one kind since the question
     *  says which ({@link #of}). */
    @SuppressWarnings("unchecked")
    static <O> HowItCameOut<O> both(HowItCameOut<O> one, HowItCameOut<?> other) {
        return one.and((HowItCameOut<O>) other);
    }

    /** Whether no run is one of these. */
    boolean isNone() {
        return where.values().stream().anyMatch(HowItCameOut::isNone);
    }

    /** What is asked to tell whether a run is one of these. */
    Set<WhatDecides<?>> asked() {
        return where.keySet();
    }

    /** What the questions in {@code of} leave of these, whatever the rest came out as. */
    RunsWhere only(Set<? extends ChoicesTaken.Settled> of) {
        Map<WhatDecides<?>, HowItCameOut<?>> kept = new HashMap<>(where);
        kept.keySet().retainAll(of);
        return new RunsWhere(kept);
    }

    /**
     * The runs that take the arm {@code by} decides, of those that get to its choice, read in
     * {@code at}.
     */
    static RunsWhere taking(Choice.Decides by, InputReads at, Symbols symbols,
                            DeclarationNewtypes newtypes) {
        Core fork = switch (by) {
            case Choice.Decides.ACondition(Core.If iff, boolean _) -> iff;
            case Choice.Decides.ACase(Core.Match match, int _) -> match;
            case Choice.Decides.ItWasBuilt(Core.IfConstructed attempt) -> attempt;
            case Choice.Decides.ItDeparted(Core.IfConstructed attempt, int _) -> attempt;
            case Choice.Decides.ByArgumentRelations _ -> null;
        };
        return fork == null ? takenOn(by, at, new ValueAsMade(symbols, newtypes), Set.of())
                : takingEach(fork, at, symbols, newtypes).each().get(by.part());
    }

    /** The runs on which what an element was kept by comes out the way it was kept. */
    static RunsWhere keeping(ReadMeaning.Occurrence.Kept kept, Symbols symbols,
                             DeclarationNewtypes newtypes) {
        return switch (kept) {
            case ReadMeaning.Occurrence.Kept.ATruth(var truth, boolean holds, var _) ->
                    ATruthAsked.of(truth, symbols, newtypes).where(holds);
            case ReadMeaning.Occurrence.Kept.AnArm(var fork, int part) ->
                    takingEach(fork.value(), fork.at(), symbols, newtypes).each().get(part);
        };
    }

    /**
     * A choice, with the runs that take each of its arms.
     *
     * @param choice the choice
     * @param each   in the order it holds its arms
     * @param asked  what is asked to tell which of them a run takes
     * @param told   which way a run goes by the answer, where one question tells which of them it
     *               takes; null where it takes the answers to several, or an answer does not tell
     *               two of them apart
     * @param on     the number of the arm each of those ways is
     */
    record OfEachArm(Choice choice, List<RunsWhere> each, Set<WhatDecides<?>> asked,
                     WhichWay told, Map<HowItCameOut<?>, Integer> on) {

        private static OfEachArm of(Choice choice, List<RunsWhere> each) {
            Set<WhatDecides<?>> asked = each.stream().flatMap(arm -> arm.where.keySet().stream())
                    .collect(Collectors.toUnmodifiableSet());
            boolean byOne = asked.size() == 1
                    && each.stream().noneMatch(arm -> arm.where.isEmpty());
            List<HowItCameOut<?>> ways = !byOne ? List.of() : each.stream()
                    .<HowItCameOut<?>>map(arm -> arm.where.values().iterator().next()).toList();
            WhichWay told = byOne ? WhichWay.of(asked.iterator().next(), ways) : null;
            Map<HowItCameOut<?>, Integer> on = new HashMap<>();
            for (int part = 0; told != null && part < ways.size(); part++) {
                if (!ways.get(part).isNone()) {
                    on.put(ways.get(part), part);
                }
            }
            return new OfEachArm(choice, each, asked, told, Collections.unmodifiableMap(on));
        }

        /** The numbers of the arms some run among {@code here} takes. */
        BitSet met(RunsWhere here) {
            BitSet met = new BitSet(each.size());
            if (told != null && here.where.get(told.what()) instanceof HowItCameOut<?> how) {
                told.met(how).forEach(way -> met.set(on.get(way)));
                return met;
            }
            IntStream.range(0, each.size()).filter(part -> !here.and(each.get(part)).isNone())
                    .forEach(met::set);
            return met;
        }
    }

    /**
     * The choice {@code e} is, read in {@code at}, with the runs that take each of its arms, or
     * null where it is none: worked out for all of them together and once where the choice is read,
     * since what an arm of a {@code match} is taken on is what the arms before it leave.
     */
    static OfEachArm takingEach(Core e, InputReads at, Symbols symbols,
                                DeclarationNewtypes newtypes) {
        Core fork = Core.withoutStanding(e);
        ValueRead.Known<OfEachArm> kept = at.names().armsTaken();
        OfEachArm known = kept.at(fork);
        Choice choice = known == null ? Choice.of(fork) : null;
        if (choice != null) {
            ValueAsMade values = new ValueAsMade(symbols, newtypes);
            Set<Refinement> before = new HashSet<>();
            known = OfEachArm.of(choice, choice.arms().stream()
                    .map(arm -> takenOn(arm.decidedBy(), at, values, before)).toList());
            kept.keep(fork, known);
        }
        return known;
    }

    /**
     * The runs that take the arm {@code by} decides. The cases of a {@code match} are tried in
     * order, so an arm is taken on the ones it names that none before it does ({@code before}, to
     * which this adds them). A departure naming a clause is taken for that one, and one naming none
     * for every clause no other names.
     */
    private static RunsWhere takenOn(Choice.Decides by, InputReads at, ValueAsMade values,
                                     Set<Refinement> before) {
        return switch (by) {
            case Choice.Decides.ACondition condition ->
                    ATruthAsked.of(values.of(new Denotation(condition.cond(), at)))
                            .where(condition.holding());
            case Choice.Decides.ACase matched -> {
                WhatDecides.WhichCaseItIs which = new WhatDecides.WhichCaseItIs(
                        values.of(new Denotation(matched.scrutinee(), at)));
                Core.ResolvedPattern pattern = matched.arm().pattern();
                if (pattern == null) {
                    yield of(which, HowItCameOut.noneOf(before));
                }
                // Nothing is said of an arm whose pattern is not known as cases.
                CasesLeft named = CasesLeft.selectedBy(pattern);
                yield named == null ? EVERY : of(which, HowItCameOut.oneOf(
                        named.atoms().stream().filter(before::add).toList()));
            }
            case Choice.Decides.ItWasBuilt(Core.IfConstructed attempt) ->
                    of(building(attempt, at, values), HowItCameOut.as(BUILT));
            case Choice.Decides.ItDeparted departed -> of(building(departed.attempt(), at, values),
                    departed.on().clause().map(RunsWhere::refused).map(HowItCameOut::as)
                            .orElseGet(() -> HowItCameOut.noneOf(Stream.concat(Stream.of(BUILT),
                                    departed.attempt().els().stream().flatMap(each ->
                                            each.clause().map(RunsWhere::refused).stream()))
                                    .toList())));
            case Choice.Decides.ByArgumentRelations relations -> related(relations, at, values);
        };
    }

    private static final WhatDecides.Attempted BUILT = new WhatDecides.Attempted.Built();

    private static WhatDecides.Attempted refused(String clause) {
        return new WhatDecides.Attempted.Refused(clause);
    }

    private static WhatDecides.WhatBuildingItComesTo building(Core.IfConstructed attempt,
                                                              InputReads at, ValueAsMade values) {
        return new WhatDecides.WhatBuildingItComesTo(
                values.of(new Denotation(attempt.construct(), at)));
    }

    /** A case of a definition the library writes is reached where the values the call was given
     *  stand as it says, which is a comparison of each two of them. */
    private static RunsWhere related(Choice.Decides.ByArgumentRelations by, InputReads at,
                                     ValueAsMade values) {
        RunsWhere out = EVERY;
        for (Choice.ArgumentRelation each : by.relations()) {
            if (each.left() != null && each.right() != null) {
                out = out.and(ATruthAsked.of(ValueAsMade.comparing(each.rel(),
                        values.of(new Denotation(each.left(), at)),
                        values.of(new Denotation(each.right(), at)))).where(true));
            }
        }
        return out;
    }
}
