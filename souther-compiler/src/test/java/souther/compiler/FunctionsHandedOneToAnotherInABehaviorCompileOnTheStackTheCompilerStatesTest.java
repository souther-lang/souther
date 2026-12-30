package souther.compiler;

import souther.test.Nightly;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Functions handed one to another, each with a body that nests, compile in a behavior on the 4 MB
 * the compiler states (spec §source-structural-complexity-is-bounded).
 *
 * <p>Deferred for what it costs: a behavior is typed and analysed besides, as deep as it is. That
 * such functions, and what they expand to, are typed no deeper than a definition may be is
 * {@link AFunctionIsReadInWhatUsesItNoDeeperThanADefinitionMayBeTest}'s, on every change.
 */
@Nightly
class FunctionsHandedOneToAnotherInABehaviorCompileOnTheStackTheCompilerStatesTest {

    @Test
    void sixtyOfThemDo() {
        String source = """
                module m
                behavior f : (b: Bool) -> Bool
                let f (b) = {
                    let g0 = (x, i) -> x
                """ + IntStream.rangeClosed(1, 60)
                .mapToObj(i -> "    let g%d = (x, i) -> %sList.fold(g%d, x, [i])%s\n"
                        .formatted(i, "Bool.not(".repeat(24), i - 1, ")".repeat(24)))
                .collect(Collectors.joining())
                + "    g60(b, 1)\n}\n";

        assertNull(OnItsOwnStack.run("compiling functions handed one to another",
                4 * 1024 * 1024, () -> Compiler.compile(source)));
    }
}
