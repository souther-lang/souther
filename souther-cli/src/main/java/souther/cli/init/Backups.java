package souther.cli.init;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * Where the previous contents of a file this command edits are left.
 *
 * <p>Left every time, beside the file. Whether something else already holds them — a version
 * control system, say — is not asked. The only one who could answer is that system, run in the
 * project, and a project directory configures what its version control runs: a repository's
 * {@code .git/config} and {@code .gitattributes} name commands that git starts while answering the
 * simplest question about a file. This command reads the directory it is pointed at as data, and a
 * question it can only ask by running what the directory names is not asked.
 */
final class Backups {

    private Backups() {}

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
}
