package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.diag.Located;
import souther.compiler.query.Compilation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Types with no value, refused whatever left them without one.
 *
 * <p>These were admitted for as long as the reading was a walk looking for a recursion with nowhere
 * to stop. Each of them has no value for a reason a walk has no place for — a sum needs an answer
 * about every case at once, a set needs its element counted, rules that contradict need no walking at
 * all — and each was a separate gap for as long as the shape rather than the count was what was read.
 *
 * <p>They are one thing now. What is asked of every declaration is how many values it has, and every
 * model here is one whose answer is none.
 *
 * <p>Each is written beside the nearest model that does have a value, so what is asserted is the
 * reading that told them apart and not merely that something was refused.
 */
class ATypeWithNoValueIsRefusedHoweverItCameToHaveNoneTest {

    private static Compilation noValue(String source) {
        return ACompiledModel.refusedWith(List.of("E1013"), Compilation.ofSource(source, "Main"));
    }

    /** {@code data} has no value to be built. */
    private static void refuses(String data, String source) {
        assertTrue(source.contains(data), "`" + data + "` is named in the source");
        noValue(source);
    }

    /**
     * Which sentence each refusal is, named by the message rather than by its wording.
     *
     * <p>A refusal is right about the declaration and wrong about the reason for as long as one
     * sentence is written for every way a count comes to nothing, and a reading of the codes cannot
     * tell the two apart. What is asserted here is the sentence that was chosen.
     */
    private static List<String> saidBy(List<String> codes, String source) {
        Compilation compilation = ACompiledModel.refusedWith(codes, Compilation.ofSource(source, "Main"));
        return compilation.diagnostics().values().stream()
                .flatMap(List::stream)
                .map(Located::diagnostic)
                .filter(each -> "E1013".equals(each.code()))
                .map(each -> each.said().getClass().getSimpleName())
                .toList();
    }

    private static void admits(String source) {
        ACompiledModel.compiles(Compilation.ofSource(source, "Main"));
    }

    /** A recursion through a sum has a value in every one of its cases as soon as one of them stops. */
    @Test
    void aSumWithOneCaseThatStopsIsAdmitted() {
        admits("""
                module demo

                data Leaf = { n: Int }
                data Branch = { s: Shape }
                data Shape = Leaf | Branch
                """);
    }

    /**
     * A set of three over a sum of two singletons. Nothing recurses here, so every count is the
     * number it is: rounded to the counts some rule asks about, the two cases would come to more
     * than anything asks and the set could not be told it is too small.
     */
    @Test
    void aCountReachingASetThroughASumIsNotRoundedAway() {
        refuses("Three", """
                module demo

                data One = Int
                    invariant only = value >= 1 && value <= 1

                data Two = Int
                    invariant only = value >= 2 && value <= 2

                data Choice = One | Two

                data Three = Set<Choice>
                    invariant three = Set.size(value) >= 3
                """);
    }

    /** A set of two over an element with two values, which fills. */
    @Test
    void aSetItsElementCanFillIsAdmitted() {
        admits("""
                module demo

                data Two = Int
                    invariant only = value >= 1 && value <= 2

                data Pair = Set<Two>
                    invariant two = Set.size(value) >= 2
                """);
    }

    /** A list holds a value over again, so one value fills a list of any length. */
    @Test
    void aListAskingForMoreThanItsElementHasIsAdmitted() {
        admits("""
                module demo

                data One = Int
                    invariant only = value >= 1 && value <= 1

                data Many = List<One>
                    invariant two = List.length(value) >= 2
                """);
    }

    /**
     * A length is an {@code Int} and stops where one does, so two lists further apart than the
     * greatest {@code Int} are none: one beside a list of one would be longer than any list.
     */
    @Test
    void listsOnlyLengthsPastWhereAnIntStopsHoldAreRefused() {
        refuses("Apart", """
                module demo

                data Apart = { ys: List<Int>, zs: List<Int> }
                    invariant List.length(zs) >= 1
                        && List.length(ys) - List.length(zs) >= 9223372036854775807
                """);
    }

    /** One less apart is a list of the greatest length beside a list of one. */
    @Test
    void listsALengthAsLongAsAnIntHoldsAreAdmitted() {
        admits("""
                module demo

                data Apart = { ys: List<Int>, zs: List<Int> }
                    invariant List.length(zs) >= 1
                        && List.length(ys) - List.length(zs) >= 9223372036854775806
                """);
    }

    /**
     * Rules that cannot all hold about a number a field away rather than the value itself.
     *
     * <p>This was a fixture: a case of a sum nothing could compose a value for, which is what a
     * generator is asked about. It is refused before a generator sees it now, and what it stood for
     * there has to be a type that has values the search cannot reach.
     */
    @Test
    void aFieldsNumberBoundedBothWaysPastItselfIsRefused() {
        refuses("Card", """
                module demo

                data Amount = Decimal
                    invariant value >= 0.0m

                data Card = { holder: Amount }
                    invariant impossible = holder.value >= 10.0m && holder.value <= 5.0m
                """);
    }

    /** The same record with a rule its field's range leaves room for. */
    @Test
    void aFieldsNumberBoundedWithinItselfIsAdmitted() {
        admits("""
                module demo

                data Amount = Decimal
                    invariant value >= 0.0m

                data Card = { holder: Amount }
                    invariant priced = holder.value >= 5.0m && holder.value <= 10.0m
                """);
    }

    /**
     * A predicate stated of one position and denied of another, which contradicts nothing.
     *
     * <p>What tells them apart is the value each is stated of and not the words either is written
     * with. A reading that settled a predicate by how it reads would have this record refused for
     * saying two things that hold together in every value of it.
     */
    @Test
    void twoPositionsStatingOppositePredicatesAreAdmitted() {
        admits("""
                module demo

                data Pair = { shouted: String, quiet: String }
                    invariant here = String.matches("[A-Z]+", shouted)
                        && Bool.not(String.matches("[A-Z]+", quiet))
                """);
    }

    /**
     * Denying both of a boolean's values, which leaves it none.
     *
     * <p>What makes this a refusal is that the values can be written out. The same two denials over
     * a string leave every string but two, which is the test below.
     */
    @Test
    void denyingEveryValueABooleanHasIsRefused() {
        refuses("Flag", """
                module demo

                data Flag = Bool
                    invariant no = value /= true && value /= false
                """);
    }

    /** And denying every case of an enumeration, whose values are its cases. */
    @Test
    void denyingEveryCaseAnEnumerationHasIsRefused() {
        refuses("Painted", """
                module demo

                data Red
                data Green
                data Blue
                data Colour = Red | Green | Blue

                data Painted = { colour: Colour }
                    invariant no = colour /= Red && colour /= Green && colour /= Blue
                """);
    }

    /** Denying all but one of them leaves that one, and refuses nothing. */
    @Test
    void denyingAllButOneCaseIsAdmitted() {
        admits("""
                module demo

                data Red
                data Green
                data Blue
                data Colour = Red | Green | Blue

                data Painted = { colour: Colour }
                    invariant blue = colour /= Red && colour /= Green
                """);
    }

    /**
     * Two denials over a carrier whose values are not written out refuse nothing.
     *
     * <p>The other side of the reading above. What made the boolean a refusal was having its values
     * in hand to take away from; a string has no end of values, and a reading that answered the two
     * shapes alike would refuse this one.
     */
    @Test
    void twoDenialsOverAStringAreAdmitted() {
        admits("""
                module demo

                data Gender = String
                    invariant no = value /= "A" && value /= "B"
                """);
    }

    /** A rule this cannot read stated beside one it can narrows nothing further. */
    @Test
    void aRuleThatCannotBeReadBesideOneThatCanIsAdmitted() {
        admits("""
                module demo

                data Gender = String
                    invariant both = value == "A" && String.matches("[A-Z]", value)
                """);
    }

    /** A value written as an expression is the value it comes to, on both sides of the reading. */
    @Test
    void aValueWrittenAsAnExpressionIsTheValueItComesTo() {
        refuses("Joined", """
                module demo

                data Joined = String
                    invariant no = value == "A" ++ "B" && value == "AC"
                """);
        admits("""
                module demo

                data Joined = String
                    invariant fine = value == "A" ++ "B" && value == "AB"
                """);
    }

    /**
     * What each refusal suggests, named by the message and empty where it suggests nothing.
     *
     * <p>A refusal owes the author the reason. It does not owe a way out, and a way out written
     * where none holds is worse than none: the author makes the change, the model is refused again,
     * and what the compiler said turns out to have been a guess.
     */
    private static List<List<String>> suggestedBy(String source) {
        Compilation compilation = noValue(source);
        return compilation.diagnostics().values().stream()
                .flatMap(List::stream)
                .map(Located::diagnostic)
                .filter(each -> "E1013".equals(each.code()))
                .map(each -> each.notes().stream()
                        .map(note -> note.said().getClass().getSimpleName()).toList())
                .toList();
    }

    /**
     * A declaration whose rules cannot all hold is told that, and not that it refers to itself.
     *
     * <p>There is no field here to make optional. The sentence about self-reference was the only one
     * written, so every way of coming to no value was told the way one of them came to it.
     *
     * <p>The sentence names the position, because the reading that showed it can.
     * {@link souther.compiler.diag.msg.DataMessage.ItsRulesCannotAllHold} is what a domain that
     * could show only that the rules contradict leaves.
     */
    @Test
    void aDeclarationWhoseRulesCannotAllHoldIsNotToldItRefersToItself() {
        assertEquals(List.of("NothingIsLeftForThatPositionToHold"), saidBy(List.of("E1013"), """
                module demo

                data Bad = Int
                    invariant no = value >= 2 && value <= 1
                """));
    }

    /**
     * Remainders no whole number leaves together are rules that cannot all hold, and the sentence
     * names the position as it does for two ends that cross.
     *
     * <p>Each remainder is a number of its own to the reading of numeric constraints, so neither is
     * held against the other there. What ties them to the value is the class it is held to, and two
     * classes with no member in common are a value with none — beside two that share one, which is a
     * value with plenty.
     */
    @Test
    void remaindersNoNumberLeavesTogetherAreRefusedAndOnesThatShareOneAreNot() {
        assertEquals(List.of("NothingIsLeftForThatPositionToHold"), saidBy(List.of("E1013"), """
                module demo

                data Odd = Int
                    invariant both = Int.floorMod(value, 4) == 1 && Int.floorMod(value, 2) == 0
                """));
        admits("""
                module demo

                data Odd = Int
                    invariant both = Int.floorMod(value, 4) == 1 && Int.floorMod(value, 2) == 1
                """);
    }

    /**
     * Parts of a date no day of the calendar has are rules that cannot all hold, and the calendar
     * is what says so: the thirtieth of February is no date, the twenty-ninth is one every fourth
     * year, and in a year that is not one of those it is none.
     */
    @Test
    void partsOfADateNoDayHasAreRefusedAndOnesSomeDayHasAreNot() {
        assertEquals(List.of("NothingIsLeftForThatPositionToHold"), saidBy(List.of("E1013"), """
                module demo

                data Day = Date
                    invariant both = Date.month(value) == 2 && Date.day(value) == 30
                """));
        admits("""
                module demo

                data Day = Date
                    invariant both = Date.month(value) == 2 && Date.day(value) == 29
                """);
        assertEquals(List.of("NothingIsLeftForThatPositionToHold"), saidBy(List.of("E1013"), """
                module demo

                data Day = Date
                    invariant all = Date.year(value) == 2023 && Date.month(value) == 2
                        && Date.day(value) == 29
                """), "a year the twenty-ninth does not come round in");
        admits("""
                module demo

                data Day = Date
                    invariant all = Date.year(value) == 2024 && Date.month(value) == 2
                        && Date.day(value) == 29
                """);
    }

    /**
     * A class with no member where the value runs, or among the values the rules name, is no value
     * either: each rule is met by some value and no value meets both.
     *
     * <p>The class is read beside where the value runs and beside the values named, and met with
     * them where it is read. Each model is beside the nearest one whose rules leave a value.
     */
    @Test
    void aClassWithNoMemberWhereTheValueRunsIsRefusedAndOneWithAMemberIsNot() {
        for (String[] each : List.of(
                new String[] {"Int", "value == 1 && Int.floorMod(value, 2) == 0",
                        "value == 2 && Int.floorMod(value, 2) == 0"},
                new String[] {"Int", "(value == 1 || value == 3) && Int.floorMod(value, 2) == 0",
                        "(value == 1 || value == 4) && Int.floorMod(value, 2) == 0"},
                new String[] {"Date", "value == Date(\"2024-05-15\") && Date.day(value) == 1",
                        "value == Date(\"2024-05-01\") && Date.day(value) == 1"},
                new String[] {"Date", "value < Date(\"2024-01-01\") && Date.year(value) == 2025",
                        "value < Date(\"2026-01-01\") && Date.year(value) == 2025"})) {
            assertEquals(List.of("NothingIsLeftForThatPositionToHold"), saidBy(List.of("E1013"), """
                    module demo

                    data V = %s
                        invariant held = %s
                    """.formatted(each[0], each[1])), each[1]);
            admits("""
                    module demo

                    data V = %s
                        invariant held = %s
                    """.formatted(each[0], each[2]));
        }
    }

    /**
     * A declaration whose equalities admit no value is told the same thing, and told it once.
     *
     * <p>The sentence is about the rules and not about the carrier, since neither is the count. Two
     * equalities name one position twice, which is a range with one value in it read twice — so this
     * is the same shape as a pair of ends that cross and is told the same sentence.
     *
     * <p>What holds the record beside it out of the report is that granting the name a value leaves
     * the record with one: the record is not what the author has to change.
     */
    @Test
    void aDeclarationWhoseEqualitiesAdmitNoValueIsToldItsRulesCannotAllHold() {
        assertEquals(List.of("NothingIsLeftForThatPositionToHold"), saidBy(List.of("E1013"), """
                module demo

                data Gender = String
                    invariant no = value == "A" && value == "B"

                data Person = { gender: Gender }
                """));
    }

    /** And a set too small for its element is told about the two counts. */
    @Test
    void aSetItsElementCannotFillIsToldWhichCountsDoNotMeet() {
        assertEquals(List.of("ASetCannotBeFilledFromItsElement"), saidBy(List.of("E1013"), """
                module demo

                data One = Int
                    invariant only = value >= 1 && value <= 1

                data Pair = Set<One>
                    invariant two = Set.size(value) >= 2
                """));
    }

    /**
     * A cycle with nothing to stop it keeps the sentence it has.
     *
     * <p>The reading arrives at this one from the bottom the rising starts at, which is not a proof
     * of anything until the rising has finished. What the sentence rests on is that it did finish
     * with these two still at nothing.
     */
    @Test
    void aCycleWithNowhereToStopIsToldItNeedsAValueOfItself() {
        assertEquals(List.of("DataCannotBeConstructed"), saidBy(List.of("E1013"), """
                module demo

                data A = { b: B }
                data B = { a: A }
                """));
    }

    /** What would give a cycle a value, which depends on the way round it runs. */
    @Test
    void whatWouldGiveACycleAValueIsReadOffHowItRunsRound() {
        assertEquals(List.of(List.of("ItWouldHaveOneIfTheFieldCouldBeAbsent")), suggestedBy("""
                module demo

                data A = { b: B }
                data B = { a: A }
                """));
        assertEquals(List.of(List.of("ItWouldHaveOneIfTheCollectionCouldBeEmpty")), suggestedBy("""
                module demo

                data Tree = { children: List<Tree> }
                    invariant some = List.length(children) >= 1
                """), "which is not `write a List`, the collection already being one");
        assertEquals(List.of(List.of("ACaseThatDoesNotHoldItWouldGiveItOne")), suggestedBy("""
                module demo

                data Shape = Leaf | Branch
                data Leaf = { s: Shape }
                data Branch = { s: Shape }
                """));
    }

    /**
     * What a newtype wraps is suggested nothing.
     *
     * <p>Writing the `?` there is refused where a newtype is read — it wraps one value and takes its
     * representation, so there is nothing for it to be when the value is absent. The way out is at
     * whatever uses the name, which is not something a reading of this declaration can say.
     */
    @Test
    void aNewtypeThatReachesItselfIsSuggestedNothing() {
        assertEquals(List.of(List.of()), suggestedBy("""
                module demo

                data X = X
                """));
        assertEquals(List.of(List.of()), suggestedBy("""
                module demo

                data A = B
                data B = A
                """), "and the same round two of them");
    }

    /**
     * A declaration two lacks are reported of is suggested nothing for either.
     *
     * <p>Each of them is established by a reading with the other granted, so each suggestion is true
     * only while the other lack is supposed away. Made optional, `p` leaves `A` needing a `Y` that
     * needs an `A`; made optional, `q` leaves it needing an `X`. Neither is a way out, and both were
     * written as certainties.
     *
     * <p>One refusal and not two. Both lacks are said of the same declaration in the same words, and
     * what had been telling them apart was the pair of suggestions that did not hold.
     */
    @Test
    void aDeclarationTwoLacksAreSaidOfIsSuggestedNothing() {
        assertEquals(List.of(List.of()), suggestedBy("""
                module demo

                data A = { p: X, q: Y }
                data X = { a: A }
                data Y = { a: A }
                """));
    }

    private static String heldWith(String rule) {
        return """
                module demo

                data Held = Int invariant %s
                data Rec = { h: Held }
                """.formatted(rule);
    }

    /**
     * A rule whose arithmetic every value stops in leaves no value, though the form it comes to
     * has one. Every `Held` above nought stops at the sum.
     */
    @Test
    void aRuleEveryValueStopsInLeavesNoValue() {
        noValue(heldWith("value >= 1 && value + 9223372036854775807 > 0"));
    }

    /** The sum is worked out before the difference takes it away, so cancelling it saves nothing. */
    @Test
    void aSumCancelledAwayIsStillWorkedOut() {
        noValue(heldWith("value >= 1 && value + 9223372036854775807 - 9223372036854775807 >= 1"));
    }

    /** A divisor no value leaves non-nought is one no run gets past. */
    @Test
    void aQuotientByNoughtLeavesNoValue() {
        noValue(heldWith("value == 0 && 1 / value > 0"));
    }

    /** Where the left of an `||` holds, the right is not worked out. */
    @Test
    void aSumTheRunSkipsIsNotAskedToFit() {
        admits(heldWith("value == 1 || value + 9223372036854775807 > 0"));
    }

    /** The left of an `||` is worked out first, and a run that stops there reaches nothing. */
    @Test
    void aSumLeftOfAnOrIsAskedToFit() {
        noValue(heldWith("value >= 1 && (value +9223372036854775807 > 0 || value == 1)"));
    }

    /** A value that gets through the sum is a value. */
    @Test
    void aSumSomeValueGetsThroughLeavesAValue() {
        admits(heldWith("value == 0 && value + 9223372036854775807 > 0"));
    }
}
