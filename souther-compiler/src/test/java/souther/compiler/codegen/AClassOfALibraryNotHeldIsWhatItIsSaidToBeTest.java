package souther.compiler.codegen;

import souther.compiler.jvm.MemberClasses;

import org.junit.jupiter.api.Test;

import java.lang.constant.ClassDesc;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Generated code names classes of a library the compiler runs without, and says of each that it is
 * a class of its package without being able to ask it. The library is here, so each is asked.
 */
class AClassOfALibraryNotHeldIsWhatItIsSaidToBeTest {

    private static String namedAs(ClassDesc cls) {
        String descriptor = cls.descriptorString();
        return descriptor.substring(1, descriptor.length() - 1);
    }

    @Test
    void eachIsAClassOfItsPackage() {
        assertFalse(Descriptors.OF_A_LIBRARY_NOT_HELD.isEmpty());
        for (ClassDesc each : Descriptors.OF_A_LIBRARY_NOT_HELD) {
            assertEquals(Optional.empty(), MemberClasses.asLoadedBy(
                    AClassOfALibraryNotHeldIsWhatItIsSaidToBeTest.class.getClassLoader(),
                    namedAs(each)), each.descriptorString());
        }
    }

    @Test
    void aClassNothingHoldsIsRefusedAndNotTakenForAClassOfItsPackage() {
        assertThrows(IllegalStateException.class,
                () -> MemberClasses.ofThisCompilers("no/such/library/Decoders"));
    }
}
