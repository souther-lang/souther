package souther.compiler.jvm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Two names a file system that ignores case keeps as one file have one key, and two it keeps apart
 * have two.
 */
class CaseIgnoringFileSystemTest {

    @Test
    void namesThatDifferOnlyInCaseHaveOneKey() {
        assertEquals(CaseIgnoringFileSystem.keyOf("demo.Admit"),
                CaseIgnoringFileSystem.keyOf("demo.admit"));
        assertEquals(CaseIgnoringFileSystem.keyOf("shop"), CaseIgnoringFileSystem.keyOf("SHOP"));
    }

    /** Where one capital has two small letters, or one small letter has two capitals. */
    @Test
    void lettersWhoseCaseIsNotOneToOneHaveOneKey() {
        assertEquals(CaseIgnoringFileSystem.keyOf("σample"), CaseIgnoringFileSystem.keyOf("ςample"));
        assertEquals(CaseIgnoringFileSystem.keyOf("σample"), CaseIgnoringFileSystem.keyOf("Σample"));
        assertEquals(CaseIgnoringFileSystem.keyOf("ßumme"), CaseIgnoringFileSystem.keyOf("ẞumme"));
        assertEquals(CaseIgnoringFileSystem.keyOf("k"), CaseIgnoringFileSystem.keyOf("K"));
    }

    @Test
    void namesThatDifferInMoreThanCaseHaveTwoKeys() {
        assertNotEquals(CaseIgnoringFileSystem.keyOf("Admit"), CaseIgnoringFileSystem.keyOf("Admits"));
        assertNotEquals(CaseIgnoringFileSystem.keyOf("引当"), CaseIgnoringFileSystem.keyOf("引当て"));
    }
}
