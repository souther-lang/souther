package souther.compiler.check;

import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What one application of a signature has decided about the variables it left open.
 *
 * <p>It belongs to a single {@link souther.compiler.ast.Hir.Expansion} and lives as long as that
 * expansion's elaboration. The signature is instantiated once into {@link Type.MetaVar}s, the
 * arguments say what those stand for, and the result is written back over the whole signature — so
 * what a declaration said between its parameters and its result reaches the caller whether or not
 * the expansion left a fragment carrying it.
 *
 * <p>Keyed by the variable itself, not by its spelling. A {@link Type.MetaVar} is the pair of the
 * application and the variable that application's callee wrote, so two calls of one signature are two
 * keys without any name being made unique by hand.
 */
final class Substitution {

    private final Map<Type.MetaVar, Type> decided = new LinkedHashMap<>();
    /** What was said of each variable not yet {@link #standing}, which is weighed again with
     *  whatever is said of it next. */
    private final Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> said = new LinkedHashMap<>();
    /** The variables something was typed at, which no later reading makes more of. */
    private final Set<Type.MetaVar> standing = new HashSet<>();
    /** The argument of a reading weighed before, whose place is no longer in hand. */
    private static final int EARLIER = -1;
    private final BindingOwner mine;
    private final Substitution enclosing;

    /** The decisions of one application, and of the applications it stands inside. A variable
     * belongs to the application that instantiated it, so a reading of one this expansion did not
     * make is recorded where it belongs rather than shadowed here. */
    Substitution(BindingOwner mine, Substitution enclosing) {
        this.mine = mine;
        this.enclosing = enclosing;
    }

    Substitution() {
        this(null, null);
    }

    /** Where a reading of {@code m} belongs: here, or the enclosing application that instantiated it. */
    private Substitution owning(Type.MetaVar m) {
        if (mine == null || m.application().equals(mine) || enclosing == null) {
            return this;
        }
        return enclosing.owning(m);
    }

    private Type at(Type.MetaVar m) {
        Type here = decided.get(m);
        return here != null || enclosing == null ? here : enclosing.at(m);
    }

    /**
     * Holds {@code actual} to what {@code declared} states, and records nothing.
     *
     * <p>For evidence read off an argument on its own rather than at what the signature settled: what
     * such a reading says is enough to refuse a value the declaration does not admit, and not enough
     * to decide a variable by. A lambda's parameters read off its own body may be narrower than what
     * the application settles them at, so what its body answers under them is not what this
     * application decided.
     */
    Fit hold(Type declared, Type actual, DeclarationKinds kinds, SumCases sums) {
        return fits(actual, declared, kinds, sums)
                ? Fit.FITS : new Fit.Disagrees(settle(declared), actual);
    }

    /**
     * Whether a value of {@code actual} may stand where {@code declared} was written, in this
     * application's reading of both.
     *
     * <p>What a position admits is {@link TypeOps#admits}'s and is not asked again here. What this
     * adds is whose decisions the two are read under: a variable this application decided stands at
     * what it decided, and one it has not is a position stating nothing. Written here as well, the
     * reader that has no application to decide under would have been given a second rule about
     * open positions, and the two would part at exactly the positions a declaration leaves open.
     */
    private boolean fits(Type is, Type declared, DeclarationKinds kinds,
                         SumCases sums) {
        return TypeOps.admits(zonk(declared), zonk(is), kinds, sums);
    }

    /**
     * Records what {@code actual} says about the variables {@code declared} carries, and states
     * nothing about whether the two shapes agree — for a reader that is working out what it holds
     * rather than checking a value against it. That question is {@link #hold}'s.
     *
     * <p>What it does answer is a variable this application has already read at a type that does not
     * go with this one: two readings of one variable, which is the one disagreement only a reader
     * holding the whole signature can see. The types are answered rather than reported, because
     * where a reader is sent belongs to whoever still has the operand.
     *
     * <p>A reading that disagrees leaves behind what it decided before it got there. Unlike
     * {@link TypeOps#unify}, which settles a caller's map and so has to leave it as the caller left
     * it, this settles what the application already owns: what a walk decides is the application's
     * decision from the moment it is made, and a reading that turned out to disagree does not
     * un-decide the positions before it. So a caller that goes on after {@code Disagrees} is
     * carrying an application whose readings did not all agree, which is not something to build a
     * type from. Every caller today either refuses at once or drops the whole {@code Substitution},
     * and a caller that wants to do neither is asking for something this does not offer.
     */
    Fit decide(Type declared, Type actual, DeclarationKinds kinds,
               SumCases sums) {
        return decideTogether(List.of(declared), List.of(actual), kinds, sums).getFirst();
    }

    /**
     * Records what every one of {@code actual} says about the variables {@code declared} carries at
     * the same place, all of it together ({@link OneTypeForAVariable}): which is written first
     * decides nothing. Answers for each what {@link #decide} does of one.
     *
     * <p>A null in {@code declared} is a position nothing was written for, and one in {@code actual}
     * an argument the caller could not read. What that one says may be more than the rest do — an
     * {@code Int} may stand beside a union it is a member of — so a variable written there is left
     * open.
     */
    List<Fit> decideTogether(List<Type> declared, List<Type> actual, DeclarationKinds kinds,
                             SumCases sums) {
        Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> now = new LinkedHashMap<>();
        Set<Type.MetaVar> unread = new HashSet<>();
        for (int i = 0; i < declared.size(); i++) {
            if (declared.get(i) == null) {
                continue;
            }
            if (actual.get(i) == null) {
                addVariables(declared.get(i), unread);
                continue;
            }
            int argument = i;
            // Neither side is written through first. A variable already decided is still the
            // variable this reading is about, and writing what it stands for in its place would
            // leave nothing for a later, more definite reading to rebind.
            OneTypeForAVariable.eachPosition(declared.get(i), actual.get(i),
                    (left, right, taken) -> {
                        if (left instanceof Type.MetaVar m) {
                            now.computeIfAbsent(m, _ -> new ArrayList<>())
                                    .add(new OneTypeForAVariable.Reading(right, taken, argument));
                            return true;
                        }
                        // The other side carries what this one left open: a declared `List<Int>`
                        // read against a result still standing at a variable says what that is.
                        if (right instanceof Type.MetaVar m) {
                            now.computeIfAbsent(m, _ -> new ArrayList<>())
                                    .add(new OneTypeForAVariable.Reading(left, !taken, argument));
                            return true;
                        }
                        return false;
                    });
        }
        Fit[] fits = new Fit[declared.size()];
        Arrays.fill(fits, Fit.FITS);
        now.forEach((variable, readings) -> settle(variable, readings, fits, kinds, sums));
        for (Type.MetaVar variable : unread) {
            Substitution owner = owning(variable);
            if (!owner.standing.contains(variable)) {
                owner.decided.remove(variable);
            }
        }
        return List.of(fits);
    }

    private static void addVariables(Type t, Set<Type.MetaVar> to) {
        if (t instanceof Type.MetaVar m) {
            to.add(m);
        }
        Type.forEachChild(t, child -> addVariables(child, to));
    }

    /** Settles {@code m} by {@code readings} and by what was said of it before them, writing at the
     *  place of each argument in {@code fits} what it does not go with. */
    private void settle(Type.MetaVar m, List<OneTypeForAVariable.Reading> readings, Fit[] fits,
                        DeclarationKinds kinds, SumCases sums) {
        Substitution owner = owning(m);
        Type held = owner.at(m);
        List<OneTypeForAVariable.Reading> weighed = new ArrayList<>();
        List<OneTypeForAVariable.Reading> after = new ArrayList<>();
        boolean stands = owner.standing.contains(m) || (held != null && open(held));
        for (OneTypeForAVariable.Reading reading : readings) {
            // What the reading stands for, not how it was written: a variable another application
            // decided is that decision here.
            Type at = zonk(reading.type());
            ((stands || open(at)) ? after : weighed).add(
                    new OneTypeForAVariable.Reading(at, reading.taken(), reading.argument()));
        }
        List<OneTypeForAVariable.Reading> all = owner.said.computeIfAbsent(m,
                _ -> new ArrayList<>());
        // A body applying one function many times says the same of a variable each time, and what
        // was weighed once is not weighed again.
        weighed.removeIf(r -> all.contains(
                new OneTypeForAVariable.Reading(r.type(), r.taken(), EARLIER)));
        if (!weighed.isEmpty()) {
            all.addAll(weighed);
            OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(all, kinds, sums);
            owner.decided.put(m, answer.type());
            if (answer.disagrees() != null) {
                // Where it is an earlier reading that does not go with the rest, it is these that
                // brought the disagreement.
                fits[answer.argument() == EARLIER ? weighed.getFirst().argument()
                        : answer.argument()] = answer.disagrees();
            }
            all.replaceAll(r -> new OneTypeForAVariable.Reading(r.type(), r.taken(), EARLIER));
        }
        for (OneTypeForAVariable.Reading reading : after) {
            if (follow(owner, m, reading.type(), kinds, sums) instanceof Fit.Disagrees d
                    && fits[reading.argument()] instanceof Fit.Fits) {
                fits[reading.argument()] = d;
            }
        }
    }

    /**
     * Says that what was decided so far is what values are bound at. What is read of those
     * variables from here on is held to them, and says only what they left open. A variable no value
     * said anything of is still what all the functions given say of it.
     */
    void stand() {
        standing.addAll(decided.keySet());
        said.clear();
    }

    /** {@code t} with every variable this has decided written into it. One still open is left
     * standing: it is not yet wrong, only not yet answered. */
    Type zonk(Type t) {
        if (t instanceof Type.MetaVar m) {
            Type at = at(m);
            return at == null ? m : zonk(at);
        }
        return Type.mapChildren(t, this::zonk);
    }

    /**
     * {@code t} as it leaves the expansion: decided where the application decided, and read as the
     * empty-collection bottom where it did not.
     *
     * <p>A variable nothing pinned is in the same position as the element of {@code []}, and takes
     * the same answer (ADR-0028) — not the annotation being thrown away, which would lose the
     * constructor and the arguments that <em>were</em> decided. {@code Map<String, _>} still says the
     * result is a map with {@code String} keys.
     *
     * <p>Nothing below elaboration ever sees a {@link Type.MetaVar}, because everything the
     * expansion hands out goes through here.
     */
    Type settle(Type t) {
        Type at = zonk(t);
        return Type.mentions(at, x -> x instanceof Type.MetaVar) ? toBottom(at) : at;
    }

    /** Whether {@code t} still holds a variable this application has not decided. */
    boolean open(Type t) {
        return Type.mentions(zonk(t), x -> x instanceof Type.MetaVar);
    }

    /** One reading, {@code at}, of a variable that already stands at a type or that the reading does
     *  not say the whole of. */
    private Fit follow(Substitution owner, Type.MetaVar m, Type at, DeclarationKinds kinds,
                       SumCases sums) {
        if (Type.mentions(at, m::equals)) {
            // A variable cannot stand for something it stands inside: a list of itself is a value
            // that would have to hold itself. It stays open, and the reading that said so settles
            // nothing rather than being taken as a disagreement — the same answer {@link Readings}
            // gives the same question.
            return Fit.FITS;
        }
        Type held = owner.at(m);
        if (held == null || held instanceof Type.Nothing) {
            if (!(at instanceof Type.MetaVar other) || at(other) == null) {
                owner.decided.put(m, at);
            }
            return Fit.FITS;
        }
        if (at instanceof Type.Nothing || open(at) || open(held)) {
            return Fit.FITS;   // the bottom settles nothing, and neither does a reading still open
        }
        // A reading that carried the bottom said what the value was made of and not what it holds —
        // `Option.withDefault([], xs)` reads the variable as a list of nothing first — so a later
        // reading that says what it holds is what stands.
        if (BottomInfer.refines(held, at, kinds, sums)) {
            owner.decided.put(m, at);
            return Fit.FITS;
        }
        Type stands = zonk(held);
        if (TypeOps.assignable(at, stands, kinds, sums)
                || TypeOps.assignable(stands, at, kinds, sums)) {
            return Fit.FITS;
        }
        return new Fit.Disagrees(held, at);
    }

    /** Every variable still open read as the bottom, at every depth. */
    private Type toBottom(Type t) {
        return t instanceof Type.MetaVar ? Type.NOTHING : Type.mapChildren(t, this::toBottom);
    }
}
