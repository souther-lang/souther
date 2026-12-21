package souther.compiler.command;

import souther.compiler.CompileTerms;
import souther.compiler.execute.EvaluationPolicy;
import souther.compiler.io.UnspellableNameException;

import java.io.Console;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.TreeMap;

/**
 * What a run of the command line is given besides its arguments: the variables and properties it
 * reads, the directory it is run in, and the streams it reads and writes.
 *
 * <p>Read from the process once, by the command line's {@code main}, and handed to everything
 * below it, a {@link TargetCommand} the line names among them. Nothing under {@code main} asks the
 * process for a variable, a property or a stream of its own accord, so a run is a function of its
 * arguments and this value: a test runs the command line in its own JVM with the variables it
 * names and streams it reads back, and two such runs share nothing a run reads.
 *
 * <p>{@code processStreams} says whether {@code in}, {@code out} and {@code err} are this process's
 * own standard streams, and only the process's own output can be a terminal.
 *
 * <p>One property a run reads without asking whether it is there, so an environment names it or is
 * not one: {@code user.home}, under which a fetched backend goes where {@code SOUTHER_HOME} does
 * not say. A JVM sets it, so this process's environment always names it.
 *
 * @param variables the environment variables, by name, without regard to case where the
 *        {@code os.name} among {@code properties} is a Windows one
 * @param properties the system properties, by name
 * @param workingDirectory where a project's version file is looked for from, what a relative path
 *        the run is given is read against, and where a process the run starts is started
 * @param today the day the rows a run generates are written on, read off the clock once as the
 *        process starts
 */
public record Environment(Map<String, String> variables, Map<String, String> properties,
                          Path workingDirectory, InputStream in, PrintStream out, PrintStream err,
                          boolean processStreams, LocalDate today) {

    private static final List<String> NAMED = List.of("user.home");

    public Environment {
        properties = Map.copyOf(properties);
        variables = asTheSystemNamesThem(variables, properties.get("os.name"));
        if (today == null) {
            throw new IllegalArgumentException("an environment says what day a run is made on");
        }
        for (String property : NAMED) {
            String value = properties.get(property);
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("an environment names no " + property
                        + ", which a run reads without asking whether it is there");
            }
        }
    }

    /**
     * What this process was started with: its environment, its system properties as they stand,
     * the directory it runs in, its standard streams as they stand, and the day it is.
     */
    public static Environment ofThisProcess() {
        Properties system = System.getProperties();
        Map<String, String> properties = new HashMap<>();
        for (String name : system.stringPropertyNames()) {
            properties.put(name, system.getProperty(name));
        }
        return new Environment(System.getenv(), properties, Path.of(""), System.in, System.out,
                System.err, true, LocalDate.now(ZoneId.systemDefault()));
    }

    /**
     * The variables, looked up as the system the run is on looks them up. Windows names a variable
     * without regard to case, so {@code Path} is what {@code PATH} asks for there, and a copy that
     * kept the case of each name would answer it with nothing. Which system that is, is the
     * {@code os.name} the run was given, so an environment for Windows is one whatever JVM holds it.
     */
    private static Map<String, String> asTheSystemNamesThem(Map<String, String> variables,
                                                            String system) {
        if (system == null || !system.startsWith("Windows")) {
            return Map.copyOf(variables);
        }
        Map<String, String> named = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        named.putAll(variables);
        return Collections.unmodifiableMap(named);
    }

    /** The variable {@code name}, or null where it is not set. */
    public String variable(String name) {
        return variables.get(name);
    }

    /** The property {@code name}, or null where it is not set. */
    public String property(String name) {
        return properties.get(name);
    }

    /**
     * The file a path the run was given names: a relative one is read from
     * {@link #workingDirectory}, and an absolute one stands as written.
     *
     * <p>The one place a path written on the line, in a variable or in a property becomes a file,
     * so a run in a directory other than the JVM's reads and writes where it was told. This
     * process's working directory is the empty path, against which a relative path stays as it was
     * written and is read by the process from the directory it runs in.
     *
     * @throws UncheckedIOException carrying an {@link UnspellableNameException} where the JVM cannot
     *         spell what was written as a file name, in the character set this run's
     *         {@code sun.jnu.encoding} names
     */
    public Path path(String written) {
        try {
            return workingDirectory.resolve(written);
        } catch (InvalidPathException e) {
            Optional<UnspellableNameException> unspellable =
                    UnspellableNameException.of(written, property("sun.jnu.encoding"));
            if (unspellable.isPresent()) {
                throw new UncheckedIOException(unspellable.get());
            }
            throw e;
        }
    }

    /**
     * What a compile this run asks for is held to: the run's day, and the policy its properties
     * ask for. A command and a backend it runs compile on these, so neither reads the day or a
     * setting off the JVM that holds the run.
     */
    public CompileTerms compileTerms() {
        return new CompileTerms(today, evaluationPolicy());
    }

    /**
     * The policy this run's properties ask for, apart from its day: for a command that outlives a
     * day, such as a language server, and reads the day off a clock as each request arrives.
     */
    public EvaluationPolicy evaluationPolicy() {
        return EvaluationPolicy.fromSettings(properties::get);
    }

    /** The user's home, from {@code user.home}. */
    public Path userHome() {
        return path(properties.get("user.home"));
    }

    /**
     * Whether what this run writes to {@code out} lands on a terminal.
     *
     * <p>Two things have to hold, and the console knows only the second. A runtime built without a
     * console provider answers none at all, so the null stands; and where there is one it exists
     * whether or not the output is a terminal, so it is asked which — colour written into a pipe is
     * escape codes in a file. A run whose streams are not the process's writes to none.
     */
    public boolean terminal() {
        return processStreams && System.console() instanceof Console c && c.isTerminal();
    }
}
