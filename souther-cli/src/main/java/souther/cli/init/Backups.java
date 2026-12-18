package souther.cli.init;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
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

    /**
     * Keeps {@code contents}, what {@code file} holds before it is edited, beside it, and answers
     * where. Answered only once they are there, so a caller that edits after this returns has the
     * previous contents at the name it is handed.
     *
     * <p>At {@code <name>.orig}, or where that is taken, the first of {@code <name>.2.orig},
     * {@code <name>.3.orig} and on that is not. A name is taken when the system finds anything
     * there as the copy is made, so a copy an earlier run left is the text the author had before
     * that run and is never written over by this one's.
     *
     * <p>Readable by no one {@code file} keeps out: the copy is given the access of the file the
     * name reaches before anything is written into it ({@link WholeFile#create}).
     */
    static Path preserve(Path file, byte[] contents) throws IOException {
        Path like = Place.fileReachedBy(file);
        String name = file.getFileName().toString();
        for (int n = 1; ; n++) {
            Path copy = file.resolveSibling(n == 1 ? name + ".orig" : name + "." + n + ".orig");
            try {
                WholeFile.create(copy, contents, like);
                return copy;
            } catch (FileAlreadyExistsException _) {
                // an earlier copy, or anything else at the name: the next one
            }
        }
    }
}
