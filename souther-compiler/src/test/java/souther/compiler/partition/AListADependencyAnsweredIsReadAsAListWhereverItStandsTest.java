package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.NotRead;
import souther.compiler.check.RuleReadings;
import souther.compiler.diag.SourceLayouts;
import souther.compiler.diag.SourceRendering;
import souther.compiler.inputs.Evaluations;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.TraversalDirection;
import souther.compiler.meaning.AnswerAsAnInput;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.InjectedAnswer;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Relation;
import souther.compiler.meaning.Quantity;
import souther.compiler.numeric.LinearForm;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.query.RuleRequirement;
import souther.compiler.query.RuleSettlement;
import souther.compiler.report.AdequacyReport;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What an operation means of a list does not turn on where the list stands.
 *
 * <p>A list a dependency answered is read as the list it is: its count is a number the library
 * takes of it, its elements are what a closure is handed, and what a way asks of it is composed
 * into the value a row stands the dependency in with. Where a statement is also about the input,
 * which the value composed here cannot meet without the row, it is declined and says so.
 */
class AListADependencyAnsweredIsReadAsAListWhereverItStandsTest {

    private static final String MODEL = """
            module p

            data Cat = A | B
            data Sched = List<Int>
            data Yes
            data No
            data Answer = Yes | No

            behavior sched1 : (c: Cat) -> Sched

            behavior f : (c: Cat, on: Int) -> Answer
                depends on sched1
            let f (c, on, sched1) = if BODY then Yes else No
            """;

    /** What {@code sched1} answers, standing at an input: the subject a value of it is composed
     *  over. */
    private static final String ANSWERED = """
            module p

            data Sched = List<Int>

            behavior holds : (s: Sched) -> Bool
            let holds (s) = true
            """;

    /** Every element the dependency answers is at least ten. */
    private static final String STAMPS = """
            module p

            data Cat = A | B
            data Stamp = Int invariant value >= 10
            data Sched = List<Stamp>
            data Yes
            data No
            data Answer = Yes | No

            behavior sched1 : (c: Cat) -> Sched

            behavior f : (c: Cat, on: Int) -> Answer
                depends on sched1

            let f (c, on, sched1) = if List.any(x -> BODY, sched1(c).value) then Yes else No
            """;

    private static final String MODEL_OF_TWO = """
            module p

            data Cat = A | B
            data Sched = List<Int>
            data Yes
            data No
            data Answer = Yes | No

            behavior sched1 : (c: Cat) -> Sched
            behavior sched2 : (c: Cat) -> Sched

            behavior f : (c: Cat, on: Int) -> Answer
                depends on sched1, sched2
            let f (c, on, sched1, sched2) = if BODY then Yes else No
            """;

    private static final Pattern NUMBER = Pattern.compile("-?\\d+");

    /** The count of what a dependency answered is a column, whichever way it comes out. */
    @Test
    void theCountOfAnAnswerIsAStatedComparison() {
        List<AnswersDemanded> ways = waysOf("List.length(sched1(c).value) >= 1");

        assertEquals(2, ways.size());
        for (AnswersDemanded each : ways) {
            assertTrue(each.declined().isEmpty(), () -> "nothing was left unstated: " + each);
            LinearForm<Quantity> compared = formComparedIn(each.stated().getFirst());
            assertInstanceOf(DecisionAtom.TakenOfAnAnswer.class,
                    compared.coefs().keySet().iterator().next(),
                    "the count is the one the library takes of a list");
        }
    }

    /** What a closure states of each element of the answer is a statement of the answer. */
    @Test
    void aClosureOverTheElementsOfAnAnswerIsAStatedStatement() {
        for (String body : List.of("List.any(x -> x <= 5, sched1(c).value)",
                "List.length(List.filter(x -> x > 5, sched1(c).value)) >= 2")) {
            for (AnswersDemanded each : waysOf(body)) {
                assertTrue(each.declined().isEmpty(), () -> body + " left unstated: " + each);
                assertInstanceOf(AnswerDemand.AStatement.class, each.stated().getFirst(),
                        () -> body + " is a statement about the answer: " + each);
            }
        }
    }

    /** And a value is composed that meets it, one for each way, and no two ways share one. */
    @Test
    void aValueIsComposedForEachWayOfSomeElementMeetingAComparison() {
        List<List<Long>> values = composedForEachWay("List.any(x -> x <= 5, sched1(c).value)");

        assertEquals(List.of(true, false), values.stream()
                .map(elements -> elements.stream().anyMatch(each -> each <= 5))
                .sorted((a, b) -> Boolean.compare(b, a)).toList(),
                () -> "one value has an element at most five and the other has none: " + values);
        assertTrue(values.stream().noneMatch(elements ->
                        elements.isEmpty() && values.size() == 1),
                "an empty list is not what meets some element");
        assertTrue(values.stream().filter(elements -> elements.stream().anyMatch(e -> e <= 5))
                .noneMatch(List::isEmpty), () -> "the value that has one is not empty: " + values);
    }

    @Test
    void aValueIsComposedForEachWayOfACountOfTheElementsMeetingAComparison() {
        List<List<Long>> values = composedForEachWay(
                "List.length(List.filter(x -> x > 5, sched1(c).value)) >= 2");

        Predicate<List<Long>> twoAboveFive =
                elements -> elements.stream().filter(each -> each > 5).count() >= 2;
        assertEquals(1, values.stream().filter(twoAboveFive).count(),
                () -> "one way is two elements above five: " + values);
        assertEquals(1, values.stream().filter(twoAboveFive.negate()).count(),
                () -> "and the other is fewer than two of them: " + values);
    }

    /** A count of the answer itself is composed to, as a count of the input's own list is. */
    @Test
    void aValueIsComposedForEachWayOfTheLengthOfTheAnswer() {
        List<List<Long>> values = composedForEachWay("List.length(sched1(c).value) >= 2");

        assertEquals(1, values.stream().filter(elements -> elements.size() >= 2).count(),
                () -> "one way holds two or more: " + values);
        assertEquals(1, values.stream().filter(elements -> elements.size() < 2).count(),
                () -> "and the other holds fewer: " + values);
    }

    /**
     * A total weighed by where each element stands is one number of the answer, named by the
     * computation and by the direction the elements are handed in: {@code [2, 5]} comes to five
     * and {@code [5, 2]} to two, so the answer reversed ahead of the weighing is another number,
     * and reversed twice it is the first again.
     */
    @Test
    void aTotalWeighedByPositionIsANumberOfTheAnswerInTheDirectionItIsHandedIn() {
        String weighed = "List.sum(List.mapIndexed((i, x) -> i * x, %s)) >= 5";
        TraversalDirection forward = directionOfTheTotalIn(
                weighed.formatted("sched1(c).value"));
        TraversalDirection reversed = directionOfTheTotalIn(
                weighed.formatted("List.reverse(sched1(c).value)"));
        TraversalDirection twice = directionOfTheTotalIn(
                weighed.formatted("List.reverse(List.reverse(sched1(c).value))"));

        assertEquals(TraversalDirection.FORWARD, forward);
        assertEquals(TraversalDirection.REVERSE, reversed);
        assertEquals(TraversalDirection.FORWARD, twice);
    }

    private static LinearForm<Quantity> formComparedIn(AnswerDemand demand) {
        Proposition.Compared compared = assertInstanceOf(Proposition.Compared.class,
                assertInstanceOf(AnswerDemand.AStatement.class, demand).statement());
        return assertInstanceOf(Relation.Affine.class, compared.relation()).form();
    }

    /** The direction of the one total weighed by position that every way of {@code body} states. */
    private static TraversalDirection directionOfTheTotalIn(String body) {
        List<AnswersDemanded> ways = waysOf(body);
        assertEquals(2, ways.size(), () -> body);
        Set<TraversalDirection> directions = new HashSet<>();
        for (AnswersDemanded each : ways) {
            assertTrue(each.declined().isEmpty(), () -> body + " left unstated: " + each);
            LinearForm<Quantity> compared = formComparedIn(each.stated().getFirst());
            DecisionAtom.ComputedOverAnAnswer total = assertInstanceOf(
                    DecisionAtom.ComputedOverAnAnswer.class,
                    compared.coefs().keySet().iterator().next(), body);
            directions.add(total.direction());
        }
        assertEquals(1, directions.size(), () -> body + " is one number: " + directions);
        return directions.iterator().next();
    }

    /**
     * Two numbers read of two calls of one dependency are of two answers, and what relates them is
     * asked of both — the same place read in each or not, and whichever number is taken there.
     */
    @Test
    void whatRelatesTwoCallsIsAskedOfBothAnswers() {
        String total = "List.sum(List.mapIndexed((i, x) -> i * x, sched1(c).value))";
        String length = "List.length(sched1(c).value)";
        for (String body : List.of(total + " >= " + total + " + 1",
                length + " >= " + length + " + 1", total + " >= " + length)) {
            for (AnswersDemanded each : waysOf(body)) {
                assertEquals(List.of(), each.declined(), body);
                assertEquals(List.of(2), each.stated().stream()
                        .map(asked -> asked.of().answers().size()).toList(), body);
            }
        }
    }

    /**
     * The same list weighed in two directions is two numbers of the one value a row writes for the
     * dependency, as a count and a total of it are, and they may stand in one form.
     */
    @Test
    void twoTotalsOfOneCallWeighedDifferentlyAreTwoNumbers() {
        String forward = "List.sum(List.mapIndexed((i, x) -> i * x, sched1(c).value))";
        String reversed =
                "List.sum(List.mapIndexed((i, x) -> i * x, List.reverse(sched1(c).value)))";
        for (AnswersDemanded each : waysOf(forward + " >= " + reversed)) {
            assertTrue(each.declined().stream().noneMatch(unstated -> unstated.why()
                            instanceof DemandGap.WhyNotStated.AFormOverMoreThanOneAnswer),
                    () -> "two numbers of one answer are not two answers: " + each);
        }
    }

    /**
     * A total weighed by position beside a number of the input is a statement about the pair, which
     * is remade as one about an input ({@link AnswerAsAnInput}) by the same term the total alone
     * is composed to.
     */
    @Test
    void aTotalWeighedByPositionBesideANumberOfTheInputIsAStatement() {
        String body = "List.sum(List.mapIndexed((i, x) -> i * x, sched1(c).value)) >= on";
        for (AnswersDemanded each : waysOf(body)) {
            assertTrue(each.declined().isEmpty(), () -> "nothing was left unstated: " + each);
            AnswerDemand.AStatement statement = assertInstanceOf(
                    AnswerDemand.AStatement.class, each.stated().getFirst());
            // Asked only which answer and which numbers of the input it is about, with no reading
            // to take a number by.
            assertNotNull(AnswerAsAnInput.answersIn(statement.statement()),
                    () -> "it is about what one dependency answered: " + statement.statement());
            assertFalse(AnswerAsAnInput.inputNumbersIn(statement.statement()).isEmpty(),
                    () -> "and a number of the input: " + statement.statement());
        }
        // Remade as a statement about an input it is composed along, and a value is never offered
        // that misses a demand.
        for (Tried tried : attemptedForEachWay(body)) {
            if (tried.attempt().outcome() instanceof AnAnswerComposed.Outcome.Composed) {
                assertTrue(tried.attempt().unaccounted().isEmpty(), () ->
                        "a value offered meets every demand: " + tried.attempt().unaccounted());
            }
        }
    }

    /**
     * What a statement is about is asked with no reading to take a number by, whichever way the
     * total weighed by position stands in it: beside a number of the input, under a conjunction,
     * under a disjunction, nested in both, or added to one.
     */
    @Test
    void aTotalWeighedByPositionInACompoundStatementIsAskedWhatItIsAbout() {
        String total = "List.sum(List.mapIndexed((i, x) -> i * x, sched1(c).value))";
        for (String body : List.of(total + " >= on && on > 0", total + " >= on || on > 100",
                "(" + total + " >= on && on > 0) || on > 100", "(" + total + " + on) >= 7")) {
            int asked = 0;
            for (AnswersDemanded each : waysOf(body)) {
                for (AnswerDemand stated : each.stated()) {
                    if (stated instanceof AnswerDemand.AStatement statement) {
                        asked++;
                        assertNotNull(AnswerAsAnInput.answersIn(statement.statement()),
                                () -> body + ": " + statement.statement());
                        assertFalse(AnswerAsAnInput.inputNumbersIn(statement.statement())
                                .isEmpty(), () -> body + ": " + statement.statement());
                    }
                }
            }
            assertTrue(asked > 0, () -> body + " is stated as a statement in some way");
        }
    }

    /** A reordering that shows no order leaves no position to weigh by. */
    @Test
    void aTotalWeighedByPositionOverAnAnswerSortedIsNotStated() {
        for (AnswersDemanded each : waysOf("List.sum(List.mapIndexed((i, x) -> i * x,"
                + " List.sortBy(y -> y, sched1(c).value))) >= 5")) {
            assertTrue(each.stated().isEmpty(), () -> "nothing is stated of it: " + each);
        }
    }

    /**
     * What an element is is what the closure is handed, and not what the answer holds: a closure
     * over a mapped list is asked of the mapped values, so the value that meets it holds the
     * element the map was applied to.
     */
    @Test
    void aMappedElementIsNotTakenForTheElementItCameFrom() {
        List<List<Long>> values = composedForEachWay(
                "List.any(x -> x <= 5, List.map(y -> y + 10, sched1(c).value))");

        Predicate<List<Long>> someMappedAtMostFive =
                elements -> elements.stream().anyMatch(each -> each + 10 <= 5);
        assertEquals(1, values.stream().filter(someMappedAtMostFive).count(),
                () -> "one way is an element whose mapped value is at most five: " + values);
        assertEquals(1, values.stream().filter(someMappedAtMostFive.negate()).count(),
                () -> "and in the other none is: " + values);
    }

    /** A statement that is also about a number of the input is still a statement of the answer. */
    @Test
    void aStatementAlsoAboutANumberOfTheInputIsStated() {
        for (AnswersDemanded each : waysOf("List.any(x -> x <= on, sched1(c).value)")) {
            assertTrue(each.declined().isEmpty(), () -> "nothing was left unstated: " + each);
            assertInstanceOf(AnswerDemand.AStatement.class, each.stated().getFirst());
        }
    }

    /**
     * A statement that is also about the input is met by the pair: the number of the input is put at
     * a value, the answer is composed for it, and the row carries both. A row the run takes the rule
     * with is what says the pair meets it, and the two rules of the way are taken by two rows.
     */
    @Test
    void aRowIsFoundForEachWayOfAStatementAboutTheAnswerAndTheInput() {
        for (String body : List.of("List.any(x -> x <= on, sched1(c).value)",
                "List.length(List.filter(x -> x <= on, sched1(c).value)) >= 1")) {
            List<RowToRun> rows = rowsFoundFor(body);

            assertEquals(2, rows.size(), () -> body + " owes a row for each of its two rules");
            List<Boolean> someElementAtMostOn = new ArrayList<>();
            for (RowToRun row : rows) {
                long on = Long.parseLong(row.inputs().get(1).text().trim());
                List<Long> held = elementsOf(
                        ((StoodInAnswer.OnTheRow) row.answers().getFirst()).value().text());
                someElementAtMostOn.add(held.stream().anyMatch(each -> each <= on));
            }
            assertEquals(List.of(false, true), someElementAtMostOn.stream().sorted().toList(),
                    () -> body + ": one row has an element the number reaches and the other has"
                            + " none, whichever number the row holds: " + rows);
        }
    }

    /**
     * One value of the dependency answers every call a row makes, so what two calls ask is asked of
     * that one value together. Two askings that each have a value, and no value in common, may still
     * have a value that meets both: the value composed for "some element is at most five" is five
     * and for "at most eight" is eight, and five meets both.
     */
    @Test
    void twoCallsAskingDifferentThingsOfOnePlaceAreMetByOneValue() {
        List<RowToRun> rows = rowsFoundFor("List.any(x -> x <= 5, sched1(c).value)"
                + " && List.any(x -> x <= 8, sched1(c).value)");

        assertTrue(rows.stream().anyMatch(row -> {
                    List<Long> held = elementsOf(
                            ((StoodInAnswer.OnTheRow) row.answers().getFirst()).value().text());
                    return held.stream().anyMatch(each -> each <= 5)
                            && held.stream().anyMatch(each -> each <= 8);
                }),
                () -> "a row stands the one dependency in with a value that meets both: " + rows);
    }

    /**
     * The same for a comparison, which asked of two calls composed a boundary value apiece: one
     * above four and one below seven have the value five in common, and the two boundaries that
     * were composed have none.
     */
    @Test
    void twoCallsComparingOnePlaceAreMetByOneValue() {
        List<RowToRun> rows = rowsFoundFor("List.length(sched1(c).value) >= 4"
                + " && List.length(sched1(c).value) <= 5");

        assertTrue(rows.stream().anyMatch(row -> {
                    long size = elementsOf(
                            ((StoodInAnswer.OnTheRow) row.answers().getFirst()).value().text())
                            .size();
                    return size >= 4 && size <= 5;
                }),
                () -> "a row carries a value of the length both ask for: " + rows);
    }

    /**
     * The number is put where the way leaves it. A way that asks the number to be above a hundred is
     * a way the row reaches only with one, so the answer is composed for such a number and not for
     * the first one that came to mind.
     */
    @Test
    void theNumberOfTheInputIsPutWhereTheWayLeavesIt() {
        List<RowToRun> rows = rowsFoundFor("on > 100 && List.any(x -> x <= on, sched1(c).value)");

        assertFalse(rows.isEmpty(), "a row reaches the way");
        for (RowToRun row : rows) {
            long on = Long.parseLong(row.inputs().get(1).text().trim());
            if (on > 100) {
                List<Long> held = elementsOf(
                        ((StoodInAnswer.OnTheRow) row.answers().getFirst()).value().text());
                assertTrue(held.stream().anyMatch(each -> each <= on),
                        () -> "an element the number reaches: " + row);
                return;
            }
        }
        throw new AssertionError("no row carries a number above a hundred: " + rows);
    }

    /**
     * The number is put where the answer can reach it, and not at the first value the way allows.
     * Every element the dependency answers is at least ten, so "some element is at most the number"
     * has no value at all for a number below ten — the number has to be put at ten or above before
     * the answer can be composed for it.
     */
    @Test
    void theNumberOfTheInputIsPutWhereTheTypeOfTheAnswerCanReachIt() {
        List<RowToRun> rows = rowsFoundIn(STAMPS.replace("BODY", "x.value <= on"));

        assertTrue(rows.stream().anyMatch(row -> someElementMeets(row, (element, on) ->
                        on >= 10 && element <= on)),
                () -> "a row reaches the way with a number the elements can be at most: " + rows);
    }

    /**
     * The number is put at a value by the statement that names it, and what the way asks beside that
     * statement is asked of the row all the same: it is stated nowhere else.
     */
    @Test
    void whatIsAskedBesideAStatementPutAtAValueStaysOnTheWay() {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module p

                data One = { a: Int }

                behavior u : (at: Int) -> One

                behavior v : (at: Int) -> One

                behavior f : (n: Int, xs: List<Int>) -> Bool
                    depends on u, v
                let f (n, xs, u, v) = if List.all(each -> each,
                    [List.any(x -> x > 5, xs), u(1).a > 3, v(1).a <= n]) then true else false
                """, "Main"));
        InputReading reading = compilation.db().ask(new Adequacy.Inputs("p")).value().get("f")
                .reading(RuleReadings.of(compilation, "p"));
        for (DecisionReading.Ruled ruled : compilation.db().ask(
                new Adequacy.DecisionReadings("p")).value().get("f").found()) {
            if (ruled.demands().stated().size() < 2) {
                continue;
            }
            Reachability.Reaching way = (Reachability.Reaching) Reachability.of(ruled.states(),
                    reading.quantities().region());
            List<InputNumbersAnAnswerTurnsOn> tried = InputNumbersAnAnswerTurnsOn.of(
                    ruled.demands(), way, _ -> null, StatementsOfAnInput.of(reading)).tried();

            assertFalse(way.boundedOnTheWay().isEmpty(), "some element is above five");
            assertFalse(tried.getFirst().values().isEmpty(), "and the number is put at a value");
            tried.forEach(each -> assertTrue(each.reaching().boundedOnTheWay()
                    .containsAll(way.boundedOnTheWay()), () -> "asked of the row: "
                            + each.reaching().boundedOnTheWay()));
            return;
        }
        throw new AssertionError("a way on which both are asked");
    }

    /**
     * And where the value the bounds first suggest is one the statement does not hold at, the next
     * is tried. "Strictly below" is not met at ten by elements of at least ten, so the number is put
     * at eleven, which the pair has to move to once the answer has failed to compose for ten.
     */
    @Test
    void aNumberTheAnswerCannotBeComposedForIsFollowedByTheNext() {
        List<RowToRun> rows = rowsFoundIn(STAMPS.replace("BODY", "x.value < on"));

        assertTrue(rows.stream().anyMatch(row -> someElementMeets(row, (element, on) ->
                        on > 10 && element < on)),
                () -> "a row reaches the way with a number above every element's least: " + rows);
    }

    private static boolean someElementMeets(RowToRun row,
                                            java.util.function.BiPredicate<Long, Long> holding) {
        long on = Long.parseLong(row.inputs().get(1).text().trim());
        return elementsOf(((StoodInAnswer.OnTheRow) row.answers().getFirst()).value().text())
                .stream().anyMatch(each -> holding.test(each, on));
    }

    /**
     * Past the figure the pairs are not looked at, and the search says that was why. Four numbers
     * of the input are each offered at several values, and every element is at least ten, so no
     * pair of the first few composes — and the search that stopped is told apart from one that tried
     * every pair and found none.
     */
    @Test
    void pairsPastTheFigureAreSaidToHaveBeenLeftUntried() {
        String source = """
                module p

                data Cat = A | B
                data Stamp = Int invariant value >= 10
                data Sched = List<Stamp>
                data Yes
                data No
                data Answer = Yes | No

                behavior sched1 : (c: Cat) -> Sched

                behavior f : (c: Cat, a: Int, b: Int, d: Int, e: Int) -> Answer
                    depends on sched1

                let f (c, a, b, d, e, sched1) =
                    if List.any(x -> x.value <= a + b + d + e, sched1(c).value) then Yes else No
                """;
        Set<CompositionBudget> said = new HashSet<>();
        for (RuleSettlement each : settlementsOf(source)) {
            for (DemandGap gap : each.account().onAnAnswer()) {
                if (gap instanceof DemandGap.Uncomposed(var _,
                        DemandGap.WhyNotComposed.NoPairComposedBeforeAFigureEnded(var figures))) {
                    said.addAll(figures.written());
                }
            }
        }

        assertEquals(Set.of(CompositionBudget.PAIRS_OF_INPUT_NUMBERS_AND_AN_ANSWER_TRIED), said,
                "a figure ended the search, which the demand not composed against says — and is not"
                        + " that every pair was tried and none met it");
    }

    /**
     * A statement of more ways than are looked along is composed along the ones that are: any one
     * is enough for it to hold, so the ways past the figure are not a reason to give up the ways
     * before it. Past the figure for splitting a way at five choices, and past what a reading of one
     * condition makes at ten.
     */
    @Test
    void aStatementOfManyChoicesIsComposedAlongTheWaysLookedAt() {
        for (int choices : new int[] {5, 10}) {
            List<String> parts = new ArrayList<>();
            for (int each = 0; each < choices; each++) {
                parts.add("(x <= " + (100 + each) + " || x >= " + each + ")");
            }
            List<RowToRun> rows = rowsFoundFor(
                    "List.any(x -> " + String.join(" && ", parts) + ", sched1(c).value)");

            assertEquals(2, rows.size(), () -> "a row for each rule: " + rows);
        }
    }

    /**
     * Some element of what a dependency answered meeting one of two things, one of which comes to
     * more ways than are read, is composed along what was read — whichever of the two is written
     * first.
     */
    @Test
    void aChoiceOneSideOfWhichPassesTheFigureIsComposedAlongWhatWasRead() {
        String past = TheWaysAnElementMayMeetAStatementLeaveOutTheOnesNoElementMeetsTest
                .pastTheFigure();
        for (String body : List.of("x.a == 357 || " + past, past + " || x.a == 357")) {
            List<RowToRun> rows = rowsFoundIn(PAIRS.replace("BODY",
                    "List.any(x -> " + body + ", sched1(c).value)"));

            assertEquals(2, rows.size(), () -> "a row for each rule of " + body + ": " + rows);
        }
    }

    /**
     * Ways the truths asked of the answer close are not looked along, however many come first,
     * and the way left is composed along: the statement is met and nothing is said of it.
     *
     * <p>The answer is asked to be {@code ok}, and the statement beside it to meet one of more
     * things than a way is looked along. The first of them each ask it not to be — two truths
     * asked of one place, which no value is — and the last does not.
     */
    @Test
    void waysTheTruthsAskedCloseAreNotLookedAlongAndTheOneLeftIsComposed() {
        List<String> alternatives = new ArrayList<>();
        for (int each = 0; each < CompositionBudget.WAYS_A_WAY_IS_LOOKED_ALONG.maximum(); each++) {
            alternatives.add("(Bool.not(v.ok) && v.n == " + each + ")");
        }
        alternatives.add("(v.ok && v.n >= 100)");
        List<RuleSettlement> rules = settlementsOf("""
                module p

                data Cat = A | B
                data Reply = { ok: Bool, n: Int }
                data Yes
                data No
                data Answer = Yes | No

                behavior r : (c: Cat) -> Reply

                behavior f : (c: Cat) -> Answer
                    depends on r
                let f (c, r) = {
                    let v = r(c)
                    if v.ok && (ALTERNATIVES) then Yes else No
                }
                """.replace("ALTERNATIVES", String.join(" || ", alternatives)));

        List<DemandGap.WhyNotComposed> said = new ArrayList<>();
        for (RuleSettlement each : rules) {
            for (DemandGap gap : each.account().onAnAnswer()) {
                if (gap instanceof DemandGap.Uncomposed(AnswerDemand.AStatement _, var why)) {
                    said.add(why);
                }
            }
        }

        assertTrue(rules.stream().allMatch(each ->
                        each.requirement() instanceof RuleRequirement.Required),
                () -> "a row stands in each rule: " + rules);
        assertEquals(List.of(), said, "and nothing is said of the statement");
    }

    /**
     * A count of statements about the answer held against a number of the input is read once for
     * each way the statements come out, and nine of them are more ways than one condition is
     * read in. The comparison is said to be one that figure stopped the reading of — and no
     * composing says of the statement that nothing composes for it, or that it is about something
     * other than the answer.
     */
    @Test
    void aCountLeftAloneByANumberPutAtAValueIsHeldToTheFigure() {
        List<String> written = new ArrayList<>();
        for (int each = 0; each < 9; each++) {
            written.add("v.n + " + each);
        }
        Compilation compilation = ACompiledModel.measured("""
                module p

                data Cat = A | B
                data Reply = { n: Int }
                data Yes
                data No
                data Answer = Yes | No

                behavior r : (c: Cat) -> Reply

                behavior f : (c: Cat, on: Int) -> Answer
                    depends on r
                let f (c, on, r) = {
                    let v = r(c)
                    if on == 9 && List.length(List.filter(x -> x > 0, [WRITTEN])) == on
                    then Yes
                    else No
                }
                """.replace("WRITTEN", String.join(", ", written)),
                Adequacy.Asked.fullReport());
        List<DemandGap.WhyNotComposed> said = new ArrayList<>();
        for (RuleSettlement each : settlementsOf(compilation)) {
            for (DemandGap gap : each.account().onAnAnswer()) {
                if (gap instanceof DemandGap.Uncomposed(AnswerDemand.AStatement _, var why)) {
                    said.add(why);
                }
            }
        }

        String report = AdequacyReport.of(compilation)
                .humanInEnglish(SourceRendering.namedByIdentity(compilation.texts()));
        assertTrue(report.lines().anyMatch(line -> NotRead.isOne(line)
                        && line.contains(CompositionBudget.READINGS_OF_ONE_CONDITION.name())
                        && line.contains("about `on`")),
                () -> "the comparison is said to be one the figure stopped: " + report);
        assertEquals(List.of(), said,
                "a statement the reading of what it means stopped on is no statement composed for");
    }

    /** What the dependency answers is a list of elements of two numbers. */
    private static final String PAIRS = """
            module p

            data Cat = A | B
            data P = { a: Int, b: Int }
            data Sched = List<P>
            data Yes
            data No
            data Answer = Yes | No

            behavior sched1 : (c: Cat) -> Sched

            behavior f : (c: Cat) -> Answer
                depends on sched1
            let f (c, sched1) = if BODY then Yes else No
            """;

    /**
     * A choice between relations of one number written as a conjunction of disjunctions is, taken
     * apart, mostly choices no element meets: an element at most nought is never at least a
     * hundred and one. Those are not looked at, and what is left is few enough to compose along.
     *
     * <p>As many choices as a way is looked along, so the other side — no element meeting it,
     * which is every element meeting one of that many ranges — has as many ways for an element as
     * well.
     */
    @Test
    void aStatementOfManyChoicesNoElementMeetsTogetherIsComposed() {
        List<String> parts = new ArrayList<>();
        for (int each = 0; each < CompositionBudget.WAYS_A_WAY_IS_LOOKED_ALONG.maximum(); each++) {
            parts.add("(x <= " + each + " || x >= " + (100 + each) + ")");
        }
        List<RowToRun> rows = rowsFoundFor(
                "List.any(x -> " + String.join(" && ", parts) + ", sched1(c).value)");

        assertEquals(2, rows.size(), () -> "a row for each rule: " + rows);
    }

    /**
     * A count of an answer's list held against a number of the input is the answer's to compose,
     * and the way the input is read does not say it is a count nothing composes.
     */
    @Test
    void aCountOfAnAnswersListIsNotAlsoLeftOnTheWay() {
        for (RuleSettlement each : settlementsOf(MODEL.replace("BODY",
                "List.length(List.filter(x -> x <= on, sched1(c).value)) >= on"))) {
            assertInstanceOf(RuleRequirement.Required.class, each.requirement(),
                    () -> "a row for each rule: " + each);
            assertEquals(List.of(), each.account().onTheWay(),
                    () -> "and nothing of the input is said to have gone without: " + each);
        }
    }

    /** A number of the answer compared with one of the input is met by the same pair. */
    @Test
    void aNumberOfTheAnswerComparedWithOneOfTheInputIsMetByThePair() {
        List<RowToRun> rows = rowsFoundFor("List.length(sched1(c).value) >= on");

        assertEquals(List.of(false, true), rows.stream().map(row -> {
                    long on = Long.parseLong(row.inputs().get(1).text().trim());
                    return elementsOf(((StoodInAnswer.OnTheRow) row.answers().getFirst())
                            .value().text()).size() >= on;
                }).sorted().toList(),
                () -> "one row holds as many as the number and the other holds fewer: " + rows);
    }

    /**
     * And what is about two answers is not composed for, which says so. Which value either may be
     * turns on the other, and nothing here composes two of them together.
     */
    @Test
    void aStatementAboutTwoAnswersIsDeclinedAndSaysSo() {
        String source = MODEL_OF_TWO.replace("BODY",
                "List.any(x -> List.any(y -> x <= y, sched2(c).value), sched1(c).value)");
        for (DecisionReading.Ruled each : DecisionReadings.of(source, "f").found()) {
            assertEquals(List.of(new DemandGap.WhyNotStated.AStatementOfSeveralParts()),
                    each.demands().declined().stream().map(DemandGap.Unstated::why).toList(),
                    () -> "it is about the pair: " + each.demands());
            assertTrue(each.demands().stated().isEmpty(),
                    () -> "and nothing is composed to it: " + each.demands());
        }
    }

    /**
     * Several statements holding together each have to, so one about the pair is left and what
     * another asks of one of the answers is asked all the same.
     */
    @Test
    void aStatementAboutTwoAnswersLeavesWhatIsAskedBesideItAsked() {
        String source = MODEL_OF_TWO.replace("BODY", """
                List.any(each -> each, [
                    List.any(x -> List.any(y -> x <= y, sched2(c).value), sched1(c).value),
                    List.any(x -> x > on, sched2(c).value)])""");
        AnswersDemanded neither = DecisionReadings.of(source, "f").found().stream()
                .map(DecisionReading.Ruled::demands)
                .filter(each -> !each.stated().isEmpty()).findFirst().orElseThrow();
        assertEquals(List.of(new DemandGap.WhyNotStated.AStatementOfSeveralParts()),
                neither.declined().stream().map(DemandGap.Unstated::why).toList());
        assertEquals(List.of("sched2"), neither.stated().stream()
                .map(each -> each.of().dependency().name()).toList());
    }

    /**
     * Every answer is said under one name for a composer, so a statement about some element of
     * one answer and some element of another is two answers under that name, and is no statement
     * about one: a composer is handed neither it nor a quantifier over the name holding another.
     * About one answer, it is that answer's.
     */
    @Test
    void aStatementAboutTwoAnswersIsNoneAboutOneUnderTheNameTheyAreSaidBy() {
        InjectedAnswer one = new InjectedAnswer(
                Evaluations.of(new ValueName.Behavior("demo", "sched1"), 0), List.of());
        InjectedAnswer other = new InjectedAnswer(
                Evaluations.of(new ValueName.Behavior("demo", "sched2"), 0), List.of());
        Proposition aboutOther = new Proposition.Some(
                new DecisionSubject.AnAnswer(other, List.of()), new Proposition.Always(true), true);
        Proposition aboutBoth = new Proposition.Some(
                new DecisionSubject.AnAnswer(one, List.of()), aboutOther, true);

        assertNull(AnswerAsAnInput.inputNumbersIn(aboutBoth), aboutBoth::toString);
        assertNull(AnswerAsAnInput.answersIn(aboutBoth), aboutBoth::toString);
        assertEquals(Set.of(), AnswerAsAnInput.inputNumbersIn(aboutOther), aboutOther::toString);
    }

    /**
     * What the issue wrote, as it wrote it: a count over a filter handed back as the answer, with no
     * decision in the body at all, and a count held against a number beside it.
     */
    @Test
    void theIssuesOwnModelIsNoLongerReportedAsUnread() {
        String json = reportOfSource("""
                module p

                data Cat = A | B
                data Sched = List<Int>

                behavior sched1 : (c: Cat) -> Sched

                behavior f : (c: Cat, on: Int) -> Int
                    depends on sched1

                let f (c, on, sched1) = List.length(List.filter(x -> x <= on, sched1(c).value))

                behavior g : (c: Cat) -> Bool
                    depends on sched1

                let g (c, sched1) = List.length(sched1(c).value) >= 1
                """);

        assertFalse(json.contains("unsupported_syntax"), "no rule is left as a form nobody reads");
        assertFalse(json.contains("rule_unread"), "and none weakens what the report claims");
        assertFalse(json.contains("rule_about_a_derived_value"),
                "and none is about a value made from another one");
    }

    /**
     * What is held of a container is wider than what is read of an answer. How many different values
     * the elements come to is a number of the input's own places, which an answer has none of, so
     * it is said to be unread — a quantity that can be written is not thereby one that is composed.
     */
    @Test
    void aNumberOverTheElementsOfAnAnswerIsSaidToBeUnreadAndNotThrown() {
        String json = reportOf("List.length(List.distinct(sched1(c).value)) >= 2");

        assertTrue(json.contains("container_at_no_position"),
                "the container is said to stand at no position a row writes");
    }

    /** What the issue wrote is read: no rule of it is left as one nothing read. */
    @Test
    void whatTheIssueWroteIsNoLongerReportedAsUnread() {
        String json = reportOf("List.length(List.filter(x -> x <= on, sched1(c).value)) >= 1");

        assertFalse(json.contains("unsupported_syntax"), "no rule is left as a form nobody reads");
        assertFalse(json.contains("rule_unread"), "and none weakens what the report claims");
    }

    /** The row the search stood each rule of the way in with. */
    private static List<RowToRun> rowsFoundFor(String body) {
        return rowsFoundIn(MODEL.replace("BODY", body));
    }

    private static List<RowToRun> rowsFoundIn(String source) {
        List<RowToRun> rows = new ArrayList<>();
        for (RuleSettlement each : settlementsOf(source)) {
            if (each.requirement() instanceof RuleRequirement.Required(RowToRun row)) {
                rows.add(row);
            }
        }
        return rows;
    }

    /** What the search came to at each rule of {@code f}, and nothing else asked of the model. */
    private static List<RuleSettlement> settlementsOf(String source) {
        Compilation compilation = Compilation.ofSource(source, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        return settlementsOf(ACompiledModel.checks(compilation));
    }

    private static List<RuleSettlement> settlementsOf(Compilation compilation) {
        return compilation.db()
                .ask(new Adequacy.DecisionSearch(compilation.modules().getFirst(), "f"))
                .value().values().stream()
                .map(each -> each.answer().settlement()).toList();
    }

    private static List<AnswersDemanded> waysOf(String body) {
        return DecisionReadings.of(MODEL.replace("BODY", body), "f").found().stream()
                .map(DecisionReading.Ruled::demands).toList();
    }

    /** The elements of the value composed for each way of {@code body}, in the order of the ways. */
    private static List<List<Long>> composedForEachWay(String body) {
        List<List<Long>> out = new ArrayList<>();
        for (Tried each : attemptedForEachWay(body)) {
            AnAnswerComposed.Attempt attempt = each.attempt();
            AnAnswerComposed.Outcome.Composed composed = assertInstanceOf(
                    AnAnswerComposed.Outcome.Composed.class, attempt.outcome(),
                    () -> "a value is composed for " + each.way() + ": " + attempt);
            assertTrue(attempt.unaccounted().isEmpty(),
                    () -> "and it meets every demand: " + attempt.unaccounted());
            out.add(elementsOf(composed.values().getFirst().text()));
        }
        return out;
    }

    /** What composing a value for each way of {@code body} came to, whatever it came to. */
    private static List<Tried> attemptedForEachWay(String body) {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource(ANSWERED, "Main"));
        String module = compilation.modules().getFirst();
        InputDomain domain = compilation.db().ask(new Adequacy.Inputs(module)).value().get("holds");
        Partitions.Partitioning divided =
                compilation.db().ask(new Adequacy.Divided(module, "holds")).value();
        InputReading reading = domain.reading(RuleReadings.of(compilation, module));
        MeasuredInput subject = MeasuredInput.of("holds", reading, divided);
        List<Tried> out = new ArrayList<>();
        for (AnswersDemanded each : waysOf(body)) {
            out.add(new Tried(each, AnAnswerComposed.of(subject, StatementsOfAnInput.of(reading),
                    Map.of(), each.ofEachDependency(WhatARowAsks.AS_WRITTEN).values().stream()
                            .findFirst().orElse(AnswersDemanded.Asked.NOTHING).ofOneValue(),
                    Generator.CandidateCheck.ANY)));
        }
        return out;
    }

    /** One way, and what composing a value for it came to. */
    private record Tried(AnswersDemanded way, AnAnswerComposed.Attempt attempt) {}

    private static List<Long> elementsOf(String written) {
        List<Long> out = new ArrayList<>();
        Matcher found = NUMBER.matcher(written.substring(written.indexOf('[')));
        while (found.find()) {
            out.add(Long.parseLong(found.group()));
        }
        return out;
    }

    private static String reportOf(String body) {
        return reportOfSource(MODEL.replace("BODY", body));
    }

    private static String reportOfSource(String source) {
        Compilation compilation = ACompiledModel.measured(source, Adequacy.Asked.fullReport());
        return AdequacyReport.of(compilation)
                .json(SourceRendering.namedByIdentity(SourceLayouts.NONE));
    }
}
