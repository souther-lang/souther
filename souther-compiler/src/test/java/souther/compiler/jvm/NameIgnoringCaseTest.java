package souther.compiler.jvm;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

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

    /**
     * What {@code Spellings} answers is what the rule says of the names held, read off the names
     * themselves with no index: for every three names of one or two parts over two letters in
     * two cases, held in every order, and every name asked about. So no answer depends on the
     * order names were held in, on which of two spellings came first, or on what was asked
     * before, and a name is found under the spelling it was held in and no other.
     */
    @Test
    void whatIsAnsweredIsWhatTheRuleSaysOfTheNamesHeld() {
        List<String> parts = List.of("a", "A", "b");
        List<String> names = new ArrayList<>(parts);
        for (String outer : parts) {
            for (String inner : parts) {
                names.add(outer + "." + inner);
            }
        }
        for (String first : names) {
            for (String second : names) {
                for (String third : names) {
                    List<String> held = List.of(first, second, third);
                    NameIgnoringCase.Spellings<Integer> spelled =
                            new NameIgnoringCase.Spellings<>('.');
                    for (int i = 0; i < held.size(); i++) {
                        spelled.hold(held.get(i), i);
                    }
                    for (String asked : names) {
                        assertEquals(firstToHold(asked, held), spelled.holderOf(asked),
                                () -> asked + " among " + held);
                    }
                    for (String asked : held) {
                        assertEquals(apartOf(asked, held), spelled.apartOf(asked),
                                () -> asked + " among " + held);
                    }
                }
            }
        }
    }

    /** The names {@code name} is under, from the outermost in, and then {@code name}. */
    private static List<String> onTheWayTo(String name) {
        List<String> way = new ArrayList<>();
        for (int at = name.indexOf('.'); at >= 0; at = name.indexOf('.', at + 1)) {
            way.add(name.substring(0, at));
        }
        way.add(name);
        return way;
    }

    /** Which of {@code held} first held {@code name}, itself or as a name it is under. */
    private static Integer firstToHold(String name, List<String> held) {
        for (int i = 0; i < held.size(); i++) {
            if (onTheWayTo(held.get(i)).contains(name)) {
                return i;
            }
        }
        return null;
    }

    /** The rule, with no index: the outermost name on the way that another spelling is held of. */
    private static NameIgnoringCase.Spellings.Apart<Integer> apartOf(String name,
                                                                    List<String> held) {
        for (String mine : onTheWayTo(name)) {
            for (String holder : held) {
                for (String other : onTheWayTo(holder)) {
                    if (!other.equals(mine) && other.equalsIgnoreCase(mine)) {
                        return new NameIgnoringCase.Spellings.Apart<>(mine, other,
                                firstToHold(other, held));
                    }
                }
            }
        }
        return null;
    }

    /** A letter composed and the same letter with its accent apart are two names to this rule. */
    @Test
    void howALetterIsComposedIsNotCase() {
        assertNotEquals(NameIgnoringCase.keyOf("café"), NameIgnoringCase.keyOf("café"));
    }
}
