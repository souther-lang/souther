package souther.compiler.codegen;

import souther.compiler.Emitted;
import souther.compiler.EmittedBytes;
import org.junit.jupiter.api.Test;
import souther.compiler.generated.ProbeImage;
import souther.compiler.jvm.ClassFileImage;
import souther.compiler.jvm.DecoderKind;
import souther.compiler.jvm.GeneratedClass;
import souther.compiler.jvm.SoutherJvmAbi;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a module emits holds one class under one JVM name, and says which two things wanted it when it
 * does not.
 *
 * <p>A plain map answers a second write of a name by keeping the second and dropping the first, so the
 * compile succeeded and the artifact set was a class short — which arrived, much later, as a linkage
 * error against whatever had gone missing. What is written here is not a name but a
 * {@link GeneratedClass}, and the map from those to names is not injective: two identities that mean
 * different things can land on one class. That is where a collision exists, so that is what is keyed
 * on — and the identities are kept under the key so the report says what collided rather than only
 * that something did.
 *
 * <p>No source reaches this today; the pair is refused where it is declared. This is the backstop
 * under that rule, and it is what a naming scheme changed later runs into instead of the silence.
 */
class TwoClassesUnderOneNameAreNotOneClassTest {

    private static final GeneratedClass.Value QUOTE_DATA =
            new GeneratedClass.Value(TypeSymbols.declared(new TypeKey("demo", "Quote")));
    private static final GeneratedClass.BehaviorInterface QUOTE_BEHAVIOR =
            new GeneratedClass.BehaviorInterface("demo", "quote");
    private static final GeneratedClass.BehaviorInterface CAPITAL_BEHAVIOR =
            new GeneratedClass.BehaviorInterface("demo", "Quote");
    /** The one class both behaviors are, as the ABI spells it. */
    private static final String BEHAVIOR_CLASS = SoutherJvmAbi.nameOf(QUOTE_BEHAVIOR).binaryName();

    @Test
    void twoBehaviorsThatCapitalizeToOneNameAreOneClass() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE_BEHAVIOR, EmittedBytes.of(QUOTE_BEHAVIOR, "first"));
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> out.put(CAPITAL_BEHAVIOR, EmittedBytes.of(CAPITAL_BEHAVIOR, "second")));
        assertTrue(refused.getMessage().contains(BEHAVIOR_CLASS),
                "the refusal names the class both wanted: " + refused.getMessage());
        assertTrue(refused.getMessage().contains("behavior=Quote")
                        && refused.getMessage().contains("behavior=quote"),
                "and the two identities that wanted it: " + refused.getMessage());
        assertEquals(Set.of(BEHAVIOR_CLASS), out.seal().keySet(),
                "the class already written stays the one that is written");
        assertEquals(sealed(EmittedBytes.of(QUOTE_BEHAVIOR, "first")),
                out.seal().get(BEHAVIOR_CLASS),
                "and it is not replaced on the way out");
    }

    /** A data and a behavior of its name capitalized are two classes: what is generated for a
     *  behavior is no name a declaration has. */
    @Test
    void aDataAndABehaviorOfItsNameAreTwoClasses() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE_DATA, EmittedBytes.of(QUOTE_DATA));
        out.put(QUOTE_BEHAVIOR, EmittedBytes.of(QUOTE_BEHAVIOR));
        assertEquals(Set.of(Emitted.value("demo", "Quote"), BEHAVIOR_CLASS),
                out.seal().keySet());
    }

    /** And so are two members of one spelling from two modules, bridged into one module. */
    @Test
    void twoMembersOfOneSpellingAreBridgedAsTwoClasses() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        GeneratedClass.BridgeCase fromA =
                new GeneratedClass.BridgeCase("demo", TypeSymbols.declared(new TypeKey("a", "Foo")));
        GeneratedClass.BridgeCase fromB =
                new GeneratedClass.BridgeCase("demo", TypeSymbols.declared(new TypeKey("b", "Foo")));
        out.put(fromA, EmittedBytes.of(fromA));
        out.put(fromB, EmittedBytes.of(fromB));
        assertEquals(2, out.seal().size());
    }

    /**
     * And the same pair through the other door. Writing a declaration onto a class asks for it by
     * identity, and finding something under that name is not finding that identity — the two spell
     * the same. Without this one behavior's declaration would go onto the other's class and the
     * registry would then say the class had been emitted for it.
     */
    @Test
    void oneIdentityCannotRewriteAnotherThatHasTheSameName() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE_BEHAVIOR, EmittedBytes.of(QUOTE_BEHAVIOR, "first"));
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> out.rewrite(CAPITAL_BEHAVIOR, _ -> EmittedBytes.of(CAPITAL_BEHAVIOR)));
        assertTrue(refused.getMessage().contains("behavior=Quote")
                        && refused.getMessage().contains("behavior=quote"),
                "the refusal names what was emitted and what asked: " + refused.getMessage());
        assertEquals(sealed(EmittedBytes.of(QUOTE_BEHAVIOR, "first")),
                out.seal().get(BEHAVIOR_CLASS),
                "and the class is not rewritten");
    }

    /** {@code written} as sealing answers with it: with the check of what it runs on put before
     *  it runs. */
    private static ClassFileImage sealed(byte[] written) {
        return ClassFileImage.of(WhatItRunsOn.checkedBeforeItRuns(written));
    }

    /** The control: the identity that was emitted may rewrite what it holds, and stays what it is. */
    @Test
    void andTheIdentityThatWasEmittedMayRewriteIt() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE_DATA, EmittedBytes.of(QUOTE_DATA, "first"));
        out.rewrite(QUOTE_DATA, _ -> EmittedBytes.of(QUOTE_DATA, "rewritten"));
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> out.put(QUOTE_DATA, EmittedBytes.of(QUOTE_DATA, "third")));
        assertTrue(refused.getMessage().contains("written twice"),
                "and a rewrite is not a second emission: " + refused.getMessage());
        // Read last: sealing ends the writing, so what the refusal above is about has to be asked
        // before it.
        assertEquals(sealed(EmittedBytes.of(QUOTE_DATA, "rewritten")),
                out.seal().get(Emitted.value("demo", "Quote")));
    }

    /** A rewrite of something nothing emitted is refused rather than becoming the emission of it. */
    @Test
    void andNothingCanBeRewrittenThatWasNeverEmitted() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> out.rewrite(QUOTE_DATA, _ -> EmittedBytes.of(QUOTE_DATA)));
        assertTrue(refused.getMessage().contains("demo.Quote"), refused.getMessage());
        assertEquals(Set.of(), out.seal().keySet());
    }

    /** And through the door a whole set of classes arrives by, which is how the classes compiled for
     *  escaping lambdas are added. */
    @Test
    void andSoIsOneArrivingWithOthers() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE_DATA, EmittedBytes.of(QUOTE_DATA, "first"));
        Map<GeneratedClass, byte[]> more = new LinkedHashMap<>();
        GeneratedClass.Lambda lambda = new GeneratedClass.Lambda("demo", 0);
        more.put(lambda, EmittedBytes.of(lambda));
        more.put(QUOTE_DATA, EmittedBytes.of(QUOTE_DATA, "third"));
        assertThrows(IllegalStateException.class, () -> out.putAll(more));
    }

    /**
     * The control: identities this ABI spells apart are all written. Without it the refusals above
     * would pass on a registry that refused everything.
     *
     * <p>Which of them, and not the order they were put in. What a generation answers with is a
     * mapping keyed by the name, and the order it was filled in is a fact about how the generation
     * ran that no equality of that answer can see.
     */
    @Test
    void andEveryOtherIdentityIsWritten() {
        Emissions out = new Emissions("demo", new ProbeImage.Uninstrumented());
        out.put(QUOTE_DATA, EmittedBytes.of(QUOTE_DATA, "first"));
        GeneratedClass.Encoder encoder = new GeneratedClass.Encoder(QUOTE_DATA);
        GeneratedClass.Decoder decoder = new GeneratedClass.Decoder(QUOTE_DATA, DecoderKind.JSON);
        GeneratedClass.BehaviorInterface price =
                new GeneratedClass.BehaviorInterface("demo", "price");
        out.putAll(Map.of(encoder, EmittedBytes.of(encoder)));
        out.put(decoder, EmittedBytes.of(decoder));
        out.put(price, EmittedBytes.of(price));
        assertEquals(Set.of(Emitted.value("demo", "Quote"),
                        Emitted.encoder("demo", "Quote"),
                        Emitted.decoder("demo", "Quote", DecoderKind.JSON),
                        Emitted.behaviorInterface("demo", "price")),
                out.seal().keySet());
    }
}
