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
 * repository makes, looked for in the shell this repository runs: every script of {@code bin},
 * {@code packaging} and the actions, and the {@code run} of every step of a workflow or a composite
 * action that bash runs, each with no comment line.
 *
 * <p>Two kinds of check are here, and they promise different things. Which shell runs a step's run
 * is read from the YAML, and that check is whole over what it knows: the shells GitHub names and the
 * runners it hosts, by their labels; a step whose shell is anything else, a self-hosted runner's
 * included, is refused until it says one. Of the shell, the check is a lint: it finds the forms known
 * here to race, as a pattern over the text, and promises nothing of any other way to write the same.
 * So the waits it asks to be bounded are the ones it finds, and every one of those is asked of: a
 * wait written another way is not found. What the shell does is held by running it: shellcheck
 * reads the scripts in CI, and the scripts a job relies on are run by the job.
 *
 * <p>A pipe into a reader that stops before the end closes it while what writes it may have more to
 * write; that writer is killed by SIGPIPE, and under {@code pipefail} the pipeline fails with it.
 * Whether it does is a race on how much is written: the save of a Maven cache listed what it saves
 * through {@code | head}, and a cold cache's list killed the step. What such a reader reads is given
 * it whole, or what it answers is asked of the shell: {@code [[ ]]}, {@code ${text%%$'\n'*}}. What is
 * found is the readers written here, {@code head}, {@code read}, {@code grep} with {@code -q},
 * {@code -m}, {@code -l} or {@code -L} and {@code sed} that quits, after a pipe, {@code |} or
 * {@code |&}, a line break or {@code command}.
 *
 * <p>A wait is two questions with two owners. Whether what it waits for is ready, or has stopped, is
 * the shell's that waits, and it asks for as long as that is running: a count of tries gives up after
 * so many seconds, and how many a machine takes to start a process is not this repository's to say.
 * What is found of that is a {@code for} over {@code $(seq …)} or {@code {1..N}} that sleeps. How
 * long a wait may take is the workflow's, as a {@code timeout-minutes}, which ends a wait on what
 * hangs, and which GitHub reads of a job and of a job's step and of nothing in a composite action.
 * A wait found is a loop that sleeps until something is so, and a question whether a process still
 * runs, in the text. So a step of a job that runs one found, written in its own {@code run} that bash
 * runs, in a script its run names by the script's file name, whatever shell runs it, or in a
 * composite action it uses, says how long it may take, or its job does; text that only mentions a
 * wait asks for it too, which costs a line of YAML. A script run by a name built some other way is
 * not found.
 */
class NoScriptRacesWhatItReadsOrWaitsForTest {

    /**
     * A pipe, {@code |} or {@code |&}, not an or, then any space, line breaks and continued lines, and
     * {@code command}, into a reader that stops before the end.
     */
    private static final Pattern INTO_A_READER_THAT_STOPS = Pattern.compile(
            "(?<![|])\\|&?(?![|])(?:\\s|\\\\\\n)*(?:command\\s+)?(?:head\\b|read\\b"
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
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        assertEquals(List.of(), found(INTO_A_READER_THAT_STOPS, shell(scripts(root), Workflow.everyOne(root))),
                "pipes into a reader that may stop before what writes them has written all");
    }

    @Test
    void noWaitGivesUpAfterACountOfTries() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        assertEquals(List.of(), found(COUNTED_WAIT, shell(scripts(root), Workflow.everyOne(root))),
                "waits that give up after a count of tries");
    }

    @Test
    void everyStepSaysTheShellItRunsWithWhereItsRunnersDoNot() throws IOException {
        assertEquals(List.of(), untold(Workflow.everyOne(RepositoryLayout.ofWorkingDirectory().root())),
                "steps whose shell the text does not tell: say shell: bash, sh, pwsh, powershell, cmd or python");
    }

    @Test
    void everyStepThatWaitsSaysHowLongItMayTake() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        List<Waiting> waiting = stepsThatWait(waitingNames(scripts(root)), Workflow.everyOne(root));
        assertFalse(waiting.isEmpty(), "no step of a job waits: what is asked here asks nothing");
        assertEquals(List.of(), unbounded(waiting),
                "steps that run a wait, and neither they nor their job say timeout-minutes");
    }

    /**
     * A wait is bounded where a job runs it, by the step or by the job, whether the step's own run
     * writes it, a script it runs does, or a composite action it uses does, in a run or a script of
     * its own; and not inside the action, where GitHub reads no timeout-minutes. A run pwsh runs is
     * not read as bash.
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
                    runs-on: ubuntu-latest
                    steps:
                      - uses: ./.github/actions/verify-cache
                        timeout-minutes: 3
                  job:
                    runs-on: ubuntu-latest
                    timeout-minutes: 10
                    steps:
                      - uses: ./.github/actions/verify-cache
                      - run: until [ -s port ]; do sleep 1; done
                  neither:
                    runs-on: ubuntu-latest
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
                      - shell: pwsh
                        run: Start-Sleep 1; while ($true) { sleep 1 }
                      - shell: pwsh
                        run: bash ./verify.sh
                  twice:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: ./.github/actions/verify-cache
                      - uses: ./.github/actions/verify-cache
                        timeout-minutes: 3
                """);
        assertEquals(List.of(
                        ".github/workflows/a.yml neither steps[0]: ./.github/actions/verify-cache",
                        ".github/workflows/a.yml neither steps[1]: ./.github/actions/maven/listen",
                        ".github/workflows/a.yml neither steps[2]: ./verify.sh",
                        ".github/workflows/a.yml neither steps[3]: Wait for the server",
                        ".github/workflows/a.yml neither steps[6]: bash ./verify.sh",
                        ".github/workflows/a.yml twice steps[0]: ./.github/actions/verify-cache"),
                unbounded(stepsThatWait(Set.of("verify.sh"), List.of(byScript, inline, workflow))));
    }

    /**
     * A script is one of a list, by its path, and what waits is a file name any of them has: two
     * scripts of one name are both read, in either order, and a script that runs one that waits waits.
     */
    @Test
    void everyScriptOfANameIsReadForWhetherItWaits() {
        Script waiting = new Script(Path.of("bin/verify.sh"), "while [ ! -s port ]; do sleep 1; done");
        Script not = new Script(Path.of("packaging/verify.sh"), "echo done");
        Script running = new Script(Path.of("bin/release.sh"), "\"$here/verify.sh\"");
        assertEquals(List.of(Set.of("verify.sh", "release.sh"), Set.of("verify.sh", "release.sh")), List.of(
                waitingNames(List.of(waiting, not, running)), waitingNames(List.of(running, not, waiting))));
    }

    /** What the patterns are to find, and forms that read to the end or wait for as long as it takes. */
    @Test
    void whatTheLintFindsIsTheFormsItNames() {
        assertFalse(found(INTO_A_READER_THAT_STOPS, "head -n 20 <<< \"$records\" >&2"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, "printf '%s\\n' \"$x\" | while IFS= read -r l; do :; done"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, code("# printf '%s\\n' \"$records\" | head -n 20")));
        assertFalse(found(COUNTED_WAIT, "while [ ! -s port ] && kill -0 \"$pid\" 2>/dev/null; do\n  sleep 0.02\ndone"));
        assertEquals(List.of(true, true, true, true, true, true, true, true), Stream.of(
                "printf '%s\\n' \"$records\" | head -n 20 >&2",
                "if ! printf '%s' \"$v\" | grep -Eq '^[0-9]+$'; then",
                "git ls-remote o | read first",
                "find \"$repository\" |\n    command head -n 1",
                "find \"$repository\" | \\\n    head -n 1",
                "seq 100000 |& head -n 1",
                "find . | sed '5q'",
                "for i in {1..30}; do sleep 1; done").map(it -> found(INTO_A_READER_THAT_STOPS, it) || found(COUNTED_WAIT, it)).toList());
    }

    /**
     * Of a step, what it runs is shell, and what it is called is not; each step is read apart, however
     * it is called, and by the shell that runs it: two of one name that both pipe into a reader that
     * stops are two, a run pwsh runs is not bash's, a matrix's runners are read from the matrix, a
     * job's default is the shell of its steps, and a step whose shell the text does not tell, on a
     * runner GitHub does not host or by a shell named otherwise than GitHub names its own, is told
     * apart.
     */
    @Test
    void aStepIsReadForWhatItRunsAndByTheShellThatRunsIt() {
        Workflow workflow = Workflow.of(".github/workflows/a.yml", """
                jobs:
                  j:
                    runs-on: ubuntu-latest
                    steps:
                      - name: Say why find | head is not written here
                        run: ./bin/verify.sh
                      - name: List
                        run: |
                          find "$repository" |
                              command head -n 1
                      - name: List
                        run: git ls-remote o | read first
                      - name: Inspect
                        run: head -n 1 input.txt
                      - shell:
                        run: echo done
                      - run: |
                          # the first command names the step
                          find . | head -n 1
                  windows:
                    runs-on: windows-latest
                    steps:
                      - run: Get-ChildItem | Select-Object -First 1 | head
                  linux:
                    strategy:
                      matrix:
                        runner: [ubuntu-latest]
                        include:
                          - { runner: ubuntu-24.04-arm, image: debian }
                    runs-on: ${{ matrix.runner }}
                    steps:
                      - run: find . | head -n 1
                  mixed:
                    strategy:
                      matrix:
                        include:
                          - { on: ubuntu-latest }
                          - { on: windows-latest }
                    runs-on: ${{ matrix.on }}
                    steps:
                      - run: echo done
                      - shell: bash
                        run: echo done
                  unnamed:
                    runs-on: ${{ inputs.runner }}
                    steps:
                      - run: echo done
                  hosted:
                    runs-on: self-hosted
                    steps:
                      - run: echo done
                      - shell: ${{ inputs.shell }}
                        run: echo done
                      - shell: bash -e {0}
                        run: echo done
                      - shell: bash
                        run: echo done
                  computed:
                    strategy:
                      matrix: ${{ fromJSON(inputs.matrix) }}
                    runs-on: ${{ matrix.os }}
                    steps:
                      - run: echo done
                  included:
                    strategy:
                      matrix:
                        os: [ubuntu-latest]
                        include: ${{ fromJSON(inputs.extra) }}
                    runs-on: ${{ matrix.os }}
                    steps:
                      - run: echo done
                  defaulted:
                    runs-on: self-hosted
                    defaults:
                      run:
                        shell: bash
                    steps:
                      - run: find . | head -n 1
                """);
        Workflow action = Workflow.of(".github/actions/a/action.yml", """
                runs:
                  using: composite
                  steps:
                    - run: echo done
                    - shell: bash
                      run: echo done
                """);
        Workflow defaults = Workflow.of(".github/workflows/b.yml", """
                defaults:
                  run:
                    shell: bash
                jobs:
                  hosted:
                    runs-on: self-hosted
                    steps:
                      - run: find . | head -n 1
                  own:
                    runs-on: ubuntu-latest
                    defaults:
                      run:
                        shell: pwsh
                    steps:
                      - run: find . | head -n 1
                """);
        assertEquals(List.of(List.of(".github/workflows/a.yml j steps[1]: List", ".github/workflows/a.yml j steps[2]: List",
                                ".github/workflows/a.yml j steps[5]: find . | head -n 1",
                                ".github/workflows/a.yml linux steps[0]: find . | head -n 1",
                                ".github/workflows/a.yml defaulted steps[0]: find . | head -n 1",
                                ".github/workflows/b.yml hosted steps[0]: find . | head -n 1"),
                        List.of(".github/workflows/a.yml j steps[4]: echo done",
                                ".github/workflows/a.yml mixed steps[0]: echo done", ".github/workflows/a.yml unnamed steps[0]: echo done",
                                ".github/workflows/a.yml hosted steps[0]: echo done", ".github/workflows/a.yml hosted steps[1]: echo done",
                                ".github/workflows/a.yml hosted steps[2]: echo done",
                                ".github/workflows/a.yml computed steps[0]: echo done", ".github/workflows/a.yml included steps[0]: echo done",
                                ".github/actions/a/action.yml steps[0]: echo done")),
                List.of(found(INTO_A_READER_THAT_STOPS, runs(List.of(workflow, defaults))),
                        untold(List.of(workflow, action, defaults))));
    }

    /**
     * A scalar is read as GitHub reads it: true and false the only booleans, nothing the only null,
     * and every other plain value, a number, a time or a word YAML 1.1 takes for a boolean, its text;
     * an alias is what its anchor names; a key {@code <<} merges nothing.
     */
    @Test
    void aWorkflowIsReadAsGitHubReadsItsYaml() {
        Workflow read = Workflow.of(".github/workflows/a.yml", """
                on: push
                jobs:
                  j:
                    number: 1
                    quoted: '1'
                    word: yes
                    yes: True
                    no: false
                    none: ~
                    time: 2026-01-01
                    anchored: &a { x: 1 }
                    aliased: *a
                    <<: { merged: 1 }
                """);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("number", "1");
        expected.put("quoted", "1");
        expected.put("word", "yes");
        expected.put("yes", true);
        expected.put("no", false);
        expected.put("none", null);
        expected.put("time", "2026-01-01");
        expected.put("anchored", Map.of("x", "1"));
        expected.put("aliased", Map.of("x", "1"));
        expected.put("<<", Map.of("merged", "1"));
        assertEquals(expected, read.jobs().getFirst().yaml());
    }

    /** Each shell GitHub names is told as what it is, and any other name, or a command, is untold. */
    @Test
    void aShellIsToldByTheNamesGitHubGivesItsOwn() {
        assertEquals(List.of(Workflow.Shell.BASH, Workflow.Shell.BASH, Workflow.Shell.OTHER, Workflow.Shell.OTHER,
                        Workflow.Shell.OTHER, Workflow.Shell.OTHER, Workflow.Shell.UNTOLD, Workflow.Shell.UNTOLD, Workflow.Shell.UNTOLD),
                Stream.of("bash", "sh", "pwsh", "powershell", "cmd", "python", "bash -e {0}", "zsh", "null")
                        .map(Workflow.Shell::named).toList());
    }

    private static boolean found(Pattern pattern, String text) {
        return pattern.matcher(text).find();
    }

    /**
     * Shell this repository runs, a script or a step's run, and where it is, as a test says it to a
     * reader. Each is one of a list, and never a key: what a step is called, or a script's file name,
     * two may share.
     */
    private record Shell(String where, String code) {
    }

    /** A script, by its path in the repository, and what it runs. */
    private record Script(Path path, String code) {

        /** What another names it by: its file name, which two scripts may share. */
        String name() {
            return path.getFileName().toString();
        }
    }

    /**
     * A step of a job that runs a wait, by what it is said as, and whether it or its job says how
     * long it may take.
     */
    private record Waiting(String where, boolean bounded) {
    }

    /** Where, of what each runs, <pattern> is found. */
    private static List<String> found(Pattern pattern, List<Shell> shell) {
        return shell.stream().filter(it -> found(pattern, it.code())).map(Shell::where).toList();
    }

    /** The shell this repository runs: each of <scripts>, and each run of a step of <workflows> bash runs. */
    private static List<Shell> shell(List<Script> scripts, List<Workflow> workflows) {
        List<Shell> shell = new ArrayList<>();
        for (Script script : scripts) {
            shell.add(new Shell(script.path().toString().replace('\\', '/'), script.code()));
        }
        shell.addAll(runs(workflows));
        return shell;
    }

    /** What bash runs of <step>: its run with no comment line, or "" where another shell runs it. */
    private static String bashRun(Workflow.Step step) {
        return step.runByBash() ? code(step.run()) : "";
    }

    /** What each step of <workflows> that bash runs runs. */
    private static List<Shell> runs(List<Workflow> workflows) {
        List<Shell> runs = new ArrayList<>();
        for (Workflow workflow : workflows) {
            for (Workflow.Step step : workflow.steps()) {
                if (!step.run().isEmpty() && step.runByBash()) {
                    runs.add(new Shell(step.where(), code(step.run())));
                }
            }
        }
        return runs;
    }

    /** The steps of <workflows> with a run whose shell the text does not tell. */
    private static List<String> untold(List<Workflow> workflows) {
        return workflows.stream().flatMap(it -> it.steps().stream())
                .filter(step -> !step.run().isEmpty() && step.shell() == Workflow.Shell.UNTOLD)
                .map(Workflow.Step::where).toList();
    }

    /**
     * The steps of a job, of <workflows>, that run a wait, each with whether it or its job says how
     * long it may take. A step runs one where what bash runs of it waits, where that names one of
     * <scripts>, the scripts that wait, or where it uses a composite action, of <workflows>, a step
     * of which runs one.
     */
    private static List<Waiting> stepsThatWait(Set<String> scripts, List<Workflow> workflows) {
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
        List<Waiting> waiting = new ArrayList<>();
        for (Workflow workflow : workflows) {
            for (Workflow.Job job : workflow.jobs()) {
                for (Workflow.Step step : job.steps()) {
                    if (waits(step, scripts, actions)) {
                        waiting.add(new Waiting(step.where(), job.yaml().containsKey("timeout-minutes")
                                || step.yaml().containsKey("timeout-minutes")));
                    }
                }
            }
        }
        return waiting;
    }

    private static List<String> unbounded(List<Waiting> waiting) {
        return waiting.stream().filter(it -> !it.bounded()).map(Waiting::where).toList();
    }

    /**
     * Whether <step> runs a wait that is found: one written in what bash runs of it, which is read as
     * shell; a script of <scripts> named in its run, whatever shell runs it, since any of them can
     * run a script; or an action of <actions> it uses.
     */
    private static boolean waits(Workflow.Step step, Set<String> scripts, Set<String> actions) {
        String runs = code(step.run());
        return found(WAITS, bashRun(step)) || scripts.stream().anyMatch(runs::contains)
                || actions.stream().anyMatch(step::uses);
    }

    /**
     * The names of <scripts> that wait, and of the ones that run them: what one runs names the other
     * by its file name, which two scripts may share, so a name waits where any script of that name
     * does. That is more than the script a step runs where two share a name, and asks a step that
     * runs the other to say how long it may take.
     */
    private static Set<String> waitingNames(List<Script> scripts) {
        Set<String> waiting = new LinkedHashSet<>();
        for (Script script : scripts) {
            if (found(WAITS, script.code())) {
                waiting.add(script.name());
            }
        }
        int before;
        do {
            before = waiting.size();
            for (Script script : scripts) {
                if (waiting.stream().anyMatch(script.code()::contains)) {
                    waiting.add(script.name());
                }
            }
        } while (waiting.size() > before);
        return waiting;
    }

    /** What shell <text> runs: its lines but the ones that are comments. */
    private static String code(String text) {
        return text.lines().filter(line -> !line.strip().startsWith("#")).collect(Collectors.joining("\n"));
    }

    /** Every shell script of bin, packaging and the actions, read once, by its path from <root>. */
    private static List<Script> scripts(Path root) throws IOException {
        List<Path> paths = new ArrayList<>();
        for (String directory : List.of("bin", "packaging", ".github")) {
            try (Stream<Path> walked = Files.walk(root.resolve(directory))) {
                walked.filter(Files::isRegularFile).filter(it -> it.toString().endsWith(".sh")).forEach(paths::add);
            }
        }
        List<Script> scripts = new ArrayList<>();
        for (Path path : paths.stream().sorted().toList()) {
            scripts.add(new Script(root.relativize(path), code(Files.readString(path))));
        }
        return scripts;
    }
}
