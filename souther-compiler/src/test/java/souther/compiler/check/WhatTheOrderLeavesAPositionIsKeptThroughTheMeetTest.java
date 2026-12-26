package souther.compiler.check;

import org.junit.jupiter.api.Test;

import souther.compiler.numeric.Congruences;
import souther.compiler.numeric.Count;
import souther.compiler.numeric.Endpoint;
import souther.compiler.numeric.NumericDomain;
import souther.compiler.numeric.OrderedInterval;
import souther.compiler.numeric.OrderedRuns;
import souther.compiler.numeric.PlacesApart;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a value is chosen out of keeps everything the rules leave it, whatever a meet comes to.
 *
 * <p>Runs apart met with a range may come to one run or none. One run is where the value stops and
 * none is a position nothing is offered at, and not the range it was met with. And whether there is
 * a value is asked of the runs, the places held apart and the class together: each may hold one
 * where the three hold none.
 */
class WhatTheOrderLeavesAPositionIsKeptThroughTheMeetTest {

    /** Every whole number below nought, or above a hundred. */
    private static final ChosenIn APART = apart(
            new OrderedInterval(null, Endpoint.inclusive(Count.of(-1))),
            new OrderedInterval(Endpoint.inclusive(Count.of(101)), null));

    @Test
    void bothRunsAreChosenInWhereTheRangeReachesBoth() {
        ChosenIn both = APART.meet(from(-10, 110));

        assertEquals(List.of(from(-10, -1), from(101, 110)), both.eachRun());
        assertEquals(from(-10, 110).run(), both.run());
        assertFalse(both.holds(Count.of(50)), "a place between the runs is none of the values");
    }

    @Test
    void oneRunLeftIsWhereTheValueStops() {
        assertEquals(from(101, 150), APART.meet(from(0, 150)),
                "the run, and not the range it was met with");
    }

    @Test
    void noRunLeftLeavesNothingToChooseIn() {
        ChosenIn none = APART.meet(from(0, 100));

        assertTrue(none.holdsNothing());
        assertEquals(List.of(), none.eachRun(), "nothing to choose in, and not the range");
    }

    /** One to two and four to five hold no multiple of three between them, though the numbers one
     *  to five do. */
    @Test
    void aClassWithNoMemberInAnyRunLeavesNothing() {
        ChosenIn between = apart(whole(1, 2), whole(4, 5));

        assertTrue(between.meet(multiplesOfThree(PlacesApart.NONE)).holdsNothing());
        assertFalse(from(1, 5).meet(multiplesOfThree(PlacesApart.NONE)).holdsNothing());
    }

    /** And the one member a run holds is no value where it is held apart. */
    @Test
    void aClassWhoseMembersInTheRunsAreHeldApartLeavesNothing() {
        ChosenIn between = apart(whole(1, 2), whole(4, 6));

        assertFalse(between.meet(multiplesOfThree(PlacesApart.NONE)).holdsNothing());
        assertTrue(between.meet(multiplesOfThree(PlacesApart.of(List.of(Count.of(6)))))
                .holdsNothing());
    }

    private static ChosenIn multiplesOfThree(PlacesApart apart) {
        return new ChosenIn(ChosenIn.ANYWHERE.runs(), NumericDomain.Bounds.OPEN, apart,
                new HeldClass.OfResidues(new Congruences(BigInteger.ZERO, BigInteger.valueOf(3))));
    }

    private static ChosenIn apart(OrderedInterval... runs) {
        return new ChosenIn(OrderedRuns.of(List.of(runs)), NumericDomain.Bounds.OPEN,
                PlacesApart.NONE, HeldClass.NONE);
    }

    private static OrderedInterval whole(long low, long high) {
        return new OrderedInterval(Endpoint.inclusive(Count.of(low)),
                Endpoint.inclusive(Count.of(high)));
    }

    private static ChosenIn from(long low, long high) {
        return apart(whole(low, high));
    }
}
