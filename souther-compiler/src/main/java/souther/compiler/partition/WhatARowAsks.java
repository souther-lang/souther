package souther.compiler.partition;

import souther.compiler.check.HowAValueIsMade;
import souther.compiler.identity.MadeOfParts;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionArgument;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.ValueIdentity;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.Place;
import souther.compiler.numeric.Text;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Which calls of a dependency ask it one question on every row past a way.
 *
 * <p>What stands a dependency in is given by the arguments a run hands it and by nothing else — one
 * value on a row, one for each list of arguments in a table. So two calls are answered alike
 * wherever the row puts one value at both, however the two are written: a way on which {@code n} is
 * one leaves {@code load(n)} and {@code load(1)} one question, and no table answers them apart.
 *
 * <p>Two values are one where the row puts one at both, and where they are made the same way of
 * values that are: what an operation works out of {@code n} it works out of one, and what a
 * dependency answers one question it answers whoever asks it.
 *
 * <p>Two calls this does not find alike may still be: what a way says of an argument that is no
 * number, text or truth of one position is not read here.
 */
public final class WhatARowAsks {

    /** Of rows nothing is known of, where only arguments that are one value on every row are. */
    public static final WhatARowAsks AS_WRITTEN = new WhatARowAsks(null);

    private final Reachability.Reaching way;
    private final MadeOfParts<DecisionArgument> onTheRow = new MadeOfParts<>() {

        @Override
        public List<DecisionArgument> parts(DecisionArgument of) {
            return switch (of) {
                case DecisionArgument.WorkedOut made -> made.parts();
                case DecisionArgument.OfASubject(DecisionSubject.AnAnswer answer) ->
                        answer.answered().arguments();
                case DecisionArgument.OfASubject _, DecisionArgument.OfNumbers _ -> List.of();
            };
        }

        @Override
        public boolean isAPair(DecisionArgument of) {
            return false;
        }

        @Override
        public boolean alikeButForTheirParts(DecisionArgument one, DecisionArgument other) {
            return switch (one) {
                case DecisionArgument.WorkedOut mine ->
                        other instanceof DecisionArgument.WorkedOut theirs && mine.isMadeAs(theirs);
                case DecisionArgument.OfASubject(DecisionSubject.AnAnswer mine) ->
                        other instanceof DecisionArgument.OfASubject(
                                DecisionSubject.AnAnswer theirs)
                                && mine.answered().dependency().equals(
                                        theirs.answered().dependency())
                                && mine.steps().equals(theirs.steps())
                                && isOnePlace(mine.steps());
                case DecisionArgument.OfASubject _, DecisionArgument.OfNumbers _ -> false;
            };
        }

        @Override
        public boolean knownAlike(DecisionArgument one, DecisionArgument other) {
            return one.equals(other) || (way != null && isOneValueOnTheWay(one, other));
        }
    };

    private WhatARowAsks(Reachability.Reaching way) {
        this.way = way;
    }

    /** Of the rows past {@code way}. */
    public static WhatARowAsks along(Reachability.Reaching way) {
        return new WhatARowAsks(way);
    }

    /** Which of {@code told} {@code asked} is the same question as, counting from nought: the last
     *  of them, added there, where it is none of those before. */
    int question(List<DecisionArgument> asked, List<List<DecisionArgument>> told) {
        for (int at = 0; at < told.size(); at++) {
            List<DecisionArgument> each = told.get(at);
            if (each.size() == asked.size() && IntStream.range(0, each.size())
                    .allMatch(of -> onTheRow.alike(each.get(of), asked.get(of)))) {
                return at;
            }
        }
        told.add(asked);
        return told.size() - 1;
    }

    private boolean isOneValueOnTheWay(DecisionArgument one, DecisionArgument other) {
        LinearForm<NumericTerm> here = numberOf(one);
        LinearForm<NumericTerm> there = numberOf(other);
        return (here != null && there != null
                && here.minus(there) instanceof ExactAnswer.Held<LinearForm<NumericTerm>>(var apart)
                && (apart.coefs().isEmpty() ? apart.constant().signum() == 0
                        : onlyPlaceOf(apart) instanceof Count by && by.signum() == 0))
                || asWritten(one).equals(asWritten(other));
    }

    /** {@code argument}, or the text or the truth the way leaves the one value of, as an argument
     *  written so is. */
    private DecisionArgument asWritten(DecisionArgument argument) {
        if (!(argument instanceof DecisionArgument.OfASubject(var subject))
                || !(writtenAt(subject) instanceof NumericTerm.ValueOf place)) {
            return argument;
        }
        Boolean truth = way.truths().at().get(place.subjectPath());
        HowAValueIsMade only = truth != null ? new HowAValueIsMade.ATruth(truth)
                : onlyPlaceOf(LinearForm.atom(place)) instanceof Text(String text)
                        ? new HowAValueIsMade.AText(text) : null;
        return only == null ? argument : new DecisionArgument.WorkedOut(argument.spelled(),
                new DecisionArgument.WhatWorksItOut.AnyValue(only), List.of());
    }

    /** The one place {@code form} is at on every row past the way, or null where it is no one. */
    private Place onlyPlaceOf(LinearForm<NumericTerm> form) {
        return (way.region().projectionOf(form)
                instanceof NumericDomain.FormProjection.Within(NumericDomain.Bounds bounds)
                && bounds != null && bounds.min() != null && bounds.max() != null
                && bounds.min().at().equals(bounds.max().at())) ? bounds.min().at() : null;
    }

    private static LinearForm<NumericTerm> numberOf(DecisionArgument argument) {
        return switch (argument) {
            case DecisionArgument.OfNumbers(var form) -> form;
            case DecisionArgument.WorkedOut _ -> null;
            case DecisionArgument.OfASubject(var subject) -> writtenAt(subject)
                    instanceof NumericTerm.ValueOf place ? LinearForm.atom(place) : null;
        };
    }

    /** What a row writes at {@code subject}, where that is one position of the input: not inside
     *  an element, which is a position of each. Null where it is none. */
    static NumericTerm.ValueOf writtenAt(DecisionSubject subject) {
        return (subject instanceof DecisionSubject.AnInput(TermPath at, ValueIdentity identity)
                && identity.equals(ValueIdentity.AT_THE_POSITION) && isOnePlace(at.steps()))
                ? new NumericTerm.ValueOf(at) : null;
    }

    private static boolean isOnePlace(List<TermPath.Step> steps) {
        return steps.stream().noneMatch(step -> step instanceof TermPath.Step.Element
                || step instanceof TermPath.Step.Key);
    }
}
