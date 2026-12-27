package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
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
 * function takes for all that is known ({@link #given}). What one use widens, every use
 * after it is read at, and what that answers is given on; where one was read before that, the body
 * is read again ({@link #toReadAgain}). So what a use answers is what the function answers, and not
 * what a copy of it would have at that use alone.
 */
final class OneTypeForABinding {

    private final DeclarationKinds kinds;
    private final SumCases sums;
    /** What the uses met so far, in this reading and those before it, say each function takes. It
     *  holds no fewer cases as they are met. */
    private final Map<BindingId, List<Type>> settled = new LinkedHashMap<>();
    /** What each function took by the end of the reading before this one, which it takes at least. */
    private Map<BindingId, List<Type>> before = Map.of();
    /** What the uses in this reading gave a parameter, those that {@link #parted} apart. What it is
     *  settled as does not say which names were among them, and a use in a function read since at
     *  more is none that a reading before this one can speak for. */
    private final Map<Parameter, Set<Type>> gave = new HashMap<>();
    /** The parameters {@linkplain #settledByAnotherName settled again} by a reading of the whole
     *  body, and those by one going on past what it is refused for. */
    private final Set<Parameter> settledAgainByAll = new HashSet<>();
    private final Set<Parameter> settledAgainGoingOn = new HashSet<>();
    /** What uses in this reading gave a parameter that does not go with those. Beside a use met
     *  after it, it may. */
    private final Map<Parameter, Set<Type>> parted = new HashMap<>();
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
    /** The function having no one type over its uses that the body is refused for, or null. */
    private BindingId refusedFor;
    private boolean anyLambda;
    private int onlyAtMore;
    private int wentPast;
    private boolean goingOn;
    /** Whether a function came to take more in this reading, or in the refused one it goes on
     *  from. */
    private boolean learned;
    /** What this reading of the body wrote over in what is above. */
    private final WrittenOver writtenOver = new WrittenOver();
    /** What this reading of the body said here, in the order it did, each as what says it again. */
    private final List<Runnable> said = new ArrayList<>();
    private boolean sayingAgain;
    private ApplicationsRead applications = new ApplicationsRead(this);

    OneTypeForABinding(DeclarationKinds kinds, SumCases sums) {
        this.kinds = kinds;
        this.sums = sums;
    }

    private record Parameter(BindingId function, int position) {}

    /** A use of what {@code function} binds at {@code at}, giving it {@code given}. Where it is
     *  {@code read}, that is what the function was read as taking there. */
    private record Use(BindingId function, String name, List<Type> given, boolean read,
                       SourcePos at) {}

    /** The function {@code li} binds, standing as a value read taking {@code takes}: what
     *  {@code reader} answers its body comes to at given parameter types, each read once, and what it
     *  is refused for where the function takes those and no more ({@code alone}), if it is. */
    private record Standing(Hir.LetIn li, List<Type> takes, Function<List<Type>, Type> reader,
                            Map<At, Answered> read, Map<List<Type>, Alone> alone) {
        boolean known() {
            return takes.stream().allMatch(OneTypeForABinding::known);
        }
    }

    /** What a body is read taking, and whether that goes on past what it is refused for. */
    private record At(List<Type> takes, boolean goingOn) {}

    /** What a body answered where it was read, what says again all that reading it said here, and
     *  whether that is said here now. */
    private static final class Answered {
        private final Type type;
        private final Runnable again;
        private final boolean onlyAtMore;
        private final boolean wentPast;
        private boolean said;

        private Answered(Type type, Runnable again, boolean onlyAtMore, boolean wentPast) {
            this.type = type;
            this.again = again;
            this.onlyAtMore = onlyAtMore;
            this.wentPast = wentPast;
        }
    }

    /** What the body of {@code function} comes to taking {@code takes}. It is read at that once, and
     *  what reading it said here is said wherever it answers: a part of the body whose reading is
     *  dropped may be where it was read. */
    private Type answers(Standing function, List<Type> takes) {
        At at = new At(takes, goingOn);
        Answered answered = function.read().get(at);
        if (answered == null) {
            int before = said();
            int more = onlyAtMore;
            int past = wentPast;
            Type type = function.reader().apply(takes);
            answered = new Answered(type, saidSince(before), onlyAtMore > more, wentPast > past);
            function.read().put(at, answered);
            saidHere(answered);
        } else {
            says(answered);
        }
        return answered.type;
    }

    /** Says what reading {@code answered} said, once. What was said is held as the parts of it or,
     *  where they are said already, as that they are to be, and never as both: what says it all
     *  again would say each part twice, and twice again for each reading that one stands in. That it
     *  does not read as it is given is said each time, being so of whatever it is part of. */
    private void says(Answered answered) {
        if (answered.said) {
            saying(() -> says(answered));
            if (answered.onlyAtMore) {
                countOnlyAtMore();
            }
            if (answered.wentPast) {
                countGoingPast();
            }
        } else {
            answered.again.run();
            saidHere(answered);
        }
    }

    private void saidHere(Answered answered) {
        answered.said = true;
        writtenOver.wrote(() -> answered.said = false);
    }

    /** Whether the body of a function {@code reads} taking something and no more, and what it is
     *  {@code refused} for where that is known. */
    private record Alone(boolean reads, CompileException refused) {}

    /** Begins a reading of the body: one that stops at what it refuses, or one that is
     *  {@code goingOn} past it to find what every use gives. */
    void read(boolean goingOn) {
        uses.clear();
        named.clear();
        standing.clear();
        ofItsOwn.clear();
        gave.clear();
        parted.clear();
        before = Map.copyOf(settled);
        anyLambda = false;
        learned = goingOn && learned;
        this.goingOn = goingOn;
        writtenOver.keep();
        said.clear();
        applications = new ApplicationsRead(this);
    }

    /** What the applications of the body were read as in this reading of it. */
    ApplicationsRead applications() {
        return applications;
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
        if (!sayingAgain) {
            applications.asks(function);
        }
    }

    /** All an answer about one function is read off: what its uses so far say it {@code takes},
     *  what they {@code gave} it at each parameter and what of that {@code parted} from the rest,
     *  and what it stands as a value {@code taking}, or null where it does not. */
    record Known(List<Type> takes, List<Set<Type>> gave, List<Set<Type>> parted,
                 List<Type> standing) {}

    /** What is known of the function {@code binding} binds. */
    Known known(BindingId binding) {
        List<Type> takes = settled.getOrDefault(binding, List.of());
        Standing value = standing.get(binding);
        return new Known(takes, atEach(binding, takes.size(), gave),
                atEach(binding, takes.size(), parted), value == null ? null : value.takes());
    }

    private static List<Set<Type>> atEach(BindingId binding, int parameters,
                                          Map<Parameter, Set<Type>> of) {
        return IntStream.range(0, parameters)
                .mapToObj(i -> of.getOrDefault(new Parameter(binding, i), Set.of())).toList();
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

    /** Says that a part of the body was gone on past, refused. */
    void goesPast() {
        saying(this::goesPast);
        countGoingPast();
    }

    private void countGoingPast() {
        wentPast++;
        writtenOver.wrote(() -> wentPast--);
    }

    /** How many parts of the body were gone on past so far. A function read with one of those in it
     *  does not read at what it was given. */
    int wentPast() {
        return wentPast;
    }

    /** Whether this reading met a function whose uses say what it takes. */
    boolean anyLambda() {
        return anyLambda;
    }

    /** What the uses met so far say the function {@code binding} holds takes: {@link Type#NEVER} at
     *  each of its {@code arity} parameters they say nothing of. */
    List<Type> takes(BindingId binding, int arity) {
        anyLambda = true;
        return IntStream.range(0, arity).mapToObj(i -> given(binding, i, Type.NEVER)).toList();
    }

    /**
     * What the function {@code binding} holds takes at {@code position}, now that a use gives it
     * {@code given} there: what that comes to with all that uses gave it before
     * ({@link OneTypeForAVariable}). Where it does not go with those, {@code given}, and nothing is
     * settled by it until what is given after it has them go together; nor by what is itself still
     * to be known ({@link #known}).
     */
    Type given(BindingId binding, int position, Type given) {
        asks(binding);
        saying(() -> given(binding, position, given));
        anyLambda = true;
        List<Type> takes = settled.getOrDefault(binding, List.of());
        Type took = position < takes.size() ? takes.get(position) : Type.NEVER;
        if (position >= takes.size()) {
            settle(binding, position, Type.NEVER);
        }
        if (!known(given)) {
            return (known(took) && TypeOps.assignable(given, took, kinds, sums)) ? took : given;
        }
        Parameter parameter = new Parameter(binding, position);
        Set<Type> with = new LinkedHashSet<>(gave.getOrDefault(parameter, Set.of()));
        boolean more = with.add(given);
        Type least = tookBefore(parameter);
        if (took.equals(given)
                || (known(least) && TypeOps.assignable(given, least, kinds, sums))) {
            if (more) {
                writtenOver.write(gave, parameter, with);
            }
            return took;
        }
        if (known(least)) {
            with.add(least);
        }
        Set<Type> apart = parted.getOrDefault(parameter, Set.of());
        Set<Type> every = new LinkedHashSet<>(with);
        every.addAll(apart);
        Type now = comeTo(every);
        if (now == null && !apart.isEmpty()) {
            every = with;
            now = comeTo(with);
        } else if (now != null && !apart.isEmpty()) {
            writtenOver.write(parted, parameter, null);
        }
        if (now == null) {
            Set<Type> parts = new LinkedHashSet<>(apart);
            if (parts.add(given)) {
                writtenOver.write(parted, parameter, parts);
            }
            return given;
        }
        writtenOver.write(gave, parameter, every);
        if (!now.equals(took)) {
            settle(binding, position, now);
            if (!learned) {
                learned = true;
                writtenOver.wrote(() -> learned = false);
            }
        }
        return now;
    }

    /** What {@code parameter} took by the end of the reading before this one, or {@link Type#NEVER}
     *  where nothing was said of it. */
    private Type tookBefore(Parameter parameter) {
        List<Type> takes = before.getOrDefault(parameter.function(), List.of());
        return parameter.position() < takes.size() ? takes.get(parameter.position()) : Type.NEVER;
    }

    /**
     * Settles again each parameter that what this reading gave it comes to another name of, and
     * answers whether there was one. What a function was given while another was read at less than
     * it takes may have named a sum that no use of it does. Each is settled so once by readings of
     * the whole body, and once by those going on past what it is refused for, which may have met
     * fewer of the uses; so there is an end to it.
     */
    private boolean settledByAnotherName() {
        Set<Parameter> settledAgain = goingOn ? settledAgainGoingOn : settledAgainByAll;
        boolean again = false;
        for (Map.Entry<Parameter, Set<Type>> each : gave.entrySet()) {
            Parameter parameter = each.getKey();
            Type took = settled.get(parameter.function()).get(parameter.position());
            Type now = comeTo(each.getValue());
            if (now != null && !now.equals(took)
                    && TypeOps.assignable(now, took, kinds, sums)
                    && TypeOps.assignable(took, now, kinds, sums)
                    && settledAgain.add(parameter)) {
                settle(parameter.function(), parameter.position(), now);
                again = true;
            }
        }
        return again;
    }

    /** The one type values of all of {@code given} come to, or null where there is none. */
    private Type comeTo(Set<Type> given) {
        if (given.size() == 1) {
            return given.iterator().next();
        }
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(given.stream()
                .map(each -> new OneTypeForAVariable.Reading(each, false, 0)).toList(), kinds, sums);
        return answer.disagrees() == null ? answer.type() : null;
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
     *  {@code answers} where it is read taking anything else. */
    void standsTaking(Hir.LetIn li, List<Type> takes, Function<List<Type>, Type> answers) {
        Hir.Binder binder = li.binder();
        stands(new Standing(li, takes, answers, new HashMap<>(), new HashMap<>()));
        use(binder.id(), new Use(binder.id(), binder.name(), takes, true,
                binder.pos()));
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
        return switch (read) {
            case Hir.Var.Denoting v when v.denotes() instanceof ValueName.Local local ->
                    standing.get(named.getOrDefault(local.id(), local.id()));
            case Hir.Apply call -> namedBy(call.function()) instanceof Standing function
                    ? answeredBy(function.li().value()) : null;
            default -> null;
        };
    }

    /** The function that the function {@code value} is answers, where its body ends in the name of
     *  one ({@link FunctionsAnswered}) and this reading read that body, or null. */
    private Standing answeredBy(Hir.Expr value) {
        if (value instanceof Hir.Block block) {
            return endsIn(block.body());
        }
        Standing named = namedBy(value);
        return named != null ? answeredBy(named.li().value())
                : first(Elaborator.answeredBy(value), this::answeredBy);
    }

    private Standing endsIn(Hir.Expr body) {
        Standing named = namedBy(body);
        return named != null ? named : first(Elaborator.answeredBy(body), this::endsIn);
    }

    private static Standing first(List<Hir.Expr> of, Function<Hir.Expr, Standing> each) {
        return of.stream().map(each).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** The value of the function {@code read} names, where its uses say what it takes, and null
     *  where it names none. What it is bound at is what the uses met so far come to, and one more
     *  may have it be more, so that is not a type it has whatever it is given to. */
    Hir.Expr valueNamed(Hir.Expr read) {
        Standing function = namedBy(read);
        return function == null ? null : function.li().value();
    }

    /**
     * Says a function standing as a value is given what {@code gives} answers where {@code read}
     * reads it.
     *
     * <p>Answers what the function answers there: read at what it takes for all that is known, or
     * at what it is given where that does not take it. Null where
     * that is what it was read taking and so what it stands as, or {@code read} is no such
     * function. Refused where that is another number of arguments than the function is written
     * with.
     */
    Type givenTo(Hir.Expr read, Supplier<List<Type>> gives) {
        Standing function = namedBy(read);
        return function == null ? null : givenTo(function, read.pos(), gives);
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
        Type answers = Elaborator.saysWhatIsGiven(wanted.params())
                ? givenTo(function, at, wanted::params) : null;
        if (!(wanted.result() instanceof Type.FnOf inner)) {
            return answers;
        }
        Type answered = handedOver(answeredBy(function.li().value()), at, inner);
        return answered == null ? answers : Type.fn(inner.params(), answered);
    }

    private Type givenTo(Standing function, SourcePos at, Supplier<List<Type>> gives) {
        asks(function.li().binder().id());
        List<Type> given = gives.get();
        Hir.Binder binder = function.li().binder();
        boolean fits = given.size() == function.takes().size();
        use(new Object(), new Use(binder.id(), binder.name(),
                fits ? given : function.takes(), false, at));
        if (!fits) {
            throw CompileException.of(Diagnostic.at(at)
                    .say(new HelperMessage.TheLambdaIsAppliedWithAnotherNumberOfArguments(
                            String.valueOf(function.takes().size()),
                            String.valueOf(given.size())))
                    .build());
        }
        List<Type> takes = given(binder.id(), given);
        if (!takes.equals(given) && !readAlone(function, given).reads()) {
            readOnlyAtMore();
        }
        return (!goingOn && function.known() && takes.equals(function.takes())) ? null
                : answers(function, takes);
    }

    /** Whether the body of {@code function} is taken where it takes {@code given} and no more. One
     *  that is only for a function in it taking more elsewhere is not. */
    private Alone readAlone(Standing function, List<Type> given) {
        return function.alone().computeIfAbsent(given, at -> {
            boolean before = goingOn;
            int onlyAtMoreBefore = onlyAtMore;
            ApplicationsRead readBefore = applications;
            Runnable unread = writtenOver.mark();
            if (goingOn) {
                // What an application is read as going on past what it is refused for is no reading
                // of it here, nor the other way round.
                goingOn = false;
                applications = new ApplicationsRead(this);
            }
            try {
                Objects.requireNonNull(function.reader().apply(at));
                return new Alone(onlyAtMore == onlyAtMoreBefore, null);
            } catch (CompileException refused) {
                return new Alone(false, refused);
            } catch (Unanswerable _) {
                return new Alone(false, null);
            } finally {
                unread.run();
                goingOn = before;
                applications = readBefore;
            }
        });
    }

    private void readOnlyAtMore() {
        saying(this::readOnlyAtMore);
        countOnlyAtMore();
    }

    private void countOnlyAtMore() {
        onlyAtMore++;
        writtenOver.wrote(() -> onlyAtMore--);
    }

    /** How many uses so far gave a function what its body does not read at, the function taking more
     *  for what another use gave it. What is read with one of those in it reads at what it was given
     *  only because of that other use. */
    int onlyAtMore() {
        return onlyAtMore;
    }

    /**
     * Whether the body is to be read again, a function having come to take more after it was read
     * somewhere at less. Where the body was refused, a function having come to take more at all is
     * enough: what was refused was read as nothing, so no use says it was read at less. Only where
     * none has are the uses what they are, and one that what the function takes does not cover is
     * refused: before that it may itself have been given what a function read at too little
     * answered.
     */
    boolean toReadAgain() {
        if ((goingOn ? learned : uses.values().stream().anyMatch(this::readAtLess))
                || settledByAnotherName()) {
            return comesToAnEnd();
        }
        for (Use use : uses.values()) {
            List<Type> takes = settled.getOrDefault(use.function(), List.of());
            if (!covers(takes, use.given())) {
                throw atTwoTypes(use, shown(takes), shown(use.given()));
            }
        }
        return false;
    }

    private CompileException atTwoTypes(Use use, String takes, String given) {
        refusedFor = use.function();
        return CompileException.of(Diagnostic.at(use.at())
                .say(new HelperMessage.TheFunctionIsAppliedAtTwoTypes(
                        HelperInliner.asWritten(use.name()), takes, given))
                .build());
    }

    /** Whether the body is refused for a function it binds having no one type over its uses. */
    boolean refusedOne() {
        return refusedFor != null;
    }

    /**
     * What {@code body}, {@code refused} here, is refused for whatever a reader of its definition
     * says, or null where there is no such thing.
     *
     * <p>All a reader says is what a function the body answers is applied to. A function which that
     * does not reach ({@link LeftToReaders}) is given all it ever is in the body itself: that its
     * uses do not go together, or that its body does not read at what they come to, is settled
     * here.
     */
    CompileException refusedWhateverIsSaid(Hir.Expr body, CompileException refused) {
        Set<BindingId> left = leftToReaders(body);
        if (refusedFor != null && !left.contains(refusedFor)) {
            return refused;
        }
        for (Standing function : List.copyOf(standing.values())) {
            if (!left.contains(function.li().binder().id())
                    && readAlone(function, function.takes()).refused()
                            instanceof CompileException here) {
                return here;
            }
        }
        return null;
    }

    /** The functions bound in {@code body} whose type no reader of its definition has a say in. */
    Set<BindingId> settledIn(Hir.Expr body) {
        Set<BindingId> left = leftToReaders(body);
        return Stream.concat(ofItsOwn.keySet().stream(),
                        standing.keySet().stream().filter(each -> !left.contains(each)))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** What is bound in {@code body} whose type what is said of the functions it answers may
     *  reach, or rests on a function nothing here says the type of. */
    private Set<BindingId> leftToReaders(Hir.Expr body) {
        Set<BindingId> from = reachedByWhatIsAnswered(body);
        standing.forEach((binding, function) -> {
            if (!function.known()) {
                from.add(binding);
            }
        });
        return LeftToReaders.in(body, from, each -> namedBy(each) instanceof Standing function
                ? function.li().binder().id() : null);
    }

    /** The functions bound in {@code body} that one it answers may apply. */
    private Set<BindingId> reachedByWhatIsAnswered(Hir.Expr body) {
        List<Hir.Expr> answered = new ArrayList<>();
        Deque<Hir.Expr> toRead = new ArrayDeque<>(List.of(body));
        while (!toRead.isEmpty()) {
            Hir.Expr e = toRead.pop();
            if (e instanceof Hir.Block || namedBy(e) != null) {
                answered.add(e);
            } else {
                toRead.addAll(Elaborator.answeredBy(e));
            }
        }
        return reachedFrom(answered);
    }

    /** The functions standing as values here that {@code from} names, or the body of one it names
     *  does. */
    private Set<BindingId> reachedFrom(List<Hir.Expr> from) {
        Set<BindingId> reached = new LinkedHashSet<>();
        Deque<Hir.Expr> toRead = new ArrayDeque<>(from);
        while (!toRead.isEmpty()) {
            Hir.Expr e = toRead.pop();
            if (e instanceof Hir.Var.Denoting && namedBy(e) instanceof Standing function
                    && reached.add(function.li().binder().id())) {
                toRead.push(function.li().value());
            }
            Hir.forEachChild(e, toRead::push);
        }
        return reached;
    }

    /**
     * Whether reading the body again comes to an end ({@link Fillings}). A function that is of
     * no type, being given what it answers inside something more, is refused where it is used. A
     * body refused before it was used is refused for that.
     */
    private boolean comesToAnEnd() {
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
                        .filter(each -> !each.getValue().reads()
                                && each.getKey().stream().allMatch(OneTypeForABinding::isOfOne))
                        .map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        Hir.RetType answers = type.result() instanceof Type.FnOf inner
                ? Hir.RetType.of(List.of(written(function == null ? null
                        : answeredBy(function.li().value()), inner, pos)), pos)
                : Hir.RetType.of(type.result(), pos);
        return new Hir.FnType(type.params().stream()
                .map(each -> Hir.RetType.of(each, pos)).toList(), answers, not, pos);
    }

    /** The functions standing as values here, but for those of {@code but}, that a use gives anything
     *  but what they take. A copy of one at each use would be read at another type at each. */
    List<Hir.LetIn> givenMoreThanOne(Set<BindingId> but) {
        Set<BindingId> apart = new HashSet<>();
        for (Use use : uses.values()) {
            List<Type> takes = settled.getOrDefault(use.function(), List.of());
            if (!use.read() && IntStream.range(0, Math.min(takes.size(), use.given().size()))
                    .anyMatch(i -> !isWhereItHoldsAnything(use.given().get(i), takes.get(i)))) {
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
        return standing.values().stream().filter(each -> !each.known())
                .map(Standing::li)
                .filter(li -> !refused || uses.values().stream().noneMatch(use ->
                        !use.read() && use.function().equals(li.binder().id())))
                .findFirst().orElse(null);
    }

    /** Whether a function came to take more after this reading read it at {@code use}. */
    private boolean readAtLess(Use use) {
        List<Type> takes = settled.getOrDefault(use.function(), List.of());
        return use.read() && IntStream.range(0, Math.min(takes.size(), use.given().size()))
                .anyMatch(i -> !use.given().get(i).equals(takes.get(i))
                        && TypeOps.assignable(use.given().get(i), takes.get(i), kinds, sums));
    }

    private static String shown(List<Type> types) {
        return types.stream().map(Type::show).collect(Collectors.joining(", "));
    }
}
