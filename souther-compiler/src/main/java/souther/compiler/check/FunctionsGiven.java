package souther.compiler.check;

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
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The functions one application is given, read for what they say of its variables once the values
 * have said theirs.
 *
 * <p>Reading a function needs to know what it takes, and that may be a variable another function
 * decides, so they are read in rounds. A round reads every function whose parameters are settled and
 * decides by all of them together. Where there is none to read, the functions left say themselves
 * what they take, first of the variables none of them would answer: what a function takes decides a
 * variable only where nothing answers it. Those that say nothing of it are read last, together, for
 * an answer that does not depend on it. Which round one is read in follows from what it is declared
 * as and what is settled, and never from where it is written.
 *
 * <p>One that {@linkplain #accumulates answers a variable it is given} may move it, as a fold's step
 * grows the accumulator its seed began, and every function taking that variable is then read again.
 * Every reader of a declared signature has that from here.
 *
 * <p>Which sum a case is taken as, and whether the position the application stands in names a
 * variable, are chosen here and once for a variable: by all the functions that take it, each of
 * which has to read at what is chosen. What is only tried on the way to that decides nothing.
 *
 * <p>A function of another number of parameters than is declared says nothing of any variable: no
 * position of it lines up with one of the declaration's. Refusing it is the caller's, which holds
 * each function to what is declared.
 */
final class FunctionsGiven {

    private final List<? extends Given> given;
    private final Decisions decisions;
    private final Fit[] fits;
    /** The ones whose answer waits on what they take, and that have not been read. */
    private final Set<Integer> unread = new LinkedHashSet<>();
    /** The ones with a type of their own that have not been held to what is settled there. */
    private final Set<Integer> untold = new LinkedHashSet<>();
    /** What each was last read taking, whether or not it read at that. */
    private final Map<Integer, Type.FnOf> readTaking = new HashMap<>();
    /** The type each was at that, null where it did not read. */
    private final Map<Integer, Type> readAs = new HashMap<>();
    /** What says again what each said, where it was last read, of the functions bound in the body.
     *  A reading another takes the place of said it of a type the function does not take. */
    private final Map<Integer, Runnable> said = new TreeMap<>();
    /** The accumulating ones that did not read at what they were last told. */
    private final Set<Integer> stuck = new LinkedHashSet<>();
    /** What the ones read taking nothing where that is open were declared to take then. */
    private final Map<Integer, List<Type>> takingNothing = new HashMap<>();
    private final Set<Position> asked = new HashSet<>();

    private FunctionsGiven(List<? extends Given> given, Decisions decisions) {
        this.given = given;
        this.decisions = decisions;
        this.fits = new Fit[given.size()];
        Arrays.fill(fits, Fit.FITS);
    }

    /** What an application has decided of its variables. */
    interface Decisions {
        /** {@code declared} with what is decided written into it. */
        Type at(Type declared);

        /** Decides by every one of {@code actual} together, answering how each goes with the rest. */
        List<Fit> decide(List<Type> declared, List<Type> actual);

        /** Decides {@code variable} by what the functions given it answer it by
         *  ({@link WhatIsSaidOfAVariable#grow}), {@code which} choosing among the sums that take
         *  them all, answering how each goes with the rest. */
        List<Fit> grow(Type variable, List<Type> answers, Function<List<Type>, Type> which);

        /** Has the position the application stands in name {@code variable}, and answers whether that
         *  moved it ({@link WhatIsSaidOfAVariable#named}). */
        boolean name(Type variable);

        /** Has that position say nothing of any variable. */
        void nameNothing();

        /** Whether what is of type {@code is} may stand where {@code declared} is written. */
        boolean holds(Type declared, Type is);

        /** {@code declared} as it leaves the application, what nothing decided being the bottom. */
        Type settled(Type declared);

        /** What puts what is decided back as it is now. */
        Runnable mark();

        /** What puts that back and all else a reading of the body leaves behind. */
        Runnable markTheBody();

        /** Begins reading a function, and answers what ends that: it takes back what the reading
         *  said of the functions bound in the body, and answers what says it again. */
        Supplier<Runnable> readApart();

        /** The sums a case may be taken as where it does not stand as what it is. */
        EnclosingSums enclosing();
    }

    /** One function an application is given. */
    interface Given {
        /** What the callee declares it as. */
        Type.FnOf declared();

        /** Its type, where it has one whatever it is given to, and null where it does not. */
        Type own();

        /** Its type read as taking what {@code takes} says, or null where it is not read here or
         *  does not read at that. Something it takes is still open only where nothing any of the
         *  functions says settles it. */
        Type readAt(Type.FnOf takes);

        /** What {@link #readAt} would answer, it being left as it was last read. */
        Type triedAt(Type.FnOf takes);

        /** What it says it takes at each of its parameters, where nothing beside it does: one entry
         *  for each function it may turn out to be, null at a position one says nothing of. What a
         *  declaration it names takes is said always. A lambda declares nothing, and what its body
         *  reads is said only where that is {@code contested}, another function saying something of
         *  what it takes too. */
        List<List<Type>> saysItTakes(boolean contested);
    }

    /** One parameter of one of the functions. */
    private record Position(int function, int parameter) {}

    /** Whether a function declared as this answers a variable it is given, so that what it answers
     *  is a value it is given next. */
    static boolean accumulates(Type.FnOf declared) {
        return declared.result() instanceof Type.MetaVar variable
                && declared.params().stream().anyMatch(p -> Type.mentions(p, variable::equals));
    }

    /**
     * Reads {@code given} and decides by them, answering how what each says goes with the rest.
     * Stops at a round that does not go together.
     *
     * <p>The position the application stands in names every variable they are declared with, where
     * each of them holds at what that has it be. Where one does not, that position names none of
     * them, and what the application answers is held to it as any value is.
     */
    static List<Fit> decideBy(List<? extends Given> given, Decisions decisions) {
        if (given.isEmpty()) {
            return List.of();
        }
        Set<Type> variables = new LinkedHashSet<>();
        given.forEach(each -> variables.addAll(variablesIn(each.declared(), _ -> true)));
        Runnable unnamed = decisions.mark();
        boolean moved = false;
        for (Type variable : variables) {
            moved |= decisions.name(variable);
        }
        FunctionsGiven deciding = new FunctionsGiven(given, decisions);
        List<Fit> fits = deciding.decide();
        if (moved && !deciding.holds()) {
            unnamed.run();
            decisions.nameNothing();
            deciding = new FunctionsGiven(given, decisions);
            fits = deciding.decide();
        }
        deciding.said.values().forEach(Runnable::run);
        return fits;
    }

    /** Whether one declared as one of {@code declared} accumulates {@code variable}. */
    static boolean grown(List<Type.FnOf> declared, Type variable) {
        return declared.stream().anyMatch(each -> accumulates(each)
                && each.result().equals(variable));
    }

    /** Whether each function reads at what is decided, and is what it is declared as there. */
    private boolean holds() {
        for (int i = 0; i < given.size(); i++) {
            Type.FnOf declared = given.get(i).declared();
            Type is = given.get(i).own();
            if (is == null && decisions.at(declared) instanceof Type.FnOf takes
                    && readTaking.get(i) instanceof Type.FnOf last
                    && (last.params().equals(takes.params())
                            || takes.params().equals(takingNothing.get(i)))) {
                is = readAs.get(i);
            }
            if (is == null || !decisions.holds(declared, is)) {
                return false;
            }
        }
        return true;
    }

    private List<Fit> decide() {
        Round round = new Round();
        for (int i = 0; i < given.size(); i++) {
            Type own = given.get(i).own();
            if (own == null) {
                unread.add(i);
            } else if (!(own instanceof Type.FnOf)) {
                round.says(i, given.get(i).declared(), own);
            } else if (Type.ofOneShape(given.get(i).declared(), own)) {
                untold.add(i);
                round.answers(i, own);
            }
        }
        while (true) {
            readWhatIsSettled(round);
            if (round.isEmpty() && growWhatIsStuck()) {
                continue;
            }
            if (round.isEmpty()) {
                ask(round, answeredByOneUnread());
            }
            if (round.isEmpty()) {
                ask(round, Set.of());
            }
            if (round.isEmpty()) {
                readTheRest(round);
            }
            if (round.isEmpty() && growWhatIsStuck()) {
                continue;
            }
            if (round.isEmpty() || !round.decide()) {
                return List.of(fits);
            }
            round = new Round();
        }
    }

    /** Reads every function whose parameters are settled, and has not been read taking those. */
    private void readWhatIsSettled(Round round) {
        for (int i = 0; i < given.size(); i++) {
            Type.FnOf takes = settledParameters(i);
            if (takes != null) {
                read(round, i, takes);
            }
        }
        for (int i : List.copyOf(untold)) {
            if (settledParameters(i) != null) {
                untold.remove(i);
                List<Type> takes = ((Type.FnOf) given.get(i).own()).params();
                for (int p = 0; p < takes.size(); p++) {
                    round.takes(i, p, takes.get(p));
                }
            }
        }
    }

    /** Has what an accumulating function did not read at, where that is a case, be a sum the case may
     *  be taken as, and answers whether a variable moved. */
    private boolean growWhatIsStuck() {
        Set<Type> variables = new LinkedHashSet<>();
        stuck.forEach(i -> variables.add(given.get(i).declared().result()));
        boolean moved = false;
        for (Type variable : variables) {
            Type at = decisions.at(variable);
            Type sum = sumOf(variable, decisions.enclosing().of(at));
            if (sum != null) {
                decisions.grow(variable, List.of(sum), _ -> null);
                moved |= !at.equals(decisions.at(variable));
            }
        }
        return moved;
    }

    /** Which of {@code sums} {@code variable} is, or null where nothing says: the narrowest that
     *  every function taking it reads at and those accumulating it answer a value of, and where they
     *  answer more than each, the narrowest they read at. Where there is one, there is nothing to
     *  tell apart. */
    private Type sumOf(Type variable, List<Type> sums) {
        if (sums.size() < 2) {
            return sums.isEmpty() ? null : sums.getFirst();
        }
        List<Type> reads = new ArrayList<>();
        List<Type> answers = new ArrayList<>();
        for (Type sum : sums) {
            Runnable untried = decisions.markTheBody();
            boolean read = true;
            boolean answered = true;
            for (int i = 0; read && i < given.size(); i++) {
                Type.FnOf declared = given.get(i).declared();
                if (declared.params().stream().noneMatch(p -> Type.mentions(p, variable::equals))) {
                    continue;
                }
                Type.FnOf takes = (Type.FnOf) decisions.at(written(declared, variable, sum));
                Type own = given.get(i).own();
                if (own == null) {
                    own = given.get(i).triedAt(takes);
                } else if (!(own instanceof Type.FnOf has) || !decisions.holds(
                        Type.fn(takes.params(), has.result()), has)) {
                    own = null;
                }
                read = own instanceof Type.FnOf;
                answered &= own instanceof Type.FnOf is && (!declared.result().equals(variable)
                        || decisions.enclosing().takes(sum, is.result()));
            }
            untried.run();
            if (read) {
                reads.add(sum);
                if (answered) {
                    answers.add(sum);
                }
            }
        }
        return decisions.enclosing().narrowest(answers.isEmpty() ? reads : answers);
    }

    /** {@code type} with {@code as} written for {@code variable}. */
    private static Type written(Type type, Type variable, Type as) {
        return type.equals(variable) ? as
                : Type.mapChildren(type, child -> written(child, variable, as));
    }

    /** Reads every function left, something of what it takes being open: it may answer the same
     *  whatever that is, or read only where that is nothing, as it is where nothing says it. */
    private void readTheRest(Round round) {
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < given.size(); i++) {
            Type.FnOf takes = (Type.FnOf) decisions.at(given.get(i).declared());
            if (!takes.params().equals(takingNothing.get(i))) {
                read(round, i, takes);
                if (given.get(i).own() == null && readAs.get(i) == null) {
                    left.add(i);
                }
            }
        }
        for (int i : round.isEmpty() ? left : List.<Integer>of()) {
            Type.FnOf declared = given.get(i).declared();
            takingNothing.put(i, ((Type.FnOf) decisions.at(declared)).params());
            read(round, i, (Type.FnOf) decisions.settled(declared));
        }
    }

    /**
     * Reads the {@code i}th taking what {@code takes} says, where it has no type of its own and was
     * not read taking that last. What a variable is moves as functions are read, and what one read
     * before that answered is of what the variable was.
     *
     * <p>A variable moves up a type of one shape finitely often. What has no end is a function
     * answering what it is given inside something more, each reading leaving open what the next fills
     * in, so one told something deeper that is still open is not read at that.
     */
    private void read(Round round, int i, Type.FnOf takes) {
        if (given.get(i).own() != null) {
            return;
        }
        Type.FnOf before = readTaking.get(i);
        if (before != null && (takes.params().equals(before.params())
                || (depth(takes) > depth(before)
                        && !takes.params().stream().allMatch(Substitution::settled)))) {
            return;
        }
        readTaking.put(i, takes);
        unread.remove(i);
        stuck.remove(i);
        Type.FnOf declared = given.get(i).declared();
        Runnable unread = decisions.mark();
        Supplier<Runnable> apart = decisions.readApart();
        Type read = given.get(i).readAt(takes);
        said.put(i, apart.get());
        readAs.put(i, read);
        if (read == null) {
            said.remove(i);
            unread.run();
            if (accumulates(declared)) {
                stuck.add(i);
            }
        } else if (Type.ofOneShape(declared, read)) {
            round.answers(i, read);
        }
    }

    /** How many types deep what {@code function} takes is. */
    private static int depth(Type.FnOf function) {
        return function.params().stream().mapToInt(FunctionsGiven::depthOf).max().orElse(0);
    }

    private static int depthOf(Type type) {
        int[] deepest = {0};
        Type.forEachChild(type, child -> deepest[0] = Math.max(deepest[0], depthOf(child)));
        return deepest[0] + 1;
    }

    /** What the {@code i}th is declared as, where all it takes is settled, and null otherwise. */
    private Type.FnOf settledParameters(int i) {
        return (decisions.at(given.get(i).declared()) instanceof Type.FnOf takes
                && takes.params().stream().allMatch(Substitution::settled)) ? takes : null;
    }

    /** The variables a function not read yet would answer. */
    private Set<Type> answeredByOneUnread() {
        Set<Type> answered = new HashSet<>();
        for (int i : unread) {
            answered.addAll(variablesIn(given.get(i).declared().result(), this::undecided));
        }
        return Collections.unmodifiableSet(answered);
    }

    private boolean undecided(Type variable) {
        return !Substitution.settled(decisions.at(variable));
    }

    /** Has each function say what it takes where that is not settled, and has not been asked, and
     *  says something of no variable in {@code leaving}. */
    private void ask(Round round, Set<Type> leaving) {
        Set<Integer> left = new LinkedHashSet<>(unread);
        left.addAll(untold);
        for (int i : left) {
            List<Type> params = given.get(i).declared().params();
            List<Integer> open = new ArrayList<>();
            for (int p = 0; p < params.size(); p++) {
                Set<Type> variables = variablesIn(params.get(p), this::undecided);
                if (!variables.isEmpty() && Collections.disjoint(variables, leaving)
                        && asked.add(new Position(i, p))) {
                    open.add(p);
                }
            }
            if (open.isEmpty()) {
                continue;
            }
            List<List<Type>> says = given.get(i).own() instanceof Type.FnOf own
                    ? List.of(own.params()) : given.get(i).saysItTakes(contested(i));
            for (List<Type> takes : says) {
                for (int p : open) {
                    if (takes.get(p) != null) {
                        round.takes(i, p, takes.get(p));
                    }
                }
            }
        }
    }

    /** Whether another function says something of a variable the {@code i}th does and nothing has
     *  settled. */
    private boolean contested(int i) {
        return contesting(given.stream().map(Given::declared).toList(), this::undecided)
                .contains(i);
    }

    /**
     * Which of {@code declared} say something of a variable {@code undecided} holds of that another
     * of them says something of too. What any other says is weighed against no function's.
     */
    static Set<Integer> contesting(List<Type.FnOf> declared, Predicate<Type> undecided) {
        if (declared.size() < 2) {
            return Set.of();
        }
        Set<Type> seen = new HashSet<>();
        Set<Type> contested = new HashSet<>();
        for (Type.FnOf each : declared) {
            for (Type variable : variablesIn(each, undecided)) {
                if (!seen.add(variable)) {
                    contested.add(variable);
                }
            }
        }
        Set<Integer> contesting = new LinkedHashSet<>();
        for (int i = 0; i < declared.size(); i++) {
            if (!variablesIn(declared.get(i), contested::contains).isEmpty()) {
                contesting.add(i);
            }
        }
        return Collections.unmodifiableSet(contesting);
    }

    static Set<Type> variablesIn(Type type, Predicate<Type> wanted) {
        Set<Type> variables = new HashSet<>();
        Type.mentions(type, t -> {
            if (t instanceof Type.MetaVar && wanted.test(t)) {
                variables.add(t);
            }
            return false;   // a collector, not a test: every position is visited
        });
        return Collections.unmodifiableSet(variables);
    }

    /** What one round read, before anything is decided by it. */
    private final class Round {
        private final List<Integer> of = new ArrayList<>();
        private final List<Type> declared = new ArrayList<>();
        private final List<Type> actual = new ArrayList<>();
        private final Map<Type, Map<Integer, Type>> accumulated = new LinkedHashMap<>();

        private boolean isEmpty() {
            return of.isEmpty() && accumulated.isEmpty();
        }

        private void says(int function, Type declares, Type is) {
            of.add(function);
            declared.add(declares);
            actual.add(is);
        }

        /** Says what the function {@code is} answers: what it takes is what it was told, or is said
         *  apart, and only this is its own. */
        private void answers(int function, Type is) {
            Type.FnOf declares = given.get(function).declared();
            Type result = ((Type.FnOf) is).result();
            if (accumulates(declares)) {
                accumulated.computeIfAbsent(declares.result(), _ -> new LinkedHashMap<>())
                        .put(function, result);
            } else {
                says(function, declares.result(), result);
            }
        }

        /** Says what a function takes at one parameter, written as functions, which is what puts it
         *  on the taking side. */
        private void takes(int function, int parameter, Type type) {
            says(function, Type.fn(List.of(given.get(function).declared().params().get(parameter)),
                    Type.BOOL), Type.fn(List.of(type), Type.BOOL));
        }

        /** Decides, writing each function's fit, and answers whether all of it goes together. */
        private boolean decide() {
            boolean together = write(of, decisions.decide(declared, actual));
            for (Map.Entry<Type, Map<Integer, Type>> each : accumulated.entrySet()) {
                together &= write(List.copyOf(each.getValue().keySet()),
                        decisions.grow(each.getKey(), List.copyOf(each.getValue().values()),
                                sums -> sumOf(each.getKey(), sums)));
            }
            return together;
        }

        private boolean write(List<Integer> functions, List<Fit> said) {
            boolean together = true;
            for (int i = 0; i < said.size(); i++) {
                if (said.get(i) instanceof Fit.Disagrees) {
                    together = false;
                    if (fits[functions.get(i)] instanceof Fit.Fits) {
                        fits[functions.get(i)] = said.get(i);
                    }
                }
            }
            return together;
        }
    }
}
