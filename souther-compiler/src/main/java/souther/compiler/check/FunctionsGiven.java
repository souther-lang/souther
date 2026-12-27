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
import java.util.function.Predicate;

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
    /** The accumulating ones that did not read at what they were last told. */
    private final Set<Integer> stuck = new LinkedHashSet<>();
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
         *  ({@link WhatIsSaidOfAVariable#grow}), answering how each goes with the rest. */
        List<Fit> grow(Type variable, List<Type> answers);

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

        /** What it says it takes at each of its parameters, where nothing beside it does: one entry
         *  for each function it may turn out to be, null at a position one says nothing of. */
        List<List<Type>> saysItTakes();
    }

    /** One parameter of one of the functions. */
    private record Position(int function, int parameter) {}

    /** Whether a function declared as this answers a variable it is given, so that what it answers
     *  is a value it is given next. */
    static boolean accumulates(Type.FnOf declared) {
        return declared.result() instanceof Type.Open variable
                && declared.params().stream().anyMatch(p -> Type.mentions(p, variable::equals));
    }

    /**
     * Reads {@code given} and decides by them, answering how what each says goes with the rest.
     * Stops at a round that does not go together.
     */
    static List<Fit> decideBy(List<? extends Given> given, Decisions decisions) {
        return given.isEmpty() ? List.of() : new FunctionsGiven(given, decisions).decide();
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
        boolean moved = false;
        for (int i : List.copyOf(stuck)) {
            Type variable = given.get(i).declared().result();
            Type at = decisions.at(variable);
            Type sum = sumReadAt(i, variable, decisions.enclosing().of(at));
            if (sum != null) {
                decisions.grow(variable, List.of(sum));
                moved |= !at.equals(decisions.at(variable));
            }
        }
        return moved;
    }

    /** Which of {@code sums} what the {@code i}th accumulates is, or null where nothing says: the
     *  narrowest it reads at and answers a value of, and where it answers more than each, the
     *  narrowest it reads at. Where there is one, there is nothing to tell apart. */
    private Type sumReadAt(int i, Type variable, List<Type> sums) {
        if (sums.size() < 2) {
            return sums.isEmpty() ? null : sums.getFirst();
        }
        List<Type> reads = new ArrayList<>();
        List<Type> answers = new ArrayList<>();
        for (Type sum : sums) {
            Type.FnOf takes = (Type.FnOf) decisions.at(
                    written(given.get(i).declared(), variable, sum));
            if (given.get(i).readAt(takes) instanceof Type.FnOf is) {
                reads.add(sum);
                if (decisions.enclosing().takes(sum, is.result())) {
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
     *  whatever that is. */
    private void readTheRest(Round round) {
        for (int i = 0; i < given.size(); i++) {
            if (decisions.at(given.get(i).declared()) instanceof Type.FnOf takes) {
                read(round, i, takes);
            }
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
                        && !takes.params().stream().allMatch(Elaborator::settled)))) {
            return;
        }
        readTaking.put(i, takes);
        unread.remove(i);
        stuck.remove(i);
        Type.FnOf declared = given.get(i).declared();
        Type read = given.get(i).readAt(takes);
        if (read == null) {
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
                && takes.params().stream().allMatch(Elaborator::settled)) ? takes : null;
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
        return !Elaborator.settled(decisions.at(variable));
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
                    ? List.of(own.params()) : given.get(i).saysItTakes();
            for (List<Type> takes : says) {
                for (int p : open) {
                    if (takes.get(p) != null) {
                        round.takes(i, p, takes.get(p));
                    }
                }
            }
        }
    }

    /**
     * Which of {@code declared} have something to say of what the values did not settle: one taking a
     * variable {@code leftOpen} holds of, which it does not answer, and one that says something of a
     * variable {@code undecided} holds of that another of them says something of too. What any other
     * says is weighed against nothing.
     */
    static Set<Integer> deciding(List<Type.FnOf> declared, Predicate<Type> undecided,
                                 Predicate<Type> leftOpen) {
        Set<Type> seen = new HashSet<>();
        Set<Type> contested = new HashSet<>();
        for (Type.FnOf each : declared) {
            for (Type variable : variablesIn(each, undecided)) {
                if (!seen.add(variable)) {
                    contested.add(variable);
                }
            }
        }
        Set<Integer> deciding = new LinkedHashSet<>();
        for (int i = 0; i < declared.size(); i++) {
            if (!variablesIn(declared.get(i), contested::contains).isEmpty()
                    || takesWithoutAnswering(declared.get(i), leftOpen)) {
                deciding.add(i);
            }
        }
        return Collections.unmodifiableSet(deciding);
    }

    private static boolean takesWithoutAnswering(Type.FnOf declared, Predicate<Type> wanted) {
        Set<Type> answered = variablesIn(declared.result(), wanted);
        return declared.params().stream()
                .anyMatch(p -> !answered.containsAll(variablesIn(p, wanted)));
    }

    private static Set<Type> variablesIn(Type type, Predicate<Type> wanted) {
        Set<Type> variables = new HashSet<>();
        Type.mentions(type, t -> {
            if (t instanceof Type.Open && wanted.test(t)) {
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
                        decisions.grow(each.getKey(), List.copyOf(each.getValue().values())));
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
