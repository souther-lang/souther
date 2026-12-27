package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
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
 */
final class FunctionsGiven {

    private final List<? extends Given> given;
    private final Decisions decisions;
    private final Fit[] fits;
    /** The ones whose answer waits on what they take. */
    private final Set<Integer> unread = new LinkedHashSet<>();
    /** The ones with a type of their own that have not been held to what is settled there. */
    private final Set<Integer> untold = new LinkedHashSet<>();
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
    }

    /** One function an application is given. */
    interface Given {
        /** What the callee declares it as. */
        Type.FnOf declared();

        /** Its type, where it has one whatever it is given to, and null where it does not. */
        Type own();

        /** Its type read as taking what {@code takes} says, or null where it is not read here.
         *  Something it takes is still open only where nothing any of the functions says settles
         *  it. */
        Type.FnOf readAt(Type.FnOf takes);

        /** What it says it takes at each of its parameters, where nothing beside it does: one entry
         *  for each function it may turn out to be, null at a position one says nothing of. */
        List<List<Type>> saysItTakes();
    }

    /** One parameter of one of the functions. */
    private record Position(int function, int parameter) {}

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
            } else if (own instanceof Type.FnOf is) {
                untold.add(i);
                round.says(i, given.get(i).declared().result(), is.result());
            } else {
                round.says(i, given.get(i).declared(), own);
            }
        }
        while (true) {
            readWhatIsSettled(round);
            if (round.isEmpty()) {
                ask(round, answeredByOneUnread());
            }
            if (round.isEmpty()) {
                ask(round, Set.of());
            }
            if (round.isEmpty()) {
                readTheRest(round);
            }
            if (round.isEmpty() || !round.decide()) {
                return List.of(fits);
            }
            round = new Round();
        }
    }

    /** Reads every function whose parameters are settled. */
    private void readWhatIsSettled(Round round) {
        for (int i : List.copyOf(unread)) {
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

    /** Reads every function left, of which nothing says what it takes: it may answer the same
     *  whatever that is. */
    private void readTheRest(Round round) {
        for (int i : List.copyOf(unread)) {
            if (decisions.at(given.get(i).declared()) instanceof Type.FnOf takes) {
                read(round, i, takes);
            }
        }
    }

    private void read(Round round, int i, Type.FnOf takes) {
        unread.remove(i);
        Type.FnOf read = given.get(i).readAt(takes);
        // What it takes is what it was told, and only what it answers is its own.
        if (read != null) {
            round.says(i, given.get(i).declared().result(), read.result());
        }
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

        private boolean isEmpty() {
            return of.isEmpty();
        }

        private void says(int function, Type declares, Type is) {
            of.add(function);
            declared.add(declares);
            actual.add(is);
        }

        /** Says what a function takes at one parameter, written as functions, which is what puts it
         *  on the taking side. */
        private void takes(int function, int parameter, Type type) {
            says(function, Type.fn(List.of(given.get(function).declared().params().get(parameter)),
                    Type.BOOL), Type.fn(List.of(type), Type.BOOL));
        }

        /** Decides, writing each function's fit, and answers whether all of it goes together. */
        private boolean decide() {
            boolean together = true;
            List<Fit> said = decisions.decide(declared, actual);
            for (int i = 0; i < said.size(); i++) {
                if (said.get(i) instanceof Fit.Disagrees) {
                    together = false;
                    if (fits[of.get(i)] instanceof Fit.Fits) {
                        fits[of.get(i)] = said.get(i);
                    }
                }
            }
            return together;
        }
    }
}
