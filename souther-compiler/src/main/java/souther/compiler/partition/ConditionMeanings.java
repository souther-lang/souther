package souther.compiler.partition;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.RuleReadingSource;
import souther.compiler.check.Symbols;
import souther.compiler.collect.EachNodeOnce;
import souther.compiler.core.Core;
import souther.compiler.diag.SourcePos;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.InputDomain;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;

import souther.compiler.meaning.Proposition;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What the conditions of one behavior's body state, against the reading of its input.
 *
 * <p>One value for the whole reading of a body, which is what the reading of the input is. A walk is
 * at a program point and what it carries is copied at every step, so a reading held in the walk is
 * asked of whichever copy a reader happens to hold — the defect
 * {@code NothingThatWalksATreeNamesTheReadingOfTheInput} is written against. What moves along the
 * walk is the environment; this is made once beside it and asked.
 *
 * <p>Nothing is decided here. Both answers are {@link ReachingCuts}'s, which is where a comparison
 * is turned into what it states and where reaching an arm is turned into a narrowing; asked a second
 * way, a column of a decision table and a line drawn on the same comparison would be free to
 * disagree.
 *
 * <p>And a condition is asked once for each way it comes out. What it states is settled by the
 * condition, the way, and the reading held here, and a condition is one however many hold it
 * ({@link Condition#of}), so whoever asks after it is told what the first to ask was. A condition
 * asked for itself and for what holds it is asked once.
 */
final class ConditionMeanings {

    private final InputReading read;
    private final StatedOnASide holding;
    private final StatedOnASide failing;

    /** What each condition states coming out one way: what it asks, and that as it stands on a
     *  way. */
    private record StatedOnASide(EachNodeOnce<Condition, List<DemandReading.Stated>> asked,
                                 EachNodeOnce<Condition, ReachingCuts.Stating> stating) {

        StatedOnASide() {
            this(new EachNodeOnce<>(), new EachNodeOnce<>());
        }
    }

    /**
     * What the conditions of one body state, none asked yet.
     *
     * @param read the reading of this behavior's input: where its positions are, what the rules
     *             leave the numbers at them, and the declarations both were read against
     */
    ConditionMeanings(InputReading read) {
        this.read = read;
        this.holding = new StatedOnASide();
        this.failing = new StatedOnASide();
    }

    /** The reading of this behavior's input. */
    InputReading read() {
        return read;
    }

    /** Where this behavior's positions are and what stands at each of them. */
    InputDomain inputs() {
        return read.domain();
    }

    /** The reading of the declarations the comparisons are read against. */
    RuleReadingSource rules() {
        return read.rules();
    }

    /** The names the body's own text is read under. */
    Symbols symbols() {
        return rules().symbols();
    }

    /** Which declarations wear one value, which is what says whether reading a field reaches
     *  somewhere else ({@link souther.compiler.check.Location#isStep}). */
    DeclarationNewtypes newtypes() {
        return rules().newtypes();
    }

    /** What {@code condition} coming out {@code held} states, and where it states nothing, that —
     *  with which copies of the model's code each thing it states was read off. */
    ReachingCuts.Stating stating(Condition condition, boolean held) {
        StatedOnASide side = held ? holding : failing;
        return side.stating().of(condition,
                each -> ReachingCuts.stating(each, read, held, side.asked()));
    }

    /** What holds exactly where {@code stated} does not, the one denial of it every reader of
     *  this reading is handed ({@link Denial}). */
    Proposition denied(Proposition stated) {
        return Denial.of(stated, read);
    }

    /** What {@code condition} coming out true states, whole ({@link DemandReading#statedBy}). */
    Proposition statedBy(Condition condition) {
        return DemandReading.statedBy(condition, read);
    }

    /** What a run entering arm {@code part} of {@code fork} states ({@link Pullback#ofTheArms}). */
    Proposition entered(Core fork, int part, InputReads reads) {
        return Pullback.ofTheArm(fork, part, reads, read).proposition();
    }

    /**
     * What entering {@code part} of {@code match} says the scrutinee turned out to be.
     *
     * <p>The environment is handed in rather than held, because it is a function of the program
     * point and this is not.
     */
    ReachingCuts.Stating entering(Core.Match match, int part, InputReads reads,
                                  ConditionNumbering numbering) {
        return ReachingCuts.entering(match, match.cases().get(part), part, read, reads, numbering);
    }

    /** What the arms of {@code match} leave its scrutinee, one answer per arm that narrows it
     *  ({@link ReachingCuts#answersOf}). */
    Set<CasesLeft> answersOf(Core.Match match, InputReads reads) {
        return ReachingCuts.answersOf(match, inputs(), reads, rules());
    }

    /** Whether what entering arm {@code part} of {@code match} puts on the way answers the question
     *  the fork asks ({@link ReachingCuts#narrowsItsOwnPosition}). */
    boolean narrowsItsOwnPosition(Core.Match match, int part, InputReads reads) {
        return ReachingCuts.narrowsItsOwnPosition(match, match.cases().get(part), read, reads);
    }

    /** The position of the input the arms of {@code fork} divide between them, where they do
     *  ({@link DividedInput#by}). */
    Optional<DividedInput> inputDividedBy(Core.Match fork, InputReads reads) {
        return DividedInput.by(fork, reads, read);
    }

    /** What taking arm {@code part} of {@code attempt}, written at {@code at}, says of the input. */
    ReachingCuts.Stating attempting(Core.IfConstructed attempt, int part, SourcePos at,
                                    InputReads reads, ConditionNumbering numbering) {
        return ReachingCuts.attempting(attempt, part, at, read, reads, numbering);
    }

    /** What getting past {@code construction} says of the input, a clause at a time, nothing
     *  where it is held to no clause. */
    List<PassedConstruction> constructing(Core.Construct construction, InputReads reads,
                                ConditionNumbering numbering) {
        return ReachingCuts.constructing(construction, read, reads, numbering);
    }
}
