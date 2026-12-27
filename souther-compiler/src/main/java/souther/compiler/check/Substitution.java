package souther.compiler.check;

import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What one application of a signature has decided about the variables it left open.
 *
 * <p>It belongs to a single application, a {@link souther.compiler.ast.Hir.Expansion} or a call left
 * standing ({@link SignatureApplication}), and lives as long as that is being typed. The signature is
 * instantiated once into {@link Type.MetaVar}s, the arguments say what those stand for, and the
 * result is written back over the whole signature — so what a declaration said between its parameters
 * and its result reaches the caller whether or not an expansion left a fragment carrying it.
 *
 * <p>Keyed by the variable itself, not by its spelling. A {@link Type.MetaVar} is the pair of the
 * application and the variable that application's callee wrote, so two calls of one signature are two
 * keys without any name being made unique by hand.
 */
final class Substitution {

    private final Map<Type.MetaVar, Type> decided = new LinkedHashMap<>();
    private final Map<Type.MetaVar, WhatIsSaidOfAVariable> said = new LinkedHashMap<>();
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

    /** How many applications one standing inside those {@code around} is of stands inside. */
    static int depth(Substitution around) {
        int depth = 0;
        for (Substitution each = around; each != null; each = each.enclosing) {
            depth++;
        }
        return depth;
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
     * {@link #expect}, which tries what a position says, this settles by what the application was
     * given: what a walk decides is the application's decision from the moment it is made, and a
     * reading that turned out to disagree does not un-decide the positions before it. So a caller
     * that goes on after {@code Disagrees} is carrying an application whose readings did not all
     * agree, which is not something to build a type from. A caller refuses at once, or drops the
     * whole {@code Substitution}, or goes on only to where the same function is read again, which is
     * held to what was decided and refused there.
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
        for (int i = 0; i < declared.size(); i++) {
            if (declared.get(i) == null || actual.get(i) == null) {
                continue;
            }
            // Neither side is written through first. A variable already decided is still the
            // variable this reading is about, and writing what it stands for in its place would
            // leave nothing for a later, more definite reading to rebind.
            read(declared.get(i), new OneTypeForAVariable.Reading(actual.get(i), false, i), now);
        }
        Fit[] fits = new Fit[declared.size()];
        Arrays.fill(fits, Fit.FITS);
        now.forEach((variable, readings) -> settle(variable, readings, fits, kinds, sums));
        for (int i = 0; i < declared.size(); i++) {
            if (declared.get(i) != null && actual.get(i) == null) {
                Set<Type.MetaVar> unread = new HashSet<>();
                addVariables(declared.get(i), unread);
                for (Type.MetaVar variable : unread) {
                    Substitution owner = owning(variable);
                    owner.decided.remove(variable);
                    owner.said.remove(variable);
                }
            }
        }
        return List.of(fits);
    }

    /** Adds to {@code to} what {@code reading}, of the position {@code declared} stands at, says of
     *  each variable in either. */
    private static void read(Type declared, OneTypeForAVariable.Reading reading,
                             Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> to) {
        OneTypeForAVariable.eachPosition(declared, reading.type(), (left, right, turned) -> {
            boolean taken = turned != reading.taken();
            if (left instanceof Type.MetaVar m) {
                to.computeIfAbsent(m, _ -> new ArrayList<>())
                        .add(new OneTypeForAVariable.Reading(right, taken, reading.argument()));
                return true;
            }
            // The other side carries what this one left open: a declared `List<Int>` read against a
            // result still standing at a variable says what that is.
            if (right instanceof Type.MetaVar m) {
                to.computeIfAbsent(m, _ -> new ArrayList<>())
                        .add(new OneTypeForAVariable.Reading(left, !taken, reading.argument()));
                return true;
            }
            return false;
        });
    }

    /**
     * Has each variable of {@code declared} be what {@code expected}, which is what the position the
     * application stands in takes, says of it ({@link WhatIsSaidOfAVariable#expectedAs}). Asked
     * before anything is given. What does not go with {@code declared} says nothing of any of them,
     * and neither does a position of it that is still open: the reading is tried, and only one that
     * goes is kept.
     */
    void expect(Type declared, Type expected, DeclarationKinds kinds, SumCases sums) {
        Substitution tried = new Substitution();
        Type position = zonk(expected);
        if (tried.decide(declared, position, kinds, sums) instanceof Fit.Disagrees
                || tried.hold(declared, position, kinds, sums) instanceof Fit.Disagrees) {
            return;
        }
        Set<Type.MetaVar> variables = new LinkedHashSet<>();
        addVariables(declared, variables);
        for (Type.MetaVar m : variables) {
            if (tried.at(m) != null && !tried.open(m)) {
                Type at = tried.zonk(m);
                said.put(m, WhatIsSaidOfAVariable.expectedAs(at));
                decided.put(m, at);
            }
        }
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
        List<Type> open = new ArrayList<>();
        for (OneTypeForAVariable.Reading reading : readings) {
            // What the reading stands for, not how it was written: a variable another application
            // decided is that decision here.
            Type at = zonk(reading.type());
            if (open(at)) {
                open.add(at);
            } else {
                weighed.add(new OneTypeForAVariable.Reading(at, reading.taken(),
                        reading.argument()));
            }
        }
        if (held != null && open(held)) {
            // What this one stands for is of variables still open, and what is said of it is said of
            // them.
            Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> within = new LinkedHashMap<>();
            weighed.forEach(reading -> read(zonk(held), reading, within));
            within.forEach((variable, said) -> settle(variable, said, fits, kinds, sums));
        } else if (!weighed.isEmpty()) {
            WhatIsSaidOfAVariable variable = owner.said.computeIfAbsent(m,
                    _ -> WhatIsSaidOfAVariable.standingAt(held == null ? null : zonk(held)));
            variable.weigh(weighed, kinds, sums, fits);
            owner.decided.put(m, variable.type());
        }
        for (Type each : open) {
            Type at = zonk(each);
            Type now = zonk(m);
            // A variable cannot stand for something it stands inside: a list of itself is a value
            // that would have to hold itself. It stays open, and the reading that said so settles
            // nothing rather than being taken as a disagreement — the same answer {@link Readings}
            // gives the same question.
            if (now.equals(m) || BottomInfer.answersNoValue(now)) {
                if (!Type.mentions(at, m::equals)) {
                    owner.decided.put(m, at);
                }
            } else if (open(now) && !now.equals(at)) {
                // Both are what this one is, so they are one: which was met first decides nothing.
                Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> tied = new LinkedHashMap<>();
                read(now, new OneTypeForAVariable.Reading(at, false,
                        readings.getFirst().argument()), tied);
                tied.forEach((variable, said) -> settle(variable, said, fits, kinds, sums));
            }
        }
    }

    /**
     * Decides {@code variable} by what the functions given it answer it by
     * ({@link WhatIsSaidOfAVariable#grow}), answering for each how it goes with the rest.
     */
    List<Fit> grow(Type variable, List<Type> answers, EnclosingSums enclosing) {
        List<Type> at = answers.stream().map(this::zonk).toList();
        if (!(variable instanceof Type.MetaVar m) || at.stream().anyMatch(this::open)
                || (owning(m).at(m) != null && open(m))) {
            // Something is still open, which is for the deciding to tie together.
            return decideTogether(Collections.nCopies(answers.size(), variable), answers,
                    enclosing.kinds(), enclosing.sums());
        }
        Fit[] fits = new Fit[answers.size()];
        Arrays.fill(fits, Fit.FITS);
        Substitution owner = owning(m);
        Type held = owner.at(m);
        if (held instanceof Type.MetaVar same) {
            // The two are one variable, and what was said of it is kept with the other.
            return grow(same, answers, enclosing);
        }
        WhatIsSaidOfAVariable said = owner.said.computeIfAbsent(m,
                _ -> WhatIsSaidOfAVariable.standingAt(held == null ? null : zonk(held)));
        said.grow(at, enclosing, fits);
        if (said.type() != null) {
            owner.decided.put(m, said.type());
        }
        return List.of(fits);
    }

    /**
     * Says that values are bound at what was decided so far. What is read from here on moves
     * nothing they said, and says what they left open ({@link WhatIsSaidOfAVariable#stand}).
     */
    void stand() {
        said.values().forEach(WhatIsSaidOfAVariable::stand);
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

    /** What the functions this application is given are weighed with, a case being taken as one of
     *  {@code enclosing} where it is more than that case. */
    FunctionsGiven.Decisions with(EnclosingSums enclosing) {
        return new FunctionsGiven.Decisions() {
            @Override
            public Type at(Type declared) {
                return zonk(declared);
            }

            @Override
            public List<Fit> decide(List<Type> declared, List<Type> actual) {
                return decideTogether(declared, actual, enclosing.kinds(), enclosing.sums());
            }

            @Override
            public List<Fit> grow(Type variable, List<Type> answers) {
                return Substitution.this.grow(variable, answers, enclosing);
            }

            @Override
            public EnclosingSums enclosing() {
                return enclosing;
            }
        };
    }

    /**
     * Whether {@code t}, with what is decided written into it, is a type and is done saying what a
     * value of it holds. A variable a declaration wrote is one: it is what the body it is met in
     * takes it to be, and no application in that body has it be anything else.
     */
    static boolean settled(Type t) {
        return !Type.mentions(t, x -> x instanceof Type.MetaVar || x instanceof Type.Nothing);
    }

    /**
     * What a function is told it takes where some of that is still open, each open variable standing
     * for any type while the function is read. An application inside the function holds no variable
     * of the one it is given to, so what it reads says nothing of them.
     */
    static final class ToldWhatIsOpen {
        private final Map<Type.MetaVar, Type> any = new HashMap<>();
        private final Map<String, Type> back = new HashMap<>();
        private final Type.FnOf told;

        ToldWhatIsOpen(Type.FnOf takes) {
            Type.mentions(takes, t -> {
                if (t instanceof Type.MetaVar open && !any.containsKey(open)) {
                    // Named by the application too, one inside the function having its own.
                    Type.Var stands = new Type.Var(open.application() + " " + open.spelling(),
                            true);
                    any.put(open, stands);
                    back.put(stands.name(), open);
                }
                return false;   // a collector, not a test: every position is visited
            });
            this.told = any.isEmpty() ? takes : (Type.FnOf) TypeOps.substituteMetas(takes, any);
        }

        Type.FnOf told() {
            return told;
        }

        /** {@code read} with the variables of the application where they were told. */
        Type back(Type read) {
            return back.isEmpty() ? read : TypeOps.substitute(read, back);
        }
    }

    /**
     * {@code t} as it leaves the application: decided where the application decided, and read as the
     * empty-collection bottom where it did not.
     *
     * <p>A variable nothing pinned is in the same position as the element of {@code []}, and takes
     * the same answer (ADR-0028) — not the annotation being thrown away, which would lose the
     * constructor and the arguments that <em>were</em> decided. {@code Map<String, _>} still says the
     * result is a map with {@code String} keys.
     *
     * <p>Nothing below elaboration ever sees a {@link Type.MetaVar}, because everything the
     * application hands out goes through here.
     */
    Type settle(Type t) {
        Type at = zonk(t);
        return Type.mentions(at, x -> x instanceof Type.MetaVar) ? toBottom(at) : at;
    }

    /** Whether {@code t} still holds a variable this application has not decided. */
    boolean open(Type t) {
        return Type.mentions(zonk(t), x -> x instanceof Type.MetaVar);
    }

    /** Every variable still open read as the bottom, at every depth. */
    private Type toBottom(Type t) {
        return t instanceof Type.MetaVar ? Type.NOTHING : Type.mapChildren(t, this::toBottom);
    }
}
