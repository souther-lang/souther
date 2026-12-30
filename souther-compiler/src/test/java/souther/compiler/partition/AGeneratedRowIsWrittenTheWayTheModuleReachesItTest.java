package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A generated row names a type as the module it is offered to reaches it.
 *
 * <p>A row is text somebody pastes into their own module, so the names in it are that module's
 * references and not the declarations' own spellings. One {@code lib.Amount} is {@code Amount} where
 * an import brought it in, {@code up.Amount} where an alias reaches it, and {@code lib.Amount} where
 * neither does — and the generator, which holds the declaration, is the one place that cannot see
 * which (issue #696).
 *
 * <p>Held against the compiler rather than against a spelling written out here. Whether the row is a
 * row is whether it compiles where it is offered, so the row this produces is pasted back into the
 * module it was produced for and the module is compiled again. A test comparing the text with an
 * expected string agrees with whatever the generator does, including writing a name nothing resolves.
 */
class AGeneratedRowIsWrittenTheWayTheModuleReachesItTest {

    private static final String LIB = """
            module lib exposing ( Amount, Kind, Domestic, Overseas )

            data Amount = Int

            data Domestic
            data Overseas
            data Kind = Domestic | Overseas
            """;

    /**
     * A boundary at an imported newtype, drawn by a guard, and a case beside it.
     *
     * <p>The body reads the case, spelled the way {@code kind} reaches its type, so a row at each
     * of its classes is owed.
     */
    private static String app(String imports, String amount, String kind) {
        return """
                module app exposing ( Req, Ok, No, Verdict, f )

                %s

                data Req = { amount: %s, kind: %s }

                data Ok
                data No
                data Verdict = Ok | No

                behavior f : (r: Req) -> Verdict
                let f (r) = { guard r.amount.value < 500 else Ok
                    if r.kind == %s then No else No }
                """.formatted(imports, amount, kind, kind.replace("Kind", "Domestic"));
    }

    private static Compilation compiled(String source) {
        return ACompiledModel.compiles(attempted(source));
    }

    /** {@code source} compiled and answered in full, whatever it reports. */
    private static Compilation attempted(String source) {
        Compilation compilation =
                Compilation.ofSources(List.of(LIB, source), ModulePath.EMPTY);
        compilation.measure(Adequacy.Asked.fullReport());
        compilation.answerEverything();
        return compilation;
    }

    /**
     * The distinct rows this module is offered, boundaries and pairs alike, as the text of the one
     * input each carries.
     *
     * <p>Distinct, and in the order they were offered. How many rows a boundary and a pair each ask
     * for is the generator's own arithmetic and is held where that is what is under test; what is
     * under test here is the names in them, and a row repeated says nothing more about a name than
     * the first one did.
     */
    private static List<String> rowsFor(String source) {
        return rowsOf(compiled(source));
    }

    private static List<String> rowsOf(Compilation compilation) {
        Map<String, Adequacy.Filling> filling = Adequacy.generatedOf(compilation.db(), "app");
        Adequacy.Filling f = filling.get("f");
        return java.util.stream.Stream
                .concat(f.boundaries().rows().stream(), f.composed().rows().stream())
                .map(r -> String.join(", ", r.inputs().stream().map(FixtureTemplate::text).toList()))
                .distinct().toList();
    }

    /**
     * A type reached through an alias is written through it, and the module declares an
     * {@code Amount} of its own beside the one it reaches that way, which is the case a bare spelling answers wrong rather than not at all: both names
     * resolve, and only one of them is the type at the position.
     */
    @Test
    void aTypeIsNotWrittenBareWhereTheBareNameIsAnotherDeclaration() {
        List<String> rows = rowsFor(app("import lib as up\n\n                data Amount = String",
                "up.Amount", "up.Kind"));

        assertEquals(List.of(
                        "Req { amount = up.Amount(499), kind = up.Domestic }",
                        "Req { amount = up.Amount(500), kind = up.Domestic }",
                        "Req { amount = up.Amount(498), kind = up.Domestic }",
                        "Req { amount = up.Amount(501), kind = up.Domestic }",
                        "Req { amount = up.Amount(499), kind = up.Overseas }"),
                rows);
    }

    /**
     * A type the import list left out is written under the module that declares it — beside a case
     * from the same module the same import did bring in, so the two forms stand in one row.
     */
    @Test
    void aTypeAnImportLeftOutIsWrittenUnderItsModule() {
        String source = app("import lib ( Kind, Domestic, Overseas )", "lib.Amount", "Kind");
        List<String> rows = rowsFor(source);

        assertEquals(List.of(
                        "Req { amount = lib.Amount(499), kind = Domestic }",
                        "Req { amount = lib.Amount(500), kind = Domestic }",
                        "Req { amount = lib.Amount(498), kind = Domestic }",
                        "Req { amount = lib.Amount(501), kind = Domestic }",
                        "Req { amount = lib.Amount(499), kind = Overseas }"),
                rows);
        assertEquals(List.of("E1905"), addedByPasting(List.of("E1905"), source,
                        rows.stream().filter(each -> each.contains("Amount(500)"))
                                .findFirst().orElseThrow()),
                "and the qualified form compiles where it is offered");
    }

    /**
     * And the row compiles where it is offered, which is the whole of what a row being a row means.
     *
     * <p>Pasted back into the module it was written for, and held to every diagnostic the compile
     * reports rather than to the absence of one of them: a row that named nothing out of scope
     * could still be a syntax error or a value of the wrong type, and a check written as "no
     * E1023" would call that a row. What is left is E1905, the expectation this pastes in being
     * deliberately not the one the behavior answers with — the row was read, which is the point.
     *
     * <p>Beside it, the row this used to offer — the same values under the declarations' own
     * spellings — so the check is one this model can fail. The names are the only difference
     * between the two, and one of them is two names out of scope in the module both are pasted
     * into.
     */
    @Test
    void aRowCompilesInTheModuleItIsOfferedToAndTheDeclarationsOwnSpellingDoesNot() {
        String source = app("import lib as up", "up.Amount", "up.Kind");
        // The row at the value the guard names, and not whichever row happens to come first. What
        // this pastes beside it is an expectation the behavior does not answer with there, so a row
        // at any other value would be a check that passes by agreeing.
        String offered = rowsFor(source).stream()
                .filter(each -> each.contains("Amount(500)"))
                .findFirst().orElseThrow();
        String declared = offered.replace("up.", "");

        assertEquals(List.of("E1905"), addedByPasting(List.of("E1905"), source, offered),
                "the row was read, and only the expectation pasted beside it disagrees");
        assertEquals(List.of("E1023", "E1023"),
                addedByPasting(List.of("E1023", "E1023"), source, declared),
                "and the declarations' own spellings are two names that are not in scope here");
    }

    /**
     * A case is offered a row where the row can be read, and only there, whichever way a value of
     * it is written and whoever declares a value of its module's name: a case that is named and one
     * that is applied are expressions, where the value takes the name, and a record's is a type.
     */
    @Test
    void aCaseIsOfferedARowWhereTheRowIsRead() {
        String cases = """
                module cases exposing ( Kind, Named, Applied, Built )

                data Named
                data Applied = Int
                data Built = { n: Int }
                data Kind = Named | Applied | Built
                """;
        String app = """
                module app

                import cases ( Kind )

                behavior f : (kind: Kind) -> Int
                let f (kind) = match kind with
                    | cases.Named -> 1
                    | cases.Applied -> 1
                    | cases.Built -> 1
                """;
        List<String> every = List.of("cases.Named", "cases.Applied(0)", "cases.Built { n = 0 }");
        String value = "\nlet cases = 1\n";
        String attached = "examples for app\n";

        for (List<String> sources : List.of(List.of(cases, app),
                List.of(cases, app + value), List.of(cases, app, attached + value))) {
            List<String> read = every.stream().filter(row -> {
                List<String> pasted = new ArrayList<>(sources);
                pasted.add(attached + "\nexample f\n    | (" + row + ") -> 1\n");
                return ACompiledModel.diagnosticsOf(
                        Compilation.ofSources(pasted, ModulePath.EMPTY)).isEmpty();
            }).toList();
            assertEquals(sources.equals(List.of(cases, app)) ? every
                    : List.of("cases.Built { n = 0 }"), read, "what is read");
            assertEquals(read, offered(sources), "and what is offered");
        }
    }

    /** An element edited in a row is called after the parameter, and by no name the edit writes. */
    @Test
    void anElementTakesNoNameWrittenInItsEdit() {
        String app = """
                module app

                data Item = { amount: lib.Amount, n: Int }

                let given = [Item { amount = lib.Amount(1), n = 1 }]

                behavior f : (lib: List<Item>) -> Bool
                let f (lib) = List.any(i -> i.amount.value > 5, lib)

                example f
                    | (given) -> false
                """;
        String edited = "List.map(lib_ -> Item { ...lib_, amount = lib.Amount(6) }, given)";

        assertEquals(List.of(edited), offered(List.of(LIB, app)).stream()
                .filter(row -> row.startsWith("List.map")).toList());
        ACompiledModel.compiles(Compilation.ofSources(
                List.of(LIB, app + "    | (" + edited + ") -> true\n"), ModulePath.EMPTY));
    }

    private static List<String> offered(List<String> sources) {
        Compilation compilation = Compilation.ofSources(sources, ModulePath.EMPTY);
        compilation.measure(Adequacy.Asked.fullReport());
        return rowsOf(ACompiledModel.compiles(compilation));
    }

    /**
     * What pasting {@code row} into {@code source} adds to what that model already reported.
     *
     * <p>The difference and not the whole, because a model can have something to say without the
     * row — one of these leaves an import it does not use — and what is under test is the row. Held
     * as everything the compile added rather than as the absence of one code: a row that named
     * nothing out of scope could still be a syntax error or a value of the wrong type, and a check
     * written as "no E1023" would call that a row.
     */
    private static List<String> addedByPasting(List<String> refusedWith, String source, String row) {
        List<String> before = new java.util.ArrayList<>(codesFor(List.of(), source));
        List<String> added = new java.util.ArrayList<>();
        for (String each : codesFor(refusedWith, source + """

                example f
                    | "boundary" : (%s) -> No
                """.formatted(row))) {
            if (!before.remove(each)) {
                added.add(each);
            }
        }
        return added;
    }

    /** Every diagnostic a compile of {@code source} reports, errors being {@code refusedWith}. */
    private static List<String> codesFor(List<String> refusedWith, String source) {
        return ACompiledModel.refusedWith(refusedWith, attempted(source)).diagnostics().values().stream().flatMap(List::stream)
                .map(d -> d.diagnostic().code()).toList();
    }
}
