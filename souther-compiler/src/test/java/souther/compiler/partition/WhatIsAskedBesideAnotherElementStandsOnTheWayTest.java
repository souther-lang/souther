package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.types.BinOp;
import souther.compiler.types.ModelOccurrence;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * A condition on a parameter is on the way to what comes after it, whichever elements of a
 * container the conditions beside it read.
 *
 * <p>Every model here gets to {@code p == false} only past {@code p}, so nothing brings it out
 * true. That one run reads {@code x} and another {@code y}, two names for elements of one list, is
 * nothing to {@code p}.
 */
class WhatIsAskedBesideAnotherElementStandsOnTheWayTest {

    /** Two ways to one condition, each past {@code p} and a comparison of an element, one of
     *  {@code x} and the other of {@code x} or of {@code y}. */
    @Test
    void aConditionTwoWaysLeadToIsPastWhatBothAreOf() {
        for (String other : List.of("x", "y")) {
            assertNeverHolds("(p && x > 0 && c) || (p && " + other + " < 0 && c)");
        }
    }

    /** One condition of several ways, each past {@code p}. */
    @Test
    void aConditionOfSeveralWaysIsPastWhatEachIsOf() {
        assertNeverHolds("((p && x > 0) || (p && y < 0)) && c");
    }

    private static void assertNeverHolds(String condition) {
        Compilation compilation = ACompiledModel.answered("""
                module probe.names

                behavior asked : (xs: List<Int>, p: Bool) -> Bool
                let asked (xs, p) = List.any(x -> List.any(y -> {
                    let c = p == false
                    if %s then true else false
                }, xs), xs)
                """.formatted(condition));
        String module = compilation.modules().getFirst();
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        Bodies.Elaborated checked = compilation.db().ask(new Bodies.Checked(module)).value();
        InputDomain inputs =
                compilation.db().ask(new Adequacy.Inputs(module)).value().get("asked");
        AnalysisBody analysis = checked.analysisBodies().get("asked");
        GuardThresholds.Guards guards = ThresholdFixtures.guardsOf("asked", analysis,
                checked.behaviorBodies().get("asked"), checked.plan(), inputs, rules);
        Set<ModelOccurrence> asked = new HashSet<>();
        comparedForEquality(analysis.core(), asked);
        assertEquals(1, asked.size());
        assertInstanceOf(HeldOutcome.Bringing.NoValueCanStandThere.class,
                guards.reaching().heldAt(asked.iterator().next(), true,
                        inputs.reading(rules).quantities().region()), condition);
    }

    private static void comparedForEquality(Core e, Set<ModelOccurrence> into) {
        if (e instanceof Core.Binary compared && compared.op() == BinOp.EQ) {
            into.add(ModelOccurrence.statedAt(compared.occurrence()).orElseThrow());
        }
        Core.forEachChild(e, child -> comparedForEquality(child, into));
    }
}
