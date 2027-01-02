package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.BorderAssessment;
import souther.compiler.query.Compilation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a closure asks is one question for every application that answers it alike, and one for each
 * that may answer it apart. A condition over the input that reads no element is answered once for
 * the whole list, as the condition of an {@code if} around the list is; what a dependency answers is
 * answered again on every application, whatever the application is handed.
 */
class AQuestionIsAskedOnceOnEachApplicationThatMayAnswerItApartTest {

    /** As many elements as no reading taking each of them both ways would get through. */
    private static final String NINE = "[1, 2, 3, 4, 5, 6, 7, 8, 9]";

    @Test
    void aFilterThatReadsNoElementIsTheChoiceAroundTheList() {
        assertEquals(rulesOf("if (if p then 9 else 0) > n then 1 else 2"),
                rulesOf("if List.length(List.filter(x -> p, " + NINE + ")) > n then 1 else 2"));
    }

    @Test
    void aChoiceInAClosureThatReadsNoElementIsTheChoiceAroundTheList() {
        assertEquals(rulesOf("if (if p then 45 else 0) > n then 1 else 2"),
                rulesOf("if List.sum(List.map(x -> if p then x else 0, " + NINE
                        + ")) > n then 1 else 2"));
    }

    /** One filter keeps what the other drops, so the two lengths come to one on every run. */
    @Test
    void oneQuestionAskedByTwoFiltersIsAnsweredOnceForBoth() {
        assertEquals(1, rulesOf("if List.length(List.filter(x -> p, [1]))"
                + " + List.length(List.filter(x -> p == false, [1])) == 1 then 1 else 2").size());
    }

    /** Two askings of a dependency may come apart, though one closure makes both. */
    @Test
    void whatADependencyAnswersIsAskedAgainByEachOperationAClosureIsHandedTo() {
        assertEquals(2, rulesAsking("""
                {
                    let f = x -> b(x)
                    if List.length(List.filter(f, [1])) + List.length(List.filter(f, [1])) == 1
                    then 1 else 2
                }""").size());
    }

    /** And by one operation, of two elements that are one value. */
    @Test
    void whatADependencyAnswersIsAskedAgainOfEachElement() {
        assertEquals(2, rulesAsking(
                "if List.length(List.filter(x -> b(x), [1, 1])) == 1 then 1 else 2").size());
    }

    /** An operation applies a closure where the operation is, and not where the closure was named: on
     *  each of the elements around it, which here are one value. */
    @Test
    void aClosureNamedOutsideAWalkIsAppliedAgainOnEachElementOfIt() {
        assertEquals(2, rulesAsking("""
                {
                    let f = x -> b(x)
                    if List.length(List.filter(y -> List.any(f, [y]), [1, 1])) == 1 then 1 else 2
                }""").size());
    }

    /** As it does one applied to what an option holds, which is one value and one application of
     *  each operation. */
    @Test
    void aClosureNamedOnceIsAppliedByEachOperationOnAnOption() {
        String asked = "Option.withDefault(false, Option.map(f, Some(n)))";
        assertEquals(2, rulesAsking("""
                {
                    let f = x -> b(x)
                    if %s == %s then 1 else 2
                }""".formatted(asked, asked)).size());
    }

    /** What a closure answered two elements is not one value because it is one expression. */
    @Test
    void whatAClosureAnsweredTwoElementsIsNotOneValue() {
        assertEquals(2, rulesComparingTwoOf("List.map(x -> x + 1, xs)"));
    }

    /** Nor is it where the closure reads no element, and asks for each. */
    @Test
    void whatADependencyAnsweredForTwoElementsIsNotOneValue() {
        assertEquals(2, rulesComparingTwoOf("List.map(x -> k(n), xs)"));
    }

    /** What a closure chose its answer by and what is said of the answer are of one element: each
     *  way of the choice draws the line of the comparison where that way puts it. */
    @Test
    void whatAClosureAnsweredByIsOfTheElementTheAnswerIsOf() {
        Compilation compilation = ACompiledModel.answered("""
                module demo

                behavior m : (hs: List<Int>, ns: List<Int>) -> List<Int>
                let m (hs, ns) = List.filter(d -> List.any(h -> h == d, hs),
                    List.map(x -> if x >= 1 then x else x + 1, ns))
                """);
        List<String> lines = compilation.db().ask(new Adequacy.Boundaries("demo", "m")).value()
                .stream().filter(line -> line.left().equals("hs[*]"))
                .map(BorderAssessment::value).toList();
        assertTrue(lines.containsAll(List.of("ns[*]", "ns[*] + 1")), lines::toString);
    }

    /** Every element failing asks each answer to fail, which is a demand on each of them. */
    @Test
    void severalAnswersFailingTogetherIsADemandOnEach() {
        List<AnswersDemanded> demands = DecisionReadings.of(
                        modelAsking("if List.any(x -> b(x) || n > 5, [1, 2]) then 1 else 2"), "m")
                .found().stream().map(DecisionReading.Ruled::demands)
                .filter(each -> each.declined().isEmpty()).toList();
        assertTrue(demands.stream().anyMatch(each -> each.stated().stream()
                        .map(AnswerDemand::of).distinct().count() == 2),
                () -> "the way both fail: " + demands);
    }

    /** A total of a list written out is what its elements come to added up, whatever settled them
     *  on the way to it, so a run is known to get past the second of two as past the first. */
    @Test
    void aTotalIsHeldByWhatEachElementComesToWhereAQuestionSettledThem() {
        String total = "List.sum(List.map(x -> if p then x else 0, [1, 2]))";
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource(
                modelOf("if " + total + " * " + total + " > n then 1 else 2"), "Main"));
        assertEquals(List.of(), List.copyOf(compilation.db().ask(new Adequacy.Divided("demo", "m"))
                .value().stopsShown()));
    }

    /** The rules of {@code body}, over the input alone. */
    private static List<DecisionRule> rulesOf(String body) {
        return DecisionReadings.readToTheEnd(modelOf(body), "m");
    }

    /** The rules of {@code body}, which asks {@code b}. */
    private static List<DecisionRule> rulesAsking(String body) {
        return DecisionReadings.readToTheEnd(modelAsking(body), "m");
    }

    /** How many ways there are through a choice on whether some element of {@code list} is under
     *  another. */
    private static int rulesComparingTwoOf(String list) {
        boolean asks = list.contains("k(");
        return DecisionReadings.of("""
                module demo

                behavior k : (x: Int) -> Int

                behavior m : (n: Int, xs: List<Int>) -> Int%s
                let m (n, xs%s) = {
                    let ys = %s
                    if List.any(v -> List.any(w -> v < w, ys), ys) then 1 else 2
                }
                """.formatted(asks ? " depends on k" : "", asks ? ", k" : "", list), "m")
                .found().size();
    }

    private static String modelOf(String body) {
        return """
                module demo

                behavior m : (n: Int, p: Bool) -> Int
                let m (n, p) =\s""" + body + "\n";
    }

    private static String modelAsking(String body) {
        return """
                module demo

                behavior b : (x: Int) -> Bool

                behavior m : (n: Int) -> Int depends on b
                let m (n, b) =\s""" + body + "\n";
    }
}
