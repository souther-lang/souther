package souther.compiler.partition;

import souther.compiler.meaning.AnswerAsAnInput;
import souther.compiler.meaning.AnswersOfADependency;
import souther.compiler.meaning.DecisionAtom;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Proposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The conditions one way through a body consulted, in the order it met them.
 *
 * <p>What a decision rule is made of, as the reading of the ways writes a path. Held as a value
 * because two ways that consulted the same distinctions and got the same answers are one way — which
 * is what lets the reading count what the body does rather than how it got there.
 *
 * <p><b>One column per distinction, however often the path meets it.</b> A body asking one thing
 * twice states one distinction, and a column apiece would admit an assignment where it holds and
 * does not. So a second reading of a column already on the path is that column consulted again
 * where it agrees — one column, with where each consultation was and what it was read off — and the
 * whole path is refused where it does not — a path assuming a proposition both ways is a
 * contradiction rather than a rule, and refusing it here is what the reading of the ways does with
 * one.
 */
final class DecisionPath {

    /** A path that has consulted nothing, which is what a value nothing forks arrives by. */
    static final DecisionPath NOWHERE = new DecisionPath(List.of());

    private final List<Consulted> consulted;

    private final List<PassedConstruction> passed;

    /** What this path is as a way: the rule, and the constructions in no order. */
    private final Way way;

    /**
     * What tells two paths apart: the rule they are, and the constructions they go through taken
     * together in no order. Its own value so that what a path is compared by and what a register
     * of ways is keyed by are one definition.
     */
    record Way(DecisionRule rule, Set<PassedConstruction> passed) {

        Way {
            passed = Set.copyOf(passed);
        }
    }

    /**
     * The rule this path is, made once.
     *
     * <p>Held rather than worked out per call, which is why this is a class and not a record. What
     * tells two paths apart is the rule, so the walk that gathers the ways asks for it once per
     * candidate per way already gathered — and a rule built from the columns each time made the
     * cost of reading one body's ways grow with their square.
     *
     * <p>Made in the constructor rather than on first use. The value is what this is, and a field
     * filled later is a value that answers differently before and after somebody asks.
     */
    private final DecisionRule rule;

    /**
     * A path that consulted each of {@code consulted}'s conditions once: a condition met again on
     * the way is the one column met again ({@link Consulted#again}), so a list naming one twice is
     * refused. What a path's rule holds is then exactly the conditions it lists, which is what
     * {@link #and} asks of the rule in place of looking through the list.
     */
    DecisionPath(List<Consulted> consulted) {
        this(consulted, List.of());
    }

    /**
     * The same, going through {@code passed} as well: the constructions on the way, each once, in
     * the order the way met them. They are no columns, so the rule is the conditions alone; and
     * they are what a run along the path has to get past, so two paths are one only where they go
     * through the same ones.
     */
    DecisionPath(List<Consulted> consulted, List<PassedConstruction> passed) {
        this.consulted = List.copyOf(consulted);
        this.passed = List.copyOf(new LinkedHashSet<>(passed));
        Map<DecisionCondition, DecidedCondition> vector = new LinkedHashMap<>();
        for (Consulted each : this.consulted) {
            if (vector.put(each.answer().condition(), each.answer()) != null) {
                throw new IllegalArgumentException("a path consults " + each.answer().condition()
                        + " once, however often it is met");
            }
        }
        this.rule = new DecisionRule(vector);
        this.way = new Way(rule, Set.copyOf(this.passed));
    }

    /** What this path is as a way ({@link Way}). */
    Way way() {
        return way;
    }

    /** The conditions this path consulted, in the order it met them. */
    List<Consulted> consulted() {
        return consulted;
    }

    /** The constructions this path goes through, in the order it met them. */
    List<PassedConstruction> passed() {
        return passed;
    }

    /** Everything a row composed along this path has to satisfy of the input: what each condition
     *  consulted states, and what getting past each construction does. */
    List<OnTheWay> stated() {
        List<OnTheWay> out = new ArrayList<>();
        consulted.forEach(each -> out.addAll(each.states()));
        passed.forEach(each -> out.addAll(each.states()));
        return out;
    }

    /**
     * One condition this path consulted: what it came out as, every place a run through it is
     * seen on the way, and what it states about the input.
     *
     * <p>Only the first is part of what the path is. Which distinctions a rule turns on is what
     * tells it from another rule; where each of them is written is what joins it to a run, and what
     * it states is what a search composes a row against.
     *
     * <p><b>One column, met as often as the way meets it.</b> A helper called twice on one way asks
     * one thing twice: one distinction of the rule, consulted at two calls. The column is one, and
     * what each consultation was is kept beside it — dropped, a rule through both calls would be
     * described by one of them.
     *
     * @param seen   every place a run through the condition is seen on the way, in the order the
     *               way met them; never empty. The first is where the column is witnessed, since
     *               a run that took the way went through it there
     * @param states the condition in the words a composer of a row already works from, so that a
     *               column of a decision table and the region a row for it is looked for in cannot
     *               be read off two accounts of one comparison. As many as the condition asks of a
     *               row — every element of a list meeting two things is two relations and one
     *               column — and all of them about the one condition
     * @param said   which copies of the model's code each of {@code states} was read off, told
     *               where the condition was read, at every place it was consulted
     * @param cases  what a row has to be, beside the way, to be evidence of a case the condition's
     *               statement draws inside itself. One column asks one thing, so these are the
     *               first consultation's
     */
    record Consulted(DecidedCondition answer, List<ShownBy> seen, List<OnTheWay> states,
                     SaidOnTheWay said, List<CaseWay> cases) {

        Consulted {
            cases = List.copyOf(cases);
            if (answer == null || seen == null || seen.isEmpty() || states == null
                    || states.isEmpty() || said == null) {
                throw new IllegalArgumentException("a condition a path consulted is an answer,"
                        + " where it is seen, what it states and what that was read off");
            }
            seen = List.copyOf(seen);
            states = List.copyOf(states);
        }

        /** The condition consulted once, seen at {@code shown}, drawing the cases {@code cases}. */
        Consulted(DecidedCondition answer, ShownBy shown, List<OnTheWay> states,
                  SaidOnTheWay said, List<CaseWay> cases) {
            this(answer, List.of(shown), states, said, cases);
        }

        /** Where the column is witnessed: the first place the way met it. */
        ShownBy shown() {
            return seen.getFirst();
        }

        /**
         * The same column, consulted again as {@code more} was.
         *
         * <p>What it states is what it states the first time — one column asks one thing — and
         * what each consultation was read off is told of it, entry for the entry it asked the
         * first time ({@link SaidOnTheWay#retold}), so a gap about it names every call that asked
         * it.
         */
        Consulted again(Consulted more) {
            // Consulted again as itself it is told of no place and no copy it was not already, and
            // telling it walks every entry on the way to find that out.
            if (more == this) {
                return this;
            }
            List<ShownBy> places = new ArrayList<>(seen);
            more.seen.stream().filter(each -> !places.contains(each)).forEach(places::add);
            return new Consulted(answer, places, states,
                    said.retold(states, more.states, more.said), cases);
        }

        /** Where a report about the condition asks for its place, which every entry for it
         *  shares. */
        ConditionReportAnchor anchor() {
            return states.getFirst().anchor();
        }
    }

    /** This path with {@code answer} on it, or null where the path already answers that column the
     *  other way. */
    DecisionPath and(DecidedCondition answer, ShownBy shown, List<OnTheWay> states,
                     SaidOnTheWay said, List<CaseWay> cases) {
        return and(new DecisionPath(List.of(new Consulted(answer, shown, states, said, cases))));
    }

    /**
     * Two paths are one where they are the same rule.
     *
     * <p>Which is what the reading of the ways asks of a path: two that stand for the same way are
     * equal, so a way found twice is one way. What a rule is is its columns and what each came out
     * as — {@link DecisionRule}'s answer, and asked of it rather than worked out again here, so
     * that a path and the rule it is cannot be told apart by different rules.
     *
     * <p>Which makes it the order-independent answer the rule is. The order the walk met the
     * conditions in is kept for a reader and is no part of what a rule is: two ways that consulted
     * the same distinctions and got the same answers are one rule whatever order they met them in,
     * and holding them apart by that order would count what the reading did rather than what the
     * body does.
     *
     * <p>And the constructions it goes through, taken together in no order for the same reason.
     * They are no part of the rule, and two ways of one rule through different constructions ask
     * different things of a row.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof DecisionPath that && way.equals(that.way);
    }

    @Override
    public int hashCode() {
        return way.hashCode();
    }

    /**
     * Each condition this path consulted, with what it states about the input and asks of the
     * answers, in the order the walk met them.
     *
     * <p>What a rule's way states and asks is these one after another; kept apart here, so that what
     * a search goes without can be traced to the condition that said it.
     */
    List<RuleStep> steps() {
        List<RuleStep> out = new ArrayList<>();
        for (Consulted each : consulted) {
            AnswersDemanded demands = demands(each);
            out.add(new RuleStep(each.seen(), each.states(), demands,
                    each.said().asking(demands), each.cases()));
        }
        return List.copyOf(out);
    }

    /**
     * What one consulted condition asks of the answers a row stands the dependencies in with.
     *
     * <p>Read here, where what a condition came out as and where a report about it asks for its
     * place are one entry. Worked out from the rule alone, a demand would have no anchor and the
     * one it was given would be whichever the two lists happened to line up at.
     */
    private static AnswersDemanded demands(Consulted each) {
        Asked asked = asked(each);
        if (asked.ofTheInput()) {
            return AnswersDemanded.NOTHING;
        }
        List<DemandGap.Unstated> declined = asked.left() == null ? List.of()
                : List.of(new DemandGap.Unstated(each.anchor(), asked.left()));
        Set<ConditionOccurrence> takenUp = new LinkedHashSet<>();
        // Which condition it is, the way the reading names one, and taken off the walk's own entry
        // for the same consulted condition. A decline is the only entry that names one, and it is
        // the only entry this has anything to reconcile with: what the walk took in it took in, and
        // there is nothing there for the answer side to answer for.
        for (OnTheWay state : each.states()) {
            if (state instanceof OnTheWay.Declined left) {
                takenUp.add(left.condition());
            }
        }
        return new AnswersDemanded(asked.stated(), declined, takenUp, asked.read());
    }

    /**
     * What one consulted condition asks of the answers it is about.
     *
     * <p>What is stated and what is left beside one another, since a condition of several parts may
     * come to both: a part this cannot state is a shortfall of this reading, and the values standing
     * the dependencies in are asked the rest all the same. A condition about the input alone comes
     * to neither, and this side has nothing to say about it.
     *
     * @param stated what those values have to satisfy
     * @param left   why some part about an answer is not put to a composer, or null where every
     *               one is
     * @param read   the condition as the way took it in, where that is anything and some part of
     *               it is stated
     */
    private record Asked(List<AnswerDemand> stated, DemandGap.WhyNotStated left,
                         List<AnswersDemanded.AsReadOnTheWay> read) {

        private static final Asked OF_THE_INPUT = new Asked(List.of(), null, List.of());

        private Asked {
            stated = List.copyOf(stated);
        }

        private static Asked of(AnswerDemand demand) {
            return new Asked(List.of(demand), null, List.of());
        }

        private boolean ofTheInput() {
            return stated.isEmpty() && left == null;
        }
    }

    private static Asked asked(Consulted one) {
        ConditionReportAnchor anchor = one.anchor();
        return switch (one.answer()) {
            case DecidedCondition.Narrowed(var condition, var to) ->
                    condition.of() instanceof DecisionSubject.AnAnswer at
                            ? Asked.of(new AnswerDemand.ACase(
                                    AnswersOfADependency.of(at.answered()), anchor, at.steps(), to))
                            : Asked.OF_THE_INPUT;
            // A truth of the answer itself, or of a place inside one: the value the answer is, or
            // the value written at that place where the answer is composed.
            case DecidedCondition.Stood(var condition, var held) ->
                    condition.of() instanceof DecisionSubject.AnAnswer at
                            ? Asked.of(new AnswerDemand.ATruth(
                                    AnswersOfADependency.of(at.answered()), anchor, at.steps(),
                                    held))
                            : Asked.OF_THE_INPUT;
            // The side the path took, which is what a row has to satisfy. The column faces the way
            // its statement does whichever side was taken.
            case DecidedCondition.Compared(var condition, var held) -> switch (condition) {
                case DecisionCondition.AComparison it -> asked(
                        AnswerAsAnInput.ofAComparison(it.form(), it.proposition(), held), one,
                        new DemandGap.WhyNotStated.AFormOverMoreThanOneAnswer());
                // A place on a carrier's own order, which is a value and not a form. What this
                // stage composes against an answer is a form, so a column of that shape is left
                // unstated here for the reason a form over two answers is.
                case DecisionCondition.AnOrderedComparison(var term, var _, var _) ->
                        term instanceof DecisionAtom.OfAnAnswer
                                ? new Asked(List.of(),
                                        new DemandGap.WhyNotStated.APlaceOnTheAnswersOwnOrder(),
                                        List.of())
                                : Asked.OF_THE_INPUT;
            };
            case DecidedCondition.Held(var condition, var held) -> asked(
                    held ? condition.statement() : condition.statement().denied(), one,
                    new DemandGap.WhyNotStated.AStatementOfSeveralParts());
            case DecidedCondition.Unread _ -> Asked.OF_THE_INPUT;
        };
    }

    /**
     * What {@code taken}, holding, asks of the answers it is about: each part that has to hold, as
     * a demand on the value a row stands one dependency in with.
     *
     * <p>Of every answer the part relates, which are of one dependency. Whether the one value a row
     * writes for the dependency can be all of them is for whoever composes it: {@code look(at).k ==
     * look(at).j} is met by a value whose two fields agree, and {@code look(at).k > look(at).k} over
     * two evaluations by no one value.
     *
     * <p>A part over two dependencies is one statement about the pair and nothing here composes two
     * values to it together — so it is left unstated, which is what a way carries as a condition a
     * row may not satisfy rather than as one that is not there. A part over an answer and a number
     * of the input is a statement of the answer: the number is put at a value the way leaves it, and
     * the answer composed for that ({@link InputNumbersAnAnswerTurnsOn}).
     *
     * @param left why a part that is about an answer is not stated, where one is not
     */
    private static Asked asked(Proposition taken, Consulted one, DemandGap.WhyNotStated left) {
        AnswerAsAnInput.OfTheAnswers asked = AnswerAsAnInput.ofTheAnswers(taken);
        List<OnTheWay.TakenIn> read = asked.parts().isEmpty() ? List.of() : takenIn(one.states());
        return new Asked(asked.parts().stream()
                .<AnswerDemand>map(part -> new AnswerDemand.AStatement(part.of(), one.anchor(),
                        part.statement())).toList(),
                asked.leftSome() ? left : null, read.isEmpty() ? List.of()
                        : List.of(new AnswersDemanded.AsReadOnTheWay(asked.together(), read)));
    }

    /**
     * What the way took in of one condition, inside every alternative it came out as: the entries
     * a reading of it put on the way, which a search of one alternative holds some of.
     */
    private static List<OnTheWay.TakenIn> takenIn(List<OnTheWay> states) {
        List<OnTheWay.TakenIn> out = new ArrayList<>();
        // Which of the statements counted hold is no entry a search of one alternative holds the
        // row to, so a count is not gone down into.
        OnTheWay.eachOnce(states, Collections.newSetFromMap(new IdentityHashMap<>()), each -> {
            if (each instanceof OnTheWay.TakenIn taken) {
                out.add(taken);
            }
        }, OnTheWay.OneOf.class::isInstance);
        return out;
    }

    /**
     * Both paths' conditions, or null where between them they answer one column two ways.
     *
     * <p>A column both answer alike is one column, consulted again ({@link Consulted#again}).
     */
    DecisionPath and(DecisionPath more) {
        // Refused by the rules first: each is what its path's columns came out as, so the two
        // disagree exactly where a column of one came out otherwise in the other. Most ways a
        // reading pairs are ways no run takes, and each of those is answered by a look per column
        // rather than by finding every condition of one among the conditions of the other.
        boolean[] metAgain = new boolean[more.consulted.size()];
        for (int each = 0; each < metAgain.length; each++) {
            DecidedCondition answer = more.consulted.get(each).answer();
            DecidedCondition had = rule.at(answer.condition());
            if (had != null && !had.equals(answer)) {
                return null;
            }
            metAgain[each] = had != null;
        }
        // A condition this path never consulted is a column added, and one it did is a column met
        // again, which is found among this path's own: what the rule held is what the path lists,
        // and the conditions the other path adds are each its own once.
        List<Consulted> out = new ArrayList<>(consulted);
        for (int each = 0; each < metAgain.length; each++) {
            Consulted added = more.consulted.get(each);
            if (!metAgain[each]) {
                out.add(added);
            } else {
                int already = at(consulted, added.answer().condition());
                out.set(already, out.get(already).again(added));
            }
        }
        // And every construction either goes through: a run along both gets past each of them.
        List<PassedConstruction> through = new ArrayList<>(passed);
        through.addAll(more.passed);
        return new DecisionPath(out, through);
    }

    /**
     * This path with where each condition is seen answered again by {@code seen}, for a path a run
     * is known by more than its conditions to have taken.
     *
     * <p>The same rule: where a run through a condition is seen is no part of what the rule is.
     */
    DecisionPath seenAgain(UnaryOperator<ShownBy> seen) {
        List<Consulted> out = new ArrayList<>();
        for (Consulted each : consulted) {
            out.add(new Consulted(each.answer(), each.seen().stream().map(seen).toList(),
                    each.states(), each.said(), each.cases()));
        }
        return new DecisionPath(out, passed);
    }

    /** Where this path consulted {@code condition}, or -1 where it never did. */
    private static int at(List<Consulted> consulted, DecisionCondition condition) {
        for (int each = 0; each < consulted.size(); each++) {
            if (consulted.get(each).answer().condition().equals(condition)) {
                return each;
            }
        }
        return -1;
    }

    /** The rule this path is, which is its columns and what each came out as. */
    DecisionRule rule() {
        return rule;
    }
}
