package souther.compiler.check;

import souther.compiler.Compiler;
import souther.compiler.FunctionsInAChain;
import souther.compiler.ast.StructuralCost;
import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Putting an application off changes when it is read and nothing of what it is read as, so a body
 * comes to the same classes however shallow the applications in it are to be read. A reading that is
 * abandoned leaves what it was in the middle of trying, and one that did not go on from there would
 * be come to otherwise than it was read, over and over.
 */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ABodyIsReadAsTheSameWhereverAnApplicationInItIsPutOffTest {

    /** Folds inside folds whose accumulators begin as one case and are answered another, so that
     *  what each accumulates is tried at a sum with applications still to be read in it. */
    private static final String TRIED_AT_A_SUM = """
            module m
            data A
            data B
            data C
            data S = A | B
            data U = A | B | C
            behavior t : (b: Bool, s: S) -> U
            let t (b, s) = {
                let g0 = (x, w) -> x
                let g1 = (x, w) -> if b then B else g0(w, {
                    let h = y -> s
                    h(s)
                })
                let g2 = (x, w) -> List.fold(g1, A, [B])
                let g3 = x -> x
                let g4 = (x, w) -> List.fold(g2, s, [List.fold(g0, g3(B), [g3(s)])])
                g4(s, B)
            }
            """;

    private static Map<String, ClassFileImage> read(String source, int noDeeperThan) {
        ApplicationsRead.COUNTING = new ApplicationsRead.Counting(noDeeperThan);
        try {
            return Compiler.compile(source);
        } finally {
            ApplicationsRead.COUNTING = null;
        }
    }

    private static void readsTheSame(String source, int noDeeperThan) {
        Map<String, ClassFileImage> whole = read(source, StructuralCost.MAX);
        Map<String, ClassFileImage> putOff = read(source, noDeeperThan);

        assertFalse(whole.isEmpty());
        assertEquals(whole, putOff);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 5, 8})
    void whereASumIsBeingTried(int noDeeperThan) {
        readsTheSame(TRIED_AT_A_SUM, noDeeperThan);
    }

    @ParameterizedTest
    @EnumSource
    void whereFunctionsUseOneAnother(FunctionsInAChain used) {
        readsTheSame(used.source(4), 3);
    }
}
