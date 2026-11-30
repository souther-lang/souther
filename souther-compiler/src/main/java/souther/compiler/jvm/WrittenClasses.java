package souther.compiler.jvm;

import souther.compiler.io.ConfinedTree;
import souther.compiler.io.ConfinementException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Writes a compile's classes into an output directory and takes back the ones its owners wrote before
 * and no longer write, going by a record of what was written.
 *
 * <p>What a compile replaces is the classes its owners own, not what the directory holds: javac and
 * other tools write into the same directory, and a compile of one source says nothing about the
 * classes of another. An owner is what a caller names the source a module is declared in by — a path
 * that stays the same however the sources are ordered or spelled on a command line. The caller says
 * which owners this compile speaks for ({@link Scope}); a class is taken back only when an owner in
 * that scope wrote it, this compile does not write it, and the file is still what was written.
 *
 * <p>The record holds one line per class written: its content's SHA-256, its path under the output
 * directory, and its owner. A line of a path alone has no owner and no digest: it is read only by a
 * compile that speaks for every owner, is in scope of that compile, and is taken back without its
 * content being compared. A compile that speaks for some owners refuses a record holding one.
 *
 * <p>A class file that should be taken back and cannot be — it cannot be read, or its directory will
 * not let it go — is left, its lines kept in the record so a later write tries again, and is named in
 * what the write answers ({@link Outcome#notRemoved}); the classes this write wrote stay written.
 *
 * <p>What holds of it:
 * <ul>
 * <li>Ownership: once a write has finished, every path it wrote is recorded under the owner that wrote
 *     it and no other. A path outside the scope may still be recorded under more than one owner, left
 *     so by a write that stopped part way.</li>
 * <li>Confinement: nothing outside the output directory is touched, and nothing reached through a
 *     link in it.</li>
 * <li>Scope: a class recorded only under owners outside the scope is not taken back.</li>
 * <li>Identity: a file whose content is not one recorded for it is not taken back — except under a
 *     line of a path alone. Only a regular file whose name ends in {@code .class} is ever deleted.</li>
 * <li>Recoverability: the record is widened to what was there and what is about to be written before
 *     any class is, and narrowed only after, so a write that stops part way leaves a record that
 *     names both what was replaced and what replaced it.</li>
 * <li>Acceptance: this is called only for a compile the caller accepted; a compile it refused leaves
 *     the classes and the record as they were by never reaching here.</li>
 * </ul>
 *
 * <p>Two records kept for one directory — one by the command line, one by a build — know nothing of
 * each other, and what one wrote is outside the other's scope.
 */
public final class WrittenClasses {

    private WrittenClasses() {}

    /**
     * The owner a source file is recorded under: the file itself, however it was spelled when it was
     * handed over, so the same source is the same owner from one compile to the next.
     */
    public static String ownerOf(Path source) throws IOException {
        return source.toRealPath().toString();
    }

    /** The most the record may hold, written or read: a record this would refuse is never written. */
    public static final long MOST_BYTES_OF_THE_RECORD = 64L * 1024 * 1024;

    /** Which owners a compile speaks for: the classes of these it may replace and take back. */
    public sealed interface Scope {

        /** These owners and no others — a compile handed some of the sources a directory holds. */
        static Scope owners(Set<String> owners) {
            return new Owners(Set.copyOf(owners));
        }

        /** Every owner the record names, and the lines that name none — a build handed all of them. */
        static Scope everyOwner() {
            return new EveryOwner();
        }

        /** Whether a line recorded under {@code owner} (null for a line of a path alone) is this one's. */
        boolean holds(String owner);
    }

    private record Owners(Set<String> owners) implements Scope {
        @Override
        public boolean holds(String owner) {
            return owner != null && owners.contains(owner);
        }
    }

    private record EveryOwner() implements Scope {
        @Override
        public boolean holds(String owner) {
            return true;
        }
    }

    /**
     * What a write did.
     *
     * @param written each class file written, in the order the classes were given
     * @param removed each class file taken back
     * @param notRemoved each class file that should have been taken back and could not be, with why
     */
    public record Outcome(List<Path> written, List<Path> removed, List<NotRemoved> notRemoved) {}

    /** A class file left where it was, and what stopped it being taken back. */
    public record NotRemoved(Path file, IOException why) {}

    /**
     * Writes {@code classesByOwner} under {@code output}, takes back what the scope's owners wrote
     * before and this does not write, and keeps the record at {@code recordName} under
     * {@code recordTree}.
     *
     * @param classesByOwner the classes of each owner, by binary name; every owner in the scope
     * @throws IllegalArgumentException when an owner is outside the scope, or two owners write one
     *         path
     * @throws IOException when the record cannot be read or is not one this writes, before anything
     *         is changed; or when an owner or a path cannot be written as a line of it
     */
    public static Outcome write(ConfinedTree output, ConfinedTree recordTree, String recordName,
                                Map<String, Map<String, ClassFileImage>> classesByOwner, Scope scope)
            throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        NavigableSet<Line> now = new TreeSet<>(Line.ORDER);
        MessageDigest digest = sha256();
        for (Map.Entry<String, Map<String, ClassFileImage>> owned : classesByOwner.entrySet()) {
            String owner = owned.getKey();
            if (!scope.holds(owner)) {
                throw new IllegalArgumentException(owner + " is not among the owners this write is for");
            }
            for (Map.Entry<String, ClassFileImage> cls : owned.getValue().entrySet()) {
                String path = JvmClassName.classFile(cls.getKey());
                byte[] bytes = cls.getValue().bytes();
                if (files.putIfAbsent(path, bytes) != null) {
                    throw new IllegalArgumentException(path + " is written by two owners at once");
                }
                now.add(new Line(owner, path, HexFormat.of().formatHex(digest.digest(bytes))));
            }
        }
        for (Line line : now) {
            line.mustBeWritable(recordName);
        }
        Set<Line> before = read(recordTree, recordName, scope);

        NavigableSet<Line> widened = new TreeSet<>(Line.ORDER);
        widened.addAll(before);
        widened.addAll(now);
        // What is written last is a subset of this, so a record within the bound here is within it
        // at the end too. A record that already holds every line this writes is left as it is: a
        // compile of sources that did not change writes it neither here nor at the end.
        byte[] widenedRecord = rendered(widened, recordName);
        if (!widened.equals(before)) {
            recordTree.write(recordName, widenedRecord);
        }

        List<Path> written = output.writeAll(files);

        List<Path> removed = new ArrayList<>();
        List<NotRemoved> notRemoved = new ArrayList<>();
        Set<String> stillRecorded = new LinkedHashSet<>();
        for (Map.Entry<String, List<Line>> stale : stalePaths(before, files.keySet(), scope).entrySet()) {
            String path = stale.getKey();
            try {
                Path gone = takeBack(path, stale.getValue(), scope, output);
                if (gone != null) {
                    removed.add(gone);
                }
            } catch (IOException e) {
                notRemoved.add(new NotRemoved(output.root().resolve(path), e));
                stillRecorded.add(path);
            }
        }

        NavigableSet<Line> after = new TreeSet<>(Line.ORDER);
        for (Line line : before) {
            boolean outsideAndNotWritten = !scope.holds(line.owner())
                    && !files.containsKey(line.path());
            if (outsideAndNotWritten || stillRecorded.contains(line.path())) {
                after.add(line);
            }
        }
        after.addAll(now);
        if (!after.equals(before)) {
            recordTree.write(recordName, rendered(after, recordName));
        }
        return new Outcome(written, removed, notRemoved);
    }

    /**
     * The paths the scope's owners were recorded as writing and this write does not, in order, each
     * with every line of the record that names it.
     */
    private static Map<String, List<Line>> stalePaths(Set<Line> before, Set<String> writtenNow,
                                                      Scope scope) {
        Map<String, List<Line>> byPath = new LinkedHashMap<>();
        for (Line line : before) {
            byPath.computeIfAbsent(line.path(), _ -> new ArrayList<>()).add(line);
        }
        Map<String, List<Line>> stale = new LinkedHashMap<>();
        for (Map.Entry<String, List<Line>> entry : byPath.entrySet()) {
            boolean ownedInScope = entry.getValue().stream().anyMatch(line -> scope.holds(line.owner()));
            if (ownedInScope && !writtenNow.contains(entry.getKey())) {
                stale.put(entry.getKey(), entry.getValue());
            }
        }
        return stale;
    }

    /**
     * Deletes the class file at {@code path} when a line in scope says what is there was written
     * under it and no line outside the scope says the same; answers the file deleted, or null.
     *
     * @param lines every line of the record that names {@code path}
     * @throws IOException when the file is there and cannot be read or deleted
     */
    private static Path takeBack(String path, List<Line> lines, Scope scope, ConfinedTree output)
            throws IOException {
        if (!path.endsWith(CLASS_SUFFIX)) {
            return null;
        }
        Path file;
        try {
            file = output.resolve(path);
        } catch (ConfinementException _) {
            return null;
        }
        String onDisk = digestOfRegularFile(file);
        if (onDisk == null) {
            return null;
        }
        boolean taken = false;
        for (Line line : lines) {
            boolean itsContent = line.sha256() == null || line.sha256().equals(onDisk);
            if (!scope.holds(line.owner()) && Objects.equals(line.sha256(), onDisk)) {
                // An owner this write does not speak for wrote what is there: a write that moved the
                // path from one owner to another stopped before it narrowed the record.
                return null;
            }
            if (scope.holds(line.owner()) && itsContent) {
                taken = true;
            }
        }
        if (!taken) {
            return null;
        }
        try {
            if (!output.deleteIfExists(path)) {
                return null;
            }
        } catch (ConfinementException _) {
            return null;
        }
        try {
            output.deleteEmptyParents(path);
        } catch (IOException _) {
            // The class is gone; a directory it leaves empty is left, and holds nothing to load.
        }
        return file;
    }

    private static final String CLASS_SUFFIX = ".class";

    /** The digest of the regular file at {@code file}, or null when there is none there to read. */
    private static String digestOfRegularFile(Path file) throws IOException {
        try {
            if (!Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS)
                    .isRegularFile()) {
                return null;
            }
            MessageDigest digest = sha256();
            try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                byte[] buffer = new byte[8192];
                for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                    digest.update(buffer, 0, n);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchFileException _) {
            return null;
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every Java platform has SHA-256", e);
        }
    }

    /**
     * The record's lines; none when there is no record. A record that is there and cannot be read —
     * a directory, a link, bytes that are not UTF-8, more than the bound, a line this does not write —
     * is an error, since reading it as empty would forget what it names. So is a line of a path alone
     * in the record of a compile that speaks for some owners, which writes none.
     */
    private static Set<Line> read(ConfinedTree recordTree, String recordName, Scope scope)
            throws IOException {
        String text;
        try {
            text = recordTree.readString(recordName, MOST_BYTES_OF_THE_RECORD);
        } catch (NoSuchFileException _) {
            return Set.of();
        } catch (IOException e) {
            throw new IOException(recordTree.root().resolve(recordName)
                    + ": the record of what was written cannot be read", e);
        }
        Set<Line> lines = new LinkedHashSet<>();
        int number = 0;
        for (String raw : text.split("\n", -1)) {
            number++;
            if (raw.isEmpty()) {
                continue;
            }
            Line line = Line.parsed(raw, recordTree.root().resolve(recordName), number);
            if (line.owner() == null && !scope.holds(null)) {
                throw new IOException(recordTree.root().resolve(recordName) + ":" + number
                        + ": not a line of the record of what was written");
            }
            lines.add(line);
        }
        return lines;
    }

    private static byte[] rendered(Set<Line> lines, String recordName) throws IOException {
        StringBuilder text = new StringBuilder();
        for (Line line : lines) {
            text.append(line.rendered()).append('\n');
        }
        byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MOST_BYTES_OF_THE_RECORD) {
            throw new IOException(recordName + ": the record of what was written would hold "
                    + bytes.length + " bytes, more than the " + MOST_BYTES_OF_THE_RECORD
                    + " it may be read back at; deleting it starts a new one, and leaves the classes"
                    + " it names where they are");
        }
        return bytes;
    }

    /**
     * One line of the record: a class file at {@code path} with content {@code sha256}, written under
     * {@code owner}. Owner and digest are both null on a line of a path alone.
     */
    private record Line(String owner, String path, String sha256) {

        static final Comparator<Line> ORDER = Comparator
                .comparing(Line::path)
                .thenComparing(Line::owner, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Line::sha256, Comparator.nullsFirst(Comparator.naturalOrder()));

        private static final Pattern DIGEST = Pattern.compile("[0-9a-f]{64}");

        static Line parsed(String text, Path record, int number) throws IOException {
            String[] fields = text.split("\t", -1);
            if (fields.length == 1) {
                return new Line(null, fields[0], null);
            }
            if (fields.length == 3 && DIGEST.matcher(fields[0]).matches()
                    && !fields[1].isEmpty() && !fields[2].isEmpty()) {
                return new Line(fields[2], fields[1], fields[0]);
            }
            throw new IOException(record + ":" + number
                    + ": not a line of the record of what was written");
        }

        void mustBeWritable(String recordName) throws IOException {
            if (unwritable(owner) || unwritable(path)) {
                throw new IOException(recordName + ": " + (unwritable(owner) ? owner : path)
                        + " has a tab or a line break, which a line of the record cannot hold");
            }
        }

        private static boolean unwritable(String field) {
            return field.indexOf('\t') >= 0 || field.indexOf('\n') >= 0 || field.indexOf('\r') >= 0;
        }

        String rendered() {
            return owner == null ? path : sha256 + "\t" + path + "\t" + owner;
        }
    }
}
