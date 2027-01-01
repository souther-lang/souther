package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The elements of a list are given their shares of a total at one field and kept apart at another,
 * which stands inside a case of a sum the total's field is no part of. Which case that is cannot be
 * stated along the way to the total's field, and the search says so and ends: it neither fails nor
 * takes the rule for one no row meets.
 */
class ACaseBesideATotalsOwnPathIsNotStatedAlongItTest {

    @Test
    void aRuleSuchARowWouldMeetIsNotExcluded() {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.excludedIn("""
                module probe

                data Named = { id: Int }
                data A = { ...Named, p: Int }
                data B = { ...Named, q: Int }
                data Kind = A | B
                data Inner = { kind: Kind }
                data Item = { inner: Inner, n: Int }
                data Items = List<Item>
                    invariant List.allDistinctBy(x -> x.inner.kind.id, value)

                behavior f : (items: Items) -> Bool
                let f (items) =
                    if List.sum(List.map(x -> x.n, items.value)) == 13
                    then true
                    else false
                """, "probe"));
    }
}
