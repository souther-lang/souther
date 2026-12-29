package souther.compiler;

import souther.compiler.diag.CompileException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A {@code Map} in an {@code example} fixture is written as a list of key/value pairs — Elm's
 * {@code Dict.fromList} and F#'s {@code Map.ofList}, and the same list literal a {@code Set} field
 * already takes. Which of the two a list means is decided by the field's declared type, so a
 * {@code List} field keeps reading as a list.
 */
class CompileMapFixtureTest {

    @Test
    void aMapFieldTakesAListOfPairsOnBothSides() {
        Compiler.compile("""
                module demo

                data In = { names: List<String> }
                data Out = { counts: Map<String, Int> }

                behavior count : (i: In) -> Out constructs Out

                let count (i) = Out {
                    counts = List.fold((acc, n) -> Map.updateOrInsert(n, 1, c -> c + 1, acc), Map.empty, i.names)
                }

                example count
                    | "repeats are counted" : (In { names = [ "a", "a", "b" ] })
                        -> Out { counts = [ ("a", 2), ("b", 1) ] }
                    | "no names, no counts" : (In { names = [] }) -> Out { counts = [] }
                """);
    }

    /** An empty collection has two spellings and a row takes both: the brackets a row writes a
     * collection with, and the name a body writes. */
    @Test
    void aRowNamesTheEmptySet() {
        Compiler.compile("""
                module demo

                data In = { tags: Set<String> }
                data Out = { n: Int }

                behavior count : (i: In) -> Out constructs Out

                let count (i) = Out { n = Set.size(i.tags) }

                example count
                    | "no tags" : (In { tags = Set.empty }) -> Out { n = 0 }
                    | "two tags" : (In { tags = Set.fromList([ "a", "b" ]) }) -> Out { n = 2 }
                """);
    }

    @Test
    void aMapEntryMustBeAPair() {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile("""
                module demo

                data In = { counts: Map<String, Int> }
                data Out = { n: Int }

                behavior run : (i: In) -> Out constructs Out

                let run (i) = Out { n = Map.size(i.counts) }

                example run
                    | "not pairs" : (In { counts = [ "a", "b" ] }) -> Out { n = 2 }
                """));
        // The brackets lower to `Map.fromList`, so the refusal is that call's: the elements are not
        // the pairs a map is made from.
        assertTrue(e.getMessage().contains("Map.fromList"), e.getMessage());
        assertTrue(e.getMessage().contains("List<String>") && e.getMessage().contains("('k, 'a)"),
                e.getMessage());
    }
}
