package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.runtime.ConstraintViolation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What a construction spreads is any expression, read as though it had been bound to a name just
 * outside the construction and the name spread.
 *
 * <p>So it is worked out once however many fields come of it, in the order the spreads are written,
 * and worked out where every field it brings is written over.
 */
class AConstructionSpreadsAnyExpressionTest {

    private static final String DECLARATIONS = """
            module demo

            data In = { n: Int, big: Int }
            data Pair = { a: Int, b: Int }

            let pair (n: Int): Pair = Pair { a = n, b = n + 1 }
            let squared (n: Int): Pair = Pair { a = n * n, b = 0 }

            behavior run : (i: In) -> Pair constructs Pair
            """;

    private static Map<?, ?> run(String body, long n, long big) throws Exception {
        BytesClassLoader loader = new BytesClassLoader(
                Compiler.compile(DECLARATIONS + "let run (i) = " + body + "\n"),
                AConstructionSpreadsAnyExpressionTest.class.getClassLoader());
        Object in = Codecs.decoded(loader, "demo.In", Map.of("n", n, "big", big));
        Object out = Codecs.apply(
                Emitted.behavior(loader, "demo", "run").getConstructor().newInstance(), in);
        return (Map<?, ?>) Codecs.encode(loader, "demo.Pair", out);
    }

    @Test
    void theAnswerOfACall() throws Exception {
        assertEquals(Map.of("a", 1L, "b", 9L), run("Pair { ...pair(i.n), b = 9 }", 1, 0));
    }

    @Test
    void aChoiceOfTwo() throws Exception {
        String body = "Pair { ...if i.n > 0 then pair(i.n) else pair(0), b = 9 }";
        assertEquals(Map.of("a", 5L, "b", 9L), run(body, 5, 0));
        assertEquals(Map.of("a", 0L, "b", 9L), run(body, -5, 0));
    }

    @Test
    void aConstruction() throws Exception {
        assertEquals(Map.of("a", 3L, "b", 9L),
                run("Pair { ...Pair { a = 3, b = 4 }, b = 9 }", 1, 0));
    }

    /** The first to supply a field supplies it, whichever way each is written. */
    @Test
    void theFirstOfTwoSuppliesWhatBothHold() throws Exception {
        assertEquals(Map.of("a", 1L, "b", 2L), run("Pair { ...pair(i.n), ...pair(7) }", 1, 0));
    }

    /** Every field it brings is written over, and it is still worked out: this one leaves the range
     *  of {@code Int}. */
    @Test
    void oneWhoseEveryFieldIsWrittenOverIsStillWorkedOut() throws Exception {
        String body = "Pair { ...squared(i.big), a = 1, b = 2 }";
        assertEquals(Map.of("a", 1L, "b", 2L), run(body, 1, 2));
        assertThrows(ConstraintViolation.class, () -> run(body, 1, 5_000_000_000L));
    }

    /**
     * What is emitted is what is emitted of the bindings written out, byte for byte.
     *
     * <p>Which is every claim above at once, and the claim that a spread costs nothing its binding
     * would not. On one line, because a class file holds the lines its source was written on.
     */
    @Test
    void whatIsEmittedIsWhatTheBindingsWrittenOutAre() {
        emittedAlike("Pair { ...pair(i.n), b = 9 }",
                "{ let s = pair(i.n) Pair { ...s, b = 9 } }");
        emittedAlike("Pair { ...pair(i.n), ...squared(i.big) }",
                "{ let s = pair(i.n) let t = squared(i.big) Pair { ...s, ...t } }");
        emittedAlike("Pair { ...squared(i.big), a = 1, b = 2 }",
                "{ let s = squared(i.big) Pair { ...s, a = 1, b = 2 } }");
    }

    private static void emittedAlike(String spread, String bound) {
        Map<String, ClassFileImage> written =
                Compiler.compile(DECLARATIONS + "let run (i) = " + spread + "\n");
        Map<String, ClassFileImage> writtenOut =
                Compiler.compile(DECLARATIONS + "let run (i) = " + bound + "\n");
        assertEquals(writtenOut.keySet(), written.keySet());
        writtenOut.forEach((name, image) ->
                assertArrayEquals(image.bytes(), written.get(name).bytes(), name));
    }

    /** A row is written with one as a body is. */
    @Test
    void aRowSpreadsWhatABuilderAnswers() {
        assertDoesNotThrow(() -> Compiler.compileModules(List.of("""
                module demo

                data Pair = { a: Int, b: Int }

                behavior same : (p: Pair) -> Pair
                let same (p) = p
                """, """
                examples for demo

                let pair (n: Int): Pair = Pair { a = n, b = n + 1 }

                example same
                    | "varied" : (Pair { ...pair(1), b = 5 }) -> Pair { a = 1, b = 5 }
                """)));
    }
}
