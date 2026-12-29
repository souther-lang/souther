package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.BindingId;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Whether the body of each {@code let} that binds a lambda reads what it binds.
 *
 * <p>The tree says it, and no reading of the tree changes it. One walk answers it of every
 * {@code let} in the expression asked of: a binding is read in the body where more reads of it were
 * met by the end of that body than were by its beginning. A reader asks it of a {@code let} ahead of
 * those inside that one, which it is then answered of already: asked of each by a walk of its own, a
 * body of functions bound one after another would be walked once for each of them.
 *
 * <p>It is held by the {@code let} and not by the binding, since a copy of a body may hold a binding
 * a second time.
 */
final class FunctionsReadInTheirScope {

    private final Map<Hir.LetIn, Boolean> read = new IdentityHashMap<>();

    /** Whether the body of {@code li}, which binds a lambda, reads what {@code li} binds. */
    boolean reads(Hir.LetIn li) {
        Boolean known = read.get(li);
        if (known == null) {
            walk(li, new HashMap<>());
            known = read.get(li);
        }
        return known;
    }

    /** Walks {@code e}, {@code met} holding how many reads of each binding were met before it. */
    private void walk(Hir.Expr e, Map<BindingId, Integer> met) {
        BindingId names = HelperInliner.readBy(e);
        if (names != null) {
            met.merge(names, 1, Integer::sum);
        }
        if (e instanceof Hir.LetIn li && li.value() instanceof Hir.Block) {
            BindingId binding = li.binder().id();
            walk(li.value(), met);
            int before = met.getOrDefault(binding, 0);
            walk(li.body(), met);
            read.put(li, met.getOrDefault(binding, 0) > before);
            return;
        }
        Hir.forEachChild(e, child -> walk(child, met));
    }
}
