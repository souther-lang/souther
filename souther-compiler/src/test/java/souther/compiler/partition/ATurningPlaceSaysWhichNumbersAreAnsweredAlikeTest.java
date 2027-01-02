package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.numeric.Rel;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which numbers an answer is the same over is told by where it turns and how it holds there. */
class ATurningPlaceSaysWhichNumbersAreAnsweredAlikeTest {

    @Test
    void thoseWithNoneBetweenThemAnsweredTheOtherWay() {
        for (Rel holding : Rel.values()) {
            TurningPlace<Integer> turn = new TurningPlace<>(0, holding);
            for (int from = -2; from <= 2; from++) {
                Rel alike = turn.alikeFrom(Integer.signum(from));
                for (int to = -2; to <= 2; to++) {
                    boolean here = holding.holds(from);
                    assertEquals(IntStream.rangeClosed(Math.min(from, to), Math.max(from, to))
                                    .allMatch(between -> holding.holds(between) == here),
                            alike.holds(to), holding + " from " + from + " to " + to);
                }
            }
        }
    }
}
