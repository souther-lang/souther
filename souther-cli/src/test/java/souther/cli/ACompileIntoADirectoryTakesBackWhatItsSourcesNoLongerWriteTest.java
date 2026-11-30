package souther.cli;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.cli.CliProcess.Ran;
import souther.compiler.jvm.WrittenClasses;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code compile -d} replaces what the sources on its line wrote into the directory, and leaves what
 * other sources and other tools wrote there.
 */
class ACompileIntoADirectoryTakesBackWhatItsSourcesNoLongerWriteTest {

    @Test
    void aTypeGoneFromTheSourceHasItsClassTakenBack(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Accepted = Int\n\ndata Rejected = Int\n");
        compiled(dir, "m.sou", "-d", "out");
        assertTrue(Files.exists(dir.resolve("out/m/Rejected.class")));

        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Accepted = Int\n");
        Ran ran = compiled(dir, "m.sou", "-d", "out");

        assertFalse(Files.exists(dir.resolve("out/m/Rejected.class")));
        assertTrue(Files.exists(dir.resolve("out/m/Accepted.class")));
        assertTrue(ran.out().lines().anyMatch(
                line -> line.startsWith("removed ") && line.endsWith("Rejected.class")), ran.out());
    }

    @Test
    void aRenamedModuleIsNoLongerOneADownstreamCompileCanImport(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("lib.sou"), "module old exposing ( Amount )\n\ndata Amount = Int\n");
        Files.writeString(dir.resolve("app.sou"),
                "module app\n\nimport old ( Amount )\n\ndata Order = { amount: Amount }\n");
        compiled(dir, "lib.sou", "-d", "lib");
        compiled(dir, "app.sou", "-cp", "lib", "-d", "app");

        Files.writeString(dir.resolve("lib.sou"), "module renamed exposing ( Amount )\n\ndata Amount = Int\n");
        compiled(dir, "lib.sou", "-d", "lib");

        assertFalse(Files.exists(dir.resolve("lib/old")), "the old module's classes, $Module among them");
        Ran downstream = CliInProcess.run(dir, Map.of(), "compile", "app.sou", "-cp", "lib", "-d", "app");
        assertNotEquals(0, downstream.code(), downstream.out() + downstream.err());
    }

    /**
     * The directory is on the class path as well: the module this compile renames away is not one
     * another source of it may import, since the compile is about to take it back.
     */
    @Test
    void aModuleThisCompileReplacesIsNotOneItsOtherSourcesMayImport(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("lib.sou"), "module old exposing ( Amount )\n\ndata Amount = Int\n");
        compiled(dir, "lib.sou", "-d", "out");
        Files.writeString(dir.resolve("lib.sou"), "module renamed exposing ( Amount )\n\ndata Amount = Int\n");
        Files.writeString(dir.resolve("app.sou"),
                "module app\n\nimport old ( Amount )\n\ndata Order = { amount: Amount }\n");

        Ran ran = CliInProcess.run(dir, Map.of(), "compile", "lib.sou", "app.sou", "-cp", "out",
                "-d", "out");

        assertEquals(1, ran.code(), ran.out() + ran.err());
        assertTrue(Files.exists(dir.resolve("out/old/$Module.class")), "a refused compile changes nothing");
    }

    /** The other half: a module another source wrote into the directory is still one to import. */
    @Test
    void aModuleAnotherSourceWroteIntoTheDirectoryIsStillOneToImport(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("lib.sou"), "module lib exposing ( Amount )\n\ndata Amount = Int\n");
        Files.writeString(dir.resolve("app.sou"),
                "module app\n\nimport lib ( Amount )\n\ndata Order = { amount: Amount }\n");
        compiled(dir, "lib.sou", "-d", "out");

        compiled(dir, "app.sou", "-cp", "out", "-d", "out");

        assertTrue(Files.exists(dir.resolve("out/lib/$Module.class")));
        assertTrue(Files.exists(dir.resolve("out/app/Order.class")));
    }

    @Test
    void twoSourcesCompiledOneAfterTheOtherIntoOneDirectoryAreBothKept(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("a.sou"), "module a\n\ndata A = Int\n");
        Files.writeString(dir.resolve("b.sou"), "module b\n\ndata B = Int\n");

        compiled(dir, "a.sou", "-d", "out");
        Ran second = compiled(dir, "b.sou", "-d", "out");

        assertFalse(second.out().contains("removed"), second.out());
        assertTrue(Files.exists(dir.resolve("out/a/A.class")));
        assertTrue(Files.exists(dir.resolve("out/b/B.class")));
    }

    @Test
    void theSameSourcesInAnotherOrderOrSpelledAnotherWayAreTheSameOwners(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("a.sou"), "module a\n\ndata A = Int\n");
        Files.writeString(dir.resolve("b.sou"), "module b\n\ndata B = Int\n");
        compiled(dir, "a.sou", "b.sou", "-d", "out");
        String record = Files.readString(dir.resolve("out/" + Main.RECORD));

        Ran again = compiled(dir, dir.resolve("b.sou").toString(), "./a.sou", "-d", "out");

        assertFalse(again.out().contains("removed"), again.out());
        assertEquals(record, Files.readString(dir.resolve("out/" + Main.RECORD)));
    }

    @Test
    void aSourceWhosePathHasSpacesAndOtherScriptsIsTheSameOwnerTheNextTime(@TempDir Path dir)
            throws IOException {
        Path folder = Files.createDirectories(dir.resolve("my sources/金額"));
        Files.writeString(folder.resolve("お金.sou"), "module m\n\ndata Gone = Int\n");
        compiled(dir, "my sources/金額/お金.sou", "-d", "out");

        Files.writeString(folder.resolve("お金.sou"), "module m\n\ndata Kept = Int\n");
        compiled(dir, dir.resolve("my sources/金額/お金.sou").toString(), "-d", "out");

        assertFalse(Files.exists(dir.resolve("out/m/Gone.class")));
        assertTrue(Files.exists(dir.resolve("out/m/Kept.class")));
    }

    @Test
    void aCompileTheWarningsRefuseLeavesTheClassesAndTheRecordAsTheyWere(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Gone = Int\n");
        compiled(dir, "m.sou", "-d", "out");
        byte[] record = Files.readAllBytes(dir.resolve("out/" + Main.RECORD));

        Files.writeString(dir.resolve("m.sou"), """
                module m

                data Eaches = Int
                    invariant value >= 0

                behavior wrap : (n: Int) -> Eaches
                    constructs Eaches
                let wrap (n) = {
                    let m = n
                    Eaches(m)
                }
                """);
        Ran refused = CliInProcess.run(dir, Map.of(), "compile", "--warnings", "error", "m.sou", "-d", "out");

        assertNotEquals(0, refused.code(), refused.out() + refused.err());
        assertTrue(Files.exists(dir.resolve("out/m/Gone.class")));
        assertArrayEquals(record, Files.readAllBytes(dir.resolve("out/" + Main.RECORD)));
    }

    @Test
    void aSourceOfExamplesOwnsNoClassButASourceThatBecomesOneHasWhatItWroteTakenBack(
            @TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("t.sou"), """
                module t
                data Out = { v: Int }
                behavior f : (s: String) -> Out
                    constructs Out
                let f (s) = Out { v = 1 }
                """);
        Files.writeString(dir.resolve("a.sou"), "module a\n\ndata A = Int\n");
        compiled(dir, "t.sou", "a.sou", "-d", "out");

        Files.writeString(dir.resolve("a.sou"), """
                examples for t
                example f
                    | "one" : ("a") -> Out { v = 1 }
                """);
        compiled(dir, "t.sou", "a.sou", "-d", "out");

        assertFalse(Files.exists(dir.resolve("out/a")), "what a.sou declared before is taken back");
        assertTrue(Files.exists(dir.resolve("out/t/Out.class")));
        String owner = WrittenClasses.ownerOf(WrittenClasses.sourceFileOf(dir.resolve("a.sou")));
        assertFalse(Files.readString(dir.resolve("out/" + Main.RECORD)).contains(owner),
                "a source of examples is recorded as writing nothing");
    }

    @Test
    void aClassThatCannotBeDeletedFailsTheCompile(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("lib.sou"), "module old\n\ndata Amount = Int\n");
        compiled(dir, "lib.sou", "-d", "out");
        Path old = dir.resolve("out/old");
        Assumptions.assumeTrue(old.getFileSystem().supportedFileAttributeViews().contains("posix"),
                "permissions here are not POSIX ones");
        Files.setPosixFilePermissions(old, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            Assumptions.assumeFalse(Files.isWritable(old), "a directory nobody may write is writable here");
            Files.writeString(dir.resolve("lib.sou"), "module renamed\n\ndata Amount = Int\n");
            Ran ran = CliInProcess.run(dir, Map.of(), "compile", "lib.sou", "-d", "out");

            assertNotEquals(0, ran.code(), "the directory still holds the old module: " + ran.out());
            assertTrue(Files.exists(old.resolve("$Module.class")));
        } finally {
            Files.setPosixFilePermissions(old, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    @Test
    void aCompileThatFailsLeavesTheClassesAndTheRecordAsTheyWere(@TempDir Path dir)
            throws IOException {
        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Gone = Int\n");
        compiled(dir, "m.sou", "-d", "out");
        byte[] record = Files.readAllBytes(dir.resolve("out/" + Main.RECORD));

        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Kept = Missing\n");
        Ran failed = CliInProcess.run(dir, Map.of(), "compile", "m.sou", "-d", "out");

        assertEquals(1, failed.code(), failed.out() + failed.err());
        assertTrue(Files.exists(dir.resolve("out/m/Gone.class")));
        assertArrayEquals(record, Files.readAllBytes(dir.resolve("out/" + Main.RECORD)));
    }

    @Test
    void aDirectoryNamedThroughALinkIsTheDirectoryItLinksTo(@TempDir Path dir) throws IOException {
        Path real = Files.createDirectories(dir.resolve("real"));
        try {
            Files.createSymbolicLink(dir.resolve("out"), real);
        } catch (UnsupportedOperationException | IOException e) {
            Assumptions.assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Gone = Int\n");
        compiled(dir, "m.sou", "-d", "out");

        Files.writeString(dir.resolve("m.sou"), "module m\n\ndata Kept = Int\n");
        compiled(dir, "m.sou", "-d", "out");

        assertFalse(Files.exists(real.resolve("m/Gone.class")));
        assertTrue(Files.exists(real.resolve(Main.RECORD)));
    }

    @Test
    void aCompileOfNoSourcesWritesNothing(@TempDir Path dir) {
        Ran ran = CliInProcess.run(dir, Map.of(), "compile", "-d", "out");

        assertEquals(2, ran.code());
        assertFalse(Files.exists(dir.resolve("out")));
    }

    private static Ran compiled(Path dir, String... args) {
        String[] line = new String[args.length + 1];
        line[0] = "compile";
        System.arraycopy(args, 0, line, 1, args.length);
        Ran ran = CliInProcess.run(dir, Map.of(), line);
        assertEquals(0, ran.code(), () -> ran.out() + ran.err());
        return ran;
    }
}
