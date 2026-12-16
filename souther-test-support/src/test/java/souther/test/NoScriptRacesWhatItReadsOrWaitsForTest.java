package souther.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Two ways a shell script passes or fails by how fast the machine is, which no change to this
 * repository makes, held of every script of {@code bin}, {@code packaging} and the actions, and of
 * every workflow.
 *
 * <p>A pipe into a reader that stops before the end, {@code head}, {@code grep -q} or {@code -m} or
 * {@code -l}, {@code read}, closes it while what writes it may have more to write; that writer is
 * killed by SIGPIPE, and under {@code pipefail} the pipeline fails with it. Whether it does is a race
 * on how much is written: the save of a Maven cache listed what it saves through {@code | head}, and
 * a cold cache's list killed the step. What such a reader reads is given it whole, or what it
 * answers is asked of the shell: {@code [[ ]]}, {@code ${text%%$'\n'*}}.
 *
 * <p>A wait that gives up after a count of tries gives up after so many seconds, and how many a
 * machine takes to start a process is not this repository's to say. A wait lasts as long as what it
 * waits for is running; a step's timeout ends a wait on what hangs.
 */
class NoScriptRacesWhatItReadsOrWaitsForTest {

    private static final Pattern INTO_A_READER_THAT_STOPS = Pattern.compile(
            "(?<![|])\\|(?![|])\\s*(?:head\\b|read\\b"
                    + "|grep\\b[^|\\n]*\\s-(?:-quiet|-silent|-max-count|-files-with|[A-Za-z]*[qlmL])"
                    + "|sed\\b[^|\\n]*[;{'0-9]\\s*q\\s*[;}'])");

    private static final Pattern COUNTED_WAIT = Pattern.compile(
            "\\bfor\\s+\\w+\\s+in\\s+(?:\\$\\(seq\\b[^)]*\\)|\\{\\d+\\.\\.\\d+\\})\\s*;?\\s*do\\b(?:(?!\\bdone\\b).)*\\bsleep\\b",
            Pattern.DOTALL);

    @Test
    void nothingIsPipedIntoAReaderThatStopsBeforeItsEnd() throws IOException {
        assertEquals(List.of(), found(INTO_A_READER_THAT_STOPS),
                "pipes into a reader that may stop before what writes them has written all");
    }

    @Test
    void noWaitGivesUpAfterACountOfTries() throws IOException {
        assertEquals(List.of(), found(COUNTED_WAIT), "waits that give up after a count of tries");
    }

    /** What the first pattern is to find, and a form that reads to the end, which it is not. */
    @Test
    void aPipeIntoAReaderThatStopsIsFoundAndAHereStringIsNot() {
        assertFalse(found(INTO_A_READER_THAT_STOPS, "head -n 20 <<< \"$records\" >&2"));
        assertFalse(found(INTO_A_READER_THAT_STOPS, "printf '%s\\n' \"$x\" | while IFS= read -r l; do :; done"));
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
        for (Path file : shell(root)) {
            if (found(pattern, Files.readString(file))) {
                where.add(root.relativize(file).toString());
            }
        }
        return where;
    }

    /** Every shell script of bin, packaging and the actions, and every workflow, whose steps are. */
    private static List<Path> shell(Path root) throws IOException {
        List<Path> files = new ArrayList<>();
        for (String directory : List.of("bin", "packaging", ".github")) {
            try (Stream<Path> walked = Files.walk(root.resolve(directory))) {
                walked.filter(Files::isRegularFile)
                        .filter(it -> it.toString().endsWith(".sh")
                                || (it.getParent().endsWith(Path.of(".github", "workflows"))
                                        && it.toString().endsWith(".yml")))
                        .forEach(files::add);
            }
        }
        return files.stream().sorted().toList();
    }
}
