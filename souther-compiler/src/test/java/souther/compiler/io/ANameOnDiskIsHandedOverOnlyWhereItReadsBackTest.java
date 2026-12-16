package souther.compiler.io;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import souther.compiler.CompilationSources;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A name read from disk is handed over as text only where the text reads back as the entry it was
 * found as. A name whose bytes are not the character set the JVM reads file names in comes out of
 * it with characters replaced, and as text it names another file or none; a name that holds U+FFFD
 * itself comes out as the same text and reads back, so it is what the read-back is asked of and
 * not whether a replaced character is there.
 *
 * <p>A name that is not the character set is made with the shell, since Java makes a name only
 * from text, and all of them in one shell. Whether this machine can hold one is decided from what
 * the platform says and not from the code under test: on Linux a name is any bytes, and the byte
 * 0xFF alone is no character in UTF-8 or ASCII. Where that holds and the names cannot be made, that
 * is a failure, not a reason to pass the cases over.
 */
class ANameOnDiskIsHandedOverOnlyWhereItReadsBackTest {

    private static final String REPLACEMENT = "�";

    /** A name that is not the character set can be made here and is read as no character. */
    private static final boolean NAMES_THAT_ARE_NOT_THE_CHARACTER_SET =
            System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("linux")
                    && byteFFIsNoCharacterIn(System.getProperty("sun.jnu.encoding"));

    @TempDir
    static Path disk;

    /**
     * {@code beside/}: the byte 0xFF in a source's name, and beside it the name its text reads back
     * as, holding a source. {@code spared/}: a source, and a directory with 0xFF in its name with a
     * source in it. {@code listed/}: a class with 0xFF in its name. {@code aside/}: a source, and
     * beside it a file and a directory with 0xFF in their names that are no sources, the directory
     * holding a file that is none either.
     */
    @BeforeAll
    static void namesThatAreNotTheCharacterSet() throws Exception {
        if (!NAMES_THAT_ARE_NOT_THE_CHARACTER_SET) {
            return;
        }
        Process made = new ProcessBuilder("sh", "-c", """
                cd "$1" && b="$(printf '\\377')" && mkdir beside spared listed aside \
                && touch "beside/a$b.sou" spared/kept.sou "listed/a$b.class" \
                && mkdir "spared/d$b" && touch "spared/d$b/inside.sou" \
                && mkdir "aside/pictures$b" && touch "aside/pictures$b/a.png" "aside/notes$b.md" \
                && printf 'module kept exposing ( )\\n' > aside/kept.sou
                """, "sh", disk.toString()).redirectErrorStream(true).start();
        String said = new String(made.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, made.waitFor(), "Linux takes any bytes in a name: " + said);
        Files.writeString(disk.resolve("beside").resolve("a" + REPLACEMENT + ".sou"),
                "module a exposing ( )\n");
    }

    @Test
    void aNameHoldingTheReplacementCharacterItselfIsReachedAndRead(@TempDir Path root)
            throws Exception {
        Files.writeString(root.resolve("a" + REPLACEMENT + ".sou"), "module a exposing ( )\n");

        List<CompilationSources.SourceFile> read = CompilationSources.readTree(root);

        assertEquals(1, read.size());
        assertEquals(root.resolve("a" + REPLACEMENT + ".sou").toString(), read.getFirst().path());
    }

    /** Beside a name that is not the character set is the one its text would read back as: the
     *  walk refuses the first rather than hand over a name that reads the second. */
    @Test
    void aNameThatIsNotTheCharacterSetIsRefusedRatherThanReadAsAnother() {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");

        IOException refused = assertThrows(IOException.class,
                () -> CompilationSources.readTree(disk.resolve("beside")));

        assertInstanceOf(UnspellableNameException.class, refused, refused.toString());
    }

    /** What is named as no source is nothing a compile reads, whatever its name is: the tree is
     *  read with it there, and no directory so named is passed over unasked. */
    @Test
    void aNameThatIsNoSourceIsPassedOverWhereverItIs() throws Exception {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");

        List<CompilationSources.SourceFile> read = CompilationSources.readTree(disk.resolve("aside"));

        assertEquals(List.of(disk.resolve("aside").resolve("kept.sou").toString()),
                read.stream().map(CompilationSources.SourceFile::path).toList());
    }

    /** A source below a directory whose name does not read back is a source that cannot be read,
     *  and is refused: the directory is gone into because it is not one. */
    @Test
    void aSourceUnderADirectoryWhoseNameDoesNotReadBackIsRefused() {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");

        IOException refused = assertThrows(IOException.class,
                () -> CompilationSources.readTree(disk.resolve("spared")));

        assertInstanceOf(UnspellableNameException.class, refused, refused.toString());
    }

    /** A caller that goes on past what it cannot read is handed the rest, and is not taken into a
     *  directory whose name does not read back. */
    @Test
    void aWalkThatGoesOnPastItReachesTheRestAndNothingUnderIt() throws Exception {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        List<String> reached = new ArrayList<>();
        List<IOException> unreadable = new ArrayList<>();

        ConfinedTree.at(disk.resolve("spared")).walk(BoundedRead.MOST_ENTRIES,
                new ConfinedTree.Entries() {
                    @Override
                    public void reached(ConfinedTree.Reached entry) {
                        reached.add(entry.relative());
                    }

                    @Override
                    public boolean looksFor(ConfinedTree.Reached entry) {
                        return true;
                    }

                    @Override
                    public void unreadable(String relative, IOException cause) {
                        unreadable.add(cause);
                    }
                });

        assertEquals(List.of("", "kept.sou"), reached.stream().sorted().toList());
        assertEquals(1, unreadable.size(), unreadable.toString());
        assertInstanceOf(UnspellableNameException.class, unreadable.getFirst());
    }

    @Test
    void aListingRefusesANameItLooksForThatDoesNotReadBack() {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");

        assertThrows(UnspellableNameException.class,
                () -> Listing.each(disk.resolve("listed"), name -> name.endsWith(".class"), _ -> { }));
    }

    @Test
    void aListingPassesOverANameItDoesNotLookFor() throws IOException {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        List<Path> handed = new ArrayList<>();

        Listing.each(disk.resolve("listed"), name -> name.endsWith(".jar"), handed::add);

        assertEquals(List.of(), handed);
    }

    /**
     * Two runs meet a name that does not read back for two reasons, and are told two things. Under
     * UTF-8 the bytes on disk are no text and the file is what has to change. Under ASCII, the set
     * the {@code C} locale reads names in, a name can be text the locale cannot hold, and the locale
     * is what has to change.
     */
    @Test
    void aRefusalSaysWhetherTheNameOrTheLocaleIsWhatToChange() throws IOException {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        Path found;
        try (var listed = Files.list(disk.resolve("listed"))) {
            found = listed.findFirst().orElseThrow().getFileName();
        }

        String underUtf8 = UnspellableNameException.readBack(found, "UTF-8").orElseThrow().getMessage();
        String underAscii = UnspellableNameException.readBack(found, "ANSI_X3.4-1968").orElseThrow()
                .getMessage();

        assertTrue(underUtf8.contains("Rename it"), underUtf8);
        assertFalse(underUtf8.contains("locale, for example"), underUtf8);
        assertTrue(underAscii.contains("Run it under a UTF-8 locale"), underAscii);
        assertFalse(underAscii.contains("Rename it"), underAscii);
    }

    /**
     * A tree of sources beside a document named in Japanese, compiled by a JVM started under the
     * {@code C} locale: the name is UTF-8 on disk and well formed, and that JVM reads names in ASCII,
     * so it does not read back there. It is no source, so the sources are read all the same.
     */
    @Test
    void aJvmUnderTheCLocaleReadsTheSourcesBesideANameItCannotHold(@TempDir Path root)
            throws Exception {
        assumeTrue(System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("linux"),
                "only Linux reads file names in the character set of the locale");
        assumeTrue("UTF-8".equals(System.getProperty("sun.jnu.encoding")),
                "the name is written by this JVM, which writes it in UTF-8 only under such a locale");
        Files.writeString(root.resolve("kept.sou"), "module kept exposing ( )\n");
        Files.writeString(root.resolve("資料.md"), "notes\n");

        ProcessBuilder run = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"),
                ReadTreeUnderTheLocaleItIsStartedIn.class.getName(), root.toString())
                .redirectErrorStream(true);
        run.environment().put("LC_ALL", "C");
        run.environment().remove("LANG");
        Process started = run.start();
        String said = new String(started.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertEquals(0, started.waitFor(), said);
        assertEquals(List.of("ANSI_X3.4-1968", root.resolve("kept.sou").toString()),
                said.lines().toList());
    }

    /** Started in a JVM of its own, under the locale the test gives it: says the character set
     *  that JVM reads names in, then each source it read. */
    public static final class ReadTreeUnderTheLocaleItIsStartedIn {
        public static void main(String[] args) throws IOException {
            System.out.println(System.getProperty("sun.jnu.encoding"));
            for (CompilationSources.SourceFile read : CompilationSources.readTree(Path.of(args[0]))) {
                System.out.println(read.path());
            }
        }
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
