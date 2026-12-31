package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.SearchRegion;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.types.BinOp;
import souther.compiler.types.ModelOccurrence;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What stands on the way to a condition is each condition before it, of the element it reads,
 * whichever elements of a container the conditions beside it read.
 *
 * <p>Each condition said here never to hold is reached only past what it contradicts. That the runs
 * to it read {@code x} and {@code y}, two names for elements of one list, is nothing to that.
 */
class WhatIsAskedBesideAnotherElementStandsOnTheWayTest {

    /** Two ways to one condition, each past {@code p} and a comparison of an element, one of
     *  {@code x} and the other of {@code x} or of {@code y}. */
    @Test
    void aConditionTwoWaysLeadToIsPastWhatBothAreOf() {
        for (String other : List.of("x", "y")) {
            assertNeverHolds("Int", "p == false",
                    "(p && x > 0 && last) || (p && " + other + " < 0 && last)");
        }
    }

    /** One condition of several ways, each past {@code p}. */
    @Test
    void aConditionOfSeveralWaysIsPastWhatEachIsOf() {
        assertNeverHolds("Int", "p == false", "((p && x > 0) || (p && y < 0)) && last");
    }

    /** What is asked of an element past where two ways met is asked of it, whichever element the
     *  ways read: {@code x} is true here, so past the third condition {@code p} is. */
    @Test
    void whatIsAskedOfAnElementPastWhereTwoWaysMetStands() {
        for (String other : List.of("x", "y")) {
            assertNeverHolds("Bool", "p == false",
                    "(x || " + other + " == false) && x && (x == false || p) && last");
        }
    }

    /** That one of two elements is true, past the one being false, is that the other is: what two
     *  names say at one position is two things said. */
    @Test
    void whatTwoNamesSayAtOnePositionIsTwoThingsSaid() {
        assertNeverHolds("Bool", "x == false", "y == false && (x || y) && last");
    }

    /** Each container read through two names in turn: twice the containers are twice what stands
     *  on the way, and not the ways the names can be shared out in. */
    @Test
    void whatStandsOnTheWayGrowsWithTheContainersAndNotWithTheirNames() {
        int less = entriesPast(2);
        int more = entriesPast(4);
        assertTrue(more <= 2 * less, () -> less + " and then " + more);
    }

    private static int entriesPast(int containers) {
        StringBuilder names = new StringBuilder();
        StringBuilder first = new StringBuilder("p");
        StringBuilder steps = new StringBuilder();
        StringBuilder close = new StringBuilder();
        for (int at = 1; at <= containers; at++) {
            names.append("List.any(x%1$d -> List.any(y%1$d -> ".formatted(at));
            first.append(" && x%d > 5".formatted(at));
            steps.append("    let a%1$d = (x%1$d > 0 && a%2$d) || (y%1$d < 0 && a%2$d)\n"
                    .formatted(at, at - 1));
            close.append(", s%1$d), s%1$d)".formatted(containers + 1 - at));
        }
        List<String> lists = IntStream.rangeClosed(1, containers).mapToObj(at -> "s" + at)
                .toList();
        Asked asked = asked("""
                module probe.names

                behavior asked : (%s, p: Bool, q: Bool) -> Bool
                let asked (%s, p, q) = %s{
                    let a0 = %s
                %s    if a%d && q == true then true else false
                }%s
                """.formatted(
                lists.stream().map(each -> each + ": List<Int>").collect(Collectors.joining(", ")),
                String.join(", ", lists), names, first, steps, containers, close));
        int[] entries = {0};
        asked.guards().reaching().byOutcome().get(asked.last()).forEach(met ->
                OnTheWay.eachOnce(met.assumed(), _ -> entries[0]++));
        return entries[0];
    }

    /** {@code last}, a comparison for equality, is brought out true by nothing where the fork asks
     *  {@code condition} of two elements of a list of {@code of}. */
    private static void assertNeverHolds(String of, String last, String condition) {
        Asked asked = asked("""
                module probe.names

                behavior asked : (xs: List<%s>, p: Bool) -> Bool
                let asked (xs, p) = List.any(x -> List.any(y -> {
                    let last = %s
                    if %s then true else false
                }, xs), xs)
                """.formatted(of, last, condition));
        assertInstanceOf(HeldOutcome.Bringing.NoValueCanStandThere.class,
                asked.guards().reaching().heldAt(asked.last(), true, asked.declarations()),
                condition);
    }

    private static Asked asked(String model) {
        Compilation compilation = ACompiledModel.answered(model);
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        Bodies.Elaborated checked = compilation.db().ask(new Bodies.Checked(module)).value();
        InputDomain inputs =
                compilation.db().ask(new Adequacy.Inputs(module)).value().get("asked");
        AnalysisBody analysis = checked.analysisBodies().get("asked");
        List<ModelOccurrence> compared = new ArrayList<>();
        comparedForEquality(analysis.core(), compared);
        return new Asked(ThresholdFixtures.guardsOf("asked", analysis,
                checked.behaviorBodies().get("asked"), checked.plan(), inputs, rules),
                compared.getFirst(), inputs.reading(rules).quantities().region());
    }

    private static void comparedForEquality(Core e, List<ModelOccurrence> into) {
        if (e instanceof Core.Binary compared && compared.op() == BinOp.EQ) {
            into.add(ModelOccurrence.statedAt(compared.occurrence()).orElseThrow());
        }
        Core.forEachChild(e, child -> comparedForEquality(child, into));
    }

    /** What reading a model came to, with the comparison for equality it writes first. */
    private record Asked(GuardThresholds.Guards guards, ModelOccurrence last,
                         SearchRegion declarations) {}
}
