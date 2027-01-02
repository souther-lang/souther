package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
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

    /** Every element failing asks each answer to fail, which is a demand on each of them. */
    @Test
    void severalAnswersFailingTogetherIsADemandOnEach() {
        List<AnswersDemanded> demands = DecisionReadings.of(
                        modelAsking("if List.any(x -> b(x) || n > 5, [1, 2]) then 1 else 2"), "m")
                .found().stream().map(DecisionReading.Ruled::demands)
                .filter(each -> each.declined().isEmpty()).toList();
        assertTrue(demands.stream().anyMatch(each -> each.byAnswer().size() == 2),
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
