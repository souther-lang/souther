package souther.compiler.inputs;

import souther.compiler.check.ClosureUses;
import souther.compiler.core.Core;
import souther.compiler.types.AnApplicationOfACall;
import souther.compiler.types.BindingId;
import souther.compiler.types.ModelOccurrence;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The application of each closure a reading is inside, the outermost first.
 *
 * <p>An operation applies a closure where the operation is evaluated, and not where the closure was
 * written. So the applications a closure's body is read on are those the operation is evaluated on,
 * and then the one it makes, which is the only way one of these is made from another
 * ({@link #of}); the names the body reads are the closure's own, and are no part of this. A closure
 * named outside a walk and applied inside it is applied again on each element the walk hands on.
 *
 * <p>What the closure is handed comes from outside it. The container an operation takes the
 * elements from is worked out where the operation is, on the applications the operation is on, and
 * is one value however many elements of it the closure is applied to ({@link #outside}).
 *
 * <p>An application is always one of these, told or not: none of them is what a reading outside
 * every closure is on, and nothing else is.
 *
 * <p>Kept only where a row stands a dependency in. What an expression works out of what it is handed
 * is told by what it is handed; an answer of a dependency is an answer for each application, whatever
 * each was handed ({@link AnEvaluation}).
 */
public record ApplicationsOn(List<One> each) {

    /** Outside every closure. */
    static final ApplicationsOn NONE = new ApplicationsOn(List.of());

    /** One application of a closure, by what tells it from the others. */
    public sealed interface One {

        /** A parameter of the closure applied, which says which closure it is. */
        BindingId parameter();

        /** The one handing the closure an element its container is written out with. */
        record ToTheWritten(AnApplicationOfACall application, BindingId parameter)
                implements One {

            public ToTheWritten {
                Objects.requireNonNull(parameter, "a closure is handed an element on some name");
                Objects.requireNonNull(application, "an application is of some call");
            }
        }

        /**
         * The one handing the closure the element {@code element} is a name for, of a container no
         * reading here writes out: what is stated on it is stated of that element.
         *
         * @param call    the call of the model that makes it, or empty where no one call is said to
         * @param element the name for the element, which what is read on the application is told
         *                by ({@link ElementsNamed})
         */
        record ToAnElement(Optional<ModelOccurrence> call, BindingId parameter, BindingId element)
                implements One {

            public ToAnElement {
                Objects.requireNonNull(parameter, "a closure is handed an element on some name");
                Objects.requireNonNull(call, "the call is said, or said not to be known");
                Objects.requireNonNull(element, "an element is told by a name for it");
            }
        }

        /** One that nothing tells: no call of the model makes it, or which element it hands over is
         *  not said. {@code written} tells one from another and names neither. */
        record Untold(BindingId parameter, int written) implements One {

            public Untold {
                Objects.requireNonNull(parameter, "a closure is handed an element on some name");
            }
        }
    }

    public ApplicationsOn {
        each = List.copyOf(each);
    }

    /** The applications {@code operation} is evaluated on, to which {@link Made} adds the one it
     *  makes. */
    public static Made of(Denotation operation) {
        return new Made(operation.value(), operation.at());
    }

    /** The same, of whatever applies a closure at {@code at} where no one operation is said to. */
    static Made ofNoOneCall(InputReads at) {
        return new Made(null, at);
    }

    /** What applying a closure makes, by which of the applications it is. */
    public static final class Made {

        /** What applies it, or null where that is no one operation. */
        private final Core operation;
        private final InputReads at;

        private Made(Core operation, InputReads at) {
            this.operation = operation;
            this.at = Objects.requireNonNull(at, "a closure is applied somewhere");
        }

        /** The one handing {@code parameter} the {@code written}th of the elements the container
         *  is written out as. */
        public ApplicationsOn toTheWritten(BindingId parameter, int written) {
            return and(() -> call().<One>map(model -> new One.ToTheWritten(
                    new AnApplicationOfACall(model, written), parameter))
                    .orElseGet(() -> new One.Untold(parameter, written)));
        }

        /** The one handing {@code parameter} the element it is itself the name for. */
        public ApplicationsOn toTheElement(BindingId parameter) {
            return toTheElement(parameter, parameter);
        }

        /** The one handing {@code parameter} the element {@code element} names. */
        ApplicationsOn toTheElement(BindingId parameter, BindingId element) {
            return and(() -> new One.ToAnElement(call(), parameter, element));
        }

        /** One handing {@code parameter} an element it is not said which. */
        public ApplicationsOn toOneUnsaid(BindingId parameter) {
            return and(() -> new One.Untold(parameter, 0));
        }

        private Optional<ModelOccurrence> call() {
            return operation == null ? Optional.empty() : ClosureUses.callOfTheModel(operation);
        }

        private ApplicationsOn and(Supplier<One> one) {
            BindingEnvironment here = at.names();
            return here.dependencies().isEmpty() ? NONE : here.applications().and(one.get());
        }
    }

    /** These, and {@code one} inside them. */
    ApplicationsOn and(One one) {
        List<One> further = new ArrayList<>(each);
        further.add(one);
        return new ApplicationsOn(further);
    }

    /**
     * Those outside the closure {@code ofTheClosure} holds of the parameters of, which are the ones
     * the operation applying it is on: these themselves where none of them applies it.
     */
    ApplicationsOn outside(Predicate<BindingId> ofTheClosure) {
        for (int at = each.size() - 1; at >= 0; at--) {
            if (ofTheClosure.test(each.get(at).parameter())) {
                return new ApplicationsOn(each.subList(0, at));
            }
        }
        return this;
    }

    boolean isEmpty() {
        return each.isEmpty();
    }
}
