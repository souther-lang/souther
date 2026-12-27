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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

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
    private final Map<Type.MetaVar, Type> expected = new LinkedHashMap<>();
    /** Whether the functions given do not hold at what that position says. */
    private boolean namesNothing;
    /** What each accumulated variable was where each application handing it on began. */
    private final Map<Type.MetaVar, Map<BindingOwner, Type>> handed = new HashMap<>();
    /** What a reading of this application before this one had of the variables it began with. */
    private final Map<Type.MetaVar, WhatIsSaidOfAVariable> begunWith = new HashMap<>();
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
        return decideTogether(declared, actual, EnclosingSums.none(kinds, sums), Map.of(), false);
    }

    /**
     * The same, with what is said of a variable in {@code grown} said by functions given it, which
     * may have it be more ({@link WhatIsSaidOfAVariable#grow}). Each has there what chooses among
     * the {@code enclosing} sums that take all that is answered. {@code again} is whether all of it
     * is said by functions that answered before.
     */
    private List<Fit> decideTogether(List<Type> declared, List<Type> actual, EnclosingSums enclosing,
                                     Map<Type, Function<List<Type>, Type>> grown, boolean again) {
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
        // Which variables are one is told first, so that what is said of either is said of both.
        Set<Type.MetaVar> ofOthers = new LinkedHashSet<>();
        now.forEach((variable, readings) -> {
            if (now.size() > 1
                    && readings.stream().anyMatch(reading -> open(reading.type()))) {
                ofOthers.add(variable);
            }
        });
        Consumer<Type.MetaVar> settled = variable -> settle(variable, now.get(variable), fits,
                new Weighing(enclosing, grown.get(variable), again));
        ofOthers.forEach(settled);
        now.keySet().forEach(variable -> {
            if (!ofOthers.contains(variable)) {
                settled.accept(variable);
            }
        });
        for (int i = 0; i < declared.size(); i++) {
            if (declared.get(i) != null && actual.get(i) == null) {
                Set<Type.MetaVar> unread = new HashSet<>();
                addVariables(declared.get(i), unread);
                for (Type.MetaVar variable : unread) {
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
                write(expected, m, at);
            }
        }
    }

    /** Has the position the application stands in name {@code variable}
     *  ({@link WhatIsSaidOfAVariable#named}), and answers whether that moved it. */
    boolean name(Type variable, DeclarationKinds kinds, SumCases sums) {
        if (!(variable instanceof Type.MetaVar m) || owning(m) != this) {
            return false;
        }
        Type before = zonk(m);
        PositionsOfOthers others = isOfOthers(m)
                ? PositionsOfOthers.of(decided.get(m), List.of()) : null;
        if (others != null) {
            others.variables().forEach(each -> name(each, kinds, sums));
        }
        if (expected.containsKey(m) && (others == null || others.whole() == null)) {
            WhatIsSaidOfAVariable named = saidOf(m).named(kinds, sums);
            if (others == null) {
                say(m, named);
            } else {
                sayBeside(others, m, named);
            }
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
        return zonk(TypeOps.substituteMetas(declared, expected));
    }

    /**
     * What the body answering {@code declared} is told it answers, the application standing where
     * {@code position} is taken: what is decided, and what that position says of what is not. Where
     * that leaves something open, all that the position takes, or null where it says nothing.
     */
    Type told(Type declared, Type position) {
        Type at = zonk(declared);
        Type told = namesNothing ? at : TypeOps.substituteMetas(at, expected);
        return !open(told) ? told : namesNothing ? null : position;
    }

    /** What has been said of {@code m}, which is this application's. */
    private WhatIsSaidOfAVariable saidOf(Type.MetaVar m) {
        WhatIsSaidOfAVariable so = said.get(m);
        Type held = at(m);
        return so != null ? so : WhatIsSaidOfAVariable.standingAt(
                held == null ? null : zonk(held), expected.get(m));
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
                ? WhatIsSaidOfAVariable.standingAt(settle(variable), expected.get(variable))
                        .following(begunWith.get(variable))
                : saidOf(variable);
    }

    /** Has {@code variable}, which is this application's, begin with {@code said}, by a reading of
     *  the application before this one. Whatever is said of it from here on is said again. */
    void beginWith(Type.MetaVar variable, WhatIsSaidOfAVariable said) {
        begunWith.put(variable, said);
        say(variable, said);
    }

    /** Says that {@code application} hands on what {@code variable} is now, to what answers it. */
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

    /**
     * Settles {@code m} by {@code readings} and by what was said of it before them, writing at the
     * place of each argument in {@code fits} what it does not go with.
     *
     * <p>Each position of what {@code m} is is settled on its own. One a variable still open is read
     * at is that variable's, and what is said there is said of it ({@link PositionsOfOthers}). Every
     * other is {@code m}'s, whatever is open beside it.
     */
    private void settle(Type.MetaVar m, List<OneTypeForAVariable.Reading> readings, Fit[] fits,
                        Weighing as) {
        Substitution owner = owning(m);
        Weighing weighing = owner.begunWith.containsKey(m) ? as.said(true) : as;
        boolean open = isOfOthers(m);
        List<OneTypeForAVariable.Reading> now = new ArrayList<>();
        for (OneTypeForAVariable.Reading reading : readings) {
            // What the reading stands for, not how it was written: a variable another application
            // decided is that decision here. A variable cannot stand for something it stands inside:
            // a list of itself is a value that would have to hold itself. It stays open, and the
            // reading that said so settles nothing rather than being taken as a disagreement — the
            // same answer {@link Readings} gives the same question.
            Type at = zonk(reading.type());
            boolean ofOthers = PositionsOfOthers.holdsAVariable(at);
            open |= ofOthers;
            if (!ofOthers || !Type.mentions(at, m::equals)) {
                now.add(new OneTypeForAVariable.Reading(at, reading.taken(), reading.argument()));
            }
        }
        if (now.isEmpty()) {
            return;
        }
        WhatIsSaidOfAVariable so = owner.saidOf(m);
        PositionsOfOthers others = !open ? null : PositionsOfOthers.of(owner.decided.get(m),
                now.stream().map(OneTypeForAVariable.Reading::type).toList());
        if (others == null) {
            owner.say(m, weighing.weigh(so, now, fits));
            return;
        }
        // What was said before is said of another variable by whatever tells the two are one here.
        int tells = now.stream().filter(reading -> open(reading.type())).findFirst()
                .orElse(now.getFirst()).argument();
        Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> before = others.said(
                so.said().stream().map(reading -> new OneTypeForAVariable.Reading(reading.type(),
                        reading.taken(), tells)).toList());
        Map<Type.MetaVar, List<OneTypeForAVariable.Reading>> more = others.said(now);
        for (Type.MetaVar variable : others.variables()) {
            owner.handOver(variable, others, so, before.getOrDefault(variable, List.of()), fits,
                    as);
            settle(variable, more.getOrDefault(variable, List.of()), fits,
                    others.whole() != null ? as : as.inside());
        }
        if (others.whole() != null) {
            owner.write(owner.decided, m, others.whole());
            owner.write(owner.said, m, null);
            return;
        }
        owner.sayBeside(others, m, weighing.weigh(so.map(others::without),
                now.stream().map(reading -> new OneTypeForAVariable.Reading(
                        others.without(toBottom(reading.type())), reading.taken(),
                        reading.argument())).toList(), fits));
    }

    /**
     * How readings are weighed with what was said of a variable.
     *
     * @param which what chooses among the {@code enclosing} sums where functions given the variable
     *              say them, and null where they do not
     * @param again whether all of them are said by functions that answered before
     */
    private record Weighing(EnclosingSums enclosing, Function<List<Type>, Type> which,
                            boolean again) {

        /** Weighs {@code now} with what {@code so} has, writing at the place of each argument in
         *  {@code fits} what it does not go with. */
        WhatIsSaidOfAVariable weigh(WhatIsSaidOfAVariable so,
                                    List<OneTypeForAVariable.Reading> now, Fit[] fits) {
            return which == null
                    ? so.weigh(now, enclosing.kinds(), enclosing.sums(), again, fits)
                    : so.grow(now, enclosing, which, again, fits);
        }

        /** This of a variable at a position inside the one it is of: a case is taken as its sum
         *  only where it is all that the variable is. */
        Weighing inside() {
            return which == null ? this : new Weighing(enclosing, _ -> null, again);
        }

        Weighing said(boolean again) {
            return new Weighing(enclosing, which, again);
        }
    }

    /** Has {@code m} be what {@code rest} says, and the variables of {@code others} where they are
     *  part of it. */
    private void sayBeside(PositionsOfOthers others, Type.MetaVar m, WhatIsSaidOfAVariable rest) {
        write(said, m, rest);
        write(decided, m, others.with(rest.type()));
    }

    /** Has {@code variable} begin with what {@code so} says at the positions of {@code others} that
     *  came to be its: what was {@code said} there and, where nothing was decided of it and it is of
     *  this application, what those are taken as and what is bound at them. */
    private void handOver(Type.MetaVar variable, PositionsOfOthers others, WhatIsSaidOfAVariable so,
                          List<OneTypeForAVariable.Reading> said, Fit[] fits, Weighing as) {
        boolean begins = owning(variable) == this && at(variable) == null;
        Type taken = begins ? others.said(so.expected(), variable) : null;
        if (taken != null && !expected.containsKey(variable)) {
            write(expected, variable, taken);
        }
        settle(variable, said, fits, new Weighing(as.enclosing(), null, as.again()));
        if (begins && !isOfOthers(variable)) {
            if (others.said(so.stands(), variable) != null) {
                say(variable, saidOf(variable).standing());
            }
            if (so.named()) {
                name(variable, as.enclosing().kinds(), as.enclosing().sums());
            }
        }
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
                Map.of(variable, enclosing::narrowest), false);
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
                                    Map<Type, Function<List<Type>, Type>> grown, boolean again) {
                return decideTogether(declared, actual, enclosing, grown, again);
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
