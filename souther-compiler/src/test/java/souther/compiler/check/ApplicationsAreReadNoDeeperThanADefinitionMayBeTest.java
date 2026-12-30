package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.FunctionsInAChain;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The applications of a body are read one inside another no deeper than a definition may be (spec
 * §source-structural-complexity-is-bounded), however deep the body is and whatever it names, and so
 * on the 4 MB the compiler states.
 *
 * <p>How they are read turns on what is deeper than the bound and not on what the bound is, so all
 * but the stack is asked at a low one, of sources no larger than it takes to be past that.
 */
class ApplicationsAreReadNoDeeperThanADefinitionMayBeTest {

    private static final int BOUND = 20;

    /** Each of these names a function where it is expanded, and so little of it is expanded that the
     *  rest of a compile is of no size. Read whole, they do not go on that stack. */
    @Test
    void theyAreReadOnTheStackTheCompilerStates() {
        String source = FunctionsInAChain.EACH_CHOSEN.behavior(60, 24);

        assertNull(OnItsOwnStack.run("compiling functions used by one another", 4 * 1024 * 1024,
                () -> Compiler.compile(source)));
    }

    @ParameterizedTest
    @EnumSource
    void whereFunctionsUseOneAnother(FunctionsInAChain used) {
        areReadSo(used.source(5, 8));
    }

    /** Where many stand beside one another at the bound, they are put off together and not one by
     *  one. They stand there as it is met the first time under three functions, and as it is met
     *  again by what was put off under four. */
    @ParameterizedTest
    @CsvSource({"3, 2", "4, 3"})
    void whereManyStandBesideOneAnother(int functions, int nested) {
        areReadSo(definition("    let g0 = x -> " + nested(nested, listOf(30, "Bool.not(x)")) + "\n"
                + chained("g", functions) + "    g" + functions + "(b)"));
    }

    /** Where many stand little deep and each is too deep by itself, putting off what stands in one
     *  comes to none of the others again. */
    @Test
    void whereEachOfThoseIsDeep() {
        areReadSo(definition("    let g0 = x -> x\n" + chained("g", 3) + "    " + listOf(40, "g3(b)")));
    }

    /**
     * Past the bound the next one come to is put off, so what is read beyond it is no more than
     * what stands between that one and the last. Abandoning a reading for that loses no more than
     * stand one inside another in half of the bound, and as many are read for good by it, which
     * makes twice as many at most.
     */
    private static void areReadSo(String source) {
        ApplicationsRead.Counting putOff = counted(source, BOUND);
        ApplicationsRead.Counting whole = counted(source, Integer.MAX_VALUE);

        assertTrue(whole.deepest > 3 * BOUND / 2, "nothing there is too deep");
        assertTrue(putOff.deepest < 2 * BOUND, "read " + putOff.deepest + " deep");
        assertTrue(putOff.read <= 2 * whole.read,
                "read " + putOff.read + " where " + whole.read + " are read whole");
        assertTrue(putOff.comeTo <= 2 * whole.comeTo,
                "come to " + putOff.comeTo + " where " + whole.comeTo + " are read whole");
    }

    private static ApplicationsRead.Counting counted(String source, int noDeeperThan) {
        ApplicationsRead.Counting counting = new ApplicationsRead.Counting(noDeeperThan);
        ApplicationsRead.COUNTING = counting;
        try {
            Compiler.compile(source);
        } finally {
            ApplicationsRead.COUNTING = null;
        }
        return counting;
    }

    private static String definition(String body) {
        return "module m exposing (f)\nlet f = 1\nlet t (b: Bool) = {\n" + body + "\n}\n";
    }

    private static String listOf(int many, String each) {
        return "List.length([" + String.join(", ", Collections.nCopies(many, each)) + "]) == 0";
    }

    private static String chained(String name, int functions) {
        return IntStream.rangeClosed(1, functions).mapToObj(i -> "    let " + name + i + " = x -> "
                + nested(8, name + (i - 1) + "(x)") + "\n").collect(Collectors.joining());
    }

    private static String nested(int deep, String inner) {
        return "Bool.not(".repeat(deep) + inner + ")".repeat(deep);
    }
}
