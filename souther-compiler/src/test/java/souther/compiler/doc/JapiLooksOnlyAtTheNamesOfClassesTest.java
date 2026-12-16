package souther.compiler.doc;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.reflect.AccessFlag;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A class path directory is searched for classes, and whatever else it holds is no reason to stop.
 * Each of the three searches japi makes of a directory, the class asked for, the classes of a
 * package and the names to suggest, passes over a name that does not read back unless it is the
 * name of a class, and refuses one that is. Every entry a search lists is still spent from the
 * request's budget, whether it is a class or not.
 */
class JapiLooksOnlyAtTheNamesOfClassesTest {

    /** A name that is not the character set can be made here and is read as no character. */
    private static final boolean NAMES_THAT_ARE_NOT_THE_CHARACTER_SET =
            System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("linux")
                    && byteFFIsNoCharacterIn(System.getProperty("sun.jnu.encoding"));

    @TempDir
    static Path disk;

    /**
     * {@code aside/acme}: a class, and beside it a file and a directory with 0xFF in their names
     * that hold no class. {@code refused/acme}: a class, and a class file with 0xFF in its name.
     * {@code crowded/acme}: a class among three hundred files that are not classes.
     */
    @BeforeAll
    static void classPathDirectories() throws Exception {
        for (String directory : new String[]{"aside", "refused", "crowded"}) {
            Path acme = Files.createDirectories(disk.resolve(directory).resolve("acme"));
            Files.write(acme.resolve("Greeter.class"), ClassFile.of().build(
                    ClassDesc.of("acme.Greeter"), build -> build
                            .withFlags(AccessFlag.PUBLIC, AccessFlag.FINAL)
                            .withSuperclass(ConstantDescs.CD_Object)));
        }
        for (int i = 0; i < 300; i++) {
            Files.writeString(disk.resolve("crowded/acme/note-" + i + ".txt"), "");
        }
        if (!NAMES_THAT_ARE_NOT_THE_CHARACTER_SET) {
            return;
        }
        Process made = new ProcessBuilder("sh", "-c", """
                cd "$1" && b="$(printf '\\377')" \
                && touch "aside/acme/notes$b.txt" && mkdir "aside/acme/pictures$b" \
                && touch "aside/acme/pictures$b/a.png" "refused/acme/Gr${b}eter.class"
                """, "sh", disk.toString()).redirectErrorStream(true).start();
        String said = new String(made.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, made.waitFor(), "Linux takes any bytes in a name: " + said);
    }

    @Test
    void aNameThatHoldsNoClassStopsNoSearch() {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        String classPath = disk.resolve("aside").toString();

        Answer asked = run("acme.Greeter", "-cp", classPath);
        Answer listed = run("acme", "-cp", classPath);
        Answer missed = run("acme.Greetr", "-cp", classPath);

        assertEquals(0, asked.code(), asked.toString());
        assertEquals(0, listed.code(), listed.toString());
        assertTrue(listed.out().lines().anyMatch("acme.Greeter"::equals), listed.toString());
        assertEquals(2, missed.code(), missed.toString());
        assertTrue(missed.err().lines().anyMatch(line -> line.startsWith("did you mean")
                && line.contains("acme.Greeter")), missed.toString());
        for (Answer answer : new Answer[]{asked, listed, missed}) {
            assertFalse(answer.err().contains("skipping"), answer.toString());
        }
    }

    @Test
    void aClassFileWhoseNameDoesNotReadBackIsSaidWhereClassesAreListed() {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        String classPath = disk.resolve("refused").toString();

        Answer listed = run("acme", "-cp", classPath);
        Answer missed = run("acme.Greetr", "-cp", classPath);

        assertTrue(listed.err().contains("cannot read back"), listed.toString());
        assertTrue(missed.err().contains("cannot read back"), missed.toString());
    }

    @Test
    void everyEntryListedIsSpentWhetherItIsAClassOrNot() {
        Path crowded = disk.resolve("crowded");

        Answer enough = runConfinedWithin(crowded, 2_000, "acme", "-cp", crowded.toString());
        Answer tooLittle = runConfinedWithin(crowded, 100, "acme", "-cp", crowded.toString());

        assertEquals(0, enough.code(), enough.toString());
        assertTrue(tooLittle.err().contains("in one request"),
                "three hundred files that are no classes are what the budget ran out on: " + tooLittle);
    }

    private record Answer(int code, String out, String err) {}

    private static Answer run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Answer(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static Answer runConfinedWithin(Path root, long mostEntries, String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = JapiCommand.runConfined(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), root, mostEntries);
        return new Answer(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static boolean byteFFIsNoCharacterIn(String charset) {
        if (charset == null || !Charset.isSupported(charset)) {
            return false;
        }
        try {
            Charset.forName(charset).newDecoder().decode(ByteBuffer.wrap(new byte[]{(byte) 0xFF}));
            return false;
        } catch (CharacterCodingException _) {
            return true;
        }
    }
}
