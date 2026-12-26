package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.meta.ModulePath;
import souther.compiler.observe.AnswerObservation;
import souther.compiler.observe.Disposition;
import souther.compiler.observe.ReplacedRun;
import souther.compiler.observe.RowOutcome;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.query.Output;
import souther.compiler.source.SourceId;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A row that went through an arm and stopped there without an answer is run again with the arm
 * replaced, as a row that answered is.
 *
 * <p>The arm builds a value its own invariant refuses, so the row stops inside it and fails. With
 * the arm answering as its sibling the row holds — which tells the arm from the sibling as surely
 * as two answers would, and is the row's to say rather than something left unasked because the
 * row as written answered nothing.
 */
class ARowThatStoppedWithoutAnAnswerIsStillRunWithTheArmReplacedTest {

    private static final String MODEL = """
            module example.refund

            data Amount = Int
                invariant value >= 0

            data OutOfPocket
            data Advance
            data Payer = OutOfPocket | Advance

            data Item = { amount: Amount, payer: Payer }

            behavior refund : (item: Item) -> Amount
                constructs Amount

            let refund (item) = match item.payer with
                | OutOfPocket -> Amount(item.amount.value - 1)
                | Advance     -> Amount(0)

            example refund
                | "nothing out of pocket" : (Item { amount = Amount(0), payer = OutOfPocket })
                    -> Amount(0)
            """;

    /**
     * One that came short in the arm failed nothing, so there is nothing for the arm's sibling to be
     * told from: the arm is one the row went through and could not tell, and not one left unasked.
     */
    @Test
    void aRowThatCameShortInTheArmCannotTellItFromItsSibling() {
        RowOutcome row = rowOf("E1941", "far out", """
                module example.room
                behavior run : (n: Int) -> Decimal
                let run (n) = if n > 1 then Decimal.round(n, HALF_UP, 1m) else 0m
                example run
                    | "far out" : (2147483647) -> 1m
                """);

        assertEquals(List.of(ReplacedRun.Noticed.COULD_NOT_TELL),
                row.replaced().stream().map(ReplacedRun::noticed).toList());
    }

    @Test
    void aRowThatStoppedInTheArmNoticesItAnsweringAsItsSibling() {
        RowOutcome row = rowOf("E1905", "nothing out of pocket", MODEL);

        assertEquals(Disposition.FAILED, row.disposition(), "the arm refuses what it builds: " + row);
        assertInstanceOf(AnswerObservation.NotAnswered.class, row.answer(),
                "and the row got no answer: " + row);
        assertEquals(1, row.replaced().size(), "run again with the arm as its sibling: "
                + row.replaced());
        assertEquals(ReplacedRun.Noticed.YES, row.replaced().getFirst().noticed(),
                "and holds under it: " + row.replaced());
    }

    /** The row {@code name} of {@code model}, which is refused with {@code code}. */
    private static RowOutcome rowOf(String code, String name, String model) {
        Compilation compilation = Compilation.ofSources(List.of(model), ModulePath.EMPTY);
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.refusedWith(List.of(code), compilation);
        List<RowOutcome> rows = new ArrayList<>();
        for (String module : compilation.modules()) {
            for (SourceId id : compilation.exampleSourcesOf(module)) {
                Output.Examples.Of ran = compilation.db()
                        .ask(new Output.Examples(module, id)).value();
                if (ran != null) {
                    rows.addAll(ran.rows());
                }
            }
        }
        return rows.stream().filter(row -> row.identity().shown().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("no row `" + name + "` in " + rows));
    }
}
