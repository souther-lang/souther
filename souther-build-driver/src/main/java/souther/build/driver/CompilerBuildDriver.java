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
import souther.compiler.query.Abandoned;
import souther.compiler.query.Abandonment;
import souther.compiler.query.Compilation;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicBoolean;

/** Drives the compiler for a build plugin. */
public final class CompilerBuildDriver implements SoutherBuildDriver {

    /**
     * The stack the compiler is supported on, as the build states it for every JVM it starts. A
     * build tool calls from a thread of its own, whose stack is whatever that tool chose, and a
     * source within every bound the compiler reads against can still need more than that: on a
     * smaller stack it is refused as too deep. So the compile runs on a thread asked for this size,
     * and the thread that called waits for it. Asked, because {@link Thread} takes a stack size as a
     * request a JVM may ignore; the JVMs Souther supports, HotSpot's, honour it, and on another the
     * compile is as deep as that JVM allows and is refused as too deep beyond it.
     */
    private static final long STACK_BYTES = stackBytes(statedStack());

    /**
     * Where a compile has got to, told on the compile's thread. Nothing in a build watches; a test
     * holds the compile at one of these to decide when a stop arrives rather than racing it.
     */
    interface Watch {
        /** Compiled, before the last place a stop is taken. */
        default void compiled(Abandonment until) {}

        /** Past the last place a stop is taken, before anything is written. */
        default void writing(Abandonment until) {}
    }

    private final Watch watch;

    public CompilerBuildDriver() {
        this(new Watch() {});
    }

    CompilerBuildDriver(Watch watch) {
        this.watch = watch;
    }

    /**
     * Compiles on a thread of the supported stack, and returns only once that thread has ended:
     * whatever the compile writes is written before this returns, and nothing it writes comes
     * after, so a build that goes on to delete the output or start another compile does so with no
     * compile of this one still running.
     *
     * <p>A build already stopped when it calls (its thread interrupted) compiles nothing and keeps
     * its interrupt. A build stopped while it waits asks the compile to stop through
     * the compiler's own {@link Abandonment}, not by interrupting the compile's thread: an interrupt
     * closes a file channel it arrives in, so one arriving while classes are written would end the
     * write part way. The compile stops at the next question it asks, or, asked after the last, before
     * it writes anything; once it is writing, it finishes. Then the build is given its interrupt
     * back, and told the compile was stopped where it was, or handed what the compile came to where
     * the request came too late to stop it.
     */
    @Override
    public BuildResult compile(BuildRequest request) {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("the build was stopped before Souther compiled");
        }
        AtomicBoolean stopAsked = new AtomicBoolean();
        Abandonment until = new Abandonment(stopAsked::get);
        FutureTask<BuildResult> compile = new FutureTask<>(() -> compiled(request, until, watch));
        Thread worker = new Thread(null, compile, "souther-compile", STACK_BYTES);
        worker.start();
        boolean interrupted = false;
        while (true) {
            try {
                worker.join();
                break;
            } catch (InterruptedException e) {
                interrupted = true;
                stopAsked.set(true);
            }
        }
        try {
            return compile.get();
        } catch (InterruptedException e) {
            throw new IllegalStateException("the compile's thread has ended, and its outcome is set", e);
        } catch (ExecutionException e) {
            switch (e.getCause()) {
                case Abandoned _ -> throw new CancellationException(
                        "the build was stopped while Souther compiled; nothing was written");
                case RuntimeException unchecked -> throw unchecked;
                case Error error -> throw error;
                case Throwable other -> throw new IllegalStateException(other);
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static BuildResult compiled(BuildRequest request, Abandonment until, Watch watch) {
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
                compilation = Compiler.compiled(sources, path, warnings, until);
            } catch (CompileException e) {
                return new BuildResult(false,
                        rendered(e.locatedDiagnostics(), sources, locale, Severity.ERROR));
            }
            // The last place a stop is taken: past it the classes are written whole.
            watch.compiled(until);
            until.stopIfAsked();
            watch.writing(until);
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

    /** {@code souther.jvm.stack} from the build, as it wrote it. */
    private static String statedStack() {
        Properties stated = new Properties();
        try (InputStream in = CompilerBuildDriver.class.getResourceAsStream("jvm.properties")) {
            if (in == null) {
                throw new IllegalStateException("this driver is missing the stack its build states");
            }
            stated.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("this driver's jvm.properties cannot be read", e);
        }
        return stated.getProperty("stack", "");
    }

    /**
     * The bytes of a size as {@code -Xss} takes it: a number of bytes, or of kilobytes, megabytes or
     * gigabytes with {@code k}, {@code m} or {@code g}. Refused where it is not one, is zero, or is
     * more bytes than a long holds.
     */
    static long stackBytes(String stated) {
        String size = stated.toLowerCase(Locale.ROOT);
        int unit = switch (size.isEmpty() ? ' ' : size.charAt(size.length() - 1)) {
            case 'k' -> 10;
            case 'm' -> 20;
            case 'g' -> 30;
            default -> 0;
        };
        String digits = unit == 0 ? size : size.substring(0, size.length() - 1);
        if (digits.isEmpty() || !digits.chars().allMatch(c -> c >= '0' && c <= '9')) {
            throw new IllegalStateException("not a stack size: " + size);
        }
        // Zero is no size at all to Thread, which takes it as leaving the stack to the JVM, and a
        // size past a long's bytes is no size either.
        long bytes;
        try {
            bytes = Math.multiplyExact(Long.parseLong(digits), 1L << unit);
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalStateException("not a stack size this JVM can hold: " + size, e);
        }
        if (bytes <= 0) {
            throw new IllegalStateException("not a positive stack size: " + size);
        }
        return bytes;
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
