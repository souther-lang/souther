package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.RuleReadings;
import souther.compiler.inputs.ElementsNamed;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.numeric.WholeNumberRuns;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.ExpansionLineage;
import souther.compiler.types.ModelOccurrence;
import souther.compiler.types.SourceConstruct;
import souther.compiler.types.SourceConstructOrigin;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;
import souther.compiler.types.WrittenOwner;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * A condition whose statements only a run checks hold an element to one
 * class, and weigh it elsewhere only in a remainder coming round as often, says what remainder of
 * the input's numbers a run passing them leaves: {@code floorMod(n + 5, 7) = 0} holds {@code n}
 * at 2 round 7, so {@code floorMod(d - a + n + 6, 7) = 0} leaves {@code floorMod(d - a, 7)} at 6
 * on every element that passes. Held beside a remainder of the input that leaves another, the way
 * is one no row takes, and the statements that prove it are the case's own.
 *
 * <p>Only what follows from one condition's statements of one element: a class another condition
 * states, a class of another element, a class the input decides, or a remainder coming round
 * over more elements than the class's members are apart says nothing, and the way stays open —
 * which proves nothing of it.
 */
class AStatementHoldingAnElementToOneClassSaysWhatRemaindersARunLeavesTest {

    private static final ConditionReportAnchor WHERE =
            new ConditionReportAnchor.WhereTheReadingMetIt("m",
                    new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, 0));
    private static final NumericTerm A = new NumericTerm.ValueOf(TermPath.of("r").then("a"));
    private static final NumericTerm D = new NumericTerm.ValueOf(TermPath.of("r").then("d"));
    private static final NumericTerm DAYS = new NumericTerm.ValueOf(TermPath.of("r").then("days"));
    private static final ValueName FLOOR_MOD = ValueName.Stdlib.operation("Int", "floorMod");
    private static final Quantity.OfABinding N = element("f");
    private static final Quantity.OfABinding OTHER = element("g");

    /** Two round 7 puts the day at 6 round 7, which the line's point does not leave. */
    @Test
    void anElementHeldToOneClassPutsTheRemainderItWeighsAtOneOfTheInput() {
        OnTheWay turn = turn(N, 5);
        OnTheWay sunday = sunday(N, 7);
        OnTheWay point = inputLeaves(7, 1);
        Reachability.NumbersLeaveNone closed = assertClosed(way(List.of(turn, sunday), point));
        assertEquals(List.of(demand(turn), demand(sunday), demand(point)), closed.statements(),
                "the remainder read off two statements is said as those two");
    }

    @Test
    void whatFollowsStandsBesideTheStatementsAndNotInTheirPlace() {
        OnTheWay turn = turn(N, 5);
        OnTheWay sunday = sunday(N, 7);
        List<OnTheWay> put = RemaindersOfAnElement.withWhatFollows(List.of(turn, sunday));
        assertEquals(3, put.size(), () -> "both statements, and what follows: " + put);
        assertEquals(List.of(turn, sunday), put.subList(0, 2));
        RowDemand.OnARemainder follows = assertInstanceOf(RowDemand.OnARemainder.class,
                demand(put.get(2)));
        assertEquals(Optional.of(WholeNumberRuns.one(BigInteger.valueOf(6), BigInteger.valueOf(6))),
                ofTheInput().leftBy(follows), "floorMod(d - a + 8, 7) at nought is d - a at 6");
        assertEquals(List.of(turn, sunday), follows.from());
    }

    @Test
    void whicheverOrderTheCaseSaysThemInTheyAreReadTogether() {
        assertClosed(way(List.of(sunday(N, 7), turn(N, 5)), inputLeaves(7, 1)));
    }

    /** A class another condition states may be of the binding at another application: it is not
     *  read beside this one. */
    @Test
    void aClassAnotherConditionStatesIsNotReadBesideThisOne() {
        List<OnTheWay> onTheWay = new ArrayList<>();
        onTheWay.add(turn(N, 5));
        onTheWay.add(at(condition(1), sunday(N, 7)));
        onTheWay.add(inputLeaves(7, 1));
        assertOpen(onTheWay);
    }

    /** Two ways share what both state of one element and never more: a way stating the two
     *  statements of two elements takes rows that no statement of one element leaves. */
    @Test
    void whatTwoWaysShareIsReadTogetherOnlyWhereEachReadsItSo() {
        List<OnTheWay> ofOne = List.of(turn(N, 5), sunday(N, 7));
        List<OnTheWay> ofOneAgain =
                List.of(at(condition(1), turn(N, 5)), at(condition(1), sunday(N, 7)));
        List<OnTheWay> ofTwo =
                List.of(at(condition(1), turn(N, 5)), at(condition(2), sunday(N, 7)));
        assertClosed(way(eitherWay(ofOne, ofOneAgain), inputLeaves(7, 1)));
        assertOpen(way(eitherWay(ofOne, ofTwo), inputLeaves(7, 1)));
        assertOpen(way(eitherWay(ofTwo, ofOne), inputLeaves(7, 1)));
        // A statement one way makes of another element takes nothing from the two both make of one.
        OnTheWay odd = forTheRun(remainder(Map.of(N, ExactRatio.ONE), 1, 2), Rel.EQ, 0, true);
        List<OnTheWay> ofOneAndOdd = List.of(odd, turn(N, 5), sunday(N, 7));
        List<OnTheWay> oddOfAnother = List.of(at(condition(2), odd),
                at(condition(1), turn(N, 5)), at(condition(1), sunday(N, 7)));
        assertClosed(way(eitherWay(ofOneAndOdd, oddOfAnother), inputLeaves(7, 1)));
        assertClosed(way(eitherWay(oddOfAnother, ofOneAndOdd), inputLeaves(7, 1)));
    }

    /** Every way states the two of some element of its own, among more statements of more elements
     *  than any pairing of them keeps: what follows is what follows along each, whichever order
     *  the ways are met in. */
    @Test
    void whatEveryWaySaysOfSomeElementFollowsInWhateverOrderTheyAreMet() {
        OnTheWay p = heldAt(0, 2);
        OnTheWay one = heldAt(0, 3);
        OnTheWay other = heldAt(0, 5);
        OnTheWay q = turn(N, 5);
        OnTheWay weighing = sunday(N, 7);
        List<List<OnTheWay>> ways = List.of(
                elements(0, List.of(p, one, other, weighing), List.of(q, one, other, weighing)),
                elements(2, List.of(q, p, one), List.of(q, p, other), List.of(q, p, weighing)),
                elements(5, List.of(q, weighing)));
        for (List<Integer> order : List.of(List.of(0, 1, 2), List.of(0, 2, 1), List.of(1, 0, 2),
                List.of(1, 2, 0), List.of(2, 0, 1), List.of(2, 1, 0))) {
            assertClosed(way(whicheverWay(order.stream().map(ways::get).toList()),
                    inputLeaves(7, 1)));
        }
    }

    /** Along one way the day is at 6 round 7 and along the other at 5, so a row leaves one of
     *  the two and nothing else. */
    @Test
    void aRowLeavesWhatSomeWayLeaves() {
        List<OnTheWay> shared = whicheverWay(List.of(
                elements(0, List.of(turn(N, 5), sunday(N, 7))),
                elements(1, List.of(turn(N, 4), sunday(N, 7)))));
        assertClosed(way(shared, inputLeaves(7, 1)));
        assertOpen(way(shared, inputLeaves(7, 5)));
        assertOpen(way(shared, inputLeaves(7, 6)));
    }

    /** A way no row takes takes nothing from what the other leaves, whatever closes it: no element
     *  in two classes, or a day at 6 round 7 held at 1. */
    @Test
    void aWayNoRowTakesLeavesWhatTheOthersSay() {
        List<OnTheWay> taken = elements(0, List.of(turn(N, 5), sunday(N, 7)));
        for (List<OnTheWay> never : List.of(elements(1, List.of(turn(N, 5), turn(N, 4))),
                List.of(turn(N, 5), sunday(OTHER, 7), turn(OTHER, 5), inputLeaves(7, 1)))) {
            assertClosed(way(eitherWay(taken, never), inputLeaves(7, 1)));
            assertClosed(way(eitherWay(never, taken), inputLeaves(7, 1)));
            assertOpen(way(eitherWay(never, taken), inputLeaves(7, 6)));
        }
    }

    /** What follows is stated by the statements of the element it follows from, and not by the
     *  same one made of another element. */
    @Test
    void whatFollowsIsStatedByNoStatementOfAnotherElement() {
        OnTheWay ofAnother = at(condition(1), turn(N, 5));
        List<OnTheWay> put = RemaindersOfAnElement.withWhatFollows(
                List.of(ofAnother, turn(N, 5), sunday(N, 7)));
        assertEquals(List.of(false, true, true), put.subList(0, 3).stream()
                .map(each -> ((OnTheWay.TakenIn) each).isStatedFor(put.get(3))).toList());
    }

    /** What follows from what two ways share is stated by the statements each way makes of the
     *  element it stands for there, and by no other. */
    @Test
    void whatFollowsFromWhatTwoWaysShareIsStatedByTheStatementsOfEach() {
        List<OnTheWay> shared = eitherWay(List.of(turn(N, 5), sunday(N, 7)),
                List.of(at(condition(1), turn(N, 5)), at(condition(1), sunday(N, 7))));
        OnTheWay follows = RemaindersOfAnElement.withWhatFollows(shared).getLast();
        assertEquals(List.of(true, true, false), List.of(0, 1, 2).stream()
                .map(each -> ((OnTheWay.TakenIn) at(condition(each), turn(N, 5)))
                        .isStatedFor(follows)).toList());
    }

    /** Two that follow from one statement beside two alternatives come in one order, whichever
     *  was composed first. */
    @Test
    void whatFollowsAlongTwoAlternativesComesInOneOrder() {
        OnTheWay one = sunday(N, 7);
        OnTheWay other = forTheRun(remainder(sundayForm(N), 6, 7), Rel.EQ, 1, true);
        OnTheWay turn = turn(N, 5);
        List<ReachabilityGap> gaps = new ArrayList<>();
        for (OnTheWay each : List.of(one, other)) {
            gaps.add(new ReachabilityGap.ProvedImpossible((OnTheWay.TakenIn)
                    RemaindersOfAnElement.withWhatFollows(List.of(each, turn)).get(1)));
        }
        WayToTheBorder way =
                new WayToTheBorder(List.of(either(1, List.of(one), List.of(other)), turn));
        assertEquals(inOrder(gaps, way), inOrder(gaps.reversed(), way));
    }

    private static CompositionAccount inOrder(List<ReachabilityGap> gaps, WayToTheBorder way) {
        return new CompositionAccount(gaps, List.of(), Set.of())
                .inTheOrderOf(way, AnswersDemanded.NOTHING);
    }

    /** Choices of one binding at applications of their own bear on nothing of each other, so the
     *  one no row passes is found without a combination of the others. */
    @Test
    void choicesOfElementsOfTheirOwnAreChosenApart() {
        List<OnTheWay> choices = new ArrayList<>();
        for (int each = 1; each <= 12; each++) {
            choices.add(either(each, List.of(at(condition(each), turn(N, 5))),
                    List.of(at(condition(each), turn(N, 4)))));
        }
        choices.add(either(13, List.of(turn(N, 5), turn(N, 4)), List.of(turn(N, 3), turn(N, 2))));
        assertInstanceOf(OneOfEach.Walked.Closed.class, new WayToTheBorder(choices).along());
    }

    /** Fewer elements leave what the class of them left, so a statement is put at a class until
     *  it says something of the input and never after. */
    @Test
    void aStatementThatSaidWhatItLeavesIsNotAskedAgainOfFewerElements() {
        OnTheWay fewer = forTheRun(remainder(Map.of(N, ExactRatio.ONE), 5, 14), Rel.EQ, 0, true);
        RemaindersOfAnElement so = RemaindersOfAnElement.NONE;
        List<Boolean> says = new ArrayList<>();
        for (OnTheWay each : List.of(sunday(N, 7), turn(N, 5), fewer)) {
            RemaindersOfAnElement.Taken.Held held = assertInstanceOf(
                    RemaindersOfAnElement.Taken.Held.class, so.taking(each));
            so = held.remainders();
            says.add(!held.follows().isEmpty());
        }
        assertEquals(List.of(false, true, false), says);
    }

    /** What is said of one element says nothing of another, and takes nothing from it. */
    @Test
    void eachElementIsReadByItself() {
        assertOpen(way(List.of(turn(OTHER, 5), sunday(N, 7)), inputLeaves(7, 1)));
        assertClosed(way(List.of(turn(N, 5), sunday(N, 7), turn(OTHER, 3)), inputLeaves(7, 1)));
    }

    /** By 14 the remainder comes round over fourteen elements, and the class holds 2 and 9:
     *  {@code floorMod(d - a + n + 6, 14) = 0} leaves {@code floorMod(d - a, 14)} at 6 at the one
     *  and at 13 at the other, so the input leaving 13 is a way some element takes. */
    @Test
    void aRemainderComingRoundOverMoreElementsThanTheClassIsNotPutAtIt() {
        assertOpen(way(List.of(turn(N, 5), sunday(N, 14)), inputLeaves(14, 13)));
    }

    /** {@code floorMod(n + d, 7) = 0} holds the element to a class the input decides, which is
     *  no one class to put it at: put at nought, as though the input were not there, the day would
     *  be at 1 round 7 and the input leaving 2 a way no row takes, where the element at {@code -d}
     *  leaves the day wherever {@code a} puts it. */
    @Test
    void aClassTheInputDecidesIsNotPutAt() {
        Map<Quantity, ExactRatio> beside = new LinkedHashMap<>();
        beside.put(N, ExactRatio.ONE);
        beside.put(new DecisionAtom.OfTheInput(D), ExactRatio.ONE);
        assertOpen(way(List.of(forTheRun(remainder(beside, 0, 7), Rel.EQ, 0, true), sunday(N, 7)),
                inputLeaves(7, 2)));
    }

    /** That the remainder is not nought leaves six classes, which is no one class. */
    @Test
    void aClassDeniedIsNoOneClass() {
        assertOpen(way(List.of(forTheRun(remainder(Map.of(N, ExactRatio.ONE), 5, 7), Rel.EQ, 0,
                false), sunday(N, 7)), inputLeaves(7, 1)));
    }

    /** Weighed beside its remainder too, the element is not put at the class there, and the
     *  statement is not one of the input's numbers alone. */
    @Test
    void aStatementWeighingTheElementBesideItsRemainderIsNotPut() {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        coefs.put(remainder(sundayForm(N), 6, 7), ExactRatio.ONE);
        coefs.put(N, ExactRatio.ONE);
        Proposition stated = new Proposition.Compared(new Relation.Affine(
                new LinearForm<>(ExactRatio.of(-2), coefs), Rel.EQ), true);
        OnTheWay weighed = stating(condition(0), new RowDemand.ForTheRun(stated,
                RowDemand.NoComposer.A_REMAINDER_OF_A_FORM, List.of(), Optional.empty()));
        assertOpen(way(List.of(turn(N, 5), weighed), inputLeaves(7, 1)));
    }

    /** 2 round 7 and 3 round 7 share nothing, so no run passes both whatever the input is. */
    @Test
    void classesWithNoElementInCommonAreAWayNoRowTakes() {
        OnTheWay two = turn(N, 5);
        OnTheWay three = turn(N, 4);
        assertEquals(List.of(demand(two), demand(three)),
                assertClosed(List.of(two, three)).statements());
        assertOpen(List.of(two, turn(OTHER, 4)));
    }

    /** One of two alternatives holds the element to a class, and the statement weighing it stands
     *  beside the choice or in another: what follows is read along each way a row may take. */
    @Test
    void aClassInsideAnAlternativeIsReadAlongTheWaysThatTakeIt() {
        OnTheWay monday = either(1, List.of(turn(N, 5)), List.of(inputLeaves(7, 6)));
        assertClosed(way(List.of(sunday(N, 7), monday), inputLeaves(7, 1)));
        assertClosed(way(List.of(either(2, List.of(sunday(N, 7)), List.of(inputLeaves(7, 2))),
                turn(N, 5)), inputLeaves(7, 1)));
        assertOpen(way(List.of(sunday(N, 7), monday), inputLeaves(7, 6)));
    }

    private static OnTheWay either(int at, List<OnTheWay> one, List<OnTheWay> other) {
        return OnTheWay.OneOf.of(
                new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, at), WHERE,
                List.of(one, other), Optional.empty());
    }

    /** Inside an alternative the statement is put at the class the case holds the element to
     *  beside it: an alternative only Sunday takes is closed and one Monday takes is not. */
    @Test
    void aStatementInsideAnAlternativeIsPutAtTheClassBesideIt() {
        OnTheWay either = OnTheWay.OneOf.of(
                new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, 1), WHERE,
                List.of(List.of(sunday(N, 7)), List.of(forTheRun(remainder(sundayForm(N), 6, 7),
                        Rel.EQ, 1, true))), Optional.empty());
        assertOpen(way(List.of(turn(N, 5), either), inputLeaves(7, 0)));
        OnTheWay neither = OnTheWay.OneOf.of(
                new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, 1), WHERE,
                List.of(List.of(sunday(N, 7)), List.of(forTheRun(remainder(sundayForm(N), 6, 7),
                        Rel.EQ, 2, true))), Optional.empty());
        assertClosed(way(List.of(turn(N, 5), neither), inputLeaves(7, 2)));
    }

    /** What a point of a line on the input's remainder is searched at along the way: the way
     *  leaves it 6 round 7, so a row is composed there and at no other remainder. */
    @Test
    void theRemainderAWayLeavesAPointIsWhatFollowsFromTheCase() {
        Reachability.Reaching way = assertInstanceOf(Reachability.Reaching.class,
                Reachability.of(new WayToTheBorder(List.of(turn(N, 5), sunday(N, 7))),
                        REGION));
        assertEquals(Optional.of(WholeNumberRuns.one(BigInteger.valueOf(6), BigInteger.valueOf(6))),
                ofTheInput().leftAlong(way));
    }

    /** {@code floorMod(d - a, 7)}, unmoved. */
    private static ARemainderMoved ofTheInput() {
        return ARemainderMoved.of(new LinearForm<>(ExactRatio.ZERO,
                Map.of(D, ExactRatio.ONE, A, ExactRatio.of(-1))), BigInteger.valueOf(7))
                .orElseThrow();
    }

    /** {@code statements} put on the way as one case says them, and then {@code point}. */
    private static List<OnTheWay> way(List<OnTheWay> statements, OnTheWay point) {
        List<OnTheWay> out = new ArrayList<>(statements);
        out.add(point);
        return out;
    }

    private static Reachability.NumbersLeaveNone assertClosed(List<OnTheWay> onTheWay) {
        WayToTheBorder way = new WayToTheBorder(onTheWay);
        Reachability read = Reachability.of(way, REGION);
        Reachability.NumbersLeaveNone numbers = assertInstanceOf(
                Reachability.NumbersLeaveNone.class, read,
                () -> "statements that leave no remainder in common are a way no row takes: "
                        + read);
        assertEquals(Optional.of(new NoInputTakesIt.TheConditionsClash(
                new NoInputTakesIt.Clash.RemaindersLeaveNone(numbers))),
                way.takenByNoInput(REGION, () -> true));
        return numbers;
    }

    private static void assertOpen(List<OnTheWay> onTheWay) {
        WayToTheBorder way = new WayToTheBorder(onTheWay);
        assertInstanceOf(Reachability.Reaching.class, Reachability.of(way, REGION));
        assertEquals(Optional.empty(), way.takenByNoInput(REGION, () -> true));
    }

    private static RowDemand demand(OnTheWay entry) {
        return ((OnTheWay.TakenIn) entry).demand();
    }

    /** {@code floorMod(n + moved, 7) = 0}. */
    private static OnTheWay turn(Quantity.OfABinding element, long moved) {
        return forTheRun(remainder(Map.of(element, ExactRatio.ONE), moved, 7), Rel.EQ, 0, true);
    }

    /** {@code floorMod(d - a + n + 6, divisor) = 0}. */
    private static OnTheWay sunday(Quantity.OfABinding element, long divisor) {
        return forTheRun(remainder(sundayForm(element), 6, divisor), Rel.EQ, 0, true);
    }

    private static Map<Quantity, ExactRatio> sundayForm(Quantity.OfABinding element) {
        Map<Quantity, ExactRatio> coefs = new LinkedHashMap<>();
        coefs.put(element, ExactRatio.ONE);
        coefs.put(new DecisionAtom.OfTheInput(D), ExactRatio.ONE);
        coefs.put(new DecisionAtom.OfTheInput(A), ExactRatio.of(-1));
        return coefs;
    }

    private static Quantity.RemainderOfADividend remainder(Map<Quantity, ExactRatio> coefs,
                                                           long moved, long divisor) {
        return new Quantity.RemainderOfADividend(FLOOR_MOD,
                new LinearForm<>(ExactRatio.of(moved), coefs), BigInteger.valueOf(divisor));
    }

    /** That {@code remainder} comes out {@code rel} against {@code against}, or the other way. */
    private static OnTheWay forTheRun(Quantity.RemainderOfADividend remainder, Rel rel,
                                      long against, boolean holds) {
        Proposition stated = new Proposition.Compared(new Relation.Affine(
                new LinearForm<>(ExactRatio.of(-against), Map.of(remainder, ExactRatio.ONE)), rel),
                holds);
        return stating(condition(0), new RowDemand.ForTheRun(stated,
                RowDemand.NoComposer.A_REMAINDER_OF_A_FORM, List.of(), Optional.empty()));
    }

    /** {@code statement} as {@code condition} states it. */
    private static OnTheWay at(ConditionOccurrence condition, OnTheWay statement) {
        return stating(condition, ((OnTheWay.TakenIn) statement).demand());
    }

    private static OnTheWay stating(ConditionOccurrence condition,
                                    RowDemand.OfACondition demand) {
        return new OnTheWay.TakenIn(WHERE, demand,
                NamedElements.of(condition, ElementsNamed.NONE, demand));
    }

    /** The condition met {@code ordinal}th, at an application of its own. */
    private static ConditionOccurrence condition(int ordinal) {
        return new ConditionOccurrence("f", ConditionOccurrence.Reading.DIVIDING, ordinal);
    }

    /** {@code floorMod(n, divisor) = left}. */
    private static OnTheWay heldAt(long left, long divisor) {
        return forTheRun(remainder(Map.of(N, ExactRatio.ONE), 0, divisor), Rel.EQ, left, true);
    }

    /** A way stating each of {@code each} of an element of its own, met from {@code first} on. */
    @SafeVarargs
    private static List<OnTheWay> elements(int first, List<OnTheWay>... each) {
        List<OnTheWay> out = new ArrayList<>();
        for (int at = 0; at < each.length; at++) {
            for (OnTheWay statement : each[at]) {
                out.add(at(condition(first + at), statement));
            }
        }
        return out;
    }

    /** What a row owes whichever of the two it comes by. */
    private static List<OnTheWay> eitherWay(List<OnTheWay> one, List<OnTheWay> other) {
        return whicheverWay(List.of(one, other));
    }

    /** What a row owes whichever of {@code ways} it comes by. */
    private static List<OnTheWay> whicheverWay(List<List<OnTheWay>> ways) {
        ReachingCuts.Collected cuts = new ReachingCuts.Collected();
        ModelOccurrence at = new ModelOccurrence(new SourceConstructOrigin(
                new WrittenOwner.Body("w", "m"), 0, 0, SourceConstruct.IF),
                ExpansionLineage.ORIGINAL);
        Proposition atom = ((RowDemand.ForTheRun) demand(ways.getFirst().getFirst())).statement();
        ways.forEach(way ->
                cuts.asks(at, atom, new ReachingCuts.WhatAnAtomSays(way, List.of())));
        return cuts.made().byAtom().get(new ReachingCuts.AnAtomOfACase(at, atom)).holding();
    }

    /** {@code floorMod(d - a, divisor) = remainder}, as the input is held at a line's point. */
    private static OnTheWay inputLeaves(long divisor, long remainder) {
        Quantity.RemainderOfADividend of = Quantity.RemainderOfADividend.ofTheInput(FLOOR_MOD,
                new LinearForm<>(ExactRatio.ZERO, Map.of(D, ExactRatio.ONE, A, ExactRatio.of(-1))),
                BigInteger.valueOf(divisor));
        return new OnTheWay.TakenIn(WHERE, new RowDemand.OnARemainder(of,
                WholeNumberRuns.one(BigInteger.valueOf(remainder), BigInteger.valueOf(remainder))),
                NamedElements.NONE);
    }

    /** The element of {@code rangeInclusive(0, r.days)} in the body of {@code definition}. */
    private static Quantity.OfABinding element(String definition) {
        return new Quantity.OfABinding(
                new BindingId(new BindingOwner.OfValue("m", definition), 0), List.of(), Type.INT,
                Optional.empty(), Optional.of(new Quantity.AWholeNumberInTurn(
                        LinearForm.constant(ExactRatio.ZERO),
                        new LinearForm<>(ExactRatio.ZERO, Map.of(DAYS, ExactRatio.ONE)))));
    }

    /** The input's region, which every way here is asked over. */
    private static final SearchRegion REGION = region();

    private static SearchRegion region() {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module m

                data R = { a: Int, d: Int, days: Int }
                data Yes

                behavior f : (r: R) -> Yes
                let f (r) = Yes
                """, "Main"));
        var inputs = compilation.db().ask(new Adequacy.Inputs("m")).value().get("f");
        assertNotNull(inputs, "the model under test compiles");
        return inputs.reading(RuleReadings.of(compilation, "m")).quantities().region();
    }
}
