package souther.compiler.partition;

import souther.compiler.meaning.DecisionArgument;
import souther.compiler.meaning.InjectedAnswer;
import souther.compiler.meaning.Proposition;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a way through a body asks of the answers a row stands its dependencies in with.
 *
 * <p>Both halves, for the reason {@link WayToTheBorder} keeps both of its: what was stated is what a
 * search composes an answer against, and what could not be stated is a condition a value standing a
 * dependency in was not composed against. Split apart, "the way asks nothing of any answer" and
 * "everything it asks was stated" come out as the same empty answer, and only the second is a way a
 * composed row reaches.
 *
 * <p><b>Neither half is a gate.</b> Whether a value can be composed for what was stated is settled
 * by composing it, two stages further on, and nothing here knows the answer. What this says is what
 * the reading of the way came to, which travels as an account beside whatever the composition then
 * came to rather than deciding in advance that there is nothing to try.
 *
 * <p><b>And which conditions this side answered for is its own answer.</b> The reading over the
 * input declines every condition about an answer, so an account of what a row was composed without
 * has to know which of those declines this side has something to say about. What joins the two is
 * the condition, which the reading names ({@link ConditionOccurrence}) — a helper expanded twice
 * puts two conditions in a body and a report sends a reader to the one place either is written, so
 * a join on where they are reported would answer for one of them with what became of the other.
 *
 * @param stated   the demands, in the order the walk met the conditions they came from
 * @param declined the conditions about an answer that this has no way of stating, each saying where
 *                 a report about it asks for its place and what stopped it
 * @param takenUp  which conditions of the reading this side answered for, named the way the reading
 *                 names a condition. Held rather than worked out from the two lists above, because
 *                 what those carry is where a report about a condition points, and where is not
 *                 which: one condition an author wrote stands once per call of the helper holding
 *                 it, and every one of them is reported at the one place it is written
 * @param read     each condition some part of which is stated, as the way took it in: once for a
 *                 condition, however many demands came of it
 */
public record AnswersDemanded(List<AnswerDemand> stated,
                              List<DemandGap.Unstated> declined,
                              Set<ConditionOccurrence> takenUp,
                              List<AsReadOnTheWay> read) {

    /**
     * One condition as the way took it in, its answers left out.
     *
     * <p>Where the row is asked one of the statements with values in, that replaces what the same
     * statement put on the way and nothing else: not what another of them did, and not what
     * another condition written alike did.
     *
     * @param together the statements that have to hold together for the condition to come out as
     *                 it did
     * @param entries  what reading them put on the way
     */
    public record AsReadOnTheWay(List<Proposition> together, List<OnTheWay.TakenIn> entries) {

        public AsReadOnTheWay {
            together = List.copyOf(together);
            entries = List.copyOf(entries);
        }
    }

    /** A way that asks nothing of any answer, which is what a body deciding on its input alone
     *  states. */
    public static final AnswersDemanded NOTHING =
            new AnswersDemanded(List.of(), List.of(), Set.of(), List.of());

    public AnswersDemanded {
        stated = List.copyOf(stated);
        declined = List.copyOf(declined);
        takenUp = Set.copyOf(takenUp);
        read = List.copyOf(read);
    }

    /** The demands of each dependency, and of those the ones that ask one value to answer the same
     *  questions as a row puts them ({@link WhatARowAsks}), in the order those were first asked. */
    public Map<ValueName.Behavior, Map<Set<List<DecisionArgument>>, List<AnswerDemand>>>
            byWhatIsAsked(WhatARowAsks onTheRow) {
        Map<ValueName.Behavior, Map<Set<List<DecisionArgument>>, List<AnswerDemand>>> out =
                new LinkedHashMap<>();
        Map<ValueName.Behavior, List<List<DecisionArgument>>> questions = new HashMap<>();
        for (AnswerDemand each : stated) {
            List<List<DecisionArgument>> told =
                    questions.computeIfAbsent(each.of().dependency(), _ -> new ArrayList<>());
            Set<List<DecisionArgument>> asked = each.of().answers().stream()
                    .map(InjectedAnswer::arguments).map(one -> onTheRow.question(one, told))
                    .collect(Collectors.toUnmodifiableSet());
            out.computeIfAbsent(each.of().dependency(), _ -> new LinkedHashMap<>())
                    .computeIfAbsent(asked, _ -> new ArrayList<>()).add(each);
        }
        return out;
    }
}
