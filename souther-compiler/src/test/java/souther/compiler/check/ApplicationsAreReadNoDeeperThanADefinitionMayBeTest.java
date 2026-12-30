package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.FunctionsInAChain;
import souther.compiler.ast.StructuralCost;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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

    /** Past the bound the next one come to is put off, so what is read beyond it is no more than
     *  what stands between that one and the last. */
    @ParameterizedTest
    @EnumSource
    void theyAreReadNoDeeper(FunctionsInAChain used) {
        int deepest = counted(used.source(60), StructuralCost.MAX, STACK).deepest;

        assertTrue(deepest <= StructuralCost.MAX * 3 / 2, "read " + deepest + " deep");
    }

    /** One put off is read once and answers for itself after that, so that what is read again is
     *  what it stands in and nothing more. */
    @ParameterizedTest
    @EnumSource
    void puttingThemOffReadsNoneMoreThanTwice(FunctionsInAChain used) {
        String source = used.source(60);

        long putOff = counted(source, StructuralCost.MAX, STACK).read;
        long whole = counted(source, Integer.MAX_VALUE, 64 * STACK).read;

        assertTrue(putOff <= 2 * whole, "read " + putOff + " where " + whole + " are read whole");
    }
}
