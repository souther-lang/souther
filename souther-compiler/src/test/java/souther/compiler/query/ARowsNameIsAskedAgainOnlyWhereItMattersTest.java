package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.meta.ModulePath;
import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which names more than one row carries is one answer for the module, so a file is held to it again
 * where a name came to be on two rows and not wherever a row of another file moved.
 */
class ARowsNameIsAskedAgainOnlyWhereItMattersTest {

    private static final Set<String> FILES = Set.of("moved.sou", "still.sou", "values.sou");

    @Test
    void aRowRenamedInOneFileAsksAnotherOnlyWhereTheNamesMeet() {
        Compilation c = Compilation.ofDocuments(files("one"), Set.of(), ModulePath.EMPTY)
                .writtenOn(TestDay.DATE);
        assertEquals(FILES, askedAgain(c, List.of()), "each is asked to begin with");

        c.update(files("two"), Set.of(), TestDay.DATE);
        assertEquals(Set.of("moved.sou"), askedAgain(c, List.of()));

        c.update(files("kept"), Set.of(), TestDay.DATE);
        assertEquals(Set.of("moved.sou", "still.sou"), askedAgain(c, List.of("E1925", "E1925")));
    }

    /** The files whose rows' names are worked out when {@code c}, refused with {@code refused}, is
     *  asked for everything. */
    private static Set<String> askedAgain(Compilation c, List<String> refused) {
        Set<String> again = new TreeSet<>();
        c.db().tell(new Answering() {
            @Override
            public void started(Key<?> key) {
                if (key instanceof Front.RowNames(SourceId id)) {
                    again.add(id.value());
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
        ACompiledModel.refusedWith(refused, c);
        return again;
    }

    private static Map<String, String> files(String moved) {
        Map<String, String> byId = new LinkedHashMap<>();
        byId.put("model.sou", """
                module m

                behavior echo : (n: Int) -> Int
                let echo (n) = n
                """);
        byId.put("moved.sou", row(moved));
        byId.put("still.sou", row("kept"));
        byId.put("values.sou", "examples for m\n\nlet base = 1\n");
        return byId;
    }

    private static String row(String name) {
        return "examples for m\n\nexample echo\n    | \"" + name + "\" : (1) -> 1\n";
    }
}
