package souther.compiler.partition;

import souther.compiler.cst.CstLexer;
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
 * <p>Two calls this does not find alike may still be: what a way says of an argument that is no
 * number, text or truth of one position is not read here.
 */
public final class WhatARowAsks {

    /** Of rows nothing is known of, where only arguments written alike are. */
    public static final WhatARowAsks AS_WRITTEN = new WhatARowAsks(null);

    private final Reachability.Reaching way;

    private WhatARowAsks(Reachability.Reaching way) {
        this.way = way;
    }

    /** Of the rows past {@code way}. */
    public static WhatARowAsks along(Reachability.Reaching way) {
        return new WhatARowAsks(way);
    }

    /** The one of {@code told} that {@code asked} is the same question as, or {@code asked} itself,
     *  added to them, where it is none of them. */
    List<DecisionArgument> question(List<DecisionArgument> asked,
                                    List<List<DecisionArgument>> told) {
        for (List<DecisionArgument> each : told) {
            if (each.size() == asked.size() && IntStream.range(0, each.size())
                    .allMatch(at -> alike(each.get(at), asked.get(at)))) {
                return each;
            }
        }
        told.add(asked);
        return asked;
    }

    private boolean alike(DecisionArgument one, DecisionArgument other) {
        if (one.equals(other)) {
            return true;
        }
        if (way == null) {
            return false;
        }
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
        Boolean held = way.truths().at().get(place.subjectPath());
        if (held != null) {
            return new DecisionArgument.WorkedOut(held.toString());
        }
        return onlyPlaceOf(LinearForm.atom(place)) instanceof Text(String text)
                ? new DecisionArgument.WorkedOut(CstLexer.literalOf(text)) : argument;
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
            case DecisionArgument.OfANumber(var value) -> LinearForm.constant(value);
            case DecisionArgument.WorkedOut(var _, var number) -> number.orElse(null);
            case DecisionArgument.OfASubject(var subject) -> writtenAt(subject)
                    instanceof NumericTerm.ValueOf place ? LinearForm.atom(place) : null;
        };
    }

    /** What a row writes at {@code subject}, where that is one position of the input: not inside
     *  an element, which is a position of each. Null where it is none. */
    static NumericTerm.ValueOf writtenAt(DecisionSubject subject) {
        return (subject instanceof DecisionSubject.AnInput(TermPath at, ValueIdentity identity)
                && identity.equals(ValueIdentity.AT_THE_POSITION)
                && at.steps().stream().noneMatch(step -> step instanceof TermPath.Step.Element
                        || step instanceof TermPath.Step.Key))
                ? new NumericTerm.ValueOf(at) : null;
    }
}
