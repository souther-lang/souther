package souther.compiler.codegen;

import souther.compiler.EmittedBytes;
import souther.compiler.generated.ProbeImage;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The classes of a module are handed on only as one nest: not sealed before it is written, not
 * joined by a class after it is, and not holding a class of another package.
 */
class AModuleIsSealedAsOneNestTest {

    private static final GeneratedClass.Behaviors HOST = new GeneratedClass.Behaviors("demo");
    private static final GeneratedClass.Value QUOTE =
            new GeneratedClass.Value(TypeSymbols.declared(new TypeKey("demo", "Quote")));

    private static Emissions aModule() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE, EmittedBytes.of(QUOTE));
        out.put(HOST, EmittedBytes.of(HOST));
        return out;
    }

    @Test
    void aModuleIsNotSealedBeforeItsNestIsWritten() {
        IllegalStateException refused = assertThrows(IllegalStateException.class, aModule()::seal);
        assertTrue(refused.getMessage().contains("nest"), refused.getMessage());
    }

    @Test
    void noClassJoinsAModuleAfterItsNestIsWritten() {
        Emissions out = aModule();
        out.nest();
        GeneratedClass.Lambda late = new GeneratedClass.Lambda("demo", 0);

        IllegalStateException refused =
                assertThrows(IllegalStateException.class, () -> out.put(late, EmittedBytes.of(late)));
        assertTrue(refused.getMessage().contains("nest"), refused.getMessage());
    }

    @Test
    void aClassOfAnotherPackageIsNotInTheNest() {
        Emissions out = aModule();
        GeneratedClass.Value elsewhere =
                new GeneratedClass.Value(TypeSymbols.declared(new TypeKey("other", "Quote")));
        out.put(elsewhere, EmittedBytes.of(elsewhere));

        IllegalStateException refused = assertThrows(IllegalStateException.class, out::nest);
        assertTrue(refused.getMessage().contains("other.Quote"), refused.getMessage());
    }

    /** The control: written as one nest, the module seals. */
    @Test
    void aModuleWrittenAsOneNestIsSealed() {
        Emissions out = aModule();
        out.nest();

        assertDoesNotThrow(out::seal);
    }
}
