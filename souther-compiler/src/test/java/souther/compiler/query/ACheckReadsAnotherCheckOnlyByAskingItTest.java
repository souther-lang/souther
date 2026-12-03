package souther.compiler.query;

import org.junit.jupiter.api.Test;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the check of a module reads, short of the check of another module, reads no check, and
 * neither does what the inputs of its behaviors are worked out of.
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

    /**
     * The inputs a behavior's rows are read over are worked out of the checked body before any
     * row, so what they read is held to the same: a check reached through anything but a check is
     * the inputs waiting on what is worked out over them. Measured at the reading's level, which
     * works the inputs out and draws no line.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    void nothingACheckOrTheInputsReadReadsACheck(String shape, List<String> sources) {
        Compilation model = Compilation.ofSources(sources, ModulePath.EMPTY);
        model.measure(new Adequacy.Asked(Adequacy.Level.OFF, false));
        Db db = ACompiledModel.compiles(model).db();
        Map<Key<?>, Key<?>> readBy = new HashMap<>();
        Deque<Key<?>> left = new ArrayDeque<>();
        for (Key<?> key : db.everyAnswer().keySet()) {
            if (key instanceof Bodies.Checked || key instanceof Adequacy.InputsOf) {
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
        assertTrue(readBy.keySet().stream().anyMatch(Adequacy.InputsOf.class::isInstance),
                "the inputs were worked out, so they were asked");
    }

    /**
     * Behaviors that reach each other through calls are refused, and measured all the same ask
     * nothing of each other's bodies: a refused module has no body to observe, so whether a run
     * gets past a call of one is answered before the other is asked, and the cycle the calls
     * make is never one of questions. Which is why a question of that is never on a cycle.
     */
    @Test
    void behaviorsThatReachEachOtherAreRefusedAndTheirMeasureAsksNoCycle() {
        Compilation model = Compilation.ofSource("""
                module loop

                data A = { x: Int }

                data Held = { kept: A, other: A }

                data Small

                data Large

                behavior there : (a: A) -> A
                let there (a) = back(a)

                behavior back : (a: A) -> A
                let back (a) = there(a)

                behavior size : (a: A) -> Small | Large
                let size (a) = {
                    let held = Held { kept = a, other = there(a) }
                    if held.kept.x > 0 then Large else Small
                }
                """, "Main");
        model.measure(Adequacy.Asked.fullReport());
        ACompiledModel.refusedWith(List.of("E1608"), model);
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
