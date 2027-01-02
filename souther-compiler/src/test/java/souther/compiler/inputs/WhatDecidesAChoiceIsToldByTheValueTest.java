package souther.compiler.inputs;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Two choices are decided together where their conditions are one value, and nothing a condition
 * answers by is left out of what tells it: two that may answer differently on one run are two.
 */
class WhatDecidesAChoiceIsToldByTheValueTest {

    /** One pair of cases is ordered one way by one enumeration and the other way by another. */
    @Test
    void twoOrdersOfOnePairAreTwoValues() {
        List<Set<WhatDecides<?>>> by = decidingTheChoicesOf("either(up(s, t), down(s, t))");
        assertNotEquals(by.getFirst(), by.getLast());
        List<Set<WhatDecides<?>>> alike = decidingTheChoicesOf("either(up(s, t), up(s, t))");
        assertEquals(alike.getFirst(), alike.getLast());
    }

    /** What an operation orders by is the checker's to say, and no argument of it does. */
    @Test
    void aListSortedByTwoOrdersIsTwoValues() {
        List<Set<WhatDecides<?>>> by = decidingTheChoicesOf(
                "either(inOneOrder([s, t]), inTheOther([s, t]))");
        assertNotEquals(by.getFirst(), by.getLast());
        List<Set<WhatDecides<?>>> alike = decidingTheChoicesOf(
                "either(inOneOrder([s, t]), inOneOrder([s, t]))");
        assertEquals(alike.getFirst(), alike.getLast());
    }

    /** What a closure asks a behavior for one call it asks again for another. */
    @Test
    void twoCallsHandedAClosureThatAsksABehaviorAreTwoValues() {
        List<Set<WhatDecides<?>>> asking = decidingTheChoicesOf("""
                {
                    let p = x -> ask(x) > 0
                    either(List.any(p, xs), List.any(p, xs))
                }""");
        assertNotEquals(asking.getFirst(), asking.getLast());
        List<Set<WhatDecides<?>>> pure = decidingTheChoicesOf("""
                {
                    let p = x -> x > 0
                    either(List.any(p, xs), List.any(p, xs))
                }""");
        assertEquals(pure.getFirst(), pure.getLast());
    }

    /** Nothing added up is a number of the type it is added up at. */
    @Test
    void aListOfNothingIsAnotherValueAtAnotherType() {
        List<Set<WhatDecides<?>>> by = decidingTheChoicesOf("either(noInts([]), noDecimals([]))");
        assertNotEquals(by.getFirst(), by.getLast());
        List<Set<WhatDecides<?>>> alike = decidingTheChoicesOf("either(noInts([]), noInts([]))");
        assertEquals(alike.getFirst(), alike.getLast());
    }

    /** Half of a whole number is none of it and half of a decimal is not, and nothing beside the
     *  two products says which they are. */
    @Test
    void aProductOfNothingIsAnotherValueAtAnotherTypeThroughANameForTheList() {
        List<Set<WhatDecides<?>>> by = decidingTheChoicesOf(
                "{\n let none = []\n either(halvesAnInt(none), halvesADecimal(none))\n}");
        assertNotEquals(by.getFirst(), by.getLast());
    }

    /** Which side of an equality a value is on is no part of it, whatever the two hash to: these
     *  texts to one number. */
    @Test
    void anEqualityIsOneValueWhicheverWayRoundItsSidesAre() {
        List<Set<WhatDecides<?>>> by = decidingTheChoicesOf(
                "either(\"Aa\" == \"BB\", \"BB\" == \"Aa\")");
        assertEquals(by.getFirst(), by.getLast());
        List<Set<WhatDecides<?>>> within = decidingTheChoicesOf(
                "either((\"Aa\" == \"BB\") == (n == k), (k == n) == (\"BB\" == \"Aa\"))");
        assertEquals(within.getFirst(), within.getLast());
        List<Set<WhatDecides<?>>> others = decidingTheChoicesOf(
                "either(\"Aa\" == \"BB\", \"Aa\" == \"Aa\")");
        assertNotEquals(others.getFirst(), others.getLast());
    }

    /** That a value is of a case says nothing of whether it can be built, asked of one value. */
    @Test
    void whichCaseAValueIsLeavesEveryArmOfAnAttemptToBuildIt() {
        assertEquals(List.of(List.of(0, 1), List.of(0, 1)), leftOfTheSecond("""
                (match wide(Pos { value = n }) with
                 | Pos -> 1
                 | C -> 2) + (if Pos { value = n } as p then 1 else 2)"""));
    }

    /** Three cases parted one from two and another from two are three ways and not four, and a
     *  choice by another value beside them is as many of each as it has arms. */
    @Test
    void choicesByOneValueAreAsManyWaysAsTheyTellCasesApart() {
        Read read = read("""
                (match t with
                 | C -> 1
                 | D | G -> 2) + (match t with
                 | D -> 1
                 | C | G -> 2) + (match s with
                 | A -> 1
                 | B -> 2)""");
        List<Denotation> choices = choicesOf(read.body(), read.reads());
        WaysApart ways = WaysApart.ONE;
        List<Long> many = new ArrayList<>();
        for (Denotation choice : choices) {
            ways = ways.byTheArmsOf(choice, read.input());
            many.add(ways.many());
        }
        assertEquals(List.of(2L, 3L, 6L), many);
    }

    /** What a value turns on is held a value at a time: one made of the one before it holds what
     *  it asks itself, however many there are before. */
    @Test
    void aValueHoldsWhatItAsksItselfAndNotWhatTheOnesBeforeItAsk() {
        List<Integer> held = Stream.of(2, 5).map(length -> {
            Read read = read("{\n    let a0 = k\n" + IntStream.rangeClosed(1, length)
                    .mapToObj(i -> "    let a%d = (if n > %d then 1 else 2) + a%d\n"
                            .formatted(i, i, i - 1)).collect(Collectors.joining())
                    + "    (if a" + length + " > 0 then 1 else 2)\n}");
            Denotation choice = choicesOf(read.body(), read.reads()).getLast();
            Core last = switch (Core.withoutStanding(choice.value())) {
                case Core.If fork when Core.withoutStanding(fork.cond())
                        instanceof Core.Binary compared -> compared.left();
                case Core other -> throw new AssertionError("a comparison decides it: " + other);
            };
            return new WhatAValueTurnsOn(read.rules().symbols(), read.rules().newtypes())
                    .of(new ValueRead.Asked(ValueRead.placeOf(last), choice.at().names()))
                    .own().size();
        }).toList();
        assertEquals(held.getFirst(), held.getLast());
    }

    /** One comparison has as many spellings as its sides and its denial give it, and a run on an
     *  arm by one of them is on the arm by each other that holds with it. */
    @Test
    void aComparisonAndItsDenialAreOneValueHoweverTheyAreWritten() {
        for (String holding : List.of("n < k", "k > n", "Bool.not(n >= k)", "Bool.not(k <= n)")) {
            String first = "(if n < k then 1 else 2)";
            assertEquals(List.of(List.of(0), List.of(1)),
                    leftOfTheSecond(first + " + (if " + holding + " then 1 else 2)"), holding);
            assertEquals(List.of(List.of(1), List.of(0)),
                    leftOfTheSecond(first + " + (if Bool.not(" + holding + ") then 1 else 2)"),
                    holding);
        }
        assertEquals(List.of(List.of(0, 1), List.of(0, 1)),
                leftOfTheSecond("(if n < k then 1 else 2) + (if k < n then 1 else 2)"));
    }

    /** An arm is taken on the cases it names that no arm before it does, whatever the order and
     *  the grouping another match of the value names them in. */
    @Test
    void anArmOfAMatchLeavesTheArmsOfAnotherNamingACaseOfIt() {
        assertEquals(List.of(List.of(1), List.of(0), List.of(1)), leftOfTheSecond("""
                (match t with
                 | C -> 1
                 | D -> 2
                 | G -> 3) + (match t with
                 | D -> 1
                 | C | G -> 2)"""));
        assertEquals(List.of(List.of(0, 1), List.of(2)), leftOfTheSecond("""
                (match t with
                 | C | D -> 1
                 | G -> 2) + (match t with
                 | C -> 1
                 | D -> 2
                 | G -> 3)"""));
    }

    /** What a list holds stands where the arms a run takes have it stand, and nothing is said of
     *  the one arm none takes. */
    @Test
    void whatAListHoldsStandsWhereTheArmsARunTakesHaveIt() {
        assertEquals(elementsOf("if n < 3 then xs else xs"),
                elementsOf("if n < 3 then (if n < 3 then xs else [k]) else xs"));
        assertNotEquals(elementsOf("if n < 3 then xs else xs"),
                elementsOf("if n < 3 then xs else [k]"));
    }

    private static Object elementsOf(String list) {
        Read read = read("List.sum(" + list + ")");
        Core summed = switch (Core.withoutStanding(read.body())) {
            case Core.PreservedCall sum -> sum.args().getFirst();
            case Core other -> throw new AssertionError("a sum is a call: " + other);
        };
        return read.reads().everyElementOf(summed, read.rules().newtypes());
    }

    /** Two that differ in one text at the bottom are found to be two however many ways lead down to
     *  it: forty names, each read twice by the next, the two texts hashing to one number. */
    @Test
    void twoValuesSharingTheirPartsAreToldApart() {
        String names = "{\n    let a0 = \"Aa\" == \"Aa\"\n    let b0 = \"Aa\" == \"BB\"\n"
                + IntStream.rangeClosed(1, 40).mapToObj(i -> Stream.of("a", "b")
                        .map(of -> "    let %1$s%2$d = %1$s%3$d == %1$s%3$d\n"
                                .formatted(of, i, i - 1)).collect(Collectors.joining()))
                        .collect(Collectors.joining());
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            List<Set<WhatDecides<?>>> by = decidingTheChoicesOf(names + "    either(a40, b40)\n}");
            assertNotEquals(by.getFirst(), by.getLast());
        });
    }

    /** A value is read in one reading past arms that say nothing of it: of none of the values it
     *  is made of, through however many names. */
    @Test
    void aValueIsReadAlikePastAnArmThatSaysNothingOfIt() {
        Read read = read("""
                {
                    let b = if n > 0 then k else 0
                    let c = b + 1
                    (if k > 7 then 1 else 2) + (if n > 0 then 1 else 2) + (if c > 0 then 1 else 2)
                }""");
        List<Denotation> choices = choicesOf(read.body(), read.reads());
        Denotation value = choices.getLast();
        InputReads bare = value.at();
        assertEquals(bare.readHere(value), on(choices.get(0), 0, bare, read).readHere(value));
        assertNotEquals(bare.readHere(value), on(choices.get(1), 0, bare, read).readHere(value));
    }

    /** Of each arm of the first of two choices, the arms of the second a run on it may take. */
    private static List<List<Integer>> leftOfTheSecond(String body) {
        Read read = read(body);
        List<Denotation> choices = choicesOf(read.body(), read.reads());
        Denotation second = choices.getLast();
        return armsOf(choices.getFirst(), read).stream()
                .map(arm -> arm.on(second.at())
                        .armsARunMayTake(second.value(), read.rules().symbols(),
                                read.rules().newtypes()).stream().map(OneArm::part).toList())
                .toList();
    }

    private static InputReads on(Denotation choice, int part, InputReads reads, Read read) {
        return armsOf(choice, read).get(part).on(reads);
    }

    private static List<OneArm> armsOf(Denotation choice, Read read) {
        return choice.at().armsARunMayTake(choice.value(), read.rules().symbols(),
                read.rules().newtypes());
    }

    private record Read(Core body, InputReads reads, InputReading input) {

        RuleReadingSource rules() {
            return input.rules();
        }
    }

    private static List<Set<WhatDecides<?>>> decidingTheChoicesOf(String body) {
        Read read = read(body);
        List<Set<WhatDecides<?>>> out = choicesOf(read.body(), read.reads()).stream()
                .map(each -> each.at().askedToChoose(each.value(), read.rules().symbols(),
                        read.rules().newtypes())).toList();
        assertEquals(2, out.size(), "two choices are written");
        return out;
    }

    /** Each choice of a sum, read where the names on the way to it are bound. */
    private static List<Denotation> choicesOf(Core body, InputReads reads) {
        return switch (Core.withoutStanding(body)) {
            case Core.LetIn let -> choicesOf(let.body(), reads.and(let.binder(), let.value()));
            case Core.Binary sum -> {
                List<Denotation> out = new ArrayList<>(choicesOf(sum.left(), reads));
                out.addAll(choicesOf(sum.right(), reads));
                yield out;
            }
            case Core.If choice -> List.of(new Denotation(choice, reads));
            case Core.Match choice -> List.of(new Denotation(choice, reads));
            case Core.IfConstructed choice -> List.of(new Denotation(choice, reads));
            default -> List.of();
        };
    }

    /** A behavior answering {@code body}. */
    private static Read read(String body) {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module demo

                data A
                data B
                data E = A | B
                data F = B | A
                data C
                data D
                data G
                data H = C | D | G
                data Pos = { value: Int }
                    invariant value > 0
                data W = Pos | C

                let up (x: E, y: E): Bool = x < y
                let down (x: F, y: F): Bool = x < y
                let inOneOrder (them: List<E>): Bool = List.isEmpty(List.sort(them))
                let inTheOther (them: List<F>): Bool = List.isEmpty(List.sort(them))
                let noInts (them: List<Int>): Bool = List.sum(them) == 0
                let noDecimals (them: List<Decimal>): Bool = List.sum(them) == 0.0m
                let halvesAnInt (them: List<Int>): Bool =
                    List.product(them) / (List.product(them) + List.product(them))
                        == List.product(them)
                let halvesADecimal (them: List<Decimal>): Bool =
                    List.product(them) / (List.product(them) + List.product(them))
                        == List.product(them)
                let wide (w: W): W = w
                let either (a: Bool, b: Bool): Int = (if a then 1 else 0) + (if b then 10 else 0)

                behavior ask : (n: Int) -> Int

                behavior g : (s: E, t: %s, n: Int, k: Int, xs: List<Int>) -> Int
                %s
                let g (s, t, n, k, xs%s) = %s
                """.formatted(body.contains("match t") ? "H" : "E",
                        body.contains("ask(") ? "    depends on ask" : "",
                        body.contains("ask(") ? ", ask" : "", body), "Main"));
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked("demo")).value()
                .analysisBodies().get("g");
        RuleReadingSource rules = RuleReadings.of(compilation, "demo");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs("demo")).value().get("g");
        return new Read(analysis.core(), InputReads.ofParametersWhereCallsStand(
                inputs.parameterReads(), inputs.declared(rules),
                ElementBindings.of(analysis, rules.newtypes()), inputs.dependencies()),
                inputs.reading(rules));
    }
}
