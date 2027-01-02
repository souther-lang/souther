package souther.compiler.partition;

import org.junit.jupiter.api.Test;
import souther.compiler.ACompiledModel;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.ElementBindings;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.RuleReadings;
import souther.compiler.core.Core;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.StepWhereAStopIsNotShown;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Relation;
import souther.compiler.numeric.ExactAnswer;
import souther.compiler.numeric.ExactRatio;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Bodies;
import souther.compiler.query.Compilation;
import souther.compiler.query.PartitionEvidence;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.LongUnaryOperator;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Choices decided by one value are on one arm together, wherever each is written: a run asks the
 * value once and has one answer.
 *
 * <p>Each chain is of names, each the one before it on an arm of a choice by the one value, and a
 * comparison of the last of them. Read as many choices, the ways through them are more than one
 * condition is read in, and what is stated is then unread; read as the one choice they are, there
 * are two. What is stated is held to what a run answers, worked out here.
 */
class AValueHasOneAnswerWhereverARunAsksItTest {

    /** More choices than one condition is read on every way through. */
    private static final int CHOICES = 10;

    @Test
    void anIfIsOnTheArmOfEveryIfByTheSameTruth() {
        addsOneForEachWhereTheTruthHolds(a -> "if p then " + a + " + 1 else " + a);
    }

    @Test
    void aHelperHandedTheTruthIsOnTheSameArm() {
        addsOneForEachWhereTheTruthHolds(a -> "step(p, " + a + ")");
    }

    @Test
    void aMatchIsOnTheArmOfEveryMatchOfTheSameValue() {
        addsOneForEachWhereTheTruthHolds(
                a -> "match s with\n | A -> " + a + " + 1\n | B -> " + a);
    }

    @Test
    void anAttemptIsOnTheArmOfEveryAttemptToBuildTheSameValue() {
        chained(a -> "if Pos { value = n } as z then " + a + " + 1 else " + a,
                n -> n > 0 ? n + CHOICES : n);
    }

    /** The arm is taken of the choice and reaches it in what a value of the module is defined as,
     *  which is read in no name of the body. */
    @Test
    void aChoiceAValueIsDefinedAsIsTakenWhereTheValueIsRead() {
        Proposition stated = statedOf("n < either");

        for (long n = 0; n <= 4; n++) {
            assertEquals(n < 3, holds(stated, Map.of("n", n)), "n = " + n);
        }
    }

    /** The value is found once for each name on the way to it, and not for each way the names read
     *  each other: thirty names, each read twice by the next. */
    @Test
    void whatDecidesIsFoundOnceForEachNameItIsReadThrough() {
        StringBuilder names = new StringBuilder("{\n    let d0 = n\n");
        for (int i = 1; i <= 30; i++) {
            names.append("    let d%d = d%d - d%d\n".formatted(i, i - 1, i - 1));
        }
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            Proposition stated = statedOf(names + "    (if d30 > k then 1 else 2)"
                    + " + (if d30 > k then 10 else 20) < n\n}");
            assertEquals(true, holds(stated, Map.of("n", 12L, "k", -1L)));
            assertEquals(false, holds(stated, Map.of("n", 12L, "k", 0L)));
        });
    }

    /**
     * A run past {@code k < 3} works out {@code k + 3 - 0}, and no run works out {@code k + n - 0}:
     * each operation is asked of the numbers its arm leaves, and every one of
     * them is told, as it is where the choice is written once around the two sums.
     */
    @Test
    void whatIsWorkedOutOverTwoChoicesByOneValueIsToldOnTheArmsOfBoth() {
        everyStopIsTold("((k + (if k < 3 then 3 else n)) - (if k < 3 then 0 else 3)) >= k");
    }

    @Test
    void whatIsWorkedOutOverAChoiceInsideTheArmOfAnotherByTheSameValueIsTold() {
        everyStopIsTold("(if k < 5 then n else ((if k < 5 then 7 else 3) - n)) >= 4");
    }

    /** {@code k - n} is worked out by no run, {@code n} being below nought and above it there. */
    @Test
    void theRunsOfAnArmAreThoseItLeavesWhereTheChoiceInsideItIsByAnotherValue() {
        everyStopIsTold("((if n < 0 then ((if n > 0 then k else n) - n) else 3) * n) >= k");
    }

    /** How the arguments of the operation stand is read where its first argument is a choice, and
     *  what the whole comparison works out there is read on the arm the operation stands on. */
    @Test
    void whatIsWorkedOutBesideAnOperationReadByItsCasesIsToldOnTheArmItStandsOn() {
        everyStopIsTold("(if k > 3 then Int.max((if k >= 0 then 3 else 3), (0 + n)) else 3)"
                + " - (3 - n) == 4");
    }

    /** What an attempt builds is worked out in deciding it, and told there and not of the arm that
     *  reads its name. */
    @Test
    void whatAnAttemptBuildsIsToldOfTheAttempt() {
        everyStopIsTold("(if Above((if Above(n + 1) as q then q.value else n)) as p"
                + " then p.value else n) - n >= k");
    }

    /** A run that matched a value builds it all the same: what it matched as is no answer to
     *  whether it can be built. */
    @Test
    void aValueMatchedIsStillBuiltByAnAttemptInsideTheArm() {
        Proposition stated = statedOf("(match wide(Pos { value = 1 }) with\n"
                + " | Pos -> (if Pos { value = 1 } as p then 1 else 2)\n | A | B -> 3)"
                + " == n");

        for (long n = 1; n <= 3; n++) {
            assertEquals(n == 1, holds(stated, Map.of("n", n)), "n = " + n);
        }
    }

    /** What is stated is one thing whatever an arm no run takes answers. */
    @Test
    void whatAnArmNoRunTakesAnswersIsNoPartOfWhatIsStated() {
        statesTheSame("""
                match t with
                 | A -> n > 1
                 | B | Pos -> (match t with
                     | A -> %s
                     | B -> n > 2
                     | Pos -> n > 3)""", "n > 7", "k > 8");
    }

    /** Which case the value an option holds is, is asked of that value and not of the option: once
     *  it has answered, it is on that arm wherever it is asked again. */
    @Test
    void whatAnOptionHoldsHasOneAnswerOfItsOwn() {
        statesTheSame("""
                match h.o with
                 | None -> n > 1
                 | Some v -> (match v with
                     | A -> (match v with
                         | A -> n > 2
                         | B -> %s)
                     | B -> n > 3)""", "n > 7", "k > 8");
    }

    private static void statesTheSame(String body, String one, String other) {
        assertEquals(statedOf(body.formatted(one)), statedOf(body.formatted(other)));
    }

    /** The numbers a choice held aside comes to are those of the arms a run there takes, each read
     *  with the name its arm binds. */
    @Test
    void whatAChoiceComesToIsReadOnTheArmsARunThereTakes() {
        PartitionEvidence measured = measuredOf("(if k > 3 then 1 else"
                + " (if Above((if Above(1) as q then q.value else 3)) as p then k + p.value"
                + " else n)) >= 4");
        assertTrue(measured.stopsShown().stream().noneMatch(StepWhereAStopIsNotShown.class
                ::isInstance), measured::toString);
    }

    /** Two sides chosen by one value are as many comparisons as the two tell its cases apart, and
     *  not as many as the pairs of their arms, which here are more than one condition is read in:
     *  each side names one half of the cases one by one and the rest together. */
    @Test
    void twoSidesChosenByOneValueAreReadOnceForEachWayTheyTellItsCasesApart() {
        int half = 16;
        List<String> ones = IntStream.range(0, half).mapToObj(i -> "C" + i).toList();
        List<String> others = IntStream.range(0, half).mapToObj(i -> "D" + i).toList();
        List<String> cases = new ArrayList<>(List.of("E"));
        cases.addAll(ones);
        cases.addAll(others);
        PartitionEvidence measured = measured("module demo\n"
                + cases.stream().map(one -> "data " + one + "\n").collect(Collectors.joining())
                + "data Of = " + String.join(" | ", cases)
                + "\nbehavior g : (s: Of, n: Int, k: Int) -> Bool\nlet g (s, n, k) = "
                + namingEach(ones, others, "n") + " < " + namingEach(others, ones, "k") + "\n");
        assertTrue(measured.notRead().stream().noneMatch(each -> each.reason()
                == UndividedPosition.Reason.RULE_MEANING_NOT_READ), measured::toString);
    }

    private static String namingEach(List<String> each, List<String> together, String added) {
        return "(match s with" + IntStream.range(0, each.size())
                .mapToObj(i -> "\n | " + each.get(i) + " -> " + added + " + " + i)
                .collect(Collectors.joining())
                + "\n | E | " + String.join(" | ", together) + " -> " + added + ")";
    }

    /** What an earlier step answered was worked out on the arm that step took: below nought, after
     *  an element of more than fifty that is not flagged, whatever the flag of this one. */
    @Test
    void whatAnEarlierStepAnsweredIsNotOfTheArmThisOneIsOn() {
        PartitionEvidence measured = measured("""
                module demo

                data Item = { n: Int, flag: Bool }
                    invariant n >= 0 && n <= 100

                behavior g : (items: List<Item>) -> Int
                let g (items) = List.fold((w, i) ->
                    if i.flag then (if i.n > w then i.n else w) else 50 - i.n, 0, items)
                """);
        assertTrue(measured.notRead().stream().anyMatch(each -> each.reason()
                == UndividedPosition.Reason.RELATION_NOT_SHOWN_TO_REACH_EVERY_VALUE),
                measured::toString);
    }

    private static void everyStopIsTold(String body) {
        PartitionEvidence measured = measuredOf(body);
        assertTrue(measured.notRead().stream().noneMatch(each -> each.reason()
                == UndividedPosition.Reason.EVALUATION_STOPS_NOT_FULLY_READ), measured::toString);
    }

    /** What is measured of a behavior of two numbers answering {@code body}. */
    private static PartitionEvidence measuredOf(String body) {
        return measured("""
                module demo

                data Above = Int
                    invariant value > 0

                behavior g : (n: Int, k: Int) -> Bool
                let g (n, k) = %s
                """.formatted(body));
    }

    private static PartitionEvidence measured(String model) {
        Compilation compilation = Compilation.ofSource(model, "Main");
        compilation.measure(new Adequacy.Asked(Adequacy.Level.OFF, false));
        ACompiledModel.compiles(compilation);
        return compilation.db().ask(new Adequacy.Coverage("demo")).value().get("g");
    }

    /** {@code p} holds where {@code s} is an {@code A} in every run asked about, so one chain's
     *  answers are those of every way of writing it. */
    private static void addsOneForEachWhereTheTruthHolds(UnaryOperator<String> step) {
        Proposition stated = statedOfAChain(step);
        for (long p = 0; p <= 1; p++) {
            for (long n = -1; n <= 1; n++) {
                long last = n + p * CHOICES;
                for (long k = last; k <= last + 1; k++) {
                    assertEquals(last < k, holds(stated, Map.of("n", n, "k", k, "p", p, "s", p)),
                            "p = " + p + ", n = " + n + ", k = " + k);
                }
            }
        }
    }

    private static void chained(UnaryOperator<String> step, LongUnaryOperator run) {
        Proposition stated = statedOfAChain(step);
        for (long n = -1; n <= 1; n++) {
            long last = run.applyAsLong(n);
            for (long k = last; k <= last + 1; k++) {
                assertEquals(last < k, holds(stated, Map.of("n", n, "k", k)),
                        "n = " + n + ", k = " + k);
            }
        }
    }

    /** What is stated of the last of a chain of names, each {@code step} of the one before it. */
    private static Proposition statedOfAChain(UnaryOperator<String> step) {
        StringBuilder body = new StringBuilder("{\n    let a0 = n\n");
        for (int i = 1; i <= CHOICES; i++) {
            body.append("    let a").append(i).append(" = ").append(step.apply("a" + (i - 1)))
                    .append('\n');
        }
        return statedOf(body + "    a" + CHOICES + " < k\n}");
    }

    /** What is stated of a behavior answering {@code body}. */
    private static Proposition statedOf(String body) {
        Compilation compilation = ACompiledModel.checks(Compilation.ofSource("""
                module demo

                data A = { v: Int }
                data B = { w: Int }
                data S = A | B
                data Held = { o: S? }
                data Pos = { value: Int } invariant value > 0

                data T = A | B | Pos
                let wide (t: T): T = t

                let either = if List.isEmpty([1]) then 1 else 3

                let step (p: Bool, a: Int): Int = if p then a + 1 else a

                behavior g : (p: Bool, s: S, t: T, h: Held, n: Int, k: Int) -> Bool
                let g (p, s, t, h, n, k) =\s""" + body + "\n", "Main"));
        AnalysisBody analysis = compilation.db().ask(new Bodies.Checked("demo")).value()
                .analysisBodies().get("g");
        RuleReadingSource rules = RuleReadings.of(compilation, "demo");
        InputDomain inputs = compilation.db().ask(new Adequacy.Inputs("demo")).value().get("g");
        InputReads reads = InputReads.ofParametersWhereCallsStand(inputs.parameterReads(),
                inputs.declared(rules), ElementBindings.of(analysis, rules.newtypes()),
                inputs.dependencies());
        return Pullback.ofATruth(Core.withoutStanding(analysis.core()), reads,
                inputs.reading(rules)).proposition();
    }

    /** Whether {@code stated} holds of a row, a truth and being an {@code A} written as one. */
    private static boolean holds(Proposition stated, Map<String, Long> at) {
        return switch (stated) {
            case Proposition.Always always -> always.holds();
            case Proposition.Truth(var of, var held, var _) -> (at.get(of.spelled()) == 1) == held;
            case Proposition.InCases(var of, var cases, var held, var _) ->
                    (cases.toString().contains("demo.A") == (at.get(of.spelled()) == 1)) == held;
            case Proposition.Compared(Relation.Affine(var form, var relation), var held, var _,
                    var _) -> {
                ExactRatio sum = form.constant();
                for (Map.Entry<Quantity, ExactRatio> term : form.coefs().entrySet()) {
                    sum = exact(sum.plus(exact(term.getValue()
                            .times(ExactRatio.of(at.get(term.getKey().spelled()))))));
                }
                yield relation.holds(sum.signum()) == held;
            }
            case Proposition.All all -> all.parts().stream().allMatch(part -> holds(part, at));
            case Proposition.Any any -> any.parts().stream().anyMatch(part -> holds(part, at));
            default -> throw new AssertionError("not read here: " + stated.spelledOut());
        };
    }

    private static ExactRatio exact(ExactAnswer<ExactRatio> answer) {
        if (answer instanceof ExactAnswer.Held<ExactRatio>(var value)) {
            return value;
        }
        throw new AssertionError("small whole numbers are held: " + answer);
    }
}
