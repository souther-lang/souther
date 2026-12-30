package souther.compiler.meaning;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Whether a proposition holds, or fails, whichever way each of its parts that is no conjunction or
 * disjunction comes out.
 *
 * <p>Each such part is taken as free of every other: two parts are one only where one is the
 * other's denial and holds wherever the other fails, which is what {@code c || !c} needs. A
 * statement on the applications of a closure and its denial may both hold, and are two parts. So
 * an answer of yes is an answer about the
 * proposition, and an answer of no says only that this did not find one — two comparisons of one
 * number that cannot both fail are two free parts here, and their disjunction is not found to hold.
 *
 * <p>Up to {@link #PARTS_TRIED} parts. Beyond that every assignment is more than a reading asks to be
 * worked through, and the answer is no.
 */
public final class TruthTable {

    /** How many free parts a proposition is worked through for, at most. */
    static final int PARTS_TRIED = 10;

    private TruthTable() {}

    /** Whether {@code stated} holds whichever way its parts come out. */
    public static boolean holdsWhateverItsPartsAre(Proposition stated) {
        return everyAssignmentAnswers(stated, true);
    }

    /** Whether {@code stated} fails whichever way its parts come out. */
    public static boolean failsWhateverItsPartsAre(Proposition stated) {
        return everyAssignmentAnswers(stated, false);
    }

    private static boolean everyAssignmentAnswers(Proposition stated, boolean answer) {
        Map<Spelling, Integer> parts = new LinkedHashMap<>();
        if (!StatementReading.<Boolean>over((each, again) -> partsAt(each, parts, again))
                .read(stated) || parts.size() > PARTS_TRIED) {
            return false;
        }
        for (long assignment = 0; assignment < 1L << parts.size(); assignment++) {
            if (StatementReading.over(new Under(parts, assignment)).read(stated) != answer) {
                return false;
            }
        }
        return true;
    }

    /**
     * Gathers the free parts of {@code stated} into {@code into}, each under the spelling of the one
     * of it and its denial that spells first — or answers false where a part is one nothing read,
     * which comes out no way this can name.
     */
    private static boolean partsAt(Proposition stated, Map<Spelling, Integer> into,
                                   StatementReading<Boolean> again) {
        return switch (stated) {
            case Proposition.Always _ -> true;
            case Proposition.Unread _ -> false;
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.OfTheWays _ -> stated.everyPart(again);
            // A count of statements is one part: what holds whichever way it comes out holds
            // whichever way its statements do.
            case Proposition.Compared _, Proposition.Truth _, Proposition.InCases _,
                 Proposition.Present _, Proposition.InTheStrings _, Proposition.SameValue _,                 Proposition.StringInside _, Proposition.LastToHold _, Proposition.Some _,
                 Proposition.Carried _, Proposition.SomeReachable _, Proposition.OnAnApplication _,
                 Proposition.SoManyHold _ -> aPart(stated, into);
        };
    }

    /** {@code stated} gathered into {@code into} as a free part, which it always is. */
    private static boolean aPart(Proposition stated, Map<Spelling, Integer> into) {
        into.putIfAbsent(spelledAs(stated), into.size());
        return true;
    }

    /** What a statement comes out as under {@code assignment}, which says of each of
     *  {@code parts} by its number whether it holds. */
    private record Under(Map<Spelling, Integer> parts, long assignment)
            implements StatementReading.At<Boolean> {

        @Override
        public Boolean of(Proposition stated, StatementReading<Boolean> again) {
            return switch (stated) {
                case Proposition.Always(boolean holds) -> holds;
                // One that says where it answers holds where it answers and states what it does;
                // its denial is the same answering with the statement denied, and comes out that
                // way here as any other part does.
                case Proposition.All _, Proposition.WhereItAnswers _, Proposition.OfTheWays _ ->
                        stated.everyPart(again);
                case Proposition.Any _ -> stated.anyPart(again);
                case Proposition.Compared _, Proposition.Truth _, Proposition.InCases _,
                     Proposition.Present _, Proposition.InTheStrings _, Proposition.SameValue _,
                     Proposition.StringInside _, Proposition.LastToHold _, Proposition.Some _,
                     Proposition.Carried _, Proposition.SomeReachable _, Proposition.Unread _,
                     Proposition.OnAnApplication _, Proposition.SoManyHold _ -> aPart(stated);
            };
        }

        private boolean aPart(Proposition stated) {
            Spelling spelled = spelledAs(stated);
            boolean set = (assignment >> parts.get(spelled) & 1L) == 1L;
            return spelled.equals(stated.spelling()) == set;
        }
    }

    /**
     * The free part {@code part} comes out as: the spelling of whichever of it and its denial
     * spells first, where its denial holds wherever it fails ({@link
     * Proposition#deniedWhereverItFails}), so the two are one part; and its own spelling where not,
     * so it and its denial are two parts, free of each other.
     */
    private static Spelling spelledAs(Proposition part) {
        if (!Proposition.deniedWhereverItFails(part)) {
            return part.spelling();
        }
        Spelling denied = part.denied().spelling();
        return part.spelling().compareTo(denied) <= 0 ? part.spelling() : denied;
    }
}
