package souther.compiler.inputs;

import org.junit.jupiter.api.Test;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
                Requirements got = together.requirements();
                assertEquals(folded, got, sequence::toString);
                // A map compares without its order, and the order is the one a reason reads in.
                assertEquals(List.copyOf(folded.refinements().keySet()),
                        List.copyOf(got.refinements().keySet()), sequence::toString);
            } else {
                conflicts++;
            }
        }
        assertTrue(conflicts > 0, "some sequence meets a conflict");
    }

    /**
     * What each put together comes to, written out rather than read off a merge, which puts two
     * together the same way: the cases two leave at one position are the ones both leave, a name
     * moves under the case chosen beside it, and the positions are in the order they were first
     * required where they now stand.
     */
    @Test
    void whatTheyComeToIsWhatEachRequires() {
        Refinement a = named("a");
        Refinement b = named("b");
        Refinement c = named("c");
        Requirements.Together together = new Requirements.Together();
        assertNull(together.add(Requirements.NONE.and(SIDE, CasesLeft.ofEach(List.of(a, b, c)))));
        assertNull(together.add(Requirements.of(LEAD.then("flag").refine(ONE), List.of(
                new NameReach.Crossing(LEAD, "flag", OTHER, LEAD.refine(OTHER).then("flag"))))));
        assertNull(together.add(Requirements.NONE.and(SIDE, CasesLeft.ofEach(List.of(b, c)))));
        assertNull(together.add(Requirements.NONE.and(LEAD, OTHER)));
        Requirements got = together.requirements();
        Map<TermPath, CasesLeft> expected = new LinkedHashMap<>();
        expected.put(SIDE, CasesLeft.ofEach(List.of(b, c)));
        // Moved when the case is chosen, so it stands after the case that moved it.
        expected.put(LEAD, CasesLeft.of(OTHER));
        expected.put(LEAD.refine(OTHER).then("flag"), CasesLeft.of(ONE));
        assertEquals(List.copyOf(expected.entrySet()), List.copyOf(got.refinements().entrySet()));
        assertEquals(List.of(), got.crossings());
    }

    /** A value read is its own: what is added after it is in the next one read, and not in it. */
    @Test
    void aValueReadIsNotChangedByWhatIsAddedAfter() {
        Requirements.Together together = new Requirements.Together();
        together.add(Requirements.NONE.and(LEAD, ONE));
        Requirements before = together.requirements();
        together.add(Requirements.NONE.and(SIDE, OTHER));
        assertEquals(Requirements.NONE.and(LEAD, ONE), before);
        assertEquals(Requirements.NONE.and(LEAD, ONE).and(SIDE, OTHER), together.requirements());
    }

    /**
     * After a conflict every add answers it, and there is no value to read: neither where the two
     * met at a position directly, with part of what came in already put down, nor where a name was
     * taken from above a case and met something under it.
     */
    @Test
    void aConflictEndsWhatIsPutTogether() {
        Requirements atTheName = Requirements.of(LEAD.then("flag").refine(ONE), List.of(
                new NameReach.Crossing(LEAD, "flag", OTHER, LEAD.refine(OTHER).then("flag"))));
        List<List<Requirements>> conflicting = List.of(
                List.of(Requirements.NONE.and(LEAD, ONE),
                        Requirements.NONE.and(SIDE, ONE).and(LEAD, OTHER)),
                List.of(LEAD.refine(OTHER).then("flag").refine(OTHER).requirements(),
                        atTheName, Requirements.NONE.and(LEAD, OTHER)));
        for (List<Requirements> sequence : conflicting) {
            Requirements.Together together = new Requirements.Together();
            Requirements.Merge.Conflict found = null;
            for (Requirements each : sequence) {
                found = together.add(each);
            }
            assertNotNull(found, sequence::toString);
            assertSame(found, together.add(Requirements.NONE), sequence::toString);
            assertSame(found, together.add(Requirements.NONE.and(TermPath.of("far"), ONE)),
                    sequence::toString);
            assertThrows(IllegalStateException.class, together::requirements, sequence::toString);
        }
    }

    /** A case of a sum at {@code side}, of which the test names three. */
    private static Refinement named(String leaf) {
        return Refinement.of(new Case.SumCase(TypeSymbols.declared(new TypeKey("probe", leaf)),
                true));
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
