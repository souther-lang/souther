package souther.compiler.partition;

import souther.compiler.check.Choice;
import souther.compiler.check.Comparison;
import souther.compiler.check.ScopeStep;
import souther.compiler.core.ACopyOfAnApplication;
import souther.compiler.core.Core;
import souther.compiler.flow.Arrival;
import souther.compiler.flow.Naming;
import souther.compiler.flow.Paths;
import souther.compiler.flow.Truth;
import souther.compiler.flow.WayWritten;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.WhatAConditionRuns;
import souther.compiler.observe.Figure;
import souther.compiler.types.ConstructOccurrence;
import souther.compiler.types.ModelOccurrence;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * How the decision a body states writes down what got a run to an answer.
 *
 * <p>The reader-specific half of {@link souther.compiler.flow.ValueArrivals}. What the ways through
 * a body are is the body's own answer and is computed with no naming at all; which distinctions each
 * way turns on, and what tells one from another, is this.
 *
 * <p><b>Its own naming beside the one the combinations use.</b> That one writes a way as a class of
 * one position and tells two readings of one proposition apart by where each is written, which is
 * right for a reading whose places are run-time events. A decision rule is told apart by the
 * proposition: two writings of one inequality are one column, and a table with a column apiece
 * admits an assignment where a proposition holds and does not.
 *
 * <p><b>A condition this has no words for is a column and not a silence.</b> Answering null would
 * leave the way carrying every other condition and saying nothing about this one, which reads as a
 * rule that turns on less than it does. So a shape the arithmetic cannot state comes back as a
 * column the reading admits it cannot say the meaning of, and the way stays whole.
 *
 * <p>What does answer null is a fork whose ways could not all be written down. There is no condition
 * there to name — the reading fell short of enumerating them — so the way is
 * {@link souther.compiler.flow.Completeness#PARTIAL}, which is what a measurement that could not be
 * made in full says of itself.
 */
final class DecisionNaming implements Naming<DecisionPath> {

    /**
     * What a condition of this body decides, made once beside the walk.
     *
     * <p>Not held as the reading of the input itself. This value is at a program point the way the
     * environment is, so a reading kept in it would be copied into every step and asked of whichever
     * copy a reader holds.
     */
    private final DecisionMeanings meanings;

    private final InputReads reads;

    /**
     * The names the conditions of this reading go by, shared down every scope.
     *
     * <p>One register for the body, because a condition met under a binding and the same condition
     * met outside it are one condition. A register per scope would name it once per scope, and two
     * accounts of one condition agree about nothing.
     */
    private final ConditionNumbering numbering;

    private final int mostArrivals;

    /** The ways this reading proved no input takes, shared down every scope as the names are. */
    private final WaysNoInputTakes proved;

    DecisionNaming(DecisionMeanings meanings, InputReads reads, ConditionNumbering numbering,
                   int mostArrivals, WaysNoInputTakes proved) {
        this.meanings = meanings;
        this.reads = reads;
        this.numbering = numbering;
        this.mostArrivals = mostArrivals;
        this.proved = proved;
    }

    @Override
    public DecisionPath nowhere() {
        return DecisionPath.NOWHERE;
    }

    /**
     * The two as one way, or null where no run takes both.
     *
     * <p>Two things show that. One condition answered two ways ({@link DecisionPath#and}); and
     * conditions that each come out as the way took them, but that what the declarations hold leave
     * no input to bring out all at once — a remainder past one cap is a number every later cap of
     * nought or more holds, so a way that went past it and then stopped under the next is no way a
     * run takes. Asked of the way with its numbers taken in as it is walked
     * ({@link WayToTheBorder#takenByNoInput}), and only a proof drops a way: what the region
     * cannot take in, or a walk stopped at a figure, is a way kept.
     *
     * <p>A proof never drops every way out of a node. Those ways are one for each way the node's own
     * conditions come out, so between them they take every input the declarations hold, and a body
     * naming a type with no value is refused before it is read. Which is what lets a node this
     * leaves no way out of read as one the naming would not hold apart ({@link Paths.Beyond}) and
     * not as one no input takes.
     */
    @Override
    public DecisionPath join(DecisionPath held, DecisionPath more) {
        DecisionPath joined = held.and(more);
        // Asked of every way joined, even one that consults nothing either of the two did not: a
        // way can come to several conditions without being joined ({@link #takenByNoInput}), and
        // what is asked is answered once for what it consulted
        // ({@link WaysNoInputTakes#whyNoInputTakes}).
        if (joined == null) {
            return null;
        }
        Optional<NoInputTakesIt> none = noInputTakes(joined).proof();
        if (none.isEmpty()) {
            return joined;
        }
        proveWithLess(joined, none.get());
        return null;
    }

    /**
     * That no input takes {@code path}, said of as few of its conditions as still prove it.
     *
     * <p>A way is joined from what comes after a condition before the condition itself, so the
     * first way two clashing conditions are on is one with every condition after them on it too.
     * Each condition the proof is had without is taken off, one at a time: what is left is the way
     * that stands for every rule past it, and two rules past one clash come to one way.
     *
     * <p>The constructions first, a clause at a time ({@link PassedConstruction}), and then the
     * conditions. A proof had without every construction
     * is one the conditions give alone, and taking a condition off first can leave a construction
     * the proof then needs only because a condition went: two clashing conditions and a
     * construction one of them contradicts come to that condition and the construction, which is a
     * way every run of stops, when what the body states is a way no input takes. Taken off first,
     * a construction is kept exactly where the conditions on the way do not give the proof alone.
     *
     * <p>A construction still in the least proof is one every input bringing the conditions out as
     * the way does is refused at — or at one before it — so the way is reached and every run along
     * it stops: said as that ({@link DecisionReading.EveryRunStops}) and not as a way no input
     * takes. Only where every construction taken off was answered: one the figure of conditions
     * taken in left unanswered is no proof the conditions do not give it alone, nor that they do,
     * and the way is said as one the proof did not tell between the two, with the figure
     * ({@link DecisionReading.UndecidedAtAFigure}).
     *
     * <p>A construction whose invariant was not reached ({@link ClauseOfAConstruction.NotReached})
     * states only that it was not read, which the region takes in as nothing; a proof without it is
     * the proof with it, so it is taken off wherever the asking is answered, and is kept only where
     * the figure stopped it.
     */
    private void proveWithLess(DecisionPath path, NoInputTakesIt why) {
        DecisionPath least = path;
        NoInputTakesIt leastWhy = why;
        Optional<Figure> stoppedAt = Optional.empty();
        for (PassedConstruction each : path.passed()) {
            List<PassedConstruction> without = new ArrayList<>(least.passed());
            without.remove(each);
            if (without.isEmpty() && least.consulted().isEmpty()) {
                continue;
            }
            DecisionPath less = new DecisionPath(least.consulted(), without);
            switch (noInputTakes(less)) {
                case WaysNoInputTakes.Asked.Proved(NoInputTakesIt still) -> {
                    least = less;
                    leastWhy = still;
                }
                case WaysNoInputTakes.Asked.NotProved _ -> { }
                case WaysNoInputTakes.Asked.StoppedAt(Figure figure) ->
                        stoppedAt = Optional.of(figure);
            }
        }
        for (DecisionPath.Consulted each : path.consulted()) {
            List<DecisionPath.Consulted> without = new ArrayList<>(least.consulted());
            without.remove(each);
            if (without.isEmpty() && least.passed().isEmpty()) {
                continue;
            }
            DecisionPath less = new DecisionPath(without, least.passed());
            Optional<NoInputTakesIt> still = noInputTakes(less).proof();
            if (still.isPresent()) {
                least = less;
                leastWhy = still.get();
            }
        }
        proved.add(least, excludedAs(least, leastWhy, stoppedAt));
    }

    /**
     * What a least proof says {@code least} is: a way no input takes where it was had of the
     * conditions alone; one the proof did not tell where a construction it keeps is one the figure
     * left unanswered; and otherwise a way every run of which stops at the constructions it keeps.
     */
    private static DecisionReading.Excluded excludedAs(DecisionPath least, NoInputTakesIt why,
                                                       Optional<Figure> stoppedAt) {
        DecisionReading.Ruled way = new DecisionReading.Ruled(least.rule(), least.steps(), true,
                least.passed());
        if (least.passed().isEmpty()) {
            return new DecisionReading.ImpossiblePath(way, why);
        }
        return stoppedAt.<DecisionReading.Excluded>map(figure ->
                        new DecisionReading.UndecidedAtAFigure(way, why, figure))
                .orElseGet(() -> new DecisionReading.EveryRunStops(way, why));
    }

    /**
     * Whether no input takes {@code path}, a way the reading arrived at the end of the body by,
     * held with the ways joined where it is proved. A way can come to every condition it consulted
     * without one join that put them together — both sides of an operator that stops when its
     * answer is settled are one side of it, and a body of one fork is never joined to more — and it
     * is asked here, where every way ends.
     */
    boolean takenByNoInput(DecisionPath path) {
        Optional<NoInputTakesIt> none = noInputTakes(path).proof();
        none.ifPresent(why -> proveWithLess(path, why));
        return none.isPresent();
    }

    /** Whether no input brings out every condition {@code path} consulted as it did and gets past
     *  every construction it goes through: proved, not proved, or not known for the figure. */
    private WaysNoInputTakes.Asked noInputTakes(DecisionPath path) {
        return proved.whyNoInputTakes(path.way(), () -> new WayToTheBorder(path.stated())
                .takenByNoInput(meanings.states().read().quantities().region(),
                        proved::takesIn));
    }

    @Override
    public Naming<DecisionPath> entering(ScopeStep step) {
        InputReads inside =
                reads.entering(step, meanings.states().symbols(), meanings.states().newtypes());
        return inside == reads ? this
                : new DecisionNaming(meanings, inside, numbering, mostArrivals, proved);
    }

    /**
     * That {@code value} came out {@code held}, as the distinction the body draws by it.
     *
     * <p>Read through {@link Condition}, which is the one reading of what a boolean subtree of a
     * body means, and turned into what it states by {@link ReachingCuts#stating} — the same
     * arithmetic every other reader of a comparison takes, so a line drawn on one and a column here
     * cannot come apart.
     *
     * <p>The connectives are not reached here: the reading of the ways settles an operator that
     * stops when its answer is settled, which is what puts the short-circuit in the rules. What
     * arrives is one condition, and what comes back is the columns it states.
     */
    @Override
    public DecisionPath side(Core value, boolean held) {
        Condition condition = Condition.of(value, reads, meanings.states().symbols(),
                meanings.states().newtypes(), numbering);
        List<DecisionMeanings.Read> decided = meanings.deciding(condition, held);
        // A side the reading of the ways let through and this reading sees no row take. Both ask
        // which answers a value can give of the same reading, so they part only where it was read
        // under different names — and then this naming has no words for the side, which is what
        // null is ({@link Naming#side}): the way stays, short of whole, and is not dropped on the
        // word of one of two readings that disagree.
        if (decided == null) {
            return null;
        }
        DecisionPath path = DecisionPath.NOWHERE;
        for (DecisionMeanings.Read each : decided) {
            path = path.and(each.answer(), shownBy(each.answer(), condition, held),
                    each.onTheWay(), each.said(), each.cases());
            if (path == null) {
                return null;
            }
        }
        return path;
    }

    @Override
    public DecisionPath matchCase(Core.Match match, int part) {
        // Nothing, for an arm every row at the fork takes, which decides nothing.
        return meanings.entering(match, part, reads, numbering)
                .map(read -> atAnArm(read, match.occurrence(), part))
                .orElse(DecisionPath.NOWHERE);
    }

    /**
     * That a run got past {@code construction}: each clause of the invariant of the type it builds
     * holding of what it is handed, gone through by the way a clause apiece and asked of a row
     * composed for it. A clause apiece, so that a proof that no input takes the way is had without
     * each clause it does not need, one at a time ({@link #proveWithLess}). One way through every
     * clause, made at once. Nothing where the type holds its values to no invariant, which a run
     * gets past whatever it hands it.
     */
    @Override
    public Optional<DecisionPath> passing(Core.Construct construction) {
        List<PassedConstruction> clauses = meanings.constructing(construction, reads, numbering);
        return clauses.isEmpty() ? Optional.empty()
                : Optional.of(new DecisionPath(List.of(), clauses));
    }

    /**
     * The distinction the arm is an answer of.
     *
     * <p>For an {@code if}, the fork's own condition coming out the way this arm is under. Asked
     * where the ways the condition comes out could not all be written down, which is what a
     * condition whose value this reading cannot work out leaves — a call to one of the language's
     * own operations among them. The fork is still one distinction with two answers, and the arms
     * are those answers: run together they would report a distinction the body draws as one it does
     * not, and both arms would carry the same empty path. The same condition the reading would have
     * named had it been able to value it, which is why it is asked for the same way: a column
     * minted here instead would be a second name for one condition, and the two accounts of it would
     * agree about nothing.
     *
     * <p>Seen at the arm. Whatever the condition coming out that way states, a run down the arm is
     * a run that brought it out that way, so a column of it nothing else records is seen there —
     * the way {@link #seenAtTheArm} sees a way the condition's ways could be written down as.
     *
     * <p>For an attempt, the arm itself. Whether the invariant held is a condition no expression of
     * the body states, so there is no condition to ask for; the arm is a column this reading names
     * and says it cannot read, and a run through it is seen at the arm the way a run through a case
     * of a {@code match} is.
     */
    @Override
    public DecisionPath forkArm(Core fork, int part) {
        return switch (Choice.decidingArm(fork, part)) {
            case Choice.Decides.ACondition(Core.If iff, boolean holding) -> {
                DecisionPath stated = side(iff.cond(), holding);
                yield stated == null ? null : atTheArm(iff, part, stated);
            }
            case Choice.Decides.ItWasBuilt(Core.IfConstructed attempt) -> atAnArm(
                    meanings.attempting(attempt, part, attempt.then().pos(), reads, numbering),
                    attempt.occurrence(), part);
            case Choice.Decides.ItDeparted departed -> atAnArm(
                    meanings.attempting(departed.attempt(), part, departed.on().body().pos(),
                            reads, numbering),
                    departed.attempt().occurrence(), part);
            // Named by matchCase, which is asked of the match and not of a fork in general.
            case Choice.Decides.ACase _ -> throw new IllegalStateException(
                    "a case of a match at " + fork.pos() + " was asked of as an arm of a fork");
            case Choice.Decides.ByArgumentRelations _ -> throw new IllegalStateException(
                    "an operation the library defines by cases at " + fork.pos()
                            + " was asked of as an arm of a fork, and no walk enters one");
        };
    }

    /**
     * The way, with each condition on it that nothing records seen at the arm.
     *
     * <p>A truth the body was handed is a column this reading states in full and no construct of
     * the model answers, so a rule through it is one no run is recognised at — until the fork that
     * takes it is one the way is the only way into. A run at the arm then took the way, and so
     * every condition on it came out the way the rule says.
     *
     * <p>A way whose value the reading could not work out says nothing of the condition, and the
     * condition coming out the arm's way is put on it: the column {@link #forkArm} names, which is
     * the one the arm is taken on.
     *
     * <p>Nothing, for a way this reading could not write down whole: the column it has no words for
     * is not on the path, and the arm would be seen standing for a rule that turns on less than the
     * way does. And the way as it is, for a fork the model does not state — one inside the
     * language's own operations has no arm a run is recorded at.
     */
    @Override
    public DecisionPath seenAtTheArm(Core.If fork, int part, Arrival<DecisionPath> onlyWay) {
        if (!onlyWay.isComplete()) {
            return null;
        }
        DecisionPath way = onlyWay.path();
        if (onlyWay.value() == Truth.UNREAD) {
            DecisionPath stated = side(fork.cond(), part == 0);
            way = stated == null ? null : way.and(stated);
        }
        return way == null ? null : atTheArm(fork, part, way);
    }

    /**
     * Told apart, because every way this writes into an arm among others is one it wrote down whole
     * where it went ({@link #oneOfTheWaysIn}): two of them part where one condition both ran came
     * out two ways, and each records that where the condition is stated. A condition this sees at
     * the arm is seen there short of an operand the other ways ran ({@link ShownBy.AtAnArmShortOf}),
     * which is not what a run on another way is seen doing.
     */
    @Override
    public boolean toldApart(List<DecisionPath> ways) {
        return true;
    }

    /**
     * The way, with each condition settled short of an operand seen at the arm taken without that
     * operand having run — where every run down the arm ran the operator.
     *
     * <p>Only then does a run down the arm that did not reach the operand say the left settled.
     * Under {@code x > 0 && (flag && n > 0)} the inner {@code &&} runs only where {@code x > 0}
     * held, and a run down the {@code else} arm with {@code n > 0} not run may have stopped at
     * {@code x > 0} and never asked {@code flag}.
     *
     * <p>Nothing, for a way this reading could not write down whole or could not value, as for
     * {@link #seenAtTheArm}: and here the arm is not even the one way's, so it says less still.
     */
    @Override
    public WayWritten<DecisionPath> oneOfTheWaysIn(Core.If fork, int part,
                                                   Arrival<DecisionPath> taken) {
        if (taken.value() == Truth.UNREAD || !taken.isComplete()) {
            return new WayWritten.NoWords<>();
        }
        DecisionPath way = taken.path();
        ModelOccurrence stated = forkStated(fork);
        if (stated == null) {
            return new WayWritten.As<>(way);
        }
        // Worked out at the first condition settled short of an operand, which most ways have none
        // of, and not once for every way into the arm.
        List<Set<ModelOccurrence>> alwaysRun = new ArrayList<>(1);
        return new WayWritten.As<>(way.seenAgain(shown -> {
            if (!(shown instanceof ShownBy.ShortOf(var _, var notReached))) {
                return shown;
            }
            if (alwaysRun.isEmpty()) {
                alwaysRun.add(alwaysRun(fork, part));
            }
            return alwaysRun.getFirst().contains(notReached)
                    ? new ShownBy.AtAnArmShortOf(stated, part, notReached) : shown;
        }));
    }

    /** The operands every run down arm {@code part} of {@code fork} ran, where a run through one
     *  is recorded at the operand itself. */
    private Set<ModelOccurrence> alwaysRun(Core.If fork, int part) {
        Set<ModelOccurrence> out = new LinkedHashSet<>();
        for (Core right : WhatAConditionRuns.whenItCameOut(fork.cond(), part == 0, reads,
                meanings.states().symbols(), meanings.states().newtypes()).mayNotRun()) {
            recordedAsItself(right).ifPresent(out::add);
        }
        return out;
    }

    /**
     * The left's one way of going on, with what nothing records on it seen where the right is: a
     * run recorded at the right ran it, which is what the left going on is.
     *
     * <p>Only where the right is itself the construct a run through it is recorded at. A right that
     * is a name for a truth worked out before the operator ran is recorded where it was worked out,
     * whichever way the left came out.
     */
    @Override
    public DecisionPath wentOn(Core.Binary operator, DecisionPath left,
                               Arrival<DecisionPath> right) {
        Optional<ModelOccurrence> recorded = recordedAsItself(operator.right());
        if (recorded.isEmpty() || right.value() == Truth.UNREAD) {
            return left;
        }
        ShownBy seen = new ShownBy.AtAnOutcome(recorded.get(), right.value() == Truth.TRUE);
        return left.seenAgain(shown -> switch (shown) {
            case ShownBy.NothingIsRecorded _, ShownBy.ShortOf _ -> seen;
            case ShownBy.AtAnOutcome _, ShownBy.AtAnArm _, ShownBy.AtAnArmShortOf _ -> shown;
        });
    }

    /**
     * The left's one way of settling the answer, with what nothing records on it said to have been
     * settled short of the right — which a fork whose condition always runs the operator turns
     * into a place to be seen at ({@link #oneOfTheWaysIn}).
     *
     * <p>A condition already settled short of an operand further in keeps that one: the operand
     * nearest it is the one whose not having run says how it came out.
     */
    @Override
    public DecisionPath stoppedShort(Core.Binary operator, DecisionPath left) {
        Optional<ModelOccurrence> recorded = recordedAsItself(operator.right());
        if (recorded.isEmpty()) {
            return left;
        }
        return left.seenAgain(shown -> shown instanceof ShownBy.NothingIsRecorded(var condition)
                ? new ShownBy.ShortOf(condition, recorded.get()) : shown);
    }

    /**
     * {@code path} with every condition nothing records seen at arm {@code part} of {@code fork},
     * or as it is where the model states no such fork.
     *
     * <p>Every one of them, settled short of an operand or not: the path is the only way into the
     * arm, so the arm alone says each came out the way the path says.
     */
    private static DecisionPath atTheArm(Core.If fork, int part, DecisionPath path) {
        ModelOccurrence stated = forkStated(fork);
        if (stated == null) {
            return path;
        }
        ShownBy arm = new ShownBy.AtAnArm(stated, part);
        return path.seenAgain(shown -> switch (shown) {
            case ShownBy.NothingIsRecorded _, ShownBy.ShortOf _ -> arm;
            case ShownBy.AtAnOutcome _, ShownBy.AtAnArm _, ShownBy.AtAnArmShortOf _ -> shown;
        });
    }

    /** The fork of the model {@code fork} is, or null for one the model does not state — one inside
     *  the language's own operations, or one this compiler composed, which has no place at all. */
    private static ModelOccurrence forkStated(Core.If fork) {
        return Optional.ofNullable(fork.occurrence()).flatMap(ModelOccurrence::statedAt)
                .orElse(null);
    }

    /**
     * The construct of the model {@code value} itself is, where a run through it is recorded there:
     * a comparison, or an application of one of the language's operations, written where it stands
     * and not reached through a name.
     *
     * <p>An application the library writes in the language is met as the copy of it the body was
     * given, and the reading of the ways takes no truth of that copy's code but the one its answer
     * comes out as, at the node it is entered at; what a run answered there is recorded as the
     * application's ({@link ACopyOfAnApplication}).
     */
    private static Optional<ModelOccurrence> recordedAsItself(Core value) {
        Core e = Core.withoutStanding(value);
        Optional<ModelOccurrence> itself = switch (e) {
            case Core.Binary binary when Comparison.of(binary).isPresent()
                    && binary.occurrence() != null ->
                    ModelOccurrence.statedAt(binary.occurrence());
            case Core.PreservedCall applied when applied.occurrence().isWritten() ->
                    ModelOccurrence.statedAt(applied.occurrence());
            case Core.Call call when call.isAWrittenCallOfABehaviorAnsweringATruth() ->
                    ModelOccurrence.statedAt(call.occurrence());
            default -> Optional.empty();
        };
        if (itself.isPresent()) {
            return itself;
        }
        ACopyOfAnApplication copy = ACopyOfAnApplication.of(e);
        return copy == null ? Optional.empty() : ModelOccurrence.statedAt(copy.application());
    }

    /**
     * A path through one arm of a fork, carrying {@code read} and seen at that arm of the model.
     *
     * <p>A fork no construct of the model states — one inside the language's own operations — has
     * no arm a run is recorded at, and says so rather than being left off the path.
     */
    private static DecisionPath atAnArm(DecisionMeanings.Read read, ConstructOccurrence fork,
                                        int part) {
        ModelOccurrence stated = ModelOccurrence.statedAt(fork).orElse(null);
        return DecisionPath.NOWHERE.and(read.answer(), stated == null
                ? new ShownBy.NothingIsRecorded(read.answer().condition())
                : new ShownBy.AtAnArm(stated, part), read.onTheWay(), read.said(),
                read.cases());
    }

    @Override
    public int mostArrivals() {
        return mostArrivals;
    }

    /**
     * Where a run through one condition is recorded, said in the model's words.
     *
     * <p>The construct of the model that answers the truth, which is what the tree the rules are
     * read off and the tree that runs agree about: a comparison, or an application of one of the
     * language's operations. A condition with no such construct — a truth asked of a name the body
     * was handed — has none to be seen at, and says so rather than being left off the path.
     */
    private static ShownBy shownBy(DecidedCondition answer, Condition condition, boolean held) {
        Optional<ModelOccurrence> answered = answeredAt(condition);
        return answered.isPresent() ? new ShownBy.AtAnOutcome(answered.get(), held)
                : new ShownBy.NothingIsRecorded(answer.condition());
    }

    /** The construct of the model {@code condition}'s truth is answered by, where it is one. */
    static Optional<ModelOccurrence> answeredAt(Condition condition) {
        return switch (condition) {
            case Condition.Compares one -> one.states();
            case Condition.Truth truth -> recordedAsItself(truth.value());
            case Condition.Joined _ -> Optional.empty();
        };
    }
}
