package souther.compiler.reading;

import souther.compiler.check.Comparison;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ScopeStep;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.flow.AWayThrough;
import souther.compiler.flow.ComparisonWays;
import souther.compiler.inputs.ComparedNumbers;
import souther.compiler.inputs.InputReads;
import souther.compiler.meaning.MeaningsOfABody;
import souther.compiler.meaning.WhyNotTaken;
import souther.compiler.partition.MeaningsOfABodyReading;
import souther.compiler.partition.WhatTheDeclarationsLeave;
import souther.compiler.partition.WhatTheDeclarationsLeaveAnArm;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.OccurrenceLineage;
import souther.compiler.types.ValueName;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Which ways a comparison has a value behind it, answered from what the comparison states.
 *
 * <p>The reading a body's comparisons are admitted by. A comparison states a relation over the
 * input, the declarations leave the input some values, and a way stands unless they are shown to
 * leave none on the side the way needs. Nothing here reads how the comparison was written: which
 * side a number was on, whether it was a name or something taken of one, and what the other side
 * was worked out from are all settled in the statement
 * ({@link MeaningsOfABodyReading#ofAComparison}).
 *
 * <p>The same statement its lines are drawn from and the decision is said of
 * ({@link Condition.Side.Stated#of}). Admitting a way, naming the decision it settles and drawing
 * the line are three questions about one comparison, and answered from readings of their own a way
 * is held for a number the naming cannot find, or a decision for a line nobody drew.
 *
 * <p>Where some part of what the comparison states was not read, the body's own text answers.
 */
final class NumberWays implements ComparisonWays {

    private final ComparedNumbers numbers;
    // Where this reader stands, which is its own and not the naming's. The two walk the same body
    // and meet each comparison at the same node, and the reading they share says so rather than
    // taking it on trust ({@link ComparedNumbers#of}).
    private final InputReads reads;
    private final Symbols symbols;

    /** Which declarations wear one value, which is what says whether reading a field reaches
     *  somewhere else ({@link souther.compiler.check.Location#isStep}). */
    private final DeclarationNewtypes newtypes;

    /** What each condition of the model the body holds states, read where the language's
     *  operations stand. */
    private final MeaningsOfABody meanings;

    NumberWays(ComparedNumbers numbers, InputReads reads, Symbols symbols,
               DeclarationNewtypes newtypes, MeaningsOfABody meanings) {
        this.numbers = numbers;
        this.reads = reads;
        this.symbols = symbols;
        this.newtypes = newtypes;
        this.meanings = meanings;
    }

    @Override
    public ComparisonWays entering(ScopeStep step) {
        InputReads inside = reads.entering(step, symbols, newtypes);
        return inside == reads ? this
                : new NumberWays(numbers, inside, symbols, newtypes, meanings);
    }

    /**
     * A fork of the model is entered where the input's declarations do not prove that what its
     * condition states never comes out that way ({@link WhatTheDeclarationsLeave}) — which is not a
     * proof that a value takes it. So is a fork in a copy of one of the
     * language's operations: it states nothing of the model, and what its condition states, read
     * where the copy stands, is what the operation's body says at the call
     * ({@link MeaningsOfABodyReading#whereItStands}) — read by the rules a model's conditions
     * are read by, and not by this reader on its own.
     */
    @Override
    public Optional<AWayThrough> stated(Core.If fork, boolean want) {
        Optional<ModelOccurrence> construct = ModelOccurrence.statedAt(fork.place().occurrence());
        // A body with no reading of what its conditions mean has its forks read as they stand.
        if (meanings == MeaningsOfABody.NONE) {
            return Optional.empty();
        }
        if (construct.isEmpty()) {
            return insideACopyOfTheLibrary(fork)
                    ? Optional.of(WhatTheDeclarationsLeave.whetherRuledOut(MeaningsOfABodyReading
                            .whereItStands(fork.cond(), reads, numbers.reading()), want,
                            numbers.reading()))
                    : Optional.empty();
        }
        // One that has a reading and states nothing at this fork is not read a second way: the
        // fork is not ruled out, for the reason nothing is stated there.
        MeaningsOfABody.Site site =
                new MeaningsOfABody.Site(construct.get(), MeaningsOfABody.Part.Asked.CONDITION);
        return Optional.of(meanings.at(site)
                .map(proposition -> WhatTheDeclarationsLeave.whetherRuledOut(proposition, want,
                        numbers.reading()))
                .orElseGet(() -> new AWayThrough.NotRuledOut(List.of(
                        new WhyNotTaken.MeaningUnread(meanings.whyNothingAt(site))))));
    }

    /** Whether {@code fork} stands in a copy of one of the language's operations, the copy made
     *  where the model called it. */
    private static boolean insideACopyOfTheLibrary(Core.If fork) {
        return fork.place().occurrence().lineage() instanceof OccurrenceLineage.Expansion copy
                && copy.expanded() instanceof ValueName.Stdlib.Operation;
    }

    @Override
    public Predicate<Core.Case> mayTake(Core.Match match) {
        WhatTheDeclarationsLeaveAnArm arms = WhatTheDeclarationsLeaveAnArm.of(match, reads,
                symbols, newtypes, meanings, numbers.reading());
        return arm -> arms.ruledOut(match.cases().indexOf(arm)).isEmpty();
    }

    @Override
    public boolean comesOut(Core e, boolean want, Function<Core.Read, Core> settledBy) {
        if (Core.withoutStanding(e) instanceof Core.Binary binary
                && Comparison.of(binary).isPresent()) {
            switch (WhatTheDeclarationsLeave.whetherRuledOut(MeaningsOfABodyReading.ofAComparison(
                    binary, meanings, reads, numbers.reading()), want, numbers.reading())) {
                case AWayThrough.RuledOut _ -> {
                    return false;
                }
                case AWayThrough.NotRuledOut(var notAsked) when notAsked.isEmpty() -> {
                    return true;
                }
                case AWayThrough.NotRuledOut _ -> { }
            }
        }
        return ComparisonWays.OF_THE_TREE.comesOut(e, want, settledBy);
    }
}
