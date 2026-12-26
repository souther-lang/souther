package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A row's value at a position it is not about is exchanged for one that lets the body go on, where
 * the value it was first composed with is what stopped the body at a guard.
 *
 * <p>The row for a class of {@code kind} is about {@code kind}. Composed from the classes alone,
 * {@code amount} stands at the first class it has, which fails {@code amount > 0}, and every such
 * row answers {@code Refused} before {@code kind} is read: the class counts as covered by a row that
 * says nothing about it. Run, the row is seen leaving the guard, and the way into the rest of the
 * block says what {@code amount} has to be for the body to go on.
 *
 * <p>And the row for the class that fails the guard keeps it. That row is about the value the
 * guard refuses, and stopping there is what it is for.
 */
class AFillerThatStopsTheBodyIsExchangedForOneThatGoesOnTest {

    private static final String MODEL = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, amount: Int) -> Done | Refused
                constructs Done

            let settle (kind, amount) = {
                guard amount > 0 else Refused
                match kind with
                    | Plain -> Done { n = amount }
                    | Express -> Done { n = amount + 500 }
            }
            """;

    /**
     * A guard on a comparison and a truth the body was handed, which no comparison answers.
     *
     * <p>The way past is the comparison holding and the run going down the arm that goes on, which
     * is where the truth is seen. What the arm asks of a row is the condition holding, so the row
     * is composed with both.
     */
    private static final String A_COMPARISON_AND_A_TRUTH = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, amount: Int, open: Bool) -> Done | Refused
                constructs Done

            let settle (kind, amount, open) = {
                guard amount > 0 && open else Refused
                match kind with
                    | Plain -> Done { n = amount }
                    | Express -> Done { n = amount + 500 }
            }
            """;

    /**
     * Whether the model answers {@code Refused} to the row, which is the model run and not a
     * spelling of what the row holds: an example that says {@code Refused} is refused where the row
     * stops at the guard and is a failing example where it goes on.
     */
    private static boolean modelRefuses(String model, String row) {
        Compilation compilation = Compilation.ofSource(
                model + "\nexample settle\n    | (" + row + ") -> Refused\n", "Main");
        ACompiledModel.refusedOnlyWith(Set.of("E1905"), compilation);
        return compilation.diagnostics().values().stream().flatMap(List::stream).findAny().isEmpty();
    }

    /** What a row is held to: whether the body goes on past the guard it was composed for, and what
     *  the row must say beyond that, where the value it holds is what the row is about. */
    private record HeldTo(String name, String model, String label, boolean goesOn, String mustSay) {

        static HeldTo goesOn(String name, String model, String label) {
            return new HeldTo(name, model, label, true, "");
        }

        static HeldTo stops(String name, String model, String label) {
            return new HeldTo(name, model, label, false, "");
        }
    }

    /**
     * A row about a position other than the guarded one is past the guard, and the row about the
     * class the guard refuses stops there. The value composed at the guarded position is the
     * generator's choice and is not what is asked: the model is run.
     *
     * <p>A guard on a comparison and a truth the body was handed, which no comparison answers: the
     * way past is the comparison holding and the run going down the arm that goes on, so the row is
     * composed with both. A guard on a total, which no position holds and the amount of an element
     * is not one anything divides: a demand on the list as a whole, composed to meet it with what
     * the row's classes ask of each element held in it. Both sides of an {@code &&} at once, since
     * a row that stops at the first is not past the guard once the first holds. A guard that lets
     * the body go on where its comparison comes out false, which a repair taking every guard's
     * comparison to be one that has to hold could not ask for.
     */
    @Test
    void aRowIsPastTheGuardOnlyWhereItIsNotTheRowThatGuardRefuses() {
        String both = A_TOTAL
                .replace("(kind: Kind, items: List<Item>)", "(kind: Kind, a: Int, items: List<Item>)")
                .replace("let settle (kind, items)", "let settle (kind, a, items)")
                .replace("guard total(items) > 0", "guard a > 0 && total(items) > 0");
        String negated = MODEL.replace("guard amount > 0", "guard Bool.not(amount <= 0)");
        List<HeldTo> rows = List.of(
                HeldTo.goesOn("a comparison and a truth, Plain", A_COMPARISON_AND_A_TRUTH, "Plain at kind"),
                HeldTo.goesOn("a comparison and a truth, Express", A_COMPARISON_AND_A_TRUTH, "Express at kind"),
                HeldTo.goesOn("a comparison, Plain", MODEL, "Plain at kind"),
                HeldTo.goesOn("a comparison, Express", MODEL, "Express at kind"),
                HeldTo.stops("a comparison, the class it refuses", MODEL, "amount: x <= 0 at amount"),
                HeldTo.goesOn("a total", A_TOTAL, "Plain at kind"),
                new HeldTo("a total, a class of the elements", A_TOTAL, "Company at items[*].payer",
                        true, "payer = Company"),
                HeldTo.goesOn("both sides of an and", both, "Plain at kind"),
                HeldTo.goesOn("a comparison that has to come out false", negated, "Plain at kind"),
                HeldTo.stops("a comparison that has to come out false, the class it refuses", negated,
                        "amount: x <= 0 at amount"));
        Map<String, Map<String, String>> composed = new LinkedHashMap<>();
        for (HeldTo each : rows) {
            String row = composed.computeIfAbsent(each.model(), AFillerThatStopsTheBodyIsExchangedForOneThatGoesOnTest::rowsOf)
                    .get(each.label());
            assertNotNull(row, each.name() + ": a row is written for " + each.label());
            assertEquals(!each.goesOn(), modelRefuses(each.model(), row),
                    each.name() + ": " + row + (each.goesOn()
                            ? " is past the guard" : " stops at the guard"));
            assertTrue(row.contains(each.mustSay()), each.name() + ": " + row);
        }
    }

    /**
     * A guard on what the elements of a list add up to, read through a helper.
     *
     * <p>No position holds the total, and the amount of an element is not a position anything
     * divides either: the value a row is composed with puts the least amount there is in every
     * element. So what gets a row past the guard is a demand on the list as a whole, and the list
     * is composed to meet it — with what the row's classes ask of each element held in it.
     */
    private static final String A_TOTAL = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Amount = Int
                invariant value >= 0

            data Self
            data Company
            data Payer = Self | Company

            data Item = { amount: Amount, payer: Payer }

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, items: List<Item>) -> Done | Refused
                constructs Done

            let total (items: List<Item>): Int = List.sum(List.map(i -> i.amount.value, items))

            let settle (kind, items) = {
                guard total(items) > 0 else Refused
                match kind with
                    | Plain -> Done { n = total(items) }
                    | Express -> Done { n = total(items) + 500 }
            }
            """;

    /**
     * A fork above the guard, which the row goes through the false way and goes on from.
     *
     * <p>Its comparison comes out the false way in the run as the guard's does, and it is not what
     * stopped the row: the row went on past it. Held to it, the row would be sent the other way
     * round a fork that let it go on, and the guard that refused it would be what nothing was held
     * to.
     */
    private static final String A_FORK_ABOVE = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, earlier: Int, amount: Int) -> Done | Refused
                constructs Done

            let settle (kind, earlier, amount) = {
                let bonus = if earlier > 0 then 100 else 0
                guard amount > 0 else Refused
                match kind with
                    | Plain -> Done { n = amount + bonus }
                    | Express -> Done { n = amount + bonus + 500 }
            }
            """;

    /** The row about {@code kind} is held to the guard's comparison, and goes the same way round
     *  the fork above it as it did. */
    @Test
    void aRowIsHeldToTheGuardThatStoppedItAndNotToAForkAboveIt() {
        assertEquals("Plain, 0, 1", rowsOf(A_FORK_ABOVE).get("Plain at kind"));
    }

    private static final String TWO_AMOUNTS = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, a: Int, b: Int) -> Done | Refused
                constructs Done

            let settle (kind, a, b) = {
                guard CONDITION else Refused
                match kind with
                    | Plain -> Done { n = a + b }
                    | Express -> Done { n = a + b + 500 }
            }
            """;

    /** Either side of an {@code ||}, and one is enough: the row is moved at one position. */
    @Test
    void aGuardWithTwoWaysPastIsPassedByOne() {
        assertEquals("Plain, 1, 0",
                rowsOf(TWO_AMOUNTS.replace("CONDITION", "a > 0 || b > 0")).get("Plain at kind"));
    }

    /**
     * A row written against a value the module states keeps it, though the guard refuses it.
     *
     * <p>The value is one the author chose, and what it does to the body is what the row says about
     * it. So the row is looked past only from the value it was written against, and with that value
     * where it stands — a composed amount would get past the guard, and is not what is asked.
     */
    @Test
    void aRowKeepsTheValueTheModelStatesThoughItStopsAtTheGuard() {
        String stating = MODEL + """

                let noAmount: Int = 0
                """;
        assertEquals("Plain, noAmount", rowsOf(stating).get("Plain at kind"));
    }

    /**
     * And a field of it the row is not about stays where it stands, though moving it with the row's
     * own class written beside it would get past the guard.
     */
    @Test
    void aRowKeepsEveryFieldOfTheValueTheModelStatesThatItIsNotAbout() {
        String stating = """
                module example.settle

                data Plain
                data Express
                data Kind = Plain | Express

                data Claim = { kind: Kind, amount: Int }

                data Done = { n: Int }
                data Refused

                behavior settle : (claim: Claim) -> Done | Refused
                    constructs Done

                let settle (claim) = {
                    guard claim.amount > 0 else Refused
                    match claim.kind with
                        | Plain -> Done { n = claim.amount }
                        | Express -> Done { n = claim.amount + 500 }
                }

                let unpaid: Claim = Claim { kind = Plain, amount = 0 }
                """;
        assertEquals("Claim { ...unpaid, kind = Express }",
                rowsOf(stating).get("Express at claim.kind"));
    }

    /**
     * A value the module states for a parameter the row composes is not one the row keeps.
     *
     * <p>The author's row states both parameters, and the row for {@code Meal} is written against
     * it — but its list is composed, since no edit of the stated list makes an element a meal. What
     * stops it at the guard is then a value this compiler chose, and the row is held past it. The
     * row about {@code Express} writes the stated list and keeps it, short of the guard as the
     * author's own row is.
     */
    private static final String STATED_BESIDE_COMPOSED = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Amount = Int
                invariant value >= 0

            data People = Int
                invariant value >= 1

            data Common = { amount: Amount }
            data Travel = { ...Common }
            data Meal = { ...Common, people: People }
            data Cost = Travel | Meal

            data Item = { cost: Cost }

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, items: List<Item>) -> Done | Refused
                constructs Done

            let settle (kind, items) = {
                guard List.sum(List.map(i -> i.cost.amount.value, items)) > 0 else Refused
                match kind with
                    | Plain -> Done { n = 1 }
                    | Express -> Done { n = 2 }
            }

            let trip: List<Item> = [Item { cost = Travel { amount = Amount(0) } }]

            example settle
                | "nothing spent" : (Plain, trip) -> Refused
            """;

    @Test
    void aParameterTheRowComposesBesideAStatedValueIsHeldPastTheGuard() {
        Map<String, String> rows = rowsOf(STATED_BESIDE_COMPOSED);
        assertEquals("Plain, [Item { cost = Meal { amount = Amount(1), people = People(1) } }]",
                rows.get("Meal at items[*].cost"));
        assertEquals("Express, trip", rows.get("Express at kind"),
                "the row that writes the stated list keeps it");
    }

    /** A row taken past the guard carries nothing about one. */
    @Test
    void aRowTakenPastTheGuardSaysNothingOfIt() {
        Map<String, RepairShortfall> stops = stopsOf(MODEL);
        assertEquals(List.of(), stops.keySet().stream()
                        .filter(label -> label.endsWith(" at kind")).toList(),
                () -> "the rows about the kind went on: " + stops);
    }

    /**
     * The row about the class the guard refuses says why: the one way past it was looked for, and
     * a row in that class going that way is one position standing at two things.
     */
    @Test
    void aRowAboutTheClassTheGuardRefusesSaysWhatTheWayPastCameTo() {
        assertEquals(List.of("searched: ONE_POSITION_CANNOT_BE_BOTH"),
                waysOf(stopsOf(MODEL).get("amount: x <= 0 at amount")));
    }

    /**
     * A row kept at a value the module states says the way past would compose that value afresh,
     * and says it was not looked for — not that a search came to nothing.
     */
    @Test
    void aRowKeepingAStatedValueSaysTheWayPastWouldRewriteIt() {
        String stating = MODEL + """

                let noAmount: Int = 0
                """;
        assertEquals(List.of("not searchable: IT_WOULD_REWRITE_A_STATED_VALUE"),
                waysOf(stopsOf(stating).get("Plain at kind")));
    }

    /**
     * Each way in the order the body writes it, whatever each came to: a way no value of
     * {@code b} goes down, which no border offers a point for and what the comparison states holds
     * a row to all the same, is said where it stands, before or after the one the class closes.
     */
    private static final String TWO_WAYS = """
            module example.settle

            data Plain
            data Express
            data Kind = Plain | Express

            data Amount = Int
                invariant value >= 0 && value <= 9

            data Done = { n: Int }
            data Refused

            behavior settle : (kind: Kind, a: Int, b: Amount) -> Done | Refused
                constructs Done

            let settle (kind, a, b) = {
                guard CONDITION else Refused
                match kind with
                    | Plain -> Done { n = 1 }
                    | Express -> Done { n = 2 }
            }
            """;

    @Test
    void eachWayPastIsSaidInTheOrderTheBodyWritesIt() {
        assertEquals(List.of("searched: ONE_POSITION_CANNOT_BE_BOTH",
                        "searched: NO_VALUE_CAN_STAND_THERE"),
                waysOf(stopsOf(TWO_WAYS.replace("CONDITION", "a > 0 || b.value > 20"))
                        .get("a: x <= 0 at a")));
        assertEquals(List.of("searched: NO_VALUE_CAN_STAND_THERE",
                        "searched: ONE_POSITION_CANNOT_BE_BOTH"),
                waysOf(stopsOf(TWO_WAYS.replace("CONDITION", "b.value > 20 || a > 0"))
                        .get("a: x <= 0 at a")));
    }

    /**
     * A guard whose ways past the reading cannot write down is said as that, and never as a guard
     * no row goes past: the first is this compiler's and the second the model's.
     */
    @Test
    void aGuardWhoseWaysPastCannotBeReadSaysSo() {
        // The guard is one rule with a line at each of its relations, so it divides the amount;
        // a class between nought and four is one it refuses, and the way past it is either arm of
        // the choice, which is one of several things and no list of ways.
        RepairShortfall stop = stopsOf(MODEL.replace("guard amount > 0",
                "guard (if amount > 0 then amount else 0 - amount) > 4"))
                .get("amount: 0 < x <= 4 at amount");
        assertTrue(stop != null && stop.came() instanceof RepairShortfall.AtTheGuard.WaysNotRead,
                () -> "the ways past the guard were not read, which is what is said: " + stop);
    }

    /** A stop says which requirement the looking was done for, which is the class its row is. */
    @Test
    void aStopSaysWhichRequirementItWasLookedFor() {
        RepairShortfall stop = stopsOf(MODEL).get("amount: x <= 0 at amount");
        assertNotNull(stop, "the row about the refused class stops at the guard");
        List<String> labels = new ArrayList<>();
        stop.soughtFor().forEach(purpose -> labels.addAll(purpose.labels()));
        assertEquals(List.of("amount: x <= 0 at amount"), labels);
    }

    /**
     * A guard on how many elements a filter keeps, against nought, ahead of a guard on {@code n}.
     *
     * <p>The comparison draws no line of its own: what it states is some element meeting the
     * closure, whose line it is. So no border offers a point that gets a row past it, and what
     * holds a row to it is what the comparison states.
     */
    private static final String COUNTED = """
            module example.settle

            data No

            behavior settle : (xs: List<Int>, ys: List<Int>, n: Int) -> Bool | No

            let settle (xs, ys, n) = {
                guard CONDITION else No
                guard n > 0 else No
                true
            }
            """;

    private static final String SOME_X = "List.length(List.filter(x -> x > 0, xs))";

    private static final String SOME_Y = "List.length(List.filter(y -> y > 0, ys))";

    /** The row for {@code n} at nought is held to some element of {@code xs} above nought. */
    @Test
    void aRowGoesOnPastACountOfWhatAFilterKeepsAgainstNought() {
        assertEquals("[1], [], 0",
                rowsOf(COUNTED.replace("CONDITION", SOME_X + " >= 1")).get("n: x <= 0 at n"));
    }

    /** The same with the count named first, which says nothing different. */
    @Test
    void aRowGoesOnPastACountNamedFirst() {
        assertEquals("[1], [], 0", rowsOf(COUNTED.replace("guard CONDITION",
                "let c = " + SOME_X + "\n    guard c >= 1")).get("n: x <= 0 at n"));
    }

    /**
     * The same said as a list the filter keeps not being empty. A run through the guard is
     * recorded at the comparison the library's {@code isEmpty} is written as, and that is where
     * the application answers, so it is seen as the application's answer — which is what the
     * guard's condition is read as.
     */
    @Test
    void aRowGoesOnPastWhatAFilterKeepsNotBeingEmpty() {
        assertEquals("[1], [], 0", rowsOf(COUNTED.replace("CONDITION",
                "Bool.not(List.isEmpty(List.filter(x -> x > 0, xs)))")).get("n: x <= 0 at n"));
    }

    /** Either count, written as two comparisons: each is a way past of its own. */
    @Test
    void aRowGoesOnPastEitherOfTwoCounts() {
        assertEquals("[1], [0], 0", rowsOf(COUNTED.replace("CONDITION",
                SOME_X + " >= 1 || " + SOME_Y + " >= 1")).get("n: x <= 0 at n"));
    }

    /**
     * Either count, written as their sum: one comparison stating one of two things, and a row is
     * held to one of them.
     */
    @Test
    void aRowGoesOnPastASumOfCountsAlongOneOfItsWays() {
        Map<String, String> rows = rowsOf(COUNTED.replace("CONDITION",
                SOME_X + " + " + SOME_Y + " >= 1"));
        assertEquals("[1], [0], 0", rows.get("n: x <= 0 at n"));
        // A row about the elements of `ys` that are not above nought is held to the other way.
        assertEquals("[1], [0], 1", rows.get("ys[*]: x <= 0 at ys[*]"));
    }

    /**
     * Past a guard on the sum and a second guard, for a class of a position read after both: the
     * row taken past the second is still past the first.
     */
    @Test
    void aRowHeldPastALaterGuardKeepsTheWayItTookPastAnEarlierOne() {
        String source = """
                module example.settle

                data No

                behavior settle : (xs: List<Int>, ys: List<Int>, n: Int, m: Int) -> Bool | No

                let settle (xs, ys, n, m) = {
                    guard SUM >= 1 else No
                    guard n > 0 else No
                    guard m > 0 else No
                    true
                }
                """.replace("SUM", SOME_X + " + " + SOME_Y);
        assertEquals("[1], [0], 1, 0", rowsOf(source).get("m: x <= 0 at m"));
    }

    /**
     * A way of holding a row to the sum that would write afresh a list the module states is left,
     * and the other way is taken.
     */
    @Test
    void aWayThatWouldRewriteAStatedValueLeavesTheOtherWay() {
        String source = COUNTED.replace("CONDITION", SOME_X + " + "
                        + "List.length(List.filter(y -> y.value > 0, ys)) >= 1")
                .replace("ys: List<Int>", "ys: List<Count>")
                .replace("data No", "data No\n\ndata Count = Int")
                .replace("let settle (xs, ys, n) = {", "let none: List<Int> = [0]\n\n"
                        + "let settle (xs, ys, n) = {");
        // The row keeps the list the module states for `xs`, and goes past along `ys`.
        assertEquals("none, [Count(1)], 0", rowsOf(source).get("n: x <= 0 at n"));
    }

    /**
     * A guard on which case a value is, ahead of a guard on {@code n}.
     *
     * <p>Which case a value is has no order and no border, so what holds a row to it is what the
     * comparison states: a case of the value, which a row is written with. Beside a demand on a
     * container in one condition, the two are one way and the row is held to both.
     */
    private static final String CASED = """
            module example.settle

            data No
            data Plain
            data Express
            data Kind = Plain | Express

            behavior settle : (kind: Kind, xs: List<Int>, n: Int) -> Bool | No

            let settle (kind, xs, n) = {
                guard CONDITION else No
                guard n > 0 else No
                true
            }
            """;

    @Test
    void aRowGoesOnPastAGuardOnWhichCaseAValueIs() {
        assertEquals("Express, [], 0",
                rowsOf(CASED.replace("CONDITION", "kind == Express")).get("n: x <= 0 at n"));
        assertEquals("Express, [1], 0", rowsOf(CASED.replace("CONDITION",
                "kind == Express && List.any(x -> x > 0, xs)")).get("n: x <= 0 at n"));
    }

    /** Past the guard every run goes deeper than one may, so rows were put forward there and none of
     *  them answered. */
    @Test
    void aWayPastWhoseRowsRanOutIsNotSaidToHaveOfferedNone() {
        RepairShortfall stop = stopsOf("""
                module example.settle

                data No
                data Plain
                data Express
                data Kind = Plain | Express

                partial let deeper (n: Int): Int = 1 + deeper(n)

                behavior settle : (kind: Kind, n: Int) -> Int | No

                let settle (kind, n) = {
                    guard n > 0 else No
                    match kind with
                        | Plain -> deeper(n)
                        | Express -> deeper(n)
                }
                """).get("Plain at kind");

        assertEquals(List.of("searched: NO_CERTIFIED_WITNESS"), waysOf(stop));
    }

    /** What each way past the guard came to, in a word apiece. */
    private static List<String> waysOf(RepairShortfall stop) {
        assertTrue(stop != null && stop.came() instanceof RepairShortfall.AtTheGuard.NoWayPast,
                () -> "the row stops at the guard with every way past it looked at: " + stop);
        List<String> out = new ArrayList<>();
        for (RepairShortfall.WayPast way
                : ((RepairShortfall.AtTheGuard.NoWayPast) stop.came()).ways()) {
            out.add(switch (way) {
                case RepairShortfall.WayPast.Searched(List<CameToNothing> came) ->
                        "searched: " + reasons(came);
                case RepairShortfall.WayPast.CutShort(List<CameToNothing> came,
                        Set<CompositionBudget> figures) ->
                        "cut short at " + inOrder(figures) + ": " + reasons(came);
                case RepairShortfall.WayPast.NotSearchable(Set<RepairShortfall.Barrier> why,
                        Set<CompositionBudget> figures) -> "not searchable: " + inOrder(why)
                        + (figures.isEmpty() ? "" : " beside " + inOrder(figures));
            });
        }
        return out;
    }

    /** {@code these}, in the order they are declared in. */
    private static <E extends Enum<E>> String inOrder(Set<E> these) {
        return String.join(", ", these.stream().sorted().map(String::valueOf).toList());
    }

    /** Each word what a way's searches came to, joined in order. */
    private static String reasons(List<CameToNothing> came) {
        return String.join(" / ", came.stream().map(each -> String.valueOf(each.why().reason())).toList());
    }

    /** Why each row stops where it does, by its label, for the rows that stop at a guard. */
    private static Map<String, RepairShortfall> stopsOf(String source) {
        Map<String, RepairShortfall> out = new LinkedHashMap<>();
        for (FillResult.Offer offer : generated(source).offers()) {
            for (Generator.Purpose purpose : offer.row().purposes()) {
                if (purpose instanceof Generator.Purpose.ForAClass forAClass
                        && offer.stop() != null) {
                    out.put(forAClass.label(), offer.stop());
                }
            }
        }
        return out;
    }

    private static FillResult generated(String source) {
        Compilation compilation = ACompiledModel.measured(source, Adequacy.Asked.fullReport());
        Map<String, Adequacy.Filling> all = Adequacy.generatedOf(compilation.db(), "example.settle");
        assertNotNull(all, "the model under test compiles");
        return all.get("settle").composed();
    }

    /** What each row is for, by its label, and what it writes. */
    private static Map<String, String> rowsOf(String source) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Generator.GeneratedRow row : generated(source).rows()) {
            String written = String.join(", ", row.inputs().stream().map(i -> i.text()).toList());
            for (Generator.Purpose purpose : row.purposes()) {
                if (purpose instanceof Generator.Purpose.ForAClass forAClass) {
                    out.put(forAClass.label(), written);
                }
            }
        }
        return out;
    }
}
