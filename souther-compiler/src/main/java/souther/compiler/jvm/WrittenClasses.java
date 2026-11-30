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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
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
 * <p>A write answers only once the directory holds what its owners own and nothing they no longer
 * own. A class that is to be taken back and cannot be read or deleted is an error, thrown with the
 * record still widened, so the next write reads the same lines and tries again.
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
 *     line of a path alone. A file this write wrote is not taken back under any spelling of its
 *     name. Only a regular file whose name ends in {@code .class} is ever deleted.</li>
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
     * The file {@code source} names, however it was spelled when it was handed over: what the source
     * is to be read from, and what {@link #ownerOf} names, so the classes are recorded under the file
     * they were compiled from. Resolved once, as the source is read.
     */
    public static Path sourceFileOf(Path source) throws IOException {
        return source.toRealPath();
    }

    /**
     * The owner the classes compiled from {@code sourceFile} — a file {@link #sourceFileOf} resolved,
     * or one found below such a file without passing a link — are recorded under, so the same source
     * is the same owner from one compile to the next.
     */
    public static String ownerOf(Path sourceFile) {
        return sourceFile.toString();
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
     */
    public record Outcome(List<Path> written, List<Path> removed) {}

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
        return write(output, recordTree, recordName, classesByOwner, scope, MOST_BYTES_OF_THE_RECORD);
    }

    /** As above, with a record held to at most {@code mostBytes}, read and written. */
    static Outcome write(ConfinedTree output, ConfinedTree recordTree, String recordName,
                         Map<String, Map<String, ClassFileImage>> classesByOwner, Scope scope,
                         long mostBytes) throws IOException {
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
                digest.update(bytes);
                now.add(new Line(owner, path, hexOf(digest)));
            }
        }
        for (Line line : now) {
            line.mustBeWritable(recordName);
        }
        Set<Line> before = read(recordTree, recordName, scope, mostBytes);

        NavigableSet<Line> widened = new TreeSet<>(Line.ORDER);
        widened.addAll(before);
        widened.addAll(now);
        // What is written last is a subset of this, so a record within the bound here is within it
        // at the end too. A record that already holds every line this writes is left as it is: a
        // compile of sources that did not change writes it neither here nor at the end.
        byte[] widenedRecord = rendered(widened, recordName, mostBytes);
        if (!widened.equals(before)) {
            recordTree.write(recordName, widenedRecord);
        }

        List<Path> written = output.writeAll(files);

        // A class that is to be taken back and cannot be ends the write here, with the record still
        // widened: the directory does not hold what this compile owns, so the compile has not
        // succeeded, and the next write reads the same lines and tries again.
        List<Path> removed = new ArrayList<>();
        WrittenFiles writtenFiles = new WrittenFiles(written);
        for (Map.Entry<String, List<Line>> stale : stalePaths(before, files.keySet(), scope).entrySet()) {
            Path gone = takeBack(stale.getKey(), stale.getValue(), scope, output, writtenFiles);
            if (gone != null) {
                removed.add(gone);
            }
        }

        NavigableSet<Line> after = new TreeSet<>(Line.ORDER);
        for (Line line : before) {
            if (!scope.holds(line.owner()) && !files.containsKey(line.path())) {
                after.add(line);
            }
        }
        after.addAll(now);
        if (!after.equals(before)) {
            recordTree.write(recordName, rendered(after, recordName, mostBytes));
        }
        return new Outcome(written, removed);
    }

    /**
     * The files this write wrote, as the file system tells files apart: a name spelled another way —
     * in another case, where the file system does not tell cases apart — can be one of them, and a
     * file this write wrote is never one it takes back. Looked at only once a file is about to be
     * taken back, and then once.
     */
    private static final class WrittenFiles {

        private final List<Path> written;
        private Set<Object> identities;

        WrittenFiles(List<Path> written) {
            this.written = written;
        }

        boolean holds(Path file, BasicFileAttributes attributes) throws IOException {
            if (identities == null) {
                identities = new HashSet<>();
                for (Path path : written) {
                    identities.add(identityOf(path, Files.readAttributes(path,
                            BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS)));
                }
            }
            return identities.contains(identityOf(file, attributes));
        }

        /** The file system's key for the file, or, where it gives none, the file's own name for it. */
        private static Object identityOf(Path file, BasicFileAttributes attributes)
                throws IOException {
            Object key = attributes.fileKey();
            return key != null ? key : file.toRealPath(LinkOption.NOFOLLOW_LINKS).toString();
        }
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
     * Deletes the class file at {@code path} when the record gives a reason to and nothing says to
     * keep it; answers the file deleted, or null when it is kept.
     *
     * <p>A reason to delete is a line in scope that says what is there was written under it: by its
     * digest matching the content, or, on a line of a path alone, by naming the path at all. Either
     * is outweighed by a line outside the scope with the content's digest — a write that moved the
     * path from one owner to another stopped before it narrowed the record — and by the file being
     * one this write wrote under another spelling. The content is read only when a line asks for it
     * to be compared, so a line of a path alone deletes a file nobody may read, as it always has.
     *
     * @param lines every line of the record that names {@code path}
     * @throws IOException when a file to be taken back cannot be read or deleted
     */
    private static Path takeBack(String path, List<Line> lines, Scope scope, ConfinedTree output,
                                 WrittenFiles writtenFiles) throws IOException {
        if (!path.endsWith(CLASS_SUFFIX)) {
            return null;
        }
        Path file;
        BasicFileAttributes attributes;
        try {
            file = output.resolve(path);
            attributes = Files.readAttributes(file, BasicFileAttributes.class,
                    LinkOption.NOFOLLOW_LINKS);
        } catch (ConfinementException | NoSuchFileException _) {
            return null;
        }
        if (!attributes.isRegularFile() || writtenFiles.holds(file, attributes)) {
            return null;
        }
        boolean namedAlone = lines.stream()
                .anyMatch(line -> line.sha256() == null && scope.holds(line.owner()));
        boolean digestInScope = lines.stream()
                .anyMatch(line -> line.sha256() != null && scope.holds(line.owner()));
        boolean digestOutside = lines.stream()
                .anyMatch(line -> line.sha256() != null && !scope.holds(line.owner()));
        if (digestOutside || (digestInScope && !namedAlone)) {
            String onDisk = digestOf(file);
            boolean keptOutside = lines.stream().anyMatch(
                    line -> !scope.holds(line.owner()) && onDisk.equals(line.sha256()));
            boolean writtenInScope = lines.stream().anyMatch(
                    line -> scope.holds(line.owner()) && onDisk.equals(line.sha256()));
            if (keptOutside || !(namedAlone || writtenInScope)) {
                return null;
            }
        } else if (!namedAlone) {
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

    /** The digest of what the regular file {@code file} holds, as a line of the record writes it. */
    private static String digestOf(Path file) throws IOException {
        MessageDigest digest = sha256();
        try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                digest.update(buffer, 0, n);
            }
        }
        return hexOf(digest);
    }

    /**
     * What {@code digest} has taken in, as a line of the record writes it ({@link Line#DIGEST}), and
     * the digest made ready for the next. The one place a digest is spelled, so what was written and
     * what is on disk are compared in the same spelling.
     */
    private static String hexOf(MessageDigest digest) {
        return HexFormat.of().formatHex(digest.digest());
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
    private static Set<Line> read(ConfinedTree recordTree, String recordName, Scope scope,
                                  long mostBytes) throws IOException {
        String text;
        try {
            text = recordTree.readString(recordName, mostBytes);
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

    private static byte[] rendered(Set<Line> lines, String recordName, long mostBytes)
            throws IOException {
        StringBuilder text = new StringBuilder();
        for (Line line : lines) {
            text.append(line.rendered()).append('\n');
        }
        byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > mostBytes) {
            throw new IOException(recordName + ": the record of what was written would hold "
                    + bytes.length + " bytes, more than the " + mostBytes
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
