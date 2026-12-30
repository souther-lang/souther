package souther.compiler;

import souther.test.Nightly;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Functions used one by another, each with a body that nests, compile on the 4 MB the compiler
 * states (spec §source-structural-complexity-is-bounded), though what they expand to is as deep as
 * all of them together.
 *
 * <p>Deferred for what it costs, which is in how deep the expanded body is and so in the claim. That
 * the typing is no deeper than a definition may be is
 * {@link souther.compiler.check.ExpressionsAreReadNoDeeperThanADefinitionMayBeTest}'s, on every
 * change.
 */
@Nightly
class FunctionsExpandedOneInAnotherCompileOnTheStackTheCompilerStatesTest {

    /** In a behavior, where what they expand to is walked and analysed after it is typed. */
    @Test
    void sixtyOfThemDo() {
        compiles(FunctionsInAChain.APPLIED.behavior(60, 24));
    }

    /** How much of the stack an expression takes differs with what it is, and one handed to an
     *  operation takes the most. These are of no behavior, so that they are typed and little else. */
    @Test
    void soDoThoseHandedToAnOperation() {
        compiles(FunctionsInAChain.HANDED_TO_A_FOLD.source(60, 24));
    }

    private static void compiles(String source) {
        assertNull(OnItsOwnStack.run("compiling functions expanded one in another",
                4 * 1024 * 1024, () -> Compiler.compile(source)));
    }
}
