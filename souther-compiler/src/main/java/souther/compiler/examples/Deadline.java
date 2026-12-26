package souther.compiler.examples;

import souther.compiler.diag.SourcePos;
import souther.compiler.evaluate.EvaluationContext;
import souther.compiler.evaluate.RanShort;
import souther.compiler.generated.GeneratedLinkage;
import souther.compiler.observe.RowIdentity;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;

/**
 * How long a piece of work gets, and what the caller is handed when it does not finish.
 *
 * <p>Two places give work a limit: a written statement being read ({@link ExampleStatements}) and a
 * row being evaluated ({@link ExampleVerifier}). Both do it the same way and both did it inline,
 * which left every test about what the compiler <em>says</em> about work that overran racing a clock
 * to say it. On a loaded host the race is lost in the direction that matters: work that does finish
 * is reported as work that did not.
 *
 * <p>So the limit is a seam. What is here is only what a reader of a row needs to ask — which piece
 * of work this is, and what became of it. A thread, a stack, a wall clock: those are how one machine
 * keeps a limit, they are said in {@code souther.compiler.execute.jvm}, and a reader that asked for
 * them here would be holding one arrangement's vocabulary to run a row under any of them.
 *
 * <p>Where a supplied implementation is applied is not one of them, and the two are told apart by
 * which question they answer. That an implementation answers in the world the caller called from is
 * what a binding means, holds under any arrangement, and is {@link CallerApplication}. How a row
 * running elsewhere reaches that world — a hand-off, the thread it is serviced on — is one machine's
 * answer to it and is said with the rest of them.
 */
public interface Deadline {

    /**
     * One piece of work, said as what it is rather than as a sentence about it.
     *
     * <p>A deadline a test writes decides by reading this, so what it carries has to say which piece
     * of work it is. Where the writing is says that for any of them, and a row written with a name
     * says it as well: a name is unique among the rows one behavior has, over the module's own source
     * and every file attached to it, so a test may match on either. Editing a name is renaming the
     * row, and a deadline matched on the old one no longer meets it — which is what a rename is.
     */
    sealed interface Work {

        /** The behavior this work is about. */
        String target();

        /** Where the writing this is about starts, which says which source it is in. */
        SourcePos pos();

        /** A row of an {@code example}, evaluated whole: its fixtures built, the behavior applied,
         * the result compared. Named against {@link Fixtures}, which is the reading of the same
         * row that stops before the behavior. {@code identity} is what the row names itself. */
        record WholeRow(String target, SourcePos pos, RowIdentity identity) implements Work {}

        /** A row of an {@code example} evaluated again with an arm of the body answering as one of
         * its siblings. Named against {@link WholeRow}, which is the row's own evaluation: this is
         * a question asked of the row afterwards, and the row is evaluated once. */
        record Replaced(String target, SourcePos pos, RowIdentity identity) implements Work {}

        /** The statements a row is read from, with no behavior applied. */
        record Fixtures(String target, SourcePos pos, RowIdentity identity) implements Work {}

        /** A {@code fake} table, built. */
        record Table(String target, SourcePos pos) implements Work {}

        /** A value a module declares, built as the module builds it. {@code target} is the value. */
        record Value(String target, SourcePos pos) implements Work {}

        /** A {@code with} written on a row. */
        record With(String target, SourcePos pos) implements Work {}
    }

    /**
     * How much of this compile's own time this allows. What a report about an overrun quotes.
     *
     * <p>A length and not a number of anything. What a report prints it as is the report's, and an
     * arrangement handing over milliseconds would have already decided that for every reader — which
     * is how a wait shorter than a millisecond comes to be quoted as none at all.
     */
    Duration timeout();

    /**
     * {@code work}, run within what this allows.
     *
     * <p>Throws what the work ended with where that is no outcome of it ({@link Outcome#endedBy}),
     * and a {@link CancellationException} where whoever is compiling asked to stop: no result was
     * produced, so nothing is known about the work either way.
     */
    <T> Outcome<T> given(Work work, Callable<T> work0);

    /** What became of work that was given a deadline. */
    sealed interface Outcome<T> {

        /** It finished, and this is what it answered. */
        record Finished<T>(T value) implements Outcome<T> {}

        /**
         * It did not finish.
         *
         * <p>{@code abandon} gives up on it, and is separate from this arriving because the two are
         * ordered: work that overran may have published how far it got, and giving up interrupts it,
         * so a caller that wants to know reads first and abandons after. A caller with nothing to
         * read still has to call it — nothing else will.
         */
        record Overran<T>(Runnable abandon) implements Outcome<T> {}

        /** It ended for want of something, which says nothing about what it was working out. */
        record CameShort<T>(RanShort how) implements Outcome<T> {}

        /**
         * What work that ended by throwing {@code cause} came to, which is {@link CameShort} or
         * nothing.
         *
         * <p>Anything else is raised, because it is no outcome of the work: what the work can end
         * with it says in what it answers. A generated class failing to link is this compiler's
         * output failing and is raised as that. The rest is raised as it came — this code being
         * wrong, or the runtime not being there, which a caller that can go on without it reads
         * ({@link EvaluationContext#rethrowUnlessTheRuntimeIsAbsent}). Handed over instead, each
         * reader of an outcome would be classifying a throwable, and one that knew fewer of the ways
         * than another would say something else about the same end.
         */
        static <T> Outcome<T> endedBy(Throwable cause) {
            GeneratedLinkage.rejectDefect(cause);
            if (EvaluationContext.stopped(cause) instanceof RanShort how) {
                return new CameShort<>(how);
            }
            switch (cause) {
                case RuntimeException unchecked -> throw unchecked;
                case Error error -> throw error;
                default -> throw new IllegalStateException(cause);
            }
        }
    }
}
