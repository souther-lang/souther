package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.meta.ModulePath;
import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A module is the same module with its rows and without, so what is wrong in what is written for
 * its rows is said of the rows and takes nothing from a module importing it.
 *
 * <p>Asked of the store as what each answer about a model was worked out from, which holds whatever
 * a row could get wrong; and asked of a few mistakes as what the importer's own rows came to.
 */
class NothingAModelIsReadAsRestsOnItsRowsTest {

    private static final String LIB = """
            module lib exposing ( Id, next, least )

            data Id = Int
                invariant value >= least

            let least = 0

            let next (n: Int): Int = n + 1

            behavior load : (id: Id) -> Int

            behavior find : (id: Id) -> Int
                depends on load
            let find (id, load) = next(load(id))

            example find
                | "beside the model" : (Id(1)) -> 6

            fake load
                | (Id(1)) -> 5
            """;

    private static final String ROWS = """
            examples for lib

            let first = Id(1)

            example find
                | "held" : (first) -> 6
            """;

    private static final String READS = """
            module reads

            import lib ( Id, next, least )

            behavior after : (id: Id) -> Int
            let after (id) = next(id.value) + least

            example after
                | "one on" : (Id(1)) -> 2
            """;

    @Test
    void noQuestionOfTheModelIsAnsweredFromTheModuleWithItsRows() {
        Db db = ACompiledModel.compiles(of(ROWS)).db();
        Map<Key<?>, Answer<?>> answers = db.everyAnswer();
        List<Key<?>> ofTheModel = answers.keySet().stream()
                .filter(key -> readings(key).contains(ModuleReading.THE_MODEL)).toList();
        assertTrue(ofTheModel.size() > 20, "the model's questions were asked: " + ofTheModel);
        assertTrue(answers.keySet().stream()
                        .anyMatch(key -> readings(key).contains(ModuleReading.WITH_ITS_ROWS)),
                "and those of the module with its rows");

        assertEquals(Set.of(), reachingTheRows(db, ofTheModel));
    }

    @Test
    void aMistakeInTheRowsLeavesAnImportersRowsAsTheyWere() {
        Object clean = rowsOfTheImporter(ACompiledModel.compiles(of(ROWS)));
        assertNotNull(clean, "the importer's rows ran");
        // One that does not parse, one that does not resolve and one that does not check.
        Map<String, String> mistakes = Map.of(
                "E2302", ROWS.replace("(first)", "(first"),
                "E1023", ROWS.replace("Id(1)", "Id(nowhere)"),
                "E1324", ROWS.replace("Id(1)", "Id(1 + \"x\")"));
        mistakes.forEach((code, rows) -> assertEquals(clean, rowsOfTheImporter(
                ACompiledModel.refusedWith(List.of(code), of(rows))), code));
    }

    /**
     * A name the rows declare takes no spelling from the model, whatever the model means by it: a
     * type of its own, or a type, a value, a behavior or a library operation it imports. What is
     * wrong is that the two share the spelling, said once, and the model is the model it is with no
     * such name.
     */
    @Test
    void aNameTheRowsDeclareTakesNoneFromTheModel() {
        String lib = """
                module lib exposing ( Id, find )

                import up ( Held, limit, asked )
                import String ( length )

                data Id = Int

                behavior find : (n: Int) -> Id
                    constructs Id, Held
                let find (n) = Id(asked(Held(n).value) + limit + length("a"))
                """;
        Object clean = rowsOfTheImporter(ACompiledModel.compiles(taking(lib, "junk")));
        assertNotNull(clean, "the importer's rows ran");
        Map.of("Id", "E1012", "Held", "E1508", "limit", "E1508", "asked", "E1508",
                "length", "E1508").forEach((taken, code) ->
                assertEquals(clean, rowsOfTheImporter(ACompiledModel.refusedWith(List.of(code),
                        taking(lib, taken))), taken));
        // Nor the name of a module, which a value of the model would take in an expression.
        assertEquals(clean, rowsOfTheImporter(ACompiledModel.compiles(
                taking(lib.replace("Held(n)", "up.Held(n)"), "up"))), "up");
    }

    private static Compilation taking(String lib, String name) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("up.sou", """
                module up exposing ( Held, limit, asked )

                data Held = Int

                let limit = 0

                behavior asked : (n: Int) -> Int
                let asked (n) = n - 1
                """);
        byId.put("lib.sou", lib);
        byId.put("rows.sou", "examples for lib\n\nlet " + name + " = 1\n");
        byId.put("reads.sou", """
                module reads

                import lib ( Id, find )

                behavior after : (id: Id) -> Int
                let after (id) = find(id.value).value + 1

                example after
                    | "one on" : (Id(1)) -> 2
                """);
        return Compilation.ofDocuments(byId, Set.of(), ModulePath.EMPTY).writtenOn(TestDay.DATE);
    }

    private static Object rowsOfTheImporter(Compilation c) {
        return c.db().ask(new Output.Examples("reads", new SourceId("reads.sou"))).value();
    }

    /** The questions {@code asked} rest on that read a module with its rows, each with the question
     *  that asked it.
     *
     *  <p>Not looked behind are two. Which names the rows declare is asked for the sentence an
     *  author who writes one in the model is told. Which modules of the path the compilation has is
     *  a fact about the compilation, as which modules its sources declare is: what the path holds
     *  under a name is the same whoever writes the name. */
    private static Set<String> reachingTheRows(Db db, List<Key<?>> asked) {
        Set<String> found = new TreeSet<>();
        Map<Key<?>, Key<?>> askedBy = new HashMap<>();
        Deque<Key<?>> left = new ArrayDeque<>(asked);
        asked.forEach(key -> askedBy.put(key, key));
        while (!left.isEmpty()) {
            Key<?> key = left.poll();
            if (readings(key).contains(ModuleReading.WITH_ITS_ROWS)) {
                found.add(askedBy.get(key) + " -> " + key);
                continue;
            }
            if (key instanceof Front.DeclaredForTheRows || key instanceof Front.FromPath) {
                continue;
            }
            for (Key<?> read : db.dependenciesOf(key)) {
                if (askedBy.putIfAbsent(read, key) == null) {
                    left.add(read);
                }
            }
        }
        return found;
    }

    private static Set<ModuleReading> readings(Key<?> key) {
        for (RecordComponent component : key.getClass().getRecordComponents()) {
            if (component.getType() == ModuleReading.class) {
                try {
                    component.getAccessor().setAccessible(true);
                    return Set.of((ModuleReading) component.getAccessor().invoke(key));
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            }
        }
        return Set.of();
    }

    private static Compilation of(String rows) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("lib.sou", LIB);
        byId.put("rows.sou", rows);
        byId.put("reads.sou", READS);
        return Compilation.ofDocuments(byId, Set.of(), ModulePath.EMPTY).writtenOn(TestDay.DATE);
    }
}
