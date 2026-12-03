package souther.compiler;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import souther.compiler.diag.SourceRendering;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.report.AdequacyReport;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A list chosen by what an optional field holds compiles when {@code List.get} on it is matched,
 * whether the list reaches the match through a name, a helper, or is written in place.
 */
class AListChosenByAnOptionIsMatchedThroughListGetTest {

    private static final String BOUND = """
            behavior first : (a: A) -> Int

            let first (a) = {
                let starts = match a.x with
                    | Some r -> [r]
                    | None -> []
                match List.get(0, starts) with
                    | None -> 0
                    | Some v -> v
            }
            """;

    private static final String FROM_A_HELPER = """
            let starts (a: A) =
                match a.x with
                    | Some r -> [r]
                    | None -> []

            behavior first : (a: A) -> Int

            let first (a) =
                match List.get(0, starts(a)) with
                    | None -> 0
                    | Some v -> v
            """;

    private static final String FROM_OPTION_MAP = """
            let starts (a: A) = Option.map(r -> [r], a.x) |> Option.withDefault([])

            behavior first : (a: A) -> Int

            let first (a) =
                match List.get(0, starts(a)) with
                    | None -> 0
                    | Some v -> v
            """;

    private static final String NON_EMPTY_ARMS = """
            behavior first : (a: A) -> Int

            let first (a) = {
                let starts = match a.x with
                    | Some r -> [r]
                    | None -> [0]
                match List.get(0, starts) with
                    | None -> 0
                    | Some v -> v
            }
            """;

    private static final String IN_PLACE = """
            behavior first : (a: A) -> Int

            let first (a) =
                match List.get(0, match a.x with
                        | Some r -> [r]
                        | None -> []) with
                    | None -> 0
                    | Some v -> v
            """;

    private static String source(String behavior) {
        return """
                module repro.q6

                data A = { x: Int? }

                %s
                """.formatted(behavior);
    }

    private static List<String> linesDrawn(String behavior) {
        Compilation compilation = ACompiledModel.measured(source(behavior),
                Adequacy.Asked.fullReport());
        String report = AdequacyReport.of(compilation)
                .humanInEnglish(SourceRendering.namedByIdentity(compilation.texts()));
        return report.lines().map(String::strip)
                .filter(line -> line.startsWith("border ") || line.startsWith("partition "))
                .toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {BOUND, FROM_A_HELPER, FROM_OPTION_MAP, NON_EMPTY_ARMS, IN_PLACE})
    void itCompiles(String behavior) {
        ACompiledModel.answered(source(behavior));
    }

    @ParameterizedTest
    @ValueSource(strings = {BOUND, FROM_A_HELPER, FROM_OPTION_MAP})
    void aNameForTheListDrawsTheLinesTheListWrittenInPlaceDraws(String behavior) {
        List<String> inPlace = linesDrawn(IN_PLACE);

        assertFalse(inPlace.isEmpty(), "the list written in place draws a line");
        assertEquals(inPlace, linesDrawn(behavior));
    }
}
