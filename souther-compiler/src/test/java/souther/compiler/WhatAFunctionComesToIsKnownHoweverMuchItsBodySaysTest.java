package souther.compiler;

import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a function a body binds answers is read off its body where it is applied, however much that
 * body and those of the functions it applies say together. A rule that what it answers breaks is
 * reported there as it would be were the function not written.
 */
class WhatAFunctionComesToIsKnownHoweverMuchItsBodySaysTest {

    /** {@code applied} built into a value that is never below zero, where {@code g} answers what it
     *  is given through two functions of 160 bindings each. */
    private static String source(String applied) {
        return "module m\ndata P = Int\n    invariant value >= 0\n"
                + "behavior f : (b: Int) -> P\nlet f (b) = {\n"
                + "    let h = x -> " + bindings("x") + "\n"
                + "    let g = x -> " + bindings("h(x)") + "\n"
                + "    P(" + applied + ")\n}\n";
    }

    private static String bindings(String answer) {
        return "{\n    let a0 = x\n"
                + IntStream.range(1, 160).mapToObj(i -> "    let a" + i + " = a" + (i - 1) + "\n")
                        .collect(Collectors.joining())
                + "    " + answer + "\n    }";
    }

    private static Compilation model(String applied) {
        return Compilation.ofSource(source(applied), "m");
    }

    @Test
    void aValueThatBreaksTheRuleIsRefused() {
        ACompiledModel.refusedWith(List.of("E2010"), model("g(-1)"));
    }

    @Test
    void oneThatMayBreakItIsWarnedOf() {
        assertEquals(List.of("E2011"), ACompiledModel.compiles(model("g(b)")).warnings().stream()
                .map(each -> each.diagnostic().code()).toList());
    }
}
