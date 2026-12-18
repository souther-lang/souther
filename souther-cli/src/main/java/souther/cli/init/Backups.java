package souther.cli.init;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import souther.compiler.io.Place;
import souther.compiler.io.WholeFile;

/**
 * The previous contents of a file this command edits, kept beside it.
 *
 * <p>Kept every time. Whether something else already holds them — a version control system, say —
 * is not asked. The only one who could answer is that system, run in the project, and a project
 * directory configures what its version control runs: a repository's {@code .git/config} and
 * {@code .gitattributes} name commands that git starts while answering the simplest question about
 * a file. This command reads the directory it is pointed at as data, and a question it can only ask
 * by running what the directory names is not asked.
 */
final class Backups {

    private Backups() {}

    /** How the text of a file about to be edited is kept, answering where. */
    interface Keeping {
        Path keep(Path file) throws IOException;
    }

    /**
     * Gives the file {@code file} reaches a second name beside {@code file}, and answers it.
     * Answered only once the name is there, so a caller that edits after this returns has the
     * file as it was at the name it is handed.
     *
     * <p>At {@code <name>.orig}, or where that is taken, the first of {@code <name>.2.orig},
     * {@code <name>.3.orig} and on that is not. A name is taken when the system finds anything
     * there as the link is made, so a copy an earlier run left is the text the author had before
     * that run and is never written over by this one's.
     *
     * <p>A second name for the file and not a copy of it, a hard link: open to exactly whom the
     * file was — owner, group, permissions, access lists and whatever else the system keeps on it,
     * none of it copied, because nothing is. The edit then puts a new file at the build file's
     * name ({@link WholeFile#replace}), which leaves the file this name holds as it was. What is
     * kept is that file and not a snapshot of it: a name the file already had besides this one
     * still names it, and what is written through that name is what this one reads.
     *
     * <p>Where the system makes no second name — a file system without links, or a link to a file
     * on another device — nothing is kept and this refuses, so the caller edits nothing. A copy
     * would be a new file, which can be given no more of the file's access than Java reads.
     */
    static Path preserve(Path file) throws IOException {
        Path reached = Place.fileReachedBy(file);
        String name = file.getFileName().toString();
        for (int n = 1; ; n++) {
            Path copy = file.resolveSibling(n == 1 ? name + ".orig" : name + "." + n + ".orig");
            try {
                Files.createLink(copy, reached);
                return copy;
            } catch (FileAlreadyExistsException _) {
                // an earlier copy, or anything else at the name: the next one
            } catch (UnsupportedOperationException e) {
                throw new FileSystemException(copy.toString(), reached.toString(),
                        "this file system makes no second name for a file, so the previous text"
                                + " cannot be kept");
            }
        }
    }
}
