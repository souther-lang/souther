package souther.compiler.query;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.BoundaryOutput;
import souther.compiler.partition.AnswersDemanded;
import souther.compiler.partition.Generator;
import souther.compiler.partition.StoodInAnswer;
import souther.compiler.types.LeafScalar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a row stands a dependency in with is a value the dependency could have answered: one its
 * type refuses is passed over, and the search goes on to another.
 *
 * <p>The first value written for two numbers is the same number twice, so a rule that refuses equal
 * numbers refuses it, and there is a row only where the search went on.
 */
class AnAnswerItsTypeRefusesIsNotStoodInWithTest {

    /**
     * The search for a rule's row and the fill each go on past the value refused: the decision is
     * the first's, and the two values of the input are the second's. The answer is a union, so that
     * the case with a rule is held to it as a value of the union.
     */
    @Test
    void aValueTheTypeRefusesIsPassedOverForOneItAdmits() {
        Db db = checked("""
                module m

                data Range = { low: Int, high: Int }
                    invariant high > low
                data Missing

                behavior load : () -> Range | Missing

                behavior find : (asked: Bool) -> Bool
                    depends on load
                let find (asked, load) =
                    match load() with
                        | Range -> asked
                        | Missing -> false
                """);
        Set<String> admitted = Set.of("Range { low = 0, high = 1 }", "Missing");

        assertEquals(admitted, db.ask(new Adequacy.DecisionSearch("m", "find")).value().values()
                .stream().map(each -> each.answer().settlement().requirement())
                .map(each -> ((RuleRequirement.Required) each).stoodBy().answers())
                .map(AnAnswerItsTypeRefusesIsNotStoodInWithTest::written)
                .collect(Collectors.toSet()));
        assertEquals(admitted, Adequacy.offeredFor(db, OfferingRequest.overTheModule("m"))
                .rowsByBehavior().get("find").stream()
                .map(each -> written(each.answers())).collect(Collectors.toSet()));
    }

    /**
     * Where no value the search writes is admitted, nothing stands in for the dependency, and that
     * is what is said.
     *
     * <p>Not that a table is wanted: the way asks nothing of the dependency, so no two calls have
     * to be answered apart, and a table would want the very value that was not found.
     */
    @Test
    void anAnswerNoValueWasFoundForIsNotSaidToWantATable() {
        Db db = checked("""
                module m

                data Month = { from: Date, to: Date }
                    invariant Date.daysBetween(from, to) == 30

                behavior load : () -> Month

                behavior find : () -> Month
                    depends on load
                let find (load) = load()
                """);

        assertEquals(List.of(Generator.UnresolvedCombination.Reason
                .NOTHING_STANDS_IN_FOR_A_DEPENDENCY),
                db.ask(new Adequacy.DecisionSearch("m", "find")).value().values().stream()
                        .map(each -> (RuleSearch.CameToNothing)
                                each.answer().settlement().search())
                        .flatMap(each -> each.ways().stream())
                        .map(each -> each.why().reason()).toList());
    }

    /**
     * A dependency nothing is asked of is looked for a value once, however many points of the input
     * a row is looked for at. Where every value is refused the looking goes to its end, and what it
     * comes to is the same at each.
     */
    @Test
    void aValueNothingIsAskedOfIsLookedForOnce() {
        Db db = checked("""
                module m

                behavior load : () -> Int

                behavior find : () -> Int
                    depends on load
                let find (load) = load()
                """);
        List<BoundaryOutput> looked = new ArrayList<>();
        AnswersForARule answers = new AnswersForARule(RequiredDependencies.of(db, "m", "find"),
                Map.of(), db.ask(new Names.FakeTables("m")).value(), Map.of(), answered -> {
                    looked.add(answered);
                    return Generator.CandidateCheck.ANY;
                });

        answers.of(AnswersDemanded.NOTHING);
        answers.of(AnswersDemanded.NOTHING);

        assertEquals(List.of(new BoundaryOutput.Scalar(LeafScalar.INT)), looked);
    }

    private static String written(List<StoodInAnswer> answers) {
        return ((StoodInAnswer.OnTheRow) answers.getFirst()).value().text();
    }

    private static Db checked(String source) {
        Compilation compilation = Compilation.ofSource(source, "Main");
        compilation.measure(Adequacy.Asked.fullReport());
        return ACompiledModel.checks(compilation).db();
    }
}
