package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ReadersOfAGraph;
import souther.compiler.meaning.WhyNotTaken;
import souther.test.ClosedWorldContract;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every reader of the conditions on a way asks each condition once, however many alternatives hold
 * it.
 *
 * <p>A condition of several ways holds the conditions of its alternatives, and a name used twice
 * puts one in two of them, so the conditions on a way are a graph and the ways down a chain of
 * them are two to its length ({@link ReadersOfAGraph}). Asked of a chain of conditions each holding
 * the one before it in both alternatives, as a way and as a condition.
 */
@ClosedWorldContract
class EveryReaderOfAWayAsksEachConditionOnceTest {

    /** Readers whose work is the ways down, which is what they are for. */
    private static final Map<String, String> BY_THEIR_NATURE = Map.of(
            "OnTheWay$OneOf.toString", "the text of the condition",
            "WayToTheBorder.toString", "the text of the way, as long as the ways down to its parts");

    /** How many readers are asked at least, so that finding none is not a pass. */
    private static final int AT_LEAST_ASKED = 5;

    private static ConditionOccurrence condition(String mine, int which) {
        return new ConditionOccurrence(mine, ConditionOccurrence.Reading.DECIDING, which);
    }

    private static ConditionReportAnchor anchor(String mine, int which) {
        return new ConditionReportAnchor.WhereTheReadingMetIt("example.ruled",
                condition(mine, which));
    }

    private static OnTheWay.Declined declined(String mine, int which) {
        return new OnTheWay.Declined(condition(mine, which), anchor(mine, which),
                new WhyNotTaken.OutsideDomain(WhyNotTaken.DomainLimit.A_QUANTITY_ON_NO_ORDER));
    }

    /** Each condition of {@code mine} holds the one before it in both alternatives, and its own in
     *  one. */
    private static OnTheWay chainOf(String mine, int length) {
        OnTheWay held = declined(mine, 0);
        for (int at = 1; at <= length; at++) {
            held = OnTheWay.OneOf.of(condition(mine, at), anchor(mine, at),
                    List.of(List.of(held), List.of(held, declined(mine, at))), Optional.empty());
        }
        return held;
    }

    @Test
    void noReaderOfTheConditionsOnAWayGoesDownEveryWayToThem() throws Exception {
        ReadersOfAGraph.Findings found = ReadersOfAGraph.askEach(List.of(
                new ReadersOfAGraph.Chain("conditions", OnTheWay.class,
                        EveryReaderOfAWayAsksEachConditionOnceTest::chainOf),
                new ReadersOfAGraph.Chain("a way of conditions", WayToTheBorder.class,
                        (mine, length) -> new WayToTheBorder(List.of(chainOf(mine, length))))),
                BY_THEIR_NATURE);

        assertEquals(Set.of(), found.slow());
        assertTrue(found.answered().size() >= AT_LEAST_ASKED, found.answered().size() + " readers asked");
    }
}
