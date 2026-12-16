package souther.cli.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * A directory of backends is read for its jars, and whatever else is in it is no reason to refuse
 * them. A name that does not read back as the file it was found as is passed over unless it is
 * named as a jar, and refused if it is: a backend is what is there under that name, and that name
 * as text is another file or none.
 */
class ABackendDirectoryIsReadForItsJarsAloneTest {

    /** A name that is not the character set can be made here and is read as no character. */
    private static final boolean NAMES_THAT_ARE_NOT_THE_CHARACTER_SET =
            System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("linux")
                    && byteFFIsNoCharacterIn(System.getProperty("sun.jnu.encoding"));

    @Test
    void aFileThatIsNoJarIsPassedOverWhateverItIsCalled(@TempDir Path directory) throws Exception {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        make(directory, "touch \"notes$b.txt\"");

        Backends.Lookup found = new Backends(List.of(directory)).find("wasm", "0.5.1");

        assertInstanceOf(Backends.Absent.class, found);
    }

    @Test
    void aJarWhoseNameDoesNotReadBackIsRefused(@TempDir Path directory) throws Exception {
        assumeTrue(NAMES_THAT_ARE_NOT_THE_CHARACTER_SET, "no such name can be made here");
        make(directory, "touch \"souther-wasm$b.jar\"");

        Backends.Refused refused = assertThrows(Backends.Refused.class,
                () -> new Backends(List.of(directory)).find("wasm", "0.5.1"));

        assertEquals("cli.backend.directory", refused.key());
        assertTrue(String.valueOf(refused.arguments()[1]).contains("cannot read back"),
                List.of(refused.arguments()).toString());
    }

    /** Runs {@code command} in {@code directory} with {@code $b} the byte 0xFF, since Java makes a
     *  name only from text. */
    private static void make(Path directory, String command) throws Exception {
        Process made = new ProcessBuilder("sh", "-c",
                "cd \"$1\" && b=\"$(printf '\\377')\" && " + command, "sh", directory.toString())
                .redirectErrorStream(true).start();
        String said = new String(made.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, made.waitFor(), "Linux takes any bytes in a name: " + said);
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
