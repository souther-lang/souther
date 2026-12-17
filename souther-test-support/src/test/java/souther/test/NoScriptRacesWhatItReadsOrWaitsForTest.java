package souther.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Two ways a shell script passes or fails by how fast the machine is, which no change to this
 * repository makes, asked of the shell this repository runs: every script of {@code bin},
 * {@code packaging} and the actions, and the {@code run} of every step of a workflow or a composite
 * action, each with no comment line, where the words of a command are said without running it.
 *
 * <p>A pipe into a reader that stops before the end closes it while what writes it may have more to
 * write; that writer is killed by SIGPIPE, and under {@code pipefail} the pipeline fails with it.
 * Whether it does is a race on how much is written: the save of a Maven cache listed what it saves
 * through {@code | head}, and a cold cache's list killed the step. What such a reader reads is given
 * it whole, or what it answers is asked of the shell: {@code [[ ]]}, {@code ${text%%$'\n'*}}. What is
 * found is the readers written here, {@code head}, {@code read}, {@code grep} with {@code -q},
 * {@code -m}, {@code -l} or {@code -L} and {@code sed} that quits, after a pipe, a line break or
 * {@code command}; that is the forms a script of this repository writes them in, read by a pattern,
 * and not every way the shell could be told to run one.
 *
 * <p>A wait is two questions with two owners. Whether what it waits for is ready, or has stopped, is
 * the shell's that waits, and it asks for as long as that is running: a count of tries gives up after
 * so many seconds, and how many a machine takes to start a process is not this repository's to say.
 * How long it may take is the workflow's, as a {@code timeout-minutes}, which ends a wait on what
 * hangs, and which GitHub reads of a job and of a job's step and of nothing in a composite action.
 * A wait is a loop that sleeps until something is so, and a question whether a process still runs.
 * So a step of a job that runs one, written in its own {@code run}, in a script it runs or in a
 * composite action it uses, says how long it may take, or its job does.
 */
class NoScriptRacesWhatItReadsOrWaitsForTest {

    /**
     * A pipe, not an or, then any space, line breaks and continued lines, and {@code command}, into
     * a reader that stops before the end.
     */
    private static final Pattern INTO_A_READER_THAT_STOPS = Pattern.compile(
            "(?<![|])\\|(?![|])(?:\\s|\\\\\\n)*(?:command\\s+)?(?:head\\b|read\\b"
                    + "|grep\\b[^|\\n]*\\s-(?:-quiet|-silent|-max-count|-files-with|[A-Za-z]*[qlmL])"
                    + "|sed\\b[^|\\n]*[;{'0-9]\\s*q\\s*[;}'])");

    private static final Pattern COUNTED_WAIT = Pattern.compile(
            "\\bfor\\s+\\w+\\s+in\\s+(?:\\$\\(seq\\b[^)]*\\)|\\{\\d+\\.\\.\\d+\\})\\s*;?\\s*do\\b(?:(?!\\bdone\\b).)*\\bsleep\\b",
            Pattern.DOTALL);

    /** A wait: asking whether a process still runs, or a loop that sleeps before its done. */
    private static final Pattern WAITS = Pattern.compile(
            "\\bkill\\s+-0\\b|\\b(?:while|until)\\b(?:(?!\\bdone\\b).)*\\bsleep\\b", Pattern.DOTALL);

    @Test
    void nothingIsPipedIntoAReaderThatStopsBeforeItsEnd() throws IOException {
        assertEquals(List.of(), found(INTO_A_READER_THAT_STOPS, shell()),
                "pipes into a reader that may stop before what writes them has written all");
    }

    @Test
    void noWaitGivesUpAfterACountOfTries() throws IOException {
        assertEquals(List.of(), found(COUNTED_WAIT, shell()), "waits that give up after a count of tries");
    }

    @Test
    void everyStepThatWaitsSaysHowLongItMayTake() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        Map<String, Boolean> waiting = stepsThatWait(scriptsThatWait(root), Workflow.everyOne(root));
        assertFalse(waiting.isEmpty(), "no step of a job waits: what is asked here asks nothing");
        assertEquals(List.of(), unbounded(waiting),
                "steps that run a wait, and neither they nor their job say timeout-minutes");
    }

    /**
     * A wait is bounded where a job runs it, by the step or by the job, whether the step's own run
     * writes it, a script it runs does, or a composite action it uses does, in a run or a script of
     * its own; and not inside the action, where GitHub reads no timeout-minutes.
     */
    @Test
    void aWaitIsBoundedWhereAJobRunsItWhereverItIsWritten() {
        Workflow byScript = Workflow.of(".github/actions/verify-cache/action.yml", """
                runs:
                  using: composite
                  steps:
                    - shell: bash
                      run: ${{ github.action_path }}/verify.sh
                """);
        Workflow inline = Workflow.of(".github/actions/maven/listen/action.yml", """
                runs:
                  using: composite
                  steps:
                    - shell: bash
                      run: |
                        while kill -0 "$pid" 2>/dev/null; do
                          sleep 1
                        done
                """);
        Workflow workflow = Workflow.of(".github/workflows/a.yml", """
                jobs:
                  step:
                    steps:
                      - uses: ./.github/actions/verify-cache
                        timeout-minutes: 3
                  job:
                    timeout-minutes: 10
                    steps:
                      - uses: ./.github/actions/verify-cache
                      - run: until [ -s port ]; do sleep 1; done
                  neither:
                    steps:
                      - uses: ./.github/actions/verify-cache
                      - uses: ./.github/actions/maven/listen
                      - run: ./verify.sh
                      - name: Wait for the server
                        run: |
                          while kill -0 "$pid" 2>/dev/null; do
                            sleep 1
                          done
                      - run: echo none
                """);
        assertEquals(List.of(
                        ".github/workflows/a.yml neither: ./.github/actions/verify-cache",
                        ".github/workflows/a.yml neither: ./.github/actions/maven/listen",
                        ".github/workflows/a.yml neither: ./verify.sh",
                        ".github/workflows/a.yml neither: Wait for the server"),
                unbounded(stepsThatWait(Set.of("verify.sh"), List.of(byScript, inline, workflow))));
    }

    /** What the first pattern is to find, and a form that reads to the end, which it is not. */
    @Test
    void aPipeIntoAReaderThatStopsIsFoundAndAHereStringIsNot() {
        assertFalse(found(INTO_A_READER_THAT_STOPS, "head -n 20 <<< \"$records\" >&2"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, "printf '%s\\n' \"$x\" | while IFS= read -r l; do :; done"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, code("# printf '%s\\n' \"$records\" | head -n 20")));
        assertEquals(List.of(true, true, true, true, true), Stream.of(
                "printf '%s\\n' \"$records\" | head -n 20 >&2",
                "if ! printf '%s' \"$v\" | grep -Eq '^[0-9]+$'; then",
                "git ls-remote o | read first",
                "find \"$repository\" |\n    command head -n 1",
                "find \"$repository\" | \\\n    head -n 1").map(it -> found(INTO_A_READER_THAT_STOPS, it)).toList());
    }

    /** Of a step, what it runs is shell, and what it is called is not. */
    @Test
    void aStepIsReadForWhatItRunsAndNotForWhatItIsCalled() {
        Workflow workflow = Workflow.of(".github/workflows/a.yml", """
                jobs:
                  j:
                    steps:
                      - name: Say why find | head is not written here
                        run: ./bin/verify.sh
                      - run: |
                          find "$repository" |
                              command head -n 1
                """);
        assertEquals(List.of(".github/workflows/a.yml j: find \"$repository\" |"),
                found(INTO_A_READER_THAT_STOPS, runs(List.of(workflow))));
    }

    private static boolean found(Pattern pattern, String text) {
        return pattern.matcher(text).find();
    }

    /** Where, of what each runs, <pattern> is found. */
    private static List<String> found(Pattern pattern, Map<String, String> shell) {
        List<String> where = new ArrayList<>();
        shell.forEach((at, code) -> {
            if (found(pattern, code)) {
                where.add(at);
            }
        });
        return where;
    }

    /** The shell this repository runs, by where it is: each script, and each step's run. */
    private static Map<String, String> shell() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        Map<String, String> shell = new LinkedHashMap<>();
        for (Path script : scripts(root)) {
            shell.put(root.relativize(script).toString(), code(Files.readString(script)));
        }
        shell.putAll(runs(Workflow.everyOne(root)));
        return shell;
    }

    /** What each step of <workflows> runs, by where it is. */
    private static Map<String, String> runs(List<Workflow> workflows) {
        Map<String, String> runs = new LinkedHashMap<>();
        for (Workflow workflow : workflows) {
            for (Workflow.Step step : workflow.steps()) {
                runs.merge(step.where(), code(step.run()), (one, other) -> one + "\n" + other);
            }
        }
        return runs;
    }

    /**
     * The steps of a job, of <workflows>, that run a wait, each with whether it or its job says how
     * long it may take. A step runs one where its own run waits, where what it runs names one of
     * <scripts>, the scripts that wait, or where it uses a composite action, of <workflows>, a step
     * of which runs one.
     */
    private static Map<String, Boolean> stepsThatWait(Set<String> scripts, List<Workflow> workflows) {
        Set<String> actions = new LinkedHashSet<>();
        int before;
        do {
            before = actions.size();
            for (Workflow workflow : workflows) {
                if (workflow.isAction() && workflow.steps().stream().anyMatch(step -> waits(step, scripts, actions))) {
                    actions.add(workflow.usedAs());
                }
            }
        } while (actions.size() > before);
        Map<String, Boolean> waiting = new LinkedHashMap<>();
        for (Workflow workflow : workflows) {
            for (Workflow.Job job : workflow.jobs()) {
                for (Workflow.Step step : job.steps()) {
                    if (waits(step, scripts, actions)) {
                        waiting.put(step.where(), job.yaml().containsKey("timeout-minutes")
                                || step.yaml().containsKey("timeout-minutes"));
                    }
                }
            }
        }
        return waiting;
    }

    private static List<String> unbounded(Map<String, Boolean> waiting) {
        return waiting.entrySet().stream().filter(it -> !it.getValue()).map(Map.Entry::getKey).toList();
    }

    private static boolean waits(Workflow.Step step, Set<String> scripts, Set<String> actions) {
        String runs = code(step.run());
        return found(WAITS, runs) || scripts.stream().anyMatch(runs::contains) || actions.stream().anyMatch(step::uses);
    }

    /** The scripts that wait, and the ones that run them, by file name: what one runs names the other. */
    private static Set<String> scriptsThatWait(Path root) throws IOException {
        Map<String, String> runs = new LinkedHashMap<>();
        for (Path script : scripts(root)) {
            runs.put(script.getFileName().toString(), code(Files.readString(script)));
        }
        Set<String> waiting = new LinkedHashSet<>();
        runs.forEach((script, code) -> {
            if (found(WAITS, code)) {
                waiting.add(script);
            }
        });
        int before;
        do {
            before = waiting.size();
            runs.forEach((script, code) -> {
                if (waiting.stream().anyMatch(code::contains)) {
                    waiting.add(script);
                }
            });
        } while (waiting.size() > before);
        return waiting;
    }

    /** What shell <text> runs: its lines but the ones that are comments. */
    private static String code(String text) {
        return text.lines().filter(line -> !line.strip().startsWith("#")).collect(Collectors.joining("\n"));
    }

    /** Every shell script of bin, packaging and the actions. */
    private static List<Path> scripts(Path root) throws IOException {
        List<Path> scripts = new ArrayList<>();
        for (String directory : List.of("bin", "packaging", ".github")) {
            try (Stream<Path> walked = Files.walk(root.resolve(directory))) {
                walked.filter(Files::isRegularFile).filter(it -> it.toString().endsWith(".sh")).forEach(scripts::add);
            }
        }
        return scripts.stream().sorted().toList();
    }
}
