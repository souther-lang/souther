package souther.compiler.partition;

import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.PositionsAStatementReads;
import souther.compiler.meaning.Proposition;
import souther.compiler.meaning.Quantity;
import souther.compiler.meaning.Spelling;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a count over the elements of a container counts: which of the elements, and what makes two
 * of them one.
 *
 * <p>Every count of elements is those two answers. Which elements is a statement each is asked,
 * and every one of them is counted where that is the statement that always holds: a count that
 * keeps nothing out is no other kind of count. What makes two of them one is the value they hold
 * at {@code differentAt}; where nothing does, each element is one. So a reader asks for either
 * answer here, whichever kind of {@link Quantity} the count was written as, and one that reads
 * the one answer reads it of every count.
 *
 * <p>Every element, each counted, is how many the container holds, which is a number of the input
 * and no count made of its elements, so that is none of these.
 *
 * @param in          where the elements counted stand: the container, or the container inside each
 *                    element of {@code across}
 * @param meeting     what an element is counted for meeting
 * @param differentAt where the value each element holds stands, where elements holding one value
 *                    are counted once
 * @param across      the container whose elements each hold one {@code in}, where the elements
 *                    counted are those of all of them put end to end rather than of the one a
 *                    reading chose
 */
record WhatIsCounted(DecisionSubject in, Proposition meeting,
                     Optional<Quantity.TheValue> differentAt, Optional<DecisionSubject> across) {

    WhatIsCounted {
        Objects.requireNonNull(in, "a count is of the elements of some container");
        Objects.requireNonNull(meeting, "an element is counted for meeting something");
        Objects.requireNonNull(differentAt, "the value counted once stands somewhere, or nowhere");
        Objects.requireNonNull(across, "the containers are inside another, or there is one");
        if (everyElement(meeting) && differentAt.isEmpty()) {
            throw new IllegalArgumentException("every element of " + in + ", each counted, is how"
                    + " many it holds");
        }
    }

    /**
     * What {@code quantity} counts, or null where it is no count of the elements of a container.
     *
     * <p>A statement asked of what the elements holding a value come to answers alike for each of
     * them, so a value is counted where some element holding it meets it: which of the two it was
     * asked of is nothing to what is counted.
     */
    static WhatIsCounted of(Quantity quantity) {
        return switch (quantity) {
            case Quantity.CountedOverAContainer count -> ofElements(count);
            case Quantity.HowManyMeetAcross count -> new WhatIsCounted(count.inner(),
                    count.ofTheElement(), Optional.empty(), Optional.of(count.container()));
            case Quantity.HowManyDifferentAcross count
                    when count.ofTheOccurrence() instanceof DecisionSubject.AnInput each ->
                    new WhatIsCounted(new DecisionSubject.AnInput(
                            each.inputPosition().containersHoldingIt().getLast()),
                            count.statement(), Optional.of(new Quantity.TheValue.AtAPlace(each)),
                            Optional.of(count.container()));
            default -> null;
        };
    }

    /** What {@code counted} counts, which is always elements of a container. */
    static WhatIsCounted ofElements(Quantity.CountedOverAContainer counted) {
        return switch (counted) {
            case Quantity.HowManyMeet count -> new WhatIsCounted(count.container(),
                    count.statement(), Optional.empty(), Optional.empty());
            case Quantity.HowManyDifferent count -> new WhatIsCounted(count.container(),
                    count.statement(), Optional.of(count.ofTheElement()), Optional.empty());
            case Quantity.HowManyDifferentMeet count -> new WhatIsCounted(count.occurrences(),
                    count.statement(), Optional.of(count.ofTheElement()),
                    count.across() ? Optional.of(count.container()) : Optional.empty());
        };
    }

    /** What is counted, as the quantity a relation weighs, its statement asked of each element. */
    Quantity quantity() {
        if (differentAt.isEmpty()) {
            return across.<Quantity>map(outer -> new Quantity.HowManyMeetAcross(outer, in, meeting))
                    .orElseGet(() -> new Quantity.HowManyMeet(in, meeting));
        }
        if (everyElement()) {
            return across.<Quantity>map(outer -> new Quantity.HowManyDifferentAcross(outer,
                            differentAt.get().where()))
                    .orElseGet(() -> new Quantity.HowManyDifferent(in, differentAt.get()));
        }
        return new Quantity.HowManyDifferentMeet(across.orElse(in), differentAt.get(),
                new Quantity.HowManyDifferentMeet.Selection.OfEachElement(meeting));
    }

    /** The position the elements counted stand in. */
    TermPath container() {
        return in.inputPosition();
    }

    /** The position of the container whose elements each hold one {@link #container}, where they
     *  are counted across all of them. */
    Optional<TermPath> acrossAt() {
        return across.map(DecisionSubject::inputPosition);
    }

    /** Whether every element is counted, none being kept out. */
    boolean everyElement() {
        return everyElement(meeting);
    }

    private static boolean everyElement(Proposition meeting) {
        return meeting instanceof Proposition.Always(boolean holds) && holds;
    }

    /**
     * Whether a row can be asked this count: its elements and the values they are told apart by
     * are ones a row writes, and a row's own numbers answer the statement.
     */
    boolean askable() {
        return in instanceof DecisionSubject.AnInput(TermPath at, var _)
                && differentAt.stream().allMatch(value -> value.where()
                        instanceof DecisionSubject.AnInput(TermPath where, var _)
                        && where.isAtOrUnder(at.element()))
                && AStatementAtARow.askable(meeting);
    }

    /** The places the values counted are told at, none where elements are counted. */
    List<TermPath> valuePlaces() {
        return differentAt.map(Quantity.TheValue::places).orElse(List.of());
    }

    /** Every place the count reads of an element or outside the container: what the statement
     *  reads and where the values stand — or empty where the statement is not read through. */
    Optional<List<TermPath>> reads() {
        return PositionsAStatementReads.of(meeting).map(read -> {
            List<TermPath> out = new ArrayList<>(read);
            valuePlaces().stream().filter(place -> !out.contains(place)).forEach(out::add);
            return out;
        });
    }

    /**
     * This count with its statement written as {@code statement}: {@code #container [statement]},
     * and, where values are what is counted, {@code #different container [place] where
     * [statement]} — the container being the one whose elements hold the containers, where the
     * values are of every element of those, and nothing said of a statement keeping none out. The
     * statement is a {@link Spelling}, held as itself, or any other text.
     */
    Spelling spelled(Object statement) {
        if (differentAt.isEmpty()) {
            return Spelling.of("#" + container() + " [", statement, "]");
        }
        String values = "#different " + acrossAt().orElse(container()) + " ["
                + differentAt.get().spelled() + "]";
        return everyElement() ? Spelling.of(values)
                : Spelling.of(values + " where [", statement, "]");
    }

    @Override
    public String toString() {
        return quantity().toString();
    }
}
