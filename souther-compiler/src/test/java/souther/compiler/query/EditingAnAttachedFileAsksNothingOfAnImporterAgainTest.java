package souther.compiler.query;

import souther.compiler.ACompiledModel;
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
            module lib exposing ( Id, Found, Missing, find, next, least )

            data Id = Int
                invariant value >= least
            data Found = { id: Id }
            data Missing

            let least = 0

            let next (n: Int): Int = n + 1

            behavior find : (id: Id) -> Found | Missing
            """;

    private static final String ROWS = """
            examples for lib

            let first = Id(1)

            example find
                | "held" : (first) -> Found { id = first }
            """;

    /** A value added, the one a row names written another way, and a helper added that recurses and
     *  that only a row reaches. What the row states is what it stated. */
    private static final String ROWS_REWRITTEN = """
            examples for lib

            let spare = Id(7)

            let total (xs: List<Int>): Int = List.fold((acc, x) -> acc + x, 0, xs)

            let first = Id(total([ 0, 1 ]))

            example find
                | "held" : (first) -> Found { id = first }
            """;

    private static final String ROWS_STATING_ANOTHER_ANSWER =
            ROWS.replace("-> Found { id = first }", "-> Missing");

    /** An importer that says nothing of what {@code lib}'s behaviors answer. */
    private static final String READS = """
            module reads

            import lib ( Id, next, least )

            behavior after : (id: Id) -> Int
            let after (id) = next(id.value) + least

            example after
                | "one on" : (Id(1)) -> 2
            """;

    /** An importer that stands in for one of them, and disagrees with the row {@code lib} has. */
    private static final String STANDS_IN = """
            module stands.in

            import lib ( Id, Found, Missing, find )

            data Placed
            data Refused

            behavior place : (id: Id) -> Placed | Refused
                depends on find
            let place (id, find) = match find(id) with
                | Found   -> Placed
                | Missing -> Refused

            example place
                | "not held" : (Id(1)) -> Refused

            fake find
                | (Id(1)) -> Missing
            """;

    /** What the statements of the two modules say of each other, and that said where they are
     *  written. */
    private static final Set<String> THE_STATEMENTS =
            Set.of("stands.in Disagreements", "stands.in SaidDisagreements");

    @Test
    void savingThoseWhoseStatementsAreReadAgainstItsRows() {
        Compilation c = Compilation.ofDocuments(sources(LIB, ROWS), Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        ACompiledModel.compiles(c);
        assertEquals(1, disagreements(c), "the stand-in and the row answer one input differently");

        assertEquals(THE_STATEMENTS, workedOutAgain(c, sources(LIB, ROWS_REWRITTEN)));
        assertEquals(1, disagreements(c), "and still do");

        assertEquals(THE_STATEMENTS,
                workedOutAgain(c, sources(LIB, ROWS_STATING_ANOTHER_ANSWER)));
        assertEquals(0, disagreements(c), "the row states what the stand-in does");

        // What keeps the answers above from being those of a store that works nothing out again.
        Set<String> ofTheModel = workedOutAgain(c, sources(
                LIB.replace("n + 1", "1 + n"), ROWS_STATING_ANOTHER_ANSWER));
        assertTrue(ofTheModel.contains("reads Examples"), ofTheModel.toString());
    }

    /** What the rows name is loaded to run them, and is nothing an importer reaches by the import. */
    @Test
    void norOneWhoseRowsComeToNameAnotherModule() {
        String elsewhere = """
                module elsewhere exposing ( Other )

                data Other = Int
                """;
        Map<String, String> before = sources(LIB, ROWS);
        before.put("elsewhere.sou", elsewhere);
        Compilation c = Compilation.ofDocuments(before, Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        ACompiledModel.compiles(c);

        Map<String, String> after = sources(LIB,
                ROWS.replace("Id(1)", "Id(elsewhere.Other(1).value)"));
        after.put("elsewhere.sou", elsewhere);
        Set<String> again = workedOutAgain(c, after);
        again.removeIf(each -> each.startsWith("elsewhere "));

        assertEquals(Set.of("stands.in Disagreements"), again,
                "read again, and no other than it was");
        assertEquals(1, disagreements(c), "the row is read with the classes it names");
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
                if (key.module() != null && !key.module().equals("lib")) {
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
