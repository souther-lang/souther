package souther.compiler.io;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A file written whole beside where it goes, and then moved there in one step.
 *
 * <p>Whoever reads the name sees what was there before or all of what was written, and never part
 * of it: a run that fails, or is ended, while it writes leaves the name as it found it. A file
 * written over in place holds, after a failure part way through, the start of one text and
 * nothing of the other.
 *
 * <p>The file goes where a write through the path would put it ({@link Place#fileReachedBy}): a
 * link at the name or on the way to it is followed, so a link to a file is left as it is and the
 * file it leads to is replaced, and a {@code ..} is taken where the system takes it. What is at that
 * place is replaced and not written into. A file that is there keeps its permissions, and one the
 * run may not write to is refused as writing over it would be. A second name for the same file, a
 * hard link, keeps the text it had.
 */
public final class WholeFile {

    private WholeFile() {}

    /**
     * Puts {@code bytes} at the place {@code target} reaches, replacing what is there, and answers
     * that place. What was written beside it and could not be removed after a failure is carried by
     * what is thrown, as suppressed ({@link Beside#close}).
     */
    public static Path replace(Path target, byte[] bytes) throws IOException {
        try (Beside written = beside(target, bytes)) {
            return written.moveIntoPlace();
        }
    }

    /**
     * Lets go of {@code written} after {@code failure}: what it could not remove is carried by the
     * failure, as suppressed, and does not take its place.
     */
    public static void letGo(Beside written, Throwable failure) {
        try {
            written.close();
        } catch (IOException left) {
            failure.addSuppressed(left);
        }
    }

    /**
     * {@code bytes} written beside the place {@code target} reaches and not yet at it. Several of
     * these are made before any is moved, so a caller placing many files changes none of them where
     * one of them could not be written.
     */
    public static Beside beside(Path target, byte[] bytes) throws IOException {
        return besideTheName(Place.fileReachedBy(target), bytes);
    }

    /**
     * {@code bytes} written beside {@code target} as it is named, which is replaced by the move and
     * not followed: for a caller that has looked at every name on the way itself and refuses a link
     * among them ({@link ConfinedTree}), so that a link put at the name after it looked is replaced
     * rather than written through.
     */
    static Beside besideTheName(Path target, byte[] bytes) throws IOException {
        boolean there = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
        if (there && !Files.isSymbolicLink(target) && !Files.isWritable(target)) {
            throw new AccessDeniedException(target.toString(), null, "is not writable");
        }
        Path part = created(target);
        Beside beside = new Beside(part, target);
        try {
            try (OutputStream out = Files.newOutputStream(part, StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS)) {
                out.write(bytes);
            }
            if (there && !Files.isSymbolicLink(target)
                    && Files.getFileStore(part).supportsFileAttributeView(
                            PosixFileAttributeView.class)) {
                Files.setPosixFilePermissions(part,
                        Files.getPosixFilePermissions(target, LinkOption.NOFOLLOW_LINKS));
            }
            return beside;
        } catch (IOException | RuntimeException e) {
            letGo(beside, e);
            throw e;
        }
    }

    /**
     * A new, empty file in the directory {@code target} is in, under a name of its own. Created
     * rather than taken from a temporary-file call, so a file that did not exist before is made
     * with the permissions any new file of this run's is.
     */
    private static Path created(Path target) throws IOException {
        for (int attempt = 0; ; attempt++) {
            Path part = target.resolveSibling(".souther-"
                    + Long.toHexString(ThreadLocalRandom.current().nextLong()) + ".part");
            try {
                Files.newOutputStream(part, StandardOpenOption.CREATE_NEW,
                        StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).close();
                return part;
            } catch (FileAlreadyExistsException e) {
                if (attempt == 8) {
                    throw e;
                }
            }
        }
    }

    /** Written beside its target, and moved there or let go of. */
    public static final class Beside implements AutoCloseable {

        private final Path part;
        private final Path target;
        private boolean moved;

        private Beside(Path part, Path target) {
            this.part = part;
            this.target = target;
        }

        /** Moves what was written to the target in one step, and answers the target. */
        public Path moveIntoPlace() throws IOException {
            try {
                Files.move(part, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                throw new IOException(target + " cannot be replaced in one step where it is", e);
            }
            moved = true;
            return target;
        }

        /** The name it goes to. */
        public Path target() {
            return target;
        }

        /**
         * Deletes what was written where it was not moved.
         *
         * <p>Not moved is after a failure, and what could not be deleted is thrown to be carried
         * beside it: closed by a {@code try} with resources, or by {@link #letGo}, it is that
         * failure's suppressed and never takes its place. The target is as it was either way, and
         * the file left beside it is the one thing a reader has to be told of.
         *
         * @throws IOException naming the file left, where it could not be deleted
         */
        @Override
        public void close() throws IOException {
            if (moved) {
                return;
            }
            try {
                Files.deleteIfExists(part);
            } catch (IOException e) {
                throw new IOException("left " + part + ", which could not be removed: " + e, e);
            }
        }
    }
}
