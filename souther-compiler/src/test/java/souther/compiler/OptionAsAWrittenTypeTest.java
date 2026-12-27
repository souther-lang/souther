package souther.compiler;

import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.msg.TypeMessage.AModelTypeOwnsTheAbsence;
import souther.compiler.diag.msg.TypeMessage.AParameterCarriesAnOptional;
import souther.compiler.diag.msg.TypeMessage.AnOutputCarriesAnOptional;
import souther.compiler.query.Compilation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * `Option<T>` is the name of the type a `?` field has, and a model may write it, and make one with
 * `Some` and `None`, anywhere inside the model. Where it may not stand is a behavior's boundary, where
 * the vocabulary is the model's own and absence belongs to the data that carries it.
 *
 * <p>What is admitted stands in one model. A model reports the first refusal it meets, so each of
 * those is a model of its own, declaring nothing the refusal does not need.
 */
class OptionAsAWrittenTypeTest {

    private static List<Diagnostic> refused(String model) {
        return ACompiledModel.diagnosticsOf(Compilation.ofSource(model, "demo"));
    }

    /**
     * Every position the name may be written in: a field, a helper's parameter and its declared
     * return, the return a recursive helper has to declare, the result of a function-typed
     * parameter, and a binding. And a data carrying an optional crosses a boundary either way,
     * since the walk of one stops at a nominal.
     */
    @Test
    void theTypeIsNamedAnywhereInsideAModel() {
        assertDoesNotThrow(() -> Compiler.compile("""
                module demo

                data Note = { text: Option<String> }

                let firstOf (xs: List<Int>) : Option<Int> = List.get(0, xs)
                let orZero (o: Option<Int>) : Int = Option.withDefault(0, o)
                let firstKept (step: (List<Int>) -> Option<Int>, xs: List<List<Int>>) : Int =
                    orZero(List.get(0, List.filterMap(step, xs)))
                partial let firstOver (n: Int, xs: List<Int>) : Option<Int> = {
                    let head: Option<Int> = List.get(0, xs)
                    match head with
                        | Some v -> if v > n then head else firstOver(n, List.drop(1, xs))
                        | None -> head
                }

                behavior same : (note: Note) -> Note
                let same (note) = note

                behavior read : (n: Int) -> Int
                let read (n) = orZero(firstOver(n, [ 1 ])) + firstKept(firstOf, [ [ n ] ])
                """));
    }

    /** What each expression comes to for an input of 2, worked out by the code it compiles to. */
    @Test
    void anOptionalIsMadeAnywhereAnExpressionStands() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile("""
                module demo

                data Full
                data Empty
                data Level = Full | Empty

                let orNine (o: Option<Int>) : Int = Option.withDefault(9, o)
                let depth (o: Option<Option<Int>>) : Int = match o with
                    | Some held -> match held with
                        | Some v -> 2
                        | None -> 1
                    | None -> 0
                let weight (o: Option<Level>) : Int = match o with
                    | Some level -> match level with
                        | Full -> 1
                        | Empty -> 0
                    | None -> 9
                partial let firstOver (n: Int, xs: List<Int>) : Option<Int> =
                    match List.get(0, xs) with
                        | Some v -> if v > n then Some(v) else firstOver(n, List.drop(1, xs))
                        | None -> None

                behavior made : (n: Int) -> List<Int>
                let made (n) = {
                    let nothingSaysOfWhat = None
                    let wrappedInABranch: Option<Int> = if n > 5 then None else n
                    [ orNine(nothingSaysOfWhat)
                    , orNine(if n > 5 then None else Some(n))
                    , orNine(if n > 5 then Some(n) else None)
                    , orNine(wrappedInABranch)
                    , orNine(firstOver(n, [ 1, 3 ]))
                    , List.sum(List.filterMap(x -> if x > 1 then Some(x) else None, [ 1, 2, 3 ]))
                    , List.length(List.filterMap(x -> None, [ 1, 2, 3 ]))
                    , if Some(n) == Some(2) then 1 else 0
                    , depth(Some(None))
                    , depth(None)
                    , weight(if n > 5 then Some(Full) else Some(Empty))
                    , weight(None)
                    ]
                }
                """), OptionAsAWrittenTypeTest.class.getClassLoader());
        assertEquals(List.of(9L, 2L, 9L, 2L, 3L, 5L, 0L, 1L, 1L, 0L, 0L, 9L), Codecs.apply(
                Emitted.behavior(loader, "demo", "made").getConstructor().newInstance(), 2L));
    }

    /** Stating an optional type wraps nothing, and `Some` holds one value. */
    @Test
    void anOptionalIsWrittenAsOne() {
        for (String notOne : List.of("n", "Some()", "Some(n, n)")) {
            assertEquals(1, refused("""
                    module demo
                    let made (n: Int) : Option<Int> = %s
                    """.formatted(notOne)).size(), notOne);
        }
    }

    /**
     * An optional is refused in a parameter and in an output, itself or in what a collection holds,
     * and a composition of such a behavior is not what is blamed for it.
     */
    @Test
    void aBehaviorCarriesNoOptional() {
        for (String carries : List.of("Option<Int>", "List<Option<Int>>")) {
            assertInstanceOf(AParameterCarriesAnOptional.class, refused("""
                    module demo
                    behavior taken : (o: %s) -> Int
                    """.formatted(carries)).getFirst().said(), carries);
        }
        for (String carries : List.of("Option<Int>", "List<Option<Int>>", "Set<Option<Int>>",
                "Map<String, Option<Int>>")) {
            Diagnostic told = refused("""
                    module demo
                    behavior answered : (n: Int) -> %s
                    behavior size : (n: Int) -> Int
                    behavior both = answered >-> size
                    """.formatted(carries)).getFirst();
            assertInstanceOf(AnOutputCarriesAnOptional.class, told.said(), carries);
            assertTrue(told.notes().stream()
                            .anyMatch(note -> note.said() instanceof AModelTypeOwnsTheAbsence),
                    "the message points at the domain sum: " + carries);
        }
    }

    /**
     * A key position asks first whether what stands there can be written as a boundary key, and the
     * answer about an optional is no. Reported the other way round, the advice would be to write
     * `Int` — which earns the key rule immediately, because the optional was never the reason there.
     */
    @Test
    void anOptionalAsAMapKeyIsRefusedAsAKeyThatCannotBeWritten() {
        List<Diagnostic> told = refused("""
                module demo

                behavior sized : (m: Map<Option<Int>, String>) -> Int
                """);
        assertEquals(List.of("E1314"), told.stream().map(Diagnostic::code).toList(),
                told::toString);
    }
}
