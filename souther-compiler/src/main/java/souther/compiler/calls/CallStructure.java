package souther.compiler.calls;

import java.util.List;
import java.util.Optional;
import souther.compiler.check.BehaviorImplementation;
import souther.compiler.diag.SourcePos;
import souther.compiler.types.TypeSymbol;
import souther.compiler.types.ValueName;

/**
 * The calls of behaviors a body makes, with the order it makes them in and the choices that decide
 * which of them it makes.
 *
 * <p><b>What it promises is about the calls a run makes, and is one-sided.</b> Read as the set of
 * sequences it spells — the parts of an {@link InOrder} one after another, one arm of each
 * {@link OneOf} — the calls a run makes, in the order it makes them, are the start of one of those
 * sequences, and all of one where the run answers. A run that ends early has made the calls before
 * where it ended and none after, which is a start of a sequence and is why nothing here says where
 * a run may end: whether one does is the stop analysis's to say, and saying it here as well would be
 * a second, coarser account of it.
 *
 * <p>The other direction is not promised. An arm is here because the body writes it, whether or not
 * any input takes it, and two choices one condition decides are two choices here, so a sequence
 * this spells may be one no run makes. A reader adding up costs that are not negative over it gets an upper
 * bound that may not be met; a reader asking what every run calls gets nothing it can rely on.
 *
 * <p><b>Direct calls only.</b> A behavior called is one node whether or not the model implements
 * it, and what that behavior calls is its own structure. Opening it here would make one behavior's
 * answer change with another's body, and a recursion would have no end to open to.
 *
 * <p>A value, compared as one.
 */
public sealed interface CallStructure {

    /** Each of these after the one before. None of them is a body that calls nothing. */
    record InOrder(List<CallStructure> of) implements CallStructure {

        /** A body that calls nothing and answers nothing: the unit of putting one after another. */
        public static final InOrder NOTHING = new InOrder(List.of());

        public InOrder {
            of = List.copyOf(of);
        }
    }

    /**
     * One of these, as the body's own choice at {@code at} falls.
     *
     * @param at where the choice is written
     */
    record OneOf(SourcePos at, List<Arm> arms) implements CallStructure {

        public OneOf {
            arms = List.copyOf(arms);
        }
    }

    /** What a run does where it takes one arm of a choice, and what taking it is. */
    record Arm(Taken when, CallStructure then) {}

    /**
     * A behavior called.
     *
     * @param how where its body comes from, which says whether it has a structure of its own to
     *            ask for
     * @param at  where the call is written
     */
    record Called(ValueName.Behavior behavior, BehaviorImplementation how, SourcePos at)
            implements CallStructure {}

    /**
     * The behavior answers here.
     *
     * @param as the case it answers with where the body builds it here, and nothing where what is
     *           answered is a value made elsewhere. Not knowing the case is not a gap in the calls:
     *           every call on the way to this answer is still before it
     */
    record Answered(Optional<TypeSymbol> as) implements CallStructure {}

    /**
     * Calls this reading does not place: some number of them, of behaviors it does not name, may be
     * made here. What stands before and after it in an {@link InOrder} is still before and after.
     *
     * @param at where what was not read is written
     */
    record NotRead(Why why, SourcePos at) implements CallStructure {}

    /** Why calls were not placed. */
    enum Why {

        /** A function value is applied, and which function it holds is not read. */
        A_FUNCTION_IS_APPLIED("functionApplied"),

        /** A value whose use may call — a function, or what one is reached through — is handed to
         *  an operation, a helper or a behavior, which uses it as many times as it does. */
        A_FUNCTION_IS_HANDED_OVER("functionHandedOver");

        private final String word;

        Why(String word) {
            this.word = word;
        }

        /** The word a document says this with. */
        public String word() {
            return word;
        }
    }

    /** What taking an arm is. */
    sealed interface Taken {

        /** The condition written at {@code condition} came out {@code held}. */
        record ACondition(SourcePos condition, boolean held) implements Taken {}

        /** The value matched is one of {@code cases}. */
        record ACase(List<TypeSymbol> cases) implements Taken {

            public ACase {
                cases = List.copyOf(cases);
            }
        }

        /** The value attempted was built. */
        record ItWasBuilt(TypeSymbol type) implements Taken {}

        /** The value attempted was refused, by {@code clause} where the departure names one. */
        record ItDeparted(Optional<String> clause) implements Taken {}
    }
}
