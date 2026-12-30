package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.ast.StructuralCost;
import souther.compiler.check.SaidOrGiven.Said;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The type of each binding that holds a function (spec §a-function-binding-has-one-type), over the
 * readings of one body.
 *
 * <p>A type written on the binding says it, and where it holds a name, that name's declaration does:
 * every use is read against those. What is left is a lambda nothing says the type of, which takes
 * what its uses give it. A reading of the body says here what each use gives, and is told what the
 * function was settled to take by the readings before it ({@link #given}). What all the uses gave is
 * weighed together once every one is met, and where that has a function take another type, the body
 * is read again ({@link #toReadAgain}). So what a use answers is what the function answers, not
 * what a copy of it would have at that use alone, and which use is written first says nothing.
 */
final class OneTypeForABinding {

    private final DeclarationKinds kinds;
    private final SumCases sums;
    /** What the readings before this one say each function takes, which it takes at least. It stays
     *  as it is until a reading has met every use, and holds no fewer cases then. */
    private final Map<BindingId, List<Type>> settled = new LinkedHashMap<>();
    /** The parameters that nothing they were given takes the rest of what they were. Each is read as
     *  taking all of it, for what that has its function answer, and is of no type until a use gives
     *  it one. */
    private final Set<Parameter> ofNoType = new HashSet<>();
    /** Those that came to be of a type after that, and which. */
    private final Set<Map.Entry<Parameter, Type>> cameToOne = new HashSet<>();
    /** Those taking functions that are {@linkplain #settledByWhatAllAreOf of what all of them are}. */
    private final Set<Parameter> ofWhatAllAre = new HashSet<>();
    /** What the body came to be read at so far, where some function takes functions. */
    private final Set<ReadAt> readAt = new HashSet<>();
    /** What was {@linkplain #comeTo asked} of types together, which is the same each time. */
    private final Map<List<Type>, Optional<Type>> comeTo = new HashMap<>();
    /** What the uses in this reading gave each parameter met, in the order they were met. */
    private final Map<Parameter, Set<Type>> gave = new LinkedHashMap<>();
    /** The parameters that took the cases of a sum under its name until a use gave them under
     *  another, and those of them this was {@linkplain #settledByAnotherName acted on} for. */
    private final Set<Parameter> lost = new HashSet<>();
    private final Set<Parameter> foundLost = new HashSet<>();
    /** Whether every function was settled under no name since the last of those was. */
    private boolean noneLeftOver;
    /** What was {@linkplain #settledByAnotherName settled again}, and by which readings. */
    private final Set<Again> settledAgain = new HashSet<>();
    /** The two names of one sum that each parameter was found to be given. */
    private final Set<Named> namedApart = new HashSet<>();
    /** What this reading gave each function, in the order the uses were met. Where one is bound is
     *  held under its binding, so that one read more than once is what it came to. */
    private final Map<Object, Use> uses = new LinkedHashMap<>();
    /** The binding of the function a name of a name is. */
    private final Map<BindingId, BindingId> named = new HashMap<>();
    /** How each function standing as a value answers, by the binding holding it. */
    private final Map<BindingId, Standing> standing = new LinkedHashMap<>();
    /** The type of each function that what it names says the type of. */
    private final Map<BindingId, Hir.FnType> ofItsOwn = new LinkedHashMap<>();
    /** What each parameter something was said of was last known as by the end of a reading, in the
     *  order they came to be known. */
    private final Map<Parameter, Type> came = new LinkedHashMap<>();
    /** How the readings of the body come to an end, where they do, by what those parameters are. */
    private Fillings fillings = Fillings.since(List.of());
    /** The parts of the body this reading went on past, refused, in the order it did. */
    private final List<Refusal> refusals = new ArrayList<>();
    /** When this reading last came to each expression it went on to, counted in {@link #comings}. */
    private final Map<Hir.Expr, Integer> cameTo = new IdentityHashMap<>();
    private int comings;
    /** The type each of those was last found to be of. */
    private final Map<Hir.Expr, Type> cameToBe = new IdentityHashMap<>();
    /** The names bound over a part this reading went on to with nothing saying their type, in the
     *  order it did. */
    private final Set<BindingId> unsaid = new LinkedHashSet<>();
    /** The function having no one type over its uses that the body is refused for, or null. */
    private BindingId refusedFor;
    private boolean anyLambda;
    private boolean goingOn;
    private boolean leftToReaders;
    /** What a part of the body is read beside. */
    private enum Beside {
        /** The rest of the body: the functions it uses take what was settled, and are given here
         *  what it gives them. */
        THE_REST,
        /** What was settled, giving them nothing ({@link #besideWhatWasSettled}). */
        WHAT_WAS_SETTLED,
        /** Nothing ({@link #alone}). */
        NOTHING
    }

    private Beside beside = Beside.THE_REST;
    /** The places whose type the bodies being read are to answer, the outermost first. */
    private final Deque<Stated> stated = new ArrayDeque<>();
    /** How many expressions the one being read stands in, a function's body standing in what has it
     *  read. */
    private int deep;
    /** As far from where a function is bound as reading it there would save nothing worth reading the
     *  body anew for. Functions bound each in the body of the one before are used that near. */
    private static final int NEXT_TO_WHERE_IT_IS_BOUND = 8;
    /** What each function was asked for too deep to be read there ({@link #read(Standing, At)}). */
    private final Map<BindingId, Set<Asked>> toReadWhereBound = new HashMap<>();
    /** The last function asked for so, or null where none was. */
    private Wanted wanted;
    /** What this reading of the body wrote over in what is above. */
    private final WrittenOver writtenOver = new WrittenOver();
    /** What this reading of the body said here, in the order it did, each as what says it again. */
    private final List<Runnable> said = new ArrayList<>();
    private boolean sayingAgain;
    private ApplicationsRead applications = new ApplicationsRead(this);
    private ApplicationsRead applicationsAlone = new ApplicationsRead(this);
    private ApplicationsRead applicationsBesideSettled = new ApplicationsRead(this);
    private final FunctionsReadInTheirScope readInTheirScope = new FunctionsReadInTheirScope();
    private final PartsOfABody parts = new PartsOfABody(this, writtenOver);
    /** The parameters that took more by the end of the last reading, where that is all there was to
     *  weigh, or none where the name of a sum is in question then or some parameter ever lost one. */
    private Set<Parameter> tookMore = Set.of();
    /** Whether the body was read again already for what its functions take. */
    private boolean settlesInTurn;
    /** What the rounds that read the body in parts settle, or null outside them. */
    private SettledInRounds settledInRounds;

    OneTypeForABinding(DeclarationKinds kinds, SumCases sums) {
        this.kinds = kinds;
        this.sums = sums;
    }

    /** Which functions the body binds are read where they are in scope, the same in every reading
     *  of it. */
    FunctionsReadInTheirScope readInTheirScope() {
        return readInTheirScope;
    }

    /** The parts this reading of the body came to. */
    PartsOfABody parts() {
        return parts;
    }

    /** Whether what is read now is read for what the uses in the whole body give, and stops at what
     *  it is refused for. */
    boolean readsTheWholeForItsUses() {
        return beside == Beside.THE_REST && !goingOn;
    }

    record Parameter(BindingId function, int position) {}

    private record Named(Parameter parameter, Type least, Type given) {}

    /** All that what a reading comes to is by: what the functions take, which of it is of no type,
     *  and how much was found of each thing that is acted on once. */
    private record ReadAt(Map<BindingId, List<Type>> settled, Set<Parameter> ofNoType,
                          List<Integer> once, boolean goingOn) {}

    /** {@code parameter} settled again by a reading of the whole body, or by one going on past what
     *  that is refused for. */
    private record Again(Parameter parameter, boolean goingOn) {}

    /** The part {@code at} of a body {@code refused}, and how many names were {@link #unsaid} by
     *  then. Those bound in it are so for its being refused, and are not why. {@code read} is
     *  what each part of {@code at} read by then came to, held by identity. */
    private record Refusal(Hir.Expr at, CompileException refused, int unsaid,
                           Map<Hir.Expr, Type> read) {}

    /** What a function answers is to be of type {@code wanted} at {@code at}. */
    private record Stated(Type wanted, SourcePos at) {}

    /** A use of what {@code function} binds, giving it {@code given}, which is said at {@code at}.
     *  Where it is {@code read}, that is what the function was read as taking there. */
    private record Use(BindingId function, String name, List<Type> given, boolean read,
                       SourcePos at) {}

    /** The function {@code li} binds, standing as a value read taking {@code takes}: what
     *  {@code reader} answers its body comes to at given parameter types and expected to answer a
     *  type, or null where nothing says one, each read once, and the same read {@link #alone} and
     *  {@linkplain #besideWhatWasSettled beside what was settled}. It is bound as {@code deep} as
     *  that. */
    private record Standing(Hir.LetIn li, int deep, List<Type> takes,
                            BiFunction<List<Type>, Type, Type> reader,
                            Map<At, Answered> read, Map<List<Type>, Apart> alone,
                            Map<List<Type>, Apart> besideSettled) {
        boolean known() {
            return takes.stream().allMatch(OneTypeForABinding::known);
        }
    }

    /** What a body is read taking, what it is expected to answer or null where nothing says, and
     *  whether that goes on past what it is refused for. */
    private record At(List<Type> takes, Type answers, boolean goingOn) {}

    /** What the body of a function is asked for: read {@code beside} that, {@code at} that, and with
     *  those places to be answered around it. */
    private record Asked(Beside beside, At at, List<Stated> stated) {}

    /** What {@code function} was {@code asked} for. */
    private record Wanted(Standing function, Asked asked) {}

    /** What a body answered where it was read, what says again all that reading it said here, and
     *  whether that is said here now. */
    private static final class Answered {
        private final Apart read;
        private final Runnable again;
        private Said saidIn;
        private boolean said;

        private Answered(Apart read, Runnable again) {
            this.read = read;
            this.again = again;
            saidIn = read.saidIn();
        }
    }

    /** What the body of {@code function} comes to taking {@code takes}. It is read at that once, and
     *  what reading it said here is said wherever it answers: a part of the body whose reading is
     *  dropped may be where it was read. */
    private Type answers(Standing function, List<Type> takes) {
        return answered(function, new At(takes, null, goingOn)).orThrow();
    }

    private Apart answered(Standing function, At at) {
        parts.asksTheBodyOf(function.li().binder().id());
        Answered answered = function.read().get(at);
        if (answered == null) {
            int before = said();
            Apart read = read(function, at);
            answered = new Answered(read, saidSince(before));
            function.read().put(at, answered);
            saidHere(answered);
        } else {
            says(answered);
        }
        return answered.read;
    }

    /**
     * What the body of {@code function} comes to there.
     *
     * <p>It is read where it is asked for, inside what uses it, while that is no deeper than a
     * definition may be. Deeper than that it is read where the function is bound, and what uses it
     * reads what it answered: functions that use one another are else read each inside the one
     * before, as deep as all of their bodies together.
     */
    private Apart read(Standing function, At at) {
        if (deep > StructuralCost.MAX && deep - function.deep() > NEXT_TO_WHERE_IT_IS_BOUND) {
            Asked asked = new Asked(beside, at, List.copyOf(stated));
            if (toReadWhereBound.computeIfAbsent(function.li().binder().id(),
                    _ -> new LinkedHashSet<>()).add(asked)) {
                wanted = new Wanted(function, asked);
                throw new ReadWhereItIsBound();
            }
        }
        Said saidIn = new Said();
        PartsOfABody.Place place = parts.opensOneHeld(saidIn);
        try {
            return new Apart(function.reader().apply(at.takes(), at.answers()), null, saidIn);
        } catch (CompileException | Unanswerable e) {
            return new Apart(null, e, saidIn);
        } finally {
            if (place != null) {
                place.close();
            }
        }
    }

    /**
     * Reads {@code function}, bound here, at all it was asked for where that was too deep to read
     * it.
     *
     * <p>Reading it may come to a function that is too deep in it in turn. One bound before it is in
     * scope here, so it is read here first, and only what came to it is read again: read anew from
     * the start of the body for each, functions that use one another would have the whole of it read
     * as often as there are of them.
     */
    private void readsWhatWasAskedOf(Standing function) {
        Deque<Wanted> toRead = new ArrayDeque<>();
        toReadWhereBound.getOrDefault(function.li().binder().id(), Set.of())
                .forEach(asked -> toRead.add(new Wanted(function, asked)));
        while (!toRead.isEmpty()) {
            try {
                readsHere(toRead.getFirst());
                toRead.removeFirst();
            } catch (ReadWhereItIsBound _) {
                // One bound inside what was being read is read there, that being read again.
                if (standing.get(wanted.function().li().binder().id()) == wanted.function()) {
                    toRead.addFirst(wanted);
                }
            }
        }
    }

    /** Reads a function for what it was asked. It is only read: what that says is said by what uses
     *  it. */
    private void readsHere(Wanted here) {
        Asked asked = here.asked();
        if (asked.at().goingOn() != (goingOn && asked.beside() == Beside.THE_REST)) {
            return;
        }
        Runnable unread = mark();
        List<Stated> statedHere = List.copyOf(stated);
        stated.clear();
        stated.addAll(asked.stated());
        try {
            switch (asked.beside()) {
                case THE_REST -> {
                    if (beside == Beside.THE_REST) {
                        answered(here.function(), asked.at());
                    }
                }
                case WHAT_WAS_SETTLED -> besideWhatWasSettled(
                        () -> readApart(here.function(), asked.at().takes()));
                case NOTHING -> alone(() -> readApart(here.function(), asked.at().takes()));
            }
        } finally {
            unread.run();
            stated.clear();
            stated.addAll(statedHere);
        }
    }

    /** What the function {@code binding} holds, read as a value, answers taking what it is read
     *  taking. A use giving it that is answered by the same reading of its body. */
    Type answersWhereItStands(BindingId binding) {
        Standing function = standing.get(binding);
        return answers(function, function.takes());
    }

    /** Says what reading {@code answered} said, once. What was said is held as the parts of it or,
     *  where they are said already, as that they are to be, and never as both: what says it all
     *  again would say each part twice, and twice again for each reading that one stands in. */
    private void says(Answered answered) {
        if (answered.said) {
            parts.again(answered.saidIn);
            saying(() -> says(answered));
        } else {
            // What was said before was put back, and is rested on by whoever held it as that.
            Said saidIn = new Said();
            saidIn.restsOn(answered.saidIn);
            answered.saidIn = saidIn;
            try (PartsOfABody.Place _ = parts.opensOneHeld(saidIn)) {
                answered.again.run();
            }
            saidHere(answered);
        }
    }

    private void saidHere(Answered answered) {
        answered.said = true;
        writtenOver.wrote(() -> answered.said = false);
    }

    /** What the body of a function {@code answers} taking something, or why it does not read
     *  there, with what reading it said. */
    private record Apart(Type answers, RuntimeException failed, Said saidIn) {
        Type orThrow() {
            if (failed != null) {
                throw failed;
            }
            return answers;
        }
    }

    /** What {@code reading} the body comes to: one that stops at what it refuses, or one that is
     *  {@code goingOn} past it to find what every use gives. It is read anew for as long as it comes
     *  to a function that is to be read where it is bound. */
    <T> T read(boolean goingOn, Supplier<T> reading) {
        try {
            while (true) {
                begins(goingOn);
                try {
                    return reading.get();
                } catch (ReadWhereItIsBound _) {
                    // toReadWhereBound holds which, and has more in it than before
                }
            }
        } finally {
            toReadWhereBound.clear();
            wanted = null;
        }
    }

    /** Where a test in this package counts how often a body is read from its start, and null
     *  everywhere else. What a reading comes to says nothing of how many were abandoned for it. */
    static long[] COUNTING_READINGS;

    private void begins(boolean goingOn) {
        long[] counting = COUNTING_READINGS;
        if (counting != null) {
            counting[0]++;
        }
        deep = 0;
        uses.clear();
        named.clear();
        standing.clear();
        ofItsOwn.clear();
        gave.clear();
        anyLambda = false;
        this.goingOn = goingOn;
        writtenOver.keep();
        said.clear();
        refusals.clear();
        cameTo.clear();
        cameToBe.clear();
        unsaid.clear();
        parts.begins(settlesInTurn && !goingOn);
        forgetsApplications();
    }

    /** Has every application read anew where it is come to again. */
    void forgetsApplications() {
        applications = applications.anew();
        applicationsAlone = applicationsAlone.anew();
        applicationsBesideSettled = applicationsBesideSettled.anew();
    }

    /**
     * What {@code reading} answers where each function it uses takes what that use gives it and
     * nothing else says more, as each would standing written out there.
     *
     * <p>This is what a part of the body is by itself. What every other use has a function take, and
     * which of them were met so far, does not come into it, so it answers the same wherever in the
     * readings of the body it is asked for. Nothing it says of a function is said of the body.
     */
    <T> T alone(Supplier<T> reading) {
        return apart(Beside.NOTHING, applicationsAlone, reading);
    }

    /**
     * The same, where each function it uses takes at least what every use had it take by the end of
     * the reading of the body before this one.
     *
     * <p>That is one type for each function all through this reading, so this too answers the same
     * wherever it is asked for. Where what one takes has moved by the end of this reading, what was
     * decided by it is decided again ({@link #toReadAgain}). Read inside a part that is read alone,
     * it is what that comes to.
     */
    <T> T besideWhatWasSettled(Supplier<T> reading) {
        return beside == Beside.NOTHING ? reading.get()
                : apart(Beside.WHAT_WAS_SETTLED, applicationsBesideSettled, reading);
    }

    private <T> T apart(Beside what, ApplicationsRead applicationsThere, Supplier<T> reading) {
        if (beside == what) {
            return reading.get();
        }
        Beside besideBefore = beside;
        boolean before = goingOn;
        ApplicationsRead readBefore = applications;
        Runnable unread = writtenOver.mark();
        beside = what;
        goingOn = false;
        applications = applicationsThere;
        try {
            return reading.get();
        } finally {
            unread.run();
            beside = besideBefore;
            goingOn = before;
            applications = readBefore;
        }
    }

    /** Whether reading a part of the body now may come to anything but reading it {@link #alone}. */
    boolean readsWithTheRest() {
        return beside == Beside.THE_REST && !standing.isEmpty();
    }

    /** What the applications of the body were read as in this reading of it. */
    ApplicationsRead applications() {
        return applications;
    }

    /** How many expressions the one being read stands in. */
    int deep() {
        return deep;
    }

    /** How many functions stand where the reading is, which grows by each it comes to. */
    int standingHere() {
        return standing.size();
    }

    /** How much was said here so far, for {@link #saidSince}. */
    int said() {
        return said.size();
    }

    /** What says again all that was said here since {@code before} of it had been. */
    Runnable saidSince(int before) {
        List<Runnable> since = List.copyOf(said.subList(before, said.size()));
        return () -> {
            boolean already = sayingAgain;
            sayingAgain = true;
            since.forEach(Runnable::run);
            sayingAgain = already;
        };
    }

    /** Notes that the application being read asks of the function {@code function} binds, which one
     *  whose reading is only said again did when it was read. */
    private void asks(BindingId function) {
        parts.asks(function);
        if (!sayingAgain) {
            applications.asks(function);
        }
    }

    /** All an answer about one function is read off that may be another later in one reading: what
     *  it stands as a value {@code taking}, or null where it does not. */
    record Known(List<Type> taking) {}

    /** What is known of the function {@code binding} binds. */
    Known known(BindingId binding) {
        Standing value = standing.get(binding);
        return new Known(value == null ? null : value.takes());
    }

    /** Says one more thing here, {@code again} being what says it once more. */
    private void saying(Runnable again) {
        said.add(again);
        writtenOver.wrote(said::removeLast);
    }

    /** What puts back what every use met so far said, for a part of the body whose reading is
     *  dropped. What a function answers at given types is the same whenever it is read, and stays;
     *  so does that there is one whose uses say what it takes. */
    Runnable mark() {
        return writtenOver.mark();
    }

    boolean goingOn() {
        return goingOn;
    }

    /** Says that what nothing in the body says is for what reads the definition to say. */
    void leavesTheRestToReaders() {
        leftToReaders = true;
    }

    /** Whether the body of a function that nothing says the type of is read for what it is refused
     *  for whatever that is. */
    boolean readsWhatIsLeftToReaders() {
        return leftToReaders && goingOn;
    }

    /** Whether this reading met a function whose uses say what it takes. */
    boolean anyLambda() {
        return anyLambda;
    }

    /** What the function {@code binding} holds was settled to take: {@link Type#NEVER} at each of its
     *  {@code arity} parameters of which nothing was. */
    List<Type> takes(BindingId binding, int arity) {
        anyLambda = true;
        return IntStream.range(0, arity).mapToObj(i -> given(binding, i, Type.NEVER)).toList();
    }

    /** What the function {@code binding} holds is of a type taking, {@code takes} being what it is
     *  read taking: {@link Type#NEVER} where that is all it is given and no use gives it. A value of
     *  it would otherwise say of whatever it is handed to what no use said, and that of it again. */
    List<Type> ofATypeTaking(BindingId binding, List<Type> takes) {
        return IntStream.range(0, takes.size()).mapToObj(i ->
                ofNoType.contains(new Parameter(binding, i)) ? Type.NEVER : takes.get(i)).toList();
    }

    /**
     * What the function {@code binding} holds takes at {@code position}, now that a use gives it
     * {@code given} there: what that and what was settled of it by the readings before this one
     * {@linkplain #join join} to, and {@code given} where that is nothing.
     *
     * <p>What other uses in this reading give it is not said yet. It is what they were found to
     * give at what was settled before, and no more than that until all of them are met
     * ({@link #settleByWhatWasGiven}); told so, a use would answer by which of them it is written
     * after. Read {@link #alone}, it takes {@code given}.
     */
    Type given(BindingId binding, int position, Type given) {
        anyLambda = true;
        Parameter parameter = new Parameter(binding, position);
        if (beside == Beside.THE_REST) {
            asks(binding);
            saying(() -> given(binding, position, given));
            Set<Type> with = new LinkedHashSet<>(gave.getOrDefault(parameter, Set.of()));
            if (known(given)) {
                with.add(given);
                parts.gives(parameter, given);
            }
            if (!with.equals(gave.get(parameter))) {
                writtenOver.write(gave, parameter, with);
            }
        }
        Type least = beside == Beside.NOTHING ? Type.NEVER : settledOf(parameter);
        if (!known(least) || TypeOps.assignable(given, least, kinds, sums)) {
            return known(least) ? least : given;
        }
        Type with = known(given) ? join(List.of(least, given)) : null;
        return with == null ? given : with;
    }

    /**
     * Has each parameter take all that this reading gave it, with what it took before, and answers
     * whether that is more or another than it was read at.
     *
     * <p>Where none of what it is given takes the rest, it takes their {@linkplain #join join}.
     * What takes all the rest may be given only once every function takes all it is given, so
     * whether there is such a one is asked where nothing moves ({@link #usedAtTwoTypes}). The cases
     * taken only grow until then, whichever use is written first.
     */
    private boolean settleByWhatWasGiven() {
        tookMore = new LinkedHashSet<>();
        gave.forEach((parameter, given) -> {
            Type least = settledOf(parameter);
            boolean more = false;
            for (Type each : given) {
                more |= takesMoreFor(least, each) || namesAnother(parameter, least, each);
            }
            Type takes = more ? takingAll(parameter, given, least) : least;
            if ((known(least) && losesItsName(least, takes)) || areOfNoName(given)) {
                lost.add(parameter);
            }
            settle(parameter.function(), parameter.position(), takes);
            if (comesToOne(parameter, given, takes) || !takes.equals(least)) {
                tookMore.add(parameter);
            }
        });
        return !tookMore.isEmpty();
    }

    /** Whether {@code parameter}, that was {@linkplain #ofNoType of no type}, is of {@code takes}
     *  now, {@code given} that. Answered so once for each type. */
    private boolean comesToOne(Parameter parameter, Set<Type> given, Type takes) {
        if (given.isEmpty()) {
            return false;
        }
        // What functions handed over are told may be what has them answer more, and be of one type.
        Type one = holdsAFunction(takes) ? join(List.copyOf(given)) : comeTo(given);
        if (one == null) {
            ofNoType.add(parameter);
        }
        return one != null
                && (holdsAFunction(takes) || TypeOps.assignable(takes, one, kinds, sums))
                && ofNoType.remove(parameter) && cameToOne.add(Map.entry(parameter, takes));
    }

    /** Has each parameter taking functions that takes less than all it is given be of what they
     *  {@linkplain #comeTo come to} from here on, and answers whether there was one. Until then
     *  it tells them what may have one of them take the others ({@link #join}), and one that a type
     *  is written on does not come to take that. */
    private boolean settledByWhatAllAreOf() {
        int held = ofWhatAllAre.size();
        gave.forEach((parameter, given) -> {
            Type takes = settledOf(parameter);
            if (holdsAFunction(takes) && comeTo(given) instanceof Type one
                    && !TypeOps.assignable(one, takes, kinds, sums) && ofWhatAllAre.add(parameter)) {
                settle(parameter.function(), parameter.position(), one);
            }
        });
        return ofWhatAllAre.size() > held;
    }

    /** Whether what takes {@code least} is weighed again for being given {@code given}. */
    private boolean takesMoreFor(Type least, Type given) {
        return !known(least) || holdsAFunction(least)
                || !TypeOps.assignable(given, least, kinds, sums);
    }

    /** Whether a function is or is held in {@code type}. What one takes is of its own uses, and as
     *  they give it more, less is of its type: what it was before is no part of what it is. */
    private static boolean holdsAFunction(Type type) {
        return Type.mentions(type, each -> each instanceof Type.FnOf);
    }

    /** What {@code parameter} takes, that takes all of {@code given} and {@code least}. Where nothing
     *  does, as an {@code Int} and a {@code String}, it is {@code least}, or what of them goes
     *  together from the first where that is not known. */
    private Type takingAll(Parameter parameter, Set<Type> given, Type least) {
        if (ofWhatAllAre.contains(parameter) && comeTo(given) instanceof Type one) {
            return one;
        }
        Set<Type> all = new LinkedHashSet<>(given);
        boolean stays = known(least) && !holdsAFunction(least);
        if (stays) {
            all.add(least);
        }
        Type join = join(List.copyOf(all));
        return join != null ? join : stays ? least : whatGoesTogether(given);
    }

    /** What {@code types} come to at each position, or where that is none, the union of the cases
     *  they are of there, or null where they are not all of cases. */
    private Type join(List<Type> types) {
        List<Type> values = types.stream().filter(each -> !BottomInfer.answersNoValue(each)).toList();
        if (!values.isEmpty() && values.getFirst() instanceof Type.Compound) {
            return OneTypeForAVariable.atEachPosition(answeringAll(values), (held, turned) ->
                    turned ? OneTypeForAVariable.come(held, true, kinds, sums) : join(held));
        }
        Type come = comeTo(types);
        return (come != null || !values.stream().allMatch(TypeOps::isDataLike)) ? come
                : byWhatTakesItAll(values.stream().reduce(TypeOps::join).orElseThrow());
    }

    /** Those of {@code types} that are functions answering all that the others do, or all of {@code
     *  types} where none is. One of them is what the others may stand as once they take what it does,
     *  so where functions are handed over they are told what those take. */
    private List<Type> answeringAll(List<Type> types) {
        List<Type> answering = types.stream().filter(as -> types.stream().allMatch(is ->
                is instanceof Type.FnOf one && as instanceof Type.FnOf other
                        && Type.ofOneShape(one, other)
                        && TypeOps.assignable(one.result(), other.result(), kinds, sums))).toList();
        return answering.isEmpty() ? types : answering;
    }

    /** Whether {@code given} name sums, and come to the cases of one under no name. Each use was read
     *  as naming the one it is given, and what came of that names it still. */
    private boolean areOfNoName(Set<Type> given) {
        Type now = given.size() < 2 ? null : comeTo(given);
        return now != null && given.stream().anyMatch(each -> losesItsName(each, now));
    }

    /** What those of {@code given} that go together, from the first, come to. */
    private Type whatGoesTogether(Set<Type> given) {
        Set<Type> together = new LinkedHashSet<>();
        for (Type each : given) {
            if (together.add(each) && comeTo(together) == null) {
                together.remove(each);
            }
        }
        return comeTo(together);
    }

    /** Whether {@code now} holds the cases of a sum in {@code took} under no name. */
    private boolean losesItsName(Type took, Type now) {
        if (TypeOps.isDataLike(took)) {
            return !took.equals(now) && now.equals(byItsCases(took));
        }
        return Type.ofOneShape(took, now)
                && !Type.everyPaired(took, now, (one, other) -> !losesItsName(one, other));
    }

    /** Whether {@code one}, which may stand where {@code other} is taken, is the same cases under
     *  another name. */
    private boolean isAnotherNameOf(Type one, Type other) {
        return !one.equals(other) && TypeOps.assignable(other, one, kinds, sums);
    }

    /**
     * Whether {@code given}, which {@code parameter} taking {@code least} takes, names the same
     * cases so that the two come to neither: {@code parameter} is then of neither name, whichever
     * use was met first. Answered so once for each two, as at another position the two may come to
     * a name that a third is not of.
     */
    private boolean namesAnother(Parameter parameter, Type least, Type given) {
        if (!isAnotherNameOf(given, least)) {
            return false;
        }
        Type both = comeTo(Set.of(given, least));
        Named named = new Named(parameter, least, given);
        return !given.equals(both) && !least.equals(both) && namedApart.add(named);
    }

    /** What was settled of {@code parameter}, or {@link Type#NEVER} where nothing was. */
    private Type settledOf(Parameter parameter) {
        List<Type> takes = settled.getOrDefault(parameter.function(), List.of());
        return parameter.position() < takes.size() ? takes.get(parameter.position()) : Type.NEVER;
    }

    /**
     * Settles again each parameter that what this reading gave it comes to another name of, and
     * answers whether there was one. What a function was given while another was read at less than
     * it takes may have named a sum that no use of it does. What it answered then says that name
     * again to whatever is given that, itself among them, so where one is of another name or has
     * {@linkplain #lost lost} the one it had, every function first takes the cases under no name.
     * By the readings after that, in which no name is left over, each takes what it is given: one
     * given what another answers has its name once that other has.
     *
     * <p>Each is settled so once by readings of the whole body, and once by those going on past
     * what it is refused for, which may have met fewer of the uses. It all begins again where one
     * loses its name, which counts once for each; so there is an end to it.
     */
    private boolean settledByAnotherName() {
        Map<Parameter, Type> named = new LinkedHashMap<>();
        gave.forEach((parameter, given) -> {
            Type took = settled.get(parameter.function()).get(parameter.position());
            Type now = given.isEmpty() ? null : comeTo(given);
            if (now != null && TypeOps.assignable(now, took, kinds, sums)
                    && isAnotherNameOf(now, took)) {
                named.put(parameter, now);
            }
        });
        if (!named.isEmpty() || !lost.isEmpty()) {
            tookMore = Set.of();
        }
        if (foundLost.addAll(lost)) {
            settledAgain.clear();
            noneLeftOver = false;
        }
        if (!noneLeftOver && !(named.isEmpty() && lost.isEmpty())) {
            noneLeftOver = true;
            if (settledUnderNoName()) {
                return true;
            }
        }
        named.keySet().removeIf(parameter -> !settledAgain.add(new Again(parameter, goingOn)));
        named.forEach((parameter, now) ->
                settle(parameter.function(), parameter.position(), now));
        return !named.isEmpty();
    }

    /** Has every function take the cases of what it takes under no name, and answers whether one
     *  took a name. */
    private boolean settledUnderNoName() {
        boolean one = false;
        for (Map.Entry<BindingId, List<Type>> each : List.copyOf(settled.entrySet())) {
            List<Type> cases = each.getValue().stream().map(this::byItsCases).toList();
            if (!cases.equals(each.getValue())) {
                writtenOver.write(settled, each.getKey(), cases);
                one = true;
            }
        }
        return one;
    }

    /** The one type values of all of {@code given} come to, or null where there is none. */
    private Type comeTo(Collection<Type> given) {
        return comeTo.computeIfAbsent(List.copyOf(given), types ->
                Optional.ofNullable(OneTypeForAVariable.come(types, false, kinds, sums))
                        .map(this::byWhatTakesItAll)).orElse(null);
    }

    /** {@code type} with each union in it of one sum and what that sum takes, as branches answering
     *  those come to, as the sum. A union of others is as it was, and so is one of two sums of the
     *  same cases, which says that both were named. */
    private Type byWhatTakesItAll(Type type) {
        if (!(type instanceof Type.Union union)) {
            return Type.mapChildren(type, this::byWhatTakesItAll);
        }
        return OneTypeForAVariable.come(union.members().stream().<Type>map(Type::ref).toList(),
                false, kinds, sums) instanceof Type.Ref one ? one : type;
    }

    /** {@code type} with each sum in it as the cases it holds, under no name. */
    private Type byItsCases(Type type) {
        return TypeOps.isDataLike(type)
                ? TypeOps.byItsCases(type, kinds, sums)
                : Type.mapChildren(type, this::byItsCases);
    }

    /** Has the function {@code binding} holds take {@code now} at {@code position}. */
    private void settle(BindingId binding, int position, Type now) {
        List<Type> takes = new ArrayList<>(settled.getOrDefault(binding, List.of()));
        while (takes.size() <= position) {
            takes.add(Type.NEVER);
        }
        takes.set(position, now);
        writtenOver.write(settled, binding, takes);
    }

    /** Whether {@code type} is one: a function whose uses have yet to say what it takes is of a type
     *  holding {@link Type#NEVER}, and so is whatever holds it. */
    private static boolean known(Type type) {
        return !Type.mentions(type, each -> each instanceof Type.Never);
    }

    private List<Type> given(BindingId binding, List<Type> given) {
        return IntStream.range(0, given.size()).mapToObj(i -> given(binding, i, given.get(i)))
                .toList();
    }

    /** Says {@code use} is a use, held under {@code as}. */
    private void use(Object as, Use use) {
        asks(use.function());
        saying(() -> use(as, use));
        writtenOver.write(uses, as, use);
    }

    /** Says {@code function} stands as a value. */
    private void stands(Standing function) {
        BindingId binding = function.li().binder().id();
        asks(binding);
        saying(() -> stands(function));
        writtenOver.write(standing, binding, function);
    }

    /** Says the function {@code li} binds is read as a value taking {@code takes}, and what it
     *  {@code answers} where it is read taking anything else and expected to answer a type, or
     *  null where nothing says one. */
    void standsTaking(Hir.LetIn li, List<Type> takes,
                      BiFunction<List<Type>, Type, Type> answers) {
        Hir.Binder binder = li.binder();
        Standing function = new Standing(li, deep, takes, answers, new HashMap<>(), new HashMap<>(),
                new HashMap<>());
        stands(function);
        use(binder.id(), new Use(binder.id(), binder.name(), takes, true,
                binder.pos()));
        readsWhatWasAskedOf(function);
    }

    /** Says the function {@code li} binds is of {@code type} whatever its uses give it. A name in
     *  it says that type, and where it is one of several chosen between, the others are of the
     *  same. */
    void isOf(Hir.LetIn li, Type.FnOf type) {
        if (!isOfOne(type)) {
            return;
        }
        saying(() -> isOf(li, type));
        writtenOver.write(ofItsOwn, li.binder().id(), written(null, type, li.pos()));
    }

    /** Says {@code name} names what {@code of} holds. */
    void names(BindingId name, BindingId of) {
        saying(() -> names(name, of));
        writtenOver.write(named, name, named.getOrDefault(of, of));
    }

    /** Says {@code name} names what {@code call} answers, where that is a function whose uses say
     *  what it takes. */
    void names(BindingId name, Hir.Apply call) {
        Standing answered = namedBy(call);
        if (answered != null) {
            names(name, answered.li().binder().id());
        }
    }

    /** The function {@code read} names whose uses say what it takes, or null where it names none. An
     *  application of one names the function that answers. */
    private Standing namedBy(Hir.Expr read) {
        return namedBy(read, new HashMap<>());
    }

    /** The same, {@code found} holding what each function asked of was found to answer. Several of
     *  those chosen between may be of one. */
    private Standing namedBy(Hir.Expr read, Map<BindingId, Optional<Standing>> found) {
        return switch (read) {
            case Hir.Var.Denoting v when v.denotes() instanceof ValueName.Local local ->
                    standing.get(named.getOrDefault(local.id(), local.id()));
            case Hir.Apply call -> namedBy(call.function(), found) instanceof Standing function
                    ? answeredBy(function, found) : null;
            default -> null;
        };
    }

    /** The function that {@code function} answers, where its body ends in the name of one
     *  ({@link FunctionsAnswered}) and this reading read that body, or null. */
    private Standing answeredBy(Standing function) {
        return answeredBy(function, new HashMap<>());
    }

    private Standing answeredBy(Standing function, Map<BindingId, Optional<Standing>> found) {
        BindingId binding = function.li().binder().id();
        Optional<Standing> before = found.get(binding);
        if (before != null) {
            return before.orElse(null);
        }
        Standing answered = answeredBy(function.li().value(), found);
        found.put(binding, Optional.ofNullable(answered));
        return answered;
    }

    private Standing answeredBy(Hir.Expr value, Map<BindingId, Optional<Standing>> found) {
        if (value instanceof Hir.Block block) {
            return endsIn(block.body(), found);
        }
        Standing named = namedBy(value, found);
        return named != null ? answeredBy(named, found)
                : first(Elaborator.answeredBy(value), each -> answeredBy(each, found));
    }

    private Standing endsIn(Hir.Expr body, Map<BindingId, Optional<Standing>> found) {
        Standing named = namedBy(body, found);
        return named != null ? named
                : first(Elaborator.answeredBy(body), each -> endsIn(each, found));
    }

    private static Standing first(List<Hir.Expr> of, Function<Hir.Expr, Standing> each) {
        return of.stream().map(each).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** The value of the function {@code read} names, where its uses say what it takes, and null
     *  where it names none. What it is bound at is what was settled so far, and what this
     *  reading gives it may have it be more, so that is not a type it has whatever it is given
     *  to. */
    Hir.Expr valueNamed(Hir.Expr read) {
        Standing function = namedBy(read);
        return function == null ? null : function.li().value();
    }

    /**
     * Says a function standing as a value is given what {@code gives} answers where {@code call}
     * applies it.
     *
     * <p>Answers what the function answers there: read at what it takes for all that is known, or
     * at what it is given where that does not take it. Null where
     * that is what it was read taking and so what it stands as, or what is applied is no such
     * function. Refused where that is another number of arguments than the function is written
     * with, as a copy of it standing there is.
     */
    Type givenTo(Hir.Apply call, Supplier<List<Type>> gives) {
        Standing function = namedBy(call.function());
        SourcePos at = call.function().pos();
        return function == null ? null : givenTo(function, at, gives,
                (takes, given) -> FunctionsAnswered.binds(function.li().binder().id())
                        ? AnotherNumberOfArguments.ofNoName(at, takes, given)
                        : AnotherNumberOfArguments.ofACall(call, takes, given));
    }

    /** The same, where {@code read} is handed over to where a function of type {@code wanted} is
     *  taken. Where that answers a function, what it takes is what the one {@code read} answers is
     *  given. */
    Type handedOver(Hir.Expr read, Type.FnOf wanted) {
        return handedOver(namedBy(read), read.pos(), wanted);
    }

    private Type handedOver(Standing function, SourcePos at, Type.FnOf wanted) {
        if (function == null) {
            return null;
        }
        boolean says = Elaborator.saysWhatIsGiven(wanted.params());
        Type answers = says
                ? givenTo(function, whereWritten(wanted, at), wanted::params,
                        (takes, given) -> AnotherNumberOfArguments.ofNoName(at, takes, given))
                : null;
        if (!(wanted.result() instanceof Type.FnOf inner)) {
            states(function, wanted.params(), wanted.result(), at);
            return answers;
        }
        Type answered = handedOver(answeredBy(function), at, inner);
        return answered == null ? answers : Type.fn(inner.params(), answered);
    }

    /** Says that a value of type {@code wanted} is taken where {@code call} stands. */
    void statesAnswer(Hir.Apply call, Type wanted) {
        if (!(wanted instanceof Type.FnOf) && namedBy(call.function()) instanceof Standing function) {
            states(function, function.takes(), wanted, call.pos());
        }
    }

    /** Where what has a function of type {@code wanted} taken {@code at} there is written: the
     *  outermost place that is to answer something holding one of that type, a body read for that
     *  only passing it on, or {@code at} itself where there is none. */
    private SourcePos whereWritten(Type.FnOf wanted, SourcePos at) {
        return stated.stream()
                .filter(each -> Type.mentions(each.wanted(), part -> part instanceof Type.FnOf one
                        && one.params().equals(wanted.params())))
                .map(Stated::at).findFirst().orElse(at);
    }

    /**
     * Says that what {@code function} answers taking {@code takes} is to be of type {@code wanted}
     * {@code at} there.
     * Each function held in it is handed over there, and that is all this says: what it is given is
     * weighed with its other uses. Whether what is answered is of that type is asked where it
     * stands.
     */
    private void states(Standing function, List<Type> takes, Type wanted, SourcePos at) {
        if (beside == Beside.THE_REST
                && Type.mentions(wanted, each -> each instanceof Type.FnOf)
                && Stream.concat(takes.stream(), Stream.of(wanted))
                        .allMatch(each -> known(each) && Elaborator.settled(each))) {
            asks(function.li().binder().id());
            stated.addLast(new Stated(wanted, at));
            try {
                answered(function, new At(takes, wanted, goingOn));
            } finally {
                stated.removeLast();
            }
        }
    }

    /** Says the function {@code binding} holds is applied to values of the types {@code given} where
     *  its body stands copied in place of the application, {@code at} there. The copy answers. */
    void expandedAt(BindingId binding, List<Type> given, SourcePos at) {
        Standing function = standing.get(named.getOrDefault(binding, binding));
        if (function == null || given.size() != function.takes().size()) {
            return;
        }
        Hir.Binder binder = function.li().binder();
        List<Type> gives = given.stream().map(this::byWhatTakesItAll).toList();
        use(new Object(), new Use(binder.id(), binder.name(), gives, false, at));
        given(binder.id(), gives);
    }

    /** The same of {@code function}, given what is {@code written} at that place.
     *  {@code anotherNumber} is what it is refused for, of how many it takes and how many it is
     *  given. */
    private Type givenTo(Standing function, SourcePos written, Supplier<List<Type>> gives,
                         BiFunction<Integer, Integer, CompileException> anotherNumber) {
        asks(function.li().binder().id());
        List<Type> given = gives.get().stream().map(this::byWhatTakesItAll).toList();
        Hir.Binder binder = function.li().binder();
        boolean fits = given.size() == function.takes().size();
        use(new Object(), new Use(binder.id(), binder.name(),
                fits ? given : function.takes(), false, written));
        if (!fits) {
            throw anotherNumber.apply(function.takes().size(), given.size());
        }
        List<Type> takes = given(binder.id(), given);
        if (beside != Beside.THE_REST) {
            return readApart(function, takes).orThrow();
        }
        if (!takes.equals(given)) {
            // What it is found not to read taking is written with its type.
            alone(() -> readApart(function, given));
        }
        return (!goingOn && function.known() && takes.equals(function.takes())
                && takes.equals(ofATypeTaking(binder.id(), takes))) ? null
                : answers(function, takes);
    }

    /** What {@code function} answers taking {@code given}, read apart from what is being read. */
    private Apart readApart(Standing function, List<Type> given) {
        Map<List<Type>, Apart> read = beside == Beside.NOTHING ? function.alone()
                : function.besideSettled();
        parts.asksTheBodyOf(function.li().binder().id());
        Apart before = read.get(given);
        if (before != null) {
            parts.restsOn(before.saidIn());
            return before;
        }
        Apart now = read(function, new At(given, null, goingOn));
        read.put(given, now);
        return now;
    }

    /**
     * Whether the body is to be read again, what its uses gave a function having it take another
     * type than this reading read it at. All that was read or chosen here went by that type, so it
     * stands only where none has moved. Only then are the uses what they are, and a function that
     * none of them gives what takes the rest is refused: before that one may itself have been given
     * what a function read at too little answered.
     */
    boolean toReadAgain() {
        boolean moved = settleByWhatWasGiven();
        if (settledByAnotherName() || moved || settledByWhatIsChosen() || settledByWhatAllAreOf()) {
            return comesToAnEnd();
        }
        CompileException refused = usedAtTwoTypes(Set.of());
        if (refused != null) {
            throw refused;
        }
        return false;
    }

    /** The refusal of the first use giving a function what does not go with what it is given before
     *  that, where none of what it is given takes all the rest, or null where there is none. Those
     *  of {@code but} are left out. The functions are asked in the order they are bound in, so that
     *  which is refused is not by the order of the uses. */
    private CompileException usedAtTwoTypes(Set<BindingId> but) {
        Map<BindingId, List<Use>> used = uses.values().stream().filter(use -> !use.read())
                .collect(Collectors.groupingBy(Use::function));
        for (BindingId function : standing.keySet()) {
            if (but.contains(function) || !used.containsKey(function)) {
                continue;
            }
            List<Type> takes = settled.getOrDefault(function, List.of());
            List<Type> agreed = IntStream.range(0, takes.size()).mapToObj(i -> {
                Set<Type> given = gave.getOrDefault(new Parameter(function, i), Set.of());
                return (given.isEmpty() || comeTo(given) != null) ? takes.get(i)
                        : whatGoesTogether(given);
            }).toList();
            for (Use use : used.get(function)) {
                if (!covers(agreed, use.given())) {
                    return atTwoTypes(use, shown(agreed), shown(use.given()));
                }
            }
        }
        return null;
    }

    /** Settles further what the functions take by reading again the parts of the body that rest on
     *  one that took more by the end of this reading, where that is all there is to weigh. Most
     *  bodies take no more after one reading, and holding the parts of those would be for nothing:
     *  they are held from the second reading that something took more by. */
    void settleByParts() {
        if (!settlesInTurn) {
            settlesInTurn = true;
            return;
        }
        if (tookMore.isEmpty()) {
            return;
        }
        settledInRounds = new SettledInRounds();
        try {
            parts.settle(tookMore);
        } finally {
            settledInRounds.end();
            settledInRounds = null;
        }
    }

    /**
     * Has each of {@code changed} take what {@code gave} says all its uses give it comes to, with
     * what it took, and answers those that take more. It is what {@link #toReadAgain} does of every
     * parameter once the whole body is read, done of those of which something is another than it
     * was then. Answers null, having settled nothing, where that would weigh anything but this.
     */
    Set<Parameter> settleByWhatChanged(Set<Parameter> changed,
                                       Function<Parameter, Set<Type>> gave) {
        Map<Parameter, Type> now = new LinkedHashMap<>();
        for (Parameter parameter : changed) {
            if (!settled.containsKey(parameter.function())) {
                return null;
            }
            Type least = settledOf(parameter);
            Set<Type> given = gave.apply(parameter);
            boolean more = given.stream().anyMatch(each -> takesMoreFor(least, each));
            Type every = more ? takingAll(parameter, given, least) : least;
            if (namesAreInQuestion(given, least, every)
                    || settledInRounds.tookBefore(parameter, every, least)) {
                return null;
            }
            if (!every.equals(least)) {
                Type before = came.get(parameter);
                if (before != null && Fillings.fills(before, every)) {
                    return null;
                }
                now.put(parameter, every);
            }
        }
        now.forEach((parameter, type) ->
                settle(parameter.function(), parameter.position(), type));
        if (!now.isEmpty()) {
            settledInRounds.comeTo(now);
        }
        Set<Parameter> more = new LinkedHashSet<>(now.keySet());
        changed.stream().filter(each -> comesToOne(each, gave.apply(each), settledOf(each)))
                .forEach(more::add);
        return Collections.unmodifiableSet(more);
    }

    /** Whether the name of a sum is in question where a parameter that took {@code least} and is
     *  {@code given} those takes {@code every}: one of them names the cases of another, or a name
     *  is lost. */
    private boolean namesAreInQuestion(Set<Type> given, Type least, Type every) {
        if ((known(least) && losesItsName(least, every)) || areOfNoName(given)
                || given.stream().anyMatch(each -> TypeOps.assignable(each, least, kinds, sums)
                        && isAnotherNameOf(each, least))) {
            return true;
        }
        Type alone = given.isEmpty() ? null : comeTo(given);
        return alone != null && TypeOps.assignable(alone, every, kinds, sums)
                && isAnotherNameOf(alone, every);
    }

    /** Whether {@code part} is of the type it was, {@code times} of what it hands on having come
     *  from {@code was} to {@code now} ({@link PartOfABody#staysAsItIs}). */
    boolean staysAsItIs(PartOfABody part, Type was, Type now, int times) {
        return part.staysAsItIs(was, now, times, kinds, sums);
    }

    /** What rounds that read the body in parts leave of how its readings come to an end
     *  ({@link #comesToAnEnd}), none of them filling what was open. */
    private final class SettledInRounds {

        /** Where each parameter stands among those settled, or null until that is asked. */
        private Map<Parameter, Integer> places;
        /** What each that moved was when something last came to be known. */
        private final Map<Parameter, Type> first = new HashMap<>();
        /** The types of functions each took, which alone do not only grow. */
        private final Set<Map.Entry<Parameter, Type>> functions = new HashSet<>();
        private boolean moved;
        private boolean cameToBeKnown;

        /** Whether {@code parameter}, that took {@code least}, comes back to {@code now} from
         *  another, which is left to a reading of the whole body ({@link #comesBack}). */
        private boolean tookBefore(Parameter parameter, Type now, Type least) {
            return !now.equals(least) && functions.contains(Map.entry(parameter, now));
        }

        private Integer placeOf(Parameter parameter) {
            if (places == null) {
                places = new HashMap<>();
                settled.forEach((function, takes) -> IntStream.range(0, takes.size()).forEach(i ->
                        places.put(new Parameter(function, i), places.size())));
            }
            return places.get(parameter);
        }

        /** Says that a round had each of {@code now} take that. */
        private void comeTo(Map<Parameter, Type> now) {
            moved = true;
            List<Parameter> known = now.keySet().stream()
                    .filter(each -> known(now.get(each)) && !came.containsKey(each))
                    .sorted(Comparator.comparing(this::placeOf)).toList();
            if (!known.isEmpty()) {
                cameToBeKnown = true;
                first.clear();
            }
            now.forEach((parameter, type) -> {
                if (holdsAFunction(type)) {
                    functions.add(Map.entry(parameter, type));
                }
                Type before = came.get(parameter);
                if (before != null) {
                    came.put(parameter, type);
                    if (known.isEmpty()) {
                        first.putIfAbsent(parameter, before);
                    }
                }
            });
            known.forEach(each -> came.put(each, now.get(each)));
        }

        private void end() {
            if (!moved) {
                return;
            }
            List<Type> now = List.copyOf(came.values());
            fillings = cameToBeKnown
                    ? new Fillings(came.entrySet().stream().map(each ->
                            first.getOrDefault(each.getKey(), each.getValue())).toList(), now, 0)
                    : new Fillings(fillings.first(), now, fillings.times());
        }
    }

    /** Has each function that no use says the type of, and that is one of several chosen between,
     *  take what those do where they all take the same, and answers whether there was one. */
    private boolean settledByWhatIsChosen() {
        boolean one = false;
        for (Standing function : List.copyOf(standing.values())) {
            BindingId binding = function.li().binder().id();
            List<Type> takes = settled.getOrDefault(binding, List.of());
            if (function.known() || !takes.stream().allMatch(each -> each instanceof Type.Never)) {
                continue;
            }
            Set<List<Type>> chosen = chosenIn(function.li().value()).stream()
                    .map(this::namedBy)
                    .map(each -> each == null ? List.<Type>of()
                            : ofATypeTaking(each.li().binder().id(), each.takes()))
                    .collect(Collectors.toSet());
            if (chosen.size() != 1) {
                continue;
            }
            List<Type> all = chosen.iterator().next();
            if (all.size() == function.takes().size()
                    && all.stream().allMatch(OneTypeForABinding::known)) {
                IntStream.range(0, all.size()).forEach(i -> settle(binding, i, all.get(i)));
                one = true;
            }
        }
        return one;
    }

    /** The lambdas and names of functions that {@code value} is one of. */
    private static List<Hir.Expr> chosenIn(Hir.Expr value) {
        List<Hir.Expr> chosen = new ArrayList<>();
        chosenIn(value, new HashMap<>(), chosen);
        return Collections.unmodifiableList(chosen);
    }

    /** Adds them to {@code to}, a name of what {@code inside} says is bound over it being what that
     *  holds, which is asked of one name of it only. */
    private static void chosenIn(Hir.Expr value, Map<BindingId, Optional<Hir.Expr>> inside,
                                 List<Hir.Expr> to) {
        if (value instanceof Hir.Var.Denoting v && v.denotes() instanceof ValueName.Local local
                && inside.containsKey(local.id())) {
            inside.put(local.id(), Optional.empty())
                    .ifPresent(held -> chosenIn(held, inside, to));
            return;
        }
        if (value instanceof Hir.LetIn li) {
            inside.put(li.binder().id(), Optional.of(li.value()));
        }
        List<Hir.Expr> answered = Elaborator.answeredBy(value);
        if (answered.isEmpty()) {
            to.add(value);
        }
        answered.forEach(each -> chosenIn(each, inside, to));
    }

    private CompileException atTwoTypes(Use use, String takes, String given) {
        refusedFor = use.function();
        if (FunctionsAnswered.binds(use.function())) {
            return CompileException.of(Diagnostic.at(use.at())
                    .say(new HelperMessage.AFunctionAnsweredIsUsedAtTwoTypes(takes, given))
                    .secondary(standing.get(use.function()).li().value().reportedAt(),
                            new HelperMessage.ThisIsTheFunctionAnswered())
                    .build());
        }
        return CompileException.of(Diagnostic.at(use.at())
                .say(new HelperMessage.TheFunctionIsAppliedAtTwoTypes(
                        HelperInliner.asWritten(use.name()), takes, given))
                .build());
    }

    /** Whether the body is refused for a function it binds having no one type over its uses. */
    boolean refusedOne() {
        return refusedFor != null;
    }

    /** What the binding of that function belongs to, or null where the body is not refused for
     *  one. */
    BindingOwner refusedIn() {
        return refusedFor == null ? null : refusedFor.owner();
    }

    /**
     * What the body of {@code definition}, refused here and read on past that, is refused for
     * whatever a reader of it says, or null where there is no such thing.
     *
     * <p>A function that nothing a reader says reaches ({@link LeftToReaders}) is given all it ever
     * is in the body itself, so that its uses do not go together is settled here, and so is that a
     * part of the body it does not reach does not read.
     */
    CompileException refusedWhateverIsSaid(LeftToReaders.Definition definition) {
        LeftToReaders left = leftToReaders(definition);
        CompileException atTwoTypes = usedAtTwoTypes(left.names());
        if (atTwoTypes != null) {
            return atTwoTypes;
        }
        Map<Integer, LeftToReaders> leftWhereRefused = new HashMap<>(Map.of(unsaid.size(), left));
        // One comes of what was refused before it, so the first of them is what is wrong.
        return refusals.stream().filter(each -> each.refused() instanceof AnotherNumberOfArguments
                || leftWhereRefused
                        .computeIfAbsent(each.unsaid(), names -> leftToReaders(definition, names))
                        .settled(each.at(), each.read()))
                .map(Refusal::refused).findFirst().orElseGet(() -> saidByNoReader(definition));
    }

    /** The refusal of a function that nothing in {@code definition} says the type of and nothing a
     *  reader of it says is given to, or null where there is none. That nothing here says its type
     *  is no reason a reader would, so it is asked of what a reader says alone. */
    private CompileException saidByNoReader(LeftToReaders.Definition definition) {
        List<Standing> unknown = standing.values().stream().filter(each -> !each.known()).toList();
        if (unknown.isEmpty()) {
            return null;
        }
        LeftToReaders said = leftToReaders(definition, Set.of());
        Map<BindingId, Boolean> found = new HashMap<>();
        CompileException refused = unknown.stream()
                .filter(each -> !mayComeToBeKnown(each, said, found)
                        && HelperInliner.theFirstUnansweredIn(each.li()) == null)
                .map(this::refusedWhereUsed).findFirst().orElse(null);
        // It may be of no known type for being given one whose uses do not go together.
        CompileException atTwoTypes = refused == null ? null : usedAtTwoTypes(Set.of());
        return atTwoTypes == null ? refused : atTwoTypes;
    }

    /** What {@code function}, that nothing says the type of, is refused for: what is wrong with a use
     *  of it, as with the number of values that is given, or else that nothing does. */
    private CompileException refusedWhereUsed(Standing function) {
        return refusals.stream().filter(each -> namedBy(each.at()) == function)
                .map(Refusal::refused).findFirst()
                .orElseGet(() -> Elaborator.ofNoKnownType(function.li()));
    }

    /** Whether the type of {@code function} is known, or is once a reader has {@code said} what it
     *  does: by what is given to it, or to all that it is chosen from. A name of one that this
     *  reading did not come to is of one that may. Each is asked once, {@code found} holding what
     *  was found. */
    private boolean mayComeToBeKnown(Standing function, LeftToReaders said,
                                     Map<BindingId, Boolean> found) {
        BindingId binding = function.li().binder().id();
        Boolean before = found.get(binding);
        if (before != null) {
            return before;
        }
        found.put(binding, false);   // where it rests on itself, that says nothing
        boolean may = function.known() || said.mayBeGiven(binding)
                || chosenIn(function.li().value()).stream()
                        .allMatch(each -> !(each instanceof Hir.Block)
                                && (!(namedBy(each) instanceof Standing one)
                                        || mayComeToBeKnown(one, said, found)));
        found.put(binding, may);
        return may;
    }

    /** Says the part {@code at} of the body, which this reading came to at {@code since}
     *  ({@link #begins}), is {@code refused}, the reading going on past it. */
    void refuses(Hir.Expr at, int since, CompileException refused) {
        Map<Hir.Expr, Type> read = new IdentityHashMap<>();
        Hir.forEachChild(at, part -> {
            if (readSince(since, part)) {
                read.put(part, cameTo(part));
            }
        });
        refuses(new Refusal(at, refused, unsaid.size(), Collections.unmodifiableMap(read)));
    }

    /** The same of a function {@code value} whose body, read apart, is {@code refused} as a whole. */
    void refusesTheFunction(Hir.Expr value, CompileException refused) {
        refuses(new Refusal(value, refused, unsaid.size(), Map.of()));
    }

    private void refuses(Refusal refusal) {
        saying(() -> refuses(refusal));
        refusals.add(refusal);
        writtenOver.wrote(refusals::removeLast);
    }

    /** Says that this reading comes to {@code e}, and answers what {@link #readSince} is asked with
     *  for what it comes to after it. It is {@linkplain #ends over} however that ends. */
    int begins(Hir.Expr e) {
        deep++;
        if (goingOn) {
            writtenOver.write(cameTo, e, ++comings);
        }
        return comings;
    }

    /** Says that the reading of the expression last {@linkplain #begins begun} is over. */
    void ends() {
        deep--;
    }

    /** Says that {@code e}, which this reading came to, is of {@code type}. */
    void comesTo(Hir.Expr e, Type type) {
        if (goingOn) {
            writtenOver.write(cameToBe, e, type);
        }
    }

    /** The type that {@code e} was last found to be of in this reading, or {@link Type#NEVER} where
     *  it was not read. */
    Type cameTo(Hir.Expr e) {
        return cameToBe.getOrDefault(e, Type.NEVER);
    }

    /** Whether this reading came to {@code e} since {@code before}, and what that said stands. */
    boolean readSince(int before, Hir.Expr e) {
        return cameTo.getOrDefault(e, 0) > before;
    }

    /** Says that what this reading takes {@code name} as is of nothing that says its type. */
    void leavesUnsaid(BindingId name) {
        unsaid.add(name);
    }

    /** The functions bound in {@code definition} whose type no reader of it has a say in. */
    Set<BindingId> settledIn(LeftToReaders.Definition definition) {
        Set<BindingId> left = leftToReaders(definition).names();
        return Stream.concat(ofItsOwn.keySet().stream(),
                        standing.keySet().stream().filter(each -> !left.contains(each)))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** What is bound in {@code definition} whose type what a reader says may reach, or rests on a
     *  function or a name nothing here says the type of. */
    private LeftToReaders leftToReaders(LeftToReaders.Definition definition) {
        return leftToReaders(definition, unsaid.size());
    }

    /** The same, of the {@linkplain #unsaid names} only the first {@code names} being so. */
    private LeftToReaders leftToReaders(LeftToReaders.Definition definition, int names) {
        return leftToReaders(definition, Stream.concat(unsaid.stream().limit(names),
                standing.entrySet().stream().filter(each -> !each.getValue().known())
                        .map(Map.Entry::getKey)).collect(Collectors.toSet()));
    }

    private LeftToReaders leftToReaders(LeftToReaders.Definition definition,
                                        Set<BindingId> unknown) {
        // Asked of a body that is read, so what one names is the same each time.
        Map<BindingId, Optional<Standing>> found = new HashMap<>();
        return LeftToReaders.in(definition, unknown,
                each -> namedBy(each, found) instanceof Standing function
                        ? function.li().binder().id() : null, this::cameTo);
    }

    /** Whether the body is to be read at all that a reading before was, and so would be without end.
     *  Cases only grow, so it is asked where one takes functions. */
    private boolean comesBack() {
        return settled.values().stream().flatMap(List::stream)
                        .anyMatch(OneTypeForABinding::holdsAFunction)
                && !readAt.add(new ReadAt(Map.copyOf(settled), Set.copyOf(ofNoType),
                        List.of(cameToOne.size(), namedApart.size(), foundLost.size(),
                                settledAgain.size(), ofWhatAllAre.size()), goingOn));
    }

    /**
     * Whether reading the body again comes to an end ({@link Fillings}). A function that is of
     * no type, being given what it answers inside something more, is refused where it is used. A
     * body refused before it was used is refused for that.
     */
    private boolean comesToAnEnd() {
        if (comesBack()) {
            Use use = uses.values().stream().filter(each -> !each.read()
                    && settled.get(each.function()).stream()
                            .anyMatch(OneTypeForABinding::holdsAFunction)).findFirst().orElse(null);
            if (use == null) {
                return false;
            }
            throw atTwoTypes(use, shown(settled.get(use.function())), shown(use.given()));
        }
        int before = came.size();
        settled.forEach((function, takes) -> {
            for (int i = 0; i < takes.size(); i++) {
                if (known(takes.get(i))) {
                    came.put(new Parameter(function, i), takes.get(i));
                }
            }
        });
        List<Type> now = List.copyOf(came.values());
        if (came.size() > before) {
            fillings = Fillings.since(now);
            return true;
        }
        if (!fillings.haveNoEnd(now)) {
            fillings = fillings.and(now);
            return true;
        }
        int goesOn = IntStream.range(0, now.size())
                .filter(i -> Fillings.fills(fillings.now().get(i), now.get(i)))
                .findFirst().orElseThrow();
        BindingId function = List.copyOf(came.keySet()).get(goesOn).function();
        Use use = uses.values().stream().filter(each -> each.function().equals(function))
                .findFirst().orElse(null);
        if (use == null) {
            return false;
        }
        throw atTwoTypes(use, Type.show(fillings.now().get(goesOn)), Type.show(now.get(goesOn)));
    }

    /** The type of each function bound here that is of one and that no declaration writes, by the
     *  binding holding it, with what its body does not read taking. */
    Map<BindingId, Hir.FnType> types() {
        Map<BindingId, Hir.FnType> types = new LinkedHashMap<>(ofItsOwn);
        Map.copyOf(standing).forEach((binding, function) -> {
            if (!function.known()) {
                return;
            }
            Type answers;
            // Asking what one answers may read its body, which is no reading of the body around it.
            Runnable unread = writtenOver.mark();
            try {
                answers = answers(function, function.takes());
            } catch (CompileException | Unanswerable _) {
                return;
            } finally {
                unread.run();
            }
            Type.FnOf type = new Type.FnOf(function.takes(), answers);
            if (isOfOne(type)) {
                types.put(binding, written(function, type, function.li().pos()));
            }
        });
        return Collections.unmodifiableMap(types);
    }

    /** Whether {@code type} is one with nothing in it left to be known or decided. */
    private static boolean isOfOne(Type type) {
        return known(type) && !Type.mentions(type, each -> each instanceof Type.Open);
    }

    /** {@code type}, which {@code function} is of, written with what its body was found not to read
     *  taking, and the same of the function that one answers. */
    private Hir.FnType written(Standing function, Type.FnOf type, SourcePos pos) {
        Set<List<Type>> not = function == null ? Set.of()
                : function.alone().entrySet().stream()
                        .filter(each -> each.getValue().failed() != null
                                && each.getKey().stream().allMatch(OneTypeForABinding::isOfOne))
                        .map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        Hir.RetType answers = type.result() instanceof Type.FnOf inner
                ? Hir.RetType.of(List.of(written(function == null ? null
                        : answeredBy(function), inner, pos)), pos)
                : Hir.RetType.of(type.result(), pos);
        return new Hir.FnType(type.params().stream()
                .map(each -> Hir.RetType.of(each, pos)).toList(), answers, not, pos);
    }

    /** The functions standing as values here, but for those of {@code but}, that a use gives anything
     *  but what they take. A copy of one at each use would be read at another type at each. What is
     *  given while its type is yet to be said is not known to be another. */
    List<Hir.LetIn> givenMoreThanOne(Set<BindingId> but) {
        Set<BindingId> apart = new HashSet<>();
        for (Use use : uses.values()) {
            List<Type> takes = settled.getOrDefault(use.function(), List.of());
            if (!use.read() && IntStream.range(0, Math.min(takes.size(), use.given().size()))
                    .anyMatch(i -> known(use.given().get(i))
                            && !isWhereItHoldsAnything(use.given().get(i), takes.get(i)))) {
                apart.add(use.function());
            }
        }
        return standing.values().stream().map(Standing::li)
                .filter(li -> apart.contains(li.binder().id()) && !but.contains(li.binder().id()))
                .toList();
    }

    /** Whether {@code given} is {@code takes} at every position it holds a value at. */
    private static boolean isWhereItHoldsAnything(Type given, Type takes) {
        return given.equals(takes) || given instanceof Type.Nothing || given instanceof Type.Never
                || Type.everyPaired(given, takes, OneTypeForABinding::isWhereItHoldsAnything);
    }

    private boolean covers(List<Type> takes, List<Type> given) {
        return takes.size() == given.size() && IntStream.range(0, given.size())
                .allMatch(i -> !known(given.get(i))
                        || TypeOps.assignable(given.get(i), takes.get(i), kinds, sums));
    }

    /** The binding of a function whose uses do not say what it takes, or null where there is none.
     *  Where the body was {@code refused}, one that was used is not among them: what is wrong there
     *  is what it was given. */
    Hir.LetIn ofNoKnownType(boolean refused) {
        return standing.values().stream()
                .filter(each -> !ofATypeTaking(each.li().binder().id(), each.takes()).stream()
                        .allMatch(OneTypeForABinding::known))
                .map(Standing::li)
                .filter(li -> !refused || uses.values().stream().noneMatch(use ->
                        !use.read() && use.function().equals(li.binder().id())))
                .findFirst().orElse(null);
    }

    private static String shown(List<Type> types) {
        return types.stream().map(Type::show).collect(Collectors.joining(", "));
    }
}
