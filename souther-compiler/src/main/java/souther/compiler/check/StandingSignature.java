package souther.compiler.check;

import souther.compiler.types.Type;

import java.util.List;

/**
 * What a call left standing is typed against, by the declaration it reaches.
 *
 * <p>Every declaration a call may be left standing on has one, a declaration that cannot be read as
 * a signature among them. Left out, a call of that one would be a call nothing here knows how to
 * type, which is what a call this compiler failed to expand is.
 */
public sealed interface StandingSignature {

    /**
     * The type the declaration states, and the names it gave its parameters.
     *
     * <p>Two answers and not one. The type is what typing reads, and two declarations naming their
     * parameters differently declare one type; the names are what a report about an argument says it
     * was handed to. Held inside the type, they would make two types of one.
     */
    record Declared(List<String> parameters, Type.FnOf type) implements StandingSignature {

        public Declared {
            parameters = List.copyOf(parameters);
            if (parameters.size() != type.params().size()) {
                throw new IllegalArgumentException("a declaration names each parameter it types: "
                        + parameters + " against " + Type.show(type));
            }
        }
    }

    /**
     * A declaration that does not say what a call of it takes and answers, which is reported where
     * it is written. What calls it rests on that report and has nothing of its own to say
     * ({@link Unanswerable}).
     */
    enum Unreadable implements StandingSignature { REPORTED_WHERE_IT_IS_DECLARED }
}
