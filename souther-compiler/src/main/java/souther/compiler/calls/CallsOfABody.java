package souther.compiler.calls;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import souther.compiler.calls.CallStructure.Answered;
import souther.compiler.calls.CallStructure.Arm;
import souther.compiler.calls.CallStructure.Called;
import souther.compiler.calls.CallStructure.InOrder;
import souther.compiler.calls.CallStructure.NotRead;
import souther.compiler.calls.CallStructure.OneOf;
import souther.compiler.calls.CallStructure.Taken;
import souther.compiler.calls.CallStructure.Why;
import souther.compiler.check.AnalysisBody;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.check.Choice;
import souther.compiler.core.Core;
import souther.compiler.core.Evaluated;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.Type;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

/**
 * Reads the {@link CallStructure} of a body off the tree an analysis reads.
 *
 * <p>Two readings of an expression, and which one is asked is where the expression stands. What
 * evaluating it calls ({@link #calledBy}) is asked of every expression. What the behavior answers
 * with ({@link #answering}) is asked only down the positions whose value is the body's own — the
 * body of a binding, an arm of a choice — so a value worked out on the way, in an argument or in
 * what a name is bound to, is never taken for the answer.
 *
 * <p>The order is {@link Evaluated}'s and the arms are {@link Choice}'s. This asks both and decides
 * neither, so a node whose parts run in an order of its own, or a new way of deciding an arm, is
 * answered for there and read the same here.
 *
 * <p>The tree is the one the analysis reads, where an operation of the language stands as itself
 * and a helper that does not recur stands as its body where it is applied. So a choice met here is
 * one the model writes, and the walk an operation of the library does is no part of it.
 *
 * <p><b>Only a behavior's own body calls a behavior</b> (spec §a-helper-does-not-call-a-behavior).
 * A helper, a value of the module and an operation of the library name none, so a call of one of
 * them left standing — a helper that recurs is — is no call here and hides none. What such a
 * callee can do is apply a function it was handed, and a function that calls is answered for where
 * it is handed over ({@link #handedOver}).
 */
public final class CallsOfABody {

    private final Function<ValueName.Behavior, BehaviorImplementation> implemented;

    private CallsOfABody(Function<ValueName.Behavior, BehaviorImplementation> implemented) {
        this.implemented = implemented;
    }

    /**
     * The calls {@code body} makes.
     *
     * @param implemented where the body of a behavior comes from
     */
    public static CallStructure of(
            AnalysisBody body, Function<ValueName.Behavior, BehaviorImplementation> implemented) {
        return new CallsOfABody(implemented).answering(body.core());
    }

    /** What a run through {@code e} calls, and where it answers with what {@code e} comes to. */
    private CallStructure answering(Core e) {
        Core bare = Core.withoutStanding(e);
        return switch (bare) {
            case Core.LetIn let -> inOrder(List.of(calledBy(let.value()), answering(let.body())));
            case Core.If _, Core.Match _, Core.IfConstructed _ -> chosen(bare, this::answering);
            // Answers nothing: a run that gets here ends here.
            case Core.Unreachable _ -> InOrder.NOTHING;
            default -> inOrder(List.of(calledBy(bare), new Answered(builtAs(bare))));
        };
    }

    /** The case {@code e} builds, where it is a value of a data written here. */
    private static Optional<TypeSymbol> builtAs(Core e) {
        return switch (Core.withoutStanding(e)) {
            case Core.Construct made -> Optional.of(made.typeName());
            case Core.UnitValue unit -> Optional.of(unit.data());
            default -> Optional.empty();
        };
    }

    /** What evaluating {@code e} calls. */
    private CallStructure calledBy(Core e) {
        Core bare = Core.withoutStanding(e);
        return switch (bare) {
            case null -> InOrder.NOTHING;
            case Core.LetIn let -> inOrder(List.of(calledBy(let.value()), calledBy(let.body())));
            case Core.If _, Core.Match _, Core.IfConstructed _ -> chosen(bare, this::calledBy);
            case Core.Call call -> inOrder(List.of(parts(call), handedOver(call.args()),
                    reached(call)));
            case Core.PreservedCall kept -> inOrder(List.of(parts(kept),
                    handedOver(kept.args()), standing(kept)));
            // Which function the name holds is not read, so neither is what applying it calls.
            case Core.Apply apply -> inOrder(List.of(parts(apply),
                    new NotRead(Why.A_FUNCTION_IS_APPLIED, apply.pos())));
            default -> parts(bare);
        };
    }

    /** What the parts of {@code e} that run where it does call, in the order they run. */
    private CallStructure parts(Core e) {
        List<CallStructure> out = new ArrayList<>();
        for (Evaluated.Step step : Evaluated.inOrder(e)) {
            switch (step) {
                case Evaluated.Step.Always always -> out.add(calledBy(always.expression()));
                // What is asked has run already, as the step before this one. So the choice is
                // between what runs where it came out one way and nothing where it came out the
                // other, and asks nothing again.
                case Evaluated.Step.OnlyWhere only -> out.add(oneOf(e.pos(), List.of(
                        new Arm(new Taken.ACondition(only.asked().pos(), only.comesOut()),
                                calledBy(only.expression())),
                        new Arm(new Taken.ACondition(only.asked().pos(), !only.comesOut()),
                                InOrder.NOTHING))));
            }
        }
        return inOrder(out);
    }

    /** What decides {@code fork} and then one of its arms, each read by {@code arm}. */
    private CallStructure chosen(Core fork, Function<Core, CallStructure> arm) {
        List<Arm> arms = new ArrayList<>();
        for (Choice.Arm each : Choice.of(fork).arms()) {
            arms.add(new Arm(taken(each.decidedBy()), arm.apply(each.answers())));
        }
        return inOrder(List.of(parts(fork), oneOf(fork.pos(), arms)));
    }

    private static Taken taken(Choice.Decides decides) {
        return switch (decides) {
            case Choice.Decides.ACondition condition ->
                    new Taken.ACondition(condition.cond().pos(), condition.holding());
            case Choice.Decides.ACase aCase -> new Taken.ACase(aCase.arm().pattern().caseTypes());
            case Choice.Decides.ItWasBuilt built ->
                    new Taken.ItWasBuilt(built.attempt().construct().typeName());
            case Choice.Decides.ItDeparted departed -> new Taken.ItDeparted(departed.on().clause());
            // How the arguments of an operation stand chooses which of them it answers, and every
            // one of them has run by then. Nothing here opens a call as such a choice.
            case Choice.Decides.ByArgumentRelations _ -> throw new IllegalStateException(
                    "a choice between the arguments of an operation is no choice of what runs");
        };
    }

    /** What a call of something a module declares is, once its arguments have run. */
    private CallStructure reached(Core.Call call) {
        return call.fn() instanceof Core.Reached.OfDeclaration declared
                && declared.reaches() instanceof Core.Reaches.ABehavior(ValueName.Behavior behavior)
                ? called(behavior, call.pos()) : InOrder.NOTHING;
    }

    /** What an operation left standing is, once its arguments have run. */
    private CallStructure standing(Core.PreservedCall kept) {
        return kept.operation() instanceof ValueName.Behavior behavior
                ? called(behavior, kept.pos()) : InOrder.NOTHING;
    }

    private Called called(ValueName.Behavior behavior, SourcePos at) {
        return new Called(behavior, implemented.apply(behavior), at);
    }

    /**
     * What handing {@code args} to whatever is applied leaves unread: what takes a value may use
     * it, as many times as it likes, and the calls using it makes are made there and not placed.
     */
    private CallStructure handedOver(List<Core> args) {
        List<CallStructure> out = new ArrayList<>();
        for (Core arg : args) {
            if (usingItMayCall(arg)) {
                out.add(new NotRead(Why.A_FUNCTION_IS_HANDED_OVER, arg.pos()));
            }
        }
        return inOrder(out);
    }

    /**
     * Whether using what {@code e} comes to may call: applying it where it is a function, or
     * applying a function reached through it — one it holds, or one it answers with.
     *
     * <p>A second question beside {@link #calledBy}, and not answered by it. Working out a function
     * calls nothing whatever applying it does, so that {@code e} calls nothing says nothing of the
     * value it leaves.
     *
     * <p>No is said only where it is read off: of a value no function is reached through, and of a
     * function written here whose body calls nothing and leaves a value of which the same holds.
     * Every other value a function may be reached through — a name, a list or a tuple, an answer
     * of something applied — may call, and what it was bound to or built of is not gone back to.
     */
    private boolean usingItMayCall(Core e) {
        Core bare = Core.withoutStanding(e);
        if (bare == null || !reachesAFunction(bare.type())) {
            return false;
        }
        return !(bare instanceof Core.Block block)
                || !calledBy(block.body()).equals(InOrder.NOTHING)
                || usingItMayCall(block.body());
    }

    /**
     * Whether a function may be reached through a value of {@code type}: the type is one, or holds
     * one at any depth — an element, a member, a key, what a function takes or answers.
     *
     * <p>A data holds none, since a field takes no function (spec §blocks), so a name of one is
     * not gone into. A type nothing has settled may stand for a function.
     */
    static boolean reachesAFunction(Type type) {
        return Type.mentions(type, held -> held instanceof Type.FnOf || held instanceof Type.Open);
    }

    /** {@code parts} one after another, with what calls nothing left out. */
    private static CallStructure inOrder(List<CallStructure> parts) {
        List<CallStructure> out = new ArrayList<>();
        for (CallStructure part : parts) {
            if (part instanceof InOrder(List<CallStructure> of)) {
                out.addAll(of);
            } else {
                out.add(part);
            }
        }
        return out.size() == 1 ? out.getFirst() : new InOrder(out);
    }

    /** A choice between {@code arms}, which is nothing where no arm of it calls or answers. */
    private static CallStructure oneOf(SourcePos at, List<Arm> arms) {
        return arms.stream().allMatch(arm -> arm.then().equals(InOrder.NOTHING))
                ? InOrder.NOTHING : new OneOf(at, arms);
    }
}
