package souther.compiler.meaning;

import souther.compiler.types.ValueName;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every answer of one dependency that something asked of a row is about.
 *
 * <p>Two answers are two evaluations ({@link InjectedAnswer}), and a condition relating them is about
 * both. Whether one value standing for the dependency can be all of them at once is no part of what
 * is asked: it is what composing that value finds out.
 *
 * @param dependency the one they are all answers of
 * @param answers    each of them, of which there is at least one
 */
public record AnswersOfADependency(ValueName.Behavior dependency, Set<InjectedAnswer> answers) {

    public AnswersOfADependency {
        answers = Collections.unmodifiableSet(new LinkedHashSet<>(answers));
        if (answers.isEmpty() || !answers.stream()
                .allMatch(each -> each.dependency().equals(dependency))) {
            throw new IllegalArgumentException(
                    "what is asked of " + dependency + " is asked of answers of it: " + answers);
        }
    }

    /**
     * What the dependency was asked for each of them: the arguments of each, told apart by what
     * they are and not by which evaluation was given them.
     *
     * <p>A value standing the dependency in is given by these and by nothing else — one value on a
     * row, one for each of these in a table — so two evaluations of one question are answered alike
     * whatever stands it in, and only answers to two questions may be told apart.
     */
    public Set<List<DecisionArgument>> questions() {
        return answers.stream().map(InjectedAnswer::arguments)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** The one answer {@code answer}. */
    public static AnswersOfADependency of(InjectedAnswer answer) {
        return new AnswersOfADependency(answer.dependency(), Set.of(answer));
    }

    /** {@code answers}, or null where there is none or they are of two dependencies. */
    public static AnswersOfADependency of(Collection<InjectedAnswer> answers) {
        return answers.stream().map(InjectedAnswer::dependency).distinct().count() == 1
                ? new AnswersOfADependency(answers.iterator().next().dependency(),
                        new LinkedHashSet<>(answers)) : null;
    }
}
