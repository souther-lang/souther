package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.DefaultStdlib;
import souther.compiler.check.BoundOperationFacts;
import souther.compiler.check.DeclaredArgument;
import souther.compiler.check.DefaultBoundOperationFacts;
import souther.compiler.check.ScopedDeclarations;
import souther.compiler.check.Symbols;
import souther.compiler.check.TheSignOfAnOrder;
import souther.compiler.inputs.Case;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.NumericTerm;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.RunSource;
import souther.compiler.inputs.TermPath;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.numeric.Granularity;
import souther.compiler.numeric.LinearForm;
import souther.compiler.numeric.Rel;
import souther.compiler.semantics.AnswerAspect;
import souther.compiler.semantics.ConditionJoin;
import souther.compiler.semantics.LawNumber;
import souther.compiler.semantics.LawProposition;
import souther.compiler.semantics.LawSubject;
import souther.compiler.semantics.OperationLaw;
import souther.compiler.semantics.SideAnswered;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.ValueName;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Each rule concludes what its own semantics says of what its premises conclude, and the parts
 * nothing read are numbered in the order a reading meets them.
 *
 * <p>Asked of derivations built by hand, so each rule is held to its sentence and not to whatever a
 * reading of a model happens to hand it.
 */
class WhatADerivationConcludesIsWhatItsRuleComputesTest {

    private static final TermPath A = TermPath.of("a");
    private static final TermPath B = TermPath.of("b");
    private static final TermPath C = TermPath.of("c");
    private static final TermPath XS = TermPath.of("xs");
    private static final TermPath YS = TermPath.of("ys");
    private static final TermPath S = TermPath.of("s");
    private static final TermPath T = TermPath.of("t");

    private static final TypeSymbol HOT = TypeSymbols.declared(new TypeKey("probe", "Hot"));
    private static final TypeSymbol WARM = TypeSymbols.declared(new TypeKey("probe", "Warm"));
    private static final TypeSymbol COLD = TypeSymbols.declared(new TypeKey("probe", "Cold"));

    private static Derivation truthAt(TermPath at) {
        return new Derivation.ATruthOfASubject(new DecisionSubject.AnInput(at), true);
    }

    private static Proposition truth(TermPath at) {
        return new Proposition.Truth(new DecisionSubject.AnInput(at), true);
    }

    private static Proposition concluded(Derivation derivation) {
        return derivation.concludes(Optional.empty());
    }

    @Test
    void anIfIsItsArmUnderItsConditionAndItsOtherArmUnderTheDenial() {
        assertEquals(Proposition.any(List.of(
                        Proposition.all(List.of(truth(A), truth(B))),
                        Proposition.all(List.of(truth(A).denied(), truth(C))))),
                concluded(new Derivation.IfThenElse(truthAt(A), truthAt(B), truthAt(C))));
    }

    @Test
    void aJoinIsBothOrEitherOfItsHalves() {
        assertEquals(Proposition.all(List.of(truth(A), truth(B))),
                concluded(new Derivation.Joined(ConditionJoin.BOTH, truthAt(A), truthAt(B))));
        assertEquals(Proposition.any(List.of(truth(A), truth(B))),
                concluded(new Derivation.Joined(ConditionJoin.EITHER, truthAt(A), truthAt(B))));
    }

    /**
     * A part worked out first that answers only where {@code a} holds stops what it is part of
     * wherever {@code a} fails: there neither the conclusion nor its denial holds, whatever the
     * rest would decide. Of an if's condition, whether its arms differ or not, of a join's left
     * half, and of what a match selects by, whichever arm follows and whichever is entered.
     */
    @Test
    void wherePartWorkedOutFirstStopsTheWholeComesOutNoWay() {
        Derivation stopping = new Derivation.WhereItAnswers(truthAt(A), truthAt(B));
        List<Derivation> each = List.of(
                new Derivation.IfThenElse(stopping, truthAt(C), truthAt(S)),
                new Derivation.IfThenElse(stopping, truthAt(C), truthAt(C)),
                new Derivation.Joined(ConditionJoin.BOTH, stopping, truthAt(C)),
                new Derivation.Joined(ConditionJoin.EITHER, stopping, truthAt(C)),
                new Derivation.MatchArms(List.of(
                        new Derivation.MatchArms.Arm(stopping, truthAt(C)),
                        new Derivation.MatchArms.Arm(new Derivation.UnderADenial(stopping, true),
                                truthAt(S)))),
                new Derivation.MatchArms(List.of(
                        new Derivation.MatchArms.Arm(stopping, truthAt(C)),
                        new Derivation.MatchArms.Arm(new Derivation.CasesWrittenOut(true),
                                truthAt(S)))),
                new Derivation.AnArmTaken(List.of(stopping),
                        new Derivation.CasesWrittenOut(true)));
        for (Derivation whole : each) {
            Proposition stated = concluded(whole);
            for (Proposition way : List.of(stated, stated.denied())) {
                assertTrue(TruthTable.failsWhateverItsPartsAre(
                        Proposition.all(List.of(way, truth(A).denied()))),
                        () -> whole + " comes out " + way + " where it stopped");
            }
        }
    }

    /**
     * The control: a join's right half is worked out only where the left leaves the join open, so
     * where the left decides it, the join comes out that way whether the right would have stopped.
     */
    @Test
    void aPartWorkedOutOnlyWhereItIsReachedStopsNothingTheRestDecides() {
        Derivation stopping = new Derivation.WhereItAnswers(truthAt(A), truthAt(B));
        Proposition both = concluded(new Derivation.Joined(ConditionJoin.BOTH, truthAt(C),
                stopping));
        assertFalse(TruthTable.failsWhateverItsPartsAre(Proposition.all(List.of(
                both.denied(), truth(A).denied(), truth(C).denied()))), both::toString);
        Proposition either = concluded(new Derivation.Joined(ConditionJoin.EITHER, truthAt(C),
                stopping));
        assertFalse(TruthTable.failsWhateverItsPartsAre(Proposition.all(List.of(
                either, truth(A).denied(), truth(C)))), either::toString);
    }

    @Test
    void aDenialIsWhatIsUnderItTheOtherWayRoundOnlyWhereItDenies() {
        assertEquals(truth(A).denied(), concluded(new Derivation.UnderADenial(truthAt(A), true)));
        assertEquals(truth(A), concluded(new Derivation.UnderADenial(truthAt(A), false)));
    }

    @Test
    void anArmIsTakenWhereItSelectsAndNoArmBeforeItDoes() {
        Derivation first = new Derivation.UnderADenial(truthAt(A), false);
        Derivation selectsB = truthAt(B);
        Proposition stated = concluded(new Derivation.MatchArms(List.of(
                new Derivation.MatchArms.Arm(first, truthAt(C)),
                new Derivation.MatchArms.Arm(selectsB, new Derivation.WrittenOut(true)))));
        assertEquals(Proposition.any(List.of(
                Proposition.all(List.of(truth(A), truth(C))),
                Proposition.all(List.of(truth(A).denied(), truth(B))))), stated);
    }

    /**
     * An arm over cases of a subject that share none with the cases an arm before it selects is
     * taken wherever it selects: a value of its case is already outside theirs, and saying so again
     * for every arm before it makes each arm as long as the match. Where the cases do meet, the arm
     * before it still decides.
     */
    @Test
    void anArmOverCasesNoArmBeforeItSharesIsItsCaseAlone() {
        Proposition stated = concluded(new Derivation.MatchArms(List.of(
                new Derivation.MatchArms.Arm(casesAt(S, HOT), truthAt(A)),
                new Derivation.MatchArms.Arm(casesAt(S, WARM), truthAt(B)),
                new Derivation.MatchArms.Arm(casesAt(S, HOT, COLD), truthAt(C)))));
        assertEquals(Proposition.any(List.of(
                Proposition.all(List.of(inCases(S, HOT), truth(A))),
                Proposition.all(List.of(inCases(S, WARM), truth(B))),
                Proposition.all(List.of(inCases(S, HOT).denied(), inCases(S, HOT, COLD),
                        truth(C))))), stated);
        assertEquals(Proposition.all(List.of(inCases(S, HOT).denied(), inCases(S, HOT, COLD))),
                concluded(new Derivation.AnArmTaken(
                        List.of(casesAt(S, HOT), casesAt(S, WARM)), casesAt(S, HOT, COLD))));
        // The same cases of another subject are no case of this one.
        assertEquals(Proposition.all(List.of(inCases(T, HOT).denied(), inCases(S, WARM))),
                concluded(new Derivation.AnArmTaken(List.of(casesAt(T, HOT)),
                        casesAt(S, WARM))));
    }

    private static CasesLeft casesOf(TypeSymbol... leaves) {
        return CasesLeft.ofEach(Arrays.stream(leaves)
                .map(leaf -> Refinement.of(new Case.SumCase(leaf, true))).toList());
    }

    private static Derivation casesAt(TermPath at, TypeSymbol... leaves) {
        return new Derivation.CasesOfASubject(new DecisionSubject.AnInput(at), casesOf(leaves));
    }

    private static Proposition inCases(TermPath at, TypeSymbol... leaves) {
        return new Proposition.InCases(new DecisionSubject.AnInput(at), casesOf(leaves), true);
    }

    @Test
    void aLawStatesWhatItsArgumentsWereReadAsOnTheSideItNames() {
        LawProposition.SomeElement<?> some =
                (LawProposition.SomeElement<?>) lawOf(LIST_ANY, AnswerAspect.TRUTH);
        Derivation meeting = new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), new Derivation.OnTheSideALawNames(
                (LawProposition.Observed<?>) some.ofTheElement(), truthAt(XS.element())), true,
                Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        Proposition someElement = new Proposition.Some(new DecisionSubject.AnInput(XS), truth(XS.element()), true);
        assertEquals(some.holds() ? someElement : someElement.denied(),
                concluded(new Derivation.ByALaw(callOf(LIST_ANY, some.container(), XS),
                        AnswerAspect.TRUTH, new Derivation.ALawQuantifies(some, meeting))));
    }

    /**
     * A reading that holds the law's own part and has the container read at another argument's
     * position is refused: the quantifier over {@code ys} is no reading of what {@code List.any}
     * states of {@code xs}. What the closure states of an element is the closure's, which may
     * name any position, and is held to none.
     */
    @Test
    void aReadingOfALawPartAtAnotherContainerThanTheCallsIsRefused() {
        LawProposition.SomeElement<?> some =
                (LawProposition.SomeElement<?>) lawOf(LIST_ANY, AnswerAspect.TRUTH);
        LawProposition.Observed<?> observed = (LawProposition.Observed<?>) some.ofTheElement();
        Derivation.TheCall call = callOf(LIST_ANY, some.container(), XS);
        Derivation overOtherElements = new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(YS),
                new Derivation.OnTheSideALawNames(observed, truthAt(YS.element())), true,
                Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                AnswerAspect.TRUTH, new Derivation.ALawQuantifies(some, overOtherElements)));
        // The call's own container, and an argument that stands at no position, are readings.
        new Derivation.ByALaw(call, AnswerAspect.TRUTH, new Derivation.ALawQuantifies(some,
                new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), new Derivation.OnTheSideALawNames(observed,
                        truthAt(XS.element())), true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID)));
        new Derivation.ByALaw(new Derivation.TheCall(LIST_ANY, Map.of()), AnswerAspect.TRUTH,
                new Derivation.ALawQuantifies(some, overOtherElements));
    }

    /**
     * A container chosen by cases is read once in each case, and the call is made where the value
     * is one of them. An arm whose cases leave none in common with the call's position is one no
     * value of the call takes, and is not held to the position; an arm that may take a value of
     * the call, or reads another container, is.
     */
    @Test
    void aMatchIsReadInTheArmsAValueOfTheCallCanTake() {
        LawProposition.SomeElement<?> some =
                (LawProposition.SomeElement<?>) lawOf(LIST_ANY, AnswerAspect.TRUTH);
        LawProposition.Observed<?> observed = (LawProposition.Observed<?>) some.ofTheElement();
        TermPath inHot = S.refine(casesOf(HOT));
        Derivation.TheCall call = callOf(LIST_ANY, some.container(), inHot);
        Function<TermPath, Derivation> readAt = at -> new Derivation.SomeElementMeeting(
                new DecisionSubject.AnInput(at),
                new Derivation.OnTheSideALawNames(observed, truthAt(at.element())), true,
                Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        BiFunction<Derivation, Derivation, Derivation> inTwoCases = (hot, other) ->
                new Derivation.ALawQuantifies(some, new Derivation.MatchArms(List.of(
                        new Derivation.MatchArms.Arm(casesAt(S, HOT), hot),
                        new Derivation.MatchArms.Arm(casesAt(S, WARM), other))));
        TermPath inWarm = S.refine(casesOf(WARM));
        assertDoesNotThrow(() -> new Derivation.ByALaw(call, AnswerAspect.TRUTH,
                inTwoCases.apply(readAt.apply(inHot), readAt.apply(inWarm))));
        // The arm the call is made in is held to it.
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                AnswerAspect.TRUTH, inTwoCases.apply(readAt.apply(YS), readAt.apply(inWarm))));
        // An arm that takes a value of the cases the call is made in is held to it too.
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                AnswerAspect.TRUTH, new Derivation.ALawQuantifies(some,
                        new Derivation.MatchArms(List.of(
                                new Derivation.MatchArms.Arm(casesAt(S, HOT, COLD),
                                        readAt.apply(inWarm)))))));
    }

    /**
     * An arm is left out only where the call's position narrows the very subject the arm selects:
     * one written under a case of its holder, {@code r.q@Hot.flag}, and the one a match selects,
     * {@code r.q.flag}, may be one value through a name the cases share, and neither is shown
     * apart from the other. An arm that may take a value of the call is held to the call's
     * position, whichever way the position says it narrows.
     */
    @Test
    void anArmASharedNameMayTakeIsHeldToTheCallsPosition() {
        LawProposition.SomeElement<?> some =
                (LawProposition.SomeElement<?>) lawOf(LIST_ANY, AnswerAspect.TRUTH);
        LawProposition.Observed<?> observed = (LawProposition.Observed<?>) some.ofTheElement();
        TermPath flag = TermPath.of("r").then("q").then("flag");
        TermPath underACase = TermPath.of("r").then("q").refine(casesOf(HOT)).then("flag")
                .refine(casesOf(WARM));
        TermPath onTheSubject = flag.refine(casesOf(WARM));
        Function<TermPath, Derivation> readAt = at -> new Derivation.SomeElementMeeting(
                new DecisionSubject.AnInput(at),
                new Derivation.OnTheSideALawNames(observed, truthAt(at.element())), true,
                Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        BiFunction<TermPath, TermPath, Derivation> readInTwoArms = (inWarm, inCold) ->
                new Derivation.ALawQuantifies(some, new Derivation.MatchArms(List.of(
                        new Derivation.MatchArms.Arm(casesAt(flag, WARM), readAt.apply(inWarm)),
                        new Derivation.MatchArms.Arm(casesAt(flag, COLD), readAt.apply(inCold)))));
        // Narrowing the subject itself leaves the arm of another case out: it reads what it likes.
        Derivation.TheCall onTheSubjectsPosition = callOf(LIST_ANY, some.container(), onTheSubject);
        assertDoesNotThrow(() -> new Derivation.ByALaw(onTheSubjectsPosition, AnswerAspect.TRUTH,
                readInTwoArms.apply(onTheSubject, YS)));
        // Narrowing it under a case of its holder shows neither arm apart: each is held.
        Derivation.TheCall underACasesPosition = callOf(LIST_ANY, some.container(), underACase);
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(
                underACasesPosition, AnswerAspect.TRUTH, readInTwoArms.apply(underACase, YS)));
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(
                underACasesPosition, AnswerAspect.TRUTH, readInTwoArms.apply(YS, underACase)));
        assertDoesNotThrow(() -> new Derivation.ByALaw(underACasesPosition, AnswerAspect.TRUTH,
                readInTwoArms.apply(underACase, underACase)));
    }

    /**
     * A lookup finding something across the lists of an outer list is a reading of the key the call
     * was handed: how often another key occurs is no reading of what {@code Map.get} states of
     * this one, though the two are counted the same way over the same lists.
     */
    @Test
    void aCountOfAnotherKeyThanTheCallsIsNoReadingOfItsLookup() {
        LawProposition.SomeElement<?> some =
                (LawProposition.SomeElement<?>) lawOf(MAP_GET, AnswerAspect.PRESENCE);
        DeclaredArgument asked = (DeclaredArgument) ((LawSubject.Argument<?>)
                ((LawProposition.Same<?>) some.ofTheElement()).other()).argument();
        Derivation.TheCall call = callOf(MAP_GET, asked, A);
        RunSource.FlattenedOccurrences lists =
                new RunSource.FlattenedOccurrences(XS.element().element());
        Derivation ofTheKeyAsked = new Derivation.SomeElementEqualToAKey(
                NumericTerm.OccurrencesOfAKey.of(lists, A));
        Derivation ofAnotherKey = new Derivation.SomeElementEqualToAKey(
                NumericTerm.OccurrencesOfAKey.of(lists, B));
        assertDoesNotThrow(() -> new Derivation.ByALaw(call, AnswerAspect.PRESENCE,
                new Derivation.ALawQuantifies(some, ofTheKeyAsked)));
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                AnswerAspect.PRESENCE, new Derivation.ALawQuantifies(some, ofAnotherKey)));
    }

    /**
     * A lookup finding something concludes the count of its key at least one, whatever a reading
     * says besides: the derivation holds the count and no statement of its own to conclude.
     */
    @Test
    void aKeyBeingAmongTheElementsConcludesItsCountAtLeastOneAndNothingElse() {
        NumericTerm.OccurrencesOfAKey count = NumericTerm.OccurrencesOfAKey.of(
                new RunSource.FlattenedOccurrences(XS.element().element()), A);
        Relation.OneWay<Quantity> atLeastOne = Relation.OneWay.of(new LinearForm<>(
                ExactRatio.of(-1), Map.of(new DecisionAtom.OfTheInput(count), ExactRatio.ONE)),
                Rel.GE);
        assertEquals(new Proposition.Compared(
                        new Relation.Affine(atLeastOne.form(), atLeastOne.proposition()),
                        atLeastOne.holds()),
                concluded(new Derivation.SomeElementEqualToAKey(count)));
    }

    /**
     * A side observed of an argument is observed of the position the call has it at:
     * {@code Option.map} answers something where its argument does, and that is no reading of
     * the argument standing at another position.
     */
    @Test
    void aSideObservedAtAnotherPositionThanTheCallsIsRefused() {
        LawProposition.Observed<?> law =
                (LawProposition.Observed<?>) lawOf(OPTION_MAP, AnswerAspect.PRESENCE);
        Derivation.TheCall call = callOf(OPTION_MAP,
                ((LawSubject.Argument<?>) law.of()).argument(), XS);
        new Derivation.ByALaw(call, AnswerAspect.PRESENCE, new Derivation.OnTheSideALawNames(
                law, new Derivation.PresentInASubject(new DecisionSubject.AnInput(XS))));
        // Of the argument itself and of what the law observes of it: not another position, not a
        // position inside it, not another thing observed of it.
        for (Derivation notOfIt : List.of(
                new Derivation.PresentInASubject(new DecisionSubject.AnInput(YS)),
                new Derivation.PresentInASubject(new DecisionSubject.AnInput(XS.element())),
                truthAt(XS))) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                    AnswerAspect.PRESENCE, new Derivation.OnTheSideALawNames(law, notOfIt)),
                    () -> "refused: " + notOfIt);
        }
    }

    /**
     * A reading that holds the law's own comparison and has an argument's number read as another
     * argument's is refused: {@code List.get}'s index read as the list's length, or its length as
     * the index, is no reading of what it states of the call.
     */
    @Test
    void aReadingOfALawsNumbersAtOtherArgumentsThanTheCallsIsRefused() {
        Derivation.TheCall call = callOfGet();
        new Derivation.ByALaw(call, AnswerAspect.PRESENCE, readingOfGet(INDEX, LENGTH));
        for (Derivation swapped : List.of(readingOfGet(LENGTH, INDEX),
                readingOfGet(INDEX, INDEX), readingOfGet(LENGTH, LENGTH))) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                    AnswerAspect.PRESENCE, swapped), () -> "refused: " + swapped);
        }
    }

    /**
     * A reading that has an argument's number at the argument's own position and as a number of
     * another kind is refused: {@code List.get}'s length read as how many different values the
     * list's elements come to, which is fewer where two are the same, or as the list's elements
     * counted, or the index read as that count of its own position.
     */
    @Test
    void aReadingOfANumberOfAnotherKindThanTheLawsIsRefused() {
        Derivation.TheCall call = callOfGet();
        Quantity differentInTheList = howManyDifferentIn(B);
        Quantity metInTheList = Quantity.HowMany.meeting(new DecisionSubject.AnInput(B),
                truth(B.element()));
        Quantity differentAtTheIndex = howManyDifferentIn(A);
        for (Derivation ofAnotherKind : List.of(readingOfGet(INDEX, differentInTheList),
                readingOfGet(INDEX, metInTheList), readingOfGet(differentAtTheIndex, LENGTH))) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                    AnswerAspect.PRESENCE, ofAnotherKind), () -> "refused: " + ofAnotherKind);
        }
    }

    /**
     * Two values read as a sameness the law states are the call's: the element at one position and
     * the argument at another, and neither read at the other's.
     */
    @Test
    void aSamenessReadAtOtherPositionsThanTheCallsIsRefused() {
        LawProposition.SomeElement<?> contains =
                (LawProposition.SomeElement<?>) lawOf(SET_CONTAINS, AnswerAspect.TRUTH);
        LawProposition.Same<?> same = (LawProposition.Same<?>) contains.ofTheElement();
        Derivation.TheCall call = callOf(SET_CONTAINS, contains.container(), XS,
                ((LawSubject.Argument<?>) same.other()).argument(), A);
        for (DecisionSubject[] read : List.of(
                new DecisionSubject[] {new DecisionSubject.AnInput(YS.element()),
                        new DecisionSubject.AnInput(A)},
                new DecisionSubject[] {new DecisionSubject.AnInput(XS.element()),
                        new DecisionSubject.AnInput(B)},
                new DecisionSubject[] {new DecisionSubject.AnInput(A),
                        new DecisionSubject.AnInput(XS.element())})) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(call,
                    AnswerAspect.TRUTH, new Derivation.ALawQuantifies(contains,
                            new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), new Derivation.TheSameValue(same,
                                    read[0], read[1]), true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID))));
        }
    }

    /**
     * What a law's comparison concludes is the law's own form over what each number it names was
     * read as: {@code List.get} answers something where the index is at or above nought and below
     * the length, and nothing the reading hands in says otherwise.
     */
    @Test
    void aLawsComparisonIsItsOwnFormOverWhatItsNumbersWereReadAs() {
        Derivation read = readingOfGet(INDEX, LENGTH);
        Proposition atOrAboveNought = compared(LinearForm.atom(INDEX), Rel.GE);
        Proposition belowTheLength = compared(new LinearForm<>(ExactRatio.of(-1),
                Map.of(LENGTH, ExactRatio.ONE, INDEX, ExactRatio.of(-1))), Rel.GE);
        assertEquals(Proposition.all(List.of(atOrAboveNought, belowTheLength)),
                concluded(new Derivation.ByALaw(callOfGet(), AnswerAspect.PRESENCE, read)));
    }

    /**
     * A reading of a law's comparison that is not the law's is refused where it is made, however
     * alike its shape: the law's two comparisons at each other's places, a comparison of another
     * law at the law's place, a relation read off the source at the law's place, the right
     * comparison with its numbers read as another number of the law, and a comparison of a choice
     * one of whose cases is not the law's.
     */
    @Test
    void aReadingOfALawsComparisonThatIsNotTheLawsIsRefused() {
        LawProposition.All<?> law = (LawProposition.All<?>) lawOf(LIST_GET, AnswerAspect.PRESENCE);
        LawProposition.Compared<?> first = (LawProposition.Compared<?>) law.parts().get(0);
        LawProposition.Compared<?> second = (LawProposition.Compared<?>) law.parts().get(1);
        LawProposition.Compared<?> another = (LawProposition.Compared<?>) lawOf(STRING_SLICE,
                AnswerAspect.EMPTINESS);
        Derivation ofTheSecond = comparison(second, INDEX, LENGTH);
        Derivation aSourceRelation = new Derivation.AComparisonRead(
                Derivation.ComparisonReading.BY_A_LAW, new Relation.Affine(
                        LinearForm.atom(LENGTH), Rel.GT), false,
                Derivation.AComparisonRead.Facing.NOTHING_WRITTEN);
        Derivation ofAnother = comparison(another, INDEX, LENGTH);
        Derivation aChoiceOfAnotherCase = new Derivation.AComparisonOfAChoice(
                new Derivation.IfThenElse(truthAt(A), comparison(first, INDEX, LENGTH),
                        aSourceRelation));
        for (Derivation atTheFirst : List.of(ofTheSecond, aSourceRelation, ofAnother,
                aChoiceOfAnotherCase, truthAt(A))) {
            Derivation read = new Derivation.ALawJoins(law, List.of(atTheFirst, ofTheSecond));
            assertThrows(IllegalArgumentException.class,
                    () -> new Derivation.ByALaw(callOfGet(), AnswerAspect.PRESENCE, read),
                    () -> "refused at the first comparison: " + atTheFirst);
        }
        Map<LawNumber<?>, LinearForm<Quantity>> keyedByTheOther = new LinkedHashMap<>();
        second.form().coefs().keySet().forEach(number -> keyedByTheOther.put(number,
                LinearForm.atom(INDEX)));
        assertThrows(IllegalArgumentException.class, () -> Derivation.ALawComparison.of(first,
                keyedByTheOther, Map.of(), List.of()));
        // And a choice each of whose cases is the law's comparison, or stopped, is a reading.
        Derivation aChoiceOfTheLaws = new Derivation.AComparisonOfAChoice(
                new Derivation.IfThenElse(truthAt(A), comparison(first, INDEX, LENGTH),
                        new Derivation.Stopped(new WhyUnread.NotMetByTheReading(), false)));
        new Derivation.ByALaw(callOfGet(), AnswerAspect.PRESENCE,
                new Derivation.ALawJoins(law, List.of(aChoiceOfTheLaws, ofTheSecond)));
    }

    /**
     * A reading of what a law states of some element, or of a side, that is not the law's is
     * refused: the quantifier of another law, an element read as another side, two values read
     * under a sameness the law does not state — and a part the reading stopped at is said wherever
     * it stands.
     */
    @Test
    void aReadingOfALawsElementsOrSidesThatIsNotTheLawsIsRefused() {
        LawProposition.SomeElement<?> any =
                (LawProposition.SomeElement<?>) lawOf(LIST_ANY, AnswerAspect.TRUTH);
        LawProposition.SomeElement<?> contains =
                (LawProposition.SomeElement<?>) lawOf(SET_CONTAINS, AnswerAspect.TRUTH);
        LawProposition.Observed<?> closureTrue = (LawProposition.Observed<?>) any.ofTheElement();
        LawProposition.Observed<?> closureFalse = new LawProposition.Observed<>(
                closureTrue.of(), new SideAnswered(closureTrue.side().aspect(),
                        !closureTrue.side().holds()));
        Derivation readAsTheOtherSide = new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS),
                new Derivation.OnTheSideALawNames(closureFalse, truthAt(XS.element())), true,
                Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        Derivation readAsTheLawsSide = new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS),
                new Derivation.OnTheSideALawNames(closureTrue, truthAt(XS.element())), true,
                Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        for (Derivation notOfIt : List.of(
                new Derivation.ALawQuantifies(theOtherWay(any), readAsTheLawsSide),
                new Derivation.ALawQuantifies(contains, readAsTheOtherSide),
                new Derivation.ALawQuantifies(any, readAsTheOtherSide),
                new Derivation.ALawQuantifies(any, truthAt(XS.element())),
                truthAt(XS.element()))) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(
                    callOf(LIST_ANY, any.container(), XS), AnswerAspect.TRUTH, notOfIt),
                    () -> "refused: " + notOfIt);
        }
        LawProposition.Same<?> same = (LawProposition.Same<?>) contains.ofTheElement();
        LawProposition.Same<?> notSame = theOtherWay(same);
        Derivation.TheCall containsXs = callOf(SET_CONTAINS, contains.container(), XS,
                ((LawSubject.Argument<?>) same.other()).argument(), A);
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(containsXs,
                AnswerAspect.TRUTH, new Derivation.ALawQuantifies(contains,
                        new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), new Derivation.TheSameValue(notSame,
                                new DecisionSubject.AnInput(XS.element()),
                                new DecisionSubject.AnInput(A)), true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID))));
        new Derivation.ByALaw(containsXs, AnswerAspect.TRUTH, new Derivation.ALawQuantifies(
                contains, new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), new Derivation.TheSameValue(same,
                        new DecisionSubject.AnInput(XS.element()), new DecisionSubject.AnInput(A)),
                        true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID)));
        new Derivation.ByALaw(callOf(LIST_ANY, any.container(), XS), AnswerAspect.TRUTH,
                new Derivation.ALawQuantifies(any,
                        new Derivation.Stopped(new WhyUnread.NotMetByTheReading(), false)));
    }

    /** A law is the one the library settles the side by: a side no law settles has none to read. */
    @Test
    void aLawIsTheOneTheLibrarySettlesTheSideBy() {
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(
                new Derivation.TheCall(STRING_MATCHES, Map.of()), AnswerAspect.TRUTH,
                new Derivation.Stopped(new WhyUnread.NotMetByTheReading(), false)));
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ByALaw(
                new Derivation.TheCall(LIST_ANY, Map.of()), AnswerAspect.PRESENCE,
                new Derivation.Stopped(new WhyUnread.NotMetByTheReading(), false)));
    }

    /**
     * The cases a size or a definition is read in are the library's: one arm for each, and an
     * arm of a size taken under a reading of its case.
     */
    @Test
    void theCasesAStepIsReadInAreTheLibrarys() {
        Derivation.MatchArms.Arm arm = new Derivation.MatchArms.Arm(truthAt(A), truthAt(B));
        assertThrows(IllegalArgumentException.class, () -> new Derivation.AnOperationsCases(
                INT_MIN, List.of(arm)));
        new Derivation.AnOperationsCases(INT_MIN, List.of(arm, arm));
        Derivation.TheCall insert = new Derivation.TheCall(SET_INSERT, Map.of());
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ASizeInCases(
                insert, List.of(arm)));
        assertThrows(IllegalArgumentException.class, () -> new Derivation.ASizeInCases(
                insert, List.of(arm, arm)));
        Derivation.MatchArms.Arm stopped = new Derivation.MatchArms.Arm(new Derivation.Stopped(
                new WhyUnread.NotMetByTheReading(), false), truthAt(B));
        new Derivation.ASizeInCases(insert, List.of(stopped, stopped));
    }

    /**
     * A sign an order answered, compared with a number, is the comparison of the arguments it is
     * the order of; and one every answer comes out the same against is that answer, worked out
     * from the bounds of what the operation answers — so neither step is made of the other's
     * comparison.
     */
    @Test
    void aSignOfAnOrderStatesWhatItsArgumentsDoOrWhatItsBoundsSettle() {
        TheSignOfAnOrder.TheSign aboveNought = new TheSignOfAnOrder.TheSign(INT_COMPARE,
                Granularity.DISCRETE, Rel.GT, ExactRatio.ZERO);
        TheSignOfAnOrder.TheSign aboveOne = new TheSignOfAnOrder.TheSign(INT_COMPARE,
                Granularity.DISCRETE, Rel.GT, ExactRatio.ONE);
        TheSignOfAnOrder.TheSign atOrAboveLessOne = new TheSignOfAnOrder.TheSign(INT_COMPARE,
                Granularity.DISCRETE, Rel.GE, ExactRatio.of(-1));
        List<DeclaredArgument> ordered = TheSignOfAnOrder.orderedArguments(INT_COMPARE);
        Derivation.TheCall compare = callOf(INT_COMPARE, ordered.get(0), A, ordered.get(1), B);
        Derivation greaterThanTheLesser = relationOf(NUMBER_AT_A, NUMBER_AT_B, Rel.GT);
        assertEquals(concluded(greaterThanTheLesser), concluded(
                new Derivation.AnOrderOfItsArguments(compare, aboveNought, greaterThanTheLesser)));
        // The greater against the lesser as the sign says, and no other statement of them: not
        // the other way round, not the other relation, not either against nought, not a number
        // of the same position of another kind.
        for (Derivation notTheOrder : List.of(
                relationOf(NUMBER_AT_A, NUMBER_AT_B, Rel.LT),
                relationOf(NUMBER_AT_A, NUMBER_AT_B, Rel.GE),
                relationOf(NUMBER_AT_B, NUMBER_AT_A, Rel.GT),
                new Derivation.AComparisonRead(Derivation.ComparisonReading.BY_A_LAW,
                        new Relation.Affine(LinearForm.atom(NUMBER_AT_A), Rel.GT), true,
                        Derivation.AComparisonRead.Facing.NOTHING_WRITTEN),
                relationOf(NUMBER_AT_A, LENGTH, Rel.GT),
                truthAt(A))) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.AnOrderOfItsArguments(
                    compare, aboveNought, notTheOrder), () -> "refused: " + notTheOrder);
        }
        assertEquals(new Proposition.Always(false),
                concluded(new Derivation.ASignItsBoundsSettle(aboveOne)));
        assertEquals(new Proposition.Always(true),
                concluded(new Derivation.ASignItsBoundsSettle(atOrAboveLessOne)));
        assertThrows(IllegalArgumentException.class,
                () -> new Derivation.ASignItsBoundsSettle(aboveNought));
        assertThrows(IllegalArgumentException.class, () -> new Derivation.AnOrderOfItsArguments(
                compare, aboveOne, greaterThanTheLesser));
    }

    /**
     * An order of an argument and itself is what its difference, nought, says: with the sign
     * {@code compare(x, x) > 0} it is false, and a statement of {@code x} against nought, or the
     * order held true, is no reading of it.
     */
    @Test
    void anOrderOfOnePositionAgainstItselfIsWhatNoughtSaysAgainstNought() {
        TheSignOfAnOrder.TheSign aboveNought = new TheSignOfAnOrder.TheSign(INT_COMPARE,
                Granularity.DISCRETE, Rel.GT, ExactRatio.ZERO);
        List<DeclaredArgument> ordered = TheSignOfAnOrder.orderedArguments(INT_COMPARE);
        Derivation.TheCall compareWithItself = callOf(INT_COMPARE, ordered.get(0), A,
                ordered.get(1), A);
        Derivation.AnOrderOfItsArguments read = new Derivation.AnOrderOfItsArguments(
                compareWithItself, aboveNought, new Derivation.WrittenOut(false));
        assertEquals(new Proposition.Always(false), concluded(read));
        for (Derivation notTheOrder : List.of(truthAt(A), new Derivation.WrittenOut(true),
                new Derivation.AComparisonRead(Derivation.ComparisonReading.BY_A_LAW,
                        new Relation.Affine(LinearForm.atom(NUMBER_AT_A), Rel.GT), true,
                        Derivation.AComparisonRead.Facing.NOTHING_WRITTEN))) {
            assertThrows(IllegalArgumentException.class, () -> new Derivation.AnOrderOfItsArguments(
                    compareWithItself, aboveNought, notTheOrder), () -> "refused: " + notTheOrder);
        }
    }

    /**
     * A count of the elements that meet a statement is a count of those meeting the law's: the
     * reading of what the elements meet is a reading of that statement and of the container the
     * count is over, and where every element settles it alike the count is all of them or none,
     * as the statement came out.
     */
    @Test
    void aCountOfTheElementsMeetingAStatementIsOfTheLawsStatement() {
        Derivation.TheCall call = callOfGet();
        DeclaredArgument list = null;
        DeclaredArgument index = null;
        for (Map.Entry<DeclaredArgument, TermPath> each : call.standingAt().entrySet()) {
            if (each.getValue().equals(B)) {
                list = each.getKey();
            } else {
                index = each.getKey();
            }
        }
        LawProposition<DeclaredArgument> ofTheElement = new LawProposition.Observed<>(
                new LawSubject.ElementOf<>(list), new SideAnswered(AnswerAspect.TRUTH, true));
        LawProposition<DeclaredArgument> other = new LawProposition.Observed<>(
                new LawSubject.ElementOf<>(list), new SideAnswered(AnswerAspect.PRESENCE, true));
        LawProposition.Compared<DeclaredArgument> counting = new LawProposition.Compared<>(
                LinearForm.atom(new LawNumber.HowManyMeet<>(list, ofTheElement)), Rel.GT);
        Quantity count = Quantity.HowMany.meeting(new DecisionSubject.AnInput(B),
                truth(B.element()));
        Derivation meetsIt = new Derivation.OnTheSideALawNames(
                (LawProposition.Observed<?>) ofTheElement, truthAt(B.element()));
        Derivation meetsTheOther = new Derivation.OnTheSideALawNames(
                (LawProposition.Observed<?>) other, new Derivation.PresentInASubject(
                        new DecisionSubject.AnInput(B.element())));
        assertEquals(true, Derivation.ByALaw.readsTheLaw(counting, countedAs(counting, count,
                new Derivation.AComparisonRead.Counted(new Quantity.Elements.OfOne(
                        new DecisionSubject.AnInput(B)), meetsIt,
                        Optional.empty())), call));
        // Counted as the reading says it was, and still not of the law's statement or container.
        Quantity countOfTheOther = Quantity.HowMany.meeting(new DecisionSubject.AnInput(B),
                new Proposition.Present(new DecisionSubject.AnInput(B.element()), true));
        assertEquals(false, Derivation.ByALaw.readsTheLaw(counting, countedAs(counting,
                countOfTheOther, new Derivation.AComparisonRead.Counted(new Quantity.Elements.OfOne(
                        new DecisionSubject.AnInput(B)), meetsTheOther,
                        Optional.empty())), call));
        assertEquals(false, Derivation.ByALaw.readsTheLaw(counting, countedAs(counting, count,
                new Derivation.AComparisonRead.Counted(new Quantity.Elements.OfOne(
                        new DecisionSubject.AnInput(A)), meetsIt,
                        Optional.empty())), call));
        // Every element settling the statement alike: all of the container, or none of it.
        LawProposition<DeclaredArgument> ofTheClosure = new LawProposition.Observed<>(
                new LawSubject.WhatTheClosureAnswers<>(index), new SideAnswered(
                        AnswerAspect.TRUTH, true));
        LawProposition.Compared<DeclaredArgument> countingByTheClosure =
                new LawProposition.Compared<>(LinearForm.atom(
                        new LawNumber.HowManyMeet<>(list, ofTheClosure)), Rel.GT);
        Derivation allMeetIt = new Derivation.OnTheSideALawNames(
                (LawProposition.Observed<?>) ofTheClosure, new Derivation.WrittenOut(true));
        Derivation noneMeetIt = new Derivation.OnTheSideALawNames(
                (LawProposition.Observed<?>) ofTheClosure, new Derivation.WrittenOut(false));
        LinearForm<Quantity> none = LinearForm.constant(ExactRatio.ZERO);
        LinearForm<Quantity> all = LinearForm.atom(LENGTH);
        for (AllOrNone stated : List.of(new AllOrNone(none, noneMeetIt, true),
                new AllOrNone(all, allMeetIt, true), new AllOrNone(all, noneMeetIt, false),
                new AllOrNone(none, allMeetIt, false))) {
            Map<LawNumber<?>, LinearForm<Quantity>> numbers = Map.of(
                    countingByTheClosure.form().coefs().keySet().iterator().next(), stated.count());
            Derivation read = Derivation.ALawComparison.of(countingByTheClosure, numbers, Map.of(),
                    List.of(new Derivation.AComparisonRead.Counted(new Quantity.Elements.OfOne(
                        new DecisionSubject.AnInput(B)), stated.settled(),
                            Optional.empty())));
            assertEquals(stated.reads(), Derivation.ByALaw.readsTheLaw(countingByTheClosure, read,
                    call), () -> "a count read as " + stated);
        }
    }

    /**
     * What a number of each element adds up to is that sum and nothing else: the sum over the
     * law's container of the law's number of the element, once. Nought, how many elements there
     * are, twice the sum, a sum over another container and a sum of one more than each are all
     * of the right kinds of number and none is the law's.
     */
    @Test
    void aSumOfANumberOfEachElementIsReadAsThatSumAlone() {
        Derivation.TheCall call = callOfGet();
        DeclaredArgument list = null;
        for (Map.Entry<DeclaredArgument, TermPath> each : call.standingAt().entrySet()) {
            if (each.getValue().equals(B)) {
                list = each.getKey();
            }
        }
        LawProposition.Compared<DeclaredArgument> summing = new LawProposition.Compared<>(
                LinearForm.atom(new LawNumber.SumOver<>(list,
                        new LawNumber.SizeOf<>(new LawSubject.ElementOf<>(list)))), Rel.GT);
        Quantity eachSize = new DecisionAtom.OfTheInput(NumericTerm.TakenOf.asItStands(
                LIST_LENGTH, B.element(), Type.list(Type.INT), ScopedDeclarations.wrapsOf(SYMBOLS),
                SYMBOLS));
        LinearForm<Quantity> sum = LinearForm.atom(
                new Quantity.SumOver(new DecisionSubject.AnInput(B), eachSize));
        assertEquals(true, readsTheSum(summing, sum, call), "the sum itself");
        for (LinearForm<Quantity> other : List.<LinearForm<Quantity>>of(
                LinearForm.constant(ExactRatio.ZERO), LinearForm.atom(LENGTH),
                new LinearForm<>(ExactRatio.ZERO, Map.of(sum.coefs().keySet().iterator().next(),
                        ExactRatio.of(2))),
                LinearForm.atom(new Quantity.SumOver(new DecisionSubject.AnInput(A), eachSize)),
                new LinearForm<>(ExactRatio.ZERO, Map.of(sum.coefs().keySet().iterator().next(),
                        ExactRatio.ONE, LENGTH, ExactRatio.ONE)))) {
            assertEquals(false, readsTheSum(summing, other, call), () -> "read as " + other);
        }
    }

    /** Whether {@code law}, its one number read as {@code read}, is a reading of the law. */
    private static boolean readsTheSum(LawProposition.Compared<DeclaredArgument> law,
                                       LinearForm<Quantity> read, Derivation.TheCall call) {
        return Derivation.ByALaw.readsTheLaw(law, Derivation.ALawComparison.of(law,
                Map.of(law.form().coefs().keySet().iterator().next(), read), Map.of(), List.of()),
                call);
    }

    /** A count read as {@code count} where every element settled the statement as
     *  {@code settled}, and whether that is a reading of the law's. */
    private record AllOrNone(LinearForm<Quantity> count, Derivation settled, boolean reads) {
    }

    /** {@code law}, its one count read as {@code count} and {@code how}. */
    private static Derivation countedAs(LawProposition.Compared<DeclaredArgument> law,
                                        Quantity count, Derivation.AComparisonRead.Counted how) {
        return Derivation.ALawComparison.of(law, Map.of(law.form().coefs().keySet().iterator()
                .next(), LinearForm.atom(count)), Map.of(count, how),
                List.of());
    }

    /** {@code first - second states 0}, read as a comparison of the numbers it is over. */
    private static Derivation relationOf(Quantity first, Quantity second, Rel states) {
        Relation.OneWay<Quantity> one = Relation.OneWay.of(new LinearForm<>(ExactRatio.ZERO,
                Map.of(first, ExactRatio.ONE, second, ExactRatio.of(-1))), states);
        return new Derivation.AComparisonRead(Derivation.ComparisonReading.BY_A_LAW,
                new Relation.Affine(one.form(), one.proposition()), one.holds(),
                Derivation.AComparisonRead.Facing.NOTHING_WRITTEN);
    }

    private static final ValueName.Stdlib LIST_ANY = new ValueName.Stdlib.Operation("List", "any");
    private static final ValueName.Stdlib LIST_GET = new ValueName.Stdlib.Operation("List", "get");
    private static final ValueName.Stdlib MAP_GET = new ValueName.Stdlib.Operation("Map", "get");
    private static final ValueName.Stdlib OPTION_MAP =
            new ValueName.Stdlib.Operation("Option", "map");
    private static final ValueName.Stdlib SET_CONTAINS =
            new ValueName.Stdlib.Operation("Set", "contains");
    private static final ValueName.Stdlib SET_INSERT =
            new ValueName.Stdlib.Operation("Set", "insert");
    private static final ValueName.Stdlib STRING_MATCHES =
            new ValueName.Stdlib.Operation("String", "matches");
    private static final ValueName.Stdlib STRING_SLICE =
            new ValueName.Stdlib.Operation("String", "slice");
    private static final ValueName.Stdlib INT_MIN = new ValueName.Stdlib.Operation("Int", "min");
    private static final ValueName.Stdlib INT_COMPARE =
            new ValueName.Stdlib.Operation("Int", "compare");

    /** Two quantities standing for what a number of a law was read as. */
    private static final Symbols SYMBOLS = Symbols.none(DefaultStdlib.get());
    private static final ValueName.Stdlib LIST_LENGTH =
            new ValueName.Stdlib.Operation("List", "length");
    private static final Quantity NUMBER_AT_A =
            new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(A));
    private static final Quantity NUMBER_AT_B =
            new DecisionAtom.OfTheInput(new NumericTerm.ValueOf(B));
    private static final Quantity INDEX = NUMBER_AT_A;
    private static final Quantity LENGTH = new DecisionAtom.OfTheInput(NumericTerm.TakenOf.asItStands(
            LIST_LENGTH, B, Type.list(Type.INT), ScopedDeclarations.wrapsOf(SYMBOLS), SYMBOLS));

    /** A call of {@code operation} with the argument {@code argument} of its law at {@code at}. */
    private static Derivation.TheCall callOf(ValueName.Stdlib operation, Object argument,
                                             TermPath at) {
        return new Derivation.TheCall(operation, Map.of((DeclaredArgument) argument, at));
    }

    /** A call of {@code operation} with two arguments of its law each at a position. */
    private static Derivation.TheCall callOf(ValueName.Stdlib operation, Object argument,
                                             TermPath at, Object other, TermPath otherAt) {
        return new Derivation.TheCall(operation, Map.of((DeclaredArgument) argument, at,
                (DeclaredArgument) other, otherAt));
    }

    /** A call of {@code List.get} with the index at {@code a} and the list at {@code b}. */
    private static Derivation.TheCall callOfGet() {
        LawProposition.All<?> law = (LawProposition.All<?>) lawOf(LIST_GET, AnswerAspect.PRESENCE);
        Map<DeclaredArgument, TermPath> standingAt = new HashMap<>();
        for (LawProposition<?> part : law.parts()) {
            for (LawNumber<?> number : ((LawProposition.Compared<?>) part).form().coefs()
                    .keySet()) {
                switch (number) {
                    case LawNumber.AnArgument<?> index ->
                            standingAt.put((DeclaredArgument) index.argument(), A);
                    case LawNumber.SizeOf<?> size -> standingAt.put((DeclaredArgument)
                            ((LawSubject.Argument<?>) size.of()).argument(), B);
                    default -> throw new IllegalStateException("List.get's law names " + number);
                }
            }
        }
        return new Derivation.TheCall(LIST_GET, standingAt);
    }

    /** The statement the law the library settles {@code aspect} of {@code operation} by makes. */
    private static LawProposition<?> lawOf(ValueName.Stdlib operation, AnswerAspect aspect) {
        BoundOperationFacts.Settled settled = DefaultBoundOperationFacts.get().settled(operation,
                OperationLaw.Observed.of(aspect));
        return ((OperationLaw.Observation<?>) ((BoundOperationFacts.Settled.ByALaw) settled)
                .law()).equivalentTo();
    }

    /** {@code List.get}'s law, with the index read as {@code index} and the list's length as
     *  {@code length}. */
    private static Derivation readingOfGet(Quantity index, Quantity length) {
        LawProposition.All<?> law = (LawProposition.All<?>) lawOf(LIST_GET, AnswerAspect.PRESENCE);
        return new Derivation.ALawJoins(law, List.of(
                comparison((LawProposition.Compared<?>) law.parts().get(0), index, length),
                comparison((LawProposition.Compared<?>) law.parts().get(1), index, length)));
    }

    /** {@code part}, with the number of an argument read as {@code index} and a size as
     *  {@code length}. */
    private static Derivation comparison(LawProposition.Compared<?> part, Quantity index,
                                         Quantity length) {
        Map<LawNumber<?>, LinearForm<Quantity>> numbers = new LinkedHashMap<>();
        part.form().coefs().keySet().forEach(number -> numbers.put(number, LinearForm.atom(
                number instanceof LawNumber.SizeOf<?> ? length : index)));
        return Derivation.ALawComparison.of(part, numbers, Map.of(), List.of());
    }

    /** The sameness {@code same} states, said the other way. */
    private static <A> LawProposition.Same<A> theOtherWay(LawProposition.Same<A> same) {
        return new LawProposition.Same<>(same.one(), same.other(), !same.holds());
    }

    /** Some element meeting what {@code some} states of it, said the other way. */
    private static <A> LawProposition.SomeElement<A> theOtherWay(
            LawProposition.SomeElement<A> some) {
        return new LawProposition.SomeElement<>(some.container(), some.ofTheElement(),
                !some.holds());
    }

    /** {@code form states 0}, as a comparison concludes it. */
    private static Proposition compared(LinearForm<Quantity> form, Rel states) {
        Relation.OneWay<Quantity> one = Relation.OneWay.of(form, states);
        return Proposition.compared(new Relation.Affine(one.form(), one.proposition()),
                one.holds());
    }

    /**
     * What no element decides comes out of the quantifier, and whether the container holds anything
     * is a part only where the conclusion has it as one.
     */
    @Test
    void whatNoElementDecidesIsTakenOutOfTheQuantifier() {
        Derivation size = new Derivation.WrittenOut(true);
        Derivation both = new Derivation.Joined(ConditionJoin.BOTH, truthAt(XS.element()),
                truthAt(A));
        assertEquals(Proposition.all(List.of(truth(A),
                        new Proposition.Some(new DecisionSubject.AnInput(XS), truth(XS.element()), true))),
                concluded(new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), both, true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID)));
        assertEquals(truth(A), concluded(new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), truthAt(A), true,
                Optional.of(size), HowTheElementsAreAsked.NOT_SAID)));
        assertEquals(true, Derivation.SomeElementMeeting.asksWhetherItHoldsAnything(new DecisionSubject.AnInput(XS), truth(A)));
        assertEquals(false, Derivation.SomeElementMeeting.asksWhetherItHoldsAnything(new DecisionSubject.AnInput(XS),
                Proposition.all(List.of(truth(A), truth(XS.element())))));
    }

    /**
     * An arm about the entry it picked out, whose statement picks out another entry of the same
     * container, is about two entries: inside one quantifier they would be one subject. It
     * concludes what was not read, for two elements of one container. The same arm about an
     * entry of another container is read inside the quantifier, beside the other.
     */
    @Test
    void anArmAboutTwoEntriesOfOneContainerIsReadOfNeither() {
        DecisionSubject xs = new DecisionSubject.AnInput(XS);
        Derivation filed = new Derivation.SomeElementMeeting(xs, truthAt(XS.element().then("k")),
                true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        Derivation another = new Derivation.SomeElementMeeting(xs,
                truthAt(XS.element().then("j")), true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        Proposition stated = concluded(new Derivation.MatchArms(List.of(
                new Derivation.MatchArms.Arm(filed, another, true),
                new Derivation.MatchArms.Arm(new Derivation.WrittenOut(true), truthAt(A)))));
        Proposition unread = new Proposition.Unread(Optional.empty(), 0,
                new WhyUnread.TwoElementsOfOneContainer(), false, true);
        Proposition some = new Proposition.Some(xs, truth(XS.element().then("k")), true);
        assertEquals(Proposition.any(List.of(unread,
                Proposition.all(List.of(some.denied(), truth(A))))), stated);

        Derivation ofAnother = new Derivation.SomeElementMeeting(
                new DecisionSubject.AnInput(YS), truthAt(YS.element()), true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        Proposition read = concluded(new Derivation.MatchArms(List.of(
                new Derivation.MatchArms.Arm(filed, ofAnother, true),
                new Derivation.MatchArms.Arm(new Derivation.WrittenOut(true), truthAt(A)))));
        assertEquals(Proposition.any(List.of(
                new Proposition.Some(xs, Proposition.all(List.of(truth(XS.element().then("k")),
                        new Proposition.Some(new DecisionSubject.AnInput(YS), truth(YS.element()),
                                true))), true),
                Proposition.all(List.of(some.denied(), truth(A))))), read);
    }

    /**
     * A statement about the entry a lookup picked out, which quantifies the same container, is
     * about two entries: the entry picked out stands at the container's element with no quantifier
     * around it, and the quantifier inside would take it for its own. It concludes what was not
     * read, for two elements of one container. The same statement quantifying another container is
     * read beside what picked the entry out.
     */
    @Test
    void aStatementAboutAnEntryPickedOutThatQuantifiesItsContainerIsReadOfNeither() {
        DecisionSubject xs = new DecisionSubject.AnInput(XS);
        Derivation picked = new Derivation.SomeElementMeeting(xs, truthAt(XS.element().then("k")),
                true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID);
        Proposition stated = concluded(new Derivation.OfTheEntryUnderTheKey(picked,
                new Derivation.SomeElementMeeting(xs, truthAt(XS.element().then("j")), true,
                        Optional.empty(), HowTheElementsAreAsked.NOT_SAID)));
        assertEquals(new Proposition.Unread(Optional.empty(), 0,
                new WhyUnread.TwoElementsOfOneContainer(), false, true), stated);

        DecisionSubject ys = new DecisionSubject.AnInput(YS);
        Proposition read = concluded(new Derivation.OfTheEntryUnderTheKey(picked,
                new Derivation.SomeElementMeeting(ys, truthAt(YS.element()), true,
                        Optional.empty(), HowTheElementsAreAsked.NOT_SAID)));
        assertEquals(Proposition.all(List.of(new Proposition.Some(ys, truth(YS.element()), true),
                truth(XS.element().then("k")))), read);
    }

    /** A quantifier over a container cannot be made to say another over it of its element. */
    @Test
    void aQuantifierOverAContainerHoldsNoOtherOverIt() {
        DecisionSubject xs = new DecisionSubject.AnInput(XS);
        Proposition inner = new Proposition.Some(xs, truth(XS.element()), true);
        assertThrows(IllegalArgumentException.class, () -> new Proposition.Some(xs,
                Proposition.all(List.of(truth(A), inner)), true));
    }

    /**
     * What a search asks of each node it reaches names the places under the node it was written
     * of, and those are the places under the node reached. A quantifier there over the nodes below
     * is over the nodes below another node, so a quantifier over the nodes below holds that
     * search, and the search unfolds one step down; a quantifier there over a container outside
     * the node is over that container, and is refused as any other.
     */
    @Test
    void aSearchNamesThePlacesUnderTheNodeItReachesAndNoOther() {
        TermPath node = TermPath.of("n");
        DecisionSubject below = new DecisionSubject.AnInput(node.then("below"));
        Proposition belowAsked = new Proposition.Some(below,
                truth(node.then("below").element().then("v")), true);
        Proposition.SomeReachable reached = new Proposition.SomeReachable(
                node.then("below").element(), node, List.of("below"), belowAsked,
                Optional.empty(), true);
        assertDoesNotThrow(() -> new Proposition.Some(below, reached, true));
        assertDoesNotThrow(() -> Derivation.ATreeSearched.unfoldsOnce(reached, belowAsked, node,
                List.of("below"), ConditionJoin.EITHER));

        DecisionSubject xs = new DecisionSubject.AnInput(XS);
        Proposition.SomeReachable outside = new Proposition.SomeReachable(
                node.then("below").element(), node, List.of("below"),
                new Proposition.Some(xs, truth(XS.element()), true), Optional.empty(), true);
        assertThrows(IllegalArgumentException.class, () -> new Proposition.Some(xs, outside, true));
    }

    /**
     * A search that starts at the node it was written of reaches that node, where the places it
     * names under the node are the ones spelled: a quantifier over the nodes below in what it asks
     * is, at that node, over the nodes below the start. And what it says of the start having none
     * below is said of the start as it stands. Each inside a quantifier over the nodes below the
     * start is two quantifiers over one container, and is refused; inside one over another
     * container it is not.
     */
    @Test
    void aSearchFromTheNodeItWasWrittenOfNamesThePlacesUnderThatNode() {
        TermPath node = TermPath.of("n");
        DecisionSubject below = new DecisionSubject.AnInput(node.then("below"));
        DecisionSubject xs = new DecisionSubject.AnInput(XS);
        Proposition.SomeReachable fromTheNode = new Proposition.SomeReachable(node, node,
                List.of("below"), new Proposition.Some(below,
                        truth(node.then("below").element().then("v")), true),
                Optional.empty(), true);
        assertThrows(IllegalArgumentException.class,
                () -> new Proposition.Some(below, fromTheNode, true));

        Proposition.SomeReachable noneBelow = new Proposition.SomeReachable(node, node,
                List.of("below"), truth(node.then("v")),
                Optional.of(new Proposition.Some(below, new Proposition.Always(true), false)),
                true);
        assertThrows(IllegalArgumentException.class,
                () -> new Proposition.Some(below, noneBelow, true));
        assertDoesNotThrow(() -> new Proposition.Some(xs, noneBelow, true));
        assertDoesNotThrow(() -> new Proposition.Some(xs, fromTheNode, true));
    }

    /** A conclusion that has the container's holding anything as a part cannot be made without it. */
    @Test
    void aPartTheConclusionHasMustHaveBeenRead() {
        assertThrows(IllegalStateException.class, () -> concluded(
                new Derivation.SomeElementMeeting(new DecisionSubject.AnInput(XS), truthAt(A), true, Optional.empty(), HowTheElementsAreAsked.NOT_SAID)));
    }

    /**
     * Parts nothing read are numbered in the order a reading meets them: an {@code if}'s condition,
     * then its arm, then its other arm.
     */
    @Test
    void thePartsNothingReadAreNumberedInTheOrderTheyAreMet() {
        WhyUnread why = new WhyUnread.AtNoPosition(WhyUnread.AtNoPosition.Place.SUBJECT);
        Derivation stated = new Derivation.IfThenElse(new Derivation.Stopped(why, false),
                new Derivation.Stopped(why, false), new Derivation.Stopped(why, false));
        Proposition first = new Proposition.Unread(Optional.empty(), 0, why, false, true);
        Proposition second = new Proposition.Unread(Optional.empty(), 1, why, false, true);
        Proposition third = new Proposition.Unread(Optional.empty(), 2, why, false, true);
        assertEquals(Proposition.any(List.of(Proposition.all(List.of(first, second)),
                Proposition.all(List.of(first.denied(), third)))), concluded(stated));
    }

    /** A part met twice is two parts: each concluding of a step that stopped is a part of its own. */
    @Test
    void oneConclusionNumbersEachStopItMeets() {
        WhyUnread why = new WhyUnread.NoMeasureOfItsSize();
        Conclusion conclusion = new Conclusion(Optional.empty());
        Derivation.Stopped stopped = new Derivation.Stopped(why, true);
        Proposition stated = conclusion.of(new Derivation.Joined(ConditionJoin.EITHER, stopped,
                new Derivation.Stopped(why, true)));
        assertEquals(Proposition.any(List.of(
                new Proposition.Unread(Optional.empty(), 0, why, true, true),
                new Proposition.Unread(Optional.empty(), 1, why, true, true))), stated);
        assertEquals(new Proposition.Unread(Optional.empty(), 0, why, true, true),
                conclusion.of(stopped));
    }

    /** How many different elements the container at {@code container} holds. */
    private static Quantity howManyDifferentIn(TermPath container) {
        return new Quantity.HowMany(
                new Quantity.Elements.OfOne(new DecisionSubject.AnInput(container)),
                new Proposition.Always(true), Optional.of(new Quantity.TheValue.AtAPlace(
                        new DecisionSubject.AnInput(container.element()))));
    }
}
