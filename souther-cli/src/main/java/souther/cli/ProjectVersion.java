package souther.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import souther.compiler.command.Why;
import souther.compiler.io.Place;

/**
 * The Souther a project says its direct command-line use requires, read from the nearest
 * {@code .souther-version} at or above a directory.
 *
 * <p>An assertion and not a selection: the file names the version a command must be run under, and
 * nothing here finds another Souther to run it under. The file holds one line, an exact version,
 * compared as text — no range and no alias, and nothing normalised on the way: a line with
 * whitespace in it, a blank line after it, or no line at all names no version, and what a file that
 * does not is refused for is said rather than read as the nearest thing it resembles.
 */
public sealed interface ProjectVersion {

    /** The file's name, which is also what a refusal names and what {@code init} writes. */
    String FILE = ".souther-version";

    /** No file at or above the directory. */
    record Absent() implements ProjectVersion {}

    /** The nearest file, and the version it names. */
    record Declared(Path file, String version) implements ProjectVersion {}

    /** The nearest file, which does not hold exactly one version on one line. */
    record Malformed(Path file) implements ProjectVersion {}

    /** The nearest file, which could not be read, and why. */
    record Unreadable(Path file, String reason) implements ProjectVersion {}

    /**
     * What the nearest file at or above {@code directory} says. The nearest one wins.
     *
     * <p>Whatever is named that is there is the file, a directory or a link to nothing included: a
     * project that holds something it did not mean to under this name is told so, and not run as
     * though it held none. A link is looked at as itself, because the nearest file is the one that
     * is written, whether or not what it points at can be read.
     *
     * <p>Above is on disk: the directories the system finds by {@code ..} from the place the
     * directory reaches ({@link Place}), and not the names before it in how it is spelled. Where
     * that place cannot be worked out, which files are above it cannot be either, and the file is
     * unreadable for that reason.
     */
    static ProjectVersion nearest(Path directory) {
        Path start;
        try {
            start = Place.reachedBy(directory);
        } catch (IOException e) {
            return new Unreadable(directory.toAbsolutePath().resolve(FILE), Why.of(e));
        }
        for (Path at = start; at != null; at = at.getParent()) {
            Path file = at.resolve(FILE);
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                return read(file);
            }
        }
        return new Absent();
    }

    private static ProjectVersion read(Path file) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file);
        } catch (IOException e) {
            return new Unreadable(file, Why.of(e));
        }
        boolean oneVersion = lines.size() == 1 && !lines.get(0).isEmpty()
                && lines.get(0).chars().noneMatch(Character::isWhitespace);
        return oneVersion ? new Declared(file, lines.get(0)) : new Malformed(file);
    }
}
