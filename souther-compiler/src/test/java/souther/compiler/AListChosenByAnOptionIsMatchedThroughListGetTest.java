package souther.compiler;

import org.junit.jupiter.api.Test;

import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.report.AdequacyReport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A list chosen by what an optional field holds, reaching a match on {@code List.get} through a
 * name, is read as the choice the name stands for.
 *
 * <p>A helper or {@code Option.map} hands the list on through a name as well, and is read by the
 * same way into the choice, so one name carries the claim.
 */
class AListChosenByAnOptionIsMatchedThroughListGetTest {

    @Test
    void aNameForTheListIsReadAsTheChoiceItStandsFor() {
        Compilation compilation = ACompiledModel.measured("""
                module repro.q6

                data A = { x: Int? }

                behavior first : (a: A) -> Int

                let first (a) = {
                    let starts = match a.x with
                        | Some r -> [r]
                        | None -> []
                    match List.get(0, starts) with
                        | None -> 0
                        | Some v -> v
                }
                """, new Adequacy.Asked(Adequacy.Level.OFF, false));
        String report = AdequacyReport.of(compilation)
                .humanInEnglish(SourceRendering.namedByIdentity(compilation.texts()));

        assertFalse(NotRead.in(report), report);
        assertEquals("complete", report.lines().filter(line -> line.contains("measurement:"))
                .map(line -> line.substring(line.indexOf("measurement:") + 12).strip())
                .findFirst().orElse(""), report);
    }
}
