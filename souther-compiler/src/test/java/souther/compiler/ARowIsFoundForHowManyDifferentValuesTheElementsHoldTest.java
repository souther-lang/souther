package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A row is found for how many different values the elements of a container hold, however the number
 * is written and whatever else the container is asked beside it.
 */
class ARowIsFoundForHowManyDifferentValuesTheElementsHoldTest {

    private static void everyRuleIsTaken(String field, String container, String condition) {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.notShownIn("""
                module probe

                data Item = { k: %s, n: Int, on: Bool }

                behavior f : (xs: %s<Item>) -> Bool
                let f (xs) = if %s then true else false
                """.formatted(field, container, condition), "probe", TestDay.DATE), condition);
    }

    @Test
    void writtenAsTheSizeOfAMappedSet() {
        everyRuleIsTaken("Int", "Set", "Set.size(Set.map(x -> x.k, xs)) == 1");
    }

    @Test
    void writtenAsTheSizeOfASetMadeFromAList() {
        everyRuleIsTaken("Int", "List", "Set.size(Set.fromList(List.map(x -> x.k, xs))) == 2");
    }

    @Test
    void writtenAsAWalkThatInsertsEach() {
        everyRuleIsTaken("Int", "List",
                "Set.size(List.fold((acc, x) -> Set.insert(x.k, acc), Set.empty, xs)) == 2");
    }

    /** Elements of a set that hold one value differ in something else, and there are more ways of
     *  choosing three of them than are looked through one by one. */
    @Test
    void besideTheSizeOfTheSet() {
        everyRuleIsTaken("Int", "Set",
                "Set.size(Set.map(x -> x.k, xs)) == 1 && Set.size(xs) == 3");
    }

    @Test
    void besideHowManyMeetAStatement() {
        everyRuleIsTaken("Int", "Set", "Set.size(Set.map(x -> x.k, xs)) == 1"
                + " && Set.size(Set.filter(x -> x.on, xs)) == 2");
    }

    @Test
    void ofTheElementsAStatementKeeps() {
        everyRuleIsTaken("Int", "Set",
                "Set.size(Set.map(x -> x.k, Set.filter(x -> x.on, xs))) == 1");
    }

    /** A value with no number to be found at, read back from the row as the value it is. */
    @Test
    void ofDates() {
        everyRuleIsTaken("Date", "List", "Set.size(Set.fromList(List.map(x -> x.k, xs))) == 2");
    }

    @Test
    void ofOptionals() {
        everyRuleIsTaken("Int?", "List", "Set.size(Set.fromList(List.map(x -> x.k, xs))) == 2");
    }

    @Test
    void ofLists() {
        everyRuleIsTaken("List<Int>", "List",
                "Set.size(Set.fromList(List.map(x -> x.k, xs))) == 2");
    }
}
