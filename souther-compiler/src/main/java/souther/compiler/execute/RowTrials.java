package souther.compiler.execute;

import souther.compiler.ast.Hir;
import souther.compiler.check.Sig;
import souther.compiler.coverage.ArmReplacements;
import souther.compiler.coverage.Rewriting;
import souther.compiler.coverage.RunRecord;
import souther.compiler.coverage.WalkRewrites;
import souther.compiler.observe.AnswerChange;
import souther.compiler.observe.AnswerObservation;
import souther.compiler.observe.Figure;
import souther.compiler.types.ValueName;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A way to run rows nobody wrote and see where they went.
 *
 * <p>What a search needs and an evaluation does not. A row composed to fill a gap has no expected
 * value to be held to; what is wanted of it is which arms it reached, so that a candidate can be
 * offered on the strength of what it actually covers rather than on what it looks like it would.
 *
 * <p>A way to ask, for the reason {@link BoundaryValues} is one: the classes the rows are run
 * against are settled once and every candidate goes through the same ones.
 */
@FunctionalInterface
public interface RowTrials {

    /** A way to run rows of {@code behavior}. */
    OfBehavior forBehavior(String behavior, Sig sig);

    /**
     * Which siblings the classes rows are run in carry, which are the rewrites a run here can be
     * asked for ({@link Prepared#runReplacing}). Nothing, unless those classes say otherwise.
     */
    default ArmReplacements carried() {
        return ArmReplacements.NONE;
    }

    /**
     * Which walks the classes rows are run in carry a switch at, which are the other rewrites a run
     * here can be asked for. Nothing, unless those classes say otherwise.
     */
    default WalkRewrites walksCarried() {
        return WalkRewrites.NONE;
    }

    /**
     * A way to run one row's inputs and see what it did.
     *
     * <p>Nothing applying a row is an ordinary answer and not a failure. Nothing having run a row
     * leaves every combination as untried as it was; a row that ran and reached nothing is a row
     * that missed, and the two must not come back as one value.
     */
    interface OfBehavior {

        /**
         * {@code inputs} built and gathered for an application, or why they were not.
         *
         * @param answers what to stand each of the target's dependencies in with, in the order the
         *                target requires them. A behavior that depends on another is applied with an
         *                instance per dependency, so a row of one that hands none is a row nothing
         *                applies
         */
        Preparing prepare(List<Hir.Expr> inputs, List<AnsweredWith> answers);

        /** Whether this behavior answering {@code now} answered differently from {@code was}. */
        AnswerChange change(AnswerObservation was, AnswerObservation now);
    }

    /** What building one row and gathering it for an application came to. */
    sealed interface Preparing {

        /** It is built, and can be run. */
        record Ready(Prepared prepared) implements Preparing {}

        /** Nothing applies the behavior to it, however often it is asked. */
        record NothingApplies() implements Preparing {}

        /**
         * Building it ran out. Nothing was found out about the row, which another asking may build.
         *
         * @param limit the figure it went past, or none where the host's stack or room ran out
         */
        record RanOut(Optional<Figure> limit) implements Preparing {}
    }

    /**
     * One row built, which can be run as it is and run again rewritten.
     *
     * <p>Built once for the row: a search that runs a row under each of its rewrites asks the same
     * values of the same row each time, and building them is a share of what a run costs.
     */
    interface Prepared {

        /** What running the row was seen doing. */
        Ran run();

        /**
         * What running the row answered under {@code asked}.
         *
         * <p>Nothing is recorded: the program run is not the one the module's places are of.
         */
        AnswerObservation runReplacing(Rewriting asked);
    }

    /**
     * What came of one row that something applied the behavior to.
     *
     * <p>Two things, because they are found out apart: where the run went is what the classes
     * recorded, and what it answered is what came back. A run that aborted part way went where it
     * went and answered nothing, and classes generated without the calls that record a run answer
     * all the same.
     *
     * @param recorded where it went, or that nothing was recording
     * @param answer   what it answered, or that it answered nothing
     * @param stopped  where it stopped without answering, where it stopped at one of the
     *                 language's own ends
     */
    record Ran(RunRecord recorded, AnswerObservation answer, Optional<RunStop> stopped) {

        public Ran {
            Objects.requireNonNull(recorded, "a run says what was recorded of it, or that nothing was");
            Objects.requireNonNull(answer, "a run says what it answered, or that it answered nothing");
            Objects.requireNonNull(stopped, "a run says whether it stopped somewhere");
        }
    }

    /**
     * What one dependency answers while a row runs.
     *
     * <p>The dependency and what answers it, and nothing about which distinctions the body drew on
     * it: that is settled where the body is read, and what reaches here is what the row came to —
     * so this layer never has to be taught a vocabulary that belongs to the reading.
     *
     * <p>Which of the two things answers is the row's to have said. A row writing a value of its
     * own runs against that value and a row writing nothing runs against the table its module
     * states, and a runner left to work out which from whether a value arrived would be deciding
     * what the composition already decided.
     */
    sealed interface AnsweredWith {

        /** Which behavior this stands in for. */
        ValueName.Behavior dependency();

        /**
         * What that behavior takes and answers, which is what a value here is built through and
         * what the member of its union an answer is handed back as is read from. The dependency's
         * own and not the target's: a stand-in stands where the dependency does.
         */
        Sig signature();

        /**
         * The row states the value, and it answers every call the row makes.
         *
         * <p>What a row's {@code with} states, and what is preferred to whatever the module says.
         */
        record OnTheRow(ValueName.Behavior dependency, Sig signature, Hir.Expr answers)
                implements AnsweredWith {

            public OnTheRow {
                if (dependency == null || signature == null || answers == null) {
                    throw new IllegalArgumentException("a dependency stood in answers something");
                }
            }
        }

        /**
         * The table the module states answers it, call by call.
         *
         * <p>Nothing of the table travels here. Which of its rows answers a call is the table's own
         * rule, asked where the table is built; carried as values, this would be a second copy of a
         * table the run is being held against.
         */
        record InTheModule(ValueName.Behavior dependency, Sig signature) implements AnsweredWith {

            public InTheModule {
                if (dependency == null || signature == null) {
                    throw new IllegalArgumentException("a dependency stood in answers something");
                }
            }
        }
    }
}
