package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.query.RuleRequirement;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What an operation means of a list does not turn on where the list stands.
 *
 * <p>The same condition over a list the input holds and over one a dependency answered is searched
 * for a row of each rule of the way, and each rule comes to the same: a row a run was seen to take
 * it with, or a row composed short of what the way asks. A shape one of them reads and the other
 * does not is a meaning written twice — which is what made a filter over an answer unread, and what
 * this holds the two to.
 *
 * <p>Only the shapes the two agree on. A shape they part on is a limit of one of them that is not a
 * rule of the language, and holding it here would hold the limit.
 */
class TheSameStatementIsComposedWhereverTheListStandsTest {

    private static final String AN_ANSWER = """
            module p

            data Cat = A | B
            data Sched = List<Int>
            data Yes
            data No
            data Answer = Yes | No

            behavior sched1 : (c: Cat) -> Sched
            """;

    private static final String OVER_AN_ANSWER = """

            behavior %1$s : (c: Cat, on: Int) -> Answer
                depends on sched1
            let %1$s (c, on, sched1) = if %2$s then Yes else No
            """;

    private static final String THE_INPUT = """
            module q

            data Yes
            data No
            data Answer = Yes | No
            """;

    private static final String OVER_THE_INPUT = """

            behavior %1$s : (on: Int, xs: List<Int>) -> Answer
            let %1$s (on, xs) = if %2$s then Yes else No
            """;

    @Test
    void everyShapeIsSearchedTheSameWhereverItsListStands() {
        List<String> shapes = List.of(
                "List.any(x -> x <= on, LIST) || List.any(x -> x > 3, LIST)",
                "Bool.not(List.any(x -> x <= on, LIST))",
                "List.all(x -> x <= on, LIST)",
                "List.length(List.filter(x -> x <= on, LIST)) == 0",
                "List.length(List.filter(x -> x <= on, LIST)) >= on",
                "List.length(List.filter(x -> x <= 3, LIST)) < on",
                "List.any(x -> x <= 3, List.filter(y -> y > on, LIST))",
                "List.any(x -> x <= 3, List.reverse(LIST))",
                "List.isEmpty(LIST)",
                "List.length(LIST) + on >= 3",
                "List.length(LIST) * on >= 3",
                "List.length(List.distinct(LIST)) >= on",
                "List.any(x -> x == on, LIST)",
                "List.length(LIST) >= 1 && List.length(LIST) <= on",
                "List.any(x -> x <= on, LIST) && List.any(x -> x > on, LIST)",
                "List.length(List.map(x -> x + on, LIST)) >= 2",
                "List.any(x -> x <= on, List.map(y -> y + on, LIST))");
        List<String> parted = new ArrayList<>();
        boolean someRowWasFound = false;
        Compilation overAnAnswer = everyShape(AN_ANSWER, OVER_AN_ANSWER, shapes, "sched1(c).value");
        Compilation overTheInput = everyShape(THE_INPUT, OVER_THE_INPUT, shapes, "xs");
        for (int at = 0; at < shapes.size(); at++) {
            String shape = shapes.get(at);
            List<String> fromAnswer = kinds(overAnAnswer, "f" + at);
            List<String> fromInput = kinds(overTheInput, "f" + at);
            if (!fromAnswer.equals(fromInput)) {
                parted.add(shape + ": " + fromAnswer + " against " + fromInput);
            }
            someRowWasFound |= fromAnswer.contains("Required");
        }

        assertEquals(List.of(), parted,
                "a shape searched one way where the list is an answer and another where it is an"
                        + " input is an operation read twice");
        assertTrue(someRowWasFound, "and the shapes held to each other are ones a row was found for");
    }

    /** One module declaring {@code types} and a behavior for each of {@code shapes}, {@code f0} and
     *  on, asked of {@code list}: what a search comes to is said of the one behavior. */
    private static Compilation everyShape(String types, String behavior, List<String> shapes,
                                          String list) {
        StringBuilder model = new StringBuilder(types);
        for (int at = 0; at < shapes.size(); at++) {
            model.append(behavior.formatted("f" + at, shapes.get(at).replace("LIST", list)));
        }
        return ACompiledModel.measured(model.toString(), Adequacy.Asked.fullReport());
    }

    /** What the search came to for each rule of the way through {@code behavior}, in an order that
     *  is no rule's. */
    private static List<String> kinds(Compilation compilation, String behavior) {
        String module = compilation.modules().getFirst();
        return compilation.db().ask(new Adequacy.DecisionSearch(module, behavior)).value().values()
                .stream().map(each -> each.answer().settlement())
                .map(each -> each.requirement() instanceof RuleRequirement.Required
                        ? "Required" : each.requirement().getClass().getSimpleName())
                .sorted().toList();
    }
}
