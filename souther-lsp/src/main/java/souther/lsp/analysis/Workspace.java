package souther.lsp.analysis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import souther.compiler.io.BoundedRead;
import souther.compiler.io.ConfinedTree;
import souther.compiler.io.LimitExceededException;
import souther.compiler.query.Abandonment;
import souther.lsp.protocol.DocumentUri;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The Souther sources of a workspace: the {@code .sou} files under the roots the client announced at
 * initialize or has added since, with any open editor buffer overlaid on the on-disk text. A {@link #snapshot} is the
 * immutable {@link ModuleGraph} the {@link Analyzer} resolves diagnostics and names against — the
 * same module set the batch compiler would link.
 *
 * <p>Sources and nothing else. A workspace is a repository somebody else may have written, and
 * opening it in an editor is not running it: a class file is code, and what a compile runs — a
 * constant it constructs, a row it checks — would run it. A module the workspace imports is found
 * as the source it is under the roots, compiled here by this compiler.
 */
public final class Workspace {

    private static final String SUFFIX = ".sou";

    private final Set<Path> roots = new LinkedHashSet<>();

    /** What stops a walk of the workspace short. Reading the files under a root is not a question put
     * to a store, so what abandons the compile does not reach it; this is where it is asked, at every
     * path a walk reaches rather than at the ones it was looking for. */
    private Abandonment abandonment = Abandonment.NEVER;

    /** What makes reading this workspace stop short of an answer. */
    public void abandonWhen(Abandonment abandonment) {
        this.abandonment = abandonment;
    }

    /** The last on-disk scan ({@code uri -> text}), or {@code null} when it must be re-read. Cached so
     * an edit to an open buffer does not re-walk and re-read the whole workspace on every keystroke. */
    private Map<String, String> diskScan;

    /** Records the workspace roots from their {@code file://} URIs; non-file URIs are ignored. */
    public void setRoots(List<String> rootUris) {
        diskScan = null;   // the set of files to scan changed
        roots.clear();
        for (String uri : rootUris) {
            rootOf(uri).ifPresent(roots::add);
        }
    }

    /**
     * Takes {@code removed} out of the roots and then puts {@code added} in, as the client reports
     * folders leaving and joining the workspace.
     *
     * <p>Whether the roots changed is asked of the set before and after, not of each step: a folder
     * named on both sides leaves the set as it was, and the disk scan still describes it.
     *
     * @return whether the set of roots is now different
     */
    public boolean changeRoots(List<String> added, List<String> removed) {
        Set<Path> before = Set.copyOf(roots);
        for (String uri : removed) {
            rootOf(uri).ifPresent(roots::remove);
        }
        for (String uri : added) {
            rootOf(uri).ifPresent(roots::add);
        }
        boolean changed = !roots.equals(before);
        if (changed) {
            diskScan = null;
        }
        return changed;
    }

    /** The directory a root's {@code file://} URI names, or empty for any other URI. */
    private static Optional<Path> rootOf(String uri) {
        if (uri == null) {
            return Optional.empty();
        }
        try {
            URI parsed = URI.create(uri);
            return "file".equals(parsed.getScheme()) ? Optional.of(Path.of(parsed)) : Optional.empty();
        } catch (IllegalArgumentException _) {
            return Optional.empty();   // a malformed root URI is skipped rather than failing the session
        }
    }

    /**
     * The current module graph: every {@code .sou} file under the roots, read from disk, with the
     * given {@code openBuffers} (keyed by document URI) overlaid — an open buffer's unsaved text wins,
     * and an open document outside the roots is still included.
     */
    public ModuleGraph snapshot(Map<String, String> openBuffers) {
        if (diskScan == null) {
            diskScan = scanDisk();
        }
        return ModuleGraph.overlaying(diskScan, openBuffers);
    }

    /** The same, over the documents the editor has open, which are read here and not handed out. */
    public ModuleGraph snapshot(DocumentStore documents) {
        return snapshot(documents.openDocuments());
    }

    /**
     * Drops what the files at {@code uris} changed, as the client reports them
     * ({@code workspace/didChangeWatchedFiles}).
     *
     * <p>The client reports what {@link #sourceGlob()} asked for, so any file reported is a source
     * and changes the scan.
     */
    public void filesChanged(List<String> uris) {
        if (!uris.isEmpty()) {
            diskScan = null;
        }
    }

    /** Drops everything read from disk, for a report of changes that could not be read. */
    public void markChanged() {
        diskScan = null;
    }

    /** The files a client is asked to report so the disk scan is dropped when one changes. */
    public static String sourceGlob() {
        return "**/*" + SUFFIX;
    }

    private Map<String, String> scanDisk() {
        Map<String, String> sources = new LinkedHashMap<>();
        for (Path root : roots) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            ConfinedTree tree = ConfinedTree.at(root);
            try {
                // A workspace is somebody else's repository: what is under it is read only as a
                // regular file of bounded size, and a link is not followed out of it.
                tree.walk(BoundedRead.MOST_ENTRIES, new ConfinedTree.Entries() {
                    // Every entry, not only the sources: the walk is what a workspace of a hundred
                    // thousand files spends its time on, and how many of them end in `.sou` says
                    // nothing about that.
                    @Override
                    public void visited() {
                        abandonment.stopIfAsked();
                    }

                    // A source the editor reads is a regular file. One that is a link is not
                    // followed out of the workspace, and one that is a directory or a pipe has no
                    // text to analyse; an editor open on the rest is still worth more than none.
                    @Override
                    public void reached(ConfinedTree.Reached entry) {
                        switch (entry) {
                            case ConfinedTree.Reached.RegularFile file -> {
                                if (file.relative().endsWith(SUFFIX)) {
                                    sources.put(DocumentUri.of(tree.root().resolve(file.relative())),
                                            readOrEmpty(tree, file.relative()));
                                }
                            }
                            case ConfinedTree.Reached.Directory _, ConfinedTree.Reached.Link _,
                                 ConfinedTree.Reached.Other _ -> {
                            }
                        }
                    }

                    @Override
                    public boolean looksFor(ConfinedTree.Reached entry) {
                        return entry instanceof ConfinedTree.Reached.RegularFile file
                                && file.relative().endsWith(SUFFIX);
                    }

                    // An editor is open on what it can read, so a directory it cannot open, or a
                    // workspace beyond the bound, leaves the rest of it to be analysed rather than
                    // none of it.
                    @Override
                    public void unreadable(String relative, IOException cause) {
                    }

                    @Override
                    public void limitReached(LimitExceededException cause) {
                    }
                });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return sources;
    }

    private static String readOrEmpty(ConfinedTree tree, String relative) {
        try {
            return tree.readString(relative, BoundedRead.SOURCE_FILE_BYTES);
        } catch (IOException _) {
            return "";   // a file that cannot be read contributes nothing, but never crashes the scan
        }
    }
}
