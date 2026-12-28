package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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
    /** The accumulating ones that by themselves did not read at what they were last told. */
    private final Set<Integer> stuck = new LinkedHashSet<>();
    /** What each accumulating one that anything is written of so is {@linkplain Given#notReadTaking
     *  written as not reading taking}. */
    private final Map<Integer, Set<List<Type>>> notReadTaking = new HashMap<>();
    /** Those of them that answered though by themselves they do not read there, a function bound in
     *  the body taking more than that elsewhere, or the body being read on past what it is refused
     *  for. Which sum the variable is does not follow from either, so it is chosen as if they had
     *  not answered. */
    private final Set<Integer> waiting = new LinkedHashSet<>();
    /** What the ones read taking nothing where that is open were declared to take then. */
    private final Map<Integer, List<Type>> takingNothing = new HashMap<>();
    private final Set<Position> asked = new HashSet<>();
    /** The ones that have answered. */
    private final Set<Integer> answered = new HashSet<>();
    /** Every variable they are declared with. */
    private final List<Type> variables;
    /** How the readings of them come to an end, where they do, or null where none answered again
     *  since one last said something for the first time. */
    private Fillings fillings;

    private FunctionsGiven(List<? extends Given> given, List<Type> variables, Decisions decisions) {
        this.given = given;
        this.variables = variables;
        this.decisions = decisions;
        this.fits = new Fit[given.size()];
        Arrays.fill(fits, Fit.FITS);
        for (int i = 0; i < given.size(); i++) {
            Set<List<Type>> not = given.get(i).notReadTaking();
            if (!not.isEmpty() && accumulates(given.get(i).declared())) {
                notReadTaking.put(i, not);
            }
        }
    }

    /** What an application has decided of its variables. */
    interface Decisions {
        /** {@code declared} with what is decided written into it. */
        Type at(Type declared);

        /** Decides by every one of {@code actual} together, answering how each goes with the rest.
         *  A variable in {@code grown} is one that functions given it answer
         *  ({@link WhatIsSaidOfAVariable#grow}), with what chooses among the sums that take all
         *  that is said of it. */
        List<Fit> decide(List<Type> declared, List<Type> actual,
                         Map<Type, Function<List<Type>, Type>> grown);

        /** Whether two variables were found to be one. */
        boolean isOne(Type one, Type other);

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

        /** Whether what a function reads as now may differ from what it does {@link #alone}. */
        boolean readsWithTheRest();

        /** What {@code reading} answers whatever the rest of the body has the functions bound in it
         *  take ({@link OneTypeForABinding#alone}). It decides nothing. */
        Type alone(Supplier<Type> reading);

        /** What {@code reading} answers where those functions take what the body was found to give
         *  them ({@link OneTypeForABinding#besideWhatWasSettled}). It decides nothing. */
        Type besideWhatWasSettled(Supplier<Type> reading);

        /** The sums a case may be taken as where it does not stand as what it is. */
        EnclosingSums enclosing();
    }

    /** One function an application is given. */
    interface Given {
        /** What the callee declares it as. */
        Type.FnOf declared();

        /** Its type, where it has one whatever it is given to, and null where it does not. */
        Type own();

        /** What the functions it may be are written as not reading taking
         *  ({@link Hir.FnType#notReadTaking}), whatever type of its own it has. */
        Set<List<Type>> notReadTaking();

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
        FunctionsGiven deciding = new FunctionsGiven(given, List.copyOf(variables), decisions);
        List<Fit> fits = deciding.decide();
        if (moved && !deciding.holds()) {
            unnamed.run();
            decisions.nameNothing();
            deciding = new FunctionsGiven(given, List.copyOf(variables), decisions);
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
            if (own != null && !(own instanceof Type.FnOf)) {
                round.says(i, given.get(i).declared(), own);
            } else if (waitsOnWhatItTakes(i)) {
                unread.add(i);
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
                answerWhatWaits(round);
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
            if (round.isEmpty()) {
                answerWhatWaits(round);
            }
            if (round.isEmpty() || !round.decide()) {
                return List.of(fits);
            }
            round = new Round();
        }
    }

    /** Whether what the {@code i}th answers is not known before what it takes is: it is of no type of
     *  its own, or of one that says more at a parameter than its body reads at everywhere. */
    private boolean waitsOnWhatItTakes(int i) {
        return given.get(i).own() == null || (notReadTaking.containsKey(i)
                && Type.ofOneShape(given.get(i).declared(), given.get(i).own()));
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
                decisions.decide(List.of(variable), List.of(sum), Map.of(variable, _ -> null));
                moved |= !at.equals(decisions.at(variable));
            }
        }
        return moved;
    }

    /**
     * Which of {@code sums} {@code variable} is, or null where nothing says: the narrowest that
     * every function taking it reads at and those accumulating it answer a value of, and where they
     * answer more than each, the narrowest they read at. Where there is one, there is nothing to
     * tell apart.
     *
     * <p>A sum is tried because it is declared, which says nothing of the variable. What the
     * functions answer at it does, and where that and what the variable is so far come to the sum
     * itself, the program names it. Of several with the same cases, one the program names is taken
     * over one that was only tried.
     *
     * <p>Which sums there are to choose from is what the functions say by themselves, whatever else
     * the functions their bodies use are given. Told so, one answering what it takes names every
     * sum it is tried at. Where that leaves several of the same cases, what those other functions
     * were settled as is what the program says more of it, and the functions are asked beside that.
     */
    private Type sumOf(Type variable, List<Type> sums) {
        if (sums.size() < 2) {
            return sums.isEmpty() ? null : sums.getFirst();
        }
        List<Type> reads = new ArrayList<>();
        List<Type> answers = new ArrayList<>();
        Set<Type> named = new HashSet<>();
        for (Type sum : sums) {
            Tried tried = tryingAt(variable, sum, decisions::alone);
            if (tried.reads()) {
                reads.add(sum);
            }
            if (tried.answers()) {
                answers.add(sum);
            }
            if (tried.names()) {
                named.add(sum);
            }
        }
        List<Type> among = answers.isEmpty() ? reads : answers;
        Type alone = decisions.enclosing().narrowest(among, named);
        if (alone == null || among.contains(alone)) {
            return alone;
        }
        // Several of the same cases, which are neither by themselves.
        Set<Type> settled = among.stream()
                .filter(sum -> decisions.enclosing().takes(alone, sum)
                        && tryingAt(variable, sum, decisions::besideWhatWasSettled).names())
                .collect(Collectors.toSet());
        return settled.isEmpty() ? alone : decisions.enclosing().narrowest(among, settled);
    }

    /** What trying a variable as a sum came to: whether every function taking it {@code reads}
     *  there, whether each accumulating it {@code answers} a value of it, and whether what they
     *  answer {@code names} it. */
    private record Tried(boolean reads, boolean answers, boolean names) {}

    /** Tries {@code variable} as {@code sum}, each function of no type of its own being read
     *  {@code by}. */
    private Tried tryingAt(Type variable, Type sum, Function<Supplier<Type>, Type> by) {
        Runnable untried = decisions.markTheBody();
        try {
            boolean answers = true;
            List<Type> said = new ArrayList<>(List.of(decisions.at(variable)));
            for (int i = 0; i < given.size(); i++) {
                Type.FnOf declared = given.get(i).declared();
                if (declared.params().stream().noneMatch(p ->
                        Type.mentions(p, each -> decisions.isOne(each, variable)))) {
                    continue;
                }
                if (!(at(i, trying(declared, variable, sum), by) instanceof Type.FnOf is)) {
                    return new Tried(false, false, false);
                }
                if (decisions.isOne(declared.result(), variable)) {
                    answers &= decisions.enclosing().takes(sum, is.result());
                    said.add(is.result());
                }
            }
            return new Tried(true, answers,
                    answers && sum.equals(decisions.enclosing().together(said)));
        } finally {
            untried.run();
        }
    }

    /** The type the {@code i}th is taking {@code takes}, or null where it does not read there. */
    private Type at(int i, Type.FnOf takes, Function<Supplier<Type>, Type> by) {
        Given each = given.get(i);
        Type own = each.own();
        if (own == null) {
            return by.apply(() -> each.triedAt(takes));
        }
        return (own instanceof Type.FnOf has && !writtenAsNotReading(i, takes)
                && decisions.holds(Type.fn(takes.params(), has.result()), has)) ? own : null;
    }

    /** What one {@code declared} so is read as to try {@code variable} being {@code sum}: taking that.
     *  Where it answers the variable, what it answers is left open: told the sum, it would answer
     *  what was tried and not what its body does. */
    private Type.FnOf trying(Type.FnOf declared, Type variable, Type sum) {
        List<Type> takes = declared.params().stream()
                .map(each -> decisions.at(written(each, variable, sum))).toList();
        return new Type.FnOf(takes, Type.mentions(declared.result(),
                each -> decisions.isOne(each, variable)) ? declared.result()
                : decisions.at(declared.result()));
    }

    /** {@code type} with {@code as} written for {@code variable} and for each that is one with it. */
    private Type written(Type type, Type variable, Type as) {
        return decisions.isOne(type, variable) ? as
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
     * Reads the {@code i}th taking what {@code takes} says, where it
     * {@linkplain #waitsOnWhatItTakes waits on that} and was not read taking that last. What a variable is moves as functions are read, and what one read
     * before that answered is of what the variable was.
     *
     * <p>There is an end to that ({@link Fillings}).
     */
    private void read(Round round, int i, Type.FnOf takes) {
        if (!waitsOnWhatItTakes(i) || (readTaking.get(i) instanceof Type.FnOf before
                && takes.params().equals(before.params()))) {
            return;
        }
        readTaking.put(i, takes);
        unread.remove(i);
        stuck.remove(i);
        waiting.remove(i);
        Type.FnOf declared = given.get(i).declared();
        Type own = given.get(i).own();
        // Read with the rest of the body, it may read there, or not, for what that has it take.
        boolean withTheRest = own == null && accumulates(declared) && decisions.readsWithTheRest();
        boolean readsAlone = withTheRest
                ? decisions.alone(() -> given.get(i).triedAt(takes)) != null
                : !writtenAsNotReading(i, takes);
        Runnable unread = decisions.mark();
        Supplier<Runnable> apart = decisions.readApart();
        Type read = own != null ? own : given.get(i).readAt(takes);
        boolean grows = accumulates(declared)
                && (!readsAlone || (read == null && !withTheRest));
        said.put(i, apart.get());
        readAs.put(i, read);
        if (grows) {
            stuck.add(i);
        }
        if (read == null) {
            said.remove(i);
            unread.run();
        } else if (Type.ofOneShape(declared, read)) {
            if (grows) {
                waiting.add(i);
            } else {
                round.answers(i, read);
            }
        }
    }

    private boolean writtenAsNotReading(int i, Type.FnOf takes) {
        return notReadTaking.getOrDefault(i, Set.of()).contains(takes.params());
    }

    /** Has each accumulating function that reads at what it was last told only for taking more
     *  elsewhere answer at that, there being no sum the variable may be instead. */
    private void answerWhatWaits(Round round) {
        for (int i : waiting) {
            stuck.remove(i);
            round.answers(i, readAs.get(i));
        }
        waiting.clear();
    }

    /** What each variable is, what is open being {@link Type#NOTHING}. */
    private List<Type> variablesNow() {
        return variables.stream().map(decisions::settled).toList();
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
        private final Map<Type, Function<List<Type>, Type>> grown = new HashMap<>();
        /** Whether all of it is said by functions that answered in a round before. */
        private boolean again = true;

        private boolean isEmpty() {
            return of.isEmpty();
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
            if (accumulates(declares)) {
                grown.put(declares.result(), sums -> sumOf(declares.result(), sums));
            }
            again &= !answered.add(function);
            says(function, declares.result(), ((Type.FnOf) is).result());
        }

        /** Says what a function takes at one parameter, written as functions, which is what puts it
         *  on the taking side. Each says it once. */
        private void takes(int function, int parameter, Type type) {
            again = false;
            says(function, Type.fn(List.of(given.get(function).declared().params().get(parameter)),
                    Type.BOOL), Type.fn(List.of(type), Type.BOOL));
        }

        /** Decides, writing each function's fit, and answers whether all of it goes together. What
         *  functions say again without end is not gone by, and one that has it go on is written as
         *  going with nothing. */
        private boolean decide() {
            if (!again) {
                fillings = null;
                return together(decisions.decide(declared, actual, grown));
            }
            Fillings so = fillings == null ? Fillings.since(variablesNow()) : fillings;
            List<Type> before = declared.stream().map(decisions::settled).toList();
            Runnable undecided = decisions.mark();
            List<Fit> said = decisions.decide(declared, actual, grown);
            List<Type> now = variablesNow();
            if (!so.haveNoEnd(now)) {
                fillings = so.and(now);
                return together(said);
            }
            int goesOn = IntStream.range(0, declared.size()).filter(i -> Fillings.fills(
                    before.get(i), decisions.settled(declared.get(i)))).findFirst().orElse(0);
            undecided.run();
            fits[of.get(goesOn)] = new Fit.Disagrees(before.get(goesOn), actual.get(goesOn));
            return false;
        }

        /** Whether all that was {@code said} goes together, writing for each function where it does
         *  not. */
        private boolean together(List<Fit> said) {
            boolean together = true;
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
