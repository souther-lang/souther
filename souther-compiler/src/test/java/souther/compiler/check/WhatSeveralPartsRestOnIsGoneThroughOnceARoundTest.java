package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.check.SaidOrGiven.Said;
import souther.compiler.types.BindingId;
import souther.compiler.types.BindingOwner;
import souther.compiler.types.Type;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * One reading that several parts were answered with is held once for all of them: what it gives is
 * given once, and those parts are answered as resting on what it asked of once in a round.
 *
 * <p>Were they answered for each function it asked of, a body that uses many and is applied at many
 * places would cost the one times the other. A part that is read again in the round rests on what it
 * then said, and is answered again for a function that moves after it.
 */
class WhatSeveralPartsRestOnIsGoneThroughOnceARoundTest {

    private static final BindingOwner OWNER = new BindingOwner.OfValue("demo", "t");
    private static final BindingId F = new BindingId(OWNER, 0);
    private static final BindingId G = new BindingId(OWNER, 1);
    private static final OneTypeForABinding.Parameter OF_F =
            new OneTypeForABinding.Parameter(F, 0);

    private final WhatIsSaid said = new WhatIsSaid();
    private final Said shared = new Said();
    private final PartOfABody first = partAt(3);
    private final PartOfABody last = partAt(5);

    private static PartOfABody partAt(int order) {
        PartOfABody part = new PartOfABody(new Hir.IntLit(order, null, null), false, null);
        part.standsAt(order);
        return part;
    }

    private static Said saying(Said other) {
        Said said = new Said();
        said.says(other);
        return said;
    }

    @BeforeEach
    void bothAreAnsweredWithIt() {
        shared.asks(F);
        shared.asks(G);
        shared.says(new SaidOrGiven.Gave(OF_F, Type.INT));
        said.says(first, saying(shared));
        said.says(last, saying(shared));
        said.beginsARound();
    }

    @Test
    void thoseHoldingItAreAnsweredForTheFirstFunctionThatMoves() {
        assertEquals(Set.of(first, last), Set.copyOf(said.askingOf(List.of(F), 1)));
        assertEquals(List.of(), said.askingOf(List.of(G), 2));
    }

    @Test
    void thoseStandingBeforeAreAnsweredWhereOneBeforeThemMovesAfterAll() {
        assertEquals(List.of(last), said.askingOf(List.of(F), 4));
        assertEquals(Set.of(first, last), Set.copyOf(said.askingOf(List.of(G), 2)));
    }

    @Test
    void oneReadAgainIsAnsweredAgain() {
        said.askingOf(List.of(F), 1);
        said.says(last, saying(shared));
        assertEquals(true, said.askingOf(List.of(G), 2).contains(last));
    }

    @Test
    void aRoundAnswersThemAnew() {
        said.askingOf(List.of(F), 1);
        said.beginsARound();
        assertEquals(Set.of(first, last), Set.copyOf(said.askingOf(List.of(G), 1)));
    }

    @Test
    void whatItGivesIsGivenUntilTheLastOfThemSaysItNoMore() {
        said.saysNothing(first);
        assertEquals(Set.of(Type.INT), said.givenTo(OF_F));
        assertEquals(Set.of(), said.changed());

        said.saysNothing(last);
        assertEquals(Set.of(), said.givenTo(OF_F));
        assertEquals(Set.of(OF_F), said.changed());
        assertEquals(List.of(), said.askingOf(List.of(F), 1));
    }
}
