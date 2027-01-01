package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An element whose number is moved to come to a total is still a value of its type: the names worn
 * by the number, by the record holding it and by that record's own name are on it after the move.
 */
class AnElementMovedToATotalKeepsTheNamesItWearsTest {

    @Test
    void wornByTheNumberAndByTheRecordHoldingIt() {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.notShownIn("""
                module probe

                data Worn = Int
                data Twice = Worn
                data Held = { on: Bool, m: Twice }
                data Item = Held

                behavior f : (xs: List<Item>) -> Bool
                let f (xs) =
                    if List.sum(List.map(x -> x.value.m.value.value, xs)) == 13
                        && List.length(List.filter(x -> x.value.on, xs)) == 1
                    then true
                    else false
                """, "probe", TestDay.DATE));
    }
}
