package souther.compiler;

import souther.compiler.jvm.ClassFileImage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a construction spreads is any expression, read as though it had been bound to a name just
 * outside the construction and the name spread.
 *
 * <p>So it is worked out once however many fields come of it, in the order the spreads are written,
 * and worked out where every field it brings is written over.
 */
class AConstructionSpreadsAnyExpressionTest {

    /**
     * What is emitted is what is emitted of the bindings written out, byte for byte: which spread
     * supplies a field two of them hold, and one whose every field is written over, are read off the
     * bindings and not decided again.
     *
     * <p>On one line, because a class file holds the lines its source was written on.
     */
    @Test
    void whatIsEmittedIsWhatTheBindingsWrittenOutAre() {
        Map<String, ClassFileImage> spread = emitted(
                "Pair { ...if n > 0 then pair(n) else pair(0), ...pair(7), a = 1, b = 2 }");
        Map<String, ClassFileImage> bound = emitted(
                "{ let s = if n > 0 then pair(n) else pair(0) let t = pair(7) "
                        + "Pair { ...s, ...t, a = 1, b = 2 } }");
        assertEquals(bound.keySet(), spread.keySet());
        bound.forEach((name, image) ->
                assertArrayEquals(image.bytes(), spread.get(name).bytes(), name));
    }

    private static Map<String, ClassFileImage> emitted(String body) {
        return Compiler.compile("""
                module demo

                data Pair = { a: Int, b: Int }

                let pair (n: Int): Pair = Pair { a = n, b = n + 1 }

                behavior run : (n: Int) -> Pair
                    constructs Pair
                let run (n) =
                """.stripTrailing() + " " + body + "\n");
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
