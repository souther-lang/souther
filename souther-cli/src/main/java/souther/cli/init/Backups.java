package souther.cli.init;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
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

    /**
     * Keeps what {@code file} holds before it is edited beside it, and answers where. Answered only
     * once they are there, so a caller that edits after this returns has the previous contents at
     * the name it is handed. {@code contents} is what the caller read from the file.
     *
     * <p>At {@code <name>.orig}, or where that is taken, the first of {@code <name>.2.orig},
     * {@code <name>.3.orig} and on that is not. A name is taken when the system finds anything
     * there as the copy is made, so a copy an earlier run left is the text the author had before
     * that run and is never written over by this one's.
     *
     * <p>The copy is the file itself under a second name, a hard link, so it is open to exactly
     * whom the file is — permissions, group, access lists and whatever else the system keeps on the
     * file, none of which is copied, because nothing is. The edit then puts a new file at the
     * build file's name ({@link WholeFile#replace}), and the link keeps the file as it was. Where
     * the system makes no second name — a file system without links, a file on another device than
     * the name beside the link — the contents are written into a new file given the file's access
     * before a byte is in it ({@link WholeFile#create}).
     */
    static Path preserve(Path file, byte[] contents) throws IOException {
        Path reached = Place.fileReachedBy(file);
        String name = file.getFileName().toString();
        for (int n = 1; ; n++) {
            Path copy = file.resolveSibling(n == 1 ? name + ".orig" : name + "." + n + ".orig");
            try {
                kept(copy, reached, contents);
                return copy;
            } catch (FileAlreadyExistsException _) {
                // an earlier copy, or anything else at the name: the next one
            }
        }
    }

    private static void kept(Path copy, Path reached, byte[] contents) throws IOException {
        try {
            Files.createLink(copy, reached);
        } catch (FileAlreadyExistsException taken) {
            throw taken;
        } catch (IOException | UnsupportedOperationException noSecondName) {
            WholeFile.create(copy, contents, reached);
        }
    }
}
