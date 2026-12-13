package souther.lsp.analysis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import souther.compiler.io.BoundedRead;
import souther.compiler.io.ConfinedTree;
import souther.compiler.io.LimitExceededException;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Abandonment;
import souther.lsp.protocol.DocumentUri;
import java.util.ArrayList;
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

    /** The modules on the path as last found, or {@code null} when they must be looked for again.
     *  Cached for the reason the disk scan is. */
    private ModulesOnThePath onThePath;

    /** The revision the next modules found on the path carry. */
    private long pathRevision;

    /**
     * Forgets the modules on the path, and moves on the revision the next ones carry.
     *
     * <p>Both, every time. The directories found may well be the same ones — a build writes into
     * the directory it wrote into before — and it is the revision that tells a compile holding the
     * old classes that they are old.
     */
    private void pathMayHaveChanged() {
        onThePath = null;
        pathRevision++;
    }

    /** Records the workspace roots from their {@code file://} URIs; non-file URIs are ignored. */
    public void setRoots(List<String> rootUris) {
        diskScan = null;   // the set of files to scan changed
        pathMayHaveChanged();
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
            pathMayHaveChanged();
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
     * and an open document outside the roots is still included — and the {@link #modulesOnThePath}
     * of the same roots, so the two are read of one workspace.
     */
    public ModuleGraph snapshot(Map<String, String> openBuffers) {
        if (diskScan == null) {
            diskScan = scanDisk();
        }
        return ModuleGraph.overlaying(diskScan, openBuffers, modulesOnThePath());
    }

    /** The same, over the documents the editor has open, which are read here and not handed out. */
    public ModuleGraph snapshot(DocumentStore documents) {
        return snapshot(documents.openDocuments());
    }

    /**
     * Drops what the files at {@code uris} changed, as the client reports them
     * ({@code workspace/didChangeWatchedFiles}).
     *
     * <p>The client reports what {@link #sourceGlob()} and {@link #classOutputGlobs()} asked for and
     * nothing else, so a file that is not a source is under a class output: a source changes the
     * scan, and anything else changes what is on the path.
     */
    public void filesChanged(List<String> uris) {
        boolean classes = false;
        for (String uri : uris) {
            if (uri.endsWith(SUFFIX)) {
                diskScan = null;
            } else {
                classes = true;
            }
        }
        if (classes) {
            pathMayHaveChanged();
        }
    }

    /** Drops everything read from disk, for a report of changes that could not be read. */
    public void markChanged() {
        diskScan = null;
        pathMayHaveChanged();
    }

    /** The files a client is asked to report so the disk scan is dropped when one changes. */
    public static String sourceGlob() {
        return "**/*" + SUFFIX;
    }

    /**
     * The class outputs a client is asked to report: the directory, for one appearing or going, and
     * what is under it, for a class a build wrote there.
     */
    public static List<String> classOutputGlobs() {
        List<String> globs = new ArrayList<>();
        for (Path output : CLASS_OUTPUTS) {
            List<String> names = new ArrayList<>();
            output.forEach(name -> names.add(name.toString()));
            String written = String.join("/", names);
            globs.add("**/" + written);
            globs.add("**/" + written + "/**");
        }
        return List.copyOf(globs);
    }

    /**
     * Where a module the workspace imports but does not contain is looked for: the class output of
     * every project under the roots. A project that has been built once is then importable in the
     * editor, so an import the build resolves is not underlined here as unknown.
     *
     * <p>This finds what has been built beside the source being edited. A dependency that exists only
     * as a jar in the local repository is not found — knowing about that means reading the build,
     * which the language server does not do.
     */
    ModulesOnThePath modulesOnThePath() {
        if (onThePath == null) {
            onThePath = new ModulesOnThePath(classOutputs(), pathRevision);
        }
        return onThePath;
    }

    /**
     * The class output of every project under the roots.
     *
     * <p>Only the projects are looked for. Where a project's build writes its classes is one of the
     * layouts, so each is resolved against the project rather than walked down to, and nothing under
     * a class output is ever read here.
     */
    private ModulePath classOutputs() {
        List<Path> outputs = new ArrayList<>();
        for (Path root : roots) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            ConfinedTree walked = ConfinedTree.at(root);
            try {
                walked.walk(BoundedRead.MOST_ENTRIES, PROJECT_DEPTH, new ConfinedTree.Entries() {
                    // Asked of every entry the walk reaches, and not of the ones that turn out to
                    // be projects. What costs time is the walk, and a root with no project in it
                    // is a root this would read to the end after being told to stop.
                    @Override
                    public void visited() {
                        abandonment.stopIfAsked();
                    }

                    // A project is a directory. A link is not one, and a class output that is one
                    // is not read: the repository is somebody else's, and where a link leads is
                    // not part of it.
                    @Override
                    public void reached(ConfinedTree.Reached entry) {
                        switch (entry) {
                            case ConfinedTree.Reached.Directory directory -> {
                                Path project = walked.root().resolve(directory.relative());
                                ConfinedTree tree = ConfinedTree.at(project);
                                for (Path layout : CLASS_OUTPUTS) {
                                    if (tree.isDirectory(layout.toString())) {
                                        outputs.add(project.resolve(layout));
                                    }
                                }
                            }
                            case ConfinedTree.Reached.RegularFile _, ConfinedTree.Reached.Link _,
                                 ConfinedTree.Reached.Other _ -> {
                            }
                        }
                    }

                    // A directory the editor cannot open holds no project it could read, and the
                    // rest of the workspace is still worth analysing; so is the part of one too
                    // large to look through.
                    @Override
                    public void unreadable(String relative, IOException cause) {
                    }

                    @Override
                    public void limitReached(LimitExceededException cause) {
                    }
                });
            } catch (IOException _) {
                // a root that cannot be walked contributes nothing; the workspace still works
            }
        }
        return outputs.isEmpty() ? ModulePath.EMPTY : ModulePath.ofClassPath(outputs);
    }

    /** Where a project's build writes its classes, under the project: Maven's and Gradle's. */
    private static final List<Path> CLASS_OUTPUTS = List.of(
            Path.of("target", "classes"), Path.of("build", "classes", "java", "main"));

    /** How many directories down from a root a project may be: the root itself, a project in it,
     *  or a project in a directory that groups several. */
    private static final int PROJECT_DEPTH = 2;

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
                                Path path = file.relative().endsWith(SUFFIX)
                                        ? pathOrNull(tree, file.relative()) : null;
                                if (path != null) {
                                    sources.put(DocumentUri.of(path),
                                            readOrEmpty(tree, file.relative()));
                                }
                            }
                            case ConfinedTree.Reached.Directory _, ConfinedTree.Reached.Link _,
                                 ConfinedTree.Reached.Other _ -> {
                            }
                        }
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

    /**
     * The file a walk found, or null where the tree refuses its name: one this JVM cannot spell
     * comes back from the walk with its characters replaced, and names no file to open, as a link
     * names none to follow.
     */
    private static Path pathOrNull(ConfinedTree tree, String relative) {
        try {
            return tree.resolve(relative);
        } catch (IOException _) {
            return null;
        }
    }

    private static String readOrEmpty(ConfinedTree tree, String relative) {
        try {
            return tree.readString(relative, BoundedRead.SOURCE_FILE_BYTES);
        } catch (IOException _) {
            return "";   // a file that cannot be read contributes nothing, but never crashes the scan
        }
    }
}
