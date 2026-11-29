package souther.compiler.io;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The place on the file system a path reaches when it is opened, as the operating system resolves
 * it.
 *
 * <p>The text of a path is not the place it names. {@link Path#normalize} drops a {@code ..} with
 * the name before it, which is where the system goes only when that name is a directory and not a
 * link: with {@code /work/link} leading to {@code /other/x}, {@code /work/link/../out} is
 * {@code /other/out} to the system and {@code /work/out} to {@code normalize}. A command that writes
 * beside a path rewritten that way, compares two of them, or asks which directory one is in, acts on
 * a place its user did not name. Whoever means the place asks here.
 *
 * <p>The path is made absolute against the working directory and read from its root one name at a
 * time, as the system reads it:
 *
 * <ul>
 *   <li>A name that is there is the place it resolves to, every link it is or goes through followed,
 *       a link that is relative read against the directory it is in.
 *   <li>A {@code ..} is the parent of the directory reached so far, which has been resolved, so it is
 *       the directory's parent on disk; at the root it stays at the root. A {@code .} stays.
 *   <li>A name that is not there, and each name after it, is appended as it is spelled: a file the
 *       path would create, in directories that may not be there yet. A {@code .} or {@code ..} after
 *       one is refused, since the system cannot step out of a directory that is not there.
 *   <li>A link that leads to nothing is followed to where it leads, which is where a write through it
 *       creates the file; links are followed at most {@value #MOST_LINKS} times in one path, and a
 *       path that needs more is refused, as the system refuses a loop.
 *   <li>A name that is there and is not a directory, followed by another, is refused.
 * </ul>
 *
 * <p>The answer holds no link, no {@code .} and no {@code ..} up to the first name that is not
 * there, so two paths reaching one place answer equal paths, and one place is under another exactly
 * when {@link Path#startsWith} says so. It is the place at the moment it is asked; a link replaced
 * afterwards is not followed by the answer.
 */
public final class Place {

    /** Links followed in one path before it is refused, as Linux bounds it. */
    static final int MOST_LINKS = 40;

    private Place() {}

    /** Where {@code named} reaches, the root of the file system included. */
    public static Path reachedBy(Path named) throws IOException {
        Path absolute = named.toAbsolutePath();
        Deque<String> pending = new ArrayDeque<>(namesOf(absolute));
        Path at = absolute.getRoot();
        boolean there = true;
        int links = 0;
        while (!pending.isEmpty()) {
            String name = pending.removeFirst();
            if (!there) {
                if (name.equals(".") || name.equals("..")) {
                    throw new NoSuchFileException(named.toString(), null,
                            "steps out of " + at + ", which is not there");
                }
                at = at.resolve(name);
                continue;
            }
            if (name.equals(".")) {
                continue;
            }
            if (name.equals("..")) {
                at = at.getParent() == null ? at : at.getParent();
                continue;
            }
            Path next = at.resolve(name);
            BasicFileAttributes entry;
            try {
                entry = Files.readAttributes(next, BasicFileAttributes.class,
                        LinkOption.NOFOLLOW_LINKS);
            } catch (NoSuchFileException _) {
                there = false;
                at = next;
                continue;
            }
            if (entry.isSymbolicLink()) {
                if (++links > MOST_LINKS) {
                    throw new FileSystemException(named.toString(), null,
                            "goes through more than " + MOST_LINKS + " links");
                }
                Path leadsTo = Files.readSymbolicLink(next);
                List<String> names = namesOf(leadsTo);
                for (int i = names.size() - 1; i >= 0; i--) {
                    pending.addFirst(names.get(i));
                }
                if (leadsTo.isAbsolute()) {
                    at = leadsTo.getRoot();
                }
                continue;
            }
            if (!entry.isDirectory() && !pending.isEmpty()) {
                throw new NotDirectoryException(next + ", in " + named + ", is not a directory");
            }
            // What the system resolves the name to, so a redirect that is not a link, such as a
            // junction on Windows, is followed as well.
            at = next.toRealPath();
        }
        return at;
    }

    /**
     * Where {@code named} reaches, as a file in a directory: what a write through it creates or
     * replaces.
     *
     * @throws FileSystemException where it reaches the root, which is no file in any directory
     */
    public static Path fileReachedBy(Path named) throws IOException {
        Path place = reachedBy(named);
        if (place.getFileName() == null) {
            throw new FileSystemException(named.toString(), null,
                    "reaches " + place + ", which is not a file in a directory");
        }
        return place;
    }

    private static List<String> namesOf(Path path) {
        List<String> names = new ArrayList<>();
        for (Path name : path) {
            names.add(name.toString());
        }
        return names;
    }
}
