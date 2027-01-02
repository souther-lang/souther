package souther.compiler.partition;

import souther.compiler.inputs.ATruthAsked;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.ReadMeaning;
import souther.compiler.inputs.ThereTogether;
import souther.compiler.meaning.Proposition;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/**
 * Which occurrences of a container written out are there on some row: each thing an occurrence was
 * kept by — a truth, or an arm a run takes — read where it was decided
 * ({@link #stated}).
 *
 * <p>The one decision every reader of an occurrence takes. A truth that holds on no row drops the
 * occurrence for every reader alike — no run hands it to a closure, nothing stated of it is part of
 * a statement about some element or of a count of them, and no value of it is one a name takes —
 * and one that holds on every row is no condition. Nor is one the way here has settled, by an arm
 * taken or by a truth that kept another element: the runs on it are the ones it came out so on.
 * And two things that ask one question and want two answers hold on no row between them, each of
 * them one some row meets.
 * Decided by each reader for itself, one would read an application another had left out, and a
 * reading that stopped on an element no run has would stop the elements that are there.
 */
final class KeptTruths {

    private KeptTruths() {
    }

    /**
     * What an occurrence of a container written out being kept by {@code kept} states: its truth
     * coming out the way it was kept by, or its arm being the one a run takes — each read as any
     * truth or arm of a fork is.
     */
    static Proposition stated(ReadMeaning.Occurrence.Kept kept, InputReading read) {
        return switch (kept) {
            case ReadMeaning.Occurrence.Kept.ATruth(Denotation truth, boolean holds,
                                                    OptionalInt _) -> {
                Proposition stated = Pullback.ofATruth(truth.value(), truth.at(), read)
                        .proposition();
                yield holds ? stated : Denial.of(stated, read);
            }
            case ReadMeaning.Occurrence.Kept.AnArm(Denotation fork, int part) ->
                    Pullback.ofTheArm(fork.value(), part, fork.at(), read).proposition();
        };
    }

    /** What decides, for a reading of {@code read}'s input, which occurrences are there. */
    static ReadMeaning.WhereKept readIn(InputReading read) {
        return keptWhere -> stillOpen(keptWhere, read);
    }

    private static List<ReadMeaning.Occurrence.Kept> stillOpen(
            List<ReadMeaning.Occurrence.Kept> keptWhere, InputReading read) {
        if (keptWhere.isEmpty()) {
            return keptWhere;
        }
        List<ReadMeaning.Occurrence.Kept> out = new ArrayList<>();
        for (ReadMeaning.Occurrence.Kept kept : keptWhere) {
            if (kept instanceof ReadMeaning.Occurrence.Kept.ATruth(Denotation truth, boolean holds,
                                                                   OptionalInt _)
                    && ATruthAsked.settled(truth, read.symbols(), read.newtypes()).orElse(null)
                            instanceof Boolean settled) {
                if (settled != holds) {
                    return null;
                }
                continue;
            }
            switch (stated(kept, read)) {
                case Proposition.Always(boolean holds) when !holds -> {
                    return null;
                }
                case Proposition.Always _ -> { }
                case Proposition.Compared _, Proposition.Truth _, Proposition.InCases _,
                     Proposition.Present _, Proposition.InTheStrings _, Proposition.SameValue _,                     Proposition.StringInside _, Proposition.LastToHold _, Proposition.All _,
                     Proposition.Any _,
                     Proposition.Some _,
                     Proposition.Carried _, Proposition.SomeReachable _, Proposition.Unread _,
                     Proposition.OnAnApplication _, Proposition.SoManyHold _,
                     Proposition.WhereItAnswers _, Proposition.OfTheWays _ -> out.add(kept);
            }
        }
        if (!ThereTogether.onSomeRun(out, read.symbols(), read.newtypes())) {
            return null;
        }
        return out.size() == keptWhere.size() ? keptWhere : out;
    }
}
