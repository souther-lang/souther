package souther.compiler.io;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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
 * place is replaced and not written into. One the run may not write to is refused as writing over
 * it would be. A second name for the same file, a hard link, keeps the text it had.
 *
 * <p>The file put in place of another has the other's access: its owner, group and permissions
 * where the system keeps POSIX permissions, its owner and access list where it keeps access lists.
 * All of it is given before a byte is written — the file is made so that only its maker can open
 * it, or made with the other's list — and read back; where any of it cannot be given, such as a
 * file another user owns or a group the run is not in, nothing is replaced and the refusal says
 * which. Access is neither widened nor narrowed in silence.
 *
 * <p>What is carried is what Java reads. An access list kept beside POSIX permissions, as macOS
 * and Linux can keep one, is not read, and one the directory gives every new file is given to the
 * file made here too, so on such a file system the access is the same as far as the permissions
 * and the owner say and no further.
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
     * Puts {@code bytes} at {@code name}, where nothing is yet, with the access of {@code like}, or
     * with what any new file of this run gets where {@code like} is null.
     *
     * <p>Nothing at the name is written over or through: a file, a link or anything else there is
     * refused with {@link FileAlreadyExistsException}, decided by the system as the file is made and
     * not by a look beforehand. What was made is removed again where it could not be written whole
     * or given that access.
     */
    static void create(Path name, byte[] bytes, Path like) throws IOException {
        OutputStream opened = opened(name, like);
        try (OutputStream out = opened) {
            out.write(bytes);
        } catch (IOException | RuntimeException e) {
            removing(name, e);
            throw e;
        }
    }

    /** Deletes {@code name}, which this made, after {@code failure}, which carries what is left. */
    private static void removing(Path name, Throwable failure) {
        try {
            Files.deleteIfExists(name);
        } catch (IOException left) {
            failure.addSuppressed(left);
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
        Path like = (there && !Files.isSymbolicLink(target)) ? target : null;
        for (int attempt = 0; ; attempt++) {
            // Under a name of its own, made rather than taken from a temporary-file call, so a file
            // that did not exist before is made with the permissions any new file of this run's is.
            Path part = target.resolveSibling(".souther-"
                    + Long.toHexString(ThreadLocalRandom.current().nextLong()) + ".part");
            try {
                create(part, bytes, like);
                return new Beside(part, target);
            } catch (FileAlreadyExistsException e) {
                if (attempt == 8) {
                    throw e;
                }
            }
        }
    }

    /**
     * {@code name} made, refusing anything already there, open to be written, and given the access
     * of {@code like} where that is not null — all before a byte is in it.
     *
     * <p>Opened before the access is given, so a file whose access does not let its maker write,
     * {@code r--r--r--} or writable through its group alone, is still written through what is open.
     * Made for its maker alone where the system keeps POSIX permissions, so that until the access
     * of {@code like} is given, nobody else can open it. Where the system keeps an access list
     * instead, it is made with {@code like}'s list.
     *
     * <p>Where the access cannot be given whole, what was made is removed, nothing is open, and
     * what is thrown names what could not be given.
     */
    static OutputStream opened(Path name, Path like) throws IOException {
        PosixFileAttributeView posix = like == null ? null : Files.getFileAttributeView(like,
                PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        AclFileAttributeView acl = (like == null || posix != null) ? null
                : Files.getFileAttributeView(like, AclFileAttributeView.class,
                        LinkOption.NOFOLLOW_LINKS);
        FileAttribute<?>[] atFirst = posix != null
                ? new FileAttribute<?>[] {PosixFilePermissions.asFileAttribute(EnumSet.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE))}
                : acl != null ? new FileAttribute<?>[] {new AccessList(acl.getAcl())}
                : new FileAttribute<?>[0];
        SeekableByteChannel channel = Files.newByteChannel(name, Set.of(
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS), atFirst);
        try {
            if (posix != null) {
                givenTheAccessOf(posix.readAttributes(), name);
            } else if (acl != null) {
                givenTheAccessOf(acl, name);
            }
            return Channels.newOutputStream(channel);
        } catch (IOException | RuntimeException e) {
            try {
                channel.close();
            } catch (IOException unclosed) {
                e.addSuppressed(unclosed);
            }
            removing(name, e);
            throw e;
        }
    }

    /** An access list given to a file as it is made, under the name the JDK reads it by. */
    private record AccessList(List<AclEntry> value) implements FileAttribute<List<AclEntry>> {
        @Override
        public String name() {
            return "acl:acl";
        }
    }

    /**
     * Gives {@code name} the owner, group and permissions {@code was} has, and reads them back.
     * The owner first, so a file another user owns is refused before it is given anything else.
     */
    private static void givenTheAccessOf(PosixFileAttributes was, Path name) throws IOException {
        PosixFileAttributeView made = Files.getFileAttributeView(name,
                PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        if (!made.getOwner().equals(was.owner())) {
            given(name, "the owner " + was.owner().getName(), () -> made.setOwner(was.owner()));
        }
        if (!made.readAttributes().group().equals(was.group())) {
            given(name, "the group " + was.group().getName(), () -> made.setGroup(was.group()));
        }
        made.setPermissions(was.permissions());
        PosixFileAttributes now = made.readAttributes();
        if (!now.owner().equals(was.owner()) || !now.group().equals(was.group())
                || !now.permissions().equals(was.permissions())) {
            throw new FileSystemException(name.toString(), null, "was given "
                    + PosixFilePermissions.toString(was.permissions()) + " for "
                    + was.owner().getName() + ":" + was.group().getName() + " and reads back "
                    + PosixFilePermissions.toString(now.permissions()) + " for "
                    + now.owner().getName() + ":" + now.group().getName());
        }
    }

    /** Gives {@code name} the owner and access list {@code was} has, and reads them back. */
    private static void givenTheAccessOf(AclFileAttributeView was, Path name) throws IOException {
        AclFileAttributeView made = Files.getFileAttributeView(name,
                AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        UserPrincipal owner = was.getOwner();
        if (!made.getOwner().equals(owner)) {
            given(name, "the owner " + owner.getName(), () -> made.setOwner(owner));
        }
        List<AclEntry> list = was.getAcl();
        if (!made.getAcl().equals(list)) {
            // What the directory hands every new file is added to the list it was made with;
            // set again, the list is the one given and nothing more.
            made.setAcl(list);
        }
        if (!made.getOwner().equals(owner) || !made.getAcl().equals(list)) {
            throw new FileSystemException(name.toString(), null, "was given the owner and access"
                    + " list of the file it replaces and does not read them back");
        }
    }

    /** One part of the access, given, or refused with what it was and why it could not be. */
    private static void given(Path name, String what, Giving giving) throws IOException {
        try {
            giving.give();
        } catch (IOException e) {
            throw new FileSystemException(name.toString(), null, what + " cannot be given to a file"
                    + " this run makes (" + e.getMessage() + "), so the file is not replaced");
        }
    }

    private interface Giving {
        void give() throws IOException;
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
