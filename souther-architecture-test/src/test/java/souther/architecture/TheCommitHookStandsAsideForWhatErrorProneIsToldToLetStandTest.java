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
 * Every rule of the pre-commit hook, held against the Error Prone check it mirrors where the source
 * suppresses that check.
 *
 * <p>A rule that does not know a suppression stops a commit CI accepts, and knowing it is not the
 * business of one rule: the names a check answers to are read off the check, and each is written
 * every way an annotation can be. The rules are the ones {@code config/checkstyle.xml} holds, so a
 * rule added there with nothing said of it here is found.
 */
@ClosedWorldContract
class TheCommitHookStandsAsideForWhatErrorProneIsToldToLetStandTest {

    /** A rule of the hook, the check it mirrors, and a member of a class both refuse. */
    private record Mirrored(String rule, String check, String refused) {

        String name() {
            return check.substring(check.lastIndexOf('.') + 1);
        }

        /** Every name a suppression of the check may give it. */
        List<String> names() throws ClassNotFoundException {
            BugPattern pattern = Class.forName("com.google.errorprone.bugpatterns." + check, false,
                    BugPattern.class.getClassLoader()).getAnnotation(BugPattern.class);
            List<String> out = new ArrayList<>(List.of(name(), "all"));
            out.addAll(List.of(pattern.altNames()));
            return List.copyOf(out);
        }
    }

    private static final List<Mirrored> MIRRORED = List.of(
            new Mirrored("UnusedLocalVariable", "UnusedVariable", "void f() { int foo = 1; }"),
            new Mirrored("EqualsHashCode", "EqualsHashCode",
                    "static class In { @Override public boolean equals(Object o) { return true; } }"),
            new Mirrored("FallThrough", "FallThrough",
                    "int f(int x) { switch (x) { case 1: x++; case 2: x--; break; default: } return x; }"),
            new Mirrored("ArrayTypeStyle", "MixedArrayDimensions", "int f()[] { return null; }"),
            new Mirrored("StringCaseLocaleUsage", "StringCaseLocaleUsage",
                    "String f(String s) { return s.toLowerCase(); }"),
            new Mirrored("NonApiType", "NonApiType", "ArrayList<String> f() { return null; }"),
            new Mirrored("OperatorPrecedence", "OperatorPrecedence",
                    "boolean f(boolean x, boolean y, boolean z) { return x || y && z; }"),
            new Mirrored("JavaTimeDefaultTimeZone", "time.JavaTimeDefaultTimeZone",
                    "Object f() { return LocalDate.now(); }"));

    /** The rules that ask about a file and not about a declaration, where no annotation reaches. */
    private static final List<String> OF_A_WHOLE_FILE = List.of("UnusedImports");

    @Test
    void everyRuleTheHookRunsIsOneOfThese() throws Exception {
        List<String> said = new ArrayList<>(OF_A_WHOLE_FILE);
        MIRRORED.forEach(each -> said.add(each.rule()));
        assertEquals(new TreeSet<>(TheCommitHook.rules()), new TreeSet<>(said));
    }

    private static List<Filed> casesOf(Mirrored each) throws ClassNotFoundException {
        String name = each.name();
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
        for (Mirrored each : MIRRORED) {
            Path scratch = Files.createDirectory(dir.resolve(each.rule()));
            TheCommitHook.disagreements(scratch, each.name(), each.rule(), casesOf(each), (i, members) -> """
                    import java.time.LocalDate;
                    import java.util.ArrayList;

                    class Fixture%d {
                        %s
                    }
                    """.formatted(i, members)).forEach(said -> wrong.add(each.rule() + ": " + said));
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void anUnusedImportIsRefusedWhateverTheClassBelowItSuppresses(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), TheCommitHook.disagreements(dir, "RemoveUnusedImports", "UnusedImports",
                List.of(Filed.refusedByBoth("an import nothing reads", "import java.util.List;\n%sclass Fixture { }"),
                        Filed.acceptedByBoth("an import only documentation reads",
                                "import java.util.List;\n/** Of a {@link List}. */\n%sclass Fixture { }")),
                (i, source) -> source.formatted("@SuppressWarnings(\"RemoveUnusedImports\") ")
                        .replace("Fixture", "Fixture" + i)));
    }
}
