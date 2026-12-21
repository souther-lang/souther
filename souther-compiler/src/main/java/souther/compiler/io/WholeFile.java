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
 * <p>The file put in place of another has the other's access as Java reads it: its owner, group
 * and permissions where Java reads POSIX permissions, its owner and access list where it reads an
 * access list, and where it reads neither, nothing is replaced ({@link Access}).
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
     * Puts {@code bytes} at {@code name}, where nothing is yet, with the access of the file
     * {@code like}.
     *
     * <p>Nothing at the name is written over or through: a file, a link or anything else there is
     * refused with {@link FileAlreadyExistsException}, decided by the system as the file is made and
     * not by a look beforehand. What was made is removed again where it could not be written whole
     * or given that access.
     */
    static void create(Path name, byte[] bytes, Path like) throws IOException {
        create(name, bytes, Access.of(like));
    }

    private static void create(Path name, byte[] bytes, Access access) throws IOException {
        OutputStream opened = opened(name, access);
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
        // A link at the name is replaced and not followed here, so it is no file whose access the
        // new one takes: what is put there is a new file.
        Access access = (there && !Files.isSymbolicLink(target)) ? Access.of(target) : new New();
        for (int attempt = 0; ; attempt++) {
            // Under a name of its own, made rather than taken from a temporary-file call, so a file
            // that did not exist before is made with the permissions any new file of this run's is.
            Path part = target.resolveSibling(".souther-"
                    + Long.toHexString(ThreadLocalRandom.current().nextLong()) + ".part");
            try {
                create(part, bytes, access);
                return new Beside(part, target);
            } catch (FileAlreadyExistsException e) {
                if (attempt == 8) {
                    throw e;
                }
            }
        }
    }

    /**
     * What a file is given as it is made, by what it is put in place of.
     *
     * <p>Three cases, and which one a file is decided once, from the file it replaces. A file that
     * replaces nothing gets what any new file of this run gets. One that replaces a file is given
     * that file's access as Java reads it, whole, or is not made: its owner, group and permissions
     * where Java reads POSIX permissions, its owner and access list where it reads an access list.
     *
     * <p>What is given is what Java reads, and nothing it does not: an access list kept beside
     * POSIX permissions, as macOS and Linux can keep one, is not read and not given. Where Java
     * reads neither, the file's access is unknown here — which is not the same as its having none
     * — and the file is not replaced.
     */
    sealed interface Access {

        /** The access of {@code file}, which is there, as Java reads it; refused where it reads none. */
        static Access of(Path file) throws IOException {
            PosixFileAttributeView posix = Files.getFileAttributeView(file,
                    PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (posix != null) {
                return new Permissions(posix.readAttributes());
            }
            AclFileAttributeView acl = Files.getFileAttributeView(file,
                    AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (acl != null) {
                return new Listed(acl.getOwner(), acl.getAcl());
            }
            throw new FileSystemException(file.toString(), null, "Java reads no access of this"
                    + " file, neither POSIX permissions nor an access list, so a file put in its"
                    + " place could not be given it and it is not replaced");
        }

        /** What the file is made with, before anything else is given. */
        FileAttribute<?>[] atFirst();

        /** Gives {@code made} the rest, and reads it back; refused where it cannot be given. */
        void giveTo(Path made) throws IOException;
    }

    /** A file that replaces nothing. */
    record New() implements Access {
        @Override
        public FileAttribute<?>[] atFirst() {
            return new FileAttribute<?>[0];
        }

        @Override
        public void giveTo(Path made) {
            // what any new file of this run gets, which it got as it was made
        }
    }

    /**
     * The owner, group and permissions of a file on a system that keeps POSIX permissions. Made
     * for its maker alone, so until they are given nobody else can open it; the owner is given
     * first, so a file another user owns is refused before it is given anything else.
     */
    record Permissions(PosixFileAttributes was) implements Access {
        @Override
        public FileAttribute<?>[] atFirst() {
            return new FileAttribute<?>[] {PosixFilePermissions.asFileAttribute(EnumSet.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE))};
        }

        @Override
        public void giveTo(Path name) throws IOException {
            PosixFileAttributeView made = Files.getFileAttributeView(name,
                    PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (!made.getOwner().equals(was.owner())) {
                given(name, "the owner " + was.owner().getName(),
                        () -> made.setOwner(was.owner()));
            }
            if (!made.readAttributes().group().equals(was.group())) {
                given(name, "the group " + was.group().getName(),
                        () -> made.setGroup(was.group()));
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
    }

    /**
     * The owner and access list of a file on a system that keeps access lists. Made with the
     * list, and the list set again where the directory added to it what it gives every new file.
     */
    record Listed(UserPrincipal owner, List<AclEntry> list) implements Access {
        @Override
        public FileAttribute<?>[] atFirst() {
            return new FileAttribute<?>[] {new AccessList(list)};
        }

        @Override
        public void giveTo(Path name) throws IOException {
            AclFileAttributeView made = Files.getFileAttributeView(name,
                    AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (!made.getOwner().equals(owner)) {
                given(name, "the owner " + owner.getName(), () -> made.setOwner(owner));
            }
            if (!made.getAcl().equals(list)) {
                made.setAcl(list);
            }
            if (!made.getOwner().equals(owner) || !made.getAcl().equals(list)) {
                throw new FileSystemException(name.toString(), null, "was given the owner and"
                        + " access list of the file it replaces and does not read them back");
            }
        }
    }

    /** {@code name} made with the access of the file {@code like}, which is there. */
    static OutputStream opened(Path name, Path like) throws IOException {
        return opened(name, Access.of(like));
    }

    /**
     * {@code name} made, refusing anything already there, open to be written, and given
     * {@code access} — all before a byte is in it.
     *
     * <p>Opened before the access is given, so a file whose access does not let its maker write,
     * {@code r--r--r--} or writable through its group alone, is still written through what is open.
     * Where the access cannot be given whole, what was made is removed, nothing is open, and what
     * is thrown names what could not be given.
     */
    private static OutputStream opened(Path name, Access access) throws IOException {
        SeekableByteChannel channel = Files.newByteChannel(name, Set.of(
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS), access.atFirst());
        try {
            access.giveTo(name);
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
