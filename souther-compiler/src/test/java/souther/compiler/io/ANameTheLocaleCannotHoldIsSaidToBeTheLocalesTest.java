package souther.compiler.io;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A name the JVM's character set for file names cannot hold is refused with that character set
 * named, and the locale to run under instead; a name it can hold is not refused for that reason.
 * The character set is fixed when the JVM starts, so it is handed in here rather than set.
 */
class ANameTheLocaleCannotHoldIsSaidToBeTheLocalesTest {

    private static final String JAPANESE = "conformance/catalog/$Behavior$現価を引く.class";

    @Test
    void aNameAsciiCannotHoldNamesTheCharacterSetAndAUtf8Locale() {
        String said = UnspellableNameException.of(JAPANESE, "ANSI_X3.4-1968").orElseThrow()
                .getMessage();

        assertTrue(said.contains("`" + JAPANESE + "`"), said);
        assertTrue(said.contains("ANSI_X3.4-1968"), said);
        assertTrue(said.contains("LC_ALL=C.UTF-8"), said);
    }

    @Test
    void aNameTheCharacterSetCanHoldIsNotRefusedForIt() {
        assertEquals(Optional.empty(), UnspellableNameException.of(JAPANESE, "UTF-8"));
        assertEquals(Optional.empty(), UnspellableNameException.of("a<b", "ANSI_X3.4-1968"));
    }

    @Test
    void aCharacterSetThatCannotBeReadIsNotWhyANameIsRefused() {
        assertEquals(Optional.empty(), UnspellableNameException.of(JAPANESE, null));
        assertEquals(Optional.empty(), UnspellableNameException.of(JAPANESE, "no such set"));
        assertEquals(Optional.empty(),
                UnspellableNameException.of(JAPANESE, "x-not-a-charset-here"));
    }
}
