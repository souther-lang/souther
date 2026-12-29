package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.ARuleNoReadingTakesIn;
import souther.compiler.TestDay;
import souther.compiler.check.DeclaredBounds;
import souther.compiler.check.RuleReadingContext;
import souther.compiler.check.RuleReadings;
import souther.compiler.check.Shape;
import souther.compiler.meta.ModulePath;
import souther.compiler.numeric.Towards;
import souther.compiler.query.Adequacy;
import souther.compiler.query.BorderAssessment;
import souther.compiler.query.Compilation;
import souther.compiler.query.ItemAssessment;
import souther.compiler.query.ReadAs;
import souther.compiler.types.Type;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A set holds each value of its element once and a map each of its keys once, so neither holds
 * more than there are of those, and the points past that number are owed no row.
 *
 * <p>Nothing in the model writes the end down. It is a fact about the type, and the points beyond
 * it are refused as the points beyond an invariant are — where a search for a row there would
 * otherwise come back with nothing and leave the point open.
 */
class AContainerHoldsNoMoreThanItsElementsHaveValuesTest {

    private static final String TYPES = """
            data Service = Insurance | Support | Security
            data Opt = { v: Bool? }
            data Pair = { a: Bool, b: Service }
            data Slot = Int
              invariant value >= 1 && value <= 5
            data Picked = Set<Service>
            data Tagged = { n: Int }
            data Plain
            data Payload = Plain | Tagged
            data Short = List<Bool>
              invariant List.length(value) <= 2
            data Basket = { choices: List<Service> }
              invariant List.length(choices) == 3
              invariant List.allDistinctBy(x -> x, choices)
            data Order = List<Service>
              invariant List.length(value) == 3
              invariant List.allDistinctBy(x -> x, value)
            data Code = String
              invariant value == "a" || value == "b"
            data Twice = String
              invariant value == "a" || value == "a"
            data Narrow = Code
              invariant value.value /= "a"
            data Wrapped = Code
            data Kept = Code
              invariant value.value /= "z"
            data Item = { code: Code, active: Bool }
            data Few = Service
              invariant value == Support || value == Security
            data Pick = { s: Service, n: Bool }
              invariant s == Support || s == Security
            data Odd = Int
              invariant value == 1 || value == 3 || value == 7
            data Loose = String
              invariant (value == "a" || value == "b") && %s
            data Flags = { c: Bool, n: Bool }
            data Bag = { items: Set<Flags> }
            data Timed = { n: Bool, at: Slot }
            data Wide = { a: Bool, b: Bool, c: Bool, d: Bool, e: Bool, f: Bool, g: Bool, h: Bool,
                          i: Bool }
            """.formatted(ARuleNoReadingTakesIn.about("value"));

    /**
     * A list kept apart is told apart by its order as well, so the lists of the three cases each
     * once are every order of them, and a set of all of them is built.
     *
     * <p>Whether the list is kept apart by the record holding it or by a name it wears is one
     * question, read the same way as the list built at a count reads it.
     */
    @Test
    void aSetOfListsKeptApartIsBuiltFromEveryOrderOfThem() {
        List<Drawn> cases = List.of(new Drawn("Set<Basket>", "Set.size(s)", 6),
                new Drawn("Set<Order>", "Set.size(s)", 6));
        Map<String, List<BorderAssessment>> read = readingsOf(inOneModule(cases), "p");
        for (int i = 0; i < cases.size(); i++) {
            String type = cases.get(i).type();
            BorderAssessment line = lineOf(read, "f" + i, "6");

            assertTrue(line.items().get(new DomainPoint.AtTheLine())
                    instanceof ItemAssessment.Owed owed
                    && owed.searches().each().stream()
                            .anyMatch(ItemAssessment.Attempt.Certified.class::isInstance),
                    () -> type + " " + line.items().get(new DomainPoint.AtTheLine()));
        }
    }

    private static final String MODEL = """
            module p
            %s
            behavior f : (s: %s) -> Int
            let f (s) = if %s == %d then 1 else 2
            """;

    /** One behavior of several in one module, each measured on its own. */
    private static final String ONE_OF_SEVERAL = """
            behavior %s : (s: %s) -> Int
            let %s (s) = if %s == %d then 1 else 2
            """;

    /** A behavior whose line is where {@code size} of a value of {@code type} is {@code at}. */
    private record Drawn(String type, String size, int at) {}

    /** The behaviors {@code f0}, {@code f1} and on, one for each of {@code drawn}, in one module:
     *  what a behavior is measured to owe is read of that behavior alone. */
    private static String inOneModule(List<Drawn> drawn) {
        StringBuilder model = new StringBuilder("module p\n").append(TYPES);
        for (int i = 0; i < drawn.size(); i++) {
            Drawn each = drawn.get(i);
            model.append(ONE_OF_SEVERAL.formatted("f" + i, each.type(), "f" + i, each.size(),
                    each.at()));
        }
        return model.toString();
    }

    /**
     * Each with the number of values of what it holds apart, worked out by hand.
     */
    @Test
    void thePointsPastHowManyThereAreAreRefused() {
        List<Drawn> cases = List.of(
                new Drawn("Set<Service>", "Set.size(s)", 3),
                new Drawn("Set<Bool>", "Set.size(s)", 2),
                // A record's optional field: none, or one of two.
                new Drawn("Set<Opt>", "Set.size(s)", 3),
                // The product of its fields.
                new Drawn("Set<Pair>", "Set.size(s)", 6),
                // The sets of a two-valued element.
                new Drawn("Set<Set<Bool>>", "Set.size(s)", 4),
                // And of a three-valued one, among which are sets no run of the values makes.
                new Drawn("Set<Set<Service>>", "Set.size(s)", 8),
                // The lists of a two-valued element no longer than two.
                new Drawn("Set<Short>", "Set.size(s)", 7),
                // The rules of the element's own declaration.
                new Drawn("Set<Slot>", "Set.size(s)", 5),
                new Drawn("Picked", "Set.size(s.value)", 3),
                new Drawn("Map<Service, Int>", "Map.size(s)", 3),
                // The values its rules name, which is a count of them and not of how they are
                // written, under every name the element wears, and of a number as of a string.
                new Drawn("Set<Code>", "Set.size(s)", 2),
                new Drawn("Map<Code, Int>", "Map.size(s)", 2),
                new Drawn("Set<Twice>", "Set.size(s)", 1),
                new Drawn("Set<Narrow>", "Set.size(s)", 1),
                // A name over it reads the rules of the name beneath, whether or not it writes
                // any of its own, so both values are offered under it.
                new Drawn("Set<Wrapped>", "Set.size(s)", 2),
                new Drawn("Set<Kept>", "Set.size(s)", 2),
                new Drawn("Set<Odd>", "Set.size(s)", 3),
                // Whatever the shape: cases of an enumeration its rules hold to a few, and a
                // record whose rules hold one field to a few of them, built from those alone.
                new Drawn("Set<Few>", "Set.size(s)", 2),
                new Drawn("Set<Pick>", "Set.size(s)", 4),
                // Beside a rule nothing reads, which may refuse one of them and add none.
                new Drawn("Set<Loose>", "Set.size(s)", 2));
        Map<String, List<BorderAssessment>> read = readingsOf(inOneModule(cases), "p");
        for (int i = 0; i < cases.size(); i++) {
            Drawn each = cases.get(i);
            BorderAssessment line = lineOf(read, "f" + i, Integer.toString(each.at()));

            assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                    line.items().get(new DomainPoint.BesideTheLine(Towards.ABOVE)), each.type());
            assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                    line.items().get(new DomainPoint.InTheRegion(Towards.ABOVE)), each.type());
            // The number itself is one such a value holds, so the end refuses nothing short of it,
            // and a value holding that many is built: every value of what it holds apart, once.
            assertTrue(line.items().get(new DomainPoint.AtTheLine())
                    instanceof ItemAssessment.Owed owed
                    && owed.searches().each().stream()
                            .anyMatch(ItemAssessment.Attempt.Certified.class::isInstance),
                    () -> each.type() + " " + line.items().get(new DomainPoint.AtTheLine()));
            assertTrue(line.items().get(new DomainPoint.BesideTheLine(Towards.BELOW))
                    instanceof ItemAssessment.Owed, each.type());
        }
    }

    private static final String GUARDED = """
            behavior %1$s : (s: %2$s) -> Int
            let %1$s (s) = {
                guard %3$s else 0

                1
            }
            """;

    /**
     * A guard asking a set for more than its element has values is one no row goes past, and each
     * way past it is said as one no value can go — not as a way nothing here could hold a row to,
     * which would leave an author looking for a row nobody can write.
     *
     * <p>Both ways of writing that, and none of the guards a row does go past: as many as there
     * are, fewer, and a set of an element with no end of values. A row going past one of those is
     * looked for and offered, and no way past it is said to be one no value can go.
     */
    @Test
    void aGuardAskingForMoreValuesThanThereAreIsOneNoRowGoesPast() {
        RepairShortfall.WayPast leftNoValue = new RepairShortfall.WayPast.NotSearchable(
                Set.of(RepairShortfall.Barrier.NO_VALUE_CAN_GO_THAT_WAY), Set.of());
        record Case(String type, String guard, boolean past) {}
        List<Case> cases = List.of(
                new Case("Set<Code>", "Set.size(s) >= 3", false),
                new Case("Set<Code>", "Set.size(s) > 2", false),
                new Case("Set<Bool>", "Set.size(s) >= 3", false),
                // And a guard asking for more elements meeting a statement than there are values
                // of the element meeting it.
                new Case("Set<Flags>", "Set.size(Set.filter(x -> x.n, s)) >= 3", false),
                new Case("Set<Code>", "Set.size(s) >= 2", true),
                new Case("Set<Code>", "Set.size(s) <= 2", true),
                new Case("Set<Code>", "Set.size(s) < 2", true),
                new Case("Set<String>", "Set.size(s) >= 3", true));
        StringBuilder model = new StringBuilder("module p\n").append(TYPES);
        for (int i = 0; i < cases.size(); i++) {
            model.append(GUARDED.formatted("f" + i, cases.get(i).type(), cases.get(i).guard()));
        }
        Map<String, Adequacy.Filling> offered = offersOf(model.toString());
        for (int i = 0; i < cases.size(); i++) {
            Case each = cases.get(i);
            List<FillResult.Offer> offers = offered.get("f" + i).composed().offers();
            String said = each.type() + " " + each.guard();
            List<RepairShortfall> stops = offers.stream().map(FillResult.Offer::stop)
                    .filter(Objects::nonNull).toList();
            if (each.past()) {
                assertTrue(offers.stream().anyMatch(offer -> offer.stop() == null),
                        () -> said + ": a row goes past it " + offers);
                for (RepairShortfall stop : stops) {
                    assertTrue(stop.came() instanceof RepairShortfall.AtTheGuard.NoWayPast(var ways)
                            && ways.stream().noneMatch(leftNoValue::equals), () -> said + stop);
                }
            } else {
                assertFalse(stops.isEmpty(), () -> said + ": rows stop at the guard");
                assertEquals(offers.size(), stops.size(), () -> said + ": none goes past");
                for (RepairShortfall stop : stops) {
                    assertTrue(stop.came() instanceof RepairShortfall.AtTheGuard.NoWayPast(var ways)
                            && ways.stream().allMatch(leftNoValue::equals), () -> said + stop);
                }
            }
        }
    }

    /**
     * A record holding such a value is built twice over for a count of the records meeting a
     * statement about another of its fields: the two differ at the value, which the statement
     * says nothing of, and each is one the record's rules leave.
     */
    @Test
    void recordsMeetingAStatementDifferAtAValueTheStatementDoesNotRead() {
        List<Drawn> cases = List.of(
                new Drawn("Set<Item>", "Set.size(Set.filter(x -> x.active, s))", 2),
                // The values the record's rules leave its field, which are not the first of its
                // type's: a value of each kind of the type was one the record refuses.
                new Drawn("Set<Pick>", "Set.size(Set.filter(x -> x.n, s))", 2),
                new Drawn("List<Pick>", "List.length(List.filter(x -> x.n, s))", 2));
        Map<String, List<BorderAssessment>> read = readingsOf(inOneModule(cases), "p");
        for (int i = 0; i < cases.size(); i++) {
            Drawn each = cases.get(i);
            BorderAssessment line = lineOf(read, "f" + i, "2");

            assertTrue(line.items().get(new DomainPoint.AtTheLine())
                    instanceof ItemAssessment.Owed owed
                    && owed.searches().each().stream()
                            .anyMatch(ItemAssessment.Attempt.Certified.class::isInstance),
                    () -> each.type() + " " + line.items().get(new DomainPoint.AtTheLine()));
        }
    }

    private static final String BESIDE = """
            behavior %1$s : (s: Set<Flags>, b: %2$s) -> Int
            let %1$s (s, b) = if %3$s == %4$d then 1 else 2
            """;

    /**
     * How many elements of a container meet a statement is no more than the container holds, and
     * of a set no more than how many values of its element meet it: the points past that are
     * refused, and the point at it and the ones below are not.
     *
     * <p>Each with the most worked out by hand. An end is no claim that a set of that many meeting
     * the statement is there to be written, so nothing here asks for one.
     */
    @Test
    void aCountOfTheElementsMeetingAStatementEndsWhereTheElementsValuesMeetingItDo() {
        // Beside a parameter the statement reads, whose value nothing about the element says: an
        // element meets it where it could, and fails it where it fails whatever that value is.
        List<Drawn> beside = List.of(
                new Drawn("Bool", "Set.size(Set.filter(x -> x.n || b, s))", 4),
                new Drawn("Int", "Set.size(Set.filter(x -> x.n || b > 3, s))", 4),
                new Drawn("Bool", "Set.size(Set.filter(x -> x.n && b, s))", 2),
                new Drawn("Int", "Set.size(Set.filter(x -> x.n && b > 3, s))", 2));
        List<Drawn> alone = List.of(
                new Drawn("Set<Flags>", "Set.size(Set.filter(x -> x.n, s))", 2),
                new Drawn("Set<Flags>", "Set.size(Set.filter(x -> Bool.not(x.n), s))", 2),
                new Drawn("Set<Flags>", "Set.size(Set.filter(x -> x.c && x.n, s))", 1),
                new Drawn("Set<Flags>", "Set.size(Set.filter(x -> x.c || x.n, s))", 3),
                new Drawn("Set<Bool>", "Set.size(Set.filter(x -> x, s))", 1),
                new Drawn("Set<Item>", "Set.size(Set.filter(x -> x.active, s))", 2),
                // The values the record's rules leave its field, of which there are two.
                new Drawn("Set<Pick>", "Set.size(Set.filter(x -> x.n, s))", 2),
                // A number among the element's values, each of which is a value the rules name. Its
                // line is drawn at another value than the count's.
                new Drawn("Set<Odd>", "Set.size(Set.filter(x -> x.value >= 3, s))", 2),
                // A number its rules leave a run of so many whole numbers, every one of them read,
                // alone and as a part of a record.
                new Drawn("Set<Slot>", "Set.size(Set.filter(x -> x.value > 3, s))", 2),
                new Drawn("Set<Timed>", "Set.size(Set.filter(x -> x.n, s))", 5),
                // A set inside a record, read the same way as one at a parameter.
                new Drawn("Bag", "Set.size(Set.filter(x -> x.n, s.items))", 2),
                // A list holds a value over again, and what its rules leave its size is its end.
                new Drawn("Short", "List.length(List.filter(x -> x, s.value))", 2));
        StringBuilder model = new StringBuilder(inOneModule(alone));
        for (int i = 0; i < beside.size(); i++) {
            Drawn each = beside.get(i);
            model.append(BESIDE.formatted("beside" + i, each.type(), each.size(), each.at()));
        }
        // Which points the rules refuse is read with no row looked for.
        Map<String, List<BorderAssessment>> read = readingsOf(model.toString(),
                Adequacy.Asked.reportOnly(Adequacy.Level.OFF), "p");
        for (int i = 0; i < alone.size(); i++) {
            assertEndsAt(read, "f" + i, alone.get(i));
        }
        for (int i = 0; i < beside.size(); i++) {
            assertEndsAt(read, "beside" + i, beside.get(i));
        }
    }

    /**
     * The line on the count {@code drawn} is drawn at refuses what is past it and owes what is not.
     *
     * <p>The line on the count and not any line at that value: a rule capping the container's size
     * draws one there too, and the element's own numbers may.
     */
    private static void assertEndsAt(Map<String, List<BorderAssessment>> read, String behavior,
                                     Drawn drawn) {
        String said = drawn.type() + " " + drawn.size();
        BorderAssessment line = countLineOf(read, behavior, drawn.at(), said);
        assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                line.items().get(new DomainPoint.BesideTheLine(Towards.ABOVE)), said);
        assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                line.items().get(new DomainPoint.InTheRegion(Towards.ABOVE)), said);
        assertTrue(line.items().get(new DomainPoint.AtTheLine()) instanceof ItemAssessment.Owed,
                () -> said + " " + line.items());
        assertTrue(line.items().get(new DomainPoint.BesideTheLine(Towards.BELOW))
                instanceof ItemAssessment.Owed, () -> said + " " + line.items());
    }

    /** The line on the count of {@code behavior} at {@code value}, and not a line drawn there on
     *  anything else. */
    private static BorderAssessment countLineOf(Map<String, List<BorderAssessment>> read,
                                                String behavior, int value, String said) {
        return read.get(behavior).stream()
                .filter(each -> each.shape() == BoundaryTarget.Shape.COUNT_OF_ELEMENTS
                        && each.value().equals(Integer.toString(value)))
                .findFirst().orElseThrow(() -> new AssertionError(said + ": no line on the count at "
                        + value + " among " + read.get(behavior)));
    }

    /**
     * An element with more values than are listed leaves the count the most its set holds, and a
     * point past how many of its values meet the statement is searched for: what the search comes
     * back with names the figure the listing stopped at, so a reader is told why the point was not
     * refused.
     */
    @Test
    void anElementListedOnlyInPartLeavesThePointsBeyondItsValuesSearchedUnderTheFigure() {
        String model = MODEL.formatted(TYPES, "Set<Wide>",
                "Set.size(Set.filter(x -> x.a, s))", WIDE_PAST_ITS_VALUES_MEETING);
        BorderAssessment line = countLineOf(readingsOf(model, "p"), "f",
                WIDE_PAST_ITS_VALUES_MEETING, "Set<Wide>");

        assertTrue(line.items().get(new DomainPoint.AtTheLine())
                instanceof ItemAssessment.Owed owed
                && owed.searches().each().stream().anyMatch(each ->
                        each instanceof ItemAssessment.Attempt.Stopped stopped
                        && stopped.stoppedBy().written().contains(
                                CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG)),
                () -> String.valueOf(line.items().get(new DomainPoint.AtTheLine())));
    }

    /** Past the values of {@code Wide} meeting {@code x.a}, which are half of its values, and
     *  short of all of them. */
    private static final int WIDE_PAST_ITS_VALUES_MEETING =
            CompositionBudget.VALUES_AN_ELEMENT_IS_CHOSEN_AMONG.maximum() + 1;

    /**
     * A set of as many elements as there are values of the element meeting the statement is
     * built, where those values are what the most was read off: every one of them, once.
     */
    @Test
    void aSetOfEveryValueMeetingTheStatementIsBuilt() {
        List<Drawn> cases = List.of(
                new Drawn("Set<Flags>", "Set.size(Set.filter(x -> x.n, s))", 2),
                new Drawn("Set<Flags>", "Set.size(Set.filter(x -> x.c || x.n, s))", 3),
                new Drawn("Set<Bool>", "Set.size(Set.filter(x -> x, s))", 1),
                new Drawn("Set<Pick>", "Set.size(Set.filter(x -> x.n, s))", 2));
        Map<String, List<BorderAssessment>> read = readingsOf(inOneModule(cases), "p");
        for (int i = 0; i < cases.size(); i++) {
            Drawn each = cases.get(i);
            BorderAssessment line = lineOf(read, "f" + i, Integer.toString(each.at()));

            assertTrue(line.items().get(new DomainPoint.AtTheLine())
                    instanceof ItemAssessment.Owed owed
                    && owed.searches().each().stream()
                            .anyMatch(ItemAssessment.Attempt.Certified.class::isInstance),
                    () -> each.size() + " " + line.items().get(new DomainPoint.AtTheLine()));
        }
    }

    /**
     * What may repeat has no end at its element's values: a list of records counted for one of
     * their truths is owed rows past how many records meet it.
     */
    @Test
    void aCountOfAListsElementsHasNoEndAtItsElementsValues() {
        BorderAssessment line = lineOf(MODEL.formatted(TYPES, "List<Flags>",
                "List.length(List.filter(x -> x.n, s))", 2), "p", "2");

        assertTrue(line.items().get(new DomainPoint.BesideTheLine(Towards.ABOVE))
                instanceof ItemAssessment.Owed, () -> String.valueOf(line.items()));
    }

    /** The rows offered for each behavior, with what stopped one where something did. */
    private static Map<String, Adequacy.Filling> offersOf(String model) {
        Compilation compilation = ACompiledModel.measured(model, Adequacy.Asked.fullReport());
        Map<String, Adequacy.Filling> all = Adequacy.generatedOf(compilation.db(), "p");
        assertNotNull(all, "the model under test compiles");
        return all;
    }

    /**
     * A list holds a value over again, and an element with a number in it has no end of values, so
     * neither says where the size stops.
     */
    @Test
    void whatMayRepeatOrHasNoEndOfValuesRefusesNothing() {
        List<Drawn> cases = List.of(
                new Drawn("List<Service>", "List.length(s)", 3),
                new Drawn("List<Code>", "List.length(s)", 3),
                new Drawn("Set<String>", "Set.size(s)", 3),
                new Drawn("Set<Payload>", "Set.size(s)", 3),
                new Drawn("Set<Int>", "Set.size(s)", 3),
                new Drawn("Map<String, Service>", "Map.size(s)", 3));
        Map<String, List<BorderAssessment>> read = readingsOf(inOneModule(cases), "p");
        for (int i = 0; i < cases.size(); i++) {
            Drawn each = cases.get(i);
            BorderAssessment line = lineOf(read, "f" + i, "3");

            assertTrue(line.items().get(new DomainPoint.BesideTheLine(Towards.ABOVE))
                    instanceof ItemAssessment.Owed, each.type());
            // And three of them are built, a sum's from the values of each of its cases.
            assertTrue(line.items().get(new DomainPoint.AtTheLine())
                    instanceof ItemAssessment.Owed owed
                    && owed.searches().each().stream()
                            .anyMatch(ItemAssessment.Attempt.Certified.class::isInstance),
                    () -> each.type() + " " + line.items().get(new DomainPoint.AtTheLine()));
        }
    }

    /**
     * A set of maps is built from maps holding different entries at one size, as a set of sets
     * is from different few: one map per size runs out at how many sizes there are, and one per
     * few keys at how many few the keys have, which is fewer than ten.
     */
    @Test
    void aSetOfMapsIsBuiltFromMapsOfOneSizeHoldingDifferentEntries() {
        BorderAssessment line = lineOf(MODEL.formatted(TYPES, "Set<Map<Service, Bool>>",
                "Set.size(s)", 10), "p", "10");

        assertTrue(line.items().get(new DomainPoint.AtTheLine())
                instanceof ItemAssessment.Owed owed
                && owed.searches().each().stream()
                        .anyMatch(ItemAssessment.Attempt.Certified.class::isInstance),
                () -> String.valueOf(line.items().get(new DomainPoint.AtTheLine())));
    }

    private static final String PAST_THE_FIGURES = """
            module p
            data Huge = List<Bool>
              invariant List.length(value) >= 65
            data Long = String
              invariant String.length(value) >= 4097
            data Wide = Map<String, Bool>
              invariant Map.size(value) >= 65
            behavior f : (s: Set<Huge>) -> Int
            let f (s) = if Set.size(s) == 2 then 1 else 0
            """;

    // Every way a value is built at a count asks the figure a proposal is held to: what an
    // element is offered, a string stepped from its floor, and a collection filled to what its
    // rules ask. Asked by one of them alone, the others built past it.

    @Test
    void noCollectionAnElementIsOfferedHoldsMoreThanAProposalHolds() {
        RuleReadingContext reading = pastTheFigures();
        // Asked for more than the figure, since a set or a map is as large as the values it is
        // made from and those are as many as are asked for.
        int many = CompositionBudget.ELEMENTS_A_PROPOSAL_HOLDS.maximum() + 2;
        for (String type : List.of("Huge", "Wide")) {
            for (FixtureTemplate each : Witnesses.distinctValuesOf(declared(type), many,
                    reading, Set.of()).values()) {
                assertTrue(each.text().split(", ").length
                        <= CompositionBudget.ELEMENTS_A_PROPOSAL_HOLDS.maximum(),
                        () -> type + " " + each.text().length());
            }
        }
    }

    @Test
    void noStringAnElementIsOfferedHoldsMoreThanAProposalHolds() {
        for (FixtureTemplate each : Witnesses.distinctValuesOf(declared("Long"), 4,
                pastTheFigures(), Set.of()).values()) {
            assertTrue(each.text().length() <= CompositionBudget.CHARACTERS_A_PROPOSAL_HOLDS
                    .maximum() + "Long(\"\")".length(), () -> each.text().length() + " long");
        }
    }

    @Test
    void aCollectionFilledToItsFloorIsNotBuiltPastWhatAProposalHolds() {
        Proposals filled = Witnesses.holding(
                new Shape.Sequence(Shape.Sequence.Kind.LIST, Type.BOOL), List.of(), List.of(),
                List.of(), new DeclaredBounds.CountRange(
                        CompositionBudget.ELEMENTS_A_PROPOSAL_HOLDS.maximum() + 1,
                        Integer.MAX_VALUE), pastTheFigures());
        assertEquals(List.of(), filled.values());
        assertEquals(Set.of(CompositionBudget.ELEMENTS_A_PROPOSAL_HOLDS), filled.met().figures(),
                "and says it is this compiler that would not build it");
    }

    private static RuleReadingContext pastTheFigures() {
        Compilation compilation = ACompiledModel.answered(PAST_THE_FIGURES);
        return RuleReadingContext.unshared(RuleReadings.of(compilation, "p"),
                ReadAs.THE_COMPILATION_DOES, TestDay.TODAY);
    }

    private static Type declared(String name) {
        return Type.ref(TypeSymbols.declared(new TypeKey("p", name)));
    }

    private static final String SERVICES = """
            module lib.s exposing ( Service )
            data Service = Insurance | Support | Security
            """;

    private static final String SERVICES_AND_ONE_MORE = """
            module lib.s exposing ( Service )
            data Service = Insurance | Support | Security | Roadside
            """;

    private static final String PICKING = """
            module app.p
            import lib.s ( Service )
            behavior f : (s: Set<Service>) -> Int
            let f (s) = if Set.size(s) == 3 then 1 else 2
            """;

    /** A declaration another module makes is counted where it is made. */
    @Test
    void anImportedElementIsCountedAsItsModuleDeclaresIt() {
        Compilation compilation = Compilation.ofSources(List.of(SERVICES, PICKING),
                ModulePath.EMPTY);
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);

        assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                lineOf(Adequacy.readingsOf(compilation.db(), "app.p"), "f", "3").items()
                        .get(new DomainPoint.BesideTheLine(Towards.ABOVE)));
    }

    /**
     * And an edit to that declaration reaches the end it gave, through the count.
     *
     * <p>A fourth case leaves a set of four to be written, so the point beside the line is owed a
     * row again. Kept from a reading made before the edit, it would still be refused.
     */
    @Test
    void anEditToTheElementMovesTheEnd() {
        Compilation compilation = Compilation.ofDocuments(
                Map.of("s", SERVICES, "p", PICKING), Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);
        assertEquals(new ItemAssessment.NotOwed(NotOwedReason.NO_VALUE_CAN_STAND_THERE),
                lineOf(Adequacy.readingsOf(compilation.db(), "app.p"), "f", "3").items()
                        .get(new DomainPoint.BesideTheLine(Towards.ABOVE)));

        compilation.update(Map.of("s", SERVICES_AND_ONE_MORE, "p", PICKING), Set.of(),
                TestDay.DATE);
        compilation.measure(Adequacy.Asked.fullReport());
        ACompiledModel.compiles(compilation);

        assertTrue(lineOf(Adequacy.readingsOf(compilation.db(), "app.p"), "f", "3").items()
                .get(new DomainPoint.BesideTheLine(Towards.ABOVE)) instanceof ItemAssessment.Owed);
    }

    private static BorderAssessment lineOf(String model, String module, String value) {
        return lineOf(readingsOf(model, module), "f", value);
    }

    private static Map<String, List<BorderAssessment>> readingsOf(String model, String module) {
        return readingsOf(model, Adequacy.Asked.fullReport(), module);
    }

    private static Map<String, List<BorderAssessment>> readingsOf(String model,
                                                                  Adequacy.Asked asked,
                                                                  String module) {
        Compilation compilation = ACompiledModel.measured(model, asked);
        Map<String, List<BorderAssessment>> read = Adequacy.readingsOf(compilation.db(), module);
        assertNotNull(read, "the model under test compiles");
        return read;
    }

    private static BorderAssessment lineOf(Map<String, List<BorderAssessment>> read,
                                           String behavior, String value) {
        List<BorderAssessment> lines = read.get(behavior);
        assertNotNull(lines, () -> behavior + " was measured");
        for (BorderAssessment border : lines) {
            if (border.value().equals(value)) {
                return border;
            }
        }
        throw new AssertionError("no line at " + value + " among " + lines);
    }
}
