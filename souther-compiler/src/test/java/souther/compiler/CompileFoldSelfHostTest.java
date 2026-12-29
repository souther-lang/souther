package souther.compiler;

import org.junit.jupiter.api.Test;

import java.util.List;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code souther.list}'s {@code foldFrom} is the self-hosted fold: an ordinary recursive helper that
 * takes its step as a first-class function value (a closure) applied per element, walks the list, and
 * has its tail self-call turned into a loop by the backend. It is {@code private}, so these tests
 * reach it the only way anything does — through {@code List.fold}, the sugar that supplies the
 * starting index — and drive it with closure steps, including the empty-list base case.
 */
class CompileFoldSelfHostTest {

    private long sum(List<Long> xs) throws Exception {
        String src = """
                module demo
                data Bag = { xs: List<Int> }
                data Out = Int
                behavior run : (b: Bag) -> Out constructs Out
                let run (b) = Out(List.fold((acc, x) -> acc + x, 0, b.xs))
                """;
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(src), getClass().getClassLoader());
        Object bag = Codecs.decoded(loader, "demo.Bag", Map.of("xs", xs));
        Object behavior = Emitted.behavior(loader, "demo", "run").getConstructor().newInstance();
        Object out = Codecs.apply(behavior, bag);
        return (long) Codecs.encode(loader, "demo.Out", out);
    }

    @Test
    void aRecursiveHelperSumsAListThroughAClosureStep() throws Exception {
        assertEquals(15L, sum(List.of(1L, 2L, 3L, 4L, 5L)));
    }

    @Test
    void aRecursiveHelperOverAnEmptyListYieldsTheSeed() throws Exception {
        assertEquals(0L, sum(List.of()));
    }
}
