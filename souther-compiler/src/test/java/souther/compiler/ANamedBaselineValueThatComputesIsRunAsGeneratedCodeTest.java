package souther.compiler;

import souther.compiler.partition.Generator;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * A row may name a module-level value whose own body computes, not only one that stands for a
 * literal or a plain construction — and once it is written that way, a further row the class
 * generation search composes may spread over the same value in turn.
 *
 * <p>{@link #anAttachedFilesBaselineWithAComputedFieldIsNamedByARow} checks the written row
 * compiles and passes, which interpreting the body a second time gets right as well for arithmetic
 * the run time agrees with, so it holds whichever reader answers for the named value. {@link
 * #theSearchSpreadsAGeneratedRowOverAComputedBaselineNamedByAWrittenRow} is the one that tells the
 * two apart: the class generation search composes its own row against the same value, through
 * {@code FixtureTemplate.named} and not through anything a row's own text emitted a method for. The
 * baseline's computed field there applies a helper, which an interpreter folding literal arithmetic
 * has no case for; a search-generated row spread over it builds only because the value is read by
 * running its own generated code.
 */
class ANamedBaselineValueThatComputesIsRunAsGeneratedCodeTest {

    @Test
    void anAttachedFilesBaselineWithAComputedFieldIsNamedByARow() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of("""
                module demo

                data Amount = Decimal
                data Order = { total: Amount }
                data Accepted
                data Rejected

                behavior settle : (o: Order) -> Accepted | Rejected

                let settle (o) = if o.total == Amount(4.0m) then Accepted else Rejected
                """, """
                examples for demo

                let baseline = Order { total = Amount(1.5m + 2.5m) }

                example settle
                    | "an attached baseline whose total was computed" : (baseline) -> Accepted
                """)));
    }

    private static final String A_BASELINE_A_ROW_NAMES = """
            module demo

            data C
            data B
            data F = C | B

            data Amount = Decimal
            data Cond = { f: F, amount: Amount }
            data Out = { n: Int }

            let bump (x: Decimal) = x + 1.0m
            let baseline = Cond { f = B, amount = Amount(bump(3.0m)) }

            behavior calc : (c: Cond) -> Out
                constructs Out

            let calc (c) =
                match c.f with
                    | C -> Out { n = 0 }
                    | B -> Out { n = 0 }

            example calc
                | "base" : (baseline) -> Out { n = 0 }
            """;

    @Test
    void theSearchSpreadsAGeneratedRowOverAComputedBaselineNamedByAWrittenRow() {
        Compilation compilation = Compilation.ofSource(A_BASELINE_A_ROW_NAMES, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);
        Map<String, Adequacy.Filling> all =
                Adequacy.generatedOf(compilation.db(), compilation.modules().get(0));
        assertNotNull(all, "the model under test compiles");

        List<Generator.GeneratedRow> rows = all.get("calc").composed().rows();
        assertEquals(List.of("Cond { ...baseline, f = C }"),
                rows.stream()
                        .map(row -> String.join(", ",
                                row.inputs().stream().map(i -> i.text()).toList()))
                        .toList());
    }

    /**
     * A row handing over another number of inputs puts no value at a parameter, so what it names
     * is nothing to compose against: {@code other} is a value of a type {@code calc} does not take.
     */
    @Test
    void aRowHandingOverAnotherNumberOfInputsNamesNoBaseline() {
        Compilation compilation = Compilation.ofSource(A_BASELINE_A_ROW_NAMES
                .replace("let baseline = Cond", "data Other = { f: F, amount: Amount }\n"
                        + "let other = Other")
                .replace("(baseline) ->", "(other, 1) ->"), "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.refusedWith(List.of("E1903"), compilation);

        Adequacy.Filling filling = Adequacy.generatedOf(compilation.db(),
                compilation.modules().get(0)).get("calc");
        assertEquals(List.of(), filling.composed().rows().stream()
                .flatMap(row -> row.inputs().stream())
                .map(input -> input.text())
                .filter(text -> text.contains("other"))
                .toList());
    }

    private static final String LIB_WITH_AN_UNROWED_BASELINE = """
            module lib exposing ( C, B, F, Amount, Cond, bump, baseline )

            data C
            data B
            data F = C | B

            data Amount = Decimal
            data Cond = { f: F, amount: Amount }

            let bump (x: Decimal) = x + 1.0m
            let baseline = Cond { f = B, amount = Amount(bump(3.0m)) }
            """;

    private static final String IMPORTS_AN_UNROWED_BASELINE = """
            module demo

            import lib ( C, B, F, Amount, Cond, bump, baseline )

            data Out = { n: Int }

            behavior calc : (c: Cond) -> Out
                constructs Out

            let calc (c) =
                match c.f with
                    | C -> Out { n = 0 }
                    | B -> Out { n = 0 }
            """;

    /**
     * The same shape as {@link
     * #theSearchSpreadsAGeneratedRowOverAComputedBaselineNamedByAWrittenRow}, with {@code baseline}
     * declared in a module {@code demo} imports rather than in {@code demo} itself, and no row
     * anywhere — in either module — ever naming it. {@link TypedFixtureValues} reads {@code
     * lib.baseline} as a candidate through {@code importedForEvidence}, so the search still offers
     * it, and the fixture entry minted for it runs {@code bump} as generated code.
     */
    @Test
    void theSearchSpreadsAGeneratedRowOverAnImportedComputedBaselineNoRowEverNames() {
        Compilation compilation = Compilation.ofSources(
                List.of(LIB_WITH_AN_UNROWED_BASELINE, IMPORTS_AN_UNROWED_BASELINE),
                souther.compiler.meta.ModulePath.EMPTY);
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);
        Map<String, Adequacy.Filling> all =
                Adequacy.generatedOf(compilation.db(), "demo");
        assertNotNull(all, "the model under test compiles");

        List<Generator.GeneratedRow> rows = all.get("calc").composed().rows();
        assertEquals(List.of("Cond { ...lib.baseline, f = C }", "lib.baseline"),
                rows.stream()
                        .map(row -> String.join(", ",
                                row.inputs().stream().map(i -> i.text()).toList()))
                        .toList());
    }
}
