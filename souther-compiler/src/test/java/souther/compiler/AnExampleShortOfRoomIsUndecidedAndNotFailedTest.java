package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Located;
import souther.compiler.observe.FailurePhase;
import souther.compiler.observe.RowOutcome;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.query.Output;
import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A row whose evaluation is short of the room the platform supplies for an answer is undecided and
 * not failed (spec §example-evaluation-has-room): the answer is a decimal the language defines, a
 * platform with more room writes it, and nothing about the model was found out. A decimal rounded
 * to a scale of two billion places is one, written with that many digits.
 */
class AnExampleShortOfRoomIsUndecidedAndNotFailedTest {

    private static final String MODEL = """
            module example.room
            data Out = Decimal
            behavior run : (n: Int) -> Out constructs Out
            let run (n) = Out(Decimal.round(n, HALF_UP, 1m))
            example run
              | "far out": (2147483647) -> Out(1m)
            """;

    @Test
    void theRowIsUndecidedAtTheShortage() {
        Compilation compilation = Compilation.ofSource(MODEL, "Main");
        ACompiledModel.refusedWith(List.of("E1941"), compilation);
        SourceId sourceId = compilation.exampleSourcesOf("example.room").getFirst();
        List<RowOutcome> rows = compilation.db()
                .ask(new Output.Examples("example.room", sourceId))
                .value().rows();

        assertEquals(1, rows.size(), rows.toString());
        assertEquals(FailurePhase.OUT_OF_ROOM, rows.getFirst().failurePhase());
        assertFalse(rows.getFirst().failurePhase().failsARow());
    }

    /** And so is a row whose own written value is short of room: the value exists, and it is no
     *  value the row failed to produce. */
    @Test
    void aValueTheRowWritesShortOfRoomIsAShortageToo() {
        CompileException raised = assertThrows(CompileException.class, () -> Compiler.compile("""
                module example.room
                data Out = Decimal
                behavior echo : (d: Decimal) -> Out constructs Out
                let echo (d) = Out(d)
                example echo
                  | "written far out": (Decimal.round(2147483647, HALF_UP, 1m)) -> Out(1m)
                """));

        assertEquals("E1941", raised.code());
    }

    /**
     * And so is a value a row stands a dependency in with, and one a table does. The row short of
     * its {@code with} is undecided; a table no row applies is said to be unread, and unheld against
     * the row recorded for what it stands in for.
     */
    @Test
    void aValueStoodInWithShortOfRoomIsAShortageToo() {
        String asking = """
                module example.room
                data Got = Decimal
                behavior look : (n: Int) -> Got
                behavior run : (n: Int) -> Int
                    depends on look
                let run (n, look) = if look(n).value > 1m then n else 0
                """;
        assertEquals("E1941", assertThrows(CompileException.class, () -> Compiler.compile(asking + """
                example run
                  | "a": (1) with look = Got(Decimal.round(2147483647, HALF_UP, 1m)) -> 1
                """)).code());

        List<Located> warnings = new ArrayList<>();
        Compiler.compiled(asking + """
                fake look
                  | _ -> Got(Decimal.round(2147483647, HALF_UP, 1m))
                example look
                  | "a": (1) -> Got(1m)
                """, "Main", warnings, Adequacy.Asked.NOTHING);
        assertEquals(List.of("E1920", "E1921"),
                warnings.stream().map(said -> said.diagnostic().code()).sorted().toList());
    }

    @Test
    void itIsSaidAsAShortageAndNotAsAWrongAnswer() {
        CompileException raised = assertThrows(CompileException.class,
                () -> Compiler.compile(MODEL));

        assertEquals("E1941", raised.code());
    }
}
