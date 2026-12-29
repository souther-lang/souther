package souther.compiler.diag;

import souther.compiler.Compiler;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The hint about a {@code depends on} entry names the dependency it is about, with every placeholder
 * of its own filled in. */
class DiagnosticHintArgsTest {

    private static String render(String src) {
        CompileException e = assertThrows(CompileException.class, () -> Compiler.compile(src));
        return new HumanRenderer(false).render(e.diagnostic(), null, Locale.ENGLISH);
    }

    private static void assertNoPlaceholder(String rendered) {
        for (int i = 0; i < 4; i++) {
            assertFalse(rendered.contains("{" + i + "}"),
                    "unsubstituted placeholder {" + i + "} in:\n" + rendered);
        }
    }

    @Test
    void aMissingRequiresHintNamesTheDependency() {
        String rendered = render("""
                module demo
                data Id = String
                data Row = { id: Id }
                behavior load : (id: Id) -> Row constructs Row
                behavior run : (id: Id) -> Row

                let run (id) = load(id)
                """);
        assertNoPlaceholder(rendered);
        assertTrue(rendered.contains("depends on load"), rendered);
    }

    @Test
    void anUnusedRequiresHintNamesTheDependency() {
        String rendered = render("""
                module demo
                data Id = String
                data Row = { id: Id }
                behavior load : (id: Id) -> Row constructs Row
                behavior run : (id: Id) -> Row
                    constructs Row
                    depends on load

                let run (id, load) = Row { id = id }
                """);
        assertNoPlaceholder(rendered);
        assertTrue(rendered.contains("`load`"), rendered);
    }
}
