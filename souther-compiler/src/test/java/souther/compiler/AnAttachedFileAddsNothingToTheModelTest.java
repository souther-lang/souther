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

    private static void refusesTheName(String name, CompileException e) {
        assertEquals("E1906", e.diagnostic().code());
        assertEquals(new ExampleMessage.TheNameIsAlreadyDeclared(name, "beside.rows"),
                e.diagnostic().said());
    }

    /** A source that writes no row declares its definitions all the same. */
    @Test
    void aLetOfABehaviorsNameIsRefusedWithNoRowBesideIt() {
        refusesTheName("now", refused(MODEL, """
                examples for beside.rows

                let now = 3
                """));
    }

    @Test
    void andWithOne() {
        refusesTheName("now", refused(MODEL, """
                examples for beside.rows

                let now = 3

                example echo
                    | "x" : (Amount { n = 1 }) -> Amount { n = 1 }
                """));
    }

    /** With parameters it is the shape of an implementation, and it is one no more than without. */
    @Test
    void aLetWithParametersImplementsNoBehaviorEither() {
        refusesTheName("priced", refused("""
                module beside.rows exposing ( priced )

                behavior priced : (n: Int) -> Int
                """, """
                examples for beside.rows

                let priced (n: Int): Int = n
                """));
    }

    /** What the behavior is stays the model's to say, whatever is reported beside it. */
    @Test
    void theBehaviorIsStillOneTheModelDoesNotImplement() {
        Compilation c = ACompiledModel.refusedWith(List.of("E1906"), reported(MODEL, """
                examples for beside.rows

                let now = 3
                """));
        assertEquals(BehaviorImplementation.INJECTION_TARGET,
                c.db().ask(new Bodies.Implementation("beside.rows")).value()
                        .of(new ValueName.Behavior("beside.rows", "now")));
    }

    @Test
    void aBuilderIsWrittenBesideTheRowsThatUseIt() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of(MODEL, """
                examples for beside.rows

                let amount (n: Int): Amount = Amount { n = n }
                let twice (n: Int): Amount = amount(n * 2)
                let four = twice(2)

                example echo
                    | "built" : (amount(1)) -> amount(1)
                    | "through another" : (twice(2)) -> four
                """)));
    }

    @Test
    void aRecursiveBuilderIsHeldToWhatAnyRecursionIs() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of(MODEL, """
                examples for beside.rows

                let summed (xs: List<Int>): Int =
                    List.fold((acc, x) -> acc + x, 0, xs)

                partial let down (n: Int): Int = if n <= 0 then 0 else down(n - 1)

                example echo
                    | "folded" : (Amount { n = summed([ 1, 2 ]) }) -> Amount { n = 3 }
                    | "recursive" : (Amount { n = down(3) }) -> Amount { n = 0 }
                """)));
        assertEquals("E2001", refused(MODEL, """
                examples for beside.rows

                let forever (n: Int): Int = forever(n)

                example echo
                    | "x" : (Amount { n = forever(1) }) -> Amount { n = 0 }
                """).diagnostic().code());
    }

    /** The one place the model's `let`s name something, and the message says which file it is in. */
    @Test
    void theModelMayNotCallOne() {
        CompileException e = refused(MODEL + """

                let bumped (n: Int): Int = up(n)
                """, """
                examples for beside.rows

                let up (n: Int): Int = n + 1
                """);
        assertEquals("E1626", e.diagnostic().code());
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
     * Rows written of a name that is no behavior are refused, and are nobody's rows.
     *
     * <p>Asked of what a report reads and not of the compile alone: the refusal leaves the rows with
     * nothing come back for them, and a reader that filed them would hold rows of a behavior the
     * module does not have.
     */
    @Test
    void rowsOfAHelperAreRefusedAndAreNoBehaviorsRows() {
        Compilation c = ACompiledModel.refusedWith(List.of("E1902", "E1902"), reported(MODEL + """

                let inc (n: Int): Int = n + 1

                example inc
                    | "one" : (1) -> 2
                """, """
                examples for beside.rows

                example inc
                    | "two" : (2) -> 3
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
