package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Which bindings the expressions being written read, for a writer that asks it of each expression
 * once what stands inside that is written.
 *
 * <p>What an expression was found to read is held until one around it is asked of, and is then taken
 * over by that one, with only what stands between the two walked. So asking at every level of a body
 * comes to one walk of the body, where a walk for each question would go through the innermost part
 * once for every level around it.
 */
final class BindingsReadIn {

    /** What each expression asked of reads, but for those standing in another asked of since. */
    private final Map<Hir.Expr, Set<BindingId>> read = new IdentityHashMap<>();

    /**
     * Whether anything in {@code e} reads {@code binding}.
     *
     * <p>It asks what each name denotes, so a binder inside {@code e} that spells its name the same
     * is another binding and answers no. Nothing here tracks scope, because the tree already carries
     * the answer scope decided: that is what resolution is for.
     */
    boolean reads(Hir.Expr e, BindingId binding) {
        Set<BindingId> all = takenFrom(e);
        read.put(e, all);
        return all.contains(binding);
    }

    /** What {@code e} reads, which is no longer held here and is the caller's to add to. */
    private Set<BindingId> takenFrom(Hir.Expr e) {
        Set<BindingId> before = read.remove(e);
        if (before != null) {
            return before;
        }
        Walk walk = new Walk();
        walk.over(e);
        return walk.met;
    }

    /** One walk of what no question was asked of yet. */
    private final class Walk {

        private Set<BindingId> met = new HashSet<>();

        private void over(Hir.Expr e) {
            BindingId names = HelperInliner.readBy(e);
            if (names != null) {
                met.add(names);
            }
            Hir.forEachChild(e, child -> {
                Set<BindingId> before = read.remove(child);
                if (before == null) {
                    over(child);
                } else {
                    takeOver(before);
                }
            });
        }

        /** Adds {@code before} to what was met, the fewer of the two to the more: a body met at
         *  each level around it is not copied at each. */
        private void takeOver(Set<BindingId> before) {
            Set<BindingId> fewer = before.size() < met.size() ? before : met;
            met = fewer == before ? met : before;
            met.addAll(fewer);
        }
    }
}
