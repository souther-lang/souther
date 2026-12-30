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
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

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
    /** What the position this application stands in takes each of its variables as. */
    private final Map<Type.MetaVar, TypesSaid> expected = new LinkedHashMap<>();
    /** Whether the functions given do not hold at what that position says. */
    private boolean namesNothing;
    /** What each variable was where each application of a function given began that took it. */
    private final Map<Type.MetaVar, Map<BindingOwner, Type>> handed = new HashMap<>();
    /** One for every application standing inside the outermost, since reading one writes to those
     *  around it. */
    private final WrittenOver writtenOver;
    private final BindingOwner mine;
    private final Substitution enclosing;
    private long asked;

    /** The decisions of one application, and of the applications it stands inside. A variable
     * belongs to the application that instantiated it, so a reading of one this expansion did not
     * make is recorded where it belongs rather than shadowed here. */
    Substitution(BindingOwner mine, Substitution enclosing) {
        this.mine = mine;
        this.enclosing = enclosing;
        this.writtenOver = enclosing == null ? new WrittenOver() : enclosing.writtenOver;
    }

    Substitution() {
        this(null, null);
    }

    /** Every write to what is decided is made here. */
    private <K, V> void write(Map<K, V> in, K key, V now) {
        writtenOver.write(in, key, now);
    }

    /** What puts everything decided back as it is now, here and in every application this one stands
     *  inside. A reading that is tried, or that fails, decides nothing. */
    Runnable mark() {
        return writtenOver.mark();
    }

    /** What puts back as it is now all that reading a part of a body leaves behind: what is decided
     *  in the applications {@code around} it and what {@code functions} settles, null being none. */
    static Runnable markTheBody(Substitution around, OneTypeForABinding functions) {
        Runnable decided = around == null ? () -> { } : around.mark();
        Runnable settled = functions == null ? () -> { } : functions.mark();
        return () -> {
            decided.run();
            settled.run();
        };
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
        enclosing.asked++;
        return enclosing.owning(m);
    }

    private Type at(Type.MetaVar m) {
        Type here = decided.get(m);
        if (here != null || enclosing == null || m.application().equals(mine)) {
            return here;
        }
        enclosing.asked++;
        return enclosing.at(m);
    }

    /** Whether this application is the one that instantiated {@code m}. */
    boolean isOf(Type.MetaVar m) {
        return m.application().equals(mine);
    }

    /**
     * {@code t} with each variable in it at the widest that goes with everything said of it: what
     * every place that takes it takes, wherever that takes what it was decided as, and otherwise
     * what it was decided as. One still open is left standing.
     *
     * <p>What is decided is the narrowest every value given may stand as. That is what the
     * application comes to, and not a limit on a value still to be given: the limit is what the
     * value is handed to.
     */
    Type widest(Type t, DeclarationKinds kinds, SumCases sums) {
        return widest(t, true, kinds, sums);
    }

    /** {@link #widest}, where a place takes the variable. One that only values were given for is
     *  left standing: how wide it may be is not said. */
    Type whatTakes(Type t, DeclarationKinds kinds, SumCases sums) {
        return widest(t, false, kinds, sums);
    }

    /** Whether a variable left standing in {@code t} is one something was decided for. */
    boolean hasDecidedSomeOf(Type t) {
        return Type.mentions(t, x -> x instanceof Type.MetaVar m && at(m) != null);
    }

    private Type widest(Type t, boolean byValues, DeclarationKinds kinds, SumCases sums) {
        if (!(t instanceof Type.MetaVar m)) {
            return Type.mapChildren(t, child -> widest(child, byValues, kinds, sums));
        }
        Type at = at(m);
        if (at == null || at instanceof Type.MetaVar) {
            return at == null ? m : widest(at, byValues, kinds, sums);
        }
        WhatIsSaidOfAVariable so = owning(m).said.get(m);
        Type taken = so == null ? null : so.takenAs(kinds, sums);
        return (taken == null && !byValues) ? m
                : OneTypeForAVariable.expectedAs(taken, widest(at, true, kinds, sums), kinds, sums);
    }

    /** How often an application standing inside this one asked something of it or of one it stands
     *  inside. A reading that adds nothing to that is the same whatever is decided here. */
    long askedFromInside() {
        long all = 0;
        for (Substitution each = this; each != null; each = each.enclosing) {
            all += each.asked;
        }
        return all;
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
        return decideTogether(declared, actual, EnclosingSums.none(kinds, sums), Map.of());
    }

    /**
     * The same, with what is said of a variable in {@code grown} said by functions given it, which
     * may have it be more ({@link WhatIsSaidOfAVariable#grow}). Each has there what chooses among
     * the {@code enclosing} sums that take all that is answered.
     */
    private List<Fit> decideTogether(List<Type> declared, List<Type> actual, EnclosingSums enclosing,
                                     Map<Type, Function<List<Type>, Type>> grown) {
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
        // What each reading stands for, not how it was written: a variable another application
        // decided is that decision here.
        boolean others = false;
        for (Map.Entry<Type.MetaVar, List<OneTypeForAVariable.Reading>> each : now.entrySet()) {
            others |= isOfOthers(each.getKey());
            for (int i = 0; i < each.getValue().size(); i++) {
                OneTypeForAVariable.Reading reading = each.getValue().get(i);
                if (PositionsOfOthers.holdsAVariable(reading.type())) {
                    Type at = zonk(reading.type());
                    others |= PositionsOfOthers.holdsAVariable(at);
                    each.getValue().set(i, new OneTypeForAVariable.Reading(at, reading.taken(),
                            reading.argument()));
                }
            }
        }
        if (!others) {
            List<Runnable> chosen = new ArrayList<>();
            now.forEach((variable, readings) -> {
                if (!grown.containsKey(variable)) {
                    Substitution owner = owning(variable);
                    owner.say(variable, new Weighing(enclosing, null)
                            .weigh(owner.saidOf(variable), readings, fits));
                }
            });
            // What chooses a sum reads the functions at what the others are, so those come first,
            // and none is chosen by another being.
            now.forEach((variable, readings) -> {
                if (grown.containsKey(variable)) {
                    Substitution owner = owning(variable);
                    WhatIsSaidOfAVariable come = new Weighing(enclosing, grown.get(variable))
                            .weigh(owner.saidOf(variable), readings, fits);
                    chosen.add(() -> owner.say(variable, come));
                }
            });
            chosen.forEach(Runnable::run);
        } else {
            settleTogether(now, enclosing, grown, fits);
        }
        for (int i = 0; i < declared.size(); i++) {
            if (declared.get(i) != null && actual.get(i) == null) {
                Set<Type.MetaVar> unread = new HashSet<>();
                addVariables(declared.get(i), unread);
                for (Type.MetaVar written : unread) {
                    Type.MetaVar variable = standsFor(written);
                    Substitution owner = owning(variable);
                    write(owner.decided, variable, null);
                    write(owner.said, variable, null);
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
     * Has each variable of {@code declared} be what {@code position}, which is what the position the
     * application stands in takes, says of it. Asked before anything is given, by a reader that is
     * given nothing after it but what goes with that.
     */
    void expect(Type declared, Type position, DeclarationKinds kinds, SumCases sums) {
        standsWhereTaken(declared, position, kinds, sums);
        List.copyOf(expected.keySet()).forEach(m -> name(m, kinds, sums));
    }

    /**
     * Says that the position the application stands in takes {@code declared} as {@code position},
     * which decides nothing until a variable is {@linkplain #name named} by it. What does not go
     * with {@code declared} says nothing of any variable in it: the reading is tried, and only one
     * that goes is kept. A position of it that is still open says nothing, whatever those beside it
     * do. A variable of an application around this one is not this position's to say.
     */
    void standsWhereTaken(Type declared, Type position, DeclarationKinds kinds, SumCases sums) {
        Substitution tried = new Substitution();
        Type taken = zonk(position);
        if (tried.decide(declared, taken, kinds, sums) instanceof Fit.Disagrees
                || tried.hold(declared, taken, kinds, sums) instanceof Fit.Disagrees) {
            return;
        }
        Set<Type.MetaVar> variables = new LinkedHashSet<>();
        addVariables(declared, variables);
        for (Type.MetaVar m : variables) {
            Type at = tried.settle(m);
            if (owning(m) == this && !BottomInfer.answersNoValue(at)) {
                // It may stand at several places of what is declared, and the position name it
                // otherwise at each.
                Set<Type> each = new LinkedHashSet<>();
                tried.saidOf(m).said().forEach(reading -> each.add(reading.type()));
                boolean names = each.stream().allMatch(name ->
                        TypeOps.assignable(name, at, kinds, sums)
                                && TypeOps.assignable(at, name, kinds, sums));
                write(expected, m, (names && !each.isEmpty()) ? new TypesSaid(each, at)
                        : TypesSaid.only(at));
            }
        }
    }

    /** What the position the application stands in takes {@code m} as. */
    private TypesSaid takenAs(Type.MetaVar m) {
        return expected.getOrDefault(m, TypesSaid.NOTHING);
    }

    /** {@code t} with what that position takes each variable as written into it. */
    private Type asTaken(Type t) {
        return t instanceof Type.MetaVar m
                ? Objects.requireNonNullElse(takenAs(m).type(), m)
                : Type.mapChildren(t, this::asTaken);
    }

    /** Has the position the application stands in name {@code variable}
     *  ({@link WhatIsSaidOfAVariable#named}), and answers whether that moved it. */
    boolean name(Type variable, DeclarationKinds kinds, SumCases sums) {
        if (!(variable instanceof Type.MetaVar m) || owning(m) != this) {
            return false;
        }
        Type before = zonk(m);
        PositionsOfOthers others = isOfOthers(m)
                ? new PositionsOfOthers(decided.get(m)) : null;
        if (others != null) {
            others.variables().forEach(each -> name(each, kinds, sums));
        }
        if (takenAs(m).type() != null && !(decided.get(m) instanceof Type.MetaVar)) {
            WhatIsSaidOfAVariable named = besideOthers(m).named(kinds, sums);
            write(said, m, named);
            write(decided, m, others == null ? named.type() : others.with(named.type()));
        }
        return !zonk(m).equals(before);
    }

    /** Has the position the application stands in say nothing of any variable: the functions given
     *  do not hold at what it says. */
    private void nameNothing() {
        namesNothing = true;
        writtenOver.wrote(() -> namesNothing = false);
    }

    /** {@code declared} with what the position the application stands in takes each variable as
     *  written into it, whatever is decided of that one, and what is decided of any other. */
    Type whereTaken(Type declared) {
        return zonk(asTaken(declared));
    }

    /**
     * What the body answering {@code declared} is told it answers, the application standing where
     * {@code position} is taken: what is decided, and what that position says of what is not. Where
     * that leaves something open, all that the position takes, or null where it says nothing.
     */
    Type told(Type declared, Type position) {
        Type at = zonk(declared);
        Type told = namesNothing ? at : asTaken(at);
        return !open(told) ? told : namesNothing ? null : position;
    }

    /** What has been said of {@code m}, which is this application's. */
    private WhatIsSaidOfAVariable saidOf(Type.MetaVar m) {
        WhatIsSaidOfAVariable so = said.get(m);
        Type held = at(m);
        return so != null ? so : WhatIsSaidOfAVariable.standingAt(
                held == null ? null : zonk(held), takenAs(m));
    }

    private void say(Type.MetaVar m, WhatIsSaidOfAVariable now) {
        write(said, m, now);
        if (now.type() != null) {
            write(decided, m, now.type());
        }
    }

    /** Everything said of {@code variable}, which is this application's. The type it comes to does
     *  not say what decided it, so this is what another reading of the application begins with. Of
     *  one that others are part of, it is that they came to what they did. */
    WhatIsSaidOfAVariable allSaidOf(Type.MetaVar variable) {
        return isOfOthers(variable)
                ? WhatIsSaidOfAVariable.standingAt(settle(variable), takenAs(variable))
                : saidOf(variable);
    }

    /** Has {@code variable}, which is this application's, begin with {@code said}. */
    void beginWith(Type.MetaVar variable, WhatIsSaidOfAVariable said) {
        say(variable, said);
    }

    /** Says that {@code application} hands on what {@code variable} is now, to what takes it. */
    void handedBy(BindingOwner application, Type variable) {
        if (variable instanceof Type.MetaVar m) {
            Substitution owner = owning(m);
            Map<BindingOwner, Type> now = new HashMap<>(owner.handed.getOrDefault(m, Map.of()));
            now.put(application, zonk(m));
            write(owner.handed, m, now);
        }
    }

    /** Whether an application handed on any variable of this one. */
    boolean handedOnAny() {
        return !handed.isEmpty();
    }

    /** Whether an application last handed {@code variable} on when it was not all it is. */
    boolean handedAtLess(Type variable) {
        Type now = zonk(variable);
        return variable instanceof Type.MetaVar m && owning(m).handed.getOrDefault(m, Map.of())
                .values().stream().anyMatch(at -> !at.equals(now));
    }

    private static void addVariables(Type t, Set<Type.MetaVar> to) {
        if (t instanceof Type.MetaVar m) {
            to.add(m);
        }
        Type.forEachChild(t, child -> addVariables(child, to));
    }

    /** What {@code m}, which is this application's, was written as standing for, where a variable is
     *  in that, and what was said of it. */
    private VariablesTogether.Known known(Type.MetaVar m) {
        return new VariablesTogether.Known(isOfOthers(m) ? decided.get(m) : null,
                besideOthers(m).said());
    }

    /** What was said of {@code m}, which is this application's, save where another variable stands
     *  in it. */
    private WhatIsSaidOfAVariable besideOthers(Type.MetaVar m) {
        if (!isOfOthers(m)) {
            return saidOf(m);
        }
        WhatIsSaidOfAVariable so = said.get(m);
        return so != null ? so : WhatIsSaidOfAVariable.standingAt(null, takenAs(m));
    }

    /**
     * Settles the variables of {@code now} and those that stand with them, writing at the place of
     * each argument in {@code fits} what it does not go with.
     *
     * <p>Which variables are one, and all that is said of each, is found first and of all of them
     * ({@link VariablesTogether}). Then each is weighed once, by all of it. Each position of what one
     * is is settled on its own: what is said where another stands is said of that one, and every
     * other position is its own, whatever is open beside it.
     */
    private void settleTogether(Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> now,
                                EnclosingSums enclosing,
                                Map<Type, Function<List<Type>, Type>> grown, Fit[] fits) {
        List<OneTypeForAVariable.Reading> all = now.values().stream().flatMap(List::stream).toList();
        int tells = all.stream()
                .filter(reading -> PositionsOfOthers.holdsAVariable(reading.type())).findFirst()
                .orElse(all.getFirst()).argument();
        List<VariablesTogether.One> ones = VariablesTogether.of(now, m -> owning(m).known(m),
                m -> depth(owning(m)), tells);
        Map<Type.MetaVar, WhatIsSaidOfAVariable> before = new HashMap<>();
        ones.forEach(one -> before.put(one.as(), whatEitherSaid(one, enclosing)));
        ones.forEach(one -> handOn(one, before, enclosing));
        ones.forEach(this::standForOne);
        Set<Type.MetaVar> inside = new HashSet<>();
        List<Supplier<Runnable>> choosing = new ArrayList<>();
        for (VariablesTogether.One one : ones) {
            Substitution owner = owning(one.as());
            one.itself().forEach(reading -> fits[reading.argument()] =
                    new Fit.Disagrees(owner.settle(one.as()), toBottom(reading.type())));
            Function<List<Type>, Type> chooses = one.all().stream().map(grown::get)
                    .filter(Objects::nonNull).findFirst().orElse(null);
            // A case is taken as its sum only where it is all that the variable is.
            Weighing weighing = new Weighing(enclosing, chooses != null ? chooses
                    : inside.contains(one.as()) ? _ -> null : null);
            if (weighing.which() != null && one.others() != null) {
                inside.addAll(one.others().variables());
            }
            Supplier<Runnable> settling = () ->
                    owner.settle(one, before.get(one.as()), weighing, fits);
            if (chooses == null) {
                settling.get().run();
            } else {
                choosing.add(settling);
            }
        }
        // What chooses a sum reads the functions at what the others are, so those come first, and
        // none is chosen by another being.
        choosing.stream().map(Supplier::get).toList().forEach(Runnable::run);
    }

    /** What the variables of {@code one} were taken as and bound at, of those of the application
     *  that the one the others stand for is of. */
    private WhatIsSaidOfAVariable whatEitherSaid(VariablesTogether.One one,
                                                 EnclosingSums enclosing) {
        Substitution owner = owning(one.as());
        WhatIsSaidOfAVariable so = owner.besideOthers(one.as());
        for (Type.MetaVar each : one.all()) {
            if (!each.equals(one.as()) && owning(each) == owner) {
                so = so.beside(owner.besideOthers(each), enclosing.kinds(), enclosing.sums());
            }
        }
        return so;
    }

    /** Has each variable standing in {@code one} be taken as and bound at what that was there, where
     *  the two are of one application. */
    private void handOn(VariablesTogether.One one, Map<Type.MetaVar, WhatIsSaidOfAVariable> before,
                        EnclosingSums enclosing) {
        if (one.others() == null) {
            return;
        }
        WhatIsSaidOfAVariable so = before.get(one.as());
        for (Type.MetaVar each : one.others().variables()) {
            Set<Type> taken = one.others().said(so.expected().each(), each);
            Set<Type> stands = one.others().said(so.stands().each(), each);
            if (owning(each) == owning(one.as()) && !(taken.isEmpty() && stands.isEmpty())) {
                before.computeIfPresent(each, (_, held) -> held.beside(new WhatIsSaidOfAVariable(
                        List.of(), TypesSaid.of(taken, true, enclosing.kinds(), enclosing.sums()),
                        so.named(),
                        TypesSaid.of(stands, false, enclosing.kinds(), enclosing.sums()), null),
                        enclosing.kinds(), enclosing.sums()));
            }
        }
    }

    /** Has every variable of {@code one} stand for the one of them that they are. */
    private void standForOne(VariablesTogether.One one) {
        for (Type.MetaVar each : one.all()) {
            Substitution owner = owning(each);
            if (!each.equals(one.as())) {
                owner.write(owner.decided, each, one.as());
                owner.write(owner.said, each, null);
            } else if (owner.decided.get(each) instanceof Type.MetaVar) {
                owner.write(owner.decided, each, null);
            }
        }
    }

    /** Weighs all that is said of {@code one}, which is this application's, {@code so} being what it
     *  was taken as and bound at, and answers what writes down what that comes to. */
    private Runnable settle(VariablesTogether.One one, WhatIsSaidOfAVariable so, Weighing weighing,
                            Fit[] fits) {
        PositionsOfOthers others = one.others();
        boolean named = so.named() && !besideOthers(one.as()).named();
        WhatIsSaidOfAVariable held = others == null ? so : so.map(others::without);
        // What says nothing where another of them stands leaves that one open.
        boolean alone = one.all().size() == 1;
        List<OneTypeForAVariable.Reading> says = itsOwn(one.now(), others, alone);
        WhatIsSaidOfAVariable come;
        if (one.learned()) {
            List<OneTypeForAVariable.Reading> said = itsOwn(one.said(), others, alone);
            Fit[] apart = fits.clone();
            WhatIsSaidOfAVariable began = new Weighing(weighing.enclosing(), null)
                    .weigh(held.unread(), said, apart);
            // What was said of each may go together only beside what is said now.
            come = Arrays.equals(apart, fits) ? weighing.weigh(began, says, fits)
                    : weighing.weigh(held.unread(),
                            Stream.concat(said.stream(), says.stream()).toList(), fits);
        } else {
            come = weighing.weigh(held, says, fits);
        }
        if (named) {
            come = come.named(weighing.enclosing().kinds(), weighing.enclosing().sums());
        }
        WhatIsSaidOfAVariable now = come;
        return () -> {
            if (!so.expected().each().isEmpty()) {
                write(expected, one.as(), so.expected());
            }
            write(said, one.as(), now);
            write(decided, one.as(), others == null ? now.type()
                    : now.type() == null ? others.at() : others.with(now.type()));
        };
    }

    /** What {@code readings} say of a variable where none of {@code others}, null being none, stands
     *  in it, those that say {@code nothing} among them or not. */
    private List<OneTypeForAVariable.Reading> itsOwn(List<OneTypeForAVariable.Reading> readings,
                                                     PositionsOfOthers others, boolean nothing) {
        return readings.stream().map(reading -> {
            Type closed = toBottom(reading.type());
            return new OneTypeForAVariable.Reading(others == null ? closed : others.without(closed),
                    reading.taken(), reading.argument());
        }).filter(reading -> nothing || !(reading.type() instanceof Type.Nothing)).toList();
    }

    /**
     * How readings are weighed with what was said of a variable.
     *
     * @param which what chooses among the {@code enclosing} sums where functions given the variable
     *              say them, and null where they do not
     */
    private record Weighing(EnclosingSums enclosing, Function<List<Type>, Type> which) {

        /** Weighs {@code now} with what {@code so} has, writing at the place of each argument in
         *  {@code fits} what it does not go with. */
        WhatIsSaidOfAVariable weigh(WhatIsSaidOfAVariable so,
                                    List<OneTypeForAVariable.Reading> now, Fit[] fits) {
            return now.isEmpty() ? so
                    : which == null ? so.weigh(now, enclosing.kinds(), enclosing.sums(), fits)
                            : so.grow(now, enclosing, which, fits);
        }
    }

    /** Whether two variables were found to be one. */
    private boolean isOne(Type one, Type other) {
        return one instanceof Type.MetaVar first && other instanceof Type.MetaVar second
                && standsFor(first).equals(standsFor(second));
    }

    private Type.MetaVar standsFor(Type.MetaVar m) {
        return at(m) instanceof Type.MetaVar as ? standsFor(as) : m;
    }

    /** Whether some of what {@code m} is is another variable's, whether or not that is decided. */
    private boolean isOfOthers(Type.MetaVar m) {
        Type held = owning(m).decided.get(m);
        return held != null && PositionsOfOthers.holdsAVariable(held);
    }

    /**
     * Decides {@code variable} by what the functions given it answer it by
     * ({@link WhatIsSaidOfAVariable#grow}), answering for each how it goes with the rest. Of several
     * sums that take them all it is the narrowest.
     */
    List<Fit> grow(Type variable, List<Type> answers, EnclosingSums enclosing) {
        return decideTogether(Collections.nCopies(answers.size(), variable), answers, enclosing,
                Map.of(variable, enclosing::narrowest));
    }

    /**
     * Says that values are bound at what was decided so far. What is read from here on moves
     * nothing they said, and says what they left open ({@link WhatIsSaidOfAVariable#standing}).
     */
    void stand() {
        Map.copyOf(said).forEach((m, so) -> write(said, m, so.standing()));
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
     *  {@code enclosing} where it is more than that case, in a body whose functions take what
     *  {@code functions} settles, null being none. */
    FunctionsGiven.Decisions with(EnclosingSums enclosing, OneTypeForABinding functions) {
        return new FunctionsGiven.Decisions() {
            @Override
            public Runnable mark() {
                return Substitution.this.mark();
            }

            @Override
            public Runnable markTheBody() {
                return Substitution.markTheBody(Substitution.this, functions);
            }

            @Override
            public boolean readsWithTheRest() {
                return functions != null && functions.readsWithTheRest();
            }

            @Override
            public Type alone(Supplier<Type> reading) {
                return tried(() -> functions == null ? reading.get() : functions.alone(reading));
            }

            @Override
            public Type besideWhatWasSettled(Supplier<Type> reading) {
                return tried(() -> functions == null ? reading.get()
                        : functions.besideWhatWasSettled(reading));
            }

            private Type tried(Supplier<Type> reading) {
                Runnable unread = mark();
                try {
                    return reading.get();
                } finally {
                    unread.run();
                }
            }

            @Override
            public Supplier<Runnable> readApart() {
                if (functions == null) {
                    return () -> () -> { };
                }
                Runnable unsaid = functions.mark();
                int before = functions.said();
                return () -> {
                    Runnable again = functions.saidSince(before);
                    unsaid.run();
                    return again;
                };
            }

            @Override
            public boolean name(Type variable) {
                return Substitution.this.name(variable, enclosing.kinds(), enclosing.sums());
            }

            @Override
            public void nameNothing() {
                Substitution.this.nameNothing();
            }

            @Override
            public boolean holds(Type declared, Type is) {
                return hold(declared, is, enclosing.kinds(), enclosing.sums())
                        instanceof Fit.Fits;
            }

            @Override
            public Type settled(Type declared) {
                return settle(declared);
            }

            @Override
            public Type at(Type declared) {
                return zonk(declared);
            }

            @Override
            public List<Fit> decide(List<Type> declared, List<Type> actual,
                                    Map<Type, Function<List<Type>, Type>> grown) {
                return decideTogether(declared, actual, enclosing, grown);
            }

            @Override
            public boolean isOne(Type one, Type other) {
                return Substitution.this.isOne(one, other);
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
