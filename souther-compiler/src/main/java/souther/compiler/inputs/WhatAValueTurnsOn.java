package souther.compiler.inputs;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.check.ScopeStep;
import souther.compiler.check.Symbols;
import souther.compiler.core.Core;
import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * What a reading of a value may ask of the choices taken on the way to it: which values decide the
 * choices it is made of, which of them may be taken as something else, and which names it reads as
 * one of several values.
 *
 * <p>A value is read to one thing wherever these are settled alike. So a reading that comes to a
 * value holds what is settled of these and of nothing else ({@link ChoicesTaken#bearingOn}), and a
 * value reached past two arms that say nothing of it is one value read one way.
 *
 * <p>What a closure is handed is known where it is applied and not where it is written: which
 * values decide a choice inside one is not known of the closure, and what a walk carries into its
 * step is what the step answered before, which the name it is carried under does not say. A value
 * made of either is said to turn on anything ({@link On#anything}), and is read with all that is
 * settled.
 */
record WhatAValueTurnsOn(Symbols symbols, DeclarationNewtypes newtypes)
        implements OfEachValue<ValueRead.Asked, WhatAValueTurnsOn.On> {

    /**
     * What a value turns on: what it asks itself, and what the values it is made of turn on, each
     * held as it is there. So however long a chain of values is, each holds what it asks itself and
     * no more, and what is settled of all of it is found by going down the chain once
     * ({@link ChoicesTaken#bearingOn}).
     *
     * <p>Told by which one it is: one is kept of each value.
     */
    static final class On {

        private final Set<ChoicesTaken.Settled> own;
        private final List<On> parts;
        private final boolean anything;

        private On(Set<ChoicesTaken.Settled> own, List<On> parts, boolean anything) {
            this.own = own;
            this.parts = parts;
            this.anything = anything;
        }

        /** What the value asks itself. */
        Set<ChoicesTaken.Settled> own() {
            return own;
        }

        /** What the values it is made of turn on, those that turn on nothing left out. */
        List<On> parts() {
            return parts;
        }

        /** Whether it may turn on what is settled of any value. */
        boolean anything() {
            return anything;
        }

        boolean isNothing() {
            return own.isEmpty() && parts.isEmpty() && !anything;
        }
    }

    WhatAValueTurnsOn {
        Objects.requireNonNull(symbols, "a value is made of what its declarations say");
        Objects.requireNonNull(newtypes, "a value is made of what its declarations say");
    }

    @Override
    public On known(ValueRead.Asked value) {
        return value.here().turningOn().at(value.place());
    }

    @Override
    public void keep(ValueRead.Asked value, On on) {
        value.here().turningOn().keep(value.place(), on);
    }

    @Override
    public NameMet nameMet(ValueRead.Asked value) {
        return value.nameMet();
    }

    @Override
    public Step<ValueRead.Asked, On> step(ValueRead.Asked value) {
        Set<ChoicesTaken.Settled> own = new HashSet<>();
        List<ValueRead.Asked> parts = new ArrayList<>();
        Set<ValueRead.Asked> closures = new HashSet<>();
        boolean unsaid = false;
        if (value.place() instanceof BindingId name) {
            WhatANameIs held = value.here().holdingOf(name);
            if (held.value() == null || held.oneOf().isPresent()) {
                own.add(value.here().valueOf(name));
            }
            parts.addAll(ValueRead.madeOf(name, value.here()).values());
            unsaid = parts.isEmpty() && held.at().isEmpty() && held.oneOf().isEmpty();
        } else {
            within((Core) value.place(), value.here(), own, parts, closures);
        }
        boolean whatItIsIsUnsaid = unsaid;
        return new Step<>(parts, made -> {
            boolean anything = whatItIsIsUnsaid || IntStream.range(0, parts.size()).anyMatch(
                    at -> closures.contains(parts.get(at)) && !made.get(at).isNothing());
            return joined(own, anything, made);
        });
    }

    /** What the nodes of {@code whole} read in {@code here} ask, and the values it is made of: the
     *  names it reads, and what it reads under names it binds itself. */
    private void within(Core whole, BindingEnvironment here, Set<ChoicesTaken.Settled> own,
                        List<ValueRead.Asked> parts, Set<ValueRead.Asked> closures) {
        Deque<Core> open = new ArrayDeque<>();
        open.push(whole);
        while (!open.isEmpty()) {
            Core node = Core.withoutStanding(open.pop());
            if (node instanceof Core.Read name) {
                parts.add(new ValueRead.Asked(ValueRead.placeOf(name), here));
                continue;
            }
            Denotation at = new Denotation(node, here.reading());
            RunsWhere.OfEachArm arms =
                    RunsWhere.takingEach(node, at.at(), symbols, newtypes);
            if (arms != null) {
                own.add(at.what());
                own.addAll(arms.asked());
            } else if (node instanceof Core.PreservedCall || node instanceof Core.Call) {
                own.add(at.what());
            }
            ScopeStep.forEachChild(node, (child, into) -> {
                BindingEnvironment inside = into instanceof ScopeStep.Same ? here
                        : here.reading().entering(into, symbols, newtypes).names();
                if (into instanceof ScopeStep.Block) {
                    ValueRead.Asked body = new ValueRead.Asked(ValueRead.placeOf(child), inside);
                    parts.add(body);
                    closures.add(body);
                } else if (inside == here) {
                    open.push(child);
                } else {
                    parts.add(new ValueRead.Asked(ValueRead.placeOf(child), inside));
                }
            });
        }
    }

    private static On joined(Set<ChoicesTaken.Settled> own, boolean anything, List<On> made) {
        // What turns on anything turns on no more for what it is made of.
        if (anything || made.stream().anyMatch(On::anything)) {
            return new On(Set.of(), List.of(), true);
        }
        List<On> parts = made.stream().filter(each -> !each.isNothing()).distinct().toList();
        // A name for a value turns on what the value does.
        return (own.isEmpty() && parts.size() == 1) ? parts.getFirst()
                : new On(Set.copyOf(own), parts, false);
    }
}
