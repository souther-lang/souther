package souther.compiler.ast;

import souther.compiler.types.Type;

/**
 * What the position an {@code example} or {@code fake} row writes a value at contributes to reading
 * it.
 *
 * <p>Two things, and they are not one. A position <em>says</em> what a notation that has no answer of
 * its own means there — which collection a row's brackets are, whether an unwritten optional field is
 * absent. A position also, sometimes, <em>requires</em> the value to be one of its type. An input is
 * both: it is handed to the model, so a value of another type is not one the model can be given. An
 * expectation is only the first: a row saying the behavior answers with something it does not is the
 * row doing its job, and what it wrote is compared rather than refused (E1905).
 *
 * <p>Held apart as a value because the two came to one parameter once already. Reading the position
 * for notation and checking against it are one call in a bidirectional checker, and a row that may
 * disagree with its position has no way to ask for the first without getting the second.
 */
public sealed interface RowPosition {

    /** The type this position contributes to reading what is written at it, or null where it has
     *  none to contribute, or none until something else is typed ({@link AssertsTheAnswerOf}).
     *  Never a constraint. */
    Type contextual();

    /** The type what is written here has to be, or null where it has to be nothing in particular. */
    Type required();

    /** What the row hands to the model: an input, a {@code with} value, a {@code fake}'s input or
     *  output. It is that value, so it is of that type. */
    record Supplies(Type type) implements RowPosition {

        public Supplies {
            if (type == null) {
                throw new IllegalArgumentException("what a row hands over is of a type");
            }
        }

        @Override
        public Type contextual() {
            return type;
        }

        @Override
        public Type required() {
            return type;
        }
    }

    /** What the row asserts the behavior answers with. The type is read for what the notation does
     *  not say and for nothing else: a row writing a value of another type has written the
     *  disagreement it exists to report. */
    record Asserts(Type type) implements RowPosition {

        public Asserts {
            if (type == null) {
                throw new IllegalArgumentException("what a behavior answers with is of a type");
            }
        }

        @Override
        public Type contextual() {
            return type;
        }

        @Override
        public Type required() {
            return null;
        }
    }

    /**
     * The helper a row is about, applied to what the row writes.
     *
     * <p>Nothing stands around the application, so there is no type to read it at and none it has to
     * be. Each of the row's inputs stands at a parameter of the helper, as an argument written in a
     * body does, and what the application answers with is what the row's expectation is read
     * against ({@link AssertsTheAnswerOf}).
     *
     * @param helper what the row calls the helper
     */
    record AppliesAHelper(String helper) implements RowPosition {

        @Override
        public Type contextual() {
            return null;
        }

        @Override
        public Type required() {
            return null;
        }
    }

    /**
     * What the row asserts a helper answers with, where the helper applied to the row's inputs is
     * the definition emitted under {@code application}.
     *
     * <p>As {@link Asserts}, but for where the type comes from. A helper may answer with a type each
     * application settles, so what one row's application answers with is known once that application
     * is typed and not where the row's definitions are made. What this holds is which definition to
     * ask, and the check that types both asks it: the application is typed first and from its
     * arguments alone, and what the row expects never bears on it.
     */
    record AssertsTheAnswerOf(String application) implements RowPosition {

        public AssertsTheAnswerOf {
            if (application == null) {
                throw new IllegalArgumentException("what is asserted is some application's answer");
            }
        }

        @Override
        public Type contextual() {
            return null;
        }

        @Override
        public Type required() {
            return null;
        }
    }
}
