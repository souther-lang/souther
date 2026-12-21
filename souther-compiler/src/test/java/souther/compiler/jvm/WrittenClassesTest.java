package souther.compiler.jvm;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import souther.compiler.io.ConfinedTree;
import souther.compiler.jvm.WrittenClasses.Outcome;
import souther.compiler.jvm.WrittenClasses.Scope;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A write replaces what its owners wrote, and takes back only what they wrote and is still theirs. */
class WrittenClassesTest {

    private static final String RECORD = ".souther-generated";

    @Test
    void aClassItsOwnerNoLongerWritesIsTakenBackWithTheDirectoriesItLeavesEmpty(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("old.Gone", cls("gone"), "kept.Kept", cls("kept"))), Set.of("a"));

        Outcome outcome = write(dir, Map.of("a", Map.of("kept.Kept", cls("kept"))), Set.of("a"));

        assertEquals(List.of(dir.resolve("old/Gone.class")), outcome.removed());
        assertFalse(Files.exists(dir.resolve("old")), "the package directory it emptied is gone");
        assertTrue(Files.exists(dir.resolve("kept/Kept.class")));
        assertEquals(List.of(line("kept/Kept.class", "a", "kept")), recorded(dir));
    }

    @Test
    void aWriteOfWhatWasWrittenBeforeLeavesTheRecordAsItIs(@TempDir Path dir) throws IOException {
        write(dir, Map.of("a", Map.of("p.A", cls("a"))), Set.of("a"));
        FileTime longAgo = FileTime.fromMillis(0);
        Files.setLastModifiedTime(dir.resolve(RECORD), longAgo);

        write(dir, Map.of("a", Map.of("p.A", cls("a"))), Set.of("a"));

        assertEquals(longAgo, Files.getLastModifiedTime(dir.resolve(RECORD)));
    }

    @Test
    void aCompileOfOneSourceLeavesWhatAnotherSourceWrote(@TempDir Path dir) throws IOException {
        write(dir, Map.of("a", Map.of("p.A", cls("a"))), Set.of("a"));

        Outcome outcome = write(dir, Map.of("b", Map.of("p.B", cls("b"))), Set.of("b"));

        assertEquals(List.of(), outcome.removed());
        assertTrue(Files.exists(dir.resolve("p/A.class")));
        assertTrue(Files.exists(dir.resolve("p/B.class")));
        assertEquals(List.of(line("p/A.class", "a", "a"), line("p/B.class", "b", "b")), recorded(dir));
    }

    @Test
    void aSourceInScopeThatNowWritesNothingHasEverythingItWroteTakenBack(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("p.A", cls("a"))), Set.of("a"));

        Outcome outcome = write(dir, Map.of(), Set.of("a"));

        assertEquals(List.of(dir.resolve("p/A.class")), outcome.removed());
        assertEquals(List.of(), recorded(dir));
    }

    @Test
    void aFileSomethingElseWroteOverIsKeptAndNoLongerRecorded(@TempDir Path dir) throws IOException {
        write(dir, Map.of("a", Map.of("p.Foo", cls("souther's"))), Set.of("a"));
        Files.writeString(dir.resolve("p/Foo.class"), "javac's");

        Outcome outcome = write(dir, Map.of(), Set.of("a"));

        assertEquals(List.of(), outcome.removed());
        assertEquals("javac's", Files.readString(dir.resolve("p/Foo.class")));
        assertEquals(List.of(), recorded(dir));
    }

    /** A class moves from one owner to another in a compile that speaks for both. */
    @Test
    void aPathThatMovesToAnotherOwnerInOneWriteIsRecordedUnderThatOwnerAlone(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("b", Map.of("p.Foo", cls("b's"))), Set.of("b"));

        write(dir, Map.of("a", Map.of("p.Foo", cls("a's")), "b", Map.of()), Set.of("a", "b"));

        assertEquals(List.of(line("p/Foo.class", "a", "a's")), recorded(dir));
        assertEquals("a's", Files.readString(dir.resolve("p/Foo.class")));
    }

    /**
     * A class is not written where the directory holds one that is not this compile's to replace:
     * one an owner outside the scope wrote, under this name or under one differing only in case
     * whether or not this disk keeps the two apart, and one no line of the record accounts for.
     * The write is refused before anything is changed.
     */
    @ParameterizedTest
    @CsvSource({
        // written before by b, on disk now, written now by a
        "p.Foo,  b's,     p.Foo",
        "p.Foo,  b's,     p.FOO",
        "p.Foo,  javac's, p.Foo",
    })
    void aClassThatIsNotThisCompilesToReplaceIsRefusedAndNothingIsChanged(
            String before, String onDisk, String now, @TempDir Path dir) throws IOException {
        write(dir, Map.of("b", Map.of(before, cls("b's"), "p.Kept", cls("kept"))), Set.of("b"));
        Files.writeString(dir.resolve("p/Foo.class"), onDisk);
        List<String> record = recorded(dir);

        assertThrows(IOException.class, () -> write(dir,
                Map.of("a", Map.of(now, cls("a's"), "p.Other", cls("other"))), Set.of("a")));

        assertEquals(record, recorded(dir));
        assertEquals(onDisk, Files.readString(dir.resolve("p/Foo.class")));
        assertFalse(Files.exists(dir.resolve("p/Other.class")), "no class of the write is there");
    }

    /** A class the directory already holds as it is to be written is left as it is, and listed. */
    @Test
    void aClassThatAlreadyHoldsWhatIsToBeWrittenIsNotWrittenAgain(@TempDir Path dir)
            throws IOException {
        Map<String, Map<String, ClassFileImage>> classes =
                Map.of("a", Map.of("p.Same", cls("same"), "p.Moved", cls("old")));
        write(dir, classes, Set.of("a"));
        FileTime longAgo = FileTime.fromMillis(0);
        Files.setLastModifiedTime(dir.resolve("p/Same.class"), longAgo);
        Files.setLastModifiedTime(dir.resolve("p/Moved.class"), longAgo);

        Outcome outcome = write(dir,
                Map.of("a", Map.of("p.Same", cls("same"), "p.Moved", cls("new"))), Set.of("a"));

        assertEquals(longAgo, Files.getLastModifiedTime(dir.resolve("p/Same.class")));
        assertEquals("new", Files.readString(dir.resolve("p/Moved.class")));
        assertEquals(Set.of(dir.resolve("p/Same.class"), dir.resolve("p/Moved.class")),
                Set.copyOf(outcome.written()));
    }

    /** What is there already holding exactly what is to be written is written, and recorded. */
    @Test
    void aFileNoLineAccountsForThatHoldsWhatIsToBeWrittenIsRecorded(@TempDir Path dir)
            throws IOException {
        Files.createDirectories(dir.resolve("p"));
        Files.writeString(dir.resolve("p/Foo.class"), "foo");

        write(dir, Map.of("a", Map.of("p.Foo", cls("foo"))), Set.of("a"));

        assertEquals(List.of(line("p/Foo.class", "a", "foo")), recorded(dir));
    }

    /**
     * An owner that spells its class in another case has the class under the new spelling and
     * under no other, whether the disk took the two spellings for one file or for two.
     */
    @Test
    void aClassItsOwnerSpellsInAnotherCaseIsThereUnderTheNewSpellingAlone(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("p.Amount", cls("old"))), Set.of("a"));

        write(dir, Map.of("a", Map.of("p.AMOUNT", cls("new"))), Set.of("a"));

        try (Stream<Path> held = Files.list(dir.resolve("p"))) {
            assertEquals(List.of("AMOUNT.class"),
                    held.map(file -> file.getFileName().toString()).toList());
        }
        assertEquals(List.of(line("p/AMOUNT.class", "a", "new")), recorded(dir));
    }

    /**
     * A record a write left widened, with what is on disk, and a compile of {@code a} or of {@code b}
     * alone that no longer writes Foo. What is on disk is taken back only when a line in scope says it
     * was written so, and no line outside says the same.
     */
    @ParameterizedTest
    @CsvSource({
        // first line, second line, on disk, scope, taken back
        "a:H1, a:H2, H1, a, true",
        "a:H1, a:H2, H2, a, true",
        "a:H1, a:H2, H3, a, false",
        "b:H1, a:H1, H1, b, false",
        "b:H1, a:H2, H2, b, false",
        "b:H1, a:H2, H1, b, true",
    })
    void aRecordWidenedByAWriteThatStoppedIsReadBackSafely(String first, String second, String onDisk,
                                                          String scope, boolean takenBack,
                                                          @TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("p"));
        Files.writeString(dir.resolve("p/Foo.class"), onDisk);
        Files.writeString(dir.resolve(RECORD),
                lineOf(first) + "\n" + lineOf(second) + "\n");

        Outcome outcome = write(dir, Map.of(), Set.of(scope));

        assertEquals(takenBack, outcome.removed().equals(List.of(dir.resolve("p/Foo.class"))));
        assertEquals(!takenBack, Files.exists(dir.resolve("p/Foo.class")));
    }

    @Test
    void aWriteThatFailsLeavesTheRecordNamingWhatWasThereAndWhatWasToBe(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("p.Foo", cls("old"))), Set.of("a"));
        // A directory where a class is to go cannot be replaced by a file.
        Files.createDirectories(dir.resolve("p/Blocked.class/inside"));

        assertThrows(IOException.class, () -> write(dir,
                Map.of("a", Map.of("p.Foo", cls("new"), "p.Blocked", cls("blocked"))), Set.of("a")));

        assertEquals(Set.of(line("p/Blocked.class", "a", "blocked"), line("p/Foo.class", "a", "new"),
                line("p/Foo.class", "a", "old")), Set.copyOf(recorded(dir)));
    }

    @Test
    void aLineOfAPathAloneIsTakenBackOnlyByAWriteForEveryOwner(@TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("p"));
        Files.writeString(dir.resolve("p/Old.class"), "anything");
        Files.writeString(dir.resolve(RECORD), "p/Old.class\n" + line("p/New.class", "a", "new") + "\n");

        assertThrows(IOException.class,
                () -> write(dir, Map.of("a", Map.of("p.New", cls("new"))), Set.of("a")),
                "a write for some owners writes no such line, so one in its record is not its record");
        assertTrue(Files.exists(dir.resolve("p/Old.class")));

        Outcome every = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of("a", Map.of("p.New", cls("new"))), Scope.everyOwner());
        assertEquals(List.of(dir.resolve("p/Old.class")), every.removed());
        assertEquals(List.of(line("p/New.class", "a", "new")), recorded(dir));
    }

    @Test
    void aClassThatCannotBeComparedFailsTheWriteAndIsTakenBackOnceItCanBe(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("p.Old", cls("old"), "p.Kept", cls("kept"))), Set.of("a"));
        Path old = dir.resolve("p/Old.class");
        unreadable(old);

        assertThrows(IOException.class,
                () -> write(dir, Map.of("a", Map.of("p.Kept", cls("kept"))), Set.of("a")));

        assertTrue(Files.exists(old));
        assertEquals(List.of(line("p/Kept.class", "a", "kept"), line("p/Old.class", "a", "old")),
                recorded(dir), "the record still names the class the next write is to take back");

        Files.setPosixFilePermissions(old, PosixFilePermissions.fromString("rw-r--r--"));
        Outcome later = write(dir, Map.of("a", Map.of("p.Kept", cls("kept"))), Set.of("a"));

        assertEquals(List.of(old), later.removed());
        assertEquals(List.of(line("p/Kept.class", "a", "kept")), recorded(dir));
    }

    @Test
    void aLineOfAPathAloneTakesBackAFileNobodyMayReadWithoutReadingIt(@TempDir Path dir)
            throws IOException {
        Path old = Files.createDirectories(dir.resolve("p")).resolve("Old.class");
        Files.writeString(old, "an earlier build's");
        unreadable(old);
        Files.writeString(dir.resolve(RECORD), "p/Old.class\n");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of(), Scope.everyOwner());

        assertEquals(List.of(old), outcome.removed());
    }

    /**
     * Where the file system does not tell cases apart, a line of a path alone in one case names the
     * file this write wrote in another, and it is not taken back. Asked only of such a file system.
     */
    @Test
    void aFileThisWriteWroteIsNotTakenBackUnderAnotherSpellingOfItsName(@TempDir Path dir)
            throws IOException {
        caseInsensitive(dir);
        Files.createDirectories(dir.resolve("p"));
        Files.writeString(dir.resolve("p/Amount.class"), "an earlier build's");
        Files.writeString(dir.resolve(RECORD), "p/Amount.class\n");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of("a", Map.of("p.AMOUNT", cls("amount"))), Scope.everyOwner());

        assertEquals(List.of(), outcome.removed());
        assertEquals("amount", Files.readString(dir.resolve("p/AMOUNT.class")));
    }

    @Test
    void onlyARegularClassFileIsEverDeleted(@TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("p/Dir.class"));
        Files.writeString(dir.resolve("notes.txt"), "mine");
        Files.writeString(dir.resolve(RECORD), "p/Dir.class\nnotes.txt\n");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of(), Scope.everyOwner());

        assertEquals(List.of(), outcome.removed());
        assertTrue(Files.isDirectory(dir.resolve("p/Dir.class")));
        assertTrue(Files.exists(dir.resolve("notes.txt")));
    }

    @Test
    void aLineThatLeavesTheOutputOrGoesThroughALinkDeletesNothing(@TempDir Path dir)
            throws IOException {
        Path out = Files.createDirectories(dir.resolve("out"));
        Path elsewhere = Files.createDirectories(dir.resolve("elsewhere"));
        Files.writeString(elsewhere.resolve("Victim.class"), "x");
        linked(out.resolve("link"), elsewhere);
        Files.writeString(out.resolve(RECORD), "../elsewhere/Victim.class\nlink/Victim.class\n");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(out), ConfinedTree.at(out), RECORD,
                Map.of(), Scope.everyOwner());

        assertEquals(List.of(), outcome.removed());
        assertTrue(Files.exists(elsewhere.resolve("Victim.class")));
    }

    @Test
    void aDirectoryWithNoRecordHasNothingTakenBack(@TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("p"));
        Files.writeString(dir.resolve("p/Earlier.class"), "from before there was a record");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of(), Scope.everyOwner());

        assertEquals(List.of(), outcome.removed());
        assertTrue(Files.exists(dir.resolve("p/Earlier.class")));
    }

    @Test
    void anOutputThatDoesNotExistYetIsMadeAndRecorded(@TempDir Path dir) throws IOException {
        Path out = dir.resolve("not/yet");

        write(out, Map.of("a", Map.of("p.A", cls("a"))), Set.of("a"));

        assertEquals(List.of(line("p/A.class", "a", "a")), recorded(out));
    }

    @Test
    void anOwnerWithSpacesAndOtherScriptsIsReadBackAsTheSameOwner(@TempDir Path dir)
            throws IOException {
        String owner = "/プロジェクト/my sources/金額.sou";
        write(dir, Map.of(owner, Map.of("p.Gone", cls("gone"))), Set.of(owner));

        Outcome outcome = write(dir, Map.of(), Set.of(owner));

        assertEquals(List.of(dir.resolve("p/Gone.class")), outcome.removed());
    }

    @Test
    void aRecordThatIsNotOneThisWritesIsRefusedAndNothingIsTouched(@TempDir Path dir)
            throws IOException {
        Path out = Files.createDirectories(dir.resolve("out"));
        Files.writeString(out.resolve("Kept.class"), "kept");
        for (byte[] record : List.of("not\ta line\n".getBytes(StandardCharsets.UTF_8),
                new byte[] {(byte) 0xff, (byte) 0xfe, '\n'})) {
            Files.write(out.resolve(RECORD), record);

            assertThrows(IOException.class, () -> WrittenClasses.write(ConfinedTree.at(out),
                    ConfinedTree.at(out), RECORD, Map.of("a", Map.of("New", cls("new"))),
                    Scope.everyOwner()));

            assertTrue(Files.exists(out.resolve("Kept.class")));
            assertFalse(Files.exists(out.resolve("New.class")), "nothing is written");
            assertTrue(Files.isRegularFile(out.resolve(RECORD)), "the record is left as it was");
        }
    }

    @Test
    void aRecordThatIsADirectoryOrALinkIsRefused(@TempDir Path dir) throws IOException {
        Path asDirectory = Files.createDirectories(dir.resolve("a"));
        Files.createDirectories(asDirectory.resolve(RECORD));
        Path asLink = Files.createDirectories(dir.resolve("b"));
        Files.writeString(dir.resolve("target"), "");
        linked(asLink.resolve(RECORD), dir.resolve("target"));

        for (Path out : List.of(asDirectory, asLink)) {
            assertThrows(IOException.class, () -> WrittenClasses.write(ConfinedTree.at(out),
                    ConfinedTree.at(out), RECORD, Map.of(), Scope.everyOwner()), out.toString());
        }
    }

    @Test
    void aRecordLargerThanTheBoundIsRefusedRead(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve(RECORD), "p/A.class\n".repeat(11));

        assertThrows(IOException.class, () -> WrittenClasses.at(ConfinedTree.at(dir),
                ConfinedTree.at(dir), RECORD, Scope.everyOwner(), 100));
    }

    /**
     * The record is widened past what the end holds, so the bound is asked of the widened one: a
     * write whose record the next could not read writes nothing.
     */
    @Test
    void aWriteWhoseWidenedRecordWouldPassTheBoundWritesNothing(@TempDir Path dir)
            throws IOException {
        String within = line("p/Old.class", "a", "old") + "\n";
        Files.writeString(dir.resolve(RECORD), within);
        long bound = within.length() + 10L;

        WrittenClasses into = WrittenClasses.at(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Scope.owners(Set.of("a")), bound);

        assertThrows(IOException.class,
                () -> into.write(Map.of("a", Map.of("p.New", cls("new")))));

        assertFalse(Files.exists(dir.resolve("p/New.class")));
        assertEquals(within, Files.readString(dir.resolve(RECORD)));
    }

    /**
     * A class or a package Windows keeps no file of is refused on every disk, and nothing of the
     * write reaches the directory: not the class beside it, not the record.
     */
    @Test
    void aClassOrAPackageWindowsKeepsNoFileOfIsRefusedBeforeAnythingIsWritten(@TempDir Path dir)
            throws IOException {
        for (String refused : List.of("p.Con", "aux.Order", "p.nul", "shop.Com1")) {
            IOException thrown = assertThrows(IOException.class,
                    () -> write(dir, Map.of("a", Map.of("p.Order", cls("o"), refused, cls("r"))),
                            Set.of("a")),
                    refused);
            assertTrue(thrown.getMessage().contains(refused.replace('.', '/') + ".class"),
                    thrown.getMessage());
            assertFalse(Files.exists(dir.resolve("p/Order.class")), refused);
            assertFalse(Files.exists(dir.resolve(RECORD)), refused);
        }
        write(dir, Map.of("a", Map.of("p.Console", cls("c"), "p.Con_", cls("u"))), Set.of("a"));
        assertTrue(Files.exists(dir.resolve("p/Console.class")));
    }

    @Test
    void anOwnerARecordLineCannotHoldIsRefusedBeforeAnythingIsWritten(@TempDir Path dir) {
        for (String owner : List.of("/sources/a\tb.sou", "")) {
            assertThrows(IOException.class,
                    () -> write(dir, Map.of(owner, Map.of("p.A", cls("a"))), Set.of(owner)),
                    () -> "`" + owner + "` is not one a reading of the record accepts");
            assertFalse(Files.exists(dir.resolve("p/A.class")));
        }
    }

    /**
     * Two classes of one write whose names differ only in case are refused whatever the disk
     * would have made of them, before either is written.
     */
    @Test
    void twoClassesOfOneWriteThatDifferOnlyInCaseAreRefusedOnAnyDisk(@TempDir Path dir) {
        assertThrows(IOException.class, () -> write(dir,
                Map.of("a", Map.of("p.Amount", cls("one"), "p.AMOUNT", cls("two"))), Set.of("a")));

        assertFalse(Files.exists(dir.resolve("p")), "nothing is written");
        assertFalse(Files.exists(dir.resolve(RECORD)));
    }

    /**
     * A directory is a name as a class is: two classes under directories that differ only in
     * case are refused on any disk, written at once or one of them there from an owner outside
     * the scope, and two under one directory are not.
     */
    @ParameterizedTest
    @CsvSource({
        // there from b, written by a,              refused
        "'',             shop.order.A Shop.customer.B, true",
        "shop.order.A,   Shop.customer.B,              true",
        "shop.order.A,   shop.Order.B,                 true",
        "shop.order.A,   shop.customer.B,              false",
    })
    void classesUnderDirectoriesThatDifferOnlyInCaseAreRefusedOnAnyDisk(
            String there, String written, boolean refused, @TempDir Path dir) throws IOException {
        if (!there.isEmpty()) {
            write(dir, Map.of("b", Map.of(there, cls("b's"))), Set.of("b"));
        }
        List<String> record = there.isEmpty() ? List.of() : recorded(dir);
        Map<String, ClassFileImage> classes = new LinkedHashMap<>();
        for (String name : written.split(" ")) {
            classes.put(name, cls(name));
        }

        if (!refused) {
            write(dir, Map.of("a", classes), Set.of("a"));
            assertTrue(Files.exists(dir.resolve("shop/customer/B.class")));
            return;
        }
        assertThrows(IOException.class, () -> write(dir, Map.of("a", classes), Set.of("a")));
        assertEquals(record, there.isEmpty() ? List.of() : recorded(dir));
        for (String name : classes.keySet()) {
            assertFalse(Files.exists(dir.resolve(name.replace('.', '/') + ".class")),
                    "no class of the write is there");
        }
    }

    /**
     * A class and a package of one name are not held in one directory, whichever compile came
     * first and however deep the package is, since Java source then names nothing in the
     * package. Names that are only alike are not refused, and what the compile's own source
     * wrote before and no longer writes is taken back and stands in nobody's way.
     */
    @ParameterizedTest
    @CsvSource({
        // there, from, written by a, refused
        "demo.Order.Parcel,          b, demo.Order,        true",
        "demo.Order,                 b, demo.Order.Parcel, true",
        "demo.Order.shipping.Parcel, b, demo.Order,        true",
        "demo.order.Parcel,          b, demo.Order,        false",
        "demo.Orders.Parcel,         b, demo.Order,        false",
        "demo.Order.Parcel,          a, demo.Order,        false",
    })
    void aClassAndAPackageOfOneNameAreNotHeldInOneDirectory(
            String there, String from, String written, boolean refused, @TempDir Path dir)
            throws IOException {
        write(dir, Map.of(from, Map.of(there, cls("there"))), Set.of(from));
        List<String> record = recorded(dir);
        Path thereFile = dir.resolve(there.replace('.', '/') + ".class");
        Path writtenFile = dir.resolve(written.replace('.', '/') + ".class");

        if (refused) {
            assertThrows(IOException.class,
                    () -> write(dir, Map.of("a", Map.of(written, cls("a's"))), Set.of("a")));
            assertEquals(record, recorded(dir));
            assertFalse(Files.exists(writtenFile), "no class of the write is there");
        } else {
            write(dir, Map.of("a", Map.of(written, cls("a's"))), Set.of("a"));
            assertTrue(Files.exists(writtenFile));
        }
        assertEquals(!from.equals("a"), Files.exists(thereFile),
                "what another wrote stays, and what this source wrote before is taken back");
    }

    /**
     * A class is at the path its name says, whatever the disk: an owner that respells its
     * package in another case either has the class under the new directory, or is refused with
     * the class and the record as they were. It is never written into the directory of the old
     * spelling, where a jar made of the directory would hold it under a name no loader asks for.
     */
    @Test
    void aClassIsNeverWrittenUnderADirectoryOfAnotherSpellingThanItsPackage(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("shop.Order", cls("old"))), Set.of("a"));
        List<String> record = recorded(dir);

        try {
            write(dir, Map.of("a", Map.of("Shop.Order", cls("new"))), Set.of("a"));
        } catch (IOException refused) {
            assertEquals("old", Files.readString(dir.resolve("shop/Order.class")));
            assertEquals(record, recorded(dir));
            return;
        }
        assertEquals(dir.toRealPath().resolve("Shop/Order.class"),
                dir.resolve("Shop/Order.class").toRealPath());
        assertEquals(List.of(line("Shop/Order.class", "a", "new")), recorded(dir));
    }

    /**
     * The disk is asked about every directory on a class's way and not the last alone: one that
     * is there under another spelling is refused, once however many classes go under it, though
     * the directory the class itself goes into is not there yet. It is so for a directory the
     * owner's own class made as for one nobody's record names.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aDirectoryAboveWhereAClassGoesIsHeldToItsSpellingToo(boolean itsOwn, @TempDir Path dir)
            throws IOException {
        caseInsensitive(dir);
        if (itsOwn) {
            write(dir, Map.of("a", Map.of("Shop.old.A", cls("old"))), Set.of("a"));
        } else {
            Files.createDirectories(dir.resolve("Shop"));
        }
        List<String> record = itsOwn ? recorded(dir) : null;

        IOException refused = assertThrows(IOException.class, () -> write(dir, Map.of("a",
                Map.of("shop.order.Order", cls("a"), "shop.stock.Item", cls("b"))), Set.of("a")));

        assertEquals(1, refused.getMessage().split("is there as", -1).length - 1,
                refused.getMessage());
        assertFalse(Files.exists(dir.resolve("Shop/order")), "nothing was made under it");
        if (itsOwn) {
            assertEquals(record, recorded(dir));
            assertEquals("old", Files.readString(dir.resolve("Shop/old/A.class")));
        }
    }

    /**
     * Whether a write is refused for the names of its classes is what the two rules say of the
     * classes the directory would hold, read off the names with no index: for every one or two
     * classes another owner has there and every one or two this write brings, out of classes
     * and packages that are alike in case, in name, or in nothing. A refused write leaves the
     * record as it was. So no refusal depends on the order of the record's lines, on which
     * spelling was there first, or on what the others already have wrong among themselves.
     */
    @Test
    void aWriteIsRefusedForItsNamesWhereTheRulesSayItIs(@TempDir Path dir) throws IOException {
        List<String> classes = List.of("p.Order", "p.order", "P.Order", "p.Order.A", "p.order.A",
                "P.x.A", "q.B");
        List<List<String>> upToTwo = new ArrayList<>();
        upToTwo.add(List.of());
        for (int i = 0; i < classes.size(); i++) {
            upToTwo.add(List.of(classes.get(i)));
            for (int j = i + 1; j < classes.size(); j++) {
                upToTwo.add(List.of(classes.get(i), classes.get(j)));
            }
        }
        int at = 0;
        for (List<String> theirs : upToTwo) {
            for (List<String> mine : upToTwo) {
                if (mine.isEmpty() || theirs.size() + mine.size() > 3
                        || mine.stream().anyMatch(theirs::contains)) {
                    continue;
                }
                Path out = Files.createDirectories(dir.resolve(String.valueOf(at++)));
                StringBuilder record = new StringBuilder();
                for (String cls : theirs) {
                    Path file = out.resolve(pathOf(cls));
                    Files.createDirectories(file.getParent());
                    Files.writeString(file, "b's");
                    record.append(line(pathOf(cls), "b", "b's")).append('\n');
                }
                Files.writeString(out.resolve(RECORD), record);
                Map<String, ClassFileImage> written = new LinkedHashMap<>();
                mine.forEach(cls -> written.put(cls, cls("a's")));

                boolean refused = false;
                try {
                    write(out, Map.of("a", written), Set.of("a"));
                } catch (IOException _) {
                    refused = true;
                    assertEquals(record.toString(), Files.readString(out.resolve(RECORD)));
                }
                assertEquals(theRulesRefuse(mine, theirs), refused,
                        mine + " written where another has " + theirs);
            }
        }
    }

    private static String pathOf(String cls) {
        return cls.replace('.', '/') + ".class";
    }

    /** The directories {@code path} is under, from the outermost in. */
    private static List<String> directoriesOf(String path) {
        List<String> directories = new ArrayList<>();
        for (int at = path.indexOf('/'); at >= 0; at = path.indexOf('/', at + 1)) {
            directories.add(path.substring(0, at));
        }
        return directories;
    }

    /**
     * The two rules, of a class of the write and any other class the directory would hold: no
     * name on the way to one differs only in case from a name on the way to the other, and
     * neither is a class called what a directory the other is under is called.
     */
    private static boolean theRulesRefuse(List<String> mine, List<String> theirs) {
        List<String> all = new ArrayList<>(theirs);
        all.addAll(mine);
        for (String written : mine) {
            String path = pathOf(written);
            List<String> way = new ArrayList<>(directoriesOf(path));
            way.add(path);
            for (String other : all) {
                String otherPath = pathOf(other);
                List<String> otherWay = new ArrayList<>(directoriesOf(otherPath));
                otherWay.add(otherPath);
                for (String name : way) {
                    for (String otherName : otherWay) {
                        if (!name.equals(otherName) && name.equalsIgnoreCase(otherName)) {
                            return true;
                        }
                    }
                }
                if (directoriesOf(otherPath).contains(written.replace('.', '/'))
                        || directoriesOf(path).contains(other.replace('.', '/'))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * What others have in the directory may already be apart only in case among themselves,
     * written before the rule was asked of directories. That is not this write's to refuse; a
     * class of this write under one of the two spellings is, though the others were met first.
     */
    @Test
    void aClassUnderADirectoryOthersAlreadySpellTwoWaysIsRefused(@TempDir Path dir)
            throws IOException {
        for (String theirs : List.of("shop/order/A.class", "Shop/customer/B.class")) {
            Files.createDirectories(dir.resolve(theirs).getParent());
            Files.writeString(dir.resolve(theirs), "b's");
        }
        Files.writeString(dir.resolve(RECORD), line("shop/order/A.class", "b", "b's") + "\n"
                + line("Shop/customer/B.class", "b", "b's") + "\n");

        write(dir, Map.of("a", Map.of("other.D", cls("a's"))), Set.of("a"));
        assertThrows(IOException.class, () -> write(dir,
                Map.of("a", Map.of("Shop.customer.C", cls("a's"))), Set.of("a")));
    }

    /**
     * A class is another's to a rule of names by what decides whether the write replaces it, and
     * not by a line of the record alone. A write that stopped while {@code a} took a class over
     * from {@code b} left a line of each; the file bears out {@code a}'s, so it is {@code a}'s
     * to take back, and does not stand as {@code b}'s class in the way of the package {@code a}
     * now writes under that name.
     */
    @Test
    void aClassALineOfAnothersNoLongerBearsOutIsNotHeldAgainstTheWrite(@TempDir Path dir)
            throws IOException {
        Files.createDirectories(dir.resolve("p"));
        Files.writeString(dir.resolve("p/Order.class"), "a's");
        Files.writeString(dir.resolve(RECORD), line("p/Order.class", "b", "b's") + "\n"
                + line("p/Order.class", "a", "a's") + "\n");

        write(dir, Map.of("a", Map.of("p.Order.Parcel", cls("new"))), Set.of("a"));

        assertFalse(Files.exists(dir.resolve("p/Order.class")));
        assertEquals("new", Files.readString(dir.resolve("p/Order/Parcel.class")));
    }

    /**
     * Two classes the disk already has as one file, by a rule of its own that is not case, are
     * refused before either is written.
     */
    @Test
    void twoClassesTheDiskAlreadyHasAsOneFileAreRefusedBeforeTheWrite(@TempDir Path dir)
            throws IOException {
        oneFileForBothCompositions(dir);
        String composed = "p.Café";
        String decomposed = "p.Café";
        write(dir, Map.of("a", Map.of(composed, cls("old"))), Set.of("a"));
        assertTrue(Files.exists(dir.resolve("p/Café.class")),
                "the class written is the file the other composition names");
        List<String> record = recorded(dir);

        assertThrows(IOException.class, () -> write(dir,
                Map.of("a", Map.of(composed, cls("one"), decomposed, cls("two"))), Set.of("a")));

        assertEquals(record, recorded(dir));
        assertEquals("old", Files.readString(dir.resolve("p/Café.class")));
    }

    /** Two hard links to one file's contents are two names, and taking back both deletes both. */
    @Test
    void twoNamesForOneFilesContentsAreTwoNamesToTakeBack(@TempDir Path dir) throws IOException {
        Path p = Files.createDirectories(dir.resolve("p")).resolve("Foo.class");
        Files.writeString(p, "an earlier build's");
        Path q = Files.createDirectories(dir.resolve("q")).resolve("Foo.class");
        try {
            Files.createLink(q, p);
        } catch (UnsupportedOperationException | IOException e) {
            Assumptions.assumeTrue(false, "hard links cannot be made here: " + e);
        }
        Files.writeString(dir.resolve(RECORD), "p/Foo.class\nq/Foo.class\n");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of(), Scope.everyOwner());

        assertEquals(Set.of(p, q), Set.copyOf(outcome.removed()));
        assertEquals(List.of(), recorded(dir));
    }

    @Test
    void aRecordOfPathsAloneWrittenWithAnotherPlatformsLineEndsIsReadTheSame(@TempDir Path dir)
            throws IOException {
        Path old = Files.createDirectories(dir.resolve("p")).resolve("Old.class");
        Files.writeString(old, "an earlier build's");
        Files.writeString(dir.resolve(RECORD), "p/Old.class\r\n");

        Outcome outcome = WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD,
                Map.of(), Scope.everyOwner());

        assertEquals(List.of(old), outcome.removed());
    }

    /**
     * What another owner wrote, in a directory this write cannot look into, is no name this write
     * writes or takes back: it is left, and left in the record, and the write goes on.
     */
    @Test
    void aClassOutsideTheScopeThatCannotBeLookedAtDoesNotStopTheWrite(@TempDir Path dir)
            throws IOException {
        write(dir, Map.of("a", Map.of("p.A", cls("a"))), Set.of("a"));
        write(dir, Map.of("b", Map.of("q.B", cls("b"))), Set.of("b"));
        Path q = dir.resolve("q");
        Assumptions.assumeTrue(q.getFileSystem().supportedFileAttributeViews().contains("posix"),
                "permissions here are not POSIX ones");
        Files.setPosixFilePermissions(q, Set.of());
        try {
            Assumptions.assumeFalse(Files.isReadable(q), "a directory nobody may read is readable here");

            write(dir, Map.of("a", Map.of("p.A", cls("a, again"))), Set.of("a"));

            assertTrue(recorded(dir).contains(line("q/B.class", "b", "b")));
        } finally {
            Files.setPosixFilePermissions(q, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    /**
     * What a compile replaces is read as absent from a class path entry that is the output, however
     * the entry is spelled, and nothing else is: not a class another owner wrote there, and not the
     * same class in another entry.
     */
    @Test
    void aClassThisCompileReplacesIsWithheldFromTheOutputOnTheClassPathAndNothingElse(
            @TempDir Path dir) throws IOException {
        Path out = dir.resolve("out");
        write(out, Map.of("a", Map.of("p.Mine", cls("mine"))), Set.of("a"));
        write(out, Map.of("b", Map.of("p.Theirs", cls("theirs"))), Set.of("b"));
        Path elsewhere = Files.createDirectories(dir.resolve("elsewhere"));

        BiPredicate<Path, String> withheld = WrittenClasses.at(ConfinedTree.at(out),
                ConfinedTree.at(out), RECORD, Scope.owners(Set.of("a"))).withheldFromTheClassPath();

        assertTrue(withheld.test(dir.resolve("./out"), "p/Mine.class"));
        assertFalse(withheld.test(out, "p/Theirs.class"));
        assertFalse(withheld.test(elsewhere, "p/Mine.class"));
    }

    @Test
    void twoOwnersWritingOnePathOrAnOwnerOutsideTheScopeAreRefused(@TempDir Path dir) {
        Map<String, Map<String, ClassFileImage>> twice = new LinkedHashMap<>();
        twice.put("a", Map.of("p.Foo", cls("one")));
        twice.put("b", Map.of("p.Foo", cls("two")));

        assertThrows(IllegalArgumentException.class, () -> write(dir, twice, Set.of("a", "b")));
        assertThrows(IllegalArgumentException.class,
                () -> write(dir, Map.of("c", Map.of("p.C", cls("c"))), Set.of("a")));
        assertFalse(Files.exists(dir.resolve(RECORD)), "nothing is written");
    }

    private static Outcome write(Path dir, Map<String, Map<String, ClassFileImage>> classes,
                                 Set<String> scope) throws IOException {
        return WrittenClasses.write(ConfinedTree.at(dir), ConfinedTree.at(dir), RECORD, classes,
                Scope.owners(scope));
    }

    /**
     * Passes the test over unless the file system under {@code dir} takes the composed and the
     * decomposed spelling of a name for one file. Asked of a file written here rather than of what
     * the code under test wrote, so a write that went wrong is a failure and not a reason to pass
     * the test over.
     */
    private static void oneFileForBothCompositions(Path dir) throws IOException {
        Path probe = Files.writeString(dir.resolve("Café"), "");
        boolean oneFile = Files.exists(dir.resolve("Café"));
        Files.delete(probe);
        Assumptions.assumeTrue(oneFile, "this file system tells the two compositions apart");
    }

    /** Passes the test over unless the file system under {@code dir} does not tell cases apart. */
    private static void caseInsensitive(Path dir) throws IOException {
        Path probe = Files.writeString(dir.resolve("probe"), "");
        boolean oneFile = Files.exists(dir.resolve("PROBE"));
        Files.delete(probe);
        Assumptions.assumeTrue(oneFile, "this file system tells cases apart");
    }

    /** A link, where links can be made; elsewhere the test is passed over. */
    private static void linked(Path link, Path target) throws IOException {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException e) {
            Assumptions.assumeTrue(false, "symbolic links cannot be made here: " + e);
        }
    }

    /**
     * {@code file} made one nobody may read, where permissions are POSIX ones and the test does not
     * run as a user that reads anything; elsewhere the test is passed over.
     */
    private static void unreadable(Path file) throws IOException {
        Assumptions.assumeTrue(
                file.getFileSystem().supportedFileAttributeViews().contains("posix"),
                "permissions here are not POSIX ones");
        Files.setPosixFilePermissions(file, Set.of());
        Assumptions.assumeFalse(Files.isReadable(file), "a file nobody may read is readable here");
    }

    private static ClassFileImage cls(String content) {
        return ClassFileImage.of(content.getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> recorded(Path dir) throws IOException {
        return Files.readString(dir.resolve(RECORD)).lines().toList();
    }

    /** {@code owner:content} as a line of the record for {@code p/Foo.class}. */
    private static String lineOf(String ownerAndContent) {
        String[] parts = ownerAndContent.split(":");
        return line("p/Foo.class", parts[0], parts[1]);
    }

    private static String line(String path, String owner, String content) {
        return digestOf(content) + "\t" + path + "\t" + owner;
    }

    private static String digestOf(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
