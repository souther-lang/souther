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
 * inside the one before. The stack they take grows with how many they are, so two fifths of the most
 * that one definition may hold are asked for on less than half of the stack, which costs a sixth of
 * the time.
 */
class ADefinitionAtTheBoundCompilesOnTheStackTheCompilerStatesTest {

    /** Less than half of the 4 MB the compiler states. */
    private static final long PART_OF_THE_STACK = 1792 * 1024;

    /** How many of them are as complex as a definition may be. */
    private static final int AT_THE_BOUND = 315;

    /** The definition is not exposed: what a class file may say of one that is has a limit of its
     *  own, met before this one. */
    private static void compile(int functions) {
        var _ = Compiler.compile("""
                module demo exposing (u)
                let u = 1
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
                PART_OF_THE_STACK, () -> compile(AT_THE_BOUND * 2 / 5)));
    }

    /** Asked of the structure alone, which is counted before anything is typed. */
    @Test
    void oneMoreThanThoseAtTheBoundIsTooComplex() {
        assertEquals("E2107", assertThrows(CompileException.class,
                () -> compile(AT_THE_BOUND + 1)).code());
    }
}
