package souther.architecture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import souther.architecture.TheCommitHook.Filed;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static souther.architecture.TheCommitHook.Filed.acceptedByBoth;
import static souther.architecture.TheCommitHook.Filed.hookStandsAside;
import static souther.architecture.TheCommitHook.Filed.refusedByBoth;

/**
 * What the pre-commit hook says about an import nothing uses, held against what Error Prone's
 * RemoveUnusedImports says of the same source ({@link TheCommitHook}).
 *
 * <p>The hook refuses an import whose name is written nowhere else, which nothing can be using. A
 * name written again as something else is left to CI.
 */
class TheCommitHookRefusesAnImportOnlyWhereErrorProneDoesTest {

    private static final List<Filed> CASES = List.of(
            refusedByBoth("a class nothing names", "import java.util.List;\nclass Fixture { }"),
            refusedByBoth("a method nothing names", "import static java.util.List.of;\nclass Fixture { }"),
            refusedByBoth("a class only an ordinary comment names",
                    "import java.util.List;\n// a List\n/* a List */\nclass Fixture { }"),
            refusedByBoth("an import the class below suppresses",
                    "import java.util.List;\n@SuppressWarnings(\"RemoveUnusedImports\") class Fixture { }"),
            hookStandsAside("a class whose name is a field's",
                    "import java.util.List;\nclass Fixture { int List; }"),
            hookStandsAside("a class documentation writes as code",
                    "import java.util.List;\n/** Of a {@code List}. */\nclass Fixture { }"),

            acceptedByBoth("a class that is named", "import java.util.List;\nclass Fixture { List<String> held; }"),
            acceptedByBoth("a method that is named",
                    "import static java.util.List.of;\nclass Fixture { Object held = of(); }"),
            acceptedByBoth("every class of a package", "import java.util.*;\nclass Fixture { List<String> held; }"),
            acceptedByBoth("a class documentation links to",
                    "import java.util.List;\n/** Of a {@link List#size()}. */\nclass Fixture { }"),
            acceptedByBoth("a class documentation says to see",
                    "import java.util.List;\n/** @see List */\nclass Fixture { }"),
            acceptedByBoth("a class Markdown documentation links to",
                    "import java.util.List;\n/// Of a [List].\nclass Fixture { }"),
            acceptedByBoth("a class documentation links to after what is not HTML",
                    "import java.util.List;\n/** Of a Map<String, T> and </b> {@link List}. */\nclass Fixture { }"),
            acceptedByBoth("a class named with an escape",
                    "import java.util.List;\nclass Fixture { \\u004cist<String> held; }"),
            acceptedByBoth("a class documentation names with an escape",
                    "import java.util.List;\n/** Of a {@link \\u004cist}. */\nclass Fixture { }"),
            hookStandsAside("a file the hook's parser cannot read",
                    "import java.util.List;\nclass Fixture \\u007b }"),
            acceptedByBoth("an exception documentation says is thrown",
                    "import java.io.IOException;\nclass Fixture { /** @throws IOException never */ void f() { } }"));

    @Test
    void theHookStandsToErrorProneAsEachCaseSays(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), TheCommitHook.disagreements(dir, "RemoveUnusedImports", CASES,
                (i, source) -> source.replace("Fixture", "Fixture" + i)));
    }
}
