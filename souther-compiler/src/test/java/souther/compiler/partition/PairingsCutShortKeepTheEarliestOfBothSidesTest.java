package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pairings are all of them where they are no more than are taken, and otherwise those of what
 * either side lists earliest ({@link EarliestOfEach}).
 */
class PairingsCutShortKeepTheEarliestOfBothSidesTest {

    private static List<String> paired(int most, String... seconds) {
        return EarliestOfEach.paired(List.of(0, 1, 2), first -> List.of(seconds[first].split("")),
                most, (first, second) -> first + second);
    }

    @Test
    void asManyAsThereAreAreAllOfThemInOrder() {
        assertEquals(List.of("0a", "0b", "1a", "2a", "2b"), paired(5, "ab", "a", "ab"));
    }

    @Test
    void fewerAreTheEarliestOfBothSides() {
        assertEquals(Set.of("0a", "0b", "1a", "1b"), Set.copyOf(paired(4, "abc", "abc", "abc")));
    }

    @Test
    void oneSideRunningOutLeavesTheRestToTheOther() {
        assertEquals(Set.of("0a", "1a", "2a", "0b", "0c", "0d"),
                Set.copyOf(paired(6, "abcde", "a", "a")));
    }
}
