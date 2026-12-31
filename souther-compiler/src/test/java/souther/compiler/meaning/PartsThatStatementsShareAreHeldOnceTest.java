package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import souther.compiler.partition.WhatAnswersHold;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The parts of a joined statement stand in the order of their spellings, each once, and are the one
 * object whichever way they came together: put in one after another in any order, or joined from
 * statements that have some of them each.
 */
class PartsThatStatementsShareAreHeldOnceTest {

    private static final List<Proposition> FOUR = IntStream.range(0, 4)
            .<Proposition>mapToObj(i -> CompoundSamples.truth("p" + i)).toList();

    @Test
    void howPartsCameTogetherIsNotInWhatIsHeld() {
        for (List<Proposition> order : ordersOf(FOUR)) {
            for (int first = 0; first < 1 << FOUR.size(); first++) {
                Proposition together = Proposition.all(List.of(
                        Proposition.all(among(order, first)),
                        Proposition.all(among(order, ~first)),
                        Proposition.all(order.subList(0, 2))));
                assertEquals(FOUR, ((Proposition.All) together).parts());
                assertEquals("all[" + String.join(", ", FOUR.stream()
                        .map(Proposition::spelledOut).toList()) + "]", together.spelledOut());
                assertSame(Proposition.all(FOUR), together);
            }
        }
    }

    /** Statements of one part more each hold together far fewer places than their parts laid out,
     *  and no more where every part's spelling has the one hash. */
    @Test
    void aStatementOfOnePartMoreHoldsTheRestOfTheOther() {
        // "Aa" and "BB" hash alike, and so do any two texts that differ in which of them they have.
        List<Proposition> parts = IntStream.range(0, 64)
                .mapToObj(each -> IntStream.range(0, 6)
                        .mapToObj(at -> (each >> at & 1) == 0 ? "Aa" : "BB")
                        .collect(Collectors.joining()))
                .<Proposition>map(CompoundSamples::truth).toList();
        assertEquals(1, parts.stream().map(Proposition::hashCode).distinct().count());
        List<Proposition> each = IntStream.rangeClosed(2, parts.size())
                .mapToObj(many -> Proposition.all(parts.subList(0, many))).toList();
        int laidOut = IntStream.rangeClosed(2, parts.size()).sum();
        long held = WhatAnswersHold.heldBy(each).places(PartsInOrder.Node.class);
        assertTrue(held < laidOut / 2, held + " held, and " + laidOut + " laid out");
    }

    private static List<Proposition> among(List<Proposition> parts, int which) {
        return IntStream.range(0, parts.size()).filter(at -> (which >> at & 1) != 0)
                .mapToObj(parts::get).toList();
    }

    private static List<List<Proposition>> ordersOf(List<Proposition> parts) {
        if (parts.isEmpty()) {
            return List.of(List.of());
        }
        List<List<Proposition>> out = new ArrayList<>();
        for (Proposition last : parts) {
            for (List<Proposition> rest : ordersOf(parts.stream().filter(each -> each != last)
                    .toList())) {
                List<Proposition> order = new ArrayList<>(rest);
                order.add(last);
                out.add(Collections.unmodifiableList(order));
            }
        }
        return Collections.unmodifiableList(out);
    }
}
