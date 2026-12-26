package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.core.Core;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * That a binding holding a function has one type (spec §a-function-binding-has-one-type): whatever
 * applies it applies it at types one function can take.
 *
 * <p>An application of a lambda is expanded where it stands, so each is typed on its own and none of
 * them reads another. They are read against each other here, off the body once it is typed. Before
 * that an argument may have been read more than once, and only what it came to is what the function
 * was applied at.
 */
final class OneTypeForABinding {

    private OneTypeForABinding() {}

    /** Holds every function {@code body} binds to one type, {@code typed} being what it came to and
     *  {@code leftOut} what was typed on the way and is not in that. */
    static void held(Hir.Expr body, Core typed, List<Core> leftOut, DeclarationKinds kinds,
                     SumCases sums) {
        List<Use> uses = new ArrayList<>();
        usesIn(body, new ArrayList<>(), uses);
        if (uses.isEmpty()) {
            return;
        }
        Map<BindingId, Type> types = new HashMap<>();
        leftOut.forEach(each -> typesIn(each, types));
        typesIn(typed, types);   // over what a try at it came to
        // In the order the body applies them, so which is reported does not change from run to run.
        Map<BindingId, List<Use>> ofEach = new LinkedHashMap<>();
        uses.forEach(use -> ofEach.computeIfAbsent(use.function().id(), id -> new ArrayList<>())
                .add(use));
        ofEach.forEach((id, all) -> {
            List<List<Type>> at = new ArrayList<>();
            List<SourcePos> places = new ArrayList<>();
            for (Use use : all) {
                List<Type> given = use.application().bound().stream()
                        .map(b -> types.get(b.binder().id())).toList();
                if (!given.contains(null)) {   // else it stands in code the body came to without
                    at.add(given);
                    places.add(use.at());
                }
            }
            // One used as a value as well is bound under the type it was given there.
            if (!at.isEmpty() && types.get(id) instanceof Type.FnOf fn) {
                at.addFirst(fn.params());
                places.addFirst(places.getFirst());
            }
            if (!at.isEmpty()) {
                covering(all.getFirst().function().name(), at, places::get, kinds, sums);
            }
        });
    }

    private static void typesIn(Core typed, Map<BindingId, Type> types) {
        Core.forEachDistinctNode(typed, node -> {
            if (node instanceof Core.LetIn let) {
                types.put(let.binder().binding(), let.bindType());
            }
        });
    }

    /**
     * What a function applied at each of {@code uses} takes: at each position, the one of the types
     * there that every other can be given as. Refused at the first use that has none, whatever order
     * they are written in.
     */
    static List<Type> covering(String function, List<List<Type>> uses, IntFunction<SourcePos> at,
                               DeclarationKinds kinds, SumCases sums) {
        List<Type> widest = widestAtEach(uses, kinds, sums);
        for (int i = 0; i < uses.size(); i++) {
            if (!takes(widest, uses.get(i), kinds, sums)) {
                throw CompileException.of(Diagnostic.at(at.apply(i))
                        .say(new HelperMessage.TheFunctionIsAppliedAtTwoTypes(
                                HelperInliner.asWritten(function), shown(widest),
                                shown(uses.get(i))))
                        .build());
            }
        }
        return widest;
    }

    /** At each position, the type met there that takes every other, where there is one: once met, no
     *  other is moved to. */
    private static List<Type> widestAtEach(List<List<Type>> uses, DeclarationKinds kinds,
                                           SumCases sums) {
        List<Type> widest = new ArrayList<>(uses.getFirst());
        for (List<Type> use : uses) {
            for (int i = 0; i < widest.size() && use.size() == widest.size(); i++) {
                if (TypeOps.assignable(widest.get(i), use.get(i), kinds, sums)) {
                    widest.set(i, use.get(i));
                }
            }
        }
        return Collections.unmodifiableList(widest);
    }

    private static boolean takes(List<Type> params, List<Type> given, DeclarationKinds kinds,
                                 SumCases sums) {
        return params.size() == given.size() && IntStream.range(0, given.size())
                .allMatch(i -> TypeOps.assignable(given.get(i), params.get(i), kinds, sums));
    }

    private static String shown(List<Type> types) {
        return types.stream().map(Type::show).collect(Collectors.joining(", "));
    }

    /** The binding holding the function {@code e} applies, or null where a declaration holds it. */
    static ValueName.Local appliedBy(Hir.Expansion e) {
        return (e.application() instanceof BindingOwner.Expansion of
                && of.expanded() instanceof ValueName.Local local) ? local : null;
    }

    /** An application of {@code function}, and the call the body holding its binding makes it by:
     *  the application, or the call that body handed the function to. */
    private record Use(ValueName.Local function, Hir.Expansion application, SourcePos at) {}

    /** Every use in {@code e}, which stands in the copies {@code within}, outermost first. */
    private static void usesIn(Hir.Expr e, List<Hir.Expansion> within, List<Use> out) {
        if (!(e instanceof Hir.Expansion ex)) {
            Hir.forEachChild(e, child -> usesIn(child, within, out));
            return;
        }
        within.add(ex);
        ValueName.Local function = appliedBy(ex);
        if (function != null) {
            // The copy the binding is of, and the first call made in it on the way here.
            int copy = within.size() - 1;
            while (copy >= 0
                    && !within.get(copy).application().equals(function.id().owner())) {
                copy--;
            }
            out.add(new Use(function, ex, within.get(copy + 1).pos()));
        }
        ex.given().forEach(given -> usesIn(given.value(), within, out));
        Hir.forEachChild(e, child -> usesIn(child, within, out));
        within.removeLast();
    }
}
