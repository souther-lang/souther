package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.RuleCitation;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.query.PartitionEvidence;
import souther.compiler.query.Sites;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A rule an author wrote about the strings of a value an operation made is named at every position
 * that value came from.
 *
 * <p>Not measured there. What {@code String.uppercase} answers is made from what stands at a
 * position and is not those strings, so a line drawn there would be at values the rule is not about.
 * What it must not be is silent: the author wrote a rule, and a reading that placed it nowhere
 * reported a model that states nothing at the position — which is the answer a body with no rule in
 * it gives.
 *
 * <p><b>At every position and not the first.</b> A value joined out of two positions is made out of
 * both, and an author who wrote a rule about the joined string is owed the sentence at each of them.
 * Filed at one, the other comes back as a position the model says nothing about.
 *
 * <p>What the value is made of is {@link souther.compiler.check.ValueOrigin}'s answer, which is the
 * same answer the reading of a comparison beside this one is filed from. Asked of where a subject's
 * value came from instead, a rule about anything an operation stands over is a rule about nothing:
 * that question is answered for a leaf, and an application is not one.
 */
class ARuleAboutTheStringsOfAMadeValueIsNamedWhereItCameFromTest {

    private static final String MODULE = "example.codes";

    private static final String ONE_POSITION = """
            module example.codes

            data Answer = Yes | No

            behavior f : (code: String) -> Answer
            let f (code) =
                if String.startsWith("JP", String.uppercase(code)) then Yes else No
            """;

    private static final String TWO_POSITIONS = """
            module example.codes

            data Answer = Yes | No

            behavior f : (a: String, b: String) -> Answer
            let f (a, b) =
                if String.startsWith("JP", String.append(a, b)) then Yes else No
            """;

    private static final String NO_POSITION = """
            module example.codes

            data Answer = Yes | No

            behavior f : (code: String) -> Answer
            let f (code) =
                if String.startsWith("JP", "written") then Yes else No
            """;

    private static final String A_VALUE_CHOSEN_BETWEEN = """
            module example.codes

            data Answer = Yes | No

            behavior f : (flag: Bool, a: String, b: String) -> Answer
            let f (flag, a, b) =
                if String.startsWith("JP", if flag then a else b) then Yes else No
            """;

    private static final String A_CHOICE_DECIDED_BY_A_STRING = """
            module example.codes

            data Answer = Yes | No

            behavior f : (sel: String, a: String, b: String) -> Answer
            let f (sel, a, b) =
                if String.startsWith("JP",
                        if String.startsWith("X", sel) then a else b) then Yes else No
            """;

    private static final String A_VALUE_CHOSEN_BY_A_MATCH = """
            module example.codes

            data Answer = Yes | No
            data Pick = First | Second

            behavior f : (pick: Pick, a: String, b: String) -> Answer
            let f (pick, a, b) =
                if String.startsWith("JP", match pick with
                        | First -> a
                        | Second -> b) then Yes else No
            """;

    private static final String AN_ARM_BINDS_WHAT_IT_MATCHED = """
            module example.codes

            data Answer = Yes | No
            data Plain = { code: String }
            data Special = { code: String }
            data Item = Plain | Special

            behavior f : (item: Item) -> Answer
            let f (item) =
                if String.startsWith("JP", match item with
                        | Plain as p -> p.code
                        | Special as s -> s.code) then Yes else No
            """;

    private static final String AN_ARM_BUILDS_A_VALUE_OUT_OF_AN_UNREACHABLE = """
            module example.codes

            data Answer = Yes | No
            data Count = Int
            data Boxed = { n: Count }

            behavior f : (flag: Bool, a: String) -> Answer
                constructs Count, Boxed
            let f (flag, a) =
                if (if flag then String.length(String.uppercase(a))
                    else Boxed { n = Count(unreachable "no number to give") }.n.value) > 10
                    then Yes else No
            """;

    private static final String A_CONSTRUCTION_AND_NOTHING_ELSE = """
            module example.codes

            data Answer = Yes | No
            data Code = String

            behavior f : (a: String, b: String) -> Answer
                constructs Code
            let f (a, b) = {
                let code = Code(a)
                if String.startsWith("JP", code.value) then Yes else No
            }
            """;

    private static final String ONE_FIELD_OF_TWO = """
            module example.codes

            data Answer = Yes | No
            data Pair = { left: String, right: String }

            behavior f : (a: String, b: String) -> Answer
                constructs Pair
            let f (a, b) = {
                let pair = Pair { left = a, right = b }
                if String.startsWith("JP", pair.left) then Yes else No
            }
            """;

    private static final String A_CONSTRUCTION_GIVEN_WHAT_AN_OPERATION_MADE = """
            module example.codes

            data Answer = Yes | No
            data Code = String

            behavior f : (a: String, b: String) -> Answer
                constructs Code
            let f (a, b) = {
                let code = Code(String.uppercase(a))
                if String.startsWith("JP", String.append(code.value, b)) then Yes else No
            }
            """;

    private static final String A_PATH_THROUGH_THE_INPUT = """
            module example.codes

            data Answer = Yes | No
            data Code = String
            data Request = { code: Code, tag: String }

            behavior f : (request: Request) -> Answer
            let f (request) =
                if String.startsWith("JP", request.code.value) then Yes else No
            """;

    private static final String TWO_CONSTRUCTIONS_COMPARED = """
            module example.codes

            data Answer = Yes | No
            data Pair = { left: String, right: String }

            behavior f : (a: String, b: String) -> Answer
                constructs Pair
            let f (a, b) =
                if Pair { left = a, right = b } == Pair { left = "x", right = "y" }
                    then Yes else No
            """;

    private static final String AN_ELEMENT_IT_CAME_FROM = """
            module example.codes

            data Person = { code: String }
            data Count = Int

            behavior f : (people: List<Person>) -> Count
                constructs Count
            let f (people) =
                Count(List.length(
                    List.filter(s -> String.startsWith("JP", s),
                        List.filterMap(q -> List.get(0, [q.code]), people))))
            """;

    private static PartitionEvidence measured(String model) {
        Compilation compilation = ACompiledModel.measured(model, Adequacy.Asked.fullReport());
        PartitionEvidence f = compilation.db()
                .ask(new Adequacy.Coverage(MODULE)).value().get("f");
        assertNotNull(f, "the model under test compiles");
        return f;
    }

    /**
     * Every position this model's report names its rule at, whichever way it names it.
     *
     * <p>Read off whether an entry names a rule at all and off the axes a rule drew, and never off
     * the word an entry came with. Where an author is owed a sentence is one question and which
     * sentence they are given is another: a test selecting by the word states as its contract
     * whatever this compiler calls the finding today, so the day the word moves the claim about
     * where the rule is named moves with it and neither claim is being checked any more.
     *
     * <p>A line the rule drew names the position as much as a question standing there does. Which
     * of the two a model gets is asked once, of the one test whose subject that is.
     */
    private static List<String> named(PartitionEvidence measured) {
        List<String> out = new ArrayList<>();
        for (PartitionEvidence.NotRead each : measured.notRead()) {
            if (!each.cited().isEmpty() && !out.contains(each.at())) {
                out.add(each.at());
            }
        }
        for (PartitionEvidence.AxisCoverage each : measured.axes()) {
            if (!out.contains(each.path())) {
                out.add(each.path());
            }
        }
        return out;
    }

    /** Where a rule that came to nothing was said, once per position. */
    private static List<String> derived(PartitionEvidence measured) {
        return measured.notRead().stream()
                .filter(each -> each.reason()
                        == UndividedPosition.Reason.RULE_ABOUT_A_DERIVED_VALUE)
                .map(PartitionEvidence.NotRead::at).toList();
    }

    /**
     * A value made from two positions is named at both, since the rule is about what all of them
     * came to.
     */
    @Test
    void aValueMadeFromTwoPositionsIsNamedAtBoth() {
        assertEquals(List.of("a", "b"), derived(measured(TWO_POSITIONS)),
                () -> "said at each: " + measured(TWO_POSITIONS).notRead());
    }

    /** A rule about a string written where it stands is about no position, and is said nowhere. */
    @Test
    void aValueWrittenWhereItStandsIsNamedNowhere() {
        assertEquals(List.of(), derived(measured(NO_POSITION)));
    }

    /**
     * What decided a choice is left out for being what decided it, not for being of another kind.
     *
     * <p>A choice turning on a {@code Bool} would leave out a position no rule about strings could
     * be filed at anyway. Here the choice turns on a string of its own, read by a rule of the same
     * shape as the one under test — so the only thing telling {@code sel} from {@code a} and {@code
     * b} is which side of the choice it stands on.
     */
    @Test
    void whatDecidedTheChoiceIsNotNamedEvenWhereItCouldBe() {
        assertEquals(List.of("a", "b"), derived(measured(A_CHOICE_DECIDED_BY_A_STRING)),
                () -> "sel decided which value the subject is and holds none of its strings: "
                        + measured(A_CHOICE_DECIDED_BY_A_STRING).notRead());
    }

    /**
     * And an arm is read where the arm stands, so what it binds is a name with a position.
     *
     * <p>What a {@code match} arm binds is the value that was matched read as the case the arm
     * selects, and that name exists inside the arm and nowhere else. Read where the fork stands,
     * the arm's own answer is a name standing for nothing and the rule is shown nowhere — which is
     * the same silence a model with no rule in it gives.
     */
    @Test
    void whatAnArmBindsIsNamedWhereTheArmNarrowedIt() {
        assertEquals(List.of("item@Plain.code", "item@Special.code"),
                derived(measured(AN_ARM_BINDS_WHAT_IT_MATCHED)),
                () -> "said under each case the arms select: "
                        + measured(AN_ARM_BINDS_WHAT_IT_MATCHED).notRead());
    }

    /**
     * An arm that has to evaluate an {@code unreachable} is no value the expression may be, and it
     * need not be an {@code unreachable} itself.
     *
     * <p>The case a rule written over the shape of the node gets wrong. There is no fork in this
     * arm and its outermost node is a field taken of a construction, so an arm counted by what it
     * is made of is counted here — and the value the expression may be goes back to being one of
     * two, of which one was made by no operation.
     */
    @Test
    void anArmThatHasToEvaluateAnUnreachableIsNotOneOfTheValuesEither() {
        assertEquals(List.of("flag", "a"),
                derived(measured(AN_ARM_BUILDS_A_VALUE_OUT_OF_AN_UNREACHABLE)),
                () -> "the one value the subject may be was made from the strings here: "
                        + measured(AN_ARM_BUILDS_A_VALUE_OUT_OF_AN_UNREACHABLE).notRead());
    }

    /**
     * And a field given what an operation made is named where that operation's arguments stand.
     *
     * <p>The field comes back as what it was given, whatever that is. So a construction is not a
     * step that turns what is under it into a position: what was handed in was made from {@code a}
     * by an operation, and that is what the rule is about.
     */
    @Test
    void aFieldGivenWhatAnOperationMadeIsNamedWhereItsArgumentsStand() {
        assertEquals(List.of("a", "b"),
                named(measured(A_CONSTRUCTION_GIVEN_WHAT_AN_OPERATION_MADE)),
                () -> "said at what the operation was applied to: "
                        + measured(A_CONSTRUCTION_GIVEN_WHAT_AN_OPERATION_MADE).notRead());
    }

    /**
     * And a construction standing as a side of a comparison is a form nothing read, not a value an
     * operation made.
     *
     * <p>Two questions about one side. Where the value came from is answered for a construction —
     * both positions are named — and what an author is told is still not the word that promises an
     * operation to be followed back: there is none, and a reader sent looking for one is sent after
     * something nobody wrote. Two data compare by their fields, which is what puts a construction
     * here; an invariant's clause cannot, since a clause observes and does not build.
     */
    @Test
    void aConstructionComparedIsAFormNothingReadRatherThanAValueAnOperationMade() {
        PartitionEvidence measured = measured(TWO_CONSTRUCTIONS_COMPARED);

        assertEquals(List.of("a", "b"), named(measured),
                () -> "the constructions were given what stands at each: " + measured.notRead());
        assertEquals(List.of(), derived(measured),
                () -> "and no operation made either of them: " + measured.notRead());
        assertEquals(List.of(UndividedPosition.Reason.UNSUPPORTED_SYNTAX,
                        UndividedPosition.Reason.UNSUPPORTED_SYNTAX),
                measured.notRead().stream().map(PartitionEvidence.NotRead::reason).toList(),
                () -> "what stopped the reading is the form: " + measured.notRead());
    }

    /**
     * And a value handed out by an operation is named at the position it was taken from.
     *
     * <p>Nothing was applied to what the rule is about, and what says where it came from is the
     * edge an expansion wrote. Left out, the day filing is read off the positions a walk
     * <em>named</em> — which is not what any of these are — this case is the one that goes quiet.
     */
    @Test
    void anElementAnOperationHandedOutIsNamedWhereItCameFrom() {
        assertEquals(List.of("people[*]"), derived(measured(AN_ELEMENT_IT_CAME_FROM)),
                () -> "said where the elements came from: "
                        + measured(AN_ELEMENT_IT_CAME_FROM).notRead());
    }

    /**
     * And each of them names the rule, as the question standing there.
     *
     * <p>These are not positions nothing was written at, and they are not rules read to the end
     * either: what the rule states of the values here is what nothing worked out, so the measure at
     * the position rests on the question rather than closing over it.
     */
    @Test
    void everyOneOfThemNamesTheRuleAsAQuestionStandingThere() {
        for (String model : List.of(ONE_POSITION, TWO_POSITIONS, AN_ELEMENT_IT_CAME_FROM,
                A_VALUE_CHOSEN_BETWEEN, A_VALUE_CHOSEN_BY_A_MATCH)) {
            PartitionEvidence measured = measured(model);
            assertTrue(measured.notRead().stream()
                            .filter(each -> each.reason()
                                    == UndividedPosition.Reason.RULE_ABOUT_A_DERIVED_VALUE)
                            .allMatch(each -> each instanceof PartitionEvidence.NotRead
                                    .AnUnclassifiedRule),
                    () -> "a rule was read, so the finding has one to name: " + measured.notRead());
        }
    }

    /**
     * And the document writes a handle for it, which is a place this compilation worked out.
     *
     * <p>The other half of what such a finding is owed. A reader told a rule was written and not
     * where it is has been sent nowhere, and the handle a document writes is what this compilation
     * already worked out about where the rule stands.
     */
    @Test
    void theDocumentWritesAHandleForTheRule() {
        Compilation compilation = ACompiledModel.measured(ONE_POSITION, Adequacy.Asked.fullReport());
        List<RuleCitation.Written> cited = compilation.db()
                .ask(new Adequacy.Coverage(MODULE)).value().get("f").notRead().stream()
                .flatMap(each -> each.cited().stream())
                .filter(RuleCitation.Written.class::isInstance)
                .map(RuleCitation.Written.class::cast).toList();
        assertEquals(1, cited.size(), () -> "one rule to place: " + cited);

        assertNotNull(Sites.placeOf(compilation.db(), cited.getFirst()),
                "where the rule the report names is written");
    }

    /**
     * A predicate read over a field of a construction is measured at the position the construction
     * was given it.
     *
     * <p>Which is what naming it there was owed all along: the strings the rule is about are the ones
     * standing at the position, the construction having been handed them, so the rule draws its line
     * there like a rule written over the position itself. What a line falls on is a question about the
     * values and this is the one place it is asked of these models — the tests above ask where the
     * rule is named and are answered by a line as readily as by a question standing there.
     *
     * <p>Nothing here is derived. A value read back out of a construction is the value that went in,
     * and a word promising an operation to be followed back would send an author looking for one
     * nobody wrote. An operation standing over such a projection is another matter and keeps the word
     * it had: what {@code String.append} answered is not the strings at either position, and the
     * tests above are where that rule is named.
     */
    @Test
    void aPredicateOverAProjectedConstructionIsMeasuredAtItsSourcePosition() {
        PartitionEvidence alone = measured(A_CONSTRUCTION_AND_NOTHING_ELSE);
        PartitionEvidence oneOfTwo = measured(ONE_FIELD_OF_TWO);

        assertEquals(List.of("a"),
                alone.axes().stream().map(PartitionEvidence.AxisCoverage::path).toList(),
                () -> "a line falls where the construction was given the string: "
                        + alone.notRead());
        assertEquals(List.of("a"),
                oneOfTwo.axes().stream().map(PartitionEvidence.AxisCoverage::path).toList(),
                "and at the position the field the rule reads was given, and no other");
        for (PartitionEvidence each : List.of(alone, oneOfTwo)) {
            assertEquals(List.of(), derived(each),
                    () -> "and nothing about it is a value an operation made: " + each.notRead());
        }
    }

    /**
     * And a newtype's value inside the input is still the position it stands under.
     *
     * <p>Not this rule. There is no construction here to eliminate: the value is what the input holds
     * at a position, and whether a newtype's own value is a step of a path is what the declarations
     * say ({@code Location.isStep}). Read as an elimination, a field of the input would be a rule
     * about a position nothing wrote.
     */
    @Test
    void aNewtypesValueInsideTheInputIsThePositionItStandsUnder() {
        PartitionEvidence measured = measured(A_PATH_THROUGH_THE_INPUT);

        assertEquals(List.of("request.code"),
                measured.axes().stream().map(PartitionEvidence.AxisCoverage::path).toList(),
                () -> "the position the newtype stands at: " + measured.notRead());
    }

    /**
     * No line is drawn at any of them, since the strings the rule is about are not the ones there.
     *
     * <p>The models with a choice in them are not here: a fork's own condition is a rule about the
     * values at the position it turns on, and the line drawn there is that rule's and not this
     * one's.
     */
    @Test
    void noLineIsDrawnAtAnyOfThem() {
        for (String model : List.of(ONE_POSITION, TWO_POSITIONS, AN_ELEMENT_IT_CAME_FROM)) {
            assertEquals(List.of(), measured(model).axes().stream()
                    .map(PartitionEvidence.AxisCoverage::path).toList());
        }
    }
}
