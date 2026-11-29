package souther.compiler;

import souther.compiler.source.SourceId;

import souther.compiler.command.Environment;
import souther.compiler.execute.EvaluationPolicy;
import souther.compiler.meta.ModulePath;
import souther.compiler.observe.FailurePhase;
import souther.compiler.observe.RowOutcome;
import souther.compiler.query.Compilation;
import souther.compiler.query.Front;
import souther.compiler.query.Output;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a compile is held to is what the settings said when it started.
 *
 * <p>Read once into a static, a setting is fixed for the life of the JVM — which is the wrong answer
 * in every long-lived one. A build daemon and an editor's language server both outlive the compile a
 * setting was written for, so the compile that reads it is not the compile it was meant for, and
 * changing it has no effect at all until the process is restarted.
 */
class ASettingBelongsToTheCompileThatReadItTest {

    private static final String COUNTS_DOWN = """
            module example.setting
            data N = Int
            data Out = Int
            partial let spin (n: Int): Int = if n == 0 then 0 else spin(n - 1)
            behavior run : (n: N) -> Out constructs Out
            let run (n) = Out(spin(n.value))
            example run
              | "counts down": (N(2000)) -> Out(0)
            """;

    /** The row of the model, which the compile refuses with {@code refusals} and nothing else. */
    private static RowOutcome onlyRow(List<String> refusals) {
        return onlyRow(refusals, Compilation.ofSource(COUNTS_DOWN, "Main"));
    }

    /** As above, of {@code compilation}, a compilation of the model. */
    private static RowOutcome onlyRow(List<String> refusals, Compilation compilation) {
        ACompiledModel.refusedWith(refusals, compilation);
        SourceId sourceId = compilation.exampleSourcesOf("example.setting").getFirst();
        List<RowOutcome> rows = compilation.db()
                .ask(new Output.Examples("example.setting", sourceId))
                .value().rows();
        assertEquals(1, rows.size(), rows.toString());
        return rows.get(0);
    }

    /**
     * Two compiles in one JVM, with the setting changed between them, are held to what each read.
     *
     * <p>Both are run here rather than one, because a setting that is never read again gives the
     * right answer for the first compile and the wrong one for every compile after it — and a test
     * that only ran the second would pass on an implementation that read it once and one that reads
     * it each time.
     */
    @Test
    void aSettingChangedBetweenTwoCompilesReachesTheSecond() {
        String before = System.getProperty("souther.example.step.limit");
        try {
            System.setProperty("souther.example.step.limit", "100000000");
            assertEquals(FailurePhase.NONE, onlyRow(List.of()).failurePhase(),
                    "with steps to spare the row comes back");

            System.setProperty("souther.example.step.limit", "100");
            assertEquals(FailurePhase.STEP_LIMIT, onlyRow(List.of("E1910")).failurePhase(),
                    "the compile after the change is held to what it says");
        } finally {
            if (before == null) {
                System.clearProperty("souther.example.step.limit");
            } else {
                System.setProperty("souther.example.step.limit", before);
            }
        }
    }

    /** A setting written as something that is not a positive number leaves the default in place: a
     *  typo in a build script is not a reason to refuse to compile a model. */
    @Test
    void aSettingThatIsNotANumberLeavesTheDefaultInPlace() {
        assertEquals(EvaluationPolicy.DEFAULT_STEP_LIMIT,
                EvaluationPolicy.fromSettings(Map.of("souther.example.step.limit", "soon")::get)
                        .stepLimit());
    }

    /**
     * A compile made on an environment's terms is held to that environment's day and settings, and
     * to none of this JVM's.
     *
     * <p>The JVM is set to the opposite of what each environment says, so a compile that read the
     * JVM instead would answer the other way round: an environment naming no limit runs the row to
     * the end while the JVM's limit would stop it, and one naming a limit stops it while the JVM
     * says nothing.
     */
    @Test
    void aCompileOnAnEnvironmentsTermsReadsNothingOfTheJvm() {
        LocalDate anotherDay = LocalDate.of(2001, 2, 3);
        String before = System.getProperty("souther.example.step.limit");
        try {
            System.setProperty("souther.example.step.limit", "100");
            Compilation unbounded = Compilation.ofSource(COUNTS_DOWN, "Main", ModulePath.EMPTY,
                    environment(anotherDay, Map.of()).compileTerms());
            assertEquals(FailurePhase.NONE, onlyRow(List.of(), unbounded).failurePhase(),
                    "the environment names no limit, so the JVM's does not apply");
            assertEquals(anotherDay, unbounded.db().ask(new Front.Day()).value().date(),
                    "the rows are written on the environment's day");

            System.clearProperty("souther.example.step.limit");
            Compilation bounded = Compilation.ofSource(COUNTS_DOWN, "Main", ModulePath.EMPTY,
                    environment(anotherDay, Map.of("souther.example.step.limit", "100"))
                            .compileTerms());
            assertEquals(FailurePhase.STEP_LIMIT,
                    onlyRow(List.of("E1910"), bounded).failurePhase(),
                    "the environment's limit applies though the JVM names none");
        } finally {
            if (before == null) {
                System.clearProperty("souther.example.step.limit");
            } else {
                System.setProperty("souther.example.step.limit", before);
            }
        }
    }

    private static Environment environment(LocalDate today, Map<String, String> properties) {
        Map<String, String> given = new HashMap<>(properties);
        given.put("user.home", "/nowhere");
        return new Environment(Map.of(), given, Path.of(""), InputStream.nullInputStream(),
                new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
                new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
                false, today);
    }
}
