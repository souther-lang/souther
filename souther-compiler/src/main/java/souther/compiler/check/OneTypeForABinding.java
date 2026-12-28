package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.diag.CompileException;
import souther.compiler.diag.Diagnostic;
import souther.compiler.diag.SourcePos;
import souther.compiler.diag.msg.HelperMessage;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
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
    /** The parameters that took the cases of a sum under its name until a use gave them under
     *  another, and those of them this was {@linkplain #settledByAnotherName acted on} for. */
    private final Map<Parameter, Boolean> lost = new HashMap<>();
    private final Set<Parameter> foundLost = new HashSet<>();
    /** Whether every function was settled under no name since the last of those was. */
    private boolean noneLeftOver;
    /** What was {@linkplain #settledByAnotherName settled again}, and by which readings. */
    private final Set<Again> settledAgain = new HashSet<>();
    /** The two names of one sum that each parameter was found to be given. */
    private final Map<Named, Boolean> namedApart = new HashMap<>();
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
    /** The parts of the body this reading went on past, refused, in the order it did. */
    private final List<Refusal> refusals = new ArrayList<>();
    /** When this reading last came to each expression it went on to, counted in {@link #comings}. */
    private final Map<Hir.Expr, Integer> cameTo = new IdentityHashMap<>();
    private int comings;
    /** The names bound over a part this reading went on to with nothing saying their type, in the
     *  order it did. */
    private final Set<BindingId> unsaid = new LinkedHashSet<>();
    /** The function having no one type over its uses that the body is refused for, or null. */
    private BindingId refusedFor;
    private boolean anyLambda;
    private boolean goingOn;
    /** Whether what is being read is read {@linkplain #alone alone}. */
    private boolean alone;
    /** Whether a function came to take more in this reading, or in the refused one it goes on
     *  from. */
    private boolean learned;
    /** What this reading of the body wrote over in what is above. */
    private final WrittenOver writtenOver = new WrittenOver();
    /** What this reading of the body said here, in the order it did, each as what says it again. */
    private final List<Runnable> said = new ArrayList<>();
    private boolean sayingAgain;
    private ApplicationsRead applications = new ApplicationsRead(this);
    private ApplicationsRead applicationsAlone = new ApplicationsRead(this);

    OneTypeForABinding(DeclarationKinds kinds, SumCases sums) {
        this.kinds = kinds;
        this.sums = sums;
    }

    private record Parameter(BindingId function, int position) {}

    private record Named(Parameter parameter, Type least, Type given) {}

    /** {@code parameter} settled again by a reading of the whole body, or by one going on past what
     *  that is refused for. */
    private record Again(Parameter parameter, boolean goingOn) {}

    /** The part {@code at} of a body {@code refused}, and how many names were {@link #unsaid} by
     *  then. Those bound in it are so for its being refused, and are not why. */
    private record Refusal(Hir.Expr at, CompileException refused, int unsaid) {}

    /** A use of what {@code function} binds at {@code at}, giving it {@code given}. Where it is
     *  {@code read}, that is what the function was read as taking there. */
    private record Use(BindingId function, String name, List<Type> given, boolean read,
                       SourcePos at) {}

    /** The function {@code li} binds, standing as a value read taking {@code takes}: what
     *  {@code reader} answers its body comes to at given parameter types, each read once, and the
     *  same read {@link #alone}. */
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
        private boolean said;

        private Answered(Type type, Runnable again) {
            this.type = type;
            this.again = again;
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
            Type type = function.reader().apply(takes);
            answered = new Answered(type, saidSince(before));
            function.read().put(at, answered);
            saidHere(answered);
        } else {
            says(answered);
        }
        return answered.type;
    }

    /** Says what reading {@code answered} said, once. What was said is held as the parts of it or,
     *  where they are said already, as that they are to be, and never as both: what says it all
     *  again would say each part twice, and twice again for each reading that one stands in. */
    private void says(Answered answered) {
        if (answered.said) {
            saying(() -> says(answered));
        } else {
            answered.again.run();
            saidHere(answered);
        }
    }

    private void saidHere(Answered answered) {
        answered.said = true;
        writtenOver.wrote(() -> answered.said = false);
    }

    /** What the body of a function {@code answers} taking something, read {@link #alone}, or why it
     *  does not read there. */
    private record Alone(Type answers, RuntimeException failed) {
        boolean reads() {
            return failed == null;
        }
    }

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
        refusals.clear();
        cameTo.clear();
        unsaid.clear();
        applications = new ApplicationsRead(this);
        applicationsAlone = new ApplicationsRead(this);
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
        if (alone) {
            return reading.get();
        }
        boolean before = goingOn;
        ApplicationsRead readBefore = applications;
        Runnable unread = writtenOver.mark();
        alone = true;
        goingOn = false;
        applications = applicationsAlone;
        try {
            return reading.get();
        } finally {
            unread.run();
            alone = false;
            goingOn = before;
            applications = readBefore;
        }
    }

    /** Whether reading a part of the body now may come to anything but reading it {@link #alone}. */
    boolean readsWithTheRest() {
        return !alone && !standing.isEmpty();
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

    private static final Known NOTHING_OF_THE_REST =
            new Known(List.of(), List.of(), List.of(), null);

    /** What is known of the function {@code binding} binds. What is read {@link #alone} is told
     *  none of it. */
    Known known(BindingId binding) {
        if (alone) {
            return NOTHING_OF_THE_REST;
        }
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
     * to be known ({@link #known}). Read {@link #alone}, it takes {@code given}.
     */
    Type given(BindingId binding, int position, Type given) {
        if (alone) {
            anyLambda = true;
            return given;
        }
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
        if (took.equals(given) || (known(least) && TypeOps.assignable(given, least, kinds, sums)
                && !namesAnother(parameter, least, given))) {
            if (more) {
                writtenOver.write(gave, parameter, with);
            }
            return took;
        }
        Set<Type> apart = parted.getOrDefault(parameter, Set.of());
        Set<Type> every = new LinkedHashSet<>(with);
        every.addAll(apart);
        Type now = comeTo(every, least);
        if (now == null && !apart.isEmpty()) {
            every = with;
            now = comeTo(with, least);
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
            if (known(took) && losesItsName(took, now)) {
                writtenOver.write(lost, parameter, true);
            }
            if (!learned) {
                learned = true;
                writtenOver.wrote(() -> learned = false);
            }
        }
        return now;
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
        Type both = comeTo(Set.of(given), least);
        Named named = new Named(parameter, least, given);
        if (given.equals(both) || least.equals(both) || namedApart.containsKey(named)) {
            return false;
        }
        writtenOver.write(namedApart, named, true);
        return true;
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
            Type now = comeTo(given);
            if (now != null && TypeOps.assignable(now, took, kinds, sums)
                    && isAnotherNameOf(now, took)) {
                named.put(parameter, now);
            }
        });
        if (foundLost.addAll(lost.keySet())) {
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

    /** The same, of what was {@code given} and {@code least}, where that is known. */
    private Type comeTo(Set<Type> given, Type least) {
        Set<Type> with = new LinkedHashSet<>(given);
        if (known(least)) {
            with.add(least);
        }
        return comeTo(with);
    }

    /** The one type values of all of {@code given} come to, or null where there is none. */
    private Type comeTo(Set<Type> given) {
        if (given.size() == 1) {
            return byWhatTakesItAll(given.iterator().next());
        }
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(given.stream()
                .map(each -> new OneTypeForAVariable.Reading(each, false, 0)).toList(), kinds, sums);
        return answer.disagrees() == null ? byWhatTakesItAll(answer.type()) : null;
    }

    /** {@code type} with each union in it of one sum and what that sum takes, as branches answering
     *  those come to, as the sum. A union of others is as it was, and so is one of two sums of the
     *  same cases, which says that both were named. */
    private Type byWhatTakesItAll(Type type) {
        if (!(type instanceof Type.Union union)) {
            return Type.mapChildren(type, this::byWhatTakesItAll);
        }
        OneTypeForAVariable.Answer answer = OneTypeForAVariable.of(union.members().stream()
                .map(each -> new OneTypeForAVariable.Reading(Type.ref(each), false, 0)).toList(),
                kinds, sums);
        return (answer.disagrees() == null && answer.type() instanceof Type.Ref) ? answer.type()
                : type;
    }

    /** {@code type} with each sum in it as the cases it holds, under no name. */
    private Type byItsCases(Type type) {
        return TypeOps.isDataLike(type)
                ? TypeOps.caseSetType(new LinkedHashSet<>(
                        AtomSpace.subjectAtoms(type, kinds, sums)))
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
        List<Type> given = gives.get().stream().map(this::byWhatTakesItAll).toList();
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
        if (alone) {
            Alone answered = readAlone(function, takes);
            if (!answered.reads()) {
                throw answered.failed();
            }
            return answered.answers();
        }
        if (!takes.equals(given)) {
            // What it is found not to read taking is written with its type.
            readAlone(function, given);
        }
        return (!goingOn && function.known() && takes.equals(function.takes())) ? null
                : answers(function, takes);
    }

    /** What {@code function} answers taking {@code given}, read {@link #alone}. */
    private Alone readAlone(Standing function, List<Type> given) {
        Alone before = function.alone().get(given);
        if (before != null) {
            return before;
        }
        Alone read;
        try {
            read = new Alone(alone(() -> function.reader().apply(given)), null);
        } catch (CompileException | Unanswerable e) {
            read = new Alone(null, e);
        }
        function.alone().put(given, read);
        return read;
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
        boolean byAnotherName = settledByAnotherName();
        if (byAnotherName
                || (goingOn ? learned : uses.values().stream().anyMatch(this::readAtLess))) {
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
     * What {@code body}, refused here and read on past that, is refused for whatever a reader of
     * its definition says, or null where there is no such thing.
     *
     * <p>All a reader says is what a function the body answers is applied to. A function which that
     * does not reach ({@link LeftToReaders}) is given all it ever is in the body itself, so that its
     * uses do not go together is settled here, and so is that a part of the body it does not reach
     * does not read.
     */
    CompileException refusedWhateverIsSaid(Hir.Expr body) {
        LeftToReaders left = leftToReaders(body);
        for (Use use : uses.values()) {
            List<Type> takes = settled.getOrDefault(use.function(), List.of());
            if (!left.names().contains(use.function()) && !covers(takes, use.given())) {
                return atTwoTypes(use, shown(takes), shown(use.given()));
            }
        }
        Map<Integer, LeftToReaders> leftWhereRefused = new HashMap<>(Map.of(unsaid.size(), left));
        // One comes of what was refused before it, so the first of them is what is wrong.
        return refusals.stream().filter(each -> leftWhereRefused
                        .computeIfAbsent(each.unsaid(), names -> leftToReaders(body, names))
                        .settled(each.at()))
                .map(Refusal::refused).findFirst().orElse(null);
    }

    /** Says the part {@code at} of the body is {@code refused}, the reading going on past it. */
    void refuses(Hir.Expr at, CompileException refused) {
        refuses(new Refusal(at, refused, unsaid.size()));
    }

    private void refuses(Refusal refusal) {
        saying(() -> refuses(refusal));
        refusals.add(refusal);
        writtenOver.wrote(refusals::removeLast);
    }

    /** Says that this reading comes to {@code e}, and answers what {@link #readSince} is asked with
     *  for what it comes to after it. */
    int begins(Hir.Expr e) {
        if (goingOn) {
            writtenOver.write(cameTo, e, ++comings);
        }
        return comings;
    }

    /** Whether this reading came to {@code e} since {@code before}, and what that said stands. */
    boolean readSince(int before, Hir.Expr e) {
        return cameTo.getOrDefault(e, 0) > before;
    }

    /** Says that what this reading takes {@code name} as is of nothing that says its type. */
    void leavesUnsaid(BindingId name) {
        unsaid.add(name);
    }

    /** The functions bound in {@code body} whose type no reader of its definition has a say in. */
    Set<BindingId> settledIn(Hir.Expr body) {
        Set<BindingId> left = leftToReaders(body).names();
        return Stream.concat(ofItsOwn.keySet().stream(),
                        standing.keySet().stream().filter(each -> !left.contains(each)))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** What is bound in {@code body} whose type what is said of the functions it answers may
     *  reach, or rests on a function or a name nothing here says the type of. */
    private LeftToReaders leftToReaders(Hir.Expr body) {
        return leftToReaders(body, unsaid.size());
    }

    /** The same, of the {@linkplain #unsaid names} only the first {@code names} being so. */
    private LeftToReaders leftToReaders(Hir.Expr body, int names) {
        Set<BindingId> unknown = Stream.concat(unsaid.stream().limit(names), standing.entrySet().stream()
                .filter(each -> !each.getValue().known()).map(Map.Entry::getKey))
                .collect(Collectors.toSet());
        return LeftToReaders.in(body, unknown, each -> namedBy(each) instanceof Standing function
                ? function.li().binder().id() : null);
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
