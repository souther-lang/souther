package souther.compiler.partition;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.diag.Located;
import souther.compiler.query.Adequacy;
import souther.compiler.query.BorderAssessment;
import souther.compiler.query.Compilation;
import souther.compiler.query.ItemAssessment;
import souther.compiler.query.RowObservation;
import souther.compiler.source.SourceId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A point of a border drawn on a total has a row composed for it, and the row comes to the total.
 *
 * <p>Every such point used to be reported as one nothing composed a row for, whichever way the total
 * was written and however plainly an author could write the row by hand. What a search hands back is
 * a value at a location, and the total of a run is answered by none — so the whole of what was
 * missing was somewhere to put the answer, and the answer is the container the values come from.
 *
 * <p><b>Three claims, and the third is what makes the first worth having.</b> A row is composed; the
 * model holds it; and the point it was composed for is met once it is in. A row that carries the
 * total and breaks a rule the elements are under is refused by the compiler that reads it back, and
 * one that carries the wrong total meets no point — both would leave a report saying an edge is
 * writable where nobody can write it.
 *
 * <p>The shapes here are the ones the two halves of the question take. A total of a list at a
 * position adds up what the list holds; a total over a run adds up a path inside each element; and
 * the elements have rules of their own, which is what makes the count of them something to choose
 * rather than one element carrying the whole of it.
 */
class ARowIsComposedForAPointOnATotalTest {

    private static final String MODULE = "example.totals";

    private static final String MODEL = """
            module example.totals

            data Amount = Int
                invariant value >= 0

            data Small = Int
                invariant value >= 0
                invariant value <= 10

            data Money = Decimal
                invariant value > 0m

            data NotFour = Int
                invariant value >= 0
                invariant value <= 10
                invariant value /= 4

            data Item = { amount: Amount }
            data Capped = { small: Small }

            data Ledger = { lines: List<Item> }
                invariant List.length(lines) >= 2

            data Pair = { xs: List<NotFour> }

            data Awkward = Int
                invariant value >= 0
                invariant value <= 10
                invariant value /= 3
                invariant value /= 4
                invariant value /= 7

            data Two = { xs: List<Awkward> }
                invariant List.length(xs) == 2

            data Three = { ns: List<Int> }
                invariant List.length(ns) == 3

            data Yes
            data No
            data Verdict = Yes | No

            behavior overABareList : (ns: List<Int>) -> Verdict
            let overABareList (ns) =
                if List.sum(ns) >= 100000 then Yes else No

            behavior overAProjection : (lines: List<Item>) -> Verdict
            let overAProjection (lines) =
                if List.sum(List.map(line -> line.amount.value, lines)) >= 100000
                    then Yes else No

            behavior needingSeveral : (ls: List<Capped>) -> Verdict
            let needingSeveral (ls) =
                if total(ls) >= 100 then Yes else No

            let total (ls: List<Capped>): Int =
                List.sum(List.map(l -> l.small.value, ls))

            behavior overADenseRunHeldAwayFromNought : (ds: List<Money>) -> Verdict
            let overADenseRunHeldAwayFromNought (ds) =
                if List.sum(List.map(d -> d.value, ds)) >= 0.5m then Yes else No

            behavior aContainerTheRecordCounts : (l: Ledger) -> Verdict
            let aContainerTheRecordCounts (l) =
                if List.sum(List.map(i -> i.amount.value, l.lines)) >= 100000 then Yes else No

            behavior aTotalBelowWhereItsElementsStart : (ns: List<Int>) -> Verdict
            let aTotalBelowWhereItsElementsStart (ns) =
                if List.sum(ns) >= (0 - 1) then Yes else No

            behavior aTotalTheOneSidedSplitCannotReach : (p: Pair) -> Verdict
            let aTotalTheOneSidedSplitCannotReach (p) =
                if List.sum(List.map(x -> x.value, p.xs)) >= 4 then Yes else No

            behavior overTheFirstTwo : (ns: List<Int>) -> Verdict
            let overTheFirstTwo (ns) =
                if List.sum(List.take(2, ns)) >= 5 then Yes else No

            behavior fromTheSecondOn : (ns: List<Int>) -> Verdict
            let fromTheSecondOn (ns) =
                if List.sum(List.drop(1, ns)) >= 5 then Yes else No

            behavior overTheLastTwo : (ns: List<Int>) -> Verdict
            let overTheLastTwo (ns) =
                if List.sum(List.take(2, List.reverse(ns))) >= 5 then Yes else No

            behavior overTheLastTwoOfThree : (t: Three) -> Verdict
            let overTheLastTwoOfThree (t) =
                if List.sum(List.take(2, List.reverse(t.ns))) >= 5 then Yes else No

            behavior overEveryOtherPosition : (ns: List<Int>) -> Verdict
            let overEveryOtherPosition (ns) =
                if List.sum(List.mapIndexed((i, n) -> if Int.floorMod(i, 2) == 0 then n else 0,
                        ns)) >= 5 then Yes else No

            behavior overTheFirstTwoWorkedOut : (lines: List<Item>) -> Verdict
            let overTheFirstTwoWorkedOut (lines) =
                if List.sum(List.take(2, List.map(line -> 2 * line.amount.value + 1, lines)))
                        >= 11 then Yes else No

            behavior noShapeOfferedReachesIt : (t: Two) -> Verdict
            let noShapeOfferedReachesIt (t) =
                if List.sum(List.map(x -> x.value, t.xs)) >= 7 then Yes else No
            """;

    private static final List<String> ON_A_TOTAL =
            List.of("overABareList", "overAProjection", "needingSeveral",
                    "overADenseRunHeldAwayFromNought", "aContainerTheRecordCounts",
                    "aTotalBelowWhereItsElementsStart", "aTotalTheOneSidedSplitCannotReach",
                    "overTheFirstTwo", "fromTheSecondOn", "overTheLastTwo",
                    "overTheLastTwoOfThree", "overEveryOtherPosition",
                    "overTheFirstTwoWorkedOut");

    private static final Pattern DECLARES = Pattern.compile("(?m)^data (\\w+)");

    /**
     * The model cut to one behavior each: that behavior with whatever it defines beside it, and the
     * declarations it is written with.
     *
     * <p>A row is composed for one behavior and read back against that behavior, so measuring the
     * others beside it, or compiling the data only they are over, is work no claim here is about,
     * once for every row.
     */
    private static final Map<String, String> ALONE = aloneByBehavior();

    private static Map<String, String> aloneByBehavior() {
        String[] parts = MODEL.split("(?=\\nbehavior )");
        Map<String, String> out = new LinkedHashMap<>();
        for (int at = 1; at < parts.length; at++) {
            String part = parts[at];
            int colon = part.indexOf(" :");
            if (colon > 0) {
                out.put(part.substring("\nbehavior ".length(), colon),
                        writtenWith(parts[0].split("\n\n"), part));
            }
        }
        return out;
    }

    /** {@code behavior} under the module's name and the blocks of {@code declared} it names, or one
     *  of those names in turn. A block is declared before the ones that name it. */
    private static String writtenWith(String[] declared, String behavior) {
        String out = behavior;
        for (int at = declared.length - 1; at > 0; at--) {
            String below = out;
            if (DECLARES.matcher(declared[at]).results().anyMatch(each ->
                    Pattern.compile("\\b" + each.group(1) + "\\b").matcher(below).find())) {
                out = "\n" + declared[at] + "\n" + out;
            }
        }
        return declared[0] + "\n" + out;
    }

    /**
     * Every point of a line drawn on a total has one, whatever makes the total hard to reach.
     *
     * <p>Elements capped below the line need several of them; a record that counts its container
     * fixes how many; a total under where an unbounded or a dense element starts is reached by
     * moving down; a value the elements may not take rules out putting the whole on one; and a
     * total of the elements kept by position is carried where those stand.
     */
    @Test
    void everyPointOnATotalHasARowComposedForIt() {
        Map<String, List<String>> without = new LinkedHashMap<>();
        for (String behavior : ON_A_TOTAL) {
            List<String> owed = new ArrayList<>();
            assertTrue(lines(ALONE.get(behavior), behavior).stream()
                            .anyMatch(border -> border.label().contains("List.sum")),
                    () -> behavior + " draws a line on a total");
            forEachPoint(behavior, (point, item) -> {
                // A point nothing owes is not one this composes for. An order with no value beside
                // the one a line is drawn at owes no point off it, which is the order's answer and
                // was the order's answer before any of this.
                if (item instanceof ItemAssessment.Owed one
                        && one.searches().rowToOffer().isEmpty()) {
                    owed.add(point);
                }
            });
            if (!owed.isEmpty()) {
                without.put(behavior, owed);
            }
        }

        assertEquals(Map.of(), without,
                "a point on a total is a point a row can be composed for, whichever way the total"
                        + " is written");
    }

    /** And what is composed is a row the model holds. */
    @Test
    void everyRowComposedIsOneTheModelHolds() {
        Map<String, List<String>> refused = new LinkedHashMap<>();
        forEachComposedRow((behavior, point, row) -> {
            List<String> said = codesOf(ALONE.get(behavior) + example(behavior, point, row));
            if (!said.isEmpty()) {
                refused.put(point + " -> " + row, said);
            }
        });

        assertEquals(Map.of(), refused,
                "the elements are composed under their own rules, so the row is one the module's own"
                        + " decoder takes");
    }

    /** And it stands at the point it was composed for, which is the total coming out right. */
    @Test
    void everyRowComposedStandsAtThePointItWasComposedFor() {
        List<String> missed = new ArrayList<>();
        forEachComposedRow((behavior, point, row) -> {
            if (!met(ALONE.get(behavior) + example(behavior, point, row), behavior, point)) {
                missed.add(point + " -> " + row);
            }
        });

        assertEquals(List.of(), missed,
                "a container built to come to a total reads back as that total, which is the one"
                        + " promise every realization here is under");
    }

    /**
     * Where none of the shapes offered is a row, the point is left owed and said to be unfinished.
     *
     * <p>Every element of {@code Two} may be nought to ten and may not be three, four or seven, and
     * the two of them are asked to come to seven. Neither shape this offers is a row — the whole of
     * it on one element is a seven, and half each is a three and a four — and {@code [2, 5]} is one,
     * which an author writes as readily as any other.
     *
     * <p><b>So what is said is that the search stopped, and not that every row was refused.</b> The
     * second is the sentence a reader may act on (ADR-0091), and a walk that made two of the many
     * decompositions has established nothing of the kind. This is the one place the difference is
     * visible from outside: the counts here are fixed at two, so no budget over counts is what
     * leaves something unmade.
     */
    @Test
    void whereNoShapeOfferedIsARowTheSearchSaysItStopped() {
        List<String> said = new ArrayList<>();
        List<Object> budgets = new ArrayList<>();
        for (BorderAssessment border : lines(ALONE.get("noShapeOfferedReachesIt"),
                "noShapeOfferedReachesIt")) {
            if (!border.label().contains("List.sum")) {
                continue;
            }
            ItemAssessment at = border.at(PointRole.ON);
            if (at instanceof ItemAssessment.Owed owed
                    && owed.searches().only() instanceof ItemAssessment.Attempt.Unexhausted some) {
                said.add(some.why().reason().toString());
                budgets.add(some.notAllOf().written());
            }
        }

        assertEquals(List.of("THE_SEARCH_LEFT_SOMETHING_UNTRIED"), said,
                "two of the ways it may be spread were made and the rest were not, so what a reader"
                        + " is told is that this did not look at everything");
        assertEquals(List.of(List.of(CompositionRepertoire.WAYS_A_TOTAL_IS_SPREAD)), budgets,
                "and what it writes some of, which is the half of the answer that says what would"
                        + " have to give for the point to be settled — and it is not a number");
        assertEquals(List.of(), codesOf(ALONE.get("noShapeOfferedReachesIt")
                        + "\nexample noShapeOfferedReachesIt\n"
                        + "    | (Two { xs = [Awkward(2), Awkward(5)] }) -> Yes\n"),
                "and the row an author writes for it is one the model holds, which is why the other"
                        + " sentence would have been a lie");
    }

    /** What each claim is applied to: the behavior, one of its points, and the row composed at it. */
    private interface OfAComposedRow {
        void check(String behavior, String point, String row);
    }

    private static void forEachComposedRow(OfAComposedRow held) {
        for (String behavior : ON_A_TOTAL) {
            forEachPoint(behavior, (point, item) -> {
                if (item instanceof ItemAssessment.Owed owed
                        && owed.searches().only() instanceof ItemAssessment.Attempt.Built built) {
                    held.check(behavior, point, written(built.row()));
                }
            });
        }
    }

    /**
     * Every point of every line drawn on a total, and of no other line.
     *
     * <p>The rules the elements are under draw lines of their own — a floor on an amount is a border
     * at that amount — and those are somebody else's points. Walked as well, this would be asking
     * for a row at a point the rules exclude and reading the exclusion as this having composed
     * none.
     */
    private static void forEachPoint(String behavior,
                                     java.util.function.BiConsumer<String, ItemAssessment> at) {
        for (BorderAssessment border : lines(ALONE.get(behavior), behavior)) {
            if (border.label().contains("List.sum")) {
                border.items().forEach(
                        (role, item) -> at.accept(
                                border.label() + " " + border.border().named(role), item));
            }
        }
    }

    /** A composed row's inputs, as an example line writes them. */
    private static String written(Generator.GeneratedRow row) {
        return "(" + String.join(", ",
                row.inputs().stream().map(FixtureTemplate::text).toList()) + ")";
    }

    private static String example(String behavior, String point, String row) {
        return "\nexample " + behavior + "\n    | " + row + " -> " + answerAt(point) + "\n";
    }

    /** What every behavior here answers at a point: the comparison holds on the line and inside it,
     *  and does not on the first value off it and outside it. */
    private static String answerAt(String point) {
        return point.endsWith(" ON") || point.endsWith(" IN") ? "Yes" : "No";
    }

    /** Whether the point is met, read off the item rather than out of a report's text. */
    private static boolean met(String source, String behavior, String point) {
        for (BorderAssessment border : lines(ran(source), behavior)) {
            for (Map.Entry<DomainPoint, ItemAssessment> each : border.items().entrySet()) {
                // Named by the line and the role together, so a point of the element's own
                // border is not read as the total's.

                if (point.equals(border.label() + " "
                        + border.border().named(each.getKey()))) {
                    return each.getValue() instanceof ItemAssessment.Owed owed
                            && owed.hasRowWitness();
                }
            }
        }
        return false;
    }

    /** What the compiler says about a model. */
    private static List<String> codesOf(String source) {
        Compilation compilation = ran(source);
        List<String> said = new ArrayList<>();
        for (Map.Entry<SourceId, List<Located>> each : compilation.diagnostics().entrySet()) {
            for (Located found : each.getValue()) {
                said.add(found.diagnostic().code());
            }
        }
        return said;
    }

    /** The lines of a behavior, with a row composed for each point of them. */
    private static List<BorderAssessment> lines(String source, String behavior) {
        return lines(composed(source), behavior);
    }

    /** The lines of a behavior as {@code compilation} was asked to read them. */
    private static List<BorderAssessment> lines(Compilation compilation, String behavior) {
        Map<String, List<BorderAssessment>> read = Adequacy.readingsOf(compilation.db(), MODULE);
        assertNotNull(read, "the model under test compiles");
        List<BorderAssessment> lines = read.get(behavior);
        assertNotNull(lines, () -> behavior + " was measured");
        return lines;
    }

    /** What each model measured here answered, which is the model's and not the asking's. */
    private static final ACompiledModel.Shared SHARED = new ACompiledModel.Shared();

    @AfterAll
    static void released() {
        SHARED.release();
    }

    /**
     * A model with a row composed at its lines, and the same answers wherever it is asked for
     * again.
     *
     * <p>The claims here walk every point of every line and read a model back for each, so the same
     * few sources are asked for many times over. A measure is settled once and read from then on:
     * what is answered does not depend on who asked, and a compile of the whole model per reading
     * is the same answer worked out again.
     */
    private static Compilation composed(String source) {
        return SHARED.compiles("composed " + source, () -> {
            Compilation compilation = Compilation.ofSource(source, "Main");
            compilation.measure(Adequacy.Asked.fullReport());
            return compilation;
        });
    }

    /** A model whose example is run and seen at the points it hits, with nothing composed for the
     *  points it does not. */
    private static Compilation ran(String source) {
        return SHARED.compiles("ran " + source, () -> {
            Compilation compilation = Compilation.ofSource(source, "Main");
            compilation.observe(RowObservation.RECORD_ARMS);
            return compilation;
        });
    }
}
