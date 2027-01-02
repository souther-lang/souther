package souther.compiler.core;

import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Which names a tree reads, asked of the tree that runs.
 *
 * <p>One walk for the question a reader of a body asks of an expression: whether it reads a
 * binding anywhere inside it. A {@link Core.Read} says which binding it is, so a binding of the
 * same spelling further in is not the one asked about.
 */
public final class WhatABodyReads {

    private WhatABodyReads() {}

    /** Whether {@code e} reads the binding {@code binding} anywhere inside it. */
    public static boolean binding(Core e, BindingId binding) {
        return Core.anyNode(e, node -> node instanceof Core.Read read
                && read.binding().equals(binding));
    }

    /**
     * The names {@code read} reads, and the names the values {@code e} binds them to read, on
     * down: every name whose value goes into what {@code read} answers. Nothing where it is null.
     */
    public static Set<BindingId> namesReadBy(Core e, Core read) {
        Map<BindingId, List<Core>> values = valuesBoundIn(e);
        return namesReadThrough(read, WhatABodyReads::namesReadIn,
                name -> values.getOrDefault(name, List.of()));
    }

    /**
     * The names {@code read} reads, and those read by each expression {@code behind} says a name
     * stands for, on down: each name followed once. None where {@code read} is null.
     *
     * @param namesIn the names one expression reads ({@link #namesReadIn}), as whoever asks holds
     *                them
     */
    public static Set<BindingId> namesReadThrough(Core read,
                                                  Function<Core, Set<BindingId>> namesIn,
                                                  Function<BindingId, List<Core>> behind) {
        if (read == null) {
            return Set.of();
        }
        Set<BindingId> out = new LinkedHashSet<>(namesIn.apply(read));
        Deque<BindingId> left = new ArrayDeque<>(out);
        while (!left.isEmpty()) {
            for (Core each : behind.apply(left.pop())) {
                for (BindingId name : namesIn.apply(each)) {
                    if (out.add(name)) {
                        left.push(name);
                    }
                }
            }
        }
        return Collections.unmodifiableSet(out);
    }

    /**
     * Whether {@code handed}, applied twice to the same values, comes to the same: no function at
     * all, or a closure that asks nothing which may answer twice with two values. A function that
     * is no closure here has a body nothing here reads, and may.
     */
    public static boolean appliesToOneAnswer(Core handed) {
        if (!Type.holdsAFunction(handed.type())) {
            return true;
        }
        return Core.withoutStanding(handed) instanceof Core.Block closure
                && !Core.anyNode(closure.body(), WhatABodyReads::mayAnswerTwoValues);
    }

    /** Whether {@code node}, apart from what it is worked out of, may answer twice with two values. */
    public static boolean mayAnswerTwoValues(Core node) {
        return switch (Core.withoutStanding(node)) {
            case Core.Call call -> !(call.fn() instanceof Core.Reached reached
                    && reached.denotes().answersAlikeWhereverAsked());
            case Core.Apply _ -> true;
            case Core.Read name -> Type.holdsAFunction(name.type());
            default -> false;
        };
    }

    /** The values {@code e} binds each name to by a {@code let}. */
    public static Map<BindingId, List<Core>> valuesBoundIn(Core e) {
        Map<BindingId, List<Core>> values = new HashMap<>();
        Core.forEachDistinctNode(e, node -> {
            if (node instanceof Core.LetIn let && let.binder() != null
                    && let.binder().binding() != null) {
                values.computeIfAbsent(let.binder().binding(), _ -> new ArrayList<>())
                        .add(let.value());
            }
        });
        return Collections.unmodifiableMap(values);
    }

    /** The names read anywhere inside {@code e}, bound there or not. */
    public static Set<BindingId> namesReadIn(Core e) {
        Set<BindingId> out = new LinkedHashSet<>();
        Core.forEachDistinctNode(e, node -> {
            if (node instanceof Core.Read read) {
                out.add(read.binding());
            }
        });
        return Collections.unmodifiableSet(out);
    }

    /** Whether {@code read}, the one node, is {@code e} or anywhere inside it. */
    public static boolean holds(Core e, Core.Read read) {
        return Core.anyNode(e, node -> node == read);
    }

    /** Whether {@code e} reads any of {@code bindings} anywhere inside it. */
    public static boolean anyOf(Core e, Set<BindingId> bindings) {
        return Core.anyNode(e, node -> node instanceof Core.Read read
                && bindings.contains(read.binding()));
    }

    /**
     * {@code from}, and every name {@code e} binds to a value that reads one of them: what a read
     * of any of these reads of {@code from}, through the names inside {@code e} as well.
     *
     * <p>A name is bound to a value by a {@code let}, and by an arm of a {@code match} that names
     * what it matched — the payload of {@code Some own}, the case of {@code Active as s}. The arm's
     * name is made of the scrutinee and is not another name for it, so it is here and a reader
     * that wants identity asks the reading of the names.
     */
    public static Set<BindingId> namesMadeOf(Core e, Set<BindingId> from) {
        Set<BindingId> out = new HashSet<>(from);
        madeOf(e, out, Collections.newSetFromMap(new IdentityHashMap<>()));
        return out;
    }

    /** {@code met} are the nodes gone into: what one held in many places reads is bound around it,
     *  and is told of by the first. */
    private static void madeOf(Core e, Set<BindingId> out, Set<Core> met) {
        if (!met.add(e)) {
            return;
        }
        if (e instanceof Core.LetIn let) {
            madeOf(let.value(), out, met);
            if (let.binder() != null && let.binder().binding() != null
                    && anyOf(let.value(), out)) {
                out.add(let.binder().binding());
            }
            madeOf(let.body(), out, met);
            return;
        }
        if (e instanceof Core.Match match) {
            madeOf(match.scrutinee(), out, met);
            boolean ofIt = anyOf(match.scrutinee(), out);
            for (Core.Case arm : match.cases()) {
                if (ofIt && arm.binder() != null && arm.binder().binding() != null) {
                    out.add(arm.binder().binding());
                }
                madeOf(arm.body(), out, met);
            }
            return;
        }
        Core.forEachChild(e, child -> madeOf(child, out, met));
    }

    /**
     * The bindings {@code e} reads that nothing inside it makes: the names it takes from where it
     * stands, and none a closure's parameter or a {@code let} inside it brings. A name bound inside
     * is a different value on each application of what binds it, so it is no one value of the
     * place the expression is read at.
     *
     * <p>A binder this does not know of leaves the name it makes read and not made, which says the
     * value names something — the answer that hands nothing, and never a wrong one.
     */
    public static Set<BindingId> freeIn(Core e) {
        Set<BindingId> made = new HashSet<>();
        List<Core.Read> reads = new ArrayList<>();
        namesIn(e, made, reads);
        Set<BindingId> free = new LinkedHashSet<>();
        reads.forEach(each -> free.add(each.binding()));
        free.removeAll(made);
        return free;
    }

    /** Every read inside {@code e}, each node once, and the bindings its binders make, as
     *  {@link #freeIn} takes them. */
    public static void namesIn(Core e, Set<BindingId> made, List<Core.Read> reads) {
        Core.forEachDistinctNode(e, node -> {
            switch (node) {
                case Core.Read r -> reads.add(r);
                case Core.LetIn let -> madeBy(let.binder(), made);
                case Core.Block block -> block.params().forEach(each -> madeBy(each, made));
                case Core.Match match ->
                        match.cases().forEach(arm -> madeBy(arm.binder(), made));
                case Core.IfConstructed fork -> madeBy(fork.binder(), made);
                default -> { }
            }
        });
    }

    private static void madeBy(Core.Binder binder, Set<BindingId> made) {
        if (binder != null && binder.binding() != null) {
            made.add(binder.binding());
        }
    }

    /** Whether {@code e} reads any binding anywhere inside it: a value that reads none is made of
     *  what is written in it alone. */
    public static boolean anyBinding(Core e) {
        return Core.anyNode(e, node -> node instanceof Core.Read);
    }

    /**
     * That {@code e} reads {@code binding} nowhere inside it, as the walk {@link #binding} found
     * it — or empty where it reads it somewhere.
     */
    public static Optional<ReadsNothingOf> without(Core e, BindingId binding) {
        return binding(e, binding) ? Optional.empty() : Optional.of(new ReadsNothingOf(binding));
    }

    /**
     * That a tree was walked and reads {@code binding} nowhere inside it.
     *
     * <p>Made only by {@link #without}, after the walk, so holding one is that walk's answer and
     * not a claim about it. It keeps the binding and not the tree: what it answers is said once,
     * and a value holding it is compared by the binding alone.
     */
    public static final class ReadsNothingOf {

        private final BindingId binding;

        private ReadsNothingOf(BindingId binding) {
            this.binding = Objects.requireNonNull(binding, "a walk asks after some binding");
        }

        /** The binding the tree reads nowhere. */
        public BindingId binding() {
            return binding;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ReadsNothingOf that && binding.equals(that.binding);
        }

        @Override
        public int hashCode() {
            return binding.hashCode();
        }

        @Override
        public String toString() {
            return "reads nothing of " + binding;
        }
    }
}
