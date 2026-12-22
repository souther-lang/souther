package souther.compiler.jvm;

import souther.compiler.io.ConfinedTree;
import souther.compiler.io.ConfinementException;
import souther.compiler.io.NameOnEveryDisk;
import souther.compiler.jvm.NameIgnoringCase.Spellings;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;

/**
 * The classes a compile's owners wrote into an output directory, going by a record of what was
 * written: what the compile replaces, and so neither reads as something it depends on nor leaves
 * behind once it has written its own.
 *
 * <p>What a compile replaces is the classes its owners own, not what the directory holds: javac and
 * other tools write into the same directory, and a compile of one source says nothing about the
 * classes of another. An owner is what a caller names the source a module is declared in by — a path
 * that stays the same however the sources are ordered or spelled on a command line. The caller says
 * which owners this compile speaks for ({@link Scope}). A class is replaced when an owner in that
 * scope is recorded as writing it, the file still holds content recorded for it there, and no owner
 * outside the scope is recorded with that same content there. The record says what content was
 * written and not which process wrote it: a file something else wrote with exactly that content is
 * taken as written.
 *
 * <p>What is kept a record of is a name in the output, the place a class file takes there, and not
 * the file's contents: where cases are not told apart, {@code p/Amount.class} in the record and
 * {@code p/AMOUNT.class} written now are one name, and every question below is asked of the name the
 * file system has, not of how a line spells it; two hard links to one file's contents are two names,
 * since deleting one leaves the other.
 *
 * <p>The record holds one line per class written: its content's SHA-256, its path under the output
 * directory, and its owner. A line of a path alone has no owner and no digest: it is read only by a
 * compile that speaks for every owner, is in scope of that compile, and names its file as replaced
 * without its content being compared. A compile that speaks for some owners refuses a record holding
 * one.
 *
 * <p>The record is read once, by {@link #at}, before the compile: what it replaces is then left out
 * of the class path the compile reads ({@link #withheldFromTheClassPath}), so a compile never accepts
 * an import of a module it is about to take away. {@link #write} then writes the classes, and answers
 * only once the directory holds what its owners own and nothing they no longer own: a class that is
 * to be taken back and cannot be read or deleted is an error, thrown with the record still widened,
 * so the next write reads the same lines and tries again.
 *
 * <p>What holds of it:
 * <ul>
 * <li>Ownership: once a write has finished, every file it wrote is recorded under the owner that
 *     wrote it and no other. A file outside the scope may still be recorded under more than one
 *     owner, left so by a write that stopped part way.</li>
 * <li>Admission: a class is written only where the directory holds nothing, a class this compile
 *     replaces, or exactly what is to be written; only where neither its path nor a directory
 *     the path goes through differs in case alone from that of a class written beside it or of
 *     one an owner outside the scope has there; and only into directories that are there, where
 *     they are, under the spelling of the class's package; and only where no class is called
 *     what a package is called, among the classes of the write and the ones an owner outside
 *     the scope has there. All of the classes are held to that
 *     before the record or any class is changed, so a write that is refused leaves both as they
 *     were.</li>
 * <li>Confinement: nothing outside the output directory is touched, and nothing reached through a
 *     link in it.</li>
 * <li>Scope: a class recorded only under owners outside the scope is not replaced.</li>
 * <li>Identity: a file whose content is not one recorded for it is not replaced — except under a
 *     line of a path alone. A file this write wrote is not taken back. Only a regular file whose
 *     name ends in {@code .class} is ever deleted.</li>
 * <li>Recoverability: the record is widened to what was there and what is about to be written before
 *     any class is, and narrowed only after, so a write that stops part way leaves a record that
 *     names both what was replaced and what replaced it.</li>
 * <li>Grammar: a record is written only as one the reading of it accepts — in its lines and in its
 *     size.</li>
 * <li>Acceptance: a write is made only for a compile the caller accepted; a compile it refused leaves
 *     the classes and the record as they were by never writing.</li>
 * </ul>
 *
 * <p>Two records kept for one directory — one by the command line, one by a build — know nothing of
 * each other, and what one wrote is outside the other's scope.
 */
public final class WrittenClasses {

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
     * @param written each class file the write settled, in the order the classes were given:
     *                what the directory holds for this compile once the write is done. Whether
     *                a file was written is not said: one that already held what was to be
     *                written is left as it was and is listed all the same
     * @param removed each class file taken back
     */
    public record Outcome(List<Path> written, List<Path> removed) {}

    private final ConfinedTree output;
    private final ConfinedTree recordTree;
    private final String recordName;
    private final Scope scope;
    private final long mostBytes;
    private final Set<Line> before;

    private WrittenClasses(ConfinedTree output, ConfinedTree recordTree, String recordName,
                           Scope scope, long mostBytes, Set<Line> before) {
        this.output = output;
        this.recordTree = recordTree;
        this.recordName = recordName;
        this.scope = scope;
        this.mostBytes = mostBytes;
        this.before = before;
    }

    /**
     * What the record at {@code recordName} under {@code recordTree} says the scope's owners wrote
     * under {@code output}, read now.
     *
     * @throws IOException when the record is there and cannot be read or is not one this writes
     */
    public static WrittenClasses at(ConfinedTree output, ConfinedTree recordTree, String recordName,
                                    Scope scope) throws IOException {
        return at(output, recordTree, recordName, scope, MOST_BYTES_OF_THE_RECORD);
    }

    /** As above, with a record held to at most {@code mostBytes}, read and written. */
    static WrittenClasses at(ConfinedTree output, ConfinedTree recordTree, String recordName,
                             Scope scope, long mostBytes) throws IOException {
        return new WrittenClasses(output, recordTree, recordName, scope, mostBytes,
                read(recordTree, recordName, scope, mostBytes));
    }

    /** {@link #at} and {@link #write(Map)} in one, for a caller that reads no class path. */
    public static Outcome write(ConfinedTree output, ConfinedTree recordTree, String recordName,
                                Map<String, Map<String, ClassFileImage>> classesByOwner, Scope scope)
            throws IOException {
        return at(output, recordTree, recordName, scope).write(classesByOwner);
    }

    /**
     * What a class path entry is to read as absent: a class under the output directory that this
     * compile replaces. Asked of the entry and the class file's path under it; any other entry, and
     * any class this compile does not replace, is read as it is — a module another source wrote into
     * the same directory is still one this compile may import.
     */
    public BiPredicate<Path, String> withheldFromTheClassPath() {
        return new Withheld();
    }

    /**
     * {@link #withheldFromTheClassPath}, answered for the directory as the compile finds it — the
     * directory as it is until the classes are written, since a compile reads the output and does
     * not write it — and once for each entry and each class asked about.
     */
    private final class Withheld implements BiPredicate<Path, String> {

        private final Map<Path, Boolean> isTheOutput = new HashMap<>();
        private final Map<String, Boolean> replaced = new HashMap<>();
        private Recorded recordedFiles;

        @Override
        public boolean test(Path entry, String resource) {
            try {
                Boolean theOutput = isTheOutput.get(entry);
                if (theOutput == null) {
                    theOutput = sameFile(entry, output.root());
                    isTheOutput.put(entry, theOutput);
                }
                if (!theOutput) {
                    return false;
                }
                Boolean answer = replaced.get(resource);
                if (answer == null) {
                    answer = replacesWhatIsAt(resource);
                    replaced.put(resource, answer);
                }
                return answer;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private boolean replacesWhatIsAt(String resource) throws IOException {
            Found found = Found.at(output, resource);
            if (found == null) {
                return false;
            }
            if (recordedFiles == null) {
                recordedFiles = Recorded.of(output, before, scope);
            }
            List<Line> lines = recordedFiles.of(found.name());
            return lines != null && replaces(found, lines);
        }
    }

    /**
     * Writes {@code classesByOwner} under the output, takes back what the scope's owners wrote
     * before and this does not write, and keeps the record.
     *
     * @param classesByOwner the classes of each owner, by binary name; every owner in the scope
     * @throws IllegalArgumentException when an owner is outside the scope, or two owners write one
     *         path
     * @throws IOException when an owner or a path cannot be written as a line of the record, or the
     *         record would pass its bound, or a class may not be written where it is to go
     *         ({@link #admitted}), before anything is changed; when two classes
     *         written are one file here; or when a class to be taken back cannot be read or deleted
     */
    public Outcome write(Map<String, Map<String, ClassFileImage>> classesByOwner) throws IOException {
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
                now.add(Line.of(owner, path, hexOf(digest), recordName));
            }
        }

        NavigableSet<Line> widened = new TreeSet<>(Line.ORDER);
        widened.addAll(before);
        widened.addAll(now);
        // What is written last is a subset of this, so a record within the bound here is within it
        // at the end too. A record that already holds every line this writes is left as it is: a
        // compile of sources that did not change writes it neither here nor at the end.
        byte[] widenedRecord = rendered(widened);
        Admitted admitted = admitted(now);
        if (!widened.equals(before)) {
            recordTree.write(recordName, widenedRecord);
        }
        // A name the directory holds in another case keeps that case when it is written over, so
        // what is there is taken away first and the class is then written as it is now spelled.
        for (String path : admitted.respelled()) {
            output.deleteIfExists(path);
        }
        // A class the directory already holds as it is to be written is left alone: a compile of
        // sources that did not change writes no class, and what reads the directory by the time a
        // file was last written sees none of them as new.
        Map<String, byte[]> changed = new LinkedHashMap<>(files);
        changed.keySet().removeAll(admitted.held());
        Iterator<Path> placed = output.writeAll(changed).iterator();
        List<Path> written = new ArrayList<>();
        for (String path : files.keySet()) {
            written.add(admitted.held().contains(path) ? output.resolve(path) : placed.next());
        }
        Set<String> writtenNames = namesOf(written);

        // Looked at now, after the classes are written, for the names as they are now. A class that
        // is to be taken back and cannot be ends the write here, with the record still widened: the
        // directory does not hold what this compile owns, so the compile has not succeeded, and the
        // next write reads the same lines and tries again.
        List<Path> removed = new ArrayList<>();
        Recorded recordedFiles = Recorded.of(output, before, scope);
        for (Map.Entry<String, List<Line>> name : recordedFiles.byName().entrySet()) {
            if (writtenNames.contains(name.getKey())
                    || name.getValue().stream().noneMatch(line -> scope.holds(line.owner()))) {
                continue;
            }
            Path gone = takeBack(recordedFiles.found(name.getKey()), name.getValue());
            if (gone != null) {
                removed.add(gone);
            }
        }

        NavigableSet<Line> after = new TreeSet<>(Line.ORDER);
        for (Line line : before) {
            String name = recordedFiles.nameOf(line.path());
            boolean writtenNow = files.containsKey(line.path())
                    || (name != null && writtenNames.contains(name));
            if (!scope.holds(line.owner()) && !writtenNow) {
                after.add(line);
            }
        }
        after.addAll(now);
        if (!after.equals(before)) {
            recordTree.write(recordName, rendered(after));
        }
        return new Outcome(written, removed);
    }

    /**
     * Holds the classes about to be written against the directory and the record as they are, and
     * answers what they met there ({@link Admitted}).
     * Asked before the record or a class is changed, so a write it refuses changes neither.
     *
     * <p>Two things are asked of each class, and they are different questions. One is the
     * language's rule of names ({@link NameIgnoringCase}), which no disk decides: two classes
     * written at once, or one written now and one an owner outside the scope is recorded as having
     * written and still has there, may not differ only in case, whether or not this directory
     * would keep them as two files. It is asked of the class's path and of every directory the
     * path goes through ({@link Spellings}), so {@code shop/order} and {@code Shop/customer} are
     * refused as {@code p/Amount.class} and {@code p/AMOUNT.class} are. The other is what the
     * directory has at the place the class is to go, which only the disk says ({@link Found}):
     * the class is written there when nothing is there, when what is there is this compile's to
     * replace, or when it already holds exactly what is to be written. What an owner outside the
     * scope is recorded as having written, and what no line of the record accounts for — a class
     * javac wrote, or one of a record that is gone — is not this compile's to write over. The
     * disk answers for the directories too: one that is there under another spelling than the
     * class's package is refused and not renamed, because a class written into it would be a
     * file whose path is not its name, and what else the directory holds is not this compile's
     * to move. Two classes the disk already has as one file are refused here as well; two it
     * would make one that are not there yet are found after the write ({@link #namesOf}).
     *
     * <p>A rule about names that are held together is asked of what the directory holds once
     * the write is done, since that is where the classes of several compiles come together:
     * the classes of this write, and the ones that stay as an owner's outside the scope
     * ({@link #keptByAnother}, by the rule that decides what is taken back). What this
     * compile's own sources wrote before and no longer write is taken back and is not among
     * them. Two rules are asked of those classes: the one
     * of case above, and Java's that a class and a package are not called the same, which the
     * check of a module asks of one compilation and cannot ask of a compile that came before.
     * A class file this record does not name, javac's or another record's, is outside both.
     *
     * @throws IOException naming every class that may not be written and why
     */
    private Admitted admitted(Set<Line> now) throws IOException {
        // A class or a package is a file or a directory every disk keeps, wherever this runs, so a
        // directory written here is one any machine can hold. No record is read for this.
        List<String> unkept = now.stream().map(Line::path).filter(path -> !NameOnEveryDisk
                .takesEachPartOf(path)).sorted().toList();
        if (!unkept.isEmpty()) {
            throw new IOException("nothing was written to " + output.root() + ": "
                    + String.join(", ", unkept) + (unkept.size() == 1 ? " is a name" : " are names")
                    + " Windows keeps no file or directory of as it is spelt (a device's name such"
                    + " as CON, AUX or NUL in any case before the first dot, a name ending in a dot"
                    + " or a space, or one a short name such as ABC~1 could stand for). Rename the"
                    + " type or the module");
        }
        Recorded recorded = Recorded.of(output, before, scope);
        List<String> refused = new ArrayList<>();
        List<String> respelled = new ArrayList<>();
        Set<String> held = new HashSet<>();
        // The disk's answer for what is where each class goes and for the directory it goes into.
        // A file is its owner's, and is taken away and written under the new spelling below; a
        // directory is whatever else is in it too, and this renames none.
        Path root = Files.isDirectory(output.root()) ? Path.of(nameOf(output.root())) : null;
        Map<String, Found> there = new HashMap<>();
        Map<String, String> askedFor = new HashMap<>();
        // Each directory a class of the write goes under, with the first such class, and whether
        // the disk has it under that spelling. One that is not there has none under it either.
        Map<String, Line> under = new HashMap<>();
        Map<String, Boolean> thereAsSpelled = new HashMap<>();
        Set<String> parents = new HashSet<>();
        for (Line line : now) {
            String path = line.path();
            boolean asked = root == null;
            if (parents.add(path.substring(0, Math.max(0, path.lastIndexOf('/'))))) {
                for (int at = path.indexOf('/'); at > 0; at = path.indexOf('/', at + 1)) {
                    String directory = path.substring(0, at);
                    under.putIfAbsent(directory, line);
                    if (asked) {
                        continue;
                    }
                    Boolean asSpelled = thereAsSpelled.get(directory);
                    if (asSpelled == null) {
                        Found into = Found.at(output, directory);
                        asSpelled = into != null
                                && into.name().equals(root.resolve(directory).toString());
                        thereAsSpelled.put(directory, asSpelled);
                        if (into != null && !asSpelled) {
                            refused.add(directory + " is there as "
                                    + root.relativize(Path.of(into.name())) + ", and a directory,"
                                    + " which may hold what others wrote, is not renamed for a"
                                    + " class");
                        }
                    }
                    asked = !asSpelled;
                }
            }
            Found found = Found.at(output, line.path());
            if (found != null) {
                there.put(line.path(), found);
                String other = askedFor.putIfAbsent(found.name(), line.path());
                // Two that differ only in case are said below, of every disk.
                if (other != null && !NameIgnoringCase.keyOf(other)
                        .equals(NameIgnoringCase.keyOf(line.path()))) {
                    refused.add(line.path() + " and " + other + " are one file here");
                }
            }
        }
        // The rules of names, of every disk. Every class the directory holds once the write is
        // done is held first: what stays as an owner's outside the scope, and what is written.
        // Then each class of the write is asked about, so an answer is of all of them and of no
        // order they came in.
        Spellings<Line> spelled = new Spellings<>('/');
        Map<String, Content> contents = new HashMap<>();
        List<Line> theirsThere = new ArrayList<>();
        for (Map.Entry<String, List<Line>> name : recorded.byName().entrySet()) {
            Found found = recorded.found(name.getKey());
            for (Line theirs : keptByAnother(found, name.getValue(),
                    contents.computeIfAbsent(name.getKey(), _ -> new Content(found.file())))) {
                spelled.hold(theirs.path(), theirs);
                theirsThere.add(theirs);
            }
        }
        for (Line line : now) {
            spelled.hold(line.path(), line);
        }
        for (Line line : now) {
            Spellings.Apart<Line> apart = spelled.apartOf(line.path());
            if (apart == null) {
                continue;
            }
            boolean whole = apart.name().equals(line.path());
            Line by = apart.by();
            String mine = whole ? line.path() : line.path() + ", under " + apart.name() + ",";
            if (scope.holds(by.owner())) {
                refused.add(mine + " and " + apart.other() + " differ only in case");
            } else if (!whole) {
                refused.add(mine + " differs only in case from " + apart.other() + ", which "
                        + by.path() + " of " + by.owner() + " is under");
            } else if (!(there.containsKey(line.path()) && there.get(line.path()).name()
                    .equals(recorded.nameOf(by.path())))) {
                // Where the two are one file here, what that file holds decides, below.
                refused.add(mine + " differs only in case from " + apart.other() + ", which "
                        + by.owner() + " wrote");
            }
        }
        // Java's rule, of the same classes now that all are held: a class and a package of one
        // name are one name declared twice (JLS §7.1), and Java source then names nothing in
        // the package. A class of this write is held to every directory a class is under, and
        // a class that is another's to the directories a class of this write goes under.
        for (Line line : now) {
            Line inIt = spelled.holderOf(packageNamedAs(line));
            if (inIt != null) {
                refused.add(line.path() + " is a class called what the package of "
                        + inIt.path() + " is called, and Java names nothing in such a package");
            }
        }
        for (Line theirs : theirsThere) {
            Line mine = under.get(packageNamedAs(theirs));
            if (mine != null) {
                refused.add(mine.path() + " is in a package called what the class "
                        + theirs.path() + " of " + theirs.owner()
                        + " is called, and Java names nothing in such a package");
            }
        }
        for (Line line : now) {
            Found found = there.get(line.path());
            if (found == null) {
                continue;
            }
            List<Line> lines = recorded.of(found.name());
            Content content = contents.computeIfAbsent(found.name(),
                    _ -> new Content(found.file()));
            if (lines == null || !replaces(found, lines, content)) {
                if (!found.attributes().isRegularFile()) {
                    // No class anybody wrote. That a class cannot go there is the write's to say.
                    continue;
                }
                String onDisk = content.digest();
                Line keeper = lines == null ? null : keeperOf(lines, onDisk);
                if (keeper != null) {
                    refused.add(line.path() + " is a class " + keeper.owner() + " wrote"
                            + (keeper.path().equals(line.path()) ? "" : " as " + keeper.path()));
                    continue;
                }
                if (!onDisk.equals(line.sha256())) {
                    refused.add(line.path() + " is there and is not recorded as written from"
                            + " the sources being compiled");
                    continue;
                }
            }
            if (!Path.of(found.name()).getFileName().toString()
                    .equals(Path.of(line.path()).getFileName().toString())) {
                respelled.add(line.path());
            } else if (content.wasRead() && content.digest().equals(line.sha256())) {
                // Known from a reading already made; a file is not read to find this out.
                held.add(line.path());
            }
        }
        if (!refused.isEmpty()) {
            throw new IOException("nothing was written to " + output.root() + ": "
                    + String.join("; ", refused) + ". A compile writes over the classes its own"
                    + " sources wrote before. Compile the sources that wrote the others in the"
                    + " same run, or write to another directory, or build clean with the tool"
                    + " that owns this one");
        }
        return new Admitted(respelled, held);
    }

    /**
     * What the classes about to be written met in the directory.
     *
     * @param respelled the paths the directory holds under another spelling of the file's name
     * @param held      the paths the directory holds under this spelling with exactly what is to
     *                  be written
     */
    private record Admitted(List<String> respelled, Set<String> held) {}

    /** What a file holds, as the digest a line of the record writes, read once where it is asked. */
    private static final class Content {

        private final Path file;
        private String digest;

        Content(Path file) {
            this.file = file;
        }

        String digest() throws IOException {
            if (digest == null) {
                digest = digestOf(file);
            }
            return digest;
        }

        boolean wasRead() {
            return digest != null;
        }
    }

    /**
     * The name in the output of each file written. Two classes written to one name are an error:
     * the second replaced the first, and the directory does not hold both. Names differing only
     * in case never get here, being refused before the write; this is the disk's own answer, for
     * two names it takes as one by a rule of its own that no rule of names foresaw.
     */
    private static Set<String> namesOf(List<Path> written) throws IOException {
        Map<String, Path> byName = new HashMap<>();
        for (Path path : written) {
            Path other = byName.putIfAbsent(nameOf(path), path);
            if (other != null) {
                throw new IOException(other + " and " + path + " are one file here: this"
                        + " directory does not keep the two classes apart");
            }
        }
        return byName.keySet();
    }

    /**
     * Which name in the output {@code file} is — what this keeps a record of, and what deleting
     * takes away. The path with the names the directories and the file actually have
     * ({@link Path#toRealPath}), so spellings the file system takes as one name — in another case,
     * where cases are not told apart — are one; and two names for one file's contents — hard links —
     * are two, as deleting one leaves the other.
     */
    private static String nameOf(Path file) throws IOException {
        return file.toRealPath().toString();
    }

    /** Whether two directories are one, as the file system tells them apart; false when either is absent. */
    private static boolean sameFile(Path a, Path b) {
        try {
            return Files.isSameFile(a, b);
        } catch (IOException _) {
            return false;
        }
    }

    /** A file a line of the record names, as it is on disk now, and which name in the output it is. */
    private record Found(Path file, BasicFileAttributes attributes, String name) {

        /** The file at {@code path} under {@code output}, or null when there is none or it is refused. */
        static Found at(ConfinedTree output, String path) throws IOException {
            try {
                Path file = output.resolve(path);
                BasicFileAttributes attributes =
                        Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                return new Found(file, attributes, nameOf(file));
            } catch (ConfinementException | NoSuchFileException _) {
                return null;
            }
        }
    }

    /**
     * The record's lines grouped by the name in the output each one is about, for the names there
     * when it is made. Which name a spelling is depends on what is on disk at that moment, so one of
     * these answers for the moment it was made in and no later.
     *
     * <p>A line in scope whose file cannot be looked at is an error: it may be one to take back. One
     * outside the scope is left out, and so left in the record as it is: every name this compile
     * writes or takes back is one it can look at, and a name is looked at through the same
     * directories however it is spelled, so a line whose file cannot be looked at is about none of
     * them.
     */
    private record Recorded(Map<String, List<Line>> byName, Map<String, Found> files,
                            Map<String, String> names) {

        static Recorded of(ConfinedTree output, Set<Line> lines, Scope scope) throws IOException {
            Map<String, List<Line>> byName = new LinkedHashMap<>();
            Map<String, Found> files = new HashMap<>();
            Map<String, String> names = new HashMap<>();
            Map<String, Found> foundAt = new HashMap<>();
            Map<String, IOException> unseen = new HashMap<>();
            for (Line line : lines) {
                String path = line.path();
                if (!foundAt.containsKey(path) && !unseen.containsKey(path)) {
                    try {
                        foundAt.put(path, Found.at(output, path));
                    } catch (IOException e) {
                        unseen.put(path, e);
                    }
                }
                if (unseen.containsKey(path)) {
                    if (scope.holds(line.owner())) {
                        throw unseen.get(path);
                    }
                    continue;
                }
                Found found = foundAt.get(path);
                if (found == null) {
                    continue;
                }
                byName.computeIfAbsent(found.name(), _ -> new ArrayList<>()).add(line);
                files.putIfAbsent(found.name(), found);
                names.put(path, found.name());
            }
            return new Recorded(byName, files, names);
        }

        List<Line> of(String name) {
            return byName.get(name);
        }

        Found found(String name) {
            return files.get(name);
        }

        /** Which name in the output {@code path} is, or null when there is none there to look at. */
        String nameOf(String path) {
            return names.get(path);
        }
    }

    /**
     * Whether {@code found} is a class this compile replaces, going by {@code lines}, every line of
     * the record that names it.
     *
     * <p>A reason to replace it is a line in scope that says what is there was written under it: by
     * its digest matching the content, or, on a line of a path alone, by naming it at all. Either is
     * outweighed by a line outside the scope with the content's digest — a write that moved the file
     * from one owner to another stopped before it narrowed the record. The content is read only when
     * a line asks for it to be compared, so a line of a path alone replaces a file nobody may read, as
     * it always has.
     */
    private boolean replaces(Found found, List<Line> lines) throws IOException {
        return replaces(found, lines, new Content(found.file()));
    }

    /** As above, reading what the file holds through {@code content}, which keeps what it read. */
    private boolean replaces(Found found, List<Line> lines, Content content) throws IOException {
        if (!found.attributes().isRegularFile()
                || !found.file().getFileName().toString().endsWith(CLASS_SUFFIX)
                || lines.stream().noneMatch(line -> scope.holds(line.owner()))) {
            return false;
        }
        boolean namedAlone = lines.stream()
                .anyMatch(line -> line.sha256() == null && scope.holds(line.owner()));
        boolean digestInScope = lines.stream()
                .anyMatch(line -> line.sha256() != null && scope.holds(line.owner()));
        boolean digestOutside = lines.stream()
                .anyMatch(line -> line.sha256() != null && !scope.holds(line.owner()));
        if (!digestOutside && !(digestInScope && !namedAlone)) {
            return namedAlone;
        }
        String onDisk = content.digest();
        boolean writtenInScope = lines.stream()
                .anyMatch(line -> scope.holds(line.owner()) && onDisk.equals(line.sha256()));
        return keeperOf(lines, onDisk) == null && (namedAlone || writtenInScope);
    }

    /** The line outside the scope that says it wrote what is there, {@code onDisk}, or null. */
    private Line keeperOf(List<Line> lines, String onDisk) {
        for (Line line : lines) {
            if (!scope.holds(line.owner()) && onDisk.equals(line.sha256())) {
                return line;
            }
        }
        return null;
    }

    /**
     * The lines of owners outside the scope that {@code found} stays as once the write is done:
     * none where it is nobody else's or is this compile's to replace. The other face of
     * {@link #replaces}, so what a rule of names is asked of and what is taken back or written
     * over are told apart by one rule: a record a stopped write left with two owners for one
     * file has the one whose line the content bears out, and the file is read only where a line
     * in scope makes that a question.
     *
     * <p>Every such line and not one of them. Two classes whose names this disk takes for one
     * file are two names another wrote, and a rule of names is asked of names: which of the
     * two the file is called here is the disk's, and what is refused is not to depend on it.
     */
    private List<Line> keptByAnother(Found found, List<Line> lines, Content content)
            throws IOException {
        if (replaces(found, lines, content)) {
            return List.of();
        }
        String onDisk = content.wasRead() ? content.digest() : null;
        List<Line> kept = new ArrayList<>();
        for (Line line : lines) {
            if (!scope.holds(line.owner()) && (onDisk == null || onDisk.equals(line.sha256()))) {
                kept.add(line);
            }
        }
        return Collections.unmodifiableList(kept);
    }

    /**
     * Deletes {@code found} when this compile replaces it; answers the file deleted, or null when it
     * is kept.
     *
     * @throws IOException when a file to be taken back cannot be read or deleted
     */
    private Path takeBack(Found found, List<Line> lines) throws IOException {
        if (!replaces(found, lines)) {
            return null;
        }
        String path = lines.getFirst().path();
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
        return found.file();
    }

    private static final String CLASS_SUFFIX = ".class";

    /** The directory of the package that is called what the class {@code line} is of is called. */
    private static String packageNamedAs(Line line) {
        return line.path().substring(0, line.path().length() - CLASS_SUFFIX.length());
    }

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
        // Lines end as String.lines ends them, the way the record of paths alone was read, so one
        // written with the platform's line ends reads the same as one written with \n, which is what
        // this writes.
        Set<Line> lines = new LinkedHashSet<>();
        int number = 0;
        for (String raw : text.lines().toList()) {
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
        return Collections.unmodifiableSet(lines);
    }

    private byte[] rendered(Set<Line> lines) throws IOException {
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
     *
     * <p>What a field may hold is said once ({@link #holds}), and both the line written and the line
     * read are held to it, so this never writes a line it would refuse to read.
     */
    private record Line(String owner, String path, String sha256) {

        static final Comparator<Line> ORDER = Comparator
                .comparing(Line::path)
                .thenComparing(Line::owner, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Line::sha256, Comparator.nullsFirst(Comparator.naturalOrder()));

        private static final Pattern DIGEST = Pattern.compile("[0-9a-f]{64}");

        /** A line to write, refused when a reading of it would refuse it. */
        static Line of(String owner, String path, String sha256, String recordName)
                throws IOException {
            for (String field : List.of(owner, path)) {
                if (!holds(field)) {
                    throw new IOException(recordName + ": `" + field + "` cannot be a field of a"
                            + " line of the record, which is not empty and holds no tab or line break");
                }
            }
            return new Line(owner, path, sha256);
        }

        static Line parsed(String text, Path record, int number) throws IOException {
            String[] fields = text.split("\t", -1);
            if (fields.length == 1 && holds(fields[0])) {
                return new Line(null, fields[0], null);
            }
            if (fields.length == 3 && DIGEST.matcher(fields[0]).matches()
                    && holds(fields[1]) && holds(fields[2])) {
                return new Line(fields[2], fields[1], fields[0]);
            }
            throw new IOException(record + ":" + number
                    + ": not a line of the record of what was written");
        }

        /** Whether {@code field} can be a field of a line: not empty, and no tab or line break. */
        private static boolean holds(String field) {
            return !field.isEmpty() && field.indexOf('\t') < 0 && field.indexOf('\n') < 0
                    && field.indexOf('\r') < 0;
        }

        String rendered() {
            return owner == null ? path : sha256 + "\t" + path + "\t" + owner;
        }
    }
}
