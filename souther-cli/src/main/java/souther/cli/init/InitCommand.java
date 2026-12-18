package souther.cli.init;

import souther.compiler.command.Environment;
import souther.cli.ProjectVersion;
import souther.compiler.command.Why;
import souther.compiler.Reserved;
import souther.compiler.diag.Messages;
import souther.compiler.io.NameOnEveryDisk;
import souther.compiler.io.Place;
import souther.compiler.io.WholeFile;
import souther.compiler.io.WholeFile.Beside;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.text.DisplayColumns;
import souther.compiler.meta.ModuleMetadata;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code souther init}: starts a project, or adds Souther to one that exists.
 *
 * <p>What it decides is settled before anything is written. Where the project goes, what it is
 * called, which build runs it and how much of a model it starts with are read off the line and off
 * the directory, and only then is a file created — so what this reports and what it wrote are one
 * answer rather than two walks that agree.
 *
 * <p>A build file that is there is edited before anything else is written, its text kept beside it
 * before that. Whether either can be done is found out only by doing it — a file system that makes
 * no second name, a file this run cannot give its own access to — and where one cannot, nothing has
 * been written. What fails after it, a file of the layout that cannot be written, leaves the build
 * edited with its previous text beside it, and the files written up to there.
 *
 * <p>Nothing already there is overwritten, and what was left alone is reported. Re-running is how a
 * half-finished project is finished, and a command that silently wrote over a model somebody had
 * begun would make the second run the expensive one.
 *
 * <p>Never interactive. The binary this command belongs to answers questions so that neither a
 * person nor a coding agent has to hunt through a workspace, and a prompt is a question only one of
 * those two can answer.
 */
public final class InitCommand {

    private InitCommand() {}

    /** Run in the directory, with the streams and the variables that {@code environment} gives. */
    public static int run(String[] args, Locale locale, Environment environment) {
        return run(args, locale, environment.out(), environment.err(),
                environment.workingDirectory(), ModuleMetadata.releasedVersion(),
                environment.variables());
    }

    /**
     * As above, from a directory, a version and environment variables the caller states. A
     * command this looks for, or starts, is found on the {@code PATH} among {@code variables}, and
     * one it starts is given {@code variables} as its environment; with no {@code PATH} no command
     * is found.
     *
     * <p>All three are the run's own facts rather than the process's, so that a test drives this
     * command the way a shell does: in a directory of its own, and as a release that has a version.
     * A compiler running from class files has no manifest and no version to write into a build file,
     * which is a refusal here and not a placeholder somebody has to find later.
     *
     * <p>A relative path, the directory on the line or an entry of the {@code PATH}, is read from
     * {@code here} as {@link Environment#path} reads one, so a run in a directory other than the
     * JVM's writes where it was told.
     */
    static int run(String[] args, Locale locale, PrintStream out, PrintStream err, Path here,
                   String souther, Map<String, String> variables) {
        return run(args, locale, out, err, here, souther, variables, Backups::preserve);
    }

    /**
     * As above, keeping the text a build file had before it is edited by {@code keeping}: beside
     * it ({@link Backups#preserve}), or, for a test, by whatever it is asked to hold this command
     * to — that a build file it cannot keep the text of is not edited, on any file system.
     */
    static int run(String[] args, Locale locale, PrintStream out, PrintStream err, Path here,
                   String souther, Map<String, String> variables, Backups.Keeping keeping) {
        String coordinateAsWritten = null;
        Path directory = null;
        String buildAsWritten = null;
        String modelAsWritten = null;
        String moduleAsWritten = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-d", "--dir" -> directory = here.resolve(args[++i]);
                case "--build" -> buildAsWritten = args[++i];
                case "--model" -> modelAsWritten = args[++i];
                case "--module" -> moduleAsWritten = args[++i];
                default -> {
                    if (coordinateAsWritten != null) {
                        return refuse(err, locale, "cli.init.arguments",
                                coordinateAsWritten + ", " + args[i]);
                    }
                    coordinateAsWritten = args[i];
                }
            }
        }

        BuildSystem asked = buildAsWritten == null ? null : BuildSystem.written(buildAsWritten);
        if (buildAsWritten != null && asked == null) {
            return refuse(err, locale, "cli.option.values", "--build",
                    String.join(", ", BuildSystem.spellings()), buildAsWritten);
        }
        Model level = modelAsWritten == null ? null : Model.written(modelAsWritten);
        if (modelAsWritten != null && level == null) {
            return refuse(err, locale, "cli.option.values", "--model",
                    String.join(", ", Model.spellings()), modelAsWritten);
        }
        if (souther == null) {
            return refuse(err, locale, "cli.init.version");
        }

        Path at = directory != null ? directory : here;
        List<BuildSystem> found = Files.isDirectory(at) ? BuildSystem.everyIn(at) : List.of();
        if (found.size() > 1) {
            return refuse(err, locale, "cli.init.build.ambiguous",
                    found.get(0).fileIn(at).getFileName(), found.get(1).fileIn(at).getFileName());
        }
        BuildSystem existing = found.isEmpty() ? null : found.get(0);
        List<Line> report = new ArrayList<>();
        Coordinate coordinate;
        Path target;
        // The directory this command names and makes, where it names one: the artifactId's, which
        // is a name it derived. A directory given with --dir, or the one this runs in, is the
        // author's.
        String made = null;
        if (existing != null) {
            // A build that is already there decides three of the four: which build runs this, what
            // the project is called, and that what is being added is a model rather than a project.
            if (asked != null) {
                return refuse(err, locale, "cli.init.build.decided", existing.spelling());
            }
            if (coordinateAsWritten != null) {
                return refuse(err, locale, "cli.init.coordinate.declared", coordinateAsWritten);
            }
            // Before a single file is written. A build file this cannot follow is one the
            // declaration would land outside of, and the author would be restoring their own file
            // from the copy beside it — told by a command that reported success. Asked before the
            // coordinate, which is read out of the same file: one this cannot read has no
            // coordinate to read, and that is not the reason to give.
            String unreadable;
            try {
                unreadable = cannotBeAddedTo(existing, at);
            } catch (IOException e) {
                return ioFailure(err, locale, e);
            }
            if (unreadable != null) {
                return refuse(err, locale, unreadable, display(here, existing.fileIn(at)),
                        souther);
            }
            try {
                coordinate = coordinateOf(existing, at);
            } catch (IOException e) {
                return ioFailure(err, locale, e);
            }
            if (coordinate == null) {
                return refuse(err, locale, "cli.init.coordinate.unreadable",
                        display(here, existing.fileIn(at)), Coordinate.FORM);
            }
            target = at;
            if (level == null) {
                level = Model.NONE;
            }
            report.add(new Line(Did.DETECTED, existing.spelling() + " ("
                    + existing.fileIn(at).getFileName() + ")"));
            report.add(new Line(Did.READ, coordinate.toString()));
        } else if (asked == BuildSystem.NONE) {
            // No build, so nothing has a coordinate to name and the project goes where the line is
            // run: the directory is the project, as it is where a build is added to.
            if (coordinateAsWritten != null) {
                return refuse(err, locale, "cli.init.coordinate.unused", coordinateAsWritten);
            }
            coordinate = null;
            target = directory != null ? directory : here;
            if (level == null) {
                level = Model.FULL;
            }
        } else {
            if (coordinateAsWritten == null) {
                return refuse(err, locale, "cli.init.coordinate.required", Coordinate.FORM);
            }
            coordinate = Coordinate.written(coordinateAsWritten);
            if (coordinate == null) {
                return refuse(err, locale, "cli.init.coordinate.form", coordinateAsWritten,
                        Coordinate.FORM);
            }
            if (directory == null) {
                made = coordinate.artifactId();
            }
            target = directory != null ? directory : here.resolve(coordinate.artifactId());
            if (asked == null) {
                asked = BuildSystem.MAVEN;
            }
            if (level == null) {
                level = Model.FULL;
            }
        }

        String module;
        try {
            module = moduleAsWritten != null ? moduleAsWritten
                    : coordinate != null ? coordinate.moduleName() : moduleOfDirectory(target);
        } catch (IOException e) {
            return ioFailure(err, locale, e);
        }
        if (module == null) {
            return coordinate != null
                    ? refuse(err, locale, "cli.init.module.underivable", coordinate.toString())
                    : refuse(err, locale, "cli.init.module.directory", display(here, target));
        }
        if (!Coordinate.isAModuleName(module)) {
            return refuse(err, locale, "cli.init.module.name", module);
        }
        if (Reserved.isNamespace(module)) {
            return refuse(err, locale, "cli.init.module.reserved", module);
        }

        Project project = new Project(coordinate, module, level,
                existing != null ? existing : asked, souther);
        List<Templates.File> files = filesOf(project, existing == null);
        List<String> unkept = unkept(made, files, module);
        if (!unkept.isEmpty()) {
            return refuse(err, locale, "cli.init.disk", String.join(", ", unkept));
        }
        try {
            // The build that is there first: what editing it needs — its text kept, the file
            // written over with its own access — is known only by doing it, and where it cannot be
            // done nothing else has been written yet.
            if (existing != null) {
                report.add(edit(existing, at, project, here, keeping));
            }
            for (Templates.File file : files) {
                Line line = write(target.resolve(file.path()), file.content(), here);
                List<Note> notes = notesUnder(file.path(), project, module);
                report.add(notes.isEmpty() ? line
                        : new Line(line.verb(), line.subject(), notes));
            }
        } catch (IOException e) {
            say(out, report, locale);
            return ioFailure(err, locale, e);
        }
        say(out, report, locale);
        out.println();
        next(out, project, target, here, locale, existing == null, variables);
        return 0;
    }

    /**
     * Every name this command derived that would reach a disk and that Windows keeps no file or
     * directory of ({@link NameOnEveryDisk}), as it would be written: the directory it makes
     * ({@code made}, or null where it makes none), each file it writes, and the package the
     * module's classes are compiled into ({@link SoutherJvmAbi#packageOf}), which is a directory
     * every compile of the project writes. Asked of all of them before anything is written, so a
     * project is made whole or not at all, and never one its own compile refuses.
     */
    private static List<String> unkept(String made, List<Templates.File> files, String module) {
        List<String> unkept = new ArrayList<>();
        if (made != null && !NameOnEveryDisk.takes(made)) {
            unkept.add(made + "/");
        }
        for (Templates.File file : files) {
            if (!NameOnEveryDisk.takesEachPartOf(file.path())) {
                unkept.add(file.path());
            }
        }
        String classes = SoutherJvmAbi.packageOf(module).replace('.', '/');
        if (!NameOnEveryDisk.takesEachPartOf(classes)) {
            unkept.add(classes + "/");
        }
        return unkept;
    }

    /** Says that reading or writing a file failed, and why, and answers the code for it. */
    private static int ioFailure(PrintStream err, Locale locale, IOException e) {
        err.println(Messages.get("cli.init.io", locale, Why.of(e)));
        return 1;
    }

    /**
     * What this project starts with: the sources always, and the build's own files where the project
     * is being created.
     *
     * <p>The build file comes first because it is what a reader opens first, and what follows it is
     * what it compiles.
     */
    private static List<Templates.File> filesOf(Project project, boolean creating) {
        List<Templates.File> files = new ArrayList<>();
        if (creating) {
            switch (project.build()) {
                case MAVEN -> {
                    files.add(new Templates.File("pom.xml", Templates.pom(project)));
                    files.add(new Templates.File(".gitignore", Templates.gitignore(project)));
                }
                case GRADLE -> {
                    files.add(new Templates.File("settings.gradle.kts",
                            Templates.settingsScript(project)));
                    files.add(new Templates.File("build.gradle.kts",
                            Templates.buildScript(project)));
                    files.add(new Templates.File(".gitignore", Templates.gitignore(project)));
                }
                // The one file that says which Souther this project's direct use requires, where
                // there is no build file to say it.
                case NONE -> files.add(new Templates.File(ProjectVersion.FILE,
                        project.southerVersion() + "\n"));
            }
        }
        files.addAll(Templates.sourcesOf(project));
        return files;
    }

    /**
     * What is worth saying under a file this command just wrote.
     *
     * <p>The module name, under the file whose header it is. It is the one name here that was
     * derived rather than written down by the author, and it is also the Java package their own
     * code imports from, so it is said where they can see it. Everything else these files say, they
     * say themselves.
     */
    private static List<Note> notesUnder(String path, Project project, String module) {
        return path.equals(Templates.modelPathOf(project))
                ? List.of(new Note("cli.init.module", module))
                : List.of();
    }

    /**
     * Why the build file here is not one a declaration can be put into, or null where it is.
     *
     * <p>Three ways of not being one, and they are different things to say. A pom whose tags do not
     * match is a document this cannot walk down. A Gradle script that names the plugin outside its
     * {@code plugins} block, or asks for it with {@code apply false}, is a script whose author has
     * already said something about the plugin that this command does not read as applying it —
     * and adding a second request is what Gradle refuses outright. And a script that applies the
     * plugin and says no {@code southerVersion} is one whose version this command can neither see
     * nor safely write ({@link GradleBuild.Applied#UNTOLD}).
     */
    private static String cannotBeAddedTo(BuildSystem build, Path at) throws IOException {
        Path file = build.fileIn(at);
        String text = read(file);
        if (build == BuildSystem.MAVEN) {
            return MavenBuild.canBeAddedTo(text) ? null : "cli.init.pom.unreadable";
        }
        return switch (GradleBuild.appliedIn(text,
                GradleBuild.isKotlin(file.getFileName().toString()))) {
            case UNREAD -> "cli.init.gradle.unreadable";
            case SOMEWHERE_ELSE -> "cli.init.gradle.elsewhere";
            case UNTOLD -> "cli.init.gradle.unversioned";
            case ALREADY, NOT_YET -> null;
        };
    }

    /**
     * The module name the directory's own name derives, or null where it derives none. Its own name
     * is the name of the place it reaches ({@link Place}): the directory the project is written
     * into, whichever link or {@code ..} the line reached it by.
     */
    private static String moduleOfDirectory(Path directory) throws IOException {
        Path name = Place.reachedBy(directory).getFileName();
        return name == null ? null : Coordinate.moduleNameOfDirectory(name.toString());
    }

    /** What the build that is already here calls the project, or null where it does not say. */
    private static Coordinate coordinateOf(BuildSystem build, Path at) throws IOException {
        Path file = build.fileIn(at);
        String text = read(file);
        if (build == BuildSystem.MAVEN) {
            return MavenBuild.coordinateOf(text);
        }
        String group = GradleBuild.groupOf(text,
                GradleBuild.isKotlin(file.getFileName().toString()));
        if (group == null) {
            return null;
        }
        // Gradle's own rule for a project that names none: the directory it is in. Read rather
        // than guessed at — this is the name the build itself would use.
        String name = null;
        for (String settings : List.of("settings.gradle.kts", "settings.gradle")) {
            Path path = at.resolve(settings);
            if (name == null && Files.isRegularFile(path)) {
                // The first that names it, and not the last that was read. A project may hold
                // both files, and one of them saying nothing is not that project saying nothing.
                String read = read(path);
                boolean kotlin = GradleBuild.isKotlin(settings);
                if (!GradleBuild.readable(read, kotlin)) {
                    // Not a settings file naming nothing: one whose name this cannot read,
                    // which the directory's name is no answer to.
                    return null;
                }
                name = GradleBuild.rootProjectNameOf(read, kotlin);
            }
        }
        if (name == null) {
            // Gradle names it after the directory it resolves the project to, links followed.
            Path directory = Place.reachedBy(at).getFileName();
            name = directory == null ? null : directory.toString();
        }
        return name == null ? null : new Coordinate(group, name);
    }

    /**
     * Writes one file, or leaves the one that is there.
     *
     * <p>What is already written is never opened. A model somebody has begun is the reason to run
     * this command again, and reading it to decide whether it is worth keeping would be this command
     * having an opinion about their model.
     */
    private static Line write(Path file, String content, Path here) throws IOException {
        if (Files.exists(file)) {
            return new Line(Did.KEPT, display(here, file));
        }
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        place(file, content);
        return new Line(Did.CREATED, display(here, file));
    }

    /**
     * Puts {@code content} at {@code file} whole ({@link WholeFile}), and names the file in what is
     * thrown where it could not.
     *
     * <p>Whole, because what is at a name is what the next run reads as there. A file cut short by
     * a run that failed while it wrote would be kept by the next one as a model somebody had begun,
     * and a build file cut short is a build the author no longer has.
     */
    private static void place(Path file, String content) throws IOException {
        try {
            WholeFile.replace(file, content.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IOException(file + ": " + Why.of(e), e);
        }
    }

    /** What {@code file} holds, naming the file in what is thrown where it cannot be read. */
    private static String read(Path file) throws IOException {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new IOException(file + ": " + Why.of(e), e);
        }
    }

    /**
     * Puts the declaration into a build that exists, or reports that it is already there.
     *
     * <p>Whether anything was added is decided by what the text came back as, and not by asking a
     * second time. A pom declaring the plugin and not the runtime is missing one of the two, and a
     * check that answered "already declared" to it would leave a build that stops with the plugin's
     * own refusal.
     */
    private static Line edit(BuildSystem build, Path at, Project project, Path here,
                             Backups.Keeping keeping) throws IOException {
        Path file = build.fileIn(at);
        String was = read(file);
        boolean kotlin = GradleBuild.isKotlin(file.getFileName().toString());
        String now = build == BuildSystem.MAVEN
                ? MavenBuild.withSoutherDeclared(was, project.southerVersion())
                : switch (GradleBuild.appliedIn(was, kotlin)) {
                    case ALREADY -> was;
                    case NOT_YET -> GradleBuild.withThePluginApplied(was, kotlin,
                            project.southerVersion());
                    // Refused before anything was written (cannotBeAddedTo), so a script read as
                    // either here changed under this command.
                    case UNREAD, SOMEWHERE_ELSE, UNTOLD -> throw new IllegalStateException(
                            file + " was refused and is being edited");
                };
        if (now.equals(was)) {
            return new Line(Did.KEPT, display(here, file));
        }
        // The new text is written beside the build file first, which is where whether the file
        // can be written over and given its own access is settled, so a file that cannot be is
        // refused before it has a second name. Where the build file is a link, the file it leads
        // to is the one edited, as the author's editor would (WholeFile writes through a link).
        Beside written;
        try {
            written = WholeFile.beside(file, now.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IOException(file + ": " + Why.of(e), e);
        }
        Path backup;
        try (written) {
            try {
                backup = keeping.keep(file);
            } catch (IOException e) {
                throw new IOException(file + ": " + Why.of(e), e);
            }
            // The file has its second name before it is replaced, so whichever of the two a
            // failure stops at, the author's text is at one of the names. Where the move fails,
            // the name is this run's and is taken back while the build file is still the file it
            // names; where something else has been put at the build file's name meanwhile, it is
            // the only name the author's text has, and it stays.
            try {
                written.moveIntoPlace();
            } catch (IOException e) {
                try {
                    if (Files.isSameFile(backup, file)) {
                        Files.delete(backup);
                    }
                } catch (IOException left) {
                    e.addSuppressed(left);
                }
                throw new IOException(file + ": " + Why.of(e), e);
            }
        }
        return new Line(Did.EDITED, display(here, file),
                List.of(new Note("cli.init.orig", display(here, backup))));
    }

    /**
     * What to run next, which is the one thing a reader does after this command.
     *
     * <p>Which command that is follows from which of this command's two readings ran. A project this
     * command laid out starts with a model and the rows that pin it down, and the rows are checked
     * where the model is compiled — it has no test, so naming one would send the reader to a phase
     * with nothing in it. A build that was added to has whatever tests its author wrote, and a run of
     * those is what says the model now beside them compiles and breaks nothing.
     */
    private static void next(PrintStream out, Project project, Path target, Path here, Locale locale,
                             boolean creating, Map<String, String> variables) {
        String where = display(here, target);
        String cd = where.isEmpty() || where.equals(".") ? "" : "cd " + where + " && ";
        if (project.build() == BuildSystem.NONE) {
            // No target is named: which backends are installed is theirs to say and not this
            // command's, which knows none besides the JVM.
            out.println("    " + cd + "souther compile --target <target> <arguments>...");
            out.println();
            out.println("    " + Messages.get("cli.init.target", locale));
            return;
        }
        if (project.build() == BuildSystem.MAVEN) {
            out.println("    " + cd + (creating ? "mvn compile" : "mvn test"));
            return;
        }
        // A wrapper is not written here — one written at release time pins a Gradle version this
        // command has no way of revisiting — so a project that has none is told how to make one.
        boolean wrapper = Files.isRegularFile(target.resolve("gradlew"));
        String task = creating ? "classes" : "test";
        out.println("    " + cd
                + (wrapper ? "./gradlew " + task : "gradle wrapper && ./gradlew " + task));
        if (!wrapper && SearchPath.find("gradle", variables, here).isEmpty()) {
            out.println();
            out.println("    " + Messages.get("cli.init.gradle", locale));
        }
    }

    /**
     * What this command did to one thing.
     *
     * <p>Each with the key it is written under, spelt out. A key built by joining a stem to a name
     * is a key no reader of this source can find and no check over the catalog can see, which is how
     * a message comes to be defined and shown by nothing.
     */
    private enum Did {
        DETECTED("cli.init.verb.detected"),
        READ("cli.init.verb.read"),
        CREATED("cli.init.verb.created"),
        KEPT("cli.init.verb.kept"),
        EDITED("cli.init.verb.edited");

        private final String key;

        Did(String key) {
            this.key = key;
        }
    }

    /** One line of what this command did: what it did, to what, and what else is worth saying. */
    private record Line(Did verb, String subject, List<Note> notes) {

        Line(Did verb, String subject) {
            this(verb, subject, List.of());
        }
    }

    /** Something worth saying under a line, in the language the run answers in. */
    private record Note(String key, Object said) {}

    /**
     * Writes what was done, one line per file, with the verbs in a column.
     *
     * <p>Both the created and the kept files. A run that reported only what it wrote reads as though
     * the rest of the project were not there, which is exactly the question somebody re-running this
     * command is asking.
     */
    private static void say(PrintStream out, List<Line> lines, Locale locale) {
        // In columns and not in characters. `created` and `\u4f5c\u6210` are seven characters and two, and
        // four columns and four; padded by length the Japanese run puts every subject and every
        // note somewhere else than the English one does.
        int column = 0;
        for (Line line : lines) {
            column = Math.max(column, DisplayColumns.width(verb(line, locale)));
        }
        for (Line line : lines) {
            String verb = verb(line, locale);
            out.println(INDENT + DisplayColumns.padRight(verb, column + GAP) + line.subject());
            for (Note note : line.notes()) {
                out.println(INDENT + " ".repeat(column + GAP)
                        + Messages.get(note.key(), locale, note.said()));
            }
        }
    }

    /** What every line this command writes begins with. */
    private static final String INDENT = "    ";

    /** What stands between the widest verb and what is written against it. */
    private static final int GAP = 2;

    private static String verb(Line line, Locale locale) {
        return Messages.get(line.verb().key, locale);
    }

    /**
     * How a path is named in front of a reader: relative to where they ran this, where it is.
     *
     * <p>Under is on disk ({@link Place}): the directory the file is in is where the system finds
     * it, so the name shown reaches, from where they are, the file that was written. The file's own
     * name is kept, so a build file that is a link is shown by the link's name. Where it is not
     * under, or either place cannot be worked out, the path is shown as it was given, which reaches
     * it as well.
     */
    private static String display(Path here, Path file) {
        Path from;
        Path to;
        try {
            from = Place.reachedBy(here);
            Path parent = file.toAbsolutePath().getParent();
            Path name = file.getFileName();
            to = parent == null || name == null || name.toString().equals(".")
                    || name.toString().equals("..")
                    ? Place.reachedBy(file) : Place.reachedBy(parent).resolve(name);
        } catch (IOException _) {
            return file.toString();
        }
        if (to.startsWith(from)) {
            String relative = from.relativize(to).toString();
            return relative.isEmpty() ? "." : relative;
        }
        return file.toString();
    }

    private static int refuse(PrintStream err, Locale locale, String key, Object... args) {
        err.println(Messages.get(key, locale, args));
        return 2;
    }
}
