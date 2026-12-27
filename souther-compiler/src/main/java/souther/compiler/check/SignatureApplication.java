package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.UnaryOperator;

/**
 * A declared signature applied to what stands at its parameters.
 *
 * <p>The one step every reader of a declared signature takes, and nothing beside it. What a
 * signature's variables are settled to by a result the context expects and by arguments that state
 * a type is here; making a Core, refusing an argument that does not fit, typing a function
 * argument and reporting any of it are the caller's. A reader that only knows what the arguments
 * state can take this step and no further, which is what lets the reading that types a text and
 * the reading that says what declarations already state share the rule rather than each writing
 * one.
 *
 * <p>Nothing here is about a call. What was written, where it points and how many arguments it has
 * are a caller's questions, and a step that took a call would be one only a caller could take.
 */
final class SignatureApplication {

    private SignatureApplication() {
    }

    /**
     * What applying a signature settles of its variables, before any function argument is typed.
     *
     * <p>Two things state something about a polymorphic signature's variables, and they are asked
     * in this order because the order is the whole of the rule.
     *
     * <ol>
     *   <li>What the context expects of the result, where the signature takes a function at all. A
     *       variable a function parameter mentions has to be decided before that function is typed,
     *       and where no argument decides it the position the call stands in is the only thing that
     *       does.</li>
     *   <li>What the value arguments state, all of them together ({@link OneTypeForAVariable}). A
     *       variable written at several of them is decided by all, whichever is written first; one
     *       the context decided stays at that, and says what it left open.</li>
     * </ol>
     *
     * <p>Every reader of a declared signature asks this: the call that expands one, the call that
     * keeps one standing, the walk that reads one to learn what a function it was handed takes, and
     * the walk that reads what declarations state about an application. They differ in what they do
     * with a function argument afterwards — a fold reads its result as the accumulator to grow, an
     * ordinary application does not — and in nothing before it. Said once because a difference here
     * is not a failure but a variable settled to the wrong type, which is reported somewhere else as
     * something else.
     *
     * @param params   what the signature declares it takes
     * @param result   what the signature declares it answers
     * @param expected what the position the application stands in requires of the result, or null
     *                 where the reader has no position to read
     * @param stated    what stands at each parameter, asked by position and asked once
     * @param kinds     which form each declaration the types name was written in
     * @param sums      what a value of each sum the types name can be
     */
    static Map<String, Type> settledByValues(List<Type> params, Type result, Type expected,
                                             IntFunction<Type> stated, DeclarationKinds kinds,
                                             SumCases sums) {
        Map<String, Type> bind = new HashMap<>();
        if (params.stream().anyMatch(Type.FnOf.class::isInstance)) {
            BottomInfer.pinResultTypeVars(result, expected, bind, kinds, sums);
        }
        // Each value argument is asked once, here, in the order it is written: typing one can decide
        // a variable of the application it stands in, so a second reading is a second answer.
        List<Type> at = new ArrayList<>();
        for (int i = 0; i < params.size(); i++) {
            at.add(params.get(i) instanceof Type.FnOf ? null : stated.apply(i));
        }
        settle(params, at, bind, kinds, sums);
        return bind;
    }

    /**
     * Settles in {@code bind} what {@code stated} says of the variables {@code params} write, all of
     * it together, null being an argument that is not read here. A variable {@code bind} already
     * holds is one the context decided, and takes from the arguments only what that left open.
     *
     * <p>What the arguments settle, and not whether each fits: that is required of each argument once
     * the substitution is complete, and required there because that is where the argument itself is in
     * hand. Where they do not go together, the variable is what those before the disagreement came
     * to, and the argument that disagrees does not fit it.
     */
    static List<Fit> settle(List<Type> params, List<Type> stated, Map<String, Type> bind,
                            DeclarationKinds kinds, SumCases sums) {
        return new After(bind, kinds, sums, _ -> null).decide(params, stated);
    }

    /**
     * What is said of a signature's variables after {@code bind}, which stands as it is wherever it
     * says something and moves only by what accumulates there ({@link #grow}). What each step comes
     * to is written there.
     */
    static final class After implements FunctionsGiven.Decisions {

        private final Map<String, Type> bind;
        private final DeclarationKinds kinds;
        private final SumCases sums;
        private final UnaryOperator<Type> enclosing;
        private final Map<String, WhatIsSaidOfAVariable> variables = new HashMap<>();

        After(Map<String, Type> bind, DeclarationKinds kinds, SumCases sums,
              UnaryOperator<Type> enclosing) {
            this.bind = bind;
            this.kinds = kinds;
            this.sums = sums;
            this.enclosing = enclosing;
        }

        @Override
        public Type at(Type declared) {
            return TypeOps.substitute(declared, bind);
        }

        @Override
        public List<Fit> decide(List<Type> params, List<Type> stated) {
            Map<String, List<OneTypeForAVariable.Reading>> now = new LinkedHashMap<>();
            for (int i = 0; i < params.size(); i++) {
                if (stated.get(i) == null) {
                    continue;
                }
                int argument = i;
                OneTypeForAVariable.eachPosition(params.get(i), stated.get(i),
                        (declared, actual, taken) -> {
                            if (!(declared instanceof Type.Var variable)) {
                                return false;
                            }
                            if (!variable.equals(actual)) {
                                now.computeIfAbsent(variable.name(), _ -> new ArrayList<>()).add(
                                        new OneTypeForAVariable.Reading(actual, taken, argument));
                            }
                            return true;
                        });
            }
            Fit[] fits = new Fit[params.size()];
            Arrays.fill(fits, Fit.FITS);
            now.forEach((name, readings) -> {
                WhatIsSaidOfAVariable variable = variables.computeIfAbsent(name,
                        _ -> new WhatIsSaidOfAVariable(bind.get(name)));
                variable.weigh(readings, kinds, sums, fits);
                bind.put(name, variable.type());
            });
            return List.of(fits);
        }

        @Override
        public List<Fit> grow(Type declared, List<Type> answers) {
            Fit[] fits = new Fit[answers.size()];
            Arrays.fill(fits, Fit.FITS);
            // One answering whatever it is given says nothing of what that is.
            if (declared instanceof Type.Var variable && !answers.contains(declared)) {
                WhatIsSaidOfAVariable said = variables.computeIfAbsent(variable.name(),
                        name -> new WhatIsSaidOfAVariable(bind.get(name)));
                said.grow(answers, kinds, sums, enclosing, fits);
                if (said.type() != null) {
                    bind.put(variable.name(), said.type());
                }
            }
            return List.of(fits);
        }

        @Override
        public Type enclosing(Type type) {
            return enclosing.apply(type);
        }
    }
}
