package souther.compiler;

import souther.test.Nightly;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Functions handed one to another, each with a body that nests, compile in a behavior on the 4 MB
 * the compiler states (spec §source-structural-complexity-is-bounded).
 *
 * <p>Deferred for what it costs: a behavior is typed and analysed besides, as deep as it is. That
 * the typing is no deeper than a definition may be is
 * {@link souther.compiler.check.ApplicationsAreReadNoDeeperThanADefinitionMayBeTest}'s, on every
 * change.
 */
@Nightly
class FunctionsHandedOneToAnotherInABehaviorCompileOnTheStackTheCompilerStatesTest {

    @ParameterizedTest
    @EnumSource(names = {"HANDED_TO_A_FOLD", "THE_FIRST_CHOSEN"})
    void sixtyOfThemDo(FunctionsInAChain used) {
        String source = used.behavior(60);

        assertNull(OnItsOwnStack.run("compiling functions handed one to another",
                4 * 1024 * 1024, Duration.ofMinutes(10), () -> Compiler.compile(source)));
    }
}
