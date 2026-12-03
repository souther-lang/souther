package souther.compiler.inputs;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Requirements put together one after another in one place come to what merging them one at a time
 * comes to, and stop at the same one with the same conflict; and asking whether two hold together
 * answers what merging them does.
 *
 * <p>Every sequence of up to three out of a handful that between them move a name under a case,
 * leave two names still to move, conflict once a name has moved, conflict at a position directly,
 * repeat one another, and require nothing — which are the ways a merge can go.
 */
class PuttingRequirementsTogetherInOnePlaceIsMergingThemOneAtATimeTest {

    private static final TermPath LEAD = TermPath.of("lead");
    private static final TermPath SIDE = TermPath.of("side");
    private static final Refinement ONE = Refinement.of(new Case.Presence(true));
    private static final Refinement OTHER = Refinement.of(new Case.Presence(false));

    private static final List<Requirements> SOME = List.of(
            Requirements.NONE,
            Requirements.of(LEAD.then("flag").refine(ONE), List.of(
                    new NameReach.Crossing(LEAD, "flag", ONE, LEAD.refine(ONE).then("flag")),
                    new NameReach.Crossing(LEAD, "flag", OTHER, LEAD.refine(OTHER).then("flag")))),
            Requirements.NONE.and(LEAD, OTHER),
            Requirements.of(SIDE.then("mark").refine(OTHER), List.of(
                    new NameReach.Crossing(SIDE, "mark", OTHER, SIDE.refine(OTHER).then("mark")))),
            LEAD.refine(OTHER).then("flag").refine(OTHER).requirements(),
            Requirements.NONE.and(LEAD, ONE));

    @Test
    void everySequenceComesToWhatMergingItOneAtATimeDoes() {
        int conflicts = 0;
        for (List<Requirements> sequence : sequences(3)) {
            Requirements.Merge.Conflict expected = null;
            Requirements folded = Requirements.NONE;
            Requirements.Together together = new Requirements.Together();
            for (Requirements next : sequence) {
                Requirements.Merge merge = folded.merge(next);
                Requirements.Merge.Conflict got = together.add(next);
                if (merge instanceof Requirements.Merge.Conflict conflict) {
                    expected = conflict;
                    assertEquals(conflict, got, sequence::toString);
                    break;
                }
                assertNull(got, sequence::toString);
                folded = ((Requirements.Merge.Merged) merge).requirements();
            }
            if (expected == null) {
                assertEquals(folded, together.requirements(), sequence::toString);
            } else {
                conflicts++;
            }
        }
        assertTrue(conflicts > 0, "some sequence meets a conflict");
    }

    @Test
    void whetherTwoHoldTogetherIsWhetherTheyMerge() {
        for (Requirements one : SOME) {
            for (Requirements other : SOME) {
                assertEquals(one.merge(other) instanceof Requirements.Merge.Merged,
                        one.compatibleWith(other), () -> one + " and " + other);
            }
        }
    }

    /** A side that adds nothing leaves the other as it is, and builds no new value for it. */
    @Test
    void whatAddsNothingIsTheOtherAsItStands() {
        for (Requirements one : SOME) {
            assertEquals(one, merged(one.merge(Requirements.NONE)));
            assertEquals(one, merged(Requirements.NONE.merge(one)));
            assertEquals(one, merged(one.merge(one)));
        }
    }

    private static Requirements merged(Requirements.Merge merge) {
        return assertInstanceOf(Requirements.Merge.Merged.class, merge).requirements();
    }

    private static List<List<Requirements>> sequences(int longest) {
        List<List<Requirements>> out = new ArrayList<>();
        List<List<Requirements>> shorter = List.of(List.of());
        for (int length = 1; length <= longest; length++) {
            List<List<Requirements>> longer = new ArrayList<>();
            for (List<Requirements> each : shorter) {
                for (Requirements next : SOME) {
                    List<Requirements> one = new ArrayList<>(each);
                    one.add(next);
                    longer.add(List.copyOf(one));
                }
            }
            out.addAll(longer);
            shorter = longer;
        }
        return out;
    }
}
