package souther.compiler.check;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import souther.compiler.ACompiledModel;

/**
 * A body that comes to one value twice compiles: what the check records of a value under its name
 * is one answer, whichever writing of the value it reads and on whichever application of a
 * function value it reads it.
 */
class WhatIsKnownOfAValueIsTheSameHoweverOftenItIsReadTest {

    /** A comparison written from either of its sides is one statement, and so is what choosing an
     *  arm on it settles: of two numbers, of numbers that cancel, and beside another comparison. */
    @ParameterizedTest
    @ValueSource(strings = {
            "(if p > q then p else q) + (if q < p then p else q)",
            "(if p >= q then p else q) + (if q <= p then p else q)",
            "(if p == q then p else 1) + (if q == p then p else 1)",
            "(if p > p then p else q) + (if p < p then p else q)",
            "(if p > 1 && q > 1 then p else q) + (if 1 < p && 1 < q then p else q)"})
    void aComparisonWrittenFromEitherSide(String body) {
        ACompiledModel.answered("""
                module Main
                behavior t : (p: Int, q: Int) -> Int
                let t (p, q) = %s
                """.formatted(body));
    }

    /** The inner list is made on each application of {@code h}, and its length is bounded by the
     *  length of what that application was handed. */
    @ParameterizedTest
    @ValueSource(strings = {"[1, 2]", "[p, 2]"})
    void anEvaluationInAFunctionAppliedToEachElement(String elements) {
        ACompiledModel.answered("""
                module Main
                let h (a: Int) : Int =
                    if a > 0 then List.sum(List.map(x -> x, List.map(y -> y, [a]))) else 1
                behavior t : (p: Int) -> Int
                let t (p) = List.sum(List.map(h, %s))
                """.formatted(elements));
    }
}
