package souther.cli;

import souther.compiler.jvm.WrittenClasses;
import souther.compiler.jvm.WrittenClasses.Outcome;
import souther.compiler.jvm.WrittenClasses.Scope;
import souther.compiler.CompilationSources;
import souther.compiler.CompileTerms;
import souther.compiler.CompilationSources.SourceFile;
import souther.compiler.Compiler;
import souther.compiler.CanonicalNames;
import souther.compiler.calls.CallsDocument;
import souther.compiler.command.Environment;
import souther.compiler.command.Why;
import souther.compiler.cst.CstError;
import souther.compiler.cst.CstParser;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.DiagnosticCode;
import souther.compiler.diag.DiagnosticRenderer;
import souther.compiler.diag.HumanRenderer;
import souther.compiler.diag.JsonRenderer;
import souther.compiler.diag.Located;
import souther.compiler.diag.Messages;
import souther.compiler.diag.SourceContextResolver;
import souther.compiler.diag.SourceRendering;
import souther.compiler.doc.ApiCommand;
import souther.compiler.doc.DocCommand;
import souther.compiler.doc.JapiCommand;
import souther.compiler.doc.McpServer;
import souther.compiler.fmt.Deviations;
import souther.compiler.fmt.Formatter;
import souther.compiler.io.ConfinedTree;
import souther.compiler.io.UnspellableNameException;
import souther.compiler.io.WholeFile;
import souther.compiler.meta.ModuleMetadata;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Adequacy;
import souther.compiler.query.Compilation;
import souther.compiler.query.ConditionsReadThroughTooManyChoices;
import souther.compiler.query.HelpersReadOnApplicationsAroundThem;
import souther.compiler.query.WhatToDeclare;
import souther.compiler.types.ValueName;
import souther.compiler.report.AdequacyReport;
import souther.compiler.query.Offering;
import souther.compiler.report.GeneratedRows;
import souther.compiler.report.UnifiedDiff;
import souther.lsp.LspServer;
import souther.lsp.ToolingMetadata;
import souther.cli.backend.BackendFetch;
import souther.cli.backend.BackendCommand;
import souther.cli.backend.Backends;
import souther.cli.backend.Central;
import souther.cli.backend.Shown;
import souther.cli.backend.Unavailable;
import souther.cli.init.InitCommand;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * The command line's entry point: it resolves the command a line names, holds the line against what
 * that command takes, and runs it.
 *
 * <p>Which commands there are and what each takes is not written here. {@link CliCommand} is the
 * table of commands and {@link CliOption} of options, and both {@link Usage} — what
 * {@code souther help} writes — and the check above the dispatch are read off them. What this class
 * holds is each command's own reading of its arguments, and the one boundary the whole run sits
 * inside.
 */
public final class Main {

    /** Every option this compiler knows, for the test that holds the table against the parsers. */
    static Set<String> knownOptions() {
        return CliOption.everySpelling();
    }

    /** The commands that take {@code option}, or null where this compiler has no such option. */
    static String optionOwners(String option) {
        return CliOption.owners(option);
    }

    /**
     * Where a run reads the process: its environment is taken here, once, and the run is given it.
     * Everything below answers from what it was given.
     */
    public static void main(String[] args) {
        int code = run(args, Environment.ofThisProcess());
        if (code != 0) {
            System.exit(code);
        }
    }

    /**
     * The whole of a run in {@code environment}: the command the line names, inside the last
     * boundary this compiler has around it, answered with the exit code {@link #main} ends the
     * process with.
     */
    static int run(String[] args, Environment environment) {
        Main main = new Main(environment);
        int code = guarded(environment.err(), () -> main.answer(args));
        return ended(code, environment, main.answeredIn());
    }

    /** The exit status that says the run failed, where what it answered cannot be told as one. */
    static final int FAILED = 1;

    /**
     * The status the process ends with, for a command that answered {@code code}: the one place a
     * command's answer becomes the process's.
     *
     * <p>A status the process cannot end with is not passed on. A shell reads the low eight bits of
     * what a process ends with, so 256 is read as success, and a command that answered it did not
     * say it succeeded; it ends as a failure, and what it answered is said.
     *
     * <p>Nor is a success whose output did not all arrive. A stream here keeps the failure of a write
     * to itself, so a run whose standard output was closed under it, or whose disk filled, would
     * otherwise end as though everything it wrote had been written. That is said on standard error
     * where standard error still takes it.
     *
     * <p>Both are said in {@code locale}, the language the command answered in, so a line that
     * wrote {@code --lang} hears its end in the language it asked for.
     */
    static int ended(int code, Environment environment, Locale locale) {
        int ending = code;
        if (code < 0 || code > 255) {
            environment.err().println(Messages.get("cli.exit.range", locale,
                    String.valueOf(code), String.valueOf(FAILED)));
            ending = FAILED;
        }
        if (environment.out().checkError()) {
            environment.err().println(Messages.get("cli.output.unwritten", locale));
            ending = ending == 0 ? FAILED : ending;
        }
        if (environment.err().checkError() && ending == 0) {
            ending = FAILED;
        }
        return ending;
    }

    /**
     * Runs the command with the last boundary this compiler has around it, and answers with the exit
     * code; what the boundary catches is said on {@code err}.
     *
     * <p>Around the whole command and not around the compile inside it: reading the arguments builds
     * paths and options, and a failure there is as much this compiler's as one from the emitter. A
     * {@link CompileException} is not one of these — it is an answer about the source and is rendered
     * as one where it is caught — so it goes on rather than being reported as a fault of the compiler.
     * Nor is what ends the process ({@link EndOfTheProcess}), which is left to the JVM.
     */
    static int guarded(PrintStream err, IntSupplier command) {
        try {
            return command.getAsInt();
        } catch (RuntimeException | Error e) {
            EndOfTheProcess.unlessItEndsTheProcess(e);
            String said = internalFailure(e);
            if (said == null) {
                throw e;
            }
            err.println(said);
            return 1;
        }
    }

    /**
     * The command's answer as its exit code, which only {@link #main} turns into one.
     *
     * <p>Ending the process is a fact about the process, not about the command, and a command that
     * ends it has no answer left to give: everything it decides — that an option is not one of its
     * own, that a file is not formatted — is unreachable from anywhere but a shell. Read as a number
     * here, each of those is an ordinary result.
     */
    static int dispatch(String[] args, Environment environment) {
        return new Main(environment).answer(args);
    }

    private final Environment environment;
    private final PrintStream out;
    private final PrintStream err;

    /**
     * The language this run last answered in, as {@link RenderOptions#locale} worked it out, or
     * null where nothing has asked yet.
     */
    private Locale answeredIn;

    private Main(Environment environment) {
        this.environment = environment;
        this.out = environment.out();
        this.err = environment.err();
    }

    private int answer(String[] args) {
        Path workingDirectory = environment.workingDirectory();
        String named = args.length == 0 ? "" : args[0];
        String[] rest = args.length == 0 ? args : Arrays.copyOfRange(args, 1, args.length);
        // Written where a command goes, `--help` asks what `help` asks. Read as an option it would
        // be an option of no command, since which command's options are read is what has not been
        // said yet; read as its own shape it would be a line whose remaining arguments nothing
        // looks at, and `souther --help compile` would answer with the listing.
        // `--version` is written where a command goes for the same reason, and by the reader who
        // has written nothing else yet.
        CliCommand command = CliOption.isHelp(named) ? CliCommand.HELP
                : CliOption.isVersion(named) ? CliCommand.VERSION
                : CliCommand.named(named);
        if (command == null) {
            String hint = named.endsWith(".sou")
                    ? "no command given — did you mean `souther compile " + named
                            + " …` or `souther run " + named + " …`?"
                    : named.isEmpty() ? "no command given" : "unknown command `" + named + "`";
            err.println(hint);
            err.println(Usage.all());
            return 2;
        }
        // Before the check below, which reads the arguments as the CLI's own: an installed target's
        // arguments are the backend's, and are held against nothing here.
        if (command == CliCommand.COMPILE) {
            switch (CompileInvocation.read(rest)) {
                case CompileInvocation.Unnamed unnamed -> {
                    err.println(Messages.get("cli.target.unnamed",
                            asking(null).locale()));
                    err.println(Usage.of(command));
                    return 2;
                }
                case CompileInvocation.Target target -> {
                    return delegated(target, workingDirectory);
                }
                case CompileInvocation.Jvm jvm -> rest = jvm.arguments().toArray(String[]::new);
            }
        }
        // Before the command, and the same check whichever one was named. What each parser used to
        // ask for itself — is this token mine — three of them asked and two did not, and none of
        // them could ask the question the tokens cannot answer one at a time: whether an option
        // written here is one this line ever reads.
        CliOption.Reading read = CliOption.read(command.spelling(), rest);
        // Before the refusal. A line that asks what the command takes is asking because it does not
        // know, so answering it with what is wrong with the line — and then not answering it — is
        // the one reply that leaves its author where they started.
        if (read.help()) {
            out.println(Usage.of(command));
            return 0;
        }
        // Before the refusal as well, and for a reason of its own: which compiler is reading the
        // line is not a question about the line, so nothing wrong with the line changes the answer.
        if (read.version()) {
            out.println(version());
            return 0;
        }
        if (read.refusal() != null) {
            err.println(Messages.get(read.refusal().key(),
                    asking(read.lang()).locale(), read.refusal().args()));
            err.println(Usage.of(command));
            return 2;
        }
        // After everything the line itself says, and before anything runs: what a project asks of
        // the Souther is a fact about where the command is run, which no word of the line changes.
        if (command.scope() == CliCommand.Scope.PROJECT
                && refusedByProject(workingDirectory, asking(read.lang()))) {
            return 2;
        }
        return work(command, rest).getAsInt();
    }

    /**
     * {@code souther compile --target <target> <arguments>...}: runs the backend that answers to the
     * target, fetching it where it is not installed, and answers with its exit status.
     *
     * <p>Held to the project's version like every compile, and to nothing else the CLI reads: the
     * backend's arguments, {@code --help} among them, are its own.
     */
    private int delegated(CompileInvocation.Target target, Path workingDirectory) {
        RenderOptions render = asking(null);
        if (refusedByProject(workingDirectory, render)) {
            return 2;
        }
        Locale locale = render.locale();
        Backends backends = Backends.installed(environment);
        try {
            Optional<Backends.Backend> backend = switch (backends.find(target.name(),
                    ModuleMetadata.compilerVersion())) {
                case Backends.Found found -> Optional.of(found.backend());
                case Backends.Absent absent -> fetchedFor(backends, absent, locale);
            };
            if (backend.isEmpty()) {
                return 2;
            }
            return BackendCommand.run(backend.get(), target.arguments(), environment);
        } catch (Backends.Refused e) {
            err.println(Messages.get(e.key(), locale, e.arguments()));
            return 2;
        } catch (IOException e) {
            return ioError(e);
        } catch (InterruptedException _) {
            return interrupted(locale);
        }
    }

    /** Says that an input or output this command needed failed, and answers the code for it. */
    private int ioError(IOException e) {
        err.println("io error: " + Why.of(e));
        return FAILED;
    }

    /**
     * Says that the command was interrupted before it had answered, keeps the interrupt for
     * whatever is asked after, and answers the code for it. An interrupted command has no answer,
     * and ending with a failure and nothing said leaves the reader with none either.
     */
    private int interrupted(Locale locale) {
        Thread.currentThread().interrupt();
        err.println(Messages.get("cli.interrupted", locale));
        return FAILED;
    }

    /**
     * The backend fetched for a pair no directory holds, or none once it is said why none was.
     *
     * <p>Fetching is said on standard error, which is the backend's too once it runs: standard
     * output is what the backend writes, and a line of this command's there would be read as one.
     * {@value #OFFLINE} set to anything but the empty string tells a compile to fetch nothing, as
     * {@code NO_COLOR} is read; it is not an argument, since from the target's name on the line is
     * the backend's.
     */
    private Optional<Backends.Backend> fetchedFor(Backends backends, Backends.Absent absent,
                                                  Locale locale)
            throws Backends.Refused, IOException, InterruptedException {
        BackendFetch.Source source = Central.configured(environment.variables(),
                environment.properties());
        Central.Failure failure;
        String offline = environment.variable(OFFLINE);
        if (offline != null && !offline.isEmpty()) {
            failure = new Central.Failure.NotAsked();
        } else {
            switch (BackendFetch.whereAbsent(backends, source, absent.target(),
                    absent.southerVersion(),
                    release -> fetching(err, locale, release), left(locale))) {
                case BackendFetch.Fetched fetched -> {
                    err.println(fetched(locale, fetched));
                    return Optional.of(fetched.backend());
                }
                case BackendFetch.Present present -> {
                    return Optional.of(present.backend());
                }
                case BackendFetch.Failed failed -> failure = failed.failure();
            }
        }
        List<Unavailable.Line> lines = Unavailable.of(absent, failure, source.name());
        for (int i = 0; i < lines.size(); i++) {
            err.println((i == 0 ? "" : "  ")
                    + Messages.get(lines.get(i).key(), locale, lines.get(i).array()));
        }
        return Optional.empty();
    }

    /** What tells a compile for a target to fetch no backend. */
    static final String OFFLINE = "SOUTHER_BACKEND_OFFLINE";

    private static void fetching(PrintStream to, Locale locale, Central.Release release) {
        to.println(Messages.get("cli.backend.fetching", locale, release.artifactId(),
                release.version(), Shown.address(release.jar())));
    }

    private static String fetched(Locale locale, BackendFetch.Fetched fetched) {
        return Messages.get("cli.backend.fetched", locale, fetched.release().artifactId(),
                fetched.release().version(), fetched.backend().jar());
    }

    /**
     * Where a fetch tells what it could not let go of, which is said as it is told. On standard
     * error whichever stream the fetch itself is said on, since it is not the fetch's answer, and
     * on every way the fetch ends, since none of them changes it.
     */
    private Consumer<Unavailable.Line> left(Locale locale) {
        return line -> err.println(Messages.get(line.key(), locale, line.array()));
    }

    /**
     * {@code souther backend fetch <target>}: fetches the newest release of the target's backend
     * built against this Souther, compiling nothing.
     *
     * <p>For a machine that will not reach the repository when it compiles, and for taking a newer
     * release than the one fetched before. It is held to no project's version: what it fetches is
     * for the Souther that runs it.
     */
    private int backendSubcommand(String[] args) {
        Locale locale = asking(null).locale();
        if (args.length != 2 || !args[0].equals("fetch") || args[1].startsWith("-")) {
            err.println(Messages.get("cli.backend.arguments", locale,
                    String.join(" ", args)));
            err.println(Usage.of(CliCommand.BACKEND));
            return 2;
        }
        String target = args[1];
        if (target.equals("jvm")) {
            err.println(Messages.get("cli.backend.jvm", locale));
            return 2;
        }
        String version = ModuleMetadata.compilerVersion();
        BackendFetch.Source source = Central.configured(environment.variables(),
                environment.properties());
        Backends backends = Backends.installed(environment);
        try {
            return switch (BackendFetch.again(backends, source, target, version,
                    release -> fetching(out, locale, release), left(locale))) {
                case BackendFetch.Fetched fetched -> {
                    out.println(fetched(locale, fetched));
                    yield 0;
                }
                case BackendFetch.Current current -> {
                    out.println(Messages.get("cli.backend.fetch.current", locale,
                            current.release().artifactId(), current.release().version(),
                            current.backend().jar()));
                    yield 0;
                }
                case BackendFetch.Failed failed -> {
                    err.println(Messages.get("cli.backend.fetch.failed", locale, target,
                            version));
                    for (Unavailable.Line line : Unavailable.repository(failed.failure(),
                            source.name())) {
                        err.println("  " + Messages.get(line.key(), locale, line.array()));
                    }
                    yield 2;
                }
            };
        } catch (Backends.Refused e) {
            err.println(Messages.get(e.key(), locale, e.arguments()));
            return 2;
        } catch (InterruptedException _) {
            return interrupted(locale);
        }
    }

    /** Whether the project this command is run in refuses this Souther, which is then said. */
    private boolean refusedByProject(Path workingDirectory, RenderOptions render) {
        String refusal = projectRefusal(workingDirectory, render);
        if (refusal != null) {
            err.println(refusal);
        }
        return refusal != null;
    }

    /**
     * Why the project this command is run in refuses this Souther, or null where nothing does.
     *
     * <p>Compared as text with this compiler's own version. A build tree that has no version to
     * give says {@code unreleased}, which equals only a file that says it.
     */
    private static String projectRefusal(Path workingDirectory, RenderOptions render) {
        Locale locale = render.locale();
        return switch (ProjectVersion.nearest(workingDirectory)) {
            case ProjectVersion.Absent absent -> null;
            case ProjectVersion.Malformed malformed ->
                    Messages.get("cli.project.malformed", locale, malformed.file());
            case ProjectVersion.Unreadable unreadable ->
                    Messages.get("cli.project.unreadable", locale, unreadable.file(),
                            unreadable.reason());
            case ProjectVersion.Declared declared ->
                    declared.version().equals(ModuleMetadata.compilerVersion()) ? null
                            : Messages.get("cli.project.version", locale, declared.file(),
                                    declared.version(), ModuleMetadata.compilerVersion());
        };
    }

    /**
     * What the command does, kept unrun until everything said above about the line holds.
     *
     * <p>A {@code switch} over the table and not over the name, and an expression with no default
     * arm: a command written into {@link CliCommand} and left out here is a compile error. The
     * names used to be matched a second time in this method, which made the table and the dispatch
     * two lists to keep in step — the drift a test would then have to go looking for.
     */
    private IntSupplier work(CliCommand command, String[] rest) {
        return switch (command) {
            case INIT -> () -> initSubcommand(rest);
            case RUN -> () -> runSubcommand(rest);
            case COMPILE -> () -> compileSubcommand(rest);
            case BACKEND -> () -> backendSubcommand(rest);
            case FMT -> () -> fmtSubcommand(rest);
            case EXAMPLES -> () -> examplesSubcommand(rest);
            case QUERY -> () -> querySubcommand(rest);
            case DOC -> () -> DocCommand.run(rest, out, err);
            case API -> () -> ApiCommand.run(rest, out, err);
            case JAPI -> () -> japiSubcommand(rest);
            case MCP -> () -> mcpSubcommand(rest);
            case LSP -> () -> lspSubcommand(rest);
            case TOOLING -> () -> toolingSubcommand(rest);
            case HELP -> () -> helpSubcommand(rest);
            case VERSION -> () -> versionSubcommand(rest);
        };
    }

    /**
     * The one line the command line says when the compiler fails for a reason nobody listed, or
     * {@code null} for a {@link CompileException}, which is an answer about the source and is
     * rendered as one wherever it is caught.
     *
     * <p>A stack trace at this point asks the author to read this compiler's call stack for a problem
     * that is not theirs. What is left — the exception's name, what it said, and the same of each
     * thing that caused it ({@link Why#whole}) — is what a report of it would be filed with, and is
     * the only part of it they can pass on.
     *
     * <p>Nor is a name the JVM cannot spell as a file name, wherever it was met: that is the locale
     * the run was started under, and what is said is how to run it instead.
     */
    static String internalFailure(Throwable e) {
        if (e instanceof CompileException) {
            return null;
        }
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof UnspellableNameException unspellable) {
                return "io error: " + unspellable.getMessage();
            }
        }
        return "internal compiler error: " + Why.whole(e).replaceAll("\\R", " ");
    }

    /**
     * {@code souther japi <name> [-cp <path>]}: falls back on the class path the run's
     * {@code java.class.path} names, and reads every entry from the directory the run is in.
     */
    private int japiSubcommand(String[] args) {
        String classPath = environment.property("java.class.path");
        return JapiCommand.run(args, out, err, classPath == null ? "" : classPath,
                environment::path);
    }

    /** {@code souther compile <file.sou>... -d <outdir>}: writes the generated {@code .class} files. */
    private int compileSubcommand(String[] rawArgs) {
        RenderOptions render = new RenderOptions();
        String[] args = render.extract(rawArgs);
        if (args == null) {
            return 2;
        }
        List<Path> sources = new ArrayList<>();
        List<Path> classPath = new ArrayList<>();
        Path outDir = environment.path(".");
        Adequacy.Asked measure = Adequacy.Asked.NOTHING;
        boolean refuseWarnings = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--adequacy" -> {
                    Adequacy.Asked named = adequacyAsked(args[++i]);
                    if (named == null) {
                        err.println("`--adequacy` takes "
                                + CliOption.adequacyLevels(", "));
                        return 2;
                    }
                    measure = named;
                }
                case "--warnings" -> {
                    if (!(args[++i].equals("report") || args[i].equals("error"))) {
                        err.println("`--warnings` takes report or error");
                        return 2;
                    }
                    refuseWarnings = args[i].equals("error");
                }
                case "-d", "--dir" -> outDir = environment.path(args[++i]);
                case "-cp", "--class-path" -> classPath.addAll(Runner.entriesOf(args[++i],
                        environment));
                default -> sources.add(environment.path(args[i]));
            }
        }
        if (sources.isEmpty()) {
            err.println("compile takes at least one .sou file");
            err.println(Usage.of(CliCommand.COMPILE));
            return 2;
        }
        Read read;
        WrittenClasses into;
        try {
            read = readOwned(sources);
            into = writtenInto(outDir, read.owners());
        } catch (IOException e) {
            return ioError(e);
        }
        SourceContextResolver contexts = read.sources().contexts();
        List<Located> warnings = new ArrayList<>();
        Compilation compilation;
        try {
            compilation = compiled(read.sources(), classPathOf(classPath, into), warnings, measure,
                    environment.compileTerms());
        } catch (CompileException e) {
            reportCompileError(e, contexts, render);
            return 1;
        }
        // Once the compile has finished, which makes them the whole set, and before the written
        // files: the warnings are about the source, and a long list of paths between them and the
        // command would bury them. Said once whatever writing the classes then comes to, since
        // that says nothing about the source.
        report(warnings, contexts, render);
        if (refuseWarnings && !warnings.isEmpty()) {
            return refused(render);
        }
        Outcome outcome;
        try {
            outcome = writeClasses(compilation, read.owners(), into);
        } catch (IOException e) {
            return ioError(e);
        }
        for (Path file : outcome.written()) {
            out.println("wrote " + file);
        }
        for (Path file : outcome.removed()) {
            out.println("removed " + file);
        }
        return 0;
    }

    /**
     * {@code souther init [<groupId>:<artifactId>]}: writes a project, or adds Souther to one.
     *
     * <p>Through the same flag extraction as every other command that answers a reader, so that what
     * it writes is in the language the line asked for, and a language tag that names nothing is
     * refused here the way it is everywhere else. No other rendering flag is one of this command's:
     * what it writes is a list of files rather than a diagnostic.
     */
    private int initSubcommand(String[] rawArgs) {
        RenderOptions render = new RenderOptions();
        String[] args = render.extract(rawArgs);
        if (args == null) {
            return 2;
        }
        return InitCommand.run(args, render.locale(), environment);
    }

    /**
     * {@code souther examples <file.sou>...}: how well the model's {@code example}s cover it.
     *
     * <p>Its own command rather than a flag on {@code compile}, because the two answer different
     * questions. {@code compile} writes classes out and stops at the first error; this asks how much
     * of a model the rows have pinned down, which is a question about what was observed and not
     * about whether anything can be written out. Mixing them would put a report on stdout next to
     * {@code wrote <path>} and make a failing build the only way to see it.
     *
     * <p>So the three things this answers with are decided apart. The report goes to stdout wherever
     * there is a subject to report on; the diagnostics go to stderr as they always did; the exit code
     * says whether the command succeeded, and an error still means it did not. Reading the report off
     * a compile that had to survive every error is what left the whole {@code incompleteness} channel
     * unreachable — all but one of the reasons that field carries arrive with a diagnostic beside
     * them, so the fail-fast path hid the whole of it.
     */
    private int examplesSubcommand(String[] rawArgs) {
        RenderOptions render = new RenderOptions();
        String[] args = render.extract(rawArgs);
        if (args == null) {
            return 2;
        }
        List<Path> sources = new ArrayList<>();
        List<Path> classPath = new ArrayList<>();
        String module = null;
        String behavior = null;
        boolean strict = false;
        boolean generate = false;
        boolean toTheEnd = false;
        // The report is this command's whole output, so everything is measured and nothing is said
        // twice: what the warnings would say, the report says in one place. Neither half of what a
        // compile asks for is a choice here — the measurement is the command, and what the report
        // marks as a gap is every obligation the account derives.
        //
        // `--strict` decides the exit status of the verdict below and no more, which is what keeps
        // the report a reader is given the same whether or not it was written.
        Adequacy.Asked measure = Adequacy.Asked.fullReport();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-cp", "--class-path" -> classPath.addAll(Runner.entriesOf(args[++i],
                        environment));
                case "--module" -> module = CanonicalNames.name(args[++i]);   // a name from outside
                case "--behavior" -> behavior = CanonicalNames.name(args[++i]);   // a name from outside
                case "--generate" -> generate = true;
                case "--strict" -> strict = true;
                case "--to-the-end" -> toTheEnd = true;
                default -> sources.add(environment.path(args[i]));
            }
        }
        if (sources.isEmpty()) {
            err.println("examples takes at least one .sou file");
            err.println(Usage.of(CliCommand.EXAMPLES));
            return 2;
        }
        CompilationSources read;
        try {
            read = read(sources);
        } catch (IOException e) {
            return ioError(e);
        }
        SourceContextResolver contexts = read.contexts();
        List<Located> warnings = new ArrayList<>();
        // Open until the command has answered: the report and the rows offered ask the measurement
        // for what the compile did not, so the wait an author is told about ends with them.
        try (ToldWhileMeasuring told = new ToldWhileMeasuring(err, render.locale())) {
            ModulePath path = classPath.isEmpty() ? ModulePath.EMPTY
                    : ModulePath.ofClassPath(classPath);
            // The analysing entry point, not the compiling one. What the rows cover is a question
            // this command answers from whatever was observed, and taking the compilation from an
            // entry point that raises the first error made every failure the report describes the
            // one thing that stopped it being written.
            // The helper notice is asked of the model as it stands, before the measurement the
            // compile makes: what it says is what the author can change to make that cheaper, and
            // it costs nothing of the measurement. Said once, which is why it is not said below.
            String chosenModule = module;
            String chosenBehavior = behavior;
            boolean leaving = !toTheEnd;
            Compilation compilation = Compiler.analyzed(read, path, warnings, measure,
                    environment.compileTerms(), new Adequacy.Choice(module, behavior),
                    early -> {
                        // A behavior whose author is told what to change, and which is dear to
                        // measure as it is written, is left for the change: whoever reads the
                        // notice below acts on it and measures again.
                        if (leaving) {
                            early.leaveWhatIsToBeChanged();
                        }
                        // Before the notice, whose own walk of the bodies an author waits for too.
                        told.begin(early);
                        toldBeforeTheMeasurement(early, chosenModule, chosenBehavior,
                                render.locale());
                    });
            // Said first, and whatever the command answers with after. What is wrong with the source
            // is the same news whether the rest of this reports, refuses, or succeeds.
            List<Located> errors = compilation.errors();
            List<Located> said = new ArrayList<>(errors);
            said.addAll(warnings);
            report(said, contexts, render);
            // Before the report, because a name that names nothing is not something a report can
            // say. Filtering one after the fact leaves an empty document whose every word is about
            // what was measured, and nothing measured anything.
            Selection.Refusal refused = new Selection(module, behavior).unresolved(compilation);
            if (refused != null) {
                err.println(Messages.get(refused.key(), render.locale(), refused.args()));
                return 2;
            }
            // What this run offers, where rows were asked for. Before the report and not after it:
            // a line the rows do not tell from another is answered by whichever offered row tells
            // the two apart, so where the report sends a reader for one is settled by what goes
            // out — asked afterwards, the sentence would name a candidate and the block would hand
            // over something else.
            Map<String, Offering> offered = generate
                    ? GeneratedRows.offered(compilation, module, behavior) : Map.of();
            AdequacyReport assessed = AdequacyReport.of(compilation, offered);
            // Whether there is anything to report on is a question about the compilation, and what
            // the report shows is a question about the selection. They are asked of different things
            // — this of everything that formed, `only` of what was named — so that neither can come
            // to stand for the other. That is the shape of the defect this command had.
            boolean assessable = !assessed.modules().isEmpty();
            AdequacyReport report = assessed.only(module, behavior);
            if (assessable) {
                SourceRendering rendering =
                        new SourceRendering(read.names(), compilation.texts());
                // The page in the language the reader named, and the document in the one a
                // consumer parses whatever was named.
                String rendered = render.json()
                        ? report.json(rendering) + System.lineSeparator()
                        : report.human(rendering, render.locale());
                out.print(rendered);
                // After the report, because the rows are what to do about what the report just said.
                // Beside it rather than in it where the report is JSON: the rows are source, and
                // source in the middle of a JSON document is not a document.
                if (generate) {
                    // Composed against classes that recorded where each row went, which this
                    // command's compile has because the report it writes is measured over them. A
                    // row is offered for a meeting of the body's decisions no row makes, and
                    // nothing can say a meeting was missed of a run that recorded nothing.
                    String rows = GeneratedRows.of(compilation, rendering, offered)
                            .text(render.locale());
                    (render.json() ? err : out).print(rows);
                }
            }
            // Beside the document and not in it, since how this command measures them all the same
            // is a fact about the command.
            List<String> left = report.leftToBeChanged();
            if (!left.isEmpty()) {
                err.println(Messages.get("cli.examples.left", render.locale(),
                        "`" + String.join("`, `", left) + "`"));
            }
            // The report is written either way; whether the command succeeded is a separate answer,
            // and an error is an error whatever could still be said about the rows.
            if (!errors.isEmpty()) {
                return 1;
            }
            // What the report just named, and nothing else. A row waiting for a `let` is not one of
            // them: waiting is the normal state of a model being written, and a gate on it refuses the
            // record of what an injected behavior owes — which is the thing the report exists to keep.
            if (strict && report.adequacy() == AdequacyReport.AdequacyStatus.NOT_SATISFIED) {
                // Said in the terms of the report the reader was given. A count is only worth
                // anything beside a way of finding the entries it counts, and the two surfaces name
                // them differently: a person reads a mark and a consumer reads a field. Pointing at
                // the mark whatever was printed sent a reader of a JSON document looking for a
                // character that is nowhere in it.
                err.println(Messages.get(render.json()
                                ? "cli.examples.strict.refused.json"
                                : "cli.examples.strict.refused",
                        render.locale(), report.adequacyGaps().size()));
                return 1;
            }
            // And what nobody looked at. A behavior left to be changed may be one whose rows this
            // would refuse over, so leaving it is no way past the refusal.
            if (strict && !left.isEmpty()) {
                err.println(Messages.get("cli.examples.strict.left", render.locale(),
                        left.size()));
                return 1;
            }
            return 0;
        } catch (CompileException e) {
            reportCompileError(e, contexts, render);
            return 1;
        }
    }

    /**
     * {@code souther query <question> <file.sou>...}: one question about the model, answered as a
     * JSON document on the output and nothing else there.
     *
     * <p>The question is the first argument and is resolved before anything is read, as a command
     * is. What a question is answered from is what the compile settled, so no row is run and
     * nothing is measured: a model with no {@code example} in it is answered the same.
     *
     * <p>A model with an error is answered nothing. A document about bodies some of which did not
     * check would read as the whole model to whoever takes it, and what is wrong with the source
     * is on the error stream already.
     */
    private int querySubcommand(String[] rawArgs) {
        RenderOptions render = new RenderOptions();
        String[] args = render.extract(rawArgs);
        if (args == null) {
            return 2;
        }
        if (args.length == 0 || !QUERY_CALLS.equals(args[0])) {
            err.println(args.length == 0 ? "query takes a question: " + QUERY_CALLS
                    : "query has no question named `" + args[0] + "`. It answers: " + QUERY_CALLS);
            err.println(Usage.of(CliCommand.QUERY));
            return 2;
        }
        List<Path> sources = new ArrayList<>();
        List<Path> classPath = new ArrayList<>();
        String module = null;
        String behavior = null;
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "-cp", "--class-path" -> classPath.addAll(Runner.entriesOf(args[++i],
                        environment));
                case "--module" -> module = CanonicalNames.name(args[++i]);   // a name from outside
                case "--behavior" -> behavior = CanonicalNames.name(args[++i]);   // a name from outside
                default -> sources.add(environment.path(args[i]));
            }
        }
        if (sources.isEmpty()) {
            err.println("query takes at least one .sou file");
            err.println(Usage.of(CliCommand.QUERY));
            return 2;
        }
        CompilationSources read;
        try {
            read = read(sources);
        } catch (IOException e) {
            err.println("io error: " + e.getMessage());
            return 1;
        }
        SourceContextResolver contexts = read.contexts();
        List<Located> warnings = new ArrayList<>();
        try {
            ModulePath path = classPath.isEmpty() ? ModulePath.EMPTY
                    : ModulePath.ofClassPath(classPath);
            Compilation compilation = Compiler.analyzed(read, path, warnings);
            List<Located> errors = compilation.errors();
            List<Located> said = new ArrayList<>(errors);
            said.addAll(warnings);
            report(said, contexts, render);
            if (!errors.isEmpty()) {
                return 1;
            }
            Selection.Refusal refused = new Selection(module, behavior).unresolved(compilation);
            if (refused != null) {
                err.println(Messages.get(refused.key(), render.locale(), refused.args()));
                return 2;
            }
            out.println(CallsDocument.of(compilation, module, behavior)
                    .json(new SourceRendering(read.names(), compilation.texts())));
            return 0;
        } catch (CompileException e) {
            reportCompileError(e, contexts, render);
            return 1;
        }
    }

    /** The question {@code query} answers what each behavior calls with. */
    private static final String QUERY_CALLS = "calls";

    /**
     * Each helper of the behaviors {@code module} and {@code behavior} select whose comparisons
     * a function applied outside it reads again on each element, one line for each helper, said
     * on the error stream so that a document on the output stays one document.
     *
     * <p>Where anything is said, so is that none of it waits on the measurement: whoever reads it
     * has what to change while the run is still measuring the model as it stands.
     */
    private void toldBeforeTheMeasurement(Compilation compilation, String module, String behavior,
                                          Locale locale) {
        List<HelpersReadOnApplicationsAroundThem.Said> helpers =
                HelpersReadOnApplicationsAroundThem.toldOf(compilation, module, behavior);
        List<ConditionsReadThroughTooManyChoices.Said> choices =
                ConditionsReadThroughTooManyChoices.toldOf(compilation);
        for (HelpersReadOnApplicationsAroundThem.Said said : helpers) {
            List<String> readBy = new ArrayList<>();
            said.applicationsAtMost().forEach((reader, times) -> readBy.add(
                    Messages.get("cli.examples.helper.ahead.read", locale, reader, times)));
            err.println(Messages.get("cli.examples.helper.ahead", locale, said.helper().name(),
                    String.join(", ", readBy), calledInside(said.calledInside(), locale)));
        }
        choices.forEach(said -> toldOfChoices(said, locale));
        if (!helpers.isEmpty() || !choices.isEmpty()) {
            err.println(Messages.get("cli.examples.ahead.change.first", locale));
        }
    }

    /** The conditions of one behavior whose values are made through more choices than one
     *  condition is read on, and what to declare as a behavior so that they are not. */
    private void toldOfChoices(ConditionsReadThroughTooManyChoices.Said said, Locale locale) {
        WhatToDeclare told = said.told();
        StringBuilder suggested = new StringBuilder();
        told.helpers().forEach(each -> suggested.append(Messages.get(
                "cli.examples.choices.ahead.declare", locale, each.helper().name(),
                each.conditions(), calledInside(each.calledInside(), locale))));
        if (told.inABehavior() > 0) {
            suggested.append(Messages.get("cli.examples.choices.ahead.beside", locale,
                    told.inABehavior()));
        }
        err.println(Messages.get("cli.examples.choices.ahead", locale,
                said.module() + "." + said.behavior(), told.conditions(),
                ConditionsReadThroughTooManyChoices.most(), suggested));
    }

    /** That the calls of a helper are written inside {@code inside}, which they move out of. */
    private static String calledInside(List<ValueName.Helper> inside, Locale locale) {
        return inside.isEmpty() ? ""
                : Messages.get("cli.examples.helper.ahead.inside", locale,
                        String.join(", ", inside.stream()
                                .map(each -> "`" + each.name() + "`").toList()));
    }

    /**
     * {@code souther mcp}: serves doc, api and japi over MCP stdio, and is written on its own.
     *
     * <p>Said here rather than left to the check above the dispatch, because what the check lets
     * through is a permission this command cannot honour. A token that reads as a short option
     * another command owns is passed on as an operand — a file may be named {@code -d}, and the
     * command that has no {@code -d} reads it as one — and that is sound wherever there is an
     * operand for it to be. There is none here. This command was handed its arguments and read none
     * of them, so {@code souther mcp -w} served as though nothing had been written, and so did
     * {@code souther mcp model.sou}. What a command takes no arguments at all is a fact about its
     * own grammar, which is where it is now stated.
     */
    private int mcpSubcommand(String[] args) {
        if (args.length > 0) {
            err.println(Messages.get("cli.mcp.arguments",
                    asking(null).locale(), String.join(", ", args)));
            err.println(Usage.of(CliCommand.MCP));
            return 2;
        }
        String classPath = environment.property("java.class.path");
        return McpServer.serve(environment.in(), out, environment.workingDirectory(),
                classPath == null ? "" : classPath);
    }

    /**
     * {@code souther lsp}: serves the language server over LSP stdio, and takes no arguments for
     * the reason {@code mcp} takes none.
     *
     * <p>The same server an editor launches from the shaded jar, in this process. A protocol on
     * stdio has the whole of stdout, so nothing this command line writes for a reader may be
     * written under it, and the refusal above goes to stderr like every other one.
     */
    private int lspSubcommand(String[] args) {
        if (args.length > 0) {
            err.println(Messages.get("cli.lsp.arguments",
                    asking(null).locale(), String.join(", ", args)));
            err.println(Usage.of(CliCommand.LSP));
            return 2;
        }
        return LspServer.serve(environment.in(), out, environment.evaluationPolicy());
    }

    /**
     * {@code souther tooling}: the tooling metadata this jar carries, on stdout as it is written
     * there.
     *
     * <p>Printed, not built. The file is what a client reads out of the jar when it cannot start
     * this, and a command that assembled its own answer would be a second statement of it that could
     * say something else.
     */
    private int toolingSubcommand(String[] args) {
        if (args.length > 0) {
            err.println(Messages.get("cli.tooling.arguments",
                    asking(null).locale(), String.join(", ", args)));
            err.println(Usage.of(CliCommand.TOOLING));
            return 2;
        }
        out.print(ToolingMetadata.text());
        return 0;
    }

    /**
     * {@code souther help [<command>]}: what this command line takes, asked rather than refused.
     *
     * <p>On stdout under a zero exit code, which is the whole point of it being a command. What it
     * writes was reachable only from a failure before — no command, an unknown one, a missing
     * argument — so it went to stderr every time and the exit code said the line was wrong. An
     * author who wanted to read it had to write a line they knew this compiler would refuse, and a
     * reader piping the answer anywhere got an empty pipe.
     */
    private int helpSubcommand(String[] args) {
        Locale locale = asking(null).locale();
        if (args.length == 0) {
            out.println(Usage.all());
            return 0;
        }
        if (args.length > 1) {
            err.println(Messages.get("cli.help.arguments", locale,
                    String.join(", ", args)));
            err.println(Usage.of(CliCommand.HELP));
            return 2;
        }
        CliCommand about = helpTarget(args);
        if (about == null) {
            // Not answered with the listing as though nothing had been asked: a word that is no
            // command of this compiler's is a thing its author believes exists, and being shown
            // every command without being told that is not one of them leaves them looking for it.
            err.println(Messages.get("cli.help.command", locale, args[0]));
            err.println(Usage.all());
            return 2;
        }
        out.println(Usage.of(about));
        return 0;
    }

    /**
     * The command {@code souther help} was asked about, or null where its argument names none.
     *
     * <p>Of a line that names one: the argument is a command name, and a line that wrote no name or
     * wrote two has not named a command to answer about. Which of those it is stays with the
     * command that has to say so.
     */
    static CliCommand helpTarget(String[] args) {
        return args.length == 1 ? CliCommand.named(args[0]) : null;
    }

    /**
     * {@code souther version}: which Souther this is.
     *
     * <p>On stdout under a zero exit code, like {@code help} and for the same reason: it is what was
     * asked for. A reader who installed this from a package manager, or who is looking at the
     * {@code current} link a Windows distribution leaves beside its version-named directories, has
     * nothing else to ask.
     */
    private int versionSubcommand(String[] args) {
        if (args.length > 0) {
            err.println(Messages.get("cli.version.arguments",
                    asking(null).locale(), String.join(", ", args)));
            err.println(Usage.of(CliCommand.VERSION));
            return 2;
        }
        out.println(version());
        return 0;
    }

    /**
     * The line that says which Souther this is.
     *
     * <p>Read from the jar's manifest, which Maven fills from the root pom, so the version is
     * written in one place and this is a reading of it rather than a second statement. Running from
     * class files there is no manifest, and {@code unreleased} is a true answer about a build tree.
     */
    static String version() {
        return "souther " + ModuleMetadata.compilerVersion();
    }

    /**
     * What {@code --adequacy} names, or null where it names none.
     *
     * <p>A level and nothing else: how much of the model to measure. What a build refuses over is
     * not one of these words, because it is not a caller's to pick — every obligation the account
     * derives is a row the model asks for, and a criterion a caller selects is a budget rather than
     * a criterion. What a build does about a gap it was told about is {@code --warnings}.
     */
    private static Adequacy.Asked adequacyAsked(String written) {
        return Adequacy.Level.spelled(written).map(Adequacy.Asked::warningsAt).orElse(null);
    }

    /**
     * {@code souther fmt <file.sou>... [-w] [--check]}: rewrites each file into its canonical form
     * (see {@link Formatter}). With no flag the formatted source is printed to stdout; {@code -w}
     * writes it back over the file, whole ({@link WholeFile}); {@code --check} writes no file and exits 1 if any file is not already
     * formatted, printing each one's difference from its canonical form. A file with a syntax error
     * is reported and left untouched.
     *
     * <p>The difference is printed as the file is judged rather than gathered for the end. The
     * canonical form is what the verdict is taken against, so a gate that answered with the file's
     * name alone had computed the whole of what the reader needed and dropped it — leaving them to
     * write the file over with {@code -w} against a copy, or run the formatter again into a scratch
     * file, to be told what the gate already knew.
     */
    private int fmtSubcommand(String[] args) {
        // Through the CLI's one resolution rather than beside it: a syntax error is the one thing
        // `fmt` says to a reader, and the language it says it in is the same policy as everywhere
        // else this command answers in.
        Locale locale = new RenderOptions().locale();
        boolean write = false;
        boolean check = false;
        List<Path> files = new ArrayList<>();
        for (String a : args) {
            switch (a) {
                case "-w", "--write" -> write = true;
                case "--check" -> check = true;
                default -> files.add(environment.path(a));
            }
        }
        if (files.isEmpty()) {
            err.println("fmt takes at least one .sou file");
            err.println(Usage.of(CliCommand.FMT));
            return 2;
        }
        if (!write && !check && files.size() > 1) {
            // Concatenating several files to stdout gives an unattributable blob; make the intent explicit.
            err.println("formatting multiple files needs `-w` (write in place) or `--check`");
            return 2;
        }
        boolean unformatted = false;
        boolean failed = false;
        for (Path file : files) {
            String source;
            try {
                source = Files.readString(file);
            } catch (IOException e) {
                err.println("io error: " + file + ": " + Why.of(e));
                failed = true;
                continue;
            }
            String formatted;
            try {
                CstParser.Result parsed = CstParser.parse(source);
                if (!parsed.errors().isEmpty()) {
                    CstError<?> first = parsed.errors().get(0);
                    err.println(file + ": syntax error: "
                            + Messages.render(first.said(), locale));
                    failed = true;
                    continue;   // the formatter assumes a clean parse; leave a broken file untouched
                }
                formatted = Formatter.format(parsed.root());
            } catch (CompileException e) {
                // One file this command cannot read must cost that file, not the run and not the
                // author's screen. Reading is a walk down the source and a walk down the tree it
                // made, and either can find a limit; a `fmt` that answered those with a stack trace
                // told the author about the compiler rather than about their file.
                err.println(file + ": " + e.getMessage());
                failed = true;
                continue;
            } catch (RuntimeException e) {
                err.println(file + ": " + internalFailure(e));
                failed = true;
                continue;
            }
            if (check) {
                if (!formatted.equals(source)) {
                    unformatted = true;
                    // Here, where both texts are still in hand. Nothing is kept for the end: what the
                    // run has to remember about a file it has judged is that one of them differed.
                    //
                    // What is printed is the decisions and not the diff. A diff says which lines
                    // are not the canonical form's; a reader who wants to write the canonical form
                    // by hand needs to know which rule each of them answers to.
                    Deviations.Report report;
                    try {
                        report = Deviations.of(source);
                    } catch (RuntimeException e) {
                        // A rule that could not answer says so and is left out of the report. This
                        // is anything else: a defect, and one this file is told about rather than
                        // being judged as though the rules had been asked.
                        err.println(file + ": " + internalFailure(e));
                        out.print(UnifiedDiff.of(file.toString(), file + " (formatted)",
                                source, formatted));
                        failed = true;
                        continue;
                    }
                    for (Deviations.Deviation d : report.deviations()) {
                        out.println(file + ":" + d.line() + ":" + d.column() + ": "
                                + d.rule());
                        out.println("    the canonical form: " + d.canonical()
                                + "; this source: " + d.source());
                    }
                    if (!report.whole()) {
                        // Said rather than left out, and shown. A list that named what it can and
                        // stopped reads as a file with these deviations and no others, and a
                        // reader still has to see the rest of what differs.
                        out.println(file + ": and more that no rule accounts for yet:");
                        out.print(UnifiedDiff.of(file.toString(), file + " (formatted)",
                                source, formatted));
                    }
                }
            } else if (write) {
                if (!formatted.equals(source)) {
                    // Whole or not at all: the file is the author's source, and one cut short
                    // part way through writing it is a source they no longer have. Where the name
                    // is a link, the file it leads to is the one written, as the author edits it
                    // (WholeFile writes through a link).
                    try {
                        WholeFile.replace(file,
                                formatted.getBytes(StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        err.println("io error: " + file + ": " + Why.of(e));
                        failed = true;
                    }
                }
            } else {
                out.print(formatted);
            }
        }
        return failed || unformatted ? 1 : 0;
    }

    /** {@code souther run <file.sou> [-cp <path>] [--behavior <name>] [--input <json>]}: compiles the
     * file in memory against the modules on the path and drives one behavior, printing its output as
     * JSON (see {@link Runner}). */
    private int runSubcommand(String[] rawArgs) {
        RenderOptions render = new RenderOptions();
        String[] args = render.extract(rawArgs);
        if (args == null) {
            return 2;
        }
        Runner.Invocation invocation;
        CompilationSources read;
        try {
            invocation = Runner.parse(args, environment);
            read = invocation.sources();
        } catch (Runner.RunException e) {
            // Raised before anything is compiled, so there is nothing to report beside it.
            err.println(e.localized(render.locale()));
            return e.exitCode;
        }
        SourceContextResolver contexts = read.contexts();
        List<Located> warnings = new ArrayList<>();
        try {
            String output = Runner.run(invocation, read, warnings, environment.compileTerms());
            // The warnings go to stderr and the behavior's output to stdout, so a caller piping the
            // result reads JSON and nothing else.
            report(warnings, contexts, render);
            out.println(output);
            return 0;
        } catch (Runner.RunException e) {
            // The compile finished before the run began, so these warnings are the whole set — and a
            // run that aborted on an invariant is where a warning that the construction was unproven
            // is worth most.
            report(warnings, contexts, render);
            err.println(e.localized(render.locale()));
            return e.exitCode;
        } catch (CompileException e) {
            reportCompileError(e, contexts, render);
            sayHowRunReachesAModule(e, render);
            return 1;
        }
    }

    /**
     * Says how {@code run} is given a module to resolve against, where that is what the reader is
     * missing.
     *
     * <p>Beside the diagnostic and not inside it. E1504 states what the compile observed — that the
     * module is in neither the sources nor the path — and that is true of every compile, however it
     * was started. Which option widens the path is a fact about this command line, so a diagnostic
     * carrying it would be the compiler holding the command line's knowledge, and would be carried by
     * every other caller of the same compile.
     *
     * <p>Once per run rather than per diagnostic. An error carrying several is what a pass reporting
     * each of its independent failures produces, and however many of them went unresolved there is
     * one thing to do about it. And it says what the option is for rather than that it would fix this
     * import — a misspelled module name is the same E1504, and a line promising that a class path
     * resolves it would send that author to build something they do not need.
     *
     * <p>Not under {@code --format json}, for the reason {@link #refused} is not: a reader taking one
     * object per line cannot tell a sentence among them from output it should have understood. A
     * remediation JSON carries is a field of the diagnostic schema, which is a thing to design rather
     * than a line to print.
     */
    private void sayHowRunReachesAModule(CompileException e, RenderOptions render) {
        if (render.json()) {
            return;
        }
        for (Diagnostic d : e.diagnostics()) {
            if (DiagnosticCode.E1504.name().equals(d.code())) {
                Locale locale = render.locale();
                err.println(Messages.get("diag.hint.label", locale) + " "
                        + Messages.get("cli.run.classpath", locale));
                return;
            }
        }
    }

    /** Renders a compile error: an Elm-style snippet (or JSON) in the chosen locale, or the legacy
     * one-line form when the error is not yet structured. An error that carries several diagnostics
     * — every failing {@code example} row — prints each, so none of the reasons is lost. */
    private void reportCompileError(CompileException e, SourceContextResolver contexts,
                                    RenderOptions render) {
        if (e.diagnostic() == null) {
            err.println(e.getMessage());
            return;
        }
        report(e.locatedDiagnostics(), contexts, render);
    }

    /**
     * Says that the warnings just printed are what stopped this build, and answers with the exit code
     * for it.
     *
     * <p>Not under {@code --format json}. What that format writes is one object per diagnostic with
     * nothing around them, so a reader takes the output a line at a time; a sentence among them is a
     * line that parses as nothing, and a reader given it cannot tell that from output it should have
     * understood. There the exit code is what says it, which is what a tool reads anyway.
     */
    private int refused(RenderOptions render) {
        if (!render.json()) {
            err.println(Messages.get("cli.warnings.refused", render.locale()));
        }
        return 1;
    }

    /**
     * Prints each diagnostic to stderr as the chosen renderer renders it, quoting the file it
     * belongs to. Errors and warnings take the same path; only where they come from differs.
     *
     * <p>Handed the contexts of the sources that were compiled, and never a way to read them again: a
     * diagnostic's position is a position in the text the compile read, and a file read a second
     * time may no longer be that text.
     */
    private void report(List<Located> located, SourceContextResolver contexts,
                        RenderOptions render) {
        Locale locale = render.locale();
        DiagnosticRenderer renderer = render.json()
                ? new JsonRenderer() : new HumanRenderer(render.useColor());
        for (String line : DiagnosticRenderer.renderAll(located, contexts, renderer, locale)) {
            err.println(line);
        }
    }

    /**
     * The rendering flags of a line that wrote {@code --lang} and nothing else, for the refusal
     * raised before any subcommand has parsed its arguments.
     *
     * <p>Through {@link RenderOptions} rather than resolving beside it. A usage error is one of the
     * answers this command line gives, and which language it is written in is that class's
     * question — asking it twice is two policies that happen to agree.
     */
    private RenderOptions asking(String lang) {
        RenderOptions options = new RenderOptions();
        options.lang = lang;
        return options;
    }

    /**
     * The language what is said once the command has answered is said in: the one the command
     * answered in, and where it said nothing in any, the one a line naming none answers in. Through
     * {@link RenderOptions} either way, which is the one place this command line picks a language.
     */
    private Locale answeredIn() {
        return answeredIn != null ? answeredIn : asking(null).locale();
    }

    /**
     * Rendering flags shared by both subcommands, and the extraction that strips them out.
     *
     * <p>Which of them a run has a reader for is decided here and not in {@link CliOption}. What that
     * table states is which options may appear beside which — an option's owner, the option it needs,
     * the option it excludes — and each of those holds of the tokens as written, before anything is
     * made of them. That {@code --color} goes unread under {@code --format json} holds of what the
     * values mean: it is the JSON renderer, chosen by one option's value, that is not a reader of the
     * other. Written as a row in that table it would read as a fact about the two options being
     * written together, which is not the fact — the same two options under {@code --format human} are
     * the line that was meant.
     *
     * <p>What values each of them has is decided here for the same reason, and was decided nowhere
     * at all: these three arrived as strings and were matched where they were read, so a value none
     * of the arms matched fell to the default and the run went on under the value that was in force
     * anyway. {@code --format jsn} rendered a snippet and answered a caller asking for JSON with the
     * exit code the JSON run gives. Each command's own options already refuse a value they do not
     * have — {@code --warnings}, {@code --adequacy} — and these are the ones that did not.
     */
    private final class RenderOptions {

        /** The values {@code --format} has, in the order the usage text writes them. */
        private static final List<String> FORMATS = List.of("human", "json");

        /** The values {@code --color} has, in the order the usage text writes them. */
        private static final List<String> COLORS = List.of("auto", "always", "never");

        private String format = "human";
        private String lang = null;
        private String color = "auto";

        /**
         * How the line wrote {@code --color}, or null where it did not write it.
         *
         * <p>Beside the value rather than read back out of it. The value a line writes and the value
         * in force where nobody wrote one are the same string — {@code auto} is the default — and
         * they are not the same statement: one line has asked for a colour policy and the other has
         * not. Recovering that from the value is the loss this class had, one option along.
         */
        private String colorAsWritten = null;

        boolean json() {
            return "json".equals(format);
        }

        /**
         * What named the language for this invocation: the option where the line wrote it, and
         * {@code SOUTHER_LANG} in the run's environment where the line did not.
         *
         * <p>Whether the option was written is what this class has and the value alone does not.
         * {@code lang} is null until {@code --lang} is read, so a blank value is a line writing one
         * where a language goes rather than a line leaving the option out — and the environment is
         * outranked by it either way. Reading the two alike is what sent {@code --lang ''} to the
         * shell to be answered in a language the line did not ask for.
         */
        private Messages.Named named() {
            return lang != null ? new Messages.Named(lang, false)
                    : Messages.namedLanguage(null,
                            environment.variable(Messages.ENVIRONMENT_VARIABLE));
        }

        /**
         * The language this invocation answers in: the {@code --lang} value if one was written,
         * then {@code SOUTHER_LANG}, then the default.
         *
         * <p>The CLI's policy, in the CLI, and asked here by everything that prints. A place that
         * resolves for itself is a second answer that happens to agree, with nothing saying it has
         * to.
         */
        Locale locale() {
            Locale locale = Messages.resolveLocale(named());
            answeredIn = locale;
            return locale;
        }

        boolean useColor() {
            return switch (color) {
                case "always" -> true;
                case "never" -> false;
                default -> environment.terminal() && environment.variable("NO_COLOR") == null;
            };
        }

        /**
         * The arguments with these flags taken out, or null where what they say refuses the line —
         * said here, so that a command that has one of these has the refusal too.
         *
         * <p>Each of them has its value where this reads one: an option written without one is
         * refused before any command is run, against the same table this walk agrees with.
         */
        String[] extract(String[] args) {
            List<String> kept = new ArrayList<>();
            for (int i = 0; i < args.length; i++) {
                String option = args[i];
                switch (option) {
                    case "--format" -> format = args[++i];
                    case "--lang" -> lang = args[++i];
                    case "--color" -> {
                        colorAsWritten = option;
                        color = args[++i];
                    }
                    default -> kept.add(option);
                }
            }
            String refusal = refusal();
            if (refusal != null) {
                err.println(refusal);
                return null;
            }
            return kept.toArray(new String[0]);
        }

        /**
         * Why these flags refuse the line, or null where they do not.
         *
         * <p>Asked after the whole walk rather than where each value is read, so that a refusal is
         * written in the language the line asked for wherever on it {@code --lang} was written.
         *
         * <p>What the value is before what it is read with. An option given a value it does not have
         * is told that first: {@code --format jsn --color always} is a line whose author wrote a
         * format this compiler has no such thing as, and answering it with what {@code --color} goes
         * unread under would be answering a question about a line they did not write.
         *
         * <p>And the language before either, being the one every other answer would be written in.
         * This refusal is written in whatever the tag it refuses resolves to and never in the
         * language the line outranked: {@code ja_JP.UTF-8} is answered in Japanese, and a tag with
         * nothing readable in front of it in the default — including a blank one, where reaching for
         * the environment would be the fallback this refusal exists to stop.
         */
        private String refusal() {
            Messages.Named named = named();
            if (named != null && !Messages.namesALanguage(named.tag())) {
                return Messages.get(named.fromEnvironment() ? "cli.lang.environment" : "cli.lang.tag",
                        locale(), named.tag());
            }
            if (!FORMATS.contains(format)) {
                return outsideItsValues("--format", format, FORMATS);
            }
            if (!COLORS.contains(color)) {
                return outsideItsValues("--color", color, COLORS);
            }
            if (json() && colorAsWritten != null) {
                return Messages.get("cli.option.unread", locale(),
                        colorAsWritten, "--format json");
            }
            return null;
        }

        /**
         * That the option has no such value, and which ones it has.
         *
         * <p>The values listed rather than described. What a reader does next is write one of them,
         * and a sentence about what the option means is not one of them.
         */
        private String outsideItsValues(String option, String written, List<String> values) {
            return Messages.get("cli.option.values", locale(),
                    option, String.join(", ", values), written);
        }
    }

    /**
     * Compiles the given source files together — a single file, or several linked through their
     * imports (spec §modules) — and writes each generated class under {@code outDir}. Returns the paths
     * written, in order.
     *
     * <p>This is the {@code compile} subcommand's own wiring, not a way to embed the compiler: it
     * hands its warnings to the caller to render rather than reporting them. Compiling from Java
     * goes through {@link Compiler} or the annotation processor, both of which say what they found.
     */
    static List<Path> compileToDir(List<Path> sources, Path outDir) throws IOException {
        return compileToDir(sources, outDir, List.of());
    }

    /**
     * As {@link #compileToDir(List, Path)}, resolving an import that names no module among
     * {@code sources} against the compiled modules on {@code classPath} — the directories and jars
     * of the projects this one depends on.
     */
    static List<Path> compileToDir(List<Path> sources, Path outDir, List<Path> classPath)
            throws IOException {
        return compileToDir(sources, outDir, classPath, new ArrayList<>());
    }

    /** As {@link #compileToDir(List, Path, List)}, collecting the compile's warnings into
     *  {@code warningsOut} for the caller to render — the CLI does, with the flags it was given. */
    static List<Path> compileToDir(List<Path> sources, Path outDir, List<Path> classPath,
                                   List<Located> warningsOut) throws IOException {
        return compileToDir(sources, outDir, classPath, warningsOut, Adequacy.Asked.NOTHING);
    }

    /** As above, warning about what the model's {@code example}s do not cover, at the level the
     * caller asked for. Off leaves the compile exactly as it was.
     *
     * <p>On the terms this process asks for: these are for a caller that holds no run, and a run
     * compiles on its environment's terms. */
    static List<Path> compileToDir(List<Path> sources, Path outDir, List<Path> classPath,
                                   List<Located> warningsOut, Adequacy.Asked measure)
            throws IOException {
        Read read = readOwned(sources);
        WrittenClasses into = writtenInto(outDir, read.owners());
        return writeClasses(compiled(read.sources(), classPathOf(classPath, into), warningsOut,
                measure, CompileTerms.ofThisProcess()), read.owners(), into).written();
    }

    /**
     * The compile of the sources, with its warnings collected into {@code warningsOut}, on
     * {@code terms}.
     *
     * <p>Held apart from writing its classes because a command may read the warnings before deciding
     * whether this build is one it accepts, and a build it does not accept writes nothing: the exit
     * code says the classes are not the output of an accepted compile, and a directory holding them
     * anyway is what a later step would read as if they were.
     */
    private static Compilation compiled(CompilationSources sources, ModulePath path,
                                        List<Located> warningsOut, Adequacy.Asked measure,
                                        CompileTerms terms) {
        List<Located> compileWarnings = new ArrayList<>();
        Compilation compilation = Compiler.compiled(sources, path, compileWarnings, measure, terms);
        warningsOut.addAll(compileWarnings);
        return compilation;
    }

    /**
     * The files, read, in the order the compile identifies them by. A file that cannot be read is
     * named in what is thrown, since what the platform throws for one often does not name it.
     */
    static CompilationSources read(List<Path> sources) throws IOException {
        return readOwned(sources).sources();
    }

    /**
     * As {@link #read}, with the owner each source's classes are recorded under, in the same order.
     *
     * <p>Each text is read from the file its owner names, resolved as it is read, so the classes are
     * recorded under the file they were compiled from and not one a link names by the time they are
     * written. It is shown under the name the line gave.
     */
    static Read readOwned(List<Path> sources) throws IOException {
        List<SourceFile> files = new ArrayList<>();
        List<String> owners = new ArrayList<>();
        for (Path source : sources) {
            Path file;
            String text;
            try {
                file = WrittenClasses.sourceFileOf(source);
                text = Files.readString(file);
            } catch (IOException e) {
                throw new IOException(source + ": " + Why.of(e), e);
            }
            owners.add(WrittenClasses.ownerOf(file));
            files.add(new SourceFile(source.toString(), text));
        }
        return new Read(CompilationSources.files(files), owners);
    }

    /** Sources read, and the owner of each, in the order the compile identifies them by. */
    record Read(CompilationSources sources, List<String> owners) {}

    /**
     * Writes each class of {@code compilation} into the directory {@code into} read, and takes back
     * what an earlier compile of one of these sources wrote there and this one does not.
     *
     * <p>All of them are written before any replaces the class file there
     * ({@link ConfinedTree#writeAll}), so a class that cannot be written leaves every class file as
     * it was, rather than holding this compile's classes beside the last one's.
     *
     * <p>What is taken back is named by {@link #RECORD} in the directory, under the source that wrote
     * it: a source not on this line keeps what it wrote, so compiling one file and then another into
     * one directory leaves both. What the record does not name is not this compile's to know — the
     * directory is the one the line named, the one the command is run in where it named none, and it
     * is where javac writes as well — so a directory written before there was a record keeps what it
     * holds ({@link WrittenClasses}). A class that is to be taken back and cannot be is thrown: the
     * directory does not hold what this compile owns.
     *
     * @param owners the owner of each source, as {@link #readOwned} read them
     */
    static Outcome writeClasses(Compilation compilation, List<String> owners, WrittenClasses into)
            throws IOException {
        return into.write(compilation.classesByOwner(owners));
    }

    /**
     * What compiles of {@code owners} wrote into {@code outDir}, read before this one compiles: what
     * it replaces there, and so leaves out of the class path it reads.
     */
    static WrittenClasses writtenInto(Path outDir, List<String> owners) throws IOException {
        ConfinedTree tree = ConfinedTree.at(outDir);
        return WrittenClasses.at(tree, tree, RECORD, Scope.owners(Set.copyOf(owners)));
    }

    /**
     * The modules a compile into a directory resolves its imports against: {@code classPath}, with
     * what that compile replaces in the directory left out. A module another source wrote there is
     * still on it; one this compile is about to take back is not, so the compile cannot accept an
     * import of it and then delete it.
     */
    static ModulePath classPathOf(List<Path> classPath, WrittenClasses into) {
        return classPath.isEmpty() ? ModulePath.EMPTY
                : ModulePath.ofClassPath(classPath, into.withheldFromTheClassPath());
    }

    /** What a compile into a directory keeps there of what it wrote. */
    static final String RECORD = ".souther-generated";
}
