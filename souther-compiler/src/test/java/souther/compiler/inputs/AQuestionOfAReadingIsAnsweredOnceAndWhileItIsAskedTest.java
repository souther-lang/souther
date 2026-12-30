package souther.compiler.inputs;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.RuleReadings;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A question of a reading is answered the first time it is asked, under the question and what is
 * asked together; and what is needed to make an analysis is had while a question is being answered
 * and at no other time.
 */
class AQuestionOfAReadingIsAnsweredOnceAndWhileItIsAskedTest {

    private record About(int number) {}

    private static InputDomain inputs;
    private static Compilation compilation;

    @BeforeAll
    static void aModel() {
        compilation = ACompiledModel.checks(Compilation.ofSource("""
                module w1
                behavior m : (n: Int) -> Int
                let m (n) = n
                """, "Main"));
        inputs = compilation.db().ask(new Adequacy.Inputs("w1")).value().get("m");
    }

    private static InputReading reading() {
        return inputs.reading(RuleReadings.of(compilation, "w1"));
    }

    @Test
    void theAnswerIsHandedToWhoeverAsksAfterTheSameThing() {
        InputReading read = reading();
        ReadingQuestion<About, Object> question = new ReadingQuestion<>((_, _) -> new Object());
        assertSame(read.settled(question, new About(1)), read.settled(question, new About(1)));
    }

    @Test
    void twoQuestionsAskedOfOneThingHaveAnAnswerEach() {
        InputReading read = reading();
        ReadingQuestion<About, String> inWords = new ReadingQuestion<>((_, _) -> "one");
        ReadingQuestion<About, Integer> inNumbers =
                new ReadingQuestion<>((asked, _) -> asked.number());
        assertEquals("one", read.settled(inWords, new About(1)));
        assertEquals(1, read.settled(inNumbers, new About(1)));
    }

    @Test
    void whatSaysAQuestionIsBeingAnsweredSaysNothingOnceItIs() {
        InputReading read = reading();
        ReadingQuestion<About, InputReading.Answering> question =
                new ReadingQuestion<>((_, by) -> by);
        InputReading.Answering kept = read.settled(question, new About(1));
        assertThrows(IllegalStateException.class, kept::read);
    }

    private static final ReadingQuestion<About, Object> OF_ITSELF =
            new ReadingQuestion<>((asked, by) -> askedAgain(asked, by));

    private static Object askedAgain(About asked, InputReading.Answering by) {
        return by.read().settled(OF_ITSELF, asked);
    }

    @Test
    void anAnswerWaitingForItselfIsRefused() {
        InputReading read = reading();
        assertThrows(IllegalStateException.class, () -> read.settled(OF_ITSELF, new About(1)));
    }
}
