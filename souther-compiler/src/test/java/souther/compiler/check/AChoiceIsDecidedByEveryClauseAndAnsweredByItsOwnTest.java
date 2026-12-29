package souther.compiler.check;

import net.unit8.notation199x.pattern.PatternParser;
import net.unit8.notation199x.pattern.PatternRead;
import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.observe.WorkFigure;
import souther.compiler.query.Compilation;
import souther.compiler.query.Scopes;
import souther.compiler.regex.PatternPlan;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.values.StoppedReading;
import souther.compiler.values.UnreadReason;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which branches of a choice anybody can be in is the whole declaration's answer, and what a rule
 * left unread is that rule's own.
 *
 * <p>The two pull the reading in different directions and both hold at once. A branch live on its
 * own clause can be impossible under a clause written later, so the decision waits for every clause
 * — and a branch nobody anywhere can be in takes its unread rules with it, since there is no branch
 * for an author to look at. But a clause a neighbour wrote does not read this rule's alternatives
 * for it: whether an alternative of this rule went unread is answered over this rule's clauses
 * alone, or the gap is hidden by a constraint that happens to stand beside it
 * ({@code EveryPartAReadingStoppedOnSaysWhyTest} holds that end).
 *
 * <p>And a branch's fate is aggregated over every place distribution put it. The same written
 * choice stands inside each branch of every choice met with it, live in one place and dead in
 * another — dead is only dead everywhere, and the aggregate cannot depend on the order the clauses
 * were written in.
 */
class AChoiceIsDecidedByEveryClauseAndAnsweredByItsOwnTest {

    private static final String UNREAD_S = souther.compiler.ARuleNoReadingTakesIn.about("s");

    /**
     * One written choice standing in both branches of another, live in one and dead in the other.
     *
     * <p>Distribution puts each alternative of {@code b} beside each alternative of {@code a}:
     * {@code x == 0} is impossible beside {@code x == 1} and possible beside {@code x == 0}. Both
     * of {@code b}'s branches are live somewhere, so neither is dead.
     */
    private static final String LIVE_SOMEWHERE_IS_LIVE = """
            module demo

            data N = { x: Int, s: String }
                invariant a = x == 0 || x == 1
                invariant b =
                    (x == 0 && UNREAD_S)
                    || x == 1
            """.replace("UNREAD_S", UNREAD_S);

    /**
     * A branch dead in every place it stands.
     *
     * <p>{@code x == 2} is impossible beside {@code x == 0} and beside {@code x == 1}, so the
     * branch carrying the rule nothing reads is dead everywhere — and only then do its unread
     * rules go with it.
     */
    private static final String DEAD_EVERYWHERE_IS_DEAD = """
            module demo

            data M = { x: Int, s: String }
                invariant a = x == 0 || x == 1
                invariant b =
                    (x == 2 && UNREAD_S)
                    || x == 0 || x == 1
            """.replace("UNREAD_S", UNREAD_S);

    /**
     * A branch live beside one alternative of a neighbour is live, however dead it is beside
     * another.
     *
     * <p>Live, so the rule this reading has no word for inside it is still a rule somebody wrote
     * about a branch somebody can be in — the question at {@code s} stands. What would fail here is
     * a fate recorded per place rather than aggregated: whichever copy was settled last would win,
     * the branch would be reported dead, and the question would be settled with it.
     */
    @Test
    void aBranchLiveAnywhereIsLive() {
        Map<String, List<UnreadReason>> standing =
                byQuestion(read(LIVE_SOMEWHERE_IS_LIVE, "N"));
        assertTrue(standing.containsKey("invariant N (b) at s"),
                "somebody can be in the branch, so its unread rule is theirs to look at: "
                        + standing);
    }

    /** Dead is only dead everywhere — and then the unread rule goes with the branch. */
    @Test
    void aBranchDeadEverywhereIsDead() {
        Map<String, List<UnreadReason>> standing =
                byQuestion(read(DEAD_EVERYWHERE_IS_DEAD, "M"));
        assertFalse(standing.containsKey("invariant M (b) at s"),
                "no alternative of `a` admits the branch, so there is no branch to look at");
    }

    private static final Term.Interner NAMES = new Term.Interner();
    private static final FactSubject CONSTRAINED = FactSubject.of(NAMES.written("constrained"));
    private static final FactSubject SETTLED = FactSubject.of(NAMES.written("settled"));
    private static final FactSubject UNREAD = FactSubject.of(NAMES.written("unread"));
    /** A machine refused at the figure of how many states one may have. */
    private static final StoppedReading REFUSED = new StoppedReading(
            UnreadReason.PATTERN_TOO_COSTLY, WorkFigure.ADMITTED_VALUES_ONE_MACHINE.at(300));

    /**
     * What a choice left open, decided over the two alternatives as they were written.
     *
     * <p>Two answers of one decision, and they are not the same set. An author has to look at the
     * choice wherever the alternative beside the unread one reached a position; a position is
     * reported wider than the rules only where the choice would be narrower without the unread
     * alternative, which is settled where the values are and arrives here. What neither of them
     * holds is a position the alternative merely settled — a branch nobody can be in settles what
     * it named, and a choice imposes nothing extra there.
     */
    @Test
    void whatAChoiceLeftOpenIsWhatTheAlternativeBesideTheUnreadOneReachedAndWidened() {
        StatedByClauses.AlternativeOpening opened = StatedByClauses.opens(new ClauseOccurrence(0),
                widthRestingOnTheRight(),
                theBranchRead(), theBranchNothingRead());

        assertEquals(Set.of(CONSTRAINED), opened.byValues().byTheRightGoingUnread(),
                "an author is sent here about the position the branch beside it constrained, and"
                        + " not about the one it settled");
        assertEquals(Set.of(CONSTRAINED), opened.byValues().positions(),
                "and the position hears about it, the width there being the unread branch's");
        assertEquals(Set.of(), opened.byValues().byTheLeftGoingUnread(),
                "the left alternative was read, so nothing is open by its going unread");
        assertEquals(Set.of(), opened.byOrder().positions(),
                "and the reading of order read both alternatives, so the width it could not"
                        + " account for is not something an unread alternative left open");
        assertEquals(Set.of(), opened.byOrder().byTheRightGoingUnread(),
                "and it sends an author nowhere for the same reason: which alternative went"
                        + " unread is each reading's own, and the ends had a word for both");
    }

    /**
     * A position neither alternative is why the choice is wide at is one the choice can still speak
     * for, however many of them went unread.
     *
     * <p>{@code (P(a) && f(b)) || (P(a) && f(b))} holds {@code a} exactly where {@code P} does:
     * either branch dropped leaves the other saying the same thing there, so nothing about
     * {@code a} rests on the branch that may hold nothing.
     */
    @Test
    void aPositionNoAlternativeWidenedIsNotOpenedByEitherOfThemGoingUnread() {
        StatedByClauses.AlternativeOpening opened = StatedByClauses.opens(new ClauseOccurrence(0),
                Settlement.WidthDependency.none(),
                theBranchNothingRead(), theBranchNothingRead());

        assertEquals(Set.of(), opened.byValues().positions(),
                "the choice is as wide as it is at every position without either of them");
    }

    /**
     * And where one of two unread alternatives is what the width rests on, the position is opened.
     *
     * <p>The rule holds of a choice neither alternative of which was read whole, as it holds of one
     * where the branch beside the unread one was: {@code (a == A && f(b)) || f(b)} leaves {@code a}
     * at every value only because the right branch is one this compiler cannot show anybody is in.
     * Answered off what the branches took in, both of them holding a clause nothing read would say
     * neither promised anything, and the reading would speak for {@code a}.
     */
    @Test
    void whereTwoUnreadAlternativesAreOneTheWidthRestsOnThePositionIsStillOpened() {
        StatedByClauses.AlternativeOpening opened = StatedByClauses.opens(new ClauseOccurrence(0),
                widthRestingOnTheRight(),
                theBranchNothingRead(), theBranchNothingRead());

        assertEquals(Set.of(CONSTRAINED), opened.byValues().positions(),
                "the right alternative is why the choice is that wide, and nothing read it");
    }

    /**
     * A choice neither reading could show is as wide as it is without its right alternative.
     *
     * <p>Both languages, and the same position in each. What silences the ordered half in the tests
     * below is that its account read every alternative, and a width of nothing there would silence
     * it whatever the accounts said.
     */
    private static Settlement.WidthDependency widthRestingOnTheRight() {
        return new Settlement.WidthDependency(
                new Settlement.Width<>(Set.of(), Set.of(CONSTRAINED)),
                new Settlement.Width<>(Set.of(), Set.of(CONSTRAINED)));
    }

    /**
     * And the reading of ends is sent to the choice by its own alternative going unread.
     *
     * <p>The other half of the same fact, and the one nothing else here reaches. Which alternative
     * a reading had no word for is that reading's, and so is where the branch beside it reached —
     * so an opening of the ends is not the values' answer with another name on it, and holding only
     * the empty case would leave a half that is always empty passing for one that is right.
     *
     * <p>The values read both alternatives here, which is what makes the two answers differ: the
     * ends send an author to this choice and the values send them nowhere, over one written
     * {@code ||}.
     */
    @Test
    void andTheEndsAreSentToTheChoiceByTheirOwnAlternativeGoingUnread() {
        StatedByClauses.AlternativeOpening opened = StatedByClauses.opens(new ClauseOccurrence(0),
                widthRestingOnTheRight(),
                theBranchTheEndsCouldNotRead(), theBranchTheEndsRead());

        assertEquals(Set.of(CONSTRAINED), opened.byOrder().byTheLeftGoingUnread(),
                "the ends had no word for the left alternative, so an author is sent here about"
                        + " the position the right one reached");
        assertEquals(Set.of(), opened.byOrder().byTheRightGoingUnread(),
                "and nowhere for the right, which they read");
        assertEquals(Set.of(), opened.byValues().byTheLeftGoingUnread(),
                "and the values read both, so what they send an author to is not this");
        assertEquals(Set.of(), opened.byValues().byTheRightGoingUnread(),
                "either way round");
    }

    /** A branch the ends had no word for, the values having read it. */
    private static StatedByClauses.Part theBranchTheEndsCouldNotRead() {
        return new StatedByClauses.Part(
                new Adoption<>(Set.of(CONSTRAINED), Set.of(),
                        Set.of(), false, Set.of()),
                new Adoption<>(Set.of(), Set.of(),
                        Set.of(UNREAD), true, Set.of()),
                Adoption.nothing(), Adoption.nothing(), NOTHING_STOPPED,
                Map.of(), Set.of(), Set.of(), EndsLeftOpen.nothing(),
                BoundaryState.nothing(), java.util.Map.of());
    }

    /** And the alternative beside it that both of them read, constraining one position. */
    private static StatedByClauses.Part theBranchTheEndsRead() {
        return new StatedByClauses.Part(
                new Adoption<>(Set.of(CONSTRAINED), Set.of(),
                        Set.of(), false, Set.of()),
                new Adoption<>(Set.of(CONSTRAINED), Set.of(),
                        Set.of(), false, Set.of()),
                Adoption.nothing(), Adoption.nothing(), NOTHING_STOPPED,
                Map.of(), Set.of(), Set.of(), EndsLeftOpen.nothing(),
                BoundaryState.nothing(), java.util.Map.of());
    }

    /** No part here states an end, so none of them stops a position short of its order. */
    private static final Set<FactSubject> NOTHING_STOPPED = Set.of();

    /** A branch that was read, constraining one position and settling another. */
    private static StatedByClauses.Part theBranchRead() {
        return new StatedByClauses.Part(
                new Adoption<>(Set.of(CONSTRAINED), Set.of(SETTLED),
                        Set.of(), false, Set.of()),
                Adoption.nothing(), Adoption.nothing(), Adoption.nothing(), NOTHING_STOPPED,
                Map.of(),
                Set.of(), Set.of(),
                EndsLeftOpen.nothing(),
                BoundaryState.nothing(), java.util.Map.of());
    }

    /** And the alternative beside it that nothing could read. */
    private static StatedByClauses.Part theBranchNothingRead() {
        return new StatedByClauses.Part(
                new Adoption<>(Set.of(), Set.of(), Set.of(UNREAD),
                        true, Set.of()),
                Adoption.nothing(), Adoption.nothing(), Adoption.nothing(), NOTHING_STOPPED,
                Map.of(),
                Set.of(), Set.of(),
                EndsLeftOpen.nothing(),
                BoundaryState.nothing(), java.util.Map.of());
    }

    /**
     * A fate aggregates the same whichever occurrence comes first — the reasons included.
     *
     * <p>{@code Emptiness.joined} alone being commutative is not enough: the reasons probing two
     * occurrences left behind travel with the fate, and two occurrences of one branch can be
     * stopped by two limits. Kept in the order the occurrences were met, the same model written
     * with its clauses the other way round would say the same reasons in a different order — a
     * neighbouring clause's order, which is no order of this rule's.
     */
    @Test
    void aFateAggregatesTheSameWhicheverOccurrenceComesFirst() {
        // Two of the same half, which is where an order could reach the answer. A pair of
        // shortfalls held in the order the copies were met would come out one way round from one
        // side and the other way round from the other, and the aggregate of a branch would be a
        // fact about which copy was settled first.
        Settlement.Sided one = new Settlement.Sided(
                Confinement.Admission.left(souther.compiler.values.Emptiness.UNDECIDED), Map.of(),
                Set.of(new souther.compiler.values.Unbuilt.RuleShortfall<>(UNREAD,
                        aPattern("a{300}"), REFUSED)),
                Set.of());
        Settlement.Sided other = new Settlement.Sided(
                Confinement.Admission.left(souther.compiler.values.Emptiness.UNDECIDED), Map.of(),
                Set.of(new souther.compiler.values.Unbuilt.RuleShortfall<>(UNREAD,
                        aPattern("b{300}"), REFUSED)),
                Set.of());

        assertEquals(one.alsoSeen(other), other.alsoSeen(one),
                "one branch, one aggregate, whichever copy was settled first");
    }

    /** The pattern a rule would have this compiler build, as a plan. */
    private static PatternPlan aPattern(String regex) {
        return PatternPlan.of(((PatternRead.Read) PatternParser.read(regex)).meaning());
    }

    /** Every question of every rule that nothing answered, and what stopped this reading of it. */
    private static Map<String, List<UnreadReason>> byQuestion(FieldDomains read) {
        Map<String, List<UnreadReason>> out = new LinkedHashMap<>();
        read.accounting().values().forEach(accounting ->
                accounting.answers().forEach((owed, outcome) -> {
                    if (outcome instanceof RuleAccounting.Outcome.Unaccounted unaccounted
                            && unaccounted.why()
                                    instanceof RuleAccounting.Why.TheValueReadingSays says) {
                        out.put(accounting.cited().rule().citedName() + " at " + owed,
                                says.why());
                    }
                }));
        return out;
    }

    private static FieldDomains read(String source, String name) {
        Compilation compilation = ACompiledModel.answered(source);
        Symbols symbols = Scopes.derived(compilation.db(), "demo").value();
        TypeSymbol.AtModule at = TypeSymbols.declared(new TypeKey(symbols.module(), name));
        return FieldDomains.of(at,
                RuleReadingContext.unshared(RuleReadings.of(compilation, "demo"),
                        souther.compiler.query.ReadAs.THE_COMPILATION_DOES, TestDay.TODAY));
    }
}
