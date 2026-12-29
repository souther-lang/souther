package souther.compiler.partition;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.query.About;
import souther.compiler.query.Adequacy;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The positions whose rules were not reached are listed by where they are.
 *
 * <p>They are held as a set, whose order is another one in every run of the compiler. A report made
 * twice of one model is to be one report. Eight positions, so that a set coming out in turn by
 * chance is not what the test sees.
 */
class PositionsWhoseRulesWereNotReachedAreListedInTurnTest {

    @Test
    void theFindingsAreInTheOrderOfThePositions() {
        List<String> listed = ACompiledModel.measured("""
                module m

                data Entry = { h: Int, c: Int, f: Int, a: Int, g: Int, b: Int, e: Int, d: Int }

                data Entries = List<Entry> invariant List.all(e -> e == e, value)

                data Ok

                behavior read : (all: Entries) -> Ok
                """, Adequacy.Asked.reportOnly(Adequacy.Level.WITNESS))
                .db().ask(new Adequacy.Findings("m")).value().stream()
                .map(Adequacy.Finding::about)
                .filter(About.APositionWhoseRulesWereNotReached.class::isInstance)
                .map(about -> ((About.APositionWhoseRulesWereNotReached) about).gap().at().at()
                        .toString())
                .toList();

        assertEquals(List.of("all[*].a", "all[*].b", "all[*].c", "all[*].d", "all[*].e",
                "all[*].f", "all[*].g", "all[*].h"), listed);
    }
}
