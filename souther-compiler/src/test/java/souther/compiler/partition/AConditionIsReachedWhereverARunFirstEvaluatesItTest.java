package souther.compiler.partition;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.ValuesAt;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What stands on the way to a condition is met by the inputs that evaluate it and by no other,
 * however many ways lead to it, and what is told does not grow with the ways.
 */
class AConditionIsReachedWhereverARunFirstEvaluatesItTest {

    /** The names an input holds a truth at, one bit of an input each. */
    private static final List<String> TRUTHS = List.of("p", "q", "r");

    /** A name used on two ways that part, twice on one way, and on ways that part under ways that
     *  part, under both connectives, for a truth and for a condition joined of several. */
    @Test
    void theInputsThatMeetTheWayAreTheOnesThatEvaluateTheCondition() {
        for (String written : List.of(
                "(p && r) || (q && r)",
                "(p || r) && (q || r)",
                "(p && r) || (p && q)",
                "r && r",
                "{ let a = r == true\n (p && a) || (q && a) }",
                "{ let a = r == true\n (p || a) && (q || a) }",
                "{ let a = p && r\n (a || q) && (r || a) }",
                "{ let a = (p && r) || (q && r)\n let b = (q || a) && (p || a)\n b || a }")) {
            Read read = read(written);
            for (int input = 0; input < 1 << TRUTHS.size(); input++) {
                int at = input;
                Set<Condition> evaluated = Collections.newSetFromMap(new IdentityHashMap<>());
                holds(read.whole(), at, evaluated);
                Set<Condition> met = Collections.newSetFromMap(new IdentityHashMap<>());
                read.reached().stream().filter(each -> each.onTheWay().stream()
                        .allMatch(entry -> meets(entry, at))).forEach(each ->
                                met.add(each.condition()));
                assertEquals(evaluated, met, () -> written + " at input " + at);
            }
        }
    }

    /** Each name used twice by the next: twice the names are sixteen times the ways, and no more
     *  than a pair of names is told for each pair there is. */
    @Test
    void whatIsToldOfAChainFollowsItsNamesAndNotItsWays() {
        for (String next : List.of("a%1$d && a%1$d", "a%1$d || a%1$d",
                "(p && a%1$d) || (q && a%1$d)", "(p || a%1$d) && (a%1$d || a%1$d)")) {
            int less = entriesOf(chain(next, 4));
            int more = entriesOf(chain(next, 8));
            assertTrue(more <= 4 * less, () -> next + ": " + less + " and then " + more);
        }
    }

    /** A condition evaluated on every way that gets to it again is reached by the ways that first
     *  got to it: two of them here, and the third use adds none. */
    @Test
    void aConditionEvaluatedAlreadyIsReachedNoFurtherWay() {
        HowConditionsAreReached.Reached inside = read(
                "{ let a = r || r\n ((p && a) || (q && a)) && a }").reached().stream()
                .filter(each -> nameOf(each.condition()).equals("r")).findFirst().orElseThrow();
        assertEquals(List.of(2), inside.onTheWay().stream()
                .map(entry -> entry.alternatives().size()).toList());
    }

    /** A condition both of two others hold is consulted once by what holds the two. */
    @Test
    void aConditionTwoHoldIsConsultedOnce() {
        assertEquals(consulted(1), consulted(5));
    }

    private static int consulted(int names) {
        Read read = read(chain("a%1$d && a%1$d", names));
        return new DecisionMeanings(read.states(),
                WhatAnAnswerTakesUp.of(read.states().read()).subjects(), CaseCandidates.NEARBY)
                .deciding(read.whole(), true).size();
    }

    /** One helper called with two arguments asks two conditions. */
    @Test
    void aHelperCalledWithTwoArgumentsAsksOfEach() {
        assertEquals(List.of("p", "r", "q", "r"), read("andR(p, r) || andR(q, r)").reached()
                .stream().map(each -> nameOf(each.condition())).toList());
    }

    private static String chain(String next, int names) {
        StringBuilder out = new StringBuilder("{ let a0 = r\n");
        IntStream.range(0, names).forEach(at -> out.append(" let a").append(at + 1).append(" = ")
                .append(next.formatted(at)).append('\n'));
        return out.append(" a").append(names).append(" }").toString();
    }

    /** How many entries stand on the ways to the conditions, each and each inside one told
     *  once. */
    private static int entriesOf(String written) {
        Set<OnTheWay> met = Collections.newSetFromMap(new IdentityHashMap<>());
        int[] entries = {0};
        for (HowConditionsAreReached.Reached each : read(written).reached()) {
            entries[0]++;
            OnTheWay.eachOnce(each.onTheWay(), met, _ -> entries[0]++);
        }
        return entries[0];
    }

    /** Whether {@code condition} holds at {@code input}, with each truth a run evaluates in
     *  {@code evaluated}. */
    private static boolean holds(Condition condition, int input, Set<Condition> evaluated) {
        if (condition instanceof Condition.Joined joined) {
            boolean left = holds(joined.left(), input, evaluated);
            return left == joined.rightRunsWhenLeftIs()
                    ? holds(joined.right(), input, evaluated) : left;
        }
        evaluated.add(condition);
        return heldAt(nameOf(condition), input);
    }

    /** Whether {@code input} meets {@code entry}. */
    private static boolean meets(OnTheWay entry, int input) {
        Predicate<List<OnTheWay>> every = asked ->
                asked.stream().allMatch(each -> meets(each, input));
        return switch (entry) {
            case OnTheWay.TakenIn(var _, RowDemand.ATruth(var at, boolean held), var _, var _) ->
                    heldAt(at.toString(), input) == held;
            case OnTheWay.OneOf several -> several.alternatives().stream().anyMatch(every);
            case OnTheWay.Settled settled -> settled.thisWay();
            case OnTheWay.TakenIn _, OnTheWay.Narrowed _, OnTheWay.Declined _,
                 OnTheWay.Counted _ -> throw new AssertionError("asks no truth: " + entry);
        };
    }

    /** The input {@code condition} asks the truth of, by itself or against {@code true}, read
     *  under the names in force there. */
    private static String nameOf(Condition condition) {
        ValuesAt at = switch (assertInstanceOf(Condition.OfOneConstruct.class, condition)) {
            case Condition.Truth truth ->
                    truth.reads().pathOf(truth.value(), DeclarationNewtypes.NONE);
            case Condition.Compares against ->
                    against.reads().pathOf(against.comparison().left(), DeclarationNewtypes.NONE);
        };
        return assertInstanceOf(ValuesAt.At.class, at).path().toString();
    }

    private static boolean heldAt(String name, int input) {
        return (input >> TRUTHS.indexOf(name) & 1) == 1;
    }

    private static Read read(String written) {
        Compilation compilation = ACompiledModel.answered("""
                module probe.reached

                let andR (x: Bool, y: Bool) : Bool = x && y

                behavior asked : (p: Bool, q: Bool, r: Bool) -> Bool
                let asked (p, q, r) = %s
                """.formatted(written));
        String module = compilation.modules().getFirst();
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked(module)).value()
                .analysisBodies().get("asked");
        RuleReadingSource rules = RuleReadings.of(compilation, module);
        InputDomain inputs =
                compilation.db().ask(new Adequacy.Inputs(module)).value().get("asked");
        InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        InputReading read = inputs.reading(rules);
        ConditionNumbering numbering = new ConditionNumbering(module, "asked",
                ConditionOccurrence.Reading.DIVIDING);
        Condition whole = Condition.of(analysis.core(), reads, rules.symbols(), rules.newtypes(),
                numbering);
        ConditionMeanings states = new ConditionMeanings(read);
        return new Read(whole, states,
                HowConditionsAreReached.inside(whole, List.of(), states, numbering));
    }

    private record Read(Condition whole, ConditionMeanings states,
                        List<HowConditionsAreReached.Reached> reached) {}
}
