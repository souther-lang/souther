package souther.compiler.jvm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Two names that differ only in case have one key, and two that differ in more have two. What is
 * held to is the language's own rule, and how a letter is composed is no part of it.
 */
class NameIgnoringCaseTest {

    @Test
    void namesThatDifferOnlyInCaseHaveOneKey() {
        assertEquals(NameIgnoringCase.keyOf("demo.Admit"), NameIgnoringCase.keyOf("demo.admit"));
        assertEquals(NameIgnoringCase.keyOf("shop"), NameIgnoringCase.keyOf("SHOP"));
    }

    /** Where one capital has two small letters, or one small letter has two capitals. */
    @Test
    void lettersWhoseCaseIsNotOneToOneHaveOneKey() {
        assertEquals(NameIgnoringCase.keyOf("σample"), NameIgnoringCase.keyOf("ςample"));
        assertEquals(NameIgnoringCase.keyOf("σample"), NameIgnoringCase.keyOf("Σample"));
        assertEquals(NameIgnoringCase.keyOf("ßumme"), NameIgnoringCase.keyOf("ẞumme"));
        assertEquals(NameIgnoringCase.keyOf("k"), NameIgnoringCase.keyOf("K"));
    }

    @Test
    void namesThatDifferInMoreThanCaseHaveTwoKeys() {
        assertNotEquals(NameIgnoringCase.keyOf("Admit"), NameIgnoringCase.keyOf("Admits"));
        assertNotEquals(NameIgnoringCase.keyOf("引当"), NameIgnoringCase.keyOf("引当て"));
    }

    /** A letter composed and the same letter with its accent apart are two names to this rule. */
    @Test
    void howALetterIsComposedIsNotCase() {
        assertNotEquals(NameIgnoringCase.keyOf("café"), NameIgnoringCase.keyOf("café"));
    }
}
