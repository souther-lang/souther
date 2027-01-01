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
        everyRuleIsTakenOf("data Item = { k: %s, n: Int, on: Bool }".formatted(field),
                container + "<Item>", condition);
    }

    private static void everyRuleIsTakenOf(String declared, String input, String condition) {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.notShownIn("""
                module probe

                %s

                behavior f : (xs: %s) -> Bool
                let f (xs) = if %s then true else false
                """.formatted(declared, input, condition), "probe", TestDay.DATE), condition);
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

    /** What one container may hold is no bound on what several hold between them. */
    @Test
    void acrossContainersThatHoldOneElementEach() {
        everyRuleIsTakenOf("""
                data Box = { ks: List<Int> }
                    invariant List.length(ks) <= 1
                """, "List<Box>",
                "Set.size(Set.fromList(List.flatMap(x -> x.ks, xs))) == 2");
    }

    /** Two elements that are one value stand in two sets, and never in one. */
    @Test
    void acrossSetsThatHoldOneValueBetweenThem() {
        String every = "List.flatMap(x -> Set.toList(x.ks), xs)";
        everyRuleIsTakenOf("data Box = { ks: Set<Bool> }", "List<Box>",
                "Set.size(Set.fromList(%s)) == 2 && List.length(%s) == 3".formatted(every, every));
    }

    /** The containers are written under the names their types wear. */
    @Test
    void acrossSetsThatWearAName() {
        everyRuleIsTakenOf("""
                data Members = Set<Int>

                data Box = { members: Members }
                """, "List<Box>", "Set.size(Set.fromList(List.flatMap("
                        + "x -> Set.toList(x.members.value), xs))) == 2");
    }

    private static final String PAIRS_KEPT_APART_AT_N = """
            data Pair = { k: Bool, n: Bool, m: Bool }

            data Pairs = List<Pair>
                invariant List.allDistinctBy(.n, value)
            """;

    /** Which of the elements holding a value stands for them is chosen with the others known: the
     *  first of each may share what the container keeps apart. */
    @Test
    void ofElementsTheContainerKeepsApartAtAnotherPlace() {
        everyRuleIsTakenOf(PAIRS_KEPT_APART_AT_N, "Pairs",
                "Set.size(Set.fromList(List.map(.k, xs.value))) == 2");
    }

    /** And so are elements alike in everything a count asks of them. */
    @Test
    void besideNoCountOfValuesWhereElementsAreKeptApart() {
        everyRuleIsTakenOf(PAIRS_KEPT_APART_AT_N, "Pairs",
                "List.length(List.filter(x -> x.k || x.m, xs.value)) == 2");
    }

    /** Which elements stand for the values and which container each stands in are chosen together:
     *  any two of the four stand in one container only as one pair of them does. */
    @Test
    void acrossContainersThatKeepTheirElementsApart() {
        everyRuleIsTakenOf("""
                data V = { k: Int, n: Bool, m: Bool }

                data W = { xs: List<V> }
                    invariant List.allDistinctBy(.n, xs)
                    invariant List.allDistinctBy(.m, xs)

                data Ws = List<W>
                    invariant List.length(value) <= 2
                """, "Ws", "Set.size(Set.fromList(List.map(.k,"
                        + " List.flatMap(w -> w.xs, xs.value)))) == 4");
    }

    /** And so is which of the values they hold: an element holding one or two shares what is kept
     *  apart, and only three stands beside either. */
    @Test
    void ofTheValuesElementsKeptApartCanHold() {
        everyRuleIsTakenOf("""
                data V = { k: Int, n: Int }
                    invariant k >= 1 && k <= 3
                    invariant n >= 0 && n <= 1
                    invariant k - 2 <= n
                    invariant k < 3 || n == 1
                    invariant k > 2 || n == 0

                data Vs = List<V>
                    invariant List.allDistinctBy(.n, value)
                """, "Vs", "Set.size(Set.fromList(List.map(.k, xs.value))) == 2");
    }

    /** A list as long as it holds values is filled with ones its elements' rules admit, kept apart
     *  by whatever name it wears. */
    @Test
    void ofValuesTheElementsRulesBoundAndTheListKeepsApart() {
        everyRuleIsTakenOf("""
                data V = { k: Int }
                    invariant k >= 2 && k <= 3

                data Vs = List<V>
                    invariant List.allDistinctBy(.k, value)
                """, "Vs", "Set.size(Set.fromList(List.map(.k, xs.value))) == 2");
    }

    /** Elements kept apart are no more than the values they are kept apart at. */
    @Test
    void moreThanThereAreValuesToKeepApartIsNoRow() {
        assertEquals(1, DecisionRulesTheSearchLeftUnsettled.excludedIn("""
                module probe

                data Flags = List<Bool>
                    invariant List.allDistinctBy(x -> x, value)

                behavior f : (xs: Flags) -> Bool
                let f (xs) = if Set.size(Set.fromList(xs.value)) == 3 then true else false
                """, "probe").size());
    }

    /** Two truths are compared on no order, so counting the elements where they agree draws no
     *  line between them, and neither side is shown to have no row. */
    @Test
    void ofElementsWhoseTruthsAgreeNoSideIsShownToHaveNoRow() {
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.excludedIn("""
                module probe

                data V = { k: Bool, n: Bool }

                behavior f : (xs: List<V>) -> Bool
                let f (xs) =
                    if List.length(List.filter(v -> v.k == v.n, xs)) == 2 then true else false
                """, "probe"));
    }

    /** Values no two elements share are as many as the elements, so the two counts are one number
     *  and nothing is left for a row in which they differ. */
    @Test
    void asManyAsTheElementsWhereNoTwoShareTheValue() {
        everyRuleIsTakenOf("data Item = { k: Int }", "Set<Item>",
                "Set.size(Set.map(x -> x, xs)) == Set.size(xs)");
        everyRuleIsTakenOf(PAIRS_KEPT_APART_AT_N, "Pairs", "List.length(xs.value)"
                + " == Set.size(Set.fromList(List.map(.n, xs.value)))");
    }
}
