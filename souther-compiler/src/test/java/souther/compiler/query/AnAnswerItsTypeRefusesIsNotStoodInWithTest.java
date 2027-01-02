package souther.compiler.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import souther.compiler.ACompiledModel;
import souther.compiler.meaning.Proposition;
import souther.compiler.partition.AnswerDemand;
import souther.compiler.partition.AnswersDemanded;
import souther.compiler.partition.AnswersStoodIn;
import souther.compiler.partition.DecisionReading;
import souther.compiler.partition.Generator;
import souther.compiler.partition.LookingForARow;
import souther.compiler.partition.MeasuredInput;
import souther.compiler.partition.Reachability;
import souther.compiler.partition.StoodInAnswer;
import souther.compiler.partition.WhatARowAsks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * What a row stands a dependency in with is a value the dependency could have answered: one its
 * type refuses is passed over, and the search goes on to another.
 *
 * <p>The first value written for two numbers is the same number twice, so a rule that refuses equal
 * numbers refuses it, and there is a row only where the search went on.
 */
class AnAnswerItsTypeRefusesIsNotStoodInWithTest {

    /**
     * The search for a rule's row and the fill each go on past the value refused: the decision is
     * the first's, and the two values of the input are the second's. The answer is a union, so that
     * the case with a rule is held to it as a value of the union.
     */
    @Test
    void aValueTheTypeRefusesIsPassedOverForOneItAdmits() {
        Db db = checked("""
                module m

                data Range = { low: Int, high: Int }
                    invariant high > low
                data Missing

                behavior load : () -> Range | Missing

                behavior find : (asked: Bool) -> Bool
                    depends on load
                let find (asked, load) =
                    match load() with
                        | Range -> asked
                        | Missing -> false
                """);
        Set<String> admitted = Set.of("Range { low = 0, high = 1 }", "Missing");

        assertEquals(admitted, db.ask(new Adequacy.DecisionSearch("m", "find")).value().values()
                .stream().map(each -> each.answer().settlement().requirement())
                .map(each -> ((RuleRequirement.Required) each).stoodBy().answers())
                .map(AnAnswerItsTypeRefusesIsNotStoodInWithTest::written)
                .collect(Collectors.toSet()));
        assertEquals(admitted, Adequacy.offeredFor(db, OfferingRequest.overTheModule("m"))
                .rowsByBehavior().get("find").stream()
                .map(each -> written(each.answers())).collect(Collectors.toSet()));
    }

    /**
     * Where every value the search writes is refused, nothing stands in for the dependency, and that
     * is what is said.
     *
     * <p>Not that a table is wanted: the way asks nothing of the dependency, so no two calls have
     * to be answered apart, and a table would want the very value that was not found.
     *
     * <p>Refused by a check that refuses everything and not by a rule of some type: which values a
     * search comes to under a rule is the search's to better.
     *
     * <p>And looked for once, however many points of the input a row is looked for at: the looking
     * went to its end, and what it comes to is the same at each.
     */
    @Test
    void anAnswerNoValueWasFoundForIsNotSaidToWantATable() {
        Db db = checked("""
                module m

                behavior load : () -> Int

                behavior find : () -> Int
                    depends on load
                let find (load) = load()
                """);
        List<String> refused = new ArrayList<>();
        AnswersForARule answers = Adequacy.answering(db, "m", "find",
                Adequacy.subjectOf(db, "m", "find"),
                answered -> Generator.CandidateCheck.refusing((_, candidate) -> {
                    refused.add(answered + " " + candidate.text());
                    return Optional.of("refused");
                }));

        assertEquals(NOTHING_FOUND, came(answers));
        List<String> atTheFirst = List.copyOf(refused);
        assertFalse(atTheFirst.isEmpty(), "a value was written and refused");

        assertEquals(NOTHING_FOUND, came(answers));
        assertEquals(atTheFirst, refused, "looked for once");
    }

    /**
     * A search that ran out as it built its values says how far it got, so it is made again where
     * the next row is looked for.
     */
    @Test
    void anAnswerWhoseBuildingRanOutIsLookedForAgain() {
        Db db = checked("""
                module m

                behavior load : () -> Int

                behavior find : () -> Int
                    depends on load
                let find (load) = load()
                """);
        AtomicBoolean ranOut = new AtomicBoolean(true);
        AnswersForARule answers = Adequacy.answering(db, "m", "find",
                Adequacy.subjectOf(db, "m", "find"),
                _ -> (_, _) -> ranOut.get() ? new Generator.CandidateCheck.Built.RanOut()
                        : new Generator.CandidateCheck.Built.NothingBuiltIt());

        assertEquals(List.of(new AnswersStoodIn.NothingComposed(Generator.UnresolvedCombination
                .Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED)), came(answers));
        ranOut.set(false);
        assertInstanceOf(AnswersStoodIn.Stood.class, came(answers).getFirst());
    }

    /**
     * A table is what two calls want where no one value answers both, which is not found out where
     * building the value for both ran out.
     */
    @Test
    void anAnswerForTwoCallsWhoseBuildingRanOutIsNotSaidToWantATable() {
        Db db = checked("""
                module m

                behavior load : (at: Int) -> Int

                behavior find : (at: Int) -> Bool
                    depends on load
                let find (at, load) =
                    if load(1) > 5 then (if load(2) < 100 then true else at > 0) else false
                """);
        AnswersDemanded both = db.ask(new Adequacy.DecisionReadings("m")).value().get("find")
                .found().stream()
                .map(DecisionReading.Ruled::demands)
                .filter(each -> each.stated().size() == 2).findFirst().orElseThrow();
        AtomicBoolean ranOut = new AtomicBoolean();
        AnswersForARule answers = Adequacy.answering(db, "m", "find",
                Adequacy.subjectOf(db, "m", "find"),
                _ -> (_, _) -> ranOut.compareAndSet(false, true)
                        ? new Generator.CandidateCheck.Built.RanOut()
                        : new Generator.CandidateCheck.Built.NothingBuiltIt());

        List<AnswersStoodIn> came = new ArrayList<>();
        answers.of(both, new LookingForARow()).forEach(each -> came.add(each.outcome()));
        assertEquals(List.of(new AnswersStoodIn.NothingComposed(Generator.UnresolvedCombination
                .Reason.THE_SEARCH_LEFT_SOMETHING_UNTRIED)), came);
    }

    /**
     * What relates two calls is asked of the one value a row writes for both: two fields of it may
     * differ, and it is not past itself, which two answers of a table may be. A table answers by
     * what it was asked, so two calls that ask the same are answered alike by one too.
     */
    @Test
    void whatRelatesTwoCallsIsMetByOneValueOrWantsATable() {
        assertInstanceOf(AnswersStoodIn.Stood.class, cameOfTheWayHolding("load(1).a < load(2).b"));
        assertEquals(new AnswersStoodIn.NothingComposed(Generator.UnresolvedCombination
                .Reason.A_TABLE_IS_WHAT_THIS_NEEDS), cameOfTheWayHolding("load(1).a < load(2).a"));
        assertEquals(new AnswersStoodIn.NothingComposed(Generator.UnresolvedCombination
                .Reason.NOTHING_STANDS_IN_FOR_A_DEPENDENCY),
                cameOfTheWayHolding("load(1).a < load(1).a"));
    }

    /** One of several conditions that hold together is met as it is where it stands alone. */
    @Test
    void aConditionHoldingBesideAnotherIsMetAsItIsAlone() {
        for (String condition : List.of("load(1).a < load(2).b", "load(1).a < load(2).a")) {
            assertEquals(cameOfTheWayHolding(condition).getClass(), cameOfTheWayHolding(
                    "List.all(each -> each, [%s, load(1).b > 3])".formatted(condition)).getClass(),
                    condition);
        }
    }

    /**
     * What a table is asked is what the row hands the call, so two calls are told apart by it only
     * where the way leaves the row two values for them, however they are written.
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Int    ; at == 1     ; 1        ; false",
            "Int    ; at == other ; other    ; false",
            "Int    ; at == 1     ; at + 0   ; false",
            "Int    ; at == 1     ; other    ; true",
            "Int    ; at > 1      ; 1        ; true",
            "String ; at == \"A\" ; \"A\"    ; false",
            "String ; at == other ; other    ; false",
            "String ; at == other ; \"A\"    ; true",
            "Bool   ; at          ; true     ; false"})
    void twoCallsARowAsksAlikeAreNotToldApart(String type, String way, String second,
                                              boolean apart) {
        assertEquals(new AnswersStoodIn.NothingComposed(apart
                        ? Generator.UnresolvedCombination.Reason.A_TABLE_IS_WHAT_THIS_NEEDS
                        : Generator.UnresolvedCombination.Reason.NOTHING_STANDS_IN_FOR_A_DEPENDENCY),
                cameOfTheWayHolding(type, way, "load(at).a < load(%s).a".formatted(second)));
    }

    /**
     * What a row hands a call is a value with a type as well as parts, so two values of one shape
     * are two questions where they are of two types.
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Made    ; A { id = 1 } ; B { id = 1 } ; true",
            "Made    ; A { id = 1 } ; A { id = 1 } ; false",
            "Colour  ; Red          ; Blue         ; true",
            "Colour  ; Red          ; Red          ; false",
            "Wrapped ; U(1)         ; O(1)         ; true",
            "Wrapped ; U(1)         ; U(1)         ; false"})
    void twoValuesOfOneShapeAreTwoQuestionsWhereTheyAreOfTwoTypes(String type, String first,
                                                                  String second, boolean apart) {
        assertEquals(new AnswersStoodIn.NothingComposed(apart
                        ? Generator.UnresolvedCombination.Reason.A_TABLE_IS_WHAT_THIS_NEEDS
                        : Generator.UnresolvedCombination.Reason.NOTHING_STANDS_IN_FOR_A_DEPENDENCY),
                cameOfTheWayHolding(type, "true",
                        "load(%s).a < load(%s).a".formatted(first, second)));
    }

    /**
     * That no one value meets the way is not that a table does: a table answers each question with
     * one value too, and where no values for them meet the way together there is no table to ask for.
     */
    @Test
    void aTableIsAskedForOnlyWhereOneWouldMeetTheWay() {
        assertEquals(new AnswersStoodIn.NothingComposed(
                        Generator.UnresolvedCombination.Reason.NOTHING_STANDS_IN_FOR_A_DEPENDENCY),
                cameOfTheWayHolding("load(0).a < load(1).a && load(1).a < load(0).a"));
        assertEquals(new AnswersStoodIn.NothingComposed(
                        Generator.UnresolvedCombination.Reason.A_TABLE_IS_WHAT_THIS_NEEDS),
                cameOfTheWayHolding("load(0).a < load(1).a && load(1).a < load(2).a"));
    }

    private static AnswersStoodIn cameOfTheWayHolding(String condition) {
        return cameOfTheWayHolding("Int", "true", condition);
    }

    private static AnswersStoodIn cameOfTheWayHolding(String type, String way, String condition) {
        Db db = checked("""
                module m

                data Both = { a: Int, b: Int }
                data A = { id: Int }
                data B = { id: Int }
                data Made = A | B
                data Red
                data Blue
                data Colour = Red | Blue
                data U = Int
                data O = Int
                data Wrapped = U | O

                behavior load : (at: %1$s) -> Both

                behavior find : (at: %1$s, other: %1$s) -> Bool
                    depends on load
                let find (at, other, load) =
                    if %2$s then (if %3$s then true else false) else false
                """.formatted(type, way, condition));
        DecisionReading.Ruled ruled = db.ask(new Adequacy.DecisionReadings("m")).value()
                .get("find").found().stream()
                .filter(each -> !each.demands().stated().isEmpty()
                        && each.demands().stated().stream().allMatch(demand -> demand
                        instanceof AnswerDemand.AStatement(var _, var _,
                                Proposition.Compared compared)
                        && !compared.relation().proposition().whenHolding(compared.holds())
                                .holds(0))).findFirst().orElseThrow();
        List<AnswersStoodIn> came = new ArrayList<>();
        MeasuredInput subject = Adequacy.subjectOf(db, "m", "find");
        Reachability.Reaching past = assertInstanceOf(Reachability.Reaching.class,
                Reachability.of(ruled.states(), subject.quantities().region()));
        Adequacy.answering(db, "m", "find", subject, _ -> Generator.CandidateCheck.ANY)
                .of(ruled.demands(), Map.of(), WhatARowAsks.along(past), new LookingForARow())
                .forEach(each -> came.add(each.outcome()));
        return came.getFirst();
    }

    /** A value found for one case says nothing of the case whose building ran out. */
    @Test
    void anAnswerOneCaseOfWhichRanOutIsLookedForAgain() {
        Db db = checked("""
                module m

                data Found = { at: Int }
                data Missing

                behavior load : () -> Found | Missing

                behavior find : () -> Bool
                    depends on load
                let find (load) =
                    match load() with
                        | Found -> true
                        | Missing -> false
                """);
        AtomicBoolean ranOut = new AtomicBoolean(true);
        AnswersForARule answers = Adequacy.answering(db, "m", "find",
                Adequacy.subjectOf(db, "m", "find"),
                _ -> (_, candidate) -> ranOut.get() && !candidate.text().equals("Missing")
                        ? new Generator.CandidateCheck.Built.RanOut()
                        : new Generator.CandidateCheck.Built.NothingBuiltIt());

        List<AnswersStoodIn> ofOneCase = came(answers);
        assertNotEquals(NOTHING_FOUND, ofOneCase);
        assertEquals(1, ofOneCase.size());
        ranOut.set(false);
        assertEquals(2, came(answers).size());
    }

    private static final List<AnswersStoodIn> NOTHING_FOUND = List.of(
            new AnswersStoodIn.NothingComposed(Generator.UnresolvedCombination.Reason
                    .NOTHING_STANDS_IN_FOR_A_DEPENDENCY));

    /** What a row at one point is stood in with, where nothing is asked of the dependencies. */
    private static List<AnswersStoodIn> came(AnswersForARule answers) {
        List<AnswersStoodIn> came = new ArrayList<>();
        answers.of(AnswersDemanded.NOTHING, new LookingForARow())
                .forEach(each -> came.add(each.outcome()));
        return came;
    }

    private static String written(List<StoodInAnswer> answers) {
        return ((StoodInAnswer.OnTheRow) answers.getFirst()).value().text();
    }

    private static Db checked(String source) {
        Compilation compilation = Compilation.ofSource(source, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        return ACompiledModel.checks(compilation).db();
    }
}
