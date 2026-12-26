package souther.compiler.partition;

import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.Set;
import java.util.function.Function;

/**
 * What a search that composed nothing came back with.
 *
 * <p>Its word, and what of this compiler's it met on the way to that word. The two travel as one
 * value because they are one answer: the word says the question is open, and only what was met says
 * whether a number somebody raises reaches it. Handed on separately, one of them arrives and the
 * other is read for the first and dropped — which is how a search this compiler ended came to reach
 * an author as work they had to do, with nothing in it to act on.
 *
 * <p>Held beside the word rather than inside it, the way every other stop in this compiler holds
 * it. The word such a search comes back with is the figures' to say wherever figures stopped it
 * ({@link Generator.UnresolvedCombination.Reason#wordFor}), so a word that carried them would be
 * one answer kept twice and free to part from itself.
 *
 * <p><b>What the search met and what it was handed are two things.</b> A figure that stopped the
 * search is met on the way and the word is the answer of a search that did not finish. A figure
 * that cut the plan the search ran over short, or left it no plan at all, is not met by the search:
 * the search ran to the end of what it was handed, or never ran, and its word is about less than
 * the point had. Both are numbers an author could raise, and a reader told the second as the first
 * is told a search stopped that did not.
 *
 * @param why     what the search says, in the words a report prints
 * @param met     what of this compiler's it met on the way, and nothing where it met nothing
 * @param planCut the figures that cut short the plan it ran over, or left it none, and nothing
 *                where it ran over the whole of the point
 */
public record CameToNothing(Generator.UnresolvedCombination why, CompositionShortfall met,
                            Set<CompositionBudget> planCut) {

    public CameToNothing {
        if (why == null) {
            throw new IllegalArgumentException("a search that came to nothing says what happened");
        }
        if (met == null || planCut == null) {
            throw new IllegalArgumentException("a search says what of this compiler's it met and"
                    + " what cut its plan short, or that there was none: " + why);
        }
        planCut = Set.copyOf(planCut);
    }

    /**
     * Whether this shows the rules leave nothing: a word that proves, over everything there was.
     *
     * <p>The one place that is asked, and never the word alone. A proof is the rules leaving
     * nothing over everything the point had, and two things beside the word say the search did
     * not have that. What it met of this compiler's on the way is a search that did not finish.
     * A plan cut short is a search over less than the point had, whose word is kept as that
     * search's own answer about the part it was handed — which a reader is told, and which is no
     * proof about the point. A reader asking the word alone is told a proof about whichever of
     * these it forgot.
     */
    public boolean proves() {
        return why.reason() != null && why.reason().provesInfeasible() && met.nothing()
                && planCut.isEmpty();
    }

    /**
     * This, as a search that also met {@code more} on the way: what it met added up, and the word
     * for all of it, which is the figures' where figures were met
     * ({@link SearchShortfall#wordFor}, the rule every search's word is given by).
     */
    public CameToNothing alsoMet(CompositionShortfall more) {
        if (more.nothing()) {
            return this;
        }
        CompositionShortfall all = met.and(more);
        return new CameToNothing(new Generator.UnresolvedCombination(why.classes(),
                new SearchShortfall(all, why.beside().shortOf(), false, false, Optional.empty(),
                        Optional.empty()).wordFor(why.reason()),
                why.detail(), why.told(), why.beside()), all, planCut);
    }

    /**
     * This, beside values the search did not come to for want of room to build them: the word for a
     * search that left something untried, unless a figure's word already says so. What it came to is
     * over less than there was, and is no proof.
     */
    public CameToNothing leavingSomeUnbuilt() {
        return met.figures().isEmpty()
                ? new CameToNothing(new Generator.UnresolvedCombination(why.classes(),
                        Generator.UnresolvedCombination.Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED,
                        why.detail(), why.told(), why.beside()), met, planCut)
                : this;
    }

    /**
     * These as the answers they are: each word once, with what every search that came back with it
     * met added up under it.
     *
     * <p><b>The one law for putting two of these together, and every carrier of them applies it.</b>
     * The two halves join differently — a word is what makes two answers one answer, and what was
     * met is information that adds up — and a caller that let the container decide had them joined
     * by whether the whole value was equal. Two searches that came back with one word having met
     * two different figures were then two answers about one thing, and a reader met the same class
     * twice with half the figures apiece.
     *
     * <p>Held to at construction rather than asked of whoever puts a list together. A carrier that
     * holds two of these under one word is a state nothing downstream can read correctly, so it is
     * not a state anything can build — which is what keeps the law from being one more thing a new
     * caller has to know.
     *
     * <p>In the order the words were first met, which is the order a search met them in.
     */
    public static List<CameToNothing> joined(Collection<CameToNothing> all) {
        return joinedAsShown(all, why -> why);
    }

    /**
     * The same law, for a reader that shows less of a word than the word holds.
     *
     * <p>Two words that differ only in what a reader does not show are one word to that reader,
     * and written as two they are one sentence said twice with half of what was met apiece. So a
     * reader joins under what it shows, and what each met adds up under it as it does under the
     * whole word. The word kept is the first one's, which differs from the rest only in what is not
     * shown.
     *
     * @param shown what the reader's sentence for a word is made from — the parts of it the reader
     *              prints, and not the sentence, which would join two words worded alike
     */
    public static List<CameToNothing> joinedAsShown(
            Collection<CameToNothing> all,
            Function<Generator.UnresolvedCombination, ?> shown) {
        SequencedMap<Object, CameToNothing> under = new LinkedHashMap<>();
        for (CameToNothing each : all) {
            under.merge(shown.apply(each.why()), each, CameToNothing::and);
        }
        return List.copyOf(under.values());
    }

    /**
     * One that met nothing of this compiler's on the way and was handed the whole of the point.
     *
     * <p>Named rather than left as the shorter of two constructors, so that a caller saying it is
     * saying it. A search that met a figure and was written this way is the figure dropped again,
     * and the difference between the two spellings is what a reader is asked to do about the
     * answer.
     */
    public static CameToNothing metNothing(Generator.UnresolvedCombination why) {
        return new CameToNothing(why, CompositionShortfall.NONE, Set.of());
    }

    /** This and another search with a word shown alike, as one answer holding what both met. */
    private CameToNothing and(CameToNothing other) {
        Set<CompositionBudget> cut = EnumSet.noneOf(CompositionBudget.class);
        cut.addAll(planCut);
        cut.addAll(other.planCut());
        return new CameToNothing(why, met.and(other.met()), cut);
    }
}
