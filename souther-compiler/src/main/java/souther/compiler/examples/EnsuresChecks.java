package souther.compiler.examples;

import souther.compiler.codegen.Backend;
import souther.compiler.codegen.JvmAbortMapping;
import souther.compiler.core.Contract;
import souther.compiler.core.EnsuresEnforcement;
import souther.compiler.execute.DeclaredEnsures;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.GeneratedClasses;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The emitted check, run over values a row or a fake's table states.
 *
 * <p>A fixture's operands are compiled and run as the module's own code, so what a row writes exists
 * in this loader as a live value — which is everything the check needs. So the clause is not read
 * here and interpreted: the same {@code $Ensures.check} that runs where the behavior answers is
 * invoked over the row's values, and what it says is what the row is told. A second reader of a
 * clause would be a second answer to what a clause means, and the two would come apart.
 *
 * <p>Whether there is a check to run is asked of the contracts, not of the loader. A class that will
 * not load is a compile that did not emit what it said it would, and taking that for "the behavior
 * declares nothing" would report a broken emission as a model with nothing to say.
 *
 * <p>The one place a check is invoked from a fixture: loading the class, spelling the call, and
 * unwrapping what reflection wraps are the same three steps wherever a stated value is held, and
 * writing them twice is two answers to how a check is called.
 *
 * <p>A caller says what it has and not what follows from it. A row that wrote a value has the
 * answer; a row that wrote a bare case name has the case it is and nothing under it. Each is handed
 * over as it stands, and which rules the declaration decides from either is worked out where the
 * check was emitted.
 *
 * <p>A behavior is named by the module that declares it and not by the word a caller writes. A
 * {@code fake} may stand in for a dependency another module declares, and what such a value has to
 * keep is that module's clause, checked by the class that module emitted. So what is held here is
 * every reachable behavior's contract under the declaration it belongs to, and the module a check is
 * loaded from is the one on the behavior. Keyed by the spelling a row writes, a borrowed dependency
 * would be held to a namesake's clause or to none.
 */
final class EnsuresChecks {

    /**
     * How the module declaring each behavior a row or a fake here may state something about holds
     * what it declares — this module's and the ones it borrows, under the declaration each is. The
     * clause rides the answer ({@link EnsuresEnforcement#contract}).
     *
     * <p>Every one of them, the ones stating nothing included, so being absent means that the
     * behavior was not read and only that. Otherwise a behavior whose module was never read would
     * answer the same as one with no {@code ensures}, and a reading that came up short would pass
     * for a model that had nothing to say.
     */
    private final Map<ValueName.Behavior, EnsuresEnforcement> held;

    private final ClassLoader loader;

    /**
     * The check of each behavior that has one, once it has been looked up.
     *
     * <p>Concurrent because one of these is the module's and a row is a thread. A row that overruns
     * its budget is abandoned rather than stopped — a pure computation reaches no interrupt point,
     * which is why every row is given a {@link FixtureReader} of its own — so a worker still inside
     * a check can be writing here while the next row's worker reads. Two workers looking one method
     * up is work done twice and nothing else; the map coming apart while they do is a failure that
     * would not reproduce.
     */
    private final Map<ValueName.Behavior, Method> found = new ConcurrentHashMap<>();

    /** The same for the check asked about a case. Kept apart from {@link #found} rather than under a
     *  spelled-together key: two questions, and a key that joined them would be a spelling to keep
     *  unique. */
    private final Map<ValueName.Behavior, Method> foundForCase = new ConcurrentHashMap<>();

    EnsuresChecks(ClassLoader loader, DeclaredEnsures declared) {
        this.loader = loader;
        this.held = declared.held();
    }

    /**
     * Whether {@code behavior} states anything of what it answers.
     *
     * <p>Answerable without applying anything, because what a behavior declares does not turn on an
     * input — {@link #contractOf} reads the name and uses the arguments only to check their number
     * against it.
     */
    boolean states(ValueName.Behavior behavior) {
        EnsuresEnforcement answer = held.get(behavior);
        return answer != null && answer.contract() != null;
    }

    /**
     * Why a check did not come to every rule holding, with what the runtime said.
     *
     * <p>Two things and not one: a rule is worked out before it is decided, and working it out may
     * end for a reason of its own. Values that did that were found neither to keep the rule nor to
     * break it.
     */
    sealed interface NotHeld {

        /** What the runtime said ended the check. */
        String why();

        /** A rule was decided, and the values break it. */
        record Broken(String why) implements NotHeld {}

        /** Working a rule out ended before it was decided. */
        record Undecided(String why) implements NotHeld {}
    }

    /**
     * What {@code behavior}'s check said of an answer of {@code answer} to {@code args}, or null
     * where every rule held — and where the behavior states nothing, which is every rule it has
     * holding.
     *
     * @throws GeneratedClassDefect where the check could not be called, which is this compiler
     *                              failing to reach its own output rather than anything about the
     *                              values. Not a {@link FixtureException}: that says a written
     *                              fixture is at fault, and a caller catching one would report a
     *                              broken emission as an author's mistake
     */
    NotHeld notHeld(ValueName.Behavior behavior, Object[] args, Object answer) {
        Contract contract = contractOf(behavior, args);
        if (contract == null) {
            return null;
        }
        return said(behavior, () -> check(behavior, contract).invoke(null, handing(args, answer)));
    }

    /**
     * What {@code behavior}'s check said of an answer that is a {@code case} to {@code args}, or
     * null where every rule it decides held.
     *
     * <p>The case and no value, which is what a row writing a bare case name wrote. What is decided
     * from that is the declaration's own answer: the rules it leaves undecided are the ones that
     * read the answer, and they are held where the behavior answers, as everything nothing wrote a
     * value for is.
     *
     * @throws GeneratedClassDefect on the same terms as {@link #notHeld}
     */
    NotHeld notHeldForCase(ValueName.Behavior behavior, Object[] args, TypeSymbol answered) {
        Contract contract = contractOf(behavior, args);
        if (contract == null) {
            return null;
        }
        String token = SoutherJvmAbi.caseTokenOf(answered).qualified();
        return said(behavior,
                () -> checkForCase(behavior, contract).invoke(null, handing(args, token)));
    }

    /**
     * Holds what a stand-in for {@code dependency} answered to {@code args} to what the dependency
     * declares, where the implementation it took the place of would have.
     *
     * <p>A stand-in owes what that implementation owed, and nothing about who calls it. A body
     * checks its own answer ({@code AtTheCallee}), and no code calling it checks it again, in its
     * module or any other — so taking the body's place takes its check, and this is then the one
     * check of the call. What Java supplies checks nothing ({@code AtEachCrossing}): every class
     * calling it, in whichever module, checks the answer where it comes back, and a stand-in running
     * that check as well would run it twice. Read off how the module declaring the dependency holds
     * it, which is one answer however many places call one stand-in: the rows' own module calls it,
     * and so does a stage another module declares that a composition hands it to.
     *
     * <p>{@code answer} is the Souther value, before it is handed back as a member of the union the
     * dependency answers through. The emitted check reads the value; handed the bridge case holding
     * it, a rule guarded by the case it is would read the bridge and hold nothing.
     *
     * <p>A violation goes out as the check threw it, so a run stopped here stops as one stopped at a
     * crossing does and is read by the same reading of where a run ended.
     *
     * @throws GeneratedClassDefect where the check could not be called, which is this compiler
     *                              failing inside a call its own code makes
     */
    void holdAStandIn(ValueName.Behavior dependency, Object[] args, Object answer) {
        if (declared(dependency) instanceof EnsuresEnforcement.AtTheCallee) {
            Contract contract = contractOf(dependency, args);
            called(dependency,
                    () -> check(dependency, contract).invoke(null, handing(args, answer)));
        }
    }

    /** How the module declaring {@code behavior} holds what it declares. */
    private EnsuresEnforcement declared(ValueName.Behavior behavior) {
        EnsuresEnforcement answer = held.get(behavior);
        if (answer == null) {
            // Refused rather than answered with "declares nothing": a caller handed silence would
            // take a reading that came up short for a model with nothing to say.
            throw new GeneratedClassDefect("`" + behavior + "` is not among the behaviors this"
                    + " reading was given, so what it declares cannot be answered here; a value is"
                    + " held to a clause by the module that declares it and that module was not"
                    + " read", null);
        }
        return answer;
    }

    /**
     * What {@code behavior} declares, where these arguments can be held to it; null where it
     * declares nothing.
     *
     * <p>Asked by the declaration, so a behavior another module declares is answered with that
     * module's clause.
     */
    private Contract contractOf(ValueName.Behavior behavior, Object[] args) {
        Contract contract = declared(behavior).contract();
        if (contract != null && args.length != contract.params().size()) {
            // Whoever built the arguments built them against the signature, so this is that reading
            // and this one disagreeing. Said rather than passed on to reflection, which would report
            // it as a method that is not there.
            throw new GeneratedClassDefect("`" + behavior + "` takes " + contract.params().size()
                    + " input(s) and its check was handed " + args.length, null);
        }
        return contract;
    }

    /** The arguments a check is called with: the behavior's own, and then what is held to them. */
    private static Object[] handing(Object[] args, Object last) {
        Object[] handed = Arrays.copyOf(args, args.length + 1);
        handed[args.length] = last;
        return handed;
    }

    /**
     * What {@code call} said, or null where it held.
     *
     * <p>An abort is a value here and not an end: what it says is what a row is told. Which abort it
     * was is what the runtime threw it for, since a rule not kept and a rule whose own working out
     * ended may leave as one class.
     */
    private NotHeld said(ValueName.Behavior behavior, InvocationFailure.Call call) {
        try {
            called(behavior, call);
            return null;
        } catch (RuntimeException ended) {
            String why = String.valueOf(ended.getMessage());
            return switch (JvmAbortMapping.kindOf(ended).orElseThrow(() -> ended)) {
                case ENSURES_NOT_HELD -> new NotHeld.Broken(why);
                case INVARIANT_NOT_HELD, UNREACHABLE_REACHED, DIVISION_BY_ZERO,
                        REQUIRED_FORM_HAS_NO_PLACE, INVALID_BOUNDS -> new NotHeld.Undecided(why);
            };
        }
    }

    /**
     * {@code call}, run, ending as the check ended.
     *
     * <p>One way a check is called, whatever its answer is read for. An abort goes out as the check
     * threw it and not as what carried it: where a stand-in is held to what it owes, it is thrown
     * into the code that called the stand-in, as the check that code would have run throws it. A
     * check that is not there to call is this compiler failing: the class is emitted for every
     * clause {@link #held} carries, so a miss is that correspondence broken rather than a behavior
     * with nothing to check.
     */
    private static void called(ValueName.Behavior behavior, InvocationFailure.Call call) {
        try {
            InvocationFailure.calling("the check of what " + behavior + " declares", call);
        } catch (InvocationFailure ended) {
            throw ended.getCause() instanceof RuntimeException abort ? abort : ended;
        }
    }

    /** {@code <module>.<behavior>$Ensures}'s check of an answer, opened. */
    private Method check(ValueName.Behavior behavior, Contract contract)
            throws ReflectiveOperationException {
        return opened(found, behavior, Backend.ensuresCheck(false), Object.class, contract);
    }

    /** {@code …$Ensures}'s check of a case, opened. */
    private Method checkForCase(ValueName.Behavior behavior, Contract contract)
            throws ReflectiveOperationException {
        return opened(foundForCase, behavior, Backend.ensuresCheck(true), String.class, contract);
    }

    /**
     * One of the class's entry points, opened and remembered.
     *
     * <p>Every argument is a reference (ADR-0104), so what a descriptor is decided by is how many
     * parameters the behavior takes and what the last argument stands for — the answer, or the name
     * of the case it is. One place loads the class and spells the lookup, so the two entry points
     * cannot come to be reached in two ways.
     */
    private Method opened(Map<ValueName.Behavior, Method> cache, ValueName.Behavior behavior,
                          String name, Class<?> last, Contract contract)
            throws ReflectiveOperationException {
        Method known = cache.get(behavior);
        if (known != null) {
            return known;
        }
        // Loaded from the module that declares the behavior, which is where its check was emitted.
        Class<?> c = GeneratedClasses.load(loader, new GeneratedClass.Ensures(
                new GeneratedClass.BehaviorInterface(behavior.module(), behavior.name())));
        Class<?>[] params = new Class<?>[contract.params().size() + 1];
        Arrays.fill(params, Object.class);
        params[contract.params().size()] = last;
        Method found = c.getDeclaredMethod(name, params);
        found.setAccessible(true);
        cache.put(behavior, found);
        return found;
    }
}
