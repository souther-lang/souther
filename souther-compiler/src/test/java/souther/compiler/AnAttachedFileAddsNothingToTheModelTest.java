package souther.compiler;

import souther.compiler.check.BehaviorImplementation;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.ExampleMessage;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.Db;
import souther.compiler.query.Output;
import souther.compiler.source.SourceId;
import souther.compiler.types.ValueName;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What an attached file declares is for its rows, and the model says what it says without it.
 *
 * <p>The file's {@code let}s join the module under one set of names, with parameters or without. So
 * a name the model takes is one the file may not declare — a behavior's among them, whether or not
 * anything implements it — and a name the file declares is one the model may not use.
 */
class AnAttachedFileAddsNothingToTheModelTest {

    private static final String MODEL = """
            module beside.rows exposing ( Amount, echo )

            data Amount = { n: Int }
                invariant n >= 0

            behavior now : () -> Int

            behavior echo : (x: Amount) -> Amount
            let echo (x) = x
            """;

    private static final SourceId ATTACHED = new SourceId("rows.sou");

    private static CompileException refused(String model, String attached) {
        return assertThrows(CompileException.class,
                () -> Compiler.compileModules(List.of(model, attached)));
    }

    /** The two compiled, and found to be refused with something. */
    private static Compilation reported(String model, String attached) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("model.sou", model);
        byId.put(ATTACHED.value(), attached);
        Compilation c = Compilation.ofDocuments(byId, Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        assertNotEquals(List.of(), ACompiledModel.diagnosticsOf(c));
        return c;
    }

    /** Of two files declaring one name, the one ahead has it and the other is told. */
    @Test
    void aNameAFileAheadDeclaresIsRefusedInTheFileAfterIt() {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("model.sou", MODEL);
        byId.put("ahead.sou", "examples for beside.rows\n\nlet base = 1\n");
        byId.put(ATTACHED.value(), "examples for beside.rows\n\nlet base = 2\nlet other = 3\n");
        Compilation c = Compilation.ofDocuments(byId, Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);

        ACompiledModel.refusedWith(List.of("E1906"), c);
        assertEquals(List.of(new ExampleMessage.TheNameIsAlreadyDeclared("base", "beside.rows")),
                c.db().ask(new Output.Examples("beside.rows", ATTACHED)).reports().stream()
                        .map(each -> each.diagnostic().said()).toList());
    }

    /**
     * With parameters or without, and whether or not the file writes a row: it is refused, and what
     * the behavior is stays the model's to say.
     */
    @Test
    void aLetOfABehaviorsNameImplementsNoBehavior() {
        Compilation c = ACompiledModel.refusedWith(List.of("E1906", "E1906"), reported(MODEL + """

                behavior priced : (n: Int) -> Int
                """, """
                examples for beside.rows

                let now = 3

                let priced (n: Int): Int = n
                """));
        assertEquals(List.of(new ExampleMessage.TheNameIsAlreadyDeclared("now", "beside.rows"),
                        new ExampleMessage.TheNameIsAlreadyDeclared("priced", "beside.rows")),
                ACompiledModel.diagnosticsOf(c).stream().map(Diagnostic::said).toList());
        for (String behavior : List.of("now", "priced")) {
            assertEquals(BehaviorImplementation.INJECTION_TARGET,
                    c.db().ask(new Bodies.Implementation("beside.rows")).value()
                            .of(new ValueName.Behavior("beside.rows", behavior)), behavior);
        }
    }

    @Test
    void andWithARowBesideIt() {
        assertEquals("E1906", refused(MODEL, """
                examples for beside.rows

                let now = 3

                example echo
                    | "x" : (Amount { n = 1 }) -> Amount { n = 1 }
                """).diagnostic().code());
    }

    @Test
    void aBuilderIsWrittenBesideTheRowsThatUseIt() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of(MODEL, """
                examples for beside.rows

                let amount (n: Int): Amount = Amount { n = n }
                let twice (n: Int): Amount = amount(n * 2)
                let four = twice(2)
                partial let down (n: Int): Int = if n <= 0 then 0 else down(n - 1)

                example echo
                    | "built" : (amount(1)) -> amount(1)
                    | "through another" : (twice(2)) -> four
                    | "recursive" : (amount(down(3))) -> amount(0)
                """)));
    }

    @Test
    void aRecursiveBuilderIsHeldToWhatAnyRecursionIs() {
        assertEquals("E2001", refused(MODEL, """
                examples for beside.rows

                let forever (n: Int): Int = forever(n)
                """).diagnostic().code());
    }

    /**
     * Called from a behavior, from a helper a behavior calls, named as a value, or handed over as a
     * function: what is said is that the model may not write the name, once where each is written,
     * and nothing after it.
     */
    @Test
    void theModelMayNotNameOne() {
        ACompiledModel.refusedWith(List.of("E1626", "E1626", "E1626", "E1626"), reported(MODEL + """

                let through (n: Int): Int = up(n)

                behavior calling : (n: Int) -> Int
                let calling (n) = up(n) + through(n)

                behavior naming : (n: Int) -> Int
                let naming (n) = n + four

                behavior handing : (n: Int) -> List<Int>
                let handing (n) = List.map(up, [ n ])
                """, """
                examples for beside.rows

                let up (n: Int): Int = n + 1
                let four = 4
                """));
    }

    /**
     * An attached {@code let} spelled like a type is refused, and the model goes on meaning the
     * type by it wherever it writes it. The rows mean the {@code let}.
     */
    @Test
    void theModelMeansItsTypeByANameARowsLetTakes() {
        String model = """
                module beside.rows

                data Id = Int

                behavior made : (n: Int) -> Id
                    constructs Id
                let made (n) = Id(n)
                """;
        ACompiledModel.refusedWith(List.of("E1012"),
                reported(model, "examples for beside.rows\n\nlet Id = 1\n"));
    }

    /** Written in the attached file, it is that file's to quote. */
    @Test
    void aMistakeInsideOneIsReportedWhereItIsWritten() {
        Compilation c = ACompiledModel.refusedWith(List.of("E1317"), reported(MODEL, """
                examples for beside.rows

                let amount (n: Int): Amount = Amount { n = "one" }

                example echo
                    | "built" : (amount(1)) -> amount(1)
                """));
        assertEquals(Set.of(ATTACHED), c.db().allReports().stream()
                .map(Db.Found::claimedSourceId).collect(Collectors.toSet()),
                () -> c.db().allReports().toString());
    }

    /**
     * Rows written of a name that is a value are refused, and are nobody's rows.
     *
     * <p>Asked of what a report reads and not of the compile alone: the refusal leaves the rows with
     * nothing come back for them, and a reader that filed them would hold rows of a behavior the
     * module does not have.
     */
    @Test
    void rowsOfAValueAreRefusedAndAreNoBehaviorsRows() {
        Compilation c = ACompiledModel.refusedWith(List.of("E1902", "E1902"), reported(MODEL + """

                let one = 1

                example one
                    | "one" : () -> 1
                """, """
                examples for beside.rows

                example one
                    | "again" : () -> 1
                """));
        Output.RowsRead.Of read = c.db().ask(new Output.RowsRead("beside.rows")).value();
        assertEquals(Set.of("now", "echo"), read.byBehavior().keySet());
        List<Diagnostic> said = c.db().allReports().stream()
                .map(found -> found.report().diagnostic()).toList();
        assertEquals(2, said.size(), said::toString);
        for (Diagnostic each : said) {
            assertInstanceOf(ExampleMessage.TheTargetCannotBeEvaluated.class, each.said());
        }
    }
}
