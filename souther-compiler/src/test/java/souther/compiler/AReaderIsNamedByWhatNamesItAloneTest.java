package souther.compiler;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A name a test writes a reader down with is read as one method, or is an error of the test's. */
class AReaderIsNamedByWhatNamesItAloneTest {

    /** Two readers of one name, and one of a name of its own. */
    static final class Readers {

        static void of(String stated) {}

        static void of(String stated, Map<String, String> beside) {}

        static void alone(String stated) {}
    }

    private static final String READERS = "AReaderIsNamedByWhatNamesItAloneTest$Readers.";

    private static Method method(String name, Class<?>... parameters) {
        try {
            return Readers.class.getDeclaredMethod(name, parameters);
        } catch (NoSuchMethodException missing) {
            throw new AssertionError(missing);
        }
    }

    private static final Method ONE = method("of", String.class);
    private static final Method OTHER = method("of", String.class, Map.class);
    private static final List<Method> ALL = List.of(ONE, OTHER, method("alone", String.class));

    @Test
    void aNameOfOneMethodNamesIt() {
        assertEquals(method("alone", String.class),
                ReadersOfAGraph.theOneNamed(READERS + "alone", ALL));
    }

    @Test
    void aNameOfTwoNamesNeitherWithoutTheirParameters() {
        assertThrows(AssertionError.class,
                () -> ReadersOfAGraph.theOneNamed(READERS + "of", ALL));
        assertEquals(ONE, ReadersOfAGraph.theOneNamed(READERS + "of(String)", ALL));
        assertEquals(OTHER, ReadersOfAGraph.theOneNamed(READERS + "of(String, Map)", ALL));
    }

    @Test
    void aNameOfNoMethodIsAnError() {
        assertThrows(AssertionError.class,
                () -> ReadersOfAGraph.theOneNamed(READERS + "gone", ALL));
    }

    @Test
    void whatOneOfTwoDidIsNotWhatTheOtherDid() {
        assertNotEquals(new ReadersOfAGraph.Asked(ONE, "chain"),
                new ReadersOfAGraph.Asked(OTHER, "chain"));
    }
}
