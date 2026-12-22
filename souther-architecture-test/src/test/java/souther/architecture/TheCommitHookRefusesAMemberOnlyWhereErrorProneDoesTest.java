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
 * What the pre-commit hook says about an equality with no hash, a case that runs into the next, an
 * array written after the name and a case fold with no locale, each held against what the Error
 * Prone check it mirrors says of the same source ({@link TheCommitHook}).
 *
 * <p>Each case is the members of a class. The hook may refuse less than Error Prone, and where it
 * does the case says so; it may not refuse more.
 */
class TheCommitHookRefusesAMemberOnlyWhereErrorProneDoesTest {

    private static List<String> disagreements(Path dir, String check, String rule, List<Filed> cases)
            throws Exception {
        return TheCommitHook.disagreements(dir, check, rule, cases,
                (i, members) -> "class Fixture" + i + " {\n    " + members + "\n}\n");
    }

    private static final String EQUALS = "@Override public boolean equals(Object o) { return this == o; }";
    private static final String HASH = "@Override public int hashCode() { return 1; }";

    @Test
    void anEqualityOrAHashOnItsOwn(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), disagreements(dir, "EqualsHashCode", "EqualsHashCode", List.of(
                refusedByBoth("an equality with no hash", "static class In { " + EQUALS + " }"),
                refusedByBoth("a hash with no equality", "static class In { " + HASH + " }"),
                refusedByBoth("a hash in a class nested in a record",
                        "record Held(int a) { static class In { " + HASH + " } }"),
                acceptedByBoth("both", "static class In { " + EQUALS + " " + HASH + " }"),
                acceptedByBoth("a record's hash", "record In(int a) { " + HASH + " }"),
                acceptedByBoth("a record's equality", "record In(int a) { " + EQUALS + " }"),
                acceptedByBoth("an equality where a superclass has the hash",
                        "static class Held { " + EQUALS + " " + HASH + " }\n"
                                + "    static class In extends Held { " + EQUALS + " }"),
                hookStandsAside("an equality where a superclass has none",
                        "static class Held { }\n    static class In extends Held { " + EQUALS + " }"),
                hookStandsAside("an equality of an anonymous class",
                        "Object f = new Object() { " + EQUALS + " };"),
                acceptedByBoth("an equality that is the superclass's",
                        "static class In { @Override public boolean equals(Object o) {"
                                + " return super.equals(o); } }"),
                acceptedByBoth("an equality that is another's",
                        "static class In { Object held; @Override public boolean equals(Object o) {"
                                + " return held.equals(o); } }"),
                acceptedByBoth("a hash that is the identity's",
                        "static class In { @Override public int hashCode() {"
                                + " return System.identityHashCode(this); } }"),
                acceptedByBoth("a hash that is refused",
                        "static class In { @Override public int hashCode() {"
                                + " throw new UnsupportedOperationException(); } }"),
                acceptedByBoth("an equality with an Object of the file's own",
                        "static class Object { }\n    static class In {"
                                + " public boolean equals(Object o) { return true; } }"))));
    }

    private static String running(String between) {
        return "int f(int x) { switch (x) { case 1: x++;\n" + between
                + "\n        case 2: x--; break; default: } return x; }";
    }

    @Test
    void aCaseThatRunsIntoTheNext(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), disagreements(dir, "FallThrough", "FallThrough", List.of(
                refusedByBoth("nothing said", running("")),
                refusedByBoth("something else said", running("// and on")),
                refusedByBoth("a spelling Error Prone does not read", running("// fall thru")),
                acceptedByBoth("said", running("// fall through")),
                acceptedByBoth("said with a capital", running("// Falls through")),
                acceptedByBoth("said in capitals", running("/* FALL-THROUGH */")),
                acceptedByBoth("a case that ends in a switch that returns every way",
                        "int f(int x) { switch (x) { case 1: switch (x) { case 3 -> { return 1; }"
                                + " default -> { return 2; } } case 2: x--; break; default: } return x; }"),
                acceptedByBoth("a case that never ends",
                        "int f(int x) { switch (x) { case 1: while (true) { x++; }"
                                + " case 2: x--; break; default: } return x; }"))));
    }

    @Test
    void anArrayWrittenAfterTheName(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), disagreements(dir, "MixedArrayDimensions", "ArrayTypeStyle", List.of(
                refusedByBoth("a field", "int x[];"),
                refusedByBoth("a parameter", "void f(int x[]) { }"),
                refusedByBoth("a result", "int f()[] { return null; }"),
                acceptedByBoth("the array before the name", "int[] f(int[] x) { return x; }"))));
    }

    @Test
    void aCaseFoldWithNoLocale(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), disagreements(dir, "StringCaseLocaleUsage", "StringCaseLocaleUsage", List.of(
                refusedByBoth("to lower case", "String f(String s) { return s.toLowerCase(); }"),
                refusedByBoth("to upper case", "String f(String s) { return s.toUpperCase(); }"),
                refusedByBoth("over two lines", "String f(String s) { return s.toLowerCase(\n    ); }"),
                acceptedByBoth("a locale given",
                        "String f(String s) { return s.toLowerCase(java.util.Locale.ROOT); }"),
                acceptedByBoth("a character's", "char f(char c) { return Character.toLowerCase(c); }"),
                acceptedByBoth("written in a string", "String f() { return \"s.toLowerCase()\"; }"),
                acceptedByBoth("written in a text block",
                        "String f() { return \"\"\"\n        s.toLowerCase()\n        \"\"\"; }"),
                acceptedByBoth("a method of the file's own",
                        "static class Own { Own toLowerCase() { return this; } }\n"
                                + "    Own f(Own o) { return o.toLowerCase(); }"))));
    }
}
