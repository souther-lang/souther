package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;

import java.util.HashMap;
import java.util.Map;

/**
 * How many ways one condition has been split into on the way down to where it is being read.
 *
 * <p>What a reading comes to turns on the values it reads and on what is settled of them, and is
 * the same however many ways led to it. So this is no part of an {@link InputReads}: whoever
 * splits the condition holds it for as long as it reads one of the ways, and a value read again
 * in less than all that is settled there is read on no fewer ways for it.
 *
 * @param others how many ways everything that is not told by one question splits it into
 * @param told   which way a run goes, by each question some choice is told by
 */
public record WaysApart(long others, Map<WhatDecides<?>, WhichWay> told) {

    /** Not split by anything. */
    public static final WaysApart ONE = new WaysApart(1, Map.of());

    public WaysApart {
        told = Map.copyOf(told);
    }

    /** How many ways there are: each way by one question goes with every way by another. */
    public long many() {
        return told.values().stream().mapToLong(WhichWay::many).reduce(others, (a, b) -> a * b);
    }

    /** These, each split into {@code more}. */
    public WaysApart into(long more) {
        return new WaysApart(others * more, told);
    }

    /**
     * These, each split by which arm of {@code choice} a run takes.
     *
     * <p>Two choices told by one question split it into as many ways as there are for both to come
     * out: a run on an arm of the one is on some arms of the other and not on the rest.
     */
    public WaysApart byTheArmsOf(Denotation choice, Symbols symbols,
                                 DeclarationNewtypes newtypes) {
        RunsWhere.OfEachArm arms =
                RunsWhere.takingEach(choice.value(), choice.at(), symbols, newtypes);
        if (arms.told() == null) {
            return into(arms.each().size());
        }
        Map<WhatDecides<?>, WhichWay> both = new HashMap<>(told);
        both.merge(arms.told().what(), arms.told(), WhichWay::and);
        return new WaysApart(others, both);
    }
}
