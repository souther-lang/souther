package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.FunctionsInAChain;
import souther.compiler.ast.StructuralCost;
import souther.test.Growth;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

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

    private static ApplicationsRead.Counting counted(String source) {
        ApplicationsRead.Counting counting = new ApplicationsRead.Counting(StructuralCost.MAX);
        ApplicationsRead.COUNTING = counting;
        try {
            assertNull(OnItsOwnStack.run("compiling functions used by one another", STACK,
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
        int deepest = counted(used.source(60)).deepest;

        assertTrue(deepest <= StructuralCost.MAX * 3 / 2, "read " + deepest + " deep");
    }

    /** One put off is read once and answers for itself after that. */
    @ParameterizedTest
    @EnumSource
    void twiceAsManyFunctionsReadAboutTwiceAsMany(FunctionsInAChain used) {
        SequencedMap<Integer, Long> read = new LinkedHashMap<>();
        for (int functions : List.of(30, 60)) {
            read.put(functions, counted(used.source(functions)).read);
        }

        Growth.eachAtMost(read, 5, 2);
    }
}
