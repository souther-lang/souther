package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.Type;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A value one class of a module hands another is a value the domain built, so it is not let in
 * again: a behavior is called through its {@code apply$inside}, a data built through its
 * {@code __construct$inside}, and a bridge case through the constructor that stores what it is
 * handed. What Java hands over is let in at the public entries, which the tests of the crossings
 * hold.
 */
class WhatAModulesOwnClassesHandEachOtherIsNotLetInAgainTest {

    private static final String MODULE = """
            module demo

            data Range = { lo: Int, hi: Int, tags: List<String> }
                invariant lo <= hi

            behavior make : (lo: Int, hi: Int) -> Range | String constructs Range
            let make (lo, hi) =
                if lo <= hi then Range { lo = lo, hi = hi, tags = ["a"] } else "refused"

            behavior outer : (lo: Int) -> Range | String
            let outer (lo) = make(lo, lo + 1)
            """;

    @Test
    void aBehaviorOfTheModuleIsCalledThroughTheEntryThatDoesNotLetItsInputsInAgain() {
        Map<String, ClassFileImage> classes = Compiler.compile(MODULE);
        List<String> called = invoked(classes, Emitted.impl("demo", "outer"));

        String make = Emitted.impl("demo", "make").replace('.', '/');
        assertTrue(called.contains(make + ".apply$inside"), called.toString());
        assertFalse(called.contains(make + ".apply"), called.toString());
    }

    @Test
    void aDataOfTheModuleIsBuiltThroughTheEntryThatDoesNotLetItsFieldsInAgain() {
        List<String> called = invoked(Compiler.compile(MODULE), Emitted.impl("demo", "make"));

        assertTrue(called.contains("demo/Range.__construct$inside"), called.toString());
        assertFalse(called.contains("demo/Range.__construct"), called.toString());
    }

    @Test
    void aBridgeCaseIsBuiltThroughTheConstructorThatStoresWhatItIsHanded() {
        Map<String, ClassFileImage> classes = Compiler.compile(MODULE);
        String bridge = Emitted.bridgeCase("demo", (Type.Prim) Type.STRING).replace('.', '/');
        List<String> built = new ArrayList<>();
        for (MethodModel method : ClassFile.of().parse(
                classes.get(Emitted.impl("demo", "make")).bytes()).methods()) {
            method.code().ifPresent(code -> code.forEach(element -> {
                if (element instanceof InvokeInstruction call && call.name().equalsString("<init>")
                        && call.owner().asInternalName().equals(bridge)) {
                    built.add(call.type().stringValue());
                }
            }));
        }
        // At each place the body answers, whichever that is.
        assertFalse(built.isEmpty(), "the body builds the bridge case somewhere");
        assertEquals(Set.of("(Ljava/lang/String;Ljava/lang/Void;)V"), Set.copyOf(built));
    }

    /** And what they hand each other is what a run answers with. */
    @Test
    void theModuleAnswersThroughThem() throws Exception {
        BytesClassLoader loader = new BytesClassLoader(Compiler.compile(MODULE), getClass().getClassLoader());

        Object range = Codecs.apply(Emitted.behavior(loader, "demo", "outer").getConstructor().newInstance(), 3L);
        assertEquals(4L, range.getClass().getMethod("hi").invoke(range));
    }

    /** Every method {@code className} invokes, as {@code owner.name}. */
    private static List<String> invoked(Map<String, ClassFileImage> classes, String className) {
        List<String> out = new ArrayList<>();
        for (MethodModel method : ClassFile.of().parse(classes.get(className).bytes()).methods()) {
            method.code().ifPresent(code -> code.forEach(element -> {
                if (element instanceof InvokeInstruction call) {
                    out.add(call.owner().asInternalName() + "." + call.name().stringValue());
                }
            }));
        }
        return out;
    }
}
