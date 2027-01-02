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

import java.util.ArrayList;
import java.util.List;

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

    /** Each {@code if} of a sum, read where the names on the way to it are bound. */
    private static List<Denotation> choicesOf(Core body, InputReads reads) {
        return switch (Core.withoutStanding(body)) {
            case Core.LetIn let -> choicesOf(let.body(), reads.and(let.binder(), let.value()));
            case Core.Binary sum -> {
                List<Denotation> out = new ArrayList<>(choicesOf(sum.left(), reads));
                out.addAll(choicesOf(sum.right(), reads));
                yield out;
            }
            case Core.If choice -> List.of(new Denotation(choice, reads));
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

                let up (x: E, y: E): Bool = x < y
                let down (x: F, y: F): Bool = x < y
                let inOneOrder (them: List<E>): Bool = List.isEmpty(List.sort(them))
                let inTheOther (them: List<F>): Bool = List.isEmpty(List.sort(them))
                let either (a: Bool, b: Bool): Int = (if a then 1 else 0) + (if b then 10 else 0)

                behavior ask : (n: Int) -> Int

                behavior g : (s: E, t: E, n: Int, xs: List<Int>) -> Int
                %s
                let g (s, t, n, xs%s) = %s
                """.formatted(body.contains("ask(") ? "    depends on ask" : "",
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
