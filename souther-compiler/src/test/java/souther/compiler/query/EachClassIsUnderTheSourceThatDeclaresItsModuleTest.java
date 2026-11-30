package souther.compiler.query;

import org.junit.jupiter.api.Test;
import souther.compiler.CompilationSources;
import souther.compiler.Compiler;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.meta.ModulePath;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
        assertEquals(Set.of("b.Accepted", "b.$Module"), topLevel(byOwner.get("b.sou").keySet()));
        assertTrue(byOwner.get("t.sou").keySet().containsAll(Set.of("t.Out", "t.$Module")),
                byOwner.get("t.sou").keySet()::toString);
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

    /** The classes a type is written as besides itself are the generator's to choose. */
    private static Set<String> topLevel(Set<String> names) {
        Set<String> top = new HashSet<>();
        for (String name : names) {
            if (!name.contains("$") || name.endsWith(".$Module")) {
                top.add(name);
            }
        }
        return top;
    }
}
