package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.meta.ModulePath;
import souther.compiler.observe.Disposition;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * A qualified name reaches the module it says with no import line, wherever such a name may be
 * written: the module is read off the path, its classes are there for the rows, and a cycle the
 * name closes is refused.
 */
class AModuleIsReachedHoweverItIsNamedTest {

    private static final String LIB = """
            module lib exposing ( Held, Id, Off, Kind, On, near )

            data Held = { n: Int }
            data Id = Int
            data On = { n: Int }
            data Off
            data Kind = On | Off

            behavior near : (held: Held) -> Int
            """;

    private static final ModulePath LIB_BUILT = ModulePath.of(Compiler.compile(LIB));

    private static String asks(String takes, String body, String row) {
        return """
                module app

                behavior asks : (n: %s) -> Int
                let asks (n) = %s

                example asks
                    | "row" : %s
                """.formatted(takes, body, row);
    }

    /** A model naming {@code lib} in one place of each kind, and nowhere else. */
    private static Map<String, String> namedByTheModel() {
        Map<String, String> models = new LinkedHashMap<>();
        models.put("a record is constructed",
                asks("Int", "(lib.Held { n = n }).n", "(1) -> 1"));
        models.put("a newtype is applied", asks("Int", "lib.Id(n).value", "(1) -> 1"));
        models.put("a unit is a value",
                asks("Int", "if lib.Off == lib.Off then n else 0", "(1) -> 1"));
        models.put("a parameter is of its type",
                asks("lib.Id", "n.value", "(lib.Id(1)) -> 1"));
        models.put("a case is matched", asks("lib.Kind", """
                match n with
                    | lib.On as on -> on.n
                    | lib.Off      -> 0""", "(lib.On { n = 1 }) -> 1"));
        return models;
    }

    private static Map<String, String> namedByTheRows() {
        Map<String, String> models = new LinkedHashMap<>();
        models.put("an input is built", asks("Int", "n", "(lib.Id(1).value) -> 1"));
        models.put("an answer is built", asks("Int", "n", "(1) -> lib.Id(1).value"));
        models.put("a stand-in is for its behavior", asks("Int", "n", "(1) -> 1") + """

                fake lib.near
                    | _ -> 1
                """);
        return models;
    }

    @TestFactory
    Stream<DynamicTest> theRowsRunWhereItIsCompiledBesideAndWhereItIsOnThePath() {
        Map<String, String> models = namedByTheModel();
        models.putAll(namedByTheRows());
        return models.entrySet().stream().flatMap(each -> Stream.of(
                dynamicTest(each.getKey() + ", compiled beside", () ->
                        holds(Compilation.ofSources(List.of(LIB, each.getValue()),
                                ModulePath.EMPTY))),
                dynamicTest(each.getKey() + ", on the path", () ->
                        holds(Compilation.ofSources(List.of(each.getValue()), LIB_BUILT)))));
    }

    private static void holds(Compilation c) {
        ACompiledModel.compiles(c);
        assertEquals(List.of(Disposition.HELD), rowsOf(c));
    }

    private static List<Disposition> rowsOf(Compilation c) {
        return c.db().ask(new Output.Examples("app", c.exampleSourcesOf("app").getFirst()))
                .value().rows().stream().map(row -> row.disposition()).toList();
    }

    private static final String LIB_NAMING_APP = LIB.replace("data Held", "import app\n\ndata Held");

    @TestFactory
    Stream<DynamicTest> aCycleTheModelClosesIsRefused() {
        return namedByTheModel().entrySet().stream().map(each -> dynamicTest(each.getKey(), () ->
                ACompiledModel.refusedWith(List.of("E1501"), Compilation.ofSources(
                        List.of(LIB_NAMING_APP, each.getValue()), ModulePath.EMPTY))));
    }

    /** A module is the same module with its rows and without, so its rows depend on nothing. */
    @TestFactory
    Stream<DynamicTest> whatOnlyTheRowsNameClosesNone() {
        return namedByTheRows().entrySet().stream().map(each -> dynamicTest(each.getKey(), () ->
                holds(Compilation.ofSources(List.of(LIB_NAMING_APP, each.getValue()),
                        ModulePath.EMPTY))));
    }

    @Test
    void aModuleImportingItselfIsACycle() {
        ACompiledModel.refusedWith(List.of("E1501"), Compilation.ofSources(List.of("""
                module app exposing ( Held )

                import app ( Held )

                data Held = { size: Int }
                """), ModulePath.EMPTY));
    }

    /** An invariant reads the fields a record includes as it reads its own. */
    @Test
    void aFieldOfAnIncludedRecordNamesNoModule() {
        holds(Compilation.ofSources(List.of("""
                module held exposing ( size )

                import app ( Box )

                let size (box: Box): Int = box.held.size
                """, """
                module app exposing ( Box, Held )

                data Held = { size: Int }
                data Base = { held: Held }
                data Box = { ...Base }
                    invariant held.size > 0

                behavior asks : (box: Box) -> Int
                let asks (box) = box.held.size

                example asks
                    | "row" : (Box { held = Held { size = 1 } }) -> 1
                """), ModulePath.EMPTY));
    }

    /** A field of a parameter spelled as a module is, whose name is one that module publishes. */
    @Test
    void aFieldOfABindingNamesNoModule() {
        holds(Compilation.ofSources(List.of("""
                module held exposing ( size )

                import app ( Held )

                let size (held: Held): Int = held.size
                """, """
                module app exposing ( Held )

                data Held = { size: Int }

                behavior asks : (held: Held) -> Int
                let asks (held) = held.size

                example asks
                    | "row" : (Held { size = 1 }) -> 1
                """), ModulePath.EMPTY));
    }
}
