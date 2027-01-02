package souther.compiler.partition;

import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.AnswerAsAnInput;
import souther.compiler.meaning.AnswersOfADependency;
import souther.compiler.meaning.Proposition;

import java.util.List;

/**
 * What one condition of a rule asks of an answer a row stands a dependency in with.
 *
 * <p>The other half of what a way states. {@link WayToTheBorder} says what the input has to be for
 * a row to take a way, in the vocabulary of the input's terms; this says what a dependency has to
 * answer for the same way, in the vocabulary of what a row may pin one to. Two vocabularies because
 * the two are different licences — what a search may assume about the input is not what a row may
 * write for a dependency — and read off the same conditions so that neither can come to say
 * something the other did not.
 *
 * <p><b>The place inside the answer, and not the answer alone.</b> A body deciding on two fields of
 * one answer asks two things of it, and a demand stopping at the answer would run them together
 * after which a row could be composed satisfying one of them.
 *
 * <p>Nothing here says a value can be found. A demand says what a value would have to be; whether
 * one can be composed is settled by composing it.
 */
public sealed interface AnswerDemand {

    /** The answers this is about: every one it relates, and not which value may stand for them. */
    AnswersOfADependency of();

    /** Which question a report about the condition this came from asks for its place. */
    ConditionReportAnchor anchor();

    /**
     * The answer, at a place inside it, read as one of its cases.
     *
     * @param at the fields read off the answer to reach what was forked on, in the order they are
     *           written. Empty where the fork is on the answer itself
     */
    record ACase(AnswersOfADependency of, ConditionReportAnchor anchor, List<TermPath.Step> at,
                 CasesLeft to) implements AnswerDemand {

        public ACase {
            if (of == null || anchor == null || at == null || to == null) {
                throw new IllegalArgumentException("a case asked of an answer is some case");
            }
            at = List.copyOf(at);
        }
    }

    /** The answer, at a place inside it, read for its truth. */
    record ATruth(AnswersOfADependency of, ConditionReportAnchor anchor, List<TermPath.Step> at,
                  boolean held) implements AnswerDemand {

        public ATruth {
            if (of == null || anchor == null || at == null) {
                throw new IllegalArgumentException("a truth asked of an answer is of something");
            }
            at = List.copyOf(at);
        }
    }

    /**
     * A statement about what the answers of one dependency hold, as it has to come out of a value composed for it.
     *
     * <p>What some element of a container the answer holds meets, or what its count comes to: more
     * than one comparison, truth or case, and said whole. The reading of what a statement asks of
     * a row is the one a statement about the input has, so what is carried is the statement and
     * not a second vocabulary for what it asks.
     *
     * <p>Of one dependency and the input beside it. A number of the input it names is put at a value
     * before the answer is composed, and the row is held to the same statement with that value in
     * ({@link AnswerAsAnInput#ofTheRow}); a statement that also names an
     * answer of a second dependency is one about the pair, for the reason a comparison over them
     * is, and is not stated as a demand.
     *
     * @param statement   what has to hold, on the side the path took
     * @param readOnTheWay what the way took in of the same condition, read with the answer left
     *                     out: what the row is asked of it with the values in replaces these, and
     *                     only these, since another condition written alike is not this one
     */
    record AStatement(AnswersOfADependency of, ConditionReportAnchor anchor, Proposition statement,
                      List<OnTheWay.TakenIn> readOnTheWay)
            implements AnswerDemand {

        public AStatement {
            if (of == null || anchor == null || statement == null || readOnTheWay == null) {
                throw new IllegalArgumentException("a statement asked of an answer is some"
                        + " statement");
            }
            readOnTheWay = List.copyOf(readOnTheWay);
        }
    }
}
