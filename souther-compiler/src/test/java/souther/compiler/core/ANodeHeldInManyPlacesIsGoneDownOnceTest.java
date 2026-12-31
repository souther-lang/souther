package souther.compiler.core;

import org.junit.jupiter.api.Test;

import souther.compiler.types.Type;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An expression holds one node in as many places as its value is used, so a walk that answers of the
 * nodes goes down each once: the ways down to one double with every node that holds the one below it
 * twice, and no number of ways is waited for here.
 */
class ANodeHeldInManyPlacesIsGoneDownOnceTest {

    private static final int DEEP = 60;

    /** A node inside {@link #DEEP} more, each holding the one below it twice. */
    private static Core over(Core node) {
        Core at = node;
        for (int i = 0; i < DEEP; i++) {
            at = new Core.Tuple(List.of(at, at), Type.INT, null);
        }
        return at;
    }

    @Test
    void whatRunsIsEachNodeOnce() {
        Core one = new Core.Int(1, Type.INT, null);
        Set<Core> run = assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> Evaluated.runningWhenever(over(one)));
        assertEquals(DEEP + 1, run.size());
        assertTrue(run.contains(one));
    }

    @Test
    void whatANodeStandingAsAWiderTypeIsMadeOfRunsToo() {
        Core one = new Core.Int(1, Type.INT, null);
        Core held = new Core.Tuple(List.of(one), Type.INT, null);
        assertTrue(Evaluated.runningWhenever(new Core.Widen(held, Type.BOOL)).contains(one));
    }

    @Test
    void whetherANodeIsInItIsAskedOfEachOnce() {
        Core one = new Core.Int(1, Type.INT, null);
        Core all = over(one);
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertTrue(Core.writes(all, one));
            assertFalse(Core.writes(all, new Core.Int(1, Type.INT, null)));
            assertFalse(WhatABodyReads.anyBinding(all));
        });
    }
}
