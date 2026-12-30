package souther.compiler.check;

import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * One application of a signature to what stands at its parameters.
 *
 * <p>The variables a declaration writes stand for any type, and each application of it settles on
 * one for each. So they are made anew here ({@link Type.MetaVar}), and what the application comes to
 * is worked out by the {@link Substitution} every application is worked out by, whether its callee's
 * body is expanded or left standing. A variable met in what is given is then never one of these: it
 * is a type of the body the application is written in, however it is spelled.
 *
 * <p>The one step every reader of a declared signature takes, and nothing beside it. Making a Core,
 * refusing an argument that does not fit, typing a function argument and reporting any of it are the
 * caller's.
 */
final class SignatureApplication {

    private final Type.FnOf signature;
    private final Substitution decided;
    private final EnclosingSums enclosing;
    /** The variable of the enclosing body each of this application's was made from, where one left
     *  open leaves as that. */
    private final Map<Type.MetaVar, Type> written;

    private SignatureApplication(Type.FnOf signature, Substitution decided,
                                 EnclosingSums enclosing, Map<Type.MetaVar, Type> written) {
        this.signature = signature;
        this.decided = decided;
        this.enclosing = enclosing;
        this.written = written;
    }

    /**
     * An application of what {@code callee} declares, {@code declared}, standing inside the
     * applications {@code around} is of, null being none.
     *
     * <p>Applications are told apart by how many each stands inside. No variable of one leaves it
     * ({@link #settled}, {@link #leaving}), so the only others one can meet are those around it.
     */
    static SignatureApplication ofDeclaration(ValueName callee, Type.FnOf declared,
                                              Substitution around, EnclosingSums enclosing) {
        return anew(callee, declared, around, enclosing, false);
    }

    /**
     * An application of the function {@code binding} holds in {@code env}, of type {@code held}. It
     * is one function and not a declaration of many: a variable in its type is of the declaration
     * whose body this is.
     *
     * <p>In a body emitted as it stands that variable is a type like any other, and the application
     * settles nothing of it. In one every use expands, it is whatever each expansion makes it
     * ({@link Scope#variablesOpen}), so what the application gives there is taken for what it is, and
     * where the application says nothing of it, it leaves as the variable it was.
     */
    static SignatureApplication ofHeld(ValueName binding, Type.FnOf held, Scope env,
                                       EnclosingSums enclosing) {
        return env.variablesOpen()
                ? anew(binding, held, env.decisions(), enclosing, true)
                : new SignatureApplication(held, new Substitution(null, env.decisions()), enclosing,
                        Map.of());
    }

    /** An application over variables made for it, each one left open leaving it as the bottom, or as
     *  the variable it was made from where {@code leavesAsWritten}. */
    private static SignatureApplication anew(ValueName callee, Type.FnOf declared,
                                             Substitution around, EnclosingSums enclosing,
                                             boolean leavesAsWritten) {
        BindingOwner mine = new BindingOwner.Synthesized(new BindingOwner.OfValue(
                callee instanceof ValueName.OfAModule at ? at.module() : "", callee.name()),
                BindingOwner.Pass.APPLICATION, Substitution.depth(around));
        Map<String, Type> made = new HashMap<>();
        Map<Type.MetaVar, Type> written = new HashMap<>();
        Type.mentions(declared, t -> {
            if (t instanceof Type.Var v && !made.containsKey(v.name())) {
                Type.MetaVar variable = new Type.MetaVar(mine, v.name());
                made.put(v.name(), variable);
                if (leavesAsWritten) {
                    written.put(variable, v);
                }
            }
            return false;   // a collector, not a test: every position is visited
        });
        return new SignatureApplication(made.isEmpty() ? declared
                : (Type.FnOf) TypeOps.substitute(declared, made),
                new Substitution(mine, around), enclosing, written);
    }

    /** What is applied, its variables being this application's. */
    Type.FnOf signature() {
        return signature;
    }

    Substitution decided() {
        return decided;
    }

    /** What the functions given are weighed with, in a body whose functions take what
     *  {@code functions} settles, null being none. */
    FunctionsGiven.Decisions decisions(OneTypeForABinding functions) {
        return decided.with(enclosing, functions);
    }

    /**
     * Settles what the application says of its variables before any function argument is typed: what
     * the value arguments state, all of them together ({@link OneTypeForAVariable}). A variable
     * written at several of them is decided by all, whichever is written first.
     *
     * <p>Where the signature takes a function, what the position the application stands in takes is
     * kept beside that, for a variable the functions grow or the values leave open
     * ({@link FunctionsGiven}).
     *
     * <p>Whether each argument fits is not said here: that is required of each once the application
     * is settled, by whoever has the argument in hand.
     *
     * @param expected what the position the application stands in requires of the result, or null
     *                 where the reader has no position to read
     * @param stated   what stands at each parameter, asked by position and asked once
     */
    void settleByValues(Type expected, IntFunction<Type> stated) {
        List<Type> params = signature.params();
        if (expected != null && params.stream().anyMatch(Type.FnOf.class::isInstance)) {
            decided.standsWhereTaken(signature.result(), expected, enclosing.kinds(),
                    enclosing.sums());
        }
        // Each value argument is asked once, here, in the order it is written: typing one can decide
        // a variable of the application it stands in, so a second reading is a second answer.
        List<Type> values = new ArrayList<>();
        List<Type> at = new ArrayList<>();
        for (int i = 0; i < params.size(); i++) {
            if (!(params.get(i) instanceof Type.FnOf)) {
                values.add(params.get(i));
                at.add(stated.apply(i));
            }
        }
        decide(values, at);
        decided.stand();
    }

    /** Says that the position the application stands in takes what it answers as {@code expected},
     *  null being nothing. One the result does not go with says nothing. */
    void expect(Type expected) {
        if (expected != null) {
            decided.expect(signature.result(), expected, enclosing.kinds(), enclosing.sums());
        }
    }

    /** Decides by every one of {@code actual} together ({@link Substitution#decideTogether}). */
    List<Fit> decide(List<Type> declared, List<Type> actual) {
        return decided.decideTogether(declared, actual, enclosing.kinds(), enclosing.sums());
    }

    /** {@code declared} with what is decided written into it, what is not left standing. */
    Type at(Type declared) {
        return decided.zonk(declared);
    }

    /** {@code declared} as the position the application stands in has it be, and as it was decided
     *  where that says nothing. */
    Type whereItStands(Type declared) {
        return decided.whereTaken(declared);
    }

    /** What the application takes each argument as. */
    List<Type> takes() {
        return signature.params().stream().map(this::settled).toList();
    }

    /** What the application answers. */
    Type result() {
        return settled(signature.result());
    }

    /** {@code declared} as it leaves the application ({@link Substitution#settle}). */
    Type settled(Type declared) {
        return decided.settle(asWritten(declared));
    }

    /** {@code declared} with what is decided written into it, and what is not standing as the
     *  variable it was made from, where that is how one leaves. */
    private Type asWritten(Type declared) {
        Type at = decided.zonk(declared);
        return written.isEmpty() ? at : TypeOps.substituteMetas(at, written);
    }

    /** {@code asked}, which the application asks of an argument, as it leaves the application: each
     *  variable of it standing there as what {@code as} has for its spelling, whether or not
     *  anything is decided of it. One of another application is that one's, however it is spelled. */
    Type leaving(Type asked, Map<String, Type> as) {
        Type at = written.isEmpty() ? asked : TypeOps.substituteMetas(asked, written);
        Map<Type.MetaVar, Type> open = new HashMap<>();
        Type.mentions(at, t -> {
            if (t instanceof Type.MetaVar m && decided.isOf(m) && as.containsKey(m.spelling())) {
                open.put(m, as.get(m.spelling()));
            }
            return false;   // a collector, not a test: every position is visited
        });
        return open.isEmpty() ? at : TypeOps.substituteMetas(at, open);
    }

    /** Leaves open every variable written in {@code declared}: an argument nothing read may say more
     *  of it than the rest do. */
    void leaveOpen(List<Type> declared) {
        decide(declared, Collections.nCopies(declared.size(), null));
    }
}
