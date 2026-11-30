package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.CompilationSources;
import souther.compiler.Compiler;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.meta.ModulePath;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a compilation generated, under the source each class came from: what a writer that takes back
 * a source's classes reads, and the same classes the flat answer holds.
 */
class EachClassIsUnderTheSourceThatDeclaresItsModuleTest {

    private static final String TARGET = """
            module t
            data Out = { v: Int }
            behavior f : (s: String) -> Out
                constructs Out
            let f (s) = Out { v = 1 }
            """;

    private static final String ROWS = """
            examples for t
            example f
                | "one" : ("a") -> Out { v = 1 }
            """;

    @Test
    void eachSourceHoldsTheClassesOfTheModuleItDeclaresAndTogetherTheyAreEveryClass() {
        Compilation compilation = Compiler.compiled(CompilationSources.modules(List.of(
                "module b\n\ndata Accepted = Int\n", ROWS, TARGET)), ModulePath.EMPTY,
                new ArrayList<>());

        Map<String, Map<String, ClassFileImage>> byOwner =
                compilation.classesByOwner(List.of("b.sou", "rows.sou", "t.sou"));

        assertEquals(Set.of("b.sou", "t.sou"), byOwner.keySet(), "a source of rows owns no class");
        for (String module : List.of("b", "t")) {
            assertTrue(byOwner.get(module + ".sou").containsKey(moduleClassOf(module)),
                    () -> module + "'s declarations are under the source that declares it");
        }
        assertTrue(byOwner.get("b.sou").keySet().stream().noneMatch(name -> name.startsWith("t.")));
        Map<String, ClassFileImage> together = new HashMap<>();
        byOwner.values().forEach(together::putAll);
        assertEquals(compilation.classes(), together);
    }

    @Test
    void aNameIsAskedForEverySource() {
        Compilation compilation = Compilation.ofSources(List.of("module b\n"), ModulePath.EMPTY);

        assertThrows(IllegalArgumentException.class,
                () -> compilation.classesByOwner(List.of("b.sou", "extra.sou")));
    }

    @Test
    void aNameGivenToTwoSourcesIsRefused() {
        Compilation compilation = Compilation.ofSources(List.of("module a\n", "module b\n"),
                ModulePath.EMPTY);

        assertThrows(IllegalArgumentException.class,
                () -> compilation.classesByOwner(List.of("same.sou", "same.sou")));
    }

    /** The class a module's declarations are written to, as the ABI names it. */
    private static String moduleClassOf(String module) {
        return SoutherJvmAbi.nameOf(new GeneratedClass.ModuleDeclarations(module)).binaryName();
    }
}
