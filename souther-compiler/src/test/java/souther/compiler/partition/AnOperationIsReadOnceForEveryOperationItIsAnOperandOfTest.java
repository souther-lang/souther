package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.test.Growth;

import java.util.LinkedHashMap;
import java.util.SequencedMap;

/**
 * Each operation of a chain is an operand of every one after it, and what it is an operation of and
 * the numbers it comes to are of it and the names it stands in. So each is worked out once, however
 * many operations come after: doubling the chain doubles what is read, where reading it again for
 * each of those grows with the square.
 *
 * <p>The chain starts at a choice, which the arithmetic composes as no form, so what an operation
 * over it comes to is made of what its operands do.
 */
class AnOperationIsReadOnceForEveryOperationItIsAnOperandOfTest {

    private static final int[] LENGTHS = {4, 8};

    @Test
    void doublingAChainOfAdditionsNoMoreThanDoublesTheOperandsAndTheRangesRead() {
        SequencedMap<Integer, Long> operands = new LinkedHashMap<>();
        SequencedMap<Integer, Long> ranges = new LinkedHashMap<>();
        for (int length : LENGTHS) {
            Compilation model = ACompiledModel.checks(Compilation.ofSource("""
                    module demo

                    behavior m : (n: Int, p: Bool) -> Int
                    let m (n, p) = if (if p then n else 1)%s > 5 then 1 else 2
                    """.formatted(" + n".repeat(length)), "Main"));
            long[] operandsRead = {0};
            long[] rangesRead = {0};
            StopsOfABody.OPERANDS_READ = operandsRead;
            Pullback.READINGS_MADE = rangesRead;
            try {
                model.db().ask(new Adequacy.Divided("demo", "m"));
            } finally {
                StopsOfABody.OPERANDS_READ = null;
                Pullback.READINGS_MADE = null;
            }
            operands.put(length, operandsRead[0]);
            ranges.put(length, rangesRead[0]);
        }
        Growth.eachAtMost(operands, 2, 1);
        Growth.eachAtMost(ranges, 2, 1);
    }
}
