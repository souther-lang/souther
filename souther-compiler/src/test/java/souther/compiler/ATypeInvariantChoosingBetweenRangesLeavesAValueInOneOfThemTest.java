package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.Located;
import souther.compiler.diag.SourceRendering;
import souther.compiler.partition.CompositionBudget;
import souther.compiler.partition.NotOwedReason;
import souther.compiler.partition.PointRole;
import souther.compiler.query.Adequacy;
import souther.compiler.query.BorderAssessment;
import souther.compiler.query.Compilation;
import souther.compiler.query.ItemAssessment;
import souther.compiler.report.GeneratedRows;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A type invariant that chooses between two ranges leaves its position the two ranges, and a value
 * chosen for the position is one of them.
 *
 * <p>Ranges far from where a value is usually chosen, so a row exists only where the choice reached
 * whoever chooses: zero for a number, and the day the rows are written on for a date, both fall in
 * the gap.
 */
class ATypeInvariantChoosingBetweenRangesLeavesAValueInOneOfThemTest {

    private static final String BESIDE_ANOTHER_INPUT = """
            behavior f : (u: U, n: Int) -> Bool
            let f (u, n) = if n >= 3 then true else false
            """;

    private static String model(String type, String invariant, String behavior) {
        return """
                module example.gap

                data U = TYPE
                    invariant RULE

                """.replace("TYPE", type).replace("RULE", invariant) + behavior;
    }

    private static String blockFor(String type, String invariant, String behavior) {
        Compilation compilation = Compilation.ofSource(model(type, invariant, behavior), "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        compilation.answerEverything();
        return GeneratedRows.of(compilation, "example.gap", "f",
                SourceRendering.namedByIdentity(compilation.texts())).textInEnglish();
    }

    private static List<String> codesFor(List<String> refusedWith, String type, String invariant) {
        Compilation compilation = ACompiledModel.refusedWith(refusedWith,
                Compilation.ofSource(model(type, invariant, BESIDE_ANOTHER_INPUT), "Main"));
        return compilation.diagnostics().values().stream()
                .flatMap(List::stream)
                .map(Located::diagnostic)
                .map(diagnostic -> diagnostic.code())
                .toList();
    }

    @Test
    void aNumberGetsARowForEveryClassOfTheOtherPosition() {
        String block = blockFor("Int", "value > 100 || value < 0", BESIDE_ANOTHER_INPUT);

        assertFalse(block.contains("no row for"), block);
        assertTrue(block.contains("n: x < 3 at n"), block);
        assertTrue(block.contains("n: 3 <= x at n"), block);
    }

    @Test
    void aDateGetsARowForEveryClassOfTheOtherPosition() {
        String block = blockFor("Date",
                "value > Date(\"2300-01-01\") || value < Date(\"1900-01-01\")",
                BESIDE_ANOTHER_INPUT);

        assertFalse(block.contains("no row for"), block);
        assertTrue(block.contains("n: x < 3 at n"), block);
        assertTrue(block.contains("n: 3 <= x at n"), block);
    }

    /**
     * A body that draws its line in the gap gets a row on each side of it, each the value of the
     * run on that side nearest the line: the values beside the line are the gap's, and neither is a
     * value of the type — which is said of the points at the line, and not that their values were
     * refused.
     */
    @Test
    void aBodyDrawingItsLineInTheGapGetsARowInEachRun() {
        Compilation compilation = measured(model("Int", "value > 100 || value < 0", """
                behavior f : (u: U) -> Bool
                let f (u) = if u.value > 50 then true else false
                """));
        String block = blockOf(compilation);

        assertTrue(block.contains("(U(-1))"), block);
        assertTrue(block.contains("(U(101))"), block);
        List<BorderAssessment> lines =
                Adequacy.boundariesOf(compilation.db(), "example.gap").get("f");
        assertEquals(1, lines.size());
        for (PointRole beside : List.of(PointRole.ON, PointRole.OFF)) {
            assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                    lines.getFirst().at(beside));
        }
    }

    private static Compilation measured(String model) {
        return ACompiledModel.measured(model, Adequacy.Asked.fullReport());
    }

    private static String blockOf(String model) {
        return blockOf(measured(model));
    }

    private static String blockOf(Compilation compilation) {
        return GeneratedRows.of(compilation, "example.gap", "f",
                SourceRendering.namedByIdentity(compilation.texts())).textInEnglish();
    }

    /** The lines the declarations of {@code compilation} draw, and the points no value stands
     *  at. */
    private static Adequacy.DeclaredBoundaries declaredIn(Compilation compilation) {
        return compilation.db().ask(new Adequacy.DeclaredBorders("example.gap")).value();
    }

    /** The points shown to have no value, each by its place on its line. */
    private static List<PointRole> withNoValue(Adequacy.DeclaredBoundaries declared) {
        return declared.excluded().stream()
                .filter(each -> each.point().reason() == NotOwedReason.NO_VALUE_CAN_STAND_THERE)
                .map(Adequacy.DeclaredExclusion::role).sorted().toList();
    }

    /** A choice of ranges above a sum whose case {@code A} states {@code CASE} of the shared
     *  field, read by a behavior that owes nothing but the lines the declarations draw. */
    private static final String ABOVE_A_SUM = """
            module example.gap

            data Paging = { limit: Int }
            data A = { ...Paging, x: Int }
                invariant own = CASE
            data B = { ...Paging, y: Int }
            data Q = A | B

            data Holder = { q: Q }
                invariant apart = q.limit > 100 || q.limit < 0

            behavior f : (h: Holder) -> Bool
            let f (h) = true
            """;

    /**
     * A case whose own rule leaves one of the runs above is written in that run, and the line its
     * rule draws in the gap is one no value stands at — not one whose values were refused, which
     * is what choosing between the ends around both runs came to.
     */
    @Test
    void aCaseLeavingOneOfTheRunsAboveIsWrittenInThatRun() {
        Compilation compilation = measured(ABOVE_A_SUM.replace("CASE", "limit >= 0"));
        String block = blockOf(compilation);

        assertTrue(block.contains("A { limit = 101"), block);
        assertEquals(List.of(PointRole.ON, PointRole.OFF, PointRole.OUT),
                withNoValue(declaredIn(compilation)));
    }

    /**
     * A case whose own rule leaves neither run is one no value of the field stands in, which is
     * said of every line its rule draws — and not the range its rule states, offered again.
     */
    @Test
    void aCaseLeavingNeitherRunAboveHoldsNoValueAtItsLines() {
        Adequacy.DeclaredBoundaries declared = declaredIn(measured(
                ABOVE_A_SUM.replace("CASE", "limit >= 0 && limit <= 100")));

        assertEquals(List.of(), declared.owed());
        assertEquals(List.of(PointRole.ON, PointRole.ON, PointRole.OFF, PointRole.OFF,
                PointRole.IN, PointRole.IN, PointRole.OUT, PointRole.OUT), withNoValue(declared));
    }

    /**
     * A value a rule singles out leaves the two runs either side of it, and every position with
     * such a hole is written in one of them — so a record of many of them is one row, and not a
     * search through every pairing of the values beside each hole.
     */
    @Test
    void positionsEachWithAHoleAreWrittenBesideTheirHoles() {
        StringBuilder fields = new StringBuilder("    { a1: Int\n");
        StringBuilder rule = new StringBuilder("a1 /= 0");
        for (int i = 2; i <= 11; i++) {
            fields.append("    , a").append(i).append(": Int\n");
            rule.append(" && a").append(i).append(" /= 0");
        }
        String block = blockOf("""
                module example.gap

                data R =
                FIELDS    }
                    invariant rule = RULE

                data Ok

                behavior f : (r: R, flag: Bool) -> Ok

                let f (r, flag) = if flag then Ok else Ok
                """.replace("FIELDS", fields.toString()).replace("RULE", rule.toString()));

        assertTrue(block.contains("a11 = 1"), block);
        assertFalse(block.contains("no row for"), block);
    }

    /**
     * A rule of the value above a sum about a field its cases share holds a value of the sum built
     * for a row that decides nothing under it — the value is planned under a case, and its field is
     * held to that rule as well as to the case's own.
     */
    @Test
    void aRuleAboveASumHoldsTheCaseAValueIsBuiltAs() {
        String block = blockOf(ABOVE_A_SUM.replace("CASE", "limit >= 0")
                .replace("q.limit > 100 || q.limit < 0", "q.limit > 100")
                .replace("behavior f : (h: Holder) -> Bool", "behavior f : (h: Holder, n: Int) -> Bool")
                .replace("let f (h) = true", "let f (h, n) = if n >= 3 then true else false"));

        assertTrue(block.contains("fills ON point"), block);
        assertTrue(block.contains("A { limit = 101"), block);
        assertFalse(block.contains("no row for"), block);
    }

    /**
     * And so does a value of the sum built whole, as the elements of a list beside the first are:
     * the case is built field by field, each field held to the rule above as well.
     */
    @Test
    void aRuleAboveASumHoldsTheCaseOfAnElementBuiltWhole() {
        String block = blockOf(ABOVE_A_SUM.replace("CASE", "limit >= 0")
                .replace("q.limit > 100 || q.limit < 0", "q.limit > 100")
                .replace("behavior f : (h: Holder) -> Bool", """
                        data Holders = List<Holder>
                            invariant nonEmpty = List.length(value) >= 1

                        behavior f : (hs: Holders, n: Int) -> Bool""")
                .replace("let f (h) = true", "let f (hs, n) = if n >= 3 then true else false"));

        assertFalse(block.contains("no row for"), block);
    }

    /** The same of a record inside a record built whole: a rule naming the inner record's field
     *  holds it there. */
    @Test
    void aRuleNamingAFieldOfAnInnerRecordHoldsItWhenTheOuterIsBuiltWhole() {
        String block = blockOf("""
                module example.gap

                data Paging = { limit: Int }
                    invariant own = limit >= 0
                data Holder = { p: Paging }
                    invariant above = p.limit > 100
                data Holders = List<Holder>
                    invariant nonEmpty = List.length(value) >= 1

                behavior f : (hs: Holders, n: Int) -> Bool
                let f (hs, n) = if n >= 3 then true else false
                """);

        assertFalse(block.contains("no row for"), block);
    }

    /** A record behind a name that wraps it, with a rule of its own, built for a rule above. */
    private static final String WRAPPED_RECORD = """
            module example.gap

            data Paging = { limit: Int }
                invariant own = limit >= 0
            data Wrapped = Paging
                invariant wrapped = value.limit <= 500
            data Holder = { p: Wrapped }
                invariant above = p.value.limit > 100
            data Holders = List<Holder>
                invariant nonEmpty = List.length(value) >= 1

            behavior f : (hs: Holders, n: Int) -> Bool
            let f (hs, n) = if n >= 3 then true else false
            """;

    /**
     * A record behind a name that wraps it is built as that name, held to the name's rules and
     * the rule above as well as to its own, wherever it is built whole.
     */
    @Test
    void aWrappedRecordBuiltForARuleAboveWearsItsNameAndHoldsItsRules() {
        String block = blockOf(WRAPPED_RECORD);

        assertTrue(block.contains("Wrapped(Paging { limit = 101 })"), block);
        assertFalse(block.contains("no row for"), block);
    }

    /** A sum behind a name that wraps it, its cases sharing the field a rule above names. */
    private static final String WRAPPED_SUM = """
            module example.gap

            data Paging = { limit: Int }
            data A = { ...Paging, x: Int }
                invariant own = limit >= 0
            data B = { ...Paging, y: Int }
            data Q = A | B
            data Wrapped = Q
            data Holder = { q: Wrapped }
                invariant above = q.value.limit > 100
            data Holders = List<Holder>
                invariant nonEmpty = List.length(value) >= 1

            behavior f : (hs: Holders, n: Int) -> Bool
            let f (hs, n) = if n >= 3 then true else false
            """;

    /** And a sum behind a name is built as one of its cases under that name. */
    @Test
    void aWrappedSumBuiltForARuleAboveIsACaseUnderItsName() {
        String block = blockOf(WRAPPED_SUM);

        assertTrue(block.contains("Wrapped(A { limit = 101"), block);
        assertFalse(block.contains("no row for"), block);
    }

    /**
     * A rule above that relates two fields of an inner record holds them together when the outer
     * record is built whole: what the first field came to is taken into the rule before the second
     * is chosen.
     */
    @Test
    void aRuleAboveRelatingTwoFieldsOfAnInnerRecordHoldsThemTogether() {
        String block = blockOf("""
                module example.gap

                data Inner = { a: Int, b: Int }
                data Holder = { inner: Inner }
                    invariant adjacent = inner.b == inner.a + 1
                data Holders = List<Holder>
                    invariant nonEmpty = List.length(value) >= 1

                behavior f : (hs: Holders, n: Int) -> Bool
                let f (hs, n) = if n >= 3 then true else false
                """);

        Matcher inner = Pattern.compile("Inner \\{ a = (-?\\d+), b = (-?\\d+) \\}").matcher(block);
        assertTrue(inner.find(), block);
        do {
            assertEquals(Long.parseLong(inner.group(1)) + 1, Long.parseLong(inner.group(2)), block);
        } while (inner.find());
        assertFalse(block.contains("no row for"), block);
    }

    /**
     * The same where the rule above relates a field of each of two inner records: what the first
     * record came to is in the rule when the second is built.
     */
    @Test
    void aRuleAboveRelatingFieldsOfTwoInnerRecordsHoldsThemTogether() {
        String block = blockOf("""
                module example.gap

                data Left = { a: Int }
                data Right = { b: Int }
                data Holder = { left: Left, right: Right }
                    invariant apart = right.b == left.a + 5
                data Holders = List<Holder>
                    invariant nonEmpty = List.length(value) >= 1

                behavior f : (hs: Holders, n: Int) -> Bool
                let f (hs, n) = if n >= 3 then true else false
                """);

        Matcher both = Pattern.compile(
                "left = Left \\{ a = (-?\\d+) \\}, right = Right \\{ b = (-?\\d+) \\}")
                .matcher(block);
        assertTrue(both.find(), block);
        do {
            assertEquals(Long.parseLong(both.group(1)) + 5, Long.parseLong(both.group(2)), block);
        } while (both.find());
        assertFalse(block.contains("no row for"), block);
    }

    /**
     * A sum no rule above reads is built as its first case, whatever the cases hold: the rules
     * above name the other field, so there is nothing to plan the cases apart by.
     */
    @Test
    void aSumNoRuleAboveReadsIsBuiltAsItsFirstCase() {
        String block = blockOf("""
                module example.gap

                data Paging = { limit: Int }
                data A = { ...Paging, x: Int }
                data B = { ...Paging, y: Int }
                data Q = A | B
                data Holder = { q: Q, size: Int }
                    invariant above = size > 100

                behavior f : (h: Holder, n: Int) -> Bool
                let f (h, n) = if n >= 3 then true else false
                """);

        assertTrue(block.contains("q = A {"), block);
        assertFalse(block.contains("q = B {"), block);
        assertFalse(block.contains("no row for"), block);
    }

    /**
     * A sum under a rule above, more cases than the one count holds, every case but the last one
     * the rules leave no value in. Those are settled by the rules and not searched, so the count
     * reaches the last case: the rows owed at the other parameter's points are written under it,
     * and so are the rows for its classes, whose search starts from the first case and moves the
     * case of the sum as one position.
     */
    @Test
    void casesTheRulesSettleAreNotCountedAndARowIsWrittenUnderTheCaseLeft() {
        String block = blockOf(manyCasesBeforeOne("{ ...Paging, r: R }\n"
                + "    invariant own = limit < 0\n"));

        assertTrue(block.contains("fills n: x < 3 at n"), block);
        assertTrue(block.contains("(Holder { q = C10 { limit = 101, r = S { s = 0 } } }, 3)"),
                block);
        assertFalse(block.contains("no row for `n"), block);
    }

    /**
     * The same, with cases the rules leave a value in at each field and none at the two together,
     * which only searching them finds: the search stops at the count before the last case, and
     * says it left something untried rather than that every value was refused.
     */
    @Test
    void casesSearchedAndRefusedStopAtTheCount() {
        String block = blockOf(manyCasesBeforeOne("{ ...Paging }\n"
                + "    invariant own = limit * limit < 0\n"));

        assertTrue(block.contains("no row for `n = 3` in `f`: the search left something untried"),
                block);
        assertFalse(block.contains("no row for `n = 3` in `f`: every value tried was refused"),
                block);
    }

    /**
     * Sums inside the cases of a sum, more outer cases than the one count holds: every inner case
     * of every outer case but the last is one the rules leave no value in, so none of them was
     * searched and none is counted, however deep the settling was reached. The last outer case is
     * reached and the rows are written under it.
     */
    @Test
    void casesSettledInsideCasesAreNotCountedAtAnyDepth() {
        StringBuilder cases = new StringBuilder();
        StringBuilder names = new StringBuilder();
        int many = CompositionBudget.CASES_A_RULE_ABOVE_IS_PLANNED_UNDER.maximum() + 2;
        for (int i = 1; i <= many; i++) {
            cases.append("data C").append(i).append(" = { ...Paging }\n")
                    .append(i < many ? "    invariant own = r.k < 0\n" : "");
            names.append(i == 1 ? "" : " | ").append("C").append(i);
        }
        String block = blockOf("""
                module example.gap

                data Common = { k: Int }
                data S = { ...Common, s: Int }
                data T = { ...Common, t: Int }
                data R = S | T
                data Paging = { limit: Int, r: R }
                CASES
                data Q = NAMES
                data Holder = { q: Q }
                    invariant above = q.limit > 100 && q.r.k > 100

                behavior f : (h: Holder, n: Int) -> Bool
                let f (h, n) = if n >= 3 then true else false
                """.replace("CASES", cases).replace("NAMES", names));

        assertTrue(block.contains("C" + many + " {"), block);
        assertFalse(block.contains("no row for `n"), block);
        assertFalse(block.contains("left something untried"), block);
    }

    /**
     * A holder whose rule asks more than {@code 100} of its sum's shared field, the sum's cases all
     * declared {@code before} but the last, which states nothing of the field and holds a sum of
     * its own; read beside another parameter.
     */
    private static String manyCasesBeforeOne(String before) {
        StringBuilder cases = new StringBuilder();
        StringBuilder names = new StringBuilder();
        int many = CompositionBudget.CASES_A_RULE_ABOVE_IS_PLANNED_UNDER.maximum() + 2;
        for (int i = 1; i <= many; i++) {
            cases.append("data C").append(i).append(" = ")
                    .append(i < many ? before : "{ ...Paging, r: R }\n");
            names.append(i == 1 ? "" : " | ").append("C").append(i);
        }
        return """
                module example.gap

                data Paging = { limit: Int }
                data S = { s: Int }
                data T = { t: Int }
                data R = S | T
                CASES
                data Q = NAMES
                data Holder = { q: Q }
                    invariant above = q.limit > 100

                behavior f : (h: Holder, n: Int) -> Bool
                let f (h, n) = if n >= 3 then true else false
                """.replace("CASES", cases).replace("NAMES", names);
    }

    /** One declaration's choice cut to one run by a rule beside it is written in that run. */
    @Test
    void aChoiceCutToOneRunByTheRuleBesideItIsWrittenInThatRun() {
        String block = blockFor("Int", "(value > 100 || value < 0) && value >= 0",
                BESIDE_ANOTHER_INPUT);

        assertFalse(block.contains("no row for"), block);
    }

    /** A value held to a class of residues is a member in one of the runs, either side of a line
     *  drawn in the gap. */
    @Test
    void aClassOfResiduesBesideALineInTheGapIsWrittenInARun() {
        String block = blockFor("Int", "value % 2 == 0 && (value > 100 || value < 0)", """
                behavior f : (u: U) -> Bool
                let f (u) = if u.value > 50 then true else false
                """);

        assertFalse(block.contains("refused at construction"), block);
    }

    /**
     * A value standing for a class is one the position's values take in: the value nearest where
     * the number is usually near is one a rule may single out, and a class stood for by it would
     * have no row.
     */
    @Test
    void theValueStandingForAClassIsOneThePositionTakes() {
        String block = blockFor("Int", "(value > 100 || value < 0) && value /= -1", """
                behavior f : (u: U) -> Bool
                let f (u) = if u.value > 50 then true else false
                """);

        assertTrue(block.contains("(U(-2))"), block);
        assertFalse(block.contains("refused at construction"), block);
    }

    /** A choice whose ranges a rule beside it leaves no value of is refused where it is written. */
    @Test
    void aChoiceTheRestOfTheRulesLeaveNothingOfIsRefused() {
        assertEquals(List.of("E1013"),
                codesFor(List.of("E1013"), "Int",
                        "(value > 100 || value < 0) && value >= 0 && value <= 100"));
        assertEquals(List.of(),
                codesFor(List.of(), "Int", "(value > 100 || value < 0) && value >= 0 && value <= 101"),
                "one value is left, and it is a value of the type");
    }
}
