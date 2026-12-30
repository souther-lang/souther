package souther.compiler.partition;

import souther.compiler.check.AnOperationApplied;
import souther.compiler.core.Core;
import souther.compiler.core.WhatABodyReads;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.ReadingQuestion;
import souther.compiler.types.BindingId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What each name a body binds is bound to or made of, read off the whole body at once.
 *
 * <p>It is the body's alone and turns on nothing a comparison in it asks, so it is one answer for
 * every comparison of the body ({@link #in}), and so are the names each value written there reads.
 */
final class WhatABodyBinds {

    private final Map<BindingId, List<Core>> values;
    private final Map<BindingId, List<Core>> madeOf = new HashMap<>();
    /** The names read by what a name is bound to or made of, by which expression that is. */
    private final Map<Core, Set<BindingId>> namesIn = new IdentityHashMap<>();

    private WhatABodyBinds(Core root) {
        if (root == null) {
            values = Map.of();
            return;
        }
        values = WhatABodyReads.valuesBoundIn(root);
        Core.forEachDistinctNode(root, this::makes);
    }

    /** What {@code root} binds; nothing where the reading is of no one body, and it is null. */
    static WhatABodyBinds in(Core root, InputReading read) {
        return read.settled(Asked.ASKED, new Asked(root));
    }

    /** The values {@code name} is bound to by a {@code let}. */
    List<Core> values(BindingId name) {
        return values.getOrDefault(name, List.of());
    }

    /**
     * What {@code name} is made of: an arm's binding, of what the arm matches; a closure's
     * parameter, of what else the call applying the closure is handed.
     */
    List<Core> madeOf(BindingId name) {
        return madeOf.getOrDefault(name, List.of());
    }

    /** The names {@code read} reads, and those the values they are bound to read, on down;
     *  none where it is null. */
    Set<BindingId> namesReadBy(Core read) {
        return WhatABodyReads.namesReadThrough(read, this::namesIn, this::values);
    }

    /** The same, by way of what a name is made of as much as of what it is bound to. */
    Set<BindingId> namesGoingInto(Core read) {
        return WhatABodyReads.namesReadThrough(read, this::namesIn, name -> {
            List<Core> both = new ArrayList<>(values(name));
            both.addAll(madeOf(name));
            return both;
        });
    }

    private Set<BindingId> namesIn(Core e) {
        return namesIn.computeIfAbsent(e, WhatABodyReads::namesReadIn);
    }

    private void makes(Core node) {
        switch (node) {
            // What it holds is a node of its own, and makes what it makes there.
            case Core.Widen _ -> { }
            case Core.Match match -> {
                for (Core.Case arm : match.cases()) {
                    if (arm.binding().binder() != null) {
                        madeOf(arm.binding().binder(), match.scrutinee());
                    }
                }
            }
            default -> {
                AnOperationApplied applied = AnOperationApplied.of(node);
                if (applied != null) {
                    applied.args().forEach(arg -> makesParameters(arg, applied.args()));
                }
            }
        }
    }

    private void makesParameters(Core arg, List<Core> args) {
        if (Core.withoutStanding(arg) instanceof Core.Block closure) {
            for (Core.Binder param : closure.params()) {
                args.stream().filter(other -> other != arg)
                        .forEach(other -> madeOf(param, other));
            }
        }
    }

    private void madeOf(Core.Binder name, Core source) {
        madeOf.computeIfAbsent(name.binding(), _ -> new ArrayList<>()).add(source);
    }

    /** What the body {@code root} binds, by which node {@code root} is. */
    private record Asked(Core root) {

        static final ReadingQuestion<Asked, WhatABodyBinds> ASKED =
                new ReadingQuestion<>((asked, _) -> new WhatABodyBinds(asked.root()));

        @Override
        public boolean equals(Object other) {
            return other instanceof Asked that && root == that.root;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(root);
        }
    }
}
