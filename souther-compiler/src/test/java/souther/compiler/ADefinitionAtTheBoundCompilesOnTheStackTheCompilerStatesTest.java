package souther.compiler;

import souther.compiler.diag.CompileException;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A definition as complex as one may be compiles on the stack the compiler states it is run on
 * (spec §source-structural-complexity-is-bounded).
 *
 * <p>Asked of functions handed over one in another. Each takes much of the stack for the little it
 * adds to that complexity: what is applied, what is handed to it and the body of that are each read
 * inside the one before. The stack they take grows with how many they are, so half as many as one
 * definition may hold are asked for on half the stack, which costs a quarter of the time.
 */
class ADefinitionAtTheBoundCompilesOnTheStackTheCompilerStatesTest {

    /** Half of the 4 MB the compiler states, but for what a host may have used of it already. */
    private static final long HALF_THE_STACK = 1792 * 1024;

    /** Half of the most one definition may hold. */
    private static final int HALF_THE_FUNCTIONS = 125;

    private static void compile(int functions) {
        var _ = Compiler.compile("""
                module demo
                let t (s: Bool) = {
                    let g0 = (x, i) -> x
                """ + IntStream.range(1, functions)
                .mapToObj(i -> "    let g%d = (x, i) -> Bool.not(List.fold(g%d, x, [i]))\n"
                        .formatted(i, i - 1))
                .collect(Collectors.joining())
                + "    List.fold(g%d, s, [1])\n}\n".formatted(functions - 1));
    }

    @Test
    void functionsHandedOverOneInAnotherDo() {
        assertNull(OnItsOwnStack.run("compiling functions handed over one in another",
                HALF_THE_STACK, () -> compile(HALF_THE_FUNCTIONS)));
    }

    @Test
    void thatIsHalfOfWhatOneDefinitionMayHold() {
        assertEquals("E2103", assertThrows(CompileException.class,
                () -> compile(2 * HALF_THE_FUNCTIONS + 2)).code());
    }
}
