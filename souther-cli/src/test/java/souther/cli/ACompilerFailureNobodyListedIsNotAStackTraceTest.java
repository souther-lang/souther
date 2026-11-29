package souther.cli;

import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The command line answers for a source with a diagnostic and for itself with a report of its own.
 * A failure it never listed is the second kind: printing a stack trace at the author asks them to
 * read this compiler's call stack for a problem that is not theirs, and says nothing they can act on.
 * It is said as one line naming what was thrown, which is what a report of it would need.
 */
class ACompilerFailureNobodyListedIsNotAStackTraceTest {

    @Test
    void itNamesTheExceptionAndWhatItSaid() {
        String said = Main.internalFailure(new IllegalStateException("no pool to write into"));

        assertTrue(said.contains("internal compiler error"), said);
        assertTrue(said.contains("IllegalStateException"), said);
        assertTrue(said.contains("no pool to write into"), said);
        assertTrue(said.lines().count() == 1, "one line, not a stack trace: " + said);
    }

    @Test
    void whateverTheExceptionBrokeItsLineOnIsStillOneLine() {
        String said = Main.internalFailure(new IllegalStateException("first\r\nsecond\rthird"));

        assertTrue(said.lines().count() == 1, "one line: " + said);
        assertTrue(said.contains("third"), "and none of it is dropped: " + said);
    }

    @Test
    void anExceptionWithNothingToSayStillNamesItself() {
        String said = Main.internalFailure(new NullPointerException());

        assertTrue(said.contains("NullPointerException"), said);
    }

    @Test
    void theCommandIsRunInsideThatBoundaryAndNotOnlyItsCompile() {
        // the boundary is around dispatch, so a failure while reading the arguments — before any
        // compile begins — is answered the same way as one from the emitter
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        PrintStream err = new PrintStream(captured, true, StandardCharsets.UTF_8);
        assertEquals(0, Main.guarded(err, () -> 0));

        int code = Main.guarded(err, () -> {
            throw new InvalidPathException("a\0b", "Nul character not allowed");
        });

        assertEquals(1, code);
        assertTrue(captured.toString(StandardCharsets.UTF_8).contains("internal compiler error"),
                captured.toString(StandardCharsets.UTF_8));
    }

    /** What the exception was caused by is part of what a report of it is filed with. */
    @Test
    void whatCausedItIsSaidToo() {
        String said = Main.internalFailure(new IllegalStateException("no pool to write into",
                new IllegalArgumentException("a negative size")));

        assertTrue(said.contains("a negative size"), said);
    }

    /**
     * An error the JVM goes on after is the compiler's failure like any other, and is said as one;
     * one it does not, out of stack or memory, is the JVM's end and is left to it.
     */
    @Test
    void anErrorIsSaidUnlessItEndsTheProcess() {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        PrintStream err = new PrintStream(captured, true, StandardCharsets.UTF_8);

        int code = Main.guarded(err, () -> {
            throw new AssertionError("a case nobody wrote");
        });

        assertEquals(1, code);
        assertTrue(captured.toString(StandardCharsets.UTF_8).contains("a case nobody wrote"),
                captured.toString(StandardCharsets.UTF_8));
        assertThrows(StackOverflowError.class, () -> Main.guarded(err, () -> {
            throw new StackOverflowError();
        }));
    }

    @Test
    void aDiagnosticGoesOnPastTheBoundaryToBeRenderedAsOne() {
        PrintStream err = new PrintStream(new ByteArrayOutputStream(), true,
                StandardCharsets.UTF_8);
        assertThrows(CompileException.class, () -> Main.guarded(err, () -> {
            throw CompileException.of(Diagnostic.literal(null, "something about the source"));
        }));
    }

    @Test
    void aDiagnosticIsNotOneOfThese() {
        // a CompileException is the author's answer and is rendered as such wherever it is caught;
        // reaching this would mean reporting a diagnostic as a fault of the compiler
        assertNull(Main.internalFailure(CompileException.of(
                Diagnostic.literal(null, "something about the source"))));
    }
}
