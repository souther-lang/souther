package souther.compiler.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import souther.compiler.ACompiledModel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the body of a value holds is measured wherever the value is built.
 *
 * <p>A behavior's body is read in one tree and run in another, and the two build a value in places
 * of their own. A comparison the value holds is looked for in the tree that runs by what the source
 * says of it, so it is found whichever copy of a function it stands in and whichever region the
 * value was built for.
 */
class WhatAValueHoldsIsMeasuredWhereverItIsBuiltTest {

    private static final String BINDS_A_FUNCTION = """
            {
                let g = q -> q + (if limit > 1 then 2 else 1)
                g(1) + g(2)
            }
            """;

    enum Model {

        A_VALUE_BINDING_A_FUNCTION("let total = " + BINDS_A_FUNCTION, "if b then total else 2"),

        A_VALUE_OF_A_VALUE_BINDING_ONE("let inner = " + BINDS_A_FUNCTION
                + "let total = inner + limit\n", "if b then total else 2"),

        A_VALUE_CALLING_A_HELPER_THAT_BINDS_ONE(
                "let h (n: Int) : Int = " + BINDS_A_FUNCTION + "let total = h(1) + limit\n",
                "if b then total else 2"),

        A_VALUE_NAMED_IN_A_BLOCK_HANDED_TO_AN_OPERATION(
                "let one = if limit > 2 then 1 else 0\n",
                "List.sum(List.map(x -> x + one, [1, 2]))"),

        A_VALUE_NAMED_IN_A_BLOCK_OF_A_HELPER_CALLED_TWICE("""
                let one = if limit > 2 then 1 else 0
                let s (n: Int) : Int = List.sum(List.map(x -> x + one + n, [1, 2]))
                """, "s(1) + s(2)");

        private final String source;

        Model(String declared, String body) {
            this.source = "module m exposing (f)\nlet limit = 3\n" + declared
                    + "behavior f : (b: Bool) -> Int\nlet f (b) = " + body + "\n";
        }
    }

    @ParameterizedTest
    @EnumSource(Model.class)
    void theComparisonIsFoundInTheTreeThatRuns(Model model) {
        Compilation measured = ACompiledModel.measured(model.source,
                Adequacy.Asked.reportOnly(Adequacy.Level.WITNESS));

        assertTrue(measured.db().ask(new Adequacy.Coverage("m")).present());
    }

    /**
     * A row that works out a value goes through the arm the value takes, whichever name of the
     * value has it worked out.
     */
    @Test
    void anArmOfAValueIsMetByARowThatWorksItOutInABlock() {
        ArmSummary arms = ACompiledModel.measured("""
                module m exposing (f)

                let limit = 3
                let one = if limit > 2 then 1 else 0

                behavior f : (b: Bool) -> Int
                let f (b) = if b then one
                    else List.sum(List.map(x -> if one > 1 then x else one, [1, 2]))

                example f
                    | "in the block" : (false) -> 2
                """, Adequacy.Asked.fullReport())
                .db().ask(new Adequacy.BranchCoverage("m")).value().get("f").arms();

        // Of three forks the row takes an arm each: its own `else`, the `then` of `one` and the
        // `else` of the block. The `then` of the block is not asked for, `one` being 1 at most.
        assertEquals(3, arms.met().size());
        assertEquals(2, arms.unmet().size());
    }
}
