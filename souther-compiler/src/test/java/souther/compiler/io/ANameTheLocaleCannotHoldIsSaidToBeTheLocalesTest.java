package souther.compiler.io;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A path the file system refuses because the JVM's character set for file names cannot hold it is
 * refused with that character set named, and the locale to run under instead. The character set is
 * fixed when the JVM starts, so it is handed in here rather than set.
 */
class ANameTheLocaleCannotHoldIsSaidToBeTheLocalesTest {

    private static final String JAPANESE = "conformance/catalog/$Behavior$現価を引く.class";

    @Test
    void aNameAsciiCannotHoldNamesTheCharacterSetAndAUtf8Locale() {
        String said = ConfinedTree.notAPath(JAPANESE, "ANSI_X3.4-1968");

        assertTrue(said.contains("`" + JAPANESE + "`"), said);
        assertTrue(said.contains("ANSI_X3.4-1968"), said);
        assertTrue(said.contains("LC_ALL=C.UTF-8"), said);
    }

    @Test
    void aNameTheCharacterSetCanHoldIsRefusedForWhatItIs() {
        assertEquals("not a path: `" + JAPANESE + "`", ConfinedTree.notAPath(JAPANESE, "UTF-8"));
        assertEquals("not a path: `a<b`", ConfinedTree.notAPath("a<b", "ANSI_X3.4-1968"));
    }

    @Test
    void aCharacterSetThatCannotBeReadIsNotNamed() {
        assertEquals("not a path: `" + JAPANESE + "`", ConfinedTree.notAPath(JAPANESE, null));
        assertEquals("not a path: `" + JAPANESE + "`",
                ConfinedTree.notAPath(JAPANESE, "no such set"));
        assertEquals("not a path: `" + JAPANESE + "`",
                ConfinedTree.notAPath(JAPANESE, "x-not-a-charset-here"));
    }
}
