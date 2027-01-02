package souther.compiler.inputs;

import souther.compiler.check.ClosureUses;
import souther.compiler.core.Core;
import souther.compiler.types.AnApplicationOfACall;
import souther.compiler.types.BindingId;
import souther.compiler.types.ModelOccurrence;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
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
 * every closure is on, and nothing else is. Which closures one is made inside may be what is not
 * said, and that is one of these too ({@link One.Somewhere}): it stands for what is outside the
 * application, and is no application of the closure itself.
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

        /** Whether this is an application of the closure {@code ofTheClosure} holds of the
         *  parameters of. */
        default boolean appliesTheClosure(Predicate<BindingId> ofTheClosure) {
            return switch (this) {
                case ToTheWritten(var _, var parameter) -> ofTheClosure.test(parameter);
                case ToAnElement(var _, var parameter, var _) -> ofTheClosure.test(parameter);
                case TheOnly(var _, var parameter) -> ofTheClosure.test(parameter);
                case Whichever(var parameter) -> ofTheClosure.test(parameter);
                case Untold(var parameter, var _) -> ofTheClosure.test(parameter);
                case Somewhere _ -> false;
            };
        }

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
         * @param call    the call of the model that makes it
         * @param element the name for the element, which what is read on the application is told
         *                by ({@link ElementsNamed})
         */
        record ToAnElement(ModelOccurrence call, BindingId parameter, BindingId element)
                implements One {

            public ToAnElement {
                Objects.requireNonNull(parameter, "a closure is handed an element on some name");
                Objects.requireNonNull(call, "an application is of some call");
                Objects.requireNonNull(element, "an element is told by a name for it");
            }
        }

        /** The one {@code call} makes each time it is evaluated, where it makes one at most
         *  ({@link ClosureUses#appliesItsClosureOnceAtMost}): which value it hands over, and by
         *  what name that is read, tells it from no other. */
        record TheOnly(ModelOccurrence call, BindingId parameter) implements One {

            public TheOnly {
                Objects.requireNonNull(parameter, "a closure is handed a value on some name");
                Objects.requireNonNull(call, "an application is of some call");
            }
        }

        /**
         * Any one of them, whichever operation makes it and whatever that is inside: what is read
         * on it is what the closure states wherever it is applied, and every statement read so is of
         * the one application. It is none of those some operation is said to make.
         */
        record Whichever(BindingId parameter) implements One {

            public Whichever {
                Objects.requireNonNull(parameter, "a closure is handed an element on some name");
            }
        }

        /**
         * Those outside the closure {@code applied} is a parameter of, where operations inside
         * different closures apply it: that they are inside some is said, and not which. The
         * application of the closure itself is one of the others, inside this.
         */
        record Somewhere(BindingId applied) implements One {

            public Somewhere {
                Objects.requireNonNull(applied, "some closure is applied there");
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

    /** Those {@code at} is on, and one handing {@code parameter} a value that it is not said which
     *  is, {@code among} telling it from the others read beside it. */
    public static ApplicationsOn untold(InputReads at, BindingId parameter, int among) {
        return with(at, () -> new One.Untold(parameter, among));
    }

    /** Those {@code at} is on, and any one application of the closure {@code parameter} is a
     *  parameter of ({@link One.Whichever}). */
    static ApplicationsOn whichever(InputReads at, BindingId parameter) {
        return with(at, () -> new One.Whichever(parameter));
    }

    /** Those {@code at} is on, and what the closure {@code applied} is a parameter of is applied
     *  inside ({@link One.Somewhere}). */
    static ApplicationsOn somewhere(InputReads at, BindingId applied) {
        return with(at, () -> new One.Somewhere(applied));
    }

    private static ApplicationsOn with(InputReads at, Supplier<One> one) {
        BindingEnvironment here = at.names();
        return here.dependencies().isEmpty() ? NONE : here.applications().and(one.get());
    }

    /**
     * What applying a closure makes, by which of the applications it is.
     *
     * <p>A reader says what it has of the value handed over, and not which application that makes
     * it: that is worked out here alone, so two readers coming to one application by different ways
     * are on one.
     */
    public static final class Made {

        private final Core operation;
        private final InputReads at;

        private Made(Core operation, InputReads at) {
            this.operation = Objects.requireNonNull(operation, "some operation applies a closure");
            this.at = Objects.requireNonNull(at, "a closure is applied somewhere");
        }

        /** The one handing {@code parameter} the {@code written}th of the elements the container
         *  is written out as. */
        public ApplicationsOn toTheWritten(BindingId parameter, int written) {
            return and(parameter, written, call -> new One.ToTheWritten(
                    new AnApplicationOfACall(call, written), parameter));
        }

        /** The one handing {@code parameter} the element it is itself the name for. */
        public ApplicationsOn toTheElement(BindingId parameter) {
            return toTheElement(parameter, parameter);
        }

        /** The one handing {@code parameter} the element {@code element} names. */
        ApplicationsOn toTheElement(BindingId parameter, BindingId element) {
            return and(parameter, 0, call -> new One.ToAnElement(call, parameter, element));
        }

        /** With the one a call of the model makes, told as {@code told} does where it may make
         *  more than one; and untold, apart from the others by {@code among}, where no call of the
         *  model is said to make it. */
        private ApplicationsOn and(BindingId parameter, int among,
                                   Function<ModelOccurrence, One> told) {
            return with(at, () -> ClosureUses.callOfTheModel(operation)
                    .map(call -> ClosureUses.appliesItsClosureOnceAtMost(operation)
                            ? new One.TheOnly(call, parameter) : told.apply(call))
                    .orElseGet(() -> new One.Untold(parameter, among)));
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
            if (each.get(at).appliesTheClosure(ofTheClosure)) {
                return new ApplicationsOn(each.subList(0, at));
            }
        }
        return this;
    }

    boolean isEmpty() {
        return each.isEmpty();
    }
}
