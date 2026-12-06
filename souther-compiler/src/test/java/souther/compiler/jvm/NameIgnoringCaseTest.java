package souther.compiler.jvm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

    /**
     * Every name under a name that is spelled two ways is answered for: the first under it and
     * each one after, and under the spelling that came first as under the one that came second.
     * The answer is of what is held and not of what was asked before. A name of one spelling
     * throughout is answered with nothing however often its parent is met.
     */
    @Test
    void everyNameUnderANameSpelledTwoWaysIsAnsweredFor() {
        NameIgnoringCase.Spellings<String> spelled = new NameIgnoringCase.Spellings<>('.');
        NameIgnoringCase.Spellings.Apart<String> later =
                new NameIgnoringCase.Spellings.Apart<>("Shop", "shop", "a");

        assertNull(spelled.hold("shop.order.a", "a"));
        assertNull(spelled.hold("shop.order.b", "b"));
        assertEquals(later, spelled.hold("Shop.customer.a", "c"));
        assertEquals(later, spelled.hold("Shop.customer.b", "d"));
        assertEquals(later, spelled.hold("Shop.customer.inner.c", "e"));
        assertEquals(new NameIgnoringCase.Spellings.Apart<>("shop", "Shop", "c"),
                spelled.hold("shop.order.f", "f"), "the first spelling is apart from the second");
        assertEquals(new NameIgnoringCase.Spellings.Apart<>("SHOP", "shop", "a"),
                spelled.hold("SHOP", "g"));
        assertEquals("a", spelled.holderOf("shop.order"));
        assertEquals("c", spelled.holderOf("Shop"));
        assertNull(spelled.holderOf("shop.Order"));
    }

    /** A letter composed and the same letter with its accent apart are two names to this rule. */
    @Test
    void howALetterIsComposedIsNotCase() {
        assertNotEquals(NameIgnoringCase.keyOf("café"), NameIgnoringCase.keyOf("café"));
    }
}
