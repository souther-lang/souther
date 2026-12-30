package souther.compiler.meaning;

import souther.compiler.observe.Figure;
import souther.compiler.partition.CompositionBudget;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * A statement with every count of statements in it written out as the choices of which of them
 * hold, for one reader that takes a statement apart as conjunctions and disjunctions and has no
 * reading of a count of its own — or the figure the writing out stopped at.
 *
 * <p>The one place such a reader is handed choices. Held to figures by what the reader is handed
 * in all, and not count by count: a statement holding two counts each within the figures could
 * otherwise come to twice what any one is held to. Each count is handed no more choices than one
 * condition is read in, and every count in the statement together no more parts than
 * {@link CompositionBudget#PARTS_THE_CHOICES_OF_A_COUNT_COME_TO}. A count's choices are written out
 * once, and charged to every reader they are handed to, which walks them each time.
 *
 * <p>What a search reaches is written out too, so no count is left anywhere a reader goes.
 */
public final class CountsWrittenOut {

    private static final CompositionBudget PARTS =
            CompositionBudget.PARTS_THE_CHOICES_OF_A_COUNT_COME_TO;

    /** What a reader is handed. */
    public sealed interface Handed permits Written, PastAFigure {}

    /** {@code stated} with no count left in it. */
    public record Written(Proposition stated) implements Handed {

        public Written {
            Objects.requireNonNull(stated, "something is handed");
        }
    }

    /** No statement, the counts in it written out being past the figure they were held to,
     *  {@code stoppedAt}. */
    public record PastAFigure(Figure.Budget stoppedAt) implements Handed {

        public PastAFigure {
            Objects.requireNonNull(stoppedAt, "a writing out stops at some figure");
        }
    }

    /**
     * What each statement was handed as, kept while the statement is held: every reader asks where
     * a statement enters it, and some of them are asked of one statement again and again. A
     * statement handed as itself is kept as nothing and not as itself, which the entry holding it
     * would keep from ever being let go.
     *
     * <p>Kept for each figure the readings of one condition are held to, since what a statement is
     * written out as, or whether it is written out at all, turns on it, and a compilation held to
     * one figure is not handed what was kept for another.
     */
    private static final Map<Proposition, Map<Integer, Optional<Handed>>> HANDED =
            new WeakHashMap<>();

    /** The same, for a reader that reads a count itself wherever it stands outside an element of a
     *  container ({@link #outsideElementsOf}). */
    private static final Map<Proposition, Map<Integer, Optional<Handed>>>
            HANDED_OUTSIDE_ELEMENTS = new WeakHashMap<>();

    private long partsLeft = PARTS.maximum();
    /** Whether a count outside every element of a container is left as it is. */
    private boolean leavingCounts;

    /** Whether each count leaves its statements as they are, which is the count's alone to say
     *  however many counts hold it, so a count inside many is asked once for all that is written
     *  out here. */
    private final Map<Proposition.SoManyHold, Boolean> leavesKept;

    private final Writing eachPart = new Writing();

    private CountsWrittenOut(boolean leavingCounts, Map<Proposition.SoManyHold, Boolean> kept) {
        this.leavingCounts = leavingCounts;
        this.leavesKept = kept;
    }

    /** What {@code stated} is handed to such a reader as. */
    public static Handed of(Proposition stated) {
        return of(stated, false, HANDED);
    }

    /**
     * What {@code stated} is handed to a reader that reads a count of statements itself, as far as
     * it can: a count is left as it is wherever it stands outside the element of a container, and
     * written out inside one, where the statements are met by each element apart.
     *
     * <p>A count whose statements are themselves counts inside an element is written out whole.
     */
    public static Handed outsideElementsOf(Proposition stated) {
        return of(stated, true, HANDED_OUTSIDE_ELEMENTS);
    }

    /**
     * Whether writing out {@code stated} as {@link #outsideElementsOf} does leaves it as it is: no
     * count in it is written out, so what it is handed as is what it says.
     *
     * <p>Told by what it is handed as being {@code stated} itself. Writing out hands back each
     * proposition it changes nothing in, and kept answers hand back the one asked, so a
     * proposition handed back as another is one something was written out of.
     */
    public static boolean writesNothingOutOf(Proposition stated) {
        return outsideElementsOf(stated) instanceof Written(Proposition written)
                && written == stated;
    }

    private static Handed of(Proposition stated, boolean leavingCounts,
                             Map<Proposition, Map<Integer, Optional<Handed>>> handedBefore) {
        int readings = CompositionBudget.READINGS_OF_ONE_CONDITION.maximum();
        synchronized (handedBefore) {
            Map<Integer, Optional<Handed>> byFigure = handedBefore.get(stated);
            Optional<Handed> kept = byFigure == null ? null : byFigure.get(readings);
            if (kept != null) {
                return kept.orElseGet(() -> new Written(stated));
            }
        }
        CountsWrittenOut writing = new CountsWrittenOut(leavingCounts, new IdentityHashMap<>());
        Handed handed = writing.eachPart.read(stated);
        synchronized (handedBefore) {
            handedBefore.computeIfAbsent(stated, _ -> new HashMap<>()).putIfAbsent(readings,
                    handed instanceof Written(Proposition written) && written == stated
                            ? Optional.empty() : Optional.of(handed));
        }
        return handed;
    }

    /** What a statement came to written out, and how many of the parts the writing may spend it
     *  spent. */
    private record Done(Written written, long spent) {}

    /** What each statement came to, by whether a count outside an element is left as it is. A
     *  statement held in several places is written out once: written out again it comes to the
     *  same and spends the same, which is spent again where it stands. */
    private final Map<Proposition, Done> done = new IdentityHashMap<>();
    private final Map<Proposition, Done> doneLeavingCounts = new IdentityHashMap<>();

    /** {@code stated}, which is not written out as its parts are where it stands, written out. */
    private Handed writtenAlone(Proposition stated) {
        return switch (stated) {
            case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                 Proposition.OnAnApplication _ ->
                    throw new IllegalArgumentException("a join is written out as its parts are");
            case Proposition.SoManyHold counted when leavingCounts && leaves(counted) ->
                    new Written(counted);
            case Proposition.SoManyHold counted -> choicesOf(counted);
            case Proposition.OfTheWays ways -> casesOf(ways);
            // Every count in a statement an element of a container meets is met by each element
            // apart.
            case Proposition.Some _, Proposition.SomeReachable _ -> {
                boolean leaving = leavingCounts;
                leavingCounts = false;
                Handed handed = ofItsParts(stated);
                leavingCounts = leaving;
                yield handed;
            }
            case Proposition.Always _, Proposition.Compared _, Proposition.Truth _,
                 Proposition.InCases _, Proposition.Present _, Proposition.InTheStrings _,
                 Proposition.SameValue _, Proposition.StringInside _, Proposition.LastToHold _,
                 Proposition.Carried _, Proposition.Unread _ -> new Written(stated);
        };
    }

    /** {@code stated} with each of its parts written out, or the figure the first of them to stop
     *  was stopped at. */
    private Handed ofItsParts(Proposition stated) {
        Proposition.OfOtherParts made = new Proposition.OfOtherParts(stated);
        for (Handed part : stated.overParts(eachPart)) {
            if (!(part instanceof Written(Proposition written))) {
                return part;
            }
            made.put(written);
        }
        return new Written(made.statement());
    }

    private Handed choicesOf(Proposition.SoManyHold counted) {
        WhichOfThemHold.Written written = counted.writtenForAReader();
        if (written.choices() == null) {
            return new PastAFigure(written.stoppedAt());
        }
        if (written.parts() > partsLeft) {
            return new PastAFigure(PARTS.reached());
        }
        partsLeft -= written.parts();
        return eachPart.read(written.choices());
    }

    /**
     * The cases {@code ways} is written out as. They are walked by whoever it is handed to, so they
     * are held to what a reader is handed in all, as the choices of a count are: by the parts they
     * come to, which is what a reader walks and not how many ways there were.
     */
    private Handed casesOf(Proposition.OfTheWays ways) {
        Proposition cases = ways.written();
        long parts = Conclusion.countingTo(PARTS).partsWrittenOut(cases);
        if (parts > partsLeft) {
            return new PastAFigure(PARTS.reached());
        }
        partsLeft -= parts;
        return eachPart.read(cases);
    }

    /** Whether no count stands inside an element of a container in the statements of
     *  {@code counted}, outside which a count is left as it is. */
    private boolean leaves(Proposition.SoManyHold counted) {
        Boolean known = leavesKept.get(counted);
        if (known != null) {
            return known;
        }
        CountsWrittenOut writing = new CountsWrittenOut(true, leavesKept);
        boolean leaves = true;
        for (Proposition each : counted.statements()) {
            if (!(writing.eachPart.read(each) instanceof Written(Proposition written))
                    || written != each) {
                leaves = false;
                break;
            }
        }
        leavesKept.put(counted, leaves);
        return leaves;
    }

    /** This writing out, as the parts of a statement are handed it: a statement written out, or
     *  the figure the writing stopped at. */
    final class Writing implements EachOnce<Handed> {

        private Writing() {
        }

        @Override
        public Handed read(Proposition stated) {
            Map<Proposition, Done> kept = leavingCounts ? doneLeavingCounts : done;
            Done known = kept.get(stated);
            if (known != null) {
                if (known.spent() > partsLeft) {
                    return new PastAFigure(PARTS.reached());
                }
                partsLeft -= known.spent();
                return known.written();
            }
            long before = partsLeft;
            Handed handed = switch (stated) {
                case Proposition.All _, Proposition.Any _, Proposition.WhereItAnswers _,
                     Proposition.OnAnApplication _ -> ofItsParts(stated);
                default -> writtenAlone(stated);
            };
            if (handed instanceof Written written) {
                kept.put(stated, new Done(written, before - partsLeft));
            }
            return handed;
        }
    }
}
