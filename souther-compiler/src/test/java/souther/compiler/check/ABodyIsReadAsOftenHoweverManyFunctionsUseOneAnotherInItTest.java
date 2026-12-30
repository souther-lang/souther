package souther.compiler.check;

import souther.compiler.Compiler;

import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Functions using one another further down than a definition may be are read where they are bound,
 * and the body is read anew to come to them there. That is once for all of them: read anew for each,
 * the body would be read as often as there are functions in it.
 */
class ABodyIsReadAsOftenHoweverManyFunctionsUseOneAnotherInItTest {

    private static final int NESTED = 24;

    /** How often a body is read where so many functions each apply the one before. */
    private static long readings(int functions) {
        String source = "module m exposing (f)\nlet f = 1\nlet t (b: Bool) = {\n    let g0 = x -> x\n"
                + IntStream.rangeClosed(1, functions)
                        .mapToObj(i -> "    let g" + i + " = x -> " + "Bool.not(".repeat(NESTED)
                                + "g" + (i - 1) + "(x)" + ")".repeat(NESTED) + "\n")
                        .collect(Collectors.joining())
                + "    g" + functions + "(b)\n}\n";
        long[] counted = {0};
        OneTypeForABinding.COUNTING_READINGS = counted;
        try {
            Compiler.compile(source);
        } finally {
            OneTypeForABinding.COUNTING_READINGS = null;
        }
        return counted[0];
    }

    @Test
    void twiceAsManyHaveItReadNoMoreOften() {
        assertEquals(readings(30), readings(60));
    }
}
