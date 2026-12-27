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
     * bindings and not decided again. An attempt takes the construction, so the bindings stand
     * around the attempt.
     *
     * <p>Each definition on one line, because a class file holds the lines its source was written on.
     */
    @Test
    void whatIsEmittedIsWhatTheBindingsWrittenOutAre() {
        Map<String, ClassFileImage> spread = emitted(
                "Pair { ...if n > 0 then pair(n) else pair(0), ...pair(7), a = 1, b = 2 }",
                "if (Rising { ...pair(n), ...pair(7), b = 9 }) as r then r.a else 0",
                "{ guard Rising { ...pair(n) } as r else | ordered -> 1 r.a }");
        Map<String, ClassFileImage> bound = emitted(
                "{ let s = if n > 0 then pair(n) else pair(0) let t = pair(7) "
                        + "Pair { ...s, ...t, a = 1, b = 2 } }",
                "{ let s = pair(n) let t = pair(7) "
                        + "if (Rising { ...s, ...t, b = 9 }) as r then r.a else 0 }",
                "{ let s = pair(n) guard Rising { ...s } as r else | ordered -> 1 r.a }");
        assertEquals(bound.keySet(), spread.keySet());
        bound.forEach((name, image) ->
                assertArrayEquals(image.bytes(), spread.get(name).bytes(), name));
    }

    private static Map<String, ClassFileImage> emitted(String built, String tried, String guarded) {
        return Compiler.compile("""
                module demo

                data Pair = { a: Int, b: Int }
                data Rising = { a: Int, b: Int }
                    invariant ordered = a < b

                let pair (n: Int): Pair = Pair { a = n, b = n + 1 }

                behavior build : (n: Int) -> Pair
                    constructs Pair
                let build (n) = BUILT

                behavior try : (n: Int) -> Int
                    constructs Pair, Rising
                let try (n) = TRIED

                behavior settle : (n: Int) -> Int
                    constructs Pair, Rising
                let settle (n) = GUARDED
                """.replace("BUILT", built).replace("TRIED", tried).replace("GUARDED", guarded));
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
