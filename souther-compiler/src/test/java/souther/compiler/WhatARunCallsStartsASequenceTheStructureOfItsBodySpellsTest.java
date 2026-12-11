package souther.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import souther.compiler.calls.CallStructure;
import souther.compiler.query.Calls;
import souther.compiler.query.Compilation;
import souther.compiler.types.TypeSymbol;
import souther.runtime.Behavior;

/**
 * The calls a run makes, in the order it makes them, are the start of a sequence the structure of
 * its body spells — and all of one, ending at an answer of the case the run answered with, where
 * the run answers.
 *
 * <p>Held against the program run and not against a structure written out. Each behavior is
 * compiled, handed dependencies that write down that they were called and answer what a script
 * says, and run over every script and input of a small grid, so every arm of each body is taken by
 * some run. What a run called is then asked of the structure read off the same source.
 *
 * <p>The bodies are the ways a call is made that a reading of the tree could lose: after a choice,
 * on the right of an operator that stops early, before a run ends without answering, and inside a
 * function that something else applies — handed over, held in a list that is handed over, made by
 * a function that is handed over, chosen and applied.
 */
class WhatARunCallsStartsASequenceTheStructureOfItsBodySpellsTest {

    private static final String MODULE = "ran";

    private static final String MODEL = """
            module ran

            data N = Int
            data Positive = { value: Int }
                invariant value > 0
            data Done
            data Skipped
            data Failed

            behavior first : (n: N) -> N
            behavior second : (n: N) -> N
            behavior third : (n: N) -> N

            behavior oneAfterAnother : (n: N) -> Done | Skipped | Failed
                depends on first, second, third
            let oneAfterAnother (n, first, second, third) =
                if n.value <= 0 then Skipped
                else {
                    let a = first(n)
                    if a.value <= 0 then Failed
                    else {
                        let b = second(a)
                        if b.value <= 0 then Failed
                        else if third(b).value <= 0 then Failed else Done
                    }
                }

            behavior untilOneRefuses : (n: N) -> Done | Skipped
                depends on first, second
            let untilOneRefuses (n, first, second) =
                if first(n).value > 0 && second(n).value > 0 then Done else Skipped

            behavior endsOnTheWay : (n: N) -> Done
                depends on first, second
            let endsOnTheWay (n, first, second) = {
                let a = first(n)
                let kept = Positive { value = a.value }
                let b = second(N(kept.value))
                Done
            }

            behavior overAList : (n: N) -> Done | Skipped
                depends on first
            let overAList (n, first) =
                if List.fold((acc, x) -> acc + first(N(x)).value, 0, [1, 2, 3]) > n.value
                    then Done else Skipped

            partial let firstOf (k: Int, askers: List<(N) -> N>, n: N) : N =
                if k <= 0 then
                    match List.get(0, askers) with
                        | Some asker -> asker(n)
                        | None -> n
                else firstOf(k - 1, askers, n)

            behavior heldInAList : (n: N) -> Done | Skipped
                depends on first
            let heldInAList (n, first) = {
                let askers: List<(N) -> N> = [x -> first(x)]
                if firstOf(n.value, askers, n).value > 0 then Done else Skipped
            }

            partial let made (k: Int, maker: (Int) -> (N) -> N, n: N) : N =
                if k <= 0 then maker(k)(n) else made(k - 1, maker, n)

            behavior madeByAFunction : (n: N) -> Done | Skipped
                depends on first
            let madeByAFunction (n, first) =
                if made(n.value, k -> x -> first(x), n).value > 0 then Done else Skipped

            behavior oneOfTwo : (n: N) -> Done | Skipped
                depends on first, second
            let oneOfTwo (n, first, second) = {
                let asked = if n.value > 0 then (x -> first(x)) else (x -> second(x))
                if asked(n).value > 0 then Done else Skipped
            }
            """;

    /** Each behavior run, and what it is handed, in the order its declaration takes them. */
    private static final Map<String, List<String>> HANDED = new LinkedHashMap<>();

    static {
        HANDED.put("oneAfterAnother", List.of("first", "second", "third"));
        HANDED.put("untilOneRefuses", List.of("first", "second"));
        HANDED.put("endsOnTheWay", List.of("first", "second"));
        HANDED.put("overAList", List.of("first"));
        HANDED.put("heldInAList", List.of("first"));
        HANDED.put("madeByAFunction", List.of("first"));
        HANDED.put("oneOfTwo", List.of("first", "second"));
    }

    /** What the dependencies answer, call after call: every way three calls can each say 0 or 1. */
    private static final List<List<Long>> SCRIPTS = new ArrayList<>();

    static {
        for (long one = 0; one <= 1; one++) {
            for (long two = 0; two <= 1; two++) {
                for (long three = 0; three <= 1; three++) {
                    SCRIPTS.add(List.of(one, two, three));
                }
            }
        }
    }

    /** Below and above every threshold a body writes, and none at and one round a helper recurs. */
    private static final List<Long> INPUTS = List.of(0L, 1L);

    /** One run, and what it was asked with. Each is made once, and every test reads the same. */
    private record Asked(String behavior, long input, List<Long> script, Ran ran) {

        @Override
        public String toString() {
            return behavior + "(" + input + ") answered " + script + " called " + ran.calls();
        }
    }

    private static final List<Asked> RUNS = new ArrayList<>();

    private static Map<String, CallStructure> structures;
    private static ClassLoader loader;

    @BeforeAll
    static void compiled() throws Exception {
        Compilation model = ACompiledModel.checks(Compilation.ofSource(MODEL, "Main"));
        structures = model.db().ask(new Calls.Structures(MODULE)).value();
        loader = new BytesClassLoader(model.classes(),
                WhatARunCallsStartsASequenceTheStructureOfItsBodySpellsTest.class.getClassLoader());
        for (String behavior : HANDED.keySet()) {
            for (long input : INPUTS) {
                for (List<Long> script : SCRIPTS) {
                    RUNS.add(new Asked(behavior, input, script, run(behavior, input, script)));
                }
            }
        }
    }

    @Test
    void everyRunCallsTheStartOfASpelledSequenceAndAllOfOneWhereItAnswers() {
        Set<String> called = new LinkedHashSet<>();
        for (Asked asked : RUNS) {
            CallStructure structure = structures.get(asked.behavior());
            Ran ran = asked.ran();
            if (!ran.calls().isEmpty()) {
                called.add(asked.behavior());
            }
            assertTrue(startsASpelledSequence(structure, ran.calls()),
                    () -> "no spelled sequence starts with what was called: " + asked
                            + " under " + structure);
            ran.answer().ifPresent(answer -> assertTrue(
                    isASpelledSequenceAnswering(structure, ran.calls(), answer),
                    () -> "no spelled sequence is what was called, answering "
                            + answer.getClass().getSimpleName() + ": " + asked
                            + " under " + structure));
        }
        assertEquals(HANDED.keySet(), called,
                "a behavior no run of which called anything is one nothing was held of");
    }

    @Test
    void aRunEndsWithoutAnsweringExactlyWhereTheValueItBuildsIsRefused() {
        for (Asked asked : RUNS) {
            boolean refused = asked.behavior().equals("endsOnTheWay")
                    && asked.script().getFirst() <= 0;
            assertEquals(refused, asked.ran().answer().isEmpty(), asked.toString());
        }
    }

    @Test
    void aSequenceTheStructureDoesNotSpellIsToldApart() {
        CallStructure structure = structures.get("oneAfterAnother");

        assertTrue(startsASpelledSequence(structure, List.of("first", "second")));
        assertFalse(startsASpelledSequence(structure, List.of("second")));
        assertFalse(startsASpelledSequence(structure, List.of("first", "third")));
        assertFalse(startsASpelledSequence(structure,
                List.of("first", "second", "third", "first")));
    }

    @Test
    void anAnswerIsHeldToWhereItStandsAndToItsCase() throws Exception {
        CallStructure structure = structures.get("oneAfterAnother");
        Object done = run("oneAfterAnother", 1, List.of(1L, 1L, 1L)).answer().orElseThrow();
        Object skipped = run("oneAfterAnother", 0, List.of(1L, 1L, 1L)).answer().orElseThrow();

        assertTrue(isASpelledSequenceAnswering(structure,
                List.of("first", "second", "third"), done));
        assertFalse(isASpelledSequenceAnswering(structure, List.of("first", "second"), done));
        assertFalse(isASpelledSequenceAnswering(structure,
                List.of("first", "second", "third"), skipped));
        assertTrue(isASpelledSequenceAnswering(structure, List.of(), skipped));
    }

    /** What a run called, and what it answered with where it answered. */
    private record Ran(List<String> calls, Optional<Object> answer) {}

    private static Ran run(String behavior, long input, List<Long> script) throws Exception {
        List<String> calls = new ArrayList<>();
        Iterator<Long> answers = script.iterator();
        List<String> names = HANDED.get(behavior);
        Object[] handed = new Object[names.size()];
        for (int i = 0; i < handed.length; i++) {
            String name = names.get(i);
            Behavior<Object, Object> recorded = asked -> {
                calls.add(name);
                return aNumber(answers.hasNext() ? answers.next() : 1L);
            };
            handed[i] = recorded;
        }
        Class<?>[] taken = new Class<?>[handed.length];
        Arrays.fill(taken, Behavior.class);
        Object made = Emitted.behavior(loader, MODULE, behavior).getConstructor(taken)
                .newInstance(handed);
        Optional<Object> answer;
        try {
            answer = Optional.of(Codecs.apply(made, aNumber(input)));
        } catch (RuntimeException ended) {
            answer = Optional.empty();
        }
        return new Ran(List.copyOf(calls), answer);
    }

    private static Object aNumber(long value) {
        try {
            return Codecs.decoded(loader, MODULE + ".N", value);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static boolean startsASpelledSequence(CallStructure structure, List<String> calls) {
        return new Spelling(calls).of(structure).reached.contains(calls.size());
    }

    private static boolean isASpelledSequenceAnswering(
            CallStructure structure, List<String> calls, Object answer) {
        for (Map.Entry<Integer, Optional<TypeSymbol>> said
                : new Spelling(calls).of(structure).answered) {
            if (said.getKey() == calls.size()
                    && said.getValue().map(type -> isOf(type, answer)).orElse(true)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOf(TypeSymbol type, Object answer) {
        try {
            return Emitted.value(loader, type).isInstance(answer);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    /**
     * How far into {@code calls} the sequences a structure spells agree with it: every number of
     * calls some spelled sequence has made when it is somewhere in the structure, and every number
     * it has made where it answers, with what it answers there.
     */
    private static final class Spelling {

        private final List<String> calls;
        private final Set<Integer> reached = new TreeSet<>();
        private final List<Map.Entry<Integer, Optional<TypeSymbol>>> answered = new ArrayList<>();

        Spelling(List<String> calls) {
            this.calls = calls;
        }

        Spelling of(CallStructure structure) {
            reached.addAll(after(structure, Set.of(0)));
            return this;
        }

        /** Where a sequence may stand after {@code part}, having stood at one of {@code from}. */
        private Set<Integer> after(CallStructure part, Set<Integer> from) {
            reached.addAll(from);
            Set<Integer> out = new TreeSet<>();
            switch (part) {
                case CallStructure.InOrder(List<CallStructure> of) -> {
                    Set<Integer> at = from;
                    for (CallStructure each : of) {
                        at = after(each, at);
                    }
                    out.addAll(at);
                }
                case CallStructure.OneOf one -> {
                    for (CallStructure.Arm arm : one.arms()) {
                        out.addAll(after(arm.then(), from));
                    }
                }
                case CallStructure.Called called -> {
                    for (int at : from) {
                        if (at < calls.size()
                                && calls.get(at).equals(called.behavior().name())) {
                            out.add(at + 1);
                        }
                    }
                }
                case CallStructure.Answered answer -> {
                    for (int at : from) {
                        answered.add(Map.entry(at, answer.as()));
                    }
                }
                case CallStructure.NotRead _ -> {
                    for (int at : from) {
                        for (int later = at; later <= calls.size(); later++) {
                            out.add(later);
                        }
                    }
                }
            }
            return out;
        }
    }
}
