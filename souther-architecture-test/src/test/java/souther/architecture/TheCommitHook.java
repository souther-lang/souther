package souther.architecture;

import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader;
import com.puppycrawl.tools.checkstyle.PropertiesExpander;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;
import com.puppycrawl.tools.checkstyle.api.Configuration;
import souther.test.RepositoryLayout;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pre-commit hook and the Error Prone it stands for, each asked about the same files.
 *
 * <p>The hook is Checkstyle running {@code config/checkstyle.xml}, the file the hook reads, and
 * nothing is configured here. Error Prone is the compiler plugin at the version the lint build runs,
 * in a {@code javac} of its own with the argument the root pom gives it there, so which checks are on
 * and how loudly each speaks is what that build has, and what it says is what it says and not a
 * reading of its documentation or its source.
 */
final class TheCommitHook {

    private static final RepositoryLayout REPOSITORY = RepositoryLayout.ofWorkingDirectory();

    /** What the hook refuses, and where. */
    record Finding(Path file, int line, String rule, String message) {
    }

    private TheCommitHook() {
    }

    private static Configuration configuration() throws CheckstyleException {
        return ConfigurationLoader.loadConfiguration(
                REPOSITORY.root().resolve("config/checkstyle.xml").toString(),
                new PropertiesExpander(new Properties()));
    }

    /** The rules the hook runs, each by the name {@link Finding#rule} gives it. */
    static List<String> rules() throws CheckstyleException {
        List<String> out = new ArrayList<>();
        for (Configuration each : Stream.concat(Stream.of(configuration().getChildren()),
                Stream.of(configuration().getChildren())
                        .flatMap(module -> Stream.of(module.getChildren()))).toList()) {
            if (each.getName().equals("TreeWalker") || each.getName().endsWith("Filter")) {
                continue;
            }
            out.add(List.of(each.getPropertyNames()).contains("id") ? each.getProperty("id")
                    : each.getName());
        }
        return List.copyOf(out);
    }

    /** What the hook refuses in {@code files}, by every rule it runs. */
    static List<Finding> refusals(List<Path> files) throws CheckstyleException {
        List<Finding> found = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();
        Checker checker = new Checker();
        try {
            checker.setModuleClassLoader(Checker.class.getClassLoader());
            checker.configure(configuration());
            checker.addListener(new AuditListener() {
                @Override
                public void auditStarted(AuditEvent event) {
                }

                @Override
                public void auditFinished(AuditEvent event) {
                }

                @Override
                public void fileStarted(AuditEvent event) {
                }

                @Override
                public void fileFinished(AuditEvent event) {
                }

                @Override
                public void addError(AuditEvent event) {
                    // A rule that asks one of Error Prone's questions through a general check is
                    // named for that question, since two of them may run the same check.
                    String rule = event.getModuleId() != null ? event.getModuleId()
                            : event.getSourceName().substring(
                                    event.getSourceName().lastIndexOf('.') + 1);
                    found.add(new Finding(Path.of(event.getFileName()), event.getLine(), rule,
                            event.getMessage()));
                }

                @Override
                public void addException(AuditEvent event, Throwable throwable) {
                    failures.add(throwable);
                }
            });
            checker.process(files.stream().map(file -> file.toAbsolutePath().toFile()).toList());
        } finally {
            checker.destroy();
        }
        assertTrue(failures.isEmpty(), "Checkstyle failed: " + failures);
        return found;
    }

    /** How the hook stands to Error Prone over one source. */
    enum Standing {
        /** Error Prone refuses something in it, and the hook refuses it as many times. */
        REFUSED_BY_BOTH,
        /** Neither refuses anything in it. */
        ACCEPTED_BY_BOTH,
        /** Error Prone refuses something in it and the hook fewer times, because what Error Prone
         *  reads there is what a parser cannot. The hook may refuse less and never more. */
        HOOK_STANDS_ASIDE
    }

    /** A source, and how the hook stands to Error Prone over it. The counts are not written: Error
     *  Prone's is what it gives when it is run over the source, and the hook's is held to it. */
    record Filed(String name, String text, Standing standing) {

        static Filed refusedByBoth(String name, String text) {
            return new Filed(name, text, Standing.REFUSED_BY_BOTH);
        }

        static Filed acceptedByBoth(String name, String text) {
            return new Filed(name, text, Standing.ACCEPTED_BY_BOTH);
        }

        static Filed hookStandsAside(String name, String text) {
            return new Filed(name, text, Standing.HOOK_STANDS_ASIDE);
        }
    }

    /**
     * Where the hook's rule {@code hookRule} and Error Prone's {@code errorProneCheck} stand otherwise
     * than the case says, over the same sources.
     *
     * <p>Each source is filed as {@code asFile} makes it, numbered so that the files do not share a
     * class name, and both are run over all of them at once. Whatever the case, the hook refuses no
     * more than Error Prone does: a hook that refuses more than CI stops a commit CI accepts. Where
     * the case says they refuse alike it is held to that count, and a case that says Error Prone
     * refuses nothing is held to that as well, so a case that has stopped being about a refusal is
     * found and is not read as the two agreeing about nothing.
     */
    static List<String> disagreements(Path scratch, String errorProneCheck, String hookRule,
                                      List<Filed> cases, BiFunction<Integer, String, String> asFile)
            throws Exception {
        Map<Path, Filed> filed = new LinkedHashMap<>();
        for (int i = 0; i < cases.size(); i++) {
            Path file = scratch.resolve("Fixture" + i + ".java");
            Files.writeString(file, asFile.apply(i, cases.get(i).text()));
            filed.put(file, cases.get(i));
        }
        List<Path> files = List.copyOf(filed.keySet());
        Map<Path, Integer> byErrorProne = errorProneRefusals(errorProneCheck, scratch, files);
        Map<Path, Integer> byTheHook = refusalsBy(hookRule, files);

        List<String> out = new ArrayList<>();
        for (Map.Entry<Path, Filed> each : filed.entrySet()) {
            int errorProne = byErrorProne.getOrDefault(each.getKey(), 0);
            int hook = byTheHook.getOrDefault(each.getKey(), 0);
            String said = each.getValue().name() + ": Error Prone refused " + errorProne
                    + " and the hook " + hook;
            boolean holds = hook <= errorProne && switch (each.getValue().standing()) {
                case REFUSED_BY_BOTH -> errorProne > 0 && hook == errorProne;
                case ACCEPTED_BY_BOTH -> errorProne == 0;
                case HOOK_STANDS_ASIDE -> hook < errorProne;
            };
            if (!holds) {
                out.add(said + ", and the case says " + each.getValue().standing());
            }
        }
        return out;
    }

    /** How many times the hook's rule named {@code rule} refuses something in each of {@code files}. */
    static Map<Path, Integer> refusalsBy(String rule, List<Path> files) throws CheckstyleException {
        Map<Path, Integer> counted = new LinkedHashMap<>();
        for (Finding each : refusals(files)) {
            if (each.rule().startsWith(rule)) {
                counted.merge(each.file(), 1, Integer::sum);
            }
        }
        return counted;
    }

    /**
     * How many times Error Prone's {@code check} refuses something in each of {@code files}.
     *
     * <p>Run in a {@code javac} of the JDK this test runs on, because Error Prone needs the compiler's
     * packages opened to it and a test's own JVM does not open them. The sources have to compile.
     *
     * <p>What it refuses is what stops the lint build, a warning or an error. A check that only
     * suggests prints a note, and the build goes on.
     */
    static Map<Path, Integer> errorProneRefusals(String check, Path scratch, List<Path> files)
            throws IOException, InterruptedException {
        Path javac = Path.of(System.getProperty("java.home"), "bin", "javac");
        assertTrue(Files.isExecutable(javac), "a JDK's javac is what Error Prone runs inside: " + javac);
        List<String> command = new ArrayList<>(List.of(javac.toString(), "-proc:none",
                "-d", Files.createTempDirectory(scratch, "classes").toString()));
        for (String exported : List.of("api", "file", "main", "model", "parser", "processing",
                "tree", "util", "code", "comp")) {
            command.add("-J--add-exports=jdk.compiler/com.sun.tools.javac." + exported + "=ALL-UNNAMED");
        }
        command.add("-J--add-opens=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED");
        command.add("-J--add-opens=jdk.compiler/com.sun.tools.javac.comp=ALL-UNNAMED");
        command.add("-J-Duser.language=en");
        command.addAll(List.of("-XDcompilePolicy=simple", "--should-stop=ifError=FLOW",
                "-Xmaxwarns", "10000", "-Xmaxerrs", "10000",
                "-processorpath", System.getProperty("java.class.path"),
                lintArgument() + " -XepAllErrorsAsWarnings"));
        files.forEach(file -> command.add(file.toString()));

        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor(), "javac with Error Prone failed:\n" + output);

        Pattern refusal = Pattern.compile("^(.*\\.java):\\d+: warning: \\[" + Pattern.quote(check) + "]",
                Pattern.MULTILINE);
        Map<Path, Integer> counted = new LinkedHashMap<>();
        Matcher found = refusal.matcher(output);
        while (found.find()) {
            counted.merge(Path.of(found.group(1)), 1, Integer::sum);
        }
        return counted;
    }

    /** What the lint build hands javac for Error Prone, less NullAway, which is another plugin's and
     *  asks nothing the hook does. */
    private static String lintArgument() throws IOException {
        Matcher written = Pattern.compile("<arg>(-Xplugin:ErrorProne [^<]*?-Xep:MissingOverride:[^<]*)</arg>")
                .matcher(Files.readString(REPOSITORY.root().resolve("pom.xml")));
        assertTrue(written.find(), "the lint profile of the root pom hands javac Error Prone");
        return written.group(1).replace("${nullaway.args}", "").strip();
    }
}
