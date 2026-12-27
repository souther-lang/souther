package souther.compiler;

import souther.compiler.diag.CompileException;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A call whose signature writes one variable at two parameters takes a case at one and its sum at
 * the other, whichever comes first, and answers what it answers with the case bound at the sum.
 */
class ACaseIsGivenBesideAValueOfItsSumTest {

    private static final String MODEL = """
            module demo

            data A
            data B
            data S = A | B
            data T = B | A
            data In = { o: S?, xs: List<S>, st: Set<S>, ts: Set<T>, sa: Set<A>, m: Map<String, S> }
            """;

    private static CompileException refused(String declarations) {
        return assertThrows(CompileException.class, () -> Compiler.compile(MODEL + declarations));
    }

    @Test
    void theCallAnswersWhatItDoesWithTheCaseBoundAtTheSum() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODEL + """
                data Answers = { withDefault: S, piped: S, listHas: Bool, setHas: Bool,
                    inserted: Set<S>, put: Map<String, S>, updated: Map<String, S>, joined: Set<S> }
                data Out = { asWritten: Answers, asBound: Answers }

                behavior run : (r: In) -> Out constructs Out, Answers

                let run (r) = {
                    let a: S = A
                    let sa: Set<S> = r.sa
                    Out {
                        asWritten = Answers {
                            withDefault = Option.withDefault(A, r.o),
                            piped = r.o |> Option.withDefault(A),
                            listHas = List.contains(A, r.xs),
                            setHas = Set.contains(A, r.st),
                            inserted = Set.insert(A, r.st),
                            put = Map.insert("k", A, r.m),
                            updated = Map.updateOrInsert("k", A, v -> v, r.m),
                            joined = Set.union(r.sa, r.st)
                        },
                        asBound = Answers {
                            withDefault = Option.withDefault(a, r.o),
                            piped = r.o |> Option.withDefault(a),
                            listHas = List.contains(a, r.xs),
                            setHas = Set.contains(a, r.st),
                            inserted = Set.insert(a, r.st),
                            put = Map.insert("k", a, r.m),
                            updated = Map.updateOrInsert("k", a, v -> v, r.m),
                            joined = Set.union(sa, r.st)
                        }
                    }
                }
                """), getClass().getClassLoader());

        Map<?, ?> out = run(loader, Map.of("o", "B", "xs", List.of("B"), "st", List.of("B"),
                "ts", List.of(), "sa", List.of("A"), "m", Map.of("k", "B")));

        Map<?, ?> written = (Map<?, ?>) out.get("asWritten");
        assertEquals(out.get("asBound"), written);
        assertEquals("B", written.get("withDefault"), "the value held, and not the case beside it");
        assertEquals(false, written.get("listHas"));
        assertEquals(Map.of("k", "A"), written.get("put"));
        assertEquals(Map.of("k", "B"), written.get("updated"));
    }

    private static Map<?, ?> run(BytesClassLoader loader, Map<String, ?> in) throws Exception {
        Object behavior = Emitted.behavior(loader, "demo", "run").getConstructor().newInstance();
        return (Map<?, ?>) Codecs.encode(loader, "demo.Out",
                Codecs.apply(behavior, Codecs.decoded(loader, "demo.In", in)));
    }

    @Test
    void argumentsNoOneOfWhichTakesTheOtherAreRefused() {
        assertEquals("E1317",
                refused("let f (xs: List<B>): Bool = List.contains(A, xs)\n").diagnostic().code());
        assertEquals("E1317",
                refused("let f (st: Set<B>): Bool = Set.contains(A, st)\n").diagnostic().code());
        assertEquals("E1317",
                refused("let f (xs: List<Int>): Int = Option.withDefault(\"a\", List.get(0, xs))\n")
                        .diagnostic().code());
    }

    @Test
    void aSumPutAmongOneOfItsCasesIsNotASetOfThatCase() {
        assertDoesNotThrow(() -> Compiler.compile(
                MODEL + "let f (s: S, sa: Set<A>): Set<S> = Set.insert(s, sa)\n"));
        refused("let f (s: S, sa: Set<A>): Set<A> = Set.insert(s, sa)\n");
    }

    /** An enumeration's order is its declaration's, and two of them place the same cases
     *  differently: which one a set of both is sorted by is the author's to say. */
    @Test
    void valuesOfTwoEnumerationsAreOrderedByTheOneThatIsNamed() {
        for (String joined : List.of("Set.union(r.st, r.ts)", "Set.union(r.ts, r.st)")) {
            assertEquals("E1816", refused("let f (r: In) = List.sort(Set.toList("
                    + joined + "))\n").diagnostic().code());
            assertDoesNotThrow(() -> Compiler.compile(MODEL + """
                    let f (r: In): List<S> = {
                        let merged: Set<S> = %s
                        List.sort(Set.toList(merged))
                    }
                    """.formatted(joined)));
        }
    }
}
