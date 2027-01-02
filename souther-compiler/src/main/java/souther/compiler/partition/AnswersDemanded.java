package souther.compiler.partition;

import souther.compiler.meaning.DecisionArgument;
import souther.compiler.meaning.InjectedAnswer;
import souther.compiler.meaning.Proposition;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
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

    /**
     * What is asked of the answers of one dependency, and which value each answer is of.
     *
     * <p>What stands a dependency in is a value for each set of questions it answers alike: a row
     * writes one for all of them, and a table one for each. Either is looked for the same way, as
     * the values that together meet the demands.
     *
     * @param demands what is asked, in the order the way asks it
     * @param values  which value each answer the demands are about is, counting from nought
     */
    public record Asked(List<AnswerDemand> demands, Map<InjectedAnswer, Integer> values) {

        /** Nothing asked, which one value of any kind meets. */
        public static final Asked NOTHING = new Asked(List.of(), Map.of());

        public Asked {
            demands = List.copyOf(demands);
            values = Map.copyOf(values);
        }

        /** How many values there are to look for. */
        public int many() {
            return Math.max(1, (int) values.values().stream().distinct().count());
        }

        /** The same asked of one value, which every answer is. */
        public Asked ofOneValue() {
            return new Asked(demands, values.keySet().stream()
                    .collect(Collectors.toMap(each -> each, _ -> 0)));
        }

        /** The same, as the parts no demand relates: whatever meets each of them meets this. */
        public List<Asked> unrelated() {
            List<Set<Integer>> related = new ArrayList<>();
            for (AnswerDemand each : demands) {
                Set<Integer> here = new TreeSet<>(valuesOf(each));
                List<Set<Integer>> joined = related.stream()
                        .filter(had -> !Collections.disjoint(had, here)).toList();
                joined.forEach(here::addAll);
                related.removeAll(joined);
                related.add(here);
            }
            return related.stream().map(List::copyOf).map(of -> {
                Map<InjectedAnswer, Integer> out = new HashMap<>();
                values.forEach((answer, value) -> {
                    if (of.contains(value)) {
                        out.put(answer, of.indexOf(value));
                    }
                });
                return new Asked(demands.stream().filter(each -> of.containsAll(valuesOf(each)))
                        .toList(), out);
            }).toList();
        }

        private List<Integer> valuesOf(AnswerDemand demand) {
            return demand.of().answers().stream().map(values::get).toList();
        }
    }

    /** What is asked of each dependency, its answers to one question as a row puts it
     *  ({@link WhatARowAsks}) being one value. */
    public Map<ValueName.Behavior, Asked> ofEachDependency(WhatARowAsks onTheRow) {
        Map<ValueName.Behavior, List<AnswerDemand>> demands = new LinkedHashMap<>();
        stated.forEach(each -> demands.computeIfAbsent(each.of().dependency(),
                _ -> new ArrayList<>()).add(each));
        Map<ValueName.Behavior, Asked> out = new LinkedHashMap<>();
        demands.forEach((dependency, asked) -> {
            List<List<DecisionArgument>> told = new ArrayList<>();
            Map<InjectedAnswer, Integer> values = new HashMap<>();
            asked.forEach(each -> each.of().answers().forEach(answer ->
                    values.computeIfAbsent(answer,
                            _ -> onTheRow.question(answer.arguments(), told))));
            out.put(dependency, new Asked(asked, values));
        });
        return out;
    }
}
