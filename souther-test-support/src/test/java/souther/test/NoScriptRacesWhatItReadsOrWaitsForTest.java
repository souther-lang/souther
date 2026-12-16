package souther.test;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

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
 * repository makes, held of every script of {@code bin}, {@code packaging} and the actions, and of
 * every workflow; each asked of what they run, with no comment line, where the words of a command
 * are said without running it.
 *
 * <p>A pipe into a reader that stops before the end, {@code head}, {@code grep -q} or {@code -m} or
 * {@code -l}, {@code read}, closes it while what writes it may have more to write; that writer is
 * killed by SIGPIPE, and under {@code pipefail} the pipeline fails with it. Whether it does is a race
 * on how much is written: the save of a Maven cache listed what it saves through {@code | head}, and
 * a cold cache's list killed the step. What such a reader reads is given it whole, or what it
 * answers is asked of the shell: {@code [[ ]]}, {@code ${text%%$'\n'*}}.
 *
 * <p>A wait on a process a script started is two questions with two owners. Whether what it waits
 * for is ready, or has stopped, is the script's, and it asks for as long as that is running: a count
 * of tries gives up after so many seconds, and how many a machine takes to start a process is not
 * this repository's to say. How long a step may take is the workflow's, as the step's
 * {@code timeout-minutes}, which ends a wait on what hangs; so every step that runs such a script,
 * directly or through another, says it.
 */
class NoScriptRacesWhatItReadsOrWaitsForTest {

    private static final Pattern INTO_A_READER_THAT_STOPS = Pattern.compile(
            "(?<![|])\\|(?![|])\\s*(?:head\\b|read\\b"
                    + "|grep\\b[^|\\n]*\\s-(?:-quiet|-silent|-max-count|-files-with|[A-Za-z]*[qlmL])"
                    + "|sed\\b[^|\\n]*[;{'0-9]\\s*q\\s*[;}'])");

    private static final Pattern COUNTED_WAIT = Pattern.compile(
            "\\bfor\\s+\\w+\\s+in\\s+(?:\\$\\(seq\\b[^)]*\\)|\\{\\d+\\.\\.\\d+\\})\\s*;?\\s*do\\b(?:(?!\\bdone\\b).)*\\bsleep\\b",
            Pattern.DOTALL);

    /** A wait on a process: asking whether it is still running. */
    private static final Pattern WAITS_ON_A_PROCESS = Pattern.compile("\\bkill\\s+-0\\b");

    @Test
    void nothingIsPipedIntoAReaderThatStopsBeforeItsEnd() throws IOException {
        assertEquals(List.of(), found(INTO_A_READER_THAT_STOPS),
                "pipes into a reader that may stop before what writes them has written all");
    }

    @Test
    void noWaitGivesUpAfterACountOfTries() throws IOException {
        assertEquals(List.of(), found(COUNTED_WAIT), "waits that give up after a count of tries");
    }

    @Test
    void everyStepThatWaitsOnAProcessSaysHowLongItMayTake() throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        Set<String> waiting = scriptsThatWait(root);
        assertFalse(waiting.isEmpty(), "no script waits on a process: what is asked here asks nothing");
        List<String> unbounded = new ArrayList<>();
        for (Path file : files(root)) {
            if (file.toString().endsWith(".sh")) {
                continue;
            }
            for (Map<String, Object> step : steps(file)) {
                String runs = code(String.valueOf(step.getOrDefault("run", "")));
                if (waiting.stream().anyMatch(runs::contains) && !step.containsKey("timeout-minutes")) {
                    unbounded.add(root.relativize(file) + ": " + runs.strip());
                }
            }
        }
        assertEquals(List.of(), unbounded, "steps that run a wait on a process and say no timeout-minutes");
    }

    /** What the first pattern is to find, and a form that reads to the end, which it is not. */
    @Test
    void aPipeIntoAReaderThatStopsIsFoundAndAHereStringIsNot() {
        assertFalse(found(INTO_A_READER_THAT_STOPS, "head -n 20 <<< \"$records\" >&2"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, "printf '%s\\n' \"$x\" | while IFS= read -r l; do :; done"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, code("# printf '%s\\n' \"$records\" | head -n 20")));
        assertEquals(List.of(true, true, true), Stream.of(
                "printf '%s\\n' \"$records\" | head -n 20 >&2",
                "if ! printf '%s' \"$v\" | grep -Eq '^[0-9]+$'; then",
                "git ls-remote o | read first").map(it -> found(INTO_A_READER_THAT_STOPS, it)).toList());
    }

    private static boolean found(Pattern pattern, String text) {
        return pattern.matcher(text).find();
    }

    private static List<String> found(Pattern pattern) throws IOException {
        Path root = RepositoryLayout.ofWorkingDirectory().root();
        List<String> where = new ArrayList<>();
        for (Path file : files(root)) {
            if (found(pattern, code(Files.readString(file)))) {
                where.add(root.relativize(file).toString());
            }
        }
        return where;
    }

    /**
     * The scripts that wait on a process, and the ones that run them, by file name: what one runs
     * names the other.
     */
    private static Set<String> scriptsThatWait(Path root) throws IOException {
        Map<String, String> runs = new LinkedHashMap<>();
        for (Path file : files(root)) {
            if (file.toString().endsWith(".sh")) {
                runs.put(file.getFileName().toString(), code(Files.readString(file)));
            }
        }
        Set<String> waiting = new LinkedHashSet<>();
        runs.forEach((script, code) -> {
            if (found(WAITS_ON_A_PROCESS, code)) {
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

    /** The steps of every job of a workflow, and of a composite action. */
    private static List<Map<String, Object>> steps(Path file) throws IOException {
        Map<?, ?> yaml = (Map<?, ?>) new Yaml(new SafeConstructor(new LoaderOptions())).load(Files.readString(file));
        List<Object> steps = new ArrayList<>();
        if (yaml.get("jobs") instanceof Map<?, ?> jobs) {
            for (Object job : jobs.values()) {
                if (job instanceof Map<?, ?> body && body.get("steps") instanceof List<?> its) {
                    steps.addAll(its);
                }
            }
        }
        if (yaml.get("runs") instanceof Map<?, ?> runs && runs.get("steps") instanceof List<?> its) {
            steps.addAll(its);
        }
        List<Map<String, Object>> read = new ArrayList<>();
        for (Object step : steps) {
            Map<String, Object> keyed = new LinkedHashMap<>();
            ((Map<?, ?>) step).forEach((key, value) -> keyed.put(String.valueOf(key), value));
            read.add(keyed);
        }
        return read;
    }

    /**
     * Every shell script of bin, packaging and the actions, every workflow, and every composite
     * action, whose steps are shell too.
     */
    private static List<Path> files(Path root) throws IOException {
        List<Path> files = new ArrayList<>();
        for (String directory : List.of("bin", "packaging", ".github")) {
            try (Stream<Path> walked = Files.walk(root.resolve(directory))) {
                walked.filter(Files::isRegularFile)
                        .filter(it -> it.toString().endsWith(".sh") || hasSteps(root.relativize(it)))
                        .forEach(files::add);
            }
        }
        return files.stream().sorted().toList();
    }

    /** Whether <file>, of the repository, is a workflow or a composite action. */
    private static boolean hasSteps(Path file) {
        String name = file.getFileName().toString();
        return (file.getParent().equals(Path.of(".github", "workflows")) && name.matches(".*\\.ya?ml"))
                || (file.startsWith(Path.of(".github", "actions")) && name.matches("action\\.ya?ml"));
    }
}
