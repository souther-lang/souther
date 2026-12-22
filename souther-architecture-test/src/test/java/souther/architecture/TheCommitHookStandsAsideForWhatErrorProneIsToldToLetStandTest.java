package souther.architecture;

import com.google.errorprone.BugPattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import souther.architecture.TheCommitHook.Filed;
import souther.test.ClosedWorldContract;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every rule of the pre-commit hook, held against the Error Prone check it is named for where the source
 * suppresses that check.
 *
 * <p>A rule that does not know a suppression stops a commit CI accepts, and knowing it is not the
 * business of one rule: the names a check answers to are read off the check, and each is written
 * every way an annotation can be. The rules are the ones {@code config/checkstyle.xml} holds, so a
 * rule added there with nothing said of it here is found.
 */
@ClosedWorldContract
class TheCommitHookStandsAsideForWhatErrorProneIsToldToLetStandTest {

    /** A rule of the hook, by the check it is named for, and a member of a class both refuse. */
    private record Named(String check, String refused) {

        /** Every name a suppression of the check may give it. */
        List<String> names() throws ClassNotFoundException {
            BugPattern pattern = Class.forName("com.google.errorprone.bugpatterns." + check, false,
                    BugPattern.class.getClassLoader()).getAnnotation(BugPattern.class);
            List<String> out = new ArrayList<>(List.of(check, "all"));
            out.addAll(List.of(pattern.altNames()));
            return List.copyOf(out);
        }
    }

    private static final List<Named> OF_A_DECLARATION = List.of(
            new Named("UnusedVariable", "void f() { int foo = 1; }"),
            new Named("OperatorPrecedence",
                    "boolean f(boolean x, boolean y, boolean z) { return x || y && z; }"));

    /** The rules that ask about a file and not about a declaration, where no annotation reaches. */
    private static final List<String> OF_A_WHOLE_FILE = List.of("RemoveUnusedImports");

    @Test
    void everyRuleTheHookRunsIsOneOfThese() throws Exception {
        List<String> said = new ArrayList<>(OF_A_WHOLE_FILE);
        OF_A_DECLARATION.forEach(each -> said.add(each.check()));
        assertEquals(new TreeSet<>(TheCommitHook.rules()), new TreeSet<>(said));
    }

    private static List<Filed> casesOf(Named each) throws ClassNotFoundException {
        String name = each.check();
        List<Filed> out = new ArrayList<>();
        out.add(Filed.refusedByBoth("no suppression", each.refused()));
        out.add(Filed.refusedByBoth("a suppression of something else",
                "@SuppressWarnings(\"rawtypes\") " + each.refused()));
        for (String known : each.names()) {
            out.add(Filed.acceptedByBoth("a suppression of " + known,
                    "@SuppressWarnings(\"" + known + "\") " + each.refused()));
        }
        out.add(Filed.acceptedByBoth("a suppression written with its package",
                "@java.lang.SuppressWarnings(\"" + name + "\") " + each.refused()));
        out.add(Filed.acceptedByBoth("a suppression among others",
                "@SuppressWarnings(value = {\"rawtypes\", \"" + name + "\"}) " + each.refused()));
        out.add(Filed.acceptedByBoth("a suppression by a constant",
                "static final String QUIET = \"" + name + "\";\n    @SuppressWarnings(QUIET) "
                        + each.refused()));
        out.add(Filed.acceptedByBoth("a suppression by a sum",
                "@SuppressWarnings(\"" + name.substring(0, 3) + "\" + \"" + name.substring(3) + "\") "
                        + each.refused()));
        out.add(Filed.acceptedByBoth("a suppression by a text block",
                "@SuppressWarnings(\"\"\"\n            " + name + "\"\"\") " + each.refused()));
        out.add(Filed.acceptedByBoth("a suppression by an escape",
                "@SuppressWarnings(\"\\" + "%03o".formatted((int) name.charAt(0)) + name.substring(1)
                        + "\") " + each.refused()));
        out.add(Filed.acceptedByBoth("a suppression on the class around it",
                "@SuppressWarnings(\"" + name + "\") static class Quiet { " + each.refused() + " }"));
        return out;
    }

    @Test
    void aRuleStandsAsideWhereverItsCheckIsSuppressed(@TempDir Path dir) throws Exception {
        List<String> wrong = new ArrayList<>();
        for (Named each : OF_A_DECLARATION) {
            Path scratch = Files.createDirectory(dir.resolve(each.check()));
            TheCommitHook.disagreements(scratch, each.check(), casesOf(each), (i, members) -> """
                    class Fixture%d {
                        %s
                    }
                    """.formatted(i, members)).forEach(said -> wrong.add(each.check() + ": " + said));
        }
        assertEquals(List.of(), wrong);
    }
}
