package souther.compiler.partition;

import souther.compiler.check.DeclarationNewtypes;
import souther.compiler.inputs.Denotation;
import souther.compiler.inputs.InputReads;
import souther.compiler.types.BindingId;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * What the walks from a seed an application is made inside carry into its step, and the way from
 * the step of the outermost of them down to where the application is read.
 *
 * <p>What a walk carries is known of one application at a time: its seed into the first, and what
 * the one before it answered into each after. A reader that knows which one it is on reads the
 * names there as that application makes them, and a name bound on the way down is read where it was
 * bound, which is after the step took what is carried. So what is carried is bound where the step is
 * entered and the way down is gone again ({@link #readCarrying}); bound where the reader stands, it
 * would say nothing of the names bound before.
 */
final class WalksCarryingIn {

    /** Inside no walk from a seed. */
    static final WalksCarryingIn NONE = new WalksCarryingIn(null, null, null);

    /** One thing on the way. */
    private sealed interface OnTheWay {

        /** The step of a walk is entered, taking what the walk carries, which is {@code seed} on
         *  its first application, on {@code accumulator}. */
        record Carried(BindingId accumulator, Denotation seed) implements OnTheWay {}

        /** A step down, from the reading outside it to the one inside, or to null where there is
         *  no such step from that reading. */
        record Down(UnaryOperator<InputReads> step) implements OnTheWay {}
    }

    private final InputReads from;
    private final WalksCarryingIn before;
    private final OnTheWay last;

    private WalksCarryingIn(InputReads from, WalksCarryingIn before, OnTheWay last) {
        this.from = from;
        this.before = before;
        this.last = last;
    }

    /** Whether no walk from a seed is entered on the way. */
    boolean isEmpty() {
        return this == NONE;
    }

    /** These, and inside the step of a walk entered at {@code reads}, taking what the walk carries
     *  on {@code accumulator} and starting from {@code seed}. */
    WalksCarryingIn carrying(BindingId accumulator, Denotation seed, InputReads reads) {
        Objects.requireNonNull(accumulator, "a step takes what a walk carries on a name");
        Objects.requireNonNull(seed, "a walk from a seed starts from one");
        return new WalksCarryingIn(isEmpty() ? reads : from, this,
                new OnTheWay.Carried(accumulator, seed));
    }

    /** These, past {@code step}. */
    WalksCarryingIn down(UnaryOperator<InputReads> step) {
        return isEmpty() ? this : new WalksCarryingIn(from, this, new OnTheWay.Down(step));
    }

    /**
     * The reading at the end of the way, on the application of each walk's step that takes what
     * {@code carried} answers of the walk's seed — or null where a step down is none from the
     * readings that makes. Asked where some walk is entered.
     */
    InputReads readCarrying(UnaryOperator<Denotation> carried, DeclarationNewtypes newtypes) {
        InputReads at = from;
        for (OnTheWay each : inTurn()) {
            at = switch (each) {
                case OnTheWay.Carried(var accumulator, var seed) ->
                        at.handing(accumulator, carried.apply(seed), newtypes);
                case OnTheWay.Down(var step) -> step.apply(at);
            };
            if (at == null) {
                return null;
            }
        }
        return at;
    }

    private Deque<OnTheWay> inTurn() {
        Deque<OnTheWay> out = new ArrayDeque<>();
        for (WalksCarryingIn at = this; !at.isEmpty(); at = at.before) {
            out.addFirst(at.last);
        }
        return out;
    }
}
