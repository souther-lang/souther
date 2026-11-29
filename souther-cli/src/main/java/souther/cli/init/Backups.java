package souther.cli.init;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import souther.compiler.io.Place;

/**
 * Whether the previous contents of a file this command edits have to be left beside it, and where.
 *
 * <p>Left, unless the file is one a version control system is already holding the previous contents
 * of. A {@code .orig} next to a tracked, unmodified file is a second copy of what {@code git diff}
 * would say better, and it is the author who then has to delete it.
 *
 * <p>Both halves are asked. A file git does not track has no previous contents anywhere; a file
 * that is tracked but already edited has a recorded version that is not what this command is about
 * to overwrite.
 *
 * <p>Asked of the git the run's {@code PATH} names, run with the run's environment: which git
 * answers, and what it reads from its environment, are the run's and not this process's.
 */
final class Backups {

    private Backups() {}

    /**
     * Whether a copy has to be left beside {@code file} before it is written over, asked in the
     * environment {@code variables} gives, a relative {@code PATH} entry of which is read from
     * {@code here}.
     */
    static boolean areNeededFor(Path file, Map<String, String> variables, Path here) {
        Optional<Path> git = SearchPath.find("git", variables, here);
        if (git.isEmpty()) {
            return true;   // no git to ask, so nothing is known to hold the previous contents
        }
        // Git is asked of the file the edit writes, which is the place the name reaches: git reads
        // a `..` in a path by its text, and a link is not the text it leads to.
        Path place;
        try {
            place = Place.fileReachedBy(file);
        } catch (IOException _) {
            return true;   // where the file is cannot be said, so neither can what holds it
        }
        Path directory = place.getParent();
        String name = place.toString();
        if (!ran(git.get(), variables, directory, "ls-files", "--error-unmatch", "--", name)) {
            return true;   // untracked, ignored, or not in a repository at all
        }
        return !ran(git.get(), variables, directory, "diff", "--quiet", "HEAD", "--", name);
    }

    /**
     * Where the copy of {@code file} goes: {@code <name>.orig}, or where that is taken, the first of
     * {@code <name>.2.orig}, {@code <name>.3.orig} and on that is not. A copy an earlier run left is
     * the text the author had before that run, and is not written over by this one's.
     */
    static Path copyBeside(Path file) {
        String name = file.getFileName().toString();
        Path copy = file.resolveSibling(name + ".orig");
        for (int n = 2; Files.exists(copy, LinkOption.NOFOLLOW_LINKS); n++) {
            copy = file.resolveSibling(name + "." + n + ".orig");
        }
        return copy;
    }

    /**
     * Whether git ran and answered that it succeeded.
     *
     * <p>Anything else — git could not be started, the process was interrupted, it took too long — is
     * answered as though the question could not be settled, and the copy is kept. What this decides
     * is whether the author's own text is recoverable, and the safe answer to not knowing is to
     * leave it beside them. A git that is not waited for is ended, so none outlives the question.
     */
    private static boolean ran(Path git, Map<String, String> variables, Path directory,
                               String... arguments) {
        List<String> command = new ArrayList<>();
        command.add(git.toString());
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().clear();
        builder.environment().putAll(variables);
        Process process;
        try {
            process = builder.start();
        } catch (IOException _) {
            return false;
        }
        try {
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroy();
                return false;
            }
            return process.exitValue() == 0;
        } catch (InterruptedException _) {
            process.destroy();
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
