package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.Symbols;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The runs an element of a container written out is there on, as what it was kept by says them.
 *
 * <p>Read off what it was kept by once, where which elements there are is decided
 * ({@link ReadMeaning.WhereKept}), and handed on from there: that an element is there on no run,
 * and that it is there on the runs another is or is not, are both said of these.
 */
public final class ThereOn {

    private final List<ReadMeaning.Occurrence.Kept> keptWhere;
    private final RunsWhere runs;
    private final List<WhichWay> told;
    private final boolean certain;

    private ThereOn(List<ReadMeaning.Occurrence.Kept> keptWhere, RunsWhere runs,
                    List<WhichWay> told, boolean certain) {
        this.keptWhere = keptWhere;
        this.runs = runs;
        this.told = told;
        this.certain = certain;
    }

    /** The runs everything in {@code keptWhere} came out on the way the element was kept by it. */
    public static ThereOn of(List<ReadMeaning.Occurrence.Kept> keptWhere, Symbols symbols,
                             DeclarationNewtypes newtypes) {
        RunsWhere runs = RunsWhere.EVERY;
        List<WhichWay> told = new ArrayList<>();
        boolean certain = true;
        for (ReadMeaning.Occurrence.Kept kept : keptWhere) {
            switch (kept) {
                case ReadMeaning.Occurrence.Kept.ATruth(var truth, boolean holds, var _) -> {
                    ATruthAsked asked = ATruthAsked.of(truth, symbols, newtypes);
                    runs = runs.and(asked.where(holds));
                    told.add(WhichWay.ofATruth(asked.question()));
                }
                case ReadMeaning.Occurrence.Kept.AnArm(var fork, int part) -> {
                    RunsWhere.OfEachArm arms =
                            RunsWhere.takingEach(fork.value(), fork.at(), symbols, newtypes);
                    runs = runs.and(arms.each().get(part));
                    // Where no one question tells the arms of a choice apart, what is said of an
                    // arm is what a run taking it answers and not that one answering so takes it:
                    // the arm is left one a run may take, whatever the others do.
                    if (arms.told() == null) {
                        certain = false;
                    } else {
                        told.add(arms.told());
                    }
                }
            }
        }
        return new ThereOn(keptWhere, runs, told, certain);
    }

    /** Of an element whose conditions nothing read: some of the runs, where it was kept by any. */
    static ThereOn unread(List<ReadMeaning.Occurrence.Kept> keptWhere) {
        return new ThereOn(keptWhere, RunsWhere.EVERY, List.of(), keptWhere.isEmpty());
    }

    /** What the element was kept by. */
    List<ReadMeaning.Occurrence.Kept> keptWhere() {
        return keptWhere;
    }

    /** Whether any run is one of these: none is where two things that kept the element ask one
     *  question and want two answers. */
    public boolean isSomeRun() {
        return !runs.isNone();
    }

    /** How a run goes by each question that tells these runs from the rest. */
    List<WhichWay> told() {
        return told;
    }

    /** How each of those questions came out on these. */
    RunsWhere byWhatTellsThem() {
        Set<WhatDecides<?>> asked = told.stream().map(WhichWay::what).collect(Collectors.toSet());
        return runs.only(asked);
    }

    /** Whether every run that answers them so is one of these. */
    boolean isCertain() {
        return certain;
    }
}
