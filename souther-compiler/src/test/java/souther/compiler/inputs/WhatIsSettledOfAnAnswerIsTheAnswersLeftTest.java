package souther.compiler.inputs;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What is settled of an answer leaves some answers, and what is settled where both of two are, or
 * either, leaves the ones both leave, or either.
 */
class WhatIsSettledOfAnAnswerIsTheAnswersLeftTest {

    /** Every set of three answers and every set left out, each two of them, asked of each of the
     *  three and of one that none names. */
    @Test
    void twoTogetherLeaveWhatBothLeaveOrEither() {
        List<HowItCameOut<Integer>> every = new ArrayList<>();
        for (int set = 0; set < 8; set++) {
            int named = set;
            List<Integer> answers = IntStream.range(0, 3)
                    .filter(answer -> (named >> answer & 1) == 1).boxed().toList();
            every.add(HowItCameOut.oneOf(answers));
            every.add(HowItCameOut.noneOf(answers));
        }
        for (HowItCameOut<Integer> one : every) {
            for (HowItCameOut<Integer> other : every) {
                for (int answer = 0; answer < 4; answer++) {
                    String asked = one + " and " + other + " of " + answer;
                    assertEquals(leaves(one, answer) && leaves(other, answer),
                            leaves(one.and(other), answer), asked);
                    assertEquals(leaves(one, answer) || leaves(other, answer),
                            leaves(one.or(other), answer), asked);
                }
            }
        }
    }

    private static boolean leaves(HowItCameOut<Integer> how, int answer) {
        return how.outcomes().contains(answer) == how.among();
    }

    /** A run on an arm many answers take, going into the arm each of them takes of another choice:
     *  twice the answers are asked after twice as often. */
    @Test
    void goingIntoTheArmOfOneAnswerAsksAfterThatAnswer() {
        assertTrue(askedGoingIntoEachOf(16) < 3 * askedGoingIntoEachOf(8));
    }

    private static int askedGoingIntoEachOf(int many) {
        HowItCameOut<ACase> all = HowItCameOut.oneOf(
                IntStream.range(0, many).mapToObj(ACase::new).toList());
        ACase.asked = 0;
        for (int which = 0; which < many; which++) {
            HowItCameOut<ACase> one = HowItCameOut.as(new ACase(which));
            Stream.of(all.and(one), one.and(all)).forEach(left -> assertEquals(one, left));
        }
        return ACase.asked;
    }

    /** A case that counts how often one is looked up. */
    private record ACase(int which) {

        private static int asked;

        @Override
        public int hashCode() {
            asked++;
            return Integer.hashCode(which);
        }
    }
}
