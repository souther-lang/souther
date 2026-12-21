package souther.compiler.meta;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.compiler.io.BoundedRead;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A class path entry is read the same way whether the project it belongs to was built into a
 * directory or packaged into a jar, and an entry that has no copy of the class contributes nothing
 * rather than ending the search.
 */
class ModulePathTest {

    private static final byte[] CLASS = {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE, 1};

    private static Path classesDir(Path dir, byte[] bytes) throws IOException {
        Path file = dir.resolve("shared/billing/Amount.class");
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
        return dir;
    }

    private static Path jar(Path file, byte[] bytes) throws IOException {
        try (OutputStream out = Files.newOutputStream(file);
                ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("shared/billing/Amount.class"));
            zip.write(bytes);
            zip.closeEntry();
        }
        return file;
    }

    @Test
    void aClassComesOutOfADirectoryEntry(@TempDir Path dir) throws IOException {
        ModulePath path = ModulePath.ofClassPath(List.of(classesDir(dir, CLASS)));

        assertArrayEquals(CLASS, path.bytes("shared.billing.Amount"));
        assertNull(path.bytes("shared.billing.Missing"));
        assertNull(path.bytes("shared.billing.amount"),
                "another spelling is another class, whatever the disk takes the two names for");
        assertNull(path.bytes("shared.Billing.Amount"));
    }

    /**
     * Which file a name is comes before what the file holds: a class under another spelling is
     * none, and is not read to find that out, so one larger than a class may be is none as
     * well. Asked where the disk takes the two spellings for one file; elsewhere there is no
     * file to read.
     */
    @Test
    void aClassUnderAnotherSpellingIsNoneBeforeItIsRead(@TempDir Path dir) throws IOException {
        ModulePath path = ModulePath.ofClassPath(List.of(classesDir(dir, CLASS)));
        Path file = dir.resolve("shared/billing/Amount.class");
        Assumptions.assumeTrue(Files.exists(file.resolveSibling("amount.class")),
                "this file system takes the two spellings for one file");
        try (RandomAccessFile grown = new RandomAccessFile(file.toFile(), "rw")) {
            grown.setLength(BoundedRead.CLASS_FILE_BYTES + 1);
        }

        assertNull(path.bytes("shared.billing.amount"));
    }

    @Test
    void aClassComesOutOfAJarEntry(@TempDir Path dir) throws IOException {
        ModulePath path = ModulePath.ofClassPath(List.of(jar(dir.resolve("billing.jar"), CLASS)));

        assertArrayEquals(CLASS, path.bytes("shared.billing.Amount"));
        assertNull(path.bytes("shared.billing.Missing"));
    }

    @Test
    void theEntriesAreReadInOrderAndOnesWithoutTheClassAreSkipped(@TempDir Path dir)
            throws IOException {
        byte[] second = {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE, 2};
        Path empty = Files.createDirectories(dir.resolve("empty"));
        Path absent = dir.resolve("never-built");
        ModulePath path = ModulePath.ofClassPath(List.of(
                empty,
                absent,
                classesDir(Files.createDirectories(dir.resolve("first")), CLASS),
                jar(dir.resolve("second.jar"), second)));

        assertArrayEquals(CLASS, path.bytes("shared.billing.Amount"));
    }

    /**
     * What an entry holds where the class would be is the class only where it says it is: a jar's
     * entry may be named anything, and one holding another class is passed over for the entry
     * after it, as a loader would hold it to its name.
     */
    @Test
    void anEntryHoldingAnotherClassUnderTheNameIsPassedOver(@TempDir Path dir) throws IOException {
        byte[] other = ClassFile.of().build(ClassDesc.of("shared.billing.amount"),
                build -> build.withSuperclass(ConstantDescs.CD_Object));
        byte[] amount = ClassFile.of().build(ClassDesc.of("shared.billing.Amount"),
                build -> build.withSuperclass(ConstantDescs.CD_Object));
        ModulePath path = ModulePath.ofClassPath(List.of(
                jar(dir.resolve("misnamed.jar"), other),
                classesDir(Files.createDirectories(dir.resolve("named")), amount)));

        assertArrayEquals(amount, path.bytes("shared.billing.Amount"));
        assertNull(ModulePath.ofClassPath(List.of(jar(dir.resolve("alone.jar"), other)))
                .bytes("shared.billing.Amount"));
    }

    @Test
    void nothingStaysOpenSoThePathCanBeBuiltPerCompile(@TempDir Path dir) throws IOException {
        Path jar = jar(dir.resolve("billing.jar"), CLASS);
        for (int i = 0; i < 200; i++) {
            assertArrayEquals(CLASS, ModulePath.ofClassPath(List.of(jar)).bytes("shared.billing.Amount"));
        }
        Files.delete(jar);   // a handle left open would keep this from being replaceable on Windows
    }

    @Test
    void twoPathsOverTheSameEntriesAreTheSamePath(@TempDir Path dir) throws IOException {
        // A language server rebuilds its path on every request and keeps one compilation between
        // edits. If a path were only ever equal to itself, that compilation would be thrown away and
        // started again on every keystroke, and nothing would say so.
        Path classes = classesDir(dir, CLASS);
        assertEquals(ModulePath.ofClassPath(List.of(classes)),
                ModulePath.ofClassPath(List.of(classes)));
        assertNotEquals(ModulePath.ofClassPath(List.of(classes)),
                ModulePath.ofClassPath(List.of()));
    }
}
