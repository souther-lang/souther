package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.query.Compilation;
import souther.compiler.query.ReadAs;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.TypeSymbols;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A value is one its rules are worked out of and come to true, and what the bounds read of a rule
 * is the rule over the whole numbers.
 *
 * <p>The two come apart wherever an operator stops a run on some operands. Under
 * {@code value + M > 0} the bounds read a value above {@code -M}, and a sum stops at every value
 * above nought. What this holds is that the rules' bounds are not then called the whole of what
 * they leave, that no value is shown where every value stops, and that the operators are found
 * wherever a run works them out — through a binding, a denial, and the side of a choice a run
 * reaches.
 */
class AnInvariantIsReadAsWorkedOutBeforeItIsReadAsTrueTest {

    private static final String MAX = "9223372036854775807";

    private static FieldDomains domainsOf(String rule) {
        return domainsOf("Int", rule);
    }

    private static FieldDomains domainsOf(String carrier, String rule) {
        return domainsOfRules(carrier, "invariant only = " + rule);
    }

    /** {@code invariants} are written whole, one rule to a line. */
    private static FieldDomains domainsOfRules(String carrier, String... invariants) {
        return domainsWith("", carrier, invariants);
    }

    /** The same beside {@code helpers}, which are declared before the type. */
    private static FieldDomains domainsWith(String helpers, String carrier, String... invariants) {
        return domainsOf(ACompiledModel.answered(source(helpers, carrier, invariants)));
    }

    /**
     * The same where no value gets through the rules, which the compiler refuses as a type with no
     * value.
     */
    private static FieldDomains domainsOfNoValue(String helpers, String carrier,
                                                 String... invariants) {
        return domainsOf(ACompiledModel.refusedWith(List.of("E1013"),
                Compilation.ofSource(source(helpers, carrier, invariants), "Main")));
    }

    private static String source(String helpers, String carrier, String... invariants) {
        return """
                module example.worked

                %s

                data Subject = %s
                    %s

                data Ok

                behavior take : (n: Subject) -> Ok
                let take (n) = Ok
                """.formatted(helpers, carrier, String.join("\n    ", invariants));
    }

    private static FieldDomains domainsOf(Compilation compilation) {
        String module = compilation.modules().get(0);
        TypeSymbol subject = TypeSymbols.declared(new TypeKey(module, "Subject"));
        return Rules.of(subject, RuleReadingContext.unshared(RuleReadings.of(compilation, module),
                ReadAs.THE_COMPILATION_DOES, TestDay.TODAY)).bounds();
    }

    private static void holdsNothing(String rule) {
        FieldDomains read = domainsOfNoValue("", "Int", "invariant only = " + rule);
        assertTrue(read.holdsNothing().isPresent(), rule + " is worked out by no value");
    }

    /** Where some value gets through, the bounds end where the sum stops. */
    @Test
    void aSumThatStopsSomeValuesEndsTheBounds() {
        FieldDomains read = domainsOf("value + " + MAX + " > 0");
        assertTrue(read.holdsNothing().isEmpty(), "nought gets through the sum");
        assertEquals(BigInteger.ZERO, mostOf(read), "the sum stops every value above nought");
        assertInstanceOf(ProjectionEvidence.CertifiedExact.class, read.projection());
    }

    /** A divisor is a number other than nought, whichever operation divides by it: nought is no
     *  value of a field a rule divides by, though it lies between values that are. */
    @Test
    void aDivisorIsNeverNought() {
        FieldDomains read = domainsOf("{ quotient: Int, remainder: Int }",
                "100 / quotient /= 7 && Int.floorMod(100, remainder) /= 7");
        for (String field : List.of("quotient", "remainder")) {
            RuleKey at = RuleKey.of(field);
            NumberAt<RuleKey> number = new NumberAt<>(at, NumberAt.OfWhatNumber.OWN_VALUE);
            assertTrue(read.composing(Map.of(number, Count.ZERO)).at(at).leavesNothing(), field);
            assertFalse(read.composing(Map.of(number, Count.of(1))).at(at).leavesNothing(), field);
        }
        assertFalse(read.projection().causes().stream().anyMatch(cause ->
                cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer));
    }

    /** And a rule dividing by nought itself is worked out by no value. */
    @Test
    void aRemainderByNoughtIsWorkedOutByNoValue() {
        holdsNothing("Int.floorMod(value + 1, 0) == 0");
    }

    /** A value is chosen where the rule and the program both leave it, and which of the ends no
     *  rule placed is kept beside it: the sum answers up to three and the difference from minus
     *  eight, and only the ceiling is a rule's. A field and a value that is its own alike. */
    @Test
    void anEndNoRulePutsStopsTheValueAndIsToldApart() {
        NumericDomain.Bounds stopped = new NumericDomain.Bounds(
                Endpoint.inclusive(Count.of(-8)), Endpoint.inclusive(Count.of(3)));
        NumericDomain.Bounds placed = new NumericDomain.Bounds(null, stopped.max());
        String rule = "%1$s <= 5 && %1$s + 9223372036854775804 /= 0"
                + " && %1$s - 9223372036854775800 /= 0";
        for (ChosenIn chosen : List.of(
                domainsOf("{ n: Int }", rule.formatted("n")).composing(Map.of())
                        .at(RuleKey.of("n")).chosen(),
                domainsOf(rule.formatted("value")).composing(Map.of())
                        .at(RuleKey.THE_VALUE).chosen())) {
            assertEquals(stopped, chosen.run());
            assertEquals(placed, chosen.placedByRules());
        }
    }

    /** A value kept out between the ends is one the rest of the rules may leave alone: the last
     *  members of a class in a run, and the last of the values a rule names. */
    @Test
    void theOnlyValuesLeftAreNoneWhereTheProgramStopsAtEach() {
        holdsNothing("Int.floorMod(value, 7) == 3 && value >= 0 && value <= 10"
                + " && Int.floorMod(0, value - 3) == 0 && value /= 10");
        holdsNothing("(value == 3 || value == 5) && Int.floorMod(0, value - 3) == 0"
                + " && Int.floorMod(0, value - 5) == 0");
    }

    /** Two runs apart hold no value where the numbers in them are each kept out: as no member of
     *  the class, as a member a rule names, or as one the rules are not worked out at. Between the
     *  runs lies the member that the ends around both would find. */
    @Test
    void whatIsKeptOutOfEachOfTwoRunsLeavesNothing() {
        String runs = "((value >= 1 && value <= 2) || (value >= 4 && value <= %d))";
        holdsNothing(runs.formatted(5) + " && Int.floorMod(value, 3) == 0");
        holdsNothing(runs.formatted(7) + " && Int.floorMod(value, 3) == 0 && value /= 6");
        holdsNothing(runs.formatted(4) + " && value /= 1 && Int.floorMod(0, value - 2) == 0"
                + " && Int.floorMod(0, value - 4) == 0");
    }

    /** One remainder is one number however it is written, so what one spelling is held away from is
     *  met with what another leaves: nothing where that is the one number left, and the class of the
     *  one that remains where the spellings leave one between them. */
    @Test
    void theSpellingsOfOneRemainderAreMetWithTheNumbersTheyAreHeldAwayFrom() {
        holdsNothing("Int.floorMod(value, 7) == 3 && Int.floorMod(value + 7, 7) /= 3");
        HeldClass held = domainsOf("Int.floorMod(value, 7) >= 5 && Int.floorMod(value + 7, 7) /= 5")
                .composing(Map.of()).at(RuleKey.THE_VALUE).chosen().heldTo();
        assertTrue(held.holds(BigInteger.valueOf(6)));
        assertFalse(held.holds(BigInteger.valueOf(5)));
    }

    /** What is worked out of a number made of the value is no range of the value, so the bounds of
     *  the value are not then the whole of what the rule leaves it: every third value stops the
     *  sum, and they lie between values that do not. */
    @Test
    void aSumOfARemainderThatStopsSomeLeavesTheBoundsShortOfTheRule() {
        String sum = "(Int.floorMod(value, 3) + 9223372036854775806)";
        assertInstanceOf(ProjectionEvidence.NotCertified.class,
                domainsOf(sum + " - " + sum + " == 0").projection());
    }

    /** And where it leaves the number one value, the value is held to the class that is: a
     *  remainder by two and the greatest number come to a sum at the even values alone. */
    @Test
    void aSumThatLeavesARemainderOneValueHoldsTheValueToItsClass() {
        String sum = "(Int.floorMod(value, 2) + " + MAX + ")";
        HeldClass held = domainsOf(sum + " - " + sum + " == 0").composing(Map.of())
                .at(RuleKey.THE_VALUE).chosen().heldTo();
        assertTrue(held.holds(BigInteger.TWO));
        assertFalse(held.holds(BigInteger.ONE));
    }

    /** A sum of two values is stopped at by neither on its own, which the bounds do not say. */
    @Test
    void aSumOfTwoValuesThatStopsSomeLeavesTheBoundsShortOfTheRule() {
        assertInstanceOf(ProjectionEvidence.NotCertified.class,
                domainsOf("{ a: Int, b: Int }", "a + b > 0").projection());
    }

    /** The greatest value the rules leave the subject. */
    private static BigInteger mostOf(FieldDomains read) {
        return read.leftAt(RuleKey.THE_VALUE, NumberAt.OfWhatNumber.OWN_VALUE)
                .greatestWhole();
    }

    /** And where no value stops, nothing is asked of the bounds. */
    @Test
    void aSumThatStopsNoValueLeavesTheBoundsTheWholeOfTheRule() {
        FieldDomains read = domainsOf("value >= 0 && value <= 100 && value + 1 > 0");
        assertTrue(read.holdsNothing().isEmpty());
        assertInstanceOf(ProjectionEvidence.CertifiedExact.class, read.projection());
    }

    /**
     * What a choice is worked out on before it chooses is read as worked out, whichever way the
     * choice is written: the condition of an {@code if} and what a {@code match} matches on alike.
     * A sum there that stops no value asks nothing of the bounds, and one that stops some ends
     * them.
     */
    @Test
    void whatAChoiceIsWorkedOutOnIsReadAsWorkedOutWhicheverWayItIsWritten() {
        String fork = "if value + %s > 0 then value >= 0 else value >= 0";
        String match = "match List.get(value + %s, [1, 2]) with | Some x -> x > 0"
                + " | None -> value >= 0";
        for (String added : new String[] {"1", MAX}) {
            FieldDomains ofTheFork = inAHundred(fork.formatted(added));
            FieldDomains ofTheMatch = inAHundred(match.formatted(added));
            assertEquals(causes(ofTheFork), causes(ofTheMatch), added);
            BigInteger most = BigInteger.valueOf(added.equals(MAX) ? 0 : 100);
            assertEquals(most, mostOf(ofTheFork), added);
            assertEquals(most, mostOf(ofTheMatch), added);
        }
    }

    /** The bounds of {@code chosen} over a value from nought to a hundred. */
    private static FieldDomains inAHundred(String chosen) {
        return domainsOf("value >= 0 && value <= 100 && (" + chosen + ")");
    }

    /** The kinds of cause {@code read} is short of the rule for. */
    private static Set<Class<?>> causes(FieldDomains read) {
        Set<Class<?>> out = new HashSet<>();
        read.projection().causes().forEach(cause -> out.add(cause.getClass()));
        return out;
    }

    /** The left of a choice is worked out first, so the right is reached where it fails. */
    @Test
    void theSideOfAChoiceAnOtherSideFailsToHoldIsWorkedOut() {
        holdsNothing("value >= 1 && (value == 0 || value + " + MAX + " > 0)");
    }

    /** Where the left may hold, the right is reached only past it, and is not asked of every value. */
    @Test
    void theSideOfAChoiceOnlyReachedPastTheOtherIsNotAskedOfEveryValue() {
        FieldDomains read = domainsOf("value >= 0 && (value == 0 || value + " + MAX + " > 0)");
        assertTrue(read.holdsNothing().isEmpty(), "nought holds the left");
    }

    /** And the bounds are then not called the whole of what the rule leaves. */
    @Test
    void aChoiceWhoseSideMayStopARunLeavesTheBoundsShortOfTheRule() {
        FieldDomains read = domainsOf("value >= 0 && (value == 0 || value + " + MAX + " > 0)");
        assertInstanceOf(ProjectionEvidence.NotCertified.class, read.projection());
    }

    /** A denial carries the operators in it all the same. */
    @Test
    void aSumUnderADenialIsWorkedOut() {
        holdsNothing("value >= 1 && Bool.not(value + " + MAX + " <= 0)");
    }

    /** What is known of the value is all of the rules', whichever clause it was written in. */
    @Test
    void theLeftOfAChoiceIsRefutedByAnotherClauseWhicheverCameFirst() {
        for (boolean choiceFirst : new boolean[] {false, true}) {
            String choice = "invariant choice = value == 0 || value + " + MAX + " > 0";
            String floor = "invariant floor = value >= 1";
            FieldDomains read = choiceFirst ? domainsOfNoValue("", "Int", choice, floor)
                    : domainsOfNoValue("", "Int", floor, choice);
            assertTrue(read.holdsNothing().isPresent(), "the choice written "
                    + (choiceFirst ? "first" : "second"));
        }
    }

    /** A product of two values is worked out wherever the ends each is held to keep it inside. */
    @Test
    void aProductOfTwoHeldValuesIsReadAsAnswering() {
        FieldDomains read = domainsOf("value >= 1 && value <= 1000 && value * value >= 4");
        assertFalse(read.projection().causes().stream().anyMatch(cause ->
                cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer));
    }

    /** And where nothing holds them, it may stop a run where no region says. */
    @Test
    void aProductOfTwoUnheldValuesIsNotReadAsAnswering() {
        FieldDomains read = domainsOf("value * value >= 4");
        assertTrue(read.projection().causes().stream().anyMatch(cause ->
                cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer));
    }

    /** An operand is a value of the type the operator takes, so it is held to what the type holds. */
    @Test
    void aDifferenceOfTwoValuesOfATypeFitsThatType() {
        FieldDomains read = domainsOfRules("{ ys: List<Int>, zs: List<Int> }",
                "invariant apart = List.length(zs) >= 1 && List.length(ys) - List.length(zs) >= "
                        + "9223372036854775806");
        assertTrue(read.holdsNothing().isEmpty(), "a list of the greatest length beside one of one");
        assertInstanceOf(ProjectionEvidence.CertifiedExact.class, read.projection());
    }

    /** What a helper is handed is worked out where the helper is called, whatever it does with it. */
    @Test
    void aSumHandedToAHelperIsWorkedOut() {
        FieldDomains read = domainsOfNoValue("let positive (n: Int): Bool = n > 0", "Int",
                "invariant only = value >= 1 && positive(value + " + MAX + ")");
        assertTrue(read.holdsNothing().isPresent());
    }

    /** And through a helper that hands it on. */
    @Test
    void aSumHandedThroughTwoHelpersIsWorkedOut() {
        FieldDomains read = domainsOfNoValue("""
                let inner (n: Int): Bool = n > 0
                let outer (n: Int): Bool = inner(n)""", "Int",
                "invariant only = value >= 1 && outer(value + " + MAX + ")");
        assertTrue(read.holdsNothing().isPresent());
    }

    /** And one the helper never reads is worked out all the same. */
    @Test
    void aSumHandedToAHelperThatIgnoresItIsWorkedOut() {
        FieldDomains read = domainsOfNoValue("let always (n: Int): Bool = true", "Int",
                "invariant only = value >= 1 && always(value + " + MAX + ")");
        assertTrue(read.holdsNothing().isPresent());
    }

    /** The right of a choice whose left holds wherever the clause does is never worked out. */
    @Test
    void theRightOfAChoiceTheLeftAlwaysSatisfiesIsNotAsked() {
        FieldDomains read = domainsOf("value == 1 && (value == 1 || value + " + MAX + " > 0)");
        assertTrue(read.holdsNothing().isEmpty(), "one gets through");
        assertFalse(read.projection().causes().stream().anyMatch(cause ->
                cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer));
    }

    /** What a rule asks does not turn on the order its clauses were written in. */
    @Test
    void whatTwoClausesAskIsTheSameInEitherOrder() {
        String sum = "invariant sum = value + " + MAX + " > 0";
        String floor = "invariant floor = value >= 1";
        assertTrue(domainsOfNoValue("", "Int", sum, floor).holdsNothing().isPresent());
        assertTrue(domainsOfNoValue("", "Int", floor, sum).holdsNothing().isPresent());
    }

    /** A call that may end a run is no less one for not being an operator. */
    @Test
    void aCallThatMayEndARunLeavesTheBoundsShortOfTheRule() {
        FieldDomains read = domainsOf("List.length(List.rangeInclusive(0, value)) >= 1");
        assertTrue(read.projection().causes().stream().anyMatch(cause ->
                cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer),
                "a list longer than a List holds ends the run");
    }

    /** And one that ends none is read as any other part is. */
    @Test
    void aCallThatEndsNoRunIsReadAsAnyOtherPartIs() {
        FieldDomains read = domainsOf("String", "String.length(value) >= 1");
        assertFalse(read.projection().causes().stream().anyMatch(cause ->
                cause instanceof ProjectionEvidence.Cause.OperatorsNotShownToAnswer));
    }

    /** An operator no region is written for is not read as answering everywhere. */
    @Test
    void anOperatorWithNoRegionLeavesTheBoundsShortOfTheRule() {
        FieldDomains read = domainsOf("String", "String.length(value ++ value) >= 1");
        assertInstanceOf(ProjectionEvidence.NotCertified.class, read.projection(),
                "a join may be longer than a String holds, which nothing here says where");
    }

    /** A decimal sum answers wherever its operands are, and is read as any other part is. */
    @Test
    void aDecimalSumIsReadAsAnyOtherPartIs() {
        FieldDomains read = domainsOf("Decimal", "value + 1.5m > 0.0m");
        assertInstanceOf(ProjectionEvidence.CertifiedExact.class, read.projection());
        assertTrue(read.shownToHoldAValue(), "a value is exhibited, nought");
    }
}
