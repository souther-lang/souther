package souther.compiler;

import souther.test.Nightly;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Functions used one by another, each with a body that nests, compile in a behavior on the 4 MB the
 * compiler states (spec §source-structural-complexity-is-bounded): what they expand to is walked
 * and analysed after it is typed, and is as deep as all of them together.
 *
 * <p>Deferred for what it costs, which is in how deep the expanded body is and so in the claim. That
 * the typing is no deeper than a definition may be is
 * {@link souther.compiler.check.ApplicationsAreReadNoDeeperThanADefinitionMayBeTest}'s, on every
 * change.
 */
@Nightly
class FunctionsExpandedOneInAnotherInABehaviorCompileOnTheStackTheCompilerStatesTest {

    @Test
    void sixtyOfThemDo() {
        String source = FunctionsInAChain.APPLIED.behavior(60, 24);

        assertNull(OnItsOwnStack.run("compiling functions expanded one in another",
                4 * 1024 * 1024, () -> Compiler.compile(source)));
    }
}
