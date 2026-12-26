package souther.compiler;

import souther.compiler.query.Compilation;

import org.junit.jupiter.api.Test;

import java.util.List;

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

    /** So what the helper answers of it is of the declared type, and is not the caller's narrower one
     *  again. */
    @Test
    void andAnswersItAtThatType() {
        ACompiledModel.refusedWith(List.of("E1317", "E1317"), Compilation.ofSource("""
                module demo

                data A
                data B
                data S = A | B

                let same (xs: List<S>) = xs
                let numbers (xs: List<Int>) = xs

                behavior ofACase : (n: Int) -> List<A>
                let ofACase (n) = same([ A ])

                behavior ofNothing : (n: Int) -> List<String>
                let ofNothing (n) = numbers([])
                """, "demo"));
    }
}
