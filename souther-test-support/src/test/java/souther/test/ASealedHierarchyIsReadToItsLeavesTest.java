package souther.test;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** {@link SealedHierarchy} descends through a sealed type between the root and the leaves. */
class ASealedHierarchyIsReadToItsLeavesTest {

    sealed interface Root permits Arm, Between {}

    record Arm() implements Root {}

    sealed interface Between extends Root permits Left, Right {}

    record Left() implements Between {}

    record Right() implements Between {}

    @Test
    void theLeavesAreTheTypesThatPermitNothingFurther() {
        assertEquals(Set.of(Arm.class, Left.class, Right.class), SealedHierarchy.leaves(Root.class));
    }

    @Test
    void everyTypeUnderIncludesTheSealedOneBetween() {
        assertEquals(Set.of(Arm.class, Between.class, Left.class, Right.class),
                SealedHierarchy.under(Root.class));
    }

    @Test
    void aTypeThatIsNotSealedHasNothingUnderItToRead() {
        assertThrows(IllegalArgumentException.class, () -> SealedHierarchy.leaves(Arm.class));
    }
}
