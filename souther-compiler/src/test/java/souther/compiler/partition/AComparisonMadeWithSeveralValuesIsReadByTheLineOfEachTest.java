package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.check.RuleReadings;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Adequacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * One comparison evaluated with several values draws a line at each of them, and how it came out
 * with one value is which side of that value's line the row is on. Read by the line of another, or
 * by no line, a combination some row makes is one no row could, or one none makes is owed a row.
 *
 * <p>Where a line falls, and which number it is on, is what the comparison states, however either
 * side is written, so each way of writing it is held to the ways its comparisons come out together
 * on some whole number.
 */
class AComparisonMadeWithSeveralValuesIsReadByTheLineOfEachTest {

    @Test
    void theCombinationsAreTheOnesSomeWholeNumberMakes() {
        var compilation = ACompiledModel.compiles(Compiler.analyzedModules(List.of("""
                module m exposing (sum, length, total, whole, thirds, halves, once, scaled, beside,
                    under, between, across, ranked, topped, facing, facingAt, vanishing,
                    Rank)

                data Rank = Low | Mid | High

                behavior sum : (p: Int) -> Int
                let sum (p) = List.sum(List.map(x -> if p > x + 1 then 1 else 2, [1, 5]))

                behavior length : (p: Int) -> Int
                let length (p) =
                    List.sum(List.map(x -> if p > List.length([x]) then 1 else 2, [1, 5]))

                behavior total : (p: Int) -> Int
                let total (p) =
                    List.sum(List.map(x -> if p > List.sum([x]) then 1 else 2, [1, 5]))

                behavior whole : (p: Int) -> Int
                let whole (p) = List.sum(List.map(x -> if p > x / 1 then 1 else 2, [1, 5]))

                behavior thirds : (p: Int) -> Int
                let thirds (p) = List.sum(List.map(x -> if p > x / 3 then 1 else 2, [1, 2, 3]))

                behavior halves : (p: Int) -> Int
                let halves (p) = List.sum(List.map(x -> if p == x / 2 then 1 else 2, [1, 2]))

                behavior once : (p: Int) -> Int
                let once (p) = (if p > 1 + 2 then 1 else 2) + (if p > 5 then 1 else 2)

                behavior scaled : (p: Int) -> Int
                let scaled (p) = (if 2 * p > 4 then 1 else 2) + (if p / 2 < -2 then 1 else 2)

                behavior beside : (p: Int) -> Int
                let beside (p) = (if p >= 1 then 1 else 2) + (if p == 2 then 1 else 2)

                behavior under : (p: Int) -> Int
                let under (p) = (if p <= 0 then 1 else 2) + (if p == 0 then 1 else 2)

                behavior between : (p: Int) -> Int
                let between (p) = (if p == 1 then 1 else 2) + (if p < 1 / 2 then 1 else 2)

                behavior across : (p: Int, q: Int) -> Int
                let across (p, q) = (if q < 2 then 1 else 2) + (if q >= 3 * p then 1 else 2)

                behavior ranked : (r: Rank, p: Int, q: Int) -> Int
                let ranked (r, p, q) = (if r > Low then 1 else 2) + (if p > q then 1 else 2)

                behavior topped : (r: Rank) -> Int
                let topped (r) = (if r > Low then 1 else 2) + (if r <= High then 1 else 2)

                behavior facing : (p: Int) -> Int
                let facing (p) = List.sum(List.map(x -> if p / x > 0 then 1 else 2, [-1, 1]))

                behavior facingAt : (p: Int) -> Int
                let facingAt (p) = List.sum(List.map(x -> if x * p >= 0 then 1 else 2, [-1, 1]))

                behavior vanishing : (p: Int) -> Int
                let vanishing (p) = List.sum(List.map(x -> if p > p * x then 1 else 2, [0, 1, 2]))
                """), ModulePath.EMPTY, new ArrayList<>(), Adequacy.Asked.fullReport()));

        Map<String, Set<String>> combinations = new TreeMap<>();
        compilation.db().ask(new Adequacy.Meets("m")).value().forEach((behavior, meets) -> {
            MeasuredInput.MeasuredAxes axes = MeasuredInput.of(behavior,
                    compilation.db().ask(new Adequacy.Inputs("m")).value().get(behavior)
                            .reading(RuleReadings.of(compilation, "m")),
                    compilation.db().ask(new Adequacy.Divided("m", behavior)).value()).axes();
            combinations.put(behavior, InteractionCells.of(meets.interactions(), axes,
                            Budgets.generation().cellsPerGroup())
                    .groups().stream()
                    .flatMap(group -> IntStream.range(0, group.size())
                            .filter(index -> group.at(index) != null)
                            .mapToObj(index -> cameOut(group.settlesAt(index))))
                    .collect(Collectors.toCollection(TreeSet::new)));
        });

        assertEquals(new TreeMap<>(Map.ofEntries(
                Map.entry("sum", Set.of("TT", "TF", "FF")),
                Map.entry("length", Set.of("TT", "FF")), // the one line, for either element
                Map.entry("total", Set.of("TT", "TF", "FF")),
                Map.entry("whole", Set.of("TT", "TF", "FF")),
                Map.entry("thirds", Set.of("TTT", "TTF", "FFF")), // none between two thirds
                Map.entry("halves", Set.of("FT", "FF")), // none at a half
                Map.entry("once", Set.of("TT", "TF", "FF")),
                Map.entry("scaled", Set.of("TF", "FT", "FF")),
                Map.entry("beside", Set.of("TT", "TF", "FF")),
                Map.entry("under", Set.of("TT", "TF", "FF")),
                Map.entry("between", Set.of("TF", "FT", "FF")),
                Map.entry("across", Set.of("TT", "TF", "FT", "FF")),
                Map.entry("ranked", Set.of("TT", "TF", "FT", "FF")),
                Map.entry("topped", Set.of("TT", "FT")), // none above the last
                Map.entry("facing", Set.of("TF", "FT", "FF")), // one line, two sides of it
                Map.entry("facingAt", Set.of("TT", "TF", "FT")),
                Map.entry("vanishing", Set.of("TF", "FT", "FF")))), // no decision with one
                combinations);
    }

    /** Which way each comparison of a combination came out, in the order they are made. */
    private static String cameOut(List<souther.compiler.reading.Condition> settled) {
        return settled.stream()
                .map(each -> each instanceof souther.compiler.reading.Condition.Side side
                        ? side.held() ? "T" : "F" : "?")
                .collect(Collectors.joining());
    }
}
