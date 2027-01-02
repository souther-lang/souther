package souther.compiler.inputs;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * What the elements of a list written out add up to is a total of each run there is, and of no run
 * there is not: two elements kept by one question are there together or apart as its answer says.
 *
 * <p>Asked for the totals themselves and not the ends of them, so that one too many is seen.
 */
class ElementsAreTakenTogetherOnlyOnARunThatHasThemTest {

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "if p then [4] else [9]                                            ; 4 9",
            "both([(if p then [4] else []), (if p then [] else [9])])          ; 4 9",
            "both([List.filter(x -> p, [4]), List.filter(x -> Bool.not(p), [9])]) ; 4 9",
            "both([List.filter(x -> p, [4]), (if p then [] else [9])])        ; 4 9",
            "both([List.filter(x -> p, [1]), List.filter(x -> q, [2])])      ; 0 1 2 3",
            "List.filter(x -> q, if p then [1, 2] else [4])                   ; 0 3 4",
            "both([(match t with | C -> [1] | D | G -> [2]),"
                    + " (match t with | D -> [10] | C | G -> [20])])           ; 12 21 22"})
    void theTotalsAreThoseOfTheRuns(String list, String totals) {
        assertEquals(Arrays.stream(totals.split(" ")).map(Long::valueOf)
                .collect(Collectors.toCollection(TreeSet::new)), totalsOf(list));
    }

    private static Set<Long> totalsOf(String written) {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module demo

                data C
                data D
                data G
                data H = C | D | G

                behavior f : (p: Bool, q: Bool, t: H) -> List<Int>
                let f (p, q, t) = %s
                """.formatted(written.replaceAll("both\\((.*)\\)$", "List.flatMap(x -> x, $1)")),
                "Main"));
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked("demo")).value()
                .analysisBodies().get("f");
        RuleReadingSource rules = RuleReadings.of(compilation, "demo");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs("demo")).value().get("f");
        Denotation list = new Denotation(analysis.core(), InputReads.ofParametersWhereCallsStand(
                inputs.parameterReads(), inputs.declared(rules),
                ElementBindings.of(analysis, rules.newtypes()), inputs.dependencies()));
        List<ReadMeaning.There> elements = assertInstanceOf(
                WrittenOutElements.Walked.Each.class, WrittenOutElements.of(
                        list, rules.symbols(), rules.newtypes()))
                .thereWhere(kept -> ThereOn.of(kept, rules.symbols(), rules.newtypes()));
        return ThereTogether.of(elements, elements.stream()
                        .map(each -> Set.of(((Core.Int) Core.withoutStanding(
                                each.occurrence().value().value())).value())).toList(),
                new ThereTogether.Amounts<>(Set.of(0L),
                        (one, other) -> one.stream().flatMap(each -> other.stream()
                                .map(beside -> each + beside)).collect(Collectors.toSet()),
                        (one, other) -> Stream.of(one, other).flatMap(Set::stream)
                                .collect(Collectors.toSet())));
    }
}
