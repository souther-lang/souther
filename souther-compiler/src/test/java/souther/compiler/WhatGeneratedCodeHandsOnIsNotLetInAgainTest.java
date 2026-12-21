package souther.compiler;

import souther.compiler.jvm.ClassFileImage;
import souther.compiler.types.Type;

import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.AccessFlag;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.lang.model.SourceVersion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A value generated code hands on is a value the domain built, so it is not let in again: a
 * behavior is called through its {@code apply:inside}, a data with an invariant built through its
 * {@code __construct:inside}, and any other value class through its {@code new:inside}. Their names
 * are none Java source can write, so what Java hands over enters only at the public entries, which
 * the tests of the crossings hold.
 */
class WhatGeneratedCodeHandsOnIsNotLetInAgainTest {

    private static final String MODULE = """
            module demo

            data Range = { lo: Int, hi: Int, tags: List<String> }
                invariant lo <= hi
            data Point = { x: Int }

            behavior make : (lo: Int, hi: Int) -> Range | String constructs Range
            let make (lo, hi) =
                if lo <= hi then Range { lo = lo, hi = hi, tags = ["a"] } else "refused"

            behavior outer : (lo: Int) -> Range | String
            let outer (lo) = make(lo, lo + 1)

            behavior one : (x: Int) -> Point constructs Point
            let one (x) = Point { x = x }
            """;

    private static final Map<String, ClassFileImage> CLASSES = Compiler.compile(MODULE);

    @Test
    void aBehaviorIsCalledThroughTheEntryThatDoesNotLetItsInputsInAgain() {
        List<String> called = invoked(Emitted.impl("demo", "outer"));

        String make = Emitted.impl("demo", "make").replace('.', '/');
        assertTrue(called.contains(make + ".apply:inside"), called::toString);
        assertFalse(called.contains(make + ".apply"), called::toString);
    }

    @Test
    void aValueIsBuiltThroughTheEntryThatDoesNotLetItsFieldsInAgain() {
        List<String> called = invoked(Emitted.impl("demo", "make"));
        String bridge = Emitted.bridgeCase("demo", (Type.Prim) Type.STRING).replace('.', '/');

        assertTrue(called.contains("demo/Range.__construct:inside"), called::toString);
        assertFalse(called.contains("demo/Range.__construct"), called::toString);
        assertTrue(called.contains(bridge + ".new:inside"), called::toString);
        assertFalse(called.contains(bridge + ".<init>"), called::toString);
        assertTrue(invoked(Emitted.impl("demo", "one")).contains("demo/Point.new:inside"));
    }

    /** Every such entry is public, so the generated code of any module reaches it, and is one Java
     *  neither names nor is shown. */
    @Test
    void theDomainsEntriesAreNoneJavaSourceCanName() {
        List<String> entries = new ArrayList<>();
        for (ClassFileImage image : CLASSES.values()) {
            for (MethodModel method : ClassFile.of().parse(image.bytes()).methods()) {
                String name = method.methodName().stringValue();
                if (name.endsWith(":inside")) {
                    entries.add(name);
                    assertFalse(SourceVersion.isIdentifier(name), name);
                    assertTrue(method.flags().flags().containsAll(
                            Set.of(AccessFlag.PUBLIC, AccessFlag.SYNTHETIC)), name);
                }
            }
        }
        assertEquals(Set.of("apply:inside", "__construct:inside", "new:inside"), Set.copyOf(entries));
    }

    private static final String READER_SRC = """
            package demo;
            public final class Reader {
                public static long x(Object value) {
                    return value instanceof Point(long x) ? x : -1;
                }
            }
            """;

    /** What they hand each other is what a run answers with, and Java reads a data whose canonical
     *  constructor is private as it reads any record: by a record pattern, which javac compiles
     *  against the components. */
    @Test
    void theModuleAnswersThroughThemAndJavaReadsWhatItAnswers() throws Exception {
        Map<String, ClassFileImage> classes = new HashMap<>(CLASSES);
        classes.put("demo.Reader", Subclasses.compile(classes, "demo.Reader", READER_SRC));
        BytesClassLoader loader = new BytesClassLoader(classes, getClass().getClassLoader());

        Object range = Codecs.apply(Emitted.behavior(loader, "demo", "outer").getConstructor().newInstance(), 3L);
        assertEquals(4L, range.getClass().getMethod("hi").invoke(range));
        Object point = Codecs.apply(Emitted.behavior(loader, "demo", "one").getConstructor().newInstance(), 9L);
        Method x = loader.loadClass("demo.Reader").getMethod("x", Object.class);
        assertEquals(9L, x.invoke(null, point));
    }

    /** Every method {@code className} invokes, as {@code owner.name}. */
    private static List<String> invoked(String className) {
        List<String> out = new ArrayList<>();
        for (MethodModel method : ClassFile.of().parse(CLASSES.get(className).bytes()).methods()) {
            method.code().ifPresent(code -> code.forEach(element -> {
                if (element instanceof InvokeInstruction call) {
                    out.add(call.owner().asInternalName() + "." + call.name().stringValue());
                }
            }));
        }
        return out;
    }
}
