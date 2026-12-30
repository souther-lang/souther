package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.inputs.InputReading;
import souther.compiler.query.Compilation;

import java.util.function.IntFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What is found of a part is kept by the reading of that part, and what a step of a derivation
 * states is concluded once. So of names each written over the one before it, each more adds as
 * much as the one before did: neither twice as much where it uses that name twice, nor as much as
 * all the names before it where each finds something of its own.
 */
class WhatIsKeptOfReadingsGrowsWithTheNamesReadTest {

    /** What asking after the truth each of a chain of names stands for left, all of them where
     *  every name is bound.
     *
     * @param kept  how many places in the answers hold a part met, a reading taken, a part as a
     *              condition came to it, or what a rule said
     * @param tried how many steps were concluded trying candidates
     */
    private record Left(long kept, long tried) {}

    @Test
    void aNameUsedTwiceIsKeptOnce() {
        growsByTheSameForEachName("n > 3", i -> "a" + (i - 1));
    }

    @Test
    void aPartOfItsOwnIsKeptByTheNameItIsReadIn() {
        growsByTheSameForEachName("n > 3", i -> "n > " + (3 + i));
    }

    @Test
    void whatIsWorkedOutOnAnArmIsKeptByTheNameItIsReadIn() {
        growsByTheSameForEachName("n > 3", i -> "(if b then n else n + 1) > " + (3 + i));
    }

    /** That a chain grows by the same for each name, the first being {@code first} and each after
     *  it the one before and {@code beside}. */
    private static void growsByTheSameForEachName(String first, IntFunction<String> beside) {
        Left three = left(first, beside, 3);
        Left five = left(first, beside, 5);
        Left seven = left(first, beside, 7);
        assertTrue(five.kept() > three.kept() && five.tried() > three.tried(),
                "a longer chain leaves more: " + three + ", " + five);
        assertEquals(new Left(five.kept() - three.kept(), five.tried() - three.tried()),
                new Left(seven.kept() - five.kept(), seven.tried() - five.tried()),
                "as much more for the same number of names");
    }

    private static Left left(String first, IntFunction<String> beside, int names) {
        StringBuilder body = new StringBuilder("let a0 = " + first + "\n");
        for (int i = 1; i < names; i++) {
            body.append("    let a%d = a%d && %s%n".formatted(i, i - 1, beside.apply(i)));
        }
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module w1
                behavior m : (n: Int, b: Bool) -> Bool
                let m (n, b) = {
                    %s    a%d
                }
                """.formatted(body, names - 1), "Main"));
        InputReading read = EveryAnswerOfABody.ofTheTruthsItNames(compilation, "m").read();
        WhatAnswersHold held = WhatAnswersHold.of(read);
        return new Left(Stream.of(Pullback.Left.class, Pullback.Leaf.class, Pullback.Trial.class,
                Pullback.OnThisArm.class).mapToLong(held::places).sum(),
                Pullback.stepsTried(read));
    }
}
