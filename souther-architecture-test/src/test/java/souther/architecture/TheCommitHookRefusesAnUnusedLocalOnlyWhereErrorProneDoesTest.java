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
 * What the pre-commit hook says about a local that nothing reads, held against what Error Prone's
 * UnusedVariable says of the same source.
 *
 * <p>The hook refuses a local whose name its method writes nowhere else, which nothing can be
 * reading. Error Prone lets some of those stand, by name, by annotation, by the file or by what
 * introduces them, and each of those edges is a case here, held to what Error Prone gives when it is
 * run over it ({@link TheCommitHook}). A local that is written again and still not read is left to
 * CI.
 */
class TheCommitHookRefusesAnUnusedLocalOnlyWhereErrorProneDoesTest {

    /** Each case is the members of a class. */
    private static final List<Filed> CASES = List.of(
            // What nothing reads.
            refusedByBoth("a local that is never read",
                    "void f() { int foo = 1; }"),
            refusedByBoth("two of them", "void f() { int a = 1; int b = 2; }"),
            refusedByBoth("a variable of a for-each loop",
                    "void f(List<String> xs) { for (String y : xs) { } }"),
            hookStandsAside("a local that is only assigned",
                    "void f() { int w; w = 5; }"),
            refusedByBoth("a local in a lambda",
                    "void f() { Runnable r = () -> { int z = 2; }; r.run(); }"),
            refusedByBoth("a local in a method of a local class",
                    "void f() { class Loc { int g() { int z = 1; return 2; } } }"),
            refusedByBoth("a local that a for loop declares beside the one it uses",
                    "void f() { for (int i = 0, j = 1; i < 3; i++) { } }"),
            refusedByBoth("a binding that instanceof introduces",
                    "boolean f(Object o) { return o instanceof String s; }"),

            refusedByBoth("a local in an initializer", "{ int x = 1; }"),
            refusedByBoth("a local in an anonymous class", "Object f = new Object() { void g() { int x = 1; } };"),
            hookStandsAside("a local whose name is written as something else",
                    "int x; void f() { int x = 1; this.x = 2; }"),
            hookStandsAside("a local beside another of its name that is read",
                    "void f() { { int x = 1; } { int x = 2; System.out.println(x); } }"),

            // What is read.
            acceptedByBoth("a local read in a lambda",
                    "void f() { int q = 1; Runnable r = () -> System.out.println(q); r.run(); }"),
            acceptedByBoth("a binding read after the condition that introduced it",
                    "int f(Object o) { if (!(o instanceof String s)) { return 0; } return s.length(); }"),

            acceptedByBoth("a local read under an escape",
                    "int f() { int x = 1; return \\u0078; }"),

            // What Error Prone lets stand by its name.
            acceptedByBoth("a local named ignored",
                    "void f() { int ignored = 1; }"),
            acceptedByBoth("a local whose name begins with unused",
                    "void f() { int unusedThing = 1; }"),
            acceptedByBoth("a local whose name begins with unused in another case",
                    "void f() { int UNUSED = 1; int UnusedToo = 2; }"),
            acceptedByBoth("a local with no name",
                    "void f() { int _ = 1; }"),
            acceptedByBoth("a binding of instanceof named ignored",
                    "boolean f(Object o) { return o instanceof String ignored; }"),
            acceptedByBoth("a binding of instanceof whose name begins with unused",
                    "boolean f(Object o) { return o instanceof String unusedS; }"),
            acceptedByBoth("a binding of a switch case named ignored",
                    "int f(Opt o) { return switch (o) { case None ignored -> 1; case Some _ -> 2; }; }"),

            // What is read where it is written.
            acceptedByBoth("a local whose assignment is what is returned",
                    "int f() { int x; return x = 1; }"),
            acceptedByBoth("a local whose assignment is what is asked",
                    "void f() { boolean x; if (x = true) { } }"),

            // What Error Prone lets stand by its annotation.
            acceptedByBoth("a local marked to be kept",
                    "@interface Keep { }\n    void f() { @Keep int x = 0; }"),
            acceptedByBoth("a local that suppresses it",
                    "void f() { @SuppressWarnings(\"unused\") int x = 1; }"),

            // What Error Prone does not read.
            acceptedByBoth("a local in a file with a native method",
                    "native void n();\n    void f() { int x = 1; }"),
            acceptedByBoth("the resource of a try",
                    "void f() throws Exception { try (var r = new java.io.StringReader(\"\")) { } }"),
            acceptedByBoth("the parameter of a catch",
                    "void f() { try { } catch (RuntimeException e) { } }"),
            acceptedByBoth("a component of a record pattern in instanceof",
                    "boolean f(Opt o) { return o instanceof Some(String v); }"),
            acceptedByBoth("a component of a record pattern in a record pattern",
                    "boolean f(Holder h) { return h.o() instanceof Some(String v); }"),
            acceptedByBoth("a component of a record pattern that a condition introduces for the rest of the method",
                    "Optional<String> f(Holder h) {\n"
                            + "        if (h == null || !(h.o() instanceof Some(String in))) {\n"
                            + "            return Optional.empty();\n"
                            + "        }\n"
                            + "        return Optional.of(\"x\");\n"
                            + "    }"),
            acceptedByBoth("a binding of a switch case",
                    "int f(Opt o) { return switch (o) { case None n -> 1; case Some s -> 2; }; }"),
            acceptedByBoth("a component of a record pattern in a switch case",
                    "int f(Opt o) { return switch (o) { case None _ -> 1; case Some(String v) -> 2; }; }"));

    private static String inClass(String members) {
        return """
                final class Fixture {
                    sealed interface Opt permits None, Some { }
                    record None() implements Opt { }
                    record Some(String v) implements Opt { }
                    record Holder(Opt o) { }
                    %s
                }
                """.formatted(members);
    }

    @Test
    void theHookStandsToErrorProneAsEachCaseSays(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), TheCommitHook.disagreements(dir, "UnusedVariable", CASES, (i, members) -> "import java.util.*;\n\n"
                        + inClass(members).replace("Fixture", "Fixture" + i)));
    }
}
