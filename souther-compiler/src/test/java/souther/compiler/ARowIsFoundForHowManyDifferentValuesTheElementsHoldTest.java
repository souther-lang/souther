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
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.notShownIn(
                model(declared, input, condition), "probe", TestDay.DATE), condition);
    }

    /** That {@code noRow} rules are shown to have no row and some row takes each of the rest. */
    private static void everyRuleButThoseNoRowMeetsIsTaken(String declared, String input,
                                                           String condition, int noRow) {
        String model = model(declared, input, condition);
        assertEquals(List.of(), DecisionRulesTheSearchLeftUnsettled.in(model, "probe"), condition);
        assertEquals(noRow, DecisionRulesTheSearchLeftUnsettled.excludedIn(model, "probe").size(),
                condition);
    }

    private static String model(String declared, String input, String condition) {
        return """
                module probe

                %s

                behavior f : (xs: %s) -> Bool
                let f (xs) = if %s then true else false
                """.formatted(declared, input, condition);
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

    /** What keeps the elements is the statement asked of each, whichever values it keeps: all of
     *  them, as well as some. */
    @Test
    void insertedOneByOneFromElementsAStatementKeepsAllOf() {
        everyRuleIsTaken("Bool", "Set", "Set.size(List.fold((acc, x) -> Set.insert(x.k, acc),"
                + " Set.empty, Set.toList(Set.filter(x -> true, xs)))) == 1");
    }

    /** The values are those an element of any case may hold, each held by an element of a case
     *  that may hold it, whichever case is declared first. */
    @Test
    void ofTheCasesAnElementMayBe() {
        for (String cases : List.of("A | B", "B | A")) {
            everyRuleIsTakenOf("""
                    data A = { k: Int, n: Int }
                        invariant k == 1

                    data B = { k: Int, n: Int }
                        invariant k == 2

                    data V = %s

                    let byK (vs: List<V>): Map<Int, Int> =
                        List.fold((acc, v) -> match v with
                            | A { k, n } -> Map.insert(k, n, acc)
                            | B { k, n } -> Map.insert(k, n, acc),
                            Map.empty, vs)
                    """.formatted(cases), "List<V>", "Map.size(byK(xs)) == 2");
        }
    }

    /** What every element meets is asked of none where there is none, so the container holding
     *  nothing is a row of both, however the two are written. Only one that holds nothing and
     *  something meeting a statement is no row. */
    @Test
    void noneBesideNoneThatMeetsAStatement() {
        everyRuleButThoseNoRowMeetsIsTaken("data Item = { k: Bool, n: Int, on: Bool }",
                "List<Item>", "List.isEmpty(xs) && List.isEmpty(List.filter(x -> x.on, xs))", 1);
        everyRuleIsTaken("Bool", "List",
                "Set.size(List.fold((acc, x) -> Set.insert(x.k, acc), Set.empty, xs))"
                        + " + List.length(List.filter(x -> x.on, xs)) == 0");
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

    /** Elements alike to the count are told apart by the containers they fill, where no two of
     *  those are one. */
    @Test
    void acrossContainersKeptApartByWhatTheyHold() {
        for (int many : List.of(1, 2)) {
            everyRuleIsTakenOf("""
                    data V = { k: Bool, flag: Bool }

                    data Box = { vs: List<V> }
                        invariant List.length(vs) == 1

                    data Boxes = List<Box>
                        invariant List.length(value) == 2
                        invariant List.allDistinctBy(.vs, value)
                    """, "Boxes", "Set.size(Set.fromList(List.map(.k,"
                            + " List.flatMap(x -> x.vs, xs.value)))) == " + many);
        }
    }

    /** Where the lists are told apart by the order of what they hold, that order is chosen too:
     *  three lists of two truths hold four that are true only where two hold one each, one of
     *  them first and the other last. */
    @Test
    void acrossListsKeptApartByTheOrderOfWhatTheyHold() {
        everyRuleIsTakenOf("""
                data Box = { vs: List<Bool> }
                    invariant List.length(vs) == 2

                data Boxes = List<Box>
                    invariant List.length(value) == 3
                    invariant List.allDistinctBy(.vs, value)
                """, "Boxes",
                "List.length(List.filter(v -> v, List.flatMap(x -> x.vs, xs.value))) == 4");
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

    /** Elements holding one value come to a total by holding another between them, and elements
     *  holding different ones by still holding different ones. */
    @Test
    void besideWhatTheValuesAddUpTo() {
        everyRuleIsTakenOf("", "List<Int>", "Set.size(Set.fromList(xs)) == 1"
                + " && List.length(xs) == 2 && List.sum(xs) == 4");
        everyRuleIsTakenOf("", "List<Int>", "Set.size(Set.fromList(xs)) == 2"
                + " && List.length(xs) == 2 && List.sum(xs) == 2");
    }

    /** Which number each value holds at one place is chosen with the one it holds at the other,
     *  where a rule ties the two. */
    @Test
    void besideTotalsOfTwoPlacesARuleTies() {
        everyRuleIsTakenOf("""
                data Item = { c: Int, q: Int }
                    invariant q >= c && c >= 0
                """, "List<Item>", "Set.size(Set.fromList(xs)) == 2 && List.length(xs) == 3"
                + " && List.sum(List.map(.q, xs)) == 2 && List.sum(List.map(.c, xs)) == 1");
    }

    /** Elements holding one value share the number it is read at and nothing else: each has its own
     *  at a place a rule ties to it. */
    @Test
    void besideATotalOfNumbersTiedToTheOneTheyShare() {
        everyRuleIsTakenOf("""
                data V = { k: Int, q: Int }
                    invariant k <= q && q <= k + 2
                """, "List<V>", "Set.size(Set.fromList(List.map(.k, xs))) == 1"
                + " && List.length(xs) == 2 && List.sum(List.map(.q, xs)) == 3");
    }

    /** What a rule ties inside an element is done with inside it, however many elements come to a
     *  total together. */
    @Test
    void besideATotalOfManyNumbersEachTiedToAValueOfItsOwn() {
        everyRuleIsTakenOf("""
                data V = { k: Int, q: Int }
                    invariant q == k + 1
                """, "List<V>", "Set.size(Set.fromList(List.map(.k, xs))) == 5"
                + " && List.length(xs) == 5 && List.sum(List.map(.q, xs)) == 10");
    }

    /** That no two groups hold one value is no bound on what the elements come to, so the values
     *  are chosen before the numbers a rule ties to them. */
    @Test
    void besideATotalThatLeavesFewValuesToHoldApart() {
        everyRuleIsTakenOf("""
                data V = { k: Int, q: Int }
                    invariant k + q <= 3 && k >= 0 - 1 && q >= 0 - 1
                """, "List<V>", "Set.size(Set.fromList(List.map(.k, xs))) == 5"
                + " && List.length(xs) == 5 && List.sum(List.map(.q, xs)) == 7");
    }

    /** Six of the eight values there are come to twenty-seven one way, and elements exchanging two
     *  of them are the same elements. */
    @Test
    void besideATotalOneChoiceOfTheValuesComesTo() {
        everyRuleIsTakenOf("""
                data V = { k: Int }
                    invariant k >= 0 && k <= 7
                """, "List<V>", "Set.size(Set.fromList(List.map(.k, xs))) == 6"
                + " && List.length(xs) == 6 && List.sum(List.map(.k, xs)) == 27");
    }

    /** A number at the line of a statement is moved with those the statement answers alike. */
    @Test
    void besideATotalAndHowManyReachALine() {
        everyRuleIsTakenOf("""
                data V = { k: Int, q: Int }
                    invariant k >= 0 && k <= 3 && q == k + 1
                """, "List<V>", "Set.size(Set.fromList(List.map(.k, xs))) == 2"
                + " && List.length(xs) == 3 && List.length(List.filter(x -> x.q >= 2, xs)) == 1"
                + " && List.sum(List.map(.q, xs)) == 6");
    }

    /** Those not at a number lie on both sides of it, and may start from either. */
    @Test
    void besideATotalAndHowManyStandAtOneNumber() {
        everyRuleIsTakenOf("""
                data V = { k: Int, q: Int }
                    invariant k >= 0 && k <= 3 && q == k + 1
                """, "List<V>", "Set.size(Set.fromList(List.map(.k, xs))) == 2"
                + " && List.length(xs) == 3 && List.length(List.filter(x -> x.q == 2, xs)) == 1"
                + " && List.sum(List.map(.q, xs)) == 10");
    }

    /** A list the elements share is no one number of theirs, whatever numbers it holds. */
    @Test
    void besideATotalWhereTheValueIsAList() {
        everyRuleIsTakenOf("data V = { k: List<Int>, n: Int }", "List<V>",
                "Set.size(Set.fromList(List.map(.k, xs))) == 2"
                        + " && List.sum(List.map(.n, xs)) == 7");
    }

    /** Values of an element that may be moved alike are one start, so those told apart by a number
     *  that is not moved are all asked. */
    @Test
    void besideATotalOfNumbersAgreeingWithOneThatStands() {
        everyRuleIsTakenOf("""
                data V = { m: Int, n: Int }
                    invariant Int.floorMod(m, 2) == Int.floorMod(n, 2)
                """, "List<V>", "List.sum(List.map(.n, xs)) == 7"
                + " && List.length(List.filter(x -> x.m > 3, xs)) == 1");
    }

    /** What an element's own rules refuse is no number it is moved to. */
    @Test
    void besideATotalOfNumbersTheElementsRulesLeaveOut() {
        everyRuleIsTakenOf("""
                data Item = { k: Bool, m: Int }
                    invariant Int.floorMod(m, 4) /= 0
                """, "List<Item>", "Set.size(Set.fromList(List.map(.k, xs))) == 1"
                + " && List.length(xs) == 2 && List.sum(List.map(.m, xs)) == 4");
    }

    /** Elements none of which a statement keeps may still have to differ. */
    @Test
    void noneOfElementsThatAreSeveral() {
        String filtered = "data V = { k: Bool, on: Bool }\n";
        everyRuleIsTakenOf(filtered, "Set<V>", "Set.size(Set.map(.k, Set.filter(x -> x.on, xs)))"
                + " == 0 && Set.size(xs) == 2");
        everyRuleIsTakenOf(filtered + """
                data Vs = List<V>
                    invariant List.allDistinctBy(.k, value)
                """, "Vs", "List.isEmpty(List.filter(x -> x.on, xs.value))"
                + " && List.length(xs.value) == 2");
    }

    /** What a container of two values holds besides the one that occurs as often as asked occurs
     *  as often as there is room for, whether the elements are the values or hold them, and
     *  whether every element is counted or those a statement keeps. */
    @Test
    void someValueAsOftenAsAskedAmongTooFewValuesForTheRestToDiffer() {
        String bit = """
                data Bit = Int
                    invariant value >= 0 && value <= 1

                data E = { k: Bit }
                """;
        someValueOccursTwiceOfFour(bit, "Bit", "x.value", "xs");
        someValueOccursTwiceOfFour(bit, "E", "x.k.value", "xs");
        someValueOccursTwiceOfFour(bit, "Bit", "x.value", "List.filter(x -> x.value == 1, xs)");
    }

    private static void someValueOccursTwiceOfFour(String declared, String element, String key,
                                                   String counted) {
        everyRuleIsTakenOf(declared + """

                let countsOf (xs: List<%s>): Map<Int, Int> =
                    List.fold((acc, x) -> Map.updateOrInsert(%s, 1, n -> n + 1, acc),
                        Map.empty, xs)
                """.formatted(element, key), "List<" + element + ">", "List.length(xs) == 4"
                + " && Map.size(Map.filterEntries((_, count) -> count == 2, countsOf("
                + counted + "))) > 0");
    }

    /** Whether any value occurs so often in several containers is asked of them all together, of
     *  every element as of those a statement keeps: a value occurring otherwise leaves room for
     *  another that does. */
    @Test
    void someValueOrNoneAsOftenAsAskedInContainersInsideTheElements() {
        String declared = """
                data Bit = Int
                    invariant value >= 0 && value <= 1

                data Four = List<Bit>
                    invariant List.length(value) == 4

                data One = List<Four>
                    invariant List.length(value) == 1

                let countsOf (ws: List<Four>): Map<Int, Int> =
                    List.fold((acc, x) -> Map.updateOrInsert(x.value, 1, n -> n + 1, acc),
                        Map.empty, List.flatMap(w -> w.value, ws))
                """;
        for (int often : List.of(1, 3)) {
            everyRuleIsTakenOf(declared, "One", "Map.size(Map.filterEntries((_, count) -> count == "
                    + often + ", countsOf(xs.value))) > 0");
        }
        everyRuleIsTakenOf(declared.replace("List.flatMap(w -> w.value, ws)",
                        "List.filter(x -> x.value == 1, List.flatMap(w -> w.value, ws))"), "One",
                "Map.size(Map.filterEntries((_, count) -> count == 2, countsOf(xs.value))) > 0");
    }

    /**
     * How many lists there are is asked of the list holding them, whatever is asked of the
     * elements of them all: as a number, as an end that one list falls short of, and with more
     * lists than the elements of all of them are composed for.
     */
    @Test
    void howManyContainersThereAreIsAskedOfTheOneHoldingThem() {
        someValueTwiceAmong(2, "List.length(xs) == 2");
        someValueTwiceAmong(1, "List.length(xs) <= 2");
        someValueTwiceAmong(2, "List.length(xs) == 10");
    }

    private static void someValueTwiceAmong(int inEach, String howManyLists) {
        everyRuleIsTakenOf("""
                data Bit = Int
                    invariant value >= 0 && value <= 1

                data Inner = List<Bit>
                    invariant List.length(value) == %d

                let countsOf (ws: List<Inner>): Map<Int, Int> =
                    List.fold((acc, x) -> Map.updateOrInsert(x.value, 1, n -> n + 1, acc),
                        Map.empty, List.filter(x -> x.value == 1,
                            List.flatMap(w -> w.value, ws)))
                """.formatted(inEach), "List<Inner>", howManyLists
                + " && Map.size(Map.filterEntries((_, count) -> count == 2, countsOf(xs))) > 0");
    }
}
