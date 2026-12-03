package souther.compiler.query;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import souther.compiler.ACompiledModel;
import souther.compiler.meta.ModulePath;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What the check of a module reads, short of the check of another module, reads no check.
 *
 * <p>A check is what everything after it reads: the observable bodies, the rows, whether a run
 * gets past a call. So a check that reads any of those is waiting on something that is waiting on
 * a check. Within a module that is a check waiting on itself, which the store refuses; across
 * modules it is the check of a caller waiting on the analysis of the module it imports, which
 * answers, and is the same mistake. Asked as a property of what was read rather than as a list of
 * the stages after the check, so a stage added after it is one this already holds.
 *
 * <p>The call is of a behavior answering a value whose invariant goes through a helper with a
 * remainder, which the arithmetic composes no form of: reading the invariant of the answer reads
 * the helper's body over the call, which is where a check came to ask whether a run gets past it.
 * Once in a module and once across two, because only the first is a cycle.
 */
class ACheckReadsAnotherCheckOnlyByAskingItTest {

    private static final String STOCK = """
            module example.stock exposing ( Eaches, reserve )

            let leftover (eaches: Int) = Int.floorMod(eaches, 12)

            data Eaches = Int
                invariant leftover(value) == 0

            behavior reserve : (eaches: Eaches) -> Eaches
            let reserve (eaches) = eaches
            """;

    static Stream<Arguments> models() {
        return Stream.of(
                Arguments.of("a call within the module", List.of(STOCK + """

                        behavior pick : (eaches: Eaches) -> Eaches
                        let pick (eaches) = reserve(eaches)
                        """)),
                Arguments.of("a call across modules", List.of(STOCK, """
                        module example.picking

                        import example.stock as Stock ( Eaches, reserve )

                        behavior pick : (eaches: Eaches) -> Eaches
                        let pick (eaches) = reserve(eaches)
                        """)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    void nothingACheckReadsReadsACheck(String shape, List<String> sources) {
        Db db = ACompiledModel.checks(Compilation.ofSources(sources, ModulePath.EMPTY)).db();
        Map<Key<?>, Key<?>> readBy = new HashMap<>();
        Deque<Key<?>> left = new ArrayDeque<>();
        for (Key<?> key : db.everyAnswer().keySet()) {
            if (key instanceof Bodies.Checked) {
                readBy.put(key, key);
                left.push(key);
            }
        }
        List<String> wrong = new ArrayList<>();
        while (!left.isEmpty()) {
            Key<?> next = left.pop();
            for (Key<?> dependency : db.dependenciesOf(next)) {
                if (dependency instanceof Bodies.Checked && !(next instanceof Bodies.Checked)) {
                    wrong.add(dependency + " <- " + path(readBy, next));
                } else if (readBy.putIfAbsent(dependency, next) == null) {
                    left.push(dependency);
                }
            }
        }
        assertEquals(List.of(), wrong, shape);
    }

    /** What {@code key} was reached through, back to the check it was read for. */
    private static String path(Map<Key<?>, Key<?>> readBy, Key<?> key) {
        List<String> out = new ArrayList<>();
        for (Key<?> at = key; ; at = readBy.get(at)) {
            out.add(at.toString());
            if (readBy.get(at) == at) {
                return String.join(" <- ", out);
            }
        }
    }
}
