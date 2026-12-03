package souther.compiler.query;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import souther.compiler.ACompiledModel;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a behavior answers is checked, and what an input of it holds is read, without asking
 * whether the runs of rows get past a behavior it calls.
 *
 * <p>A value a call returned holds the invariant of its type whether or not every run gets past
 * the call, so checking the caller has no use for that answer. It is the called behavior's
 * analysis ({@link Adequacy.RowsRunsGetPast}), which reads the checked bodies and the inputs of
 * the whole module: a check that asked it of a behavior of its own module would ask for itself.
 *
 * <p>Each model calls {@code reserve}, of the same module, whose answer is an {@code Eaches}, and
 * the invariant of {@code Eaches} goes through a helper. Reading that invariant of the call reads
 * the helper's body over the call, and a remainder or an absolute value is no form the walk
 * composes: it reads the body without reading the value bound to the helper's parameter, which a
 * run works out all the same.
 */
class ACheckOfABehaviorAsksNothingOfTheRowsOfWhatItCallsTest {

    private static final String REMAINDER = """
            module example.inventory

            let leftover (eaches: Int) = Int.floorMod(eaches, 12)

            data Eaches = Int
                invariant leftover(value) == 0
            """;

    private static final String RESERVE = """

            behavior reserve : (eaches: Eaches) -> Eaches
            let reserve (eaches) = eaches
            """;

    private static final String PICK = """

            behavior pick : (eaches: Eaches) -> Eaches
            let pick (eaches) = reserve(eaches)
            """;

    static Stream<Arguments> models() {
        return Stream.of(
                Arguments.of("a helper with a remainder", REMAINDER + RESERVE + PICK),
                Arguments.of("a helper with an absolute value", """
                        module example.inventory

                        let leftover (eaches: Int) = Int.abs(eaches)

                        data Eaches = Int
                            invariant leftover(value) == 0
                        """ + RESERVE + PICK),
                Arguments.of("a caller answering the number", REMAINDER + RESERVE + """

                        behavior pick : (eaches: Eaches) -> Int
                        let pick (eaches) = reserve(eaches).value
                        """),
                Arguments.of("an injected behavior", REMAINDER + """

                        behavior reserve : (eaches: Eaches) -> Eaches

                        behavior pick : (eaches: Eaches) -> Eaches
                            depends on reserve
                        let pick (eaches, reserve) = reserve(eaches)
                        """));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    void theModelCompilesAndItsChecksAskNoRowsOfACall(String shape, String model) {
        checksAskNoRows(shape, ACompiledModel.answered(model));
    }

    /** The same where the rows are asked for, which is where whether a run gets past the call
     *  is worked out and where a check waiting on it would be waiting on itself. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    void theModelMeasuredInFullAndItsChecksAskNoRowsOfACall(String shape, String model) {
        checksAskNoRows(shape, ACompiledModel.measured(model, Adequacy.Asked.fullReport()));
    }

    private static void checksAskNoRows(String shape, Compilation compiled) {
        Db db = compiled.db();
        assertEquals(List.of(), rowsAskedBy(db, new Bodies.CheckedBehavior("example.inventory",
                "pick")), "the check of pick, " + shape);
        assertEquals(List.of(), rowsAskedBy(db, new Adequacy.InputsOf("example.inventory",
                "pick")), "the inputs of pick, " + shape);
    }

    /** Each {@link Adequacy.RowsRunsGetPast} {@code key} read, directly or through what it read. */
    private static List<Key<?>> rowsAskedBy(Db db, Key<?> key) {
        assertTrue(db.isComputed(key), key + " was answered");
        Set<Key<?>> seen = new HashSet<>();
        Deque<Key<?>> left = new ArrayDeque<>(List.of(key));
        while (!left.isEmpty()) {
            Key<?> next = left.pop();
            if (seen.add(next)) {
                left.addAll(db.dependenciesOf(next));
            }
        }
        return seen.stream().filter(Adequacy.RowsRunsGetPast.class::isInstance).toList();
    }
}
