package souther.compiler.numeric;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What {@link NumbersReached} answers about some positions is what the whole domain answers, with
 * the same rules said of each between one question and the next.
 *
 * <p>Held over every choice of a few rules that fall into several parts, leave nothing in one part,
 * or join two — and rules said after that join parts the domain held apart.
 */
class NumbersReachedAnswerWhatTheWholeDomainWouldTest {

    private record Rule(LinearForm<String> form, Rel rel) {}

    private static final Map<String, NumberSpace> SPACES = Map.of(
            "a", NumberSpace.spacedOnly(Granularity.DISCRETE),
            "b", NumberSpace.spacedOnly(Granularity.DISCRETE),
            "c", NumberSpace.spacedOnly(Granularity.DISCRETE));

    private static final List<Rule> HELD = List.of(
            new Rule(of("a", 0), Rel.GE),
            new Rule(difference("a", "b"), Rel.LE),
            new Rule(of("b", 5), Rel.LE),
            new Rule(of("c", 3), Rel.EQ),
            new Rule(of("c", 4), Rel.GE));

    private static final List<Rule> SAID = List.of(
            new Rule(of("a", 2), Rel.GE),
            new Rule(difference("b", "c"), Rel.LE),
            new Rule(difference("a", "c"), Rel.EQ),
            new Rule(of("b", 1), Rel.LE));

    private static final List<LinearForm<String>> ASKED = List.of(
            of("a", 2), of("b", 3), of("c", 3), difference("a", "b"), difference("a", "c"));

    @Test
    void everyQuestionBetweenOneRuleAndTheNextIsAnsweredAsTheWholeDomainAnswersIt() {
        int narrower = 0;
        for (int held = 0; held < 1 << HELD.size(); held++) {
            NumericDomain<String> whole = NumericDomain.<String>top(CanonicalOrder.asTheyAreSpelled())
                    .told(SPACES);
            for (Rule rule : chosen(HELD, held)) {
                whole = whole.assume(rule.form(), rule.rel(), SPACES);
            }
            // Each rule said first by one of the two and last by the other.
            for (List<Rule> said : List.of(SAID, SAID.reversed())) {
                NumbersReached<String> reached = new NumbersReached<>(whole);
                NumericDomain<String> all = whole;
                for (Rule rule : said) {
                    all = all.assume(rule.form(), rule.rel(), SPACES);
                    reached.take(rule.form(), rule.rel(), SPACES);
                    narrower += asked(all, reached);
                }
            }
        }
        assertTrue(narrower > 0, "every question was asked of the whole domain");
    }

    /** Holds each question to the whole domain, answering how many were asked of fewer rules. */
    private static int asked(NumericDomain<String> all, NumbersReached<String> reached) {
        int narrower = 0;
        for (LinearForm<String> form : ASKED) {
            NumericDomain<String> here = reached.over(form.coefs().keySet());
            assertEquals(all.boundsOf(form), here.boundsOf(form),
                    () -> form + " under " + all.rulesRead());
            for (Rel rel : Rel.values()) {
                assertEquals(all.entails(form, rel), here.entails(form, rel),
                        () -> form + " " + rel + " under " + all.rulesRead());
            }
            if (here.rulesRead().size() < all.rulesRead().size()) {
                narrower++;
            }
        }
        return narrower;
    }

    private static List<Rule> chosen(List<Rule> rules, int which) {
        List<Rule> out = new ArrayList<>();
        for (int at = 0; at < rules.size(); at++) {
            if ((which >> at & 1) == 1) {
                out.add(rules.get(at));
            }
        }
        return out;
    }

    private static LinearForm<String> of(String position, long less) {
        return LinearForm.atomMinusConstant(position, ExactRatio.of(less));
    }

    private static LinearForm<String> difference(String one, String other) {
        return LinearForm.<String>atom(one).minus(LinearForm.<String>atom(other)).orNull();
    }
}
