package souther.compiler.check;

import souther.compiler.ast.Hir;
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
 * The type of each binding that holds a function (spec §a-function-binding-has-one-type), over the
 * readings of one body.
 *
 * <p>A type written on the binding says it, and where it holds a name, that name's declaration does:
 * every use is read against those. What is left is a lambda nothing says the type of, which takes
 * what its uses give it. An application of one is mostly expanded, so each is typed where it stands
 * and none of them reads another: a reading of the body says here what each use gave, and where that
 * is not what they come to between them the body is read again, with the function taking that
 * everywhere ({@link #takes}). So what a use answers is what the function answers, and not what a
 * copy of it would have at that use alone.
 */
final class OneTypeForABinding {

    /** What the readings so far have settled that a function takes. */
    private final Map<BindingId, List<Type>> settled = new HashMap<>();
    /** What this reading gave each function, in the order the uses were met. An application is held
     *  under itself, so that one read more than once is what it came to. */
    private final Map<Object, Use> uses = new LinkedHashMap<>();
    /** The binding of the function a name of a name is. */
    private final Map<BindingId, BindingId> named = new HashMap<>();
    private boolean anyLambda;
    private boolean goingOn;

    /** A use of what {@code function} binds, giving it {@code given}. */
    private record Use(BindingId function, String name, List<Type> given, Place place) {}

    /** Where a use is reported: at a place, or at the call the body holding the binding makes an
     *  application by, in the copies {@code within}, innermost first. */
    private sealed interface Place {
        record At(SourcePos pos) implements Place {}

        record OfApplication(BindingOwner application, List<BindingOwner> within)
                implements Place {}
    }

    /** Begins a reading of the body: one that stops at what it refuses, or one that is
     *  {@code goingOn} past it to find what every use gives. */
    void read(boolean goingOn) {
        uses.clear();
        named.clear();
        anyLambda = false;
        this.goingOn = goingOn;
    }

    boolean goingOn() {
        return goingOn;
    }

    /** Whether this reading met a function whose uses say what it takes. */
    boolean anyLambda() {
        return anyLambda;
    }

    /** What the function {@code binding} holds is settled to take, or null where nothing is. */
    List<Type> takes(BindingId binding) {
        anyLambda = true;
        return settled.get(binding);
    }

    /** Says {@code function} was given {@code given} at {@code application}, which is expanded. */
    void applied(ValueName.Local function, BindingOwner application, List<Type> given,
                 List<BindingOwner> within) {
        uses.put(application, new Use(function.id(), function.name(), given,
                new Place.OfApplication(application, within)));
    }

    /** Says the function {@code binder} holds is read as a value taking {@code takes}. */
    void standsTaking(Hir.Binder binder, List<Type> takes) {
        uses.put(binder.id(), new Use(binder.id(), binder.name(), takes,
                new Place.At(binder.pos())));
    }

    /** Says {@code name} names what {@code of} holds. */
    void names(BindingId name, BindingId of) {
        named.put(name, named.getOrDefault(of, of));
    }

    /**
     * Says a function standing as a value is given {@code given} where {@code read} reads it. Asked
     * of a reading that goes on: any other holds the use to what the function was read taking, and
     * stops where it does not fit.
     */
    void givenTo(Hir.Expr read, List<Type> given) {
        if (goingOn && read instanceof Hir.Var.Denoting v
                && v.denotes() instanceof ValueName.Local local
                && uses.get(named.getOrDefault(local.id(), local.id())) instanceof Use value) {
            uses.put(new Object(), new Use(value.function(), value.name(), given,
                    new Place.At(v.pos())));
        }
    }

    /**
     * Settles what each function takes from what this reading of {@code body} gave it, and answers
     * whether one was read at anything else, so that the body is to be read again.
     */
    boolean settle(Hir.Expr body, DeclarationKinds kinds, SumCases sums) {
        Map<BindingId, List<Use>> ofEach = new LinkedHashMap<>();
        uses.values().forEach(use ->
                ofEach.computeIfAbsent(use.function(), _ -> new ArrayList<>()).add(use));
        boolean again = false;
        for (Map.Entry<BindingId, List<Use>> each : ofEach.entrySet()) {
            List<Use> all = each.getValue();
            List<List<Type>> given = all.stream().map(Use::given).toList();
            List<Type> takes = covering(all.getFirst().name(), given,
                    i -> placeOf(all.get(i), body), kinds, sums);
            if (given.stream().anyMatch(at -> !at.equals(takes))) {
                again |= !takes.equals(settled.put(each.getKey(), takes));
            }
        }
        return again;
    }

    private static SourcePos placeOf(Use use, Hir.Expr body) {
        return switch (use.place()) {
            case Place.At at -> at.pos();
            case Place.OfApplication(BindingOwner application, List<BindingOwner> within) -> {
                BindingOwner call = application;
                for (BindingOwner copy : within) {
                    if (copy.equals(use.function().owner())) {
                        break;
                    }
                    call = copy;
                }
                SourcePos at = placeOf(call, body);
                yield at == null ? body.pos() : at;
            }
        };
    }

    private static SourcePos placeOf(BindingOwner copy, Hir.Expr e) {
        if (e instanceof Hir.Expansion ex && ex.application().equals(copy)) {
            return ex.pos();
        }
        SourcePos[] found = {null};
        if (e instanceof Hir.Expansion ex) {
            ex.given().forEach(given -> {
                if (found[0] == null) {
                    found[0] = placeOf(copy, given.value());
                }
            });
        }
        Hir.forEachChild(e, child -> {
            if (found[0] == null) {
                found[0] = placeOf(copy, child);
            }
        });
        return found[0];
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
}
