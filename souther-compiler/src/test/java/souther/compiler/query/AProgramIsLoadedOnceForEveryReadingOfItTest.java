package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.execute.jvm.JvmProgramImages;
import souther.compiler.meta.ModulePath;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Every reading of a module is of one loader, so its classes are defined once however many sources
 *  write rows about it. */
class AProgramIsLoadedOnceForEveryReadingOfItTest {

    @Test
    void twoReadingsOfAModuleAreOfOneLoader() {
        JvmProgramImages images = ACompiledModel.compiles(Compilation.ofSource(declaring("m"), "m")).jvmProgramImages();

        assertSame(images.evaluating("m").loader(), images.evaluating("m").loader());
        assertSame(images.compileTimeLoader("m"), images.compileTimeLoader("m"));
    }

    /** A module no source declares any more is let go of with everything known of it, whether its
     *  source went or came to declare another: declared again, it is a program loaded again. */
    @Test
    void aModuleNoSourceDeclaresIsLetGoOf() {
        for (Map<String, String> without : List.of(Map.<String, String>of(),
                Map.of("f.sou", declaring("other")))) {
            Compilation c = ACompiledModel.compiles(Compilation.ofDocuments(
                    Map.of("f.sou", declaring("m")), Set.of(), ModulePath.EMPTY));
            JvmProgramImages images = c.jvmProgramImages();
            ClassLoader evaluated = images.evaluating("m").loader();
            ClassLoader compileTime = images.compileTimeLoader("m");

            c.update(without, Set.of(), LocalDate.EPOCH);
            ACompiledModel.compiles(c);
            assertEquals(List.of(), c.db().everyAnswer().keySet().stream()
                    .filter(key -> "m".equals(key.module())).toList());

            c.update(Map.of("f.sou", declaring("m")), Set.of(), LocalDate.EPOCH);
            assertNotSame(evaluated, images.evaluating("m").loader());
            assertNotSame(compileTime, images.compileTimeLoader("m"));
        }
    }

    /** Rows still written for a module do not keep what was loaded of it once nothing declares it. */
    @Test
    void aModuleOnlyRowsAreWrittenForIsLetGoOf() {
        String rows = """
                examples for m
                example t
                    | "one" : (1) -> 1
                """;
        Compilation c = ACompiledModel.compiles(Compilation.ofDocuments(
                Map.of("f.sou", declaring("m"), "r.sou", rows), Set.of(), ModulePath.EMPTY));
        JvmProgramImages images = c.jvmProgramImages();
        ClassLoader evaluated = images.evaluating("m").loader();
        ClassLoader compileTime = images.compileTimeLoader("m");

        c.update(Map.of("r.sou", rows), Set.of(), LocalDate.EPOCH);
        c.update(Map.of("f.sou", declaring("m"), "r.sou", rows), Set.of(), LocalDate.EPOCH);

        assertNotSame(evaluated, images.evaluating("m").loader());
        assertNotSame(compileTime, images.compileTimeLoader("m"));
    }

    private static String declaring(String module) {
        return """
                module %s exposing ( t )
                behavior t : (n: Int) -> Int
                let t (n) = n
                """.formatted(module);
    }
}
