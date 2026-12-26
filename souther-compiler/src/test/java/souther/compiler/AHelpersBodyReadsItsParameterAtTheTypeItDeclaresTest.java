package souther.compiler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * A helper's body reads its parameter at the type the parameter declares, whatever narrower thing a
 * call hands over: a case for its sum and an empty collection for one of the element declared, each
 * at whatever depth it stands.
 *
 * <p>Held by a {@code match} over what the parameter holds. It has every case of the declared type to
 * answer for, and is refused where the type handed over is read instead.
 */
class AHelpersBodyReadsItsParameterAtTheTypeItDeclaresTest {

    @Test
    void whateverTheCallHandsOver() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo

                data Full
                data Empty
                data Level = Full | Empty

                let first (levels: List<Level>): Int = match List.get(0, levels) with
                    | Some level -> match level with
                        | Full -> 1
                        | Empty -> 2
                    | None -> 9

                behavior read : (n: Int) -> Int
                let read (n) = first([ Empty ]) + first([])
                """));
    }
}
