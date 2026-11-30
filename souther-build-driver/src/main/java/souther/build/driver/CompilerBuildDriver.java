package souther.build.driver;

import souther.build.BuildDiagnostic;
import souther.build.BuildDiagnostic.Severity;
import souther.build.BuildRequest;
import souther.build.BuildResult;
import souther.build.SoutherBuildDriver;
import souther.compiler.CompilationSources;
import souther.compiler.CompilationSources.SourceFile;
import souther.compiler.Compiler;
import souther.compiler.command.Why;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.DiagnosticRenderer;
import souther.compiler.diag.HumanRenderer;
import souther.compiler.diag.Located;
import souther.compiler.diag.Messages;
import souther.compiler.io.ConfinedTree;
import souther.compiler.jvm.WrittenClasses;
import souther.compiler.jvm.WrittenClasses.Scope;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Compilation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Drives the compiler for a build plugin. */
public final class CompilerBuildDriver implements SoutherBuildDriver {

    @Override
    public BuildResult compile(BuildRequest request) {
        try {
            Read read = read(request.sourcePaths());
            CompilationSources sources = CompilationSources.files(read.files());
            Locale locale = Messages.resolveLocale(request.languageTag());
            // Read before the compile: what the build replaces in its output is not on the class
            // path it compiles against, where a build tool may well have put that output.
            WrittenClasses into = WrittenClasses.at(ConfinedTree.at(request.outputDirectory()),
                    ConfinedTree.at(request.stateDirectory()), GENERATED, Scope.everyOwner());
            ModulePath path = ModulePath.ofClassPath(request.classPath(),
                    into.withheldFromTheClassPath());
            List<Located> warnings = new ArrayList<>();
            Compilation compilation;
            try {
                compilation = Compiler.compiled(sources, path, warnings);
            } catch (CompileException e) {
                return new BuildResult(false,
                        rendered(e.locatedDiagnostics(), sources, locale, Severity.ERROR));
            }
            write(compilation, read.owners(), into);
            // A warning is the whole of what the checker has to say about an unproven construction,
            // so a build that never reports one lets them accumulate while staying green.
            return new BuildResult(true, rendered(warnings, sources, locale, Severity.WARNING));
        } catch (IOException e) {
            // A build tool says the message of what a plugin throws and not what it suppressed, so
            // what it carries (a class file left beside its name, which names a write that failed
            // part way replaced) is said in the message.
            throw new UncheckedIOException(Why.whole(e), e);
        }
    }

    /**
     * The diagnostics as the CLI would print them: an Elm-style snippet in the chosen locale, with
     * no color since this goes to a build log. One diagnostic renders to one message, so an error
     * carrying several — every failing {@code example} row — comes back as several.
     */
    private static List<BuildDiagnostic> rendered(List<Located> located, CompilationSources sources,
                                                  Locale locale, Severity severity) {
        List<BuildDiagnostic> out = new ArrayList<>();
        for (String message : DiagnosticRenderer.renderAll(
                located, sources.contexts(), new HumanRenderer(false), locale)) {
            out.add(new BuildDiagnostic(severity, message));
        }
        return out;
    }

    /**
     * The {@code .sou} the request names: a directory is read through, a file is read. Path-sorted
     * within each of them, and in the order they were given, so a source set with several
     * directories compiles the same way twice.
     */
    private static Read read(List<Path> sourcePaths) throws IOException {
        List<SourceFile> files = new ArrayList<>();
        List<String> owners = new ArrayList<>();
        for (Path sourcePath : sourcePaths) {
            // Each source is read from the file its owner names, resolved as it is read, so the
            // classes are recorded under the file they were compiled from. It is shown under the
            // name the request gave.
            Path resolved = WrittenClasses.sourceFileOf(sourcePath);
            if (Files.isDirectory(resolved)) {
                // A tree is read without passing a link below its root, so each file found under the
                // resolved root is the file it was read from.
                for (SourceFile found : CompilationSources.readTree(resolved)) {
                    Path file = Path.of(found.path());
                    owners.add(WrittenClasses.ownerOf(file));
                    files.add(new SourceFile(sourcePath.resolve(resolved.relativize(file)).toString(),
                            found.text()));
                }
            } else {
                owners.add(WrittenClasses.ownerOf(resolved));
                files.add(new SourceFile(sourcePath.toString(), Files.readString(resolved)));
            }
        }
        return new Read(files, owners);
    }

    /** The sources a request names, read, and the owner of each, in the same order. */
    private record Read(List<SourceFile> files, List<String> owners) {}

    /** What this compile generated, from the last one, so it can be taken back. */
    private static final String GENERATED = "generated";

    /**
     * Each generated class under {@code outputDirectory}, at the path its binary name says, and away
     * with whatever the compile before this one put there and this one does not.
     *
     * <p>Taken back one file at a time, from a record of what was written, rather than by emptying
     * the directory: on Maven that directory is where javac writes too. A renamed module would
     * otherwise leave the old name's classes behind — its {@code $Module} among them, which is what
     * another project imports it by, so a build downstream would go on importing a module that is
     * no longer written anywhere. A build is handed every source it has, so what it speaks for is
     * every owner the record names ({@link WrittenClasses}).
     */
    private static void write(Compilation compilation, List<String> owners, WrittenClasses into)
            throws IOException {
        into.write(compilation.classesByOwner(owners));
    }
}
