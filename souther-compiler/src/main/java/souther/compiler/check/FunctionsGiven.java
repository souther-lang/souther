package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Arrays;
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
 * decides by all of them together. Which round one is read in follows from what it is declared to
 * take and what is settled, and never from where it is written.
 */
final class FunctionsGiven {

    private FunctionsGiven() {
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

        /** Its type read as taking what {@code takes} says, or null where it is not read here. */
        Type.FnOf readAt(Type.FnOf takes);

        /** What it says it takes at each of its parameters, where nothing beside it does: one entry
         *  for each function it may turn out to be, null at a position one says nothing of. */
        List<List<Type>> saysItTakes();
    }

    /**
     * Reads {@code given} and decides by them, answering how what each says goes with the rest.
     * Stops at a round that does not go together.
     */
    static List<Fit> decideBy(List<? extends Given> given, Decisions decisions) {
        Fit[] fits = new Fit[given.size()];
        Arrays.fill(fits, Fit.FITS);
        Set<Integer> waiting = new LinkedHashSet<>();
        Round round = new Round();
        for (int i = 0; i < given.size(); i++) {
            if (given.get(i).own() == null) {
                waiting.add(i);
            } else {
                round.says(i, given.get(i).declared(), given.get(i).own());
            }
        }
        Set<Integer> asked = new HashSet<>();
        while (true) {
            for (int i : List.copyOf(waiting)) {
                Given function = given.get(i);
                if (decisions.at(function.declared()) instanceof Type.FnOf takes
                        && takes.params().stream().allMatch(Elaborator::settled)) {
                    waiting.remove(i);
                    Type.FnOf read = function.readAt(takes);
                    // What it takes is what it was told, and only what it answers is its own.
                    if (read != null) {
                        round.says(i, function.declared().result(), read.result());
                    }
                }
            }
            if (round.isEmpty()) {
                for (int i : waiting) {
                    if (asked.add(i)) {
                        round.takes(i, given.get(i));
                    }
                }
            }
            if (round.isEmpty()) {
                return List.of(fits);
            }
            if (!round.decide(decisions, fits)) {
                return List.of(fits);
            }
            round = new Round();
        }
    }

    /**
     * Whether two of {@code declared} say something of one variable {@code undecided} holds of. Where
     * no two do, what each says is not weighed against another function's.
     */
    static boolean contested(List<Type.FnOf> declared, Predicate<Type> undecided) {
        Set<Type> seen = new HashSet<>();
        for (Type.FnOf each : declared) {
            Set<Type> here = new HashSet<>();
            Type.mentions(each, t -> {
                if (t instanceof Type.Open && undecided.test(t)) {
                    here.add(t);
                }
                return false;   // a collector, not a test: every position is visited
            });
            for (Type variable : here) {
                if (!seen.add(variable)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** What one round read, before anything is decided by it. */
    private static final class Round {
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

        private void takes(int function, Given given) {
            List<Type> params = given.declared().params();
            for (List<Type> takes : given.saysItTakes()) {
                for (int i = 0; i < params.size(); i++) {
                    if (takes.get(i) != null) {
                        // Written as functions, which is what puts it on the taking side.
                        says(function, Type.fn(List.of(params.get(i)), Type.BOOL),
                                Type.fn(List.of(takes.get(i)), Type.BOOL));
                    }
                }
            }
        }

        /** Decides, writing each function's fit, and answers whether all of it goes together. */
        private boolean decide(Decisions decisions, Fit[] fits) {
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
