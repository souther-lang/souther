package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.check.SaidOrGiven.Said;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One part of a body: an expression, or what a {@code let} binds, with what it was last read as.
 *
 * <p>What stands around a part takes its type, and does one of two things with it. It may decide by
 * it what something else is read as, as an application does by its arguments and a {@code match} by
 * what it is of. Or it may only {@linkplain #handsOn hand it on} as its own or in its own, as a list
 * does an element's and an {@code if} a branch's: no element or branch is read by what another came
 * to.
 */
final class PartOfABody {

    /** Reads a part again in {@code scope}, and has {@code place} come to what it is read as. */
    interface Again {
        void read(Scope scope, PartsOfABody.Place place);
    }

    private final Hir.Expr at;
    private final PartOfABody around;
    private final boolean binding;
    private Scope env;
    private Type expected;
    private Again again;
    /** Where it stands among the parts: after those inside it, and before what follows it. */
    private int order;
    private Said said;
    private Said held;
    private Object read;
    private Object came;
    /** The parts inside it and in no other inside it, by where they stand. */
    private Map<Hir.Expr, PartOfABody> inside = Map.of();
    /** The same by the reading of it before the one being made. */
    private Map<Hir.Expr, PartOfABody> before = Map.of();
    /** Every name read in it, or null until that is asked. */
    private Set<BindingId> names;
    /** What it hands on the type of, or null until that is asked. */
    private Set<Hir.Expr> handsOn;
    /** The names among that, or null likewise. */
    private Map<BindingId, Integer> namesHanded;
    /** How many of what it hands on are of each type now, where those join at its own. */
    private Map<Type, Integer> handed = Map.of();
    /** Whether all that is made of its type is the type of the body, or null until asked. */
    private Boolean onlyAnswers;
    /** Whether it is being read now, and whether the body no longer comes to it. */
    private boolean beingRead;
    private boolean gone;

    /** What {@code at} binds where it is a {@code binding}, and the expression {@code at} where it
     *  is not. {@code around} is the part it stands in, or null for the body. */
    PartOfABody(Hir.Expr at, boolean binding, PartOfABody around) {
        this.at = at;
        this.binding = binding;
        this.around = around;
    }

    Hir.Expr at() {
        return at;
    }

    PartOfABody around() {
        return around;
    }

    /** The binding it makes, or null where it is an expression. */
    BindingId binds() {
        return binding ? ((Hir.LetIn) at).binder().id() : null;
    }

    /** The expression that is read for it. */
    private Hir.Expr whole() {
        return binding ? ((Hir.LetIn) at).value() : at;
    }

    /** Begins a reading of it. */
    void begins(Scope env, Type expected, Again again) {
        this.env = env;
        this.expected = expected;
        this.again = again;
        said = new Said();
        before = inside;
        inside = Map.of();
        handed = Map.of();
        beingRead = true;
    }

    /** Ends that. */
    void ends() {
        beingRead = false;
    }

    /** Says what reading it made, and what that is to what stands around it: the type it is of, or
     *  the {@link Scope.Binding} it makes. */
    void comesTo(Object read, Object came) {
        this.read = read;
        this.came = came;
    }

    Object read() {
        return read;
    }

    Object came() {
        return came;
    }

    /** What is said in reading it, which it says itself but for what those inside it do. */
    Said said() {
        return said;
    }

    /** What it is {@linkplain WhatIsSaid held to} have said, or null. */
    Said held() {
        return held;
    }

    void isHeldTo(Said said) {
        held = said;
    }

    Scope env() {
        return env;
    }

    void isIn(Scope env) {
        this.env = env;
    }

    Type expected() {
        return expected;
    }

    Again again() {
        return again;
    }

    int order() {
        return order;
    }

    void standsAt(int order) {
        this.order = order;
    }

    boolean beingRead() {
        return beingRead;
    }

    boolean gone() {
        return gone;
    }

    void isGone() {
        gone = true;
    }

    /** The part standing at {@code at} in this reading, or null. */
    PartOfABody insideAt(Hir.Expr at) {
        return inside.get(at);
    }

    /** The one standing there in the reading before, or null. */
    PartOfABody beforeAt(Hir.Expr at) {
        return before.get(at);
    }

    void holds(PartOfABody part) {
        if (inside.isEmpty()) {
            inside = new IdentityHashMap<>(4);   // most hold few, and many none
        }
        inside.put(part.at, part);
    }

    void holdsNoMore(PartOfABody part) {
        inside.remove(part.at);
    }

    Collection<PartOfABody> inside() {
        return Collections.unmodifiableCollection(inside.values());
    }

    /** Those that stood in the reading before and do not in this, which are asked for once. */
    List<PartOfABody> leftOut() {
        List<PartOfABody> left = before.values().stream()
                .filter(each -> inside.get(each.at) != each).toList();
        before = Map.of();
        return left;
    }

    /** Every name read in it. */
    Set<BindingId> names() {
        if (names == null) {
            names = ApplicationsRead.namedIn(whole());
        }
        return names;
    }

    /** The names it decides something by itself: those read in it, but for those in a part inside
     *  it and those whose type it only hands on. */
    Set<BindingId> namesItDecidesBy() {
        Set<Hir.Expr> apart = Collections.newSetFromMap(new IdentityHashMap<>());
        inside.values().forEach(each -> apart.add(each.whole()));
        handsOn().stream().filter(Hir.Var.class::isInstance).forEach(apart::add);
        return ApplicationsRead.namedIn(whole(), apart);
    }

    /** The names whose type it hands on, as they stand, with how many times it does each. */
    Map<BindingId, Integer> namesItHandsOn() {
        if (namesHanded == null) {
            Map<BindingId, Integer> names = new HashMap<>();
            for (Hir.Expr each : handsOn()) {
                if (each instanceof Hir.Var.Denoting name
                        && name.denotes() instanceof ValueName.Local local) {
                    names.merge(local.id(), 1, Integer::sum);
                }
            }
            namesHanded = Collections.unmodifiableMap(names);
        }
        return namesHanded;
    }

    /** Whether it hands the type of {@code part}, standing in it, on. */
    boolean handsOn(PartOfABody part) {
        return handsOn().contains(part.at);
    }

    private Set<Hir.Expr> handsOn() {
        if (handsOn == null) {
            Set<Hir.Expr> slots = Collections.newSetFromMap(new IdentityHashMap<>());
            if (!binding) {   // what a let is given is a part of its own, or holds none
                slots.addAll(handedOnBy(at));
            }
            handsOn = Collections.unmodifiableSet(slots);
        }
        return handsOn;
    }

    /** The expressions in {@code e} whose types {@code e} makes its own of, and nothing else. Each is
     *  read where {@code e} says what is taken by the position {@code e} stands in alone. */
    private static List<Hir.Expr> handedOnBy(Hir.Expr e) {
        return switch (e) {
            case Hir.LetIn li -> List.of(Elaborator.answering(li));
            case Hir.If _, Hir.IfConstructed _, Hir.Match _ -> Elaborator.answeredBy(e);
            case Hir.Tuple tuple -> tuple.elements();
            case Hir.ListLit list -> list.elements();
            default -> List.of();
        };
    }

    /** Whether the type it is of goes into the type of the body and nowhere else. */
    boolean onlyAnswers() {
        if (onlyAnswers == null) {
            onlyAnswers = around == null || (around.handsOn(this) && around.onlyAnswers());
        }
        return onlyAnswers;
    }

    /** The one type that all it hands on came to, or null where it is not of one. */
    private Type joined() {
        return switch (at) {
            case Hir.If _, Hir.IfConstructed _, Hir.Match _ when !binding -> (Type) came;
            case Hir.ListLit _ when came instanceof Type.ListOf list -> list.element();
            default -> null;
        };
    }

    /** Counts what it hands on by the types that are of, as it was just read. */
    void countsWhatItHandsOn() {
        if (joined() == null) {
            return;
        }
        handed = new HashMap<>();
        for (PartOfABody each : inside.values()) {
            if (handsOn(each)) {
                handed.merge((Type) each.came, 1, Integer::sum);
            }
        }
        namesItHandsOn().forEach((name, times) -> {
            if (env.holds(name)) {
                handed.merge(env.typeOf(name), times, Integer::sum);
            }
        });
    }

    /**
     * Whether it is of the type it was, {@code times} of those whose type it hands on having come
     * from {@code was} to {@code now}.
     *
     * <p>What several types join at is the same whichever comes first and however many are of each
     * ({@link OneTypeForAPosition}), so it is where the types handed on are the same ones. It is too
     * where {@code now} is what all of them came to: what took the lesser of the two with the rest
     * takes the greater one, which is it. Neither is said of functions, which join by what is written
     * around them, nor of what is still open.
     */
    boolean staysAsItIs(Type was, Type now, int times, DeclarationKinds kinds, SumCases sums) {
        Integer were = handed.get(was);
        if (were == null) {
            return false;
        }
        boolean among = handed.containsKey(now);
        handed.merge(now, times, Integer::sum);
        handed.computeIfPresent(was, (_, count) -> count > times ? count - times : null);
        if (joinsByItself(was) && joinsByItself(now)) {
            return (among && were > times)
                    || (now.equals(joined()) && TypeOps.assignable(was, now, kinds, sums));
        }
        return false;
    }

    private static boolean joinsByItself(Type type) {
        return !Type.mentions(type, each -> each instanceof Type.FnOf
                || each instanceof Type.Open);
    }
}
