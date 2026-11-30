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
import souther.compiler.jvm.WrittenClasses.NotRemoved;
import souther.compiler.jvm.WrittenClasses.Outcome;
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
            List<SourceFile> files = read(request.sourcePaths());
            CompilationSources sources = CompilationSources.files(files);
            Locale locale = Messages.resolveLocale(request.languageTag());
            ModulePath path = ModulePath.ofClassPath(request.classPath());
            List<Located> warnings = new ArrayList<>();
            Compilation compilation;
            try {
                compilation = Compiler.compiled(sources, path, warnings);
            } catch (CompileException e) {
                return new BuildResult(false,
                        rendered(e.locatedDiagnostics(), sources, locale, Severity.ERROR));
            }
            Outcome outcome = write(compilation, files, request.outputDirectory(),
                    request.stateDirectory());
            // A warning is the whole of what the checker has to say about an unproven construction,
            // so a build that never reports one lets them accumulate while staying green.
            List<BuildDiagnostic> said = new ArrayList<>(
                    rendered(warnings, sources, locale, Severity.WARNING));
            // The classes are written; a class of an earlier build that could not be taken back is
            // still in the record, and the next build tries again.
            for (NotRemoved left : outcome.notRemoved()) {
                said.add(new BuildDiagnostic(Severity.WARNING, Messages.get("classes.not.removed",
                        locale, left.file(), Why.of(left.why()))));
            }
            return new BuildResult(true, said);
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
    private static List<SourceFile> read(List<Path> sourcePaths) throws IOException {
        List<SourceFile> sources = new ArrayList<>();
        for (Path sourcePath : sourcePaths) {
            if (Files.isDirectory(sourcePath)) {
                sources.addAll(CompilationSources.readTree(sourcePath));
            } else {
                sources.add(new SourceFile(sourcePath.toString(), Files.readString(sourcePath)));
            }
        }
        return sources;
    }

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
    private static Outcome write(Compilation compilation, List<SourceFile> files,
                                 Path outputDirectory, Path stateDirectory) throws IOException {
        List<String> owners = new ArrayList<>(files.size());
        for (SourceFile file : files) {
            owners.add(WrittenClasses.ownerOf(Path.of(file.path())));
        }
        return WrittenClasses.write(ConfinedTree.at(outputDirectory), ConfinedTree.at(stateDirectory),
                GENERATED, compilation.classesByOwner(owners), Scope.everyOwner());
    }
}
