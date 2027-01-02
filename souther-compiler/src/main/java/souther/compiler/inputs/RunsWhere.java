package souther.compiler.inputs;

import souther.compiler.check.Choice;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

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
    private static <O> RunsWhere of(WhatDecides<O> what, HowItCameOut<O> how) {
        return new RunsWhere(Map.of(what, how));
    }

    /** The runs on which {@code truth} holds, or does not. */
    private static RunsWhere aTruth(ValueRead truth, boolean holding) {
        ValueRead asked = ValueAsMade.undenied(truth);
        return of(new WhatDecides.WhetherItHolds(asked),
                HowItCameOut.as(asked == truth ? holding : !holding));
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
    private static <O> HowItCameOut<O> both(HowItCameOut<O> one, HowItCameOut<?> other) {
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

    /** What is asked to tell which of {@code arms} a run takes. */
    static Set<WhatDecides<?>> askedOf(List<RunsWhere> arms) {
        return arms.stream().flatMap(arm -> arm.asked().stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * The runs that take the arm {@code by} decides, of those that get to its choice, read in
     * {@code at}.
     */
    static RunsWhere taking(Choice.Decides by, InputReads at, Symbols symbols,
                            DeclarationNewtypes newtypes) {
        return switch (by) {
            case Choice.Decides.ACondition(Core.If fork, boolean holding) ->
                    takingEach(fork, at, symbols, newtypes).each().get(holding ? 0 : 1);
            case Choice.Decides.ACase(Core.Match match, Core.Case arm) ->
                    takingEach(match, at, symbols, newtypes).of(arm);
            case Choice.Decides.ItWasBuilt(Core.IfConstructed attempt) ->
                    takingEach(attempt, at, symbols, newtypes).each().getFirst();
            case Choice.Decides.ItDeparted(Core.IfConstructed attempt, Core.ElseArm on) ->
                    takingEach(attempt, at, symbols, newtypes).of(on);
            case Choice.Decides.ByArgumentRelations relations ->
                    related(relations, at, new ValueAsMade(symbols, newtypes));
        };
    }

    /**
     * The runs that take each arm of one choice.
     *
     * @param each in the order {@link Choice} numbers the arms
     * @param of   by the node the arm is written as, where it is one of its own
     */
    record OfEachArm(List<RunsWhere> each, Map<Object, RunsWhere> of) {

        /** Of arms {@code each}, the last of them written as {@code written}. */
        static OfEachArm of(List<RunsWhere> each, List<?> written) {
            Map<Object, RunsWhere> of = new IdentityHashMap<>();
            int from = each.size() - written.size();
            for (int at = 0; at < written.size(); at++) {
                of.put(written.get(at), each.get(from + at));
            }
            return new OfEachArm(List.copyOf(each), Collections.unmodifiableMap(of));
        }

        RunsWhere of(Object arm) {
            return Objects.requireNonNull(of.get(arm), "an arm is one of the choice it is of");
        }
    }

    /**
     * The runs that take each arm of {@code choice}, read in {@code at}, in the order
     * {@link Choice} numbers the arms: worked out for all of them together and once where the
     * choice is read, since what an arm of a {@code match} is taken on is what the arms before it
     * leave.
     */
    static OfEachArm takingEach(Core choice, InputReads at, Symbols symbols,
                                DeclarationNewtypes newtypes) {
        Core fork = Core.withoutStanding(choice);
        ValueRead.Known<OfEachArm> kept = at.names().armsTaken();
        OfEachArm known = kept.at(fork);
        if (known == null) {
            known = workedOut(fork, at, new ValueAsMade(symbols, newtypes));
            kept.keep(fork, known);
        }
        return known;
    }

    private static OfEachArm workedOut(Core fork, InputReads at, ValueAsMade values) {
        return switch (Core.withoutStanding(fork)) {
            case Core.If iff -> {
                ValueRead truth = values.of(new Denotation(iff.cond(), at));
                yield OfEachArm.of(List.of(aTruth(truth, true), aTruth(truth, false)), List.of());
            }
            case Core.Match match -> OfEachArm.of(ofTheCases(match,
                    new WhatDecides.WhichCaseItIs(
                            values.of(new Denotation(match.scrutinee(), at)))), match.cases());
            case Core.IfConstructed attempt -> OfEachArm.of(ofAnAttempt(attempt,
                    new WhatDecides.WhatBuildingItComesTo(
                            values.of(new Denotation(attempt.construct(), at)))), attempt.els());
            case Core call -> OfEachArm.of(Choice.of(call).arms().stream().map(arm ->
                    taking(arm.decidedBy(), at, values.symbols(), values.newtypes())).toList(),
                    List.of());
        };
    }

    /** The cases are tried in order, so an arm is taken on the ones it names that none before it
     *  does. Nothing is said of an arm whose pattern is not known as cases. */
    private static List<RunsWhere> ofTheCases(Core.Match match, WhatDecides.WhichCaseItIs which) {
        List<RunsWhere> out = new ArrayList<>(match.cases().size());
        Set<Refinement> before = new HashSet<>();
        for (Core.Case arm : match.cases()) {
            if (arm.pattern() == null) {
                out.add(of(which, HowItCameOut.noneOf(before)));
                continue;
            }
            CasesLeft named = CasesLeft.selectedBy(arm.pattern());
            out.add(named == null ? EVERY : of(which, HowItCameOut.oneOf(
                    named.atoms().stream().filter(before::add).toList())));
        }
        return List.copyOf(out);
    }

    /** A departure naming a clause is taken for that one, and one naming none for every clause no
     *  other names. */
    private static List<RunsWhere> ofAnAttempt(Core.IfConstructed attempt,
                                               WhatDecides.WhatBuildingItComesTo what) {
        WhatDecides.Attempted built = new WhatDecides.Attempted.Built();
        Set<WhatDecides.Attempted> named = new HashSet<>(Set.of(built));
        attempt.els().forEach(each -> each.clause()
                .map(WhatDecides.Attempted.Refused::new).ifPresent(named::add));
        List<RunsWhere> out = new ArrayList<>(List.of(of(what, HowItCameOut.as(built))));
        attempt.els().forEach(each -> out.add(of(what, each.clause()
                .<WhatDecides.Attempted>map(WhatDecides.Attempted.Refused::new)
                .map(HowItCameOut::as).orElseGet(() -> HowItCameOut.noneOf(named)))));
        return List.copyOf(out);
    }

    /** A case of a definition the library writes is reached where the values the call was given
     *  stand as it says, which is a comparison of each two of them. */
    private static RunsWhere related(Choice.Decides.ByArgumentRelations by, InputReads at,
                                     ValueAsMade values) {
        RunsWhere out = EVERY;
        for (Choice.ArgumentRelation each : by.relations()) {
            if (each.left() != null && each.right() != null) {
                out = out.and(aTruth(ValueAsMade.comparing(each.rel(),
                        values.of(new Denotation(each.left(), at)),
                        values.of(new Denotation(each.right(), at))), true));
            }
        }
        return out;
    }
}
