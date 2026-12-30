package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.Compiler;
import souther.compiler.TestDay;
import souther.compiler.meta.ModulePath;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A module is the same module with its rows and without, so editing the file its rows are attached
 * in works out nothing of a module importing it — save where that module states what one of its
 * behaviors answers, which is read against the rows the behavior has.
 *
 * <p>Observed as the questions about the importers the store works out after the edit.
 */
class EditingAnAttachedFileAsksNothingOfAnImporterAgainTest {

    private static final String LIB = """
            module lib exposing ( Id, find, next, least )

            data Id = Int
                invariant value >= least

            let least = 0

            let next (n: Int): Int = n + 1

            behavior find : (id: Id) -> Int
            """;

    private static final String ROWS = """
            examples for lib

            let first = Id(1)

            example find
                | "held" : (first) -> 1
            """;

    /** On the path, and named by nothing but what the rows come to name: the edit is what has it
     *  read. */
    private static final ModulePath ELSEWHERE = ModulePath.of(Compiler.compile("""
            module elsewhere exposing ( Other )

            data Other = Int
            """));

    /** A value of another module added, the one a row names written another way, and a helper added
     *  that recurses and that only a row reaches. The row states what the stand-in does. */
    private static final String ROWS_REWRITTEN = """
            examples for lib

            let spare = elsewhere.Other(7)

            let total (xs: List<Int>): Int = List.fold((acc, x) -> acc + x, 0, xs)

            let first = Id(total([ 0, 1 ]))

            example find
                | "held" : (first) -> 2
            """;

    /** An importer that says nothing of what {@code lib}'s behaviors answer. It declares a type,
     *  whose class may not be called what a package of any module is. */
    private static final String READS = """
            module reads

            import lib ( Id, next, least )

            data Own

            behavior after : (id: Id) -> Int
            let after (id) = next(id.value) + least

            example after
                | "one on" : (Id(1)) -> 2
            """;

    /** An importer that stands in for one of them, and disagrees with the row {@code lib} has. */
    private static final String STANDS_IN = """
            module stands.in

            import lib ( Id, find )

            behavior place : (id: Id) -> Int
                depends on find
            let place (id, find) = find(id)

            example place
                | "as it is found" : (Id(1)) -> 2

            fake find
                | (Id(1)) -> 2
            """;

    /** What the statements of the two modules say of each other, and that said where they are
     *  written. */
    private static final Set<String> THE_STATEMENTS =
            Set.of("stands.in Disagreements", "stands.in SaidDisagreements");

    @Test
    void savingThoseWhoseStatementsAreReadAgainstItsRows() {
        Compilation c = Compilation.ofDocuments(sources(LIB, ROWS), Set.of(), ELSEWHERE)
                .writtenOn(TestDay.DATE);
        ACompiledModel.compiles(c);
        assertEquals(1, disagreements(c), "the stand-in and the row answer one input differently");

        assertEquals(THE_STATEMENTS, workedOutAgain(c, sources(LIB, ROWS_REWRITTEN)));
        assertEquals(0, disagreements(c), "the row states what the stand-in does");
        assertEquals(Set.of("stands.in Disagreements"),
                workedOutAgain(c, sources(LIB, ROWS_REWRITTEN.replace(
                        "let spare", "let further = 2\n\nlet spare"))),
                "where a module is named moves nothing but where the statements stand");

        // What keeps the answers above from being those of a store that works nothing out again.
        Set<String> ofTheModel = workedOutAgain(c, sources(
                LIB.replace("n + 1", "1 + n"), ROWS_REWRITTEN));
        assertTrue(ofTheModel.contains("reads Examples"), ofTheModel.toString());
    }

    private static long disagreements(Compilation c) {
        return c.warnings().stream()
                .filter(each -> each.diagnostic().code().equals("E1919")).count();
    }

    /** The questions about an importer worked out again once the sources read as {@code edited}. */
    private static Set<String> workedOutAgain(Compilation c, Map<String, String> edited) {
        Set<String> again = new TreeSet<>();
        c.update(edited, Set.of(), TestDay.DATE);
        c.db().tell(new Answering() {
            @Override
            public void started(Key<?> key) {
                if (key.module() != null && !Set.of("lib", "elsewhere").contains(key.module())) {
                    again.add(key.module() + " " + key.getClass().getSimpleName());
                }
            }

            @Override
            public void finished(Key<?> key) {
            }

            @Override
            public void startedOn(String module, String behavior) {
            }

            @Override
            public void finishedOn(String module, String behavior) {
            }
        });
        ACompiledModel.compiles(c);
        return again;
    }

    private static Map<String, String> sources(String lib, String rows) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("lib.sou", lib);
        byId.put("rows.sou", rows);
        byId.put("reads.sou", READS);
        byId.put("stands.sou", STANDS_IN);
        return byId;
    }
}
