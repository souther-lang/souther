package souther.compiler.query;

import souther.compiler.ACompiledModel;
import souther.compiler.source.SourceId;

import org.junit.jupiter.api.Test;
import souther.compiler.diag.Located;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a compile calls its sources and what it tells a caller about them are two questions. A file
 * is how a report is filed and how its lines are quoted; a caller holding its own list of files is a
 * separate matter, and a compile of one source tells that caller nothing because it already knows.
 */
class WhereADiagnosticIsSaidTest {

    private static final String BROKEN = """
            module m
            data N = { v: Int }
            let f (n: N) = bogus
            """;

    /** A compile of one source names it like any other. Whether to print an id at all is answered by
     *  the names a caller gives, and never by leaving the report unable to say where it is. */
    @Test
    void aCompileOfOneSourceFilesUnderTheSourceItQuotesFrom() {
        Compilation c = Compilation.ofSource(BROKEN, "Main");
        ACompiledModel.refusedWith(List.of("E1023"), c);

        Map<SourceId, List<Located>> found = c.diagnostics();

        assertEquals(new SourceId("0"), found.get(new SourceId("0")).get(0).context().filedUnder().orElse(null),
                "the entry and the file it is filed under agree, or nothing can be quoted");
    }

    // --- one problem, one report; two problems, two ----------------------------------------------

    /**
     * A helper is checked on its own and again in each body it is expanded into, and both are looking
     * at one line of one file. Neither is wrong to have found it and neither can see the other, so it
     * is the reading of them that settles that it is one problem.
     */
    @Test
    void theSameProblemFoundThroughTwoQuestionsIsOneReport() {
        // `Bodies.ModuleCheck` finds this checking the helper on its own, and
        // `Bodies.CheckedBehavior` finds it again in each body the helper is expanded into. Both
        // report it; both name the same line of the same file, so the reading of them is one report.
        Compilation c = Compilation.ofSources(List.of("""
                module m
                data N = { v: Int }
                let joined (n: N) = n.v + "text"
                behavior f : (n: N) -> Int
                let f (n) = joined(n)
                behavior g : (n: N) -> Int
                let g (n) = joined(n)
                """), souther.compiler.meta.ModulePath.EMPTY);
        ACompiledModel.refusedWith(List.of("E1324"), c);

        Map<SourceId, List<Located>> found = c.diagnostics();

        assertEquals(1, found.get(new SourceId("0")).size(),
                "the helper and the two bodies it is expanded into found one mistake: " + found);
    }

    /**
     * Two checks of one expression against different expectations say the same thing at the same
     * place with different arguments, and those are two problems. Nothing about filing a report by
     * where it points may collapse them.
     */
    @Test
    void twoDifferentProblemsAtOneCoordinateInOneFileAreTwoReports() {
        Compilation c = Compilation.ofSources(List.of("""
                module m
                data N = { v: Int }
                behavior f : (n: N) -> Int
                let f (n) = bogusOne
                behavior g : (n: N) -> Int
                let g (n) = bogusTwo
                """), souther.compiler.meta.ModulePath.EMPTY);
        ACompiledModel.refusedWith(List.of("E1023", "E1023"), c);

        Map<SourceId, List<Located>> found = c.diagnostics();

        assertEquals(2, found.get(new SourceId("0")).size(),
                "two names denote nothing, so there are two things to say: " + found);
    }

    /**
     * The same mistake written at the same line and column of two files is two mistakes, told apart
     * by the file each position says it was read from.
     */
    @Test
    void oneCoordinateInTwoFilesIsTwoReports() {
        String same = """
                data N = { v: Int }
                behavior f : (n: N) -> Int
                let f (n) = bogus
                """;
        Compilation c = Compilation.ofSources(
                List.of("module a\n" + same, "module b\n" + same),
                souther.compiler.meta.ModulePath.EMPTY);
        ACompiledModel.refusedWith(List.of("E1023", "E1023"), c);

        Map<SourceId, List<Located>> found = c.diagnostics();

        assertEquals(1, found.get(new SourceId("0")).size(), "a's is said on a: " + found);
        assertEquals(1, found.get(new SourceId("1")).size(), "b's is said on b: " + found);
    }
}
