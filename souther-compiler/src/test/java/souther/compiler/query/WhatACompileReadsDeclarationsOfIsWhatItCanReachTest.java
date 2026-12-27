package souther.compiler.query;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.DefaultStdlib;
import souther.compiler.Compiler;
import souther.compiler.meta.Agreement;
import souther.compiler.meta.DeclarationAgreement;
import souther.compiler.meta.PublishedClasses;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.meta.ModulePath;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * The declarations a run holds an answer's own against are every module it can reach, not only the
 * ones this compilation built.
 *
 * <p>A model's own module is compiled here; a module it imports may have arrived compiled, and is
 * read off the path. Both are declarations a value crossing into an answer is read by, and a reader
 * that had only the first would find nothing for the second — on the side that is not in question.
 * What would then be reported is that the answer's classes cannot be read, of two builds that agree
 * about everything and one imported module neither of them has anything to do with.
 */
class WhatACompileReadsDeclarationsOfIsWhatItCanReachTest {

    private static final String SHARED = """
            module example.shared exposing ( Title )

            data Title = String
                invariant String.length(value) > 0
            """;

    private static final String ROOT = """
            module example.root
            import example.shared ( Title )

            data Todo = { title: Title, done: Bool }

            behavior rename : (t: Todo, to: Title) -> Todo
                constructs Todo

            let rename (t, to) = Todo { title = to, done = t.done }
            """;

    /**
     * Two builds importing one compiled module agree.
     *
     * <p>Holding a run's declarations against an answer's reads the module compiled here and the
     * one that arrived from a jar, and either of them missing is answered as unreadable.
     */
    @Test
    void twoBuildsImportingOneCompiledModuleAgree() {
        Map<String, ClassFileImage> onThePath = Compiler.compile(SHARED);

        Agreement held = DeclarationAgreement.of("example.root", "rename",
                declarationsOf(ROOT, onThePath), declarationsOf(ROOT, onThePath), DefaultStdlib.get());

        assertInstanceOf(Agreement.Agree.class, held,
                "nothing a crossing depends on differs, and the imported module is read on both sides");
    }

    /** What a compile of {@code source} against {@code path} can read declarations of. */
    private static PublishedClasses declarationsOf(String source, Map<String, ClassFileImage> path) {
        Compilation compiled = Compilation.ofSources(List.of(source), ModulePath.of(path));
        compiled.db().ask(new Output.All());
        PublishedClasses read = Output.declarationsRead(compiled.db());
        ACompiledModel.compiles(compiled);
        return read;
    }
}
