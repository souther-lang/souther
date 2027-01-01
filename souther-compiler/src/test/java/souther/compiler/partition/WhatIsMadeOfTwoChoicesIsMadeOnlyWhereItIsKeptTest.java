package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What is made of one of each of two choices is made as many times as it is kept: a figure on how
 * many are kept is one on the work, and not on what is left of the work once it is done.
 */
class WhatIsMadeOfTwoChoicesIsMadeOnlyWhereItIsKeptTest {

    @Test
    void noMorePairsAreMadeThanTheFigure() {
        InParts<Integer> values = InParts.of(List.of(List.of(0, 1, 2), List.of(10, 11, 12)));
        List<Integer> made = new ArrayList<>();

        InParts<Integer> both = values.with(values, 5, (one, other) -> {
            made.add(one * 100 + other);
            return made.getLast();
        });

        assertEquals(5, made.size());
        assertEquals(made.stream().sorted().toList(), both.values().stream().sorted().toList());
        assertEquals(4, both.parts().size(), "one of each pair of parts before a second of any");
    }
}
