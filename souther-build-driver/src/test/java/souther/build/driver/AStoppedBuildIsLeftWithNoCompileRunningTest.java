package souther.build.driver;

import souther.build.BuildRequest;
import souther.build.BuildResult;
import souther.compiler.CompilationSources;
import souther.compiler.CompilationSources.SourceFile;
import souther.compiler.Compiler;
import souther.compiler.diag.Located;
import souther.compiler.meta.ModulePath;
import souther.compiler.query.Abandoned;
import souther.compiler.query.Abandonment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A build tool that stops a build interrupts the thread that called the compile. The compile runs
 * on a thread of its own, and the call returns only once that thread has ended, so whatever the
 * build does next to the output is never raced by a compile still writing it.
 *
 * <p>Each case holds the compile at a point the driver says it has reached and lets the stop arrive
 * there, rather than sleeping and hoping it arrived in time.
 */
class AStoppedBuildIsLeftWithNoCompileRunningTest {

    private static final Duration PATIENCE = Duration.ofSeconds(60);

    @Test
    void aBuildAlreadyStoppedWhenItCallsCompilesNothingAndKeepsItsInterrupt(@TempDir Path dir)
            throws Exception {
        BuildRequest request = request(dir);

        Called called = call(new CompilerBuildDriver(), request, true, null);

        assertInstanceOf(CancellationException.class, called.threw);
        assertTrue(called.interruptedAfter, "the build is given its interrupt back");
        assertEquals(List.of(), filesUnder(dir.resolve("classes")));
    }

    @Test
    void aStopThatArrivesBeforeTheWriteWritesNothingAndReturnsOnceTheCompileHasEnded(
            @TempDir Path dir) throws Exception {
        CountDownLatch reached = new CountDownLatch(1);
        AtomicReference<Thread> worker = new AtomicReference<>();
        CompilerBuildDriver driver = new CompilerBuildDriver(new CompilerBuildDriver.Watch() {
            @Override
            public void compiled(Abandonment until) {
                worker.set(Thread.currentThread());
                reached.countDown();
                awaitAsked(until);
            }
        });

        Called called = call(driver, request(dir), false, reached);

        assertInstanceOf(CancellationException.class, called.threw);
        assertTrue(called.interruptedAfter, "the build is given its interrupt back");
        assertFalse(worker.get().isAlive(), "the compile had ended when the call returned");
        assertEquals(List.of(), filesUnder(dir.resolve("classes")));
    }

    @Test
    void aStopThatArrivesOnceTheWriteHasBegunLetsItFinishWhole(@TempDir Path dir) throws Exception {
        CountDownLatch reached = new CountDownLatch(1);
        AtomicReference<Thread> worker = new AtomicReference<>();
        CompilerBuildDriver driver = new CompilerBuildDriver(new CompilerBuildDriver.Watch() {
            @Override
            public void writing(Abandonment until) {
                worker.set(Thread.currentThread());
                reached.countDown();
                awaitAsked(until);
            }
        });

        Called called = call(driver, request(dir), false, reached);

        assertNull(called.threw, () -> String.valueOf(called.threw));
        assertTrue(called.result.succeeded(), () -> String.valueOf(called.result.diagnostics()));
        assertTrue(called.interruptedAfter, "the build is given its interrupt back");
        assertFalse(worker.get().isAlive(), "the compile had ended when the call returned");
        assertTrue(Files.exists(dir.resolve("classes/shared/money/Amount.class")));
    }

    /** What the driver asks through is what the compile itself stops at, not only the driver. */
    @Test
    void aCompileThatIsAskedToStopStopsAtItsNextQuestion() {
        CompilationSources sources = CompilationSources.files(List.of(new SourceFile("money.sou", MONEY)));
        List<Located> warnings = new ArrayList<>();

        assertThrows(Abandoned.class, () -> Compiler.compiled(sources, ModulePath.ofClassPath(List.of()),
                warnings, new Abandonment(() -> true)));
    }

    private static final String MONEY = """
            module shared.money exposing ( Amount )
            data Amount = Int
            """;

    private static BuildRequest request(Path dir) throws IOException {
        Path sources = Files.createDirectories(dir.resolve("src"));
        Files.writeString(sources.resolve("money.sou"), MONEY);
        return new BuildRequest(List.of(sources), List.of(), dir.resolve("classes"), dir.resolve("state"), "en");
    }

    /** What a call on a build tool's thread came to, read on that thread as it returned. */
    private record Called(BuildResult result, Throwable threw, boolean interruptedAfter) {}

    /**
     * Calls the compile on a thread standing for the build tool's, interrupted before the call, or
     * once the compile has counted {@code reached} down.
     */
    private static Called call(CompilerBuildDriver driver, BuildRequest request,
                               boolean stoppedBefore, CountDownLatch reached) throws Exception {
        AtomicReference<Called> called = new AtomicReference<>();
        Thread build = new Thread(() -> {
            if (stoppedBefore) {
                Thread.currentThread().interrupt();
            }
            BuildResult result = null;
            Throwable threw = null;
            try {
                result = driver.compile(request);
            } catch (Throwable t) {
                threw = t;
            }
            called.set(new Called(result, threw, Thread.currentThread().isInterrupted()));
        }, "a build tool's thread");
        build.start();
        if (reached != null) {
            assertTrue(reached.await(PATIENCE.toSeconds(), TimeUnit.SECONDS), "the compile got there");
            build.interrupt();
        }
        build.join(PATIENCE.toMillis());
        assertFalse(build.isAlive(), "the call returned");
        return called.get();
    }

    /** Holds the compile until the stop the build was sent has reached it. */
    private static void awaitAsked(Abandonment until) {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        while (!until.asked()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("the stop never reached the compile");
            }
            Thread.onSpinWait();
        }
    }

    private static List<Path> filesUnder(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return List.of();
        }
        try (Stream<Path> all = Files.walk(dir)) {
            return all.filter(Files::isRegularFile).toList();
        }
    }
}
