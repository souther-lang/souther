package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.TestDay;
import souther.compiler.command.Why;
import souther.compiler.diag.SourcePos;
import souther.compiler.meta.ModulePath;
import souther.compiler.revision.RevisionKnowledge;
import souther.compiler.revision.RevisionWork;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A fault thrown while the compiler works out a question is said with where it was: the body it
 * was reading, where the work that failed reads one, and the module the question is about where it
 * does not.
 */
class AFaultIsSaidWithWhereTheCompilerWasTest {

    private static final String SOURCE = """
            module demo exposing ( twice )

            behavior twice : (n: Int) -> Int
            let twice (n) = n * 2
            """;

    /** Work that fails, reading the body written at {@code body} or none. */
    private record Failing(SourcePos body) implements RevisionWork<String> {

        @Override
        public String workedOut(RevisionKnowledge revision) {
            throw new IllegalStateException("a fault");
        }

        @Override
        public SourcePos bodyRead() {
            return body;
        }
    }

    /** A question about the module {@code demo} that does the work. */
    private record Asking(Failing work) implements Key<String> {

        @Override
        public String module() {
            return "demo";
        }

        @Override
        public Answer<String> compute(Db db) {
            return Answer.of(db.readings().revision().settled(work));
        }
    }

    @Test
    void aFaultReadingABodyIsSaidAtTheBody() {
        Db db = compiled().db();
        SourcePos body = db.ask(new Front.Exposed("demo")).value().fns().getFirst().pos();
        String said = Why.whole(assertThrows(IllegalStateException.class,
                () -> db.ask(new Asking(new Failing(body)))));
        assertTrue(said.contains("a fault") && said.contains("in the body written at demo.sou:4:"),
                said);
    }

    @Test
    void aFaultReadingNoBodyIsSaidInTheModule() {
        Db db = compiled().db();
        String said = Why.whole(assertThrows(IllegalStateException.class,
                () -> db.ask(new Asking(new Failing(null)))));
        assertTrue(said.contains("a fault") && said.contains("in module demo"), said);
    }

    private static Compilation compiled() {
        return ACompiledModel.compiles(
                Compilation.ofDocuments(Map.of("demo.sou", SOURCE), Set.of(), ModulePath.EMPTY)
                        .writtenOn(TestDay.DATE));
    }
}
