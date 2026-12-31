package souther.compiler.core;

import org.junit.jupiter.api.Test;

import souther.compiler.types.Type;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A node this compiler made may stand at no place, and two alike are one key all the same. */
class ANodeThatStandsNowhereHasAHashTest {

    @Test
    void nodesAlikeHaveOneHash() {
        assertEquals(Core.hashWithoutWalking(new Core.Int(1, Type.INT, null)),
                Core.hashWithoutWalking(new Core.Int(1, Type.INT, null)));
    }
}
