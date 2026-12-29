package souther.build.driver;

import souther.build.BuildDiagnostic;
import souther.build.BuildRequest;
import souther.build.BuildResult;
import souther.compiler.diag.Messages;
import souther.compiler.diag.msg.InvariantMessage.NothingKnownHereEstablishesTheInvariant;
import souther.test.OnItsOwnStack;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompilerBuildDriverTest {

    /**
     * A build tool calls from a thread whose stack it chose, and the compile is not held to it: it
     * runs on the stack the build states. Called here with a block of a hundred bindings, which is
     * within what a definition may hold and more than a 256k stack compiles.
     */
    @Test
    void aModuleCompilesWhateverStackTheCallerHas(@TempDir Path dir) throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        StringBuilder block = new StringBuilder(
                "module m exposing (f)\n\nbehavior f : (x: Int) -> Int\nlet f (x) = {\n    let a0 = x\n");
        for (int i = 1; i < 100; i++) {
            block.append("    let a").append(i).append(" = a").append(i - 1).append("\n");
        }
        Files.writeString(sources.resolve("m.sou"), block.append("    a99\n}\n").toString());
        BuildRequest request =
                new BuildRequest(List.of(sources), List.of(), dir.resolve("classes"), dir.resolve("state"), "en");

        BuildResult result = OnItsOwnStack.ask("a build tool's thread", 256 * 1024,
                () -> new CompilerBuildDriver().compile(request));

        assertTrue(result.succeeded(), () -> String.valueOf(result.diagnostics()));
    }

    /**
     * The stack is read as {@code -Xss} reads a size, and what is no size is refused: zero, which a
     * thread takes as leaving its stack to the JVM, and more bytes than a long holds.
     */
    @Test
    void aStatedStackIsASizeOfBytesOrIsRefused() {
        assertEquals(4L << 20, CompilerBuildDriver.stackBytes("4m"));
        assertEquals(512L << 10, CompilerBuildDriver.stackBytes("512K"));
        assertEquals(1L << 30, CompilerBuildDriver.stackBytes("1g"));
        assertEquals(65536L, CompilerBuildDriver.stackBytes("65536"));
        for (String no : List.of("", "m", "4x", "-4m", "0", "0k", "9007199254740992k",
                "99999999999999999999")) {
            assertThrows(IllegalStateException.class, () -> CompilerBuildDriver.stackBytes(no), no);
        }
    }

    /**
     * A class this compile no longer generates is a class the build must not keep. Renaming a module
     * leaves the old one's classes behind otherwise — its {@code $Module} among them, which is what
     * another project imports it by, so a build downstream would go on importing a module that no
     * longer exists.
     *
     * <p>The output directory cannot simply be emptied: on Maven it is where javac writes too. So
     * what this compile generated is recorded, and what it no longer generates is removed.
     */
    @Test
    void aModuleThatIsNoLongerGeneratedIsRemovedFromTheOutput(@TempDir Path dir) throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Path classes = dir.resolve("classes");
        Path state = dir.resolve("state");
        Files.writeString(sources.resolve("money.sou"), """
                module shared.money exposing ( Amount )
                data Amount = Int
                    invariant value >= 0
                """);
        compiled(sources, classes, state);
        Path handWritten = Files.createDirectories(classes.resolve("app")).resolve("Other.class");
        Files.writeString(handWritten, "not ours");

        Files.writeString(sources.resolve("money.sou"), """
                module shared.wallet exposing ( Amount )
                data Amount = Int
                    invariant value >= 0
                """);
        compiled(sources, classes, state);

        assertTrue(Files.exists(classes.resolve("shared/wallet/Amount.class")));
        assertFalse(Files.exists(classes.resolve("shared/money/Amount.class")));
        assertFalse(Files.exists(classes.resolve("shared/money/$Module.class")),
                "the declarations another project imports the old module by");
        assertFalse(Files.exists(classes.resolve("shared/money")),
                "and not an empty directory where it was");
        assertTrue(Files.exists(handWritten),
                "what this compile did not write is not this compile's to remove");
    }

    /** The output on the build's class path does not keep a module the build renames away importable. */
    @Test
    void aModuleTheBuildReplacesIsNotOneItsSourcesMayImportFromItsOutput(@TempDir Path dir)
            throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Path classes = dir.resolve("classes");
        Path state = dir.resolve("state");
        Files.writeString(sources.resolve("money.sou"),
                "module shared.money exposing ( Amount )\ndata Amount = Int\n");
        compiled(sources, classes, state);
        Files.writeString(sources.resolve("money.sou"),
                "module shared.wallet exposing ( Amount )\ndata Amount = Int\n");
        Files.writeString(sources.resolve("order.sou"),
                "module shop.order\nimport shared.money ( Amount )\ndata Order = { amount: Amount }\n");

        BuildResult result = new CompilerBuildDriver().compile(
                new BuildRequest(List.of(sources), List.of(classes), classes, state, "en"));

        assertFalse(result.succeeded(), "shop.order imports a module this build takes back");
        assertTrue(Files.exists(classes.resolve("shared/money/$Module.class")));
    }

    @Test
    void aClassThatCannotBeDeletedFailsTheBuild(@TempDir Path dir) throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Path classes = dir.resolve("classes");
        Path state = dir.resolve("state");
        Files.writeString(sources.resolve("money.sou"), "module shared.money\ndata Amount = Int\n");
        compiled(sources, classes, state);
        Path old = classes.resolve("shared/money");
        Assumptions.assumeTrue(
                old.getFileSystem().supportedFileAttributeViews().contains("posix"),
                "permissions here are not POSIX ones");
        Files.setPosixFilePermissions(old, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            Assumptions.assumeFalse(Files.isWritable(old), "a directory nobody may write is writable here");
            Files.writeString(sources.resolve("money.sou"), "module shared.wallet\ndata Amount = Int\n");

            assertThrows(UncheckedIOException.class, () -> new CompilerBuildDriver().compile(
                    new BuildRequest(List.of(sources), List.of(), classes, state, "en")));
            assertTrue(Files.exists(old.resolve("$Module.class")));
        } finally {
            Files.setPosixFilePermissions(old, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    @Test
    void aBuildWithNoSourcesLeftTakesBackEverythingItWrote(@TempDir Path dir) throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Path classes = dir.resolve("classes");
        Path state = dir.resolve("state");
        Files.writeString(sources.resolve("money.sou"),
                "module shared.money exposing ( Amount )\ndata Amount = Int\n");
        compiled(sources, classes, state);

        Files.delete(sources.resolve("money.sou"));
        compiled(sources, classes, state);

        assertFalse(Files.exists(classes.resolve("shared")));
    }

    @Test
    void aSourceThatIsALinkUnderTheSourceDirectoryIsRefusedRatherThanRead(@TempDir Path dir)
            throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Path elsewhere = Files.writeString(dir.resolve("secret.txt"), "not a source");
        linked(sources.resolve("secret.sou"), elsewhere);

        assertThrows(UncheckedIOException.class, () -> new CompilerBuildDriver().compile(
                new BuildRequest(List.of(sources), List.of(), dir.resolve("classes"), dir.resolve("state"), "en")));
    }

    private static void linked(Path link, Path target) throws IOException {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException e) {
            Assumptions.assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
    }

    private static void compiled(Path sources, Path classes, Path state) {
        BuildResult result = new CompilerBuildDriver().compile(
                new BuildRequest(List.of(sources), List.of(), classes, state, "en"));
        assertTrue(result.succeeded(), () -> String.valueOf(result.diagnostics()));
    }

    /**
     * What a header-less source leaves out is a name others can import, not the ability to import.
     * A build hands over a class path whatever its sources look like, and an import that names no
     * module among them resolves against it. The source is named after its file, as the command line
     * names the same file.
     */
    @Test
    void aLoneHeaderLessSourceStillImportsFromTheClassPath(@TempDir Path dir) throws IOException {
        Path library = Files.createDirectories(dir.resolve("lib").resolve("src"));
        Files.writeString(library.resolve("module.sou"), """
                module shared.money exposing ( Amount )
                data Amount = Int
                    invariant value >= 0
                """);
        Path libClasses = dir.resolve("lib").resolve("classes");
        compiled(library, libClasses, dir.resolve("lib").resolve("state"));
        Path sources = Files.createDirectories(dir.resolve("app").resolve("src"));
        Files.writeString(sources.resolve("orders.sou"), """
                import shared.money ( Amount )
                data Order = { total: Amount }
                """);
        Path classes = dir.resolve("app").resolve("classes");

        BuildResult result = new CompilerBuildDriver().compile(new BuildRequest(
                List.of(sources), List.of(libClasses), classes,
                dir.resolve("app").resolve("state"), "en"));

        assertTrue(result.succeeded(), () -> String.valueOf(result.diagnostics()));
        assertTrue(Files.exists(classes.resolve("orders/Order.class")),
                "named after its file, whatever it imports");
    }

    /** One unproven construction, on line 10. */
    private static final String UNPROVEN = """
            module demo

            data Eaches = Int
                invariant value >= 0

            behavior wrap : (n: Int) -> Eaches
                constructs Eaches
            let wrap (n) = {
                let m = n
                Eaches(m)
            }
            """;

    @Test
    void anUnprovenConstructionComesBackAsAWarningAndTheBuildGoesOn(@TempDir Path dir)
            throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Files.writeString(sources.resolve("demo.sou"), UNPROVEN);
        Path classes = dir.resolve("classes");

        BuildResult result = new CompilerBuildDriver()
                .compile(new BuildRequest(List.of(sources), List.of(), classes, dir.resolve("state"), "en"));

        assertTrue(result.succeeded(), () -> String.valueOf(result.diagnostics()));
        assertEquals(1, result.diagnostics().size(), () -> String.valueOf(result.diagnostics()));
        BuildDiagnostic warning = result.diagnostics().get(0);
        assertEquals(BuildDiagnostic.Severity.WARNING, warning.severity());
        assertTrue(warning.rendered().contains("E2011"), warning.rendered());
        assertTrue(warning.rendered().contains("demo.sou:10:5"),
                "the snippet carries the position, which is inside a file the build has no other "
                        + "way to point at: " + warning.rendered());
    }

    @Test
    void theRequestsLanguageIsTheLanguageTheDiagnosticIsWrittenIn(@TempDir Path dir)
            throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Files.writeString(sources.resolve("demo.sou"), UNPROVEN);

        BuildResult result = new CompilerBuildDriver().compile(
                new BuildRequest(List.of(sources), List.of(), dir.resolve("classes"), dir.resolve("state"), "ja"));

        String rendered = result.diagnostics().get(0).rendered();
        assertTrue(rendered.contains("(警告)"), rendered);
        String said = Messages.render(new NothingKnownHereEstablishesTheInvariant("Eaches"),
                Locale.JAPANESE);
        assertTrue(rendered.contains(said), rendered);
    }

    @Test
    void aCompileErrorComesBackRenderedRatherThanRaised(@TempDir Path dir) throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Files.writeString(sources.resolve("order.sou"), """
                module app.order
                import shared.money ( Amount )
                data Order = { total: Amount }
                """);

        BuildResult result = new CompilerBuildDriver().compile(
                new BuildRequest(List.of(sources), List.of(), dir.resolve("classes"), dir.resolve("state"), "en"));

        assertFalse(result.succeeded());
        List<BuildDiagnostic> errors = result.diagnostics().stream()
                .filter(d -> d.severity() == BuildDiagnostic.Severity.ERROR).toList();
        assertEquals(1, errors.size(), () -> String.valueOf(result.diagnostics()));
        assertTrue(errors.get(0).rendered().contains("shared.money"),
                () -> "the import that is wrong is named: " + errors.get(0).rendered());
    }
}
