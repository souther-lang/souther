package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.FunctionsInAChain;
import souther.compiler.ast.StructuralCost;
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
 * <p>How deep they are read is counted besides, since how much of a stack that takes turns on how
 * far a run has compiled the compiler.
 */
class ApplicationsAreReadNoDeeperThanADefinitionMayBeTest {

    private static final long STACK = 4 * 1024 * 1024;

    private static ApplicationsRead.Counting counted(String source, int noDeeperThan, long stack) {
        ApplicationsRead.Counting counting = new ApplicationsRead.Counting(noDeeperThan);
        ApplicationsRead.COUNTING = counting;
        try {
            assertNull(OnItsOwnStack.run("compiling functions used by one another", stack,
                    () -> Compiler.compile(source)));
        } finally {
            ApplicationsRead.COUNTING = null;
        }
        return counting;
    }

    @ParameterizedTest
    @EnumSource
    void whereFunctionsUseOneAnother(FunctionsInAChain used) {
        areReadSo(used.source(30));
    }

    /** Where so many stand beside one another at the bound, they are put off together and not one by
     *  one. They stand there as it is met the first time under twenty functions, and as it is met
     *  again by what was put off under twenty-five. */
    @ParameterizedTest
    @CsvSource({"20, 14", "20, 16", "20, 18", "20, 20", "20, 22", "25, 12", "25, 14", "25, 16"})
    void whereManyStandBesideOneAnother(int functions, int nested) {
        areReadSo(usedOver("", functions, nested,
                String.join(", ", Collections.nCopies(200, "Bool.not(x)"))));
    }

    /** Where so many stand little deep and each is too deep by itself, putting off what stands in
     *  one comes to none of the others again. That is so whatever the bound is, and is asked at a
     *  low one for what it costs. */
    @Test
    void whereEachOfThoseIsDeep() {
        areReadSo(usedOver("    let d0 = x -> x\n" + chained("d", 3), 0, 0,
                String.join(", ", Collections.nCopies(200, "d3(x)"))), 40);
    }

    private static void areReadSo(String source) {
        areReadSo(source, StructuralCost.MAX);
    }

    /**
     * Past the {@code bound} the next one come to is put off, so what is read beyond it is no more
     * than what stands between that one and the last. Abandoning a reading for that loses no more
     * than stand one inside another in half of the bound, and as many are read for good by it,
     * which makes twice as many at most.
     */
    private static void areReadSo(String source, int bound) {
        ApplicationsRead.Counting putOff = counted(source, bound, STACK);
        ApplicationsRead.Counting whole = counted(source, Integer.MAX_VALUE, 64 * STACK);

        assertTrue(whole.deepest > bound * 3 / 2, "nothing there is too deep");
        assertTrue(putOff.deepest <= bound * 3 / 2, "read " + putOff.deepest + " deep");
        assertTrue(putOff.read <= 2 * whole.read,
                "read " + putOff.read + " where " + whole.read + " are read whole");
        assertTrue(putOff.comeTo <= 2 * whole.comeTo,
                "come to " + putOff.comeTo + " where " + whole.comeTo + " are read whole");
    }

    /** So many {@code functions} used one by another over a list of {@code elements}, which stands {@code nested}
     *  deep in the first of them and may use those bound {@code before}. */
    private static String usedOver(String before, int functions, int nested,
                                   String elements) {
        return "module m exposing (f)\nlet f = 1\nlet t (b: Bool) = {\n" + before
                + "    let g0 = x -> " + nested(nested, "List.length([" + elements + "]) == 0")
                + "\n" + chained("g", functions) + "    g" + functions + "(b)\n}\n";
    }

    private static String chained(String name, int functions) {
        return IntStream.rangeClosed(1, functions).mapToObj(i -> "    let " + name + i + " = x -> "
                + nested(24, name + (i - 1) + "(x)") + "\n").collect(Collectors.joining());
    }

    private static String nested(int deep, String inner) {
        return "Bool.not(".repeat(deep) + inner + ")".repeat(deep);
    }
}
