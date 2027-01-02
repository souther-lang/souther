package souther.compiler.inputs;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.Choice;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Two choices are decided together where their conditions are one value, and nothing a condition
 * answers by is left out of what tells it: two that may answer differently on one run are two.
 */
class WhatDecidesAChoiceIsToldByTheValueTest {

    /** One pair of cases is ordered one way by one enumeration and the other way by another. */
    @Test
    void twoOrdersOfOnePairAreTwoValues() {
        List<WhatDecides> by = decidingTheChoicesOf("either(up(s, t), down(s, t))");
        assertNotEquals(by.getFirst(), by.getLast());
        List<WhatDecides> alike = decidingTheChoicesOf("either(up(s, t), up(s, t))");
        assertEquals(alike.getFirst(), alike.getLast());
    }

    /** What an operation orders by is the checker's to say, and no argument of it does. */
    @Test
    void aListSortedByTwoOrdersIsTwoValues() {
        List<WhatDecides> by = decidingTheChoicesOf(
                "either(inOneOrder([s, t]), inTheOther([s, t]))");
        assertNotEquals(by.getFirst(), by.getLast());
        List<WhatDecides> alike = decidingTheChoicesOf(
                "either(inOneOrder([s, t]), inOneOrder([s, t]))");
        assertEquals(alike.getFirst(), alike.getLast());
    }

    /** What a closure asks a behavior for one call it asks again for another. */
    @Test
    void twoCallsHandedAClosureThatAsksABehaviorAreTwoValues() {
        List<WhatDecides> asking = decidingTheChoicesOf("""
                {
                    let p = x -> ask(x) > 0
                    either(List.any(p, xs), List.any(p, xs))
                }""");
        assertNotEquals(asking.getFirst(), asking.getLast());
        List<WhatDecides> pure = decidingTheChoicesOf("""
                {
                    let p = x -> x > 0
                    either(List.any(p, xs), List.any(p, xs))
                }""");
        assertEquals(pure.getFirst(), pure.getLast());
    }

    /** Nothing added up is a number of the type it is added up at. */
    @Test
    void aListOfNothingIsAnotherValueAtAnotherType() {
        List<WhatDecides> by = decidingTheChoicesOf("either(noInts([]), noDecimals([]))");
        assertNotEquals(by.getFirst(), by.getLast());
        List<WhatDecides> alike = decidingTheChoicesOf("either(noInts([]), noInts([]))");
        assertEquals(alike.getFirst(), alike.getLast());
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
        return IntStream.range(0, Choice.of(choices.getFirst().value()).arms().size())
                .mapToObj(part -> on(choices.getFirst(), part, second.at(), read)
                        .armsARunMayTake(second.value(), read.rules().symbols(),
                                read.rules().newtypes()).stream().map(OneArm::part).toList())
                .toList();
    }

    private static InputReads on(Denotation choice, int part, InputReads reads, Read read) {
        return OneArm.of(choice, part, read.rules().symbols(), read.rules().newtypes())
                .on(reads, 1, read.rules().symbols(), read.rules().newtypes());
    }

    private record Read(Core body, InputReads reads, RuleReadingSource rules) {}

    private static List<WhatDecides> decidingTheChoicesOf(String body) {
        Read read = read(body);
        List<WhatDecides> out = choicesOf(read.body(), read.reads()).stream()
                .map(each -> decides(each, read)).toList();
        assertEquals(2, out.size(), "two choices are written");
        return out;
    }

    private static WhatDecides decides(Denotation choice, Read read) {
        return WhatDecides.of(choice, read.rules().symbols(), read.rules().newtypes());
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

                let up (x: E, y: E): Bool = x < y
                let down (x: F, y: F): Bool = x < y
                let inOneOrder (them: List<E>): Bool = List.isEmpty(List.sort(them))
                let inTheOther (them: List<F>): Bool = List.isEmpty(List.sort(them))
                let noInts (them: List<Int>): Bool = List.sum(them) == 0
                let noDecimals (them: List<Decimal>): Bool = List.sum(them) == 0.0m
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
                ElementBindings.of(analysis, rules.newtypes()), inputs.dependencies()), rules);
    }
}
