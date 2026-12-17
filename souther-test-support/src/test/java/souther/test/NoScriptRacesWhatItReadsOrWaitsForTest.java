package souther.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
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
 * Two ways the shell passes or fails by how fast the machine is, which no change to this repository
 * makes, asked of the shell this repository runs: every script of {@code bin}, {@code packaging} and
 * the actions, and the {@code run} of every step of a workflow or a composite action that bash runs,
 * each read as {@link Shell} reads it: as commands and their parts, where the words of a command said
 * in a comment, a quote or a document are not run.
 *
 * <p>Each rule is said as what is let through, and what it does not know is refused: a form the
 * reading does not read as the shell does, a command after a pipe it does not know to read to the
 * end, a sleep anywhere but in the one shape of a wait, a step whose shell it cannot tell. So a new
 * way to write the thing a rule is about stops here, and the reply is to write it the known way or
 * to add it to what is known with why, and not that it passed unseen.
 *
 * <p>A pipe into a reader that stops before the end closes it while what writes it may have more to
 * write. That writer is killed by SIGPIPE, and under {@code pipefail} the pipeline fails with it: a
 * race on how much is written, which the save of a Maven cache lost to a cold cache's list. So a
 * pipe, {@code |} or {@code |&}, feeds only a command that reads its input to the end, by its name:
 * {@link #READS_WHOLE}, {@code grep} asked for no more than whether or so many, a {@code sed} that does
 * not quit, an {@code awk} that does not exit before its {@code END}, a {@code curl} that reads its
 * options from it, a {@code while} loop that does not leave before its input does, and a function
 * whose body reads it with one of those. What such a reader would read is otherwise given it whole, or what it answers is asked
 * of the shell: {@code [[ ]]}, {@code ${text%%$'\n'*}}.
 *
 * <p>A wait is two questions with two owners. Whether what it waits for is ready, or has stopped, is
 * the shell's that waits, and it asks for as long as that is running: a count of tries gives up after
 * so many seconds, and how many a machine takes to start a process is not this repository's to say.
 * How long it may take is the workflow's, as a {@code timeout-minutes}, which GitHub reads of a job and
 * of a job's step and of nothing in a composite action. So a {@code sleep} is only ever the pause of a
 * {@code while} or {@code until} loop that counts nothing, in its condition or its body: no
 * arithmetic, no comparison of numbers, no {@code SECONDS}; a {@code for} or {@code select} that sleeps
 * counts the items it goes through, and a sleep outside a loop waits for a time the script chose. A
 * wait is a sleep, or a question whether a process still runs; a step of a job that runs one, in its
 * own run, in a script it runs or in a composite action it uses, says how long it may take, or its job
 * does.
 */
class NoScriptRacesWhatItReadsOrWaitsForTest {

    /** What reads its input to the end whatever it is given, by its name. */
    private static final Set<String> READS_WHOLE = Set.of("base64", "cat", "cksum", "cut", "diff", "gzip", "jq",
            "md5sum", "od", "sha1sum", "sha256sum", "sha512sum", "shasum", "sort", "tail", "tar", "tee", "tr", "uniq",
            "wc", "xz", "zstd");

    /** A grep that stops at the first line it matches, or at so many, or once it knows a file matches. */
    private static final Pattern GREP_STOPS = Pattern.compile("\\s-(?:-(?:quiet|silent|max-count|files-with)|[A-Za-z]*[qmlL])");

    /** A sed script with a command that quits: {@code q} or {@code Q} where a command starts and ends. */
    private static final Pattern SED_QUITS = Pattern.compile("(?:^|[;{'\"\\s\\d/])[qQ](?=\\s*(?:[;}'\"\\d]|$))");

    private static final Pattern AWK_EXITS = Pattern.compile("\\bexit\\b");

    /** An awk program's {@code END} action, which runs once all its input is read; an exit there leaves nothing unread. */
    private static final Pattern AWK_AT_THE_END = Pattern.compile("\\bEND\\s*\\{[^{}]*}");

    /**
     * A curl told to read its options from its input, which it reads to the end where it reads its
     * options, before it sends anything.
     */
    private static final Pattern CURL_CONFIGURED = Pattern.compile("\\s(?:-K|--config)\\s+-(?:\\s|$)");

    /** What counts: arithmetic, a comparison of numbers, the shell's count of seconds, a sequence. */
    private static final Pattern COUNTS = Pattern.compile(
            "\\$\\(\\(|\\(\\(|\\blet\\s|\\bexpr\\s|\\bSECONDS\\b|\\s-(?:lt|le|gt|ge|eq|ne)\\s|\\bseq\\b");

    private static final Pattern A_PROCESS_STILL_RUNS = Pattern.compile("\\s-0(?:\\s|$)");

    private static final Set<String> LEAVES = Set.of("break", "exit", "return");

    @Test
    void theShellIsWrittenInTheFormsLetThroughAlone() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        List<Read> read = new ArrayList<>();
        for (Script script : scripts(root)) {
            read.add(read(script.where(), script.text()));
        }
        Map<String, List<Shell.Part>> functions = functions(read);
        read.addAll(runs(Workflow.everyOne(root)));
        List<String> refused = new ArrayList<>();
        for (Read it : read) {
            refused.addAll(refused(it, functions));
        }
        assertEquals(List.of(), refused, "shell that may race what it reads or what it waits for");
    }

    /**
     * A function the scripts define is read through: its input is the input of the first part of its
     * body, so it reads to the end where that does, and where every function of its name does.
     */
    @Test
    void aPipeIntoAFunctionIsAskedOfWhatItsBodyReadsWith() {
        Read read = read("a.sh", """
                whole() {
                    grep -E 'v[0-9]+' || true
                }
                first() {
                    head -n 1
                }
                find . | whole
                find . | first
                """);
        assertEquals(List.of("a.sh: a pipe into first, which is not known to read all it is given"),
                refused(read, functions(List.of(read))));
    }

    @Test
    void everyStepThatWaitsSaysHowLongItMayTake() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        List<Waiting> waiting = stepsThatWait(waitingNames(scripts(root)), Workflow.everyOne(root));
        assertFalse(waiting.isEmpty(), "no step of a job waits: what is asked here asks nothing");
        assertEquals(List.of(), unbounded(waiting),
                "steps that run a wait, and neither they nor their job say timeout-minutes");
    }

    /** What each rule is to refuse and to let through, of one command written each way it is. */
    @Test
    void whatIsLetThroughIsWhatIsNamedAndNoMore() {
        Map<String, Boolean> refuses = new LinkedHashMap<>();
        refuses.put("printf '%s\\n' \"$records\" | head -n 20 >&2", true);
        refuses.put("find \"$repository\" | /usr/bin/head -n 1", true);
        refuses.put("find . | LC_ALL=C command head -n 1", true);
        refuses.put("git ls-remote o | read first", true);
        refuses.put("seq 100000 |& head -n 1", true);
        refuses.put("find . | grep -q x", true);
        refuses.put("find . | sed 5q", true);
        refuses.put("find . | sed '/x/q'", true);
        refuses.put("find . | awk 'NR == 1 { print; exit }'", true);
        refuses.put("find . | xargs echo", true);
        refuses.put("find . | while read -r f; do\n  break\ndone", true);
        refuses.put("x=`date`", true);
        refuses.put("printf '%s' \"$data\" | curl -T - \"$url\"", true);
        refuses.put("printf 'header = \"%s\"\\n' \"$h\" | curl -q -K - \"$@\"", false);
        refuses.put("head -n 20 <<< \"$records\" >&2", false);
        refuses.put("find . | LC_ALL=C sort", false);
        refuses.put("find . | sed -n 's/q/x/p'", false);
        refuses.put("find . | grep -v x", false);
        refuses.put("printf '%s\\n' \"$s\" | awk 'NF != 2 { bad = 1 } END { exit bad }'", false);
        refuses.put("printf '%s\\n' \"$x\" | while IFS= read -r l; do :; done", false);
        refuses.put("x=\"$(jq -r '.a | .b' f)\"", false);
        refuses.put("# printf '%s\\n' \"$records\" | head -n 20", false);
        refuses.put("case \"$x\" in\n  a|b) echo ;;\nesac", false);
        refuses.put("for i in $(seq 1 30); do\n  [ -s port ] && break\n  sleep 1\ndone", true);
        refuses.put("for i in {1..30}; do sleep 1; done", true);
        refuses.put("for ((i = 0; i < 30; i++)); do\n  [ -s port ] && break\n  sleep 1\ndone", true);
        refuses.put("tries=0\nwhile [ ! -s port ] && [ \"$tries\" -lt 30 ]; do\n  sleep 1\n  tries=$((tries + 1))\ndone",
                true);
        refuses.put("for i in 1 2 3 4 5; do\n  curl -sf x && break\n  sleep 2\ndone", true);
        refuses.put("n=30\nuntil [ -s port ]; do\n  n=$((n - 1))\n  [ \"$n\" -eq 0 ] && exit 1\n  sleep 1\ndone", true);
        refuses.put("while [ ! -s port ]; do\n  :\ndone\nsleep 5", true);
        refuses.put("while [ ! -s port ] && kill -0 \"$pid\" 2>/dev/null; do\n  sleep 0.02\ndone", false);
        refuses.put("while true; do\n  case \"$(state)\" in\n    DONE) exit 0 ;;\n  esac\n  sleep 10\ndone", false);
        Map<String, Boolean> found = new LinkedHashMap<>();
        refuses.keySet().forEach(text -> found.put(text, !refused(read("a.sh", text), Map.of()).isEmpty()));
        assertEquals(refuses, found);
    }

    /**
     * A wait is bounded where a job runs it, by the step or by the job, whether the step's own run
     * writes it, a script it runs does, or a composite action it uses does, in a run or a script of
     * its own; and not inside the action, where GitHub reads no timeout-minutes. A run pwsh runs is
     * not bash's, and is not read as it.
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
                      - run: "# verify.sh"
                      - shell: pwsh
                        run: Start-Sleep 1; while ($true) { sleep 1 }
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
                        ".github/workflows/a.yml twice steps[0]: ./.github/actions/verify-cache"),
                unbounded(stepsThatWait(Set.of("verify.sh"), List.of(byScript, inline, workflow))));
    }

    /**
     * A script is one of a list, by its path, and what waits is a file name any of them has: two
     * scripts of one name are both read, in either order, a script that runs one that waits waits, and
     * one that names it in a comment does not.
     */
    @Test
    void everyScriptOfANameIsReadForWhetherItWaits() {
        Script waiting = new Script(Path.of("bin/verify.sh"), "while [ ! -s port ]; do sleep 1; done");
        Script not = new Script(Path.of("packaging/verify.sh"), "echo done");
        Script running = new Script(Path.of("bin/release.sh"), "\"$here/verify.sh\"");
        Script saying = new Script(Path.of("bin/notes.sh"), "# not verify.sh\necho done");
        assertEquals(List.of(Set.of("verify.sh", "release.sh"), Set.of("verify.sh", "release.sh")), List.of(
                waitingNames(List.of(waiting, not, running, saying)),
                waitingNames(List.of(saying, running, not, waiting))));
    }

    /**
     * Of a step, what it runs is shell, and what it is called is not; each step is read apart, however
     * it is called: two of one name that both pipe into a reader that stops are two, and two of one
     * name that do not are none, whatever a reading of the two as one would find where they meet. A
     * step pwsh runs is not read; one on the runners a matrix names is read as theirs; and one whose
     * shell the text does not tell, of runners of two kinds or of another expression, is refused.
     */
    @Test
    void aStepIsReadForWhatItRunsAndNotForWhatItIsCalled() {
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
                        run: "echo done # |"
                      - name: Inspect
                        run: head -n 1 input.txt
                  windows:
                    runs-on: windows-latest
                    steps:
                      - run: Get-ChildItem | Select-Object -First 1
                  linux:
                    strategy:
                      matrix:
                        runner: [ubuntu-latest]
                        include:
                          - { runner: ubuntu-24.04-arm, image: debian }
                    runs-on: ${{ matrix.runner }}
                    steps:
                      - run: echo done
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
                """);
        assertEquals(List.of(".github/workflows/a.yml j steps[1]: List", ".github/workflows/a.yml j steps[2]: List",
                        ".github/workflows/a.yml mixed steps[0]: echo done",
                        ".github/workflows/a.yml unnamed steps[0]: echo done"),
                runs(List.of(workflow)).stream().filter(it -> !refused(it, Map.of()).isEmpty()).map(Read::where).toList());
    }

    /** A script, by its path in the repository, and its text. */
    private record Script(Path path, String text) {

        String where() {
            return path.toString().replace('\\', '/');
        }

        /** What another names it by: its file name, which two scripts may share. */
        String name() {
            return path.getFileName().toString();
        }
    }

    /**
     * Shell this repository runs, a script or a step's run, read: where it is, as a test says it to a
     * reader, its commands, and why it is not read, where it is not, or "". Each is one of a list, and
     * never a key: what a step is called, or a script's file name, two may share.
     */
    private record Read(String where, List<Shell.Command> commands, String unread) {

        /** What it runs: its commands' code, with no comment and no document. */
        String code() {
            return commands.stream().map(Shell.Command::code).collect(Collectors.joining("\n"));
        }

        /** Its parts, of its commands one after another. */
        List<Shell.Part> parts() {
            return commands.stream().flatMap(it -> it.parts().stream()).toList();
        }
    }

    /**
     * A step of a job that runs a wait, by what it is said as, and whether it or its job says how
     * long it may take.
     */
    private record Waiting(String where, boolean bounded) {
    }

    /** <text>, the shell of <where>, read. */
    private static Read read(String where, String text) {
        try {
            return new Read(where, Shell.commands(where, text), "");
        } catch (Shell.Refused e) {
            return new Read(where, List.of(), e.getMessage()
                    + ", which the reading of the shell here does not read as the shell does");
        }
    }

    /** Of each function <read> defines, by its name, the first part of each body of that name. */
    private static Map<String, List<Shell.Part>> functions(List<Read> read) {
        Map<String, List<Shell.Part>> functions = new LinkedHashMap<>();
        for (Read it : read) {
            Set<String> begun = new LinkedHashSet<>();
            for (Shell.Command command : it.commands()) {
                if (!command.function().isEmpty() && begun.add(command.function()) && !command.parts().isEmpty()) {
                    functions.computeIfAbsent(command.function(), name -> new ArrayList<>()).add(command.parts().getFirst());
                }
            }
        }
        return functions;
    }

    /** What is refused of <read>, where <functions> are the functions the scripts define. */
    private static List<String> refused(Read read, Map<String, List<Shell.Part>> functions) {
        return read.unread().isEmpty() ? refused(read.where(), read.parts(), functions) : List.of(read.unread());
    }

    /** Each step's run of <workflows> that bash runs, read; one whose shell is not told is refused. */
    private static List<Read> runs(List<Workflow> workflows) {
        List<Read> runs = new ArrayList<>();
        for (Workflow workflow : workflows) {
            for (Workflow.Step step : workflow.steps()) {
                if (step.run().isEmpty()) {
                    continue;
                }
                if (step.shell().isEmpty()) {
                    runs.add(new Read(step.where(), List.of(), step.where()
                            + ": a step whose shell is not told, on runners the text does not name: say shell:"));
                } else if (step.runByBash()) {
                    runs.add(read(step.where(), step.run()));
                }
            }
        }
        return runs;
    }

    /** A loop being read: its reserved word, its parts so far, whether a pipe feeds it, and its sleeps. */
    private static final class Loop {

        final String kind;
        final boolean fed;
        final List<Shell.Part> parts = new ArrayList<>();
        int sleeps;

        Loop(String kind, boolean fed) {
            this.kind = kind;
            this.fed = fed;
        }
    }

    /**
     * What <parts>, a list of the shell of <where> in the order the shell reads it, is refused for,
     * of pipes and of sleeps, where <functions> are the functions the scripts define; and the groups
     * of each part read the same, apart.
     */
    private static List<String> refused(String where, List<Shell.Part> parts, Map<String, List<Shell.Part>> functions) {
        List<String> refused = new ArrayList<>();
        Deque<Loop> loops = new ArrayDeque<>();
        for (int at = 0; at < parts.size(); at++) {
            Shell.Part part = parts.get(at);
            String command = part.command();
            boolean fed = at > 0 && parts.get(at - 1).pipes();
            if (fed && !readsWhole(part, functions, new LinkedHashSet<>())) {
                refused.add(where + ": a pipe into " + part.own().lines().findFirst().orElse("").strip()
                        + ", which is not known to read all it is given");
            }
            loops.forEach(loop -> loop.parts.add(part));
            if (!part.loop().isEmpty()) {
                Loop loop = new Loop(part.loop(), fed);
                loop.parts.add(part);
                loops.push(loop);
            } else if (command.equals("done") && !loops.isEmpty()) {
                Loop loop = loops.pop();
                if (loop.fed && loop.parts.stream().anyMatch(it -> LEAVES.contains(it.command()))) {
                    refused.add(where + ": a pipe into a while loop that may leave before its input does");
                }
                if (loop.sleeps > 0 && !loop.kind.equals("while") && !loop.kind.equals("until")) {
                    refused.add(where + ": a " + loop.kind + " loop that sleeps, a wait that gives up after a count of tries");
                } else if (loop.sleeps > 0 && loop.parts.stream().anyMatch(it -> COUNTS.matcher(it.code()).find())) {
                    refused.add(where + ": a " + loop.kind
                            + " loop that sleeps and counts, a wait that gives up after a count of tries");
                }
            } else if (command.equals("sleep")) {
                if (loops.isEmpty()) {
                    refused.add(where + ": a sleep that is no loop's pause, a wait for a time the script chose");
                } else {
                    loops.peek().sleeps++;
                }
            }
            for (Shell.Group group : part.groups()) {
                refused.addAll(refused(where, group.parts(), functions));
            }
        }
        if (!loops.isEmpty()) {
            refused.add(where + ": a loop this does not see the end of");
        }
        return refused;
    }

    /**
     * Whether <part> reads what a pipe gives it to the end; a {@code while} is asked of its body at
     * its end, and a function of <functions> of the first part of each body of its name, but one of
     * <asked>, which a function that calls itself would ask again.
     */
    private static boolean readsWhole(Shell.Part part, Map<String, List<Shell.Part>> functions, Set<String> asked) {
        if (part.loop().equals("while")) {
            return true;
        }
        String command = part.command();
        return switch (command) {
            case "grep" -> !GREP_STOPS.matcher(part.own()).find();
            case "sed" -> !SED_QUITS.matcher(part.own()).find();
            case "awk" -> !AWK_EXITS.matcher(AWK_AT_THE_END.matcher(part.own()).replaceAll("")).find();
            case "curl" -> CURL_CONFIGURED.matcher(part.own()).find();
            default -> READS_WHOLE.contains(command) || (functions.containsKey(command) && asked.add(command)
                    && functions.get(command).stream().allMatch(it -> readsWhole(it, functions, asked)));
        };
    }

    /** Whether <parts>, or what they hold, wait: a sleep, or a question whether a process still runs. */
    private static boolean waits(List<Shell.Part> parts) {
        return parts.stream().flatMap(Shell.Part::andWhatItHolds).anyMatch(part -> {
            String command = part.command();
            return command.equals("sleep") || (command.equals("kill") && A_PROCESS_STILL_RUNS.matcher(part.own()).find());
        });
    }

    /**
     * The steps of a job, of <workflows>, that run a wait, each with whether it or its job says how
     * long it may take. A step runs one where its own run waits, where what it runs names one of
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

    private static boolean waits(Workflow.Step step, Set<String> scripts, Set<String> actions) {
        if (actions.stream().anyMatch(step::uses)) {
            return true;
        }
        if (step.run().isEmpty() || !step.runByBash()) {
            return false;
        }
        Read run = read(step.where(), step.run());
        return waits(run.parts()) || scripts.stream().anyMatch(run.code()::contains);
    }

    /**
     * The names of <scripts> that wait, and of the ones that run them, by what they run: what one
     * runs names the other by its file name, which two scripts may share, so a name waits where any
     * script of that name does. That is more than the script a step runs where two share a name, and
     * asks a step that runs the other to say how long it may take: what a name runs is not read here.
     */
    private static Set<String> waitingNames(List<Script> scripts) {
        List<Read> read = scripts.stream().map(it -> read(it.where(), it.text())).toList();
        Set<String> waiting = new LinkedHashSet<>();
        for (int at = 0; at < scripts.size(); at++) {
            if (waits(read.get(at).parts())) {
                waiting.add(scripts.get(at).name());
            }
        }
        int before;
        do {
            before = waiting.size();
            for (int at = 0; at < scripts.size(); at++) {
                if (waiting.stream().anyMatch(read.get(at).code()::contains)) {
                    waiting.add(scripts.get(at).name());
                }
            }
        } while (waiting.size() > before);
        return waiting;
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
            scripts.add(new Script(root.relativize(path), Files.readString(path)));
        }
        return scripts;
    }
}
