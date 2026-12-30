package souther.compiler.partition;

import souther.compiler.check.ClosureUses;
import souther.compiler.check.WhatARunMayEndFor;
import souther.compiler.core.Core;
import souther.compiler.core.Evaluated;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Quantity;
import souther.compiler.semantics.HowAClosureIsApplied;
import souther.compiler.types.BindingId;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Whether every row a count is read over gets through what a run works out up to the comparison
 * reading it, the comparison included, as the witness of the count did.
 *
 * <p>The rows are the witness's two elements over again, so many of each, with everything else the
 * witness holds. What the run works out is everything before the comparison — the value of each
 * {@code let} it is under, each operand and condition evaluated before the part it is in — and the
 * comparison itself, operands and operator alike: a count written inline is worked out inside the
 * comparison, and so is anything beside it there. Each part of that is one of four things.
 *
 * <p>A part that reads nothing of the container is worked out on what the witness holds, and comes
 * out as it did there. A name read works nothing out. The walk the count was read off applies a
 * step to every element, handing it the element alone, with nothing carried from one application
 * to the next and nothing of the container read inside it: each application is of an element the
 * witness held, on what the witness held besides, and comes out as it did there, and what the walk
 * keeps is the count, never more than the container holds ({@link Quantity.HowManyMeet}). Which
 * call that is, is the reading's to say, and it says so where it reads the count
 * ({@link Pullback.OnTheInput#readOff}): a count it names no call for is read off nothing here,
 * and nothing is shown of it. Anything else reading the container is worked out on a container
 * the witness never held, and is let through only where what it is ends no run on its own
 * ({@link WhatARunMayEndFor#itself}) and every part of it is one of the four in turn — a size taken
 * of the container, the comparison of two numbers. A fold, a lookup, a helper walking the
 * container, a walk that keeps a number of elements other than the count, is none of them.
 *
 * <p>Of the tree the analysis reads, where the language's operations stand as the calls they are.
 */
final class WhatARunWorksOutBeforeACount {

    private WhatARunWorksOutBeforeACount() {}

    /**
     * {@code witnesses}, kept for a count only where every row it is read over gets through what a
     * run works out up to {@code comparison}, a node of {@code root}'s tree; none where
     * {@code comparison} is not in it, or stands in a closure, whose applications are not the one
     * run a witness is of.
     *
     * <p>Worked out where a count is first asked about, and once for each count: every comparison
     * of a body is read with this beside it, and few of them read a count.
     *
     * @param reads      the names as they stand at the comparison
     * @param readOff    the call each count the reading of the comparison made was read off
     *                   ({@link Pullback.OnTheInput#readOff}), asked where a count first is
     * @param parameters the binding each parameter of the behavior is read on, by its name
     */
    static ComparisonWitnesses.AtAComparison past(Core root, Core comparison, InputReads reads,
                                      Supplier<Map<Quantity.HowManyMeet, Core>> readOff,
                                      Map<BindingId, String> parameters,
                                      ComparisonWitnesses.AtAComparison witnesses) {
        Map<Quantity.CountedOverAContainer, Boolean> getsThrough = new HashMap<>();
        List<Optional<List<Core>>> worked = new ArrayList<>(1);
        return new ComparisonWitnesses.AtAComparison() {
            @Override
            public CountWitnesses.Sought of(Quantity.CountedOverAContainer count) {
                if (root == null) {
                    return CountWitnesses.Sought.NOTHING;
                }
                if (worked.isEmpty()) {
                    worked.add(workedOutBefore(root, comparison)
                            .map(before -> andThen(before.onSomeRun(), comparison)));
                }
                boolean through = worked.getFirst().isPresent()
                        && getsThrough.computeIfAbsent(count, asked -> getsThrough(
                                worked.getFirst().get(), asked,
                                asked instanceof Quantity.HowManyMeet meet
                                        ? readOff.get().get(meet) : null,
                                root, reads, parameters));
                return through ? witnesses.of(count) : CountWitnesses.Sought.NOTHING;
            }

            /** A row a run of which goes through the comparison asks nothing of what the run
             *  works out before it: the run is what is watched. */
            @Override
            public ReachWitnesses.Sought reached(List<TakenConstraint> conditions) {
                return witnesses.reached(conditions);
            }

            @Override
            public BehaviorInputs.SameValue sameValue() {
                return witnesses.sameValue();
            }
        };
    }

    /**
     * Whether every one of {@code parts} is let through for {@code count}, a count of elements
     * that meet a statement read off {@code counted} — never where the reading names no call it was
     * read off — or a count of different values, which is read off no one call but a chain of
     * them over the container: each part reading the container is then let through where nothing
     * under it, the closures written at it included, ends a run, whatever the container holds.
     */
    private static boolean getsThrough(List<Core> parts, Quantity.CountedOverAContainer count,
                                       Core counted, Core root, InputReads reads,
                                       Map<BindingId, String> parameters) {
        if ((counted == null && count instanceof Quantity.HowManyMeet)
                || !(count.container() instanceof DecisionSubject.AnInput(TermPath container,
                        var _))) {
            return false;
        }
        BindingId parameter = parameterOf(container, parameters);
        if (parameter == null) {
            return false;
        }
        Set<BindingId> ofTheContainer = WhatABodyReads.namesMadeOf(root, Set.of(parameter));
        if (counted == null) {
            return parts.stream().noneMatch(part -> WhatABodyReads.anyOf(part, ofTheContainer)
                    && !WhatARunMayEndFor.endsNoneBeneath(part));
        }
        Within asked = new Within(parameter, ofTheContainer, reads,
                Core.withoutStanding(counted));
        return parts.stream().allMatch(asked::letsThrough);
    }

    /** The binding of the parameter {@code container} is under, or null where none is. */
    private static BindingId parameterOf(TermPath container, Map<BindingId, String> parameters) {
        for (Map.Entry<BindingId, String> each : parameters.entrySet()) {
            if (each.getValue().equals(container.head())) {
                return each.getKey();
            }
        }
        return null;
    }

    /**
     * What a part is judged against, for a count of the elements of the container on
     * {@code parameter}.
     *
     * @param parameter      the binding of the parameter the container is under
     * @param ofTheContainer that binding, and every name the body binds to a value reading it
     * @param reads          the names as they stand at the comparison
     * @param counted        the call the count was read off, as the reading names it
     */
    private record Within(BindingId parameter, Set<BindingId> ofTheContainer, InputReads reads,
                          Core counted) {

        /** Whether {@code e} is one of the four things a part may be. */
        boolean letsThrough(Core e) {
            if (!WhatABodyReads.anyOf(e, ofTheContainer)) {
                return true;
            }
            Core bare = Core.withoutStanding(e);
            if (bare instanceof Core.Read) {
                return true;
            }
            if (bare == counted) {
                return aWalkOfItsElements(bare)
                        && argumentsBesideTheStep(bare).stream().allMatch(this::letsThrough);
            }
            if (bare instanceof Core.Block) {
                return false;
            }
            for (Core each : Core.subexpressionsAt(bare)) {
                if (!WhatARunMayEndFor.itself(each).endsNone()) {
                    return false;
                }
            }
            boolean[] every = {true};
            Core.forEachChild(bare, child -> every[0] = every[0] && letsThrough(child));
            return every[0];
        }

        /**
         * Whether {@code e} is a call applying one closure, which it alone applies, to every
         * element of the container as it is, handing it the element and nothing an application
         * before it made, and reading nothing of the container inside it.
         */
        private boolean aWalkOfItsElements(Core e) {
            Core.Block step = stepOf(e);
            ClosureUses uses = step == null ? null : reads.usesOf(step);
            if (uses == null || uses.theOnlyApplication().isEmpty()
                    || WhatABodyReads.anyOf(step.body(), ofTheContainer)) {
                return false;
            }
            ClosureUses.Application applied = uses.theOnlyApplication().get();
            return applied.applied() == HowAClosureIsApplied.TO_EVERY_ELEMENT
                    && applied.call() == e
                    && applied.madeByTheApplicationsBefore().isEmpty()
                    && offTheParameter(applied.container(), parameter);
        }

        /** The one closure the call {@code e} is handed, or null where it is no call or is
         *  handed none or several. */
        private static Core.Block stepOf(Core e) {
            Core.Block step = null;
            for (Core arg : argumentsOf(e)) {
                if (Core.withoutStanding(arg) instanceof Core.Block block) {
                    if (step != null) {
                        return null;
                    }
                    step = block;
                }
            }
            return step;
        }

        /** What the call {@code e} is handed beside its closure. */
        private static List<Core> argumentsBesideTheStep(Core e) {
            return argumentsOf(e).stream()
                    .filter(arg -> !(Core.withoutStanding(arg) instanceof Core.Block))
                    .toList();
        }

        /** What the call {@code e} is handed, or nothing where it is no call. */
        private static List<Core> argumentsOf(Core e) {
            return switch (Core.withoutStanding(e)) {
                case Core.Call applying -> applying.args();
                case Core.PreservedCall applying -> applying.args();
                default -> List.of();
            };
        }
    }

    /** Whether {@code e} is the parameter on {@code parameter}, or a field of it read down some
     *  path: a value the row holds, which reading works nothing out. */
    private static boolean offTheParameter(Core e, BindingId parameter) {
        return switch (Core.withoutStanding(e)) {
            case Core.Read read -> read.binding().equals(parameter);
            case Core.FieldAccess access -> offTheParameter(access.target(), parameter);
            case Core.FieldProjection projection -> offTheParameter(projection.base(), parameter);
            default -> false;
        };
    }

    /**
     * What a run works out before {@code comparison}, a node of {@code root}'s tree, in the order
     * it does — or empty where it is not in the tree, or stands in a closure no call it is handed
     * to applies.
     *
     * <p>The value of every {@code let} whose body it is in, and every part of each node on the
     * way that runs before the part it is in: an operand before it, a condition deciding the
     * branch it is in. Each says whether every run works it out, so a reader taking the parts that
     * run only on some runs for running, and one leaving them out, read one account.
     *
     * <p>Where the way goes into a closure a call is handed, the call whole: whatever it is
     * handed beside the closure is worked out before it applies the closure, and every
     * application of the closure before the one the comparison is reached in runs the closure's
     * body whole, the parts after the comparison as well, as the call's own working out between
     * applications does. Read whole the call says more than any one application runs, which asks
     * more of the way and never less.
     */
    private static Optional<BeforeAConstruction> workedOutBefore(Core root, Core comparison) {
        List<Core> way = root == null ? null : wayDownTo(root, comparison);
        if (way == null) {
            return Optional.empty();
        }
        List<WorkedOut> out = new ArrayList<>();
        for (int i = 0; i + 1 < way.size(); i++) {
            switch (way.get(i)) {
                case Core.Block block -> {
                    Core applying = applying(way, i, block);
                    if (applying == null) {
                        return Optional.empty();
                    }
                    out.add(new WorkedOut(applying, true));
                    return Optional.of(new BeforeAConstruction(out));
                }
                // Standing as a wider type works nothing out of its own.
                case Core.Widen _ -> { }
                case Core node -> out.addAll(workedOutGoingFrom(node, way.get(i + 1)));
            }
        }
        return Optional.of(new BeforeAConstruction(out));
    }

    /**
     * What a run works out at {@code node} before it goes on into {@code child}, a part of it, in
     * the order it does: every step of the node before the child, and every one where the child is
     * no step — an arm, a branch, the body of a {@code let}.
     */
    private static List<WorkedOut> workedOutGoingFrom(Core node, Core child) {
        return switch (node) {
            // What an attempt works out before it is built is what the construction is built of,
            // which the way meets one step down, at the construction.
            case Core.IfConstructed attempt when child == attempt.construct() -> List.of();
            // Standing as a wider type works nothing out of its own.
            case Core.Widen _ -> List.of();
            default -> workedOut(Evaluated.inOrder(node).stream()
                    .takeWhile(step -> step.expression() != child));
        };
    }

    /** The call that applies {@code block}, the {@code at}th node of {@code way}, which it is
     *  written at as an argument — or null where it stands under anything else. */
    private static Core applying(List<Core> way, int at, Core.Block block) {
        Core above = at == 0 ? null : way.get(at - 1);
        return above != null && Within.argumentsOf(above).stream()
                .anyMatch(arg -> Core.withoutStanding(arg) == block) ? above : null;
    }

    /**
     * The function value on the way down from {@code root} to {@code node} that no call it is
     * handed to applies ({@link #workedOutBefore}), with the node it stands under, the outermost
     * where there are several — or null where there is none, or {@code node} is not in the tree.
     */
    static NotHanded notHandedOnTheWay(Core root, Core node) {
        List<Core> way = root == null ? null : wayDownTo(root, node);
        if (way == null) {
            return null;
        }
        for (int i = 0; i < way.size(); i++) {
            switch (way.get(i)) {
                case Core.Block block -> {
                    if (applying(way, i, block) == null) {
                        return new NotHanded(block, i == 0 ? null : way.get(i - 1));
                    }
                }
                // A value standing as a wider type is a step of the way of its own, and the
                // function value it holds is met one step down.
                case Core.Widen _ -> { }
                default -> { }
            }
        }
        return null;
    }

    /** A function value no call it is handed to applies, and what it stands under: a
     *  {@code let} binding it to a name, or anything else that holds it. */
    record NotHanded(Core.Block closure, Core above) {}

    /**
     * Whether the way down from {@code from} to {@code node} goes into the body of a function
     * value, where what a run meets is met on each application and is not on the way the walk
     * carries alone: true as well where {@code node} is not under {@code from}.
     */
    static boolean goesIntoAFunctionValue(Core from, Core node) {
        List<Core> way = wayDownTo(from, node);
        if (way == null) {
            return true;
        }
        for (Core each : way.subList(0, way.size() - 1)) {
            switch (each) {
                case Core.Block _ -> {
                    return true;
                }
                // A value standing as a wider type is a step of the way of its own, and the
                // function value it holds is met one step down.
                case Core.Widen _ -> { }
                default -> { }
            }
        }
        return false;
    }

    /**
     * What a run works out going into another body at {@code at}, a node of {@code root}'s tree:
     * everything it works out before {@code at} ({@link #workedOutBefore}), and everything
     * {@code at} is handed but a function value, which a call works out before it applies the
     * function it is handed ({@link Evaluated#inOrder}); the body of such a function runs where it
     * is applied and is none of it. Empty where the way to {@code at} is not read.
     */
    static Optional<BeforeAConstruction> workedOutGoingIn(Core root, Core at) {
        return workedOutBefore(root, at).map(before ->
                before.then(new BeforeAConstruction(workedOut(Evaluated.inOrder(at).stream()))));
    }

    /**
     * What a run works out before it takes the step of {@code site}, a node of {@code root}'s tree
     * a run may stop at: everything before it on the way down from {@code root}, and then what the
     * site itself is worked out of, which a run works out before the step
     * ({@link #workedOutGoingIn}) — empty where that is not shown.
     *
     * <p>Not where a function value stands above the site, whose body runs where it is applied and
     * not where it is written: what a run works out before an application is the call's, and the
     * call holds the site. And not the construction an attempt tests, which takes the other arm
     * where it is refused and is no step a run stops at ({@link Evaluated#inOrder}).
     */
    static Optional<BeforeAConstruction> workedOutBeforeASite(Core root, Core site) {
        List<Core> toIt = root == null ? null : wayDownTo(root, site);
        if (toIt == null) {
            return Optional.empty();
        }
        for (int i = 0; i + 1 < toIt.size(); i++) {
            if (Evaluated.makesAFunction(toIt.get(i))
                    || !entersOnSomeRun(toIt.get(i), toIt.get(i + 1), site)) {
                return Optional.empty();
            }
        }
        return workedOutGoingIn(root, site);
    }

    /**
     * A part of what a run works out on its way to a step.
     *
     * @param every whether every run getting to the step works it out, and not only some
     */
    record WorkedOut(Core node, boolean every) {}

    /**
     * What a run works out before a step it gets to ({@link #workedOutBeforeASite}), and what the
     * step is made of, in the order it does.
     */
    record BeforeAConstruction(List<WorkedOut> parts) {

        BeforeAConstruction {
            parts = List.copyOf(parts);
        }

        /** Nothing worked out first: a run starting here. */
        static final BeforeAConstruction NOTHING = new BeforeAConstruction(List.of());

        /** Every part a run getting to the step may work out first, a part that runs only on some
         *  runs counted as running: what may end a run before it is in these. */
        List<Core> onSomeRun() {
            return parts.stream().map(WorkedOut::node).toList();
        }

        /** The parts every run getting to the step works out first: what a run that gets to it has
         *  got past is in these. */
        List<Core> onEveryRun() {
            return parts.stream().filter(WorkedOut::every).map(WorkedOut::node).toList();
        }

        /** What this says is worked out first, and then what {@code after} says. */
        BeforeAConstruction then(BeforeAConstruction after) {
            List<WorkedOut> both = new ArrayList<>(parts);
            both.addAll(after.parts());
            return new BeforeAConstruction(both);
        }
    }

    /** Whether {@code node} enters {@code child} on some run it runs on, on the way down to
     *  {@code made}: every part of it but a function value's body, which runs where it is
     *  applied, and the construction an attempt tests, which is the attempt's own deciding. */
    private static boolean entersOnSomeRun(Core node, Core child, Core made) {
        return switch (node) {
            // A value standing as a wider type enters what it holds whenever it runs.
            case Core.Widen _ -> true;
            case Core.Block _ -> false;
            case Core.IfConstructed attempt -> child != attempt.construct() || child != made;
            default -> true;
        };
    }

    /**
     * What every run that reaches {@code comparison}, a node of {@code root}'s tree, has worked out
     * by then — the comparison included — or none where it is not in the tree, or stands in a
     * closure.
     */
    static List<Core> alwaysWorkedOutUpTo(Core root, Core comparison) {
        return workedOutBefore(root, comparison)
                .map(before -> andThen(before.onEveryRun(), comparison)).orElse(List.of());
    }

    /** {@code before} and then {@code step}, which a run gets to past them. */
    private static List<Core> andThen(List<Core> before, Core step) {
        List<Core> out = new ArrayList<>(before);
        out.add(step);
        return Collections.unmodifiableList(out);
    }

    /**
     * What every run reaching {@code comparison}, a node of {@code root}'s tree, at the first
     * application of each closure it stands in has worked out by then, the comparison included,
     * and the calls applying those closures — none where it stands in no closure, and null where
     * it is not in the tree or stands in a closure no call it is handed to applies.
     *
     * <p>The first application of a closure comes after whatever its call is handed beside it, and
     * after nothing of the closure's body: the parts of the body before the comparison are worked
     * out as anywhere else.
     */
    static FirstApplication workedOutAtTheFirstApplication(Core root, Core comparison) {
        List<Core> way = root == null ? null : wayDownTo(root, comparison);
        if (way == null) {
            return null;
        }
        List<Core> out = new ArrayList<>();
        List<Applying> entered = new ArrayList<>();
        for (int i = 0; i + 1 < way.size(); i++) {
            switch (way.get(i)) {
                case Core.Block block -> {
                    Core applying = applying(way, i, block);
                    if (applying == null) {
                        return null;
                    }
                    // Whole, a closure beside this one included: which of the closures a call is
                    // handed it applies first is the call's, and one applied before this one has
                    // run its body by then.
                    for (Core arg : Within.argumentsOf(applying)) {
                        if (Core.withoutStanding(arg) != block
                                && out.stream().noneMatch(part -> part == arg)) {
                            out.add(arg);
                        }
                    }
                    entered.add(new Applying(applying, block));
                }
                case Core.Widen _ -> { }
                case Core node -> workedOutGoingFrom(node, way.get(i + 1)).stream()
                        .filter(WorkedOut::every).map(WorkedOut::node).forEach(out::add);
            }
        }
        out.add(comparison);
        return new FirstApplication(List.copyOf(out), List.copyOf(entered));
    }

    /**
     * What a run works out up to a comparison at the first application of each closure it stands
     * in ({@link #workedOutAtTheFirstApplication}).
     *
     * @param parts   what it works out, in order, the comparison last
     * @param entered each closure the comparison stands in, outermost first, with the call
     *                applying it
     */
    record FirstApplication(List<Core> parts, List<Applying> entered) {}

    /** A closure on the way to a comparison, and the call it is handed to. */
    record Applying(Core call, Core.Block closure) {}

    /**
     * Each of {@code steps} as worked out on the way to a comparison, but the function values among
     * them. The call a closure is handed to, and the arguments beside the closure, are filed whole
     * where the way enters the closure.
     *
     * <p>Evaluating a closure makes the function and runs nothing of its body. The body runs
     * where a call applies the function, and a call handed the closure beside the argument the
     * comparison stands in applies it after every argument, that one included ({@link Evaluated}).
     * A closure bound by a {@code let} is the same value: what its body does is the call that
     * applies the name, which is its own step where it comes.
     */
    private static List<WorkedOut> workedOut(Stream<Evaluated.Step> steps) {
        return steps.filter(step -> !Evaluated.makesAFunction(step.expression()))
                .map(step -> new WorkedOut(step.expression(),
                        step instanceof Evaluated.Step.Always))
                .toList();
    }

    /** The nodes from {@code e} down to {@code node}, both included, by identity — or null where
     *  {@code node} is not under {@code e}. */
    private static List<Core> wayDownTo(Core e, Core node) {
        if (e == node) {
            List<Core> out = new ArrayList<>();
            out.add(e);
            return out;
        }
        List<List<Core>> found = new ArrayList<>(1);
        Core.forEachChild(e, child -> {
            if (found.isEmpty()) {
                List<Core> below = wayDownTo(child, node);
                if (below != null) {
                    found.add(below);
                }
            }
        });
        if (found.isEmpty()) {
            return null;
        }
        List<Core> out = found.getFirst();
        out.addFirst(e);
        return out;
    }
}
