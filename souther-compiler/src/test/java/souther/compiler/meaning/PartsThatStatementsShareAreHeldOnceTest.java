package souther.compiler.meaning;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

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
